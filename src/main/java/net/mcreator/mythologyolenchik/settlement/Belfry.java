package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * TR01 «Скриня на дзвіниці» (документ «Прогресія», VIII.2) — ВЕРВЕЧКА I, малий скарб.
 * Руїна дзвіниці на рівнині: нижня частина засипана, входу нема. Високо на південній стіні — залізне кільце (ланцюг),
 * під ним виступ балки. Нагорі за решіткою — скриня й старий дзвін. Біля вікна висить друге кільце — засув решітки:
 * зачепити його вервечкою — решітка відсувається. Підлетіти чи набудувати можна, але решітку знімає лише засув.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Belfry {
	private static final int FLOOR = 8;

	private Belfry() {
	}

	static void build(Builder b, CompoundTag state) {
		BlockState brick = BRICKS.defaultBlockState(), stone = COBBLESTONE.defaultBlockState(), moss = MOSSY_COBBLESTONE.defaultBlockState();
		for (int x = -2; x <= 2; x++)
			for (int z = -2; z <= 2; z++) {
				b.foundation(x, 0, z, stone);
				boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
				for (int y = 1; y <= FLOOR; y++)
					b.set(x, y, z, edge ? (Math.floorMod(x * 7 + y * 13 + z * 5, 9) == 0 ? moss : y < 3 ? stone : brick) : GRAVEL.defaultBlockState());
				b.set(x, FLOOR, z, edge ? brick : SPRUCE_PLANKS.defaultBlockState());
				b.clearNatural(x, FLOOR + 1, FLOOR + 8, z);
				if (edge)
					for (int y = FLOOR + 1; y <= FLOOR + 3; y++)
						b.set(x, y, z, brick);
				else
					b.air(x, FLOOR + 1, z, x, FLOOR + 3, z);
			}
		// дах обвалений: лишились кути й одна балка
		for (int x = -2; x <= 2; x++)
			for (int z = -2; z <= 2; z++)
				if ((Math.abs(x) == 2 || Math.abs(z) == 2) && (x + z & 1) == 0)
					b.set(x, FLOOR + 4, z, Builder.slab(BRICK_SLAB.defaultBlockState(), false));
		b.fill(-1, FLOOR + 4, 0, 1, FLOOR + 4, 0, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		b.set(0, FLOOR + 3, 0, BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
		// вікна-арки на всі боки, південне — за решіткою
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int x = d.getStepX() * 2, z = d.getStepZ() * 2;
			b.air(x, FLOOR + 1, z, x, FLOOR + 2, z);
			b.fill(x, FLOOR + 1, z, x, FLOOR + 2, z, IRON_BARS.defaultBlockState()); // усі забрані; відкривається лише південне
		}
		// балка-виступ під південним вікном і кільце над нею
		b.fill(0, FLOOR, 3, 0, FLOOR, 4, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Z));
		b.set(0, FLOOR - 1, 3, Builder.facing(SPRUCE_STAIRS.defaultBlockState(), Direction.SOUTH)
				.setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
		b.set(0, FLOOR + 4, 4, CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Z));
		b.set(0, FLOOR + 4, 3, Builder.slab(BRICK_SLAB.defaultBlockState(), true));
		// засув — друге кільце збоку від вікна
		b.set(1, FLOOR + 2, 3, CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
		b.set(1, FLOOR + 3, 3, CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
		b.set(1, FLOOR + 4, 3, Builder.slab(BRICK_SLAB.defaultBlockState(), true));
		// скриня
		b.set(0, FLOOR + 1, -1, CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		if (b.level.getBlockEntity(b.world(0, FLOOR + 1, -1)) instanceof ChestBlockEntity chest) {
			chest.setItem(4, new ItemStack(Items.EMERALD, 5));
			chest.setItem(10, new ItemStack(Items.GOLD_NUGGET, 9));
			chest.setItem(13, new ItemStack(Items.NAME_TAG));
			chest.setItem(16, new ItemStack(Items.CANDLE, 3));
			chest.setItem(22, new ItemStack(Economy.silver, 4));
		}
		b.set(-1, FLOOR + 1, 1, COBWEB.defaultBlockState());
		// уламки довкола
		for (int[] r : new int[][] {{3, -2}, {-3, 1}, {2, -3}, {-3, -3}, {3, 2}})
			b.set(r[0], b.ground(r[0], r[1]) + 1, r[1], r[0] == 3 ? MOSSY_COBBLESTONE.defaultBlockState() : Builder.slab(COBBLESTONE_SLAB.defaultBlockState(), false));
		state.putLong("Latch", b.world(1, FLOOR + 2, 3).asLong());
		state.putLong("Latch2", b.world(1, FLOOR + 3, 3).asLong());
		state.putLong("Bars", b.world(0, FLOOR + 1, 2).asLong());
		BlockPos lo = b.world(-4, 0, -4), hi = b.world(4, FLOOR + 6, 5);
		state.putIntArray("Box", new int[] {Math.min(lo.getX(), hi.getX()), lo.getY(), Math.min(lo.getZ(), hi.getZ()), Math.max(lo.getX(), hi.getX()), hi.getY(),
				Math.max(lo.getZ(), hi.getZ())});
	}

	/** Гачок вервечки влучив у ланцюг: чи це засув дзвіниці. */
	static boolean hook(ServerPlayer p, BlockPos pos) {
		ServerLevel level = p.serverLevel();
		if (level.dimension() != Level.OVERWORLD)
			return false;
		CompoundTag site = WaysideSites.nearest(level, pos, WaysideSites.Site.BELFRY, 12, s -> true);
		if (site == null || site.getLong("Latch") != pos.asLong() && site.getLong("Latch2") != pos.asLong())
			return false;
		if (site.getBoolean("Solved")) {
			p.displayClientMessage(Component.literal("§7Засув уже відсунуто."), true);
			return true;
		}
		site.putBoolean("Solved", true);
		SettlementData.get(level).changed();
		BlockPos bars = BlockPos.of(site.getLong("Bars"));
		for (BlockPos q : new BlockPos[] {bars, bars.above()})
			if (level.getBlockState(q).is(IRON_BARS)) {
				level.destroyBlock(q, false);
				level.sendParticles(ParticleTypes.CRIT, q.getX() + .5, q.getY() + .5, q.getZ() + .5, 6, .2, .2, .2, .05);
			}
		level.playSound(null, bars, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1F, .8F);
		level.playSound(null, bars, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, .5F, .7F);
		p.displayClientMessage(Component.literal("§bЗасув із брязкотом вискочив — решітка впала всередину."), true);
		return true;
	}

	@SubscribeEvent
	public static void hint(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount % 40 != 20
				|| p.level().dimension() != Level.OVERWORLD)
			return;
		CompoundTag site = WaysideSites.nearest(p.serverLevel(), p.blockPosition(), WaysideSites.Site.BELFRY, 12, s -> !s.getBoolean("Solved"));
		if (site == null)
			return;
		long now = p.level().getGameTime(), last = p.getPersistentData().getLong("MOBelfryHint");
		if (now - last < 1200)
			return;
		p.getPersistentData().putLong("MOBelfryHint", now);
		p.displayClientMessage(Component.literal("§7Дзвіниця: високо на стіні — залізне кільце, а біля заґратованого вікна звисає засув."), true);
	}
}
