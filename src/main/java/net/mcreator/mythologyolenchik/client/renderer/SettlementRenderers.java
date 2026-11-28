package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;

import net.mcreator.mythologyolenchik.settlement.SettlerEntity;
import net.mcreator.mythologyolenchik.settlement.SettlementContent;
import net.mcreator.mythologyolenchik.settlement.CartEntity;
import net.mcreator.mythologyolenchik.settlement.OxEntity;
import net.mcreator.mythologyolenchik.client.model.OxModel;
import net.mcreator.mythologyolenchik.client.model.SettlerModel;
import net.mcreator.mythologyolenchik.client.model.CartModel;

import java.util.Map;
import java.util.HashMap;

/** Рендерери жителів селищ, чумацького воза з волом і невидимого сидіння. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class SettlementRenderers {
	/** Малюємо житель у віконці розмови (не у світі): без речей, прив'язаних до світу. */
	public static boolean inGui;

	private static final ResourceLocation CART_TEXTURE = new ResourceLocation("mythology_olenchik:textures/entities/chumak_cart.png");
	private static final ResourceLocation[] OX_TEXTURES = new ResourceLocation[] {new ResourceLocation("mythology_olenchik:textures/entities/ox.png"),
			new ResourceLocation("mythology_olenchik:textures/entities/ox_red.png"), new ResourceLocation("mythology_olenchik:textures/entities/ox_lebedyn.png"),
			new ResourceLocation("mythology_olenchik:textures/entities/ox_whitehead.png"), new ResourceLocation("mythology_olenchik:textures/entities/ox_whitehead_black.png"),
			new ResourceLocation("mythology_olenchik:textures/entities/ox_carpathian.png")};

	/** Текстура вола за окрасом (OxEntity.COATS). */
	public static ResourceLocation oxTexture(int coat) {
		return OX_TEXTURES[Math.floorMod(coat, OX_TEXTURES.length)];
	}
	private static final ResourceLocation COVER_TEXTURE = new ResourceLocation("mythology_olenchik:textures/entities/kibitka_cover.png");
	private static final ResourceLocation HARNESS_TEXTURE = new ResourceLocation("mythology_olenchik:textures/entities/harness.png");
	private static final ResourceLocation[] HORSE_TEXTURES = {new ResourceLocation("textures/entity/horse/horse_brown.png"),
			new ResourceLocation("textures/entity/horse/horse_black.png"), new ResourceLocation("textures/entity/horse/horse_chestnut.png"),
			new ResourceLocation("textures/entity/horse/horse_darkbrown.png"), new ResourceLocation("textures/entity/horse/horse_white.png"),
			new ResourceLocation("textures/entity/horse/horse_gray.png")};
	/** Кінь-«манекен» лише для анімації ванільної моделі коня в запрягу кибитки. */
	private static net.minecraft.world.entity.animal.horse.Horse dummyHorse;
	private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

	@SubscribeEvent
	public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(WaterfowlRenderer.DUCK, () -> WaterfowlRenderer.layer(false));
		event.registerLayerDefinition(WaterfowlRenderer.GOOSE, () -> WaterfowlRenderer.layer(true));
		event.registerLayerDefinition(WaterfowlRenderer.DUCKLING, () -> WaterfowlRenderer.youngLayer(false));
		event.registerLayerDefinition(WaterfowlRenderer.GOSLING, () -> WaterfowlRenderer.youngLayer(true));
		event.registerLayerDefinition(SettlerModel.LAYER_LOCATION, SettlerModel::createBodyLayer);
		event.registerLayerDefinition(TravelerPackLayer.LAYER,TravelerPackLayer::createLayer);
		event.registerLayerDefinition(CaneLayer.LAYER, CaneLayer::createLayer);
		event.registerLayerDefinition(CartModel.LAYER_LOCATION, CartModel::createBodyLayer);
		event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.HandCartModel.LAYER_LOCATION, net.mcreator.mythologyolenchik.client.model.HandCartModel::createBodyLayer);
		event.registerLayerDefinition(OxModel.LAYER_LOCATION, OxModel::createBodyLayer);
		event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.TurModel.LAYER_LOCATION, net.mcreator.mythologyolenchik.client.model.TurModel::createBodyLayer);
		event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.FarmWagonModel.LAYER_LOCATION, net.mcreator.mythologyolenchik.client.model.FarmWagonModel::createBodyLayer);
		event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.StorkModel.LAYER_LOCATION, net.mcreator.mythologyolenchik.client.model.StorkModel::createBodyLayer);
		event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.PerelesnykModel.LAYER_LOCATION, net.mcreator.mythologyolenchik.client.model.PerelesnykModel::createBodyLayer);
		event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.CoverModel.LAYER_LOCATION, net.mcreator.mythologyolenchik.client.model.CoverModel::createBodyLayer);
		event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.HarnessModel.LAYER_LOCATION, net.mcreator.mythologyolenchik.client.model.HarnessModel::createBodyLayer);
	}

	/** Той самий нахил, що й у воза (вісь поперек воза, у світі): хто сидить на возі — нахиляється разом із ним. */
	public static void tiltWith(CartEntity cart, PoseStack pose, float pt) {
		float p = net.minecraft.util.Mth.lerp(pt, cart.pitchO, cart.pitch);
		if (Math.abs(p) < 0.05F)
			return;
		float yaw = 180F - net.minecraft.util.Mth.rotLerp(pt, cart.yRotO, cart.getYRot());
		pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw));
		pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(p));
		pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-yaw));
	}

	static ResourceLocation settlerTexture(SettlerEntity e) {
		int variant = Math.floorMod(e.variant(), SettlerEntity.FACE_VARIANTS);
		if (net.mcreator.mythologyolenchik.client.model.TownLook.on(e)) // міщани — у міському вбранні
			return TEXTURES.computeIfAbsent(net.mcreator.mythologyolenchik.client.model.TownLook.key(e, variant),
					k -> new ResourceLocation("mythology_olenchik", "textures/entities/settler/" + k + ".png"));
		String suffix = e.elder() ? variant < 2 ? "old" : "old" + variant
				: e.child() && (!e.female() || variant >= 2) ? "kid" + variant : Integer.toString(variant);
		String key = e.culture().id + "_" + (e.female() ? "f" : "m") + "_" + suffix;
		return TEXTURES.computeIfAbsent(key, k -> new ResourceLocation("mythology_olenchik", "textures/entities/settler/" + k + ".png"));
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(SettlementContent.settler, ctx -> new MobRenderer<SettlerEntity, SettlerModel>(ctx, new SettlerModel(ctx.bakeLayer(SettlerModel.LAYER_LOCATION)), 0.5F) {
			{
				addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()) {
					@Override
					public void render(PoseStack pose, MultiBufferSource buffers, int light, SettlerEntity e, float limb, float amount, float pt, float age, float yaw, float pitch) {
						if (!getParentModel().book) // книгу в руках священника малює PriestBookLayer
							super.render(pose, buffers, light, e, limb, amount, pt, age, yaw, pitch);
					}
				});
				addLayer(new PriestBookLayer(this, ctx.bakeLayer(net.minecraft.client.model.geom.ModelLayers.BOOK)));
				addLayer(new TravelerPackLayer(this,ctx.bakeLayer(TravelerPackLayer.LAYER)));
				addLayer(new CaneLayer(this, ctx.bakeLayer(CaneLayer.LAYER)));
				addLayer(new SmithWork.HandLayer(this));
			}

			private float size(SettlerEntity e) {
				return e.child() ? 0.6F : (e.female() ? 0.94F : 1F) * (e.elder() ? 0.95F : 1F);
			}

			@Override
			protected void setupRotations(SettlerEntity e, PoseStack pose, float bob, float yaw, float pt) {
				if (e.getVehicle() instanceof CartEntity cart)
					tiltWith(cart, pose, pt);
				SettlerLying.remember(e, yaw, pt);
				// лягає / встає плавно (і на землі лежить на спині, а не боком)
				if (SettlerLying.handles(e, pt)) {
					SettlerLying.apply(e, pose, yaw, pt, size(e));
					return;
				}
				super.setupRotations(e, pose, bob, yaw, pt);
			}

			@Override
			protected void scale(SettlerEntity e, PoseStack pose, float pt) {
				float s = size(e);
				pose.scale(s, s, s);
				shadowRadius = e.ghost() ? 0 : 0.5F * s;
			}

			@Override
			public void render(SettlerEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
				model.faceTexture = getTextureLocation(e);
				if (!inGui)
					SpeechBubble.render(e, pt, pose, buffers, entityRenderDispatcher, getFont());
				if (e.fiery()) {
					// перелесник у подобі чоловіка: теплий, наче світиться зсередини, жар тремтить
					float age = e.tickCount + pt;
					float f = 0.92F + 0.08F * net.minecraft.util.Mth.sin(age * 0.7F) * net.minecraft.util.Mth.sin(age * 0.23F + 1);
					model.tintR = 1F;
					model.tintG = 0.86F * f;
					model.tintB = 0.62F * f;
					model.tintA = 1F;
					super.render(e, yaw, pt, pose, buffers, light);
					model.tintR = model.tintG = model.tintB = model.tintA = 1;
					return;
				}
				if (!e.ghost()) {
					super.render(e, yaw, pt, pose, buffers, light);
					if (!inGui)
						SmithWork.render(e, pt, pose, buffers, light);
					return;
				}
				// душа: бліда, синювата, напівпрозора, проступає поволі й мерехтить
				float age = e.tickCount + pt;
				model.tintR = 0.72F;
				model.tintG = 0.86F;
				model.tintB = 1F;
				model.tintA = Math.min(1F, age / 50F) * (0.42F + 0.1F * net.minecraft.util.Mth.sin(age * 0.11F) + 0.04F * net.minecraft.util.Mth.sin(age * 0.53F));
				super.render(e, yaw, pt, pose, buffers, light);
				model.tintR = model.tintG = model.tintB = model.tintA = 1;
			}

			@Override
			protected RenderType getRenderType(SettlerEntity e, boolean visible, boolean translucent, boolean glowing) {
				return e.ghost() ? RenderType.entityTranslucent(getTextureLocation(e)) : super.getRenderType(e, visible, translucent, glowing);
			}

			@Override
			protected int getBlockLightLevel(SettlerEntity e, net.minecraft.core.BlockPos p) {
				return e.fiery() ? 15 : e.ghost() ? Math.max(11, super.getBlockLightLevel(e, p)) : super.getBlockLightLevel(e, p);
			}

			@Override
			public ResourceLocation getTextureLocation(SettlerEntity e) {
				return settlerTexture(e);
			}
		});
		event.registerEntityRenderer(SettlementContent.cart, ctx -> new MobRenderer<CartEntity, CartModel>(ctx, new CartModel(ctx.bakeLayer(CartModel.LAYER_LOCATION)), 1.3F) {
			{
				OxModel<CartEntity> ox = new OxModel<CartEntity>(ctx.bakeLayer(OxModel.LAYER_LOCATION)).harnessed(true);
				net.minecraft.client.model.HorseModel<net.minecraft.world.entity.animal.horse.AbstractHorse> horse = new net.minecraft.client.model.HorseModel<>(
						ctx.bakeLayer(net.minecraft.client.model.geom.ModelLayers.HORSE));
				net.mcreator.mythologyolenchik.client.model.CoverModel cover = new net.mcreator.mythologyolenchik.client.model.CoverModel(
						ctx.bakeLayer(net.mcreator.mythologyolenchik.client.model.CoverModel.LAYER_LOCATION));
				net.mcreator.mythologyolenchik.client.model.HarnessModel harness = new net.mcreator.mythologyolenchik.client.model.HarnessModel(
						ctx.bakeLayer(net.mcreator.mythologyolenchik.client.model.HarnessModel.LAYER_LOCATION));
				// полотняна буда кибитки
				addLayer(new RenderLayer<CartEntity, CartModel>(this) {
					@Override
					public void render(PoseStack pose, MultiBufferSource buffers, int light, CartEntity cart, float limbSwing, float amount, float pt, float age, float headYaw,
							float headPitch) {
						if (cart.kibitka()) {
							cover.setup(limbSwing, cart.broken());
							cover.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(COVER_TEXTURE)), light, OverlayTexture.NO_OVERLAY);
						}
					}
				});
				// віл у ярмі попереду воза
				addLayer(new RenderLayer<CartEntity, CartModel>(this) {
					@Override
					public void render(PoseStack pose, MultiBufferSource buffers, int light, CartEntity cart, float limbSwing, float amount, float pt, float age, float headYaw,
							float headPitch) {
						if (!cart.hasOx() || cart.unhitched())
							return;
						pose.pushPose();
						org.joml.Matrix4f wagonFrame=new org.joml.Matrix4f(pose.last().pose());
						// воли — окремо: стоять за дишлом і повернуті на свій кут; пара — пліч-о-пліч у спільному ярмі
						boolean kib = cart.kibitka();
						// дишло чіпляється до передка: у кибитки він далеко попереду (довгий поміст)
						pose.translate(0, 0, kib ? net.mcreator.mythologyolenchik.client.model.CoverModel.FRONT / 16F : -0.875);
						pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(cart.oxBend(pt)));
						pose.translate(0, 0, kib ? -1.2 : -1.075);
						// воли стоять на своїй землі: ступили на уступ — вище воза, віз ще нахилений
						float pitch = net.minecraft.util.Mth.lerp(pt, cart.pitchO, cart.pitch), lift = net.minecraft.util.Mth.lerp(pt, cart.oxLiftO, cart.oxLift);
						float extra = lift - (kib ? 4.9F : 2.63F) * net.minecraft.util.Mth.sin(pitch * net.minecraft.util.Mth.DEG_TO_RAD);
						pose.translate(0, -extra / 1.35F, 0);
						pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(pitch));
						float[] xs = cart.pair() ? new float[] {-0.42F, 0.42F} : new float[] {0};
							if (cart.kibitka()) {
								// пара коней: ванільна модель у звичайному масштабі (віз збільшено в 1,35 — це знімаємо), у хомутах;
								// посторонки йдуть уздовж боків до ваги перед самим передком — коні тягнуть віз, а не йдуть окремо
								if (dummyHorse == null || dummyHorse.level() != cart.level())
									dummyHorse = net.minecraft.world.entity.EntityType.HORSE.create(cart.level());
								if (dummyHorse != null) {
									int coat = Math.floorMod(cart.getUUID().hashCode(), HORSE_TEXTURES.length);
									for (int k = 0; k < 2; k++) {
										pose.pushPose();
										// розмір — як у звичайного коня у світі: ванільний HorseRenderer збільшує модель у 1,1 раза (без цього
										// запряжені коні менші за ванільних); віз збільшено в 1,35 — це знімаємо
										pose.translate(k == 0 ? -0.5F : 0.5F, 1.5F, -0.06F);
										pose.scale(1.1F / 1.35F, 1.1F / 1.35F, 1.1F / 1.35F);
										pose.translate(0, -1.5F, 0);
										// модель, яку малюємо самі, за замовчуванням — лоша (young = true): тіло вдвічі менше
										horse.young = false;
										horse.riding = false;
										horse.attackTime = 0;
										horse.prepareMobModel(dummyHorse, limbSwing * 1.35F + k * 1.3F, amount, pt);
										horse.setupAnim(dummyHorse, limbSwing * 1.35F + k * 1.3F, amount, age + k * 37, 0, 0);
										horse.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HORSE_TEXTURES[(coat + k * (cart.getUUID().getLeastSignificantBits() % 3 == 0 ? 1 : 0)) % HORSE_TEXTURES.length])),
												light, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
										org.joml.Matrix4f toHorse=new org.joml.Matrix4f(pose.last().pose()).invert().mul(wagonFrame);
										float center=k==0?-.5F:.5F;
										org.joml.Vector3f traceL=toHorse.transformPosition(new org.joml.Vector3f(center-.28F,15F/16,net.mcreator.mythologyolenchik.client.model.CoverModel.FRONT/16F));
										org.joml.Vector3f traceR=toHorse.transformPosition(new org.joml.Vector3f(center+.28F,15F/16,net.mcreator.mythologyolenchik.client.model.CoverModel.FRONT/16F));
										harness.renderConnected(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(HARNESS_TEXTURE)),light,OverlayTexture.NO_OVERLAY,traceL,traceR);
										pose.popPose();
									}
								}
								pose.popPose();
								return;
							}
						for (int k = 0; k < xs.length; k++) {
							pose.pushPose();
							pose.translate(xs[k], 0, 0);
							ox.setupAnim(cart, limbSwing + k * 1.7F, amount, age + k * 40, 0, 0);
							ox.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(oxTexture(cart.oxCoat(xs.length > 1 ? k : 0)))), light, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
							pose.popPose();
						}
						pose.popPose();
					}
				});
			}

			@Override
			protected void scale(CartEntity e, PoseStack pose, float pt) {
				pose.scale(1.35F, 1.35F, 1.35F);
			}

			@Override
			protected void setupRotations(CartEntity e, PoseStack pose, float bob, float yaw, float pt) {
				super.setupRotations(e, pose, bob, yaw, pt);
				float p = net.minecraft.util.Mth.lerp(pt, e.pitchO, e.pitch);
				if (Math.abs(p) > 0.05F) {
					pose.translate(0, 0.5, 0);
					pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(p));
					pose.translate(0, -0.5, 0);
				}
				int broken = e.broken();
				if (broken > 0) {
					// перехнябився на бік і на кут, де нема колеса (модель дзеркальна: +x моделі — це -x тут)
					float sx = broken == 1 || broken == 3 ? 1 : -1, sz = broken <= 2 ? -1 : 1;
					pose.translate(sx * 0.85F, 0, 0);
					pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(sx * 9F));
					pose.translate(-sx * 0.85F, 0, -sz * 0.8F);
					pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(sz * 4F));
					pose.translate(0, 0, sz * 0.8F);
				}
			}

			@Override
			public ResourceLocation getTextureLocation(CartEntity e) {
				return CART_TEXTURE;
			}

			@Override
			protected boolean shouldShowName(CartEntity e) {
				return false;
			}
		});
		event.registerEntityRenderer(SettlementContent.postHorse, net.minecraft.client.renderer.entity.HorseRenderer::new);
		event.registerEntityRenderer(SettlementContent.travelerHorse,net.minecraft.client.renderer.entity.HorseRenderer::new);
		event.registerEntityRenderer(SettlementContent.farmTeam, FarmTeamRenderer::new);
		event.registerEntityRenderer(SettlementContent.handCart, HandCartRenderer::new);
		event.registerEntityRenderer(SettlementContent.ox, ctx -> new MobRenderer<OxEntity, OxModel<OxEntity>>(ctx, new OxModel<>(ctx.bakeLayer(OxModel.LAYER_LOCATION)), 0.8F) {
			@Override
			protected void scale(OxEntity e, PoseStack pose, float pt) {
				float s = e.isBaby() ? 0.6F : 1.3F;
				pose.scale(s, s, s);
				shadowRadius = 0.8F * s;
			}

			@Override
			public ResourceLocation getTextureLocation(OxEntity e) {
				return oxTexture(e.coat());
			}
		});
		event.registerEntityRenderer(SettlementContent.seat, NoopRenderer::new);
		event.registerEntityRenderer(SettlementContent.stork, StorkRenderer::new);
		event.registerEntityRenderer(SettlementContent.duck, ctx -> new WaterfowlRenderer(ctx, false));
		event.registerEntityRenderer(SettlementContent.goose, ctx -> new WaterfowlRenderer(ctx, true));
		event.registerEntityRenderer(SettlementContent.tur, ctx -> new MobRenderer<net.mcreator.mythologyolenchik.settlement.TurEntity, net.mcreator.mythologyolenchik.client.model.TurModel>(ctx,
				new net.mcreator.mythologyolenchik.client.model.TurModel(ctx.bakeLayer(net.mcreator.mythologyolenchik.client.model.TurModel.LAYER_LOCATION)), 1.0F) {
			private final ResourceLocation bull = new ResourceLocation("mythology_olenchik:textures/entities/tur_bull.png"),
					cow = new ResourceLocation("mythology_olenchik:textures/entities/tur_cow.png"), calf = new ResourceLocation("mythology_olenchik:textures/entities/tur_calf.png"),
					bullBrown = new ResourceLocation("mythology_olenchik:textures/entities/tur_bull_brown.png"),
					cowDark = new ResourceLocation("mythology_olenchik:textures/entities/tur_cow_dark.png");

			@Override
			protected void scale(net.mcreator.mythologyolenchik.settlement.TurEntity e, PoseStack pose, float pt) {
				float s = e.isBaby() ? 0.62F : e.bull() ? 1.42F : 1.32F;
				pose.scale(s, s, s);
				shadowRadius = 0.85F * s;
			}

			@Override
			public ResourceLocation getTextureLocation(net.mcreator.mythologyolenchik.settlement.TurEntity e) {
				// бики — чорні, частина — темно-бурі; корови — руді, частина — темні (окрас сталий, від UUID)
				boolean alt = Math.floorMod(e.getUUID().getLeastSignificantBits() >>> 7, 10L) < 3;
				return e.isBaby() ? calf : e.bull() ? alt ? bullBrown : bull : alt ? cowDark : cow;
			}
		});
		event.registerEntityRenderer(SettlementContent.perelesnyk, PerelesnykRenderer::new);
	}
}
