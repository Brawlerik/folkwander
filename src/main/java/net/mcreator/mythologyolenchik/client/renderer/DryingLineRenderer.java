package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.mythologyolenchik.decor.DecorBlock;
import net.mcreator.mythologyolenchik.decor.DryingLine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Речі на мотузці для сушіння: та сама модель, що й у руці (тараня на мотузці — це предмет «Тараня»), підвішена під
 * мотузкою й злегка розгойдана вітром. Білизна — велика й пласка, риба — хвостом догори, трави — пучком донизу.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class DryingLineRenderer implements BlockEntityRenderer<DryingLine> {
	public DryingLineRenderer(BlockEntityRendererProvider.Context context) {}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(DryingLine.TYPE, DryingLineRenderer::new);
	}

	@Override
	public void render(DryingLine line, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		if (line.getLevel() == null)
			return;
		Direction facing = line.getBlockState().getValue(DecorBlock.FACING);
		float t = line.getLevel().getGameTime() + pt;
		long seed = line.getBlockPos().asLong();
		var ir = Minecraft.getInstance().getItemRenderer();
		for (int i = 0; i < DryingLine.SLOTS; i++) {
			ItemStack s = line.item(i);
			if (s.isEmpty())
				continue;
			boolean cloth = s.is(Items.LEATHER_CHESTPLATE) || s.getItem() instanceof net.minecraft.world.item.BlockItem && !s.is(Items.FERN)
					|| s.is(net.mcreator.mythologyolenchik.decor.YardItems.shirt);
			boolean fish = s.is(Items.COD) || s.is(Items.SALMON) || s.getItem().builtInRegistryHolder().key().location().getPath().equals("taranya");
			pose.pushPose();
			pose.translate(.5, 13.6 / 16, .5);
			pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
			// гачок уздовж мотузки: лівий і правий
			pose.translate(i == 0 ? -.25 : .25, 0, 0);
			// вітер: повільне розгойдування навколо мотузки, у кожного гачка своє
			float swing = (float) Math.sin(t * .05 + i * 1.7 + (seed & 31)) * (cloth ? 4.5F : 7F);
			pose.mulPose(Axis.XP.rotationDegrees(swing));
			float scale = cloth ? .62F : .5F;
			pose.translate(0, -scale * .5 - .02, 0);
			if (fish)
				pose.mulPose(Axis.ZP.rotationDegrees(-90)); // висить за хвіст
			else if (!cloth)
				pose.mulPose(Axis.ZP.rotationDegrees(180)); // пучок квітом донизу
			pose.scale(scale, scale, scale);
			ir.renderStatic(s, ItemDisplayContext.FIXED, light, overlay, pose, buf, line.getLevel(), (int) seed + i);
			pose.popPose();
		}
	}
}
