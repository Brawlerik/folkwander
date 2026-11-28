package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.home.MouseEntity;
import net.mcreator.mythologyolenchik.home.MouseHoleBlock;
import net.mcreator.mythologyolenchik.home.MousetrapBlock;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Миші в селі. Зрідка (раз на кілька днів, рідше, коли по хатах ходять коти) в якійсь хаті чи шинку заводиться нора
 * (MouseHoleBlock біля дерев'яної чи мазаної стіни). Люди на мишей реагують по-своєму: хтось просто покаже пальцем,
 * боязкий — скрикне й відсахнеться, запальний — кинеться з ногою «а киш!», дитина — побіжить ловити, шинкар — шикає,
 * щоб гості не побачили (а гості регочуть). Господар знаходить нору: оглядає, закладає її (стук, пилюка),
 * інколи ще й ставить мишоловку — і наступного дня перевіряє: «Попалася!» — і прибирає.
 * Стан — у s.extra["Mice"]: Holes (нора: Pos, B — будівля, Seen — бачили мишу), Traps (Pos, Day), Had (будівлі, де вже були), Quiet (день, до якого тихо).
 */
public final class VillageMice {
	private VillageMice() {
	}

	// ================================================================== стан

	private static CompoundTag state(Settlement s) {
		if (!s.extra.contains("Mice", Tag.TAG_COMPOUND))
			s.extra.put("Mice", new CompoundTag());
		return s.extra.getCompound("Mice");
	}

	private static ListTag list(CompoundTag m, String k) {
		if (!m.contains(k, Tag.TAG_LIST))
			m.put(k, new ListTag());
		return m.getList(k, Tag.TAG_COMPOUND);
	}

	private static long day(ServerLevel l) {
		return l.getDayTime() / 24000;
	}

	// ================================================================== щосекунди (VillageLife)

	static void tick(ServerLevel l, Settlement s, SettlementData data, int sec) {
		if (s.buildings.size() < 2)
			return;
		CompoundTag m = state(s);
		long day = day(l);
		if (sec % 30 == 23 && m.getLong("Day") != day && Village.hour(l) >= 7 && Village.hour(l) < 20) {
			m.putLong("Day", day);
			data.changed();
			int chance = 8;
			if (!l.getEntitiesOfClass(Cat.class, new AABB(s.center).inflate(s.radius + 8, 16, s.radius + 8)).isEmpty())
				chance = 16;
			if (day >= m.getLong("Quiet") && list(m, "Holes").size() < 2 && l.random.nextInt(chance) == 0 && observed(l, s))
				infest(l, s, data, -1);
		}
		if (sec % 7 == 4)
			validate(l, s, data, m);
		if (sec % 2 == 0)
			react(l, s);
		if (sec % 5 == 1 && Village.hour(l) >= 7 && Village.hour(l) < 19)
			plan(l, s, m);
	}

	private static boolean observed(ServerLevel l, Settlement s) {
		for (ServerPlayer p : l.players())
			if (p.blockPosition().closerThan(s.center, s.radius + 64))
				return true;
		return false;
	}

	private static boolean dwelling(BuildingType t) {
		return t == BuildingType.HOUSE || t == BuildingType.RICH_HOUSE || t == BuildingType.ELDER || t == BuildingType.TAVERN || t == BuildingType.BARN
				|| t == BuildingType.MILL || t == BuildingType.SCHOOL;
	}

	/** Завести мишей у будівлі (bi = -1 — у випадковій). Повертає, де нора, або null. */
	@Nullable
	static BlockPos infest(ServerLevel l, Settlement s, SettlementData data, int bi) {
		CompoundTag m = state(s);
		int[] had = m.getIntArray("Had");
		List<Integer> cand = new ArrayList<>();
		for (int i = 1; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (bi >= 0 ? i != bi : !dwelling(b.type()) || b.reserved() || contains(had, i))
				continue;
			if (!l.isLoaded(b.box().getCenter()))
				continue;
			cand.add(i);
		}
		while (!cand.isEmpty()) {
			int i = cand.remove(l.random.nextInt(cand.size()));
			BlockPos hp = holeSpot(l, s.buildings.get(i));
			if (hp == null)
				continue;
			Direction f = facing(l, hp);
			l.setBlock(hp, HomeContent.mouseHole.defaultBlockState().setValue(MouseHoleBlock.FACING, f), 3);
			CompoundTag h = new CompoundTag();
			h.putLong("Pos", hp.asLong());
			h.putInt("B", i);
			h.putLong("Since", l.getGameTime());
			list(m, "Holes").add(h);
			int[] nh = java.util.Arrays.copyOf(had, had.length + 1);
			nh[had.length] = i;
			m.putIntArray("Had", nh);
			data.changed();
			return hp;
		}
		return null;
	}

	private static boolean contains(int[] a, int v) {
		for (int x : a)
			if (x == v)
				return true;
		return false;
	}

	/** Вільна клітинка на підлозі всередині будівлі, впритул до суцільної дерев'яної чи мазаної стіни. */
	@Nullable
	private static BlockPos holeSpot(ServerLevel l, Building b) {
		BoundingBox box = b.box();
		List<BlockPos> out = new ArrayList<>();
		for (int y = box.minY(); y <= Math.min(box.maxY(), box.minY() + 4); y++)
			for (int x = box.minX(); x <= box.maxX(); x++)
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!l.getBlockState(p).isAir() || !l.getBlockState(p.above()).isAir() || !l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP)
							|| l.canSeeSky(p) || p.closerThan(b.door(), 2.5))
						continue;
					if (facing(l, p) != null)
						out.add(p);
				}
		return out.isEmpty() ? null : out.get(l.random.nextInt(out.size()));
	}

	@Nullable
	private static Direction facing(ServerLevel l, BlockPos p) {
		for (Direction d : Direction.Plane.HORIZONTAL)
			if (MouseHoleBlock.isWoodenWall(l, p.relative(d)) && MouseHoleBlock.isWoodenWall(l, p.relative(d).above()))
				return d.getOpposite();
		return null;
	}

	/** Нору заклали (гравець чи господар) — прибрати зі списку; кілька днів у селі тихо. Мишоловки без нагляду — теж. */
	private static void validate(ServerLevel l, Settlement s, SettlementData data, CompoundTag m) {
		ListTag holes = list(m, "Holes");
		for (int i = holes.size() - 1; i >= 0; i--) {
			BlockPos p = BlockPos.of(holes.getCompound(i).getLong("Pos"));
			if (l.isLoaded(p) && !l.getBlockState(p).is(HomeContent.mouseHole)) {
				holes.remove(i);
				m.putLong("Quiet", day(l) + 3 + l.random.nextInt(4));
				data.changed();
			}
		}
		ListTag traps = list(m, "Traps");
		for (int i = traps.size() - 1; i >= 0; i--) {
			BlockPos p = BlockPos.of(traps.getCompound(i).getLong("Pos"));
			if (l.isLoaded(p) && !l.getBlockState(p).is(HomeContent.mousetrap)) {
				traps.remove(i);
				data.changed();
			}
		}
	}

	private static void seen(Settlement s, BlockPos hole) {
		ListTag holes = list(state(s), "Holes");
		for (int i = 0; i < holes.size(); i++)
			if (holes.getCompound(i).getLong("Pos") == hole.asLong())
				holes.getCompound(i).putBoolean("Seen", true);
	}

	// ================================================================== реакції на мишу

	/** Хто зараз реагує на мишу: до якого тіку, яка реакція, на яку мишу. */
	private record Fuss(long until, int kind, UUID mouse, Vec3 at) {
	}

	private static final int F_LOOK = 0, F_FEAR = 1, F_SHOO = 2, F_CHASE = 3, F_KEEPER = 4, F_LAUGH = 5;
	private static final Map<UUID, Fuss> FUSS = new HashMap<>();
	private static final Map<UUID, Long> COOL = new HashMap<>();
	private static final Map<UUID, Long> MOUSE_COOL = new HashMap<>();

	private static boolean free(SettlerEntity e) {
		return e.isAlive() && !e.isSleeping() && !e.isPassenger() && !e.travelPaused() && !e.ghost() && !Farms.busy(e) && !JOB.containsKey(e.getUUID())
				&& !FUSS.containsKey(e.getUUID()) && e.activity() != SettlerEntity.TALK && e.activity() != SettlerEntity.SIT && e.activity() != SettlerEntity.PRAY;
	}

	private static void react(ServerLevel l, Settlement s) {
		long now = l.getGameTime();
		if (FUSS.size() > 64)
			FUSS.values().removeIf(f -> f.until < now - 200);
		if (COOL.size() > 512)
			COOL.values().removeIf(t -> t < now);
		List<MouseEntity> mice = l.getEntitiesOfClass(MouseEntity.class, new AABB(s.center).inflate(s.radius + 8, 24, s.radius + 8), MouseEntity::isAlive);
		for (MouseEntity mouse : mice) {
			if (MOUSE_COOL.getOrDefault(mouse.getUUID(), 0L) > now || mouse.act() == MouseEntity.ACT_EMERGE)
				continue;
			SettlerEntity who = null;
			double bd = 8 * 8;
			for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, mouse.getBoundingBox().inflate(8, 3, 8), SettlerEntity::isAlive)) {
				if (s.id != e.settlementId() || COOL.getOrDefault(e.getUUID(), 0L) > now || !free(e))
					continue;
				double d = e.distanceToSqr(mouse);
				if (d < bd && e.hasLineOfSight(mouse)) {
					bd = d;
					who = e;
				}
			}
			if (who == null)
				continue;
			MOUSE_COOL.put(mouse.getUUID(), now + 160);
			if (MOUSE_COOL.size() > 256)
				MOUSE_COOL.values().removeIf(t -> t < now);
			start(l, s, who, mouse);
		}
	}

	private static void start(ServerLevel l, Settlement s, SettlerEntity e, MouseEntity mouse) {
		long now = l.getGameTime();
		COOL.put(e.getUUID(), now + 1200 + l.random.nextInt(1200));
		if (mouse.hole() != null)
			seen(s, mouse.hole());
		int tr = Folk.traits(e);
		int kind;
		if (e.child())
			kind = F_CHASE;
		else if (e.profession() == Profession.INNKEEPER)
			kind = F_KEEPER;
		else if ((tr & Folk.COWARD) != 0 || (tr & Folk.SUPERSTITIOUS) != 0 && l.random.nextBoolean() || e.female() && (tr & Folk.HOTHEAD) == 0 && l.random.nextInt(3) == 0)
			kind = F_FEAR;
		else if ((tr & Folk.HOTHEAD) != 0 || (tr & Folk.DILIGENT) != 0 && l.random.nextBoolean())
			kind = F_SHOO;
		else
			kind = F_LOOK;
		e.getNavigation().stop();
		e.getLookControl().setLookAt(mouse, 30, 30);
		boolean f = e.female();
		switch (kind) {
			case F_CHASE -> {
				e.say(pick(l, f ? "Мамо, миша! Я її зараз спіймаю!" : "Мамо, миша! Миша!", "Мишка! Ловіть мишку!", "Ой, яка маленька! Стій, мишко!"));
				e.gesture(SettlerEntity.G_POINT);
			}
			case F_KEEPER -> {
				e.say(pick(l, "Киш! Киш звідси, поки гості не побачили!", "Тихо-тихо... Ото ще мені напасть — миші в шинку.", "Ах ти ж... Знов до борошна лізе!"));
				e.gesture(SettlerEntity.G_DISMISS);
			}
			case F_FEAR -> {
				e.say(pick(l, f ? "Ой! Миша! Ой, лишенько!" : "Свят-свят... Миша!", "А-а-а! Миша! Заберіть її!", "Ой, біжить! Біжить, проклята!",
						f ? "Ой, мамочко, миша! Під ноги!" : "Тьху ти... Аж серце впало."));
				e.gesture(SettlerEntity.G_GASP);
				e.act(SettlerEntity.FEAR);
				Vec3 away = e.position().subtract(mouse.position()).multiply(1, 0, 1).normalize().scale(3).add(e.position());
				e.getNavigation().moveTo(away.x, away.y, away.z, 0.75);
				for (SettlerEntity o : l.getEntitiesOfClass(SettlerEntity.class, e.getBoundingBox().inflate(10, 3, 10), o -> o != e && free(o) && !o.child()))
					if (l.random.nextInt(3) == 0) {
						o.getLookControl().setLookAt(e, 30, 30);
						o.say(pick(l, "Та що там? Миша? Ото лякливе...", "Ха! Миші злякались!", "Не кричи, бо й миші сміятимуться."));
						o.gesture(SettlerEntity.G_LAUGH);
						COOL.put(o.getUUID(), now + 1200);
						break;
					}
			}
			case F_SHOO -> {
				e.say(pick(l, "А киш! Я тобі!", "Ану геть, сіра!", "Ось я тобі зараз — постоли покажу!", "Тю! Ще й нахабна яка."));
				e.gesture(SettlerEntity.G_FIST);
			}
			default -> {
				e.say(pick(l, "Глянь — миша. Треба кота завести.", "Отакої — знов миші завелися.", "Миша... Нору десь прогризла, видно.",
						"Мишка побігла. Отак і зерно поточать."));
				e.gesture(SettlerEntity.G_POINT);
			}
		}
		FUSS.put(e.getUUID(), new Fuss(now + (kind == F_LOOK ? 50 : kind == F_FEAR ? 70 : 90), kind, mouse.getUUID(), mouse.position()));
		// гості в шинку
		if (kind == F_KEEPER)
			for (SettlerEntity o : l.getEntitiesOfClass(SettlerEntity.class, e.getBoundingBox().inflate(9, 3, 9), o -> o != e && o.isAlive() && !o.isSleeping() && !o.isPassenger()))
				if (l.random.nextInt(3) == 0) {
					o.getLookControl().setLookAt(mouse, 30, 30);
					o.say(pick(l, "Ха-ха! Шинкарю, то в тебе миша за гостя?", "Ой! Миша!", "Наливай і мишці — хай знає наших!", "Отакої, а в борщ вона не впала?"));
					o.gesture(l.random.nextBoolean() ? SettlerEntity.G_LAUGH : SettlerEntity.G_GASP);
					COOL.put(o.getUUID(), now + 1600);
					break;
				}
	}

	private static void tickFuss(ServerLevel l, SettlerEntity e, Fuss f) {
		long now = l.getGameTime();
		Entity m = l.getEntity(f.mouse);
		MouseEntity mouse = m instanceof MouseEntity mm && mm.isAlive() ? mm : null;
		if (now >= f.until || (f.kind == F_CHASE || f.kind == F_SHOO || f.kind == F_KEEPER) && mouse == null) {
			FUSS.remove(e.getUUID());
			e.getNavigation().stop();
			if (e.activity() == SettlerEntity.FEAR)
				e.act(SettlerEntity.IDLE);
			e.replanNow();
			return;
		}
		if (mouse != null)
			e.getLookControl().setLookAt(mouse, 30, 30);
		switch (f.kind) {
			case F_CHASE, F_SHOO, F_KEEPER -> {
				if (mouse == null)
					return;
				double d = e.distanceToSqr(mouse);
				if (d > 2.0) {
					if (e.tickCount % 6 == 0)
						e.getNavigation().moveTo(mouse, f.kind == F_CHASE ? 0.85 : 0.65);
				} else {
					e.getNavigation().stop();
					if (e.tickCount % 12 == 0) {
						e.swing(InteractionHand.MAIN_HAND);
						mouse.scare(e.position());
						if (f.kind == F_CHASE && l.random.nextInt(3) == 0)
							e.gesture(SettlerEntity.G_LAUGH);
					}
				}
				if (f.kind != F_CHASE && e.tickCount % 10 == 0)
					mouse.scare(e.position());
			}
			case F_LOOK -> {
				if (mouse != null && e.distanceToSqr(mouse) < 9 && e.tickCount % 15 == 0)
					mouse.scare(e.position());
			}
			default -> {
			}
		}
	}

	// ================================================================== господар бореться з мишами

	private static final int J_PLUG = 0, J_TRAP = 1;
	private static final int P_GO = 0, P_LOOK = 1, P_WORK = 2, P_SET = 3, P_DONE = 4;

	private static final class Job {
		int sid, kind, phase, t, sub;
		BlockPos at;
		Direction face;
		boolean caught;
	}

	private static final Map<UUID, Job> JOB = new HashMap<>();
	private static final Map<Integer, UUID> BY_SID = new HashMap<>();

	static boolean busy(SettlerEntity e) {
		return !FUSS.isEmpty() && FUSS.containsKey(e.getUUID()) || !JOB.isEmpty() && JOB.containsKey(e.getUUID());
	}

	private static void plan(ServerLevel l, Settlement s, CompoundTag m) {
		UUID busyOne = BY_SID.get(s.id);
		if (busyOne != null) {
			if (!(l.getEntity(busyOne) instanceof SettlerEntity e) || !e.isAlive() || !JOB.containsKey(busyOne)) {
				JOB.remove(busyOne);
				BY_SID.remove(s.id);
			}
			return;
		}
		long now = l.getGameTime(), day = day(l);
		// стара мишоловка: на другий день господар її перевіряє
		ListTag traps = list(m, "Traps");
		for (int i = 0; i < traps.size(); i++) {
			CompoundTag t = traps.getCompound(i);
			BlockPos p = BlockPos.of(t.getLong("Pos"));
			BlockState st = l.isLoaded(p) ? l.getBlockState(p) : null;
			if (st == null || !st.is(HomeContent.mousetrap))
				continue;
			boolean sprung = !MousetrapBlock.armed(st);
			if (!sprung && day < t.getLong("Day") + 2 || sprung && now < t.getLong("Set") + 1200)
				continue;
			if (assign(l, s, t.getInt("B"), J_TRAP, p, st.getValue(MousetrapBlock.FACING)))
				return;
		}
		// нора: коли мишу вже бачили або минуло пів дня
		ListTag holes = list(m, "Holes");
		for (int i = 0; i < holes.size(); i++) {
			CompoundTag h = holes.getCompound(i);
			BlockPos p = BlockPos.of(h.getLong("Pos"));
			if (!l.isLoaded(p) || !l.getBlockState(p).is(HomeContent.mouseHole))
				continue;
			if (!h.getBoolean("Seen") && now - h.getLong("Since") < 12000)
				continue;
			if (assign(l, s, h.getInt("B"), J_PLUG, p, l.getBlockState(p).getValue(MouseHoleBlock.FACING)))
				return;
		}
	}

	private static boolean assign(ServerLevel l, Settlement s, int bi, int kind, BlockPos at, Direction face) {
		Building b = s.building(bi);
		SettlerEntity best = null;
		double bd = 80 * 80;
		for (Resident r : s.residents) {
			if (r.dead || r.child || r.sick >= 0 || !(l.getEntity(r.uuid) instanceof SettlerEntity e) || !free(e) || e.elder() && kind == J_PLUG)
				continue;
			boolean owner = r.home == bi || b != null && b.type() == BuildingType.TAVERN && e.profession() == Profession.INNKEEPER;
			if (!owner)
				continue;
			SettlerEntity.Plan p = e.currentPlan();
			if (p != null && (p.sleep() || p.act() == SettlerEntity.PRAY))
				continue;
			double d = e.distanceToSqr(Vec3.atCenterOf(at));
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		if (best == null)
			return false;
		Job j = new Job();
		j.sid = s.id;
		j.kind = kind;
		j.at = at;
		j.face = face;
		JOB.put(best.getUUID(), j);
		BY_SID.put(s.id, best.getUUID());
		best.getNavigation().stop();
		best.say(kind == J_PLUG ? pick(l, "Знов миші... Піду гляну, звідки лізуть.", "Ну, де та нора? Зараз я її закладу.", "Досить їм по коморі гасати.")
				: pick(l, "Піду гляну мишоловку.", "А ну, чи попалася хоч одна?"));
		return true;
	}

	static void tickNpc(SettlerEntity e) {
		if (FUSS.isEmpty() && JOB.isEmpty() || !(e.level() instanceof ServerLevel l))
			return;
		Fuss f = FUSS.get(e.getUUID());
		if (f != null) {
			tickFuss(l, e, f);
			return;
		}
		Job j = JOB.get(e.getUUID());
		if (j == null)
			return;
		Settlement s = SettlementData.get(l).byId(j.sid);
		if (s == null || !e.isAlive() || e.isSleeping() || e.isPassenger()) {
			finish(l, e, j);
			return;
		}
		j.t++;
		Vec3 front = Vec3.atBottomCenterOf(j.at.relative(j.face));
		Vec3 spot = Vec3.atCenterOf(j.at);
		switch (j.phase) {
			case P_GO -> {
				e.act(SettlerEntity.IDLE);
				if (go(e, front, 0.55, 1.1)) {
					j.phase = P_LOOK;
					j.t = 0;
				} else if (j.t > 900) {
					finish(l, e, j); // не дійшов — облишив
				}
			}
			case P_LOOK -> {
				e.getLookControl().setLookAt(spot.x, spot.y - 0.3, spot.z);
				e.act(SettlerEntity.CHORES);
				if (j.t == 2 && j.kind == J_TRAP) {
					BlockState st = l.getBlockState(j.at);
					j.caught = st.is(HomeContent.mousetrap) && !MousetrapBlock.armed(st);
				}
				if (j.t == 30) {
					if (j.kind == J_PLUG)
						e.say(pick(l, "Ось вона, прогризла... Ну, зараз.", "Ага, ось де ти, злодійко.", "Ти ба, яку дірку виточила."));
					else
						e.say(j.caught ? pick(l, "Попалася! От і добре.", "Є одна! Більше не точитиме.", "Ага — попалася, сіренька.")
								: pick(l, "Порожньо... Розумні, бач, які.", "Ціла. Або пішли, або хитрі."));
					e.gesture(j.kind == J_TRAP && j.caught ? SettlerEntity.G_NOD : SettlerEntity.G_SCRATCH);
				}
				if (j.t >= 60) {
					j.phase = P_WORK;
					j.t = 0;
					if (j.kind == J_PLUG)
						e.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CLAY_BALL));
				}
			}
			case P_WORK -> {
				e.getLookControl().setLookAt(spot.x, spot.y - 0.3, spot.z);
				if (j.kind == J_PLUG) {
					e.act(SettlerEntity.BUILD);
					if (j.t % 12 == 6) {
						BlockState wall = l.getBlockState(j.at.relative(j.face.getOpposite()));
						l.playSound(null, j.at, wall.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.9F + l.random.nextFloat() * 0.2F);
						l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wall), spot.x, spot.y - 0.25, spot.z, 4, 0.2, 0.1, 0.2, 0.05);
					}
					if (j.t >= 90) {
						if (l.getBlockState(j.at).is(HomeContent.mouseHole)) {
							l.removeBlock(j.at, false);
							l.sendParticles(ParticleTypes.POOF, spot.x, spot.y - 0.3, spot.z, 5, 0.2, 0.1, 0.2, 0.01);
						}
						e.say(pick(l, "Отак. Закладено.", "Все — хай тепер деінде шукають.", "Готово. А тепер ще й мишоловку б."));
						e.gesture(SettlerEntity.G_NOD);
						j.phase = l.random.nextInt(2) == 0 ? P_SET : P_DONE;
						j.t = 0;
					}
				} else {
					e.act(SettlerEntity.CHORES);
					if (j.t == 20) {
						if (l.getBlockState(j.at).is(HomeContent.mousetrap)) {
							l.removeBlock(j.at, false);
							l.playSound(null, j.at, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.5F, 1.4F);
						}
						e.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(HomeContent.mousetrapItem));
					}
					if (j.t >= 40) {
						j.phase = P_DONE;
						j.t = 0;
					}
				}
			}
			case P_SET -> {
				// мишоловку — на підлогу на крок від заробленої нори
				BlockPos tp = j.at.relative(j.face);
				if (j.t < 25 && !go(e, Vec3.atBottomCenterOf(tp.relative(j.face)), 0.4, 0.6)) {
					j.t = Math.min(j.t, 1);
					if (++j.sub > 200)
						j.t = 25;
					return;
				}
				e.act(SettlerEntity.CHORES);
				e.getLookControl().setLookAt(tp.getX() + 0.5, tp.getY(), tp.getZ() + 0.5);
				if (j.t == 1)
					e.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(HomeContent.mousetrapItem));
				if (j.t == 30) {
					BlockState st = HomeContent.mousetrap.defaultBlockState().setValue(MousetrapBlock.FACING, j.face.getOpposite());
					if (l.getBlockState(tp).isAir() && st.canSurvive(l, tp) && !e.getBoundingBox().intersects(new AABB(tp))) {
						l.setBlock(tp, st, 3);
						l.playSound(null, tp, SoundEvents.TRIPWIRE_ATTACH, SoundSource.BLOCKS, 0.6F, 1.6F);
						CompoundTag t = new CompoundTag();
						t.putLong("Pos", tp.asLong());
						t.putLong("Day", day(l));
						t.putLong("Set", l.getGameTime());
						int bi = s.buildingAt(tp);
						t.putInt("B", bi);
						list(state(s), "Traps").add(t);
						SettlementData.get(l).changed();
						e.say(pick(l, "Шматочок сиру — і хай приходять.", "Отак. Завтра гляну.", "Ну, хто перший на сир?"));
					}
				}
				if (j.t >= 45) {
					j.phase = P_DONE;
					j.t = 0;
				}
			}
			default -> finish(l, e, j);
		}
	}

	private static boolean go(SettlerEntity e, Vec3 to, double speed, double near) {
		double dx = to.x - e.getX(), dz = to.z - e.getZ();
		if (dx * dx + dz * dz < near * near && Math.abs(to.y - e.getY()) < 2) {
			e.getNavigation().stop();
			return true;
		}
		if (e.getNavigation().isDone() || e.tickCount % 10 == 0)
			e.getNavigation().moveTo(to.x, to.y, to.z, speed);
		return false;
	}

	private static void finish(ServerLevel l, SettlerEntity e, Job j) {
		JOB.remove(e.getUUID());
		BY_SID.remove(j.sid);
		e.getNavigation().stop();
		e.act(SettlerEntity.IDLE);
		ItemStack h = e.getMainHandItem();
		if (h.is(Items.CLAY_BALL) || h.is(HomeContent.mousetrapItem))
			e.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		e.replanNow();
	}

	private static String pick(ServerLevel l, String... v) {
		return v[l.random.nextInt(v.length)];
	}

	// ================================================================== /olenchik myshi zaraz|info|zaklasty

	static String debug(ServerLevel l, ServerPlayer p, String what) {
		SettlementData data = SettlementData.get(l);
		Settlement s = data.near(p.blockPosition(), 64);
		if (s == null)
			return "§7Поблизу нема села.";
		CompoundTag m = state(s);
		switch (what) {
			case "zaraz" -> {
				int bi = s.buildingAt(p.blockPosition());
				BlockPos h = infest(l, s, data, bi);
				if (h == null && bi >= 0)
					h = infest(l, s, data, -1);
				return h == null ? "§7Не знайшлося місця для нори." : "§aМиші завелися: нора на " + h.toShortString();
			}
			case "zaklasty" -> {
				ListTag holes = list(m, "Holes");
				for (int i = 0; i < holes.size(); i++)
					holes.getCompound(i).putBoolean("Seen", true);
				BY_SID.remove(s.id);
				plan(l, s, m);
				UUID u = BY_SID.get(s.id);
				return u == null ? "§7Нема кому закладати (чи нема нори)." : "§aГосподар пішов закладати нору.";
			}
			default -> {
				return "§eМиші в «" + s.name + "»: нір " + list(m, "Holes").size() + ", мишоловок " + list(m, "Traps").size() + ", тихо до дня " + m.getLong("Quiet")
						+ " (зараз " + day(l) + "), реагують " + FUSS.size() + ", роботи " + JOB.size();
			}
		}
	}
}
