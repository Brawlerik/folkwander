package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Казкові квести B, S, R, Z (Квестова біблія): Бабай — {@link BabaiTale}, сом — {@link CatfishTale}, рукавичка — {@link MittenTale},
 * зміїв оброк — {@link SerpentTale}. Тут — спільні інструменти: відкладені дії, «кишенькові» простори (ізольовані квестові кімнати
 * глибоко під локацією — без окремого виміру, як велить документ), перевірка «чи бачить гравець», тимчасові тіла істот.
 * Самостійні: не потрібні для корабля чи брами. Тіла істот — тимчасові ванільні, механіка від моделей не залежить.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class StoryTales {
	static final String TALE = "MOTale";

	private StoryTales() {
	}

	static void wire() {
		BabaiTale.wire();
		CatfishTale.wire();
		MittenTale.wire();
		SerpentTale.wire();
	}

	// ------------------------------------------------------------------ відкладені дії

	private record Later(ServerLevel level, long at, Runnable run) {
	}

	private static final List<Later> LATER = new ArrayList<>();

	static void later(ServerLevel level, int ticks, Runnable r) {
		synchronized (LATER) {
			LATER.add(new Later(level, level.getGameTime() + ticks, r));
		}
	}

	@SubscribeEvent
	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		List<Runnable> due = new ArrayList<>();
		synchronized (LATER) {
			for (Iterator<Later> it = LATER.iterator(); it.hasNext();) {
				Later l = it.next();
				if (l.level.getGameTime() >= l.at) {
					due.add(l.run);
					it.remove();
				}
			}
		}
		for (Runnable r : due)
			try {
				r.run();
			} catch (RuntimeException e) {
				// сцена, що вже не має сенсу (істоту прибрано, чанк вивантажено), просто не відбувається
			}
	}

	// ------------------------------------------------------------------ час, село, погляд

	static boolean night(ServerLevel l) {
		long t = l.getDayTime() % 24000;
		return t >= 13000 && t <= 23000;
	}

	static long nightId(ServerLevel l) {
		return (l.getDayTime() + 11000) / 24000;
	}

	static SettlementData.Settlement villageAt(ServerPlayer p, int extra) {
		for (SettlementData.Settlement s : SettlementData.get(p.serverLevel()).all())
			if (!s.city() && s.center.distSqr(p.blockPosition()) < (long) (s.radius + extra) * (s.radius + extra))
				return s;
		return null;
	}

	static SettlementData.Settlement byId(ServerLevel level, int id) {
		for (SettlementData.Settlement s : SettlementData.get(level).all())
			if (s.id == id)
				return s;
		return null;
	}

	/** Чи бачить гравець точку: у полі зору (~110°) і без перешкод між очима й точкою. */
	static boolean seen(ServerPlayer p, Vec3 pt) {
		Vec3 eye = p.getEyePosition();
		Vec3 d = pt.subtract(eye);
		double len = d.length();
		if (len > 72)
			return false;
		if (len > 1.5 && p.getLookAngle().dot(d.normalize()) < .55)
			return false;
		HitResult hit = p.level().clip(new ClipContext(eye, pt, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(eye) >= len - .6;
	}

	static boolean seenByAnyone(ServerLevel level, Vec3 pt) {
		for (ServerPlayer p : level.players())
			if (p.distanceToSqr(pt) < 80 * 80 && (seen(p, pt) || seen(p, pt.add(0, 1.6, 0)) || seen(p, pt.add(0, 2.7, 0))))
				return true;
		return false;
	}

	static boolean standable(ServerLevel level, BlockPos q, int height) {
		if (!level.getBlockState(q.below()).isSolid() || !level.getFluidState(q).isEmpty())
			return false;
		for (int i = 0; i < height; i++)
			if (!level.getBlockState(q.above(i)).getCollisionShape(level, q.above(i)).isEmpty())
				return false;
		return true;
	}

	/** Місце поблизу цілі, якого ніхто зараз не бачить — щоб істота з'являлась і зникала поза поглядом. */
	static BlockPos hiddenSpot(ServerLevel level, BlockPos near, int min, int max, int height) {
		for (int i = 0; i < 40; i++) {
			double a = level.random.nextDouble() * Math.PI * 2, r = min + level.random.nextDouble() * (max - min);
			int x = near.getX() + (int) Math.round(Math.cos(a) * r), z = near.getZ() + (int) Math.round(Math.sin(a) * r);
			for (int dy = 4; dy >= -6; dy--) {
				BlockPos q = new BlockPos(x, near.getY() + dy, z);
				if (standable(level, q, height) && !seenByAnyone(level, Vec3.atBottomCenterOf(q)))
					return q;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ тимчасові тіла істот

	static CompoundTag tale(Entity e) {
		return e.getPersistentData().getCompound(TALE);
	}

	static boolean isTale(Entity e, String kind) {
		return e != null && e.getPersistentData().contains(TALE) && kind.equals(tale(e).getString("Kind"));
	}

	static <T extends Mob> T spawnTale(ServerLevel level, EntityType<T> type, String kind, String name, Vec3 at) {
		T m = type.create(level);
		if (m == null)
			return null;
		m.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
		if (name != null) {
			m.setCustomName(Component.literal(name));
			m.setCustomNameVisible(false);
		}
		m.setPersistenceRequired();
		m.goalSelector.removeAllGoals(g -> true);
		m.targetSelector.removeAllGoals(g -> true);
		CompoundTag t = new CompoundTag();
		t.putString("Kind", kind);
		t.putLong("Born", level.getGameTime());
		m.getPersistentData().put(TALE, t);
		level.addFreshEntity(m);
		return m;
	}

	// ------------------------------------------------------------------ кишенькові простори (торба, нутро сома, рукавичка)

	/** Перейти в ізольовану квестову кімнату: коротке затемнення, позиція повернення зберігається. */
	static void enter(ServerPlayer p, String pocket, BlockPos to, BlockPos back) {
		CompoundTag d = Story.data(p, "MOPocket");
		d.putString("In", pocket);
		d.putLong("Back", back.asLong());
		p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false));
		p.stopRiding();
		p.teleportTo(to.getX() + .5, to.getY(), to.getZ() + .5);
		p.level().playSound(null, to, SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1F, .5F);
	}

	static void leave(ServerPlayer p, BlockPos to) {
		CompoundTag d = Story.data(p, "MOPocket");
		BlockPos at = to != null ? to : BlockPos.of(d.getLong("Back"));
		d.remove("In");
		p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false));
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false));
		p.teleportTo(at.getX() + .5, at.getY(), at.getZ() + .5);
	}

	static String pocket(ServerPlayer p) {
		return Story.data(p, "MOPocket").getString("In");
	}

	/** Вихід із гри всередині кишені — після входу гравця повертає до входу, якщо сцена вже не триває. */
	@SubscribeEvent
	public static void login(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer p && !pocket(p).isEmpty() && p.level().dimension() == Level.OVERWORLD) {
			boolean keep = switch (pocket(p)) {
				case "sack" -> BabaiTale.pocketAlive(p);
				case "gut" -> CatfishTale.pocketAlive(p);
				case "mitten" -> true;
				default -> false;
			};
			if (!keep)
				leave(p, null);
		}
	}

	/** Смерть усередині кишені: відродження — біля входу (а не в ліжку за сотні кроків), без втрати стану квесту. */
	@SubscribeEvent
	public static void respawn(net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent event) {
		if (event.getEntity() instanceof ServerPlayer p && !pocket(p).isEmpty()) {
			BlockPos back = BlockPos.of(Story.data(p, "MOPocket").getLong("Back"));
			Story.data(p, "MOPocket").remove("In");
			if (p.level().dimension() == Level.OVERWORLD)
				p.teleportTo(back.getX() + .5, back.getY(), back.getZ() + .5);
		}
	}
}
