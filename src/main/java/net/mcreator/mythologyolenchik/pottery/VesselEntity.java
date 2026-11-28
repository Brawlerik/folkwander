package net.mcreator.mythologyolenchik.pottery;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class VesselEntity extends PotteryEntity {
    private int grade = 1;
    private ItemStack decoration = ItemStack.EMPTY;
    /** Що вариться/квасне всередині (VesselCooking) і коли наступний крок. */
    private int food;
    private long due;
    private int clock;

    VesselEntity(BlockPos pos, BlockState state) { super(PotteryContent.VESSEL_ENTITY, pos, state); }
    public int grade() { return grade; }
    public ItemStack decoration() { return decoration; }
    void grade(int value) { grade = PotteryContent.quality(value); sync(); }
    void decorate(ItemStack value) { decoration = value.copyWithCount(1); sync(); }
    public int food() { return food; }
    long due() { return due; }
    void food(int stage, long next) { food = stage; due = next; sync(); }
    void serverTick() {
        if (food != 0 && ++clock % 20 == 0 && level instanceof net.minecraft.server.level.ServerLevel sl)
            VesselCooking.tick(this, VesselBlock.form(getBlockState()), sl, worldPosition);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Quality", grade);
        if (!decoration.isEmpty()) tag.put("Decoration", decoration.save(new CompoundTag()));
        if (food != 0) { tag.putInt("Food", food); tag.putLong("Due", due); }
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        grade = tag.contains("Quality") ? PotteryContent.quality(tag.getInt("Quality")) : 1;
        decoration = ItemStack.of(tag.getCompound("Decoration"));
        food = tag.getInt("Food");
        due = tag.getLong("Due");
    }

    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).expandTowards(0, 1, 0);
    }
}
