package net.mcreator.mythologyolenchik.settlement;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;

/**
 * Катакомби під церквою Вія (ставляться, коли село обрано для історії). Люк у службовому ході → дзвонарня з чотирма
 * дзвонами (послідовність — у псалтирі дяка) → дві ґрати: до зали дзеркал (промінь із продуху треба довести до фрески —
 * вона покаже ворот заслони) і до костниці (череп, чийого імені нема в реєстрі, відкриває нішу з давньою угодою).
 * Координати — як у ViyChurch (x уздовж фасаду, z углиб), підлога катакомб на FLOOR.
 */
final class ViyCatacombs {
	static final int FLOOR = -9;
	static final String PSALTER = "Псалтир дяка", REGISTER = "Реєстр поховань", PLAN = "Креслення заслони", CONTRACT = "Давня угода";
	private static final int[] BELL_X = {0, 2, 4, 6};
	private static final int BELL_Z = 19;
	private static final String[] RANK = {"", "найменший", "малий", "середній", "великий"};
	/** Черепи: {x, z, бік стіни (0 — захід, 1 — схід, 2 — південь)}. */
	private static final int[][] SKULLS = {{0, 29, 0}, {0, 31, 0}, {0, 33, 0}, {6, 29, 1}, {6, 31, 1}, {6, 33, 1}, {2, 33, 2}, {4, 33, 2}};
	private static final String[] NAMES = {"Оникій Гнида", "Харитон Дзюба", "Мокрина Лутай", "Пріська Ворона", "Северин Кулик", "Устим Барабаш",
			"Явдоха Мирна", "Гордій Сита"};
	/** Дзеркала: {x, z, правильний локальний бік (0 N, 1 E, 2 S, 3 W)}; два останні — зайві. */
	private static final int[][] MIRRORS = {{11, 21, 0}, {13, 21, 2}, {13, 25, 3}, {9, 19, 1}, {10, 23, 0}};
	private static final int SOURCE_X = 11, SOURCE_Z = 17, TARGET_X = 7, TARGET_Z = 25;

	private ViyCatacombs() {
	}

	static BlockPos at(Building church, int x, int y, int z) {
		return ViyChurch.at(church, x, y, z);
	}

	private static Direction local(Building church, int side) {
		Direction n = church.facing();
		return switch (side) {
			case 1 -> n.getClockWise();
			case 2 -> n.getOpposite();
			case 3 -> n.getCounterClockWise();
			default -> n;
		};
	}

	// ================================================================== відповіді (від зерна села)

	/** Ранг (1–4, «голоси») кожного з чотирьох дзвонів за місцем. */
	static int rank(long seed, int bell) {
		int[][] perms = {{4, 2, 3, 1}, {1, 4, 2, 3}, {3, 1, 4, 2}, {2, 3, 1, 4}, {4, 1, 2, 3}, {3, 4, 1, 2}};
		return perms[Math.floorMod(seed ^ 0x2B1L, perms.length)][bell];
	}

	/** Послідовність рангів, якою дзвонять «на сполох проти нечисті». */
	static int[] sequence(long seed) {
		int[][] seqs = {{4, 4, 1, 3, 2}, {3, 1, 4, 4, 2}, {4, 2, 2, 1, 3}, {1, 3, 4, 2, 4}};
		return seqs[Math.floorMod(seed ^ 0x51DL, seqs.length)];
	}

	static int missing(long seed) { return Math.floorMod(seed ^ 0x5151L, NAMES.length); }

	static String psalterText(long seed) {
		int[] q = sequence(seed);
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < q.length; i++)
			b.append(i == 0 ? "" : i == q.length - 1 ? " і насамкінець " : ", тоді ").append(RANK[q[i]]);
		return "На полях, дрібно, рукою дяка: «Як нечисть під церквою ворушиться, дзвонять на сполох: " + b
				+ ". Під кожним дзвоном у дзвонарні стоїть стільки свічок, скільки в нього голосів: у великого — чотири, у найменшого — одна.»"
				+ "\n\nНижче інша примітка: «У залі дзеркал промінь із продуху колись показував, де ворот. У костниці лежить і той, кого не вписали в реєстр.»"
				+ "\n\n(Переказ — ігрова версія.)";
	}

	// ================================================================== будова

	static BlockPos hatch(Building church) { return ViyChurch.hatch(church); }

	static boolean build(ServerLevel level, Building church, long seed) {
		BlockPos hatch = hatch(church);
		if (hatch.getY() + FLOOR - 1 <= level.getMinBuildHeight())
			return false;
		Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
		room(blocks, church, -1, 17, 7, 27, false);
		room(blocks, church, 7, 17, 15, 27, false);
		room(blocks, church, -1, 27, 7, 34, true);
		// шахта з драбиною
		Direction ladderFace = local(church, 0);
		for (int y = FLOOR + 1; y <= -1; y++) {
			blocks.put(at(church, 2, y, 24), Blocks.STONE_BRICKS.defaultBlockState());
			blocks.put(at(church, 2, y, 23), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, ladderFace));
			if (y > FLOOR + 5) {
				for (int[] d : new int[][] {{1, 0}, {3, 0}, {0, -1} })
					blocks.putIfAbsent(at(church, 2 + d[0], y, 23 + d[1]), Blocks.STONE_BRICKS.defaultBlockState());
			}
		}
		// ґрати з дзвонарні
		for (int y = FLOOR + 1; y <= FLOOR + 3; y++) {
			blocks.put(at(church, 7, y, 22), Blocks.IRON_BARS.defaultBlockState());
			blocks.put(at(church, 3, y, 27), Blocks.IRON_BARS.defaultBlockState());
		}
		// дзвони і свічки-«голоси»
		for (int i = 0; i < BELL_X.length; i++) {
			blocks.put(at(church, BELL_X[i], FLOOR + 4, BELL_Z), Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
					.setValue(BellBlock.FACING, local(church, 1)));
			blocks.put(at(church, BELL_X[i], FLOOR + 1, BELL_Z - 1), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, rank(seed, i))
					.setValue(CandleBlock.LIT, true));
		}
		// зала дзеркал: продух зі світлом, фреска, дзеркала (перші три — не на своєму боці)
		blocks.put(at(church, SOURCE_X, FLOOR + 1, SOURCE_Z), Blocks.SHROOMLIGHT.defaultBlockState());
		blocks.put(at(church, SOURCE_X, FLOOR + 2, SOURCE_Z), Blocks.IRON_BARS.defaultBlockState());
		blocks.put(at(church, TARGET_X, FLOOR + 1, TARGET_Z), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
		blocks.put(at(church, TARGET_X, FLOOR + 2, TARGET_Z), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
		for (int i = 0; i < MIRRORS.length; i++) {
			int start = Math.floorMod(MIRRORS[i][2] + 1 + (int) Math.floorMod(seed >> (i * 3), 3L), 4);
			blocks.put(at(church, MIRRORS[i][0], FLOOR + 1, MIRRORS[i][1]), GraveContent.mirror.defaultBlockState()
					.setValue(ViyBlocks.Mirror.FACING, local(church, start)));
		}
		// костниця: черепи на кістяних полицях, скриня з реєстром
		for (int[] sk : SKULLS) {
			int side = sk[2] == 0 ? 1 : sk[2] == 1 ? 3 : 0;
			blocks.put(at(church, sk[0], FLOOR + 2, sk[1]), Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, local(church, side)));
			blocks.put(at(church, sk[0], FLOOR + 1, sk[1]), Blocks.BONE_BLOCK.defaultBlockState());
		}
		blocks.put(at(church, 1, FLOOR + 1, 28), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, local(church, 1)));
		// перевірка: лише природне каміння й наш фундамент, без рідин і сховищ
		for (BlockPos cell : blocks.keySet()) {
			if (!level.isLoaded(cell) || level.getBlockEntity(cell) != null)
				return false;
			BlockState old = level.getBlockState(cell);
			if (old.getDestroySpeed(level, cell) < 0)
				return false;
			if (!Builder.natural(old) && old.getFluidState().isEmpty()
					&& !old.is(Blocks.COBBLESTONE) && !old.is(Blocks.STONE_BRICKS) && !old.is(Blocks.ANDESITE)
					&& !old.is(Blocks.POLISHED_ANDESITE) && !old.is(Blocks.SMOOTH_STONE)
					&& cell.getY() < hatch.getY() - 4)
				return false;
		}
		blocks.forEach((pos, st) -> { if (!st.isAir()) level.setBlock(pos, st, 2); });
		blocks.forEach((pos, st) -> { if (st.isAir()) level.setBlock(pos, st, 2); });
		book(level, at(church, 1, FLOOR + 1, 28), REGISTER, "Паламар", registerText(seed));
		return true;
	}

	private static String registerText(long seed) {
		StringBuilder b = new StringBuilder("Тут лежать ті, кого відспівано за чином:\n");
		int miss = missing(seed);
		for (int i = 0; i < NAMES.length; i++)
			if (i != miss)
				b.append("— ").append(NAMES[i]).append('\n');
		b.append("\nНа звороті: «Кого нема в реєстрі — того душа не відспівана. Торкнися його черепа, присівши, і назви на ім'я.»");
		return b.toString();
	}

	private static void room(Map<BlockPos, BlockState> blocks, Building church, int x0, int z0, int x1, int z1, boolean bones) {
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++)
				for (int y = FLOOR; y <= FLOOR + 5; y++) {
					boolean shell = x == x0 || x == x1 || z == z0 || z == z1 || y == FLOOR || y == FLOOR + 5;
					BlockState wall = switch (Math.floorMod(x * 31 + y * 13 + z * 19, 11)) {
						case 0, 1 -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
						case 2, 3 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
						case 4 -> bones ? Blocks.BONE_BLOCK.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
						default -> Blocks.STONE_BRICKS.defaultBlockState();
					};
					BlockPos at = at(church, x, y, z);
					if (shell)
						blocks.putIfAbsent(at, wall);
					else
						blocks.put(at, Blocks.AIR.defaultBlockState());
				}
		blocks.put(at(church, x0 + 2, FLOOR + 4, z1 - 2), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	static void book(ServerLevel level, BlockPos pos, String title, String author, String text) {
		if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
			chest.setItem(13, book(title, author, text));
			chest.setChanged();
		}
	}

	static ItemStack book(String title, String author, String... pages) {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		CompoundTag tag = book.getOrCreateTag();
		tag.putString("title", title);
		tag.putString("author", author);
		ListTag list = new ListTag();
		for (String page : pages)
			list.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(page))));
		tag.put("pages", list);
		tag.putBoolean("resolved", true);
		return book;
	}

	static void give(ServerPlayer player, ItemStack stack) {
		if (!player.addItem(stack))
			player.drop(stack, false);
	}

	static boolean holds(ServerPlayer player, String title) {
		for (ItemStack s : new ItemStack[] {player.getMainHandItem(), player.getOffhandItem()})
			if (s.is(Items.WRITTEN_BOOK) && s.hasTag() && title.equals(s.getTag().getString("title")))
				return true;
		return false;
	}

	static boolean has(ServerPlayer player, String title) {
		for (ItemStack s : player.getInventory().items)
			if (s.is(Items.WRITTEN_BOOK) && s.hasTag() && title.equals(s.getTag().getString("title")))
				return true;
		return holds(player, title);
	}

	// ================================================================== загадки

	/** ПКМ у катакомбах. true — подію поглинуто. */
	static boolean use(ServerPlayer player, Building church, BlockPos pos, CompoundTag state, long seed, SettlementData data) {
		ServerLevel level = player.serverLevel();
		for (int i = 0; i < BELL_X.length; i++)
			if (pos.equals(at(church, BELL_X[i], FLOOR + 4, BELL_Z))) {
				ring(player, church, state, seed, i, data);
				return true;
			}
		for (int i = 0; i < SKULLS.length; i++)
			if (pos.equals(at(church, SKULLS[i][0], FLOOR + 2, SKULLS[i][1])) || pos.equals(at(church, SKULLS[i][0], FLOOR + 1, SKULLS[i][1]))) {
				skull(player, church, state, seed, i, data);
				return true;
			}
		if (pos.equals(at(church, TARGET_X, FLOOR + 1, TARGET_Z)) || pos.equals(at(church, TARGET_X, FLOOR + 2, TARGET_Z))) {
			player.displayClientMessage(Component.literal(state.getBoolean("Mirrors") ? "На фресці — ворот заслони і ланцюг, що тягнеться під склепіння."
					: "Стерта фреска. Видно лише обрис стовпа й колеса."), true);
			return true;
		}
		return false;
	}

	private static void ring(ServerPlayer player, Building church, CompoundTag state, long seed, int bell, SettlementData data) {
		ServerLevel level = player.serverLevel();
		int r = rank(seed, bell);
		BlockPos at = at(church, BELL_X[bell], FLOOR + 4, BELL_Z);
		level.playSound(null, at, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.6F, new float[] {1, 1.2F, .95F, .75F, .55F}[r]);
		level.blockEvent(at, Blocks.BELL, 1, local(church, 2).get3DDataValue());
		if (state.getBoolean("Bells"))
			return;
		int[] seq = sequence(seed);
		int done = state.getInt("BellStep");
		if (seq[done] == r) {
			done++;
			if (done == seq.length) {
				state.putBoolean("Bells", true);
				state.remove("BellStep");
				for (int y = FLOOR + 1; y <= FLOOR + 3; y++) {
					level.removeBlock(at(church, 7, y, 22), false);
					level.removeBlock(at(church, 3, y, 27), false);
				}
				level.playSound(null, at, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1F, .6F);
				player.displayClientMessage(Component.literal("Дзвони відгули на сполох. Обидві ґрати піднялися."), true);
				for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
					ViyStory.bellsRung(p);
			} else
				state.putInt("BellStep", done);
		} else {
			state.putInt("BellStep", 0);
			level.playSound(null, at, GraveContent.viyRumble, SoundSource.HOSTILE, .7F, 1.1F);
			player.displayClientMessage(Component.literal("Дзвони загули не в лад, і щось під підлогою відповіло. Почни спочатку."), true);
		}
		data.changed();
	}

	private static void skull(ServerPlayer player, Building church, CompoundTag state, long seed, int i, SettlementData data) {
		if (!player.isShiftKeyDown() || state.getBoolean("Ossuary")) {
			player.displayClientMessage(Component.literal("Напис під черепом: «" + NAMES[i] + "»."), true);
			return;
		}
		ServerLevel level = player.serverLevel();
		if (i != missing(seed)) {
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
			level.playSound(null, player.blockPosition(), GraveContent.upyrWhisper, SoundSource.HOSTILE, .8F, .7F);
			player.displayClientMessage(Component.literal(NAMES[i] + " у реєстрі є. Свічки в костниці на мить пригасли."), true);
			return;
		}
		state.putBoolean("Ossuary", true);
		BlockPos niche = at(church, 3, FLOOR + 1, 34);
		level.setBlockAndUpdate(niche.above(), Blocks.AIR.defaultBlockState());
		level.setBlockAndUpdate(niche, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, local(church, 0)));
		book(level, niche, CONTRACT, "Без підпису", contractText());
		level.playSound(null, niche, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1F, .6F);
		level.sendParticles(ParticleTypes.SOUL, niche.getX() + .5, niche.getY() + 1, niche.getZ() + .5, 12, .3, .4, .3, .02);
		player.displayClientMessage(Component.literal("«" + NAMES[i] + "», — сказав ти. У південній стіні відсунувся камінь."), true);
		data.changed();
	}

	static String contractText() {
		return "Давня угода громади з Тим, що під землею (ігрова версія).\n\nПоки церква мовчить один рік — без дзвону і без читання над мертвими, — "
				+ "Він не підійме очей на живих. Хто покаже цей лист Йому, коли повіки підняті, той укладе угоду знову. Ціна — тиша.";
	}

	/** Повернуте дзеркало: перевірити промінь одразу. */
	static void mirrorTurned(ServerPlayer player, Building church, CompoundTag state, SettlementData data) {
		if (beam(player.serverLevel(), church, true) && !state.getBoolean("Mirrors")) {
			state.putBoolean("Mirrors", true);
			ServerLevel level = player.serverLevel();
			BlockPos t = at(church, TARGET_X, FLOOR + 1, TARGET_Z);
			level.setBlockAndUpdate(t, Blocks.SHROOMLIGHT.defaultBlockState());
			level.playSound(null, t, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, .7F);
			player.displayClientMessage(Component.literal("Промінь ліг на фреску: ворот заслони біля правого стовпа, а ланцюг із нього зірвано."), false);
			give(player, book(PLAN, "Невідомий майстер",
					"Залізна заслона лежить у пазах під склепінням між першою парою стовпів. Опускає її ворот біля правого стовпа, з боку місця читання.",
					"Ланцюг ворота хтось зірвав. Новий ланцюг навити на барабан — і заслону можна буде скинути одним рухом, коли Він підніме повіки. "
							+ "За престолом є службовий хід і паламарські двері надвір: так виводять читця."));
			data.changed();
		}
	}

	/** Простежити промінь; draw — показати частинками. true, якщо він дійшов до фрески. */
	static boolean beam(ServerLevel level, Building church, boolean draw) {
		BlockPos at = at(church, SOURCE_X, FLOOR + 1, SOURCE_Z);
		Direction dir = local(church, 2);
		BlockPos target = at(church, TARGET_X, FLOOR + 1, TARGET_Z);
		for (int i = 0; i < 40; i++) {
			at = at.relative(dir);
			if (draw)
				level.sendParticles(ParticleTypes.END_ROD, at.getX() + .5, at.getY() + .55, at.getZ() + .5, 1, .05, .05, .05, 0);
			if (at.equals(target))
				return true;
			BlockState st = level.getBlockState(at);
			if (st.getBlock() instanceof ViyBlocks.Mirror) {
				Direction out = ViyBlocks.Mirror.reflect(st, dir);
				if (out == null)
					return false;
				dir = out;
				continue;
			}
			if (!st.isAir())
				return false;
		}
		return false;
	}

	static boolean inMirrorHall(Building church, Vec3 p) {
		BlockPos a = at(church, 8, FLOOR + 1, 18), b = at(church, 14, FLOOR + 4, 26);
		return p.x >= Math.min(a.getX(), b.getX()) && p.x <= Math.max(a.getX(), b.getX()) + 1 && p.z >= Math.min(a.getZ(), b.getZ())
				&& p.z <= Math.max(a.getZ(), b.getZ()) + 1 && p.y > a.getY() - 1 && p.y < b.getY() + 1;
	}
}
