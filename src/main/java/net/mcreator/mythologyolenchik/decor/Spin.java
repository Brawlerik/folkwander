package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Прядка з колесом, що крутиться плавно (ТЗ IV.58): поки прядуть (STAGE ≥ 2), колесо малює рендерер — окрема модель
 * «pryadka_wheel», повернута щокадру; сам блок тоді без колеса. Даних нема — блок-сутність лише для рендера.
 */
public final class Spin extends BlockEntity {
	public static BlockEntityType<Spin> TYPE;

	public Spin(BlockPos pos, BlockState st) {
		super(TYPE, pos, st);
	}

	public static final class Wheel extends WorkBlock implements EntityBlock {
		public Wheel(BlockBehaviour.Properties props, int flags, double seatY, double[][] boxes) {
			super(props, flags, seatY, boxes);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
			return new Spin(pos, st);
		}
	}
}
