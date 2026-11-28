package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.network.PacketDistributor;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;

import javax.annotation.Nullable;

import java.util.List;
import java.util.ArrayList;

/** Розмова з жителем: привітання за часом і репутацією, плітки про сусідів і селище, прохання, таємниця, подарунок. */
public final class Dialogue {
	private Dialogue() {
	}

	/** REQUEST — «Допомога» (спершу сюжет, тоді прохання), TAKE — узятися за прохання чи віддати; MYSTERY злито з GOSSIP. */
	public static final int TRADE = 1, GOSSIP = 2, REQUEST = 3, MYSTERY = 4, GIFT = 5, BYE = 6, DOING = 7, DISCUSS = 8, TAKE = 9;
	private static final int BUY_TREASURE_MAP = 192, BOARD_CONTACT = 193, SUSPECT_RESOLVE = 194, INQUIRY_CLOSE = 195, INQUIRY_ALTERNATE = 196, ABOUT_TASK = 199, SUSPECT_QUESTION = 200;

	static String greeting(SettlerEntity e, ServerPlayer sp, @Nullable Settlement s, int rep) {
		ServerLevel l = sp.serverLevel();
		int h = Village.hour(l);
		Culture c = e.culture();
		if (rep <= -20)
			return "§c" + (rep <= -60 ? "Не підходь! Я покличу людей!" : "Чого тобі тут треба? Іди своєю дорогою.");
		if (e.child())
			return pick(l.random, "Добрий день!", "А ти звідки?", "Пограєшся з нами?", "Мамо, дивись — мандрівник!");
		if (c == Culture.TATAR)
			return rep >= 40 ? pick(l.random, "Селям алейкум, дорогий друже!", "Хош кельдинъиз! Заходь на каву.") : pick(l.random, "Селям алейкум.", "Хош кельдинъиз, мусафір.");
		if (c == Culture.NORD)
			return rep >= 40 ? "Гей, друже! Радий тебе бачити." : pick(l.random, "Здоров будь, мандрівнику.", "Хай буде тобі добра дорога.");
		if (Village.isHoly(l, c) && h < 12)
			return "Слава Богу! Сьогодні неділя — йдемо до церкви.";
		String t = h < 11 ? "Доброго ранку" : h < 18 ? "Добрий день" : "Добрий вечір";
		if (rep >= 70)
			return t + ", куме! Заходь у гості, завжди раді.";
		if (rep >= 40)
			return t + "! Як ся маєш?";
		return pick(l.random, t + ".", "Слава Ісусу Христу!", t + ", подорожній.");
	}

	/** Що в людини сьогодні на душі й у планах: з ким іде в гості, з ким посварилися, чи не заручини. */
	static String today(SettlerEntity e, Settlement s, ServerLevel l) {
		if (e.child() || e.isWanderer())
			return "";
		long now = l.getDayTime(), day = Village.day(l);
		java.util.UUID me = e.getUUID();
		// свіжа подія з ним самим
		for (int i = s.folk.events.size() - 1; i >= 0; i--) {
			Folk.Event ev = s.folk.events.get(i);
			if (day - ev.day() > 1 || !ev.a().equals(me) && !me.equals(ev.b()))
				continue;
			java.util.UUID o = ev.a().equals(me) ? ev.b() : ev.a();
			Resident or = o == null ? null : s.resident(o);
			String n = or == null ? "сусідом" : or.name.split(" ")[0];
			String said = switch (ev.kind()) {
				case Folk.E_QUARREL, Folk.E_BRAWL -> "Ет, " + (e.female() ? "посварилася" : "посварився") + " я з " + n + " — досі серце не на місці. ";
				case Folk.E_MAKEUP -> "А ми з " + n + " помирилися, слава Богу. Легше стало. ";
				case Folk.E_ENGAGED -> "Заручини в мене! Скоро весілля — приходь! ";
				case Folk.E_GIFT -> e.female() && !ev.a().equals(me) ? n + " мені гостинця " + (or != null && or.female ? "дала" : "дав") + " — от радість! " : "";
				default -> "";
			};
			if (!said.isEmpty())
				return said;
		}
		// що попереду сьогодні
		for (Folk.Meet m : s.folk.meets) {
			if (m.done || !m.has(me) || m.until < now || m.from > now + 9000)
				continue;
			java.util.UUID o = me.equals(m.a) ? m.b : m.a;
			Resident or = o == null ? null : s.resident(o);
			String n = or == null ? "" : or.name.split(" ")[0];
			boolean soon = m.from > now;
			String when = soon ? (Village.hour(l) < 12 && m.from - now > 3000 ? "Пополудні " : "Згодом ") : "Оце ";
			String plan = switch (m.kind) {
				case Folk.M_VISIT -> me.equals(m.a) ? when + (soon ? "піду" : "йду") + " в гості до " + n + ". " : "Чекаю " + n + " в гості. ";
				case Folk.M_DATE -> me.equals(m.a) || me.equals(m.b) ? (soon ? "Сьогодні" : "Оце") + " побачусь із " + n + "... Тільки нікому! " : "";
				case Folk.M_WALK -> when + "з " + n + " пройдемося селом. ";
				case Folk.M_TAVERN -> when + "з " + n + " до шинку. ";
				case Folk.M_GRAVE -> when + "на цвинтар, до своїх. ";
				case Folk.M_SICK -> when + "провідати " + n + ", бо слабує. ";
				case Folk.M_HELP -> when + (me.equals(m.a) ? "іду помогти " + n + "." : n + " прийде помогти.") + " ";
				case Folk.M_LEND -> me.equals(m.a) ? "Треба в " + n + " дещо позичити. " : "";
				case Folk.M_MAKEUP -> "Хочу з " + n + " помиритися... ";
				case Folk.M_CHURCH -> "Поведу малих до церкви. ";
				default -> "";
			};
			if (!plan.isEmpty())
				return plan;
		}
		return "";
	}

	private static String pick(RandomSource r, String... a) {
		return a[r.nextInt(a.length)];
	}

	// ------------------------------------------------------------------ відкрити розмову

	static void open(ServerPlayer sp, SettlerEntity e) {
		open(sp, e, null);
	}

	static void open(ServerPlayer sp, SettlerEntity e, @Nullable String text) {
		open(sp, e, text, false);
	}

	/** request — показати у вікні прохання (і лише його): вікно або розмова, або прохання, не обидва разом. */
	static void open(ServerPlayer sp, SettlerEntity e, @Nullable String text, boolean request) {
		open(sp, e, text, request, false);
	}

	static void rooms(ServerPlayer sp, SettlerEntity e) {
		CompoundTag data = new CompoundTag();
		data.putInt("Id", e.getId());
		data.putString("Name", e.personName());
		data.putString("Text", "На скільки ночей винаймаєш кімнату?");
		data.putBoolean("Submenu", true);
		var options = new net.minecraft.nbt.ListTag();
		Inns.roomOptions(options);
		data.put("Opts", options);
		Quests.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new VillageNet.TalkMessage(data));
	}
	private static void open(ServerPlayer sp, SettlerEntity e, @Nullable String text, boolean request, boolean mapOffer) {
		net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, e, false);
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement s = data.byId(e.settlementId());
		int rep = s == null ? 0 : s.rep(sp.getUUID());
		CompoundTag t = new CompoundTag();
		t.putInt("Id", e.getId());
		t.putString("Name", e.personName());
		String tr = s == null || e.isWanderer() ? "" : Folk.describe(e.getUUID(), e.female(), e.child());
		t.putString("Title", tr.isEmpty() ? e.title() : e.title() + " · " + tr);
		t.putString("Village", s == null ? "" : s.name);
		t.putInt("Rep", rep);
		t.putBoolean("Child", e.child());
		t.putBoolean("Trade", tradesNow(e));
		t.putInt("Culture", e.culture().ordinal());
		t.putInt("Prof", e.profession().ordinal());
		t.putBoolean("Female", e.female());
		t.putInt("Variant", e.variant());
		t.putString("Text", text != null ? text : Ships.isCrew(e) ? Ships.greeting(e) : Bandits.involved(e) ? Bandits.greeting(e) : PostStations.isKeeper(e) ? PostStations.greeting(e) : Fairs.isFairgoer(e) ? Fairs.greeting(e) : Kibitky.isMember(e) ? Kibitky.greeting(e, sp) : Travelers.isTraveler(e)&&rep>=-20?Travelers.greeting(e):greeting(e, sp, s, rep) + " " + (s != null && rep > -20 ? today(e, s, l) : "") + gossip(sp, e, s, rep, l.random));
		Resident r = s == null ? null : s.resident(e.getUUID());
		boolean chumak = s != null && e.isWanderer() && e.profession() == Profession.CHUMAK && rep > -20;
		t.putBoolean("Help", !e.child() && (chumak || r != null && rep > -20 && !e.isWanderer()));
		t.putBoolean("Discuss", !e.child() && rep > -20 && activeStory(sp) != null && !(s != null && Perelesnyk.quiet(e, s)));
		if (request && chumak) {
			String o = Caravans.orderText(data, s);
			if (!o.isEmpty()) {
				t.putString("Req", o);
				t.putInt("ReqState", 1);
			}
		}
		if (request && r != null && rep > -20 && !e.isWanderer()) {
			BoardQuests.ensureRequest(l, s, r, s.building(r.home));
			data.changed();
			if (r.reqKind != 0) {
				t.putString("Req", BoardQuests.requestText(r));
				int st = r.reqTaker == null ? 1 : sp.getUUID().equals(r.reqTaker) ? 2 : 3;
				t.putInt("ReqState", st);
			}
		}
		if (request && t.contains("Req"))
			t.putString("Text", text != null ? text : "");
		if (Kibitky.foe(e, sp))
			t.putBoolean("Trade", false); // убивці табір не торгує й не ворожить
		else
			Services.options(sp, e, s, rep, t);
		if (s != null && !e.isWanderer() && !e.child()) {
			var options = t.getList("Opts", net.minecraft.nbt.Tag.TAG_COMPOUND);
			BoardQuests.options(sp, e, s, data, options, BOARD_CONTACT);
			ViyStory.options(sp, e, s, data, options);
			t.put("Opts", options);
		}
		if (s != null && rep >= 0 && !e.child() && !e.isWanderer() && s.mystery != Mystery.NONE && s.mystery != Mystery.PERELESNYK
				&& !Mystery.solved(s) && !s.inn()) {
			Resident giver = mysteryGiver(s);
			if (giver != null && giver.uuid.equals(e.getUUID())) { // той, хто розповідає, — окрема кнопка про саму справу
				var options = t.getList("Opts", net.minecraft.nbt.Tag.TAG_COMPOUND);
				Services.opt(options, "Про завдання: «" + s.mystery.title + "»", ABOUT_TASK);
				t.put("Opts", options);
			}
		}
		if (s != null) {
			var options = t.getList("Opts", net.minecraft.nbt.Tag.TAG_COMPOUND);
			if (Mystery.canQuestionSuspect(sp, e, s))
				Services.opt(options, "Розпитати про нічний візит", SUSPECT_QUESTION);
			if (Mystery.canResolveSuspect(sp, e, s))
				Services.opt(options, Mystery.suspectEndingOption(e, s), SUSPECT_RESOLVE);
			if (!options.isEmpty())
				t.put("Opts", options);
		}
		if (s != null && canCloseInquiry(sp, e, s)) {
			var options = t.getList("Opts", net.minecraft.nbt.Tag.TAG_COMPOUND);
			Services.opt(options, s.mystery == Mystery.TREASURE ? "Виконати заповіт · 8 золота" : "Вшанувати господаря й відкрити пустку", INQUIRY_CLOSE);
			Services.opt(options, s.mystery == Mystery.TREASURE ? "Поділитися спадком · 4 золота" : "Запечатати нішу й залишити пустку", INQUIRY_ALTERNATE);
			t.put("Opts", options);
		}
		if (mapOffer && canSellTreasureMap(s, e, rep) && !Mystery.hasTreasurePlan(sp, s)) {
			var options = t.getList("Opts", net.minecraft.nbt.Tag.TAG_COMPOUND);
			Services.opt(options, "Купити карту · " + Economy.format(Mystery.TREASURE_MAP_PRICE), BUY_TREASURE_MAP);
			t.put("Opts", options);
		}
		net.mcreator.mythologyolenchik.talk.Talk.hold(e, sp); // співрозмовник завмирає й дивиться на гравця
		Quests.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new VillageNet.TalkMessage(t));
	}

	/** Гравець натиснув кнопку в розмові. */
	static void action(ServerPlayer sp, SettlerEntity e, int action, int arg) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement s = data.byId(e.settlementId());
		int rep = s == null ? 0 : s.rep(sp.getUUID());
		e.keepTalking();
		switch (action) {
			case TRADE -> {
				sp.closeContainer();
				e.stopTalking();
				e.openTradeFor(sp);
			}
			case GOSSIP, MYSTERY -> {
				String m = news(sp, e, s, rep, data, l);
				if (action == GOSSIP && s != null && !s.inn() && !s.city() && !e.isWanderer() && !e.child() && rep > -20 && Mill.hearRumor(sp))
					m += " Кажуть, старий млин ночами оживає. У придорожній корчмі знають, де його шукати.";
				if (!m.isEmpty() && e.isAlive())
					open(sp, e, m);
			}
			case DOING -> open(sp, e, doing(e));
			case DISCUSS -> {
				String side = s == null ? null : taskTalk(sp, e, s, rep, data);
				if (side == null)
					open(sp, e, discuss(sp, e));
				else if (!side.isEmpty() && e.isAlive())
					open(sp, e, side, false, true);
			}
			case REQUEST -> help(sp, e, s, rep, data, l);
			case TAKE -> {
				if (s != null && e.isWanderer() && e.profession() == Profession.CHUMAK) {
					open(sp, e, Caravans.order(sp, e, s, data));
					return;
				}
				Resident r = s == null ? null : s.resident(e.getUUID());
				if (r != null) {
					boolean had = r.reqTaker != null;
					BoardQuests.request(sp, s, r, data);
					open(sp, e, r.reqKind == 0 ? "Дякую тобі, добра людино! Хай тобі щастить." : had ? "Ще не все? Нічого, я почекаю." : "От спасибі! Я чекатиму.");
				}
			}
			case INQUIRY_CLOSE, INQUIRY_ALTERNATE -> {
				if (s != null && canCloseInquiry(sp, e, s))
					open(sp, e, Mystery.closeInquiry(sp, s, data, action == INQUIRY_ALTERNATE));
			}
			case ABOUT_TASK -> {
				String side = s == null ? null : taskTalk(sp, e, s, rep, data);
				if (side != null && !side.isEmpty() && e.isAlive())
					open(sp, e, side, false, true);
			}
			case SUSPECT_QUESTION -> {
				if (s != null && Mystery.canQuestionSuspect(sp, e, s))
					open(sp, e, Mystery.suspectTalk(sp, e, s, data));
			}
			case SUSPECT_RESOLVE -> {
				if (s != null)
					open(sp, e, Mystery.resolveSuspect(sp, e, s, data));
			}
			case ViyStory.CHOICE -> {
				if (s != null)
					open(sp, e, ViyStory.choose(sp, e, s, data, arg));
			}
			case ViyStory.TALK -> {
				if (s != null && !e.isWanderer() && !e.child())
					open(sp, e, ViyStory.talk(sp, e, s, data));
			}
			case BOARD_CONTACT -> {
				if (s != null && !e.isWanderer() && !e.child())
					open(sp, e, BoardQuests.discuss(sp, e, s, data, arg));
			}
			case BUY_TREASURE_MAP -> {
				if (canSellTreasureMap(s, e, rep))
					open(sp, e, Mystery.buyTreasurePlan(sp, s, data), false, true);
			}
			case GIFT -> open(sp, e, gift(sp, e, s, data));
			case BYE -> {
				e.stopTalking();
				sp.closeContainer();
			}
			default -> {
				if (action >= 100)
					Services.action(sp, e, action);
			}
		}
	}

	/**

	 * «Торгувати» — лише там, де справді торгують: на ятці чи ярмарку (коли стоїть за прилавком), у коваля й шинкаря, а

	 * також у прийшлих (чумаки, крамарі з табору, корабельні, поштар, ярмаркові): в інших жителів кнопки нема.

	 */

	static boolean tradesNow(SettlerEntity e) {

		if (!e.canTrade())

			return false;

		if (e.isWanderer() || Travelers.isTraveler(e) || Fairs.isFairgoer(e) || Kibitky.isMember(e) || Ships.isCrew(e) || PostStations.isKeeper(e))

			return true;

		Profession p = e.profession();

		return p == Profession.SMITH || p == Profession.INNKEEPER || e.activity() == SettlerEntity.SELL || p == Profession.HERBALIST && WitchHunt.atHome(e);

	}



	/** Сюжетні завдання, про які можна порадитись із людьми, — у порядку важливості. */

	private static final Quest[] STORY = {Quest.TROUBLES, Quest.WITCH, Quest.SHOW, Quest.PIPE, Quest.BANISHED, Quest.INVITE, Quest.MILL, Quest.FAIR_OMEN, Quest.CAT,

			Quest.HORSESHOE, Quest.BREAD, Quest.TOWEL, Quest.ZNAKHARKA, Quest.WITCH_DEAL};



	@Nullable

	static Quest activeStory(ServerPlayer sp) {

		for (Quest q : STORY)

			if (Quests.isActive(sp, q))

				return q;

		return null;

	}



	/** Головні сюжетні гачки вже всі розпочаті: далі пригоди шукають через плітки. */

	private static boolean storyKnown(ServerPlayer sp) {

		return (Quests.isStarted(sp, Quest.TROUBLES) || Quests.isStarted(sp, Quest.WITCH) || net.mcreator.mythologyolenchik.entity.DomovykEntity.hadDomovyk(sp))

				&& Quests.isStarted(sp, Quest.MILL) && Quests.isStarted(sp, Quest.FAIR_OMEN);

	}



	/** Сюжетний гачок, якого гравець ще не чув від цієї людини сьогодні (і якого ще не почав); null — нема. */

	@Nullable

	private static String storyHook(ServerPlayer sp, SettlerEntity e, ServerLevel l) {

		String k = "MOHook" + sp.getUUID();

		long day = Village.day(l);

		if (e.getPersistentData().getLong(k) == day + 1)

			return null;

		String h = null;

		if (!Quests.isStarted(sp, Quest.TROUBLES) && !Quests.isStarted(sp, Quest.WITCH) && !net.mcreator.mythologyolenchik.entity.DomovykEntity.hadDomovyk(sp))

			h = "Поможи спершу собі, добра людино. У кожній хаті є свій господар — домовик. Як у тебе вдома негаразди — миші, пил, піч гасне, — то він гнівається."

					+ " Розпитай мудрого старця: він про хатніх духів усе знає.";

		else if (Quests.isActive(sp, Quest.TROUBLES))

			h = "Чула я, що в тебе в хаті лихо. Не барися — іди до мудрого старця, він порадить.";

		else if ((h = WitchHunt.offer(sp, e, l)) != null) {

		} else if (!Quests.isStarted(sp, Quest.MILL))

			h = "Як будеш у дорозі — заїдь до корчмаря при шляху. Він про старий водяний млин таке розповідає, що аж мороз поза шкірою.";

		else if (!Quests.isStarted(sp, Quest.FAIR_OMEN))

			h = "Як буде ярмарок при шляху — зайди до ворожки. Кажуть, у кулі вона кожному свій знак бачить.";

		if (h != null)

			e.getPersistentData().putLong(k, day + 1);

		return h == null ? null : e.female() ? h : h.replace("Чула я", "Чув я");

	}



	/** «Допомога»: спершу — сюжет (куди йти, кого питати), тоді — прохання самої людини; нема нічого — подяка й порада. */

	private static void help(ServerPlayer sp, SettlerEntity e, @Nullable Settlement s, int rep, SettlementData data, ServerLevel l) {

		if (e.child()) {

			open(sp, e, "Я ще малий... Спитай у дорослих!");

			return;

		}

		String side = s == null ? null : taskTalk(sp, e, s, rep, data);
		if (side != null) {
			if (!side.isEmpty() && e.isAlive())
				open(sp, e, side, false, true);
			return;
		}
		String hook = rep > -20 ? storyHook(sp, e, l) : null;

		if (hook != null) {

			open(sp, e, hook);

			return;

		}

		if (s != null && e.isWanderer() && e.profession() == Profession.CHUMAK) {

			open(sp, e, "Поможеш чумакам? Ось що треба:", true);

			return;

		}

		Resident r = s == null ? null : s.resident(e.getUUID());

		if (r != null && rep > -20) {

			BoardQuests.ensureRequest(l, s, r, s.building(r.home));

			data.changed();

			if (r.reqKind != 0) {

				open(sp, e, null, true);

				return;

			}

		}

		if (rep <= -20) {

			open(sp, e, "Від тебе мені помочі не треба.");

			return;

		}

		open(sp, e, pick(l.random, "Та поки нічого не треба, дякую, що спитав" + ".", "Дякую, все гаразд. Зайди згодом — може, щось і знайдеться.")

				+ (storyKnown(sp) ? " А як шукаєш, де ще руки прикласти, — послухай, що люди кажуть: плітки до всього доведуть." : ""));

	}



	/** «Обговорити завдання»: що людина думає про сюжетну справу гравця й що зараз робити. */

	private static String discuss(ServerPlayer sp, SettlerEntity e) {

		Quest q = activeStory(sp);

		if (q == Quest.ZNAKHARKA || WitchHunt.isGiver(sp, e)) {
			String w = WitchHunt.discuss(sp, e);
			if (w != null)
				return w;
		}

		if (q == null)

			return "Та про що ж говорити? Ніякої справи в тебе наче й нема.";

		String c = switch (q) {

			case TROUBLES -> "Лихо в хаті — недобрий знак. Не барися: до старця, до старця!";

			case WITCH -> "До Баби-Яги?! Бережи тебе Боже. Кажуть, хата її на курячих ніжках кусається, як пес. Бери зброю й харчів.";

			case SHOW -> "Каша для господаря... Моя бабуся теж на ніч ставила миску на піч. Тільки щоб ніхто не бачив!";

			case PIPE -> "Люлька для діда! Гриби — в лісі, під деревами, а ступу й люльку з дерева витешеш.";

			case BANISHED -> "Хату зіллям обкурити — то правильно. Кожен куток, щоб лихові ніде було сховатись.";

			case INVITE -> "Сирота-домовик у пустці... Бідолашний. Пригости його гарненько — він добро пам'ятає.";

			case MILL -> "Той млин... Кажуть, опівночі там вогні світяться. Я б сам" + (e.female() ? "а" : "") + " не пішов" + (e.female() ? "ла" : "") + ".";

			case FAIR_OMEN -> "Знак із кулі? Ворожка рідко помиляється. Іди туди на заході сонця.";

			case WITCH_DEAL -> "Молоко, свічка й кістка? Нащо воно тобі?.. Ой, не питаю, не питаю.";

			default -> "Домовик радіє, коли в хаті лад. Роби, як він каже, — й хата тобі віддячить.";

		};

		int step = Math.max(0, Math.min(q.steps.length - 1, Quests.step(sp, q)));

		return "«" + q.title + "»? " + c + " §8(" + q.steps[step] + ")";

	}



	/** Плітки разом із дивним: то новини про сусідів, то про те, що недобре коїться (таємниця, прикмети). */

	private static String news(ServerPlayer sp, SettlerEntity e, @Nullable Settlement s, int rep, SettlementData data, ServerLevel l) {

		String k = "MONews" + sp.getUUID();

		int n = e.getPersistentData().getInt(k);

		e.getPersistentData().putInt(k, n + 1);

		if (s != null && rep >= 0 && !e.child() && !Travelers.isTraveler(e) && n % 2 == 0) {

			String m = mystery(sp, e, s, rep, data);

			if (!m.isEmpty() && !m.startsWith("Та в нас тепер спокійно"))

				return m;

		}

		String g = gossip(sp, e, s, rep, l.random);

		if (storyKnown(sp) && rep >= 0 && l.random.nextInt(3) == 0)

			g += " " + pick(l.random, "А ще кажуть, у сусідньому селі люди помочі шукають — там на дошці оголошень повно прохань.",

					"Чумаки, кажуть, на шляху вози лагодять — шукають, хто б підсобив.", "Кажуть, за болотом знову вогники блукають. Не до добра то.",

					"Подейкують, при шляху знову ярмарок буде — там і заробити можна, і побачити всякого.");

		return g;

	}



	/** «Чим займаєшся?»: що робить зараз і який у неї (нього) день. */

	private static String doing(SettlerEntity e) {

		boolean f = e.female();

		String now = switch (e.activity()) {

			case SettlerEntity.WORK -> "Та при ділі: " + work(e.profession(), f) + ".";

			case SettlerEntity.SELL -> "Торгую ось — підходь, глянь крам.";

			case SettlerEntity.PRAY -> "Молюся. Душа теж своє просить.";

			case SettlerEntity.TALK, SettlerEntity.GREET -> "Та балакаю з людьми — без того й день не день.";

			case SettlerEntity.EAT -> "Їм. Голодний, кажуть, і в церкві не молільник.";

			case SettlerEntity.CHORES -> "По господарству порядкую — того діла ніколи не переробиш.";

			case SettlerEntity.BUILD -> "Будуємо! Подай-но он ту дошку.";

			case SettlerEntity.CHOP -> "Дрова рубаю — зима спитає, що влітку робив.";

			case SettlerEntity.MOW -> "Кошу траву, поки роса.";

			case SettlerEntity.CARRY -> "Ношу — то туди, то сюди.";

			case SettlerEntity.SPIN -> "Пряду. Нитка до нитки — буде й полотно.";

			case SettlerEntity.MILK -> "Корову дою. Тихо, бо злякаєш!";

			case SettlerEntity.FISH -> "Рибу ловлю. Не шуми — розполохаєш.";

			case SettlerEntity.BAKE, SettlerEntity.COOK -> "Варю їсти — скоро всі за стіл сядуть.";

			case SettlerEntity.MUSIC, SettlerEntity.SING -> "Граю людям — щоб веселіше жилося.";

			case SettlerEntity.LEARN -> "Вчуся! Дяк сварить, як не знаю.";

			case SettlerEntity.DRINK, SettlerEntity.DRUNK -> "Та от... по чарчині. За здоров'я!";

			case SettlerEntity.WATER -> "Город поливаю — бо посохне.";

			case SettlerEntity.SWEEP -> "Мету. Чисто в хаті — й домовик радий.";

			case SettlerEntity.WASH -> "Перу. Руки аж задубіли.";

			case SettlerEntity.FEED -> "Худобу годую.";

			case SettlerEntity.DIG -> "Копаю.";

			case SettlerEntity.SEEDS -> "Сію — що посієш, те й пожнеш.";

			case SettlerEntity.EMBROIDER -> "Вишиваю. Хрестик до хрестика.";

			case SettlerEntity.DRAW -> "По воду ходжу.";

			case SettlerEntity.PLAY -> "Граюся! Доганяй!";

			case SettlerEntity.MOURN -> "Тужу за своїм... Не питай.";

			case SettlerEntity.SIT -> "Сиджу, перепочиваю.";

			case SettlerEntity.SICK -> "Слабую... Кахи-кахи.";

			default -> "Та так, перепочиваю трохи.";

		};

		return now;

	}



	private static String work(Profession p, boolean f) {

		return switch (p) {

			case FARMER -> "на полі й на городі";

			case SMITH -> "у кузні, біля горна";

			case PRIEST -> "у церкві: служба, треби, люди";

			case INNKEEPER -> "за шинквасом";

			case MILLER -> "на млині";

			case WEAVER -> f ? "вишиваю й тчу" : "за ткацьким верстатом";

			case POTTER -> "за гончарним кругом";

			case BEEKEEPER -> "на пасіці, коло вуликів";

			case HERBALIST -> "по травах: збираю, сушу, людей лікую";

			case SHEPHERD -> "пасу худобу за селом";

			case CHUMAK -> "у дорозі з возами";

			case FISHER -> "на річці з вудкою";

			case COOPER -> "роблю діжки й бочки";

			case SHOEMAKER -> "шию чоботи";

			case TEACHER -> "учу дітей у школі";

			case KOBZAR, LIRNYK -> "граю й співаю людям";

			case GYPSY -> f ? "ворожу" : "кую";

			case HOSTLER -> "коло коней у стайні";

			case CARPENTER -> "теслюю — то хату, то тин";

			case TAILOR -> "шию одяг";

			case BASKETMAKER -> "плету кошики";

			default -> "по господарству";

		};

	}



	private static String mystery(ServerPlayer sp, SettlerEntity e, @Nullable Settlement s, int rep, SettlementData data) {
		if (s == null || Mystery.solved(s)) {
			String omen = s == null || rep < 0 ? null : Omens.talk(sp, e, s, data);
			return omen == null ? "Та в нас тепер спокійно, слава Богу." : omen;
		}
		if (rep < 0)
			return "Не знаю я нічого. Іди собі.";
		Resident giver = mysteryGiver(s);
		return giver != null && giver.uuid.equals(e.getUUID()) ? "Маю до тебе справу. Спитай мене про допомогу. " + s.mystery.rumor : referral(s);
	}

	private static Resident mysteryGiver(Settlement s) {
		Resident fallback = null;
		boolean grave = s.mystery == Mystery.UPYR || s.mystery == Mystery.SUSPECT;
		for (Resident resident : s.residents) {
			if (resident.dead || resident.child || (s.extra.hasUUID("Sus") && s.extra.getUUID("Sus").equals(resident.uuid)))
				continue;
			if (grave && resident.profession == Profession.PRIEST)
				return resident;
			if (fallback == null || resident.profession == Profession.TEACHER)
				fallback = resident;
		}
		return fallback;
	}

	private static String referral(Settlement s) {
		Resident giver = mysteryGiver(s);
		if (giver == null)
			return "Про це краще розпитати дорослих у селі. " + s.mystery.rumor;
		return "Про це знає " + giver.name + " (" + giver.profession.title(s.culture, giver.female)
				+ "). Розпитай про допомогу. " + s.mystery.rumor;
	}

	private static boolean canSellTreasureMap(@Nullable Settlement s, SettlerEntity e, int rep) {
		if (s == null || s.inn() || s.mystery != Mystery.TREASURE || Mystery.solved(s)
				|| s.mysteryPos == null || rep < 0 || !e.isAlive() || e.isWanderer() || e.child())
			return false;
		Resident giver = mysteryGiver(s);
		return giver != null && giver.uuid.equals(e.getUUID());
	}

	private static boolean canCloseInquiry(ServerPlayer player, SettlerEntity e, Settlement s) {
		Resident giver = mysteryGiver(s);
		return giver != null && giver.uuid.equals(e.getUUID()) && Mystery.canCloseInquiry(player, s);
	}

	@Nullable
	private static String taskTalk(ServerPlayer sp, SettlerEntity e, Settlement s, int rep, SettlementData data) {
		if (Mystery.solved(s) || s.inn())
			return null;
		String accusation = rep > -20 ? Mystery.suspectTalk(sp, e, s, data) : null;
		if (accusation != null)
			return accusation;
		if (rep < 0)
			return null;
		Resident giver = mysteryGiver(s);
		if (giver == null || !giver.uuid.equals(e.getUUID()))
			return sp.getMainHandItem().is(SettlementContent.oldPlan) && s.mystery == Mystery.TREASURE ? referral(s) : null;
		if (s.mystery == Mystery.TREASURE) {
			if (s.mysteryPos == null)
				return "Ще шукаю старий план. Зазирни згодом.";
			if (Mystery.hasTreasurePlan(sp, s))
				return "Карта вже в тебе. Візьми її в руку, щоб звіритися зі шляхом.";
			return "Колись і сам збирався по той скарб, та вже нема часу на такі мандрівки. Віддам тобі карту за "
					+ Economy.format(Mystery.TREASURE_MAP_PRICE) + ".";
		}
		if (s.mysteryPos == null && (s.mystery == Mystery.SUSPECT || s.mystery == Mystery.UPYR))
			return "Повернися трохи згодом. Я ще розпитую, що бачили на цвинтарі.";
		if (s.mystery == Mystery.SUSPECT)
			Mystery.hideSuspectDiary(sp.serverLevel(), s, data);
		Mystery.learn(sp, s, data);
		return switch (s.mystery) {
			case SUSPECT -> Mystery.suspectDiaryHint(s) + " Уночі простеж, хто йде до могил. Вхід збоку святині.";
			case UPYR -> Upyr.priestTalk(sp, s, data);
			case KURGAN -> Mystery.kurganTalk(sp, s, data);
			default -> s.mystery.rumor;
		};
	}

	private static String gift(ServerPlayer sp, SettlerEntity e, @Nullable Settlement s, SettlementData data) {
		ItemStack hand = sp.getMainHandItem();
		if (hand.isEmpty())
			return "Візьми щось у руку — квіти, мед чи смаколик, — тоді й даруй.";
		boolean nice = hand.isEdible() || hand.is(ItemTags.FLOWERS) || hand.is(Items.HONEY_BOTTLE) || hand.is(SettlementContent.wreath);
		if (!nice)
			return "Ой, нащо мені таке? Дякую, але не треба.";
		long day = Village.day(sp.level());
		String key = "MOGift" + sp.getUUID();
		if (e.getPersistentData().getLong(key) == day + 1)
			return "Ти вже сьогодні мене обдарував. Дякую!";
		e.getPersistentData().putLong(key, day + 1);
		hand.shrink(1);
		e.feel(Emotions.JOY, 160);
		Gossip.witness(sp.serverLevel(), e.position(), 14, "gift:" + e.getUUID() + ":" + day,
				e.personName() + (e.female() ? " отримала" : " отримав") + " гостинця від " + sp.getName().getString() + "! Видно, шанують у нас добрих людей.", Gossip.GLAD);
		e.gesture(e.child() ? SettlerEntity.G_WAVE : SettlerEntity.G_HEART);
		if (s != null) {
			String special = Community.gift(sp, e, s, data);
			if (special != null) {
				sp.serverLevel().playSound(null, e.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.9F, 1.2F);
				return special;
			}
		}
		data.changed();
		sp.serverLevel().playSound(null, e.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.7F, e.child() ? 1.5F : 1.1F);
		sp.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, e.getX(), e.getEyeY() + 0.4, e.getZ(), 3, 0.3, 0.2, 0.3, 0);
		return e.child() ? "Ура! Дякую!" : "Ой, яка ж ти добра душа! Дякую.";
	}

	// ------------------------------------------------------------------ плітки

	static String gossip(ServerPlayer sp, SettlerEntity e, @Nullable Settlement s, int rep, RandomSource r) {
		if (s == null)
			return "";
		ServerLevel l = sp.serverLevel();
		if (rep <= -20)
			return "Про тебе в селі недобре кажуть. Спершу заслужи довіру.";
		if (e.isWanderer() && e.profession() == Profession.GYPSY)
			return pick(r, "Підкую коня, полатаю казан, нагострю косу — за малу плату!",
					"Дай руку — поворожу. Бачу дорогу далеку, і скарб під курганом, і чорні очі...",
					"Ми, цигани, ковалі від діда-прадіда. Залізо слухається нас, як кінь.");
		if (e.isWanderer() && e.profession() != Profession.CHUMAK)
			return pick(r, "Заспіваю тобі думу про Марусю Богуславку — тільки кинь щось у шапку.",
					"Ходжу від села до села, від ярмарку до ярмарку. Сліпий я, а бачу більше за зрячих.",
					"Колись козаки слухали нас на Січі. Тепер — ви, добрі люди.",
					s != null && !Roads.neighbours(SettlementData.get(sp.serverLevel()), s).isEmpty()
							? "Іду я до селища " + Roads.neighbours(SettlementData.get(sp.serverLevel()), s).get(0).say() + ". Там, кажуть, у кургані за річкою щось світиться вночі..."
							: "Чув я в сусідньому селі, що в кургані за річкою щось світиться вночі...");
		if (e.isWanderer() && r.nextInt(3) == 0) {
			int f = Caravans.fame(SettlementData.get(sp.serverLevel()), sp.getUUID());
			return f >= 10 ? "О, це ж ти — " + Caravans.fameTitle(f) + "! Для тебе, брате, і ціна інша, і місце біля нашого вогню завжди є."
					: "Дорога нині неспокійна — харцизи по балках ховаються. Хто чумаків оборонить, того по всіх шляхах знатимуть.";
		}
		if (e.isWanderer())
			return pick(r, "Везу сіль із Криму, від татар. Там вона дешева, а в наших селах — на вагу золота.",
					"Хочеш і сам почумакувати? Купи віз і вола — і в дорогу. Тільки вовків стережись, коли везеш сіль уночі.",
					"Чумацький шлях довгий: від села до села, від ярмарку до ярмарку. Тараню беремо в степу.",
					"Мажу колеса дьогтем, щоб не рипіли. А воли в мене сірі, круторогі — найкращі на всю округу.");
		String ghostTalk = Ghosts.gossip(s, r);
		if (ghostTalk != null && r.nextInt(3) == 0)
			return ghostTalk;
		List<String> lines = new ArrayList<>();
		if (e.child()) {
			lines.add("Ми з дітьми граємось на майдані, поки дорослі працюють.");
			lines.add("Мама каже, вночі за село не можна — там нечисть.");
			if (!Mystery.solved(s) && s.mysteryKnown.contains(sp.getUUID()))
				lines.add("А я знаю таємницю! Тільки нікому... " + s.mystery.title + "!");
			return lines.get(r.nextInt(lines.size()));
		}
		// сусіди
		List<Resident> others = new ArrayList<>();
		for (Resident x : s.residents)
			if (!x.dead && !x.uuid.equals(e.getUUID()))
				others.add(x);
		if (!others.isEmpty()) {
			Resident o = others.get(r.nextInt(others.size()));
			String t = o.profession.title(s.culture, o.female);
			lines.add(switch (o.profession) {
				case SMITH -> o.name + " — наш коваль. З ранку до вечора в кузні, тільки молот і чути.";
				case PRIEST -> s.culture == Culture.TATAR ? o.name + " читає молитви в мечеті. У п'ятницю всі туди йдемо."
						: o.name + " — наш " + t.toLowerCase() + ". У неділю правитиме службу, приходь.";
				case INNKEEPER -> o.name + " тримає " + (s.culture == Culture.TATAR ? "кав'ярню" : "шинок") + ". Увечері там людно.";
				case MILLER -> o.name + " меле борошно на вітряку. Як вітер є — то й хліб є.";
				case FARMER -> o.name + " знов на городі з самого ранку. Робочі руки!";
				case CHILD -> (o.female ? "Мала " : "Малий ") + o.name + (o.female ? " знов бігала" : " знов бігав") + " на майдані. Ото непосида!";
				default -> o.name + " — " + t.toLowerCase() + ". Як щось треба — до неї чи до нього.";
			});
			Resident dead = null;
			for (Resident x : s.residents)
				if (x.dead)
					dead = x;
			if (dead != null)
				lines.add("Шкода " + dead.name + "... Добра була людина. Хто ж це підняв на неї руку?");
			for (Resident x : s.residents)
				if (x.reqKind != 0 && x.reqTaker == null && !x.uuid.equals(e.getUUID())) {
					lines.add(x.name + " щось журиться — мабуть, допомога потрібна. Поговори з " + (x.female ? "нею" : "ним") + ".");
					break;
				}
		}
		Omens.gossip(e, s, lines, r);
		WitchHunt.gossip(e, s, lines, r);
		// розклад і звичаї
		lines.add("У " + Village.DAYS[Village.holyDay(s.culture)] + " — " + Village.serviceName(s.culture) + ". Хто приходить, того громада шанує.");
		lines.add("Увечері збираємось на майдані, а в суботу й неділю — вечорниці з танцями.");
		lines.add("На дошці оголошень біля криниці завжди є робота для чесної людини.");
		lines.add(Growth.status(s));
		// сусідні села: що там діється, у який бік і як далеко
		SettlementData data = SettlementData.get(l);
		String rumour = Region.rumour(data, s, r);
		if (rumour != null) {
			lines.add(rumour);
			lines.add(rumour);
		}
		String ways = Region.roadsFrom(data, s);
		if (!ways.isEmpty())
			lines.add(ways);
		if (s.culture != Culture.TATAR)
			lines.add("Чумаки заїжджають до нас з возами солі. Добре, як сіль є — без неї і борщ не борщ.");
		if (Mystery.solved(s) && s.mysteryHero != null && s.mystery != Mystery.NONE)
			lines.add(sp.getUUID().equals(s.mysteryHero) ? "Ти ж наш рятівник! Про тебе вже вся округа знає." : "Знайшовся сміливець, що розгадав нашу таємницю. Тепер спокійно.");
		if (rep >= 40)
			lines.add("Ти вже свій у нас. Заходь частіше!");
		if (l.isRaining())
			lines.add("Дощ — то й добре, городу напитися треба.");
		// таємниця
		if (!Mystery.solved(s) && rep >= 0 && r.nextInt(3) == 0) {
			return referral(s);
		}
		return lines.get(r.nextInt(lines.size()));
	}
}
