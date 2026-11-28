package net.mcreator.mythologyolenchik.mortar;

import com.pockyl.diegesis.api.Diegesis;
import net.mcreator.mythologyolenchik.item.StupaItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class MortarEntity extends BlockEntity {
    private ServerPlayer owner;
    private InteractionHand hand;
    private ItemStack tool = ItemStack.EMPTY;
    private BlockState replaced = Blocks.AIR.defaultBlockState();

    MortarEntity(BlockPos pos, BlockState state) {
        super(MortarContent.ENTITY, pos, state);
    }

    void reserve(ServerPlayer player, InteractionHand hand, BlockState replaced) {
        this.owner = player;
        this.hand = hand;
        this.tool = player.getItemInHand(hand);
        this.replaced = replaced;
        setChanged();
    }

    boolean validFor(ServerPlayer player) {
        return owner == player && player.isAlive() && !player.isSpectator() && player.level() == level
                && player.getItemInHand(hand) == tool && !tool.isEmpty() && tool.getItem() instanceof StupaItem;
    }

    void checkAnchor() {
        if (!(level instanceof ServerLevel world)) return;
        var session = Diegesis.activeStation(world, worldPosition);
        if (owner != null && validFor(owner) && session.filter(s -> s.users().contains(owner)).isPresent()) return;
        if (owner != null && session.filter(s -> s.users().contains(owner)).isPresent()) Diegesis.close(owner);
        restore();
    }

    void restore() {
        if (level != null && level.getBlockEntity(worldPosition) == this && level.getBlockState(worldPosition).is(MortarContent.ANCHOR))
            level.setBlock(worldPosition, replaced, Block.UPDATE_CLIENTS);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (getBlockState().is(MortarContent.ANCHOR)) tag.put("Replaced", NbtUtils.writeBlockState(replaced));
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Replaced"))
            replaced = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Replaced"));
        owner = null;
        tool = ItemStack.EMPTY;
    }
}
