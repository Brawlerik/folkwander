package net.mcreator.mythologyolenchik.pottery;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerLevel;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

public final class WheelEntity extends PotteryEntity {
    public static final int EMPTY = 0, SHAPING = 1, FINISHING = 2;
    public static final int NPC_CLAY = 16, NPC_SHAPE = 160, NPC_POLISH = 220, NPC_DONE = 272;
    private UUID owner;
    private UUID stationUser, worker;
    private int phase, target = PotteryForm.FREE, steps, grade;
    private int npcForm = PotteryForm.FREE, lastNpcForm = PotteryForm.FREE;
    private long workedAt, npcStarted, npcTouched;
    private long lastStroke = Long.MIN_VALUE;
    private float[] shape = PotteryForm.blank();

    public WheelEntity(BlockPos pos, BlockState state) { super(PotteryContent.WHEEL_ENTITY, pos, state); }
    public int phase() { return phase; }
    public int target() { return target; }
    public int steps() { return steps; }
    public float[] shape() { return shape.clone(); }
    public boolean owns(UUID player) { return player.equals(owner); }
    public boolean workingNpc() { return phase == EMPTY && PotteryForm.valid(npcForm); }
    public boolean beingWorkedBy(UUID id) { return workingNpc() && id.equals(worker); }
    public PotteryForm npcForm() { return PotteryForm.at(npcForm); }
    public float npcAge(float partial) {
        return level == null ? 0 : PotteryForm.clamp(level.getGameTime() - npcStarted + partial, 0, NPC_DONE);
    }
    public float[] npcProfile(float age) {
        float[] profile = PotteryForm.blank();
        float[] desired = npcForm().profile();
        float shaping = PotteryForm.clamp((age - NPC_CLAY) / (NPC_SHAPE - NPC_CLAY), 0, 1);
        profile[0] = PotteryForm.mix(profile[0], Math.max(2, desired[0] * .92F), PotteryForm.ease(shaping));
        for (int i = 1; i < profile.length; i++) {
            float section = PotteryForm.ease((shaping - (i - 1) * .07F) / .65F);
            profile[i] = PotteryForm.mix(profile[i], desired[i] * .94F, section);
        }
        return profile;
    }
    public float finishProgress(float partial) {
        if (steps == 0 || level == null) return 0;
        float p = PotteryForm.clamp((level.getGameTime() - workedAt + partial) / PotteryForm.STEP_TICKS, 0, 1);
        return (steps - 1 + p * p * (3 - 2 * p)) / PotteryForm.FINISH_STEPS;
    }

    boolean open(ServerPlayer player) {
        if (workingNpc() || stationUser != null && !stationUser.equals(player.getUUID())) return false;
        stationUser = player.getUUID();
        if (phase == EMPTY && !clay(player).isEmpty()) start(player, PotteryForm.FREE);
        return true;
    }

    void close(UUID player) {
        if (player.equals(stationUser)) stationUser = null;
    }

    void choosePattern(ServerPlayer player, int form) {
        if (workingNpc() || (form != PotteryForm.FREE && !PotteryForm.valid(form))) return;
        if (phase == EMPTY) start(player, form);
        else if (phase == SHAPING && owns(player.getUUID()) && target != form) {
            target = form;
            sync();
        }
    }

    private static ItemStack clay(ServerPlayer player) {
        if (player.getMainHandItem().is(Items.CLAY_BALL)) return player.getMainHandItem();
        if (player.getOffhandItem().is(Items.CLAY_BALL)) return player.getOffhandItem();
        int slot = player.getInventory().findSlotMatchingItem(new ItemStack(Items.CLAY_BALL));
        return slot < 0 ? ItemStack.EMPTY : player.getInventory().getItem(slot);
    }

    void start(ServerPlayer player, int form) {
        if (phase != EMPTY || workingNpc() || (form != PotteryForm.FREE && !PotteryForm.valid(form))) return;
        ItemStack clay = clay(player);
        if (clay.isEmpty() && !player.getAbilities().instabuild) {
            player.displayClientMessage(Component.translatable("pottery.mythology_olenchik.need_clay"), true);
            return;
        }
        if (!player.getAbilities().instabuild) {
            clay.shrink(1);
            player.getInventory().setChanged();
        }
        owner = player.getUUID();
        phase = SHAPING;
        target = form;
        shape = PotteryForm.blank();
        sound(SoundEvents.MUD_PLACE, .7F, .95F);
        sync();
    }

    void sculpt(ServerPlayer player, CompoundTag data) {
        if (phase != SHAPING || !owns(player.getUUID())) return;
        int band = data.getInt("Band");
        float horizontal = data.getFloat("Width"), vertical = data.getFloat("Height");
        long now = level.getGameTime();
        if (band < 1 || band >= PotteryForm.SIZE || !Float.isFinite(horizontal) || !Float.isFinite(vertical)
                || lastStroke == now || Math.abs(horizontal) > 1.6F || Math.abs(vertical) > 1.6F) return;
        lastStroke = now;
        PotteryForm.stroke(shape, band, horizontal, vertical, target);
        if (now - workedAt >= 6) {
            sound(SoundEvents.MUD_STEP, .38F, 1.05F + level.random.nextFloat() * .2F);
            workedAt = now;
        }
        sync();
    }

    void finish(ServerPlayer player, int chosen) {
        if (phase != SHAPING || !owns(player.getUUID()) || !PotteryForm.valid(chosen)) return;
        int score = PotteryForm.at(chosen).score(shape);
        if (target >= 0) {
            if (target != chosen || score < PotteryContent.guidedMinimum()) return;
        } else {
            int best = PotteryForm.ranked(shape)[0].score(shape);
            if (score < PotteryContent.freeMinimum() || best - score > PotteryForm.TIE) return;
        }
        target = chosen;
        grade = PotteryForm.quality(score);
        phase = FINISHING;
        steps = 0;
        sync();
    }

    void smooth(ServerPlayer player) {
        if (phase != FINISHING || !owns(player.getUUID())) return;
        long now = level.getGameTime();
        if (steps > 0 && now - workedAt < PotteryForm.STEP_TICKS) return;
        if (steps == PotteryForm.FINISH_STEPS) {
            net.minecraft.world.entity.player.Inventory inventory = player.getInventory();
            ItemStack raw = PotteryContent.stack(PotteryForm.at(target), true, grade);
            reset();
            if (!inventory.add(raw)) player.drop(raw, false);
            sound(SoundEvents.DECORATED_POT_PLACE, .65F, .9F);
        } else {
            steps++;
            workedAt = now;
            sound(SoundEvents.MUD_STEP, .48F, .87F + steps * .08F);
        }
        sync();
    }

    void reclaim(ServerPlayer player) {
        if (phase == EMPTY || !owns(player.getUUID())) return;
        ItemStack stack = retained();
        reset();
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        sync();
    }

    void dropWork() {
        if (level == null || level.isClientSide || phase == EMPTY) return;
        ItemStack stack = retained();
        reset();
        Containers.dropItemStack(level, worldPosition.getX() + .5, worldPosition.getY() + .7, worldPosition.getZ() + .5, stack);
    }

    private ItemStack retained() {
        return steps == PotteryForm.FINISH_STEPS ? PotteryContent.stack(PotteryForm.at(target), true, grade) : new ItemStack(Items.CLAY_BALL);
    }

    private void reset() {
        phase = EMPTY;
        owner = null;
        target = PotteryForm.FREE;
        steps = 0;
        grade = 0;
        workedAt = 0;
        shape = PotteryForm.blank();
    }

    public boolean npcWork(SettlerEntity potter) {
        return beginNpcWork(potter.getUUID());
    }

    public boolean npcWork(net.mcreator.mythologyolenchik.forest.LisovykEntity potter) {
        return beginNpcWork(potter.getUUID());
    }

    private boolean beginNpcWork(UUID id) {
        if (!(level instanceof ServerLevel) || phase != EMPTY || stationUser != null
                || workingNpc() && !id.equals(worker)) return false;
        long now = level.getGameTime();
        npcTouched = now;
        if (!workingNpc() || now - npcStarted >= NPC_DONE) {
            worker = id;
            int next = level.random.nextInt(PotteryForm.ALL.length - (lastNpcForm < 0 ? 0 : 1));
            if (lastNpcForm >= 0 && next >= lastNpcForm) next++;
            npcForm = lastNpcForm = next;
            npcStarted = now;
            sync();
        }
        return true;
    }

    void tickNpc() {
        if (!workingNpc() || !(level instanceof ServerLevel server)) return;
        var potter = worker == null ? null : server.getEntity(worker);
        boolean usingWheel = potter instanceof SettlerEntity settler && settler.activity() == SettlerEntity.WORK
                || potter instanceof net.mcreator.mythologyolenchik.forest.LisovykEntity forestPotter
                    && forestPotter.role() == net.mcreator.mythologyolenchik.forest.LisovykEntity.R_CRAFTER && forestPotter.variant == 2;
        if (worker == null || server.getGameTime() - npcTouched > 20
                || !usingWheel || !potter.isAlive() || !potter.blockPosition().closerThan(worldPosition, 2.3)) {
            worker = null;
            npcForm = PotteryForm.FREE;
            sync();
            return;
        }
        long age = server.getGameTime() - npcStarted;
        if (age == NPC_CLAY) sound(SoundEvents.MUD_PLACE, .5F, .94F);
        else if (age > NPC_CLAY && age < NPC_POLISH && age % 19 == 0)
            sound(SoundEvents.MUD_STEP, .27F, 1.05F);
        else if (age == NPC_POLISH) sound(SoundEvents.DECORATED_POT_PLACE, .35F, .87F);
    }

    private void sound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Phase", phase);
        tag.putInt("Target", target);
        tag.putInt("Steps", steps);
        tag.putInt("Quality", grade);
        tag.putLong("WorkedAt", workedAt);
        tag.putInt("NpcForm", npcForm);
        tag.putInt("LastNpcForm", lastNpcForm);
        tag.putLong("NpcStarted", npcStarted);
        if (worker != null) tag.putUUID("NpcWorker", worker);
        if (owner != null) tag.putUUID("Owner", owner);
        ListTag values = new ListTag();
        for (float dimension : shape) values.add(FloatTag.valueOf(dimension));
        tag.put("Shape", values);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        phase = Math.max(EMPTY, Math.min(FINISHING, tag.getInt("Phase")));
        int savedTarget = tag.getInt("Target");
        target = PotteryForm.valid(savedTarget) ? savedTarget : PotteryForm.FREE;
        steps = Math.max(0, Math.min(PotteryForm.FINISH_STEPS, tag.getInt("Steps")));
        grade = PotteryContent.quality(tag.getInt("Quality"));
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        workedAt = tag.getLong("WorkedAt");
        worker = tag.hasUUID("NpcWorker") ? tag.getUUID("NpcWorker") : null;
        npcForm = worker == null ? PotteryForm.FREE : tag.getInt("NpcForm");
        lastNpcForm = tag.contains("LastNpcForm") ? tag.getInt("LastNpcForm") : PotteryForm.FREE;
        if (!PotteryForm.valid(lastNpcForm)) lastNpcForm = PotteryForm.FREE;
        npcStarted = tag.getLong("NpcStarted");
        shape = PotteryForm.blank();
        ListTag values = tag.getList("Shape", 5);
        if (values.size() == PotteryForm.SIZE) {
            for (int i = 0; i < values.size(); i++) {
                float value = values.getFloat(i);
                if (Float.isFinite(value)) shape[i] = PotteryForm.clamp(value, i == 0 ? 2 : 1.35F, i == 0 ? 14.6F : 7.35F);
            }
        }
        if (owner == null || phase == FINISHING && target < 0) reset();
    }

    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(.6, 0, .6).expandTowards(0, 1, 0); }
}
