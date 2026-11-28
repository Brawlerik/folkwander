package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.village.ElderEntity;

import javax.annotation.Nullable;

import java.util.List;
import java.util.ArrayList;

/**
 * Розмова з мудрим старцем — субтитрами. Старець нічого наперед не знає: вітається й питає, що привело.
 * «Розповісти про хату» є лише тоді, коли в хаті гравця справді траплялися лиха (сервер передає, які саме),
 * і гравець перелічує саме їх. Сторінки з "@" каже гравець. На сторінці з рецептом над субтитром — картинка рецепта.
 */
public class ElderScreen extends TalkScreen {
	private static final String NAME = "Мудрий старець";

	private static final String GREETING = "Здоров будь, мандрівнику! Рідко хто до старого заходить... Сідай, перепочинь з дороги. Що тебе до мене привело?";

	private static final String[] CHAT = {"@Та просто проходив повз, діду. Цікаво, як вам тут живеться.",
			"Живемо помаленьку... Скажу тобі, що сам колись від діда чув: у кожній хаті живе свій господар. Його не видно, та він усе бачить.",
			"Як збудуєш собі хату — шануй її. А як почнуться в ній дива — пил сам береться, миші шкребуться, молоко кисне — приходь, побалакаємо."};

	private static final String[] TROUBLE_ANSWER = {
			"Ох... Отак воно й буває, коли хата стоїть без господаря. Кожна хата має свою душу. Коли її не шанують — вона гнівається.",
			"Скажу тобі, як старий чоловік: у цьому житті легких відповідей не буває. Я багато чого вже забув...",
			"Та чував я, що відьми знаються на цьому більше за нас. Живуть вони на болотах, у самотніх хатинах на палях.",
			"Кажуть, у відьом бувають старі сувої про духів, що бережуть хату. Тільки бережися: відьма гостей не любить. Іди з миром, дитино."};

	private static final String[] KNOWS = {"@Діду, я знайшов відьму на болоті. У неї був старий сувій — про того, хто береже хату.",
			"О, то ти вже знаєш більше, ніж старий! Значить, не злякався дороги...",
			"Тепер усе в твоїх руках. Шануй господаря хати — і він шануватиме тебе. Легких відповідей не буває, та ти свою знайшов."};

	/** Історія пустки: де взяти домовика, коли свого нема (вигнали або хата нова). */
	private static final String[] PUSTKA = {"@Діду, у моїй хаті нема господаря. Сам він не прийде... Де ж його знайти?",
			"Ех... Сідай ближче, розповім тобі про пустку. Бачив, може, хату на краю селища — без дверей, з дірявими стінами? Там колись жила баба Явдоха з сином Іваном.",
			"Добра була хата: піч завжди тепла, рушники на покутті, хліб на столі. І господар у ній був — дбайливий, хоч і буркотливий.",
			"Та пішов Іван на війну й не вернувся. А Явдоха вже стара була — зимою й не стало її. Хату ніхто не взяв, так і стоїть пусткою.",
			"А господар лишився. Нікуди йому йти: так і сидить на холодній печі, в старому личаку, що від Івана зостався. Сирота тепер.",
			"Як хочеш його покликати — іди туди вночі. Розпали ту піч, щоб знову затеплилась. І пригости його — та не абичим, а тим, що він любить. Хто його знає, що саме... пробуй.",
			"Якщо прийме — забирай у тому личаку й неси додому. Удома випусти на свою піч, теж уночі.",
			"Тільки затям: у холодну хату без рушника він не піде — рушник то оберіг роду. І в прокляту, де попереднього господаря скривдили, — теж. Спершу очисти.",
			"Рушник вишити нехитро: дві білі вовни, нитка й барвник. Яким барвником вишиєш — такий і узор. Повісь на стіну в хаті."};

	/** Як очистити хату, звідки прогнали господаря. Остання сторінка — рецепт пучка зілля. */
	private static final String[] CLEANSE = {"@Діду, я прогнав зі своєї хати господаря... Тепер там лихо коїться, і нового не докличешся.",
			"Ох, недобре вчинив... Де господаря скривдили, там лихо гніздо в'є. Жоден домовик у таку хату не піде — чує, що там сталося.",
			"Та не журися: все можна поправити. Спершу прибери хату до порошинки — пил, павутиння, мишачі нори.",
			"А тоді збери зілля — папороть, кульбабу й волошку, — перев'яжи ниткою й обкури хату. Дим зілля лихо виганяє.",
			"Як очистиш — приходь, розкажу, де шукати нового господаря. Сам він не прийде."};

	private static final String[] TROUBLE_WORDS = {"миші прогризли нору в стіні", "їжа в скринях псується — хліб цвіте, молоко кисне", "уночі хтось ходить хатою, двері рипають",
			"піч сама гасне й не хоче горіти", "квіти у вазонах в'януть", "пил береться нізвідки", "по кутках обсідає павутиння"};

	private int mode = -1;
	private int kinds;
	@Nullable
	private String[] branch;
	private int recipePage = -1;
	@Nullable
	private QuestRecipes.Kind recipeKind;
	@Nullable
	private String hint;

	public ElderScreen(int elderId) {
		super(elderId, NAME);
	}

	public static void open(int elderId) {
		Minecraft.getInstance().setScreen(new ElderScreen(elderId));
	}

	@Nullable
	private ElderEntity elder() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.getEntity(speakerId) instanceof ElderEntity e ? e : null;
	}

	/** Гравець перелічує, що коїться в його хаті. */
	private String troubleSpeech() {
		List<String> seen = new ArrayList<>();
		for (int i = 0; i < TROUBLE_WORDS.length; i++)
			if ((kinds & (1 << i)) != 0)
				seen.add(TROUBLE_WORDS[i]);
		if (seen.isEmpty())
			return "@Діду, у моїй хаті щось недобре коїться. Не знаю, як і пояснити... Наче хтось на мене гнівається.";
		if (seen.size() > 4)
			seen = seen.subList(0, 4);
		return "@Діду, у моїй хаті щось недобре коїться: " + String.join(", ", seen) + ". Не знаю, що й робити...";
	}

	private void branch(String[] pages, @Nullable String hint) {
		recipeKind = pages == PUSTKA ? QuestRecipes.Kind.TOWEL : pages == CLEANSE ? QuestRecipes.Kind.HERBS : null;
		recipePage = pages == PUSTKA ? pages.length - 1 : pages == CLEANSE ? 3 : -1;
		branch = pages;
		this.hint = hint;
		rebuild();
	}

	@Override
	public void tick() {
		// чекаємо, поки сервер скаже, з ким і про що мова (зазвичай 1-2 тіки)
		if (mode < 0) {
			ElderEntity e = elder();
			Minecraft mc = Minecraft.getInstance();
			if (e != null && mc.player != null && e.getListenerId() == mc.player.getId()) {
				mode = e.getTalkFlags();
				kinds = e.getTroubleKinds();
				rebuild();
			}
		}
		super.tick();
	}

	@Override
	protected void build() {
		if (mode < 0) {
			waiting(NAME);
			return;
		}
		if (branch == null) {
			say(NAME, GREETING);
			if ((mode & ElderEntity.FLAG_CLEANSE) != 0)
				choice("Як очистити хату?", () -> branch(CLEANSE, "Прибери й обкури хату"));
			if ((mode & ElderEntity.FLAG_PUSTKA) != 0)
				choice("Де знайти господаря?", () -> branch(PUSTKA, "Шукай пустку в селищі"));
			if ((mode & ElderEntity.FLAG_KNOWS) != 0 && (mode & ElderEntity.FLAG_PUSTKA) == 0)
				choice("Я був у відьми", () -> branch(KNOWS, null));
			else if ((mode & ElderEntity.FLAG_TROUBLED) != 0)
				choice("У моїй хаті біда...", () -> {
					String[] pages = new String[TROUBLE_ANSWER.length + 1];
					pages[0] = troubleSpeech();
					System.arraycopy(TROUBLE_ANSWER, 0, pages, 1, TROUBLE_ANSWER.length);
					branch(pages, "Шукай відьму на болоті");
				});
			choice("Просто зайшов, діду", () -> branch(CHAT, null));
			bye("Бувайте, діду");
			return;
		}
		say(NAME, String.join("|", branch));
		bye(hint == null ? "Дякую, діду" : "Дякую, діду §8(" + hint + ")");
	}

	@Override
	protected void extra(GuiGraphics g, int mouseX, int mouseY, int bottom) {
		if (recipeKind == null || page() != recipePage)
			return;
		int x = (width - QuestRecipes.WIDTH) / 2, y = bottom - QuestRecipes.HEIGHT - 8;
		g.fill(x - 6, y - 6, x + QuestRecipes.WIDTH + 6, y + QuestRecipes.HEIGHT + 6, 0xD8E9DDBF);
		RecipeDraw d = new RecipeDraw(g, font, RecipeDraw.VANILLA, mouseX, mouseY);
		QuestRecipes.draw(d, recipeKind, x, y);
		d.renderHoverTooltip();
	}
}
