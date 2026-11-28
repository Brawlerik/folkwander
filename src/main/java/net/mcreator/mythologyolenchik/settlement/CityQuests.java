package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.mcreator.mythologyolenchik.forest.ForestStory.Opt;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Сім справ ратуші (план автора, розд. IV). Видає писар у канцелярії від імені війта, по одній, наступну — назавтра.
 * 1 — зникла скарбниця (троє підозрюваних, хтось бреше); 2 — вартовий бере побори (докази від крамарів, а далі — здати або
 * взяти частку); 3 — боротьба за посаду війта (двоє міщан, кого підтримає гравець — той і стає війтом); 4 — заборонена
 * торгівля (дивні обереги, сліди нечистого біля цвинтаря); 5 — суперечка цехів (хто кого обдурив); 6 — зниклі мешканці
 * (влада мовчить — сказати людям правду чи ні); 7 — загроза місту (ватага розбійників, війт кличе на допомогу).
 *
 * Рішення гравця мінять репутацію в місті, «Настрій» міщан (Mood) і силу варти (Watch), а вибір війта — ім'я війта.
 * Стан — у s.extra «CityQ».
 */
final class CityQuests {
	private CityQuests() {
	}

	private static final String[] TITLES = {"", "Зникла скарбниця", "Побори на брамі", "Хто буде війтом", "Заборонена торгівля", "Суперечка цехів", "Зниклі мешканці",
			"Загроза місту"};

	private static CompoundTag q(Settlement s) {
		return s.extra.getCompound("CityQ");
	}

	private static void save(Settlement s, CompoundTag t, ServerLevel l) {
		s.extra.put("CityQ", t);
		SettlementData.get(l).changed();
	}

	private static boolean mine(CompoundTag t, ServerPlayer sp) {
		return t.getInt("Q") > 0 && sp.getUUID().toString().equals(t.getString("P"));
	}

	private static String name(Settlement s, String uuid) {
		Resident r = uuid.isEmpty() ? null : s.resident(UUID.fromString(uuid));
		return r == null ? "хтось" : r.name;
	}

	private static String role(SettlerEntity e) {
		return e.getName().getString() + " · " + e.profession().title(e.settlement() == null ? Culture.NADDNIPRO : e.settlement().culture, e.female());
	}

	private static void rep(ServerLevel l, Settlement s, ServerPlayer sp, int d) {
		s.addRep(sp.getUUID(), d);
		SettlementData.get(l).changed();
		sp.displayClientMessage(Component.literal((d >= 0 ? "§aРепутація в місті +" : "§cРепутація в місті ") + d), true);
	}

	private static void mood(CompoundTag t, int d) {
		t.putInt("Mood", t.getInt("Mood") + d);
	}

	private static void finish(ServerLevel l, Settlement s, ServerPlayer sp, CompoundTag t, String msg) {
		int q = t.getInt("Q");
		t.putInt("Done", t.getInt("Done") | 1 << q);
		t.putInt("Q", 0);
		t.putInt("Step", 0);
		t.putInt("Mask", 0);
		t.putLong("Next", Village.day(l) + 1);
		save(s, t, l);
		sp.displayClientMessage(Component.literal("§6Справу «" + TITLES[q] + "» закрито. §7" + msg), false);
	}

	private static boolean pay(ServerPlayer p, int n) {
		int have = 0;
		for (ItemStack st : p.getInventory().items)
			if (st.is(Items.EMERALD))
				have += st.getCount();
		if (have < n)
			return false;
		for (ItemStack st : p.getInventory().items)
			if (st.is(Items.EMERALD) && n > 0) {
				int k = Math.min(n, st.getCount());
				st.shrink(k);
				n -= k;
			}
		return true;
	}

	private static void give(ServerPlayer p, ItemStack st) {
		if (!p.getInventory().add(st))
			p.drop(st, false);
	}

	/** Дорослі жителі міста, що підходять (без писаря й священника), — до n штук, сталий порядок від зерна. */
	private static List<String> pick(Settlement s, int n, long seed, java.util.function.Predicate<Resident> ok) {
		List<Resident> pool = new ArrayList<>();
		for (Resident r : s.residents)
			if (!r.dead && !r.child && r.uuid != null && r.profession != Profession.SCRIBE && r.profession != Profession.PRIEST && ok.test(r))
				pool.add(r);
		List<String> out = new ArrayList<>();
		java.util.Random rnd = new java.util.Random(seed);
		while (!pool.isEmpty() && out.size() < n)
			out.add(pool.remove(rnd.nextInt(pool.size())).uuid.toString());
		return out;
	}

	private static boolean keeper(Settlement s, Resident r) {
		Building b = s.building(r.home);
		return b != null && b.type() == BuildingType.SHOP && CityShops.kind(b).keeper == r.profession;
	}

	// ================================================================== розмови

	static boolean interact(ServerPlayer sp, SettlerEntity e) {
		Settlement s = e.settlement();
		if (s == null || !CityLife.city(s))
			return false;
		ServerLevel l = sp.serverLevel();
		CompoundTag t = q(s);
		if (e.profession() == Profession.SCRIBE && !e.child()) {
			scribe(sp, e, s, l, t);
			return true;
		}
		if (!mine(t, sp))
			return false;
		String u = e.getUUID().toString();
		return switch (t.getInt("Q")) {
			case 1 -> treasury(sp, e, s, l, t, u);
			case 2 -> bribes(sp, e, s, l, t, u);
			case 3 -> election(sp, e, s, l, t, u);
			case 4 -> forbidden(sp, e, s, l, t, u);
			case 5 -> guilds(sp, e, s, l, t, u);
			default -> false;
		};
	}

	private static void scribe(ServerPlayer sp, SettlerEntity e, Settlement s, ServerLevel l, CompoundTag t) {
		String who = role(e);
		int q = t.getInt("Q");
		List<Opt> opts = new ArrayList<>();
		if (q > 0 && !mine(t, sp)) {
			ForestStory.show(sp, e, who, "Пан війт уже доручив справу «" + TITLES[q] + "» іншому. Приходь, як упорається.", List.of(ForestStory.bye("Гаразд")));
			return;
		}
		if (q > 0) {
			scribeStep(sp, e, s, l, t, q, who);
			return;
		}
		int done = t.getInt("Done"), next = 0;
		for (int k = 1; k <= 7 && next == 0; k++)
			if ((done & 1 << k) == 0)
				next = k;
		if (next == 0) {
			int mood = t.getInt("Mood");
			ForestStory.show(sp, e, who, "Усі справи міста владнано. " + (mood > 1 ? "Люди тебе поважають — кажуть, з тобою місту пощастило." : mood < -1 ? "Тільки ж люди тепер косо дивляться… Не все ти зробив по совісті." : "Місто пам'ятає, хто йому допоміг."),
					List.of(ForestStory.bye("Бувай")));
			return;
		}
		if (Village.day(l) < t.getLong("Next")) {
			ForestStory.show(sp, e, who, "На сьогодні справ для тебе нема. Завтра заходь — у ратуші завжди щось та є.", List.of(ForestStory.bye("Добре")));
			return;
		}
		if (s.rep(sp.getUUID()) < -10) {
			ForestStory.show(sp, e, who, "Пан війт велів тобі нічого не доручати. Спершу зароби в людей добре слово.", List.of(ForestStory.bye("Зрозумів")));
			return;
		}
		final int nq = next;
		String[] pitch = {"", "Біда: зі скарбниці ратуші зникла міська каса. Ключі мали троє. Розпитай їх — хтось із них бреше.",
				"Крамарі скаржаться: хтось із воротарів бере з них побори, незаконно. Розпитай крамарів, а як матимеш докази — поговори з вартою.",
				"Скоро вибори війта. Двоє міщан змагаються за посаду. Послухай обох, а тоді скажи, кого підтримаєш, — твоє слово тут важить.",
				"По місту ходять дивні обереги, теплі на дотик. Кажуть, продають їх у крамниці, а беруть — бозна в кого. Розвідай.",
				"Два цехи сваряться: кожен каже, що другий його обдурив. Вислухай обох, знайди свідка й розсуди.",
				"Тихо скажу: за тиждень зникли двоє людей. Війт велить мовчати, щоб не було паніки. Подивись уночі біля цвинтаря — там бачили вогники.",
				"Від застав прийшла звістка: до міста йде ватага розбійників. Пан війт збирає варту й просить тебе стати з нами."};
		opts.add(new Opt("Берусь: «" + TITLES[nq] + "»", () -> start(sp, e, s, l, t, nq)));
		opts.add(ForestStory.bye("Іншим разом"));
		ForestStory.show(sp, e, who, pitch[nq], opts);
	}

	private static void start(ServerPlayer sp, SettlerEntity e, Settlement s, ServerLevel l, CompoundTag t, int nq) {
		long seed = s.seed ^ nq * 0x9E3779B97F4A7C15L ^ Village.day(l);
		List<String> who;
		switch (nq) {
			case 1 -> who = pick(s, 3, seed, r -> true);
			case 2 -> who = pick(s, 2, seed, r -> keeper(s, r));
			case 3 -> who = pick(s, 2, seed, r -> !r.female && r.profession != Profession.FARMER);
			case 4 -> who = pick(s, 1, seed, r -> keeper(s, r));
			case 5 -> who = pick(s, 3, seed, r -> keeper(s, r));
			default -> who = List.of();
		}
		int need = switch (nq) {
			case 1, 5 -> 3;
			case 2, 3 -> 2;
			case 4 -> 1;
			default -> 0;
		};
		if (who.size() < need) {
			ForestStory.show(sp, e, role(e), "Ох, а людей, що в цьому замішані, зараз у місті нема. Іншим разом.", List.of(ForestStory.bye("Шкода")));
			return;
		}
		t.putInt("Q", nq);
		t.putString("P", sp.getUUID().toString());
		t.putInt("Step", 0);
		t.putInt("Mask", 0);
		t.putInt("Guilty", new java.util.Random(seed).nextInt(Math.max(1, Math.min(need, nq == 5 ? 2 : need))));
		for (int i = 0; i < 3; i++)
			t.putString("W" + i, i < who.size() ? who.get(i) : "");
		save(s, t, l);
		if (nq == 7) {
			String why = Bandits.startRaid(l, s, SettlementData.get(l));
			if (why != null) {
				ForestStory.show(sp, e, role(e), "Хвала Богу, звістка була хибна — ватага звернула на інший шлях. Та за готовність дякуємо.", List.of(ForestStory.bye("Добре")));
				finish(l, s, sp, t, "Загроза минула сама.");
				return;
			}
			t.putInt("Step", 1);
			save(s, t, l);
		}
		String hint = switch (nq) {
			case 1 -> "Ключі мали " + name(s, who.get(0)) + ", " + name(s, who.get(1)) + " і " + name(s, who.get(2)) + ".";
			case 2 -> "Скаржились " + name(s, who.get(0)) + " і " + name(s, who.get(1)) + ".";
			case 3 -> "На посаду йдуть " + name(s, who.get(0)) + " і " + name(s, who.get(1)) + ".";
			case 4 -> "Обереги бачили в крамниці, де господарює " + name(s, who.get(0)) + ".";
			case 5 -> "Сваряться " + name(s, who.get(0)) + " і " + name(s, who.get(1)) + "; а бачити щось міг " + name(s, who.get(2)) + ".";
			case 6 -> "Іди вночі (після дев'ятої) до цвинтаря.";
			default -> "Розбійники підходять шляхом — будь біля міста, поки їх не проженемо.";
		};
		ForestStory.show(sp, e, role(e), "Записав тебе в книгу доручень. " + hint, List.of(ForestStory.bye("Іду")));
	}

	/** Писар, коли справа вже йде: підсумок і рішення. */
	private static void scribeStep(ServerPlayer sp, SettlerEntity e, Settlement s, ServerLevel l, CompoundTag t, int q, String who) {
		int mask = t.getInt("Mask"), step = t.getInt("Step"), g = t.getInt("Guilty");
		List<Opt> o = new ArrayList<>();
		switch (q) {
			case 1 -> {
				if (mask != 7) {
					ForestStory.show(sp, e, who, "Розпитай усіх трьох, тоді й скажеш, хто винен.", List.of(ForestStory.bye("Іду")));
					return;
				}
				for (int i = 0; i < 3; i++) {
					final int k = i;
					o.add(new Opt("Винен " + name(s, t.getString("W" + i)), () -> {
						String u = t.getString("W" + k);
						CompoundTag jail = s.extra.getCompound("Jail");
						jail.putLong(u, Village.day(l) + 2);
						s.extra.put("Jail", jail);
						if (k == g) {
							rep(l, s, sp, 10);
							mood(t, 1);
							finish(l, s, sp, t, "Касу знайшли в " + name(s, u) + " під підлогою. Злодій — у в'язниці.");
						} else {
							rep(l, s, sp, -6);
							mood(t, -1);
							finish(l, s, sp, t, "Посадили " + name(s, u) + ", а каса так і не знайшлась… Люди шепочуться, що невинного.");
						}
					}));
				}
			}
			case 2 -> {
				ForestStory.show(sp, e, who, step >= 2 ? "Ти вже поговорив з вартою — скажи пану війтові сам, якщо треба." : "Збери скарги крамарів (" + Integer.bitCount(mask) + "/2), а тоді — до вартових на брамі.",
						List.of(ForestStory.bye("Добре")));
				return;
			}
			case 3 -> {
				if (mask != 3) {
					ForestStory.show(sp, e, who, "Вислухай обох, тоді й скажеш.", List.of(ForestStory.bye("Іду")));
					return;
				}
				for (int i = 0; i < 2; i++) {
					final int k = i;
					o.add(new Opt("Підтримую " + name(s, t.getString("W" + i)), () -> {
						String nm = name(s, t.getString("W" + k));
						s.extra.putString("Voit", nm);
						if (k == 1)
							t.putInt("Watch", t.getInt("Watch") + 1);
						rep(l, s, sp, 5);
						renameVoit(l, s, nm);
						finish(l, s, sp, t, "Новий війт — " + nm + (k == 0 ? ". Обіцяє менші мита й більше торгу." : ". Обіцяє міцну варту й порядок."));
					}));
				}
			}
			case 4 -> {
				if (step < 3) {
					ForestStory.show(sp, e, who, step == 0 ? "Поговори з крамарем." : step == 1 ? "Дізнайся, звідки він бере ті обереги." : "Подивись уночі біля цвинтаря.",
							List.of(ForestStory.bye("Іду")));
					return;
				}
				o.add(new Opt("Розповісти все й віддати оберіг", () -> {
					for (ItemStack st : sp.getInventory().items)
						if (st.is(Items.AMETHYST_SHARD) && st.hasCustomHoverName())
							st.shrink(1);
					rep(l, s, sp, 10);
					mood(t, 1);
					finish(l, s, sp, t, "Крамаря оштрафували, обереги спалили біля каплиці. Священник окропив цвинтар.");
				}));
				o.add(new Opt("Сказати, що нічого не знайшов", () -> {
					mood(t, -1);
					finish(l, s, sp, t, "Обереги ходять містом і далі. Хто зна, чим це скінчиться.");
				}));
			}
			case 5 -> {
				if (mask != 7) {
					ForestStory.show(sp, e, who, "Вислухай обидва цехи й свідка.", List.of(ForestStory.bye("Іду")));
					return;
				}
				for (int i = 0; i < 2; i++) {
					final int k = i;
					o.add(new Opt("Винен " + name(s, t.getString("W" + i)), () -> {
						if (k == g) {
							rep(l, s, sp, 8);
							mood(t, 1);
							finish(l, s, sp, t, name(s, t.getString("W" + k)) + " повернув чуже й заплатив цехові пеню.");
						} else {
							rep(l, s, sp, -5);
							mood(t, -1);
							finish(l, s, sp, t, "Цех образився: винен був не той. Тепер сваряться ще дужче.");
						}
					}));
				}
				o.add(new Opt("Помирити обох (без винних)", () -> {
					rep(l, s, sp, 3);
					finish(l, s, sp, t, "Цехи помирились за чаркою, та образа лишилась.");
				}));
			}
			case 6 -> {
				if (step < 1) {
					ForestStory.show(sp, e, who, "Подивись уночі біля цвинтаря.", List.of(ForestStory.bye("Іду")));
					return;
				}
				o.add(new Opt("Треба сказати людям правду", () -> {
					rep(l, s, sp, 6);
					mood(t, -1);
					finish(l, s, sp, t, "На майдані оголосили: уночі з дому не виходити. Люди налякані, зате знають.");
				}));
				o.add(new Opt("Мовчати, як велить війт, але посилити нічну варту", () -> {
					rep(l, s, sp, 3);
					t.putInt("Watch", t.getInt("Watch") + 1);
					finish(l, s, sp, t, "Уночі по місту тепер ходить сторожа з ліхтарями.");
				}));
			}
			case 7 -> {
				ForestStory.show(sp, e, who, "Розбійники ще не прогнані! Будь біля міста.", List.of(ForestStory.bye("Іду")));
				return;
			}
			default -> {
			}
		}
		o.add(ForestStory.bye("Ще подумаю"));
		ForestStory.show(sp, e, who, "Ну, що скажеш у справі «" + TITLES[q] + "»?", o);
	}

	private static void renameVoit(ServerLevel l, Settlement s, String nm) {
		for (Building b : s.buildings)
			if (Village.townHall(b))
				for (net.mcreator.mythologyolenchik.village.ElderEntity el : l.getEntitiesOfClass(net.mcreator.mythologyolenchik.village.ElderEntity.class, new AABB(b.door()).inflate(96, 32, 96)))
					el.setCustomName(Component.literal("Війт " + nm));
	}

	private static int idx(CompoundTag t, String u) {
		for (int i = 0; i < 3; i++)
			if (u.equals(t.getString("W" + i)))
				return i;
		return -1;
	}

	private static boolean treasury(ServerPlayer sp, SettlerEntity e, Settlement s, ServerLevel l, CompoundTag t, String u) {
		int i = idx(t, u), g = t.getInt("Guilty");
		if (i < 0)
			return false;
		String text;
		if (i == g)
			text = "Ключ? Та він у мене на поясі весь час. Тієї ночі я спав удома, нічого не чув і нікого не бачив.";
		else if (i == (g + 1) % 3)
			text = "Я того вечора замикав крамницю пізно. Бачив, як " + name(s, t.getString("W" + g)) + " крутився біля ратуші вже по півночі. Чого б це?";
		else
			text = "Я був на вечорницях у кума, люди підтвердять. А ключ віддав писареві ще в обід.";
		t.putInt("Mask", t.getInt("Mask") | 1 << i);
		save(s, t, l);
		ForestStory.show(sp, e, role(e), text, List.of(ForestStory.bye("Зрозумів")));
		return true;
	}

	private static boolean bribes(ServerPlayer sp, SettlerEntity e, Settlement s, ServerLevel l, CompoundTag t, String u) {
		int i = idx(t, u);
		if (i >= 0 && i < 2) {
			t.putInt("Mask", t.getInt("Mask") | 1 << i);
			save(s, t, l);
			ForestStory.show(sp, e, role(e), i == 0 ? "Та на брамі ж! Воротар бере по мідяку з воза, а як не даси — товар «на перевірку» півдня тримає." : "Мені казав: плати, бо віз не пропущу. Я й платив. Ось розписка, що я йому дав — він і не ховався.",
					List.of(ForestStory.bye("Дякую")));
			return true;
		}
		if (!CityWatch.isGuard(e) || CityWatch.wallGuard(e))
			return false;
		List<Opt> o = new ArrayList<>();
		if (Integer.bitCount(t.getInt("Mask")) < 2) {
			ForestStory.show(sp, e, role(e), "Побори? Брехня. Хто таке каже — хай у вічі скаже.", List.of(ForestStory.bye("Ще побачимо")));
			return true;
		}
		o.add(new Opt("Я доповім війтові — ось скарги крамарів", () -> {
			t.putInt("Watch", t.getInt("Watch") + 1);
			mood(t, 1);
			rep(l, s, sp, 8);
			e.say("Ет… Ну, твоя правда.");
			finish(l, s, sp, t, "Воротаря вигнали зі служби, крамарям повернули побори.");
		}));
		o.add(new Opt("Мовчатиму, як поділишся (5 смарагдів)", () -> {
			give(sp, new ItemStack(Items.EMERALD, 5));
			mood(t, -1);
			rep(l, s, sp, -8);
			finish(l, s, sp, t, "Ти взяв частку. Побори на брамі тривають, а крамарі про тебе знають.");
		}));
		ForestStory.show(sp, e, role(e), "Ну… бачу, ти щось знаєш. Давай по-доброму?", o);
		return true;
	}

	private static boolean election(ServerPlayer sp, SettlerEntity e, Settlement s, ServerLevel l, CompoundTag t, String u) {
		int i = idx(t, u);
		if (i < 0 || i > 1)
			return false;
		t.putInt("Mask", t.getInt("Mask") | 1 << i);
		save(s, t, l);
		ForestStory.show(sp, e, role(e), i == 0 ? "Як стану війтом — зменшу мита на брамі, ярмарок буде щотижня. Місто живе торгом!"
				: "Місту треба порядок. Більше варти, мур підлатати, а злодіїв — під суд без жалю.", List.of(ForestStory.bye("Подумаю")));
		return true;
	}

	private static boolean forbidden(ServerPlayer sp, SettlerEntity e, Settlement s, ServerLevel l, CompoundTag t, String u) {
		if (idx(t, u) != 0)
			return false;
		int step = t.getInt("Step");
		List<Opt> o = new ArrayList<>();
		if (step == 0) {
			o.add(new Opt("Продай мені того оберега (3 смарагди)", () -> {
				if (!pay(sp, 3)) {
					ForestStory.show(sp, e, role(e), "Три смарагди — і ні мідяка менше.", List.of(ForestStory.bye("Шкода")));
					return;
				}
				ItemStack st = new ItemStack(Items.AMETHYST_SHARD);
				st.setHoverName(Component.literal("Дивний оберіг, теплий на дотик"));
				give(sp, st);
				t.putInt("Step", 1);
				save(s, t, l);
				ForestStory.show(sp, e, role(e), "Тримай. Від усякого лиха береже… кажуть.", List.of(ForestStory.bye("Дякую")));
			}));
		} else if (step == 1) {
			o.add(new Opt("Звідки в тебе ці обереги?", () -> {
				t.putInt("Step", 2);
				save(s, t, l);
				ForestStory.show(sp, e, role(e), "Тсс… Приходить уночі один, у капелюсі, чоботи якісь дивні. Біля цвинтаря віддає за безцінь. Я не питаю.",
						List.of(ForestStory.bye("Ясно")));
			}));
		} else {
			ForestStory.show(sp, e, role(e), "Я тобі все сказав. Іди собі.", List.of(ForestStory.bye("Бувай")));
			return true;
		}
		o.add(ForestStory.bye("Бувай"));
		ForestStory.show(sp, e, role(e), "Чого бажаєш?", o);
		return true;
	}

	private static boolean guilds(ServerPlayer sp, SettlerEntity e, Settlement s, ServerLevel l, CompoundTag t, String u) {
		int i = idx(t, u), g = t.getInt("Guilty");
		if (i < 0)
			return false;
		String text = i == 2 ? "Бачив я, як підмайстер, що в " + name(s, t.getString("W" + g)) + " служить, ніс уночі чужий матеріал через задній двір. Більше нічого не скажу."
				: i == g ? "Брешуть на нас! Ми чесно все купили, ось і печатка цеху… десь була." : "Наш матеріал пропав, а в них — якраз такий самий! Хай пан війт розсудить.";
		t.putInt("Mask", t.getInt("Mask") | 1 << i);
		save(s, t, l);
		ForestStory.show(sp, e, role(e), text, List.of(ForestStory.bye("Зрозумів")));
		return true;
	}

	// ================================================================== місце й час (нічні сліди, кінець набігу)

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		CompoundTag t = q(s);
		decorate(l, s, t);
		int qn = t.getInt("Q");
		if (qn == 0)
			return;
		ServerPlayer sp = t.getString("P").isEmpty() ? null : l.getPlayerByUUID(UUID.fromString(t.getString("P"))) instanceof ServerPlayer p ? p : null;
		if (sp == null)
			return;
		int h = Village.hour(l);
		boolean night = h >= 21 || h < 4;
		if ((qn == 4 && t.getInt("Step") == 2 || qn == 6 && t.getInt("Step") == 0) && night) {
			BlockPos spot = cemetery(s);
			if (spot != null && sp.blockPosition().closerThan(spot, 10)) {
				t.putInt("Step", qn == 4 ? 3 : 1);
				save(s, t, l);
				l.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, spot.getX() + 0.5, spot.getY() + 1, spot.getZ() + 0.5, 12, 1.5, 0.5, 1.5, 0.01);
				sp.displayClientMessage(Component.literal(qn == 4 ? "§5Біля каплиці — сліди, наче від копит, і запах сірки. Тут торгував хтось не з людей. Повертайся до писаря."
						: "§5Між могилами — сліди босих ніг, що ведуть за мур, і зогнилий віночок. Хтось виманює людей уночі. Повертайся до писаря."), false);
			}
		}
		if (qn == 7 && t.getInt("Step") == 1 && !Bandits.raiding(s)) {
			boolean near = sp.blockPosition().closerThan(s.center, s.radius + 48);
			if (near)
				rep(l, s, sp, 10);
			mood(t, 1);
			finish(l, s, sp, t, near ? "Ватагу прогнали. Пан війт дякує за поміч перед усією громадою." : "Ватагу прогнали й без тебе.");
		}
	}

	@Nullable
	private static BlockPos cemetery(Settlement s) {
		for (Building b : s.buildings)
			if (b.type() == BuildingType.CEMETERY)
				return b.local(b.hx() + b.w() / 2, 1, b.hz() + b.d() / 2);
		for (Building b : s.buildings)
			if (b.type() == BuildingType.SHRINE)
				return b.door();
		return null;
	}

	/** Настрій міщан від рішень гравця: ≥2 — вдячні, ≤-2 — сердиті. */
	static int mood(Settlement s) {
		return q(s).getInt("Mood");
	}

	/** Вдячне місто раз вивішує на фасаді ратуші червоні корогви (тільки там, де перед стіною порожньо). */
	private static void decorate(ServerLevel l, Settlement s, CompoundTag t) {
		if (t.getBoolean("Decorated") || t.getInt("Mood") < 2)
			return;
		for (Building b : s.buildings) {
			if (!Village.townHall(b))
				continue;
			int z = b.hz(), y = 4;
			BlockPos wall0 = b.local(b.hx(), y, z), out0 = b.local(b.hx(), y, z - 1);
			if (!l.isLoaded(wall0))
				return; // ратуша не завантажена — спробуємо згодом
			net.minecraft.core.Direction dir = net.minecraft.core.Direction.getNearest(out0.getX() - wall0.getX(), 0, out0.getZ() - wall0.getZ());
			int cx = b.w() / 2;
			for (int dx : new int[] { -3, 3, -5, 5 }) {
				int x = b.hx() + cx + dx;
				if (x <= b.hx() || x >= b.hx() + b.w() - 1)
					continue;
				BlockPos wall = b.local(x, y, z), at = b.local(x, y, z - 1);
				if (l.getBlockState(at).isAir() && l.getBlockState(at.below()).isAir() && l.getBlockState(wall).isSolidRender(l, wall))
					l.setBlock(at, net.minecraft.world.level.block.Blocks.RED_WALL_BANNER.defaultBlockState().setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, dir), 3);
			}
			t.putBoolean("Decorated", true);
			save(s, t, l);
			return;
		}
	}

	/** Сила варти від рішень гравця (0 — як звичайно). */
	static int watch(Settlement s) {
		return q(s).getInt("Watch");
	}
}
