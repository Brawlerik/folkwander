package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.util.StringRepresentable;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/**
 * Міська брама: велика двостулкова (п'ять блоків завширшки, п'ять заввишки). Кожен блок — частина стулки.
 * CLOSED — стулка поперек проїзду; OPEN_* — стулка відчинена всередину й лежить уздовж стіни проїзду (HALF — її край).
 * FACING — куди брама дивиться назовні. Не руйнується; відчиняє й зачиняє варта (CityWatch).
 */
public class CityGateBlock extends HorizontalDirectionalBlock {
	public enum Shape implements StringRepresentable {
		CLOSED, OPEN_LEFT, OPEN_RIGHT, HALF_LEFT, HALF_RIGHT;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);
	/** Форми для брами, що дивиться на північ: {x0, z0, x1, z1} у шістнадцятих. */
	private static final double[][] NORTH = {{0, 13, 16, 16}, {0, 0, 2, 16}, {14, 0, 16, 16}, {0, 0, 2, 8}, {14, 0, 16, 8}};
	private static final VoxelShape[][] SHAPES = new VoxelShape[4][5];

	static {
		for (Direction d : Direction.Plane.HORIZONTAL)
			for (int i = 0; i < 5; i++) {
				double[] b = NORTH[i];
				double x0 = b[0], z0 = b[1], x1 = b[2], z1 = b[3];
				double[] r = switch (d) { // поворот за годинниковою стрілкою, як у blockstate (y = 90 · n)
					case EAST -> new double[] {16 - z1, x0, 16 - z0, x1};
					case SOUTH -> new double[] {16 - x1, 16 - z1, 16 - x0, 16 - z0};
					case WEST -> new double[] {z0, 16 - x1, z1, 16 - x0};
					default -> b;
				};
				SHAPES[d.get2DDataValue()][i] = Block.box(r[0], 0, r[1], r[2], 16, r[3]);
			}
	}

	public CityGateBlock() {
		super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noOcclusion().noLootTable());
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHAPE, Shape.CLOSED));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, SHAPE);
	}

	@Override
	public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return SHAPES[s.getValue(FACING).get2DDataValue()][s.getValue(SHAPE).ordinal()];
	}

	public static BlockState state(Direction outward, Shape shape) {
		return SettlementContent.cityGate.defaultBlockState().setValue(FACING, outward).setValue(SHAPE, shape);
	}
}
