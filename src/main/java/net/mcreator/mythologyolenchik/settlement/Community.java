package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.BoardQuests.Quest;
import net.mcreator.mythologyolenchik.settlement.BoardQuests.Type;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.List;
import java.util.ArrayList;

/**
 * Громадське життя: толока (усім селом будують криницю, школу, дзвіницю, ярмарок, вітряк, міст), чотири складові добробуту,
 * весілля, хрестини й куми, ночівля в гостях, запрошення, власна хата гравця, нові справи на дошці (тин, корова, жнива,
 * загублена дитина) й оголошення.
 */
public final class Community {
	private Community() {
	}

	// ================================================================== толока

	public enum Project {
		WELL("Криниця", BuildingType.WELL, 7, 7, 5),
		SCHOOL("Школа", BuildingType.SCHOOL, 11, 10, 8),
		BELFRY("Дзвіниця", BuildingType.BELFRY, 7, 7, 11),
		FAIR("Ярмаркові ряди", BuildingType.FAIR, 13, 8, 5),
		MILL("Вітряк", BuildingType.MILL, 15, 11, 12),
		BRIDGE("Міст", BuildingType.BRIDGE, 0, 0, 3);

		public final String title;
		public final BuildingType type;
		public final int pw, pd, h;

		Project(String title, BuildingType type, int pw, int pd, int h) {
			this.title = title;
			this.type = type;
			this.pw = pw;
			this.pd = pd;
			this.h = h;
		}

		Item material(Culture c) {
			Culture.Palette p = c.palette();
			return switch (this) {
				case WELL -> Items.COBBLESTONE;
				case BELFRY -> p.log.getBlock().asItem();
				case FAIR -> Items.WHITE_WOOL;
				default -> p.planks.getBlock().asItem();
			};
		}

		int count() {
			return switch (this) {
				case WELL, BELFRY -> 48;
				case FAIR -> 24;
				case SCHOOL -> 96;
				default -> 64;
			};
		}
	}

	private static boolean done(Settlement s, Project p) {
		return s.extra.getCompound("Done").getBoolean(p.name());
	}

	private static boolean available(Settlement s, Project p) {
		if (done(s, p))
			return false;
		return switch (p) {
			case WELL -> s.find(BuildingType.WELL) < 0;
			case SCHOOL -> s.find(BuildingType.SCHOOL) < 0;
			case BELFRY -> s.culture.shrine != Culture.Shrine.MOSQUE && s.find(BuildingType.SHRINE) >= 0 && s.find(BuildingType.BELFRY) < 0;
			case FAIR -> s.find(BuildingType.FAIR) < 0 && s.prosperity >= 30;
			case MILL -> s.find(BuildingType.MILL) < 0 && s.culture != Culture.NORD && s.culture != Culture.HUTSUL;
			case BRIDGE -> Village.SHORE.get(s.id) != null && s.find(BuildingType.BRIDGE) < 0;
		};
	}

	@Nullable
	private static Project current(Settlement s) {
		String n = s.extra.getString("Proj");
		if (n.isEmpty())
			return null;
		try {
			return Project.valueOf(n);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public static String projectLine(Settlement s) {
		Project p = current(s);
		if (p == null)
			return "";
		int st = s.extra.getInt("PStage");
		return " Толока: " + p.title.toLowerCase() + (st == 0 ? " (шукають місце)" : " (етап " + st + " з 4)") + ".";
	}

	/** Де зараз працюють будівельники громади. */
	@Nullable
	static BlockPos site(Settlement s) {
		if (current(s) == null || s.extra.getInt("PStage") == 0 || !s.extra.contains("PO"))
			return null;
		return BlockPos.of(s.extra.getLong("PO")).above();
	}

	private static void startProject(ServerLevel l, Settlement s, Project p, SettlementData data) {
		s.extra.putString("Proj", p.name());
		s.extra.putInt("PStage", 0);
		s.extra.putInt("PTries", 0);
		s.extra.remove("PO");
		Growth.announce(l, s, "§6" + s.Kind() + " " + s.name + " скликає толоку — будуватимуть: " + p.title.toLowerCase() + "!");
		data.changed();
	}

	private static void projectTick(ServerLevel l, Settlement s, SettlementData data) {
		Project p = current(s);
		if (p == null)
			return;
		long day = Village.day(l);
		int stage = s.extra.getInt("PStage");
		if (stage == 0) {
			if (p == Project.BRIDGE ? !bridgeSpan(l, s) : !findSite(l, s, p)) {
				int t = s.extra.getInt("PTries") + 1;
				s.extra.putInt("PTries", t);
				if (t > 40) {
					// місця так і не знайшли — справу відкладають
					s.extra.remove("Proj");
					CompoundTag d = s.extra.getCompound("Done");
					d.putBoolean(p.name(), true);
					s.extra.put("Done", d);
					Growth.announce(l, s, "§7Громада не знайшла місця, де будувати: " + p.title.toLowerCase() + ".");
				}
				data.changed();
				return;
			}
			s.extra.putInt("PStage", 1);
			s.extra.putLong("PDay", day);
			buildStage(l, s, p, 1);
			data.changed();
			return;
		}
		BlockPos o = BlockPos.of(s.extra.getLong("PO"));
		if (day <= s.extra.getLong("PDay") || Village.hour(l) < 7 || !l.isLoaded(o))
			return;
		stage++;
		s.extra.putInt("PStage", stage);
		s.extra.putLong("PDay", day);
		buildStage(l, s, p, stage);
		if (stage >= 4)
			finishProject(l, s, p);
		data.changed();
	}

	private static Direction facing(Settlement s) {
		return Direction.from2DDataValue(s.extra.getInt("PF"));
	}

	private static void buildStage(ServerLevel l, Settlement s, Project p, int stage) {
		BlockPos o = BlockPos.of(s.extra.getLong("PO"));
		Direction f = facing(s);
		if (p == Project.BRIDGE) {
			bridge(l, s, stage);
			return;
		}
		BoundingBox box = BoundingBox.fromCorners(Builder.toWorld(o, f, 0, -4, 0), Builder.toWorld(o, f, p.pw - 1, p.h + 10, p.pd - 1)).inflatedBy(5);
		Builder b = new Builder(l, box, o, f);
		Culture.Palette pal = s.culture.palette();
		if (stage == 1) {
			Buildings.terraform(b, pal, p.pw, p.pd);
			scaffold(l, o, f, p.pw, p.pd, p.h, true);
		}
		int[] limit = {0, 0, 2, p.h / 2 + 1, Integer.MAX_VALUE};
		b.limitY(limit[Math.min(4, stage)]);
		RandomSource r = RandomSource.create(o.asLong());
		switch (p) {
			case WELL -> well(b, s.culture, pal);
			case SCHOOL -> school(b, s.culture, pal);
			case BELFRY -> belfry(b, s.culture, pal);
			case FAIR -> fair(b, s.culture, pal);
			case MILL -> Buildings.plot(b, s.culture, BuildingType.MILL, 11, 6, 8, 15, 11, false, false, r);
			default -> {
			}
		}
		b.limitY(Integer.MAX_VALUE);
		b.finish();
		if (stage >= 4)
			scaffold(l, o, f, p.pw, p.pd, p.h, false);
		BlockPos c = Builder.toWorld(o, f, p.pw / 2, 2, p.pd / 2);
		l.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 25, p.pw / 3.0, 1.5, p.pd / 3.0, 0.1);
		l.playSound(null, c, SoundEvents.VILLAGER_WORK_MASON, SoundSource.BLOCKS, 1F, 1F);
	}

	private static void finishProject(ServerLevel l, Settlement s, Project p) {
		BlockPos o = BlockPos.of(s.extra.getLong("PO"));
		Direction f = facing(s);
		Building b;
		if (p == Project.BRIDGE) {
			BlockPos a = BlockPos.of(s.extra.getLong("BA")), z = BlockPos.of(s.extra.getLong("BB"));
			BoundingBox box = BoundingBox.fromCorners(a, z).inflatedBy(2);
			b = new Building(BuildingType.BRIDGE, a, f, box, a, 1, 1, 2, 1, 1, false, a.asLong(), false);
		} else {
			int w = p == Project.MILL ? 11 : p.pw - 4, d = p == Project.MILL ? 6 : p.pd - 4;
			BlockPos door = p == Project.MILL ? Builder.toWorld(o, f, 5, 1, 4) : Builder.toWorld(o, f, p.pw / 2, 1, 2);
			BoundingBox box = BoundingBox.fromCorners(Builder.toWorld(o, f, 0, -1, 0), Builder.toWorld(o, f, p.pw - 1, p.h + 8, p.pd - 1));
			b = new Building(p.type, door, f, box, o, w, d, p.h, p.pw, p.pd, false, o.asLong(), false);
		}
		s.buildings.add(b);
		int far = (int) Math.ceil(Math.sqrt(b.box().getCenter().distSqr(s.center))) + Math.max(b.pw(), b.pd());
		s.radius = Math.max(s.radius, far);
		CompoundTag d = s.extra.getCompound("Done");
		d.putBoolean(p.name(), true);
		s.extra.put("Done", d);
		s.extra.remove("Proj");
		s.prosperity = Math.min(100, s.prosperity + 8);
		Growth.announce(l, s, "§6✔ Толока скінчилася: " + s.kindIn() + " " + s.name + " тепер є " + p.title.toLowerCase() + "! Громада гуляє на радощах.");
		Emotions.around(l, s.square(), s.radius, Emotions.JOY, 400);
	}

	/** Риштування по кутах ділянки, поки триває будівництво. */
	static void scaffold(ServerLevel l, BlockPos o, Direction f, int pw, int pd, int h, boolean on) {
		int[][] corners = {{1, 1}, {pw - 2, 1}, {1, pd - 2}, {pw - 2, pd - 2}};
		for (int[] c : corners)
			for (int y = on ? 1 : h; on ? y <= h : y >= 1; y += on ? 1 : -1) {
				BlockPos p = Builder.toWorld(o, f, c[0], y, c[1]);
				if (!l.isLoaded(p))
					continue;
				BlockState st = l.getBlockState(p);
				if (on && st.canBeReplaced() && st.getFluidState().isEmpty())
					l.setBlock(p, Blocks.SCAFFOLDING.defaultBlockState(), 3);
				else if (!on && st.is(Blocks.SCAFFOLDING))
					l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
			}
	}

	/** Шукає рівну вільну ділянку на краю селища. */
	private static boolean findSite(ServerLevel l, Settlement s, Project p) {
		BlockPos sq = s.square();
		int tries = s.extra.getInt("PTries");
		int rad = Math.max(12, s.radius - 8) + (tries % 8) * 3;
		for (int k = 0; k < 24; k++) {
			double a = (k + (s.seed & 15)) * Math.PI * 2 / 24;
			int cx = sq.getX() + (int) (Math.cos(a) * rad), cz = sq.getZ() + (int) (Math.sin(a) * rad);
			int dx = sq.getX() - cx, dz = sq.getZ() - cz;
			Direction f = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
			BlockPos half = Builder.toWorld(BlockPos.ZERO, f, p.pw / 2, 0, p.pd / 2);
			BlockPos o = new BlockPos(cx - half.getX(), 0, cz - half.getZ());
			int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
			long sum = 0;
			boolean ok = true;
			for (int x = 0; x < p.pw && ok; x++)
				for (int z = 0; z < p.pd && ok; z++) {
					BlockPos w = Builder.toWorld(o, f, x, 0, z);
					if (!l.isLoaded(w)) {
						ok = false;
						break;
					}
					BlockPos top = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, w);
					BlockState g = l.getBlockState(top.below());
					if (!g.getFluidState().isEmpty() || !Builder.natural(g)) {
						ok = false;
						break;
					}
					int y = top.getY() - 1;
					min = Math.min(min, y);
					max = Math.max(max, y);
					sum += y;
				}
			if (!ok || max - min > 3)
				continue;
			int y = (int) Math.round(sum / (double) (p.pw * p.pd));
			o = o.atY(y);
			BoundingBox box = BoundingBox.fromCorners(Builder.toWorld(o, f, 0, -1, 0), Builder.toWorld(o, f, p.pw - 1, p.h + 4, p.pd - 1));
			boolean clash = false;
			for (Building b : s.buildings)
				if (b.box().intersects(box.inflatedBy(2))) {
					clash = true;
					break;
				}
			if (clash)
				continue;
			s.extra.putLong("PO", o.asLong());
			s.extra.putInt("PF", f.get2DDataValue());
			return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ споруди (локально: фасад на z=0, ділянка pw × pd)

	private static BlockState face(BlockState st, Direction d) {
		return Builder.facing(st, d);
	}

	static void atlasBuild(Builder builder, Culture culture, Project project) {
		var palette = culture.palette();
		switch (project) {
			case WELL -> well(builder, culture, palette);
			case SCHOOL -> school(builder, culture, palette);
			case BELFRY -> belfry(builder, culture, palette);
			case FAIR -> fair(builder, culture, palette);
			default -> throw new IllegalArgumentException(project.name());
		}
	}

	private static void well(Builder b, Culture c, Culture.Palette p) {
		BlockState stone = c == Culture.TATAR || c == Culture.PODILLIA ? DecorBlocks.FIELDSTONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
		for (int y = -5; y <= 0; y++)
			for (int x = 2; x <= 4; x++)
				for (int z = 2; z <= 4; z++)
					b.set(x, y, z, x == 3 && z == 3 ? (y == -5 ? stone : Blocks.WATER.defaultBlockState()) : stone);
		for (int x = 2; x <= 4; x++)
			for (int z = 2; z <= 4; z++)
				if (x != 3 || z != 3)
					b.set(x, 1, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
		b.set(2, 2, 3, p.fence);
		b.set(4, 2, 3, p.fence);
		b.set(2, 3, 3, p.fence);
		b.set(4, 3, 3, p.fence);
		for (int x = 2; x <= 4; x++)
			for (int z = 2; z <= 4; z++)
				b.set(x, 4, z, p.planksSlab);
		b.set(3, 3, 3, Blocks.CHAIN.defaultBlockState());
		b.set(1, 1, 3, face(DecorBlocks.KOROMYSLO.defaultBlockState(), Direction.EAST));
		if (c.ukrainian)
			b.set(5, 1, 3, face(DecorBlocks.ZHURAVEL.defaultBlockState(), Direction.WEST));
		for (int x = 1; x <= 5; x++)
			b.set(x, 0, 1, p.path);
	}

	private static void school(Builder b, Culture c, Culture.Palette p) {
		int x0 = 2, x1 = 8, z0 = 2, z1 = 7, h = 4;
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				b.foundation(x, -1, z, p.foundation);
				b.set(x, 0, z, p.floor);
				for (int y = 1; y <= h; y++) {
					boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
					boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
					b.set(x, y, z, !edge ? Buildings.AIR : corner ? p.post : y == 1 && p.stripe != null ? p.stripe : p.wall);
				}
			}
		// вікна з боків і ззаду
		for (int z = 4; z <= 5; z++) {
			b.set(x0, 2, z, Blocks.GLASS_PANE.defaultBlockState());
			b.set(x1, 2, z, Blocks.GLASS_PANE.defaultBlockState());
		}
		b.set(3, 2, z0, Blocks.GLASS_PANE.defaultBlockState());
		b.set(7, 2, z0, Blocks.GLASS_PANE.defaultBlockState());
		b.door(5, 1, z0, p.door, Direction.NORTH);
		b.set(5, 0, 1, p.path);
		b.set(5, 0, 0, p.path);
		Buildings.roof(b, p, c.roof, x0 - 1, z0 - 1, x1 + 1, z1 + 1, h + 1, true, null);
		// парти (лави) для дітей, стіл і кафедра вчителя
		for (int x = 3; x <= 7; x++)
			if (x != 5) {
				b.set(x, 1, 3, face(DecorBlocks.LAVA.defaultBlockState(), Direction.NORTH));
				b.set(x, 1, 4, face(DecorBlocks.LAVA.defaultBlockState(), Direction.NORTH));
			}
		b.set(4, 1, 6, face(DecorBlocks.STIL.defaultBlockState(), Direction.NORTH));
		b.set(6, 1, 6, Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, b.dir(Direction.NORTH)));
		b.set(3, 1, 6, Blocks.BOOKSHELF.defaultBlockState());
		b.set(7, 1, 6, Blocks.BOOKSHELF.defaultBlockState());
		b.set(5, 3, 6, face(c == Culture.TATAR ? DecorBlocks.KYLYM.defaultBlockState() : net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON.defaultBlockState(), Direction.NORTH));
		b.set(5, 1, 6, Blocks.AIR.defaultBlockState());
		b.set(5, h, 5, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		b.set(3, 1, 5, net.mcreator.mythologyolenchik.decor.Retired.jug());
	}

	private static void belfry(Builder b, Culture c, Culture.Palette p) {
		int x0 = 2, x1 = 4, z0 = 2, z1 = 4, top = 8;
		BlockState log = Builder.axis(p.log, Direction.Axis.Y);
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				b.foundation(x, -1, z, p.foundation);
				b.set(x, 0, z, p.floor);
				boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
				boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
				for (int y = 1; y <= top; y++) {
					if (corner)
						b.set(x, y, z, log);
					else if (edge && y <= 3)
						b.set(x, y, z, p.planks);
					else if (edge && y == 5)
						b.set(x, y, z, p.fence);
					else
						b.set(x, y, z, Buildings.AIR);
				}
				if (!corner)
					b.set(x, 4, z, p.planks);
				b.set(x, top, z, p.planks);
			}
		b.set(3, 1, z0, Buildings.AIR);
		b.set(3, 2, z0, Buildings.AIR);
		b.set(3, 4, 3, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, b.dir(Direction.NORTH)));
		b.set(3, 3, 4, Buildings.AIR);
		b.set(3, 4, 3, p.planks);
		b.set(3, 7, 3, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING).setValue(BellBlock.FACING, b.dir(Direction.NORTH)));
		Buildings.roof(b, p, Culture.Roof.HIP, x0 - 1, z0 - 1, x1 + 1, z1 + 1, top + 1, true, null);
		if (c.ukrainian)
			b.set(3, top + 4, 3, face(DecorBlocks.KHREST.defaultBlockState(), Direction.NORTH));
		b.set(3, 0, 1, p.path);
		b.set(3, 0, 0, p.path);
	}

	private static void fair(Builder b, Culture c, Culture.Palette p) {
		BlockState[] canopy = {Blocks.RED_WOOL.defaultBlockState(), Blocks.YELLOW_WOOL.defaultBlockState(), Blocks.BLUE_WOOL.defaultBlockState()};
		for (int k = 0; k < 3; k++) {
			int x0 = 1 + k * 4;
			for (int x = x0; x <= x0 + 2; x++)
				for (int z = 2; z <= 4; z++) {
					b.set(x, 0, z, p.plaza);
					b.set(x, 3, z, canopy[k]);
				}
			for (int[] post : new int[][] {{x0, 2}, {x0 + 2, 2}, {x0, 4}, {x0 + 2, 4}}) {
				b.set(post[0], 1, post[1], p.fence);
				b.set(post[0], 2, post[1], p.fence);
			}
			b.set(x0 + 1, 1, 2, Blocks.BARREL.defaultBlockState());
			b.set(x0 + 1, 2, 2, face(VesselBlock.of(k == 0 ? PotteryForm.MAKITRA : k == 1 ? PotteryForm.POT : PotteryForm.JUG),
					Direction.NORTH));
			b.set(x0 + 1, 1, 4, k == 1 ? Blocks.HAY_BLOCK.defaultBlockState() : face(c == Culture.TATAR ? DecorBlocks.KYLYM.defaultBlockState() : DecorBlocks.SKRYNIA.defaultBlockState(), Direction.NORTH));
		}
		for (int x = 0; x < 13; x++)
			b.set(x, 0, 1, p.path);
		b.set(6, 1, 6, p.fence);
		b.set(6, 2, 6, Blocks.LANTERN.defaultBlockState());
	}

	// ------------------------------------------------------------------ міст

	private static boolean bridgeSpan(ServerLevel l, Settlement s) {
		BlockPos sh = Village.SHORE.get(s.id);
		if (sh == null)
			return false;
		BlockPos sq = s.square();
		int dx = sh.getX() - sq.getX(), dz = sh.getZ() - sq.getZ();
		Direction d = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
		int water = 0, deck = -1;
		for (int k = 1; k <= 28; k++) {
			BlockPos p = sh.relative(d, k);
			if (!l.isLoaded(p))
				return false;
			BlockPos top = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p);
			if (l.getFluidState(top.below()).is(FluidTags.WATER)) {
				water++;
				deck = Math.max(deck, top.getY());
			} else if (water >= 2) {
				BlockPos end = sh.relative(d, k);
				s.extra.putLong("BA", sh.atY(deck).asLong());
				s.extra.putLong("BB", end.atY(deck).asLong());
				s.extra.putLong("PO", sh.atY(deck).asLong());
				s.extra.putInt("PF", d.get2DDataValue());
				return true;
			} else
				return false;
		}
		return false;
	}

	private static void bridge(ServerLevel l, Settlement s, int stage) {
		BlockPos a = BlockPos.of(s.extra.getLong("BA")), z = BlockPos.of(s.extra.getLong("BB"));
		Direction d = facing(s), side = d.getClockWise();
		Culture.Palette p = s.culture.palette();
		int len = Math.max(Math.abs(z.getX() - a.getX()), Math.abs(z.getZ() - a.getZ()));
		for (int k = 0; k <= len; k++) {
			BlockPos c = a.relative(d, k);
			for (int w = -1; w <= 1; w++) {
				BlockPos q = c.relative(side, w);
				if (stage == 1 && w != 0 && k % 3 == 0)
					for (int y = 0; y < 14; y++) {
						BlockPos post = q.below(y);
						BlockState st = l.getBlockState(post);
						if (!st.canBeReplaced() && st.getFluidState().isEmpty())
							break;
						l.setBlockAndUpdate(post, Builder.axis(p.log, Direction.Axis.Y));
					}
				if (stage >= 2 && (l.getBlockState(q).canBeReplaced() || stage == 2 && k == 0))
					l.setBlockAndUpdate(q, p.planks);
				if (stage >= 3 && w != 0 && l.getBlockState(q.above()).canBeReplaced())
					l.setBlockAndUpdate(q.above(), (k == 0 || k == len) ? Builder.axis(p.log, Direction.Axis.Y) : p.fence);
			}
			if (stage >= 4 && (k == 0 || k == len))
				for (int w : new int[] {-1, 1}) {
					BlockPos lamp = c.relative(side, w).above(2);
					if (l.getBlockState(lamp).isAir())
						l.setBlockAndUpdate(lamp, Blocks.LANTERN.defaultBlockState());
				}
		}
		l.playSound(null, a, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1F, 0.9F);
	}

	// ------------------------------------------------------------------ де що

	@Nullable
	static Building of(Settlement s, BuildingType t) {
		int i = s.find(t);
		return i < 0 ? null : s.buildings.get(i);
	}

	/** Місце біля криниці (по воду), або null. */
	@Nullable
	static BlockPos well(Settlement s) {
		Building b = of(s, BuildingType.WELL);
		return b == null ? null : b.local(3, 1, 1);
	}

	/** Прилавок на ярмарку. */
	@Nullable
	static BlockPos stall(Settlement s, int seed) {
		Building b = of(s, BuildingType.FAIR);
		if (b == null)
			return null;
		int k = Math.floorMod(seed, 3);
		return b.local(2 + k * 4, 1, 3);
	}

	@Nullable
	static BlockPos fairCrowd(Settlement s, int seed) {
		Building b = of(s, BuildingType.FAIR);
		if (b == null)
			return null;
		return b.local(1 + Math.floorMod(seed, 11), 1, 1);
	}

	public static boolean fairDay(net.minecraft.world.level.Level l, Settlement s) {
		return Village.weekday(l) == 5 && of(s, BuildingType.FAIR) != null;
	}

	/** Дзвін — на дзвіниці, якщо є. */
	@Nullable
	static BlockPos belfryBell(Settlement s) {
		Building b = of(s, BuildingType.BELFRY);
		return b == null ? null : b.local(3, 7, 3);
	}

	// ================================================================== складові добробуту

	/** Їжа, безпека, віра, радість (0..100). */
	public static int[] facets(Settlement s) {
		int food = 10, safety = 25, faith = 0, joy = 10;
		int kids = 0;
		for (Resident r : s.residents) {
			if (r.dead) {
				safety -= 8;
				joy -= 4;
				continue;
			}
			if (r.child)
				kids++;
			switch (r.profession) {
				case FARMER, FISHER, BEEKEEPER, SHEPHERD -> food += 5;
				case MILLER -> food += 8;
				case SMITH -> safety += 10;
				case PRIEST -> faith += 15;
				case TEACHER -> faith += 5;
				case INNKEEPER -> joy += 10;
				default -> {
				}
			}
		}
		if (of(s, BuildingType.MILL) != null)
			food += 12;
		if (of(s, BuildingType.BARN) != null)
			food += 8;
		if (of(s, BuildingType.WELL) != null) {
			food += 12;
			safety += 5;
		}
		if (of(s, BuildingType.BELFRY) != null) {
			safety += 20;
			faith += 15;
		}
		if (of(s, BuildingType.SHRINE) != null)
			faith += 35;
		if (of(s, BuildingType.SCHOOL) != null) {
			faith += 5;
			joy += 10;
		}
		if (of(s, BuildingType.FAIR) != null)
			joy += 20;
		if (of(s, BuildingType.TAVERN) != null)
			joy += 10;
		if (of(s, BuildingType.BRIDGE) != null)
			safety += 5;
		safety += Mystery.solved(s) ? 15 : -10;
		safety += Math.min(20, s.extra.getInt("Watches") * 4);
		faith += Math.min(20, s.attended.size() * 5);
		joy += Math.min(20, kids * 3) + Math.min(20, s.extra.getInt("Weddings") * 6);
		for (int v : s.upgrades.values())
			joy += v;
		food += s.prosperity / 6;
		return new int[] {clamp(food), clamp(safety), clamp(faith), clamp(joy)};
	}

	private static int clamp(int v) {
		return Math.max(0, Math.min(100, v));
	}

	public static String facetsLine(Settlement s) {
		int[] f = facets(s);
		return "Їжа " + f[0] + " · Безпека " + f[1] + " · Віра " + f[2] + " · Радість " + f[3] + ".";
	}

	// ================================================================== щоп'ять секунд

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		Village.findShore(l, s);
		Growth.births(l, s, data);
		projectTick(l, s, data);
		searches(l, s, data);
		alarm(l, s, data);
		weddings(l, s, data);
		invitations(l, s, data);
		Caravans.minstrels(l, s, data);
	}

	/** Дзвіниця б'є на сполох, коли під селом зібралася нечисть. */
	private static void alarm(ServerLevel l, Settlement s, SettlementData data) {
		BlockPos bell = belfryBell(s);
		int h = Village.hour(l);
		if (bell == null || !(h >= 20 || h < 5))
			return;
		long night = Village.day(l) + (h < 5 ? -1 : 0);
		if (s.extra.getLong("Alarm") == night + 1)
			return;
		List<Mob> mobs = l.getEntitiesOfClass(Mob.class, new AABB(s.center).inflate(s.radius), m -> m instanceof Enemy && m.isAlive());
		if (mobs.size() < 3)
			return;
		s.extra.putLong("Alarm", night + 1);
		data.changed();
		for (int k = 0; k < 4; k++)
			l.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 4F, 0.9F + k * 0.05F);
		Growth.announce(l, s, "§cНа дзвіниці " + s.kindOf() + " " + s.name + " б'ють на сполох — нечисть " + (s.city() ? "під мурами! Люди ховаються по домах." : "під селом! Люди ховаються по хатах."));
	}

	// ================================================================== дошка: нові справи й оголошення

	@Nullable
	static Quest makeQuest(ServerLevel l, Settlement s, Quest q, RandomSource r, int roll) {
		Culture.Palette p = s.culture.palette();
		if (roll < 83) {
			BlockPos gap = fenceGap(l, s, q);
			if (gap == null)
				return null;
			q.type = Type.FENCE;
			q.pos = gap.asLong();
			q.item = BoardQuests.id(p.fence.getBlock().asItem());
			q.count = 1;
			q.reward = 3;
			q.rep = 5;
		} else if (roll < 89) {
			List<Resident> owners = new ArrayList<>();
			for (Resident x : s.residents)
				if (!x.dead && !x.child && Village.isHouse(s.building(x.home) == null ? BuildingType.SQUARE : s.building(x.home).type()))
					owners.add(x);
			if (owners.isEmpty())
				return null;
			Resident o = owners.get(r.nextInt(owners.size()));
			q.type = Type.COW;
			q.targetName = (s.culture == Culture.TATAR ? "у " : "у ") + o.name.split(" ")[0];
			q.target = o.home;
			q.count = 1;
			q.reward = 4;
			q.rep = 7;
		} else if (roll < 95) {
			Farms.Farm farm = Farms.farm(s);
			if (farm == null)
				return null;
			int field = -1;
			for (int i = 0; i < farm.fields.size(); i++) {
				Farms.Field f = farm.fields.get(i);
				if (f.state == Farms.RIPE) {
					field = i;
					break;
				}
			}
			if (field < 0)
				return null;
			q.type = Type.HARVEST;
			q.target = field;
			Resident farmer = s.residents.stream().filter(x -> !x.dead && x.home == farm.home).findFirst().orElse(null);
			q.targetName = farmer == null ? "за останніми дворами" : farmer.name;
			Farms.Field f = farm.fields.get(field);
			q.count = Math.min(16, Math.max(4, (f.a1 - f.a0 + 1) * (f.b1 - f.b0 + 1) / 5));
			q.reward = 4;
			q.rep = 6;
		} else {
			List<Resident> kids = new ArrayList<>();
			for (Resident x : s.residents)
				if (!x.dead && x.child)
					kids.add(x);
			if (kids.isEmpty())
				return null;
			Resident k = kids.get(r.nextInt(kids.size()));
			q.type = Type.CHILD;
			q.targetName = k.name;
			q.item = k.uuid.toString();
			q.count = 1;
			q.reward = 6;
			q.rep = 15;
		}
		return q;
	}

	private static @Nullable BlockPos fenceGap(ServerLevel level, Settlement s, Quest q) {
		for (Building home : s.buildings) {
			if (!Village.isHouse(home.type()) || home.reserved())
				continue;
			for (int x = 1; x < home.pw() - 1; x++) {
				for (int z : new int[] {0, home.pd() - 1}) {
					BlockPos gap = home.local(x, 1, z);
					BlockPos before = home.local(x - 1, 1, z);
					BlockPos after = home.local(x + 1, 1, z);
					if (!level.isLoaded(gap) || !level.isLoaded(before) || !level.isLoaded(after) || !level.getBlockState(gap).isAir()
							|| !level.getBlockState(before).is(net.minecraft.tags.BlockTags.FENCES)
							|| !level.getBlockState(after).is(net.minecraft.tags.BlockTags.FENCES)
							|| !level.getBlockState(gap.below()).isFaceSturdy(level, gap.below(), Direction.UP))
						continue;
					q.targetName = "двору " + SettlementEvents.direction(home.door().getX() - s.center.getX(), home.door().getZ() - s.center.getZ()) + " від майдану";
					return gap;
				}
			}
		}
		return null;
	}

	static void repairFence(ServerPlayer sp, Settlement s, BlockPos at, SettlementData data) {
		for (Quest q : s.quests)
			if (q.type == Type.FENCE && q.pos != 0 && q.pos == at.asLong() && sp.getUUID().equals(q.taker)) {
				q.progress = 1;
				data.changed();
				VillageNet.syncJournal(sp);
				return;
			}
	}

	/** Раз на три дні: толока, хата для свого, оголошення (ярмарок, весілля, чумаки). */
	static void boardQuests(ServerLevel l, Settlement s, SettlementData data, long day) {
		if (current(s) == null)
			for (Project p : Project.values()) {
				if (!available(s, p) || s.quests.stream().anyMatch(q -> q.type == Type.TOLOKA && q.target == p.ordinal()))
					continue;
				Quest q = new Quest();
				q.id = s.nextQuestId++;
				q.type = Type.TOLOKA;
				q.targetName = p.title;
				q.target = p.ordinal();
				q.item = BoardQuests.id(p.material(s.culture));
				q.count = p.count();
				q.reward = 5;
				q.rep = 12;
				q.day = day;
				s.quests.add(q);
			}
		notices(s, day, data);
	}

	static boolean canBuild(Settlement s, Quest q) {
		return current(s) == null && q.target >= 0 && q.target < Project.values().length
				&& available(s, Project.values()[q.target]);
	}

	/** Оголошення на дошці: ярмарок, весілля, чумаки (оновлюються щоразу, як дошку відкривають). */
	static void notices(Settlement s, long day, SettlementData data) {
		s.quests.removeIf(q -> q.type == Type.NOTICE);
		if (of(s, BuildingType.FAIR) != null)
			notice(s, day, "ярмарок у суботу", "Щосуботи з ранку до обіду — ярмарок! Гончарі, ткалі, бондарі й пасічники виставляють свій крам, а з дороги приходять кобзарі та цигани-ковалі.");
		long wd = s.extra.getLong("WedDay");
		Resident bride = s.extra.hasUUID("WedB") ? s.resident(s.extra.getUUID("WedB")) : null;
		Resident groom = s.extra.hasUUID("WedG") ? s.resident(s.extra.getUUID("WedG")) : null;
		if (wd >= day && (bride != null && bride.dead || groom != null && groom.dead))
			notice(s, day, "весілля відкладено", "Громада зняла весільні приготування на майдані.");
		else if (wd >= day && s.extra.contains("WedGN"))
			notice(s, day, "весілля", s.extra.getString("WedGN") + " бере за дружину " + s.extra.getString("WedBN") + (wd == day ? " — сьогодні!" : " — через " + (wd - day)
					+ " дн.") + " Гуляє все село: коровай, музики, танці на майдані. Молодятам годиться щось подарувати.");
		long arriving = Caravans.expectedDay(data, s, day);
		long seen = s.extra.getLong("CaravanVisit");
		if (arriving >= day)
			notice(s, day, "чумаки", "Валка вже в дорозі. Чекаємо на майдані " + (arriving == day ? "сьогодні." : "за " + (arriving - day) + " дн."));
		else if (s.extra.contains("CaravanVisit") && day - seen < 3)
			notice(s, day, "чумаки", seen == day ? "Сьогодні валка привезла сіль і рибу." : "Валка привозила сіль і рибу " + (day - seen) + " дн. тому.");
	}

	private static void notice(Settlement s, long day, String title, String text) {
		Quest q = new Quest();
		q.id = s.nextQuestId++;
		q.type = Type.NOTICE;
		q.targetName = title;
		q.item = text;
		q.day = day;
		s.quests.add(q);
	}

	static boolean canAccept(ServerPlayer sp, Settlement s, Quest q, int rep) {
		if (q.type == Type.HOUSE) {
			if (rep < 90) {
				sp.displayClientMessage(Component.literal("§7Хату дарують лише тому, кого громада вважає своїм (репутація від 90)."), true);
				return false;
			}
			if (s.extra.contains("Own" + sp.getUUID())) {
				sp.displayClientMessage(Component.literal("§7У тебе вже є хата в цьому селищі."), true);
				return false;
			}
			if (freePlot(sp.serverLevel(), s) < 0) {
				sp.displayClientMessage(Component.literal("§7Вільна ділянка далеко — підійди ближче до краю селища, щоб громада могла будувати."), true);
				return false;
			}
		}
		if (q.type == Type.TOLOKA && !canBuild(s, q)) {
			sp.displayClientMessage(Component.literal("Цей задум відкладено, поки триває інша толока."), true);
			return false;
		}
		if (q.type == Type.TOLOKA && rep < 10) {
			sp.displayClientMessage(Component.literal("§7На толоку кличуть знайомих людей (репутація від 10)."), true);
			return false;
		}
		return true;
	}

	private static int freePlot(ServerLevel l, Settlement s) {
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (b.reserved() && i != s.building && l.isLoaded(b.origin()) && l.isLoaded(b.local(b.pw(), 0, b.pd())))
				return i;
		}
		return -1;
	}

	/** Гравець узяв справу: корова чи дитина — вирушають «губитися». */
	static void accepted(ServerPlayer sp, Settlement s, Quest q) {
		if (q.type != Type.COW && q.type != Type.CHILD)
			return;
		ServerLevel l = sp.serverLevel();
		RandomSource r = l.random;
		BlockPos p = null;
		SettlementData.Resident lost = q.type == Type.CHILD ? s.resident(uuid(q.item)) : null;
		Building home = lost == null ? null : s.building(lost.home);
		BlockPos origin = home == null ? s.center : home.door();
		for (int tries = 0; tries < 28 && p == null; tries++) {
			double angle = r.nextDouble() * Math.PI * 2;
			int dist = home == null ? s.radius + 5 + r.nextInt(17) : 14 + r.nextInt(11);
			BlockPos sample = origin.offset((int) (Math.cos(angle) * dist), 0, (int) (Math.sin(angle) * dist));
			if (!l.isLoaded(sample))
				continue;
			BlockPos at = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sample);
			if (!l.getFluidState(at).isEmpty() || !l.getBlockState(at.above()).isAir()
					|| !Builder.natural(l.getBlockState(at.below())) || s.buildingAt(at) >= 0)
				continue;
			if (lost != null && l.getEntity(lost.uuid) instanceof SettlerEntity child) {
				var path = child.getNavigation().createPath(at, 1);
				if (path == null || !path.canReach())
					continue;
			}
			p = at;
		}
		if (p == null) {
			q.taker = null;
			sp.displayClientMessage(Component.literal("Зараз немає безпечної стежки для пошуку. Повернися згодом."), true);
			return;
		}
		q.pos = p.asLong();
		q.searchHint = "Шукай за останніми дворами, " + SettlementEvents.direction(p.getX() - s.center.getX(), p.getZ() - s.center.getZ()) + " від майдану.";
		q.progress = 0;
		q.target = q.type == Type.CHILD ? 0 : q.target;
		if (q.type == Type.COW)
			q.item = "";
		sp.displayClientMessage(Component.literal("§7" + where(q)), false);
	}

	/** Підказка, де шукати. */
	static String where(Quest q) {
		return q.searchHint.isEmpty() ? "Шукай за останніми дворами, де починається дика трава." : q.searchHint;
	}

	/** Корова повернулася? Дитину знайдено? */
	private static void searches(ServerLevel l, Settlement s, SettlementData data) {
		for (Quest q : s.quests) {
			if (q.taker == null || q.progress > 0 || q.pos == 0)
				continue;
			BlockPos p = BlockPos.of(q.pos);
			ServerPlayer hero = l.getServer().getPlayerList().getPlayer(q.taker);
			if (q.type == Type.COW) {
				if (q.item.isEmpty()) {
					if (!l.isPositionEntityTicking(p) || hero == null || hero.serverLevel() != l || !hero.blockPosition().closerThan(p, 70))
						continue;
					BlockPos at = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
					Cow cow = EntityType.COW.create(l);
					if (cow == null)
						continue;
					cow.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, l.random.nextFloat() * 360, 0);
					cow.setCustomName(Component.literal("Корова " + q.targetName.replace("у ", "")));
					cow.setPersistenceRequired();
					cow.addTag("olenchik_lost");
					if (!l.noCollision(cow) || !l.addFreshEntity(cow))
						continue;
					q.item = cow.getUUID().toString();
					data.changed();
					continue;
				}
				Entity cow = l.getEntity(uuid(q.item));
				Building home = s.building(q.target);
				BlockPos yard = home == null ? s.center : Village.yard(home);
				int range = home == null ? 12 : 11;
				if (cow != null && cow.isAlive() && cow.blockPosition().closerThan(yard, range)) {
					q.progress = 1;
					cow.removeTag("olenchik_lost");
					data.changed();
					if (hero != null)
						hero.displayClientMessage(Component.literal("§aКорова вдома! Поговори з господарем."), false);
				}
			} else if (q.type == Type.CHILD) {
				SettlerEntity kid = l.getEntity(uuid(q.item)) instanceof SettlerEntity se ? se : null;
				if (q.target == 0 && kid != null && l.isPositionEntityTicking(p)) {
					BlockPos at = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
					kid.setLost(at);
					q.target = 1;
					data.changed();
				}
				if (kid != null && q.target == 1 && !kid.lostChild() && l.isPositionEntityTicking(p))
					kid.setLost(l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p));
				BlockPos look = kid != null && q.target == 1 ? kid.blockPosition() : p;
				if (hero != null && hero.serverLevel() == l && kid != null && kid.isAlive() && q.target == 1 && kid.blockPosition().closerThan(p.atY(kid.getBlockY()), 12)
						&& hero.blockPosition().closerThan(look, 4)) {
					q.progress = 1;
					if (kid != null) {
						kid.setLost(null);
						kid.feel(Emotions.JOY, 400);
					}
					data.changed();
					hero.displayClientMessage(Component.literal("§aЗнайшлося! " + q.targetName + " радісно біжить додому. Повернися до родини."), false);
					l.playSound(null, look, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1F, 1.5F);
				} else if (l.getGameTime() % 40 < 5 && l.isLoaded(look))
					l.sendParticles(ParticleTypes.NOTE, look.getX() + 0.5, look.getY() + 2.2, look.getZ() + 0.5, 1, 0, 0, 0, 0);
			}
		}
	}

	static void cancelSearch(ServerLevel level, Quest q) {
		Entity entity = level.getEntity(uuid(q.item));
		if (q.type == Type.CHILD && entity instanceof SettlerEntity child)
			child.setLost(null);
		if (q.type == Type.COW && entity instanceof Cow cow) {
			cow.removeTag("olenchik_lost");
			cow.setCustomName(null);
		}
	}

	private static UUID uuid(String s) {
		try {
			return UUID.fromString(s);
		} catch (IllegalArgumentException e) {
			return new UUID(0, 0);
		}
	}

	/** Жнива: гравець зібрав стиглий урожай у селищі. Повертає true, якщо це робота на толоці (тоді не крадіжка). */
	static boolean harvest(ServerPlayer sp, Settlement s, BlockPos crop, SettlementData data) {
		for (Quest q : s.quests)
			if (q.type == Type.HARVEST && sp.getUUID().equals(q.taker)) {
				Farms.Farm farm = Farms.farm(s);
				if (q.target < 0 && !crop.closerThan(s.center, s.radius))
					continue;
				if (q.target >= 0 && (farm == null || q.target >= farm.fields.size()
						|| !farm.contains(farm.fields.get(q.target), net.minecraft.world.phys.Vec3.atCenterOf(crop))))
					continue;
				if (q.progress < q.count) {
					q.progress++;
					if (q.ready())
						VillageNet.syncJournal(sp);
					data.changed();
					if (q.progress % 8 == 0 || q.ready())
						sp.displayClientMessage(Component.literal("§7Жнива: " + q.progress + "/" + q.count + (q.ready() ? " §a— досить, час до господаря" : "")), true);
				}
				return true;
			}
		return false;
	}

	/** Справу на дошці зроблено. */
	static void questDone(ServerPlayer sp, Settlement s, Quest q, SettlementData data) {
		ServerLevel l = sp.serverLevel();
		switch (q.type) {
			case TOLOKA -> {
				Project p = Project.values()[Math.max(0, Math.min(Project.values().length - 1, q.target))];
				startProject(l, s, p, data);
				s.quests.removeIf(other -> other.type == Type.TOLOKA);
			}
			case WATCH -> s.extra.putInt("Watches", s.extra.getInt("Watches") + 1);
			case COW -> {
				Entity cow = l.getEntity(uuid(q.item));
				if (cow != null)
					cow.setCustomName(null);
				BoardQuests.give(sp, new ItemStack(Items.MILK_BUCKET));
			}
			case HARVEST -> BoardQuests.give(sp, new ItemStack(Items.BREAD, 6));
			case CHILD -> {
				BoardQuests.give(sp, new ItemStack(Items.HONEY_BOTTLE, 2));
				sp.displayClientMessage(Component.literal("§dМати плаче з радощів і обіймає тебе. Таке не забувається."), false);
			}
			case HOUSE -> giveHouse(sp, s, data);
			default -> {
			}
		}
	}

	private static void giveHouse(ServerPlayer sp, Settlement s, SettlementData data) {
		ServerLevel l = sp.serverLevel();
		int i = freePlot(l, s);
		if (i < 0) {
			sp.displayClientMessage(Component.literal("§7Не знайшлося вільної ділянки поруч. Спробуй пізніше."), false);
			return;
		}
		Building b = s.buildings.get(i);
		Growth.build(l, s.culture, b, BuildingType.HOUSE, Integer.MAX_VALUE, true);
		s.buildings.set(i, b.withType(BuildingType.HOUSE, false));
		s.populated.add(i);
		s.extra.putInt("Own" + sp.getUUID(), i);
		s.extra.putString("Owner" + i, sp.getUUID().toString());
		BlockPos door = b.local(b.pw() / 2, 1, 1);
		sp.displayClientMessage(Component.literal("§6⌂ Громада поставила тобі хату " + s.kindIn() + " " + s.name + " (" + door.getX() + ", " + door.getZ() + ")! Тепер ти тут свій."), false);
		Growth.announce(l, s, "§6Громада " + s.kindOf() + " " + s.name + " поставила хату для " + sp.getName().getString() + " — нового сусіда!");
		l.playSound(null, door, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1F, 0.8F);
		Emotions.around(l, s.square(), s.radius, Emotions.JOY, 200);
		data.changed();
	}

	/** Хата належить гравцеві? */
	@Nullable
	public static UUID owner(Settlement s, int building) {
		String u = s.extra.getString("Owner" + building);
		return u.isEmpty() ? null : uuid(u);
	}

	// ================================================================== весілля, хрестини, куми

	private static void weddings(ServerLevel l, Settlement s, SettlementData data) {
		long day = Village.day(l);
		int h = Village.hour(l);
		long wd = s.extra.getLong("WedDay");
		// заручені свої (покохалися в селі) — їхнє весілля першим: за два дні по сватанню
		if (h == 9 && s.extra.getLong("WedCheck") != day && s.extra.hasUUID("EngA") && day - s.extra.getLong("EngDay") >= 2 && (wd < day - 1 || !s.extra.contains("WedGN"))) {
			s.extra.putLong("WedCheck", day);
			Resident g = s.resident(s.extra.getUUID("EngA")), b = s.resident(s.extra.getUUID("EngB"));
			s.extra.remove("EngA");
			s.extra.remove("EngB");
			data.changed();
			if (g != null && b != null && !g.dead && !b.dead) {
				s.extra.putLong("WedDay", day + 1);
				s.extra.putInt("WedHome", g.home);
				s.extra.putString("WedGN", g.name);
				s.extra.putString("WedBN", b.name);
				s.extra.putUUID("WedG", g.uuid);
				s.extra.putUUID("WedB", b.uuid);
				s.extra.putBoolean("WedOwn", true);
				Growth.announce(l, s, "§dУ селищі " + s.name + " — сватання! " + g.name + " і " + b.name + " покохалися, тож завтра весілля!");
			}
			return;
		}
		// свої молодята: у день весілля молода переходить у хату чоловіка, тепер — подружжя
		if (wd == day && h >= 10 && s.extra.getBoolean("WedOwn") && s.extra.hasUUID("WedG")) {
			s.extra.putBoolean("WedOwn", false);
			Resident g = s.resident(s.extra.getUUID("WedG")), b = s.resident(s.extra.getUUID("WedB"));
			if (g != null && b != null) {
				s.folk.spouses.put(g.uuid, b.uuid);
				s.folk.spouses.put(b.uuid, g.uuid);
				s.folk.affect(s, g.uuid, b.uuid, 10, 15, 0, Folk.E_ENGAGED, day, true);
				if (b.home != g.home) {
					b.home = g.home;
					if (l.getEntity(b.uuid) instanceof SettlerEntity be)
						be.moveHome(g.home, 4);
				}
			}
			s.extra.putLong("WedLast", day);
			s.extra.putInt("Weddings", s.extra.getInt("Weddings") + 1);
			s.prosperity = Math.min(100, s.prosperity + 4);
			data.changed();
			Growth.announce(l, s, "§dГраються весілля " + s.kindIn() + " " + s.name + "! Музики грають, коровай уже на столі — ходіть на майдан!");
			return;
		}
		// призначити нове весілля
		if (h == 9 && s.extra.getLong("WedCheck") != day) {
			s.extra.putLong("WedCheck", day);
			data.changed();
			if ((wd < day - 1 || !s.extra.contains("WedGN")) && day - s.extra.getLong("WedLast") >= 8 && s.prosperity >= 25 && l.random.nextInt(3) == 0) {
				List<Integer> homes = new ArrayList<>();
				for (int i = 0; i < s.buildings.size(); i++)
					if ((s.buildings.get(i).type() == BuildingType.HOUSE || s.buildings.get(i).type() == BuildingType.RICH_HOUSE) && s.populated.contains(i) && owner(s, i) == null)
						homes.add(i);
				if (homes.isEmpty())
					return;
				RandomSource r = l.random;
				int home = homes.get(r.nextInt(homes.size()));
				String family = null;
				for (Resident x : s.residents)
					if (x.home == home && !x.dead && !x.child && !x.female)
						family = x.name.contains(" ") ? x.name.substring(x.name.indexOf(' ') + 1) : null;
				if (family == null)
					family = PeopleNames.family(s.culture, r);
				String g = PeopleNames.full(s.culture, PeopleNames.first(s.culture, false, r), family, false);
				String b = PeopleNames.first(s.culture, true, r);
				s.extra.putLong("WedDay", day + 2);
				s.extra.putInt("WedHome", home);
				s.extra.putString("WedGN", g);
				s.extra.putString("WedBN", b);
				s.extra.remove("WedG");
				s.extra.remove("WedB");
				Growth.announce(l, s, "§dУ селищі " + s.name + " засватали дівчину! Через два дні — весілля: " + g + " і " + b + ".");
			}
		}
		// у день весілля молодята з'являються (молодий повертається з заробітків, молода — із сусіднього села)
		if (wd == day && h >= 10 && !s.extra.hasUUID("WedG") && s.extra.contains("WedGN")) {
			int home = s.extra.getInt("WedHome");
			if (s.building(home) == null || !l.isPositionEntityTicking(Village.inside(s.building(home), s.culture)))
				return;
			RandomSource r = l.random;
			SettlerEntity g = Growth.spawnResident(l, s, home, Profession.FARMER, false, false, false, s.extra.getString("WedGN"), 2, r);
			String bride = s.extra.getString("WedBN");
			String gn = s.extra.getString("WedGN");
			String fam = gn.contains(" ") ? gn.substring(gn.indexOf(' ') + 1) : "";
			SettlerEntity b = Growth.spawnResident(l, s, home, Profession.WEAVER, true, false, false, fam.isEmpty() ? bride : PeopleNames.full(s.culture, bride, fam, true), 3, r);
			if (g != null)
				s.extra.putUUID("WedG", g.getUUID());
			if (b != null)
				s.extra.putUUID("WedB", b.getUUID());
			s.extra.putLong("WedLast", day);
			s.extra.putInt("Weddings", s.extra.getInt("Weddings") + 1);
			s.prosperity = Math.min(100, s.prosperity + 4);
			data.changed();
			Growth.announce(l, s, "§dГраються весілля " + s.kindIn() + " " + s.name + "! Музики грають, коровай уже на столі — ходіть на майдан!");
		}
	}

	/** Сьогодні весільні гуляння (з полудня до ночі)? */
	public static boolean weddingNow(net.minecraft.world.level.Level l, Settlement s) {
		int h = Village.hour(l);
		return s.extra.getLong("WedDay") == Village.day(l) && s.extra.hasUUID("WedG") && h >= 12 && h < 22;
	}

	public static boolean newlywed(Settlement s, UUID u) {
		return s.extra.hasUUID("WedG") && s.extra.getUUID("WedG").equals(u) || s.extra.hasUUID("WedB") && s.extra.getUUID("WedB").equals(u);
	}

	/** Особливий подарунок: молодятам на весіллі або батькам немовляти (стаєш кумом). Повертає текст або null. */
	@Nullable
	static String gift(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data) {
		ServerLevel l = sp.serverLevel();
		long day = Village.day(l);
		if (newlywed(s, e.getUUID()) && s.extra.getLong("WedDay") == day && !s.extra.getBoolean("WedGift" + sp.getUUID())) {
			s.extra.putBoolean("WedGift" + sp.getUUID(), true);
			int rep = s.addRep(sp.getUUID(), 10);
			BoardQuests.give(sp, new ItemStack(Items.BREAD, 3));
			data.changed();
			return "Дякуємо за дарунок, добра людино! Ось тобі шматок короваю — щоб і в тебе все гаразд було! §8(+10, " + rep + ")";
		}
		Resident r = s.resident(e.getUUID());
		if (r != null && !r.child && r.home == s.christenHome && day - s.christenDay <= 3 && !s.extra.contains("Kum" + r.home + "_" + s.christenDay)) {
			int rep0 = s.rep(sp.getUUID());
			if (rep0 >= 40) {
				s.extra.putString("Kum" + r.home + "_" + s.christenDay, sp.getUUID().toString());
				s.extra.putInt("Kums" + sp.getUUID(), s.extra.getInt("Kums" + sp.getUUID()) + 1);
				int rep = s.addRep(sp.getUUID(), 15);
				data.changed();
				Growth.announce(l, s, "§d" + sp.getName().getString() + " тепер " + (s.culture.ukrainian ? "кум" : "названий родич") + " родини " + r.name + "!");
				return "Будь же кумом нашій дитині! Тепер ти нам рідний — у радості й у біді. §8(+15, " + rep + ")";
			}
		}
		return null;
	}

	// ================================================================== гостина, запрошення

	/** Гравець прокинувся в селищі. */
	static void wokeUp(ServerPlayer sp, SettlementData data) {
		Settlement s = data.at(sp.blockPosition());
		if (s == null)
			return;
		int i = s.buildingAt(sp.blockPosition());
		if (i < 0 || !Village.isHouse(s.buildings.get(i).type()))
			return;
		long day = Village.day(sp.level());
		String key = "Stay" + sp.getUUID();
		if (s.extra.getLong(key) == day + 1)
			return;
		s.extra.putLong(key, day + 1);
		data.changed();
		UUID own = owner(s, i);
		if (sp.getUUID().equals(own)) {
			sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 0));
			sp.displayClientMessage(Component.literal("§aВдома й стіни помагають. Сусідка занесла тобі гарячих пиріжків."), false);
			BoardQuests.give(sp, new ItemStack(Items.PUMPKIN_PIE, 2));
			return;
		}
		int rep = s.rep(sp.getUUID());
		if (rep >= 30) {
			sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 0));
			sp.addEffect(new MobEffectInstance(MobEffects.SATURATION, 20, 0));
			BoardQuests.give(sp, new ItemStack(Items.BREAD, 2));
			sp.displayClientMessage(Component.literal("§aГосподарі пустили тебе переночувати й нагодували сніданком. Добрі люди!"), false);
		} else if (rep < 0) {
			rep = s.addRep(sp.getUUID(), -5);
			Emotions.around(sp.serverLevel(), sp.blockPosition(), 10, Emotions.ANGER, 200);
			sp.displayClientMessage(Component.literal("§cГосподарі обурені: чужинець спав у їхній хаті! §7(" + rep + ")"), false);
		}
	}

	/** Зранку — запрошення на свято, весілля чи ярмарок тим, кого громада шанує. */
	private static void invitations(ServerLevel l, Settlement s, SettlementData data) {
		long day = Village.day(l);
		if (Village.hour(l) != 8 || s.extra.getLong("InvDay") == day)
			return;
		s.extra.putLong("InvDay", day);
		data.changed();
		String what = null;
		long wd = s.extra.getLong("WedDay");
		if (s.extra.contains("WedGN") && (wd == day || wd == day + 1))
			what = "на весілля " + s.extra.getString("WedGN") + " і " + s.extra.getString("WedBN") + (wd == day ? " — сьогодні" : " — завтра");
		else {
			Festivals f = Festivals.today(l, s.culture);
			if (f != null)
				what = "на свято — " + f.title;
			else if (fairDay(l, s))
				what = "на ярмарок — сьогодні до обіду";
			else if (s.christenDay == day - 1 && s.christenHome >= 0)
				what = "на хрестини — шукають кумів";
		}
		if (what == null)
			return;
		for (ServerPlayer sp : l.players())
			if (s.rep(sp.getUUID()) >= 50 && !sp.blockPosition().closerThan(s.center, s.radius))
				sp.displayClientMessage(Component.literal("§d✉ Громада " + s.kindOf() + " " + s.name + " запрошує тебе " + what + "!"), false);
	}

	static int kums(Settlement s, Player p) {
		return s.extra.getInt("Kums" + p.getUUID());
	}

	static ListTag list(CompoundTag t, String k) {
		return t.getList(k, Tag.TAG_COMPOUND);
	}
}
