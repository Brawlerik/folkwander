package net.mcreator.mythologyolenchik.hut;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Вуж — один клас на двох.
 * <p>
 * <b>Хатній вуж</b> (є дім — серце хатинки): надвечір виповзає погрітися, на світанку ховається. Почастуєш молоком —
 * удача й прихильність хати; скривдиш — гнів бабусі, а вб'єш — і хата не подарує.
 * <p>
 * <b>Дикий вуж</b> ({@link #wild()}, ТЗ VII.2): живе біля води ({@link WildSnakes}). Вранці гріється на камені чи колоді,
 * повзе з короткими зупинками й висовує язик, плаває поверхнею й ненадовго пірнає. Полює на жаб і дрібну рибу:
 * підповзає, хапає впритул і довго ковтає (видно, як здобич іде тілом). Від людини тікає; загнаний у кут — шипить,
 * підводить голову, робить удаваний випад, а як не відступити — кусає без отрути. Інколи удає мертвого: перевертається
 * черевом догори з висолопленим язиком, а коли загроза мине — перевертається й відповзає. Ніколи не женеться за гравцем.
 * Лелека полює на диких вужів (StorkEntity).
 */
public class HutSnakeEntity extends PathfinderMob {
	private static final EntityDataAccessor<Boolean> WILD = SynchedEntityData.defineId(HutSnakeEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(HutSnakeEntity.class, EntityDataSerializers.INT);
	public static final int NONE = 0, BASK = 1, HISS = 2, LUNGE = 3, SWALLOW = 4, FEIGN = 5, DIVE = 6, STATES = 7;

	@Nullable
	private BlockPos home;
	private int fedCooldown, hissCooldown;
	// ---- дикий вуж
	private int stateT, pressure, decideT, chaseT, mealCooldown;
	@Nullable
	private UUID prey;
	/** клієнт: плавні переходи між станами */
	public final float[] blend = new float[STATES], blendO = new float[STATES];

	public HutSnakeEntity(EntityType<? extends HutSnakeEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
		setMaxUpStep(0.6F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 10);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(WILD, false);
		entityData.define(STATE, NONE);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this) {
			@Override
			public boolean canUse() {
				return state() != DIVE && super.canUse(); // пірнає — не спливає
			}
		});
		// поки вуж гріється, шипить, ковтає чи удає мертвого — інші цілі не смикають його з місця
		goalSelector.addGoal(0, new HoldGoal());
		goalSelector.addGoal(1, new PanicGoal(this, 1.7) {
			@Override
			public boolean canUse() {
				return state() != FEIGN && super.canUse();
			}
		});
		goalSelector.addGoal(2, new TemptGoal(this, 0.9, Ingredient.of(Items.MILK_BUCKET), false));
		goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 4.0F, 0.9, 1.25, e -> !(e instanceof Player p && (p.getMainHandItem().is(Items.MILK_BUCKET)
				|| p.getOffhandItem().is(Items.MILK_BUCKET))) && !e.isCrouching()));
		goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Fox.class, 6.0F, 1.0, 1.3));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6, 0.02F) {
			@Override
			public boolean canUse() {
				return state() == NONE && prey == null && super.canUse();
			}
		});
		goalSelector.addGoal(6, new RandomLookAroundGoal(this));
	}

	private final class HoldGoal extends Goal {
		HoldGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			int s = state();
			return s != NONE;
		}

		@Override
		public void start() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			if (state() != DIVE)
				getNavigation().stop();
			else if (getNavigation().isDone()) // під водою пливе вперед
				getMoveControl().setWantedPosition(getX() + Mth.sin(-getYRot() * Mth.DEG_TO_RAD) * 3, getY() - 1, getZ() + Mth.cos(getYRot() * Mth.DEG_TO_RAD) * 3, .8);
		}
	}

	public boolean wild() {
		return entityData.get(WILD);
	}

	public void makeWild() {
		entityData.set(WILD, true);
	}

	public int state() {
		return entityData.get(STATE);
	}

	private void setState(int s, int t) {
		entityData.set(STATE, s);
		stateT = t;
	}

	public float blend(int k, float pt) {
		return Mth.lerp(pt, blendO[k], blend[k]);
	}

	public void setHome(BlockPos heart) {
		home = heart.immutable();
		restrictTo(home, 10);
	}

	@Nullable
	public BlockPos home() {
		return home;
	}

	public boolean fed() {
		return fedCooldown > 0;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			System.arraycopy(blend, 0, blendO, 0, STATES);
			int s = state();
			for (int k = 0; k < STATES; k++)
				blend[k] = Mth.approach(blend[k], k == s ? 1 : 0, k == LUNGE ? .35F : k == FEIGN ? .07F : .1F);
			return;
		}
		if (fedCooldown > 0)
			fedCooldown--;
		if (hissCooldown > 0)
			hissCooldown--;
		if (!(level() instanceof ServerLevel sl))
			return;
		if (wild()) {
			wildTick(sl);
			return;
		}
		if (home != null && !hasRestriction())
			restrictTo(home, 10);
		if (tickCount % 20 != 5)
			return;
		long t = sl.getDayTime() % 24000;
		boolean homeless = home == null || sl.isLoaded(home) && !(sl.getBlockEntity(home) instanceof HutHeartBlockEntity);
		boolean morning = t < 11000 || t > 23000;
		Player near = sl.getNearestPlayer(this, 14);
		if ((morning || homeless || sl.isRaining()) && near == null) {
			discard(); // сховався під хату, у траву
			return;
		}
		if (morning && home != null && !getNavigation().isInProgress())
			getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.7);
		// хтось близько й без молока — сичить
		if (near != null && hissCooldown == 0 && distanceToSqr(near) < 9 && !near.getMainHandItem().is(Items.MILK_BUCKET)) {
			hissCooldown = 120 + random.nextInt(120);
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.CAT_HISS, SoundSource.NEUTRAL, 0.35F, 1.7F);
		}
	}

	// ------------------------------------------------------------------ дикий вуж

	private void wildTick(ServerLevel sl) {
		if (mealCooldown > 0)
			mealCooldown--;
		if (stateT > 0)
			stateT--;
		int s = state();
		Player near = tickCount % 10 == 0 ? sl.getNearestPlayer(getX(), getY(), getZ(), 24, p -> !p.isSpectator()) : null;
		// ховається на ніч і в дощ: зникає в щілині, коли ніхто не бачить
		if (tickCount % 40 == 0) {
			long t = sl.getDayTime() % 24000;
			boolean hide = t > 12500 && t < 23200 || sl.isRaining();
			Player any = sl.getNearestPlayer(this, 28);
			if (hide && (any == null || !sees(any)) && s != SWALLOW) {
				discard();
				return;
			}
			if (any == null && sl.getNearestPlayer(this, 96) == null) {
				discard();
				return;
			}
		}
		switch (s) {
			case BASK -> {
				if (stateT <= 0 || isInWater())
					setState(NONE, 0);
				if (near != null && distanceTo(near) < (near.isCrouching() ? 3 : 7))
					setState(NONE, 0); // сполохнули — тікає (AvoidEntityGoal)
			}
			case HISS -> {
				Player p = sl.getNearestPlayer(this, 6);
				if (p != null)
					getLookControl().setLookAt(p, 40, 40);
				if (stateT % 16 == 0)
					sl.playSound(null, this, SoundEvents.CAT_HISS, SoundSource.NEUTRAL, .5F, 1.6F + random.nextFloat() * .2F);
				if (stateT <= 0) {
					if (p != null && distanceTo(p) < 2.4)
						setState(LUNGE, 10);
					else {
						pressure = 0;
						setState(NONE, 0);
					}
				}
			}
			case LUNGE -> {
				if (stateT == 5) {
					Player p = sl.getNearestPlayer(this, 1.7);
					// перший раз — удаваний випад; тиснеш далі — легкий укус, без отрути
					if (p != null && pressure > 5 && !p.isCreative())
						p.hurt(damageSources().mobAttack(this), 1F);
					sl.playSound(null, this, SoundEvents.CAT_HISS, SoundSource.NEUTRAL, .7F, 1.4F);
				}
				if (stateT <= 0) {
					setState(NONE, 0);
					hissCooldown = 30;
				}
			}
			case SWALLOW -> {
				if (stateT % 20 == 0)
					sl.playSound(null, this, SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, .25F, .5F);
				if (stateT <= 0)
					setState(NONE, 0);
			}
			case FEIGN -> {
				// лежить догори черевом, поки хтось поруч; тоді — перевертається й тихо відповзає
				Player p = sl.getNearestPlayer(this, 6);
				if (p != null && stateT < 40 && stateT > 0 && random.nextInt(3) > 0)
					stateT += 20;
				if (stateT <= 0) {
					setState(NONE, 0);
					pressure = 0;
				}
			}
			case DIVE -> {
				if (isInWater()) {
					Vec3 d = getDeltaMovement();
					setDeltaMovement(d.x, Math.max(d.y - .02, -.08), d.z);
				}
				if (stateT <= 0 || !isInWater())
					setState(NONE, 0);
			}
			default -> {
			}
		}
		if (near != null && s != FEIGN && s != SWALLOW && s != HISS && s != LUNGE)
			corner(sl, near);
		if (state() != NONE)
			return;
		if (prey != null) {
			hunt(sl);
			return;
		}
		if (isInWater() && random.nextInt(240) == 0) {
			setState(DIVE, 30 + random.nextInt(40));
			return;
		}
		if (--decideT > 0 || getNavigation().isInProgress())
			return;
		decideT = 40 + random.nextInt(60);
		decide(sl);
	}

	private boolean sees(Player p) {
		Vec3 to = position().subtract(p.getEyePosition());
		return to.lengthSqr() < 16 * 16 || p.getViewVector(1F).dot(to.normalize()) > .3;
	}

	/** Загнаний у кут: гравець не відходить, а втекти не вдається. */
	private void corner(ServerLevel sl, Player p) {
		if (p.isCreative() && p.isCrouching())
			return;
		double d = distanceTo(p);
		if (d < 2.6 && !p.getMainHandItem().is(Items.MILK_BUCKET))
			pressure++;
		else if (d > 5)
			pressure = Math.max(0, pressure - 1);
		if (pressure >= 4 && hissCooldown == 0) {
			getNavigation().stop();
			if (pressure > 7 && random.nextInt(3) == 0) {
				setState(FEIGN, 140 + random.nextInt(160)); // удає мертвого
				sl.playSound(null, this, SoundEvents.SILVERFISH_STEP, SoundSource.NEUTRAL, .4F, .6F);
			} else
				setState(HISS, 28 + random.nextInt(16));
		}
	}

	private void decide(ServerLevel sl) {
		if (mealCooldown == 0 && findPrey(sl))
			return;
		long t = sl.getDayTime() % 24000;
		boolean warmTime = t > 0 && t < 9000 && !sl.isRaining();
		if (warmTime && !isInWater() && random.nextInt(t < 4000 ? 2 : 4) == 0 && sunnySpot(sl)) {
			setState(BASK, 300 + random.nextInt(500));
			return;
		}
		// інколи перепливає: іде до води, якщо вона поруч
		if (!isInWater() && random.nextInt(5) == 0) {
			BlockPos w = waterNear(sl, 8);
			if (w != null)
				getNavigation().moveTo(w.getX() + .5, w.getY() + 1, w.getZ() + .5, .7);
		} else if (isInWater() && random.nextInt(3) == 0) {
			BlockPos shore = shoreNear(sl, 10);
			if (shore != null)
				getNavigation().moveTo(shore.getX() + .5, shore.getY(), shore.getZ() + .5, .7);
		}
	}

	private boolean sunnySpot(ServerLevel sl) {
		BlockPos b = blockPosition();
		if (sl.getBrightness(net.minecraft.world.level.LightLayer.SKY, b) < 14)
			return false;
		BlockState under = sl.getBlockState(b.below());
		// теплий камінь, колода, гола земля — а в траві теж можна, але рідше
		return under.is(BlockTags.BASE_STONE_OVERWORLD) || under.is(BlockTags.LOGS) || under.is(BlockTags.DIRT) || random.nextInt(3) == 0;
	}

	@Nullable
	private BlockPos waterNear(ServerLevel sl, int r) {
		for (int i = 0; i < 24; i++) {
			BlockPos p = blockPosition().offset(random.nextInt(2 * r + 1) - r, random.nextInt(3) - 1, random.nextInt(2 * r + 1) - r);
			if (sl.getFluidState(p).is(FluidTags.WATER) && sl.getBlockState(p.above()).isAir())
				return p;
		}
		return null;
	}

	@Nullable
	private BlockPos shoreNear(ServerLevel sl, int r) {
		for (int i = 0; i < 24; i++) {
			BlockPos p = blockPosition().offset(random.nextInt(2 * r + 1) - r, random.nextInt(3) - 1, random.nextInt(2 * r + 1) - r);
			if (sl.getFluidState(p).isEmpty() && sl.getBlockState(p).isAir() && sl.getBlockState(p.below()).isSolid())
				return p;
		}
		return null;
	}

	/** Жаба поблизу (не остання на ділянці) або дрібна рибка, коли сам у воді. */
	private boolean findPrey(ServerLevel sl) {
		List<Frog> frogs = sl.getEntitiesOfClass(Frog.class, getBoundingBox().inflate(16), Frog::isAlive);
		Entity best = null;
		if (frogs.size() >= 2)
			for (Frog f : frogs)
				if (distanceToSqr(f) < 10 * 10 && (best == null || distanceToSqr(f) < distanceToSqr(best)))
					best = f;
		if (best == null && isInWater()) {
			List<AbstractFish> fish = sl.getEntitiesOfClass(AbstractFish.class, getBoundingBox().inflate(6), f -> f.isAlive() && f.getBbWidth() < .6F);
			if (fish.size() >= 2)
				best = fish.get(random.nextInt(fish.size()));
		}
		if (best == null)
			return false;
		prey = best.getUUID();
		chaseT = 240;
		return true;
	}

	private void hunt(ServerLevel sl) {
		Entity t = sl.getEntity(prey);
		if (t == null || !t.isAlive() || --chaseT <= 0) {
			prey = null;
			mealCooldown = 600; // не вдалося — перепочине
			return;
		}
		getLookControl().setLookAt(t, 30, 30);
		if (distanceTo(t) < 0.9 + t.getBbWidth() / 2) {
			// схопив упритул — і довго ковтає; здобич зникає в пащі, а не здалеку
			sl.sendParticles(ParticleTypes.SPLASH, t.getX(), t.getY() + .1, t.getZ(), 6, .15, .05, .15, 0);
			t.discard();
			prey = null;
			mealCooldown = 12000 + random.nextInt(12000); // ситий вуж полює рідко: жаби на ділянці лишаються
			getNavigation().stop();
			setState(SWALLOW, 90 + random.nextInt(40));
			sl.playSound(null, this, SoundEvents.FROG_HURT, SoundSource.NEUTRAL, .4F, 1.3F);
			return;
		}
		if (tickCount % 8 == 0)
			getNavigation().moveTo(t, distanceTo(t) < 3 ? 1.25 : .85); // підкрадається, останні кроки — кидок
	}

	// ------------------------------------------------------------------ взаємодія

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack st = player.getItemInHand(hand);
		if (!st.is(Items.MILK_BUCKET) || fedCooldown > 0)
			return super.mobInteract(player, hand);
		if (level() instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
			player.setItemInHand(hand, ItemUtils.createFilledResult(st, player, new ItemStack(Items.BUCKET)));
			fedCooldown = 2400;
			pressure = 0;
			setState(NONE, 0);
			getNavigation().stop();
			getLookControl().setLookAt(player, 30F, 30F);
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 0.5F, 1.5F);
			Vec3 m = position();
			sl.sendParticles(ParticleTypes.HEART, m.x, m.y + 0.4, m.z, 3, 0.3, 0.1, 0.3, 0);
			HutOutings.snakeFed(sl, this, sp);
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean r = super.hurt(source, amount);
		if (r && !level().isClientSide && isAlive() && level() instanceof ServerLevel sl) {
			if (source.getEntity() instanceof Player p)
				HutOutings.snakeHurt(sl, this, p, false);
			// дикий вуж від удару часто «помирає» напоказ
			if (wild() && state() != FEIGN && random.nextInt(3) == 0)
				setState(FEIGN, 160 + random.nextInt(160));
			else if (state() == FEIGN)
				setState(NONE, 0);
		}
		return r;
	}

	@Override
	public void die(DamageSource source) {
		if (!level().isClientSide && source.getEntity() instanceof Player p && level() instanceof ServerLevel sl)
			HutOutings.snakeHurt(sl, this, p, true);
		super.die(source);
	}

	@Override
	public boolean removeWhenFarAway(double dist) {
		return true;
	}

	@Override
	public boolean canBeLeashed(Player p) {
		return false;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		// повзе безшелесно
	}

	@Override
	@Nullable
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.SILVERFISH_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SILVERFISH_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return 0.5F;
	}

	@Override
	public float getVoicePitch() {
		return 0.6F;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return false;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null)
			tag.putLong("Home", home.asLong());
		tag.putInt("Fed", fedCooldown);
		tag.putBoolean("Wild", wild());
		tag.putInt("Meal", mealCooldown);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("Home"))
			setHome(BlockPos.of(tag.getLong("Home")));
		fedCooldown = tag.getInt("Fed");
		if (tag.getBoolean("Wild"))
			makeWild();
		mealCooldown = tag.getInt("Meal");
	}

	/** Для LivingEntity без цілі — щоб не ганявся: вуж ніколи не атакує сам. */
	@Override
	public void setTarget(@Nullable LivingEntity t) {
	}
}
