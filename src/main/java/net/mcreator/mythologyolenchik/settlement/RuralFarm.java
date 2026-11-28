package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import net.mcreator.mythologyolenchik.decor.CityDecorBlocks;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.settlement.Farms.Farm;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;

final class RuralFarm {
	private RuralFarm() {}

	static boolean hasBarn(Farmyard.Style style) {
		return style == Farmyard.Style.FAMILY || style == Farmyard.Style.LARGE;
	}

	static boolean barnArea(Farmyard.Style style, int a, int b) {
		return hasBarn(style) && a >= -16 && a <= -9 && b >= 0 && b <= 4;
	}

	static void barn(ServerLevel level, Farm f, Farmyard.Style style) {
		if (!hasBarn(style))
			return;
		BlockPos origin = Farms.ground(level, f.cell(-9, 0));
		int wholeY = Farms.ground(level, f.cell(-12, 3)).getY();
		origin = origin.atY(wholeY);
		var bounds = SettlementPieces.Plot.box(origin, f.out.getOpposite(), 8, 5);
		var b = new Builder(level, bounds, origin, f.out.getOpposite());
		for (int x = 0; x < 8; x++)
			for (int z = 0; z < 5; z++) {
				BlockPos natural = Farms.ground(level, b.world(x, 0, z));
				Farms.clearAbove(level, natural);
				if (natural.getY() > wholeY)
					b.set(x, 1, z, Blocks.AIR.defaultBlockState());
				b.set(x, 0, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
				b.foundation(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
				if ((x == 0 || x == 7 || z == 4 || z == 0 && x > 3) && !(x == 0 && z >= 1 && z <= 3))
					b.fill(x, 1, z, x, 3, z, Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
			}
		for (int x = 0; x < 8; x++)
			for (int z = 0; z < 5; z++)
				b.set(x, z == 0 || z == 4 ? 3 : 4, z, Builder.slab(DecorBlocks.REED_THATCH_SLAB.defaultBlockState(), false));
		b.set(1, 1, 3, Blocks.BARREL.defaultBlockState());
		b.set(2, 1, 3, Blocks.BARREL.defaultBlockState());
		b.set(6, 1, 3, Blocks.HAY_BLOCK.defaultBlockState());
		b.set(3, 1, 3, net.mcreator.mythologyolenchik.decor.DecorBlocks.STIH.defaultBlockState());
		b.set(4, 1, 3, CityDecorBlocks.SACK.defaultBlockState());
		b.set(2, 2, 4, Blocks.LANTERN.defaultBlockState());
		b.set(4, 2, 3, Blocks.SPRUCE_PLANKS.defaultBlockState());
		b.set(4, 2, 2, Builder.facing(HomeContent.towels[0].defaultBlockState(), Direction.NORTH));
		b.finish();
		f.barnBin = b.world(1, 1, 3);
		f.barnGrain = b.world(2, 1, 3);
		f.barnStep = b.world(1, 1, 2);
		add(container(level, f.barnBin), new ItemStack(DecorBlocks.STIH_ITEM, 4));
		for (int a = -8; a <= -3; a++)
			for (int z = 1; z <= 4; z++) {
				BlockPos ground = Farms.ground(level, f.cell(a, z));
				Farms.clearAbove(level, ground);
				level.setBlock(ground, Blocks.PACKED_MUD.defaultBlockState(), 3);
			}
		f.threshFloor = Farms.ground(level, f.cell(-5, 3)).above();
		Farms.put(level, f.threshFloor.relative(f.out), net.mcreator.mythologyolenchik.decor.Retired.basket());
		if (style == Farmyard.Style.LARGE) {
			if (!nearSurfaceWater(level, f.cell(-12, 13)))
				well(level, f);
			watchShelter(level, f);
		}
	}

	static void hayShelter(ServerLevel level, Farm f, Farmyard.Style style) {
		if (style != Farmyard.Style.FAMILY && style != Farmyard.Style.LARGE)
			return;
		int ry = Farms.ground(level, f.cell(-13, 10)).getY() + 4;
		for (int a = -14; a <= -12; a++)
			for (int b = 9; b <= 11; b++) {
				BlockPos floor = Farms.ground(level, f.cell(a, b));
				Farms.clearAbove(level, floor);
				if (a != -13 && b != 10)
					for (int y = floor.getY() + 1; y <= ry; y++)
						Farms.put(level, floor.atY(y), DecorBlocks.POLE_FENCE.defaultBlockState());
				Farms.put(level, floor.atY(ry + 1), DecorBlocks.REED_THATCH_SLAB.defaultBlockState());
			}
		BlockPos middle = Farms.ground(level, f.cell(-13, 10)).atY(ry - 3);
		Farms.put(level, middle, net.mcreator.mythologyolenchik.decor.DecorBlocks.STIH.defaultBlockState());
		Farms.put(level, middle.relative(f.lat().getOpposite()), Blocks.HAY_BLOCK.defaultBlockState());
	}

	private static boolean nearSurfaceWater(ServerLevel level, BlockPos center) {
		for (BlockPos column : BlockPos.betweenClosed(center.offset(-16, 0, -16), center.offset(16, 0, 16))) {
			if (level.isLoaded(column) && level.getFluidState(Farms.ground(level, column)).is(net.minecraft.tags.FluidTags.WATER))
				return true;
		}
		return false;
	}

	private static void well(ServerLevel level, Farm f) {
		BlockPos g = Farms.ground(level, f.cell(-12, 13));
		Farms.clearAbove(level, g);
		level.setBlock(g, Blocks.COBBLESTONE.defaultBlockState(), 3);
		level.setBlock(g.above(), Blocks.WATER_CAULDRON.defaultBlockState()
				.setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3), 3);
		for (int a : new int[] {-13, -11}) {
			BlockPos p = Farms.ground(level, f.cell(a, 13)).above();
			for (int y = 0; y < 3; y++)
				Farms.put(level, p.above(y), DecorBlocks.POLE_FENCE.defaultBlockState());
		}
		for (int a = -13; a <= -11; a++)
			Farms.put(level, f.cell(a, 13).atY(g.getY() + 4), DecorBlocks.SHINGLES_SLAB.defaultBlockState());
	}

	private static void watchShelter(ServerLevel level, Farm f) {
		if (Math.floorMod(f.o.asLong(), 4) != 0)
			return;
		int a0 = f.fields.get(0).a1 + 2, b0 = f.fields.get(0).b1 + 1;
		int roof = Farms.ground(level, f.cell(a0, b0)).getY() + 4;
		for (int a = a0 - 1; a <= a0; a++) {
			BlockPos post = Farms.ground(level, f.cell(a, b0)).above();
			for (int y = post.getY(); y < roof; y++)
				Farms.put(level, post.atY(y), Blocks.SPRUCE_FENCE.defaultBlockState());
			for (int z = b0; z <= b0 + 1; z++)
				Farms.put(level, f.cell(a, z).atY(roof), DecorBlocks.SHINGLES_SLAB.defaultBlockState());
		}
	}

	static boolean depositSheaf(ServerLevel level, Farm f) {
		return add(container(level, f.barnBin), new ItemStack(DecorBlocks.STIH_ITEM));
	}

	static SettlerEntity.Plan plan(ServerLevel l, Settlement s, SettlerEntity worker, int hour) {
		if (worker.profession() != Profession.FARMER || hour < 8 || hour >= 17 || l.isRaining())
			return null;
		Farm f = Farms.farm(s);
		if (f == null || f.threshFloor == null || f.home >= 0 && f.home != worker.homeIndex()
				|| count(container(l, f.barnBin), DecorBlocks.STIH_ITEM) == 0)
			return null;
		return new SettlerEntity.Plan(f.threshFloor, f.threshWork < 5 ? SettlerEntity.THRESH : SettlerEntity.WINNOW, .85F,
				f.threshWork < 5 ? SettlementContent.flail : net.minecraft.world.item.Items.WHEAT, false, false);
	}

	static void work(ServerLevel l, Settlement s, SettlerEntity worker, int action) {
		Farm f = Farms.farm(s);
		if (f == null || f.threshFloor == null || !worker.blockPosition().closerThan(f.threshFloor, 2))
			return;
		Container input = container(l, f.barnBin);
		if (count(input, DecorBlocks.STIH_ITEM) == 0)
			return;
		var at = f.threshFloor;
		worker.getLookControl().setLookAt(at.getX() + .5, at.getY(), at.getZ() + .85);
		worker.swing(InteractionHand.MAIN_HAND);
		l.playSound(null, at, action == SettlerEntity.THRESH ? SoundEvents.WOOD_HIT : SoundEvents.GRASS_BREAK,
				net.minecraft.sounds.SoundSource.BLOCKS, .55F, action == SettlerEntity.THRESH ? .7F : 1.3F);
		l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HAY_BLOCK.defaultBlockState()), at.getX() + .5, at.getY() + .15, at.getZ() + .75, 6, .3, .2, .3, .06);
		if (f.threshWork >= 8) {
			Container output = grain(l, s, f);
			if (add(output, new ItemStack(Items.WHEAT, 4))) {
				take(input, DecorBlocks.STIH_ITEM, 1);
				f.threshWork = 0;
				worker.replanNow();
			}
		} else if (++f.threshWork == 5)
			worker.replanNow();
		Farms.store(s, f, SettlementData.get(l));
	}

	private static Container grain(ServerLevel l, Settlement s, Farm farm) {
		int i = s.find(BuildingType.GRANARY);
		if (i >= 0) {
			for (BlockPos p : RuralBuildings.storage(s.buildings.get(i))) {
				Container bin = container(l, p);
				if (space(bin, new ItemStack(Items.WHEAT, 4)) >= 4)
					return bin;
			}
		}
		return container(l, farm.barnGrain);
	}

	static boolean storeDelivery(ServerLevel l, Settlement s, ItemStack bundle) {
		int i = s.find(BuildingType.GRANARY);
		if (i < 0)
			return true;
		for (BlockPos p : RuralBuildings.storage(s.buildings.get(i))) {
			if (add(container(l, p), bundle.copy()))
				return true;
		}
		return false;
	}

	static Container container(ServerLevel l, BlockPos pos) {
		return pos != null && l.isLoaded(pos) && l.getBlockEntity(pos) instanceof Container c ? c : null;
	}

	static int space(Container c, ItemStack stack) {
		if (c == null)
			return 0;
		int room = 0;
		int max = Math.min(stack.getMaxStackSize(), c.getMaxStackSize());
		for (int i = 0; i < c.getContainerSize(); i++) {
			ItemStack have = c.getItem(i);
			if (!c.canPlaceItem(i, stack))
				continue;
			if (have.isEmpty())
				room += max;
			else if (ItemStack.isSameItemSameTags(have, stack))
				room += max - have.getCount();
		}
		return room;
	}

	static boolean add(Container c, ItemStack stack) {
		if (stack.isEmpty() || space(c, stack) < stack.getCount())
			return false;
		int max = Math.min(stack.getMaxStackSize(), c.getMaxStackSize());
		for (int i = 0; i < c.getContainerSize() && !stack.isEmpty(); i++) {
			ItemStack have = c.getItem(i);
			if (!c.canPlaceItem(i, stack))
				continue;
			if (have.isEmpty())
				c.setItem(i, stack.split(max));
			else if (ItemStack.isSameItemSameTags(have, stack)) {
				int n = Math.min(stack.getCount(), max - have.getCount());
				have.grow(n);
				stack.shrink(n);
			}
		}
		c.setChanged();
		return true;
	}

	static int count(Container c, Item item) {
		int n = 0;
		if (c != null)
			for (int i = 0; i < c.getContainerSize(); i++)
				if (c.getItem(i).is(item))
					n += c.getItem(i).getCount();
		return n;
	}

	static boolean take(Container c, Item item, int n) {
		if (count(c, item) < n)
			return false;
		for (int i = 0; i < c.getContainerSize() && n > 0; i++)
			if (c.getItem(i).is(item))
				n -= c.removeItem(i, n).getCount();
		c.setChanged();
		return true;
	}
}

