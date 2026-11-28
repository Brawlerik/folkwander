package net.mcreator.mythologyolenchik.client.gui;

import net.mcreator.mythologyolenchik.decor.DecorPicker;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class DecorPickerScreen extends Screen {
	private final InteractionHand hand;
	private final ItemStack item;
	private final int slot;
	private int size, design;
	private Button sizeButton, designButton;

	private DecorPickerScreen(InteractionHand hand, ItemStack item) {
		super(item.is(net.mcreator.mythologyolenchik.decor.BigIcons.ITEM) ? Component.literal("Ікона") : item.getHoverName());
		this.hand = hand;
		this.item = item.copy();
		this.slot = Minecraft.getInstance().player.getInventory().selected;
		size = DecorPicker.size(item);
		design = DecorPicker.design(item);
	}
	public static void open(InteractionHand hand, ItemStack item) {
		Minecraft.getInstance().setScreen(new DecorPickerScreen(hand, item));
	}
	@Override protected void init() {
		int x = width / 2, y = height / 2 - 5;
		if (DecorPicker.hasSize(item)) sizeButton = addRenderableWidget(Button.builder(Component.empty(), b -> change(true, 1)).bounds(x - 68,y,136,20).build());
		designButton = addRenderableWidget(Button.builder(Component.empty(), b -> change(false, 1)).bounds(x - 68,y + 24,136,20).build());
		for (int dir : new int[] {-1, 1}) {
			int buttonX = x + (dir < 0 ? -92 : 72);
			if (DecorPicker.hasSize(item)) addRenderableWidget(Button.builder(Component.literal(dir < 0 ? "<" : ">"), b -> change(true, dir)).bounds(buttonX,y,20,20).build());
			addRenderableWidget(Button.builder(Component.literal(dir < 0 ? "<" : ">"), b -> change(false, dir)).bounds(buttonX,y + 24,20,20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Обрати"), b -> {
			Quests.CHANNEL.sendToServer(new DecorPicker.Choice(hand, size, design, slot, Item.getId(item.getItem())));
			onClose();
		}).bounds(x - 55,y + 51,110,20).build());
		update();
	}
	private void change(boolean dimension, int direction) {
		if (dimension) {
			size = Math.floorMod(size + direction, DecorPicker.sizes(item).length);
			if (item.is(net.mcreator.mythologyolenchik.decor.BigIcons.ITEM))
				design = 0;
		}
		else
			design = Math.floorMod(design + direction, DecorPicker.count(item));
		update();
	}
	private void update() {
		int[] dimensions = DecorPicker.sizes(item)[size];
		if (sizeButton != null) sizeButton.setMessage(Component.literal(dimensions[0] + " × " + dimensions[1]));
		designButton.setMessage(Component.literal(DecorPicker.title(item, size, design)));
	}
	@Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		int x = width / 2, y = height / 2;
		renderBackground(graphics);
		graphics.fill(x - 100, y - 65, x + 100, y + 75, 0xff32251c);
		graphics.renderOutline(x - 100,y - 65,200,140,0xffb89766);
		graphics.drawCenteredString(font,title,x,y - 54,0xffeed5a5);
		graphics.renderItem(DecorPicker.preview(item, size, design), x - 8,y - 33);
		super.render(graphics,mouseX,mouseY,partial);
	}
	@Override public boolean isPauseScreen() { return false; }
}

