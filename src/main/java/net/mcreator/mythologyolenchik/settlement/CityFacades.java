package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.DyeColor;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import static net.minecraft.core.Direction.*;

/**
 * Фасад за достатком — те, чого не дає сама будова дому (CityHouses.materials/ornaments):
 * <ul>
 * <li>заможні (tier 2) — родовий герб: геральдичне полотнище на простінку бельетажу біля головної осі;</li>
 * <li>цехові крамниці середнього достатку на головних вулицях — цеховий прапор там само;</li>
 * <li>гербові кольори й фігури — від місця дому, у сусідів різні.</li>
 * </ul>
 * Рамка — дім (z = 0 — фасад, z = -1 — перед ним).
 */
final class CityFacades {
	private CityFacades() {
	}

	private static final Block[] BANNERS = {Blocks.RED_WALL_BANNER, Blocks.BLUE_WALL_BANNER, Blocks.YELLOW_WALL_BANNER, Blocks.GREEN_WALL_BANNER, Blocks.BLACK_WALL_BANNER,
			Blocks.WHITE_WALL_BANNER, Blocks.PURPLE_WALL_BANNER};
	private static final Block[] STANDING = {Blocks.RED_BANNER, Blocks.BLUE_BANNER, Blocks.YELLOW_BANNER, Blocks.GREEN_BANNER, Blocks.BLACK_BANNER, Blocks.WHITE_BANNER,
			Blocks.PURPLE_BANNER};
	private static final DyeColor[] BASE = {DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.GREEN, DyeColor.BLACK, DyeColor.WHITE, DyeColor.PURPLE};
	/** Геральдичні фігури: перев'язь, хрест, стовп, пояс, ромб, коло, шеврон, косий хрест, облямівка, квітка. */
	private static final String[] CHARGES = {"dls", "sc", "cs", "ms", "mr", "mc", "bt", "cr", "bo", "flo", "tts", "hh"};

	static void dress(Builder b, CityHouses.Geo g, int w, int[][] bays, int cb, BlockPos o) {
		boolean arms = g.tier() == 2;
		boolean guild = !arms && g.kind() > 0 && g.tier() >= 1 && g.cls() == 0;
		if (!(arms || guild) || g.fh() != 5 || g.floors() < 2)
			return;
		int y = g.fh() + 3; // верх полотнища — під сандриками бельетажу, низ — над поясом
		int[] cand = {bays[cb][0] - 1, bays[cb][0] + bays[cb][1], 1, w - 2};
		for (int x : cand) {
			if (x < 1 || x > w - 2 || win(bays, x))
				continue;
			if (!b.inChunk(x, y, -1) || !b.get(x, y, -1).isAir() || !b.get(x, y - 1, -1).isAir() || b.get(x, y, 0).isAir())
				continue;
			banner(b, x, y, -1, o, guild ? GUILD : ARMS, 301);
			return;
		}
	}

	private static boolean win(int[][] bays, int u) {
		for (int[] bay : bays)
			if (u >= bay[0] && u < bay[0] + bay[1])
				return true;
		return false;
	}

	static final int ARMS = 0, GUILD = 1, CITY = 2, FLAG = 3;

	/**
	 * Повісити полотнище на фасад (z = -1, перед стіною z = 0), якщо там вільно на два блоки й позаду — стіна.
	 * salt — щоб у сусідніх полотнищ одного дому були різні барви (цехи торгового дому); для міста (CITY, FLAG)
	 * барви беруться від самого міста — однакові на ратуші.
	 */
	static boolean hang(Builder b, int x, int y, BlockPos o, int kind, int salt) {
		if (!b.inChunk(x, y, -1) || !b.get(x, y, -1).isAir() || !b.get(x, y - 1, -1).isAir() || b.get(x, y, 0).isAir())
			return false;
		banner(b, x, y, -1, o, kind, salt);
		return true;
	}

	/** Полотнище на внутрішній стіні: стоїть у (x, y, z), дивиться в бік face (стіна — позаду). */
	static void hangIn(Builder b, int x, int y, int z, net.minecraft.core.Direction face, BlockPos o, int kind, int salt) {
		if (b.inChunk(x, y, z) && b.get(x, y, z).isAir())
			banner(b, x, y, z, o, kind, salt, BANNERS[0].defaultBlockState().setValue(WallBannerBlock.FACING, face));
	}

	/** Прапор на древку: дубове древко pole блоків заввишки, на ньому — полотнище, повернуте до вулиці (на північ). */
	static void flagpole(Builder b, int x, int y, int z, int pole, BlockPos o, int kind, int salt) {
		if (!b.inChunk(x, y, z))
			return;
		for (int i = 0; i < pole; i++)
			b.set(x, y + i, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
		// древко доходить до даху: під ним до першого твердого блока — теж огорожа (не висить у повітрі)
		for (int yy = y - 1; yy > y - 10 && b.inChunk(x, yy, z) && !b.get(x, yy, z).isSolidRender(b.level, b.world(x, yy, z)); yy--)
			b.set(x, yy, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
		banner(b, x, y + pole, z, o, kind, salt, Blocks.WHITE_BANNER.defaultBlockState().setValue(BannerBlock.ROTATION, 8));
	}

	/** Полотнище на стіні: колір і фігури — від місця (дому чи міста) і солі. */
	private static void banner(Builder b, int x, int y, int z, BlockPos o, int kind, int salt) {
		banner(b, x, y, z, o, kind, salt, BANNERS[0].defaultBlockState().setValue(WallBannerBlock.FACING, NORTH));
	}

	/** shape — форма полотнища (стінне з напрямком чи на древку з поворотом); колір поля — від місця. */
	private static void banner(Builder b, int x, int y, int z, BlockPos o, int kind, int salt, BlockState shape) {
		int h = CityHouses.hash(o, salt) & 0x7fffffff, base = h % BANNERS.length;
		b.set(x, y, z, shape.getBlock() instanceof WallBannerBlock ? BANNERS[base].defaultBlockState().setValue(WallBannerBlock.FACING, shape.getValue(WallBannerBlock.FACING))
				: STANDING[base].defaultBlockState().setValue(BannerBlock.ROTATION, shape.getValue(BannerBlock.ROTATION)));
		if (!(b.level.getBlockEntity(b.world(x, y, z)) instanceof BannerBlockEntity be))
			return;
		DyeColor c1 = BASE[(base + 1 + h / 7 % (BASE.length - 1)) % BASE.length];
		DyeColor c2 = c1 == DyeColor.YELLOW || c1 == DyeColor.WHITE ? DyeColor.RED : DyeColor.YELLOW;
		if (BASE[base] == c2)
			c2 = DyeColor.WHITE;
		ListTag pats = new ListTag();
		switch (kind) {
			case GUILD -> {
				pats.add(pattern("ss", c1)); // смуги
				pats.add(pattern("bo", c2));
				if (salt != 301)
					pats.add(pattern(h / 13 % 2 == 0 ? "mc" : "mr", c2)); // знак цеху посередині
			}
			case CITY -> {
				pats.add(pattern("bri", c1)); // мурований щит — місто в мурах
				pats.add(pattern("tts", c2)); // зубці
				pats.add(pattern("mc", c2));
				pats.add(pattern("cbo", c1));
			}
			case FLAG -> {
				pats.add(pattern("vh", c1)); // міські барви навпіл
				pats.add(pattern("bo", c2));
			}
			default -> {
				pats.add(pattern(CHARGES[h / 53 % CHARGES.length], c1));
				pats.add(pattern(h / 11 % 2 == 0 ? "mc" : "flo", c2));
				if (h / 29 % 3 == 0)
					pats.add(pattern("cbo", c1)); // хвиляста облямівка — найбагатшим
			}
		}
		CompoundTag t = be.saveWithoutMetadata();
		t.put("Patterns", pats);
		be.load(t);
	}

	private static CompoundTag pattern(String code, DyeColor c) {
		CompoundTag p = new CompoundTag();
		p.putString("Pattern", code);
		p.putInt("Color", c.getId());
		return p;
	}
}
