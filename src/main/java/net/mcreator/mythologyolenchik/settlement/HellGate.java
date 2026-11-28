package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.forest.ForestStory;

import java.util.UUID;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.ArrayDeque;

/**
 * Дорога до пекла закрита. Запалений уперше портал засвічується, блимає, гасне й тріскає з димом, а на нижній
 * обсидіановій балці з'являється чорний біс — сидить, звісивши ноги, і пояснює, що Володар такі проходи позакривав.
 * Розмова з ним відкриває квест «Дорога до пекла»; поки його не завершено, жоден портал не запалюється (і в пекло
 * не пускає взагалі).
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class HellGate {
	private HellGate() {
	}

	static final String TAG = "OlenchikHellDevil", SEEN = "OlenchikHellPortal";
	/** Скільки тіків портал живе: світиться → блимає → гасне. */
	static final int FLICKER_FROM = 14, BREAK_AT = 64, DEVIL_AT = 80, TALK_AT = 92;

	private static final class Fizzle {
		final ServerLevel level;
		final BlockPos fire;
		final UUID player;
		final long start;
		final Map<BlockPos, BlockState> blocks = new HashMap<>();
		boolean lit = true;

		Fizzle(ServerLevel level, BlockPos fire, UUID player, long start) {
			this.level = level;
			this.fire = fire;
			this.player = player;
			this.start = start;
		}
	}

	private static final List<Fizzle> active = new ArrayList<>();
	/** Біс біля порталу → {гравець, коли з'явився, коли зникнути (0 — ще ні)}. */
	private static final Map<Integer, Object[]> devils = new HashMap<>();

	static boolean allowed(Player p) {
		return Quests.isDone(p, Quest.HELL_ROAD);
	}

	private static CompoundTag persisted(Player p) {
		return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
	}

	static boolean seen(Player p) {
		return persisted(p).getBoolean(SEEN);
	}

	private static void markSeen(Player p) {
		CompoundTag t = persisted(p);
		t.putBoolean(SEEN, true);
		p.getPersistentData().put(Player.PERSISTED_NBT_TAG, t);
	}

	// ------------------------------------------------------------------ запалення

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void portal(BlockEvent.PortalSpawnEvent ev) {
		if (!(ev.getLevel() instanceof ServerLevel l) || l.dimension() == Level.NETHER)
			return;
		BlockPos pos = ev.getPos();
		Player p = l.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 24, false);
		if (p != null && allowed(p))
			return; // дорогу знайдено — портал як портал
		if (p == null || seen(p)) {
			ev.setCanceled(true); // нічого не стається: кремінь чиркнув — і все
			return;
		}
		markSeen(p);
		active.add(new Fizzle(l, pos.immutable(), p.getUUID(), l.getGameTime()));
		// здалеку, з-під землі — сміх
		l.playSound(null, pos, SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 1.4F, 0.5F);
		l.playSound(null, pos, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, 0.4F, 0.6F);
	}

	/** Поки дорогу не знайдено — у пекло не пускає ніщо (і портал, що встиг засвітитися, теж). */
	@SubscribeEvent
	public static void travel(EntityTravelToDimensionEvent ev) {
		if (ev.getDimension() != Level.NETHER || ev.getEntity().level().isClientSide())
			return;
		if (ev.getEntity() instanceof Player p) {
			if (!allowed(p)) {
				ev.setCanceled(true);
				p.setPortalCooldown();
			}
			return;
		}
		for (Fizzle f : active)
			if (f.level == ev.getEntity().level() && f.fire.closerThan(ev.getEntity().blockPosition(), 24)) {
				ev.setCanceled(true);
				return;
			}
	}

	@SubscribeEvent
	public static void tick(TickEvent.LevelTickEvent ev) {
		if (ev.phase != TickEvent.Phase.END || !(ev.level instanceof ServerLevel l) || active.isEmpty())
			return;
		long now = l.getGameTime();
		active.removeIf(f -> f.level == l && step(f, now - f.start));
	}

	private static void collect(Fizzle f) {
		ArrayDeque<BlockPos> q = new ArrayDeque<>();
		for (Direction d : Direction.values())
			q.add(f.fire.relative(d));
		q.add(f.fire);
		while (!q.isEmpty() && f.blocks.size() < 441) {
			BlockPos p = q.poll();
			if (f.blocks.containsKey(p) || !p.closerThan(f.fire, 24))
				continue;
			BlockState s = f.level.getBlockState(p);
			if (!s.is(Blocks.NETHER_PORTAL))
				continue;
			f.blocks.put(p.immutable(), s);
			for (Direction d : Direction.values())
				q.add(p.relative(d));
		}
	}

	private static void setLit(Fizzle f, boolean lit) {
		if (f.lit == lit)
			return;
		f.lit = lit;
		for (Map.Entry<BlockPos, BlockState> e : f.blocks.entrySet()) {
			BlockState cur = f.level.getBlockState(e.getKey());
			if (lit ? cur.isAir() : cur.is(Blocks.NETHER_PORTAL))
				f.level.setBlock(e.getKey(), lit ? e.getValue() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	/** Один тік згасання; true — усе скінчилося. */
	private static boolean step(Fizzle f, long age) {
		ServerLevel l = f.level;
		if (age == 1) {
			collect(f);
			if (f.blocks.isEmpty())
				return true;
		}
		if (f.blocks.isEmpty())
			return age > 2;
		Vec3 c = centre(f);
		if (age < BREAK_AT) {
			// світиться — і чим далі, тим частіше гасне, ніби йому бракує подиху
			if (age >= FLICKER_FROM && age % 2 == 0) {
				float off = Mth.clamp((age - FLICKER_FROM) / (float) (BREAK_AT - FLICKER_FROM), 0, 1);
				boolean lit = l.random.nextFloat() > 0.25F + off * 0.6F;
				if (lit != f.lit) {
					setLit(f, lit);
					l.playSound(null, BlockPos.containing(c), lit ? SoundEvents.PORTAL_AMBIENT : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, lit ? 0.5F : 0.35F,
							lit ? 0.5F + off * 0.3F : 1.6F);
				}
			}
			l.sendParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 6, 0.6, 1.0, 0.6, 0.4);
			if (!f.lit)
				l.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 4, 0.5, 0.9, 0.5, 0.01);
			return false;
		}
		if (age == BREAK_AT) {
			setLit(f, false);
			BlockState ps = f.blocks.values().iterator().next();
			for (BlockPos p : f.blocks.keySet()) {
				l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ps), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.1);
				if (l.random.nextInt(3) == 0)
					l.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.02);
			}
			l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, 60, 0.8, 1.2, 0.8, 0.15);
			BlockPos cp = BlockPos.containing(c);
			l.playSound(null, cp, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.2F, 0.45F);
			l.playSound(null, cp, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.7F);
			l.playSound(null, cp, SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 1.0F, 0.45F);
			return false;
		}
		if (age < DEVIL_AT) {
			l.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 2, 0.6, 1.0, 0.6, 0.01);
			return false;
		}
		if (age == DEVIL_AT) {
			spawnDevil(f);
			return false;
		}
		if (age >= TALK_AT) {
			for (Map.Entry<Integer, Object[]> e : devils.entrySet())
				if (f.player.equals(e.getValue()[0]) && l.getEntity(e.getKey()) instanceof MillGuestEntity d && l.getPlayerByUUID(f.player) instanceof ServerPlayer sp) {
					if (sp.distanceTo(d) < 20)
						talk(d, sp);
					else
						sp.sendSystemMessage(Component.literal("§5Чорний біс§7 (здалеку): §f" + OPEN));
					Quests.start(sp, Quest.HELL_ROAD);
				}
			return true;
		}
		return false;
	}

	private static Vec3 centre(Fizzle f) {
		double x = 0, y = 0, z = 0;
		for (BlockPos p : f.blocks.keySet()) {
			x += p.getX();
			y += p.getY();
			z += p.getZ();
		}
		int n = f.blocks.size();
		return new Vec3(x / n + 0.5, y / n + 0.5, z / n + 0.5);
	}

	private static void spawnDevil(Fizzle f) {
		ServerLevel l = f.level;
		Player p = l.getPlayerByUUID(f.player);
		int minY = Integer.MAX_VALUE;
		for (BlockPos b : f.blocks.keySet())
			minY = Math.min(minY, b.getY());
		// нижній ряд — посередині балки
		double sx = 0, sz = 0;
		int n = 0;
		Direction.Axis axis = Direction.Axis.X;
		for (Map.Entry<BlockPos, BlockState> e : f.blocks.entrySet())
			if (e.getKey().getY() == minY) {
				sx += e.getKey().getX();
				sz += e.getKey().getZ();
				n++;
				if (e.getValue().hasProperty(net.minecraft.world.level.block.NetherPortalBlock.AXIS))
					axis = e.getValue().getValue(net.minecraft.world.level.block.NetherPortalBlock.AXIS);
			}
		double x = sx / n + 0.5, z = sz / n + 0.5;
		// сидить на обсидіані, обличчям до гравця, ноги звисають з того боку балки
		double nx = axis == Direction.Axis.X ? 0 : 1, nz = axis == Direction.Axis.X ? 1 : 0;
		if (p != null && (p.getX() - x) * nx + (p.getZ() - z) * nz < 0) {
			nx = -nx;
			nz = -nz;
		}
		x += nx * 0.28;
		z += nz * 0.28;
		double y = minY - 0.58; // таз — на верхній грані балки
		MillGuestEntity d = SettlementContent.millGuest.create(l);
		if (d == null)
			return;
		d.setKind(MillGuestEntity.BLACK);
		d.setAct(MillGuestEntity.SIT);
		d.getPersistentData().putBoolean(TAG, true);
		d.noPhysics = true;
		d.setNoGravity(true);
		d.setInvulnerable(true);
		float yaw = (float) (Mth.atan2(nz, nx) * (180F / Math.PI)) - 90F;
		d.moveTo(x, y, z, yaw, 0);
		d.setYHeadRot(yaw);
		d.setYBodyRot(yaw);
		l.addFreshEntity(d);
		devils.put(d.getId(), new Object[] {f.player, l.getGameTime(), 0L});
		l.sendParticles(ParticleTypes.LARGE_SMOKE, x, minY + 0.6, z, 30, 0.35, 0.5, 0.35, 0.03);
		l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, minY + 0.2, z, 18, 0.4, 0.2, 0.4, 0.03);
		l.sendParticles(ParticleTypes.FLAME, x, minY + 0.1, z, 10, 0.4, 0.1, 0.4, 0.02);
		l.playSound(null, BlockPos.containing(x, minY, z), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 0.8F, 0.6F);
		l.playSound(null, BlockPos.containing(x, minY, z), SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 0.6F, 0.8F);
	}

	// ------------------------------------------------------------------ біс

	static final String OPEN = "А ти куди зібрався? Думаєш, узяв кресало, запалив каміння — і вже до нас? Володар давно такі проходи позакривав. Хочеш до пекла — шукай справжню дорогу.";

	static void devilTick(MillGuestEntity d, ServerLevel l) {
		Object[] st = devils.get(d.getId());
		if (st == null) { // після перезаходу — не наш, розвіюється
			d.poof();
			return;
		}
		d.setDeltaMovement(Vec3.ZERO);
		long now = l.getGameTime();
		Player p = l.getPlayerByUUID((UUID) st[0]);
		if (p != null) {
			d.getLookControl().setLookAt(p, 20, 20);
		}
		long vanish = (Long) st[2];
		if (vanish > 0 && now >= vanish || p == null || p.distanceTo(d) > 28 || now - (Long) st[1] > 3600) {
			if (p instanceof ServerPlayer sp)
				Quests.start(sp, Quest.HELL_ROAD);
			devils.remove(d.getId());
			l.sendParticles(ParticleTypes.LARGE_SMOKE, d.getX(), d.getY() + 0.9, d.getZ(), 40, 0.4, 0.6, 0.4, 0.04);
			l.sendParticles(ParticleTypes.SQUID_INK, d.getX(), d.getY() + 0.9, d.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
			l.playSound(null, d.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 0.8F, 0.7F);
			d.poof();
			return;
		}
		if (d.tickCount % 12 == 0)
			l.sendParticles(ParticleTypes.SMOKE, d.getX(), d.getY() + 0.6, d.getZ(), 1, 0.15, 0.05, 0.15, 0.005);
	}

	static boolean isDevil(MillGuestEntity d) {
		return d.getPersistentData().getBoolean(TAG);
	}

	static void talk(MillGuestEntity d, ServerPlayer sp) {
		menu(d, sp, OPEN, 0);
	}

	private static void menu(MillGuestEntity d, ServerPlayer sp, String text, int asked) {
		Object[] st = devils.get(d.getId());
		if (st == null || !sp.getUUID().equals(st[0])) {
			sp.displayClientMessage(Component.literal("§5Чорний біс§7: §fНе до тебе мова."), true);
			return;
		}
		String who = "Чорний біс";
		List<ForestStory.Opt> o = new ArrayList<>();
		if ((asked & 1) == 0)
			o.add(new ForestStory.Opt("Хто такий Володар?", () -> menu(d, sp,
					"Володар — наш старший, пан над усім, що під землею горить. Ім'я його вголос не кажуть: почує — прийде подивитися, хто кликав. Сидить глибоко, а бачить далеко.",
					asked | 1)));
		if ((asked & 2) == 0)
			o.add(new ForestStory.Opt("Чому він позакривав проходи?", () -> menu(d, sp,
					"Бо ваші почали лазити, як до себе в комору! Накладуть каміння, чиркнуть — і вже в нас: грибів наскубуть, кісток накришать, золото потягнуть. От Володар і сказав: годі. Тепер такі ворота лише блимнуть — і згаснуть. Сам бачив.",
					asked | 2)));
		o.add(new ForestStory.Opt("То як мені потрапити на той бік?", () -> {
			ForestStory.show(sp, d, who,
					"Ге-ге, дорогу тобі скажи — а мені потім хвоста обскубуть! Скажу одне: стара дорога починається там, де колесо крутиться без мельника і гуляють до перших півнів. Хто там свій — той, може, й покаже... Бувай!",
					List.of(ForestStory.bye("...")));
			Quests.start(sp, Quest.HELL_ROAD);
			st[2] = sp.level().getGameTime() + 50L;
		}));
		ForestStory.show(sp, d, who, text, o);
	}
}
