package net.mcreator.mythologyolenchik.client.renderer;

import net.mcreator.mythologyolenchik.client.model.GateGuardianModel;
import net.mcreator.mythologyolenchik.settlement.DeepGate;
import net.mcreator.mythologyolenchik.settlement.GateGuardian;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GateGuardianRenderer extends MobRenderer<GateGuardian, GateGuardianModel> {
	private static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "gate_guardian"), "main");
	private static final ResourceLocation TEXTURE = new ResourceLocation("mythology_olenchik", "textures/entities/gate_guardian.png");

	GateGuardianRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GateGuardianModel(ctx.bakeLayer(LAYER)), .76F);
	}
	@SubscribeEvent public static void layer(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(LAYER, GateGuardianModel::layer);
	}
	@SubscribeEvent public static void renderer(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(DeepGate.guardian, GateGuardianRenderer::new);
	}
	@Override public ResourceLocation getTextureLocation(GateGuardian entity) { return TEXTURE; }
	@Override protected float getFlipDegrees(GateGuardian entity) { return 0; }
}

