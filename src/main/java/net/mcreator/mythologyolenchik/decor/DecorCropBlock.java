package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/** Городня культура: кукурудза, соняшник, мак, тютюн, виноград, хміль. Плід — він же насіння. */
public class DecorCropBlock extends CropBlock {
	private final Supplier<Item> seed;

	public DecorCropBlock(BlockBehaviour.Properties props, Supplier<Item> seed) {
		super(props);
		this.seed = seed;
	}

	@Override
	protected ItemLike getBaseSeedId() {
		return seed.get();
	}
}
