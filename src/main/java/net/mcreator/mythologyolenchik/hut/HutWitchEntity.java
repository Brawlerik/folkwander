package net.mcreator.mythologyolenchik.hut;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;
import net.mcreator.mythologyolenchik.home.HomeContent;

import javax.annotation.Nullable;

import java.util.EnumSet;

/**
 * Хазяйка хатинки на курячих ніжках. Удома — звичайна бабуся, що торгує оберегами й зіллям.
 * Удариш — обертається відьмою, викидає кривдника з хати, а хата встає на ноги й женеться за ним.
 * Коли хата ходить, бабуся «їде» в ній живою пасажиркою на своєму місці (малюється разом із блоками хати), а коли хата сідає — лишається там, де сиділа.
 * Варіанти: 0 Горпина, 1 Мотря, 2 Параска-травниця, 3 Баба-Яга (живе в болотяній хаті).
 */
public class HutWitchEntity extends PathfinderMob implements Merchant {
	private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(HutWitchEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_WITCH = SynchedEntityData.defineId(HutWitchEntity.class, EntityDataSerializers.BOOLEAN);
	/** Хто зараз розмовляє з Ягою (id гравця) і що він знає (TALK_*) — для екрана розмови. */
	private static final EntityDataAccessor<Integer> DATA_LISTENER = SynchedEntityData.defineId(HutWitchEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_TALK = SynchedEntityData.defineId(HutWitchEntity.class, EntityDataSerializers.INT);
	public static final int TALK_GAVE_SCROLL = 1, TALK_KNOWS = 2;
	private static final EntityDataAccessor<Boolean> DATA_MISTRESS = SynchedEntityData.defineId(HutWitchEntity.class, EntityDataSerializers.BOOLEAN);
	/** Місце в хаті, коли хата ходить (локально відносно серця, двері — +z) і поворот відносно хати. */
	private static final EntityDataAccessor<org.joml.Vector3f> DATA_SEAT = SynchedEntityData.defineId(HutWitchEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Float> DATA_SEAT_YAW = SynchedEntityData.defineId(HutWitchEntity.class, EntityDataSerializers.FLOAT);
	private static final byte EV_TRANSFORM = 60, EV_LAUGH = 61;
	private static final int TRANSFORM_TICKS = 24, WITCH_TIME = 6000;
	public static final String[] GRANNY_NAMES = {"Баба Горпина", "Баба Мотря", "Баба Параска", "Стара бабця"};
	public static final String[] WITCH_NAMES = {"Відьма Горпина", "Відьма Мотря", "Травниця Параска", "Баба-Яга Кістяна Нога"};

	@Nullable
	private BlockPos home;
	@Nullable
	private Player trader;
	@Nullable
	private MerchantOffers offers;
	private int witchTicks, talkTicks;
	/** Переможена болотяна хата визнала героя: Яга лишається відьмою, не сердиться й розмовляє. */
	private boolean mistress;
	/** Лише на клієнті: коли почалося обертання / сміх (tickCount). */
	private int transformStart = -1000, laughStart = -1000;

	public HutWitchEntity(EntityType<? extends HutWitchEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.FOLLOW_RANGE, 12).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_VARIANT, 0);
		entityData.define(DATA_WITCH, false);
		entityData.define(DATA_LISTENER, -1);
		entityData.define(DATA_TALK, 0);
		entityData.define(DATA_MISTRESS, false);
		entityData.define(DATA_SEAT, new org.joml.Vector3f());
		entityData.define(DATA_SEAT_YAW, 0F);
	}

	public org.joml.Vector3f seat() {
		return entityData.get(DATA_SEAT);
	}

	public float seatYaw() {
		return entityData.get(DATA_SEAT_YAW);
	}

	public void setSeat(double x, double y, double z, float yaw) {
		entityData.set(DATA_SEAT, new org.joml.Vector3f((float) x, (float) y, (float) z));
		entityData.set(DATA_SEAT_YAW, Mth.wrapDegrees(yaw));
	}

	/** Їде в хаті, що ходить. */
	public boolean inWalkingHut() {
		return getVehicle() instanceof HutEntity;
	}

	@Override
	public boolean isPickable() {
		return super.isPickable() && !inWalkingHut();
	}

	public void makeMistress() {
		mistress = true;
		entityData.set(DATA_MISTRESS, true);
		witchTicks = 0;
		entityData.set(DATA_WITCH, true);
	}

	public boolean isMistress() {
		return level().isClientSide ? entityData.get(DATA_MISTRESS) : mistress;
	}

	public int listenerId() {
		return entityData.get(DATA_LISTENER);
	}

	public int talkFlags() {
		return entityData.get(DATA_TALK);
	}

	/** Поселити хазяйку в щойно поставлену хату: на вільне місце біля серця. У болотяній — Баба-Яга, в інших — одна з трьох. */
	public static void spawnIn(ServerLevel level, BlockPos heart, HutKind kind, Direction facing) {
		HutWitchEntity w = HutContent.witch.create(level);
		if (w == null)
			return;
		w.setVariant(kind == HutKind.BOSS ? 3 : level.random.nextInt(3));
		for (int r = 0; r <= 2; r++)
			for (int dx = -r; dx <= r; dx++)
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r)
						continue;
					BlockPos p = heart.offset(dx, 1, dz);
					if (!HutEntity.inHut(level, heart, p))
						continue;
					double x = p.getX() + 0.5, y = p.getY() + 0.07, z = p.getZ() + 0.5;
					if (!level.noCollision(w, w.getType().getAABB(x, y, z)))
						continue;
					w.moveTo(x, y, z, facing.toYRot(), 0);
					w.setYHeadRot(facing.toYRot());
					w.setHome(heart);
					level.addFreshEntity(w);
					return;
				}
	}

	public int variant() {
		return entityData.get(DATA_VARIANT);
	}

	public void setVariant(int v) {
		entityData.set(DATA_VARIANT, Mth.clamp(v, 0, 3));
	}

	public boolean isWitchForm() {
		return entityData.get(DATA_WITCH);
	}

	@Nullable
	public BlockPos home() {
		return home;
	}

	/** Скільки ще тіків бабуся відпочиває / спить (не блукає хатою, мовчить). */
	public int rest;

	/** На мить показати справжню подобу й знову стати бабусею (чари, зізнання, випадкове підглядання). */
	public void flashTrueForm(int ticks) {
		if (isWitchForm() || mistress)
			return;
		entityData.set(DATA_WITCH, true);
		witchTicks = WITCH_TIME - ticks;
		level().broadcastEntityEvent(this, EV_TRANSFORM);
	}

	public void laugh() {
		level().broadcastEntityEvent(this, EV_LAUGH);
	}

	public void setHome(BlockPos heart) {
		home = heart.immutable();
		restrictTo(home, 3);
	}

	/** 0..1 — поки обертається вихором (для моделі). */
	public float transformAmount(float age) {
		float t = (age - transformStart) / TRANSFORM_TICKS;
		return t < 0 || t > 1 ? 0 : 1 - t;
	}

	public float laughAmount(float age) {
		float t = (age - laughStart) / 40F;
		return t < 0 || t > 1 ? 0 : 1 - t * t;
	}

	@Override
	public Component getName() {
		if (hasCustomName())
			return super.getName();
		return Component.literal((isWitchForm() ? WITCH_NAMES : GRANNY_NAMES)[variant()]);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new Goal() { // поки торгує — стоїть і дивиться на покупця
			{
				setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
			}

			@Override
			public boolean canUse() {
				return trader != null;
			}

			@Override
			public void start() {
				getNavigation().stop();
			}

			@Override
			public void tick() {
				if (trader != null)
					getLookControl().setLookAt(trader, 30F, 30F);
			}
		});
		goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F, 0.1F));
		goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.5, 0.01F) {
			@Override
			public boolean canUse() {
				return rest <= 0 && super.canUse();
			}
		});
		goalSelector.addGoal(5, new RandomLookAroundGoal(this));
	}

	@Override
	public void tick() {
		super.tick();
		if (inWalkingHut()) {
			walkAnimation.setSpeed(0); // сидить у хаті — ноги не ходять
			setDeltaMovement(Vec3.ZERO);
			fallDistance = 0;
			if (!level().isClientSide)
				getNavigation().stop();
		}
		if (level().isClientSide) {
			if (isWitchForm() && random.nextInt(8) == 0)
				level().addParticle(ParticleTypes.WITCH, getRandomX(0.6), getY() + 1.2 + random.nextDouble() * 0.6, getRandomZ(0.6), 0, 0.02, 0);
			return;
		}
		if (home != null && !hasRestriction())
			restrictTo(home, 3);
		if (rest > 0)
			rest--;
		if (tickCount % 20 == 7 && home != null && !inWalkingHut())
			HutLife.witchTick((ServerLevel) level(), this);
		if (talkTicks > 0 && --talkTicks == 0)
			entityData.set(DATA_LISTENER, -1);
		if (isWitchForm() && !mistress && ++witchTicks > WITCH_TIME) {
			// охолола — знову бабуся
			witchTicks = 0;
			entityData.set(DATA_WITCH, false);
			level().broadcastEntityEvent(this, EV_TRANSFORM);
			((ServerLevel) level()).sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1, getZ(), 20, 0.3, 0.5, 0.3, 0.02);
		}
		if (offers != null && tickCount % 24000 == 0)
			for (MerchantOffer o : offers)
				o.resetUses();
		if (trader != null && (!trader.isAlive() || trader.distanceToSqr(this) > 64))
			setTradingPlayer(null);
	}

	// ================================================================== торгівля
	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive() || inWalkingHut())
			return InteractionResult.PASS;
		if (player instanceof ServerPlayer sp && player.getItemInHand(hand).getItem() instanceof net.mcreator.mythologyolenchik.settlement.OldMap.MapItem
				&& !isWitchForm()) {
			int current = home != null && sp.serverLevel().getBlockEntity(home) instanceof HutHeartBlockEntity heart
					? HutLife.recognise(heart, sp) : HutLife.STRANGER;
			if ((current == HutLife.FRIEND || isMistress() && net.mcreator.mythologyolenchik.item.DomovykNotesItem.knowsRitual(player))
					&& net.mcreator.mythologyolenchik.settlement.DeepGate.mark(sp, player.getItemInHand(hand)))
				return InteractionResult.CONSUME;
		}
		if (player instanceof ServerPlayer sp && net.mcreator.mythologyolenchik.settlement.HellCampaign.witch(sp, this))
			return InteractionResult.CONSUME;
		if (isMistress())
			return talk(player);
		if (level().isClientSide)
			return InteractionResult.SUCCESS;
		if (isWitchForm()) {
			if (player instanceof ServerPlayer sp) net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, this, false);
			player.displayClientMessage(Component.literal("§5" + WITCH_NAMES[variant()] + ": «Геть з моєї хати, поки цілий!»"), true);
			playSound(SoundEvents.WITCH_AMBIENT, 1.0F, 0.8F);
			return InteractionResult.CONSUME;
		}
		if (trader != null && trader != player) {
			player.displayClientMessage(Component.literal("§7Бабуся зайнята іншим гостем."), true);
			return InteractionResult.CONSUME;
		}
		if (player instanceof ServerPlayer sp) net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, this, false);
		if (player instanceof ServerPlayer sp && HutLife.talk(sp, this))
			return InteractionResult.CONSUME;
		setTradingPlayer(player);
		openTradingScreen(player, getName(), 1);
		playSound(SoundEvents.VILLAGER_TRADE, 1.0F, 1.35F);
		return InteractionResult.CONSUME;
	}

	/** Переможниця болотяної хати: розмова з Ягою. Вона віддає свій сувій про домовика, якщо гравець його ще не читав. */
	private InteractionResult talk(Player player) {
		if (!level().isClientSide) {
			if (player instanceof ServerPlayer sp) net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, this, false);
			int flags = 0;
			if (net.mcreator.mythologyolenchik.item.DomovykNotesItem.knowsRitual(player)) {
				flags |= TALK_KNOWS;
			} else {
				Item scroll = MythologyOlenchikModItems.DOMOVYK_NOTES.get();
				if (!player.getInventory().contains(new ItemStack(scroll))) {
					ItemStack st = new ItemStack(scroll);
					if (!player.getInventory().add(st))
						player.drop(st, false);
				}
				flags |= TALK_GAVE_SCROLL;
			}
			entityData.set(DATA_TALK, flags);
			entityData.set(DATA_LISTENER, player.getId());
			talkTicks = 400;
			if (player instanceof ServerPlayer sp2)
				net.mcreator.mythologyolenchik.talk.Talk.hold(this, sp2);
			getNavigation().stop();
			getLookControl().setLookAt(player);
			playSound(SoundEvents.WITCH_AMBIENT, 1.0F, 0.7F);
		} else {
			int id = getId();
			net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
					() -> () -> net.mcreator.mythologyolenchik.client.gui.YagaScreen.open(id));
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	/** Гравець натиснув «Поторгувати» в розмові з Ягою. */
	public void openTradeFor(ServerPlayer player) {
		if (!isAlive() || player.distanceToSqr(this) > 64 || (trader != null && trader != player))
			return;
		setTradingPlayer(player);
		openTradingScreen(player, getName(), 1);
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
			fillOffers(offers);
		}
		return offers;
	}

	private static ItemStack em(int n) {
		return new ItemStack(Items.EMERALD, n);
	}

	private static MerchantOffer sell(Item item, int count, int price, int uses) {
		return new MerchantOffer(em(price), new ItemStack(item, count), uses, 1, 0.05F);
	}

	private void fillOffers(MerchantOffers o) {
		int v = variant();
		// обереги для хати — у кожної бабусі
		o.add(sell(HomeContent.horseshoeItem, 1, 6, 4));
		o.add(sell(HomeContent.towelItems[v == 3 ? 1 : v == 2 ? 3 : v == 1 ? 2 : 0], 1, 4, 4));
		o.add(sell(HomeContent.herbBundle, 1, 3, 6));
		switch (v) {
			case 0 -> { // Горпина — господиня: хліб, мед, пироги
				o.add(sell(Items.BREAD, 4, 1, 12));
				o.add(sell(Items.HONEY_BOTTLE, 2, 2, 8));
				o.add(sell(Items.PUMPKIN_PIE, 2, 2, 8));
				o.add(sell(HomeContent.towelItems[4], 1, 7, 2));
				o.add(new MerchantOffer(new ItemStack(Items.WHEAT, 20), em(1), 12, 1, 0.05F));
			}
			case 1 -> { // Мотря — віник, свічки, нічне зілля
				o.add(sell(HomeContent.broom, 1, 2, 6));
				o.add(sell(Items.CANDLE, 3, 1, 10));
				o.add(new MerchantOffer(em(5), PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.NIGHT_VISION), 3, 1, 0.05F));
				o.add(new MerchantOffer(new ItemStack(Items.BONE, 10), em(1), 12, 1, 0.05F));
			}
			case 2 -> { // Параска-травниця — гриби, трави, цілюще зілля
				o.add(sell(MythologyOlenchikModItems.FOREST_MUSHROOM.get(), 4, 1, 12));
				o.add(sell(MythologyOlenchikModItems.GROUND_MUSHROOM.get(), 2, 2, 8));
				o.add(new MerchantOffer(em(4), PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING), 4, 1, 0.05F));
				o.add(new MerchantOffer(em(4), PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.REGENERATION), 3, 1, 0.05F));
				o.add(new MerchantOffer(new ItemStack(Items.BROWN_MUSHROOM, 8), em(1), 12, 1, 0.05F));
			}
			default -> { // Баба-Яга — найсильніше зілля
				o.add(sell(HomeContent.broom, 1, 2, 6));
				o.add(new MerchantOffer(em(6), PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRONG_HEALING), 3, 1, 0.05F));
				o.add(new MerchantOffer(em(6), PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.LONG_INVISIBILITY), 2, 1, 0.05F));
				o.add(new MerchantOffer(em(8), PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRONG_STRENGTH), 2, 1, 0.05F));
				o.add(new MerchantOffer(new ItemStack(Items.SPIDER_EYE, 6), em(1), 12, 1, 0.05F));
			}
		}
	}

	@Override
	public void overrideOffers(MerchantOffers offers) {
		this.offers = offers;
	}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		offer.increaseUses();
		ambientSoundTime = -getAmbientSoundInterval();
		playSound(SoundEvents.VILLAGER_YES, 1.0F, 1.35F);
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

	// ================================================================== «вдарив бабусю»
	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
			return super.hurt(source, amount);
		if (level().isClientSide || inWalkingHut())
			return false;
		if (mistress) {
			if (source.getEntity() instanceof ServerPlayer p) {
				p.displayClientMessage(Component.literal("§5Баба-Яга: «Не балуй, бо знову хатку покличу! Хе-хе...»"), true);
				level().broadcastEntityEvent(this, EV_LAUGH);
				playSound(SoundEvents.WITCH_CELEBRATE, 1.5F, 0.6F);
			}
			return false;
		}
		if (source.getEntity() instanceof ServerPlayer p && !p.isSpectator())
			offended(p);
		return false; // бабусю не поранити — вона сама кого хочеш поранить
	}

	private void offended(ServerPlayer p) {
		ServerLevel sl = (ServerLevel) level();
		setTradingPlayer(null);
		p.closeContainer();
		HutLife.offendWitch(sl, home, p);
		if (!isWitchForm()) {
			entityData.set(DATA_WITCH, true);
			level().broadcastEntityEvent(this, EV_TRANSFORM);
			sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 40, 0.4, 0.7, 0.4, 0.05);
			sl.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1, getZ(), 40, 0.5, 0.8, 0.5, 0.1);
			playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1.5F, 0.6F);
		}
		witchTicks = 0;
		level().broadcastEntityEvent(this, EV_LAUGH);
		playSound(SoundEvents.WITCH_CELEBRATE, 2.0F, variant() == 3 ? 0.6F : 0.9F);
		p.displayClientMessage(Component.literal("§5" + WITCH_NAMES[variant()] + ": «Ах ти ж!.. Геть із хати!»"), false);
		BlockState hs = home == null ? null : sl.getBlockState(home);
		if (hs == null || !(hs.getBlock() instanceof HutHeartBlock)) {
			// не в хаті — просто відкидає
			Vec3 push = p.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.8);
			p.push(push.x, 0.6, push.z);
			p.hurtMarked = true;
			return;
		}
		HutKind kind = hs.getValue(HutHeartBlock.KIND);
		Direction facing = hs.getValue(HutHeartBlock.FACING);
		boolean perched = sl.getBlockEntity(home) instanceof HutHeartBlockEntity be && be.perched;
		// вилітає крізь двері на кілька кроків перед ґанком
		BlockPos out = HutEntity.worldPos(home, facing, 0, 0, kind.maxZ() + 3);
		Vec3 dir = Vec3.atLowerCornerOf(facing.getNormal());
		double y = perched ? home.getY() + 0.5 : sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, out.getX(), out.getZ());
		p.teleportTo(out.getX() + 0.5, y, out.getZ() + 0.5);
		p.setDeltaMovement(dir.x * 1.2, 0.5, dir.z * 1.2);
		p.hurtMarked = true;
		if (perched) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0));
			return; // переможена хата стоїть — лише відьма сердиться
		}
		sl.playSound(null, home, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1.5F, 0.6F);
		HutEntity.wake(sl, home, kind == HutKind.BOSS ? HutEntity.BOSS : HutEntity.ANGRY, p);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EV_TRANSFORM) {
			transformStart = tickCount;
			for (int i = 0; i < 30; i++)
				level().addParticle(ParticleTypes.WITCH, getRandomX(0.8), getRandomY(), getRandomZ(0.8), 0, 0.1, 0);
		} else if (id == EV_LAUGH) {
			laughStart = tickCount;
		} else {
			super.handleEntityEvent(id);
		}
	}

	// ================================================================== решта
	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return isWitchForm() ? SoundEvents.WITCH_AMBIENT : trader != null || rest > 0 ? null : SoundEvents.VILLAGER_AMBIENT;
	}

	@Override
	public float getVoicePitch() {
		return (isWitchForm() ? 0.8F : 1.3F) - variant() * 0.08F + random.nextFloat() * 0.1F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return isWitchForm() ? SoundEvents.WITCH_HURT : SoundEvents.VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WITCH_DEATH;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putByte("Variant", (byte) variant());
		tag.putBoolean("WitchForm", isWitchForm());
		tag.putInt("WitchTicks", witchTicks);
		tag.putBoolean("Mistress", mistress);
		org.joml.Vector3f st = seat();
		tag.putFloat("SeatX", st.x());
		tag.putFloat("SeatY", st.y());
		tag.putFloat("SeatZ", st.z());
		tag.putFloat("SeatYaw", seatYaw());
		if (home != null)
			tag.put("HutHome", NbtUtils.writeBlockPos(home));
		if (offers != null)
			tag.put("Offers", offers.createTag());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		setVariant(tag.getByte("Variant"));
		entityData.set(DATA_WITCH, tag.getBoolean("WitchForm"));
		witchTicks = tag.getInt("WitchTicks");
		mistress = tag.getBoolean("Mistress");
		entityData.set(DATA_MISTRESS, mistress);
		setSeat(tag.getFloat("SeatX"), tag.getFloat("SeatY"), tag.getFloat("SeatZ"), tag.getFloat("SeatYaw"));
		if (tag.contains("HutHome"))
			setHome(NbtUtils.readBlockPos(tag.getCompound("HutHome")));
		if (tag.contains("Offers"))
			offers = new MerchantOffers(tag.getCompound("Offers"));
	}

	/** Клієнт → сервер: «Поторгувати» з екрана розмови. */
	public record TradeMessage(int entityId) {
		public static void encode(TradeMessage m, net.minecraft.network.FriendlyByteBuf buf) {
			buf.writeVarInt(m.entityId);
		}

		public static TradeMessage decode(net.minecraft.network.FriendlyByteBuf buf) {
			return new TradeMessage(buf.readVarInt());
		}

		public static void handle(TradeMessage m, java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
			ServerPlayer p = ctx.get().getSender();
			ctx.get().enqueueWork(() -> {
				if (p != null && p.level().getEntity(m.entityId) instanceof HutWitchEntity w && w.isMistress())
					w.openTradeFor(p);
			});
			ctx.get().setPacketHandled(true);
		}
	}
}
