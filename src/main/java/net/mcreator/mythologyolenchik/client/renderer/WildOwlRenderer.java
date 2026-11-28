package net.mcreator.mythologyolenchik.client.renderer;

import net.mcreator.mythologyolenchik.forest.WildOwlEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Дика сова: доросла (сіра неясить або вухата сова) і пухнасте совеня (owl_gen.py). Пози — сон із заплющеними
 * повіками, чищення пір'я, потягування крилом і лапою, ухання з піднятим хвостом, планування, пірнання з
 * виставленими вперед лапами, «накривання» здобичі крилами, їжа, годування, погроза розкритими крилами, жебрання.
 */
final class WildOwlRenderer extends MobRenderer<WildOwlEntity, WildOwlRenderer.Model> {
	static final ModelLayerLocation OWL = new ModelLayerLocation(id("wild_owl"), "main");
	static final ModelLayerLocation OWLET = new ModelLayerLocation(id("wild_owlet"), "main");
	private static final ResourceLocation TAWNY = id("textures/entities/owl_tawny.png"), EARED = id("textures/entities/owl_eared.png"),
			CHICK = id("textures/entities/owlet.png");
	private final Model adult, chick;

	WildOwlRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(OWL)), .3F);
		adult = model;
		chick = new Model(context.bakeLayer(OWLET));
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation("mythology_olenchik", path);
	}

	static net.minecraft.client.model.geom.builders.LayerDefinition layer() {
		return OwlGeo.owl();
	}

	static net.minecraft.client.model.geom.builders.LayerDefinition owletLayer() {
		return OwlGeo.owlet();
	}

	@Override
	public void render(WildOwlEntity owl, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		model = owl.owlet() ? chick : adult;
		shadowRadius = owl.owlet() ? .18F : .3F;
		super.render(owl, yaw, pt, pose, buffers, light);
	}

	@Override
	protected void scale(WildOwlEntity owl, PoseStack pose, float pt) {
		float s = owl.owlet() ? .75F : .72F;
		pose.scale(s, s, s);
	}

	@Override
	public ResourceLocation getTextureLocation(WildOwlEntity owl) {
		return owl.owlet() ? CHICK : owl.eared() ? EARED : TAWNY;
	}

	static final class Model extends HierarchicalModel<WildOwlEntity> {
		private final ModelPart root, body, belly, head, lidL, lidR, tufts, wingL, tipL, wingR, tipR, tail, legL, footL, legR, footR, prey;

		Model(ModelPart root) {
			this.root = root;
			body = root.getChild("body");
			belly = body.getChild("belly");
			head = body.getChild("head");
			lidL = head.getChild("lid_l");
			lidR = head.getChild("lid_r");
			tufts = head.getChild("tufts");
			wingL = body.getChild("wing_l");
			tipL = wingL.getChild("tip_l");
			wingR = body.getChild("wing_r");
			tipR = wingR.getChild("tip_r");
			tail = body.getChild("tail");
			legL = root.getChild("leg_l");
			footL = legL.getChild("foot_l");
			legR = root.getChild("leg_r");
			footR = legR.getChild("foot_r");
			prey = root.getChild("prey");
		}

		@Override
		public ModelPart root() {
			return root;
		}

		@Override
		public void setupAnim(WildOwlEntity owl, float swing, float step, float age, float yaw, float pitch) {
			root.getAllParts().forEach(ModelPart::resetPose);
			float pt = age - owl.tickCount;
			float sleep = owl.blend(WildOwlEntity.SLEEP, pt), preen = owl.blend(WildOwlEntity.PREEN, pt), stretch = owl.blend(WildOwlEntity.STRETCH, pt);
			float hoot = owl.blend(WildOwlEntity.HOOT, pt), fly = owl.blend(WildOwlEntity.FLY, pt), dive = owl.blend(WildOwlEntity.DIVE, pt);
			float grab = owl.blend(WildOwlEntity.GRAB, pt), eat = owl.blend(WildOwlEntity.EAT, pt), feed = owl.blend(WildOwlEntity.FEED, pt);
			float beg = owl.blend(WildOwlEntity.BEG, pt), alarm = owl.blend(WildOwlEntity.ALARM, pt), hop = owl.blend(WildOwlEntity.HOP, pt);
			float air = Math.min(1, fly + dive);
			float awake = Math.max(0, 1 - sleep - preen - stretch - hoot - air - grab - eat - feed - alarm);

			// голова: сова повертає її до 135° без тіла; у польоті дивиться вперед
			float hy = Mth.clamp(yaw, -135, 135) * Mth.DEG_TO_RAD;
			head.yRot = hy * (1 - air);
			head.xRot += pitch * Mth.DEG_TO_RAD * .6F * (1 - air);
			// кивки «для оцінки відстані» серед спокійного сидіння
			if (((int) (age / 50) + owl.getId()) % 6 == 0) {
				head.y += Mth.sin(age * .9F) * .45F * awake;
				head.z -= Mth.cos(age * .9F) * .3F * awake;
			}
			boolean blink = ((int) age + owl.getId() * 7) % 110 < 3 && air < .5F;
			lidL.visible = lidR.visible = sleep > .5F || blink;
			tufts.visible = owl.eared() && !owl.owlet();
			prey.visible = owl.carrying();

			// сон: голова втягнута, пір'я розпушене
			head.y += .9F * sleep;
			head.xRot += .2F * sleep;
			float fluff = 1 + .06F * sleep + .14F * alarm;
			body.xScale = body.zScale = fluff;

			// чищення пір'я: голова заходить під крило, дрібні тремтливі рухи дзьоба
			float side = ((int) (age / 80) + owl.getId()) % 2 == 0 ? 1 : -1;
			head.yRot += 1.3F * side * preen;
			head.xRot += (.7F + Mth.sin(age * 1.7F) * .15F) * preen;
			(side > 0 ? wingL : wingR).zRot += -.35F * side * preen;

			// потягування: одне крило вниз-назад і лапа назад
			wingL.zRot -= 1.0F * stretch;
			wingL.xRot += .5F * stretch;
			tipL.xRot -= .35F * stretch;
			legL.xRot += .8F * stretch;
			footL.xRot += .4F * stretch;

			// ухання: нахил уперед, роздуте горло, піднятий хвіст, кивок на кожне «у-у»
			float beat = Math.max(0, Mth.sin(age * .55F));
			body.xRot += .25F * hoot;
			head.xRot += (.15F + .25F * beat) * hoot;
			belly.zScale = 1 + .3F * beat * hoot;
			tail.xRot -= .35F * hoot;

			// їжа й годування: голова донизу до лап, ривки
			body.xRot += .4F * eat + .6F * feed;
			head.xRot += (1.0F + Mth.sin(age * .8F) * .2F) * eat + .7F * feed;

			// погроза: розкриті щитом крила, низько опущена голова, що гойдається
			head.xRot += .5F * alarm;
			head.y += 1.0F * alarm;
			head.yRot += Mth.sin(age * .25F) * .5F * alarm;

			// крила: розкриття (повний розмах — rx -90°, ry ∓90°) з помахом f (від'ємне — вгору)
			float flap = Mth.sin(age * .45F) * .55F;
			float gliding = (int) (age / 40) % 3 == 0 ? 1 : .25F; // здебільшого планує, зрідка змахує
			float spread = Math.max(Math.max(air, grab), Math.max(alarm, Math.max(beg * .5F, hop * .7F)));
			float f = flap * gliding * fly - .9F * dive + .5F * grab - .35F * alarm + Mth.sin(age * 2.1F) * .25F * beg + Mth.sin(age * 1.3F) * .5F * hop;
			if (spread > 0) {
				wingL.xRot += -Mth.HALF_PI * spread;
				wingR.xRot += -Mth.HALF_PI * spread;
				wingL.yRot += (-Mth.HALF_PI + f) * spread;
				wingR.yRot += (Mth.HALF_PI - f) * spread;
				tipL.xRot -= .35F * spread;
				tipR.xRot -= .35F * spread;
			}
			// тіло горизонтально в польоті, лапи підібрані; у пірнанні — лапи вперед із розчепіреними кігтями
			body.xRot += 1.1F * fly + .9F * dive + .55F * grab;
			head.xRot -= 1.0F * fly + .5F * dive - .5F * grab;
			body.y += 1.5F * grab;
			legL.xRot += 1.3F * fly - 1.0F * dive;
			legR.xRot += 1.3F * fly - 1.0F * dive;
			footL.xRot += .5F * fly - .6F * dive;
			footR.xRot += .5F * fly - .6F * dive;
			tail.xRot -= .45F * fly;

			// совеня-жебрак: голова вгору, підстрибує
			head.xRot -= .35F * beg;
			body.y -= Math.abs(Mth.sin(age * .5F)) * .8F * beg;
			// дихання
			body.yScale = 1 + Mth.sin(age * .08F) * .012F;
		}
	}
}
