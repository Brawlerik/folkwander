package net.mcreator.mythologyolenchik.tool;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Клієнтська половина вервечки: фізика маятника для власного гравця й малювання нитки.
 * Нитка — обмеження довжини: коли гравець далі за довжину, радіальна швидкість назовні гаситься,
 * а гравця м'яко повертає на коло; гравітація лишається ванільною — тому розгойдування природне.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT)
public final class SpiderLineState {
	private static Vec3 anchor;
	private static BlockPos block;
	private static double length;
	private static boolean reeling;
	private static int idle, age;

	private SpiderLineState() {
	}

	static boolean active() {
		return anchor != null;
	}

	static void throwLine(Level level, Player p) {
		Vec3 at = SpiderLine.aim(level, p);
		if (at == null)
			return;
		BlockPos pos = BlockPos.containing(at.subtract(p.getLookAngle().scale(.01)));
		if (level.getBlockState(pos).isAir())
			pos = BlockPos.containing(at.add(p.getLookAngle().scale(.05)));
		anchor = at;
		block = pos;
		length = at.distanceTo(hands(p, 1));
		idle = 0;
		age = 0;
	}

	static void reel() {
		reeling = true;
	}

	private static void drop() {
		if (anchor != null)
			net.mcreator.mythologyolenchik.quest.Quests.CHANNEL.sendToServer(new SpiderLine.Release());
		anchor = null;
		block = null;
	}

	private static Vec3 hands(Player p, float partial) {
		return p.getPosition(partial).add(0, 1.0, 0);
	}

	@SubscribeEvent
	public static void tick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.START || !(event.player instanceof LocalPlayer p) || anchor == null)
			return;
		Minecraft mc = Minecraft.getInstance();
		boolean holding = p.getMainHandItem().is(SpiderLine.ITEM) || p.getOffhandItem().is(SpiderLine.ITEM);
		if (!holding || p.isPassenger() || !p.isAlive() || p.level().getBlockState(block).isAir()) {
			drop();
			return;
		}
		age++;
		boolean pull = reeling && p.isUsingItem();
		reeling = false;
		idle = p.onGround() && !pull ? idle + 1 : 0;
		if (idle > 30) {
			drop();
			return;
		}
		// стрибок у повітрі — відпустити з поштовхом
		if (age > 4 && !p.onGround() && mc.options.keyJump.isDown() && !p.isUsingItem()) {
			Vec3 v = p.getDeltaMovement();
			Vec3 to = anchor.subtract(hands(p, 1)).normalize();
			p.setDeltaMovement(v.x + to.x * .15, Math.max(v.y, 0) + .48, v.z + to.z * .15);
			drop();
			return;
		}
		Vec3 h = hands(p, 1);
		double d = h.distanceTo(anchor);
		if (pull)
			length = Math.max(1.1, Math.min(length, d) - .32);
		else if (p.isShiftKeyDown())
			length = Math.min(SpiderLine.RING_REACH + 8, length + .2);
		Vec3 v = p.getDeltaMovement();
		Vec3 n = h.subtract(anchor).scale(1 / Math.max(d, 1e-4));
		if (d > length) {
			double out = v.dot(n);
			if (out > 0)
				v = v.subtract(n.scale(out));
			v = v.subtract(n.scale(Math.min(.6, (d - length) * .35)));
		}
		if (pull && d > 1.3)
			v = v.subtract(n.scale(.09));
		if (!p.onGround())
			v = v.scale(.995);
		p.setDeltaMovement(v);
		p.fallDistance = 0;
	}

	@SubscribeEvent
	public static void render(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || anchor == null)
			return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null)
			return;
		float partial = event.getPartialTick();
		Vec3 cam = event.getCamera().getPosition();
		float yaw = Mth.lerp(partial, mc.player.yBodyRotO, mc.player.yBodyRot) * Mth.DEG_TO_RAD;
		boolean first = mc.options.getCameraType().isFirstPerson();
		Vec3 from = hands(mc.player, partial).add(first ? -Mth.cos(yaw) * .35 : -Mth.cos(yaw) * .4, first ? .35 : .05, first ? -Mth.sin(yaw) * .35 : -Mth.sin(yaw) * .4);
		PoseStack pose = event.getPoseStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		VertexConsumer lines = buffers.getBuffer(RenderType.lines());
		Matrix4f m = pose.last().pose();
		Matrix3f nm = pose.last().normal();
		double d = from.distanceTo(anchor), sag = Math.max(0, length - d) * .5 + .05 * d;
		int seg = 12;
		Vec3 prev = from;
		for (int i = 1; i <= seg; i++) {
			double t = i / (double) seg;
			Vec3 q = from.lerp(anchor, t).subtract(0, sag * 4 * t * (1 - t), 0);
			Vec3 dir = q.subtract(prev).normalize();
			lines.vertex(m, (float) prev.x, (float) prev.y, (float) prev.z).color(232, 232, 220, 230).normal(nm, (float) dir.x, (float) dir.y, (float) dir.z).endVertex();
			lines.vertex(m, (float) q.x, (float) q.y, (float) q.z).color(232, 232, 220, 230).normal(nm, (float) dir.x, (float) dir.y, (float) dir.z).endVertex();
			prev = q;
		}
		buffers.endBatch(RenderType.lines());
		pose.popPose();
	}
}
