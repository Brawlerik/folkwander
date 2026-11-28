package net.mcreator.mythologyolenchik.forest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Лісовий страж — не дерево, що ожило (то {@link ForestEnt}), а істота, що береже свою ділянку лісу. Нейтральний і
 * мовчазний: говорить лише жестами. П'ять сторін:
 * <ol>
 * <li>Обхід: ходить своєю ділянкою, а коли довго стоїть — руки-гілки здіймаються, і його не відрізнити від дерева.</li>
 * <li>Драбина гніву на вирубку: застерігає долонею → тупає (коріння під ногами) → відштовхує → б'ється.</li>
 * <li>Догляд: схиляється над паростками й травою — паросток підростає, з трави тимчасово проростають квіти й папороть.</li>
 * <li>Дари й шана: паросток, кістне борошно, ягоди, мед, стільник. Кивне, пробачить провину, ваш паросток посадить сам;
 * шанованому гостю вклоняється і пробачає більше. Але не супутник: за гравцем не ходить.</li>
 * <li>Бій із рисами породи: дуб б'є важко й обома руками, береза швидка й ухильна, темний дуб кличе коріння,
 * ялина колюча (живиця сповільнює, а хто б'є — коле руки). Поруч із лісовиком стихає і вклоняється.</li>
 * </ol>
 * Переможений не вмирає, як звір: падає колодою, а з голови колоди проростає паросток.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestGuardian extends PathfinderMob {
    public static final int OAK = 0, BIRCH = 1, DARK_OAK = 2, SPRUCE = 3;
    public static final int WARN = 1, STAMP = 2, PUSH = 3, NOD = 4, BOW = 5, TEND = 6, POINT = 7, STRIKE = 8, SLAM = 9, SUMMON = 10;
    private static final int[] LEN = {1, 34, 26, 20, 32, 40, 64, 30, 16, 24, 30};
    private static final EntityDataAccessor<Integer> SKIN = SynchedEntityData.defineId(ForestGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GEST = SynchedEntityData.defineId(ForestGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ANGRY = SynchedEntityData.defineId(ForestGuardian.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> REST = SynchedEntityData.defineId(ForestGuardian.class, EntityDataSerializers.BOOLEAN);
    private static final String NEXT_GUARD = "ForestGuardianAt";
    static final int TERRITORY = 20, LEASH = 26;

    private BlockPos home;
    private final Map<UUID, Integer> grief = new HashMap<>(), rep = new HashMap<>();
    private final Map<UUID, Long> greeted = new HashMap<>();
    private UUID anger, focus;
    /** Жест, що чекає, поки страж дійде до гравця (тупіт / поштовх). */
    private int pending, pendingTimer;
    private int gesture, gTick, gSeq, cooldown, idle, roamTimer, tendTimer, calmTimer, summonTimer;
    private BlockPos tendAt;
    private ItemStack sapling = ItemStack.EMPTY;
    private boolean roused;

    // клієнт
    public float tree, treeO, eyes, eyesO;
    private int seenGest, gStart;

    public ForestGuardian(EntityType<? extends ForestGuardian> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0F);
        setPathfindingMalus(BlockPathTypes.LEAVES, 4F);
        tendTimer = 200 + random.nextInt(400);
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 70).add(Attributes.MOVEMENT_SPEED, .25)
                .add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, .85)
                .add(Attributes.FOLLOW_RANGE, 28);
    }

    /** Порода визначає силу: дуб міцний, береза прудка, темний дуб важкий, ялина посередині. */
    private void applySpecies() {
        int s = skin();
        double hp = s == OAK ? 90 : s == BIRCH ? 56 : s == DARK_OAK ? 84 : 70;
        double speed = s == BIRCH ? .31 : s == DARK_OAK ? .22 : .25;
        double armor = s == OAK ? 9 : s == BIRCH ? 3 : s == DARK_OAK ? 7 : 6;
        boolean full = getHealth() >= getMaxHealth() - .01F;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
        getAttribute(Attributes.ARMOR).setBaseValue(armor);
        if (full) setHealth((float) hp);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SKIN, 0);
        entityData.define(GEST, 0);
        entityData.define(ANGRY, false);
        entityData.define(REST, true);
    }

    public int skin() { return entityData.get(SKIN); }
    public boolean isAngry() { return entityData.get(ANGRY); }

    public int gestureKind() {
        int k = seenGest & 15;
        return k > 0 && k < LEN.length && tickCount - gStart <= LEN[k] ? k : 0;
    }

    public float gestureProgress(float pt) {
        int k = gestureKind();
        return k == 0 ? 0 : Mth.clamp((tickCount - gStart + pt) / LEN[k], 0, 1);
    }

    // ================================================================ кадр

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        treeO = tree;
        eyesO = eyes;
        int a = entityData.get(GEST);
        if (a != seenGest) {
            seenGest = a;
            gStart = tickCount;
        }
        float tt = entityData.get(REST) ? 1 : 0;
        tree += Mth.clamp(tt - tree, -.12F, .02F);
        float et = isAngry() ? 1 : entityData.get(REST) ? .15F : .6F;
        eyes += Mth.clamp(et - eyes, -.05F, .08F);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || isDeadOrDying()) return;
        if (home == null) home = blockPosition();
        if (tickCount % 1200 == 0) grief.replaceAll((k, v) -> Math.max(0, v - 1));
        if (cooldown > 0) cooldown--;
        if (calmTimer > 0) calmTimer--;
        if (gesture != 0) {
            runGesture(level);
            return;
        }
        if (tickCount % 20 == 0) lisovykNear(level);
        if (anger != null) {
            fight(level);
            return;
        }
        if (pending != 0) {
            approach(level);
            return;
        }
        LivingEntity near = level.getNearestPlayer(this, 10);
        boolean stir = near != null && !(near instanceof Player p && p.isSpectator());
        if (stir && !roused) {
            roused = true;
            Deception.play(level, position().add(0, 3, 0), ForestContent.creak, 1.2F, .55F);
        } else if (!stir) roused = false;
        if (stir && tickCount % 10 == 0) greet(level, (Player) near);
        if (tendAt != null || --tendTimer <= 0) {
            tend(level);
            return;
        }
        patrol(level, stir);
    }

    private void setGesture(int kind) {
        gesture = kind;
        gTick = 0;
        gSeq = (gSeq + 1) & 15;
        entityData.set(GEST, kind | gSeq << 4);
        entityData.set(REST, false);
        idle = 0;
        getNavigation().stop();
    }

    private Player focusPlayer(ServerLevel level) {
        return focus == null ? null : level.getPlayerByUUID(focus);
    }

    private void face(Vec3 at, float step) {
        float want = LisovykEntity.facing(position(), at);
        setYRot(Mth.approachDegrees(getYRot(), want, step));
        yBodyRot = yHeadRot = getYRot();
    }

    // ================================================================ жести

    private void runGesture(ServerLevel level) {
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        Player p = focusPlayer(level);
        LivingEntity foe = anger == null ? null : level.getPlayerByUUID(anger);
        Vec3 look = foe != null ? foe.position() : p != null ? p.position() : tendAt != null ? Vec3.atCenterOf(tendAt) : null;
        if (look != null) {
            face(look, 8);
            getLookControl().setLookAt(look.x, look.y + 1.5, look.z);
        }
        gTick++;
        switch (gesture) {
            case WARN -> { if (gTick == 4) Deception.play(level, position().add(0, 3, 0), ForestContent.creak, 1.4F, .6F); }
            case STAMP -> { if (gTick == 13) stampHit(level, p); }
            case PUSH -> { if (gTick == 9) pushHit(level, p); }
            case NOD -> { if (gTick == 6) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 3.2, getZ(), 8, .6, .4, .6, 0); }
            case TEND -> tendTick(level);
            case STRIKE -> { if (gTick == 9) strikeHit(level, foe); }
            case SLAM -> { if (gTick == 13) slamHit(level); }
            case SUMMON -> { if (gTick == 14) summonHit(level, foe); }
            default -> {}
        }
        if (gTick >= LEN[gesture]) {
            int done = gesture;
            gesture = 0;
            entityData.set(GEST, gSeq << 4);
            if (done == TEND) {
                tendAt = null;
                tendTimer = 500 + random.nextInt(700);
            }
        }
    }

    private void stampHit(ServerLevel level, Player p) {
        BlockState under = level.getBlockState(blockPosition().below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under.isAir() ? Blocks.ROOTED_DIRT.defaultBlockState() : under),
                getX(), getY() + .1, getZ(), 50, 1.2, .1, 1.2, .2);
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 2F, .45F);
        playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .8F, .4F);
        if (p == null || distanceTo(p) > 8) return;
        // тимчасове коріння-перешкоди довкола ніг гравця (ліс прибере сам)
        BlockPos f = p.blockPosition();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos at = f.relative(d);
            if (level.getBlockState(at).canBeReplaced() && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP))
                ForestEdits.set(level, at, Blocks.MANGROVE_ROOTS.defaultBlockState(), 160);
        }
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
    }

    private void pushHit(ServerLevel level, Player p) {
        playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1F, .5F);
        if (p == null || distanceTo(p) > 4.5) return;
        Vec3 away = p.position().subtract(position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : away.normalize();
        p.knockback(1.9, -away.x, -away.z);
        p.push(0, .35, 0);
        p.hurtMarked = true;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, leaves()), p.getX(), p.getY() + 1.2, p.getZ(), 16, .4, .4, .4, .1);
    }

    private boolean foe(LivingEntity e) {
        return e != null && e.isAlive() && !(e instanceof ForestGuardian) && !(e instanceof ForestEnt) && !(e instanceof LisovykEntity)
                && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    private void strikeHit(ServerLevel level, LivingEntity foe) {
        playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1.1F, .65F);
        if (!foe(foe) || distanceTo(foe) > 4.2) return;
        float dmg = skin() == BIRCH ? 5 : skin() == SPRUCE ? 6 : 7;
        if (foe.hurt(damageSources().mobAttack(this), dmg)) {
            float r = getYRot() * Mth.DEG_TO_RAD;
            foe.knockback(skin() == BIRCH ? .6 : 1, Mth.sin(r), -Mth.cos(r));
            if (skin() == SPRUCE) {
                // живиця з глиці липне — сповільнює
                foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1));
                level.sendParticles(ParticleTypes.DRIPPING_HONEY, foe.getX(), foe.getY() + 1, foe.getZ(), 8, .3, .5, .3, 0);
            }
        }
    }

    private void slamHit(ServerLevel level) {
        float r = getYRot() * Mth.DEG_TO_RAD;
        Vec3 c = position().add(-Mth.sin(r) * 1.6, 0, Mth.cos(r) * 1.6);
        BlockState ground = level.getBlockState(BlockPos.containing(c.x, getY() - .5, c.z));
        if (ground.isAir()) ground = Blocks.ROOTED_DIRT.defaultBlockState();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, getY() + .1, c.z, 70, 1.4, .1, 1.4, .25);
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 2F, .4F);
        playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1.3F, .4F);
        float dmg = skin() == OAK ? 11 : 9;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(3.4, 1.5, 3.4).expandTowards(0, 1, 0), this::foe)) {
            if (e.hurt(damageSources().mobAttack(this), dmg)) {
                Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1e-4 ? Vec3.ZERO : away.normalize().scale(.8);
                e.push(away.x, .55, away.z);
                e.hurtMarked = true;
            }
        }
    }

    /** Темний дуб: пальці в землю — під ворогом вистрілює коріння. */
    private void summonHit(ServerLevel level, LivingEntity foe) {
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 2F, .35F);
        if (!foe(foe) || distanceTo(foe) > 16) return;
        if (foe instanceof ServerPlayer sp) ForestRoots.grip(sp, 60, 2, position());
        else foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 4));
        for (int i = 0; i < 3; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            BlockPos g = BlockPos.containing(foe.getX() + Math.cos(a) * 2.2, foe.getY() - .5, foe.getZ() + Math.sin(a) * 2.2);
            if (level.getBlockState(g).isFaceSturdy(level, g, Direction.UP) && level.getBlockState(g.above()).canBeReplaced())
                ForestRoots.lash(level, g, 2, 140);
        }
    }

    // ================================================================ обхід, шана, догляд

    private void patrol(ServerLevel level, boolean stir) {
        double fromHome = Math.sqrt(blockPosition().distSqr(home));
        if (fromHome > TERRITORY) {
            if (tickCount % 20 == 0 || getNavigation().isDone())
                getNavigation().moveTo(home.getX() + .5, home.getY(), home.getZ() + .5, .9);
            entityData.set(REST, false);
            return;
        }
        if (getNavigation().isDone()) {
            idle++;
            // постояв — і руки поволі пішли в крону; поруч гравець — розплющує очі, але з місця не рушає
            entityData.set(REST, idle > (stir ? 400 : 120));
            if (--roamTimer <= 0 && !stir) {
                roamTimer = 300 + random.nextInt(500);
                for (int k = 0; k < 10; k++) {
                    double a = random.nextDouble() * Math.PI * 2, d = 4 + random.nextDouble() * (TERRITORY - 6);
                    BlockPos g = Apparitions.ground(level, home.getX() + .5 + Math.cos(a) * d, home.getZ() + .5 + Math.sin(a) * d);
                    if (g == null || Math.abs(g.getY() - home.getY()) > 6) continue;
                    getNavigation().moveTo(g.getX() + .5, g.getY(), g.getZ() + .5, .55);
                    idle = 0;
                    entityData.set(REST, false);
                    break;
                }
            }
        } else {
            entityData.set(REST, false);
            if (tickCount % 19 == 0) Deception.play(level, position(), ForestContent.steps, 1.1F, .42F + random.nextFloat() * .06F);
        }
    }

    /** Шанованому гостю — кивок або уклін, раз на кілька хвилин. */
    private void greet(ServerLevel level, Player p) {
        int r = rep.getOrDefault(p.getUUID(), 0);
        if (r < 3 || distanceTo(p) > 7 || !hasLineOfSight(p)) return;
        long now = level.getGameTime();
        if (now - greeted.getOrDefault(p.getUUID(), -99999L) < 6000) return;
        greeted.put(p.getUUID(), now);
        focus = p.getUUID();
        setGesture(r >= 6 ? BOW : NOD);
    }

    /** Знайти, кого доглянути: паросток (свій чи ваш подарований), а ні — траву, з якої проросте квітка. */
    private void tend(ServerLevel level) {
        if (tendAt == null) {
            tendTimer = 400 + random.nextInt(600);
            BlockPos found = null;
            if (!sapling.isEmpty()) {
                for (int k = 0; k < 20 && found == null; k++) {
                    BlockPos g = Apparitions.ground(level, home.getX() + .5 + random.nextInt(15) - 7, home.getZ() + .5 + random.nextInt(15) - 7);
                    if (g != null && level.getBlockState(g).isAir() && level.getBlockState(g.below()).is(BlockTags.DIRT)) found = g;
                }
            }
            for (int k = 0; k < 24 && found == null; k++) {
                BlockPos c = home.offset(random.nextInt(17) - 8, 0, random.nextInt(17) - 8);
                BlockPos g = Apparitions.ground(level, c.getX() + .5, c.getZ() + .5);
                if (g == null) continue;
                BlockState at = level.getBlockState(g);
                if (at.is(BlockTags.SAPLINGS) || at.isAir() && level.getBlockState(g.below()).is(Blocks.GRASS_BLOCK)) found = g;
            }
            if (found == null) return;
            tendAt = found;
        }
        double d = position().distanceTo(Vec3.atBottomCenterOf(tendAt));
        if (d > 2.2) {
            if (tickCount % 20 == 0 || getNavigation().isDone()) getNavigation().moveTo(tendAt.getX() + .5, tendAt.getY(), tendAt.getZ() + .5, .6);
            entityData.set(REST, false);
            if (getNavigation().isDone() && tickCount % 20 == 0 && d > 4) tendAt = null;
            return;
        }
        focus = null;
        setGesture(TEND);
    }

    private void tendTick(ServerLevel level) {
        if (tendAt == null) return;
        if (gTick % 8 == 0)
            level.sendParticles(ParticleTypes.COMPOSTER, tendAt.getX() + .5, tendAt.getY() + .3, tendAt.getZ() + .5, 4, .3, .2, .3, 0);
        if (gTick != 34) return;
        BlockState at = level.getBlockState(tendAt);
        if (!sapling.isEmpty() && at.isAir() && sapling.getItem() instanceof BlockItem bi) {
            // садить подарований паросток — назавжди
            BlockState st = bi.getBlock().defaultBlockState();
            if (st.canSurvive(level, tendAt)) {
                level.setBlock(tendAt, st, 3);
                sapling.shrink(1);
                level.playSound(null, tendAt, SoundEvents.GRASS_PLACE, net.minecraft.sounds.SoundSource.NEUTRAL, 1, .8F);
            }
        } else if (at.is(BlockTags.SAPLINGS) && at.getBlock() instanceof BonemealableBlock b) {
            if (b.isValidBonemealTarget(level, tendAt, at, false)) b.performBonemeal(level, random, tendAt, at);
        } else if (at.isAir()) {
            // з-під пальців тимчасово проростає квітка або папороть (ліс прибере, коли ніхто не дивиться)
            Block[] bloom = {Blocks.FERN, Blocks.LILY_OF_THE_VALLEY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.FERN, Blocks.ALLIUM};
            BlockState st = bloom[random.nextInt(bloom.length)].defaultBlockState();
            if (st.canSurvive(level, tendAt)) ForestEdits.set(level, tendAt, st, 6000);
        }
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, tendAt.getX() + .5, tendAt.getY() + .5, tendAt.getZ() + .5, 10, .4, .3, .4, 0);
    }

    /** Лісовик поруч: страж стихає й вклоняється господареві. */
    private void lisovykNear(ServerLevel level) {
        var lis = level.getEntitiesOfClass(LisovykEntity.class, getBoundingBox().inflate(12));
        if (lis.isEmpty()) return;
        if (anger != null) {
            anger = null;
            entityData.set(ANGRY, false);
            Deception.play(level, position().add(0, 3, 0), ForestContent.hush, 1.2F, .8F);
        }
        if (calmTimer == 0) {
            calmTimer = 2400;
            focus = null;
            face(lis.get(0).position(), 180);
            setGesture(BOW);
        }
    }

    // ================================================================ драбина гніву

    /** Хтось рубає ліс на ділянці стража. */
    void grieve(ServerPlayer player, boolean log) {
        if (player.isCreative() || player.isSpectator() || isDeadOrDying()) return;
        ServerLevel level = player.serverLevel();
        UUID id = player.getUUID();
        if (anger != null && anger.equals(id)) return;
        int r = rep.getOrDefault(id, 0);
        int g = grief.getOrDefault(id, 0) + (log ? 2 : 1);
        // пам'ять лісу: кого ліс уже ненавидить — тому й тут менше терпіння
        HiddenForests.Forest forest = Deception.forestAt(level, blockPosition());
        if (forest != null && ForestMemory.get(level.getServer()).of(id, forest.key).hostility > 30) g++;
        grief.put(id, g);
        int stage = (g - (r >= 5 ? 4 : r >= 2 ? 2 : 0)) / 2;
        if (stage <= 0) return;
        focus = id;
        entityData.set(REST, false);
        idle = 0;
        if (stage == 1) {
            if (gesture == 0) setGesture(WARN);
            player.displayClientMessage(Component.translatable("forest.mythology_olenchik.guardian.warn"), true);
        } else if (stage == 2) {
            pending = STAMP;
            pendingTimer = 200;
            player.displayClientMessage(Component.translatable("forest.mythology_olenchik.guardian.stamp"), true);
        } else if (stage == 3) {
            pending = PUSH;
            pendingTimer = 200;
            player.displayClientMessage(Component.translatable("forest.mythology_olenchik.guardian.push"), true);
        } else enrage(level, player);
    }

    private void approach(ServerLevel level) {
        Player p = focusPlayer(level);
        if (p == null || --pendingTimer <= 0 || distanceTo(p) > 30) {
            pending = 0;
            return;
        }
        getLookControl().setLookAt(p);
        double reach = pending == STAMP ? 6 : 3.2;
        if (distanceTo(p) > reach) {
            if (tickCount % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(p, 1.05);
            if (tickCount % 15 == 0) Deception.play(level, position(), ForestContent.steps, 1.3F, .45F);
            return;
        }
        int g = pending;
        pending = 0;
        setGesture(g);
    }

    private void enrage(ServerLevel level, Player p) {
        if (anger == null) {
            Deception.play(level, position().add(0, 3, 0), ForestContent.growl, 1.8F, .45F);
            p.displayClientMessage(Component.translatable("forest.mythology_olenchik.guardian.anger"), true);
            HiddenForests.Forest forest = Deception.forestAt(level, blockPosition());
            if (forest != null) ForestMemory.get(level.getServer()).hostility(p.getUUID(), forest.key, 3);
            // на гнів стража прокидаються сплячі енти поблизу
            ForestEntRoots roots = ForestEntRoots.get(level);
            for (ForestEntRoots.Sleeper s : roots.near(level, blockPosition(), 16))
                if (ForestEnt.awaken(level, roots, s, p, 50) != null) break;
        }
        anger = p.getUUID();
        pending = 0;
        entityData.set(ANGRY, true);
        entityData.set(REST, false);
        setPersistenceRequired();
    }

    private void calmDown(ServerLevel level, boolean point) {
        anger = null;
        entityData.set(ANGRY, false);
        if (point) setGesture(POINT);
    }

    private void fight(ServerLevel level) {
        Player p = level.getPlayerByUUID(anger);
        if (!foe(p) || distanceTo(p) > 40) {
            calmDown(level, false);
            return;
        }
        // далеко від своєї ділянки не женеться: зупиняється й показує рукою — геть
        if (Math.sqrt(p.blockPosition().distSqr(home)) > LEASH) {
            calmDown(level, true);
            grief.put(p.getUUID(), 4);
            return;
        }
        getLookControl().setLookAt(p, 30, 30);
        double d = distanceTo(p);
        if (cooldown == 0 && hasLineOfSight(p)) {
            int s = skin();
            if (s == DARK_OAK && d > 4 && d < 13 && summonTimer <= 0) {
                summonTimer = 140;
                setGesture(SUMMON);
            } else if (d < 3.3 && (s == OAK || s == DARK_OAK) && random.nextInt(2) == 0) setGesture(SLAM);
            else if (d < 3.7) setGesture(STRIKE);
            if (gesture != 0) {
                focus = p.getUUID();
                cooldown = gesture == SUMMON ? 40 : gesture == SLAM ? 34 : s == BIRCH ? 10 : 18;
                return;
            }
        }
        if (summonTimer > 0) summonTimer--;
        if (d > 2.8) {
            if (tickCount % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(p, skin() == BIRCH ? 1.2 : 1);
            if (tickCount % 15 == 0) Deception.play(level, position(), ForestContent.steps, 1.3F, .45F);
        } else getNavigation().stop();
    }

    // ================================================================ дари

    private static boolean gift(ItemStack s) {
        return s.is(ItemTags.SAPLINGS) || s.is(Items.BONE_MEAL) || s.is(Items.SWEET_BERRIES) || s.is(Items.GLOW_BERRIES)
                || s.is(Items.HONEYCOMB) || s.is(Items.HONEY_BOTTLE) || s.is(ForestItems.wildHoney) || s.is(Items.MOSS_BLOCK);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!gift(held)) return super.mobInteract(player, hand);
        if (!(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (gesture != 0 || anger != null && isAngry() && hurtTime > 0) return InteractionResult.CONSUME;
        UUID id = player.getUUID();
        int r = rep.getOrDefault(id, 0);
        if (held.is(ItemTags.SAPLINGS)) {
            if (sapling.isEmpty()) sapling = held.copyWithCount(1);
            else if (sapling.is(held.getItem()) && sapling.getCount() < 4) sapling.grow(1);
            tendTimer = 60;
        }
        if (!player.getAbilities().instabuild) held.shrink(1);
        rep.put(id, Math.min(10, r + 1));
        grief.put(id, Math.max(0, grief.getOrDefault(id, 0) - 3));
        if (anger != null && anger.equals(id)) calmDown(level, false);
        HiddenForests.Forest forest = Deception.forestAt(level, blockPosition());
        if (forest != null) ForestMemory.get(level.getServer()).favor(id, forest.key, 2);
        focus = id;
        setGesture(r + 1 >= 6 ? BOW : NOD);
        player.displayClientMessage(Component.translatable("forest.mythology_olenchik.guardian.gift"), true);
        level.playSound(null, blockPosition(), SoundEvents.AZALEA_LEAVES_PLACE, net.minecraft.sounds.SoundSource.NEUTRAL, 1, .7F);
        return InteractionResult.CONSUME;
    }

    // ================================================================ удари по стражу

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel level) {
            if (source.is(DamageTypeTags.IS_FIRE)) amount *= 1.6F;
            if (source.is(DamageTypeTags.IS_EXPLOSION)) amount *= .6F;
            if (source.getEntity() instanceof Player p && foe(p)) {
                enrage(level, p);
                // ялина колюча: хто б'є зблизька — колеться
                if (skin() == SPRUCE && source.getDirectEntity() == p) p.hurt(damageSources().thorns(this), 2);
            }
            // береза ухиляється: після удару відскакує вбік
            if (skin() == BIRCH && source.getEntity() != null && random.nextInt(3) == 0) {
                Vec3 away = position().subtract(source.getEntity().position()).multiply(1, 0, 1);
                if (away.lengthSqr() > 1e-4) {
                    away = away.normalize();
                    setDeltaMovement(away.z * .5 + away.x * .3, .3, -away.x * .5 + away.z * .3);
                    hurtMarked = true;
                }
            }
        }
        return super.hurt(source, amount);
    }

    /** Переможений падає колодою; з її голови проростає паросток — і ліс триває. */
    @Override protected void tickDeath() {
        if (deathTime == 17 && level() instanceof ServerLevel level) fallAndRoot(level);
        super.tickDeath();
    }

    private void fallAndRoot(ServerLevel level) {
        float r = yBodyRot * Mth.DEG_TO_RAD;
        Direction dir = Direction.fromYRot(yBodyRot);
        BlockPos base = blockPosition();
        BlockState log = log().setValue(BlockStateProperties.AXIS, dir.getAxis());
        int len = 0;
        for (int i = 1; i <= 4; i++) {
            BlockPos at = base.relative(dir, i);
            if (!level.getBlockState(at).canBeReplaced() || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) break;
            level.setBlock(at, log, 3);
            if (random.nextInt(2) == 0 && level.getBlockState(at.above()).isAir()) level.setBlock(at.above(), Blocks.MOSS_CARPET.defaultBlockState(), 3);
            len = i;
        }
        BlockPos sprout = base.relative(dir, len + 1);
        BlockState sap = sapling().defaultBlockState();
        if (level.getBlockState(sprout).canBeReplaced() && sap.canSurvive(level, sprout)) level.setBlock(sprout, sap, 3);
        else if (level.getBlockState(base).canBeReplaced() && sap.canSurvive(level, base)) level.setBlock(base, sap, 3);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, leaves()), getX() - Mth.sin(r) * 2, getY() + .5, getZ() + Mth.cos(r) * 2,
                60, 1.5, .4, 1.5, .1);
        level.playSound(null, base, SoundEvents.ROOTED_DIRT_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 2F, .4F);
        Deception.play(level, position(), ForestContent.hush, 1.4F, .6F);
    }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hit) {
        super.dropCustomDeathLoot(source, looting, hit);
        spawnAtLocation(new ItemStack(ForestItems.resin, 1 + random.nextInt(2 + looting)));
        spawnAtLocation(new ItemStack(Items.MOSS_BLOCK, 1 + random.nextInt(2)));
        if (!sapling.isEmpty()) spawnAtLocation(sapling.copy());
    }

    private BlockState log() {
        int s = skin();
        return (s == BIRCH ? Blocks.BIRCH_LOG : s == DARK_OAK ? Blocks.DARK_OAK_LOG : s == SPRUCE ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG).defaultBlockState();
    }

    private BlockState leaves() {
        int s = skin();
        return (s == BIRCH ? Blocks.BIRCH_LEAVES : s == DARK_OAK ? Blocks.DARK_OAK_LEAVES : s == SPRUCE ? Blocks.SPRUCE_LEAVES : Blocks.OAK_LEAVES).defaultBlockState();
    }

    private Block sapling() {
        int s = skin();
        return s == BIRCH ? Blocks.BIRCH_SAPLING : s == DARK_OAK ? Blocks.DARK_OAK_SAPLING : s == SPRUCE ? Blocks.SPRUCE_SAPLING : Blocks.OAK_SAPLING;
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return gesture == 0 && !entityData.get(REST); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WOOD_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WOOD_BREAK; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ROOTED_DIRT_STEP, .9F, .5F); }

    // ================================================================ збереження

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("GuardWood", skin());
        if (home != null) tag.put("GuardHome", NbtUtils.writeBlockPos(home));
        if (anger != null) tag.putUUID("GuardAnger", anger);
        ListTag people = new ListTag();
        for (UUID id : rep.keySet().stream().collect(java.util.stream.Collectors.toSet())) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", id);
            t.putInt("Rep", rep.getOrDefault(id, 0));
            t.putInt("Grief", grief.getOrDefault(id, 0));
            people.add(t);
        }
        for (UUID id : grief.keySet())
            if (!rep.containsKey(id)) {
                CompoundTag t = new CompoundTag();
                t.putUUID("Id", id);
                t.putInt("Grief", grief.get(id));
                people.add(t);
            }
        tag.put("GuardPeople", people);
        if (!sapling.isEmpty()) tag.put("GuardSapling", sapling.save(new CompoundTag()));
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SKIN, Mth.clamp(tag.getInt("GuardWood"), 0, 3));
        if (tag.contains("GuardHome")) home = NbtUtils.readBlockPos(tag.getCompound("GuardHome"));
        if (tag.hasUUID("GuardAnger")) {
            anger = tag.getUUID("GuardAnger");
            entityData.set(ANGRY, true);
        }
        for (Tag raw : tag.getList("GuardPeople", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            UUID id = t.getUUID("Id");
            if (t.contains("Rep")) rep.put(id, t.getInt("Rep"));
            grief.put(id, t.getInt("Grief"));
        }
        if (tag.contains("GuardSapling")) sapling = ItemStack.of(tag.getCompound("GuardSapling"));
        applySpecies();
    }

    // ================================================================ поява й вирубка

    /** Рубаєш дерево чи обриваєш листя на чиїйсь ділянці — страж це помітить. */
    @SubscribeEvent
    public static void chopped(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level) || !(event.getPlayer() instanceof ServerPlayer player)) return;
        BlockState st = event.getState();
        boolean log = st.is(BlockTags.LOGS);
        if (!log && !st.is(BlockTags.LEAVES) && !st.is(BlockTags.SAPLINGS)) return;
        // листя — дрібниця: лише кожне третє
        if (!log && player.getRandom().nextInt(3) != 0) return;
        BlockPos pos = event.getPos();
        for (ForestGuardian g : level.getEntitiesOfClass(ForestGuardian.class, new AABB(pos).inflate(TERRITORY + 6))) {
            if (g.home != null && Math.sqrt(g.home.distSqr(pos)) > TERRITORY + 4) continue;
            g.grieve(player, log);
        }
    }

    /** Поява на ділянці, де стража ще немає: стоїть між деревами, схожий на дерево. */
    static void tick(ServerPlayer player, HiddenForests.Forest forest) {
        ServerLevel level = player.serverLevel();
        if (forest.zone(player.getX(), player.getZ()) < HiddenForests.MIDDLE || player.isSpectator()) return;
        var data = ForestStory.data(player);
        long now = level.getGameTime();
        if (data.getLong(NEXT_GUARD) == 0) data.putLong(NEXT_GUARD, now + 1200 + player.getRandom().nextInt(2400));
        if (now < data.getLong(NEXT_GUARD)) return;
        data.putLong(NEXT_GUARD, now + 400);
        if (!level.getEntitiesOfClass(ForestGuardian.class, player.getBoundingBox().inflate(72)).isEmpty()) return;
        Vec3 look = Deception.horizontalLook(player);
        for (int k = 0; k < 30; k++) {
            double a = player.getRandom().nextDouble() * Math.PI * 2, d = 28 + player.getRandom().nextDouble() * 16;
            BlockPos g = Apparitions.ground(level, player.getX() + Math.cos(a) * d, player.getZ() + Math.sin(a) * d);
            if (g == null || !level.getBlockState(g.below()).is(BlockTags.DIRT) || Math.abs(g.getY() - player.getBlockY()) > 10) continue;
            Vec3 to = Vec3.atBottomCenterOf(g).subtract(player.position()).normalize();
            if (to.dot(look) > .3) continue; // не на очах
            boolean free = true;
            for (int y = 0; y < 5 && free; y++)
                for (int dx = -1; dx <= 1 && free; dx++)
                    for (int dz = -1; dz <= 1 && free; dz++) {
                        BlockState s = level.getBlockState(g.offset(dx, y, dz));
                        free = s.canBeReplaced() || y >= 3 && s.is(BlockTags.LEAVES);
                    }
            if (!free) continue;
            ForestGuardian guard = ForestContent.guardian.create(level);
            if (guard == null) return;
            guard.moveTo(g.getX() + .5, g.getY(), g.getZ() + .5, player.getRandom().nextInt(4) * 90F, 0);
            guard.yBodyRot = guard.yHeadRot = guard.getYRot();
            guard.entityData.set(SKIN, nearbySkin(level, g));
            guard.home = g;
            guard.applySpecies();
            guard.setPersistenceRequired();
            if (level.addFreshEntity(guard)) {
                data.putLong(NEXT_GUARD, now + 12000 + player.getRandom().nextInt(12000));
                return;
            }
        }
    }

    private static int nearbySkin(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-6, 0, -6), at.offset(6, 5, 6))) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.OAK_LOG)) return OAK;
            if (s.is(Blocks.BIRCH_LOG)) return BIRCH;
            if (s.is(Blocks.DARK_OAK_LOG)) return DARK_OAK;
            if (s.is(Blocks.SPRUCE_LOG)) return SPRUCE;
        }
        return OAK;
    }

    /** Для яйця виклику та команд: порода за деревами довкола. */
    @Override public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor world,
            net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType reason,
            net.minecraft.world.entity.SpawnGroupData data, CompoundTag tag) {
        if (world instanceof ServerLevel level) {
            int s = nearbySkin(level, blockPosition());
            entityData.set(SKIN, s == OAK ? random.nextInt(4) : s);
        }
        home = blockPosition();
        applySpecies();
        setPersistenceRequired();
        return super.finalizeSpawn(world, difficulty, reason, data, tag);
    }
}
