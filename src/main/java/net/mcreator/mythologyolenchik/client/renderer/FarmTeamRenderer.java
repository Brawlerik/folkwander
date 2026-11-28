package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;

import net.mcreator.mythologyolenchik.client.model.FarmWagonModel;
import net.mcreator.mythologyolenchik.client.model.OxModel;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.FarmTeamEntity;

/** Пара волів у ярмі (та сама модель і масштаб, що й у вільного вола) з плугом або гарбою позаду. */
public class FarmTeamRenderer extends EntityRenderer<FarmTeamEntity> {
	private static final ResourceLocation WAGON = new ResourceLocation("mythology_olenchik:textures/entities/farm_wagon.png");
	private static final float OX_SCALE = 1.3F;
	private final OxModel<FarmTeamEntity> ox;
	private final FarmWagonModel wagon;
	private final net.minecraft.client.model.HorseModel<net.minecraft.world.entity.animal.horse.AbstractHorse> horse;
	/** Кінь-«манекен» лише для пози моделі (голова, хвіст, ноги) — у світ не додається. */
	private net.minecraft.world.entity.animal.horse.Horse dummy;

	public FarmTeamRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		ox = new OxModel<FarmTeamEntity>(ctx.bakeLayer(OxModel.LAYER_LOCATION)).harnessed(true);
		wagon = new FarmWagonModel(ctx.bakeLayer(FarmWagonModel.LAYER_LOCATION));
		horse = new net.minecraft.client.model.HorseModel<>(ctx.bakeLayer(net.minecraft.client.model.geom.ModelLayers.HORSE));
		shadowRadius = 1.3F;
	}

	@Override
	public ResourceLocation getTextureLocation(FarmTeamEntity e) {
		return SettlementRenderers.oxTexture(e.coat(0));
	}

	@Override
	public void render(FarmTeamEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
		pose.pushPose();
		float body = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
		pose.mulPose(Axis.YP.rotationDegrees(180F - body));
		float ls = e.walkAnimation.position(pt), la = Math.min(1F, e.walkAnimation.speed(pt));
		float age = e.tickCount + pt;
		// кінь у хомуті (ТЗ V.7) — замість пари волів
		if (e.horse() >= 0) {
			if (dummy == null || dummy.level() != e.level())
				dummy = new net.minecraft.world.entity.animal.horse.Horse(net.minecraft.world.entity.EntityType.HORSE, e.level());
			dummy.tickCount = e.tickCount;
			pose.pushPose();
			pose.scale(-1, -1, 1);
			pose.scale(1.1F, 1.1F, 1.1F);
			pose.translate(0, -1.501F, 0);
			horse.prepareMobModel(dummy, ls, la, pt);
			horse.setupAnim(dummy, ls, la, age, 0, e.strain(pt) * 8F);
			var v = net.minecraft.world.entity.animal.horse.Variant.byId(e.horse());
			ResourceLocation tex = new ResourceLocation("textures/entity/horse/horse_" + v.getSerializedName() + ".png");
			horse.renderToBuffer(pose, buf.getBuffer(RenderType.entityCutoutNoCull(tex)), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
			// хомут на шиї: шкіряний валик (темне дерево) з дугою
			pose.popPose();
			pose.pushPose();
			pose.translate(-0.28F, 0.95F, -0.62F);
			pose.mulPose(Axis.XP.rotationDegrees(-25F));
			pose.scale(0.56F, 0.42F, 0.12F);
			Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.DARK_OAK_PLANKS.defaultBlockState(), pose, buf, light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		// воли: тут -z — уперед
		for (int k = 0; k < (e.horse() >= 0 ? 0 : 2); k++) {
			pose.pushPose();
			pose.translate(k == 0 ? -FarmTeamEntity.OX_SIDE : FarmTeamEntity.OX_SIDE, 0, 0);
			pose.scale(-1, -1, 1);
			pose.scale(OX_SCALE, OX_SCALE, OX_SCALE);
			pose.translate(0, -1.501F, 0);
			ox.setupAnim(e, ls + k * 1.7F, la, age + k * 40, 0, 0);
			ox.renderToBuffer(pose, buf.getBuffer(RenderType.entityCutoutNoCull(SettlementRenderers.oxTexture(e.coat(k)))), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
			pose.popPose();
		}
		boolean plough = e.mode() == FarmTeamEntity.PLOUGH;
		float roll = Mth.lerp(pt, e.rollO, e.roll);
		// дишло (плуга) чи гарба з дишлом
		pose.pushPose();
		pose.translate(0, 0, plough ? 1.28F : FarmTeamEntity.WAGON_BACK);
		pose.scale(-1, -1, 1);
		pose.scale(OX_SCALE, OX_SCALE, OX_SCALE);
		pose.translate(0, -1.501F, 0);
		wagon.setup(plough ? FarmWagonModel.PLOUGH : FarmWagonModel.OX_WAGON, roll);
		wagon.render(pose, buf.getBuffer(RenderType.entityCutoutNoCull(WAGON)), light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
		var blocks = Minecraft.getInstance().getBlockRenderer();
		if (plough) {
			// сам плуг: гряділь уперед, чепіги позаду; трохи хитається на грудках, коли оре
			pose.pushPose();
			float s = e.strain(pt);
			pose.translate(0, 0, 1.78F);
			pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.9F) * 1.6F * s));
			pose.mulPose(Axis.XP.rotationDegrees(-4F * s));
			pose.translate(-0.5F, -0.12F * s, -0.5F);
			blocks.renderSingleBlock(DecorBlocks.PLUG.defaultBlockState(), pose, buf, light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		} else {
			// снопи на гарбі: два ряди по три, далі — другий шар
			int n = e.load();
			for (int i = 0; i < n; i++) {
				int layer = i / 6, j = i % 6;
				pose.pushPose();
				pose.translate((j % 2 == 0 ? -0.24F : 0.24F) - 0.22F, 0.83F + layer * 0.4F, FarmTeamEntity.WAGON_BACK - 0.62F + (j / 2) * 0.42F - 0.22F);
				pose.translate(0.22F, 0, 0.22F);
				pose.mulPose(Axis.YP.rotationDegrees((i * 37) % 20 - 10));
				pose.translate(-0.22F, 0, -0.22F);
				pose.scale(0.44F, 0.4F, 0.44F);
				blocks.renderSingleBlock(Blocks.HAY_BLOCK.defaultBlockState(), pose, buf, light, OverlayTexture.NO_OVERLAY);
				pose.popPose();
			}
		}
		pose.popPose();
		super.render(e, yaw, pt, pose, buf, light);
	}
}
