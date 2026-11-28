package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import javax.annotation.Nullable;

import java.util.UUID;

/**
 * Чумацькі валки (1–3 вози) справді їздять між селищами: вирушивши, валка записується «в дорогу» й за кілька днів
 * приходить у найближче селище з того боку, звідки їхала. Дорогою колеса натоптують чумацький шлях із придорожніми
 * хрестами.
 * Чумакам можна замовити доставку — пакунок чекатиме на дошці селища, куди їде валка.
 * Тут же — мандрівні кобзарі, лірники й цигани-ковалі.
 */
public final class Caravans {
	private Caravans() {
	}

	public static final String BANDIT = "olenchik_bandit";

	// ------------------------------------------------------------------ чумацька слава

	public static int fame(SettlementData data, UUID p) {
		return data.global.getCompound("Fame").getInt(p.toString());
	}

	static int addFame(SettlementData data, UUID p, int d) {
		CompoundTag f = data.global.getCompound("Fame");
		int v = Math.max(0, Math.min(100, f.getInt(p.toString()) + d));
		f.putInt(p.toString(), v);
		data.global.put("Fame", f);
		data.changed();
		return v;
	}

	public static String fameTitle(int v) {
		return v >= 60 ? "побратим чумаків" : v >= 30 ? "чумацький оборонець" : v >= 10 ? "знайомий чумакам" : "чужий у валці";
	}

	/** Розбійника вбито. */
	static void banditKilled(ServerPlayer sp, Entity victim, SettlementData data) {
		if (!victim.getTags().contains(BANDIT))
			return;
		int v = addFame(data, sp.getUUID(), 5);
		Settlement s = data.near(victim.blockPosition(), 64);
		if (s != null)
			s.addRep(sp.getUUID(), 3);
		sp.displayClientMessage(Component.literal("§6Ти відбив чумаків від харцизів! Чумацька слава: " + v + " (" + fameTitle(v) + ")"), false);
	}

	// ------------------------------------------------------------------ куди їде валка

	@Nullable
	static Settlement nextStop(SettlementData data, Settlement from, int notId) {
		Settlement best = null;
		double bd = Double.MAX_VALUE;
		for (Settlement o : data.all()) {
			if (o == from || o.id == notId)
				continue;
			double d = o.center.distSqr(from.center);
			if (d < bd) {
				bd = d;
				best = o;
			}
		}
		if (best == null && notId >= 0)
			return nextStop(data, from, -1);
		return best;
	}

	private static ListTag road(SettlementData data) {
		return data.global.getList("Caravans", Tag.TAG_COMPOUND);
	}

	/** Чумак вийшов за село — валка в дорозі. */
	static void departed(ServerLevel l, SettlerEntity ch) {
		SettlementData data = SettlementData.get(l);
		Settlement s = data.byId(ch.settlementId());
		if (s == null)
			return;
		int came = ch.getPersistentData().getInt("MOFrom") - 1;
		Settlement to = nextStop(data, s, came);
		if (to == null)
			return;
		long day = Village.day(l);
		ListTag list = road(data);
		CompoundTag rec = null;
		for (Tag t : list) {
			CompoundTag c = (CompoundTag) t;
			if (c.getInt("From") == s.id && c.getInt("To") == to.id && c.getLong("Left") == day)
				rec = c;
		}
		if (rec == null) {
			rec = new CompoundTag();
			rec.putInt("From", s.id);
			rec.putInt("To", to.id);
			rec.putLong("Left", day);
			int dist = (int) Math.sqrt(s.center.distSqr(to.center));
			rec.putLong("Arrive", day + 1 + dist / 1200);
			rec.putInt("Size", 0);
			// замовлення, які чекали на цю валку
			ListTag orders = s.extra.getList("Orders", Tag.TAG_COMPOUND);
			ListTag mine = new ListTag();
			for (int i = orders.size() - 1; i >= 0; i--)
				if (orders.getCompound(i).getInt("To") == to.id) {
					mine.add(orders.getCompound(i));
					orders.remove(i);
				}
			s.extra.put("Orders", orders);
			rec.put("Orders", mine);
			list.add(rec);
			data.global.put("Caravans", list);
			paintRoad(l, s, to);
		}
		rec.putInt("Size", Math.min(2, rec.getInt("Size") + 1));
		data.changed();
	}

	static long expectedDay(SettlementData data, Settlement s, long today) {
		long next = Long.MAX_VALUE;
		for (Tag tag : road(data)) {
			CompoundTag trip = (CompoundTag) tag;
			long arrival = trip.getLong("Arrive");
			if (trip.getInt("To") == s.id && arrival >= today)
				next = Math.min(next, arrival);
		}
		return next == Long.MAX_VALUE ? -1 : next;
	}

	/** Валка, що саме сьогодні має прийти в селище s. */
	@Nullable
	private static CompoundTag arriving(SettlementData data, Settlement s, long day) {
		for (Tag t : road(data)) {
			CompoundTag c = (CompoundTag) t;
			if (c.getInt("To") == s.id && c.getLong("Arrive") <= day)
				return c;
		}
		return null;
	}

	// ------------------------------------------------------------------ прихід валки

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		long day = Village.day(l);
		int h = Village.hour(l);
		// кожного дня валка може з'явитися о своїй годині — від ранку до пізнього вечора
		if (h < 7 + Scenes.roll(s.seed, day, 77) % 13 || h > 20)
			return;
		CompoundTag in = arriving(data, s, day);
		// старі записи (валка так і не дійшла) — забути
		ListTag list = road(data);
		for (int i = list.size() - 1; i >= 0; i--)
			if (day - list.getCompound(i).getLong("Arrive") > 6)
				list.remove(i);
		if (in == null && s.chumakDay >= 0 && day - s.chumakDay < 2)
			return;
		if (in == null && s.chumakDay == day)
			return;
		RandomSource r = l.random;
		Settlement from = in == null ? null : data.byId(in.getInt("From"));
		if (in == null) {
			s.chumakDay = day;
			data.changed();
			if (r.nextInt(6) == 0)
				return; // цього разу не доїхали
		}
		double a = from != null ? Math.atan2(from.center.getZ() - s.center.getZ(), from.center.getX() - s.center.getX()) : r.nextDouble() * Math.PI * 2;
		int dist = s.radius + 6;
		CityWatch.City city = CityWatch.of(l, s);
		// у місто валка в'їжджає через браму, а не через мур
		BlockPos edge = city != null ? CityWatch.beyondGate(city, a, 8) : s.square().offset((int) (Math.cos(a) * dist), 0, (int) (Math.sin(a) * dist));
		if (!l.isPositionEntityTicking(edge))
			return;
		edge = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, edge);
		if (!l.getFluidState(edge.below()).isEmpty()) {
			if (in != null)
				edge = s.square().offset(6, 0, 3);
			else
				return;
		}
		Settlement next = nextStop(data, s, from == null ? -1 : from.id);
		BlockPos exit = edge;
		if (next != null) {
			double b = Math.atan2(next.center.getZ() - s.center.getZ(), next.center.getX() - s.center.getX());
			BlockPos e2 = city != null ? CityWatch.beyondGate(city, b, 8) : s.square().offset((int) (Math.cos(b) * dist), 0, (int) (Math.sin(b) * dist));
			if (l.isLoaded(e2))
				exit = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, e2);
		}
		Culture home = from != null ? from.culture : s.culture == Culture.TATAR ? Culture.NADDNIPRO : s.culture.ukrainian ? s.culture : Culture.STEP;
		if (!home.ukrainian)
			home = Culture.STEP;
		int size = in != null ? Math.max(1, in.getInt("Size")) : 1;
		for (int k = 0; k < size; k++) {
			BlockPos at = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, edge.offset(k * 3, 0, k * 2));
			CartEntity cart = SettlementContent.cart.create(l);
			SettlerEntity ch = SettlementContent.settler.create(l);
			if (cart == null || ch == null)
				return;
			cart.setPair(true);
			cart.cargo().setItem(0, new ItemStack(SettlementContent.salt, 32));
			cart.cargo().setItem(1, new ItemStack(SettlementContent.taranya, 16));
			if (r.nextBoolean())
				cart.cargo().setItem(2, new ItemStack(r.nextBoolean() ? Items.LEATHER : Items.WHITE_WOOL, 8));
			cart.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360, 0);
			String name = PeopleNames.full(home, PeopleNames.first(home, false, r), PeopleNames.family(home, r), false);
			ch.setupWanderer(s, exit, day, cart.getUUID(), name, home);
			ch.setArriveHour(h);
			if (from != null)
				ch.getPersistentData().putInt("MOFrom", from.id + 1);
			ch.moveTo(at.getX() + 1.5, at.getY(), at.getZ() + 0.5, 0, 0);
			cart.setLeader(ch.getUUID());
			l.addFreshEntity(cart);
			l.addFreshEntity(ch);
		}
		s.chumakDay = day;
		s.extra.putLong("CaravanVisit", day);
		if (in != null) {
			// пакунки, які везли сюди
			ListTag orders = in.getList("Orders", Tag.TAG_COMPOUND);
			ListTag parcels = s.extra.getList("Parcels", Tag.TAG_COMPOUND);
			for (Tag t : orders)
				parcels.add(t);
			s.extra.put("Parcels", parcels);
			list.remove(in);
			paintRoad(l, s, from);
		}
		data.global.put("Caravans", list);
		data.changed();
		String w = size == 1 ? "чумацький віз" : size + " чумацькі вози";
		Growth.announce(l, s, "§6До " + (city != null ? "міста " : "селища ") + s.name + " в'їжджає " + w + (from != null ? " із селища " + from.name : " з Криму") + " — сіль і тараня!");
		l.playSound(null, edge, SoundEvents.COW_AMBIENT, SoundSource.NEUTRAL, 2F, 0.6F);
	}

	// ------------------------------------------------------------------ чумацький шлях

	/** Натоптати шлях між двома селищами (лише там, де світ завантажено) і поставити придорожні хрести. */
	static void paintRoad(ServerLevel l, Settlement a, @Nullable Settlement b) {
		if (b == null)
			return;
		double dx = b.center.getX() - a.center.getX(), dz = b.center.getZ() - a.center.getZ();
		double len = Math.sqrt(dx * dx + dz * dz);
		if (len < 1 || len > 4000)
			return;
		double ux = dx / len, uz = dz / len;
		Direction side = Math.abs(ux) > Math.abs(uz) ? Direction.SOUTH : Direction.EAST;
		for (int t = 0; t <= (int) len; t++) {
			int x = a.center.getX() + (int) Math.round(ux * t), z = a.center.getZ() + (int) Math.round(uz * t);
			BlockPos p = new BlockPos(x, 0, z);
			if (p.closerThan(a.center.atY(0), a.radius + 3) || p.closerThan(b.center.atY(0), b.radius + 3))
				continue;
			if (!l.hasChunk(x >> 4, z >> 4))
				continue;
			for (int w = 0; w <= 1; w++) {
				BlockPos q = p.relative(side, w);
				if (w == 1 && Math.floorMod(t * 7 + x, 5) == 0)
					continue;
				tread(l, q);
			}
			if (t % 140 == 70) {
				BlockPos q = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.relative(side, -2));
				if (l.getBlockState(q).isAir() && l.getBlockState(q.below()).isSolid() && l.getFluidState(q.below()).isEmpty())
					l.setBlockAndUpdate(q, DecorBlocks.KHREST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, side));
			}
		}
	}

	private static void tread(ServerLevel l, BlockPos col) {
		BlockPos top = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
		BlockPos g = top.below();
		BlockState st = l.getBlockState(g);
		if (!(st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.DIRT) || st.is(Blocks.PODZOL) || st.is(Blocks.COARSE_DIRT) || st.is(Blocks.MYCELIUM) || st.is(Blocks.ROOTED_DIRT)))
			return;
		BlockState above = l.getBlockState(top);
		if (!above.isAir() && above.canBeReplaced())
			l.setBlock(top, Blocks.AIR.defaultBlockState(), 2);
		else if (!above.isAir())
			return;
		l.setBlock(g, Blocks.DIRT_PATH.defaultBlockState(), 2);
	}

	// ------------------------------------------------------------------ замовлення доставки

	static String orderText(SettlementData data, Settlement s) {
		Settlement to = nextStop(data, s, -1);
		return to == null ? "" : "Замовити доставку в " + to.kind() + " " + to.name + ": 4 срібняки за мішок солі, тарань і крам із Криму.";
	}

	/** Гравець замовив доставку в чумака. */
	static String order(ServerPlayer sp, SettlerEntity ch, Settlement s, SettlementData data) {
		Settlement to = nextStop(data, s, ch.getPersistentData().getInt("MOFrom") - 1);
		if (to == null)
			return "Нема куди везти — далі тільки степ.";
		if (!Economy.pay(sp, 40))
			return "Доставка коштує 4 срібняки.";
		ListTag orders = s.extra.getList("Orders", Tag.TAG_COMPOUND);
		CompoundTag o = new CompoundTag();
		o.putUUID("P", sp.getUUID());
		o.putInt("To", to.id);
		o.putInt("Fame", fame(data, sp.getUUID()));
		orders.add(o);
		s.extra.put("Orders", orders);
		data.changed();
		return "Добре, домовились! Пакунок чекатиме на дошці " + to.kindIn() + " " + to.name + ", щойно ми туди дійдемо. Дорога — день-два, як Бог дасть.";
	}

	/** Біля дошки: забрати пакунки, що чумаки привезли для гравця. */
	static void parcels(ServerPlayer sp, Settlement s, SettlementData data) {
		ListTag p = s.extra.getList("Parcels", Tag.TAG_COMPOUND);
		boolean any = false;
		for (int i = p.size() - 1; i >= 0; i--) {
			CompoundTag o = p.getCompound(i);
			if (!o.hasUUID("P") || !o.getUUID("P").equals(sp.getUUID()))
				continue;
			p.remove(i);
			any = true;
			RandomSource r = sp.getRandom();
			BoardQuests.give(sp, new ItemStack(SettlementContent.salt, 16));
			BoardQuests.give(sp, new ItemStack(SettlementContent.taranya, 8));
			ItemStack extra = switch (r.nextInt(5)) {
				case 0 -> new ItemStack(Items.LEATHER, 6);
				case 1 -> new ItemStack(Items.HONEY_BOTTLE, 3);
				case 2 -> new ItemStack(Items.WHITE_WOOL, 8);
				case 3 -> new ItemStack(Items.DRIED_KELP, 12);
				default -> new ItemStack(Items.IRON_INGOT, 3);
			};
			BoardQuests.give(sp, extra);
			if (o.getInt("Fame") >= 30)
				Economy.award(sp, 6);
		}
		if (any) {
			s.extra.put("Parcels", p);
			data.changed();
			sp.displayClientMessage(Component.literal("§6Чумаки залишили для тебе пакунок на дошці!"), false);
			sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 1F, 1F);
		}
	}

	// ------------------------------------------------------------------ мандрівні кобзарі, лірники, цигани

	static void minstrels(ServerLevel l, Settlement s, SettlementData data) {
		long day = Village.day(l);
		int h = Village.hour(l);
		if (h != 8 || s.extra.getLong("MinDay") == day)
			return;
		s.extra.putLong("MinDay", day);
		data.changed();
		RandomSource r = l.random;
		boolean fair = Community.fairDay(l, s);
		if (!fair && (day - s.extra.getLong("MinLast") < 4 || r.nextInt(3) != 0))
			return;
		double a = r.nextDouble() * Math.PI * 2;
		int dist = s.radius + 4;
		CityWatch.City mc = CityWatch.of(l, s);
		BlockPos edge = mc != null ? CityWatch.beyondGate(mc, a, 6) : s.square().offset((int) (Math.cos(a) * dist), 0, (int) (Math.sin(a) * dist));
		if (!l.isPositionEntityTicking(edge))
			return;
		edge = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, edge);
		if (!l.getFluidState(edge.below()).isEmpty())
			return;
		int n = fair ? 2 : 1;
		for (int k = 0; k < n; k++) {
			Profession p;
			if (k == 1 || !s.culture.ukrainian && s.culture != Culture.PODUNAVYA)
				p = Profession.GYPSY;
			else
				p = r.nextBoolean() ? Profession.KOBZAR : r.nextBoolean() ? Profession.LIRNYK : Profession.GYPSY;
			Culture c = p == Profession.GYPSY ? s.culture : s.culture.ukrainian ? s.culture : Culture.NADDNIPRO;
			SettlerEntity e = SettlementContent.settler.create(l);
			if (e == null)
				return;
			String first = PeopleNames.first(c, false, r);
			String name = p == Profession.GYPSY ? first + " " + (r.nextBoolean() ? "Бурлака" : "Циганчук") : (p == Profession.KOBZAR ? "Кобзар " : "Лірник ") + first;
			e.setupWanderer(s, edge, day, name, c, p, p != Profession.GYPSY);
			e.moveTo(edge.getX() + 0.5 + k, edge.getY(), edge.getZ() + 0.5, 0, 0);
			l.addFreshEntity(e);
		}
		s.extra.putLong("MinLast", day);
		Growth.announce(l, s, fair ? "§6На ярмарок " + s.kindIn() + " " + s.name + " прийшли мандрівні музики й цигани-ковалі!"
				: "§6До " + s.kindOf() + " " + s.name + " завітав мандрівний гість — послухайте пісень та новин із дороги.");
	}
}
