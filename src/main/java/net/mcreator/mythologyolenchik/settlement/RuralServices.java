package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class RuralServices {
	private RuralServices() {}

	static SettlerEntity.Plan plan(ServerLevel l, Settlement s, SettlerEntity worker, Building home, int hour) {
		var prof = worker.profession();
		if (home.type() == BuildingType.BAKERY && prof == Profession.BAKER && hour >= 6 && hour < 12)
			return new SettlerEntity.Plan(RuralBuildings.work(home), SettlerEntity.BAKE, .84F, Items.WHEAT, false, false);
		int bath = s.find(BuildingType.BATHHOUSE);
		if (bath >= 0 && hour >= 14 && hour <= 19 && (prof == Profession.BATHKEEPER || !worker.child()
				&& Math.floorMod(Village.day(l) + worker.homeIndex(), 5) == 0)) {
			Building b = s.buildings.get(bath);
			BlockPos at = prof == Profession.BATHKEEPER ? RuralBuildings.local(b, 2, 1, b.d() - 3)
					: RuralBuildings.local(b, b.w() - 3, 1, b.d() - 3);
			return new SettlerEntity.Plan(at, SettlerEntity.STEAM_BATH, .83F, prof == Profession.BATHKEEPER ? Items.BUCKET : Items.BIRCH_LEAVES, false, false);
		}
		return null;
	}

	static boolean wheelwright(Settlement s, SettlerEntity e) {
		Building b = s.building(e.homeIndex());
		return e.profession() == Profession.CARPENTER && b != null && b.type() == BuildingType.WHEELWRIGHT;
	}

	static Building bakery(SettlerEntity worker) {
		if (worker.profession() != Profession.BAKER || worker.settlement() == null)
			return null;
		Building b = worker.settlement().building(worker.homeIndex());
		return b != null && b.type() == BuildingType.BAKERY ? b : null;
	}

	static Container bakeryStock(SettlerEntity worker, boolean bread) {
		Building b = bakery(worker);
		if (b == null || !(worker.level() instanceof ServerLevel l))
			return null;
		return RuralFarm.container(l, bread ? RuralBuildings.local(b, b.w() - 2, 1, 5) : RuralBuildings.local(b, 1, 1, 1));
	}

	static void bake(ServerLevel level, SettlerEntity worker) {
		if (worker.profession() != Profession.BAKER)
			return;
		Settlement s = worker.settlement();
		Building b = s == null ? null : s.building(worker.homeIndex());
		if (b == null || b.type() != BuildingType.BAKERY)
			return;
		long time = level.getGameTime();
		long last = worker.getPersistentData().getLong("RuralBakeAt");
		if (time - last < 200)
			return;
		BlockPos oven = RuralBuildings.local(b, 2, 1, b.d() - 2);
		if (!level.getBlockState(oven).is(Blocks.SMOKER))
			return;
		Container bin = RuralFarm.container(level, RuralBuildings.local(b, 1, 1, 1));
		int granary = s.find(BuildingType.GRANARY);
		if (RuralFarm.count(bin, Items.WHEAT) < 3 && granary >= 0)
			for (BlockPos at : RuralBuildings.storage(s.buildings.get(granary))) {
				Container source = RuralFarm.container(level, at);
				if (RuralFarm.take(source, Items.WHEAT, 3)) {
					if (!RuralFarm.add(bin, new ItemStack(Items.WHEAT, 3)))
						RuralFarm.add(source, new ItemStack(Items.WHEAT, 3));
					break;
				}
			}
		Container bread = RuralFarm.container(level, RuralBuildings.local(b, b.w() - 2, 1, 5));
		if (RuralFarm.count(bin, Items.WHEAT) < 3 || !RuralFarm.add(bread, new ItemStack(Items.BREAD)))
			return;
		RuralFarm.take(bin, Items.WHEAT, 3);
		worker.getPersistentData().putLong("RuralBakeAt", time);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, oven.getX() + .5, oven.getY() + 1.3, oven.getZ() + .5, 3, .25, .16, .25, .018);
		worker.playSound(SoundEvents.FURNACE_FIRE_CRACKLE, .6F, 1);
		VillageMarket.produced(worker);
	}

	static void millCarts(ServerLevel level, Building mill) {
		if (mill.w() < 13 || mill.h() == 7)
			return;
		float yaw = mill.facing().toYRot();
		for (int z : new int[] {3, 7}) {
			BlockPos pos = mill.local(mill.pw() - 1, 1, z);
			if (!level.isPositionEntityTicking(pos) || !SettlerEntity.walkable(level, pos)
					|| !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP))
				continue;
			HandCartEntity cart = SettlementContent.handCart.create(level);
			if (cart == null)
				continue;
			cart.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, yaw, 0);
			if (!level.noCollision(cart))
				continue;
			cart.setYBodyRot(yaw);
			cart.setYHeadRot(yaw);
			cart.cargo().setItem(0, new ItemStack(Items.WHEAT, 16));
			cart.cargo().setItem(3, new ItemStack(Items.HAY_BLOCK, 2));
			level.addFreshEntity(cart);
		}
	}

	static void steam(ServerLevel level, SettlerEntity worker, BlockPos at) {
		if (worker.profession() == Profession.BATHKEEPER) {
			worker.swing(InteractionHand.MAIN_HAND);
			worker.playSound(SoundEvents.GENERIC_SPLASH, .35F, .75F);
		}
		level.sendParticles(ParticleTypes.CLOUD, at.getX() + .5, at.getY() + .8, at.getZ() + .5, 4, .38, .23, .38, .019);
		if (worker.getRandom().nextInt(7) == 0)
			worker.say("Додай трохи води на каміння, тоді буде добра пара.");
	}
}

