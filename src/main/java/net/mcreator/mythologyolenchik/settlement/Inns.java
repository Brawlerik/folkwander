package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.Culture.Palette;

import javax.annotation.Nullable;

import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;

import static net.minecraft.core.Direction.*;

/**
 * Корчма при шляху: рідко, далеко від сіл, обіч великої дороги. Унизу — шинок (стійка, столи, піч-кухня, комірчина
 * для своїх), нагорі — п'ять кімнат для подорожніх, позаду — стайня на п'ять коней. Живе як маленьке «селище» з
 * позначкою Inn: корчмар із жінкою-куховаркою і конюх. Увечері сходяться подорожні — їдять, п'ють, співають, ночують
 * на лавах, а вранці йдуть далі. Кімнату наймають у корчмаря на 1, 3 чи 7 ночей: дає ключ, без ключа двері не
 * відчиняються. Не повернув ключа вчасно — корчмар гукне завсідників, і ті «пояснять», як у них заведено.
 */
public final class Inns {
	private Inns() {
	}

	/** Розміри: хата 15×10, два поверхи (висота в записі будівлі — 9, за цим plot і впізнає корчму), ділянка зі стайнею. */
	static final int W = 15, D = 10, H = 9, PW = 23, PD = 24;
	/** Підлога горішнього поверху (у координатах хати). */
	static final int UP = 5;
	static final String[] NAMES = {"При шляху", "Під дубом", "Три коні", "Ситий віл", "Кривий глек", "Чумацький віз", "Під липою", "Добра ніч", "Дві криниці",
			"Золота підкова", "Під вербою", "Ковбаня"};
	/** Двері кімнат на горі (x, z у координатах хати) — №1..5. */
	static final int[][] ROOMS = {{3, 4}, {7, 4}, {11, 4}, {8, 6}, {12, 6}};
	static final int[] NIGHTS = {1, 3, 7}, PRICES = {2, 5, 10};
	public static final int ROOM = 120, ROOM_MENU = 123, ROOM_BACK = 124, KEY_BACK = 125;
	/** Де ночують подорожні — на долівці шинку, поміж столів (у координатах хати). */
	private static final int[][] FLOOR = {{6, 6}, {7, 7}, {1, 7}, {2, 7}, {5, 7}, {1, 6}, {7, 5}};

	static boolean protects(SettlementData data, BlockPos pos) {
		for (Settlement s : data.inns())
			for (Building b : s.buildings)
				if (is(b) && b.box().inflatedBy(1).isInside(pos))
					return true;
		return false;
	}

	static boolean is(Building b) {
		return b.type() == BuildingType.TAVERN && b.h() >= 8;
	}

	@Nullable
	static Building inn(Settlement s) {
		return s.buildings.size() > 1 && is(s.buildings.get(1)) ? s.buildings.get(1) : null;
	}

	/** Точка в координатах хати (x, y, z) → світ. */
	static BlockPos at(Building b, int x, int y, int z) {
		return b.local(2 + x, y, 2 + z);
	}

	// ================================================================== будівля

	/** Сама корчма (b — уже зсунутий на хату). Шинок унизу — за тим самим розкладом, що й у селах (Village знає місця). */
	static void house(Builder b, Culture c, int w, int d, RandomSource r) {
		Palette p = c.palette();
		BlockState air = Blocks.AIR.defaultBlockState();
		int top = 2 * UP;
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				b.foundation(x, -1, z, p.foundation);
				b.set(x, 0, z, p.floor);
			}
		b.air(0, 1, 0, w - 1, top + 12, d - 1);
		// стіни на обидва поверхи; між поверхами — колода-балка довкола
		for (int y = 1; y < top; y++)
			for (int x = 0; x < w; x++)
				for (int z = 0; z < d; z++) {
					if (!(x == 0 || x == w - 1 || z == 0 || z == d - 1))
						continue;
					boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
					Direction.Axis along = z == 0 || z == d - 1 ? Direction.Axis.X : Direction.Axis.Z;
					BlockState st;
					if (corner)
						st = Builder.axis(p.post, Direction.Axis.Y);
					else if (y == UP)
						st = Builder.axis(p.log, along);
					else if (y == 1 && p.stripe != null)
						st = p.stripe;
					else
						st = p.logWalls ? Builder.axis(p.wall, along) : p.wall;
					b.set(x, y, z, st);
				}
		for (int x = 1; x < w - 1; x++)
			for (int z = 1; z < d - 1; z++)
				b.set(x, UP, z, p.planks);
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++)
				b.set(x, top, z, p.planks);
		Buildings.roof(b, p, c.roof, -1, -1, w, d, top, true, null);
		// двері й вікна шинку
		b.door(w / 2, 1, 0, p.door, NORTH);
		Buildings.window(b, p, 3, 3, 0, SOUTH, false, r);
		Buildings.window(b, p, 11, 3, 0, SOUTH, false, r);
		Buildings.window(b, p, 9, 3, d - 1, NORTH, false, r);
		Buildings.window(b, p, 0, 3, 5, EAST, false, r);
		Buildings.window(b, p, w - 1, 3, 6, WEST, false, r);
		// піч (кухня) і комин через обидва поверхи
		BlockState chimney = c.ukrainian ? p.stove : c == Culture.HUTSUL ? Blocks.BRICKS.defaultBlockState() : p.foundation;
		b.set(1, 1, 1, p.stove);
		int rt = Buildings.roofTop(c.roof, 1, 1, w, d, top + 1, true);
		b.fill(1, 2, 1, 1, rt + 1, 1, chimney);
		b.set(1, rt + 2, 1, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.SIGNAL_FIRE, false));
		b.set(1, 1, 3, Builder.facing(Blocks.SMOKER.defaultBlockState(), EAST));
		b.set(1, 1, 4, Builder.facing(Blocks.BARREL.defaultBlockState(), Direction.UP));
		b.set(1, 1, 5, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
		BlockState hang = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
		Buildings.tavernInside(b, c, p, w, d, 4, hang);
		// комірчина за стійкою: два ліжка — корчмареві з жінкою
		b.bed(11, 1, 7, p.bed, SOUTH);
		b.bed(10, 1, 7, p.bed, SOUTH);
		// сходи нагору вздовж задньої стіни
		for (int k = 0; k < 5; k++) {
			int x = 6 - k;
			for (int y = 1; y < 1 + k; y++)
				b.set(x, y, d - 2, p.planks);
			b.set(x, 1 + k, d - 2, Builder.stairs(p.planksStairs, WEST, false));
		}
		for (int x = 3; x <= 5; x++)
			b.set(x, UP, d - 2, air);
		// ---------- горішній поверх
		Builder u = b.shift(0, UP, 0);
		BlockState wall = p.planks;
		for (int y = 1; y <= 4; y++) {
			for (int x = 1; x <= w - 2; x++)
				u.set(x, y, 4, wall);
			for (int z = 1; z <= 3; z++) {
				u.set(5, y, z, wall);
				u.set(9, y, z, wall);
			}
			for (int x = 6; x <= w - 2; x++)
				u.set(x, y, 6, wall);
			for (int z = 7; z <= 8; z++) {
				u.set(6, y, z, wall);
				u.set(10, y, z, wall);
			}
		}
		for (int i = 0; i < ROOMS.length; i++)
			u.door(ROOMS[i][0], 1, ROOMS[i][1], SettlementContent.lockDoor.defaultBlockState(), ROOMS[i][1] == 4 ? NORTH : SOUTH);
		// поруччя над сходами
		for (int x = 3; x <= 5; x++)
			u.set(x, 1, 7, Blocks.SPRUCE_FENCE.defaultBlockState());
		// кімнати: ліжко, скриня, діжка-тумбочка зі свічкою, вікно
		room(u, p, 3, 1, EAST, 2, 1, 1, 3, EAST);
		room(u, p, 6, 2, NORTH, 7, 1, 8, 1, SOUTH);
		room(u, p, 13, 2, NORTH, 12, 1, 10, 1, SOUTH);
		room(u, p, 9, 7, SOUTH, 7, 8, 7, 7, EAST);
		room(u, p, 13, 7, SOUTH, 11, 8, 11, 7, EAST);
		for (int x : new int[] {2, 7, 12})
			Buildings.window(u, p, x, 3, 0, SOUTH, false, r);
		for (int x : new int[] {3, 8, 12})
			Buildings.window(u, p, x, 3, d - 1, NORTH, false, r);
		Buildings.window(u, p, w - 1, 3, 2, WEST, false, r);
		// коридор: доріжка, ліхтарі
		for (int x = 1; x <= w - 2; x++)
			Buildings.carpet(u, x, 1, 5, p.carpet);
		u.set(4, 4, 5, hang);
		u.set(10, 4, 5, hang);
		u.set(2, 4, 7, hang);
		// вивіска над дверима й номери над дверима кімнат (написи — після будови, signs())
		b.set(w / 2, 3, -1, Builder.facing(Blocks.SPRUCE_WALL_SIGN.defaultBlockState(), NORTH));
		for (int[] rm : ROOMS)
			u.set(rm[0], 3, 5, Builder.facing(Blocks.SPRUCE_WALL_SIGN.defaultBlockState(), rm[1] == 4 ? SOUTH : NORTH));
		b.set(w / 2 + 1, 2, -1, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(NORTH));
	}

	private static void room(Builder u, Palette p, int bx, int bz, Direction head, int nx, int nz, int cx, int cz, Direction chest) {
		u.bed(bx, 1, bz, p.bed, head);
		u.set(nx, 1, nz, Builder.facing(Blocks.BARREL.defaultBlockState(), Direction.UP));
		u.set(nx, 2, nz, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 1));
		u.set(cx, 1, cz, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, chest));
	}

	/** Написи: «Корчма «...»» над входом і номери кімнат. */
	static void signs(ServerLevel l, Settlement s, Building b) {
		String nm = s.name.startsWith("Корчма") ? s.name.substring(7) : s.name;
		text(l, at(b, W / 2, 3, -1), "Корчма", nm, "Ночліг · стайня");
		for (int i = 0; i < ROOMS.length; i++)
			text(l, at(b, ROOMS[i][0], UP + 3, 5), "", "№ " + (i + 1), "");
	}

	static void text(ServerLevel l, BlockPos pos, String a, String b, String c) {
		if (!(l.getBlockEntity(pos) instanceof SignBlockEntity se))
			return;
		var t = se.getFrontText().setMessage(0, Component.literal(a)).setMessage(1, Component.literal(b)).setMessage(2, Component.literal(c));
		se.setText(t, true);
		se.setWaxed(true);
		se.setChanged();
		BlockState st = l.getBlockState(pos);
		l.sendBlockUpdated(pos, st, st, 3);
	}

	// ================================================================== місце при шляху

	/** Шлях домальовано: чи стане при ньому корчма. Кожен шлях — лише раз (позначка InnDone). */
	static void consider(ServerLevel l, SettlementData data, CompoundTag road, List<int[]> pts) {
		if (road.getBoolean("InnDone"))
			return;
		int n = pts.size();
		long key = road.getInt("A") * 7919L + road.getInt("B") * 104729L + l.getSeed();
		// рідко: лише на довгому шляху, на кожному третьому, і не ближче як за 400 блоків від іншої корчми
		if (n < 100 || Math.floorMod(key ^ (key >>> 17), 3) != 0) {
			done(road, data);
			return;
		}
		int[] mid = pts.get(n / 2);
		for (Settlement o : data.inns())
			if (o.center.distSqr(new BlockPos(mid[0], o.center.getY(), mid[1])) < 400 * 400) {
				done(road, data);
				return;
			}
		boolean waiting = false;
		for (int step = 0; step <= n / 2 - 35; step += 9)
			for (int sgn : new int[] {1, -1}) {
				int i = n / 2 + sgn * step;
				for (int side : new int[] {1, -1})
					for (int off : new int[] {10, 13}) {
						int res = tryAt(l, data, road, pts, i, side, off, key);
						if (res == 1)
							return;
						if (res == 0)
							waiting = true;
					}
				if (step == 0)
					break;
			}
		if (!waiting)
			done(road, data);
	}

	private static void done(CompoundTag road, SettlementData data) {
		road.putBoolean("InnDone", true);
		data.changed();
	}

	/** 1 — збудовано, 0 — чанки ще не завантажені (спробуємо згодом), -1 — тут не можна. */
	private static int tryAt(ServerLevel l, SettlementData data, CompoundTag road, List<int[]> pts, int i, int side, int off, long key) {
		int n = pts.size();
		int[] p0 = pts.get(i), q = pts.get(Math.min(n - 1, i + 4)), o = pts.get(Math.max(0, i - 4));
		if (p0[3] != 0 || q[3] != 0 || o[3] != 0)
			return -1;
		double tx = q[0] - o[0], tz = q[1] - o[1], len = Math.sqrt(tx * tx + tz * tz);
		if (len < 1e-3)
			return -1;
		// не на повороті: шлях на 18 кроків в обидва боки — майже прямий (корчма стоїть обабіч, а не в куті дороги)
		int[] fa = pts.get(Math.max(0, i - 18)), fb = pts.get(Math.min(n - 1, i + 18));
		double ax = p0[0] - fa[0], az = p0[1] - fa[1], bx = fb[0] - p0[0], bz = fb[1] - p0[1];
		double la = Math.sqrt(ax * ax + az * az), lb = Math.sqrt(bx * bx + bz * bz);
		if (la < 8 || lb < 8 || (ax * bx + az * bz) / (la * lb) < 0.94)
			return -1;
		tx /= len;
		tz /= len;
		double nx = -tz * side, nz = tx * side;
		Direction out = Direction.getNearest(nx, 0, nz);
		Direction facing = out.getOpposite();
		BlockPos front = new BlockPos(p0[0] + out.getStepX() * off, 0, p0[1] + out.getStepZ() * off);
		BlockPos rel = Builder.toWorld(BlockPos.ZERO, facing, PW / 2, 0, 0);
		BlockPos origin0 = front.subtract(rel);
		BlockPos c0 = Builder.toWorld(origin0, facing, 0, 0, 0), c1 = Builder.toWorld(origin0, facing, PW - 1, 0, PD - 1);
		int x0 = Math.min(c0.getX(), c1.getX()), x1 = Math.max(c0.getX(), c1.getX()), z0 = Math.min(c0.getZ(), c1.getZ()), z1 = Math.max(c0.getZ(), c1.getZ());
		// далеко від сіл
		for (Settlement s : data.all()) {
			double dx = s.center.getX() - (x0 + x1) / 2.0, dz = s.center.getZ() - (z0 + z1) / 2.0;
			if (dx * dx + dz * dz < Math.pow(s.radius + 60, 2))
				return -1;
		}
		// усі чанки довкола — завантажені
		for (int cx = (x0 - 8) >> 4; cx <= (x1 + 8) >> 4; cx++)
			for (int cz = (z0 - 8) >> 4; cz <= (z1 + 8) >> 4; cz++)
				if (!Trees.ready(l, new net.minecraft.world.level.ChunkPos(cx, cz)))
					return 0;
		// жоден шлях не перетинає ділянку (спільні з цим шляхом відтинки — то той самий шлях)
		java.util.Set<Long> ownPts = new java.util.HashSet<>();
		for (int[] a : pts)
			ownPts.add(BlockPos.asLong(a[0], 0, a[1]));
		for (net.minecraft.nbt.Tag t : Roads.roadsTag(data)) {
			List<int[]> rp = Roads.points(data, (CompoundTag) t);
			if (rp == null)
				continue;
			// і жоден інший шлях не ближче 10 блоків (полотно 5 завширшки, узбіччя й укоси); свій — лише попереду, біля дверей
			CompoundTag ot = (CompoundTag) t;
			boolean own = ot == road || ot.getInt("A") == road.getInt("A") && ot.getInt("B") == road.getInt("B") && ot.getBoolean("Spur") == road.getBoolean("Spur");
			for (int[] a : rp)
				if (own || ownPts.contains(BlockPos.asLong(a[0], 0, a[1])) ? a[0] >= x0 && a[0] <= x1 && a[1] >= z0 && a[1] <= z1
						: a[0] >= x0 - 10 && a[0] <= x1 + 10 && a[1] >= z0 - 10 && a[1] <= z1 + 10)
					return -1;
		}
		// рівна суха земля
		List<Integer> hs = new ArrayList<>();
		for (int x = x0; x <= x1; x += 2)
			for (int z = z0; z <= z1; z += 2) {
				int g = Builder.realGround(l, x, z);
				BlockPos gp = new BlockPos(x, g, z);
				if (!l.getFluidState(gp.above()).isEmpty() || !l.getFluidState(gp).isEmpty() || Builder.icy(l, gp))
					return -1;
				hs.add(g);
			}
		hs.sort(Integer::compare);
		int y0 = hs.get(hs.size() / 2);
		int far = 0;
		for (int g : hs)
			if (Math.abs(g - y0) > 3)
				far++;
		if (hs.get(hs.size() - 1) - hs.get(0) > 7 || far > hs.size() / 6 || Math.abs(y0 - p0[2]) > 4)
			return -1;
		build(l, data, road, pts, i, origin0.atY(y0), facing, key);
		return 1;
	}

	private static void build(ServerLevel l, SettlementData data, CompoundTag road, List<int[]> pts, int i, BlockPos origin, Direction facing, long key) {
		long seed = key ^ origin.asLong();
		RandomSource r = RandomSource.create(seed);
		// культура — найближчого села
		Culture c = Culture.NADDNIPRO;
		double best = Double.MAX_VALUE;
		for (Settlement s : data.all()) {
			double d = s.center.distSqr(origin);
			if (d < best) {
				best = d;
				c = s.culture;
			}
		}
		BlockPos door = Builder.toWorld(origin, facing, 2 + W / 2, 1, 2);
		BoundingBox box = BoundingBox.fromCorners(Builder.toWorld(origin, facing, 0, -1, 0), Builder.toWorld(origin, facing, PW - 1, H + 14, PD - 1));
		Building inn = new Building(BuildingType.TAVERN, door, facing, box, origin, W, D, H, PW, PD, false, seed, false);
		BlockPos yard = Builder.toWorld(origin, facing, PW / 2, 1, -3);
		Building sq = new Building(BuildingType.SQUARE, yard, facing, new BoundingBox(yard).inflatedBy(2));
		Builder bd = new Builder(l, box.inflatedBy(8), origin, facing);
		Buildings.terraform(bd, c.palette(), PW, PD);
		Buildings.plot(bd, c, BuildingType.TAVERN, W, D, H, PW, PD, false, false, r);
		bd.finish();
		BlockPos start = door.below();
		int[] roadCell = pts.get(i);
		BlockPos end = new BlockPos(roadCell[0], roadCell[2], roadCell[1]);
		int steps = Math.abs(start.getX() - end.getX()) + Math.abs(start.getZ() - end.getZ());
		BlockPos prev = start;
		for (int k = 1; k <= steps; k++) {
			int x = start.getX() + (end.getX() - start.getX()) * k / steps;
			int z = start.getZ() + (end.getZ() - start.getZ()) * k / steps;
			int y = (int) Math.round(start.getY() + (end.getY() - start.getY()) * (k / (double) steps));
			if (x != prev.getX() && z != prev.getZ())
				innPath(l, new BlockPos(x, y, prev.getZ()), c.palette().path);
			prev = new BlockPos(x, y, z);
			innPath(l, prev, c.palette().path);
		}
		BlockPos center = Builder.toWorld(origin, facing, PW / 2, 1, PD / 2);
		Settlement s = data.registerInn(center, c, seed, 24, Arrays.asList(sq, inn), "Корчма «" + NAMES[Math.floorMod((int) (seed ^ (seed >>> 32)), NAMES.length)] + "»");
		s.extra.putBoolean("Inn", true);
		s.extra.putBoolean("NeedSigns", true);
		int n = pts.size();
		int[] a = pts.get(Math.max(0, i - 45)), b = pts.get(Math.min(n - 1, i + 45));
		s.extra.putLong("WayA", new BlockPos(a[0], a[2] + 1, a[1]).asLong());
		s.extra.putLong("WayB", new BlockPos(b[0], b[2] + 1, b[1]).asLong());
		done(road, data);
		signs(l, s, inn);
		Growth.announce(l, s, "§6Подорожні кажуть: при шляху стала " + s.name + " — є де заночувати й коня поставити.");
	}

	private static void innPath(ServerLevel level, BlockPos surface, BlockState path) {
		if (!level.isLoaded(surface))
			return;
		BlockState block = level.getBlockState(surface);
		if (block.is(Blocks.DIRT_PATH) || block.is(path.getBlock()))
			return;
		if (block.isAir() || Builder.natural(block) || block.canBeReplaced()) {
			level.setBlock(surface, path, 2);
			if (level.isEmptyBlock(surface.below()))
				level.setBlock(surface.below(), Blocks.DIRT.defaultBlockState(), 2);
			for (int i = 1; i <= 2; i++) {
				BlockPos above = surface.above(i);
				BlockState state = level.getBlockState(above);
				if (Builder.natural(state) || state.canBeReplaced())
					level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
			}
		}
	}

	// ================================================================== життя

	/** Щосекунди (з Roads.tick): заселити, стайня, подорожні, ключі. */
	static void tick(ServerLevel l, SettlementData data) {
		for (Settlement s : data.inns()) {
			Building b = inn(s);
			if (b == null || !l.isPositionEntityTicking(b.door()))
				continue;
			VillageLife.populateAll(l, s, data);
			if (l.getGameTime() % 200 == 0)
				Services.stableHorses(l, s, b);
			if (l.getGameTime() % 1200 == 0 && s.extra.getBoolean("NeedSigns")) {
				s.extra.remove("NeedSigns");
				signs(l, s, b);
			}
			guests(l, s, data);
			keys(l, s, data);
			latch(l, b);
			locks(l, s, b, data);
		}
	}

	/** Замки кімнат: найнята — під ключ гостя; вільна — під свій, новий після кожного гостя (старий ключ уже не підійде). Старі корчми з простими дверима — міняють на двері з замком. */
	private static void locks(ServerLevel l, Settlement s, Building b, SettlementData data) {
		for (int i = 0; i < ROOMS.length; i++) {
			int n = i + 1;
			BlockPos d = at(b, ROOMS[i][0], UP + 1, ROOMS[i][1]);
			BlockState st = l.getBlockState(d);
			if (!(st.getBlock() instanceof DoorBlock) || st.getValue(DoorBlock.HALF) != net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
				continue;
			CompoundTag rm = room(s, n);
			long want = rm.contains("K") ? rm.getInt("K") : s.extra.getLong("Free" + n);
			if (want == 0) {
				want = LockDoors.newLock(l.random);
				s.extra.putLong("Free" + n, want);
				data.changed();
			}
			String hint = rm.contains("K") ? "Кімната № " + n + " найнята." : "Кімната № " + n + " — ключ у корчмаря.";
			if (st.getBlock() instanceof LockDoors.LockDoorBlock)
				LockDoors.setLock(l, d, want, hint, true);
			else
				LockDoors.place(l, d, st.getValue(DoorBlock.FACING).getOpposite(), want, hint, true);
		}
	}

	/** Двері кімнат на пружині: хто б не відчинив (гість зсередини, корчмарка з віником), — щойно в проході нікого, клацає замок. */
	private static void latch(ServerLevel l, Building b) {
		for (int[] rm : ROOMS) {
			BlockPos d = at(b, rm[0], UP + 1, rm[1]);
			BlockState st = l.getBlockState(d);
			if (!(st.getBlock() instanceof DoorBlock door) || !st.getValue(DoorBlock.OPEN))
				continue;
			if (!l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(d).inflate(0.7, 0, 0.7).expandTowards(0, 1, 0)).isEmpty())
				continue;
			door.setOpen(null, l, st, d, false);
			l.playSound(null, d, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.35F, 1.6F);
		}
	}

	/** Надвечір по одному підходять шляхом подорожні — з-за обрію, де їх ніхто не бачить. */
	private static void guests(ServerLevel l, Settlement s, SettlementData data) {
		int h = Village.hour(l);
		long day = Village.day(l);
		if (h < 15 || h > 20)
			return;
		int want = 2 + Scenes.roll(s.seed, day, 81) % 4;
		int got = s.extra.getLong("GDay") == day ? s.extra.getInt("GN") : 0;
		if (got >= want || h < 15 + got)
			return;
		BlockPos[] ways = {BlockPos.of(s.extra.getLong("WayA")), BlockPos.of(s.extra.getLong("WayB"))};
		int k = (got + Scenes.roll(s.seed, day, 82)) % 2;
		BlockPos from = ways[k], exit = ways[1 - k];
		if (!l.isPositionEntityTicking(from) || l.getNearestPlayer(from.getX(), from.getY(), from.getZ(), 40, false) != null) {
			from = ways[1 - k];
			exit = ways[k];
			if (!l.isPositionEntityTicking(from) || l.getNearestPlayer(from.getX(), from.getY(), from.getZ(), 40, false) != null)
				return;
		}
		RandomSource r = RandomSource.create(s.seed ^ day * 31 + got);
		Profession[] who = {Profession.FARMER, Profession.COOPER, Profession.SHOEMAKER, Profession.SMITH, Profession.POTTER, Profession.SHEPHERD, Profession.FISHER};
		Profession p = who[r.nextInt(who.length)];
		SettlerEntity e = SettlementContent.settler.create(l);
		if (e == null)
			return;
		String name = PeopleNames.full(s.culture, PeopleNames.first(s.culture, false, r), PeopleNames.family(s.culture, r), false);
		e.setupWanderer(s, exit, day, name, s.culture, p, r.nextInt(5) == 0);
		int g = Builder.realGround(l, from.getX(), from.getZ());
		e.moveTo(from.getX() + 0.5, g + 1, from.getZ() + 0.5, r.nextFloat() * 360, 0);
		l.addFreshEntity(e);
		s.extra.putLong("GDay", day);
		s.extra.putInt("GN", got + 1);
		data.changed();
	}

	/** Місце на ночліг подорожньому — на долівці в шинку. */
	static BlockPos guestBed(Settlement s, int seed) {
		Building b = inn(s);
		if (b == null)
			return s.square();
		int[] f = FLOOR[Math.floorMod(seed, FLOOR.length)];
		return at(b, f[0], 1, f[1]);
	}

	/** Де порається корчмарка — біля печі. */
	static BlockPos kitchen(Settlement s) {
		Building b = inn(s);
		return b == null ? s.square() : at(b, 2, 1, 3);
	}

	/** Ліжка своїх: корчмар, корчмарка — у комірчині; конюх — на сіні під навісом у стайні. */
	static BlockPos staffBed(Building b, int slot) {
		return switch (slot) {
			case 0 -> at(b, 11, 1, 7);
			case 1 -> at(b, 10, 1, 7);
			default -> b.local(4, 1, b.pd() - 5);
		};
	}

	// ================================================================== кімнати й ключі

	private static CompoundTag room(Settlement s, int n) {
		return s.extra.getCompound("Room" + n);
	}

	private static long now(Level l) {
		return Village.day(l) * 24 + Village.hour(l);
	}

	/** Номер кімнати, чиї це двері (або 0). */
	static int roomAt(Settlement s, BlockPos pos) {
		Building b = inn(s);
		if (b == null)
			return 0;
		for (int i = 0; i < ROOMS.length; i++) {
			BlockPos d = at(b, ROOMS[i][0], UP + 1, ROOMS[i][1]);
			if (pos.equals(d) || pos.equals(d.above()))
				return i + 1;
		}
		return 0;
	}

	/** У якій кімнаті pos (на горі), або 0. */
	static int roomOf(Settlement s, BlockPos pos) {
		Building b = inn(s);
		if (b == null)
			return 0;
		int[][] box = {{1, 1, 4, 3}, {6, 1, 8, 3}, {10, 1, 13, 3}, {7, 7, 9, 8}, {11, 7, 13, 8}};
		for (int i = 0; i < box.length; i++)
			for (int x = box[i][0]; x <= box[i][2]; x++)
				for (int z = box[i][1]; z <= box[i][3]; z++)
					for (int y = UP + 1; y <= UP + 3; y++)
						if (at(b, x, y, z).equals(pos))
							return i + 1;
		return 0;
	}

	static boolean validKey(ItemStack st, Settlement s, int room) {
		if (!(st.getItem() instanceof KeyItem) || !st.hasTag())
			return false;
		CompoundTag t = st.getTag(), rm = room(s, room);
		return t.getInt("Inn") == s.id && t.getInt("Room") == room && rm.contains("K") && rm.getInt("K") == t.getInt("K");
	}

	static boolean hasKey(Player p, Settlement s, int room) {
		for (ItemStack st : p.getInventory().items)
			if (validKey(st, s, room))
				return true;
		return validKey(p.getOffhandItem(), s, room);
	}

	/** Ключ гравця від цієї корчми (будь-яка кімната), або null. */
	@Nullable
	private static ItemStack keyOf(Player p, Settlement s) {
		for (ItemStack st : p.getInventory().items)
			if (st.getItem() instanceof KeyItem && st.hasTag() && st.getTag().getInt("Inn") == s.id)
				return st;
		return null;
	}

	private static int rentedBy(Settlement s, Player p) {
		for (int i = 1; i <= ROOMS.length; i++) {
			CompoundTag rm = room(s, i);
			if (rm.hasUUID("P") && rm.getUUID("P").equals(p.getUUID()))
				return i;
		}
		return 0;
	}

	/** Двері кімнати: без свого ключа — замкнено. */
	static boolean door(PlayerInteractEvent.RightClickBlock event, ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		BlockState st = l.getBlockState(event.getPos());
		if (!(st.getBlock() instanceof DoorBlock) || st.getBlock() instanceof LockDoors.LockDoorBlock)
			return false;
		SettlementData data = SettlementData.get(l);
		Settlement s = data.near(event.getPos(), 8);
		if (s == null || !s.inn())
			return false;
		int n = roomAt(s, event.getPos());
		// замок для всіх, і в творчому теж: без свого ключа не відчиниш (хіба що виламаєш)
		if (n == 0 || hasKey(sp, s, n))
			return false;
		// зсередини — відчиняється й так (засувка)
		if (roomOf(s, sp.blockPosition()) == n)
			return false;
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.FAIL);
		// клієнт уже «відчинив» двері в себе — повертаємо йому обидві половини зачиненими, щоб не прослизнув
		BlockPos lower = st.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? event.getPos().below() : event.getPos();
		for (BlockPos q : new BlockPos[] {lower, lower.above()})
			sp.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(l, q));
		l.playSound(null, event.getPos(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8F, 1.3F);
		sp.displayClientMessage(Component.literal("§7Замкнено. Кімната № " + n + " — ключ у корчмаря."), true);
		return true;
	}

	/** Скриню в найнятій кімнаті можна відкривати без докору. */
	static boolean mayUse(Player p, Settlement s, BlockPos pos) {
		int n = roomOf(s, pos);
		return n > 0 && hasKey(p, s, n);
	}

	/** Кнопки в розмові з корчмарем. */
	static void options(ServerPlayer sp, SettlerEntity e, Settlement s, ListTag opts) {
		int mine = rentedBy(s, sp);
		if (mine > 0) {
			Services.opt(opts, "Віддати ключ від кімнати № " + mine, KEY_BACK);
			return;
		}
		if (free(s, now(sp.level())) == 0)
			return;
		Services.opt(opts, "Замовити кімнату", ROOM_MENU);
	}

	static void roomOptions(ListTag opts) {
		Services.opt(opts, "Кімната на ніч — " + Services.price(PRICES[0]), ROOM);
		Services.opt(opts, "Кімната на три ночі — " + Services.price(PRICES[1]), ROOM + 1);
		Services.opt(opts, "Кімната на тиждень — " + Services.price(PRICES[2]), ROOM + 2);
		Services.opt(opts, "Назад", ROOM_BACK);
	}

	private static int free(Settlement s, long now) {
		for (int i = 1; i <= ROOMS.length; i++)
			if (!room(s, i).contains("K"))
				return i;
		return 0;
	}

	static void action(ServerPlayer sp, SettlerEntity e, Settlement s, int a) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		long now = now(l);
		if (a == ROOM_BACK) {
			Dialogue.open(sp, e);
			return;
		}
		if (a == ROOM_MENU) {
			if (rentedBy(s, sp) == 0 && free(s, now) > 0)
				Dialogue.rooms(sp, e);
			else
				Dialogue.open(sp, e, "Вільної кімнати тепер нема.");
			return;
		}
		if (a == KEY_BACK) {
			int n = rentedBy(s, sp);
			ItemStack key = keyOf(sp, s);
			if (n == 0) {
				Dialogue.open(sp, e, "Та ти ж у нас кімнати не наймав.");
				return;
			}
			if (key == null || !validKey(key, s, n)) {
				Dialogue.open(sp, e, "А ключ де? Без ключа не прийму — шукай.");
				return;
			}
			boolean late = now > room(s, n).getLong("U");
			key.shrink(1);
			s.extra.remove("Room" + n);
			data.changed();
			Dialogue.open(sp, e, late ? "Пізненько... Кімната стояла, гроші пропадали. Ну, добре, що хоч приніс — хлопці вже кулаки чухали."
					: "Дякую. Кімната № " + n + " знову вільна — приходь ще, завжди раді.");
			return;
		}
		int k = a - ROOM;
		if (k < 0 || k >= NIGHTS.length)
			return;
		if (rentedBy(s, sp) > 0) {
			Dialogue.open(sp, e, "Та в тебе ж уже є кімната.");
			return;
		}
		int n = free(s, now);
		if (n == 0) {
			Dialogue.open(sp, e, "Ой, усі кімнати зайняті. Хіба на лаві внизу переночуєш.");
			return;
		}
		if (!Services.pay(sp, PRICES[k])) {
			Dialogue.open(sp, e, "Кімната — " + Services.price(PRICES[k]) + ". Нема грошей — є лава біля печі, та й то з ласки.");
			return;
		}
		// до 10-ї ранку після останньої ночі
		long until = (Village.day(l) + NIGHTS[k] + (Village.hour(l) < 6 ? -1 : 0)) * 24 + 10;
		CompoundTag rm = new CompoundTag();
		rm.putUUID("P", sp.getUUID());
		rm.putLong("U", until);
		int serial = l.random.nextInt(1 << 30) + 1;
		rm.putInt("K", serial);
		s.extra.put("Room" + n, rm);
		// коли гість піде, вільну кімнату замкнуть уже новим замком
		s.extra.putLong("Free" + n, LockDoors.newLock(l.random));
		data.changed();
		ItemStack key = new ItemStack(SettlementContent.innKey);
		CompoundTag t = key.getOrCreateTag();
		t.putInt("Inn", s.id);
		t.putInt("Room", n);
		t.putInt("K", serial);
		t.putLong("Lock", serial);
		t.putLong("U", until);
		t.putString("Name", s.name);
		if (!sp.getInventory().add(key))
			sp.drop(key, false);
		String when = NIGHTS[k] == 1 ? "до завтра, до десятої ранку" : "на " + NIGHTS[k] + " ночі" + (NIGHTS[k] > 4 ? "й" : "") + ", до десятої ранку";
		Dialogue.open(sp, e, "Ось ключ від кімнати № " + n + " — нагорі по сходах. Твоя " + when + ". Тільки ключ поверни, бо в нас із цим строго.");
	}

	/** Протермінований ключ: гравець поруч — корчмар гукає хлопців. */
	private static void keys(ServerLevel l, Settlement s, SettlementData data) {
		long now = now(l);
		for (int i = 1; i <= ROOMS.length; i++) {
			CompoundTag rm = room(s, i);
			if (!rm.hasUUID("P") || now <= rm.getLong("U"))
				continue;
			if (now > rm.getLong("U") + 72) {
				// три дні — і корчмар міняє замок; борг пам'ятає
				s.extra.remove("Room" + i);
				ListTag debt = s.extra.getList("Debtors", net.minecraft.nbt.Tag.TAG_INT_ARRAY);
				debt.add(net.minecraft.nbt.NbtUtils.createUUID(rm.getUUID("P")));
				s.extra.put("Debtors", debt);
				data.changed();
				continue;
			}
			if (l.getPlayerByUUID(rm.getUUID("P")) instanceof ServerPlayer sp && sp.blockPosition().closerThan(s.center, s.radius + 6))
				brawl(l, s, sp, "А ключ від кімнати?! Хлопці, а покажіть-но гостеві, як у нас ключів не вертають!");
		}
		ListTag debt = s.extra.getList("Debtors", net.minecraft.nbt.Tag.TAG_INT_ARRAY);
		for (int i = 0; i < debt.size(); i++)
			if (l.getPlayerByUUID(net.minecraft.nbt.NbtUtils.loadUUID(debt.get(i))) instanceof ServerPlayer sp && sp.blockPosition().closerThan(s.center, s.radius + 6))
				brawl(l, s, sp, "О, хто прийшов! Той самий, що з ключем утік. Хлопці!..");
	}

	private static void brawl(ServerLevel l, Settlement s, ServerPlayer sp, String cry) {
		AABB area = new AABB(s.center).inflate(s.radius + 10, 12, s.radius + 10);
		List<SettlerEntity> all = l.getEntitiesOfClass(SettlerEntity.class, area, x -> x.settlementId() == s.id && !x.corpse() && x.isAlive());
		for (SettlerEntity x : all)
			if (x.brawling())
				return;
		int n = 0;
		SettlerEntity keeper = null;
		for (SettlerEntity x : all) {
			if (x.profession() == Profession.INNKEEPER && !x.female())
				keeper = x;
			if (x.child() || x.female() || x.profession() == Profession.INNKEEPER || n >= 3)
				continue;
			x.startBrawl(sp);
			n++;
		}
		if (keeper == null)
			for (SettlerEntity x : all)
				if (x.profession() == Profession.INNKEEPER)
					keeper = x;
		if (keeper != null && n > 0)
			keeper.say(cry);
	}

	/** Отримав своє: ключ забирають, кімнату звільняють, борг прощено. */
	static void settle(ServerLevel l, Settlement s, ServerPlayer sp) {
		SettlementData data = SettlementData.get(l);
		ItemStack key = keyOf(sp, s);
		if (key != null)
			key.shrink(1);
		int n = rentedBy(s, sp);
		if (n > 0)
			s.extra.remove("Room" + n);
		ListTag debt = s.extra.getList("Debtors", net.minecraft.nbt.Tag.TAG_INT_ARRAY);
		for (int i = debt.size() - 1; i >= 0; i--)
			if (net.minecraft.nbt.NbtUtils.loadUUID(debt.get(i)).equals(sp.getUUID()))
				debt.remove(i);
		s.extra.put("Debtors", debt);
		s.addRep(sp.getUUID(), -5);
		data.changed();
		sp.displayClientMessage(Component.literal(key != null ? "§cКлюч у тебе забрали. І бока намʼяли." : "§cБока намʼяли — за ключ, якого ти не повернув."), true);
	}

	// ================================================================== ключ

	public static class KeyItem extends Item {
		public KeyItem() {
			super(new Item.Properties().stacksTo(1));
		}

		@Override
		public Component getName(ItemStack st) {
			if (st.hasTag() && st.getTag().contains("Room"))
				return Component.literal("Ключ від кімнати № " + st.getTag().getInt("Room"));
			if (st.hasTag() && st.getTag().contains("Title"))
				return Component.literal(st.getTag().getString("Title"));
			if (st.hasTag() && st.getTag().getLong("Lock") != 0)
				return Component.literal("Ключ");
			return Component.literal(this == SettlementContent.key ? "Ключ-заготовка" : super.getName(st).getString());
		}

		@Override
		public void appendHoverText(ItemStack st, @Nullable Level l, List<Component> tip, TooltipFlag f) {
			if (!st.hasTag() || st.getTag().getLong("Lock") == 0) {
				tip.add(Component.literal("§7Shift+ПКМ по дверях з замком — підібрати ключ"));
				tip.add(Component.literal("§7(маючи ключ від замкнених — доробити дублікат)"));
				return;
			}
			CompoundTag t = st.getTag();
			if (!t.contains("Room")) {
				if (t.contains("Door")) {
					BlockPos d = BlockPos.of(t.getLong("Door"));
					tip.add(Component.literal("§7Від дверей: " + d.getX() + " " + d.getY() + " " + d.getZ()));
				}
				tip.add(Component.literal("§7Shift+ПКМ по дверях без замка — відмикатиме й їх"));
				return;
			}
			tip.add(Component.literal("§7" + t.getString("Name")));
			long u = t.getLong("U");
			tip.add(Component.literal("§7Повернути корчмареві до 10-ї ранку " + (u / 24 + 1) + "-го дня"));
			if (l != null && now(l) > u)
				tip.add(Component.literal("§cТермін минув — поверни, поки не шукають!"));
		}
	}
}
