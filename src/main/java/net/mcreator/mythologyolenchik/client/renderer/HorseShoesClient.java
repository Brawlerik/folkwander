package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.mcreator.mythologyolenchik.settlement.HorseShoes;
import net.mcreator.mythologyolenchik.settlement.SettlementContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.model.HorseModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.HorseRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT)
public final class HorseShoesClient {
	private HorseShoesClient() {}

	private static final ResourceLocation SLOT = new ResourceLocation("mythology_olenchik", "textures/gui/horseshoes_slot.png");

	@SubscribeEvent
	public static void init(ScreenEvent.Init.Post event) {
		if (event.getScreen() instanceof HorseInventoryScreen screen)
			HorseShoes.addSlot(screen.getMenu(), new SimpleContainer(1));
	}

	@SubscribeEvent
	public static void frame(ContainerScreenEvent.Render.Background event) {
		if (event.getContainerScreen() instanceof HorseInventoryScreen screen && screen.getMenu().horse instanceof Horse) {
			var g = event.getGuiGraphics();
			int x = screen.getGuiLeft() + 7, y = screen.getGuiTop() + 53;
			g.blit(SLOT, x, y, 0, 0, 18, 18, 18, 18);
		}
	}

	@SubscribeEvent
	public static void tooltip(ScreenEvent.Render.Post event) {
		if (!(event.getScreen() instanceof HorseInventoryScreen screen) || !(screen.getMenu().horse instanceof Horse)
				|| screen.getMenu().slots.size() != 39 || screen.getMenu().getSlot(38).hasItem())
			return;
		int x = event.getMouseX() - screen.getGuiLeft() - 8, y = event.getMouseY() - screen.getGuiTop() - 54;
		if (x >= 0 && x < 16 && y >= 0 && y < 16)
			event.getGuiGraphics().renderTooltip(Minecraft.getInstance().font,
					net.minecraft.network.chat.Component.translatable("message.mythology_olenchik.horseshoes_empty"), event.getMouseX(), event.getMouseY());
	}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Layers {
		@SubscribeEvent
		public static void register(EntityRenderersEvent.AddLayers event) {
			for (var type : java.util.List.of(EntityType.HORSE, SettlementContent.postHorse, SettlementContent.travelerHorse)) {
				var renderer = event.getRenderer(type);
				if (renderer instanceof HorseRenderer horse)
					horse.addLayer(new ShoesLayer(horse));
			}
		}
	}

	private static final class ShoesLayer extends RenderLayer<Horse, HorseModel<Horse>> {
		private static final ResourceLocation IRON = new ResourceLocation("mythology_olenchik", "textures/entities/horseshoe_iron.png");
		private final ModelPart model;

		ShoesLayer(HorseRenderer parent) {
			super(parent);
			MeshDefinition mesh = new MeshDefinition();
			mesh.getRoot().addOrReplaceChild("shoe", CubeListBuilder.create().texOffs(0, 0)
					.addBox(-2.18F, 0, -2.18F, 4.36F, .65F, .85F)
					.texOffs(0, 3).addBox(-2.18F, 0, -1.33F, .82F, .65F, 3.20F)
					.texOffs(0, 3).addBox(1.36F, 0, -1.33F, .82F, .65F, 3.20F), PartPose.ZERO);
			model = LayerDefinition.create(mesh, 16, 16).bakeRoot();
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, Horse horse, float limb, float step, float pt,
				float age, float yaw, float pitch) {
			if (horse.isBaby() || !HorseShoes.fitted(horse))
				return;
			var parent = getParentModel();
			hoof(pose, buffers, light, parent.leftFrontLeg, -1, .1F);
			hoof(pose, buffers, light, parent.rightFrontLeg, 1, .1F);
			hoof(pose, buffers, light, parent.leftHindLeg, -1, 1);
			hoof(pose, buffers, light, parent.rightHindLeg, 1, 1);
		}

		private void hoof(PoseStack pose, MultiBufferSource buffers, int light, ModelPart leg, float x, float z) {
			pose.pushPose();
			leg.translateAndRotate(pose);
			pose.translate(x / 16F, 9.60F / 16F, z / 16F);
			model.render(pose, buffers.getBuffer(RenderType.entityCutout(IRON)), light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
	}
}

