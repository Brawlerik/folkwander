package net.mcreator.mythologyolenchik.mortar;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.ControlSpec;
import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.state.SlotRules;
import com.pockyl.diegesis.api.state.StationSchema;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import com.pockyl.diegesis.api.station.StationType;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.init.MythologyOlenchikModBlocks;
import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;
import net.mcreator.mythologyolenchik.item.StupaItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod.EventBusSubscriber(modid = MortarContent.MOD, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class MortarStation {
    static final SlotRef BOWL = SlotRef.of("bowl");
    static final int STROKES = 12;
    static final String PROGRESS = "progress";
    private static final String LOAD = "load", GRIND = "grind", COLLECT = "collect";
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(MortarContent.MOD, "mortar"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private record FocusPortable(BlockPos pos) {}

    private MortarStation() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            CHANNEL.registerMessage(0, FocusPortable.class, (packet, buffer) -> buffer.writeBlockPos(packet.pos()),
                    buffer -> new FocusPortable(buffer.readBlockPos()), (packet, supplied) -> {
                        var context = supplied.get();
                        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                                () -> () -> MortarClient.focusPortable(packet.pos())));
                        context.setPacketHandled(true);
                    }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            register(MortarContent.ID, MortarContent.BLOCK).register();
            register(MortarContent.HANDHELD, MortarContent.ANCHOR).scene(MortarContent.ID)
                    .openWhen((player, pos, state) -> player instanceof ServerPlayer sp
                            && player.level().getBlockEntity(pos) instanceof MortarEntity anchor && anchor.validFor(sp))
                    .register();
        });
    }

    private static StationType.Builder register(ResourceLocation id, Block block) {
        return Diegesis.station(id).blocks(block).exclusive().reach(5).orientation(StationType.Orientation.BLOCK)
                .schema(StationSchema.builder().slots(BOWL.group(), 1, SlotRules.DEFAULT.maxStack(1).accepts(MortarStation::grindable))
                        .control(PROGRESS, ControlSpec.range(0, STROKES, 0).locked()).build())
                .logic(context -> new Logic());
    }

    private static Item result(Item ingredient) {
        if (ingredient == DecorBlocks.POPPY_SEEDS) return DecorBlocks.TERTYI_MAK;
        return ingredient == MythologyOlenchikModBlocks.FOREST_MUSHROOM.get().asItem()
                ? MythologyOlenchikModItems.GROUND_MUSHROOM.get() : Items.AIR;
    }

    static boolean grindable(ItemStack stack) {
        return !stack.isEmpty() && result(stack.getItem()) != Items.AIR;
    }

    static List<Item> ingredients(Player player) {
        var choices = new LinkedHashSet<Item>();
        if (grindable(player.getOffhandItem())) choices.add(player.getOffhandItem().getItem());
        for (ItemStack stack : player.getInventory().items)
            if (grindable(stack)) choices.add(stack.getItem());
        return List.copyOf(choices);
    }

    private static ItemStack ingredient(Player player, Item kind) {
        if (player.getOffhandItem().is(kind)) return player.getOffhandItem();
        for (ItemStack stack : player.getInventory().items)
            if (stack.is(kind)) return stack;
        return ItemStack.EMPTY;
    }

    public static void openHand(ServerPlayer player, InteractionHand hand) {
        if (!(player.getItemInHand(hand).getItem() instanceof StupaItem) || player.isSpectator()) return;
        var level = player.serverLevel();
        Direction front = player.getDirection();
        BlockPos base = player.blockPosition();
        for (Direction direction : new Direction[] {front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()}) {
            for (int height = 0; height <= 1; height++) {
                BlockPos pos = base.relative(direction, 2).above(height);
                if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !level.mayInteract(player, pos)) continue;
                var replaced = level.getBlockState(pos);
                boolean inWater = replaced.is(Blocks.WATER) && replaced.getFluidState().isSource();
                if (!replaced.isAir() && !inWater) continue;
                var anchorState = MortarContent.ANCHOR.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, inWater)
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, front.getOpposite());
                if (!level.setBlock(pos, anchorState, Block.UPDATE_CLIENTS)) continue;
                if (level.getBlockEntity(pos) instanceof MortarEntity anchor) {
                    anchor.reserve(player, hand, replaced);
                    // The regular chunk update can arrive after the station's camera opens.
                    player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
                    if (Diegesis.open(player, pos)) {
                        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new FocusPortable(pos));
                        return;
                    }
                    anchor.restore();
                    break;
                }
                level.setBlock(pos, replaced, Block.UPDATE_CLIENTS);
            }
        }
        player.displayClientMessage(Component.translatable("mortar.mythology_olenchik.no_space"), true);
    }

    static final class Logic implements StationLogic {
        private long lastStroke = Long.MIN_VALUE / 2;

        @Override
        public void onClose(StationContext context, Player player) {
            if (context.type().id().equals(MortarContent.HANDHELD) && context.blockEntity() instanceof MortarEntity anchor)
                anchor.restore();
        }

        @Override
        public void onSlotChanged(StationContext context, SlotRef slot) {
            if (BOWL.equals(slot)) context.state().setControl(PROGRESS, 0);
        }

        @Override
        public void onCustomAction(StationContext context, Player player, String action, CompoundTag data) {
            if (!(player instanceof ServerPlayer sp) || !context.users().contains(player)) return;
            if (context.type().id().equals(MortarContent.HANDHELD)
                    && (!(context.blockEntity() instanceof MortarEntity anchor) || !anchor.validFor(sp))) return;
            var state = context.state();
            ItemStack content = state.getItem(BOWL);
            switch (action) {
                case LOAD -> {
                    if (!content.isEmpty()) return;
                    ResourceLocation id = ResourceLocation.tryParse(data.getString("Ingredient"));
                    Item selected = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
                    if (result(selected) == Items.AIR) return;
                    ItemStack chosen = ingredient(player, selected);
                    if (chosen.isEmpty()) return;
                    state.setItem(BOWL, chosen.copyWithCount(1));
                    if (!player.getAbilities().instabuild) {
                        chosen.shrink(1);
                        player.getInventory().setChanged();
                    }
                    state.setControl(PROGRESS, 0);
                    context.level().playSound(null, context.pos(), SoundEvents.MUD_PLACE, SoundSource.BLOCKS, .48F, 1.25F);
                }
                case GRIND -> {
                    long now = context.level().getGameTime();
                    if (!grindable(content) || now - lastStroke < 3 || state.getControl(PROGRESS) >= STROKES) return;
                    lastStroke = now;
                    float progress = state.getControl(PROGRESS) + 1;
                    state.setControl(PROGRESS, progress);
                    if (progress >= STROKES) state.setItem(BOWL, new ItemStack(result(content.getItem())));
                    if (progress == STROKES || progress % 3 == 0)
                        context.level().playSound(null, context.pos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .4F, progress == STROKES ? 1.38F : .8F);
                    else context.level().playSound(null, context.pos(), SoundEvents.MUD_STEP, SoundSource.BLOCKS, .28F, 1.13F + progress * .018F);
                }
                case COLLECT -> {
                    if (content.isEmpty() || state.getControl(PROGRESS) < STROKES) return;
                    ItemStack result = content.copy();
                    state.setItem(BOWL, ItemStack.EMPTY);
                    state.setControl(PROGRESS, 0);
                    if (!player.getInventory().add(result)) player.drop(result, false);
                    context.level().playSound(null, context.pos(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, .35F, 1.25F);
                }
            }
        }
    }
}
