package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.home.TowelBlock;
import net.mcreator.mythologyolenchik.home.HomeContent;

/**
 * Картинки рецептів оберегів (підкова, рушник, пучок зілля) — для розмови з Домовиком, зі старцем і для записника.
 * Кожна картинка 104×54: сітка / інгредієнти, стрілка, результат.
 */
public final class QuestRecipes {
	public static final int WIDTH = 104, HEIGHT = 54;

	public enum Kind {
		HORSESHOE("horseshoe"), TOWEL("towel_red"), HERBS("herb_bundle");

		public final String recipe;

		Kind(String recipe) {
			this.recipe = recipe;
		}
	}

	private static final Item[] DYES = {Items.RED_DYE, Items.BLACK_DYE, Items.BLUE_DYE, Items.GREEN_DYE, Items.YELLOW_DYE};

	private QuestRecipes() {
	}

	/** Чи гравець уже запам'ятав цей рецепт (його навчили — він є в книзі рецептів). */
	public static boolean known(Kind kind) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null)
			return false;
		return mc.level.getRecipeManager().byKey(new ResourceLocation("mythology_olenchik", kind.recipe))
				.map(r -> mc.player.getRecipeBook().contains(r)).orElse(false);
	}

	/** Який рецепт показати в записнику на цьому кроці квесту (лише якщо гравця вже навчили). */
	public static Kind forStep(Quest q, int step) {
		Kind k = switch (q) {
			case HORSESHOE -> step == 0 ? Kind.HORSESHOE : null;
			case TOWEL -> step == 0 ? Kind.TOWEL : null;
			case BANISHED -> Kind.HERBS;
			case INVITE -> Kind.TOWEL;
			default -> null;
		};
		return k != null && known(k) ? k : null;
	}

	private static ItemStack s(Item i) {
		return new ItemStack(i);
	}

	public static void draw(RecipeDraw d, Kind kind, int x, int y) {
		ItemStack e = ItemStack.EMPTY;
		switch (kind) {
			case HORSESHOE -> {
				ItemStack i = s(Items.IRON_INGOT);
				d.grid(x, y, i, e, i, i, e, i, e, i, e);
				d.arrow(x + 59, y + 19);
				d.slot(x + 85, y + 18, s(HomeContent.horseshoeItem));
			}
			case TOWEL -> {
				// кольори вишивки по черзі: який барвник — така й вишивка
				int c = (int) ((System.currentTimeMillis() / 1500) % TowelBlock.IDS.length);
				shapeless(d, x, y, s(Items.WHITE_WOOL), s(Items.WHITE_WOOL), s(Items.STRING), s(DYES[c]), s(HomeContent.towelItems[c]));
			}
			case HERBS -> {
				ItemStack out = s(HomeContent.herbBundle);
				out.setCount(2);
				shapeless(d, x, y, s(Items.STRING), s(Items.FERN), s(Items.DANDELION), s(Items.CORNFLOWER), out);
			}
		}
	}

	/** Безформний рецепт: 4 інгредієнти квадратиком 2×2 по центру висоти. */
	private static void shapeless(RecipeDraw d, int x, int y, ItemStack a, ItemStack b, ItemStack c, ItemStack dd, ItemStack out) {
		d.slot(x + 9, y + 9, a);
		d.slot(x + 27, y + 9, b);
		d.slot(x + 9, y + 27, c);
		d.slot(x + 27, y + 27, dd);
		d.arrow(x + 59, y + 19);
		d.slot(x + 85, y + 18, out);
	}
}
