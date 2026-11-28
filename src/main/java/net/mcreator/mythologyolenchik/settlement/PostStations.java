package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Markings;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.Culture.Palette;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Поштова станція при довгому шляху між селами: станційна хата з доглядачем, стайня з яслами й водопоєм, коновʼязь зі
 * свіжими осідланими кіньми. Доглядач міняє втомленого коня на свіжого (свого потім можна забрати на цій же станції;
 * станційного коня лишаєш на будь-якій іншій), дає листи до людей у сусідніх селах — платить той, кому несеш. Шляхом
 * скаче листоноша й сурмить у ріжок.
 *
 * Локальні координати (як у Builder): z&lt;0 — бік шляху. Хата x 0..8, z 0..6, двері (4,1,0); стайня x 10..16, z 0..6;
 * коновʼязь — тин x 10..16 на z=-3, вузли на x 11, 13, 15.
 */
final class PostStations {
	static final String KEY = "PostStations", KEEPER = "PostKeeper", HORSE = "PostHorse", LEFT = "PostLeftBy";
	static final int SWAP = 130, MAIL = 131, OWN = 132;
	static final int SWAP_PRICE = 2;
	private static final int[] KNOTS = {11, 13, 15};

	private PostStations() {
	}

	// ------------------------------------------------------------------ записи

	static boolean protects(SettlementData data, BlockPos pos) {
		for (var tag : data.global.getList(KEY, 10)) {
			int[] box = ((CompoundTag) tag).getIntArray("Box");
			if (box.length == 6 && pos.getX() >= box[0] && pos.getY() >= box[1] && pos.getZ() >= box[2] && pos.getX() <= box[3] && pos.getY() <= box[4]
					&& pos.getZ() <= box[5])
				return true;
		}
		return false;
	}

	@Nullable
	private static CompoundTag record(ServerLevel l, String id) {
		for (var tag : SettlementData.get(l).global.getList(KEY, 10))
			if (((CompoundTag) tag).getString("Id").equals(id))
				return (CompoundTag) tag;
		return null;
	}

	private static Builder builder(ServerLevel l, CompoundTag r) {
		return new Builder(l, BoundingBox.infinite(), BlockPos.of(r.getLong("Origin")), Direction.from2DDataValue(r.getInt("Facing")));
	}

	static boolean isKeeper(SettlerEntity e) {
		return e.getPersistentData().contains(KEEPER);
	}

	@Nullable
	private static CompoundTag stationOf(SettlerEntity e) {
		return e.level() instanceof ServerLevel l ? record(l, e.getPersistentData().getString(KEEPER)) : null;
	}

	// ------------------------------------------------------------------ де ставити

	/** Раз на 10 секунд для кожного готового шляху: чи не пора ставити станцію, чи живий доглядач. */
	static void consider(ServerLevel level, SettlementData data, CompoundTag road, List<int[]> points, int roadIndex) {
		ListTag built = data.global.getList(KEY, 10);
		for (var tag : built) {
			CompoundTag r = (CompoundTag) tag;
			if (r.getInt("Road") == roadIndex) {
				maintain(level, data, r);
				return;
			}
		}
		if (points.size() < 200)
			return;
		int middle = points.size() / 2;
		for (int k = 0; k < 7; k++) {
			int index = middle + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * 24;
			if (index < 40 || index > points.size() - 40)
				continue;
			int[] p = points.get(index), a = points.get(index - 6), b = points.get(index + 6);
			if (p[3] != 0 || a[3] != 0 || b[3] != 0)
				continue;
			BlockPos anchor = new BlockPos(p[0], p[2] + 1, p[1]);
			if (!level.isPositionEntityTicking(anchor) || data.near(anchor, 64) != null || Waysides.protects(data, anchor))
				continue;
			boolean crowded = false;
			for (var tag : built)
				if (BlockPos.of(((CompoundTag) tag).getLong("Anchor")).distSqr(anchor) < 400 * 400)
					crowded = true;
			for (var tag : data.global.getList("Waysides", 10))
				if (BlockPos.of(((CompoundTag) tag).getLong("Anchor")).distSqr(anchor) < 40 * 40)
					crowded = true;
			if (crowded)
				continue;
			double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.max(1, Math.hypot(dx, dz));
			for (int side : new int[] {1, -1}) {
				BlockPos column = new BlockPos(p[0] + (int) Math.round(-dz / len * 12 * side), 0, p[1] + (int) Math.round(dx / len * 12 * side));
				Direction facing = Math.abs(dz) > Math.abs(dx) ? (dz * side > 0 ? Direction.EAST : Direction.WEST) : (dx * side > 0 ? Direction.NORTH : Direction.SOUTH);
				BlockPos site = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).below();
				BlockPos origin = site.subtract(Builder.toWorld(BlockPos.ZERO, facing, 8, 0, 0));
				Builder bd = new Builder(level, BoundingBox.infinite(), origin, facing);
				if (!loaded(level, bd, 8) || level.getNearestPlayer(site.getX() + 0.5, site.getY(), site.getZ() + 0.5, 48, false) != null)
					continue;
				// повна станція з двором, коли є рівне місце; інакше — сама хата зі стайнею
				boolean yard = loaded(level, bd, 22) && suitable(bd, 21);
				if (!yard && !suitable(bd, 7))
					continue;
				Culture culture = nearestCulture(data, anchor);
				prepare(bd, yard ? 21 : 7);
				build(bd, culture, yard);
				bd.finish();
				List<Settlement> ends = ends(data, points);
				Inns.text(level, bd.world(4, 3, -1), "Поштова", "станція", ends.size() == 2 ? ends.get(0).name + " — " + ends.get(1).name : "");
				CompoundTag r = new CompoundTag();
				r.putString("Id", UUID.randomUUID().toString().substring(0, 8));
				r.putLong("Anchor", anchor.asLong());
				r.putLong("Origin", origin.asLong());
				r.putInt("Facing", facing.get2DDataValue());
				r.putInt("Road", roadIndex);
				r.putString("Culture", culture.id);
				BoundingBox box = BoundingBox.fromCorners(bd.world(-3, -3, -5), bd.world(19, 12, yard ? 22 : 8));
				r.putBoolean("Yard", yard);
				r.putIntArray("Box", new int[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
				built.add(r);
				data.global.put(KEY, built);
				data.changed();
				maintain(level, data, r);
				return;
			}
		}
	}

	private static boolean loaded(ServerLevel l, Builder b, int deep) {
		for (int[] c : new int[][] {{-3, -5}, {19, -5}, {-3, deep}, {19, deep}, {4, -12}, {8, deep}}) {
			BlockPos w = b.world(c[0], 0, c[1]);
			if (!l.isPositionEntityTicking(w) || !Trees.ready(l, new ChunkPos(w)))
				return false;
		}
		return true;
	}

	private static List<Settlement> ends(SettlementData data, List<int[]> points) {
		List<Settlement> out = new ArrayList<>();
		for (int[] p : new int[][] {points.get(0), points.get(points.size() - 1)}) {
			Settlement best = null;
			double bd = Double.MAX_VALUE;
			for (Settlement s : data.all()) {
				double d = Math.hypot(s.center.getX() - p[0], s.center.getZ() - p[1]);
				if (d < bd) {
					bd = d;
					best = s;
				}
			}
			if (best != null && bd < best.radius + 80 && !out.contains(best))
				out.add(best);
		}
		return out;
	}

	private static Culture nearestCulture(SettlementData data, BlockPos pos) {
		Settlement nearest = null;
		for (Settlement s : data.all())
			if (nearest == null || s.center.distSqr(pos) < nearest.center.distSqr(pos))
				nearest = s;
		return nearest == null ? Culture.NADDNIPRO : nearest.culture;
	}

	/** Рівна суха природна ділянка без чужих будов і без шляху на ній; deep — до задньої межі двору. */
	private static boolean suitable(Builder b, int deep) {
		for (int x = -2; x <= 18; x++)
			for (int z = -4; z <= deep; z++) {
				int g = b.ground(x, z);
				BlockState top = b.get(x, g, z);
				if (Math.abs(g) > (z > 7 ? 2 : 1) || !top.getFluidState().isEmpty() || b.icyAt(x, g, z) || !Builder.natural(top) || top.is(Blocks.DIRT_PATH) || top.is(Blocks.GRAVEL))
					return false;
				for (int y = 1; y <= 10; y++) {
					BlockState st = b.get(x, y, z);
					if (st.hasBlockEntity() || !st.getFluidState().isEmpty() || !Builder.natural(st))
						return false;
					if (Trees.woody(st) && Trees.built((ServerLevel) b.level, b.world(x, y, z)))
						return false;
				}
			}
		return true;
	}

	private static void prepare(Builder b, int deep) {
		ServerLevel l = (ServerLevel) b.level;
		for (int x = -2; x <= 18; x++)
			for (int z = -4; z <= deep; z++) {
				for (int y = 1; y <= 13; y++)
					if (Trees.woody(b.get(x, y, z)))
						Trees.fell(l, b.world(x, y, z));
				b.clearNatural(x, 1, 12, z);
				b.foundation(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
				b.set(x, 0, z, z < 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT.defaultBlockState());
			}
		// стежка від ґанку до шляху — по землі, як лежить; доходить до наїждженого шляху й там кінчається
		for (int z = -5; z >= -14; z--) {
			int g = b.ground(4, z);
			BlockState top = b.get(4, g, z);
			if (top.is(Blocks.DIRT_PATH) || top.is(Blocks.GRAVEL) || top.is(Blocks.SPRUCE_PLANKS) || !top.getFluidState().isEmpty() || Math.abs(g) > 3)
				break;
			for (int x = 3; x <= 5; x++) {
				int gx = b.ground(x, z);
				if (Math.abs(gx - g) > 1 || !Builder.natural(b.get(x, gx, z)))
					continue;
				b.clearNatural(x, gx + 1, gx + 3, z);
				b.set(x, gx, z, x == 4 ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
			}
		}
	}

	// ------------------------------------------------------------------ споруда

	private static BlockState s(net.minecraft.world.level.block.Block block) {
		return block.defaultBlockState();
	}

	static void build(Builder b, Culture culture) {
		build(b, culture, true);
	}

	/**
	 * Казенна поштова станція, як їх ставили на трактах: білена хата з портиком на чотирьох колонах і трикутним
	 * фронтоном до шляху, висока, з віконницями; поруч стайня, перед нею коновʼязь. За хатою (yard) — обгороджений
	 * двір: крізь критий проїзд між хатою й стайнею — до криниці, каретника з санями й возовнею та другої стайні
	 * з сіном. Розташування дверей, ліжка, конторки й коновʼязі ті самі, що й у перших станцій.
	 */
	static void build(Builder b, Culture culture, boolean yard) {
		boolean tatar = culture == Culture.TATAR;
		boolean wooden = culture == Culture.POLISSIA || culture == Culture.HUTSUL || culture == Culture.NORD;
		Palette p = culture.palette().copy();
		boolean tiles = tatar || culture == Culture.PODILLIA;
		p.roofFull = s(tiles ? DecorBlocks.CLAY_TILES : DecorBlocks.SHINGLES);
		p.roofStairs = s(tiles ? DecorBlocks.CLAY_TILES_STAIRS : DecorBlocks.SHINGLES_STAIRS);
		p.roofSlab = s(tiles ? DecorBlocks.CLAY_TILES_SLAB : DecorBlocks.SHINGLES_SLAB);
		BlockState post = Builder.axis(p.log, Direction.Axis.Y);
		BlockState wall = tatar ? s(Blocks.SMOOTH_SANDSTONE) : wooden ? p.wall : s(DecorBlocks.MAZANKA);
		BlockState trim = tatar ? s(Blocks.CUT_SANDSTONE) : wooden ? post : s(DecorBlocks.MAZANKA_BLUE);
		BlockState plinth = tatar ? s(Blocks.CUT_SANDSTONE) : s(DecorBlocks.FIELDSTONE);
		BlockState column = tatar ? s(Blocks.SANDSTONE_WALL) : wooden ? post : s(Blocks.DIORITE_WALL);
		BlockState beam = wooden ? Builder.axis(p.log, Direction.Axis.X) : wall;
		p.gable = wall;
		// подвір'я перед станцією — утоптане, з гравієм під коновʼяззю
		for (int x = -2; x <= 18; x++)
			for (int z = -4; z <= -1; z++)
				b.set(x, 0, z, z <= -3 && x >= 9 ? s(Blocks.GRAVEL) : x == 4 ? s(Blocks.DIRT_PATH) : s(Blocks.COARSE_DIRT));
		for (int x = 9; x <= 15; x++)
			b.set(x, 0, -1, s(Blocks.DIRT_PATH));

		// ---- станційна хата: підмурок, білені стіни на чотири блоки, кути й підвіконня в колір
		for (int x = 0; x <= 8; x++)
			for (int z = 0; z <= 6; z++)
				b.set(x, 0, z, x == 0 || x == 8 || z == 0 || z == 6 ? plinth : p.floor);
		b.walls(0, 1, 0, 8, 4, 6, wall);
		for (int x : new int[] {0, 8})
			for (int z : new int[] {0, 6})
				b.fill(x, 1, z, x, 4, z, trim);
		b.walls(0, 5, 0, 8, 5, 6, wooden ? Builder.axis(p.log, Direction.Axis.X) : trim);
		b.air(1, 1, 1, 7, 4, 5);
		b.fill(1, 5, 1, 7, 5, 5, p.planks);
		Buildings.hip(b, p.roofStairs, p.roofSlab, -1, -1, 9, 7, 5, null);
		b.fill(2, 8, 4, 2, 10, 4, s(Blocks.BRICKS));
		b.door(4, 1, 0, p.door, Direction.NORTH);
		if (yard)
			b.door(4, 1, 6, p.door, Direction.SOUTH);
		for (int x : new int[] {2, 6}) {
			Buildings.window(b, p, x, 3, 0, Direction.SOUTH, false, null);
			Buildings.window(b, p, x, 3, 6, Direction.NORTH, false, null);
		}
		for (int z : new int[] {2, 4}) {
			Buildings.window(b, p, 0, 3, z, Direction.EAST, false, null);
			Buildings.window(b, p, 8, 3, z, Direction.WEST, false, null);
		}
		// портик: чотири колони, ґанок із каменю, фронтон до шляху; під ним — вивіска й лави для тих, хто чекає коней
		for (int x = 1; x <= 7; x++)
			for (int z = -3; z <= -1; z++)
				b.set(x, 0, z, s(tatar ? Blocks.SMOOTH_SANDSTONE : Blocks.STONE_BRICKS));
		for (int x = 1; x <= 7; x++)
			b.set(x, 0, -4, Builder.stairs(s(tatar ? Blocks.SANDSTONE_STAIRS : Blocks.STONE_BRICK_STAIRS), Direction.SOUTH, false));
		for (int x : new int[] {1, 3, 5, 7})
			b.fill(x, 1, -3, x, 4, -3, column);
		b.fill(0, 5, -3, 8, 5, -3, beam);
		Buildings.gable(b, p, 0, -4, 8, 0, 5, false, false, null);
		b.set(4, 7, -3, trim);
		b.set(4, 4, -2, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(4, 5, -2, beam);
		b.set(6, 1, -1, Builder.facing(s(DecorBlocks.LAVA), Direction.WEST));
		b.set(2, 1, -1, Builder.facing(s(DecorBlocks.LAVA), Direction.EAST));
		b.set(4, 3, -1, Builder.facing(s(Blocks.DARK_OAK_WALL_SIGN), Direction.NORTH));
		// у хаті: контора доглядача (конторка з книгою подорожніх, скриня з поштою), лава й стіл для проїжджих, піч, ліжко
		b.set(6, 1, 1, Builder.facing(s(Blocks.LECTERN), Direction.NORTH));
		b.set(7, 1, 1, Builder.facing(s(Blocks.BARREL), Direction.UP));
		b.set(7, 2, 1, s(Blocks.FLOWER_POT));
		b.bed(7, 1, 4, p.bed, Direction.SOUTH);
		b.set(5, 1, 5, Builder.facing(s(DecorBlocks.SKRYNIA), Direction.NORTH));
		b.set(1, 1, 5, p.stove);
		b.set(2, 1, 5, s(Blocks.SMOKER));
		for (int z = 1; z <= 3; z++)
			b.set(1, 1, z, Builder.facing(s(DecorBlocks.LAVA), Direction.EAST));
		b.set(2, 1, 2, Builder.facing(s(tatar ? DecorBlocks.SOFRA : DecorBlocks.STIL), Direction.NORTH));
		if (!tatar)
			b.set(4, 2, 5, Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON), Direction.NORTH));
		b.set(4, 4, 3, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(3, 1, 5, Builder.facing(s(DecorBlocks.MIDNYI_POSUD), Direction.NORTH));
		b.set(7, 1, 2, s(DecorBlocks.KYLYM));

		// ---- стайня: глуха задня стіна й боки, спереду стовпи й перекладина; два стійла з яслами й водопоєм
		for (int x = 10; x <= 16; x++)
			for (int z = 0; z <= 6; z++)
				b.set(x, 0, z, x == 10 || x == 16 || z == 6 ? p.foundation : (x + z) % 3 == 0 ? s(Blocks.HAY_BLOCK) : s(Blocks.COARSE_DIRT));
		b.fill(10, 1, 6, 16, 3, 6, p.planks);
		b.fill(10, 1, 1, 10, 3, 5, p.planks);
		b.fill(16, 1, 1, 16, 3, 5, p.planks);
		for (int x : new int[] {10, 13, 16})
			b.fill(x, 1, 0, x, 3, 0, post);
		b.fill(10, 4, 0, 16, 4, 0, Builder.axis(p.log, Direction.Axis.X));
		b.fill(10, 4, 6, 16, 4, 6, Builder.axis(p.log, Direction.Axis.X));
		b.air(11, 1, 0, 12, 3, 5);
		b.air(14, 1, 0, 15, 3, 5);
		b.air(13, 1, 1, 13, 3, 5);
		p.gable = p.planks;
		Buildings.roof(b, p, Culture.Roof.GABLE, 9, -1, 17, 7, 4, true, null);
		for (int z = 2; z <= 5; z++)
			b.set(13, 1, z, p.fence);
		for (int x : new int[] {11, 15}) {
			b.set(x, 1, 5, s(Blocks.HAY_BLOCK));
			b.set(x, 2, 5, s(Blocks.HAY_BLOCK));
		}
		for (int x : new int[] {12, 14})
			b.set(x, 1, 5, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
		b.set(13, 3, 3, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(16, 1, -1, s(Blocks.BARREL));

		// ---- коновʼязь: тин на стовпчиках, ліхтарі на крайніх, жолоб із водою
		for (int x = 10; x <= 16; x++)
			b.set(x, 1, -3, p.fence);
		b.set(10, 2, -3, s(Blocks.LANTERN));
		b.set(16, 2, -3, s(Blocks.LANTERN));
		b.set(12, 0, -2, s(Blocks.GRAVEL));
		b.set(9, 1, -2, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
		if (!yard)
			return;

		// ---- двір за хатою: крізь критий проїзд (ворота між хатою й стайнею)
		BlockState fenceWall = tatar ? s(Blocks.SANDSTONE_WALL) : wooden ? s(DecorBlocks.PALISADE) : s(DecorBlocks.FIELDSTONE_WALL);
		for (int x = -1; x <= 17; x++)
			for (int z = 7; z <= 20; z++)
				b.set(x, 0, z, x == 4 && z < 10 || x == 9 && z < 10 || z == 9 && x >= 4 && x <= 9 ? s(Blocks.DIRT_PATH) : (x * 7 + z * 3) % 5 == 0 ? s(Blocks.GRAVEL) : s(Blocks.COARSE_DIRT));
		for (int z = 0; z <= 6; z++)
			b.set(9, 0, z, s(Blocks.DIRT_PATH));
		b.gate(9, 1, 0, s(Blocks.SPRUCE_FENCE_GATE), Direction.NORTH);
		for (int y = 1; y <= 2; y++) {
			for (int z = 0; z <= 21; z++) {
				b.set(-2, y, z, fenceWall);
				b.set(18, y, z, fenceWall);
			}
			for (int x = -2; x <= 18; x++)
				b.set(x, y, 21, fenceWall);
			b.set(-1, y, 0, fenceWall);
			b.set(17, y, 0, fenceWall);
		}
		// криниця з дашком
		for (int x = 3; x <= 5; x++)
			for (int z = 10; z <= 12; z++)
				if (x != 4 || z != 11)
					b.set(x, 1, z, s(tatar ? Blocks.SANDSTONE_WALL : DecorBlocks.FIELDSTONE_WALL));
		b.set(4, 0, 11, s(Blocks.WATER));
		b.set(4, -1, 11, s(Blocks.WATER));
		b.set(4, -2, 11, plinth);
		for (int x : new int[] {3, 5})
			b.fill(x, 2, 11, x, 3, 11, p.fence);
		for (int x = 3; x <= 5; x++) {
			b.set(x, 4, 10, Builder.stairs(p.roofStairs, Direction.SOUTH, false));
			b.set(x, 4, 12, Builder.stairs(p.roofStairs, Direction.NORTH, false));
			b.set(x, 4, 11, Builder.slab(p.roofSlab, false));
		}
		b.set(5, 1, 13, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
		// каретник: відкритий до двору, всередині сани, діжки, упряж
		shed(b, p, post, -1, 7, 15, 20);
		b.set(1, 1, 18, Builder.facing(s(DecorBlocks.SANI), Direction.EAST));
		b.set(5, 1, 19, s(Blocks.BARREL));
		b.set(6, 1, 19, s(Blocks.BARREL));
		b.set(6, 2, 19, s(Blocks.BARREL));
		b.set(0, 1, 16, s(Blocks.HAY_BLOCK));
		// друга стайня — для перепряжки: стійла з яслами, сіно під стріхою, стоги поруч
		shed(b, p, post, 10, 17, 14, 20);
		for (int x : new int[] {12, 14})
			for (int z = 16; z <= 19; z++)
				b.set(x, 1, z, p.fence);
		for (int x : new int[] {11, 13, 15}) {
			b.set(x, 1, 19, s(Blocks.HAY_BLOCK));
			b.set(x, 1, 18, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
		}
		b.set(16, 1, 19, s(Blocks.HAY_BLOCK));
		b.set(16, 2, 19, s(Blocks.HAY_BLOCK));
		b.set(13, 3, 17, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(14, 1, 9, s(DecorBlocks.STIH));
		b.set(16, 1, 10, s(DecorBlocks.STIH));
		b.set(0, 1, 9, Builder.facing(s(DecorBlocks.LAVA), Direction.EAST));
		b.set(-1, 1, 12, net.mcreator.mythologyolenchik.decor.Retired.jug());
	}

	/** Навіс-повітка: глуха задня стіна й боки, спереду стовпи, двосхилий дах уздовж. */
	private static void shed(Builder b, Palette p, BlockState post, int x0, int x1, int z0, int z1) {
		b.fill(x0, 1, z1, x1, 3, z1, p.planks);
		b.fill(x0, 1, z0 + 1, x0, 3, z1, p.planks);
		b.fill(x1, 1, z0 + 1, x1, 3, z1, p.planks);
		for (int x = x0; x <= x1; x += Math.max(1, (x1 - x0) / 2))
			b.fill(x, 1, z0, x, 3, z0, post);
		b.fill(x1, 1, z0, x1, 3, z0, post);
		b.fill(x0, 4, z0, x1, 4, z0, Builder.axis(p.log, Direction.Axis.X));
		b.fill(x0, 4, z1, x1, 4, z1, Builder.axis(p.log, Direction.Axis.X));
		Buildings.roof(b, p, Culture.Roof.GABLE, x0 - 1, z0 - 1, x1 + 1, z1 + 1, 4, true, null);
	}

	// ------------------------------------------------------------------ доглядач і коні

	/** Доглядач живий, коні на місці; новий доглядач чи кінь з'являються лише тоді, коли ніхто не бачить. */
	private static void maintain(ServerLevel l, SettlementData data, CompoundTag r) {
		Builder b = builder(l, r);
		BlockPos door = b.world(4, 1, 0);
		if (!l.isPositionEntityTicking(door) || l.getNearestPlayer(door.getX() + 0.5, door.getY(), door.getZ() + 0.5, 48, false) != null)
			return;
		String id = r.getString("Id");
		boolean keeper = !l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(b.world(-4, -2, -8)).minmax(new net.minecraft.world.phys.AABB(b.world(20, 6, 10))), e -> id.equals(e.getPersistentData().getString(KEEPER))).isEmpty();
		if (!keeper) {
			Settlement home = data.near(door, 2000);
			Settlement any = home;
			if (any == null)
				for (Settlement s : data.all())
					if (any == null || s.center.distSqr(door) < any.center.distSqr(door))
						any = s;
			if (any == null)
				return;
			SettlerEntity e = SettlementContent.settler.create(l);
			if (e == null)
				return;
			Culture c = Culture.byId(r.getString("Culture"));
			String name = PeopleNames.full(c, PeopleNames.first(c, false, l.random), PeopleNames.family(c, l.random), false);
			e.setupTraveler(any, c, Profession.FARMER, false, name, 0);
			e.setTravelLook(0);
			e.getPersistentData().putString(KEEPER, id);
			BlockPos at = b.world(4, 1, 2);
			e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
			l.addFreshEntity(e);
		}
		// рахуємо станційних коней за міткою, а не за повідцем: щойно завантажений кінь ще «не прив'язаний» (повідець
		// відновлюється за тік-два) — через це раніше щоразу додавались нові, і біля станції набиралося табун коней
		List<AbstractHorse> own = l.getEntitiesOfClass(AbstractHorse.class, new net.minecraft.world.phys.AABB(b.world(-12, -4, -16)).minmax(new net.minecraft.world.phys.AABB(b.world(28, 8, 18))),
				h -> h.isAlive() && id.equals(h.getPersistentData().getString(HORSE)) && !h.isVehicle());
		if (own.stream().anyMatch(h -> h.tickCount < 40))
			return; // повідці ще відновлюються — порахуємо згодом
		for (int k = 2; k < own.size(); k++)
			own.get(k).discard(); // зайві (з попередніх разів) — тихо прибрати, ніхто не бачить
		for (int k = 0; k < Math.min(2, own.size()); k++) {
			AbstractHorse h = own.get(k);
			if (h.getLeashHolder() == null) {
				BlockPos free = freeKnot(l, b);
				if (free != null)
					tie(l, h, free);
			}
		}
		int have = Math.min(2, own.size());
		for (int k = 0; have < 2 && k < KNOTS.length; k++) {
			BlockPos knot = b.world(KNOTS[k], 1, -3);
			if (horseAt(l, knot) != null)
				continue;
			Horse h = EntityType.HORSE.create(l);
			if (h == null)
				return;
			BlockPos at = b.world(KNOTS[k], 1, -4);
			h.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, l.random.nextFloat() * 360, 0);
			freshen(h, l);
			h.setVariant(Variant.values()[l.random.nextInt(Variant.values().length)]);
			h.getPersistentData().putString(HORSE, id);
			if (!l.addFreshEntity(h))
				return;
			tie(l, h, knot);
			have++;
		}
	}

	/** Свіжий станційний кінь: прудкий, витривалий, осідланий. */
	private static void freshen(AbstractHorse h, ServerLevel l) {
		h.setTamed(true);
		h.setAge(0);
		h.equipSaddle(null);
		h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.31 + l.random.nextDouble() * 0.03);
		h.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0.7 + l.random.nextDouble() * 0.1);
		h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(26 + l.random.nextInt(5));
		h.setHealth(h.getMaxHealth());
		h.setPersistenceRequired();
	}

	private static void tie(ServerLevel l, net.minecraft.world.entity.Mob h, BlockPos fence) {
		LeashFenceKnotEntity knot = LeashFenceKnotEntity.getOrCreateKnot(l, fence);
		h.setLeashedTo(knot, true);
	}

	@Nullable
	private static AbstractHorse horseAt(ServerLevel l, BlockPos fence) {
		for (AbstractHorse h : l.getEntitiesOfClass(AbstractHorse.class, new net.minecraft.world.phys.AABB(fence).inflate(8)))
			if (h.getLeashHolder() instanceof LeashFenceKnotEntity k && k.getPos().equals(fence))
				return h;
		return null;
	}

	private static List<AbstractHorse> stationHorses(ServerLevel l, Builder b, String id) {
		List<AbstractHorse> out = new ArrayList<>();
		for (int x : KNOTS) {
			AbstractHorse h = horseAt(l, b.world(x, 1, -3));
			if (h != null && id.equals(h.getPersistentData().getString(HORSE)))
				out.add(h);
		}
		return out;
	}

	@Nullable
	private static BlockPos freeKnot(ServerLevel l, Builder b) {
		for (int x : KNOTS) {
			BlockPos k = b.world(x, 1, -3);
			if (horseAt(l, k) == null)
				return k;
		}
		return null;
	}

	/** Розклад доглядача: удень — ґанок, коновʼязь, стайня, контора; уночі — спить у своєму ліжку. Кроком, без телепортів. */
	static void tickKeeper(SettlerEntity e) {
		if (!isKeeper(e) || e.tickCount % 20 != 0 || !(e.level() instanceof ServerLevel l))
			return;
		CompoundTag r = stationOf(e);
		if (r == null)
			return;
		Builder b = builder(l, r);
		int h = Village.hour(l);
		BlockPos bed = b.world(7, 1, 4);
		if (h >= 22 || h < 6) {
			if (e.isSleeping())
				return;
			if (e.blockPosition().closerThan(bed, 1.8)) {
				e.getNavigation().stop();
				e.startSleeping(bed);
			} else
				e.getNavigation().moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, 0.7);
			return;
		}
		if (e.isSleeping())
			e.stopSleeping();
		if (e.travelPaused())
			return;
		// де стоїть цієї години (міняє місце раз на півгодини гри)
		int[][] spots = {{4, -2}, {6, 2}, {12, -2}, {12, 3}, {14, -2}, {3, 2}};
		long slot = (l.getDayTime() / 500 + Math.floorMod(e.getUUID().hashCode(), 7)) % spots.length;
		int[] sp = spots[(int) slot];
		BlockPos goal = b.world(sp[0], 1, sp[1]);
		if (e.blockPosition().closerThan(goal, 1.5)) {
			e.getNavigation().stop();
			if (sp[1] == 3)
				e.travelActivity(SettlerEntity.FEED);
			else if (sp[0] == 6)
				e.travelActivity(SettlerEntity.LEARN);
			else
				e.travelActivity(SettlerEntity.IDLE);
		} else {
			e.travelActivity(SettlerEntity.IDLE);
			e.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 0.6);
		}
	}

	// ------------------------------------------------------------------ розмова

	static String greeting(SettlerEntity e) {
		return "Поштова станція. Коней міняємо, листи приймаємо й видаємо. Подорожню книгу підпишіть, будь ласка.";
	}

	static void options(ServerPlayer sp, SettlerEntity e, ListTag opts) {
		CompoundTag r = stationOf(e);
		if (r == null)
			return;
		ServerLevel l = sp.serverLevel();
		Builder b = builder(l, r);
		if (sp.getVehicle() instanceof AbstractHorse || nearOwnHorse(sp) != null)
			opt(opts, "Змінити коня на свіжого — " + Services.price(SWAP_PRICE), SWAP);
		for (int x : KNOTS) {
			AbstractHorse h = horseAt(l, b.world(x, 1, -3));
			if (h != null && sp.getUUID().toString().equals(h.getPersistentData().getString(LEFT))) {
				opt(opts, "Забрати свого коня", OWN);
				break;
			}
		}
		opt(opts, "Чи нема пошти, щоб віднести?", MAIL);
	}

	private static void opt(ListTag opts, String text, int id) {
		Services.opt(opts, text, id);
	}

	@Nullable
	private static AbstractHorse nearOwnHorse(ServerPlayer sp) {
		for (AbstractHorse h : sp.level().getEntitiesOfClass(AbstractHorse.class, sp.getBoundingBox().inflate(6)))
			if (h.isTamed() && h.isSaddled() && sp.getUUID().equals(h.getOwnerUUID()) && h.getPassengers().isEmpty() && !h.isLeashed())
				return h;
		return null;
	}

	/** Кнопка в розмові з доглядачем. */
	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		CompoundTag r = stationOf(e);
		if (r == null)
			return;
		ServerLevel l = sp.serverLevel();
		Builder b = builder(l, r);
		String id = r.getString("Id");
		if (a == SWAP) {
			AbstractHorse mine = sp.getVehicle() instanceof AbstractHorse v ? v : nearOwnHorse(sp);
			if (mine == null) {
				Dialogue.open(sp, e, "А де ж ваш кінь? Підведіть його до коновʼязі.");
				return;
			}
			List<AbstractHorse> fresh = stationHorses(l, b, id);
			if (fresh.isEmpty()) {
				Dialogue.open(sp, e, "Нема свіжих — усі в дорозі. Почекайте, може, хтось приїде.");
				return;
			}
			BlockPos knot = freeKnot(l, b);
			if (!Services.pay(sp, SWAP_PRICE)) {
				Dialogue.open(sp, e, "Потрібна плата за зміну коня. Казна в борг не дає.");
				return;
			}
			AbstractHorse next = fresh.get(0);
			BlockPos freed = next.getLeashHolder() instanceof LeashFenceKnotEntity k ? k.getPos() : null;
			next.dropLeash(true, false);
			sp.stopRiding();
			// станційного коня з іншої станції лишаємо тут — він тепер тутешній; свого — на коновʼязь, доки не вернешся
			if (mine.getPersistentData().contains(HORSE)) {
				mine.getPersistentData().putString(HORSE, id);
				mine.getPersistentData().remove(LEFT);
			} else
				mine.getPersistentData().putString(LEFT, sp.getUUID().toString());
			mine.setHealth(mine.getMaxHealth());
			tie(l, mine, knot != null ? knot : freed);
			next.setOwnerUUID(sp.getUUID());
			next.getPersistentData().putString(HORSE, "road");
			sp.startRiding(next, true);
			l.playSound(null, next.blockPosition(), SoundEvents.HORSE_SADDLE, SoundSource.NEUTRAL, 0.8F, 1F);
			Dialogue.open(sp, e, "Беріть, осідланий і напоєний — не підведе. Вашого нагодуємо й напоїмо; заберете, як вертатиметесь. А цього лишіть на будь-якій станції.");
			return;
		}
		if (a == OWN) {
			for (int x : KNOTS) {
				AbstractHorse h = horseAt(l, b.world(x, 1, -3));
				if (h == null || !sp.getUUID().toString().equals(h.getPersistentData().getString(LEFT)))
					continue;
				BlockPos was = b.world(x, 1, -3);
				h.dropLeash(true, false);
				h.getPersistentData().remove(LEFT);
				h.setHealth(h.getMaxHealth());
				if (sp.getVehicle() instanceof AbstractHorse ride && ride.getPersistentData().contains(HORSE)) {
					sp.stopRiding();
					ride.getPersistentData().putString(HORSE, id);
					tie(l, ride, was);
				}
				Dialogue.open(sp, e, "Ось ваш — відпочилий, ситий. Щасливої дороги!");
				return;
			}
			return;
		}
		if (a == MAIL)
			Dialogue.open(sp, e, mail(sp, e, r));
	}

	// ------------------------------------------------------------------ листи

	/** Лист до живої людини в іншому селі; платить одержувач. Один лист від станції на день кожному. */
	private static String mail(ServerPlayer sp, SettlerEntity e, CompoundTag r) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		long day = Village.day(l);
		CompoundTag given = r.getCompound("Given");
		String key = sp.getUUID().toString();
		if (given.contains(key) && given.getLong(key) == day)
			return "Сьогодні вже все роздав. Завтра приходьте — пошта щодня.";
		BlockPos here = e.blockPosition();
		List<Settlement> towns = new ArrayList<>();
		for (Settlement s : data.all())
			if (s.center.distSqr(here) < 1600L * 1600L && s.residents.stream().anyMatch(x -> !x.dead && !x.child))
				towns.add(s);
		if (towns.isEmpty())
			return "Нема куди нести — довкола ні душі.";
		Settlement to = towns.get(l.random.nextInt(towns.size()));
		List<Resident> people = to.residents.stream().filter(x -> !x.dead && !x.child).toList();
		Resident who = people.get(l.random.nextInt(people.size()));
		int reward = 2 + (int) (Math.sqrt(to.center.distSqr(here)) / 250);
		boolean parcel = l.random.nextInt(3) == 0;
		ItemStack letter = new ItemStack(SettlementContent.letter);
		CompoundTag t = letter.getOrCreateTag();
		t.putBoolean("Post", true);
		t.putUUID("ToUUID", who.uuid);
		t.putString("ToName", who.name);
		t.putInt("ToVillage", to.id);
		t.putString("VillageName", to.name);
		t.putInt("Reward", reward + (parcel ? 1 : 0));
		letter.setHoverName(Component.literal((parcel ? "Пакунок" : "Лист") + ": " + who.name + ", " + to.name).withStyle(s -> s.withItalic(false)));
		ListTag lore = new ListTag();
		lore.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal("§7Віддати в руки — одержувач заплатить " + Services.price(reward + (parcel ? 1 : 0))))));
		letter.getOrCreateTagElement("display").put("Lore", lore);
		BoardQuests.give(sp, letter);
		given.putLong(key, day);
		r.put("Given", given);
		data.changed();
		return (parcel ? "Ось пакунок — обережно, там гостинці" : "Ось лист") + " до " + who.name + " у " + to.name + ". Віддайте в руки — заплатить " + Services.price(reward + (parcel ? 1 : 0))
				+ ". Печатку не ламати!";
	}

	/** Житель узяв лист із рук гравця: свій — читає й платить; чужий — підкаже, кому. */
	static boolean deliver(ServerPlayer sp, SettlerEntity e) {
		ItemStack held = sp.getMainHandItem();
		if (!held.is(SettlementContent.letter) || held.getTag() == null || !held.getTag().getBoolean("Post"))
			return false;
		CompoundTag t = held.getTag();
		if (!t.hasUUID("ToUUID"))
			return false;
		if (!t.getUUID("ToUUID").equals(e.getUUID())) {
			if (e.settlementId() == t.getInt("ToVillage") && !e.child())
				Dialogue.open(sp, e, "Це не мені. " + t.getString("ToName") + " — то наш, тутешній. Спитайте біля його хати.");
			else
				return false;
			return true;
		}
		int reward = t.getInt("Reward");
		held.shrink(1);
		Economy.award(sp, Services.copperPrice(Math.max(1, reward)));
		ServerLevel l = sp.serverLevel();
		Settlement s = SettlementData.get(l).byId(e.settlementId());
		if (s != null) {
			s.addRep(sp.getUUID(), 4);
			SettlementData.get(l).changed();
		}
		l.playSound(null, e.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 1F, 1F);
		String[] lines = {"Лист! Від кого ж це?.. Ой, від сестри! Дякую, добра людино, ось тобі за труди.", "Нарешті! Чекав ці вісті ще з Покрови. Тримай, заслужив.",
				"Ох, від сина з війська... Живий, слава Богу! Візьми, візьми — не відмовляйся."};
		Dialogue.open(sp, e, lines[l.random.nextInt(lines.length)]);
		return true;
	}

	// ------------------------------------------------------------------ перевірка

	static String debug(ServerPlayer sp) {
		ListTag all = SettlementData.get(sp.serverLevel()).global.getList(KEY, 10);
		CompoundTag best = null;
		double bd = Double.MAX_VALUE;
		for (var tag : all) {
			BlockPos a = BlockPos.of(((CompoundTag) tag).getLong("Anchor"));
			double d = a.distSqr(sp.blockPosition());
			if (d < bd) {
				bd = d;
				best = (CompoundTag) tag;
			}
		}
		if (best == null)
			return "§7Поштових станцій ще нема: стають посеред довгих шляхів (200+ точок), коли там завантажено місцевість і поруч нікого.";
		BlockPos a = BlockPos.of(best.getLong("Origin"));
		return "§6Поштових станцій: " + all.size() + ". Найближча: " + a.getX() + " " + a.getY() + " " + a.getZ() + " (" + (int) Math.sqrt(bd) + " бл.)";
	}
}
