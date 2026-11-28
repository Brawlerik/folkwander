package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

import java.util.UUID;

/**
 * Ручний двоколісний візок (беклог Й 71–72). Натисни — візьмешся за ручки й потягнеш (ще раз — відпустиш, і він
 * ляже ручками на землю); присядь і натисни — поклажа на 9 місць, і її видно в кузові. Візок їде слідом жорстко,
 * як на справжніх голоблях: не ковзає вбік, підстрибує на вибоїнах, колеса котяться рівно стільки, скільки проїхав.
 * Мандрівні селяни везуть такими візками на торг крам — чужого візка не відкриєш і не забереш.
 */
public class HandCartEntity extends Mob {
	public static final float PARK_TILT = 0.553F;
	/** від осі візка до того, хто тягне: перекладина ручок якраз на поясі */
	/** Візок більший за модель у 1.3 раза — справжній ручний віз, у який влазить мішок збіжжя (рендер, хітбокс, ручки). */
	public static final float SCALE = 1.3F;
	static final double REACH = 1.3 * SCALE;
	private static final EntityDataAccessor<Integer> DATA_PULLER = SynchedEntityData.defineId(HandCartEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_NPC = SynchedEntityData.defineId(HandCartEntity.class, EntityDataSerializers.BOOLEAN);
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<ItemStack>[] DATA_SHOW = new EntityDataAccessor[9];
	static {
		for (int i = 0; i < 9; i++)
			DATA_SHOW[i] = SynchedEntityData.defineId(HandCartEntity.class, EntityDataSerializers.ITEM_STACK);
	}

	final SimpleContainer cargo = new SimpleContainer(9);
	@Nullable
	private UUID pullerId, owner;
	private int orphan;
	// лише в клієнта
	private float wheelRot, wheelRotO, tilt = PARK_TILT, tiltO = PARK_TILT, spd, spdO;

	public HandCartEntity(EntityType<? extends HandCartEntity> type, Level level) {
		super(type, level);
		setMaxUpStep(1.0F);
		setPersistenceRequired();
		cargo.addListener(c -> show());
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_PULLER, -1);
		entityData.define(DATA_NPC, false);
		for (EntityDataAccessor<ItemStack> a : DATA_SHOW)
			entityData.define(a, ItemStack.EMPTY);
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

	// ------------------------------------------------------------------ поклажа, яку видно в кузові

	private void show() {
		if (level().isClientSide)
			return;
		for (int i = 0; i < 9; i++) {
			ItemStack s = cargo.getItem(i);
			if (!ItemStack.matches(s, entityData.get(DATA_SHOW[i])))
				entityData.set(DATA_SHOW[i], s.copy());
		}
	}

	public ItemStack shown(int i) {
		return entityData.get(DATA_SHOW[i]);
	}

	public SimpleContainer cargo() {
		return cargo;
	}

	// ------------------------------------------------------------------ хто тягне

	public boolean pulled() {
		return entityData.get(DATA_PULLER) >= 0;
	}

	public boolean npc() {
		return entityData.get(DATA_NPC);
	}

	/** Візок мандрівного селянина: лише він його тягне, ніхто інший не відкриє. */
	void setOwner(UUID u) {
		owner = u;
		entityData.set(DATA_NPC, u != null);
	}

	@Nullable
	public Entity puller() {
		int id = entityData.get(DATA_PULLER);
		return id < 0 ? null : level().getEntity(id);
	}

	public boolean pulledBy(Entity e) {
		return entityData.get(DATA_PULLER) == e.getId();
	}

	void attach(Entity e) {
		pullerId = e.getUUID();
		entityData.set(DATA_PULLER, e.getId());
		playSound(SoundEvents.WOOD_STEP, 0.8F, 0.8F);
	}

	void release() {
		if (pullerId == null && !pulled())
			return;
		pullerId = null;
		entityData.set(DATA_PULLER, -1);
		playSound(SoundEvents.WOOD_PLACE, 0.7F, 0.9F);
	}

	// ------------------------------------------------------------------ рух

	@Override
	public void aiStep() {
		if (!level().isClientSide)
			follow();
		super.aiStep();
	}

	private void follow() {
		if (pullerId == null) {
			if (pulled())
				entityData.set(DATA_PULLER, -1);
			return;
		}
		Entity p = ((ServerLevel) level()).getEntity(pullerId);
		if (p == null) {
			// той, хто тягнув, зник із виду (вийшов, далеко): візок лишається, де стоїть
			entityData.set(DATA_PULLER, -1);
			if (!npc())
				pullerId = null;
			return;
		}
		if (entityData.get(DATA_PULLER) != p.getId())
			entityData.set(DATA_PULLER, p.getId());
		double dx = p.getX() - getX(), dz = p.getZ() - getZ(), dist = Math.sqrt(dx * dx + dz * dz);
		if (!p.isAlive() || p.isPassenger() || dist > 6 || Math.abs(p.getY() - getY()) > 3
				|| p instanceof Player pl && (pl.isSpectator() || pl.getAbilities().flying || pl.isSleeping())) {
			if (p instanceof Player pl && !pl.isSleeping())
				pl.displayClientMessage(Component.literal("§7Ручки випали з рук — візок лишився позаду."), true);
			release();
			return;
		}
		if (dist < 1e-3)
			return;
		double ux = dx / dist, uz = dz / dist, go = dist - REACH;
		// жорсткі голоблі: і тягне, і штовхає; але не ривком — не більше 0.7 блока за тік
		go = Mth.clamp(go, -0.7, 0.7);
		setDeltaMovement(ux * go, getDeltaMovement().y, uz * go);
		float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
		setYRot(Mth.approachDegrees(getYRot(), yaw, 30F));
		yBodyRot = getYRot();
		yHeadRot = getYRot();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			wheelRotO = wheelRot;
			tiltO = tilt;
			spdO = spd;
			double dx = getX() - xo, dz = getZ() - zo, h = Math.sqrt(dx * dx + dz * dz);
			float yr = getYRot() * Mth.DEG_TO_RAD;
			double fwd = -dx * Mth.sin(yr) + dz * Mth.cos(yr);
			wheelRot += (float) (Math.signum(fwd) * h / (0.3125 * SCALE));
			spd = (float) h;
			float want = pulled() ? 0 : PARK_TILT;
			// підняли — ручки рвучко вгору; відпустили — плавно лягають на землю з легким відскоком
			tilt += (want - tilt) * (want < tilt ? 0.3F : 0.16F);
			if (wheelRot > 1000 || wheelRot < -1000) {
				wheelRot %= Mth.TWO_PI;
				wheelRotO = wheelRot;
			}
			return;
		}
		if (npc() && tickCount % 40 == 0) {
			// візок мандрівника, від якого той уже пішов назавжди: прибрати, коли ніхто не бачить
			boolean gone = owner == null || ((ServerLevel) level()).getEntity(owner) == null;
			orphan = gone ? orphan + 40 : 0;
			if (orphan > 2400 && level().getNearestPlayer(this, 40) == null)
				discard();
		}
	}

	public float wheelRot(float pt) {
		return Mth.lerp(pt, wheelRotO, wheelRot);
	}

	public float tilt(float pt) {
		return Mth.lerp(pt, tiltO, tilt);
	}

	public float speed(float pt) {
		return Mth.lerp(pt, spdO, spd);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean canBeLeashed(Player p) {
		return false;
	}

	@Override
	public boolean causeFallDamage(float d, float m, DamageSource s) {
		return false;
	}

	// ------------------------------------------------------------------ гравець

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND)
			return InteractionResult.PASS;
		if (level().isClientSide)
			return InteractionResult.SUCCESS;
		if (npc()) {
			player.displayClientMessage(Component.literal("§7Це чужий візок — з крамом на торг. Господар неподалік."), true);
			return InteractionResult.CONSUME;
		}
		if (player.isShiftKeyDown()) {
			player.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x1, id, inv, cargo, 1), Component.literal("Ручний візок")));
			playSound(SoundEvents.CHEST_OPEN, 0.5F, 1.2F);
			return InteractionResult.CONSUME;
		}
		if (pulledBy(player)) {
			release();
			player.displayClientMessage(Component.literal("§7Візок відпущено."), true);
			return InteractionResult.CONSUME;
		}
		if (pulled())
			return InteractionResult.PASS;
		if (player.distanceTo(this) > 3.2F)
			return InteractionResult.PASS;
		attach(player);
		player.displayClientMessage(Component.literal("§7Взявся за ручки — іди, візок поїде слідом. Натисни ще раз — відпустити; присядь і натисни — поклажа."), true);
		return InteractionResult.CONSUME;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || isRemoved())
			return false;
		if (!(source.getEntity() instanceof Player p))
			return false;
		if (npc()) {
			p.displayClientMessage(Component.literal("§7Чужого не руш."), true);
			return false;
		}
		playSound(SoundEvents.WOOD_BREAK, 1F, 0.9F);
		if (!p.getAbilities().instabuild)
			spawnAtLocation(new ItemStack(SettlementContent.handCartItem));
		Containers.dropContents(level(), blockPosition(), cargo);
		discard();
		return true;
	}

	@Override
	public ItemStack getPickResult() {
		return new ItemStack(SettlementContent.handCartItem);
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public boolean isPersistenceRequired() {
		return true;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.WOOD_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WOOD_BREAK;
	}

	@Nullable
	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	// ------------------------------------------------------------------ збереження

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.put("Cargo", cargo.createTag());
		if (owner != null)
			t.putUUID("Owner", owner);
		// гравця, що тягнув, не пам'ятаємо: після виходу візок стоїть; мандрівник візьметься знову сам
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		cargo.fromTag(t.getList("Cargo", 10));
		setOwner(t.hasUUID("Owner") ? t.getUUID("Owner") : null);
		show();
	}

	/**
	 * Візок, що стоїть (ручки на землі) на тротуарі чи в дворі — ставиться під час генерації міста. Поклажа — їжа з ринку
	 * (видно в кузові); seed — щоб у сусідніх візків було різне.
	 */
	static void park(net.minecraft.world.level.ServerLevelAccessor level, double x, double y, double z, float yaw, int seed) {
		if (SettlementContent.handCart == null)
			return;
		HandCartEntity c = SettlementContent.handCart.create(level.getLevel());
		if (c == null)
			return;
		c.moveTo(x, y, z, yaw, 0);
		c.setYBodyRot(yaw);
		c.setYHeadRot(yaw);
		net.minecraft.world.item.Item[] food = {net.minecraft.world.item.Items.APPLE, net.minecraft.world.item.Items.CARROT, net.minecraft.world.item.Items.POTATO,
				net.minecraft.world.item.Items.BEETROOT, net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.PUMPKIN, net.minecraft.world.item.Items.MELON_SLICE,
				net.minecraft.world.item.Items.WHEAT, net.minecraft.world.item.Items.HAY_BLOCK, net.minecraft.world.item.Items.SWEET_BERRIES, net.minecraft.world.item.Items.COD};
		int n = 3 + Math.floorMod(seed, 5);
		for (int i = 0; i < n; i++) {
			int h = Math.floorMod(seed * 31 + i * 17, 9973);
			c.cargo.setItem(Math.floorMod(seed + i * 4, 9), new ItemStack(food[Math.floorMod(h / 7 + (i == 0 ? 0 : seed), food.length)], 4 + h % 29));
		}
		level.addFreshEntity(c);
	}

	/** Покласти крам (для мандрівників). */
	void load(NonNullList<ItemStack> goods) {
		cargo.clearContent();
		for (int i = 0; i < goods.size() && i < 9; i++)
			cargo.setItem(i, goods.get(i));
	}
}
