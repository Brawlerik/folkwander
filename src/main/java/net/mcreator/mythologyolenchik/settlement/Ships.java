package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Кораблі (як хата на курячих ніжках): на ходу — сутність ShipEntity зі справжніми блоками й екіпажем на палубі; біля
 * причалу (купець) чи вночі на якорі (пірати) корабель стає справжньою спорудою у світі, а екіпаж (живі люди) лишається
 * на палубі й не зникає. Купецькі кораблі ходять лише шляхами між портами одного моря: купець сходить на пристань
 * торгувати заморським крамом, капітан бере пасажирів до інших портів. Пірати ходять тими ж шляхами подалі від портів,
 * а вночі стають на якір; підійдеш — нападуть, переможеш — скриня капітана твоя. Далеко від гравців кораблі пливуть
 * «на папері» (запис у SettlementData), а з'являються й зникають лише там, де ніхто не бачить.
 */
public final class Ships {
	static final String KEY = "Ships", NPC = "MOShip";
	static final int SAIL = 0, BERTH = 1, BOARD = 2, ANCHOR = 3, STOP = 4;
	static final int CAPTAIN = 0, MERCHANT = 1, SAILOR = 2, PIRATE = 3;
	/** Кнопки капітана: плисти до одного з (до чотирьох) портів. */
	static final int PASSAGE = 138;
	static final double SPEED = 0.25;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final Map<String, double[][]> PATHS = new HashMap<>();
	private static final String[] TRADE_NAMES = {"Чайка", "Свята Ганна", "Ластівка", "Морська зоря", "Святий Миколай", "Вірна", "Дельфін", "Буревісниця"};
	private static final String[] PIRATE_NAMES = {"Чорна Мара", "Морський вовк", "Кістяна рука", "Нічна відьма"};
	private static final Culture[] SEA_FOLK = {Culture.PODUNAVYA, Culture.NORD, Culture.TATAR, Culture.NADDNIPRO};

	private Ships() {
	}

	static void routesChanged() {
		PATHS.clear();
	}

	static ListTag all(SettlementData data) {
		if (!data.global.contains(KEY, Tag.TAG_LIST))
			data.global.put(KEY, new ListTag());
		return data.global.getList(KEY, Tag.TAG_COMPOUND);
	}

	@Nullable
	static CompoundTag record(SettlementData data, String id) {
		for (Tag t : all(data))
			if (((CompoundTag) t).getString("Id").equals(id))
				return (CompoundTag) t;
		return null;
	}

	static boolean isCrew(SettlerEntity e) {
		return e.getPersistentData().contains(NPC, Tag.TAG_COMPOUND);
	}

	static boolean busy(SettlerEntity e) {
		return isCrew(e);
	}

	private static CompoundTag tag(SettlerEntity e) {
		return e.getPersistentData().getCompound(NPC);
	}

	static boolean isPirate(SettlerEntity e) {
		return isCrew(e) && tag(e).getInt("Kind") == ShipShapes.PIRATE;
	}

	private static int water(ServerLevel l) {
		return l.getSeaLevel() - 1;
	}

	// ------------------------------------------------------------------ шлях

	/** Точки шляху {x, z, пройдено}: від причалу через вихід із гавані, морем, до входу в гавань і причалу. */
	@Nullable
	static double[][] path(SettlementData data, CompoundTag r) {
		if (r.contains("WP")) {
			// мандрівний корабель: прямий плин відкритим морем повз гравця
			String wk = "W/" + r.getString("Id");
			double[][] hv = PATHS.get(wk);
			if (hv != null)
				return hv;
			int[] w = r.getIntArray("WP");
			if (w.length < 4)
				return null;
			double[][] o = new double[w.length / 2][3];
			double sum = 0;
			for (int i = 0; i < o.length; i++) {
				if (i > 0)
					sum += Math.hypot(w[i * 2] - w[i * 2 - 2], w[i * 2 + 1] - w[i * 2 - 1]);
				o[i] = new double[] {w[i * 2] + 0.5, w[i * 2 + 1] + 0.5, sum};
			}
			PATHS.put(wk, o);
			return o;
		}
		String k = r.getString("Route") + "/" + r.getInt("Dir");
		double[][] have = PATHS.get(k);
		if (have != null)
			return have;
		CompoundTag route = Ports.route(data, r.getString("Route"));
		if (route == null)
			return null;
		boolean fwd = r.getInt("Dir") >= 0;
		CompoundTag from = Ports.port(data, fwd ? route.getInt("A") : route.getInt("B")), to = Ports.port(data, fwd ? route.getInt("B") : route.getInt("A"));
		if (from == null || to == null)
			return null;
		int[] p = route.getIntArray("P");
		List<double[]> pts = new ArrayList<>();
		BlockPos b0 = Ports.pos(from, "B"), r0 = Ports.pos(from, "R"), q1 = Ports.pos(to, "Q"), b1 = Ports.pos(to, "B");
		pts.add(new double[] {b0.getX() + 0.5, b0.getZ() + 0.5});
		pts.add(new double[] {r0.getX() + 0.5, r0.getZ() + 0.5});
		int n = p.length / 2;
		for (int i = 1; i < n - 1; i++) {
			int idx = fwd ? i : n - 1 - i;
			pts.add(new double[] {p[idx * 2] + 0.5, p[idx * 2 + 1] + 0.5});
		}
		pts.add(new double[] {q1.getX() + 0.5, q1.getZ() + 0.5});
		pts.add(new double[] {b1.getX() + 0.5, b1.getZ() + 0.5});
		double[][] out = new double[pts.size()][3];
		double sum = 0;
		for (int i = 0; i < pts.size(); i++) {
			if (i > 0)
				sum += Math.hypot(pts.get(i)[0] - pts.get(i - 1)[0], pts.get(i)[1] - pts.get(i - 1)[1]);
			out[i] = new double[] {pts.get(i)[0], pts.get(i)[1], sum};
		}
		PATHS.put(k, out);
		return out;
	}

	static double total(double[][] path) {
		return path[path.length - 1][2];
	}

	static Vec3 at(double[][] path, double prog, double y) {
		prog = Mth.clamp(prog, 0, total(path));
		for (int i = 1; i < path.length; i++)
			if (path[i][2] >= prog) {
				double seg = path[i][2] - path[i - 1][2], f = seg <= 0 ? 0 : (prog - path[i - 1][2]) / seg;
				return new Vec3(Mth.lerp(f, path[i - 1][0], path[i][0]), y, Mth.lerp(f, path[i - 1][1], path[i][1]));
			}
		return new Vec3(path[path.length - 1][0], y, path[path.length - 1][1]);
	}

	static float yawTo(Vec3 a, Vec3 b) {
		return (float) Math.toDegrees(Math.atan2(-(b.x - a.x), b.z - a.z));
	}

	/** Куди пливе: порт призначення (купець). */
	static int destination(SettlementData data, CompoundTag r) {
		CompoundTag route = Ports.route(data, r.getString("Route"));
		if (route == null)
			return -1;
		return r.getInt("Dir") >= 0 ? route.getInt("B") : route.getInt("A");
	}

	// ------------------------------------------------------------------ щотіку зі світу

	static void tickWorld(ServerLevel l) {
		SettlementData data = SettlementData.get(l);
		Ports.tick(l, data);
		ListTag list = all(data);
		if (l.getGameTime() % 200 == 11)
			found(l, data, list);
		for (int i = list.size() - 1; i >= 0; i--) {
			CompoundTag r = list.getCompound(i);
			if (!step(l, data, r)) {
				dropCrew(l, r);
				list.remove(i);
				data.changed();
			}
		}
	}

	/** Скільки кораблів має бути: купець на кожен шлях (до шести), пірат на кожні три довгі шляхи (до двох). */
	private static void found(ServerLevel l, SettlementData data, ListTag list) {
		int wanderers = 0;
		for (Tag t : list)
			if (((CompoundTag) t).getBoolean("Wander"))
				wanderers++;
		// мандрівні купці відкритим морем — і без портів: десь на обрії біля гравця, що на березі чи в морі
		if (wanderers < 3 && l.random.nextInt(3) == 0)
			wander(l, data, list, null);
		ListTag routes = Ports.routes(data);
		if (routes.isEmpty())
			return;
		int traders = 0, pirates = 0;
		for (Tag t : list)
			if (((CompoundTag) t).getInt("Kind") == ShipShapes.PIRATE)
				pirates++;
			else if (!((CompoundTag) t).getBoolean("Wander"))
				traders++;
		RandomSource rnd = l.random;
		if (traders < Math.min(6, routes.size())) {
			CompoundTag route = routes.getCompound(traders % routes.size());
			int port = rnd.nextBoolean() ? route.getInt("A") : route.getInt("B");
			if (Ports.port(data, port) == null)
				return;
			CompoundTag r = create(data, ShipShapes.TRADE, rnd);
			r.putInt("State", BERTH);
			r.putInt("Port", port);
			r.putLong("Since", l.getGameTime() - rnd.nextInt(8000));
			list.add(r);
			data.changed();
			return;
		}
		List<CompoundTag> longRoutes = new ArrayList<>();
		for (Tag t : routes) {
			CompoundTag route = (CompoundTag) t;
			CompoundTag probe = new CompoundTag();
			probe.putString("Route", route.getString("K"));
			probe.putInt("Dir", 1);
			double[][] p = path(data, probe);
			if (p != null && total(p) >= 500)
				longRoutes.add(route);
		}
		if (!longRoutes.isEmpty() && pirates < Math.min(2, (longRoutes.size() + 2) / 3)) {
			CompoundTag route = longRoutes.get(rnd.nextInt(longRoutes.size()));
			CompoundTag r = create(data, ShipShapes.PIRATE, rnd);
			r.putString("Route", route.getString("K"));
			r.putInt("Dir", 1);
			double[][] p = path(data, r);
			if (p == null)
				return;
			r.putInt("State", SAIL);
			r.putDouble("Prog", 150 + rnd.nextDouble() * Math.max(1, total(p) - 300));
			r.putInt("PDir", rnd.nextBoolean() ? 1 : -1);
			list.add(r);
			data.changed();
		}
	}

	/**
	 * Мандрівний корабель: прямий шлях кроків на 340 відкритим морем, що минає гравця за 50–120 блоків. Шлях — лише там, де
	 * справжнє море (біом океану, глибина від чотирьох блоків і чиста вода на дванадцять кроків обабіч): закритими річками й
	 * озерами кораблі не ходять. Стартує «на папері» з краю й з'являється, лише як ніхто не дивиться.
	 */
	private static boolean wander(ServerLevel l, SettlementData data, ListTag list, @Nullable ServerPlayer only) {
		RandomSource rnd = l.random;
		List<ServerPlayer> ps = new ArrayList<>();
		for (ServerPlayer p : l.players())
			if (!p.isSpectator() && (only == null || p == only))
				ps.add(p);
		if (ps.isEmpty())
			return false;
		ServerPlayer p = ps.get(rnd.nextInt(ps.size()));
		if (only == null)
			for (Tag t : list) {
				CompoundTag o = (CompoundTag) t;
				double[][] op = o.getBoolean("Wander") ? path(data, o) : null;
				if (op != null && at(op, o.getDouble("Prog"), 0).distanceToSqr(p.getX(), 0, p.getZ()) < 400 * 400)
					return false; // один мандрівник на обрії — досить
			}
		int w = water(l);
		for (int attempt = 0; attempt < (only != null ? 40 : 8); attempt++) {
			double a = rnd.nextDouble() * Math.PI * 2, dx = Math.cos(a), dz = Math.sin(a), px = -dz, pz = dx;
			double off = (rnd.nextBoolean() ? 1 : -1) * (50 + rnd.nextDouble() * 70), half = 170;
			double cx = p.getX() + px * off, cz = p.getZ() + pz * off;
			int seen = 0;
			boolean bad = false;
			for (double s = -half; s <= half && !bad; s += 10) {
				int x = Mth.floor(cx + dx * s), z = Mth.floor(cz + dz * s);
				Boolean deep = Ports.sea(l, x, z, w, 4);
				if (deep == null)
					continue; // ще не завантажено — «на папері» там і пропливе
				if (!deep || !l.getBiome(new BlockPos(x, w, z)).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) {
					bad = true;
					break;
				}
				for (int side : new int[] {-12, -6, 6, 12}) {
					Boolean open = Ports.sea(l, Mth.floor(x + px * side), Mth.floor(z + pz * side), w, 2);
					if (open != null && !open)
						bad = true;
				}
				seen++;
			}
			if (bad || seen < 14)
				continue;
			CompoundTag r = create(data, ShipShapes.TRADE, rnd);
			r.putBoolean("Wander", true);
			r.putIntArray("WP", new int[] {Mth.floor(cx - dx * half), Mth.floor(cz - dz * half), Mth.floor(cx + dx * half), Mth.floor(cz + dz * half)});
			r.putInt("Dir", 1);
			r.putInt("State", SAIL);
			r.putDouble("Prog", only != null ? 40 : 0);
			list.add(r);
			data.changed();
			return true;
		}
		return false;
	}

	private static CompoundTag create(SettlementData data, int kind, RandomSource rnd) {
		CompoundTag r = new CompoundTag();
		int n = data.global.getInt("ShipN") + 1;
		data.global.putInt("ShipN", n);
		r.putString("Id", "ship" + n);
		r.putInt("Kind", kind);
		String[] names = kind == ShipShapes.PIRATE ? PIRATE_NAMES : TRADE_NAMES;
		r.putString("Name", names[(n + rnd.nextInt(names.length)) % names.length]);
		r.putInt("Port", -1);
		Culture c = SEA_FOLK[rnd.nextInt(SEA_FOLK.length)];
		ListTag crew = new ListTag();
		int[] roles = kind == ShipShapes.PIRATE ? new int[] {CAPTAIN, PIRATE, PIRATE, PIRATE, PIRATE} : new int[] {CAPTAIN, MERCHANT, SAILOR, SAILOR};
		for (int i = 0; i < roles.length; i++) {
			Culture mc = i == 0 || rnd.nextInt(3) > 0 ? c : SEA_FOLK[rnd.nextInt(SEA_FOLK.length)];
			boolean female = roles[i] == MERCHANT && rnd.nextInt(4) == 0;
			CompoundTag m = new CompoundTag();
			m.putString("N", PeopleNames.full(mc, PeopleNames.first(mc, female, rnd), PeopleNames.family(mc, rnd), female));
			m.putBoolean("F", female);
			m.putString("Cu", mc.id);
			m.putInt("Face", rnd.nextInt(SettlerEntity.FACE_VARIANTS));
			m.putInt("Role", roles[i]);
			m.putInt("P", i);
			crew.add(m);
		}
		r.put("Crew", crew);
		r.put("Chest", chest(kind, rnd));
		return r;
	}

	/** Скриня в каюті: у купця — дрібний крам у дорогу, у піратів — награбоване. */
	private static CompoundTag chest(int kind, RandomSource rnd) {
		NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
		if (kind == ShipShapes.PIRATE) {
			items.set(4, new ItemStack(Items.EMERALD, 8 + rnd.nextInt(10)));
			items.set(10, new ItemStack(Items.GOLD_INGOT, 2 + rnd.nextInt(5)));
			items.set(12, new ItemStack(Items.GOLD_NUGGET, 6 + rnd.nextInt(14)));
			items.set(14, new ItemStack(Items.IRON_INGOT, 3 + rnd.nextInt(5)));
			items.set(16, new ItemStack(rnd.nextBoolean() ? Items.SPYGLASS : Items.COMPASS));
			items.set(20, new ItemStack(Items.NAME_TAG));
			if (rnd.nextInt(3) == 0)
				items.set(22, new ItemStack(Items.NAUTILUS_SHELL, 1 + rnd.nextInt(3)));
		} else {
			items.set(3, new ItemStack(Items.PAPER, 6 + rnd.nextInt(10)));
			items.set(5, new ItemStack(Items.BREAD, 4 + rnd.nextInt(6)));
			items.set(11, new ItemStack(Items.SUGAR, 4 + rnd.nextInt(8)));
			items.set(15, new ItemStack(Items.COCOA_BEANS, 3 + rnd.nextInt(6)));
		}
		CompoundTag t = new CompoundTag();
		ContainerHelper.saveAllItems(t, items);
		return t;
	}

	@Nullable
	private static ShipEntity entity(ServerLevel l, CompoundTag r) {
		return r.getBoolean("Live") && r.hasUUID("Ent") && l.getEntity(r.getUUID("Ent")) instanceof ShipEntity e ? e : null;
	}

	/** Крок корабля; false — запис прибрати (шляху більше нема чи екіпаж загинув). */
	private static boolean step(ServerLevel l, SettlementData data, CompoundTag r) {
		ShipEntity e = entity(l, r);
		if (r.getBoolean("Live") && e == null) {
			// корабель вивантажився разом із місцевістю (чи гравець вийшов із гри на борту) — пливе далі «на папері»
			r.putBoolean("Live", false);
			dropCrew(l, r);
			data.changed();
		}
		if (e != null)
			e.driven = e.tickCount;
		if (r.getList("Crew", Tag.TAG_COMPOUND).isEmpty())
			return false; // нікому вести: якщо стоїть у світі — лишається пусткою
		boolean pirate = r.getInt("Kind") == ShipShapes.PIRATE;
		long now = l.getGameTime();
		int state = r.getInt("State");
		switch (state) {
			case SAIL -> {
				double[][] path = path(data, r);
				if (path == null)
					return false;
				double total = total(path), prog = r.getDouble("Prog");
				if (pirate) {
					double lo = total >= 400 ? 150 : total * 0.3, hi = total >= 400 ? total - 150 : total * 0.7;
					int pd = r.getInt("PDir") == 0 ? 1 : r.getInt("PDir");
					prog += SPEED * 0.8 * pd;
					if (prog > hi)
						r.putInt("PDir", -1);
					else if (prog < lo)
						r.putInt("PDir", 1);
				} else if (r.getBoolean("Wander"))
					prog = Math.min(total, prog + SPEED); // мандрівник іде повз, не сповільнюючись
				else {
					double left = total - prog;
					prog = Math.min(total, prog + SPEED * (left < 40 ? Math.max(0.3, left / 40) : 1));
				}
				r.putDouble("Prog", prog);
				if (e != null) {
					drive(l, data, r, e, path, prog, pirate);
					if (now % 20 == 0 && pirate && Mystery.night(l) && r.getLong("Night") != nightId(l) && l.getNearestPlayer(e, 160) != null)
						tryAnchor(l, r, e);
					if (now % 20 == 5 && shouldVanish(l, e))
						vanish(l, data, r, e);
				} else if (now % 20 == 5)
					appear(l, data, r, at(path, prog, water(l)), path, prog);
				if (!pirate && prog >= total - 1e-6) {
					if (r.getBoolean("Wander")) {
						// доплив за обрій: зникає, коли ніхто не бачить (а як бачать — стоїть, поки відвернуться)
						if (e == null)
							return false;
						if (shouldVanish(l, e) || unseen(l, e.position(), 64)) {
							vanish(l, data, r, e);
							return false;
						}
					} else
						arrive(l, data, r, e = entity(l, r));
				}
			}
			case STOP -> {
				if (e == null) {
					r.putInt("State", SAIL);
					return true;
				}
				BlockPos heart = BlockPos.of(r.getLong("Heart"));
				Direction f = Direction.from2DDataValue(r.getInt("F"));
				double dx = heart.getX() + 0.5 - e.getX(), dz = heart.getZ() + 0.5 - e.getZ(), d = Math.sqrt(dx * dx + dz * dz);
				double s = Math.min(d, 0.06);
				float dy = Mth.wrapDegrees(f.toYRot() - e.getYRot());
				e.setYRot(e.getYRot() + Mth.clamp(dy, -1.5F, 1.5F));
				if (d > 1e-4)
					e.setPos(e.getX() + dx / d * s, water(l), e.getZ() + dz / d * s);
				if (d < 0.02 && Math.abs(dy) < 0.2) {
					e.setYRot(f.toYRot());
					e.setPos(heart.getX() + 0.5, water(l), heart.getZ() + 0.5);
					if (fits(l, r.getInt("Kind"), heart, f)) {
						anchor(l, data, r, e, heart, f);
						r.putInt("State", ANCHOR);
						r.putLong("Since", now);
						say(l, r, CAPTAIN, "Кидай якір! До світанку стоїмо тут — і очей не стуляти!");
					} else
						r.putInt("State", SAIL);
				}
			}
			case BERTH -> {
				if (!r.getBoolean("Placed") && e == null && now % 20 == 9)
					materializeAtBerth(l, data, r);
				boolean due = r.getLong("Soon") > 0 ? now >= r.getLong("Soon") : now - r.getLong("Since") >= 9000 && Village.hour(l) >= 7 && Village.hour(l) <= 13;
				if (due) {
					if (r.getBoolean("Placed")) {
						r.putInt("State", BOARD);
						r.putLong("BoardT", now);
						say(l, r, CAPTAIN, "Усі на борт! Віддати швартови, ставимо вітрила!");
					} else if (chooseRoute(l, data, r)) {
						r.putInt("State", SAIL); // «на папері» чи сутністю, що так і стояла на воді
					} else
						r.putLong("Since", now);
				}
			}
			case ANCHOR -> {
				if (!Mystery.night(l) && Village.hour(l) >= 6 && Village.hour(l) < 20) {
					r.putInt("State", BOARD);
					r.putLong("BoardT", now);
					say(l, r, CAPTAIN, "Світає! Піднімай якір, хлопці, — ходу!");
				}
			}
			case BOARD -> {
				if (now % 10 == 3)
					board(l, data, r);
			}
			default -> r.putInt("State", SAIL);
		}
		return true;
	}

	private static long nightId(ServerLevel l) {
		return (l.getDayTime() + 6000) / 24000;
	}

	/** Вести сутність шляхом: плавно доганяє точку шляху, ніс повертає не швидше двох градусів за тік. */
	private static void drive(ServerLevel l, SettlementData data, CompoundTag r, ShipEntity e, double[][] path, double prog, boolean pirate) {
		int w = water(l);
		double total = total(path);
		Vec3 want = at(path, prog, w);
		int sign = pirate && r.getInt("PDir") < 0 ? -1 : 1;
		Vec3 ahead = at(path, prog + 10 * sign, w);
		float yaw = ahead.distanceToSqr(want) < 0.5 ? e.getYRot() : yawTo(want, ahead);
		if (!pirate && total - prog < 26 && !r.getBoolean("Wander")) {
			CompoundTag port = Ports.port(data, destination(data, r));
			if (port != null)
				yaw = Ports.berthFacing(port).toYRot();
		}
		float ny = e.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - e.getYRot()), -2F, 2F);
		double dx = want.x - e.getX(), dz = want.z - e.getZ(), d = Math.sqrt(dx * dx + dz * dz);
		double s = Math.min(d, SPEED * 1.6);
		double nx = d > 1e-4 ? e.getX() + dx / d * s : want.x, nz = d > 1e-4 ? e.getZ() + dz / d * s : want.z;
		if (d > 24) {
			nx = want.x;
			nz = want.z;
		}
		e.setPos(nx, w, nz);
		e.setYRot(ny);
		r.putFloat("Yaw", ny);
		if (l.random.nextInt(400) == 0)
			l.playSound(null, e.blockPosition(), SoundEvents.BOAT_PADDLE_WATER, SoundSource.NEUTRAL, 1.2F, 0.6F);
	}

	// ------------------------------------------------------------------ з'явитися й зникнути (лише непомітно)

	/** Ніхто не бачить точку: нікого ближче near, і ніхто з ближчих за 150 блоків не дивиться в той бік. */
	static boolean unseen(ServerLevel l, Vec3 c, double near) {
		for (ServerPlayer p : l.players()) {
			if (p.isSpectator())
				continue;
			double d = Math.sqrt(p.distanceToSqr(c));
			if (d < near)
				return false;
			if (d < 150) {
				Vec3 to = c.subtract(p.getEyePosition()).normalize();
				if (p.getLookAngle().dot(to) > 0.3)
					return false;
			}
		}
		return true;
	}

	private static boolean shouldVanish(ServerLevel l, ShipEntity e) {
		for (Entity p : e.getPassengers())
			if (p instanceof Player)
				return false;
		if (!l.hasChunkAt(e.blockPosition()))
			return true;
		Player near = l.getNearestPlayer(e, 224);
		return near == null || near.distanceTo(e) > 150 && unseen(l, e.position(), 60);
	}

	private static void appear(ServerLevel l, SettlementData data, CompoundTag r, Vec3 at, double[][] path, double prog) {
		BlockPos bp = BlockPos.containing(at);
		if (!l.isPositionEntityTicking(bp) || l.getNearestPlayer(at.x, at.y, at.z, 176, false) == null || !unseen(l, at.add(0, 6, 0), 56))
			return;
		boolean pirate = r.getInt("Kind") == ShipShapes.PIRATE;
		int sign = pirate && r.getInt("PDir") < 0 ? -1 : 1;
		float yaw = yawTo(at, at(path, prog + 10 * sign, at.y));
		spawnLive(l, data, r, at, yaw);
	}

	private static void spawnLive(ServerLevel l, SettlementData data, CompoundTag r, Vec3 at, float yaw) {
		ShipEntity e = ShipEntity.create(l, r.getInt("Kind"), r.getString("Id"), new Vec3(at.x, water(l), at.z), yaw);
		if (!l.addFreshEntity(e))
			return;
		int gen = r.getInt("Gen") + 1;
		r.putInt("Gen", gen);
		r.putUUID("Ent", e.getUUID());
		r.putBoolean("Live", true);
		r.putFloat("Yaw", yaw);
		for (Tag t : r.getList("Crew", Tag.TAG_COMPOUND)) {
			CompoundTag m = (CompoundTag) t;
			SettlerEntity s = crew(l, data, r, m, gen, new Vec3(e.getX(), e.getY() + ShipShapes.DECK_Y, e.getZ()), yaw);
			if (s != null)
				s.startRiding(e, true);
		}
		data.changed();
	}

	private static void vanish(ServerLevel l, SettlementData data, CompoundTag r, ShipEntity e) {
		dropCrew(l, r);
		e.ejectPassengers();
		e.discard();
		r.putBoolean("Live", false);
		data.changed();
	}

	/** Прибрати живих людей екіпажу (корабель пливе далі «на папері»). */
	private static void dropCrew(ServerLevel l, CompoundTag r) {
		for (Tag t : r.getList("Crew", Tag.TAG_COMPOUND)) {
			CompoundTag m = (CompoundTag) t;
			if (m.hasUUID("U") && l.getEntity(m.getUUID("U")) instanceof SettlerEntity s && isCrew(s)) {
				s.stopRiding();
				s.discard();
			}
		}
	}

	@Nullable
	private static Settlement home(SettlementData data, CompoundTag r, BlockPos at) {
		Settlement s = data.byId(r.getInt("Port"));
		if (s != null)
			return s;
		Settlement best = null;
		for (CompoundTag p : portList(data)) {
			Settlement o = data.byId(p.getInt("S"));
			if (o != null && (best == null || o.center.distSqr(at) < best.center.distSqr(at)))
				best = o;
		}
		return best;
	}

	private static List<CompoundTag> portList(SettlementData data) {
		List<CompoundTag> out = new ArrayList<>();
		for (Tag t : Ports.ports(data))
			out.add((CompoundTag) t);
		return out;
	}

	@Nullable
	private static SettlerEntity crew(ServerLevel l, SettlementData data, CompoundTag r, CompoundTag m, int gen, Vec3 at, float yaw) {
		SettlerEntity s = SettlementContent.settler.create(l);
		Settlement home = home(data, r, BlockPos.containing(at));
		if (s == null || home == null)
			return null;
		int role = m.getInt("Role");
		Profession prof = role == MERCHANT ? Profession.CHUMAK : Profession.FISHER;
		s.setupTraveler(home, Culture.byId(m.getString("Cu")), prof, m.getBoolean("F"), m.getString("N"), 0);
		s.setFace(m.getInt("Face"));
		CompoundTag j = new CompoundTag();
		j.putString("Id", r.getString("Id"));
		j.putInt("Gen", gen);
		j.putInt("P", m.getInt("P"));
		j.putInt("Role", role);
		j.putInt("Kind", r.getInt("Kind"));
		s.getPersistentData().put(NPC, j);
		if (r.getInt("Kind") == ShipShapes.PIRATE) {
			s.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(role == CAPTAIN || l.random.nextBoolean() ? Items.IRON_SWORD : Items.IRON_AXE));
			s.setDropChance(EquipmentSlot.MAINHAND, 0.15F);
		}
		if (role == MERCHANT)
			s.overrideOffers(goods(l.random));
		s.moveTo(at.x, at.y, at.z, yaw, 0);
		if (!l.addFreshEntity(s))
			return null;
		m.putUUID("U", s.getUUID());
		return s;
	}

	/** Заморський крам: те, чого в селі не зробиш, — а купують хліб, шкіру й мед у дорогу. */
	private static MerchantOffers goods(RandomSource rnd) {
		MerchantOffers o = new MerchantOffers();
		Object[][] sell = {{Items.SPYGLASS, 1, 8}, {Items.COCOA_BEANS, 6, 2}, {Items.SUGAR, 10, 1}, {Items.NAUTILUS_SHELL, 1, 6}, {Items.SEA_LANTERN, 2, 4},
				{Items.PRISMARINE_SHARD, 6, 2}, {Items.INK_SAC, 6, 1}, {Items.BAMBOO, 12, 1}, {Items.COMPASS, 1, 5}, {Items.MAP, 1, 3}, {Items.GLOW_INK_SAC, 3, 3},
				{Items.SPONGE, 1, 7}, {Items.TURTLE_EGG, 1, 9}, {Items.CACTUS, 4, 1}};
		List<Object[]> pool = new ArrayList<>(List.of(sell));
		for (int i = 0; i < 7 && !pool.isEmpty(); i++) {
			Object[] g = pool.remove(rnd.nextInt(pool.size()));
			o.add(new MerchantOffer(new ItemStack(Items.EMERALD, (int) g[2]), new ItemStack((Item) g[0], (int) g[1]), 6, 2, 0.05F));
		}
		Object[][] buy = {{Items.WHEAT, 20}, {Items.LEATHER, 6}, {Items.HONEY_BOTTLE, 3}, {Items.BREAD, 8}, {Items.WHITE_WOOL, 10}};
		for (int i = 0; i < 2; i++) {
			Object[] g = buy[rnd.nextInt(buy.length)];
			o.add(new MerchantOffer(new ItemStack((Item) g[0], (int) g[1]), new ItemStack(Items.EMERALD), 8, 2, 0.05F));
		}
		return o;
	}

	// ------------------------------------------------------------------ блоки корабля у світі

	/** Чи вміщається корабель: корпус нижче палуби — у воді, усе вище — у повітрі, місцевість завантажена. */
	static boolean fits(ServerLevel l, int kind, BlockPos heart, Direction f) {
		for (ShipEntity.Piece p : ShipEntity.shape(kind)) {
			BlockPos wp = ShipEntity.worldPos(heart, f, p.x(), p.y(), p.z());
			if (!l.isLoaded(wp))
				return false;
			BlockState st = l.getBlockState(wp);
			if (p.y() <= 0) {
				if (!st.getFluidState().is(FluidTags.WATER) || !st.canBeReplaced() && !st.is(Blocks.WATER))
					return false;
			} else if (!st.isAir())
				return false;
		}
		return true;
	}

	private static void placeBlocks(ServerLevel l, CompoundTag r, BlockPos heart, Direction f) {
		Rotation rot = ShipEntity.rotationFor(f);
		List<ShipEntity.Piece> sorted = new ArrayList<>(ShipEntity.shape(r.getInt("Kind")));
		sorted.sort(Comparator.comparingInt(ShipEntity.Piece::y));
		for (ShipEntity.Piece p : sorted) {
			BlockPos wp = ShipEntity.worldPos(heart, f, p.x(), p.y(), p.z());
			if (l.getBlockState(wp).getDestroySpeed(l, wp) < 0)
				continue;
			l.setBlock(wp, p.state().rotate(rot), FLAGS);
		}
		BlockPos chest = ShipEntity.worldPos(heart, f, ShipShapes.CHEST[0], ShipShapes.CHEST[1], ShipShapes.CHEST[2]);
		BlockEntity be = l.getBlockEntity(chest);
		if (be != null && r.contains("Chest", Tag.TAG_COMPOUND)) {
			be.load(r.getCompound("Chest"));
			be.setChanged();
		}
		r.putBoolean("Placed", true);
		r.putLong("Heart", heart.asLong());
		r.putInt("F", f.get2DDataValue());
	}

	private static void clearBlocks(ServerLevel l, CompoundTag r) {
		BlockPos heart = BlockPos.of(r.getLong("Heart"));
		Direction f = Direction.from2DDataValue(r.getInt("F"));
		BlockPos chest = ShipEntity.worldPos(heart, f, ShipShapes.CHEST[0], ShipShapes.CHEST[1], ShipShapes.CHEST[2]);
		BlockEntity be = l.getBlockEntity(chest);
		if (be != null) {
			r.put("Chest", be.saveWithoutMetadata());
			Clearable.tryClear(be);
		}
		List<ShipEntity.Piece> sorted = new ArrayList<>(ShipEntity.shape(r.getInt("Kind")));
		sorted.sort(Comparator.comparingInt(ShipEntity.Piece::y).reversed());
		for (ShipEntity.Piece p : sorted) {
			BlockPos wp = ShipEntity.worldPos(heart, f, p.x(), p.y(), p.z());
			BlockState cur = l.getBlockState(wp);
			if (cur.getDestroySpeed(l, wp) < 0)
				continue;
			BlockState to = p.y() <= 0 ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
			if (cur != to)
				l.setBlock(wp, to, FLAGS | Block.UPDATE_SUPPRESS_DROPS);
		}
		r.putBoolean("Placed", false);
	}

	/** Місце на палубі у світі (для споруди): локальні x, z; ноги — на настилі. */
	static Vec3 deck(ServerLevel l, CompoundTag r, int x, int z) {
		BlockPos heart = BlockPos.of(r.getLong("Heart"));
		Direction f = Direction.from2DDataValue(r.getInt("F"));
		return ShipEntity.local(heart.getX() + 0.5, water(l) + ShipShapes.DECK_Y, heart.getZ() + 0.5, f.toYRot(), x, z);
	}

	/** Сутність стає спорудою: блоки — у світ, люди сходять на ті самі місця палуби (без жодного стрибка). */
	private static void anchor(ServerLevel l, SettlementData data, CompoundTag r, ShipEntity e, BlockPos heart, Direction f) {
		placeBlocks(l, r, heart, f);
		List<Entity> riders = new ArrayList<>(e.getPassengers());
		List<Vec3> seats = new ArrayList<>();
		List<Float> yaws = new ArrayList<>();
		for (Entity p : riders) {
			int[] s = e.slotOf(p);
			seats.add(ShipEntity.local(e.getX(), e.getY() + ShipShapes.DECK_Y, e.getZ(), e.getYRot(), s[0], s[1]));
			yaws.add(e.getYRot() + s[2]);
		}
		for (int i = 0; i < riders.size(); i++) {
			Entity p = riders.get(i);
			Vec3 s = seats.get(i);
			p.stopRiding();
			if (p instanceof ServerPlayer sp)
				sp.teleportTo(s.x, s.y + 0.05, s.z);
			else
				p.moveTo(s.x, s.y + 0.05, s.z, yaws.get(i), 0);
		}
		e.discard();
		r.putBoolean("Live", false);
		data.changed();
	}

	/** Спорудою біля причалу, коли гравець підходить (а корабель доплив «на папері»): блоки й люди — поки ніхто не бачить. */
	private static void materializeAtBerth(ServerLevel l, SettlementData data, CompoundTag r) {
		CompoundTag port = Ports.port(data, r.getInt("Port"));
		if (port == null || !port.getBoolean("Built"))
			return;
		BlockPos heart = Ports.pos(port, "B");
		Vec3 c = new Vec3(heart.getX() + 0.5, heart.getY() + 4, heart.getZ() + 0.5);
		if (!Ports.loaded(l, heart, 12) || l.getNearestPlayer(c.x, c.y, c.z, 160, false) == null || !unseen(l, c, 40))
			return;
		Direction f = Ports.berthFacing(port);
		if (!fits(l, r.getInt("Kind"), heart, f))
			return;
		placeBlocks(l, r, heart, f);
		int gen = r.getInt("Gen") + 1;
		r.putInt("Gen", gen);
		for (Tag t : r.getList("Crew", Tag.TAG_COMPOUND)) {
			CompoundTag m = (CompoundTag) t;
			int[] s = ShipShapes.SLOTS[m.getInt("P") % ShipShapes.SLOTS.length];
			crew(l, data, r, m, gen, deck(l, r, s[0], s[1]).add(0, 0.05, 0), f.toYRot() + s[2]);
		}
		data.changed();
	}

	/** Біля причалу щойно прибув (сутністю — стати спорудою; «на папері» — просто записати). */
	private static void arrive(ServerLevel l, SettlementData data, CompoundTag r, @Nullable ShipEntity e) {
		int dest = destination(data, r);
		CompoundTag port = Ports.port(data, dest);
		if (port == null) {
			r.putInt("State", BERTH);
			r.putLong("Since", l.getGameTime());
			return;
		}
		Direction f = Ports.berthFacing(port);
		BlockPos heart = Ports.pos(port, "B");
		if (e != null) {
			float dy = Mth.wrapDegrees(f.toYRot() - e.getYRot());
			if (Math.abs(dy) > 0.3 || e.distanceToSqr(heart.getX() + 0.5, e.getY(), heart.getZ() + 0.5) > 0.01) {
				e.setYRot(e.getYRot() + Mth.clamp(dy, -2F, 2F));
				double dx = heart.getX() + 0.5 - e.getX(), dz = heart.getZ() + 0.5 - e.getZ(), d = Math.sqrt(dx * dx + dz * dz);
				if (d > 1e-4)
					e.setPos(e.getX() + dx / d * Math.min(d, 0.08), e.getY(), e.getZ() + dz / d * Math.min(d, 0.08));
				return;
			}
			e.setYRot(f.toYRot());
			e.setPos(heart.getX() + 0.5, water(l), heart.getZ() + 0.5);
			if (port.getBoolean("Built") && fits(l, r.getInt("Kind"), heart, f))
				anchor(l, data, r, e, heart, f);
		}
		r.putInt("State", BERTH);
		r.putInt("Port", dest);
		r.putLong("Since", l.getGameTime());
		r.putLong("Soon", 0);
		r.remove("FareTo");
		say(l, r, CAPTAIN, "Пришвартувались! " + Ports.name(data, dest) + ", приймай гостей!");
		if (r.getBoolean("Placed"))
			l.playSound(null, heart, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.2F, 0.8F);
	}

	/** Обрати шлях від нинішнього порту: замовлений пасажиром або будь-який інший. */
	private static boolean chooseRoute(ServerLevel l, SettlementData data, CompoundTag r) {
		int port = r.getInt("Port"), fare = r.contains("FareTo") ? r.getInt("FareTo") : -1;
		List<String[]> options = new ArrayList<>();
		for (Tag t : Ports.routes(data)) {
			CompoundTag rt = (CompoundTag) t;
			if (rt.getInt("A") == port)
				options.add(new String[] {rt.getString("K"), "1", String.valueOf(rt.getInt("B"))});
			else if (rt.getInt("B") == port)
				options.add(new String[] {rt.getString("K"), "-1", String.valueOf(rt.getInt("A"))});
		}
		if (options.isEmpty())
			return false;
		String[] pick = null;
		for (String[] o : options)
			if (Integer.parseInt(o[2]) == fare)
				pick = o;
		if (pick == null)
			pick = options.get(l.random.nextInt(options.size()));
		r.putString("Route", pick[0]);
		r.putInt("Dir", Integer.parseInt(pick[1]));
		r.putDouble("Prog", 0);
		return path(data, r) != null;
	}

	/** Відплиття: екіпаж сходиться на палубу (а пасажир, що заплатив, — теж), тоді блоки знову стають кораблем-сутністю. */
	private static void board(ServerLevel l, SettlementData data, CompoundTag r) {
		long now = l.getGameTime(), waited = now - r.getLong("BoardT");
		BlockPos heart = BlockPos.of(r.getLong("Heart"));
		if (!r.getBoolean("Placed")) {
			r.putInt("State", r.getInt("Kind") == ShipShapes.PIRATE ? SAIL : BERTH);
			return;
		}
		if (!Ports.loaded(l, heart, 12))
			return; // місцевість не завантажена — корабель чекає, як стояв
		Direction f = Direction.from2DDataValue(r.getInt("F"));
		AABB deckBox = deckBox(l, r);
		List<SettlerEntity> aboard = new ArrayList<>();
		boolean ready = true;
		for (Tag t : r.getList("Crew", Tag.TAG_COMPOUND)) {
			CompoundTag m = (CompoundTag) t;
			SettlerEntity s = m.hasUUID("U") && l.getEntity(m.getUUID("U")) instanceof SettlerEntity se && se.isAlive() ? se : null;
			if (s == null)
				continue;
			if (deckBox.contains(s.position()))
				aboard.add(s);
			else
				ready = false;
		}
		ServerPlayer fare = r.hasUUID("Fare") ? l.getServer().getPlayerList().getPlayer(r.getUUID("Fare")) : null;
		if (fare != null && fare.level() == l && fare.distanceToSqr(heart.getX(), heart.getY(), heart.getZ()) < 48 * 48 && !deckBox.contains(fare.position()) && waited < 2400)
			ready = false;
		if (!ready && waited < 1200)
			return;
		// хто не встиг на борт — лишається на березі (зникає, лише коли ніхто не бачить); сам корабель — чекає
		if (!ready) {
			for (Tag t : r.getList("Crew", Tag.TAG_COMPOUND)) {
				CompoundTag m = (CompoundTag) t;
				if (m.hasUUID("U") && l.getEntity(m.getUUID("U")) instanceof SettlerEntity s && !aboard.contains(s) && unseen(l, s.position().add(0, 1, 0), 24))
					s.discard();
			}
		}
		boolean pirate = r.getInt("Kind") == ShipShapes.PIRATE;
		if (!pirate && !chooseRoute(l, data, r)) {
			r.putInt("State", BERTH);
			r.putLong("Since", now);
			r.putLong("Soon", 0);
			return;
		}
		List<Player> guests = l.getEntitiesOfClass(Player.class, deckBox, p -> !p.isSpectator() && !p.isPassenger());
		clearBlocks(l, r);
		ShipEntity e = ShipEntity.create(l, r.getInt("Kind"), r.getString("Id"), new Vec3(heart.getX() + 0.5, water(l), heart.getZ() + 0.5), f.toYRot());
		if (!l.addFreshEntity(e)) {
			placeBlocks(l, r, heart, f);
			return;
		}
		r.putUUID("Ent", e.getUUID());
		r.putBoolean("Live", true);
		r.putFloat("Yaw", f.toYRot());
		aboard.sort(Comparator.comparingInt(s -> tag(s).getInt("P")));
		for (SettlerEntity s : aboard) {
			s.leaveSpot();
			s.getNavigation().stop();
			s.startRiding(e, true);
			s.travelActivity(SettlerEntity.IDLE);
		}
		for (Player p : guests) {
			p.startRiding(e, true);
			p.displayClientMessage(Component.literal("§7Ти на палубі «" + r.getString("Name") + "». Присядь (Shift) — і зійдеш за борт."), true);
		}
		r.putInt("State", SAIL);
		r.remove("Fare");
		r.putLong("Soon", 0);
		l.playSound(null, heart, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.2F, 0.7F);
		data.changed();
	}

	private static AABB deckBox(ServerLevel l, CompoundTag r) {
		Vec3 a = deck(l, r, -3, -9), b = deck(l, r, 3, 10);
		return new AABB(a.x, a.y - 1.2, a.z, b.x, a.y + 5, b.z);
	}

	/** Пірати вночі: стати на якір просто тут (якщо вода глибока й нічого не заважає). */
	private static void tryAnchor(ServerLevel l, CompoundTag r, ShipEntity e) {
		Direction f = Direction.fromYRot(e.getYRot());
		BlockPos heart = BlockPos.containing(e.getX(), water(l), e.getZ());
		CompoundTag pnear = null;
		SettlementData data = SettlementData.get(l);
		for (CompoundTag p : portList(data))
			if (Ports.pos(p, "B").distSqr(heart) < 150 * 150)
				pnear = p;
		if (pnear != null || !fits(l, r.getInt("Kind"), heart, f))
			return;
		r.putLong("Heart", heart.asLong());
		r.putInt("F", f.get2DDataValue());
		r.putInt("State", STOP);
		r.putLong("Night", nightId(l));
	}

	// ------------------------------------------------------------------ люди екіпажу

	private static void say(ServerLevel l, CompoundTag r, int role, String text) {
		for (Tag t : r.getList("Crew", Tag.TAG_COMPOUND)) {
			CompoundTag m = (CompoundTag) t;
			if (m.getInt("Role") == role && m.hasUUID("U") && l.getEntity(m.getUUID("U")) instanceof SettlerEntity s && l.getNearestPlayer(s, 32) != null) {
				s.say(text);
				return;
			}
		}
	}

	/** Раз на пів секунди: на ходу — стоїть на своєму місці палуби; біля причалу — до своєї справи; пірати — б'ються. */
	static void tickNpc(SettlerEntity e) {
		if (!isCrew(e) || e.tickCount % 10 != 4 || !(e.level() instanceof ServerLevel l))
			return;
		CompoundTag j = tag(e);
		SettlementData data = SettlementData.get(l);
		CompoundTag r = record(data, j.getString("Id"));
		if (r == null || r.getInt("Gen") != j.getInt("Gen") || !r.getBoolean("Placed") && !(e.getVehicle() instanceof ShipEntity)) {
			// «двійник» корабля, що вже деінде — зникає, коли ніхто не бачить
			if (e.getVehicle() instanceof ShipEntity && r != null && r.getBoolean("Live"))
				return;
			if (l.getNearestPlayer(e, 24) == null && unseen(l, e.position().add(0, 1, 0), 16)) {
				e.stopRiding();
				e.discard();
			}
			return;
		}
		if (e.getVehicle() instanceof ShipEntity) {
			e.getNavigation().stop();
			if (e.activity() != SettlerEntity.IDLE && e.activity() != SettlerEntity.TALK)
				e.travelActivity(SettlerEntity.IDLE);
			if (l.random.nextInt(60) == 0 && l.getNearestPlayer(e, 8) != null)
				e.say(sailLine(j.getInt("Role"), j.getInt("Kind"), l.random));
			return;
		}
		if (e.travelPaused()) {
			e.getNavigation().stop();
			return;
		}
		int role = j.getInt("Role"), state = r.getInt("State"), h = Village.hour(l);
		boolean pirate = j.getInt("Kind") == ShipShapes.PIRATE, night = h >= 21 || h < 5;
		if (pirate && fight(l, r, e))
			return;
		if (!night && e.getPose() == Pose.SLEEPING) {
			e.setPose(Pose.STANDING);
			e.travelActivity(SettlerEntity.IDLE);
		}
		int[] slot = ShipShapes.SLOTS[j.getInt("P") % ShipShapes.SLOTS.length];
		Vec3 post = deck(l, r, slot[0], slot[1]);
		float face = Direction.from2DDataValue(r.getInt("F")).toYRot() + slot[2];
		int act = SettlerEntity.IDLE;
		if (state == BOARD) {
			act = SettlerEntity.IDLE;
		} else if (role == MERCHANT && !night && !pirate) {
			CompoundTag port = Ports.port(data, r.getInt("Port"));
			if (port != null) {
				Direction d = Ports.dir(port), side = d.getClockWise();
				BlockPos spot = Ports.pos(port, "E").relative(d, -1).relative(side, 2);
				post = new Vec3(spot.getX() + 0.5, port.getInt("W") + 3, spot.getZ() + 0.5);
				face = d.getClockWise().getOpposite().toYRot();
				act = SettlerEntity.SELL;
			}
		} else if (role == SAILOR || role == PIRATE) {
			act = night && !pirate ? SettlerEntity.SLEEP : (j.getInt("P") + h) % 3 == 0 ? SettlerEntity.SIT : (j.getInt("P") + h) % 3 == 1 ? SettlerEntity.TALK : SettlerEntity.IDLE;
		}
		if (e.distanceToSqr(post) > 1.2) {
			if (e.getPose() == Pose.SLEEPING)
				e.setPose(Pose.STANDING);
			if (e.getNavigation().isDone() || e.tickCount % 40 == 4)
				e.getNavigation().moveTo(post.x, post.y, post.z, 0.7);
			if (e.activity() != SettlerEntity.IDLE)
				e.travelActivity(SettlerEntity.IDLE);
			return;
		}
		e.getNavigation().stop();
		if (act == SettlerEntity.SLEEP) {
			if (e.getPose() != Pose.SLEEPING) {
				e.setPose(Pose.SLEEPING);
				e.travelActivity(SettlerEntity.SLEEP);
			}
			return;
		}
		e.setYRot(face);
		e.setYBodyRot(face);
		if (e.activity() != act)
			e.travelActivity(act);
		if (l.random.nextInt(50) == 0 && l.getNearestPlayer(e, 9) != null)
			e.say(portLine(role, pirate, l.random));
	}

	/** Пірати: хто вдарив чи заліз на палубу — на того з шаблею. */
	private static boolean fight(ServerLevel l, CompoundTag r, SettlerEntity e) {
		Player target = null;
		if (e.getLastHurtByMob() instanceof Player p && p.isAlive() && !p.isCreative())
			target = p;
		long now = l.getGameTime();
		if (target == null && r.hasUUID("Aggro") && now - r.getLong("AggroT") < 1200 && l.getPlayerByUUID(r.getUUID("Aggro")) instanceof ServerPlayer p && p.isAlive() && !p.isCreative()
				&& !p.isSpectator() && p.distanceToSqr(e) < 20 * 20)
			target = p;
		if (target == null && r.getBoolean("Placed")) {
			AABB box = deckBox(l, r).inflate(2);
			for (Player p : l.getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isCreative() && !p.isSpectator()))
				if (target == null || p.distanceToSqr(e) < target.distanceToSqr(e))
					target = p;
		}
		if (target == null)
			return false;
		if (!r.hasUUID("Aggro") || !r.getUUID("Aggro").equals(target.getUUID()) || now - r.getLong("AggroT") > 1200)
			e.say(tag(e).getInt("Role") == CAPTAIN ? "На абордаж його, хлопці! Живим не випускати!" : "Ага, гостинець сам приплив!");
		r.putUUID("Aggro", target.getUUID());
		r.putLong("AggroT", now);
		if (e.getPose() == Pose.SLEEPING)
			e.setPose(Pose.STANDING);
		if (e.activity() != SettlerEntity.IDLE)
			e.travelActivity(SettlerEntity.IDLE);
		e.getLookControl().setLookAt(target, 30, 30);
		if (e.distanceToSqr(target) > 2.6 * 2.6) {
			e.getNavigation().moveTo(target, 1.0);
			return true;
		}
		e.getNavigation().stop();
		CompoundTag j = tag(e);
		if (e.tickCount - j.getInt("Hit") >= 20) {
			j.putInt("Hit", e.tickCount);
			e.swing(InteractionHand.MAIN_HAND);
			if (target.hurt(e.damageSources().mobAttack(e), 5F))
				target.knockback(0.35, e.getX() - target.getX(), e.getZ() - target.getZ());
		}
		return true;
	}

	private static String sailLine(int role, int kind, RandomSource r) {
		if (kind == ShipShapes.PIRATE)
			return new String[] {"Хе, а що це за човник за кормою?", "Тримай курс, стерновий!", "Ніч буде темна — саме для нас."}[r.nextInt(3)];
		return switch (role) {
			case CAPTAIN -> new String[] {"Вітер попутний — до вечора будемо.", "Тримай курс, не спи за стерном!", "Море сьогодні лагідне, слава Богу."}[r.nextInt(3)];
			case MERCHANT -> new String[] {"Аби лиш крам не підмок...", "У порту ціна буде добра, от побачиш."}[r.nextInt(2)];
			default -> new String[] {"Гей, підтягни шкот!", "Бачу берег!", "Чайки над водою — до гарної погоди."}[r.nextInt(3)];
		};
	}

	private static String portLine(int role, boolean pirate, RandomSource r) {
		if (pirate)
			return new String[] {"Чого вилупився? Пливи собі, поки цілий.", "Тихо... хтось гребе?"}[r.nextInt(2)];
		return switch (role) {
			case CAPTAIN -> new String[] {"Кому за море — підходь, візьму недорого!", "Завтра зранку відчалюємо."}[r.nextInt(2)];
			case MERCHANT -> new String[] {"Заморський крам! Такого в селі не знайдеш!", "Підходь, глянь — какао, підзорні труби, черепашки!", "Купую хліб і шкіру в дорогу!"}[r
					.nextInt(3)];
			default -> new String[] {"Нарешті суходіл під ногами... хоч і дошки.", "Ох і хитало вчора!", "Дай-но відпочити, весь день линви тягав."}[r.nextInt(3)];
		};
	}

	// ------------------------------------------------------------------ розмова

	static String title(SettlerEntity e) {
		SettlementData data = e.level() instanceof ServerLevel l ? SettlementData.get(l) : null;
		CompoundTag r = data == null ? null : record(data, tag(e).getString("Id"));
		String ship = r == null ? "" : " «" + r.getString("Name") + "»";
		boolean pirate = tag(e).getInt("Kind") == ShipShapes.PIRATE;
		return switch (tag(e).getInt("Role")) {
			case CAPTAIN -> pirate ? "Піратський капітан" + ship : "Капітан корабля" + ship;
			case MERCHANT -> e.female() ? "Заморська купчиха" + ship : "Заморський купець" + ship;
			case PIRATE -> "Морський розбійник" + ship;
			default -> "Матрос" + ship;
		};
	}

	static String greeting(SettlerEntity e) {
		SettlementData data = e.level() instanceof ServerLevel l ? SettlementData.get(l) : null;
		CompoundTag r = data == null ? null : record(data, tag(e).getString("Id"));
		String name = r == null ? "корабля" : "«" + r.getString("Name") + "»";
		if (tag(e).getInt("Kind") == ShipShapes.PIRATE)
			return tag(e).getInt("Role") == CAPTAIN ? "Ти на моїй палубі, сухопутний. Гаманець — або за борт." : "Ге-ге, хто це до нас завітав?";
		return switch (tag(e).getInt("Role")) {
			case CAPTAIN -> "Я капітан " + name + ". Ходимо між портами цього моря — кому треба за море, беру на борт.";
			case MERCHANT -> "Вітаю, добродію! Привезли з-за моря такого, чого ви тут і не бачили. Глянь, не пожалкуєш.";
			default -> "Капітан там, біля каюти. А я — матрос, моє діло линви.";
		};
	}

	/** Порти, куди веде шлях від порту, де стоїть корабель (до чотирьох). */
	private static List<Integer> destinations(SettlementData data, int port) {
		List<Integer> out = new ArrayList<>();
		for (Tag t : Ports.routes(data)) {
			CompoundTag rt = (CompoundTag) t;
			if (rt.getInt("A") == port && !out.contains(rt.getInt("B")))
				out.add(rt.getInt("B"));
			else if (rt.getInt("B") == port && !out.contains(rt.getInt("A")))
				out.add(rt.getInt("A"));
		}
		return out.size() > 4 ? out.subList(0, 4) : out;
	}

	static void options(ServerPlayer sp, SettlerEntity e, ListTag opts) {
		SettlementData data = SettlementData.get(sp.serverLevel());
		CompoundTag r = record(data, tag(e).getString("Id"));
		if (r == null || r.getInt("Kind") == ShipShapes.PIRATE || tag(e).getInt("Role") != CAPTAIN || r.getInt("State") != BERTH || !r.getBoolean("Placed"))
			return;
		Settlement here = data.byId(r.getInt("Port"));
		if (here == null)
			return;
		List<Integer> dests = destinations(data, here.id);
		for (int i = 0; i < dests.size(); i++) {
			Settlement to = data.byId(dests.get(i));
			if (to != null)
				Services.opt(opts, "Плисти до " + to.name + " — " + Services.price(Services.travelPrice(here, to)), PASSAGE + i);
		}
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		SettlementData data = SettlementData.get(sp.serverLevel());
		CompoundTag r = record(data, tag(e).getString("Id"));
		if (r == null || a < PASSAGE || a >= PASSAGE + 4 || r.getInt("State") != BERTH)
			return;
		Settlement here = data.byId(r.getInt("Port"));
		List<Integer> dests = here == null ? List.of() : destinations(data, here.id);
		if (a - PASSAGE >= dests.size())
			return;
		Settlement to = data.byId(dests.get(a - PASSAGE));
		if (to == null)
			return;
		int price = Services.travelPrice(here, to);
		if (!Services.pay(sp, price)) {
			Dialogue.open(sp, e, "За так у море не беру: " + Services.price(price) + " — і палуба твоя.");
			return;
		}
		r.putInt("FareTo", to.id);
		r.putUUID("Fare", sp.getUUID());
		r.putLong("Soon", sp.serverLevel().getGameTime() + 300);
		data.changed();
		Dialogue.open(sp, e, "По руках! Ставай на палубу, ближче до каюти. Ставимо вітрила — і за вітром до " + to.name + ".");
	}

	// ------------------------------------------------------------------ смерть

	/** Хтось із екіпажу загинув: з корабля його вже не буде. */
	static void died(Entity victim) {
		if (!(victim instanceof SettlerEntity e) || !isCrew(e) || !(e.level() instanceof ServerLevel l))
			return;
		SettlementData data = SettlementData.get(l);
		CompoundTag r = record(data, tag(e).getString("Id"));
		if (r == null)
			return;
		ListTag crew = r.getList("Crew", Tag.TAG_COMPOUND);
		for (int i = crew.size() - 1; i >= 0; i--)
			if (crew.getCompound(i).getInt("P") == tag(e).getInt("P"))
				crew.remove(i);
		data.changed();
	}

	/** Пірата вбито гравцем: найближчий порт дякує. */
	static void pirateKilled(ServerPlayer sp, SettlerEntity e, SettlementData data) {
		e.spawnAtLocation(new ItemStack(Items.EMERALD, 1 + sp.getRandom().nextInt(tag(e).getInt("Role") == CAPTAIN ? 6 : 3)));
		Settlement best = null;
		for (CompoundTag p : portList(data)) {
			Settlement o = data.byId(p.getInt("S"));
			if (o != null && (best == null || o.center.distSqr(e.blockPosition()) < best.center.distSqr(e.blockPosition())))
				best = o;
		}
		if (best != null) {
			best.addRep(sp.getUUID(), 5);
			data.changed();
			sp.displayClientMessage(Component.literal("§a" + best.name + " дякує: одним морським розбійником менше."), true);
		}
	}

	// ------------------------------------------------------------------ перевірка

	static String debug(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		StringBuilder b = new StringBuilder(Ports.debug(sp)).append("\n§6Кораблі:");
		ListTag list = all(data);
		if (list.isEmpty())
			b.append(" §7жодного (з'являються, коли між портами прокладено шлях)");
		String[] st = {"пливе", "біля причалу", "відчалює", "на якорі", "стає на якір"};
		for (Tag t : list) {
			CompoundTag r = (CompoundTag) t;
			b.append("\n§e ").append(r.getInt("Kind") == ShipShapes.PIRATE ? "☠ " : "⚓ ").append(r.getString("Name")).append("§7 — ").append(st[Mth.clamp(r.getInt("State"), 0, 4)]);
			double[][] p = r.getInt("State") == SAIL ? path(data, r) : null;
			if (p != null) {
				Vec3 at = at(p, r.getDouble("Prog"), 0);
				b.append(" ").append((int) at.x).append(" ").append((int) at.z).append(" (").append((int) Math.sqrt(sp.distanceToSqr(at.x, sp.getY(), at.z))).append(" бл.)");
				if (r.getBoolean("Wander"))
					b.append(", мандрує відкритим морем");
				else if (r.getInt("Kind") != ShipShapes.PIRATE)
					b.append(" до ").append(Ports.name(data, destination(data, r)));
			} else if (r.getInt("Port") >= 0)
				b.append(" у ").append(Ports.name(data, r.getInt("Port")));
			b.append(r.getBoolean("Live") ? ", сутністю" : r.getBoolean("Placed") ? ", спорудою" : ", «на папері»").append(", екіпаж ").append(r.getList("Crew", Tag.TAG_COMPOUND).size());
		}
		return b.toString();
	}

	/** Для перевірки: купця — до найближчого порту (за 200 блоків до причалу), щоб побачити, як він пришвартується. */
	static String bringTrader(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag port = null;
		for (CompoundTag p : portList(data))
			if (p.getBoolean("Built") && (port == null || Ports.pos(p, "B").distSqr(sp.blockPosition()) < Ports.pos(port, "B").distSqr(sp.blockPosition())))
				port = p;
		if (port == null)
			return "§cЗбудованих портів ще нема (/olenchik more port біля приморського селища).";
		int sid = port.getInt("S");
		CompoundTag route = null;
		for (Tag t : Ports.routes(data))
			if (((CompoundTag) t).getInt("A") == sid || ((CompoundTag) t).getInt("B") == sid)
				route = (CompoundTag) t;
		if (route == null)
			return "§c" + Ports.name(data, sid) + ": морського шляху до іншого порту ще нема (потрібні два порти одного моря).";
		CompoundTag r = null;
		for (Tag t : all(data))
			if (((CompoundTag) t).getInt("Kind") == ShipShapes.TRADE && !((CompoundTag) t).getBoolean("Placed") && !((CompoundTag) t).getBoolean("Wander"))
				r = (CompoundTag) t;
		if (r == null) {
			r = create(data, ShipShapes.TRADE, l.random);
			all(data).add(r);
		}
		ShipEntity e = entity(l, r);
		if (e != null)
			vanish(l, data, r, e);
		r.putString("Route", route.getString("K"));
		r.putInt("Dir", route.getInt("B") == sid ? 1 : -1);
		double[][] p = path(data, r);
		if (p == null)
			return "§cШлях зламаний.";
		r.putDouble("Prog", Math.max(0, total(p) - 200));
		r.putInt("State", SAIL);
		data.changed();
		return "§aКупецький «" + r.getString("Name") + "» за 200 блоків від " + Ports.name(data, sid) + " — з'явиться, щойно ти відвернешся, і пришвартується за пару хвилин.";
	}

	/** Для перевірки: мандрівний купецький корабель повз гравця (треба стояти біля відкритого моря). */
	static String bringWanderer(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		if (!wander(l, data, all(data), sp))
			return "§cТут нема відкритого моря: потрібен океан (не річка й не озеро) завглибшки від 4 блоків, щоб шлях кроків на 340 пройшов за 50–120 блоків від тебе.";
		return "§aМандрівний купецький корабель уже в морі — з'явиться, щойно відвернешся, і пропливе повз. §7/olenchik more — де він.";
	}

	/** Для перевірки: піратів — на найближчу до гравця точку морського шляху. */
	static String bringPirates(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag best = null;
		double bestD = 1e18, bestProg = 0;
		for (Tag t : Ports.routes(data)) {
			CompoundTag probe = new CompoundTag();
			probe.putString("Route", ((CompoundTag) t).getString("K"));
			probe.putInt("Dir", 1);
			double[][] p = path(data, probe);
			if (p == null)
				continue;
			for (double[] q : p) {
				double d = (q[0] - sp.getX()) * (q[0] - sp.getX()) + (q[1] - sp.getZ()) * (q[1] - sp.getZ());
				if (d < bestD) {
					bestD = d;
					best = probe;
					bestProg = q[2];
				}
			}
		}
		if (best == null)
			return "§cМорських шляхів ще нема.";
		CompoundTag r = null;
		for (Tag t : all(data))
			if (((CompoundTag) t).getInt("Kind") == ShipShapes.PIRATE && !((CompoundTag) t).getBoolean("Placed"))
				r = (CompoundTag) t;
		if (r == null) {
			r = create(data, ShipShapes.PIRATE, l.random);
			all(data).add(r);
		}
		ShipEntity e = entity(l, r);
		if (e != null)
			vanish(l, data, r, e);
		r.putString("Route", best.getString("Route"));
		r.putInt("Dir", 1);
		r.putDouble("Prog", bestProg);
		r.putInt("PDir", 1);
		r.putInt("State", SAIL);
		r.remove("Night");
		data.changed();
		return "§aПіратська «" + r.getString("Name") + "» на шляху за " + (int) Math.sqrt(bestD) + " бл. від тебе. Уночі стане на якір (не ближче 150 блоків до порту).";
	}
}
