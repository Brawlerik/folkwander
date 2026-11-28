package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Перелесник у повітрі: вогняна куля з хвостом. Летить від лісу дугами, то завмирає, то шугає ривком; кружляє над
 * дахом, пірнає в комин (чути, як сунеться димарем, і як гупає в печі). Не зберігається: щоночі прилітає новий.
 * Сервер веде рух сам (без шляху й фізики) — клієнт лише плавно показує й сипле іскри.
 */
public class PerelesnykEntity extends Mob {
	public static final int ARRIVE = 0, CIRCLE = 1, DIVE = 2, CHUTE = 3, HOVER = 4, LEAVE = 5, FLEE = 6;
	private static final EntityDataAccessor<Integer> DATA_FADE = SynchedEntityData.defineId(PerelesnykEntity.class, EntityDataSerializers.INT);

	private int mode = HOVER, t, freeze, dash, sid = -1;
	private Vec3 goal = Vec3.ZERO, center = Vec3.ZERO, chuteTop = Vec3.ZERO, chuteEnd = Vec3.ZERO;
	private double angle, phase;
	/** Кружляти над дахом без кінця (облога) чи після півтора кола пірнати. */
	private boolean holdCircle;

	public PerelesnykEntity(EntityType<? extends PerelesnykEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		setInvulnerable(true);
		setNoAi(true);
		xpReward = 0;
		phase = random.nextDouble() * 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_FADE, 0);
	}

	/** 0 — яскравий, 20 — згас. */
	public float fade(float pt) {
		return Math.min(20, entityData.get(DATA_FADE) + (entityData.get(DATA_FADE) > 0 ? pt : 0)) / 20F;
	}

	// ------------------------------------------------------------------ команди (сервер)

	void bind(int settlement) {
		sid = settlement;
	}

	int settlementId() {
		return sid;
	}

	int mode() {
		return mode;
	}

	/** Летіти до комина (над ним), покружляти й пірнути до печі. */
	void arrive(Vec3 aboveChimney, Vec3 chimneyTop, Vec3 stove, boolean siege) {
		mode = ARRIVE;
		t = 0;
		goal = aboveChimney;
		center = aboveChimney;
		chuteTop = chimneyTop;
		chuteEnd = stove;
		holdCircle = siege;
	}

	/** Облога: кинутися до вікна, порогу чи стіни біля печі й битися там. */
	void attack(Vec3 at) {
		mode = HOVER;
		t = 0;
		goal = at;
	}

	/** Повернутися кружляти над дахом. */
	void circle() {
		mode = CIRCLE;
		t = 0;
		angle = Math.atan2(getZ() - center.z, getX() - center.x);
	}

	/** Прорвався: пірнути в це місце й далі до печі. */
	void breach(Vec3 at, Vec3 stove) {
		mode = DIVE;
		t = 0;
		chuteTop = at;
		chuteEnd = stove;
		holdCircle = false;
	}

	/** Перед світанком: з комина вгору й до лісу. */
	void leave(Vec3 chimneyTop, Vec3 edge) {
		mode = LEAVE;
		t = 0;
		chuteTop = chimneyTop;
		goal = edge;
	}

	/** Відігнали: зойк, угору — і згасає. */
	void flee() {
		mode = FLEE;
		t = 0;
	}

	// ------------------------------------------------------------------ рух

	@Override
	public void tick() {
		super.tick();
		noPhysics = true;
		setDeltaMovement(Vec3.ZERO);
		if (level().isClientSide) {
			clientFx();
			return;
		}
		t++;
		Vec3 p = position();
		switch (mode) {
			case ARRIVE, LEAVE -> {
				if (freeze > 0) {
					freeze--;
					glide(p.add(0, Math.sin(tickCount * 0.4) * 0.03, 0));
					break;
				}
				if (random.nextInt(70) == 0)
					freeze = 10 + random.nextInt(18);
				else if (dash <= 0 && random.nextInt(60) == 0) {
					dash = 10;
					sound(SoundEvents.FIRECHARGE_USE, 0.8F, 0.6F);
				}
				double speed = (dash-- > 0 ? 0.9 : 0.32) * (mode == LEAVE && t < 30 ? 0.5 : 1);
				Vec3 to = mode == LEAVE && t < 30 ? new Vec3(p.x, chuteTop.y + 7, p.z) : goal;
				Vec3 d = to.subtract(p);
				double dist = d.length();
				if (mode == ARRIVE && dist < 2.5) {
					circle();
					break;
				}
				if (mode == LEAVE && (t > 30 && dist < 3 || t > 600)) {
					discard();
					return;
				}
				Vec3 dir = d.scale(1 / Math.max(dist, 1e-3));
				// дуга: збоку — синусоїда, вгору-вниз — повільна хвиля
				Vec3 side = new Vec3(-dir.z, 0, dir.x);
				double wave = Math.sin(t * 0.09 + phase) * 0.35, bob = Math.sin(t * 0.13 + phase) * 0.12;
				glide(p.add(dir.scale(Math.min(speed, dist))).add(side.scale(wave * Math.min(1, dist / 8))).add(0, bob * Math.min(1, dist / 8), 0));
			}
			case CIRCLE -> {
				angle += 0.11;
				double r = 3.6 + Math.sin(t * 0.07) * 0.5;
				Vec3 at = new Vec3(center.x + Math.cos(angle) * r, center.y + 1 + Math.sin(t * 0.15) * 0.4, center.z + Math.sin(angle) * r);
				glide(p.add(at.subtract(p).scale(0.35)));
				if (!holdCircle && t > 85) {
					mode = DIVE;
					t = 0;
					sound(SoundEvents.BLAZE_SHOOT, 1F, 0.55F);
				}
			}
			case DIVE -> {
				Vec3 d = chuteTop.subtract(p);
				double dist = d.length();
				if (dist < 0.6) {
					mode = CHUTE;
					t = 0;
					setInvisible(true);
					sound(SoundEvents.FIRECHARGE_USE, 1.2F, 0.5F);
					((ServerLevel) level()).sendParticles(ParticleTypes.LARGE_SMOKE, chuteTop.x, chuteTop.y + 0.3, chuteTop.z, 12, 0.2, 0.3, 0.2, 0.03);
					break;
				}
				glide(p.add(d.scale(Math.min(0.55, dist) / dist)));
			}
			case CHUTE -> {
				// сунеться димарем до печі: спершу шурхіт сажі, потім гупання цегли, тоді — гул у печі
				double k = Math.min(1, t / 26.0);
				glide(chuteTop.add(chuteEnd.subtract(chuteTop).scale(k)));
				ServerLevel sl = (ServerLevel) level();
				if (t == 5)
					sound(SoundEvents.SAND_BREAK, 1F, 0.5F);
				if (t == 10)
					sound(SoundEvents.BLAZE_BURN, 1.2F, 0.6F);
				if (t == 15)
					sound(SoundEvents.BASALT_BREAK, 1F, 0.5F);
				if (t == 20)
					sound(SoundEvents.FIRE_AMBIENT, 1.5F, 0.7F);
				if (t % 4 == 0)
					sl.sendParticles(ParticleTypes.SMOKE, chuteTop.x, chuteTop.y + 0.3, chuteTop.z, 3, 0.15, 0.2, 0.15, 0.02);
				if (t >= 26) {
					sound(SoundEvents.FIRECHARGE_USE, 1.3F, 0.45F);
					sl.sendParticles(ParticleTypes.FLAME, chuteEnd.x, chuteEnd.y, chuteEnd.z, 30, 0.4, 0.4, 0.4, 0.05);
					sl.sendParticles(ParticleTypes.LARGE_SMOKE, chuteEnd.x, chuteEnd.y, chuteEnd.z, 10, 0.3, 0.3, 0.3, 0.02);
					Perelesnyk.dived(sl, sid, this);
					discard();
					return;
				}
			}
			case HOVER -> {
				Vec3 d = goal.subtract(p);
				double dist = d.length();
				if (dist > 0.3)
					glide(p.add(d.scale(Math.min(0.6, dist) / dist)));
				else
					glide(p.add((random.nextDouble() - 0.5) * 0.25, (random.nextDouble() - 0.5) * 0.2, (random.nextDouble() - 0.5) * 0.25));
			}
			case FLEE -> {
				glide(p.add(Math.sin(t * 0.3) * 0.15, 0.35, Math.cos(t * 0.3) * 0.15));
				entityData.set(DATA_FADE, Math.min(20, t / 3));
				if (t > 60) {
					discard();
					return;
				}
			}
			default -> {
			}
		}
		if (tickCount % 40 == 0 && !isInvisible())
			sound(random.nextBoolean() ? SoundEvents.FIRE_AMBIENT : SoundEvents.BLAZE_BURN, 1F, 0.6F);
		if (sid < 0 && tickCount > 40)
			discard();
	}

	private void glide(Vec3 to) {
		Vec3 d = to.subtract(position());
		if (d.horizontalDistanceSqr() > 1e-4) {
			float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
			setYRot(Mth.approachDegrees(getYRot(), yaw, 12F));
			yBodyRot = getYRot();
			yHeadRot = getYRot();
		}
		setPos(to.x, to.y, to.z);
	}

	private void sound(SoundEvent ev, float vol, float pitch) {
		level().playSound(null, BlockPos.containing(position()), ev, SoundSource.HOSTILE, vol, pitch);
	}

	private void clientFx() {
		if (isInvisible() || fade(0) >= 1)
			return;
		Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-0.5);
		level().addParticle(ParticleTypes.FLAME, getX() + back.x + (random.nextDouble() - 0.5) * 0.3, getY() + 0.35 + (random.nextDouble() - 0.5) * 0.3,
				getZ() + back.z + (random.nextDouble() - 0.5) * 0.3, 0, 0.01, 0);
		if (random.nextInt(3) == 0)
			level().addParticle(ParticleTypes.SMALL_FLAME, getX() + back.x * 2, getY() + 0.35, getZ() + back.z * 2, (random.nextDouble() - 0.5) * 0.05, -0.02,
					(random.nextDouble() - 0.5) * 0.05);
		if (random.nextInt(12) == 0)
			level().addParticle(ParticleTypes.LAVA, getX(), getY() + 0.35, getZ(), 0, 0, 0);
	}

	// ------------------------------------------------------------------ не б'ється, не штовхається

	@Override
	public boolean hurt(DamageSource src, float amount) {
		if (!level().isClientSide && src.getEntity() instanceof Player pl && !isInvisible()) {
			pl.setSecondsOnFire(2);
			((ServerLevel) level()).sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.4, getZ(), 20, 0.3, 0.3, 0.3, 0.08);
			sound(SoundEvents.BLAZE_HURT, 1F, 0.5F);
			freeze = 0;
			dash = 12;
		}
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(net.minecraft.world.entity.Entity e) {
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 192 * 192;
	}

	@Override
	public boolean displayFireAnimation() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}
}
