
package net.mcreator.mythologyolenchik.item;

import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

import net.mcreator.mythologyolenchik.client.gui.DomovykNotesScreen;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.LootTableLoadEvent;

import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;

import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;

import java.util.Set;
import java.util.List;

/**
 * Записи знахарки — сувій з описом обряду виклику Домовика.
 * Випадає з відьом (якщо їх убив гравець) і зрідка трапляється у скринях сільських хат.
 * Після прочитання гравець "знає замовляння" і отримує рецепт пригощення в книзі рецептів.
 */
public class DomovykNotesItem extends Item {
	public static final String KNOWS_RITUAL_TAG = "mythology_olenchik_knows_domovyk";
	public static final ResourceLocation OFFERING_RECIPE = new ResourceLocation("mythology_olenchik", "ritual_offering");

	public DomovykNotesItem() {
		super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	}

	/** Чи читав гравець записи (зберігається навіть після смерті). */
	public static boolean knowsRitual(Player player) {
		return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(KNOWS_RITUAL_TAG);
	}

	public static void learnRitual(Player player) {
		CompoundTag data = player.getPersistentData();
		CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
		persisted.putBoolean(KNOWS_RITUAL_TAG, true);
		data.put(Player.PERSISTED_NBT_TAG, persisted);
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.awardRecipesByKey(new ResourceLocation[]{OFFERING_RECIPE});
			net.mcreator.mythologyolenchik.quest.Quests.complete(player, net.mcreator.mythologyolenchik.quest.Quest.TROUBLES);
			net.mcreator.mythologyolenchik.quest.Quests.complete(player, net.mcreator.mythologyolenchik.quest.Quest.WITCH);
			if (!net.mcreator.mythologyolenchik.entity.DomovykEntity.hadDomovyk(player))
				net.mcreator.mythologyolenchik.quest.Quests.start(player, net.mcreator.mythologyolenchik.quest.Quest.SHOW);
		}
	}

	public static ResourceLocation recipe(ItemStack stack) {
		String id = stack.getOrCreateTag().getString("Recipe");
		return id.isEmpty() || !ResourceLocation.isValidPath(id) ? OFFERING_RECIPE : new ResourceLocation("mythology_olenchik", id);
	}

	@Override
	public void appendHoverText(ItemStack itemstack, Level world, List<Component> list, TooltipFlag flag) {
		super.appendHoverText(itemstack, world, list, flag);
		if (itemstack.getOrCreateTag().getBoolean("LevelScroll")) {
			list.add(Component.literal("§6Сувій рецепта — нагорода за рівень мандрівника"));
			if (world != null)
				world.getRecipeManager().byKey(recipe(itemstack)).ifPresent(r -> list.add(Component.literal("§e").append(r.getResultItem(world.registryAccess()).getHoverName())));
		} else
			list.add(Component.literal("§7Пожовклий сувій, списаний дрібним почерком."));
		list.add(Component.literal("§8ПКМ — прочитати"));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
		ResourceLocation recipe = recipe(stack);
		if (!world.isClientSide() && !recipe.equals(OFFERING_RECIPE)) {
			if (player instanceof ServerPlayer server && !server.getRecipeBook().contains(recipe)) {
				server.awardRecipesByKey(new ResourceLocation[]{recipe});
				world.getRecipeManager().byKey(recipe).ifPresent(r -> player.sendSystemMessage(Component.literal("§a[Ви запам'ятали рецепт: ")
						.append(r.getResultItem(world.registryAccess()).getHoverName()).append("]")));
			}
		} else if (!world.isClientSide()) {
			boolean first = !knowsRitual(player);
			learnRitual(player);
			if (first)
				player.sendSystemMessage(Component.literal("§a[Ви запам'ятали обряд. Новий рецепт: Пригощення для Домовика]"));
		}
		else
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DomovykNotesScreen.open(recipe)); // розгортаємо сувій
		return InteractionResultHolder.sidedSuccess(stack, world.isClientSide());
	}

	@Mod.EventBusSubscriber
	public static class LootEvents {
		private static final Set<ResourceLocation> VILLAGE_HOUSES = Set.of(new ResourceLocation("chests/village/village_plains_house"),
				new ResourceLocation("chests/village/village_taiga_house"), new ResourceLocation("chests/village/village_snowy_house"),
				new ResourceLocation("chests/village/village_savanna_house"), new ResourceLocation("chests/village/village_desert_house"));

		/** Відьма, вбита гравцем: 35% шанс (+10% за кожен рівень Видобутку/Looting). */
		@SubscribeEvent
		public static void onLivingDrops(LivingDropsEvent event) {
			if (!(event.getEntity() instanceof Witch witch) || !(event.getSource().getEntity() instanceof Player))
				return;
			float chance = 0.35f + 0.1f * event.getLootingLevel();
			if (witch.getRandom().nextFloat() < chance) {
				ItemEntity drop = new ItemEntity(witch.level(), witch.getX(), witch.getY() + 0.5, witch.getZ(), new ItemStack(MythologyOlenchikModItems.DOMOVYK_NOTES.get()));
				drop.setDefaultPickUpDelay();
				event.getDrops().add(drop);
			}
		}

		/** У сільських хатах — 12% шанс знайти записи у скрині. */
		@SubscribeEvent
		public static void onLootTableLoad(LootTableLoadEvent event) {
			if (VILLAGE_HOUSES.contains(event.getName())) {
				event.getTable().addPool(LootPool.lootPool().name("mythology_olenchik_domovyk_notes").setRolls(ConstantValue.exactly(1))
						.add(LootItem.lootTableItem(MythologyOlenchikModItems.DOMOVYK_NOTES.get())).when(LootItemRandomChanceCondition.randomChance(0.12f)).build());
			}
		}
	}
}
