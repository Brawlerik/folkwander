package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;

import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import java.util.Set;
import java.util.HashSet;

/**
 * Ятки на майдані: коли ятка відкрита, на прилавку лежить крам того, хто сьогодні за нею стоїть (гончар — глечики й
 * макітри, пасічник — мед і свічки, бондар — барильця, швець — постоли…), а на піддашші — вивіска-символ ремесла;
 * коли закрита — прилавок накрито рядном, вивіску знято.
 */
public final class Stalls {
	private Stalls() {
	}

	static final BlockState[] CLOTH = {s(Blocks.WHITE_CARPET), s(Blocks.RED_CARPET), s(Blocks.YELLOW_CARPET), s(Blocks.LIGHT_GRAY_CARPET)};

	/** The full-height counter and its cloth are furniture, including during the night visit. */
	static boolean blocksPassage(net.minecraft.world.level.BlockGetter level, BlockPos at, BlockState state) {
		if (!state.isAir() && !(state.getBlock() instanceof CarpetBlock))
			return false;
		BlockState below = level.getBlockState(at.below());
		return below.getBlock() instanceof SlabBlock && below.getValue(SlabBlock.TYPE) == SlabType.TOP
				&& (level.getBlockState(at.above(2)).is(net.minecraft.tags.BlockTags.WOOL) || awning(level.getBlockState(at.above(2))) || level.getBlockState(at.above(2)).getBlock() instanceof FairCanvasBlock);
	}

	static boolean awning(BlockState st) {
		for (Block a : net.mcreator.mythologyolenchik.decor.CityDecorBlocks.AWNINGS)
			if (st.is(a))
				return true;
		return false;
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	/** Крам на прилавку (ліворуч, посередині, праворуч; null — порожньо) і вивіска. */
	private static BlockState[] goods(Profession p) {
		return switch (p) {
			case POTTER -> new BlockState[] {VesselBlock.of(PotteryForm.JUG), VesselBlock.of(PotteryForm.MAKITRA), VesselBlock.of(PotteryForm.POT), VesselBlock.of(PotteryForm.CUP)};
			case WEAVER -> new BlockState[] {s(DecorBlocks.KYLYM), s(Blocks.WHITE_CARPET), s(DecorBlocks.PRYADKA)};
			case BEEKEEPER -> new BlockState[] {net.mcreator.mythologyolenchik.decor.Retired.jug(), s(Blocks.CANDLE).setValue(BlockStateProperties.CANDLES, 3), net.mcreator.mythologyolenchik.decor.Retired.jug(), s(DecorBlocks.VULYK)};
			case FISHER -> new BlockState[] {VesselBlock.of(PotteryForm.MAKITRA), s(DecorBlocks.BALIA), null, s(Blocks.BARREL)};
			case COOPER -> new BlockState[] {s(Blocks.BARREL).setValue(BlockStateProperties.FACING, Direction.UP), null, s(DecorBlocks.BALIA), s(Blocks.BARREL)};
			case SHOEMAKER -> new BlockState[] {s(HomeContent.oldLapot), null, s(HomeContent.oldLapot), s(HomeContent.oldLapot)};
			case HERBALIST -> new BlockState[] {s(Blocks.POTTED_FERN), s(Blocks.POTTED_ALLIUM), s(Blocks.POTTED_BLUE_ORCHID), s(Blocks.FLOWERING_AZALEA)};
			// чумак: сіль у макітрах і в барильці, на піддашші — в'язка тарані
			case CHUMAK -> new BlockState[] {VesselBlock.of(PotteryForm.MAKITRA), s(Blocks.BARREL).setValue(BlockStateProperties.FACING, Direction.UP), VesselBlock.of(PotteryForm.MAKITRA), net.mcreator.mythologyolenchik.decor.Retired.line(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.FISH, Direction.NORTH)};
			case MILLER -> new BlockState[] {VesselBlock.of(PotteryForm.MAKITRA), null, VesselBlock.of(PotteryForm.MAKITRA), s(Blocks.HAY_BLOCK)};
			case SHEPHERD -> new BlockState[] {s(Blocks.WHITE_CARPET), null, s(Blocks.LIGHT_GRAY_CARPET), s(Blocks.WHITE_WOOL)};
			default -> new BlockState[] {net.mcreator.mythologyolenchik.decor.Retired.pot(), s(Blocks.CAKE), VesselBlock.of(PotteryForm.MAKITRA), s(Blocks.HAY_BLOCK)};
		};
	}

	private static final Set<Block> OURS = new HashSet<>();

	private static boolean ours(BlockState st) {
		if (OURS.isEmpty()) {
			OURS.add(net.mcreator.mythologyolenchik.decor.RuralProps.laundry);
			for (Profession p : Profession.values())
				for (BlockState g : goods(p))
					if (g != null)
						OURS.add(g.getBlock());
			for (BlockState c : CLOTH)
				OURS.add(c.getBlock());
		}
		return st.isAir() || OURS.contains(st.getBlock()) || st.getBlock() instanceof CarpetBlock;
	}

	private static void put(ServerLevel l, BlockPos p, BlockState st) {
		BlockState now = l.getBlockState(p);
		if (now == st || !ours(now))
			return;
		l.setBlock(p, st, 3);
	}

	/** Раз на кілька секунд, коли гравець поблизу: крам і вивіски за тим, хто сьогодні торгує. */
	static void tick(ServerLevel l, Settlement s) {
		int h = Village.hour(l);
		for (int i = 0; i < 4; i++) {
			BlockPos[] sp = Village.stall(s, i);
			if (sp == null)
				return;
			int ix = (i & 1) == 0 ? 1 : -1, iz = (i & 2) == 0 ? 1 : -1;
			// прилавок — верхні півблоки перед продавцем (старі ятки без прилавка не чіпаємо)
			BlockPos counter = null;
			for (int dy : new int[] {0, -1, 1}) {
				BlockPos c = sp[0].offset(0, dy, -iz);
				if (!l.isLoaded(c))
					break;
				BlockState st = l.getBlockState(c);
				if (st.getBlock() instanceof SlabBlock && st.getValue(SlabBlock.TYPE) == SlabType.TOP) {
					counter = c;
					break;
				}
			}
			if (counter == null)
				continue;
			Direction toBuyer = iz > 0 ? Direction.NORTH : Direction.SOUTH;
			Resident v = Scenes.vendor(l, s, i);
			boolean open = v != null && Scenes.stallOpen(l, s, i, h);
			BlockPos sign = counter.offset(0, 4, -iz);
			// крам з'являється, коли продавець уже за яткою, — він сам його викладає, по одній речі
			SettlerEntity seller = open && l.getEntity(v.uuid) instanceof SettlerEntity se && se.activity() == SettlerEntity.SELL
					&& se.distanceToSqr(sp[0].getX() + 0.5, se.getY(), sp[0].getZ() + 0.5) < 2.5 ? se : null;
			Profession who = seller != null ? v.profession : null;
			if (!open) {
				// вільну ятку займає чумак: викладає сіль і тараню
				for (SettlerEntity ch : l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(sp[0]).inflate(1.6, 2, 1.6),
						x -> x.isWanderer() && x.profession() == Profession.CHUMAK && x.activity() == SettlerEntity.SELL)) {
					seller = ch;
					who = Profession.CHUMAK;
				}
			}
			if (seller != null) {
				BlockState[] g = goods(who);
				boolean laid = false;
				for (int k = -1; k <= 1 && !laid; k++) {
					BlockState st = g[k + 1];
					BlockState want = st == null ? Blocks.AIR.defaultBlockState() : Builder.facing(st, toBuyer);
					BlockPos at = counter.offset(k, 1, 0);
					if (l.getBlockState(at) != want && ours(l.getBlockState(at))) {
						put(l, at, want);
						seller.getLookControl().setLookAt(at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5);
						seller.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
						l.playSound(null, at, want.getSoundType().getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.1F);
						laid = true;
					}
				}
				if (!laid)
					put(l, sign, Builder.facing(g[3], toBuyer));
			} else if (open) {
				// ятка ще закрита рядном — продавець іде
			} else {
				for (int k = -1; k <= 1; k++)
					put(l, counter.offset(k, 1, 0), CLOTH[i]);
				put(l, sign, Blocks.AIR.defaultBlockState());
			}
		}
	}
}
