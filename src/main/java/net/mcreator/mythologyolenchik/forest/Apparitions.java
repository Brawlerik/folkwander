package net.mcreator.mythologyolenchik.forest;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.client.model.LisovykModel;
import net.mcreator.mythologyolenchik.settlement.SettlementContent;

import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * З'яви лісу: усе, що ліс і лісовики показують гравцеві. Кожна з'ява виникає там, де гравець її
 * не бачить (за стовбуром, за спиною, за межею туману), — і вже звідти виходить у поле зору.
 */
public final class Apparitions {
	private Apparitions() {
	}

	// ================================================================ де з'явитися

	static int lookFor(@Nullable HiddenForests.Forest f) {
		if (f == null)
			return LisovykModel.LOOK_OLD;
		if (f.master)
			return LisovykModel.LOOK_GUARD;
		return switch (f.personality) {
			case HiddenForests.PRANKSTER -> LisovykModel.LOOK_PRANK;
			case HiddenForests.ANGRY_OLD -> LisovykModel.LOOK_OLD;
			default -> LisovykModel.LOOK_GUARD;
		};
	}

	static boolean standable(ServerLevel level, BlockPos b) {
		BlockState s = level.getBlockState(b), up = level.getBlockState(b.above()), down = level.getBlockState(b.below());
		return (s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty()) && (up.isAir() || up.canBeReplaced() && up.getFluidState().isEmpty())
				&& (down.isFaceSturdy(level, b.below(), Direction.UP) || down.is(Blocks.DIRT_PATH))
				&& !down.is(BlockTags.LEAVES) && down.getFluidState().isEmpty();
	}

	/** Найближче місце, де можна стати, у колонці біля висоти y. */
	@Nullable
	static BlockPos stand(ServerLevel level, int x, int y, int z) {
		for (int dy = 0; dy <= 6; dy++) {
			BlockPos a = new BlockPos(x, y + dy, z), b = new BlockPos(x, y - dy, z);
			if (standable(level, a))
				return a;
			if (dy > 0 && standable(level, b))
				return b;
		}
		return null;
	}

	@Nullable
	static BlockPos ground(ServerLevel level, double x, double z) {
		if (!level.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)) return null;
		BlockPos s = Deception.surface(level, Mth.floor(x), Mth.floor(z));
		return stand(level, s.getX(), s.getY() + 1, s.getZ());
	}

	static double fog(Player p) {
		return Deception.fogFor(p);
	}

	/** I.2: місце за стовбуром попереду — з протилежного від гравця боку дерева. */
	@Nullable
	public static BlockPos trunkNear(ServerLevel level, Player p, double minD, double maxD) {
		Vec3 look = Deception.horizontalLook(p);
		RandomSource r = p.getRandom();
		int py = p.getBlockY();
		for (int k = 0; k < 50; k++) {
			double a = Math.atan2(look.z, look.x) + (r.nextDouble() - 0.5) * 1.8;
			double d = minD + r.nextDouble() * (maxD - minD);
			int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
			for (int y = py + 4; y >= py - 6; y--) {
				BlockPos t = new BlockPos(x, y, z);
				if (!level.getBlockState(t).is(BlockTags.LOGS) || !level.getBlockState(t.above()).is(BlockTags.LOGS) || level.getBlockState(t.below()).is(BlockTags.LOGS))
					continue;
				Vec3 away = new Vec3(x + 0.5 - p.getX(), 0, z + 0.5 - p.getZ()).normalize();
				BlockPos s = stand(level, Mth.floor(x + 0.5 + away.x * 1.2), y, Mth.floor(z + 0.5 + away.z * 1.2));
				if (s != null && LisovykEntity.behindTrunk(level, p, Vec3.atBottomCenterOf(s)))
					return s;
				break;
			}
		}
		return null;
	}

	/** Місце, якого гравець не бачить: за спиною, збоку або за туманом. */
	@Nullable
	static BlockPos unseenSpot(ServerLevel level, Player p, double minD, double maxD) {
		RandomSource r = p.getRandom();
		double fog = fog(p);
		for (int k = 0; k < 40; k++) {
			double a = r.nextDouble() * Math.PI * 2, d = minD + r.nextDouble() * (maxD - minD);
			BlockPos b = ground(level, p.getX() + Math.cos(a) * d, p.getZ() + Math.sin(a) * d);
			if (b != null && Deception.unseen(p, b.above(), fog))
				return b;
		}
		return null;
	}

	/** Попереду, одразу за межею туману (бажано на стежці): з'ява виходить назустріч із імли. */
	@Nullable
	static BlockPos aheadInFog(ServerLevel level, Player p, boolean trail) {
		RandomSource r = p.getRandom();
		Vec3 look = Deception.horizontalLook(p);
		double fog = fog(p);
		for (int k = 0; k < 20; k++) {
			double d = trail ? 10 + r.nextDouble() * 22 : Math.min(38, fog * .75 + 2 + r.nextDouble() * 5);
			double a = Math.atan2(look.z, look.x) + (r.nextDouble() - 0.5) * 0.7;
			int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
			if (!level.hasChunk(x >> 4, z >> 4)) continue;
			BlockPos c = new BlockPos(x, p.getBlockY(), z);
			if (trail) {
				BlockPos t = Deception.trailNear(level, c, 4);
				if (t != null) {
					BlockPos s = stand(level, t.getX(), t.getY() + 1, t.getZ());
					if (s != null && (d > 20 || Deception.unseen(p, s.above(), fog) || LisovykEntity.behindTrunk(level, p, Vec3.atBottomCenterOf(s))))
						return s;
				}
				continue;
			}
			BlockPos s = ground(level, x + 0.5, z + 0.5);
			if (s != null && (Deception.unseen(p, s.above(), fog) || LisovykEntity.behindTrunk(level, p, Vec3.atBottomCenterOf(s))))
				return s;
		}
		return null;
	}

	@Nullable
	static LisovykEntity at(ServerLevel level, @Nullable BlockPos b, Player p, int role, int look) {
		if (b == null)
			return null;
		return LisovykEntity.spawn(level, Vec3.atBottomCenterOf(b), role, look, p);
	}

	@Nullable
	public static LisovykEntity spawnNear(ServerLevel level, Vec3 at, double r, int role, int look, Player p) {
		for (int k = 0; k < 12; k++) {
			double a = level.random.nextDouble() * Math.PI * 2;
			BlockPos b = ground(level, at.x + Math.cos(a) * r, at.z + Math.sin(a) * r);
			if (b != null)
				return at(level, b, p, role, look);
		}
		return null;
	}

	@Nullable
	public static LisovykEntity spawnUnseen(ServerLevel level, Player p, double minD, double maxD, int role, int look) {
		return at(level, unseenSpot(level, p, minD, maxD), p, role, look);
	}

	static int count(ServerLevel level, Player p, int role) {
		return level.getEntitiesOfClass(LisovykEntity.class, p.getBoundingBox().inflate(64), e -> e.role() == role).size();
	}

	static boolean crowded(ServerLevel level, Player p) {
		return level.getEntitiesOfClass(LisovykEntity.class, p.getBoundingBox().inflate(48), e -> e.transientRole() && !e.isSilhouette()).size() >= 3;
	}

	// ================================================================ звичайні ліси (I)

	/** I.2 */
	static boolean peek(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_PEEK) > 0)
			return false;
		LisovykEntity e = at(level, trunkNear(level, p, 10, 22), p, LisovykEntity.R_PEEK, lookFor(f));
		if (e == null)
			return false;
		e.variant = p.getRandom().nextInt(80);
		e.life = 700;
		return true;
	}

	/** I.5 / II.27: велетенська тінь проходить між деревами в тумані. */
	static boolean shadow(ServerPlayer p, HiddenForests.Forest f, boolean master) {
		ServerLevel level = p.serverLevel();
		Vec3 look = Deception.horizontalLook(p), side = new Vec3(-look.z, 0, look.x);
		double fog = fog(p);
		double d = Math.max(14, fog * 0.8), w = Math.sqrt(Math.max(0, (fog + 6) * (fog + 6) - d * d)) + 4;
		int sgn = p.getRandom().nextBoolean() ? 1 : -1;
		Vec3 from = p.position().add(look.scale(d)).add(side.scale(-w * sgn));
		Vec3 to = p.position().add(look.scale(d + 4)).add(side.scale(w * sgn));
		Vec3 start = LisovykEntity.surface(level, from.x, from.z);
		LisovykEntity e = LisovykEntity.spawn(level, start, LisovykEntity.R_SHADOW, master ? LisovykModel.LOOK_MASTER : lookFor(f), p);
		if (e == null)
			return false;
		e.setFlag(LisovykEntity.F_SILHOUETTE, true);
		e.setSize(master ? 4.8F : 3.2F);
		e.to = to;
		e.life = 900;
		if (master)
			Deception.play(level, to, ForestContent.creak, 1.4F, 0.5F);
		return true;
	}

	/** II.3: силует виходить із туману й мовчки дивиться. */
	static boolean stare(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_STARE) > 1)
			return false;
		LisovykEntity e = at(level, aheadInFog(level, p, false), p, LisovykEntity.R_STARE, lookFor(f));
		if (e == null)
			return false;
		e.variant = (int) Math.max(12, fog(p) * 0.7);
		e.setFlag(LisovykEntity.F_STAFF, f.master);
		return true;
	}

	/** I.33 */
	static boolean scare(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		BlockPos hiding = trunkNear(level, p, 4, 8);
		if (hiding == null) hiding = unseenSpot(level, p, 5, 9);
		LisovykEntity e = at(level, hiding, p, LisovykEntity.R_SCARE, f.personality == HiddenForests.PRANKSTER ? LisovykModel.LOOK_PRANK : lookFor(f));
		return e != null;
	}

	/** I.27 */
	static boolean chase(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_CHASE) > 0)
			return false;
		LisovykEntity e = spawnUnseen(level, p, 14, 22, LisovykEntity.R_CHASE, lookFor(f));
		if (e == null)
			return false;
		e.variant = p.getRandom().nextInt(2);
		e.life = 1400;
		Deception.play(level, e.position().add(0, 1, 0), ForestContent.twig, 1.2F, 1F);
		return true;
	}

	/** I.30 */
	static boolean block(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_BLOCK) > 0)
			return false;
		LisovykEntity e = at(level, aheadInFog(level, p, true), p, LisovykEntity.R_BLOCK, lookFor(f));
		if (e == null)
			return false;
		e.life = 900;
		return true;
	}

	/** I.15 */
	static boolean traveler(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_TRAVELER) > 0)
			return false;
		BlockPos point = aheadInFog(level, p, true);
		if (point == null) point = aheadInFog(level, p, false);
		LisovykEntity e = at(level, point, p, LisovykEntity.R_TRAVELER, LisovykModel.LOOK_OLDMAN);
		if (e == null)
			return false;
		e.setFlag(LisovykEntity.F_STAFF, true);
		e.life = 1600;
		return true;
	}

	/** I.19: дивний звір або кошлатий велетень перетинає хащі. */
	static boolean beast(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		BlockPos b = unseenSpot(level, p, 18, 26);
		if (b == null)
			return false;
		Vec3 look = Deception.horizontalLook(p);
		Vec3 to = p.position().add(look.scale(18)).add(Vec3.atBottomCenterOf(b).subtract(p.position()).scale(-0.9));
		LisovykEntity e = at(level, b, p, LisovykEntity.R_BEAST, f.personality == HiddenForests.PRANKSTER ? LisovykModel.LOOK_PRANK : LisovykModel.LOOK_OLD);
		if (e == null)
			return false;
		e.variant = p.getRandom().nextInt(2);
		e.setSize(e.variant == 0 ? 1.25F : 2.6F);
		e.to = to;
		Deception.play(level, e.position(), e.variant == 0 ? ForestContent.growl : ForestContent.steps, 1.3F, 0.7F);
		return true;
	}

	/** I.22 */
	static boolean host(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_HOST) > 0)
			return false;
		LisovykEntity e = at(level, aheadInFog(level, p, true), p, LisovykEntity.R_HOST, lookFor(f));
		if (e == null)
			return false;
		e.setFlag(LisovykEntity.F_STAFF, true);
		return true;
	}

	/** I.39: прихильний лісовик попереджає й показує дорогу. */
	static boolean helper(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_HELPER) > 0)
			return false;
		LisovykEntity e = at(level, trunkNear(level, p, 8, 14), p, LisovykEntity.R_HELPER, lookFor(f));
		if (e == null)
			return false;
		Deception.play(level, e.position().add(0, 1.5, 0), ForestContent.whistle, 0.8F, 1.3F);
		return true;
	}

	/** I.35 / II.12: загублений селянин (справжній). */
	static boolean lost(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_LOST) > 0)
			return false;
		LisovykEntity e = spawnUnseen(level, p, 22, 32, LisovykEntity.R_LOST, LisovykModel.LOOK_PEASANT);
		if (e == null)
			return false;
		e.anchor = e.blockPosition();
		e.life = 6000;
		e.variant = p.getRandom().nextInt(6);
		Deception.play(level, e.position().add(0, 1.6, 0), ForestContent.call, 1.5F, 1.1F);
		p.displayClientMessage(Component.literal("§o«Агов! Є тут хто живий?!»"), true);
		return true;
	}

	/** I.25: двоє духів — один кличе вглиб, другий жестом повертає. */
	static boolean rivals(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_RIVAL) > 0)
			return false;
		LisovykEntity a = at(level, trunkNear(level, p, 12, 20), p, LisovykEntity.R_RIVAL, LisovykModel.LOOK_PRANK);
		LisovykEntity b = at(level, trunkNear(level, p, 12, 20), p, LisovykEntity.R_RIVAL, LisovykModel.LOOK_GUARD);
		if (a == null || b == null) {
			if (a != null)
				a.discard();
			if (b != null)
				b.discard();
			return false;
		}
		a.variant = 0;
		b.variant = 1;
		return true;
	}

	/** I.14: голос знайомої людини кличе з хащів. */
	static boolean familiarVoice(ServerPlayer p) {
		RandomSource r = p.getRandom();
		String name = ForestStory.knownName(p, r);
		if (name == null) return false;
		String[] lines = {"Гей! Це я, " + name + "! Сюди, швидше!", name + " тут! Допоможи, ногу підвернув!", "Чуєш? Це " + name + "! Іди на голос!"};
		Vec3 at = Deception.around(p, r, 12, 18);
		Deception.play(p.serverLevel(), at, ForestContent.call, 2F, 0.95F + r.nextFloat() * 0.1F);
		p.sendSystemMessage(Component.literal("§7§o«" + lines[r.nextInt(lines.length)] + "» §8(Звідки йому тут узятися?)"));
		Deception.mapVoiceClue(p);
		return true;
	}

	/** I.16: ланцюжок слідів веде в хащі й обривається біля стовбура. */
	static boolean footprints(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 dir = Deception.horizontalLook(p);
		Vec3 start = p.position().add(dir.scale(3));
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		Direction facing = Direction.getNearest(dir.x, 0, dir.z);
		int placed = 0;
		for (int i = 0; i < 9; i++) {
			Vec3 q = start.add(dir.scale(i * 1.7)).add(side.scale(i % 2 == 0 ? .5 : -.5));
			if (track(level, p, q, ForestItems.forestTracks, facing, i % 2 == 1))
				placed++;
		}
		if (placed >= 3) Deception.play(level, start, ForestContent.steps, .9F, .8F);
		return placed >= 3;
	}

	private static boolean track(ServerLevel level, ServerPlayer player, Vec3 sample,
			net.minecraft.world.level.block.Block type, Direction facing, boolean left) {
		BlockPos ground = ForestWandering.ground(level, Mth.floor(sample.x), Mth.floor(sample.z), player.getBlockY() - 1, 4);
		if (ground == null || ForestEdits.edited(ground.above())) return false;
		return ForestEdits.set(level, ground.above(), type.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing)
				.setValue(ForestItems.TrackBlock.LEFT, left), 1500);
	}

	/** I.17: шум річки чи села — з неправильного боку (з глибини лісу). */
	static boolean wrongSounds(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		Vec3 toCenter = new Vec3(f.cx - p.getX(), 0, f.cz - p.getZ());
		if (toCenter.lengthSqr() < 1)
			return false;
		Vec3 at = p.position().add(toCenter.normalize().scale(15)).add(0, 2, 0);
		boolean water = r.nextBoolean();
		SoundEvent[] village = {SoundEvents.BELL_BLOCK, SoundEvents.VILLAGER_AMBIENT, SoundEvents.COW_AMBIENT, SoundEvents.WOLF_AMBIENT, SoundEvents.CHICKEN_AMBIENT};
		for (int i = 0; i < 3; i++) {
			int k = i;
			Deception.schedule(p, 1 + i * 45, () -> level.playSound(null, at.x + k * 2, at.y, at.z, water ? SoundEvents.WATER_AMBIENT : village[r.nextInt(village.length)], SoundSource.AMBIENT, water ? 2.5F : 1.6F,
					0.9F + r.nextFloat() * 0.15F));
		}
		return true;
	}

	/** I.20: попереду ясніє «край лісу», а стежка завертає назад. */
	static boolean falseExit(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		Vec3 look = Deception.horizontalLook(p);
		int lit = 0;
		for (int i = 0; i < 5; i++) {
			Vec3 q = p.position().add(look.scale(18 + i * 3)).add(-look.z * (i - 2) * 3, 0, look.x * (i - 2) * 3);
			BlockPos g = Deception.surface(level, Mth.floor(q.x), Mth.floor(q.z)).above(2);
			if (level.getBlockState(g).isAir() && ForestEdits.set(level, g, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 600))
				lit++;
		}
		Deception.clearSpike(p, 0.65F, 200);
		Deception.fork(p, f);
		Deception.play(level, p.position().add(look.scale(24)).add(0, 2, 0), SoundEvents.COW_AMBIENT, 0.5F, 1F);
		return lit > 0;
	}

	/** I.32: хибна стежка до болота. */
	static boolean lure(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		Vec3 dir = Deception.sideDir(p, r);
		Vec3 cur = p.position().add(dir.scale(6));
		double a = Math.atan2(dir.z, dir.x), bend = (r.nextDouble() - 0.5) * 0.08;
		int placed = 0;
		for (int i = 0; i < 22; i++) {
			a += bend;
			cur = cur.add(Math.cos(a), 0, Math.sin(a));
			BlockPos g = Deception.surface(level, Mth.floor(cur.x), Mth.floor(cur.z));
			if (!ForestFeatures.soil(level.getBlockState(g)) || !Deception.unseen(p, g, 999))
				continue;
			BlockState above = level.getBlockState(g.above());
			if (!above.isAir() && !above.canBeReplaced())
				continue;
			if (!above.isAir())
				ForestEdits.set(level, g.above(), Blocks.AIR.defaultBlockState(), 3600);
			if (ForestEdits.set(level, g, Blocks.DIRT_PATH.defaultBlockState(), 3600))
				placed++;
		}
		if (placed < 8)
			return false;
		// болото наприкінці
		BlockPos c = Deception.surface(level, Mth.floor(cur.x), Mth.floor(cur.z));
		for (int dx = -3; dx <= 3; dx++)
			for (int dz = -3; dz <= 3; dz++) {
				if (dx * dx + dz * dz > 10)
					continue;
				BlockPos g = Deception.surface(level, c.getX() + dx, c.getZ() + dz);
				if (!ForestFeatures.soil(level.getBlockState(g)))
					continue;
				boolean wet = (dx * 7 + dz * 3 + c.getX()) % 3 == 0;
				ForestEdits.set(level, g, wet ? Blocks.WATER.defaultBlockState() : Blocks.MUD.defaultBlockState(), 3600);
				BlockState above = level.getBlockState(g.above());
				if (!above.isAir() && above.canBeReplaced())
					ForestEdits.set(level, g.above(), wet ? Blocks.LILY_PAD.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3600);
				else if (above.isAir() && wet)
					ForestEdits.set(level, g.above(), Blocks.LILY_PAD.defaultBlockState(), 3600);
			}
		return true;
	}

	/** I.40: чумацький віз на лісовій дорозі, лісовик не пускає волів. */
	static boolean chumak(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_CHUMAK) > 0 || SettlementContent.ox == null || SettlementContent.cart == null)
			return false;
		BlockPos b = aheadInFog(level, p, true);
		if (b == null || Deception.trailNear(level, b.below(), 2) == null)
			return false;
		LisovykEntity c = at(level, b, p, LisovykEntity.R_CHUMAK, LisovykModel.LOOK_PEASANT);
		if (c == null)
			return false;
		c.anchor = b;
		c.life = 4000;
		Vec3 fwd = Vec3.atBottomCenterOf(b).subtract(p.position());
		fwd = new Vec3(fwd.x, 0, fwd.z).normalize();
		for (int i = 0; i < 2; i++) {
			Vec3 o = Vec3.atBottomCenterOf(b).add(fwd.scale(2.5)).add(-fwd.z * (i == 0 ? 1.2 : -1.2), 0, fwd.x * (i == 0 ? 1.2 : -1.2));
			BlockPos ob = ground(level, o.x, o.z);
			if (ob == null)
				continue;
			Mob ox = SettlementContent.ox.create(level);
			if (ox == null)
				continue;
			ox.moveTo(ob.getX() + 0.5, ob.getY(), ob.getZ() + 0.5, LisovykEntity.facing(Vec3.atBottomCenterOf(ob), Vec3.atBottomCenterOf(ob).add(fwd)), 0);
			ox.setNoAi(true);
			ox.setPersistenceRequired();
			ox.addTag("mythology_olenchik_forest_scene");
			level.addFreshEntity(ox);
			c.companions.add(ox.getUUID());
		}
		Vec3 back = Vec3.atBottomCenterOf(b).subtract(fwd.scale(3.5));
		BlockPos wheelGround = ground(level, back.x, back.z);
		if (wheelGround != null) {
			var cart = SettlementContent.cart.create(level);
			if (cart != null) {
				cart.moveTo(back.x, wheelGround.getY(), back.z, LisovykEntity.facing(back, back.add(fwd)), 0);
				cart.setNoAi(true);
				cart.addTag("mythology_olenchik_forest_scene");
				if (level.addFreshEntity(cart)) c.companions.add(cart.getUUID());
			}
		}
		Vec3 bl = Vec3.atBottomCenterOf(b).add(fwd.scale(7));
		BlockPos bb = ground(level, bl.x, bl.z);
		LisovykEntity k = at(level, bb, p, LisovykEntity.R_BLOCK, lookFor(f));
		if (k != null) {
			k.variant = 5;
			k.anchor = b;
			k.life = 4000;
			k.setFlag(LisovykEntity.F_STAFF, true);
		}
		return true;
	}

	public static void chumakPays(ServerLevel level, LisovykEntity c, ServerPlayer p) {
		List<LisovykEntity> blockers = level.getEntitiesOfClass(LisovykEntity.class, c.getBoundingBox().inflate(24), q -> q.role() == LisovykEntity.R_BLOCK && q.variant == 5 && java.util.Objects.equals(c.anchor, q.anchor));
		Vec3 at = blockers.isEmpty() ? c.position().add(1, 0, 0) : blockers.get(0).position().add(c.position()).scale(0.5);
		ItemEntity ie = new ItemEntity(level, at.x, at.y + 0.3, at.z, new ItemStack(Items.COOKED_COD, 3));
		ie.setPickUpDelay(32767);
		level.addFreshEntity(ie);
		c.say(p, "Ось, лісовику, тобі частка — сушена риба. Пусти нас, будь ласка!");
		Deception.schedule(p, 50, () -> {
			if (ie.isAlive()) {
				level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, ie.getX(), ie.getY() + 0.3, ie.getZ(), 12, 0.3, 0.3, 0.3, 0.01);
				ie.discard();
			}
			for (LisovykEntity b : blockers)
				b.leave();
			releaseChumak(level, c, p, true);
		});
	}

	static void releaseChumak(ServerLevel level, LisovykEntity c, @Nullable ServerPlayer p, boolean reward) {
		if (c.phase == 1)
			return;
		c.phase = 1;
		for (UUID id : c.companions)
			if (level.getEntity(id) instanceof Mob m)
				m.setNoAi(false);
		if (p != null) {
			c.say(p, "Рушили! Воли рушили! Спасибі тобі, добрий чоловіче. Тримай за поміч.");
			if (reward)
				ForestStory.give(p, new ItemStack(Items.EMERALD, 2));
		}
		Deception.play(level, c.position(), SoundEvents.COW_AMBIENT, 1F, 0.7F);
		c.leave();
	}

	/** I.41: мисливець (чи дроворуб) у зачарованому грибному колі. */
	static boolean punished(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_PUNISHED) > 0)
			return false;
		BlockPos c = unseenSpot(level, p, 20, 28);
		if (c == null)
			return false;
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI * 2 / 16;
			BlockPos g = Deception.surface(level, Mth.floor(c.getX() + 0.5 + Math.cos(a) * 4.6), Mth.floor(c.getZ() + 0.5 + Math.sin(a) * 4.6));
			if (ForestFeatures.soil(level.getBlockState(g)) && level.getBlockState(g.above()).canBeReplaced())
				ForestEdits.set(level, g.above(), (i % 3 == 0 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState(), 6000);
		}
		LisovykEntity e = at(level, c, p, LisovykEntity.R_PUNISHED, p.getRandom().nextBoolean() ? LisovykModel.LOOK_HUNTER : LisovykModel.LOOK_PEASANT);
		if (e == null)
			return false;
		e.anchor = c;
		e.life = 6000;
		e.variant = p.getRandom().nextInt(6);
		return true;
	}

	public static void breakRing(ServerLevel level, LisovykEntity e) {
		BlockPos c = e.anchor != null ? e.anchor : e.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(c.offset(-6, -3, -6), c.offset(6, 3, 6)))
			if (level.getBlockState(q).is(Blocks.RED_MUSHROOM) || level.getBlockState(q).is(Blocks.BROWN_MUSHROOM)) {
				ForestEdits.restoreNow(level, q.immutable());
				if (level.getBlockState(q).is(Blocks.RED_MUSHROOM) || level.getBlockState(q).is(Blocks.BROWN_MUSHROOM))
					level.destroyBlock(q, false);
			}
	}

	/** I.38: браконьєри біля сильців; місце запам'ятовується як послуга лісовикові. */
	@Nullable
	public static BlockPos poachersFor(ServerLevel level, ServerPlayer p, HiddenForests.Forest f) {
		RandomSource r = p.getRandom();
		for (int k = 0; k < 30; k++) {
			double a = r.nextDouble() * Math.PI * 2;
			int[] t = f.at(a, 0.35 + r.nextDouble() * 0.3);
			if (p.distanceToSqr(t[0], p.getY(), t[1]) < 40 * 40)
				continue;
			if (!level.isLoaded(new BlockPos(t[0], 64, t[1])))
				continue;
			BlockPos b = ground(level, t[0] + 0.5, t[1] + 0.5);
			if (b == null)
				continue;
			for (int i = 0; i < 2; i++) {
				LisovykEntity e = LisovykEntity.spawn(level, Vec3.atBottomCenterOf(b).add(i * 1.5, 0, i), LisovykEntity.R_POACHER, LisovykModel.LOOK_POACHER, p);
				if (e != null) {
					e.anchor = b;
					e.life = 24000;
					e.subject = p.getUUID();
				}
			}
			// сильця
			for (int i = 0; i < 3; i++) {
				BlockPos s = Deception.surface(level, b.getX() + 2 + i * 2, b.getZ() - 2 + i).above();
				if (level.getBlockState(s).isAir())
					ForestEdits.set(level, s, Blocks.TRIPWIRE_HOOK.defaultBlockState(), 24000);
			}
			ForestStory.setTask(p, f.key, b);
			return b;
		}
		return null;
	}

	// ================================================================ головний ліс (II)

	/** II.14: постать у твоєму спорядженні — далеко попереду, в тумані. */
	static boolean self(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_SELF) > 0)
			return false;
		LisovykEntity e = at(level, aheadInFog(level, p, true), p, LisovykEntity.R_SELF, LisovykModel.LOOK_PEASANT);
		if (e == null)
			return false;
		e.setFlag(LisovykEntity.F_SELF, true);
		e.copyGear(p);
		return true;
	}

	static final String[] MEMORIES = {
			"Примарні мисливці йдуть слідом за білою ланню... Відтоді, кажуть, ліс і розгнівався.",
			"Люди в білих сорочках вклоняються старому дубу. Колись тут шанували Господаря — і він шанував людей.",
			"Люди тікають із палаючого села, а дерева зачиняються за ними, мов ворота. Ліс сховав їх від ворога.",
			"Дроворуби валять дуб за дубом. На пеньках проступає роса — ніби ліс плаче."};

	/** II.19: спогади лісу — примарні сцени, що поступово розкривають історію. */
	static boolean memory(ServerPlayer p, HiddenForests.Forest f) {
		int idx = ForestStory.data(p).getInt("Memory") % MEMORIES.length;
		Vec3 center = p.position().add(Deception.horizontalLook(p).scale(15));
		if (!siteMemory(p, idx, center.x, center.z)) return false;
		ForestStory.data(p).putInt("Memory", idx + 1);
		return true;
	}

	static boolean siteMemory(ServerPlayer p, int idx, double x, double z) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_MEMORY) > 0)
			return false;
		Vec3 look = Deception.horizontalLook(p);
		BlockPos cb = ground(level, x, z);
		if (cb == null)
			return false;
		Vec3 side = new Vec3(-look.z, 0, look.x);
		int n = idx == 1 ? 5 : 3;
		int made = 0;
		for (int i = 0; i < n; i++) {
			Vec3 at;
			int pose = -1, look2 = LisovykModel.LOOK_PEASANT, variant = 0;
			Vec3 to = null;
			if (idx == 1) { // обряд: коло
				double a = i * Math.PI * 2 / n;
				at = Vec3.atBottomCenterOf(cb).add(Math.cos(a) * 3, 0, Math.sin(a) * 3);
				pose = LisovykModel.BOW;
			} else if (idx == 0) { // мисливці вервечкою
				at = Vec3.atBottomCenterOf(cb).add(side.scale(-8 + i * -2.2));
				to = Vec3.atBottomCenterOf(cb).add(side.scale(14));
				look2 = LisovykModel.LOOK_HUNTER;
			} else if (idx == 2) { // утікачі
				at = Vec3.atBottomCenterOf(cb).add(side.scale(-9 - i * 1.5)).add(look.scale(i - 1));
				to = Vec3.atBottomCenterOf(cb).add(side.scale(16));
				pose = LisovykModel.RUN;
				variant = 2;
			} else { // дроворуби
				at = Vec3.atBottomCenterOf(cb).add(side.scale(-4 + i * 4));
				pose = LisovykModel.CHOP;
				look2 = LisovykModel.LOOK_PEASANT;
			}
			LisovykEntity e = LisovykEntity.spawn(level, LisovykEntity.surface(level, at.x, at.z), LisovykEntity.R_MEMORY, look2, p);
			if (e == null)
				continue;
			made++;
			e.setFlag(LisovykEntity.F_GHOST, true);
			e.setPoseId(pose);
			e.to = to;
			e.variant = variant;
			e.anchor = cb;
			e.life = 600;
		}
		if (made == 0) return false;
		p.displayClientMessage(Component.literal("§7§o" + MEMORIES[idx]), false);
		Deception.play(level, Vec3.atCenterOf(cb), ForestContent.hush, 0.8F, 0.8F);
		return true;
	}

	/** II.20: варта оточує, не нападаючи; потім один веде до сторожа. */
	static boolean watch(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_WATCH) > 0)
			return false;
		int made = 0;
		for (int i = 0; i < 5; i++) {
			LisovykEntity e = spawnUnseen(level, p, 16, 24, LisovykEntity.R_WATCH, LisovykModel.LOOK_GUARD);
			if (e != null) {
				e.variant = i;
				e.setFlag(LisovykEntity.F_STAFF, true);
				made++;
			}
		}
		return made > 2;
	}

	/** II.21: «Веду до Господаря», а заводить в інший кінець лісу. */
	static boolean falseInvite(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_FALSE_GUIDE) > 0)
			return false;
		LisovykEntity e = at(level, trunkNear(level, p, 8, 14), p, LisovykEntity.R_FALSE_GUIDE, LisovykModel.LOOK_PRANK);
		if (e == null)
			return false;
		double a = Math.atan2(p.getZ() - f.cz, p.getX() - f.cx) + Math.PI * (0.6 + p.getRandom().nextDouble() * 0.5);
		int[] t = f.at(a, 0.78);
		e.dest = Deception.surface(level, t[0], t[1]).above();
		return true;
	}

	/** II.16: мовчазний провідник — до сторожа або до виходу. */
	static boolean silentGuide(ServerPlayer p, HiddenForests.Forest f, boolean out) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_GUIDE) > 0)
			return false;
		BlockPos dest = out ? ForestStory.exitFor(level, f, p.position()) : ForestStory.placePos(level, f, HiddenForests.Trails.P_SIGN);
		if (dest == null)
			return false;
		LisovykEntity e = at(level, trunkNear(level, p, 8, 14), p, LisovykEntity.R_GUIDE, LisovykModel.LOOK_GUARD);
		if (e == null)
			return false;
		e.dest = dest;
		e.variant = 1; // мовчить
		return true;
	}

	/** Моховик виводить заблукалого до узлісся: маленький, біжить попереду й чекає, махає рукою. */
	static boolean mossGuide(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (count(level, p, LisovykEntity.R_GUIDE) > 0)
			return false;
		BlockPos dest = ForestStory.exitFor(level, f, p.position());
		if (dest == null)
			return false;
		LisovykEntity e = at(level, unseenSpot(level, p, 6, 12), p, LisovykEntity.R_GUIDE, LisovykModel.LOOK_MOKHOVYK);
		if (e == null)
			return false;
		e.dest = dest;
		e.variant = 2;
		e.life = 4800;
		Deception.play(level, e.position().add(0, 0.8, 0), ForestContent.whistle, 0.7F, 1.6F);
		p.displayClientMessage(net.minecraft.network.chat.Component.literal("§7§oЗ-під папороті визирає моховик і махає тобі: за мною, за мною!"), true);
		return true;
	}

	/** II.4: велетенські сліди впоперек стежки. */
	static boolean giantSteps(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 look = Deception.horizontalLook(p);
		Vec3 dir = new Vec3(-look.z, 0, look.x);
		Vec3 start = p.position().add(look.scale(7)).add(dir.scale(-10));
		Direction facing = Direction.getNearest(dir.x, 0, dir.z);
		int placed = 0;
		for (int i = 0; i < 6; i++) {
			Vec3 c = start.add(dir.scale(i * 4.5)).add(look.scale(i % 2 == 0 ? 1.4 : -1.4));
			if (track(level, p, c, ForestItems.giantTracks, facing, i % 2 == 1)) placed++;
		}
		if (placed >= 2) Deception.play(level, start, ForestContent.steps, 1.3F, .49F);
		return placed >= 2;
	}

	private record SceneMob(Mob mob, long until) {
	}

	private static final List<SceneMob> SCENE = new ArrayList<>();

	/** II.5: вовк і заєць стоять поряд і мирно дивляться на гравця. */
	static boolean peaceAnimals(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		BlockPos b = unseenSpot(level, p, 12, 18);
		if (b == null)
			return false;
		EntityType<?>[] kinds = {EntityType.WOLF, ForestContent.whiteDeer, EntityType.RABBIT, EntityType.FOX};
		for (int i = 0; i < kinds.length; i++) {
			BlockPos q = ground(level, b.getX() + 0.5 + (i % 2) * 1.6 - 0.8, b.getZ() + 0.5 + (i / 2) * 1.6 - 0.8);
			if (q == null || !(kinds[i].create(level) instanceof Mob m))
				continue;
			m.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, LisovykEntity.facing(Vec3.atBottomCenterOf(q), p.position()), 0);
			m.setYHeadRot(m.getYRot());
			m.yBodyRot = m.getYRot();
			m.setNoAi(true);
			m.addTag("mythology_olenchik_forest_scene");
			level.addFreshEntity(m);
			SCENE.add(new SceneMob(m, level.getGameTime() + 700));
		}
		return true;
	}

	/** II.6: обличчя в корі — тоне в стовбурі й проступає на іншому, щойно гравець відвернеться. */
	private static final Map<UUID, Integer> FACES = new HashMap<>();

	static boolean face(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Integer oldId = FACES.get(p.getUUID());
		ForestFace old = oldId != null && level.getEntity(oldId) instanceof ForestFace f ? f : null;
		if (old != null && !Deception.unseen(p, old.blockPosition(), fog(p)))
			return false;
		RandomSource r = p.getRandom();
		for (int k = 0; k < 40; k++) {
			double a = r.nextDouble() * Math.PI * 2, d = 7 + r.nextDouble() * 10;
			int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
			for (int y = p.getBlockY() + 2; y >= p.getBlockY() - 3; y--) {
				BlockPos t = new BlockPos(x, y, z);
				if (!level.getBlockState(t).is(BlockTags.LOGS) || !level.getBlockState(t.below()).is(BlockTags.LOGS))
					continue;
				if (!Deception.unseen(p, t, 999) || !level.getEntitiesOfClass(ForestFace.class, new AABB(t).inflate(2)).isEmpty())
					break;
				Direction side = ForestTrees.sideToward(level, t, p.position(), false);
				if (side == null)
					break;
				ForestFace nf = ForestFace.attach(level, t, side, ForestTrees.Kind.OBSERVER, ForestFace.F_WANDER);
				if (nf == null)
					break;
				nf.life = 2400;
				if (old != null)
					old.sink(30);
				FACES.put(p.getUUID(), nf.getId());
				return true;
			}
		}
		return false;
	}

	/** Обличчя перебирається на інший стовбур, коли гравець, побачивши його, відвернувся. */
	static void tickFace(ServerPlayer p) {
		Integer id = FACES.get(p.getUUID());
		if (id == null)
			return;
		ServerLevel level = p.serverLevel();
		if (!(level.getEntity(id) instanceof ForestFace f) || f.isRemoved()) {
			FACES.remove(p.getUUID());
			return;
		}
		if (f.distanceToSqr(p) > 40 * 40) {
			f.sink(30);
			FACES.remove(p.getUUID());
			return;
		}
		if (Deception.unseen(p, f.blockPosition(), 999) && p.getRandom().nextInt(5) == 0 && f.distanceToSqr(p) > 16)
			face(p);
	}

	/** II.26: живі дерева перекривають стежку попереду. */
	static boolean treesBlock(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 look = Deception.horizontalLook(p);
		BlockPos trail = Deception.trailNear(level, BlockPos.containing(p.position().add(look.scale(17))), 5);
		if (trail == null) return false;
		Vec3 side = new Vec3(-look.z, 0, look.x);
		List<BlockPos> feet = new ArrayList<>();
		for (int distance : new int[]{-3, 3}) {
			Vec3 end = Vec3.atCenterOf(trail).add(side.scale(distance));
			BlockPos ground = ForestWandering.ground(level, Mth.floor(end.x), Mth.floor(end.z), trail.getY(), 3);
			if (ground != null && !ground.equals(trail) && ground.closerThan(p.blockPosition(), 28)) feet.add(ground);
		}
		if (feet.isEmpty()) return false;
		Deception.play(level, Vec3.atCenterOf(trail), ForestContent.creak, 1.2F, .66F);
		for (BlockPos foot : feet) {
			for (int height = 1; height <= 3; height++) {
				BlockPos root = foot.above(height);
				Deception.schedule(p, 4 + height * 6, () -> growRoot(level, root, root.below()));
			}
			Direction toward = Direction.getNearest(trail.getX() - foot.getX(), 0, trail.getZ() - foot.getZ());
			BlockPos base = foot.above(2);
			for (int length = 1; length <= 2; length++) {
				BlockPos branch = base.relative(toward, length);
				Deception.schedule(p, 24 + length * 7, () -> growRoot(level, branch, branch.relative(toward.getOpposite())));
			}
		}
		return true;
	}

	static boolean growRoot(ServerLevel level, BlockPos pos, BlockPos support) {
		if (!level.isLoaded(pos) || !level.isLoaded(support) || !level.getBlockState(pos).isAir()
				|| !level.getBlockState(support).blocksMotion()
				|| !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(pos)).isEmpty())
			return false;
		BlockState root = Blocks.MANGROVE_ROOTS.defaultBlockState();
		if (!ForestEdits.set(level, pos, root, 1200)) return false;
			level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, root),
					pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 12, .36, .4, .36, .1);
		return true;
	}

	/** II.40: Господар проходить між деревами. */
	static boolean masterWalk(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		if (!ForestStory.metMaster(p) || count(level, p, LisovykEntity.R_MASTER_WALK) > 0)
			return false;
		Vec3 look = Deception.horizontalLook(p), side = new Vec3(-look.z, 0, look.x);
		double d = Math.max(16, fog(p) * 0.75);
		int sgn = p.getRandom().nextBoolean() ? 1 : -1;
		Vec3 from = p.position().add(look.scale(d)).add(side.scale(-34 * sgn)), to = p.position().add(look.scale(d)).add(side.scale(34 * sgn));
		LisovykEntity e = LisovykEntity.spawn(level, LisovykEntity.surface(level, from.x, from.z), LisovykEntity.R_MASTER_WALK, LisovykModel.LOOK_MASTER, p);
		if (e == null)
			return false;
		e.setSize(3.0F);
		e.setFlag(LisovykEntity.F_STAFF, true);
		e.to = to;
		e.life = 1400;
		Deception.play(level, from, ForestContent.masterVoice, 1.4F, 0.9F);
		return true;
	}

	/** II.18: білий олень веде до прихованої (безпечної) галявини, але не до серця. */
	static boolean deer(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (ForestContent.whiteDeer == null || !level.getEntitiesOfClass(WhiteDeerEntity.class, p.getBoundingBox().inflate(80), deer -> !deer.wild()).isEmpty())
			return false;
		BlockPos dest = ForestStory.placePos(level, f, HiddenForests.Trails.P_SAFE_GLADE);
		BlockPos b = trunkNear(level, p, 12, 20);
		if (dest == null || b == null)
			return false;
		WhiteDeerEntity d = ForestContent.whiteDeer.create(level);
		if (d == null)
			return false;
		d.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, LisovykEntity.facing(Vec3.atBottomCenterOf(b), p.position()), 0);
		d.guide(p, dest);
		level.addFreshEntity(d);
		return true;
	}

	/** II.23 / II.24: на порозі внутрішніх володінь усе живе завмирає й дивиться на гравця. */
	public static void freezeAndStare(ServerLevel level, ServerPlayer p) {
		List<LisovykEntity> ls = level.getEntitiesOfClass(LisovykEntity.class, p.getBoundingBox().inflate(64), e -> e.transientRole());
		for (LisovykEntity e : ls) {
			e.setFlag(LisovykEntity.F_FROZEN, true);
			Deception.schedule(p, 160 + level.random.nextInt(60), () -> e.setFlag(LisovykEntity.F_FROZEN, false));
		}
		List<Animal> as = level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(32));
		for (Animal a : as) {
			a.getNavigation().stop();
			a.getLookControl().setLookAt(p, 60, 60);
			Deception.schedule(p, 5, () -> a.getLookControl().setLookAt(p, 60, 60));
			Deception.schedule(p, 30, () -> a.getLookControl().setLookAt(p, 60, 60));
			Deception.schedule(p, 60, () -> a.getLookControl().setLookAt(p, 60, 60));
			Deception.schedule(p, 90, () -> {
				Vec3 away = a.position().add(a.position().subtract(p.position()).normalize().scale(12));
				a.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
			});
		}
		Deception.hush(p, 150);
		Deception.play(level, p.position().add(0, 1, 0), ForestContent.hush, 1F, 0.8F);
		Deception.schedule(p, 40, () -> Deception.play(level, p.position().add(0, 1, 0), ForestContent.heartbeat, 0.8F, 0.9F));
		if (!ls.isEmpty() || !as.isEmpty())
			p.displayClientMessage(Component.literal("Усе довкола завмерло. Навіть вітер."), true);
	}

	/** II.35: зібрання лісовиків перед Господарем. */
	public static void gathering(ServerLevel level, ServerPlayer p, HiddenForests.Forest f) {
		if (ForestStory.data(p).getBoolean("Gathered"))
			return;
		int[] site = f.trails().place(HiddenForests.Trails.P_HEART);
		if (site == null) return;
		ForestStory.data(p).putBoolean("Gathered", true);
		int ground = level.getChunkSource().getGenerator().getBaseHeight(site[0], site[1],
				Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
		BlockPos heart = new BlockPos(site[0], ground, site[1]);
		for (int i = 0; i < 6; i++) {
			double a = i * Math.PI * 2 / 6 + 0.3;
			Vec3 at = Vec3.atBottomCenterOf(heart).add(Math.cos(a) * 9, 0, Math.sin(a) * 9);
			BlockPos b = ground(level, at.x, at.z);
			if (b == null)
				continue;
			LisovykEntity e = LisovykEntity.spawn(level, Vec3.atBottomCenterOf(b), LisovykEntity.R_GATHER, i % 3 == 0 ? LisovykModel.LOOK_OLD : i % 3 == 1 ? LisovykModel.LOOK_GUARD : LisovykModel.LOOK_PRANK, p);
			if (e != null) {
				e.anchor = heart;
				e.variant = i;
				e.life = 2600;
				e.setFlag(LisovykEntity.F_FADING, true);
				Deception.schedule(p, 5 + i * 8, () -> e.setFlag(LisovykEntity.F_FADING, false));
			}
		}
		p.displayClientMessage(Component.literal("З хащів виходять лісовики — з вістями до Господаря."), true);
	}

	/** Очі між стовбурами в лісі та після вирубки поза ним. */
	static boolean eyes(ServerLevel level, ServerPlayer p, int n) {
		if (count(level, p, LisovykEntity.R_EYES) > 0)
			return false;
		boolean appeared = false;
		Vec3 look = Deception.horizontalLook(p);
		Vec3 side = new Vec3(-look.z, 0, look.x);
		for (int i = 0; i < Math.max(1, n); i++) {
			BlockPos spot = null;
			for (int attempt = 0; attempt < 12 && spot == null; attempt++) {
				Vec3 q = p.position().add(look.scale(12 + p.getRandom().nextInt(10)))
						.add(side.scale((i % 2 == 0 ? 1 : -1) * (3 + p.getRandom().nextInt(5))));
				BlockPos candidate = ground(level, q.x, q.z);
				if (candidate == null || Math.abs(candidate.getY() - p.getY()) > 5) continue;
				Vec3 eyes = Vec3.atBottomCenterOf(candidate).add(0, 1.6, 0);
				if (!LisovykEntity.behindTrunk(level, p, eyes)) spot = candidate;
			}
			if (spot == null) spot = aheadInFog(level, p, false);
			LisovykEntity e = at(level, spot, p, LisovykEntity.R_EYES, LisovykModel.LOOK_OLD);
			if (e == null)
				continue;
			e.setFlag(LisovykEntity.F_EYES, true);
			e.life = 500;
			appeared = true;
		}
		if (appeared) Deception.play(level, p.position().add(Deception.horizontalLook(p).scale(11)), ForestContent.rustle, 0.7F, 0.6F);
		return appeared;
	}

	static boolean wounded(ServerPlayer player) {
		ServerLevel level = player.serverLevel();
		if (!level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(36),
				animal -> animal.getTags().contains("mythology_olenchik_wounded")).isEmpty()) return false;
		Vec3 hint = player.position().add(Deception.horizontalLook(player).scale(10));
		BlockPos spot = ground(level, hint.x, hint.z);
		if (spot == null) return false;
		Fox fox = EntityType.FOX.create(level);
		if (fox == null) return false;
		fox.moveTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5, player.getYRot(), 0);
		fox.addTag("mythology_olenchik_wounded");
		fox.addTag("mythology_olenchik_forest_scene");
		fox.setHealth(4);
		fox.setNoAi(true);
		if (!level.addFreshEntity(fox)) return false;
		Deception.play(level, Vec3.atCenterOf(spot), SoundEvents.FOX_HURT, 1.1F, .9F);
		level.sendParticles(ParticleTypes.ANGRY_VILLAGER, fox.getX(), fox.getY() + .6, fox.getZ(), 3, .15, .15, .15, 0);
		SCENE.add(new SceneMob(fox, level.getGameTime() + 2400));
		return true;
	}

	/** Звірі з мирних сцен розходяться, коли гравець не дивиться. */
	static void serverTick(ServerLevel level) {
		long now = level.getGameTime();
		for (Iterator<SceneMob> it = SCENE.iterator(); it.hasNext(); ) {
			SceneMob s = it.next();
			Mob m = s.mob();
			if (!m.isAlive()) {
				it.remove();
				continue;
			}
			Player p = level.getNearestPlayer(m, 64);
			if (p != null)
				m.setYHeadRot(LisovykEntity.facing(m.position(), p.position()));
			if (now < s.until())
				continue;
			if (p == null || Deception.unseen(p, m.blockPosition(), 999) || p.distanceTo(m) > 40) {
				m.discard();
				it.remove();
			}
		}
	}

	static void clear() {
		SCENE.clear();
		FACES.clear();
	}

	static boolean isAnimal(Mob m) {
		return m instanceof Wolf || m instanceof Rabbit || m instanceof Fox || m instanceof WhiteDeerEntity;
	}

}
