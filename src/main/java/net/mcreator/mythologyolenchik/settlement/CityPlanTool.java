package net.mcreator.mythologyolenchik.settlement;

import javax.imageio.ImageIO;

import java.awt.image.BufferedImage;
import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.awt.Font;
import java.awt.Color;
import java.io.File;

/**
 * Інструмент розробника, без Minecraft-світу: розставляє місто тим самим кодом, що й генератор (SettlementStructure.cityLayout),
 * на рівній землі й малює план у PNG. Зелене всередині муру — порожнє місце (ні дому, ні вулиці): там не має бути нічого.
 * <p>
 * Запуск: java -cp ... CityPlanTool <тека> <перший seed> <скільки міст>
 */
public class CityPlanTool {
	public static void main(String[] args) throws Exception {
		// повний Bootstrap тягне подієву шину Forge (без modlauncher не працює); реєстрам досить прапорця
		java.lang.reflect.Field bf = net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");
		bf.setAccessible(true);
		bf.setBoolean(null, true);
		net.minecraft.SharedConstants.tryDetectVersion();
		File dir = new File(args.length > 0 ? args[0] : "cityplans");
		dir.mkdirs();
		long first = args.length > 1 ? Long.parseLong(args[1]) : 1;
		int count = args.length > 2 ? Integer.parseInt(args[2]) : 4;
		StringBuilder sum = new StringBuilder();
		for (long seed = first; seed < first + count; seed++)
			sum.append(render(dir, seed)).append('\n');
		System.out.print(sum);
		java.nio.file.Files.writeString(new File(dir, "summary.txt").toPath(), sum.toString());
		System.exit(0);
	}

	static String render(File dir, long seed) throws Exception {
		// пагорби, як у звичайному світі: до ±9 блоків, схили різної крутизни — щоб бачити, де ряд рветься
		java.util.function.IntBinaryOperator hills = (x, z) -> 64 + (int) Math.round(5 * Math.sin((x + seed * 37) / 19.0) + 4 * Math.cos((z - seed * 11) / 23.0) + 2 * Math.sin((x + z) / 9.0));
		int[][][] r = SettlementStructure.offlineCity(seed, Culture.PODILLIA, hills);
		int[][] plots = r[0], roads = r[1];
		CityWall wall = CityWall.of(0, 0, r[2][0]);
		int x0 = wall.x0 - 4, z0 = wall.z0 - 4, nx = wall.sx + 8, nz = wall.sz + 8, S = 5;
		// 0 — поза муром, 1 — порожньо в мурах, 2 — вулиця, 3 — майдан, 4 — мур, 5 — вежа, 10+i — ділянка i
		int[][] g = new int[nx][nz];
		for (int i = 0; i < nx; i++)
			for (int k = 0; k < nz; k++) {
				int x = x0 + i, z = z0 + k, d = wall.depthAt(x, z);
				g[i][k] = d == 0 ? 0 : wall.towerAt(x, z) ? 5 : d <= 3 ? 4 : 1;
			}
		int R = SettlementStructure.CITY_R;
		fill(g, x0, z0, -R, -R, R, R, 3);
		for (int[] rd : roads)
			fill(g, x0, z0, rd[0], rd[1], rd[2], rd[3], 2);
		for (int p = 0; p < plots.length; p++)
			fill(g, x0, z0, plots[p][0], plots[p][1], plots[p][2], plots[p][3], 10 + p);
		int empty = 0, inside = 0;
		BufferedImage img = new BufferedImage(nx * S, nz * S, BufferedImage.TYPE_INT_RGB);
		BuildingType[] types = BuildingType.values();
		for (int i = 0; i < nx; i++)
			for (int k = 0; k < nz; k++) {
				int v = g[i][k], rgb;
				if (v != 0 && v != 4 && v != 5)
					inside++;
				if (v == 1)
					empty++;
				if (v >= 10) {
					int[] p = plots[v - 10];
					boolean row = CityHouses.row(types[p[4]]);
					int[] pal = row ? new int[] {0xC8553D, 0xB0442E, 0xD9714F, 0x9E3B28} : new int[] {0x3D6FC8, 0x2E57A8};
					rgb = pal[(v - 10) % pal.length];
					// межа ділянки — темніша лінія
					boolean edge = i == 0 || k == 0 || i == nx - 1 || k == nz - 1 || g[i - 1][k] != v || g[i + 1][k] != v || g[i][k - 1] != v || g[i][k + 1] != v;
					if (edge)
						rgb = darker(rgb);
				} else
					rgb = switch (v) {
						case 0 -> 0x2F4A2A;
						case 1 -> 0x55E040;
						case 2 -> 0x9A9A9A;
						case 3 -> 0xC9C2B0;
						case 4 -> 0x222222;
						default -> 0x555555;
					};
				for (int a = 0; a < S; a++)
					for (int b = 0; b < S; b++)
						img.setRGB(i * S + a, k * S + b, rgb);
			}
		Graphics2D gr = img.createGraphics();
		gr.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		gr.setFont(new Font("SansSerif", Font.BOLD, 11));
		gr.setColor(Color.WHITE);
		for (int[] p : plots)
			if (!CityHouses.row(types[p[4]]))
				gr.drawString(types[p[4]].name().toLowerCase(), (p[0] - x0) * S + 2, (p[1] - z0) * S + 13);
		gr.dispose();
		File f = new File(dir, "city_" + seed + ".png");
		ImageIO.write(img, "png", f);
		return "seed " + seed + ": ділянок " + plots.length + ", мур " + wall.sx + "x" + wall.sz + ", порожньо в мурах " + empty + " з " + inside + " (" + (100 * empty / Math.max(1, inside)) + "%) -> " + f.getName();
	}

	private static void fill(int[][] g, int x0, int z0, int ax, int az, int bx, int bz, int v) {
		for (int x = Math.min(ax, bx); x <= Math.max(ax, bx); x++)
			for (int z = Math.min(az, bz); z <= Math.max(az, bz); z++) {
				int i = x - x0, k = z - z0;
				if (i >= 0 && k >= 0 && i < g.length && k < g[0].length && g[i][k] != 0 && g[i][k] != 4 && g[i][k] != 5)
					g[i][k] = v;
			}
	}

	private static int darker(int rgb) {
		return ((rgb >> 16 & 255) * 2 / 3) << 16 | ((rgb >> 8 & 255) * 2 / 3) << 8 | (rgb & 255) * 2 / 3;
	}
}
