package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.quest.QuestPresentation;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * «Той, хто стукає вночі» (ігрова версія). Небіжчика поховали в старому родинному склепі під цвинтарем, а над ним
 * поставили хрест. Помер він без сповіді, посварений з ріднею, тож у пом'янику його ім'я закреслили. Тепер щоночі земля
 * над склепом просідає: він вилазить, бреде до рідної хати й стукає у шибку.
 * <p>
 * Свідчення (біти Inquiry): 1 священник, 2 могила, 4 родина, 8 склеп і плита, 16 пом'яник, 32 медальйон повернуто,
 * 64 священник погодився на панахиду, 128 бачив, як стукає, 256 захистив хату свічкою.
 * <p>
 * Фінали: вдень кілок у труні; уночі бій з осикою; панахида — свічка над могилою, коли він прийде.
 */
final class Upyr {
	static final int ASK_KNOCK = 220, GIVE_MEDALLION = 221, ASK_PANAKHYDA = 222;
	static final String KEY = "Upyr";
	private static final String[] NAMES = {"Остап", "Гнат", "Данило", "Семен", "Петро", "Яким", "Мирон", "Лук'ян"};

	private Upyr() {
	}

	static boolean owns(int a) {
		return a >= ASK_KNOCK && a <= ASK_PANAKHYDA;
	}

	static CompoundTag st(Settlement s) {
		return s.extra.getCompound(KEY);
	}

	private static void put(Settlement s, CompoundTag t) {
		s.extra.put(KEY, t);
	}

	@Nullable
	private static BlockPos pos(CompoundTag t, String k) {
		return t.contains(k) ? BlockPos.of(t.getLong(k)) : null;
	}

	static String name(Settlement s) {
		String n = st(s).getString("Name");
		return n.isEmpty() ? "небіжчик" : n;
	}

	private static String first(Settlement s) {
		return name(s).split(" ")[0];
	}

	// ================================================================== будова

	/** Просіла могила, склеп під нею, слід до вікна. Повертає місце хреста або null, якщо світ ще не завантажено. */
	@Nullable
	static BlockPos build(ServerLevel l, Settlement s) {
		CompoundTag old = st(s);
		if (old.getBoolean("Built"))
			return pos(old, "Grave");
		BlockPos g = Fate.pickGrave(l, s);
		if (g == null)
			return null;
		Direction d = Fate.toMound(s), side = d.getClockWise();
		BlockPos m = g.relative(d), m2 = m.relative(d);
		BlockPos vc = m.relative(side.getOpposite(), 2);
		for (int dx = -4; dx <= 4; dx += 8)
			for (int dz = -4; dz <= 4; dz += 8)
				if (!l.isLoaded(vc.offset(dx, -8, dz)) || !l.isLoaded(vc.offset(dx, 0, dz)))
					return null;
		int home = familyHome(s);
		if (home < 0)
			return null;
		Building house = s.buildings.get(home);
		if (!l.isLoaded(house.door()))
			return null;
		CompoundTag t = new CompoundTag();
		t.putInt("Home", home);
		t.putString("Name", NAMES[Math.floorMod(s.seed, NAMES.length)] + " " + surname(s, home));
		t.putInt("Dir", d.get3DDataValue());
		// --- склеп: 5×5×3 усередині, стеля на 4 нижче землі
		int top = g.getY() - 4, floor = g.getY() - 8;
		for (int dx = -3; dx <= 3; dx++)
			for (int dz = -3; dz <= 3; dz++)
				for (int y = floor; y <= top; y++) {
					BlockPos p = new BlockPos(vc.getX() + dx, y, vc.getZ() + dz);
					boolean shell = Math.abs(dx) == 3 || Math.abs(dz) == 3 || y == floor || y == top;
					l.setBlock(p, shell ? vaultStone(l, p, y == floor) : Blocks.AIR.defaultBlockState(), 2);
				}
		// --- лаз: з-під болота до підлоги склепу, драбина по стіні
		for (int y = m.getY() - 2; y > floor; y--) {
			BlockPos p = new BlockPos(m.getX(), y, m.getZ());
			BlockPos wall = p.relative(side);
			if (!l.getBlockState(wall).isSolid())
				l.setBlock(wall, y > top ? Blocks.ROOTED_DIRT.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 2);
			l.setBlock(p, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, side.getOpposite()), 2);
		}
		for (Direction around : Direction.Plane.HORIZONTAL)
			for (int y = m.getY() - 2; y > top; y--) {
				BlockPos p = new BlockPos(m.getX(), y, m.getZ()).relative(around);
				if (around != side && !l.getBlockState(p).isSolid())
					l.setBlock(p, Blocks.DIRT.defaultBlockState(), 2);
			}
		// --- просіла могила: мокра земля, розкидана довкола
		l.setBlock(m.below(), Blocks.MUD.defaultBlockState(), 2);
		l.setBlock(m2.below(), Blocks.MUD.defaultBlockState(), 2);
		for (BlockPos q : new BlockPos[] {m, m2})
			if (l.getBlockState(q).canBeReplaced())
				l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
		for (Direction around : new Direction[] {side, side.getOpposite()})
			for (BlockPos q : new BlockPos[] {m.relative(around).below(), m2.relative(around).below()})
				if (l.getBlockState(q).is(net.minecraft.tags.BlockTags.DIRT) && !l.getBlockState(q).is(Blocks.MUD))
					l.setBlock(q, Blocks.COARSE_DIRT.defaultBlockState(), 2);
		l.setBlock(g, GraveContent.leaningCross.defaultBlockState().setValue(GraveBlocks.Shaped.FACING, d), 2);
		// --- у склепі: домовина, розбитий надгробок з медальйоном, пом'яник на аналої
		BlockPos head = vc.relative(side.getOpposite()).relative(d.getOpposite()).atY(floor + 1);
		GraveBlocks.Coffin.place(l, head, d.getOpposite(), false);
		BlockPos tomb = vc.relative(d, 2).relative(side.getOpposite()).atY(floor + 1);
		l.setBlock(tomb, GraveContent.brokenTomb.defaultBlockState().setValue(GraveBlocks.Shaped.FACING, d.getOpposite()), 2);
		BlockPos lectern = vc.relative(d.getOpposite(), 2).relative(side).atY(floor + 1);
		l.setBlock(lectern, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, d).setValue(LecternBlock.HAS_BOOK, true), 2);
		if (l.getBlockEntity(lectern) instanceof LecternBlockEntity le)
			le.setBook(record(t.getString("Name"), surname(s, home)));
		for (BlockPos c : new BlockPos[] {vc.relative(d, 2).relative(side, 1).atY(floor + 1), vc.relative(d.getOpposite(), 2).relative(side.getOpposite(), 2).atY(floor + 1)})
			l.setBlock(c, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2), 2);
		l.setBlock(vc.relative(d, 2).relative(side.getOpposite(), 2).atY(top - 1), Blocks.COBWEB.defaultBlockState(), 2);
		l.setBlock(vc.relative(side, 1).relative(d, 1).atY(top - 1), Blocks.HANGING_ROOTS.defaultBlockState(), 2);
		l.setBlock(vc.relative(side.getOpposite(), 2).relative(d.getOpposite(), 1).atY(top - 1), Blocks.HANGING_ROOTS.defaultBlockState(), 2);
		t.putLong("Grave", g.asLong());
		t.putLong("Mud", m.asLong());
		t.putLong("Coffin", head.asLong());
		t.putLong("Tomb", tomb.asLong());
		t.putLong("Lectern", lectern.asLong());
		// --- вікно рідної хати й слід до нього
		BlockPos[] win = window(l, house);
		BlockPos stand = win != null ? win[0] : house.door().relative(house.facing());
		if (win != null)
			t.putLong("Glass", win[1].asLong());
		t.putLong("Window", stand.asLong());
		trail(l, m2.relative(d), stand);
		t.putBoolean("Built", true);
		put(s, t);
		return g;
	}

	private static BlockState vaultStone(ServerLevel l, BlockPos p, boolean floor) {
		int k = Math.floorMod(p.getX() * 31 + p.getY() * 17 + p.getZ() * 13, 9);
		if (floor)
			return k < 3 ? Blocks.COBBLESTONE.defaultBlockState() : k < 5 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
		return k < 2 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : k < 4 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
	}

	private static int familyHome(Settlement s) {
		int best = -1;
		for (int i = 0; i < s.buildings.size(); i++) {
			if (s.buildings.get(i).type() != BuildingType.HOUSE)
				continue;
			int adults = 0;
			for (Resident r : s.residents)
				if (r.home == i && !r.dead && !r.child)
					adults++;
			if (adults > 0 && (best < 0 || Math.floorMod(s.seed + i * 7L, 5) == 0))
				best = i;
		}
		return best;
	}

	private static String surname(Settlement s, int home) {
		for (Resident r : s.residents)
			if (r.home == home && !r.dead && r.name.contains(" "))
				return r.name.substring(r.name.indexOf(' ') + 1);
		return "Гнатюк";
	}

	/** [місце під вікном знадвору, шибка]. */
	@Nullable
	private static BlockPos[] window(ServerLevel l, Building b) {
		var box = b.box();
		int y0 = b.door().getY();
		BlockPos far = null;
		BlockPos glassFar = null;
		double best = -1;
		for (int y = y0; y <= y0 + 3; y++)
			for (int x = box.minX(); x <= box.maxX(); x++)
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					BlockPos p = new BlockPos(x, y, z);
					Block bl = l.getBlockState(p).getBlock();
					if (!(bl instanceof IronBarsBlock) && !(bl instanceof GlassBlock) && !(bl instanceof net.minecraft.world.level.block.StainedGlassPaneBlock))
						continue;
					for (Direction dir : Direction.Plane.HORIZONTAL) {
						BlockPos out = p.relative(dir), in = p.relative(dir.getOpposite());
						if (!l.isEmptyBlock(out) || l.getBlockState(in).isSolid())
							continue;
						// знадвору — далі від дверей углиб хати
						BlockPos stand = out;
						for (int k = 0; k < 4 && l.isEmptyBlock(stand.below()); k++)
							stand = stand.below();
						if (!l.isEmptyBlock(stand) || !l.isEmptyBlock(stand.above()) || !l.getBlockState(stand.below()).isSolid())
							continue;
						double score = -stand.distSqr(b.door()) + (dir == b.facing() ? -40 : 0);
						if (far == null || score > best) {
							best = score;
							far = stand;
							glassFar = p;
						}
					}
				}
		return far == null ? null : new BlockPos[] {far, glassFar};
	}

	/** Брудні сліди через крок — від могили до вікна. */
	private static void trail(ServerLevel l, BlockPos from, BlockPos to) {
		int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
		int n = Math.max(Math.abs(dx), Math.abs(dz));
		if (n == 0)
			return;
		Direction dir = Direction.getNearest(dx, 0, dz);
		int placed = 0;
		for (int i = 0; i <= n && placed < 70; i += 2) {
			int x = from.getX() + Math.round(dx * (float) i / n), z = from.getZ() + Math.round(dz * (float) i / n);
			int y0 = Math.round(from.getY() + (to.getY() - from.getY()) * (float) i / n);
			for (int y = y0 + 3; y >= y0 - 4; y--) {
				BlockPos p = new BlockPos(x, y, z);
				BlockState here = l.getBlockState(p);
				if (!(here.isAir() || here.canBeReplaced() && here.getFluidState().isEmpty()))
					continue;
				if (!l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP))
					continue;
				if (!here.isAir() && !here.is(net.minecraft.tags.BlockTags.REPLACEABLE))
					break;
				l.setBlock(p, net.mcreator.mythologyolenchik.forest.ForestItems.TrackBlock.wet(dir, (placed & 1) == 1), 2);
				placed++;
				break;
			}
		}
		BlockState end = l.getBlockState(to);
		if (end.isAir() && l.getBlockState(to.below()).isFaceSturdy(l, to.below(), Direction.UP))
			l.setBlock(to, net.mcreator.mythologyolenchik.forest.ForestItems.TrackBlock.wet(dir, false), 2);
	}

	private static ItemStack record(String name, String surname) {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		CompoundTag tag = book.getOrCreateTag();
		tag.putString("title", "Пом'яник роду " + surname);
		tag.putString("author", "рід " + surname);
		ListTag pages = new ListTag();
		for (String p : new String[] {
				"За упокій роду " + surname + ":\n\nІван, Марія,\nдіти Андрій і Ганна,\nСтепан, Параска,\nОлена.",
				"Тут же записано\n§m" + name + "§r\n\nІм'я закреслене двічі, різким пером.",
				"Приписка іншою рукою:\n«Помер на Зелені свята, без сповіді й не помирившись. Не поминати. Покласти в старий склеп, хай діди його приймуть».",
				"«Медальйон матері не віддав. Хай лежить із ним». Нижче — пляма, наче хтось затер слово."})
			pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(p))));
		tag.put("pages", pages);
		tag.putBoolean("resolved", true);
		return book;
	}

	// ================================================================== щосекунди

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		CompoundTag t = st(s);
		if (!t.getBoolean("Built"))
			return;
		BlockPos mud = pos(t, "Mud"), coffin = pos(t, "Coffin");
		if (mud == null || coffin == null || !l.isLoaded(mud) || !l.isLoaded(coffin))
			return;
		UpyrEntity awake = find(l, t, "Awake"), asleep = find(l, t, "Asleep");
		int hour = Village.hour(l);
		boolean night = hour >= 22 || hour < 5;
		if (night) {
			long nightId = Village.day(l) - (hour < 5 ? 1 : 0);
			if (awake == null && t.getLong("Rose") != nightId + 1 && known(l, s, mud, 72)) {
				t.putLong("Rose", nightId + 1);
				Player near = asleep != null ? l.getNearestPlayer(asleep, 6) : null;
				if (asleep != null && near != null) {
					// хтось чатує в склепі — встає просто з домовини
					GraveBlocks.Coffin.setOpen(l, coffin, true);
					asleep.setPos(asleep.getX(), asleep.getY() + 0.6, asleep.getZ());
					asleep.setState(UpyrEntity.WALK);
					asleep.setTarget(near);
					awake = asleep;
					l.playSound(null, coffin, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.HOSTILE, 1.2F, 0.5F);
				} else {
					if (asleep != null)
						asleep.discard();
					awake = GraveContent.upyr.create(l);
					if (awake != null) {
						Vec3 at = Vec3.atBottomCenterOf(mud).subtract(0, 0.12, 0);
						awake.moveTo(at.x, at.y, at.z, l.random.nextFloat() * 360, 0);
						setup(awake, s, t);
						awake.setState(UpyrEntity.RISE);
						l.addFreshEntity(awake);
						l.playSound(null, mud, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.4F, 0.5F);
						for (ServerPlayer sp : l.players())
							if (sp.blockPosition().closerThan(mud, 40) && s.mysteryKnown.contains(sp.getUUID()))
								sp.displayClientMessage(Component.literal("§4На цвинтарі чвакнула земля. Хтось вилазить з просілої могили..."), true);
					}
				}
				if (awake != null)
					setup(awake, s, t);
				t.remove("Asleep");
				put(s, t);
				data.changed();
			}
			return;
		}
		if (awake != null && hour >= 6 && l.getNearestPlayer(awake, 24) == null)
			awake.discard();
		if (awake == null && asleep == null && !l.getBlockState(coffin).getValue(GraveBlocks.Coffin.OPEN) && l.getNearestPlayer(coffin.getX(), coffin.getY(), coffin.getZ(), 7, false) == null
				&& l.getBlockState(coffin).getBlock() instanceof GraveBlocks.Coffin) {
			UpyrEntity sleeper = GraveContent.upyr.create(l);
			if (sleeper != null) {
				Direction facing = l.getBlockState(coffin).getValue(GraveBlocks.Coffin.FACING);
				Vec3 at = Vec3.atBottomCenterOf(coffin).relative(facing.getOpposite(), 0.5).add(0, 0.1, 0);
				setup(sleeper, s, t);
				sleeper.lieIn(at, facing.getOpposite().toYRot());
				l.addFreshEntity(sleeper);
				t.putUUID("Asleep", sleeper.getUUID());
				put(s, t);
				data.changed();
			}
		}
	}

	private static void setup(UpyrEntity e, Settlement s, CompoundTag t) {
		e.settlement = s.id;
		e.grave = pos(t, "Mud");
		e.window = pos(t, "Window");
		e.setCustomName(Component.literal("§4" + name(s)));
		t.putUUID(e.state() == UpyrEntity.SLEEP ? "Asleep" : "Awake", e.getUUID());
	}

	@Nullable
	private static UpyrEntity find(ServerLevel l, CompoundTag t, String k) {
		if (!t.hasUUID(k))
			return null;
		return l.getEntity(t.getUUID(k)) instanceof UpyrEntity u && u.isAlive() ? u : null;
	}

	private static boolean known(ServerLevel l, Settlement s, BlockPos p, int dist) {
		for (ServerPlayer sp : l.players())
			if (s.mysteryKnown.contains(sp.getUUID()) && sp.blockPosition().closerThan(p, dist))
				return true;
		return false;
	}

	@Nullable
	private static Settlement of(UpyrEntity e) {
		return e.level() instanceof ServerLevel l ? SettlementData.get(l).byId(e.settlement) : null;
	}

	// ================================================================== поведінка (з UpyrEntity)

	static boolean huntable(UpyrEntity e, net.minecraft.world.entity.LivingEntity p) {
		if (!(p instanceof Player pl) || pl.isCreative() || pl.isSpectator() || UpyrEntity.holdsFire(pl))
			return false;
		int h = Village.hour(e.level());
		return (h >= 22 || h < 5) && e.state() == UpyrEntity.WALK;
	}

	static void wander(UpyrEntity e) {
		int h = Village.hour(e.level());
		boolean night = h >= 22 || h < 5;
		if (!night || e.getPersistentData().getLong("WardedUntil") > e.level().getGameTime()) {
			BlockPos g = e.grave;
			if (g == null)
				return;
			Vec3 at = Vec3.atBottomCenterOf(g);
			if (!night && e.position().distanceToSqr(at) < 2.5) {
				e.moveTo(at.x, at.y - 0.12, at.z, e.getYRot(), 0);
				e.setState(UpyrEntity.SINK);
				return;
			}
			if (e.getNavigation().isDone() || e.tickCount % 60 == 0)
				e.getNavigation().moveTo(at.x, at.y, at.z, night ? 0.7 : 0.95);
			return;
		}
		e.goKnock();
	}

	static boolean guarded(Level l, BlockPos window) {
		Settlement s = l instanceof ServerLevel sl ? SettlementData.get(sl).at(window) : null;
		BlockPos glass = s != null ? pos(st(s), "Glass") : null;
		for (BlockPos c : BlockPos.betweenClosed(window.offset(-2, -1, -2), window.offset(2, 3, 2)))
			if (UpyrEntity.litCandle(l.getBlockState(c)))
				return true;
		if (glass != null)
			for (BlockPos c : BlockPos.betweenClosed(glass.offset(-2, -1, -2), glass.offset(2, 1, 2)))
				if (UpyrEntity.litCandle(l.getBlockState(c)))
					return true;
		return false;
	}

	@Nullable
	static BlockPos glassOf(Level l, BlockPos window) {
		Settlement s = l instanceof ServerLevel sl ? SettlementData.get(sl).at(window) : null;
		return s == null ? null : pos(st(s), "Glass");
	}

	static void knocked(UpyrEntity e, int n) {
		Settlement s = of(e);
		if (s == null)
			return;
		ServerLevel l = (ServerLevel) e.level();
		if (n % 2 == 1)
			l.playSound(null, e.blockPosition(), GraveContent.upyrWhisper, SoundSource.HOSTILE, 0.9F, 1F);
		String line = switch (n % 4) {
			case 1 -> "«Відчиніть... це я, " + first(s) + ". Мені холодно».";
			case 2 -> "«Чого не пускаєте? Я ж свій...»";
			case 3 -> "«Мамо... медальйон... віддайте...»";
			default -> "Три удари в шибку. Пауза. Ще три.";
		};
		SettlementData data = SettlementData.get(l);
		for (ServerPlayer sp : l.players())
			if (sp.blockPosition().closerThan(e.blockPosition(), 14)) {
				sp.displayClientMessage(Component.literal("§7Під вікном: §f" + line), true);
				if (s.mysteryKnown.contains(sp.getUUID()))
					Mystery.recordEvidence(sp, s, data, "Inquiry", 128, "Сам бачив: " + first(s) + " стоїть під вікном рідної хати й стукає у шибку.");
			}
	}

	static void warded(UpyrEntity e) {
		Settlement s = of(e);
		e.getPersistentData().putLong("WardedUntil", e.level().getGameTime() + 2400);
		if (s == null)
			return;
		ServerLevel l = (ServerLevel) e.level();
		SettlementData data = SettlementData.get(l);
		for (ServerPlayer sp : l.players())
			if (sp.blockPosition().closerThan(e.blockPosition(), 16)) {
				sp.displayClientMessage(Component.literal("§7Свічка на вікні горить. Упир засичав і поплентався назад до цвинтаря."), true);
				if (s.mysteryKnown.contains(sp.getUUID()))
					Mystery.recordEvidence(sp, s, data, "Inquiry", 256, "Свічка на вікні не пустила його до хати. Але щоночі він вертатиметься.");
			}
	}

	static void stakedAsleep(UpyrEntity e, Player p) {
		e.getPersistentData().putBoolean("StakedAsleep", true);
	}

	static void died(UpyrEntity e, @Nullable ServerPlayer sp) {
		Settlement s = of(e);
		if (s == null || sp == null || s.mystery != Mystery.UPYR || Mystery.solved(s))
			return;
		SettlementData data = SettlementData.get(sp.serverLevel());
		boolean day = e.getPersistentData().getBoolean("StakedAsleep");
		int pay = day ? 80 : 60;
		Economy.award(sp, pay);
		BlockPos coffin = pos(st(s), "Coffin");
		if (coffin != null)
			GraveBlocks.Coffin.setOpen(sp.level(), coffin, false);
		Mystery.finish(sp, s, data, day
				? "Ти знайшов " + first(s) + " вдень у домовині, рум'яного, як живого, і пробив осиковим кілком. Він розсипався на попіл. Склеп засипали."
				: "Уночі ти зупинив " + first(s) + " осиковим кілком. Він розсипався на попіл, а мокрі сліди до ранку висохли.", Economy.format(pay));
	}

	// ================================================================== гравець торкається

	/** Домовина відчиняється: що там видно. Повертає true, якщо відкриття треба скасувати. */
	static boolean coffin(ServerPlayer sp, BlockPos head, boolean open) {
		SettlementData data = SettlementData.get(sp.serverLevel());
		Settlement s = data.at(head);
		if (s == null || s.mystery != Mystery.UPYR || Mystery.solved(s) || !head.equals(pos(st(s), "Coffin")) || open)
			return false;
		UpyrEntity asleep = find(sp.serverLevel(), st(s), "Asleep");
		if (asleep != null) {
			Mystery.recordEvidence(sp, s, data, "Inquiry", 8, "У домовині лежить " + name(s) + ": щоки рум'яні, під нігтями свіжа земля. Удень він спить.");
			sp.displayClientMessage(Component.literal("§7Він спить. Осиковий кілок, поки не стемніло."), true);
		} else {
			sp.displayClientMessage(Component.literal("§7Домовина порожня. На дні — мокра земля й відбитки пальців."), true);
		}
		return false;
	}

	/** ПКМ по блоку. true — подію поглинуто. */
	static boolean use(ServerPlayer sp, BlockPos at, ItemStack held, Settlement s, SettlementData data) {
		if (s.mystery != Mystery.UPYR || Mystery.solved(s) || !s.mysteryKnown.contains(sp.getUUID()))
			return false;
		CompoundTag t = st(s);
		BlockPos grave = pos(t, "Grave"), mud = pos(t, "Mud");
		if (grave == null)
			return false;
		boolean atGrave = at.closerThan(grave, 3) || mud != null && at.closerThan(mud, 2.5);
		if (atGrave && held.is(net.minecraft.tags.ItemTags.CANDLES))
			return remembrance(sp, s, data, held);
		if (atGrave && held.isEmpty()) {
			Mystery.recordEvidence(sp, s, data, "Inquiry", 2, "Хрест похилився, земля над могилою просіла й мокра, хоч дощу не було. Від неї до села тягнуться брудні сліди босих ніг.");
			return false;
		}
		if (at.equals(pos(t, "Tomb"))) {
			boolean first = Mystery.recordEvidence(sp, s, data, "Inquiry", 8,
					"Під могилою — старий склеп роду. На розколотій плиті збито половину напису; вціліло тільки «...рід " + surname(s, t.getInt("Home")) + "».");
			if ((evidence(sp, s) & 32) == 0 && !has(sp, GraveContent.medallion) && (first || held.isEmpty())) {
				sp.getInventory().add(new ItemStack(GraveContent.medallion));
				sp.displayClientMessage(Component.literal("§7Між уламками плити — латунний медальйон з образком на почорнілому шнурку."), false);
			}
			return true;
		}
		if (at.equals(pos(t, "Lectern"))) {
			Mystery.recordEvidence(sp, s, data, "Inquiry", 16, "Пом'яник роду: ім'я " + first(s) + " закреслене. «Помер без сповіді, не помирившись. Не поминати».");
			return false;
		}
		return false;
	}

	private static boolean has(Player p, net.minecraft.world.item.Item item) {
		return p.getInventory().contains(new ItemStack(item));
	}

	private static int evidence(ServerPlayer sp, Settlement s) {
		return s.extra.getCompound("Inquiry").getInt(sp.getUUID().toString());
	}

	private static boolean remembrance(ServerPlayer sp, Settlement s, SettlementData data, ItemStack held) {
		int ev = evidence(sp, s);
		if ((ev & 64) == 0) {
			sp.displayClientMessage(Component.literal("§7Самою свічкою його не втихомирити. Дізнайся, чому його не поминають, і поговори зі священником."), true);
			return true;
		}
		int h = Village.hour(sp.level());
		UpyrEntity awake = find(sp.serverLevel(), st(s), "Awake");
		if (!(h >= 22 || h < 5) || awake == null || !awake.blockPosition().closerThan(sp.blockPosition(), 20)) {
			sp.displayClientMessage(Component.literal("§7Панахиду правлять опівночі, коли він вийде. Дочекайся його біля могили зі свічкою."), true);
			return true;
		}
		if (!sp.isCreative())
			held.shrink(1);
		ServerLevel l = sp.serverLevel();
		BlockPos mud = pos(st(s), "Mud");
		BlockPos cd = pos(st(s), "Grave").relative(Fate.side(s));
		if (l.isEmptyBlock(cd) && Blocks.CANDLE.defaultBlockState().canSurvive(l, cd))
			l.setBlockAndUpdate(cd, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
		awake.setTarget(null);
		awake.getNavigation().stop();
		awake.setState(UpyrEntity.REST);
		l.playSound(null, sp.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1F, 0.5F);
		Economy.award(sp, 100);
		Mystery.finish(sp, s, data, "Родина вписала " + first(s) + " назад до пом'яника, священник відслужив панахиду. Він став на коліна над своєю могилою й розтанув у світлі свічки. Більше ніхто не стукає.",
				Economy.format(100) + " · вдячність родини");
		return true;
	}

	// ================================================================== розмова

	static boolean isFamily(SettlerEntity e, Settlement s) {
		Resident r = s.resident(e.getUUID());
		return r != null && !r.child && r.home == st(s).getInt("Home") && st(s).getBoolean("Built");
	}

	static void options(ServerPlayer sp, SettlerEntity e, Settlement s, ListTag opts) {
		if (s.mystery != Mystery.UPYR || Mystery.solved(s) || !s.mysteryKnown.contains(sp.getUUID()) || e.child())
			return;
		int ev = evidence(sp, s);
		if (isFamily(e, s)) {
			Services.opt(opts, "Про нічний стукіт у вікно", ASK_KNOCK);
			if (has(sp, GraveContent.medallion) && (ev & 32) == 0)
				Services.opt(opts, "Віддати медальйон із склепу", GIVE_MEDALLION);
		}
		if (e.profession() == Profession.PRIEST && (ev & 48) == 48 && (ev & 64) == 0)
			Services.opt(opts, "Попросити відслужити панахиду", ASK_PANAKHYDA);
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		SettlementData data = SettlementData.get(sp.serverLevel());
		Settlement s = data.byId(e.settlementId());
		if (s == null || s.mystery != Mystery.UPYR)
			return;
		String n = first(s);
		String text = switch (a) {
			case ASK_KNOCK -> {
				Mystery.recordEvidence(sp, s, data, "Inquiry", 4, "Родина " + n + " чує щоночі стукіт у шибку й голос небіжчика. Не відчиняють.");
				yield "Щоночі, як проспівають перші півні, хтось тричі стукає в шибку. І голос... " + n + " мій, точнісінько. "
						+ "Ми ж його поховали в дідівському склепі під старим хрестом. Я не відчиняю, Боже борони. Сусідка каже, свічка на вікні його не підпустить.";
			}
			case GIVE_MEDALLION -> {
				if (!has(sp, GraveContent.medallion))
					yield "Нема в тебе нічого такого.";
				removeOne(sp, GraveContent.medallion);
				Mystery.recordEvidence(sp, s, data, "Inquiry", 32, "Медальйон повернуто родині. Вони готові знову поминати " + n + ".");
				yield "Це ж материн медальйон... Ми з ним посварилися за землю, а він помер на Зелені свята без сповіді. "
						+ "Закреслили ми його ім'я, гріх на нас. Я впишу його назад. Іди до священника, хай відслужить панахиду.";
			}
			case ASK_PANAKHYDA -> {
				Mystery.recordEvidence(sp, s, data, "Inquiry", 64, "Священник відслужить панахиду. Треба опівночі стати біля могили з запаленою свічкою.");
				yield "Коли родина простила, то й Бог прийме. Опівночі, як він вийде, стань біля його могили з запаленою свічкою. "
						+ "Я читатиму звідси. Тримай свічку й не тікай.";
			}
			default -> "";
		};
		if (!text.isEmpty())
			Dialogue.open(sp, e, text);
		data.changed();
	}

	private static void removeOne(Player p, net.minecraft.world.item.Item item) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++)
			if (p.getInventory().getItem(i).is(item)) {
				p.getInventory().getItem(i).shrink(1);
				return;
			}
	}

	static String priestTalk(ServerPlayer sp, Settlement s, SettlementData data) {
		Mystery.recordEvidence(sp, s, data, "Inquiry", 1, "Священник: похований " + name(s) + ". Хрест похилився, земля над могилою просідає щоночі.");
		return "Поховали ми " + name(s) + " в старому склепі його роду, під дерев'яним хрестом. Хрест уже похилився, земля просідає, "
				+ "а родина чує вночі стукіт. Оглянь могилу. Подивись, куди ведуть сліди. І розпитай рідних, чому вони мовчать. "
				+ "Звичайне залізо його не візьме, лише осика. А вогню вони бояться.";
	}

	// ================================================================== записник

	static void steps(Settlement s, ServerPlayer player, Consumer<String> add) {
		int ev = evidence(player, s);
		String n = first(s);
		if ((ev & 2) != 0)
			add.accept("Могила просіла, хрест похилився. Брудні сліди ведуть від неї до хати родини.");
		if ((ev & 4) != 0)
			add.accept("Родина " + n + " чує стукіт уночі. Свічка на вікні може його відігнати.");
		if ((ev & 128) != 0)
			add.accept("Бачив, як він стукає у шибку.");
		if ((ev & 8) != 0)
			add.accept("Під могилою старий склеп: домовина, розколота плита. Удень він спить у домовині.");
		if ((ev & 16) != 0)
			add.accept("У пом'янику його ім'я закреслене: не поминати.");
		if ((ev & 32) != 0)
			add.accept("Медальйон повернуто. Родина знову поминатиме його.");
		if ((ev & 64) != 0)
			add.accept("Опівночі стань біля могили з запаленою свічкою, коли він вийде.");
		if (!Mystery.solved(s))
			add.accept("Три шляхи: кілок у домовині вдень, бій з осикою вночі або панахида, якщо родина простить.");
	}

	static void reset(ServerLevel l, Settlement s) {
		CompoundTag t = st(s);
		for (String k : new String[] {"Awake", "Asleep"}) {
			Entity e = t.hasUUID(k) ? l.getEntity(t.getUUID(k)) : null;
			if (e != null)
				e.discard();
		}
		s.extra.remove(KEY);
	}

	static List<String> debug(Settlement s) {
		CompoundTag t = st(s);
		List<String> out = new ArrayList<>();
		out.add("Небіжчик: " + name(s) + ", хата #" + t.getInt("Home"));
		BlockPos c = pos(t, "Coffin");
		if (c != null)
			out.add("Домовина: " + c.toShortString());
		return out;
	}
}
