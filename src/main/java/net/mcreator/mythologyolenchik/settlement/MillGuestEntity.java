package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.Mth;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.Optional;
import java.util.List;
import java.util.ArrayList;

/**
 * Нечисть корчми «Млин»: приходить уночі (кожен — своєю ходою), гуляє за столами, а на світанку зникає.
 * Вид (kind) і що робить (act) синхронізуються з клієнтом — від них залежать модель і рухи.
 */
public class MillGuestEntity extends PathfinderMob {
	public static final int BOOTS = 0, SCARECROW = 1, CROW = 2, WITCH = 3, BROOM = 4, CYCLOPS = 5, PIGLET = 6, PIG = 7, BLACK = 8, SHAGGY = 9, HOST = 10, DULIA = 11,
			ROUND = 12, SHULER = 13, KINDS = 14;
	/** Мостовий троль — власна модель; поза KINDS, тож серед гостей млина не трапляється. */
	public static final int TROLL = 14;
	public static final int IDLE = 0, DRINK = 1, DICE = 2, SING = 3, DANCE = 4, LAUGH = 5, FLY = 6, SHUFFLE = 7,
			/** Опудало на городі: стоїть нерухомо на палі, руки розкинуті. */
			POST = 8,
			/** Сидить, звісивши ноги (біс на балці погаслого порталу). */
			SIT = 9,
			/** Лізе по стіні (мостовий троль): руки перехоплюють угорі, ноги шукають опору. */
			CLIMB = 10;

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(MillGuestEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(MillGuestEntity.class, EntityDataSerializers.INT);
	/** Наперстки (Thimbles): фаза | ставка<<4 | (вибір+1)<<8 | (де кулька+1)<<12; зерно тасування; коли почалась фаза; бочка. */
	private static final EntityDataAccessor<Integer> GAME = SynchedEntityData.defineId(MillGuestEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> GSEED = SynchedEntityData.defineId(MillGuestEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> GSTART = SynchedEntityData.defineId(MillGuestEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Optional<BlockPos>> TABLE = SynchedEntityData.defineId(MillGuestEntity.class,
			EntityDataSerializers.OPTIONAL_BLOCK_POS);
	/** Хто грає з шулером, чи шахрує він цього разу, чи вгадав гравець (лише на сервері). */
	@Nullable
	UUID thimbleOwner;
	boolean thimbleCheat, thimbleWin;

	private static final String[][] LINES = {{"(Чоботи тупнули — і стоять, наче чекають на когось.)"}, {"(Горщик рипнув і втупився в тебе жовтими очима.)", "Кар... ой, то не я."},
			{"Кар-р! Кар-р-р!"}, {"Хі-хі-хі! Свіжий гість!", "Сідай, сідай, чарку наллємо...", "Не лізь, бо в жабу оберну!"}, {"Хі-хі-хі!"},
			{"Що вилупився? Ока не бачив?", "Кидай кості, не бійся!"}, {"Рох! Рох! Моя черга!", "А в мене шістка!"}, {"Хрю-у... ще пива!", "Ой, гарно гуляємо!"},
			{"Ш-ш-ш... ти чий будеш?", "Не заважай, ми граємо.", "Ге-ге-ге..."}, {"Гей, налий йому!", "А ну, до танцю!"},
			{"Заходь, гостю, не стій на порозі — у нас усім раді. Аж до півнів.", "Пиво свіже, кості чесні... майже.", "Плату візьму потім. Не грошима."},
			{"Чого витріщився? Дулі не бачив?", "Сідай, поговоримо... Ге-ге."}, {"Хрю! Хрю-хрю!", "Ой, як мені весело!"},
			{"Ану, хто вгадає, де кулька?"}};

	/** Куди йти: точки по черзі (світові координати), остання — своє місце. */
	private final List<Vec3> way = new ArrayList<>();
	private int wi, finalAct = IDLE, stuck, lastDist = Integer.MAX_VALUE;
	@Nullable
	private Vec3 face;
	private boolean glide;
	private float glideSpeed = 0.3F;
	/** Швидкість ходи (опудало, що кидається назад на город, — удвічі швидше). */
	private double pace = 1.0;
	/**
	 * Точка маршруту, до якої йдуть прямо крізь двері — кроком, без навігатора. Відчинена стулка звужує отвір до 13/16
	 * блока, і широкі гості (біс, опудало, корчмар) терлися об неї й тупцяли на порозі. -1 — нема.
	 */
	private int doorway = -1, doorwayEnd = -1;
	private boolean through;

	/** Від точки from до точки to (включно) — прямо крізь двері. */
	void doorway(int from, int to) {
		doorway = from;
		doorwayEnd = to;
	}

	/** Хто з гостей на якому місці (індекс у Mill.SPOTS; -1 — без місця). */
	int spot = -1;

	public MillGuestEntity(EntityType<? extends MillGuestEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		setInvulnerable(true);
		setMaxUpStep(1.0F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 80);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(KIND, 0);
		entityData.define(ACT, IDLE);
		entityData.define(GAME, 0);
		entityData.define(GSEED, 0);
		entityData.define(GSTART, 0);
		entityData.define(TABLE, Optional.empty());
	}

	public int gamePhase() {
		return entityData.get(GAME) & 15;
	}

	public int gameStake() {
		return (entityData.get(GAME) >> 4) & 15;
	}

	public int gameChoice() {
		return ((entityData.get(GAME) >> 8) & 15) - 1;
	}

	public int gameBall() {
		return ((entityData.get(GAME) >> 12) & 15) - 1;
	}

	public int gameSeed() {
		return entityData.get(GSEED);
	}

	public int gameStart() {
		return entityData.get(GSTART);
	}

	void setGame(int phase, int stake, int choice, int ball, int seed, int start) {
		entityData.set(GSEED, seed);
		entityData.set(GSTART, start);
		entityData.set(GAME, phase | stake << 4 | (choice + 1) << 8 | (ball + 1) << 12);
	}

	/** Бочка, на якій шулер ганяє наперстки (null — не грає). */
	@Nullable
	public BlockPos table() {
		return entityData.get(TABLE).orElse(null);
	}

	void setTable(@Nullable BlockPos p) {
		entityData.set(TABLE, Optional.ofNullable(p));
	}

	public int kind() {
		return entityData.get(KIND);
	}

	public int act() {
		return entityData.get(ACT);
	}

	void setKind(int k) {
		entityData.set(KIND, k);
		refreshDimensions();
	}

	void setAct(int a) {
		entityData.set(ACT, a);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (KIND.equals(key))
			refreshDimensions();
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return switch (kind()) {
			case CROW -> EntityDimensions.scalable(0.4F, 0.4F);
			case BOOTS -> EntityDimensions.scalable(0.6F, 0.8F);
			case SCARECROW -> EntityDimensions.scalable(0.7F, 1.95F);
			case BROOM -> EntityDimensions.scalable(1.0F, 1.6F);
			case PIGLET -> EntityDimensions.scalable(0.6F, 0.95F);
			case ROUND -> EntityDimensions.scalable(0.8F, 1.45F);
			case HOST -> EntityDimensions.scalable(0.7F, 1.95F);
			case DULIA -> EntityDimensions.scalable(0.6F, 1.4F);
			case PIG, CYCLOPS -> EntityDimensions.scalable(0.7F, 1.4F);
			case TROLL -> EntityDimensions.scalable(1.1F, 2.2F);
			default -> EntityDimensions.scalable(0.6F, 1.6F);
		};
	}

	/** Маршрут: пішки (або летом) крізь ці точки; на останній — act, обличчям до face. */
	void route(List<Vec3> points, int act, @Nullable Vec3 face, boolean glide) {
		way.clear();
		way.addAll(points);
		wi = 0;
		doorway = -1;
		endThrough();
		finalAct = act;
		this.face = face;
		this.glide = glide;
		stuck = 0;
		lastDist = Integer.MAX_VALUE;
		if (glide) {
			noPhysics = true;
			setNoGravity(true);
			if (kind() == CROW)
				setAct(FLY);
		}
	}

	void glideSpeed(float s) {
		glideSpeed = s;
	}

	void pace(double p) {
		pace = p;
	}

	/** Після лету (стрибка через тин) — знову ходить ногами, з вагою. */
	void land() {
		glide = false;
		noPhysics = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
	}

	boolean arrived() {
		return wi >= way.size();
	}

	boolean atLastWaypoint() {
		return wi == way.size() - 1;
	}

	int waypoint() {
		return wi;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel l))
			return;
		if (WellDevil.owns(this)) {
			WellDevil.tick(this, l);
			return;
		}
		if (BridgeStyles.owns(this)) {
			BridgeStyles.tick(this, l);
			return;
		}
		if (HellGate.isDevil(this)) {
			HellGate.devilTick(this, l);
			return;
		}
		if (getPersistentData().contains("HutTale")) {
			net.mcreator.mythologyolenchik.hut.HutTales.guestTick(this, l);
			if (isRemoved())
				return;
		} else if (getPersistentData().getBoolean(WitchHunt.TAG)) {
			WitchHunt.guestTick(this, l);
			if (isRemoved())
				return;
		} else if (getPersistentData().getBoolean(VillageEvents.TAG)) {
			// гостем керує подія в селі (відьма, чорт, опудало), а не корчма
			VillageEvents.guestTick(this, l);
			if (isRemoved())
				return;
		} else if (tickCount % 40 == 7 && !Mill.night(l) && !getPersistentData().getBoolean("OlenchikEgg")) {
			poof();
			return;
		}
		if (kind() == SHULER)
			Thimbles.tick(this);
		if (glide && wi < way.size()) {
			Vec3 to = way.get(wi), d = to.subtract(position());
			double len = d.length();
			if (len <= glideSpeed) {
				setPos(to);
				setDeltaMovement(Vec3.ZERO);
				next(l);
			} else {
				Vec3 st = d.scale(glideSpeed / len);
				setPos(getX() + st.x, getY() + st.y, getZ() + st.z);
				float yaw = (float) (Mth.atan2(st.z, st.x) * Mth.RAD_TO_DEG) - 90F;
				setYRot(yaw);
				yBodyRot = yaw;
				yHeadRot = yaw;
			}
			return;
		}
		if (isPassenger() || wi >= way.size()) {
			if (wi >= way.size() && face != null && tickCount % 10 == 0) {
				getLookControl().setLookAt(face.x, getEyeY(), face.z);
				float yaw = (float) (Mth.atan2(face.z - getZ(), face.x - getX()) * Mth.RAD_TO_DEG) - 90F;
				setYRot(yaw);
				yBodyRot = yaw;
			}
			// гуляють: за столом то п'ють, то кості кидають, то співають
			if (wi >= way.size() && finalAct != DANCE && finalAct != IDLE && finalAct != SHUFFLE && finalAct != POST && kind() != CROW && kind() != HOST && random.nextInt(260) == 0)
				setAct(new int[] {DRINK, DICE, SING, LAUGH, DRINK}[random.nextInt(5)]);
			return;
		}
		Vec3 to = way.get(wi);
		double dx = to.x - getX(), dz = to.z - getZ(), h = Math.sqrt(dx * dx + dz * dz);
		if (doorway > 0 && wi >= doorway && wi <= doorwayEnd) {
			// поріг: рівно крізь отвір, звичайним кроком (ноги переставляє — ходова анімація йде від зсуву)
			if (!through) {
				through = true;
				noPhysics = true;
				setNoGravity(true);
				getNavigation().stop();
			}
			if (h < 0.15) {
				if (wi >= doorwayEnd)
					endThrough();
				next(l);
				return;
			}
			double sp = Math.min(0.11, h);
			setDeltaMovement(dx / h * sp, Mth.clamp(to.y - getY(), -0.1, 0.1), dz / h * sp);
			float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
			setYRot(yaw);
			yBodyRot = yaw;
			yHeadRot = yaw;
			return;
		}
		boolean beforeDoor = doorway > 0 && wi == doorway - 1;
		// перед порогом — тільки стоячи на рівні ґанку: інакше «рівний крок крізь двері» (без зіткнень) вів гостя крізь
		// землю чи поріг униз або вгору — і він провалювався біля дверей
		if (h < 0.7 && Math.abs(to.y - getY()) < (beforeDoor ? 0.6 : 1.6)) {
			next(l);
			return;
		}
		if (beforeDoor && h < 2.6 && Math.abs(to.y - getY()) < 0.6 && stuck >= 40) {
			// тупцяє біля ґанку (широкий, з вороною на голові) — останні кроки до порога прямо, звичайною ходою
			getNavigation().stop();
			getMoveControl().setWantedPosition(to.x, to.y, to.z, 1.0);
			return;
		}
		if (tickCount % 20 == 0) {
			getNavigation().moveTo(to.x, to.y, to.z, pace);
			int di = (int) (h * 4);
			if (di >= lastDist)
				stuck += 20;
			else
				stuck = 0;
			lastDist = Math.min(lastDist, di);
			// застряг надовго — і ніхто не бачить: опиняється далі по дорозі
			if (stuck > 400 && l.getNearestPlayer(getX(), getY(), getZ(), 24, false) == null
					&& l.getNearestPlayer(to.x, to.y, to.z, 24, false) == null) {
				moveTo(to.x, to.y, to.z, getYRot(), 0);
				getNavigation().stop();
				next(l);
			}
		}
	}

	private void endThrough() {
		if (!through)
			return;
		through = false;
		noPhysics = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
	}

	private void next(ServerLevel l) {
		wi++;
		stuck = 0;
		lastDist = Integer.MAX_VALUE;
		if (!getPersistentData().getBoolean(VillageEvents.TAG) && !getPersistentData().getBoolean(WitchHunt.TAG) && !getPersistentData().contains("HutTale"))
			Mill.reached(l, this, wi);
		if (wi >= way.size()) {
			getNavigation().stop();
			if (glide && kind() == CROW) {
				glide = false;
				noPhysics = false;
			}
			setAct(finalAct);
		}
	}

	@Override
	public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor w, net.minecraft.world.DifficultyInstance diff,
			net.minecraft.world.entity.MobSpawnType reason, @javax.annotation.Nullable net.minecraft.world.entity.SpawnGroupData data, @javax.annotation.Nullable CompoundTag tag) {
		net.minecraft.world.entity.SpawnGroupData out = super.finalizeSpawn(w, diff, reason, data, tag);
		if (reason == net.minecraft.world.entity.MobSpawnType.SPAWN_EGG) {
			// з яйця — будь-хто з нічних гостей, і вдень не розвіюється
			setKind(random.nextInt(KINDS));
			getPersistentData().putBoolean("OlenchikEgg", true);
			setPersistenceRequired();
		}
		return out;
	}

	// ---- для казок хатинки (пакет hut): створити гостя й керувати ним
	@javax.annotation.Nullable
	public static MillGuestEntity tale(ServerLevel l, int kind, Vec3 at, String tale) {
		MillGuestEntity g = SettlementContent.millGuest.create(l);
		if (g == null)
			return null;
		g.setKind(kind);
		g.moveTo(at.x, at.y, at.z, l.random.nextFloat() * 360F, 0);
		g.getPersistentData().putString("HutTale", tale);
		g.getPersistentData().putLong("Born", l.getGameTime());
		g.setPersistenceRequired();
		l.addFreshEntity(g);
		return g;
	}

	public void taleRoute(List<Vec3> points, int act, @javax.annotation.Nullable Vec3 face, boolean glide) {
		route(points, act, face, glide);
	}

	public void taleSpeed(float s) {
		glideSpeed(s);
	}

	public boolean taleArrived() {
		return arrived();
	}

	public void taleLand() {
		land();
	}

	public void talePoof() {
		poof();
	}

	/** Зникнути з димком. */
	void poof() {
		if (level() instanceof ServerLevel l) {
			l.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() / 2, getZ(), 18, 0.3, 0.4, 0.3, 0.02);
			l.sendParticles(ParticleTypes.SMOKE, getX(), getY() + getBbHeight() / 2, getZ(), 10, 0.3, 0.4, 0.3, 0.02);
			l.playSound(null, blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.5F, 1.4F);
		}
		ejectPassengers();
		stopRiding();
		discard();
	}

	@Override
	protected InteractionResult mobInteract(Player p, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND)
			return InteractionResult.PASS;
		if (p instanceof ServerPlayer sp && WellDevil.owns(this)) {
			WellDevil.talk(this, sp);
			return InteractionResult.SUCCESS;
		}
		if (p instanceof ServerPlayer sp && BridgeStyles.owns(this)) {
			BridgeStyles.talk(this, sp);
			return InteractionResult.SUCCESS;
		}
		if (p instanceof ServerPlayer hp && HellGate.isDevil(this)) {
			HellGate.talk(this, hp);
			return InteractionResult.SUCCESS;
		}
		if (kind() == SHULER && table() != null && arrived()) {
			InteractionResult result = Thimbles.click(this, p, hand, null);
			if (p instanceof ServerPlayer sp && result.consumesAction()) net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, this, false);
			return result;
		}
		if (p instanceof ServerPlayer sp && getPersistentData().contains("HutTale")) {
			net.mcreator.mythologyolenchik.hut.HutTales.guestTalk(this, sp);
			return InteractionResult.SUCCESS;
		}
		if (p instanceof ServerPlayer sp && getPersistentData().getBoolean(VillageEvents.TAG)) {
			net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, this, false);
			VillageEvents.talk(this, sp);
			return InteractionResult.SUCCESS;
		}
		if (p instanceof ServerPlayer sp && !getPersistentData().getBoolean(WitchHunt.TAG) && !getPersistentData().getBoolean("OlenchikEgg") && (kind() == HOST || kind() == ROUND)) {
			net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, this, false);
			if (kind() == HOST)
				Mill.hostTalk(sp, this);
			else
				Mill.debtTalk(sp, this);
			return InteractionResult.SUCCESS;
		}
		if (p instanceof ServerPlayer sp) {
			net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, this, false);
			String[] ls = LINES[Math.floorMod(kind(), LINES.length)];
			String nm = Component.translatable("entity.mythology_olenchik.mill_guest." + kind()).getString();
			sp.displayClientMessage(Component.literal("§5" + nm + "§7: §f" + ls[random.nextInt(ls.length)]), true);
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
			return super.hurt(src, amount);
		if (WitchHunt.isBoss(this))
			return WitchHunt.bossHurt(this, src, amount) && super.hurt(src, amount);
		if (src.getEntity() instanceof Player && !level().isClientSide && getPersistentData().getBoolean(VillageEvents.TAG))
			VillageEvents.hit(this);
		if (src.getEntity() instanceof Player && level() instanceof ServerLevel l && random.nextInt(2) == 0)
			l.sendParticles(ParticleTypes.SMOKE, getX(), getY() + getBbHeight() * 0.6, getZ(), 6, 0.2, 0.2, 0.2, 0.01);
		return false;
	}

	@Override
	public boolean isPushable() {
		return !glide && !getPersistentData().getBoolean(VillageEvents.TAG) && !getPersistentData().getBoolean(WitchHunt.TAG);
	}

	@Override
	public void die(DamageSource src) {
		if (WitchHunt.isBoss(this))
			WitchHunt.bossDied(this, src);
		super.die(src);
	}

	@Override
	public boolean causeFallDamage(float d, float m, DamageSource s) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public double getPassengersRidingOffset() {
		return kind() == SCARECROW ? 1.85 : super.getPassengersRidingOffset();
	}

	@Override
	protected void positionRider(Entity passenger, Entity.MoveFunction f) {
		if (kind() == SCARECROW) {
			// ворона сидить на горщику й гойдається разом зі стрибками
			float hop = Math.abs(Mth.sin(walkAnimation.position() * 0.5F)) * 0.37F * Math.min(1F, walkAnimation.speed() * 2F);
			f.accept(passenger, getX(), getY() + 1.88 + hop, getZ());
			return;
		}
		super.positionRider(passenger, f);
	}

	@Nullable
	@Override
	protected SoundEvent getAmbientSound() {
		return switch (kind()) {
			case WITCH -> SoundEvents.WITCH_CELEBRATE;
			case PIG, PIGLET, ROUND -> SoundEvents.PIG_AMBIENT;
			case CROW -> SoundEvents.PARROT_AMBIENT;
			case CYCLOPS, BLACK, SHAGGY -> SoundEvents.PIGLIN_AMBIENT;
			case TROLL -> SoundEvents.RAVAGER_AMBIENT;
			default -> null;
		};
	}

	@Override
	public float getVoicePitch() {
		return kind() == PIGLET ? 1.5F : kind() == CROW ? 0.7F : super.getVoicePitch();
	}

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putInt("Kind", kind());
		t.putInt("Act", act());
		t.putInt("Final", finalAct);
		t.putInt("Wi", wi);
		t.putInt("Spot", spot);
		t.putBoolean("Glide", glide);
		if (table() != null)
			t.putLong("Table", table().asLong());
		t.putFloat("GlideSpeed", glideSpeed);
		ListTag w = new ListTag();
		for (Vec3 v : way) {
			w.add(DoubleTag.valueOf(v.x));
			w.add(DoubleTag.valueOf(v.y));
			w.add(DoubleTag.valueOf(v.z));
		}
		t.put("Way", w);
		if (face != null) {
			t.putDouble("FX", face.x);
			t.putDouble("FZ", face.z);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		setKind(t.getInt("Kind"));
		setAct(t.getInt("Act"));
		finalAct = t.getInt("Final");
		wi = t.getInt("Wi");
		spot = t.contains("Spot") ? t.getInt("Spot") : -1;
		glide = t.getBoolean("Glide");
		setTable(t.contains("Table") ? BlockPos.of(t.getLong("Table")) : null);
		glideSpeed = t.contains("GlideSpeed") ? t.getFloat("GlideSpeed") : 0.3F;
		way.clear();
		ListTag w = t.getList("Way", Tag.TAG_DOUBLE);
		for (int i = 0; i + 2 < w.size(); i += 3)
			way.add(new Vec3(w.getDouble(i), w.getDouble(i + 1), w.getDouble(i + 2)));
		face = t.contains("FX") ? new Vec3(t.getDouble("FX"), 0, t.getDouble("FZ")) : null;
		if (glide && wi < way.size()) {
			noPhysics = true;
			setNoGravity(true);
		}
	}
}
