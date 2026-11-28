package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RotationSegment;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Предки: старі родинні хрести при церкві — не безіменні. Кожен належить котрійсь хаті села (прізвище — з тієї родини),
 * на табличці — ім'я. Рідні ходять до своїх: прибирають, моляться, розповідають новини.
 */
final class Ancestors {
	private Ancestors() {
	}

	record Anc(BlockPos pos, int home, String name, boolean female) {
	}

	static List<Anc> list(Settlement s) {
		List<Anc> out = new ArrayList<>();
		for (Tag t : s.extra.getList("Anc", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			out.add(new Anc(BlockPos.of(c.getLong("P")), c.getInt("H"), c.getString("N"), c.getBoolean("F")));
		}
		return out;
	}

	@Nullable
	static Anc get(Settlement s, int i) {
		List<Anc> l = list(s);
		return i >= 0 && i < l.size() ? l.get(i) : null;
	}

	/** Раз на село: підписати старі хрести при церкві, коли цвинтар завантажений. */
	static void ensure(ServerLevel l, Settlement s, SettlementData data) {
		if (s.extra.getBoolean("AncDone") || s.culture.shrine == Culture.Shrine.MOSQUE)
			return;
		int si = s.find(BuildingType.SHRINE);
		if (si < 0) {
			s.extra.putBoolean("AncDone", true);
			return;
		}
		Building b = s.buildings.get(si);
		if (!l.isPositionEntityTicking(b.door()) || !l.isLoaded(b.local(b.pw() / 2, 1, b.pd() - 2)))
			return;
		List<Integer> houses = new ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++)
			if (Village.isHouse(s.buildings.get(i).type()) && s.buildings.get(i).type() != BuildingType.PUSTKA)
				houses.add(i);
		ListTag out = new ListTag();
		RandomSource r = RandomSource.create(s.seed * 31 + 7);
		var box = b.box();
		int n = 0;
		for (int y = box.minY(); y <= Math.min(box.maxY(), box.minY() + 4); y++)
			for (int x = box.minX(); x <= box.maxX(); x++)
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					BlockPos q = new BlockPos(x, y, z);
					if (l.getBlockState(q).getBlock() != DecorBlocks.KHREST || houses.isEmpty() || taken(s, q))
						continue;
					int home = houses.get(n % houses.size());
					boolean female = r.nextInt(5) < 2;
					String fam = surname(s, home, r);
					String full = PeopleNames.full(s.culture, PeopleNames.first(s.culture, female, r), fam, female);
					BlockPos plate = plate(l, q);
					if (plate != null)
						sign(l, plate, toward(q, b.door()), full, female, 40 + r.nextInt(60));
					CompoundTag c = new CompoundTag();
					c.putLong("P", q.asLong());
					c.putInt("H", home);
					c.putString("N", full);
					c.putBoolean("F", female);
					out.add(c);
					n++;
				}
		s.extra.put("Anc", out);
		s.extra.putBoolean("AncDone", true);
		data.changed();
	}

	static boolean taken(Settlement s, BlockPos q) {
		for (Resident x : s.residents)
			if (q.equals(x.grave))
				return true;
		return false;
	}

	static String surname(Settlement s, int home, RandomSource r) {
		for (Resident x : s.residents)
			if (x.home == home && !x.female && x.name.contains(" "))
				return x.name.substring(x.name.indexOf(' ') + 1);
		for (Resident x : s.residents)
			if (x.home == home && x.name.contains(" "))
				return x.name.substring(x.name.indexOf(' ') + 1);
		return PeopleNames.family(s.culture, r);
	}

	/** Куди поставити табличку: збоку від хреста (не на могилу й не на стежку). */
	@Nullable
	static BlockPos plate(ServerLevel l, BlockPos cross) {
		for (Direction d : new Direction[] {Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH}) {
			BlockPos q = cross.relative(d);
			if (l.getBlockState(q).isAir() && l.getBlockState(q.below()).isSolid())
				return q;
		}
		return null;
	}

	static Direction toward(BlockPos from, BlockPos to) {
		return Direction.getNearest(to.getX() - from.getX(), 0, to.getZ() - from.getZ());
	}

	static void sign(ServerLevel l, BlockPos at, Direction face, String name, boolean female, int yearsAgo) {
		BlockState st = Blocks.SPRUCE_SIGN.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, RotationSegment.convertToSegment(face));
		l.setBlockAndUpdate(at, st);
		if (l.getBlockEntity(at) instanceof SignBlockEntity se) {
			String[] parts = name.split(" ", 2);
			SignText t = se.getFrontText().setMessage(0, Component.literal("† Вічна пам'ять")).setMessage(1, Component.literal(parts[0]))
					.setMessage(2, Component.literal(parts.length > 1 ? parts[1] : "")).setMessage(3, Component.literal("спочи" + (female ? "ла" : "в") + " " + yearsAgo + " літ тому"));
			se.setText(t, true);
			se.setWaxed(true);
			se.setChanged();
			l.sendBlockUpdated(at, st, st, 3);
		}
	}
}
