package net.mcreator.mythologyolenchik.forest;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.client.model.LisovykModel;

/**
 * Нові омани лісовика на шляху (додатково до Deception/Apparitions):
 * <ul>
 * <li>CAMPFIRE — у тумані горить чуже вогнище, біля нього хтось сидить; підійдеш — лише холодний попіл.</li>
 * <li>CARVED — на корі свіжо вирізано ім'я гравця й стрілку з дороги.</li>
 * <li>LANTERN — уночі між деревами хтось іде з ліхтарем і віддаляється, вогник переходить від стовбура до стовбура.</li>
 * <li>BELL — у хащі дзеленчить коров'ячий дзвіночок: «заблукала корівка» відходить усе далі від стежки.</li>
 * <li>THROWN — з крони в гравця летять жолуді й шишки, а нагорі хтось хихоче.</li>
 * <li>WREATH — на стежці лежить свіжий віночок із польових квітів, наче його щойно загубила дівчина; поруч — дитячий сміх.</li>
 * </ul>
 * Усі зміни блоків — тимчасові (ForestEdits), лісовик з'являється лише там, де його не видно.
 */
final class ForestOmens {
	private ForestOmens() {
	}

	// ---------------------------------------------------------------- чуже вогнище

	static boolean campfire(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		BlockPos fire = Apparitions.aheadInFog(level, p, false);
		if (fire == null || p.distanceToSqr(Vec3.atCenterOf(fire)) < 18 * 18)
			return false;
		if (!level.getBlockState(fire).canBeReplaced() || !level.getBlockState(fire.below()).isFaceSturdy(level, fire.below(), Direction.UP))
			return false;
		if (!ForestEdits.set(level, fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false), 2400))
			return false;
		// пеньок-сидіння
		BlockPos seat = null;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos s = fire.relative(d, 2);
			if (Apparitions.standable(level, s)) {
				seat = s;
				break;
			}
		}
		LisovykEntity sitter = seat == null ? null : Apparitions.at(level, seat, p, LisovykEntity.R_IDLE,
				p.getRandom().nextInt(3) == 0 ? LisovykModel.LOOK_OLDMAN : LisovykModel.LOOK_PEASANT);
		if (sitter != null) {
			sitter.setPoseId(LisovykModel.SIT);
			sitter.faceTo(Vec3.atBottomCenterOf(fire));
			sitter.life = 900;
		}
		watchFire(p, fire, sitter, 0);
		return true;
	}

	private static void watchFire(ServerPlayer p, BlockPos fire, @Nullable LisovykEntity sitter, int step) {
		Deception.schedule(p, 10, () -> {
			ServerLevel level = p.serverLevel();
			if (!p.isAlive() || p.level() != level || step > 180) {
				douse(level, fire);
				if (sitter != null && sitter.isAlive())
					sitter.leave();
				return;
			}
			double d = p.distanceToSqr(Vec3.atCenterOf(fire));
			if (step % 4 == 0 && level.getBlockState(fire).is(Blocks.CAMPFIRE))
				Deception.play(level, Vec3.atCenterOf(fire), SoundEvents.CAMPFIRE_CRACKLE, 0.9F, 0.9F);
			if (sitter != null && sitter.isAlive() && d < 13 * 13) {
				if (sitter.unseenByAll(level))
					sitter.discard();
				else if (d < 9 * 9)
					sitter.leave();
			}
			if (d < 8 * 8 && Deception.unseen(p, fire, Deception.fogFor(p)) || d < 4.5 * 4.5) {
				douse(level, fire);
				if (d < 8 * 8)
					p.displayClientMessage(Component.literal("§7§oПопіл холодний, наче тут ніхто не палив уже багато днів."), true);
				return;
			}
			watchFire(p, fire, sitter, step + 1);
		});
	}

	private static void douse(ServerLevel level, BlockPos fire) {
		BlockState s = level.getBlockState(fire);
		if (s.is(Blocks.CAMPFIRE) && s.getValue(CampfireBlock.LIT)) {
			level.setBlock(fire, s.setValue(CampfireBlock.LIT, false), 2);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, fire.getX() + 0.5, fire.getY() + 0.4, fire.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.01);
		}
	}

	// ---------------------------------------------------------------- ім'я на корі

	static boolean carved(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		Vec3 look = Deception.horizontalLook(p);
		for (int k = 0; k < 24; k++) {
			double a = Math.atan2(look.z, look.x) + (r.nextDouble() - 0.5) * 1.1;
			double dist = 6 + r.nextDouble() * 8;
			BlockPos base = Deception.surface(level, Mth.floor(p.getX() + Math.cos(a) * dist), Mth.floor(p.getZ() + Math.sin(a) * dist));
			// шукаємо стовбур на рівні очей
			BlockPos log = null;
			for (int dy = -1; dy <= 3 && log == null; dy++) {
				BlockPos b = new BlockPos(base.getX(), p.getBlockY() + dy, base.getZ());
				if (level.getBlockState(b).is(BlockTags.LOGS) && level.getBlockState(b.above()).is(BlockTags.LOGS))
					log = b;
			}
			if (log == null || ForestEdits.edited(log))
				continue;
			// бік стовбура, звернений до гравця
			Direction face = Direction.getNearest(p.getX() - (log.getX() + 0.5), 0, p.getZ() - (log.getZ() + 0.5));
			BlockPos at = log.relative(face).above(Math.max(0, p.getBlockY() + 1 - log.getY()));
			if (!level.getBlockState(at).isAir() || !level.getBlockState(at.relative(face.getOpposite())).is(BlockTags.LOGS))
				continue;
			if (!Deception.unseen(p, at, Deception.fogFor(p)) && p.distanceToSqr(Vec3.atCenterOf(at)) < 64)
				continue;
			BlockState sign = Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, face);
			if (!ForestEdits.set(level, at, sign, 2400))
				continue;
			if (level.getBlockEntity(at) instanceof SignBlockEntity be) {
				String name = p.getGameProfile().getName();
				String[] lines = r.nextBoolean()
						? new String[]{name, "сюди", "<<<", ""}
						: new String[]{"", name + ",", "повертайся", "додому →"};
				var text = be.getFrontText();
				for (int i = 0; i < 4; i++)
					text = text.setMessage(i, Component.literal(lines[i]));
				be.setText(text.setColor(net.minecraft.world.item.DyeColor.BROWN), true);
				be.setWaxed(true);
				be.setChanged();
				level.sendBlockUpdated(at, sign, sign, 3);
			}
			Deception.play(level, Vec3.atCenterOf(at), ForestContent.twig, 0.8F, 0.7F);
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- ліхтар між деревами

	static boolean lantern(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		if (level.isDay())
			return false;
		RandomSource r = p.getRandom();
		Vec3 look = Deception.horizontalLook(p);
		Vec3 side = new Vec3(-look.z, 0, look.x).scale(r.nextBoolean() ? 1 : -1);
		Vec3 start = p.position().add(look.scale(16)).add(side.scale(-4));
		Vec3 away = look.add(side.scale(0.8)).normalize();
		walkLantern(p, start, away, 0, null);
		return true;
	}

	private static void walkLantern(ServerPlayer p, Vec3 at, Vec3 dir, int step, @Nullable BlockPos prev) {
		Deception.schedule(p, step == 0 ? 0 : 26, () -> {
			ServerLevel level = p.serverLevel();
			if (prev != null && level.getBlockState(prev).is(Blocks.LANTERN))
				level.setBlock(prev, Blocks.AIR.defaultBlockState(), 2);
			if (step >= 12 || !p.isAlive())
				return;
			BlockPos g = Apparitions.ground(level, at.x, at.z);
			BlockPos placed = null;
			if (g != null && level.getBlockState(g).isAir() && level.getBlockState(g.below()).isFaceSturdy(level, g.below(), Direction.UP)
					&& p.distanceToSqr(Vec3.atCenterOf(g)) > 10 * 10) {
				if (ForestEdits.set(level, g, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 60))
					placed = g;
				if (step % 3 == 0)
					Deception.play(level, Vec3.atCenterOf(g), ForestContent.steps, 0.6F, 1.05F);
			}
			Vec3 next = at.add(dir.scale(2.2)).add((p.getRandom().nextDouble() - 0.5) * 1.2, 0, (p.getRandom().nextDouble() - 0.5) * 1.2);
			walkLantern(p, next, dir, step + 1, placed);
		});
	}

	// ---------------------------------------------------------------- дзвіночок корови

	static boolean bell(ServerPlayer p, HiddenForests.Forest f) {
		RandomSource r = p.getRandom();
		Vec3 look = Deception.horizontalLook(p);
		Vec3 dir = look.yRot((float) ((r.nextBoolean() ? 1 : -1) * (0.9 + r.nextDouble() * 0.5)));
		for (int i = 0; i < 8; i++) {
			int n = i;
			Deception.schedule(p, 20 + i * 34 + r.nextInt(10), () -> {
				ServerLevel level = p.serverLevel();
				Vec3 at = p.position().add(dir.scale(14 + n * 3.5)).add(0, 1, 0);
				Deception.play(level, at, SoundEvents.NOTE_BLOCK_BELL.value(), 0.55F - n * 0.04F, 0.5F + (n % 2) * 0.06F);
				if (n == 3)
					Deception.play(level, at, SoundEvents.COW_AMBIENT, 0.6F, 0.75F);
			});
		}
		p.displayClientMessage(Component.literal("§7§oДесь у хащі дзеленчить дзвіночок — ніби корова відбилася від череди."), true);
		return true;
	}

	// ---------------------------------------------------------------- жолуді з крони

	static boolean thrown(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		BlockPos above = null;
		for (int dy = 3; dy < 9; dy++) {
			BlockPos b = p.blockPosition().above(dy).offset(r.nextInt(3) - 1, 0, r.nextInt(3) - 1);
			if (level.getBlockState(b).is(BlockTags.LEAVES)) {
				above = b.below();
				break;
			}
		}
		if (above == null)
			return false;
		BlockPos from = above;
		for (int i = 0; i < 3 + r.nextInt(3); i++) {
			int n = i;
			Deception.schedule(p, n * 12 + r.nextInt(6), () -> {
				ItemStack s = new ItemStack(r.nextBoolean() ? Items.STICK : Items.SWEET_BERRIES);
				ItemEntity it = new ItemEntity(level, from.getX() + 0.5, from.getY() + 0.2, from.getZ() + 0.5, s);
				Vec3 to = p.position().add(0, 1.2, 0).subtract(it.position()).normalize().scale(0.35);
				it.setDeltaMovement(to);
				it.setPickUpDelay(40);
				it.lifespan = 200;
				level.addFreshEntity(it);
				level.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, from.getX() + 0.5, from.getY() + 0.5, from.getZ() + 0.5, 4, 0.6, 0.3, 0.6, 0);
				Deception.play(level, Vec3.atCenterOf(from), ForestContent.rustle, 0.7F, 1.4F);
			});
		}
		Deception.schedule(p, 50, () -> Deception.play(level, Vec3.atCenterOf(from).add(0, 2, 0), ForestContent.laugh, 0.9F, 1.35F));
		return true;
	}

	// ---------------------------------------------------------------- віночок на стежці

	static boolean wreath(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		BlockPos at = Apparitions.aheadInFog(level, p, true);
		if (at == null)
			return false;
		BlockState[] flowers = {Blocks.CORNFLOWER.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(),
				Blocks.DANDELION.defaultBlockState()};
		int placed = 0;
		int[][] ring = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
		for (int i = 0; i < ring.length; i++) {
			BlockPos b = at.offset(ring[i][0], 0, ring[i][1]);
			if (level.getBlockState(b).isAir() && level.getBlockState(b.below()).is(BlockTags.DIRT)
					&& ForestEdits.set(level, b, flowers[i % flowers.length], 1800))
				placed++;
		}
		if (placed < 5)
			return false;
		Deception.schedule(p, 40, () -> Deception.play(level, Vec3.atCenterOf(at).add(0, 1, 0), ForestContent.laugh, 0.6F, 1.7F));
		return true;
	}
}
