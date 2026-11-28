package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.mythologyolenchik.forest.ForestItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Відьомський знак на нитці (blockbench/forest_hanging_gen.py). Здебільшого висить спокійно й ледь гойдається, а раз на
 * півхвилини нитка розкручується: знак обертається на пів чи й цілий оберт, проскакує далі й пружно вертається.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class CharmRenderer implements BlockEntityRenderer<ForestItems.CharmEntity> {
	private static final ResourceLocation[] MODELS = new ResourceLocation[4];
	static {
		for (int i = 0; i < 4; i++)
			MODELS[i] = new ResourceLocation("mythology_olenchik", "block/hanging_charm_" + i);
	}

	public CharmRenderer(BlockEntityRendererProvider.Context context) {}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(ForestItems.charmEntity, CharmRenderer::new);
	}

	@SubscribeEvent
	public static void models(ModelEvent.RegisterAdditional event) {
		for (ResourceLocation m : MODELS)
			event.register(m);
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** Куди нитка розкрутила знак після n-го повороту. */
	private static float target(long n, long seed) {
		return (mix(n * 0x9E3779B97F4A7C15L ^ seed) & 1023) / 1023F * 540F - 270F;
	}

	static float yaw(float t, long seed) {
		int period = 340 + (int) ((seed >>> 8) & 511);
		float u = (t + ((seed >>> 24) & 1023)) / period;
		long n = (long) Math.floor(u);
		float ticks = (u - n) * period, turn = 70 + ((seed >>> 40) & 31);
		float a0 = target(n - 1, seed), a1 = target(n, seed), a;
		if (ticks < turn) {
			float k = ticks / turn;
			// розкручується, проскакує й кілька разів пружно вертається
			a = a0 + (a1 - a0) * (1 - (1 - k) * (float) (Math.exp(-3.5 * k) * Math.cos(9.5 * k)));
		} else
			a = a1;
		return a + (seed & 359) + 3F * (float) Math.sin(t * .06 + (seed & 63));
	}

	@Override
	public void render(ForestItems.CharmEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		if (be.getLevel() == null)
			return;
		var mm = Minecraft.getInstance().getModelManager();
		var state = be.getBlockState();
		int symbol = state.hasProperty(ForestItems.HangingCharmBlock.SYMBOL) ? state.getValue(ForestItems.HangingCharmBlock.SYMBOL) : 0;
		var model = mm.getModel(MODELS[symbol & 3]);
		if (model == mm.getMissingModel())
			return;
		long seed = mix(be.getBlockPos().asLong());
		float t = be.getLevel().getGameTime() + pt;
		pose.pushPose();
		if (state.getValue(ForestItems.HangingCharmBlock.WALL)) {
			// на цвяшку: знак лицем від стіни, нитка коротка, лише трохи гойдається вздовж стіни
			var facing = state.getValue(ForestItems.HangingCharmBlock.FACING);
			pose.translate(.5, .97, .5);
			pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
			pose.translate(0, 0, .33); // ближче до стіни (вона з боку +z у цьому повороті)
			pose.mulPose(Axis.ZP.rotationDegrees(3.5F * (float) Math.sin(t * .05 + (seed & 31))));
			pose.mulPose(Axis.XP.rotationDegrees(-4F));
			pose.translate(-.5, -1, -.5);
			Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buf.getBuffer(RenderType.cutout()), state,
					model, 1F, 1F, 1F, light, overlay, ModelData.EMPTY, RenderType.cutout());
			pose.popPose();
			return;
		}
		pose.translate(.5, 1, .5);
		// легкий протяг гойдає нитку
		pose.mulPose(Axis.XP.rotationDegrees(2.2F * (float) Math.sin(t * .045 + (seed & 31))));
		pose.mulPose(Axis.ZP.rotationDegrees(1.8F * (float) Math.sin(t * .037 + (seed >>> 5 & 31))));
		pose.mulPose(Axis.YP.rotationDegrees(yaw(t, seed)));
		pose.translate(-.5, -1, -.5);
		Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buf.getBuffer(RenderType.cutout()), state,
				model, 1F, 1F, 1F, light, overlay, ModelData.EMPTY, RenderType.cutout());
		pose.popPose();
	}
}
