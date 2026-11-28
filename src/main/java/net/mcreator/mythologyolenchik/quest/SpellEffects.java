package net.mcreator.mythologyolenchik.quest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Чотири інші школи (документ «Прогресія», III.2) — загальні обробники, без «if (моб == ...)».
 * Кожен виклик повертає відкат у тіках (0 — нічого не сталося, силу не списано).
 *
 * Жаринка: I запалює свічку/багаття/торт зі свічкою; II — струмінь жару: топить лід і сніг, палить павутину, підпалює моба;
 *   III — запалює всі свічки й багаття довкола; IV — підпалює ворожих істот у конусі.
 * Путування: I — сповільнює й «зв'язує» одну звичайну істоту; II — тримає важіль/дерев'яні двері, люк, хвіртку відчиненими;
 *   III — дві цілі або одна велика не-бос; IV — сіть: усі звичайні вороги довкола.
 * Зрушення: I — штовхає вагонетку, човен, предмет (або притягує далекий предмет); II — зсуває позначений важкий камінь (POI);
 *   III — підіймає ціль у повітря; IV — хвиля, що відкидає все легке довкола.
 * Обережне коло: I — мале коло на 60 с, нечисть і вороги не заходять; II — на порозі (центр — двері, 3 хв);
 *   III — ширше, 5 хв; IV — нерушиме коло, 10 хв.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class SpellEffects {
	/** Гачок Зрушення II для позначених рухомих мас у скарбницях: (гравець, блок) → true, якщо зрушено. */
	public static BiPredicate<ServerPlayer, BlockPos> MASS = (p, pos) -> false;

	/** Приймачі скарбниць (settlement.Treasures): (гравець, блок, тип дії) → true, якщо блок — механізм скарбниці. */
	public interface Receiver {
		boolean test(ServerPlayer p, BlockPos pos, String type);
	}

	public static Receiver RECEIVER = (p, pos, type) -> false;

	private static final List<Ward> WARDS = new ArrayList<>();
	private static final List<Hold> HOLDS = new ArrayList<>();

	private record Ward(ServerLevel level, Vec3 center, double radius, long until, boolean all) {}

	private record Hold(ServerLevel level, BlockPos pos, BlockState before, long until) {}

	private SpellEffects() {
	}

	static int cast(ServerPlayer p, CompoundTag d, Adventurer.Spell spell, int tier) {
		return switch (spell) {
			case EMBER -> ember(p, d, tier);
			case BIND -> bind(p, d, tier);
			case SHIFT -> shift(p, d, tier);
			case WARD -> ward(p, d, tier);
			default -> 0;
		};
	}

	// ------------------------------------------------------------------ спільне

	private static BlockHitResult block(ServerPlayer p, double reach) {
		Vec3 eye = p.getEyePosition();
		return p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(reach)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
	}

	/** Найближча за прицілом жива ціль (у конусі ~8°), видима. */
	private static <T extends Entity> T target(ServerPlayer p, Class<T> type, double reach, double cosMin) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		T best = null;
		double bestScore = -1;
		for (T e : p.level().getEntitiesOfClass(type, p.getBoundingBox().inflate(reach), x -> x != p && x.isAlive() && !x.isSpectator())) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length(), cos = to.normalize().dot(look);
			if (dist > reach || cos < cosMin || !p.hasLineOfSight(e))
				continue;
			double score = cos - dist * .002;
			if (score > bestScore) {
				best = e;
				bestScore = score;
			}
		}
		return best;
	}

	private static boolean ordinary(LivingEntity e) {
		return e.getMaxHealth() <= 60 && e.getBbHeight() <= 3.2F;
	}

	private static boolean pvpOk(ServerPlayer p, Entity e) {
		return !(e instanceof Player other) || p.server.isPvpAllowed() && !other.isCreative() && p.canHarmPlayer(other);
	}

	private static void say(ServerPlayer p, String text) {
		p.displayClientMessage(Component.literal("§7" + text), true);
	}

	private static void sparks(ServerLevel level, Vec3 at, int n) {
		level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, n, .15, .15, .15, .01);
		level.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, n / 2 + 1, .2, .2, .2, .02);
	}

	// ------------------------------------------------------------------ Жаринка

	private static boolean lightable(BlockState s) {
		return s.getBlock() instanceof CampfireBlock && !s.getValue(CampfireBlock.LIT) && !s.getValue(CampfireBlock.WATERLOGGED)
				|| (s.getBlock() instanceof CandleBlock || s.getBlock() instanceof CandleCakeBlock) && !s.getValue(AbstractCandleBlock.LIT)
						&& !(s.hasProperty(BlockStateProperties.WATERLOGGED) && s.getValue(BlockStateProperties.WATERLOGGED));
	}

	private static void light(ServerLevel level, BlockPos pos, BlockState s) {
		level.setBlock(pos, s.setValue(BlockStateProperties.LIT, true), 11);
		sparks(level, Vec3.atCenterOf(pos), 6);
	}

	private static int ember(ServerPlayer p, CompoundTag d, int tier) {
		ServerLevel level = p.serverLevel();
		BlockHitResult aim = block(p, 8);
		if (aim.getType() == HitResult.Type.BLOCK && RECEIVER.test(p, aim.getBlockPos(), tier >= 2 ? "ember2" : "ember1")) {
			Spells.spend(p, d, 15);
			sparks(level, Vec3.atCenterOf(aim.getBlockPos()), 8);
			return 30;
		}
		if (tier >= 3 && p.isShiftKeyDown()) {
			// III «Вогняне коло»: усі свічки й багаття в радіусі 7
			List<BlockPos> list = new ArrayList<>();
			for (BlockPos q : BlockPos.betweenClosed(p.blockPosition().offset(-7, -3, -7), p.blockPosition().offset(7, 4, 7)))
				if (lightable(level.getBlockState(q)))
					list.add(q.immutable());
			if (list.isEmpty()) {
				say(p, "Довкола нема чого запалити.");
				return 0;
			}
			if (!Spells.spend(p, d, 30))
				return 0;
			for (BlockPos q : list)
				light(level, q, level.getBlockState(q));
			level.playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .6F, 1.3F);
			return 60;
		}
		if (tier >= 4) {
			// IV «Палахкотіння»: ворожі істоти в конусі займаються
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			List<LivingEntity> hit = new ArrayList<>();
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), x -> x instanceof Enemy && x.isAlive())) {
				Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
				if (to.length() <= 8 && to.normalize().dot(look) > Math.cos(Math.toRadians(30)) && p.hasLineOfSight(e))
					hit.add(e);
			}
			if (!hit.isEmpty()) {
				if (!Spells.spend(p, d, 40))
					return 0;
				for (LivingEntity e : hit) {
					e.setSecondsOnFire(5);
					sparks(level, e.getBoundingBox().getCenter(), 10);
				}
				level.playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, .6F, 1.1F);
				return 80;
			}
		}
		BlockHitResult hit = block(p, 8);
		BlockPos pos = hit.getBlockPos();
		BlockState s = level.getBlockState(pos);
		if (hit.getType() == HitResult.Type.BLOCK && lightable(s)) {
			if (!Spells.spend(p, d, 15))
				return 0;
			light(level, pos, s);
			level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, .8F, 1.2F);
			return 30;
		}
		if (tier >= 2) {
			// II «Жар у долоні»: короткий струмінь на 4 блоки
			LivingEntity mob = target(p, LivingEntity.class, 5, Math.cos(Math.toRadians(12)));
			if (mob != null && pvpOk(p, mob)) {
				if (!Spells.spend(p, d, 25))
					return 0;
				mob.setSecondsOnFire(3);
				sparks(level, mob.getBoundingBox().getCenter(), 12);
				level.playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .6F, 1.4F);
				return 50;
			}
			List<BlockPos> melt = new ArrayList<>();
			if (hit.getType() == HitResult.Type.BLOCK && hit.getLocation().distanceTo(p.getEyePosition()) <= 5)
				for (BlockPos q : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
					BlockState b = level.getBlockState(q);
					if (b.is(BlockTags.ICE) || b.is(Blocks.SNOW) || b.is(Blocks.SNOW_BLOCK) || b.is(Blocks.POWDER_SNOW) || b.is(Blocks.COBWEB))
						melt.add(q.immutable());
				}
			if (!melt.isEmpty()) {
				if (!Spells.spend(p, d, 25))
					return 0;
				for (BlockPos q : melt) {
					BlockState b = level.getBlockState(q);
					boolean water = (b.is(Blocks.ICE) || b.is(Blocks.FROSTED_ICE)) && !level.dimensionType().ultraWarm();
					level.setBlock(q, water ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
					level.sendParticles(b.is(Blocks.COBWEB) ? ParticleTypes.SMOKE : ParticleTypes.CLOUD, q.getX() + .5, q.getY() + .5, q.getZ() + .5, 4, .3, .3, .3, .01);
				}
				level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .7F, 1.6F);
				return 50;
			}
		}
		say(p, tier >= 2 ? "Жарові нема за що вхопитися: свічка, багаття, лід, павутина чи істота поруч." : "Іскрі нема чого запалити: свічка чи багаття в межах 8 блоків.");
		return 0;
	}

	// ------------------------------------------------------------------ Путування

	private static void tie(ServerLevel level, LivingEntity e, int ticks) {
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 4, false, true));
		e.setDeltaMovement(e.getDeltaMovement().multiply(.1, 1, .1));
		e.hurtMarked = true;
		if (e instanceof Mob mob)
			mob.getNavigation().stop();
		level.sendParticles(ParticleTypes.ENCHANT, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 20, .4, .5, .4, .2);
	}

	private static int bind(ServerPlayer p, CompoundTag d, int tier) {
		ServerLevel level = p.serverLevel();
		BlockHitResult hit = block(p, 8);
		if (tier >= 2 && hit.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = hit.getBlockPos();
			BlockState s = level.getBlockState(pos);
			if (!(s.getBlock() instanceof LeverBlock) && RECEIVER.test(p, pos, "bind")) {
				Spells.spend(p, d, 25);
				level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + .5, pos.getY() + .7, pos.getZ() + .5, 24, .3, .4, .3, .3);
				return 40;
			}
			boolean wooden = !s.is(Blocks.IRON_DOOR) && !s.is(Blocks.IRON_TRAPDOOR);
			if (s.getBlock() instanceof LeverBlock || wooden && (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock)) {
				if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) {
					pos = pos.below();
					s = level.getBlockState(pos);
				}
				if (!Spells.spend(p, d, 25))
					return 0;
				BlockState held = s.getBlock() instanceof LeverBlock ? s.setValue(LeverBlock.POWERED, true) : s.setValue(BlockStateProperties.OPEN, true);
				level.setBlock(pos, held, 3);
				if (s.getBlock() instanceof LeverBlock)
					level.updateNeighborsAt(pos, s.getBlock());
				HOLDS.add(new Hold(level, pos, s, level.getGameTime() + (tier >= 4 ? 200 : 120)));
				level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + .5, pos.getY() + .7, pos.getZ() + .5, 24, .3, .4, .3, .3);
				level.playSound(null, pos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1F, .8F);
				RECEIVER.test(p, pos, "bind");
				return 40;
			}
		}
		if (tier >= 4 && p.isShiftKeyDown()) {
			List<LivingEntity> all = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(5),
					x -> x instanceof Enemy && x.isAlive() && ordinary(x) && pvpOk(p, x));
			if (all.isEmpty()) {
				say(p, "Сіті нема кого вловити.");
				return 0;
			}
			if (!Spells.spend(p, d, 45))
				return 0;
			for (LivingEntity e : all)
				tie(level, e, 80);
			level.playSound(null, p.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1F, .6F);
			return 100;
		}
		LivingEntity e = target(p, LivingEntity.class, 12, Math.cos(Math.toRadians(8)));
		if (e == null || !pvpOk(p, e)) {
			say(p, tier >= 2 ? "Пута ні за що не зачепились: потрібна істота, важіль, двері чи люк." : "Зачіп не має кого спіймати.");
			return 0;
		}
		boolean big = !ordinary(e);
		if (big && (tier < 3 || e.getMaxHealth() > 150)) {
			say(p, "Ця істота завелика для вузла.");
			return 0;
		}
		if (!Spells.spend(p, d, 25))
			return 0;
		tie(level, e, big ? 40 : tier >= 3 ? 90 : 60);
		if (tier >= 3) {
			LivingEntity second = null;
			for (LivingEntity o : level.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(4), x -> x != e && x != p && x.isAlive() && ordinary(x)
					&& x instanceof Enemy))
				if (second == null || o.distanceToSqr(e) < second.distanceToSqr(e))
					second = o;
			if (second != null)
				tie(level, second, 60);
		}
		level.playSound(null, e.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1F, 1.1F);
		return 50;
	}

	// ------------------------------------------------------------------ Зрушення

	private static boolean light(Entity e) {
		return e instanceof ItemEntity || e instanceof AbstractMinecart || e instanceof Boat
				|| e.getType().builtInRegistryHolder().key().location().getPath().contains("cart")
				|| e.getType().builtInRegistryHolder().key().location().getPath().contains("sled");
	}

	private static int shift(ServerPlayer p, CompoundTag d, int tier) {
		ServerLevel level = p.serverLevel();
		Vec3 look = p.getLookAngle();
		if (tier >= 4 && p.isShiftKeyDown()) {
			List<Entity> around = level.getEntities(p, p.getBoundingBox().inflate(5),
					x -> x.isAlive() && (light(x) || x instanceof LivingEntity l && ordinary(l) && pvpOk(p, x)));
			if (around.isEmpty()) {
				say(p, "Довкола нічого легкого — хвилі нема кого відкинути.");
				return 0;
			}
			if (!Spells.spend(p, d, 45))
				return 0;
			for (Entity e : around) {
				Vec3 away = e.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(1.1);
				e.setDeltaMovement(away.x, .45, away.z);
				e.hurtMarked = true;
			}
			level.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + .3, p.getZ(), 3, 1, .1, 1, 0);
			level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, .4F, 1.6F);
			return 100;
		}
		if (tier >= 2) {
			BlockHitResult hit = block(p, 8);
			if (hit.getType() == HitResult.Type.BLOCK && (MASS.test(p, hit.getBlockPos()) || RECEIVER.test(p, hit.getBlockPos(), tier >= 3 ? "shift3" : "shift2"))) {
				if (!Spells.spend(p, d, 30)) {
					return 0;
				}
				return 60;
			}
		}
		Entity e = target(p, Entity.class, 14, Math.cos(Math.toRadians(8)));
		if (e != null && tier >= 3 && e instanceof LivingEntity l && ordinary(l) && pvpOk(p, e) && p.isShiftKeyDown()) {
			if (!Spells.spend(p, d, 35))
				return 0;
			l.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40, 1, false, true));
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, l.getX(), l.getY() + .3, l.getZ(), 20, .3, .2, .3, .02);
			return 60;
		}
		if (e == null || !light(e)) {
			say(p, "Поштовху нема що зрушити: вагонетка, човен, віз чи річ на землі.");
			return 0;
		}
		if (!Spells.spend(p, d, 20))
			return 0;
		double dist = e.distanceTo(p);
		Vec3 v = e instanceof ItemEntity && dist > 5 ? p.getEyePosition().subtract(e.position()).normalize().scale(.9).add(0, .2, 0)
				: new Vec3(look.x, 0, look.z).normalize().scale(e instanceof ItemEntity ? .8 : 1.2).add(0, .15, 0);
		if (tier >= 3)
			v = v.scale(1.3);
		e.setDeltaMovement(v);
		e.hurtMarked = true;
		level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + .4, e.getZ(), 8, .3, .2, .3, .1);
		level.playSound(null, e.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, .4F, 1.5F);
		return 40;
	}

	// ------------------------------------------------------------------ Обережне коло

	private static int ward(ServerPlayer p, CompoundTag d, int tier) {
		ServerLevel level = p.serverLevel();
		Vec3 center = p.position();
		if (tier >= 2) {
			BlockHitResult hit = block(p, 6);
			if (hit.getType() == HitResult.Type.BLOCK && level.getBlockState(hit.getBlockPos()).getBlock() instanceof DoorBlock)
				center = Vec3.atBottomCenterOf(hit.getBlockPos());
		}
		if (!p.onGround() && center == p.position()) {
			say(p, "Коло малюють, стоячи на землі.");
			return 0;
		}
		int cost = new int[] {0, 35, 40, 45, 55}[tier];
		if (!Spells.spend(p, d, cost))
			return 0;
		double radius = new double[] {0, 4, 5, 6, 8}[tier];
		int seconds = new int[] {0, 60, 180, 300, 600}[tier];
		WARDS.removeIf(w -> w.level() == level && w.center().distanceTo(p.position()) < 3);
		WARDS.add(new Ward(level, center, radius, level.getGameTime() + seconds * 20L, tier >= 4));
		ring(level, center, radius, 48);
		RECEIVER.test(p, BlockPos.containing(center), "ward");
		level.playSound(null, BlockPos.containing(center), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1F, .8F);
		say(p, "Коло замкнулося — на " + (seconds >= 60 ? seconds / 60 + " хв" : seconds + " с") + ".");
		return 100;
	}

	private static void ring(ServerLevel level, Vec3 c, double r, int n) {
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * r, c.y + .1, c.z + Math.sin(a) * r, 1, 0, .02, 0, 0);
		}
	}

	// ------------------------------------------------------------------ тік: кола й утримання

	@SubscribeEvent
	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		HOLDS.removeIf(h -> {
			if (h.level().getServer() != event.getServer())
				return true;
			if (h.level().getGameTime() < h.until())
				return false;
			if (h.level().isLoaded(h.pos())) {
				BlockState now = h.level().getBlockState(h.pos());
				if (now.getBlock() == h.before().getBlock()) {
					BlockState back = now.getBlock() instanceof LeverBlock ? now.setValue(LeverBlock.POWERED, h.before().getValue(LeverBlock.POWERED))
							: now.setValue(BlockStateProperties.OPEN, h.before().getValue(BlockStateProperties.OPEN));
					h.level().setBlock(h.pos(), back, 3);
					if (now.getBlock() instanceof LeverBlock)
						h.level().updateNeighborsAt(h.pos(), now.getBlock());
				}
			}
			return true;
		});
		if (WARDS.isEmpty())
			return;
		WARDS.removeIf(w -> w.level().getServer() != event.getServer() || w.level().getGameTime() > w.until());
		for (Ward w : WARDS) {
			ServerLevel level = w.level();
			long t = level.getGameTime();
			if (t % 5 != 0)
				continue;
			if (t % 20 == 0)
				ring(level, w.center(), w.radius(), 24);
			AABB box = new AABB(w.center(), w.center()).inflate(w.radius() + 1, 3, w.radius() + 1);
			for (Mob m : level.getEntitiesOfClass(Mob.class, box, x -> x instanceof Enemy && x.isAlive())) {
				if (!w.all() && !ordinary(m))
					continue;
				Vec3 off = m.position().subtract(w.center()).multiply(1, 0, 1);
				double dist = off.length();
				if (dist > w.radius() + .6)
					continue;
				Vec3 out = dist < .01 ? new Vec3(1, 0, 0) : off.scale(1 / dist);
				m.setDeltaMovement(out.x * .5, Math.max(m.getDeltaMovement().y, .1), out.z * .5);
				m.hurtMarked = true;
				if (m.getTarget() != null && m.getTarget().position().distanceTo(w.center()) < w.radius())
					m.setTarget(null);
				level.sendParticles(ParticleTypes.ENCHANTED_HIT, m.getX(), m.getY() + 1, m.getZ(), 3, .2, .3, .2, .05);
			}
		}
	}

	/** Чи стоїть точка всередині діючого кола (для інших систем — нечисті, квестів). */
	public static boolean warded(Level level, Vec3 at) {
		for (Ward w : WARDS)
			if (w.level() == level && w.center().distanceTo(at) <= w.radius())
				return true;
		return false;
	}
}
