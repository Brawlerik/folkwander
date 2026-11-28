package net.mcreator.mythologyolenchik.forest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Ент — живе дерево. Три історії:
 * <ul>
 * <li>{@link #STALK}: іде слідом, поки гравець не дивиться — чутно важкі кроки; обернешся, і за спиною стоїть дерево,
 * що завмерло в позі з піднятими гілками. Якщо довго на нього дивитися зблизька — вкорінюється й стає деревом на стежці.</li>
 * <li>{@link #RISE} → {@link #WALK} → {@link #ROOT}: справжнє дерево вдалині підводиться, витягає коріння,
 * переходить на інше місце й там вростає — разом зі своєю кроною (переноситься форма дерева).</li>
 * <li>{@link #HOSTILE}: прокинувся, бо рубали (старий механізм зі стовбуром-приманкою) або вдарили.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestEnt extends Monster {
    public static final IntegerProperty WOOD = IntegerProperty.create("wood", 0, 2);
    public static final int HOSTILE = 0, STALK = 1, FROZEN = 2, RISE = 3, WALK = 4, ROOT = 5;
    public static final int OAK = 0, BIRCH = 1, DARK_OAK = 2, SPRUCE = 3;
    private static final EntityDataAccessor<Integer> SKIN = SynchedEntityData.defineId(ForestEnt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WAKE = SynchedEntityData.defineId(ForestEnt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(ForestEnt.class, EntityDataSerializers.INT);
    /** Форма дерева для клієнта: ент малюється тими самими блоками, з яких стояв у лісі. */
    private static final EntityDataAccessor<CompoundTag> PLAN = SynchedEntityData.defineId(ForestEnt.class, EntityDataSerializers.COMPOUND_TAG);
    /** Поточний удар для клієнта: вид (молодші 4 біти) і лічильник, щоб той самий удар двічі поспіль теж почався знову. */
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(ForestEnt.class, EntityDataSerializers.INT);
    private static final String NEXT_STALK = "ForestEntStalkAt", NEXT_WANDER = "ForestEntWanderAt";
    /** Удари: гілкою навідліг, двома руками об землю, тупіт — коріння вистрілює з-під землі під ногами в цілі. */
    public static final int STRIKE = 1, SLAM = 2, STOMP = 3;
    private static final int[] ACT_LEN = {1, 14, 24, 22};

    private UUID prey;
    private Vec3 dest;
    private int timer, seen, unseen, life, closeUnseen;
    private int act, actTick, actSeq, cooldown, stuck, fear;
    // клієнт: коли почався видимий удар
    private int seenAct, actStart;
    /** Форма перенесеного дерева: зсуви від основи стовбура і стани блоків. */
    private final List<BlockPos> planAt = new ArrayList<>();
    private final List<BlockState> planState = new ArrayList<>();
    /** Поворот, у якому знято дерево (кратний 90°), і чи дерево лише «наснилося» (тимчасове). */
    private int restYaw;
    private boolean dreamPlan;
    private Shape shape;
    private CompoundTag shapeTag;

    // клієнтське згладжування поз
    public float tree, treeO, sink, sinkO, eyes, eyesO;
    private boolean primed;

    public ForestEnt(EntityType<? extends ForestEnt> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0F);
        // крони не стіна: ент проходить крізь листя, обламуючи його (див. clearLeaves)
        setPathfindingMalus(BlockPathTypes.LEAVES, 0F);
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 42)
                .add(Attributes.MOVEMENT_SPEED, .26).add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, .9).add(Attributes.FOLLOW_RANGE, 30);
    }

    @Override protected void registerGoals() {
        // бій веде сам hostile(): власні удари з замахом, а не ванільний тичок
        goalSelector.addGoal(0, new FloatGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, ForestEnt.class));
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SKIN, 0);
        entityData.define(WAKE, 0);
        entityData.define(MODE, HOSTILE);
        entityData.define(PLAN, new CompoundTag());
        entityData.define(ACT, 0);
    }

    /** Вид удару, що зараз грає (0 — жодного). Лише для клієнта. */
    public int actKind() {
        int k = seenAct & 15;
        return k > 0 && k < ACT_LEN.length && tickCount - actStart <= ACT_LEN[k] ? k : 0;
    }

    /** Поступ удару 0..1. Лише для клієнта. */
    public float actProgress(float pt) {
        int k = actKind();
        return k == 0 ? 0 : Mth.clamp((tickCount - actStart + pt) / ACT_LEN[k], 0, 1);
    }

    public static float quarter(float yaw) { return Math.round(yaw / 90F) * 90F; }

    private static int pack(BlockPos o) { return (o.getX() + 64) | (o.getY() + 64) << 8 | (o.getZ() + 64) << 16; }

    private void syncPlan() {
        int n = planAt.size();
        int[] p = new int[n], st = new int[n];
        for (int i = 0; i < n; i++) {
            p[i] = pack(planAt.get(i));
            st[i] = Block.getId(planState.get(i));
        }
        CompoundTag t = new CompoundTag();
        t.putIntArray("P", p);
        t.putIntArray("S", st);
        t.putInt("Y", restYaw);
        t.putInt("W", skin());
        entityData.set(PLAN, t);
    }

    /** Звичайне дерево «з нічого» — для ента, що йшов слідом (поставлене ним дерево потім розтане). */
    private void growPlan(int skin, int h) {
        planAt.clear();
        planState.clear();
        dreamPlan = true;
        BlockState log = ordinaryLog(skin), leaves = leavesOf(skin);
        int top = skin == SPRUCE ? h + 1 : h;
        for (int y = 0; y < h; y++) add(0, y, 0, log);
        for (int y = 2; y <= top; y++)
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx == 0 && dz == 0 && y < h) continue;
                    int r = skin == SPRUCE ? ((top - y) % 2 == 0 ? 1 : 2) - (y == top ? 1 : 0) : y >= h - 1 ? 1 : 2;
                    if (skin != SPRUCE && y < h - 2) continue;
                    if (Math.abs(dx) > r || Math.abs(dz) > r) continue;
                    boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
                    if (corner && (y == top || r == 1 && y >= h || (pack(new BlockPos(dx, y, dz)) * 31 + getId()) % 3 != 0)) continue;
                    if (y == top && skin != SPRUCE && Math.abs(dx) + Math.abs(dz) > 1) continue;
                    add(dx, y, dz, leaves);
                }
        syncPlan();
    }

    private void add(int x, int y, int z, BlockState st) {
        planAt.add(new BlockPos(x, y, z));
        planState.add(st);
    }

    /** Клієнтська форма: колоди й листя зі зсувами, де починається крона, якою деревиною робити руки й ноги. */
    public static final class Shape {
        public final int[] x, y, z;
        public final BlockState[] states;
        public final int rest, crown;
        public final BlockState log, leaves;

        Shape(CompoundTag t, int skin) {
            int[] p = t.getIntArray("P"), st = t.getIntArray("S");
            int n = Math.min(p.length, st.length);
            x = new int[n];
            y = new int[n];
            z = new int[n];
            states = new BlockState[n];
            int c = 99;
            BlockState l = null, lv = null;
            for (int i = 0; i < n; i++) {
                x[i] = (p[i] & 255) - 64;
                y[i] = (p[i] >> 8 & 255) - 64;
                z[i] = (p[i] >> 16 & 255) - 64;
                states[i] = Block.stateById(st[i]);
                if (states[i].is(BlockTags.LEAVES)) {
                    c = Math.min(c, y[i]);
                    if (lv == null) lv = states[i];
                } else if (l == null && x[i] == 0 && z[i] == 0 && states[i].is(BlockTags.LOGS)) l = states[i];
            }
            rest = t.getInt("Y");
            crown = c == 99 ? 3 : c;
            if (l == null) l = ordinaryLog(skin);
            log = l.hasProperty(BlockStateProperties.AXIS) ? l.setValue(BlockStateProperties.AXIS, Direction.Axis.Y) : l;
            leaves = lv == null ? leavesOf(skin) : lv;
        }

        public BlockState lying() {
            return log.hasProperty(BlockStateProperties.AXIS) ? log.setValue(BlockStateProperties.AXIS, Direction.Axis.Z) : log;
        }
    }

    public Shape shape() {
        CompoundTag t = entityData.get(PLAN);
        if (shape == null || t != shapeTag) {
            shapeTag = t;
            shape = new Shape(t, skin());
        }
        return shape;
    }

    @Override public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3, 0, 3).expandTowards(0, 7, 0);
    }

    public int skin() { return entityData.get(SKIN); }
    public int wakeTicks() { return entityData.get(WAKE); }
    public int mode() { return entityData.get(MODE); }

    private void setMode(int mode, int timer) {
        entityData.set(MODE, mode);
        this.timer = timer;
        seen = unseen = 0;
    }

    // ================================================================ кадр

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) clientTick();
    }

    private void clientTick() {
        treeO = tree;
        sinkO = sink;
        eyesO = eyes;
        int a = entityData.get(ACT);
        if (a != seenAct) {
            seenAct = a;
            actStart = tickCount;
        }
        int mode = mode();
        if (!primed) {
            primed = true;
            if (mode == RISE) sink = sinkO = tree = treeO = 1;
            if (mode == FROZEN || mode == ROOT) tree = treeO = 1;
        }
        float treeTarget = switch (mode) {
            case FROZEN, ROOT -> 1;
            case RISE -> sink > .35F ? 1 : 0;
            case STALK -> .35F;
            case HOSTILE -> wakeTicks() > 0 ? .5F : 0;
            default -> 0;
        };
        // завмирає блискавично (поки гравець обертається), розгинається — повільно
        float rate = treeTarget > tree ? (mode == FROZEN ? .45F : .08F) : .05F;
        tree += Mth.clamp(treeTarget - tree, -rate, rate);
        float sinkTarget = mode == ROOT ? 1 : 0;
        sink += Mth.clamp(sinkTarget - sink, -.022F, .028F);
        float eyesTarget = mode == HOSTILE || mode == WALK ? 1 : mode == STALK ? .6F : 0;
        eyes += Mth.clamp(eyesTarget - eyes, -.3F, .06F);
        if (mode == RISE || mode == ROOT) {
            if (random.nextInt(3) == 0) {
                BlockState below = level().getBlockState(blockPosition().below());
                level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, below.isAir() ? Blocks.ROOTED_DIRT.defaultBlockState() : below),
                        getX() + (random.nextDouble() - .5) * 1.6, getY() + .1, getZ() + (random.nextDouble() - .5) * 1.6, 0, .15, 0);
            }
        }
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (planAt.isEmpty()) {
            restYaw = (int) quarter(yBodyRot);
            growPlan(skin(), 4 + random.nextInt(2));
        }
        life++;
        if ((mode() == HOSTILE || mode() == WALK) && wakeTicks() == 0 && tickCount % 4 == 0) clearLeaves(level);
        switch (mode()) {
            case HOSTILE -> hostile(level);
            case STALK, FROZEN -> stalk(level);
            case RISE -> {
                getNavigation().stop();
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (timer % 12 == 0) Deception.play(level, position().add(0, 1, 0), ForestContent.creak, 1.4F, .5F + random.nextFloat() * .1F);
                if (--timer <= 0) setMode(WALK, 900);
            }
            case WALK -> walk(level);
            case ROOT -> {
                getNavigation().stop();
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (timer % 10 == 0) Deception.play(level, position(), SoundEvents.ROOTED_DIRT_BREAK, .9F, .6F);
                if (--timer <= 0) plant(level);
            }
            default -> {}
        }
    }

    private void hostile(ServerLevel level) {
        LivingEntity target = getTarget();
        // ворога пам'ятає й після перезаходу: шукає того самого гравця
        if ((target == null || !target.isAlive()) && prey != null) {
            Player p = level.getPlayerByUUID(prey);
            if (p != null && !p.isSpectator() && !p.isCreative() && distanceTo(p) < 40) setTarget(target = p);
        }
        if (wakeTicks() > 0) {
            // прокидається: тремтить, з кори сиплеться труха, висмикує ноги-корені
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            int w = wakeTicks() - 1;
            entityData.set(WAKE, w);
            if (target != null) getLookControl().setLookAt(target);
            if (w % 5 == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, shapeLog()), getX(), getY() + 1.6, getZ(), 10, .5, .9, .5, .05);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), getX(), getY() + .1, getZ(),
                        8, .7, .05, .7, .08);
            }
            if (w % 9 == 0) Deception.play(level, position(), SoundEvents.ROOTED_DIRT_BREAK, 1.2F, .5F + random.nextFloat() * .1F);
            if (w == 12) Deception.play(level, position().add(0, 2.2, 0), ForestContent.growl, 1.8F, .5F);
            return;
        }
        if (tickCount % 20 == 0 && calmedByMaster(level)) return;
        if (fear > 0 || isOnFire()) {
            flee(level, target);
            return;
        }
        if (act != 0) {
            runAct(level, target);
            return;
        }
        if (cooldown > 0) cooldown--;
        boolean lost = target == null || !target.isAlive() || distanceTo(target) > 32
                || target instanceof Player pl && (pl.isCreative() || pl.isSpectator());
        if (lost) {
            getNavigation().stop();
            if (++unseen > 160) giveUp(level);
            return;
        }
        boolean sees = getSensing().hasLineOfSight(target);
        if (sees) unseen = 0;
        else if (++unseen > 400) {
            giveUp(level);
            return;
        }
        getLookControl().setLookAt(target, 30, 30);
        double d = distanceTo(target);
        boolean blocked = d > 3 && (getNavigation().isDone() || horizontalCollision);
        stuck = blocked ? stuck + 1 : Math.max(0, stuck - 2);
        if (cooldown == 0 && sees) {
            if (d < 3.1 && random.nextInt(3) == 0) startAct(SLAM);
            else if (d < 3.5) startAct(STRIKE);
            else if (d > 4.5 && d < 14 && (stuck > 60 || random.nextInt(140) == 0)) startAct(STOMP);
            if (act != 0) {
                getNavigation().stop();
                return;
            }
        }
        if (d > 2.6) {
            if (tickCount % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(target, 1);
            if (tickCount % 15 == 0 && getDeltaMovement().horizontalDistanceSqr() > 1e-4)
                Deception.play(level, position(), ForestContent.steps, 1.3F, .45F + random.nextFloat() * .08F);
        } else getNavigation().stop();
    }

    private BlockState shapeLog() {
        for (BlockState s : planState) if (s.is(BlockTags.LOGS)) return s;
        return ordinaryLog(skin());
    }

    private void startAct(int kind) {
        act = kind;
        actTick = 0;
        actSeq = (actSeq + 1) & 15;
        entityData.set(ACT, kind | actSeq << 4);
    }

    /** Удар іде своїм ходом: замах, мить удару, відновлення. Під час удару ент не біжить. */
    private void runAct(ServerLevel level, LivingEntity target) {
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (target != null) {
            getLookControl().setLookAt(target, 30, 30);
            float want = LisovykEntity.facing(position(), target.position());
            setYRot(Mth.approachDegrees(getYRot(), want, 6));
            yBodyRot = yHeadRot = getYRot();
        }
        actTick++;
        if (actTick == 2) Deception.play(level, position().add(0, 2.4, 0), ForestContent.creak, 1.3F, .62F + random.nextFloat() * .1F);
        switch (act) {
            case STRIKE -> { if (actTick == 7) strike(level, target); }
            case SLAM -> { if (actTick == 14) slam(level); }
            case STOMP -> { if (actTick == 12) stomp(level, target); }
            default -> {}
        }
        if (actTick >= ACT_LEN[act]) {
            cooldown = act == STOMP ? 80 : act == SLAM ? 36 : 16;
            act = 0;
            entityData.set(ACT, actSeq << 4);
        }
    }

    private Vec3 front(double k) {
        float r = getYRot() * Mth.DEG_TO_RAD;
        return position().add(-Mth.sin(r) * k, 0, Mth.cos(r) * k);
    }

    private boolean foe(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof ForestEnt || e instanceof LisovykEntity || e instanceof ForestGuardian) return false;
        return !(e instanceof Player p) || !p.isCreative() && !p.isSpectator();
    }

    /** Гілкою навідліг: одна ціль перед ним, відкидає вбік. */
    private void strike(ServerLevel level, LivingEntity target) {
        playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1.1F, .6F);
        if (target == null || distanceTo(target) > 3.9 || !foe(target)) return;
        if (target.hurt(damageSources().mobAttack(this), 6)) {
            float r = getYRot() * Mth.DEG_TO_RAD;
            target.knockback(1.1, Mth.sin(r), -Mth.cos(r));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, leavesOf(skin())), target.getX(), target.getY() + 1.2, target.getZ(),
                    12, .3, .3, .3, .1);
        }
    }

    /** Обома руками об землю: б'є всіх поруч і підкидає. */
    private void slam(ServerLevel level) {
        Vec3 c = front(1.5);
        BlockState ground = level.getBlockState(BlockPos.containing(c.x, getY() - .5, c.z));
        if (ground.isAir()) ground = Blocks.ROOTED_DIRT.defaultBlockState();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, getY() + .1, c.z, 60, 1.2, .1, 1.2, .2);
        level.sendParticles(ParticleTypes.POOF, c.x, getY() + .2, c.z, 10, 1, .1, 1, .02);
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 2F, .45F);
        playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1.2F, .45F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(3.2, 1.5, 3.2).expandTowards(0, 1, 0), this::foe)) {
            if (e.hurt(damageSources().mobAttack(this), 9)) {
                Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1e-4 ? Vec3.ZERO : away.normalize().scale(.7);
                e.push(away.x, .5, away.z);
                e.hurtMarked = true;
            }
        }
    }

    /** Тупіт: коріння біжить під землею й вистрілює під ногами цілі — хапає й не дає тікати. */
    private void stomp(ServerLevel level, LivingEntity target) {
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 2F, .4F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), getX(), getY() + .1, getZ(),
                30, 1, .05, 1, .15);
        if (target == null || !foe(target) || distanceTo(target) > 16) return;
        Vec3 from = position(), to = target.position();
        for (int i = 1; i <= 8; i++) {
            Vec3 p = from.lerp(to, i / 8.0);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), p.x, p.y + .1, p.z, 4, .2, .05, .2, .05);
        }
        target.hurt(damageSources().mobAttack(this), 4);
        if (target instanceof ServerPlayer sp) ForestRoots.grip(sp, 50, 2, null);
        else target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4));
        if (ForestRoots.lashesNear(level, to, 5) < 2)
            for (int i = 0; i < 2; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                BlockPos g = BlockPos.containing(to.x + Math.cos(a) * 2, to.y - .5, to.z + Math.sin(a) * 2);
                if (level.getBlockState(g).isFaceSturdy(level, g, Direction.UP) && level.getBlockState(g.above()).canBeReplaced())
                    ForestRoots.lash(level, g, 1, 120);
            }
    }

    /** Вогонь — єдине, чого ент боїться: відступає, тріщить, гасне. */
    private void flee(ServerLevel level, LivingEntity from) {
        if (fear > 0) fear--;
        if (tickCount % 20 == 0) Deception.play(level, position().add(0, 2, 0), ForestContent.creak, 1.6F, .8F + random.nextFloat() * .1F);
        if (tickCount % 3 == 0) level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 2.4, getZ(), 3, .5, .6, .5, .01);
        if (from == null || tickCount % 10 != 0) return;
        Vec3 away = position().subtract(from.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4) away = new Vec3(1, 0, 0);
        Vec3 to = position().add(away.normalize().scale(7));
        getNavigation().moveTo(to.x, getY(), to.z, 1.15);
    }

    /** Лісовик поруч — ент вгамовується й іде вростати. */
    private boolean calmedByMaster(ServerLevel level) {
        if (level.getEntitiesOfClass(LisovykEntity.class, getBoundingBox().inflate(10)).isEmpty()) return false;
        Deception.play(level, position().add(0, 2, 0), ForestContent.hush, 1.2F, .8F);
        setTarget(null);
        prey = null;
        act = 0;
        entityData.set(ACT, actSeq << 4);
        giveUp(level);
        return true;
    }

    /** Загубив кривдника: відходить до вільного місця й там вростає деревом, яке пам'ятає, що воно ент. */
    private void giveUp(ServerLevel level) {
        setTarget(null);
        BlockPos spot = rootSpot(level);
        if (spot != null && spot.distSqr(blockPosition()) > 2) {
            dest = Vec3.atBottomCenterOf(spot);
            setMode(WALK, 400);
        } else setMode(ROOT, 46);
    }

    /** Місце, де дерево стане природно: земля під ногами, вільний стовп, нікого поруч. */
    private BlockPos rootSpot(ServerLevel level) {
        int height = 6;
        for (BlockPos p : planAt) height = Math.max(height, p.getY() + 2);
        BlockPos best = null;
        for (int k = 0; k < 28; k++) {
            double a = random.nextDouble() * Math.PI * 2, d = k < 4 ? 0 : 2 + random.nextDouble() * 6;
            BlockPos g = Apparitions.ground(level, getX() + Math.cos(a) * d, getZ() + Math.sin(a) * d);
            if (g == null || Math.abs(g.getY() - getBlockY()) > 3 || ForestEdits.edited(g.below())) continue;
            if (!level.getBlockState(g.below()).is(BlockTags.DIRT)) continue;
            if (level.getNearestPlayer(g.getX() + .5, g.getY(), g.getZ() + .5, 6, false) != null) continue;
            boolean free = true;
            for (int y = 0; y < height && free; y++) {
                BlockState s = level.getBlockState(g.above(y));
                free = s.canBeReplaced() || s.is(BlockTags.LEAVES);
            }
            for (Direction dir : Direction.Plane.HORIZONTAL)
                if (free && level.getBlockState(g.relative(dir)).is(BlockTags.LOGS)) free = false;
            if (free) {
                best = g;
                break;
            }
        }
        return best;
    }

    /** Листя на шляху обламується (і з часом відростає) — інакше триметровий ент застрягає під кронами. */
    private void clearLeaves(ServerLevel level) {
        Vec3 m = getDeltaMovement().multiply(1, 0, 1);
        if (m.lengthSqr() < 1e-5 && !horizontalCollision && getNavigation().isDone()) return;
        Vec3 dir = m.lengthSqr() < 1e-5 ? Vec3.ZERO : m.normalize();
        AABB box = getBoundingBox().inflate(.2, 0, .2).expandTowards(dir.x * 1.2, .4, dir.z * 1.2);
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY + .5, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState s = level.getBlockState(p);
            if (!s.is(BlockTags.LEAVES) || ForestEdits.edited(p)) continue;
            if (ForestEdits.set(level, p.immutable(), Blocks.AIR.defaultBlockState(), 1800)) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + .5, p.getY() + .5, p.getZ() + .5, 6, .3, .3, .3, .05);
                if (n == 0) level.playSound(null, p, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.HOSTILE, 1F, .7F);
                if (++n >= 12) return;
            }
        }
    }

    /** Чи бачить гравець ента: у полі зору, не за туманом, і є пряма видимість. */
    static boolean watched(Player p, Entity e) {
        Vec3 eye = p.getEyePosition();
        Vec3 d = e.position().add(0, 1.6, 0).subtract(eye);
        double dist = d.length();
        if (dist > Deception.fogFor(p) + 6) return false;
        if (dist < 2.2) return true;
        if (d.scale(1 / dist).dot(p.getViewVector(1)) < .5) return false;
        return p.hasLineOfSight(e);
    }

    private void stalk(ServerLevel level) {
        Player p = prey == null ? null : level.getPlayerByUUID(prey);
        if (p == null || p.isSpectator() || distanceTo(p) > 56 || life > 3000) {
            if (p == null || !watched(p, this)) discard();
            return;
        }
        boolean looking = watched(p, this);
        if (looking) {
            unseen = 0;
            if (mode() != FROZEN) {
                setMode(FROZEN, 0);
                getNavigation().stop();
            }
            setDeltaMovement(0, getDeltaMovement().y, 0);
            double dist = distanceTo(p);
            // роздивився зблизька — вкорінюється й лишається деревом; здалеку — терпить довше
            if (++seen > (dist < 7 ? 70 : 260)) {
                Deception.play(level, position().add(0, 2, 0), ForestContent.creak, 1.6F, .55F);
                setMode(ROOT, 46);
            }
            return;
        }
        if (mode() == FROZEN) {
            if (++unseen < 5) return; // мить після того, як гравець відвернувся
            entityData.set(MODE, STALK);
        }
        double dist = distanceTo(p);
        if (dist > 3.4) {
            closeUnseen = 0;
            if (tickCount % 8 == 0) getNavigation().moveTo(p, dist > 14 ? 1.05 : .82);
            if (tickCount % 13 == 0 && getDeltaMovement().horizontalDistanceSqr() > 1e-4)
                Deception.play(level, position(), ForestContent.steps, 1.25F, .45F + random.nextFloat() * .08F);
        } else {
            getNavigation().stop();
            setYRot(LisovykEntity.facing(position(), p.position()));
            yBodyRot = yHeadRot = getYRot();
            // стоїть просто за спиною — скрипне, щоб гравець обернувся
            if (++closeUnseen == 60) Deception.play(level, position().add(0, 2.4, 0), ForestContent.creak, 1.8F, .62F);
            if (closeUnseen > 260) setMode(ROOT, 46);
        }
    }

    private void walk(ServerLevel level) {
        if (dest == null) {
            setMode(ROOT, 46);
            return;
        }
        double d = position().distanceTo(new Vec3(dest.x, getY(), dest.z));
        if (d < 1.3 || --timer <= 0) {
            getNavigation().stop();
            moveTo(dest.x, getY(), dest.z, getYRot(), 0);
            Deception.play(level, position().add(0, 2, 0), ForestContent.creak, 1.7F, .5F);
            setMode(ROOT, 46);
            return;
        }
        if (tickCount % 20 == 0 || getNavigation().isDone()) getNavigation().moveTo(dest.x, dest.y, dest.z, .7);
        if (tickCount % 17 == 0) Deception.play(level, position(), ForestContent.steps, 1.5F, .42F);
    }

    /** Кінець ROOT: перенесене дерево вростає назавжди, а переслідувач лишає тимчасове дерево на стежці. */
    private void plant(ServerLevel level) {
        BlockPos base = blockPosition();
        if (!level.getBlockState(base.below()).isFaceSturdy(level, base.below(), Direction.UP) && level.getBlockState(base.below()).canBeReplaced())
            base = base.below();
        // дерево вростає так, як стоїть зараз (тіло ента повертається чвертями — так само малюється й крона)
        int k = Math.floorMod(Math.round((quarter(yBodyRot) - restYaw) / 90F), 4);
        Rotation rot = k == 1 ? Rotation.CLOCKWISE_90 : k == 2 ? Rotation.CLOCKWISE_180 : k == 3 ? Rotation.COUNTERCLOCKWISE_90 : Rotation.NONE;
        ForestEntRoots.Sleeper sleeper = new ForestEntRoots.Sleeper();
        sleeper.base = base.immutable();
        sleeper.skin = skin();
        sleeper.dream = dreamPlan;
        sleeper.until = level.getGameTime() + 3600;
        if (!planAt.isEmpty()) {
            for (int i = 0; i < planAt.size(); i++) {
                BlockPos at = base.offset(planAt.get(i).rotate(rot));
                BlockState here = level.getBlockState(at);
                BlockState st = planState.get(i).rotate(rot);
                if (!(here.isAir() || here.canBeReplaced() || here.is(BlockTags.LEAVES))) continue;
                boolean placed;
                if (dreamPlan) {
                    // на цьому місці ліс уже щось міняв (обламане листя тощо) — спершу повернути, потім ставити
                    if (ForestEdits.edited(at)) ForestEdits.restoreNow(level, at);
                    placed = ForestEdits.set(level, at, st, 3600);
                } else placed = level.setBlock(at, st, 2);
                if (placed) {
                    sleeper.at.add(at.immutable());
                    sleeper.states.add(st);
                }
            }
        } else {
            BlockState log = ordinaryLog(skin());
            BlockState leaves = leavesOf(skin());
            int h = 5 + random.nextInt(2);
            for (int y = 0; y < h; y++) ForestEdits.set(level, base.above(y), log, 3600);
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                    for (int dy = h - 2; dy <= h + 1; dy++) {
                        int r = dy >= h ? 1 : 2;
                        if (Math.abs(dx) > r || Math.abs(dz) > r || Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                        BlockPos at = base.offset(dx, dy, dz);
                        if (level.getBlockState(at).isAir()) ForestEdits.set(level, at, leaves, 3600);
                    }
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), getX(), getY() + .2, getZ(),
                30, .9, .1, .9, .05);
        // дерево пам'ятає, що воно ент: рубонеш колоду — прокинеться знову
        if (sleeper.states.stream().filter(b -> b.is(BlockTags.LOGS)).count() >= 2) ForestEntRoots.get(level).add(sleeper);
        discard();
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel level) {
            LivingEntity by = source.getEntity() instanceof LivingEntity le && foe(le) ? le : null;
            if (source.is(DamageTypeTags.IS_EXPLOSION)) {
                // вибух ент витримує краще за звіра, але гнів шукає найближчого гравця
                amount *= .6F;
                if (by == null) {
                    Player p = level.getNearestPlayer(this, 16);
                    if (p != null && foe(p)) by = p;
                }
            }
            if (source.is(DamageTypeTags.IS_FIRE)) {
                amount *= 2;
                if (fear < 30) Deception.play(level, position().add(0, 2, 0), ForestContent.creak, 1.8F, .85F);
                fear = 80;
            }
            if (by != null && (mode() != HOSTILE || getTarget() == null)) {
                if (mode() != HOSTILE) {
                    setMode(HOSTILE, 0);
                    entityData.set(WAKE, 18);
                    Deception.play(level, position().add(0, 2, 0), ForestContent.growl, 1.6F, .55F);
                }
                setTarget(by);
                if (by instanceof Player) prey = by.getUUID();
                setPersistenceRequired();
            }
        }
        return super.hurt(source, amount);
    }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hit) {
        super.dropCustomDeathLoot(source, looting, hit);
        spawnAtLocation(new ItemStack(ordinaryLog(skin()).getBlock(), 2 + random.nextInt(3)));
        if (random.nextInt(3) == 0) spawnAtLocation(new ItemStack(ForestItems.resin));
    }

    @Override public boolean isPushable() { return mode() == HOSTILE || mode() == WALK; }
    @Override public boolean removeWhenFarAway(double distance) { return mode() == STALK || mode() == FROZEN; }
    @Override public boolean shouldBeSaved() { return mode() != STALK && mode() != FROZEN && super.shouldBeSaved(); }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WOOD_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SWEET_BERRY_BUSH_BREAK; }
    @Override protected SoundEvent getAmbientSound() { return mode() == HOSTILE ? SoundEvents.WOOD_STEP : null; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.ROOTED_DIRT_STEP, .9F, .55F);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ForestWood", skin());
        tag.putInt("ForestMode", mode());
        tag.putInt("ForestTimer", timer);
        if (dest != null) {
            tag.putDouble("DestX", dest.x);
            tag.putDouble("DestY", dest.y);
            tag.putDouble("DestZ", dest.z);
        }
        ListTag plan = new ListTag();
        for (int i = 0; i < planAt.size(); i++) {
            CompoundTag b = NbtUtils.writeBlockPos(planAt.get(i));
            b.put("S", NbtUtils.writeBlockState(planState.get(i)));
            plan.add(b);
        }
        tag.put("Plan", plan);
        tag.putInt("ForestRest", restYaw);
        tag.putBoolean("ForestDream", dreamPlan);
        if (prey != null) tag.putUUID("Prey", prey);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SKIN, Mth.clamp(tag.getInt("ForestWood"), 0, 3));
        entityData.set(MODE, Mth.clamp(tag.getInt("ForestMode"), 0, 5));
        timer = tag.getInt("ForestTimer");
        if (tag.contains("DestX")) dest = new Vec3(tag.getDouble("DestX"), tag.getDouble("DestY"), tag.getDouble("DestZ"));
        planAt.clear();
        planState.clear();
        for (Tag t : tag.getList("Plan", Tag.TAG_COMPOUND)) {
            CompoundTag b = (CompoundTag) t;
            planAt.add(NbtUtils.readBlockPos(b));
            planState.add(NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), b.getCompound("S")));
        }
        restYaw = tag.getInt("ForestRest");
        dreamPlan = tag.getBoolean("ForestDream");
        if (tag.hasUUID("Prey")) prey = tag.getUUID("Prey");
        if (!planAt.isEmpty()) syncPlan();
    }

    static BlockState ordinaryLog(int skin) {
        return (skin == BIRCH ? Blocks.BIRCH_LOG : skin == DARK_OAK ? Blocks.DARK_OAK_LOG : skin == SPRUCE ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG).defaultBlockState();
    }

    static BlockState leavesOf(int skin) {
        return (skin == BIRCH ? Blocks.BIRCH_LEAVES : skin == DARK_OAK ? Blocks.DARK_OAK_LEAVES : skin == SPRUCE ? Blocks.SPRUCE_LEAVES : Blocks.OAK_LEAVES)
                .defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    static int skinOf(BlockState log) {
        if (log.is(Blocks.OAK_LOG)) return OAK;
        if (log.is(Blocks.BIRCH_LOG)) return BIRCH;
        if (log.is(Blocks.DARK_OAK_LOG)) return DARK_OAK;
        if (log.is(Blocks.SPRUCE_LOG)) return SPRUCE;
        return -1;
    }

    // ================================================================ поява в лісі

    static void tick(ServerPlayer player, HiddenForests.Forest forest) {
        ServerLevel level = player.serverLevel();
        int zone = forest.zone(player.getX(), player.getZ());
        if (zone < HiddenForests.MIDDLE || player.isSpectator()) return;
        var data = ForestStory.data(player);
        long now = level.getGameTime();
        if (data.getLong(NEXT_STALK) == 0) data.putLong(NEXT_STALK, now + 2400 + player.getRandom().nextInt(2400));
        if (data.getLong(NEXT_WANDER) == 0) data.putLong(NEXT_WANDER, now + 1800 + player.getRandom().nextInt(2400));
        if (!level.getEntitiesOfClass(ForestEnt.class, player.getBoundingBox().inflate(48), e -> e.mode() != HOSTILE).isEmpty()) return;
        if (now > data.getLong(NEXT_STALK) && player.getDeltaMovement().horizontalDistanceSqr() > .002) {
            if (stalker(level, player)) data.putLong(NEXT_STALK, now + (zone >= HiddenForests.DEEP ? 5000 : 8000) + player.getRandom().nextInt(4000));
            else data.putLong(NEXT_STALK, now + 400);
            return;
        }
        if (now > data.getLong(NEXT_WANDER)) {
            if (wanderer(level, player)) data.putLong(NEXT_WANDER, now + 6000 + player.getRandom().nextInt(6000));
            else data.putLong(NEXT_WANDER, now + 600);
        }
    }

    /** Ент за спиною: з'являється позаду (бажано на стежці), невидимий, і рушає слідом. */
    static boolean stalker(ServerLevel level, ServerPlayer player) {
        Vec3 back = Deception.horizontalLook(player).reverse();
        Vec3 side = new Vec3(-back.z, 0, back.x);
        for (int k = 0; k < 10; k++) {
            Vec3 at = player.position().add(back.scale(15 + player.getRandom().nextInt(6))).add(side.scale(player.getRandom().nextInt(9) - 4));
            BlockPos ground = Apparitions.ground(level, at.x, at.z);
            if (ground == null) continue;
            BlockPos trail = Deception.trailNear(level, ground.below(), 3);
            if (trail != null) ground = trail.above();
            ForestEnt ent = ForestContent.ent.create(level);
            if (ent == null) return false;
            ent.moveTo(ground.getX() + .5, ground.getY(), ground.getZ() + .5, quarter(LisovykEntity.facing(Vec3.atBottomCenterOf(ground), player.position())), 0);
            if (!level.noCollision(ent) || watched(player, ent)) continue;
            ent.yBodyRot = ent.yHeadRot = ent.getYRot();
            ent.entityData.set(SKIN, nearbySkin(level, ground));
            ent.restYaw = (int) ent.getYRot();
            ent.growPlan(ent.skin(), 4 + player.getRandom().nextInt(2));
            ent.entityData.set(MODE, STALK);
            ent.prey = player.getUUID();
            return level.addFreshEntity(ent);
        }
        return false;
    }

    private static int nearbySkin(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-6, 0, -6), at.offset(6, 4, 6))) {
            int s = skinOf(level.getBlockState(p));
            if (s >= 0) return s;
        }
        return OAK;
    }

    /** Невелике дерево вдалині, на очах у гравця, підводиться й переходить на інше місце. */
    static boolean wanderer(ServerLevel level, ServerPlayer player) {
        Vec3 look = Deception.horizontalLook(player);
        for (int k = 0; k < 40; k++) {
            double a = Math.atan2(look.z, look.x) + (player.getRandom().nextDouble() - .5) * 1.2;
            double d = 14 + player.getRandom().nextDouble() * 12;
            int x = Mth.floor(player.getX() + Math.cos(a) * d), z = Mth.floor(player.getZ() + Math.sin(a) * d);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos top = Deception.surface(level, x, z);
            if (skinOf(level.getBlockState(top)) < 0) continue;
            BlockPos base = top;
            while (level.getBlockState(base.below()).is(BlockTags.LOGS) && top.getY() - base.getY() < 10) base = base.below();
            if (!level.getBlockState(base.below()).is(BlockTags.DIRT)) continue;
            int height = top.getY() - base.getY() + 1;
            if (height < 4 || height > 8) continue;
            if (Math.abs(base.getY() - player.getBlockY()) > 6) continue;
            List<BlockPos> blocks = treeBlocks(level, base);
            if (blocks == null) continue;
            // куди піти: убік від лінії погляду, 7–12 кроків
            Vec3 side = new Vec3(-look.z, 0, look.x).scale(player.getRandom().nextBoolean() ? 1 : -1);
            BlockPos to = null;
            for (int t = 0; t < 8 && to == null; t++) {
                Vec3 c = Vec3.atBottomCenterOf(base).add(side.scale(7 + player.getRandom().nextInt(6))).add(look.scale(player.getRandom().nextInt(7) - 3));
                BlockPos g = Apparitions.ground(level, c.x, c.z);
                if (g == null || !level.getBlockState(g.below()).is(BlockTags.DIRT) || Math.abs(g.getY() - base.getY()) > 3) continue;
                boolean free = true;
                for (int y = 0; y < height + 2 && free; y++) free = level.getBlockState(g.above(y)).canBeReplaced();
                if (free) to = g;
            }
            if (to == null) continue;
            ForestEnt ent = ForestContent.ent.create(level);
            if (ent == null) return false;
            int skin = skinOf(level.getBlockState(base));
            for (BlockPos b : blocks) {
                ent.planAt.add(b.subtract(base));
                ent.planState.add(level.getBlockState(b));
            }
            for (BlockPos b : blocks) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
            ent.moveTo(base.getX() + .5, base.getY(), base.getZ() + .5, quarter(LisovykEntity.facing(Vec3.atBottomCenterOf(base), Vec3.atBottomCenterOf(to))), 0);
            ent.yBodyRot = ent.yHeadRot = ent.getYRot();
            ent.entityData.set(SKIN, skin);
            ent.restYaw = (int) ent.getYRot();
            ent.syncPlan();
            ent.entityData.set(MODE, RISE);
            ent.timer = 54;
            ent.dest = Vec3.atBottomCenterOf(to);
            ent.prey = player.getUUID();
            ent.setPersistenceRequired();
            if (!level.addFreshEntity(ent)) {
                for (int i = 0; i < blocks.size(); i++) level.setBlock(blocks.get(i), ent.planState.get(i), 2);
                return false;
            }
            Deception.play(level, Vec3.atCenterOf(top), ForestContent.creak, 2F, .48F);
            level.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, top.getX() + .5, top.getY(), top.getZ() + .5, 30, 2, 1, 2, 0);
            return true;
        }
        return false;
    }

    /** Помста за вирубку: невелике дерево поруч висмикує коріння й іде на кривдника. */
    static boolean avenger(ServerLevel level, ServerPlayer player) {
        for (int k = 0; k < 40; k++) {
            double a = player.getRandom().nextDouble() * Math.PI * 2, d = 6 + player.getRandom().nextDouble() * 9;
            int x = Mth.floor(player.getX() + Math.cos(a) * d), z = Mth.floor(player.getZ() + Math.sin(a) * d);
            BlockPos top = Deception.surface(level, x, z);
            if (skinOf(level.getBlockState(top)) < 0) continue;
            BlockPos base = top;
            while (level.getBlockState(base.below()).is(BlockTags.LOGS) && top.getY() - base.getY() < 10) base = base.below();
            int height = top.getY() - base.getY() + 1;
            if (height < 4 || height > 9 || Math.abs(base.getY() - player.getBlockY()) > 5) continue;
            if (!level.getBlockState(base.below()).is(BlockTags.DIRT)) continue;
            List<BlockPos> blocks = treeBlocks(level, base);
            if (blocks == null) continue;
            ForestEnt ent = ForestContent.ent.create(level);
            if (ent == null) return false;
            for (BlockPos b : blocks) {
                ent.planAt.add(b.subtract(base));
                ent.planState.add(level.getBlockState(b));
            }
            ent.moveTo(base.getX() + .5, base.getY(), base.getZ() + .5, quarter(LisovykEntity.facing(Vec3.atBottomCenterOf(base), player.position())), 0);
            ent.yBodyRot = ent.yHeadRot = ent.getYRot();
            ent.entityData.set(SKIN, skinOf(level.getBlockState(base)));
            ent.restYaw = (int) ent.getYRot();
            ent.syncPlan();
            ent.entityData.set(MODE, HOSTILE);
            ent.entityData.set(WAKE, 30);
            ent.setTarget(player);
            ent.setPersistenceRequired();
            for (BlockPos b : blocks) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
            if (!level.addFreshEntity(ent)) {
                for (int i = 0; i < blocks.size(); i++) level.setBlock(blocks.get(i), ent.planState.get(i), 2);
                return false;
            }
            Deception.play(level, Vec3.atCenterOf(top), ForestContent.growl, 1.8F, .5F);
            Deception.play(level, Vec3.atCenterOf(base), SoundEvents.ROOTED_DIRT_BREAK, 1.6F, .5F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), base.getX() + .5, base.getY() + .2,
                    base.getZ() + .5, 40, 1, .2, 1, .1);
            return true;
        }
        return false;
    }

    /** Стовбур і власна крона невеликого дерева; null — якщо воно велике, переплетене з іншими або змінене лісом. */
    private static List<BlockPos> treeBlocks(ServerLevel level, BlockPos base) {
        Set<BlockPos> logs = new LinkedHashSet<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        q.add(base);
        logs.add(base);
        while (!q.isEmpty()) {
            BlockPos p = q.poll();
            for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) {
                if (n.getY() < base.getY() || logs.contains(n) || !level.getBlockState(n).is(BlockTags.LOGS)) continue;
                if (logs.size() > 14) return null;
                logs.add(n.immutable());
                q.add(n.immutable());
            }
        }
        List<BlockPos> out = new ArrayList<>(logs);
        for (BlockPos log : logs) {
            if (ForestEdits.edited(log)) return null;
            for (BlockPos n : BlockPos.betweenClosed(log.offset(-3, -1, -3), log.offset(3, 3, 3))) {
                BlockState s = level.getBlockState(n);
                if (!s.is(BlockTags.LEAVES) || s.getValue(LeavesBlock.PERSISTENT) || out.contains(n) || ForestEdits.edited(n)) continue;
                if (s.getValue(LeavesBlock.DISTANCE) > 3 || n.getY() < base.getY() + 2) continue;
                out.add(n.immutable());
                if (out.size() > 160) return null;
            }
        }
        return out;
    }

    // ================================================================ старе: стовбур-приманка, що прокидається від сокири

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void cutDisguise(BlockEvent.BreakEvent event) {
        BlockState state = event.getState();
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getPlayer() instanceof ServerPlayer player)
                || player.isCreative() || !state.is(ForestItems.entTrunk)) return;

        BlockPos cut = event.getPos();
        int skin = state.getValue(WOOD);
        Set<BlockPos> trunk = new LinkedHashSet<>();
        ArrayDeque<BlockPos> search = new ArrayDeque<>();
        trunk.add(cut);
        search.add(cut);
        BlockPos root = cut;
        while (!search.isEmpty() && trunk.size() < 48) {
            BlockPos segment = search.removeFirst();
            if (segment.getY() < root.getY()) root = segment;
            for (Direction direction : Direction.values()) {
                BlockPos next = segment.relative(direction);
                if (!level.isLoaded(next) || !next.closerThan(cut, 14)) continue;
                BlockState candidate = level.getBlockState(next);
                if (candidate.is(ForestItems.entTrunk) && candidate.getValue(WOOD) == skin && trunk.add(next))
                    search.addLast(next);
            }
        }

        if (trunk.size() < 3) return;
        // ент встає тим самим деревом, що стояло: справжні колоди й крона (як звичайні блоки — щоб після вростання не лишилось приманки)
        List<BlockPos> crown = new ArrayList<>();
        for (BlockPos part : BlockPos.betweenClosed(root.offset(-5, 2, -5), root.offset(5, 12, 5))) {
            if (!level.isLoaded(part)) continue;
            BlockState leaves = level.getBlockState(part);
            if (leaves.is(ForestItems.entCrown) && leaves.getValue(WOOD) == skin
                    && trunk.stream().anyMatch(wood -> wood.distManhattan(part) <= 5))
                crown.add(part.immutable());
        }
        ForestEnt ent = ForestContent.ent.create(level);
        if (ent == null) return;
        Vec3 position = Vec3.atBottomCenterOf(root);
        float yaw = quarter(LisovykEntity.facing(position, player.position()));
        ent.moveTo(position.x, position.y, position.z, yaw, 0);
        ent.yBodyRot = ent.yHeadRot = yaw;
        ent.entityData.set(SKIN, skin);
        ent.restYaw = (int) yaw;
        for (BlockPos wood : trunk) {
            BlockState st = level.getBlockState(wood);
            BlockState log = ordinaryLog(skin);
            if (st.hasProperty(BlockStateProperties.AXIS)) log = log.setValue(BlockStateProperties.AXIS, st.getValue(BlockStateProperties.AXIS));
            ent.planAt.add(wood.subtract(root));
            ent.planState.add(log);
        }
        for (BlockPos part : crown) {
            ent.planAt.add(part.subtract(root));
            ent.planState.add(leavesOf(skin));
        }
        ent.syncPlan();
        ent.entityData.set(WAKE, 30);
        ent.setTarget(player);
        ent.prey = player.getUUID();
        ent.setPersistenceRequired();
        if (!level.addFreshEntity(ent)) return;

        event.setCanceled(true);
        for (BlockPos wood : trunk) level.setBlock(wood, Blocks.AIR.defaultBlockState(), 2 | 16);
        for (BlockPos part : crown) level.setBlock(part, Blocks.AIR.defaultBlockState(), 2 | 16);
        angerForest(level, player, root);
        Deception.play(level, position.add(0, 1.5, 0), ForestContent.creak, 1.9F, .53F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ordinaryLog(skin)), position.x,
                position.y + 1.1, position.z, 48, .65, .8, .65, .15);
    }

    private static void angerForest(ServerLevel level, ServerPlayer player, BlockPos at) {
        HiddenForests.Forest forest = Deception.forestAt(level, at);
        ForestStory.onLog(player, forest);
        if (forest != null) {
            ForestMemory memory = ForestMemory.get(level.getServer());
            memory.of(player.getUUID(), forest.key).logs++;
            memory.hostility(player.getUUID(), forest.key, 5);
        }
    }

    // ================================================================ дерево, що вже було ентом

    /** Рубонув колоду дерева, яким колись вріс ент, — воно прокидається (а сусідні сплячі іноді теж). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void cutSleeper(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level) || !(event.getPlayer() instanceof ServerPlayer player)
                || player.isCreative() || player.isSpectator() || !event.getState().is(BlockTags.LOGS)) return;
        ForestEntRoots roots = ForestEntRoots.get(level);
        ForestEntRoots.Sleeper s = roots.find(level, event.getPos());
        if (s == null) return;
        ForestEnt ent = awaken(level, roots, s, player, 40);
        if (ent == null) return;
        event.setCanceled(true);
        angerForest(level, player, s.base);
        // ліс прокидається: часом відгукується ще одне спляче дерево поблизу
        if (level.random.nextFloat() < .35F)
            for (ForestEntRoots.Sleeper other : roots.near(level, s.base, 14))
                if (awaken(level, roots, other, player, 60) != null) break;
    }

    /**
     * Спляче дерево встає ентом. Запис знімається першим — тож з одного дерева двох ентів не буде; беруться лише ті блоки,
     * що досі стоять на місці (зрубане раніше лишається зрубаним).
     */
    static ForestEnt awaken(ServerLevel level, ForestEntRoots roots, ForestEntRoots.Sleeper s, LivingEntity target, int wake) {
        roots.remove(s);
        if (!level.isLoaded(s.base)) return null;
        List<BlockPos> live = new ArrayList<>();
        List<BlockState> states = new ArrayList<>();
        int logs = 0;
        for (int i = 0; i < s.at.size(); i++) {
            BlockPos p = s.at.get(i);
            BlockState now = level.getBlockState(p);
            if (now.getBlock() != s.states.get(i).getBlock()) continue;
            live.add(p);
            states.add(now);
            if (now.is(BlockTags.LOGS)) logs++;
        }
        if (logs < 2) return null;
        ForestEnt ent = ForestContent.ent.create(level);
        if (ent == null) return null;
        Vec3 base = Vec3.atBottomCenterOf(s.base);
        float yaw = target != null ? quarter(LisovykEntity.facing(base, target.position())) : level.random.nextInt(4) * 90F;
        ent.moveTo(base.x, base.y, base.z, yaw, 0);
        ent.yBodyRot = ent.yHeadRot = yaw;
        ent.restYaw = (int) yaw;
        ent.entityData.set(SKIN, Mth.clamp(s.skin, 0, 3));
        for (int i = 0; i < live.size(); i++) {
            ent.planAt.add(live.get(i).subtract(s.base));
            ent.planState.add(states.get(i));
        }
        ent.dreamPlan = s.dream;
        ent.syncPlan();
        ent.entityData.set(MODE, HOSTILE);
        ent.entityData.set(WAKE, wake);
        if (target != null) {
            ent.setTarget(target);
            if (target instanceof Player) ent.prey = target.getUUID();
        }
        ent.setPersistenceRequired();
        for (BlockPos p : live) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        if (!level.addFreshEntity(ent)) {
            for (int i = 0; i < live.size(); i++) level.setBlock(live.get(i), states.get(i), 2);
            roots.add(s);
            return null;
        }
        Deception.play(level, base.add(0, 2, 0), ForestContent.creak, 2F, .5F);
        Deception.play(level, base, SoundEvents.ROOTED_DIRT_BREAK, 1.6F, .5F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), base.x, base.y + .2, base.z,
                40, 1, .2, 1, .1);
        return ent;
    }

    static final class Trunk extends RotatedPillarBlock {
        Trunk() {
            super(Properties.copy(Blocks.OAK_LOG));
            registerDefaultState(defaultBlockState().setValue(WOOD, 0));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(WOOD);
        }
    }

    static final class Crown extends LeavesBlock {
        Crown() {
            super(Properties.copy(Blocks.OAK_LEAVES));
            registerDefaultState(defaultBlockState().setValue(WOOD, 0).setValue(PERSISTENT, true));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(WOOD);
        }
    }
}
