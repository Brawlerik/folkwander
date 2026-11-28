package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.mcreator.mythologyolenchik.client.model.CartModel;
import net.mcreator.mythologyolenchik.client.model.HandCartModel;
import net.mcreator.mythologyolenchik.client.model.OxModel;
import net.mcreator.mythologyolenchik.item.EntityDisplayItem;

/** Static inventory poses of the same world models, without a level or a spawned entity. */
public final class EntityItemRenderer extends BlockEntityWithoutLevelRenderer {
	private static final ResourceLocation CART = texture("chumak_cart");
	private static final ResourceLocation HANDCART = texture("handcart");
	private static EntityItemRenderer instance;
	private final ModelPart cart;
	private final ModelPart handcart;
	private final ModelPart ox;

	private EntityItemRenderer(Minecraft game) {
		super(game.getBlockEntityRenderDispatcher(), game.getEntityModels());
		cart = game.getEntityModels().bakeLayer(CartModel.LAYER_LOCATION);
		for (String empty : new String[] {"salt", "sacks_back", "bale", "fish"})
			cart.getChild(empty).visible = false;
		cart.getChild("shaft").getChild("yoke_pair").visible = false;
		handcart = game.getEntityModels().bakeLayer(HandCartModel.LAYER_LOCATION);
		ox = game.getEntityModels().bakeLayer(OxModel.LAYER_LOCATION);
	}

	public static EntityItemRenderer get() {
		if (instance == null)
			instance = new EntityItemRenderer(Minecraft.getInstance());
		return instance;
	}

	private static ResourceLocation texture(String name) {
		return new ResourceLocation("mythology_olenchik", "textures/entities/" + name + ".png");
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (!(stack.getItem() instanceof EntityDisplayItem item))
			return;
		ModelPart model = switch (item.figure()) {
			case CART -> cart;
			case HANDCART -> handcart;
			case OX -> ox;
		};
		ResourceLocation texture = switch (item.figure()) {
			case CART -> CART;
			case HANDCART -> HANDCART;
			case OX -> SettlementRenderers.oxTexture(stack.hasTag() ? stack.getTag().getInt("Coat") : 0);
		};
		pose.pushPose();
		pose.translate(.5, 1.5, .5);
		pose.mulPose(Axis.ZP.rotationDegrees(180));
		model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, overlay);
		pose.popPose();
	}
}
