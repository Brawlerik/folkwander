package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import javax.annotation.Nullable;

import java.util.List;
import java.util.ArrayList;

/**
 * Доля жителів: хвороба (лежить у ліжку, кашляє; знахарка чи гравець лікують), смерть від старості й хвороби, похорон
 * назавтра (піп, родина, сусіди, копач) і хрест із справжнім іменем на цвинтарі. Порожня хата помалу занепадає:
 * павутиння й бур'ян, вибиті шибки й повалений тин, діри в даху й плющ — аж поки не стане пусткою. Тоді на возі
 * приїжджає нова родина, лагодить хату й оселяється. Дехто й сам виїздить шукати кращої долі.
 */
public final class Fate {
	private Fate() {
	}

	/** Раз на 5 секунд, коли гравець біля села. */
	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		long day = Village.day(l);
		int h = Village.hour(l);
		if (s.extra.getLong("FateDay") != day + 1 && h >= 7) {
			s.extra.putLong("FateDay", day + 1);
			health(l, s, data, day);
			moveAway(l, s, data, day);
			strangers(s, day, l.random);
			hostler(l, s);
			data.changed();
		}
		dig(l, s, data, h);
		bury(l, s, data, day, h);
		bones(l, s, day);
		decay(l, s, data, day);
	}

	/** При кожному шинку — конюх (і в старих селах теж); коні в загорді, якщо вона є. */
	private static void hostler(ServerLevel l, Settlement s) {
		int ti = s.find(BuildingType.TAVERN);
		if (ti < 0 || !s.populated.contains(ti))
			return;
		Building b = s.buildings.get(ti);
		if (!l.isPositionEntityTicking(Village.inside(b, s.culture)))
			return;
		Services.stableHorses(l, s, b);
		for (Resident r : s.residents)
			if (!r.dead && r.profession == Profession.HOSTLER)
				return;
		String first = PeopleNames.first(s.culture, false, l.random);
		Growth.spawnResident(l, s, ti, Profession.HOSTLER, false, false, false, PeopleNames.full(s.culture, first, PeopleNames.family(s.culture, l.random), false), 2, l.random);
	}

	// ================================================================== хвороба й смерть

	static boolean herbalist(Settlement s) {
		for (Resident r : s.residents)
			if (!r.dead && r.sick < 0 && r.profession == Profession.HERBALIST)
				return true;
		return false;
	}

	private static boolean old(ServerLevel l, Resident x) {
		if (!x.elder && l.getEntity(x.uuid) instanceof SettlerEntity e && e.elder())
			x.elder = true;
		return x.elder;
	}

	private static void health(ServerLevel l, Settlement s, SettlementData data, long day) {
		RandomSource r = l.random;
		boolean herb = herbalist(s);
		int sick = 0;
		for (Resident x : s.residents)
			if (!x.dead && x.sick >= 0)
				sick++;
		boolean winter = Village.winter(l);
		for (Resident x : new ArrayList<>(s.residents)) {
			if (x.dead || ViyStory.needed(s, x.uuid))
				continue;
			if (x.sick >= 0) {
				long days = day - x.sick;
				if (days >= 1 && r.nextInt(100) < (herb ? 55 : 30)) {
					x.sick = -1;
					Growth.announce(l, s, "§a" + x.name + " з " + s.kindOf() + " " + s.name + " одужав" + (x.female ? "ла" : "") + ".");
					continue;
				}
				int die = old(l, x) ? (days >= 2 ? 30 : 0) : x.child ? (days >= 5 ? 5 : 0) : (days >= 4 ? 8 : 0);
				if (die > 0 && day - s.extra.getLong("LastDeath") >= 3 && r.nextInt(100) < die)
					death(l, s, data, x, day);
			} else if (sick < 2) {
				int ch = (old(l, x) ? 6 : x.child ? 3 : 2) * (winter ? 2 : 1);
				if (r.nextInt(100) < ch) {
					x.sick = day;
					sick++;
					Growth.announce(l, s, "§7У селищі " + s.name + " занедужа" + (x.female ? "ла " : "в ") + x.name + ". " + (herb ? "Знахарка вже знає." : "Знахаря б, або меду чи трав..."));
				}
			}
		}
	}

	/** Природна смерть: людина згасає в ліжку; родина плаче, назавтра похорон. */
	static void death(ServerLevel l, Settlement s, SettlementData data, Resident x, long day) {
		x.sick = -1;
		x.dead = true;
		x.diedDay = day;
		x.grave = pickGrave(l, s);
		s.extra.putLong("LastDeath", day);
		Omens.died(l, s, x);
		Entity e = l.getEntity(x.uuid);
		if (e instanceof SettlerEntity se) {
			for (SettlerEntity kin : l.getEntitiesOfClass(SettlerEntity.class, se.getBoundingBox().inflate(64), k -> k != se && k.settlementId() == s.id && k.homeIndex() == x.home))
				kin.feel(Emotions.CRY, 2400);
			l.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, se.getX(), se.getY() + 0.8, se.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
			// тіло лишається: у ліжку — до похорону, а як ні — хтось віднесе додому
			se.becomeCorpse(se.isSleeping() ? 3 : 1);
		}
		s.prosperity = Math.max(0, s.prosperity - 3);
		Growth.announce(l, s, "§7" + x.name + " з " + s.kindOf() + " " + s.name + " відійш" + (x.female ? "ла" : "ов") + " у засвіти. Завтра зранку похорон.");
		data.changed();
	}

	/**
	 * Кого сьогодні ховають: помер учора чи раніше, ще не похований. Як місця на цвинтарі не знайшлося (чанк не був
	 * завантажений) — шукаємо знову, похорон не пропадає.
	 */
	@Nullable
	public static Resident funeral(ServerLevel l, Settlement s) {
		long day = Village.day(l);
		for (Resident r : s.residents)
			if (r.dead && !r.buried && r.diedDay >= 0 && day > r.diedDay && day - r.diedDay <= 4) {
				if (r.grave == null) {
					r.grave = pickGrave(l, s);
					if (r.grave != null)
						SettlementData.get(l).changed();
				}
				if (r.grave != null)
					return r;
			}
		return null;
	}

	/** Жалоба: від смерті до кінця дня похорону (і поки не поховали) — по кому вона. */
	@Nullable
	public static Resident mourned(ServerLevel l, Settlement s) {
		long day = Village.day(l);
		for (Resident r : s.residents)
			if (r.dead && r.diedDay >= 0 && (!r.buried && day - r.diedDay <= 4 || day - r.diedDay <= 1))
				return r;
		return null;
	}

	/** Вільне місце на цвинтарі за церквою (хрест; могилка — на клітинку далі). */
	@Nullable
	static BlockPos pickGrave(ServerLevel l, Settlement s) {
		int i = s.find(BuildingType.SHRINE);
		List<BlockPos> taken0 = takenGraves(s);
		Building cem = cityCemetery(s);
		if (cem != null) {
			BlockPos g = cityGrave(l, cem, taken0);
			if (g != null)
				return g;
		}
		if (i < 0 || s.culture.shrine == Culture.Shrine.MOSQUE)
			return edgeGrave(l, s, taken0);
		Building b = s.buildings.get(i);
		int z0 = 2 + b.d() + 1, z1 = b.pd() - 2, mid = b.pw() / 2;
		List<BlockPos> taken = taken0;
		for (int z = z1 - 2; z >= z0 + 1; z--)
			for (int x = 1; x < b.pw() - 1; x++) {
				if (Math.abs(x - mid) <= 1)
					continue;
				BlockPos c = b.local(x, 1, z), m = b.local(x, 1, z + 1);
				if (!l.isLoaded(c) || taken.contains(c) || path(l, c) || path(l, m) || path(l, b.local(x, 1, z + 2)))
					continue;
				if (!free(l, c) || !free(l, m) || !free(l, b.local(x, 1, z + 2)) || taken.contains(m) || taken.contains(b.local(x, 1, z + 2)) || !free(l, c.above()) || !free(l, c.above(2))
						|| !l.getBlockState(m.below()).isSolid() || !l.getBlockState(b.local(x, 0, z + 2)).isSolid())
					continue;
				if (!free(l, b.local(x - 1, 1, z)) || !free(l, b.local(x + 1, 1, z)) || !free(l, b.local(x - 1, 3, z)) || !free(l, b.local(x + 1, 3, z)))
					continue;
				return c;
			}
		// тісно — хоч де, аби вільно й твердо під ногами
		for (int z = z1 - 1; z >= z0; z--)
			for (int x = 1; x < b.pw() - 1; x++) {
				BlockPos c = b.local(x, 1, z), m = b.local(x, 1, z + 1);
				if (Math.abs(x - mid) <= 1 || !l.isLoaded(c) || taken.contains(c) || path(l, c) || path(l, m))
					continue;
				if (free(l, c) && free(l, m) && free(l, b.local(x, 1, z + 2)) && !taken.contains(m) && !taken.contains(b.local(x, 1, z + 2)) && free(l, c.above()) && free(l, c.above(2))
						&& l.getBlockState(c.below()).isSolid())
					return c;
			}
		return edgeGrave(l, s, taken);
	}

	/** У місті ховають на окремому цвинтарі з каплицею (CityPublic), а не за храмом і не за мурами. */
	@Nullable
	private static Building cityCemetery(Settlement s) {
		if (!CityLife.city(s))
			return null;
		int i = s.find(BuildingType.CEMETERY);
		return i < 0 ? null : s.buildings.get(i);
	}

	/** Вільне місце в рядах міського цвинтаря (там, де під час будови лишилася прогалина). */
	@Nullable
	private static BlockPos cityGrave(ServerLevel l, Building b, List<BlockPos> taken) {
		int w = b.w(), d = b.d(), cx = w / 2, cz0 = d - 7;
		for (int z = 2; z < d - 2; z += 3)
			for (int x = 2; x < w - 2; x += 2) {
				if (Math.abs(x - cx) <= 1 || z >= cz0 - 1 && Math.abs(x - cx) <= 4)
					continue;
				BlockPos c = b.local(b.hx() + x, 1, b.hz() + z), m = b.local(b.hx() + x, 1, b.hz() + z + 1), m2 = b.local(b.hx() + x, 1, b.hz() + z + 2);
				if (!l.isLoaded(c) || taken.contains(c) || taken.contains(m) || taken.contains(m2))
					continue;
				if (free(l, c) && free(l, m) && free(l, m2) && free(l, c.above()) && l.getBlockState(c.below()).isSolid() && l.getBlockState(m.below()).isSolid())
					return c;
			}
		return null;
	}

	/** Нема церкви чи місця при ній — новий цвинтарик за селом. */
	@Nullable
	private static BlockPos edgeGrave(ServerLevel l, Settlement s, List<BlockPos> taken) {
		for (int k = 0; k < 24; k++) {
			double a = (s.seed % 360) * Math.PI / 180 + k * 0.4;
			int r = s.radius + 6 + k / 6;
			BlockPos q = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.center.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)));
			if (!l.isLoaded(q) || taken.contains(q))
				continue;
			Direction t = toMound(s);
			if (taken.contains(q.relative(t)) || taken.contains(q.relative(t, 2)))
				continue;
			if (free(l, q) && free(l, q.above()) && free(l, q.above(2)) && free(l, q.relative(t)) && free(l, q.relative(t, 2)) && l.getBlockState(q.below()).isSolid()
					&& l.getBlockState(q.relative(t).below()).isSolid() && l.getBlockState(q.relative(t, 2).below()).isSolid() && l.getBlockState(q.below()).getFluidState().isEmpty())
				return q;
		}
		return null;
	}

	/** Усі могили села (свіжі й старі) разом із клітинками ями — щоб нова не лягла на стару. */
	private static List<BlockPos> takenGraves(Settlement s) {
		List<BlockPos> t = new ArrayList<>();
		Direction d = toMound(s);
		for (Resident r : s.residents)
			if (r.grave != null) {
				t.add(r.grave);
				t.add(r.grave.relative(d));
				t.add(r.grave.relative(d, 2));
			}
		return t;
	}

	/** Від хреста до могили (уздовж ями): за церквою — вглиб цвинтаря, а без церкви — на південь. */
	public static Direction toMound(Settlement s) {
		Building cem = cityCemetery(s);
		if (cem != null) {
			BlockPos o = cem.local(0, 0, 0), zz = cem.local(0, 0, 1).subtract(o);
			return Direction.getNearest(zz.getX(), 0, zz.getZ());
		}
		int i = s.find(BuildingType.SHRINE);
		if (i < 0 || s.culture.shrine == Culture.Shrine.MOSQUE)
			return Direction.SOUTH;
		Building b = s.buildings.get(i);
		BlockPos o = b.local(0, 0, 0), zz = b.local(0, 0, 1).subtract(o);
		return Direction.getNearest(zz.getX(), 0, zz.getZ());
	}

	public static Direction side(Settlement s) {
		return toMound(s).getClockWise();
	}

	/** Яма 1×2, на два блоки вглиб: спершу верхній шар, тоді нижній. */
	static BlockPos[] pit(Settlement s, BlockPos g) {
		Direction t = toMound(s);
		BlockPos m = g.relative(t), m2 = m.relative(t);
		return new BlockPos[] {m.below(), m2.below(), m.below(2), m2.below(2)};
	}

	/** 0..4 — скільки викопано; 5 — тіло в ямі, кидають землю; 6..9 — засипають; 10 — засипано. */
	public static int pitState(Settlement s, Resident r) {
		return s.extra.getInt("Pit" + r.uuid);
	}

	private static final String[] FAREWELL = {"Хай земля буде пухом.", "Царство небесне...", "Вічная пам'ять.", "Спочивай з миром.", "Прости, як чим образили..."};

	/** Копачі копають яму заступами, по прощанні — засипають. Кожні п'ять секунд — по лопаті. */
	private static void dig(ServerLevel l, Settlement s, SettlementData data, int h) {
		Resident x = h >= 9 && h < 14 ? funeral(l, s) : null;
		if (x == null || x.grave == null || !l.isLoaded(x.grave))
			return;
		String key = "Pit" + x.uuid;
		int st = s.extra.getInt(key);
		if (st >= 10)
			return;
		BlockPos[] p = pit(s, x.grave);
		BlockPos pm = x.grave.relative(toMound(s));
		net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(pm).inflate(3, 2, 3);
		List<SettlerEntity> diggers = l.getEntitiesOfClass(SettlerEntity.class, area, e -> !e.corpse() && e.activity() == SettlerEntity.DIG);
		// хто впав у яму — вибирається
		for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(p[2]).minmax(new net.minecraft.world.phys.AABB(p[1])), e -> !e.corpse() && e.onGround()))
			if (e.getY() < pm.getY() - 0.5) {
				Direction sd = side(s);
				e.setDeltaMovement(sd.getStepX() * 0.25, 0.62, sd.getStepZ() * 0.25);
			}
		int before = st;
		if (st < 4) {
			for (SettlerEntity d : diggers) {
				if (st >= 4)
					break;
				BlockPos q = p[st];
				BlockState b = l.getBlockState(q);
				if (!b.isAir() && b.getDestroySpeed(l, q) >= 0 && l.getBlockEntity(q) == null) {
					l.levelEvent(2001, q, net.minecraft.world.level.block.Block.getId(b));
					l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
				}
				d.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				st++;
			}
			if (st >= 4 && !diggers.isEmpty())
				diggers.get(0).say("Яма готова. Несіть...");
		} else if (st == 4) {
			// тіло вже на дні?
			if (l.getEntity(x.uuid) instanceof SettlerEntity cb && cb.corpse() && cb.corpseStage() == 5 && cb.getY() < pm.getY() - 1.6)
				st = 5;
		} else if (st == 5) {
			// кожен кидає жменю землі
			int k = 0;
			for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(pm).inflate(7, 3, 7), e -> !e.corpse() && !e.child())) {
				e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				if (k++ < 3)
					e.say(FAREWELL[(k + e.getId()) % FAREWELL.length]);
			}
			l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), pm.getX() + 0.5, pm.getY() - 0.5, pm.getZ() + 0.5,
					30, 0.4, 0.3, 0.4, 0.05);
			l.playSound(null, pm, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.8F, 0.8F);
			st = 6;
		} else if (!diggers.isEmpty()) {
			// засипають: знизу вгору; тіло накрили — його вже не видно
			for (SettlerEntity d : diggers) {
				if (st >= 10)
					break;
				int i = 9 - st; // 3,2,1,0
				BlockPos q = p[i];
				BlockState fill = i >= 2 ? Blocks.DIRT.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
				if (l.getBlockState(q).canBeReplaced())
					l.setBlock(q, fill, 3);
				l.playSound(null, q, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.9F, 0.8F);
				d.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				st++;
				if (st == 8 && l.getEntity(x.uuid) instanceof SettlerEntity cb && cb.corpse())
					cb.discard();
			}
		}
		if (st != before) {
			s.extra.putInt(key, st);
			data.changed();
		}
	}

	/** За три дні в могилі — кістки (череп у головах). */
	private static void bones(ServerLevel l, Settlement s, long day) {
		if (!s.extra.contains("Bones"))
			return;
		net.minecraft.nbt.ListTag lt = s.extra.getList("Bones", 10);
		boolean ch = false;
		for (int i = lt.size() - 1; i >= 0; i--) {
			net.minecraft.nbt.CompoundTag t = lt.getCompound(i);
			if (day - t.getLong("D") < 3)
				continue;
			BlockPos a = BlockPos.of(t.getLong("P")), hd = BlockPos.of(t.getLong("H"));
			if (!l.isLoaded(a) || !l.isLoaded(hd))
				continue;
			if (l.getBlockState(a).is(Blocks.DIRT))
				l.setBlock(a, Blocks.BONE_BLOCK.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.values()[t.getInt("A")]), 2);
			if (l.getBlockState(hd).is(Blocks.DIRT))
				l.setBlock(hd, Blocks.SKELETON_SKULL.defaultBlockState(), 2);
			lt.remove(i);
			ch = true;
		}
		if (ch)
			s.extra.put("Bones", lt);
	}

	/** Клітинка стоїть на доріжці (гравій, стежка, бруківка) — там могил і табличок не буває. */
	private static boolean path(ServerLevel l, BlockPos p) {
		BlockState b = l.getBlockState(p.below());
		return b.is(Blocks.GRAVEL) || b.is(Blocks.DIRT_PATH) || b.is(Blocks.POLISHED_ANDESITE) || b.is(Blocks.SMOOTH_STONE) || b.is(Blocks.COBBLESTONE)
				|| b.is(Blocks.STONE_BRICKS) || b.is(Blocks.PACKED_MUD);
	}

	private static boolean free(ServerLevel l, BlockPos p) {
		BlockState st = l.getBlockState(p);
		return st.isAir() || st.canBeReplaced() && st.getFluidState().isEmpty() && !(st.getBlock() instanceof CandleBlock);
	}

	/** О 11-й назавтра після смерті — хрест із ім'ям, свіжа могилка, свічка й квіти. */
	private static void bury(ServerLevel l, Settlement s, SettlementData data, long day, int h) {
		for (Resident x : s.residents) {
			if (!x.dead || x.buried || x.diedDay < 0 || x.grave == null || day <= x.diedDay || h < 11)
				continue;
			if (!l.isLoaded(x.grave))
				continue;
			Entity body = l.getEntity(x.uuid);
			SettlerEntity cb = body instanceof SettlerEntity c && c.corpse() ? c : null;
			// ховають, як засиплють яму (найпізніше о 14-й — тоді вже без церемоній)
			String key = "Pit" + x.uuid;
			int pst = s.extra.getInt(key);
			if (pst < 10 && h < 14)
				continue;
			Direction toMound = toMound(s), side = side(s);
			if (cb != null) {
				cb.removeCandle();
				cb.discard();
			}
			BlockPos g = x.grave, m = g.relative(toMound), m2 = m.relative(toMound);
			BlockPos[] pit = pit(s, g);
			if (pst < 10) {
				l.setBlockAndUpdate(pit[3], Blocks.DIRT.defaultBlockState());
				l.setBlockAndUpdate(pit[2], Blocks.DIRT.defaultBlockState());
				l.setBlockAndUpdate(pit[1], Blocks.COARSE_DIRT.defaultBlockState());
				l.setBlockAndUpdate(pit[0], Blocks.COARSE_DIRT.defaultBlockState());
			}
			s.extra.remove(key);
			for (BlockPos q : new BlockPos[] {m, m2})
				if (l.getBlockState(q).canBeReplaced())
					l.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
			// через кілька днів там лишаться кістки
			net.minecraft.nbt.ListTag bl = s.extra.getList("Bones", 10);
			net.minecraft.nbt.CompoundTag bt = new net.minecraft.nbt.CompoundTag();
			bt.putLong("P", pit[2].asLong());
			bt.putLong("H", pit[3].asLong());
			bt.putLong("D", day);
			bt.putInt("A", toMound.getAxis().ordinal());
			bl.add(bt);
			s.extra.put("Bones", bl);
			// Невисокий модельний хрест і окрема табличка; поперечки з паркану не захоплюють сусідні могили й алею.
			// табличка — не на доріжці (ТЗ II.11): якщо перед хрестом стежка — ім'я пишемо на табличці замість хреста
			BlockPos plate=g.relative(toMound.getOpposite());
			if(!free(l,plate)||!l.getBlockState(plate.below()).isSolid()||path(l,plate))plate=g;
			BlockState sign = Blocks.SPRUCE_SIGN.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, RotationSegment.convertToSegment(toMound));
			l.setBlockAndUpdate(plate, sign);
			if (l.getBlockEntity(plate) instanceof SignBlockEntity se) {
				String[] parts = x.name.split(" ", 2);
				SignText t = se.getFrontText().setMessage(0, Component.literal("† Вічна пам'ять"))
						.setMessage(1, Component.literal(parts[0]))
						.setMessage(2, Component.literal(parts.length > 1 ? parts[1] : ""))
						.setMessage(3, Component.literal("спочи" + (x.female ? "ла" : "в") + " " + (x.diedDay + 1) + "-го дня"));
				se.setText(t, true);
				se.setWaxed(true);
				se.setChanged();
				l.sendBlockUpdated(plate, sign, sign, 3);
			}
			if(!plate.equals(g))l.setBlockAndUpdate(g,Builder.facing(net.mcreator.mythologyolenchik.decor.DecorBlocks.KHREST.defaultBlockState(),toMound));
			// квіти й свічка
			BlockPos f = m.relative(side);
			if (free(l, f) && l.getBlockState(f.below()).isSolid())
				l.setBlockAndUpdate(f, Blocks.POPPY.defaultBlockState());
			BlockPos cd = m.relative(side.getOpposite());
			if (free(l, cd) && l.getBlockState(cd.below()).isSolid())
				l.setBlockAndUpdate(cd, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
			x.buried = true;
			l.playSound(null, g, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.2F, 0.6F);
			Growth.announce(l, s, "§7У селищі " + s.name + " поховали " + x.name + ". Вічна пам'ять.");
			data.changed();
		}
	}

	// ================================================================== виїзд, занепад, нові родини

	/** Інколи ціла родина виїздить шукати кращої долі (хата лишається порожня). */
	private static void moveAway(ServerLevel l, Settlement s, SettlementData data, long day) {
		RandomSource r = l.random;
		if (r.nextInt(100) >= 6 || day - s.extra.getLong("LastMove") < 4)
			return;
		List<Integer> homes = new ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++)
			if (s.buildings.get(i).type() == BuildingType.HOUSE && alive(s, i) > 0)
				homes.add(i);
		if (homes.size() < 4)
			return;
		int i = homes.get(r.nextInt(homes.size()));
		String who = null;
		for (Resident x : s.residents)
			if (x.home == i && !x.dead) {
				x.dead = true;
				x.diedDay = -2;
				x.sick = -1;
				if (who == null || !x.female && !x.child)
					who = x.name;
			}
		s.extra.putLong("LastMove", day);
		Growth.announce(l, s, "§7Родина " + who + " виїхала із " + s.kindOf() + " " + s.name + " шукати кращої долі. Хата стоїть порожня.");
		data.changed();
	}

	/** Від давніх пусток (з самого початку) — теж інколи хтось приїжджає. */
	private static void strangers(Settlement s, long day, RandomSource r) {
		for (int i = 0; i < s.buildings.size(); i++)
			if (s.buildings.get(i).type() == BuildingType.PUSTKA && !s.extra.contains("A" + i) && r.nextInt(100) < 4)
				s.extra.putLong("A" + i, day + 1);
	}

	static int alive(Settlement s, int home) {
		int n = 0;
		for (Resident x : s.residents)
			if (x.home == home && !x.dead)
				n++;
		return n;
	}

	private static boolean loaded(ServerLevel l, Building b) {
		return l.isLoaded(b.local(0, 0, 0)) && l.isLoaded(b.local(b.pw() - 1, 0, b.pd() - 1)) && l.isLoaded(b.local(0, 0, b.pd() - 1)) && l.isLoaded(b.local(b.pw() - 1, 0, 0));
	}

	private static void decay(ServerLevel l, Settlement s, SettlementData data, long day) {
		for (int i = 1; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			BuildingType t = b.type();
			if (b.reserved() || b.w() <= 0)
				continue;
			// нова родина вже тут — лагодить хату
			if (s.extra.contains("R" + i)) {
				repair(l, s, data, i, day);
				continue;
			}
			if (t == BuildingType.PUSTKA) {
				if (s.extra.contains("A" + i) && s.extra.getLong("A" + i) <= day && loaded(l, b))
					arrive(l, s, data, i, day);
				continue;
			}
			if (t != BuildingType.HOUSE && t != BuildingType.RICH_HOUSE && t != BuildingType.ELDER || !s.populated.contains(i))
				continue;
			if (alive(s, i) > 0) {
				if (s.extra.contains("E" + i)) {
					s.extra.remove("E" + i);
					s.extra.remove("D" + i);
					data.changed();
				}
				continue;
			}
			// чи є взагалі хто з цієї хати (бо хата, куди ще не заселяли, не порожня, а нова)
			boolean ever = false;
			for (Resident x : s.residents)
				ever |= x.home == i;
			if (!ever)
				continue;
			if (!s.extra.contains("E" + i)) {
				s.extra.putLong("E" + i, day);
				data.changed();
				continue;
			}
			int done = s.extra.getInt("D" + i);
			long stage = day - s.extra.getLong("E" + i);
			if (stage <= done || done >= 4 || !loaded(l, b))
				continue;
			done++;
			stage(l, b, done);
			s.extra.putInt("D" + i, done);
			if (done == 4) {
				s.buildings.set(i, b.withType(BuildingType.PUSTKA, false));
				s.extra.putLong("A" + i, day + 2 + l.random.nextInt(3));
				Growth.announce(l, s, "§8Порожня хата " + s.kindIn() + " " + s.name + " зовсім занепала — тепер це пустка.");
			}
			data.changed();
		}
	}

	/** Крок занепаду порожньої хати. */
	private static void stage(ServerLevel l, Building b, int stage) {
		RandomSource r = RandomSource.create(b.seed() ^ (stage * 7919L));
		int hx = b.hx(), hz = b.hz(), w = b.w(), d = b.d(), h = b.h();
		BlockState air = Blocks.AIR.defaultBlockState();
		// по всій ділянці
		for (int x = 0; x < b.pw(); x++)
			for (int z = 0; z < b.pd(); z++) {
				boolean house = x >= hx && x < hx + w && z >= hz && z < hz + d;
				boolean inside = x > hx && x < hx + w - 1 && z > hz && z < hz + d - 1;
				for (int y = 0; y <= h + 12; y++) {
					BlockPos p = b.local(x, y, z);
					BlockState st = l.getBlockState(p);
					switch (stage) {
						case 1 -> {
							// погасли вогні, зникли вазони, павутиння по кутах, бур'ян у дворі
							if (st.getBlock() instanceof FlowerPotBlock || st.getBlock() instanceof LanternBlock || st.getBlock() instanceof CandleBlock)
								l.setBlock(p, air, 3);
							else if (inside && st.isAir() && (y == h || y == 1) && r.nextInt(7) == 0)
								l.setBlock(p, Blocks.COBWEB.defaultBlockState(), 3);
							else if (!house && y == 1 && st.isAir() && l.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) {
								int k = r.nextInt(10);
								if (k < 3)
									l.setBlock(p, Blocks.GRASS.defaultBlockState(), 3);
								else if (k == 3 && l.getBlockState(p.above()).isAir())
									DoublePlantBlock.placeAt(l, Blocks.TALL_GRASS.defaultBlockState(), p, 3);
							} else if (!house && y == 0 && st.is(Blocks.DIRT_PATH) && r.nextInt(3) == 0)
								l.setBlock(p, Blocks.COARSE_DIRT.defaultBlockState(), 3);
						}
						case 2 -> {
							// вибиті шибки, віконниці геть, тин повалився, двері навстіж
							if ((st.is(Blocks.GLASS_PANE) || st.getBlock() instanceof StainedGlassPaneBlock || st.is(Blocks.GLASS)) && r.nextInt(10) < 7)
								l.setBlock(p, air, 3);
							else if (st.getBlock() instanceof TrapDoorBlock && r.nextInt(10) < 4)
								l.setBlock(p, air, 3);
							else if (!house && (st.getBlock() instanceof FenceBlock || st.getBlock() instanceof FenceGateBlock) && r.nextInt(100) < 35)
								l.setBlock(p, air, 3);
							else if (st.getBlock() instanceof DoorBlock db && st.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
								db.setOpen(null, l, st, p, true);
							else if (!house && y == 1 && st.isAir() && l.getBlockState(p.below()).is(Blocks.GRASS_BLOCK) && r.nextInt(6) == 0)
								l.setBlock(p, r.nextBoolean() ? Blocks.FERN.defaultBlockState() : Blocks.GRASS.defaultBlockState(), 3);
						}
						case 3 -> {
							// діри в даху, плющ по стінах, камінь мохом узявся
							if (y > h && x >= hx - 1 && x <= hx + w && z >= hz - 1 && z <= hz + d && !st.isAir() && !st.is(net.minecraft.tags.BlockTags.LOGS)
									&& !st.is(Blocks.CAMPFIRE) && r.nextInt(100) < 14)
								l.setBlock(p, air, 3);
							else if (st.is(Blocks.COBBLESTONE) && r.nextBoolean())
								l.setBlock(p, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
							else if (st.is(Blocks.STONE_BRICKS) && r.nextBoolean())
								l.setBlock(p, Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 3);
							else if (house && !inside && y >= 1 && y <= h && st.isSolidRender(l, p) && r.nextInt(100) < 18)
								for (Direction dir : Direction.Plane.HORIZONTAL) {
									BlockPos v = p.relative(dir);
									if (l.getBlockState(v).isAir() && !insideHouse(b, v)) {
										l.setBlock(v, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(dir.getOpposite()), true), 3);
										break;
									}
								}
						}
						default -> {
							// пустка: ліжка винесли, долівка розбита, всюди павутиння
							if (st.getBlock() instanceof BedBlock)
								l.setBlock(p, air, 2 | 16);
							else if (inside && y == 0 && r.nextInt(5) == 0)
								l.setBlock(p, Blocks.COARSE_DIRT.defaultBlockState(), 3);
							else if (inside && st.isAir() && y >= 1 && y <= h && r.nextInt(14) == 0)
								l.setBlock(p, Blocks.COBWEB.defaultBlockState(), 3);
						}
					}
				}
			}
	}

	private static boolean insideHouse(Building b, BlockPos p) {
		for (int x = b.hx(); x < b.hx() + b.w(); x++)
			for (int z = b.hz(); z < b.hz() + b.d(); z++) {
				BlockPos q = b.local(x, 0, z);
				if (q.getX() == p.getX() && q.getZ() == p.getZ())
					return true;
			}
		return false;
	}

	/** Нова родина приїжджає возом від краю села. */
	private static void arrive(ServerLevel l, Settlement s, SettlementData data, int i, long day) {
		Building b = s.buildings.get(i).withType(BuildingType.HOUSE, false);
		double a = l.random.nextDouble() * Math.PI * 2;
		BlockPos edge = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				s.square().offset((int) (Math.cos(a) * (s.radius + 6)), 0, (int) (Math.sin(a) * (s.radius + 6))));
		if (!l.isLoaded(edge) || !l.getFluidState(edge.below()).isEmpty())
			return;
		s.buildings.set(i, b);
		s.populated.remove(i);
		int before = s.residents.size();
		Growth.ARRIVAL = Growth.safeSpot(l, edge);
		boolean ok = Growth.populate(l, s, i, data);
		Growth.ARRIVAL = null;
		if (!ok) {
			s.buildings.set(i, b.withType(BuildingType.PUSTKA, false));
			return;
		}
		s.extra.remove("A" + i);
		s.extra.putLong("R" + i, day);
		Gossip.witness(l, net.minecraft.world.phys.Vec3.atCenterOf(s.square()), s.radius + 24, "arrive:" + i + ":" + day,
				"До нас нова родина приїхала — возом, з усім добром! Треба б привітати.", Gossip.GLAD);
		// віз із добром: правує господар
		String head = null;
		SettlerEntity father = null;
		for (int k = before; k < s.residents.size(); k++) {
			Resident x = s.residents.get(k);
			if (head == null || !x.female && !x.child)
				head = x.name;
			if (father == null && !x.child && l.getEntity(x.uuid) instanceof SettlerEntity se)
				father = se;
		}
		CartEntity cart = SettlementContent.cart.create(l);
		if (cart != null && father != null) {
			cart.setPair(false);
			cart.cargo().setItem(0, new ItemStack(Items.WHEAT, 16));
			cart.cargo().setItem(1, new ItemStack(Items.WHITE_WOOL, 4));
			cart.moveTo(edge.getX() + 0.5, edge.getY(), edge.getZ() + 0.5, l.random.nextFloat() * 360, 0);
			cart.setLeader(father.getUUID());
			l.addFreshEntity(cart);
			father.setCart(cart.getUUID());
			father.startRiding(cart, true);
		}
		Growth.announce(l, s, "§6До " + s.kindOf() + " " + s.name + " приїхала нова родина — " + head + ". Оселяються в старій хаті, буде лад.");
		data.changed();
	}

	/** Приїхали — лагодять хату (за день, або щойно дійдуть до неї). */
	private static void repair(ServerLevel l, Settlement s, SettlementData data, int i, long day) {
		Building b = s.buildings.get(i);
		BlockPos in = Village.inside(b, s.culture);
		boolean here = day > s.extra.getLong("R" + i) + 1;
		for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(in).inflate(12), e -> e.settlementId() == s.id && e.homeIndex() == i))
			here = true;
		if (!here || !loaded(l, b))
			return;
		// прибрати павутиння й плющ, звести хату наново
		for (int x = -1; x <= b.pw(); x++)
			for (int z = -1; z <= b.pd(); z++)
				for (int y = 0; y <= (CityHouses.row(b.type()) ? CityHouses.MAX_TOP : b.h()) + 12; y++) {
					BlockPos p = b.local(x, y, z);
					BlockState st = l.getBlockState(p);
					if (st.is(Blocks.COBWEB) || st.is(Blocks.VINE))
						l.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				}
		Growth.build(l, s.culture, b, BuildingType.HOUSE, Integer.MAX_VALUE, false);
		s.extra.remove("R" + i);
		s.extra.remove("E" + i);
		s.extra.remove("D" + i);
		l.playSound(null, in, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1F, 1F);
		Growth.announce(l, s, "§6Нова родина " + s.kindIn() + " " + s.name + " полагодила хату — з комина знов іде дим.");
		data.changed();
	}
}
