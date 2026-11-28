package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.forest.ForestTalk;
import net.mcreator.mythologyolenchik.forest.ForestNet;

/** Розмова з лісовиком, сторожем, Господарем, майстрами й людьми в лісі — субтитрами, як і всі інші розмови. */
public class ForestTalkScreen extends TalkScreen {
	private final ForestTalk.Open msg;

	public ForestTalkScreen(ForestTalk.Open msg) {
		super(msg.entity(), msg.speaker());
		this.msg = msg;
	}

	public static void open(ForestTalk.Open msg) {
		Minecraft.getInstance().setScreen(new ForestTalkScreen(msg));
	}

	@Override
	protected void build() {
		say(msg.speaker(), msg.text());
		String[] o = msg.options();
		for (int i = 0; i < o.length; i++) {
			int k = i;
			choice(o[i], () -> {
				ForestNet.CHANNEL.sendToServer(new ForestTalk.Answer(msg.entity(), k));
				onClose(); // якщо розмова триває, сервер одразу пришле наступну репліку
			});
		}
		if (o.length == 0)
			bye("...");
	}
}
