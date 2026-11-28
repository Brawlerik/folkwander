package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.client.model.SettlerAnim;
import net.mcreator.mythologyolenchik.client.model.SettlerModel;
import net.mcreator.mythologyolenchik.settlement.Profession;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

/**
 * Коваль за ковадлом: лівою рукою кладе на ковадло заготовку (меч, сокиру, сапу, лопату, кайло чи ножиці — щодня
 * своє), а тоді б'є по ній молотом. Заготовка розпечена (жевріє й потроху холоне), на кожен удар — іскри й дзенькіт,
 * саме тоді, коли молот опускається.
 */
public final class SmithWork {
	private static final Item[] PIECES = {Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_HOE, Items.IRON_SHOVEL, Items.IRON_PICKAXE, Items.SHEARS};

	private SmithWork() {
	}

	static boolean active(SettlerEntity e) {
		Profession p = e.profession();
		return e.activity() == SettlerEntity.WORK && (p == Profession.SMITH || p == Profession.GYPSY && !e.female()) && !e.ghost() && !e.corpse();
	}

	static ItemStack piece(SettlerEntity e) {
		long day = e.level().getDayTime() / 24000;
		return new ItemStack(PIECES[(int) Math.floorMod(e.getId() * 7L + day, PIECES.length)]);
	}

	/** Найближче ковадло (перевіряє раз на секунду). */
	static BlockPos anvil(SettlerEntity e, SettlerAnim st) {
		if (e.tickCount - st.anvilChecked < 20 && e.tickCount >= st.anvilChecked)
			return st.anvil;
		st.anvilChecked = e.tickCount;
		st.anvil = null;
		BlockPos me = e.blockPosition();
		double best = 9;
		Level l = e.level();
		for (BlockPos p : BlockPos.betweenClosed(me.offset(-2, -1, -2), me.offset(2, 0, 2)))
			if (l.getBlockState(p).getBlock() instanceof AnvilBlock) {
				double d = p.getCenter().distanceToSqr(e.position());
				if (d < best) {
					best = d;
					st.anvil = p.immutable();
				}
			}
		return st.anvil;
	}

	/** Заготовка на ковадлі, іскри й дзенькіт. pose — у точці істоти (як у EntityRenderer.render). */
	static void render(SettlerEntity e, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		if (!active(e))
			return;
		SettlerAnim st = SettlerAnim.of(e);
		float a = e.actAge(e.tickCount + pt);
		BlockPos anvil = anvil(e, st);
		double ex = Mth.lerp(pt, e.xo, e.getX()), ey = Mth.lerp(pt, e.yo, e.getY()), ez = Mth.lerp(pt, e.zo, e.getZ());
		Vec3 at;
		float yaw = 0;
		if (anvil != null) {
			BlockState s = e.level().getBlockState(anvil);
			at = new Vec3(anvil.getX() + 0.5, anvil.getY() + 1.0, anvil.getZ() + 0.5);
			// довга вісь ковадла — поперек його «facing»
			if (s.hasProperty(AnvilBlock.FACING))
				yaw = s.getValue(AnvilBlock.FACING).getAxis() == Direction.Axis.X ? 90 : 0;
		} else {
			Vec3 look = Vec3.directionFromRotation(0, e.yBodyRot);
			at = new Vec3(ex + look.x * 0.75, ey + 0.8, ez + look.z * 0.75);
		}
		// удар молота
		int n = SettlerAnim.strike(a);
		if (n != Integer.MIN_VALUE && n > st.lastStrike) {
			if (st.lastStrike != Integer.MIN_VALUE && n - st.lastStrike < 3)
				sparks(e.level(), at);
			st.lastStrike = n;
		} else if (n < st.lastStrike)
			st.lastStrike = n;
		if (anvil == null || a < SettlerAnim.PLACE)
			return;
		// заготовка: лежить на ковадлі, коваль потроху посуває її
		float heat = Mth.clamp(1 - (a - SettlerAnim.PLACE) / 1200F, 0.35F, 1);
		float slide = 0.07F * Mth.sin((a - SettlerAnim.PLACE) * 0.015F);
		pose.pushPose();
		pose.translate(at.x - ex, at.y - ey + 0.012, at.z - ez);
		pose.mulPose(Axis.YP.rotationDegrees(yaw + 45));
		pose.translate(slide, 0, slide);
		pose.mulPose(Axis.XP.rotationDegrees(90));
		pose.scale(0.62F, 0.62F, 0.62F);
		pose.translate(-0.5, -0.5, -0.5);
		int lit = heat > 0.55F ? LightTexture.pack(15, 15) : light;
		drawItem(piece(e), e.level(), pose, buffers, lit, 1, Mth.lerp(heat, 1, 0.55F), Mth.lerp(heat, 1, 0.3F));
		pose.popPose();
	}

	/** Предмет з кольором (розпечене залізо — помаранчеве). */
	private static void drawItem(ItemStack stack, Level l, PoseStack pose, MultiBufferSource buffers, int light, float r, float g, float b) {
		BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, l, null, 0);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
		RandomSource rnd = RandomSource.create(42);
		for (Direction d : Direction.values())
			for (BakedQuad q : model.getQuads(null, d, rnd))
				vc.putBulkData(pose.last(), q, r, g, b, light, OverlayTexture.NO_OVERLAY);
		for (BakedQuad q : model.getQuads(null, null, rnd))
			vc.putBulkData(pose.last(), q, r, g, b, light, OverlayTexture.NO_OVERLAY);
	}

	private static void sparks(Level l, Vec3 at) {
		RandomSource r = l.random;
		if (r.nextInt(3) != 0)
			l.addParticle(ParticleTypes.LAVA, at.x, at.y + 0.05, at.z, 0, 0, 0);
		for (int i = 0; i < 4; i++)
			l.addParticle(ParticleTypes.CRIT, at.x, at.y + 0.05, at.z, (r.nextFloat() - 0.5F) * 0.5F, 0.15F + r.nextFloat() * 0.25F, (r.nextFloat() - 0.5F) * 0.5F);
		for (int i = 0; i < 2; i++)
			l.addParticle(ParticleTypes.SMALL_FLAME, at.x, at.y + 0.04, at.z, (r.nextFloat() - 0.5F) * 0.06F, 0.02F + r.nextFloat() * 0.03F, (r.nextFloat() - 0.5F) * 0.06F);
		l.playLocalSound(at.x, at.y, at.z, SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.16F, 1.2F + r.nextFloat() * 0.35F, false);
	}

	/** Поки кладе — заготовка в лівій руці. */
	static final class HandLayer extends RenderLayer<SettlerEntity, SettlerModel> {
		HandLayer(RenderLayerParent<SettlerEntity, SettlerModel> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, SettlerEntity e, float limb, float amount, float pt, float age, float yaw, float pitch) {
			if (!active(e) || e.actAge(age) >= SettlerAnim.PLACE || SettlerAnim.of(e).anvil == null)
				return;
			pose.pushPose();
			getParentModel().translateToHand(HumanoidArm.LEFT, pose);
			pose.mulPose(Axis.XP.rotationDegrees(-90));
			pose.mulPose(Axis.YP.rotationDegrees(180));
			pose.translate(-1 / 16F, 0.125F, -0.625F);
			Minecraft.getInstance().getItemRenderer().renderStatic(e, piece(e), ItemDisplayContext.THIRD_PERSON_LEFT_HAND, true, pose, buffers, e.level(), light,
					OverlayTexture.NO_OVERLAY, e.getId());
			pose.popPose();
		}
	}
}
