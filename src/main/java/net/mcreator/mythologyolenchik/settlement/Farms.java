package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.mcreator.mythologyolenchik.decor.CityDecorBlocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Польове господарство на околиці українського села. Воли й хлібороб працюють на головному полі;
 * город, перелога й реманент стоять довкола спільної стежки від села. Кожне поле має стан (стерня → зорано → засіяно → достигло → скошено, снопи → звезено → стерня), і робота
 * йде за станом, а не за годинником: хлібороб уранці бере плуг, виводить волів за налигач, кладе ярмо, оре борознами з
 * розворотами (плуг не чіпає засіяного), розпрягає й заводить волів у загін; сіє з торби; косить і в'яже снопи; звозить снопи
 * гарбою до двору. Дощ перериває роботу, увечері — додому; хто говорить із гравцем — чекає. Якщо поруч нікого з гравців,
 * робота робиться одразу (спрощено), а ріст — за часом. Зрідка віл вибирається з погано зачиненого загону.
 * Уже згенероване не змінюється: розмітка — лише на незайманій траві й ґрунті.
 */
public final class Farms {
	private Farms() {
	}

	static final int STUBBLE = 0, PLOUGHED = 1, SOWN = 2, RIPE = 3, CUT = 4;
	static final String[] STATE = {"стерня", "зоране", "засіяне", "достигло", "скошене, снопи"};
	static final int J_PLOUGH = 1, J_SOW = 2, J_REAP = 3, J_CART = 4;
	/** Від посіву до жнив (тіки) — півтори доби. */
	static final long GROW = 36000;
	static final int M = 4;

	// ================================================================== дані

	static final class Field {
		/** Клітинки в координатах господарства: a — поперек, b — уздовж (оранка йде вздовж b). */
		int a0, a1, b0, b1, state;
		int[] trim = new int[4];
		String crop = "wheat";
		long since;
		final List<int[]> sheaves = new ArrayList<>();

		CompoundTag save() {
			CompoundTag t = new CompoundTag();
			t.putIntArray("R", new int[] {a0, a1, b0, b1});
			t.putIntArray("Trim", trim);
			t.putInt("S", state);
			t.putString("C", crop);
			t.putLong("T", since);
			int[] sh = new int[sheaves.size() * 2];
			for (int i = 0; i < sheaves.size(); i++) {
				sh[i * 2] = sheaves.get(i)[0];
				sh[i * 2 + 1] = sheaves.get(i)[1];
			}
			t.putIntArray("Sh", sh);
			return t;
		}

		static Field load(CompoundTag t) {
			Field f = new Field();
			int[] r = t.getIntArray("R");
			if (r.length == 4) {
				f.a0 = r[0];
				f.a1 = r[1];
				f.b0 = r[2];
				f.b1 = r[3];
			}
			int[] trim = t.getIntArray("Trim");
			if (trim.length == 4)
				f.trim = trim;
			f.state = t.getInt("S");
			f.crop = t.getString("C");
			f.since = t.getLong("T");
			int[] sh = t.getIntArray("Sh");
			for (int i = 0; i + 1 < sh.length; i += 2)
				f.sheaves.add(new int[] {sh[i], sh[i + 1]});
			return f;
		}

		boolean contains(int a, int b) {
			if (a < a0 || a > a1 || b < b0 || b > b1)
				return false;
			int left = 2 * (a - a0), right = 2 * (a1 - a);
			return left + b - b0 >= trim[0] && right + b - b0 >= trim[1]
					&& left + b1 - b >= trim[2] && right + b1 - b >= trim[3];
		}

		int width() {
			return a1 - a0 + 1;
		}
	}

	static final class Farm {
		boolean none;
		/** Клітинка (0,0) господарства; out — від села, lat — поперек. */
		BlockPos o = BlockPos.ZERO;
		Direction out = Direction.NORTH;
		int fw, bEnd, home = -1, jobsToday, tries;
		int layoutVersion, threshWork;
		BlockPos barnBin, barnGrain, barnStep, threshFloor;
		long day = -1, escapeDay = -100, restockDay = -100;
		final List<Field> fields = new ArrayList<>();

		Direction lat() {
			return out.getClockWise();
		}

		BlockPos cell(int a, int b) {
			Direction l = lat();
			return new BlockPos(o.getX() + l.getStepX() * a + out.getStepX() * b, 0, o.getZ() + l.getStepZ() * a + out.getStepZ() * b);
		}

		/** Точка (у «клітинкових» одиницях: центр клітинки — ціле число) без висоти. */
		double x(double a, double b) {
			return o.getX() + 0.5 + lat().getStepX() * a + out.getStepX() * b;
		}

		double z(double a, double b) {
			return o.getZ() + 0.5 + lat().getStepZ() * a + out.getStepZ() * b;
		}

		Vec3 at(ServerLevel l, double a, double b) {
			double x = x(a, b), z = z(a, b);
			return new Vec3(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)), z);
		}

		float yaw(Direction d) {
			return d.toYRot();
		}

		BlockPos penCenter(ServerLevel l) {
			BlockPos c = cell(-6, M + 4);
			return new BlockPos(c.getX(), l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()), c.getZ());
		}

		boolean inPen(Vec3 p) {
			// внутрішність загону: a ∈ [-10,-4], b ∈ [M+2, M+6]
			double[] ab = local(p);
			return ab[0] >= -10.6 && ab[0] <= -3.4 && ab[1] >= M + 1.4 && ab[1] <= M + 6.6;
		}

		/** Світова точка → (a, b). */
		double[] local(Vec3 p) {
			double dx = p.x - (o.getX() + 0.5), dz = p.z - (o.getZ() + 0.5);
			Direction l = lat();
			return new double[] {dx * l.getStepX() + dz * l.getStepZ(), dx * out.getStepX() + dz * out.getStepZ()};
		}

		boolean contains(Field field, Vec3 position) {
			double[] ab = local(position);
			return field.contains(Mth.floor(ab[0] + .5), Mth.floor(ab[1] + .5));
		}

		List<BlockPos> gates() {
			return List.of(cell(-3, M + 3), cell(-3, M + 4), cell(-3, M + 5));
		}

		BlockPos plug() {
			return cell(-8, M);
		}

		List<BlockPos> hay() {
			return List.of(cell(-4, M), cell(-5, M), cell(-6, M), cell(-4, M - 1), cell(-5, M - 1), cell(-6, M - 1));
		}

		AABB area() {
			BlockPos a = cell(-16, 0), b = cell(fw + 1, bEnd + 4);
			return new AABB(Math.min(a.getX(), b.getX()), -64, Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()) + 1, 320, Math.max(a.getZ(), b.getZ()) + 1);
		}

		CompoundTag save() {
			CompoundTag t = new CompoundTag();
			t.putBoolean("None", none);
			t.putInt("Tries", tries);
			t.putInt("LayoutVersion", layoutVersion);
			if (none)
				return t;
			t.putLong("O", o.asLong());
			t.putInt("Out", out.get2DDataValue());
			t.putIntArray("Dim", new int[] {fw, bEnd, home, jobsToday});
			t.putLongArray("Days", new long[] {day, escapeDay, restockDay});
			if (barnBin != null) {
				t.putLongArray("Barn", new long[] {barnBin.asLong(), barnGrain.asLong(), barnStep.asLong(), threshFloor.asLong()});
				t.putInt("Thresh", threshWork);
			}
			ListTag fl = new ListTag();
			for (Field f : fields)
				fl.add(f.save());
			t.put("Fields", fl);
			return t;
		}

		static Farm load(CompoundTag t) {
			Farm f = new Farm();
			f.none = t.getBoolean("None");
			f.tries = t.getInt("Tries");
			f.layoutVersion = t.getInt("LayoutVersion");
			if (f.none || !t.contains("O"))
				return f;
			f.o = BlockPos.of(t.getLong("O"));
			f.out = Direction.from2DDataValue(t.getInt("Out"));
			int[] d = t.getIntArray("Dim");
			if (d.length == 4) {
				f.fw = d[0];
				f.bEnd = d[1];
				f.home = d[2];
				f.jobsToday = d[3];
			}
			long[] ds = t.getLongArray("Days");
			if (ds.length == 3) {
				f.day = ds[0];
				f.escapeDay = ds[1];
				f.restockDay = ds[2];
			}
			long[] barn = t.getLongArray("Barn");
			if (barn.length == 4) {
				f.barnBin = BlockPos.of(barn[0]);
				f.barnGrain = BlockPos.of(barn[1]);
				f.barnStep = BlockPos.of(barn[2]);
				f.threshFloor = BlockPos.of(barn[3]);
				f.threshWork = t.getInt("Thresh");
			}
			for (Tag x : t.getList("Fields", Tag.TAG_COMPOUND))
				f.fields.add(Field.load((CompoundTag) x));
			return f;
		}
	}

	private static final Map<Settlement, Farm> CACHE = new WeakHashMap<>();

	@Nullable
	static Farm farm(Settlement s) {
		Farm f = CACHE.get(s);
		if (f == null && s.extra.contains("Farm")) {
			f = Farm.load(s.extra.getCompound("Farm"));
			CACHE.put(s, f);
		}
		return f;
	}

	static void store(Settlement s, Farm f, SettlementData data) {
		CACHE.put(s, f);
		s.extra.put("Farm", f.save());
		data.changed();
	}

	// ================================================================== щосекунди (VillageLife)

	static void tick(ServerLevel l, Settlement s, SettlementData data, int sec) {
		if (!s.culture.ukrainian || s.inn())
			return;
		Farm f = farm(s);
		if (f == null || f.fields.isEmpty() && (!f.none || f.layoutVersion < 2)) {
			if (sec % 20 == 11)
				tryLayout(l, s, data, false);
			return;
		}
		if (f.none)
			return;
		Job j = JOBS.get(s.id);
		if (j != null && l.getGameTime() - j.seen > 600) {
			// господаря давно не видно (вивантажився) — справу облишено; упряжка сама вернеться
			drop(l, j);
			j = null;
		}
		if (sec % 30 == 17)
			grow(l, f);
		if (sec % 5 == 3 && j == null)
			plan(l, s, f, data, false, -1);
		if (sec % 10 == 6)
			pen(l, s, f, data, j);
	}

	// ================================================================== розмітка

	static String tryLayout(ServerLevel l, Settlement s, SettlementData data, boolean force) {
		Farm old = farm(s);
		if (old != null && !old.fields.isEmpty())
			return "уже є";
		int attempt = old == null || old.layoutVersion < 2 ? 0 : old.tries;
		RandomSource r = RandomSource.create(s.seed * 31 + 77 + attempt * 13L);
		Farmyard.Style style = Farmyard.Style.forVillage(s, r);
		List<Direction> dirs = new ArrayList<>(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST));
		Collections.shuffle(dirs, new java.util.Random(s.seed));
		boolean near = false, unloaded = false;
		for (Farmyard.Style size : style == Farmyard.Style.SMALL ? List.of(style) : List.of(style, Farmyard.Style.SMALL)) {
			for (Direction d : dirs)
				for (int distance = Math.max(24, s.radius - 24) + attempt % 4; distance <= s.radius + 35; distance += 8)
					for (int offset : new int[] {0, -12, 12, -24, 24, -36, 36}) {
						Farm f = Farmyard.plan(size, s.center.relative(d, distance).relative(d.getClockWise(), offset), d, s.seed);
						int valid = Farmyard.validate(l, s, data, f, size);
						if (valid == 3) {
							unloaded = true;
							continue;
						}
						if (valid == 1)
							continue;
						List<BlockPos> path = Farmyard.approach(l, s, f);
						if (path.isEmpty())
							continue;
						if (valid == 2 && !force) {
							near = true;
							continue;
						}
						build(l, s, f, size, path, r);
						store(s, f, data);
						return "польовий двір: " + size.title + " (" + d.getName() + ")";
					}
		}
		if (!near && !unloaded) {
			Farm f = old != null && old.layoutVersion > 0 ? old : new Farm();
			f.layoutVersion = 2;
			f.tries = attempt + 1;
			f.none = f.tries >= 12;
			store(s, f, data);
		}
		return near ? "місце є, але поруч гравець" : unloaded ? "частина околиці ще не завантажена" : "немає сухого місця зі стежкою до села";
	}

	static BlockPos ground(ServerLevel l, BlockPos c) {
		return new BlockPos(c.getX(), l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()) - 1, c.getZ());
	}

	static void clearAbove(ServerLevel l, BlockPos g) {
		BlockState up = l.getBlockState(g.above());
		if (!up.isAir() && up.canBeReplaced() && l.getFluidState(g.above()).isEmpty()) {
			l.setBlock(g.above(), Blocks.AIR.defaultBlockState(), 2);
			BlockState up2 = l.getBlockState(g.above(2));
			if (!up2.isAir() && up2.canBeReplaced())
				l.setBlock(g.above(2), Blocks.AIR.defaultBlockState(), 2);
		}
	}

	static void put(ServerLevel l, BlockPos p, BlockState st) {
		BlockState here = l.getBlockState(p);
		if (here.isAir() || here.canBeReplaced())
			l.setBlock(p, st, 3);
	}

	static void build(ServerLevel l, Settlement s, Farm f, Farmyard.Style style, List<BlockPos> path, RandomSource r) {
		Farmyard.buildPaths(l, f, path);
		Field field = f.fields.get(0);
		float growth = style == Farmyard.Style.FALLOW ? .34F : .73F;
		field.since = l.getGameTime() - (long) (growth * GROW);
		for (int a = field.a0; a <= field.a1; a++)
			for (int b = field.b0; b <= field.b1; b++) {
				if (!field.contains(a, b))
					continue;
				BlockPos g = ground(l, f.cell(a, b));
				clearAbove(l, g);
				till(l, g);
				CropBlock crop = (CropBlock) crop(field.crop);
				int age = Mth.clamp(Math.round(growth * crop.getMaxAge() + r.nextFloat() - .45F), 0, crop.getMaxAge());
				l.setBlock(g.above(), crop.getStateForAge(age), 3);
			}
		Farmyard.plots(l, f, style, r);
		// двір: загін 9×7 (a −11..−3, b M+1..M+7), ворота на три прольоти до полів
		BlockPos pc = f.cell(-6, M + 4);
		int py = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pc.getX(), pc.getZ());
		for (int a = -11; a <= -3; a++)
			for (int b = M + 1; b <= M + 7; b++) {
				BlockPos g = ground(l, f.cell(a, b));
				clearAbove(l, g);
				if (g.getY() == py)
					l.setBlock(g, Blocks.AIR.defaultBlockState(), 3);
				l.setBlock(g.atY(py - 1), r.nextInt(3) == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 3);
			}
		List<BlockPos> fences = new ArrayList<>();
		Direction lat = f.lat();
		for (int a = -11; a <= -3; a++)
			for (int b = M + 1; b <= M + 7; b++) {
				if (a != -11 && a != -3 && b != M + 1 && b != M + 7)
					continue;
				BlockPos g = ground(l, f.cell(a, b)).above();
				if (a == -3 && b >= M + 3 && b <= M + 5)
					put(l, g, DecorBlocks.POLE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, lat));
				else {
					put(l, g, DecorBlocks.POLE_FENCE.defaultBlockState());
					fences.add(g);
				}
			}
		// повітка під очеретом уздовж задньої стінки
		for (int[] ab : new int[][] {{-9, M + 2}, {-9, M + 6}, {-11, M + 2}, {-11, M + 6}})
			for (int k = 0; k < 3; k++) {
				BlockPos p = f.cell(ab[0], ab[1]).atY(py + k);
				put(l, p, DecorBlocks.POLE_FENCE.defaultBlockState());
				fences.add(p);
			}
		for (int a = -11; a <= -9; a++)
			for (int b = M + 1; b <= M + 7; b++)
				put(l, f.cell(a, b).atY(py + 3), DecorBlocks.REED_THATCH_SLAB.defaultBlockState());
		for (BlockPos p : fences)
			l.setBlock(p, Block.updateFromNeighbourShapes(l.getBlockState(p), l, p), 3);
		put(l, ground(l, f.cell(-5, M + 6)).above(), DecorBlocks.KORYTO.defaultBlockState().setValue(DecorBlockFacing(), lat));
		put(l, ground(l, f.cell(-12, M + 2)).above(), net.mcreator.mythologyolenchik.decor.DecorUse.stih(ground(l, f.cell(-12, M + 2)).above()));
		put(l, ground(l, f.cell(-12, M + 4)).above(), net.mcreator.mythologyolenchik.decor.DecorUse.stih(ground(l, f.cell(-12, M + 4)).above()));
		put(l, ground(l, f.plug()).above(), DecorBlocks.PLUG.defaultBlockState().setValue(DecorBlockFacing(), f.out));
		put(l, f.cell(-10, M + 3).atY(py), CityDecorBlocks.SACK.defaultBlockState());
		put(l, f.cell(-10, M + 5).atY(py), Blocks.HAY_BLOCK.defaultBlockState());
		put(l, f.cell(-8, M + 6).atY(py), Builder.facing(CityDecorBlocks.HITCHING_POST.defaultBlockState(), lat));
		Farmyard.supplyCorner(l, f, style);
		// господар — хлібороб із найближчої хати
		double best = Double.MAX_VALUE;
		for (Resident res : s.residents)
			if (res.profession == Profession.FARMER && !res.dead) {
				Building hb = s.building(res.home);
				if (hb != null && hb.door().distSqr(pc) < best) {
					best = hb.door().distSqr(pc);
					f.home = res.home;
				}
			}
		// пара волів у загоні
		for (int k = 0; k < 2; k++)
			spawnOx(l, f, k);
	}

	private static net.minecraft.world.level.block.state.properties.DirectionProperty DecorBlockFacing() {
		return net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
	}

	private static void spawnOx(ServerLevel l, Farm f, int k) {
		OxEntity o = SettlementContent.ox.create(l);
		if (o == null)
			return;
		Vec3 p = f.at(l, -7 + k * 2, M + 3 + k);
		o.moveTo(p.x, p.y, p.z, l.random.nextFloat() * 360, 0);
		o.setPen(f.penCenter(l));
		o.setPersistenceRequired();
		l.addFreshEntity(o);
	}

	static void sheaves(ServerLevel l, Farm f, Field fd) {
		fd.sheaves.clear();
		int as = (fd.a0 + fd.a1) / 2;
		for (int b = fd.b0 + 2; b <= fd.b1 - 1; b += 4) {
			BlockPos g = ground(l, f.cell(as, b));
			clearAbove(l, g);
			put(l, g.above(), net.mcreator.mythologyolenchik.decor.DecorUse.stih(g).setValue(DecorBlockFacing(), f.out));
			fd.sheaves.add(new int[] {as, b});
		}
	}

	// ================================================================== ґрунт і культури

	static Block crop(String id) {
		return switch (id) {
			case "potatoes" -> Blocks.POTATOES;
			case "carrots" -> Blocks.CARROTS;
			case "beetroots" -> Blocks.BEETROOTS;
			case "corn" -> DecorBlocks.CORN_CROP;
			case "sunflower" -> DecorBlocks.SUNFLOWER_CROP;
			default -> Blocks.WHEAT;
		};
	}

	static Item seed(String id) {
		return switch (id) {
			case "potatoes" -> Items.POTATO;
			case "carrots" -> Items.CARROT;
			case "beetroots" -> Items.BEETROOT_SEEDS;
			case "corn" -> DecorBlocks.CORN;
			case "sunflower" -> DecorBlocks.SUNFLOWER_SEEDS;
			default -> Items.WHEAT_SEEDS;
		};
	}

	/** Зорати клітинку (g — ґрунт). Засіяне не чіпає. true — щось змінилось. */
	static boolean till(ServerLevel l, BlockPos g) {
		BlockState gs = l.getBlockState(g);
		BlockState up = l.getBlockState(g.above());
		if (up.getBlock() instanceof CropBlock || up.is(DecorBlocks.STIH))
			return false;
		if (gs.getBlock() instanceof FarmBlock) {
			if (gs.getValue(FarmBlock.MOISTURE) < 7)
				l.setBlock(g, gs.setValue(FarmBlock.MOISTURE, 7), 2);
			return false;
		}
		if (!FarmTeamEntity.isSoil(gs) || !l.getFluidState(g.above()).isEmpty())
			return false;
		if (!up.isAir()) {
			if (!up.canBeReplaced())
				return false;
			l.setBlock(g.above(), Blocks.AIR.defaultBlockState(), 2);
		}
		l.setBlock(g, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), 2);
		return true;
	}

	private static int age(BlockState st) {
		for (Property<?> p : st.getProperties())
			if (p instanceof IntegerProperty ip && p.getName().equals("age"))
				return st.getValue(ip);
		return 0;
	}

	private static boolean plant(ServerLevel l, BlockPos g, String crop) {
		if (!(l.getBlockState(g).getBlock() instanceof FarmBlock))
			till(l, g);
		if (!(l.getBlockState(g).getBlock() instanceof FarmBlock) || !l.getBlockState(g.above()).isAir())
			return false;
		if (crop(crop) instanceof CropBlock c)
			l.setBlock(g.above(), c.getStateForAge(0), 2);
		return true;
	}

	private static boolean loaded(ServerLevel l, Farm f, Field fd) {
		return l.isLoaded(f.cell(fd.a0, fd.b0)) && l.isLoaded(f.cell(fd.a1, fd.b1)) && l.isLoaded(f.cell(fd.a0, fd.b1)) && l.isLoaded(f.cell(fd.a1, fd.b0));
	}

	/** Ріст за часом (і без гравця поруч), волога ріллі; достигле — «достигло». */
	private static void grow(ServerLevel l, Farm f) {
		long now = l.getGameTime();
		for (Field fd : f.fields) {
			if (fd.state != SOWN && fd.state != PLOUGHED || !loaded(l, f, fd))
				continue;
			float frac = (now - fd.since) / (float) GROW;
			for (int a = fd.a0; a <= fd.a1; a++)
				for (int b = fd.b0; b <= fd.b1; b++) {
					if (!fd.contains(a, b))
						continue;
					BlockPos g = ground(l, f.cell(a, b));
					BlockState gs = l.getBlockState(g);
					if (gs.getBlock() instanceof CropBlock) {
						g = g.below();
						gs = l.getBlockState(g);
					}
					if (gs.getBlock() instanceof FarmBlock && gs.getValue(FarmBlock.MOISTURE) < 5)
						l.setBlock(g, gs.setValue(FarmBlock.MOISTURE, 7), 2);
					if (fd.state != SOWN)
						continue;
					BlockState up = l.getBlockState(g.above());
					if (up.getBlock() instanceof CropBlock c) {
						int noise = Math.floorMod(a * 7 + b * 13, 3) - 1;
						int target = Mth.clamp((int) (frac * c.getMaxAge()) + (frac < 1 ? noise : 0), 0, c.getMaxAge());
						if (age(up) < target && l.random.nextInt(3) != 0)
							l.setBlock(g.above(), c.getStateForAge(Math.min(target, age(up) + 1)), 2);
					}
				}
			if (fd.state == SOWN && frac >= 1.08F)
				fd.state = RIPE;
		}
	}

	// ================================================================== робота: вибір

	static final Map<Integer, Job> JOBS = new HashMap<>();
	static final Map<UUID, Job> BY_FARMER = new HashMap<>();

	static final class Job {
		int sid, kind, field, phase, t, sub, sub2, rainT, kept;
		UUID farmer;
		@Nullable
		UUID team, oxA, oxB;
		boolean plugTaken, aborting, said;
		long seen;
		final List<Vec3> route = new ArrayList<>();
	}

	static boolean busy(SettlerEntity e) {
		return !BY_FARMER.isEmpty() && BY_FARMER.containsKey(e.getUUID());
	}

	private static boolean observed(ServerLevel l, Farm f) {
		AABB a = f.area().inflate(40, 0, 40);
		for (ServerPlayer p : l.players())
			if (a.contains(p.getX(), Mth.clamp(p.getY(), -60, 300), p.getZ()))
				return true;
		return false;
	}

	static List<OxEntity> oxen(ServerLevel l, Farm f) {
		BlockPos pc = f.penCenter(l);
		return l.getEntitiesOfClass(OxEntity.class, f.area().inflate(48, 0, 48),
				o -> o.isAlive() && !o.isBaby() && o.pen() != null && o.pen().distSqr(pc) < 4 && o.farmAt == null);
	}

	@Nullable
	private static SettlerEntity farmer(ServerLevel l, Settlement s, Farm f, boolean male, boolean force) {
		SettlerEntity best = null;
		double bd = 120 * 120;
		Vec3 pc = Vec3.atCenterOf(f.penCenter(l));
		for (Resident r : s.residents) {
			if (r.dead || r.child || r.profession != Profession.FARMER || r.sick >= 0 || male && r.female || BY_FARMER.containsKey(r.uuid))
				continue;
			if (!(l.getEntity(r.uuid) instanceof SettlerEntity e) || !e.isAlive() || e.isSleeping() || e.travelPaused() || e.isPassenger() || e.elder() || e.activity() == SettlerEntity.THRESH || e.activity() == SettlerEntity.WINNOW)
				continue;
			if (!force) {
				SettlerEntity.Plan p = e.currentPlan();
				if (p == null || p.sleep() || p.act() != SettlerEntity.WORK && p.act() != SettlerEntity.CHORES && p.act() != SettlerEntity.MOW && p.act() != SettlerEntity.CHOP)
					continue;
			}
			double d = e.distanceToSqr(pc) * (r.home == f.home ? 0.25 : 1);
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	/** Яку роботу зараз узяти. kindWanted < 0 — за станом полів. */
	static String plan(ServerLevel l, Settlement s, Farm f, SettlementData data, boolean force, int kindWanted) {
		int h = Village.hour(l);
		if (!force && (Village.winter(l) || l.isRaining() || h < 7 || h > 14))
			return "не час";
		long day = Village.day(l);
		if (f.day != day) {
			// пропущені дні (нікого не було): спрощено — по дві справи на день
			if (f.day >= 0 && day - f.day >= 2 && !observed(l, f))
				for (int k = 0; k < Math.min(6, (day - f.day - 1) * 2); k++)
					if (!simulateNext(l, f))
						break;
			f.day = day;
			f.jobsToday = 0;
			store(s, f, data);
		}
		if (!force && f.jobsToday >= 3)
			return "на сьогодні досить";
		List<OxEntity> ox = oxen(l, f);
		int[][] order = {{RIPE, J_REAP}, {CUT, J_CART}, {STUBBLE, J_PLOUGH}, {PLOUGHED, J_SOW}};
		for (int[] o : order) {
			if (kindWanted > 0 && o[1] != kindWanted)
				continue;
			boolean oxJob = o[1] == J_PLOUGH || o[1] == J_CART;
			if (oxJob && ox.size() < 2)
				continue;
			for (int i = 0; i < f.fields.size(); i++) {
				Field fd = f.fields.get(i);
				if (fd.state != o[0] || !loaded(l, f, fd))
					continue;
				if (!force && !observed(l, f)) {
					simulate(l, f, fd, o[1]);
					f.jobsToday++;
					store(s, f, data);
					return "зроблено без свідків: " + STATE[fd.state];
				}
				SettlerEntity e = farmer(l, s, f, oxJob, force);
				if (e == null)
					return "нема вільного хлібороба";
				Job j = new Job();
				j.sid = s.id;
				j.kind = o[1];
				j.field = i;
				j.farmer = e.getUUID();
				j.seen = l.getGameTime();
				if (oxJob) {
					j.oxA = ox.get(0).getUUID();
					j.oxB = ox.get(1).getUUID();
					j.phase = o[1] == J_PLOUGH ? PH_PLUG : PH_GATE;
				} else
					j.phase = PH_GO;
				JOBS.put(s.id, j);
				BY_FARMER.put(e.getUUID(), j);
				e.getNavigation().stop();
				e.say(switch (o[1]) {
					case J_PLOUGH -> pick(l, "Ну, піду волів запрягати — поле саме не зореться.", "Пора орати. Де мій плуг?", "Гей, сірі, на роботу!");
					case J_CART -> pick(l, "Снопи самі до двору не прийдуть — запрягаю гарбу.", "Поїду по снопи, доки сухо.");
					case J_SOW -> pick(l, "Рілля чекає — піду сіяти.", "Зерно в торбу — і на поле.");
					default -> pick(l, "Жито достигло — пора жати!", "Ану, коса, ходімо в поле.");
				});
				return "почато: " + kindName(o[1]) + " на полі " + (i + 1) + " — " + e.getName().getString();
			}
		}
		return "нема роботи";
	}

	static String kindName(int k) {
		return switch (k) {
			case J_PLOUGH -> "оранка";
			case J_SOW -> "посів";
			case J_REAP -> "жнива";
			default -> "звезення снопів";
		};
	}

	private static String pick(ServerLevel l, String... v) {
		return v[l.random.nextInt(v.length)];
	}

	/** Без свідків: одразу наступна справа на якомусь полі. */
	private static boolean simulateNext(ServerLevel l, Farm f) {
		int[][] order = {{RIPE, J_REAP}, {CUT, J_CART}, {STUBBLE, J_PLOUGH}, {PLOUGHED, J_SOW}};
		for (int[] o : order)
			for (Field fd : f.fields)
				if (fd.state == o[0] && loaded(l, f, fd)) {
					simulate(l, f, fd, o[1]);
					return true;
				}
		return false;
	}

	static void simulate(ServerLevel l, Farm f, Field fd, int kind) {
		long now = l.getGameTime();
		for (int a = fd.a0; a <= fd.a1; a++)
			for (int b = fd.b0; b <= fd.b1; b++) {
				if (!fd.contains(a, b))
					continue;
				BlockPos g = ground(l, f.cell(a, b));
				if (l.getBlockState(g).getBlock() instanceof CropBlock || l.getBlockState(g).is(DecorBlocks.STIH))
					g = g.below();
				switch (kind) {
					case J_PLOUGH -> till(l, g);
					case J_SOW -> plant(l, g, fd.crop);
					case J_REAP -> {
						if (l.getBlockState(g.above()).getBlock() instanceof CropBlock)
							l.setBlock(g.above(), Blocks.AIR.defaultBlockState(), 2);
					}
					default -> {
						if (l.getBlockState(g.above()).is(DecorBlocks.STIH))
							l.setBlock(g.above(), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		switch (kind) {
			case J_PLOUGH -> fd.state = PLOUGHED;
			case J_SOW -> {
				fd.state = SOWN;
				fd.since = now;
			}
			case J_REAP -> {
				fd.state = CUT;
				sheaves(l, f, fd);
			}
			default -> {
				fd.state = STUBBLE;
				fd.sheaves.clear();
				for (BlockPos h : f.hay()) {
					BlockPos p = ground(l, h).above();
					if (l.getBlockState(p).isAir()) {
						l.setBlock(p, net.mcreator.mythologyolenchik.decor.DecorUse.stih(p), 3);
						break;
					}
				}
			}
		}
	}

	// ================================================================== робота: крок за кроком (щотіку, з тіку хлібороба)

	static final int PH_PLUG = 0, PH_GATE = 1, PH_FETCH = 2, PH_LEADOUT = 3, PH_YOKE = 4, PH_PLACE = 5, PH_TRAVEL = 6, PH_WORK = 7, PH_RETURN = 8,
			PH_UNLOAD = 9, PH_UNYOKE = 10, PH_LEADIN = 11, PH_OUT = 12, PH_PLUGBACK = 13, PH_GO = 20, PH_SOW = 21, PH_REAP = 22, PH_BIND = 23;

	static void tickNpc(SettlerEntity e) {
		if (BY_FARMER.isEmpty() || !(e.level() instanceof ServerLevel l))
			return;
		Job j = BY_FARMER.get(e.getUUID());
		if (j == null)
			return;
		Settlement s = SettlementData.get(l).byId(j.sid);
		Farm f = s == null ? null : farm(s);
		if (f == null || j.field >= f.fields.size() || !e.isAlive()) {
			drop(l, j);
			return;
		}
		j.seen = l.getGameTime();
		step(l, s, f, j, e);
	}

	private static void setPhase(Job j, int ph) {
		j.phase = ph;
		j.t = 0;
		j.sub2 = 0;
	}

	private static void act(SettlerEntity e, int act, Item hand) {
		e.act(act);
		ItemStack cur = e.getMainHandItem();
		if (hand == Items.AIR ? !cur.isEmpty() : !cur.is(hand))
			e.setItemSlot(EquipmentSlot.MAINHAND, hand == Items.AIR ? ItemStack.EMPTY : new ItemStack(hand));
	}

	/** Іти до точки; true — уже там. */
	private static boolean go(SettlerEntity e, Vec3 to, double speed, double near) {
		double dx = to.x - e.getX(), dz = to.z - e.getZ();
		if (dx * dx + dz * dz < near * near && Math.abs(to.y - e.getY()) < 2.5) {
			e.getNavigation().stop();
			return true;
		}
		if (e.getNavigation().isDone() || e.tickCount % 8 == 0)
			e.getNavigation().moveTo(to.x, to.y, to.z, speed);
		return false;
	}

	private static void look(SettlerEntity e, Vec3 p) {
		e.getLookControl().setLookAt(p.x, p.y + 1.0, p.z);
	}

	@Nullable
	private static OxEntity ox(ServerLevel l, @Nullable UUID u) {
		return u != null && l.getEntity(u) instanceof OxEntity o && o.isAlive() ? o : null;
	}

	private static void gates(ServerLevel l, Farm f, boolean open) {
		boolean changed = false;
		for (BlockPos c : f.gates()) {
			BlockPos p = ground(l, c);
			for (int k = 0; k < 3; k++, p = p.above()) {
				BlockState st = l.getBlockState(p);
				if (st.getBlock() instanceof FenceGateBlock) {
					if (st.getValue(FenceGateBlock.OPEN) != open) {
						l.setBlock(p, st.setValue(FenceGateBlock.OPEN, open), 10);
						changed = true;
					}
					break;
				}
			}
		}
		if (changed) {
			BlockPos m = f.gates().get(1);
			l.playSound(null, m.atY(ground(l, m).getY() + 1), open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, 0.8F, 0.9F);
		}
	}

	private static boolean gateBlocked(ServerLevel l, Farm f) {
		for (BlockPos c : f.gates()) {
			BlockPos g = ground(l, c);
			AABB a = new AABB(c.getX(), g.getY(), c.getZ(), c.getX() + 1, g.getY() + 3, c.getZ() + 1);
			if (!l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, a).isEmpty())
				return true;
		}
		return false;
	}

	private static Vec3 hitch(ServerLevel l, Farm f) {
		return f.at(l, -1.0, M + 4);
	}

	private static float hitchYaw(Farm f) {
		return f.lat().toYRot();
	}

	private static float yawOf(double dx, double dz) {
		return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
	}

	private static void step(ServerLevel l, Settlement s, Farm f, Job j, SettlerEntity e) {
		j.t++;
		Field fd = f.fields.get(j.field);
		FarmTeamEntity team = j.team != null && l.getEntity(j.team) instanceof FarmTeamEntity ft && ft.isAlive() ? ft : null;
		if (team != null)
			team.touch();
		if (j.team != null && team == null && j.phase >= PH_PLACE && j.phase <= PH_UNYOKE) {
			// упряжки нема (вивантажилась) — облишити
			end(l, s, f, j, e);
			return;
		}
		// говорить із гравцем — усе чекає
		if (e.travelPaused()) {
			e.getNavigation().stop();
			if (team != null)
				team.hold(true);
			return;
		}
		int h = Village.hour(l);
		boolean working = j.phase == PH_TRAVEL || j.phase == PH_WORK || j.phase == PH_SOW || j.phase == PH_REAP || j.phase == PH_BIND || j.phase == PH_GO;
		if (!j.aborting && working && l.isRaining()) {
			if (team != null)
				team.hold(true);
			e.getNavigation().stop();
			act(e, SettlerEntity.IDLE, Items.AIR);
			if (j.rainT++ == 0)
				e.say(pick(l, "Дощ... Перечекаймо, може, вщухне.", "От і дощ. Земля нап'ється, а нам — чекати.", "Тпру! Під дощем не робота."));
			if (j.rainT > 500)
				abort(l, s, f, j, e, "Ні, не вщухає. Додому.");
			return;
		}
		j.rainT = 0;
		if (!j.aborting && (h >= 18 || h < 6) && j.phase < PH_RETURN && j.phase != PH_PLUGBACK)
			abort(l, s, f, j, e, "Сонце сідає — на сьогодні годі.");
		switch (j.phase) {
			case PH_PLUG -> {
				// бере плуг із двору
				BlockPos pl = ground(l, f.plug()).above();
				Vec3 stand = f.at(l, -8, M - 1.2);
				if (!go(e, stand, 0.8, 0.8)) {
					act(e, SettlerEntity.IDLE, Items.AIR);
					if (j.t > 900)
						abort(l, s, f, j, e, null);
					return;
				}
				look(e, Vec3.atBottomCenterOf(pl));
				act(e, SettlerEntity.CHORES, Items.AIR);
				if (++j.sub2 == 30) {
					if (l.getBlockState(pl).is(DecorBlocks.PLUG)) {
						l.setBlock(pl, Blocks.AIR.defaultBlockState(), 3);
						l.playSound(null, pl, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.6F, 0.8F);
					}
					j.plugTaken = true;
					setPhase(j, PH_GATE);
				}
			}
			case PH_GATE -> {
				act(e, SettlerEntity.IDLE, Items.AIR);
				if (go(e, f.at(l, -1.6, M + 4), 0.8, 0.9)) {
					gates(l, f, true);
					setPhase(j, PH_FETCH);
				} else if (j.t > 900)
					abort(l, s, f, j, e, null);
			}
			case PH_FETCH -> {
				OxEntity a = ox(l, j.oxA), b = ox(l, j.oxB);
				if (a == null || b == null) {
					abort(l, s, f, j, e, "А де ж віл?..");
					return;
				}
				act(e, SettlerEntity.IDLE, Items.AIR);
				Vec3 mid = a.position().add(b.position()).scale(0.5);
				// воли стоять — хай підведуться й підійдуть до воріт
				if (j.t == 1) {
					a.farmCall(f.at(l, -5.0, M + 3.6), hitchYaw(f));
					b.farmCall(f.at(l, -5.0, M + 4.4), hitchYaw(f));
				}
				if (go(e, mid, 0.7, 2.0) || j.t > 300) {
					look(e, mid);
					e.say(pick(l, "Гей, сірі, ходімо!", "Ну, Сірко, Мурай — до ярма.", "Цоб-цабе, хлопці, робота чекає."));
					setPhase(j, PH_LEADOUT);
				}
			}
			case PH_LEADOUT -> {
				OxEntity a = ox(l, j.oxA), b = ox(l, j.oxB);
				if (a == null || b == null) {
					abort(l, s, f, j, e, null);
					return;
				}
				Vec3 front = f.at(l, 0.9, M + 4);
				boolean there = go(e, front, 0.5, 0.6);
				act(e, there ? SettlerEntity.IDLE : SettlerEntity.LEAD, Items.LEAD);
				Vec3 hp = hitch(l, f);
				float hy = hitchYaw(f);
				Vec3 side = Vec3.directionFromRotation(0, hy + 90);
				if (!there && e.distanceToSqr(hp) > 4) {
					// ідуть слідом за господарем, пліч-о-пліч
					Vec3 fwd = Vec3.directionFromRotation(0, e.getYRot());
					Vec3 sd = new Vec3(-fwd.z, 0, fwd.x);
					Vec3 base = e.position().subtract(fwd.scale(2.0));
					if (j.t % 10 == 1) {
						a.farmCall(base.add(sd.scale(0.7)), e.getYRot());
						b.farmCall(base.subtract(sd.scale(0.7)), e.getYRot());
					}
				} else {
					a.farmCall(hp.add(side.scale(FarmTeamEntity.OX_SIDE)), hy);
					b.farmCall(hp.subtract(side.scale(FarmTeamEntity.OX_SIDE)), hy);
				}
				if (there)
					look(e, hp);
				if (there && a.farmReady() && b.farmReady())
					setPhase(j, PH_YOKE);
				else if (j.t > 1400)
					abort(l, s, f, j, e, "Уперлися, бісові діти...");
			}
			case PH_YOKE -> {
				OxEntity a = ox(l, j.oxA), b = ox(l, j.oxB);
				if (a == null || b == null) {
					abort(l, s, f, j, e, null);
					return;
				}
				Vec3 hp = hitch(l, f);
				look(e, hp);
				act(e, SettlerEntity.YOKE, Items.AIR);
				if (j.t == 46)
					l.playSound(null, hp.x, hp.y, hp.z, SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.8F, 0.8F);
				if (j.t == 70)
					l.playSound(null, hp.x, hp.y, hp.z, SoundEvents.COW_AMBIENT, SoundSource.NEUTRAL, 0.6F, 0.6F);
				if (j.t > 84 && j.t % 12 == 0)
					l.playSound(null, hp.x, hp.y, hp.z, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.5F, 1.1F);
				if (j.t >= 112) {
					FarmTeamEntity t = FarmTeamEntity.hitch(l, a, b, j.kind == J_PLOUGH ? FarmTeamEntity.PLOUGH : FarmTeamEntity.WAGON, hitchYaw(f));
					if (t == null) {
						abort(l, s, f, j, e, null);
						return;
					}
					t.home = hp;
					t.homeYaw = hitchYaw(f);
					t.pen = f.penCenter(l);
					t.plugAt = j.kind == J_PLOUGH ? ground(l, f.plug()).above() : null;
					t.settlement = s.id;
					j.team = t.getUUID();
					j.oxA = j.oxB = null;
					t.hold(true);
					e.say(j.kind == J_PLOUGH ? pick(l, "Ну, з Богом. Цоб!", "Пішли, сірі!") : pick(l, "Гарба є — поїхали по снопи.", "Цабе! Рушаймо."));
					setPhase(j, PH_PLACE);
				}
			}
			case PH_PLACE -> {
				if (team == null)
					return;
				gates(l, f, false);
				Vec3 spot = j.kind == J_PLOUGH ? team.behind(FarmTeamEntity.PLOUGHMAN_BACK) : team.side(-1.7, 0.4);
				act(e, SettlerEntity.IDLE, Items.AIR);
				if (go(e, spot, 0.8, 0.9) || j.t > 300) {
					team.drive(travelOut(l, f, fd, j.kind), false, null, null, 0.125);
					setPhase(j, PH_TRAVEL);
				}
			}
			case PH_TRAVEL, PH_RETURN -> {
				if (team == null)
					return;
				Vec3 spot = j.kind == J_PLOUGH ? team.behind(FarmTeamEntity.PLOUGHMAN_BACK) : team.side(-1.7, 0.4);
				boolean near = e.distanceToSqr(spot) < 7;
				team.hold(!near);
				go(e, spot, 0.85, 0.5);
				act(e, j.kind == J_PLOUGH ? SettlerEntity.IDLE : SettlerEntity.IDLE, j.kind == J_PLOUGH ? Items.AIR : Items.STICK);
				look(e, team.position());
				if (team.arrived()) {
					if (j.phase == PH_RETURN) {
						setPhase(j, j.kind == J_CART && team.load() > 0 ? PH_UNLOAD : PH_UNYOKE);
						team.hold(true);
					} else if (j.kind == J_PLOUGH) {
						team.drive(ploughRoute(l, f, fd), true, f, fd, 0.085);
						setPhase(j, PH_WORK);
					} else {
						j.sub = 0;
						setPhase(j, PH_WORK);
					}
				}
			}
			case PH_WORK -> {
				if (team == null)
					return;
				if (j.kind == J_PLOUGH) {
					Vec3 spot = team.behind(FarmTeamEntity.PLOUGHMAN_BACK);
					boolean near = e.distanceToSqr(spot) < 6.5;
					team.hold(!near);
					go(e, spot, 0.75, 0.4);
					act(e, SettlerEntity.PLOUGH, Items.AIR);
					look(e, team.behind(1.2));
					if (j.t % 900 == 450 && l.random.nextInt(2) == 0)
						e.say(pick(l, "Цоб! Цоб, кажу!", "Цабе, цабе... Отак рівненько.", "Ех, земелька добра — жирна.", "Не спіши, сірий, борозна не втече."));
					if (team.arrived()) {
						simulate(l, f, fd, J_PLOUGH); // що плуг оминув — доорав
						f.jobsToday++;
						store(s, f, SettlementData.get(l));
						team.drive(travelBack(l, f, team), false, null, null, 0.125);
						setPhase(j, PH_RETURN);
					}
					return;
				}
				// гарба: від снопа до снопа
				if (j.sub >= fd.sheaves.size()) {
					team.drive(cartBack(l, f, fd), false, null, null, 0.11);
					fd.state = STUBBLE;
					fd.sheaves.clear();
					f.jobsToday++;
					store(s, f, SettlementData.get(l));
					setPhase(j, PH_RETURN);
					return;
				}
				int[] sh = fd.sheaves.get(j.sub);
				double at = sh[0] + 2.5;
				Vec3 stop = f.at(l, at, sh[1] + FarmTeamEntity.WAGON_BACK);
				if (j.sub2 == 0) {
					team.drive(List.of(stop), false, null, null, 0.1);
					team.hold(false);
					j.sub2 = 1;
				}
				Vec3 spot = f.at(l, sh[0] + 1.2, sh[1]);
				boolean there = go(e, spot, 0.8, 0.55);
				if (!there || !team.arrived()) {
					act(e, SettlerEntity.IDLE, Items.STICK);
					return;
				}
				BlockPos sp = ground(l, f.cell(sh[0], sh[1]));
				look(e, Vec3.atCenterOf(sp));
				act(e, SettlerEntity.LOAD, Items.AIR);
				j.sub2++;
				if (j.sub2 == 20) {
					BlockPos top = l.getBlockState(sp).is(DecorBlocks.STIH) ? sp : sp.above();
					if (l.getBlockState(top).is(DecorBlocks.STIH)) {
						l.setBlock(top, Blocks.AIR.defaultBlockState(), 3);
						l.playSound(null, top, SoundEvents.GRASS_BREAK, SoundSource.BLOCKS, 0.8F, 0.8F);
					}
				}
				if (j.sub2 == 40) {
					team.setLoad(team.load() + 1);
					l.playSound(null, team.getX(), team.getY(), team.getZ(), SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.8F, 0.7F);
				}
				if (j.sub2 >= 47) {
					j.sub++;
					j.sub2 = 0;
				}
			}
			case PH_UNLOAD -> {
				if (team == null)
					return;
				if (team.load() <= 0) {
					setPhase(j, PH_UNYOKE);
					return;
				}
				// знімає сніп із гарби — і несе на стіг у двір
				if (j.sub2 == 0) {
					Vec3 wag = team.side(-1.5, FarmTeamEntity.WAGON_BACK);
					if (go(e, wag, 0.8, 0.7) || j.t > 300) {
						j.sub2 = 1;
						j.t = 0;
					} else
						act(e, SettlerEntity.IDLE, Items.AIR);
					return;
				}
				if (j.sub2 < 47) {
					look(e, team.behind(FarmTeamEntity.WAGON_BACK));
					act(e, SettlerEntity.LOAD, Items.AIR);
					if (++j.sub2 == 30)
						team.setLoad(team.load() - 1);
					return;
				}
				if (f.barnStep != null && RuralFarm.count(RuralFarm.container(l, f.barnBin), DecorBlocks.STIH_ITEM) < 128) {
					act(e, SettlerEntity.GIVE, Items.HAY_BLOCK);
					if (go(e, Vec3.atBottomCenterOf(f.barnStep), .73, .75) && RuralFarm.depositSheaf(l, f)) {
						e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
						j.sub2 = 0;
						j.t = 0;
						return;
					}
					if (j.t < 260)
						return;
				}
				BlockPos spot = null;
				for (BlockPos hp : f.hay()) {
					BlockPos p = ground(l, hp).above();
					if (l.getBlockState(p).isAir()) {
						spot = p;
						break;
					}
				}
				if (spot == null) {
					j.sub2 = 0; // стіг повний — далі снопи «в клуню»
					return;
				}
				act(e, SettlerEntity.GIVE, Items.HAY_BLOCK);
				Vec3 st = Vec3.atBottomCenterOf(spot).add(Vec3.atLowerCornerOf(f.out.getNormal()).scale(-1.3));
				if (go(e, st, 0.7, 0.7) || j.t > 400) {
					l.setBlock(spot, net.mcreator.mythologyolenchik.decor.DecorUse.stih(spot).setValue(DecorBlockFacing(), f.out), 3);
					l.playSound(null, spot, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
					e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
					j.sub2 = 0;
					j.t = 0;
				}
			}
			case PH_UNYOKE -> {
				if (team == null)
					return;
				team.hold(true);
				Vec3 front = team.position().add(team.forward().scale(1.9));
				if (j.sub2 == 0) {
					act(e, SettlerEntity.IDLE, Items.AIR);
					if (go(e, front, 0.8, 0.6) || j.t > 400) {
						j.sub2 = 1;
						j.t = 0;
					}
					return;
				}
				look(e, team.position());
				act(e, SettlerEntity.YOKE, Items.AIR);
				if (j.t == 40)
					l.playSound(null, team.getX(), team.getY(), team.getZ(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.6F, 0.9F);
				if (j.t >= 100) {
					team.plugAt = null; // плуг господар сам віднесе на місце
					List<OxEntity> ox = team.unhitch(l);
					if (ox.size() == 2) {
						j.oxA = ox.get(0).getUUID();
						j.oxB = ox.get(1).getUUID();
						for (OxEntity o : ox)
							o.farmCall(o.position(), o.getYRot());
					}
					j.team = null;
					gates(l, f, true);
					setPhase(j, PH_LEADIN);
				}
			}
			case PH_LEADIN -> {
				OxEntity a = ox(l, j.oxA), b = ox(l, j.oxB);
				Vec3 pc = f.at(l, -6.5, M + 4);
				boolean there = go(e, pc, 0.5, 0.8);
				act(e, there ? SettlerEntity.IDLE : SettlerEntity.LEAD, there ? Items.AIR : Items.LEAD);
				if (j.t % 10 == 1) {
					Vec3 fwd = Vec3.directionFromRotation(0, e.getYRot());
					Vec3 sd = new Vec3(-fwd.z, 0, fwd.x);
					Vec3 base = e.position().subtract(fwd.scale(2.0));
					if (a != null)
						a.farmCall(base.add(sd.scale(0.7)), e.getYRot());
					if (b != null)
						b.farmCall(base.subtract(sd.scale(0.7)), e.getYRot());
				}
				boolean in = (a == null || f.inPen(a.position())) && (b == null || f.inPen(b.position()));
				if (there && in || j.t > 900) {
					if (a != null)
						a.farmCall(null, 0);
					if (b != null)
						b.farmCall(null, 0);
					j.oxA = j.oxB = null;
					e.say(pick(l, "Отак. Відпочивайте, роботяги.", "Ну, сірі, заслужили — і води, і сіна.", "Молодці, хлопці."));
					setPhase(j, PH_OUT);
				}
			}
			case PH_OUT -> {
				act(e, SettlerEntity.IDLE, Items.AIR);
				if (go(e, f.at(l, -1.5, M + 4), 0.8, 0.8) || j.t > 600) {
					if (!gateBlocked(l, f) || j.t > 800) {
						gates(l, f, false);
						if (j.plugTaken)
							setPhase(j, PH_PLUGBACK);
						else
							end(l, s, f, j, e);
					}
				}
			}
			case PH_PLUGBACK -> {
				BlockPos pl = ground(l, f.plug()).above();
				if (!go(e, f.at(l, -8, M - 1.2), 0.8, 0.8) && j.t < 900) {
					act(e, SettlerEntity.IDLE, Items.AIR);
					return;
				}
				look(e, Vec3.atBottomCenterOf(pl));
				act(e, SettlerEntity.CHORES, Items.AIR);
				if (++j.sub2 >= 30) {
					if (l.getBlockState(pl).isAir())
						l.setBlock(pl, DecorBlocks.PLUG.defaultBlockState().setValue(DecorBlockFacing(), f.out), 3);
					j.plugTaken = false;
					end(l, s, f, j, e);
				}
			}
			// ----------------------------------------------------------- без волів: сівба, жнива
			case PH_GO -> {
				if (j.route.isEmpty())
					j.route.addAll(walkRoute(l, f, fd, j.kind == J_SOW ? 3 : 3));
				act(e, SettlerEntity.IDLE, j.kind == J_SOW ? seed(fd.crop) : Items.IRON_HOE);
				if (go(e, j.route.get(0), 0.85, 0.8) || j.t > 1200) {
					j.sub = 0;
					setPhase(j, j.kind == J_SOW ? PH_SOW : PH_REAP);
				}
			}
			case PH_SOW -> {
				if (j.sub >= j.route.size()) {
					simulate(l, f, fd, J_SOW);
					f.jobsToday++;
					store(s, f, SettlementData.get(l));
					e.say(pick(l, "Засіяно. Тепер — на Божу волю.", "Ну, рости, зерно.", "От і все. Хай дощик поллє."));
					end(l, s, f, j, e);
					return;
				}
				act(e, SettlerEntity.FEED, seed(fd.crop));
				if (go(e, j.route.get(j.sub), 0.5, 0.6))
					j.sub++;
				if (j.t % 6 == 0)
					around(l, f, fd, e.position(), 1.7, g -> {
						if (l.random.nextInt(2) == 0)
							plant(l, g, fd.crop);
					});
			}
			case PH_REAP -> {
				if (j.sub >= j.route.size()) {
					j.sub = 0;
					sheafPlan(fd);
					setPhase(j, PH_BIND);
					return;
				}
				Vec3 p = j.route.get(j.sub);
				if (j.sub2 == 0) {
					act(e, SettlerEntity.IDLE, Items.IRON_HOE);
					if (go(e, p, 0.6, 0.5) || j.t > 200)
						j.sub2 = 1;
					return;
				}
				act(e, SettlerEntity.MOW, Items.IRON_HOE);
				if (++j.sub2 == 30) {
					Vec3 fwd = j.sub + 1 < j.route.size() ? j.route.get(j.sub + 1).subtract(p) : Vec3.directionFromRotation(0, e.getYRot());
					Vec3 c = p.add(fwd.normalize().scale(0.6));
					around(l, f, fd, c, 1.6, g -> {
						BlockPos up = g.above();
						if (l.getBlockState(up).getBlock() instanceof CropBlock) {
							l.setBlock(up, Blocks.AIR.defaultBlockState(), 2);
							if (l.random.nextInt(3) == 0)
								l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, Blocks.HAY_BLOCK.defaultBlockState()),
										up.getX() + 0.5, up.getY() + 0.3, up.getZ() + 0.5, 3, 0.2, 0.1, 0.2, 0.05);
						}
					});
					l.playSound(null, c.x, c.y, c.z, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.7F, 0.9F + l.random.nextFloat() * 0.2F);
				}
				if (j.sub2 >= 48) {
					j.sub++;
					j.sub2 = 0;
					j.t = 0;
				}
			}
			case PH_BIND -> {
				if (j.sub >= fd.sheaves.size()) {
					simulate(l, f, fd, J_REAP); // що лишилось нескошеним — докосив
					f.jobsToday++;
					store(s, f, SettlementData.get(l));
					e.say(pick(l, "Снопи стоять. Завтра звеземо.", "Ох, і вродило ж цього року!", "Спина болить, а душа радіє."));
					end(l, s, f, j, e);
					return;
				}
				int[] sh = fd.sheaves.get(j.sub);
				Vec3 spot = f.at(l, sh[0] + 1.1, sh[1]);
				if (j.sub2 == 0) {
					act(e, SettlerEntity.IDLE, Items.AIR);
					if (go(e, spot, 0.7, 0.55) || j.t > 300)
						j.sub2 = 1;
					return;
				}
				BlockPos g = ground(l, f.cell(sh[0], sh[1]));
				if (l.getBlockState(g).getBlock() instanceof CropBlock || l.getBlockState(g).is(DecorBlocks.STIH))
					g = g.below();
				look(e, Vec3.atCenterOf(g.above()));
				act(e, SettlerEntity.LOAD, Items.AIR);
				if (++j.sub2 == 34) {
					BlockPos up = g.above();
					if (l.getBlockState(up).getBlock() instanceof CropBlock)
						l.setBlock(up, Blocks.AIR.defaultBlockState(), 2);
					put(l, up, net.mcreator.mythologyolenchik.decor.DecorUse.stih(up).setValue(DecorBlockFacing(), f.out));
					l.playSound(null, up, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
				}
				if (j.sub2 >= 46) {
					j.sub++;
					j.sub2 = 0;
					j.t = 0;
				}
			}
			default -> end(l, s, f, j, e);
		}
	}

	private static void around(ServerLevel l, Farm f, Field fd, Vec3 c, double r, java.util.function.Consumer<BlockPos> fn) {
		double[] ab = f.local(c);
		for (int a = Mth.floor(ab[0] - r); a <= Mth.ceil(ab[0] + r); a++)
			for (int b = Mth.floor(ab[1] - r); b <= Mth.ceil(ab[1] + r); b++) {
				if (!fd.contains(a, b) || (a - ab[0]) * (a - ab[0]) + (b - ab[1]) * (b - ab[1]) > r * r)
					continue;
				BlockPos g = ground(l, f.cell(a, b));
				if (l.getBlockState(g).getBlock() instanceof CropBlock || l.getBlockState(g).is(DecorBlocks.STIH))
					g = g.below();
				fn.accept(g);
			}
	}

	/** Де ставити снопи (по середині поля, кожні чотири кроки). */
	private static void sheafPlan(Field fd) {
		fd.sheaves.clear();
		int as = (fd.a0 + fd.a1) / 2;
		for (int b = fd.b0 + 2; b <= fd.b1 - 1; b += 4)
			fd.sheaves.add(new int[] {as, b});
	}

	/** Проходи пішки: смуги по 3 клітинки, туди-назад. */
	private static List<Vec3> walkRoute(ServerLevel l, Farm f, Field fd, int band) {
		List<Vec3> out = new ArrayList<>();
		boolean up = true;
		for (double a = fd.a0 + 1; a <= fd.a1 + 0.5; a += band) {
			double aa = Math.min(a, fd.a1 - 0.5);
			if (up)
				for (int b = fd.b0; b <= fd.b1; b++)
					out.add(f.at(l, aa, b));
			else
				for (int b = fd.b1; b >= fd.b0; b--)
					out.add(f.at(l, aa, b));
			up = !up;
		}
		return out;
	}

	/** Від воріт — уздовж двору до розвороту перед полем. */
	private static List<Vec3> travelOut(ServerLevel l, Farm f, Field fd, int kind) {
		double bEntry = fd.b0 - 2.95;
		double a = kind == J_PLOUGH ? fd.a0 + 0.5 : (fd.a0 + fd.a1) / 2 + 2.5;
		List<Vec3> r = new ArrayList<>();
		r.add(f.at(l, -0.6, M + 4));
		r.add(f.at(l, -0.6, bEntry));
		r.add(f.at(l, a, bEntry));
		if (kind != J_PLOUGH)
			r.add(f.at(l, a, fd.b0 - 0.8));
		return r;
	}

	/** Борозни: туди — розворот — назад, плуг виходить за край поля, щоб доорати кінці. */
	private static List<Vec3> ploughRoute(ServerLevel l, Farm f, Field fd) {
		List<Vec3> r = new ArrayList<>();
		boolean up = true;
		double near = fd.b0 - 2.0, far = fd.b1 + 2.95;
		for (double a = fd.a0 + 0.5;; a += 2) {
			double aa = Math.min(a, fd.a1);
			boolean last = a + 2 > fd.a1 + 0.5;
			if (up) {
				r.add(f.at(l, aa, fd.b0 - 0.6));
				r.add(f.at(l, aa, far));
				if (!last) {
					r.add(f.at(l, aa + 0.4, far + 0.75));
					r.add(f.at(l, aa + 1.0, far + 1.05));
					r.add(f.at(l, aa + 1.6, far + 0.75));
				}
			} else {
				r.add(f.at(l, aa, far));
				r.add(f.at(l, aa, near));
				if (!last) {
					r.add(f.at(l, aa + 0.4, near - 0.75));
					r.add(f.at(l, aa + 1.0, near - 1.05));
					r.add(f.at(l, aa + 1.6, near - 0.75));
				}
			}
			up = !up;
			if (last)
				break;
		}
		return r;
	}

	/** З будь-якого кінця поля — поперек розвороту до стежки біля двору й до воріт. */
	private static List<Vec3> travelBack(ServerLevel l, Farm f, FarmTeamEntity t) {
		double[] ab = f.local(t.position());
		List<Vec3> r = new ArrayList<>();
		r.add(f.at(l, -0.6, ab[1]));
		r.add(f.at(l, -0.6, M + 4 + (ab[1] > M + 4 ? 1.5 : -1.5)));
		r.add(hitch(l, f));
		return r;
	}

	private static List<Vec3> cartBack(ServerLevel l, Farm f, Field fd) {
		double at = (fd.a0 + fd.a1) / 2 + 2.5, far = fd.b1 + 2.95;
		List<Vec3> r = new ArrayList<>();
		r.add(f.at(l, at, far));
		r.add(f.at(l, at - 1.0, far + 0.9));
		r.add(f.at(l, -0.6, far + 0.9));
		r.add(f.at(l, -0.6, M + 5.5));
		r.add(hitch(l, f));
		return r;
	}

	// ================================================================== переривання й кінець

	private static void abort(ServerLevel l, Settlement s, Farm f, Job j, SettlerEntity e, @Nullable String line) {
		if (j.aborting)
			return;
		j.aborting = true;
		if (line != null)
			e.say(line);
		FarmTeamEntity team = j.team != null && l.getEntity(j.team) instanceof FarmTeamEntity ft ? ft : null;
		if (team != null) {
			team.drive(travelBack(l, f, team), false, null, null, 0.125);
			setPhase(j, PH_RETURN);
			return;
		}
		// ще не запрягли — волів відпустити (самі вернуться в загін), ворота зачинити
		OxEntity a = ox(l, j.oxA), b = ox(l, j.oxB);
		if (a != null || b != null) {
			for (OxEntity o : new OxEntity[] {a, b})
				if (o != null) {
					o.farmCall(null, 0);
					o.sendTo(Vec3.atBottomCenterOf(f.penCenter(l)));
				}
			j.oxA = j.oxB = null;
			setPhase(j, PH_OUT);
			return;
		}
		if (j.phase == PH_GATE || j.phase == PH_FETCH) {
			setPhase(j, PH_OUT);
			return;
		}
		if (j.plugTaken) {
			setPhase(j, PH_PLUGBACK);
			return;
		}
		end(l, s, f, j, e);
	}

	private static void end(ServerLevel l, Settlement s, Farm f, Job j, @Nullable SettlerEntity e) {
		JOBS.remove(j.sid);
		BY_FARMER.remove(j.farmer);
		if (j.plugTaken) {
			BlockPos pl = ground(l, f.plug()).above();
			if (l.getBlockState(pl).isAir() && (j.team == null || !(l.getEntity(j.team) instanceof FarmTeamEntity)))
				l.setBlock(pl, DecorBlocks.PLUG.defaultBlockState().setValue(DecorBlockFacing(), f.out), 3);
		}
		for (OxEntity o : new OxEntity[] {ox(l, j.oxA), ox(l, j.oxB)})
			if (o != null)
				o.farmCall(null, 0);
		if (e != null) {
			e.getNavigation().stop();
			act(e, SettlerEntity.IDLE, Items.AIR);
			e.replanNow();
		}
	}

	/** Справу облишено без господаря (вивантажився): воли — вільні, упряжка за пів хвилини сама вернеться. */
	private static void drop(ServerLevel l, Job j) {
		Settlement s = SettlementData.get(l).byId(j.sid);
		Farm f = s == null ? null : farm(s);
		JOBS.remove(j.sid);
		BY_FARMER.remove(j.farmer);
		for (OxEntity o : new OxEntity[] {ox(l, j.oxA), ox(l, j.oxB)})
			if (o != null)
				o.farmCall(null, 0);
		if (f != null && j.plugTaken && j.team == null) {
			BlockPos pl = ground(l, f.plug()).above();
			if (l.getBlockState(pl).isAir())
				l.setBlock(pl, DecorBlocks.PLUG.defaultBlockState().setValue(DecorBlockFacing(), f.out), 3);
		}
	}

	// ================================================================== загін: ворота, втеча, поповнення

	private static void pen(ServerLevel l, Settlement s, Farm f, SettlementData data, @Nullable Job j) {
		if (!l.isLoaded(f.cell(-6, M + 4)))
			return;
		BlockPos pc = f.penCenter(l);
		List<OxEntity> all = l.getEntitiesOfClass(OxEntity.class, f.area().inflate(60, 0, 60), o -> o.isAlive() && o.pen() != null && o.pen().distSqr(pc) < 4);
		long day = Village.day(l);
		int h = Village.hour(l);
		if (j != null)
			return;
		boolean out = false;
		for (OxEntity o : all)
			if (o.farmAt == null && !f.inPen(o.position()))
				out = true;
		// рідко: ворота лишили недбало прочиненими — віл вибрався погуляти (ввечері сам вертається)
		if (!out && h == 8 && f.escapeDay != day && !l.isRaining() && all.size() >= 2) {
			f.escapeDay = day;
			store(s, f, data);
			if (l.random.nextInt(9) == 0) {
				OxEntity o = all.get(l.random.nextInt(all.size()));
				gates(l, f, true);
				double ang = l.random.nextDouble() * Math.PI - Math.PI / 2;
				Vec3 dir = Vec3.directionFromRotation(0, hitchYaw(f) + (float) Math.toDegrees(ang) * 0.6F);
				Vec3 hp = hitch(l, f);
				Vec3 to = hp.add(dir.scale(14 + l.random.nextInt(8)));
				o.sendTo(new Vec3(to.x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(to.x), Mth.floor(to.z)), to.z));
				Building hb = s.building(f.home);
				for (Resident r : s.residents)
					if (r.home == f.home && l.getEntity(r.uuid) instanceof SettlerEntity e && e.distanceToSqr(o) < 48 * 48) {
						e.say(pick(l, "Ой лишенько, віл із загороди вибрався! Хто ворота не причинив?!", "Та бодай тебе... Знов ворота незачинені — віл гуляє.",
								"Гей, гей! Куди ж ти, сірий? Ну, ввечері сам прийдеш."));
						e.gesture(SettlerEntity.G_SCRATCH);
						break;
					}
				return;
			}
		}
		// хтось за загородою (утік, сам вернувся з упряжкою) — ворота відчинені, доки не зайде; тоді зачинити
		if (out && (h >= 17 || h < 6 || f.escapeDay != day))
			gates(l, f, true);
		else if (!out && !gateBlocked(l, f))
			gates(l, f, false);
		// воли пропали (вовки, гравець) — громада за кілька днів купує нових, коли ніхто не бачить
		if (all.size() < 2 && day - f.restockDay >= 3 && !observed(l, f)) {
			f.restockDay = day;
			spawnOx(l, f, all.size());
			store(s, f, data);
		}
	}

	// ================================================================== налагодження

	static String debug(ServerLevel l, ServerPlayer p, String what) {
		SettlementData data = SettlementData.get(l);
		Settlement s = data.near(p.blockPosition(), 80);
		if (s == null)
			return "Поруч нема села.";
		if (!s.culture.ukrainian)
			return "Це не українське село.";
		Farm f = farm(s);
		switch (what) {
			case "zaraz" -> {
				return tryLayout(l, s, data, true);
			}
			case "info" -> {
				if (f == null || f.fields.isEmpty())
					return "Полів ще нема.";
				StringBuilder sb = new StringBuilder("Господарство " + s.name + ": ");
				for (int i = 0; i < f.fields.size(); i++) {
					Field fd = f.fields.get(i);
					sb.append("\n ").append(i + 1).append(") ").append(fd.width()).append("×").append(fd.b1 - fd.b0 + 1).append(" ").append(fd.crop).append(" — ").append(STATE[fd.state]);
				}
				Job j = JOBS.get(s.id);
				sb.append("\n Воли в загоні: ").append(oxen(l, f).size()).append(j != null ? "\n Справа: " + kindName(j.kind) + ", фаза " + j.phase : "");
				BlockPos pc = f.penCenter(l);
				sb.append("\n Загін: ").append(pc.getX()).append(" ").append(pc.getY()).append(" ").append(pc.getZ());
				return sb.toString();
			}
			case "vtecha" -> {
				if (f == null || f.fields.isEmpty())
					return "Полів ще нема.";
				f.escapeDay = -100;
				List<OxEntity> ox = oxen(l, f);
				if (ox.isEmpty())
					return "Волів нема.";
				gates(l, f, true);
				f.escapeDay = Village.day(l);
				Vec3 to = hitch(l, f).add(Vec3.directionFromRotation(0, hitchYaw(f)).scale(16));
				ox.get(0).sendTo(new Vec3(to.x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(to.x), Mth.floor(to.z)), to.z));
				return "Віл вибрався з загону.";
			}
			case "skasuvaty" -> {
				Job j = JOBS.get(s.id);
				if (j == null)
					return "Справи нема.";
				drop(l, j);
				return "Справу облишено.";
			}
			default -> {
				if (f == null || f.fields.isEmpty())
					return "Полів ще нема — /olenchik pole zaraz";
				if (JOBS.containsKey(s.id))
					return "Уже йде справа.";
				int k = switch (what) {
					case "oraty" -> J_PLOUGH;
					case "siyaty" -> J_SOW;
					case "zhnyva" -> J_REAP;
					case "viz" -> J_CART;
					default -> -1;
				};
				if (k < 0)
					return "zaraz|info|oraty|siyaty|zhnyva|viz|vtecha|skasuvaty";
				// підготувати поле до потрібної справи
				int need = switch (k) {
					case J_PLOUGH -> STUBBLE;
					case J_SOW -> PLOUGHED;
					case J_REAP -> RIPE;
					default -> CUT;
				};
				boolean has = false;
				for (Field fd : f.fields)
					has |= fd.state == need;
				if (!has) {
					Field fd = f.fields.get(0);
					if (k == J_REAP) {
						if (fd.state != SOWN)
							simulate(l, f, fd, J_SOW);
						fd.since = l.getGameTime() - GROW * 2;
						grow(l, f);
						grow(l, f);
						grow(l, f);
						fd.state = RIPE;
					} else if (k == J_CART) {
						simulate(l, f, fd, J_REAP);
					} else if (k == J_SOW) {
						simulate(l, f, fd, J_PLOUGH);
					} else {
						simulate(l, f, fd, J_REAP);
						simulate(l, f, fd, J_CART);
					}
				}
				store(s, f, data);
				return plan(l, s, f, data, true, k);
			}
		}
	}
}
