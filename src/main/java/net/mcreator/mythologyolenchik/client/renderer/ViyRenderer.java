package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.mythologyolenchik.client.model.ViyModel;
import net.mcreator.mythologyolenchik.settlement.SettlementContent;
import net.mcreator.mythologyolenchik.settlement.ViyActorEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ViyRenderer extends EntityRenderer<ViyActorEntity> {
	private static final ResourceLocation BOSS = texture("viy");
	private static final ResourceLocation EYES = texture("viy_eyes");
	private static final ResourceLocation[] SERVANT = {texture("viy_servant_snuffer"), texture("viy_servant_scraper"), texture("viy_servant_turner"),
			texture("viy_servant_bearer")};
	private static final ResourceLocation PANNOCHKA = texture("viy_pannochka");
	private final ViyModel boss, servant, pannochka;

	public ViyRenderer(EntityRendererProvider.Context context) {
		super(context);
		boss = new ViyModel(context.bakeLayer(ViyModel.BOSS));
		servant = new ViyModel(context.bakeLayer(ViyModel.SERVANT));
		pannochka = new ViyModel(context.bakeLayer(ViyModel.PANNOCHKA));
		shadowRadius = .54F;
	}

	@SubscribeEvent
	public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(ViyModel.BOSS, ViyModel::bossMesh);
		event.registerLayerDefinition(ViyModel.SERVANT, ViyModel::servantMesh);
		event.registerLayerDefinition(ViyModel.PANNOCHKA, ViyModel::pannochkaMesh);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(SettlementContent.viyActor, ViyRenderer::new);
	}

	private static ResourceLocation texture(String name) {
		return new ResourceLocation("mythology_olenchik", "textures/entities/" + name + ".png");
	}

	@Override
	public ResourceLocation getTextureLocation(ViyActorEntity actor) {
		return switch (actor.role()) {
			case ViyActorEntity.SERVANT -> SERVANT[Math.floorMod(actor.kind(), SERVANT.length)];
			case ViyActorEntity.PANNOCHKA -> PANNOCHKA;
			default -> BOSS;
		};
	}

	@Override
	public void render(ViyActorEntity actor, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		ViyModel model = switch (actor.role()) {
			case ViyActorEntity.SERVANT -> servant;
			case ViyActorEntity.PANNOCHKA -> pannochka;
			default -> boss;
		};
		boolean ghost = actor.role() == ViyActorEntity.PANNOCHKA;
		model.kind(actor.kind());
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, actor.yRotO, actor.getYRot())));
		pose.scale(-1, -1, 1);
		pose.translate(0, -1.5, 0);
		model.setupAnim(actor, 0, 0, actor.tickCount + partial, 0, 0);
		ResourceLocation texture = getTextureLocation(actor);
		RenderType layer = ghost ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture);
		int localLight = LightTexture.pack(Math.max(LightTexture.block(light), ghost ? 8 : 4), LightTexture.sky(light));
		model.renderToBuffer(pose, buffers.getBuffer(layer), localLight, OverlayTexture.NO_OVERLAY, 1, 1, 1, ghost ? .83F : 1);
		if (actor.role() == ViyActorEntity.VIY)
			model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
		pose.popPose();
		super.render(actor, yaw, partial, pose, buffers, light);
	}
}
