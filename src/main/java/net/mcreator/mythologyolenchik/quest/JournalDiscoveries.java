package net.mcreator.mythologyolenchik.quest;

import net.mcreator.mythologyolenchik.settlement.SettlerEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FieldGuide.MOD)
public final class JournalDiscoveries {
    public static final String SNAPSHOT = "_field_notes";
    private static final String DATA = "mythology_olenchik_field_notes";

    private JournalDiscoveries() {}

    public static CompoundTag snapshot(ServerPlayer player) {
        return Quests.persisted(player).getCompound(DATA).copy();
    }

    public static void observe(ServerPlayer player, Entity target, boolean usingBook) {
        FieldGuide.Entry entry = FieldGuide.identify(target);
        FieldGuide.People people = target instanceof SettlerEntity settler && entry == null
                ? FieldGuide.people(settler.culture()) : null;
        if (entry == null && people == null || player.isSpectator()) return;

        String id = entry == null ? people.id() : entry.id();
        CompoundTag persistent = Quests.persisted(player);
        CompoundTag known = persistent.getCompound(DATA);
        if (known.contains(id)) {
            if (usingBook) player.displayClientMessage(Component.literal("Цей запис уже є в записнику."), true);
            return;
        }
        CompoundTag encounter = new CompoundTag();
        encounter.putLong("Position", target.blockPosition().asLong());
        encounter.putLong("Day", Math.floorDiv(player.level().getDayTime(), 24000) + 1);
        encounter.putString("Dimension", player.level().dimension().location().toString());
        known.put(id, encounter);
        persistent.put(DATA, known);
        Quests.sync(player);

        if (usingBook) {
            player.displayClientMessage(Component.literal("Занотовано · " + (entry == null ? people.name() : entry.title())), true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, .6F, 1.05F);
        }
    }

    @SubscribeEvent
    public static void useJournal(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getItemStack().getItem() instanceof JournalItem) || !event.getTarget().isAlive()
                || event.getEntity().isSpectator()) return;
        Entity target = event.getTarget();
        if (!(target instanceof SettlerEntity) && FieldGuide.identify(target) == null) return;
        if (event.getEntity() instanceof ServerPlayer player) observe(player, target, true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }
}
