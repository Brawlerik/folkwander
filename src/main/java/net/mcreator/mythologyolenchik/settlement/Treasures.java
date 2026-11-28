package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Скарбниці TR01–TR10 (документ «Прогресія», VIII): рідкісні, по 1–2 типи на регіон, без NPC, квестів і XP; лут — один раз.
 *
 * Один рушій для всіх (VIII.3 — «ті ж типи акторів, не 10 рушіїв»): у записі локації — список приймачів
 * Recv[{P, T, S}] (позиція, типи через «|», номер кроку). Типи: line (вервечка), use (ручка/важіль руками),
 * ember1/ember2 (Жаринка I/II), bind (Путування II), shift2/shift3 (Зрушення II/III), ward (Обережне коло на мітці).
 * Кроки йдуть по черзі; Window > 0 — скільки тіків можна між сусідніми кроками (інакше механізм вертається).
 * Усі кроки — розв'язано: Gates (прибрати), Opens (відчинити люки), Lift (перенести вміст скрині), Slide (зсунути плиту).
 * Захист — у WindSpire.broken/explode на всі локації родини TREASURE у межах Box (блоки зі списку guarded).
 *
 * TR06 «Ніша віддзеркалення» відкладено, як велить документ, доки нема чарівного дзеркальця.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Treasures {
	private Treasures() {
	}

	@SubscribeEvent
	public static void hooks(ServerAboutToStartEvent event) {
		net.mcreator.mythologyolenchik.tool.SpiderLine.HOOKS = (p, pos) -> Belfry.hook(p, pos) || receive(p, pos, "line");
		net.mcreator.mythologyolenchik.quest.SpellEffects.RECEIVER = Treasures::receive;
		net.mcreator.mythologyolenchik.tool.GnomeWedge.HOOKS = Treasures::receive;
	}

	// ------------------------------------------------------------------ вибір і будова

	static WaysideSites.Site pick(Holder<Biome> biome, boolean forest, long seed) {
		var random = RandomSource.create(seed);
		int roll = random.nextInt(100);
		if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH))
			return null;
		if (biome.value().coldEnoughToSnow(net.minecraft.core.BlockPos.ZERO.atY(64)))
			return WaysideSites.Site.ICE_CELLAR;
		if (biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL))
			return roll < 50 ? WaysideSites.Site.WIND_SPIRE : roll < 80 ? WaysideSites.Site.TWO_CLIFFS : WaysideSites.Site.THREE_WEIGHTS;
		if (biome.is(BiomeTags.IS_SAVANNA) || biome.is(BiomeTags.IS_BADLANDS))
			return WaysideSites.Site.THREE_WEIGHTS;
		if (biome.is(net.minecraft.world.level.biome.Biomes.SWAMP) || biome.is(net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP)
				|| biome.is(net.minecraft.world.level.biome.Biomes.DARK_FOREST))
			return WaysideSites.Site.THRESHOLD;
		if (forest)
			return roll < 40 ? WaysideSites.Site.THRESHOLD : null;
		return roll < 30 ? WaysideSites.Site.BELFRY : roll < 55 ? WaysideSites.Site.BARROW_STONE : roll < 80 ? WaysideSites.Site.MILLER_CHEST
				: WaysideSites.Site.FLOODED_SHAFT;
	}

	static void build(Builder b, CompoundTag state, WaysideSites.Site site) {
		switch (site) {
			case WIND_SPIRE -> WindSpire.build(b, state);
			case BELFRY -> Belfry.build(b, state);
			case BARROW_STONE -> barrow(b, state);
			case ICE_CELLAR -> iceCellar(b, state);
			case MILLER_CHEST -> millerChest(b, state);
			case TWO_CLIFFS -> twoCliffs(b, state);
			case THREE_WEIGHTS -> threeWeights(b, state);
			case THRESHOLD -> threshold(b, state);
			case FLOODED_SHAFT -> floodedShaft(b, state);
			default -> Story.build(b, state, site);
		}
	}

	static boolean guarded(Block block) {
		return block == BRICKS || block == BRICK_SLAB || block == MOSSY_COBBLESTONE || block == CHAIN || block == IRON_BARS || block == BELL
				|| block == SPRUCE_LOG || block == SPRUCE_STAIRS || block == SPRUCE_PLANKS || block == GRAVEL || block == COBBLESTONE_SLAB
				|| block == POLISHED_ANDESITE || block == ANDESITE || block == BLUE_ICE || block == LEVER || block == CUT_COPPER || block == WEATHERED_CUT_COPPER
				|| block == STONE || block == CHISELED_STONE_BRICKS || block == MUD_BRICKS || block == DARK_OAK_LOG || block == DARK_OAK_PLANKS
				|| block == CAMPFIRE || block == SPRUCE_FENCE || block == STRIPPED_SPRUCE_LOG || block == POLISHED_DEEPSLATE || block == TUFF
				|| block == SPRUCE_TRAPDOOR || block == SMOOTH_STONE || block == DARK_OAK_SLAB || block == STONE_BRICKS || block == STONE_BRICK_WALL
				|| block == IRON_TRAPDOOR || block == SMOOTH_STONE_SLAB || block == SPRUCE_SLAB || block == STRIPPED_SPRUCE_LOG || block == CHEST || block == BARREL;
	}

	// ------------------------------------------------------------------ помічники будови

	private static void box(Builder b, CompoundTag state, int x1, int y1, int z1, int x2, int y2, int z2) {
		BlockPos lo = b.world(x1, y1, z1), hi = b.world(x2, y2, z2);
		state.putIntArray("Box", new int[] {Math.min(lo.getX(), hi.getX()), Math.min(lo.getY(), hi.getY()), Math.min(lo.getZ(), hi.getZ()),
				Math.max(lo.getX(), hi.getX()), Math.max(lo.getY(), hi.getY()), Math.max(lo.getZ(), hi.getZ())});
	}

	private static void recv(Builder b, CompoundTag state, int x, int y, int z, int step, String types) {
		ListTag list = state.getList("Recv", Tag.TAG_COMPOUND);
		CompoundTag r = new CompoundTag();
		r.putLong("P", b.world(x, y, z).asLong());
		r.putString("T", types);
		r.putInt("S", step);
		list.add(r);
		state.put("Recv", list);
		state.putInt("Need", Math.max(state.getInt("Need"), step + 1));
	}

	private static void add(CompoundTag state, String key, BlockPos pos) {
		long[] old = state.getLongArray(key), next = java.util.Arrays.copyOf(old, old.length + 1);
		next[old.length] = pos.asLong();
		state.putLongArray(key, next);
	}

	private static void chest(Builder b, int x, int y, int z, Direction facing, ItemStack... items) {
		b.set(x, y, z, CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
		if (b.level.getBlockEntity(b.world(x, y, z)) instanceof Container c)
			for (int i = 0; i < items.length; i++)
				c.setItem(i * 3 % 27, items[i]);
	}

	private static ItemStack book(RandomSource random, int level) {
		ItemStack book = new ItemStack(Items.BOOK);
		return EnchantmentHelper.enchantItem(random, book, level, false);
	}

	private static RandomSource rnd(Builder b) {
		return RandomSource.create(b.world(0, 0, 0).asLong() * 31 + 7);
	}

	private static BlockState lever(Direction facing) {
		return LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, facing);
	}

	// ------------------------------------------------------------------ TR02 «Камінь під курганом» — Зрушення II

	private static void barrow(Builder b, CompoundTag state) {
		// курган ~ радіус 5, висота 3
		for (int x = -5; x <= 5; x++)
			for (int z = -5; z <= 5; z++) {
				double r = Math.sqrt(x * x + z * z);
				int h = (int) Math.round(3.2 - r * .62);
				b.foundation(x, 0, z, DIRT.defaultBlockState());
				for (int y = 1; y <= h; y++)
					b.set(x, y, z, y == h ? GRASS_BLOCK.defaultBlockState() : DIRT.defaultBlockState());
			}
		// ніша з двома скринями
		b.fill(-2, 0, 0, 2, 3, 4, ANDESITE.defaultBlockState());
		b.air(-1, 1, 1, 1, 2, 3);
		b.fill(-1, 0, 1, 1, 0, 3, POLISHED_ANDESITE.defaultBlockState());
		RandomSource r = rnd(b);
		chest(b, -1, 1, 1, Direction.SOUTH, new ItemStack(Items.GOLD_INGOT, 5), new ItemStack(Items.DIAMOND, 1 + r.nextInt(2)), new ItemStack(Items.EMERALD, 4));
		chest(b, 1, 1, 1, Direction.SOUTH, new ItemStack(Items.AMETHYST_SHARD, 6), new ItemStack(Economy.silver, 6),
				r.nextInt(3) == 0 ? book(r, 15) : new ItemStack(Items.GOLDEN_CARROT, 6));
		b.set(0, 1, 2, SKELETON_SKULL.defaultBlockState());
		// плита в пазах (південна грань) і паз праворуч
		b.fill(-1, 1, 4, 1, 2, 4, MOSSY_COBBLESTONE.defaultBlockState());
		b.fill(-2, 3, 4, 4, 3, 4, POLISHED_ANDESITE.defaultBlockState());
		b.fill(-2, 0, 4, 4, 0, 4, POLISHED_ANDESITE.defaultBlockState());
		b.fill(2, 1, 4, 4, 2, 4, DIRT.defaultBlockState());
		for (int x = -1; x <= 1; x++)
			for (int y = 1; y <= 2; y++)
				recv(b, state, x, y, 4, 0, "shift2");
		CompoundTag slide = new CompoundTag();
		slide.putLong("From", b.world(-1, 1, 4).asLong());
		slide.putLong("To", b.world(2, 1, 4).asLong());
		state.put("Slide", slide);
		state.putString("Msg", "Плита з глухим скреготом поїхала пазом — відкрилась низька ніша.");
		state.putString("Hint", "Курган: у боці — плита в кам'яних пазах, наче її колись зсували.");
		box(b, state, -6, -1, -6, 6, 6, 6);
	}

	// ------------------------------------------------------------------ TR04 «Крижаний погріб» — Жаринка II

	private static void iceCellar(Builder b, CompoundTag state) {
		BlockState stone = COBBLESTONE.defaultBlockState();
		for (int x = -3; x <= 3; x++)
			for (int z = -3; z <= 3; z++) {
				b.foundation(x, 0, z, stone);
				b.clearNatural(x, 1, 6, z);
				if (Math.abs(x) <= 2 && Math.abs(z) <= 2)
					b.set(x, 1, z, Math.abs(x) == 2 || Math.abs(z) == 2 ? MOSSY_COBBLESTONE.defaultBlockState() : POLISHED_ANDESITE.defaultBlockState());
			}
		b.set(0, 2, 0, Builder.slab(SMOOTH_STONE_SLAB.defaultBlockState(), false));
		// шахта вниз і погріб
		b.fill(-2, -6, -2, 2, 0, 2, STONE.defaultBlockState());
		b.air(0, -4, 0, 0, 0, 0);
		b.air(-1, -6, -2, 1, -5, 1);
		for (int y = -4; y <= 0; y++)
			b.set(0, y, 0, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		b.set(0, 1, 0, IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.FACING, Direction.NORTH));
		b.set(0, 2, 0, AIR.defaultBlockState());
		add(state, "Opens", b.world(0, 1, 0));
		RandomSource r = rnd(b);
		chest(b, 0, -6, -2, Direction.SOUTH, new ItemStack(Items.GOLD_INGOT, 6), new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.COOKED_SALMON, 8),
				r.nextInt(2) == 0 ? book(r, 20) : new ItemStack(Items.EMERALD, 6));
		b.set(-1, -6, 1, BLUE_ICE.defaultBlockState());
		b.set(1, -6, 1, POWDER_SNOW_CAULDRON.defaultBlockState());
		// дві крижані засувки з боків люка: стовпчики з синього льоду, де після жару з'являються ручки
		b.set(-2, 2, 0, POLISHED_ANDESITE.defaultBlockState());
		b.set(2, 2, 0, POLISHED_ANDESITE.defaultBlockState());
		b.set(-1, 2, 0, BLUE_ICE.defaultBlockState());
		b.set(1, 2, 0, BLUE_ICE.defaultBlockState());
		recv(b, state, -1, 2, 0, 0, "ember2");
		recv(b, state, -1, 2, 0, 1, "use");
		recv(b, state, 1, 2, 0, 2, "ember2");
		recv(b, state, 1, 2, 0, 3, "use");
		state.putInt("Window", 1200);
		state.putString("Msg", "Обидві ручки повернуто — люк із дзвоном відскочив.");
		state.putString("Hint", "Погріб: люк скутий двома засувками з якогось дивного, твердого як камінь льоду. Звичайний вогонь його не бере.");
		box(b, state, -4, -7, -4, 4, 4, 4);
	}

	// ------------------------------------------------------------------ TR05 «Підвішена скриня млинаря» — Путування II

	private static void millerChest(Builder b, CompoundTag state) {
		BlockState post = Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y);
		for (int[] c : new int[][] {{-3, -2}, {3, -2}, {-3, 2}, {3, 2}}) {
			b.foundation(c[0], 0, c[1], COBBLESTONE.defaultBlockState());
			for (int y = 1; y <= 6; y++)
				b.set(c[0], y, c[1], post);
		}
		b.fill(-3, 7, -2, 3, 7, -2, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		b.fill(-3, 7, 2, 3, 7, 2, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		b.fill(0, 7, -1, 0, 7, 1, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Z));
		for (int x = -2; x <= 2; x++)
			if (x != 0 && x != 1)
				b.set(x, 8, (x & 1) == 0 ? -2 : 2, SPRUCE_SLAB.defaultBlockState());
		// жорно на землі, обвалена стіна
		b.set(-1, 1, 1, SMOOTH_STONE.defaultBlockState());
		b.fill(-3, 1, -1, -3, 2, 1, COBBLESTONE.defaultBlockState());
		b.set(-3, 3, 0, MOSSY_COBBLESTONE.defaultBlockState());
		// підвішена скриня: ланцюги з балки й поміст
		b.set(0, 6, 0, CHAIN.defaultBlockState());
		b.set(0, 5, 0, CHAIN.defaultBlockState());
		b.set(0, 4, 0, SPRUCE_PLANKS.defaultBlockState());
		chest(b, 0, 5, 1, Direction.SOUTH, new ItemStack(Items.EMERALD, 5), new ItemStack(Economy.silver, 8), new ItemStack(Items.IRON_AXE),
				new ItemStack(Items.STRING, 6), new ItemStack(Items.LEATHER, 3));
		b.set(0, 4, 1, SPRUCE_PLANKS.defaultBlockState());
		b.set(0, 6, 1, CHAIN.defaultBlockState());
		CompoundTag lift = new CompoundTag();
		lift.putLong("From", b.world(0, 5, 1).asLong());
		lift.putLong("To", b.world(1, 1, 0).asLong());
		state.put("Lift", lift);
		// два важелі на стовпах — далеко один від одного
		b.set(-3, 2, -3, lever(Direction.NORTH));
		b.set(3, 2, 3, lever(Direction.SOUTH));
		recv(b, state, -3, 2, -3, 0, "bind");
		recv(b, state, 3, 2, 3, 1, "use");
		state.putInt("Window", 140);
		state.putString("Msg", "Противага скрипнула — скриня поїхала вниз і стала на землю.");
		state.putString("Fail", "Засувку відпустило — противага вернулась угору.");
		state.putString("Hint", "Старий млин: скриня висить на противазі. Два важелі далеко один від одного — сам не встигнеш, якщо перший не притримати.");
		box(b, state, -5, -1, -5, 5, 9, 5);
	}

	// ------------------------------------------------------------------ TR07 «Нитка між двома скелями» — Вервечка + Вітровій II

	private static void twoCliffs(Builder b, CompoundTag state) {
		BlockState rock = STONE.defaultBlockState(), tuff = TUFF.defaultBlockState();
		// ближня скеля з виступами-сходами, ущелина, дальній стовп
		for (int x = -9; x <= 9; x++)
			for (int z = -3; z <= 3; z++) {
				b.clearNatural(x, 1, 22, z);
				if (x >= -9 && x <= -6) {
					b.foundation(x, 0, z, rock);
					for (int y = 1; y <= 10; y++)
						b.set(x, y, z, (x + y + z & 3) == 0 ? tuff : rock);
				} else if (x >= 6 && x <= 9 && Math.abs(z) <= 2) {
					b.foundation(x, 0, z, rock);
					for (int y = 1; y <= 12; y++)
						b.set(x, y, z, (x + y * 3 + z & 3) == 0 ? tuff : rock);
				} else if (x > -6 && x < 6) {
					for (int y = -6; y <= 0; y++)
						b.set(x, y, z, y == -6 ? GRAVEL.defaultBlockState() : AIR.defaultBlockState());
				}
			}
		for (int s = 0; s < 9; s++)
			b.set(-10, 1 + s, -3 + s % 4 == -3 ? -3 : -3 + s % 4, Builder.slab(STONE_SLAB.defaultBlockState(), false));
		for (int y = 1; y <= 10; y++)
			b.set(-10, y, 3 - (y & 1), Builder.facing(STONE_STAIRS.defaultBlockState(), Direction.EAST));
		// арка над ущелиною, зламана посередині; три кільця під дальньою половиною
		b.fill(-6, 15, 0, -2, 15, 0, STONE_BRICKS.defaultBlockState());
		b.fill(3, 15, 0, 9, 15, 0, STONE_BRICKS.defaultBlockState());
		b.fill(-6, 11, 0, -6, 14, 0, STONE_BRICK_WALL.defaultBlockState());
		b.fill(9, 13, 0, 9, 14, 0, STONE_BRICK_WALL.defaultBlockState());
		for (int[] ring : new int[][] {{-3, 14}, {3, 14}, {5, 14}})
			b.set(ring[0], ring[1], 0, CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.X));
		// мідна комора на дальньому стовпі
		b.fill(6, 13, -2, 9, 16, 2, CUT_COPPER.defaultBlockState());
		b.air(7, 13, -1, 8, 14, 1);
		b.fill(6, 13, 0, 6, 14, 0, IRON_BARS.defaultBlockState());
		add(state, "Gates", b.world(6, 13, 0));
		add(state, "Gates", b.world(6, 14, 0));
		RandomSource r = rnd(b);
		chest(b, 8, 13, 0, Direction.WEST, new ItemStack(Items.DIAMOND, 2 + r.nextInt(2)), book(r, 25), new ItemStack(Items.SPYGLASS),
				new ItemStack(Items.EMERALD, 8));
		b.set(7, 12, -2, WEATHERED_CUT_COPPER.defaultBlockState());
		recv(b, state, 5, 14, 0, 0, "line");
		state.putString("Msg", "Останнє кільце смикнулось — ґрати мідної комори поповзли вгору.");
		state.putString("Hint", "Ущелина: на дальній скелі — мідна комора за ґратами, а над прірвою висять ковані кільця.");
		box(b, state, -11, -7, -4, 10, 17, 4);
	}

	// ------------------------------------------------------------------ TR08 «Три тягарі» — Зрушення III + Путування II

	private static void threeWeights(Builder b, CompoundTag state) {
		BlockState frame = Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y);
		// вхід у руїну шахти — врізаний у пагорб
		for (int x = -4; x <= 4; x++)
			for (int z = -4; z <= 4; z++) {
				b.foundation(x, 0, z, STONE.defaultBlockState());
				int h = 4 - Math.max(Math.abs(x), Math.abs(z)) / 2;
				for (int y = 1; y <= h; y++)
					b.set(x, y, z, y == h ? COARSE_DIRT.defaultBlockState() : STONE.defaultBlockState());
			}
		b.fill(-3, -4, -3, 3, 0, 3, STONE.defaultBlockState());
		b.air(-2, -3, -2, 2, 0, 2);
		b.air(0, 1, 2, 0, 2, 4);
		b.air(0, -3, 3, 0, 0, 3);
		for (int y = -3; y <= 2; y++)
			b.set(0, y, 4, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		b.fill(0, -3, 4, 0, -3, 4, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		for (int[] c : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}})
			b.fill(c[0], -3, c[1], c[0], 0, c[1], frame);
		// спільна плита й три противаги
		b.fill(-1, -3, -1, 1, -3, -1, POLISHED_DEEPSLATE.defaultBlockState());
		for (int x = -1; x <= 1; x++) {
			b.set(x, 0, -1, CHAIN.defaultBlockState());
			b.set(x, -1, -1, CHAIN.defaultBlockState());
			b.set(x, -2, -1, POLISHED_ANDESITE.defaultBlockState());
		}
		for (int x = -1; x <= 1; x++)
			recv(b, state, x, -3, -1, 0, "shift3");
		recv(b, state, -1, -2, -1, 1, "bind");
		b.set(1, -2, 0, lever(Direction.SOUTH));
		recv(b, state, 1, -2, 0, 2, "use");
		// ніша за ґратами
		b.air(-1, -3, -3, 1, -2, -3);
		b.fill(-1, -3, -2, 1, -2, -2, IRON_BARS.defaultBlockState());
		for (int x = -1; x <= 1; x++)
			for (int y = -3; y <= -2; y++)
				add(state, "Gates", b.world(x, y, -2));
		RandomSource r = rnd(b);
		chest(b, 0, -3, -3, Direction.SOUTH, new ItemStack(Items.DIAMOND, 1 + r.nextInt(2)), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.GOLD_INGOT, 6),
				new ItemStack(Items.LAPIS_LAZULI, 10));
		b.set(-2, -3, 0, TORCH.defaultBlockState());
		state.putInt("Window", 200);
		state.putString("Msg", "Три тягарі стали на місце — ґрати впали в паз.");
		state.putString("Fail", "Середня противага зірвалась і гупнула назад.");
		state.putString("Hint", "Шахта: три кам'яні противаги на спільній плиті. Плиту треба підважити, а противаги — притримати.");
		box(b, state, -5, -5, -5, 5, 6, 5);
	}

	// ------------------------------------------------------------------ TR09 «Пороговий сховок» — Обережне коло I + Жаринка I

	private static void threshold(Builder b, CompoundTag state) {
		for (int x = -3; x <= 3; x++)
			for (int z = -3; z <= 3; z++) {
				b.foundation(x, 0, z, MUD_BRICKS.defaultBlockState());
				b.clearNatural(x, 1, 6, z);
			}
		// напівзруйнована комора з темного дуба й цегли з болота
		for (int x = -2; x <= 2; x++)
			for (int z = -2; z <= 2; z++) {
				boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
				b.set(x, 1, z, edge ? MUD_BRICKS.defaultBlockState() : DARK_OAK_PLANKS.defaultBlockState());
				if (edge)
					for (int y = 2; y <= 3; y++)
						b.set(x, y, z, Math.abs(x) == 2 && Math.abs(z) == 2 ? Builder.axis(DARK_OAK_LOG.defaultBlockState(), Direction.Axis.Y)
								: MUD_BRICKS.defaultBlockState());
			}
		b.fill(-2, 4, -2, 2, 4, 2, Builder.slab(DARK_OAK_SLAB.defaultBlockState(), false));
		b.fill(0, 2, 2, 0, 3, 2, IRON_BARS.defaultBlockState());
		add(state, "Gates", b.world(0, 2, 2));
		add(state, "Gates", b.world(0, 3, 2));
		RandomSource r = rnd(b);
		chest(b, 0, 2, -1, Direction.SOUTH, new ItemStack(Items.GOLD_INGOT, 4), new ItemStack(Items.EMERALD, 6), new ItemStack(Items.TOTEM_OF_UNDYING, r.nextInt(6) == 0 ? 1 : 0),
				new ItemStack(Items.GLOW_INK_SAC, 4));
		// жаровня біля дверей і мітка для кола; коло свічок довкола
		b.set(1, 2, 3, CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
		b.set(0, 1, 5, CHISELED_STONE_BRICKS.defaultBlockState());
		for (int i = 0; i < 10; i++) {
			double a = i * Math.PI * 2 / 10;
			int x = (int) Math.round(Math.cos(a) * 5), z = (int) Math.round(Math.sin(a) * 5);
			if (x == 0 && z == 5)
				continue;
			int g = b.ground(x, z);
			b.set(x, g + 1, z, CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 1 + i % 3).setValue(CandleBlock.LIT, true));
			add(state, "Candles", b.world(x, g + 1, z));
		}
		recv(b, state, 0, 2, 5, 0, "ward");
		recv(b, state, 1, 2, 3, 1, "ember1");
		state.putInt("Window", 400);
		state.putString("Msg", "Жаровня спалахнула — засув відскочив, ґрати піднялись.");
		state.putString("Fail", "Туман знову затягнув поріг — коло розсіялось.");
		state.putString("Hint", "Комора в колі свічок: щойно підходиш — свічки гаснуть, тягне холодним туманом. Біля входу — камінь-мітка й згасла жаровня.");
		state.putBoolean("Fog", true);
		box(b, state, -6, -1, -6, 6, 6, 6);
	}

	// ------------------------------------------------------------------ TR10 «Скриня над затопленою штольнею» — Вервечка

	private static void floodedShaft(Builder b, CompoundTag state) {
		// скельний навіс на двох опорах, затоплена шахта, причал
		for (int x = -4; x <= 4; x++)
			for (int z = -3; z <= 4; z++) {
				b.foundation(x, 0, z, STONE.defaultBlockState());
				b.clearNatural(x, 1, 8, z);
			}
		b.fill(-2, -9, -2, 2, 0, 2, STONE.defaultBlockState());
		b.fill(-1, -8, -1, 1, 0, 1, WATER.defaultBlockState());
		for (int[] c : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}})
			b.fill(c[0], -8, c[1], c[0], 0, c[1], Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(0, -8, 0, BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		if (b.level.getBlockEntity(b.world(0, -8, 0)) instanceof Container c) {
			RandomSource r = rnd(b);
			c.setItem(0, new ItemStack(Items.EMERALD, 7));
			c.setItem(3, new ItemStack(Items.COPPER_INGOT, 12));
			c.setItem(6, new ItemStack(Items.PRISMARINE_CRYSTALS, 5));
			c.setItem(9, r.nextInt(3) == 0 ? new ItemStack(Items.TRIDENT) : new ItemStack(Items.NAUTILUS_SHELL));
		}
		b.set(0, -7, 0, CHAIN.defaultBlockState());
		b.fill(-1, 0, -1, 1, 0, 1, IRON_BARS.defaultBlockState());
		recv(b, state, 0, 0, 0, 0, "line");
		b.fill(-3, 5, -3, 3, 5, 3, STONE.defaultBlockState());
		b.fill(-2, 6, -2, 2, 6, 2, MOSSY_COBBLESTONE.defaultBlockState());
		for (int[] c : new int[][] {{-3, -3}, {3, -3}})
			b.fill(c[0], 1, c[1], c[0], 4, c[1], STONE.defaultBlockState());
		b.fill(-1, 1, 3, 1, 1, 4, SPRUCE_PLANKS.defaultBlockState());
		b.set(-1, 2, 4, SPRUCE_FENCE.defaultBlockState());
		b.set(1, 2, 4, SPRUCE_FENCE.defaultBlockState());
		recv(b, state, 0, -7, 0, 0, "line");
		CompoundTag lift = new CompoundTag();
		lift.putLong("From", b.world(0, -8, 0).asLong());
		lift.putLong("To", b.world(0, 2, 3).asLong());
		state.put("Lift", lift);
		state.putString("Msg", "Нитка натяглась — мокрий ящик поповз угору й ліг на причал.");
		state.putString("Hint", "Під навісом — затоплена штольня. На дні під ґратами видно ящик із кільцем.");
		box(b, state, -5, -10, -4, 5, 7, 5);
	}

	// ------------------------------------------------------------------ рушій приймачів

	/** Знайти скарбницю, якій належить приймач у pos (або мітка кола поруч для ward) і зарахувати крок. */
	static boolean receive(ServerPlayer p, BlockPos pos, String type) {
		ServerLevel level = p.serverLevel();
		if (level.dimension() != Level.OVERWORLD)
			return false;
		for (CompoundTag site : WaysideSites.family(level, WaysideSites.Family.TREASURE))
			if (site.contains("Recv") && inBox(site, pos) && receive(p, level, site, pos, type))
				return true;
		return false;
	}

	private static boolean receive(ServerPlayer p, ServerLevel level, CompoundTag site, BlockPos pos, String type) {
		ListTag recv = site.getList("Recv", Tag.TAG_COMPOUND);
		for (int i = 0; i < recv.size(); i++) {
			CompoundTag r = recv.getCompound(i);
			BlockPos at = BlockPos.of(r.getLong("P"));
			boolean here = type.equals("ward") ? at.distSqr(pos) <= 9 : at.equals(pos);
			if (!here || !accepts(r.getString("T"), type, p))
				continue;
			int step = r.getInt("S");
			if (site.getBoolean("Solved")) {
				p.displayClientMessage(Component.literal("§7Тут уже все відімкнено."), true);
				return true;
			}
			if (site.contains("Needs") && !Story.solvedId(level, site.getString("Needs"))) {
				p.displayClientMessage(Component.literal("§7" + (site.contains("NeedsMsg") ? site.getString("NeedsMsg") : "Механізм ще мертвий — спершу треба інше.")), true);
				return true;
			}
			if (site.contains("Fires") && !firesOut(level, site)) {
				p.displayClientMessage(Component.literal("§7Поки тліє вугілля, нічого не вийде — спершу загаси тління."), true);
				return true;
			}
			if (site.contains("Quest") && !Story.questOk(p, site.getString("Quest"))) {
				p.displayClientMessage(Component.literal("§7Механізм не піддається — наче чекає на когось, хто прийде з ділом."), true);
				return true;
			}
			int got = site.getInt("Got"), need = site.getInt("Need");
			long now = level.getGameTime();
			int window = site.getInt("Window");
			int group = r.contains("G") ? r.getInt("G") : site.getBoolean("AnyOrder") ? 0 : step;
			if (step > 0 && window > 0 && step >= site.getInt("WindowFrom") && group == step && (got & 1 << step - 1) != 0
					&& now - site.getLong("At" + (step - 1)) > window) {
				fail(level, site, p);
				got = 0;
			}
			if ((got & (1 << group) - 1) != (1 << group) - 1) {
				// попередній крок ще не зроблено — приймач поки мовчить (для use — не заважаємо звичайному важелю)
				if (!type.equals("use"))
					p.displayClientMessage(Component.literal("§7Щось не відгукується — певно, спершу треба інше."), true);
				return !type.equals("use");
			}
			if ((got & 1 << step) != 0)
				return !type.equals("use");
			// крок лише для того, хто дійшов до певного етапу квесту (Quest<крок>)
			if (site.contains("Quest" + step) && !Story.questOk(p, site.getString("Quest" + step))) {
				p.displayClientMessage(Component.literal("§7" + (site.contains("QuestMsg" + step) ? site.getString("QuestMsg" + step) : "Ще не час.")), true);
				return true;
			}
			// вогонь, що мусить спершу згаснути (Out<крок>: перегріта піч)
			if (site.contains("Out" + step)) {
				BlockState hot = level.getBlockState(BlockPos.of(site.getLong("Out" + step)));
				if (hot.getBlock() instanceof CampfireBlock && hot.getValue(CampfireBlock.LIT) || hot.is(MAGMA_BLOCK)) {
					p.displayClientMessage(Component.literal("§7" + (site.contains("OutMsg" + step) ? site.getString("OutMsg" + step) : "Тут іще пече — спершу загаси.")), true);
					return true;
				}
			}
			got |= 1 << step;
			site.putInt("Got", got);
			site.putLong("At" + step, now);
			stepEffect(level, site, at, step, type);
			apply(level, site, String.valueOf(step));
			Story.stepped(level, site, step, p);
			if (got == (1 << need) - 1)
				solve(level, site, p);
			else
				p.displayClientMessage(Component.literal("§b" + "▮".repeat(Integer.bitCount(got)) + "§8" + "▯".repeat(need - Integer.bitCount(got))
						+ " §7" + Integer.bitCount(got) + "/" + need), true);
			SettlementData.get(level).changed();
			return true;
		}
		return false;
	}

	private static boolean accepts(String types, String type, ServerPlayer p) {
		for (String t : types.split("\\|")) {
			if (t.equals(type))
				return true;
			if (t.equals("shovel+") && (type.equals("shovel") || type.equals("use")))
				return true;
			if (t.equals("ember1") && type.equals("ember2") || t.equals("shift2") && type.equals("shift3"))
				return true;
			if (t.equals("cut") && (type.equals("bind") || type.equals("line")) && types.contains("cut+"))
				return true;
			// гномський клин замінює Зрушення II/III на плитах і противагах (IV.2)
			if ((t.equals("shift2") || t.equals("shift3")) && type.equals("wedge"))
				return true;
			// ворот піднімає ящик за вантажне кільце так само, як вервечка
			if (t.equals("line") && type.equals("winch") && p.getMainHandItem().is(net.mcreator.mythologyolenchik.tool.GnomeWedge.ITEM))
				return t.equals("line");
		}
		return false;
	}

	private static void stepEffect(ServerLevel level, CompoundTag site, BlockPos at, int step, String type) {
		BlockState s = level.getBlockState(at);
		switch (type) {
			case "ember1", "ember2" -> {
				if (s.is(BLUE_ICE)) {
					// крижана засувка розм'якла — з'являється ручка, яку треба повернути рукою
					Direction facing = Direction.SOUTH;
					level.setBlock(at, LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, facing), 3);
					level.sendParticles(ParticleTypes.CLOUD, at.getX() + .5, at.getY() + .5, at.getZ() + .5, 12, .3, .3, .3, .02);
					level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1F, 1.2F);
				} else if (s.getBlock() instanceof CampfireBlock && !s.getValue(CampfireBlock.LIT)) {
					level.setBlock(at, s.setValue(CampfireBlock.LIT, true), 3);
					level.playSound(null, at, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, .8F, 1F);
				}
			}
			case "bind" -> level.playSound(null, at, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1F, .7F);
			case "shift2", "shift3", "wedge" -> {
				level.playSound(null, at, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1F, .5F);
				level.sendParticles(ParticleTypes.CRIT, at.getX() + .5, at.getY() + .5, at.getZ() + .5, 12, .5, .3, .5, .1);
			}
			case "ward" -> level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1F, 1.2F);
			case "cut" -> {
				level.playSound(null, at, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1F, .8F);
				if (s.is(CHAIN) || s.is(COBWEB) || s.getBlock() instanceof net.minecraft.world.level.block.WoolCarpetBlock || s.is(WHITE_WOOL))
					level.destroyBlock(at, false);
			}
			case "strap" -> level.playSound(null, at, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.BLOCKS, 1F, .8F);
			case "line", "winch" -> level.playSound(null, at, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1F, .8F);
			case "axe" -> {
				level.playSound(null, at, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1.2F, .6F);
				level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, s), at.getX() + .5, at.getY() + .5, at.getZ() + .5, 20, .3, .3, .3, .1);
				if (s.is(STRIPPED_DARK_OAK_LOG) || s.is(DARK_OAK_FENCE))
					level.destroyBlock(at, false);
			}
			case "pick" -> {
				level.playSound(null, at, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1F, .8F);
				if (s.is(CRACKED_STONE_BRICKS) || s.is(CRACKED_DEEPSLATE_BRICKS) || s.is(CRACKED_NETHER_BRICKS) || s.is(CHIPPED_ANVIL) || s.is(DAMAGED_ANVIL))
					level.setBlock(at, AIR.defaultBlockState(), 3);
			}
			case "shovel" -> {
				level.playSound(null, at, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 1F, .7F);
				level.sendParticles(ParticleTypes.WHITE_ASH, at.getX() + .5, at.getY() + .6, at.getZ() + .5, 30, .3, .2, .3, .02);
				if (s.is(LIGHT_GRAY_CONCRETE_POWDER) || s.is(GRAY_CONCRETE_POWDER) || s.is(SNOW))
					level.setBlock(at, AIR.defaultBlockState(), 3);
			}
			default -> {
				if (type.startsWith("hold:")) {
					level.playSound(null, at, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1F, .9F);
					String put = site.getString("Put" + step);
					if (!put.isEmpty()) {
						Block b = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation(put));
						if (b != null)
							level.setBlock(at, b.defaultBlockState(), 3);
					}
				} else
					level.playSound(null, at, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1F, .7F);
			}
		}
	}

	private static void fail(ServerLevel level, CompoundTag site, ServerPlayer p) {
		site.putInt("Got", 0);
		p.displayClientMessage(Component.literal("§7" + site.getString("Fail")), true);
		level.playSound(null, p.blockPosition(), SoundEvents.CHAIN_FALL, SoundSource.BLOCKS, 1F, .6F);
	}

	private static void solve(ServerLevel level, CompoundTag site, ServerPlayer p) {
		site.putBoolean("Solved", true);
		apply(level, site, "");
		for (long g : new long[0]) {
			BlockPos q = BlockPos.of(g);
			level.destroyBlock(q, false);
			level.sendParticles(ParticleTypes.CRIT, q.getX() + .5, q.getY() + .5, q.getZ() + .5, 6, .2, .2, .2, .05);
		}

		if (site.contains("Lift"))
			lift(level, BlockPos.of(site.getCompound("Lift").getLong("From")), BlockPos.of(site.getCompound("Lift").getLong("To")));
		if (site.contains("Slide")) {
			BlockPos from = BlockPos.of(site.getCompound("Slide").getLong("From")), to = BlockPos.of(site.getCompound("Slide").getLong("To"));
			BlockPos d = to.subtract(from);
			for (int dx = 0; dx < 3; dx++)
				for (int dy = 0; dy < 2; dy++) {
					BlockPos q = from.offset(dx, dy, 0);
					level.setBlock(q, AIR.defaultBlockState(), 3);
				}
			for (int dx = 0; dx < 3; dx++)
				for (int dy = 0; dy < 2; dy++)
					level.setBlock(from.offset(d).offset(dx, dy, 0), MOSSY_COBBLESTONE.defaultBlockState(), 3);
		}
		level.playSound(null, p.blockPosition(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1F, .8F);
		level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, .4F, 1.4F);
		p.displayClientMessage(Component.literal("§b" + site.getString("Msg")), true);
		Story.solved(level, site, p);
	}

	/** Переносить скриню/бочку разом із вмістом (скарб піднято чи опущено). */
	private static void lift(ServerLevel level, BlockPos from, BlockPos to) {
		BlockState s = level.getBlockState(from);
		if (!(level.getBlockEntity(from) instanceof Container c))
			return;
		ItemStack[] items = new ItemStack[c.getContainerSize()];
		for (int i = 0; i < items.length; i++)
			items[i] = c.removeItemNoUpdate(i);
		boolean wet = !level.getFluidState(from.north()).isEmpty() || !level.getFluidState(from.east()).isEmpty();
		level.setBlock(from, wet ? WATER.defaultBlockState() : AIR.defaultBlockState(), 3);
		level.setBlock(to, s.getBlock() == BARREL ? BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP) : s, 3);
		if (level.getBlockEntity(to) instanceof Container target)
			for (int i = 0; i < items.length && i < target.getContainerSize(); i++)
				target.setItem(i, items[i]);
		level.sendParticles(ParticleTypes.SPLASH, to.getX() + .5, to.getY() + 1, to.getZ() + .5, 20, .4, .2, .4, .1);
		level.playSound(null, to, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1F, .7F);
	}

	// ------------------------------------------------------------------ ручки, підказки, туман

	@SubscribeEvent
	public static void use(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p))
			return;
		BlockState s = event.getLevel().getBlockState(event.getPos());
		net.minecraft.world.item.ItemStack held = p.getMainHandItem();
		if (held.is(Items.SHEARS) && receive(p, event.getPos(), "cut")) {
			event.setCanceled(true);
			return;
		}
		if (held.is(Items.LEATHER) && receive(p, event.getPos(), "strap")) {
			event.setCanceled(true);
			return;
		}
		if (held.is(Items.FLINT_AND_STEEL) && receive(p, event.getPos(), "ember1")) {
			event.setCanceled(true);
			return;
		}
		// інструменти: сокира (перерубати з'єднання), кирка (зняти кріплення/цеглу), лопата (вигребти попіл)
		String tool = held.getItem() instanceof net.minecraft.world.item.AxeItem ? "axe" : held.getItem() instanceof net.minecraft.world.item.PickaxeItem ? "pick"
				: held.getItem() instanceof net.minecraft.world.item.ShovelItem ? "shovel" : null;
		if (tool != null && receive(p, event.getPos(), tool)) {
			event.setCanceled(true);
			return;
		}
		// покласти річ на позначене місце (hold:<id предмета>): цеглина, злиток, нитка...
		if (!held.isEmpty()) {
			var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(held.getItem());
			if (key != null && receive(p, event.getPos(), "hold:" + key.getPath())) {
				if (!p.isCreative())
					held.shrink(1);
				event.setCanceled(true);
				return;
			}
		}
		if (s.is(LEVER))
			receive(p, event.getPos(), "use");
		else if (!s.is(CHEST) && !s.is(BARREL) && p.level().dimension() == Level.OVERWORLD && receive(p, event.getPos(), "use"))
			event.setCanceled(true);
		else if ((s.is(CHEST) || s.is(BARREL)) && !p.isCreative() && p.level().dimension() == Level.OVERWORLD) {
			CompoundTag site = WindSpire.guarding(p.serverLevel(), event.getPos());
			if (site != null && site.contains("Recv") && !site.getBoolean("Solved") && !site.getBoolean("Free")) {
				event.setCanceled(true);
				p.displayClientMessage(Component.literal("§7Скриня замкнена механізмом — так її не відкрити."), true);
			}
		}
	}

	/** Прибрати ґрати (Gates…) і відчинити люки (Opens…) — для всієї локації ("") чи окремого кроку ("3"). */
	static void apply(ServerLevel level, CompoundTag site, String suffix) {
		for (long g : site.getLongArray("Gates" + suffix)) {
			BlockPos q = BlockPos.of(g);
			if (level.getBlockState(q).isAir())
				continue;
			level.destroyBlock(q, false);
			level.sendParticles(ParticleTypes.CRIT, q.getX() + .5, q.getY() + .5, q.getZ() + .5, 6, .2, .2, .2, .05);
		}
		for (long o : site.getLongArray("Opens" + suffix)) {
			BlockPos q = BlockPos.of(o);
			BlockState st = level.getBlockState(q);
			if (st.hasProperty(BlockStateProperties.OPEN))
				level.setBlock(q, st.setValue(BlockStateProperties.OPEN, true), 3);
		}
	}

	static void recvGroup(Builder b, CompoundTag state, int x, int y, int z, int step, int group, String types) {
		recv(b, state, x, y, z, step, types);
		ListTag list = state.getList("Recv", Tag.TAG_COMPOUND);
		list.getCompound(list.size() - 1).putInt("G", group);
	}

	static boolean firesOut(ServerLevel level, CompoundTag site) {
		for (long f : site.getLongArray("Fires")) {
			BlockPos q = BlockPos.of(f);
			if (!level.isLoaded(q))
				return false;
			BlockState st = level.getBlockState(q);
			if (st.getBlock() instanceof CampfireBlock && st.getValue(CampfireBlock.LIT) || st.is(MAGMA_BLOCK) || st.is(FIRE))
				return false;
		}
		return true;
	}

	static void addTo(CompoundTag state, String key, BlockPos pos) {
		add(state, key, pos);
	}

	static void recvAt(Builder b, CompoundTag state, int x, int y, int z, int step, String types) {
		recv(b, state, x, y, z, step, types);
	}

	static void boxAt(Builder b, CompoundTag state, int x1, int y1, int z1, int x2, int y2, int z2) {
		box(b, state, x1, y1, z1, x2, y2, z2);
	}

	static void chestAt(Builder b, int x, int y, int z, Direction facing, ItemStack... items) {
		chest(b, x, y, z, facing, items);
	}

	static BlockState leverAt(Direction facing) {
		return lever(facing);
	}

	private static boolean inBox(CompoundTag site, BlockPos q) {
		int[] b = site.getIntArray("Box");
		return b.length == 6 && q.getX() >= b[0] && q.getY() >= b[1] && q.getZ() >= b[2] && q.getX() <= b[3] && q.getY() <= b[4] && q.getZ() <= b[5];
	}

	@SubscribeEvent
	public static void tick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount % 20 != 7
				|| p.level().dimension() != Level.OVERWORLD || p.isSpectator())
			return;
		ServerLevel level = p.serverLevel();
		CompoundTag site = WindSpire.guarding(level, p.blockPosition());
		if (site == null || site.getBoolean("Solved"))
			return;
		long now = level.getGameTime();
		if (site.contains("Hint") && now - p.getPersistentData().getLong("MOTreasureHint") > 1200) {
			p.getPersistentData().putLong("MOTreasureHint", now);
			p.displayClientMessage(Component.literal("§7" + site.getString("Hint")), true);
		}
		if (site.getBoolean("Fog") && BlockPos.of(site.getLong("At")).distSqr(p.blockPosition()) < 64) {
			for (long c : site.getLongArray("Candles")) {
				BlockPos q = BlockPos.of(c);
				BlockState st = level.getBlockState(q);
				if (st.getBlock() instanceof CandleBlock && st.getValue(CandleBlock.LIT))
					level.setBlock(q, st.setValue(CandleBlock.LIT, false), 3);
			}
			boolean warded = (site.getInt("Got") & 1) != 0 && now - site.getLong("At0") < site.getInt("Window");
			if (!warded) {
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false));
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DARKNESS, 60, 0, false, false));
				level.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1, p.getZ(), 20, 1.5, .8, 1.5, .01);
			}
		}
	}
}
