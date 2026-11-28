package net.mcreator.mythologyolenchik.entity;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.Container;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

import java.util.List;
import java.util.EnumSet;
import java.util.Comparator;
import java.util.ArrayList;

/**
 * Хатні справи задобреного Домовика, кожна зі своєю анімацією:
 *  - увечері запалює свічки, уранці гасить;
 *  - уночі стереже двері або спить на печі;
 *  - гріє руки біля вогню, дивиться у вікно;
 *  - перебирає скрині (складає речі), лагодить знаряддя у скринях (коли дуже прихильний);
 *  - чеше бороду, мугикає, плете личаки;
 *  - гладить кота (кіт лягає йому на коліна).
 * Що саме вибирає — залежить від вдачі.
 */
class DomovykChores extends Goal {
	private enum Chore {
		CANDLES, GUARD, SLEEP, WARM, WINDOW, SORT, MEND, COMB, WEAVE, HUM, PET
	}

	private final DomovykEntity d;
	private int cooldown = 400;
	@Nullable
	private Chore chore;
	@Nullable
	private BlockPos spot, target;
	@Nullable
	private Cat cat;
	private final List<BlockPos> queue = new ArrayList<>();
	private int ticks, timeout, actTimer;
	private boolean arrived;

	DomovykChores(DomovykEntity d) {
		this.d = d;
		setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
	}

	private ServerLevel level() {
		return (ServerLevel) d.level();
	}

	private boolean calm() {
		return d.getQuestStage() == DomovykEntity.STAGE_APPEASED && !d.talking && !d.isAngry() && d.boss == null && !d.isHoldingBroom() && d.lastScan != null;
	}

	private long dayTime() {
		return level().getDayTime() % 24000L;
	}

	private boolean dusk() {
		long t = dayTime();
		return t >= 11800 && t < 13800;
	}

	private boolean dawn() {
		long t = dayTime();
		return t >= 23000 || t < 1200;
	}

	private boolean night() {
		long t = dayTime();
		return t >= 13800 && t < 23000;
	}

	@Override
	public boolean canUse() {
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		if (!calm() || d.isBusy() || d.isSitting() || !d.getNavigation().isDone() || d.getRandom().nextInt(20) != 0)
			return false;
		return pick();
	}

	/** Вибирає справу: вогники — обов'язково в свій час, решта — зважено з вдачі. */
	private boolean pick() {
		queue.clear();
		spot = target = null;
		cat = null;
		// свічки: увечері запалити, вранці погасити
		if (dusk() || dawn()) {
			boolean light = dusk();
			for (BlockPos p : d.homeBlocks) {
				BlockState s = level().getBlockState(p);
				if (s.getBlock() instanceof CandleBlock && !s.getValue(BlockStateProperties.WATERLOGGED) && s.getValue(BlockStateProperties.LIT) != light)
					queue.add(p);
			}
			if (!queue.isEmpty()) {
				queue.sort(Comparator.comparingDouble(p -> p.distSqr(d.blockPosition())));
				while (queue.size() > 6)
					queue.remove(queue.size() - 1);
				chore = Chore.CANDLES;
				return true;
			}
		}
		DomovykIdentity.Character ch = d.getIdentity().character;
		List<Chore> options = new ArrayList<>();
		List<Integer> weights = new ArrayList<>();
		java.util.function.BiConsumer<Chore, Integer> add = (c, w) -> {
			if (w > 0) {
				options.add(c);
				weights.add(w);
			}
		};
		if (night()) {
			add.accept(Chore.GUARD, ch == DomovykIdentity.Character.SLEEPY ? 10 : 30);
			add.accept(Chore.SLEEP, ch == DomovykIdentity.Character.SLEEPY ? 60 : 25);
			add.accept(Chore.HUM, 8);
		} else {
			add.accept(Chore.WARM, 20);
			add.accept(Chore.WINDOW, ch == DomovykIdentity.Character.GRUMPY ? 25 : 15);
			add.accept(Chore.SORT, ch == DomovykIdentity.Character.TIDY ? 40 : 15);
			add.accept(Chore.MEND, d.getAffection() >= 40 ? (ch == DomovykIdentity.Character.MASTER ? 45 : 15) : 0);
			add.accept(Chore.COMB, 15);
			add.accept(Chore.WEAVE, ch == DomovykIdentity.Character.MASTER ? 30 : 15);
			add.accept(Chore.HUM, ch == DomovykIdentity.Character.KIND || ch == DomovykIdentity.Character.JOKER ? 25 : 12);
			add.accept(Chore.SLEEP, ch == DomovykIdentity.Character.SLEEPY ? 25 : 4);
		}
		add.accept(Chore.PET, 35);
		for (int tries = 0; tries < 4 && !options.isEmpty(); tries++) {
			int total = 0;
			for (int w : weights)
				total += w;
			int r = d.getRandom().nextInt(total);
			int i = 0;
			while ((r -= weights.get(i)) >= 0)
				i++;
			Chore c = options.remove(i);
			weights.remove(i);
			if (prepare(c)) {
				chore = c;
				return true;
			}
		}
		cooldown = 200;
		return false;
	}

	/** Знаходить, де робити справу. false — у цій хаті так не вийде. */
	private boolean prepare(Chore c) {
		switch (c) {
			case GUARD -> {
				List<BlockPos> doors = d.findInHome(p -> {
					BlockState s = level().getBlockState(p);
					return s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
				});
				return !doors.isEmpty() && standNear(doors.get(d.getRandom().nextInt(doors.size())));
			}
			case SLEEP -> {
				List<BlockPos> stoves = d.findInHome(p -> level().getBlockState(p).getBlock() instanceof AbstractFurnaceBlock && level().getBlockState(p.above()).isAir()
						&& level().getBlockState(p.above(2)).isAir());
				if (stoves.isEmpty())
					return false;
				target = stoves.get(d.getRandom().nextInt(stoves.size()));
				spot = target.above();
				return true;
			}
			case WARM -> {
				List<BlockPos> fires = d.findInHome(p -> {
					BlockState s = level().getBlockState(p);
					return (s.getBlock() instanceof AbstractFurnaceBlock || s.getBlock() instanceof CampfireBlock) && s.getValue(BlockStateProperties.LIT);
				});
				return !fires.isEmpty() && standNear(fires.get(d.getRandom().nextInt(fires.size())));
			}
			case WINDOW -> {
				List<BlockPos> windows = d.findInHome(p -> {
					BlockState s = level().getBlockState(p);
					return s.is(net.minecraftforge.common.Tags.Blocks.GLASS_PANES) || s.is(net.minecraftforge.common.Tags.Blocks.GLASS);
				});
				return !windows.isEmpty() && standNear(windows.get(d.getRandom().nextInt(windows.size())));
			}
			case SORT -> {
				List<BlockPos> chests = d.findInHome(p -> d.isPrankContainer(p) && d.containerAt(p) != null && !d.containerAt(p).isEmpty());
				return !chests.isEmpty() && standNear(chests.get(d.getRandom().nextInt(chests.size())));
			}
			case MEND -> {
				List<BlockPos> chests = d.findInHome(p -> d.isPrankContainer(p) && damagedSlot(d.containerAt(p)) >= 0);
				return !chests.isEmpty() && standNear(chests.get(d.getRandom().nextInt(chests.size())));
			}
			case PET -> {
				List<Cat> cats = level().getEntitiesOfClass(Cat.class, d.getBoundingBox().inflate(10), k -> k.isTame() && !k.isOrderedToSit() && d.isInsideHome(k.blockPosition()));
				if (cats.isEmpty())
					return false;
				cat = cats.get(0);
				spot = null;
				return true;
			}
			default -> {
				// сидячі справи й чесання бороди — біля печі, якщо є, або будь-де
				List<BlockPos> cosy = d.findInHome(p -> level().getBlockState(p).getBlock() instanceof AbstractFurnaceBlock);
				if (!cosy.isEmpty() && standNear(cosy.get(d.getRandom().nextInt(cosy.size()))))
					return true;
				target = null;
				spot = d.blockPosition();
				return true;
			}
		}
	}

	private boolean standNear(BlockPos t) {
		for (Direction dir : Direction.Plane.HORIZONTAL.shuffledCopy(d.getRandom())) {
			BlockPos n = t.relative(dir);
			if (d.standCells.contains(n)) {
				target = t;
				spot = n;
				return true;
			}
			if (d.standCells.contains(n.below())) {
				target = t;
				spot = n.below();
				return true;
			}
		}
		return false;
	}

	private static int damagedSlot(@Nullable Container c) {
		if (c == null)
			return -1;
		for (int i = 0; i < c.getContainerSize(); i++) {
			ItemStack s = c.getItem(i);
			if (s.isDamageableItem() && s.isDamaged())
				return i;
		}
		return -1;
	}

	@Override
	public void start() {
		d.setRestPose(DomovykEntity.REST_NONE);
		arrived = false;
		actTimer = -1;
		timeout = 200;
		ticks = switch (chore) {
			case GUARD -> 600 + d.getRandom().nextInt(600);
			case SLEEP -> 1200 + d.getRandom().nextInt(1200);
			case WARM, WINDOW -> 200 + d.getRandom().nextInt(200);
			case COMB -> 140 + d.getRandom().nextInt(100);
			case WEAVE -> 400 + d.getRandom().nextInt(400);
			case HUM -> 240 + d.getRandom().nextInt(200);
			case PET -> 300 + d.getRandom().nextInt(300);
			default -> 200;
		};
		moveOn();
	}

	private void moveOn() {
		if (chore == Chore.CANDLES) {
			if (queue.isEmpty())
				return;
			target = queue.get(0);
			standNear(target);
			if (spot == null)
				spot = target;
		}
		BlockPos goal = chore == Chore.PET && cat != null ? cat.blockPosition() : spot;
		if (goal != null)
			d.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 0.8D);
	}

	@Override
	public boolean canContinueToUse() {
		if (!calm())
			return false;
		if (chore == Chore.CANDLES)
			return !queue.isEmpty();
		if (chore == Chore.PET && (cat == null || !cat.isAlive()))
			return false;
		return ticks > 0;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		if (d.isTeleporting())
			return;
		if (!arrived) {
			BlockPos goal = chore == Chore.PET && cat != null ? cat.blockPosition() : spot;
			if (goal == null) {
				arrived = true;
			} else {
				double dist = Vec3.atBottomCenterOf(goal).distanceToSqr(d.position());
				if (dist < (chore == Chore.PET ? 2.5 : 0.7) || (d.getNavigation().isDone() && dist < 3)) {
					arrived = true;
				} else if (--timeout <= 0 || (d.getNavigation().isDone() && timeout % 20 == 0)) {
					// не дійшов — переноситься (на піч, до свічки)
					if (chore == Chore.SLEEP && target != null) {
						d.beginTeleport(Vec3.atBottomCenterOf(target.above()));
						arrived = true;
					} else if (target != null && d.teleportNextTo(target)) {
						arrived = true;
					} else if (timeout <= 0) {
						ticks = 0;
						queue.clear();
						return;
					} else {
						d.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 0.8D);
					}
				}
				if (!arrived)
					return;
			}
			d.getNavigation().stop();
			onArrive();
			return;
		}
		d.getNavigation().stop();
		if (target != null)
			d.getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
		ticks--;
		work();
	}

	private void onArrive() {
		switch (chore) {
			case CANDLES -> {
				d.playAnim(DomovykEntity.EV_LIGHT);
				actTimer = 0;
			}
			case GUARD -> d.setActivity(DomovykEntity.ACT_GUARD);
			case SLEEP -> {
				d.setActivity(DomovykEntity.ACT_SLEEP);
				if (target != null) // лягає точно на піч
					d.moveTo(target.getX() + 0.5, target.getY() + 1, target.getZ() + 0.5, d.getYRot(), 0);
			}
			case WARM -> d.setActivity(DomovykEntity.ACT_WARM);
			case WINDOW -> d.setActivity(DomovykEntity.ACT_WINDOW);
			case COMB -> d.setActivity(DomovykEntity.ACT_COMB);
			case WEAVE -> d.setActivity(DomovykEntity.ACT_WEAVE);
			case HUM -> d.setActivity(DomovykEntity.ACT_HUM);
			case PET -> {
				d.setActivity(DomovykEntity.ACT_PET);
				if (cat != null)
					cat.setInSittingPose(true);
			}
			case SORT -> {
				d.openContainer(target);
				d.playAnim((byte) 61); // RUMMAGE
				actTimer = 0;
				ticks = 40;
			}
			case MEND -> {
				d.openContainer(target);
				d.playAnim(DomovykEntity.EV_MEND);
				actTimer = 0;
				ticks = 40;
			}
		}
	}

	private void work() {
		ServerLevel level = level();
		switch (chore) {
			case CANDLES -> {
				if (actTimer >= 0 && ++actTimer == 10 && target != null) {
					BlockState s = level.getBlockState(target);
					if (s.getBlock() instanceof CandleBlock) {
						boolean light = !s.getValue(BlockStateProperties.LIT);
						if (light) {
							level.setBlock(target, s.setValue(BlockStateProperties.LIT, true), 11);
							level.playSound(null, target, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.6f, 1.2f);
						} else {
							AbstractCandleBlock.extinguish(null, s, level, target);
						}
					}
				}
				if (actTimer >= 20) {
					queue.remove(0);
					arrived = false;
					actTimer = -1;
					timeout = 160;
					spot = null;
					moveOn();
				}
			}
			case GUARD -> {
				if (ticks % 80 == 0 && d.getRandom().nextInt(3) == 0)
					level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.FOX_SNIFF, SoundSource.NEUTRAL, 0.4f, 0.7f);
			}
			case SLEEP -> {
				if (ticks % 60 == 0) {
					level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.FOX_SLEEP, SoundSource.NEUTRAL, 0.5f, 0.6f);
					level.sendParticles(ParticleTypes.CLOUD, d.getX(), d.getY() + 0.4, d.getZ(), 1, 0.02, 0.02, 0.02, 0.002);
				}
			}
			case WARM -> {
				if (ticks % 40 == 0 && target != null)
					level.sendParticles(ParticleTypes.SMALL_FLAME, target.getX() + 0.5, target.getY() + 0.9, target.getZ() + 0.5, 1, 0.1, 0.05, 0.1, 0.002);
			}
			case COMB -> {
				if (ticks % 30 == 0)
					level.sendParticles(ParticleTypes.WHITE_ASH, d.getX(), d.getY() + 0.5, d.getZ(), 2, 0.1, 0.1, 0.1, 0.002);
			}
			case WEAVE -> {
				if (ticks % 40 == 0)
					level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.BAMBOO_WOOD_HIT, SoundSource.NEUTRAL, 0.3f, 1.6f);
			}
			case HUM -> {
				if (ticks % 30 == 0) {
					float pitch = 0.6F + d.getRandom().nextInt(6) * 0.1F;
					level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.NEUTRAL, 0.25f, pitch);
					level.sendParticles(ParticleTypes.NOTE, d.getX(), d.getY() + 1.0, d.getZ(), 1, 0.2, 0.1, 0.2, d.getRandom().nextDouble());
				}
			}
			case PET -> {
				if (cat != null) {
					// кіт лежить на колінах
					Vec3 lap = d.position().add(Vec3.directionFromRotation(0, d.yBodyRot).scale(0.3)).add(0, 0.25, 0);
					cat.getNavigation().stop();
					cat.moveTo(lap.x, lap.y, lap.z, d.yBodyRot + 90, 0);
					cat.setDeltaMovement(Vec3.ZERO);
					cat.setInSittingPose(true);
					d.getLookControl().setLookAt(cat);
					if (ticks % 40 == 0) {
						level.sendParticles(ParticleTypes.HEART, cat.getX(), cat.getY() + 0.5, cat.getZ(), 1, 0.1, 0.1, 0.1, 0);
						level.playSound(null, cat.getX(), cat.getY(), cat.getZ(), SoundEvents.CAT_PURR, SoundSource.NEUTRAL, 0.7f, 1f);
					}
				}
			}
			case SORT -> {
				if (++actTimer == 30 && target != null)
					sort(d.containerAt(target));
			}
			case MEND -> {
				if (actTimer >= 0 && ++actTimer % 10 == 0) {
					level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.2f, 1.8f);
					level.sendParticles(ParticleTypes.CRIT, target.getX() + 0.5, target.getY() + 1, target.getZ() + 0.5, 3, 0.2, 0.1, 0.2, 0.1);
				}
				if (actTimer == 35 && target != null)
					mend(d.containerAt(target));
			}
			default -> {
			}
		}
	}

	/** Складає однакові речі докупи й розкладає скриню по порядку. */
	private void sort(@Nullable Container c) {
		if (c == null)
			return;
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < c.getContainerSize(); i++) {
			ItemStack s = c.removeItemNoUpdate(i);
			if (s.isEmpty())
				continue;
			for (ItemStack t : items) {
				if (ItemStack.isSameItemSameTags(s, t) && t.getCount() < t.getMaxStackSize()) {
					int move = Math.min(s.getCount(), t.getMaxStackSize() - t.getCount());
					t.grow(move);
					s.shrink(move);
					if (s.isEmpty())
						break;
				}
			}
			if (!s.isEmpty())
				items.add(s);
		}
		items.sort(Comparator.comparing(s -> String.valueOf(ForgeRegistries.ITEMS.getKey(s.getItem()))));
		for (int i = 0; i < items.size() && i < c.getContainerSize(); i++)
			c.setItem(i, items.get(i));
		c.setChanged();
		d.notifyNearby(target, "§6" + d.getIdentity().name() + " §7поскладав речі у скрині по порядку.", 16, false);
	}

	/** Підлагоджує одне знаряддя у скрині. */
	private void mend(@Nullable Container c) {
		int slot = damagedSlot(c);
		if (slot < 0)
			return;
		ItemStack s = c.getItem(slot);
		float part = d.getIdentity().character == DomovykIdentity.Character.MASTER ? 0.25F : 0.1F;
		s.setDamageValue(Math.max(0, s.getDamageValue() - Math.max(1, Math.round(s.getMaxDamage() * part))));
		c.setChanged();
		d.notifyNearby(target, "§6" + d.getIdentity().name() + " §7підлагодив " + s.getHoverName().getString() + ".", 16, true);
	}

	@Override
	public void stop() {
		if (chore == Chore.PET && cat != null) {
			cat.setInSittingPose(false);
			cat.setLying(false);
		}
		d.setActivity(DomovykEntity.ACT_NONE);
		chore = null;
		cat = null;
		queue.clear();
		cooldown = 300 + d.getRandom().nextInt(600);
		d.restCooldown = Math.max(d.restCooldown, 200);
	}
}
