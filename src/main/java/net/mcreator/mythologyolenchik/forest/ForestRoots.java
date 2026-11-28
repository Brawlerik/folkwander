package net.mcreator.mythologyolenchik.forest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Живе коріння. GRIP — пагони виринають із землі й обвивають ноги (видно, як вони ростуть, звиваються і
 * втягуються назад); LASH — товстий корінь-батіг біля старого дерева, що хльоскає і підтягує до стовбура.
 * Від хватки можна відбитися: удари по корінню вкорочують її. Тут же — дрібні реакції гравця на чари:
 * вивернути одяг навиворіт і проламатися крізь хащу.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestRoots extends Entity {
    public static final int GRIP = 0, LASH = 1;
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(ForestRoots.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(ForestRoots.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(ForestRoots.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STRIKE = SynchedEntityData.defineId(ForestRoots.class, EntityDataSerializers.INT);

    private Vec3 pull;
    private int age, strength = 1, nextStrike = 30;

    public ForestRoots(EntityType<? extends ForestRoots> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    @Override protected void defineSynchedData() {
        entityData.define(TARGET, -1);
        entityData.define(MODE, GRIP);
        entityData.define(LIFE, 60);
        entityData.define(STRIKE, -100);
    }

    public int mode() { return entityData.get(MODE); }
    public int life() { return entityData.get(LIFE); }
    public int strikeAt() { return entityData.get(STRIKE); }
    public int seed() { return getId() * 31; }

    public Entity target() {
        int id = entityData.get(TARGET);
        return id < 0 ? null : level().getEntity(id);
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isAttackable() { return true; }
    @Override public boolean shouldBeSaved() { return false; }

    @Override public void tick() {
        super.tick();
        age++;
        if (level().isClientSide) return;
        ServerLevel level = (ServerLevel) level();
        int life = life() - 1;
        entityData.set(LIFE, life);
        if (life <= 0) {
            discard();
            return;
        }
        Entity target = target();
        if (mode() == GRIP) {
            if (!(target instanceof LivingEntity held) || !held.isAlive() || held.distanceToSqr(this) > 9) {
                if (life > 10) entityData.set(LIFE, 10);
                return;
            }
            setPos(held.getX(), held.getY(), held.getZ());
            if (life > 10) {
                held.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 8, strength + 1, false, false, false));
                Vec3 v = held.getDeltaMovement();
                Vec3 drag = pull == null ? Vec3.ZERO : pull.subtract(held.position()).multiply(1, 0, 1);
                if (drag.lengthSqr() > 1) drag = drag.normalize().scale(.045);
                held.setDeltaMovement(v.x * .35 + drag.x, Math.min(v.y, .05), v.z * .35 + drag.z);
                held.hurtMarked = true;
                if (age % 14 == 0) {
                    level.playSound(null, blockPosition(), SoundEvents.ROOTED_DIRT_STEP, SoundSource.HOSTILE, .7F, .6F + random.nextFloat() * .2F);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()),
                            getX(), getY() + .1, getZ(), 6, .35, .05, .35, .05);
                }
            }
            return;
        }
        // LASH: стоїть на місці, шукає найближчого
        Player victim = level.getNearestPlayer(getX(), getY(), getZ(), 5.5, p -> p instanceof Player pl && !pl.isCreative() && !pl.isSpectator());
        if (victim == null) {
            if (age > 200 && life > 12) entityData.set(LIFE, 12);
            return;
        }
        entityData.set(TARGET, victim.getId());
        if (life < 14) return;
        if (--nextStrike <= 0) {
            nextStrike = 34 + random.nextInt(30);
            entityData.set(STRIKE, age);
            level.playSound(null, blockPosition(), SoundEvents.ROOTS_BREAK, SoundSource.HOSTILE, 1.1F, .55F);
            Deception.play(level, position().add(0, 1.5, 0), ForestContent.creak, .7F, 1.3F);
            if (victim.distanceToSqr(this) < 3.4 * 3.4) {
                victim.hurt(damageSources().mobAttack(null), 2.5F + strength);
                Vec3 to = position().subtract(victim.position()).multiply(1, 0, 1);
                if (to.lengthSqr() > .01) victim.push(to.normalize().x * .35, .18, to.normalize().z * .35);
                if (victim instanceof ServerPlayer sp && random.nextInt(3) > 0) grip(sp, 50, strength, position());
            }
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return false;
        if (source.getEntity() instanceof Player) {
            ServerLevel level = (ServerLevel) level();
            int cut = mode() == GRIP ? 14 : 22;
            entityData.set(LIFE, Math.max(mode() == GRIP ? 10 : 12, life() - cut));
            level.playSound(null, blockPosition(), SoundEvents.ROOTS_BREAK, SoundSource.HOSTILE, 1F, .9F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()),
                    getX(), getY() + .5, getZ(), 14, .3, .4, .3, .1);
            return true;
        }
        return false;
    }

    @Override public InteractionResult interact(Player player, net.minecraft.world.InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    // ================================================================ виклики з лісу

    /** Коріння обвиває ноги (або підсилює вже наявну хватку). */
    public static ForestRoots grip(ServerPlayer player, int ticks, int strength, Vec3 pullTo) {
        ServerLevel level = player.serverLevel();
        for (ForestRoots r : level.getEntitiesOfClass(ForestRoots.class, player.getBoundingBox().inflate(1.5))) {
            if (r.mode() == GRIP && r.entityData.get(TARGET) == player.getId()) {
                r.entityData.set(LIFE, Math.max(r.life(), ticks));
                r.strength = Math.max(r.strength, strength);
                if (pullTo != null) r.pull = pullTo;
                return r;
            }
        }
        ForestRoots r = ForestContent.roots.create(level);
        if (r == null) return null;
        r.moveTo(player.getX(), player.getY(), player.getZ(), level.random.nextFloat() * 360, 0);
        r.entityData.set(TARGET, player.getId());
        r.entityData.set(LIFE, ticks + 10);
        r.strength = strength;
        r.pull = pullTo;
        level.addFreshEntity(r);
        level.playSound(null, player.blockPosition(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.2F, .5F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()),
                player.getX(), player.getY() + .05, player.getZ(), 26, .45, .05, .45, .12);
        return r;
    }

    /** М'яка хватка: пагони вилазять, тримають кілька секунд і відпускають. */
    static void creep(ServerPlayer player, int strength) {
        if (!player.onGround() || player.isCreative()) return;
        grip(player, 30 + strength * 18, strength - 1, null);
    }

    /** Корінь-батіг біля стовбура: виростає з землі поруч із деревом. */
    public static ForestRoots lash(ServerLevel level, BlockPos ground, int strength, int life) {
        ForestRoots r = ForestContent.roots.create(level);
        if (r == null) return null;
        r.moveTo(ground.getX() + .5, ground.getY() + 1, ground.getZ() + .5, level.random.nextFloat() * 360, 0);
        r.entityData.set(MODE, LASH);
        r.entityData.set(LIFE, life);
        r.strength = strength;
        level.addFreshEntity(r);
        level.playSound(null, ground, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.4F, .45F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()),
                ground.getX() + .5, ground.getY() + 1.05, ground.getZ() + .5, 30, .5, .05, .5, .15);
        return r;
    }

    static int lashesNear(ServerLevel level, Vec3 at, double r) {
        return level.getEntitiesOfClass(ForestRoots.class, new net.minecraft.world.phys.AABB(at, at).inflate(r), e -> e.mode() == LASH).size();
    }

    // ================================================================ реакції гравця

    private static final Map<UUID, Long> COAT_OFF = new HashMap<>();

    @SubscribeEvent
    public static void broke(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && ForestEdits.edited(event.getPos()))
            ForestWandering.brokeThicket(player, event.getPos());
    }

    /** Присісти з порожніми руками і, дивлячись під ноги, натиснути «використати» — вивернути свиту навиворіт. */
    @SubscribeEvent
    public static void clothes(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || player.getXRot() < 55) return;
        if (ForestWandering.turnInsideOut(player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Те саме, якщо зняти й знову вдягнути нагрудник. */
    @SubscribeEvent
    public static void coat(LivingEquipmentChangeEvent event) {
        if (event.getSlot() != EquipmentSlot.CHEST || !(event.getEntity() instanceof ServerPlayer player)) return;
        long now = player.serverLevel().getGameTime();
        if (!event.getFrom().isEmpty() && event.getTo().isEmpty()) COAT_OFF.put(player.getUUID(), now);
        else if (event.getFrom().isEmpty() && !event.getTo().isEmpty()) {
            Long off = COAT_OFF.remove(player.getUUID());
            if (off != null && now - off < 400) ForestWandering.turnInsideOut(player);
        }
    }
}
