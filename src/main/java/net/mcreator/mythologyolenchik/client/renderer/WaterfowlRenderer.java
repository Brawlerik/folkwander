package net.mcreator.mythologyolenchik.client.renderer;

import net.mcreator.mythologyolenchik.settlement.WaterfowlEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Качки й гуси: окрема будова дорослих і малих (каченя/гусеня — пухнастий круглий тулуб, велика голова, коротка шия,
 * куці крильця), забарвлення — біла свійська качка, крижень-селезень і самиця, біла й сіра гуска (fowl_gen.py).
 * На воді птах сидить низько — посадку рахуємо від справжнього рівня води, а не «висить» над нею.
 */
final class WaterfowlRenderer extends MobRenderer<WaterfowlEntity, WaterfowlRenderer.Model> {
	static final ModelLayerLocation DUCK = new ModelLayerLocation(id("duck"), "main");
	static final ModelLayerLocation GOOSE = new ModelLayerLocation(id("goose"), "main");
	static final ModelLayerLocation DUCKLING = new ModelLayerLocation(id("duckling"), "main");
	static final ModelLayerLocation GOSLING = new ModelLayerLocation(id("gosling"), "main");
	private static final ResourceLocation[] DUCKS = {id("textures/entities/duck_white.png"), id("textures/entities/duck_drake.png"), id("textures/entities/duck_hen.png")};
	private static final ResourceLocation[] GEESE = {id("textures/entities/goose_white.png"), id("textures/entities/goose_grey.png")};
	private static final ResourceLocation DUCKLING_YELLOW = id("textures/entities/duckling_yellow.png"), DUCKLING_WILD = id("textures/entities/duckling_wild.png"),
			GOSLING_TEX = id("textures/entities/gosling.png");

	private final Model adult, young;
	private final boolean goose;

	WaterfowlRenderer(EntityRendererProvider.Context context, boolean goose) {
		super(context, new Model(context.bakeLayer(goose ? GOOSE : DUCK), goose, false), goose ? .39F : .29F);
		this.goose = goose;
		adult = model;
		young = new Model(context.bakeLayer(goose ? GOSLING : DUCKLING), goose, true);
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation("mythology_olenchik", path);
	}

	static net.minecraft.client.model.geom.builders.LayerDefinition layer(boolean goose) {
		return goose ? FowlGeo.goose() : FowlGeo.duck();
	}

	static net.minecraft.client.model.geom.builders.LayerDefinition youngLayer(boolean goose) {
		return goose ? FowlGeo.gosling() : FowlGeo.duckling();
	}

	@Override
	public ResourceLocation getTextureLocation(WaterfowlEntity bird) {
		if (bird.isBaby())
			return bird.goose() ? GOSLING_TEX : bird.variant() == WaterfowlEntity.WHITE ? DUCKLING_YELLOW : DUCKLING_WILD;
		return bird.goose() ? GEESE[Math.min(1, bird.variant())] : DUCKS[Math.min(2, bird.variant())];
	}

	@Override
	public void render(WaterfowlEntity bird, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
		model = bird.isBaby() ? young : adult;
		pose.pushPose();
		pose.translate(0, waterline(bird, pt), 0);
		super.render(bird, yaw, pt, pose, buf, light);
		pose.popPose();
	}

	/** Зсув, за якого тулуб занурений приблизно на третину — як у справжньої птиці на плаву. */
	private float waterline(WaterfowlEntity bird, float pt) {
		if (!bird.isInWater() || bird.state() == WaterfowlEntity.FLY)
			return 0;
		double x = Mth.lerp(pt, bird.xo, bird.getX()), y = Mth.lerp(pt, bird.yo, bird.getY()), z = Mth.lerp(pt, bird.zo, bird.getZ());
		var level = bird.level();
		BlockPos p = BlockPos.containing(x, y + .6, z);
		double surface = Double.NaN;
		for (int i = 0; i < 3 && Double.isNaN(surface); i++, p = p.below()) {
			var fs = level.getFluidState(p);
			if (fs.is(FluidTags.WATER))
				surface = p.getY() + fs.getHeight(level, p);
		}
		if (Double.isNaN(surface))
			return 0;
		boolean baby = bird.isBaby();
		float bottom = goose ? baby ? 22 : 20 : baby ? 22.5F : 21, height = goose ? baby ? 4.7F : 6 : baby ? 3.7F : 5;
		double bodyBottom = y + (24 - bottom) / 16.0;
		double want = surface - height / 16.0 * (baby ? .3 : .38);
		return (float) Mth.clamp(want - bodyBottom, -.6, .6);
	}

	static final class Model extends HierarchicalModel<WaterfowlEntity> {
		final ModelPart root, body, tail, curl, neck, neck2, head, jaw, wingL, tipL, wingR, tipR, legL, footL, legR, footR;
		final boolean goose, young;

		Model(ModelPart root, boolean goose, boolean young) {
			this.root = root;
			this.goose = goose;
			this.young = young;
			body = root.getChild("body");
			tail = body.getChild("tail");
			curl = tail.getChild("curl");
			neck = body.getChild("neck");
			neck2 = neck.getChild("neck2");
			head = neck2.getChild("head");
			jaw = head.getChild("jaw");
			wingL = body.getChild("wing_l");
			tipL = wingL.getChild("tip_l");
			wingR = body.getChild("wing_r");
			tipR = wingR.getChild("tip_r");
			legL = root.getChild("leg_l");
			footL = legL.getChild("foot_l");
			legR = root.getChild("leg_r");
			footR = legR.getChild("foot_r");
		}

		@Override
		public ModelPart root() {
			return root;
		}

		@Override
		public void setupAnim(WaterfowlEntity bird, float walk, float steps, float age, float yaw, float pitch) {
			root.getAllParts().forEach(ModelPart::resetPose);
			float pt = age - bird.tickCount;
			curl.visible = !goose && !young && bird.variant() == WaterfowlEntity.DRAKE;
			boolean swim = bird.isInWater();
			int id = bird.getId();
			float fly = bird.blend(WaterfowlEntity.FLY, pt), sleep = bird.blend(WaterfowlEntity.SLEEP, pt), feed = bird.blend(WaterfowlEntity.FEED, pt);
			float upend = bird.blend(WaterfowlEntity.UPEND, pt), preen = bird.blend(WaterfowlEntity.PREEN, pt), shake = bird.blend(WaterfowlEntity.SHAKE, pt);
			float flap = bird.blend(WaterfowlEntity.FLAP, pt), oneleg = bird.blend(WaterfowlEntity.ONELEG, pt), stretch = bird.blend(WaterfowlEntity.NECK, pt);
			float hiss = bird.blend(WaterfowlEntity.HISS, pt), wings = bird.blend(WaterfowlEntity.WINGS, pt), lunge = bird.blend(WaterfowlEntity.LUNGE, pt);
			float honk = bird.blend(WaterfowlEntity.HONK, pt);
			float legLen = goose ? young ? 2 : 4 : young ? 1.5F : 3;

			// --- хода перевальцем / гребіння лапами
			float pace = swim ? age * .32F : walk * (young ? 1.5F : .95F);
			float amt = swim ? .7F : Math.min(1, steps * 1.6F);
			float sw = Mth.cos(pace) * amt;
			if (swim) {
				// під водою лапи гребуть назад-уперед, ступні складаються на поверненні
				legL.xRot = .55F + sw * .6F;
				legR.xRot = .55F - sw * .6F;
				footL.xRot = Math.max(0, -Mth.sin(pace)) * .9F;
				footR.xRot = Math.max(0, Mth.sin(pace)) * .9F;
				body.y += Mth.sin(age * .12F + id) * .15F;
			} else {
				legL.xRot = sw * .85F;
				legR.xRot = -sw * .85F;
				footL.xRot = -legL.xRot * .6F;
				footR.xRot = -legR.xRot * .6F;
				body.zRot = Mth.sin(pace) * .13F * amt; // перевалюється з лапи на лапу
				body.yRot = Mth.sin(pace) * .05F * amt;
				body.y -= Math.abs(Mth.sin(pace)) * .35F * amt;
				neck.xRot += Mth.sin(pace * 2) * .09F * amt; // голова ходить у такт крокам
			}

			// --- годування: на землі щипає траву, на воді цідить дзьобом
			if (swim) {
				neck.xRot += feed * (goose ? 1.1F : .95F);
				head.xRot += feed * (.55F + Mth.sin(age * 1.6F) * .08F);
				jaw.xRot += feed * Math.abs(Mth.sin(age * 1.6F)) * .25F;
			} else {
				neck.xRot += feed * (goose ? 1.55F : 1.3F);
				neck2.xRot += feed * (goose ? .55F : .25F);
				float peck = Math.max(0, Mth.sin(age * (goose ? .9F : 1.3F)));
				head.xRot += feed * (.3F + peck * .25F);
				head.yRot += feed * Mth.sin(age * .23F + id) * .25F; // щипає, повертаючи голову
			}
			// --- «хвостом угору»: передня частина під водою, лапки гребуть у повітрі
			body.xRot += upend * 1.35F;
			neck.xRot += upend * .45F;
			tail.xRot -= upend * .3F;
			legL.xRot = Mth.lerp(upend, legL.xRot, 1.5F + Mth.sin(age * .9F) * .45F);
			legR.xRot = Mth.lerp(upend, legR.xRot, 1.5F - Mth.sin(age * .9F) * .45F);
			// --- чистить пір'я: шия заведена назад до крила, дзьоб перебирає пір'я
			float side = (id & 1) == 0 ? 1 : -1;
			neck.yRot += preen * 1.25F * side;
			neck2.yRot += preen * .9F * side;
			neck.xRot -= preen * .25F;
			head.xRot += preen * (.75F + Mth.sin(age * 1.5F) * .25F);
			(side > 0 ? wingL : wingR).zRot += preen * .35F * -side;
			// --- струшується: тулуб, шия, хвіст
			body.zRot += shake * Mth.sin(age * 2.9F) * .32F;
			neck.zRot += shake * Mth.sin(age * 2.9F + 1) * .4F;
			tail.yRot += shake * Mth.sin(age * 3.4F) * .55F;
			// --- махає крильми: стає дибки, крила розправлені й б'ють
			float beat = Mth.sin(age * 1.35F);
			body.xRot -= flap * .6F;
			neck.xRot -= flap * .35F;
			wingL.zRot -= flap * (1.15F + beat * .75F);
			wingR.zRot += flap * (1.15F + beat * .75F);
			tipL.xRot += flap * .18F;
			tipR.xRot += flap * .18F;
			if (swim)
				body.y -= flap * 1.5F;
			// --- сон: сідає, шия складена на спину, дзьоб під крилом
			if (!swim) {
				body.y += sleep * (legLen - .4F);
				legL.y += sleep * (legLen - .4F) * .9F;
				legR.y += sleep * (legLen - .4F) * .9F;
			}
			legL.visible = legR.visible = swim || sleep < .6F;
			neck.xRot -= sleep * (goose ? 1.2F : .9F);
			neck2.xRot -= sleep * .5F;
			head.yRot += sleep * 2.4F * side;
			head.xRot += sleep * .45F;
			// --- гуска на одній нозі
			legL.xRot = Mth.lerp(oneleg, legL.xRot, -1.55F);
			footL.xRot += oneleg * 1.4F;
			neck.xRot -= oneleg * .25F;
			head.xRot += oneleg * .15F;
			// --- гусак-захисник: шия витягнута вперед і низько, шипить, крила розправлені, випад
			float threat = Math.max(stretch, Math.max(hiss, wings));
			neck.xRot += threat * 1.2F;
			neck2.xRot -= threat * .95F;
			head.xRot -= threat * .25F;
			jaw.xRot += hiss * (.5F + Mth.sin(age * 2.2F) * .06F) + wings * .3F;
			wingL.zRot -= wings * .95F;
			wingR.zRot += wings * .95F;
			wingL.yRot += wings * .3F;
			wingR.yRot -= wings * .3F;
			tail.xRot -= wings * .35F;
			neck.xRot += lunge * .45F;
			body.z -= lunge * 2.2F;
			jaw.xRot += lunge * .55F;
			// --- гелготіння: шия вгору, дзьоб відкривається в такт
			neck.xRot -= honk * .3F;
			neck2.xRot -= honk * .2F;
			head.xRot -= honk * .45F;
			jaw.xRot += honk * Math.max(0, Mth.sin(age * 1.25F)) * .6F;
			// --- політ: тулуб рівно, шия вперед, лапи підібрані, повні помахи крил
			body.xRot = Mth.lerp(fly, body.xRot, -.05F);
			neck.xRot += fly * (goose ? 1.25F : 1.0F);
			neck2.xRot += fly * .3F;
			head.xRot -= fly * .9F;
			legL.xRot = Mth.lerp(fly, legL.xRot, 1.35F);
			legR.xRot = Mth.lerp(fly, legR.xRot, 1.35F);
			float stroke = Mth.sin(age * (goose ? .75F : .95F));
			wingL.zRot -= fly * (.25F + stroke * 1.15F);
			wingR.zRot += fly * (.25F + stroke * 1.15F);
			tipL.zRot -= fly * Mth.sin(age * (goose ? .75F : .95F) - .8F) * .45F;
			tipR.zRot += fly * Mth.sin(age * (goose ? .75F : .95F) - .8F) * .45F;
			tipL.xRot += fly * .15F;
			tipR.xRot += fly * .15F;

			// --- куди дивиться, коли нічим не зайнятий
			float look = 1 - Math.min(1, feed + upend + preen + sleep + fly + threat + shake);
			head.yRot += yaw * Mth.DEG_TO_RAD * .6F * look;
			head.xRot += pitch * Mth.DEG_TO_RAD * .4F * look;
			// хвостик подригує
			tail.yRot += Mth.sin(age * .31F + id) * .06F + (young ? Mth.sin(age * .9F) * .08F : 0);
			// у малих крильця тріпочуть, коли біжать
			if (young) {
				wingL.zRot -= amt * Math.max(0, Mth.sin(age * 1.4F)) * .4F;
				wingR.zRot += amt * Math.max(0, Mth.sin(age * 1.4F)) * .4F;
			}
		}
	}
}
