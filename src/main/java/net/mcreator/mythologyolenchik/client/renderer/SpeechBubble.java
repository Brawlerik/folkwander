package net.mcreator.mythologyolenchik.client.renderer;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

/**
 * Репліка жителя над головою: світла «хмаринка» з хвостиком до мовця. Слова з'являються в тому темпі, в якому він їх
 * вимовляє (і рот рухається в такт), рядки не скачуть — кожен стоїть там, де стоятиме дописаним.
 */
public final class SpeechBubble {
	private static final int WIDTH = 150, LINE = 10, PAD = 3;
	private static final int PAPER = 0xEEF3EAD6, EDGE = 0xFF6B5536, INK = 0xFF2B1D10;

	private SpeechBubble() {
	}

	public static void render(SettlerEntity e, float partial, PoseStack pose, MultiBufferSource buffers, EntityRenderDispatcher dispatcher, Font font) {
		String text = e.speech();
		if (text.isEmpty() || dispatcher.distanceToSqr(e) > 24 * 24)
			return;
		float said = e.speechAge(e.tickCount + partial) / SettlerEntity.TICKS_PER_CHAR;
		int shown = Mth.clamp((int) Math.ceil(said), 1, text.length());
		List<String> lines = new ArrayList<>();
		for (FormattedText ft : font.getSplitter().splitLines(text, WIDTH, Style.EMPTY))
			lines.add(ft.getString());
		if (lines.isEmpty())
			return;
		int w = 0;
		for (String l : lines)
			w = Math.max(w, font.width(l));
		int light = LightTexture.FULL_BRIGHT;
		// крізь вікно: якщо від ока до мовця лише повітря й скло — репліку видно, хоч стіна над вікном її й затуляє
		boolean through = window(e, partial, dispatcher.camera.getPosition());
		pose.pushPose();
		pose.translate(0, e.getBbHeight() + (e.shouldShowName() ? 0.85F : 0.6F), 0);
		pose.mulPose(dispatcher.cameraOrientation());
		pose.scale(-0.025F, -0.025F, 0.025F);
		Matrix4f m = pose.last().pose();
		float tail = 4, x0 = -w / 2F - PAD, x1 = w / 2F + PAD, yBot = -tail, yTop = yBot - lines.size() * LINE - PAD * 2 + 2;
		VertexConsumer bg = buffers.getBuffer(through ? RenderType.textBackgroundSeeThrough() : RenderType.textBackground());
		// облямівка (трохи більша й далі), папір, хвостик сходинками
		rect(bg, m, x0 - 1, yTop - 1, x1 + 1, yBot + 1, 0.04F, EDGE, light);
		rect(bg, m, -4, yBot, 4, yBot + 1.5F, 0.04F, EDGE, light);
		rect(bg, m, -3, yBot + 1.5F, 3, yBot + 3, 0.04F, EDGE, light);
		rect(bg, m, -2, yBot + 3, 2, yBot + 4.5F, 0.04F, EDGE, light);
		rect(bg, m, x0, yTop, x1, yBot, 0.02F, PAPER, light);
		rect(bg, m, -3, yBot - 0.5F, 3, yBot + 1, 0.02F, PAPER, light);
		rect(bg, m, -2, yBot + 1, 2, yBot + 2.5F, 0.02F, PAPER, light);
		rect(bg, m, -1, yBot + 2.5F, 1, yBot + 3.5F, 0.02F, PAPER, light);
		int count = 0;
		float ty = yTop + PAD;
		for (String l : lines) {
			int n = Mth.clamp(shown - count, 0, l.length());
			count += l.length() + 1;
			if (n > 0)
				font.drawInBatch(l.substring(0, n), -font.width(l) / 2F, ty, INK, false, m, buffers, through ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, 0, light);
			ty += LINE;
		}
		pose.popPose();
	}

	/** Чи бачить камера мовця крізь вікно (на шляху — тільки прозоре: скло, повітря, огорожа). Крізь стіну — ні. */
	private static boolean window(SettlerEntity e, float partial, Vec3 cam) {
		Level lv = e.level();
		Vec3 to = e.getEyePosition(partial);
		Vec3 d = to.subtract(cam);
		double len = d.length();
		if (len < 0.5)
			return false;
		BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
		BlockPos camAt = BlockPos.containing(cam), last = null;
		boolean glass = false;
		for (double t = 0.2; t < len - 0.3; t += 0.2) {
			Vec3 p = cam.add(d.scale(t / len));
			mp.set(p.x, p.y, p.z);
			if (mp.equals(camAt) || mp.equals(last))
				continue;
			last = mp.immutable();
			var st = lv.getBlockState(mp);
			if (st.isAir())
				continue;
			if (st.canOcclude() || st.isSolidRender(lv, mp))
				return false;
			glass = true;
		}
		if (glass)
			return true;
		// крізь відчинені двері: мовець під стелею — без цього стіна над дверима сховала б репліку
		BlockPos head = BlockPos.containing(to);
		for (int i = 1; i <= 3; i++)
			if (lv.getBlockState(head.above(i)).canOcclude())
				return true;
		return false;
	}

	/** Прямокутник з обох боків (щоб видно було і зі спини в дзеркалі камери). */
	private static void rect(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, int argb, int light) {
		int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
		vc.vertex(m, x0, y0, z).color(r, g, b, a).uv2(light).endVertex();
		vc.vertex(m, x0, y1, z).color(r, g, b, a).uv2(light).endVertex();
		vc.vertex(m, x1, y1, z).color(r, g, b, a).uv2(light).endVertex();
		vc.vertex(m, x1, y0, z).color(r, g, b, a).uv2(light).endVertex();
		vc.vertex(m, x1, y0, z).color(r, g, b, a).uv2(light).endVertex();
		vc.vertex(m, x1, y1, z).color(r, g, b, a).uv2(light).endVertex();
		vc.vertex(m, x0, y1, z).color(r, g, b, a).uv2(light).endVertex();
		vc.vertex(m, x0, y0, z).color(r, g, b, a).uv2(light).endVertex();
	}
}
