package net.mcreator.mythologyolenchik.client.renderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.mythologyolenchik.settlement.GiantBody;
import net.mcreator.mythologyolenchik.settlement.SleepingGiants;
import net.mcreator.mythologyolenchik.settlement.WalkingGiant;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Велетень з блоків. Малює ті самі блоки, з яких складався пагорб (GiantBody), — кожну частину тіла повернуто
 * навколо її суглоба. На початку підйому картинка точно збігається з пагорбом, тоді велетень розплющує очі,
 * позіхає, сідає, впираючись руками, підтягує ноги й устає. Лягаючи — той самий рух навпаки.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WalkingGiantRenderer extends EntityRenderer<WalkingGiant> {
	private static final BlockState EYE = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
	private static final BlockState DARK = Blocks.BLACKSTONE.defaultBlockState();
	private final BlockRenderDispatcher blocks;
	private final Map<GiantBody, List<Cell>[]> surfaces = new WeakHashMap<>();

	private record Cell(BlockPos pos, BlockState state, boolean eye, boolean inner) {}

	public WalkingGiantRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.blocks = context.getBlockRenderDispatcher();
		shadowRadius = 0;
	}

	@SubscribeEvent
	public static void register(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(SleepingGiants.entity, WalkingGiantRenderer::new);
	}

	@Override public ResourceLocation getTextureLocation(WalkingGiant giant) { return InventoryMenu.BLOCK_ATLAS; }

	@Override public boolean shouldShowName(WalkingGiant giant) { return false; }

	/** Лише зовнішні клітинки кожної частини (і ті, що торкаються іншої частини — вони відкриваються на згинах). */
	@SuppressWarnings("unchecked")
	private List<Cell>[] surface(GiantBody body) {
		return surfaces.computeIfAbsent(body, b -> {
			List<Cell>[] out = new List[GiantBody.PARTS];
			for (int i = 0; i < out.length; i++)
				out[i] = new ArrayList<>();
			for (var e : b.blocks.entrySet()) {
				var pos = e.getKey();
				int part = b.part.get(pos);
				boolean outer = false, inner = false;
				for (Direction d : Direction.values()) {
					Integer other = b.part.get(pos.relative(d));
					if (other == null || other != part)
						outer = true;
					if (other != null && (part == GiantBody.HEAD && other == GiantBody.JAW || part == GiantBody.JAW && other == GiantBody.HEAD))
						inner = true;
				}
				if (outer)
					out[part].add(new Cell(pos, e.getValue(), b.feature.get(pos) == GiantBody.EYE, inner));
			}
			return out;
		});
	}

	private static float smooth(float v) {
		v = Mth.clamp(v, 0, 1);
		return v * v * (3 - 2 * v);
	}

	@Override public void render(WalkingGiant giant, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		if (giant.bed().equals(BlockPos.ZERO))
			return;
		GiantBody body = giant.body();
		float age = giant.tickCount + partial;
		float t = Mth.clamp(giant.wakeTicks() / (float) WalkingGiant.RISE, 0, 1);
		float sit = smooth((t - .12F) / .46F), stand = smooth((t - .5F) / .5F);
		GiantBody.Pose sleep = body.sleep, up = body.standing();
		GiantBody.Pose p = GiantBody.Pose.lerp(sleep, up, sit);
		// ноги рухаються другою хвилею: спершу сів, тоді підтягнув і став
		float walk = Math.min(1, giant.walkAnimation.speed(partial)) * stand;
		float phase = giant.walkAnimation.position(partial) * .32F;
		for (int s = 0; s < 2; s++) {
			float stride = Mth.sin(phase + s * Mth.PI) * walk;
			p.legX[s] = Mth.lerp(stand, sleep.legX[s], up.legX[s]) + stride * .38F;
			p.legY[s] = Mth.lerp(stand, sleep.legY[s], up.legY[s]);
			p.knee[s] = Mth.lerp(stand, sleep.knee[s], up.knee[s]) + Mth.sin(stand * Mth.PI) * 1.1F + Math.max(0, -stride) * .5F;
			// поки сідає — впирається руками в землю
			p.armX[s] += Mth.sin(sit * Mth.PI) * .55F - stride * .32F;
			p.elbow[s] -= Mth.sin(sit * Mth.PI) * .25F;
		}
		p.torso += Mth.sin(age * .04F) * .015F * stand + walk * .05F;
		p.headTurn += Mth.sin(age * .017F) * .12F * stand;
		float yawn = t > .02F && t < .34F ? Mth.sin((t - .02F) / .32F * Mth.PI) : 0;
		float mumble = (float) Math.pow(Math.max(0, Mth.sin(age * .043F + giant.getId())), 8) * .5F * stand;
		p.jaw = Math.max(yawn * .55F, Math.max(mumble, giant.hurtTime / 10F * .45F));
		// поки лежить — висота пози сну, далі — щоб ноги не йшли під землю
		p.lift = Math.max(p.lift, body.lift(p)) - Math.abs(Mth.cos(phase)) * walk * .35F;
		Matrix4f[] now = body.matrices(p), rest = body.matrices(sleep);
		boolean open = p.jaw > .06F;
		boolean eyes = t > .04F && Math.floorMod((int) age + giant.getId() * 13, 113) > 4;

		pose.pushPose();
		float bodyYaw = Mth.rotLerp(partial, giant.yBodyRotO, giant.yBodyRot);
		pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
		var stand0 = body.standCell();
		pose.translate(-stand0.getX() - .5F, -1, -stand0.getZ() - .5F);
		var cells = surface(body);
		for (int part = 0; part < GiantBody.PARTS; part++) {
			if (part == GiantBody.EXTRA && t > .22F)
				continue;
			Matrix4f move = new Matrix4f(now[part]).mul(new Matrix4f(rest[part]).invert());
			pose.pushPose();
			pose.last().pose().mul(move);
			pose.last().normal().mul(new Matrix3f(move));
			for (Cell c : cells[part]) {
				BlockState state = c.eye && eyes ? EYE : c.inner && open ? DARK : c.state;
				pose.pushPose();
				pose.translate(c.pos.getX(), c.pos.getY(), c.pos.getZ());
				blocks.renderSingleBlock(state, pose, buffers, c.eye && eyes ? 0xF000F0 : light, OverlayTexture.NO_OVERLAY);
				pose.popPose();
			}
			pose.popPose();
		}
		pose.popPose();
		shadowRadius = 4 * stand;
		super.render(giant, yaw, partial, pose, buffers, light);
	}
}
