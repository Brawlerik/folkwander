package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.settlement.VillageNet;
import net.mcreator.mythologyolenchik.settlement.SettlementData;
import net.mcreator.mythologyolenchik.settlement.Dialogue;
import net.mcreator.mythologyolenchik.quest.Quests;

/** Розмова з жителем субтитрами: хто це, що каже, прохання; відповіді — рядками внизу. Вікно лише для торгівлі. */
public class SettlerScreen extends TalkScreen {
	private final CompoundTag d;

	public SettlerScreen(CompoundTag d) {
		super(d.getInt("Id"), d.getString("Name"));
		this.d = d;
	}

	public static void open(CompoundTag d) {
		Minecraft.getInstance().setScreen(new SettlerScreen(d));
	}

	private void send(int action) {
		send(action, 0);
	}

	private void send(int action, int argument) {
		Quests.CHANNEL.sendToServer(new VillageNet.ActionMessage(action, d.getInt("Id"), 0, argument));
		if (action == Dialogue.BYE || action == Dialogue.TRADE)
			onClose();
		else
			awaitReply(speakerName());
	}

	private String speakerName() {
		return d.getString("Name"); // лише ім'я: ремесло, вдача й ставлення — не в розмові
	}

	@Override
	protected void build() {
		String text = d.getString("Text");
		if (d.contains("Req")) {
			int st = d.getInt("ReqState");
			String req = (st == 2 ? "Ти пообіцяв: " : st == 3 ? "Вже допомагає інший: " : "Прохання: ") + d.getString("Req");
			text = text.isEmpty() ? req : text + "|" + req;
		}
		say(speakerName(), text.isEmpty() ? "..." : text);
		ListTag opts = d.getList("Opts", Tag.TAG_COMPOUND);
		for (int k = 0; k < opts.size(); k++) {
			CompoundTag option = opts.getCompound(k);
			choice(option.getString("L"), () -> send(option.getInt("A"), option.getInt("Arg")));
		}
		if (d.getBoolean("Submenu"))
			return;
		if (d.contains("Req")) {
			int st = d.getInt("ReqState");
			if (st == 1)
				choice("Візьмуся", () -> send(Dialogue.TAKE));
			else if (st == 2)
				choice("Віддати", () -> send(Dialogue.TAKE));
		}
		if (d.getBoolean("Discuss"))
			choice("Про завдання", () -> send(Dialogue.DISCUSS));
		if (d.getBoolean("Trade"))
			choice("Поторгуймо", () -> send(Dialogue.TRADE));
		choice("Чим займаєшся?", () -> send(Dialogue.DOING));
		choice("Що чути?", () -> send(Dialogue.GOSSIP));
		choice("Бувай", () -> send(Dialogue.BYE));
	}
}
