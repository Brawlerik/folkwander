package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.Level;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.JumpControl;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Containers;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.EnumSet;

/**
 * Чумацький віз: скриня на 27 місць, сірий віл у ярмі. Сідаєш — і правиш: W/S — хід, A/D — поворот (віл розганяється поступово).
 * Присядь і натисни — поклажа. Вола на повідку підвести й натиснути на віз — запрягти; присівши з повідцем — випрягти.
 * Чумакові віз сам іде слідом. Хто везе сіль ночами поза селами — бережись вовків.
 */
public class CartEntity extends PathfinderMob {
	private static final EntityDataAccessor<Boolean> DATA_OX = SynchedEntityData.defineId(CartEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_LOADED = SynchedEntityData.defineId(CartEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_PAIR = SynchedEntityData.defineId(CartEntity.class, EntityDataSerializers.BOOLEAN);
	/** Чумацький віз (правує чумак) — знає й клієнт, щоб посадити попутника скраю. */
	private static final EntityDataAccessor<Boolean> DATA_CHUMAK = SynchedEntityData.defineId(CartEntity.class, EntityDataSerializers.BOOLEAN);
	/** Лава візника на передку воза: на скільки вперед від середини й на якій висоті сидить візник. */
	static final double BENCH_AHEAD = 0.98, BENCH_Y = 1.25;
	private static final EntityDataAccessor<Float> DATA_OX_YAW = SynchedEntityData.defineId(CartEntity.class, EntityDataSerializers.FLOAT);
	/** Поламаний віз: 0 — цілий, 1..4 — яке колесо відпало (віз перехняблений на той бік, дошка звисає). */
	private static final EntityDataAccessor<Integer> DATA_BROKEN = SynchedEntityData.defineId(CartEntity.class, EntityDataSerializers.INT);
	/** Кибитка мандрівного табору: критий полотном віз, тягне пара коней (замість волів). */
	private static final EntityDataAccessor<Boolean> DATA_KIBITKA = SynchedEntityData.defineId(CartEntity.class, EntityDataSerializers.BOOLEAN);
	/** Що роблять запряжені воли чумака: 0 — тягнуть, 1 — відпочивають (пасуться, п'ють біля криниці), 2 — вперлися, 3 — розпряжені на ночівлю. */
	private static final EntityDataAccessor<Byte> DATA_OX_ACT = SynchedEntityData.defineId(CartEntity.class, EntityDataSerializers.BYTE);
	/** Окраси волів у ярмі (перший | другий << 4); -1 — свої, «чумацькі», від UUID воза. */
	private static final EntityDataAccessor<Integer> DATA_OX_COATS = SynchedEntityData.defineId(CartEntity.class, EntityDataSerializers.INT);
	public static final int OX_PULL = 0, OX_REST = 1, OX_BALK = 2, OX_OUT = 3;
	/** Клієнт: плавні ваги (голова вниз на відпочинку; впертість). */
	private float restW, restWO, balkW, balkWO;
	/** Сервер: скільки секунд стоїть віз, скільки ще відпочивати / впиратися, коли востаннє відпочивали. */
	private int stillS, restS, balkS;
	private long lastRest;
	/** Розпряжені на ночівлю воли (живі сутності біля воза). */
	private final java.util.List<UUID> oxOut = new java.util.ArrayList<>();
	/** Віз попереду у валці: не наїжджати, тримати відстань. */
	@Nullable
	private UUID ahead;
	/** Стоянка табору: куди стати й куди обернутися (вози колом). */
	@Nullable
	private Vec3 park;
	private float parkYaw;
	private int parkTicks;
	private boolean parked;
	/** Стоянка: найближче, як підїхав (квадрат), скільки тіків без поступу, чи вже доповертає на місці. */
	private double parkBest = 1e9;
	private int parkStall;
	private boolean parkSettle;
	/** Скільки витримає віз від нападу (звірі, нежить, стріли, вибухи), поки не відпаде колесо. */
	static final float WEAR_LIMIT = 16;
	private float wear;
	/** Коваль, що лагодить віз, і скільки тіків ще стукати. */
	@Nullable
	private UUID repairer;
	private int repairLeft;
	/** Від осі воза до зчіпки (дишла), і від зчіпки до середини вола — у блоках. */
	static final double HITCH = 1.18, OX_AHEAD = 1.45;
	/** Те саме для кибитки: довгий поміст і пара великих коней. */
	static final double HITCH_K = 3.2, OX_AHEAD_K = 1.62;
	/** Наскільки віл може вивернути від воза (градуси). */
	static final float MAX_BEND = 62F;
	/** Куди дивиться віл (окремо від воза): віл повертає першим, а віз іде за ним, як вагон за паротягом. */
	private float oxYaw, oxYawO;
	private double hxO = Double.NaN, hzO;
	private final SimpleContainer cargo = new SimpleContainer(27);
	@Nullable
	private UUID leader;
	private int hits, hitTime;
	private long lastWolves;
	/** Збережений віл (здоров'я, ім'я, вік), щоб після розпрягання повернувся той самий. */
	@Nullable
	private CompoundTag oxTag, oxTag2;
	/** Хід воза: -0.35 (назад) .. 1 (повний хід). Віл розганяється й гальмує поступово. */
	private float drive, lastTurn;
	/** Попутник чумака (заплатив): зліз — віз чекає до 5 хвилин, сів знову — без нової плати. */
	@Nullable
	private UUID guest;
	private long guestOff;
	/** Нахил воза на схилі й висота волів над возом (лише для малювання, рахує клієнт). */
	public float pitch, pitchO, oxLift, oxLiftO;

	public CartEntity(EntityType<? extends CartEntity> type, Level level) {
		super(type, level);
		setMaxUpStep(1.0F);
		setPersistenceRequired();
		moveControl = new SmoothMove(this);
		jumpControl = new JumpControl(this) {
			@Override
			public void tick() {
				CartEntity.this.setJumping(false);
			}
		};
	}

	/** Віз не стрибає й не крутиться дзиґою: повертає помалу (до 4,5° за тік) і сповільнюється на крутих поворотах. */
	static class SmoothMove extends MoveControl {
		SmoothMove(Mob m) {
			super(m);
		}

		@Override
		public void tick() {
			if (operation != MoveControl.Operation.MOVE_TO) {
				mob.setZza(0);
				mob.setSpeed(0);
				return;
			}
			operation = MoveControl.Operation.WAIT;
			double dx = wantedX - mob.getX(), dz = wantedZ - mob.getZ();
			if (dx * dx + dz * dz < 0.04) {
				mob.setZza(0);
				mob.setSpeed(0);
				return;
			}
			float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
			float err;
			if (mob instanceof CartEntity c && c.hasOx()) {
				if(c.recoveryTicks>0) {mob.setSpeed((float)(-speedModifier*mob.getAttributeValue(Attributes.MOVEMENT_SPEED)*.35));return;}
				// повертає віл (до 6° за тік), віз підтягується за ним сам
				c.steerOx(Mth.wrapDegrees(yaw - c.oxYaw), 6F);
				err = Mth.wrapDegrees(yaw - c.oxYaw);
			} else {
				err = Mth.wrapDegrees(yaw - mob.getYRot());
				mob.setYRot(rotlerp(mob.getYRot(), yaw, 4.5F));
				mob.yBodyRot = mob.getYRot();
				mob.yHeadRot = mob.getYRot();
			}
			float k = Math.abs(err) > 100 ? 0.12F : Math.max(0.2F, Mth.cos(err * Mth.DEG_TO_RAD));
			mob.setSpeed((float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED)) * k);
		}
	}

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				yBodyRot = getYRot();
				yHeadRot = getYRot();
			}
		};
	}

	@Override
	public int getMaxHeadYRot() {
		return 0;
	}

	/** Шукати шлях до селища чумака: з того, звідки їхав, а як невідомо — з будь-якого, що проходить поруч (до 40 кроків). */
	private SettlementData.Settlement villageForStreet(BlockPos here) {
		if (!chumak() || kibitka() || !(level() instanceof ServerLevel level))
			return null;
		for (var village : SettlementData.get(level).all())
			if (!village.inn() && !village.city() && here.distSqr(village.center.atY(here.getY())) <= (double) village.radius * village.radius)
				return village;
		return null;
	}

	private boolean fitsVillageStreet(BlockPos next, SettlementData.Settlement village) {
		int[] streets = village.extra.getIntArray("Streets");
		for (int i = 0; i + 3 < streets.length; i += 4)
			if (next.getX() >= streets[i] && next.getX() <= streets[i + 2] && next.getZ() >= streets[i + 1] && next.getZ() <= streets[i + 3])
				return true;
		// Road links and approaches can extend beyond the rectangles stored on the village board.
		for (var building : village.buildings)
			if (building.type() != BuildingType.SQUARE && building.box().isInside(next))
				return false;
		for (int dy = -2; dy <= 1; dy++)
			if (level().getBlockState(next.offset(0, dy, 0)).is(net.minecraft.world.level.block.Blocks.DIRT_PATH))
				return true;
		return false;
	}

	@Override
	public void move(net.minecraft.world.entity.MoverType type, Vec3 motion) {
		if (!level().isClientSide && motion.horizontalDistanceSqr() > 1.0e-7) {
			BlockPos old = blockPosition();
			BlockPos next = BlockPos.containing(position().add(motion.x, 0, motion.z));
			if (old.getX() != next.getX() || old.getZ() != next.getZ()) {
				var village = villageForStreet(next);
				if (village != null && !fitsVillageStreet(next, village)) {
					setDeltaMovement(0, getDeltaMovement().y, 0);
					motion = new Vec3(0, motion.y, 0);
				}
			}
		}
		super.move(type, motion);
	}

	private void findRoad(SettlerEntity se) {
		if (road >= 0 || !(level() instanceof ServerLevel sl))
			return;
		SettlementData data = SettlementData.get(sl);
		SettlementData.Settlement dest = data.byId(se.settlementId());
		if (dest == null)
			return;
		int fromId = se.getPersistentData().getInt("MOFrom") - 1;
		java.util.List<SettlementData.Settlement> tries = new java.util.ArrayList<>();
		SettlementData.Settlement from = fromId >= 0 ? data.byId(fromId) : null;
		if (from != null)
			tries.add(from);
		for (SettlementData.Settlement o : data.all())
			if (o != dest && o != from)
				tries.add(o);
		for (SettlementData.Settlement o : tries) {
			int[] rd = Roads.roadBetween(data, o, dest, blockPosition());
			if (rd == null)
				continue;
			CompoundTag rt = Roads.road(data, rd[0]);
			java.util.List<int[]> pts = rt == null ? null : Roads.points(data, rt);
			if (pts == null || rd[1] < 0 || rd[1] >= pts.size())
				continue;
			int[] p = pts.get(rd[1]);
			double dx = p[0] + 0.5 - getX(), dz = p[1] + 0.5 - getZ();
			if (dx * dx + dz * dz < 40 * 40) {
				setRoad(rd[0], rd[1], rd[2]);
				return;
			}
		}
	}

	@Nullable
	private Vec3 lastProgress;
	private int detour, stalledTicks, recoveryTicks;

	/** Чумацький шлях, яким їде віз: індекс шляху, поточна точка, напрям (+1 / -1). */
	private int road = -1, roadPos, roadDir = 1;

	void setRoad(int road, int pos, int dir) {
		this.road = road;
		this.roadPos = pos;
		this.roadDir = dir;
		stalledTicks=0;detour=0;lastProgress=position();
		getNavigation().stop();
	}

	@Nullable
	private Vec3 roadTarget() {
		if (road < 0 || !(level() instanceof ServerLevel sl))
			return null;
		SettlementData data = SettlementData.get(sl);
		CompoundTag rt = Roads.road(data, road);
		java.util.List<int[]> pts = rt == null ? null : Roads.points(data, rt);
		if (pts == null) {
			road = -1;
			return null;
		}
		roadPos=CartRoute.advance(pts,roadPos,roadDir,getX(),getY(),getZ());
		if (roadPos < 0 || roadPos >= pts.size()) {
			road = -1;
			return null;
		}
		int[] p = pts.get(roadPos);
		// селище, куди їдемо, близько — далі вже вулицями (навігацією); крізь село, з якого виїхали, — шляхом
		SettlementData.Settlement near = data.near(new BlockPos(p[0], (int) getY(), p[1]), 6);
		if (near != null && !kibitka()) {
			Entity ld = leader == null ? null : sl.getEntity(leader);
			if (!(ld instanceof SettlerEntity se) || se.settlementId() == near.id) {
				road = -1;
				return null;
			}
		}
		return new Vec3(p[0] + 0.5, p[2]+1, p[1] + 0.5);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 32);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_OX, false);
		entityData.define(DATA_LOADED, false);
		entityData.define(DATA_OX_YAW, 0F);
		entityData.define(DATA_PAIR, false);
		entityData.define(DATA_CHUMAK, false);
		entityData.define(DATA_BROKEN, 0);
		entityData.define(DATA_KIBITKA, false);
		entityData.define(DATA_OX_ACT, (byte) 0);
		entityData.define(DATA_OX_COATS, -1);
	}

	// ------------------------------------------------------------------ звички чумацьких волів (беклог Ж 37–38)

	public int oxAct() {
		return entityData.get(DATA_OX_ACT);
	}

	private void setOxAct(int a) {
		if (oxAct() != a)
			entityData.set(DATA_OX_ACT, (byte) a);
	}

	/** Воли розпряжені — віз стоїть, воли пасуться й лежать поруч. */
	public boolean unhitched() {
		return oxAct() == OX_OUT;
	}

	public float oxBalk(float pt) {
		float v = Mth.lerp(pt, balkWO, balkW);
		return v * v * (3 - 2 * v);
	}

	public float oxRest(float pt) {
		float v = Mth.lerp(pt, restWO, restW);
		return v * v * (3 - 2 * v);
	}

	/** Чи стоїть віз через волів (відпочинок, впертість, ночівля). */
	boolean oxHold() {
		return oxAct() != OX_PULL;
	}

	private void oxAnim() {
		restWO = restW;
		balkWO = balkW;
		int a = oxAct();
		restW += Mth.clamp((a == OX_REST ? 1 : 0) - restW, -0.04F, 0.04F);
		balkW += Mth.clamp((a == OX_BALK ? 1 : 0) - balkW, -0.12F, 0.12F);
	}

	/** Раз на секунду: відпочинок біля криниці, ночівля (розпрягти — запрягти на світанку), рідкісна впертість. */
	private void oxLife(ServerLevel l) {
		int h = Village.hour(l);
		boolean night = h >= 21 || h < 5;
		long now = l.getGameTime();
		SettlerEntity drv = driver();
		if (unhitched()) {
			if (night)
				return;
			// світанок: воли самі йдуть у ярмо
			boolean any = false;
			for (UUID u : java.util.List.copyOf(oxOut)) {
				if (l.getEntity(u) instanceof OxEntity o && o.isAlive()) {
					o.called = true;
					any = true;
				} else if (l.isLoaded(blockPosition()) && tickCount > 200)
					oxOut.remove(u);
			}
			if (!any && oxOut.isEmpty())
				hitched();
			return;
		}
		boolean still = getDeltaMovement().horizontalDistanceSqr() < 4e-4;
		stillS = still ? stillS + 1 : 0;
		// ночівля: віз став — розпрягти волів, хай пасуться й лежать поруч
		if (night && stillS >= 8 && broken() == 0 && !(getFirstPassenger() instanceof Player)) {
			unhitchForNight(l);
			return;
		}
		if (restS > 0) {
			if (--restS == 0) {
				setOxAct(OX_PULL);
				if (drv != null && random.nextInt(2) == 0)
					drv.say(pick("Ну, гей, сірі! Рушаймо.", "Відпочили — й до діла. Цоб-цабе!", "Поїхали, поки не спекло."));
			}
			return;
		}
		if (balkS > 0) {
			if (--balkS == 0) {
				setOxAct(OX_PULL);
				playSound(SoundEvents.COW_AMBIENT, 0.8F, 0.55F);
			}
			return;
		}
		if (road < 0 || night || kibitka())
			return;
		// криниця поблизу — стати, напоїти волів
		if (now - lastRest > 6000 && nearWell(l)) {
			lastRest = now;
			restS = 25 + random.nextInt(15);
			setOxAct(OX_REST);
			if (drv != null)
				drv.say(pick("Тпру! Напоїмо волів.", "О, криниця. Стій, сірі, попийте.", "Тпру-у... Хай воли нап'ються."));
			return;
		}
		// у степу — передих, воли скубуть траву
		if (now - lastRest > 14000 && random.nextInt(40) == 0) {
			lastRest = now;
			restS = 20 + random.nextInt(15);
			setOxAct(OX_REST);
			if (drv != null)
				drv.say(pick("Тпру! Хай трохи попасуться.", "Перепочинемо, бо далеко ще."));
			return;
		}
		// рідко віл упирається — постоїть, покрутить рогами й іде далі
		if (!still && random.nextInt(500) == 0) {
			balkS = 2 + random.nextInt(3);
			setOxAct(OX_BALK);
			playSound(SoundEvents.COW_AMBIENT, 1F, 0.5F);
			if (drv != null)
				drv.say(pick("Цоб! Цабе! А ну рушай, ледащо!", "Та що ти вперся, як віл... Ну!", "Гей-гей! Не спи, сірий!"));
		}
	}

	private String pick(String... v) {
		return v[random.nextInt(v.length)];
	}

	private boolean nearWell(ServerLevel l) {
		SettlementData.Settlement s = SettlementData.get(l).near(blockPosition(), 24);
		if (s != null)
			for (SettlementData.Building b : s.buildings)
				if (b.type() == BuildingType.WELL && b.box().getCenter().distToCenterSqr(getX(), b.box().getCenter().getY() + 0.5, getZ()) < 14 * 14)
					return true;
		return false;
	}

	/** Окрас вола в ярмі (k — 0 перший, 1 другий). */
	public int oxCoat(int k) {
		int cs = entityData.get(DATA_OX_COATS);
		return cs < 0 ? OxEntity.coatFor(getUUID(), k) : cs >> (k * 4) & 15;
	}

	private void unhitchForNight(ServerLevel l) {
		Vec3 at = oxPos();
		Vec3 f = Vec3.directionFromRotation(0, oxYaw), side = new Vec3(-f.z, 0, f.x);
		double[] xs = pair() ? new double[] {-0.42 * 1.35, 0.42 * 1.35} : new double[] {0};
		oxOut.clear();
		for (double x : xs) {
			OxEntity o = SettlementContent.ox.create(l);
			if (o == null)
				continue;
			Vec3 p = at.add(side.scale(x));
			// стає з ярма там, де щойно стояв у ньому, — підмінна непомітна
			o.moveTo(p.x, getY() + Math.max(0, oxLift), p.z, oxYaw, 0);
			o.yBodyRot = oxYaw;
			o.yHeadRot = oxYaw;
			o.setCoat(oxCoat(x > 0 ? 1 : 0));
			o.unhitched(this);
			l.addFreshEntity(o);
			oxOut.add(o.getUUID());
		}
		setOxAct(OX_OUT);
		playSound(SoundEvents.LEASH_KNOT_BREAK, 0.7F, 0.8F);
		SettlerEntity drv = driver();
		if (drv != null && random.nextInt(2) == 0)
			drv.say(pick("Тпру! Ночуємо тут. Розпрягаю.", "Пасіться, сірі, до ранку."));
	}

	/** Віл дійшов до ярма — зникає як сутність, а з'являється в упряжі на тому самому місці. */
	void oxBack(OxEntity o) {
		oxOut.remove(o.getUUID());
		o.discard();
		playSound(SoundEvents.LEASH_KNOT_PLACE, 0.8F, 0.8F);
		if (oxOut.isEmpty())
			hitched();
	}

	private void hitched() {
		setOxAct(OX_PULL);
		stillS = 0;
		lastRest = level().getGameTime();
		playSound(SoundEvents.COW_AMBIENT, 0.8F, 0.6F);
		SettlerEntity drv = driver();
		if (drv != null && random.nextInt(2) == 0)
			drv.say(pick("Запрягли — рушаймо з Богом.", "Ну, сірі, в дорогу."));
	}

	// ------------------------------------------------------------------ зчіпка віл—віз

	/** Повернути вола на delta градусів (не більше rate), не виламуючи дишла. */
	void steerOx(float delta, float rate) {
		oxYaw += Mth.clamp(delta, -rate, rate);
		clampBend();
	}

	private void clampBend() {
		float rel = Mth.wrapDegrees(oxYaw - getYRot());
		if (Math.abs(rel) > MAX_BEND)
			oxYaw = getYRot() + Math.signum(rel) * MAX_BEND;
	}

	/** Кут між волом і возом для малювання (градуси, з інтерполяцією). */
	public float oxBend(float pt) {
		if (!hasOx())
			return 0;
		return Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, oxYawO, oxYaw) - Mth.rotLerp(pt, yBodyRotO, yBodyRot)), -MAX_BEND, MAX_BEND);
	}

	public float hitchPitch(float pt) {
		float p=Mth.lerp(pt,pitchO,pitch),lift=Mth.lerp(pt,oxLiftO,oxLift);
		double ahead=kibitka()?OX_AHEAD_K:OX_AHEAD;
		return (float)Mth.clamp(p-Math.toDegrees(Math.atan2(lift-hitch()*Math.sin(Math.toRadians(p)),ahead)),-32,32);
	}

	private boolean unseenRejoin() {
		if(!(level() instanceof ServerLevel l)||l.getNearestPlayer(this,64)!=null||road<0)return false;
		var data=SettlementData.get(l);var record=Roads.road(data,road);var points=record==null?null:Roads.points(data,record);
		if(points==null)return false;
		for(int d=8;d<=24;d+=4){int i=roadPos+roadDir*d;if(!JourneyPath.valid(i,points.size()))break;
			int[] p=points.get(i),q=points.get(Math.max(0,Math.min(points.size()-1,i+roadDir*4)));
			float yaw=(float)Math.toDegrees(Math.atan2(q[1]-p[1],q[0]-p[0]))-90;
			Vec3 spot=CartSites.find(l,p[0]+.5,p[1]+.5,yaw,kibitka(),0,true,this);
			if(spot==null||l.getNearestPlayer(spot.x,spot.y,spot.z,64,false)!=null)continue;
			if(!l.getEntitiesOfClass(CartEntity.class,new net.minecraft.world.phys.AABB(spot,spot).inflate(9),c->c!=this).isEmpty())continue;
			moveTo(spot.x,spot.y,spot.z,yaw,0);oxYaw=yaw;yBodyRot=yaw;yHeadRot=yaw;
			setDeltaMovement(Vec3.ZERO);roadPos=i;detour=0;getNavigation().stop();return true;
		}return false;
	}

	/** Де стоїть віл (середина). */
	public Vec3 oxPos() {
		Vec3 hitch = position().add(Vec3.directionFromRotation(0, getYRot()).scale(hitch()));
		return hitch.add(Vec3.directionFromRotation(0, oxYaw).scale(kibitka() ? OX_AHEAD_K : OX_AHEAD));
	}

	/** Чи вперлася голова вола в стіну. */
	private boolean oxBlocked() {
		Vec3 f = Vec3.directionFromRotation(0, oxYaw), side = new Vec3(-f.z, 0, f.x);
		for (double o : pair() ? new double[] {-0.57, 0.57} : new double[] {0}) {
			Vec3 head = oxPos().add(f.scale(1.0)).add(side.scale(o));
			BlockPos hp = BlockPos.containing(head.x, getY() + 1.2, head.z);
			if (!level().getBlockState(hp).getCollisionShape(level(), hp).isEmpty())
				return true;
		}
		return false;
	}

	/**
	 * Віз — причіп: його вісь іде за зчіпкою. Пройшов d уперед — віз доповертає до вола на d·sin(кут)/дишло.
	 * Так віл повертає першим, а віз — поступово слідом.
	 */
	private void trail() {
		double dx = getX() - xo, dz = getZ() - zo;
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		double d = dx * f.x + dz * f.z;
		if (Math.abs(d) < 1e-4)
			return;
		float rel = Mth.wrapDegrees(oxYaw - getYRot());
		float turn = (float) (d * Mth.sin(rel * Mth.DEG_TO_RAD) / hitch()) * Mth.RAD_TO_DEG;
		turn = Mth.clamp(turn, -8F, 8F);
		setYRot(getYRot() + turn);
		yBodyRot = getYRot();
		yHeadRot = getYRot();
		lastTurn += turn;
		clampBend();
	}

	/** На сервері, коли правує гравець: напрям вола видно з того, куди посунулась зчіпка. */
	private void deriveOx() {
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		double hx = getX() + f.x * hitch(), hz = getZ() + f.z * hitch();
		if (!Double.isNaN(hxO)) {
			double dx = hx - hxO, dz = hz - hzO;
			if (dx * dx + dz * dz > 0.0009) {
				float y = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
				if (dx * f.x + dz * f.z < 0)
					y += 180F;
				oxYaw = y;
				clampBend();
			}
		}
		hxO = hx;
		hzO = hz;
	}

	/** Чи є щось у возі (для клієнта — малювати купу солі). */
	public boolean loaded() {
		return entityData.get(DATA_LOADED);
	}

	public boolean hasOx() {
		return entityData.get(DATA_OX);
	}

	public void setOx(boolean ox) {
		entityData.set(DATA_OX, ox);
		if (!ox)
			entityData.set(DATA_PAIR, false);
	}

	/** Пара волів у спільному ярмі (у чумаків — завжди пара). */
	public boolean pair() {
		return hasOx() && entityData.get(DATA_PAIR);
	}

	public void setPair(boolean p) {
		entityData.set(DATA_PAIR, p);
		if (p)
			entityData.set(DATA_OX, true);
	}

	public void setGuest(@Nullable UUID u) {
		guest = u;
		guestOff = 0;
	}

	@Nullable
	public UUID guest() {
		return guest;
	}

	/** Чи стоїть віз, чекаючи попутника, що зліз (true — стояти). */
	private boolean waitGuest(Entity lead) {
		if (guest == null || !(level() instanceof ServerLevel sl))
			return false;
		Player gp = sl.getPlayerByUUID(guest);
		if (gp != null && gp.getVehicle() == this) {
			guestOff = 0;
			return false;
		}
		long now = sl.getGameTime();
		SettlerEntity se = lead instanceof SettlerEntity x ? x : null;
		if (guestOff == 0) {
			guestOff = now;
			if (se != null)
				se.sayTo(guest, "Злазиш? Ну, розімни ноги. Тільки довше п'яти хвилин чекати не буду — воли стоять, а дорога не жде.");
		}
		if (now - guestOff < 6000 && gp != null && gp.distanceToSqr(this) < 64 * 64) {
			getNavigation().stop();
			return true;
		}
		if (se != null)
			se.sayTo(guest, "Ну, як знаєш. Гей, сірі, рушай — поїхали без нього!");
		guest = null;
		guestOff = 0;
		return false;
	}

	public boolean kibitka() {
		return entityData.get(DATA_KIBITKA);
	}

	void setKibitka(boolean k) {
		entityData.set(DATA_KIBITKA, k);
	}

	private double hitch() {
		return kibitka() ? HITCH_K : HITCH;
	}

	/** Кибитка висока: зіткнення вище, а ширину лишаємо — щоб пролазила шляхами й мостами. */
	@Override
	public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
		return kibitka() ? net.minecraft.world.entity.EntityDimensions.scalable(1.9F, 2.9F) : super.getDimensions(pose);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DATA_KIBITKA.equals(key))
			refreshDimensions();
	}

	/** Довгу кибитку не ховати, коли її середина за краєм екрана. */
	@Override
	public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
		return kibitka() ? super.getBoundingBoxForCulling().inflate(3.2, 1.2, 3.2) : super.getBoundingBoxForCulling();
	}

	void setAhead(@Nullable UUID u) {
		ahead = u;
	}

	int road() {
		return road;
	}

	int roadPos() {
		return roadPos;
	}

	/** Стати на стоянку (null — рушати далі). */
	void setPark(@Nullable Vec3 at, float yaw, boolean already) {
		park = at;
		parkYaw = yaw;
		parkTicks = 0;
		parkBest = 1e9;
		parkStall = 0;
		parkSettle = false;
		parked = at != null && already;
		if (at != null)
			road = -1;
	}

	/** Візник табору, що сидить на передку (null — нема). */
	@Nullable
	SettlerEntity driver() {
		return leader != null && level() instanceof ServerLevel sl && sl.getEntity(leader) instanceof SettlerEntity se && se.getVehicle() == this ? se : null;
	}

	boolean parked() {
		return park != null && parked;
	}

	/** Чи заступає дорогу віз попереду (валка не наїжджає одне на одного). */
	private long turSaid;
	private boolean turWait;

	/** Тури на дорозі попереду — віз стоїть і чекає, поки стадо перейде (беклог И 50). */
	private boolean turAhead() {
		if (tickCount % 10 != 0)
			return turWait;
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		turWait = false;
		for (TurEntity t : level().getEntitiesOfClass(TurEntity.class, getBoundingBox().inflate(9, 3, 9))) {
			Vec3 d = t.position().subtract(position());
			double fwd = d.x * f.x + d.z * f.z, side = Math.abs(d.x * f.z - d.z * f.x);
			if (fwd > 0 && fwd < 9 && side < 3.5) {
				turWait = true;
				break;
			}
		}
		if (turWait && level().getGameTime() - turSaid > 400) {
			turSaid = level().getGameTime();
			SettlerEntity drv = driver();
			if (drv != null)
				drv.say(pick("Тпру! Тури на шляху — перечекаймо.", "Тихо... Хай тури перейдуть. З биком не жартують.", "Стій, сірі. Ото звір — хай іде собі."));
		}
		return turWait;
	}

	private boolean blockedAhead() {
		if (ahead == null || !(level() instanceof ServerLevel sl) || !(sl.getEntity(ahead) instanceof CartEntity a))
			return false;
		if (a.road < 0 && a.park == null)
			return false; // передній звернув зі шляху (до села) — далі кожен сам
		Vec3 d = a.position().subtract(position());
		double gap = kibitka() || a.kibitka() ? 10 : 7.5;
		if (d.horizontalDistanceSqr() > gap * gap)
			return false;
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		return d.x * f.x + d.z * f.z > 0;
	}

	/** Їхати на своє місце в колі; на місці — обернутися й стати. */
	private void parkTick() {
		if (parked) {
			getNavigation().stop();
			// став упритул до іншого воза (застряг дорогою до місця) — коли ніхто не бачить, переставляється на вільне місце поруч
			if (tickCount % 40 == 0 && level() instanceof ServerLevel sl && sl.getNearestPlayer(this, 64) == null
					&& CartSites.occupied(sl, getX(), getY(), getZ(), getYRot(), kibitka(), this)) {
				Vec3 spot = park != null && !CartSites.occupied(sl, park.x, park.y, park.z, parkYaw, kibitka(), this)
						&& CartSites.clear(sl, park.x, park.y, park.z, parkYaw, kibitka()) ? park
						: CartSites.find(sl, getX(), getZ(), getYRot(), kibitka(), 12, true, this);
				if (spot != null && sl.getNearestPlayer(spot.x, spot.y, spot.z, 64, false) == null) {
					float yaw = spot == park ? parkYaw : getYRot();
					moveTo(spot.x, spot.y, spot.z, yaw, 0);
					yBodyRot = yaw;
					yHeadRot = yaw;
					oxYaw = yaw;
					setDeltaMovement(Vec3.ZERO);
				}
			}
			return;
		}
		parkTicks++;
		double dx = park.x - getX(), dz = park.z - getZ(), d2 = dx * dx + dz * dz;
		// поступ: хто кілька секунд не наблизився хоч на пів кроку — стає, де стоїть (віз не кружляє довкола свого місця)
		if (d2 < parkBest - 0.5) {
			parkBest = d2;
			parkStall = 0;
		} else
			parkStall++;
		if (!parkSettle) {
			boolean arrived = d2 < (kibitka() ? 6.25 : 2.2);
			// місце вже збоку чи позаду, а до нього рукою подати: віз з кіньми не розвертається на п'ятачку — стає тут
			if (!arrived && d2 < 36) {
				float to = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
				arrived = Math.abs(Mth.wrapDegrees(to - getYRot())) > 75;
			}
			if (arrived || parkStall > (d2 < 144 ? 100 : 240) || parkTicks > 600) {
				parkSettle = true;
				getNavigation().stop();
				// ставати боком, розвертаючи віз на місці, не буде: лише підбере віжки, якщо різниця невелика
				if (Math.abs(Mth.wrapDegrees(parkYaw - getYRot())) > 50)
					parkYaw = getYRot();
			}
		}
		if (parkSettle) {
			getNavigation().stop();
			float err = Mth.wrapDegrees(parkYaw - getYRot());
			if (Math.abs(err) < 4 || parkTicks > 900) {
				parked = true;
				return;
			}
			setYRot(getYRot() + Mth.clamp(err, -2F, 2F));
			yBodyRot = getYRot();
			yHeadRot = getYRot();
			oxYaw = getYRot();
			return;
		}
		if (parkTicks % 20 == 1 || getNavigation().isDone())
			if (!getNavigation().moveTo(park.x, park.y, park.z, 1.2))
				getMoveControl().setWantedPosition(park.x, park.y, park.z, 1.2); // табір на рівному — навпростець
	}

	public void setLeader(@Nullable UUID u) {
		leader = u;
		entityData.set(DATA_CHUMAK, u != null);
	}

	void driverDied(SettlerEntity driver) {
		if (!driver.getUUID().equals(leader) || kibitka() || !(level() instanceof ServerLevel server))
			return;
		driver.stopRiding();
		setLeader(null);
		setPark(null, getYRot(), false);
		setRoad(-1, 0, 1);
		getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
		if (oxOut.isEmpty()) {
			unharness(null);
		} else {
			for (UUID id : oxOut)
				if (server.getEntity(id) instanceof OxEntity ox)
					ox.releaseFromCart();
			oxOut.clear();
			setOx(false);
			oxTag = oxTag2 = null;
			entityData.set(DATA_OX_COATS, -1);
		}
		setPersistenceRequired();
	}

	public boolean chumak() {
		return entityData.get(DATA_CHUMAK);
	}

	public SimpleContainer cargo() {
		return cargo;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new Goal() { // віз чумака йде за ним, а коли чумак сидить на возі — везе його
			{
				setFlags(EnumSet.of(Goal.Flag.MOVE));
			}

			@Nullable
			private Entity lead() {
				return leader != null && level() instanceof ServerLevel sl ? sl.getEntity(leader) : null;
			}

			@Override
			public boolean canUse() {
				Entity l = lead();
				if (l == null || !hasOx())
					return false;
				if (park != null)
					return l.getVehicle() == CartEntity.this && !parked && !(l instanceof SettlerEntity sp0 && sp0.getPose() == net.minecraft.world.entity.Pose.SLEEPING);
				// у дорозі чумак уночі дрімає на возі, а воли самі йдуть шляхом (не стоять до ранку посеред степу)
				if (l.getVehicle() == CartEntity.this)
					return road >= 0 || !(l instanceof SettlerEntity se && se.getPose() == net.minecraft.world.entity.Pose.SLEEPING);
				return getPassengers().isEmpty() && distanceToSqr(l) > 12;
			}

			@Override
			public void stop() {
				getNavigation().stop();
			}

			@Override
			public void tick() {
				Entity l = lead();
				if (l == null)
					return;
				if (oxHold() && !kibitka()) {
					getNavigation().stop();
					setSpeed(0);
					setDeltaMovement(getDeltaMovement().multiply(0.6, 1, 0.6));
					return;
				}
				if (turAhead()) {
					getNavigation().stop();
					setSpeed(0);
					setDeltaMovement(getDeltaMovement().multiply(0.6, 1, 0.6));
					return;
				}
				if (park != null) {
					parkTick();
					return;
				}
				if (l.getVehicle() == CartEntity.this) {
					if(level().getGameTime()<getPersistentData().getLong("ConvoyRelease")){getNavigation().stop();setSpeed(0);return;}
					if (waitGuest(l))
						return;
					if (blockedAhead()) {
						getNavigation().stop();
						return;
					}
					Vec3 rt = roadTarget();
					// поступ: якщо віз за 3 секунди майже не зрушив — об'їхати перешкоду навігацією
					if (tickCount % 60 == 0) {
						if(lastProgress!=null&&lastProgress.distanceToSqr(position())<.5) {stalledTicks+=60;detour=120;if(stalledTicks%180==0)recoveryTicks=30;}
						else stalledTicks=0;
						lastProgress = position();
					}
					if (rt != null) {
						if(recoveryTicks>0){recoveryTicks--;getNavigation().stop();getMoveControl().setWantedPosition(rt.x,rt.y,rt.z,1);return;}
						if(stalledTicks>=600&&unseenRejoin()){stalledTicks=0;return;}
						if (detour > 0 && villageForStreet(blockPosition()) == null) {
							detour--;
							if (detour % 20 == 19 || getNavigation().isDone())
								getNavigation().moveTo(rt.x, rt.y, rt.z, 1.7);
							return;
						}
						getNavigation().stop();
						getMoveControl().setWantedPosition(rt.x, rt.y, rt.z, 1.9);
						return;
					}
					if(kibitka()){getNavigation().stop();setSpeed(0);return;}
					BlockPos t = l instanceof SettlerEntity se ? se.travelTarget() : null;
					if (t == null && l instanceof SettlerEntity se2 && level() instanceof ServerLevel sl2) {
						SettlementData.Settlement ds = SettlementData.get(sl2).byId(se2.settlementId());
						t = ds == null ? null : ds.square();
					}
					if (t == null)
						return;
					double far = t.distToCenterSqr(getX(), t.getY() + 0.5, getZ());
					if (far > 28 * 28) {
						// шлях загубився, а мета далеко (навігація так далеко не бачить) — знайти шлях знову, а ні — правувати навпростець
						if (tickCount % 40 == 0 && l instanceof SettlerEntity se3)
							findRoad(se3);
						if (detour > 0) {
							detour--;
							if (detour % 20 == 19 || getNavigation().isDone()) {
								Vec3 d = new Vec3(t.getX() + 0.5 - getX(), 0, t.getZ() + 0.5 - getZ()).normalize().scale(12);
								getNavigation().moveTo(getX() + d.x, getY(), getZ() + d.z, 1.35);
							}
							return;
						}
						getNavigation().stop();
						Vec3 d = new Vec3(t.getX() + 0.5 - getX(), 0, t.getZ() + 0.5 - getZ()).normalize().scale(6);
						getMoveControl().setWantedPosition(getX() + d.x, getY(), getZ() + d.z, 1.7);
						return;
					}
					if (tickCount % 20 == 0 || getNavigation().isDone())
						getNavigation().moveTo(t.getX() + 0.5, t.getY(), t.getZ() + 0.5, 1.35);
					return;
				}
				if (tickCount % 10 == 0)
					getNavigation().moveTo(l, 1.0);
			}
		});
	}

	// ------------------------------------------------------------------ їзда

	@Nullable
	@Override
	public LivingEntity getControllingPassenger() {
		return hasOx() && !chumak() && getFirstPassenger() instanceof Player p ? p : null;
	}

	/** W — підганяти вола (поступовий розгін), S — гальмувати, а зупинившись — помалу здавати назад, A/D — повертати дишлом. */
	@Override
	protected void tickRidden(Player player, Vec3 input) {
		super.tickRidden(player, input);
		float fwd = player.zza, side = player.xxa;
		if (fwd > 0)
			drive = Math.min(1F, drive + (drive < 0 ? 0.08F : 0.022F));
		else if (fwd < 0)
			drive = drive > 0.02F ? Math.max(0, drive - 0.07F) : Math.max(-0.35F, drive - 0.012F);
		else
			drive = Math.abs(drive) < 0.03F ? 0 : drive * 0.93F;
		if (horizontalCollision && Math.abs(drive) > 0.3F)
			drive *= 0.5F;
		if (drive > 0 && hasOx() && oxBlocked())
			drive = 0; // віл уперся в стіну
		if (broken() > 0) {
			// на трьох колесах — ледве тягнеться, вісь оре землю
			drive = Mth.clamp(drive, -0.12F, 0.2F);
			if (!level().isClientSide && Math.abs(drive) > 0.05F && tickCount % 12 == 0) {
				playSound(SoundEvents.WOOD_BREAK, 0.35F, 0.5F + random.nextFloat() * 0.2F);
				((ServerLevel) level()).sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
						level().getBlockState(blockPosition().below())), getX(), getY() + 0.1, getZ(), 6, 0.6, 0.05, 0.6, 0.05);
			}
		}
		// A/D — повертаєш вола; віз іде за ним сам (див. trail)
		if (side != 0)
			steerOx(-side * (2.2F + 2.6F * Math.min(1F, Math.abs(drive))), 5F);
		yBodyRot = getYRot();
		yHeadRot = getYRot();
		setXRot(0);
	}

	@Override
	protected Vec3 getRiddenInput(Player player, Vec3 input) {
		// що крутіше вивернутий віл, то повільніше йде віз
		float bend = Mth.wrapDegrees(oxYaw - getYRot()) * Mth.DEG_TO_RAD;
		return new Vec3(0, 0, drive * Math.max(0.35F, Mth.cos(bend)));
	}

	@Override
	protected float getRiddenSpeed(Player player) {
		return pair() ? 0.14F : 0.11F;
	}

	/** Камера візника повертає разом із возом (як у човні). */
	@Override
	protected void positionRider(Entity passenger, Entity.MoveFunction f) {
		if (!hasPassenger(passenger))
			return;
		Vec3 dir = Vec3.directionFromRotation(0, getYRot());
		if (passenger instanceof SettlerEntity sl && sl.getPose() == net.minecraft.world.entity.Pose.SLEEPING) {
			// спить на возі: ногами до задка, головою до передка
			Vec3 d = dir;
			Vec3 at = tilted(-0.85, kibitka() ? 1.38 : 0.85);
			f.accept(passenger, getX() + d.x * at.x, getY() + at.y, getZ() + d.z * at.x);
			float yw = SettlerEntity.lieYaw(d.x, d.z);
			sl.setYRot(yw);
			sl.yBodyRot = yw;
			sl.yBodyRotO = yw;
			sl.setYHeadRot(yw);
			return;
		}
		// лава на передку: двоє — пліч-о-пліч (гравець — ліворуч, візник — праворуч), сам візник чумака — праворуч;
		// місце рахується з порядку пасажирів (однаковий і на сервері, і в гравця), тож двоє не сідають одне в одного;
		// віз нахилився — лава піднялася чи опустилася разом із передком
		java.util.List<Entity> ps = getPassengers();
		double lat = 0, wide = kibitka() ? 1.3 : 1;
		if (ps.size() >= 2) {
			boolean left = passenger instanceof Player || !(ps.get(0) instanceof Player) && !(ps.get(1) instanceof Player) && ps.indexOf(passenger) == 1;
			lat = (left ? -0.42 : 0.36) * wide;
		} else if (chumak())
			lat = (passenger instanceof Player ? -0.4 : 0.3) * wide;
		Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90).scale(lat);
		Vec3 at = tilted(kibitka() ? 2.87 : BENCH_AHEAD, getPassengersRidingOffset() - 0.35);
		f.accept(passenger, getX() + dir.x * at.x + side.x, getY() + at.y, getZ() + dir.z * at.x + side.z);
		if (passenger instanceof LivingEntity le && !(passenger instanceof Player)) {
			le.setYRot(getYRot());
			le.yBodyRot = getYRot();
			le.setYHeadRot(getYRot());
			le.setXRot(0);
			return;
		}
		if (lastTurn != 0) {
			passenger.setYRot(passenger.getYRot() + lastTurn);
			passenger.setYHeadRot(passenger.getYHeadRot() + lastTurn);
			lastTurn = 0;
		}
	}

	/**
	 * Точка на возі (ahead — уперед від осі, up — над низом воза) з нахилом воза: модель повертається довкола висоти 0,5
	 * блока (див. SettlementRenderers), тож лава на передку на підйомі вища й трохи ближча. {уперед, вгору}.
	 */
	private Vec3 tilted(double ahead, double up) {
		double p = Math.toRadians(pitch), u = up - 0.5;
		if (Math.abs(p) < 1e-3)
			return new Vec3(ahead, up, 0);
		return new Vec3(ahead * Math.cos(p) - u * Math.sin(p), 0.5 + ahead * Math.sin(p) + u * Math.cos(p), 0);
	}

	@Override
	protected void addPassenger(Entity e) {
		super.addPassenger(e);
		drive = 0;
		if (!level().isClientSide && e instanceof Player p && leader != null)
			p.displayClientMessage(Component.literal("§7Сидиш на передку поруч із чумаком. Shift — злізти (віз почекає 5 хвилин)."), true);
		else if (!level().isClientSide && e instanceof Player p)
			p.displayClientMessage(Component.literal("§7W — підганяти вола, S — гальмувати/назад, A/D — повертати. Присядь, щоб зійти."), true);
	}

	@Nullable
	private OxEntity leashedOx(Player p) {
		return level().getEntitiesOfClass(OxEntity.class, getBoundingBox().inflate(10), o -> o.getLeashHolder() == p && !o.isBaby()).stream().findFirst().orElse(null);
	}

	private void harness(OxEntity o, Player player) {
		CompoundTag t = new CompoundTag();
		o.saveWithoutId(t);
		t.remove("UUID");
		t.remove("Leash");
		boolean second = hasOx();
		if (second)
			oxTag2 = t;
		else
			oxTag = t;
		int cs = entityData.get(DATA_OX_COATS);
		entityData.set(DATA_OX_COATS, second ? (cs < 0 ? o.coat() : cs & 15) | o.coat() << 4 : o.coat() | o.coat() << 4);
		o.dropLeash(true, false);
		if (!player.getAbilities().instabuild)
			player.getInventory().placeItemBackInInventory(new ItemStack(Items.LEAD));
		o.discard();
		if (second) {
			setPair(true);
		} else {
			setOx(true);
			oxYaw = getYRot();
		}
		playSound(SoundEvents.COW_AMBIENT, 1F, 0.65F);
		playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 1F, 0.8F);
		player.displayClientMessage(Component.literal(second ? "§7Тепер пара волів у спільному ярмі — віз піде швидше." : "§7Вола запряжено. Сідай і рушай! Підведи ще одного — буде пара."), true);
	}

	/** Випрягти вола: він стає поруч з возом, прив'язаний до гравця (якщо є повідець). */
	@Nullable
	private OxEntity unharness(@Nullable Player leashTo) {
		if (!hasOx() || !(level() instanceof ServerLevel sl))
			return null;
		boolean two = pair();
		Vec3 f = Vec3.directionFromRotation(0, oxYaw), side = new Vec3(-f.z, 0, f.x), front = oxPos();
		OxEntity first = null;
		for (int k = 0; k < (two ? 2 : 1); k++) {
			OxEntity o = SettlementContent.ox.create(sl);
			if (o == null)
				continue;
			CompoundTag t = k == 0 ? oxTag : oxTag2;
			if (t != null)
				o.load(t);
			else
				o.setCoat(oxCoat(k));
			Vec3 at = two ? front.add(side.scale(k == 0 ? -0.8 : 0.8)) : front;
			o.moveTo(at.x, getY(), at.z, oxYaw, 0);
			o.setPersistenceRequired();
			if (leashTo != null)
				o.setLeashedTo(leashTo, true);
			sl.addFreshEntity(o);
			if (first == null)
				first = o;
		}
		setOx(false);
		oxTag = oxTag2 = null;
		entityData.set(DATA_OX_COATS, -1);
		return first;
	}

	@Override
	public double getPassengersRidingOffset() {
		return kibitka() ? 1.42 : BENCH_Y;
	}

	@Override
	protected boolean canAddPassenger(Entity e) {
		return getPassengers().isEmpty() || leader != null && getPassengers().size() < 2;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeLeashed(Player p) {
		return false;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND)
			return InteractionResult.PASS;
		ItemStack st = player.getItemInHand(hand);
		if (level().isClientSide)
			return InteractionResult.SUCCESS;
		if (kibitka()) {
			player.displayClientMessage(Component.literal("§7Це кибитка мандрівного табору. Поговори з людьми — вони й поторгують, і поворожать."), true);
			return InteractionResult.CONSUME;
		}
		if (!pair() && leader == null) {
			OxEntity o = leashedOx(player);
			if (o != null) {
				harness(o, player);
				return InteractionResult.CONSUME;
			}
		}
		if (hasOx() && leader == null && player.isShiftKeyDown() && st.is(Items.LEAD) && getPassengers().isEmpty()) {
			if (unharness(player) != null && !player.getAbilities().instabuild)
				st.shrink(1);
			playSound(SoundEvents.LEASH_KNOT_PLACE, 1F, 1F);
			player.displayClientMessage(Component.literal("§7Вола випряжено."), true);
			return InteractionResult.CONSUME;
		}
		if (st.is(SettlementContent.oxItem) && !pair()) {
			if (hasOx())
				setPair(true);
			else
				setOx(true);
			if (!player.getAbilities().instabuild)
				st.shrink(1);
			playSound(SoundEvents.COW_AMBIENT, 1F, 0.7F);
			player.displayClientMessage(Component.literal("§7Вола запряжено. Сідай і рушай!"), true);
			return InteractionResult.CONSUME;
		}
		if (leader != null && !player.isShiftKeyDown() && player.getUUID().equals(guest) && !getPassengers().contains(player) && getPassengers().size() < 2) {
			player.startRiding(this, true);
			guestOff = 0;
			return InteractionResult.CONSUME;
		}
		if (player.isShiftKeyDown() || leader != null) {
			if (leader != null && !player.isShiftKeyDown()) {
				player.displayClientMessage(Component.literal("§7Це чумацький віз. Поговори з чумаком, якщо хочеш купити."), true);
				return InteractionResult.CONSUME;
			}
			if (leader != null)
				return InteractionResult.CONSUME;
			player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, cargo), Component.literal("Чумацький віз")));
			playSound(SoundEvents.CHEST_OPEN, 0.6F, 1F);
			return InteractionResult.CONSUME;
		}
		if (!hasOx()) {
			player.displayClientMessage(Component.literal("§7Без вола віз не поїде. Підведи вола на повідку й натисни на віз."), true);
			return InteractionResult.CONSUME;
		}
		if (getPassengers().isEmpty()) {
			player.startRiding(this);
			return InteractionResult.CONSUME;
		}
		return InteractionResult.PASS;
	}

	// ------------------------------------------------------------------ тік

	@Override
	public void tick() {
		oxYawO = oxYaw;
		super.tick();
		if (!hasOx())
			oxYaw = getYRot();
		else if (isControlledByLocalInstance())
			trail(); // візник (у себе) чи сам віз (на сервері) — справжня зчіпка
		else if (!level().isClientSide)
			deriveOx(); // гравець править — сервер бачить, куди тягне віл
		else
			oxYaw = Mth.rotLerp(0.5F, oxYaw, entityData.get(DATA_OX_YAW)); // інші бачать вола із сервера
		if (level().isClientSide) {
			slope();
			oxAnim();
			return;
		}
		if (leader != null && road >= 0 && getFirstPassenger() instanceof SettlerEntity && level() instanceof ServerLevel server
				&& BridgeStyles.stall(this, server, true)) {
			getNavigation().stop();
			setDeltaMovement(0, getDeltaMovement().y, 0);
		}
		if (tickCount % 20 == 3 && leader != null && hasOx() && !kibitka() && level() instanceof ServerLevel osl)
			oxLife(osl);
		if (Math.abs(Mth.wrapDegrees(entityData.get(DATA_OX_YAW) - oxYaw)) > 0.5F)
			entityData.set(DATA_OX_YAW, Mth.wrapDegrees(oxYaw));
		if (hitTime > 0 && --hitTime == 0)
			hits = 0;
		if (tickCount % 10 == 0 && loaded() == cargo.isEmpty())
			entityData.set(DATA_LOADED, !cargo.isEmpty());
		if (tickCount % 16 == 0 && getDeltaMovement().horizontalDistanceSqr() > 0.002 && hasOx())
			playSound(SoundEvents.WOOD_STEP, 0.5F, 0.6F);
		if (tickCount % 200 == 0 && hasOx() && random.nextInt(4) == 0)
			playSound(kibitka() ? SoundEvents.HORSE_AMBIENT : SoundEvents.COW_AMBIENT, 0.6F, kibitka() ? 1F : 0.6F);
		if (tickCount % 40 == 0 && getFirstPassenger() instanceof ServerPlayer sp)
			wolves(sp);
		if (tickCount % 20 == 0 && leader == null && broken() == 0)
			besieged();
		if (repairLeft > 0)
			repairTick();
		if (tickCount % 20 == 0 && leader != null)
			Services.cartTick(this, leader);
		if (tickCount % 100 == 0 && road >= 0 && leader != null && !kibitka() && level().getNearestPlayer(this, 144) == null && level() instanceof ServerLevel sl) {
			// валка поїхала далеко від гравців — далі її шлях уже не видно
			Entity ld = sl.getEntity(leader);
			if (ld != null)
				ld.discard();
			discard();
		}
	}

	/** Верх землі під точкою (не вище кроку над возом). */
	private double ground(double x, double z) {
		int bx = Mth.floor(x), bz = Mth.floor(z), by = Mth.floor(getY() + 0.01);
		for (int y = by + 1; y >= by - 3; y--) {
			BlockPos q = new BlockPos(bx, y, bz);
			var sh = level().getBlockState(q).getCollisionShape(level(), q);
			if (!sh.isEmpty())
				return y + sh.max(net.minecraft.core.Direction.Axis.Y);
		}
		return getY() - 1;
	}

	/** Воли ступають на уступ першими, віз нахиляється, а на рівному — вирівнюється. */
	private void slope() {
		pitchO = pitch;
		oxLiftO = oxLift;
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		double fr = ground(getX() + f.x * 0.85, getZ() + f.z * 0.85), bk = ground(getX() - f.x * 0.85, getZ() - f.z * 0.85);
		fr = Mth.clamp(fr, getY() - 1, getY() + 1);
		bk = Mth.clamp(bk, getY() - 1, getY() + 1);
		float target = (float) Mth.clamp(Math.toDegrees(Math.atan2(fr - bk, 1.7)), -28, 28);
		pitch += (target - pitch) * 0.25F;
		if (hasOx()) {
			Vec3 o = oxPos();
			float lift = (float) Mth.clamp(ground(o.x, o.z) - getY(), -1.2, 1.1);
			oxLift += (lift - oxLift) * 0.3F;
		} else
			oxLift = 0;
	}

	/** Сіль уночі в степу приваблює вовків. */
	private void wolves(ServerPlayer sp) {
		ServerLevel l = (ServerLevel) level();
		if (!Mystery.night(l) || l.getGameTime() - lastWolves < 6000 || random.nextInt(25) != 0)
			return;
		boolean salt = BoardQuests.count(sp.getInventory(), SettlementContent.salt) > 0;
		for (int i = 0; i < cargo.getContainerSize(); i++)
			salt |= cargo.getItem(i).is(SettlementContent.salt);
		if (!salt || SettlementData.get(l).near(blockPosition(), 32) != null)
			return;
		lastWolves = l.getGameTime();
		int n = 2 + random.nextInt(2);
		for (int i = 0; i < n; i++) {
			Wolf w = EntityType.WOLF.create(l);
			if (w == null)
				continue;
			double a = random.nextDouble() * Math.PI * 2;
			BlockPos p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockPosition().offset((int) (Math.cos(a) * 14), 0, (int) (Math.sin(a) * 14)));
			w.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
			w.setRemainingPersistentAngerTime(1200);
			w.setPersistentAngerTarget(sp.getUUID());
			w.setTarget(sp);
			l.addFreshEntity(w);
		}
		l.playSound(null, blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 2F, 0.9F);
		sp.displayClientMessage(Component.literal("§cВовки почули сіль! Тримайся, чумаче!"), false);
	}

	// ------------------------------------------------------------------ ламання

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || isRemoved())
			return false;
		if (leader != null)
			return false;
		if (!(source.getEntity() instanceof Player p)) {
			// напад: звір, нежить, стріла, вибух — віз тріщить, а далі відпадає колесо
			boolean blast = source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION);
			if (source.getEntity() == null && !blast || broken() > 0)
				return false;
			playSound(SoundEvents.WOOD_HIT, 1F, 0.7F);
			batter(blast ? amount * 1.5F : amount);
			return true;
		}
		hits++;
		hitTime = 60;
		playSound(SoundEvents.WOOD_HIT, 1F, 0.8F);
		if (hits >= 3 || p.getAbilities().instabuild) {
			// поламаний віз розбирається хіба на дошки — цілий складається назад у віз
			if (!p.getAbilities().instabuild)
				spawnAtLocation(broken() > 0 ? new ItemStack(Items.SPRUCE_PLANKS, 6) : new ItemStack(SettlementContent.cartItem));
			unharness(null);
			Containers.dropContents(level(), blockPosition(), cargo);
			playSound(SoundEvents.WOOD_BREAK, 1F, 0.8F);
			discard();
		}
		return true;
	}

	public int broken() {
		return entityData.get(DATA_BROKEN);
	}

	/** Звірі й нежить, що кинулися на візника, гризуть і б'ють віз — колеса, полудрабки. */
	private void besieged() {
		Entity rider = getFirstPassenger();
		for (Mob m : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(1.6, 0.5, 1.6), x -> x.isAlive() && x != this && x.getTarget() != null
				&& (x.getTarget() == rider || x.getTarget() == this) && (x instanceof net.minecraft.world.entity.monster.Enemy || x instanceof Wolf))) {
			m.swing(InteractionHand.MAIN_HAND);
			playSound(SoundEvents.WOOD_HIT, 0.8F, 0.7F + random.nextFloat() * 0.2F);
			batter(1.5F);
			if (broken() > 0)
				return;
		}
	}

	/** Для перевірки: зламати одразу. */
	void breakNow() {
		if (broken() == 0)
			batter(WEAR_LIMIT);
	}

	private void batter(float amount) {
		wear += amount;
		if (wear >= WEAR_LIMIT && broken() == 0)
			breakDown();
	}

	/** Відпадає колесо, сиплються тріски й частина вантажу. */
	private void breakDown() {
		ServerLevel l = (ServerLevel) level();
		int wheel = 1 + random.nextInt(4);
		entityData.set(DATA_BROKEN, wheel);
		drive = 0;
		l.playSound(null, blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.NEUTRAL, 1.4F, 0.6F);
		l.playSound(null, blockPosition(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.NEUTRAL, 0.9F, 0.8F);
		l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
				net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS.defaultBlockState()), getX(), getY() + 0.6, getZ(), 40, 0.8, 0.4, 1.0, 0.1);
		spawnAtLocation(new ItemStack(Items.STICK, 2 + random.nextInt(3)));
		spawnAtLocation(new ItemStack(Items.SPRUCE_SLAB, 1 + random.nextInt(2)));
		// з перехнябленого воза вивалюється кожен третій мішок
		for (int i = 0; i < cargo.getContainerSize(); i++)
			if (!cargo.getItem(i).isEmpty() && random.nextInt(3) == 0)
				spawnAtLocation(cargo.removeItemNoUpdate(i), 0.5F);
		if (getFirstPassenger() instanceof ServerPlayer sp)
			sp.displayClientMessage(Component.literal("§cТріснула вісь — відпало колесо! Віз ледве тягнеться: доведи його до кузні, коваль полагодить."), false);
	}

	/** Коваль узявся лагодити: підходить до воза й стукає, поки не насадить колесо. */
	boolean startRepair(SettlerEntity smith) {
		if (broken() == 0 || repairLeft > 0)
			return false;
		repairer = smith.getUUID();
		repairLeft = 140;
		return true;
	}

	boolean repairing() {
		return repairLeft > 0;
	}

	/** Де стати ковалеві: біля того колеса, що відпало. */
	private Vec3 repairSpot() {
		int[][] at = {{1, -1}, {-1, -1}, {1, 1}, {-1, 1}};
		int[] w = at[Math.max(0, broken() - 1)];
		// +x моделі — лівий бік воза (модель малюється дзеркально), -z — перед
		Vec3 left = Vec3.directionFromRotation(0, getYRot() - 90), fwd = Vec3.directionFromRotation(0, getYRot());
		return position().add(left.scale(w[0] * 1.6)).add(fwd.scale(-w[1] * 0.7));
	}

	private void repairTick() {
		ServerLevel l = (ServerLevel) level();
		if (repairer == null || !(l.getEntity(repairer) instanceof SettlerEntity smith) || !smith.isAlive() || smith.distanceToSqr(this) > 30 * 30) {
			// коваль не прийшов — віз так і лишився поламаний, можна попросити ще
			repairLeft = 0;
			repairer = null;
			return;
		}
		smith.keepTalking();
		Vec3 spot = repairSpot();
		if (smith.distanceToSqr(spot) > 1.4) {
			if (tickCount % 10 == 0)
				smith.getNavigation().moveTo(spot.x, spot.y, spot.z, 0.7);
			return;
		}
		smith.getNavigation().stop();
		smith.getLookControl().setLookAt(getX(), getY() + 0.4, getZ());
		if (smith.activity() != SettlerEntity.BUILD)
			smith.travelActivity(SettlerEntity.BUILD);
		if (--repairLeft % 14 == 0) {
			smith.swing(InteractionHand.MAIN_HAND);
			l.playSound(null, blockPosition(), repairLeft % 28 == 0 ? SoundEvents.ANVIL_USE : SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.7F, 0.9F + random.nextFloat() * 0.2F);
			l.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, spot.x, getY() + 0.5, spot.z, 4, 0.2, 0.2, 0.2, 0.05);
		}
		if (repairLeft <= 0) {
			entityData.set(DATA_BROKEN, 0);
			wear = 0;
			repairer = null;
			smith.travelActivity(SettlerEntity.IDLE);
			smith.stopTalking();
			l.playSound(null, blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.NEUTRAL, 0.5F, 1.3F);
			Player near = l.getNearestPlayer(this, 16);
			if (near != null)
				near.displayClientMessage(Component.literal("§6" + smith.personName() + "§f: Готово — колесо нове, шина гаряча, вісь як влита. Їдьте з Богом!"), false);
		}
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.WOOD_HIT;
	}

	@Nullable
	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	public boolean isPersistenceRequired() {
		return true;
	}

	// ------------------------------------------------------------------ збереження

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putBoolean("Ox", hasOx());
		t.put("Cargo", cargo.createTag());
		if (oxTag != null)
			t.put("OxData", oxTag);
		if (oxTag2 != null)
			t.put("OxData2", oxTag2);
		t.putBoolean("Pair", pair());
		if (leader != null)
			t.putUUID("Leader", leader);
		if (guest != null)
			t.putUUID("Guest", guest);
		t.putLong("GuestOff", guestOff);
		t.putInt("Road", road);
		t.putInt("RoadPos", roadPos);
		t.putInt("RoadDir", roadDir);
		t.putFloat("OxYaw", oxYaw);
		t.putInt("Broken", broken());
		t.putFloat("Wear", wear);
		t.putBoolean("Kibitka", kibitka());
		t.putByte("OxAct", (byte) oxAct());
		t.putLong("LastRest", lastRest);
		t.putInt("RestS", restS);
		net.minecraft.nbt.ListTag outs = new net.minecraft.nbt.ListTag();
		for (UUID u : oxOut)
			outs.add(net.minecraft.nbt.NbtUtils.createUUID(u));
		t.put("OxOut", outs);
		if (ahead != null)
			t.putUUID("Ahead", ahead);
		if (park != null) {
			t.putDouble("PX", park.x);
			t.putDouble("PY", park.y);
			t.putDouble("PZ", park.z);
			t.putFloat("PYaw", parkYaw);
			t.putBoolean("Parked", parked);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		setOx(t.getBoolean("Ox"));
		cargo.fromTag(t.getList("Cargo", 10));
		oxTag = t.contains("OxData") ? t.getCompound("OxData") : null;
		oxTag2 = t.contains("OxData2") ? t.getCompound("OxData2") : null;
		if (t.getBoolean("Pair"))
			setPair(true);
		setLeader(t.hasUUID("Leader") ? t.getUUID("Leader") : null);
		guest = t.hasUUID("Guest") ? t.getUUID("Guest") : null;
		guestOff = t.getLong("GuestOff");
		road = t.contains("Road") ? t.getInt("Road") : -1;
		roadPos = t.getInt("RoadPos");
		roadDir = t.contains("RoadDir") ? t.getInt("RoadDir") : 1;
		oxYaw = oxYawO = t.contains("OxYaw") ? t.getFloat("OxYaw") : getYRot();
		entityData.set(DATA_BROKEN, t.getInt("Broken"));
		wear = t.getFloat("Wear");
		setKibitka(t.getBoolean("Kibitka"));
		setOxAct(t.getByte("OxAct") == OX_BALK ? OX_PULL : t.getByte("OxAct"));
		lastRest = t.getLong("LastRest");
		restS = t.getInt("RestS");
		oxOut.clear();
		for (net.minecraft.nbt.Tag u : t.getList("OxOut", 11))
			oxOut.add(net.minecraft.nbt.NbtUtils.loadUUID(u));
		if (oxAct() == OX_REST && restS <= 0)
			setOxAct(OX_PULL);
		ahead = t.hasUUID("Ahead") ? t.getUUID("Ahead") : null;
		if (t.contains("PX")) {
			park = new Vec3(t.getDouble("PX"), t.getDouble("PY"), t.getDouble("PZ"));
			parkYaw = t.getFloat("PYaw");
			parked = t.getBoolean("Parked");
		}
	}
}
