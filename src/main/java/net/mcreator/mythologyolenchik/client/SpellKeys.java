package net.mcreator.mythologyolenchik.client;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.mcreator.mythologyolenchik.quest.Adventurer;
import net.mcreator.mythologyolenchik.quest.Spells;
import net.mcreator.mythologyolenchik.quest.Spells.ClientSpells;

/**
 * Дві клавіші замовлянь (документ «Прогресія», X.1): G — обрати замовляння (перебір вивчених), R — промовити.
 * Назви — прямим текстом, бо мовні файли перегенеровує MCreator. Смужка сили — над хотбаром, лише коли
 * сила не повна або щойно щось промовлено/обрано.
 */
public final class SpellKeys {
	private static final String CATEGORY = "Міфологія: замовляння";
	public static final KeyMapping SELECT = new KeyMapping("Обрати замовляння", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);
	public static final KeyMapping CAST = new KeyMapping("Промовити замовляння", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
	private static long shownUntil;

	private SpellKeys() {
	}

	static List<Adventurer.Spell> learned() {
		CompoundTag d = Adventurer.client();
		List<Adventurer.Spell> out = new ArrayList<>();
		for (Adventurer.Spell s : Adventurer.Spell.values())
			if (Adventurer.tier(d, s) > 0)
				out.add(s);
		return out;
	}

	static Adventurer.Spell selected(List<Adventurer.Spell> learned) {
		if (learned.isEmpty())
			return null;
		return learned.get(Math.floorMod(ClientSpells.selected, learned.size()));
	}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Setup {
		@SubscribeEvent
		public static void keys(RegisterKeyMappingsEvent event) {
			event.register(SELECT);
			event.register(CAST);
		}

		@SubscribeEvent
		public static void overlay(RegisterGuiOverlaysEvent event) {
			event.registerAboveAll("spell_power", (gui, graphics, partial, width, height) -> draw(graphics, width, height));
		}
	}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT)
	public static final class Ticks {
		@SubscribeEvent
		public static void tick(TickEvent.ClientTickEvent event) {
			if (event.phase != TickEvent.Phase.END)
				return;
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null)
				return;
			while (SELECT.consumeClick()) {
				List<Adventurer.Spell> l = learned();
				if (l.isEmpty()) {
					mc.player.displayClientMessage(Component.literal("§7Ви ще не знаєте жодного замовляння. Спитайте науки у знахарки."), true);
					continue;
				}
				ClientSpells.selected = Math.floorMod(ClientSpells.selected + 1, l.size());
				Adventurer.Spell s = selected(l);
				mc.player.displayClientMessage(Component.literal("§b✦ " + s.title + " " + Adventurer.roman(Adventurer.tier(Adventurer.client(), s))
						+ (l.size() == 1 ? " §7(інших ще не вивчено)" : "")), true);
				shownUntil = System.currentTimeMillis() + 3000;
			}
			while (CAST.consumeClick()) {
				if (mc.screen != null)
					continue;
				Adventurer.Spell s = selected(learned());
				if (s == null) {
					mc.player.displayClientMessage(Component.literal("§7Ви ще не знаєте жодного замовляння."), true);
					continue;
				}
				Spells.requestCast(s);
				shownUntil = System.currentTimeMillis() + 4000;
			}
		}
	}

	static void draw(GuiGraphics g, int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.screen != null)
			return;
		Adventurer.Spell s = selected(learned());
		if (s == null)
			return;
		long now = System.currentTimeMillis();
		float power = ClientSpells.now();
		boolean cooling = now < ClientSpells.cooldownUntil;
		if (power >= Spells.MAX_POWER && !cooling && now > shownUntil)
			return;
		int w = 82, x = width / 2 + 96, y = height - 22;
		int tier = Adventurer.tier(Adventurer.client(), s);
		String label = s.title + " " + Adventurer.roman(tier);
		g.drawString(mc.font, label, x, y - 10, cooling ? 0xFF8899AA : 0xFFCFE6FF, true);
		g.fill(x - 1, y - 1, x + w + 1, y + 6, 0xAA0E1620);
		int fill = (int) (w * power / Spells.MAX_POWER);
		g.fill(x, y, x + fill, y + 5, cooling ? 0xFF5B7590 : 0xFF8FD3FF);
		// позначки ціни: порив і підскок
		int gust = w * Spells.GUST_COST / Spells.MAX_POWER, hop = w * Spells.HOP_COST / Spells.MAX_POWER;
		if (s == Adventurer.Spell.WIND)
			g.fill(x + gust, y, x + gust + 1, y + 5, 0x88FFFFFF);
		if (s == Adventurer.Spell.WIND && tier >= 2)
			g.fill(x + hop, y, x + hop + 1, y + 5, 0x88FFFFFF);
		if (cooling) {
			float left = (ClientSpells.cooldownUntil - now) / 2500F;
			g.fill(x, y + 6, x + (int) (w * Math.min(1, left)), y + 7, 0xCCFFFFFF);
		}
	}
}
