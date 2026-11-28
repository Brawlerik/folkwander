package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.mcreator.mythologyolenchik.pottery.PotteryContent;
import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.minecraft.util.RandomSource;

import net.mcreator.mythologyolenchik.home.HomeContent;

/**
 * Що продає й купує житель — за ремеслом і народом. Сіль дешева в Криму й дорога в Україні,
 * тараня — у степу: так чумакування приносить зиск. Ціни залежать від репутації.
 */
public final class Trades {
	private Trades() {
	}

	private static ItemStack em(int n) {
		return new ItemStack(Items.EMERALD, n);
	}

	private static MerchantOffer sell(Item item, int count, int price, int uses) {
		return new MerchantOffer(em(price), new ItemStack(item, count), uses, 1, 0.05F);
	}

	private static MerchantOffer sell(ItemStack st, int price, int uses) {
		return new MerchantOffer(em(price), st, uses, 1, 0.05F);
	}

	private static MerchantOffer buy(Item item, int count, int pay, int uses) {
		return new MerchantOffer(new ItemStack(item, count), em(pay), uses, 1, 0.05F);
	}

	static void stockHorseshoes(MerchantOffers offers) {
		if (offers.stream().noneMatch(offer -> offer.getResult().is(HomeContent.horseshoeItem)))
			offers.add(sell(HomeContent.horseshoeItem, 1, HorseShoes.PRICE / 8, 12));
	}

	static void fill(MerchantOffers o, Culture c, Profession p, RandomSource r) {
		Item salt = SettlementContent.salt, taranya = SettlementContent.taranya;
		switch (p) {
			case FARMER -> {
				o.add(sell(Items.BREAD, 4, 1, 16));
				o.add(sell(c == Culture.NORD ? Items.POTATO : c == Culture.TATAR ? Items.MELON_SLICE : Items.BEETROOT, 12, 1, 16));
				o.add(sell(Items.PUMPKIN_PIE, 3, 1, 12));
				o.add(buy(Items.BONE_MEAL, 16, 1, 12));
				o.add(sell(Items.EGG, 8, 1, 12));
				if (c == Culture.TATAR)
					o.add(sell(salt, 10, 1, 32)); // кримська сіль — дешево
				else if (c == Culture.STEP)
					o.add(sell(taranya, 6, 1, 24));
				else
					o.add(buy(salt, 4, 2, 16)); // сіль у ціні
			}
			case SMITH -> {
				o.add(buy(Items.COAL, 15, 1, 16));
				o.add(buy(Items.IRON_INGOT, 4, 1, 12));
				o.add(sell(Items.IRON_SWORD, 1, 6, 4));
				o.add(sell(Items.IRON_AXE, 1, 5, 4));
				o.add(sell(Items.IRON_HOE, 1, 3, 4));
				o.add(sell(Items.IRON_CHESTPLATE, 1, 12, 2));
				stockHorseshoes(o);
				o.add(sell(Items.CHAIN, 4, 1, 8));
			}
			case PRIEST -> {
				if (c == Culture.TATAR) {
					o.add(sell(Items.BOOK, 1, 2, 6));
					o.add(sell(Items.CANDLE, 3, 1, 8));
					o.add(sell(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING), 4, 3));
				} else {
					o.add(sell(Items.CANDLE, 3, 1, 12));
					o.add(sell(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING), 3, 4));
					o.add(sell(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.REGENERATION), 5, 3));
					o.add(sell(Items.BOOK, 1, 2, 6));
					o.add(sell(SettlementContent.aspenStake, 1, 4, 3));
				}
				o.add(buy(Items.HONEYCOMB, 4, 1, 12));
			}
			case INNKEEPER -> {
				if (c == Culture.TATAR) {
					o.add(sell(Items.COOKED_MUTTON, 3, 1, 16));
					o.add(sell(Items.HONEY_BOTTLE, 1, 1, 12));
					o.add(sell(Items.MELON_SLICE, 8, 1, 16));
				} else if (c == Culture.NORD) {
					o.add(sell(Items.COOKED_COD, 4, 1, 16));
					o.add(sell(Items.RABBIT_STEW, 1, 2, 8));
					o.add(sell(Items.HONEY_BOTTLE, 1, 1, 12));
				} else {
					o.add(sell(Items.MUSHROOM_STEW, 1, 1, 12));
					o.add(sell(Items.BEETROOT_SOUP, 1, 1, 12));
					o.add(sell(Items.COOKED_PORKCHOP, 3, 1, 16));
					o.add(sell(Items.HONEY_BOTTLE, 1, 1, 12));
					o.add(buy(salt, 4, 3, 16));
					o.add(buy(taranya, 6, 2, 16));
				}
				o.add(buy(Items.SUGAR, 12, 1, 12));
				o.add(buy(Items.SWEET_BERRIES, 20, 1, 12));
			}
			case MILLER -> {
				o.add(buy(Items.WHEAT, 20, 1, 16));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.BOROSHNO, 3, 1, 16));
				o.add(sell(net.mcreator.mythologyolenchik.decor.MillMechanisms.FLOUR_SACK.asItem(), 1, 2, 8));
				o.add(sell(Items.BREAD, 6, 1, 16));
				o.add(sell(Items.CAKE, 1, 2, 6));
				o.add(sell(Items.HAY_BLOCK, 2, 1, 8));
				o.add(sell(Items.COOKIE, 10, 1, 12));
			}
			case WEAVER -> {
				o.add(buy(Items.WHITE_WOOL, 12, 1, 12));
				o.add(buy(Items.STRING, 14, 1, 12));
				o.add(sell(Items.RED_WOOL, 2, 1, 16));
				o.add(sell(Items.RED_CARPET, 4, 1, 16));
				o.add(sell(Items.WHITE_BANNER, 1, 2, 6));
				for (Item t : HomeContent.towelItems)
					if (t != null && r.nextInt(3) == 0)
						o.add(sell(t, 1, 4, 3));
			}
			case POTTER -> {
				o.add(buy(Items.CLAY_BALL, 12, 1, 16));
				o.add(sell(Items.CLAY_BALL, 4, 1, 16));
				o.add(sell(PotteryContent.BOOK, 1, 2, 4));
				for (PotteryForm form : PotteryForm.ALL)
					o.add(buy(PotteryContent.item(form, false), 1, 1, 8));
				int first = r.nextInt(PotteryForm.ALL.length);
				for (int i = 0; i < 3; i++) {
					PotteryForm form = PotteryForm.at((first + i) % PotteryForm.ALL.length);
					o.add(sell(PotteryContent.stack(form, false, 1), 3, 6));
				}
				o.add(sell(Items.FLOWER_POT, 3, 1, 12));
				o.add(sell(Items.DECORATED_POT, 1, 2, 8));
				o.add(sell(Items.TERRACOTTA, 8, 1, 16));
				o.add(sell(Items.BRICKS, 6, 1, 16));
			}
			case BEEKEEPER -> {
				o.add(sell(Items.HONEY_BOTTLE, 2, 1, 16));
				o.add(sell(Items.HONEYCOMB, 3, 1, 16));
				o.add(sell(Items.BEEHIVE, 1, 6, 2));
				o.add(sell(Items.CANDLE, 4, 1, 12));
				o.add(buy(Items.GLASS_BOTTLE, 8, 1, 12));
			}
			case HERBALIST -> {
				o.add(sell(HomeContent.herbBundle, 1, 2, 8));
				o.add(sell(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING), 3, 4));
				o.add(sell(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.NIGHT_VISION), 4, 3));
				o.add(sell(SettlementContent.wreath, 1, 3, 4));
				o.add(buy(Items.POPPY, 12, 1, 12));
				o.add(buy(Items.BROWN_MUSHROOM, 8, 1, 12));
			}
			case SHEPHERD -> {
				o.add(sell(Items.WHITE_WOOL, 6, 1, 16));
				o.add(sell(Items.MUTTON, 6, 1, 16));
				o.add(sell(Items.LEATHER, 3, 1, 12));
				o.add(sell(Items.LEAD, 1, 1, 8));
				o.add(buy(Items.WHEAT, 20, 1, 16));
				if (c == Culture.STEP || c == Culture.TATAR)
					o.add(sell(SettlementContent.oxItem, 1, 14, 2));
			}
			case FISHER -> {
				o.add(sell(Items.COD, 6, 1, 16));
				o.add(sell(Items.SALMON, 4, 1, 16));
				o.add(sell(taranya, 4, 1, 16));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.RYBALSKA_SITKA_ITEM, 2, 1, 8));
				o.add(buy(Items.STRING, 12, 1, 12));
			}
			case COOPER -> {
				o.add(sell(Items.BARREL, 1, 2, 8));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.BALIA_ITEM, 1, 2, 6));
				o.add(sell(Items.BUCKET, 1, 3, 6));
				o.add(buy(Items.OAK_LOG, 12, 1, 16));
			}
			case SHOEMAKER -> {
				o.add(sell(Items.LEATHER_BOOTS, 1, 3, 6));
				o.add(sell(Items.LEATHER_HELMET, 1, 3, 4));
				o.add(buy(Items.LEATHER, 6, 1, 16));
			}
			case TEACHER -> {
				o.add(sell(Items.PAPER, 8, 1, 16));
				o.add(sell(Items.BOOK, 1, 2, 12));
				o.add(sell(Items.WRITABLE_BOOK, 1, 3, 6));
				o.add(sell(Items.MAP, 1, 4, 4));
			}
			case KOBZAR, LIRNYK -> {
				o.add(sell(p == Profession.KOBZAR ? net.mcreator.mythologyolenchik.decor.DecorBlocks.KOBZA : net.mcreator.mythologyolenchik.decor.DecorBlocks.LIRA, 1, 12, 1));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.SKRYPKA, 1, 10, 1));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.TREMBITA, 1, 9, 1));
				o.add(buy(Items.BREAD, 6, 1, 12));
			}
			case GYPSY -> {
				o.add(sell(Items.SHEARS, 1, 2, 4));
				o.add(sell(Items.CHAIN, 4, 2, 8));
				o.add(sell(Items.LANTERN, 1, 2, 6));
				o.add(sell(Items.IRON_SHOVEL, 1, 3, 3));
				o.add(buy(Items.IRON_INGOT, 4, 1, 12));
			}
			case CHUMAK -> {
				o.add(sell(salt, 8, 3, 32));
				o.add(sell(taranya, 6, 2, 24));
				o.add(sell(Items.LEATHER, 4, 1, 12));
				o.add(sell(SettlementContent.cartItem, 1, 10, 2));
				o.add(sell(SettlementContent.oxItem, 1, 16, 2));
				o.add(buy(Items.BREAD, 8, 1, 16));
				o.add(buy(Items.WHEAT, 24, 1, 16));
			}
			case CARPENTER -> {
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.LAVA_ITEM, 1, 3, 6));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.STIL_ITEM, 1, 4, 4));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.SKRYNIA_ITEM, 1, 6, 3));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.KOLYSKA_ITEM, 1, 5, 2));
				o.add(buy(Items.OAK_LOG, 12, 1, 16));
			}
			case TAILOR -> {
				o.add(sell(Items.LEATHER_CHESTPLATE, 1, 4, 4));
				o.add(sell(Items.LEATHER_LEGGINGS, 1, 3, 4));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.KYLYM_ITEM, 1, 5, 3));
				o.add(buy(Items.WHITE_WOOL, 10, 1, 16));
				o.add(buy(Items.STRING, 14, 1, 16));
			}
			case BAKER -> {
				o.add(sell(Items.BREAD, 6, 1, 24));
				o.add(sell(Items.COOKIE, 12, 1, 16));
				o.add(sell(Items.PUMPKIN_PIE, 4, 1, 12));
				o.add(sell(Items.CAKE, 1, 3, 4));
				o.add(sell(net.mcreator.mythologyolenchik.decor.DecorBlocks.MAKIVNYK, 2, 2, 8));
				o.add(buy(Items.WHEAT, 20, 1, 16));
				o.add(buy(Items.EGG, 12, 1, 12));
			}
			case BUTCHER -> {
				o.add(sell(Items.COOKED_PORKCHOP, 5, 1, 16));
				o.add(sell(Items.COOKED_BEEF, 5, 1, 16));
				o.add(sell(Items.COOKED_MUTTON, 6, 1, 16));
				o.add(sell(Items.LEATHER, 4, 1, 12));
				o.add(buy(Items.PORKCHOP, 10, 1, 16));
				o.add(buy(Items.BEEF, 10, 1, 16));
				o.add(buy(Items.RABBIT, 6, 1, 12));
			}
			case GROCER -> {
				o.add(sell(Items.TORCH, 16, 1, 24));
				o.add(sell(Items.LEAD, 2, 2, 8));
				o.add(sell(Items.CANDLE, 6, 1, 12));
				o.add(sell(Items.BUCKET, 1, 2, 8));
				o.add(sell(Items.IRON_SHOVEL, 1, 3, 4));
				o.add(sell(Items.BREAD, 8, 2, 16));
				o.add(sell(salt, 8, 1, 24));
				o.add(buy(Items.LEATHER, 6, 1, 12));
				o.add(buy(Items.STRING, 12, 1, 12));
			}
			case SCRIBE -> {
				o.add(sell(Items.BOOK, 1, 2, 8));
				o.add(sell(Items.WRITABLE_BOOK, 1, 3, 6));
				o.add(sell(Items.MAP, 1, 4, 4));
				o.add(sell(Items.PAPER, 12, 1, 16));
				o.add(buy(Items.FEATHER, 16, 1, 16));
				o.add(buy(Items.INK_SAC, 6, 1, 12));
				o.add(buy(Items.SUGAR_CANE, 24, 1, 16));
			}
			case STOREKEEPER -> {
				o.add(sell(Items.BARREL, 1, 2, 8));
				o.add(sell(Items.CHEST, 1, 2, 8));
				o.add(sell(Items.CHAIN, 4, 1, 8));
				o.add(buy(Items.OAK_PLANKS, 32, 1, 16));
				o.add(buy(Items.IRON_INGOT, 4, 1, 12));
			}
			case FISHMONGER -> {
				o.add(sell(Items.COOKED_COD, 6, 1, 12));
				o.add(sell(Items.COOKED_SALMON, 4, 1, 12));
				o.add(buy(Items.COD, 16, 1, 16));
				o.add(buy(Items.SALMON, 12, 1, 16));
			}
			case GREENGROCER -> {
				o.add(sell(Items.APPLE, 6, 1, 12));
				o.add(sell(Items.CARROT, 12, 1, 12));
				o.add(sell(Items.BROWN_MUSHROOM, 6, 1, 8));
				o.add(buy(Items.POTATO, 24, 1, 16));
				o.add(buy(Items.BEETROOT, 20, 1, 16));
				o.add(buy(Items.SWEET_BERRIES, 24, 1, 16));
			}
			case CLOTHIER -> {
				o.add(sell(Items.WHITE_WOOL, 6, 1, 12));
				o.add(sell(Items.RED_WOOL, 4, 1, 12));
				o.add(sell(Items.BLUE_DYE, 3, 1, 12));
				o.add(buy(Items.STRING, 16, 1, 16));
				o.add(buy(Items.WHITE_WOOL, 12, 1, 16));
			}
			case ARMORER -> {
				o.add(sell(Items.IRON_SWORD, 1, 4, 4));
				o.add(sell(Items.SHIELD, 1, 3, 4));
				o.add(sell(Items.CROSSBOW, 1, 4, 3));
				o.add(sell(Items.IRON_HELMET, 1, 5, 3));
				o.add(sell(Items.CHAINMAIL_CHESTPLATE, 1, 7, 2));
				o.add(buy(Items.IRON_INGOT, 6, 1, 16));
			}
			case JEWELER -> {
				o.add(sell(Items.GOLDEN_APPLE, 1, 9, 2));
				o.add(sell(Items.AMETHYST_SHARD, 4, 1, 12));
				o.add(sell(Items.CLOCK, 1, 6, 3));
				o.add(buy(Items.GOLD_INGOT, 3, 1, 12));
				o.add(buy(Items.LAPIS_LAZULI, 12, 1, 12));
				o.add(buy(Items.DIAMOND, 1, 4, 6));
			}
			case SADDLER -> {
				o.add(sell(Items.SADDLE, 1, 6, 3));
				o.add(sell(Items.LEAD, 2, 1, 12));
				o.add(sell(Items.LEATHER_HORSE_ARMOR, 1, 4, 4));
				o.add(buy(Items.LEATHER, 8, 1, 16));
				o.add(buy(Items.RABBIT_HIDE, 8, 1, 12));
			}
			case POSTMASTER -> {
				o.add(sell(Items.PAPER, 8, 1, 16));
				o.add(sell(Items.MAP, 1, 3, 4));
				o.add(sell(Items.WRITABLE_BOOK, 1, 2, 6));
				o.add(buy(Items.FEATHER, 16, 1, 16));
			}
			case DOCTOR -> {
				o.add(sell(Items.HONEY_BOTTLE, 1, 2, 8));
				o.add(sell(Items.GOLDEN_CARROT, 2, 3, 6));
				o.add(sell(Items.MILK_BUCKET, 1, 2, 6));
				o.add(buy(Items.GLASS_BOTTLE, 8, 1, 16));
				o.add(buy(Items.SPIDER_EYE, 4, 1, 12));
			}
			case LIBRARIAN -> {
				o.add(sell(Items.BOOK, 1, 2, 8));
				o.add(sell(Items.MAP, 1, 4, 4));
				o.add(sell(Items.BOOKSHELF, 1, 6, 4));
				o.add(buy(Items.PAPER, 24, 1, 16));
				o.add(buy(Items.BOOK, 2, 1, 12));
			}
			case MERCHANT -> {
				o.add(sell(Items.SPYGLASS, 1, 6, 2));
				o.add(sell(Items.GLASS, 8, 1, 12));
				o.add(sell(Items.CHEST, 1, 2, 8));
				o.add(buy(Items.WHEAT, 32, 1, 16));
				o.add(buy(Items.LEATHER, 12, 1, 16));
				o.add(buy(Items.IRON_INGOT, 8, 1, 16));
				o.add(buy(Items.HONEYCOMB, 12, 1, 16));
			}
			case GRAVEDIGGER -> {
				o.add(sell(Items.CANDLE, 2, 1, 12));
				o.add(sell(Items.BONE_MEAL, 8, 1, 12));
				o.add(buy(Items.BONE, 16, 1, 16));
				o.add(buy(Items.ROTTEN_FLESH, 24, 1, 16));
			}
			case BATHKEEPER -> {
				o.add(sell(Items.HONEY_BOTTLE, 1, 2, 8)); // медовий напій після пари
				o.add(sell(Items.WHITE_WOOL, 2, 1, 8)); // рушники
				o.add(buy(Items.OAK_LOG, 16, 1, 16)); // дрова на кам'янку
				o.add(buy(Items.BIRCH_LEAVES, 16, 1, 16)); // на віники
			}
			case BASKETMAKER -> {
				o.add(sell(Items.COMPOSTER, 1, 2, 6));
				o.add(sell(Items.SCAFFOLDING, 8, 1, 8));
				o.add(buy(Items.SUGAR_CANE, 24, 1, 16));
			}
			default -> {
			}
		}
	}

	/** Знижка/націнка від репутації (у кількості першої «ціни»). */
	static void applyRep(MerchantOffers offers, int rep) {
		float pct = rep >= 90 ? -0.35F : rep >= 70 ? -0.25F : rep >= 40 ? -0.15F : rep >= 15 ? 0F : rep >= 0 ? 0.1F : rep > -20 ? 0.3F : 0.6F;
		for (MerchantOffer o : offers) {
			o.resetSpecialPriceDiff();
			int base = o.getBaseCostA().getCount();
			int diff = Math.round(base * pct);
			if (diff == 0 && pct != 0)
				diff = pct < 0 && base > 1 ? -1 : pct > 0 ? 1 : 0;
			o.addToSpecialPriceDiff(diff);
		}
	}
}
