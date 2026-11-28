package net.mcreator.mythologyolenchik.client;

import net.mcreator.mythologyolenchik.forest.ForestNet;
import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraft.sounds.SoundSource;
import net.mcreator.mythologyolenchik.forest.ForestClimate;


import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.level.material.FogType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.util.Mth;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.Minecraft;

import com.mojang.blaze3d.shaders.FogShape;

/**
 * Туман прихованих лісів. Густішає плавно з глибиною лісу, а чари лісовика (омана)
 * стягують його ще ближче. Колір — сірувато-зелена імла тієї ж яскравості, що й ванільний
 * туман, тож уночі ліс темний, а не світиться.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForestFog {
	/** Сила омани від сервера, 0..1 (оновлює пакет рушія омани). */
	public static volatile float illusion;
	private static volatile float clear;
	private static boolean hushed;
	private static float clearCur;
	private static float cur, prev, masterMix, illusionCur;

	private ForestFog() {
	}

	public static void apply(ForestNet.State s) {
		if (s.hush() && !hushed) {
			var sounds = Minecraft.getInstance().getSoundManager();
			sounds.stop(ForestContent.hiddenLoop.getLocation(), SoundSource.AMBIENT);
			sounds.stop(ForestContent.masterLoop.getLocation(), SoundSource.AMBIENT);
			sounds.stop(ForestContent.masterMusic.getLocation(), SoundSource.MUSIC);
		}
		hushed = s.hush();
		illusion = s.illusion();
		clear = s.clear();
	}

	@SubscribeEvent
	public static void tick(TickEvent.ClientTickEvent e) {
		if (e.phase != TickEvent.Phase.END)
			return;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		prev = cur;
		if (p == null || mc.level == null) {
			cur = 0;
			illusion = 0;
			clear = clearCur = 0;
			hushed = false;
			return;
		}
		int in = 0, master = 0, n = 0;
		BlockPos c = p.blockPosition();
		for (int i = -1; i < 8; i++) {
			BlockPos q = i < 0 ? c : c.offset((int) (Math.cos(i * Math.PI / 4) * 14), 0, (int) (Math.sin(i * Math.PI / 4) * 14));
			Holder<Biome> b = mc.level.getBiome(q);
			int w = i < 0 ? 3 : 1;
			n += w;
			if (b.is(ForestClimate.MASTER)) {
				in += w;
				master += w;
			} else if (b.is(ForestClimate.HIDDEN))
				in += w;
		}
		float target = in / (float) n;
		cur += (target - cur) * 0.025F;
		if (in > 0)
			masterMix += ((master / (float) in) - masterMix) * 0.05F;
		illusionCur += (illusion - illusionCur) * 0.04F;
		clearCur += (clear - clearCur) * .12F;
	}

	@SubscribeEvent
	public static void quiet(PlaySoundEvent event) {
		var sound = event.getSound();
		if (!hushed || sound == null) return;
		String name = sound.getLocation().getPath();
		if (sound.getSource() == SoundSource.NEUTRAL || sound.getSource() == SoundSource.MUSIC
				|| sound.getSource() == SoundSource.AMBIENT && !(name.equals("forest.hush") || name.equals("forest.steps")
				|| name.equals("forest.creak") || name.equals("forest.master_voice")))
			event.setSound(null);
	}

	private static float strength(float pt) {
		return Mth.clamp(Mth.lerp(pt, prev, cur), 0, 1);
	}

	@SubscribeEvent
	public static void fog(ViewportEvent.RenderFog e) {
		if (e.getType() != FogType.NONE)
			return;
		float k = strength((float) e.getPartialTick());
		if (k < 0.002F)
			return;
		float far0 = e.getFarPlaneDistance(), near0 = e.getNearPlaneDistance();
		float dense = Mth.lerp(masterMix, 35F, 25F);
		dense = Mth.lerp(illusionCur, dense, 11F);
		dense = Mth.lerp(clearCur, dense, e.getFarPlaneDistance());
		float smooth = k * k * (3 - 2 * k);
		if (e.getMode() == FogRenderer.FogMode.FOG_TERRAIN) {
			float far = Math.min(far0, Mth.lerp(smooth, far0, dense));
			e.setFarPlaneDistance(far);
			e.setNearPlaneDistance(Math.min(near0, Mth.lerp(smooth, near0, -far * 0.15F)));
			if (smooth > 0.5F)
				e.setFogShape(FogShape.SPHERE);
		} else {
			e.setFarPlaneDistance(Mth.lerp(smooth * 0.75F, far0, dense * 1.6F));
			e.setNearPlaneDistance(0);
		}
		e.setCanceled(true);
	}

	@SubscribeEvent
	public static void color(ViewportEvent.ComputeFogColor e) {
		float k = strength((float) e.getPartialTick());
		if (k < 0.002F)
			return;
		float r = e.getRed(), g = e.getGreen(), b = e.getBlue();
		float lum = 0.3F * r + 0.59F * g + 0.11F * b;
		float tr = lum * Mth.lerp(masterMix, 0.96F, 0.9F), tg = lum * Mth.lerp(masterMix, 1.03F, 1.02F), tb = lum * Mth.lerp(masterMix, 0.97F, 0.95F);
		float m = k * 0.72F;
		e.setRed(Mth.lerp(m, r, tr));
		e.setGreen(Mth.lerp(m, g, tg));
		e.setBlue(Mth.lerp(m, b, tb));
	}
}
