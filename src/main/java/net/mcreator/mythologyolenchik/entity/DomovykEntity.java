
package net.mcreator.mythologyolenchik.entity;

import net.minecraftforge.network.PlayMessages;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.ItemHandlerHelper;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Container;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

import net.mcreator.mythologyolenchik.world.inventory.DomovykDialogueMenu;
import net.mcreator.mythologyolenchik.home.HomeScanner;
import net.mcreator.mythologyolenchik.home.HouseDecay;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.home.LeaningBroomBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BedBlock;
import net.mcreator.mythologyolenchik.network.MythologyOlenchikModVariables;
import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;
import net.mcreator.mythologyolenchik.init.MythologyOlenchikModEntities;

import javax.annotation.Nullable;

import java.util.List;
import java.util.EnumSet;
import java.util.Set;
import java.util.HashSet;
import java.util.Deque;
import java.util.ArrayDeque;
import java.util.ArrayList;

import io.netty.buffer.Unpooled;

/**
 * Домовик — дух дому.
 *
 * Стадії:
 *  0 — щойно викликаний: пустує, тікає від гравця, телепортується по хаті.
 *  1 — гравець поговорив з ним і взяв завдання принести набиту люльку. Пустує далі.
 *  2 — задобрений люлькою: більше не шкодить, курить люльку, підсвічує й послаблює нечисть
 *      в межах дому, а раз на добу кладе в скриню гостинець. Якщо його вдарити — ображається (знову стадія 1).
 *
 * "Дім" Домовик визначає сам: від місця, де стояла миска, він обходить усе повітря, над яким є дах,
 * і зупиняється на стінах та там, де над головою небо. Двері, люки й хвіртки пропускає, тож усі кімнати,
 * з'єднані дверима, — теж дім. Килими, плити, ліжка стінами не вважаються. Дім перевіряється кожні 30 с,
 * тож якщо добудувати кімнату, Домовик її теж "засвоїть". Розмір обмежено HomeScanner.MAX_RADIUS.
 * Якщо даху немає взагалі — дім лише маленький клаптик довкола місця виклику.
 * За межі дому Домовик не виходить: блукає лише всередині, а якщо його винесло — телепортується назад.
 *
 * Шкода (стадії 0–1), раз на 25–60 секунд:
 *  - скриня/бочка з їжею: з'їдає один шматок;
 *  - ховає стос речей з однієї скрині в іншу;
 *  - викидає кілька речей зі скрині на підлогу;
 *  - відчиняє/зачиняє дерев'яні двері;
 *  - гасить свічки та багаття, збиває смолоскипи зі стін і скидає незапалені свічки.
 * Якщо гравець підходить не навшпиньки (без Shift) — тікає, а впритул — телепортується.
 * Гравця з набитою люлькою в руці не боїться і сам іде до нього.
 */
public class DomovykEntity extends PathfinderMob {
	public static final int STAGE_SUMMONED = 0;
	public static final int STAGE_QUEST = 1;
	public static final int STAGE_APPEASED = 2;

	public static final int OUTDOOR_RADIUS = HomeScanner.OUTDOOR_RADIUS;

	private static final EntityDataAccessor<Integer> DATA_STAGE = SynchedEntityData.defineId(DomovykEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_TALKING = SynchedEntityData.defineId(DomovykEntity.class, EntityDataSerializers.BOOLEAN);
	/** Віник у руці (тоді люльку сховано за спину). */
	private static final EntityDataAccessor<Boolean> DATA_BROOM = SynchedEntityData.defineId(DomovykEntity.class, EntityDataSerializers.BOOLEAN);
	/** Саме зараз мете (анімація SWEEP). */
	private static final EntityDataAccessor<Boolean> DATA_SWEEPING = SynchedEntityData.defineId(DomovykEntity.class, EntityDataSerializers.BOOLEAN);
	/** Поза відпочинку: 0 — нема, 1 — сидить, 2 — дрімає. */
	private static final EntityDataAccessor<Integer> DATA_REST = SynchedEntityData.defineId(DomovykEntity.class, EntityDataSerializers.INT);
	public static final int REST_NONE = 0, REST_SIT = 1, REST_DOZE = 2;
	/** Особа (DomovykIdentity.pack) + біти: 1<<24 — розгніваний (бій), 1<<25 — гравцеві відомо, що він любить. */
	private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(DomovykEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_AFFECTION = SynchedEntityData.defineId(DomovykEntity.class, EntityDataSerializers.INT);
	/** Чим зайнятий у хаті (зациклена анімація): ACT_*. */
	private static final EntityDataAccessor<Integer> DATA_ACTIVITY = SynchedEntityData.defineId(DomovykEntity.class, EntityDataSerializers.INT);
	public static final int ACT_NONE = 0, ACT_WARM = 1, ACT_WINDOW = 2, ACT_GUARD = 3, ACT_COMB = 4, ACT_WEAVE = 5, ACT_HUM = 6, ACT_SLEEP = 7, ACT_PET = 8, ACT_ANGRY = 9;
	public static final int ACT_COUNT = 10;
	private static final int LOOK_ANGRY = 1 << 24, LOOK_REVEALED = 1 << 25;

	// ---- анімації (модель і ключові кадри: client/model/DomovykModel та DomovykAnimations)
	// Сервер надсилає подію (байт), клієнт запускає відповідний AnimationState.
	private static final byte EV_SMOKE = 60, EV_RUMMAGE = 61, EV_EAT = 62, EV_BLOW = 63, EV_SHOVE = 64, EV_TP_OUT = 65, EV_TP_IN = 66, EV_SWAP = 67;
	// хатні справи й бій (DomovykAnimations.EXTRA у тому ж порядку)
	static final byte EV_LIGHT = 68, EV_MEND = 69, EV_TRANSFORM = 70, EV_SWIPE = 71, EV_THROW = 72, EV_CAST = 73, EV_SPIN = 74, EV_CHOKE = 75, EV_ROAR = 76, EV_VANISH = 77;
	public static final int EXTRA_COUNT = 10;
	public final AnimationState talkState = new AnimationState();
	public final AnimationState smokeState = new AnimationState();
	public final AnimationState rummageState = new AnimationState();
	public final AnimationState eatState = new AnimationState();
	public final AnimationState blowState = new AnimationState();
	public final AnimationState shoveState = new AnimationState();
	public final AnimationState teleportOutState = new AnimationState();
	public final AnimationState teleportInState = new AnimationState();
	/** Ховає люльку за спину й бере віник (або навпаки). */
	public final AnimationState swapState = new AnimationState();
	public final AnimationState sweepState = new AnimationState();
	public final AnimationState sitState = new AnimationState();
	public final AnimationState dozeState = new AnimationState();
	/** Зациклені анімації хатніх справ (індекс = ACT_*; 0 не вживається). */
	public final AnimationState[] activityStates = new AnimationState[ACT_COUNT];
	private final AnimationState[] oneShotStates = new AnimationState[8 + EXTRA_COUNT];
	/** Тривалість кожної разової анімації в тіках (TELEPORT_OUT з запасом, його зупиняє TELEPORT_IN). */
	private static final int[] ONE_SHOT_TICKS = {80, 40, 32, 24, 18, 30, 12, 16, /* LIGHT */ 20, /* MEND */ 40, /* TRANSFORM */ 60, /* SWIPE */ 14, /* THROW */ 18,
			/* CAST */ 30, /* SPIN */ 30, /* CHOKE */ 60, /* ROAR */ 30, /* VANISH */ 40};
	private final int[] oneShotStart = new int[8 + EXTRA_COUNT];

	{
		AnimationState[] base = {smokeState, rummageState, eatState, blowState, shoveState, teleportOutState, teleportInState, swapState};
		System.arraycopy(base, 0, oneShotStates, 0, base.length);
		for (int i = 0; i < EXTRA_COUNT; i++)
			oneShotStates[8 + i] = new AnimationState();
		for (int i = 0; i < ACT_COUNT; i++)
			activityStates[i] = new AnimationState();
	}

	/** Разова анімація хатньої справи чи бою (індекс у DomovykAnimations.EXTRA). */
	public AnimationState extraState(int i) {
		return oneShotStates[8 + i];
	}

	// ---- хто цей дід і як ставиться до господаря
	@Nullable
	private DomovykIdentity identity;
	@Nullable
	private java.util.UUID owner;
	private long lastTreatDay = -1, lastDailyDay = -1;
	/** Удари поза боєм: третій (або сильний) — і дід розгнівається. */
	private int hitCount;
	private long lastHitTime;
	/** Бій з розгніваним Домовиком (лише на сервері; не зберігається). */
	@Nullable
	DomovykBoss boss;
	/** Клієнт: плавне збільшення під час гніву. */
	public float angryScale = 1f, angryScaleO = 1f;

	/** Скільки тіків Домовик стоїть на місці, бо зайнятий (курить). */
	int busyTicks = 0;
	/** Двофазний телепорт: спершу крутиться й зникає, через TELEPORT_DELAY тіків з'являється в новому місці. */
	private static final int TELEPORT_DELAY = 9;
	@Nullable
	private Vec3 pendingTeleport;
	private int teleportTicks = 0;
	private int smokeCooldown = 200;
	private int smokePuffTicks = 0;

	@Nullable
	BlockPos homePos;
	final Set<BlockPos> homeCells = new HashSet<>(); // повітря всередині хати
	final Set<BlockPos> homeBlocks = new HashSet<>(); // + усе, що до нього прилягає (стіни, скрині, свічки, двері)
	List<BlockPos> standCells = new ArrayList<>(); // клітинки, де можна стояти (є підлога)
	private AABB homeBounds;
	private boolean homeOutdoors;
	private boolean homeTruncated;
	private int outsideTicks;
	@Nullable
	HomeScanner.Home lastScan;
	int prankCooldown = 400;
	private int teleportCooldown = 0;
	boolean talking = false;
	private long nextNoticeTime = 0;
	private long lastGiftDay = -1;
	@Nullable
	private BlockPos openedContainer;
	private int closeContainerTicks = 0;

	// ---- віник і спокійне життя
	/** Щойно з'явився: спершу прибере хату (раз). */
	private boolean initialCleanPending = true;
	private int cleanCheckTicks = 60;
	private int idleSweepCooldown = 1200;
	int restCooldown = 600;
	private int plantTimer = 2400;
	private int lightMessTimer = 0;
	/** Звідки взяв віник: 0 — свій (вичарував), 1 — стояв під стіною, 2 — лежав у скрині. */
	private int broomFrom = 0;
	@Nullable
	private BlockPos broomFromPos;
	private Direction broomFromWall = Direction.NORTH;
	/** Знос узятого віника — повертається таким самим. */
	private int broomWear = 0;

	public DomovykEntity(PlayMessages.SpawnEntity packet, Level world) {
		this(MythologyOlenchikModEntities.DOMOVYK.get(), world);
	}

	public DomovykEntity(EntityType<DomovykEntity> type, Level world) {
		super(type, world);
		this.xpReward = 0;
		this.setPersistenceRequired();
		this.setPathfindingMalus(BlockPathTypes.WATER, -1.0F);
		if (this.getNavigation() instanceof GroundPathNavigation nav) {
			nav.setCanOpenDoors(true);
			nav.setCanPassDoors(true);
		}
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket() {
		return NetworkHooks.getEntitySpawningPacket(this);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		this.entityData.define(DATA_STAGE, STAGE_SUMMONED);
		this.entityData.define(DATA_TALKING, false);
		this.entityData.define(DATA_BROOM, false);
		this.entityData.define(DATA_SWEEPING, false);
		this.entityData.define(DATA_REST, REST_NONE);
		this.entityData.define(DATA_LOOK, 0);
		this.entityData.define(DATA_AFFECTION, 0);
		this.entityData.define(DATA_ACTIVITY, ACT_NONE);
	}

	// ------------------------------------------------------------------ стан

	public int getQuestStage() {
		return this.entityData.get(DATA_STAGE);
	}

	public void setQuestStage(int stage) {
		this.entityData.set(DATA_STAGE, stage);
	}

	public boolean isTalking() {
		return this.entityData.get(DATA_TALKING);
	}

	public boolean isHoldingBroom() {
		return this.entityData.get(DATA_BROOM);
	}

	public boolean isSweeping() {
		return this.entityData.get(DATA_SWEEPING);
	}

	public int getRestPose() {
		return this.entityData.get(DATA_REST);
	}

	public boolean isSitting() {
		return getRestPose() != REST_NONE;
	}

	/** Зайнятий дією або телепортом: не ходить. */
	public boolean isBusy() {
		return busyTicks > 0 || teleportTicks > 0;
	}

	public boolean isTeleporting() {
		return teleportTicks > 0;
	}

	// ------------------------------------------------------------------ особа, прихильність, справи

	public DomovykIdentity getIdentity() {
		if (level().isClientSide())
			return DomovykIdentity.unpack(entityData.get(DATA_LOOK) & 0xFFFFFF);
		if (identity == null)
			setIdentity(DomovykIdentity.random(random));
		return identity;
	}

	public void setIdentity(DomovykIdentity id) {
		identity = id;
		int flags = entityData.get(DATA_LOOK) & ~0xFFFFFF;
		entityData.set(DATA_LOOK, id.pack() | flags);
		setCustomName(Component.literal(id.name()));
		setCustomNameVisible(false);
	}

	private void setLookFlag(int flag, boolean on) {
		int v = entityData.get(DATA_LOOK);
		entityData.set(DATA_LOOK, on ? v | flag : v & ~flag);
	}

	public boolean isAngry() {
		return (entityData.get(DATA_LOOK) & LOOK_ANGRY) != 0;
	}

	void setAngry(boolean angry) {
		setLookFlag(LOOK_ANGRY, angry);
	}

	/** Чи гравець уже знає, що дід любить (дізнається, коли вгадає з пригощенням). */
	public boolean isLikeRevealed() {
		return (entityData.get(DATA_LOOK) & LOOK_REVEALED) != 0;
	}

	public int getAffection() {
		return entityData.get(DATA_AFFECTION);
	}

	public void setAffection(int a) {
		entityData.set(DATA_AFFECTION, Math.max(0, Math.min(DomovykIdentity.AFFECTION_MAX, a)));
	}

	/** Змінює прихильність. Додатне — з рушником у хаті в півтора раза більше. Повідомляє гравця, коли змінився рівень. */
	public void changeAffection(int delta, @Nullable Player who) {
		if (delta > 0 && towelInHome() >= 0)
			delta = Math.round(delta * 1.5F);
		int before = getAffection();
		setAffection(before + delta);
		int after = getAffection();
		if (who != null && after != before)
			who.displayClientMessage(Component.literal("§6" + getIdentity().name() + "§7: прихильність " + (after > before ? "§a+" : "§c") + (after - before) + " §7(" + DomovykIdentity.levelName(after) + ")"), true);
		if (who != null && DomovykIdentity.level(after) != DomovykIdentity.level(before)) {
			boolean up = after > before;
			who.sendSystemMessage(Component.literal((up ? "§a" : "§c") + getIdentity().name() + (up ? " тепер вважає тебе: §f" : " охолов до тебе: §f") + DomovykIdentity.levelName(after)));
		}
	}

	@Nullable
	public java.util.UUID getOwner() {
		return owner;
	}

	public void setOwner(Player p) {
		owner = p.getUUID();
	}

	public int getActivity() {
		return entityData.get(DATA_ACTIVITY);
	}

	void setActivity(int a) {
		entityData.set(DATA_ACTIVITY, a);
	}

	/** Сидячі справи (ноги вперед, як у SIT). */
	public boolean isSeatedActivity() {
		int a = getActivity();
		return a == ACT_WEAVE || a == ACT_HUM || a == ACT_PET;
	}

	/** Колір вишивки рушника в хаті (-1 — рушника нема). Якщо рушників кілька — той, що як на сорочці. */
	public int towelInHome() {
		int found = -1;
		for (BlockPos p : homeBlocks) {
			BlockState s = level().getBlockState(p);
			if (s.getBlock() instanceof net.mcreator.mythologyolenchik.home.TowelBlock tb) {
				int c = tb.color;
				if (identity != null && identity.matchesTowel(c))
					return c;
				found = c;
			}
		}
		return found;
	}

	/** Наступна хатня справа, якої дід може навчити цього гравця (або null). */
	@Nullable
	public net.mcreator.mythologyolenchik.quest.Quest nextChore(Player p) {
		net.mcreator.mythologyolenchik.quest.Quest[] chain = {net.mcreator.mythologyolenchik.quest.Quest.CAT, net.mcreator.mythologyolenchik.quest.Quest.HORSESHOE,
				net.mcreator.mythologyolenchik.quest.Quest.BREAD, net.mcreator.mythologyolenchik.quest.Quest.TOWEL};
		int[] need = {10, 25, 40, 55};
		for (int i = 0; i < chain.length; i++) {
			if (net.mcreator.mythologyolenchik.quest.Quests.isDone(p, chain[i]))
				continue;
			if (net.mcreator.mythologyolenchik.quest.Quests.isActive(p, chain[i]))
				return null;
			return getAffection() >= need[i] ? chain[i] : null;
		}
		return null;
	}

	/** Хатня справа, яку гравець зараз виконує для діда (або null). */
	@Nullable
	public static net.mcreator.mythologyolenchik.quest.Quest activeChore(Player p) {
		for (net.mcreator.mythologyolenchik.quest.Quest q : new net.mcreator.mythologyolenchik.quest.Quest[] {net.mcreator.mythologyolenchik.quest.Quest.CAT,
				net.mcreator.mythologyolenchik.quest.Quest.HORSESHOE, net.mcreator.mythologyolenchik.quest.Quest.BREAD, net.mcreator.mythologyolenchik.quest.Quest.TOWEL})
			if (net.mcreator.mythologyolenchik.quest.Quests.isActive(p, q))
				return q;
		return null;
	}

	/** «Чим допомогти, діду?» — дає наступну справу. */
	public void offerChore(Player p) {
		net.mcreator.mythologyolenchik.quest.Quest q = nextChore(p);
		if (q == null)
			return;
		net.mcreator.mythologyolenchik.quest.Quests.start(p, q);
		// дід сам показує, як зробити оберіг (картинка — у вікні розмови)
		if (q == net.mcreator.mythologyolenchik.quest.Quest.HORSESHOE)
			net.mcreator.mythologyolenchik.home.RecipeLocks.teach(p, "horseshoe");
		else if (q == net.mcreator.mythologyolenchik.quest.Quest.TOWEL)
			net.mcreator.mythologyolenchik.home.RecipeLocks.teach(p, "towel");
	}

	/** Пригощання: раз на добу. Улюблене — багато прихильності (і гравець дізнається, що він любить), нелюбе чи зіпсоване — образа. */
	private boolean treat(Player player, ItemStack stack) {
		ServerLevel level = (ServerLevel) level();
		DomovykIdentity id = getIdentity();
		long day = level.getDayTime() / 24000L;
		String who = "§6" + id.name() + ": §f";
		if (day == lastTreatDay) {
			player.displayClientMessage(Component.literal(who + "Годі, годі, сьогодні я вже ситий. Завтра пригостиш."), true);
			return true;
		}
		boolean spoiled = stack.is(HomeContent.sourMilk) || stack.is(HomeContent.moldyBread) || stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SPIDER_EYE)
				|| stack.is(Items.POISONOUS_POTATO);
		DomovykIdentity.Food food = DomovykIdentity.Food.of(stack);
		lastTreatDay = day;
		ItemStack eaten = stack.copyWithCount(1);
		if (!player.getAbilities().instabuild) {
			if (stack.is(Items.MILK_BUCKET)) {
				stack.shrink(1);
				player.getInventory().add(new ItemStack(Items.BUCKET));
			} else if (stack.is(Items.HONEY_BOTTLE) || stack.is(Items.BEETROOT_SOUP)) {
				stack.shrink(1);
				player.getInventory().add(new ItemStack(stack.is(Items.HONEY_BOTTLE) ? Items.GLASS_BOTTLE : Items.BOWL));
			} else {
				stack.shrink(1);
			}
		}
		playAnim(EV_EAT);
		busyTicks = 32;
		getNavigation().stop();
		Vec3 mouth = position().add(Vec3.directionFromRotation(0, getYHeadRot()).scale(0.25)).add(0, 0.55, 0);
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, eaten), mouth.x, mouth.y, mouth.z, 10, 0.08, 0.05, 0.08, 0.05);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.9f, 1.3f);
		if (spoiled) {
			player.displayClientMessage(Component.literal(who + "Тьху! Ти мені кисляк та цвіль підсовуєш?! Отак шануєш старого..."), false);
			changeAffection(-6, player);
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 1, getZ(), 3, 0.2, 0.2, 0.2, 0);
		} else if (food == id.likes) {
			boolean first = !isLikeRevealed();
			setLookFlag(LOOK_REVEALED, true);
			player.displayClientMessage(Component.literal(who + (first ? "Ох... " + id.likes.name + "! Звідки ти знав? Ото догодив старому!" : "Ох, " + id.likes.name + "! Ну й догодив!")), false);
			changeAffection(8, player);
			level.sendParticles(ParticleTypes.HEART, getX(), getY() + 1, getZ(), 5, 0.3, 0.2, 0.3, 0);
		} else if (food == id.dislikes) {
			player.displayClientMessage(Component.literal(who + "Ну й гидота — " + id.dislikes.name + "... Не люблю я того. З'їм, щоб не образити, але більше не неси."), false);
			changeAffection(-4, player);
		} else {
			player.displayClientMessage(Component.literal(who + switch (id.character) {
				case GRUMPY -> "Хм. Їсти можна. Не те, щоб я радів, але дякую.";
				case KIND -> "Дякую, дитино, смачно! Добре серце маєш.";
				case TIDY -> "Смачно. Тільки крихти не розкидай, я щойно підмів.";
				case SLEEPY -> "Мм... смачно... аж задрімати захотілось...";
				case JOKER -> "О! А я думав, ти мене голодом заморити хочеш! Хе-хе.";
				case MASTER -> "Дякую. Підкріплюся — та й до роботи.";
			}), false);
			changeAffection(3, player);
		}
		if (eaten.is(Items.BREAD) && net.mcreator.mythologyolenchik.quest.Quests.isActive(player, net.mcreator.mythologyolenchik.quest.Quest.BREAD))
			net.mcreator.mythologyolenchik.quest.Quests.complete(player, net.mcreator.mythologyolenchik.quest.Quest.BREAD);
		return true;
	}

	/** Раз на добу дід оглядає хату: чисто, тепло, рушник, підкова, кіт, господар ночує вдома — і теплішає до господаря. */
	private void dailyCheck(ServerLevel level) {
		if (lastScan == null || homeOutdoors)
			return;
		// котик у хаті — справа «Котик у хату» виконана
		for (net.minecraft.world.entity.animal.Cat cat : level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cat.class, homeBox(), c -> c.isTame() && isInsideHome(c.blockPosition())))
			if (cat.getOwner() instanceof Player p && net.mcreator.mythologyolenchik.quest.Quests.isActive(p, net.mcreator.mythologyolenchik.quest.Quest.CAT)) {
				net.mcreator.mythologyolenchik.quest.Quests.complete(p, net.mcreator.mythologyolenchik.quest.Quest.CAT);
				notifyNearby(blockPosition(), "§6" + getIdentity().name() + ": §f«Ось і котик у хаті! Тепер і мишам острах, і мені товариш.»", 24, true);
			}
		long day = level.getDayTime() / 24000L;
		if (lastDailyDay < 0) {
			lastDailyDay = day;
			return;
		}
		if (day <= lastDailyDay)
			return;
		lastDailyDay = day;
		int bonus = 0;
		List<String> liked = new ArrayList<>();
		if (HouseDecay.findMess(level, lastScan).isEmpty()) {
			bonus++;
			liked.add("чисто");
		}
		boolean warm = false, horseshoe = false;
		for (BlockPos p : homeBlocks) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof AbstractFurnaceBlock && s.getValue(AbstractFurnaceBlock.LIT))
				warm = true;
			if (HomeContent.horseshoe != null && s.is(HomeContent.horseshoe))
				horseshoe = true;
		}
		if (warm) {
			bonus++;
			liked.add("тепло");
		}
		if (horseshoe) {
			bonus++;
			liked.add("підкова над дверима");
		}
		int towel = towelInHome();
		if (towel >= 0) {
			bonus += getIdentity().matchesTowel(towel) ? 3 : 1;
			liked.add(getIdentity().matchesTowel(towel) ? "рушник з такою вишивкою, як у мене" : "рушник на стіні");
		}
		if (!level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cat.class, homeBox(), c -> c.isTame() && isInsideHome(c.blockPosition())).isEmpty()) {
			bonus += 2;
			liked.add("котик");
		}
		Player ownerPlayer = owner == null ? null : level.getPlayerByUUID(owner);
		if (ownerPlayer instanceof ServerPlayer sp && sp.getRespawnPosition() != null && sp.getRespawnDimension() == level.dimension()
				&& homeBox().inflate(1).contains(Vec3.atCenterOf(sp.getRespawnPosition()))) {
			bonus++;
			liked.add("господар ночує вдома");
		}
		if (bonus > 0 && getQuestStage() == STAGE_APPEASED) {
			setAffection(getAffection() + bonus); // без множника: рушник уже врахований
			if (ownerPlayer != null && ownerPlayer.distanceToSqr(this) < 48 * 48)
				ownerPlayer.displayClientMessage(Component.literal("§6" + getIdentity().name() + " §7задоволений хатою (" + String.join(", ", liked) + ") §a+" + bonus), false);
		}
	}

	/** Прихильний дід підтримує вогонь у печах: паливо горить довше. */
	private void keepStovesWarm(ServerLevel level) {
		if (getAffection() < 40)
			return;
		for (BlockPos p : homeBlocks) {
			if (random.nextInt(4) != 0 || !(level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity furnace))
				continue;
			BlockState s = level.getBlockState(p);
			if (!s.getValue(AbstractFurnaceBlock.LIT))
				continue;
			net.minecraft.world.inventory.ContainerData data = HouseDecay.furnaceData(furnace);
			if (data != null && data.get(0) > 0)
				data.set(0, data.get(0) + 8);
		}
	}

	/** Запрошений сирота з пустки: одразу свій, задобрений. */
	public static DomovykEntity spawnInvited(ServerLevel level, BlockPos pos, DomovykIdentity id, Player player) {
		DomovykEntity d = MythologyOlenchikModEntities.DOMOVYK.get().create(level);
		if (d == null)
			return null;
		d.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0);
		d.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.MOB_SUMMONED, null, null);
		d.setIdentity(id);
		d.setOwner(player);
		d.setQuestStage(STAGE_APPEASED);
		d.setAffection(15);
		d.setHome(pos);
		d.setPersistenceRequired();
		level.addFreshEntity(d);
		return d;
	}

	void playAnim(byte event) {
		level().broadcastEntityEvent(this, event);
	}

	@Override
	public void handleEntityEvent(byte id) {
		int index = id - EV_SMOKE;
		if (index >= 0 && index < oneShotStates.length) {
			if (id == EV_TP_IN)
				teleportOutState.stop();
			oneShotStates[index].start(tickCount);
			oneShotStart[index] = tickCount;
		} else {
			super.handleEntityEvent(id);
		}
	}

	private void clientAnimationTick() {
		talkState.animateWhen(isTalking(), tickCount);
		sweepState.animateWhen(isSweeping(), tickCount);
		sitState.animateWhen(getRestPose() == REST_SIT, tickCount);
		dozeState.animateWhen(getRestPose() == REST_DOZE, tickCount);
		int act = getActivity();
		for (int i = 1; i < ACT_COUNT; i++)
			activityStates[i].animateWhen(act == i, tickCount);
		angryScaleO = angryScale;
		angryScale += ((isAngry() ? 1.6F : 1F) - angryScale) * 0.08F;
		for (int i = 0; i < oneShotStates.length; i++)
			if (oneShotStates[i].isStarted() && tickCount - oneShotStart[i] > ONE_SHOT_TICKS[i])
				oneShotStates[i].stop();
	}

	public void setHome(BlockPos pos) {
		this.homePos = pos.immutable();
		rescanHome();
	}

	public boolean isHomeOutdoors() {
		return homeOutdoors;
	}

	/** Дім більший за межу — Домовик узяв лише частину навколо печі. */
	public boolean isHomeTruncated() {
		return homeTruncated;
	}

	@Nullable
	public BlockPos getHome() {
		return homePos;
	}

	/** Пустує, тікає й шкодить лише поки не задобрений і поки з ним ніхто не говорить. */
	public boolean isMischievous() {
		return getQuestStage() < STAGE_APPEASED && !talking;
	}

	/** Обходить хату від місця виклику й запам'ятовує, де дім (див. HomeScanner). */
	public void rescanHome() {
		homeCells.clear();
		homeBlocks.clear();
		standCells = new ArrayList<>();
		homeTruncated = false;
		if (homePos == null)
			return;
		HomeScanner.Home home = HomeScanner.scan(level(), homePos);
		homeCells.addAll(home.cells);
		homeBlocks.addAll(home.blocks);
		standCells = new ArrayList<>(home.standCells);
		homeOutdoors = home.outdoors;
		homeTruncated = home.truncated;
		homeBounds = home.bounds;
		lastScan = home;
		restrictTo(homePos, home.radius);
	}

	/** Останній результат обходу дому (або null, якщо ще не обходив). */
	@Nullable
	public HomeScanner.Home getHomeScan() {
		return lastScan;
	}

	public boolean isInsideHome(BlockPos pos) {
		if (homePos == null || homeCells.isEmpty())
			return true;
		return homeCells.contains(pos);
	}

	AABB homeBox() {
		if (homeBounds != null)
			return homeBounds;
		BlockPos h = homePos != null ? homePos : blockPosition();
		return new AABB(h).inflate(OUTDOOR_RADIUS);
	}

	private static boolean holdsPipe(Player player) {
		return player.getMainHandItem().is(MythologyOlenchikModItems.PACKED_PIPE.get()) || player.getOffhandItem().is(MythologyOlenchikModItems.PACKED_PIPE.get());
	}

	/** Кого Домовик боїться: гравців, що тупотять (не присіли) і не несуть люльку. */
	private boolean scaresMe(LivingEntity entity) {
		return entity instanceof Player p && !p.isSpectator() && !p.isCreative() && !p.isShiftKeyDown() && !holdsPipe(p);
	}

	// ------------------------------------------------------------------ AI

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(0, new BusyGoal());
		this.goalSelector.addGoal(0, new DomovykBoss.BossGoal(this));
		this.goalSelector.addGoal(5, new DomovykChores(this));
		this.goalSelector.addGoal(1, new ListenWhileTalkingGoal());
		this.goalSelector.addGoal(2, new CleanGoal());
		this.goalSelector.addGoal(3, new TendPlantGoal());
		this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 7.0F, 1.0D, 1.4D, e -> isMischievous() && scaresMe(e)));
		this.goalSelector.addGoal(3, new TemptGoal(this, 1.1D, Ingredient.of(MythologyOlenchikModItems.PACKED_PIPE.get()), false) {
			@Override
			public boolean canUse() {
				return getQuestStage() < STAGE_APPEASED && super.canUse();
			}
		});
		this.goalSelector.addGoal(4, new PrankGoal());
		this.goalSelector.addGoal(5, new OpenDoorGoal(this, true));
		this.goalSelector.addGoal(6, new RestGoal());
		this.goalSelector.addGoal(6, new MoveTowardsRestrictionGoal(this, 1.0D));
		this.goalSelector.addGoal(7, new RandomStrollGoal(this, 0.8D) {
			@Override
			@Nullable
			protected Vec3 getPosition() {
				// гуляє лише хатою
				if (standCells.isEmpty())
					return super.getPosition();
				for (int i = 0; i < 10; i++) {
					BlockPos c = standCells.get(random.nextInt(standCells.size()));
					if (c.distSqr(blockPosition()) <= 100)
						return Vec3.atBottomCenterOf(c);
				}
				return null;
			}
		});
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
	}

	public void beginOffering(BlockPos pos) {
		getPersistentData().putLong("OfferingPos", pos.asLong());
		getPersistentData().putInt("OfferingTicks", 44);
		busyTicks = 44;
	}

	private boolean eatOffering(ServerLevel level) {
		var data = getPersistentData();
		int left = data.getInt("OfferingTicks");
		if (left <= 0)
			return false;
		BlockPos pos = BlockPos.of(data.getLong("OfferingPos"));
		busyTicks = left;
		getNavigation().stop();
		if (left == 38)
			playAnim(EV_EAT);
		if (left == 35 || left == 25 || left == 15) {
			Vec3 mouth = position().add(Vec3.directionFromRotation(0, getYRot()).scale(.24)).add(0, .58, 0);
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(MythologyOlenchikModItems.RITUAL_OBJECT.get())),
					mouth.x, mouth.y, mouth.z, 7, .06, .04, .06, .035);
			level.playSound(null, blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, .7F, 1.2F);
		}
		data.putInt("OfferingTicks", left - 1);
		if (left == 1) {
			data.remove("OfferingPos");
			data.remove("OfferingTicks");
			if (level.getBlockState(pos).is(net.mcreator.mythologyolenchik.init.MythologyOlenchikModBlocks.RITUAL_OBJECT.get()))
				level.removeBlock(pos, false);
			var player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
			if (player != null) {
				net.mcreator.mythologyolenchik.quest.Quests.complete(player, net.mcreator.mythologyolenchik.quest.Quest.SHOW);
				player.displayClientMessage(Component.literal("§6Миска спорожніла. Домовик залишився біля печі."), false);
			}
		}
		return true;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			clientAnimationTick();
			return;
		}
		if (scene > 0) {
			sceneTick(level);
			return;
		}
		if (eatOffering(level))
			return;
		if (busyTicks > 0)
			busyTicks--;
		if (identity == null)
			getIdentity();
		if (boss != null)
			boss.tick(level);
		if (teleportTicks > 0) {
			setDeltaMovement(0, getDeltaMovement().y, 0);
			if (--teleportTicks == 0)
				finishTeleport();
		}
		if (homePos == null)
			setHome(blockPosition());
		else if (homeCells.isEmpty() || tickCount % 600 == 0)
			rescanHome(); // після завантаження світу та раз на 30 с (раптом хату добудували)

		if (prankCooldown > 0)
			prankCooldown--;
		if (teleportCooldown > 0)
			teleportCooldown--;
		if (closeContainerTicks > 0 && --closeContainerTicks == 0)
			closeContainer();
		if (cleanCheckTicks > 0)
			cleanCheckTicks--;
		if (idleSweepCooldown > 0)
			idleSweepCooldown--;
		if (restCooldown > 0)
			restCooldown--;
		if (plantTimer > 0 && getQuestStage() == STAGE_APPEASED)
			plantTimer--;

		if (tickCount % 10 == 0) {
			talking = !level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(8), p -> p.containerMenu instanceof DomovykDialogueMenu).isEmpty();
			if (talking != isTalking())
				this.entityData.set(DATA_TALKING, talking);
		}

		// не виходить з дому: якщо 3 с поспіль надворі — телепортується назад
		if (tickCount % 20 == 0) {
			outsideTicks = isInsideHome(blockPosition()) ? 0 : outsideTicks + 20;
			if (outsideTicks >= 60) {
				outsideTicks = 0;
				if (!isTeleporting() && !teleportInsideHome(null))
					teleportTo(homePos.getX() + 0.5, homePos.getY(), homePos.getZ() + 0.5);
			}
		}

		if (isMischievous() && boss == null) {
			// гравець підійшов упритул, тупочучи — зникає
			if (teleportCooldown <= 0 && !isTeleporting() && tickCount % 5 == 0) {
				Player near = level.getNearestPlayer(getX(), getY(), getZ(), 2.5D, e -> e instanceof LivingEntity le && scaresMe(le));
				if (near != null && teleportInsideHome(near))
					teleportCooldown = 60;
			}
			// на стадії 1 бурчить про люльку
			if (getQuestStage() == STAGE_QUEST && tickCount % 1800 == 0)
				notifyNearby(blockPosition(), "§6Домовик бурчить: §f«Де ж моя люлька...»", 10, true);
		}

		// занепад дому: поки Домовик не задобрений, хата пилюжиться; задобрений — прибирає
		if (lastScan != null && !homeOutdoors) {
			if (getQuestStage() < STAGE_APPEASED) {
				if (level.getGameTime() % HouseDecay.CHECK_INTERVAL == 0)
					HouseDecay.decayStep(level, lastScan, random);
			} else if (++lightMessTimer >= 20 * 60 * 8) {
				// і в доглянутій хаті зрідка (раз на ~8 хв, і то не завжди) набирається пилу чи павутиння — прибере віником
				lightMessTimer = random.nextInt(20 * 60 * 3);
				HouseDecay.lightMess(level, lastScan, random);
			}
		}

		if (getQuestStage() == STAGE_APPEASED) {
			smokeTick(level);
			if (tickCount % 40 == 0)
				guardHome(level);
			if (tickCount % 200 == 0)
				tryLeaveGift(level);
			if (tickCount % 40 == 0)
				keepStovesWarm(level);
		}
		if (tickCount % 200 == 0 && boss == null)
			dailyCheck(level);
	}

	// ------------------------------------------------------------------ телепорт

	/** Телепортується у випадкове місце всередині дому (під дахом, якщо дім під дахом), подалі від awayFrom. */
	public boolean teleportInsideHome(@Nullable Entity awayFrom) {
		if (homePos == null || standCells.isEmpty())
			return false;
		Vec3 from = position();
		for (int i = 0; i < 32; i++) {
			BlockPos c = standCells.get(random.nextInt(standCells.size()));
			double tx = c.getX() + 0.5, ty = c.getY(), tz = c.getZ() + 0.5;
			// у маленькій хаті не завжди є куди відскочити на 6 блоків — тоді хоч на 3
			double minDist = i < 20 ? 36 : 9;
			if (awayFrom != null && awayFrom.distanceToSqr(tx, ty, tz) < minDist)
				continue;
			if (c.distSqr(blockPosition()) < 4)
				continue;
			if (!randomTeleport(tx, ty + 0.1, tz, false))
				continue;
			BlockPos landed = blockPosition();
			Vec3 to = position();
			teleportTo(from.x, from.y, from.z);
			if (!isInsideHome(landed))
				continue;
			beginTeleport(to);
			return true;
		}
		return false;
	}

	/** Телепортується впритул до блоку (коли не може до нього дійти). */
	boolean teleportNextTo(BlockPos target) {
		Vec3 from = position();
		for (Direction dir : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
			BlockPos p = target.relative(dir);
			if (!isInsideHome(p) && !isInsideHome(p.above()))
				continue;
			if (randomTeleport(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, false)) {
				boolean close = distanceToSqr(Vec3.atCenterOf(target)) <= 6.0D;
				Vec3 to = position();
				teleportTo(from.x, from.y, from.z);
				if (close) {
					beginTeleport(to);
					return true;
				}
			}
		}
		return false;
	}

	/** Фаза 1: крутиться дзиґою на місці й зникає (анімація TELEPORT_OUT). */
	void beginTeleport(Vec3 to) {
		pendingTeleport = to;
		teleportTicks = TELEPORT_DELAY;
		busyTicks = 0;
		getNavigation().stop();
		playAnim(EV_TP_OUT);
		if (level() instanceof ServerLevel level)
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.FOX_TELEPORT, SoundSource.NEUTRAL, 0.8f, 1.4f);
	}

	/** Фаза 2: переноситься й розкручується з клубка диму (TELEPORT_IN). */
	private void finishTeleport() {
		Vec3 to = pendingTeleport;
		pendingTeleport = null;
		if (to == null || !(level() instanceof ServerLevel level))
			return;
		Vec3 from = position();
		level.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y + 0.4, from.z, 12, 0.2, 0.3, 0.2, 0.01);
		teleportTo(to.x, to.y, to.z);
		getNavigation().stop();
		playAnim(EV_TP_IN);
		level.sendParticles(ParticleTypes.SMOKE, to.x, to.y + 0.4, to.z, 12, 0.2, 0.3, 0.2, 0.01);
		level.playSound(null, to.x, to.y, to.z, SoundEvents.FOX_TELEPORT, SoundSource.NEUTRAL, 0.8f, 1.4f);
	}

	// ------------------------------------------------------------------ люлька

	/** Задобрений Домовик (люльку вже отримав) час від часу зупиняється й курить: затягується і видихає дим. */
	private void smokeTick(ServerLevel level) {
		if (smokeCooldown > 0)
			smokeCooldown--;
		if (smokePuffTicks > 0 && --smokePuffTicks == 0) {
			Vec3 look = Vec3.directionFromRotation(0, getYHeadRot());
			Vec3 mouth = position().add(look.scale(0.3)).add(0, 0.6, 0);
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mouth.x, mouth.y, mouth.z, 1, 0.03, 0.03, 0.03, 0.005);
			level.sendParticles(ParticleTypes.SMOKE, mouth.x, mouth.y, mouth.z, 8, 0.08, 0.05, 0.08, 0.02);
		}
		if (smokeCooldown <= 0 && !isBusy() && !talking && getNavigation().isDone() && !isHoldingBroom() && !isSitting()) {
			smokeCooldown = 300 + random.nextInt(200);
			busyTicks = 72;
			smokePuffTicks = 52; // видих на 2.6 с анімації
			playAnim(EV_SMOKE);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.NEUTRAL, 0.5f, 1.3f);
		} else if (tickCount % 30 == 0) {
			// тоненький димок з люльки в руці
			float yaw = yBodyRot * Mth.DEG_TO_RAD;
			double rx = -Mth.cos(yaw) * 0.22, rz = -Mth.sin(yaw) * 0.22;
			double fx = -Mth.sin(yaw) * 0.22, fz = Mth.cos(yaw) * 0.22;
			level.sendParticles(ParticleTypes.SMOKE, getX() + rx + fx, getY() + 0.4, getZ() + rz + fz, 1, 0.01, 0.02, 0.01, 0.003);
		}
	}

	// ------------------------------------------------------------------ взаємодія

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (this.level().isClientSide())
			return InteractionResult.sidedSuccess(true);
		if (scene > 0) {
			// чужий домовик не говорить — лише зникає
			if (scene == 1) {
				scene = 2;
				sceneTicks = 8;
			}
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = player.getItemInHand(hand);
		int stage = getQuestStage();
		if (isAngry())
			return InteractionResult.FAIL; // розгніваний не розмовляє

		if (stage == STAGE_APPEASED && DomovykIdentity.isTreat(stack) && !stack.is(MythologyOlenchikModItems.RITUAL_OBJECT.get()))
			return treat(player, stack) ? InteractionResult.SUCCESS : InteractionResult.PASS;

		if (stack.is(MythologyOlenchikModItems.PACKED_PIPE.get())) {
			if (stage == STAGE_QUEST) {
				if (!player.getAbilities().instabuild)
					stack.shrink(1);
				appease(player);
				return InteractionResult.SUCCESS;
			}
			if (stage == STAGE_SUMMONED) {
				player.displayClientMessage(Component.literal("§6Домовик §7підозріло дивиться на люльку. Може, спершу поговорити?"), true);
			} else {
				player.displayClientMessage(Component.literal("§6Домовик: §fОдної люльки мені досить, дякую."), true);
				return InteractionResult.SUCCESS;
			}
		}

		if (hand != InteractionHand.MAIN_HAND)
			return InteractionResult.PASS;

		if (player instanceof ServerPlayer serverPlayer) {
			net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(serverPlayer, this, false);
			if (stage != STAGE_SUMMONED) // у розмові на цих стадіях він показує рецепт люльки
				net.mcreator.mythologyolenchik.home.RecipeLocks.learnPipe(player);
			getNavigation().stop();
			talking = true;
			serverPlayer.getCapability(MythologyOlenchikModVariables.PLAYER_VARIABLES_CAPABILITY, null).ifPresent(cap -> {
				cap.domovyk_chant_count = 0;
				cap.syncPlayerVariables(serverPlayer);
			});
			BlockPos pos = blockPosition();
			NetworkHooks.openScreen(serverPlayer, new MenuProvider() {
				@Override
				public Component getDisplayName() {
					return Component.literal("Домовик");
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
					return new DomovykDialogueMenu(id, inv, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(pos));
				}
			}, pos);
		}
		return InteractionResult.SUCCESS;
	}

	/** Гравець має набиту люльку в інвентарі (будь-де). */
	public static boolean hasPipeInInventory(Player player) {
		return player.getInventory().contains(new ItemStack(MythologyOlenchikModItems.PACKED_PIPE.get()));
	}

	/** Забирає люльку з інвентаря гравця (з діалогу: «Тримай, діду») і задобрюється. */
	public boolean takePipeFrom(Player player) {
		if (getQuestStage() == STAGE_APPEASED)
			return false;
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(MythologyOlenchikModItems.PACKED_PIPE.get())) {
				if (!player.getAbilities().instabuild)
					inv.removeItem(i, 1);
				appease(player);
				return true;
			}
		}
		return false;
	}

	/** Отримав люльку: задобрений. */
	private void appease(Player player) {
		setQuestStage(STAGE_APPEASED);
		if (owner == null)
			setOwner(player);
		net.mcreator.mythologyolenchik.quest.Quests.complete(player, net.mcreator.mythologyolenchik.quest.Quest.PIPE);
		changeAffection(5, player);
		getNavigation().stop();
		ServerLevel level = (ServerLevel) level();
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.9, getZ(), 6, 0.1, 0.1, 0.1, 0.02);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.8, getZ(), 10, 0.3, 0.3, 0.3, 0.1);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.NEUTRAL, 1f, 1f);
		player.displayClientMessage(Component.literal("§6Домовик: §fОце аромат! Ну, хазяїне, тепер я твою хату стерегтиму."), false);
		cleanCheckTicks = 40; // задобрений — одразу береться до віника
	}

	boolean superHurt(DamageSource source, float amount) {
		return super.hurt(source, amount);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide() || isInvulnerableTo(source))
			return super.hurt(source, amount);
		if (boss != null)
			return boss.hurt(source, amount);
		// поза боєм дух не гине: щонайбільше лишається ледь живий — і розгнівається
		boolean lethal = getHealth() - amount < 1.0F;
		boolean result = super.hurt(source, Math.max(0, Math.min(amount, getHealth() - 1.0F)));
		if (result && source.getEntity() instanceof Player player && !player.isSpectator()) {
			long now = level().getGameTime();
			if (now - lastHitTime > 20 * 30)
				hitCount = 0;
			lastHitTime = now;
			hitCount++;
			changeAffection(-15, player);
			if (hitCount >= 3 || lethal || getHealth() < getMaxHealth() * 0.5F) {
				DomovykBoss.begin(this, player);
				return true;
			}
			if (hitCount == 1)
				player.displayClientMessage(Component.literal("§6" + getIdentity().name() + ": §c«Ще раз мене зачепиш — пожалкуєш, що на світ народився!»"), false);
			else
				player.displayClientMessage(Component.literal("§6" + getIdentity().name() + ": §4«Ну, начувайся!..»"), false);
			if (getQuestStage() == STAGE_APPEASED) {
				setQuestStage(STAGE_QUEST);
				player.displayClientMessage(Component.literal("§6Домовик: §fОт як ти дякуєш?! Без нової люльки й не підходь!"), false);
			}
			if (!isTeleporting())
				teleportInsideHome(player);
			teleportCooldown = 60;
			prankCooldown = Math.min(prankCooldown, 100); // розсердився — нашкодить швидше
		}
		return result;
	}

	@Override
	public void die(DamageSource source) {
		if (!level().isClientSide() && isHoldingBroom() && broomFrom != 0)
			spawnAtLocation(broomStack()); // чужий віник не пропадає
		if (boss != null)
			boss.stopBar();
		super.die(source);
		if (!level().isClientSide() && source.getEntity() instanceof Player player)
			banish(player);
	}

	/** Господаря прогнали: хата проклята й занепадає, а гравцеві — очищати хату й шукати нового. */
	public void banish(@Nullable Player player) {
		if (!(level() instanceof ServerLevel level))
			return;
		if (isHoldingBroom() && broomFrom != 0)
			spawnAtLocation(broomStack());
		BlockPos home = homePos != null ? homePos : blockPosition();
		net.mcreator.mythologyolenchik.home.HomeMemory.get(level).curse(home);
		if (lastScan != null)
			HouseDecay.ruin(level, lastScan);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.6, getZ(), 40, 0.4, 0.6, 0.4, 0.03);
		level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.6, getZ(), 12, 0.3, 0.5, 0.3, 0.02);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.HOSTILE, 1.5f, 0.6f);
		for (Player p : level.getEntitiesOfClass(Player.class, new AABB(home).inflate(32))) {
			if (p != player && (owner == null || !owner.equals(p.getUUID())))
				continue;
			markHadDomovyk(p);
			p.sendSystemMessage(Component.literal("§8" + getIdentity().name() + " пішов із хати назавжди. Без господаря в ній не буде ладу — і сам він уже не повернеться."));
			p.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 20 * 60 * 10, 0));
			p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 60, 0));
			net.mcreator.mythologyolenchik.quest.Quests.reset(p, net.mcreator.mythologyolenchik.quest.Quest.BANISHED);
			net.mcreator.mythologyolenchik.quest.Quests.reset(p, net.mcreator.mythologyolenchik.quest.Quest.INVITE);
			net.mcreator.mythologyolenchik.quest.Quests.start(p, net.mcreator.mythologyolenchik.quest.Quest.BANISHED);
			net.mcreator.mythologyolenchik.quest.Quests.setHome(p, net.mcreator.mythologyolenchik.quest.Quest.BANISHED, home);
		}
		discard();
	}

	public static final String HAD_DOMOVYK_TAG = "mythology_olenchik_had_domovyk";

	/** Після першого Домовика обряд з кашею вже не діє: нового треба шукати й запрошувати. */
	public static void markHadDomovyk(Player p) {
		CompoundTag data = p.getPersistentData();
		if (!data.contains(Player.PERSISTED_NBT_TAG))
			data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
		data.getCompound(Player.PERSISTED_NBT_TAG).putBoolean(HAD_DOMOVYK_TAG, true);
	}

	public static boolean hadDomovyk(Player p) {
		return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(HAD_DOMOVYK_TAG);
	}

	// ------------------------------------------------------------------ задобрений Домовик

	/** Нечисть у межах дому підсвічується й слабне. */
	private void guardHome(ServerLevel level) {
		List<Mob> monsters = level.getEntitiesOfClass(Mob.class, homeBox(), m -> m instanceof Enemy && m.isAlive());
		for (Mob m : monsters) {
			m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
			m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, true));
			m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, true));
		}
		if (!monsters.isEmpty())
			notifyNearby(homePos, "§6Домовик: §f«Нечисть у хаті! Я її придержу...»", 24, false);
	}

	/** Раз на добу кладе гостинець у випадкову скриню дому. */
	private void tryLeaveGift(ServerLevel level) {
		long day = level.getDayTime() / 24000L;
		if (lastGiftDay < 0) {
			lastGiftDay = day;
			return;
		}
		if (day <= lastGiftDay)
			return;
		List<BlockPos> containers = findInHome(this::isPrankContainer);
		if (containers.isEmpty())
			return;
		lastGiftDay = day;
		BlockPos pos = containers.get(random.nextInt(containers.size()));
		Container c = containerAt(pos);
		if (c == null)
			return;
		ItemStack[] gifts = {new ItemStack(Items.BREAD, 2), new ItemStack(Items.COOKIE, 4), new ItemStack(Items.HONEY_BOTTLE), new ItemStack(Items.SWEET_BERRIES, 6),
				new ItemStack(Items.BAKED_POTATO, 3), new ItemStack(Items.EMERALD), new ItemStack(Items.CANDLE, 2), new ItemStack(Items.PUMPKIN_PIE)};
		ItemStack rest = ItemHandlerHelper.insertItemStacked(new InvWrapper(c), gifts[random.nextInt(gifts.length)].copy(), false);
		if (rest.getCount() == 0) {
			c.setChanged();
			openContainer(pos);
			notifyNearby(pos, "§6Домовик §7щось поклав у скриню...", 24, true);
		}
	}

	// ------------------------------------------------------------------ шкода

	List<BlockPos> findInHome(java.util.function.Predicate<BlockPos> filter) {
		List<BlockPos> found = new ArrayList<>();
		for (BlockPos p : homeBlocks) {
			if (filter.test(p))
				found.add(p);
		}
		return found;
	}

	boolean isPrankContainer(BlockPos pos) {
		BlockEntity be = level().getBlockEntity(pos);
		return be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity;
	}

	private boolean isWoodenDoor(BlockPos pos) {
		BlockState s = level().getBlockState(pos);
		return s.getBlock() instanceof DoorBlock && DoorBlock.isWoodenDoor(s) && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
	}

	private boolean isLitLight(BlockPos pos) {
		BlockState s = level().getBlockState(pos);
		return (s.getBlock() instanceof AbstractCandleBlock || s.getBlock() instanceof CampfireBlock) && s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT);
	}

	@Nullable
	Container containerAt(BlockPos pos) {
		BlockState s = level().getBlockState(pos);
		if (s.getBlock() instanceof ChestBlock chest)
			return ChestBlock.getContainer(chest, s, level(), pos, true);
		return level().getBlockEntity(pos) instanceof BarrelBlockEntity barrel ? barrel : null;
	}

	void openContainer(BlockPos pos) {
		if (pos.equals(openedContainer)) {
			closeContainerTicks = Math.max(closeContainerTicks, 20);
			return;
		}
		if (openedContainer != null)
			closeContainer();
		BlockState s = level().getBlockState(pos);
		if (s.getBlock() instanceof ChestBlock) {
			level().blockEvent(pos, s.getBlock(), 1, 1);
			level().playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5f, 1.1f);
		} else if (s.getBlock() instanceof BarrelBlock) {
			level().setBlock(pos, s.setValue(BarrelBlock.OPEN, true), 3);
			level().playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.5f, 1.1f);
		} else {
			return;
		}
		openedContainer = pos;
		closeContainerTicks = 20;
	}

	private void closeContainer() {
		BlockPos pos = openedContainer;
		openedContainer = null;
		if (pos == null)
			return;
		BlockState s = level().getBlockState(pos);
		if (s.getBlock() instanceof ChestBlock) {
			int viewers = ChestBlockEntity.getOpenCount(level(), pos);
			level().blockEvent(pos, s.getBlock(), 1, viewers);
			if (viewers == 0)
				level().playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5f, 1.1f);
		} else if (s.getBlock() instanceof BarrelBlock && s.getValue(BarrelBlock.OPEN)) {
			level().setBlock(pos, s.setValue(BarrelBlock.OPEN, false), 3);
			level().playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5f, 1.1f);
		}
	}

	/** Повідомлення в панель над хотбаром гравцям поблизу (не частіше разу на 30 с). */
	void notifyNearby(BlockPos pos, String text, double radius, boolean force) {
		long now = level().getGameTime();
		if (!force && now < nextNoticeTime)
			return;
		nextNoticeTime = now + 600;
		for (Player p : level().getEntitiesOfClass(Player.class, new AABB(pos).inflate(radius)))
			p.displayClientMessage(Component.literal(text), true);
	}

	/** Те, що можна збити: смолоскипи (на стіні й на підлозі) та незапалені свічки. */
	private boolean isKnockable(BlockPos pos) {
		BlockState s = level().getBlockState(pos);
		if (s.getBlock() instanceof RedstoneTorchBlock || s.getBlock() instanceof RedstoneWallTorchBlock)
			return false;
		if (s.getBlock() instanceof TorchBlock || s.getBlock() instanceof WallTorchBlock)
			return true;
		return s.getBlock() instanceof CandleBlock && !s.getValue(BlockStateProperties.LIT);
	}

	private enum PrankType {
		CONTAINER, DOOR, LIGHT, KNOCK
	}

	/** Виконує шкоду. Повертає -1, якщо не вийшло, інакше скільки тіків ще стояти (поки жує). */
	private int doPrank(PrankType type, BlockPos pos) {
		ServerLevel level = (ServerLevel) level();
		switch (type) {
			case KNOCK -> {
				if (!isKnockable(pos))
					return -1;
				level.destroyBlock(pos, true, this); // випадає предметом
				notifyNearby(pos, "§7Щось брязнуло — і в хаті стало темніше...", 16, false);
				return 0;
			}
			case DOOR -> {
				BlockState s = level.getBlockState(pos);
				if (!(s.getBlock() instanceof DoorBlock door))
					return -1;
				door.setOpen(this, level, s, pos, !s.getValue(DoorBlock.OPEN));
				return 0;
			}
			case LIGHT -> {
				BlockState s = level.getBlockState(pos);
				if (s.getBlock() instanceof AbstractCandleBlock) {
					AbstractCandleBlock.extinguish(null, s, level, pos);
				} else if (s.getBlock() instanceof CampfireBlock) {
					CampfireBlock.dowse(this, level, pos, s);
					level.setBlock(pos, s.setValue(CampfireBlock.LIT, false), 11);
					level.playSound(null, pos, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 0.7f, 1.2f);
				} else {
					return -1;
				}
				level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 6, 0.15, 0.1, 0.15, 0.01);
				notifyNearby(pos, "§7Хтось дмухнув — і вогник згас...", 16, false);
				return 0;
			}
			case CONTAINER -> {
				Container c = containerAt(pos);
				if (c == null)
					return -1;
				List<Integer> food = new ArrayList<>(), filled = new ArrayList<>();
				for (int i = 0; i < c.getContainerSize(); i++) {
					ItemStack st = c.getItem(i);
					if (st.isEmpty())
						continue;
					filled.add(i);
					if (st.isEdible())
						food.add(i);
				}
				if (filled.isEmpty())
					return -1;
				openContainer(pos);
				int extra = 0;
				float r = random.nextFloat();
				if (!food.isEmpty() && r < 0.55F) {
					eatFrom(level, c, food.get(random.nextInt(food.size())), pos);
					extra = 32;
				} else if (r < 0.8F && hideItems(level, c, filled.get(random.nextInt(filled.size())), pos)) {
					// сховав
				} else {
					throwItems(level, c, filled, pos);
				}
				c.setChanged();
				return extra;
			}
		}
		return -1;
	}

	private void eatFrom(ServerLevel level, Container c, int slot, BlockPos pos) {
		ItemStack st = c.getItem(slot);
		ItemStack eaten = st.copyWithCount(1);
		st.shrink(1);
		c.setItem(slot, st);
		playAnim(EV_EAT);
		Vec3 mouth = position().add(Vec3.directionFromRotation(0, getYHeadRot()).scale(0.25)).add(0, 0.55, 0);
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, eaten), mouth.x, mouth.y, mouth.z, 10, 0.08, 0.05, 0.08, 0.05);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.9f, 1.4f);
		if (random.nextInt(4) == 0)
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_BURP, SoundSource.NEUTRAL, 0.6f, 1.6f);
		heal(2);
		notifyNearby(pos, "§7Із комори чути тихе чавкання...", 16, false);
	}

	private boolean hideItems(ServerLevel level, Container from, int slot, BlockPos fromPos) {
		List<BlockPos> others = findInHome(p -> isPrankContainer(p) && p.distSqr(fromPos) > 2);
		if (others.isEmpty())
			return false;
		BlockPos toPos = others.get(random.nextInt(others.size()));
		Container to = containerAt(toPos);
		if (to == null || to == from)
			return false;
		ItemStack taken = from.removeItem(slot, Math.min(16, from.getItem(slot).getCount()));
		ItemStack rest = ItemHandlerHelper.insertItemStacked(new InvWrapper(to), taken, false);
		if (!rest.isEmpty())
			rest = ItemHandlerHelper.insertItemStacked(new InvWrapper(from), rest, false);
		if (!rest.isEmpty())
			dropStack(level, fromPos, rest);
		to.setChanged();
		level.playSound(null, toPos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4f, 0.8f);
		notifyNearby(fromPos, "§7Здається, хтось порпався у твоїх речах...", 16, false);
		return true;
	}

	private void throwItems(ServerLevel level, Container c, List<Integer> filled, BlockPos pos) {
		int count = 1 + random.nextInt(3);
		for (int i = 0; i < count && !filled.isEmpty(); i++) {
			int slot = filled.remove(random.nextInt(filled.size()));
			ItemStack taken = c.removeItem(slot, 1 + random.nextInt(Math.min(8, c.getItem(slot).getCount())));
			dropStack(level, pos, taken);
		}
		level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7f, 0.6f);
		notifyNearby(pos, "§7Щось грюкнуло кришкою скрині...", 16, false);
	}

	private void dropStack(ServerLevel level, BlockPos pos, ItemStack stack) {
		if (stack.isEmpty())
			return;
		ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, stack);
		item.setDeltaMovement((random.nextDouble() - 0.5) * 0.3, 0.25, (random.nextDouble() - 0.5) * 0.3);
		item.setPickUpDelay(20);
		level.addFreshEntity(item);
	}

	/** Ціль: дійти до скрині / дверей / свічки й нашкодити. Не дійшов за 5 с — телепортується впритул. */
	private class PrankGoal extends Goal {
		@Nullable
		private BlockPos target;
		private PrankType type;
		private int timeout;

		PrankGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (!isMischievous() || prankCooldown > 0 || homePos == null)
				return false;
			List<BlockPos> containers = new ArrayList<>(), doors = new ArrayList<>(), lights = new ArrayList<>(), knocks = new ArrayList<>();
			for (BlockPos p : findInHome(p -> true)) {
				if (isPrankContainer(p)) {
					Container c = containerAt(p);
					if (c != null && !c.isEmpty())
						containers.add(p);
				} else if (isWoodenDoor(p)) {
					doors.add(p);
				} else if (isLitLight(p)) {
					lights.add(p);
				} else if (isKnockable(p)) {
					knocks.add(p);
				}
			}
			// зважений вибір серед того, що є в хаті: скрині 40, вогники 25, смолоскипи/свічки 20, двері 15
			float[] weights = {containers.isEmpty() ? 0 : 40, lights.isEmpty() ? 0 : 25, knocks.isEmpty() ? 0 : 20, doors.isEmpty() ? 0 : 15};
			float total = weights[0] + weights[1] + weights[2] + weights[3];
			if (total <= 0) {
				prankCooldown = 300; // нема де шкодити — спробує пізніше
				return false;
			}
			float r = random.nextFloat() * total;
			if ((r -= weights[0]) < 0) {
				type = PrankType.CONTAINER;
				target = containers.get(random.nextInt(containers.size()));
			} else if ((r -= weights[1]) < 0) {
				type = PrankType.LIGHT;
				target = lights.get(random.nextInt(lights.size()));
			} else if ((r -= weights[2]) < 0) {
				type = PrankType.KNOCK;
				target = knocks.get(random.nextInt(knocks.size()));
			} else {
				type = PrankType.DOOR;
				target = doors.get(random.nextInt(doors.size()));
			}
			return true;
		}

		/** -1: ще йде до цілі; інакше лічильник тіків від початку дії. */
		private int actTimer = -1;
		private int actAt, actEnd;

		@Override
		public void start() {
			timeout = 200;
			actTimer = -1;
			moveToTarget();
		}

		/** Дійшов: зупиняється й грає анімацію; сама шкода стається на ключовому кадрі (actAt). */
		private void beginAction() {
			getNavigation().stop();
			actTimer = 0;
			switch (type) {
				case CONTAINER -> {
					openContainer(target);
					closeContainerTicks = 45;
					playAnim(EV_RUMMAGE);
					actAt = 33; // кидок через плече
					actEnd = 40;
				}
				case DOOR, KNOCK -> {
					playAnim(EV_SHOVE);
					actAt = 7;
					actEnd = 18;
				}
				case LIGHT -> {
					playAnim(EV_BLOW);
					actAt = 12;
					actEnd = 24;
				}
			}
		}

		private void moveToTarget() {
			if (target != null)
				getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.15D);
		}

		@Override
		public boolean canContinueToUse() {
			if (target == null)
				return false;
			if (actTimer >= 0)
				return !talking;
			return (timeout > 0 || isTeleporting()) && isMischievous();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (target == null || isTeleporting())
				return;
			Vec3 center = Vec3.atCenterOf(target);
			getLookControl().setLookAt(center.x, center.y, center.z);
			if (actTimer >= 0) {
				actTimer++;
				if (actTimer == actAt) {
					int extra = doPrank(type, target);
					if (extra > 0) {
						actEnd = actTimer + extra;
						closeContainerTicks = Math.max(closeContainerTicks, extra / 2);
					}
				}
				if (actTimer >= actEnd)
					target = null;
				return;
			}
			timeout--;
			if (distanceToSqr(center) <= (type == PrankType.LIGHT || type == PrankType.KNOCK ? 7.5D : 3.5D) || (timeout < 100 && distanceToSqr(center) <= 6.0D)) {
				beginAction();
				return;
			}
			if (getNavigation().isDone()) {
				if (timeout < 100) {
					if (!teleportNextTo(target))
						timeout = 0;
				} else if (timeout % 20 == 0) {
					moveToTarget();
				}
			}
		}

		@Override
		public void stop() {
			target = null;
			actTimer = -1;
			getNavigation().stop();
			prankCooldown = 500 + random.nextInt(700);
		}
	}

	// ------------------------------------------------------------------ віник

	private void setBroom(boolean holding) {
		if (holding != isHoldingBroom()) {
			this.entityData.set(DATA_BROOM, holding);
			playAnim(EV_SWAP); // люлька за спину — віник у руку (і навпаки)
		}
	}

	private void setSweeping(boolean sweeping) {
		this.entityData.set(DATA_SWEEPING, sweeping);
	}

	void setRestPose(int pose) {
		this.entityData.set(DATA_REST, pose);
	}

	private static int broomSlot(Container c) {
		for (int i = 0; i < c.getContainerSize(); i++)
			if (c.getItem(i).is(HomeContent.broom))
				return i;
		return -1;
	}

	@Nullable
	private BlockPos findLeaningBroom() {
		for (BlockPos p : homeBlocks)
			if (level().getBlockState(p).is(HomeContent.leaningBroom))
				return p;
		return null;
	}

	@Nullable
	private BlockPos findBroomChest() {
		BlockPos best = null;
		for (BlockPos p : homeBlocks) {
			if (!isPrankContainer(p))
				continue;
			Container c = containerAt(p);
			if (c != null && broomSlot(c) >= 0 && (best == null || p.distSqr(blockPosition()) < best.distSqr(blockPosition())))
				best = p;
		}
		return best;
	}

	private boolean nearDoor(BlockPos p) {
		for (Direction d : Direction.values())
			if (level().getBlockState(p.relative(d)).getBlock() instanceof DoorBlock)
				return true;
		return false;
	}

	/** Вільне місце під стіною, де можна приставити віник (найближче з кількох випадкових). */
	@Nullable
	private BlockPos[] findFreeWall() {
		if (standCells.isEmpty())
			return null;
		BlockPos[] best = null;
		double bestDist = Double.MAX_VALUE;
		for (int i = 0; i < 48; i++) {
			BlockPos c = standCells.get(random.nextInt(standCells.size()));
			if (nearDoor(c) || HouseDecay.isMess(level().getBlockState(c)))
				continue;
			for (Direction d : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
				if (LeaningBroomBlock.leaningAt(level(), c, d) == null)
					continue;
				double dist = c.distSqr(blockPosition());
				if (dist < bestDist) {
					bestDist = dist;
					best = new BlockPos[] {c, c.relative(d)};
				}
				break;
			}
		}
		return best;
	}

	/** Бере віник: зі стіни, зі скрині або вичаровує свій. */
	private boolean takeBroom(int kind, @Nullable BlockPos at) {
		ServerLevel level = (ServerLevel) level();
		if (kind == 1) {
			BlockState s = level.getBlockState(at);
			if (!s.is(HomeContent.leaningBroom))
				return false;
			broomFromWall = s.getValue(LeaningBroomBlock.FACING).getOpposite();
			broomWear = s.getValue(LeaningBroomBlock.WEAR);
			level.removeBlock(at, false);
			level.playSound(null, at, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5f, 1.0f);
		} else if (kind == 2) {
			Container c = containerAt(at);
			int slot = c == null ? -1 : broomSlot(c);
			if (slot < 0)
				return false;
			broomWear = c.removeItem(slot, 1).getDamageValue();
			c.setChanged();
			openContainer(at);
			closeContainerTicks = 25;
			playAnim(EV_RUMMAGE);
		} else {
			broomWear = 0;
			level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.5, getZ(), 5, 0.15, 0.2, 0.15, 0.01);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.FOX_SNIFF, SoundSource.NEUTRAL, 0.6f, 1.4f);
		}
		broomFrom = kind;
		broomFromPos = at == null ? null : at.immutable();
		setBroom(true);
		return true;
	}

	/** Кладе віник у pos (1 — приставляє до стіни wall, 2 — у скриню). Повертає false, якщо не вийшло. */
	private boolean putBroom(int kind, BlockPos pos, @Nullable BlockPos wall) {
		ServerLevel level = (ServerLevel) level();
		if (kind == 1) {
			Direction d = null;
			for (Direction dir : Direction.Plane.HORIZONTAL)
				if (pos.relative(dir).equals(wall))
					d = dir;
			BlockState s = d == null ? null : LeaningBroomBlock.leaningAt(level, pos, d);
			if (s == null)
				return false;
			level.setBlock(pos, s.setValue(LeaningBroomBlock.WEAR, broomWear), 3);
			level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.6f, 1.2f);
		} else if (kind == 2) {
			Container c = containerAt(pos);
			if (c == null)
				return false;
			ItemStack rest = ItemHandlerHelper.insertItemStacked(new InvWrapper(c), broomStack(), false);
			if (!rest.isEmpty())
				return false;
			c.setChanged();
			openContainer(pos);
		} else {
			return false;
		}
		return true;
	}

	/** Узятий віник як предмет (з тим самим зносом). */
	private ItemStack broomStack() {
		ItemStack st = new ItemStack(HomeContent.broom);
		st.setDamageValue(broomWear);
		return st;
	}

	/** Куди повернути віник: туди, звідки взяв; якщо там уже не стане — під вільну стіну. {kind, pos, wall} або null — нема куди. */
	@Nullable
	private Object[] planBroomReturn() {
		if (broomFrom == 1 && broomFromPos != null && LeaningBroomBlock.leaningAt(level(), broomFromPos, broomFromWall) != null)
			return new Object[] {1, broomFromPos, broomFromPos.relative(broomFromWall)};
		if (broomFrom == 2 && broomFromPos != null && containerAt(broomFromPos) != null)
			return new Object[] {2, broomFromPos, null};
		BlockPos[] wall = findFreeWall();
		return wall == null ? null : new Object[] {1, wall[0], wall[1]};
	}

	/** Віник із рук — миттю (коли перервали). Свій вичаруваний просто зникає. */
	private void dropBroomNow() {
		if (!isHoldingBroom())
			return;
		if (broomFrom != 0) {
			Object[] plan = planBroomReturn();
			if (plan == null || !putBroom((Integer) plan[0], (BlockPos) plan[1], (BlockPos) plan[2]))
				spawnAtLocation(broomStack());
		} else if (level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.5, getZ(), 4, 0.15, 0.2, 0.15, 0.01);
		}
		broomFrom = 0;
		broomFromPos = null;
		setBroom(false);
	}

	boolean closeTo(BlockPos target, boolean reachUp) {
		Vec3 c = Vec3.atCenterOf(target);
		double dx = c.x - getX(), dz = c.z - getZ(), dy = c.y - getY();
		return dx * dx + dz * dz <= (reachUp ? 2.6 : 3.2) && dy > -1.5 && dy < (reachUp ? 3.6 : 2.0);
	}

	/**
	 * Прибирання віником: бере віник (зі стіни, зі скрині або свій), ховаючи люльку за спину,
	 * обходить пил, павутиння й мишачі нори, кожне помете, а потім ставить віник туди, звідки взяв.
	 * Щойно з'явившись, Домовик прибирає хату раз; задобрений — щоразу, як набереться безладу, а інколи й просто так мете.
	 */
	private class CleanGoal extends Goal {
		private static final int FETCH = 0, SWAP = 1, WORK = 2, RETURN = 3, DONE = 4;
		private int phase;
		private boolean idle;
		private int idleSweeps;
		private int fetchKind;
		@Nullable
		private BlockPos fetchPos;
		@Nullable
		private BlockPos target;
		private int timer, timeout;
		private boolean sweepingNow;
		@Nullable
		private Object[] returnPlan;

		CleanGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (talking || homePos == null || lastScan == null || homeOutdoors || isTeleporting() || cleanCheckTicks > 0)
				return false;
			cleanCheckTicks = 80;
			if (isHoldingBroom()) { // віник лишився в руках (наприклад, після перезаходу) — доробить і віднесе
				idle = false;
				return true;
			}
			boolean appeased = getQuestStage() == STAGE_APPEASED;
			if (!appeased && !initialCleanPending)
				return false;
			if (!HouseDecay.findMess((ServerLevel) level(), lastScan).isEmpty()) {
				idle = false;
				return true;
			}
			initialCleanPending = false;
			if (appeased && idleSweepCooldown <= 0 && random.nextInt(3) == 0) {
				idleSweepCooldown = 2400 + random.nextInt(3600);
				idle = true;
				return true;
			}
			return false;
		}

		@Override
		public void start() {
			setRestPose(REST_NONE);
			target = null;
			returnPlan = null;
			idleSweeps = 0;
			sweepingNow = false;
			if (isHoldingBroom()) {
				phase = WORK;
				return;
			}
			chooseBroom();
		}

		private void chooseBroom() {
			phase = FETCH;
			timeout = 200;
			fetchPos = findLeaningBroom();
			fetchKind = 1;
			if (fetchPos == null) {
				fetchPos = findBroomChest();
				fetchKind = 2;
			}
			if (fetchPos == null) {
				fetchKind = 0;
				takeBroom(0, null);
				phase = SWAP;
				timer = 16;
				getNavigation().stop();
			} else {
				walkTo(fetchPos);
			}
		}

		private void walkTo(BlockPos p) {
			getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1.0D);
		}

		/** Іде до p; true — дійшов. Не дійшов за timeout — телепортується впритул або робить звідти, де стоїть. */
		private boolean approach(BlockPos p, boolean reachUp) {
			if (isTeleporting())
				return false;
			Vec3 c = Vec3.atCenterOf(p);
			getLookControl().setLookAt(c.x, c.y, c.z);
			if (closeTo(p, reachUp)) {
				getNavigation().stop();
				return true;
			}
			if (--timeout <= 0)
				return true;
			if (getNavigation().isDone()) {
				if (timeout < 120) {
					if (!teleportNextTo(p))
						timeout = 0;
				} else if (timeout % 20 == 0) {
					walkTo(p);
				}
			}
			return false;
		}

		@Override
		public boolean canContinueToUse() {
			return phase != DONE && !talking;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			ServerLevel level = (ServerLevel) level();
			switch (phase) {
				case FETCH -> {
					if (approach(fetchPos, false)) {
						if (takeBroom(fetchKind, fetchPos)) {
							phase = SWAP;
							timer = 16;
						} else {
							chooseBroom(); // віник забрали з-під носа — шукає інший
						}
					}
				}
				case SWAP -> {
					getNavigation().stop();
					if (--timer <= 0)
						phase = returnPlan != null ? DONE : WORK;
				}
				case WORK -> work(level);
				case RETURN -> {
					BlockPos pos = (BlockPos) returnPlan[1];
					if (approach(pos, false)) {
						if (!putBroom((Integer) returnPlan[0], pos, (BlockPos) returnPlan[2])) {
							returnPlan = planBroomReturn();
							if (returnPlan != null && timeout > 0) {
								timeout = 200;
								walkTo((BlockPos) returnPlan[1]);
								return;
							}
							spawnAtLocation(broomStack());
						}
						broomFrom = 0;
						broomFromPos = null;
						setBroom(false);
						phase = SWAP;
						timer = 16;
						if (returnPlan == null)
							returnPlan = new Object[0];
					}
				}
			}
		}

		private void work(ServerLevel level) {
			if (target == null) {
				if (idle) {
					if (idleSweeps >= 2 + random.nextInt(2)) {
						beginReturn();
						return;
					}
					idleSweeps++;
					target = standCells.isEmpty() ? blockPosition() : standCells.get(random.nextInt(standCells.size()));
				} else {
					List<BlockPos> mess = HouseDecay.findMess(level, lastScan);
					if (mess.isEmpty()) {
						initialCleanPending = false;
						beginReturn();
						return;
					}
					BlockPos me = blockPosition();
					mess.sort((a, b) -> Double.compare(a.distSqr(me), b.distSqr(me)));
					target = mess.get(0);
				}
				timeout = 200;
				sweepingNow = false;
				walkTo(target);
				return;
			}
			if (!sweepingNow) {
				if (!idle && !HouseDecay.isMess(level.getBlockState(target))) {
					target = null; // уже прибрали
					return;
				}
				if (approach(target, true)) {
					sweepingNow = true;
					timer = idle ? 50 + random.nextInt(30) : 36;
					setSweeping(true);
				}
				return;
			}
			// мете
			Vec3 c = Vec3.atBottomCenterOf(target);
			getLookControl().setLookAt(c.x, c.y, c.z);
			if (timer % 8 == 0) {
				Vec3 look = Vec3.directionFromRotation(0, getYRot()).scale(0.6);
				level.sendParticles(ParticleTypes.WHITE_ASH, getX() + look.x, getY() + 0.1, getZ() + look.z, 6, 0.25, 0.05, 0.25, 0.01);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.BRUSH_GENERIC, SoundSource.NEUTRAL, 0.4f, 0.9f + random.nextFloat() * 0.3f);
			}
			if (--timer <= 0) {
				setSweeping(false);
				sweepingNow = false;
				if (!idle)
					HouseDecay.cleanAt(level, target);
				target = null;
			}
		}

		private void beginReturn() {
			setSweeping(false);
			if (broomFrom == 0) { // свій віник — зникає в рукаві
				level().playSound(null, getX(), getY(), getZ(), SoundEvents.FOX_SNIFF, SoundSource.NEUTRAL, 0.5f, 1.5f);
				((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY() + 0.5, getZ(), 4, 0.15, 0.2, 0.15, 0.01);
				setBroom(false);
				phase = SWAP;
				timer = 16;
				returnPlan = new Object[0];
				return;
			}
			returnPlan = planBroomReturn();
			if (returnPlan == null) {
				spawnAtLocation(broomStack()); // нема жодної вільної стіни — кладе на долівку
				broomFrom = 0;
				setBroom(false);
				phase = SWAP;
				timer = 16;
				returnPlan = new Object[0];
				return;
			}
			phase = RETURN;
			timeout = 200;
			walkTo((BlockPos) returnPlan[1]);
		}

		@Override
		public void stop() {
			setSweeping(false);
			if (phase != DONE)
				dropBroomNow();
			phase = DONE;
			target = null;
			getNavigation().stop();
			cleanCheckTicks = 200;
		}
	}

	/** Задобрений Домовик з часом оживляє зів'ялі квіти у вазонах: підходить, дмухає — і квітка знову та, що була. */
	private class TendPlantGoal extends Goal {
		@Nullable
		private BlockPos pot;
		private int timeout, blowTimer;

		TendPlantGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (getQuestStage() != STAGE_APPEASED || talking || plantTimer > 0 || lastScan == null || isHoldingBroom() || tickCount % 40 != 0)
				return false;
			pot = HouseDecay.findWitheredPot((ServerLevel) level(), lastScan);
			if (pot == null)
				plantTimer = 600;
			return pot != null;
		}

		@Override
		public void start() {
			setRestPose(REST_NONE);
			timeout = 200;
			blowTimer = -1;
			getNavigation().moveTo(pot.getX() + 0.5, pot.getY(), pot.getZ() + 0.5, 0.9D);
		}

		@Override
		public boolean canContinueToUse() {
			return pot != null && !talking && getQuestStage() == STAGE_APPEASED;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (pot == null || isTeleporting())
				return;
			Vec3 c = Vec3.atCenterOf(pot);
			getLookControl().setLookAt(c.x, c.y, c.z);
			if (blowTimer >= 0) {
				if (++blowTimer == 12)
					HouseDecay.revivePot((ServerLevel) level(), pot);
				if (blowTimer >= 24)
					pot = null;
				return;
			}
			if (closeTo(pot, true) || --timeout <= 0) {
				getNavigation().stop();
				playAnim(EV_BLOW);
				blowTimer = 0;
			} else if (getNavigation().isDone() && timeout % 20 == 0) {
				if (timeout < 120)
					teleportNextTo(pot);
				else
					getNavigation().moveTo(pot.getX() + 0.5, pot.getY(), pot.getZ() + 0.5, 0.9D);
			}
		}

		@Override
		public void stop() {
			pot = null;
			plantTimer = 2400 + random.nextInt(2400); // наступну — не одразу
		}
	}

	/** Задобрений Домовик відпочиває: сідає на долівку (часто біля печі чи ліжка) і роззирається, а вночі — дрімає й похропує. */
	private class RestGoal extends Goal {
		@Nullable
		private BlockPos spot;
		private int restTicks, timeout;
		private int pose;
		private boolean seated;

		RestGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (getQuestStage() != STAGE_APPEASED || talking || restCooldown > 0 || isHoldingBroom() || isBusy() || !getNavigation().isDone())
				return false;
			return random.nextInt(40) == 0;
		}

		@Override
		public void start() {
			boolean night = level().isNight();
			pose = random.nextFloat() < (night ? 0.7F : 0.25F) ? REST_DOZE : REST_SIT;
			restTicks = 300 + random.nextInt(500);
			seated = false;
			timeout = 160;
			spot = cosySpot();
			if (spot != null)
				getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.8D);
		}

		/** Клітинка поруч із піччю, багаттям чи ліжком (якщо такі є в хаті). */
		@Nullable
		private BlockPos cosySpot() {
			if (random.nextInt(3) == 0)
				return null;
			List<BlockPos> cosy = findInHome(p -> {
				BlockState s = level().getBlockState(p);
				return s.getBlock() instanceof AbstractFurnaceBlock || s.getBlock() instanceof CampfireBlock || s.getBlock() instanceof BedBlock;
			});
			if (cosy.isEmpty())
				return null;
			BlockPos c = cosy.get(random.nextInt(cosy.size()));
			for (Direction d : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
				BlockPos n = c.relative(d);
				if (standCells.contains(n))
					return n;
			}
			return null;
		}

		@Override
		public boolean canContinueToUse() {
			return restTicks > 0 && !talking && getQuestStage() == STAGE_APPEASED && !isHoldingBroom();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (!seated) {
				boolean arrived = spot == null || Vec3.atBottomCenterOf(spot).distanceToSqr(position()) < 0.8 || getNavigation().isDone();
				if (arrived || --timeout <= 0) {
					getNavigation().stop();
					seated = true;
					setRestPose(pose);
				}
				return;
			}
			getNavigation().stop();
			restTicks--;
			if (pose == REST_DOZE && tickCount % 60 == 0 && level() instanceof ServerLevel level) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.FOX_SLEEP, SoundSource.NEUTRAL, 0.5f, 0.7f);
				Vec3 look = Vec3.directionFromRotation(0, yBodyRot).scale(0.25);
				level.sendParticles(ParticleTypes.CLOUD, getX() + look.x, getY() + 0.45, getZ() + look.z, 1, 0.02, 0.02, 0.02, 0.002);
			} else if (pose == REST_SIT && tickCount % 100 == 0 && random.nextInt(3) == 0) {
				level().playSound(null, getX(), getY(), getZ(), SoundEvents.FOX_AMBIENT, SoundSource.NEUTRAL, 0.35f, 0.7f); // щось мугикає собі під ніс
			}
		}

		@Override
		public void stop() {
			setRestPose(REST_NONE);
			restCooldown = 900 + random.nextInt(1500);
		}
	}

	/** Поки курить чи телепортується, стоїть на місці. */
	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return isBusy();
		}

		@Override
		public void start() {
			getNavigation().stop();
		}
	}

	/** Поки з ним говорять — стоїть і дивиться на співрозмовника. */
	private class ListenWhileTalkingGoal extends Goal {
		ListenWhileTalkingGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return talking;
		}

		@Override
		public void start() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			Player p = level().getNearestPlayer(DomovykEntity.this, 8);
			if (p != null)
				getLookControl().setLookAt(p, 30f, 30f);
		}
	}

	// ------------------------------------------------------------------ збереження

	// ------------------------------------------------------------------ сценка: домовик у чужій хаті

	/** 0 — звичайний домовик; 1 — прибирає порожню хату в селі; 2 — помітив гравця; 3 — зникає. Такий домовик не зберігається. */
	private int scene, sceneTicks, sceneLonely;
	@Nullable
	private net.minecraft.world.level.levelgen.structure.BoundingBox sceneBox;

	/** Рідкісна сценка: у хаті, де нікого нема, домовик мете підлогу. Помітить гравця — завмре, гляне й розтане клубком диму. */
	@Nullable
	public static DomovykEntity sceneAt(ServerLevel level, BlockPos at, net.minecraft.world.level.levelgen.structure.BoundingBox box) {
		DomovykEntity d = net.mcreator.mythologyolenchik.init.MythologyOlenchikModEntities.DOMOVYK.get().create(level);
		if (d == null)
			return null;
		d.scene = 1;
		d.sceneBox = box;
		d.setNoAi(true);
		d.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
		d.setYHeadRot(d.getYRot());
		d.homePos = at;
		level.addFreshEntity(d);
		return d;
	}

	public boolean isScene() {
		return scene > 0;
	}

	@Override
	public boolean shouldBeSaved() {
		return scene == 0 && super.shouldBeSaved();
	}

	private void sceneTick(ServerLevel level) {
		sceneTicks++;
		setDeltaMovement(0, getDeltaMovement().y, 0);
		Player near = level.getNearestPlayer(this, 24);
		if (scene == 1) {
			// мете: віником — туди-сюди, зрідка переходить на крок і роззирається
			boolean resting = sceneTicks % 140 > 110;
			setSweeping(!resting);
			if (sceneTicks % 140 == 0) {
				float turn = getYRot() + (random.nextFloat() - 0.5F) * 120;
				setYRot(turn);
				setYBodyRot(turn);
				setYHeadRot(turn);
				Vec3 step = Vec3.directionFromRotation(0, turn).scale(0.6);
				BlockPos to = BlockPos.containing(getX() + step.x, getY(), getZ() + step.z);
				if (sceneBox != null && sceneBox.isInside(to) && level.getBlockState(to).getCollisionShape(level, to).isEmpty()
						&& level.getBlockState(to.above()).getCollisionShape(level, to.above()).isEmpty() && !level.getBlockState(to.below()).getCollisionShape(level, to.below()).isEmpty())
					setPos(getX() + step.x, getY(), getZ() + step.z);
			}
			if (!resting && sceneTicks % 9 == 0)
				level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 0.1, getZ(), 3, 0.35, 0.05, 0.35, 0.01);
			if (!resting && sceneTicks % 23 == 0)
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.WOOL_STEP, SoundSource.NEUTRAL, 0.35F, 1.5F);
			if (near != null && notices(near)) {
				scene = 2;
				sceneTicks = 0;
				setSweeping(false);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.FOX_SNIFF, SoundSource.NEUTRAL, 0.9F, 1.6F);
			}
			// ніхто не прийшов — тихо зникає, коли ніхто не дивиться
			sceneLonely = near == null ? sceneLonely + 1 : 0;
			if (sceneLonely > 600 || sceneTicks > 12000 && near == null)
				discard();
			return;
		}
		if (scene == 2) {
			// завмер, повертається до гостя й дивиться — мить, і зникає
			if (near != null) {
				Vec3 d = near.position().subtract(position());
				float want = (float) (Math.atan2(d.z, d.x) * 180 / Math.PI) - 90;
				float yaw = net.minecraft.util.Mth.approachDegrees(getYRot(), want, 30);
				setYRot(yaw);
				setYBodyRot(yaw);
				setYHeadRot(want);
				setXRot((float) -Math.toDegrees(Math.atan2(near.getEyeY() - getEyeY(), Math.max(0.5, Math.hypot(d.x, d.z)))));
			}
			if (sceneTicks == 16) {
				playAnim(EV_VANISH);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.FOX_TELEPORT, SoundSource.NEUTRAL, 0.8F, 1.3F);
			}
			if (sceneTicks >= 25) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.4, getZ(), 14, 0.2, 0.3, 0.2, 0.01);
				level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 0.3, getZ(), 18, 0.4, 0.3, 0.4, 0.02);
				discard();
			}
		}
	}

	/** Чи помітив: зайшов до хати, підійшов на кілька кроків чи дивиться впритул. Крізь вікно здалеку — ні: можна підгледіти. */
	private boolean notices(Player p) {
		if (p.isSpectator())
			return false;
		double d = p.distanceTo(this);
		boolean inside = sceneBox != null && sceneBox.inflatedBy(0).isInside(p.blockPosition());
		boolean sees = hasLineOfSight(p);
		if (inside && d < 7)
			return true;
		if (d < (p.isCrouching() ? 2.5 : 4.5) && sees)
			return true;
		// гравець довго й близько дивиться у вікно — відчуває погляд
		Vec3 look = p.getViewVector(1);
		Vec3 to = position().add(0, 0.5, 0).subtract(p.getEyePosition()).normalize();
		return d < 6 && sees && look.dot(to) > 0.97 && random.nextInt(40) == 0;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("QuestStage", getQuestStage());
		tag.putInt("PrankCooldown", prankCooldown);
		tag.putLong("LastGiftDay", lastGiftDay);
		tag.putBoolean("InitialCleanDone", !initialCleanPending);
		tag.putBoolean("HoldingBroom", isHoldingBroom());
		tag.putInt("BroomFrom", broomFrom);
		tag.putInt("BroomWear", broomWear);
		if (broomFromPos != null) {
			tag.putLong("BroomFromPos", broomFromPos.asLong());
			tag.putInt("BroomFromWall", broomFromWall.get3DDataValue());
		}
		tag.putInt("PlantTimer", plantTimer);
		tag.put("Identity", getIdentity().save());
		tag.putBoolean("LikeRevealed", isLikeRevealed());
		tag.putInt("Affection", getAffection());
		tag.putLong("LastTreatDay", lastTreatDay);
		tag.putLong("LastDailyDay", lastDailyDay);
		if (owner != null)
			tag.putUUID("Owner", owner);
		if (homePos != null) {
			tag.putInt("HomeX", homePos.getX());
			tag.putInt("HomeY", homePos.getY());
			tag.putInt("HomeZ", homePos.getZ());
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("QuestStage"))
			setQuestStage(tag.getInt("QuestStage"));
		else
			setQuestStage((int) getPersistentData().getDouble("quest_stage")); // старі збереження
		prankCooldown = tag.getInt("PrankCooldown");
		if (tag.contains("LastGiftDay"))
			lastGiftDay = tag.getLong("LastGiftDay");
		initialCleanPending = !tag.getBoolean("InitialCleanDone");
		this.entityData.set(DATA_BROOM, tag.getBoolean("HoldingBroom"));
		broomFrom = tag.getInt("BroomFrom");
		broomWear = tag.getInt("BroomWear");
		if (tag.contains("BroomFromPos")) {
			broomFromPos = BlockPos.of(tag.getLong("BroomFromPos"));
			broomFromWall = Direction.from3DDataValue(tag.getInt("BroomFromWall"));
		}
		if (tag.contains("PlantTimer"))
			plantTimer = tag.getInt("PlantTimer");
		if (tag.contains("Identity"))
			setIdentity(DomovykIdentity.load(tag.getCompound("Identity")));
		setLookFlag(LOOK_REVEALED, tag.getBoolean("LikeRevealed"));
		setAffection(tag.getInt("Affection"));
		if (tag.contains("LastTreatDay"))
			lastTreatDay = tag.getLong("LastTreatDay");
		if (tag.contains("LastDailyDay"))
			lastDailyDay = tag.getLong("LastDailyDay");
		if (tag.hasUUID("Owner"))
			owner = tag.getUUID("Owner");
		// бій не зберігається: після перезаходу дід знову звичайного зросту
		DomovykBoss.resetAttributes(this);
		if (tag.contains("HomeX"))
			setHome(new BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ")));
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource ds) {
		return SoundEvents.FOX_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.FOX_DEATH;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return getQuestStage() == STAGE_APPEASED ? null : SoundEvents.FOX_SNIFF;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	public static void init() {
		// Домовик не з'являється сам — лише через обряд з пригощенням.
		SpawnPlacements.register(MythologyOlenchikModEntities.DOMOVYK.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (entityType, world, reason, pos, random) -> false);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 16);
	}
}
