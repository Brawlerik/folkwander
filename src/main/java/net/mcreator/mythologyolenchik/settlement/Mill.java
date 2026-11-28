package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.mcreator.mythologyolenchik.forest.ForestStory.Opt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.network.chat.Component;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.List;
import java.util.ArrayList;

import static net.mcreator.mythologyolenchik.settlement.MillGuestEntity.*;

/**
 * Корчма «Млин» — сюжетне завдання з корчми при шляху. Корчмар розповідає про старий водяний млин при воді: удень там
 * пустка. Хто взяв завдання і прийшов опівночі — бачить, як млин встає на центральній палі, обертається довкола себе й сідає; у
 * вікнах загоряється світло, з димаря йде дим, двері відчиняються самі, над ними з'являється вивіска «Корчма «Млин»». Тоді
 * сходиться нечисть — кожен своєю ходою (порожні чоботи, опудало з вороною, три відьми на одній мітлі через димар,
 * біси) — і гуляють до світанку: кості, пісні, пиво. На світанку всі зникають, світло гасне, корчма пустіє.
 *
 * Стан — у data.global "Mill": Players (хто взяв завдання), X/Y/Z/F/WY (де млин, куди фасадом, рівень води), S (етап: 0 —
 * пустка, 1 — встає, 2 — гуляють), T (коли сів), N (котру ніч уже було диво), B (що вже сталося цієї ночі — біти).
 *
 * Локальні координати млина (як у Builder): x 0..10 — хата (x росте до води), z 0..8 (z=0 — фасад із дверима), y=0 —
 * підлога на рівні землі; вісь колеса — x=11, колесо — x=12 з центром (y=1, z=4), низ у воді.
 */
public final class Mill {
	private Mill() {
	}

	public static final int ASK = 126;
	private static final int W = 10, D = 8;
	/** Місця гостей: x, z, до якого столу обличчям (0 — перший, 1 — другий, 2 — до середини). */
	private static final int[][] SPOTS = {{2, 3, 0}, {5, 3, 0}, {3, 2, 0}, {4, 2, 0}, {3, 4, 0}, {4, 4, 0}, {5, 5, 1}, {8, 5, 1}, {6, 4, 1}, {7, 4, 1}, {6, 6, 1},
			{7, 6, 1}, {3, 6, 2}, {4, 6, 2}, {9, 3, 2}, {2, 5, 0}, {6, 1, 3}};
	/** Куди дивитися: два столи, середина хати, бочка шулера з наперстками. */
	private static final double[][] FACE = {{4.0, 3.5}, {7.0, 5.5}, {5.0, 4.0}, {6.5, 2.5}};
	/** Бочка-стіл для наперстків (локально): шулер стоїть з боку дверей, гравець — навпроти. */
	private static final int[] THIMBLE_TABLE = {6, 1, 2};
	private static final int HOST_SPOT = 14, DULIA_SPOT = 15;

	/** Прихід: коли (тіки після того, як млин сів), хто, скільки, на які місця, що робитимуть. */
	private record Arrival(int time, int kind, int[] spots, int[] acts) {
	}

	private static final Arrival[] ARRIVALS = {new Arrival(200, BOOTS, new int[] {12}, new int[] {DANCE}), new Arrival(300, SCARECROW, new int[] {0}, new int[] {SING}),
			new Arrival(420, BROOM, new int[] {2, 3, 4}, new int[] {DRINK, LAUGH, DRINK}), new Arrival(540, CYCLOPS, new int[] {1}, new int[] {DICE}),
			new Arrival(600, PIGLET, new int[] {5}, new int[] {DICE}), new Arrival(660, PIG, new int[] {6}, new int[] {DRINK}),
			new Arrival(720, BLACK, new int[] {7, 8, 9}, new int[] {DICE, DRINK, SING}), new Arrival(800, SHAGGY, new int[] {13}, new int[] {DANCE}),
			new Arrival(880, SHULER, new int[] {16}, new int[] {SHUFFLE})};
	private static final int B_LIGHT = 0, B_SMOKE = 1, B_DOOR = 2, B_SIGN = 3, B_ARR = 4, B_TURN = 20, B_WARN = 21;
	private static final int T_LIGHT = 40, T_SMOKE = 80, T_DOOR = 130, T_SIGN = 150, T_TURN = 1300;

	// ================================================================== стан

	private static CompoundTag st(SettlementData data) {
		if (!data.global.contains("Mill", Tag.TAG_COMPOUND))
			data.global.put("Mill", new CompoundTag());
		return data.global.getCompound("Mill");
	}

	private static boolean built(CompoundTag m) {
		return m.contains("X");
	}

	private static BlockPos origin(CompoundTag m) {
		return new BlockPos(m.getInt("X"), m.getInt("Y"), m.getInt("Z"));
	}

	private static Direction facing(CompoundTag m) {
		return Direction.from2DDataValue(m.getInt("F"));
	}

	private static BlockPos local(CompoundTag m, int x, int y, int z) {
		return Builder.toWorld(origin(m), facing(m), x, y, z);
	}

	/** Точка в локальних координатах (неціла) — у світі. */
	private static Vec3 at(CompoundTag m, double ux, double uy, double uz) {
		BlockPos o = origin(m);
		double a = ux - 0.5, b = uz - 0.5, rx, rz;
		switch (facing(m)) {
			case EAST -> {
				rx = -b;
				rz = a;
			}
			case SOUTH -> {
				rx = -a;
				rz = -b;
			}
			case WEST -> {
				rx = b;
				rz = -a;
			}
			default -> {
				rx = a;
				rz = b;
			}
		}
		return new Vec3(o.getX() + 0.5 + rx, o.getY() + uy, o.getZ() + 0.5 + rz);
	}

	private static Vec3 spot(CompoundTag m, int i) {
		return at(m, SPOTS[i][0] + 0.5, 1, SPOTS[i][1] + 0.5);
	}

	private static Vec3 face(CompoundTag m, int i) {
		double[] f = FACE[SPOTS[i][2]];
		return at(m, f[0], 1, f[1]);
	}

	/** Ніч гуляння: нечисть ще може бути в корчмі. */
	static boolean night(ServerLevel l) {
		return st(SettlementData.get(l)).getInt("S") == 2;
	}

	/** Чи блок (локально) — частина млина (те, що встає разом із ним). */
	static boolean part(int x, int y, int z) {
		if (x >= 0 && x <= W && z >= 0 && z <= D && y >= 0 && y <= 12)
			return true;
		if (x >= -1 && x <= W + 1 && z >= -1 && z <= D + 1 && y >= 5 && y <= 12)
			return true;
		if (x == 11)
			return y == 1 && z == 4;
		if (x != 12)
			return false;
		int dy = y - 1, dz = z - 4, d2 = dy * dy + dz * dz;
		return d2 < 12.25 && (d2 >= 6.25 || dy == 0 || dz == 0);
	}

	private static boolean quester(CompoundTag m, UUID id) {
		for (Tag t : m.getList("Players", Tag.TAG_INT_ARRAY))
			if (NbtUtils.loadUUID(t).equals(id))
				return true;
		return false;
	}

	private static boolean questerNear(ServerLevel l, CompoundTag m, Vec3 c, double r) {
		for (Tag t : m.getList("Players", Tag.TAG_INT_ARRAY)) {
			Player p = l.getPlayerByUUID(NbtUtils.loadUUID(t));
			if (p != null && p.distanceToSqr(c) < r * r)
				return true;
		}
		return false;
	}

	// ================================================================== розмова з корчмарем

	private static final String HEARD = "OlenchikMillRumor";

	static boolean hearRumor(ServerPlayer player) {
		var data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
		if (data.getBoolean(HEARD) || Quests.isStarted(player, Quest.MILL))
			return false;
		data.putBoolean(HEARD, true);
		player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
		return true;
	}

	private static boolean canAsk(ServerPlayer player) {
		return Quests.isStarted(player, Quest.MILL) || player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(HEARD);
	}

	static void options(ServerPlayer sp, SettlerEntity e, Settlement s, ListTag opts) {
		if (canAsk(sp))
			Services.opt(opts, "Розпитати про старий млин", ASK);
	}

	/** Також відновлює запис для гравців, які взяли завдання до появи квесту в журналі. */
	private static void journal(ServerPlayer sp, CompoundTag m) {
		Quests.start(sp, Quest.MILL);
		if (!built(m) || !Quests.isActive(sp, Quest.MILL))
			return;
		BlockPos p = local(m, 5, 0, 4);
		if (!p.equals(Quests.home(sp, Quest.MILL)))
			Quests.setHome(sp, Quest.MILL, p);
		if (sp.distanceToSqr(Vec3.atCenterOf(p)) > 32 * 32)
			return;
		Quests.reach(sp, Quest.MILL, 1);
		if (m.getInt("S") == 2 && (m.getInt("B") & (1 << B_SIGN)) != 0)
			Quests.reach(sp, Quest.MILL, 2);
	}

	static void ask(ServerPlayer sp, SettlerEntity e, Settlement s) {
		if (!canAsk(sp))
			return;
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag m = st(data);
		Quests.start(sp, Quest.MILL);
		if (!quester(m, sp.getUUID())) {
			ListTag ps = m.getList("Players", Tag.TAG_INT_ARRAY);
			ps.add(NbtUtils.createUUID(sp.getUUID()));
			m.put("Players", ps);
			m.putInt("Inn", s.id);
		}
		if (!built(m)) {
			Site site = find(l, data, s.center, 40, 480, true);
			if (site != null)
				build(l, data, m, site);
		}
		data.changed();
		journal(sp, m);
		if (!built(m)) {
			Dialogue.open(sp, e, "Млин? Е-е... Є десь тут старий водяний млин при воді, та я вже й забув, де саме — давно не ходив. Удень там пустка, колесо мохом "
					+ "поросло. А вночі, кажуть, світиться, і гомін, і музика... Хто ходив — вертався веселий, тільки без грошей і без чобіт. Як натрапиш — іди опівночі.");
			return;
		}
		BlockPos o = local(m, 5, 0, 4);
		int dx = o.getX() - e.getBlockX(), dz = o.getZ() - e.getBlockZ();
		int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz) / 10.0) * 10;
		String[] dirs = {"на схід", "на південний схід", "на південь", "на південний захід", "на захід", "на північний захід", "на північ", "на північний схід"};
		String dir = dirs[Math.floorMod(Math.round((float) (Math.atan2(dz, dx) / (Math.PI / 4))), 8)];
		Dialogue.open(sp, e, "Старий млин? Та є тут один, водяний, при воді — " + dir + " звідси, кроків за " + dist + ". Удень там пустка: ні мірошника, ні "
				+ "помольців, колесо мохом поросло. А вночі... люди кажуть, вогонь там світиться, і гомін чути, і музика. Хто ходив — назад вертався веселий, тільки "
				+ "без грошей і без чобіт. Я б не радив. Але як уже підеш — іди опівночі, бо раніше там нема на що дивитися.");
	}

	/** Для перевірки (/olenchik mlyn): узяти завдання без корчмаря й поставити млин при найближчій воді. */
	static String debugStart(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag m = st(data);
		if (!quester(m, sp.getUUID())) {
			ListTag ps = m.getList("Players", Tag.TAG_INT_ARRAY);
			ps.add(NbtUtils.createUUID(sp.getUUID()));
			m.put("Players", ps);
			Settlement inn = null;
			for (Settlement o : data.inns())
				if (inn == null || o.center.distSqr(sp.blockPosition()) < inn.center.distSqr(sp.blockPosition()))
					inn = o;
			m.putInt("Inn", inn != null ? inn.id : -1);
		}
		if (!built(m)) {
			Site site = find(l, data, sp.blockPosition(), 16, 480, false);
			if (site != null)
				build(l, data, m, site);
		}
		data.changed();
		journal(sp, m);
		if (!built(m))
			return "§cУ завантаженій місцевості ще нема сухого берега з місцем для колеса у воді. Пройди вздовж річки й повтори /olenchik mlyn; квест уже є в записнику.";
		BlockPos o = local(m, 5, 0, 4);
		return "§aМлин стоїть на " + o.getX() + " " + o.getY() + " " + o.getZ() + ". Опівночі (/time set 17500) підійди ближче, ніж на 96 блоків.";
	}

	// ================================================================== місце при воді

	private record Site(BlockPos origin, Direction facing, int waterY) {
	}

	/** Верх твердої землі в колонці (без дерев і трави); MIN_VALUE — там вода. */
	private static int ground(ServerLevel l, int x, int z) {
		int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top, z);
		for (int y = top; y > top - 16; y--) {
			BlockState s = l.getBlockState(p.setY(y));
			if (!s.getFluidState().isEmpty())
				return Integer.MIN_VALUE;
			if (s.is(BlockTags.ICE))
				return Integer.MIN_VALUE;
			if (s.isAir() || Builder.tree(s) || s.canBeReplaced() || !s.isFaceSturdy(l, p, Direction.UP))
				continue;
			// Латаття, крижина чи тонкий настил над водою — не берег.
			if (!l.getFluidState(p.below()).isEmpty())
				return Integer.MIN_VALUE;
			return y;
		}
		return Integer.MIN_VALUE;
	}

	/** Рівень води в колонці (верхній блок води) або MIN_VALUE. */
	private static int water(ServerLevel l, int x, int z) {
		int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
		for (int y = top; y >= top - 1; y--)
			if (l.getFluidState(new BlockPos(x, y, z)).is(FluidTags.WATER))
				return y;
		return Integer.MIN_VALUE;
	}

	@Nullable
	private static Site find(ServerLevel l, SettlementData data, BlockPos c, int r1, int r2, boolean avoidPlayers) {
		for (int r = r1; r <= r2; r += 4) {
			int n = Math.max(8, (int) (2 * Math.PI * r / 2));
			for (int i = 0; i < n; i++) {
				double a = 2 * Math.PI * i / n;
				int x = c.getX() + (int) Math.round(Math.cos(a) * r), z = c.getZ() + (int) Math.round(Math.sin(a) * r);
				if (!l.hasChunkAt(new BlockPos(x, 64, z)) || water(l, x, z) == Integer.MIN_VALUE)
					continue;
				for (Direction f : Direction.Plane.HORIZONTAL) {
					BlockPos w = Builder.toWorld(BlockPos.ZERO, f, 12, 0, 4);
					Site s = test(l, data, new BlockPos(x - w.getX(), 0, z - w.getZ()), f);
					if (s == null)
						continue;
					Vec3 mid = Vec3.atCenterOf(Builder.toWorld(s.origin, f, 5, 0, 4));
					if (avoidPlayers && l.getNearestPlayer(mid.x, mid.y, mid.z, 40, false) != null)
						continue;
					return s;
				}
			}
		}
		return null;
	}

	@Nullable
	private static Site test(ServerLevel l, SettlementData data, BlockPos o0, Direction f) {
		for (int[] k : new int[][] {{-2, -2}, {14, -2}, {-2, 10}, {14, 10}})
			if (!l.hasChunkAt(Builder.toWorld(o0, f, k[0], 0, k[1])))
				return null;
		BlockPos mid = Builder.toWorld(o0, f, 5, 0, 4);
		int g0 = ground(l, mid.getX(), mid.getZ());
		if (g0 == Integer.MIN_VALUE)
			return null;
		// підлога — на середній висоті берега під усім млином (з одного стовпчика вона бувала в ямі — млин вкопувався)
		long sum = 0;
		int cnt = 0;
		for (int x = 0; x <= W; x += 2)
			for (int z = 0; z <= D; z += 2) {
				BlockPos p = Builder.toWorld(o0, f, x, 0, z);
				int gy = ground(l, p.getX(), p.getZ());
				if (gy == Integer.MIN_VALUE)
					return null;
				sum += gy;
				cnt++;
			}
		int g = (int) Math.round((double) sum / cnt);
		for (Settlement s : data.all())
			if (s.center.distSqr(new BlockPos(mid.getX(), s.center.getY(), mid.getZ())) < Math.pow(s.radius + 50, 2))
				return null;
		for (Settlement s : data.inns())
			if (s.center.distSqr(new BlockPos(mid.getX(), s.center.getY(), mid.getZ())) < 50 * 50)
				return null;
		for (int x = 0; x <= W; x++)
			for (int z = 0; z <= D; z++) {
				BlockPos p = Builder.toWorld(o0, f, x, 0, z);
				int gy = ground(l, p.getX(), p.getZ());
				if (gy == Integer.MIN_VALUE || Math.abs(gy - g) > 3)
					return null;
				if(!Builder.natural(l.getBlockState(new BlockPos(p.getX(),gy,p.getZ()))))
					return null;
				// Сухий нерівний берег вирівнює підмурок; воду під будівлею не допускаємо.
			}
		int wy = Integer.MIN_VALUE;
		for (int z = 3; z <= 5; z++) {
				BlockPos p = Builder.toWorld(o0, f, 12, 0, z);
				int y = water(l, p.getX(), p.getZ());
				if (y < g - 2 || y > g )
					return null;
				wy = Math.max(wy, y);
			}
		// Усі підводні лопаті мають уміщатися у воді, а не врізатися в дно чи берег.
		for (int y = -2; y <= 4; y++)
			for (int z = 1; z <= 7; z++) {
				if (!part(12, y, z))
					continue;
				BlockPos p = Builder.toWorld(new BlockPos(o0.getX(), g, o0.getZ()), f, 12, y, z);
				BlockState s = l.getBlockState(p);
				if (p.getY() <= wy ? !s.getFluidState().is(FluidTags.WATER) : !s.isAir() && !s.canBeReplaced() && !Builder.tree(s))
					return null;
			}
		// Нерівний природний берег можна вирівняти, чужу будову — не зрізати.
		for(int x=-2;x<=13;x++)for(int z=-2;z<=10;z++)for(int y=1;y<=16;y++) {
			BlockPos p=Builder.toWorld(new BlockPos(o0.getX(),g,o0.getZ()),f,x,y,z);
			BlockState state=l.getBlockState(p);
			if(state.hasBlockEntity() || state.getFluidState().isEmpty() && !Builder.natural(state))return null;
		}
		return new Site(new BlockPos(o0.getX(), g, o0.getZ()), f, wy);
	}

	// ================================================================== будова (покинутий млин)

	private static Builder builder(ServerLevel l, CompoundTag m) {
		return new Builder(l, BoundingBox.infinite(), origin(m), facing(m));
	}

	static void atlasBuild(ServerLevel level, BlockPos origin) {
		build(level, SettlementData.get(level), new CompoundTag(), new Site(origin, Direction.NORTH, origin.getY() - 1));
	}

	private static void build(ServerLevel l, SettlementData data, CompoundTag m, Site site) {
		m.putInt("X", site.origin.getX());
		m.putInt("Y", site.origin.getY());
		m.putInt("Z", site.origin.getZ());
		m.putInt("F", site.facing.get2DDataValue());
		m.putInt("WY", site.waterY);
		m.putInt("S", 0);
		data.changed();
		Builder b = builder(l, m);
		RandomSource r = RandomSource.create(site.origin.asLong());
		BlockState air = Blocks.AIR.defaultBlockState();
		// розчистити місце (дерева, кущі), воду не чіпаємо
		for (int x = -2; x <= 13; x++)
			for (int z = -2; z <= 10; z++)
				for (int y = 1; y <= 16; y++)
					if (b.get(x, y, z).getFluidState().isEmpty() && !b.get(x, y, z).isAir())
						b.set(x, y, z, air);
		BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState(), cob = Blocks.COBBLESTONE.defaultBlockState(), moss = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState(), stair = Blocks.SPRUCE_STAIRS.defaultBlockState();
		// підмурок: до твердої землі
		for (int x = 0; x <= W; x++)
			for (int z = 0; z <= D; z++)
				for (int y = -1; y >= -6; y--) {
					BlockState s = b.get(x, y, z);
					if (!s.canBeReplaced() && s.getFluidState().isEmpty())
						break;
					b.set(x, y, z, r.nextInt(3) == 0 ? moss : cob);
				}
		b.fill(0, 0, 0, W, 0, D, plank);
		// стіни: знизу камінь, далі дошки, по кутах — колоди
		for (int y = 1; y <= 4; y++)
			for (int x = 0; x <= W; x++)
				for (int z = 0; z <= D; z++) {
					if (x != 0 && x != W && z != 0 && z != D)
						continue;
					boolean corner = (x == 0 || x == W) && (z == 0 || z == D);
					b.set(x, y, z, corner ? log : y == 1 ? (r.nextInt(3) == 0 ? moss : cob) : plank);
				}
		// дах-двосхилий уздовж x, зі звисами; щипці дошками
		for (int i = 0; i <= 4; i++) {
			int y = 5 + i;
			for (int x = -1; x <= W + 1; x++) {
				b.set(x, y, -1 + i, Builder.stairs(stair, Direction.SOUTH, false));
				b.set(x, y, D + 1 - i, Builder.stairs(stair, Direction.NORTH, false));
			}
			for (int z = i; z <= D - i; z++) {
				b.set(0, y, z, plank);
				b.set(W, y, z, plank);
			}
		}
		for (int x = -1; x <= W + 1; x++) {
			b.set(x, 9, 4, plank);
			b.set(x, 10, 4, Builder.slab(Blocks.SPRUCE_SLAB.defaultBlockState(), false));
		}
		// балка під стелею — з неї звисатимуть ліхтарі
		for (int x = 0; x <= W; x++)
			b.set(x, 5, 4, Builder.axis(log, Direction.Axis.X));
		// двері й вікна
		b.door(5, 1, 0, SettlementContent.lockDoor.defaultBlockState(), Direction.NORTH); // замок ставить lockUp при першому тіку
		for (int[] w : WINDOWS)
			b.set(w[0], 2, w[1], air);
		// димар у кутку: камінь крізь дах
		for (int y = 1; y <= 9; y++)
			b.set(1, y, 7, r.nextInt(4) == 0 ? moss : cob);
		b.set(2, 1, 7, Blocks.CAULDRON.defaultBlockState());
		// шинквас, столи (верхні півплити), жорна, мішки з борошном
		for (int z = 2; z <= 4; z++)
			b.set(8, 1, z, Builder.axis(Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Z));
		BlockState table = Builder.slab(Blocks.DARK_OAK_SLAB.defaultBlockState(), true);
		for (int[] t : new int[][] {{3, 3}, {4, 3}, {6, 5}, {7, 5}})
			b.set(t[0], 1, t[1], table);
		b.set(9, 1, 7, Blocks.GRINDSTONE.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
		b.set(9, 1, 6, Blocks.WHITE_WOOL.defaultBlockState());
		b.set(9, 1, 1, Blocks.HAY_BLOCK.defaultBlockState());
		b.set(THIMBLE_TABLE[0], THIMBLE_TABLE[1], THIMBLE_TABLE[2], Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		// вісь і колесо (низ — у воді)
		b.set(11, 1, 4, Builder.axis(log, Direction.Axis.X));
		b.set(12, 1, 4, Builder.axis(log, Direction.Axis.X));
		BlockState rim = Blocks.SPRUCE_PLANKS.defaultBlockState(), spoke = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
		for (int dy = -3; dy <= 3; dy++)
			for (int dz = -3; dz <= 3; dz++) {
				double d = Math.sqrt(dy * dy + dz * dz);
				if (d >= 2.5 && d < 3.5)
					b.set(12, 1 + dy, 4 + dz, rim);
				else if (d > 0 && d < 2.5 && (dy == 0 || dz == 0))
					b.set(12, 1 + dy, 4 + dz, Builder.axis(spoke, dy == 0 ? Direction.Axis.Z : Direction.Axis.Y));
			}
		furnish(b);
		m.putInt("V", 2);
		fitTerrain(b);
		// стежка від дверей
		for (int z = -1; z >= -4; z--)
			for (int x = 4; x <= 6; x++)
				if (b.get(x, 0, z).is(Blocks.GRASS_BLOCK) && r.nextInt(4) != 0)
					b.set(x, 0, z, Blocks.DIRT_PATH.defaultBlockState());
		b.finish();
	}

	/**
	 * Земля довкола млина: два блоки від стін — рівно з підлогою, далі — схил не крутіший за блок на блок (вище берег
	 * зрізаємо, ями засипаємо). З боку води (колесо) не чіпаємо.
	 */
	private static void fitTerrain(Builder b) {
		BlockState dirt = Blocks.DIRT.defaultBlockState(), grass = Blocks.GRASS_BLOCK.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		for (int x = -9; x <= W; x++)
			for (int z = -9; z <= D + 9; z++) {
				if (x >= 0 && z >= 0 && z <= D)
					continue; // сама будівля
				int d = Math.max(Math.max(-x, 0), Math.max(Math.max(-z, z - D), 0));
				int band = Math.max(0, d - 2);
				// верх землі в стовпчику (локально), вода — не чіпаємо
				int top = Integer.MIN_VALUE;
				boolean wet = false;
				for (int y = 14; y >= -12; y--) {
					BlockState s = b.get(x, y, z);
					if (!s.getFluidState().isEmpty()) {
						wet = true;
						break;
					}
					if (s.isAir() || s.canBeReplaced() || Builder.tree(s))
						continue;
					if (!Builder.natural(s))
						top = Integer.MAX_VALUE; // чужа будова — не чіпаємо
					else
						top = y;
					break;
				}
				if (wet || top == Integer.MIN_VALUE || top == Integer.MAX_VALUE)
					continue;
				int hi = band, lo = -band;
				if (top > hi) {
					// зрізати: разом із травою й кущами над зрізаним
					for (int y = top + 2; y > hi; y--)
						if (b.get(x, y, z).getFluidState().isEmpty() && (Builder.natural(b.get(x, y, z)) || b.get(x, y, z).canBeReplaced()))
							b.set(x, y, z, air);
					if (b.get(x, hi, z).is(Blocks.DIRT))
						b.set(x, hi, z, grass);
				} else if (top < lo) {
					// засипати: трава зверху, земля під нею (рослинку, що стояла в ямі, — прибрати)
					for (int y = top + 1; y <= lo; y++) {
						if (!b.get(x, y, z).isAir() && !b.get(x, y, z).canBeReplaced())
							break;
						b.set(x, y, z, y == lo ? grass : dirt);
					}
					if (b.get(x, top, z).is(Blocks.GRASS_BLOCK))
						b.set(x, top, z, dirt);
					if (b.get(x, lo + 1, z).canBeReplaced() && b.get(x, lo + 1, z).getFluidState().isEmpty())
						b.set(x, lo + 1, z, air);
				}
			}
	}

	// ================================================================== ніч

	static void tick(ServerLevel l, SettlementData data) {
		if (!data.global.contains("Mill", Tag.TAG_COMPOUND))
			return;
		CompoundTag m = st(data);
		if (m.getList("Players", Tag.TAG_INT_ARRAY).isEmpty())
			return;
		for (ServerPlayer sp : l.players())
			if (quester(m, sp.getUUID()))
				journal(sp, m);
		long now = l.getGameTime();
		if (!built(m)) {
			// ще не знайшли місця — шукаємо біля тих, хто взяв завдання (і будуємо, коли поруч нікого)
			if (now % 600 == 0)
				for (Tag t : m.getList("Players", Tag.TAG_INT_ARRAY))
					if (l.getPlayerByUUID(NbtUtils.loadUUID(t)) instanceof ServerPlayer sp) {
						Site site = find(l, data, sp.blockPosition(), 48, 192, true);
						if (site != null) {
							build(l, data, m, site);
							break;
						}
					}
			return;
		}
		BlockPos o = origin(m);
		if (!l.isPositionEntityTicking(o))
			return;
		if (m.getInt("V") < 2 && m.getInt("S") == 0) {
			Builder fb = builder(l, m);
			furnish(fb);
			fb.finish();
			m.putInt("V", 2);
			data.changed();
		}
		if (m.getInt("V") < 3) {
			lockUp(l, m);
			m.putInt("V", 3);
			data.changed();
		}
		int h = Village.hour(l), stage = m.getInt("S");
		long day = Village.day(l), nightId = h >= 12 ? day : day - 1;
		Vec3 mid = at(m, 5.5, 1, 4.5);
		switch (stage) {
			case 0 -> {
				if ((h >= 23 || h < 3) && m.getLong("N") != nightId + 1 && questerNear(l, m, mid, 96)) {
					m.putLong("N", nightId + 1);
					m.putInt("S", 1);
					m.putLong("T", now);
					data.changed();
					MillEntity.start(l, o, facing(m), m.getInt("WY"));
				}
			}
			case 1 -> {
				// млин піднявся, а сутності вже нема (вивантажили?) — вважаємо, що сів
				if (now - m.getLong("T") > MillEntity.LAND + 200 && l.getEntitiesOfClass(MillEntity.class, new AABB(o).inflate(20)).isEmpty())
					landed(l);
			}
			case 2 -> {
				if (h >= 5 && h < 20) {
					dawn(l, data, m);
					return;
				}
				if (h == 4 && once(m, B_WARN)) {
					// за годину до півнів корчмар гукає: допивайте
					for (ServerPlayer sp : l.players())
						if (sp.distanceToSqr(mid) < 24 * 24)
							sp.sendSystemMessage(Component.literal("§6Корчмар: §fДопивайте, гості дорогі, — скоро півні. Хто не вийде сам, того вийде млин."));
					for (MillGuestEntity g : guests(l, m))
						if (g.kind() == HOST)
							say(g, "Скоро півні! Допивайте!", l.getGameTime(), 80);
					data.changed();
				}
				party(l, data, m, now - m.getLong("T"));
			}
			default -> m.putInt("S", 0);
		}
	}

	/** Млин сів на місце: починається ніч у корчмі. */
	static void landed(ServerLevel l) {
		SettlementData data = SettlementData.get(l);
		CompoundTag m = st(data);
		m.putInt("S", 2);
		m.putLong("T", l.getGameTime());
		m.putInt("B", 0);
		m.putInt("Need", l.random.nextInt(NEEDS.length));
		m.putBoolean("NeedDone", false);
		data.changed();
	}

	private static boolean once(CompoundTag m, int bit) {
		int b = m.getInt("B");
		if ((b & (1 << bit)) != 0)
			return false;
		m.putInt("B", b | (1 << bit));
		return true;
	}

	private static final int[][] LANTERNS = {{3, 4, 4, 1}, {7, 4, 4, 1}, {4, 2, 3, 0}, {7, 2, 5, 0}};
	private static final int[][] CANDLES = {{2, 2, 0}, {8, 2, 0}, {0, 2, 4}, {W, 2, 6}, {4, 2, D}};

	private static void party(ServerLevel l, SettlementData data, CompoundTag m, long e) {
		Builder b = builder(l, m);
		if (e >= T_LIGHT && once(m, B_LIGHT)) {
			// віконниці навстіж, павутиння — геть (корчмар махнув рукою, і в млині як після толоки)
			shutters(b, false);
			for (int[] c : OLD_WEBS)
				if (b.get(c[0], c[1], c[2]).is(Blocks.COBWEB))
					b.set(c[0], c[1], c[2], Blocks.AIR.defaultBlockState());
			// у вікнах — світло: ліхтарі з балки й на столах, свічки на підвіконнях
			for (int[] p : LANTERNS)
				if (b.get(p[0], p[1], p[2]).isAir())
					b.set(p[0], p[1], p[2], Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, p[3] == 1));
			for (int[] p : CANDLES)
				if (b.get(p[0], p[1], p[2]).isAir())
					b.set(p[0], p[1], p[2], Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
			b.finish();
			l.playSound(null, BlockPos.containing(at(m, 5, 2, 4)), SoundEvents.FIRECHARGE_USE, SoundSource.AMBIENT, 0.6F, 0.6F);
			// за шинквасом — корчмар, біля печі — Дуля
			guest(l, m, HOST, spot(m, HOST_SPOT), HOST_SPOT, IDLE);
			guest(l, m, DULIA, spot(m, DULIA_SPOT), DULIA_SPOT, LAUGH);
			data.changed();
		}
		if (e >= T_SMOKE && once(m, B_SMOKE)) {
			b.set(1, 10, 7, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true));
			b.finish();
			data.changed();
		}
		if (e >= T_DOOR && once(m, B_DOOR)) {
			door(l, m, true);
			data.changed();
		}
		if (e >= T_SIGN && once(m, B_SIGN)) {
			b.set(5, 3, -1, Builder.facing(Blocks.DARK_OAK_WALL_SIGN.defaultBlockState(), Direction.NORTH));
			b.finish();
			Inns.text(l, local(m, 5, 3, -1), "Корчма", "«Млин»", "");
			BlockPos sp = local(m, 5, 3, -1);
			l.sendParticles(ParticleTypes.ENCHANT, sp.getX() + 0.5, sp.getY() + 0.5, sp.getZ() + 0.5, 30, 0.5, 0.3, 0.5, 0.5);
			l.playSound(null, sp, SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.AMBIENT, 0.8F, 0.8F);
			data.changed();
		}
		for (int i = 0; i < ARRIVALS.length; i++) {
			Arrival a = ARRIVALS[i];
			if (e < a.time || (m.getInt("B") & (1 << (B_ARR + i))) != 0)
				continue;
			if (arrive(l, m, a)) {
				once(m, B_ARR + i);
				data.changed();
			}
			break; // по одному за раз
		}
		if (e >= T_TURN && once(m, B_TURN)) {
			// порожні чоботи обертаються на рожевого круглого біса
			for (MillGuestEntity g : guests(l, m))
				if (g.kind() == BOOTS) {
					Vec3 p = g.position();
					int sp = g.spot;
					g.poof();
					l.sendParticles(ParticleTypes.WITCH, p.x, p.y + 0.5, p.z, 25, 0.3, 0.5, 0.3, 0.1);
					guest(l, m, ROUND, p, sp, DANCE);
				}
			data.changed();
		}
		chatter(l, m, e);
		// гуляння чути здалеку
		if (e > 200 && l.random.nextInt(3) == 0) {
			SoundEvent[] tunes = {SoundEvents.NOTE_BLOCK_BANJO.value(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(),
					SoundEvents.NOTE_BLOCK_GUITAR.value()};
			Vec3 c = at(m, 5, 2, 4);
			l.playSound(null, c.x, c.y, c.z, tunes[l.random.nextInt(tunes.length)], SoundSource.RECORDS, 0.9F, 0.5F + l.random.nextInt(12) / 12F);
		}
	}

	private static List<MillGuestEntity> guests(ServerLevel l, CompoundTag m) {
		return l.getEntitiesOfClass(MillGuestEntity.class, new AABB(origin(m)).inflate(120, 60, 120), g -> !g.getPersistentData().getBoolean(VillageEvents.TAG) && !g.getPersistentData().getBoolean(WitchHunt.TAG));
	}

	private static MillGuestEntity guest(ServerLevel l, CompoundTag m, int kind, Vec3 pos, int spot, int act) {
		MillGuestEntity g = new MillGuestEntity(SettlementContent.millGuest, l);
		g.setKind(kind);
		g.spot = spot;
		Vec3 f = spot >= 0 ? face(m, spot) : null;
		float yaw = f == null ? 0 : (float) (Mth.atan2(f.z - pos.z, f.x - pos.x) * Mth.RAD_TO_DEG) - 90F;
		g.moveTo(pos.x, pos.y, pos.z, yaw, 0);
		g.yHeadRot = yaw;
		g.yBodyRot = yaw;
		if (spot >= 0)
			g.route(List.of(pos), act, f, false);
		l.addFreshEntity(g);
		if (kind == HOST || kind == DULIA)
			l.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y + 1, pos.z, 8, 0.2, 0.4, 0.2, 0.01);
		return g;
	}

	/** Звідки прийде гість: на суходолі, кроків за сорок, де ніхто не бачить. */
	@Nullable
	private static Vec3 approach(ServerLevel l, CompoundTag m, boolean air) {
		Vec3 c = at(m, 5.5, 0, 4.5), back = at(m, -10, 0, 4.5).subtract(c);
		double base = Math.atan2(back.z, back.x);
		for (int k = 0; k < 9; k++) {
			double a = base + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * Math.toRadians(20) + (l.random.nextDouble() - 0.5) * 0.3;
			double r = 34 + l.random.nextInt(10);
			int x = (int) Math.floor(c.x + Math.cos(a) * r), z = (int) Math.floor(c.z + Math.sin(a) * r);
			if (!l.isPositionEntityTicking(new BlockPos(x, (int) c.y, z)))
				continue;
			int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (!l.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() && !air)
				continue;
			if (air)
				y = Math.max(y, (int) c.y) + 18;
			if (l.getNearestPlayer(x + 0.5, y, z + 0.5, 24, false) != null)
				continue;
			return new Vec3(x + 0.5, y, z + 0.5);
		}
		return null;
	}

	private static List<Vec3> walk(CompoundTag m, int spot) {
		// перед дверима, на порозі (по осі отвору), у сінях — і до свого місця
		return List.of(at(m, 5.5, 1, -1.5), at(m, 5.5, 1, -0.4), at(m, 5.5, 1, 1.5), spot(m, spot));
	}

	private static boolean arrive(ServerLevel l, CompoundTag m, Arrival a) {
		Vec3 p = approach(l, m, a.kind == BROOM);
		if (p == null)
			return false;
		if (a.kind == BROOM) {
			// три відьми на одній мітлі — над димар і вниз у трубу
			MillGuestEntity br = guest(l, m, BROOM, p, -1, IDLE);
			br.glideSpeed(0.45F);
			br.route(List.of(at(m, 1.5, 15, 7.5), at(m, 1.5, 11.2, 7.5)), IDLE, null, true);
			return true;
		}
		for (int i = 0; i < a.spots.length; i++) {
			Vec3 q = p.add(i == 0 ? 0 : (i == 1 ? 1.2 : -1.2), 0, i == 0 ? 0 : 0.8);
			MillGuestEntity g = guest(l, m, a.kind, q, -1, IDLE);
			g.spot = a.spots[i];
			List<Vec3> w = new ArrayList<>(walk(m, a.spots[i]));
			g.route(w, a.acts[i], face(m, a.spots[i]), false);
			g.doorway(1, 2); // з ґанку на поріг і в сіни — рівно крізь двері
			if (a.kind == SHULER) {
				// бочка-стіл (у старих млинах її ще нема — ставимо)
				Builder bb = builder(l, m);
				if (!bb.get(THIMBLE_TABLE[0], THIMBLE_TABLE[1], THIMBLE_TABLE[2]).is(Blocks.BARREL)) {
					bb.set(THIMBLE_TABLE[0], THIMBLE_TABLE[1], THIMBLE_TABLE[2], Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
					bb.finish();
				}
				g.setTable(local(m, THIMBLE_TABLE[0], THIMBLE_TABLE[1], THIMBLE_TABLE[2]));
			}
			if (a.kind == SCARECROW) {
				MillGuestEntity crow = guest(l, m, CROW, q.add(0, 2, 0), -1, IDLE);
				crow.startRiding(g, true);
			}
		}
		return true;
	}

	/** Гість дійшов до точки маршруту. */
	static void reached(ServerLevel l, MillGuestEntity g, int wi) {
		CompoundTag m = st(SettlementData.get(l));
		if (!built(m))
			return;
		if (g.kind() == SCARECROW && wi == 1)
			// ворона злітає з горщика й залітає в двері — на стіл
			for (var pass : List.copyOf(g.getPassengers()))
				if (pass instanceof MillGuestEntity c && c.kind() == CROW) {
					c.stopRiding();
					c.glideSpeed(0.22F);
					c.route(List.of(at(m, 5.5, 2.4, -0.5), at(m, 5.5, 2.2, 1.5), at(m, 3.5, 2.0, 3.5)), IDLE, at(m, 5.5, 1, 0), true);
					l.playSound(null, c.blockPosition(), SoundEvents.PARROT_FLY, SoundSource.HOSTILE, 1F, 0.6F);
				}
		if (g.kind() == BROOM && g.arrived()) {
			// пірнули в трубу — і вже біля печі, троє
			Vec3 top = g.position();
			l.sendParticles(ParticleTypes.LARGE_SMOKE, top.x, top.y, top.z, 20, 0.3, 0.3, 0.3, 0.05);
			g.discard();
			Vec3 hearth = at(m, 2.5, 1, 6.5);
			l.sendParticles(ParticleTypes.LARGE_SMOKE, hearth.x, hearth.y + 0.5, hearth.z, 30, 0.6, 0.5, 0.6, 0.03);
			l.playSound(null, BlockPos.containing(hearth), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 1.2F, 1F);
			Arrival a = ARRIVALS[2];
			double[][] at0 = {{2.5, 6.5}, {3.5, 6.5}, {2.5, 5.5}};
			for (int i = 0; i < 3; i++) {
				MillGuestEntity w = guest(l, m, WITCH, at(m, at0[i][0], 1, at0[i][1]), -1, IDLE);
				w.spot = a.spots[i];
				w.route(List.of(spot(m, a.spots[i])), a.acts[i], face(m, a.spots[i]), false);
			}
		}
	}

	/**
	 * Двері й віконниці корчми — під замок: ялинові двері клієнт встигав відчинити, поки сервер відмовляв (блимали), а віконниці
	 * відчинялися рукою ще до гулянки. Тепер двері — замкові (відмикає ключ корчмаря; зсередини — засувка), віконниці рукою не
	 * відчиняються. Старі млини переробляються на місці, зі збереженням того, як стояли.
	 */
	private static void lockUp(ServerLevel l, CompoundTag m) {
		BlockPos low = local(m, 5, 1, 0);
		BlockState s = l.getBlockState(low);
		boolean open = s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.OPEN);
		if (s.getBlock() instanceof DoorBlock && !s.is(SettlementContent.lockDoor)) {
			BlockState d = SettlementContent.lockDoor.defaultBlockState().setValue(DoorBlock.FACING, s.getValue(DoorBlock.FACING)).setValue(DoorBlock.HINGE, s.getValue(DoorBlock.HINGE))
					.setValue(DoorBlock.OPEN, open);
			l.setBlock(low, d.setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 2 | 16);
			l.setBlock(low.above(), d.setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2 | 16);
		}
		LockDoors.setLock(l, low, open ? 0 : lockId(m), "Двері корчми на важкому замку. За віконницями темно й тихо.", true);
		for (int[] w : WINDOWS) {
			BlockPos p = local(m, w[0], 2, w[1]);
			BlockState c = l.getBlockState(p);
			if (c.is(Blocks.SPRUCE_TRAPDOOR))
				l.setBlock(p, SettlementContent.millShutter.defaultBlockState().setValue(TrapDoorBlock.FACING, c.getValue(TrapDoorBlock.FACING))
						.setValue(TrapDoorBlock.OPEN, c.getValue(TrapDoorBlock.OPEN)).setValue(TrapDoorBlock.HALF, c.getValue(TrapDoorBlock.HALF)), 2);
		}
	}

	private static void door(ServerLevel l, CompoundTag m, boolean open) {
		LockDoors.setLock(l, local(m, 5, 1, 0), open ? 0 : lockId(m), "Двері корчми на важкому замку. За віконницями темно й тихо.", true);
		for (int y = 1; y <= 2; y++) {
			BlockPos p = local(m, 5, y, 0);
			BlockState s = l.getBlockState(p);
			if (s.getBlock() instanceof DoorBlock)
				l.setBlock(p, s.setValue(DoorBlock.OPEN, open), 10);
		}
		l.playSound(null, local(m, 5, 1, 0), open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1F, open ? 0.5F : 0.8F);
	}

	/** Світанок: усі зникають, світло гасне, двері зачиняються, вивіски — як не було. */
	private static void dawn(ServerLevel l, SettlementData data, CompoundTag m) {
		for (MillGuestEntity g : guests(l, m)) {
			if (g.kind() == SHULER)
				Thimbles.refund(g);
			g.poof();
		}
		// хто засидівся — опиняється на ґанку: млин гостей не замикає
		Vec3 porch = at(m, 5.5, 1, -2.5), door = at(m, 5.5, 1, 0);
		float away = (float) (Mth.atan2(porch.z - door.z, porch.x - door.x) * Mth.RAD_TO_DEG) - 90F;
		for (ServerPlayer sp : l.players())
			if (inside(m, sp)) {
				sp.teleportTo(l, porch.x, porch.y, porch.z, away, 0);
				sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
				sp.sendSystemMessage(Component.literal("§7Заспівали півні — і ти й незчувся, як опинився надворі. За спиною рипнули двері, і в млині знову темно й тихо."));
			}
		Builder b = builder(l, m);
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int[] p : LANTERNS)
			if (b.get(p[0], p[1], p[2]).is(Blocks.LANTERN))
				b.set(p[0], p[1], p[2], air);
		for (int[] p : CANDLES)
			if (b.get(p[0], p[1], p[2]).is(Blocks.CANDLE))
				b.set(p[0], p[1], p[2], air);
		if (b.get(1, 10, 7).is(Blocks.CAMPFIRE))
			b.set(1, 10, 7, air);
		if (b.get(5, 3, -1).is(Blocks.DARK_OAK_WALL_SIGN))
			b.set(5, 3, -1, air);
		shutters(b, true);
		for (int[] c : WEBS)
			if (b.get(c[0], c[1], c[2]).isAir())
				b.set(c[0], c[1], c[2], Blocks.COBWEB.defaultBlockState());
		b.finish();
		door(l, m, false);
		m.putInt("S", 0);
		m.putInt("B", 0);
		data.changed();
	}

	// ================================================================== лад, віконниці, замок, захист

	private static final int[][] WINDOWS = {{2, 0}, {8, 0}, {0, 4}, {W, 6}, {4, D}};
	/** Павутиння вдень (по кутах під стелею) і все, що могло лишитися в старих млинах. */
	private static final int[][] WEBS = {{1, 4, 1}, {9, 4, 7}, {3, 6, 4}};
	private static final int[][] OLD_WEBS = {{1, 4, 1}, {9, 4, 7}, {5, 4, 7}, {9, 4, 1}, {1, 3, 1}, {3, 6, 4}, {7, 6, 3}};

	/** Віконниці: зачинені — у млині темно; відчинені — порожні вікна, на підвіконнях свічки. */
	private static void shutters(Builder b, boolean closed) {
		for (int[] w : WINDOWS) {
			Direction out = w[1] == 0 ? Direction.NORTH : w[1] == D ? Direction.SOUTH : w[0] == 0 ? Direction.WEST : Direction.EAST;
			BlockState cur = b.get(w[0], 2, w[1]);
			if (closed && (cur.isAir() || cur.is(Blocks.CANDLE)))
				b.set(w[0], 2, w[1], SettlementContent.millShutter.defaultBlockState().setValue(TrapDoorBlock.FACING, out).setValue(TrapDoorBlock.OPEN, true));
			else if (!closed && (cur.is(Blocks.SPRUCE_TRAPDOOR) || cur.is(SettlementContent.millShutter)))
				b.set(w[0], 2, w[1], Blocks.AIR.defaultBlockState());
		}
	}

	/**
	 * Лад у млині (нові й старі, V<2): дах без дір, віконниці, менше павутиння, лави під стіною, доріжка від дверей, полиця
	 * за шинквасом. Не на місцях гостей (SPOTS) — там вони стоять.
	 */
	private static void furnish(Builder b) {
		BlockState stair = Blocks.SPRUCE_STAIRS.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		for (int i = 0; i <= 4; i++)
			for (int x = -1; x <= W + 1; x++) {
				if (b.get(x, 5 + i, -1 + i).isAir())
					b.set(x, 5 + i, -1 + i, Builder.stairs(stair, Direction.SOUTH, false));
				if (b.get(x, 5 + i, D + 1 - i).isAir())
					b.set(x, 5 + i, D + 1 - i, Builder.stairs(stair, Direction.NORTH, false));
			}
		for (int[] c : OLD_WEBS)
			if (b.get(c[0], c[1], c[2]).is(Blocks.COBWEB))
				b.set(c[0], c[1], c[2], air);
		for (int[] c : WEBS)
			if (b.get(c[0], c[1], c[2]).isAir())
				b.set(c[0], c[1], c[2], Blocks.COBWEB.defaultBlockState());
		shutters(b, true);
		// лава під західною стіною
		for (int z = 2; z <= 3; z++)
			if (b.get(1, 1, z).isAir())
				b.set(1, 1, z, Builder.stairs(stair, Direction.WEST, false));
		// доріжка від дверей до середини
		for (int z = 1; z <= 4; z++)
			if (b.get(5, 1, z).isAir())
				b.set(5, 1, z, Blocks.BROWN_CARPET.defaultBlockState());
		// полиця за шинквасом: горщик із папороттю, свічки, мішечок (борошно)
		for (int z = 3; z <= 5; z++)
			if (b.get(9, 3, z).isAir())
				b.set(9, 3, z, Builder.slab(Blocks.SPRUCE_SLAB.defaultBlockState(), true));
		if (b.get(9, 4, 3).isAir())
			b.set(9, 4, 3, Blocks.POTTED_FERN.defaultBlockState());
		if (b.get(9, 4, 4).isAir())
			b.set(9, 4, 4, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2));
		if (b.get(9, 4, 5).isAir())
			b.set(9, 4, 5, Blocks.WHITE_CARPET.defaultBlockState());
		// килимок під столом у кутку
		for (int[] c : new int[][] {{6, 3}, {7, 3}, {8, 6}})
			if (b.get(c[0], 1, c[1]).isAir())
				b.set(c[0], 1, c[1], Blocks.RED_CARPET.defaultBlockState());
	}

	/** Число замка млинових дверей — від місця, тож ключ відмикає лише цей млин. */
	static long lockId(CompoundTag m) {
		long v = origin(m).asLong() * 0x9E3779B97F4A7C15L ^ 0x4D494C4CL;
		return v == 0 ? 1 : v;
	}

	/** Світові координати → локальні млина. */
	private static int[] toLocal(CompoundTag m, BlockPos p) {
		BlockPos o = origin(m);
		int dx = p.getX() - o.getX(), dy = p.getY() - o.getY(), dz = p.getZ() - o.getZ();
		return switch (facing(m)) {
			case EAST -> new int[] {dz, dy, -dx};
			case SOUTH -> new int[] {-dx, dy, -dz};
			case WEST -> new int[] {-dz, dy, dx};
			default -> new int[] {dx, dy, dz};
		};
	}

	private static boolean inside(CompoundTag m, net.minecraft.world.entity.Entity p) {
		int[] q = toLocal(m, p.blockPosition());
		return q[0] >= 1 && q[0] <= W - 1 && q[2] >= 1 && q[2] <= D - 1 && q[1] >= 0 && q[1] <= 5;
	}

	@Nullable
	private static CompoundTag millAt(net.minecraft.world.level.Level level) {
		if (!(level instanceof ServerLevel l) || l.dimension() != net.minecraft.world.level.Level.OVERWORLD)
			return null;
		SettlementData data = SettlementData.get(l);
		if (!data.global.contains("Mill", Tag.TAG_COMPOUND))
			return null;
		CompoundTag m = data.global.getCompound("Mill");
		return built(m) ? m : null;
	}

	/** Блок належить млинові (стіни, дах, колесо, підмурок, усе всередині) — не ламається й не вибухає. */
	static boolean guarded(net.minecraft.world.level.Level level, BlockPos pos) {
		CompoundTag m = millAt(level);
		if (m == null)
			return false;
		BlockPos o = origin(m);
		if (Math.abs(pos.getX() - o.getX()) > 20 || Math.abs(pos.getZ() - o.getZ()) > 20 || pos.getY() < o.getY() - 7 || pos.getY() > o.getY() + 13)
			return false;
		int[] q = toLocal(m, pos);
		if (q[1] < 0 && q[1] >= -6 && q[0] >= 0 && q[0] <= W && q[2] >= 0 && q[2] <= D)
			return true;
		return part(q[0], q[1], q[2]);
	}

	/**
	 * Двері млина на замку: удень і поки корчма не відчинилась — лише з ключем (його дає корчмар тому, хто допоміг гостям).
	 * Зсередини — засувка: вийти можна завжди.
	 */
	static boolean doorLocked(net.minecraft.world.level.Level level, BlockPos pos, Player p) {
		CompoundTag m = millAt(level);
		if (m == null)
			return false;
		int[] q = toLocal(m, pos);
		if (q[0] != 5 || q[2] != 0 || q[1] < 1 || q[1] > 2)
			return false;
		if (m.getInt("S") == 2 && (m.getInt("B") & (1 << B_DOOR)) != 0)
			return false;
		if (p.getAbilities().instabuild || inside(m, p))
			return false;
		return !LockDoors.hasKey(p, lockId(m));
	}

	// ================================================================== гомін над головами

	private static final String[][] CHATTER = {{"(туп-туп!)", "(чоботи притупують у такт)"}, {"А в мене на городі горобці — во!", "Солома в рукаві свербить...", "Кар! — то не я, то ворона."},
			{"Кар!", "Кар-р-р!"}, {"Кумо, а місяць нині який гарний!", "Хто мені в чарку жабу вкинув?", "Ох, і погуляємо до півнів!", "Мітлу хто бачив?"}, {"Ві-і-іх!"},
			{"Шість! Знов шість! Шахруєш!", "Я одним оком більше бачу, ніж ти двома.", "Ще кісточку!"}, {"Хрю! Моя черга кидати!", "Ну хто ж так грає..."},
			{"Налий іще, корчмарю!", "Хрю-у... добре пиво.", "За тих, хто під мостом!"}, {"А той мірошник ще живий?", "Я вчора три вітряки перекрутив!", "Тихо, люди близько..."},
			{"Гоп, гоп, гопака!", "Хто зі мною в танець?"}, {"Хто ще не пив — підходь!", "Чарки на стіл, гості дорогі!", "Тихо там, бо до ранку всіх виставлю!"},
			{"Ге-ге-ге!", "Дулю тобі, а не пиріжок!", "Хто рогами ворухне — тому й вареник."}, {"Ой, а в мене борг не сплачений...", "Рожевий — то не колір, то вдача!", "Пан той ще поплатиться!"},
			{"Під котрим кулька? Під котрим?", "Ставки, ставки, гості дорогі!"}};

	/** Репліка над головою гостя (бачать ті, хто поруч), на len тіків. */
	private static void say(MillGuestEntity g, String line, long now, int len) {
		g.setCustomName(Component.literal("§7" + line));
		g.setCustomNameVisible(true);
		g.getPersistentData().putLong("ChatEnd", now + len);
	}

	/** Кожні кілька секунд, поки в корчмі живий гість, хтось за столом щось каже; частування минає — знову за своє. */
	private static void chatter(ServerLevel l, CompoundTag m, long e) {
		long now = l.getGameTime();
		List<MillGuestEntity> gs = guests(l, m);
		for (MillGuestEntity g : gs) {
			var pd = g.getPersistentData();
			if (pd.contains("ChatEnd") && pd.getLong("ChatEnd") <= now) {
				pd.remove("ChatEnd");
				g.setCustomName(null);
				g.setCustomNameVisible(false);
			}
			if (pd.contains("ToastEnd") && pd.getLong("ToastEnd") <= now) {
				g.setAct(pd.getInt("ToastAct"));
				pd.remove("ToastEnd");
			}
		}
		if (e < 300 || l.random.nextInt(4) != 0)
			return;
		boolean someone = false;
		for (ServerPlayer sp : l.players())
			someone |= inside(m, sp);
		if (!someone)
			return;
		List<MillGuestEntity> free = new ArrayList<>();
		for (MillGuestEntity g : gs)
			if (g.spot >= 0 && g.arrived() && !g.getPersistentData().contains("ChatEnd"))
				free.add(g);
		if (free.isEmpty())
			return;
		MillGuestEntity g = free.get(l.random.nextInt(free.size()));
		String[] ls = CHATTER[Math.floorMod(g.kind(), CHATTER.length)];
		say(g, ls[l.random.nextInt(ls.length)], now, 60 + l.random.nextInt(30));
	}

	// ================================================================== корчмар: розмова, частування, поміч гостям

	private static final String HOST_NAME = "Корчмар «Млина»";

	/** Кому сьогодні зле: хто, чого просить, що треба, скільки, як дякує. */
	private record Need(int kind, String ask, Predicate<ItemStack> item, int count, String what, String thanks) {
	}

	private static final Need[] NEEDS = {
			new Need(SCARECROW, "Он Опудало зажурилося: дощами капелюх розлізся, і ворона в соломі мерзне. Три клубки вовни — і буде їй гніздечко на зиму.",
					st -> st.is(net.minecraft.tags.ItemTags.WOOL), 3, "3 вовни", "Опудало обережно запихає вовну під капелюх — і ворона вперше за вечір замовкає, вдоволена."),
			new Need(CYCLOPS, "Одноокий бідкається: спіткнувся на греблі, і окуляр — шкельце, що він ним у карти дивиться, — розбився. Два шибки скла — і майстер з мене зробить новий.",
					st -> st.is(Items.GLASS_PANE), 2, "2 шибки", "Одноокий примружується крізь нове шкельце: «Ого! А в тебе, гостю, ґудзик на рукаві відірвався»."),
			new Need(WITCH, "Відьмам мітла облізла — летіли через ліс, віття обтріпали. Вісім снопиків пшениці на нове віничча — інакше додому пішки, а то сором.",
					st -> st.is(Items.WHEAT), 8, "8 пшениці", "Відьми в три руки в'яжуть нову мітлу й кличуть тебе «кумом». Це, кажуть, надовго."),
			new Need(BLACK, "Чорний із того кутка підкову з копита загубив — кульгає, а йому ще до світанку через три села. Два залізні злитки — коваль тут свій, перекує.",
					st -> st.is(Items.IRON_INGOT), 2, "2 залізні злитки", "Чорний притупує новою підковою так, що аж іскри — і вклоняється тобі по-панськи."),
			new Need(SHAGGY, "Кудлатий у реп'яхах з голови до хвоста — ні сісти, ні танцювати. Ножиці б йому...",
					st -> st.is(Items.SHEARS), 1, "ножиці", "Кудлатого обстригли, і він уперше за сто років бачить власні копита. Танцює, аж стіни дрижать."),};

	private static boolean listed(CompoundTag m, String key, UUID id) {
		for (Tag t : m.getList(key, Tag.TAG_INT_ARRAY))
			if (NbtUtils.loadUUID(t).equals(id))
				return true;
		return false;
	}

	private static void list(CompoundTag m, String key, UUID id) {
		if (listed(m, key, id))
			return;
		ListTag ls = m.getList(key, Tag.TAG_INT_ARRAY);
		ls.add(NbtUtils.createUUID(id));
		m.put(key, ls);
	}

	private static int count(ServerPlayer sp, Predicate<ItemStack> f) {
		int n = 0;
		for (ItemStack st : sp.getInventory().items)
			if (!st.isEmpty() && f.test(st))
				n += st.getCount();
		return n;
	}

	private static void take(ServerPlayer sp, Predicate<ItemStack> f, int n) {
		for (ItemStack st : sp.getInventory().items)
			if (n > 0 && !st.isEmpty() && f.test(st)) {
				int k = Math.min(n, st.getCount());
				st.shrink(k);
				n -= k;
			}
	}

	/** ПКМ по корчмареві в ніч гуляння. */
	static void hostTalk(ServerPlayer sp, MillGuestEntity host) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag m = st(data);
		if (!built(m) || m.getInt("S") != 2) {
			ForestStory.show(sp, host, HOST_NAME, "Зачинено, гостю. Приходь опівночі.", List.of(ForestStory.bye("Добре")));
			return;
		}
		boolean first = !listed(m, "Met", sp.getUUID());
		list(m, "Met", sp.getUUID());
		data.changed();
		if (quester(m, sp.getUUID()))
			Quests.reach(sp, Quest.MILL, 3);
		String text = first ? "Ого, живий гість! Заходь, не стій на порозі — тут не кусаються. Ну, хіба Дуля.|@Що це за корчма така?|Корчма як корчма. Людям — придорожня, з вивіскою й ціною за ніч. А це — наша. Нечисть теж утомлюється, гостю: хто віки під мостом сидить, хто в болоті, хто за домовика в чужій коморі відбуває. Треба ж десь і спочити — випити, погомоніти, нікого не лякаючи.|До світанку тут мир: ніхто нікого не чіпає. Такий у нас закон. А буває, приходить хтось, кому зле, — тоді й живий може стати в пригоді."
				: new String[] {"Знов ти! Сідай, де вільно.", "О, наш живий гість. Чарку?", "Тихо, тихо, тут свої. Чого бажаєш?"}[l.random.nextInt(3)];
		ForestStory.show(sp, host, HOST_NAME, text, hostOpts(sp, host, m));
	}

	private static List<Opt> hostOpts(ServerPlayer sp, MillGuestEntity host, CompoundTag m) {
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Хто ваші гості?", () -> ForestStory.show(sp, host, HOST_NAME,
				"Хто прийде, той і гість. Відьми — з-за лісу, на одній мітлі втрьох, бо так веселіше. Чорти — з млинів і гребель, де вода крутить колеса. Одноокий — той із-за болота, у кості грає, наче сам їх вигадав.|Опудало з городу — з вороною, бо куди ж вона без нього. А чоботи, що самі ходять, — то не чоботи. Подивишся ближче до ранку — сам побачиш.",
				more(sp, host, m))));
		o.add(new Opt("Пригостити всіх (3 смарагди)", () -> treat(sp, host)));
		o.add(new Opt("Чи не треба комусь помогти?", () -> need(sp, host)));
		if (listed(m, "Helped", sp.getUUID()))
			o.add(new Opt("А що то за рожевий біс?", () -> ForestStory.show(sp, host, HOST_NAME,
					"То Круглий. Колись у пекельній канцелярії писарем сидів, та його виставили — за доброту, кажуть. Тепер сам по собі: то борги вибиває, то чоботами ходить. Як заговорить до тебе — вислухай, але нічого не підписуй.",
					more(sp, host, m))));
		o.add(ForestStory.bye("Піду посиджу"));
		return o;
	}

	private static List<Opt> more(ServerPlayer sp, MillGuestEntity host, CompoundTag m) {
		return List.of(new Opt("Ще дещо...", () -> ForestStory.show(sp, host, HOST_NAME, "Питай, питай.", hostOpts(sp, host, m))), ForestStory.bye("Дякую"));
	}

	/** Пити з усіма: усі гості за столами піднімають чарки, а живому — тепло й трохи хитає. */
	private static void treat(ServerPlayer sp, MillGuestEntity host) {
		ServerLevel l = sp.serverLevel();
		CompoundTag m = st(SettlementData.get(l));
		if (!sp.getAbilities().instabuild) {
			if (count(sp, st -> st.is(Items.EMERALD)) < 3) {
				ForestStory.show(sp, host, HOST_NAME, "Три смарагди, гостю. У нас хоч і нечисть, а в борг не наливаємо — бо потім не знайдеш, з кого питати.", List.of(ForestStory.bye("Зрозумів")));
				return;
			}
			take(sp, st -> st.is(Items.EMERALD), 3);
		}
		long now = l.getGameTime();
		int n = 0;
		for (MillGuestEntity g : guests(l, m)) {
			if (g.spot < 0 || !g.arrived() || g.kind() == CROW || g.kind() == SHULER)
				continue;
			var pd = g.getPersistentData();
			if (!pd.contains("ToastEnd"))
				pd.putInt("ToastAct", g.act());
			pd.putLong("ToastEnd", now + 100);
			g.setAct(DRINK);
			n++;
		}
		say(host, "За тих, хто в дорозі!", now, 80);
		l.playSound(null, host.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 1F, 0.8F);
		l.playSound(null, host.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 0.8F, 1.1F);
		sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
		sp.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, false, false));
		sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 0));
		ForestStory.show(sp, host, HOST_NAME, (n > 1 ? "Гей, гості! Живий частує!|" : "") + "За тих, хто в дорозі, — і за тих, хто їх у дорозі стрічає!|@(Пиво гірке, як полин, і тепле, як піч. Голова йде обертом.)",
				List.of(ForestStory.bye("Будьмо!")));
	}

	/** Гість у біді: кожної ночі — хтось інший; допомога — кінець квесту й ключ від млина. */
	private static void need(ServerPlayer sp, MillGuestEntity host) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag m = st(data);
		if (m.getBoolean("NeedDone")) {
			ForestStory.show(sp, host, HOST_NAME, "Сьогодні всі вдоволені — твоїми ж руками. Сідай, відпочинь.", List.of(ForestStory.bye("Сяду")));
			return;
		}
		Need nd = NEEDS[Math.floorMod(m.getInt("Need"), NEEDS.length)];
		boolean has = sp.getAbilities().instabuild || count(sp, nd.item()) >= nd.count();
		List<Opt> o = new ArrayList<>();
		if (has)
			o.add(new Opt("Ось, маю (" + nd.what() + ")", () -> help(sp, host, nd)));
		o.add(ForestStory.bye(has ? "Іншим разом" : "Пошукаю"));
		ForestStory.show(sp, host, HOST_NAME, nd.ask() + (has ? "" : "|Як матимеш — приходь іще цієї ночі. Наступної вже інший заплаче."), o);
	}

	private static void help(ServerPlayer sp, MillGuestEntity host, Need nd) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag m = st(data);
		if (m.getBoolean("NeedDone") || m.getInt("S") != 2)
			return;
		if (!sp.getAbilities().instabuild) {
			if (count(sp, nd.item()) < nd.count())
				return;
			take(sp, nd.item(), nd.count());
		}
		m.putBoolean("NeedDone", true);
		boolean firstHelp = !listed(m, "Helped", sp.getUUID());
		list(m, "Helped", sp.getUUID());
		data.changed();
		long now = l.getGameTime();
		for (MillGuestEntity g : guests(l, m))
			if (g.kind() == nd.kind() && g.arrived()) {
				say(g, "Дякую, живий!", now, 80);
				l.sendParticles(ParticleTypes.HAPPY_VILLAGER, g.getX(), g.getY() + g.getBbHeight(), g.getZ(), 10, 0.3, 0.3, 0.3, 0.01);
			}
		l.playSound(null, host.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.6F, 0.8F);
		String text = nd.thanks();
		if (firstHelp) {
			text += "|Отакої. Живий — а поміг нечисті, ще й без торгу. Відтепер ти тут свій.|Тримай ключ. Він відмикає млин і вдень: зайдеш, посидиш у тиші, коли на душі негаразд. Тільки вночі, як гуляємо, не дивуйся гостям.";
			ItemStack key = LockDoors.key(lockId(m), "Ключ від корчми «Млин»");
			if (!sp.getInventory().add(key))
				sp.drop(key, false);
			Quests.complete(sp, Quest.MILL);
		}
		ForestStory.show(sp, host, HOST_NAME, text, List.of(ForestStory.bye("Дякую")));
	}

	// ================================================================== рожевий біс: борг пана (задум на потім)

	/**
	 * Круглий рожевий біс (той, що з чобіт) розповідає про борг пана й пекельний «недофіс». Поки — тільки розмова й
	 * позначка в гравця (MillDebt); саме завдання — з'ясування в недофісі й стягнення боргу — ще попереду.
	 */
	static void debtTalk(ServerPlayer sp, MillGuestEntity bis) {
		var pd = sp.getPersistentData();
		if (pd.getInt("MillDebt") > 0) {
			ForestStory.show(sp, bis, "Рожевий біс", "А, мій помічник! Ще не час, ще не час. Недофіс — він як ґуля: поки не назріє, не чіпай. Покличу.",
					List.of(ForestStory.bye("Чекатиму")));
			return;
		}
		String text = "Пс-с, живий! Ходи-но сюди. Ти, бачу, не з полохливих.|Є один пан — на землі, з маєтком і ставком. А папери його — в нас. Позичив він колись у нашої канцелярії: щастя на десять літ, повні засіки, гарну пані. Підписав як годиться.|А тепер платити не хоче! Ворота покропив, підкову над дверима прибив, — нашому братові й не підступитися.|Мені б помічника з людей. Тільки про таке тут не говорять: то справа недофісу.|@Недофісу?|Ну, контора наша, пекельна. Не офіс, а так — недофіс: печатки, каламарі, черга до скону. Як прийде час — покличу, там усе й розтлумачать.";
		ForestStory.show(sp, bis, "Рожевий біс", text, List.of(new Opt("Цікаво. Клич, як буде час", () -> {
			pd.putInt("MillDebt", 1);
			sp.sendSystemMessage(Component.literal("§d(Рожевий біс щось вписав у свою книжечку — здається, твоє ім'я.)"));
		}), new Opt("Я з чортами справ не маю", () -> ForestStory.show(sp, bis, "Рожевий біс", "Ге! Усі так кажуть — до першого боргу.", List.of(ForestStory.bye("..."))))));
	}

}
