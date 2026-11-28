package net.mcreator.mythologyolenchik.entity;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.BossEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.home.HouseDecay;
import net.mcreator.mythologyolenchik.home.HomeContent;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.List;
import java.util.EnumSet;
import java.util.ArrayList;

/**
 * Розгніваний Домовик — міні-бос. Той самий дід, але злий: виростає, очі червоніють, у хаті гасне світло.
 *
 * Фаза 1 (повне здоров'я): б'є віником зблизька, жбурляє хатнє начиння, зникає й з'являється за спиною.
 * Фаза 2 (менше 2/3): + здіймає пилову бурю (сліпить, засипає хату пилом), крутиться дзиґою з віником.
 * Фаза 3 (менше 1/3): + гнів печі (печі в хаті плюються вогнем), «душить» (піднімає й давить гравця; удар перериває).
 * На кожній новій фазі — рик (не вразливий, відкидає всіх).
 *
 * Кінець: якщо дід знесилений — зникає назавжди (хата проклята, треба очищати й шукати нового).
 * Якщо гравець загинув чи втік — вгамовується, але ображений: знову чекає люльку, прихильність 0, хата в безладі.
 */
public class DomovykBoss {
	public static final float BOSS_HEALTH = 150F, NORMAL_HEALTH = 16F;
	private static final int TRANSFORM_TICKS = 60, VANISH_TICKS = 40, ROAR_TICKS = 30, LOST_LIMIT = 20 * 20;

	private enum Attack {
		NONE, SWIPE, THROW, BLINK, CAST, SPIN, STOVE, CHOKE, ROAR
	}

	private final DomovykEntity d;
	private final ServerBossEvent bar;
	@Nullable
	private UUID target;
	private int phase = 0, transformTicks = TRANSFORM_TICKS, vanishTicks = -1, lostTicks, cooldown = 30;
	private Attack attack = Attack.NONE;
	private int attackTicks;
	@Nullable
	private UUID killer;

	private DomovykBoss(DomovykEntity d, Player player) {
		this.d = d;
		this.target = player.getUUID();
		String name = d.getIdentity().name();
		bar = new ServerBossEvent(Component.literal(name + " — розгніваний господар"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
		bar.setDarkenScreen(true);
	}

	/** Дід розгнівався: перетворюється (3 с), гасить світло, сліпить усіх у хаті. */
	public static void begin(DomovykEntity d, Player player) {
		if (d.boss != null || !(d.level() instanceof ServerLevel level))
			return;
		DomovykBoss b = new DomovykBoss(d, player);
		d.boss = b;
		d.setAngry(true);
		d.setRestPose(DomovykEntity.REST_NONE);
		d.setActivity(DomovykEntity.ACT_NONE);
		d.getNavigation().stop();
		d.busyTicks = 0;
		AttributeInstance hp = d.getAttribute(Attributes.MAX_HEALTH);
		if (hp != null)
			hp.setBaseValue(BOSS_HEALTH);
		d.playAnim(DomovykEntity.EV_TRANSFORM);
		level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1f, 0.6f);
		level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 0.6f, 1.6f);
		// у хаті гасне все світло
		for (BlockPos p : d.homeBlocks)
			extinguish(level, p);
		for (Player p : level.getEntitiesOfClass(Player.class, d.homeBox().inflate(6))) {
			p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0));
			p.sendSystemMessage(Component.literal("§4" + d.getIdentity().name() + " розгнівався! §cСвітло в хаті згасло, а дід росте на очах..."));
		}
	}

	private static void extinguish(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		if (s.getBlock() instanceof AbstractCandleBlock && s.getValue(BlockStateProperties.LIT))
			AbstractCandleBlock.extinguish(null, s, level, p);
		else if (s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT))
			level.setBlock(p, s.setValue(CampfireBlock.LIT, false), 11);
		else if (s.getBlock() instanceof TorchBlock || s.getBlock() instanceof WallTorchBlock) {
			if (!(s.getBlock() instanceof net.minecraft.world.level.block.RedstoneTorchBlock) && !(s.getBlock() instanceof net.minecraft.world.level.block.RedstoneWallTorchBlock)
					&& level.random.nextInt(2) == 0)
				level.destroyBlock(p, true);
		}
	}

	/** Повертає звичайний зріст і здоров'я (після бою чи перезаходу у світ). */
	public static void resetAttributes(DomovykEntity d) {
		AttributeInstance hp = d.getAttribute(Attributes.MAX_HEALTH);
		if (hp != null && hp.getBaseValue() != NORMAL_HEALTH)
			hp.setBaseValue(NORMAL_HEALTH);
		if (d.getHealth() > NORMAL_HEALTH)
			d.setHealth(NORMAL_HEALTH);
		d.setAngry(false);
		if (d.getActivity() == DomovykEntity.ACT_ANGRY)
			d.setActivity(DomovykEntity.ACT_NONE);
	}

	public void stopBar() {
		bar.removeAllPlayers();
	}

	@Nullable
	private Player targetPlayer(ServerLevel level) {
		return target == null ? null : level.getPlayerByUUID(target);
	}

	private boolean invulnerable() {
		return transformTicks > 0 || vanishTicks >= 0 || attack == Attack.ROAR;
	}

	// ------------------------------------------------------------------ удари по дідові

	public boolean hurt(DamageSource source, float amount) {
		if (invulnerable()) {
			d.level().playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.6f, 0.6f);
			return false;
		}
		if (source.getEntity() instanceof Player p && !p.isSpectator())
			target = p.getUUID();
		if (attack == Attack.CHOKE) { // удар вириває гравця з дідових рук
			attack = Attack.NONE;
			cooldown = 30;
			d.notifyNearby(d.blockPosition(), "§7Дід відпустив, сичачи від болю!", 24, true);
		}
		boolean r = d.superHurt(source, Math.max(0, Math.min(amount, d.getHealth() - 1.0F)));
		if (r && d.getHealth() <= 1.0F) {
			killer = source.getEntity() instanceof Player p ? p.getUUID() : target;
			startVanish();
		}
		return r;
	}

	private void startVanish() {
		vanishTicks = 0;
		attack = Attack.NONE;
		d.getNavigation().stop();
		d.playAnim(DomovykEntity.EV_VANISH);
		ServerLevel level = (ServerLevel) d.level();
		level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 0.5f, 1.7f);
		for (Player p : level.getEntitiesOfClass(Player.class, d.homeBox().inflate(8)))
			p.sendSystemMessage(Component.literal("§6" + d.getIdentity().name() + ": §c«Не буде тобі ладу в цій хаті... Ніколи!»"));
	}

	/** Гравець загинув або втік: дід вгамовується, але образа лишається. */
	private void calmDown(ServerLevel level, String why) {
		stopBar();
		d.boss = null;
		resetAttributes(d);
		d.setHealth(NORMAL_HEALTH);
		d.setQuestStage(DomovykEntity.STAGE_QUEST);
		d.setAffection(0);
		d.playAnim((byte) 66); // TELEPORT_IN — «зменшується» назад
		if (d.lastScan != null)
			HouseDecay.ruin(level, d.lastScan);
		for (Player p : level.getEntitiesOfClass(Player.class, d.homeBox().inflate(48)))
			p.sendSystemMessage(Component.literal("§6" + d.getIdentity().name() + " §7" + why + " §8Та образа лишилася: хата в безладі, а без нової люльки дід і говорити не схоче."));
	}

	// ------------------------------------------------------------------ щотіку

	public void tick(ServerLevel level) {
		bar.setProgress(Math.max(0, Math.min(1, d.getHealth() / d.getMaxHealth())));
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, d.getBoundingBox().inflate(40)))
			bar.addPlayer(p);
		for (ServerPlayer p : new ArrayList<>(bar.getPlayers()))
			if (!p.isAlive() || p.level() != level || p.distanceToSqr(d) > 48 * 48)
				bar.removePlayer(p);

		if (vanishTicks >= 0) {
			vanishTicks++;
			level.sendParticles(ParticleTypes.LARGE_SMOKE, d.getX(), d.getY() + 0.8, d.getZ(), 4, 0.3, 0.5, 0.3, 0.02);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, d.getX(), d.getY() + 0.8, d.getZ(), 2, 0.3, 0.5, 0.3, 0.01);
			if (vanishTicks >= VANISH_TICKS) {
				stopBar();
				d.boss = null;
				Player k = killer == null ? null : level.getPlayerByUUID(killer);
				d.banish(k);
			}
			return;
		}
		if (transformTicks > 0) {
			transformTicks--;
			d.getNavigation().stop();
			level.sendParticles(ParticleTypes.SMOKE, d.getX(), d.getY() + 0.5, d.getZ(), 3, 0.3, 0.4, 0.3, 0.02);
			if (transformTicks % 10 == 0)
				level.sendParticles(ParticleTypes.ANGRY_VILLAGER, d.getX(), d.getY() + 1.4, d.getZ(), 1, 0.3, 0.2, 0.3, 0);
			if (transformTicks == 0) {
				d.setHealth(d.getMaxHealth());
				d.setActivity(DomovykEntity.ACT_ANGRY);
				phase = 1;
				roar(level);
			}
			return;
		}

		Player t = targetPlayer(level);
		if (t != null && t.isDeadOrDying()) {
			calmDown(level, "вгамувався, побачивши, що кривдника вже нема.");
			return;
		}
		if (t == null || t.isSpectator() || t.level() != level || t.distanceToSqr(d) > 28 * 28) {
			// шукаємо іншого кривдника поруч
			Player near = level.getNearestPlayer(d, 16);
			if (near != null && !near.isSpectator() && !near.isCreative()) {
				target = near.getUUID();
				lostTicks = 0;
			} else if (++lostTicks > LOST_LIMIT) {
				calmDown(level, "довго бурчав, гупав ногами — та й вгамувався.");
			}
			return;
		}
		lostTicks = 0;

		// нова фаза
		float frac = d.getHealth() / d.getMaxHealth();
		int want = frac > 0.66F ? 1 : frac > 0.33F ? 2 : 3;
		if (want > phase && attack == Attack.NONE) {
			phase = want;
			roar(level);
			String[] lines = {"", "", "«Ах ти ж... Начувайся! Я тебе пилом засиплю!»", "«Уся хата на тебе повстане! Сама піч тебе спалить!»"};
			d.notifyNearby(d.blockPosition(), "§4" + d.getIdentity().name() + ": §c" + lines[phase], 32, true);
		}
	}

	private void roar(ServerLevel level) {
		attack = Attack.ROAR;
		attackTicks = 0;
		d.getNavigation().stop();
		d.playAnim(DomovykEntity.EV_ROAR);
		level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.2f, 1.3f);
	}

	// ------------------------------------------------------------------ бій (через ціль, щоб інші цілі не заважали)

	private void goalTick() {
		if (!(d.level() instanceof ServerLevel level) || invulnerableNoFight())
			return;
		Player t = targetPlayer(level);
		if (t == null)
			return;
		d.getLookControl().setLookAt(t, 40f, 40f);
		double dist = d.distanceToSqr(t);
		if (attack != Attack.NONE) {
			attackTicks++;
			runAttack(level, t, dist);
			return;
		}
		if (cooldown > 0)
			cooldown--;
		if (!d.isTeleporting())
			d.getNavigation().moveTo(t, dist > 16 ? 1.25D : 1.0D);
		if (cooldown > 0 || d.isTeleporting())
			return;
		List<Attack> opts = new ArrayList<>();
		if (dist < 3.2 * 3.2) {
			opts.add(Attack.SWIPE);
			opts.add(Attack.SWIPE);
			if (phase >= 2)
				opts.add(Attack.SPIN);
			if (phase >= 3)
				opts.add(Attack.CHOKE);
		} else {
			opts.add(Attack.THROW);
			opts.add(Attack.BLINK);
			if (phase >= 2)
				opts.add(Attack.CAST);
			if (phase >= 3) {
				opts.add(Attack.STOVE);
				opts.add(Attack.CHOKE);
			}
		}
		startAttack(level, opts.get(d.getRandom().nextInt(opts.size())), t);
	}

	private boolean invulnerableNoFight() {
		return transformTicks > 0 || vanishTicks >= 0;
	}

	private void startAttack(ServerLevel level, Attack a, Player t) {
		attack = a;
		attackTicks = 0;
		switch (a) {
			case SWIPE -> d.playAnim(DomovykEntity.EV_SWIPE);
			case THROW -> d.playAnim(DomovykEntity.EV_THROW);
			case BLINK -> {
				// зникає й з'являється за спиною
				Vec3 back = t.position().subtract(t.getLookAngle().multiply(1.6, 0, 1.6));
				d.beginTeleport(new Vec3(back.x, t.getY(), back.z));
			}
			case CAST, STOVE -> {
				d.playAnim(DomovykEntity.EV_CAST);
				level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1f, 0.8f);
			}
			case SPIN -> {
				d.playAnim(DomovykEntity.EV_SPIN);
				level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1f, 0.6f);
			}
			case CHOKE -> {
				// стрибає до гравця й хапає
				Vec3 front = t.position().add(t.getLookAngle().multiply(0.9, 0, 0.9));
				d.teleportTo(front.x, t.getY(), front.z);
				d.playAnim(DomovykEntity.EV_CHOKE);
				level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 0.8f, 1.5f);
				t.sendSystemMessage(Component.literal("§4Дід душить тебе! §7Удар його — і він відпустить."));
			}
			default -> {
			}
		}
		d.getNavigation().stop();
	}

	private void endAttack(int cd) {
		attack = Attack.NONE;
		cooldown = cd - phase * 6;
	}

	private void runAttack(ServerLevel level, Player t, double dist) {
		int at = attackTicks;
		switch (attack) {
			case ROAR -> {
				if (at == 8) {
					for (Player p : level.getEntitiesOfClass(Player.class, d.getBoundingBox().inflate(6))) {
						Vec3 push = p.position().subtract(d.position()).normalize().scale(1.2);
						p.push(push.x, 0.45, push.z);
						p.hurtMarked = true;
						p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
					}
					level.sendParticles(ParticleTypes.SONIC_BOOM, d.getX(), d.getY() + 1, d.getZ(), 1, 0, 0, 0, 0);
				}
				if (at >= ROAR_TICKS)
					endAttack(30);
			}
			case SWIPE -> {
				d.getNavigation().stop();
				if (at == 7 && dist < 3.6 * 3.6) {
					t.hurt(d.damageSources().mobAttack(d), 4 + phase);
					Vec3 push = t.position().subtract(d.position()).normalize().scale(0.8);
					t.push(push.x, 0.3, push.z);
					t.hurtMarked = true;
					level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1f, 0.8f);
					level.sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY() + 1, t.getZ(), 1, 0, 0, 0, 0);
				}
				if (at >= 14)
					endAttack(25);
			}
			case THROW -> {
				d.getNavigation().stop();
				if (at == 10) {
					int n = phase >= 3 ? 3 : 1;
					for (int i = 0; i < n; i++)
						throwAt(level, t, (i - (n - 1) / 2F) * 0.12F);
				}
				if (at >= 18)
					endAttack(30);
			}
			case BLINK -> {
				if (at >= 12) {
					attack = Attack.NONE;
					startAttack(level, Attack.SWIPE, t);
				}
			}
			case CAST -> {
				d.getNavigation().stop();
				if (at < 20)
					level.sendParticles(ParticleTypes.WHITE_ASH, d.getX(), d.getY() + 1.2, d.getZ(), 6, 0.6, 0.5, 0.6, 0.02);
				if (at == 20)
					dustStorm(level, t);
				if (at >= 30)
					endAttack(60);
			}
			case STOVE -> {
				d.getNavigation().stop();
				if (at == 20)
					stoveWrath(level, t);
				if (at >= 30)
					endAttack(60);
			}
			case SPIN -> {
				d.getNavigation().moveTo(t, 0.9D);
				if (at >= 5 && at <= 25 && at % 5 == 0) {
					level.sendParticles(ParticleTypes.SWEEP_ATTACK, d.getX(), d.getY() + 0.6, d.getZ(), 3, 1.0, 0.1, 1.0, 0);
					for (Player p : level.getEntitiesOfClass(Player.class, d.getBoundingBox().inflate(2.5))) {
						p.hurt(d.damageSources().mobAttack(d), 2 + phase * 0.5F);
						Vec3 push = p.position().subtract(d.position()).normalize().scale(0.9);
						p.push(push.x, 0.25, push.z);
						p.hurtMarked = true;
					}
				}
				if (at >= 30)
					endAttack(40);
			}
			case CHOKE -> {
				d.getNavigation().stop();
				if (dist > 4 * 4) {
					endAttack(30);
					return;
				}
				t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 12, 0, false, false));
				t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3, false, false));
				if (at % 10 == 0) {
					t.hurt(d.damageSources().indirectMagic(d, d), 1.5F);
					level.sendParticles(ParticleTypes.SQUID_INK, t.getX(), t.getY() + 1.5, t.getZ(), 4, 0.2, 0.2, 0.2, 0.01);
				}
				if (at >= 60)
					endAttack(60);
			}
			default -> endAttack(20);
		}
	}

	private static final ItemStack[] HOUSEHOLD = {new ItemStack(Items.BOWL), new ItemStack(Items.FLOWER_POT), new ItemStack(Items.BREAD), new ItemStack(Items.BUCKET),
			new ItemStack(Items.CANDLE), new ItemStack(Items.WOODEN_SHOVEL), new ItemStack(Items.POTATO), new ItemStack(Items.BRICK)};

	private void throwAt(ServerLevel level, Player t, float spread) {
		if (HomeContent.thrownHouseItem == null)
			return;
		ThrownHouseItem item = new ThrownHouseItem(level, d);
		item.setItem(HOUSEHOLD[d.getRandom().nextInt(HOUSEHOLD.length)].copy());
		item.damage = 3 + phase;
		double dx = t.getX() - d.getX(), dz = t.getZ() - d.getZ();
		double dy = t.getY(0.5) - item.getY();
		double h = Math.sqrt(dx * dx + dz * dz);
		double cos = Math.cos(spread), sin = Math.sin(spread);
		double rx = dx * cos - dz * sin, rz = dx * sin + dz * cos;
		item.shoot(rx, dy + h * 0.15, rz, 1.1F, 2F);
		level.addFreshEntity(item);
		level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.HOSTILE, 1f, 0.6f);
	}

	/** Пилова буря: пил сиплеться на долівку навколо гравця, сліпить і гасить вогники. */
	private void dustStorm(ServerLevel level, Player t) {
		level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1.5f, 0.6f);
		level.sendParticles(ParticleTypes.WHITE_ASH, t.getX(), t.getY() + 1, t.getZ(), 60, 2, 1, 2, 0.05);
		level.sendParticles(ParticleTypes.CLOUD, t.getX(), t.getY() + 1, t.getZ(), 20, 1.5, 0.6, 1.5, 0.02);
		for (Player p : level.getEntitiesOfClass(Player.class, new AABB(t.blockPosition()).inflate(4))) {
			p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
			p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
			p.hurt(d.damageSources().indirectMagic(d, d), 2);
		}
		if (HomeContent.dust != null) {
			List<BlockPos> near = new ArrayList<>();
			for (BlockPos c : d.standCells)
				if (c.closerThan(t.blockPosition(), 4) && level.getBlockState(c).isAir())
					near.add(c);
			for (int i = 0; i < 5 && !near.isEmpty(); i++)
				level.setBlock(near.remove(d.getRandom().nextInt(near.size())), HomeContent.dust.defaultBlockState(), 3);
		}
		for (BlockPos p : d.homeBlocks)
			extinguish(level, p);
	}

	/** Гнів печі: кожна піч у хаті плюється вогнем у гравця (вогонь хату не підпалює). */
	private void stoveWrath(ServerLevel level, Player t) {
		List<BlockPos> stoves = d.findInHome(p -> level.getBlockState(p).getBlock() instanceof AbstractFurnaceBlock);
		if (stoves.isEmpty()) {
			throwAt(level, t, 0);
			return;
		}
		for (int i = 0; i < Math.min(3, stoves.size()); i++) {
			BlockPos s = stoves.get(i);
			BlockState st = level.getBlockState(s);
			Direction facing = st.hasProperty(AbstractFurnaceBlock.FACING) ? st.getValue(AbstractFurnaceBlock.FACING) : Direction.NORTH;
			Vec3 mouth = Vec3.atCenterOf(s).add(facing.getStepX() * 0.7, 0, facing.getStepZ() * 0.7);
			double dx = t.getX() - mouth.x, dy = t.getY(0.5) - mouth.y, dz = t.getZ() - mouth.z;
			SmallFireball fb = new SmallFireball(level, d, dx, dy, dz) {
				@Override
				protected void onHitBlock(BlockHitResult result) {
					// не підпалює хату
				}
			};
			fb.setPos(mouth.x, mouth.y, mouth.z);
			level.addFreshEntity(fb);
			level.setBlock(s, st.setValue(AbstractFurnaceBlock.LIT, true), 3);
			level.playSound(null, s, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1f, 0.7f);
			level.sendParticles(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 10, 0.2, 0.2, 0.2, 0.05);
		}
	}

	// ------------------------------------------------------------------ ціль ШІ: поки гнівається, усе інше відкладено

	static class BossGoal extends Goal {
		private final DomovykEntity d;

		BossGoal(DomovykEntity d) {
			this.d = d;
			setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return d.boss != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (d.boss != null)
				d.boss.goalTick();
		}

		@Override
		public void stop() {
			d.getNavigation().stop();
		}
	}
}
