package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * «Чорна кішка». Вечорами на порозі однієї хати сідає чорна кішка. Перехожі хрестяться, сусіди обходять хату, батьки
 * відкликають дітей, родина зачиняє двері й віконниці. Забобонні гадають, хто помре; тверезі сміються. Знахарка каже:
 * то не смерть — то душа когось із роду, яку забули. Господар згадує, чия; на її хресті — бур'ян. Прибрати, засвітити
 * свічку, а ввечері при свічці пригостити кішку кутею — вона з'їсть, гляне, нявкне й розтане, назвавши себе. Кішка
 * ніколи нікого не вбиває; та як у тій хаті хтось помре своєю смертю — люди скажуть, що прикмета збулася.
 *
 * Стадії (mysteryStage): 0 — до знахарки; 1 — спитати господаря; 2 — прибрати могилу й засвітити свічку; 3 — кутя.
 */
final class BlackCat {
	private BlackCat() {
	}

	static final int ASK_HERB = 200, ASK_HOST = 201, ASK_ADOPT = 202;
	private static final String TAG = "mythology_olenchik_spirit";
	private static final Map<Integer, UUID> CATS = new HashMap<>();
	/** Хто вже відреагував на кішку цього вечора (житель → ніч). */
	private static final Map<UUID, Long> SAID = new HashMap<>();

	private record Reply(UUID who, UUID to, String text, long at) {
	}

	private static final List<Reply> REPLIES = new ArrayList<>();

	static CompoundTag data(Settlement s) {
		if (!s.extra.contains("Cat", Tag.TAG_COMPOUND))
			s.extra.put("Cat", new CompoundTag());
		return s.extra.getCompound("Cat");
	}

	static void reset(ServerLevel l, Settlement s) {
		UUID u = CATS.remove(s.id);
		if (u != null && l.getEntity(u) instanceof Cat c)
			c.discard();
		CompoundTag c = data(s);
		Building b = c.contains("H") ? s.building(c.getInt("H")) : null;
		if (b != null)
			shutters(l, b, c, false);
		s.extra.remove("Cat");
	}

	static boolean present(Settlement s) {
		return CATS.containsKey(s.id);
	}

	// ------------------------------------------------------------------ місце

	static void locate(ServerLevel l, Settlement s) {
		RandomSource r = RandomSource.create(s.seed ^ 0xCA7L);
		List<Integer> houses = new ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if ((b.type() == BuildingType.HOUSE || b.type() == BuildingType.RICH_HOUSE) && !b.reserved() && host(s, i) != null)
				houses.add(i);
		}
		if (houses.isEmpty()) {
			if (s.populated.isEmpty())
				return; // село ще не заселене — спробуємо пізніше
			s.mystery = Mystery.TREASURE;
			return;
		}
		CompoundTag c = data(s);
		int pick = houses.get(r.nextInt(houses.size()));
		// зрідка кішка сідає там, де хтось уже нездужає — і люди потім скажуть, що «знала»
		if (r.nextInt(3) == 0)
			for (Resident x : s.residents)
				if (!x.dead && x.sick >= 0 && houses.contains(x.home)) {
					pick = x.home;
					c.putUUID("Sick", x.uuid);
					break;
				}
		c.putInt("H", pick);
		s.mysteryPos = s.buildings.get(pick).door();
	}

	@Nullable
	static Resident host(Settlement s, int home) {
		Resident best = null;
		for (Resident x : s.residents)
			if (!x.dead && !x.child && x.home == home && (best == null || !best.elder && x.elder))
				best = x;
		return best;
	}

	/** Клітинка перед дверима, надворі. */
	private static BlockPos threshold(ServerLevel l, Settlement s, Building b) {
		BlockPos door = b.door(), in = Village.inside(b, s.culture), best = door;
		double far = -1;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos q = door.relative(d);
			if (!l.getBlockState(q).isAir() && !l.getBlockState(q).canBeReplaced() || !l.getBlockState(q.above()).isAir())
				continue;
			double dd = q.distSqr(in);
			if (dd > far) {
				far = dd;
				best = q;
			}
		}
		return best;
	}

	// ------------------------------------------------------------------ щосекундний тік

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		CompoundTag c = data(s);
		Building b = c.contains("H") ? s.building(c.getInt("H")) : null;
		if (b == null) {
			s.mysteryPos = null;
			return;
		}
		int home = c.getInt("H");
		BlockPos door = threshold(l, s, b);
		int h = Village.hour(l);
		boolean evening = h >= 19 || h < 5;
		Cat cat = CATS.containsKey(s.id) && l.getEntity(CATS.get(s.id)) instanceof Cat k && k.isAlive() ? k : null;
		if (cat == null)
			CATS.remove(s.id);
		if (c.contains("Eat")) {
			eating(l, s, data, c, cat);
			return;
		}
		if (evening && cat == null && l.isPositionEntityTicking(door) && l.getNearestPlayer(door.getX(), door.getY(), door.getZ(), 64, false) != null) {
			cat = spawn(l, s, b, door);
			if (cat != null && !c.getBoolean("Seen")) {
				c.putBoolean("Seen", true);
				data.changed();
			}
			shutters(l, b, c, true);
			Resident hr = host(s, home);
			if (hr != null && l.getEntity(hr.uuid) instanceof SettlerEntity he && he.blockPosition().closerThan(door, 24)) {
				he.say(Omens.pick(l.random, "Зачиняй двері! Знов вона прийшла...", "Віконниці, віконниці зачини! Не дивись на неї.", "Господи, помилуй... Знову сидить."));
				he.gesture(SettlerEntity.G_CROSS);
			}
		} else if (!evening && cat != null) {
			l.sendParticles(ParticleTypes.SMOKE, cat.getX(), cat.getY() + 0.3, cat.getZ(), 10, 0.2, 0.2, 0.2, 0.02);
			cat.discard();
			CATS.remove(s.id);
			cat = null;
		}
		if (!evening && c.contains("Sh") && h >= 6)
			shutters(l, b, c, false);
		if (cat != null) {
			if (!cat.blockPosition().closerThan(door, 1.5)) {
				cat.setInSittingPose(false);
				cat.getNavigation().moveTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5, 0.7);
			} else {
				cat.getNavigation().stop();
				cat.setInSittingPose(true);
				// сидить спиною до дверей — дивиться на вулицю
				Vec3 out = Vec3.atCenterOf(door).subtract(Vec3.atCenterOf(b.door()));
				float yaw = (float) (Mth.atan2(out.z, out.x) * Mth.RAD_TO_DEG) - 90F;
				cat.setYRot(yaw);
				cat.setYHeadRot(yaw);
				cat.yBodyRot = yaw;
			}
			if (l.random.nextInt(14) == 0)
				l.playSound(null, cat.blockPosition(), SoundEvents.CAT_STRAY_AMBIENT, SoundSource.NEUTRAL, 0.7F, 0.75F);
			reactions(l, s, home, cat);
		}
		if (c.getBoolean("Seen") && !evening && h >= 8 && h < 19 && l.getGameTime() / 20 % 25 == 0)
			discussion(l, s, c);
		replies(l);
		if (s.mysteryStage == 2)
			grave(l, s, data, c);
	}

	@Nullable
	private static Cat spawn(ServerLevel l, Settlement s, Building b, BlockPos door) {
		Cat c = EntityType.CAT.create(l);
		if (c == null)
			return null;
		// приходить з вулиці, а не з'являється на порозі
		Vec3 out = Vec3.atCenterOf(door).subtract(Vec3.atCenterOf(b.door()));
		if (out.lengthSqr() < 0.01)
			out = new Vec3(1, 0, 0);
		out = out.normalize().scale(9);
		BlockPos from = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, door.offset((int) out.x, 0, (int) out.z));
		if (Math.abs(from.getY() - door.getY()) > 4)
			from = door;
		c.setVariant(BuiltInRegistries.CAT_VARIANT.getOrThrow(CatVariant.ALL_BLACK));
		c.moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5, l.random.nextFloat() * 360, 0);
		c.addTag(TAG);
		c.getPersistentData().putInt("MOSettlement", s.id);
		c.setPersistenceRequired();
		c.setInvulnerable(true);
		if (!l.addFreshEntity(c))
			return null;
		CATS.put(s.id, c.getUUID());
		return c;
	}

	// ------------------------------------------------------------------ як люди реагують

	private static void reactions(ServerLevel l, Settlement s, int home, Cat cat) {
		long night = Omens.night(l);
		Resident hr = host(s, home);
		String fam = hr == null ? "сусідів" : hr.name;
		for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, cat.getBoundingBox().inflate(7, 3, 7),
				x -> x.settlementId() == s.id && !x.ghost() && !x.corpse() && !x.isSleeping())) {
			Long was = SAID.get(e.getUUID());
			if (was != null && was == night)
				continue;
			SAID.put(e.getUUID(), night);
			if (e.homeIndex() == home) {
				if (!e.child())
					e.say(Omens.pick(l.random, "Іди собі, іди... Нема тут нічого для тебе.", "Знов на нашому порозі. За ким ти прийшла?"));
				e.gesture(SettlerEntity.G_CROSS);
				continue;
			}
			if (e.child()) {
				SettlerEntity parent = null;
				for (SettlerEntity a : l.getEntitiesOfClass(SettlerEntity.class, e.getBoundingBox().inflate(16, 4, 16),
						x -> x.settlementId() == s.id && !x.child() && !x.ghost() && !x.corpse() && !x.isSleeping()))
					if (parent == null || a.homeIndex() == e.homeIndex() && parent.homeIndex() != e.homeIndex())
						parent = a;
				if (parent != null) {
					parent.say(e.personName() + "! Ану геть від тієї кішки! Ходи сюди, кажу!");
					parent.gesture(SettlerEntity.G_SCOLD);
					parent.lookAtFor(e, 60);
				}
				e.scare(120);
				continue;
			}
			e.lookAtFor(cat, 50);
			e.gesture(SettlerEntity.G_CROSS);
			boolean sup = Omens.superstitious(e);
			e.say(sup ? Omens.pick(l.random, "Свят-свят... Чорна кішка на порозі в " + fam + ". Не к добру.", "Ой лишенько, знов вона. Хтось там помре, от побачите.")
					: Omens.pick(l.random, "Кис-кис... Ну й чорна ж. Чия вона?", "Знову та кішка. Голодна, мабуть."));
			if (sup)
				e.scare(80);
			Gossip.witness(l, cat.position(), 10, "cat:" + s.id + ":" + night, "На порозі в " + fam + " знову сидить чорна кішка. Люди хрестяться й обходять ту хату.", Gossip.SHOCK);
		}
	}

	/** Удень: забобонний каже про смерть, тверезий заперечує. */
	private static void discussion(ServerLevel l, Settlement s, CompoundTag c) {
		Resident hr = host(s, c.getInt("H"));
		String fam = hr == null ? "тих" : hr.name;
		Resident sick = c.hasUUID("Sick") ? s.resident(c.getUUID("Sick")) : null;
		for (net.minecraft.server.level.ServerPlayer sp : l.players()) {
			if (!sp.blockPosition().closerThan(s.center, s.radius + 40))
				continue;
			List<SettlerEntity> near = l.getEntitiesOfClass(SettlerEntity.class, sp.getBoundingBox().inflate(24, 6, 24),
					x -> x.settlementId() == s.id && !x.child() && !x.ghost() && !x.corpse() && !x.isSleeping() && x.homeIndex() != c.getInt("H"));
			for (SettlerEntity a : near) {
				if (!Omens.superstitious(a))
					continue;
				for (SettlerEntity b : near)
					if (b != a && !Omens.superstitious(b) && b.distanceToSqr(a) < 36) {
						String say = sick != null && !sick.dead && sick.sick >= 0 && l.random.nextBoolean()
								? sick.name + " он лежить, хворіє. А кішка — на їхньому порозі. Я ж казала!"
								: Omens.pick(l.random, "Кішка в " + fam + " на порозі вже котрий вечір. Хтось у них помре, от побачиш.",
										"Моя баба казала: чорна кішка на порозі — домовина в хаті.", "Хто ж у них перший — старий чи мала? Ой, лишенько...");
						String back = sick != null && !sick.dead && sick.sick >= 0 && say.startsWith(sick.name)
								? "Хворіє, бо застудилась. Знахарка вилікує — от і все."
								: Omens.pick(l.random, "Та годі. Кішка — то кішка. Мишей ловить, от і сидить.", "Не накликай. Люди живуть, як жили.",
										"Хтось помре, бо всі колись помремо. Кішка тут ні до чого.");
						a.say(say);
						a.gesture(SettlerEntity.G_WHISPER);
						a.lookAtFor(b, 120);
						b.lookAtFor(a, 120);
						REPLIES.add(new Reply(b.getUUID(), a.getUUID(), back, l.getGameTime() + 90));
						return;
					}
			}
		}
	}

	private static void replies(ServerLevel l) {
		for (Iterator<Reply> it = REPLIES.iterator(); it.hasNext();) {
			Reply r = it.next();
			if (l.getGameTime() < r.at())
				continue;
			it.remove();
			if (l.getEntity(r.who()) instanceof SettlerEntity b) {
				b.say(r.text());
				b.gesture(SettlerEntity.G_DISMISS);
			}
		}
	}

	// ------------------------------------------------------------------ могила предка

	private static void grave(ServerLevel l, Settlement s, SettlementData data, CompoundTag c) {
		if (!c.contains("G"))
			return;
		BlockPos g = BlockPos.of(c.getLong("G"));
		if (!l.isLoaded(g))
			return;
		if (c.getBoolean("NeedWeeds")) {
			c.remove("NeedWeeds");
			long[] w = weeds(l, g);
			c.putLongArray("Wd", w);
			data.changed();
		}
		int left = 0;
		for (long w : c.getLongArray("Wd"))
			if (l.getBlockState(BlockPos.of(w)).getBlock() instanceof BushBlock)
				left++;
		boolean candle = candleNear(l, g, 2);
		if (left > 0 || !candle)
			return;
		s.mysteryStage = 3;
		data.changed();
		l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, g.getX() + 0.5, g.getY() + 1.2, g.getZ() + 0.5, 6, 0.2, 0.3, 0.2, 0.005);
		for (ServerPlayer sp : l.players())
			if (s.mysteryKnown.contains(sp.getUUID()) && sp.blockPosition().closerThan(g, 24)) {
				sp.displayClientMessage(Component.literal("§7Могилу прибрано, свічка горить. Тепер — увечері до кішки: свічку поруч і миску куті."), false);
				VillageNet.syncJournal(sp);
			}
	}

	private static long[] weeds(ServerLevel l, BlockPos g) {
		List<Long> out = new ArrayList<>();
		BlockState[] kinds = {Blocks.GRASS.defaultBlockState(), Blocks.FERN.defaultBlockState(), Blocks.DEAD_BUSH.defaultBlockState()};
		int k = 0;
		for (BlockPos q : BlockPos.betweenClosed(g.offset(-2, -1, -2), g.offset(2, 1, 2))) {
			if (out.size() >= 7 || q.getX() == g.getX() && q.getZ() == g.getZ())
				continue;
			if (!l.getBlockState(q).isAir() || !l.getBlockState(q.below()).is(BlockTags.DIRT) || l.random.nextInt(3) == 0)
				continue;
			l.setBlock(q, kinds[k++ % kinds.length], 3);
			out.add(q.asLong());
		}
		return out.stream().mapToLong(Long::longValue).toArray();
	}

	static boolean candleNear(ServerLevel l, BlockPos c, int r) {
		for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, 2, r))) {
			BlockState st = l.getBlockState(q);
			if (st.getBlock() instanceof CandleBlock && st.getValue(CandleBlock.LIT))
				return true;
		}
		return false;
	}

	/** Чия душа: родинний хрест цієї хати (як нема — давній хрест «переписуємо» на їхній рід). */
	private static void ancestor(ServerLevel l, Settlement s, CompoundTag c, int home) {
		List<Ancestors.Anc> anc = Ancestors.list(s);
		int pick = -1;
		for (int i = 0; i < anc.size(); i++)
			if (anc.get(i).home() == home) {
				pick = i;
				break;
			}
		if (pick < 0 && !anc.isEmpty()) {
			pick = l.random.nextInt(anc.size());
			((CompoundTag) s.extra.getList("Anc", Tag.TAG_COMPOUND).get(pick)).putInt("H", home);
		}
		if (pick >= 0) {
			Ancestors.Anc a = anc.get(pick);
			c.putString("AN", a.name());
			c.putBoolean("AF", a.female());
			c.putInt("AI", pick);
			c.putLong("G", a.pos().asLong());
			c.putBoolean("NeedWeeds", true);
			return;
		}
		for (Resident x : s.residents)
			if (x.dead && x.home == home && x.buried && x.grave != null) {
				c.putString("AN", x.name);
				c.putBoolean("AF", x.female);
				c.putInt("AI", -1);
				c.putLong("G", x.grave.asLong());
				c.putBoolean("NeedWeeds", true);
				return;
			}
		// хреста не знайшлося — лишається тільки пригостити
		boolean f = l.random.nextBoolean();
		c.putString("AN", PeopleNames.first(s.culture, f, l.random));
		c.putBoolean("AF", f);
		c.putInt("AI", -1);
	}

	// ------------------------------------------------------------------ кутя

	static boolean feed(ServerPlayer sp, Entity target, ItemStack st, SettlementData data) {
		if (!(target instanceof Cat cat) || !target.getTags().contains(TAG))
			return false;
		Settlement s = data.byId(cat.getPersistentData().getInt("MOSettlement"));
		if (s == null || s.mystery != Mystery.BLACK_CAT || Mystery.solved(s))
			return false;
		CompoundTag c = data(s);
		if (c.contains("Eat"))
			return true;
		Mystery.learn(sp, s, data);
		if (!st.is(DecorBlocks.KUTIA)) {
			boolean fish = st.is(Items.COD) || st.is(Items.SALMON) || st.is(Items.COOKED_COD) || st.is(Items.COOKED_SALMON) || st.is(SettlementContent.taranya);
			if (fish && c.getBoolean("Adopt")) {
				if (!sp.isCreative())
					st.shrink(1);
				cat.getNavigation().stop();
				cat.setPersistenceRequired();
				cat.removeTag(TAG);
				cat.setCustomName(Component.literal("Вуглинка"));
				cat.setInSittingPose(false);
				Building home = s.building(c.getInt("H"));
				if (home != null) {
					shutters(sp.serverLevel(), home, c, false);
					cat.restrictTo(home.door(), 14);
				}
				CATS.remove(s.id);
				c.putLong("SolvedDay", Village.day(sp.level()));
				sp.serverLevel().playSound(null, cat.blockPosition(), SoundEvents.CAT_PURR, SoundSource.NEUTRAL, .8F, 1F);
				Mystery.finish(sp, s, data, "Після догляду за могилою родина залишила кішку у дворі. Вуглинка прийняла рибу з рук.");
				return true;
			}
			sp.displayClientMessage(Component.literal(fish ? "§8Кішка понюхала рибу й відвернулась. Не того вона чекає."
					: "§8Кішка дивиться на тебе жовтими очима й не дається погладити."), true);
			return true;
		}
		ServerLevel l = sp.serverLevel();
		if (s.mysteryStage < 3) {
			String why = switch (s.mysteryStage) {
				case 0 -> "Чогось бракує... Може, знахарка знає, чого вона хоче.";
				case 1 -> "Треба спершу дізнатися, чия це душа. Спитай господарів хати.";
				default -> "Могила її недоглянута. Спершу — туди.";
			};
			sp.displayClientMessage(Component.literal("§8Кішка понюхала кутю й відійшла. " + why), false);
			return true;
		}
		if (!candleNear(l, cat.blockPosition(), 4)) {
			sp.displayClientMessage(Component.literal("§8Кішка сіла біля миски, але не їсть. Поминальну кутю їдять при свічці — постав поруч запалену."), false);
			return true;
		}
		if (!sp.isCreative()) {
			st.shrink(1);
			ItemStack bowl = new ItemStack(Items.BOWL);
			if (!sp.getInventory().add(bowl))
				sp.drop(bowl, false);
		}
		c.putLong("Eat", l.getGameTime());
		c.putUUID("By", sp.getUUID());
		cat.getNavigation().stop();
		cat.setInSittingPose(true);
		sp.displayClientMessage(Component.literal("§7Кішка нахилилась до куті й їсть — повільно, наче людина за поминальним столом..."), false);
		return true;
	}

	private static void eating(ServerLevel l, Settlement s, SettlementData data, CompoundTag c, @Nullable Cat cat) {
		ServerPlayer sp = c.hasUUID("By") ? (ServerPlayer) l.getPlayerByUUID(c.getUUID("By")) : null;
		if (cat == null || sp == null) {
			c.remove("Eat");
			return;
		}
		long t = (l.getGameTime() - c.getLong("Eat")) / 20;
		cat.getNavigation().stop();
		if (t < 5) {
			cat.setInSittingPose(true);
			cat.setXRot(30);
			l.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(DecorBlocks.KUTIA)), cat.getX(), cat.getY() + 0.3, cat.getZ(), 3, 0.1, 0.05, 0.1, 0.02);
			l.playSound(null, cat.blockPosition(), SoundEvents.CAT_EAT, SoundSource.NEUTRAL, 0.6F, 0.8F);
			return;
		}
		Vec3 d = sp.position().subtract(cat.position());
		float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
		cat.setYRot(yaw);
		cat.setYHeadRot(yaw);
		cat.yBodyRot = yaw;
		cat.setXRot(-10);
		if (t == 5) {
			l.playSound(null, cat.blockPosition(), SoundEvents.CAT_AMBIENT, SoundSource.NEUTRAL, 0.9F, 0.7F);
			return;
		}
		if (t == 7) {
			l.playSound(null, cat.blockPosition(), SoundEvents.CAT_PURREOW, SoundSource.NEUTRAL, 1F, 0.75F);
			l.sendParticles(ParticleTypes.SOUL, cat.getX(), cat.getY() + 0.4, cat.getZ(), 6, 0.2, 0.2, 0.2, 0.01);
			return;
		}
		if (t < 9)
			return;
		// розтає
		c.remove("Eat");
		l.sendParticles(ParticleTypes.SOUL, cat.getX(), cat.getY() + 0.5, cat.getZ(), 40, 0.3, 0.6, 0.3, 0.03);
		l.sendParticles(ParticleTypes.CLOUD, cat.getX(), cat.getY() + 0.3, cat.getZ(), 12, 0.2, 0.2, 0.2, 0.01);
		l.playSound(null, cat.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.NEUTRAL, 1.2F, 0.9F);
		cat.discard();
		CATS.remove(s.id);
		String name = c.getString("AN");
		boolean f = c.getBoolean("AF");
		sp.displayClientMessage(Component.literal("§7Тихий голос, наче з-під землі: §f«Дякую, дитино... Я — " + name + ". Скажи моїм: я не гнівал" + (f ? "ась" : "ся")
				+ ", я лиш скучал" + (f ? "а" : "") + ". Тепер піду спокійно.»"), false);
		Building b = s.building(c.getInt("H"));
		if (b != null)
			shutters(l, b, c, false);
		c.putLong("SolvedDay", Village.day(l));
		Economy.award(sp, 80);
		drop(l, sp.blockPosition(), new ItemStack(Items.AMETHYST_SHARD, 3));
		sp.addEffect(new MobEffectInstance(MobEffects.LUCK, 20 * 1200, 0));
		Mystery.finish(sp, s, data, "Душа " + name + " знайшла спокій. Чорна кішка більше не приходить.", Economy.format(80) + " · 3 уламки аметисту");
		Gossip.witness(l, Vec3.atCenterOf(s.mysteryPos), 40, "catgone:" + s.id, "Кажуть, чорна кішка з'їла поминальну кутю й розтала, як туман. Чи то душа " + name
				+ " була, чи кішка просто наїлась — хто його знає.", Gossip.CALM);
		thank(l, s, c, sp);
		visit(l, s, c);
	}

	private static void thank(ServerLevel l, Settlement s, CompoundTag c, ServerPlayer sp) {
		Resident hr = host(s, c.getInt("H"));
		if (hr != null && l.getEntity(hr.uuid) instanceof SettlerEntity he && he.distanceToSqr(sp) < 32 * 32) {
			he.sayTo(sp.getUUID(), "Дякую тобі... Ми й забули про " + (c.getBoolean("AF") ? "неї" : "нього") + ", грішні. Тепер ходитимемо, свічку ставитимемо.");
			he.feel(Emotions.JOY, 200);
			he.gesture(SettlerEntity.G_HEART);
			c.putBoolean("Thanked", true);
		}
	}

	/** Назавтра родина йде на могилку. */
	private static void visit(ServerLevel l, Settlement s, CompoundTag c) {
		if (!c.contains("G"))
			return;
		long day = Village.day(l) + 1;
		BlockPos g = BlockPos.of(c.getLong("G"));
		List<Resident> fam = new ArrayList<>();
		for (Resident x : s.residents)
			if (!x.dead && !x.child && x.home == c.getInt("H"))
				fam.add(x);
		if (fam.isEmpty())
			return;
		long from = Folk.at(day, 10, 30), until = from + 1200;
		Resident a = fam.get(0);
		if (!s.folk.free(a.uuid, from, until))
			return;
		Folk.Meet m = s.folk.add(Folk.M_GRAVE, a.uuid, fam.size() > 1 && s.folk.free(fam.get(1).uuid, from, until) ? fam.get(1).uuid : null, g, from, until);
		m.item = c.getInt("AI") >= 0 ? "anc:" + c.getInt("AI") : "";
	}

	private static void drop(ServerLevel l, BlockPos p, ItemStack st) {
		ItemEntity e = new ItemEntity(l, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, st);
		e.setDefaultPickUpDelay();
		l.addFreshEntity(e);
	}

	// ------------------------------------------------------------------ двері й віконниці

	private static boolean window(BlockState st) {
		return st.getBlock() instanceof IronBarsBlock && !st.is(Blocks.IRON_BARS) || st.getBlock() instanceof AbstractGlassBlock;
	}

	/** Зачинити (віконницю — на вікно, двері — на клямку) або відчинити, як було. */
	static void shutters(ServerLevel l, Building b, CompoundTag c, boolean close) {
		BoundingBox box = b.box();
		if (!close) {
			for (Tag t0 : c.getList("Sh", Tag.TAG_COMPOUND)) {
				CompoundTag t = (CompoundTag) t0;
				BlockPos o = BlockPos.of(t.getLong("O")), a = BlockPos.of(t.getLong("A")), z = BlockPos.of(t.getLong("Z"));
				if (l.getBlockState(o).getBlock() instanceof TrapDoorBlock)
					l.setBlock(o, Blocks.AIR.defaultBlockState(), 3);
				if (l.getBlockState(a).isAir())
					l.setBlock(a, NbtUtils.readBlockState(l.holderLookup(Registries.BLOCK), t.getCompound("SA")), 3);
				if (l.getBlockState(z).isAir())
					l.setBlock(z, NbtUtils.readBlockState(l.holderLookup(Registries.BLOCK), t.getCompound("SZ")), 3);
			}
			if (c.contains("Sh"))
				l.playSound(null, b.door(), SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1F);
			c.remove("Sh");
			return;
		}
		if (c.contains("Sh"))
			return;
		ListTag sh = new ListTag();
		for (BlockPos q : BlockPos.betweenClosed(box.minX() - 1, box.minY() + 1, box.minZ() - 1, box.maxX() + 1, box.minY() + 5, box.maxZ() + 1)) {
			BlockState st = l.getBlockState(q);
			if (st.getBlock() instanceof DoorBlock door && st.getValue(DoorBlock.OPEN) && st.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
				door.setOpen(null, l, st, q.immutable(), false);
				continue;
			}
			if (!window(st))
				continue;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos o = q.relative(d), a = o.relative(d.getClockWise()), z = o.relative(d.getCounterClockWise());
				BlockState sa = l.getBlockState(a), sz = l.getBlockState(z);
				if (!l.getBlockState(o).isAir() || !(sa.getBlock() instanceof TrapDoorBlock) || !(sz.getBlock() instanceof TrapDoorBlock) || !sa.getValue(TrapDoorBlock.OPEN))
					continue;
				CompoundTag t = new CompoundTag();
				t.putLong("O", o.asLong());
				t.putLong("A", a.asLong());
				t.putLong("Z", z.asLong());
				t.put("SA", NbtUtils.writeBlockState(sa));
				t.put("SZ", NbtUtils.writeBlockState(sz));
				sh.add(t);
				l.setBlock(a, Blocks.AIR.defaultBlockState(), 3);
				l.setBlock(z, Blocks.AIR.defaultBlockState(), 3);
				// панель відчиненого люка лягає з протилежного до FACING боку — тобто просто на вікно
				l.setBlock(o, sa.setValue(TrapDoorBlock.FACING, d).setValue(TrapDoorBlock.OPEN, true), 3);
				break;
			}
		}
		if (!sh.isEmpty()) {
			c.put("Sh", sh);
			l.playSound(null, b.door(), SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1F, 0.8F);
		}
	}

	// ------------------------------------------------------------------ план дня жителів

	@Nullable
	static SettlerEntity.Plan adjust(ServerLevel l, SettlerEntity e, Settlement s, @Nullable SettlerEntity.Plan p) {
		if (p == null || !present(s))
			return p;
		CompoundTag c = data(s);
		Building b = s.building(c.getInt("H"));
		if (b == null)
			return p;
		int h = Village.hour(l);
		if (e.homeIndex() == c.getInt("H")) {
			// родина сидить удома, молиться при свічці; спати лягає як завжди
			if (h >= 19 && h < 23 && !p.sleep())
				return new SettlerEntity.Plan(Village.inside(b, s.culture), e.child() ? SettlerEntity.IDLE : SettlerEntity.PRAY, 0.9F, Items.AIR, false, false);
			return p;
		}
		BlockPos door = b.door();
		if (!p.pos().closerThan(door, 7))
			return p;
		// сусіди обходять ту хату десятою дорогою
		Vec3 away = Vec3.atCenterOf(p.pos()).subtract(Vec3.atCenterOf(door));
		if (away.horizontalDistanceSqr() < 0.5)
			away = e.position().subtract(Vec3.atCenterOf(door));
		if (away.horizontalDistanceSqr() < 0.5)
			away = new Vec3(1, 0, 0);
		away = new Vec3(away.x, 0, away.z).normalize().scale(10);
		BlockPos to = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, door.offset((int) away.x, 0, (int) away.z));
		return new SettlerEntity.Plan(to, p.act() == SettlerEntity.SLEEP ? SettlerEntity.IDLE : p.act(), p.speed(), p.hand(), false, false);
	}

	// ------------------------------------------------------------------ розмови

	static void options(ServerLevel l, ServerPlayer sp, SettlerEntity e, Settlement es, Settlement s, ListTag opts) {
		if (Mystery.solved(s))
			return;
		if (s.mysteryStage == 0 && Znakharka.is(l, s, e))
			Services.opt(opts, "Про чорну кішку" + (es == s ? "" : " " + s.kindIn() + " " + s.name), ASK_HERB);
		if (s.mysteryStage >= 3 && (s.seed & 1L) == 0 && es == s && e.homeIndex() == data(s).getInt("H")
				&& !e.child() && !data(s).getBoolean("Adopt"))
			Services.opt(opts, "Залишити кішку в родині", ASK_ADOPT);
		if (s.mysteryStage == 1 && es == s && e.homeIndex() == data(s).getInt("H") && !e.child())
			Services.opt(opts, "Чия то душа — кішка на вашому порозі?", ASK_HOST);
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		for (Settlement s : data.all()) {
			if (s.mystery != Mystery.BLACK_CAT || Mystery.solved(s) || !s.mysteryKnown.contains(sp.getUUID()))
				continue;
			CompoundTag c = data(s);
			if (a == ASK_HERB && s.mysteryStage == 0 && Znakharka.is(l, s, e)) {
				Resident hr = host(s, c.getInt("H"));
				s.mysteryStage = 1;
				data.changed();
				VillageNet.syncJournal(sp);
				Dialogue.open(sp, e, (e.settlementId() == s.id ? "" : "Із " + s.name + ", кажеш? Чула, чула... ")
						+ "Люди кажуть — чорна кішка смерть кличе. Дурниці. Кішка смерті не кличе: то душа когось із їхнього роду. Забули її свої — от і сидить на порозі, жде."
						+ " Спитай " + (hr == null ? "господарів" : hr.name) + ", чия то душа. Прибери на могилі, засвіти свічку — а тоді ввечері пригости кішку кутею, при свічці."
						+ " Кутя — поминальна страва, душа її знає. Пшениця, тертий мак, мед — і в миску. Тільки не бий кішку: то гріх великий.");
				return;
			}
			if (a == ASK_ADOPT && s.mysteryStage >= 3 && (s.seed & 1L) == 0 && e.settlementId() == s.id
					&& e.homeIndex() == c.getInt("H") && !e.child()) {
				c.putBoolean("Adopt", true);
				data.changed();
				VillageNet.syncJournal(sp);
				Dialogue.open(sp, e, "Після того, як ми прибрали могилу, вона перестала дряпати вікно. Діти просять лишити її. Спробуй пригостити рибою, як прийде ввечері.");
				return;
			}
			if (a == ASK_HOST && s.mysteryStage == 1 && e.settlementId() == s.id && e.homeIndex() == c.getInt("H")) {
				ancestor(l, s, c, c.getInt("H"));
				String name = c.getString("AN");
				boolean f = c.getBoolean("AF");
				s.mysteryStage = c.contains("G") ? 2 : 3;
				data.changed();
				VillageNet.syncJournal(sp);
				e.gesture(SettlerEntity.G_SCRATCH);
				Dialogue.open(sp, e, "Душа?.. Кішка?.. (довго мовчить) Та це ж, мабуть, " + (f ? "баба" : "дід") + " наш" + (f ? "а" : "") + " — " + name + ". " + (f ? "Вона" : "Він")
						+ " кішок любив" + (f ? "ла" : "") + ", усе з рук годував" + (f ? "ла" : "") + ". "
						+ (c.contains("G") ? "Як поховали — ніхто й не ходив до " + (f ? "неї" : "нього") + ". Хрест, мабуть, бур'яном заріс... Гріх наш."
								: "А де " + (f ? "її" : "його") + " могила — вже й не знаю. Пом'янути б хоч...")
						+ (c.contains("G") ? " Шукай хрест на цвинтарі за святинею." : ""));
				return;
			}
		}
		Dialogue.open(sp, e, "Про що ти? Не розумію.");
	}

	@Nullable
	static String talk(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data) {
		CompoundTag c = data(s);
		ServerLevel l = sp.serverLevel();
		if (Mystery.solved(s)) {
			if (e.homeIndex() == c.getInt("H") && !e.child() && !c.getBoolean("Thanked")) {
				c.putBoolean("Thanked", true);
				data.changed();
				e.gesture(SettlerEntity.G_HEART);
				return "Дякую тобі за " + c.getString("AN") + ". Ми тепер ходимо на могилку, свічку ставимо. Наче й у хаті світліше стало.";
			}
			return null;
		}
		Mystery.learn(sp, s, data);
		if (e.homeIndex() == c.getInt("H") && !e.child())
			return "Не питай... Знов та кішка на порозі. Ми вже й віконниці зачиняємо, і двері на засув. Хто ж із нас?.. Господи, помилуй.";
		if (s.mysteryStage == 0)
			return s.mystery.rumor + " " + Znakharka.where(l, s);
		return null;
	}

	static void gossip(SettlerEntity e, Settlement s, List<String> lines, RandomSource r) {
		CompoundTag c = data(s);
		Resident hr = host(s, c.getInt("H"));
		String fam = hr == null ? "тих" : hr.name;
		boolean sup = Omens.superstitious(e);
		long day = Village.day(e.level());
		if (c.getBoolean("Omen") && day - c.getLong("OmenDay") <= 7) {
			String line = sup ? "Казала ж я — недарма та кішка на порозі в " + fam + " сиділа. От і поховали..." : "Хворіла людина довго — от і відійшла. А на кішку всі тепер валять.";
			lines.add(line);
			lines.add(line);
		}
		if (Mystery.solved(s)) {
			if (c.contains("SolvedDay") && day - c.getLong("SolvedDay") <= 7) {
				String an = c.getString("AN");
				String line = sup ? Omens.pick(r, "Кажуть, то душа " + an + " була. Нагодували кутею — і пішла. Хто його знає...", "Я своїм кажу: до могилок ходіть, бо й до нас прийде.")
						: Omens.pick(r, "Наїлась кішка куті — та й пішла собі. А ви вже й душу вигадали.", "Ну, могилку хоч прибрали — і то добре діло.");
				lines.add(line);
				lines.add(line);
			}
			return;
		}
		if (!c.getBoolean("Seen"))
			return;
		String line = sup ? Omens.pick(r, "Чорна кішка в " + fam + " на порозі — хтось у них помре, от побачиш.", "Я ту хату тепер обходжу. І дітям не велю.")
				: Omens.pick(r, "Кажуть, кішка — до смерті. А я кажу: кішка — до мишей.", "Розвели баби страхіття через кішку. Нагодували б — та й по всьому.");
		lines.add(line);
		lines.add(line);
	}

	/** Хтось у хаті з кішкою помер своєю смертю — люди скажуть, що прикмета збулася. */
	static void died(ServerLevel l, Settlement s, Resident x) {
		if (!s.extra.contains("Cat"))
			return;
		CompoundTag c = data(s);
		if (x.home != c.getInt("H") || !c.getBoolean("Seen"))
			return;
		long day = Village.day(l);
		if (Mystery.solved(s) && (!c.contains("SolvedDay") || day - c.getLong("SolvedDay") > 7))
			return;
		c.putBoolean("Omen", true);
		c.putLong("OmenDay", day);
		Building b = s.building(x.home);
		if (b != null)
			Gossip.witness(l, Vec3.atCenterOf(b.door()), 48, "catomen:" + s.id, "Відійш" + (x.female ? "ла " : "ов ") + x.name + "... А чорна кішка ж сиділа на їхньому порозі. Одні кажуть — знала, інші — збіг.",
					Gossip.SAD);
	}

	// ------------------------------------------------------------------ записник

	static void steps(Settlement s, Consumer<String> add) {
		CompoundTag c = data(s);
		if (s.mysteryStage >= 1 && s.mysteryStage < Mystery.SOLVED)
			add.accept("Знахарка: то не смерть, а душа когось із роду господарів. Спитати в господарів, чия.");
		if (s.mysteryStage >= 2 && s.mysteryStage < Mystery.SOLVED && c.contains("G")) {
			BlockPos g = BlockPos.of(c.getLong("G"));
			add.accept("Це " + c.getString("AN") + ". Вирвати бур'ян біля хреста (" + g.getX() + ", " + g.getZ() + ") і засвітити там свічку.");
		}
		if (s.mysteryStage == 3)
			add.accept("Увечері, коли кішка на порозі, поставити поруч запалену свічку й пригостити її кутею (пшениця, тертий мак, мед, миска).");
	}

	static String journal(Settlement s) {
		CompoundTag c = data(s);
		return switch (s.mysteryStage) {
			case 0 -> s.mystery.task;
			case 1 -> "Спитати в господарів хати з кішкою, чия то душа.";
			case 2 -> c.contains("G") ? "Прибрати бур'ян на хресті " + c.getString("AN") + " (" + BlockPos.of(c.getLong("G")).getX() + ", " + BlockPos.of(c.getLong("G")).getZ()
					+ ") і засвітити свічку." : "Пригостити кішку кутею при свічці.";
			default -> "Увечері пригостити кішку кутею, коли поруч горить свічка (душа — " + c.getString("AN") + ").";
		};
	}
}
