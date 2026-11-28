package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Карнизи й пілястри підкреслюють окремі об'єми храму, не змінюючи його плану. */
final class ChurchDetails {
	static void exterior(Builder b,Culture c) {
		boolean stone=c.shrine==Culture.Shrine.BAROQUE||c.shrine==Culture.Shrine.STONE||c.shrine==Culture.Shrine.SMALL||c.shrine==Culture.Shrine.MOSQUE;
		BlockState column=stone?(c.shrine==Culture.Shrine.MOSQUE?Blocks.SMOOTH_SANDSTONE:Blocks.QUARTZ_PILLAR).defaultBlockState():c.palette().log;
		BlockState ledge=stone?(c.shrine==Culture.Shrine.MOSQUE?Blocks.SMOOTH_SANDSTONE_SLAB:Blocks.SMOOTH_QUARTZ_SLAB).defaultBlockState():c.palette().planksSlab;
		int[][] volumes=switch(c.shrine) {
			case BAROQUE -> new int[][]{{1,0,7,4,6},{0,4,8,12,8},{1,12,7,16,6}};
			case LOG -> new int[][]{{0,0,6,12,5}};
			case CROSS -> new int[][]{{4,0,8,3,5},{4,9,8,12,5},{0,4,3,8,5},{9,4,12,8,5},{3,3,9,9,8}};
			case STONE -> new int[][]{{0,4,8,14,7},{2,0,6,4,10}};
			case SMALL -> new int[][]{{0,0,6,10,6}};
			case MOSQUE -> new int[][]{{0,0,12,12,6}};
			case STAVE -> new int[][]{{0,0,8,12,4}};
		};
		for(int[] v:volumes) {
			int x0=v[0],z0=v[1],x1=v[2],z1=v[3],height=v[4];
			for(int x=x0-1;x<=x1+1;x++)for(int z:new int[]{z0-1,z1+1})place(b,volumes,x,height,z,Builder.slab(ledge,true));
			for(int z=z0;z<=z1;z++)for(int x:new int[]{x0-1,x1+1})place(b,volumes,x,height,z,Builder.slab(ledge,true));
			for(int x:new int[]{x0-1,x1+1})for(int z:new int[]{z0,z1}) {
				for(int y=1;y<height;y++)place(b,volumes,x,y,z,Builder.axis(column,Direction.Axis.Y));
				place(b,volumes,x,height-1,z,Builder.slab(ledge,false));
			}
		}
	}
	static void entrance(Builder b, Culture c, int door) {
		var p = c.palette();
		boolean wood = c.shrine == Culture.Shrine.LOG || c.shrine == Culture.Shrine.CROSS || c.shrine == Culture.Shrine.STAVE;
		BlockState trim = (wood ? Blocks.SPRUCE_PLANKS : Blocks.SMOOTH_QUARTZ).defaultBlockState();
		BlockState slab = (wood ? Blocks.SPRUCE_SLAB : Blocks.SMOOTH_QUARTZ_SLAB).defaultBlockState();
		BlockState stairs = (wood ? Blocks.SPRUCE_STAIRS : Blocks.SMOOTH_QUARTZ_STAIRS).defaultBlockState();
		for (int x = door - 1; x <= door + 1; x++) {
			b.set(x, 0, -1, (wood ? Blocks.SPRUCE_PLANKS : Blocks.CHISELED_STONE_BRICKS).defaultBlockState());
			b.set(x, 3, -1, x == door ? Builder.slab(slab, true) : Builder.stairs(stairs, x < door ? Direction.EAST : Direction.WEST, true));
			b.set(x, 4, -1, Builder.slab(wood ? p.roofSlab : slab, false));
		}
		for (int x : new int[] {door - 2, door + 2}) {
			b.set(x, 0, -1, (wood ? Blocks.COBBLESTONE : Blocks.POLISHED_ANDESITE).defaultBlockState());
			b.set(x, 1, -1, Builder.slab(slab, false));
			b.set(x, 4, 0, trim);
			b.set(x, 2, -1, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(Direction.NORTH));
			b.set(x, 2, 0, trim);
		}
		b.set(door, 3, 0, trim);
		b.set(door, 4, 0, Buildings.holyIcon(15, Direction.NORTH));
	}

	private static void place(Builder b,int[][] volumes,int x,int y,int z,BlockState state) {
		for(int[] v:volumes)if(x>=v[0]&&x<=v[2]&&z>=v[1]&&z<=v[3])return;
		if(b.inChunk(x,y,z)&&b.get(x,y,z).isAir())b.set(x,y,z,state);
	}
}
