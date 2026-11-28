package net.mcreator.mythologyolenchik.pottery;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class VesselBlock extends BaseEntityBlock {
    public static final IntegerProperty FORM = IntegerProperty.create("form", 0, PotteryForm.ALL.length - 1);

    VesselBlock() {
        super(Properties.of().strength(.55F).noOcclusion().sound(SoundType.DECORATED_POT)
            .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 6 : 0));
        registerDefaultState(stateDefinition.any().setValue(FORM, 0).setValue(BlockStateProperties.LIT, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FORM, BlockStateProperties.LIT); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new VesselEntity(pos, state); }
    @Override @SuppressWarnings("unchecked")
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state,
            net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide || type != PotteryContent.VESSEL_ENTITY || !VesselCooking.cooks(form(state)) ? null
            : (l, p, s, be) -> ((VesselEntity) be).serverTick();
    }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (level.getBlockEntity(pos) instanceof VesselEntity v && v.food() != 0) VesselCooking.animate(v, form(state), level, pos);
    }
    public static BlockState of(PotteryForm form) { return PotteryContent.VESSEL.defaultBlockState().setValue(FORM, form.ordinal()); }

    public static PotteryForm form(BlockState state) { return PotteryForm.at(state.getValue(FORM)); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        PotteryForm form = form(state);
        float[] profile = form.profile();
        float radius = 0;
        for (int i = 1; i < profile.length; i++) radius = Math.max(radius, profile[i]);
        VoxelShape body = Block.box(8 - radius, 0, 8 - radius, 8 + radius, profile[0], 8 + radius);
        if (form == PotteryForm.CANDLEHOLDER && level.getBlockEntity(pos) instanceof VesselEntity vessel
                && vessel.decoration().is(ItemTags.CANDLES))
            return Shapes.or(body, Block.box(7, PotteryForm.CANDLE_SEAT_Y, 7, 9, PotteryForm.CANDLE_SEAT_Y + 7, 9));
        return body;
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof VesselEntity vessel) vessel.grade(PotteryContent.quality(stack));
    }
    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>();
        VesselEntity vessel = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof VesselEntity v ? v : null;
        drops.add(PotteryContent.stack(form(state), false, vessel == null ? 1 : vessel.grade()));
        if (vessel != null && !vessel.decoration().isEmpty()) drops.add(vessel.decoration().copy());
        if (vessel != null && vessel.food() != 0) {
            ItemStack spill = VesselCooking.spill(form(state), vessel.food());
            if (!spill.isEmpty()) drops.add(spill);
        }
        return drops;
    }
    @Override public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return PotteryContent.stack(form(state), false, level.getBlockEntity(pos) instanceof VesselEntity v ? v.grade() : 1);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof VesselEntity vessel)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        PotteryForm form = form(state);
        boolean lit = state.getValue(BlockStateProperties.LIT);
        if (hand == InteractionHand.MAIN_HAND && VesselCooking.use(vessel, form, level, pos, player, hand))
            return InteractionResult.sidedSuccess(level.isClientSide);
        if (vessel.decoration().isEmpty()) {
            boolean allowed = form == PotteryForm.VASE && held.is(ItemTags.SMALL_FLOWERS)
                || form == PotteryForm.CANDLEHOLDER && held.is(ItemTags.CANDLES);
            if (!allowed) return InteractionResult.PASS;
            if (!level.isClientSide) {
                vessel.decorate(held);
                if (!player.getAbilities().instabuild) held.shrink(1);
            }
        } else if (form == PotteryForm.CANDLEHOLDER && !lit && (held.is(Items.FLINT_AND_STEEL) || held.is(Items.FIRE_CHARGE))) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), 3);
                if (!player.getAbilities().instabuild) {
                    if (held.is(Items.FIRE_CHARGE)) held.shrink(1);
                    else held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                }
            }
        } else if (held.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            if (!level.isClientSide) {
                if (lit) level.setBlock(pos, state.setValue(BlockStateProperties.LIT, false), 3);
                else {
                    ItemStack decoration = vessel.decoration().copy();
                    vessel.decorate(ItemStack.EMPTY);
                    if (!player.getInventory().add(decoration)) player.drop(decoration, false);
                }
            }
        } else return InteractionResult.PASS;
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
