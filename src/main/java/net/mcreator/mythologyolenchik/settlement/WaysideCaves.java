package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
final class WaysideCaves {
	private static final String BEAR = "WaysideBear";

	private WaysideCaves() {}

	enum Entrance { ROCK, SPLIT, SHAFT, WATERFALL, ROOTS, BUSH, BOULDER, TUNNEL, CELLAR, TWO_MOUTHS }

	/** На скільки глибше за старі печери лежить уся печера — щоб склепіння ніде не проривало дерен. */
	static final int DEEP = 7;

	static void build(Builder top, CompoundTag data, WaysideSites.Site site) {
		var level = top.level.getLevel();
		var at = top.world(0, 0, 0);
		var b = top.shift(0, -DEEP, 0);
		int index = site.ordinal() - WaysideSites.Site.BEAR_CAVE.ordinal();
		var random = RandomSource.create(level.getSeed() ^ at.asLong());
		Entrance e = level.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource
				? Entrance.values()[index] : entrance(b, site, random);
		data.putString("Entrance", e.name());
		// передпокій і звивистий прохід до головної камери
		ellipsoid(b, 0, -8, -3, 4, 3, 5, STONE.defaultBlockState());
		for (int z = -8; z <= 3; z++)
			passage(b, (int) Math.round(Math.sin(z * .45 + (at.asLong() & 7)) * 1.4), -10, z);
		switch (site) {
			case BEAR_CAVE -> bear(b, data);
			case CAVE_HOME -> home(b, data);
			case TREASURE_CAVE -> treasure(b);
			case TRAP_CAVE -> traps(b, data);
			case FLOODED_CAVE -> flooded(b, data);
			case BURIAL_CAVE -> burial(b, data);
			case SMUGGLER_CAVE -> smugglers(b, data);
			case MUSHROOM_CAVE -> mushrooms(b);
			case MINE_CAVE -> mine(b, data);
			case GREEN_CAVE -> valley(b);
			default -> throw new IllegalArgumentException(site.id);
		}
		// бічний грот — у кожної печери свій: озерце, друза, старе вогнище, обвал із рудою, кістяк
		int side = (at.asLong() & 16) == 0 ? 1 : -1;
		grotto(b, side, random.nextInt(5), site);
		boolean dwelling = site == WaysideSites.Site.CAVE_HOME || site == WaysideSites.Site.SMUGGLER_CAVE;
		life(b, 0, -8, -3, 6, 7, false);
		life(b, 0, -8, 6, 11, 10, dwelling);
		// вхід копаємо останнім, щоб камери не засипали хід
		entrance(b, e);
	}

	private static Entrance entrance(Builder b, WaysideSites.Site site, RandomSource random) {
		if (site == WaysideSites.Site.FLOODED_CAVE && random.nextBoolean())
			return Entrance.WATERFALL;
		if (site == WaysideSites.Site.GREEN_CAVE)
			return Entrance.TWO_MOUTHS;
		if (site == WaysideSites.Site.MINE_CAVE)
			return random.nextBoolean() ? Entrance.TUNNEL : Entrance.ROCK;
		if (site == WaysideSites.Site.CAVE_HOME)
			return random.nextBoolean() ? Entrance.CELLAR : Entrance.BUSH;
		if (net.mcreator.mythologyolenchik.forest.ForestClimate.isForest(b.level.getBiome(b.world(0, 0, 0))))
			return Entrance.values()[2 + random.nextInt(6)];
		return Entrance.values()[random.nextInt(Entrance.values().length)];
	}

	private static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

	/** Напрямок, де земля найнижча — туди хід вийде на поверхню найкоротшим похилим спуском. */
	private static int lowest(Builder b, int skip) {
		int best = 0, low = Integer.MAX_VALUE;
		for (int i = 0; i < 4; i++) {
			if (i == skip)
				continue;
			int sum = 0;
			for (int k = 8; k <= 14; k += 3)
				sum += b.ground(DIRS[i][0] * k, -3 + DIRS[i][1] * k);
			if (sum < low) {
				low = sum;
				best = i;
			}
		}
		return best;
	}

	private static void entrance(Builder b, Entrance kind) {
		int dir = lowest(b, -1);
		int[] mouth = slope(b, DIRS[dir][0] * 3, -3 + DIRS[dir][1] * 4, DIRS[dir][0], DIRS[dir][1],
				kind == Entrance.SPLIT ? 3 : 0, kind == Entrance.TUNNEL || kind == Entrance.CELLAR);
		dress(b, kind, mouth, DIRS[dir][0], DIRS[dir][1]);
		if (kind == Entrance.TWO_MOUTHS) {
			int other = lowest(b, dir);
			int[] second = slope(b, DIRS[other][0] * 3, -3 + DIRS[other][1] * 4, DIRS[other][0], DIRS[other][1], 0, false);
			dress(b, Entrance.ROCK, second, DIRS[other][0], DIRS[other][1]);
		}
	}

	private static int hash(Builder b, int x, int y, int z, int salt) {
		long h = b.world(x, y, z).asLong() * 0x9E3779B97F4A7C15L + salt * 0x632BE59BD9B4E019L;
		return (int) ((h ^ h >>> 29) & 0x7FFFFFFF);
	}

	private static BlockState rock(Builder b, int x, int y, int z) {
		return switch (hash(b, x, y, z, 3) % 12) {
			case 0, 1, 2 -> ANDESITE.defaultBlockState();
			case 3, 4 -> TUFF.defaultBlockState();
			case 5 -> COBBLESTONE.defaultBlockState();
			case 6 -> y > -4 ? MOSSY_COBBLESTONE.defaultBlockState() : DIORITE.defaultBlockState();
			default -> STONE.defaultBlockState();
		};
	}

	private static BlockState ground(Builder b, int x, int y, int z) {
		return switch (hash(b, x, y, z, 5) % 9) {
			case 0, 1 -> COARSE_DIRT.defaultBlockState();
			case 2 -> GRAVEL.defaultBlockState();
			case 3 -> y > -3 ? MOSS_BLOCK.defaultBlockState() : COBBLESTONE.defaultBlockState();
			default -> STONE.defaultBlockState();
		};
	}

	/**
	 * Похилий хід без драбин: від (x0, -10, z0) крок за кроком назовні, на кожному кроці підлога на один блок вища,
	 * доки не вийде на поверхню. Повертає гирло {x, підлога, z}.
	 */
	private static int[] slope(Builder b, int x0, int z0, int dx, int dz, int narrow, boolean timbered) {
		int px = dz != 0 ? 1 : 0, pz = dx != 0 ? 1 : 0;
		int x = x0, z = z0, y = -10;
		for (int step = 0; step < 32; step++) {
			int surface = b.ground(x, z);
			int half = 1 + (hash(b, x, 0, z, 7) % 5 == 0 && step > 2 ? 1 : 0);
			for (int k = -half - 1; k <= half + 1; k++) {
				int cx = x + px * k, cz = z + pz * k, top = b.ground(cx, cz);
				if (Math.abs(k) == half + 1) {
					for (int yy = y - 1; yy <= y + 3; yy++)
						if (yy < top && b.get(cx, yy, cz).isAir())
							b.set(cx, yy, cz, rock(b, cx, yy, cz));
					continue;
				}
				b.set(cx, y - 1, cz, ground(b, cx, y - 1, cz));
				b.air(cx, y, cz, cx, y + 3, cz);
				if (y + 4 < top)
					b.set(cx, y + 4, cz, rock(b, cx, y + 4, cz));
				// звисає коріння, де стеля — уже земля
				if (y + 4 < top && y + 5 >= top - 1 && hash(b, cx, y, cz, 11) % 3 == 0)
					b.set(cx, y + 3, cz, HANGING_ROOTS.defaultBlockState());
			}
			if (timbered && step % 3 == 1 && y + 4 < surface) {
				b.fill(x - px * 2 + px, y, z - pz * 2 + pz, x - px * 2 + px, y + 2, z - pz * 2 + pz, SPRUCE_FENCE.defaultBlockState());
				b.fill(x + px, y, z + pz, x + px, y + 2, z + pz, SPRUCE_FENCE.defaultBlockState());
				b.fill(x - px, y + 3, z - pz, x + px, y + 3, z + pz, Builder.axis(SPRUCE_LOG.defaultBlockState(), px != 0 ? Axis.X : Axis.Z));
			}
			if (y >= surface)
				return new int[] {x, y, z};
			x += dx;
			z += dz;
			y++;
		}
		return new int[] {x - dx, y - 1, z - dz};
	}

	/** Вбрання гирла. along > 0 — назовні від гирла, side — убік, up — від підлоги гирла. */
	private static void dress(Builder b, Entrance kind, int[] m, int dx, int dz) {
		int px = dz != 0 ? 1 : 0, pz = dx != 0 ? 1 : 0;
		java.util.function.BiFunction<Integer, Integer, int[]> at = (along, side) -> new int[] {m[0] + dx * along + px * side, m[2] + dz * along + pz * side};
		switch (kind) {
			case ROCK, WATERFALL, TWO_MOUTHS -> {
				// скельний горбок довкола гирла: камінь виростає з землі, зверху дерен, хід лишається вільним
				for (int a = -6; a <= 1; a++)
					for (int s = -4; s <= 4; s++) {
						int[] c = at.apply(a, s);
						int g = b.ground(c[0], c[1]);
						double r = Math.abs(s) / 4.6 + Math.max(0, a) / 2.2 + Math.max(0, -a - 4) / 2.6;
						int peak = m[1] + 4 - (int) Math.round(r * 3) + hash(b, c[0], 0, c[1], 53) % 2;
						int floor = m[1] + Math.min(0, a);
						for (int y = g + 1; y <= peak; y++) {
							if (Math.abs(s) <= 1 && y >= floor && y <= floor + 3)
								continue;
							if (!b.get(c[0], y, c[1]).isAir() && !b.get(c[0], y, c[1]).canBeReplaced())
								continue;
							BlockState st = y == peak && y > m[1] + 1 ? (kind == Entrance.WATERFALL || hash(b, c[0], y, c[1], 59) % 3 == 0 ? MOSS_BLOCK.defaultBlockState() : GRASS_BLOCK.defaultBlockState())
									: kind == Entrance.WATERFALL ? MOSSY_COBBLESTONE.defaultBlockState() : rock(b, c[0], y, c[1]);
							b.set(c[0], y, c[1], st);
						}
					}
				if (kind == Entrance.WATERFALL) {
					// струмок падає з козирка збоку від гирла в кам'яну чашу
					int[] spout = at.apply(0, 3), pool = at.apply(1, 3);
					b.fill(spout[0], m[1], spout[1], spout[0], m[1] + 4, spout[1], MOSSY_COBBLESTONE.defaultBlockState());
					b.set(spout[0], m[1] + 5, spout[1], WATER.defaultBlockState());
					int[] fall = at.apply(1, 3);
					b.air(fall[0], m[1], fall[1], fall[0], m[1] + 4, fall[1]);
					for (int a = 0; a <= 2; a++)
						for (int s = 2; s <= 4; s++) {
							int[] c = at.apply(a, s);
							b.set(c[0], m[1] - 2, c[1], STONE.defaultBlockState());
							b.set(c[0], m[1] - 1, c[1], a == 1 && s == 3 ? WATER.defaultBlockState() : MOSSY_COBBLESTONE.defaultBlockState());
						}
					b.set(pool[0], m[1] - 1, pool[1], WATER.defaultBlockState());
					b.set(spout[0], m[1] + 6, spout[1], MOSSY_COBBLESTONE.defaultBlockState());
				}
			}
			case SPLIT -> {
				// дві брили андезиту, між ними вузька щілина
				for (int s : new int[] {-2, 2})
					for (int a = -2; a <= 1; a++) {
						int[] c = at.apply(a, s);
						int h = 5 - Math.abs(a) - (s > 0 ? 1 : 0);
						for (int y = m[1] + a - 1; y <= m[1] + h; y++)
							if (b.get(c[0], y, c[1]).isAir())
								b.set(c[0], y, c[1], s < 0 ? ANDESITE.defaultBlockState() : TUFF.defaultBlockState());
					}
				int[] lean = at.apply(-1, 0);
				b.set(lean[0], m[1] + 3, lean[1], ANDESITE.defaultBlockState());
			}
			case SHAFT -> {
				// провал: відкритий рів, обвислий корінням і мохом
				for (int a = -4; a <= 0; a++)
					for (int s : new int[] {-2, 2}) {
						int[] c = at.apply(a, s);
						int floor = m[1] + a;
						for (int y = floor; y <= floor + 2; y++)
							if (!b.get(c[0], y, c[1]).isAir())
								b.set(c[0], y, c[1], hash(b, c[0], y, c[1], 13) % 2 == 0 ? ROOTED_DIRT.defaultBlockState() : MOSS_BLOCK.defaultBlockState());
					}
			}
			case ROOTS -> {
				// над гирлом — старий дуб, коріння аркою
				int[] t = at.apply(-3, 0);
				int base = m[1] + 1;
				b.fill(t[0], base, t[1], t[0], base + 9, t[1], DARK_OAK_LOG.defaultBlockState());
				int[] t2 = at.apply(-3, 1);
				b.fill(t2[0], base, t2[1], t2[0], base + 8, t2[1], DARK_OAK_LOG.defaultBlockState());
				for (int s = -2; s <= 2; s++) {
					int[] r = at.apply(-1 + Math.abs(s) / 2, s);
					b.set(r[0], m[1] + 4 - Math.abs(s) / 2, r[1], Builder.axis(DARK_OAK_WOOD.defaultBlockState(), Axis.Y));
					int[] h = at.apply(0, s);
					if (Math.abs(s) <= 1)
						b.set(h[0], m[1] + 3, h[1], HANGING_ROOTS.defaultBlockState());
				}
				var leaves = DARK_OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
				for (int a = -7; a <= 1; a++)
					for (int s = -4; s <= 5; s++)
						for (int up = 8; up <= 12; up++) {
							int[] c = at.apply(a, s);
							double d = Math.pow((a + 3) / 4.5, 2) + Math.pow((s - .5) / 4.5, 2) + Math.pow((up - 10) / 2.4, 2);
							if (d < 1 && b.get(c[0], m[1] + up, c[1]).isAir())
								b.set(c[0], m[1] + up, c[1], leaves);
						}
			}
			case BUSH -> {
				var leaves = AZALEA_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
				var bloom = FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
				for (int a = -2; a <= 2; a++)
					for (int s = -3; s <= 3; s++) {
						if (Math.abs(s) <= 1 && a >= -1)
							continue; // прохід лишаємо вільним, але кущі його затуляють збоку й згори
						int[] c = at.apply(a, s);
						int h = 2 + (hash(b, c[0], 0, c[1], 17) % 2);
						for (int up = 0; up < h; up++)
							if (b.get(c[0], m[1] + up, c[1]).isAir())
								b.set(c[0], m[1] + up, c[1], (a + s + up) % 3 == 0 ? bloom : leaves);
					}
				for (int s = -1; s <= 1; s++) {
					int[] c = at.apply(0, s);
					b.set(c[0], m[1] + 3, c[1], leaves);
				}
			}
			case BOULDER -> {
				// велика брила лягла над гирлом
				for (int a = -4; a <= 1; a++)
					for (int s = -3; s <= 3; s++)
						for (int up = 2; up <= 6; up++) {
							int[] c = at.apply(a, s);
							double d = Math.pow((a + 1.5) / 3.2, 2) + Math.pow(s / 3.4, 2) + Math.pow((up - 3.5) / 2.6, 2);
							if (d < 1 && b.get(c[0], m[1] + up + Math.min(0, a), c[1]).isAir() && !(Math.abs(s) <= 1 && up <= 3 && a >= -1))
								b.set(c[0], m[1] + up + Math.min(0, a), c[1], up >= 5 && (s + a) % 2 == 0 ? MOSS_BLOCK.defaultBlockState() : TUFF.defaultBlockState());
						}
			}
			case TUNNEL -> {
				// гирло старої штольні: дерев'яна рама, підпори, відвал породи
				int[] l = at.apply(0, -2), r = at.apply(0, 2), top = at.apply(0, 0);
				b.fill(l[0], m[1], l[1], l[0], m[1] + 3, l[1], SPRUCE_LOG.defaultBlockState());
				b.fill(r[0], m[1], r[1], r[0], m[1] + 3, r[1], SPRUCE_LOG.defaultBlockState());
				int[] l1 = at.apply(0, -1), r1 = at.apply(0, 1);
				b.fill(l1[0], m[1] + 4, l1[1], r1[0], m[1] + 4, r1[1], Builder.axis(SPRUCE_LOG.defaultBlockState(), px != 0 ? Axis.X : Axis.Z));
				b.set(l[0], m[1] + 4, l[1], SPRUCE_LOG.defaultBlockState());
				b.set(r[0], m[1] + 4, r[1], SPRUCE_LOG.defaultBlockState());
				for (int a = 1; a <= 3; a++)
					for (int s = 2; s <= 4; s++) {
						int[] c = at.apply(a, s);
						int h = 3 - a + (s == 3 ? 1 : 0);
						for (int up = 0; up < h; up++)
							b.set(c[0], m[1] + up, c[1], up == h - 1 ? GRAVEL.defaultBlockState() : COBBLESTONE.defaultBlockState());
					}
				b.set(top[0], m[1] + 3, top[1], LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
			}
			case CELLAR -> {
				// зруйнований льох: цегляний портал, сходинки з тесаного каменю, частина склепу обвалилась
				for (int a = -4; a <= 0; a++) {
					int floor = m[1] + a;
					for (int s = -1; s <= 1; s++) {
						int[] c = at.apply(a, s);
						b.set(c[0], floor - 1, c[1], (a + s) % 3 == 0 ? CRACKED_STONE_BRICKS.defaultBlockState() : STONE_BRICKS.defaultBlockState());
					}
					for (int s : new int[] {-2, 2}) {
						int[] c = at.apply(a, s);
						for (int y = floor; y <= floor + 3; y++)
							if (b.get(c[0], y, c[1]).isAir())
								b.set(c[0], y, c[1], (y + a) % 4 == 0 ? MOSSY_STONE_BRICKS.defaultBlockState() : STONE_BRICKS.defaultBlockState());
					}
				}
				int[] l = at.apply(0, -2), r = at.apply(0, 2);
				b.fill(l[0], m[1], l[1], l[0], m[1] + 3, l[1], MOSSY_STONE_BRICKS.defaultBlockState());
				b.fill(r[0], m[1], r[1], r[0], m[1] + 2, r[1], CRACKED_STONE_BRICKS.defaultBlockState());
				int[] l1 = at.apply(0, -1), r1 = at.apply(0, 0);
				b.fill(l1[0], m[1] + 3, l1[1], r1[0], m[1] + 3, r1[1], STONE_BRICKS.defaultBlockState());
				int[] rubble = at.apply(1, 2);
				b.set(rubble[0], m[1], rubble[1], COBBLESTONE.defaultBlockState());
				b.set(rubble[0], m[1] + 1, rubble[1], Builder.slab(STONE_BRICK_SLAB.defaultBlockState(), false));
			}
		}
	}

	private static void passage(Builder b, int x, int y, int z) {
		int wide = hash(b, x, y, z, 19) % 4 == 0 ? 2 : 1;
		b.air(x - wide, y, z, x + 1, y + 2, z);
		b.fill(x - wide, y - 1, z, x + 1, y - 1, z, ground(b, x, y - 1, z));
		if (hash(b, x, y, z, 23) % 3 == 0)
			b.set(x, y + 3, z, AIR.defaultBlockState());
	}

	/** Нерівна природна камера: краї хвилясті (лише ширші за задане), стеля зі сталактитами, підлога з різних порід. */
	private static void ellipsoid(Builder b, int cx, int cy, int cz, int rx, int ry, int rz, BlockState floor) {
		int seed = hash(b, cx, cy, cz, 29) % 360;
		int fy = cy - ry;
		for (int x = -rx - 3; x <= rx + 3; x++)
			for (int z = -rz - 3; z <= rz + 3; z++) {
				double angle = Math.atan2(z, x);
				double wobble = 1 + .13 * (1 + Math.sin(angle * 3 + seed)) + .07 * (1 + Math.sin(angle * 5 - seed * .7));
				double d = ((double) x * x / (rx * rx) + (double) z * z / (rz * rz)) / (wobble * wobble);
				if (d >= 1)
					continue;
				int h = Math.max(2, (int) Math.round(ry * 1.2 * Math.sqrt(1 - d)) + hash(b, cx + x, 0, cz + z, 31) % 2);
				// над склепінням — щонайменше чотири блоки землі: жодних дірок у дерні
				h = Math.max(1, Math.min(h, b.ground(cx + x, cz + z) - 5 - cy));
				boolean bump = d > .78 && hash(b, cx + x, 1, cz + z, 37) % 3 == 0;
				BlockState base = d < .55 ? floor : hash(b, cx + x, fy, cz + z, 41) % 3 == 0 ? ground(b, cx + x, fy, cz + z) : floor;
				b.set(cx + x, fy, cz + z, base);
				if (bump)
					b.set(cx + x, fy + 1, cz + z, rock(b, cx + x, fy + 1, cz + z));
				b.air(cx + x, fy + 1 + (bump ? 1 : 0), cz + z, cx + x, cy + h, cz + z);
				int roof = cy + h + 1;
				if (b.get(cx + x, roof, cz + z).isAir() || !b.get(cx + x, roof, cz + z).getFluidState().isEmpty())
					b.set(cx + x, roof, cz + z, rock(b, cx + x, roof, cz + z));
				if (h >= 3 && roof < b.ground(cx + x, cz + z) - 1 && hash(b, cx + x, 2, cz + z, 43) % 9 == 0) {
					b.set(cx + x, roof, cz + z, DRIPSTONE_BLOCK.defaultBlockState());
					b.set(cx + x, cy + h, cz + z, POINTED_DRIPSTONE.defaultBlockState()
							.setValue(BlockStateProperties.VERTICAL_DIRECTION, DOWN));
				}
			}
	}

	private static boolean stony(BlockState s) {
		return s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || s.is(COBBLESTONE) || s.is(MOSSY_COBBLESTONE) || s.is(net.minecraft.tags.BlockTags.DIRT)
				|| s.is(GRAVEL) || s.is(DRIPSTONE_BLOCK);
	}

	/**
	 * Жива печера: сталагміти біля стін, світний лишайник під склепінням, ягідні ліани, мох, жили руди в стінах,
	 * а подекуди — калюжа з глиною. Усе лише там, де справді порожньо й природно (у хатах відлюдників — без ліан).
	 */
	private static void life(Builder b, int cx, int cy, int cz, int rx, int rz, boolean dwelling) {
		var lichen = GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.UP, true);
		for (int x = cx - rx; x <= cx + rx; x++)
			for (int z = cz - rz; z <= cz + rz; z++) {
				double d = Math.pow((x - cx) / (double) rx, 2) + Math.pow((z - cz) / (double) rz, 2);
				if (d > 1)
					continue;
				for (int y = cy - 6; y <= cy + 4; y++) {
					if (!b.get(x, y, z).isAir() || !stony(b.get(x, y - 1, z)))
						continue;
					int top = y;
					while (top < y + 9 && b.get(x, top + 1, z).isAir())
						top++;
					var roof = b.get(x, top + 1, z);
					int h = hash(b, x, y, z, 67) % 100;
					int room = top - y + 1;
					// жила руди у стіні поруч
					for (Direction dir : new Direction[] {NORTH, SOUTH, EAST, WEST}) {
						int wx = x + dir.getStepX(), wz = z + dir.getStepZ();
						var wall = b.get(wx, y + 1, wz);
						if (wall.is(STONE) || wall.is(ANDESITE) || wall.is(TUFF) || wall.is(DIORITE)) {
							int o = hash(b, wx, y + 1, wz, 71) % 60;
							if (o < 3)
								b.set(wx, y + 1, wz, (o == 0 ? COPPER_ORE : o == 1 ? IRON_ORE : COAL_ORE).defaultBlockState());
						}
					}
					if (room >= 3 && d > .35 && h < 6 && !dwelling) {
						// сталагміт: товстий низ і гострий верх
						b.set(x, y - 1, z, DRIPSTONE_BLOCK.defaultBlockState());
						var up = POINTED_DRIPSTONE.defaultBlockState().setValue(BlockStateProperties.VERTICAL_DIRECTION, UP);
						if (h < 3) {
							b.set(x, y, z, up.setValue(BlockStateProperties.DRIPSTONE_THICKNESS, net.minecraft.world.level.block.state.properties.DripstoneThickness.FRUSTUM));
							b.set(x, y + 1, z, up);
						} else
							b.set(x, y, z, up);
					} else if (h < 14 && b.get(x, y - 1, z).is(STONE) || h < 10 && b.get(x, y - 1, z).is(net.minecraft.tags.BlockTags.DIRT))
						b.set(x, y, z, MOSS_CARPET.defaultBlockState());
					else if (h == 97 && d < .6 && !dwelling) {
						b.set(x, y - 1, z, WATER.defaultBlockState());
						b.set(x, y - 2, z, CLAY.defaultBlockState());
					}
					if (room >= 3 && stony(roof)) {
						int k = hash(b, x, top, z, 73) % 100;
						if (k < 7)
							b.set(x, top, z, lichen);
						else if (k < 10 && !dwelling) {
							// ягідна ліана звисає зі склепіння
							int len = 1 + k % 3;
							for (int i = 0; i < len; i++)
								b.set(x, top - i, z, i == len - 1
										? CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, k % 2 == 0)
										: CAVE_VINES_PLANT.defaultBlockState().setValue(BlockStateProperties.BERRIES, k % 2 == 0));
						}
					}
					break;
				}
			}
	}

	/**
	 * Бічний грот за звивистим лазом. 0 — озерце з ліанами й схованкою на дні, 1 — аметистова друза,
	 * 2 — давнє вогнище мандрівника, 3 — обвал, з-під якого видно багату жилу, 4 — кістяна нора з павутинням.
	 */
	private static void grotto(Builder b, int side, int kind, WaysideSites.Site site) {
		int gx = side * 13, gy = -9, gz = 5;
		for (int i = 0; i <= 7; i++) {
			int x = side * (6 + i);
			int z = 6 + (int) Math.round(Math.sin(i * .9) * 1.5);
			int y = -10 + (i >= 3 && i <= 5 ? 1 : 0);
			b.air(x, y, z, x, y + 1, z);
			b.air(x, y, z + 1, x, y + 1, z + 1);
			b.set(x, y - 1, z, ground(b, x, y - 1, z));
		}
		ellipsoid(b, gx, gy, gz, 5, 3, 5, STONE.defaultBlockState());
		int fy = gy - 3 + 1;
		switch (kind) {
			case 0 -> {
				for (int x = gx - 2; x <= gx + 2; x++)
					for (int z = gz - 2; z <= gz + 2; z++) {
						boolean rim = Math.abs(x - gx) == 2 || Math.abs(z - gz) == 2;
						b.set(x, fy - 3, z, CLAY.defaultBlockState());
						b.set(x, fy - 2, z, rim ? CLAY.defaultBlockState() : WATER.defaultBlockState());
						b.set(x, fy - 1, z, rim ? (hash(b, x, 0, z, 79) % 2 == 0 ? MOSS_BLOCK : CLAY).defaultBlockState() : WATER.defaultBlockState());
					}
				WaysideWells.cache(b, gx, fy - 2, gz, new ItemStack(Items.PRISMARINE_SHARD, 3), new ItemStack(Items.GLOW_BERRIES, 6), new ItemStack(Economy.copper, 4));
				b.set(gx, fy - 1, gz, WATER.defaultBlockState());
				b.set(gx + 1, fy + 2, gz, GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.UP, true));
			}
			case 1 -> {
				for (int x = gx - 4; x <= gx + 4; x++)
					for (int z = gz - 4; z <= gz + 4; z++)
						for (int y = fy - 1; y <= fy + 5; y++) {
							if (!b.get(x, y, z).isAir())
								continue;
							for (Direction dir : Direction.values()) {
								int nx = x + dir.getStepX(), ny = y + dir.getStepY(), nz = z + dir.getStepZ();
								var n = b.get(nx, ny, nz);
								if (!n.isAir() && stony(n) || n.is(STONE) || n.is(ANDESITE) || n.is(TUFF)) {
									int h = hash(b, nx, ny, nz, 83) % 10;
									b.set(nx, ny, nz, (h < 6 ? AMETHYST_BLOCK : h < 8 ? CALCITE : BUDDING_AMETHYST).defaultBlockState());
									if (h < 3 && dir == DOWN)
										b.set(x, y, z, AMETHYST_CLUSTER.defaultBlockState().setValue(BlockStateProperties.FACING, UP));
								}
							}
						}
			}
			case 2 -> {
				b.set(gx, fy, gz, CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
				b.set(gx - 2, fy, gz, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Z));
				b.set(gx + 2, fy, gz + 1, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
				b.set(gx, fy, gz - 2, BROWN_CARPET.defaultBlockState());
				b.set(gx + 1, fy, gz - 2, BROWN_CARPET.defaultBlockState());
				b.set(gx - 2, fy + 2, gz - 2, LANTERN.defaultBlockState());
				b.set(gx - 2, fy + 1, gz - 2, COBBLESTONE_WALL.defaultBlockState());
				b.set(gx - 2, fy, gz - 2, COBBLESTONE_WALL.defaultBlockState());
				WaysideWells.cache(b, gx + 2, fy, gz - 2, new ItemStack(Items.BREAD, 3), new ItemStack(Items.TORCH, 8), new ItemStack(Items.MAP));
			}
			case 3 -> {
				for (int x = gx - 3; x <= gx + 3; x++)
					for (int z = gz - 3; z <= gz + 3; z++) {
						int h = hash(b, x, 0, z, 89) % 10;
						int pile = 3 - (Math.abs(x - gx - 1) + Math.abs(z - gz)) / 2;
						for (int y = fy; y < fy + pile; y++)
							if (b.get(x, y, z).isAir())
								b.set(x, y, z, (h < 4 ? GRAVEL : h < 8 ? COBBLESTONE : TUFF).defaultBlockState());
					}
				// жила в розламі стіни
				for (int y = fy; y <= fy + 3; y++)
					for (int z = gz - 2; z <= gz + 2; z++) {
						int x = gx + side * 5;
						if (stony(b.get(x, y, z)))
							b.set(x, y, z, ((y + z) % 3 == 0 ? GOLD_ORE : (y + z) % 3 == 1 ? IRON_ORE : COPPER_ORE).defaultBlockState());
					}
				WaysideWells.cache(b, gx - 2, fy, gz + 2, new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.COAL, 6));
			}
			default -> {
				for (int i = 0; i < 6; i++) {
					int x = gx - 3 + hash(b, i, 1, 0, 97) % 7, z = gz - 3 + hash(b, i, 2, 0, 97) % 7;
					if (b.get(x, fy, z).isAir())
						b.set(x, fy, z, i % 3 == 0 ? BONE_BLOCK.defaultBlockState() : COBWEB.defaultBlockState());
				}
				b.set(gx, fy, gz + 2, SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, 8));
				b.set(gx + 1, fy + 3, gz - 1, COBWEB.defaultBlockState());
				b.set(gx - 1, fy + 3, gz + 1, COBWEB.defaultBlockState());
				WaysideWells.cache(b, gx - 1, fy, gz + 2, new ItemStack(Items.ARROW, 9), new ItemStack(Items.BONE_MEAL, 6), new ItemStack(Items.NAME_TAG));
			}
		}
		life(b, gx, gy, gz, 5, 5, false);
	}

	private static void bear(Builder b, CompoundTag data) {
		ellipsoid(b, 0, -7, 6, 8, 4, 7, COARSE_DIRT.defaultBlockState());
		b.set(-2, -10, 5, BONE_BLOCK.defaultBlockState());
		b.set(3, -10, 8, BONE_BLOCK.defaultBlockState());
		for (int z = 5; z < 9; z++)
			b.set(6, -8, z, POINTED_DRIPSTONE.defaultBlockState());
		if (b.level instanceof ServerLevel level) {
			var bear = EntityType.POLAR_BEAR.create(level);
			if (bear != null) {
				bear.moveTo(b.world(0, -10, 7), 180, 0);
				bear.setCustomName(Component.literal("Подертий ведмідь"));
				bear.setPersistenceRequired();
				bear.getPersistentData().putLong(BEAR, data.getLong("At"));
				bear.getAttribute(Attributes.MAX_HEALTH).setBaseValue(54);
				bear.setHealth(54);
				level.addFreshEntity(bear);
			}
		}
		WaysideWells.cache(b, -5, -10, 8, new ItemStack(Items.LEATHER, 4), new ItemStack(Items.HONEYCOMB, 2));
	}

	private static void home(Builder b, CompoundTag data) {
		ellipsoid(b, 0, -8, 5, 7, 3, 6, COBBLESTONE.defaultBlockState());
		b.walls(-4, -10, 3, 4, -7, 8, SPRUCE_PLANKS.defaultBlockState());
		b.door(0, -10, 3, SPRUCE_DOOR.defaultBlockState(), NORTH);
		b.fill(-3, -11, 4, 3, -11, 7, SPRUCE_PLANKS.defaultBlockState());
		b.set(2, -10, 6, Builder.facing(SMOKER.defaultBlockState(), WEST));
		b.set(2, -10, 5, CRAFTING_TABLE.defaultBlockState());
		b.set(2, -9, 5, LANTERN.defaultBlockState());
		b.bed(-2, -10, 5, BROWN_BED.defaultBlockState(), SOUTH);
		b.set(-2, -10, 2, WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
		WaysideWells.cache(b, 2, -10, 7, new ItemStack(Items.BREAD, 2), new ItemStack(Items.POTATO, 4));
		WaysideResidents.add(b, data, "hermit", "Відлюдник Юхим", 0, -10, 6, -1, -10, 2);
	}

	private static void treasure(Builder b) {
		ellipsoid(b, 0, -8, 5, 8, 3, 7, GRAVEL.defaultBlockState());
		for (int n = -2; n <= 5; n++)
			b.set(n, -11, 4 + n / 2, COARSE_DIRT.defaultBlockState());
		b.fill(5, -10, 6, 5, -8, 8, TUFF.defaultBlockState());
		b.set(5, -10, 7, Builder.facing(SPRUCE_TRAPDOOR.defaultBlockState(), EAST).setValue(BlockStateProperties.OPEN, true));
		WaysideWells.cache(b, 6, -10, 7, new ItemStack(Economy.silver, 5), new ItemStack(Items.AMETHYST_SHARD, 4), new ItemStack(Items.WRITABLE_BOOK));
	}

	private static void traps(Builder b, CompoundTag data) {
		ellipsoid(b, 0, -8, 7, 6, 3, 7, DEEPSLATE_BRICKS.defaultBlockState());
		b.air(-1, -13, 5, 1, -11, 7);
		b.set(-2, -10, 5, STONE_PRESSURE_PLATE.defaultBlockState());
		b.set(-2, -7, 5, GRAVEL.defaultBlockState());
		b.set(-2, -8, 5, Builder.slab(DEEPSLATE_BRICK_SLAB.defaultBlockState(), true));
		b.fill(2, -11, 4, 2, -11, 8, MOSSY_STONE_BRICKS.defaultBlockState());
		data.putLong("Trap", b.world(-2, -10, 5).asLong());
		WaysideWells.cache(b, 1, -10, 10, new ItemStack(Items.IRON_INGOT, 5), new ItemStack(Items.TRIPWIRE_HOOK, 2));
	}

	private static void flooded(Builder b, CompoundTag data) {
		ellipsoid(b, 0, -8, 6, 9, 3, 8, STONE.defaultBlockState());
		b.fill(-4, -11, 3, 4, -11, 9, PRISMARINE.defaultBlockState());
		b.fill(-4, -10, 3, 4, -9, 9, WATER.defaultBlockState());
		b.walls(-5, -10, 2, 5, -10, 10, STONE.defaultBlockState());
		b.walls(-5, -9, 2, 5, -9, 10, STONE.defaultBlockState());
		b.air(-1, -10, 2, 1, -8, 2);
		b.fill(-1, -11, 2, 1, -11, 2, SPRUCE_PLANKS.defaultBlockState());
		b.fill(-1, -9, 10, 1, -9, 10, SPRUCE_PLANKS.defaultBlockState());
		b.set(-2, -9, 1, LEVER.defaultBlockState());
		data.putLong("Control", b.world(-2, -9, 1).asLong());
		b.set(0, -8, 10, LANTERN.defaultBlockState());
		WaysideWells.cache(b, 1, -10, 12, new ItemStack(Items.NAUTILUS_SHELL), new ItemStack(Items.STRING, 5));
	}

	private static void burial(Builder b, CompoundTag data) {
		ellipsoid(b, 0, -8, 6, 7, 3, 6, CHISELED_STONE_BRICKS.defaultBlockState());
		for (int x : new int[] {-3, 3})
			for (int z : new int[] {4, 8}) {
				b.fill(x, -10, z, x, -8, z, MOSSY_STONE_BRICKS.defaultBlockState());
				b.set(x, -7, z, CHISELED_STONE_BRICKS.defaultBlockState());
			}
		WaysideWells.cache(b, 0, -10, 8, new ItemStack(Items.BONE, 4), new ItemStack(Economy.copper, 6));
		b.set(0, -9, 8, Builder.slab(STONE_BRICK_SLAB.defaultBlockState(), false));
		data.putLong("Control", b.world(0, -9, 8).asLong());
	}

	private static void smugglers(Builder b, CompoundTag data) {
		ellipsoid(b, 0, -8, 6, 8, 3, 7, PACKED_MUD.defaultBlockState());
		for (int x = -4; x <= 4; x += 2)
			WaysideWells.cache(b, x, -10, 8, new ItemStack(Items.WHEAT, 3), new ItemStack(Items.STRING, 2));
		b.fill(-3, -11, 4, 3, -11, 6, SPRUCE_PLANKS.defaultBlockState());
		b.set(0, -10, 6, CRAFTING_TABLE.defaultBlockState());
		b.set(0, -9, 6, LANTERN.defaultBlockState());
		b.bed(-3, -10, 5, GRAY_BED.defaultBlockState(), NORTH);
		b.bed(3, -10, 5, GRAY_BED.defaultBlockState(), NORTH);
		WaysideResidents.add(b, data, "smuggler1", "Данило із ярів", -1, -10, 6, -1, -10, -6);
		WaysideResidents.add(b, data, "smuggler2", "Степан Тихий", 2, -10, 4, 1, -10, -7);
	}

	private static void mushrooms(Builder b) {
		ellipsoid(b, 0, -7, 6, 10, 4, 8, MYCELIUM.defaultBlockState());
		for (int x : new int[] {-5, 0, 5}) {
			int z = x == 0 ? 8 : 5;
			b.fill(x, -10, z, x, -7, z, MUSHROOM_STEM.defaultBlockState());
			b.fill(x - 2, -7, z - 2, x + 2, -7, z + 2, x == 0 ? BROWN_MUSHROOM_BLOCK.defaultBlockState() : RED_MUSHROOM_BLOCK.defaultBlockState());
			b.set(x, -8, z - 1, SHROOMLIGHT.defaultBlockState());
			b.set(x, -10, z + 2, RED_MUSHROOM.defaultBlockState());
		}
	}

	private static void mine(Builder b, CompoundTag data) {
		ellipsoid(b, 0, -8, 5, 6, 3, 6, STONE.defaultBlockState());
		for (int z : new int[] {3, 6, 9}) {
			b.fill(-2, -10, z, -2, -7, z, SPRUCE_LOG.defaultBlockState());
			b.fill(2, -10, z, 2, -7, z, SPRUCE_LOG.defaultBlockState());
			b.fill(-2, -7, z, 2, -7, z, Builder.axis(SPRUCE_LOG.defaultBlockState(), Axis.X));
			b.set(0, -10, z, RAIL.defaultBlockState());
		}
		for (int z = 10; z <= 14; z++) {
			passage(b, 0, -10, z);
			b.set(-2, -9, z, z % 2 == 0 ? COAL_ORE.defaultBlockState() : IRON_ORE.defaultBlockState());
		}
		b.fill(-1, -10, 10, 1, -9, 11, GRAVEL.defaultBlockState());
		WaysideWells.cache(b, 1, -10, 13, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 6));
		b.set(-1, -8, 9, Builder.slab(SPRUCE_SLAB.defaultBlockState(), true));
		b.set(-1, -7, 9, GRAVEL.defaultBlockState());
		data.putLong("Brace", b.world(-1, -8, 9).asLong());
	}

	private static void valley(Builder b) {
		ellipsoid(b, 0, -6, 5, 10, 5, 8, GRASS_BLOCK.defaultBlockState());
		// світловий колодязь до самого неба, оброслий мохом і коренями
		for (int x = -1; x <= 2; x++)
			for (int z = 4; z <= 7; z++) {
				int g = b.ground(x, z);
				b.air(x, -9, z, x, g + 1, z);
			}
		for (int x = -2; x <= 3; x++)
			for (int z = 3; z <= 8; z++)
				if (x == -2 || x == 3 || z == 3 || z == 8)
					for (int y = -5; y <= b.ground(x, z) - 1; y++)
						if (!b.get(x, y, z).isAir())
							b.set(x, y, z, hash(b, x, y, z, 61) % 3 == 0 ? ROOTED_DIRT.defaultBlockState() : MOSS_BLOCK.defaultBlockState());
		b.fill(-3, -11, 7, 0, -11, 9, STONE.defaultBlockState());
		b.fill(-3, -10, 7, 0, -10, 9, WATER.defaultBlockState());
		for (int x : new int[] {-5, 5}) {
			b.fill(x, -10, 8, x, -7, 8, OAK_LOG.defaultBlockState());
			b.fill(x - 2, -7, 6, x + 1, -6, 10, FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
			b.set(x, -6, 5, MOSS_BLOCK.defaultBlockState());
			b.set(x, -7, 5, SPORE_BLOSSOM.defaultBlockState());
			b.set(x, -10, 6, MOSS_CARPET.defaultBlockState());
		}
	}

	static void use(ServerPlayer player, CompoundTag data, WaysideSites.Site kind) {
		var level = player.serverLevel();
		var at = BlockPos.of(data.getLong("At"));
		if (kind == WaysideSites.Site.FLOODED_CAVE && !data.getBoolean("Drained")) {
			data.putBoolean("Drained", true);
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, -10 - DEEP, 3), at.offset(4, -9 - DEEP, 9)))
				if (level.getBlockState(p).is(WATER))
					level.setBlockAndUpdate(p, AIR.defaultBlockState());
			SettlementData.get(level).changed();
			WaysideWells.say(player, kind, "Відкрився стік. У нижній камері тепер можна пройти по дну.");
		} else if (kind == WaysideSites.Site.BURIAL_CAVE) {
			if (!data.getBoolean("Opened")) {
				data.putBoolean("Opened", true);
				SettlementData.get(level).changed();
				if ((at.asLong() & 1) != 0) {
					var guard = EntityType.SKELETON.create(level);
					if (guard != null) {
						guard.moveTo(at.offset(2, -10 - DEEP, 7), 180, 0);
						level.addFreshEntity(guard);
					}
				}
			}
			WaysideWells.say(player, kind, "На плиті ледь видно слова: «Кого пам’ятають, той не згас». Сховище під плитою.");
		}
	}

	static void discover(ServerPlayer player, CompoundTag data, WaysideSites.Site kind) {
		var level = player.serverLevel();
		if (data.contains("Trap") && !data.getBoolean("TrapSpent")) {
			var plate = BlockPos.of(data.getLong("Trap"));
			if (!level.getBlockState(plate).is(STONE_PRESSURE_PLATE)) {
				data.putBoolean("TrapSpent", true);
				SettlementData.get(level).changed();
			} else if (plate.closerToCenterThan(player.position(), .86)) {
				data.putBoolean("TrapSpent", true);
				SettlementData.get(level).changed();
				if (kind == WaysideSites.Site.TRAP_CAVE && level.getBlockState(plate.above(3)).is(GRAVEL)
						&& level.getBlockState(plate.above(2)).is(DEEPSLATE_BRICK_SLAB)) {
					level.setBlockAndUpdate(plate.above(2), AIR.defaultBlockState());
					FallingBlockEntity.fall(level, plate.above(3), GRAVEL.defaultBlockState());
				} else player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 90, 1));
				level.playSound(null, plate, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS, .9F, .9F);
			}
		}
		if (kind == WaysideSites.Site.MUSHROOM_CAVE && player.getRandom().nextInt(7) == 0 && player.getY() < BlockPos.of(data.getLong("At")).getY() - 7) {
			BlockPos below = player.blockPosition().below();
			if (level.getBlockState(below).is(MYCELIUM)) {
				player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120));
				level.sendParticles(ParticleTypes.MYCELIUM, player.getX(), player.getY() + 1, player.getZ(), 20, 1, .9, 1, .04);
			}
		}
	}

	@SubscribeEvent
	public static void mineOrHarvest(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
		if (!(event.getPlayer() instanceof ServerPlayer player) || player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD)
			return;
		var level = player.serverLevel();
		var nearby = WaysideSites.closest(level, event.getPos(), WaysideSites.Family.CAVE, 24);
		if (nearby == null)
			return;
		BlockPos p = event.getPos();
		if (nearby.contains("Brace") && nearby.getLong("Brace") == p.asLong() && event.getState().is(SPRUCE_SLAB)
				&& level.getBlockState(p.above()).is(GRAVEL)) {
			// The gravel is above the marked brace; Minecraft gravity does the rest.
			level.playSound(null, p, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.2F, .55F);
			return;
		}
		if (nearby.getString("Kind").equals(WaysideSites.Site.MUSHROOM_CAVE.id)
				&& p.getY() < BlockPos.of(nearby.getLong("At")).getY() - 5
				&& (event.getState().is(RED_MUSHROOM) || event.getState().is(RED_MUSHROOM_BLOCK) || event.getState().is(BROWN_MUSHROOM_BLOCK))) {
			level.sendParticles(ParticleTypes.MYCELIUM, p.getX() + .5, p.getY() + .35, p.getZ() + .5, 30, .6, .6, .6, .02);
			if (!player.isCrouching())
				player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 140));
		}
	}

	@SubscribeEvent
	public static void bearTick(LivingEvent.LivingTickEvent event) {
		if (!(event.getEntity() instanceof PolarBear bear) || !(bear.level() instanceof ServerLevel level)
				|| !bear.getPersistentData().contains(BEAR) || bear.tickCount % 20 != 3)
			return;
		var watcher = level.getNearestPlayer(bear, 10);
		if (watcher != null && !watcher.isCreative() && !watcher.isSpectator()) {
			var meal = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bear.getBoundingBox().inflate(6),
					item -> item.getItem().is(Items.SALMON) || item.getItem().is(Items.COD));
			if (!meal.isEmpty() && bear.getHealth() > 22) {
				var food = meal.get(0);
				bear.setTarget(null);
				bear.getNavigation().moveTo(food, 1);
				if (bear.distanceToSqr(food) < 1.8) {
					food.getItem().shrink(1);
					if (food.getItem().isEmpty())
						food.discard();
					else food.setItem(food.getItem().copy());
				}
				return;
			}
			if (watcher.isSprinting() || !watcher.isCrouching() && watcher.distanceToSqr(bear) < 36 || bear.getHealth() < 24)
				bear.setTarget(watcher);
			if (bear.getHealth() < 22) {
				bear.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 42, 1));
				var barrier = bear.blockPosition().relative(bear.getDirection());
				if ((level.getBlockState(barrier).is(OAK_FENCE) || level.getBlockState(barrier).is(SPRUCE_FENCE))
						&& level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING))
					level.destroyBlock(barrier, true, bear);
			}
		}
	}
}
