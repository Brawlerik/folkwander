package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.hut.HutWitchEntity;

import javax.annotation.Nullable;

/**
 * Розмова з Бабою-Ягою після перемоги над її болотяною хатою — субтитрами. Розповідає про духа хати й віддає свій сувій.
 * Сторінки з "@" каже гравець. Торгівля — єдине, що відкриває вікно.
 */
public class YagaScreen extends TalkScreen {
	private static final String NAME = "Баба-Яга";
	private static final String GREETING = "Хе-хе-хе... Збив з ніг мою хатку, то й сміливий. Давно до мене ніхто живий не доходив. Ну, кажи, чого прийшов до старої Яги?";

	private static final String LORE = "@Бабо, старець із селища казав, що ви знаєте про духів, які бережуть хату."
			+ "|Знаю, аякже... Старець твій ще в колисці кричав, а я вже з ними зналася. Кожна хата має господаря — домовика."
			+ "|Малий він, волохатий, сидить за піччю. Як шануєш хату — він її береже: і пил змете, і мишей прожене, і худобу догляне."
			+ "|А як ображають його — гнівається. Тоді й молоко кисне, і піч гасне, і вночі хтось хатою ходить. То він тобі знак дає."
			+ "|Як його задобрити, як покликати, як не прогнівити — усе в моєму сувої записано. Мені він ні до чого, я своє вже пам'ятаю."
			+ "|Тримай. Прочитай уважно, та не загуби. А як знов прийдеш хату мою будити — сама тебе в печі засмажу! Хе-хе-хе...";

	private static final String KNOWN = "@Бабо, я вже читав ваш сувій про домовика."
			+ "|Читав, кажеш? Ну то й добре. Значить, не дурень, хоч і хати чужі валиш."
			+ "|Шануй свого господаря — і він тебе шануватиме. А як чогось треба з мого зілля — приходь, поторгуємо.";

	private int flags = -1;
	@Nullable
	private String branch;

	public YagaScreen(int witchId) {
		super(witchId, NAME);
	}

	public static void open(int witchId) {
		Minecraft.getInstance().setScreen(new YagaScreen(witchId));
	}

	@Nullable
	private HutWitchEntity witch() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.getEntity(speakerId) instanceof HutWitchEntity w ? w : null;
	}

	@Override
	public void tick() {
		if (flags < 0) {
			HutWitchEntity w = witch();
			Minecraft mc = Minecraft.getInstance();
			if (w != null && mc.player != null && w.listenerId() == mc.player.getId()) {
				flags = w.talkFlags();
				rebuild();
			}
		}
		super.tick();
	}

	private void trade() {
		Quests.CHANNEL.sendToServer(new HutWitchEntity.TradeMessage(speakerId));
		onClose();
	}

	@Override
	protected void build() {
		if (flags < 0) {
			waiting(NAME);
			return;
		}
		if (branch == null) {
			say(NAME, GREETING);
			boolean knows = (flags & HutWitchEntity.TALK_KNOWS) != 0;
			choice(knows ? "Я читав ваш сувій" : "Розкажіть про духа хати", () -> {
				branch = knows ? KNOWN : LORE;
				rebuild();
			});
			choice("Поторгуймо, бабо", this::trade);
			bye("Бувайте, бабо");
			return;
		}
		say(NAME, branch);
		choice("Поторгуймо", this::trade);
		bye(branch == LORE ? "Дякую, бабо (прочитати сувій)" : "Дякую, бабо");
	}
}
