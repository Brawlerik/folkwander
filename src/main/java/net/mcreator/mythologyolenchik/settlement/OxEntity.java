package net.mcreator.mythologyolenchik.settlement;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.client.model.OxModel;

/**
 * Сірий український віл. Прив'яжи повідцем і підведи до воза — натисни на віз, і вола буде запряжено. Пшениця або сіно —
 * підгодувати (лікує).
 * <p>
 * Невпряжений віл живе своїм життям (беклог Ж 36): пасеться, лягає й підводиться (як справжня худоба — передом, потім задом),
 * п'є біля води, тримається стада й ходить вервечкою за ватажком, б'є хвостом мух, стриже вухами, чухається об дерево чи тин,
 * опустивши роги, загрожує (пирхає, гребе ногою, штовхає), у полудневу спеку шукає тінь, увечері вертається до загону.
 * Чумацькі воли (Ж 37) на ночівлі лежать біля свого воза, а на світанку самі йдуть у ярмо.
 */
public class OxEntity extends Animal {
	private static final EntityDataAccessor<Integer> DATA_POSE = SynchedEntityData.defineId(OxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_LIE = SynchedEntityData.defineId(OxEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_PAW = SynchedEntityData.defineId(OxEntity.class, EntityDataSerializers.BOOLEAN);
	/** Окрас (ox_gen.py COATS): 0 сірий український, 1 червоний степовий, 2 лебединський, 3 білоголовий червоний, 4 білоголовий чорний, 5 карпатський бурий. -1 — від UUID. */
	private static final EntityDataAccessor<Integer> DATA_COAT = SynchedEntityData.defineId(OxEntity.class, EntityDataSerializers.INT);
	public static final int COATS = 6;

	// клієнт: плавні ваги
	private final float[] blend = new float[poseCount()], blendO = new float[poseCount()];
	private float lie, lieO, paw, pawO, swish, swishO, rest, restO;
	private final float[] ear = new float[2], earO = new float[2];
	private int swishT, earT0, earT1, restT;

	// сервер
	/** Загін (куди вертається ввечері) — ставить господарство; null — вільний. */
	@Nullable
	BlockPos pen;
	/** Чумацький віл на ночівлі: свій віз. */
	@Nullable
	UUID cart;
	/** Віз кличе до ярма. */
	boolean called;
	/** Господар веде до ярма на поле (Farms): куди стати й куди дивитися; null — вільний. */
	@Nullable
	Vec3 farmAt;
	float farmYaw;
	boolean farmReady;
	@Nullable
	UUID leaderId;
	int threatT, chargeT;
	@Nullable
	UUID foe;

	public OxEntity(EntityType<? extends OxEntity> type, Level level) {
		super(type, level);
		setMaxUpStep(1.0F);
	}

	/** Скільки поз у моделі (тур має ще одну — бодатися). */
	protected int poseCount() {
		return OxModel.POSES;
	}

	/** Для дикого тура: власні реакції (раз на тік, до звичайних звичок). true — цей тік зайнятий. */
	protected boolean wild(ServerLevel l, LifeGoal g) {
		return false;
	}

	protected float hornDamage() {
		return 2F;
	}

	protected double hornKnock() {
		return 1.3;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.17).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
				.add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.ATTACK_KNOCKBACK, 1.2);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_POSE, -1);
		entityData.define(DATA_LIE, false);
		entityData.define(DATA_PAW, false);
		entityData.define(DATA_COAT, -1);
	}

	public int coat() {
		int c = entityData.get(DATA_COAT);
		return c >= 0 ? c : coatFor(getUUID(), 0);
	}

	public void setCoat(int c) {
		entityData.set(DATA_COAT, Math.floorMod(c, COATS));
	}

	/** Окрас «за родом»: здебільшого сірі українські, менше — червоні степові, бурі й білоголові. */
	public static int coatFor(UUID u, int k) {
		long z = u.getMostSignificantBits() * 31 + u.getLeastSignificantBits() + k * 0x9E3779B97F4A7C15L;
		z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
		z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
		int r = (int) Math.floorMod(z ^ z >>> 31, 100L);
		return r < 50 ? 0 : r < 65 ? 1 : r < 77 ? 2 : r < 85 ? 3 : r < 90 ? 4 : 5;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new PanicGoal(this, 1.6) {
			@Override
			public boolean canUse() {
				return isBaby() && super.canUse();
			}
		});
		goalSelector.addGoal(1, new ThreatGoal());
		goalSelector.addGoal(2, new BreedGoal(this, 1.0));
		goalSelector.addGoal(3, new TemptGoal(this, 1.15, Ingredient.of(Items.WHEAT, Items.HAY_BLOCK), false) {
			@Override
			public boolean canUse() {
				return !lying() && farmAt == null && super.canUse();
			}
		});
		goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
		goalSelector.addGoal(5, new LifeGoal());
	}

	// ---------------------------------------------------------------- для моделі

	public float blend(int k, float pt) {
		float v = Mth.lerp(pt, blendO[k], blend[k]);
		return v * v * (3 - 2 * v);
	}

	/** 0 — стоїть, 1 — лежить (модель сама розкладає на «передом — задом»). */
	public float lie(float pt) {
		return Mth.lerp(pt, lieO, lie);
	}

	public float pawing(float pt) {
		return Mth.lerp(pt, pawO, paw);
	}

	public float swish(float pt) {
		return Mth.lerp(pt, swishO, swish);
	}

	public float ear(int i, float pt) {
		return Mth.lerp(pt, earO[i], ear[i]);
	}

	public float restHead(float pt) {
		float v = Mth.lerp(pt, restO, rest);
		return v * v * (3 - 2 * v);
	}

	public boolean lying() {
		return entityData.get(DATA_LIE);
	}

	void setLying(boolean b) {
		if (lying() != b)
			entityData.set(DATA_LIE, b);
	}

	void setOxPose(int p) {
		if (entityData.get(DATA_POSE) != p)
			entityData.set(DATA_POSE, p);
	}

	// ---------------------------------------------------------------- тік

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide)
			clientAnim();
	}

	private void clientAnim() {
		System.arraycopy(blend, 0, blendO, 0, blend.length);
		int pose = entityData.get(DATA_POSE);
		boolean down = lying();
		if (tickCount < 3 && down)
			lie = lieO = 1;
		for (int k = 0; k < blend.length; k++) {
			float t = !down && k == pose ? 1 : 0;
			blend[k] += Mth.clamp(t - blend[k], -0.045F, 0.045F);
		}
		lieO = lie;
		// лягати й підводитися — повільно, по-воловому (~2 с)
		lie += Mth.clamp((down ? 1 : 0) - lie, -0.028F, 0.022F);
		pawO = paw;
		paw += Mth.clamp((entityData.get(DATA_PAW) ? 1 : 0) - paw, -0.1F, 0.1F);
		// хвіст — від мух: удень частіше, у спеку — ще частіше
		swishO = swish;
		if (swishT > 0) {
			swishT--;
			swish = Math.min(1, swish + 0.15F);
		} else
			swish = Math.max(0, swish - 0.05F);
		if (random.nextInt(level().isDay() ? 140 : 400) == 0)
			swishT = 18 + random.nextInt(30);
		// вуха
		System.arraycopy(ear, 0, earO, 0, 2);
		if (earT0 > 0)
			earT0--;
		if (earT1 > 0)
			earT1--;
		if (random.nextInt(90) == 0)
			earT0 = 4 + random.nextInt(4);
		if (random.nextInt(90) == 0)
			earT1 = 4 + random.nextInt(4);
		ear[0] += ((earT0 > 0 ? 1 : 0) - ear[0]) * 0.45F;
		ear[1] += ((earT1 > 0 ? 1 : 0) - ear[1]) * 0.45F;
		// лежачи — то поверне голову вбік і жує, то знову дивиться перед себе
		restO = rest;
		if (--restT <= 0)
			restT = 80 + random.nextInt(200);
		float rt = down && restT > 60 ? 1 : 0;
		rest += Mth.clamp(rt - rest, -0.02F, 0.02F);
	}

	@Override
	public void travel(Vec3 in) {
		// лежачий віл не їде по землі
		if (lying() && !isInWater()) {
			setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
			in = Vec3.ZERO;
		}
		super.travel(in);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (cart != null && tickCount % 40 == 0 && level() instanceof ServerLevel l) {
			if (l.getEntity(cart) instanceof CartEntity wagon) {
				if (!wagon.hasOx())
					releaseFromCart();
			} else if (l.getNearestPlayer(this, 40) == null) {
				discard();
			}
		}
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		boolean r = super.hurt(src, amount);
		if (r && !level().isClientSide) {
			setLying(false);
			if (!isBaby() && src.getEntity() instanceof LivingEntity le && le != this) {
				foe = le.getUUID();
				threatT = 26;
				chargeT = 0;
				// стадо ставиться на захист: сусіди теж насторожуються
				for (OxEntity o : level().getEntitiesOfClass(OxEntity.class, getBoundingBox().inflate(12), x -> x != this && x.getClass() == getClass() && !x.isBaby()))
					if (o.foe == null && random.nextInt(2) == 0) {
						o.setLying(false);
						o.foe = le.getUUID();
						o.threatT = 40 + random.nextInt(30);
						o.chargeT = -1; // лише загрожує
					}
			}
		}
		return r;
	}

	// ---------------------------------------------------------------- погроза й поштовх

	/** Голова вниз, пирхання, гребе ногою — а як не відступили, пускається й штовхає рогами (не вбиває). */
	class ThreatGoal extends Goal {
		ThreatGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Nullable
		private LivingEntity target() {
			return foe != null && level() instanceof ServerLevel l && l.getEntity(foe) instanceof LivingEntity le && le.isAlive() && !(le instanceof Player p && (p.isCreative()
					|| p.isSpectator())) ? le : null;
		}

		@Override
		public boolean canUse() {
			if (foe == null)
				return false;
			if (target() == null) {
				foe = null;
				return false;
			}
			return true;
		}

		@Override
		public void start() {
			getNavigation().stop();
			setLying(false);
			setOxPose(OxModel.THREAT);
		}

		@Override
		public void tick() {
			LivingEntity t = target();
			if (t == null) {
				foe = null;
				return;
			}
			getLookControl().setLookAt(t, 20, 20);
			if (threatT > 0) {
				threatT--;
				getNavigation().stop();
				entityData.set(DATA_PAW, true);
				if (threatT % 12 == 0)
					snort();
				if (threatT == 0) {
					entityData.set(DATA_PAW, false);
					if (chargeT < 0 || distanceToSqr(t) > 14 * 14) {
						foe = null;
						return;
					}
					chargeT = 60;
					playSound(SoundEvents.RAVAGER_ROAR, 0.35F, 1.6F);
				}
				return;
			}
			if (chargeT > 0) {
				chargeT--;
				getNavigation().moveTo(t, 1.9);
				if (distanceToSqr(t) < 3.4) {
					// поштовх рогами
					Vec3 d = t.position().subtract(position()).multiply(1, 0, 1).normalize();
					t.hurt(damageSources().mobAttack(OxEntity.this), hornDamage());
					t.knockback(hornKnock(), -d.x, -d.z);
					t.push(0, 0.25, 0);
					playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1F, 0.6F);
					chargeT = 0;
				}
				if (chargeT == 0) {
					foe = null;
					setOxPose(OxModel.ALERT);
				}
			}
		}

		@Override
		public boolean canContinueToUse() {
			return foe != null && (threatT > 0 || chargeT > 0);
		}

		@Override
		public void stop() {
			entityData.set(DATA_PAW, false);
			setOxPose(-1);
			getNavigation().stop();
		}
	}

	void snort() {
		if (!(level() instanceof ServerLevel l))
			return;
		Vec3 f = Vec3.directionFromRotation(0, yBodyRot);
		l.sendParticles(ParticleTypes.POOF, getX() + f.x * 1.7, getY() + 0.5, getZ() + f.z * 1.7, 3, 0.08, 0.04, 0.08, 0.02);
		playSound(SoundEvents.HORSE_BREATHE, 1F, 0.45F);
	}

	// ---------------------------------------------------------------- щоденне життя

	static final int L_IDLE = 0, L_GRAZE = 1, L_LIE = 2, L_DRINK = 3, L_RUB = 4, L_GO = 5, L_FOLLOW = 6, L_ALERT = 7, L_HITCH = 8;

	/** Звички невпряженого вола. Кожна дія має свою позу; переходи — плавні (моделі передається лише поза). */
	class LifeGoal extends Goal {
		int act = L_IDLE, t = 20, sub;
		@Nullable
		Vec3 go;
		int then = L_IDLE;
		float face = Float.NaN;

		LifeGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return !isLeashed();
		}

		@Override
		public boolean canContinueToUse() {
			return !isLeashed() && foe == null;
		}

		@Override
		public void stop() {
			setOxPose(-1);
			setLying(false);
			act = L_IDLE;
			t = 10;
			getNavigation().stop();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (!(level() instanceof ServerLevel l))
				return;
			if (isLeashed() || isInWater()) {
				setLying(false);
				setOxPose(-1);
				return;
			}
			if (wild(l, this))
				return;
			if (cart != null && called && act != L_HITCH)
				begin(L_HITCH, 1200, -1);
			// підводиться (спершу зад, потім перед) — і лише тоді рушає
			if (rise > 0) {
				rise--;
				getNavigation().stop();
				return;
			}
			// господар веде за налигач / ставить під ярмо: іде слідом, на місці — точно стає й повертається, куди треба
			if (farmAt != null) {
				if (lying()) {
					begin(L_IDLE, 20, -1);
					return;
				}
				setOxPose(-1);
				double d = distanceToSqr(farmAt.x, getY(), farmAt.z);
				if (d > 0.03) {
					farmReady = false;
					if (d > 1.5) {
						if (tickCount % 10 == 0 || getNavigation().isDone())
							getNavigation().moveTo(farmAt.x, farmAt.y, farmAt.z, d > 25 ? 0.95 : 0.75);
					} else {
						getNavigation().stop();
						getMoveControl().setWantedPosition(farmAt.x, farmAt.y, farmAt.z, 0.4);
					}
				} else {
					getNavigation().stop();
					turnTo(farmYaw);
					farmReady = Math.abs(Mth.wrapDegrees(getYRot() - farmYaw)) < 6;
				}
				return;
			}
			switch (act) {
				case L_GO -> {
					sub++;
					if (go == null || distanceToSqr(go) < 2.2 || getNavigation().isDone() && sub > 60) {
						getNavigation().stop();
						begin(then, then == L_LIE ? 1200 + random.nextInt(1800) : then == L_DRINK ? 80 + random.nextInt(60) : then == L_RUB ? 80 + random.nextInt(80) : 160,
								pose(then));
						if (then == L_LIE)
							setLying(true);
						return;
					}
					if (sub % 20 == 0)
						getNavigation().moveTo(go.x, go.y, go.z, 0.85);
				}
				case L_FOLLOW -> {
					OxEntity ld = leaderId != null && l.getEntity(leaderId) instanceof OxEntity o ? o : null;
					if (ld == null || ld.isRemoved()) {
						begin(L_IDLE, 20, -1);
						return;
					}
					// вервечкою: на кілька кроків позаду того, за ким іде
					Vec3 behind = ld.position().subtract(Vec3.directionFromRotation(0, ld.yBodyRot).scale(3.2));
					if (tickCount % 15 == 0) {
						if (distanceToSqr(behind) > 2.5)
							getNavigation().moveTo(behind.x, behind.y, behind.z, ld.getNavigation().isInProgress() ? 0.9 : 0.7);
						else
							getNavigation().stop();
					}
					if (!ld.getNavigation().isInProgress() && distanceToSqr(behind) < 4 && random.nextInt(30) == 0) {
						leaderId = null;
						begin(random.nextInt(3) == 0 ? L_IDLE : L_GRAZE, 100 + random.nextInt(200), pose(L_GRAZE));
					}
				}
				case L_HITCH -> {
					CartEntity c = cart != null && l.getEntity(cart) instanceof CartEntity ce ? ce : null;
					if (c == null) {
						cart = null;
						called = false;
						begin(L_IDLE, 20, -1);
						return;
					}
					Vec3 at = c.oxPos();
					if (tickCount % 15 == 0)
						getNavigation().moveTo(at.x, at.y, at.z, 0.85);
					if (distanceToSqr(at) < 2.4 || t < 2 && l.getNearestPlayer(OxEntity.this, 32) == null) {
						c.oxBack(OxEntity.this);
						return;
					}
				}
				case L_GRAZE -> {
					// пасучись, поволі переступає вперед
					if (getNavigation().isDone() && random.nextInt(70) == 0) {
						Vec3 f = Vec3.directionFromRotation(0, yBodyRot + (random.nextFloat() - 0.5F) * 70);
						getNavigation().moveTo(getX() + f.x * 1.6, getY(), getZ() + f.z * 1.6, 0.35);
					}
					if (tickCount % 30 == 0 && random.nextInt(3) == 0)
						playSound(SoundEvents.GRASS_HIT, 0.4F, 0.7F);
				}
				case L_DRINK -> {
					if (!Float.isNaN(face))
						turnTo(face);
					if (tickCount % 22 == 0)
						playSound(SoundEvents.GENERIC_DRINK, 0.5F, 0.6F);
				}
				case L_RUB -> {
					if (!Float.isNaN(face))
						turnTo(face);
					if (tickCount % 20 == 0)
						playSound(SoundEvents.WOOD_HIT, 0.3F, 0.5F);
				}
				case L_LIE -> {
					// на ніч і в спеку лежить довго; уранці — підводиться
					if (tickCount % 200 == 0 && random.nextInt(4) == 0)
						playSound(SoundEvents.COW_AMBIENT, 0.5F, 0.55F);
				}
				case L_ALERT -> {
					Player p = l.getNearestPlayer(OxEntity.this, 10);
					if (p != null)
						getLookControl().setLookAt(p, 15, 15);
				}
				default -> {
				}
			}
			if (--t > 0)
				return;
			decide(l);
		}

		int rise;

		void begin(int a, int dur, int pose) {
			act = a;
			t = dur;
			sub = 0;
			setOxPose(pose);
			if (a != L_LIE && lying()) {
				setLying(false);
				rise = 48;
			}
		}

		int pose(int a) {
			return switch (a) {
				case L_GRAZE -> OxModel.GRAZE;
				case L_DRINK -> OxModel.DRINK;
				case L_RUB -> OxModel.RUB;
				case L_ALERT -> OxModel.ALERT;
				default -> -1;
			};
		}

		void walk(Vec3 to, int next) {
			go = to;
			then = next;
			begin(L_GO, 900, -1);
			// стадо тягнеться вервечкою за тим, хто рушив
			OxEntity prev = OxEntity.this;
			int k = 0;
			for (OxEntity o : herd(14)) {
				if (o.cart != null || o.farmAt != null || o.isLeashed() || o.foe != null || k >= 4 || random.nextInt(3) == 0)
					continue;
				LifeGoal g = o.life();
				if (g == null || g.act == L_GO || g.act == L_FOLLOW || g.act == L_HITCH)
					continue;
				o.leaderId = prev.getUUID();
				g.begin(L_FOLLOW, 900, -1);
				prev = o;
				k++;
			}
		}

		void turnTo(float yaw) {
			float y = Mth.approachDegrees(getYRot(), yaw, 4);
			setYRot(y);
			yBodyRot = y;
		}

		void decide(ServerLevel l) {
			int h = Village.hour(l);
			boolean night = h >= 21 || h < 5;
			boolean heat = h >= 11 && h <= 15 && !l.isRaining() && l.canSeeSky(blockPosition().above(2));
			face = Float.NaN;
			// чумацький віл на ночівлі: тримається свого воза, лягає поруч
			if (cart != null) {
				Entity c = l.getEntity(cart);
				if (c != null && distanceToSqr(c) > 7 * 7) {
					walk(spotNear(c.position(), 3.5), L_LIE);
					return;
				}
				if (random.nextInt(night ? 6 : 2) == 0) {
					begin(L_GRAZE, 160 + random.nextInt(200), OxModel.GRAZE);
					return;
				}
				begin(L_LIE, 1200 + random.nextInt(1200), -1);
				setLying(true);
				return;
			}
			// людина надто близько й не з пшеницею — насторожується; бігцем — може й налякати рогами
			Player p = l.getNearestPlayer(OxEntity.this, 5);
			if (p != null && !p.isCreative() && !p.isSpectator() && !isBaby() && !p.getMainHandItem().is(Items.WHEAT)) {
				if (p.isSprinting() && distanceToSqr(p) < 9 && random.nextInt(3) == 0) {
					foe = p.getUUID();
					threatT = 36;
					chargeT = -1;
					return;
				}
				if (random.nextInt(3) == 0) {
					begin(L_ALERT, 40 + random.nextInt(40), OxModel.ALERT);
					return;
				}
			}
			// увечері — до загону
			if (pen != null && (h >= 19 || h < 6) && distanceToSqr(Vec3.atBottomCenterOf(pen)) > 5 * 5) {
				walk(spotNear(Vec3.atBottomCenterOf(pen), 2.5), L_LIE);
				return;
			}
			if (night) {
				if (!lying()) {
					begin(L_LIE, 2400 + random.nextInt(2400), -1);
					setLying(true);
				} else
					t = 400;
				return;
			}
			// стадо відбилося — підтягнутися
			List<OxEntity> herd = herd(24);
			if (!herd.isEmpty()) {
				Vec3 c = Vec3.ZERO;
				for (OxEntity o : herd)
					c = c.add(o.position());
				c = c.scale(1.0 / herd.size());
				if (distanceToSqr(c) > 12 * 12) {
					walk(spotNear(c, 3), L_GRAZE);
					return;
				}
			}
			// спека — у тінь
			if (heat && random.nextInt(2) == 0) {
				Vec3 s = shade(l);
				if (s != null) {
					walk(s, random.nextInt(3) == 0 ? L_IDLE : L_LIE);
					return;
				}
			}
			int r = random.nextInt(100);
			if (lying()) {
				// підводиться
				if (r < 70 || h >= 6 && h < 9)
					begin(L_IDLE, 60, -1);
				else
					t = 300 + random.nextInt(600);
				return;
			}
			if (r < 40)
				begin(L_GRAZE, 200 + random.nextInt(400), OxModel.GRAZE);
			else if (r < 50) {
				Vec3 w = water(l);
				if (w != null)
					walk(w, L_DRINK);
				else
					begin(L_GRAZE, 200, OxModel.GRAZE);
			} else if (r < 58) {
				Vec3 tr = rubSpot(l);
				if (tr != null)
					walk(tr, L_RUB);
				else
					begin(L_IDLE, 60, -1);
			} else if (r < 68) {
				begin(L_LIE, 600 + random.nextInt(1200), -1);
				setLying(true);
			} else if (r < 82) {
				Vec3 f = spotNear(pen != null ? Vec3.atBottomCenterOf(pen) : position(), pen != null ? 9 : 12);
				walk(f, L_GRAZE);
			} else
				begin(L_IDLE, 60 + random.nextInt(80), -1);
		}

		/** Тінь удень: місце під деревом чи дахом неподалік. */
		@Nullable
		Vec3 shade(ServerLevel l) {
			for (int i = 0; i < 16; i++) {
				BlockPos p = blockPosition().offset(random.nextInt(25) - 12, 0, random.nextInt(25) - 12);
				p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
				if (!l.isLoaded(p) || l.canSeeSky(p.above(2)) || !l.getBlockState(p).isAir() || !l.getBlockState(p.above()).isAir())
					continue;
				if (l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP))
					return Vec3.atBottomCenterOf(p);
			}
			return null;
		}

		/** Вода, до якої можна підійти з берега. Повертає місце на березі; face — куди дивитися. */
		@Nullable
		Vec3 water(ServerLevel l) {
			for (int i = 0; i < 24; i++) {
				BlockPos p = blockPosition().offset(random.nextInt(33) - 16, random.nextInt(7) - 3, random.nextInt(33) - 16);
				if (!l.isLoaded(p) || !l.getFluidState(p).is(FluidTags.WATER) || !l.getBlockState(p.above()).isAir())
					continue;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					BlockPos b = p.relative(d);
					BlockPos stand = l.getBlockState(b).isAir() ? b : b.above();
					if (l.getBlockState(stand).isAir() && l.getBlockState(stand.above()).isAir() && l.getBlockState(stand.below()).isFaceSturdy(l, stand.below(), Direction.UP)
							&& l.getFluidState(stand.below()).isEmpty()) {
						face = d.getOpposite().toYRot();
						Vec3 v = Vec3.atBottomCenterOf(stand);
						return v.add(Vec3.atLowerCornerOf(d.getNormal()).scale(0.6));
					}
				}
			}
			return null;
		}

		/** Стовбур дерева чи тин, об який почухатися боком. */
		@Nullable
		Vec3 rubSpot(ServerLevel l) {
			for (int i = 0; i < 20; i++) {
				BlockPos p = blockPosition().offset(random.nextInt(17) - 8, random.nextInt(3) - 1, random.nextInt(17) - 8);
				BlockState st = l.getBlockState(p);
				if (!st.is(BlockTags.LOGS) && !st.is(BlockTags.FENCES) && !st.is(SettlementContent.wattle))
					continue;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					BlockPos stand = p.relative(d, 1);
					if (l.getBlockState(stand).isAir() && l.getBlockState(stand.above()).isAir() && l.getBlockState(stand.below()).isFaceSturdy(l, stand.below(), Direction.UP)) {
						// стати боком до стовбура
						face = d.getClockWise().toYRot();
						return Vec3.atBottomCenterOf(stand).add(Vec3.atLowerCornerOf(d.getNormal()).scale(0.6));
					}
				}
			}
			return null;
		}
	}

	@Nullable
	LifeGoal life() {
		for (var w : goalSelector.getAvailableGoals())
			if (w.getGoal() instanceof LifeGoal g)
				return g;
		return null;
	}

	List<OxEntity> herd(double r) {
		return level().getEntitiesOfClass(OxEntity.class, getBoundingBox().inflate(r, 4, r), o -> o != this && o.getClass() == getClass() && o.isAlive() && o.cart == null && !o.isLeashed());
	}

	Vec3 spotNear(Vec3 c, double r) {
		for (int i = 0; i < 10; i++) {
			double a = random.nextDouble() * Mth.TWO_PI, d = r * (0.4 + 0.6 * random.nextDouble());
			BlockPos p = level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(c.x + Math.cos(a) * d, c.y, c.z + Math.sin(a) * d));
			if (Math.abs(p.getY() - c.y) < 4 && level().getFluidState(p.below()).isEmpty() && level().getBlockState(p).isAir())
				return Vec3.atBottomCenterOf(p);
		}
		return c;
	}

	/** Чумацький віл: розпрягли на ночівлю біля воза. */
	void releaseFromCart() {
		cart = null;
		getNavigation().stop();
		setPersistenceRequired();
	}

	void unhitched(CartEntity c) {
		cart = c.getUUID();
		called = false;
		setPersistenceRequired();
		LifeGoal g = life();
		if (g != null)
			g.begin(L_GRAZE, 100 + random.nextInt(140), OxModel.GRAZE);
	}

	// ---------------------------------------------------------------- як було

	@Override
	public boolean isFood(ItemStack st) {
		return st.is(Items.WHEAT);
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack st = player.getItemInHand(hand);
		if ((st.is(Items.HAY_BLOCK) || st.is(Items.WHEAT)) && getHealth() < getMaxHealth()) {
			if (!level().isClientSide) {
				heal(st.is(Items.HAY_BLOCK) ? 12 : 3);
				if (!player.getAbilities().instabuild)
					st.shrink(1);
				playSound(SoundEvents.GENERIC_EAT, 1F, 0.8F);
				if (level() instanceof ServerLevel sl)
					sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.2, getZ(), 5, 0.4, 0.3, 0.4, 0);
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (st.isEmpty() && !isBaby() && !level().isClientSide && player.isShiftKeyDown()) {
			player.displayClientMessage(Component.literal(cart != null ? "§7Чумацький віл відпочиває біля свого воза." : "§7Прив'яжи вола повідцем, підведи до воза й натисни на віз — запряжеш."),
					true);
			return InteractionResult.CONSUME;
		}
		if (cart != null && st.is(Items.LEAD))
			return InteractionResult.CONSUME; // чужий віл — не твій
		return super.mobInteract(player, hand);
	}

	@Override
	public boolean canBeLeashed(Player p) {
		return cart == null && super.canBeLeashed(p);
	}

	@Nullable
	@Override
	public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
		OxEntity c = SettlementContent.ox.create(level);
		if (c != null)
			c.setCoat(random.nextInt(10) == 0 ? coatFor(UUID.randomUUID(), 0) : other instanceof OxEntity o && random.nextBoolean() ? o.coat() : coat());
		return c;
	}

	@Override
	public float getVoicePitch() {
		return isBaby() ? 1.1F : 0.62F + random.nextFloat() * 0.08F;
	}

	@Override
	protected float getSoundVolume() {
		return 1.1F;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return lying() ? null : SoundEvents.COW_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.COW_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.COW_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.COW_STEP, 0.2F, 0.8F);
	}

	@Override
	public int getAmbientSoundInterval() {
		return 200;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		if (pen != null)
			t.putLong("Pen", pen.asLong());
		if (cart != null)
			t.putUUID("Cart", cart);
		t.putBoolean("Lying", lying());
		t.putInt("Coat", coat());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		pen = t.contains("Pen") ? BlockPos.of(t.getLong("Pen")) : null;
		cart = t.hasUUID("Cart") ? t.getUUID("Cart") : null;
		setLying(t.getBoolean("Lying"));
		if (t.contains("Coat"))
			setCoat(t.getInt("Coat"));
	}

	public void setPen(@Nullable BlockPos p) {
		pen = p;
	}

	@Nullable
	public BlockPos pen() {
		return pen;
	}

	/** Господар кличе: стати в at і дивитися на yaw (null — відпустити). */
	public void farmCall(@Nullable Vec3 at, float yaw) {
		farmAt = at;
		farmYaw = yaw;
		if (at == null)
			farmReady = false;
	}

	/** Стоїть на місці, повернутий як треба (можна класти ярмо). */
	public boolean farmReady() {
		return farmAt != null && farmReady;
	}

	/** Іти кудись самому (у загін після розпрягання, утікач — на волю). */
	public void sendTo(Vec3 to) {
		LifeGoal g = life();
		if (g != null)
			g.walk(to, L_GRAZE);
	}
}
