package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Дороговкази на виході із сіл: окремий стовп при узбіччі, стрілки показують уздовж дороги на обидва її кінці
 * (назва й відстань дорогою). Якщо з села разом виходить кілька шляхів — один стовп, по стрілці на кожне село.
 */
final class RoadSigns {
	static final String KEY = "Signposts";

	private RoadSigns() {
	}

	static void consider(ServerLevel level, SettlementData data, int roadIndex, List<int[]> points) {
		Roads.Connection con = null;
		for (Roads.Connection c : Roads.connections(data))
			if (c.index() == roadIndex) {
				con = c;
				break;
			}
		if (con == null || points.size() < 60)
			return;
		ListTag list = data.global.getList(KEY, 10);
		int[] first = points.get(0);
		Settlement a = distance(first, con.from().center) < distance(first, con.to().center) ? con.from() : con.to();
		Settlement c = a == con.from() ? con.to() : con.from();
		for (int end = 0; end < 2; end++) {
			CompoundTag rec = null;
			for (Tag t : list)
				if (((CompoundTag) t).getInt("Road") == roadIndex && ((CompoundTag) t).getInt("End") == end) {
					rec = (CompoundTag) t;
					break;
				}
			if (rec != null && (rec.getBoolean("Done") || rec.getInt("Tries") >= 6))
				continue;
			Settlement home = end == 0 ? a : c;
			int idx = exit(points, home, end == 0);
			if (rec == null) {
				rec = new CompoundTag();
				rec.putInt("Road", roadIndex);
				rec.putInt("End", end);
				list.add(rec);
				data.global.put(KEY, list);
				data.changed();
			}
			if (idx < 0) {
				rec.putBoolean("Done", true);
				continue;
			}
			int[] p = points.get(idx);
			BlockPos probe = new BlockPos(p[0], p[2], p[1]);
			if (!level.isPositionEntityTicking(probe) || level.getNearestPlayer(p[0] + 0.5, p[2], p[1] + 0.5, 40, false) != null)
				continue;
			// інший шлях із того самого села вже має дороговказ поруч — дописати на нього стрілки
			BlockPos shared = null;
			for (Tag t : list) {
				CompoundTag r = (CompoundTag) t;
				if (r != rec && r.contains("Pos") && BlockPos.of(r.getLong("Pos")).distSqr(probe) < 22 * 22) {
					shared = BlockPos.of(r.getLong("Pos"));
					break;
				}
			}
			if (shared != null) {
				if (level.getBlockEntity(shared) instanceof SignpostBlockEntity be) {
					List<SignpostBlockEntity.Arm> arms = new ArrayList<>(be.arms());
					for (SignpostBlockEntity.Arm arm : arms(points, idx, end, shared, a, c))
						if (arms.size() < 4 && arms.stream().noneMatch(o -> o.name().equals(arm.name())))
							arms.add(arm);
					be.setArms(arms);
				}
				rec.putBoolean("Done", true);
				data.changed();
				continue;
			}
			BlockPos at = null;
			// крок за кроком від села, поки не знайдеться рівне сухе узбіччя
			for (int k = 0; k <= 24 && at == null; k += 4) {
				int i = end == 0 ? idx + k : idx - k;
				if (i < 3 || i >= points.size() - 3 || points.get(i)[3] != 0)
					continue;
				at = place(level, data, points, i);
				if (at != null)
					idx = i;
			}
			if (at == null) {
				rec.putInt("Tries", rec.getInt("Tries") + 1);
				data.changed();
				continue;
			}
			if (level.getBlockEntity(at) instanceof SignpostBlockEntity be)
				be.setArms(arms(points, idx, end, at, a, c));
			rec.putLong("Pos", at.asLong());
			rec.putBoolean("Done", true);
			data.changed();
		}
	}

	/** Перша точка шляху за межею села (і не на мосту). */
	private static int exit(List<int[]> points, Settlement home, boolean fromStart) {
		int n = points.size();
		for (int k = 6; k < n / 2; k++) {
			int i = fromStart ? k : n - 1 - k;
			int[] p = points.get(i);
			if (p[3] == 0 && distance(p, home.center) > home.radius + 10)
				return i;
		}
		return -1;
	}

	/** Стрілка назад, до свого села, і вперед — до села на тому кінці; відстань рахується дорогою. */
	private static List<SignpostBlockEntity.Arm> arms(List<int[]> points, int idx, int end, BlockPos at, Settlement a, Settlement c) {
		int n = points.size();
		double toA = distance(points.get(0), a.square()), toC = distance(points.get(n - 1), c.square());
		for (int i = 1; i < n; i++) {
			int[] p = points.get(i - 1), q = points.get(i);
			double len = Math.hypot(p[0] - q[0], p[1] - q[1]);
			if (i <= idx)
				toA += len;
			else
				toC += len;
		}
		int[] back = points.get(Math.max(0, idx - 12)), ahead = points.get(Math.min(n - 1, idx + 12));
		SignpostBlockEntity.Arm armA = new SignpostBlockEntity.Arm(a.name, yaw(at, back), round(toA)), armC = new SignpostBlockEntity.Arm(c.name, yaw(at, ahead), round(toC));
		// стрілка дальнього села — верхня: її шукають першою
		return end == 0 ? List.of(armC, armA) : List.of(armA, armC);
	}

	/** Поставлений гравцем дороговказ: три найближчі села навпростець. */
	static List<SignpostBlockEntity.Arm> nearest(ServerLevel level, BlockPos pos) {
		List<Settlement> all = new ArrayList<>();
		for (Settlement s : SettlementData.get(level).all())
			if (!s.inn() && s.name != null && !s.name.isEmpty() && s.center.distSqr(pos.atY(s.center.getY())) > 24 * 24)
				all.add(s);
		all.sort(Comparator.comparingDouble(s -> s.center.distSqr(pos.atY(s.center.getY()))));
		List<SignpostBlockEntity.Arm> arms = new ArrayList<>();
		for (Settlement s : all.subList(0, Math.min(3, all.size()))) {
			double d = Math.hypot(s.center.getX() - pos.getX(), s.center.getZ() - pos.getZ());
			if (d < 4000)
				arms.add(new SignpostBlockEntity.Arm(s.name, yaw(pos, new int[] {s.center.getX(), s.center.getZ()}), round(d)));
		}
		return arms;
	}

	private static BlockPos place(ServerLevel level, SettlementData data, List<int[]> pts, int i) {
		int[] p = pts.get(i), a = pts.get(i - 3), b = pts.get(i + 3);
		double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.max(1e-3, Math.hypot(dx, dz));
		for (int side : new int[] {1, -1})
			for (double off : new double[] {4, 5}) {
				BlockPos col = new BlockPos((int) Math.floor(p[0] + 0.5 - dz / len * off * side), 0, (int) Math.floor(p[1] + 0.5 + dx / len * off * side));
				if (!level.hasChunkAt(col))
					continue;
				BlockPos g = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col).below();
				if (Math.abs(g.getY() - p[2]) > 2 || data.near(g, 0) != null || Waysides.protects(data, g) || PostStations.protects(data, g) || Fairs.protects(data, g))
					continue;
				BlockState gs = level.getBlockState(g);
				if (!gs.getFluidState().isEmpty() || !gs.isFaceSturdy(level, g, Direction.UP) || gs.is(BlockTags.ICE) || gs.is(BlockTags.LEAVES) || gs.is(BlockTags.LOGS) || !Builder.natural(gs))
					continue;
				boolean clear = true;
				for (int y = 1; y <= 2 && clear; y++) {
					BlockState s = level.getBlockState(g.above(y));
					clear = s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
				}
				if (!clear)
					continue;
				for (int y = 1; y <= 2; y++)
					if (!level.getBlockState(g.above(y)).isAir())
						level.setBlock(g.above(y), Blocks.AIR.defaultBlockState(), 2);
				Builder.unfloat(level, g.above(2), BoundingBox.infinite());
				if (gs.is(Blocks.GRASS_BLOCK))
					level.setBlock(g, Blocks.COARSE_DIRT.defaultBlockState(), 2);
				level.setBlock(g.above(), SettlementContent.signpost.defaultBlockState(), 3);
				return g.above();
			}
		return null;
	}

	static float yaw(BlockPos from, int[] to) {
		return (float) Math.toDegrees(Math.atan2(-(to[1] + 0.5 - (from.getZ() + 0.5)), to[0] + 0.5 - (from.getX() + 0.5)));
	}

	static String compass(float yaw) {
		String[] names = {"схід", "північний схід", "північ", "північний захід", "захід", "південний захід", "південь", "південний схід"};
		return names[Math.floorMod(Math.round(yaw / 45F), 8)];
	}

	private static int round(double d) {
		return (int) Math.max(10, Math.round(d / 10) * 10);
	}

	private static double distance(int[] p, BlockPos q) {
		return Math.hypot(p[0] - q.getX(), p[1] - q.getZ());
	}
}
