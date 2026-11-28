package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.settlement.Economy;
import net.mcreator.mythologyolenchik.settlement.VillageMarket;

public final class VillageMarketScreen extends Screen {
	private static final int WOOD = 0xff463024, PAPER = 0xffeee2c4, INK = 0xff36251b, MUTED = 0xff6d5848;
	private final CompoundTag data;
	private int left, top, panelWidth, panelHeight, tab, scroll;
	private boolean pending;

	private VillageMarketScreen(CompoundTag data) {
		super(Component.literal(data.getBoolean("Wallet") ? "Гаманець" : data.getString("Name")));
		this.data = data;
	}

	public static void open(CompoundTag data) {
		if (data == null)
			return;
		Minecraft mc = Minecraft.getInstance();
		VillageMarketScreen screen = new VillageMarketScreen(data);
		if (mc.screen instanceof VillageMarketScreen old && old.data.getInt("Token") == data.getInt("Token")) {
			screen.tab = old.tab;
			screen.scroll = old.scroll;
		}
		mc.setScreen(screen);
	}

	private boolean wallet() { return data.getBoolean("Wallet"); }

	private void send(int action, int argument) {
		if (pending && action != VillageMarket.EXIT)
			return;
		pending = true;
		Quests.CHANNEL.sendToServer(new VillageMarket.Action(data.getInt("Token"), action, argument));
	}

	private java.util.List<CompoundTag> offers() {
		return data.getList("Lots", 10).stream().map(CompoundTag.class::cast)
				.filter(row -> row.getBoolean("Buy") == (tab == 0)).toList();
	}

	private int rows() { return Math.max(1, (panelHeight - 94) / 22); }

	private int serviceRows() { return Math.max(1, (panelHeight - 147) / 21); }

	@Override
	protected void init() {
		panelWidth = Math.min(346, width - 10);
		panelHeight = Math.min(250, height - 10);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		button("Відійти", left + panelWidth - 66, top + panelHeight - 25, 60, this::onClose);
		if (wallet()) {
			button("Скласти монети", left + 14, top + 89, 110, () -> send(VillageMarket.DEPOSIT, 0));
			button("1 мідяк", left + 14, top + 116, 81, () -> send(VillageMarket.WITHDRAW, Economy.COPPER)).active = data.getInt("Cash") >= Economy.COPPER;
			button("1 срібняк", left + 98, top + 116, 81, () -> send(VillageMarket.WITHDRAW, Economy.SILVER)).active = data.getInt("Cash") >= Economy.SILVER;
			button("1 золотий", left + 182, top + 116, 81, () -> send(VillageMarket.WITHDRAW, Economy.GOLD)).active = data.getInt("Cash") >= Economy.GOLD;
			return;
		}
		String[] tabs = {"Купити", "Продати", "Послуги"};
		for (int i = 0; i < tabs.length; i++) {
			int selected = i;
			button(tabs[i], left + 12 + 75 * i, top + 42, 70, () -> {
				tab = selected;
				scroll = 0;
				rebuildWidgets();
			}).active = tab != i;
		}
		if (tab == 2) {
			if (data.getBoolean("Mill"))
				button("Замовити помел · 6 мідяків", left + 13, top + 93, 200, () -> send(VillageMarket.GRIND, 0));
			if (data.getInt("Repair") > 0)
				button("Полагодити · " + Economy.format(data.getInt("Repair")), left + 13, top + 90, 200, () -> send(VillageMarket.REPAIR, 0));
			var services = data.getList("Services", 10);
			int span = serviceRows();
			scroll = Math.min(scroll, Math.max(0, services.size() - span));
			for (int i = 0; i < span && scroll + i < services.size(); i++) {
				CompoundTag service = services.getCompound(scroll + i);
				button(font.plainSubstrByWidth(service.getString("L"), panelWidth - 34), left + 13, top + 117 + i * 21,
						panelWidth - 26, () -> send(VillageMarket.SERVICE, service.getInt("A")));
			}
			return;
		}
		var offers = offers();
		scroll = Math.min(scroll, Math.max(0, offers.size() - rows()));
		for (int i = 0; i < rows() && i + scroll < offers.size(); i++) {
			CompoundTag row = offers.get(i + scroll);
			button(tab == 0 ? "Купити" : "Продати", left + panelWidth - 70, top + 66 + i * 22, 59,
					() -> send(VillageMarket.TRADE, row.getInt("Id"))).active = row.getInt("Stock") > 0;
		}
	}

	private Button button(String text, int x, int y, int width, Runnable action) {
		return addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, width, 18).build());
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		if (!wallet() && y >= top + 63 && y < top + panelHeight - 30 && x >= left && x < left + panelWidth) {
			int maximum = tab == 2 ? data.getList("Services", 10).size() - serviceRows() : offers().size() - rows();
			scroll = Math.max(0, Math.min(Math.max(0, maximum), scroll + (amount > 0 ? -1 : 1)));
			rebuildWidgets();
			return true;
		}
		return super.mouseScrolled(x, y, amount);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float frame) {
		renderBackground(g);
		g.fill(left, top, left + panelWidth, top + panelHeight, WOOD);
		g.fill(left + 4, top + 4, left + panelWidth - 4, top + panelHeight - 4, PAPER);
		int x = left + 13;
		g.drawString(font, getTitle(), x, top + 12, INK, false);
		g.drawString(font, "Усього у тебе: " + Economy.format(data.getInt("Balance")), x, top + 27, MUTED, false);
		if (wallet()) {
			g.drawString(font, "У гаманці: " + Economy.format(data.getInt("Cash")), x, top + 55, INK, false);
			g.drawString(font, "Вийняти монету", x, top + 74, MUTED, false);
		} else if (tab == 2) {
			String service = data.getBoolean("Mill") ? "4 пшениці → 3 борошна"
					: data.getInt("Repair") > 0 ? "Відновлення чверті міцності інструмента в руці."
					: data.getList("Services", 10).isEmpty() ? "Сьогодні доступна торгівля." : "Вибери послугу.";
			g.drawWordWrap(font, Component.literal(service), x, top + 69, panelWidth - 28, INK);
		} else {
			renderOffers(g, x);
		}
		String message = font.plainSubstrByWidth(data.getString("Message"), panelWidth - 90);
		g.drawString(font, message, x, top + panelHeight - 21, MUTED, false);
		super.render(g, mouseX, mouseY, frame);
	}

	private void renderOffers(GuiGraphics g, int x) {
		var offers = offers();
		if (offers.isEmpty())
			g.drawString(font, tab == 0 ? "Товарів немає." : "Крамар зараз нічого не скуповує.", x, top + 72, MUTED, false);
		for (int i = 0; i < rows() && i + scroll < offers.size(); i++) {
			CompoundTag row = offers.get(i + scroll);
			ItemStack goods = ItemStack.of(row.getCompound("Goods"));
			int y = top + 67 + i * 22;
			g.fill(left + 8, y - 2, left + panelWidth - 7, y + 18, i % 2 == 0 ? 0xffe0d1ad : 0xffe9dbb9);
			g.renderItem(goods, x, y);
			String name = goods.getCount() + " × " + goods.getHoverName().getString();
			g.drawString(font, font.plainSubstrByWidth(name, panelWidth - 107), x + 22, y, INK, false);
			String note = Economy.format(row.getInt("Price")) + " · партій " + row.getInt("Stock");
			g.drawString(font, font.plainSubstrByWidth(note, panelWidth - 107), x + 22, y + 9, MUTED, false);
		}
	}

	@Override
	public void onClose() {
		send(VillageMarket.EXIT, 0);
		super.onClose();
	}

	@Override
	public boolean isPauseScreen() { return false; }
}
