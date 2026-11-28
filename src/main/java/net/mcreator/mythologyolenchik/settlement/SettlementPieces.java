package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.util.RandomSource;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/** Частини селища: ділянка з будівлею (або майдан) і відрізок вулиці. */
public final class SettlementPieces {
	static boolean insidePlots(int[] plots, int x, int z) {
		for (int i = 0; i + 3 < plots.length; i += 4)
			if (x >= plots[i] && z >= plots[i + 1] && x <= plots[i + 2] && z <= plots[i + 3])
				return true;
		return false;
	}

	private SettlementPieces() {
	}

	/**
	 * Ділянка. phase 0 — лише вирівняти землю (усі ділянки роблять це раніше за будь-яку будівлю, щоб кільце
	 * вирівнювання однієї не зрізало стіни сусідньої), phase 1 — збудувати.
	 */
	public static class Plot extends StructurePiece {
		final BuildingType type;
		final Culture culture;
		final BlockPos origin;
		final Direction facing;
		final int w, d, h, pw, pd, phase, radius;
		final boolean garden, fenced;
		final long seed;
		/** Лише для майдану: перелік будівель селища — для дошки оголошень. */
		final ListTag buildings;
		/** Ділянка в місті: будується з міської (кам'яної) палітри. */
		boolean city;
		int[] occupied = new int[0];

		Plot(BuildingType type, Culture culture, BlockPos origin, Direction facing, int w, int d, int h, int pw, int pd, boolean garden, boolean fenced, long seed, int phase,
				int radius, ListTag buildings) {
			super(SettlementContent.plotPiece, 0, type == BuildingType.SQUARE ? box(origin, facing, pw, pd, Buildings.SQUARE_BERM) : box(origin, facing, pw, pd));
			this.type = type;
			this.culture = culture;
			this.origin = origin;
			this.facing = facing;
			this.w = w;
			this.d = d;
			this.h = h;
			this.pw = pw;
			this.pd = pd;
			this.garden = garden;
			this.fenced = fenced;
			this.seed = seed;
			this.phase = phase;
			this.radius = radius;
			this.buildings = buildings;
		}

		public Plot(CompoundTag t) {
			super(SettlementContent.plotPiece, t);
			type = BuildingType.byName(t.getString("T"));
			culture = Culture.byId(t.getString("C"));
			origin = BlockPos.of(t.getLong("O"));
			facing = Direction.from2DDataValue(t.getInt("F"));
			w = t.getInt("W");
			d = t.getInt("D");
			h = t.getInt("H");
			pw = t.getInt("PW");
			pd = t.getInt("PD");
			garden = t.getBoolean("G");
			fenced = t.getBoolean("Fn");
			seed = t.getLong("S");
			phase = t.getInt("Ph");
			radius = t.getInt("R");
			buildings = t.getList("Board", Tag.TAG_COMPOUND);
			city = t.getBoolean("City");
			occupied = t.getIntArray("Occupied");
		}

		static BoundingBox box(BlockPos origin, Direction facing, int pw, int pd) {
			return box(origin, facing, pw, pd, 3);
		}

		static BoundingBox box(BlockPos origin, Direction facing, int pw, int pd, int margin) {
			BlockPos a = Builder.toWorld(origin, facing, -margin, -32, -margin), b = Builder.toWorld(origin, facing, pw + margin - 1, 36, pd + margin - 1);
			return BoundingBox.fromCorners(a, b);
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag t) {
			t.putString("T", type.name());
			t.putString("C", culture.id);
			t.putLong("O", origin.asLong());
			t.putInt("F", facing.get2DDataValue());
			t.putInt("W", w);
			t.putInt("D", d);
			t.putInt("H", h);
			t.putInt("PW", pw);
			t.putInt("PD", pd);
			t.putBoolean("G", garden);
			t.putBoolean("Fn", fenced);
			t.putLong("S", seed);
			t.putInt("Ph", phase);
			t.putInt("R", radius);
			if (!buildings.isEmpty())
				t.put("Board", buildings);
			if (occupied.length > 0)
				t.putIntArray("Occupied", occupied);
			if (city)
				t.putBoolean("City", true);
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource unused, BoundingBox chunk, ChunkPos cp, BlockPos pivot) {
			// сад і цвинтар у місті лишаються зеленими, решта — з каменю
			boolean stone = city && type != BuildingType.PARK && type != BuildingType.CEMETERY;
			Culture.CITY.set(stone);
			try {
				build(level, chunk);
			} finally {
				Culture.CITY.set(false);
			}
		}

		private void build(WorldGenLevel level, BoundingBox chunk) {
			Builder b = new Builder(level, chunk, origin, facing);
			RandomSource r = RandomSource.create(seed);
			if (type == BuildingType.SQUARE) {
				int R = SettlementStructure.squareR(fenced);
				if (phase == 0)
					Buildings.squareTerrain(b, culture, R, fenced); // fenced у майдану — це місто
				else
					{
						Buildings.square(b, culture, R, fenced, buildings.size() >= 63, ignored -> {});
						StructureAtlas.apply(level, chunk, origin, facing, StructureAtlas.id(culture, type, fenced, w, d, h, pw, pd, garden, fenced), r);
						int boardZ = R - 4 - (fenced && R >= 12 && culture != Culture.TATAR ? 2 : 0);
						BlockPos board = b.world(R, 1, boardZ);
						if (chunk.isInside(board) && level.getBlockEntity(board) instanceof NoticeBoardBlockEntity entity)
							entity.setup(culture, seed, radius, buildings);
					}
			} else if (phase == 0) {
				Buildings.terraform(b, culture.palette(), pw, pd, type == BuildingType.MILL && w >= 13 && h == 7, city, occupied);
			} else {
				Buildings.plot(b, culture, type, w, d, h, pw, pd, garden, fenced, r);
				if (city && CityYards.applies(type))
					CityYards.close(b, culture, type, w, d, pw, pd);
				if (city && Culture.CITY.get())
					CityDecor.apply(b, culture, type, w, d, h, pw, pd, origin);
				StructureAtlas.apply(level, chunk, origin, facing, StructureAtlas.id(culture, type, city, w, d, h, pw, pd, garden, fenced), r);
			}
			b.finish();
		}
	}

	/** Відрізок вулиці (прямокутник у світових координатах): стежка по землі, місток над водою. */
	public static class Road extends StructurePiece {
		final int x0, z0, x1, z1, y;
		final int anchorX, anchorZ;
		final java.util.Map<Long,Integer> profile = new java.util.concurrent.ConcurrentHashMap<>();
		final Culture culture;
		/** Як далеко вбік від вулиці сягають укоси насипу чи виїмки. */
		static final int BATTER = 8;

		/** Міська вулиця: бруківка з бордюрами й жолобом, а не стежка. */
		boolean city;
		/** Усі вулиці міста (по 5: x0 z0 x1 z1 y) — щоб на перехрестях проїзд перебивав тротуар і бордюр сусідньої. */
		int[] all = new int[0];
		int[] occupied = new int[0];

		Road(Culture culture, int x0, int z0, int x1, int z1, int y, int anchorX, int anchorZ, boolean city, int[] all) {
			this(culture, x0, z0, x1, z1, y, anchorX, anchorZ);
			this.city = city;
			this.all = all;
		}

		static final int WALK = 0, KERB = 1, DRIVE = 2;

		/** Роль клітинки в одній вулиці-прямокутнику: {роль, ряд від краю, ширина тротуару, бік (+1 — проїзд у бік більших координат)}. */
		private static int[] role(int rx0, int rz0, int rx1, int rz1, int x, int z) {
			boolean ax = rx1 - rx0 >= rz1 - rz0;
			int lat = ax ? z : x, l0 = ax ? rz0 : rx0, l1 = ax ? rz1 : rx1;
			int wd = l1 - l0 + 1, sw = Buildings.sidewalk(wd), edge = Math.min(lat - l0, l1 - lat);
			return new int[] {edge < sw ? WALK : edge == sw && sw > 0 ? KERB : DRIVE, edge, sw, lat - l0 <= l1 - lat ? 1 : -1};
		}

		/**
		 * Роль з урахуванням усіх вулиць: проїзд будь-якої перебиває все; тротуар будь-якої перебиває бордюр (на розі бордюри
		 * сходяться кутом, а не тягнуться через тротуар сусідньої); біля гирла бічної вулиці бордюр розривається. {роль, бік, вісь X?}
		 */
		private int[] cell(int x, int z) {
			int[] own = role(x0, z0, x1, z1, x, z);
			int best = own[0], side = own[3];
			boolean ax = x1 - x0 >= z1 - z0, bax = ax;
			for (int i = 0; i + 4 < all.length; i += 5) {
				if (x < all[i] || x > all[i + 2] || z < all[i + 1] || z > all[i + 3] || all[i] == x0 && all[i + 1] == z0 && all[i + 2] == x1 && all[i + 3] == z1)
					continue;
				int[] r = role(all[i], all[i + 1], all[i + 2], all[i + 3], x, z);
				if (r[0] == DRIVE)
					return new int[] {DRIVE, 0, 0};
				if (r[0] == WALK)
					best = WALK;
			}
			if (best == KERB) // гирло вулиці, що впирається збоку: бордюр навпроти неї не перегороджує в'їзд
				for (Direction d : Direction.Plane.HORIZONTAL) {
					int nx = x + d.getStepX(), nz = z + d.getStepZ();
					for (int i = 0; i + 4 < all.length; i += 5) {
						if (nx < all[i] || nx > all[i + 2] || nz < all[i + 1] || nz > all[i + 3] || all[i] == x0 && all[i + 1] == z0 && all[i + 2] == x1 && all[i + 3] == z1)
							continue;
						if (x >= all[i] && x <= all[i + 2] && z >= all[i + 1] && z <= all[i + 3])
							continue;
						if (role(all[i], all[i + 1], all[i + 2], all[i + 3], nx, nz)[0] == DRIVE)
							return new int[] {DRIVE, 0, 0};
					}
				}
			return new int[] {best, side, bax ? 1 : 0};
		}

		Road(Culture culture, int x0, int z0, int x1, int z1, int y, int anchorX, int anchorZ) {
			super(SettlementContent.roadPiece, 0, new BoundingBox(Math.min(x0, x1) - BATTER, y - 32, Math.min(z0, z1) - BATTER, Math.max(x0, x1) + BATTER, y + 40, Math.max(z0, z1) + BATTER));
			this.culture = culture;
			this.x0 = Math.min(x0, x1);
			this.z0 = Math.min(z0, z1);
			this.x1 = Math.max(x0, x1);
			this.z1 = Math.max(z0, z1);
			this.y = y;
			this.anchorX = anchorX;
			this.anchorZ = anchorZ;
		}

		public Road(CompoundTag t) {
			super(SettlementContent.roadPiece, t);
			culture = Culture.byId(t.getString("C"));
			x0 = t.getInt("X0");
			z0 = t.getInt("Z0");
			x1 = t.getInt("X1");
			z1 = t.getInt("Z1");
			y = t.getInt("Y");
			anchorX = t.contains("AX") ? t.getInt("AX") : (x0+x1)/2;
			anchorZ = t.contains("AZ") ? t.getInt("AZ") : (z0+z1)/2;
			city = t.getBoolean("City");
			all = t.getIntArray("All");
			occupied = t.getIntArray("Occupied");
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag t) {
			t.putString("C", culture.id);
			t.putInt("X0", x0);
			t.putInt("Z0", z0);
			t.putInt("X1", x1);
			t.putInt("Z1", z1);
			t.putInt("Y", y);
			t.putInt("AX", anchorX);
			t.putInt("AZ", anchorZ);
			if (city)
				t.putBoolean("City", true);
			if (all.length > 0)
				t.putIntArray("All", all);
			if (occupied.length > 0)
				t.putIntArray("Occupied", occupied);
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource unused, BoundingBox chunk, ChunkPos cp, BlockPos pivot) {
			Culture.Palette p = culture.palette();
			BlockState plank = p.planks;
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			// дерева над вулицею й обабіч (до 3 блоків) — стовбур і крона разом; решту обрубків доприбирає Trees.tidy
			for (int x = Math.max(x0 - 3, chunk.minX()); x <= Math.min(x1 + 3, chunk.maxX()); x++)
				for (int z = Math.max(z0 - 3, chunk.minZ()); z <= Math.min(z1 + 3, chunk.maxZ()); z++) {
					int out = Math.max(Math.max(x0 - x, x - x1), Math.max(z0 - z, z - z1));
					int g = Builder.realGround(level, x, z);
					// обабіч вулиці — лише стовбури (їхню крону доприбере Trees.tidy); над вулицею — до висоти воза;
					// крони дерев, що ростуть поза вулицею, не стрижемо
					boolean trunk = false;
					for (int yy = g + 1; yy <= g + 3 && !trunk; yy++)
						trunk = level.getBlockState(m.set(x, yy, z)).is(net.minecraft.tags.BlockTags.LOGS);
					int topCut = trunk ? g + 34 : out <= 0 ? g + 4 : g + 3; // ТЗ II.3: крону над вулицею — лише до висоти воза
					for (int yy = g + 1; yy <= topCut; yy++) {
						BlockState s = level.getBlockState(m.set(x, yy, z));
						if (s.isAir() || !Builder.tree(s))
							continue;
						if (s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT)
								&& s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT))
							continue;
						level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			for (int x = Math.max(x0, chunk.minX()); x <= Math.min(x1, chunk.maxX()); x++)
				for (int z = Math.max(z0, chunk.minZ()); z <= Math.min(z1, chunk.maxZ()); z++) {
					int floor = Builder.realGround(level, x, z);
					int surf = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
					m.set(x, floor, z);
					// у мурах вулиця суцільна: через воду й яри — кам'яним насипом, без містків і обривів
					if (surf > floor && !level.getFluidState(m.setY(surf)).isEmpty() && !city) {
						// міст — через річку чи затоку до 24 блоків, коли за водою знову суходіл; настил — на рівні самої вулиці
						// (не нижче за воду), а не дошка над водою окремо від вулиці, що йде терасою вище; палі — до дна
						if (waterRun(gen, level, x, z) <= 40 && banked(gen, level, x, z)) {
							boolean alongX = x1 - x0 >= z1 - z0;
							int axis = alongX ? x : z, deck = Math.max(grade(level, gen, axis), surf + 1);
							boolean edge = alongX ? (z == z0 || z == z1) : (x == x0 || x == x1);
							level.setBlock(m.setY(deck), plank, 2);
							clearAbove(level, m, deck + 1, deck + 5);
							if (edge) {
								level.setBlock(m.setY(deck + 1), alongX
										? Blocks.SPRUCE_FENCE.defaultBlockState().setValue(net.minecraft.world.level.block.FenceBlock.EAST, true).setValue(net.minecraft.world.level.block.FenceBlock.WEST, true)
										: Blocks.SPRUCE_FENCE.defaultBlockState().setValue(net.minecraft.world.level.block.FenceBlock.NORTH, true).setValue(net.minecraft.world.level.block.FenceBlock.SOUTH, true), 2);
								if (Math.floorMod(axis, 4) == 0)
									for (int y = deck - 1; y > floor; y--)
										level.setBlock(m.setY(y), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
							} else
								for (int y = deck - 1; y > surf; y--)
									level.setBlock(m.setY(y), Blocks.AIR.defaultBlockState(), 2);
						}
						continue;
					}
					BlockState cur = level.getBlockState(m.setY(floor));
					if (!Builder.natural(cur))
						continue;
					if (city && surf > floor) // вода під міською вулицею — дно під насипом
						m.setY(floor);
					// Єдиний профіль від майдану; не залежить від порядку генерації сусідніх чанків.
					boolean alongX = x1 - x0 >= z1 - z0;
					int axis = alongX ? x : z;
					int lateral = alongX ? (z0 + z1) / 2 : (x0 + x1) / 2;
					int t = StreetGrade.height(axis, alongX?anchorX:anchorZ, y, StreetGrade.radius(city, SettlementStructure.SQUARE_R+2), sample -> {
						int sx=alongX?sample:lateral, sz=alongX?lateral:sample;
						long key=((long)sx<<32) ^ (sz&0xffffffffL);
						return profile.computeIfAbsent(key, ignored -> WgHeight.surface(gen, level, level.getLevel().getChunkSource().randomState(), sx, sz) - 1);
					});
					if (!city && t > floor + 4 && !beyond(level, gen, alongX ? x : z, t)) {
						// далі по вулиці землі на її рівні нема (обрив чи вода) — тут вулиця закінчується
						continue;
					}
					// біля майдану (до 24 блоків від його краю) вулиця сходить зі схилу земляним насипом з укосами, а не
					// дерев'яними сходами у вузькій ямі; настил на палях — лише через справжній яр далі від майдану
					boolean nearSquare = Math.abs(axis - (alongX ? anchorX : anchorZ)) <= SettlementStructure.squareR(city) + 24;
					if (!city && t > floor + (nearSquare ? 18 : 12)) {
						// справжній яр під вулицею (понад 12 блоків) — дерев'яний настил на палях із поруччям обабіч; мілкіше — земляний насип з укосами
						boolean edge = alongX ? (z == z0 || z == z1) : (x == x0 || x == x1);
						level.setBlock(m.setY(t), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
						clearAbove(level, m, t + 1, t + 5);
						if (edge) {
							level.setBlock(m.setY(t + 1), alongX
									? Blocks.SPRUCE_FENCE.defaultBlockState().setValue(net.minecraft.world.level.block.FenceBlock.EAST, true).setValue(net.minecraft.world.level.block.FenceBlock.WEST, true)
									: Blocks.SPRUCE_FENCE.defaultBlockState().setValue(net.minecraft.world.level.block.FenceBlock.NORTH, true).setValue(net.minecraft.world.level.block.FenceBlock.SOUTH, true), 2);
							if (Math.floorMod(axis, 4) == 0)
								for (int y = t - 1; y > floor; y--)
									level.setBlock(m.setY(y), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
						}
						continue;
					}
					if (t != floor) {
						if (t > floor)
							for (int y = floor; y < t; y++)
								level.setBlock(m.setY(y), city && y < t - 1 ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
						else
							for (int y = floor; y > t; y--)
								level.setBlock(m.setY(y), Blocks.AIR.defaultBlockState(), 2);
						floor = t;
						m.setY(floor);
						cur = level.getBlockState(m);
						if (cur.isAir())
							level.setBlock(m, Blocks.DIRT.defaultBlockState(), 2);
					}
					BlockState road;
					Direction kerb = null;
					if (city) {
						boolean alongX2 = x1 - x0 >= z1 - z0;
						int lat = alongX2 ? z : x, l0 = alongX2 ? z0 : x0, l1 = alongX2 ? z1 : x1;
						int wd = l1 - l0 + 1, sw = Buildings.sidewalk(wd), edge = Math.min(lat - l0, l1 - lat);
						int[] cl = cell(x, z);
						boolean plaza = Math.max(Math.abs(x - anchorX), Math.abs(z - anchorZ)) <= SettlementStructure.squareR(city) + 1;
						if (plaza || cl[0] == DRIVE)
							edge = Math.max(edge, sw + 1);
						else if (cl[0] == KERB)
							edge = sw;
						road = Buildings.cityPave(culture, x, z, Buildings.streetClass(wd), alongX2 ? x : z, edge, sw);
						kerb = !plaza && cl[0] == KERB ? (cl[2] == 1 ? (cl[1] > 0 ? Direction.SOUTH : Direction.NORTH) : (cl[1] > 0 ? Direction.EAST : Direction.WEST)) : null;
					} else
						road = Buildings.noise(x, z, 3) % 6 == 0 ? p.yard : p.path;
					level.setBlock(m, road, 2);
					if (road.is(Blocks.DIRT_PATH) || road.is(Blocks.GRAVEL) || road.is(Blocks.SAND)) {
						BlockState below = level.getBlockState(m.setY(floor - 1));
						if (below.isAir() || !below.getFluidState().isEmpty())
							level.setBlock(m, Blocks.DIRT.defaultBlockState(), 2);
					}
					clearAbove(level, m, floor + 1, floor + (city ? 28 : 5)); // місто рівне: на горбі вулиця йде прорізом
					if (city && culture != Culture.TATAR) {
						// сходинка вулиці (сусідній ряд на блок вищий): на нижньому ряду — плита на всю ширину, півкроку замість
						// уступу в повний блок; бордюр тут не ставимо — плита сама його продовжує
						boolean axS = x1 - x0 >= z1 - z0;
						int al = axS ? x : z;
						if (Math.max(grade(level, gen, al - 1), grade(level, gen, al + 1)) == floor + 1) {
							boolean smooth = road.is(Blocks.SMOOTH_STONE) || road.is(Blocks.POLISHED_ANDESITE);
							level.setBlock(m.setY(floor + 1), (smooth ? Blocks.SMOOTH_STONE_SLAB : road.is(Blocks.MOSSY_STONE_BRICKS) ? Blocks.MOSSY_STONE_BRICK_SLAB
									: Blocks.STONE_BRICK_SLAB).defaultBlockState(), 2);
							kerb = null;
						}
					}
					if (kerb != null && Math.floorMod(x * 7 + z * 13, 23) == 0) // решітка стоку замість каменя бордюру
						level.setBlock(m.setY(floor + 1), net.mcreator.mythologyolenchik.decor.CityDecorBlocks.GUTTER_GRATE.defaultBlockState(), 2);
					else if (kerb != null) // бордюр на ринві, смугою до тротуару
						level.setBlock(m.setY(floor + 1), net.mcreator.mythologyolenchik.decor.CityDecorBlocks.KERB.defaultBlockState().setValue(net.mcreator.mythologyolenchik.decor.DecorBlock.FACING, kerb), 2);
				}
			if (city && culture != Culture.TATAR) {
				carts(level, gen, chunk); // гірлянди ставить мур останнім проходом (Wall.bunting)
				lamps(level, gen, chunk);
			}
			batter(level, gen, chunk);
		}

		/**
		 * Гірлянди прапорців упоперек вулиці через кожні 16 блоків, на висоті другого поверху, від фасаду до фасаду. Окремим
		 * проходом, не з мощенням: мощення пропускає клітинки, вже вимощені іншою вулицею чи ділянкою, і гірлянда рвалась.
		 * Висота — з профілю вулиці (однакова на весь ряд). Дім, що будується потім, гірлянду над своїм тротуаром лишає.
		 */
		private void bunting(WorldGenLevel level, ChunkGenerator gen, BoundingBox chunk) {
			boolean ax = x1 - x0 >= z1 - z0;
			int lo = ax ? x0 : z0, hi = ax ? x1 : z1, a0 = ax ? z0 : x0, a1 = ax ? z1 : x1;
			if (a1 - a0 < 6)
				return;
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			BlockState st = net.mcreator.mythologyolenchik.decor.CityDecorBlocks.BUNTING.defaultBlockState()
					.setValue(net.mcreator.mythologyolenchik.decor.DecorBlock.FACING, ax ? Direction.EAST : Direction.NORTH);
			int cmin = ax ? chunk.minX() : chunk.minZ(), cmax = ax ? chunk.maxX() : chunk.maxZ();
			for (int al = Math.max(lo + 3, cmin); al <= Math.min(hi - 3, cmax); al++) {
				if (Math.floorMod(al, 16) != 8)
					continue;
				int ex0 = ax ? al : a0, ez0 = ax ? a0 : al, ex1 = ax ? al : a1, ez1 = ax ? a1 : al;
				if (!alone(ex0, ez0) || !alone(ex1, ez1)) // кінець ряду на перехресті — нема стіни, до якої чіпляти
					continue;
				int mx = (ex0 + ex1) / 2, mz = (ez0 + ez1) / 2;
				if (Math.max(Math.abs(mx - anchorX), Math.abs(mz - anchorZ)) <= SettlementStructure.squareR(city) + 2)
					continue;
				int y = grade(level, gen, al) + 7;
				for (int la = a0; la <= a1; la++) {
					int x = ax ? al : la, z = ax ? la : al;
					if (chunk.isInside(x, y, z) && level.getBlockState(m.set(x, y, z)).isAir())
						level.setBlock(m, st, 2);
				}
			}
		}

		/**
		 * Вуличні ліхтарі на стовпах: на тротуарі біля бордюру, кожні 12 блоків, по черзі то з одного, то з другого боку —
		 * щоб уночі не лишалось темних вулиць. Не на перехрестях, не на майдані, не там, де вже щось стоїть.
		 */
		private void lamps(WorldGenLevel level, ChunkGenerator gen, BoundingBox chunk) {
			boolean ax = x1 - x0 >= z1 - z0;
			int lo = ax ? x0 : z0, hi = ax ? x1 : z1, l0 = ax ? z0 : x0, l1 = ax ? z1 : x1, wd = l1 - l0 + 1, sw = Buildings.sidewalk(wd);
			if (sw < 2 || hi - lo < 10)
				return;
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			net.minecraft.world.level.block.Block[] lamp = {net.mcreator.mythologyolenchik.decor.CityDecorBlocks.LAMP_BASE, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.LAMP_POST,
					net.mcreator.mythologyolenchik.decor.CityDecorBlocks.LAMP_POST, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.LAMP_HEAD};
			int cmin = ax ? chunk.minX() : chunk.minZ(), cmax = ax ? chunk.maxX() : chunk.maxZ();
			for (int al = Math.max(lo + 2, cmin); al <= Math.min(hi - 2, cmax); al++) {
				if (Math.floorMod(al, 20) != 2)
					continue;
				int la = Math.floorDiv(al, 20) % 2 == 0 ? l0 + sw - 1 : l1 - sw + 1;
				int x = ax ? al : la, z = ax ? la : al;
				if (!chunk.isInside(x, chunk.minY(), z) || !alone(x, z) || Math.max(Math.abs(x - anchorX), Math.abs(z - anchorZ)) <= SettlementStructure.squareR(city) + 2)
					continue;
				int y = grade(level, gen, al);
				if (!level.getBlockState(m.set(x, y, z)).isSolidRender(level, m))
					continue;
				boolean free = true;
				for (int k = 1; k <= 4 && free; k++)
					free = level.getBlockState(m.set(x, y + k, z)).isAir();
				// не навпроти дверей: двері в фасаді за тротуаром (до sw+2 блоків убік), на крок уздовж — ліхтар не ставимо
				int toFacade = la == l0 + sw - 1 ? -1 : 1;
				for (int da = -1; da <= 1 && free; da++)
					for (int dl = 1; dl <= sw + 2 && free; dl++) {
						int fx = ax ? al + da : la + toFacade * dl, fz = ax ? la + toFacade * dl : al + da;
						free = !(level.getBlockState(m.set(fx, y + 1, fz)).getBlock() instanceof net.minecraft.world.level.block.DoorBlock);
					}
				if (!free)
					continue;
				for (int k = 1; k <= 4; k++)
					level.setBlock(m.set(x, y + k, z), lamp[k - 1].defaultBlockState(), 2);
			}
		}

		/** Чи клітинка лише цієї вулиці (не перехрестя). */
		private boolean alone(int x, int z) {
			for (int i = 0; i + 4 < all.length; i += 5)
				if (x >= all[i] && x <= all[i + 2] && z >= all[i + 1] && z <= all[i + 3]
						&& !(all[i] == x0 && all[i + 1] == z0 && all[i + 2] == x1 && all[i + 3] == z1))
					return false;
			return true;
		}

		/**
		 * Справжні ручні візки (HandCartEntity, з поклажею їжі в кузові) на широких тротуарах головних вулиць: стоять при
		 * бордюрі, ручками вздовж вулиці, — біля фасаду лишається прохід до дверей. Не між ліхтарями, не на перехресті, не на
		 * майдані. Колись тут стояли вози з блоків (колесо, плита, голоблі) — прибрано: справжні вози в місті вже є.
		 */
		private void carts(WorldGenLevel level, ChunkGenerator gen, BoundingBox chunk) {
			boolean ax = x1 - x0 >= z1 - z0;
			int lo = ax ? x0 : z0, hi = ax ? x1 : z1, l0 = ax ? z0 : x0, l1 = ax ? z1 : x1, wd = l1 - l0 + 1, sw = Buildings.sidewalk(wd);
			if (sw < 3 || hi - lo < 20)
				return;
			int n = (hi - lo) / 26 + 1;
			for (int k = 0; k < n; k++) {
				int h = Buildings.noise(x0 + k * 7, z0 - k * 13, 9103 + k) & 0x7fffffff;
				int along = lo + 6 + Math.floorMod(h, Math.max(1, hi - lo - 12));
				int m12 = Math.floorMod(along, 12);
				if (m12 < 5 || m12 > 10) // ліхтарі стоять на тому ж ряду (al % 12 == 2) — візок між ними
					along += 7 - m12;
				if (along < lo + 4 || along > hi - 4)
					continue;
				boolean near = (h / 7 & 1) == 0;
				// межа двох рядів тротуару при бордюрі: візок (1.4 завширшки) не лізе на бордюр і не впирається в фасад
				double lat = near ? l0 + sw - 1.0 : l1 - sw + 2.0;
				int cell = near ? l0 + sw - 2 : l1 - sw + 2;
				boolean ok = true;
				for (int r = -2; r <= 2 && ok; r++) {
					int a = along + r;
					for (int c = cell; c <= cell + 1 && ok; c++) {
						int wx = ax ? a : c, wz = ax ? c : a;
						ok = alone(wx, wz) && Math.max(Math.abs(wx - anchorX), Math.abs(wz - anchorZ)) > SettlementStructure.squareR(city) + 3;
					}
				}
				if (!ok)
					continue;
				int y = grade(level, gen, along) + 1;
				double wx = ax ? along + 0.5 : lat, wz = ax ? lat : along + 0.5;
				if (!chunk.isInside((int) Math.floor(wx), y, (int) Math.floor(wz)))
					continue;
				float yaw = ax ? ((h / 11 & 1) == 0 ? 90F : -90F) : ((h / 11 & 1) == 0 ? 0F : 180F);
				HandCartEntity.park(level, wx, y, wz, yaw, h);
			}
		}

		private static void put(WorldGenLevel level, BoundingBox chunk, boolean ax, int along, int lat, int y, BlockState st) {
			int x = ax ? along : lat, z = ax ? lat : along;
			if (chunk.isInside(x, y, z) && level.getBlockState(new BlockPos(x, y, z)).isAir())
				level.setBlock(new BlockPos(x, y, z), st, 2);
		}

		/** Висота вулиці в точці осі (той самий профіль від майдану). */
		private int grade(WorldGenLevel level, ChunkGenerator gen, int axis) {
			boolean alongX = x1 - x0 >= z1 - z0;
			int lateral = alongX ? (z0 + z1) / 2 : (x0 + x1) / 2;
			return StreetGrade.height(axis, alongX ? anchorX : anchorZ, y, StreetGrade.radius(city, SettlementStructure.SQUARE_R + 2), sample -> {
				int sx = alongX ? sample : lateral, sz = alongX ? lateral : sample;
				long key = ((long) sx << 32) ^ (sz & 0xffffffffL);
				return profile.computeIfAbsent(key, ignored -> WgHeight.surface(gen, level, level.getLevel().getChunkSource().randomState(), sx, sz) - 1);
			});
		}

		/**
		 * Укоси обабіч вулиці (до BATTER блоків): виїмка й насип не лишають прямовисних земляних стін — земля сходить до вулиці
		 * блок на блок і вкривається травою, як природний схил. Будови, огорожі, стежки й вода не чіпаються.
		 */
		private boolean cityStreetAt(int x, int z) {
			for (int i = 0; i + 4 < all.length; i += 5)
				if (x >= all[i] && x <= all[i + 2] && z >= all[i + 1] && z <= all[i + 3])
					return true;
			return false;
		}

		private void batter(WorldGenLevel level, ChunkGenerator gen, BoundingBox chunk) {
			boolean alongX = x1 - x0 >= z1 - z0;
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			java.util.Map<Integer, Boolean> ends = new java.util.HashMap<>();
			for (int x = Math.max(x0 - BATTER, chunk.minX()); x <= Math.min(x1 + BATTER, chunk.maxX()); x++)
				for (int z = Math.max(z0 - BATTER, chunk.minZ()); z <= Math.min(z1 + BATTER, chunk.maxZ()); z++) {
					int along = alongX ? x : z, lo = alongX ? x0 : z0, hi = alongX ? x1 : z1;
					if (along < lo || along > hi)
						continue;
					int lat = alongX ? z : x, l0 = alongX ? z0 : x0, l1 = alongX ? z1 : x1;
					int k = lat < l0 ? l0 - lat : lat - l1;
					if (k <= 0 || insidePlots(occupied, x, z) || city && cityStreetAt(x, z))
						continue;
					int t = grade(level, gen, along);
					int g = Builder.realGround(level, x, z);
					BlockState top = level.getBlockState(m.set(x, g, z));
					if (!Builder.natural(top) || top.is(Blocks.DIRT_PATH) || top.is(Blocks.GRAVEL) || !level.getFluidState(m.setY(g + 1)).isEmpty()
							|| !top.getFluidState().isEmpty())
						continue;
					if (g > t + k) {
						// зрізати схил до t+k
						for (int yy = g; yy > t + k; yy--) {
							BlockState s = level.getBlockState(m.setY(yy));
							if (Builder.natural(s) && s.getFluidState().isEmpty())
								level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
						}
						BlockState s = level.getBlockState(m.setY(t + k));
						if (s.is(Blocks.DIRT) || s.is(Blocks.STONE) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.GRANITE) || s.is(Blocks.DIORITE) || s.is(Blocks.ANDESITE))
							level.setBlock(m, city ? Buildings.street(culture, x, z, false, false) : Blocks.GRASS_BLOCK.defaultBlockState(), 2);
						clearAbove(level, m, t + k + 1, t + k + 4);
					} else if (g < t - k) {
						// насип — лише там, де вулиця справді йде (не над обривом наприкінці вулиці)
						if (t - g > 4 && !ends.computeIfAbsent(along, al -> beyond(level, gen, al, t)))
							continue;
						// досипати схил насипу до t-k
						for (int yy = g + 1; yy <= t - k; yy++) {
							BlockState s = level.getBlockState(m.setY(yy));
							if (s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty())
								level.setBlock(m, yy == t - k ? (city ? Buildings.street(culture, x, z, false, false) : Blocks.GRASS_BLOCK.defaultBlockState())
										: city ? (Buildings.noise(x, z + yy * 31, 4411) % 6 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState() // підпірна стінка, не земляний вал
												: Blocks.DIRT.defaultBlockState(), 2);
						}
						if (top.is(Blocks.GRASS_BLOCK))
							level.setBlock(m.setY(g), Blocks.DIRT.defaultBlockState(), 2);
					}
				}
		}

		/** Скільки води підряд уздовж вулиці через (x, z) (з генератора, тож бачить і сусідні чанки); рахуємо до 9. */
		/** Чи по обидва боки води (уздовж вулиці, у її межах, до 6 блоків) — суходіл: тоді це брід-місток, а не пірс. */
		private boolean banked(ChunkGenerator gen, WorldGenLevel level, int x, int z) {
			boolean alongX = x1 - x0 >= z1 - z0;
			int lo = alongX ? x0 : z0, hi = alongX ? x1 : z1, at = alongX ? x : z;
			net.minecraft.world.level.levelgen.RandomState rs = level.getLevel().getChunkSource().randomState();
			for (int dir = -1; dir <= 1; dir += 2) {
				boolean dry = false;
				for (int k = 1; k <= 41 && !dry; k++) {
					int a = at + dir * k;
					if (a < lo || a > hi)
						break;
					int xx = alongX ? a : x, zz = alongX ? z : a;
					dry = WgHeight.surface(gen, level, rs, xx, zz) <= WgHeight.floor(gen, level, rs, xx, zz);
				}
				if (!dry)
					return false;
			}
			return true;
		}

		/**
		 * Чи далі від майдану (до 16 блоків, у межах вулиці) земля знову підходить до рівня вулиці — тоді западину засипаємо чи
		 * перекриваємо; якщо ні (кінець вулиці над урвищем чи над водою), вулиця тут закінчується.
		 */
		private boolean beyond(WorldGenLevel level, ChunkGenerator gen, int along, int t) {
			boolean alongX = x1 - x0 >= z1 - z0;
			int lo = alongX ? x0 : z0, hi = alongX ? x1 : z1, anchor = alongX ? anchorX : anchorZ;
			int dir = along >= anchor ? 1 : -1, lateral = alongX ? (z0 + z1) / 2 : (x0 + x1) / 2;
			net.minecraft.world.level.levelgen.RandomState rs = level.getLevel().getChunkSource().randomState();
			for (int k = 1; k <= 16; k++) {
				int a = along + dir * k;
				if (a < lo || a > hi)
					return false;
				int xx = alongX ? a : lateral, zz = alongX ? lateral : a;
				int fl = WgHeight.floor(gen, level, rs, xx, zz) - 1;
				int sf = WgHeight.surface(gen, level, rs, xx, zz) - 1;
				if (sf > fl)
					continue;
				if (grade(level, gen, a) - fl <= 2)
					return true;
			}
			return false;
		}

		private int waterRun(ChunkGenerator gen, WorldGenLevel level, int x, int z) {
			boolean alongX = x1 - x0 >= z1 - z0;
			net.minecraft.world.level.levelgen.RandomState rs = level.getLevel().getChunkSource().randomState();
			// повна ширина води вздовж вулиці (ТЗ II.7): кожна клітинка русла має бачити ту саму ширину, інакше місток
			// будувався лише біля берегів, а посередині обривався. Ширша за 40 — не перекриваємо зовсім (однаково всюди).
			int n = 1;
			for (int dir = -1; dir <= 1; dir += 2) {
				int k = 1;
				for (; k <= 40; k++) {
					int xx = alongX ? x + dir * k : x, zz = alongX ? z : z + dir * k;
					int fl = WgHeight.floor(gen, level, rs, xx, zz), sf = WgHeight.surface(gen, level, rs, xx, zz);
					if (sf <= fl)
						break;
					n++;
				}
				if (k > 40)
					return 999;
			}
			return n;
		}

		private static void clearAbove(WorldGenLevel level, BlockPos.MutableBlockPos m, int from, int to) {
			for (int y = from; y <= to; y++) {
				BlockState s = level.getBlockState(m.setY(y));
				if (!s.isAir() && Builder.natural(s) && s.getFluidState().isEmpty())
					level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
			}
		}
	}

	/**
	 * Міський мур: іде за обрисом кварталів (CityWall) — уступами довкола вулиць, з вежами на кутах і обабіч чотирьох брам.
	 * Висоту землі бере з генератора (згладжено довкола), тож сусідні чанки збігаються. Старі квадратні мури — той самий обрис.
	 */
	public static class Wall extends StructurePiece {
		final Culture culture;
		final int cx, cz, cy, wall;
		final int[] gates, rects;
		/** Прямокутники ділянок (x0, z0, x1, z1): усе інше в мурах — вимощується, дерева й кущі вирубуються. */
		int[] plots = new int[0];

		/** Висота двору кожної ділянки з plots (та сама черга) і вулиці {x0, z0, x1, z1, y}: з них — рівень землі між ними. */
		int[] plotY = new int[0], streets = new int[0];
		/** Пізній прохід (окремий шматок, після домів): лише гірлянди через вулиці. */
		boolean late;

		Wall late() {
			Wall w = new Wall(culture, cx, cz, cy, wall, gates, rects, plots, plotY, streets);
			w.late = true;
			return w;
		}

		Wall(Culture culture, int cx, int cz, int cy, int wall, int[] gates, int[] rects, int[] plots) {
			this(culture, cx, cz, cy, wall, gates, rects);
			this.plots = plots;
		}

		Wall(Culture culture, int cx, int cz, int cy, int wall, int[] gates, int[] rects, int[] plots, int[] plotY, int[] streets) {
			this(culture, cx, cz, cy, wall, gates, rects, plots);
			this.plotY = plotY;
			this.streets = streets;
		}

		Wall(Culture culture, int cx, int cz, int cy, int wall, int[] gates, int[] rects) {
			super(SettlementContent.wallPiece, 0, box(cx, cz, cy, rects));
			this.culture = culture;
			this.cx = cx;
			this.cz = cz;
			this.cy = cy;
			this.wall = wall;
			this.gates = gates;
			this.rects = rects;
		}

		/** Наскільки за мур сягає з'їзд від брами (до рельєфу, назустріч дорозі з сіл). */
		static final int APPROACH = 40;

		private static BoundingBox box(int cx, int cz, int cy, int[] r) {
			CityWall w = CityWall.of(cx, cz, r);
			return new BoundingBox(w.x0 - APPROACH, cy - 48, w.z0 - APPROACH, w.x0 + w.sx - 1 + APPROACH, cy + 60, w.z0 + w.sz - 1 + APPROACH);
		}

		private final java.util.Map<Integer, int[]> ramps = new java.util.concurrent.ConcurrentHashMap<>();

		/** Земля (верхній твердий блок) на осі з'їзду s на відстані dist від центру, згладжена по 5 точках. */
		private int axisGround(ChunkGenerator gen, WorldGenLevel level, net.minecraft.world.level.levelgen.RandomState rs, CityWall w, int s, int dist) {
			int sum = 0;
			for (int k = -2; k <= 2; k++) {
				int[] p = w.at(s, dist + k, 0);
				sum += Math.max(WgHeight.floor(gen, level, rs, p[0], p[1]) - 1, gen.getSeaLevel() - 1);
			}
			return Math.round(sum / 5f);
		}

		/**
		 * Висота з'їзду від брами s на k-му блоці за зовнішнім лицем муру: спершу врівень із брамою, далі сходить до землі
		 * не крутіше за блок на два кроки. Integer.MIN_VALUE — з'їзд уже скінчився (земля врівень).
		 */
		private int ramp(ChunkGenerator gen, WorldGenLevel level, net.minecraft.world.level.levelgen.RandomState rs, CityWall w, int s, int k) {
			return ramps.computeIfAbsent(s, key -> {
				int gg = gates.length > s ? gates[s] : cy, outer = w.gate[s] + 1, flat = 0;
				int[] out = new int[APPROACH + 1];
				java.util.Arrays.fill(out, Integer.MIN_VALUE);
				out[0] = gg;
				for (int i = 1; i <= APPROACH && flat < 3; i++) {
					int t = axisGround(gen, level, rs, w, s, outer + i), lim = Math.max(0, (i - 2) / 2);
					int y = Math.max(gg - lim, Math.min(gg + lim, t));
					out[i] = y;
					flat = y == t && i > 2 ? flat + 1 : 0;
				}
				return out;
			})[k];
		}

		/**
		 * З'їзд від брами: брукована дорога на 5 блоків завширшки (як проріз брами) від лиця муру назовні — крізь пагорб
		 * прорізом з укосами або над низиною насипом, — доки не зійде до землі, де її підхоплює дорога з сіл.
		 */
		private void approach(WorldGenLevel level, ChunkGenerator gen, net.minecraft.world.level.levelgen.RandomState rs, CityWall w, BoundingBox chunk, BlockPos.MutableBlockPos m) {
			for (int s = 0; s < 4; s++) {
				int outer = w.gate[s] + 1;
				for (int x = chunk.minX(); x <= chunk.maxX(); x++)
					for (int z = chunk.minZ(); z <= chunk.maxZ(); z++) {
						int along = CityWall.sx(s) * (x - cx) + CityWall.sz(s) * (z - cz), lat = s <= 1 ? z - cz : x - cx;
						int k = along - outer, al = Math.abs(lat);
						if (k < 1 || k > APPROACH || al > 10 || w.depthAt(x, z) > 0)
							continue;
						int y = ramp(gen, level, rs, w, s, k);
						if (y == Integer.MIN_VALUE)
							continue;
						int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
						if (al <= 2) {
							// полотно: під ним — насип до землі, над ним — чисто
							for (int yy = y - 1; yy > y - 40 && yy > level.getMinBuildHeight(); yy--) {
								BlockState b = level.getBlockState(m.set(x, yy, z));
								if (!b.isAir() && !b.canBeReplaced() && b.getFluidState().isEmpty() && !Builder.tree(b))
									break;
								level.setBlock(m, yy >= y - 2 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
							}
							level.setBlock(m.set(x, y, z), al == 2 ? Blocks.STONE_BRICKS.defaultBlockState() : Buildings.street(culture, x, z, false, false), 2);
							for (int yy = y + 1; yy <= Math.max(top, y) + 12; yy++)
								if (!level.getBlockState(m.set(x, yy, z)).isAir())
									level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
							continue;
						}
						// укоси: земля обабіч — не вище й не нижче за полотно більше, ніж на (відстань від краю)
						int d = al - 2, hi = y + d, lo = y - d;
						if (top > hi) {
							for (int yy = hi + 1; yy <= top + 12; yy++) {
								BlockState b = level.getBlockState(m.set(x, yy, z));
								if (!b.isAir() && (Builder.natural(b) || Builder.tree(b) || b.canBeReplaced()))
									level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
							}
							if (!level.getBlockState(m.set(x, hi, z)).isAir())
								level.setBlock(m, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
						} else if (top < lo) {
							for (int yy = top + 1; yy <= lo; yy++)
								level.setBlock(m.set(x, yy, z), yy == lo ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
						}
					}
			}
		}

		public Wall(CompoundTag t) {
			super(SettlementContent.wallPiece, t);
			culture = Culture.byId(t.getString("C"));
			cx = t.getInt("CX");
			cz = t.getInt("CZ");
			cy = t.getInt("CY");
			wall = t.getInt("W");
			gates = t.getIntArray("G");
			int[] r = t.getIntArray("R");
			rects = r.length >= 4 ? r : CityWall.square(cx, cz, wall);
			plots = t.getIntArray("P");
			plotY = t.getIntArray("PY");
			streets = t.getIntArray("ST");
			late = t.getBoolean("Late");
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag t) {
			t.putString("C", culture.id);
			t.putInt("CX", cx);
			t.putInt("CZ", cz);
			t.putInt("CY", cy);
			t.putInt("W", wall);
			t.putIntArray("G", gates);
			t.putIntArray("R", rects);
			if (plots.length > 0)
				t.putIntArray("P", plots);
			if (plotY.length > 0) {
				t.putIntArray("PY", plotY);
				t.putIntArray("ST", streets);
			}
			if (late)
				t.putBoolean("Late", true);
		}

		private final java.util.Map<Long, Integer> grades = new java.util.concurrent.ConcurrentHashMap<>();

		private static int rectDist(int[] r, int i, int x, int z) {
			return Math.max(Math.max(Math.max(r[i] - x, x - r[i + 2]), 0), Math.max(Math.max(r[i + 1] - z, z - r[i + 3]), 0));
		}

		/** Висота вулиці k у найближчій до (x, z) точці її осі — той самий профіль, що й у Road. */
		private int streetGrade(WorldGenLevel level, ChunkGenerator gen, int k, int x, int z) {
			int i = k * 5, x0 = streets[i], z0 = streets[i + 1], x1 = streets[i + 2], z1 = streets[i + 3], y = streets[i + 4];
			boolean alongX = x1 - x0 >= z1 - z0;
			int axis = alongX ? Math.max(x0, Math.min(x1, x)) : Math.max(z0, Math.min(z1, z));
			return grades.computeIfAbsent((long) k << 32 | axis & 0xffffffffL, key -> {
				int lateral = alongX ? (z0 + z1) / 2 : (x0 + x1) / 2;
				net.minecraft.world.level.levelgen.RandomState rs = level.getLevel().getChunkSource().randomState();
				return StreetGrade.height(axis, alongX ? cx : cz, y, StreetGrade.CITY_FLAT,
						a -> WgHeight.surface(gen, level, rs, alongX ? a : lateral, alongX ? lateral : a) - 1);
			});
		}

		/** Найменша відстань від (x, z) до ділянки чи вулиці (0 — на ній самій). */
		private int nearest(int x, int z) {
			int best = Integer.MAX_VALUE;
			for (int i = 0; i + 3 < plots.length; i += 4)
				best = Math.min(best, rectDist(plots, i, x, z));
			for (int i = 0; i + 4 < streets.length; i += 5)
				best = Math.min(best, rectDist(streets, i, x, z));
			return best;
		}

		/**
		 * Рівень землі між ділянками, вулицями й муром: зважено за відстанню до найближчих дворів і вулиць (до reach блоків),
		 * тож між домами різної висоти — пологий перехід, а не яма чи урвище. MIN_VALUE — поруч нічого.
		 */
		private int target(WorldGenLevel level, ChunkGenerator gen, int x, int z, int reach) {
			int best = nearest(x, z);
			if (best > reach)
				return Integer.MIN_VALUE;
			double sw = 0, sy = 0;
			for (int i = 0, k = 0; i + 3 < plots.length && k < plotY.length; i += 4, k++) {
				int dd = rectDist(plots, i, x, z);
				if (dd <= best + 4) {
					double wgt = 1.0 / ((dd + 1) * (dd + 1));
					sw += wgt;
					sy += wgt * plotY[k];
				}
			}
			for (int i = 0, k = 0; i + 4 < streets.length; i += 5, k++) {
				int dd = rectDist(streets, i, x, z);
				if (dd <= best + 4) {
					double wgt = 1.0 / ((dd + 1) * (dd + 1));
					sw += wgt;
					sy += wgt * streetGrade(level, gen, k, x, z);
				}
			}
			return sw == 0 ? Integer.MIN_VALUE : (int) Math.round(sy / sw);
		}

		/** Ставок у мурах: вода з генератора, далеко (понад 3 блоки) від дворів і вулиць, — лишається водою з кам'яним берегом. */
		private boolean pond(WorldGenLevel level, ChunkGenerator gen, net.minecraft.world.level.levelgen.RandomState rs, CityWall w, int x, int z) {
			if (true) // 2026-11-22: ставки в мурах — «провалля з водою» посеред міста; рівняємо й мостимо все
				return false;
			if (w.depthAt(x, z) <= 3 || nearest(x, z) <= 3)
				return false;
			return WgHeight.surface(gen, level, rs, x, z) > WgHeight.floor(gen, level, rs, x, z);
		}

		/** Земля між домами: на рівень t (засипати ями, печери й мілку воду, зрізати горби), зверху — бруківка. */
		private void level(WorldGenLevel level, ChunkGenerator gen, net.minecraft.world.level.levelgen.RandomState rs, CityWall w, BlockPos.MutableBlockPos m, int x, int z, int t) {
			for (int y = t - 1; y > t - 48 && y > level.getMinBuildHeight(); y--) {
				BlockState s = level.getBlockState(m.set(x, y, z));
				if (!s.isAir() && !s.canBeReplaced() && s.getFluidState().isEmpty() && !Builder.tree(s))
					break;
				level.setBlock(m, Blocks.STONE.defaultBlockState(), 2); // під бруком — камінь: земля визирала з-під уступів
			}
			level.setBlock(m.set(x, t, z), Buildings.street(culture, x, z, false, false), 2);
			for (int y = t + 1; y <= t + 30; y++) {
				BlockState s = level.getBlockState(m.set(x, y, z));
				if (!s.isAir() && (Builder.natural(s) || Builder.tree(s) || !s.getFluidState().isEmpty()))
					level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
			}
			// над ставком — поруччя по краю набережної
			for (Direction dir : Direction.Plane.HORIZONTAL)
				if (pond(level, gen, rs, w, x + dir.getStepX(), z + dir.getStepZ())) {
					level.setBlock(m.set(x, t + 1, z), Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
					return;
				}
			if (culture != Culture.TATAR)
				leftover(level, w, m, x, z, t);
		}

		/**
		 * Закутки між дворами, вулицями й муром — не голий брук: де-не-де ліхтар (щоб не заводились потвори), під муром і
		 * при стінах — діжки, ящики, мішки, сіно, складені поліна. Лише там, де довкола теж закуток (прохід не перекриваємо).
		 */
		private void leftover(WorldGenLevel level, CityWall w, BlockPos.MutableBlockPos cursor, int x, int z, int ground) {
			int cx = x - Math.floorMod(x, 11) + 5, cz = z - Math.floorMod(z, 11) + 5;
			int dx = x - cx, dz = z - cz;
			if (Math.abs(dx) > 2 || Math.abs(dz) > 2)
				return;
			for (int a = -3; a <= 3; a++)
				for (int b = -3; b <= 3; b++)
					if (onStreet(cx + a, cz + b) || inPlot(cx + a, cz + b) || w.depthAt(cx + a, cz + b) <= 5)
						return;

			BlockState edge = Blocks.POLISHED_ANDESITE.defaultBlockState();
			if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
				level.setBlock(cursor.set(x, ground, z), edge, 2);
				if (dx == 0 && dz == -2)
					level.setBlock(cursor.setY(ground + 1), Builder.facing(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.STONE_BENCH.defaultBlockState(), Direction.SOUTH), 2);
				return;
			}
			level.setBlock(cursor.set(x, ground, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
			if (dx + dz == 0)
				level.setBlock(cursor.setY(ground + 1), dx == 0 ? Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT, true)
						: (dx < 0 ? Blocks.POPPY : Blocks.CORNFLOWER).defaultBlockState(), 2);
		}

		private boolean onStreet(int x, int z) {
			for (int i = 0; i + 4 < streets.length; i += 5)
				if (rectDist(streets, i, x, z) == 0)
					return true;
			return false;
		}

		private boolean inPlot(int x, int z) {
			for (int i = 0; i + 3 < plots.length; i += 4)
				if (x >= plots[i] && x <= plots[i + 2] && z >= plots[i + 1] && z <= plots[i + 3])
					return true;
			return false;
		}

		/** Номер брами (0 +X, 1 -X, 2 +Z, 3 -Z) для зсуву від центру. */
		static int side(int dx, int dz) {
			return Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? 0 : 1) : (dz >= 0 ? 2 : 3);
		}

		static Direction outward(int side) {
			return switch (side) {
				case 0 -> Direction.EAST;
				case 1 -> Direction.WEST;
				case 2 -> Direction.SOUTH;
				default -> Direction.NORTH;
			};
		}

		private static long hash(int x, int y, int z) {
			long h = x * 3129871L ^ z * 116129781L ^ y * 0x5DEECE66DL;
			h = h * h * 42317861L + h * 11L;
			return h >>> 16;
		}

		private static BlockState stone(int x, int y, int z) {
			int r = (int) (hash(x, y, z) % 100);
			return r < 68 ? Blocks.STONE_BRICKS.defaultBlockState()
					: r < 83 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : r < 93 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
		}

		/** Відстань (уздовж муру) до найближчої брами та її сторона. */
		private static int[] nearGate(CityWall w, int x, int z) {
			int best = Integer.MAX_VALUE, side = 0;
			for (int s = 0; s < 4; s++) {
				int[] g = w.at(s, w.gate[s], 0);
				int d = Math.max(Math.abs(g[0] - x), Math.abs(g[1] - z));
				if (d < best) {
					best = d;
					side = s;
				}
			}
			return new int[] {best, side};
		}

		/** Двір між домами в мурах: замість трави й дерев — бруківка (на місці, де земля). */
		private void pave(WorldGenLevel level, BlockPos.MutableBlockPos m, int x, int z) {
			for (int i = 0; i + 3 < plots.length; i += 4)
				if (x >= plots[i] && x <= plots[i + 2] && z >= plots[i + 1] && z <= plots[i + 3])
					return;
			int g = Builder.realGround(level, x, z);
			for (int y = g - 3; y <= g + 1; y++) // лава з печер під бруком — засипати
				if (level.getFluidState(m.set(x, y, z)).is(net.minecraft.tags.FluidTags.LAVA))
					level.setBlock(m, y == g ? Buildings.street(culture, x, z, false, false) : Blocks.STONE.defaultBlockState(), 2);
			BlockState top = level.getBlockState(m.set(x, g, z));
			if (top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.DIRT) || top.is(Blocks.COARSE_DIRT) || top.is(Blocks.PODZOL) || top.is(Blocks.DIRT_PATH) || top.is(Blocks.GRAVEL)
					|| top.is(Blocks.SAND) || top.is(Blocks.MOSS_BLOCK) || top.is(Blocks.ROOTED_DIRT) || top.is(Blocks.MYCELIUM) || top.is(Blocks.MUD))
				level.setBlock(m, Buildings.street(culture, x, z, false, false), 2);
			for (int y = g + 1; y <= g + 28; y++) {
				BlockState s = level.getBlockState(m.set(x, y, z));
				if (!s.isAir() && (Builder.tree(s) || s.canBeReplaced() && s.getFluidState().isEmpty()))
					level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
			}
		}

		/** Земля під муром: згладжена з генератора, біля брам — рівно з вулицею. */
		private int ground(WorldGenLevel level, ChunkGenerator gen, net.minecraft.world.level.levelgen.RandomState rs, CityWall w, int x, int z) {
			int[] ng = nearGate(w, x, z);
			int gg = gates.length > ng[1] ? gates[ng[1]] : cy;
			if (ng[0] <= 8)
				return gg;
			// місто рівне (вулиці й двори — на рівні майдану), тож і мур — на тому самому рівні; фундамент іде до землі.
			// Раніше мур брав висоту з природної землі: де земля нижча, верх муру опинявся врівень із бруківкою —
			// «невідомі підйоми» сходинками посеред міста.
			if (plotY.length > 0)
				return cy;
			int sum = 0, n = 0;
			for (int k = -6; k <= 6; k += 3) {
				sum += WgHeight.floor(gen, level, rs, x + k, z) - 1;
				sum += WgHeight.floor(gen, level, rs, x, z + k) - 1;
				n += 2;
			}
			int g = Math.max(sum / n, gen.getSeaLevel() - 1);
			if (plotY.length > 0) {
				// мур стоїть на рівні міста за ним (а не природної землі): зсередини він усюди однаково високий, а не яма чи
				// низенький бортик; знадвору, де земля нижча, — фундамент до самої землі
				int sumT = 0, nT = 0;
				for (int k = -6; k <= 6; k += 3)
					for (int[] q : new int[][] {{x + k, z}, {x, z + k}}) {
						int t = target(level, gen, q[0], q[1], 20);
						if (t != Integer.MIN_VALUE) {
							sumT += t;
							nT++;
						}
					}
				if (nT > 0)
					g = Math.round((float) sumT / nT);
			}
			if (ng[0] < 16) // плавно сходимо до висоти брами
				g = gg + (g - gg) * (ng[0] - 8) / 8;
			return g;
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource unused, BoundingBox chunk, ChunkPos cp, BlockPos pivot) {
			net.minecraft.world.level.levelgen.RandomState rs = level.getLevel().getChunkSource().randomState();
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			if (late) { // окремий шматок після домів: доми в цьому чанку вже стоять
				if (culture != Culture.TATAR)
					bunting(level, chunk, m);
				return;
			}
			CityWall w = CityWall.of(cx, cz, rects);
			approach(level, gen, rs, w, chunk, m);
			for (int x = Math.max(w.x0, chunk.minX()); x <= Math.min(w.x0 + w.sx - 1, chunk.maxX()); x++)
				for (int z = Math.max(w.z0, chunk.minZ()); z <= Math.min(w.z0 + w.sz - 1, chunk.maxZ()); z++) {
					int d = w.depthAt(x, z);
					if (d == 0)
						continue;
					boolean tower = w.towerAt(x, z);
					boolean ring = d <= 3; // три блоки завтовшки: зубці й прохід на двох вартових
					if (!ring && !tower && plots.length > 0) {
						int t = plotY.length > 0 && !onStreet(x, z) && !inPlot(x, z) ? target(level, gen, x, z, 40) : Integer.MIN_VALUE;
						if (t == Integer.MIN_VALUE || pond(level, gen, rs, w, x, z))
							pave(level, m, x, z);
						else
							level(level, gen, rs, w, m, x, z, t);
					}
					if (d > 5)
						continue;
					// у якій брамі стоїмо (якщо стоїмо): відстань по осі та зсув уздовж муру
					int gs = -1, gl = 99, ga = 0;
					for (int s = 0; s < 4; s++) {
						int along = CityWall.sx(s) * (x - cx) + CityWall.sz(s) * (z - cz), lat = s <= 1 ? z - cz : x - cx;
						if (Math.abs(lat) <= 8 && along >= w.gate[s] - 4 && along <= w.gate[s] + 1) {
							gs = s;
							gl = Math.abs(lat);
							ga = along;
						}
					}
					if (!ring && !tower) {
						// драбина зсередини біля брами — на мур
						if (gs >= 0 && d == 4 && gl == 8 && ga == w.gate[gs] - 1) {
							int g = ground(level, gen, rs, w, x, z), top = g + 8;
							Direction in = outward(gs).getOpposite();
							for (int y = g + 1; y <= top; y++)
								level.setBlock(m.set(x, y, z), Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, in), 2);
						}
						continue;
					}
					int g = ground(level, gen, rs, w, x, z);
					int top = g + 8; // вежі врівень з проходом муру: вартові переходять з муру на вежу
					int gg = gs >= 0 && gates.length > gs ? gates[gs] : cy;
					boolean opening = ring && gs >= 0 && gl <= 2;
					// фундамент — до твердої землі: під муром не лишається ні щілини над схилом, ні провалля над водою чи печерою
					for (int y = g - 5; y > g - 48 && y > level.getMinBuildHeight(); y--) {
						BlockState s = level.getBlockState(m.set(x, y, z));
						if (!s.isAir() && !s.canBeReplaced() && s.getFluidState().isEmpty() && !Builder.tree(s))
							break;
						level.setBlock(m, stone(x, y, z), 2);
					}
					for (int y = g - 4; y <= top; y++) {
						m.set(x, y, z);
						if (opening && y > gg && y <= gg + 5) {
							if (d == 1)
								level.setBlock(m, CityGateBlock.state(outward(gs), CityGateBlock.Shape.CLOSED), 2);
							else
								level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
							continue;
						}
						level.setBlock(m, opening && y == gg ? Blocks.STONE_BRICKS.defaultBlockState() : stone(x, y, z), 2);
					}
					// над муром — розчистити природне (дерева, пагорб)
					int real = Builder.realGround(level, x, z);
					for (int y = top + 1; y <= Math.min(Math.max(top + 6, real), top + 24); y++) {
						BlockState s = level.getBlockState(m.set(x, y, z));
						if (!s.isAir() && (Builder.natural(s) || Builder.tree(s)))
							level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
					}
					// зубці: на зовнішньому лиці муру, а на вежах — по всьому краю
					boolean edge = false;
					if (tower)
						for (Direction dir : Direction.Plane.HORIZONTAL) {
							int nx = x + dir.getStepX(), nz = z + dir.getStepZ();
							edge |= !w.towerAt(nx, nz) && (w.depthAt(nx, nz) == 0 || w.depthAt(nx, nz) > 3) || w.depthAt(nx, nz) == 0;
						}
					boolean outer = tower ? edge : d == 1;
					if (outer) {
						level.setBlock(m.set(x, top + 1, z), stone(x, top + 1, z), 2);
						if (((x + z) & 1) == 0)
							level.setBlock(m.set(x, top + 2, z), stone(x, top + 2, z), 2);
						else if (!tower && Math.floorMod(x + z, 12) == 5)
							level.setBlock(m.set(x, top + 2, z), Blocks.LANTERN.defaultBlockState(), 2);
						else if (tower && Math.floorMod(x * 3 + z, 4) == 1)
							level.setBlock(m.set(x, top + 2, z), Blocks.LANTERN.defaultBlockState(), 2);
						if (tower) // вежа вища за мур парапетом
							level.setBlock(m.set(x, top + 2, z), stone(x, top + 2, z), 2);
						if (tower && ((x + z) & 1) == 0)
							level.setBlock(m.set(x, top + 3, z), stone(x, top + 3, z), 2);
					}
				}
				}

		/**
		 * Гірлянди прапорців упоперек вулиць — від стіни до стіни. Ставляться останнім проходом міста (після домів у цьому
		 * чанку), тож бачать готові фасади й ніхто їх потім не обриває. Лінія ставиться лише ціла: обидва кінці впираються в
		 * повний блок стіни (не шибку, не плиту, не сходинку), між ними — лише повітря, і вся лінія з обома стінами лежить в
		 * одному чанку (сусідній чанк ще може бути не збудований — половинчастих гірлянд не буває).
		 */
		private void bunting(WorldGenLevel level, BoundingBox chunk, BlockPos.MutableBlockPos m) {
			net.minecraft.world.level.block.Block bunt = net.mcreator.mythologyolenchik.decor.CityDecorBlocks.BUNTING;
			for (int i = 0; i + 4 < streets.length; i += 5) {
				int sx0 = streets[i], sz0 = streets[i + 1], sx1 = streets[i + 2], sz1 = streets[i + 3];
				boolean ax = sx1 - sx0 >= sz1 - sz0;
				int lo = ax ? sx0 : sz0, hi = ax ? sx1 : sz1, a0 = ax ? sz0 : sx0, a1 = ax ? sz1 : sx1;
				if (a1 - a0 < 5)
					continue;
				int y = streets[i + 4] + 7;
				BlockState st = bunt.defaultBlockState().setValue(net.mcreator.mythologyolenchik.decor.DecorBlock.FACING, ax ? Direction.EAST : Direction.NORTH);
				for (int al = lo + 3; al <= hi - 3; al++) {
					if (Math.floorMod(al, 16) != 8)
						continue;
					int px = ax ? al : (a0 + a1) / 2, pz = ax ? (a0 + a1) / 2 : al;
					if (!chunk.isInside(px, chunk.minY(), pz) || Math.max(Math.abs(px - cx), Math.abs(pz - cz)) <= SettlementStructure.squareR(true) + 2)
						continue;
					// від краю вулиці назовні (через тротуар) — до першого не-повітря; це має бути повна стіна
					int e0 = wallEnd(level, m, ax, al, y, a0, -1), e1 = wallEnd(level, m, ax, al, y, a1, 1);
					if (e0 == Integer.MIN_VALUE || e1 == Integer.MIN_VALUE)
						continue;
					boolean ok = true;
					for (int la = e0 - 1; la <= e1 + 1 && ok; la++) {
						int x = ax ? al : la, z = ax ? la : al;
						ok = chunk.isInside(x, y, z);
						if (ok && la >= e0 && la <= e1)
							ok = level.getBlockState(m.set(x, y, z)).isAir() && !crossing(i, x, z);
					}
					if (!ok)
						continue;
					for (int la = e0; la <= e1; la++)
						level.setBlock(m.set(ax ? al : la, y, ax ? la : al), st, 2);
				}
			}
		}

		/** Остання вільна клітинка перед стіною на лінії гірлянди (від краю вулиці edge у бік dir, до 4 блоків), або MIN_VALUE. */
		private static int wallEnd(WorldGenLevel level, BlockPos.MutableBlockPos m, boolean ax, int al, int y, int edge, int dir) {
			for (int k = 0; k <= 4; k++) {
				int la = edge + dir * k, x = ax ? al : la, z = ax ? la : al;
				BlockState s = level.getBlockState(m.set(x, y, z));
				if (s.isAir())
					continue;
				boolean full = s.isSolidRender(level, m) && s.isCollisionShapeFullBlock(level, m) && s.getFluidState().isEmpty()
						&& !s.is(net.minecraftforge.common.Tags.Blocks.GLASS) && !(s.getBlock() instanceof net.minecraft.world.level.block.SlabBlock)
						&& !(s.getBlock() instanceof net.minecraft.world.level.block.StairBlock);
				return full && k > 0 ? la - dir : Integer.MIN_VALUE;
			}
			return Integer.MIN_VALUE;
		}

		/** Чи клітинка лежить на іншій вулиці (перехрестя — гірлянду туди не тягнемо). */
		private boolean crossing(int self, int x, int z) {
			for (int i = 0; i + 4 < streets.length; i += 5)
				if (i != self && x >= streets[i] && x <= streets[i + 2] && z >= streets[i + 1] && z <= streets[i + 3])
					return true;
			return false;
		}
	}
}
