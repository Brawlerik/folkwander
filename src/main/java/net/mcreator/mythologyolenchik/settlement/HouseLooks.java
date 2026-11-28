package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.util.RandomSource;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.Culture.Palette;
import net.mcreator.mythologyolenchik.settlement.Culture.Roof;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import javax.annotation.Nullable;

import java.util.function.Consumer;
import java.util.Map;
import java.util.HashMap;

import static net.minecraft.core.Direction.*;

/**
 * Види хат одного народу: крім звичайної, ще три — інший дах і матеріали, ганок чи галерея на стовпах, повітка
 * збоку, коники на гребені, квіти під вікнами, мальовані обрамлення, чардак на пласкому даху. Нутро хати (піч,
 * покуть, ліжко) лишається тим самим — жителі знаходять своє місце в будь-якому виді.
 */
public final class HouseLooks {
	private HouseLooks() {
	}

	static final int PORCH = 1, GALLERY = 2, SHED = 4, CARVED = 8, FLOWERS = 16, PAINT = 32, TERRACE = 64;

	/** Вид хати: назва, дах, заміна матеріалів, прибудови (біти). */
	public record Look(String name, Roof roof, @Nullable Consumer<Palette> mat, int feats) {
		boolean has(int f) {
			return (feats & f) != 0;
		}
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	private static void reed(Palette p) {
		p.roofStairs = s(DecorBlocks.REED_THATCH_STAIRS);
		p.roofFull = s(DecorBlocks.REED_THATCH);
		p.roofSlab = s(DecorBlocks.REED_THATCH_SLAB);
	}

	private static void straw(Palette p) {
		p.roofStairs = s(SettlementContent.thatchStairs);
		p.roofFull = s(SettlementContent.thatch);
		p.roofSlab = s(SettlementContent.thatchSlab);
	}

	private static void shingles(Palette p) {
		p.roofStairs = s(DecorBlocks.SHINGLES_STAIRS);
		p.roofFull = s(DecorBlocks.SHINGLES);
		p.roofSlab = s(DecorBlocks.SHINGLES_SLAB);
	}

	private static void tiles(Palette p) {
		p.roofStairs = s(DecorBlocks.CLAY_TILES_STAIRS);
		p.roofFull = s(DecorBlocks.CLAY_TILES);
		p.roofSlab = s(DecorBlocks.CLAY_TILES_SLAB);
	}

	private static Look[] looks(Culture c) {
		return switch (c) {
			case NADDNIPRO -> new Look[] {new Look("Хата з ганком", Roof.HIP, p -> p.stripe = s(Blocks.YELLOW_TERRACOTTA), PORCH | FLOWERS),
					new Look("Хата під двосхилою стріхою з мальованим причілком", Roof.GABLE, p -> {
						p.gable = s(DecorBlocks.MAZANKA_BLUE);
						p.stripe = s(DecorBlocks.PAINTED_WALL);
					}, FLOWERS | PAINT | CARVED), new Look("Хата з повіткою", Roof.HIP, p -> {
						reed(p);
						p.stripe = s(Blocks.BROWN_TERRACOTTA);
					}, SHED)};
			case POLISSIA -> new Look[] {new Look("Хата з ганком і кониками", Roof.GABLE, p -> p.post = s(Blocks.DARK_OAK_LOG), PORCH | CARVED),
					new Look("Ялинова хата під ґонтом", Roof.HIP, p -> {
						shingles(p);
						p.wall = s(Blocks.SPRUCE_LOG);
						p.post = s(Blocks.STRIPPED_SPRUCE_LOG);
					}, FLOWERS), new Look("Світла хата з повіткою", Roof.GABLE, p -> {
						p.wall = s(Blocks.STRIPPED_OAK_LOG);
						p.post = s(Blocks.OAK_LOG);
						p.gable = s(Blocks.OAK_PLANKS);
						straw(p);
					}, SHED | CARVED)};
			case HUTSUL -> new Look[] {new Look("Хата з піддашшям довкола", Roof.STEEP, null, GALLERY),
					new Look("Хата під високим двосхилим дахом", Roof.GABLE, p -> {
						p.wall = s(Blocks.STRIPPED_SPRUCE_LOG);
						p.post = s(Blocks.SPRUCE_LOG);
					}, PORCH | CARVED), new Look("Темна хата з повіткою", Roof.HIP, p -> {
						p.wall = s(Blocks.DARK_OAK_LOG);
						p.post = s(Blocks.STRIPPED_DARK_OAK_LOG);
						p.gable = s(Blocks.DARK_OAK_PLANKS);
					}, SHED | FLOWERS)};
			case PODILLIA -> new Look[] {new Look("Кам'яниця під черепицею", Roof.GABLE, p -> {
				p.wall = s(DecorBlocks.FIELDSTONE);
				p.stripe = null;
				p.post = s(Blocks.STONE_BRICKS);
				p.gable = s(Blocks.BIRCH_PLANKS);
			}, PORCH), new Look("Хата з верандою на стовпах", Roof.HIP, null, PORCH | PAINT), new Look("Мальована хата під стріхою", Roof.HIP, p -> {
				straw(p);
				p.stripe = s(Blocks.LIGHT_BLUE_TERRACOTTA);
			}, FLOWERS | PAINT | SHED)};
			case STEP -> new Look[] {new Look("Хата під двосхилим очеретом", Roof.GABLE, null, SHED),
					new Look("Біла мазанка з ганком", Roof.HIP, p -> {
						p.wall = s(DecorBlocks.MAZANKA);
						p.post = p.wall;
						p.stripe = s(Blocks.YELLOW_TERRACOTTA);
					}, PORCH | FLOWERS), new Look("Курінь під соломою", Roof.HIP, p -> {
						straw(p);
						p.stripe = s(DecorBlocks.PAINTED_WALL);
					}, PAINT | CARVED)};
			case TATAR -> new Look[] {new Look("Дім із чардаком", Roof.FLAT, null, TERRACE), new Look("Дім під черепицею з верандою", Roof.HIP, p -> {
				tiles(p);
				p.wall = s(DecorBlocks.MAZANKA);
				p.stripe = s(Blocks.SMOOTH_SANDSTONE);
			}, PORCH | FLOWERS), new Look("Дім із дерев'яним каркасом", Roof.FLAT, p -> {
				p.wall = s(DecorBlocks.MAZANKA);
				p.post = s(Blocks.DARK_OAK_LOG);
				p.stripe = s(Blocks.DARK_OAK_PLANKS);
			}, TERRACE | SHED)};
			case NORD -> new Look[] {new Look("Довгий дім із драконячими головами", Roof.TURF, null, PORCH | CARVED),
					new Look("Кам'яний дім під дерниною", Roof.TURF, p -> {
						p.wall = s(Blocks.COBBLESTONE);
						p.logWalls = false;
						p.post = s(Blocks.MOSSY_COBBLESTONE);
						p.stripe = s(Blocks.MOSSY_COBBLESTONE);
					}, SHED), new Look("Ялиновий дім під ґонтом", Roof.GABLE, p -> {
						shingles(p);
						p.wall = s(Blocks.SPRUCE_LOG);
						p.gable = s(Blocks.SPRUCE_PLANKS);
					}, GALLERY | CARVED)};
			case PODUNAVYA -> new Look[] {new Look("Біла хата з синім причілком", Roof.GABLE, p -> {
				p.wall = s(DecorBlocks.MAZANKA);
				p.stripe = s(DecorBlocks.MAZANKA_BLUE);
				p.post = s(DecorBlocks.MAZANKA_BLUE);
				p.gable = s(DecorBlocks.MAZANKA_BLUE);
			}, FLOWERS | PAINT), new Look("Рибальська хата з повіткою", Roof.HIP, null, PORCH | SHED),
					new Look("Хата з верандою над водою", Roof.HIP, p -> straw(p), PORCH | FLOWERS)};
		};
	}

	private static final Map<String, Palette> CACHE = new HashMap<>();

	/** Матеріали виду (копія палітри народу з замінами). */
	static Palette palette(Culture c, Look l) {
		if (l.mat() == null)
			return c.palette();
		return CACHE.computeIfAbsent(c.id + "/" + l.name(), k -> {
			Palette p = c.palette().copy();
			l.mat().accept(p);
			return p;
		});
	}

	/** Вид хати на цій ділянці: від місця, а не від випадку — у кожному чанку той самий. null — звичайна хата. */
	@Nullable
	static Look pick(Culture c, BlockPos plotOrigin) {
		int k = Buildings.noise(plotOrigin.getX(), plotOrigin.getZ(), 41) % 4;
		return k == 0 ? null : looks(c)[k - 1];
	}

	// ================================================================== прибудови

	/** Усе, що виду належить ззовні; викликається, коли стіни, дах і вікна вже стоять. */
	static void dress(Builder b, Culture c, Palette p, Look l, Roof roof, int w, int d, int h, int dx, boolean roomy, RandomSource r) {
		if (l.has(GALLERY) && roomy) {
			porch(b, p, -2, w, h, dx, r);
			side(b, p, d, h);
		} else if (l.has(PORCH) && roomy)
			porch(b, p, -1, w, h, dx, r);
		if (l.has(SHED) && !l.has(GALLERY) && roomy)
			shed(b, c, p, d, h, r);
		if (l.has(CARVED))
			carved(b, p, roof, w, d, h);
		if (l.has(PAINT))
			paint(b, p, w, h);
		if (l.has(FLOWERS))
			flowers(b, w, r);
		if (l.has(TERRACE) && roof == Roof.FLAT)
			terrace(b, c, p, w, d, h);
	}

	/** Чи вид має свій ганок (тоді хата не ставить свого маленького піддашшя). */
	static boolean ownPorch(@Nullable Look l, boolean roomy) {
		return l != null && roomy && (l.has(PORCH) || l.has(GALLERY));
	}

	private static BlockState post(Palette p) {
		return Builder.axis(p.log, Direction.Axis.Y);
	}

	/** Ганок на всю ширину фасаду: стовпи, дощана підлога, піддашшя; лава й глечик. */
	private static void porch(Builder b, Palette p, int x0, int w, int h, int dx, RandomSource r) {
		int x1 = w;
		for (int x = x0; x <= x1; x++)
			for (int z = -2; z <= -1; z++) {
				if (x != dx)
					b.set(x, 0, z, p.planks);
				if (b.inChunk(x, h, z) && b.get(x, h, z).isAir())
					b.set(x, h, z, Builder.slab(p.planksSlab, true));
				if (z == -2 && b.inChunk(x, h + 1, z) && b.get(x, h + 1, z).isAir())
					b.set(x, h + 1, z, Builder.slab(p.roofSlab, false));
			}
		for (int x = x0; x <= x1; x++) {
			boolean edge = x == x0 || x == x1;
			if (!edge && (Math.floorMod(x - x0, 3) != 0 || Math.abs(x - dx) <= 1))
				continue;
			for (int y = 1; y < h; y++)
				b.set(x, y, -2, post(p));
			b.set(x, h, -2, p.planks);
		}
		// лава під вікном, біля неї глечик
		int bx = dx + 2 <= w - 2 ? w - 2 : 1;
		if (bx != dx && b.inChunk(bx, 1, -1) && !b.get(bx, 1, -1).is(Blocks.AIR) && !(b.get(bx, 1, -1).getBlock() instanceof net.minecraft.world.level.block.SlabBlock))
			return;
		b.set(bx, 1, -1, Builder.facing(s(DecorBlocks.LAVA), SOUTH));
		if (bx - 1 != dx)
			b.set(bx - 1, 1, -1, Builder.facing(VesselBlock.of(r.nextBoolean() ? PotteryForm.JUG : PotteryForm.MAKITRA), SOUTH));
	}

	/** Бічне піддашшя (галерея) вздовж лівої стіни. */
	private static void side(Builder b, Palette p, int d, int h) {
		for (int z = -2; z <= d; z++)
			for (int x = -2; x <= -1; x++) {
				b.set(x, 0, z, p.planks);
				if (b.inChunk(x, h, z) && b.get(x, h, z).isAir())
					b.set(x, h, z, Builder.slab(p.planksSlab, true));
				if (x == -2 && b.inChunk(x, h + 1, z) && b.get(x, h + 1, z).isAir())
					b.set(x, h + 1, z, Builder.slab(p.roofSlab, false));
			}
		for (int z = 1; z <= d; z += 3) {
			for (int y = 1; y < h; y++)
				b.set(-2, y, z, post(p));
			b.set(-2, h, z, p.planks);
		}
		for (int y = 1; y < h; y++)
			b.set(-2, y, d, post(p));
		b.set(-2, h, d, p.planks);
	}

	/** Повітка під лівою стіною: стовпи, піддашшя, дрова, сіно й господарське (сани, ступа, сушарка для риби). */
	private static void shed(Builder b, Culture c, Palette p, int d, int h, RandomSource r) {
		for (int z = 1; z <= d - 2; z++) {
			b.set(-2, h - 1, z, Builder.stairs(p.roofStairs, EAST, false));
			b.set(-1, h, z, Builder.slab(p.roofSlab, false));
			b.set(-1, 0, z, s(Blocks.PACKED_MUD));
		}
		for (int y = 1; y < h - 1; y++) {
			b.set(-2, y, 1, s(Blocks.SPRUCE_FENCE));
			b.set(-2, y, d - 2, s(Blocks.SPRUCE_FENCE));
		}
		// дрова кладкою
		for (int z = d - 3; z <= d - 2; z++)
			for (int y = 1; y <= Math.min(2, h - 1); y++)
				b.set(-1, y, z, Builder.axis(p.log, Direction.Axis.X));
		b.set(-1, 1, d - 4, s(Blocks.HAY_BLOCK));
		BlockState tool = switch (c) {
			case PODUNAVYA -> Builder.facing(s(DecorBlocks.SUSHYLKA), EAST);
			case NORD, HUTSUL, POLISSIA -> Builder.facing(s(DecorBlocks.SANI), SOUTH);
			case TATAR -> Builder.facing(s(DecorBlocks.MANGAL), EAST);
			default -> Builder.facing(s(net.mcreator.mythologyolenchik.home.HomeContent.leaningBroom), EAST);
		};
		if (d >= 6)
			b.set(-1, 1, 2, tool);
	}

	/** Коники на гребені: схрещені дошки над обома щипцями двосхилого даху. */
	private static void carved(Builder b, Palette p, Roof roof, int w, int d, int h) {
		if (roof != Roof.GABLE && roof != Roof.TURF)
			return;
		// дах gable(-1..w, -1..d): ряд k — на висоті h+1+k, схили сходяться посередині d
		for (int x : new int[] {-1, w}) {
			if (d % 2 == 1) {
				int k = (d + 1) / 2, zm = -1 + k, top = h + 1 + k;
				b.set(x, top, zm - 1, Builder.stairs(p.planksStairs, SOUTH, false));
				b.set(x, top, zm + 1, Builder.stairs(p.planksStairs, NORTH, false));
				b.set(x, top, zm, p.planks);
				b.set(x, top + 1, zm, s(Blocks.OAK_FENCE));
			} else {
				int k = d / 2, za = -1 + k, zb = za + 1, top = h + 1 + k;
				b.set(x, top + 1, za, Builder.stairs(p.planksStairs, SOUTH, false));
				b.set(x, top + 1, zb, Builder.stairs(p.planksStairs, NORTH, false));
			}
		}
	}

	/** Мальоване обрамлення вікон на фасаді: підвіконня й надвіконня іншою барвою. */
	private static void paint(Builder b, Palette p, int w, int h) {
		BlockState paint = p.stripe != null ? p.stripe : s(DecorBlocks.PAINTED_WALL);
		for (int x = 1; x < w - 1; x++) {
			if (!b.inChunk(x, 2, 0) || !b.get(x, 2, 0).is(p.window.getBlock()))
				continue;
			int top = 2;
			while (top + 1 <= h && b.get(x, top + 1, 0).is(p.window.getBlock()))
				top++;
			if (top + 1 <= h)
				b.set(x, top + 1, 0, paint);
			b.set(x, 1, 0, paint);
		}
	}

	private static final Block[] POTS = {Blocks.POTTED_POPPY, Blocks.POTTED_CORNFLOWER, Blocks.POTTED_DANDELION, Blocks.POTTED_RED_TULIP, Blocks.POTTED_OXEYE_DAISY,
			Blocks.POTTED_ALLIUM};

	/** Квіти в горщиках під кожним вікном фасаду. */
	private static void flowers(Builder b, int w, RandomSource r) {
		for (int x = 0; x < w; x++) {
			if (!b.inChunk(x, 2, 0) || !b.inChunk(x, 1, -1))
				continue;
			BlockState win = b.get(x, 2, 0);
			if (!(win.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock) && !win.is(Blocks.GLASS))
				continue;
			BlockState under = b.get(x, 1, -1);
			if (under.isAir() || under.getBlock() instanceof net.minecraft.world.level.block.SlabBlock)
				b.set(x, 1, -1, s(POTS[r.nextInt(POTS.length)]));
		}
	}

	/** Чардак: на пласкому даху — дерев'яні стовпці, навіс, килими, низькі перила. */
	private static void terrace(Builder b, Culture c, Palette p, int w, int d, int h) {
		int y0 = h + 2, sz = d - 2;
		BlockState fence = s(Blocks.DARK_OAK_FENCE);
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				boolean chimney = x == 1 && z == sz;
				if (chimney)
					continue;
				if (b.inChunk(x, y0, z) && b.get(x, y0, z).isAir())
					b.set(x, y0, z, Builder.facing(s(DecorBlocks.KYLYM), NORTH));
			}
		int[] xs = {0, w / 2, w - 1}, zs = {0, d - 1};
		for (int x : xs)
			for (int z : zs)
				for (int y = y0; y <= y0 + 2; y++)
					b.set(x, y, z, fence);
		for (int x = -1; x <= w; x++)
			for (int z = -1; z <= d; z++)
				if (!(x == 1 && z == sz))
					b.set(x, y0 + 3, z, Builder.slab(p.planksSlab, false));
		b.set(w / 2, y0 + 2, d / 2, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
	}
}
