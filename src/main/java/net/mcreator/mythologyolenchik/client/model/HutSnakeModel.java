package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.EntityModel;

import net.mcreator.mythologyolenchik.hut.HutSnakeEntity;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Хатній вуж: голова з язичком, «комірець» із жовтими плямами, вісім сегментів тіла, що звужуються до хвоста.
 * Кожен кадр тіло укладається вздовж хвилі x = A·sin(k·s − φ): хвиля біжить від голови до хвоста, тож вуж справді
 * повзе, а не ковзає; стоїть — ледь погойдується й підводить голову, роздивляючись гостя. Текстура 2× (64×64 на 32×32).
 */
public class HutSnakeModel extends EntityModel<HutSnakeEntity> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "hut_snake"), "main");
	static final int SEGS = 8;
	static final float SEG = 2.5F, NECK = 1.0F;

	private final ModelPart root, head, tongue, neck;
	private final ModelPart[] segs = new ModelPart[SEGS];

	public HutSnakeModel(ModelPart root) {
		this.root = root;
		head = root.getChild("head");
		tongue = head.getChild("tongue");
		neck = root.getChild("neck");
		for (int i = 0; i < SEGS; i++)
			segs[i] = root.getChild("seg" + i);
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition r = mesh.getRoot();
		PartDefinition head = r.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -2.0F, -4.0F, 3, 2, 4), PartPose.offset(0, 24, 0));
		head.addOrReplaceChild("tongue", CubeListBuilder.create().texOffs(14, 0).addBox(-0.5F, 0, -2.0F, 1, 0, 2), PartPose.offset(0, -0.7F, -4.0F));
		r.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(16, 6).addBox(-1.6F, -2.1F, 0, 3.2F, 2.1F, 1), PartPose.offset(0, 24, 0));
		for (int i = 0; i < SEGS; i++) {
			float w = i < 5 ? 2.0F : i == 5 ? 1.8F : i == 6 ? 1.4F : 1.0F;
			float h = i < 5 ? 1.8F : i == 5 ? 1.6F : i == 6 ? 1.3F : 0.9F;
			int v = i < 5 ? 12 : 18 + (i - 5) * 5;
			r.addOrReplaceChild("seg" + i, CubeListBuilder.create().texOffs(0, v).addBox(-w / 2, -h, 0, w, h, SEG + 0.3F), PartPose.offset(0, 24, 0));
		}
		return LayerDefinition.create(mesh, 32, 32);
	}

	/** Бічний зсув хребта на відстані s пікселів від голови. */
	private static float spine(float s, float phase, float amp) {
		float grow = 0.35F + 0.65F * Math.min(1F, s / 8F); // голова гойдається менше за тіло
		return amp * grow * Mth.sin(0.42F * s - phase);
	}

	@Override
	public void setupAnim(HutSnakeEntity e, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
		float pt = age - e.tickCount;
		float bask = e.blend(HutSnakeEntity.BASK, pt), hiss = e.blend(HutSnakeEntity.HISS, pt), lunge = e.blend(HutSnakeEntity.LUNGE, pt);
		float swallow = e.blend(HutSnakeEntity.SWALLOW, pt), feign = e.blend(HutSnakeEntity.FEIGN, pt), dive = e.blend(HutSnakeEntity.DIVE, pt);
		float swim = e.isInWater() ? 1 : 0;
		float move = Math.min(1F, limbSwingAmount * 1.6F);
		// у воді хвиля біжить завжди — вуж гребе всім тілом, навіть стоячи на місці
		move = Math.max(move, swim * .6F);
		float frozen = Math.min(1, bask + hiss + feign); // нерухомі пози: хвиля не біжить
		float phase = (limbSwing * 2.4F + age * (0.06F + swim * .18F)) * (1 - frozen) + e.getId() * 1.7F * frozen;
		// гріється — тіло лягає ширшими петлями, щоб більше сонця; шипить — стягується в тугу «пружину»
		float amp = (0.5F + move * 1.5F) * (1 - frozen) + bask * 2.4F + hiss * 2.1F + feign * 1.3F;
		float x0 = spine(0, phase, amp), x1 = spine(1.5F, phase, amp);
		head.x = x0;
		head.z = -lunge * 3.2F; // випад уперед
		head.yRot = (float) Math.atan2(x1 - x0, 1.5F) + netHeadYaw * Mth.DEG_TO_RAD * 0.5F * (1 - move) * (1 - feign);
		// стоїть — підводить голову; гріється — кладе на землю; шипить — високо, «знаком S»; пливе — над водою
		float idleLift = (1 - move) * (0.5F + 0.5F * Mth.sin(age * 0.05F)) * (1 - bask) * (1 - feign);
		float lift = idleLift * 1.2F + hiss * 3.6F + lunge * 2.2F + swim * (1 - dive) * 1.0F;
		head.y = 24 - lift;
		head.xRot = -idleLift * 0.35F + hiss * .15F + lunge * .25F + dive * .45F + headPitch * Mth.DEG_TO_RAD * 0.3F * (1 - move) * (1 - feign);
		head.zRot = feign * .5F;
		// язичок: мигне раз на дві секунди; шипить — часто; ковтає — ні; удає мертвого — висолоплений і нерухомий
		float flick = (age + e.getId() * 13) % (hiss > .5F ? 12F : 40F);
		tongue.visible = feign > .5F || swallow < .3F && flick < 7;
		tongue.xRot = feign > .5F ? .7F : Mth.sin(age * 2.6F) * 0.35F;
		tongue.z = -4.0F + (flick < 3.5F ? -0.3F * flick / 3.5F : 0);
		// ковтання: здобич (ґуля) повільно сповзає від голови до хвоста
		float swallowPos = swallow > 0 ? ((e.tickCount + pt) % 120) / 120F * (SEGS + 1) - 1 : -9;
		head.xScale = head.yScale = 1 + swallow * Math.max(0, .35F - Math.abs(swallowPos + 1) * .3F);
		neck.x = spine(0.5F, phase, amp);
		neck.z = 0;
		neck.y = 24 - lift * 0.55F;
		neck.xRot = -lift * .12F;
		neck.yRot = (float) Math.atan2(spine(1F, phase, amp) - x0, 1F);
		float s = NECK;
		for (int i = 0; i < SEGS; i++) {
			ModelPart p = segs[i];
			float a = spine(s, phase, amp), b = spine(s + SEG, phase, amp);
			p.x = a;
			p.z = s;
			// передні сегменти тягнуться вгору за піднятою головою
			float rise = i == 0 ? lift * .3F : i == 1 ? lift * .08F : 0;
			p.y = 24 - rise;
			p.xRot = i == 0 ? -lift * .1F : 0;
			p.yRot = (float) Math.atan2(b - a, SEG);
			// гріється — повільне дихання; ковтає — ґуля
			float bulge = swallow * Math.max(0, 1 - Math.abs(i - swallowPos) * .8F) * .55F;
			float breath = bask * Mth.sin(age * .08F) * .04F;
			p.xScale = 1 + bulge + breath;
			p.yScale = 1 + bulge * .8F + breath;
			s += SEG * Mth.cos(p.yRot) * 0.98F; // наступний сегмент — там, де закінчився цей
		}
	}

	@Override
	public void renderToBuffer(PoseStack pose, VertexConsumer buf, int light, int overlay, float r, float g, float b, float a) {
		root.render(pose, buf, light, overlay, r, g, b, a);
	}
}
