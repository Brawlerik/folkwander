package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.SkryniaBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Кришка скрині, що відкривається на завісах; посуд на полицях мисника. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ChestRenderers implements BlockEntityRenderer<SkryniaBlockEntity> {
	static final ResourceLocation LID = new ResourceLocation("mythology_olenchik", "block/skrynia_lid");

	@SubscribeEvent
	public static void models(ModelEvent.RegisterAdditional event) {
		event.register(LID);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(DecorBlocks.SKRYNIA_ENTITY, c -> new ChestRenderers());
	}

	@Override
	public void render(SkryniaBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		var st = be.getBlockState();
		if (!st.hasProperty(HorizontalDirectionalBlock.FACING))
			return;
		pose.pushPose();
		pose.translate(.5, 0, .5);
		pose.mulPose(Axis.YP.rotationDegrees(180 - st.getValue(HorizontalDirectionalBlock.FACING).toYRot()));
		pose.translate(-.5, 0, -.5);
		if (be.shelf())
			shelves(be, pose, buf, light, overlay);
		else
			lid(be, pt, pose, buf, light, overlay);
		pose.popPose();
	}

	private void lid(SkryniaBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		var mm = Minecraft.getInstance().getModelManager();
		var m = mm.getModel(LID);
		if (m == mm.getMissingModel())
			return;
		float a = Mth.lerp(pt, be.lidO, be.lid);
		a = 1 - (1 - a) * (1 - a) * (1 - a); // швидко зрушує, м'яко зупиняється
		// завіси — задній верхній край (z 13.5, y 9)
		pose.translate(0, 9 / 16.0, 13.5 / 16.0);
		pose.mulPose(Axis.XP.rotationDegrees(-a * 100));
		pose.translate(0, -9 / 16.0, -13.5 / 16.0);
		Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buf.getBuffer(RenderType.cutout()), be.getBlockState(), m, 1, 1, 1, light, overlay, ModelData.EMPTY,
				RenderType.cutout());
	}

	/** Три полиці (y 2, 8, 14 пікселів) по три місця. */
	private void shelves(SkryniaBlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		var ir = Minecraft.getInstance().getItemRenderer();
		for (int i = 0; i < 9; i++) {
			ItemStack s = be.shown(i);
			if (s.isEmpty())
				continue;
			int row = i / 3, col = i % 3;
			boolean block = s.getItem() instanceof BlockItem;
			pose.pushPose();
			pose.translate((3 + col * 5) / 16.0, (2 + row * 6) / 16.0 + .155, 13 / 16.0);
			pose.mulPose(Axis.YP.rotationDegrees(180));
			float k = block ? .55F : .3F;
			pose.scale(k, k, k);
			ir.renderStatic(s, ItemDisplayContext.FIXED, light, overlay, pose, buf, be.getLevel(), (int) be.getBlockPos().asLong() + i);
			if (s.getCount() > 1 && !block) { // кілька однакових — другий трохи позаду
				pose.translate(.25, 0, .35);
				ir.renderStatic(s, ItemDisplayContext.FIXED, light, overlay, pose, buf, be.getLevel(), (int) be.getBlockPos().asLong() + i + 31);
			}
			pose.popPose();
		}
	}
}
