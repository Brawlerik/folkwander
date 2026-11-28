package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import javax.annotation.Nullable;

import net.mcreator.mythologyolenchik.decor.CityDecorBlocks;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.RuralProps;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static net.mcreator.mythologyolenchik.settlement.Farms.*;
import static net.mcreator.mythologyolenchik.settlement.RuralBuildings.state;

final class RuralOutskirts {
	private RuralOutskirts() {}

	private static final String PASTURE = "RuralPasture", SHORE = "RuralShore", POND_JOB = "RuralPondJob";
	private static final int HALF = 9, DEPTH = 24;

	record Site(BlockPos origin, Direction out) {
		BlockPos cell(int a, int b) {
			return origin.relative(out.getClockWise(), a).relative(out, b);
		}

		BlockPos above(ServerLevel l, int a, int b) {
			return ground(l, cell(a, b)).above();
		}

		Farm route() {
			Farm f = new Farm();
			f.o = origin;
			f.out = out;
			return f;
		}

		AABB bounds(int a, int from, int b) {
			BlockPos q = cell(-a, from), r = cell(a, b);
			return new AABB(Math.min(q.getX(), r.getX()), -64, Math.min(q.getZ(), r.getZ()),
					Math.max(q.getX(), r.getX()) + 1, 320, Math.max(q.getZ(), r.getZ()) + 1);
		}
	}

	static void tick(ServerLevel l, Settlement s, SettlementData data, int sec) {
		if (s.city() || s.inn())
			return;
		if (s.buildings.size() >= 5) {
			if (sec % 16 == 5 && !s.extra.contains(PASTURE))
				search(l, s, data, false);
			if (sec % 16 == 13 && !s.extra.contains(SHORE) && !s.extra.contains(POND_JOB))
				search(l, s, data, true);
		}
		if (s.extra.contains(POND_JOB))
			advancePond(l, s, data);
		if (sec % 3 == 1 && s.extra.contains(PASTURE))
			herd(l, s);
		if (sec % 5 == 4 && s.extra.contains(SHORE))
			stockBirds(l, s);
	}

	@Nullable
	static BlockPos pasture(Settlement s) {
		return s.extra.contains(PASTURE) ? BlockPos.of(s.extra.getLong(PASTURE)) : null;
	}

	static boolean occupies(Settlement s, AABB a) {
		for (String key : new String[] {PASTURE, SHORE}) {
			var box = s.extra.getIntArray(key + "Bounds");
			if (box.length == 4 && a.intersects(box[0], -64, box[1], box[2], 320, box[3]))
				return true;
		}
		return false;
	}

	private static void search(ServerLevel l, Settlement s, SettlementData data, boolean shore) {
		String key = shore ? SHORE : PASTURE;
		var f = farm(s);
		// The village field has first choice of ground. A pasture can still form in regions where crop fields are rare.
		if (!shore && f == null && s.culture.ukrainian && s.extra.getInt(key + "Search") < 4) {
			s.extra.putInt(key + "Search", s.extra.getInt(key + "Search") + 1);
			return;
		}
		int attempt = s.extra.getInt(key + "Search");
		s.extra.putInt(key + "Search", attempt + 1);
		RandomSource r = RandomSource.create(s.seed ^ (shore ? 0x5A23D1 : 0x85AC27) ^ attempt * 31L);
		boolean pond = shore && VillagePonds.eligible(l, s) && VillagePonds.selected(s.seed);
		var shapes = VillagePonds.Shape.values();
		int preferred = RandomSource.create(s.seed ^ 0x98BA62).nextInt(shapes.length);
		var shape = pond ? shapes[(preferred + attempt) % shapes.length] : null;
		for (int i = 0; i < 20; i++) {
			Direction out = Direction.from2DDataValue((attempt + i) & 3);
			int d = Math.max(24, s.radius - 32) + r.nextInt(62);
			int offset = pond ? 65 : 44;
			int a = r.nextInt(2 * offset + 1) - offset;
			Site site = new Site(s.center.relative(out, d).relative(out.getClockWise(), a), out);
			boolean bank = shore && !pond;
			if (bank && !(water(l, site.cell(0, 5)) && water(l, site.cell(-2, 5)) && water(l, site.cell(2, 5))))
				continue;
			int half = shore ? pond ? Math.max(5, shape.half + 1) : 5 : HALF;
			int length = shore ? pond ? shape.length + 5 : 5 : DEPTH;
			var bounds = site.bounds(half, 0, length);
			if (f != null && !f.none && f.area().inflate(2, 0, 2).intersects(bounds)
					|| occupies(s, bounds) || WaysideSites.occupies(data, bounds) || blocked(s, bounds))
				continue;
			if (pond && Roads.intersectsRoute(data, bounds))
				continue;
			if (!clearSite(l, site, half, bank ? 3 : length, pond ? 7 : shore ? 2 : 3, shape))
				continue;
			if (bank && (!water(l, site.cell(2, 5)) || !water(l, site.cell(-2, 5))))
				continue;
			boolean close = l.players().stream().anyMatch(player -> horizontal(site.origin, player.blockPosition()) < 22 * 22);
			if (close)
				continue;
			List<BlockPos> path = Farmyard.approach(l, s, site.route());
			if (path.isEmpty())
				continue;
			for (BlockPos g : path) {
				clearAbove(l, g);
				l.setBlock(g, Blocks.DIRT_PATH.defaultBlockState(), 3);
			}
			if (pond)
				queuePond(l, s, site, shape, r);
			else if (shore)
				buildWater(l, s, site, null, r);
			else
				buildPasture(l, s, site, r);
			s.extra.putIntArray(key + "Bounds", new int[]{(int) bounds.minX, (int) bounds.minZ, (int) bounds.maxX, (int) bounds.maxZ});
			data.changed();
			return;
		}
	}

	private static boolean blocked(Settlement s, AABB bounds) {
		for (Building b : s.buildings)
			if (bounds.intersects(b.box().minX() - 2, -64, b.box().minZ() - 2, b.box().maxX() + 3, 320, b.box().maxZ() + 3))
				return true;
		return false;
	}

	private static boolean clearSite(ServerLevel l, Site site, int half, int depth, int span, @Nullable VillagePonds.Shape shape) {
		AABB area = site.bounds(half, 0, depth);
		for (int x = (int) area.minX >> 4; x <= ((int) area.maxX - 1) >> 4; x++)
			for (int z = (int) area.minZ >> 4; z <= ((int) area.maxZ - 1) >> 4; z++)
				if (!l.getChunkSource().hasChunk(x, z))
					return false;
		int[][] y0 = new int[half * 2 + 1][depth + 1];
		int y = ground(l, site.origin).getY();
		for (int a = -half; a <= half; a++)
			for (int b = 0; b <= depth; b++) {
				boolean basin = shape != null && b >= 4 && shape.water(a, b - 4);
				boolean rim = shape != null && b >= 4 && VillagePonds.bank(shape, a, b - 4);
				if (shape != null && !basin && !rim && (b > 5 || Math.abs(a) > 5))
					continue;
				BlockPos column = site.cell(a, b);
				BlockPos g = basin || rim ? VillagePonds.ground(l, column) : ground(l, column);
				var surface = l.getBlockState(g);
				var above = l.getBlockState(g.above());
				if ((!surface.is(BlockTags.DIRT) && !surface.is(Blocks.SAND) && !surface.is(Blocks.GRAVEL))
						|| !l.getFluidState(g).isEmpty() || !above.getFluidState().isEmpty()
						|| !above.canBeReplaced() && !(basin && (above.is(BlockTags.LOGS) || above.is(BlockTags.LEAVES)))
						|| Math.abs(y - g.getY()) > (shape != null && b <= 3 ? 2 : span))
					return false;
				if ((shape == null || b <= 3) && (a > (shape == null ? -half : -5) && Math.abs(g.getY() - y0[a + half - 1][b]) > 1
						|| b > 0 && Math.abs(g.getY() - y0[a + half][b - 1]) > 1))
					return false;
				y0[a + half][b] = g.getY();
			}
		return true;
	}

	private static boolean water(ServerLevel l, BlockPos column) {
		return l.isLoaded(column) && l.getFluidState(ground(l, column)).is(FluidTags.WATER);
	}

	private static void buildPasture(ServerLevel l, Settlement s, Site site, RandomSource r) {
		var p = s.culture.palette();
		var barrier = s.culture == Culture.POLISSIA || s.culture == Culture.NADDNIPRO
				? state(SettlementContent.wattle) : state(DecorBlocks.POLE_FENCE);
		for (int b = 0; b <= DEPTH; b++)
			for (int a = -HALF; a <= HALF; a++) {
				BlockPos g = ground(l, site.cell(a, b));
				boolean edge = Math.abs(a) == HALF || b == 0 || b == DEPTH;
				if (edge && (b > 0 || Math.abs(a) > 1)) {
					clearAbove(l, g);
					put(l, g.above(), barrier);
					for (Direction d : Direction.Plane.HORIZONTAL) {
						BlockPos next = g.relative(d);
						if (l.isLoaded(next) && ground(l, next).getY() > g.getY()) {
							put(l, g.above(2), barrier);
							break;
						}
					}
				} else if (Math.abs(a) <= 1 && b <= 8 || a >= 1 && a <= 5 && b == 6) {
					clearAbove(l, g);
					l.setBlock(g, state((a + b) % 3 == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH), 3);
				} else if (r.nextInt(14) == 0) {
					put(l, g.above(), state(s.culture == Culture.HUTSUL ? Blocks.FERN : Blocks.OXEYE_DAISY));
				}
			}
		for (int a : new int[] {-1, 0, 1}) {
			BlockPos gate = site.above(l, a, 0);
			Farms.clearAbove(l, gate.below());
			put(l, gate, state(DecorBlocks.POLE_GATE).setValue(net.minecraft.world.level.block.FenceGateBlock.FACING, site.out)
					.setValue(net.minecraft.world.level.block.FenceGateBlock.OPEN, false));
		}
		BlockPos shed = site.above(l, 6, 9);
		BlockPos sack = site.above(l, 5, 11);
		for (int b = 7; b <= 12; b++)
			for (int a = 5; a <= 8; a++) {
				BlockPos floor = site.above(l, a, b);
				clearAbove(l, floor.below());
				if (a == 8 || a == 5 && (b == 7 || b == 12))
					for (int y = floor.getY(); y < shed.getY() + 3; y++)
						put(l, floor.atY(y), p.post);
				if (a != 8)
					l.setBlock(floor.below(), state(Blocks.PACKED_MUD), 3);
				put(l, floor.atY(shed.getY() + 3 + (a >= 7 ? 1 : 0)), Builder.slab(p.roofSlab, a == 6));
			}
		put(l, shed, state(Blocks.HAY_BLOCK));
		put(l, site.above(l, 5, 6), Builder.facing(state(DecorBlocks.KORYTO), site.out));
		put(l, site.above(l, 7, 6), state(Blocks.WATER_CAULDRON).setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
		put(l, sack, state(CityDecorBlocks.SACK));
		BlockPos middle = site.above(l, 0, 11);
		s.extra.putLong(PASTURE, middle.asLong());
		s.extra.putLong("RuralPastureGate", site.above(l, 0, 1).asLong());
		s.extra.putLong("RuralPastureEntry", site.cell(0, 0).asLong());
		s.extra.putInt("RuralPastureAxis", site.out.get2DDataValue());
		s.extra.putLong("RuralPastureWater", site.above(l, 5, 5).asLong());
		s.extra.putLong("RuralPastureRest", site.above(l, 3, 10).asLong());
		int barn = s.find(BuildingType.BARN);
		int home = barn;
		if (home < 0)
			for (int i = 1; i < s.buildings.size(); i++) {
				Building b = s.buildings.get(i);
				if (Village.isHouse(b.type()) && !b.reserved() && b.type() != BuildingType.PUSTKA) {
					home = i;
					break;
				}
			}
		BlockPos fold = barn >= 0 ? Village.inside(s.buildings.get(barn), s.culture)
				: home >= 0 ? Village.porch(s.buildings.get(home), s.culture).relative(s.buildings.get(home).facing().getClockWise(), 2) : middle;
		s.extra.putLong("RuralPastureHome", safe(l, fold).asLong());
		if (barn < 0 && home >= 0)
			s.extra.putInt("RuralHerdHouse", home + 1);
		stock(l, s);
	}

	private static void stock(ServerLevel l, Settlement s) {
		int home = s.extra.getInt("RuralHerdHouse") - 1;
		BlockPos fold = BlockPos.of(s.extra.getLong("RuralPastureHome"));
		if (home >= 0 && !s.extra.getBoolean("RuralHerdStocked") && l.isPositionEntityTicking(fold)) {
			RandomSource r = RandomSource.create(s.seed ^ 0x34D3);
			s.extra.putBoolean("RuralHerdStocked", true);
			SettlementData.get(l).changed();
			Atmosphere.spawn(l, s, SettlementContent.ox, fold, r, true, null, home);
			Atmosphere.spawn(l, s, EntityType.SHEEP, fold, r, true, null, home);
			Atmosphere.spawn(l, s, EntityType.SHEEP, fold, r, true, null, home);
			Atmosphere.spawn(l, s, s.culture == Culture.HUTSUL ? EntityType.GOAT : EntityType.COW, fold, r, true, null, home);
			if (s.residents.stream().noneMatch(resident -> resident.profession == Profession.SHEPHERD && !resident.dead))
				Growth.spawnResident(l, s, home, Profession.SHEPHERD, false, false, false, PeopleNames.full(s.culture,
						PeopleNames.first(s.culture, false, r), PeopleNames.family(s.culture, r), false), 0, r);
		}
	}

	static SettlerEntity.Plan plan(ServerLevel l, Settlement s, SettlerEntity worker, Building home, int hour) {
		if (s.city() || l.isRaining())
			return null;
		BlockPos field = pasture(s);
		if (worker.profession() == Profession.SHEPHERD && field != null) {
			if (hour >= 7 && hour <= 17) {
				BlockPos target = hour < 9 ? BlockPos.of(s.extra.getLong("RuralPastureGate")) :
						hour == 12 ? BlockPos.of(s.extra.getLong("RuralPastureWater")) : hour >= 17
								? BlockPos.of(s.extra.getLong("RuralPastureHome")) : field;
				return new SettlerEntity.Plan(target, hour == 10 ? SettlerEntity.SHEAR_FLOCK : SettlerEntity.IDLE, .82F,
						hour == 10 ? Items.SHEARS : Items.STICK, false, false);
			}
		}
		if (s.extra.contains(SHORE) && hour >= 9 && hour <= 11 && worker.female() && !worker.child()
				&& (worker.profession() == Profession.WEAVER || worker.profession() == Profession.FARMER)
				&& Math.floorMod(worker.homeIndex() + Village.day(l), 4) == 0) {
			BlockPos pos = BlockPos.of(s.extra.getLong(SHORE)).relative(Direction.from2DDataValue(s.extra.getInt("RuralShoreSide")), (worker.homeIndex() & 1) * 2);
			return new SettlerEntity.Plan(pos, SettlerEntity.WASH, .82F, Items.WHITE_WOOL, false, false);
		}
		if (s.extra.contains(SHORE) && worker.profession() == Profession.FISHER && hour >= 8 && hour <= 16)
			return new SettlerEntity.Plan(BlockPos.of(s.extra.getLong("RuralFish")), SettlerEntity.FISH, .82F, Items.FISHING_ROD, false, false);
		return null;
	}

	private static void herd(ServerLevel l, Settlement s) {
		BlockPos field = pasture(s), home = BlockPos.of(s.extra.getLong("RuralPastureHome"));
		if (field == null || !l.isLoaded(field) || !l.isLoaded(home))
			return;
		stock(l, s);
		int h = Village.hour(l);
		boolean out = h >= 7 && h < 17 && !l.isRaining();
		BlockPos gate = BlockPos.of(s.extra.getLong("RuralPastureGate"));
		BlockPos water = BlockPos.of(s.extra.getLong("RuralPastureWater"));
		BlockPos rest = BlockPos.of(s.extra.getLong("RuralPastureRest"));
		int id = s.id + 1;
		SettlerEntity leader = null;
		if (h == 7 || h == 8 || h == 17)
			for (var resident : s.residents)
				if (!resident.dead && resident.profession == Profession.SHEPHERD && l.getEntity(resident.uuid) instanceof SettlerEntity worker) {
					leader = worker;
					break;
				}
		var animals = l.getEntitiesOfClass(Animal.class, new AABB(s.center).inflate(s.radius + 84),
				animal -> animal.getPersistentData().getInt(Atmosphere.HERD) == id);
		updatePastureGate(l, s, animals.stream().anyMatch(a -> out != inPasture(s, a.blockPosition(), field)));
		for (Animal a : animals) {
			boolean inField = inPasture(s, a.blockPosition(), field);
			BlockPos goal = out ? h == 12 ? water : h >= 13 && h <= 14 ? rest : field : home;
			if (out && !inField && horizontal(a.blockPosition(), gate) > 5 * 5)
				goal = gate;
			if (!out && inField && horizontal(a.blockPosition(), gate) > 4 * 4)
				goal = gate;
			if (leader != null && (h == 17 || !inField) && leader.blockPosition().closerThan(goal, 26)
					&& a.distanceToSqr(leader) >= 16 && a.distanceToSqr(leader) < 16 * 16)
				goal = leader.blockPosition();
			if (out && inField && h >= 13 && h <= 14 && horizontal(a.blockPosition(), rest) <= 5 * 5 && a instanceof OxEntity ox) {
				ox.getNavigation().stop();
				ox.setLying(true);
				continue;
			}
			if (out && inField && h != 12 && h != 13 && h != 14 && horizontal(a.blockPosition(), goal) <= 6 * 6) {
				if (a instanceof Sheep && l.random.nextInt(3) == 0)
					a.getNavigation().moveTo(goal.getX() + l.random.nextInt(7) - 3.5, goal.getY(), goal.getZ() + l.random.nextInt(7) - 3.5, .73);
				continue;
			}
			if (horizontal(a.blockPosition(), goal) <= (out ? 3 : 4) * (out ? 3 : 4)) {
				if (h == 12 && out)
					a.getLookControl().setLookAt(water.getX() + .5, water.getY() - .3, water.getZ() + .5);
				continue;
			}
			if (a instanceof OxEntity ox)
				ox.setLying(false);
			if (!navigate(l, a, goal))
				navigate(l, a, step(a.blockPosition(), goal, 12));
		}
	}

	private static boolean inPasture(Settlement s, BlockPos p, BlockPos center) {
		int[] bounds = s.extra.getIntArray("RuralPastureBounds");
		return bounds.length == 4 ? p.getX() > bounds[0] && p.getX() < bounds[2] - 1
				&& p.getZ() > bounds[1] && p.getZ() < bounds[3] - 1 : horizontal(p, center) <= 11 * 11;
	}

	private static void updatePastureGate(ServerLevel l, Settlement s, boolean open) {
		if (!s.extra.contains("RuralPastureEntry"))
			return;
		BlockPos origin = BlockPos.of(s.extra.getLong("RuralPastureEntry"));
		Direction side = Direction.from2DDataValue(s.extra.getInt("RuralPastureAxis")).getClockWise();
		for (int offset = -1; offset <= 1; offset++) {
			BlockPos at = origin.relative(side, offset);
			if (!l.isLoaded(at)) continue;
			BlockPos gate = ground(l, at).above();
			var state = l.getBlockState(gate);
			if (!(state.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock)) {
				gate = gate.below();
				state = l.getBlockState(gate);
			}
			var property = net.minecraft.world.level.block.FenceGateBlock.OPEN;
			if (state.hasProperty(property) && state.getValue(property) != open)
				l.setBlock(gate, state.setValue(property, open), 3);
		}
	}

	static void shear(ServerLevel level, SettlerEntity worker) {
		for (Sheep sheep : level.getEntitiesOfClass(Sheep.class, worker.getBoundingBox().inflate(6), mob -> mob.readyForShearing()
				&& mob.getPersistentData().getInt(Atmosphere.HERD) == worker.settlementId() + 1)) {
			if (sheep.distanceToSqr(worker) > 6) {
				navigate(level, worker, sheep.blockPosition());
				return;
			}
			worker.getLookControl().setLookAt(sheep);
			worker.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			sheep.shear(net.minecraft.sounds.SoundSource.NEUTRAL);
			return;
		}
	}

	private static boolean navigate(ServerLevel l, net.minecraft.world.entity.Mob animal, BlockPos goal) {
		BlockPos at = safe(l, goal);
		return l.isLoaded(at) && animal.getNavigation().moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, .94);
	}

	private static BlockPos safe(ServerLevel l, BlockPos p) {
		return l.isLoaded(p) ? Growth.safeSpot(l, p) : p;
	}

	private static BlockPos step(BlockPos a, BlockPos b, int max) {
		Vec3 delta = Vec3.atCenterOf(b).subtract(Vec3.atCenterOf(a));
		return BlockPos.containing(Vec3.atCenterOf(a).add(delta.normalize().scale(Math.min(max, delta.length()))));
	}

	private static int horizontal(BlockPos a, BlockPos b) {
		int x = a.getX() - b.getX(), z = a.getZ() - b.getZ();
		return x * x + z * z;
	}

	private static void queuePond(ServerLevel level, Settlement s, Site site, VillagePonds.Shape shape, RandomSource r) {
		var job = new CompoundTag();
		job.putLong("Origin", site.origin.asLong());
		job.putInt("Direction", site.out.get2DDataValue());
		job.putString("Shape", shape.name());
		job.putInt("WaterY", ground(level, site.cell(0, 3)).getY() - 1);
		job.putLong("Seed", r.nextLong());
		s.extra.put(POND_JOB, job);
	}

	private static void advancePond(ServerLevel level, Settlement s, SettlementData data) {
		var job = s.extra.getCompound(POND_JOB);
		var site = new Site(BlockPos.of(job.getLong("Origin")), Direction.from2DDataValue(job.getInt("Direction")));
		var shape = VillagePonds.Shape.valueOf(job.getString("Shape"));
		int y = job.getInt("WaterY");
		if (job.getInt("Profile") != VillagePonds.PROFILE) {
			job.putInt("Profile", VillagePonds.PROFILE);
			job.putInt("Cursor", 0);
			data.changed();
		}
		int cursor = job.getInt("Cursor");
		if (!level.isLoaded(site.origin) || !level.isLoaded(site.cell(4, 2)))
			return;
		int next = VillagePonds.buildSlice(level, site.cell(0, 4).atY(y), site.out, shape, job.getLong("Seed"), cursor);
		if (next == cursor)
			return;
		if (next < 0) {
			finishWater(level, s, site, shape, y + 1, y);
			s.extra.remove(POND_JOB);
		} else {
			job.putInt("Cursor", next);
		}
		data.changed();
	}

	static void buildWater(ServerLevel l, Settlement s, Site site, @Nullable VillagePonds.Shape shape, RandomSource r) {
		boolean pond = shape != null;
		int y = ground(l, site.cell(0, 3)).getY();
		int waterY = pond ? y - 1 : ground(l, site.cell(0, 5)).getY();
		if (pond)
			VillagePonds.build(l, site.cell(0, 4).atY(waterY), site.out, shape, r);
		finishWater(l, s, site, shape, y, waterY);
	}

	private static void finishWater(ServerLevel l, Settlement s, Site site, @Nullable VillagePonds.Shape shape, int y, int waterY) {
		boolean pond = shape != null;
		if (pond)
			s.extra.putString("PondShape", shape.name());
		for (int b = 0; b <= 3; b++) {
			BlockPos g = ground(l, site.cell(-1, b));
			clearAbove(l, g);
			l.setBlock(g, state(Blocks.DIRT_PATH), 3);
		}
		int deck = Math.max(y, waterY);
		for (int a = -3; a <= 2; a++)
			for (int b = 3; b <= (pond ? 5 : 4); b++) {
				BlockPos p = site.cell(a, b).atY(deck);
				clearAbove(l, p);
				l.setBlock(p, state(Blocks.SPRUCE_PLANKS), 3);
				if ((a == -3 || a == 2) && (b == 3 || b == (pond ? 5 : 4)))
					for (int depth = 1; depth <= 5 && (l.getBlockState(p.below(depth)).isAir() || !l.getFluidState(p.below(depth)).isEmpty()); depth++)
						l.setBlock(p.below(depth), state(Blocks.SPRUCE_LOG), 3);
			}
		for (int a : new int[] {-3, 2}) {
			BlockPos basin = site.cell(a, 3).atY(deck + 1);
			put(l, basin, state(a < 0 ? DecorBlocks.BALIA : Blocks.WATER_CAULDRON));
			put(l, site.cell(a, 4).atY(deck + 1), state(DecorBlocks.LAVA));
		}
		BlockPos pen = site.above(l, 4, 1);
		var roof = s.culture.palette().roofSlab;
		for (int b = 0; b <= 2; b++)
			for (int a = 3; a <= 5; a++) {
				BlockPos at = site.above(l, a, b);
				clearAbove(l, at.below());
				if (a == 5 || b == 0)
					for (int i = at.getY(); i <= pen.getY() + 1; i++)
						put(l, at.atY(i), state(Blocks.SPRUCE_PLANKS));
				put(l, at.atY(pen.getY() + 2), Builder.slab(roof, false));
			}
		put(l, pen, state(Blocks.HAY_BLOCK));
		BlockPos water = pond ? pondWater(site, shape, waterY, 6) : site.cell(0, 5).atY(waterY);
		BlockPos foot = site.cell(4, 2).atY(pen.getY());
		s.extra.putLong("RuralBirdStart", safe(l, site.above(l, 2, 2)).asLong());
		s.extra.putLong("RuralBirdHome", foot.asLong());
		s.extra.putLong("RuralBirdWater", water.asLong());
		stockBirds(l, s);
		if (pond) {
			BlockPos deepWater = pondWater(site, shape, waterY, shape.length / 2);
			for (int i = 0; i < 2; i++) {
				WaterAnimal fish = EntityType.COD.create(l);
				if (fish != null) {
					fish.moveTo(deepWater.getX() + .5, deepWater.getY() - .25, deepWater.getZ() + .5, 0, 0);
					fish.setPersistenceRequired();
					l.addFreshEntity(fish);
				}
			}
		}
		s.extra.putLong(SHORE, site.cell(-1, 3).atY(deck + 1).asLong());
		s.extra.putInt("RuralShoreSide", site.out.getClockWise().get2DDataValue());
		s.extra.putLong("RuralFish", site.cell(0, pond ? 5 : 4).atY(deck + 1).asLong());
	}
	private static BlockPos pondWater(Site site, VillagePonds.Shape shape, int waterY, int row) {
		for (int offset = 0; offset <= shape.half; offset++)
			for (int a : new int[] {offset, -offset})
				if (shape.water(a, row))
					return site.cell(a, 4 + row).atY(waterY);
		return site.cell(0, 4 + row).atY(waterY);
	}

	static void stockBirds(ServerLevel level, Settlement s) {
		if (!s.extra.contains("RuralBirdStart"))
			return;
		int mask = s.extra.getInt("RuralBirds");
		if (mask == 15)
			return;
		BlockPos start = BlockPos.of(s.extra.getLong("RuralBirdStart"));
		if (!level.isPositionEntityTicking(start))
			return;
		BlockPos foot = BlockPos.of(s.extra.getLong("RuralBirdHome"));
		BlockPos water = BlockPos.of(s.extra.getLong("RuralBirdWater"));
		for (int j = 0; j < 4; j++) {
			if ((mask & (1 << j)) != 0)
				continue;
			WaterfowlEntity bird = (j < 2 ? SettlementContent.duck : SettlementContent.goose).create(level);
			if (bird == null)
				continue;
			bird.moveTo(start.getX() + (j % 2 == 0 ? .24 : .75), start.getY(), start.getZ() + (j < 2 ? .22 : .76), 0, 0);
			bird.home(foot, water);
			if (level.addFreshEntity(bird))
				mask |= 1 << j;
		}
		s.extra.putInt("RuralBirds", mask);
		SettlementData.get(level).changed();
	}

}

