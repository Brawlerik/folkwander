package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;

/**
 * "Сувій з рецептом каші" — сувій, що відкривається як сторінка: трохи історії, намальований рецепт каші
 * та як провести обряд.
 */
public class DomovykNotesScreen extends Screen {
	private static final ResourceLocation SCROLL = new ResourceLocation("mythology_olenchik:textures/screens/domovyk_notes_scroll.png");
	private static final int W = 210, H = 236;
	private float parchmentScale;
	private int left, top;

	private final ResourceLocation recipe;

	public DomovykNotesScreen(ResourceLocation recipe) {
		super(Component.literal("Сувій з рецептом"));
		this.recipe = recipe;
	}

	public static void open(ResourceLocation recipe) {
		Minecraft.getInstance().setScreen(new DomovykNotesScreen(recipe));
	}

	@Override
	protected void init() {
		parchmentScale = Math.min(1F, Math.min((width - 8) / (float) W, (height - 30) / (float) H));
		left = (width - Math.round(W * parchmentScale)) / 2;
		top = (height - 24 - Math.round(H * parchmentScale)) / 2;
		addRenderableWidget(Button.builder(Component.literal("Згорнути"), b -> onClose()).bounds(width / 2 - 40, height - 22, 80, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
		renderBackground(g);
		g.pose().pushPose();
		g.pose().translate(left, top, 0);
		g.pose().scale(parchmentScale, parchmentScale, 1);
		g.blit(SCROLL, 0, 0, 0, 0, W, H, 256, 256);
		RecipeDraw d = new RecipeDraw(g, font, RecipeDraw.PARCHMENT, (int) ((mouseX - left) / parchmentScale), (int) ((mouseY - top) / parchmentScale));
		int x = 16, cx = W / 2;
		if (!recipe.equals(net.mcreator.mythologyolenchik.item.DomovykNotesItem.OFFERING_RECIPE)) {
			drawRecipe(d);
			g.pose().popPose();
			super.render(g, mouseX, mouseY, partialTicks);
			return;
		}

		d.centered("§lСувій з рецептом каші", cx, 20);
		d.wrapped("Хочеш, щоб у хаті жив Домовик — пригости його кашею. Змішай у мисці молоко, пшеницю та цукор:", x, 34, W - 32);

		// рецепт каші (безформний — розкладаємо як зручно)
		int gy = 64;
		int gx = cx - 54;
		d.grid(gx, gy, new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.WHEAT), new ItemStack(Items.WHEAT), ItemStack.EMPTY, new ItemStack(Items.BOWL), ItemStack.EMPTY,
				ItemStack.EMPTY, new ItemStack(Items.SUGAR), ItemStack.EMPTY);
		d.arrow(gx + 60, gy + 19);
		d.slot(gx + 88, gy + 18, new ItemStack(MythologyOlenchikModItems.RITUAL_OBJECT.get()));

		// обряд: каша на печі, уночі
		int ry = 128;
		d.item(cx - 46, ry, new ItemStack(MythologyOlenchikModItems.RITUAL_OBJECT.get()));
		d.text("на", cx - 25, ry + 4);
		d.item(cx - 8, ry, new ItemStack(Items.FURNACE));
		d.text("уночі", cx + 14, ry + 4);
		d.wrapped("Уночі постав кашу на піч або коптильню, розпали її та відійди на кілька кроків.", x, ry + 22, W - 32);

		d.wrapped("Підкрадайся навшпиньки. Домовика можна задобрити люлькою.", x, ry + 51, W - 32);

		d.renderHoverTooltip();
		g.pose().popPose();
		super.render(g, mouseX, mouseY, partialTicks);
	}
	private void drawRecipe(RecipeDraw d) {
		var level = Minecraft.getInstance().level;
		if (level == null)
			return;
		var available = level.getRecipeManager().byKey(recipe);
		if (available.isEmpty())
			return;
		var recipeData = available.get();
		var result = recipeData.getResultItem(level.registryAccess());
		ItemStack[] cells = new ItemStack[9];
		java.util.Arrays.fill(cells, ItemStack.EMPTY);
		int width = recipeData instanceof net.minecraft.world.item.crafting.ShapedRecipe shape ? shape.getWidth() : 3;
		var ingredients = recipeData.getIngredients();
		for (int i = 0; i < Math.min(9, ingredients.size()); i++) {
			var options = ingredients.get(i).getItems();
			if (options.length > 0)
				cells[(i / width) * 3 + i % width] = options[0];
		}
		d.centered("§l" + result.getHoverName().getString(), W / 2, 34);
		d.centered(recipeData.getType() == net.minecraft.world.item.crafting.RecipeType.SMELTING ? "Випікай у печі" : "Змішай складники", W / 2, 56);
		d.grid(46, 83, cells);
		d.arrow(106, 102);
		d.slot(134, 102, result);
		d.renderHoverTooltip();
	}
}
