package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.MillMechanisms;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Стовповий вітряк: хрестовина, король, корпус, зовнішні сходи й водило. */
final class VillageMills {
	private VillageMills() {
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	static void wind(Builder b, Culture c) {
		BlockState oak = s(Blocks.DARK_OAK_LOG), board = s(Blocks.SPRUCE_PLANKS);
		b.air(0, 1, -1, 12, 17, 12);
		// Нерухомі дубові лежні на каменях; корпус спирається на один центральний «король».
		for (int k = 3; k <= 9; k++) {
			b.foundation(k, -1, 5, s(Blocks.COBBLESTONE));
			b.set(k, 0, 5, Builder.axis(oak, Direction.Axis.X));
		}
		for (int k = 2; k <= 8; k++) {
			b.foundation(6, -1, k, s(Blocks.COBBLESTONE));
			b.set(6, 0, k, Builder.axis(oak, Direction.Axis.Z));
		}
		for (int y = 1; y <= 2; y++)
			b.set(6, y, 5, oak);
		for (Direction d : Direction.Plane.HORIZONTAL) {
			b.set(6 + d.getStepX() * 2, 1, 5 + d.getStepZ() * 2, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), d.getOpposite(), false));
			b.set(6 + d.getStepX(), 2, 5 + d.getStepZ(), Builder.stairs(s(Blocks.DARK_OAK_STAIRS), d, true));
		}
		b.fill(3, 3, 2, 9, 3, 8, board);
		for (int y = 4; y <= 8; y++)
			for (int x = 3; x <= 9; x++)
				for (int z = 2; z <= 8; z++) {
					if (x != 3 && x != 9 && z != 2 && z != 8)
						continue;
					boolean corner = (x == 3 || x == 9) && (z == 2 || z == 8);
					BlockState wall = corner ? oak : y == 4 || y == 8
							? Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), z == 2 || z == 8 ? Direction.Axis.X : Direction.Axis.Z) : board;
					b.set(x, y, z, wall);
				}
		Culture.Palette roof = c.palette().copy();
		roof.roofStairs = s(DecorBlocks.SHINGLES_STAIRS);
		roof.roofSlab = s(DecorBlocks.SHINGLES_SLAB);
		roof.roofFull = s(DecorBlocks.SHINGLES);
		roof.gable = board;
		Buildings.gable(b, roof, 2, 1, 10, 9, 9, false, false, null);
		// Зручні три сходинки до дверей: маршрут мірошника користується справжніми сходами.
		for (int x = 0; x <= 2; x++) {
			for (int y = 0; y <= x; y++)
				b.set(x, y, 5, Builder.axis(oak, Direction.Axis.Y));
			b.set(x, x + 1, 5, Builder.stairs(s(Blocks.SPRUCE_STAIRS), Direction.EAST, false));
			for (int y = 1; y <= x + 2; y++)
				b.set(x, y, 6, s(Blocks.SPRUCE_FENCE));
		}
		b.door(3, 4, 5, s(Blocks.SPRUCE_DOOR), Direction.WEST);
		b.set(9, 6, 5, c.palette().window);
		b.set(6, 6, 8, c.palette().window);
		for (int x = 3; x <= 9; x++)
			b.set(x, 8, 4, Builder.axis(oak, Direction.Axis.X));
		b.set(4, 7, 4, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		// Передній горизонтальний вал, внутрішній вертикальний вал, кіш і жорна.
		for (int z = 0; z <= 5; z++)
			b.set(6, 10, z, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.Z));
		b.set(6, 10, -1, Builder.facing(s(MillMechanisms.SAILS), Direction.NORTH));
		for (int y = 6; y <= 10; y++)
			b.set(7, y, 6, Builder.axis(s(Blocks.STRIPPED_DARK_OAK_LOG), Direction.Axis.Y));
		b.set(7, 4, 6, Builder.facing(s(MillMechanisms.STONES), Direction.WEST));
		b.set(4, 4, 7, s(MillMechanisms.FLOUR_SACK).setValue(MillMechanisms.FILL, 4));
		b.set(8, 4, 7, s(MillMechanisms.FLOUR_SACK).setValue(MillMechanisms.FILL, 8));
		b.set(8, 1, 7, s(MillMechanisms.FLOUR_SACK).setValue(MillMechanisms.FILL, 3));
		b.set(8, 4, 3, s(Blocks.HAY_BLOCK));
		b.chest(4, 4, 3, Direction.SOUTH, "mythology_olenchik:chests/mill_store");
		// Довга колода-водило позаду корпусу; на кінці — підп'ятник і дерев'яний колісний обід.
		for (int z = 8; z <= 12; z++)
			b.set(6, 1, z, Builder.axis(oak, Direction.Axis.Z));
		b.set(6, 2, 8, oak);
		b.set(6, 2, 9, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), Direction.NORTH, false));
		b.set(5, 0, 12, s(Blocks.DARK_OAK_FENCE));
		b.set(7, 0, 12, s(Blocks.DARK_OAK_FENCE));
		b.set(5, 1, 12, s(Blocks.SPRUCE_TRAPDOOR).setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true).setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.EAST));
		b.set(7, 1, 12, s(Blocks.SPRUCE_TRAPDOOR).setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true).setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.WEST));
	}

	static void water(Builder b, Culture c) {
		BlockState stone = s(Blocks.MOSSY_COBBLESTONE), wood = s(Blocks.SPRUCE_PLANKS), log = s(Blocks.DARK_OAK_LOG);
		b.air(0, 1, 1, 13, 12, 9);
		for (int x = 0; x <= 12; x++)
			for (int z = 2; z <= 8; z++) {
				b.foundation(x, -1, z, s(Blocks.COBBLESTONE));
				b.set(x, 0, z, wood);
			}
		for (int y = 1; y <= 4; y++)
			for (int x = 0; x <= 12; x++)
				for (int z = 2; z <= 8; z++)
					if (x == 0 || x == 12 || z == 2 || z == 8)
						b.set(x, y, z, (x == 0 || x == 12) && (z == 2 || z == 8) ? log : y == 1 ? stone : wood);
		Culture.Palette roof = c.palette().copy();
		roof.roofStairs = s(DecorBlocks.SHINGLES_STAIRS);
		roof.roofSlab = s(DecorBlocks.SHINGLES_SLAB);
		roof.roofFull = s(DecorBlocks.SHINGLES);
		roof.gable = wood;
		Buildings.gable(b, roof, -1, 1, 13, 9, 5, true, false, null);
		b.door(4, 1, 2, s(Blocks.SPRUCE_DOOR), Direction.NORTH);
		b.set(8, 2, 2, c.palette().window);
		b.set(6, 2, 8, c.palette().window);
		b.set(0, 2, 5, c.palette().window);
		for (int x = 0; x <= 12; x++)
			b.set(x, 4, 5, Builder.axis(log, Direction.Axis.X));
		b.set(5, 3, 5, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		for (int x = 10; x <= 14; x++)
			b.set(x, 2, 5, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.X));
		// Перед колесом не насипаємо землю: вода й берег зберігають свій природний рівень.
		b.set(15, 2, 5, Builder.facing(s(MillMechanisms.WATER_WHEEL), Direction.EAST));
		b.set(8, 1, 6, Builder.facing(s(MillMechanisms.STONES), Direction.WEST));
		b.set(5, 1, 6, s(MillMechanisms.FLOUR_SACK).setValue(MillMechanisms.FILL, 4));
		b.set(10, 1, 7, s(MillMechanisms.FLOUR_SACK).setValue(MillMechanisms.FILL, 8));
		b.chest(6, 1, 3, Direction.SOUTH, "mythology_olenchik:chests/mill_store");
		for (int x = 2; x <= 4; x++)
			b.set(x, 1, 7, s(Blocks.HAY_BLOCK));
		b.set(11, 1, 3, s(Blocks.BARREL));
	}

	/** Шатровий млин на восьмигранному кам'яному підмурку; робочий поверх і вхід ті самі. */
	static void tower(Builder b, Culture c) {
		wind(b, c);
		for (int x = 3; x <= 9; x++)
			for (int z = 2; z <= 8; z++) {
				int dx = Math.abs(x-6), dz = Math.abs(z-5);
				if (dx+dz > 5) continue;
				b.foundation(x,-1,z,s(Blocks.COBBLESTONE));
				for (int y = 0; y <= 2; y++)
					if (dx==3 || dz==3 || dx+dz==5)
						b.set(x,y,z,s(y==0?Blocks.MOSSY_COBBLESTONE:Blocks.COBBLESTONE));
			}
		b.air(2,9,1,10,14,9);
		for (int r=4;r>=0;r--) {
			int y=13-r;
			for (int x=-r;x<=r;x++)
				for (int z=-r;z<=r;z++) {
					if (Math.abs(x)+Math.abs(z)>r+Math.max(1,r/2))continue;
					b.set(6+x,y,5+z,s(DecorBlocks.SHINGLES));
					if (r==0) b.set(6,y,5,Builder.slab(s(DecorBlocks.SHINGLES_SLAB),false));
					else if(Math.abs(x)==r || Math.abs(z)==r || Math.abs(x)+Math.abs(z)==r+Math.max(1,r/2)) {
						Direction face=Math.abs(x)>Math.abs(z)?x<0?Direction.EAST:Direction.WEST:z<0?Direction.SOUTH:Direction.NORTH;
						b.set(6+x,y,5+z,Builder.stairs(s(DecorBlocks.SHINGLES_STAIRS),face,false));
					}
				}
		}
		for(int z=0;z<=5;z++)b.set(6,10,z,Builder.axis(s(Blocks.STRIPPED_DARK_OAK_LOG),Direction.Axis.Z));
		b.set(6,10,-1,Builder.facing(s(MillMechanisms.SAILS),Direction.NORTH));
		for(int y=6;y<=10;y++)b.set(7,y,6,Builder.axis(s(Blocks.STRIPPED_DARK_OAK_LOG),Direction.Axis.Y));
	}

	/** Широка обхідна галерея на консольних балках, із поруччям та вільним входом зі сходів. */
	static void gallery(Builder b, Culture c) {
		wind(b,c);
		for(int x=1;x<=11;x++)for(int z=0;z<=10;z++) {
			if(x>=3&&x<=9&&z>=2&&z<=8)continue;
			if(x<=2&&z==5)continue;
			b.set(x,3,z,s(Blocks.DARK_OAK_PLANKS));
			if((x==1||x==11||z==0||z==10)&&!(x==1&&z==5))
				b.set(x,4,z,s(Blocks.SPRUCE_FENCE));
		}
		for(int x=1;x<=11;x++)b.set(x,2,5,Builder.axis(s(Blocks.DARK_OAK_LOG),Direction.Axis.X));
		for(int z=0;z<=10;z++)b.set(6,2,z,Builder.axis(s(Blocks.DARK_OAK_LOG),Direction.Axis.Z));
		// Повернути середню сходинку, яку несе поперечна балка.
		b.set(1,2,5,Builder.stairs(s(Blocks.SPRUCE_STAIRS),Direction.EAST,false));
	}
}
