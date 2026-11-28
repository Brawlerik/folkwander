package net.mcreator.mythologyolenchik.decor;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

/**
 * Коромисло в руці (ПКМ):
 *  - по воді — набирає одразу два порожні відра з інвентаря;
 *  - по ріллі чи грядці — поливає город 5×5 (зволожує ріллю, рослини підростають), витрачає одне відро води.
 * Без шифта на стіні не ставиться, якщо поруч вода чи рілля: тоді працює як інструмент.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class KoromysloEvents {
	private KoromysloEvents() {
	}

	@SubscribeEvent
	public static void onUse(PlayerInteractEvent.RightClickBlock event) {
		Player p = event.getEntity();
		ItemStack held = event.getItemStack();
		if (DecorBlocks.KOROMYSLO_ITEM == null || !held.is(DecorBlocks.KOROMYSLO_ITEM) || p.isShiftKeyDown())
			return;
		Level level = event.getLevel();
		// 1) вода?
		HitResult hr = p.pick(5, 0, true);
		if (hr instanceof BlockHitResult bh && hr.getType() == HitResult.Type.BLOCK && level.getFluidState(bh.getBlockPos()).isSource()
				&& level.getFluidState(bh.getBlockPos()).is(net.minecraft.tags.FluidTags.WATER)) {
			event.setCanceled(true);
			event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
			if (level.isClientSide)
				return;
			int filled = 0;
			for (int i = 0; i < p.getInventory().getContainerSize() && filled < 2; i++) {
				ItemStack s = p.getInventory().getItem(i);
				while ((s.is(Items.BUCKET) || s.is(WoodenBucket.EMPTY)) && filled < 2) {
					ItemStack w = new ItemStack(s.is(Items.BUCKET) ? Items.WATER_BUCKET : WoodenBucket.WATER);
					s.shrink(1);
					if (!p.getInventory().add(w))
						p.drop(w, false);
					filled++;
				}
			}
			if (filled > 0)
				level.playSound(null, bh.getBlockPos(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1, 0.9F);
			p.displayClientMessage(Component.literal(filled > 0 ? "§7Набрано відер води: " + filled : "§7Почепи на коромисло порожні відра."), true);
			return;
		}
		// 2) город?
		BlockPos pos = event.getPos();
		BlockState st = level.getBlockState(pos);
		BlockPos soil = st.is(Blocks.FARMLAND) ? pos : level.getBlockState(pos.below()).is(Blocks.FARMLAND) ? pos.below() : null;
		if (soil == null)
			return;
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
		if (!(level instanceof ServerLevel sl))
			return;
		int slot = -1;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++)
			if (p.getInventory().getItem(i).is(Items.WATER_BUCKET) || p.getInventory().getItem(i).is(WoodenBucket.WATER)) {
				slot = i;
				break;
			}
		if (slot < 0 && !p.getAbilities().instabuild) {
			p.displayClientMessage(Component.literal("§7Нема води у відрах. Набери з криниці чи річки."), true);
			return;
		}
		if (slot >= 0 && !p.getAbilities().instabuild)
			p.getInventory().setItem(slot, new ItemStack(p.getInventory().getItem(slot).is(Items.WATER_BUCKET) ? Items.BUCKET : WoodenBucket.EMPTY));
		int grown = 0;
		for (BlockPos q : BlockPos.betweenClosed(soil.offset(-2, 0, -2), soil.offset(2, 0, 2))) {
			BlockState s = sl.getBlockState(q);
			if (!s.is(Blocks.FARMLAND))
				continue;
			sl.setBlock(q, s.setValue(BlockStateProperties.MOISTURE, 7), 2);
			BlockPos up = q.above();
			BlockState plant = sl.getBlockState(up);
			if (plant.getBlock() instanceof CropBlock || plant.getBlock() instanceof BonemealableBlock) {
				for (int k = 0; k < 2; k++)
					sl.getBlockState(up).randomTick(sl, up, sl.random);
				grown++;
			}
			sl.sendParticles(ParticleTypes.SPLASH, q.getX() + 0.5, q.getY() + 1.1, q.getZ() + 0.5, 6, 0.3, 0.05, 0.3, 0.1);
		}
		sl.playSound(null, soil, SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1, 1.1F);
		p.displayClientMessage(Component.literal("§7Город полито" + (grown > 0 ? ", рослин: " + grown : "") + "."), true);
	}
}
