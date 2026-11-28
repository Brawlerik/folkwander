package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;

/**
 * Воляча упряжка на господарстві (беклог І 54, 56): пара волів у спільному ярмі з дерев'яним плугом (PLOUGH) або з гарбою
 * (WAGON). Живе лише поки триває робота: господар запрягає двох волів із загону (вони зникають — з'являється упряжка точно
 * там, де стояли), а після роботи розпрягає (воли знову окремі, з тим самим загоном). Їде плавно, з обмеженим поворотом;
 * плуг позаду перетворює ґрунт на ріллю, але лише в межах свого поля й не чіпаючи засіяного. Якщо господар зник (вивантажився,
 * сервер перезапустився), упряжка за пів хвилини сама йде до загону й розпрягається — воли не губляться.
 */
public class FarmTeamEntity extends PathfinderMob {
	public static final int PLOUGH = 0, WAGON = 1;
	/** Відстані від середини пари волів (метри): де плуг ріже землю, де центр гарби, де йде орач. */
	public static final double PLOUGH_BACK = 1.85, WAGON_BACK = 2.2, PLOUGHMAN_BACK = 3.1;
	public static final double OX_SIDE = 0.56;

	private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(FarmTeamEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LOAD = SynchedEntityData.defineId(FarmTeamEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_STRAIN = SynchedEntityData.defineId(FarmTeamEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_REST = SynchedEntityData.defineId(FarmTeamEntity.class, EntityDataSerializers.BOOLEAN);
	/** Окраси волів у ярмі: лівий | правий << 4. */
	private static final EntityDataAccessor<Integer> DATA_COATS = SynchedEntityData.defineId(FarmTeamEntity.class, EntityDataSerializers.INT);
	/** Запряжений кінь (масть ванільного коня) або -1 — пара волів. */
	private static final EntityDataAccessor<Integer> DATA_HORSE = SynchedEntityData.defineId(FarmTeamEntity.class, EntityDataSerializers.INT);

	// ---- упряжка гравця (ТЗ V.7): гравець сам запрягає й іде за плугом
	private boolean byPlayer;
	@Nullable
	private java.util.UUID driver;
	@Nullable
	private CompoundTag horseTag;
	private int lonely;

	// клієнт
	private float strain, strainO, rest, restO;
	public float roll, rollO;

	// сервер
	private final List<Vec3> route = new ArrayList<>();
	private int idx, idle, stuckT, restT;
	private boolean ploughing, hold, steering;
	private double speed = 0.12;
	private Vec3 lastPos = Vec3.ZERO;
	@Nullable
	private Farms.Farm farm;
	@Nullable
	private Farms.Field field;
	/** Куди вертатися самим, якщо господар зник: місце перед загоном, куди дивитися, сам загін, де лежав плуг. */
	@Nullable
	BlockPos pen, plugAt;
	@Nullable
	Vec3 home;
	float homeYaw;
	int settlement = -1;
	private boolean goingHome;

	public FarmTeamEntity(EntityType<? extends FarmTeamEntity> type, Level level) {
		super(type, level);
		setMaxUpStep(1.0F);
		setPersistenceRequired();
		moveControl = new MoveControl(this) {
			@Override
			public void tick() {
				if (!steering)
					super.tick();
			}
		};
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.17).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_MODE, PLOUGH);
		entityData.define(DATA_LOAD, 0);
		entityData.define(DATA_STRAIN, false);
		entityData.define(DATA_REST, false);
		entityData.define(DATA_COATS, 0);
		entityData.define(DATA_HORSE, -1);
	}

	// ------------------------------------------------------------------ для рендера

	/** Масть запряженого коня або -1, коли в ярмі воли. */
	public int horse() {
		return entityData.get(DATA_HORSE);
	}

	public int mode() {
		return entityData.get(DATA_MODE);
	}

	public int load() {
		return entityData.get(DATA_LOAD);
	}

	public void setLoad(int n) {
		entityData.set(DATA_LOAD, Mth.clamp(n, 0, 8));
	}

	/** Наскільки налягають на ярмо (0..1, плавно). */
	public float strain(float pt) {
		return Mth.lerp(pt, strainO, strain);
	}

	/** Стоять — опустили голови, скубуть траву. */
	public float rest(float pt) {
		return Mth.lerp(pt, restO, rest);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			strainO = strain;
			restO = rest;
			strain = Mth.approach(strain, entityData.get(DATA_STRAIN) ? 1 : 0, 0.05F);
			rest = Mth.approach(rest, entityData.get(DATA_REST) ? 1 : 0, 0.03F);
			rollO = roll;
			double dx = getX() - xo, dz = getZ() - zo;
			// колеса гарби (радіус ~0,57 м) котяться в той бік, куди їде упряжка
			Vec3 f = Vec3.directionFromRotation(0, yBodyRot);
			roll -= (float) ((dx * f.x + dz * f.z) / 0.57);
		}
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(3, 1, 3);
	}

	// ------------------------------------------------------------------ керування (Farms)

	/** Поїхати маршрутом. plough — плуг у землі (ріже лише в межах ділянки). */
	public void drive(List<Vec3> r, boolean plough, @Nullable Farms.Farm farm, @Nullable Farms.Field field, double spd) {
		route.clear();
		route.addAll(r);
		idx = 0;
		ploughing = plough;
		this.farm = farm;
		this.field = field;
		speed = spd;
		hold = false;
		stuckT = 0;
	}

	/** Їхати до точки — стежкою (обходячи перешкоди), а наприкінці стати точно на місце. */
	public void driveTo(Vec3 to, double spd) {
		drive(pathTo(to), false, null, null, spd);
	}

	public boolean arrived() {
		return idx >= route.size();
	}

	public void hold(boolean h) {
		hold = h;
	}

	/** Господар на місці — упряжка не сама собі. */
	public void touch() {
		idle = 0;
	}

	public boolean ploughing() {
		return ploughing && !arrived();
	}

	/** Точка позаду (на відстані d) — де йде орач чи стоїть гарба. */
	public Vec3 behind(double d) {
		return position().subtract(Vec3.directionFromRotation(0, getYRot()).scale(d));
	}

	/** Точка збоку (праворуч додатне). */
	public Vec3 side(double d, double back) {
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		return position().add(-f.z * d, 0, f.x * d).subtract(f.scale(back));
	}

	public Vec3 forward() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	List<Vec3> pathTo(Vec3 to) {
		List<Vec3> out = new ArrayList<>();
		Path p = getNavigation().createPath(BlockPos.containing(to), 1);
		if (p != null)
			for (int i = 1; i < p.getNodeCount(); i++) {
				Node n = p.getNode(i);
				// лише кожен другий вузол — плавніша дорога
				if (i % 2 == 0 || i == p.getNodeCount() - 1)
					out.add(new Vec3(n.x + 0.5, n.y, n.z + 0.5));
			}
		out.add(to);
		return out;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel l))
			return;
		if (byPlayer) {
			drivenByPlayer(l);
			return;
		}
		idle++;
		if (idle > 600 && !goingHome) {
			// господаря нема — самі до загону
			goingHome = true;
			if (home != null)
				driveTo(home, 0.12);
		}
		if (goingHome && (arrived() || home == null)) {
			if (home != null)
				turnTo(homeYaw, 4);
			if (home == null || Math.abs(Mth.wrapDegrees(getYRot() - homeYaw)) < 8 || stuckT > 200)
				unhitch(l);
			return;
		}
		boolean moving = false;
		if (!route.isEmpty() && !hold && idx < route.size()) {
			steering = true;
			Vec3 t = route.get(idx);
			double dx = t.x - getX(), dz = t.z - getZ(), dist = Math.sqrt(dx * dx + dz * dz);
			if (dist < (idx == route.size() - 1 ? 0.25 : 0.7)) {
				idx++;
				setZza(0);
				setSpeed(0);
			} else {
				float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
				float diff = Mth.wrapDegrees(want - getYRot());
				turnTo(want, ploughing ? 3.2F : 4.5F);
				// круто повертають — на місці, поволі; останні кроки — тихіше
				double k = Math.abs(diff) > 70 ? 0.25 : Math.abs(diff) > 30 ? 0.6 : 1;
				if (idx == route.size() - 1 && dist < 1.5)
					k *= 0.5;
				setSpeed((float) (speed * k));
				setZza(1);
				moving = true;
			}
		} else {
			steering = !route.isEmpty();
			setZza(0);
			setSpeed(0);
			getNavigation().stop();
		}
		// застрягли — пробують далі, а як ні — пропускають точку
		if (moving) {
			if (position().distanceToSqr(lastPos) < 0.0004) {
				if (++stuckT % 30 == 0)
					getJumpControl().jump();
				if (stuckT > 90 && idx < route.size()) {
					idx++;
					stuckT = 0;
				}
			} else
				stuckT = 0;
		}
		lastPos = position();
		entityData.set(DATA_STRAIN, moving && ploughing);
		if (moving)
			restT = 0;
		else
			restT++;
		entityData.set(DATA_REST, restT > 120);
		if (moving && ploughing)
			plough(l);
		if (tickCount % 240 == 0 && random.nextInt(3) == 0)
			playSound(SoundEvents.COW_AMBIENT, 0.6F, 0.55F + random.nextFloat() * 0.1F);
		if (moving && mode() == WAGON && tickCount % 30 == 0)
			playSound(SoundEvents.WOOD_STEP, 0.4F, 0.6F);
	}

	/**
	 * Гравець тримається за чепіги: упряжка йде, поки він іде позаду (близько до місця орача), і повертає туди, куди він
	 * дивиться. Присів — стали. Кінь ходить приблизно на чверть швидше й повертає крутіше; воли — повільніше, ширшим
	 * розворотом. На крутому повороті плуг виймають із землі — борозни там нема.
	 */
	private void drivenByPlayer(ServerLevel l) {
		net.minecraft.world.entity.player.Player p = driver == null ? null : l.getPlayerByUUID(driver);
		boolean horse = horse() >= 0;
		if (p == null || p.isSpectator() || p.distanceToSqr(this) > 24 * 24) {
			stand();
			// покинули упряжку надовго — тварини самі розпрягаються тут же (не губляться)
			if (++lonely > 20 * 120)
				unhitch(l);
			return;
		}
		lonely = 0;
		Vec3 spot = behind(PLOUGHMAN_BACK);
		double dx = p.getX() - spot.x, dz = p.getZ() - spot.z;
		double d = Math.sqrt(dx * dx + dz * dz);
		float diff = Mth.wrapDegrees(p.getYRot() - getYRot());
		boolean go = !p.isShiftKeyDown() && d < 1.5 && Math.abs(diff) < 110 && Math.abs(p.getY() - getY()) < 2;
		if (!go) {
			stand();
			entityData.set(DATA_STRAIN, false);
			entityData.set(DATA_REST, ++restT > 160);
			return;
		}
		restT = 0;
		steering = true;
		turnTo(p.getYRot(), horse ? 5.5F : 3F);
		double k = Math.abs(diff) > 45 ? 0.35 : Math.abs(diff) > 20 ? 0.7 : 1;
		setSpeed((float) ((horse ? 0.15 : 0.12) * k));
		setZza(1);
		ploughing = Math.abs(diff) < 25; // на повороті плуг піднімають
		entityData.set(DATA_STRAIN, ploughing);
		entityData.set(DATA_REST, false);
		if (ploughing)
			plough(l);
		if (tickCount % 40 == 0)
			l.playSound(null, spot.x, getY(), spot.z, SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 0.35F, 0.5F + random.nextFloat() * 0.1F); // рипить
		if (tickCount % 200 == 0 && random.nextInt(2) == 0)
			playSound(horse ? SoundEvents.HORSE_BREATHE : SoundEvents.COW_AMBIENT, 0.6F, horse ? 1F : 0.55F);
	}

	private void stand() {
		steering = true;
		setZza(0);
		setSpeed(0);
		getNavigation().stop();
	}

	/** Гравець не оре доріг, клумб і стежок: лише звичайну землю й траву, над якою нема квітів. */
	private static boolean playerMayTill(ServerLevel l, BlockPos g) {
		BlockState gs = l.getBlockState(g), up = l.getBlockState(g.above());
		if (gs.is(Blocks.COARSE_DIRT) || gs.is(Blocks.ROOTED_DIRT) || gs.is(Blocks.DIRT_PATH) || gs.is(Blocks.MOSS_BLOCK) || gs.is(Blocks.PODZOL))
			return false;
		if (up.is(BlockTags.FLOWERS) || up.is(BlockTags.SAPLINGS) || up.getBlock() instanceof net.minecraft.world.level.block.SweetBerryBushBlock)
			return false;
		return up.isAir() || up.is(Blocks.GRASS) || up.is(Blocks.FERN) || up.is(Blocks.SNOW);
	}

	/**
	 * Запрягти поводом біля плуга (ТЗ V.7): двоє волів чи кінь, яких гравець веде на поводі. Повертає, чи вдалося; плуг
	 * зникає з землі й опиняється позаду тварин.
	 */
	public static boolean hitchByPlayer(ServerLevel l, net.minecraft.world.entity.player.Player p, BlockPos plugPos) {
		AABB near = new AABB(plugPos).inflate(10);
		List<OxEntity> oxen = l.getEntitiesOfClass(OxEntity.class, near, o -> o.getLeashHolder() == p && !o.isBaby());
		oxen.sort(java.util.Comparator.comparingDouble(o -> o.distanceToSqr(Vec3.atCenterOf(plugPos))));
		List<net.minecraft.world.entity.animal.horse.Horse> horses = l.getEntitiesOfClass(net.minecraft.world.entity.animal.horse.Horse.class, near,
				h -> h.getLeashHolder() == p && !h.isBaby() && !h.isVehicle());
		if (oxen.size() < 2 && horses.isEmpty())
			return false;
		float yaw = p.getDirection().toYRot();
		Vec3 fw = Vec3.directionFromRotation(0, yaw);
		Vec3 at = Vec3.atBottomCenterOf(plugPos).add(fw.scale(PLOUGH_BACK));
		FarmTeamEntity t;
		if (oxen.size() >= 2) {
			OxEntity a = oxen.get(0), b = oxen.get(1);
			a.dropLeash(true, false);
			b.dropLeash(true, false);
			t = hitch(l, a, b, PLOUGH, yaw);
			if (t == null)
				return false;
			p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEAD, 2));
		} else {
			var h = horses.get(0);
			h.dropLeash(true, false);
			t = SettlementContent.farmTeam.create(l);
			if (t == null)
				return false;
			t.horseTag = h.saveWithoutId(new CompoundTag());
			t.entityData.set(DATA_HORSE, h.getVariant().getId());
			t.entityData.set(DATA_MODE, PLOUGH);
			l.addFreshEntity(t);
			h.discard();
			p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEAD));
		}
		t.moveTo(at.x, plugPos.getY(), at.z, yaw, 0);
		t.yBodyRot = t.yHeadRot = yaw;
		t.byPlayer = true;
		t.driver = p.getUUID();
		t.pen = null;
		t.plugAt = null;
		l.removeBlock(plugPos, false);
		l.playSound(null, plugPos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
		p.displayClientMessage(net.minecraft.network.chat.Component.literal(oxen.size() >= 2
				? "§7Воли в ярмі. ПКМ по упряжці — взятися за чепіги; іди позаду плуга."
				: "§7Кінь у хомуті. ПКМ по упряжці — взятися за чепіги; іди позаду плуга."), true);
		return true;
	}

	@Override
	protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand hand) {
		if (!byPlayer || !p.getItemInHand(hand).isEmpty())
			return super.mobInteract(p, hand);
		if (level() instanceof ServerLevel l) {
			if (p.isShiftKeyDown()) {
				unhitch(l);
				p.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Розпріг. Плуг лишився на ниві."), true);
			} else {
				driver = p.getUUID();
				p.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Тримаєш чепіги: іди позаду — тварини йдуть, куди дивишся. Присядь — стали. Shift+ПКМ — розпрягти."), true);
			}
		}
		return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
	}

	private void turnTo(float yaw, float rate) {
		float y = Mth.approachDegrees(getYRot(), yaw, rate);
		setYRot(y);
		yBodyRot = y;
		yHeadRot = y;
	}

	/** Плуг ріже землю: дві клітинки під ним стають ріллею (засіяне й чуже — не чіпає). */
	private void plough(ServerLevel l) {
		Vec3 f = forward(), back = behind(PLOUGH_BACK);
		boolean cut = false;
		for (double s : new double[] {-0.5, 0.5}) {
			double x = back.x - f.z * s, z = back.z + f.x * s;
			if (field != null && farm != null && !farm.contains(field, new Vec3(x, 0, z)))
				continue;
			BlockPos p = BlockPos.containing(x, getY() + 0.5, z);
			for (int k = 0; k < 3; k++) {
				if (!l.getBlockState(p).isAir() && !l.getBlockState(p).canBeReplaced())
					break;
				p = p.below();
			}
			if (byPlayer && !playerMayTill(l, p))
				continue;
			if (Farms.till(l, p))
				cut = true;
		}
		if (cut || tickCount % 6 == 0)
			l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), back.x, getY() + 0.15, back.z, 2, 0.35, 0.05, 0.35, 0.05);
		if (tickCount % 22 == 0)
			l.playSound(null, back.x, getY(), back.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 0.55F, 0.7F + random.nextFloat() * 0.2F);
	}

	/** Запрягти: двоє волів зникають, упряжка стає точно між ними. */
	@Nullable
	static FarmTeamEntity hitch(ServerLevel l, OxEntity a, OxEntity b, int mode, float yaw) {
		FarmTeamEntity t = SettlementContent.farmTeam.create(l);
		if (t == null)
			return null;
		Vec3 mid = a.position().add(b.position()).scale(0.5);
		t.moveTo(mid.x, Math.max(a.getY(), b.getY()), mid.z, yaw, 0);
		t.yBodyRot = t.yHeadRot = yaw;
		t.entityData.set(DATA_MODE, mode);
		// хто з волів став ліворуч, а хто праворуч — так само й розпряжуться (окраси не переплутаються)
		Vec3 fw = t.forward();
		boolean aRight = (a.getX() - mid.x) * -fw.z + (a.getZ() - mid.z) * fw.x > 0;
		t.entityData.set(DATA_COATS, aRight ? b.coat() | a.coat() << 4 : a.coat() | b.coat() << 4);
		t.pen = a.pen();
		l.addFreshEntity(t);
		a.discard();
		b.discard();
		return t;
	}

	/** Розпрягти: двоє волів стають на своїх місцях у ярмі; повертає їх. */
	/** Окрас вола в ярмі: 0 — лівий, 1 — правий. */
	public int coat(int k) {
		return entityData.get(DATA_COATS) >> (k * 4) & 15;
	}

	List<OxEntity> unhitch(ServerLevel l) {
		List<OxEntity> out = new ArrayList<>();
		Vec3 f = forward();
		if (byPlayer) {
			if (horseTag != null) {
				var h = net.minecraft.world.entity.EntityType.HORSE.create(l);
				if (h != null) {
					h.load(horseTag);
					h.moveTo(getX(), getY(), getZ(), getYRot(), 0);
					l.addFreshEntity(h);
				}
			}
			Vec3 b = behind(PLOUGH_BACK);
			BlockPos bp = BlockPos.containing(b.x, getY() + 0.2, b.z);
			if (l.getBlockState(bp).canBeReplaced() && DecorBlocks.PLUG.defaultBlockState().canSurvive(l, bp))
				l.setBlock(bp, DecorBlocks.PLUG.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING,
						getDirection().getOpposite()), 3);
			else
				spawnAtLocation(new net.minecraft.world.item.ItemStack(DecorBlocks.PLUG_ITEM));
			if (horseTag != null) {
				discard();
				return out;
			}
		}
		for (int k = -1; k <= 1; k += 2) {
			OxEntity o = SettlementContent.ox.create(l);
			if (o == null)
				continue;
			o.moveTo(getX() - f.z * OX_SIDE * k, getY(), getZ() + f.x * OX_SIDE * k, getYRot(), 0);
			o.yBodyRot = o.yHeadRot = getYRot();
			o.setCoat(coat(k < 0 ? 0 : 1));
			o.setPen(pen);
			o.setPersistenceRequired();
			l.addFreshEntity(o);
			out.add(o);
		}
		// плуг — назад на місце у дворі
		if (mode() == PLOUGH && plugAt != null && l.getBlockState(plugAt).isAir())
			l.setBlock(plugAt, DecorBlocks.PLUG.defaultBlockState(), 3);
		if (goingHome && pen != null)
			for (OxEntity o : out)
				o.sendTo(Vec3.atBottomCenterOf(pen));
		discard();
		return out;
	}

	// ------------------------------------------------------------------ звичайна поведінка моба

	@Override
	public boolean hurt(DamageSource src, float amount) {
		if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
			return super.hurt(src, amount);
		if (!level().isClientSide && src.getEntity() != null && random.nextInt(2) == 0)
			playSound(SoundEvents.COW_HURT, 0.7F, 0.6F);
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public boolean canBeLeashed(net.minecraft.world.entity.player.Player p) {
		return false;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return null;
	}


	@Override
	protected void playStepSound(BlockPos pos, BlockState st) {
		playSound(SoundEvents.COW_STEP, 0.3F, 0.8F);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putInt("Mode", mode());
		t.putInt("Coats", entityData.get(DATA_COATS));
		t.putInt("Load", load());
		if (pen != null)
			t.putLong("Pen", pen.asLong());
		if (plugAt != null)
			t.putLong("Plug", plugAt.asLong());
		if (home != null) {
			ListTag h = new ListTag();
			h.add(net.minecraft.nbt.DoubleTag.valueOf(home.x));
			h.add(net.minecraft.nbt.DoubleTag.valueOf(home.y));
			h.add(net.minecraft.nbt.DoubleTag.valueOf(home.z));
			t.put("Home", h);
			t.putFloat("HomeYaw", homeYaw);
		}
		t.putInt("Settlement", settlement);
		t.putBoolean("ByPlayer", byPlayer);
		if (driver != null)
			t.putUUID("Driver", driver);
		if (horseTag != null)
			t.put("Horse", horseTag);
		t.putInt("HorseCoat", horse());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		entityData.set(DATA_MODE, t.getInt("Mode"));
		entityData.set(DATA_COATS, t.getInt("Coats"));
		setLoad(t.getInt("Load"));
		pen = t.contains("Pen") ? BlockPos.of(t.getLong("Pen")) : null;
		plugAt = t.contains("Plug") ? BlockPos.of(t.getLong("Plug")) : null;
		ListTag h = t.getList("Home", Tag.TAG_DOUBLE);
		home = h.size() == 3 ? new Vec3(h.getDouble(0), h.getDouble(1), h.getDouble(2)) : null;
		homeYaw = t.getFloat("HomeYaw");
		settlement = t.contains("Settlement") ? t.getInt("Settlement") : -1;
		byPlayer = t.getBoolean("ByPlayer");
		driver = t.hasUUID("Driver") ? t.getUUID("Driver") : null;
		horseTag = t.contains("Horse") ? t.getCompound("Horse") : null;
		entityData.set(DATA_HORSE, t.contains("HorseCoat") ? t.getInt("HorseCoat") : -1);
	}

	static boolean isSoil(BlockState s) {
		return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT) || s.is(BlockTags.DIRT) && !s.is(Blocks.MUD)
				|| s.getBlock() instanceof FarmBlock;
	}
}
