package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClayOvenBlock extends FurnaceBlock {
	private static BlockEntityType<Oven> ovenType;

	ClayOvenBlock(Properties properties) {
		super(properties);
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.BLOCK_ENTITY_TYPE, registry -> registry.register(new ResourceLocation("mythology_olenchik", "pich_chelo"),
				ovenType = BlockEntityType.Builder.of(Oven::new, DecorBlocks.PICH_CHELO).build(null)));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Oven(pos, state);
	}

	@Override
	protected void openContainer(Level level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
		if (level.getBlockEntity(pos) instanceof Oven oven)
			player.openMenu(oven);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createFurnaceTicker(level, type, ovenType);
	}

	public static final class Oven extends AbstractFurnaceBlockEntity {
		private Oven(BlockPos pos, BlockState state) {
			super(ovenType, pos, state, RecipeType.SMELTING);
		}

		@Override
		protected Component getDefaultName() {
			return Component.translatable("block.mythology_olenchik.pich_chelo");
		}

		@Override
		protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
			return new FurnaceMenu(id, inventory, this, dataAccess);
		}
	}
}
