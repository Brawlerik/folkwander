package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mcreator.mythologyolenchik.settlement.OwlHome;

public final class ForestBird extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> OWL = SynchedEntityData.defineId(ForestBird.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FLIGHT = SynchedEntityData.defineId(ForestBird.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ROOST = SynchedEntityData.defineId(ForestBird.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> PREEN = SynchedEntityData.defineId(ForestBird.class, EntityDataSerializers.BOOLEAN);
    private Vec3 travel;
    private int flight;
    private BlockPos home;
    private int orbit, alarm;
    private Rabbit prey;

    public ForestBird(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.MOVEMENT_SPEED, .22);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OWL, false);
        entityData.define(FLIGHT, false);
        entityData.define(ROOST, false);
        entityData.define(PREEN, false);
    }

    public boolean owl() { return entityData.get(OWL); }
    public boolean flying() { return entityData.get(FLIGHT); }
    public boolean roosting() { return entityData.get(ROOST); }
    public boolean preening() { return entityData.get(PREEN); }
    public BlockPos home() { return home; }
    void owl(boolean owl) { entityData.set(OWL, owl); }

    public void settle(BlockPos tree) {
        home = tree.immutable();
        owl(true);
        setPersistenceRequired();
        setCustomName(net.minecraft.network.chat.Component.literal("Пані Сова"));
    }

    public void wakeBriefly() {
        alarm = 45;
    }

    void takeFlight(Vec3 from) {
        if (home != null || flight > 0) return;
        Vec3 away = position().subtract(from).multiply(1, 0, 1).normalize();
        if (away.lengthSqr() < .01) away = new Vec3(1, 0, 0);
        travel = away;
        flight = 180;
        entityData.set(FLIGHT, true);
        if (level() instanceof ServerLevel level) Deception.play(level, position(), SoundEvents.PARROT_FLY, .65F, owl() ? .77F : .93F);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (home != null) {
            homeRoutine(level);
            return;
        }
        if (flight > 0 && travel != null) {
            setDeltaMovement(travel.scale(.29).add(0, flight > 143 ? .18 : .045, 0));
            setYRot(LisovykEntity.facing(position(), position().add(travel)));
            yBodyRot = getYRot();
            if (--flight == 0) discard();
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        var watcher = level.getNearestPlayer(this, 24);
        if (watcher != null) {
            getLookControl().setLookAt(watcher, 25, 20);
            double ground = Math.hypot(watcher.getX() - getX(), watcher.getZ() - getZ());
            if (ground < 5.5 && (watcher.isSprinting() || Math.abs(watcher.getY() - getY()) < 4)) {
                for (ForestBird bird : level.getEntitiesOfClass(ForestBird.class, getBoundingBox().inflate(13)))
                    bird.takeFlight(watcher.position());
                return;
            }
        }
        if (tickCount % 380 == 75)
            Deception.play(level, position(), owl() ? ForestContent.call : SoundEvents.PARROT_AMBIENT, .53F, owl() ? .49F : .72F);
        if (tickCount >= 3400 || level.getNearestPlayer(this, 58) == null
                || !level.getBlockState(blockPosition().below()).blocksMotion()) takeFlight(position().add(0, 0, -1));
    }

    private void homeRoutine(ServerLevel level) {
        long time = Math.floorMod(level.getDayTime(), 24000);
        Vec3 perch = Vec3.atBottomCenterOf(home.offset(0, 6, -1));
        Vec3 outside = Vec3.atBottomCenterOf(home.offset(0, 6, -9));
        boolean inHome = position().distanceToSqr(perch) < .25;
        if (alarm > 0)
            alarm--;
        entityData.set(ROOST, inHome && time < 12000 && alarm == 0);
        entityData.set(PREEN, inHome && time >= 12000 && time < 12600);
        if (inHome && time < 12600) {
            rest();
            if (alarm > 0) {
                var player = level.getNearestPlayer(this, 6);
                if (player != null)
                    getLookControl().setLookAt(player, 25, 20);
            }
            return;
        }

        if (time < 12000) {
            prey = null;
            double drift = position().subtract(outside).horizontalDistanceSqr();
            if (getY() > outside.y + 4 && drift > .35)
                fly(level, new Vec3(outside.x, Math.max(getY(), outside.y + 11), outside.z));
            else if (getY() > outside.y + .23 || Math.abs(getX() - perch.x) > .45 || getZ() < outside.z - .25)
                fly(level, outside);
            else
                fly(level, perch);
            return;
        }

        if (getZ() > outside.z + .3 && getY() < home.getY() + 9 && Math.abs(getX() - perch.x) < .8) {
            fly(level, outside);
            return;
        }
        if (tickCount % 220 == 17)
            Deception.play(level, position(), ForestContent.call, .52F, .65F);
        if (tickCount % 100 == 33)
            OwlHome.deliver(this, level);
        if (time > 14000 && time < 22200 && tickCount % 280 == 65 && prey == null)
            prey = level.getEntitiesOfClass(Rabbit.class, getBoundingBox().inflate(15, 13, 15), Rabbit::isAlive).stream()
                    .filter(this::hasLineOfSight).min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (prey != null) {
            if (!prey.isAlive() || tickCount % 280 > 145 || !hasLineOfSight(prey)) {
                prey = null;
            } else if (distanceToSqr(prey) < 1.6) {
                prey.hurt(damageSources().mobAttack(this), 4);
                prey = null;
            } else {
                fly(level, prey.position().add(0, .25, 0));
                return;
            }
        }

        if (getY() < home.getY() + 17 && position().subtract(outside).horizontalDistanceSqr() < 1.3) {
            fly(level, outside.add(0, 12, 0));
            return;
        }
        double angle = orbit * Math.PI / 4;
        Vec3 target = Vec3.atCenterOf(home).add(Math.cos(angle) * 11, 16 + orbit % 3, Math.sin(angle) * 11);
        if (position().distanceToSqr(target) < 1.4 || tickCount % 150 == 95)
            orbit = (orbit + 1) % 8;
        fly(level, target);
    }

    private void rest() {
        setDeltaMovement(Vec3.ZERO);
        entityData.set(FLIGHT, false);
    }

    private void fly(ServerLevel level, Vec3 target) {
        Vec3 move = target.subtract(position());
        double distance = move.length();
        if (distance < .07 || !level.hasChunkAt(BlockPos.containing(target))) {
            rest();
            return;
        }
        Vec3 step = move.scale(Math.min(distance, .3) / distance);
        if (!level.noCollision(this, getBoundingBox().move(step))) {
            Vec3 above = new Vec3(0, .18, 0);
            if (distance < 2 || !level.noCollision(this, getBoundingBox().move(above))) {
                rest();
                return;
            }
            step = above;
        }
        setDeltaMovement(step);
        if (step.horizontalDistanceSqr() > .002) {
            setYRot(LisovykEntity.facing(position(), position().add(step)));
            yBodyRot = getYRot();
        }
        entityData.set(FLIGHT, true);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (home != null && hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer server) {
            OwlHome.talk(this, server);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Owl", owl());
        if (home != null)
            tag.putLong("OwlHome", home.asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        owl(tag.getBoolean("Owl"));
        if (tag.contains("OwlHome"))
            settle(BlockPos.of(tag.getLong("OwlHome")));
    }
}
