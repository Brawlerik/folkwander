package net.mcreator.mythologyolenchik.settlement;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Віконниці, що живуть з добою: удень стулка відчинена й лежить на стіні збоку від вікна, на ніч її «зачиняють» —
 * переносять на сусідню клітинку просто перед шибкою (стулка — відчинений люк, що притулений до стіни; зачинена —
 * той самий люк перед склом). Стан читається зі світу, тож після перезапуску сервера все знову сходиться.
 */
final class Shutters {
	private Shutters() {
	}

	private static boolean pane(BlockState s) {
		return s.is(Blocks.GLASS_PANE) || s.is(Blocks.IRON_BARS) || s.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock;
	}

	/** Дерев'яна стулка на стіні (відчинений нижній люк, за ним стіна чи шибка, перед ним — повітря). */
	static boolean is(ServerLevel l, BlockPos p, BlockState st) {
		if (!(st.getBlock() instanceof TrapDoorBlock) || !st.is(BlockTags.WOODEN_TRAPDOORS) || !st.getValue(TrapDoorBlock.OPEN) || st.getValue(TrapDoorBlock.HALF) != Half.BOTTOM)
			return false;
		Direction f = st.getValue(TrapDoorBlock.FACING), wall = f.getOpposite();
		BlockState behind = l.getBlockState(p.relative(wall));
		if (!pane(behind) && !behind.isSolidRender(l, p.relative(wall)))
			return false;
		if (!l.getBlockState(p.relative(f)).isAir())
			return false;
		if (pane(behind))
			return true; // уже зачинена
		for (Direction side : new Direction[] {f.getClockWise(), f.getCounterClockWise()})
			if (pane(l.getBlockState(p.relative(side).relative(wall))))
				return true;
		return false;
	}

	/** Перенести стулку p у стан shut, якщо треба; повертає нове місце або null (не рухалась). */
	@Nullable
	static BlockPos toggle(ServerLevel l, BlockPos p, boolean shut) {
		BlockState st = l.getBlockState(p);
		if (!(st.getBlock() instanceof TrapDoorBlock) || !st.getValue(TrapDoorBlock.OPEN))
			return null;
		Direction f = st.getValue(TrapDoorBlock.FACING), wall = f.getOpposite();
		boolean closed = pane(l.getBlockState(p.relative(wall)));
		if (closed == shut)
			return null;
		for (Direction side : new Direction[] {f.getClockWise(), f.getCounterClockWise()}) {
			BlockPos q = p.relative(side);
			if (!l.getBlockState(q).isAir())
				continue;
			BlockState back = l.getBlockState(q.relative(wall));
			// зачиняємо — на клітинку перед шибкою; відчиняємо — на клітинку перед глухою стіною (одвірок)
			if (shut ? !pane(back) : pane(back) || !back.isSolidRender(l, q.relative(wall)))
				continue;
			l.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
			l.setBlock(q, st, 3);
			l.playSound(null, q, shut ? SoundEvents.WOODEN_TRAPDOOR_CLOSE : SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5F, 1F);
			return q.immutable();
		}
		return null;
	}
}
