package net.mcreator.mythologyolenchik.forest;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.Mth;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.client.model.LisovykModel;

import javax.annotation.Nullable;

import java.util.UUID;

/**
 * Лісовик — і всі, хто має його будову: Господар, сторож, старий-мандрівник, моховики, люди в лісі (селянин, мисливець,
 * браконьєр, лісничий), а також тінь, примари-спогади, двійник гравця й очі між стовбурами. Що він робить, задає роль:
 * кожна роль — невеликий сценарій. Ролі-«з'яви» (тінь, визирання, налякування…) тимчасові: виконавши своє, істота
 * відходить у хащі й зникає лише тоді, коли гравець її не бачить, — без переносів на очах.
 */
public class LisovykEntity extends PathfinderMob {
	// ---------------- ролі
	public static final int R_IDLE = 0, R_PEEK = 1, R_SHADOW = 2, R_STARE = 3, R_SCARE = 4, R_CHASE = 5, R_BLOCK = 6, R_TRAVELER = 7, R_BEAST = 8, R_HOST = 9,
			R_FIGHT = 10, R_GUIDE = 11, R_REST = 12, R_GATHER = 13, R_MASTER = 14, R_GUARD = 15, R_LOST = 16, R_POACHER = 17, R_PUNISHED = 18, R_FALSE_GUIDE = 19,
			R_SELF = 20, R_MEMORY = 21, R_EYES = 22, R_FORESTER = 23, R_CRAFTER = 24, R_MOKHOVYK = 25, R_WATCH = 26, R_CHUMAK = 27, R_MASTER_WALK = 28, R_HELPER = 29,
			R_RIVAL = 30, R_GIANT = 31, R_FOLLOW = 32;
	// ---------------- прапорці
	public static final int F_STAFF = 1, F_FROZEN = 2, F_SILHOUETTE = 4, F_GHOST = 8, F_EYES = 16, F_SHADOW = 32, F_FADING = 64, F_SELF = 128,
			/** Тікає, щоб зникнути: від першого кроку втечі поволі тане аж до зникнення. */
			F_FLEEING = 256;

	private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(LisovykEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_POSE = SynchedEntityData.defineId(LisovykEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ROLE = SynchedEntityData.defineId(LisovykEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_FLAGS = SynchedEntityData.defineId(LisovykEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(LisovykEntity.class, EntityDataSerializers.FLOAT);

	// ---------------- клієнт: плавні переходи
	private final float[] blend = new float[LisovykModel.POSES], blendO = new float[LisovykModel.POSES];
	private float size = 1, sizeO = 1, fade = 1, fadeO = 1, glow = 1, glowO = 1;
	private int fleeAge;
	private float frozenAge = -1;

	// ---------------- сервер: сценарій
	@Nullable
	public UUID subject;
	public long forestKey = Long.MIN_VALUE;
	public int timer, phase, life = 1200, variant, relocations;
	@Nullable
	public BlockPos anchor, dest;
	@Nullable
	public Vec3 from, to;
	public String site = "";
	/** Супутники сцени (воли чумака тощо) — йдуть разом із ним. */
	public final java.util.List<UUID> companions = new java.util.ArrayList<>();
	/** Скільки тиків гравець дивиться прямо на нього. */
	private int watched;
	/** Скільки тіків поспіль гравець його роздивляється (довго на виду лісовик не стоїть). */
	private int stared;
	/** Підказку «заговори» вже показано. */
	boolean talkHinted;
	private boolean leaving, stale;
	private MeleeAttackGoal melee;
	private int prevRole = -1;

	public LisovykEntity(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		xpReward = 0;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.FOLLOW_RANGE, 48)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.ARMOR, 4).add(Attributes.ATTACK_KNOCKBACK, 1.2);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_LOOK, 0);
		entityData.define(DATA_POSE, -1);
		entityData.define(DATA_ROLE, R_IDLE);
		entityData.define(DATA_FLAGS, 0);
		entityData.define(DATA_SIZE, 1.1F);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(4, new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this, true) {
			@Override public boolean canUse() {
				return (role() == R_CRAFTER || role() == R_FORESTER) && super.canUse();
			}
		});
	}

	// ================================================================ доступ для моделі й рендерера

	public int look() {
		return entityData.get(DATA_LOOK);
	}

	public int role() {
		return entityData.get(DATA_ROLE);
	}

	public int flags() {
		return entityData.get(DATA_FLAGS);
	}

	public boolean flag(int f) {
		return (flags() & f) != 0;
	}

	public boolean hasStaff() {
		return flag(F_STAFF);
	}

	public boolean frozen() {
		return flag(F_FROZEN);
	}

	public float frozenAge() {
		return frozenAge < 0 ? tickCount : frozenAge;
	}

	public boolean isSilhouette() {
		return flag(F_SILHOUETTE);
	}

	public boolean isGhost() {
		return flag(F_GHOST);
	}

	public boolean isEyesOnly() {
		return flag(F_EYES);
	}

	public boolean isSelfDouble() {
		return flag(F_SELF);
	}

	/** Тінь відкидають лише люди; лісовик і його подоби — ні (так його й розпізнають). */
	public boolean castsShadow() {
		return flag(F_SHADOW);
	}

	public float blend(int k, float pt) {
		return Mth.lerp(pt, blendO[k], blend[k]);
	}

	public float size(float pt) {
		return Mth.lerp(pt, sizeO, size);
	}

	public float fade(float pt) {
		return Mth.lerp(pt, fadeO, fade);
	}

	public float eyeGlow(float pt) {
		return Mth.lerp(pt, glowO, glow);
	}

	// ================================================================ налаштування (сервер)

	public LisovykEntity setLook(int l) {
		entityData.set(DATA_LOOK, l);
		boolean human = l == LisovykModel.LOOK_PEASANT || l == LisovykModel.LOOK_HUNTER || l == LisovykModel.LOOK_POACHER;
		setFlag(F_SHADOW, human);
		return this;
	}

	public LisovykEntity setPoseId(int p) {
		if (entityData.get(DATA_POSE) != p)
			entityData.set(DATA_POSE, p);
		return this;
	}

	public int poseId() {
		return entityData.get(DATA_POSE);
	}

	public LisovykEntity setRole(int r) {
		entityData.set(DATA_ROLE, r);
		timer = 0;
		phase = 0;
		leaving = false;
		return this;
	}

	public LisovykEntity setFlag(int f, boolean on) {
		int v = flags();
		int n = on ? v | f : v & ~f;
		if (n != v)
			entityData.set(DATA_FLAGS, n);
		return this;
	}

	public LisovykEntity setSize(float s) {
		entityData.set(DATA_SIZE, s);
		return this;
	}

	public float sizeTarget() {
		return entityData.get(DATA_SIZE);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DATA_SIZE.equals(key))
			refreshDimensions();
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		float s = entityData.get(DATA_SIZE);
		return super.getDimensions(pose).scale(s);
	}

	public static LisovykEntity spawn(ServerLevel level, Vec3 at, int role, int look, @Nullable Player subject) {
		LisovykEntity e = ForestContent.lisovyk.create(level);
		if (e == null)
			return null;
		e.moveTo(at.x, at.y, at.z, subject != null ? facing(at, subject.position()) : level.random.nextFloat() * 360, 0);
		e.yHeadRot = e.yBodyRot = e.getYRot();
		e.setLook(look);
		e.setRole(role);
		if (subject != null)
			e.subject = subject.getUUID();
		HiddenForests.Forest f = Deception.forestAt(level, BlockPos.containing(at));
		if (f != null)
			e.forestKey = f.key;
		level.addFreshEntity(e);
		return e;
	}

	static float facing(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90F;
	}

	/** Чи тимчасова це з'ява (зникає після сценарію й не зберігається на постійно). */
	public boolean transientRole() {
		int r = role();
		if ("rest".equals(site) && r == R_FIGHT) return false;
		return !(r == R_MASTER || r == R_GUARD || r == R_FORESTER || r == R_CRAFTER || r == R_MOKHOVYK || r == R_REST || r == R_IDLE && !site.isEmpty());
	}

	public String speakerName() {
		return switch (role()) {
			case R_MASTER, R_MASTER_WALK -> "Господар лісів";
			case R_GUARD -> "Сторож";
			case R_FORESTER -> "Лісничий";
			case R_CRAFTER -> hasCustomName() ? getCustomName().getString() : "Майстер";
			case R_MOKHOVYK -> "Моховик";
			case R_TRAVELER -> "Старий";
			case R_LOST -> "Селянин";
			case R_POACHER -> "Браконьєр";
			case R_PUNISHED -> look() == LisovykModel.LOOK_HUNTER ? "Мисливець" : "Дроворуб";
			case R_CHUMAK -> "Чумак";
			default -> "Лісовик";
		};
	}

	/** Сказати гравцеві (чат), видно лише тим, хто поруч. */
	public void say(@Nullable Player p, String text) {
		Component c = Component.literal("§2" + speakerName() + "§r: " + text);
		if (p != null)
			p.sendSystemMessage(c);
		else
			for (Player q : level().players())
				if (q.distanceToSqr(this) < 32 * 32)
					q.sendSystemMessage(c);
	}

	// ================================================================ тік

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide)
			clientAnim();
	}

	private void clientAnim() {
		System.arraycopy(blend, 0, blendO, 0, blend.length);
		int pose = entityData.get(DATA_POSE);
		for (int k = 0; k < blend.length; k++) {
			float target = k == pose ? 1 : 0;
			float sp = k == LisovykModel.HIDE || k == LisovykModel.LAUGH ? 0.16F : k == LisovykModel.LOOM ? 0.05F : 0.09F;
			blend[k] += Mth.clamp(target - blend[k], -sp, sp);
		}
		sizeO = size;
		float st = entityData.get(DATA_SIZE);
		// рост велетнем — повільно й важко, зменшення — швидше
		size += Mth.clamp(st - size, -0.06F, st > size ? 0.035F : 0.06F);
		if (tickCount < 2)
			sizeO = size = st;
		if (tickCount < 2 && (flag(F_SILHOUETTE) || isGhost() || flag(F_EYES))) fade = 0;
		fadeO = fade;
		fleeAge = flag(F_FLEEING) ? fleeAge + 1 : 0;
		float ft = flag(F_FADING) ? 0 : flag(F_FLEEING) ? Math.max(0.18F, 1 - fleeAge / 80F) : 1;
		fade += Mth.clamp(ft - fade, -0.05F, 0.08F);
		glowO = glow;
		// очі розгораються в темряві й гаснуть удень
		float dark = 1 - level().getMaxLocalRawBrightness(blockPosition()) / 15F;
		glow += (Mth.clamp(0.35F + dark, 0.35F, 1F) - glow) * 0.05F;
		if (frozen()) {
			if (frozenAge < 0)
				frozenAge = tickCount;
		} else
			frozenAge = -1;
		if (isGhost() && random.nextInt(6) == 0)
			level().addParticle(ParticleTypes.WHITE_ASH, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.01, 0);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		ServerLevel level = (ServerLevel) level();
		if (stale && transientRole()) {
			removeCompanions(level);
			discard();
			return;
		}
		timer++;
		int r = role();
		if (r != prevRole) {
			onRoleChanged(prevRole, r);
			prevRole = r;
		}
		if (r == R_MASTER && ForestDuel.controls(this)) return;
		if (transientRole() && --life <= 0 && !leaving)
			leave();
		ServerPlayer p = subjectPlayer(level);
		if (leaving) {
			tickLeaving(level, p);
			return;
		}
		if (p != null && lurker(r)) {
			if (lookedAt(p, this, 0.94)) {
				if (++stared > (r == R_STARE ? 70 : r == R_WATCH ? 90 : r == R_FOLLOW ? 30 : 50)) {
					stared = 0;
					Deception.play(level, position().add(0, 1, 0), ForestContent.rustle, 0.7F, 1.1F + random.nextFloat() * 0.2F);
					leave();
					return;
				}
			} else
				stared = Math.max(0, stared - 2);
		}
		if (p != null && timer % 20 == 0)
			ForestTalkRules.beckon(level, this, p);
		if (p != null && (r == R_FIGHT || r == R_CHASE || r == R_SCARE || r == R_BLOCK || r == R_GIANT || r == R_WATCH)) {
			var forest = Deception.forestAt(level, p.blockPosition());
			if (forest != null && Deception.nearPlace(forest, HiddenForests.Trails.P_SAFE_GLADE, p, 14)) {
				leave();
				return;
			}
		}

		if (frozen()) {
			getNavigation().stop();
			return;
		}
		switch (r) {
			case R_PEEK -> tickPeek(level, p);
			case R_SHADOW, R_MASTER_WALK -> tickWalkAcross(level, p);
			case R_STARE -> tickStare(level, p);
			case R_SCARE -> tickScare(level, p);
			case R_CHASE -> tickChase(level, p);
			case R_BLOCK, R_GIANT -> tickBlock(level, p);
			case R_TRAVELER, R_HOST, R_HELPER -> tickHost(level, p);
			case R_BEAST -> tickBeast(level, p);
			case R_FIGHT -> tickFight(level, p);
			case R_GUIDE, R_FALSE_GUIDE -> tickGuide(level, p);
			case R_REST -> tickRest(level, p);
			case R_GATHER -> tickGather(level, p);
			case R_MASTER, R_GUARD -> tickKeeper(level, p);
			case R_LOST -> tickLost(level, p);
			case R_FOLLOW -> tickFollow(level, p);
			case R_POACHER -> tickPoacher(level, p);
			case R_PUNISHED -> tickPunished(level, p);
			case R_SELF -> tickSelf(level, p);
			case R_MEMORY -> tickMemory(level, p);
			case R_EYES -> tickEyes(level, p);
			case R_FORESTER, R_CRAFTER, R_MOKHOVYK, R_IDLE -> tickResident(level, p);
			case R_CHUMAK -> tickChumak(level, p);
			case R_WATCH -> tickWatch(level, p);
			case R_RIVAL -> tickRival(level, p);
			default -> {
			}
		}
	}

	private void onRoleChanged(int from, int r) {
		if (getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation navigation)
			navigation.setCanOpenDoors(r == R_CRAFTER || r == R_FORESTER);
		if (melee != null) {
			goalSelector.removeGoal(melee);
			melee = null;
		}
		setTarget(null);
		if (r == R_FIGHT || r == R_POACHER && phase == 9) {
			melee = new MeleeAttackGoal(this, 1.3, true);
			goalSelector.addGoal(2, melee);
		}
		noPhysics = r == R_SHADOW || r == R_MASTER_WALK || r == R_MEMORY || r == R_EYES;
		setNoGravity(noPhysics);
		setInvulnerable(r == R_MASTER || r == R_SHADOW || r == R_MASTER_WALK || r == R_MEMORY || r == R_EYES || r == R_SELF);
	}

	@Nullable
	ServerPlayer subjectPlayer(ServerLevel level) {
		if (subject != null && level.getPlayerByUUID(subject) instanceof ServerPlayer sp && sp.isAlive() && sp.distanceToSqr(this) < 160 * 160)
			return sp;
		Player n = level.getNearestPlayer(this, 48);
		return n instanceof ServerPlayer sp && !sp.isSpectator() ? sp : null;
	}

	// ================================================================ допоміжне

	/** Гравець дивиться прямо на нього й бачить (не крізь стовбур). */
	static boolean lookedAt(Player p, Entity e, double cos) {
		Vec3 d = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
		double l = d.length();
		if (l > 64 || l < 0.1)
			return false;
		return p.getViewVector(1).dot(d.scale(1 / l)) > cos && p.hasLineOfSight(e);
	}

	/** Ролі, в яких лісовик лише підглядає: такі не стоять довго під прямим поглядом. */
	static boolean lurker(int r) {
		return r == R_PEEK || r == R_STARE || r == R_WATCH || r == R_EYES || r == R_FOLLOW;
	}

	/** Між очима гравця й точкою є непрозорий блок (стовбур, кущ, схил). */
	static boolean covered(ServerLevel level, Player p, Vec3 at) {
		var hit = level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), at, net.minecraft.world.level.ClipContext.Block.VISUAL,
				net.minecraft.world.level.ClipContext.Fluid.NONE, p));
		return hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS && hit.getLocation().distanceToSqr(at) > 0.8;
	}

	/** Найближча схованка від погляду: за стовбуром чи кущем, у бік від гравця. */
	@Nullable
	BlockPos coverFrom(ServerLevel level, Player p) {
		Vec3 away = position().subtract(p.position());
		away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : new Vec3(away.x, 0, away.z).normalize();
		BlockPos best = null;
		double bestD = 1e9;
		for (int i = 0; i < 18; i++) {
			double a = (random.nextDouble() - 0.5) * 2.4;
			double d = 5 + random.nextDouble() * 11;
			Vec3 dir = away.yRot((float) a);
			Vec3 c = position().add(dir.scale(d));
			BlockPos g = Apparitions.ground(level, c.x, c.z);
			if (g == null || Math.abs(g.getY() - getBlockY()) > 4)
				continue;
			Vec3 head = Vec3.atBottomCenterOf(g).add(0, 1.6, 0);
			if (!covered(level, p, head) || !covered(level, p, head.add(0, -1, 0)))
				continue;
			double score = d + head.distanceTo(p.getEyePosition()) * -0.15;
			if (score < bestD) {
				bestD = score;
				best = g;
			}
		}
		return best;
	}

	/** Чи не бачить жоден гравець поблизу. */
	boolean unseenByAll(ServerLevel level) {
		for (Player q : level.players()) {
			if (q.isSpectator())
				continue;
			double d = q.distanceTo(this);
			if (d > 40)
				continue;
			HiddenForests.Forest f = Deception.forestAt(level, q.blockPosition());
			double fog = f == null ? 200 : f.master ? 26 : 38;
			if (d > fog)
				continue;
			if (Deception.unseen(q, blockPosition().above(), 999) || !q.hasLineOfSight(this))
				continue;
			return false;
		}
		return true;
	}

	void lookAtPlayer(Player p) {
		getLookControl().setLookAt(p, 30, 30);
	}

	void faceTo(Vec3 at) {
		float y = facing(position(), at);
		setYRot(y);
		yBodyRot = y;
		yHeadRot = y;
	}

	boolean moveTo(Vec3 at, double speed) {
		return getNavigation().moveTo(at.x, at.y, at.z, speed);
	}

	static Vec3 surface(ServerLevel level, double x, double z) {
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
		return new Vec3(x, y, z);
	}

	/** Відійти в хащі й зникнути, щойно ніхто не бачить. */
	public void leave() {
		if (leaving)
			return;
		leaving = true;
		timer = 0;
		setTarget(null);
		if (melee != null) {
			goalSelector.removeGoal(melee);
			melee = null;
		}
		ServerLevel level = (ServerLevel) level();
		if (!transientRole()) {
			if (anchor == null) anchor = blockPosition();
			dest = anchor;
			if (role() == R_REST && anchor.closerToCenterThan(position(), 3)) {
				Player watcher = level.getNearestPlayer(this, 24);
				if (watcher != null) {
					Vec3 away = position().subtract(watcher.position()).multiply(1, 0, 1).normalize().scale(10);
					BlockPos refuge = Apparitions.ground(level, getX() + away.x, getZ() + away.z);
					if (refuge != null) dest = refuge;
				}
			}
			return;
		}
		setFlag(F_FLEEING, true);
		Player p = level.getNearestPlayer(this, 64);
		if (p != null && !noPhysics) {
			BlockPos cover = coverFrom(level, p);
			if (cover != null) {
				dest = cover;
				return;
			}
		}
		Vec3 away;
		if (p != null) {
			Vec3 d = position().subtract(p.position());
			d = d.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : new Vec3(d.x, 0, d.z).normalize();
			away = position().add(d.scale(24));
		} else
			away = position().add(random.nextGaussian() * 16, 0, random.nextGaussian() * 16);
		dest = BlockPos.containing(surface(level, away.x, away.z));
	}

	private void tickLeaving(ServerLevel level, @Nullable ServerPlayer p) {
		if (!transientRole()) {
			if (timer < 100 && !anchor.equals(dest)) {
				if (timer % 20 == 1) moveTo(Vec3.atBottomCenterOf(dest), 1.12);
				setPoseId(LisovykModel.RUN);
				return;
			}
			if (anchor.closerToCenterThan(position(), 2)) {
				getNavigation().stop();
				leaving = false;
				timer = 0;
				setPoseId(-1);
				if ("rest".equals(site) && role() == R_FIGHT) {
					setRole(R_REST);
					phase = 0;
					setFlag(F_STAFF, false);
					setHealth(getMaxHealth());
				}
			} else if (timer % 20 == 1) {
				boolean walked = moveTo(Vec3.atBottomCenterOf(anchor), .85);
				if (!walked && unseenByAll(level) && level.isLoaded(anchor)
						&& level.players().stream().allMatch(viewer -> viewer.isSpectator()
						|| Deception.unseen(viewer, anchor.above(), Deception.fogFor(viewer)))) {
					teleportTo(anchor.getX() + .5, anchor.getY(), anchor.getZ() + .5);
				}
			}
			return;
		}
		if (role() == R_CHUMAK && timer % 15 == 1) {
			Vec3 direction = getLookAngle();
			for (int i = 0; i < companions.size(); i++) {
				if (!(level.getEntity(companions.get(i)) instanceof Mob ox)) continue;
				boolean cart = ox instanceof net.mcreator.mythologyolenchik.settlement.CartEntity;
				Vec3 step = cart ? position().subtract(direction.scale(3.5)) : position().add(
						direction.x * 1.3 - direction.z * (i == 0 ? 1.1 : -1.1), 0,
						direction.z * 1.3 + direction.x * (i == 0 ? 1.1 : -1.1));
				BlockPos ground = Apparitions.ground(level, step.x, step.z);
				if (ground != null) ox.getNavigation().moveTo(step.x, ground.getY(), step.z, cart ? .92 : 1.05);
			}
		}
		if (noPhysics) {
			// примари й тіні тануть
			setFlag(F_FADING, true);
			if (timer > 30)
				discard();
			return;
		}
		if (getPoseIdIsStatic())
			setPoseId(isSmallFolk() ? -1 : LisovykModel.RUN);
		if (dest != null && timer % 10 == 1)
			moveTo(Vec3.atBottomCenterOf(dest), isSmallFolk() ? 1.35 : 1.6);
		boolean gone = unseenByAll(level);
		// дійшов до схованки, а його й далі видно — шукає наступну, ще далі
		if (!gone && p != null && dest != null && timer % 20 == 0 && (getNavigation().isDone() || dest.closerToCenterThan(position(), 1.5))) {
			BlockPos next = coverFrom(level, p);
			if (next != null)
				dest = next;
		}
		if (gone && (timer > 10 || p == null) && companions.stream().allMatch(id -> {
			Entity companion = level.getEntity(id);
			return companion == null || level.players().stream().allMatch(viewer -> viewer.isSpectator()
					|| Deception.unseen(viewer, companion.blockPosition().above(), Deception.fogFor(viewer)));
		})) {
			removeCompanions(level);
			discard();
			return;
		}
		if (timer > 260 && role() != R_CHUMAK && (p == null || p.distanceTo(this) > 14 || !lookedAt(p, this, 0.9))) {
			// не вдалося сховатися — тане в тумані, але лише далеко або краєм ока, не просто перед гравцем
			setFlag(F_FADING, true);
			if (timer > 290)
				discard();
		} else if (timer > 600 && role() != R_CHUMAK) {
			setFlag(F_FADING, true);
			if (timer > 640)
				discard();
		}
	}

	private boolean getPoseIdIsStatic() {
		int pz = poseId();
		return pz != LisovykModel.RUN && pz != LisovykModel.BEAST;
	}

	boolean isSmallFolk() {
		return look() == LisovykModel.LOOK_MOKHOVYK || castsShadow();
	}

	// ================================================================ ролі

	/** I.2: визирає з-за стовбура; ховається, якщо гравець дивиться прямо; часом перебігає до іншого дерева. */
	private void tickPeek(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null) {
			leave();
			return;
		}
		lookAtPlayer(p);
		if (phase == 3) {
			if (getNavigation().isDone() || timer > 105) {
				phase = 0;
				timer = 0;
				watched = 0;
			}
			return;
		}
		if (phase == 0) {
			getNavigation().stop();
			setPoseId(LisovykModel.PEEK);
			if (lookedAt(p, this, 0.975))
				watched++;
			else
				watched = Math.max(0, watched - 1);
			if (watched > 5 || distanceTo(p) < 8) {
				phase = 1;
				timer = 0;
				setPoseId(LisovykModel.HIDE);
				Deception.play(level, position().add(0, 1, 0), ForestContent.rustle, 0.8F, 1.2F);
			} else if (timer > 200 + variant)
				phase = 2;
		} else if (phase == 1) {
			// ховається за стовбур (з протилежного від гравця боку)
			if (timer == 6) {
				Vec3 d = position().subtract(p.position());
				d = new Vec3(d.x, 0, d.z).normalize();
				moveTo(position().add(d.scale(3)), 1.4);
			}
			if (timer > 30)
				phase = 2;
		} else {
			// перебігає до наступного дерева або зникає
			if (relocations < 3 && unseenByAll(level)) {
				BlockPos tree = Apparitions.trunkNear(level, p, 10, 18);
				if (tree != null) {
					if (!moveTo(Vec3.atBottomCenterOf(tree), 1.25)) {
						leave();
						return;
					}
					relocations++;
					setPoseId(LisovykModel.RUN);
					anchor = tree;
					phase = 3;
					timer = 0;
					return;
				}
			}
			leave();
		}
	}

	/** I.5 / II.27 / II.40: велетенська тінь (або сам Господар) проходить між деревами. */
	private void tickWalkAcross(ServerLevel level, @Nullable ServerPlayer p) {
		if (to == null) {
			leave();
			return;
		}
		Vec3 d = to.subtract(position());
		Vec3 flat = new Vec3(d.x, 0, d.z);
		if (flat.length() < 1.5 || timer > 900) {
			leave();
			return;
		}
		double speed = role() == R_MASTER_WALK ? 0.09 : 0.14;
		Vec3 step = flat.normalize().scale(speed);
		double gy = surface(level, getX() + step.x, getZ() + step.z).y;
		setDeltaMovement(step.x, Mth.clamp(gy - getY(), -0.3, 0.3), step.z);
		faceTo(to);
		if (role() == R_MASTER_WALK && timer % 10 == 0)
			ForestStory.masterPasses(level, this);
	}

	/** II.3: мовчки дивиться; жестом велить повертатися; при наближенні відходить. */
	private void tickStare(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null || distanceTo(p) < 10) {
			leave();
			return;
		}
		lookAtPlayer(p);
		double d = distanceTo(p);
		int stop = Math.max(12, variant);
		if (d > stop + 2) {
			if (timer % 16 == 1) {
				Vec3 toward = position().lerp(p.position(), .33);
				moveTo(surface(level, toward.x, toward.z), .52);
			}
			setPoseId(-1);
			return;
		}
		getNavigation().stop();
		int cycle = timer % 260;
		setPoseId(cycle > 150 && cycle < 230 ? LisovykModel.WARN : LisovykModel.STARE);
		if (timer > 700)
			leave();
	}

	/** I.33: вистрибує з-за дерева, регоче й тікає. */
	private void tickScare(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null) {
			leave();
			return;
		}
		lookAtPlayer(p);
		if (timer == 1) {
			setPoseId(LisovykModel.LOOM);
			setSize(1.55F);
			Vec3 toward = p.position().subtract(position()).normalize();
			setDeltaMovement(toward.x * 0.45, 0.42, toward.z * 0.45);
			Deception.play(level, position().add(0, 2, 0), ForestContent.laugh, 1.6F, 0.75F);
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 1, getZ(), 6, 0.4, 0.6, 0.4, 0.01);
		}
		if (timer == 30)
			setPoseId(LisovykModel.LAUGH);
		if (timer == 60) {
			setSize(1.1F);
			leave();
		}
	}

	/** I.27: біжить хащами обабіч гравця, аж до узлісся. */
	private void tickChase(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null) {
			leave();
			return;
		}
		HiddenForests.Forest f = Deception.forestAt(level, p.blockPosition());
		if (f == null || f.norm(p.getX(), p.getZ()) > 0.97) {
			// узлісся: зупиняється, регоче вслід
			getNavigation().stop();
			lookAtPlayer(p);
			setPoseId(LisovykModel.LAUGH);
			if (phase == 0) {
				phase = 1;
				timer = 0;
				Deception.play(level, position().add(0, 2, 0), ForestContent.laugh, 1.3F, 0.85F);
			}
			if (timer > 50)
				leave();
			return;
		}
		setPoseId(LisovykModel.RUN);
		if (timer % 8 == 0) {
			Vec3 side = new Vec3(-p.getLookAngle().z, 0, p.getLookAngle().x).normalize().scale(variant % 2 == 0 ? 13 : -13);
			Vec3 ahead = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize().scale(4);
			Vec3 t = p.position().add(side).add(ahead);
			moveTo(t, distanceTo(p) > 18 ? 1.6 : 1.25);
		}
		if (timer % 70 == 35 && random.nextInt(2) == 0)
			Deception.play(level, position().add(0, 1.5, 0), random.nextBoolean() ? ForestContent.twig : ForestContent.whistle, 1F, 1F);
		lookAtPlayer(p);
	}

	/** I.30: перегороджує стежку — виростає велетнем і велить іти геть; не відступиш — відкидає ціпком. */
	private void tickBlock(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null) {
			leave();
			return;
		}
		lookAtPlayer(p);
		getNavigation().stop();
		double d = distanceTo(p);
		if (role() == R_BLOCK && variant == 5) {
			setFlag(F_STAFF, true);
			setPoseId(LisovykModel.STARE);
			return;
		}
		if (phase == 0) {
			setPoseId(LisovykModel.STARE);
			if (timer > 20) {
				phase = 1;
				timer = 0;
				setPoseId(LisovykModel.LOOM);
				setSize(role() == R_GIANT ? 4.2F : 3.3F);
				setFlag(F_STAFF, true);
				Deception.play(level, position().add(0, 3, 0), ForestContent.growl, 1.8F, 0.55F);
				Deception.play(level, position(), ForestContent.creak, 1.4F, 0.6F);
			}
		} else if (phase == 1) {
			if (timer == 40)
				say(p, ForestStory.blockLine(this, p));
			if (d < 5 && timer % 25 == 0) {
				setPoseId(LisovykModel.SWING);
				swing(InteractionHand.MAIN_HAND);
				Vec3 push = p.position().subtract(position()).normalize();
				p.push(push.x * 1.4, 0.45, push.z * 1.4);
				p.hurtMarked = true;
				Deception.play(level, position().add(0, 2, 0), ForestContent.growl, 1.4F, 0.7F);
			} else if (timer % 25 == 12)
				setPoseId(LisovykModel.LOOM);
			// гравець відступив — лісовик меншає й іде
			if (d > 24 || timer > 700) {
				setSize(1.1F);
				setPoseId(LisovykModel.STARE);
				phase = 2;
				timer = 0;
			}
		} else if (timer > 50)
			leave();
	}

	/** I.15 / I.22 / I.39: стоїть на стежці, чекає розмови. */
	private void tickHost(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null) {
			if (timer > 200)
				leave();
			return;
		}
		double d = distanceTo(p);
		if (d < 12)
			lookAtPlayer(p);
		if (dest != null && phase == 5) {
			// показав дорогу й іде своєю
			setPoseId(-1);
			if (timer % 20 == 1)
				moveTo(Vec3.atBottomCenterOf(dest), 0.9);
			if (timer > 160)
				leave();
			return;
		}
		if (phase == 6) {
			setPoseId(LisovykModel.POINT);
			if (timer > 80) {
				phase = 5;
				timer = 0;
			}
			return;
		}
		getNavigation().stop();
		setPoseId(role() == R_TRAVELER ? -1 : LisovykModel.STARE);
		if (timer > 1400 || d > 60)
			leave();
	}

	/** I.19: дивний звір перебігає хащами; коли гравець наближається — зникає в гущавині. */
	private void tickBeast(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null) {
			leave();
			return;
		}
		setPoseId(variant == 0 ? LisovykModel.BEAST : -1);
		if (to != null && timer % 20 == 1)
			moveTo(to, variant == 0 ? 1.35 : 0.8);
		if (distanceTo(p) < 12 || timer > 500 || to != null && position().distanceTo(to) < 2)
			leave();
	}

	/** I.34: відкрита сутичка; I.31 — на допомогу приходять вовки. */
	private void tickFight(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null || p.isCreative() || distanceTo(p) > 40) {
			leave();
			return;
		}
		setFlag(F_STAFF, true);
		if (getTarget() != p)
			setTarget(p);
		lookAtPlayer(p);
		int beat = (timer + 75) % 105;
		if (beat == 0 && distanceTo(p) < 13) {
			setPoseId(LisovykModel.LOOM);
			Deception.play(level, position(), ForestContent.creak, 1F, .72F);
			Apparitions.treesBlock(p);
		} else if (beat == 18) {
			setPoseId(-1);
		}
		if (timer % 8 == 0 && distanceTo(p) > 2.1 && getNavigation().isDone())
			moveTo(p.position(), 1.28);
		if (phase == 0 && timer > 30) {
			phase = 1;
			ForestStory.callPack(level, this, p);
		}
	}

	/** I.39 / II.16 / II.21: веде попереду; чекає, якщо гравець відстав; на місці вклоняється й іде. */
	private void tickGuide(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null || dest == null) {
			leave();
			return;
		}
		Vec3 goal = Vec3.atBottomCenterOf(dest);
		double toGoal = position().distanceTo(goal);
		double d = distanceTo(p);
		if (role() == R_FALSE_GUIDE && phase == 0 && d < 10) {
			phase = 1;
			say(p, "Ходи, ходи, Господар чекає…");
		}
		if (toGoal < 4) {
			getNavigation().stop();
			lookAtPlayer(p);
			if (phase < 2) {
				phase = 2;
				timer = 0;
				ForestStory.guideArrived(level, this, p);
			}
			setPoseId(role() == R_FALSE_GUIDE ? LisovykModel.LAUGH : LisovykModel.BOW);
			if (timer > 60)
				leave();
			return;
		}
		if (d > 11) {
			// чекає й кличе жестом
			getNavigation().stop();
			lookAtPlayer(p);
			setPoseId(LisovykModel.POINT);
			if (d > 48 && timer > 600)
				leave();
			return;
		}
		setPoseId(-1);
		if (timer % 15 == 1)
			moveTo(goal, 0.85);
		if (timer > 4000)
			leave();
	}

	/** I.37: сидить на своїй галявині. Підкрадешся тихо — можна поговорити; зашумиш — схопиться. */
	private void tickRest(ServerLevel level, @Nullable ServerPlayer p) {
		setPoseId(phase == 0 ? LisovykModel.SIT : LisovykModel.STARE);
		getNavigation().stop();
		if (p == null)
			return;
		double d = distanceTo(p);
		if (phase == 0 && d < 9) {
			if (!p.isCrouching() && p.getDeltaMovement().horizontalDistanceSqr() > 0.002) {
				// злякали — схоплюється, регоче й тікає
				phase = 1;
				setPoseId(LisovykModel.LAUGH);
				Deception.play(level, position().add(0, 2, 0), ForestContent.laugh, 1.3F, 1F);
				leave();
			} else {
				phase = 1;
				lookAtPlayer(p);
			}
		}
		if (phase == 1)
			lookAtPlayer(p);
	}

	/** II.35: лісовики на зібранні перед Господарем. */
	private void tickGather(ServerLevel level, @Nullable ServerPlayer p) {
		if (ForestCouncil.member(this)) {
			ForestCouncil.roleTick(this, level);
			return;
		}
		if (ForestLocalStories.startsHere(this)) {
			setPoseId(LisovykModel.LOST);
			getNavigation().stop();
			if (p != null) lookAtPlayer(p);
			return;
		}
		getNavigation().stop();
		if (anchor != null)
			faceTo(Vec3.atBottomCenterOf(anchor));
		int c = (timer + variant * 37) % 300;
		setPoseId(c < 120 ? LisovykModel.BOW : c < 200 ? LisovykModel.STARE : LisovykModel.POINT);
		if (timer > 2400)
			leave();
	}

	/** Господар і сторож: на своєму місці, дивляться на гостя. */
	private void tickKeeper(ServerLevel level, @Nullable ServerPlayer p) {
		setFlag(F_STAFF, true);
		if (anchor != null && distanceToSqr(Vec3.atBottomCenterOf(anchor)) > 4 && timer % 40 == 0)
			moveTo(Vec3.atBottomCenterOf(anchor), 0.6);
		if (p != null && distanceTo(p) < 20)
			lookAtPlayer(p);
		if (role() == R_MASTER)
			setPoseId(phase == 1 ? -1 : LisovykModel.SIT);
		else
			setPoseId(p != null && distanceTo(p) < 7 && !ForestStory.permitted(p) ? LisovykModel.WARN : -1);
	}

	/** I.35: загублений селянин ходить колами. */
	private void tickLost(ServerLevel level, @Nullable ServerPlayer p) {
		if (anchor == null)
			anchor = blockPosition();
		int cyc = timer % 400;
		if (cyc < 300) {
			setPoseId(cyc % 100 < 30 ? LisovykModel.LOST : -1);
			if (timer % 30 == 0) {
				double a = timer * 0.02 + variant;
				Vec3 c = Vec3.atBottomCenterOf(anchor);
				moveTo(c.add(Math.cos(a) * 7, 0, Math.sin(a) * 7), 0.6);
			}
		} else {
			getNavigation().stop();
			setPoseId(LisovykModel.LOST);
		}
		if (p != null && distanceTo(p) < 8)
			lookAtPlayer(p);
	}

	/** Іде слідом за гравцем (виведений селянин). */
	private void tickFollow(ServerLevel level, @Nullable ServerPlayer p) {
		if (ForestResidents.escort(level, this, p)) return;
		if (ForestLocalStories.escort(level, this, p)) return;
		if (p == null)
			return;
		double d = distanceTo(p);
		setPoseId(-1);
		if (d > 3.5 && timer % 10 == 0)
			moveTo(p.position(), d > 8 ? 1.2 : 0.9);
		else if (d <= 3)
			getNavigation().stop();
		lookAtPlayer(p);
		HiddenForests.Forest f = Deception.forestAt(level, blockPosition());
		HiddenForests.Forest home = HiddenForests.get() == null ? null : forestByKey();
		if (f == null && home != null && phase == 0) {
			phase = 1;
			ForestStory.peasantSaved(level, this, p);
		}
		if (timer > 12000)
			leave();
	}

	@Nullable
	HiddenForests.Forest forestByKey() {
		if (anchor == null)
			return null;
		return HiddenForests.get().at(anchor.getX(), anchor.getZ());
	}

	/** I.38: браконьєри біля пастки; прогнані — тікають, розсерджені — б'ються. */
	private void tickPoacher(ServerLevel level, @Nullable ServerPlayer p) {
		if (phase == 9) {
			// б'ються з гравцем
			if (p == null || distanceTo(p) > 30) {
				leave();
				return;
			}
			if (melee == null) {
				melee = new MeleeAttackGoal(this, 1.2, true);
				goalSelector.addGoal(2, melee);
			}
			setTarget(p);
			return;
		}
		if (phase == 8) {
			// прогнані: тікають
			setPoseId(LisovykModel.RUN);
			leave();
			return;
		}
		if (anchor != null && timer % 60 == 0)
			moveTo(Vec3.atBottomCenterOf(anchor).add(random.nextGaussian() * 2, 0, random.nextGaussian() * 2), 0.6);
		setPoseId(timer % 300 < 120 ? LisovykModel.SIT : -1);
		if (p != null && distanceTo(p) < 10)
			lookAtPlayer(p);
	}

	/** I.41: мисливець чи дроворуб у зачарованому колі — ходить по колу й не може вийти. */
	private void tickPunished(ServerLevel level, @Nullable ServerPlayer p) {
		if (anchor == null)
			anchor = blockPosition();
		if (phase == 2) {
			// звільнений — дякує й іде геть
			if (timer == 1 && p != null)
				lookAtPlayer(p);
			setPoseId(timer < 40 ? LisovykModel.BOW : -1);
			if (timer > 40)
				leave();
			return;
		}
		double a = timer * 0.035 + variant;
		Vec3 c = Vec3.atBottomCenterOf(anchor);
		if (timer % 8 == 0)
			moveTo(c.add(Math.cos(a) * 3.6, 0, Math.sin(a) * 3.6), 0.55);
		setPoseId(timer % 240 < 60 ? LisovykModel.LOST : -1);
	}

	/** II.14: постать у спорядженні гравця далеко попереду — дивиться й зникає за деревами. */
	private void tickSelf(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null) {
			leave();
			return;
		}
		if (timer < 70) {
			lookAtPlayer(p);
			getNavigation().stop();
		} else if (timer == 70) {
			Vec3 away = position().add(position().subtract(p.position()).normalize().scale(14));
			moveTo(away, 0.9);
		}
		if (timer > 70 && unseenByAll(level) || timer > 400 || distanceTo(p) < 10)
			leave();
	}

	/** II.19: спогади лісу — бліді постаті; тануть, коли гравець підходить. */
	private void tickMemory(ServerLevel level, @Nullable ServerPlayer p) {
		setFlag(F_GHOST, true);
		setDeltaMovement(Vec3.ZERO);
		if (to != null) {
			Vec3 d = to.subtract(position());
			if (d.horizontalDistance() > 0.5) {
				Vec3 s = new Vec3(d.x, 0, d.z).normalize().scale(variant == 2 ? 0.16 : 0.05);
				double gy = surface(level, getX() + s.x, getZ() + s.z).y;
				setDeltaMovement(s.x, Mth.clamp(gy - getY(), -0.3, 0.3), s.z);
				faceTo(to);
			}
		}
		if (anchor != null && to == null)
			faceTo(Vec3.atBottomCenterOf(anchor));
		if (timer % 25 == 0 && poseId() == LisovykModel.CHOP)
			level.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.WOOD_HIT, net.minecraft.sounds.SoundSource.AMBIENT, 0.5F, 0.6F);
		if (p != null && distanceTo(p) < 7 || timer > 600)
			leave();
	}

	/** Очі між стовбурами (поза прихованими лісами, після вирубки): дивляться, а підійдеш — гаснуть. */
	private void tickEyes(ServerLevel level, @Nullable ServerPlayer p) {
		setDeltaMovement(Vec3.ZERO);
		if (p == null) {
			leave();
			return;
		}
		lookAtPlayer(p);
		faceTo(p.position());
		if (distanceTo(p) < 6 || timer > 340 || lookedAt(p, this, 0.99) && timer > 85)
			leave();
	}

	private void tickChumak(ServerLevel level, @Nullable ServerPlayer player) {
		getNavigation().stop();
		setPoseId(-1);
		if (player != null && distanceTo(player) < 8) lookAtPlayer(player);
		if (timer % 20 == 0 && level.getEntitiesOfClass(LisovykEntity.class, getBoundingBox().inflate(18),
				blocker -> blocker.role() == R_BLOCK && blocker.variant == 5 && !blocker.leaving
						&& java.util.Objects.equals(blocker.anchor, anchor)).isEmpty())
			Apparitions.releaseChumak(level, this, player, false);
	}

	private void removeCompanions(ServerLevel level) {
		for (UUID id : companions) {
			Entity entity = level.getEntity(id);
			if (entity != null) entity.discard();
		}
	}

	/** Мешканці (лісничий, майстри, моховики, чумак): ходять біля дому, дивляться на гостя. */
	private void tickResident(ServerLevel level, @Nullable ServerPlayer p) {
		if (anchor == null)
			anchor = blockPosition();
		if ((role() == R_CRAFTER || role() == R_MOKHOVYK) && ForestResidents.routine(level, this, p)) return;
		if (p != null && distanceTo(p) < 6) {
			getNavigation().stop();
			lookAtPlayer(p);
			setPoseId(-1);
			return;
		}
		if (role() == R_CRAFTER && variant == 1 && timer % 400 < 200) {
			setPoseId(LisovykModel.CHOP); // різьбяр стругає
			return;
		}
		setPoseId(timer % 500 > 380 && role() != R_CHUMAK ? LisovykModel.SIT : -1);
		if (timer % 120 == 0 && random.nextInt(2) == 0 && role() != R_CHUMAK) {
			Vec3 c = Vec3.atBottomCenterOf(anchor);
			moveTo(c.add(random.nextGaussian() * 4, 0, random.nextGaussian() * 4), 0.5);
		}
	}

	/** II.20: варта — оточують, не нападаючи; потім один веде до сторожа. */
	private void tickWatch(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null) {
			leave();
			return;
		}
		if (timer >= 300) {
			HiddenForests.Forest forest = Deception.forestAt(level, p.blockPosition());
			int[] mark = forest == null ? null : forest.trails().place(HiddenForests.Trails.P_SIGN);
			if (forest != null && ForestStory.banished(p)) {
				mark = forest.trails().places.stream().filter(site -> site[2] == HiddenForests.Trails.P_ENTRANCE)
						.min(java.util.Comparator.comparingDouble(site -> p.distanceToSqr(site[0], p.getY(), site[1])))
						.orElse(mark);
			}
			if (variant == 0 && mark != null) {
				dest = Deception.surface(level, mark[0] + 2, mark[1] + 2).above();
				setRole(R_GUIDE);
			} else leave();
			return;
		}
		lookAtPlayer(p);
		double a = variant * Math.PI * 2 / 5 + timer * 0.002;
		Vec3 spot = p.position().add(Math.cos(a) * 9, 0, Math.sin(a) * 9);
		if (timer % 20 == 0)
			moveTo(spot, 0.8);
		setPoseId(getNavigation().isDone() ? LisovykModel.STARE : -1);
	}

	/** I.25: суперечка лісовиків — один кличе вглиб, другий жестом повертає. */
	private void tickRival(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null) {
			leave();
			return;
		}
		lookAtPlayer(p);
		getNavigation().stop();
		setPoseId(variant == 0 ? LisovykModel.POINT : LisovykModel.WARN);
		if (timer % 50 == 0)
			Deception.play(level, position().add(0, 2, 0), variant == 0 ? ForestContent.whistle : ForestContent.growl, 1F, variant == 0 ? 1.2F : 0.9F);
		if (distanceTo(p) < 8 || timer > 500)
			leave();
	}

	// ================================================================ розмова, бій

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer sp))
			return InteractionResult.sidedSuccess(level().isClientSide);
		if (leaving || noPhysics)
			return InteractionResult.PASS;
		String no = ForestTalkRules.refusal(sp, this, player.getItemInHand(hand));
		if (no != null) {
			sp.displayClientMessage(Component.literal("§7§o" + no), true);
			getLookControl().setLookAt(sp, 30, 30);
			return InteractionResult.CONSUME;
		}
		if (ForestStory.talk(sp, this, player.getItemInHand(hand)))
			return InteractionResult.CONSUME;
		return InteractionResult.PASS;
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		if (!level().isClientSide && role() == R_MASTER && ForestDuel.controls(this))
			return ForestDuel.hurt(this, src, amount);
		if (level().isClientSide || isInvulnerableTo(src))
			return super.hurt(src, amount);
		Entity att = src.getEntity();
		if (att instanceof ServerPlayer p && !leaving) {
			if (!ForestStory.onAttacked((ServerLevel) level(), this, p, amount))
				return false;
		}
		boolean spirit = !castsShadow() && role() != R_SELF;
		if (spirit && getHealth() - amount <= 4) {
			// лісовик не гине: поранений, тікає в хащі (поразка не знімає чарів з лісу)
			setHealth(4);
			if (att instanceof ServerPlayer p)
				ForestStory.onDefeated((ServerLevel) level(), this, p);
			setPoseId(LisovykModel.RUN);
			((ServerLevel) level()).sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 1, getZ(), 12, 0.5, 0.8, 0.5, 0.02);
			leave();
			return true;
		}
		return super.hurt(src, amount);
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		boolean ok = super.doHurtTarget(target);
		if (ok)
			Deception.play((ServerLevel) level(), position().add(0, 1.5, 0), ForestContent.growl, 1F, 1.1F);
		return ok;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return transientRole() && d > 96 * 96;
	}

	@Override
	public boolean isPushable() {
		return !noPhysics && role() != R_MASTER;
	}

	@Override
	protected void doPush(Entity e) {
		if (!noPhysics)
			super.doPush(e);
	}

	@Override
	public boolean canBeCollidedWith() {
		return !noPhysics;
	}

	@Override
	public boolean isPickable() {
		return !noPhysics && super.isPickable();
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return castsShadow() ? SoundEvents.PLAYER_HURT : ForestContent.growl;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return castsShadow() ? SoundEvents.PLAYER_DEATH : ForestContent.growl;
	}

	@Override
	protected float getSoundVolume() {
		return 0.7F;
	}

	@Override
	public boolean causeFallDamage(float dist, float mult, DamageSource src) {
		return !castsShadow() ? false : super.causeFallDamage(dist, mult, src);
	}

	/** Скопіювати спорядження гравця (двійник II.14). */
	public void copyGear(Player p) {
		for (EquipmentSlot s : EquipmentSlot.values()) {
			ItemStack st = p.getItemBySlot(s);
			setItemSlot(s, st.copy());
			setDropChance(s, 0);
		}
	}

	// ================================================================ збереження

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putInt("Look", look());
		t.putInt("Role", role());
		t.putInt("Flags", flags() & ~F_FADING & ~F_FLEEING);
		t.putFloat("Size", sizeTarget());
		t.putInt("Variant", variant);
		t.putInt("Phase", phase);
		t.putString("Site", site);
		t.putLong("Forest", forestKey);
		if (anchor != null)
			t.put("Anchor", NbtUtils.writeBlockPos(anchor));
		if (dest != null)
			t.put("Dest", NbtUtils.writeBlockPos(dest));
		if (subject != null)
			t.putUUID("Subject", subject);
		ListTag herd = new ListTag();
		for (UUID id : companions) herd.add(NbtUtils.createUUID(id));
		t.put("Companions", herd);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		entityData.set(DATA_LOOK, t.getInt("Look"));
		entityData.set(DATA_ROLE, t.getInt("Role"));
		entityData.set(DATA_FLAGS, t.getInt("Flags"));
		if (t.contains("Size"))
			entityData.set(DATA_SIZE, t.getFloat("Size"));
		variant = t.getInt("Variant");
		phase = t.getInt("Phase");
		site = t.getString("Site");
		forestKey = t.getLong("Forest");
		if (t.contains("Anchor"))
			anchor = NbtUtils.readBlockPos(t.getCompound("Anchor"));
		if (t.contains("Dest"))
			dest = NbtUtils.readBlockPos(t.getCompound("Dest"));
		if (t.hasUUID("Subject"))
			subject = t.getUUID("Subject");
		companions.clear();
		for (Tag id : t.getList("Companions", Tag.TAG_INT_ARRAY)) companions.add(NbtUtils.loadUUID(id));
		stale = true; // тимчасові з'яви після перезаходу не відновлюються
	}

	/** Чи перекриває стовбур лінію погляду гравця на точку (щоб з'являтися «з-за дерева»). */
	static boolean behindTrunk(ServerLevel level, Player p, Vec3 at) {
		BlockHitResult hit = level.clip(new ClipContext(p.getEyePosition(), at.add(0, 1.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.BLOCK && level.getBlockState(hit.getBlockPos()).is(BlockTags.LOGS);
	}

	static boolean isWolfGuard(Entity e) {
		return e instanceof Wolf && e.getTags().contains("mythology_olenchik_forest_guard");
	}

	@Override
	public boolean canAttack(LivingEntity t) {
		return super.canAttack(t) && !(t instanceof LisovykEntity);
	}
}
