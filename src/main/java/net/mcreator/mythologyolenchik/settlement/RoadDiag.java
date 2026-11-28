package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.loading.FMLPaths;

import net.minecraft.world.level.ChunkPos;

import java.util.LinkedHashMap;
import java.util.Map;
import java.nio.file.StandardOpenOption;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.awt.image.BufferedImage;

/**
 * Діагностика шляхів: що й чому вирішив маршрутизатор (текст і картинка сітки пошуку), які колонки полотна не
 * домалювалися й через що. Пишеться в теку гри olenchik_debug/roads — щоб розбиратися з дорогою не на око, а за журналом.
 */
final class RoadDiag {
	private RoadDiag() {
	}

	static Path dir() {
		return FMLPaths.GAMEDIR.get().resolve("olenchik_debug");
	}

	static Path write(String rel, String text, boolean append) {
		Path p = dir().resolve(rel);
		try {
			Files.createDirectories(p.getParent());
			Files.writeString(p, text, StandardCharsets.UTF_8, append ? new StandardOpenOption[] {StandardOpenOption.CREATE, StandardOpenOption.APPEND}
					: new StandardOpenOption[] {StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE});
		} catch (Exception e) {
			net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.warn("[olenchik roads] cannot write {}", p, e);
		}
		return p;
	}

	static Path png(String rel, BufferedImage img) {
		Path p = dir().resolve(rel);
		try {
			Files.createDirectories(p.getParent());
			javax.imageio.ImageIO.write(img, "png", p.toFile());
		} catch (Throwable e) {
			net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.warn("[olenchik roads] cannot write {}", p, e);
		}
		return p;
	}

	// ------------------------------------------------------------------ журнал малювання полотна

	private static int road = -1;
	private static ChunkPos chunk;
	private static final Map<String, int[]> SKIPS = new LinkedHashMap<>();
	private static final Map<String, String> SAMPLE = new LinkedHashMap<>();

	/** Почати чанк шляху road. */
	static void begin(int road, ChunkPos cp) {
		RoadDiag.road = road;
		chunk = cp;
		SKIPS.clear();
		SAMPLE.clear();
	}

	/** Колонку (чи її частину) пропущено: чому й де. */
	static void skip(String why, int x, int y, int z) {
		if (road < 0)
			return;
		SKIPS.computeIfAbsent(why, k -> new int[1])[0]++;
		SAMPLE.putIfAbsent(why, x + " " + y + " " + z);
	}

	/** Закінчити чанк: якщо щось пропущено — дописати рядок у журнал цього шляху. */
	static void end() {
		if (road >= 0 && !SKIPS.isEmpty()) {
			StringBuilder sb = new StringBuilder("чанк " + chunk.x + " " + chunk.z + " (блоки " + chunk.getMinBlockX() + " " + chunk.getMinBlockZ() + "):");
			for (Map.Entry<String, int[]> e : SKIPS.entrySet())
				sb.append(" | ").append(e.getKey()).append(" ×").append(e.getValue()[0]).append(" напр. ").append(SAMPLE.get(e.getKey()));
			write("roads/road_" + road + "_paint.txt", sb.append('\n').toString(), true);
		}
		road = -1;
	}
}
