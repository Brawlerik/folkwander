package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.pottery.PotteryContent;
import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;

import static net.minecraft.core.Direction.*;

/**
 * Ремісничі подвір'я при хатах: де живе гончар — гончарний двір (круг, горн-піч, лава з глечиками, що сохнуть, яма з
 * глиною), де знахарка — грядки з травами, пучки під стріхою, казанок на вогні й сушарка. Ставиться, коли ремісник
 * уже живе в хаті, і лише тоді, коли поблизу нема нікого, хто б бачив, як воно з'являється.
 *
 * Права смуга ділянки між хатою й тином (x = pw-3..pw-2, z = hz..hz+d-1) і задній двір біля неї (z = by, by+1).
 */
public final class Workshops {
	private Workshops() {
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	/** Місце гончаря — біля круга. */
	static BlockPos potter(Building b) {
		return b.local(b.pw() - 3, 1, b.hz() + 1);
	}

	static BlockPos potterWheel(Building b) {
		return b.local(b.pw() - 2, 1, b.hz() + 1);
	}

	/** Місце знахарки — між грядками. */
	static BlockPos herbalist(Building b) {
		return b.local(b.pw() - 3, 1, b.hz() + b.d() - 1);
	}

	/** Місце тесляра — перед верстаком; кошикаря — біля в'язанок лози. */
	static BlockPos carpenter(Building b) {
		return b.local(b.pw() - 3, 1, b.hz() + 1);
	}

	static BlockPos basket(Building b) {
		return b.local(b.pw() - 3, 1, b.hz() + 2);
	}

	/** Чи двір уже облаштовано (позначка — піч гончаря, казанок знахарки, верстак тесляра, лоза кошикаря). */
	static boolean done(ServerLevel l, Building b, Profession p) {
		int by = b.hz() + b.d();
		if (p == Profession.CARPENTER)
			return l.getBlockState(b.local(b.pw() - 2, 1, b.hz() + 1)).is(Blocks.SPRUCE_SLAB);
		if (p == Profession.BASKETMAKER)
			return l.getBlockState(b.local(b.pw() - 2, 1, b.hz() + 3)).is(Blocks.BAMBOO_BLOCK);
		if (p == Profession.POTTER)
			return l.getBlockState(b.local(b.pw() - 3, 1, by)).is(Blocks.FURNACE);
		return l.getBlockState(b.local(b.pw() - 2, 2, by + 1)).is(Blocks.CAULDRON) || l.getBlockState(b.local(b.pw() - 2, 2, by + 1)).is(Blocks.WATER_CAULDRON);
	}

	/** Раз на кілька секунд: облаштувати двори ремісників, які ще не мають свого. */
	static void tick(ServerLevel l, Settlement s) {
		for (Resident r : s.residents) {
			if (r.dead || r.profession != Profession.POTTER && r.profession != Profession.HERBALIST && r.profession != Profession.CARPENTER && r.profession != Profession.BASKETMAKER)
				continue;
			Building b = s.building(r.home);
			if (b == null || !Village.isHouse(b.type()) || b.type() == BuildingType.PUSTKA || b.pw() < 9 || b.d() < 5)
				continue;
			BlockPos at = b.local(b.pw() - 2, 1, b.hz() + b.d());
			if (!l.isLoaded(at) || !l.isLoaded(b.local(b.pw() - 2, 1, b.hz())))
				continue;
			boolean seen = false;
			for (ServerPlayer sp : l.players())
				if (sp.blockPosition().closerThan(at, 28)) {
					seen = true;
					break;
				}
			if (seen)
				continue;
			Builder bd = new Builder(l, BoundingBox.infinite(), b.origin(), b.facing());
			if (done(l, b, r.profession)) {
				if (r.profession == Profession.POTTER) {
					BlockPos wheel = potterWheel(b);
					if (l.isLoaded(wheel) && l.getBlockState(wheel).is(Blocks.SPRUCE_FENCE)
							&& l.getBlockState(wheel.above()).is(Blocks.SPRUCE_TRAPDOOR)) {
						bd.set(b.pw() - 2, 2, b.hz() + 1, s(Blocks.AIR));
						bd.set(b.pw() - 2, 1, b.hz() + 1, Builder.facing(s(PotteryContent.WHEEL), WEST));
					}
				}
				continue;
			}
			switch (r.profession) {
				case POTTER -> pottery(bd, s.culture, b);
				case CARPENTER -> carpentry(bd, s.culture, b);
				case BASKETMAKER -> wicker(bd, s.culture, b);
				default -> herbs(bd, s.culture, b);
			}
			return; // по одному за раз
		}
	}

	private static void clear(Builder bd, int x0, int z0, int x1, int z1, int y1) {
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++)
				for (int y = 1; y <= y1; y++)
					bd.set(x, y, z, Blocks.AIR.defaultBlockState());
	}

	private static void pottery(Builder bd, Culture c, Building b) {
		int pw = b.pw(), hz = b.hz(), d = b.d(), by = hz + d, xa = pw - 3, xb = pw - 2;
		clear(bd, xa, by, xb, by + 1, 5);
		bd.set(xb, 1, hz, Blocks.AIR.defaultBlockState());
		// горн: глиняна піч під склепінням, черінь до двору, дим із продуху
		BlockState mud = s(Blocks.MUD_BRICKS);
		for (int x = xa; x <= xb; x++)
			for (int z = by; z <= by + 1; z++) {
				bd.set(x, 1, z, mud);
				bd.set(x, 2, z, mud);
				bd.set(x, 3, z, Builder.slab(s(Blocks.MUD_BRICK_SLAB), false));
			}
		bd.set(xa, 1, by, Builder.facing(s(Blocks.FURNACE), NORTH));
		bd.set(xb, 3, by + 1, s(Blocks.CAMPFIRE).setValue(BlockStateProperties.SIGNAL_FIRE, false).setValue(BlockStateProperties.LIT, true));
		// дрова біля горна
		bd.set(xa - 1, 1, by + 1, Builder.axis(s(Blocks.OAK_LOG), Direction.Axis.Z));
		// гончарний круг: стовпчик і диск, поруч стільчик
		bd.set(xb, 1, hz + 1, Builder.facing(s(PotteryContent.WHEEL), WEST));
		bd.set(xb, 1, hz, Builder.facing(VesselBlock.of(PotteryForm.MAKITRA), WEST));
		// лава з глечиками, що сохнуть на сонці
		for (int z = hz + 3; z <= hz + d - 2; z++) {
			bd.set(xb, 1, z, Builder.slab(s(Blocks.SPRUCE_SLAB), true));
			PotteryForm form = switch (Math.floorMod(z, 3)) {
				case 0 -> PotteryForm.JUG;
				case 1 -> PotteryForm.POT;
				default -> PotteryForm.MAKITRA;
			};
			bd.set(xb, 2, z, s(PotteryContent.VESSEL).setValue(VesselBlock.FORM, form.ordinal()));
		}
		// яма з глиною й діжка з водою
		bd.set(xa, 0, hz + d - 1, s(Blocks.CLAY));
		bd.set(xb, 0, hz + d - 1, s(Blocks.CLAY));
		bd.set(xb, 1, hz + d - 1, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
	}

	/** Тесля: верстак (дошка на козлах) під стіною, стос дощок і колод, колода-пеньок із сокирою, стружка на землі. */
	private static void carpentry(Builder bd, Culture c, Building b) {
		int pw = b.pw(), hz = b.hz(), d = b.d(), xa = pw - 3, xb = pw - 2;
		clear(bd, xa, hz, xb, hz + d - 1, 2);
		bd.set(xb, 1, hz + 1, Builder.slab(s(Blocks.SPRUCE_SLAB), true));
		bd.set(xb, 1, hz + 2, Builder.slab(s(Blocks.SPRUCE_SLAB), true));
		bd.set(xb, 2, hz + 2, Builder.facing(s(Blocks.SPRUCE_TRAPDOOR), WEST).setValue(BlockStateProperties.HALF, net.minecraft.world.level.block.state.properties.Half.BOTTOM));
		// стос дощок і колод
		if (d >= 5) {
			bd.set(xb, 1, hz + d - 2, Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.Z));
			bd.set(xb, 2, hz + d - 2, Builder.slab(s(Blocks.OAK_SLAB), false));
			bd.set(xb, 1, hz + d - 1, Builder.axis(s(Blocks.OAK_LOG), Direction.Axis.Z));
		}
		// пеньок для рубки
		bd.set(xa, 1, hz + d - 1, Builder.axis(s(Blocks.OAK_LOG), Direction.Axis.Y));
		// стружка
		bd.set(xa, 0, hz + 1, s(Blocks.COARSE_DIRT));
		bd.set(xa, 0, hz + 2, s(Blocks.COARSE_DIRT));
	}

	/** Кошикар: в'язанки лози під стіною, готові кошики (компостери-кошелі), сито, діжка, щоб мочити лозу. */
	private static void wicker(Builder bd, Culture c, Building b) {
		int pw = b.pw(), hz = b.hz(), d = b.d(), xa = pw - 3, xb = pw - 2;
		clear(bd, xa, hz, xb, hz + d - 1, 2);
		bd.set(xb, 1, hz + 3, Builder.axis(s(Blocks.BAMBOO_BLOCK), Direction.Axis.Z));
		bd.set(xb, 1, hz + 4, Builder.axis(s(Blocks.BAMBOO_BLOCK), Direction.Axis.Z));
		bd.set(xb, 2, hz + 3, Builder.axis(s(Blocks.BAMBOO_BLOCK), Direction.Axis.Z));
		bd.set(xb, 1, hz + 1, s(Blocks.COMPOSTER));
		bd.set(xb, 1, hz + 2, Builder.facing(s(DecorBlocks.KOROMYSLO), WEST));
		bd.set(xb, 1, hz, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
	}

	private static final Block[] HERBS = {Blocks.ALLIUM, Blocks.AZURE_BLUET, Blocks.LILY_OF_THE_VALLEY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.POPPY, Blocks.FERN,
			Blocks.BLUE_ORCHID};

	private static void herbs(Builder bd, Culture c, Building b) {
		int pw = b.pw(), hz = b.hz(), d = b.d(), h = b.h(), by = hz + d, xa = pw - 3, xb = pw - 2;
		clear(bd, xa, by, xb, by + 1, 5);
		// грядки з травами вздовж хати (стежка — посередині, де стоїть знахарка)
		for (int z = hz; z < hz + d; z++)
			for (int x = xa; x <= xb; x++) {
				if (x == xa && z == hz + d - 1)
					continue;
				bd.set(x, 0, z, s(Blocks.DIRT));
				bd.set(x, 1, z, s(HERBS[Math.floorMod(x * 3 + z * 5, HERBS.length)]));
			}
		// пучки трав під стріхою (з правого боку хати)
		int xr = b.hx() + b.w();
		for (int z = hz + 1; z < hz + d - 1; z += 2)
			if (bd.get(xr, h + 1, z).isSolid() || !bd.get(xr, h + 1, z).isAir())
				if (bd.get(xr, h, z).isAir())
					bd.set(xr, h, z, s(Blocks.HANGING_ROOTS));
		// на задньому дворі: казанок на вогні, сушарка з травами, кошик
		bd.set(xb, 1, by + 1, s(Blocks.CAMPFIRE).setValue(BlockStateProperties.SIGNAL_FIRE, false).setValue(BlockStateProperties.LIT, true));
		bd.set(xb, 2, by + 1, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 2));
		bd.set(xa, 1, by, Builder.facing(s(DecorBlocks.SUSHYLKA), NORTH));
		bd.set(xb, 1, by, s(Blocks.COMPOSTER));
		bd.set(xa, 1, by + 1, Builder.facing(s(DecorBlocks.STUPA_DEREVIANA), WEST));
	}
}
