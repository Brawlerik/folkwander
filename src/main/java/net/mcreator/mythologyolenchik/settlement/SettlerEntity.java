package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.Mth;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.InstrumentItem;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.home.HomeContent;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.List;
import java.util.EnumSet;

/**
 * Житель селища. Живе за розкладом, як справжні люди: зранку порається по хазяйству, вдень працює за ремеслом
 * (з обідом удома), увечері — на майдані чи в шинку, вночі спить у ліжку або на печі. У святий день — служба.
 * У дощ сидить удома, вночі від нечисті тікає до хати. Торгує, пліткує, просить про допомогу.
 */
public class SettlerEntity extends PathfinderMob implements Merchant {
	public static final int FACE_VARIANTS = 8;
	private static final EntityDataAccessor<Integer> DATA_CORPSE = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_CULTURE = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_PROF = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_FEMALE = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_CHILD = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_EMOTION = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_ELDER = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_TRAVEL = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);

	public static final int IDLE = 0, WORK = 1, SIT = 2, SLEEP = 3, PRAY = 4, TALK = 5, DANCE = 6, FEAR = 7, CHORES = 8, SING = 9, GREET = 10, EAT = 11, PLAY = 12, BUILD = 13, CHOP = 14, MOW = 15,
			CARRY = 16, SPIN = 17, MILK = 18, FISH = 19, BAKE = 20, MUSIC = 21, LEARN = 22, DRINK = 23, DRUNK = 24, SICK = 25, WATER = 26, SWEEP = 27, WASH = 28, SELL = 29,
			GIVE = 30, MOURN = 31, DIG = 32, FEED = 33, ARGUE = 34, SEEDS = 35, BEAR = 36, STOOP = 37, LAY = 38, CLIMB = 39,
			WINDOW = 40, EMBROIDER = 41, COOK = 42, DRAW = 43, PLOUGH = 44, LEAD = 45, YOKE = 46, LOAD = 47, PULL = 48, THRESH = 49, WINNOW = 50, SHEAR_FLOCK = 51, STEAM_BATH = 52;
	/** Скільки тіків триває нахил (підйом чи опускання тіла) — щоб клієнт плавно вів анімацію. */
	private static final EntityDataAccessor<Integer> DATA_STOOP = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	/** Репліка над головою ("" — мовчить). */
	private static final EntityDataAccessor<String> DATA_SPEECH = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.STRING);
	/** Жест поверх будь-якої дії: номер (5 біт) і лічильник, щоб той самий жест можна було повторити. */
	private static final EntityDataAccessor<Integer> DATA_GESTURE = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	/** Стан: 1 — напідпитку (хитається), 2 — хворий (кашляє, ледве ходить). */
	public static final int TIPSY = 1, ILL = 2, GHOST = 4, FIERY = 8, TOWN = 16;
	/** За руку: (id того, кого тримає) << 1 | бік (1 — права рука); −1 — руки вільні. */
	private static final EntityDataAccessor<Integer> DATA_HAND = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);

	void setHand(int v) {
		if (entityData.get(DATA_HAND) != v)
			entityData.set(DATA_HAND, v);
	}

	/** −1 — не тримає; інакше (id << 1 | бік). */
	public int handHold() {
		return entityData.get(DATA_HAND);
	}

	private int settlementId = -1, home = -1, bedSlot;
	/** Чумак: не житель, а гість, що приїхав з возом; campDay — коли приїхав. */
	private boolean wanderer;
	private long campDay = -1;
	@Nullable
	private BlockPos exitPos;
	@Nullable
	private UUID cart;
	@Nullable
	private Player trader;
	@Nullable
	private MerchantOffers offers;
	private int talkTicks, greetTicks, fearTicks;
	/** Загублена дитина стоїть тут, поки її не знайдуть. */
	@Nullable
	private BlockPos lost;
	@Nullable
	private UUID lastGreeted;
	private long lastGreetTime;

	public SettlerEntity(EntityType<? extends SettlerEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		setPathfindingMalus(BlockPathTypes.WATER, 8F);
		setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 16F);
		setCanPickUpLoot(false);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_CULTURE, 0);
		entityData.define(DATA_PROF, 0);
		entityData.define(DATA_ACT, 0);
		entityData.define(DATA_STOOP, 0);
		entityData.define(DATA_FEMALE, false);
		entityData.define(DATA_CHILD, false);
		entityData.define(DATA_VARIANT, 0);
		entityData.define(DATA_CORPSE, 0);
		entityData.define(DATA_EMOTION, 0);
		entityData.define(DATA_ELDER, false);
		entityData.define(DATA_TRAVEL, 0);
		entityData.define(DATA_STATE, 0);
		entityData.define(DATA_SPEECH, "");
		entityData.define(DATA_GESTURE, 0);
		entityData.define(DATA_HAND, -1);
	}

	public boolean tipsy() {
		return (entityData.get(DATA_STATE) & TIPSY) != 0;
	}

	/** Міщанин: живе в місті в мурах — вбраний по-міському (скіни city_*), а не в сільське. */
	public boolean town() {
		return (entityData.get(DATA_STATE) & TOWN) != 0;
	}

	/** Неупокоєна душа (Ghosts): напівпрозора, пливе крізь стіни, не б'ється й не вмирає. */
	public boolean ghost() {
		return (entityData.get(DATA_STATE) & GHOST) != 0;
	}

	public boolean ill() {
		return (entityData.get(DATA_STATE) & ILL) != 0;
	}

	/** Перелесник у подобі покійного чоловіка: світиться зсередини, не б'ється, сидить біля печі. */
	public boolean fiery() {
		return (entityData.get(DATA_STATE) & FIERY) != 0;
	}

	void setState(int bit, boolean on) {
		int v = entityData.get(DATA_STATE), n = on ? v | bit : v & ~bit;
		if (n != v)
			entityData.set(DATA_STATE, n);
	}

	private long lastSay = -1000;

	/** Сказати вголос (не частіше, ніж раз на 7 с): репліка над головою. */
	public void say(String text) {
		if (!(level() instanceof ServerLevel sl) || sl.getGameTime() - lastSay < 140)
			return;
		lastSay = sl.getGameTime();
		speak(text);
	}

	/** Сказати саме цьому гравцеві: у чат (щоб лишилось) і над головою. */
	public void sayTo(@Nullable UUID player, String text) {
		if (player != null && level() instanceof ServerLevel sl && sl.getPlayerByUUID(player) instanceof ServerPlayer sp && sp.distanceToSqr(this) < 48 * 48) {
			sp.displayClientMessage(Component.literal("§6" + personName() + "§f: «" + text + "»"), false);
			speak(text);
		}
	}

	/** Скільки тіків на літеру мовлення (≈15 літер на секунду) — рот рухається в такт. */
	public static final float TICKS_PER_CHAR = 1.3F;
	/** Коли репліка зникне (час світу; сервер). */
	private long speechEnd;
	/** Коли почалась репліка (тіки клієнта). */
	private int speechSince;

	/** Репліка над головою: стільки, скільки її вимовляти, і ще трохи, щоб дочитати. */
	public void speak(String text) {
		if (level().isClientSide)
			return;
		String t = text.replaceAll("§.", "").trim();
		if (t.length() > 220)
			t = t.substring(0, 217) + "...";
		entityData.set(DATA_SPEECH, t);
		speechEnd = level().getGameTime() + (long) (t.length() * TICKS_PER_CHAR) + 50 + t.length() / 2;
	}

	public String speech() {
		return entityData.get(DATA_SPEECH);
	}

	/** Скільки тіків минуло від початку репліки (клієнт). */
	public float speechAge(float age) {
		return age - speechSince;
	}

	/** Скільки тіків триває поточна дія (клієнт; age — tickCount + partial). */
	public float actAge(float age) {
		return age - actSince;
	}

	/** Наскільки відкритий рот зараз (0..1); −1 — не говорить. Голосні — відкритий, м/б/п — стулений. */
	public float mouthAt(float age) {
		float talk = net.mcreator.mythologyolenchik.talk.Talk.mouth(this, age - tickCount);
		if (talk >= 0)
			return talk; // говорить із гравцем субтитрами
		String s = speech();
		if (s.isEmpty())
			return -1;
		float i = speechAge(age) / TICKS_PER_CHAR;
		if (i < 0 || i >= s.length())
			return -1;
		int k = (int) i;
		float a = sound(s.charAt(k)), b = k + 1 < s.length() ? sound(s.charAt(k + 1)) : 0;
		return a + (b - a) * (i - k);
	}

	/** Округлість рота (о, у, ю) зараз. */
	public float mouthRound(float age) {
		String s = speech();
		int k = (int) (speechAge(age) / TICKS_PER_CHAR);
		return k >= 0 && k < s.length() && "оуюoуu".indexOf(Character.toLowerCase(s.charAt(k))) >= 0 ? 1 : 0;
	}

	private static float sound(char ch) {
		ch = Character.toLowerCase(ch);
		if ("аеєиіїоуюяaeiouy".indexOf(ch) >= 0)
			return "оуюou".indexOf(ch) >= 0 ? 0.7F : 1F;
		if ("мбпвфmbpvf".indexOf(ch) >= 0)
			return 0.05F;
		return Character.isLetter(ch) ? 0.3F : 0;
	}

	// ------------------------------------------------------------------ жести, вдача, плітки

	/** Жести (поверх будь-якої дії, руками й головою). */
	public static final int G_NONE = 0, G_NOD = 1, G_HAT = 2, G_WAVE = 3, G_SHRUG = 4, G_LAUGH = 5, G_POINT = 6, G_SCRATCH = 7, G_HEART = 8, G_CROSS = 9, G_FIST = 10,
			G_DISMISS = 11, G_SLAP = 12, G_STRETCH = 13, G_LOOK = 14, G_SHIFT = 15, G_GASP = 16, G_WHISPER = 17,
			G_HUG = 18, G_KNOCK = 19, G_SHOVE = 20, G_SCOLD = 21, G_COUNT = 22, G_TAG = 23;
	/** Тривалість жесту, тіки. */
	public static final int[] GESTURE_LEN = {0, 22, 28, 40, 28, 38, 32, 42, 36, 44, 32, 24, 30, 52, 56, 70, 32, 40, 50, 30, 22, 44, 70, 16};
	private int gestureSince = -100000;
	private int gestureStartServer = -100000;

	/** Показати жест (сервер). */
	public void gesture(int g) {
		if (level().isClientSide || g <= 0)
			return;
		// не обривати жест на півдорозі (рука стрибнула б): новий — лише коли попередній уже майже скінчився
		int cur = gestureId();
		if (cur > 0 && cur < GESTURE_LEN.length && tickCount < gestureStartServer + GESTURE_LEN[cur] - 8 && tickCount >= gestureStartServer)
			return;
		gestureStartServer = tickCount;
		int seq = (entityData.get(DATA_GESTURE) >>> 5) + 1;
		entityData.set(DATA_GESTURE, g | (seq & 0xFFFFF) << 5);
	}

	public int gestureId() {
		return entityData.get(DATA_GESTURE) & 31;
	}

	/** Скільки тіків триває жест (клієнт). */
	public float gestureAge(float age) {
		return age - gestureSince;
	}

	/** Вдача — стала, з UUID: балакучість, веселість (0..1). */
	public float chatty() {
		float c = (getUUID().getLeastSignificantBits() >>> 8 & 255) / 255F;
		int t = Folk.traits(getUUID());
		if ((t & (Folk.SOCIABLE | Folk.GOSSIP)) != 0)
			c = 0.55F + c * 0.45F;
		if ((t & (Folk.RESERVED | Folk.LONER)) != 0)
			c *= 0.45F;
		return c;
	}

	public float cheer() {
		return (getUUID().getLeastSignificantBits() >>> 16 & 255) / 255F;
	}

	/** Що житель знає (бачив сам чи чув). */
	final List<Gossip.News> news = new java.util.ArrayList<>();
	/** З ким уже віталися сьогодні (UUID → день). */
	private final java.util.Map<UUID, Long> greetedDay = new java.util.HashMap<>();
	/** Настрій останньої почутої новини (для відповіді), −1 — нічого. */
	private int heardMood = -1;
	/** Відкладене: жест і/або репліка за якийсь час (відповідь на привітання, реакція слухача). */
	private int laterGesture;
	@Nullable
	private String laterLine;
	private long laterAt;
	/** На кого дивитися (співрозмовник) і до коли. */
	private int lookAtId = -1;
	private long lookUntil;

	void later(int ticks, int gesture, @Nullable String line) {
		laterAt = level().getGameTime() + ticks;
		laterGesture = gesture;
		laterLine = line;
	}

	void lookAtFor(Entity e, int ticks) {
		lookAtId = e.getId();
		lookUntil = level().getGameTime() + ticks;
	}

	private void tickSocial(ServerLevel sl) {
		long now = sl.getGameTime();
		tickChat(sl, now);
		faceChat(sl);
		if (laterAt > 0 && now >= laterAt) {
			laterAt = 0;
			if (laterGesture != 0)
				gesture(laterGesture);
			if (laterLine != null && speech().isEmpty())
				speak(laterLine);
			laterLine = null;
			laterGesture = 0;
		}
		if (lookAtId >= 0) {
			if (now > lookUntil || getPose() == Pose.SLEEPING)
				lookAtId = -1;
			else if (sl.getEntity(lookAtId) instanceof LivingEntity le)
				getLookControl().setLookAt(le.getX(), le.getEyeY(), le.getZ(), 40F, 40F);
		}
		if (tickCount % 20 == 13)
			passingGreet(sl);
		if (tickCount % 20 == 17)
			curious(sl, now);
	}

	/** Коли востаннє дивувалися нічному перехожому (день). */
	private long nightWonder = -1;

	/**
	 * Хто сидить, стоїть на ґанку чи визирає у вікно — проводить поглядом перехожих; пізно ввечері подивується, хто ж це
	 * вештається поночі.
	 */
	private void curious(ServerLevel sl, long now) {
		int a = activity();
		if (lookAtId >= 0 || chatting() || getPose() == Pose.SLEEPING || ghost() || corpse()
				|| !(a == IDLE || a == WINDOW || a == SIT || a == EMBROIDER || a == SEEDS || a == TALK) || !getNavigation().isDone())
			return;
		LivingEntity best = null;
		double bd = 12 * 12;
		for (LivingEntity o : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12, 3, 12),
				x -> x != this && (x instanceof Player || x instanceof SettlerEntity) && x.getDeltaMovement().horizontalDistanceSqr() > 0.002)) {
			double d = o.distanceToSqr(this);
			if (d < bd && hasLineOfSight(o)) {
				bd = d;
				best = o;
			}
		}
		if (best == null || random.nextInt(3) == 0)
			return;
		lookAtFor(best, 40 + random.nextInt(50));
		int h = Village.hour(sl);
		long day = sl.getDayTime() / 24000;
		if ((h >= 21 || h < 5) && best instanceof Player && nightWonder != day && speech().isEmpty() && !child()) {
			nightWonder = day;
			say(random.nextBoolean() ? "Хто це там вештається поночі?" : "Ой, хто там? А, то ти... Не спиться?");
		}
	}

	/** Жест до репліки: з того, що каже. */
	private int gestureFor(String line) {
		String l = line.toLowerCase();
		if (l.contains("ха-ха") || l.contains("насміш") || l.contains("сміх"))
			return random.nextBoolean() ? G_LAUGH : G_SLAP;
		if (l.contains("господи") || l.contains("боже") || l.contains("свят"))
			return culture() == Culture.TATAR ? G_HEART : G_CROSS;
		if (l.contains("бреше") || l.contains("то й що"))
			return G_DISMISS;
		if (l.contains("правд") || l.contains("еге") || l.contains("та й "))
			return G_NOD;
		if (l.contains("ціни") || l.contains("курей") || l.contains("наврочив") || l.contains("образився"))
			return G_FIST;
		if (l.contains("натомився") || l.contains("на ногах"))
			return G_STRETCH;
		if (l.contains("тин") || l.contains("руки ніяк"))
			return G_SCRATCH;
		if (l.contains("?"))
			return G_SHRUG;
		if (l.contains("онде") || l.contains("он там") || l.contains("гляньте") || l.contains("дивись"))
			return G_POINT;
		if (l.contains("!"))
			return random.nextInt(3) == 0 ? G_NOD : G_NONE;
		return G_NONE;
	}

	// ------------------------------------------------------------------ корчма: корчмар обслуговує тих, хто сів

	/** Гість: по що прийшов (EAT/DRINK), коли востаннє чекав, коли сів, коли обслужили, хто з корчмарів уже йде до нього. */
	private int waitAct;
	private long waitSeen, sitSince, servedAt = -1;
	private int claimedBy = -1;
	/** Корчмар: кого обслуговує (id), етап (1 — іде спитати, 2 — до стійки, 3 — несе), що несе, мітка часу етапу. */
	private int serveId = -1, serveStage;
	private Item serveItem = Items.AIR;
	private long serveT, serveStart, serveNext;

	/** Гість чекає на страву чи напій (EAT/DRINK); 0 — не чекає. */
	int waiting(long now) {
		return waitSeen >= now - 20 && servedAt < sitSince ? waitAct : 0;
	}

	private static final String[][] ORDER_FOOD = {{"Борщу миску, та з пампушками.", "beetroot_soup"}, {"Печені з хлібом, бо {голодний/голодна} як вовк.", "cooked_porkchop"},
			{"Пирога б якого, {k}.", "pumpkin_pie"}, {"Юшки грибної, гарячої.", "mushroom_stew"}, {"Хліба окраєць — та й годі.", "bread"}};
	private static final String[][] ORDER_FOOD_TATAR = {{"Шурпи гарячої, {k}.", "mushroom_stew"}, {"Баранини смаженої.", "cooked_mutton"}, {"Коржів із медом.", "bread"}};
	private static final String[][] ORDER_DRINK = {{"Медовухи кухоль!", "honey_bottle"}, {"Узвару холодного, {k}.", "potion"}, {"Квасу, бо в горлі пересохло.", "potion"},
			{"Наливки вишневої чарочку.", "honey_bottle"}};
	private static final String[][] ORDER_DRINK_TATAR = {{"Бузи кухоль, {k}.", "honey_bottle"}, {"Кави, коли є.", "potion"}};

	/** Що замовляє гість: репліка й предмет. */
	private String[] order(int act, SettlerEntity keeper) {
		boolean tatar = culture() == Culture.TATAR;
		String[][] from = act == EAT ? tatar ? ORDER_FOOD_TATAR : ORDER_FOOD : tatar ? ORDER_DRINK_TATAR : ORDER_DRINK;
		String[] o = from[random.nextInt(from.length)];
		return new String[] {SmallTalk.sex(o[0].replace("{k}", kTo(keeper)), female()), o[1]};
	}

	private void handBack(@Nullable Plan plan) {
		setItemSlot(EquipmentSlot.MAINHAND, plan == null || plan.hand == Items.AIR ? ItemStack.EMPTY : new ItemStack(plan.hand));
	}

	private void serveReset(@Nullable SettlerEntity g, @Nullable Plan plan) {
		if (g != null && g.claimedBy == getId())
			g.claimedBy = -1;
		if (serveStage >= 2)
			handBack(plan);
		serveId = -1;
		serveStage = 0;
		serveT = 0;
	}

	/** Підійти до гостя (без телепортів); true — уже поруч. */
	private boolean reach(Entity g) {
		if (distanceToSqr(g) < 5.5) {
			getNavigation().stop();
			getLookControl().setLookAt(g, 30F, 30F);
			return true;
		}
		act(IDLE);
		if (tickCount % 20 == 0 || getNavigation().isDone())
			getNavigation().moveTo(g.getX(), g.getY(), g.getZ(), 0.7);
		return false;
	}

	/**
	 * Корчмар: гість сів — підійти, спитати, чого бажає (той відповідає), піти до стійки, набрати й принести; гість дякує
	 * і береться їсти. Коли ніхто з гравців не бачить — не обслуговує (гості тоді беруть собі самі). true — зайнятий цим.
	 */
	private boolean serveTick(@Nullable Plan plan) {
		if (!(level() instanceof ServerLevel l) || profession() != Profession.INNKEEPER || plan == null || plan.act != WORK || isPassenger() || child()) {
			if (serveStage != 0)
				serveReset(null, plan);
			return false;
		}
		long now = l.getGameTime();
		SettlerEntity g = serveId >= 0 && l.getEntity(serveId) instanceof SettlerEntity x && x.isAlive() && x.waiting(now) != 0 ? x : null;
		if (serveStage != 0 && (g == null || now - serveStart > 1400)) {
			// гість пішов чи до нього так і не дійти — облишити
			serveReset(g, plan);
			serveNext = now + 200;
			return false;
		}
		if (serveStage == 0) {
			if (now < serveNext)
				return false;
			serveNext = now + 60;
			if (l.getNearestPlayer(this, 40) == null)
				return false;
			double bd = Double.MAX_VALUE;
			for (SettlerEntity x : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(18, 4, 18), x -> x != this && x.waiting(now) != 0 && (x.claimedBy < 0 || x.claimedBy == getId()))) {
				double d = x.distanceToSqr(this);
				if (d < bd) {
					bd = d;
					g = x;
				}
			}
			if (g == null)
				return false;
			serveId = g.getId();
			g.claimedBy = getId();
			serveStage = 1;
			serveT = 0;
			serveStart = now;
		}
		switch (serveStage) {
			case 1 -> {
				if (serveT == 0) {
					if (!reach(g))
						return true;
					String ask = new String[] {"Чого бажаєте, {k}?", "Що подати, {k}?", "Чим пригостити, {k}?"}[random.nextInt(3)].replace("{k}", kTo(g));
					String[] o = g.order(g.waiting(now), this);
					String ok = new String[] {"Зараз буде!", "Мить — і на столі.", "Добре, несу."}[random.nextInt(3)];
					speak(ask);
					gesture(G_NOD);
					lookAtFor(g, 300);
					g.lookAtFor(this, 300);
					int t1 = talkTicks(ask), t2 = talkTicks(o[0]);
					g.later(t1, G_NONE, o[0]);
					later(t1 + t2, G_NOD, ok);
					serveItem = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(o[1]));
					if (serveItem == null)
						serveItem = Items.BREAD;
					serveT = now + t1 + t2 + talkTicks(ok);
				} else {
					getNavigation().stop();
					getLookControl().setLookAt(g, 30F, 30F);
					if (now >= serveT) {
						serveStage = 2;
						serveT = 0;
					}
				}
			}
			case 2 -> {
				BlockPos c = plan.pos;
				double d2 = distanceToSqr(c.getX() + 0.5, getY(), c.getZ() + 0.5);
				if (serveT == 0) {
					if (d2 > 2.5) {
						act(IDLE);
						if (tickCount % 20 == 0 || getNavigation().isDone())
							getNavigation().moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0.7);
						return true;
					}
					getNavigation().stop();
					act(WORK);
					swing(InteractionHand.MAIN_HAND);
					boolean drink = serveItem == Items.HONEY_BOTTLE || serveItem == Items.POTION;
					playSound(drink ? SoundEvents.BOTTLE_FILL : SoundEvents.ARMOR_EQUIP_LEATHER, 0.5F, 1F);
					setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
					serveT = now + 50;
				} else if (now >= serveT) {
					setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(serveItem));
					serveStage = 3;
					serveT = 0;
				}
			}
			case 3 -> {
				if (!reach(g))
					return true;
				g.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(serveItem));
				g.servedAt = now;
				g.claimedBy = -1;
				String give = new String[] {"Прошу, смачного!", "На здоров'я, {k}!", "Тримайте — ще гаряче."}[random.nextInt(3)].replace("{k}", kTo(g));
				speak(give);
				swing(InteractionHand.MAIN_HAND);
				g.later(talkTicks(give), G_NOD, new String[] {"Дякую, {k}!", "Ото добре!", "Спасибі, дай Боже здоров'я."}[g.random.nextInt(3)].replace("{k}", g.kTo(this)));
				serveReset(null, plan);
				handBack(plan);
				serveNext = now + 160;
			}
			default -> serveReset(g, plan);
		}
		return true;
	}

	/**
	 * Гість у корчмі (сів по страву чи чарку): поки корчмар не приніс — сидить з порожніми руками й чекає. Як корчмаря
	 * нема чи ніхто не бачить — бере собі сам (з тим, з чим прийшов). true — чекає.
	 */
	private boolean awaitService(Plan p) {
		if (!(p.act == EAT || p.act == DRINK) || !p.sit || !isPassenger() || !(level() instanceof ServerLevel l))
			return false;
		long now = l.getGameTime();
		if (servedAt >= sitSince)
			return false;
		boolean keeper = !l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(18, 4, 18), x -> x != this && x.profession() == Profession.INNKEEPER && !x.isPassenger() && !x.child()).isEmpty();
		if (keeper && (claimedBy >= 0 || l.getNearestPlayer(this, 40) != null || now - sitSince < 200)) {
			waitAct = p.act;
			waitSeen = now;
			act(SIT);
			if (!getMainHandItem().isEmpty())
				setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			return true;
		}
		servedAt = now;
		claimedBy = -1;
		handBack(p);
		return false;
	}

	/** Співрозмовник (id) — пара тримається разом, поки обоє балакають; хто починає тему — той, у кого id менший. */
	private int chatId = -1;
	/** Коли той, хто починає, заведе нову тему. */
	private long chatNext;
	/** Своя черга: що сказати, коли, і що на це скаже співрозмовник (якщо є). */
	@Nullable
	private String chatLine, chatThen;
	private long chatAt;
	private int chatGesture;

	/** Скільки тіків триває репліка вголос, з короткою паузою, щоб інший устиг дочитати. */
	static int talkTicks(String line) {
		return (int) (line.length() * TICKS_PER_CHAR) + 18 + line.length() / 4;
	}

	/** Чи зараз у розмові з кимось (тоді дивиться лише на нього). */
	boolean chatting() {
		return chatId >= 0 && activity() == TALK;
	}

	@Nullable
	private SettlerEntity chatPartner(ServerLevel sl) {
		if (chatId >= 0 && sl.getEntity(chatId) instanceof SettlerEntity o && o.isAlive() && o.activity() == TALK && !o.ghost() && o.distanceToSqr(this) < 30
				&& (o.chatId == getId() || o.chatId < 0)) {
			o.chatId = getId();
			return o;
		}
		chatId = -1;
		SettlerEntity best = null;
		double bd = 20;
		Settlement st = settlement();
		for (SettlerEntity o : sl.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(4), x -> x != this && x.activity() == TALK && !x.ghost() && !x.child()
				&& (x.chatId < 0 || x.chatId == getId()))) {
			double d = o.distanceToSqr(this);
			// з ким приязніше — до того й обернеться; з ворогом не балакає зовсім
			if (st != null && o.settlement() == st && st.resident(o.getUUID()) != null && st.resident(getUUID()) != null) {
				if (st.folk.enemies(st, getUUID(), o.getUUID()))
					continue;
				d -= st.folk.like(st, getUUID(), o.getUUID()) / 12.0;
				if (Meets.together(st, sl.getDayTime(), this, o))
					d -= 12;
			}
			if (d < bd) {
				bd = d;
				best = o;
			}
		}
		if (best != null) {
			chatId = best.getId();
			best.chatId = getId();
		}
		return best;
	}

	String kTo(SettlerEntity o) {
		return !culture().ukrainian ? o.female() ? "сусідко" : "сусіде" : o.female() ? "кумо" : "куме";
	}

	/** Поставити в чергу свою репліку (відповідь), а за нею — що докине співрозмовник. */
	private void queueLine(String line, int gesture, long at, @Nullable String then) {
		chatLine = line;
		chatGesture = gesture;
		chatAt = at;
		chatThen = then;
	}

	/**
	 * Двоє розмовляють по черзі: один заводить тему, другий відповідає саме на неї, коли той договорить, часом перший ще
	 * докине слово. Тоді пауза — і нова тема. Лише коли поруч є гравець (нема кому слухати — то й мовчать).
	 */
	private void smallTalk() {
		if (activity() != TALK || ghost() || child() || !(level() instanceof ServerLevel sl)) {
			chatId = -1;
			chatLine = null;
			return;
		}
		SettlerEntity partner = chatPartner(sl);
		if (partner == null || getId() > partner.getId() || sl.getNearestPlayer(this, 16) == null)
			return;
		long now = sl.getGameTime();
		if (now < chatNext || chatLine != null || partner.chatLine != null || speechEnd - 40 > now || partner.speechEnd - 40 > now)
			return;
		// балакучі заводять теми частіше, мовчуни — рідше
		if (random.nextFloat() > 0.4F + 0.6F * chatty()) {
			chatNext = now + 40;
			return;
		}
		String line, reply, closer = null;
		int g, rg;
		Gossip.News n = random.nextFloat() < (Folk.has(this, Folk.GOSSIP) ? 0.7F : 0.4F) ? Gossip.share(this, partner, settlement(), now, random) : null;
		if (n != null) {
			Settlement st = settlement();
			if (st != null && st.resident(partner.getUUID()) != null)
				st.folk.hearsay(st, partner.getUUID(), getUUID(), n.topic(), Village.day(sl));
			line = Gossip.tell(n, kTo(partner), female(), random);
			Gossip.learn(partner, new Gossip.News(n.topic(), n.text(), n.time(), n.mood(), true));
			reply = Gossip.react(n.mood(), partner.kTo(this), random);
			rg = Gossip.reactGesture(n.mood(), partner.culture(), random);
			g = G_WHISPER;
			// слухач реагує обличчям і руками, ще поки мовець договорює
			partner.later((int) (line.length() * TICKS_PER_CHAR * 0.8F), rg, null);
			rg = G_NONE;
		} else {
			SmallTalk.Lines ls = SmallTalk.pick(SmallTalk.context(this, sl, settlement()), random, kTo(partner), partner.kTo(this), female(), partner.female());
			line = ls.opener();
			reply = ls.reply();
			closer = ls.closer();
			g = gestureFor(line);
			rg = partner.gestureFor(reply);
			if (random.nextInt(3) == 0)
				partner.later((int) (line.length() * TICKS_PER_CHAR * 0.6F), G_NOD, null);
		}
		lookAtFor(partner, 400);
		partner.lookAtFor(this, 400);
		speak(line);
		gesture(g);
		partner.queueLine(reply, rg, now + talkTicks(line), closer);
		chatNext = now + talkTicks(line) + talkTicks(reply) + 400; // нова тема — коли ця скінчиться (це — запас, якщо розмову перервуть)
	}

	/** Черга розмови: сказати своє, коли настав час; тоді — черга співрозмовника або пауза до нової теми. */
	private void tickChat(ServerLevel sl, long now) {
		if (chatLine == null || now < chatAt)
			return;
		SettlerEntity partner = chatId >= 0 && sl.getEntity(chatId) instanceof SettlerEntity o && o.isAlive() && o.distanceToSqr(this) < 36 ? o : null;
		String line = chatLine, then = chatThen;
		int g = chatGesture;
		chatLine = chatThen = null;
		if (partner == null || activity() != TALK) {
			chatId = -1;
			return;
		}
		lookAtFor(partner, 300);
		speak(line);
		if (g == G_NONE)
			g = gestureFor(line);
		gesture(g);
		long end = now + talkTicks(line);
		SettlerEntity lead = getId() < partner.getId() ? this : partner;
		if (then != null) {
			partner.queueLine(then, G_NONE, end, null);
			lead.chatNext = end + talkTicks(then) + 400;
		} else
			lead.chatNext = end + 60 + random.nextInt(160); // розмова на цю тему скінчилась — трохи помовчать
	}

	/** Стоячи — повернутися до співрозмовника всім тілом, не крутитися; сидячи — лише голову (тіло тримає лава). */
	private void faceChat(ServerLevel sl) {
		if (!chatting() || !(sl.getEntity(chatId) instanceof SettlerEntity o))
			return;
		getLookControl().setLookAt(o.getX(), o.getEyeY(), o.getZ(), 30F, 30F);
		if (isPassenger() || !getNavigation().isDone())
			return;
		float want = (float) (Mth.atan2(o.getZ() - getZ(), o.getX() - getX()) * Mth.RAD_TO_DEG) - 90F;
		float d = Mth.wrapDegrees(want - getYRot());
		if (Math.abs(d) < 3)
			return;
		float yr = getYRot() + Mth.clamp(d, -10F, 10F);
		setYRot(yr);
		yBodyRot = yr;
	}

	/** Перехожі вітаються між собою (раз на день кожна пара): шапку доторкнути чи кивнути — і той відповідає. */
	private void passingGreet(ServerLevel sl) {
		if (ghost() || corpse() || isSleeping() || getPose() == Pose.SLEEPING || !speech().isEmpty() || Bandits.isBandit(this) || isPassenger() || activity() == TALK
				|| sl.getNearestPlayer(this, 20) == null || random.nextInt(3) == 0)
			return;
		long day = sl.getDayTime() / 24000;
		for (SettlerEntity o : sl.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(3.5), x -> x != this && !x.ghost() && !x.corpse() && x.getPose() != Pose.SLEEPING
				&& x.speech().isEmpty() && !Bandits.isBandit(x) && !x.isPassenger())) {
			if (greetedDay.getOrDefault(o.getUUID(), -1L) == day || !hasLineOfSight(o))
				continue;
			if (greetedDay.size() > 48)
				greetedDay.clear();
			greetedDay.put(o.getUUID(), day);
			o.greetedDay.put(getUUID(), day);
			if (Meets.encounter(this, o, sl))
				return;
			lookAtFor(o, 50);
			o.lookAtFor(this, 50);
			long t = sl.getDayTime() % 24000;
			String hello, back;
			if (culture() == Culture.TATAR) {
				hello = "Селям алейкум!";
				back = o.culture() == Culture.TATAR ? "Алейкум селям!" : "І вам добридень!";
			} else {
				String when = t < 1500 || t > 23000 ? "Доброго ранку" : t < 11500 ? "Добридень" : "Добрий вечір";
				String to = o.elder() && !elder() ? (o.female() ? ", бабусю" : ", діду") : o.child() ? "" : !culture().ukrainian ? "" : o.female() ? ", кумо" : ", куме";
				hello = child() ? when + "!" : random.nextInt(4) == 0 && culture().ukrainian ? "Слава Ісусу Христу!" : when + to + "!";
				back = hello.startsWith("Слава") ? "Навіки слава!" : o.child() ? "Здрастуйте!" : random.nextBoolean() ? "І вам " + (t < 11500 ? "добридень" : "добрий вечір") + "!" : "Доброго здоров'я!";
			}
			gesture(child() ? G_WAVE : !female() && !elder() ? G_HAT : G_NOD);
			speak(hello);
			o.later(24, o.child() ? G_WAVE : !o.female() && !o.elder() && random.nextBoolean() ? G_HAT : G_NOD, back);
			return;
		}
	}

	@Nullable
	Resident resident() {
		Settlement s = settlement();
		if (s == null)
			return null;
		for (Resident r : s.residents)
			if (r.uuid.equals(getUUID()))
				return r;
		return null;
	}

	/** Сценка, в якій житель зараз (гостинець, сварка, музика). */
	@Nullable
	private Scenes.Scene scene;
	private long sceneDone = -1;

	@Override
	protected PathNavigation createNavigation(Level level) {
		GroundPathNavigation n = new GroundPathNavigation(this, level) {
			@Override
			protected net.minecraft.world.level.pathfinder.PathFinder createPathFinder(int max) {
				nodeEvaluator = new AltarAwareNodes();
				nodeEvaluator.setCanPassDoors(true);
				return new net.minecraft.world.level.pathfinder.PathFinder(nodeEvaluator, max);
			}
		};
		n.setCanOpenDoors(true);
		n.setCanPassDoors(true);
		n.setCanFloat(true);
		return n;
	}

	/**
	 * Престол — не сходинка: на верхню півплиту під хрестом і свічками, на сам хрест і на свічки не стають і через них
	 * не ходять (раніше хрест без зіткнення робив престол «підлогою», і жителі вилазили на нього).
	 */
	static boolean altar(net.minecraft.world.level.BlockGetter l, BlockPos q) {
		BlockState at = l.getBlockState(q), below = l.getBlockState(q.below());
		if (at.is(net.mcreator.mythologyolenchik.decor.DecorBlocks.ZOLOTYI_KHREST) || at.getBlock() instanceof net.minecraft.world.level.block.CandleBlock)
			return true;
		return below.is(Blocks.QUARTZ_SLAB) && below.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.TOP;
	}

	/** Звичайний пошук шляху, лише престол для нього — стіна. */
	static final class AltarAwareNodes extends net.minecraft.world.level.pathfinder.WalkNodeEvaluator {
		@Override
		public BlockPathTypes getBlockPathType(net.minecraft.world.level.BlockGetter l, int x, int y, int z, net.minecraft.world.entity.Mob mob) {
			BlockPos q = new BlockPos(x, y, z);
			BlockState at = l.getBlockState(q);
			if (altar(l, q) || at.is(Blocks.COMPOSTER) || Stalls.blocksPassage(l, q, at))
				return BlockPathTypes.BLOCKED;
			// зачинена хвіртка — як двері: житель відчинить, пройде й зачинить за собою
			if (at.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock && !at.getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN))
				return BlockPathTypes.WALKABLE_DOOR;
			return super.getBlockPathType(l, x, y, z, mob);
		}
	}

	/** Переселитися в іншу хату (молода — до чоловіка). */
	void moveHome(int home, int bedSlot) {
		this.home = home;
		this.bedSlot = bedSlot;
		replanNow();
	}

	void setup(Settlement s, int home, Profession p, boolean female, boolean child, String name, int variant, int bedSlot) {
		this.settlementId = s.id;
		this.home = home;
		this.bedSlot = bedSlot;
		entityData.set(DATA_CULTURE, s.culture.ordinal());
		entityData.set(DATA_PROF, p.ordinal());
		entityData.set(DATA_FEMALE, female);
		entityData.set(DATA_CHILD, child);
		entityData.set(DATA_VARIANT, variant);
		setState(TOWN, s.city());
		setCustomName(Component.literal(name));
		refreshDimensions();
	}

	void setupWanderer(Settlement target, BlockPos exit, long day, @Nullable UUID cart, String name, Culture c) {
		this.settlementId = target.id;
		this.wanderer = true;
		this.exitPos = exit;
		this.campDay = day;
		this.cart = cart;
		entityData.set(DATA_CULTURE, c.ordinal());
		entityData.set(DATA_PROF, Profession.CHUMAK.ordinal());
		entityData.set(DATA_FEMALE, false);
		entityData.set(DATA_VARIANT, random.nextInt(FACE_VARIANTS));
		setCustomName(Component.literal(name));
	}

	/** Мандрівник-музика чи циган-коваль: приходить сам, без воза. */
	void setupWanderer(Settlement target, BlockPos exit, long day, String name, Culture c, Profession prof, boolean old) {
		setupWanderer(target, exit, day, null, name, c);
		setState(TOWN, false);
		entityData.set(DATA_PROF, prof.ordinal());
		setElder(old);
	}

	// ------------------------------------------------------------------ яйце виклику

	@Override
	public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor w, net.minecraft.world.DifficultyInstance diff,
			net.minecraft.world.entity.MobSpawnType reason, @Nullable net.minecraft.world.entity.SpawnGroupData data, @Nullable CompoundTag tag) {
		net.minecraft.world.entity.SpawnGroupData out = super.finalizeSpawn(w, diff, reason, data, tag);
		if (reason == net.minecraft.world.entity.MobSpawnType.SPAWN_EGG && getCustomName() == null)
			eggSetup(w.getLevel());
		return out;
	}

	/** З яйця: заїжджий чоловік чи жінка з цих країв — з ім'ям, ремеслом, лицем і вбранням місцевої культури (до села не приписаний). */
	private void eggSetup(ServerLevel l) {
		Culture c = Culture.forBiome(l.getBiome(blockPosition()));
		if (c == null)
			c = Culture.NADDNIPRO;
		boolean fem = this instanceof FortuneTellerEntity || random.nextBoolean();
		Profession[] ps = {Profession.FARMER, Profession.WEAVER, Profession.SHEPHERD, Profession.MILLER, Profession.SMITH, Profession.HERBALIST};
		Profession p = this instanceof FortuneTellerEntity ? Profession.HERBALIST : this instanceof FairHostEntity ? Profession.GYPSY : ps[random.nextInt(ps.length)];
		entityData.set(DATA_CULTURE, c.ordinal());
		entityData.set(DATA_PROF, p.ordinal());
		entityData.set(DATA_FEMALE, fem);
		entityData.set(DATA_VARIANT, random.nextInt(FACE_VARIANTS));
		setElder(random.nextInt(6) == 0);
		setCustomName(Component.literal(PeopleNames.full(c, PeopleNames.first(c, fem, random), PeopleNames.family(c, random), fem)));
		setPersistenceRequired();
		refreshDimensions();
	}

	// ------------------------------------------------------------------ доступ

	void setupTraveler(Settlement target,Culture origin,Profession profession,boolean female,String name,int style) {
		setup(target,-1,profession,female,false,name,random.nextInt(FACE_VARIANTS),0);
		entityData.set(DATA_CULTURE,origin.ordinal());
		wanderer=true;exitPos=null;campDay=Village.day(level());setTravelLook(style);setState(TOWN,false);
	}
	public int travelLook() { return entityData.get(DATA_TRAVEL); }
	void setFace(int v) { entityData.set(DATA_VARIANT, v); }
	/** Клієнтська «лялька» для чужих рендерів (лісовик у людській подобі малюється як звичайний селянин): лише вигляд, без поведінки й без тіку. */
	public void puppet(Culture c, Profession p, boolean female, boolean elder, int variant, int travel, int activity, boolean ghost) {
		entityData.set(DATA_CULTURE, c.ordinal());
		entityData.set(DATA_PROF, p.ordinal());
		entityData.set(DATA_FEMALE, female);
		entityData.set(DATA_ELDER, elder);
		entityData.set(DATA_VARIANT, variant);
		entityData.set(DATA_TRAVEL, travel);
		if (entityData.get(DATA_ACT) != activity)
			entityData.set(DATA_ACT, activity);
		setState(GHOST, ghost);
	}
	/** Душа покійного: та сама людина з лиця, але не житель (до селища не прив'язана — Ghosts веде її сам). */
	void setupGhost(Settlement s, Culture c, Profession p, boolean female, boolean child, boolean old, int variant, String name) {
		setup(s, -1, p, female, child, name, variant, 0);
		entityData.set(DATA_CULTURE, c.ordinal());
		setElder(old);
		settlementId = -1;
		wanderer = true;
		exitPos = null;
		keepGhost();
		act(MOURN);
	}
	void setupFiery(Settlement s, String name, int variant) {
		setup(s, -1, Profession.FARMER, false, false, name, variant, 0);
		entityData.set(DATA_CULTURE, s.culture.ordinal());
		settlementId = -1;
		wanderer = true;
		exitPos = null;
		setState(FIERY, true);
		setNoAi(true);
		setInvulnerable(true);
		setSilent(true);
		act(TALK);
	}
	void keepGhost() {
		setState(GHOST, true);
		noPhysics = true;
		setNoGravity(true);
		setNoAi(true);
		setInvulnerable(true);
		setSilent(true);
	}
	void setTravelLook(int look) { entityData.set(DATA_TRAVEL,look); }
	void travelActivity(int activity) { act(activity); }
	boolean travelPaused() { return trader!=null||talkTicks>0; }
	void replanTravel() { if(schedule!=null)schedule.replanSoon(); }
	/** Налякати: ховається в хату, поки не мине (розбійники під селом). */
	void scare(int ticks) { if(fearTicks<=0)replanTravel(); fearTicks=Math.max(fearTicks,ticks); }
	void travelDestination(Settlement village) { leaveSpot();settlementId=village.id;exitPos=null; }
	void adoptHome(Settlement village,int house,int slot) {
		settlementId=village.id;home=house;bedSlot=slot;wanderer=false;exitPos=null;campDay=-1;
		replanTravel();
	}

	public Culture culture() {
		return Culture.values()[Math.floorMod(entityData.get(DATA_CULTURE), Culture.values().length)];
	}

	public Profession profession() {
		return Profession.values()[Math.floorMod(entityData.get(DATA_PROF), Profession.values().length)];
	}

	public int activity() {
		return entityData.get(DATA_ACT);
	}

	public void poseForJournal(int activity, boolean ghost) {
		if (level().isClientSide) {
			entityData.set(DATA_ACT, activity);
			setState(GHOST, ghost);
		}
	}

	public boolean female() {
		return entityData.get(DATA_FEMALE);
	}

	public boolean child() {
		return entityData.get(DATA_CHILD);
	}

	public int variant() {
		return entityData.get(DATA_VARIANT);
	}

	/** Дід чи баба: сиве волосся, ціпок, ходить повільніше й згорблено. */
	public boolean elder() {
		return entityData.get(DATA_ELDER);
	}

	public void setElder(boolean e) {
		entityData.set(DATA_ELDER, e);
	}

	/** Поточна емоція (Emotions.JOY / ANGER / CRY) або 0. */
	public int emotion() {
		return entityData.get(DATA_EMOTION);
	}

	private int emotionTicks;

	public void feel(int emotion, int ticks) {
		if (child() && emotion == Emotions.ANGER)
			emotion = Emotions.CRY;
		entityData.set(DATA_EMOTION, emotion);
		emotionTicks = ticks;
	}

	public boolean isWanderer() {
		return wanderer;
	}

	public int settlementId() {
		return settlementId;
	}

	public int homeIndex() {
		return home;
	}

	@Nullable
	public UUID cartId() {
		return cart;
	}

	void setCart(@Nullable UUID c) {
		cart = c;
	}

	/** Чумак бере попутника: тепер він їде до dest (ночує там і назавтра рушає далі). */
	void hitchTo(Settlement dest, Settlement from, long day) {
		getPersistentData().putInt("MOFrom", from.id + 1);
		settlementId = dest.id;
		campDay = day;
		chumakLeaving = false;
		ServerLevel l = (ServerLevel) level();
		arriveHour = Village.hour(l);
		Settlement nx = Caravans.nextStop(SettlementData.get(l), dest, from.id);
		double b = nx != null ? Math.atan2(nx.center.getZ() - dest.center.getZ(), nx.center.getX() - dest.center.getX()) : random.nextDouble() * Math.PI * 2;
		BlockPos e = dest.square().offset((int) (Math.cos(b) * (dest.radius + 6)), 0, (int) (Math.sin(b) * (dest.radius + 6)));
		exitPos = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, e);
	}

	@Nullable
	private ScheduleGoal schedule;

	/** Куди житель зараз прямує за розкладом (для воза, яким правує чумак). */
	@Nullable
	public BlockPos travelTarget() {
		return schedule == null || schedule.plan == null ? null : schedule.plan.pos;
	}

	/** Вільне місце поруч (дві клітинки повітря, під ногами твердо), де ще ніхто не стоїть / не сидить. */
	@Nullable
	BlockPos freeSpotNear(BlockPos c, int r) {
		for (int k = 1; k <= r; k++)
			for (int dx = -k; dx <= k; dx++)
				for (int dz = -k; dz <= k; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != k)
						continue;
					for (int dy = 0; dy <= 1; dy++) {
						BlockPos q = c.offset(dx, dy, dz);
						if (walkable(level(), q) && !altar(level(), q) && level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty()
														&& (level().getBlockState(q.below()).isSolid() || !level().getBlockState(q).getCollisionShape(level(), q).isEmpty()) && occupant(q) == null)
							return q;
					}
				}
		return null;
	}

	/**
	 * Чи можна стати в цю клітинку: порожня або лише тонкий настил під ногами (килим, рядно, шар снігу). Раніше килим
	 * вважався «зайнятим блоком» — житель у дверях не бачив вільного місця на доріжці й тупцяв туди-назад.
	 */
	static boolean walkable(net.minecraft.world.level.BlockGetter l, BlockPos q) {
		BlockState st = l.getBlockState(q);
		net.minecraft.world.phys.shapes.VoxelShape sh = st.getCollisionShape(l, q);
		return sh.isEmpty() || sh.max(net.minecraft.core.Direction.Axis.Y) <= 0.2 && !(st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
				&& !(st.getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock);
	}

	/** Хто вже займає це місце (сидить, спить чи стоїть на ньому). */
	@Nullable
	Entity occupant(BlockPos q) {
		net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(q).inflate(0.15, 0.9, 0.15);
		for (Entity e : level().getEntities(this, box))
			if (e instanceof SeatEntity && e.isVehicle() || e instanceof SettlerEntity && e != this)
				return e;
		return null;
	}

	public String personName() {
		return hasCustomName() ? getCustomName().getString() : "Житель";
	}

	public String title() {
		if(PostStations.isKeeper(this))return "Доглядач поштової станції";
		if(CityWatch.isGuard(this))return CityWatch.title(this);
		if(Fairs.isFairgoer(this))return Fairs.title(this);
		if(Kibitky.isMember(this))return Kibitky.title(this);
		if(Ships.isCrew(this))return Ships.title(this);
		if(ghost())return "Неупокоєна душа";
		if(Bandits.isBandit(this))return Bandits.role(this)==Bandits.OTAMAN?"Отаман розбійницької ватаги":"Розбійник";
		if(Bandits.role(this)==Bandits.MESSENGER)return "Листоноша";
		if(travelLook()!=0)return female()?"Подорожня":"Подорожній";
		return profession().title(culture(), female());
	}

	void act(int a) {
		if (stoop > 0)
			a = lowering ? LAY : STOOP;
		else if (getFirstPassenger() instanceof SettlerEntity c && c.corpse())
			a = BEAR;
		if (entityData.get(DATA_ACT) != a)
			entityData.set(DATA_ACT, a);
	}

	@Nullable
	Settlement settlement() {
		if (!(level() instanceof ServerLevel sl) || settlementId < 0)
			return null;
		return SettlementData.get(sl).byId(settlementId);
	}

	@Override
	public float getScale() {
		return child() ? 0.6F : 1.0F;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DATA_CHILD.equals(key))
			refreshDimensions();
		if (DATA_ACT.equals(key))
			actSince = tickCount;
		if (DATA_SPEECH.equals(key))
			speechSince = tickCount;
		if (DATA_GESTURE.equals(key))
			gestureSince = tickCount < 3 ? -100000 : tickCount;
		if (DATA_POSE.equals(key)) {
			boolean lying = getPose() == Pose.SLEEPING;
			if (lying != poseLying) {
				poseLying = lying;
				// щойно з'явився вже лежачи — без «лягання»
				poseSince = tickCount < 3 ? -100000 : tickCount;
			}
		}
	}

	private boolean poseLying;
	private int poseSince = -100000;
	/** Де й як лежав (клієнт, для того, щоб так само встати): місце, бік ліжка, поворот. */
	public double lieX, lieY, lieZ;
	@Nullable
	public Direction lieDir;
	public float lieYaw;

	/** 0 — стоїть, 1 — лежить, між — лягає (п'яний — довше, похитуючись) чи встає. */
	public float lieAmount(float partial) {
		boolean lying = getPose() == Pose.SLEEPING;
		if (corpse())
			return lying ? 1 : 0;
		float t = tickCount + partial - poseSince;
		if (lying)
			return Mth.clamp(t / (activity() == DRUNK ? 46F : 32F), 0, 1);
		return 1 - Mth.clamp(t / 30F, 0, 1);
	}

	/** Коли (за тіками клієнта) почалась поточна дія — для анімацій, що йдуть у часі. */
	private int actSince;

	/** Поступ нахилу 0..1: підйом тіла (STOOP) чи опускання (LAY). */
	public float stoopProgress(float partial) {
		int m = entityData.get(DATA_STOOP);
		return m <= 0 ? 1 : Mth.clamp((tickCount - actSince + partial) / m, 0, 1);
	}

	@Override
	public boolean isPushable() {
		return !ghost() && super.isPushable();
	}

	@Override
	protected void pushEntities() {
		if (!ghost())
			super.pushEntities();
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	/** Править возом чи конем — дивиться на дорогу. */
	boolean drives() {
		return getVehicle() instanceof CartEntity || getVehicle() instanceof PostHorseEntity;
	}

	@Override
	public double getMyRidingOffset() {
		return getVehicle() instanceof net.minecraft.world.entity.animal.horse.AbstractHorse ? -0.35 : 0.0;
	}

	// ------------------------------------------------------------------ цілі

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new Goal() { // торгує або розмовляє — стоїть і дивиться на гостя
			{
				setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
			}

			@Override
			public boolean canUse() {
				return trader != null || talkTicks > 0 && !workTalk;
			}

			@Override
			public void start() {
				getNavigation().stop();
			}

			@Override
			public void tick() {
				Player p = trader != null ? trader : level().getNearestPlayer(SettlerEntity.this, 6);
				if (p != null)
					getLookControl().setLookAt(p, 30F, 30F);
			}
		});
		goalSelector.addGoal(3, schedule = new ScheduleGoal());
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F, 0.04F) {
			@Override
			public boolean canUse() {
				return awake() && !drives() && !chatting() && !workTalk && !focused() && super.canUse();
			}
		});
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, SettlerEntity.class, 5.0F, 0.03F) {
			@Override
			public boolean canUse() {
				return awake() && !drives() && !chatting() && !workTalk && !focused() && super.canUse();
			}
		});
		goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
			@Override
			public boolean canUse() {
				return awake() && !drives() && !chatting() && !workTalk && !focused() && super.canUse();
			}
		});
	}

	/** Зайнятий ділом на місці (робота, віконце, піч, прядка) — не роззирається довкола й не крутить головою на перехожих. */
	private boolean focused() {
		int a = activity();
		return (a == WORK || a == WINDOW || a == COOK || a == SPIN || a == EMBROIDER) && schedule != null && schedule.arrived && !schedule.gaveUp;
	}

	private boolean awake() {
		return !isSleeping() && getPose() != Pose.SLEEPING && activity() != PRAY;
	}

	/** Що робити зараз і де. */
	record Plan(BlockPos pos, int act, float speed, Item hand, boolean sit, boolean sleep) {
	}

	/** Переглянути план за мить (почалась чи змінилась спільна справа). */
	void replanNow() {
		if (schedule != null)
			schedule.replanSoon();
	}

	@Nullable
	Plan currentPlan() {
		return schedule == null ? null : schedule.current();
	}

	private int seed() {
		return getUUID().hashCode();
	}

	@Nullable
	private Plan plan() {
		scene = null;
		Plan p = CityEvents.adjust(this, WitchHunt.adjust(this, VillageEvents.adjust(this, Omens.adjust(this, planBase()))));
		if (p == null)
			return null;
		if (town() && (!level().getFluidState(p.pos).isEmpty() || !level().getFluidState(p.pos.below()).isEmpty())) {
			BlockPos dry = freeSpotNear(p.pos, 7);
			return dry == null ? null : new Plan(dry, IDLE, p.speed, Items.AIR, false, false);
		}
		// що в руках — те й робить: віник — мете, зерно — годує курей
		if (p.act == CHORES && p.hand == HomeContent.broom)
			p = new Plan(p.pos, SWEEP, p.speed, p.hand, p.sit, p.sleep);
		else if (p.act == CHORES && (p.hand == Items.WHEAT || p.hand == Items.WHEAT_SEEDS) && !child())
			p = new Plan(p.pos, FEED, p.speed, Items.WHEAT_SEEDS, p.sit, p.sleep);
		// баби на лавці лузають насіння
		if (elder() && female() && p.sit && p.act == TALK && (seed() & 1) == 0)
			p = new Plan(p.pos, SEEDS, p.speed, Items.PUMPKIN_SEEDS, true, false);
		// дід іде з ціпком (його малює CaneLayer, коли рука порожня) — палицю в руку не даємо, бо тоді рука стирчить уперед
		if (tipsy() || ill())
			p = new Plan(p.pos, p.act, p.speed * 0.7F, p.hand, p.sit, p.sleep);
		if (p.sit) {
			BlockPos seat = seatFor(p.pos);
			if (seat == null) {
				// сісти ніде (самі столи або все зайнято) — стоїть поруч, на стіл не лізе
				BlockPos free = freeSpotNear(p.pos, 2);
				p = new Plan(free != null ? free : p.pos, p.act == SIT ? IDLE : p.act, p.speed, p.hand, false, p.sleep);
			} else if (!seat.equals(p.pos))
				p = new Plan(seat, p.act, p.speed, p.hand, true, p.sleep);
		}
		return p;
	}

	/** Чи на цьому блоці сидять: сходинка, нижня плита, лава мода; над ним — вільно. */
	private boolean seatBlock(BlockPos q) {
		BlockState st = level().getBlockState(q);
		net.minecraft.world.level.block.Block b = st.getBlock();
		boolean ok = b instanceof StairBlock && st.getValue(StairBlock.HALF) == net.minecraft.world.level.block.state.properties.Half.BOTTOM
				|| b instanceof SlabBlock && st.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM
				|| b instanceof net.mcreator.mythologyolenchik.decor.DecorBlock db && db.seatHeight() >= 0;
		return ok && level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty();
	}

	/** Хтось інший тут сидить (своє сидіння — не рахується). */
	private boolean takenByOther(BlockPos q) {
		Entity o = occupant(q);
		return o != null && !(o instanceof SeatEntity && o.hasPassenger(this));
	}

	/**
	 * Де саме сісти біля цілі: сама ціль, коли це сидіння й вільне; земля — коли ціль надворі на землі; інакше — найближча
	 * вільна лава чи сходинка (стіл, скриня — не сидіння). Порядок сталий, щоб не пересідати щоразу.
	 */
	@Nullable
	private BlockPos seatFor(BlockPos t) {
		if (seatBlock(t) && !takenByOther(t))
			return t;
		BlockState st = level().getBlockState(t);
		if (st.getCollisionShape(level(), t).isEmpty() && level().getBlockState(t.below()).isSolid() && !takenByOther(t)
				&& level().getBlockState(t.above()).getCollisionShape(level(), t.above()).isEmpty())
			return t; // на землю (біля вогню, на траві)
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (int dy = -1; dy <= 1; dy++)
			for (int dx = -3; dx <= 3; dx++)
				for (int dz = -3; dz <= 3; dz++) {
					BlockPos q = t.offset(dx, dy, dz);
					if (!seatBlock(q) || takenByOther(q))
						continue;
					double d = dx * dx + dz * dz + dy * dy * 2 + (q.asLong() & 7) * 0.001;
					if (d < bd) {
						bd = d;
						best = q.immutable();
					}
				}
		return best;
	}

	/** Своє місце зайняте (хтось ліг) — до цього часу туди не йдемо, а дрімаємо сидячи. */
	private BlockPos blockedSleep;
	private long blockedUntil;

	/**
	 * Нічний план: своє спальне місце (ліжко, піч, лава — див. Sleep). Нема місця або воно зайняте — дрімає сидячи на
	 * лаві чи ослоні в хаті; на підлогу й у стіни ніхто не лягає.
	 */
	private Plan sleepPlan(Settlement s, ServerLevel l, Culture c, int act, float speed) {
		BlockPos sp = Sleep.spot(l, s, this);
		if (sp != null && !(sp.equals(blockedSleep) && l.getGameTime() < blockedUntil))
			return new Plan(sp, act, speed, Items.AIR, false, true);
		BlockPos anchor = Village.lodging(s, home, c, bedSlot);
		BlockPos seat = seatNear(anchor, 5);
		if (seat != null)
			return new Plan(seat, SIT, speed, Items.AIR, true, false);
		BlockPos stand = freeSpotNear(anchor, 3);
		return new Plan(stand != null ? stand : anchor, IDLE, speed, Items.AIR, false, false);
	}

	/** Справжнє сидіння поруч (лава, сходинка, плита) — не підлога. */
	@Nullable
	private BlockPos seatNear(BlockPos t, int r) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (int dy = -1; dy <= 1; dy++)
			for (int dx = -r; dx <= r; dx++)
				for (int dz = -r; dz <= r; dz++) {
					BlockPos q = t.offset(dx, dy, dz);
					if (!seatBlock(q) || takenByOther(q))
						continue;
					double d = dx * dx + dz * dz + dy * dy * 2 + (q.asLong() & 7) * 0.001;
					if (d < bd) {
						bd = d;
						best = q.immutable();
					}
				}
		return best;
	}

	@Nullable
	private Plan planBase() {
		if (lost != null) {
			if (tickCount % 100 == 0)
				feel(Emotions.CRY, 120);
			return new Plan(lost, IDLE, 0.6F, Items.SWEET_BERRIES, false, false);
		}
		Settlement s = settlement();
		if (s == null)
			return null;
		setState(TOWN, !wanderer && s.city());
		setPathfindingMalus(net.minecraft.world.level.pathfinder.BlockPathTypes.WATER, s.city() ? -1F : 8F);
		ServerLevel l = (ServerLevel) level();
		int h = Village.hour(l);
		int seed = seed();
		Profession prof = profession();
		Culture c = s.culture;
		if(Travelers.isTraveler(this))return Travelers.visitPlan(this,s,l);
		if (prof == Profession.HOSTLER && getPersistentData().hasUUID("MOTrip")) {
			Plan tp = tripPlan(l);
			if (tp != null)
				return tp;
		}
		if (!wanderer) {
			Resident gone = resident();
			if (gone != null && gone.dead) {
				double a = (seed & 0xff) / 255.0 * Math.PI * 2;
				return new Plan(s.square().offset((int) (Math.cos(a) * (s.radius + 10)), 0, (int) (Math.sin(a) * (s.radius + 10))), IDLE, 0.8F, Items.CHEST, false, false);
			}
		}
		Plan vigil = ViyStory.plan(l, s, this);
		if (vigil != null)
			return vigil;
		BlockPos grave = Mystery.suspectNight(s, getUUID(), l);
		if (grave != null)
			return new Plan(grave, IDLE, 0.7F, Items.AIR, false, false);
		if (wanderer)
			return s.inn() ? innGuestPlan(s, l, h) : prof == Profession.CHUMAK ? chumakPlan(s, l, h) : minstrelPlan(s, l, h, prof);
		Building hb = s.building(home);
		if (hb == null)
			return new Plan(s.square(), IDLE, 0.8F, Items.AIR, false, false);
		BlockPos inside = Village.inside(hb, c);
		Building th = Village.table(s, home, bedSlot);
		BlockPos table = th == null ? inside : Village.inside(th, c);
		boolean night = h >= 21 || h < 5;
		// тіло: прибігти до загиблого, віднести додому, на похорон — понести на цвинтар
		Plan cp = corpsePlan(s, l, h);
		if (cp != null)
			return cp;
		// страх: нечисть поруч уночі, або поранили
		double fearR = getPose() == Pose.SLEEPING || onStove ? 4 : 8;
		if (fearTicks > 0 || night && !level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(fearR), m -> m instanceof Enemy && m.isAlive() && hasLineOfSight(m)).isEmpty())
			return new Plan(inside, FEAR, 1.35F, Items.AIR, false, false);
		// похорон
		Plan fun = funeralPlan(s, l, h, seed);
		if (fun != null)
			return fun;
		// жалоба: ні роботи, ні торгу, ні шинку, ні гулянь — родина плаче, сусіди приходять попрощатися, по похороні — поминки
		Plan mo = mourningPlan(s, l, h, inside, seed);
		if (mo != null)
			return mo;
		Plan cv = chumakVisitPlan(s, l, h, seed);
		if (cv != null)
			return cv;
		// свято
		Plan fest = festivalPlan(s, l, h, hb, inside, seed);
		if (fest != null)
			return fest;
		// весілля, ярмарок
		Plan com = communityPlan(s, l, h, hb, inside, seed);
		if (com != null)
			return com;
		long today = Village.day(l);
		// хворий лежить у ліжку
		Resident me = resident();
		setState(ILL, me != null && me.sick >= 0);
		if (me != null && me.sick >= 0)
			return sleepPlan(s, l, c, SICK, 0.5F);
		// вранці хміль виходить
		if (h >= 6 && h < 17)
			setState(TIPSY, false);
		// хто перебрав у шинку — спить під тином аж до ранку
		if (tipsy() && Scenes.sleepsOut(l, getUUID()) && (h >= 21 || h < 5)) {
			BlockPos ds = Village.drunkSpot(s, seed);
			if (ds != null)
				return new Plan(l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ds), DRUNK, 0.6F, Items.AIR, false, true);
		}
		// сон
		if (h >= 22 || h < 5 || elder() && h < 6) {
			return sleepPlan(s, l, c, SLEEP, 0.8F);
		}
		// гроза: боязкі й забобонні ховаються в кут і хрестяться
		Plan storm = Leisure.storm(this, l, inside);
		if (storm != null)
			return storm;
		// спільні справи з громади: гостини, прогулянки, сварки, могили, ігри (а поруч бійка — роззявою чи розбороняти)
		Plan meet = Meets.plan(this, s, l, h);
		if (meet != null)
			return meet;
		boolean rain = level().isRaining() && !child();
		boolean holy = Village.isHoly(l, c);
		// служба у святий день
		int shrine = s.find(BuildingType.SHRINE);
		if (holy && h >= 7 && h < 10 && shrine >= 0) {
			Building sb = s.buildings.get(shrine);
			if (prof == Profession.PRIEST)
				return new Plan(Village.priest(sb, c), TALK, 0.85F, prof.tool(c), false, false);
			return new Plan(Village.congregation(sb, c, seed), PRAY, 0.85F, Items.AIR, false, false);
		}
		boolean winter = Village.winter(l);
		boolean school = !holy && Village.weekday(l) < 5 && h >= 8 && h < 11;
		// школа: діти вчаться, дяк навчає
		if (school && child())
			return new Plan(Village.school(s, seed), LEARN, 0.9F, Items.WRITABLE_BOOK, true, false);
		if (school && prof == Profession.TEACHER)
			return new Plan(Village.schoolTeacher(s), TALK, 0.85F, Items.BOOK, false, false);
		// гуцульська трембіта на світанку
		if (h == 6 && c == Culture.HUTSUL && prof == Profession.SHEPHERD)
			return new Plan(Village.pasture(s, seed), MUSIC, 0.85F, DecorBlocks.TREMBITA, false, false);
		// сценки з сусідами: гостинець, сварка, вечірня музика
		if (!child() && !holy) {
			Scenes.Scene sc = Scenes.mine(l, s, getUUID(), h);
			if (sc != null && !(sc.kind() == Scenes.MUSIC && rain)) {
				scene = sc;
				boolean a = getUUID().equals(sc.a());
				switch (sc.kind()) {
					case Scenes.GIVE -> {
						if (a)
							return new Plan(sc.pos().offset(1, 0, 0), sceneDone == today * 100 + h ? TALK : GIVE, 0.8F, sceneDone == today * 100 + h ? Items.AIR : sc.item(), false, false);
						return new Plan(sc.pos(), TALK, 0.8F, Items.AIR, false, false);
					}
					case Scenes.ARGUE -> {
						return new Plan(a ? sc.pos() : sc.pos().offset(2, 0, 0), ARGUE, 0.9F, Items.AIR, false, false);
					}
					case Scenes.MUSIC -> {
						return new Plan(sc.pos(), MUSIC, 0.85F, sc.item(), false, false);
					}
					default -> {
					}
				}
			}
		}
		// знахарка обходить хворих
		if (prof == Profession.HERBALIST && h >= 9 && h < 16 && h != 12) {
			for (Resident x : s.residents)
				if (!x.dead && x.sick >= 0 && !x.uuid.equals(getUUID())) {
					Building sb = s.building(x.home);
					if (sb != null)
						return new Plan(Village.inside(sb, c), WORK, 0.85F, HomeContent.herbBundle, false, false);
				}
		}
		// за яткою на майдані
		if (!child() && !wanderer) {
			int st = Scenes.myStall(l, s, getUUID());
			if (st >= 0 && Scenes.stallOpen(l, s, st, h)) {
				BlockPos[] sp = Village.stall(s, st);
				if (sp != null)
					return new Plan(sp[0], SELL, 0.85F, Scenes.goods(prof, seed + (int) today), false, false);
			}
			// по покупки: у торговий день — багато хто, у звичайний — дехто
			boolean market = Scenes.marketDay(l);
			int k = Scenes.rollFor(getUUID(), today, 6);
			int buyHour = market ? 8 + Scenes.rollFor(getUUID(), today, 7) % 5 : 9 + Scenes.rollFor(getUUID(), today, 7) % 3;
			if (h == buyHour && k < (market ? 50 : 15) && prof != Profession.PRIEST && prof != Profession.INNKEEPER) {
				int which = Scenes.rollFor(getUUID(), today, 8) % 4;
				for (int j = 0; j < 4; j++) {
					int sti = (which + j) % 4;
					BlockPos[] sp = Village.stall(s, sti);
					if (sp != null && Scenes.stallOpen(l, s, sti, h) && Scenes.vendor(l, s, sti) != null)
						return new Plan(sp[1].offset((seed & 1) == 0 ? 0 : (sti & 1) == 0 ? -1 : 1, 0, 0), TALK, 0.85F, Items.AIR, false, false);
				}
			}
			// город полити надвечір
			if (h == 16 && hb.garden() && !rain && !winter && (female() || prof == Profession.FARMER) && Scenes.rollFor(getUUID(), today, 12) < 60)
				return bucketFull() ? new Plan(Village.garden(hb), WATER, 0.8F, Items.WATER_BUCKET, false, false)
						: new Plan(wellSpot(s), CARRY, 0.85F, Items.BUCKET, false, false);
			// понеділок — прання біля криниці
			if (!s.city() && Village.weekday(l) == 1 && (h == 9 || h == 10) && female() && !rain && !winter && Scenes.rollFor(getUUID(), today, 13) < 55) {
				int[][] at = {{-2, 1}, {2, -1}, {1, 2}, {-1, -2}};
				int[] o = at[Math.floorMod(seed, 4)];
				return new Plan(s.square().offset(o[0], 0, o[1]), WASH, 0.8F, Items.WHITE_WOOL, false, false);
			}
		}
		// місто: покупці, черга до пекаря, криниця, суд, рада, лазня, книгозбірня, пошта
		if (!s.city() && !holy) {
			Plan rural = RuralDecor.laundryPlan(l, this, hb, h);
			if (rural == null)
				rural = RuralOutskirts.plan(l, s, this, hb, h);
			if (rural == null)
				rural = RuralFarm.plan(l, s, this, h);
			if (rural == null)
				rural = RuralServices.plan(l, s, this, hb, h);
			if (rural != null)
				return rural;
		}
		Plan cityDay = CityLife.day(this, s, l, hb, prof, today, h, seed, holy, rain, winter);
		if (cityDay != null)
			return cityDay;
		// старі: сидять на призьбі й на майдані, розповідають бувальщини
		if (elder() && h >= 6 && h < 17 && h != 12)
			return Leisure.elder(this, s, l, hb, inside, today, h, seed);
		if (h == 5) {
			int k = Math.floorMod(seed, 3);
			int barn = s.find(BuildingType.BARN);
			if (female() && k == 0 && barn >= 0)
				return new Plan(Village.inside(s.buildings.get(barn), c), MILK, 0.8F, Items.BUCKET, false, false);
			if (female() && k == 1 && c != Culture.TATAR) {
				// по воду: до криниці з порожнім відром, а набрала — додому з повним
				if (bucketFull())
					return new Plan(inside, CARRY, 0.8F, Items.WATER_BUCKET, false, false);
				return new Plan(s.city() ? s.square().relative(Direction.NORTH, 7) : wellSpot(s), CARRY, 0.8F, Items.BUCKET, false, false);
			}
			boolean chop = winter && !female();
			return new Plan(hb.garden() && seed % 2 == 0 ? Village.yard(hb) : inside, chop ? CHOP : CHORES, 0.8F, chop ? Items.IRON_AXE : HomeContent.broom, false, false);
		}
		if (h == 11 && female() && prof == Profession.FARMER && seed % 2 == 0 && !holy)
			return new Plan(inside, BAKE, 0.8F, Items.BREAD, false, false);
		if (h == 12 || h == 13 && seed % 3 == 0)
			return new Plan(table, EAT, 0.85F, Items.BREAD, false, false);
		if (h < 17 && !holy) {
			if (rain && prof.workplace() == BuildingType.HOUSE)
				return new Plan(inside, prof == Profession.WEAVER ? WORK : CHORES, 0.85F, prof == Profession.WEAVER ? Items.STRING : HomeContent.broom, false, false);
			if (child()) {
				if (Math.floorMod(seed, 3) == 0 && !winter)
					return new Plan(hb.garden() ? Village.garden(hb) : Village.yard(hb), CHORES, 0.9F, Items.WHEAT_SEEDS, false, false);
				if ((seed & 1) == 0) {
					SettlerEntity mate = null;
					double best = 256;
					for (SettlerEntity o : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(16), o -> o != this && o.child() && o.activity() == PLAY)) {
						double d = o.distanceToSqr(this);
						if (d < best) {
							best = d;
							mate = o;
						}
					}
					if (mate != null)
						return new Plan(mate.blockPosition(), PLAY, 1.15F, winter ? Items.SNOWBALL : Items.AIR, false, false);
				}
				return new Plan(Village.squareSpot(s, seed + (int) (l.getGameTime() / 300)), PLAY, 1.0F, winter ? Items.SNOWBALL : Items.AIR, false, false);
			}
			if (prof == Profession.FARMER && winter)
				return new Plan(Village.yard(hb), CHOP, 0.85F, Items.IRON_AXE, false, false);

			if (prof == Profession.WEAVER && female())
				return new Plan(hb.type() == BuildingType.TOWNHOUSE ? workPos(s, hb, prof, seed) : inside, SPIN, 0.85F, Items.STRING, false, false);
			if (prof == Profession.FISHER)
				return new Plan(Village.work(s, hb, prof, seed), winter ? CHORES : FISH, 0.85F, winter ? Items.STRING : Items.FISHING_ROD, false, false);
			// ледачий часом «на хвилинку» присяде на лавку посеред роботи
			Plan slack = Leisure.heat(this, s, l, hb, today, h);
			if (slack == null)
				slack = Leisure.slack(this, s, l, hb, inside, today, h);
			if (slack != null)
				return slack;
			if (s.building >= 0 && (prof == Profession.FARMER || prof == Profession.SMITH) && seed % 2 == 0 && Growth.site(s) != null)
				return new Plan(Growth.site(s), BUILD, 0.9F, Items.IRON_AXE, false, false);
			BlockPos work = workPos(s, hb, prof, seed);
			if (prof == Profession.FARMER && !nearCrops(l, work))
				return new Plan(Village.yard(hb), CHORES, .8F, HomeContent.broom, false, false);
			return new Plan(work, WORK, 0.85F, prof == Profession.POTTER ? Items.AIR : prof.tool(c), false, false);
		}
		if (holy && h < 17) {
			// святковий день: відпочинок
			if (h < 13)
				return Leisure.indoorRest(this, s, l, hb, inside, today, h);
			return new Plan(Village.squareSeat(s, seed), TALK, 0.8F, Items.AIR, seed % 3 == 0, false);
		}
		if (h == 17)
			return new Plan(Village.yard(hb), CHORES, 0.85F, Items.WHEAT, false, false);
		// шинок: хто захоче сьогодні, о своїй годині; хтось їсть, хтось п'є пиво чи горілку, а п'яні співають
		// вечорниці: дівчата з куделями й вишиванням збираються в одній хаті, приходять хлопці — жарти, пісні, танці
		Plan cityEve = CityLife.evening(this, s, l, hb, prof, today, h, seed, holy, rain);
		if (cityEve != null)
			return cityEve;
		Plan ve = eveningPlan(s, l, h, today, holy, seed);
		if (ve != null)
			return ve;
		// у шинку інколи грають музики: двоє своїх, за жеребом, — скрипка й кобза (на Півночі — ліра)
		boolean musicNight = !holy && Scenes.roll(s.seed, today, 61) % 5 < 2 && s.find(BuildingType.TAVERN) >= 0;
		if (musicNight && h >= 19 && h <= 21 && !child() && !wanderer && prof != Profession.INNKEEPER && prof != Profession.PRIEST) {
			List<Resident> pool = new java.util.ArrayList<>();
			for (Resident x : s.residents)
				if (!x.dead && !x.child && x.sick < 0 && x.profession != Profession.INNKEEPER && x.profession != Profession.PRIEST && x.profession != Profession.HOSTLER)
					pool.add(x);
			if (pool.size() >= 2) {
				int a0 = Scenes.roll(s.seed, today, 62) % pool.size();
				int mi = pool.get(a0).uuid.equals(getUUID()) ? 0 : pool.get((a0 + 1) % pool.size()).uuid.equals(getUUID()) ? 1 : -1;
				BlockPos st = mi < 0 ? null : Village.tavernStand(s, 40 + mi);
				if (st != null)
					return new Plan(st, MUSIC, 0.9F, mi == 0 ? DecorBlocks.SKRYPKA : c == Culture.NORD ? DecorBlocks.LIRA : DecorBlocks.KOBZA, false, false);
			}
		}
		int tavH = child() || prof == Profession.INNKEEPER || prof == Profession.PRIEST || prof == Profession.HOSTLER ? -1 : Scenes.tavernHour(l, getUUID(), female(), elder());
		if (tavH >= 0 && h >= tavH && h <= 21 && !holy) {
			boolean stand = Scenes.rollFor(getUUID(), today, 5) % 4 == 0;
			BlockPos tav = stand ? Village.tavernStand(s, seed + (int) today) : Village.tavernSeat(s, seed + (int) today);
			if (tav != null) {
				if (h >= 20 && Scenes.drunk(l, getUUID()))
					setState(TIPSY, true);
				boolean eat = h < 20 && Scenes.rollFor(getUUID(), today, 10) < 30;
				boolean sing = tipsy() && Scenes.rollFor(getUUID(), today, 11) < 50 && h >= 21;
				Item cup = Scenes.rollFor(getUUID(), today, 14) % 2 == 0 ? Items.HONEY_BOTTLE : Items.GLASS_BOTTLE;
				// під музику — хто напідпитку, той і в танок
				if (musicNight && h >= 19 && (tipsy() || Scenes.rollFor(getUUID(), today, 12) < 25)) {
					BlockPos ds = Village.tavernStand(s, seed + 7);
					if (ds != null)
						return new Plan(ds, DANCE, 0.9F, Items.AIR, false, false);
				}
				return new Plan(tav, sing ? SING : eat ? EAT : DRINK, 0.9F, eat ? Items.BREAD : cup, !stand, false);
			}
		}
		if (h < 21) {
			if (rain) {
				BlockPos tav = Village.tavernSeat(s, seed);
				if (tav != null && Scenes.rollFor(getUUID(), today, 9) < (Folk.has(this, Folk.TAVERN) ? 55 : 25))
					return new Plan(tav, SIT, 0.9F, Items.AIR, true, false);
				return Leisure.indoor(this, s, l, hb, inside, today, h);
			}
			if (prof == Profession.INNKEEPER)
				return new Plan(workPos(s, hb, prof, seed), WORK, 0.85F, prof.tool(c), false, false);
			if (child())
				return new Plan(Village.squareSpot(s, seed + (int) (l.getGameTime() / 200)), PLAY, 1.0F, Items.AIR, false, false);
			// вечорниці: у вихідні й святковий вечір танцюють і співають
			boolean party = (holy || Village.weekday(l) == 5) && h >= 19;
			int pick = Math.floorMod(seed, 5);
			if (party && pick == 1 && !female())
				return new Plan(Village.squareSpot(s, seed), MUSIC, 0.9F, c == Culture.NORD ? DecorBlocks.LIRA : DecorBlocks.SKRYPKA, false, false);
			if (party)
				return new Plan(Village.squareSpot(s, seed), pick == 0 ? SING : DANCE, 0.9F, Items.AIR, false, false);
			Plan lz = Leisure.evening(this, s, l, hb, inside, table, today, h, seed);
			if (lz != null)
				return lz;
			if (pick <= 2)
				return new Plan(Village.squareSeat(s, seed), TALK, 0.85F, Items.AIR, true, false);
			return new Plan(Village.squareSpot(s, seed), TALK, 0.85F, Items.AIR, false, false);
		}
		return child() ? new Plan(inside, IDLE, 0.8F, Items.AIR, false, false) : Leisure.indoor(this, s, l, hb, inside, today, h);
	}

	/**
	 * Похорон: о 9–10 копач копає могилу, родина й сусіди збираються біля хати померлого; об 11-й процесія за попом іде
	 * на цвинтар; до 13-ї — прощаються біля свіжого хреста.
	 */
	@Nullable
	private Plan funeralPlan(Settlement s, ServerLevel l, int h, int seed) {
		if (h < 9 || h > 12)
			return null;
		Resident dead = Fate.funeral(l, s);
		if (dead == null || dead.grave == null)
			return null;
		Building dh = wakeBuilding(s, dead.home);
				BlockPos porch = dh != null ? Village.porch(dh, s.culture) : s.square();
		BlockPos grave = dead.grave;
		long day = Village.day(l);
		boolean kin = home == dead.home;
		Profession prof = profession();
		// копач — один із чоловіків (не з родини)
		int dig = 0;
		List<Resident> men = new java.util.ArrayList<>();
		for (Resident x : s.residents)
			if (!x.dead && !x.child && !x.female && x.home != dead.home && x.sick < 0 && x.profession != Profession.PRIEST)
				men.add(x);
		if (!men.isEmpty()) {
			int r0 = Scenes.roll(s.seed, day, 90) % men.size();
			if (men.get(r0).uuid.equals(getUUID()))
				dig = 1;
			else if (men.size() > 1 && men.get((r0 + 1) % men.size()).uuid.equals(getUUID()))
				dig = 2;
		}
		boolean digger = dig > 0;
		boolean goes = kin || digger || prof == Profession.PRIEST || elder() || Scenes.rollFor(getUUID(), day, 91) < 45;
		if (!goes || child() && !kin)
			return null;
		int[][] ring = {{-2, 2}, {2, 2}, {-1, 3}, {1, 3}, {0, 4}, {-3, 3}, {3, 3}, {-2, 4}, {2, 4}, {-1, 5}, {1, 5}};
		int[] o = ring[Math.floorMod(seed, ring.length)];
		if (digger) {
			// копачі стають по боках ями: копають до процесії, засипають після прощання
			int pst = Fate.pitState(s, dead);
			Direction tm = Fate.toMound(s), sd = Fate.side(s);
			BlockPos pm = grave.relative(tm);
			BlockPos spot = dig == 1 ? pm.relative(sd) : pm.relative(tm).relative(sd);
			boolean work = pst < 4 || pst >= 6 && pst < 10;
			return new Plan(spot, work ? DIG : MOURN, 0.85F, Items.IRON_SHOVEL, false, false);
		}
		if (prof == Profession.PRIEST)
			return new Plan(h <= 10 ? porch : grave.offset(0, 0, -1), h <= 10 ? TALK : PRAY, 0.6F, prof.tool(s.culture), false, false);
		if (h <= 10)
			return new Plan(porch.offset(o[0], 0, o[1] - 2), MOURN, 0.75F, Items.AIR, false, false);
		// процесія: ідуть за попом, поки він не дійшов до могили
		if (h == 11) {
			for (SettlerEntity pr : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(40), e -> e.profession() == Profession.PRIEST && e.settlementId == settlementId))
				if (pr.distanceToSqr(grave.getX(), grave.getY(), grave.getZ()) > 64)
					return new Plan(pr.blockPosition().offset(o[0] / 2, 0, o[1] / 2), MOURN, 0.7F, kin && !female() && !child() ? Items.SPRUCE_PLANKS : Items.AIR, false, false);
		}
		return new Plan(grave.offset(o[0], 0, o[1]), MOURN, 0.75F, Items.AIR, false, false);
	}

	/** Що робить той, кому випало нести тіло. */
	@Nullable
	private Plan corpsePlan(Settlement s, ServerLevel l, int h) {
		if (wanderer || child())
			return null;
		if (getFirstPassenger() instanceof SettlerEntity c && c.corpse()) {
			BlockPos to = c.carryGoal(l);
			if (to == null)
				return null;
			if (c.corpse == 4 && h < 11) {
				// чекаємо попа біля хати; о 11-й — рушаємо
				Building dh = wakeBuilding(s, c.home);
								BlockPos porch = dh != null ? Village.porch(dh, s.culture) : to;
				return new Plan(porch, MOURN, 0.6F, Items.AIR, false, false);
			}
			return new Plan(to, MOURN, c.corpse == 4 ? 0.55F : 0.75F, Items.AIR, false, false);
		}
		for (SettlerEntity c : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(192, 32, 192), x -> x.corpse() && getUUID().equals(x.bearer) && !x.isPassenger())) {
			if (c.corpse == 1)
				return new Plan(besideWaist(c), FEAR, 1.3F, Items.AIR, false, false);
			if (c.corpse == 3 && c.funeralNow(l))
				return new Plan(besideWaist(c), MOURN, 0.8F, Items.AIR, false, false);
		}
		return null;
	}

	@Nullable
	private Plan mourningPlan(Settlement s, ServerLevel l, int h, BlockPos inside, int seed) {
		Resident dead = Fate.mourned(l, s);
		if (dead == null || h < 6 || h >= 21 || wanderer)
			return null;
		Building dh = wakeBuilding(s, dead.home);
				BlockPos porch = dh != null ? Village.porch(dh, s.culture) : s.square();
		long day = Village.day(l);
		boolean kin = home == dead.home;
		int[][] ring = {{-2, 0}, {2, 0}, {-1, 1}, {1, 1}, {0, 2}, {-3, 1}, {3, 1}, {-2, 2}, {2, 2}, {-1, 3}, {1, 3}};
		int[] o = ring[Math.floorMod(seed, ring.length)];
		BlockPos by = porch.offset(o[0], 0, o[1] - 2);
		Profession prof = profession();
		// по похороні — поминальний обід біля хати покійного
		if (dead.buried && h >= 12 && h <= 15 && (kin || Scenes.rollFor(getUUID(), day, 93) < 55))
			return new Plan(by, EAT, 0.75F, Items.BREAD, false, false);
		if (kin)
			return new Plan(by, MOURN, 0.7F, Items.AIR, false, false);
		// увечері — прощання: піп читає молитву, сусіди приходять до хати
		if (h >= 17) {
			if (prof == Profession.PRIEST)
				return new Plan(porch, PRAY, 0.6F, prof.tool(s.culture), false, false);
			if (!child() && Scenes.rollFor(getUUID(), day, 92) < 50)
				return new Plan(by, MOURN, 0.7F, Items.AIR, false, false);
		}
		// худобу ж однаково нагодувати треба
		if ((prof == Profession.SHEPHERD || prof == Profession.HOSTLER) && h >= 7 && h < 9)
			return null;
		// решта — тихо вдома
		return new Plan(inside, SIT, 0.75F, Items.AIR, true, false);
	}

	/** Що робить житель у святкові години. */
	@Nullable
	private Plan festivalPlan(Settlement s, ServerLevel l, int h, Building hb, BlockPos inside, int seed) {
		Festivals f = Festivals.now(l, s.culture);
		if (f == null)
			return null;
		int pick = Math.floorMod(seed, 6);
		switch (f.kind) {
			case CAROL -> {
				// діти й частина молоді ходять від хати до хати; решта вечеряє вдома й чекає колядників
				if (child() || pick == 0) {
					java.util.List<Building> houses = new java.util.ArrayList<>();
					for (Building b : s.buildings)
						if (Village.isHouse(b.type()) && b.type() != BuildingType.PUSTKA && !b.reserved())
							houses.add(b);
					if (houses.isEmpty())
						return null;
					Building target = houses.get((int) Math.floorMod(l.getGameTime() / 500 + (seed & 3), (long) houses.size()));
					return new Plan(Village.porch(target, s.culture), SING, 0.9F, Items.TORCH, false, false);
				}
				if (h < 19)
					return new Plan(inside, EAT, 0.8F, Items.BREAD, false, false);
				return new Plan(inside, SIT, 0.8F, Items.AIR, true, false);
			}
			case EGGS -> {
				if (child())
					return new Plan(Village.squareSpot(s, seed + (int) (l.getGameTime() / 300)), PLAY, 1.0F, Items.EGG, false, false);
				return new Plan(pick < 3 ? Village.squareSeat(s, seed) : Village.squareSpot(s, seed), pick == 5 ? GREET : TALK, 0.85F, Items.EGG, pick < 3, false);
			}
			case FIRE -> {
				if (child())
					return h < 21 ? new Plan(Village.squareSpot(s, seed + (int) (l.getGameTime() / 300)), PLAY, 1.0F, Items.AIR, false, false) : null;
				return new Plan(Village.squareSpot(s, seed), pick < 2 ? SING : DANCE, 0.9F, female() && pick == 3 ? SettlementContent.wreath : Items.AIR, false, false);
			}
			case FEAST -> {
				if (child())
					return new Plan(Village.squareSpot(s, seed + (int) (l.getGameTime() / 300)), PLAY, 1.0F, Items.COOKIE, false, false);
				if (pick < 3)
					return new Plan(Village.squareSeat(s, seed), EAT, 0.85F, s.culture == Culture.TATAR ? Items.COOKED_MUTTON : Items.BREAD, true, false);
				return new Plan(Village.squareSpot(s, seed), pick == 3 ? SING : DANCE, 0.9F, Items.AIR, false, false);
			}
		}
		return null;
	}

	/** Весілля (усе село гуляє на майдані) і суботній ярмарок. */
	@Nullable
	private Plan communityPlan(Settlement s, ServerLevel l, int h, Building hb, BlockPos inside, int seed) {
		Culture c = culture();
		Profession prof = profession();
		if (Community.weddingNow(l, s)) {
			BlockPos sq = s.square();
			if (Community.newlywed(s, getUUID()))
				return new Plan(sq.offset(female() ? 1 : 0, 0, 0), h % 2 == 0 ? DANCE : GREET, 0.8F, female() ? Items.POPPY : Items.AIR, false, false);
			int pick = Math.floorMod(seed, 6);
			if (!child() && !female() && pick == 1)
				return new Plan(Village.squareSpot(s, seed), MUSIC, 0.85F, c == Culture.NORD ? DecorBlocks.LIRA : pick % 2 == 0 ? DecorBlocks.SKRYPKA : DecorBlocks.KOBZA, false, false);
			if (h < 15 && pick < 3)
				return new Plan(Village.squareSeat(s, seed), EAT, 0.85F, Items.BREAD, true, false);
			if (elder())
				return new Plan(Village.squareSeat(s, seed), TALK, 0.7F, Items.STICK, true, false);
			return new Plan(Village.squareSpot(s, seed + (int) (l.getGameTime() / 400)), pick == 0 ? SING : DANCE, 0.9F, Items.AIR, false, false);
		}
		if (Community.fairDay(l, s) && h >= 8 && h < 13 && !Village.isHoly(l, c) && s.folk.active(getUUID(), l.getDayTime()) == null) {
			boolean crafts = prof == Profession.POTTER || prof == Profession.WEAVER || prof == Profession.BEEKEEPER || prof == Profession.COOPER
					|| prof == Profession.SHOEMAKER || prof == Profession.FISHER || prof == Profession.CARPENTER || prof == Profession.TAILOR || prof == Profession.BASKETMAKER;
			if (crafts) {
				BlockPos st = Community.stall(s, prof.ordinal());
				if (st != null)
					return new Plan(st, SELL, 0.85F, Scenes.goods(prof, seed + (int) Village.day(l)), false, false);
			}
			if (Math.floorMod(seed, 3) == 0 || child()) {
				BlockPos cr = Community.fairCrowd(s, seed + (int) (l.getGameTime() / 600));
				if (cr != null)
					return new Plan(cr, child() ? PLAY : TALK, 0.85F, Items.AIR, false, false);
			}
		}
		return null;
	}

	/** Кобзар, лірник чи циган: день грає (кує) на майдані, ночує біля вогню, назавтра йде далі. */
	private static boolean nearCrops(ServerLevel level, BlockPos target) {
		if (!level.isLoaded(target))
			return false;
		for (BlockPos pos : BlockPos.betweenClosed(target.offset(-2, -1, -2), target.offset(2, 1, 2)))
			if (level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof CropBlock)
				return true;
		return false;
	}

	/** Корчмарка — біля печі, корчмар — за стійкою. */
	private BlockPos workPos(Settlement s, Building hb, Profession prof, int seed) {
		if (hb != null && hb.type() == BuildingType.SHOP && CityShops.kind(hb).keeper == prof && female() != CityPeople.keeperFemale(hb.origin(), CityShops.kind(hb)))
			return CityShops.workSpot(hb); // другий з подружжя — у майстерні за перегородкою
		if (hb != null && hb.type() == BuildingType.TOWNHOUSE) {
			BlockPos st = CityPeople.stationSpot(level(), hb, prof, female()); // ремесло вдома — біля свого верстата
			if (st != null)
				return st;
		}
		if (prof == Profession.INNKEEPER && female()) {
			if (s.inn())
				return Inns.kitchen(s);
			Building tavern = s.building(s.find(BuildingType.TAVERN));
			if (tavern != null && tavern.w() >= 8 && tavern.d() >= 6) {
				BlockPos kitchen = tavern.local(tavern.hx() + 3, 1, tavern.hz() + tavern.d() - 3);
				if (walkable(level(), kitchen))
					return kitchen;
			}
		}
		return Village.work(s, hb, prof, seed);
	}

	/** Подорожній у корчмі: вечеря, чарка, пісня; ніч — на долівці; уранці — далі в дорогу. */
	@Nullable
	private Plan innGuestPlan(Settlement s, ServerLevel l, int h) {
		long day = Village.day(l);
		if ((day > campDay && h >= 7 || day > campDay + 1) && exitPos != null)
			return new Plan(exitPos, IDLE, 0.75F, Items.STICK, false, false);
		if (h >= 23 || h < 7)
			return new Plan(Inns.guestBed(s, seed()), SLEEP, 0.7F, Items.AIR, false, true);
		boolean stand = Math.floorMod(seed(), 3) == 0;
		BlockPos tav = stand ? Village.tavernStand(s, seed()) : Village.tavernSeat(s, seed());
		if (tav == null)
			return null;
		if (h >= 21 && Scenes.drunk(l, getUUID()))
			setState(TIPSY, true);
		int roll = Scenes.rollFor(getUUID(), day, 31);
		boolean eat = h < 19 && roll % 2 == 0, sing = h >= 20 && roll % 3 == 0;
		Item cup = roll % 2 == 0 ? Items.HONEY_BOTTLE : Items.GLASS_BOTTLE;
		return new Plan(tav, sing ? SING : eat ? EAT : DRINK, 0.85F, eat ? Items.BREAD : cup, !stand, false);
	}

	// ------------------------------------------------------------------ бійка (за неповернений ключ у корчмі)

	@Nullable
	private UUID brawl;
	private int brawlCd, brawlTime;

	boolean brawling() {
		return brawl != null;
	}

	void startBrawl(Player p) {
		brawl = p.getUUID();
		brawlTime = 1200;
		brawlCd = 20;
		setTradingPlayer(null);
		getNavigation().stop();
		String[] lines = {"Ану ходи сюди!", "Зараз ми тебе навчимо!", "Ключ, кажеш, загубив?..", "Тримай його, хлопці!"};
		say(lines[Math.floorMod(seed(), lines.length)]);
	}

	private void brawlTick() {
		if (!(level() instanceof ServerLevel l))
			return;
		Player p = l.getPlayerByUUID(brawl);
		if (p == null || !p.isAlive() || p.isCreative() || distanceToSqr(p) > 48 * 48 || --brawlTime <= 0) {
			brawl = null;
			return;
		}
		getLookControl().setLookAt(p, 30F, 30F);
		if (brawlCd > 0)
			brawlCd--;
		if (distanceToSqr(p) > 3.2) {
			if (tickCount % 10 == 0)
				getNavigation().moveTo(p, 1.25);
			return;
		}
		getNavigation().stop();
		if (brawlCd > 0)
			return;
		brawlCd = 22;
		swing(InteractionHand.MAIN_HAND);
		p.hurt(damageSources().mobAttack(this), 2.0F);
		p.knockback(0.45, getX() - p.getX(), getZ() - p.getZ());
		Settlement s = settlement();
		if (s == null || !(p instanceof ServerPlayer sp))
			return;
		String k = "Beat" + p.getStringUUID();
		int hits = s.extra.getInt(k) + 1;
		s.extra.putInt(k, hits);
		if (hits >= 5 || p.getHealth() <= 7) {
			s.extra.remove(k);
			Inns.settle(l, s, sp);
			for (SettlerEntity o : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(40, 12, 40), o -> o.brawl != null && o.brawl.equals(p.getUUID())))
				o.brawl = null;
			say("Отак-то. Ключі в нас вертають.");
		}
	}

	private Plan minstrelPlan(Settlement s, ServerLevel l, int h, Profession prof) {
		long day = Village.day(l);
		boolean leave = day > campDay && h >= 7 || day > campDay + 1;
		if (leave && exitPos != null)
			return new Plan(exitPos, IDLE, 0.7F, Items.STICK, false, false);
		BlockPos camp = s.square().offset(-6, 0, 3);
		if (h >= 22 || h < 6)
			return new Plan(camp, SLEEP, 0.7F, Items.AIR, false, true);
		if (prof == Profession.GYPSY && h < 18)
			return new Plan(s.square().offset(-6, 0, -2), WORK, 0.8F, Items.IRON_INGOT, false, false);
		if (h == 12)
			return new Plan(Village.squareSeat(s, seed()), EAT, 0.7F, Items.BREAD, true, false);
		Item inst = prof == Profession.LIRNYK ? DecorBlocks.LIRA : prof == Profession.KOBZAR ? DecorBlocks.KOBZA : DecorBlocks.SKRYPKA;
		return new Plan(Village.squareSeat(s, seed() + 2), MUSIC, 0.7F, inst, true, false);
	}

	private Plan chumakPlan(Settlement s, ServerLevel l, int h) {
		long day = Village.day(l), now = day * 24 + h, start = tradeStart();
		BlockPos camp = s.square().offset(6, 0, 3 + (seed() & 1));
		if (!chumakLeaving && now >= start) {
			// торгує, поки люди йдуть; розійшлися — запрягає й рушає (а довше п'яти годин не стоїть)
			boolean crowd = !l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(7, 3, 7), x -> !x.wanderer && x.settlementId == settlementId && !x.corpse()).isEmpty();
			if (now >= start + 5 || now >= start + 2 && !crowd || day > campDay + 1) {
				chumakLeaving = true;
				say("Ну, люди добрі, бувайте! Цоб-цабе — у дорогу.");
			}
		}
		BlockPos park = cartPark(s, l);
		CartEntity ce = cart != null && l.getEntity(cart) instanceof CartEntity c0 && c0.isAlive() ? c0 : null;
		if (chumakLeaving && exitPos != null) {
			// віз лишився біля корчми — спершу дійти до нього, тоді запрягати й рушати
			if (ce != null && !isPassenger() && distanceToSqr(ce) > 16)
				return new Plan(ce.blockPosition(), IDLE, 0.9F, Items.STICK, false, false);
			return new Plan(exitPos, IDLE, 0.8F, Items.STICK, false, false);
		}
		// приїхав: спершу ставить віз із волами біля корчми
		if (park != null && ce != null && !cartParked(l))
			return new Plan(park, IDLE, 0.8F, Items.STICK, false, false);
		// у місті частину солі здає на міський склад: носить мішки від возу до комори
		Plan unload = CityLife.chumakUnload(this, s, l, ce);
		if (unload != null)
			return unload;
		boolean inn = park != null;
		if (now < start) {
			// приїхав надвечір: вечеряє й співає в корчмі (нема корчми — біля возу), на ніч лягає у віз, а зранку торгує
			if (h >= 21 || h < 6)
				return new Plan(ce != null ? ce.blockPosition() : camp, SLEEP, 0.8F, Items.AIR, false, false);
			BlockPos seat = inn ? Village.tavernSeat(s, seed()) : null;
			if (seat != null)
				return new Plan(seat, h >= 19 ? SING : EAT, 0.8F, h >= 19 ? Items.AIR : Items.BREAD, true, false);
			return new Plan(camp, h >= 19 ? SING : EAT, 0.8F, h >= 19 ? Items.AIR : Items.BREAD, false, false);
		}
		// торгує з вільної ятки на майдані (крам викладає сам, див. Stalls); нема вільної — просто біля возу
		for (int k = 0; k < 4; k++) {
			int i = Math.floorMod(seed() + k, 4);
			BlockPos[] st = Village.stall(s, i);
			if (st == null)
				break;
			if (Scenes.vendor(l, s, i) != null && Scenes.stallOpen(l, s, i, h))
				continue;
			return new Plan(st[0], SELL, 0.8F, SettlementContent.salt, false, false);
		}
		// вільної ятки нема (або це місто) — торгує біля свого возу, а не посеред майдану
		BlockPos byCart = ce != null && ce.distanceToSqr(s.square().getX(), ce.getY(), s.square().getZ()) < 80 * 80
				? ce.blockPosition().relative(ce.getDirection().getClockWise(), 2) : camp;
		return new Plan(byCart, SELL, 0.8F, SettlementContent.salt, false, false);
	}

	/** Де чумак лишає віз із волами: збоку перед корчмою (null — корчми нема). */
	@Nullable
	private BlockPos cartPark(Settlement s, ServerLevel l) {
		int ti = s.find(BuildingType.TAVERN);
		Building tb = s.building(ti);
		if (tb == null)
			return null;
		int side = (seed() & 1) == 0 ? 4 : -4;
		BlockPos p = tb.door().relative(tb.facing(), 4).relative(tb.facing().getClockWise(), side);
		return l.isLoaded(p) ? l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p) : null;
	}

	/** Віз уже стоїть біля корчми (а чумак — пішки). */
	private boolean cartParked(ServerLevel l) {
		Settlement s = settlement();
		BlockPos park = s == null ? null : cartPark(s, l);
		return park != null && cart != null && l.getEntity(cart) instanceof CartEntity c && c.blockPosition().closerThan(park, 9);
	}

	/** Чумак: година приїзду (абсолютна, день·24+год) і коли почне торгувати: удень — одразу, надвечір — завтра о 7-й. */
	private int arriveHour = 8;
	private boolean chumakLeaving;

	long tradeStart() {
		return arriveHour < 17 ? campDay * 24 + arriveHour : (campDay + 1) * 24 + 7;
	}

	boolean chumakLeaving() {
		return chumakLeaving;
	}

	void setArriveHour(int h) {
		arriveHour = h;
		chumakLeaving = false;
	}

	/** Вечорниці (молодь) і гостювання (сусіди одне до одного). */
	@Nullable
	private Plan eveningPlan(Settlement s, ServerLevel l, int h, long today, boolean holy, int seed) {
		if (wanderer || child() || holy || h < 18 || h > 21)
			return null;
		List<Building> houses = new java.util.ArrayList<>();
		for (Building b : s.buildings)
			if (Village.isHouse(b.type()) && b.type() != BuildingType.PUSTKA && !b.reserved())
				houses.add(b);
		if (houses.size() < 2)
			return null;
		Profession prof = profession();
		if (prof == Profession.INNKEEPER || prof == Profession.PRIEST || prof == Profession.HOSTLER)
			return null;
		// вечорниці — через вечір-два, у хаті, яку вибрали цього дня
		if (!elder() && Scenes.roll(s.seed, today, 63) % 3 == 0) {
			int roll = Scenes.rollFor(getUUID(), today, 64);
			if (female() ? roll < 75 : roll < 40) {
				Building host = houses.get(Scenes.roll(s.seed, today, 65) % houses.size());
				BlockPos in = Village.inside(host, s.culture);
				BlockPos spot = freeSpotNear(in, 3);
				if (spot == null)
					spot = in;
				if (female())
					return h < 20 || roll % 3 != 0 ? new Plan(spot, roll % 2 == 0 ? SPIN : SING, 0.85F, roll % 2 == 0 ? Items.STRING : Items.AIR, roll % 2 == 0, false)
							: new Plan(spot, DANCE, 0.85F, Items.AIR, false, false);
				int k = roll % 4;
				return new Plan(spot, k == 0 ? SING : k == 1 && h >= 20 ? DANCE : k == 2 ? MUSIC : TALK, 0.9F, k == 2 ? DecorBlocks.SKRYPKA : Items.AIR, false, false);
			}
		}
		// гостювання: раз на кілька днів — до сусідів на вечерю чи погомоніти
		if (h <= 20 && Scenes.rollFor(getUUID(), today, 66) < 14) {
			Building hb = s.building(home);
			Building to = houses.get(Math.floorMod(home + 1 + Scenes.rollFor(getUUID(), today, 67) % 3, houses.size()));
			if (to == hb)
				return null;
			BlockPos in = Village.inside(to, s.culture);
			BlockPos spot = freeSpotNear(in, 3);
			boolean eat = h < 19;
			return new Plan(spot == null ? in : spot, eat ? EAT : TALK, 0.8F, eat ? Items.BREAD : Items.AIR, true, false);
		}
		// до кого прийшли гості — господарі вдома, приймають
		return null;
	}

	/** Приїхав чумак: люди збігаються до возу подивитися на сіль і рибу, побалакати, а за годину-дві розходяться. */
	@Nullable
	private Plan chumakVisitPlan(Settlement s, ServerLevel l, int h, int seed) {
		if (wanderer || h < 7 || h > 19)
			return null;
		long day = Village.day(l), now = day * 24 + h;
		if (Scenes.rollFor(getUUID(), day, 95) >= (child() ? 60 : 45))
			return null;
		for (SettlerEntity ch : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(80, 24, 80),
				x -> x.wanderer && x.profession() == Profession.CHUMAK && x.settlementId == settlementId && !x.isPassenger() && !x.chumakLeaving)) {
			long st = ch.tradeStart();
			int delay = Scenes.rollFor(getUUID(), day, 97) % 2, stay = 1 + Scenes.rollFor(getUUID(), day, 96) % 2;
			if (now < st + delay || now >= st + delay + stay)
				continue;
			int[][] ring = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {-2, 2}, {2, -2}, {-2, -2}, {3, 1}, {-3, 1}, {1, 3}, {-1, 3}};
			int[] o = ring[Math.floorMod(seed, ring.length)];
			float speed = now == st + delay ? 1.15F : 0.8F; // спершу — бігом, щоб не розібрали
			int pick = Math.floorMod(seed, 5);
			return new Plan(ch.blockPosition().offset(o[0], 0, o[1]), child() ? PLAY : pick == 0 ? GREET : pick == 1 ? GIVE : TALK, speed, Items.AIR, false, false);
		}
		return null;
	}

	private class ScheduleGoal extends Goal {
		@Nullable
		private Plan plan;
		private int replan, repath, stuck;
		private double lastDist = Double.MAX_VALUE;
		private boolean arrived, gaveUp;

		ScheduleGoal() {
			setFlags(EnumSet.of(Goal.Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return settlementId >= 0 && trader == null && (talkTicks <= 0 || workTalk) && !Travelers.onRoad(SettlerEntity.this) && !PostStations.isKeeper(SettlerEntity.this) && !Fairs.isFairgoer(SettlerEntity.this) && !Kibitky.isMember(SettlerEntity.this) && !Bandits.busy(SettlerEntity.this) && !Ghosts.busy(SettlerEntity.this) && !Ships.busy(SettlerEntity.this) && !Farms.busy(SettlerEntity.this) && !VillageMice.busy(SettlerEntity.this) && !CityWatch.isGuard(SettlerEntity.this) && !CityEvents.driven(SettlerEntity.this);
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public void start() {
			replan = 0;
		}

		@Nullable
		Plan current() {
			return plan;
		}

		/** Переглянути план за мить (підняв чи поклав тіло). */
		void replanSoon() {
			replan = Math.min(replan, 2);
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (stoop > 0) {
				getNavigation().stop();
				return;
			}
			if (brawl != null)
				return;
			if (climbT >= 0) {
				if (climbTick() && plan != null) {
					arrived = true;
					arrive(plan);
				}
				return;
			}
			if (serveTick(plan))
				return;
			if (--replan <= 0) {
				replan = 40 + random.nextInt(20);
				Plan np = plan();
				if (np == null)
					return;
				if (plan == null || !np.pos.equals(plan.pos) || np.act != plan.act || np.sleep != plan.sleep) {
					leaveSpot();
					if (onStove) {
						// з печі злазить: спершу сідає на край, тоді спускається на підлогу
						BlockPos down = freeSpotNear(blockPosition().below(2), 2);
						onStove = false;
						if (down != null) {
							startClimb(new Vec3(down.getX() + 0.5, down.getY(), down.getZ() + 0.5), false);
							plan = np;
							arrived = false;
							gaveUp = false;
							return;
						}
					}
					plan = np;
					arrived = false;
					gaveUp = false;
					repath = 0;
					stuck = 0;
					lastDist = Double.MAX_VALUE;
					setItemSlot(EquipmentSlot.MAINHAND, np.hand == Items.AIR ? ItemStack.EMPTY : new ItemStack(np.hand));
				}
			}
			if (plan == null || getVehicle() instanceof PostHorseEntity)
				return;
			if (Meets.companion(SettlerEntity.this, plan))
				return;
			if (wanderer && cart != null && level() instanceof ServerLevel cs && cs.getEntity(cart) instanceof CartEntity sc) {
				if (plan.act == SLEEP && !plan.sleep) {
					if (getVehicle() == sc) {
						act(SLEEP);
						if (getPose() != Pose.SLEEPING)
							setPose(Pose.SLEEPING);
						return;
					}
					if (distanceToSqr(sc) < 9 && sc.getPassengers().isEmpty()) {
						getNavigation().stop();
						startRiding(sc, true);
						setPose(Pose.SLEEPING);
						return;
					}
					if (tickCount % 20 == 0)
						getNavigation().moveTo(sc, 0.8);
					return;
				}
				if (getVehicle() == sc && getPose() == Pose.SLEEPING) {
					setPose(Pose.STANDING);
					say("Ох... Ранок. Ану, хто по сіль?");
				}
			}
			BlockPos p = plan.pos;
			double dx = p.getX() + 0.5 - getX(), dz = p.getZ() + 0.5 - getZ(), dy = p.getY() - getY();
			double d2 = dx * dx + dz * dz;
			// чумак: далеку дорогу їде на возі, а біля мети злазить
			if (getVehicle() instanceof CartEntity) {
				if (d2 < 30)
					stopRiding();
				else
					return;
			} else if (cart != null && !isPassenger() && d2 > 196 && tickCount % 20 == 0 && level() instanceof ServerLevel csl
					&& (chumakLeaving || !cartParked(csl)) && csl.getEntity(cart) instanceof CartEntity ce && ce.hasOx() && ce.getPassengers().stream().noneMatch(SettlerEntity.class::isInstance)
					&& ce.distanceToSqr(SettlerEntity.this) < 36) {
				getNavigation().stop();
				startRiding(ce, true);
				return;
			}
			if (standsInDoor() && (arrived || getNavigation().isDone())) {
				// у дверях не стоять — проходять: крок у вільне місце (ногами, без телепорту)
				if (tickCount % 20 == 0) {
					BlockPos out = freeSpotNear(blockPosition(), 3);
					if (out != null && !(level().getBlockState(out).getBlock() instanceof net.minecraft.world.level.block.DoorBlock)) {
						getNavigation().moveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, 0.8);
						if (arrived && d2 > 2)
							arrived = false;
					}
				}
				if (arrived && d2 <= 2) {
					doActivity(plan);
					return;
				}
			}
			if (arrived) {
				if (gaveUp) {
					// не дійшла — стоїть собі осторонь, а за якийсь час спробує ще (replan)
					act(IDLE);
					return;
				}
				settle(plan, d2);
				// хто зазирає у вікно — так і стоїть, носом до шибки
				if (plan.act == WINDOW && tickCount % 10 == 0 && getDeltaMovement().horizontalDistanceSqr() < 0.004)
					Leisure.face(SettlerEntity.this, WINDOW);
				doActivity(plan);
				if (d2 > 9 && !isPassenger() && getPose() != Pose.SLEEPING && !isSleeping())
					arrived = false;
				return;
			}
			// у вузьких дверях — по черзі: хто ближче до дверей, той іде першим, інші чекають
			if (doorWait > 0) {
				doorWait--;
				getNavigation().stop();
				act(IDLE);
				repath = 1;
				lastDist = d2;
				return;
			}
			if (tickCount % 4 == 0 && yieldAtDoor()) {
				doorWait = 14;
				getNavigation().stop();
				return;
			}
			if (plan.sleep && Sleep.isStove(p) && !onStove && d2 < 4.5 && dy > 1) {
				// на піч залазять: руками за черінь, коліно нагору — і вже там
				getNavigation().stop();
				startClimb(new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5), true);
				return;
			}
			double arrivalRadius = plan.act == SELL ? .48 : plan.sit || plan.sleep ? 2.5 : 1.6;
			if (d2 < arrivalRadius && Math.abs(dy) < (plan.act == SELL ? .75 : 3)) {
				arrived = true;
				getNavigation().stop();
				arrive(plan);
				return;
			}
			act(plan.act == FEAR ? FEAR : IDLE);
			if (--repath <= 0) {
				repath = 30;
				getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, plan.speed * (elder() ? 0.72F : 1F));
				// ціль у хаті, а шлях до неї не доходить (обривається біля задньої стіни) — спершу до дверей
				net.minecraft.world.level.pathfinder.Path pth = getNavigation().getPath();
				if (pth == null || !pth.canReach()) {
					BlockPos via = viaDoor(p);
					if (via != null && via.distSqr(blockPosition()) > 6)
						getNavigation().moveTo(via.getX() + 0.5, via.getY(), via.getZ() + 0.5, plan.speed * (elder() ? 0.72F : 1F));
				}
				// застряг — пробуємо обійти, а як не виходить, лишаємось тут (жодних телепортів)
				if (d2 > lastDist - 0.5) {
					stuck++;
					BlockPos door = doorNear();
					if (door != null && stuck < 12) {
						// біля дверей не стрибаємо: відчинити й пройти крізь них
						BlockState ds = level().getBlockState(door);
						if (ds.getBlock() instanceof net.minecraft.world.level.block.DoorBlock db && !db.isOpen(ds) && db.type().canOpenByHand())
							db.setOpen(SettlerEntity.this, level(), ds, door, true);
						net.minecraft.core.Direction f = ds.getValue(net.minecraft.world.level.block.DoorBlock.FACING);
						BlockPos a = door.relative(f), b = door.relative(f.getOpposite());
												boolean aFar = a.distToCenterSqr(getX(), getY(), getZ()) > b.distToCenterSqr(getX(), getY(), getZ());
												BlockPos beyond = aFar ? a : b, front = aFar ? b : a, me = blockPosition();
												// до дверей — прямо, а не навскіс: спершу стати на клітинку перед ними (хоч і на килимі), тоді в отвір і далі
												BlockPos aim = me.getX() == door.getX() && me.getZ() == door.getZ() ? beyond : me.getX() == front.getX() && me.getZ() == front.getZ() ? door : front;
						getNavigation().stop();
						getMoveControl().setWantedPosition(aim.getX() + 0.5, Math.min(aim.getY(), getY()), aim.getZ() + 0.5, plan.speed);
						repath = 12;
					} else if (stuck == 2 || stuck == 7) {
						// вибратися з кутка: стрибок і крок у вільне місце поруч
						if (plan.act != SELL)
							getJumpControl().jump();
						BlockPos out = freeSpotNear(blockPosition(), 2 + stuck / 4);
						if (out != null)
							getNavigation().moveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, plan.speed);
					} else if (stuck == 4 || stuck == 10) {
						// обійти: проміжна точка збоку від прямої до мети
						double len = Math.max(1, Math.sqrt(d2)), sgn = random.nextBoolean() ? 1 : -1;
						int ox = (int) Math.round(getX() + dx / len * 4 - dz / len * 4 * sgn), oz = (int) Math.round(getZ() + dz / len * 4 + dx / len * 4 * sgn);
						BlockPos mid = freeSpotNear(new BlockPos(ox, blockPosition().getY(), oz), 2);
						if (mid != null)
							getNavigation().moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5, plan.speed);
					} else if (stuck == 5 || stuck == 9) {
						BlockPos side = p.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
						getNavigation().moveTo(side.getX() + 0.5, side.getY(), side.getZ() + 0.5, plan.speed);
					} else if (stuck > 13) {
						arrived = true;
						gaveUp = true;
						BlockPos out = freeSpotNear(blockPosition(), 3);
						if (out != null)
							getNavigation().moveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, 0.7);
						else
							getNavigation().stop();
						act(IDLE);
						replan = 200 + random.nextInt(200);
						plan = null;
						stuck = 0;
					}
					// застрягла в блоці (листя, тин, ліжко) — легенько виштовхнути до вільного місця
					BlockPos at = blockPosition();
					net.minecraft.world.phys.shapes.VoxelShape atSh = level().getBlockState(at).getCollisionShape(level(), at);
					// килим, рядно, сніг — під ногами, а не «в блоці»: на них не підкидати
					if (!atSh.isEmpty() && atSh.max(net.minecraft.core.Direction.Axis.Y) > getY() - at.getY() + 0.1 && !(level().getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
							&& !(level().getBlockState(at).getBlock() instanceof StairBlock) && !(level().getBlockState(at).getBlock() instanceof SlabBlock)) {
						BlockPos out = freeSpotNear(at, 1);
						if (out != null)
							setDeltaMovement((out.getX() + 0.5 - getX()) * 0.25, 0.25, (out.getZ() + 0.5 - getZ()) * 0.25);
					}
				} else
					stuck = 0;
				lastDist = d2;
			}
		}
	}

	private int doorWait;

	/** Ціль і я по різні боки стін якоїсь будівлі — куди йти спершу: ґанок перед її дверима. */
	@Nullable
	private BlockPos viaDoor(BlockPos target) {
		Settlement s = settlement();
		if (s == null)
			return null;
		BlockPos me = blockPosition();
		for (SettlementData.Building b : s.buildings) {
			if (b.w() <= 0 || b.d() <= 0)
				continue;
			BlockPos a = b.local(b.hx(), 0, b.hz()), c = b.local(b.hx() + b.w() - 1, 0, b.hz() + b.d() - 1);
			int x0 = Math.min(a.getX(), c.getX()), x1 = Math.max(a.getX(), c.getX()), z0 = Math.min(a.getZ(), c.getZ()), z1 = Math.max(a.getZ(), c.getZ());
			boolean tIn = target.getX() >= x0 && target.getX() <= x1 && target.getZ() >= z0 && target.getZ() <= z1 && Math.abs(target.getY() - a.getY()) < 6;
			boolean mIn = me.getX() >= x0 && me.getX() <= x1 && me.getZ() >= z0 && me.getZ() <= z1 && Math.abs(me.getY() - a.getY()) < 6;
			if (tIn != mIn)
				return Village.isHouse(b.type()) ? Village.porch(b, s.culture) : b.door();
		}
		return null;
	}

	@Nullable
	private BlockPos doorNear() {
		BlockPos me = blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(me.offset(-1, 0, -1), me.offset(1, 1, 1))) {
			BlockState st = level().getBlockState(q);
			if (st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
				// завжди нижня половина дверей — інакше ціль на блок вища, і житель стрибає замість іти
				return st.getValue(net.minecraft.world.level.block.DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? q.below().immutable()
						: q.immutable();
		}
		return null;
	}

	/** Скільки вже чекав біля дверей (щоб не чекати вічно) і скільки ще ні на кого не зважає. */
	private int doorPatience, doorBold;

	/** Двері, крізь які пролягає найближчий відрізок шляху (до 4 вузлів наперед, не далі 3 блоків). */
	@Nullable
	BlockPos doorAhead() {
		net.minecraft.world.level.pathfinder.Path path = getNavigation().getPath();
		if (path == null || path.isDone())
			return null;
		int from = Math.max(0, path.getNextNodeIndex() - 1), to = Math.min(path.getNodeCount(), path.getNextNodeIndex() + 4);
		for (int i = from; i < to; i++) {
			BlockPos np = path.getNodePos(i);
			for (int dy = 0; dy <= 1; dy++) {
				BlockPos q = np.above(dy);
				if (level().getBlockState(q).getBlock() instanceof net.minecraft.world.level.block.DoorBlock && q.distToCenterSqr(getX(), getY() + 0.5, getZ()) < 10)
					return dy == 0 ? np.immutable() : q.below().immutable();
			}
		}
		return null;
	}

	/**
	 * Чи пропустити когось у дверях. По черзі — лише тоді, коли обоє справді йдуть крізь ті самі двері і другий уже
	 * ближче (або так само близько, але «старший» за номером). Хто стоїть, а не йде, — не черга. Довго чекати не будемо:
	 * за 3 секунди очікування житель іде сам.
	 */
	private boolean yieldAtDoor() {
		if (doorBold > 0) {
			doorBold--;
			return false;
		}
		if (standsInDoor())
			return false;
		BlockPos door = doorAhead();
		if (door == null) {
			doorPatience = 0;
			return false;
		}
		double mine = door.distToCenterSqr(getX(), door.getY() + 0.5, getZ());
		for (SettlerEntity o : level().getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(door).inflate(2.2, 1, 2.2), x -> x != this && !x.isPassenger())) {
			if (o.schedule == null || o.schedule.plan == null || o.schedule.arrived || o.doorWait > 0)
				continue;
			if (!door.equals(o.doorAhead()) && !o.blockPosition().equals(door))
				continue;
			double his = door.distToCenterSqr(o.getX(), door.getY() + 0.5, o.getZ());
			if (his + 0.4 < mine || Math.abs(his - mine) <= 0.4 && o.getId() < getId()) {
				doorPatience += 14;
				if (doorPatience > 60) {
					doorPatience = 0;
					doorBold = 20;
					return false;
				}
				return true;
			}
		}
		return false;
	}

	/** Робоче місце, на яке житель дивиться (ковадло, точило, верстат...). */
	@Nullable
	private BlockPos stationPos;
	@Nullable
	private BlockPos stationFor;

	@Nullable
	private BlockPos station(BlockPos at) {
		if (at.equals(stationFor))
			return stationPos;
		stationFor = at;
		stationPos = null;
		double best = 9;
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 1, 2))) {
			BlockState st = level().getBlockState(q);
			boolean ok = st.is(net.minecraft.tags.BlockTags.ANVIL) || st.is(net.minecraft.world.level.block.Blocks.GRINDSTONE) || st.is(net.minecraft.world.level.block.Blocks.LOOM)
					|| st.is(net.minecraft.world.level.block.Blocks.SMITHING_TABLE) || st.is(net.minecraft.world.level.block.Blocks.BREWING_STAND)
					|| st.is(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE) || st.is(net.minecraft.world.level.block.Blocks.FLETCHING_TABLE)
					|| st.is(net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE) || st.is(net.minecraft.world.level.block.Blocks.STONECUTTER)
					|| st.is(net.mcreator.mythologyolenchik.decor.MillMechanisms.STONES)
					|| st.is(net.minecraft.world.level.block.Blocks.BLAST_FURNACE) || st.is(net.minecraft.world.level.block.Blocks.SMOKER)
					|| st.is(net.minecraft.world.level.block.Blocks.BARREL) || st.is(net.minecraft.world.level.block.Blocks.LECTERN)
					|| st.is(net.minecraft.world.level.block.Blocks.COMPOSTER) || st.is(net.minecraft.world.level.block.Blocks.CAULDRON)
					|| st.getBlock() instanceof net.mcreator.mythologyolenchik.decor.WorkBlock;
			double d = q.distToCenterSqr(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
			if (ok && d < best) {
				best = d;
				stationPos = q.immutable();
			}
		}
		return stationPos;
	}

	/** Дійшовши — стати точно на своє місце (а не збоку) і дивитися на роботу. */
	private void settle(Plan plan, double d2) {
		if (isPassenger() || isSleeping() || getPose() == Pose.SLEEPING || plan.sit)
			return;
		boolean spaced = standAt != null && plan.pos.equals(standFor);
		if (spaced) {
			// уже відступила від сусіда — стоїть там, а не лізе назад на ту саму клітинку
			if (tickCount % 5 == 0 && distanceToSqr(standAt.x, getY(), standAt.z) > 0.04)
				getMoveControl().setWantedPosition(standAt.x, getY(), standAt.z, 0.45);
		} else if (plan.act == WORK && profession() != Profession.INNKEEPER && station(plan.pos) != null) {
			// біля роботи: впритул до неї, на клітинці поруч, і тілом до неї — не за крок осторонь і не боком
			BlockPos st = station(plan.pos), at = workStand(st, plan.pos);
			if (at != null && tickCount % 4 == 0 && distanceToSqr(at.getX() + 0.5, getY(), at.getZ() + 0.5) > 0.02 && d2 < 9 && occupant(at) == null)
				getMoveControl().setWantedPosition(at.getX() + 0.5, getY(), at.getZ() + 0.5, 0.45);
			float yaw = (float) (Mth.atan2(st.getZ() + 0.5 - getZ(), st.getX() + 0.5 - getX()) * Mth.RAD_TO_DEG) - 90F;
			if (getDeltaMovement().horizontalDistanceSqr() < 0.004 && profession() != Profession.INNKEEPER) {
				yBodyRot = Mth.approachDegrees(yBodyRot, yaw, 20F);
				setYRot(yBodyRot);
			}
			getLookControl().setLookAt(st.getX() + 0.5, st.getY() + workEye(st), st.getZ() + 0.5, 40F, 40F);
			return;
		} else if (plan.act == SELL) {
			// за прилавком: рівно на своїй клітинці (між бочкою й кошиком — не тупцяти й не підскакувати) і лицем до прилавка
			if (d2 > 0.02 && d2 < 4 && tickCount % 4 == 0)
				getMoveControl().setWantedPosition(plan.pos.getX() + 0.5, getY(), plan.pos.getZ() + 0.5, 0.4);
			BlockPos ct = counterNear(plan.pos);
			if (ct != null && getDeltaMovement().horizontalDistanceSqr() < 0.004) {
				float yaw = (float) (Mth.atan2(ct.getZ() + 0.5 - getZ(), ct.getX() + 0.5 - getX()) * Mth.RAD_TO_DEG) - 90F;
				yBodyRot = Mth.approachDegrees(yBodyRot, yaw, 15F);
				setYRot(yBodyRot);
			}
			return;
		} else if (d2 > 0.1 && d2 < 4 && tickCount % 5 == 0) {
			Entity occ = occupant(plan.pos);
			if (occ == null)
				getMoveControl().setWantedPosition(plan.pos.getX() + 0.5, getY(), plan.pos.getZ() + 0.5, 0.5);
		}
		personalSpace(plan);
		if (plan.act == WORK) {
			BlockPos st = station(plan.pos);
			if (st != null)
				getLookControl().setLookAt(st.getX() + 0.5, st.getY() + workEye(st), st.getZ() + 0.5, 40F, 40F);
		}
	}

	/** Прилавок біля місця продавця: верхня півплита (ятка на майдані), а як нема — бочка з крамом (ярмаркові ряди). */
	@Nullable
	private BlockPos counterNear(BlockPos p) {
		BlockPos barrel = null;
		for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
			BlockPos q = p.relative(d);
			BlockState st = level().getBlockState(q);
			if (st.getBlock() instanceof SlabBlock && st.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.TOP)
				return q;
			if (st.is(Blocks.BARREL) && barrel == null)
				barrel = q;
		}
		return barrel;
	}

	/** На яку висоту робочого місця дивитися: на ковадло, жорна, бочку — на верх; на низьку річ — нижче. */
	private double workEye(BlockPos st) {
		net.minecraft.world.phys.shapes.VoxelShape sh = level().getBlockState(st).getShape(level(), st);
		return sh.isEmpty() ? 0.5 : sh.max(net.minecraft.core.Direction.Axis.Y);
	}

	@Nullable
	private BlockPos workStandFor;
	@Nullable
	private BlockPos workStandPos;

	/** Клітинка впритул до робочого місця (з чотирьох боків), найближча до запланованої, де можна стати. */
	@Nullable
	private BlockPos workStand(BlockPos st, BlockPos want) {
		if (st.equals(workStandFor))
			return workStandPos;
		workStandFor = st.immutable();
		workStandPos = null;
		double best = Double.MAX_VALUE;
		for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL)
			for (int dy = -1; dy <= 0; dy++) {
				BlockPos q = st.relative(d).above(dy + (want.getY() > st.getY() ? 1 : 0));
				if (!walkable(level(), q) || !level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty() || !level().getBlockState(q.below()).isSolid())
					continue;
				double dd = q.distSqr(want);
				if (dd < best) {
					best = dd;
					workStandPos = q.immutable();
				}
			}
		return workStandPos;
	}

	/** Де стати, щоб не впритул до сусіда (і для якої мети це пораховано). */
	private Vec3 standAt;
	private BlockPos standFor;

	/** Дії, під час яких стоять з людьми — і тримають відстань. */
	private static boolean social(int a) {
		return a == TALK || a == IDLE || a == GREET || a == GIVE || a == ARGUE || a == SEEDS || a == DRINK || a == SING || a == MOURN || a == EAT;
	}

	/**
	 * Не стояти впритул: якщо інший житель ближче, ніж на півтора кроки (гостинець подають ближче — на витягнуту руку),
	 * відступити — ногами, туди, де можна стати, і не далі двох кроків від своєї мети; тоді обернутися до нього. Якщо
	 * той теж балакає, кожен відступає на половину — розходяться обоє, як люди.
	 */
	private void personalSpace(Plan plan) {
		if ((tickCount + getId()) % 10 != 0 || !social(plan.act) || plan.sit || getPose() != Pose.STANDING)
			return;
		double min = plan.act == GIVE ? 1.25 : 1.6, best = min * min;
		SettlerEntity near = null;
		for (SettlerEntity o : level().getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(min, 0.6, min),
				x -> x != this && !x.ghost() && !x.corpse() && !x.isPassenger() && x.getPose() == Pose.STANDING)) {
			double dx = o.getX() - getX(), dz = o.getZ() - getZ(), d = dx * dx + dz * dz;
			if (d < best) {
				best = d;
				near = o;
			}
		}
		if (near == null)
			return;
		double dist = Math.sqrt(best), step = (min - dist) * (social(near.activity()) && near.getNavigation().isDone() ? 0.55 : 1) + 0.05;
		double ax = getX() - near.getX(), az = getZ() - near.getZ();
		if (dist < 0.05) {
			float a = getId() * 2.39996F;
			ax = Mth.cos(a);
			az = Mth.sin(a);
		} else {
			ax /= dist;
			az /= dist;
		}
		// прямо назад, а як там тин чи стіна — навскіс
		for (double turn : new double[] {0, 0.9, -0.9, 1.7, -1.7}) {
			double c = Math.cos(turn), s = Math.sin(turn), vx = ax * c - az * s, vz = ax * s + az * c;
			Vec3 to = new Vec3(getX() + vx * step, getY(), getZ() + vz * step);
			if (to.distanceToSqr(plan.pos.getX() + 0.5, to.y, plan.pos.getZ() + 0.5) > 4.5)
				continue;
			BlockPos q = BlockPos.containing(to);
			if (!walkable(level(), q) || !level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty()
					|| !(level().getBlockState(q.below()).isSolid() || !level().getBlockState(q).getCollisionShape(level(), q).isEmpty()))
				continue;
			standAt = to;
			standFor = plan.pos;
			getMoveControl().setWantedPosition(to.x, getY(), to.z, 0.45);
			if (lookAtId < 0)
				lookAtFor(near, 60);
			return;
		}
	}

	/** Лізе на піч (up) чи злазить: плавно, по дузі, з анімацією (CLIMB), без телепорту. */
	private Vec3 climbA, climbB;
	private int climbT = -1, climbLen;
	private boolean climbUp, onStove;

	private void startClimb(Vec3 to, boolean up) {
		climbA = position();
		climbB = to;
		climbUp = up;
		climbT = 0;
		climbLen = up ? 34 : 26;
		noPhysics = true;
		setNoGravity(true);
		act(CLIMB);
		lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.FEET, to);
	}

	/** true — щойно вилізла на піч (тоді лягає). */
	private boolean climbTick() {
		climbT++;
		float t = Math.min(1, climbT / (float) climbLen);
		// угору: спершу підтягується (вертикаль швидше), тоді переповзає; донизу — навпаки
		float v = climbUp ? Mth.clamp(t * 1.5F, 0, 1) : Mth.clamp((t - 0.35F) / 0.65F, 0, 1);
		float hz = climbUp ? Mth.clamp((t - 0.4F) / 0.6F, 0, 1) : Mth.clamp(t * 1.8F, 0, 1);
		v = v * v * (3 - 2 * v);
		hz = hz * hz * (3 - 2 * hz);
		setPos(Mth.lerp(hz, climbA.x, climbB.x), Mth.lerp(v, climbA.y, climbB.y), Mth.lerp(hz, climbA.z, climbB.z));
		setDeltaMovement(Vec3.ZERO);
		getNavigation().stop();
		act(CLIMB);
		if (climbT >= climbLen) {
			climbT = -1;
			noPhysics = false;
			setNoGravity(false);
			if (climbUp) {
				onStove = true;
				return true;
			}
		}
		return false;
	}

	void leaveSpot() {
		if (isSleeping())
			stopSleeping();
		if (getPose() == Pose.SLEEPING)
			setPose(Pose.STANDING);
		if (isPassenger() && !(getVehicle() instanceof CartEntity) && !(getVehicle() instanceof PostHorseEntity) && !(getVehicle() instanceof ShipEntity))
			stopRiding();
	}

	private void arrive(Plan p) {
		if (p.sit)
			sitSince = level().getGameTime();
		if (p.sleep) {
			BlockPos bed = bedHead(p.pos);
			boolean drunkOut = p.act == DRUNK;
			if (bed != null && !level().getBlockState(bed).getValue(BedBlock.OCCUPIED)) {
				startSleeping(bed);
			} else if (!drunkOut && (bed != null || occupant(p.pos) != null)) {
				// місце зайняте — на підлогу поруч не лягаємо: сісти подрімати на лаві (див. sleepPlan)
				blockedSleep = p.pos.immutable();
				blockedUntil = level().getGameTime() + 2400;
				act(IDLE);
				if (schedule != null)
					schedule.replanSoon();
				return;
			} else {
				net.minecraft.core.Direction ld = Sleep.lieDir(p.pos);
				double y = p.pos.getY();
				if (level() instanceof ServerLevel sl && Sleep.isBench(sl, p.pos))
					y += 0.56; // на дошку лави
				float yaw = getYRot();
				double ox = 0, oz = 0;
				if (ld != null) {
					// тіло лягає від ніг назад: обличчям від вільної клітинки, ноги — на краю свого місця
					yaw = ld.getOpposite().toYRot();
					ox = -ld.getStepX() * 0.4;
					oz = -ld.getStepZ() * 0.4;
				}
				moveTo(p.pos.getX() + 0.5 + ox, y, p.pos.getZ() + 0.5 + oz, yaw, 0);
				setYRot(yaw);
				yRotO = yaw;
				yBodyRot = yaw;
				yBodyRotO = yaw;
				yHeadRot = yaw;
				yHeadRotO = yaw;
				setPose(Pose.SLEEPING);
			}
			act(p.act == DRUNK || p.act == SICK ? p.act : SLEEP);
			if (p.act == DRUNK)
				say("Ик... я тут... тр-рохи полежу...");
			return;
		}
		if (occupant(p.pos) != null) {
			// місце вже зайняте — стаємо поруч і балакаємо, а не одне в одному
			BlockPos free = freeSpotNear(p.pos, 2);
			if (free != null)
				getNavigation().moveTo(free.getX() + 0.5, free.getY(), free.getZ() + 0.5, 0.7);
			act(p.act == SLEEP ? IDLE : TALK);
			return;
		}
		if (p.sit) {
			BlockState st = level().getBlockState(p.pos);
			double y = p.pos.getY();
			// стегна сидячого — на 0.75 над ногами, у дитини (менша модель) нижче: інакше діти провалюються в лаву й землю
			double hip = 0.75 * getScale();
			if (st.getBlock() instanceof StairBlock)
				y += (st.getValue(StairBlock.HALF) == net.minecraft.world.level.block.state.properties.Half.TOP ? 1 : .5) - hip + .04;
			else if (st.getBlock() instanceof SlabBlock)
				y += (st.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM ? .5 : 1) - hip + .04;
			else if (st.getBlock() instanceof net.mcreator.mythologyolenchik.decor.DecorBlock db && db.seatHeight() >= 0)
				// лава мода: сідає на дошку, як і гравець, а не стоїть на ній
				y += db.seatHeight() + 0.11 - hip;
			else if (st.getCollisionShape(level(), p.pos).isEmpty() && level().getBlockState(p.pos.below()).isSolid())
				y += 0.13 - hip;
			else
				y = getY() + 0.13 - hip;
			boolean floor = !(st.getBlock() instanceof StairBlock || st.getBlock() instanceof SlabBlock
					|| st.getBlock() instanceof net.mcreator.mythologyolenchik.decor.DecorBlock db2 && db2.seatHeight() >= 0);
			float yr = getYRot();
			if (st.getBlock() instanceof StairBlock)
				yr = st.getValue(StairBlock.FACING).getOpposite().toYRot();
			else if (st.getBlock() instanceof net.mcreator.mythologyolenchik.decor.DecorBlock && st.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING))
				yr = st.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).toYRot();
			else {
				// плита чи земля: обличчям до столу, як він поруч
				for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
					net.minecraft.world.level.block.Block nb = level().getBlockState(p.pos.relative(d)).getBlock();
					if (nb == net.mcreator.mythologyolenchik.decor.DecorBlocks.STIL || nb == net.mcreator.mythologyolenchik.decor.DecorBlocks.SOFRA) {
						yr = d.toYRot();
						break;
					}
				}
			}
			boolean stair = st.getBlock() instanceof StairBlock;
			Vec3 edge = Vec3.directionFromRotation(0, yr).scale(stair ? .30 : 0);
			SeatEntity seat = SeatEntity.at(level(), p.pos.getX() + .5 + edge.x, y, p.pos.getZ() + .5 + edge.z, yr, floor);
			seat.stair(stair);
			level().addFreshEntity(seat);
			startRiding(seat, true);
			setYRot(yr);
			yRotO = yr;
			yBodyRot = yr;
			yBodyRotO = yr;
			yHeadRot = yr;
			yHeadRotO = yr;
		}
		if (Leisure.faces(p.act) || p.act == WORK && (profession() == Profession.CARPENTER || profession() == Profession.BASKETMAKER))
			Leisure.face(this, p.act);
		act(p.act);
	}

	@Nullable
	private BlockPos bedHead(BlockPos foot) {
		for (BlockPos q : new BlockPos[] {foot, foot.north(), foot.south(), foot.east(), foot.west()}) {
			BlockState st = level().getBlockState(q);
			if (st.getBlock() instanceof BedBlock)
				return st.getValue(BedBlock.PART) == BedPart.HEAD ? q : q.relative(st.getValue(BedBlock.FACING));
		}
		return null;
	}

	/** Те, що житель робить на місці: анімація + звуки + справжня робота (жнива, кування...). */
	private void doActivity(Plan p) {
		if (awaitService(p))
			return;
		if (p.act == CARRY && p.hand == Items.BUCKET && level() instanceof ServerLevel wl && wellTick(wl, p))
			return;
		act(p.act);
		if (isSleeping() || getPose() == Pose.SLEEPING) {
			getNavigation().stop();
			if (random.nextInt(200) == 0)
				((ServerLevel) level()).sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.5, getZ(), 1, 0.1, 0.1, 0.1, 0);
			if (p.act == DRUNK && random.nextInt(160) == 0) {
				playSound(SoundEvents.FOX_SLEEP, 0.6F, 0.6F);
				say(random.nextBoolean() ? "Хр-р-р... ще по одній..." : "Хр-р... Галю, не сварися...");
			}
			if (p.act == SICK && random.nextInt(220) == 0) {
				playSound(SoundEvents.PANDA_SNEEZE, 0.5F, 0.6F);
				say(random.nextBoolean() ? "Кхе-кхе... ой, лихо..." : "Кхе... води б...");
			}
			return;
		}
		if (p.act == WORK && profession() == Profession.INNKEEPER && level() instanceof ServerLevel bl)
			BarWork.tick(this, bl, tickCount - actSince);
		if (p.act == WORK && profession() == Profession.POTTER && level() instanceof ServerLevel world) {
			potteryWork(world, p);
			return;
		}
		if (tickCount % 40 != 0)
			return;
		ServerLevel l = (ServerLevel) level();
		switch (p.act) {
			case WORK, BUILD -> work(l, p);
			case THRESH, WINNOW -> {
				Settlement s = settlement();
				if (s != null)
					RuralFarm.work(l, s, this, p.act);
			}
			case SHEAR_FLOCK -> RuralOutskirts.shear(l, this);
			case STEAM_BATH -> RuralServices.steam(l, this, p.pos);
			case CHORES -> {
				if (random.nextInt(3) == 0) {
					swing(InteractionHand.MAIN_HAND);
					BlockState below = l.getBlockState(blockPosition().below());
					l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), getX(), getY() + 0.1, getZ(), 4, 0.3, 0.05, 0.3, 0.05);
				}
			}
			case EAT -> {
				if (random.nextInt(2) == 0) {
					playSound(SoundEvents.GENERIC_EAT, 0.4F, 1F);
					l.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BREAD)), getX(), getEyeY() - 0.2, getZ(), 3, 0.1,
							0.05, 0.1, 0.02);
				}
			}
			case CHOP -> {
				swing(InteractionHand.MAIN_HAND);
				playSound(SoundEvents.WOOD_HIT, 0.7F, 0.8F + random.nextFloat() * 0.3F);
				l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState()), getX() + getLookAngle().x,
						getY() + 0.5, getZ() + getLookAngle().z, 6, 0.2, 0.2, 0.2, 0.05);
			}
			case MOW -> {
				swing(InteractionHand.MAIN_HAND);
				playSound(SoundEvents.GRASS_BREAK, 0.6F, 1F);
				l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.GRASS.defaultBlockState()), getX() + getLookAngle().x,
						getY() + 0.3, getZ() + getLookAngle().z, 8, 0.4, 0.1, 0.4, 0.05);
			}
			case SPIN -> playSound(SoundEvents.UI_LOOM_TAKE_RESULT, 0.3F, 1.2F);
			case MILK -> {
				if (random.nextInt(2) == 0)
					playSound(SoundEvents.COW_MILK, 0.5F, 1F);
			}
			case CARRY -> {
				if (random.nextInt(3) == 0)
					playSound(SoundEvents.BUCKET_FILL, 0.4F, 1F);
			}
			case FISH -> {
				Vec3 f = position().add(getLookAngle().scale(3));
				l.sendParticles(ParticleTypes.FISHING, f.x, getY(), f.z, 2, 0.1, 0, 0.1, 0);
				if (random.nextInt(15) == 0) {
					swing(InteractionHand.MAIN_HAND);
					playSound(SoundEvents.FISHING_BOBBER_SPLASH, 0.5F, 1F);
					feel(Emotions.JOY, 60);
				}
			}
			case BAKE -> {
				RuralServices.bake(l, this);
				swing(random.nextBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
				l.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 1, getZ(), 4, 0.3, 0.1, 0.3, 0);
			}
			case MUSIC -> {
				if (getMainHandItem().getItem() instanceof InstrumentItem inst) {
					playSound(inst.sound(), 0.8F, inst.pitchFor(random.nextInt(8)));
					l.sendParticles(ParticleTypes.NOTE, getX(), getEyeY() + 0.6, getZ(), 1, 0.2, 0.1, 0.2, random.nextFloat());
					if (random.nextInt(3) == 0)
						Emotions.around(l, blockPosition(), 8, Emotions.JOY, 80);
				}
			}
			case LEARN -> {
				if (random.nextInt(4) == 0)
					playSound(SoundEvents.BOOK_PAGE_TURN, 0.4F, 1.2F);
			}
			case DRINK -> {
				if (random.nextInt(3) == 0)
					playSound(SoundEvents.GENERIC_DRINK, 0.4F, 1F);
				if (random.nextInt(8) == 0) {
					say(Scenes.TOASTS[random.nextInt(Scenes.TOASTS.length)]);
					feel(Emotions.JOY, 80);
					for (SettlerEntity o : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(4), o -> o != this && o.activity() == DRINK))
						o.swing(InteractionHand.MAIN_HAND);
				}
			}
			case SELL -> sell(l);
			case GIVE -> give(l);
			case ARGUE -> {
				SettlerEntity o = partner(l, 5);
				if (o != null)
					getLookControl().setLookAt(o);
				feel(Emotions.ANGER, 60);
				if (random.nextInt(3) == 0) {
					playSound(SoundEvents.VILLAGER_NO, 0.5F, female() ? 1.3F : 0.85F);
					say(Scenes.QUARREL[random.nextInt(Scenes.QUARREL.length)]);
				}
			}
			case WATER -> {
				// відро не бездонне: вилила — знов до криниці
				if (random.nextInt(9) == 0) {
					bucketFilled = -1;
					setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BUCKET));
					replanNow();
				}
				Vec3 f = position().add(getLookAngle().scale(1.2));
				l.sendParticles(ParticleTypes.SPLASH, f.x, getY() + 0.3, f.z, 10, 0.3, 0.05, 0.3, 0.1);
				if (random.nextInt(3) == 0)
					playSound(SoundEvents.BUCKET_EMPTY, 0.3F, 1.3F);
				// полита грядка справді швидше росте
				BlockPos me = blockPosition();
				for (BlockPos q : BlockPos.betweenClosed(me.offset(-2, -1, -2), me.offset(2, 1, 2))) {
					BlockState st = l.getBlockState(q);
					if (st.getBlock() instanceof CropBlock crop && !crop.isMaxAge(st) && random.nextInt(6) == 0) {
						st.randomTick(l, q.immutable(), random);
						break;
					}
				}
			}
			case WASH -> {
				if (p.hand == net.mcreator.mythologyolenchik.decor.YardItems.shirt) {
					var village = settlement();
					var home = village == null ? null : village.building(homeIndex());
					if (home != null) {
						int z = home.hz() + home.d() + 3;
						if (net.mcreator.mythologyolenchik.decor.YardItems.hangForResident(l, home.local(home.pw() - 4, 3, z), p.hand))
							swing(InteractionHand.MAIN_HAND);
					}
					break;
				}
				l.sendParticles(ParticleTypes.SPLASH, getX() + getLookAngle().x * 0.7, getY() + 0.6, getZ() + getLookAngle().z * 0.7, 6, 0.2, 0.05, 0.2, 0.1);
				l.sendParticles(ParticleTypes.BUBBLE_POP, getX() + getLookAngle().x * 0.7, getY() + 0.6, getZ() + getLookAngle().z * 0.7, 3, 0.2, 0.05, 0.2, 0.02);
				if (random.nextInt(3) == 0)
					playSound(SoundEvents.GENERIC_SPLASH, 0.25F, 1.4F);
				if (random.nextInt(14) == 0)
					say(random.nextBoolean() ? "А чули, що в старостихи сватів чекають?" : "Ой, вода сьогодні холодна, аж руки зводить...");
			}
			case SWEEP -> {
				if (random.nextInt(2) == 0) {
					swing(InteractionHand.MAIN_HAND);
					l.sendParticles(ParticleTypes.WHITE_ASH, getX() + getLookAngle().x, getY() + 0.1, getZ() + getLookAngle().z, 6, 0.4, 0.05, 0.4, 0.02);
				}
			}
			case FEED -> {
				swing(InteractionHand.MAIN_HAND);
				Vec3 f = position().add(getLookAngle().scale(1.5));
				l.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.WHEAT_SEEDS)), f.x, getY() + 0.4, f.z, 6, 0.4, 0.1, 0.4, 0.05);
				// кури збігаються
				for (net.minecraft.world.entity.animal.Chicken ch : l.getEntitiesOfClass(net.minecraft.world.entity.animal.Chicken.class, getBoundingBox().inflate(10)))
					ch.getNavigation().moveTo(f.x, getY(), f.z, 1.1);
				if (random.nextInt(5) == 0)
					say("Ціп-ціп-ціп-ціп!");
			}
			case SEEDS -> {
				if (random.nextInt(2) == 0)
					l.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.PUMPKIN_SEEDS)), getX(), getEyeY() - 0.2, getZ(), 2, 0.1,
							0.05, 0.1, 0.02);
				if (random.nextInt(12) == 0)
					say(new String[] {"А в наш час дівки не такі були...", "Бачила, з ким Оксана вчора йшла?", "Ой, кумо, а в мене знов поперек ломить...",
							"Ото ж бо й воно, що молодь тепер..."}[random.nextInt(4)]);
			}
			case MOURN -> {
				if (random.nextInt(3) == 0)
					feel(Emotions.CRY, 80);
			}
			case DIG -> {
				swing(InteractionHand.MAIN_HAND);
				playSound(SoundEvents.GRAVEL_BREAK, 0.5F, 0.8F);
				l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState()), getX() + getLookAngle().x, getY() + 0.2,
						getZ() + getLookAngle().z, 8, 0.3, 0.1, 0.3, 0.05);
			}
			case SING -> {
				if (random.nextInt(2) == 0) {
					l.sendParticles(ParticleTypes.NOTE, getX(), getEyeY() + 0.5, getZ(), 1, 0.2, 0.1, 0.2, random.nextFloat());
					playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 0.35F, 0.6F + random.nextInt(10) * 0.08F);
				}
			}
			case DANCE -> {
				if (random.nextInt(4) == 0)
					feel(Emotions.JOY, 60);
				if (onGround() && random.nextInt(2) == 0)
					jumpFromGround();
			}
			case PRAY -> {
				if (random.nextInt(4) == 0)
					l.sendParticles(ParticleTypes.ENCHANT, getX(), getEyeY(), getZ(), 3, 0.3, 0.3, 0.3, 0.1);
			}
			case TALK -> {
				if (random.nextInt(5) == 0)
					playSound(culture() == Culture.NORD ? SoundEvents.VILLAGER_AMBIENT : SoundEvents.VILLAGER_TRADE, 0.3F, child() ? 1.5F : female() ? 1.25F : 0.9F);
			}
			case PLAY -> {
				if (onGround() && random.nextInt(3) == 0)
					jumpFromGround();
			}
			default -> {
			}
		}
	}

	@Nullable
	private SettlerEntity partner(ServerLevel l, double r) {
		if (scene == null)
			return null;
		UUID other = getUUID().equals(scene.a()) ? scene.b() : scene.a();
		if (other == null)
			return null;
		for (SettlerEntity o : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(r), o -> other.equals(o.getUUID())))
			return o;
		return null;
	}

	/** Продавець за яткою: кличе покупців і віддає товар тому, хто підійшов. */
	private void sell(ServerLevel l) {
		Settlement s = settlement();
		if (s == null)
			return;
		Item goods = getMainHandItem().getItem();
		int i = Scenes.myStall(l, s, getUUID());
		BlockPos[] st = i >= 0 ? Village.stall(s, i) : null;
		if (st == null) {
			// ярмаркові ряди: зиркає на перехожих, закликає
			Player pl = l.getNearestPlayer(this, 6);
			SettlerEntity by = pl == null ? l.getNearestEntity(SettlerEntity.class, net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat(), this, getX(), getY(), getZ(),
					getBoundingBox().inflate(5, 2, 5)) : null;
			if (pl != null)
				getLookControl().setLookAt(pl);
			else if (by != null)
				getLookControl().setLookAt(by);
			if (random.nextInt(3) == 0)
				say(random.nextInt(3) == 0 ? Scenes.CALLS[random.nextInt(Scenes.CALLS.length)] : Scenes.cry(goods));
			return;
		}
		getLookControl().setLookAt(st[1].getX() + 0.5, st[1].getY() + 1.5, st[1].getZ() + 0.5);
		// покупці перед рядном дивляться на продавця
		for (SettlerEntity b : l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(st[1]).inflate(1.6, 1, 1.6), o -> o != this && o.activity() == TALK))
			b.getLookControl().setLookAt(this);
		for (SettlerEntity b : l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(st[1]).inflate(1.6, 1, 1.6),
				o -> o != this && !o.child() && o.getMainHandItem().getItem() != goods && o.activity() == TALK)) {
			getLookControl().setLookAt(b);
			if (!b.getUUID().equals(haggled) && random.nextInt(3) != 0) {
				// спершу поторгуються
				haggled = b.getUUID();
				int k = random.nextInt(Scenes.HAGGLE.length);
				b.swing(InteractionHand.MAIN_HAND);
				b.say(Scenes.HAGGLE[k][0].replace("{k}", female() ? "кумо" : "куме"));
				say(Scenes.HAGGLE[k][1]);
				return;
			}
			swing(InteractionHand.MAIN_HAND);
			b.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(goods));
			b.swing(InteractionHand.MAIN_HAND);
			b.feel(Emotions.JOY, 60);
			playSound(SoundEvents.VILLAGER_YES, 0.5F, female() ? 1.25F : 0.9F);
			l.sendParticles(ParticleTypes.HAPPY_VILLAGER, b.getX(), b.getEyeY(), b.getZ(), 3, 0.3, 0.2, 0.3, 0);
			say("Бери, " + (b.female() ? "кумо" : "куме") + ", на здоров'я! Добрий товар!");
			return;
		}
		if (random.nextInt(4) == 0)
			say(random.nextInt(3) == 0 ? Scenes.CALLS[random.nextInt(Scenes.CALLS.length)] : Scenes.cry(goods));
	}

	/** З ким продавець щойно торгувався (наступного разу — вже віддає товар). */
	@Nullable
	private UUID haggled;

	/** Гостинець сусідові: підійшла — віддала з рук у руки. */
	private void give(ServerLevel l) {
		SettlerEntity o = partner(l, 3.5);
		long key = Village.day(l) * 100 + Village.hour(l);
		if (o == null || sceneDone == key) {
			if (random.nextInt(6) == 0)
				say("Де ж це " + (scene != null ? "сусіди" : "вони") + " поділися?");
			return;
		}
		getLookControl().setLookAt(o);
		o.getLookControl().setLookAt(this);
		swing(InteractionHand.MAIN_HAND);
		ItemStack gift = getMainHandItem().copy();
		o.setItemSlot(EquipmentSlot.MAINHAND, gift.isEmpty() ? new ItemStack(Items.BREAD) : gift);
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		o.swing(InteractionHand.MAIN_HAND);
		feel(Emotions.JOY, 100);
		o.feel(Emotions.JOY, 100);
		l.sendParticles(ParticleTypes.HEART, o.getX(), o.getEyeY() + 0.4, o.getZ(), 2, 0.2, 0.1, 0.2, 0);
		say(Scenes.GIFT_SAY[random.nextInt(Scenes.GIFT_SAY.length)]);
		o.lastSay = -1000;
		o.say(Scenes.THANKS[random.nextInt(Scenes.THANKS.length)]);
		sceneDone = key;
		act(TALK);
	}

	/** Конюх у поїздці: підійти до коня (сісти), а приїхавши — до шинку на чарку. */
	@Nullable
	private Plan tripPlan(ServerLevel l) {
		Entity e = l.getEntity(getPersistentData().getUUID("MOTrip"));
		if (!(e instanceof PostHorseEntity ph) || !ph.isAlive()) {
			getPersistentData().remove("MOTrip");
			return null;
		}
		BlockPos ms = ph.mountSpot(l);
		return switch (ph.stage()) {
			case PostHorseEntity.OUT -> ms == null ? null : new Plan(ms, IDLE, 1.0F, Items.LEAD, false, false);
			case PostHorseEntity.WAIT, PostHorseEntity.BACK -> new Plan(ph.blockPosition(), IDLE, 1.0F, Items.LEAD, false, false);
			case PostHorseEntity.REST -> {
				BlockPos r = ph.restSpot(l);
				yield r == null ? null : new Plan(r, DRINK, 0.8F, Items.HONEY_BOTTLE, false, false);
			}
			default -> null;
		};
	}

	/** Коли набрала відро води (час світу); повне — доки не вилила чи не минуло півтори години гри. */
	private long bucketFilled = -1;
	/** Коли почала тягти журавель; -1 — не тягне. */
	private long drawAt = -1;

	private boolean bucketFull() {
		return bucketFilled >= 0 && level().getGameTime() - bucketFilled < 1800;
	}

	/** Де стати біля криниці: біля цямрини з боку журавля (а як криниці-толоки немає — на майдані). */
	private BlockPos wellSpot(Settlement s) {
		BlockPos well = Community.well(s);
		return well != null ? well : s.square().offset(0, 0, 2);
	}

	/**
	 * Біля криниці з порожнім відром: тягне журавель (жердина хилиться, відро йде у воду — див. RotorBlockEntity), чекає,
	 * поки зачерпне, витягає — і відро в руці вже повне. Як журавель тягне хтось інший — чекає черги. Де журавля нема
	 * (кам'яна криниця, чешме) — набирає просто так. true — зайнята цим.
	 */
	private boolean wellTick(ServerLevel l, Plan p) {
		if (bucketFull() || distanceToSqr(p.pos.getX() + 0.5, p.pos.getY(), p.pos.getZ() + 0.5) > 6)
			return false;
		long now = l.getGameTime();
		BlockPos zh = null;
		for (BlockPos q : BlockPos.betweenClosed(p.pos.offset(-5, -2, -5), p.pos.offset(5, 2, 5)))
			if (l.getBlockState(q).getBlock() == net.mcreator.mythologyolenchik.decor.DecorBlocks.ZHURAVEL) {
				zh = q.immutable();
				break;
			}
		BlockPos water = zh != null ? zh.relative(l.getBlockState(zh).getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING), 3) : p.pos;
		getNavigation().stop();
		getLookControl().setLookAt(water.getX() + 0.5, water.getY() + 1.2, water.getZ() + 0.5, 30F, 30F);
		if (drawAt < 0 || now - drawAt > net.mcreator.mythologyolenchik.decor.RotorBlockEntity.DRAW + 60) {
			if (zh != null && l.getBlockEntity(zh) instanceof net.mcreator.mythologyolenchik.decor.RotorBlockEntity be) {
				if (be.busy(now)) {
					act(IDLE); // черга до журавля
					return true;
				}
				be.draw(now);
			}
			drawAt = now;
		}
		long u = now - drawAt;
		act(DRAW);
		if (u == 10 || u == 85)
			playSound(SoundEvents.WOODEN_TRAPDOOR_OPEN, 0.35F, 0.55F);
		if (u == 52) {
			playSound(SoundEvents.GENERIC_SPLASH, 0.45F, 1.2F);
			l.sendParticles(ParticleTypes.SPLASH, water.getX() + 0.5, water.getY() + 0.9, water.getZ() + 0.5, 12, 0.25, 0.05, 0.25, 0.1);
		}
		if (u >= net.mcreator.mythologyolenchik.decor.RotorBlockEntity.DRAW - 5) {
			// витягла: повне відро — в руку
			bucketFilled = now;
			drawAt = -1;
			setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WATER_BUCKET));
			playSound(SoundEvents.BUCKET_FILL, 0.5F, 1F);
			act(CARRY);
			replanNow();
		}
		return true;
	}

	private void potteryWork(ServerLevel level, Plan plan) {
		Settlement village = SettlementData.get(level).byId(settlementId);
		Building house = village == null ? null : village.building(home);
		if (house == null || !plan.pos.equals(Workshops.potter(house))) return;
		BlockPos at = Workshops.potterWheel(house);
		if (!(level.getBlockEntity(at) instanceof net.mcreator.mythologyolenchik.pottery.WheelEntity wheel)
				|| !blockPosition().closerThan(at, 2.3) || !wheel.npcWork(this)) {
			act(IDLE);
			return;
		}
		double x = at.getX() + .5, z = at.getZ() + .5;
		float yaw = (float)(Mth.atan2(z - getZ(), x - getX()) * (180 / Math.PI)) - 90;
		setYRot(Mth.approachDegrees(getYRot(), yaw, 22));
		yBodyRot = Mth.approachDegrees(yBodyRot, yaw, 22);
		getLookControl().setLookAt(x, at.getY() + .95, z);
	}

	private void work(ServerLevel l, Plan p) {
		if (p.act == BUILD) {
			swing(InteractionHand.MAIN_HAND);
			playSound(SoundEvents.WOOD_HIT, 0.6F, 0.9F + random.nextFloat() * 0.2F);
			return;
		}
		if (profession() != Profession.FARMER && profession() != Profession.MILLER)
			VillageMarket.produced(this);
		switch (profession()) {
			case FARMER -> {
				// зібрати дозрілий урожай і посадити знову
				BlockPos me = blockPosition();
				for (BlockPos q : BlockPos.betweenClosed(me.offset(-3, -1, -3), me.offset(3, 1, 3))) {
					BlockState st = l.getBlockState(q);
					if (st.getBlock() instanceof CropBlock crop && crop.isMaxAge(st)) {
						getLookControl().setLookAt(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
						swing(InteractionHand.MAIN_HAND);
						l.destroyBlock(q, false, this);
						l.setBlockAndUpdate(q, crop.getStateForAge(0));
						playSound(SoundEvents.CROP_PLANTED, 0.6F, 1F);
						VillageMarket.produced(this);
						return;
					}
				}
			}
			case SMITH -> // дзенькіт і іскри — на клієнті, точно в мить удару молота (SmithWork)
				swing(InteractionHand.MAIN_HAND);
			case MILLER -> {
				if (l.getGameTime() - getPersistentData().getLong("MillWorkAt") >= 80) {
					BlockPos at = station(p.pos);
					if (at != null && net.mcreator.mythologyolenchik.decor.MillMechanisms.work(l, at))
						VillageMarket.produced(this);
					getPersistentData().putLong("MillWorkAt", l.getGameTime());
				}
				if (random.nextInt(2) == 0)
					playSound(SoundEvents.GRINDSTONE_USE, 0.3F, 0.8F);
				swing(InteractionHand.MAIN_HAND);
			}
			case WEAVER -> {
				playSound(SoundEvents.UI_LOOM_SELECT_PATTERN, 0.4F, 1F);
				swing(random.nextBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
			}
			case CARPENTER -> {
				// стругає: шурхіт рубанка, стружка летить з-під рук; часом тюкне сокиркою
				if (random.nextInt(3) == 0) {
					playSound(SoundEvents.WOOD_HIT, 0.5F, 0.8F + random.nextFloat() * 0.2F);
					swing(InteractionHand.MAIN_HAND);
				} else
					playSound(SoundEvents.AXE_STRIP, 0.35F, 1.2F + random.nextFloat() * 0.2F);
				l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState()), getX() + getLookAngle().x * 0.6,
						getY() + 0.9, getZ() + getLookAngle().z * 0.6, 4, 0.15, 0.05, 0.15, 0.05);
			}
			case TAILOR -> {
				if (random.nextInt(3) == 0)
					playSound(SoundEvents.SHEEP_SHEAR, 0.35F, 1.3F);
				else
					playSound(SoundEvents.WOOL_PLACE, 0.25F, 1.4F);
			}
			case BASKETMAKER -> {
				playSound(SoundEvents.BAMBOO_HIT, 0.3F, 1.1F + random.nextFloat() * 0.3F);
				if (random.nextInt(2) == 0)
					swing(random.nextBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
			}
			case BEEKEEPER -> {
				if (random.nextInt(2) == 0)
					playSound(SoundEvents.BEEHIVE_WORK, 0.5F, 1F);
			}
			case HERBALIST -> {
				if (random.nextInt(2) == 0)
					l.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.8, getZ(), 2, 0.3, 0.2, 0.3, 0);
				swing(InteractionHand.MAIN_HAND);
				for (SettlerEntity sick : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(4), e -> e != this && e.ill())) {
					getLookControl().setLookAt(sick);
					if (random.nextInt(6) == 0) {
						Resident x = sick.resident();
						if (x != null) {
							x.sick = -1;
							SettlementData.get(l).changed();
						}
						sick.setState(ILL, false);
						l.sendParticles(ParticleTypes.HAPPY_VILLAGER, sick.getX(), sick.getY() + 0.8, sick.getZ(), 10, 0.4, 0.4, 0.4, 0);
						say("Ось тобі зілля — до ранку як рукою зніме.");
						sick.lastSay = -1000;
						sick.say("Ой, дякую, полегшало...");
					} else if (random.nextInt(3) == 0)
						say(new String[] {"Пий оцей узвар, по ложці...", "Поклади на груди — і спи.", "Від пристріту поможе, побачиш."}[random.nextInt(3)]);
					break;
				}
			}
			case INNKEEPER -> {
				// що в руках і на шинквасі — див. BarWork (щотіку)
			}
			case HOSTLER -> {
				// доглядає коней: підкликає до тину, годує сіном, чистить, гладить
				List<net.minecraft.world.entity.animal.horse.AbstractHorse> hs = l.getEntitiesOfClass(net.minecraft.world.entity.animal.horse.AbstractHorse.class,
						getBoundingBox().inflate(10, 3, 10), x -> !x.isVehicle() && (!(x instanceof PostHorseEntity ph) || ph.home()));
				if (hs.isEmpty())
					break;
				net.minecraft.world.entity.animal.horse.AbstractHorse hr = hs.get(Math.floorMod(seed() + (int) (l.getGameTime() / 600), hs.size()));
				getLookControl().setLookAt(hr);
				if (hr.distanceToSqr(this) > 5) {
					if (random.nextInt(2) == 0)
						hr.getNavigation().moveTo(getX(), getY(), getZ(), 0.9);
					if (random.nextInt(5) == 0 && hr.hasCustomName())
						say(hr.getCustomName().getString() + "! Ходи-но сюди, ходи...");
					if (random.nextInt(5) == 0)
						say(new String[] {"Гнідий! Ходи-но сюди, ходи...", "Ну, сивко, до мене!", "Цок-цок-цок... іди, дам сінця."}[random.nextInt(3)]);
				} else {
					swing(random.nextBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
					hr.getLookControl().setLookAt(this);
					if (random.nextInt(2) == 0) {
						hr.playSound(SoundEvents.HORSE_EAT, 0.6F, 1F);
						l.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.WHEAT)), hr.getX(), hr.getEyeY() - 0.3,
								hr.getZ(), 4, 0.15, 0.1, 0.15, 0.02);
					} else
						hr.playSound(SoundEvents.HORSE_BREATHE, 0.5F, 1F);
					if (random.nextInt(4) == 0)
						l.sendParticles(ParticleTypes.HEART, hr.getX(), hr.getEyeY() + 0.3, hr.getZ(), 1, 0.2, 0.1, 0.2, 0);
					if (random.nextInt(6) == 0)
						say(new String[] {"Ось так, ось так, красеню...", "Гриву розчешемо — будеш як у пана.", "Попий водички, попий."}[random.nextInt(3)]);
				}
			}
			case PRIEST -> {
				if (random.nextInt(4) == 0)
					playSound(SoundEvents.BOOK_PAGE_TURN, 0.5F, 1F);
			}
			default -> {
			}
		}
	}

	// ------------------------------------------------------------------ тік

	@Override
	public void aiStep() {
		updateSwingTime();
		super.aiStep();
	}

	/** Двері, які цей житель відчинив дорогою (зачинить, коли пройде і в проході нікого). */
	private final java.util.Set<BlockPos> openedDoors = new java.util.HashSet<>();

	/**
	 * Двері відчиняються заздалегідь — щойно вони на шляху за 2–3 кроки (ванільна ціль відчиняє, лише як мов уперся,
	 * тож біля церковних дверей люди тупцювали). Зачиняються за собою, коли в дверях уже нікого.
	 */
	private void doors() {
		net.minecraft.world.level.pathfinder.Path path = getNavigation().getPath();
		if (path != null && !path.isDone()) {
			int from = Math.max(0, path.getNextNodeIndex() - 1), to = Math.min(path.getNodeCount(), path.getNextNodeIndex() + 3);
			for (int i = from; i < to; i++) {
				BlockPos np = path.getNodePos(i);
				BlockState st = level().getBlockState(np);
				if (st.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock) {
					if (np.distToCenterSqr(getX(), getY() + 0.5, getZ()) > 5)
						continue;
					if (!st.getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN)) {
						// як гравець: стулка відходить від того, хто відчиняє
						Direction d = getDirection();
						if (st.getValue(net.minecraft.world.level.block.FenceGateBlock.FACING) == d.getOpposite())
							st = st.setValue(net.minecraft.world.level.block.FenceGateBlock.FACING, d);
						level().setBlock(np, st.setValue(net.minecraft.world.level.block.FenceGateBlock.OPEN, true), 10);
						level().playSound(null, np, SoundEvents.FENCE_GATE_OPEN, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1F);
						swing(InteractionHand.MAIN_HAND);
					}
					openedDoors.add(np.immutable());
					continue;
				}
				if (!(st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock db) || !db.type().canOpenByHand())
					continue;
				if (np.distToCenterSqr(getX(), getY() + 0.5, getZ()) > 10)
					continue;
				if (!db.isOpen(st))
					db.setOpen(this, level(), st, np, true);
				openedDoors.add(np.immutable());
			}
		}
		if (openedDoors.isEmpty())
			return;
		java.util.Iterator<BlockPos> it = openedDoors.iterator();
		while (it.hasNext()) {
			BlockPos d = it.next();
			BlockState st = level().getBlockState(d);
			if (st.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock) {
				// хвіртку — зачинити, щойно пройшов: щоб кури й худоба не розбіглися
				if (d.distToCenterSqr(getX(), getY() + 0.5, getZ()) < 3.2)
					continue;
				if (!level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(d)).isEmpty())
					continue;
				if (st.getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN)) {
					level().setBlock(d, st.setValue(net.minecraft.world.level.block.FenceGateBlock.OPEN, false), 10);
					level().playSound(null, d, SoundEvents.FENCE_GATE_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1F);
				}
				it.remove();
				continue;
			}
			if (!(st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock db)) {
				it.remove();
				continue;
			}
			if (d.distToCenterSqr(getX(), getY() + 0.5, getZ()) < 7)
				continue;
			// у проході хтось є — хай ще постоять відчинені
			if (!level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(d).inflate(1.2, 0, 1.2)).isEmpty())
				continue;
			// церква під час служби й шинок удень стоять відчинені
			if (db.isOpen(st) && !keepOpen(d))
				db.setOpen(this, level(), st, d, false);
			it.remove();
		}
	}

	private boolean keepOpen(BlockPos d) {
		if (!(level() instanceof ServerLevel sl))
			return false;
		Settlement s = settlement();
		if (s == null)
			return false;
		int h = Village.hour(sl);
		for (Building b : s.buildings)
			if ((b.type() == BuildingType.SHRINE && Village.isHoly(sl, s.culture) && h >= 6 && h < 11 || b.type() == BuildingType.TAVERN && h >= 9 && h < 21) && b.box().isInside(d))
				return true;
		return false;
	}

	/** У дверях люди не розштовхують одне одного (інакше двоє застрягають у проході). */
	@Override
	protected void doPush(Entity e) {
		if (e instanceof SettlerEntity && (inDoor(blockPosition()) || inDoor(e.blockPosition())))
			return;
		super.doPush(e);
	}

	private boolean standsInDoor() {
		return level().getBlockState(blockPosition()).getBlock() instanceof net.minecraft.world.level.block.DoorBlock;
	}

	private boolean inDoor(BlockPos p) {
		for (BlockPos q : new BlockPos[] {p, p.north(), p.south(), p.east(), p.west()})
			if (level().getBlockState(q).getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
				return true;
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			// startRiding на клієнті ставить позу «стоячи», а сервер її вже не перешле (у нього вона й так «лежачи») —
			// через це тіло несли й клали сторч. Тіло завжди лежить.
			if (corpse() && getPose() != Pose.SLEEPING)
				setPose(Pose.SLEEPING);
			return;
		}
		if (speechEnd > 0 && level().getGameTime() > speechEnd) {
			speechEnd = 0;
			entityData.set(DATA_SPEECH, "");
		}
		if (WaysideResidents.owns(this)) {
			doors();
			WaysideResidents.tick(this, (ServerLevel) level());
			return;
		}
		if (Story.owns(this)) {
			doors();
			Story.tick(this, (ServerLevel) level());
			return;
		}
		if (tickCount % 20 == 7)
			smallTalk();
		if (tickCount % 10 == 3 && settlementId >= 0) {
			Settlement fs = settlement();
			if (fs != null) {
				Meets.tick(this, fs, (ServerLevel) level());
				if (tickCount % 100 == 3)
					Meets.parentWatch(this, fs, (ServerLevel) level());
			}
		}
		if (ViyStory.isPannochka(this)) {
			ViyStory.tickPannochka(this);
			return;
		}
		tickSocial((ServerLevel) level());
		if (Ghosts.isGhost(this)) {
			Ghosts.tickGhost(this);
			return;
		}
		if (fiery()) {
			Perelesnyk.tickHusband(this);
			return;
		}
		if (corpse > 0) {
			corpseTick();
			return;
		}
		if (brawl != null)
			brawlTick();
		if (stoop > 0)
			stoopTick();
		else if (tickCount % 5 == 0)
			carryDuty();
		if (tickCount % 2 == 0)
			doors();
		if (tipsy() && tickCount % 12 == 0 && onGround() && getDeltaMovement().horizontalDistanceSqr() > 0.001 && !isPassenger())
			setDeltaMovement(getDeltaMovement().add((random.nextDouble() - 0.5) * 0.18, 0, (random.nextDouble() - 0.5) * 0.18));
		if (talkTicks > 0 && --talkTicks == 0)
			workTalk = false;
		if (fearTicks > 0)
			fearTicks--;
		if (emotionTicks > 0 && --emotionTicks == 0)
			entityData.set(DATA_EMOTION, 0);
		if (emotion() != 0 && tickCount % 15 == 0 && level() instanceof ServerLevel esl) {
			var part = Emotions.particle(emotion());
			if (part != null)
				esl.sendParticles(part, getX(), getEyeY() + (emotion() == Emotions.CRY ? -0.1 : 0.5), getZ(), 1, 0.2, 0.1, 0.2, 0);
		}
		if (trader != null && (!trader.isAlive() || trader.distanceToSqr(this) > 64))
			setTradingPlayer(null);
		if (Travelers.isTraveler(this) && !isPassenger() && BridgeStyles.stall(this, (ServerLevel) level(), false)) {
			getNavigation().stop();
			setDeltaMovement(0, getDeltaMovement().y, 0);
			return;
		}
		Travelers.tick(this);
		PostStations.tickKeeper(this);
		Fairs.tickNpc(this);
		Kibitky.tickNpc(this);
		Farms.tickNpc(this);
		VillageMice.tickNpc(this);
		Bandits.tickNpc(this);
		Ghosts.tickNpc(this);
		Ships.tickNpc(this);
		CityEvents.tickNpc(this);
		CityWatch.tickNpc(this);
		if (greetTicks > 0 && --greetTicks == 0 && activity() == GREET)
			act(IDLE);
		if (tickCount % 20 == 0 && awake() && trader == null)
			greet();
		if (tickCount % 600 == 0 && wanderer && !Travelers.isTraveler(this) && settlement() == null)
			discard();
		if (tickCount % 40 == 0 && !wanderer && settlementId >= 0) {
			Resident gone = resident();
			if (gone != null && gone.dead) {
				Settlement gs = settlement();
				if (gone.diedDay >= 0 || gs != null && !blockPosition().closerThan(gs.center, gs.radius + 4))
					discard();
			}
		}
		if (wanderer && exitPos != null && tickCount % 20 == 0 && (Village.day(level()) > campDay || chumakLeaving) && blockPosition().closerThan(exitPos, 4))
			leaveWorld();
		if (offers != null && tickCount % 24000 == 0) {
			Settlement town = settlement();
			if (town != null && town.city())
				for (MerchantOffer offer : offers)
					offer.resetUses();
		}
	}

	/** Загублене маля (квест для гравця) — батьки його не шукають самі. */
	boolean lostChild() {
		return lost != null;
	}

	void setLost(@Nullable BlockPos p) {
		lost = p;
	}

	private void leaveWorld() {
		// поруч гравець — валка не зникає за селом, а справді їде шляхом до наступного селища
		if (profession() == Profession.CHUMAK && cart != null && level() instanceof ServerLevel sl1 && sl1.getNearestPlayer(this, 96) != null
				&& sl1.getEntity(cart) instanceof CartEntity ce && ce.hasOx()) {
			SettlementData data = SettlementData.get(sl1);
			Settlement from = settlement();
			Settlement to = from == null ? null : Caravans.nextStop(data, from, getPersistentData().getInt("MOFrom") - 1);
			int[] rd = to == null ? null : Roads.roadBetween(data, from, to, ce.blockPosition());
			if (rd != null) {
				hitchTo(to, from, Village.day(sl1));
				ce.setRoad(rd[0], rd[1], rd[2]);
				if (getVehicle() != ce)
					startRiding(ce, true);
				return;
			}
		}
		if (profession() == Profession.CHUMAK && level() instanceof ServerLevel sl0)
			Caravans.departed(sl0, this);
		if (cart != null && level() instanceof ServerLevel sl) {
			Entity c = sl.getEntity(cart);
			if (c != null)
				c.discard();
		}
		discard();
	}

	/** Вітається з гравцем, що підійшов. */
	private void greet() {
		Player p = level().getNearestPlayer(this, 4);
		if (p == null || p.isSpectator() || !(p instanceof ServerPlayer sp))
			return;
		long now = level().getGameTime();
		if (p.getUUID().equals(lastGreeted) && now - lastGreetTime < 3000)
			return;
		lastGreeted = p.getUUID();
		lastGreetTime = now;
		Settlement s = settlement();
		int rep = s == null ? 0 : s.rep(p.getUUID());
		getLookControl().setLookAt(p);
		if (activity() != SLEEP && activity() != PRAY && !isPassenger()) {
			act(GREET);
			greetTicks = 62;
		}
		speak(Dialogue.greeting(this, sp, s, rep));
	}

	// ------------------------------------------------------------------ розмова й торгівля

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive())
			return InteractionResult.PASS;
		if (WaysideResidents.owns(this)) {
			if (player instanceof ServerPlayer server)
				WaysideResidents.talk(this, server);
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (Story.owns(this)) {
			if (player instanceof ServerPlayer server)
				Story.talk(this, server);
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (!level().isClientSide && ViyStory.isPannochka(this))
			return ViyStory.interactPannochka(this, player);
		if (ghost())
			return level().isClientSide ? InteractionResult.SUCCESS : Ghosts.interact(this, player);
		if (fiery())
			return level().isClientSide ? InteractionResult.SUCCESS : Perelesnyk.interactHusband(this, player);
		if (corpse > 0) {
			if (!level().isClientSide)
				player.displayClientMessage(Component.literal("§7Тут лежить " + personName() + ". Царство небесне."), true);
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (level().isClientSide)
			return InteractionResult.SUCCESS;
		ServerPlayer sp = (ServerPlayer) player;
		if (PostStations.deliver(sp, this))
			return InteractionResult.CONSUME;
		if (CityQuests.interact(sp, this))
			return InteractionResult.CONSUME;
		if (CityWatch.interact(sp, this))
			return InteractionResult.CONSUME;
		Settlement s = settlement();
		int rep = s == null ? 0 : s.rep(sp.getUUID());
		if (s != null && child() && Festivals.treatCaroler(sp, this, s, SettlementData.get(sp.serverLevel())))
			return InteractionResult.CONSUME;
		if (ill() && s != null) {
			ItemStack held = sp.getMainHandItem();
			boolean cure = held.is(Items.HONEY_BOTTLE) || held.is(HomeContent.herbBundle) || held.is(Items.MILK_BUCKET) || held.is(Items.POTION) || held.is(Items.SUSPICIOUS_STEW)
					|| held.is(Items.GLOW_BERRIES);
			if (!cure) {
				sp.displayClientMessage(Component.literal("§7" + personName() + " хворіє: кашляє, лежить. Мед, трави чи молоко — може, полегшає."), true);
				return InteractionResult.CONSUME;
			}
			if (!sp.getAbilities().instabuild)
				held.shrink(1);
			Resident x = resident();
			if (x != null)
				x.sick = -1;
			setState(ILL, false);
			s.addRep(sp.getUUID(), 6);
			SettlementData.get(sp.serverLevel()).changed();
			((ServerLevel) level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.8, getZ(), 12, 0.4, 0.4, 0.4, 0);
			sp.displayClientMessage(Component.literal("§a" + personName() + ": «Дай тобі Боже здоров'я, добра людино... Уже легше.»"), false);
			return InteractionResult.CONSUME;
		}
		if (isSleeping() || getPose() == Pose.SLEEPING) {
			sp.displayClientMessage(Component.literal("§7" + personName() + " спить. Хай собі спить."), true);
			return InteractionResult.CONSUME;
		}
		if (rep <= -60 && !wanderer) {
			sp.displayClientMessage(Component.literal("§c" + personName() + ": «Геть від мене, ворогу! Люди, рятуйте!»"), true);
			fearTicks = 200;
			return InteractionResult.CONSUME;
		}
		if (trader != null && trader != player) {
			sp.displayClientMessage(Component.literal("§7" + personName() + " зараз зайнятий."), true);
			return InteractionResult.CONSUME;
		}
		talkTicks = 400;
		// хто при роботі (коваль біля ковадла, гончар...) — відповідає, не кидаючи справи й не обертаючись
		Plan cur = currentPlan();
		workTalk = cur != null && (cur.act == WORK || cur.act == COOK || cur.act == SPIN) && schedule != null && schedule.arrived
				&& distanceToSqr(cur.pos.getX() + 0.5, cur.pos.getY(), cur.pos.getZ() + 0.5) < 6;
		if (!workTalk)
			getNavigation().stop();
		if (!workTalk && isPassenger() && activity() != SIT && !(getVehicle() instanceof ShipEntity) && !(getVehicle() instanceof TravelerHorseEntity))
			stopRiding();
		Dialogue.open(sp, this);
		return InteractionResult.CONSUME;
	}

	void keepTalking() {
		talkTicks = 400;
	}

	void stopTalking() {
		talkTicks = 0;
		workTalk = false;
	}

	/** Розмова не відриває від роботи (див. mobInteract). */
	private boolean workTalk;

	public boolean talksAtWork() {
		return workTalk && talkTicks > 0;
	}

	public void openTradeFor(ServerPlayer player) {
		if (!isAlive() || player.distanceToSqr(this) > 64 || trader != null && trader != player)
			return;
		Settlement s = settlement();
		if (s != null && s.city()) {
			Trades.applyRep(getOffers(), s.rep(player.getUUID()));
			setTradingPlayer(player);
			openTradingScreen(player, Component.literal(personName() + " — " + title()), 1);
		} else {
			VillageMarket.open(player, this);
		}
	}

	public boolean canTrade() {
		return !child() && !getOffers().isEmpty();
	}

	@Override
	public void setTradingPlayer(@Nullable Player player) {
		trader = player;
	}

	@Nullable
	@Override
	public Player getTradingPlayer() {
		return trader;
	}

	@Override
	public MerchantOffers getOffers() {
		if (offers == null) {
			offers = new MerchantOffers();
			Trades.fill(offers, culture(), profession(), random);
			WitchHunt.trades(this, offers);
		}
		if (!level().isClientSide() && profession() == Profession.SMITH)
			Trades.stockHorseshoes(offers);
		return offers;
	}

	@Override
	public void overrideOffers(MerchantOffers offers) {
		this.offers = offers;
	}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		offer.increaseUses();
		ambientSoundTime = -getAmbientSoundInterval();
		playSound(SoundEvents.VILLAGER_YES, 1F, child() ? 1.5F : female() ? 1.2F : 0.95F);
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
	}

	@Override
	public int getVillagerXp() {
		return 0;
	}

	@Override
	public void overrideXp(int xp) {
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return SoundEvents.VILLAGER_YES;
	}

	@Override
	public boolean isClientSide() {
		return level().isClientSide;
	}

	// ------------------------------------------------------------------ звуки, шкода, смерть

	@Nullable
	@Override
	protected SoundEvent getAmbientSound() {
		if (isSleeping() || getPose() == Pose.SLEEPING)
			return null;
		return random.nextInt(4) == 0 ? SoundEvents.VILLAGER_AMBIENT : null;
	}

	@Override
	public float getVoicePitch() {
		return (child() ? 1.5F : female() ? 1.25F : 0.9F) + (random.nextFloat() - 0.5F) * 0.1F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VILLAGER_DEATH;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (corpse > 0)
			return false;
		if (!level().isClientSide && source.getEntity() instanceof net.minecraft.server.level.ServerPlayer wsp && WitchHunt.struck(this, wsp))
			return false;
		if (ghost() || Ghosts.isGhost(this)) {
			if (!level().isClientSide && source.getEntity() instanceof Player p)
				p.displayClientMessage(Component.literal("§7Рука проходить крізь холодне марево..."), true);
			return false;
		}
		if (!level().isClientSide && (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING))) {
			// заспавнився в стіні чи затиснуло — вилазимо на вільне місце, а не задихаємось
			if (isPassenger())
				stopRiding();
			BlockPos free = freeSpotNear(blockPosition(), 4);
			if (free != null)
				moveTo(free.getX() + 0.5, free.getY(), free.getZ() + 0.5, getYRot(), 0);
			return false;
		}
		boolean r = super.hurt(source, amount);
		if (r && !level().isClientSide && source.getEntity() instanceof Player && !Bandits.isBandit(this) && !Ships.isPirate(this)) {
			Emotions.around((ServerLevel) level(), blockPosition(), 6, Emotions.ANGER, 160);
			feel(Emotions.ANGER, 240);
		}
		if (r && !level().isClientSide) {
			leaveSpot();
			fearTicks = 200;
			setTradingPlayer(null);
		}
		return r;
	}

	@Override
	public void die(DamageSource source) {
		if (corpse > 0)
			return;
		if (CityWatch.isGuard(this))
			CityWatch.died(this);
		if (level() instanceof ServerLevel sl0 && !wanderer && settlement() != null) {
			// тіло не зникає: падає й лежить; хтось почує крик і прибіжить
			if (net.minecraftforge.common.ForgeHooks.onLivingDeath(this, source))
				return;
			say(female() ? "А-а-а-а!.. Люди-и!.." : "А-а-а!..");
			sl0.playSound(null, blockPosition(), SoundEvents.VILLAGER_DEATH, SoundSource.NEUTRAL, 1.4F, female() ? 1.25F : 0.85F);
			mourn(sl0);
			Ghosts.died(sl0, this, source);
			becomeCorpse(1);
			return;
		}
		super.die(source);
	}

	/** Загинув: запис у літописі села, жалоба, страх у сусідів. */
	private void mourn(ServerLevel sl) {
		if (wanderer)
			return;
		SettlementData data = SettlementData.get(sl);
		Settlement s = data.byId(settlementId);
		if (s == null)
			return;
		Resident r = s.resident(getUUID());
		if (r != null) {
			r.dead = true;
			r.sick = -1;
			if (r.diedDay < 0) {
				r.diedDay = Village.day(sl);
				r.grave = Fate.pickGrave(sl, s);
			}
		}
		s.prosperity = Math.max(0, s.prosperity - 10);
		data.changed();
		Growth.announce(sl, s, "§c" + personName() + " з " + s.kindOf() + " " + s.name + " загину" + (female() ? "ла" : "в") + ". " + s.Kind() + " в жалобі" + (r != null && r.grave != null ? "; завтра зранку похорон." : "."));
		for (SettlerEntity kin : sl.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(64), x -> x != this && x.settlementId == settlementId && x.home == home))
			kin.feel(Emotions.CRY, 1200);
		List<SettlerEntity> near = sl.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(16));
		for (SettlerEntity e : near)
			e.fearTicks = 300;
	}

	// ------------------------------------------------------------------ тіло

	/** 0 — живий; 1 — лежить, де впав; 2 — несуть додому; 3 — лежить удома; 4 — несуть на цвинтар; 5 — біля могили. */
	private int corpse;
	@Nullable
	private UUID bearer;
	@Nullable
	private UUID failedBearer;
	private long bearerRetryAfter;
	private int bearerStall;
	private double bearerDistance=Double.MAX_VALUE;

	public boolean corpse() {
		return level().isClientSide ? entityData.get(DATA_CORPSE) > 0 : corpse > 0;
	}

	/** Людина померла: тіло лишається (у ліжку — так і лежить), а не зникає. */
	void becomeCorpse(int stage) {
		if (corpse == 0 && level() instanceof ServerLevel sl)
			Gossip.witness(sl, position(), 40, "dead:" + getUUID(), "Ой лихо... " + personName() + (female() ? " померла" : " помер") + ". Царство небесне...", Gossip.SAD);
		corpse = stage;
		entityData.set(DATA_CORPSE, stage);
		setNoAi(true);
		getNavigation().stop();
		setHealth(getMaxHealth());
		setInvulnerable(true);
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		setTradingPlayer(null);
		act(IDLE);
		if (stage != 3 || !isSleeping()) {
			if (isPassenger())
				stopRiding();
			if (isSleeping())
				stopSleeping();
			setPose(Pose.SLEEPING);
		}
		setDeltaMovement(0, getDeltaMovement().y, 0);
		bearer = null;
		if (stage == 3)
			placeCandle();
		pickBearer();
	}

	/** Хто понесе: свій (дорослий чоловік із родини), а ні — найближчий дорослий сусід. */
	private void pickBearer() {
		if (!(level() instanceof ServerLevel l))
			return;
		SettlerEntity best = null;
		double bd = Double.MAX_VALUE;
		for (SettlerEntity x : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(192, 32, 192), x -> x != this && x.settlementId == settlementId && !x.corpse()
				&& !x.child() && !x.ill() && x.trader==null && x.talkTicks<=0 && !x.wanderer && !x.drives() && x.getFirstPassenger() == null && x.isAlive()
				&& (!x.getUUID().equals(failedBearer)||l.getGameTime()>=bearerRetryAfter))) {
			double d = x.distanceToSqr(this) * (x.home == home ? 0.25 : 1) * (x.female() ? 1.6 : 1) * (x.profession() == Profession.PRIEST ? 4 : 1);
			if (d < bd) {
				bd = d;
				best = x;
			}
		}
		bearer = best == null ? null : best.getUUID();
		bearerDistance=Double.MAX_VALUE;
		bearerStall=0;
		if (best != null && best.schedule != null)
			best.schedule.replanSoon();
		if (best != null && corpse == 1) {
			best.say(best.home == home ? "Ой, лишенько!.. " + personName() + "!.." : "Люди! Сюди! " + personName() + " лежить!..");
			best.feel(Emotions.CRY, 900);
		}
	}

	/** Чи сьогодні похорон цієї людини, і вже час нести. */
	boolean funeralNow(ServerLevel l) {
		Settlement s = settlement();
		Resident f = s == null ? null : Fate.funeral(l, s);
		int h = Village.hour(l);
		return f != null && f.uuid.equals(getUUID()) && h >= 10 && h < 13;
	}

	/** Куди несуть тіло: додому — чи на цвинтар, до могили. */
	@Nullable
	BlockPos carryGoal(ServerLevel l) {
		Settlement s = settlement();
		if (s == null)
			return null;
		if (corpse == 4) {
			Resident r = s.resident(getUUID());
			return r == null || r.grave == null ? null : r.grave.relative(Fate.toMound(s)).relative(Fate.side(s).getOpposite());
		}
		Building hb = wakeBuilding(s, home);
		if (hb == null)
			return s.square();
		BlockPos bn = bier(l);
		return bn != null ? bn : Village.inside(hb, s.culture);
	}

	/** На що покласти тіло вдома: лава, а нема — стіл чи ліжко (не на долівку). */
	@Nullable
	BlockPos bier(ServerLevel l) {
		Settlement s = settlement();
		Building hb = s == null ? null : wakeBuilding(s, home);
		if (hb == null)
			return null;
		net.minecraft.world.level.levelgen.structure.BoundingBox bb = hb.box();
		BlockPos best = null;
		int rank = 9;
		for (BlockPos q : BlockPos.betweenClosed(bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), Math.min(bb.maxY(), bb.minY() + 4), bb.maxZ())) {
			BlockState st = l.getBlockState(q);
			int r = st.is(DecorBlocks.LAVA) ? 0 : st.is(DecorBlocks.STIL) ? 1 : st.getBlock() instanceof BedBlock ? 2 : 9;
			if (r >= rank || !l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty())
				continue;
			// хтось уже лежить
			if (!l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(q).inflate(0.3, 1, 0.3), x -> x != this && x.corpse()).isEmpty())
				continue;
			rank = r;
			best = q.immutable();
		}
		return best;
	}

	/**
	 * Де лежить покійник до похорону: у своїй хаті. Коваль, мельник, шинкар живуть при майстерні — їх несуть не до
	 * ковадла чи жорен, а до церкви (як годиться самотньому); нема церкви — на майдан.
	 */
	@Nullable
	static Building wakeBuilding(Settlement s, int home) {
		Building hb = s.building(home);
		if (hb != null && Village.isHouse(hb.type()))
			return hb;
		return s.building(s.find(BuildingType.SHRINE));
	}

	private void corpseTick() {
		entityData.set(DATA_CORPSE, corpse);
		if (!isSleeping() && getPose() != Pose.SLEEPING)
			setPose(Pose.SLEEPING);
		if (!isPassenger() && onGround())
			setDeltaMovement(0, getDeltaMovement().y, 0);
		if (tickCount % 20 != 0 || !(level() instanceof ServerLevel l))
			return;
		Settlement st0 = settlement();
		Resident me0 = st0 == null ? null : st0.resident(getUUID());
		if (me0 != null && me0.buried) {
			removeCandle();
			discard();
			return;
		}
		if ((corpse == 2 || corpse == 4) && !isPassenger() && !beingMoved(l))
			corpse = corpse == 2 ? 1 : 3;
		SettlerEntity b = bearer != null && l.getEntity(bearer) instanceof SettlerEntity x && x.isAlive() && !x.corpse() ? x : null;
		if (b == null && corpse != 5 && tickCount % 100 == 0)
			pickBearer();
		if(b!=null && !isPassenger() && !beingMoved(l) && (corpse==1 || corpse==3 && funeralNow(l))) {
			double distance=b.distanceToSqr(this);
			bearerStall=distance<bearerDistance-0.25?0:bearerStall+1;
			bearerDistance=distance;
			// Не тримаємо тіло назавжди за одним сусідом, який не зміг знайти прохід.
			if(bearerStall>=60) {
				failedBearer=b.getUUID();
				bearerRetryAfter=l.getGameTime()+600;
				pickBearer();
			}
		}
		if (tickCount % 60 == 0)
			l.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, getX(), getY() + 0.3, getZ(), 1, 0.2, 0.05, 0.2, 0.005);
	}

	/** Чи тіло зараз у руках носія, що нахилився (підіймає чи кладе). */
	private boolean beingMoved(ServerLevel l) {
		return bearer != null && l.getEntity(bearer) instanceof SettlerEntity b && b.lifting == this && b.stoop > 0;
	}

	public int corpseStage() {
		return corpse;
	}

	// свічка біля тіла вдома (запалена, поки лежить у хаті)
	@Nullable
	private BlockPos candle;

	private void placeCandle() {
		if (!(level() instanceof ServerLevel l) || candle != null)
			return;
		BlockPos at = blockPosition();
		for (BlockPos q : new BlockPos[] {at.north(), at.south(), at.east(), at.west(), at.north().east(), at.south().west()}) {
			BlockState st = l.getBlockState(q);
			if (st.isAir() && l.getBlockState(q.below()).isFaceSturdy(l, q.below(), Direction.UP)) {
				l.setBlock(q, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true), 3);
				candle = q;
				return;
			}
		}
	}

	void removeCandle() {
		if (candle != null && level() instanceof ServerLevel l && l.isLoaded(candle) && l.getBlockState(candle).getBlock() instanceof net.minecraft.world.level.block.CandleBlock)
			l.setBlock(candle, Blocks.AIR.defaultBlockState(), 3);
		candle = null;
	}

	// ---- носій: нахилитися, підняти, нести на руках, опустити
	private int stoop, stoopMax;
	@Nullable
	private SettlerEntity lifting;
	private boolean lowering;
	/** liftFrom — де був пояс тіла на початку; liftTo — куди лягають ступні; liftYaw0 → liftYaw — поворот тіла. */
	private Vec3 liftFrom = Vec3.ZERO, liftTo = Vec3.ZERO;
	private float liftYaw, liftYaw0;

	/** Напрям від ступнів до голови для тіла, що лежить з поворотом yaw (так його малює ванільний рендер сну). */
	private static Vec3 headDir(float yaw) {
		double f = yaw * Mth.DEG_TO_RAD;
		return new Vec3(-Math.cos(f), 0, Math.sin(f));
	}

	/** Пояс лежачого тіла — на 0,8 блока від ступнів до голови. За нього й беруть, і довкола нього повертають. */
	static Vec3 waist(Vec3 feet, float yaw) {
		return feet.add(headDir(yaw).scale(0.8));
	}

	static Vec3 waist(SettlerEntity c) {
		return waist(c.position(), c.yBodyRot);
	}

	/** Де стати, щоб підняти тіло за пояс: збоку від нього, а не біля ніг. */
	BlockPos besideWaist(SettlerEntity c) {
		Vec3 w = waist(c), h = headDir(c.yBodyRot);
		for (int side : new int[] {1, -1}) {
			BlockPos q = BlockPos.containing(w.x + h.z * side * 0.95, c.getY() + 0.3, w.z - h.x * side * 0.95);
			if (walkable(level(), q) && walkable(level(), q.above()))
				return q;
		}
		return BlockPos.containing(w.x, c.getY() + 0.3, w.z);
	}

	/** Лежаче тіло малюється ногами в точці сутності, головою — у бік (-cos R, sin R). */
	static float lieYaw(double vx, double vz) {
		return (float) Math.toDegrees(Math.atan2(vz, -vx));
	}

	/** Де лежить тіло на руках: перед носієм, упоперек, посередині. */
	private Vec3 armsPos() {
		float th = yBodyRot * Mth.DEG_TO_RAD;
		double fx = -Mth.sin(th), fz = Mth.cos(th), vx = Mth.cos(th), vz = Mth.sin(th);
		return new Vec3(getX() + fx * 0.5 - vx * 0.8, getY() + 0.88, getZ() + fz * 0.5 - vz * 0.8);
	}

	private float armsYaw() {
		float th = yBodyRot * Mth.DEG_TO_RAD;
		return lieYaw(Mth.cos(th), Mth.sin(th));
	}

	private void lift(SettlerEntity c, String line) {
		getNavigation().stop();
		if (c.isSleeping())
			c.stopSleeping();
		c.setPose(Pose.SLEEPING);
		c.removeCandle();
		lifting = c;
		lowering = false;
		liftYaw = liftYaw0 = c.yBodyRot;
		liftFrom = waist(c.position(), liftYaw);
		stoop = stoopMax = 44;
		entityData.set(DATA_STOOP, stoopMax);
		say(line);
	}

	private void lower(SettlerEntity c, Vec3 to, float yaw, int stage, int ticks) {
		getNavigation().stop();
		c.stopRiding();
		c.corpse = stage;
		lifting = c;
		lowering = true;
		liftYaw0 = c.yBodyRot;
		liftFrom = waist(c.position(), liftYaw0);
		liftTo = to;
		liftYaw = yaw;
		stoop = stoopMax = ticks;
		entityData.set(DATA_STOOP, stoopMax);
	}

	private static Vec3 ease(Vec3 a, Vec3 b, double u) {
		u = Mth.clamp(u, 0, 1);
		return a.lerp(b, u * u * (3 - 2 * u));
	}

	private void stoopTick() {
		SettlerEntity c = lifting;
		getNavigation().stop();
		setDeltaMovement(0, getDeltaMovement().y, 0);
		act(lowering ? LAY : STOOP);
		if (c == null || !c.isAlive() || !c.corpse()) {
			stoop = 0;
			lifting = null;
			return;
		}
		Vec3 cw = waist(c);
		getLookControl().setLookAt(cw.x, c.getY() + 0.2, cw.z);
		stoop--;
		double k = 1 - stoop / (double) stoopMax;
		if (!lowering) {
			// спершу нахилився, підхопив — і помалу звів на руки
			// спершу нахилився над поясом, підхопив під спину й коліна — і помалу звів на руки, повертаючи довкола пояса
			double u = Mth.clamp((k - 0.3) / 0.7, 0, 1);
			u = u * u * (3 - 2 * u);
			float yw = Mth.rotLerp((float) u, liftYaw0, armsYaw());
			Vec3 w = liftFrom.lerp(waist(armsPos(), armsYaw()), u).add(0, Math.sin(u * Math.PI) * 0.12, 0);
			Vec3 p = w.subtract(headDir(yw).scale(0.8));
			c.moveTo(p.x, p.y, p.z, yw, 0);
			c.setYHeadRot(yw);
			c.yBodyRot = yw;
			if (stoop <= 0) {
				lifting = null;
				c.startRiding(this, true);
				c.corpse = c.corpse == 1 ? 2 : 4;
				if (schedule != null)
					schedule.replanSoon();
			}
		} else {
			// обережно опускає: на долівку чи в яму
			double u = Mth.clamp(k / 0.8, 0, 1);
			u = u * u * (3 - 2 * u);
			float yw = Mth.rotLerp((float) u, liftYaw0, liftYaw);
			Vec3 w = liftFrom.lerp(waist(liftTo, liftYaw), u);
			Vec3 p = w.subtract(headDir(yw).scale(0.8));
			c.moveTo(p.x, p.y, p.z, yw, 0);
			c.setYHeadRot(yw);
			c.yBodyRot = yw;
			c.yBodyRotO = yw;
			if (stoop <= 0) {
				lifting = null;
				if (c.corpse == 3) {
					c.placeCandle();
					say("Обмили, вбрали в чисте, поклали під образами... Свічку засвітили.");
				}
				if (schedule != null)
					schedule.replanSoon();
			}
		}
	}

	/** Носій: дійшов до тіла — нахилився й підняв; доніс — обережно поклав. */
	private void carryDuty() {
		if (!(level() instanceof ServerLevel l) || stoop > 0)
			return;
		if (getFirstPassenger() instanceof SettlerEntity c && c.corpse()) {
			BlockPos to = c.carryGoal(l);
			if (to == null || c.corpse == 4 && Village.hour(l) < 11)
				return;
			if (to.distToCenterSqr(getX(), to.getY() + 0.5, getZ()) < (c.corpse == 4 ? 3.2 : 4)) {
				if (c.corpse == 4) {
					Settlement s = settlement();
					Resident r = s == null ? null : s.resident(c.getUUID());
					if (r == null || r.grave == null)
						return;
					if (Fate.pitState(s, r) < 4) {
						if (tickCount % 200 == 0)
							say("Почекаймо... ще докопують.");
						return;
					}
					// ногами до хреста, головою — від нього; опустити на дно ями
					Direction tm = Fate.toMound(s);
					BlockPos m = r.grave.relative(tm);
					Vec3 bottom = new Vec3(m.getX() + 0.5 - tm.getStepX() * 0.35, m.getY() - 2, m.getZ() + 0.5 - tm.getStepZ() * 0.35);
					lower(c, bottom, lieYaw(tm.getStepX(), tm.getStepZ()), 5, 50);
					say("Прощавай, " + c.personName() + "... Хай земля тобі буде пухом.");
				} else {
					BlockPos bn = c.bier(l);
					if (bn != null && bn.distToCenterSqr(getX(), bn.getY() + 0.5, getZ()) < 6.5) {
						// на лаву: уздовж неї (за довшим боком), пояс — посередині
						BlockState bs = l.getBlockState(bn);
						net.minecraft.world.phys.AABB sh = bs.getCollisionShape(l, bn).isEmpty() ? new net.minecraft.world.phys.AABB(0, 0, 0, 1, 0.56, 1) : bs.getCollisionShape(l, bn).bounds();
						boolean alongX = sh.getXsize() >= sh.getZsize();
						if (bs.getBlock() instanceof BedBlock)
							alongX = bs.getValue(BedBlock.FACING).getAxis() == Direction.Axis.X;
						double hx = alongX ? 1 : 0, hz = alongX ? 0 : 1;
						if (l.getBlockState(bn.relative(alongX ? Direction.WEST : Direction.NORTH)).is(bs.getBlock())) {
							hx = -hx;
							hz = -hz;
						}
						float yw = lieYaw(hx, hz);
						Vec3 w = new Vec3(bn.getX() + 0.5, bn.getY() + sh.maxY + 0.02, bn.getZ() + 0.5);
						lower(c, w.subtract(headDir(yw).scale(0.8)), yw, 3, 34);
					} else {
						float th = yBodyRot * Mth.DEG_TO_RAD;
						double fx = -Mth.sin(th), fz = Mth.cos(th), vx = Mth.cos(th), vz = Mth.sin(th);
						BlockPos fl = BlockPos.containing(getX() + fx * 0.7, getY(), getZ() + fz * 0.7);
						boolean room = walkable(l, fl);
						Vec3 floor = room ? new Vec3(getX() + fx * 0.7 - vx * 0.85, getY(), getZ() + fz * 0.7 - vz * 0.85) : new Vec3(getX() - vx * 0.85, getY(), getZ() - vz * 0.85);
						lower(c, floor, lieYaw(vx, vz), 3, 30);
					}
					Settlement ws = settlement();
					Building wb = ws == null ? null : wakeBuilding(ws, c.home);
					say(wb != null && !Village.isHouse(wb.type()) ? "Поставимо в церкві... Хай батюшка почитає над ним." : "Ось і вдома... Плачте, рідні.");
				}
				feel(Emotions.CRY, 600);
			}
			return;
		}
		if (getFirstPassenger() != null || isPassenger())
			return;
		for (SettlerEntity c : l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(2.2, 1.5, 2.2), x -> x.corpse() && getUUID().equals(x.bearer) && !x.isPassenger()
				&& waist(x).distanceToSqr(getX(), x.getY(), getZ()) < 3.6))
			if (c.corpse == 1) {
				lift(c, "Понесу додому... хай рідні попрощаються.");
				break;
			} else if (c.corpse == 3 && c.funeralNow(l)) {
				lift(c, "Час. Ногами вперед, з Богом... Тричі об поріг — щоб не вертався.");
				l.playSound(null, blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.0F, 0.55F);
				break;
			}
	}

	@Override
	protected void positionRider(Entity p, Entity.MoveFunction f) {
		if (p instanceof SettlerEntity c && c.corpse()) {
			// тіло — на руках у носія, впоперек
			Vec3 a = armsPos();
			f.accept(p, a.x, a.y, a.z);
			float yw = armsYaw();
			c.yBodyRot = yw;
			c.yBodyRotO = yw;
			c.setYRot(yw);
			c.setYHeadRot(yw);
			return;
		}
		super.positionRider(p, f);
	}

	@Nullable
	@Override
	public LivingEntity getControllingPassenger() {
		return null;
	}

	@Override
	public boolean shouldRiderSit() {
		return !(getFirstPassenger() instanceof SettlerEntity c && c.corpse());
	}

	@Override
	public boolean isPersistenceRequired() {
		return true;
	}

	// ------------------------------------------------------------------ збереження

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		if (!news.isEmpty())
			t.put("News", Gossip.save(news));
		t.putInt("Culture", entityData.get(DATA_CULTURE));
		t.putInt("Prof", entityData.get(DATA_PROF));
		t.putBoolean("Female", female());
		t.putBoolean("Child", child());
		t.putInt("Variant", variant());
		t.putBoolean("Elder", elder());
		t.putInt("Settlement", settlementId);
		t.putInt("Home", home);
		t.putInt("Bed", bedSlot);
		t.putBoolean("Wanderer", wanderer);
		t.putInt("TravelLook",travelLook());
		t.putInt("Corpse", corpse);
		if (bearer != null)
			t.putUUID("Bearer", bearer);
		if (candle != null)
			t.putLong("Candle", candle.asLong());
		t.putLong("CampDay", campDay);
		t.putInt("ArriveHour", arriveHour);
		t.putBoolean("Leaving", chumakLeaving);
		if (exitPos != null)
			t.putLong("Exit", exitPos.asLong());
		if (cart != null)
			t.putUUID("Cart", cart);
		if (offers != null)
			t.put("Offers", offers.createTag());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		Gossip.load(news, t);
		entityData.set(DATA_CULTURE, t.getInt("Culture"));
		entityData.set(DATA_PROF, t.getInt("Prof"));
		entityData.set(DATA_FEMALE, t.getBoolean("Female"));
		entityData.set(DATA_CHILD, t.getBoolean("Child"));
		entityData.set(DATA_VARIANT, t.getInt("Variant"));
		entityData.set(DATA_ELDER, t.getBoolean("Elder"));
		settlementId = t.contains("Settlement") ? t.getInt("Settlement") : -1;
		home = t.getInt("Home");
		bedSlot = t.getInt("Bed");
		wanderer = t.getBoolean("Wanderer");
		entityData.set(DATA_TRAVEL,t.getInt("TravelLook"));
		corpse = t.getInt("Corpse");
		entityData.set(DATA_CORPSE, corpse);
		bearer = t.hasUUID("Bearer") ? t.getUUID("Bearer") : null;
		candle = t.contains("Candle") ? BlockPos.of(t.getLong("Candle")) : null;
		campDay = t.getLong("CampDay");
		arriveHour = t.contains("ArriveHour") ? t.getInt("ArriveHour") : 8;
		chumakLeaving = t.getBoolean("Leaving");
		exitPos = t.contains("Exit") ? BlockPos.of(t.getLong("Exit")) : null;
		cart = t.hasUUID("Cart") ? t.getUUID("Cart") : null;
		if (t.contains("Offers"))
			offers = new MerchantOffers(t.getCompound("Offers"));
		refreshDimensions();
	}

	@Override
	public Vec3 getLeashOffset() {
		return new Vec3(0, getEyeHeight() * 0.6, getBbWidth() * 0.4);
	}

	@Override
	public boolean canBeLeashed(Player p) {
		return false;
	}

	public static boolean isSettler(LivingEntity e) {
		return e instanceof SettlerEntity;
	}
}
