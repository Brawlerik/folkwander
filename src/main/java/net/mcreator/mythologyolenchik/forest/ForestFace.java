package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Обличчя живого дерева. Не окремий блок, а рельєф на самому стовбурі: рендер бере кору того дерева, на якому
 * обличчя проступило, тож шва між корою і лицем немає. Обличчя спить урівень із корою, а коли хтось підходить —
 * випинається, розплющує очі, кліпає, водить зіницями за гостем і ворушить губами, коли говорить.
 * Поведінку й завдання кожного роду дерева описує {@link ForestTrees}.
 */
public final class ForestFace extends Entity {
    public static final int SLEEP = 0, AWAKE = 1, ANGRY = 2, CONTENT = 3, SINK = 4;
    /** Прапорці стану. */
    public static final int F_QUIET = 1, F_WEDGE_OUT = 2, F_CLAY = 4, F_MOSS = 8, F_WANDER = 16, F_QUEST = 32, F_TRAVEL = 64;

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ForestFace.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> ANCHOR = SynchedEntityData.defineId(ForestFace.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> SIDE = SynchedEntityData.defineId(ForestFace.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(ForestFace.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(ForestFace.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TALK = SynchedEntityData.defineId(ForestFace.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLAGS = SynchedEntityData.defineId(ForestFace.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(ForestFace.class, EntityDataSerializers.INT);
    /** MANY: яке з облич справжнє (спить); MAW: скільки ударів сокирою витримало. */
    private static final EntityDataAccessor<Integer> EXTRA = SynchedEntityData.defineId(ForestFace.class, EntityDataSerializers.INT);

    // серверні лічильники
    int progress, cooldown, life = -1;
    long nextThink;
    // клієнтські плавні значення для рендера
    public float emerge, emergeO, open, openO, lookX, lookXO, lookY, lookYO, anger, angerO;
    public int blink, nextBlink = 40;

    public ForestFace(EntityType<? extends ForestFace> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = false;
    }

    @Override protected void defineSynchedData() {
        entityData.define(KIND, 0);
        entityData.define(ANCHOR, BlockPos.ZERO);
        entityData.define(SIDE, Direction.NORTH.get3DDataValue());
        entityData.define(MOOD, SLEEP);
        entityData.define(LOOK, -1);
        entityData.define(TALK, 0);
        entityData.define(FLAGS, 0);
        entityData.define(VARIANT, 0);
        entityData.define(EXTRA, 0);
    }

    public ForestTrees.Kind kind() {
        ForestTrees.Kind[] all = ForestTrees.Kind.values();
        return all[Mth.clamp(entityData.get(KIND), 0, all.length - 1)];
    }

    public BlockPos anchor() { return entityData.get(ANCHOR); }
    public Direction side() { return Direction.from3DDataValue(entityData.get(SIDE)); }
    public int mood() { return entityData.get(MOOD); }
    public int talk() { return entityData.get(TALK); }
    public int flags() { return entityData.get(FLAGS); }
    public boolean has(int flag) { return (flags() & flag) != 0; }
    public int variant() { return entityData.get(VARIANT); }
    public int extra() { return entityData.get(EXTRA); }

    void mood(int m) { if (mood() != m) entityData.set(MOOD, m); }
    void talkFor(int ticks) { entityData.set(TALK, ticks); }
    void flag(int f, boolean on) { entityData.set(FLAGS, on ? flags() | f : flags() & ~f); }
    void extra(int v) { entityData.set(EXTRA, v); }
    void look(Entity e) { entityData.set(LOOK, e == null ? -1 : e.getId()); }

    public Entity lookTarget() {
        int id = entityData.get(LOOK);
        return id < 0 ? null : level().getEntity(id);
    }

    /** Велике обличчя-паща біля самого кореня. */
    public boolean maw() { return kind() == ForestTrees.Kind.MAW; }

    @Override public EntityDimensions getDimensions(Pose pose) {
        return maw() ? EntityDimensions.scalable(1.5F, 2.1F) : kind() == ForestTrees.Kind.MANY
                ? EntityDimensions.scalable(1.0F, 2.6F) : super.getDimensions(pose);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (KIND.equals(key)) refreshDimensions();
    }

    /** Ставить обличчя на бік стовбура. */
    static ForestFace attach(ServerLevel level, BlockPos trunk, Direction side, ForestTrees.Kind kind, int flags) {
        ForestFace face = ForestContent.face.create(level);
        if (face == null) return null;
        face.entityData.set(KIND, kind.ordinal());
        face.entityData.set(ANCHOR, trunk.immutable());
        face.entityData.set(SIDE, side.get3DDataValue());
        face.entityData.set(FLAGS, flags);
        face.entityData.set(VARIANT, level.random.nextInt(1 << 16));
        if (kind == ForestTrees.Kind.MANY) face.entityData.set(EXTRA, level.random.nextInt(3));
        face.place();
        face.refreshDimensions();
        return level.addFreshEntity(face) ? face : null;
    }

    private void place() {
        BlockPos a = anchor();
        Direction s = side();
        double out = .5 + .02;
        setPos(a.getX() + .5 + s.getStepX() * out, a.getY(), a.getZ() + .5 + s.getStepZ() * out);
        setYRot(s.toYRot());
    }

    /** Точка перед обличчям, де стоїть співрозмовник. */
    public Vec3 front(double distance) {
        Direction s = side();
        return position().add(s.getStepX() * distance, 0, s.getStepZ() * distance);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientTick();
            return;
        }
        if (talk() > 0) entityData.set(TALK, talk() - 1);
        if (tickCount % 20 == 0) {
            BlockState trunk = level().getBlockState(anchor());
            if (!trunk.is(BlockTags.LOGS) && level().isLoaded(anchor())) {
                ((ServerLevel) level()).sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 8, .2, .4, .2, .01);
                discard();
                return;
            }
        }
        if (life > 0 && --life == 0) {
            discard();
            return;
        }
        if (mood() == SINK) return;
        ForestTrees.think(this);
    }

    private void clientTick() {
        emergeO = emerge;
        openO = open;
        lookXO = lookX;
        lookYO = lookY;
        angerO = anger;
        int m = mood();
        float wantEmerge = switch (m) {
            case SLEEP -> has(F_QUIET) ? .55F : .3F;
            case SINK -> 0F;
            default -> 1F;
        };
        emerge += (wantEmerge - emerge) * (m == SINK ? .09F : .06F);
        float wantOpen;
        if (talk() > 0) wantOpen = .25F + .55F * Math.abs(Mth.sin(tickCount * .55F)) * (.6F + .4F * Mth.sin(tickCount * .13F));
        else wantOpen = switch (kind()) {
            case SCREAM -> has(F_WEDGE_OUT) ? .05F : m == AWAKE || m == ANGRY ? .9F + .1F * Mth.sin(tickCount * .7F) : .45F;
            case MAW -> m == ANGRY ? .55F + .45F * Math.abs(Mth.sin(tickCount * .21F)) : m == AWAKE ? .25F + .08F * Mth.sin(tickCount * .07F) : .06F;
            case WHISPER -> m == AWAKE ? .25F + .1F * Mth.sin(tickCount * .3F) : .1F;
            case GUARD -> m == ANGRY ? .4F : .04F;
            default -> m == AWAKE ? .06F + .04F * Mth.sin(tickCount * .05F) : .02F;
        };
        open += (wantOpen - open) * .25F;
        anger += ((m == ANGRY ? 1F : 0F) - anger) * .12F;
        Entity t = lookTarget();
        float tx = 0, ty = 0;
        if (t != null && m != SLEEP) {
            Vec3 d = t.getEyePosition().subtract(position().add(0, maw() ? 1.6 : 1, 0));
            Direction s = side();
            Vec3 right = new Vec3(-s.getStepZ(), 0, s.getStepX());
            double fwd = d.x * s.getStepX() + d.z * s.getStepZ();
            double lat = d.x * right.x + d.z * right.z;
            tx = (float) Mth.clamp(Math.atan2(lat, Math.max(.3, fwd)) / 1.1, -1, 1);
            ty = (float) Mth.clamp(Math.atan2(d.y, Math.max(.5, Math.hypot(fwd, lat))) / 1.1, -1, 1);
        } else if (m != SLEEP) {
            tx = Mth.sin(tickCount * .021F + variant()) * .6F;
            ty = Mth.sin(tickCount * .013F) * .2F;
        }
        lookX += (tx - lookX) * .18F;
        lookY += (ty - lookY) * .18F;
        if (blink > 0) blink--;
        else if (--nextBlink <= 0) {
            blink = 6;
            nextBlink = 50 + random.nextInt(90);
        }
    }

    /** 0 = очі розплющені, 1 = заплющені. */
    public float lid(float pt) {
        int m = mood();
        if (m == SLEEP || m == SINK) return 1;
        float b = blink <= 0 ? 0 : Mth.sin((6 - blink + pt) / 6F * Mth.PI);
        float rest = switch (kind()) {
            case WHISPER -> .5F;
            case WEEP -> .35F;
            case GUARD -> m == ANGRY ? .15F : .3F;
            default -> 0F;
        };
        return Math.max(rest, Math.min(1, b));
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isAttackable() { return true; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isPushable() { return false; }

    @Override public InteractionResult interactAt(Player player, Vec3 hit, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) ForestTrees.interact(sp, this, hit);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return false;
        if (source.getEntity() instanceof ServerPlayer player && !player.isCreative()) {
            ForestTrees.struck(player, this);
            ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level().getBlockState(anchor())),
                    getX(), getY() + 1, getZ(), 10, .2, .3, .2, .1);
            return true;
        }
        if (source.getEntity() instanceof Player creative && creative.isCreative() && creative.isShiftKeyDown()) {
            discard();
            return true;
        }
        return false;
    }

    /** Повільно занурюється в кору й зникає. */
    void sink(int ticks) {
        mood(SINK);
        life = ticks;
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(KIND, tag.getInt("Kind"));
        entityData.set(ANCHOR, NbtUtils.readBlockPos(tag.getCompound("Anchor")));
        entityData.set(SIDE, tag.getInt("Side"));
        entityData.set(FLAGS, tag.getInt("Flags"));
        entityData.set(VARIANT, tag.getInt("Variant"));
        entityData.set(EXTRA, tag.getInt("Extra"));
        progress = tag.getInt("Progress");
        refreshDimensions();
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Kind", entityData.get(KIND));
        tag.put("Anchor", NbtUtils.writeBlockPos(anchor()));
        tag.putInt("Side", entityData.get(SIDE));
        tag.putInt("Flags", flags());
        tag.putInt("Variant", variant());
        tag.putInt("Extra", extra());
        tag.putInt("Progress", progress);
    }

    @Override public boolean shouldBeSaved() {
        return !has(F_WANDER) && life < 0 && super.shouldBeSaved();
    }
}
