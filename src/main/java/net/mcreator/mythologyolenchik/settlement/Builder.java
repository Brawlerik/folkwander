package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.ArrayList;

/**
 * Будує в локальних координатах будівлі: x — уздовж вулиці, z — углиб від вулиці, y — від підлоги.
 * Фасад (двері) дивиться на локальну північ (−z), тобто на вулицю. Блоки повертаються разом із будівлею.
 * Ставить лише в межах поточного чанка (структура будується по чанках), тож код будівлі мусить бути
 * детермінованим: та сама послідовність випадкових чисел у кожному чанку.
 */
public final class Builder {
	public final WorldGenLevel level;
	private final BoundingBox chunk;
	private final BlockPos origin;
	public final Direction facing;
	private final Rotation rot;
	private final int ox, oy, oz;
	private final List<BlockPos> placed;
	/** Найвища локальна висота (від підлоги ділянки), яку можна ставити, — для будівництва по етапах. */
	private final int[] limit;
	/** Блок у локальних координатах (стан — ще не повернутий за фасадом). */
	public record Rec(int x, int y, int z, BlockState state) {
	}
	/** Якщо не null — будівельник нічого не ставить, а лише записує сюди, що й де поставив би. */
	private List<Rec> rec;

	public Builder(WorldGenLevel level, BoundingBox chunk, BlockPos origin, Direction facing) {
		this(level, chunk, origin, facing, 0, 0, 0, new ArrayList<>(), new int[] {Integer.MAX_VALUE});
	}

	private Builder(WorldGenLevel level, BoundingBox chunk, BlockPos origin, Direction facing, int ox, int oy, int oz, List<BlockPos> placed, int[] limit) {
		this.level = level;
		this.chunk = chunk;
		this.origin = origin;
		this.facing = facing;
		this.rot = rotationFor(facing);
		this.ox = ox;
		this.oy = oy;
		this.oz = oz;
		this.placed = placed;
		this.limit = limit;
	}

	/** Не ставити вище локальної висоти y (рахується від підлоги ділянки). */
	public Builder limitY(int y) {
		limit[0] = y;
		return this;
	}

	/** Той самий будівельник, зсунутий у локальних координатах. */
	public Builder shift(int dx, int dy, int dz) {
		Builder c = new Builder(level, chunk, origin, facing, ox + dx, oy + dy, oz + dz, placed, limit);
		c.rec = rec;
		return c;
	}

	/** Той самий будівельник, що лише записує блоки (для споруд, які люди зводять і знімають на очах, блок за блоком). */
	public Builder recorder(List<Rec> out) {
		Builder c = shift(0, 0, 0);
		c.rec = out;
		return c;
	}

	public static Rotation rotationFor(Direction facing) {
		return switch (facing) {
			case EAST -> Rotation.CLOCKWISE_90;
			case SOUTH -> Rotation.CLOCKWISE_180;
			case WEST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	/** Світова позиція локальної точки (без зсуву shift) для будівлі з початком origin і фасадом facing. */
	public static BlockPos toWorld(BlockPos origin, Direction facing, int x, int y, int z) {
		return switch (facing) {
			case EAST -> origin.offset(-z, y, x);
			case SOUTH -> origin.offset(-x, y, -z);
			case WEST -> origin.offset(z, y, -x);
			default -> origin.offset(x, y, z);
		};
	}

	public BlockPos world(int x, int y, int z) {
		return toWorld(origin, facing, x + ox, y + oy, z + oz);
	}

	public boolean inChunk(int x, int y, int z) {
		return chunk.isInside(world(x, y, z));
	}

	/** Локальний напрямок → світовий. */
	public Direction dir(Direction local) {
		return rot.rotate(local);
	}

	// ------------------------------------------------------------------ ставити

	public void set(int x, int y, int z, BlockState s) {
		if (rec != null) {
			rec.add(new Rec(x + ox, y + oy, z + oz, s));
			return;
		}
		BlockPos p = world(x, y, z);
		if (!chunk.isInside(p) || y + oy > limit[0])
			return;
		level.setBlock(p, s.rotate(rot), 2);
		placed.add(p);
	}

	public BlockState get(int x, int y, int z) {
		return level.getBlockState(world(x, y, z));
	}

	public void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
		for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
			for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
				for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
					set(x, y, z, s);
	}

	public void air(int x1, int y1, int z1, int x2, int y2, int z2) {
		fill(x1, y1, z1, x2, y2, z2, Blocks.AIR.defaultBlockState());
	}

	/** Порожня коробка: стіни по периметру. */
	public void walls(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
		for (int y = y1; y <= y2; y++) {
			for (int x = x1; x <= x2; x++) {
				set(x, y, z1, s);
				set(x, y, z2, s);
			}
			for (int z = z1 + 1; z < z2; z++) {
				set(x1, y, z, s);
				set(x2, y, z, s);
			}
		}
	}

	/** Чи це природний блок (земля, камінь, пісок, сніг, рослини), який можна зрізати чи засипати. */
	public static boolean natural(BlockState s) {
		return s.isAir() || s.canBeReplaced() || s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL)
				|| s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE)
				|| s.is(BlockTags.COAL_ORES) || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES) || s.is(Blocks.CLAY) || s.is(Blocks.ICE)
				|| s.is(Blocks.PACKED_ICE) || s.is(Blocks.CALCITE) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.MUD) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)
				|| s.is(Blocks.SNOW) || s.is(Blocks.BAMBOO) || s.is(Blocks.CACTUS) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK);
	}

	/** Лід чи вода під верхом колонки (крізь шар снігу): на льоду нічого не ставимо й доріг не прокладаємо. */
	public static boolean icy(net.minecraft.world.level.LevelReader l, BlockPos top) {
		for (int k = 0; k < 3; k++) {
			BlockState s = l.getBlockState(top.below(k));
			if (s.is(BlockTags.ICE) || !s.getFluidState().isEmpty())
				return true;
			if (!s.isAir() && !s.canBeReplaced() && !s.is(Blocks.SNOW))
				return false;
		}
		return false;
	}

	/** Те саме для локальної клітинки ділянки. */
	public boolean icyAt(int x, int y, int z) {
		return icy(level, world(x, y, z));
	}

	/** Засипати під (x, top, z) униз, поки не трапиться твердий ґрунт. */
	public void foundation(int x, int top, int z, BlockState s) {
		for (int y = top; y > top - 32; y--) {
			BlockPos p = world(x, y, z);
			if (!chunk.isInside(p))
				return;
			BlockState cur = level.getBlockState(p);
			if (!cur.isAir() && !cur.canBeReplaced() && cur.getFluidState().isEmpty() && y < top)
				return;
			set(x, y, z, s);
		}
	}

	/** Прибрати природні блоки над (x, from, z) до висоти to. */
	public void clearNatural(int x, int from, int to, int z) {
		for (int y = from; y <= to; y++) {
			BlockPos p = world(x, y, z);
			if (!chunk.isInside(p))
				return;
			BlockState cur = level.getBlockState(p);
			if (!cur.isAir() && natural(cur))
				set(x, y, z, Blocks.AIR.defaultBlockState());
		}
	}

	/** Висота природної землі в локальній колонці (y верхнього твердого блока відносно підлоги; дерева й трава не рахуються). */
	public int ground(int x, int z) {
		BlockPos p = world(x, 0, z);
		return realGround(level, p.getX(), p.getZ()) - p.getY();
	}

	/** Частина дерева (стовбур, крона, грибна шапка, ліана, вулик) — не земля. */
	public static boolean tree(BlockState s) {
		return s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK)
				|| s.is(Blocks.VINE) || s.is(Blocks.BEE_NEST) || s.is(Blocks.COCOA) || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.MOSS_CARPET);
	}

	/** Справжня земля у світовій колонці: перший згори твердий блок, що не є деревом, рослиною чи рідиною. */
	public static int realGround(net.minecraft.world.level.LevelAccessor l, int x, int z) {
		// у живому світі — жива карта висот: _WG там не оновлюється після перебудов і бреше про верх колонки
		boolean live = l instanceof net.minecraft.world.level.Level;
		int top = l.getHeight(live ? net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE : net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, top, z);
		for (int y = top; y > top - 48 && y > l.getMinBuildHeight(); y--) {
			BlockState s = l.getBlockState(m.setY(y));
			if (s.isAir() || tree(s) || !s.getFluidState().isEmpty() || (s.canBeReplaced() && !s.is(Blocks.SNOW)))
				continue;
			return y;
		}
		return l.getHeight(live ? net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR : net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
	}

	/** Прибрати дерева в колонці (з from до to): стовбури — якщо logs, крону — завжди (крім посадженого листя). */
	/** Колоди, з'єднані між собою, хоч десь торкаються збудованого (дошки, камінь підмурку, скло, двері) — це будова. */
	private boolean builtLog(BlockPos start) {
		java.util.ArrayDeque<BlockPos> q = new java.util.ArrayDeque<>();
		java.util.Set<Long> seen = new java.util.HashSet<>();
		q.add(start);
		while (!q.isEmpty() && seen.size() < 300) {
			BlockPos p = q.poll();
			if (!seen.add(p.asLong()) || !chunk.isInside(p))
				continue;
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				if (!chunk.isInside(n))
					continue;
				BlockState s = level.getBlockState(n);
				if (s.is(BlockTags.LOGS)) {
					if (Math.abs(n.getX() - start.getX()) <= 12 && Math.abs(n.getZ() - start.getZ()) <= 12 && Math.abs(n.getY() - start.getY()) <= 16)
						q.add(n);
					continue;
				}
				if (s.isAir() || !s.getFluidState().isEmpty() || natural(s) || tree(s) || s.is(Blocks.SNOW) || s.is(Blocks.DIRT_PATH) || s.is(BlockTags.FLOWERS)
						|| s.getBlock() instanceof net.minecraft.world.level.block.BushBlock)
					continue;
				return true;
			}
		}
		return false;
	}

	public void clearTrees(int x, int z, int from, int to, boolean logs) {
		for (int y = from; y <= to; y++) {
			BlockPos p = world(x, y, z);
			if (!chunk.isInside(p))
				return;
			BlockState cur = level.getBlockState(p);
			if (cur.isAir() || !tree(cur))
				continue;
			if (!logs && cur.is(BlockTags.LOGS))
				continue;
			// колода зрубу сусідньої хати (стіна, вугол, балка) — не дерево: вона з'єднана з дошками, підмурком, вікном
			if (cur.is(BlockTags.LOGS) && builtLog(p))
				continue;
			if (!logs && cur.hasProperty(BlockStateProperties.PERSISTENT) && cur.getValue(BlockStateProperties.PERSISTENT))
				continue;
			set(x, y, z, Blocks.AIR.defaultBlockState());
		}
	}

	// ------------------------------------------------------------------ готові деталі

	public static BlockState stairs(BlockState base, Direction facing, boolean top) {
		return base.setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM).setValue(StairBlock.SHAPE, StairsShape.STRAIGHT);
	}

	public static BlockState slab(BlockState base, boolean top) {
		return base.setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
	}

	public static BlockState axis(BlockState log, Direction.Axis a) {
		return log.hasProperty(RotatedPillarBlock.AXIS) ? log.setValue(RotatedPillarBlock.AXIS, a) : log;
	}

	public static BlockState facing(BlockState s, Direction d) {
		if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
			return s.setValue(BlockStateProperties.HORIZONTAL_FACING, d);
		if (s.hasProperty(BlockStateProperties.FACING))
			return s.setValue(BlockStateProperties.FACING, d);
		return s;
	}

	/** Двері (дві половини); facing — куди дивляться, коли зачинені. */
	public void door(int x, int y, int z, BlockState door, Direction facing) {
		BlockState d = door.setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, false);
		set(x, y, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		set(x, y + 1, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	/** Ліжко: ноги в (x,z), голова — у напрямку head. */
	public void bed(int x, int y, int z, BlockState bed, Direction head) {
		BlockState b = bed.setValue(BedBlock.FACING, head);
		set(x, y, z, b.setValue(BedBlock.PART, BedPart.FOOT));
		set(x + head.getStepX(), y, z + head.getStepZ(), b.setValue(BedBlock.PART, BedPart.HEAD));
	}

	public void tall(int x, int y, int z, BlockState plant) {
		set(x, y, z, plant.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
		set(x, y + 1, z, plant.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
	}

	public void gate(int x, int y, int z, BlockState gate, Direction facing) {
		set(x, y, z, gate.hasProperty(FenceGateBlock.FACING) ? gate.setValue(FenceGateBlock.FACING, facing) : gate);
	}

	/** Відчинена віконниця, що прилягає до стіни позаду (стіна — у напрямку wall від віконниці). */
	public void shutter(int x, int y, int z, BlockState trapdoor, Direction wall) {
		set(x, y, z, trapdoor.setValue(TrapDoorBlock.FACING, wall.getOpposite()).setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.HALF, Half.BOTTOM));
	}

	/** Скриня з лутом. Випадковість — від позиції, щоб не збивати послідовність будівлі (скриня є лише в одному чанку). */
	/** Будь-яке сховище з таблицею здобичі (скриня, бочка). */
	public void container(int x, int y, int z, BlockState st, String loot) {
		set(x, y, z, st);
		BlockPos p = world(x, y, z);
		if (chunk.isInside(p))
			RandomizableContainerBlockEntity.setLootTable(level, RandomSource.create(p.asLong()), p, new ResourceLocation(loot));
	}

	public void chest(int x, int y, int z, Direction facing, String loot) {
		set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
		BlockPos p = world(x, y, z);
		if (chunk.isInside(p))
			RandomizableContainerBlockEntity.setLootTable(level, RandomSource.create(p.asLong()), p, new ResourceLocation(loot));
	}

	/** Дерево з листям (сад): стовбур height, крона радіуса 2. */
	public void tree(int x, int y, int z, BlockState log, BlockState leaves, int height, RandomSource rnd) {
		BlockState lv = leaves.hasProperty(BlockStateProperties.PERSISTENT) ? leaves.setValue(BlockStateProperties.PERSISTENT, true) : leaves;
		for (int dy = -1; dy <= 1; dy++)
			for (int dx = -2; dx <= 2; dx++)
				for (int dz = -2; dz <= 2; dz++) {
					int r = Math.abs(dx) + Math.abs(dz) + (dy > 0 ? 1 : 0);
					if (r <= 3 && !(r == 3 && rnd.nextInt(3) == 0))
						set(x + dx, y + height + dy, z + dz, lv.hasProperty(BlockStateProperties.DISTANCE)
								? lv.setValue(BlockStateProperties.DISTANCE, Math.max(1, Math.min(6, Math.abs(dx) + Math.abs(dz) + Math.max(0, dy)))) : lv);
				}
		set(x, y + height + 2, z, lv.hasProperty(BlockStateProperties.DISTANCE) ? lv.setValue(BlockStateProperties.DISTANCE, 2) : lv);
		for (int i = 0; i < height + 1; i++)
			set(x, y + i, z, axis(log, Direction.Axis.Y));
	}

	// ------------------------------------------------------------------ завершення

	/**
	 * Після будівництва в чанку: оновити форми блоків, що з'єднуються із сусідами (паркани, шибки, сходи, стіни),
	 * бо при генерації світу оновлень немає. Ліжка, двері й високі рослини не чіпаємо — їхні половини можуть бути в різних чанках.
	 */
	public void finish() {
		if (level instanceof net.minecraft.server.level.ServerLevel l) {
			java.util.Set<Long> changed = new java.util.HashSet<>();
			for (BlockPos p : placed)
				if (changed.add(net.minecraft.world.level.ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4)))
					Trees.invalidate(l, new net.minecraft.world.level.ChunkPos(p));
		}
		for (BlockPos p : placed)
			unfloat(level, p, chunk);
		for (BlockPos p : placed) {
			update(p);
			if (onChunkEdge(p))
				for (Direction d : Direction.Plane.HORIZONTAL) {
					BlockPos n = p.relative(d);
					if (!chunk.isInside(n))
						update(n);
				}
		}
		placed.clear();
	}

	/** Трава, квіти, сніг — те, що росте на землі й без неї висить у повітрі. Посіви й гриби не чіпаємо (їм треба світла, а його при генерації ще нема). */
	private static boolean groundPlant(BlockState s) {
		return s.is(BlockTags.REPLACEABLE_BY_TREES) && !s.is(BlockTags.LEAVES) && s.getFluidState().isEmpty() || s.is(BlockTags.SMALL_FLOWERS) || s.is(BlockTags.TALL_FLOWERS)
				|| s.is(Blocks.SNOW) || s.getBlock() instanceof DoublePlantBlock;
	}

	/**
	 * Під травою зрізали землю (вулиця, підмурок, стежка) — трава висіла в повітрі: світ при генерації не оновлює
	 * сусідів. Прибираємо рослини над поставленим блоком, які тепер не можуть там рости, і половинку високої трави,
	 * що лишилась без пари.
	 */
	public static void unfloat(net.minecraft.world.level.LevelAccessor level, BlockPos p, BoundingBox box) {
		for (int k = 1; k <= 2; k++) {
			BlockPos q = p.above(k);
			if (!box.isInside(q))
				return;
			BlockState s = level.getBlockState(q);
			if (!groundPlant(s) || s.canSurvive(level, q))
				return;
			level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
		}
		BlockPos d = p.below();
		if (box.isInside(d)) {
			BlockState s = level.getBlockState(d);
			BlockState here = level.getBlockState(p);
			if (s.getBlock() instanceof DoublePlantBlock && s.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER && !here.is(s.getBlock()))
				level.setBlock(d, Blocks.AIR.defaultBlockState(), 2 | 16);
		}
	}

	private boolean onChunkEdge(BlockPos p) {
		return p.getX() == chunk.minX() || p.getX() == chunk.maxX() || p.getZ() == chunk.minZ() || p.getZ() == chunk.maxZ();
	}

	private void update(BlockPos p) {
		BlockState s = level.getBlockState(p);
		if (s.isAir() || s.getBlock() instanceof BedBlock || s.getBlock() instanceof DoorBlock || s.getBlock() instanceof DoublePlantBlock || !s.getFluidState().isEmpty())
			return;
		Block k = s.getBlock();
		if (!(k instanceof net.minecraft.world.level.block.FenceBlock || k instanceof net.minecraft.world.level.block.WallBlock || k instanceof StairBlock
				|| k instanceof net.minecraft.world.level.block.IronBarsBlock || k instanceof FenceGateBlock || k instanceof net.mcreator.mythologyolenchik.decor.CrossBlock))
			return;
		BlockState n = Block.updateFromNeighbourShapes(s, level, p);
		if (n != s && !n.isAir())
			level.setBlock(p, n, 2 | 16);
	}
}
