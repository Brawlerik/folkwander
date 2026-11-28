package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;

final class WaysideTrees {
	private WaysideTrees() {}

	static void build(Builder b, CompoundTag data, WaysideSites.Site site) {
		Block log = switch (site) {
			case HERMIT_TREE -> SPRUCE_LOG;
			case DOUBLE_HOME, TINY_TREE -> OAK_LOG;
			case HOLLOW_TREE -> STRIPPED_OAK_LOG;
			case THIEVES_TREE -> BIRCH_LOG;
			default -> DARK_OAK_LOG;
		};
		Block leaf = switch (site) {
			case HERMIT_TREE -> SPRUCE_LEAVES;
			case THIEVES_TREE -> BIRCH_LEAVES;
			case TINY_TREE -> AZALEA_LEAVES;
			case LIVING_TREE -> DARK_OAK_LEAVES;
			default -> OAK_LEAVES;
		};
		int trunk = switch (site) {
			case HOLLOW_TREE -> 11;
			case HERMIT_TREE, THIEVES_TREE -> 18;
			default -> 15;
		};
		int radius = site == WaysideSites.Site.TINY_TREE ? 4 : site == WaysideSites.Site.HOLLOW_TREE ? 2 : 3;
		BlockState bark = log.defaultBlockState();
		BlockState leaves = leaf.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
		for (int x = -radius; x <= radius; x++) {
			for (int z = -3; z <= 3; z++) {
				if (Math.abs(x) + Math.abs(z) > radius + 2)
					continue;
				b.foundation(x, -1, z, ROOTED_DIRT.defaultBlockState());
				b.set(x, 0, z, DARK_OAK_PLANKS.defaultBlockState());
				if (Math.abs(x) == radius || Math.abs(z) == 3 || Math.abs(x) + Math.abs(z) == radius + 2)
					b.fill(x, 1, z, x, site == WaysideSites.Site.TINY_TREE ? 10 : 8, z, bark);
				else
					b.air(x, 1, z, x, 10, z);
				b.set(x, site == WaysideSites.Site.TINY_TREE ? 11 : 9, z, bark);
			}
		}
		int style = site == WaysideSites.Site.HERMIT_TREE ? GreatTree.CONIFER : site == WaysideSites.Site.HOLLOW_TREE ? GreatTree.DEAD : GreatTree.BROAD;
		int reach = site == WaysideSites.Site.HOLLOW_TREE ? 6 : site == WaysideSites.Site.HERMIT_TREE ? 6 : site == WaysideSites.Site.THIEVES_TREE ? 7 : 10;
		GreatTree.crown(b, bark, leaves, 10, trunk, b.world(0, 0, 0).asLong() ^ site.ordinal() * 0x5DEECE66DL, reach, style);
		// корені-підпори біля основи, щоб стовбур «стояв» на землі, а не стовпом
		for (int[] c : new int[][] {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
			int x = c[0] * (radius + 1), z = c[1] * 3;
			b.foundation(x, -1, z, ROOTED_DIRT.defaultBlockState());
			b.fill(x, 0, z, x, 2, z, bark);
			b.set(x + c[0], 0, z, bark);
		}
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			int dx = dir.getStepX(), dz = dir.getStepZ();
			for (int d = dir.getAxis() == Axis.X ? radius : 3; d <= 6; d++) {
				b.foundation(d * dx, -1, d * dz, ROOTED_DIRT.defaultBlockState());
				b.set(d * dx, 0, d * dz, Builder.axis(bark, dir.getAxis()));
				if (d <= 4 && dir != NORTH)
					b.set(d * dx, 1, d * dz, Builder.axis(bark, dir.getAxis()));
			}
		}
		if (site == WaysideSites.Site.HOLLOW_TREE) {
			b.fill(-1, 10, 0, -1, 14, 0, bark);
			b.fill(1, 10, 0, 1, 12, 0, bark);
			b.set(-2, 9, 2, HANGING_ROOTS.defaultBlockState());
		}
		switch (site) {
			case HERMIT_TREE -> {
				front(b);
				furnish(b, 0, -1);
				b.fill(-2, 1, 1, -2, 14, 1, COBBLESTONE.defaultBlockState());
				b.set(-2, 1, 0, Builder.facing(SMOKER.defaultBlockState(), EAST));
				b.set(2, 1, -5, WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
				b.set(2, 0, -5, MOSSY_COBBLESTONE.defaultBlockState());
				WaysideResidents.add(b, data, "hermit", "Відлюдник Клим", 1, 1, 0, 2, 1, -5);
			}
			case DOUBLE_HOME -> {
				front(b);
				b.door(0, 1, 3, SPRUCE_DOOR.defaultBlockState(), SOUTH);
				b.fill(-2, 1, 0, 2, 4, 0, OAK_PLANKS.defaultBlockState());
				b.door(0, 1, 0, SPRUCE_DOOR.defaultBlockState(), NORTH);
				furnish(b, 0, -1);
				furnish(b, 0, 1);
				WaysideResidents.add(b, data, "brother", "Тесля Олекса", 0, 1, -2, 1, 1, -5);
				WaysideResidents.add(b, data, "sister", "Ганна", 0, 1, 2, 1, 1, 5);
			}
			case HOLLOW_TREE -> {
				b.air(-1, 1, -3, 1, 4, -3);
				b.set(-2, 3, -3, VINE.defaultBlockState().setValue(BlockStateProperties.SOUTH, true));
				b.set(1, 3, 1, HAY_BLOCK.defaultBlockState());
				b.set(1, 4, 1, COBWEB.defaultBlockState());
				if ((data.getLong("At") & 3) == 0)
					WaysideWells.cache(b, -1, 1, 2, new ItemStack(Items.FEATHER, 5), new ItemStack(Items.STRING, 3));
				if (b.level instanceof ServerLevel level) {
					var fox = EntityType.FOX.create(level);
					if (fox != null) {
						fox.moveTo(b.world(0, 1, 0), 0, 0);
						level.addFreshEntity(fox);
					}
				}
			}
			case THIEVES_TREE -> {
				b.air(0, 1, 3, 0, 2, 3);
				b.set(0, 1, 3, Builder.facing(SPRUCE_TRAPDOOR.defaultBlockState(), SOUTH).setValue(BlockStateProperties.OPEN, true));
				floor(b, 5, radius);
				ladder(b, -2, 1, 6);
				WaysideWells.cache(b, -2, 6, -1, new ItemStack(Economy.silver, 3), new ItemStack(Items.IRON_AXE));
				b.set(0, 1, 2, STONE_PRESSURE_PLATE.defaultBlockState());
				b.set(1, 1, 2, COBWEB.defaultBlockState());
				data.putLong("Trap", b.world(0, 1, 2).asLong());
			}
			case TINY_TREE -> {
				front(b);
				for (int y : new int[] {4, 7}) {
					floor(b, y, radius);
					b.set(-2, y + 1, -3, YELLOW_STAINED_GLASS_PANE.defaultBlockState());
					b.set(2, y + 1, -3, ORANGE_STAINED_GLASS_PANE.defaultBlockState());
					b.set(3, y + 1, 0, FLOWER_POT.defaultBlockState());
					b.set(-3, y + 1, 0, BARREL.defaultBlockState());
				}
				ladder(b, -2, 1, 9);
				b.set(-2, 1, -2, CRAFTING_TABLE.defaultBlockState());
				WaysideResidents.add(b, data, "tiny1", "Горішок", 1, 1, -1, 2, 1, -4);
				WaysideResidents.add(b, data, "tiny2", "Мохинка", 1, 5, 1, 0, 5, -2);
				WaysideResidents.add(b, data, "tiny3", "Листочок", 1, 8, 0, 0, 8, -1);
			}
			case LIVING_TREE -> {
				for (int x : new int[] {-1, 1})
					b.set(x, 4, -3, SHROOMLIGHT.defaultBlockState());
				b.set(0, 3, -4, SPRUCE_FENCE.defaultBlockState());
				data.putLong("Control", b.world(0, 3, -4).asLong());
				for (int z = -6; z <= -4; z++) {
					b.set(0, 0, z, ROOTED_DIRT.defaultBlockState());
					b.set(-1, 1, z, MANGROVE_ROOTS.defaultBlockState());
				}
				WaysideWells.cache(b, 1, 1, 1, new ItemStack(Items.MOSS_BLOCK, 3), new ItemStack(Items.HONEY_BOTTLE));
			}
			default -> throw new IllegalArgumentException(site.id);
		}
	}

	private static void front(Builder b) {
		b.door(0, 1, -3, SPRUCE_DOOR.defaultBlockState(), NORTH);
		b.set(1, 2, -3, YELLOW_STAINED_GLASS_PANE.defaultBlockState());
		b.set(0, 0, -4, ROOTED_DIRT.defaultBlockState());
		b.set(0, 0, -5, COARSE_DIRT.defaultBlockState());
	}

	private static void furnish(Builder b, int y, int side) {
		b.set(2, y + 1, side, BARREL.defaultBlockState());
		b.set(1, y + 1, side, CRAFTING_TABLE.defaultBlockState());
		b.set(2, y + 2, side, LANTERN.defaultBlockState());
		b.bed(-2, y + 1, side, BROWN_BED.defaultBlockState(), side < 0 ? NORTH : SOUTH);
	}

	private static void floor(Builder b, int y, int r) {
		b.fill(-r + 1, y, -2, r - 1, y, 2, DARK_OAK_PLANKS.defaultBlockState());
	}

	private static void ladder(Builder b, int x, int low, int high) {
		b.fill(x, low, 2, x, high, 2, DARK_OAK_LOG.defaultBlockState());
		b.fill(x, low, 1, x, high, 1, Builder.facing(LADDER.defaultBlockState(), NORTH));
	}

	private static void lobe(Builder b, int cx, int cy, int cz, int r, BlockState leaves) {
		for (int dx = -r; dx <= r; dx++)
			for (int dz = -r; dz <= r; dz++)
				for (int dy = -2; dy <= 3; dy++)
					if (dx * dx + dz * dz + dy * dy * 2 <= r * r && b.inChunk(cx + dx, cy + dy, cz + dz)
							&& b.get(cx + dx, cy + dy, cz + dz).isAir())
						b.set(cx + dx, cy + dy, cz + dz, leaves);
	}

	static void use(ServerPlayer player, CompoundTag data, BlockPos control) {
		var level = player.serverLevel();
		var at = BlockPos.of(data.getLong("At"));
		var kind = WaysideSites.Site.LIVING_TREE;
		if (data.getBoolean("Awake")) {
			WaysideWells.say(player, kind, "Ходи, як ходив. Лише корінців не ламай.");
			return;
		}
		ForestStory.show(player, null, kind.title, "Хто це дихає під моїми гілками? Якщо є що сказати, говори тихіше.", List.of(
				new ForestStory.Opt("Привітатися і спитати, що в дуплі", () -> {
					if (!WaysideWells.near(player, control) || data.getBoolean("Awake"))
						return;
					var dark = DARK_OAK_LOG.defaultBlockState();
					BlockPos foot = at.offset(0, 1, -3);
					var hand = at.offset(-2, 4, -4);
					if (!level.getBlockState(foot).equals(dark) || !level.getBlockState(foot.above()).equals(dark)
							|| !level.isEmptyBlock(hand) || !level.isEmptyBlock(hand.above()))
						return;
					level.setBlockAndUpdate(foot, AIR.defaultBlockState());
					level.setBlockAndUpdate(foot.above(), AIR.defaultBlockState());
					level.setBlockAndUpdate(hand, dark);
					level.setBlockAndUpdate(hand.above(), dark);
					level.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, control.getX() + .5, control.getY(), control.getZ(), 35, 1.1, .7, 1.1, .02);
					level.playSound(null, control, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1, .43F);
					data.putBoolean("Awake", true);
					SettlementData.get(level).changed();
					WaysideWells.say(player, kind, "О, так краще. Я підняв гілку. Можеш глянути, що вітер заніс у порожнину.");
				}), ForestStory.bye("Залишити дерево в спокої.")));
	}
}
