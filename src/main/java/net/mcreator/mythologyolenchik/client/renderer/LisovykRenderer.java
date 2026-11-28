package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;
import java.util.WeakHashMap;

import net.mcreator.mythologyolenchik.settlement.Culture;
import net.mcreator.mythologyolenchik.settlement.Profession;
import net.mcreator.mythologyolenchik.settlement.SettlementContent;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

import net.mcreator.mythologyolenchik.client.model.LisovykModel;
import net.mcreator.mythologyolenchik.client.model.LisovykSpirits;
import net.mcreator.mythologyolenchik.forest.LisovykEntity;

/**
 * Лісовик: тіні не відкидає (за повір'ям, по цьому його й розпізнають), очі світяться. Тінь лісовика (I.5) і Господаря (II.27) —
 * темний напівпрозорий силует велетня; спогади лісу (II.19) — бліді примари; «очі між стовбурами» — лише очі.
 * Двійник гравця (II.14) малюється моделлю гравця з його ж скіном і спорядженням.
 */
public class LisovykRenderer extends MobRenderer<LisovykEntity, LisovykModel> {
	private static final ResourceLocation[] TEX = new ResourceLocation[LisovykModel.LOOK_NAMES.length];
	private static final ResourceLocation[] EYES = new ResourceLocation[LisovykModel.LOOK_NAMES.length];
	static {
		for (int i = 0; i < TEX.length; i++) {
			TEX[i] = new ResourceLocation("mythology_olenchik", "textures/entities/lisovyk_" + LisovykModel.LOOK_NAMES[i] + ".png");
			EYES[i] = new ResourceLocation("mythology_olenchik", "textures/entities/lisovyk_" + LisovykModel.LOOK_NAMES[i] + "_eyes.png");
		}
	}

	/** Чотири подоби лісовика (Старий, Пустун, Страж, Господар) — окремі моделі й текстури; решта — спільна модель. */
	private static final String[] SPIRIT = {"old", "prank", "guard", "master"};
	private static final ResourceLocation[] SPIRIT_TEX = new ResourceLocation[4], SPIRIT_EYES = new ResourceLocation[4];
	static {
		for (int i = 0; i < 4; i++) {
			SPIRIT_TEX[i] = new ResourceLocation("mythology_olenchik", "textures/entities/lisovyk_spirit_" + SPIRIT[i] + ".png");
			SPIRIT_EYES[i] = new ResourceLocation("mythology_olenchik", "textures/entities/lisovyk_spirit_" + SPIRIT[i] + "_eyes.png");
		}
	}

	private final SelfRenderer self;
	private final LisovykModel common;
	private final LisovykModel[] spirits = new LisovykModel[4];

	public LisovykRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new LisovykModel(ctx.bakeLayer(LisovykModel.LAYER_LOCATION)), 0F);
		common = model;
		spirits[LisovykModel.LOOK_OLD] = new LisovykModel(ctx.bakeLayer(LisovykSpirits.OLD), LisovykModel.LOOK_OLD);
		spirits[LisovykModel.LOOK_PRANK] = new LisovykModel(ctx.bakeLayer(LisovykSpirits.PRANK), LisovykModel.LOOK_PRANK);
		spirits[LisovykModel.LOOK_GUARD] = new LisovykModel(ctx.bakeLayer(LisovykSpirits.GUARD), LisovykModel.LOOK_GUARD);
		spirits[LisovykModel.LOOK_MASTER] = new LisovykModel(ctx.bakeLayer(LisovykSpirits.MASTER), LisovykModel.LOOK_MASTER);
		addLayer(new Eyes(this));
		self = new SelfRenderer(ctx);
	}

	static boolean isSpirit(int look) {
		return look >= LisovykModel.LOOK_OLD && look <= LisovykModel.LOOK_MASTER;
	}

	static boolean hasEyes(int look) {
		return look != LisovykModel.LOOK_PEASANT && look != LisovykModel.LOOK_HUNTER && look != LisovykModel.LOOK_POACHER;
	}

	@Override
	public void render(LisovykEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
		if (e.isSelfDouble()) {
			self.render(e, yaw, pt, pose, buf, light);
			return;
		}
		if (isHuman(e.look()) && !e.isSilhouette() && !e.isEyesOnly() && renderPuppet(e, yaw, pt, pose, buf, light))
			return;
		model = isSpirit(e.look()) ? spirits[e.look()] : common;
		if (e.isSilhouette())
			model.tint(0.04F, 0.05F, 0.04F, 0.78F * e.fade(pt));
		else if (e.isGhost())
			model.tint(0.78F, 0.88F, 1F, 0.42F * e.fade(pt));
		else if (e.isEyesOnly())
			model.tint(0, 0, 0, 0);
		else
			model.tint(1, 1, 1, e.fade(pt));
		super.render(e, yaw, pt, pose, buf, light);
	}

	static boolean isHuman(int look) {
		return look == LisovykModel.LOOK_PEASANT || look == LisovykModel.LOOK_HUNTER || look == LisovykModel.LOOK_POACHER || look == LisovykModel.LOOK_OLDMAN;
	}

	/** Люди в лісі (і лісовик у їхній подобі) — та сама модель і ті самі обличчя, що й у селі. */
	private static final Map<LisovykEntity, SettlerEntity> PUPPETS = new WeakHashMap<>();

	private boolean renderPuppet(LisovykEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
		SettlerEntity d = PUPPETS.get(e);
		if (d == null || d.level() != e.level()) {
			d = SettlementContent.settler.create(e.level());
			if (d == null)
				return false;
			d.setId(-1_000_000 - e.getId());
			PUPPETS.put(e, d);
			d.tickCount = e.tickCount - 1;
		}
		int look = e.look(), id = e.getUUID().hashCode();
		int role = e.role();
		boolean old = look == LisovykModel.LOOK_OLDMAN;
		boolean female = look == LisovykModel.LOOK_PEASANT && (role == LisovykEntity.R_GATHER || role == LisovykEntity.R_MEMORY) && Math.floorMod(id, 3) == 0;
		Culture culture = Math.floorMod(id >> 3, 5) == 0 ? Culture.HUTSUL : Culture.POLISSIA;
		Profession prof = role == LisovykEntity.R_CHUMAK ? Profession.CHUMAK : look == LisovykModel.LOOK_HUNTER ? Profession.SHEPHERD : Profession.FARMER;
		int travel = role == LisovykEntity.R_CHUMAK ? 2 : look == LisovykModel.LOOK_POACHER ? 4 : old ? 0 : 0;
		int act = switch (e.poseId()) {
			case LisovykModel.SIT -> SettlerEntity.SIT;
			case LisovykModel.CHOP -> SettlerEntity.CHOP;
			case LisovykModel.BOW -> SettlerEntity.PRAY;
			case LisovykModel.LOST -> SettlerEntity.FEAR;
			case LisovykModel.POINT, LisovykModel.LAUGH -> SettlerEntity.TALK;
			case LisovykModel.WARN -> SettlerEntity.ARGUE;
			case LisovykModel.OFFER -> SettlerEntity.GIVE;
			default -> SettlerEntity.IDLE;
		};
		d.puppet(culture, prof, female, old, Math.floorMod(id, SettlerEntity.FACE_VARIANTS), travel, act, e.isGhost());
		ItemStack hand = e.getMainHandItem();
		if (hand.isEmpty())
			hand = act == SettlerEntity.CHOP ? new ItemStack(Items.IRON_AXE)
					: look == LisovykModel.LOOK_HUNTER ? new ItemStack(Items.BOW) : look == LisovykModel.LOOK_POACHER ? new ItemStack(Items.CROSSBOW) : ItemStack.EMPTY;
		if (!ItemStack.isSameItem(hand, d.getMainHandItem()))
			d.setItemSlot(EquipmentSlot.MAINHAND, hand.copy());
		// той самий рух: позиція, повороти, хода (крок у крок — лялька не тікає, тож ходу ведемо тут)
		while (d.tickCount < e.tickCount) {
			d.tickCount++;
			d.walkAnimation.update(e.walkAnimation.speed(), 1F);
		}
		d.tickCount = e.tickCount;
		d.setPos(e.getX(), e.getY(), e.getZ());
		d.xo = e.xo;
		d.yo = e.yo;
		d.zo = e.zo;
		d.xOld = e.xOld;
		d.yOld = e.yOld;
		d.zOld = e.zOld;
		d.setYRot(e.getYRot());
		d.yRotO = e.yRotO;
		d.yBodyRot = e.yBodyRot;
		d.yBodyRotO = e.yBodyRotO;
		d.yHeadRot = e.yHeadRot;
		d.yHeadRotO = e.yHeadRotO;
		d.setXRot(e.getXRot());
		d.xRotO = e.xRotO;
		d.swinging = e.swinging;
		d.attackAnim = e.attackAnim;
		d.oAttackAnim = e.oAttackAnim;
		d.hurtTime = e.hurtTime;
		d.setOnGround(e.onGround());
		d.setInvisible(e.isInvisible());
		shadowRadius = e.castsShadow() ? 0.5F : 0F;
		@SuppressWarnings("unchecked")
		var r = (net.minecraft.client.renderer.entity.EntityRenderer<SettlerEntity>) entityRenderDispatcher.getRenderer(d);
		r.render(d, yaw, pt, pose, buf, light);
		if (shouldShowName(e))
			renderNameTag(e, e.getDisplayName(), pose, buf, light);
		return true;
	}

	@Override
	protected RenderType getRenderType(LisovykEntity e, boolean visible, boolean translucent, boolean glowing) {
		if (e.isSilhouette() || e.isGhost() || e.isEyesOnly() || e.fade(1) < 0.999F)
			return RenderType.entityTranslucent(getTextureLocation(e));
		return super.getRenderType(e, visible, translucent, glowing);
	}

	@Override
	protected int getBlockLightLevel(LisovykEntity e, BlockPos pos) {
		return e.isGhost() ? 12 : super.getBlockLightLevel(e, pos);
	}

	@Override
	protected void scale(LisovykEntity e, PoseStack pose, float pt) {
		float s = e.size(pt);
		pose.scale(s, s, s);
		// тінь є лише в людей; лісовик і його подоби тіні не мають
		shadowRadius = e.castsShadow() ? 0.45F * s : 0F;
	}

	@Override
	protected boolean shouldShowName(LisovykEntity e) {
		return e.hasCustomName() && super.shouldShowName(e);
	}

	@Override
	public ResourceLocation getTextureLocation(LisovykEntity e) {
		int l = e.look();
		if (isSpirit(l))
			return SPIRIT_TEX[l];
		return TEX[l >= 0 && l < TEX.length ? l : 0];
	}

	/** Світні очі (видно й у темряві, й у силуеті тіні). */
	static final class Eyes extends RenderLayer<LisovykEntity, LisovykModel> {
		Eyes(RenderLayerParent<LisovykEntity, LisovykModel> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buf, int light, LisovykEntity e, float limb, float amount, float pt, float age, float yaw, float pitch) {
			int l = e.look();
			if (l < 0 || l >= EYES.length || !hasEyes(l) || e.isGhost() || e.isInvisible())
				return;
			float k = e.fade(pt) * e.eyeGlow(pt);
			if (k < 0.01F)
				return;
			VertexConsumer vc = buf.getBuffer(RenderType.eyes(isSpirit(l) ? SPIRIT_EYES[l] : EYES[l]));
			LisovykModel m = getParentModel();
			m.eyesPass = true;
			m.renderToBuffer(pose, vc, 0xF00000, OverlayTexture.NO_OVERLAY, k, k, k, 1F);
			m.eyesPass = false;
		}
	}

	/** II.14: постать у спорядженні гравця — його ж скін і обладунок. */
	static final class SelfRenderer extends LivingEntityRenderer<LisovykEntity, PlayerModel<LisovykEntity>> {
		SelfRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
			addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
					ctx.getModelManager()));
			addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()));
		}

		@Override
		public ResourceLocation getTextureLocation(LisovykEntity e) {
			AbstractClientPlayer p = Minecraft.getInstance().player;
			if (p != null)
				return p.getSkinTextureLocation();
			return DefaultPlayerSkin.getDefaultSkin();
		}

		@Override
		protected boolean shouldShowName(LisovykEntity e) {
			return false;
		}
	}
}
