package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.mythologyolenchik.decor.DecorBlock;
import net.mcreator.mythologyolenchik.decor.Spin;
import net.mcreator.mythologyolenchik.decor.WorkBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Колесо прядки: рівне обертання, поки прядуть, із легким розгоном від початку. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpinRenderer implements BlockEntityRenderer<Spin> {
	static final ResourceLocation WHEEL = new ResourceLocation("mythology_olenchik", "block/pryadka_wheel");

	@SubscribeEvent
	public static void models(ModelEvent.RegisterAdditional event) {
		event.register(WHEEL);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(Spin.TYPE, c -> new SpinRenderer());
	}

	@Override
	public void render(Spin be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		var st = be.getBlockState();
		if (be.getLevel() == null || st.getValue(WorkBlock.STAGE) < 2)
			return;
		var mm = Minecraft.getInstance().getModelManager();
		var wheel = mm.getModel(WHEEL);
		if (wheel == mm.getMissingModel())
			return;
		float t = be.getLevel().getGameTime() + pt;
		pose.pushPose();
		pose.translate(.5, 0, .5);
		pose.mulPose(Axis.YP.rotationDegrees(180 - st.getValue(DecorBlock.FACING).toYRot()));
		pose.translate(-.5, 0, -.5);
		// вісь колеса: x 7, y 8.5 (пікселі моделі), обертання навколо осі z
		pose.translate(7 / 16.0, 8.5 / 16.0, 0);
		pose.mulPose(Axis.ZP.rotationDegrees(-t * 9F));
		pose.translate(-7 / 16.0, -8.5 / 16.0, 0);
		Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buf.getBuffer(RenderType.cutout()), st, wheel, 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.cutout());
		pose.popPose();
	}
}
