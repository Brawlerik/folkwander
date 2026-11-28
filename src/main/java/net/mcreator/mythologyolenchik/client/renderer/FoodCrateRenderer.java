package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.mcreator.mythologyolenchik.decor.CityDecorBlocks;
import net.mcreator.mythologyolenchik.decor.FoodCrateBlock;
import net.mcreator.mythologyolenchik.decor.FoodCrateBlockEntity;

/**
 * Вміст ящика для харчів — справжніми моделями предметів, кожне гніздо у своїй клітинці 3×3 на дні ящика. Кілька штук
 * лежать купкою (1, 2 чи 3 шари з розворотом), блоки (гарбуз, кавун) — кубиками.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class FoodCrateRenderer implements BlockEntityRenderer<FoodCrateBlockEntity> {
	/** Висота фальшивого дна ящика (там лежить крам), у блоках. */
	private static final float FLOOR = 6F / 16F;

	public FoodCrateRenderer(BlockEntityRendererProvider.Context ctx) {
	}

	@SubscribeEvent
	public static void register(EntityRenderersEvent.RegisterRenderers e) {
		e.registerBlockEntityRenderer(CityDecorBlocks.FOOD_CRATE_ENTITY, FoodCrateRenderer::new);
	}

	@Override
	public void render(FoodCrateBlockEntity crate, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		float yaw = crate.getBlockState().hasProperty(FoodCrateBlock.FACING) ? -crate.getBlockState().getValue(FoodCrateBlock.FACING).toYRot() : 0;
		long seed0 = crate.getBlockPos().asLong();
		pose.pushPose();
		pose.translate(0.5, 0, 0.5);
		pose.mulPose(Axis.YP.rotationDegrees(yaw));
		for (int i = 0; i < 9; i++) {
			ItemStack s = crate.shown(i);
			if (s.isEmpty())
				continue;
			int col = i % 3, row = i / 3;
			boolean block = s.getItem() instanceof BlockItem;
			int copies = !s.isStackable() ? 1 : s.getCount() >= 32 ? 3 : s.getCount() >= 8 ? 2 : 1;
			pose.pushPose();
			// клітинки по 4 px на дні 12×12 px
			pose.translate((col - 1) * 4F / 16F, FLOOR, (row - 1) * 4F / 16F);
			for (int c = 0; c < copies; c++) {
				int seed = (int) (seed0 * 31 + i * 37 + c * 19);
				pose.pushPose();
				pose.mulPose(Axis.YP.rotationDegrees(Math.floorMod(seed * 53, 360)));
				if (block) {
					pose.translate(0, 0.07F + c * 0.12F, 0);
					pose.scale(0.24F, 0.24F, 0.24F);
				} else {
					// лежить на дні, трохи навскіс, верхні шари зсунуті — купка, а не стовпчик
					pose.translate((Math.floorMod(seed, 5) - 2) * 0.006F * c, 0.012F + c * 0.045F, (Math.floorMod(seed / 5, 5) - 2) * 0.006F * c);
					pose.mulPose(Axis.XP.rotationDegrees(90 - (Math.floorMod(seed / 7, 3) - 1) * 14));
					pose.scale(0.36F, 0.36F, 0.36F);
				}
				Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, overlay, pose, buffers, crate.getLevel(), seed);
				pose.popPose();
			}
			pose.popPose();
		}
		pose.popPose();
	}
}
