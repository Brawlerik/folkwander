package net.mcreator.mythologyolenchik.home;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.entity.DomovykEntity;

import java.util.List;
import java.util.EnumSet;
import java.util.Comparator;

/**
 * Хатні коти: полюють на мишей (скрадаються, стрибають, приносять господарю «подарунок»), вартують мишачі нори,
 * витріщаються й шиплять на невидимого господаря, поки той ще не показався, і вмощуються біля задобреного Домовика.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public class CatBehaviour {
	@SubscribeEvent
	public static void onJoin(EntityJoinLevelEvent event) {
		if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Cat cat))
			return;
		cat.goalSelector.addGoal(3, new HuntMice(cat));
		cat.goalSelector.addGoal(5, new StareAtSpirit(cat));
		cat.goalSelector.addGoal(6, new GuardHole(cat));
		cat.goalSelector.addGoal(6, new LieByDomovyk(cat));
	}

	private static boolean busy(Cat cat) {
		return cat.isOrderedToSit() || cat.isLeashed() || cat.isPassenger();
	}

	// ------------------------------------------------------------------ полювання
	static class HuntMice extends Goal {
		private final Cat cat;
		private MouseEntity prey;
		private int phase; // 0 скрадається, 1 стрибок, 2 несе подарунок
		private int timer;

		HuntMice(Cat cat) {
			this.cat = cat;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (busy(cat) || cat.getRandom().nextInt(20) != 0)
				return false;
			List<MouseEntity> mice = cat.level().getEntitiesOfClass(MouseEntity.class, cat.getBoundingBox().inflate(10), MouseEntity::isAlive);
			prey = mice.stream().min(Comparator.comparingDouble(cat::distanceToSqr)).orElse(null);
			return prey != null;
		}

		@Override
		public boolean canContinueToUse() {
			return !busy(cat) && timer < 600 && (phase == 2 || (prey != null && prey.isAlive()));
		}

		@Override
		public void start() {
			phase = 0;
			timer = 0;
		}

		@Override
		public void stop() {
			prey = null;
			cat.setShiftKeyDown(false);
			cat.getNavigation().stop();
		}

		@Override
		public void tick() {
			timer++;
			if (phase == 2) {
				bringGift();
				return;
			}
			cat.getLookControl().setLookAt(prey, 30, 30);
			double d = cat.distanceToSqr(prey);
			if (phase == 0) {
				// скрадається: повільно й пригнувшись
				cat.setShiftKeyDown(true);
				cat.getNavigation().moveTo(prey, 0.6);
				if (d < 9) {
					phase = 1;
					cat.setShiftKeyDown(false);
					Vec3 v = prey.position().subtract(cat.position()).normalize();
					cat.setDeltaMovement(v.x * 0.6, 0.45, v.z * 0.6);
					cat.playSound(SoundEvents.CAT_HISS, 0.4f, 1.6f);
				}
			} else if (phase == 1) {
				cat.getNavigation().moveTo(prey, 1.4);
				if (d < 2.2) {
					prey.hurt(cat.damageSources().mobAttack(cat), 100);
					cat.playSound(SoundEvents.CAT_EAT, 1f, 1f);
					if (cat.level() instanceof ServerLevel sl)
						sl.sendParticles(ParticleTypes.POOF, prey.getX(), prey.getY() + 0.2, prey.getZ(), 4, 0.1, 0.1, 0.1, 0.01);
					prey = null;
					phase = cat.isTame() && cat.getOwner() != null ? 2 : 3;
					timer = 0;
				}
			}
		}

		private void bringGift() {
			LivingEntity owner = cat.getOwner();
			if (owner == null || owner.level() != cat.level() || cat.distanceToSqr(owner) > 32 * 32) {
				timer = 9999;
				return;
			}
			cat.getNavigation().moveTo(owner, 1.1);
			cat.getLookControl().setLookAt(owner, 30, 30);
			if (cat.distanceToSqr(owner) < 4) {
				ItemStack gift = new ItemStack(switch (cat.getRandom().nextInt(4)) {
					case 0 -> Items.STRING;
					case 1 -> Items.FEATHER;
					case 2 -> Items.RABBIT_HIDE;
					default -> Items.BONE_MEAL;
				});
				ItemEntity e = new ItemEntity(cat.level(), cat.getX(), cat.getY() + 0.3, cat.getZ(), gift);
				cat.level().addFreshEntity(e);
				cat.playSound(SoundEvents.CAT_PURREOW, 1f, 1f);
				if (owner instanceof Player p)
					p.displayClientMessage(Component.literal("§7" + cat.getName().getString() + " гордо поклав тобі під ноги здобич: впіймав мишу!"), true);
				timer = 9999;
			}
		}
	}

	// ------------------------------------------------------------------ вартує нору
	static class GuardHole extends Goal {
		private final Cat cat;
		private BlockPos hole;
		private int timer;

		GuardHole(Cat cat) {
			this.cat = cat;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (busy(cat) || !cat.isTame() || cat.getRandom().nextInt(200) != 0 || HomeContent.mouseHole == null)
				return false;
			BlockPos c = cat.blockPosition();
			for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -2, -8), c.offset(8, 2, 8)))
				if (cat.level().getBlockState(p).is(HomeContent.mouseHole)) {
					hole = p.immutable();
					return true;
				}
			return false;
		}

		@Override
		public boolean canContinueToUse() {
			return !busy(cat) && timer < 900 && cat.level().getBlockState(hole).is(HomeContent.mouseHole);
		}

		@Override
		public void start() {
			timer = 0;
		}

		@Override
		public void stop() {
			cat.setInSittingPose(false);
		}

		@Override
		public void tick() {
			timer++;
			cat.getLookControl().setLookAt(hole.getX() + 0.5, hole.getY() + 0.3, hole.getZ() + 0.5);
			if (cat.distanceToSqr(Vec3.atCenterOf(hole)) > 3) {
				cat.setInSittingPose(false);
				cat.getNavigation().moveTo(hole.getX() + 0.5, hole.getY(), hole.getZ() + 0.5, 0.9);
			} else {
				cat.getNavigation().stop();
				cat.setInSittingPose(true); // сидить біля нори — миші не вилазять (MouseHoleBlock.isGuarded)
			}
		}
	}

	// ------------------------------------------------------------------ бачить невидимого господаря
	static class StareAtSpirit extends Goal {
		private final Cat cat;
		private BlockPos spot;
		private int timer;

		StareAtSpirit(Cat cat) {
			this.cat = cat;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (busy(cat) || cat.getRandom().nextInt(300) != 0)
				return false;
			// поряд господар хати, у якої лихо, а домовик ще не показався
			Player p = cat.level().getNearestPlayer(cat, 12);
			if (p == null || DomovykEntity.hadDomovyk(p) || !(Quests.isActive(p, Quest.TROUBLES) || Quests.isActive(p, Quest.WITCH) || Quests.isActive(p, Quest.SHOW)))
				return false;
			if (!cat.level().getEntitiesOfClass(DomovykEntity.class, cat.getBoundingBox().inflate(24)).isEmpty())
				return false;
			BlockPos c = cat.blockPosition();
			for (BlockPos b : BlockPos.betweenClosed(c.offset(-8, -2, -8), c.offset(8, 2, 8)))
				if (cat.level().getBlockState(b).getBlock() instanceof AbstractFurnaceBlock) {
					spot = b.above().immutable();
					return true;
				}
			spot = c.offset(cat.getRandom().nextInt(7) - 3, 1, cat.getRandom().nextInt(7) - 3);
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return !busy(cat) && timer < 160;
		}

		@Override
		public void start() {
			timer = 0;
			cat.getNavigation().stop();
		}

		@Override
		public void tick() {
			timer++;
			cat.getLookControl().setLookAt(spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, 60, 60);
			if (timer == 20 || timer == 90) {
				cat.playSound(SoundEvents.CAT_HISS, 1f, 1f);
				if (cat.level() instanceof ServerLevel sl)
					sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, cat.getX(), cat.getY() + 0.6, cat.getZ(), 1, 0, 0, 0, 0);
			}
			if (timer == 25) {
				Player p = cat.level().getNearestPlayer(cat, 12);
				if (p != null)
					p.displayClientMessage(Component.literal("§8Кіт вигнув спину й не зводить очей з порожнього місця біля печі..."), true);
			}
		}
	}

	// ------------------------------------------------------------------ вмощується біля Домовика
	static class LieByDomovyk extends Goal {
		private final Cat cat;
		private DomovykEntity dom;
		private int timer;

		LieByDomovyk(Cat cat) {
			this.cat = cat;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (busy(cat) || cat.getRandom().nextInt(400) != 0)
				return false;
			dom = cat.level().getEntitiesOfClass(DomovykEntity.class, cat.getBoundingBox().inflate(16),
					d -> d.getQuestStage() == DomovykEntity.STAGE_APPEASED && !d.isAngry()).stream().findFirst().orElse(null);
			return dom != null;
		}

		@Override
		public boolean canContinueToUse() {
			return !busy(cat) && dom != null && dom.isAlive() && timer < 1200;
		}

		@Override
		public void start() {
			timer = 0;
		}

		@Override
		public void stop() {
			cat.setLying(false);
			dom = null;
		}

		@Override
		public void tick() {
			timer++;
			if (cat.distanceToSqr(dom) > 2.5) {
				cat.setLying(false);
				cat.getNavigation().moveTo(dom, 0.9);
			} else {
				cat.getNavigation().stop();
				cat.setLying(true);
				if (timer % 80 == 0)
					cat.level().playSound(null, cat.blockPosition(), SoundEvents.CAT_PURR, SoundSource.NEUTRAL, 0.6f, 1f);
			}
		}
	}
}
