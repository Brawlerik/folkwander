package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.BiomeTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Holder;

import net.mcreator.mythologyolenchik.forest.HiddenForests;
import net.mcreator.mythologyolenchik.forest.ForestNet;

import javax.annotation.Nullable;

import java.util.function.Supplier;
import java.util.Map;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.ArrayList;

/**
 * Стара мапа краю. Як розгорнути — показує все, що навколо на ~1400 блоків: шляхи між селищами, річки й море,
 * селища з назвами, ліси лісовиків (з назвами), хатки лісників, корчми, поштові станції, а також млин і ярмарки — коли вони є.
 * Сервер збирає все одним пакетом; клієнт малює його раз у картинку й далі лише гортає. Легка: нічого не рахує щокадру.
 */
public final class OldMap {
	private OldMap() {
	}

	public static final int RADIUS = 1408, STEP = 16, N = RADIUS * 2 / STEP;
	/** Позначки. */
	public static final int VILLAGE = 0, INN = 1, POST = 2, MILL = 3, FAIR = 4, FORESTER = 5, FOREST = 6, MASTER_FOREST = 7, CITY = 8, CAMP = 9, DEEP_GATE = 10, HOME = 11;
	/** Клітинки місцевості. */
	public static final byte LAND = 0, RIVER = 1, SEA = 2, WOOD = 3, SWAMP = 4, HILL = 5, DESERT = 6, SAVANNA = 7, TAIGA = 8, SNOW = 9;

	public record Mark(int kind, int x, int z, String name, @Nullable Culture culture) {
		public Mark(int kind, int x, int z, String name) {
			this(kind, x, z, name, null);
		}
	}

	public record View(int ox, int oz, int px, int pz, float yaw, byte[] cells, List<int[]> roads, List<Mark> marks) {
		public static void encode(View v, FriendlyByteBuf b) {
			b.writeInt(v.ox);
			b.writeInt(v.oz);
			b.writeInt(v.px);
			b.writeInt(v.pz);
			b.writeFloat(v.yaw);
			b.writeByteArray(v.cells);
			b.writeVarInt(v.roads.size());
			for (int[] r : v.roads)
				b.writeVarIntArray(r);
			b.writeVarInt(v.marks.size());
			for (Mark m : v.marks) {
				b.writeByte(m.kind);
				b.writeInt(m.x);
				b.writeInt(m.z);
				b.writeUtf(m.name, 64);
			}
			// Optional section keeps the original marker layout readable by older clients.
			for (Mark m : v.marks)
				b.writeUtf(m.culture == null ? "" : m.culture.id, 16);
		}

		public static View decode(FriendlyByteBuf b) {
			int ox = b.readInt(), oz = b.readInt(), px = b.readInt(), pz = b.readInt();
			float yaw = b.readFloat();
			byte[] cells = b.readByteArray(N * N + 16);
			int n = b.readVarInt();
			List<int[]> roads = new ArrayList<>();
			for (int i = 0; i < n; i++)
				roads.add(b.readVarIntArray(4096));
			int m = b.readVarInt();
			List<Mark> marks = new ArrayList<>();
			for (int i = 0; i < m; i++)
				marks.add(new Mark(b.readByte(), b.readInt(), b.readInt(), b.readUtf(64)));
			if (b.isReadable())
				for (int i = 0; i < m; i++) {
					String culture = b.readUtf(16);
					if (!culture.isEmpty()) {
						Mark mark = marks.get(i);
						marks.set(i, new Mark(mark.kind(), mark.x(), mark.z(), mark.name(), Culture.byId(culture)));
					}
				}
			return new View(ox, oz, px, pz, yaw, cells, roads, marks);
		}

		public static void handle(View v, Supplier<NetworkEvent.Context> ctx) {
			ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.mcreator.mythologyolenchik.client.gui.OldMapScreen.open(v)));
			ctx.get().setPacketHandled(true);
		}
	}

	// ------------------------------------------------------------------ предмет

	public static class MapItem extends Item {
		public MapItem() {
			super(new Item.Properties().stacksTo(1));
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			ItemStack st = player.getItemInHand(hand);
			if (player instanceof ServerPlayer sp) {
				if (level.dimension() != Level.OVERWORLD) {
					sp.displayClientMessage(Component.literal("§7Мапа малює лише рідний край."), true);
					return InteractionResultHolder.fail(st);
				}
				level.playSound(null, sp.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, 0.8F);
				// шляхи й позначки — тут же (дані світу), а місцевість із біомів (до 37 тис. проб уперше) — у фоновому потоці,
				// щоб сервер не завмирав; готову мапу відсилаємо вже з головного потоку
				View v = view(sp, false);
				ServerLevel sl = sp.serverLevel();
				java.util.concurrent.CompletableFuture.supplyAsync(() -> terrain(sl, v.ox(), v.oz()), net.minecraft.Util.backgroundExecutor())
						.thenAcceptAsync(cells -> ForestNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp),
								new View(v.ox(), v.oz(), v.px(), v.pz(), v.yaw(), cells, v.roads(), v.marks())), sl.getServer());
			}
			return InteractionResultHolder.sidedSuccess(st, level.isClientSide);
		}

		@Override
		public void appendHoverText(ItemStack st, @Nullable Level l, List<Component> tip, TooltipFlag f) {
			tip.add(Component.literal("§7Шляхи, річки, селища й ліси на день-два дороги навкруги"));
			tip.add(Component.literal("§8ПКМ — розгорнути"));
		}
	}

	// ------------------------------------------------------------------ збір

	static View view(ServerPlayer sp, boolean withTerrain) {
		ServerLevel l = sp.serverLevel();
		int px = sp.getBlockX(), pz = sp.getBlockZ();
		int ox = px - RADIUS, oz = pz - RADIUS;
		byte[] cells = withTerrain ? terrain(l, ox, oz) : null;
		SettlementData data = SettlementData.get(l);
		List<int[]> roads = new ArrayList<>();
		var tag = Roads.roadsTag(data);
		if (tag != null)
			for (Tag t : tag) {
				List<int[]> pts = Roads.points(data, (CompoundTag) t);
				if (pts == null || pts.size() < 2)
					continue;
				// спрощуємо: кожна 6-та точка, лише в межах мапи, відносно лівого верхнього кута
				List<Integer> out = new ArrayList<>();
				int last = pts.size() - 1;
				for (int k = 0; k <= last + 5; k += 6) {
					int i = Math.min(k, last);
					int[] p = pts.get(i);
					int rx = p[0] - ox, rz = p[1] - oz;
					boolean in = rx >= -64 && rz >= -64 && rx < RADIUS * 2 + 64 && rz < RADIUS * 2 + 64;
					if (!in) {
						flush(roads, out);
						continue;
					}
					out.add(rx);
					out.add(rz);
					if (i == last)
						break;
				}
				flush(roads, out);
			}
		List<Mark> marks = new ArrayList<>();
		for (ItemStack stack : List.of(sp.getMainHandItem(), sp.getOffhandItem())) {
			BlockPos entrance = DeepGate.markOn(stack);
			if (stack.getItem() instanceof MapItem && entrance != null) {
				marks.add(new Mark(DEEP_GATE, entrance.getX() - 10, entrance.getZ() + 3, "Кам’яний вхід Яги"));
				break;
			}
		}
		// дім — точка відродження гравця (ліжко в рідному краї), інакше місце першої появи світу; щоразу свіжа
		BlockPos home = sp.getRespawnPosition();
		boolean bed = home != null && sp.getRespawnDimension() == Level.OVERWORLD;
		if (!bed)
			home = l.getSharedSpawnPos();
		marks.add(new Mark(HOME, home.getX(), home.getZ(), bed ? "Дім" : "Місце появи"));
		for (SettlementData.Settlement s : data.all()) {
			if (!near(s.center.getX(), s.center.getZ(), px, pz))
				continue;
			int kind = s.inn() ? INN : s.extra.getBoolean("City") ? CITY : VILLAGE;
			marks.add(new Mark(kind, s.center.getX(), s.center.getZ(), s.name, kind == VILLAGE ? s.culture : null));
		}
		// передбачені, ще не згенеровані поселення: шляхи до них уже на мапі — тож і значок
		for (Tag t : Roads.mapNodes(data)) {
			CompoundTag n = (CompoundTag) t;
			if (n.getInt("S") != 0 || n.getBoolean("Legacy") || !n.contains("N") || !near(n.getInt("X"), n.getInt("Z"), px, pz))
				continue;
			int kind = n.getInt("W") > 0 ? CITY : VILLAGE;
			Culture culture = kind == VILLAGE && n.contains("C", Tag.TAG_STRING) ? Culture.byId(n.getString("C")) : null;
			marks.add(new Mark(kind, n.getInt("X"), n.getInt("Z"), n.getString("N"), culture));
		}
		for (Tag t : data.global.getList(PostStations.KEY, Tag.TAG_COMPOUND)) {
			var p = net.minecraft.core.BlockPos.of(((CompoundTag) t).getLong("Origin"));
			if (near(p.getX(), p.getZ(), px, pz))
				marks.add(new Mark(POST, p.getX(), p.getZ(), "Пошта"));
		}
		for (Tag t : data.global.getList(Fairs.KEY, Tag.TAG_COMPOUND)) {
			CompoundTag r = (CompoundTag) t;
			var p = net.minecraft.core.BlockPos.of(r.getLong("Origin"));
			// ярмарок — лише поки він справді стоїть
			if (near(p.getX(), p.getZ(), px, pz) && Fairs.active(l, r.getString("Id")))
				marks.add(new Mark(FAIR, p.getX(), p.getZ(), "Ярмарок"));
		}
		CompoundTag mill = data.global.getCompound("Mill");
		if (mill.contains("X") && near(mill.getInt("X"), mill.getInt("Z"), px, pz))
			marks.add(new Mark(MILL, mill.getInt("X"), mill.getInt("Z"), "Старий млин"));
		for (int[] c : Wagons.campsForMap(l))
			if (near(c[0], c[1], px, pz))
				marks.add(new Mark(CAMP, c[0], c[1], "Чумацький табір"));
		// у старих світах хат лісника наставлено густо — на мапі лишаємо одну на ~400 блоків
		List<int[]> foresters = new ArrayList<>();
		for (int[] f : MapMarks.get(l).near(MapMarks.FORESTER, px, pz, RADIUS + 64)) {
			boolean crowded = false;
			for (int[] o : foresters)
				crowded |= Math.abs(o[0] - f[0]) < 400 && Math.abs(o[1] - f[1]) < 400;
			if (crowded)
				continue;
			foresters.add(f);
			marks.add(new Mark(FORESTER, f[0], f[1], "Лісникова хата"));
		}
		HiddenForests h = HiddenForests.get();
		if (h != null) {
			HiddenForests.Forest m = h.master();
			if (m != null && near(m.cx, m.cz, px, pz))
				marks.add(new Mark(MASTER_FOREST, m.cx, m.cz, forestName(m) + "|" + m.radius));
			int g0x = Math.floorDiv(ox, HiddenForests.CELL), g0z = Math.floorDiv(oz, HiddenForests.CELL);
			int g1x = Math.floorDiv(ox + RADIUS * 2, HiddenForests.CELL), g1z = Math.floorDiv(oz + RADIUS * 2, HiddenForests.CELL);
			for (int gx = g0x; gx <= g1x; gx++)
				for (int gz = g0z; gz <= g1z; gz++) {
					HiddenForests.Forest f = h.cell(gx, gz);
					if (f != null && near(f.cx, f.cz, px, pz))
						marks.add(new Mark(FOREST, f.cx, f.cz, forestName(f) + "|" + f.radius));
				}
		}
		return new View(ox, oz, px, pz, sp.getYRot(), cells, roads, marks);
	}

	private static void flush(List<int[]> roads, List<Integer> out) {
		if (out.size() >= 4) {
			int[] a = new int[out.size()];
			for (int i = 0; i < a.length; i++)
				a[i] = out.get(i);
			roads.add(a);
		}
		out.clear();
	}

	private static boolean near(int x, int z, int px, int pz) {
		return Math.abs(x - px) < RADIUS + 32 && Math.abs(z - pz) < RADIUS + 32;
	}

	/** Назва лісу лісовика — стала для кожного лісу. Пуща — завжди Пуща. */
	public static String forestName(HiddenForests.Forest f) {
		if (f.master)
			return "Пуща";
		String[] a = {"Чорний", "Глухий", "Вовчий", "Дідів", "Гнилий", "Сивий", "Тихий", "Кривий", "Совиний", "Відьмин", "Ведмежий", "Мокрий", "Старий", "Зелений"};
		String[] n = {"ліс", "бір", "гай", "ліс", "діброва", "яр", "бір", "ліс"};
		long s = f.fseed ^ 0x5DEECE66DL;
		String noun = n[(int) Math.floorMod(s >> 7, (long) n.length)];
		String adj = a[(int) Math.floorMod(s >> 17, (long) a.length)];
		if (noun.equals("діброва"))
			adj = adj.endsWith("ий") ? adj.substring(0, adj.length() - 2) + "а" : adj.endsWith("ій") ? adj.substring(0, adj.length() - 2) + "я" : adj + "а";
		return adj + " " + noun;
	}

	// ------------------------------------------------------------------ місцевість (з біомів, без завантаження чанків)

	/** Кеш плиток 256×256 блоків: 16×16 клітинок по 16 блоків. */
	private static final Map<Long, byte[]> TILES = new ConcurrentHashMap<>();
	private static volatile long tileSeed;

	private static byte[] terrain(ServerLevel l, int ox, int oz) {
		if (tileSeed != l.getSeed()) {
			TILES.clear();
			tileSeed = l.getSeed();
		}
		byte[] out = new byte[N * N];
		for (int i = 0; i < N; i++)
			for (int j = 0; j < N; j++) {
				int x = ox + i * STEP, z = oz + j * STEP;
				int tx = Math.floorDiv(x, 256), tz = Math.floorDiv(z, 256);
				byte[] tile = TILES.computeIfAbsent(((long) tx << 32) ^ (tz & 0xffffffffL), k -> tile(l, tx, tz));
				out[i + j * N] = tile[(Math.floorMod(x, 256) / STEP) + (Math.floorMod(z, 256) / STEP) * 16];
			}
		return out;
	}

	private static byte[] tile(ServerLevel l, int tx, int tz) {
		var src = l.getChunkSource().getGenerator().getBiomeSource();
		var sampler = l.getChunkSource().randomState().sampler();
		byte[] t = new byte[256];
		for (int i = 0; i < 16; i++)
			for (int j = 0; j < 16; j++) {
				int x = tx * 256 + i * 16 + 8, z = tz * 256 + j * 16 + 8;
				Holder<Biome> b = src.getNoiseBiome(x >> 2, 63 >> 2, z >> 2, sampler);
				t[i + j * 16] = b.is(BiomeTags.IS_RIVER) ? RIVER : b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_DEEP_OCEAN) ? SEA
						: b.is(net.minecraft.world.level.biome.Biomes.DESERT) ? DESERT
						: b.is(BiomeTags.IS_SAVANNA) ? SAVANNA
						: b.value().coldEnoughToSnow(new BlockPos(x, 63, z)) ? SNOW
						: b.is(BiomeTags.IS_TAIGA) ? TAIGA
						: b.is(BiomeTags.IS_FOREST) ? WOOD : b.is(net.minecraft.world.level.biome.Biomes.SWAMP) || b.is(net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP) ? SWAMP
								: b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL) ? HILL : LAND;
			}
		return t;
	}
}
