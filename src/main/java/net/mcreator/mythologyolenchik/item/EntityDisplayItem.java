package net.mcreator.mythologyolenchik.item;

import java.util.function.Consumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.Item;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public class EntityDisplayItem extends Item {
	public enum Figure { CART, HANDCART, OX }

	private final Figure figure;

	public EntityDisplayItem(Properties properties, Figure figure) {
		super(properties);
		this.figure = figure;
	}

	public Figure figure() {
		return figure;
	}

	@Override
	public void initializeClient(Consumer<IClientItemExtensions> consumer) {
		consumer.accept(new IClientItemExtensions() {
			@Override
			public BlockEntityWithoutLevelRenderer getCustomRenderer() {
				return net.mcreator.mythologyolenchik.client.renderer.EntityItemRenderer.get();
			}
		});
	}
}
