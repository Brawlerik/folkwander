package net.mcreator.mythologyolenchik.decor;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class InventoryDecorModels {
	private InventoryDecorModels() {
	}

	@SubscribeEvent
	public static void registerProperties(FMLClientSetupEvent event) {
		event.enqueueWork(() -> {
			ItemProperties.register(BigIcons.ITEM, new ResourceLocation("mythology_olenchik", "painting_design"),
					(stack, level, entity, seed) -> (BigIcons.size(stack) * BigIcons.PER + BigIcons.variant(stack) + 1) / 64F);
			ItemProperties.register(DecorPicker.shopSign, new ResourceLocation("mythology_olenchik", "sign_design"),
					(stack, level, entity, seed) -> DecorPicker.design(stack) / 16F);
			ItemProperties.register(DecorPicker.poster, new ResourceLocation("mythology_olenchik", "poster_design"),
					(stack, level, entity, seed) -> (DecorPicker.size(stack) * DecorPicker.count(stack) + DecorPicker.design(stack)) / 64F);
			ItemProperties.register(net.mcreator.mythologyolenchik.settlement.SettlementContent.fairCanvas.asItem(),
					new ResourceLocation("mythology_olenchik", "canvas_color"), (stack, level, entity, seed) -> {
						var tag = stack.getTagElement("BlockStateTag");
						return tag == null ? 0 : net.minecraft.world.item.DyeColor.byName(tag.getString("color"), net.minecraft.world.item.DyeColor.WHITE).getId();
					});
			ItemProperties.register(RugBlocks.RUG_ITEM, new ResourceLocation("mythology_olenchik", "rug_pattern"),
					(stack, level, entity, seed) -> RugBlocks.pattern(stack));
		});
	}
}
