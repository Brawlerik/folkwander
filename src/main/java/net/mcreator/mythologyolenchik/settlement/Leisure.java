package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity.Plan;

/**
 * Вільний час за вдачею, погодою й порою: на лавці під хатою, біля вікна, з вишиванням чи кужелем, біля печі вечерю
 * варити, пройтися селом, на майдан до гурту, побожні — до церкви. Вибір сталий щогодини (жодного смикання між ділами),
 * у дощ — у хаті, у грозу боязкі й забобонні хрестяться в кутку. Ледачі часом і серед роботи присядуть «на хвилинку».
 */
final class Leisure {
	private Leisure() {
	}

	static Plan p(BlockPos pos, int act, float speed, net.minecraft.world.item.Item hand, boolean sit) {
		return new Plan(pos, act, speed, hand, sit, false);
	}

	/** Сталий жереб на годину (0..99). */
	static int roll(SettlerEntity e, long day, int h, int salt) {
		return Scenes.rollFor(e.getUUID(), day * 24 + h, 300 + salt);
	}

	// ------------------------------------------------------------------ місця в хаті й біля неї (з кешем)

	private static final Map<Long, List<BlockPos>> WINDOWS = new HashMap<>(), STOVES = new HashMap<>(), WHEELS = new HashMap<>();
	private static final Map<Long, BlockPos> BENCH = new HashMap<>();

	private static long key(Building b) {
		return b.door().asLong() * 31 + b.type().ordinal();
	}

	/** Де стати, щоб визирати у вікно: підлога всередині хати перед шибкою. */
	static List<BlockPos> windows(ServerLevel l, Building b) {
		List<BlockPos> c = WINDOWS.get(key(b));
		if (c != null)
			return c;
		c = new ArrayList<>();
		BoundingBox box = b.box();
		for (int y = box.minY(); y <= Math.min(box.maxY(), box.minY() + 6); y++)
			for (int x = box.minX(); x <= box.maxX(); x++)
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					BlockPos q = new BlockPos(x, y, z);
					BlockState s = l.getBlockState(q);
					if (!s.is(net.minecraftforge.common.Tags.Blocks.GLASS_PANES) && !s.is(net.minecraftforge.common.Tags.Blocks.GLASS))
						continue;
					for (Direction d : Direction.Plane.HORIZONTAL) {
						BlockPos in = q.relative(d).below();
						if (box.isInside(in.relative(d)) && l.getBlockState(in).getCollisionShape(l, in).isEmpty() && l.getBlockState(in.above()).getCollisionShape(l, in.above()).isEmpty()
								&& l.getBlockState(in.below()).isSolid() && insideHouse(l, in)) {
							c.add(in);
							break;
						}
					}
				}
		if (WINDOWS.size() > 600)
			WINDOWS.clear();
		WINDOWS.put(key(b), c);
		return c;
	}

	/** Під дахом (над головою щось є) — отже, всередині, а не надворі під вікном. */
	static boolean insideHouse(ServerLevel l, BlockPos p) {
		for (int dy = 2; dy < 7; dy++)
			if (!l.getBlockState(p.above(dy)).isAir())
				return true;
		return false;
	}

	/** Перед якими блоками стати (піч, прядка): клітинка підлоги перед ними. */
	static List<BlockPos> before(ServerLevel l, Building b, Map<Long, List<BlockPos>> cache, Block... what) {
		List<BlockPos> c = cache.get(key(b));
		if (c != null)
			return c;
		c = new ArrayList<>();
		BoundingBox box = b.box();
		for (int y = box.minY(); y <= Math.min(box.maxY(), box.minY() + 5); y++)
			for (int x = box.minX(); x <= box.maxX(); x++)
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					BlockPos q = new BlockPos(x, y, z);
					Block bl = l.getBlockState(q).getBlock();
					boolean hit = false;
					for (Block w : what)
						hit |= bl == w;
					if (!hit)
						continue;
					for (Direction d : Direction.Plane.HORIZONTAL) {
						BlockPos in = q.relative(d);
						if (box.isInside(in) && l.getBlockState(in).getCollisionShape(l, in).isEmpty() && l.getBlockState(in.above()).getCollisionShape(l, in.above()).isEmpty()
								&& l.getBlockState(in.below()).isSolid()) {
							c.add(in);
							break;
						}
					}
				}
		if (cache.size() > 600)
			cache.clear();
		cache.put(key(b), c);
		return c;
	}

	static List<BlockPos> stoves(ServerLevel l, Building b) {
		return before(l, b, STOVES, DecorBlocks.PICH_CHELO);
	}

	static List<BlockPos> wheels(ServerLevel l, Building b) {
		return before(l, b, WHEELS, DecorBlocks.PRYADKA, DecorBlocks.KROSNA);
	}

	/** Лава під хатою (біля ґанку), якщо є; інакше — null. */
	@Nullable
	static BlockPos porchBench(ServerLevel l, Settlement s, Building b) {
		long k = key(b);
		if (BENCH.containsKey(k))
			return BENCH.get(k);
		BlockPos porch = Village.porch(b, s.culture), found = null;
		for (int dy = -1; dy <= 1 && found == null; dy++)
			for (int dx = -4; dx <= 4 && found == null; dx++)
				for (int dz = -4; dz <= 4 && found == null; dz++) {
					BlockPos q = porch.offset(dx, dy, dz);
					if (l.getBlockState(q).getBlock() == DecorBlocks.LAVA)
						found = q;
				}
		if (BENCH.size() > 600)
			BENCH.clear();
		BENCH.put(k, found);
		return found;
	}

	static void forget(Building b) {
		long k = key(b);
		WINDOWS.remove(k);
		STOVES.remove(k);
		WHEELS.remove(k);
		BENCH.remove(k);
		SHADE.remove(k);
	}

	// ------------------------------------------------------------------ вибір

	/** Гроза: боязкі й забобонні — у кут хати, хрестяться; решта — сидить у хаті. null — грози нема. */
	@Nullable
	static Plan storm(SettlerEntity e, ServerLevel l, BlockPos inside) {
		if (!l.isThundering())
			return null;
		if (Folk.has(e, Folk.COWARD) || Folk.has(e, Folk.SUPERSTITIOUS) || e.child())
			return p(inside, SettlerEntity.FEAR, 1.1F, Items.AIR, false);
		return null;
	}

	/** У хаті (дощ, пізній вечір): біля вікна, з вишиванням чи кужелем, коло печі, або просто посидіти. */
	static Plan indoor(SettlerEntity e, Settlement s, ServerLevel l, Building hb, BlockPos inside, long day, int h) {
		int r = roll(e, day, h, 1);
		List<BlockPos> win = windows(l, hb);
		if (e.female() && !e.child()) {
			List<BlockPos> wh = wheels(l, hb);
			if (r < 30 && !wh.isEmpty())
				return p(wh.get(Math.floorMod(e.getId(), wh.size())), SettlerEntity.SPIN, 0.7F, Items.STRING, false);
			if (r < 60)
				return p(inside, SettlerEntity.EMBROIDER, 0.7F, Items.WHITE_WOOL, true);
			List<BlockPos> st = stoves(l, hb);
			if (r < 75 && !st.isEmpty() && h >= 16)
				return p(st.get(0), SettlerEntity.COOK, 0.7F, Items.BOWL, false);
		} else if (!e.child() && r < 30)
			return p(inside, SettlerEntity.WORK, 0.7F, Items.STICK, true); // ладнає щось у руках: ложку стругає, постоли латає
		if (r < 85 && !win.isEmpty())
			return p(win.get(Math.floorMod(e.getId() + (int) day, win.size())), SettlerEntity.WINDOW, 0.7F, Items.AIR, false);
		return p(inside, SettlerEntity.SIT, 0.7F, Items.AIR, true);
	}

	/** Святковий ранок по службі: у неділю не прядуть і не шиють — сидять, визирають у вікно, читають (піп, дяк). */
	static Plan indoorRest(SettlerEntity e, Settlement s, ServerLevel l, Building hb, BlockPos inside, long day, int h) {
		List<BlockPos> win = windows(l, hb);
		int r = roll(e, day, h, 5);
		if (r < 35 && !win.isEmpty())
			return p(win.get(Math.floorMod(e.getId(), win.size())), SettlerEntity.WINDOW, 0.7F, Items.AIR, false);
		BlockPos bench = porchBench(l, s, hb);
		if (r < 65 && bench != null && !l.isRaining())
			return p(bench, SettlerEntity.TALK, 0.7F, Items.AIR, true);
		return p(inside, SettlerEntity.SIT, 0.7F, Items.AIR, true);
	}

	/**
	 * Вечір по роботі (17–21), коли нема ні справи, ні гулянки: за вдачею. Товариський — до гурту на майдан; самітник —
	 * на свою лавку чи у вікно; побожний — до церкви; ще пройтися селом; хазяйки — вечерю варити. Сімейна вечеря — усі разом.
	 */
	@Nullable
	static Plan evening(SettlerEntity e, Settlement s, ServerLevel l, Building hb, BlockPos inside, BlockPos table, long day, int h, int seed) {
		if (e.child() || e.elder() && h >= 20)
			return null;
		// сімейна вечеря о 19-й: уся хата разом (жереб на хату, а не на людину — щоб сіли всі)
		if (h == 19 && Village.isHouse(hb.type()) && Scenes.roll(hb.seed(), day, 77) % 100 < 45)
			return p(table, SettlerEntity.EAT, 0.8F, Items.BREAD, true);
		int r = roll(e, day, h, 2);
		boolean sociable = Folk.has(e, Folk.SOCIABLE) || Folk.has(e, Folk.GOSSIP), loner = Folk.has(e, Folk.LONER) || Folk.has(e, Folk.RESERVED);
		if (e.female() && h == 18 && r < 35) {
			List<BlockPos> st = stoves(l, hb);
			if (!st.isEmpty())
				return p(st.get(0), SettlerEntity.COOK, 0.75F, Items.BOWL, false);
		}
		if (Folk.has(e, Folk.PIOUS) && r < 25) {
			int shrine = s.find(BuildingType.SHRINE);
			if (shrine >= 0)
				return p(Village.congregation(s.buildings.get(shrine), s.culture, seed), SettlerEntity.PRAY, 0.75F, Items.AIR, false);
		}
		// вечірнє вогнище на вигоні: молодь, балакучі й ті, хто любить пісню, — колом біля вогню
		BlockPos fire = Bonfire.at(s);
		if (fire != null && h >= 20 && !e.elder() && (sociable || Folk.has(e, Folk.ROMANTIC) || !loner && r % 3 == 0)) {
			int k = roll(e, day, h, 5);
			return p(Bonfire.seat(fire, e), k < 30 ? SettlerEntity.SING : SettlerEntity.TALK, 0.8F, Items.AIR, true);
		}
		if (sociable && r < 60)
			return null; // на майдан до гурту — як і було
		if (loner || r < 45) {
			BlockPos bench = porchBench(l, s, hb);
			int k = roll(e, day, h, 3);
			if (bench != null && k < 55)
				return p(bench, SettlerEntity.TALK, 0.7F, Items.AIR, true);
			List<BlockPos> win = windows(l, hb);
			if (k < 75 && !win.isEmpty())
				return p(win.get(Math.floorMod(e.getId(), win.size())), SettlerEntity.WINDOW, 0.7F, Items.AIR, false);
			// постояти на ґанку, подивитися на перехожих
			return p(Village.porch(hb, s.culture), SettlerEntity.IDLE, 0.7F, Items.AIR, false);
		}
		if (r < 70)
			return stroll(e, s, l, day, h);
		return null;
	}

	/** Пройтися селом без мети: від місця до місця, неквапом, кожні чверть години — нова точка. */
	static Plan stroll(SettlerEntity e, Settlement s, ServerLevel l, long day, int h) {
		int step = (int) (l.getDayTime() % 1000 / 250);
		int k = Scenes.rollFor(e.getUUID(), day * 100 + h * 4 + step, 333);
		double a = k / 100.0 * Math.PI * 2;
		int rr = 6 + k % Math.max(1, s.radius - 10);
		BlockPos q = s.square().offset((int) (Math.cos(a) * rr), 0, (int) (Math.sin(a) * rr));
		q = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q);
		return p(q, SettlerEntity.IDLE, 0.5F, Items.AIR, false); // дід — із ціпком (CaneLayer)
	}

	/** Старі вдень: на лавці під хатою, на майдані з такими ж, біля вікна, баба — вишиває, дід — на призьбі майструє. */
	static Plan elder(SettlerEntity e, Settlement s, ServerLevel l, Building hb, BlockPos inside, long day, int h, int seed) {
		int k = Math.floorMod(seed + h / 3, 5);
		if (l.isRaining())
			return indoor(e, s, l, hb, inside, day, h);
		BlockPos bench = porchBench(l, s, hb);
		return switch (k) {
			case 0 -> p(Village.squareSeat(s, seed), SettlerEntity.TALK, 0.6F, Items.AIR, true);
			case 1 -> bench != null ? p(bench, SettlerEntity.TALK, 0.6F, Items.AIR, true) : p(inside, SettlerEntity.SIT, 0.6F, Items.AIR, true);
			case 2 -> e.female() ? p(bench != null ? bench : inside, SettlerEntity.EMBROIDER, 0.6F, Items.WHITE_WOOL, true)
					: p(Village.yard(hb), h < 10 ? SettlerEntity.CHORES : SettlerEntity.WORK, 0.6F, Items.STICK, false);
			case 3 -> {
				List<BlockPos> win = windows(l, hb);
				yield win.isEmpty() ? p(inside, SettlerEntity.SIT, 0.6F, Items.AIR, true) : p(win.get(Math.floorMod(seed, win.size())), SettlerEntity.WINDOW, 0.6F, Items.AIR, false);
			}
			default -> p(Village.yard(hb), SettlerEntity.IDLE, 0.6F, Items.AIR, false);
		};
	}

	/** Ледачий серед роботи: година-друга «перепочити» на лавці (не щодня). null — працює. */
	@Nullable
	static Plan slack(SettlerEntity e, Settlement s, ServerLevel l, Building hb, BlockPos inside, long day, int h) {
		if (!Folk.has(e, Folk.LAZY) || h < 10 || roll(e, day, h, 4) >= 22)
			return null;
		BlockPos bench = porchBench(l, s, hb);
		return bench != null ? p(bench, SettlerEntity.SIT, 0.5F, Items.AIR, true) : p(Village.porch(hb, s.culture), SettlerEntity.IDLE, 0.5F, Items.AIR, false);
	}

	/** Спека (літо чи жаркий край, ясно, полудень): хто не дуже ретельний — обідає й перечікує в холодку під деревом. */
	@Nullable
	static Plan heat(SettlerEntity e, Settlement s, ServerLevel l, Building hb, long day, int h) {
		if (h < 12 || h > 13 || l.isRaining() || Folk.has(e, Folk.DILIGENT) && h == 13)
			return null;
		int d = Village.dayOfYear(l);
		boolean hot = d >= 8 && d <= 16 || l.getBiome(s.square()).value().getBaseTemperature() >= 1.0F;
		if (!hot || roll(e, day, h, 6) >= (Folk.has(e, Folk.LAZY) ? 85 : 55))
			return null;
		BlockPos sh = shade(l, hb, Village.yard(hb));
		if (sh == null)
			return p(Village.porch(hb, s.culture), SettlerEntity.SIT, 0.6F, Items.AIR, true);
		return p(sh, h == 12 ? SettlerEntity.EAT : SettlerEntity.SIT, 0.6F, h == 12 ? Items.BREAD : Items.AIR, true);
	}

	private static final Map<Long, BlockPos> SHADE = new HashMap<>();

	/** Холодок: земля під кроною (листя 2–7 блоків над головою) неподалік двору. */
	@Nullable
	static BlockPos shade(ServerLevel l, Building b, BlockPos from) {
		long k = key(b);
		if (SHADE.containsKey(k))
			return SHADE.get(k);
		BlockPos best = null;
		double bd = 1e9;
		for (int dx = -12; dx <= 12; dx += 2)
			for (int dz = -12; dz <= 12; dz += 2) {
				BlockPos g = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, from.offset(dx, 0, dz));
				if (Math.abs(g.getY() - from.getY()) > 3 || !l.getBlockState(g).isAir() || !l.getBlockState(g.above()).isAir() || !l.getFluidState(g.below()).isEmpty())
					continue;
				boolean leaves = false;
				for (int y = 2; y <= 7 && !leaves; y++)
					leaves = l.getBlockState(g.above(y)).is(net.minecraft.tags.BlockTags.LEAVES);
				double dd = dx * dx + dz * dz;
				if (leaves && dd < bd) {
					bd = dd;
					best = g;
				}
			}
		if (SHADE.size() > 600)
			SHADE.clear();
		SHADE.put(k, best);
		return best;
	}

	/** Повернутися лицем до вікна чи печі (коли вже на місці). */
	static void face(SettlerEntity e, int act) {
		Block want = null;
		BlockPos at = e.blockPosition();
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos q = at.relative(d);
			BlockState s = act == SettlerEntity.WINDOW ? e.level().getBlockState(q.above()) : e.level().getBlockState(q);
			boolean ok = act == SettlerEntity.WINDOW ? s.is(net.minecraftforge.common.Tags.Blocks.GLASS_PANES) || s.is(net.minecraftforge.common.Tags.Blocks.GLASS)
					: act == SettlerEntity.COOK ? s.getBlock() == DecorBlocks.PICH_CHELO || s.getBlock() == DecorBlocks.PICH
							: act == SettlerEntity.WORK ? s.is(net.minecraft.world.level.block.Blocks.SPRUCE_SLAB) || s.is(net.minecraft.world.level.block.Blocks.BAMBOO_BLOCK)
									|| s.is(net.minecraft.world.level.block.Blocks.COMPOSTER)
							: s.getBlock() == DecorBlocks.PRYADKA || s.getBlock() == DecorBlocks.KROSNA;
			if (ok) {
				float yr = d.toYRot();
				e.setYRot(yr);
				e.yBodyRot = yr;
				e.yHeadRot = Mth.wrapDegrees(yr);
				return;
			}
		}
	}

	/** Чи це сидяча хатня справа, якій треба місце біля речі (а не лава). */
	static boolean faces(int act) {
		return act == SettlerEntity.WINDOW || act == SettlerEntity.COOK || act == SettlerEntity.SPIN;
	}

	static net.minecraft.world.item.Item broom() {
		return HomeContent.broom;
	}
}
