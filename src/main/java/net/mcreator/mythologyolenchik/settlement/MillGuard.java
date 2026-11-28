package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.InteractionResult;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;

/**
 * Млин — не для ламання: стіни, дах, колесо й усе всередині не руйнуються ні киркою, ні вибухом; двері вдень — на
 * замку (зсередини засувка, тож вийти можна завжди). Ключ дає корчмар «Млина» тому, хто допоміг гостям.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class MillGuard {
	private MillGuard() {
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void breakBlock(BlockEvent.BreakEvent ev) {
		if (ev.getPlayer() != null && ev.getPlayer().getAbilities().instabuild)
			return;
		if (ev.getLevel() instanceof net.minecraft.world.level.Level l && Mill.guarded(l, ev.getPos())) {
			ev.setCanceled(true);
			if (ev.getPlayer() != null)
				ev.getPlayer().displayClientMessage(Component.literal("§7Старі колоди тверді, мов камінь, — ніби млин сам себе тримає."), true);
		}
	}

	@SubscribeEvent
	public static void explode(ExplosionEvent.Detonate ev) {
		if (!ev.getLevel().isClientSide())
			ev.getAffectedBlocks().removeIf(p -> Mill.guarded(ev.getLevel(), p));
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void door(PlayerInteractEvent.RightClickBlock ev) {
		if (ev.getLevel().isClientSide() || !(ev.getLevel().getBlockState(ev.getPos()).getBlock() instanceof DoorBlock))
			return;
		if (ev.getLevel().getBlockState(ev.getPos()).getValue(DoorBlock.OPEN) || !Mill.doorLocked(ev.getLevel(), ev.getPos(), ev.getEntity()))
			return;
		ev.setCanceled(true);
		ev.setCancellationResult(InteractionResult.SUCCESS);
		ev.getLevel().playSound(null, ev.getPos(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8F, 0.7F);
		ev.getEntity().displayClientMessage(Component.literal("§7Двері зачинені на важкий замок. За віконницями темно й тихо."), true);
	}
}
