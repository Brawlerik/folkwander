package net.mcreator.mythologyolenchik.settlement;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.decor.StorkNestBlock;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Лелеки й село: знайти наявні гнізда (на стовпах у дворах), місце для нового гнізда на даху сільської хати, повернення
 * пари до старого гнізда навесні, прильоти нових пар і рідкісна зграя, що пролітає над селом. Будівель гравця не чіпає:
 * гнізда — тільки на будівлях, що їх поставило саме село.
 */
public final class Storks {
	private Storks() {
	}

	private static final Set<Integer> scanned = new HashSet<>();
	private static final int CAP = 5;

	static void tick(ServerLevel l, Settlement s, SettlementData data, int sec) {
		if (sec % 60 != 23 || !s.culture.ukrainian && s.culture != Culture.NORD)
			return;
		StorkNests reg = StorkNests.get(l);
		if (scanned.add(s.id))
			scan(l, s, reg);
		if (Village.winter(l) || l.isRaining())
			return;
		int h = Village.hour(l);
		if (h < 7 || h > 18)
			return;
		RandomSource r = l.random;
		AABB area = new AABB(s.center).inflate(s.radius + 40, 64, s.radius + 40);
		List<StorkEntity> here = l.getEntitiesOfClass(StorkEntity.class, area, e -> e.isAlive() && !e.isBaby());
		ServerPlayer watcher = null;
		for (ServerPlayer sp : l.players())
			if (sp.blockPosition().closerThan(s.center, s.radius + 32))
				watcher = sp;
		if (watcher == null)
			return;
		long day = Village.day(l);
		// пара повертається до старого гнізда (не раніше, ніж через два дні після відльоту)
		if (here.size() < CAP)
			for (StorkNests.Nest n : reg.all()) {
				if (!reg.free(n) || n.pos.distSqr(s.center) > (double) (s.radius + 24) * (s.radius + 24) || !l.isLoaded(n.pos) || !reg.valid(l, n))
					continue;
				if (n.leftDay >= 0 && day - n.leftDay < 2 || r.nextInt(n.leftDay >= 0 ? 3 : 8) != 0)
					continue;
				pair(l, n.pos, watcher, r);
				return;
			}
		// нова пара прилітає шукати місце
		if (here.size() < CAP - 1 && r.nextInt(40) == 0) {
			BlockPos site = site(l, s, reg, r);
			if (site != null) {
				pair(l, null, watcher, r).forEach(e -> e.arrive(Vec3.atBottomCenterOf(site).add(r.nextGaussian() * 6, 0, r.nextGaussian() * 6), false));
				return;
			}
		}
		// рідкісна подія: зграя на перельоті пролітає над селом
		if (r.nextInt(90) == 0)
			flock(l, s.center, watcher, r);
	}

	/** Пара з'являється далеко за обрієм і летить сюди. nest == null — у них ще нема гнізда. */
	static List<StorkEntity> pair(ServerLevel l, @Nullable BlockPos nest, ServerPlayer watcher, RandomSource r) {
		BlockPos c = nest != null ? nest : watcher.blockPosition();
		double a = r.nextDouble() * Mth.TWO_PI;
		Vec3 from = new Vec3(c.getX() + Math.cos(a) * 90, 0, c.getZ() + Math.sin(a) * 90);
		StorkEntity x = spawnAir(l, from, r), y = spawnAir(l, from.add(3, 0, 2), r);
		if (x == null || y == null)
			return List.of();
		StorkNests reg = StorkNests.get(l);
		if (nest != null) {
			StorkNests.Nest n = reg.add(nest);
			n.a = x.getUUID();
			n.b = y.getUUID();
			n.leftDay = -1;
			n.trips = 0;
			reg.setDirty();
			x.returnTo(nest, y.getUUID(), true);
			y.returnTo(nest, x.getUUID(), false);
		}
		return List.of(x, y);
	}

	static void flock(ServerLevel l, BlockPos over, ServerPlayer watcher, RandomSource r) {
		double a = r.nextDouble() * Mth.TWO_PI;
		Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		Vec3 from = Vec3.atCenterOf(over).subtract(dir.scale(110)), to = Vec3.atCenterOf(over).add(dir.scale(140));
		int k = 7 + r.nextInt(8);
		for (int i = 0; i < k; i++) {
			// клином: кожен трохи позаду й убік від попереднього
			int row = (i + 1) / 2;
			double s = (i % 2 == 0 ? 1 : -1) * row * 2.4;
			Vec3 p = from.subtract(dir.scale(row * 2.8)).add(side.scale(s));
			StorkEntity e = spawnAir(l, p, r);
			if (e == null)
				continue;
			e.setPos(e.getX(), e.getY() + 22 + r.nextDouble() * 3, e.getZ());
			e.arrive(to.add(side.scale(s)).add(0, 30, 0), true);
		}
	}

	@Nullable
	private static StorkEntity spawnAir(ServerLevel l, Vec3 at, RandomSource r) {
		BlockPos p = BlockPos.containing(at);
		if (!l.isLoaded(p))
			return null;
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) + 14;
		StorkEntity e = SettlementContent.stork.create(l);
		if (e == null)
			return null;
		e.moveTo(at.x, y, at.z, r.nextFloat() * 360, 0);
		e.finalizeSpawn(l, l.getCurrentDifficultyAt(p), MobSpawnType.EVENT, null, null);
		l.addFreshEntity(e);
		return e;
	}

	/** Гнізда, які село вже поставило (на стовпах у дворах), — у реєстр, щоб лелеки знали про них. */
	static void scan(ServerLevel l, Settlement s, StorkNests reg) {
		for (Building b : s.buildings) {
			if (!Village.isHouse(b.type()) || b.pw() <= 0)
				continue;
			for (int x = 0; x < b.pw(); x++)
				for (int z = 0; z < b.pd(); z++) {
					BlockPos c = b.local(x, 0, z);
					if (!l.isLoaded(c))
						continue;
					int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, c.getX(), c.getZ());
					for (int dy = 1; dy <= 2; dy++) {
						BlockPos p = new BlockPos(c.getX(), top - dy, c.getZ());
						if (l.getBlockState(p).getBlock() instanceof StorkNestBlock) {
							if (!StorkNestBlock.supported(l, p))
								l.removeBlock(p, false);
							else if (!onChimney(l, p) && reg.at(p) == null)
								reg.add(p);
							break;
						}
					}
				}
		}
	}

	/** Найвища точка даху сільської хати; над нею має бути вільно 3×3×2, щоб гніздо нікому не заважало. */
	@Nullable
	static BlockPos ridge(ServerLevel l, Building b) {
		var box = b.box();
		BlockPos best = null;
		int by = Integer.MIN_VALUE;
		for (int x = box.minX() + 1; x <= box.maxX() - 1; x++)
			for (int z = box.minZ() + 1; z <= box.maxZ() - 1; z++) {
				if (!l.isLoaded(new BlockPos(x, 0, z)))
					return null;
				int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos candidate = new BlockPos(x, y, z);
				if (y > box.maxY() + 3 || onChimney(l, candidate) || !roomy(l, candidate))
					continue;
				int cx = (box.minX() + box.maxX()) / 2, cz = (box.minZ() + box.maxZ()) / 2;
				int score = y * 4 - Math.abs(x - cx) - Math.abs(z - cz);
				if (score > by) {
					by = score;
					best = new BlockPos(x, y, z);
				}
			}
		return best;
	}

	static boolean onChimney(ServerLevel level, BlockPos nest) {
		for (int depth = 1; depth <= 2; depth++)
			if (level.getBlockState(nest.below(depth)).is(SettlementContent.chimney)
					|| level.getBlockState(nest.below(depth)).is(SettlementContent.chimneyBrick)
					|| level.getBlockState(nest.below(depth)).is(Blocks.CAMPFIRE))
				return true;
		return false;
	}

	private static boolean roomy(ServerLevel l, BlockPos p) {
		BlockState under = l.getBlockState(p.below());
		if (!StorkNestBlock.supported(l, p) || !under.getFluidState().isEmpty())
			return false;
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				for (int dy = 0; dy <= 1; dy++) {
					BlockState st = l.getBlockState(p.offset(dx, dy, dz));
					if (!st.isAir() && !(dx == 0 && dz == 0 && dy == 0 && st.getBlock() instanceof StorkNestBlock))
						return false;
				}
		return true;
	}

	/** Місце для нового гнізда в селі: вільне наявне, а як нема — гребінь даху хати (не ближче 12 блоків до іншого гнізда). */
	@Nullable
	static BlockPos site(ServerLevel l, Settlement s, StorkNests reg, RandomSource r) {
		if (scanned.add(s.id))
			scan(l, s, reg);
		for (StorkNests.Nest n : reg.all())
			if (reg.free(n) && n.pos.distSqr(s.center) < (double) (s.radius + 24) * (s.radius + 24) && reg.valid(l, n))
				return n.pos;
		if (s.buildings.isEmpty())
			return null;
		for (int i = 0; i < 6; i++) {
			Building b = s.buildings.get(r.nextInt(s.buildings.size()));
			if (!Village.isHouse(b.type()) || b.reserved())
				continue;
			BlockPos p = ridge(l, b);
			if (p == null)
				continue;
			boolean far = true;
			for (StorkNests.Nest n : reg.all())
				far &= n.pos.distSqr(p) > 144;
			if (far)
				return p;
		}
		return null;
	}

	static String debug(ServerLevel l, ServerPlayer sp, String what) {
		SettlementData data = SettlementData.get(l);
		Settlement s = data.near(sp.blockPosition(), 64);
		switch (what) {
			case "para" -> {
				List<StorkEntity> p = pair(l, null, sp, l.random);
				BlockPos site = s != null ? site(l, s, StorkNests.get(l), l.random) : null;
				Vec3 to = site != null ? Vec3.atBottomCenterOf(site) : sp.position().add(8, 0, 8);
				p.forEach(e -> e.arrive(to.add(l.random.nextGaussian() * 4, 0, l.random.nextGaussian() * 4), false));
				return p.isEmpty() ? "не вдалося" : "пара летить" + (site != null ? " — є місце " + site.toShortString() : " (у селі нема місця)");
			}
			case "zgraia" -> {
				flock(l, sp.blockPosition(), sp, l.random);
				return "зграя летить над вами";
			}
			case "povernennia" -> {
				StorkNests reg = StorkNests.get(l);
				for (StorkNests.Nest n : reg.all())
					if (reg.free(n) && n.pos.closerThan(sp.blockPosition(), 96) && reg.valid(l, n)) {
						pair(l, n.pos, sp, l.random);
						return "пара повертається до гнізда " + n.pos.toShortString();
					}
				return "вільних гнізд поблизу нема";
			}
			default -> {
				StringBuilder b = new StringBuilder();
				int k = 0;
				for (StorkNests.Nest n : StorkNests.get(l).all())
					if (n.pos.closerThan(sp.blockPosition(), 128)) {
						k++;
						b.append("\nгніздо ").append(n.pos.toShortString()).append(StorkNests.get(l).free(n) ? " вільне" : " зайняте").append(n.laid >= 0 ? ", яйця" : "")
								.append(n.chicks > 0 ? ", пташенят " + n.chicks : "").append(n.leftDay >= 0 ? ", відлетіли в день " + n.leftDay : "");
					}
				for (StorkEntity e : l.getEntitiesOfClass(StorkEntity.class, sp.getBoundingBox().inflate(64)))
					b.append("\nлелека: ").append(e.info());
				return "гнізд поблизу: " + k + b;
			}
		}
	}
}
