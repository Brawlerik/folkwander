package net.mcreator.mythologyolenchik.village;

import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.home.HouseDecay;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.minecraft.server.level.ServerLevel;
import net.mcreator.mythologyolenchik.quest.Quest;

import javax.annotation.Nullable;

import java.util.EnumSet;

/**
 * Мудрий старець — живе у своїй хатині в селищі. Повільно човгає біля хати, на розмову розказує,
 * що "легких відповідей не буває", і радить шукати відьму, бо вони знаються на духах дому.
 * Його не можна поранити (лише /kill), він не зникає.
 */
public class ElderEntity extends PathfinderMob {
	private static final EntityDataAccessor<Boolean> DATA_TALKING = SynchedEntityData.defineId(ElderEntity.class, EntityDataSerializers.BOOLEAN);
	/** Хто зараз слухає (id гравця) і про що мова: MODE_*. Сервер вирішує, клієнтський екран читає. */
	private static final EntityDataAccessor<Integer> DATA_LISTENER = SynchedEntityData.defineId(ElderEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(ElderEntity.class, EntityDataSerializers.INT);
	/** Про що гравець може розповісти (біти DATA_MODE): у хаті лиха / був у відьми / шукає господаря для хати. */
	public static final int FLAG_TROUBLED = 1, FLAG_KNOWS = 2, FLAG_PUSTKA = 4, FLAG_CLEANSE = 8;
	private static final int HOME_RADIUS = 10;
	@Nullable
	private BlockPos homePos;
	private int talkTicks;
	/** Поставлений разом із хатиною в селищі (а не яйцем). */
	private boolean fromVillage;
	@Nullable
	private Player listener;
	@Nullable
	private BlockPos mayorHouse;

	@Nullable
	private BlockPos findMayorHouse(ServerLevel l) {
		var s = net.mcreator.mythologyolenchik.settlement.SettlementData.get(l).near(homePos, 32);
		if (s == null)
			return null;
		int i = s.find(net.mcreator.mythologyolenchik.settlement.BuildingType.MAYOR_HOUSE);
		return i < 0 ? null : net.mcreator.mythologyolenchik.settlement.Village.inside(s.buildings.get(i), s.culture);
	}

	/** Чи війт зараз у своїй ратуші (а не вдома). */
	public boolean inOffice() {
		return homePos == null || getRestrictCenter().equals(homePos);
	}

	public ElderEntity(EntityType<? extends ElderEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	/** Старійшина, поставлений генератором селища (зайвих прибере реєстр). */
	public void markFromVillage() {
		fromVillage = true;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		this.entityData.define(DATA_TALKING, false);
		this.entityData.define(DATA_LISTENER, -1);
		this.entityData.define(DATA_MODE, 0);
	}

	public int getListenerId() {
		return this.entityData.get(DATA_LISTENER);
	}

	/** Які лиха бачив гравець, що зараз говорить (біти HouseDecay.KIND_*). */
	public int getTroubleKinds() {
		return this.entityData.get(DATA_MODE) >>> 4;
	}

	public int getTalkFlags() {
		return this.entityData.get(DATA_MODE) & 0xF;
	}

	public boolean isTalking() {
		return this.entityData.get(DATA_TALKING);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new TalkGoal());
		this.goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 0.6D));
		this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F, 0.08F));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.45D, 0.004F));
		this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide())
			return;
		if (homePos == null) {
			homePos = blockPosition();
			// одне селище — один старець: якщо хатин випало кілька, зайві стоять порожні.
			// Перевіряємо за реєстром світу — сусід може стояти в незавантаженому чанку.
			ElderRegistry registry = ElderRegistry.get((ServerLevel) level());
			if (fromVillage && (registry.hasOtherNear(getUUID(), homePos)
					|| !level().getEntitiesOfClass(ElderEntity.class, getBoundingBox().inflate(96), e -> e != this && e.isAlive()).isEmpty())) {
				discard();
				return;
			}
			registry.register(getUUID(), homePos);
		} else if (tickCount == 1 || tickCount % 1200 == 0) {
			ElderRegistry.get((ServerLevel) level()).register(getUUID(), homePos); // старці, що були ще до реєстру
		}
		if (!hasRestriction())
			restrictTo(homePos, HOME_RADIUS);
		// міський війт: удень — у ратуші (приймає людей, радиться з писарем), увечері пішки йде до свого дому й там ночує
		if (tickCount % 200 == 7 && talkTicks <= 0) {
			if (mayorHouse == null && tickCount % 2400 == 7)
				mayorHouse = findMayorHouse((ServerLevel) level());
			long t = level().getDayTime() % 24000L;
			boolean office = t < 11000L || t >= 23500L; // ≈ з 5:30 до 17:00
			BlockPos want = office || mayorHouse == null ? homePos : mayorHouse;
			if (!want.equals(getRestrictCenter()))
				restrictTo(want, want == homePos ? HOME_RADIUS : 4);
		}
		if (talkTicks > 0 && --talkTicks == 0) {
			entityData.set(DATA_TALKING, false);
			entityData.set(DATA_LISTENER, -1);
			listener = null;
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND)
			return InteractionResult.PASS;
		if (!level().isClientSide()) {
			Quests.giveJournal(player); // старець дає свій записник — туди й записує справи
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, this, false);
			int flags = 0;
			if (net.mcreator.mythologyolenchik.item.DomovykNotesItem.knowsRitual(player))
				flags |= FLAG_KNOWS;
			else if (HouseDecay.getTroubles(player) > 0)
				flags |= FLAG_TROUBLED;
			if (Quests.isActive(player, Quest.INVITE))
				flags |= FLAG_PUSTKA;
			if (Quests.isActive(player, Quest.BANISHED))
				flags |= FLAG_CLEANSE;
			if ((flags & FLAG_TROUBLED) != 0) {
				HouseDecay.setTalkedToElder(player);
				// перший квест «Лихо в хаті» виконано: старець порадив шукати відьму
				if (!Quests.isDone(player, Quest.TROUBLES)) {
					Quests.complete(player, Quest.TROUBLES);
					Quests.start(player, Quest.WITCH);
				}
			}
			if ((flags & FLAG_PUSTKA) != 0) {
				Quests.reach(player, Quest.INVITE, 1); // старець розповів про пустку
				net.mcreator.mythologyolenchik.home.RecipeLocks.teach(player, "towel"); // і як вишити рушник
			}
			if ((flags & FLAG_CLEANSE) != 0)
				net.mcreator.mythologyolenchik.home.RecipeLocks.teach(player, "herb_bundle"); // чим обкурити хату
			entityData.set(DATA_MODE, flags | (HouseDecay.getTroubleKinds(player) << 4));
			entityData.set(DATA_LISTENER, player.getId());
			listener = player;
			if (player instanceof net.minecraft.server.level.ServerPlayer sp)
				net.mcreator.mythologyolenchik.talk.Talk.hold(this, sp);
			talkTicks = 240;
			entityData.set(DATA_TALKING, true);
			getNavigation().stop();
			playSound(SoundEvents.VILLAGER_AMBIENT, 1.0F, 0.65F);
		} else {
			int id = getId();
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.mcreator.mythologyolenchik.client.gui.ElderScreen.open(id));
		}
		return InteractionResult.sidedSuccess(level().isClientSide());
	}

	/** Під час розмови стоїть і дивиться на гравця. */
	private class TalkGoal extends Goal {
		TalkGoal() {
			setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return talkTicks > 0 && listener != null;
		}

		@Override
		public void start() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			if (listener != null)
				getLookControl().setLookAt(listener, 30.0F, 30.0F);
		}
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
	}

	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && level() instanceof ServerLevel server && homePos != null)
			ElderRegistry.get(server).unregister(getUUID());
		super.remove(reason);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (homePos != null)
			tag.put("HomePos", NbtUtils.writeBlockPos(homePos));
		tag.putBoolean("FromVillage", fromVillage);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("HomePos"))
			homePos = NbtUtils.readBlockPos(tag.getCompound("HomePos"));
		fromVillage = tag.getBoolean("FromVillage");
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return isTalking() ? null : SoundEvents.VILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VILLAGER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.65F + random.nextFloat() * 0.1F;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 400;
	}
}
