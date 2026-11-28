package net.mcreator.mythologyolenchik.client;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.settlement.Roads;
import net.mcreator.mythologyolenchik.MythologyOlenchikMod;

import javax.imageio.ImageIO;

import java.nio.file.Path;
import java.nio.file.Files;
import java.awt.image.BufferedImage;
import java.awt.Polygon;
import java.awt.Graphics2D;
import java.awt.Color;

/**
 * Інструмент розробника: якщо в теці запуску лежить olenchik_scan.txt (рядок 1 — тека світу, рядок 2 — необов'язково «x z»,
 * звідки шукати місто), гра сама відкриває той світ, знаходить найближче місто, генерує довкола нього чанки й зберігає в
 * olenchik_scan/ мапу згори та дві ізометрії. Без файла — нічого не робить.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class CityScan {
	private static final Path TRIGGER = Path.of("olenchik_scan.txt");
	private static boolean opened;

	@SubscribeEvent
	public static void title(ScreenEvent.Init.Post ev) {
		if (opened || !(ev.getScreen() instanceof TitleScreen) || !Files.exists(TRIGGER))
			return;
		opened = true;
		try {
			String world = Files.readAllLines(TRIGGER).get(0).trim();
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> mc.createWorldOpenFlows().loadLevel(ev.getScreen(), world));
		} catch (Exception e) {
			MythologyOlenchikMod.LOGGER.error("[olenchik scan] не відкрив світ", e);
		}
	}

	@SubscribeEvent
	public static void join(PlayerEvent.PlayerLoggedInEvent ev) {
		if (!Files.exists(TRIGGER) || !(ev.getEntity() instanceof ServerPlayer sp))
			return;
		try {
			java.util.List<String> lines = Files.readAllLines(TRIGGER);
			BlockPos from = sp.blockPosition();
			if (lines.size() > 1 && !lines.get(1).isBlank()) {
				String[] p = lines.get(1).trim().split("\\s+");
				from = new BlockPos(Integer.parseInt(p[0]), 64, Integer.parseInt(p[1]));
			}
			int half = lines.size() > 2 ? Integer.parseInt(lines.get(2).trim()) : 150;
			ServerLevel l = sp.serverLevel();
			BlockPos c = Roads.findCity(l, from);
			Path out = Path.of("olenchik_scan");
			Files.createDirectories(out);
			if (c == null) {
				Files.writeString(out.resolve("done.txt"), "no city near " + from);
				return;
			}
			long t0 = System.currentTimeMillis();
			int x0 = c.getX() - half, z0 = c.getZ() - half, n = 2 * half + 1;
			for (int cx = (x0 >> 4) - 1; cx <= ((x0 + n) >> 4) + 1; cx++)
				for (int cz = (z0 >> 4) - 1; cz <= ((z0 + n) >> 4) + 1; cz++)
					l.getChunk(cx, cz);
			int y0 = c.getY() - 12, y1 = c.getY() + 36, ny = y1 - y0 + 1;
			// колір кожного блока (0 — повітря)
			int[][][] col = new int[n][n][ny];
			int[][] top = new int[n][n];
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			for (int i = 0; i < n; i++)
				for (int k = 0; k < n; k++) {
					top[i][k] = -1;
					for (int j = 0; j < ny; j++) {
						BlockState s = l.getBlockState(m.set(x0 + i, y0 + j, z0 + k));
						if (s.isAir())
							continue;
						MapColor mc = s.getMapColor(l, m);
						int rgb = mc == MapColor.NONE ? 0xFFFFFF : mc.col;
						if (!s.getFluidState().isEmpty() && s.getFluidState().isSource())
							rgb = 0x3355DD;
						col[i][k][j] = rgb | 0xFF000000;
						top[i][k] = j;
					}
				}
			// згори: 3 пікселі на блок, тінь за висотою північного сусіда
			int S = 3;
			BufferedImage img = new BufferedImage(n * S, n * S, BufferedImage.TYPE_INT_RGB);
			for (int i = 0; i < n; i++)
				for (int k = 0; k < n; k++) {
					int j = top[i][k];
					int rgb = j < 0 ? 0 : col[i][k][j] & 0xFFFFFF;
					int north = k > 0 ? top[i][k - 1] : j;
					double f = j > north ? 1.15 : j < north ? 0.75 : 0.95;
					rgb = shade(rgb, f);
					for (int a = 0; a < S; a++)
						for (int b = 0; b < S; b++)
							img.setRGB(i * S + a, k * S + b, rgb);
				}
			// сітка кожні 16 блоків — щоб рахувати відстані
			for (int i = 0; i < n; i++)
				for (int k = 0; k < n; k++)
					if ((x0 + i) % 16 == 0 && k % 2 == 0 || (z0 + k) % 16 == 0 && i % 2 == 0)
						img.setRGB(i * S, k * S, 0xFF00FF);
			ImageIO.write(img, "png", out.resolve("top.png").toFile());
			iso(col, n, ny, false, out.resolve("iso_se.png"));
			iso(col, n, ny, true, out.resolve("iso_nw.png"));
			// місто з'являється в SettlementData, коли його дошка на майдані вперше оживе — летимо туди й чекаємо
			sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
			sp.teleportTo(l, c.getX() + 0.5, c.getY() + 20, c.getZ() + 0.5, 0, 60);
			pending = c;
			pendingTries = 0;
			Files.writeString(out.resolve("done.txt"), "city " + c.getX() + " " + c.getY() + " " + c.getZ() + " area " + x0 + " " + z0 + " n " + n + " y0 " + y0 + " ms "
					+ (System.currentTimeMillis() - t0));
		} catch (Exception e) {
			MythologyOlenchikMod.LOGGER.error("[olenchik scan] збій", e);
			try {
				Files.writeString(Path.of("olenchik_scan", "done.txt"), "error " + e);
			} catch (Exception ignored) {
			}
		}
	}

	// ------------------------------------------------------------------ знімки з вулиць

	/** Точка зйомки: звідки (око) і куди дивитись. */
	private record Shot(String name, double x, double y, double z, float yaw, float pitch) {
	}

	private static final java.util.List<Shot> SHOTS = new java.util.ArrayList<>();
	private static int shotIdx = -1, wait;
	private static BlockPos pending;
	private static int pendingTries;

	private static Shot look(String name, BlockPos eyeB, double ex, double ey, double ez, double tx, double ty, double tz) {
		double dx = tx - ex, dy = ty - ey, dz = tz - ez;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		return new Shot(name, ex, ey, ez, yaw, pitch);
	}

	/** Локальна точка будівлі (x уздовж вулиці, z від фасаду, y від підлоги) у світі, з дробом. */
	private static double[] at(net.mcreator.mythologyolenchik.settlement.SettlementData.Building b, double x, double y, double z) {
		BlockPos o = b.local(0, 0, 0), ex = b.local(1, 0, 0), ez = b.local(0, 0, 1);
		return new double[] {o.getX() + 0.5 + (ex.getX() - o.getX()) * x + (ez.getX() - o.getX()) * z, o.getY() + y, o.getZ() + 0.5 + (ex.getZ() - o.getZ()) * x + (ez.getZ() - o.getZ()) * z};
	}

	private static ServerLevel scanLevel;

	private static Shot view(String name, net.mcreator.mythologyolenchik.settlement.SettlementData.Building b, double[] eye, double[] tgt) {
		double[] e = at(b, eye[0], eye[1], eye[2]), t = at(b, tgt[0], tgt[1], tgt[2]);
		// око не в лампі / на прилавку: зсуваємо до цілі, доки довкола нього порожньо
		if (scanLevel != null) {
			double dx = t[0] - e[0], dy = t[1] - e[1], dz = t[2] - e[2], len = Math.sqrt(dx * dx + dy * dy + dz * dz);
			double[] e0 = e.clone();
			int i = 0;
			for (; i < 5 && len > 1 && !clearAt(e); i++) {
				e[0] += dx / len * 0.3;
				e[1] += dy / len * 0.3;
				e[2] += dz / len * 0.3;
			}
			if (!clearAt(e))
				e = e0; // не крізь стіну — лишаємо як було
		}
		return look(name, null, e[0], e[1], e[2], t[0], t[1], t[2]);
	}

	private static boolean clearAt(double[] e) {
		for (double ox = -0.35; ox <= 0.36; ox += 0.7)
			for (double oz = -0.35; oz <= 0.36; oz += 0.7)
				for (double oy = -0.3; oy <= 0.31; oy += 0.6)
					if (!scanLevel.getBlockState(BlockPos.containing(e[0] + ox, e[1] + oy, e[2] + oz)).isAir())
						return false;
		return true;
	}

	/** Кадри: рядові доми (фронтально й уздовж вулиці), кожна громадська будівля, огляд згори. */
	private static boolean planShots(ServerLevel l, ServerPlayer sp, BlockPos c) {
		SHOTS.clear();
		scanLevel = l;
		net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement city = null;
		for (net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement s : net.mcreator.mythologyolenchik.settlement.SettlementData.get(l).all())
			if (city == null || s.center.distSqr(c) < city.center.distSqr(c))
				city = s;
		if (city == null || city.center.distSqr(c) > 200 * 200 || city.buildings.isEmpty())
			return false;
		java.util.List<net.mcreator.mythologyolenchik.settlement.SettlementData.Building> rows = new java.util.ArrayList<>();
		java.util.Set<net.mcreator.mythologyolenchik.settlement.BuildingType> seen = new java.util.HashSet<>();
		int k = 0;
		for (var b : city.buildings) {
			if (b.w() <= 0)
				continue;
			boolean row = b.type() == net.mcreator.mythologyolenchik.settlement.BuildingType.TOWNHOUSE || b.type() == net.mcreator.mythologyolenchik.settlement.BuildingType.SHOP;
			if (row)
				rows.add(b);
			else if (seen.add(b.type()))
				SHOTS.add(view(String.format("%02d_%s", k++, b.type().name().toLowerCase()), b, new double[] {b.pw() / 2.0, 2.6, -10}, new double[] {b.pw() / 2.0, 7, 2}));
		}
		// по одному дому кожного типу: фронтально з протилежного тротуару, навскоси вздовж вулиці, з двору і зсередини
		java.util.Set<Integer> types = new java.util.HashSet<>();
		for (var b : rows) {
			int t = net.mcreator.mythologyolenchik.settlement.CityHouses.typeOf(b);
			if (!types.add(t) || types.size() > 11)
				continue;
			int gap = net.mcreator.mythologyolenchik.settlement.CityHouses.streetGap(b), E = net.mcreator.mythologyolenchik.settlement.CityHouses.eaveHeight(b);
			String n = String.format("%02d_t%02d", k++, t);
			SHOTS.add(view(n + "_front", b, new double[] {b.w() / 2.0, 2.6, -(gap - 1.5)}, new double[] {b.w() / 2.0, E * 0.55 + 1, 0}));
			SHOTS.add(view(n + "_street", b, new double[] {-7, 2.6, -(gap - 2.5)}, new double[] {b.w() / 2.0, E * 0.5, 0}));
			SHOTS.add(view(n + "_back", b, new double[] {b.w() / 2.0, E + 4, b.pd() + 3}, new double[] {b.w() / 2.0, E * 0.5, b.d() - 1}));
			int fr = net.mcreator.mythologyolenchik.settlement.CityHouses.frontOf(b), fh = net.mcreator.mythologyolenchik.settlement.CityHouses.floorHeight(b);
			SHOTS.add(view(n + "_inside", b, new double[] {b.w() / 2.0, 2.9, fr + 1.0}, new double[] {b.w() / 2.0, 1.0, b.d() - 1}));
			SHOTS.add(view(n + "_upper", b, new double[] {b.w() - 1.6, fh + 2.6, 1.3}, new double[] {1.5, fh + 1.0, b.d() - 2}));
		}
		// крамниці зсередини: пекарня (зала й пекарня за перегородкою) і ще дві
		int shopShots = 0;
		for (var b : rows) {
			if (b.type() != net.mcreator.mythologyolenchik.settlement.BuildingType.SHOP || shopShots >= 3)
				continue;
			boolean bakery = net.mcreator.mythologyolenchik.settlement.CityShops.kind(b) == net.mcreator.mythologyolenchik.settlement.CityShops.Kind.BAKERY;
			if (shopShots == 0 && !bakery && rows.stream().anyMatch(o -> o.type() == net.mcreator.mythologyolenchik.settlement.BuildingType.SHOP
					&& net.mcreator.mythologyolenchik.settlement.CityShops.kind(o) == net.mcreator.mythologyolenchik.settlement.CityShops.Kind.BAKERY))
				continue;
			int fr = net.mcreator.mythologyolenchik.settlement.CityHouses.frontOf(b);
			String n = String.format("%02d_shop_%s", k++, net.mcreator.mythologyolenchik.settlement.CityShops.kind(b).name().toLowerCase());
			SHOTS.add(view(n + "_hall", b, new double[] {1.0, 3.1, fr + 1.0}, new double[] {b.w() - 2.0, 1.0, b.d() - 2}));
			SHOTS.add(view(n + "_back", b, new double[] {1.0, 2.7, b.d() - 3.0}, new double[] {b.w() - 2.0, 1.0, b.d() - 2.0}));
			shopShots++;
		}
		SHOTS.add(look("99_aerial", null, c.getX() - 60.5, c.getY() + 45, c.getZ() - 60.5, c.getX(), c.getY(), c.getZ()));
		sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
		l.setDayTime(6000);
		l.setWeatherParameters(12000, 0, false, false);
		l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, l.getServer());
		MythologyOlenchikMod.LOGGER.info("[olenchik scan] кадрів: {}", SHOTS.size());
		shotIdx = 0;
		wait = 0;
		return true;
	}

	@SubscribeEvent
	public static void tick(net.minecraftforge.event.TickEvent.ClientTickEvent ev) {
		if (ev.phase != net.minecraftforge.event.TickEvent.Phase.END || shotIdx < 0 && pending == null)
			return;
		Minecraft mc = Minecraft.getInstance();
		var srv = mc.getSingleplayerServer();
		if (srv == null || mc.player == null)
			return;
		if (pending != null && ++wait % 40 == 0) {
			BlockPos c = pending;
			srv.execute(() -> {
				ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
				if (pending != null && (planShots(p.serverLevel(), p, c) || ++pendingTries > 150)) {
					if (shotIdx < 0) { // міста так і не знайшли — лише огляд згори
						SHOTS.clear();
						SHOTS.add(look("99_aerial", null, c.getX() - 60.5, c.getY() + 45, c.getZ() - 60.5, c.getX(), c.getY(), c.getZ()));
						shotIdx = 0;
					}
					pending = null;
					wait = 0;
				}
			});
			return;
		}
		if (pending != null || shotIdx < 0)
			return;
		if (shotIdx >= SHOTS.size()) {
			shotIdx = -1;
			try {
				Files.writeString(Path.of("olenchik_scan", "shots_done.txt"), SHOTS.size() + " shots");
			} catch (Exception ignored) {
			}
			return;
		}
		Shot s = SHOTS.get(shotIdx);
		if (wait == 0) {
			mc.options.hideGui = true;
			mc.options.pauseOnLostFocus = false; // вікно у фоні — без меню паузи на знімках
			if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)
				mc.setScreen(null);
			srv.execute(() -> {
				ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
				p.teleportTo(p.serverLevel(), s.x(), s.y() - 1.62, s.z(), s.yaw(), s.pitch());
			});
		}
		if (++wait == 90) {
			net.minecraft.client.Screenshot.grab(mc.gameDirectory, "olenchik_" + s.name() + ".png", mc.getMainRenderTarget(), msg -> {
			});
			wait = 0;
			shotIdx++;
		}
	}

	private static int shade(int rgb, double f) {
		int r = Math.min(255, (int) (((rgb >> 16) & 255) * f)), g = Math.min(255, (int) (((rgb >> 8) & 255) * f)), b = Math.min(255, (int) ((rgb & 255) * f));
		return r << 16 | g << 8 | b;
	}

	/** Ізометрія: кожен відкритий блок — три грані (верх світліший, боки темніші). flip — дивимось з протилежного боку. */
	private static void iso(int[][][] col, int n, int ny, boolean flip, Path file) throws java.io.IOException {
		int S = 4;
		int W = 2 * n * S + 4 * S, H = n * S + ny * S + 4 * S;
		BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setColor(new Color(0x87A8D8));
		g.fillRect(0, 0, W, H);
		int ox = n * S + 2 * S, oy = ny * S + S;
		for (int sum = 0; sum <= 2 * (n - 1); sum++)
			for (int a = Math.max(0, sum - (n - 1)); a <= Math.min(n - 1, sum); a++) {
				int bb = sum - a;
				int i = flip ? n - 1 - a : a, k = flip ? n - 1 - bb : bb;
				for (int j = 0; j < ny; j++) {
					int c = col[i][k][j];
					if (c == 0)
						continue;
					int ni = flip ? i - 1 : i + 1, nk = flip ? k - 1 : k + 1;
					boolean upOpen = j + 1 >= ny || col[i][k][j + 1] == 0;
					boolean xOpen = ni < 0 || ni >= n || col[ni][k][j] == 0;
					boolean zOpen = nk < 0 || nk >= n || col[i][nk][j] == 0;
					if (!upOpen && !xOpen && !zOpen)
						continue;
					int px = ox + (a - bb) * S, py = oy + (a + bb) * S / 2 - j * S;
					// верх — ромб
					if (upOpen) {
						g.setColor(new Color(shade(c, 1.0)));
						g.fillPolygon(new Polygon(new int[] {px, px + S, px, px - S}, new int[] {py - S / 2, py, py + S / 2, py}, 4));
					}
					if (zOpen) { // лівий бік (до глядача по k)
						g.setColor(new Color(shade(c, 0.78)));
						g.fillPolygon(new Polygon(new int[] {px - S, px, px, px - S}, new int[] {py, py + S / 2, py + S / 2 + S, py + S}, 4));
					}
					if (xOpen) { // правий бік
						g.setColor(new Color(shade(c, 0.6)));
						g.fillPolygon(new Polygon(new int[] {px, px + S, px + S, px}, new int[] {py + S / 2, py, py + S, py + S / 2 + S}, 4));
					}
				}
			}
		g.dispose();
		ImageIO.write(img, "png", file.toFile());
	}
}
