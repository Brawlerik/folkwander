package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Де хто спить. Спальні місця — справжні: ліжка в хаті й піч (на черені — одна людина). Кожен житель має своє
 * місце, двоє на одне не лягають. На піч — старі й діти (як і було заведено), дорослі — на ліжка. Коли в хаті людей
 * більше, ніж місць, господар ставить ще одне ліжко (піл) під стіною; квартиранти (коваль, піп, мірошник...) — у вільні
 * місця по хатах. На підлогу — лише коли вже ніде.
 */
public final class Sleep {
	private Sleep() {
	}

	private record Places(List<BlockPos> beds, @Nullable BlockPos stove, List<BlockPos> benches) {
		int size() {
			return beds.size() + (stove == null ? 0 : 1) + benches.size();
		}
	}

	private static final class Plan {
		long day = Long.MIN_VALUE;
		int residents = -1;
		long loaded = -1;
		final Map<UUID, BlockPos> spot = new HashMap<>();
	}

	private static final Map<Integer, Plan> PLANS = new HashMap<>();
	private static final Set<Long> STOVES = new HashSet<>();
	/** Куди від цього місця (піч, лава) лягає тіло — у вільну сусідню клітинку з опорою, а не в стіну. */
	private static final Map<Long, Direction> LIE = new HashMap<>();

	/** У який бік від місця простягнеться тіло (null — ліжко чи невідомо). */
	@Nullable
	public static Direction lieDir(BlockPos p) {
		return LIE.get(p.asLong());
	}

	/** Чи це спання на лаві (лягають на дошку, а не на підлогу). */
	public static boolean isBench(ServerLevel l, BlockPos p) {
		return l.getBlockState(p).getBlock() == DecorBlocks.LAVA;
	}

	/** Чи це місце на печі (туди залазять, а не заходять). */
	public static boolean isStove(BlockPos p) {
		return STOVES.contains(p.asLong());
	}

	/** Де сьогодні спить житель; null — нема даних (тоді як раніше). */
	@Nullable
	public static BlockPos spot(ServerLevel l, Settlement s, SettlerEntity e) {
		Plan p = PLANS.computeIfAbsent(s.id, k -> new Plan());
		long day = Village.day(l);
		int alive = 0;
		for (Resident r : s.residents)
			if (!r.dead)
				alive++;
		// які хати зараз завантажені: як змінилось — розподілити наново (раніше бралося раз на добу, і хто
		// жив у ще не завантаженій хаті, лягав де прийдеться — на підлогу, у стіну)
		long loaded = 17;
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (Village.isHome(b.type()) && l.isLoaded(b.local(b.hx(), 1, b.hz())))
				loaded = loaded * 31 + i;
		}
		if (p.day != day || p.residents != alive || p.loaded != loaded) {
			assign(l, s, p);
			p.day = day;
			p.residents = alive;
			p.loaded = loaded;
		}
		return p.spot.get(e.getUUID());
	}

	/** Скільки людей може спати в хаті (для народжень і новоселів). */
	public static int capacity(ServerLevel l, Settlement s, int house) {
		Building b = s.building(house);
		return b == null ? 0 : places(l, b, s.culture).size();
	}

	private static void assign(ServerLevel l, Settlement s, Plan plan) {
		plan.spot.clear();
		Map<Integer, Places> houses = new HashMap<>();
		Map<Integer, Integer> bedUsed = new HashMap<>();
		Set<Integer> stoveUsed = new HashSet<>();
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (Village.isHome(b.type()) && b.type() != BuildingType.PUSTKA && !Village.townHall(b) && s.populated.contains(i) && l.isLoaded(b.local(b.hx(), 1, b.hz())))
				houses.put(i, places(l, b, s.culture));
		}
		List<Resident> lodgers = new ArrayList<>();
		Map<Integer, List<Resident>> byHome = new HashMap<>();
		for (Resident r : s.residents) {
			if (r.dead || r.uuid == null)
				continue;
			Building hb = s.building(r.home);
			if (hb != null && Inns.is(hb))
				continue; // корчма має свої постелі
			if (houses.containsKey(r.home))
				byHome.computeIfAbsent(r.home, k -> new ArrayList<>()).add(r);
			else if (hb != null && Village.isHome(hb.type()) && hb.type() != BuildingType.PUSTKA && !Village.townHall(hb))
				continue; // своя хата ще не завантажена — не переселяти його кудись, дочекаємось
			else
				lodgers.add(r);
		}
		for (Map.Entry<Integer, List<Resident>> en : byHome.entrySet()) {
			int h = en.getKey();
			List<Resident> rs = en.getValue();
			// старі й діти — на піч, дорослі — на ліжка
			rs.sort(Comparator.comparingInt(r -> r.elder ? 0 : r.child ? 2 : 1));
			Places pl = houses.get(h);
			// людей більше, ніж місць, — поставити ще ліжко (піл)
			while (pl.size() < rs.size()) {
				BlockPos nb = addBed(l, s.building(h), pl);
				if (nb == null)
					break;
				List<BlockPos> beds = new ArrayList<>(pl.beds());
				beds.add(nb);
				pl = new Places(beds, pl.stove(), pl.benches());
				houses.put(h, pl);
			}
			List<Resident> adults = new ArrayList<>(), stoveFirst = new ArrayList<>();
			for (Resident r : rs)
				(r.elder || r.child ? stoveFirst : adults).add(r);
			List<Resident> left = new ArrayList<>();
			for (Resident r : stoveFirst)
				if (pl.stove() != null && !stoveUsed.contains(h)) {
					stoveUsed.add(h);
					plan.spot.put(r.uuid, pl.stove());
				} else
					left.add(r);
			List<Resident> order = new ArrayList<>(adults);
			order.addAll(left);
			for (Resident r : order) {
				int used = bedUsed.getOrDefault(h, 0);
				if (used < pl.beds().size()) {
					plan.spot.put(r.uuid, pl.beds().get(used));
					bedUsed.put(h, used + 1);
				} else if (pl.stove() != null && !stoveUsed.contains(h)) {
					stoveUsed.add(h);
					plan.spot.put(r.uuid, pl.stove());
				} else if (used - pl.beds().size() < pl.benches().size()) {
					// на лаві, як споконвіку спали
					plan.spot.put(r.uuid, pl.benches().get(used - pl.beds().size()));
					bedUsed.put(h, used + 1);
				} else
					lodgers.add(r);
			}
		}
		// квартиранти — у вільні місця по хатах (спершу ліжка, тоді піч)
		for (Resident r : lodgers) {
			BlockPos got = null;
			for (Map.Entry<Integer, Places> en : houses.entrySet()) {
				int h = en.getKey(), used = bedUsed.getOrDefault(h, 0);
				if (used < en.getValue().beds().size()) {
					got = en.getValue().beds().get(used);
					bedUsed.put(h, used + 1);
					break;
				}
			}
			if (got == null)
				for (Map.Entry<Integer, Places> en : houses.entrySet()) {
					int h = en.getKey(), used = bedUsed.getOrDefault(h, 0), nb = en.getValue().beds().size();
					if (used >= nb && used - nb < en.getValue().benches().size() && (en.getValue().stove() == null || stoveUsed.contains(h))) {
						got = en.getValue().benches().get(used - nb);
						bedUsed.put(h, used + 1);
						break;
					}
				}
			if (got == null)
				for (Map.Entry<Integer, Places> en : houses.entrySet())
					if (en.getValue().stove() != null && !stoveUsed.contains(en.getKey())) {
						stoveUsed.add(en.getKey());
						got = en.getValue().stove();
						break;
					}
			if (got == null && !houses.isEmpty()) {
				// ніде нема — у котрійсь хаті ставлять ще ліжко
				for (Map.Entry<Integer, Places> en : houses.entrySet()) {
					BlockPos nb = addBed(l, s.building(en.getKey()), en.getValue());
					if (nb != null) {
						List<BlockPos> beds = new ArrayList<>(en.getValue().beds());
						beds.add(nb);
						en.setValue(new Places(beds, en.getValue().stove(), en.getValue().benches()));
						bedUsed.put(en.getKey(), bedUsed.getOrDefault(en.getKey(), 0) + 1);
						got = nb;
						break;
					}
				}
			}
			if (got != null)
				plan.spot.put(r.uuid, got);
		}
	}

	/** Ліжка (узголів'я) і черінь печі в хаті. */
	private static Places places(ServerLevel l, Building b, Culture c) {
		List<BlockPos> beds = new ArrayList<>();
		BlockPos stove = null;
		int hx = b.hx(), hz = b.hz();
		int top = CityHouses.row(b.type()) ? CityHouses.eaveOf(b) + 2 : b.type() == BuildingType.MAYOR_HOUSE || b.type() == BuildingType.INN ? 6 : 2; // міські доми — ліжка на всіх поверхах
		for (int x = hx; x < hx + b.w(); x++)
			for (int z = hz; z < hz + b.d(); z++)
				for (int y = 0; y <= top; y++) {
					BlockPos q = b.local(x, y, z);
					BlockState st = l.getBlockState(q);
					if (st.getBlock() instanceof BedBlock && st.getValue(BedBlock.PART) == BedPart.HEAD)
						beds.add(q.immutable());
					else if (stove == null && st.getBlock() == DecorBlocks.PICH_CHELO)
						stove = stoveTop(l, q);
				}
		beds.sort(Comparator.comparingLong(BlockPos::asLong));
		if (stove != null) {
			STOVES.add(stove.asLong());
			Direction d = lieAlong(l, stove, false);
			if (d != null)
				LIE.put(stove.asLong(), d);
		}
		// лави: дві поспіль — одне спальне місце (на одній не вляжеш)
		List<BlockPos> benches = new ArrayList<>();
		Set<Long> taken = new HashSet<>();
		for (int x = hx; x < hx + b.w(); x++)
			for (int z = hz; z < hz + b.d(); z++)
				for (int y = 0; y <= top; y++) {
					BlockPos q = b.local(x, y, z);
					if (taken.contains(q.asLong()) || l.getBlockState(q).getBlock() != DecorBlocks.LAVA || !free(l, q.above()))
						continue;
					Direction d = lieAlong(l, q, true);
					if (d == null || taken.contains(q.relative(d).asLong()))
						continue;
					taken.add(q.asLong());
					taken.add(q.relative(d).asLong());
					benches.add(q.immutable());
					LIE.put(q.asLong(), d);
				}
		benches.sort(Comparator.comparingLong(BlockPos::asLong));
		return new Places(beds, stove, benches);
	}

	/**
	 * Куди простягнути тіло від місця: на лаві — до сусідньої лави; на печі — у сусідню клітинку черені (під нею
	 * твердо, над нею вільно), а як нема — хоч у вільну (ноги звисають), тільки не в стіну.
	 */
	@Nullable
	private static Direction lieAlong(ServerLevel l, BlockPos p, boolean bench) {
		Direction loose = null;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos n = p.relative(d);
			if (bench) {
				if (l.getBlockState(n).getBlock() == DecorBlocks.LAVA && free(l, n.above()))
					return d;
				continue;
			}
			if (!free(l, n) || !free(l, n.above()))
				continue;
			if (l.getBlockState(n.below()).isSolid())
				return d;
			if (loose == null)
				loose = d;
		}
		return loose;
	}

	/** Черінь: верх печі біля чела, де над ним дві клітинки повітря. */
	@Nullable
	private static BlockPos stoveTop(ServerLevel l, BlockPos chelo) {
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++) {
				BlockPos top = chelo.offset(dx, 2, dz);
				if (l.getBlockState(top.below()).isSolid() && l.getBlockState(top.below()).getBlock() != DecorBlocks.PICH_CHELO && free(l, top) && free(l, top.above()))
					return top.immutable();
			}
		return null;
	}

	private static boolean free(ServerLevel l, BlockPos p) {
		return l.getBlockState(p).getCollisionShape(l, p).isEmpty() && l.getFluidState(p).isEmpty();
	}

	/** Поставити ще одне ліжко під стіною хати: дві вільні клітинки підлоги, не біля дверей. */
	@Nullable
	private static BlockPos addBed(ServerLevel l, @Nullable Building b, Places pl) {
		if (b == null)
			return null;
		Block bed = Blocks.RED_BED;
		if (!pl.beds().isEmpty() && l.getBlockState(pl.beds().get(0)).getBlock() instanceof BedBlock bb)
			bed = bb;
		int hx = b.hx(), hz = b.hz();
		for (int x = hx + 1; x < hx + b.w() - 1; x++)
			for (int z = hz + 1; z < hz + b.d() - 1; z++) {
				boolean wall = x == hx + 1 || x == hx + b.w() - 2 || z == hz + 1 || z == hz + b.d() - 2;
				if (!wall)
					continue;
				BlockPos foot = b.local(x, 1, z);
				for (Direction dir : Direction.Plane.HORIZONTAL) {
					BlockPos head = foot.relative(dir);
					if (!bedCell(l, foot) || !bedCell(l, head) || nearDoor(l, foot) || nearDoor(l, head))
						continue;
					// узголів'ям до стіни: за головою — тверде
					if (!l.getBlockState(head.relative(dir)).isSolid())
						continue;
					BlockState fs = bed.defaultBlockState().setValue(BedBlock.FACING, dir).setValue(BedBlock.PART, BedPart.FOOT);
					l.setBlock(foot, fs, 3);
					l.setBlock(head, fs.setValue(BedBlock.PART, BedPart.HEAD), 3);
					return head.immutable();
				}
			}
		return null;
	}

	private static boolean bedCell(ServerLevel l, BlockPos p) {
		BlockState st = l.getBlockState(p);
		boolean empty = st.isAir() || st.getBlock() instanceof CarpetBlock;
		return empty && free(l, p.above()) && l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP);
	}

	private static boolean nearDoor(ServerLevel l, BlockPos p) {
		for (Direction d : Direction.Plane.HORIZONTAL)
			for (int k = 1; k <= 2; k++)
				if (l.getBlockState(p.relative(d, k)).getBlock() instanceof DoorBlock)
					return true;
		return false;
	}
}
