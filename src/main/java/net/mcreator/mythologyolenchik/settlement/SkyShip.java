package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.ArrayList;
import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.mcreator.mythologyolenchik.quest.Adventurer;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.sky.AirShipEntity;
import net.mcreator.mythologyolenchik.tool.GnomeWedge;
import net.mcreator.mythologyolenchik.tool.SpiderLine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Летючий корабель (Квестова біблія, K0–K5). Майстерня в лісі з напіврозібраним кораблем; після кожної пригоди
 * корабель у майстерні фізично добудовується (п'ять видимих станів). Пригоди — окремі сюжетні споруди з механізмами
 * спільного рушія (Treasures): повалений дуб із залізними стяжками, гномське селище з шахтним підйомником і кузнею,
 * майстерня ткача й Павуча прірва, буревійний млин, обсерваторія. Імена майстрів і слова — ігрова версія.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class SkyShip {
	static final WaysideSites.Site YARD = WaysideSites.Site.SHIP_YARD, OAK = WaysideSites.Site.FALLEN_OAK, GNOMES = WaysideSites.Site.GNOME_VILLAGE,
			MINE = WaysideSites.Site.GNOME_MINE, WEAVER = WaysideSites.Site.WEAVER_HOUSE, ABYSS = WaysideSites.Site.SPIDER_ABYSS,
			MILL = WaysideSites.Site.STORM_MILL, OBS = WaysideSites.Site.OBSERVATORY;

	private SkyShip() {
	}

	static void wire() {
		Story.BUILDERS.put(YARD.id, SkyShip::yard);
		Story.BUILDERS.put(OAK.id, SkyShip::oak);
		Story.BUILDERS.put(GNOMES.id, SkyShip::gnomes);
		Story.BUILDERS.put(MINE.id, SkyShip::mine);
		Story.BUILDERS.put(WEAVER.id, SkyShip::weaver);
		Story.BUILDERS.put(ABYSS.id, SkyShip::abyss);
		Story.BUILDERS.put(MILL.id, SkyShip::mill);
		Story.BUILDERS.put(OBS.id, SkyShip::observatory);
		Story.TALKERS.put("ship", SkyShip::talkMaster);
		Story.TALKERS.put("gnome", SkyShip::talkGnome);
		Story.TALKERS.put("weaver", SkyShip::talkWeaver);
		Story.TALKERS.put("traveler", SkyShip::talkTraveler);
		Story.SOLVED.put(OAK.id, (l, s, p) -> Story.step(p, Quest.SHIP_K1, 3, null));
		Story.SOLVED.put(MINE.id, SkyShip::minersFree);
		Story.SOLVED.put(GNOMES.id, (l, s, p) -> Story.step(p, Quest.SHIP_K2, 4, null));
		Story.SOLVED.put(ABYSS.id, SkyShip::nestCut);
		Story.SOLVED.put(MILL.id, SkyShip::storm);
		Story.SOLVED.put(OBS.id, (l, s, p) -> {
			Story.step(p, Quest.SHIP_K5, 3, null);
			BlockPos c = BlockPos.of(s.getLong("At"));
			for (int y = 2; y < 14; y++)
				if (l.getBlockState(c.above(y)).isAir())
					l.setBlock(c.above(y), END_ROD.defaultBlockState(), 3);
		});
		Story.STEPPED.put(MINE.id, (l, s, step, p) -> {
			if (step == 2)
				Story.step(p, Quest.SHIP_K2, 2, null);
		});
		Story.STEPPED.put(MILL.id, (l, s, step, p) -> {
			if (step == 3)
				Story.step(p, Quest.SHIP_K4, 2, null);
		});
		Story.STEPPED.put(OBS.id, (l, s, step, p) -> {
			if (step == 3)
				Story.step(p, Quest.SHIP_K5, 2, null);
		});
		Story.WATCHERS.add(SkyShip::watch);
		Story.SERVICES.add(new Story.Service() {
			@Override
			public void options(ServerPlayer sp, SettlerEntity e, SettlementData.Settlement s, net.minecraft.nbt.ListTag opts) {
				if (e.profession() == Profession.WEAVER && Quests.isActive(sp, Quest.SHIP_K3) && Quests.step(sp, Quest.SHIP_K3) == 0)
					Services.opt(opts, "Спитати про вітрила для летючого корабля", 300);
			}

			@Override
			public boolean action(ServerPlayer sp, SettlerEntity e, int a) {
				if (a != 300)
					return false;
				if (e.profession() != Profession.WEAVER || !Quests.isActive(sp, Quest.SHIP_K3))
					return true;
				BlockPos w = Story.anchor(sp.serverLevel(), WEAVER, sp.blockPosition(), 250, 520,
						b -> !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_RIVER) && !b.is(BiomeTags.IS_MOUNTAIN));
				Story.step(sp, Quest.SHIP_K3, 1, w);
				Dialogue.open(sp, e, "Вітрила, що несуть корабель у небо? Ой, мої кросна такої нитки не подужають — порвуть основу на першому ж ряду. "
						+ "Є один старий майстер-ткач, Лукаш, живе осторонь, за " + Math.round(Math.sqrt(w.distSqr(sp.blockPosition()))) + " кроків звідси. Він тче з того, з чого ми й не пробували. Скажи, що від мене.");
				return true;
			}
		});
	}

	// ================================================================ корабель: п'ять станів

	public record Piece(int x, int y, int z, BlockState state) {
	}

	/** Корабель у локальних координатах: ніс — +z, кіль — y 0. Стан 0 — кістяк, 5 — повний. */
	public static List<Piece> ship(int stage) {
		List<Piece> out = new ArrayList<>();
		BlockState keel = Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Z), plank = SPRUCE_PLANKS.defaultBlockState(),
				deck = DARK_OAK_PLANKS.defaultBlockState(), rail = SPRUCE_FENCE.defaultBlockState();
		for (int z = -6; z <= 7; z++)
			out.add(new Piece(0, 0, z, keel));
		if (stage == 0) {
			for (int z : new int[] {-5, -2, 1, 4})
				for (int y = 1; y <= 3; y++) {
					out.add(new Piece(-2, y, z, rail));
					out.add(new Piece(2, y, z, rail));
				}
			out.add(new Piece(0, 1, 7, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y)));
			return out;
		}
		for (int z = -6; z <= 6; z++)
			for (int x = -1; x <= 1; x++)
				if (x != 0)
					out.add(new Piece(x, 1, z, plank));
		for (int z = -6; z <= 6; z++)
			out.add(new Piece(0, 1, z, plank));
		for (int z = -5; z <= 5; z++) {
			out.add(new Piece(-2, 2, z, plank));
			out.add(new Piece(2, 2, z, plank));
		}
		for (int x = -1; x <= 1; x++) {
			out.add(new Piece(x, 2, -6, plank));
			out.add(new Piece(x, 2, 6, plank));
		}
		for (int z = -5; z <= 5; z++)
			for (int x = -2; x <= 2; x++)
				out.add(new Piece(x, 3, z, deck));
		for (int x = -1; x <= 1; x++) {
			out.add(new Piece(x, 3, -6, deck));
			out.add(new Piece(x, 3, 6, deck));
		}
		out.add(new Piece(0, 2, 7, plank));
		out.add(new Piece(0, 3, 7, Builder.stairs(SPRUCE_STAIRS.defaultBlockState(), Direction.NORTH, false)));
		for (int z = -5; z <= 5; z++) {
			out.add(new Piece(-2, 4, z, rail));
			out.add(new Piece(2, 4, z, rail));
		}
		if (stage >= 2) {
			// зоряна бронза: кріплення на носі й кормі, штурвал
			out.add(new Piece(0, 4, 7, LIGHTNING_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH)));
			out.add(new Piece(-1, 2, -7, CUT_COPPER.defaultBlockState()));
			out.add(new Piece(1, 2, -7, CUT_COPPER.defaultBlockState()));
			out.add(new Piece(0, 2, -7, WAXED_CUT_COPPER.defaultBlockState()));
			out.add(new Piece(0, 4, -4, DARK_OAK_FENCE.defaultBlockState()));
			out.add(new Piece(0, 5, -4, SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.SOUTH)));
		}
		if (stage >= 3) {
			BlockState mast = Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y);
			for (int y = 4; y <= 12; y++)
				out.add(new Piece(0, y, 1, mast));
			for (int y = 4; y <= 9; y++)
				out.add(new Piece(0, y, 5, mast));
			for (int x = -3; x <= 3; x++) {
				out.add(new Piece(x, 11, 1, x == 0 ? mast : rail));
				out.add(new Piece(x, 6, 1, x == 0 ? mast : rail));
			}
			for (int x = -2; x <= 2; x++)
				if (x != 0) {
					for (int y = 7; y <= 10; y++)
						out.add(new Piece(x, y, 1, WHITE_WOOL.defaultBlockState()));
					for (int y = 6; y <= 8; y++)
						out.add(new Piece(x, y, 5, x == -2 || x == 2 ? AIR.defaultBlockState() : WHITE_WOOL.defaultBlockState()));
				}
		}
		if (stage >= 4) {
			out.add(new Piece(0, 4, -6, LODESTONE.defaultBlockState()));
			out.add(new Piece(0, 5, -6, LIGHTNING_ROD.defaultBlockState()));
			out.add(new Piece(0, 13, 1, LIGHTNING_ROD.defaultBlockState()));
		}
		if (stage >= 5) {
			out.add(new Piece(1, 4, -4, AMETHYST_CLUSTER.defaultBlockState()));
			out.add(new Piece(-1, 4, -4, END_ROD.defaultBlockState()));
		}
		out.removeIf(p -> p.state.isAir());
		return out;
	}

	public static final int SHIP_Y = 3;

	private static void placeShip(Builder b, int stage) {
		for (Piece p : ship(stage))
			b.set(p.x, SHIP_Y + p.y, p.z, p.state);
	}

	/** Оновити корабель у майстерні до нового стану (блоки ставляться у світ поверх старих). */
	static void upgrade(ServerLevel level, int stage) {
		CompoundTag s = Story.state(level, YARD);
		if (s == null || s.getInt("Stage") >= stage || s.getBoolean("Departed"))
			return;
		s.putInt("Stage", stage);
		SettlementData.get(level).changed();
		BlockPos at = BlockPos.of(s.getLong("At"));
		Builder b = new Builder(level, new BoundingBox(at.getX() - 30, at.getY() - 10, at.getZ() - 30, at.getX() + 30, at.getY() + 40, at.getZ() + 30), at, Direction.NORTH);
		if (stage == 1)
			for (int x = -2; x <= 2; x++)
				for (int z = -6; z <= 7; z++)
					for (int y = 1; y <= 4; y++)
						if (x != 0 || y > 0)
							b.set(x, SHIP_Y + y, z, AIR.defaultBlockState());
		placeShip(b, stage);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + .5, at.getY() + SHIP_Y + 4, at.getZ() + .5, 40, 3, 2, 5, 0);
		level.playSound(null, at, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .6F, .8F);
	}

	// ================================================================ K0: майстерня

	private static void yard(Builder b, CompoundTag state) {
		BlockState ground = PODZOL.defaultBlockState();
		for (int x = -14; x <= 14; x++)
			for (int z = -12; z <= 14; z++) {
				b.foundation(x, 0, z, Math.abs(x) <= 9 && Math.abs(z) <= 11 ? COARSE_DIRT.defaultBlockState() : ground);
				b.clearNatural(x, 1, 22, z);
			}
		// навіс над кораблем: стовпи й двосхилий дах
		BlockState post = Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y);
		for (int x : new int[] {-5, 5})
			for (int z : new int[] {-9, -3, 3, 9}) {
				for (int y = 1; y <= 15; y++)
					b.set(x, y, z, post);
			}
		for (int z = -10; z <= 10; z++)
			for (int x = -6; x <= 6; x++) {
				int y = 16 + (6 - Math.abs(x)) / 2;
				b.set(x, y, z, Math.abs(x) % 2 == 0 ? Builder.slab(SPRUCE_SLAB.defaultBlockState(), false) : SPRUCE_PLANKS.defaultBlockState());
			}
		// козли під кіль
		for (int z : new int[] {-5, -1, 3, 6})
			for (int y = 1; y <= SHIP_Y - 1; y++) {
				b.set(-1, y, z, SPRUCE_FENCE.defaultBlockState());
				b.set(1, y, z, SPRUCE_FENCE.defaultBlockState());
			}
		for (int z : new int[] {-5, -1, 3, 6})
			b.fill(-1, SHIP_Y - 1 + 1 - 1, z, 1, SHIP_Y - 1, z, Builder.slab(SPRUCE_SLAB.defaultBlockState(), true));
		placeShip(b, 0);
		state.putInt("Stage", 0);
		state.putLong("Ship", b.world(0, SHIP_Y, 0).asLong());
		state.putLong("Helm", b.world(0, SHIP_Y + 4, -4).asLong());
		// хата майстра (схід)
		for (int x = 9; x <= 14; x++)
			for (int z = -6; z <= 0; z++) {
				boolean edge = x == 9 || x == 14 || z == -6 || z == 0;
				b.set(x, 1, z, SPRUCE_PLANKS.defaultBlockState());
				for (int y = 2; y <= 4; y++)
					b.set(x, y, z, edge ? (x == 9 || x == 14) && (z == -6 || z == 0) ? post : SPRUCE_PLANKS.defaultBlockState() : AIR.defaultBlockState());
				b.set(x, 5, z, Builder.slab(SPRUCE_SLAB.defaultBlockState(), false));
			}
		b.air(9, 2, -3, 9, 3, -3);
		b.set(9, 2, -3, SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
		b.set(9, 3, -3, SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST)
				.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
		b.set(9, 3, -1, GLASS_PANE.defaultBlockState());
		b.set(14, 3, -3, GLASS_PANE.defaultBlockState());
		b.set(13, 2, -5, CRAFTING_TABLE.defaultBlockState());
		b.set(12, 2, -5, CARTOGRAPHY_TABLE.defaultBlockState());
		b.set(13, 2, -1, RED_BED.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		b.set(13, 2, -2, RED_BED.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
				.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
		b.set(11, 4, -3, LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// верстаки й стоси дошок довкола корабля
		b.set(-8, 1, -2, CRAFTING_TABLE.defaultBlockState());
		b.set(-8, 1, 0, GRINDSTONE.defaultBlockState());
		b.set(-8, 1, 2, ANVIL.defaultBlockState());
		b.fill(-9, 1, 5, -7, 2, 7, Builder.axis(STRIPPED_OAK_LOG.defaultBlockState(), Direction.Axis.Z));
		b.set(7, 1, 8, BARREL.defaultBlockState());
		b.set(7, 1, 9, LOOM.defaultBlockState());
		b.set(-7, 1, -8, CAMPFIRE.defaultBlockState());
		Story.actor(b, "ship_master", "Майстер Северин", Profession.CARPENTER, false, true, -4, 1, -6);
		state.putString("Hint", "Під навісом — кістяк корабля з кілем і ребрами. Хто ж будує судно так далеко від води?");
		Treasures.boxAt(b, state, -15, -2, -13, 15, 22, 15);
		state.putBoolean("Free", true);
	}

	// ================================================================ K1: повалений дуб у Лісі Господаря

	private static void oak(Builder b, CompoundTag state) {
		for (int x = -14; x <= 14; x++)
			for (int z = -9; z <= 9; z++)
				b.clearNatural(x, 1, 10, z);
		BlockState log = Builder.axis(DARK_OAK_LOG.defaultBlockState(), Direction.Axis.X);
		for (int x = -10; x <= 8; x++)
			for (int y = 1; y <= 3; y++)
				for (int z = -1; z <= 1; z++)
					if (Math.abs(z) + Math.abs(y - 2) < 2 || x > -6)
						b.set(x, y, z, log);
		for (int x = -3; x <= -1; x++)
			b.set(x, 2, 0, Builder.axis(STRIPPED_OAK_LOG.defaultBlockState(), Direction.Axis.X));
		b.set(-3, 2, -1, STRIPPED_OAK_WOOD.defaultBlockState());
		b.set(-2, 2, -1, STRIPPED_OAK_WOOD.defaultBlockState());
		state.putLong("Core", b.world(-2, 2, -1).asLong());
		// живі корені на комлі
		for (int i = 0; i < 40; i++) {
			int x = 9 + i % 4, y = 1 + (i * 7) % 5, z = -3 + (i * 5) % 7;
			b.set(x, y, z, i % 3 == 0 ? ROOTED_DIRT.defaultBlockState() : MANGROVE_ROOTS.defaultBlockState());
		}
		for (int z = -4; z <= 4; z++)
			b.set(12, 0, z, ROOTED_DIRT.defaultBlockState());
		// гілки й листя
		for (int z = -4; z <= 4; z++)
			for (int y = 1; y <= 4; y++)
				if ((z + y) % 2 == 0)
					b.set(-11 - Math.abs(z) / 2, y, z, DARK_OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
		// три залізні стяжки з воротами
		int k = 0;
		for (int x : new int[] {-6, -1, 4}) {
			b.set(x, 1, 2, CHAIN.defaultBlockState());
			b.set(x, 2, 2, CHAIN.defaultBlockState());
			b.set(x, 3, 2, CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Z));
			b.set(x, 0, 2, POLISHED_ANDESITE.defaultBlockState());
			b.set(x, 1, 4, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
			b.set(x, 2, 4, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
			b.set(x, 2, 5, Treasures.leverAt(Direction.SOUTH));
			Treasures.recvGroup(b, state, x, 2, 5, k, 0, "use");
			Treasures.recvGroup(b, state, x, 2, 2, k, 0, "shift2");
			Treasures.recvGroup(b, state, x, 1, 2, k, 0, "shift2");
			Treasures.addTo(state, "Gates" + k, b.world(x, 1, 2));
			Treasures.addTo(state, "Gates" + k, b.world(x, 2, 2));
			Treasures.addTo(state, "Gates" + k, b.world(x, 3, 2));
			k++;
		}
		// тліюче вугілля табору рубаків
		for (int[] f : new int[][] {{-8, -4}, {0, -5}, {6, -4}}) {
			b.set(f[0], 0, f[1], COAL_BLOCK.defaultBlockState());
			b.set(f[0], 1, f[1], CAMPFIRE.defaultBlockState());
			Treasures.addTo(state, "Fires", b.world(f[0], 1, f[1]));
		}
		// покинутий табір: намет, сокири, колоди
		for (int z = -8; z <= -6; z++) {
			b.set(-4, 1, z, BROWN_WOOL.defaultBlockState());
			b.set(-2, 1, z, BROWN_WOOL.defaultBlockState());
			b.set(-3, 2, z, BROWN_WOOL.defaultBlockState());
		}
		b.fill(2, 1, -8, 4, 1, -8, Builder.axis(OAK_LOG.defaultBlockState(), Direction.Axis.X));
		b.set(-6, 1, -7, BARREL.defaultBlockState());
		if (b.level.getBlockEntity(b.world(-6, 1, -7)) instanceof net.minecraft.world.Container c) {
			c.setItem(0, new ItemStack(Items.IRON_AXE));
			c.setItem(4, new ItemStack(Items.CHARCOAL, 7));
			c.setItem(8, new ItemStack(Items.WATER_BUCKET));
		}
		state.putBoolean("AnyOrder", true);
		state.putString("Quest", "ship_k1:1");
		state.putBoolean("Free", true);
		state.putString("Msg", "Остання стяжка впала — корені повільно розтискаються.");
		state.putString("Hint", "Повалений велетень. Корені досі живі й чіпляються за землю, а стовбур обмотано іржавими стяжками.");
		Treasures.boxAt(b, state, -15, -2, -10, 15, 10, 10);
	}

	// ================================================================ K2: гномське селище й шахта

	private static void gnomes(Builder b, CompoundTag state) {
		BlockState rock = DEEPSLATE_BRICKS.defaultBlockState(), floor = POLISHED_DEEPSLATE.defaultBlockState();
		// три тераси, врізані в схил (кожна вище й північніше)
		for (int t = 0; t < 3; t++) {
			int y0 = t * 5, z1 = 10 - t * 8, z2 = z1 - 7;
			for (int x = -18; x <= 18; x++)
				for (int z = z2; z <= z1; z++) {
					b.foundation(x, y0, z, STONE.defaultBlockState());
					b.set(x, y0, z, (x + z & 7) == 0 ? COBBLED_DEEPSLATE.defaultBlockState() : floor);
					for (int y = y0 + 1; y <= y0 + 9; y++)
						b.set(x, y, z, AIR.defaultBlockState());
				}
			// підпірна стінка й поручні
			for (int x = -18; x <= 18; x++) {
				b.set(x, y0 + 1, z1, x % 4 == 0 ? DEEPSLATE_BRICK_WALL.defaultBlockState() : AIR.defaultBlockState());
				for (int y = y0 + 1; y <= y0 + 5; y++)
					b.set(x, y, z2 - 1, rock);
			}
			// хатки-печери: низькі двері, віконця, димарі
			for (int h = -14; h <= 14; h += 7) {
				int hx = h + t * 2;
				if (Math.abs(hx) > 15)
					continue;
				b.fill(hx - 2, y0 + 1, z2, hx + 2, y0 + 4, z2 + 3, rock);
				b.air(hx - 1, y0 + 1, z2, hx + 1, y0 + 2, z2 + 2);
				b.set(hx, y0 + 1, z2 + 3, SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.SOUTH));
				b.set(hx - 2, y0 + 2, z2 + 1, GLASS_PANE.defaultBlockState());
				b.set(hx + 1, y0 + 5, z2 + 1, DEEPSLATE_BRICK_WALL.defaultBlockState());
				b.set(hx + 1, y0 + 4, z2 + 1, CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
				b.set(hx - 1, y0 + 1, z2, BARREL.defaultBlockState());
				b.set(hx + 1, y0 + 1, z2, h % 2 == 0 ? SMITHING_TABLE.defaultBlockState() : CRAFTING_TABLE.defaultBlockState());
				b.set(hx, y0 + 2, z2 + 1, LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
			}
			// сходи між терасами
			if (t < 2)
				for (int s = 0; s < 5; s++)
					b.set(16, y0 + 1 + s, z2 - s, Builder.stairs(STONE_BRICK_STAIRS.defaultBlockState(), Direction.NORTH, false));
		}
		// місток із вагонеткою на нижній терасі
		b.fill(-18, 1, 6, 18, 1, 6, RAIL.defaultBlockState());
		// кузня — на середній терасі, велика зала
		int y0 = 5;
		b.fill(-6, y0, -6, 6, y0 + 7, -1, rock);
		b.air(-5, y0 + 1, -5, 5, y0 + 5, -2);
		b.air(-1, y0 + 1, -1, 1, y0 + 3, -1);
		b.fill(-1, y0 + 4, -1, 1, y0 + 4, -1, Builder.stairs(DEEPSLATE_BRICK_STAIRS.defaultBlockState(), Direction.SOUTH, true));
		b.set(0, y0 + 1, -5, BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		b.set(-1, y0 + 1, -5, LAVA_CAULDRON.defaultBlockState());
		b.set(1, y0 + 1, -5, LAVA_CAULDRON.defaultBlockState());
		b.set(0, y0 + 1, -3, ANVIL.defaultBlockState());
		b.fill(0, y0 + 2, -5, 0, y0 + 7, -5, BRICKS.defaultBlockState());
		// два сильфони (міхи) і три заслінки
		b.set(-3, y0 + 1, -5, BROWN_WOOL.defaultBlockState());
		b.set(3, y0 + 1, -5, BROWN_WOOL.defaultBlockState());
		b.set(-3, y0 + 2, -4, Treasures.leverAt(Direction.SOUTH));
		b.set(3, y0 + 2, -4, Treasures.leverAt(Direction.SOUTH));
		b.set(-3, y0 + 2, -5, BROWN_WOOL.defaultBlockState());
		b.set(3, y0 + 2, -5, BROWN_WOOL.defaultBlockState());
		for (int[] d : new int[][] {{-5, -3}, {5, -3}, {0, -5}}) {
			int dx = d[0], dz = d[1];
			if (dx == 0) {
				b.set(-2, y0 + 3, -4, Treasures.leverAt(Direction.SOUTH));
				b.set(-2, y0 + 3, -5, rock);
			} else
				b.set(dx + (dx < 0 ? 1 : -1), y0 + 3, dz, Treasures.leverAt(dx < 0 ? Direction.EAST : Direction.WEST));
		}
		Story.sign(b, -3, y0 + 3, -4, Direction.SOUTH, "Лівий міх");
		Story.sign(b, 3, y0 + 3, -4, Direction.SOUTH, "Правий міх");
		Story.sign(b, -4, y0 + 4, -3, Direction.EAST, "Ліва", "заслінка");
		Story.sign(b, 4, y0 + 4, -3, Direction.WEST, "Права", "заслінка");
		Story.sign(b, -2, y0 + 4, -4, Direction.SOUTH, "Середня", "заслінка");
		// порядок: ліва заслінка → лівий міх → права заслінка → правий міх → середня заслінка
		Treasures.recvAt(b, state, -4, y0 + 3, -3, 0, "use");
		Treasures.recvAt(b, state, -3, y0 + 2, -4, 1, "use");
		Treasures.recvAt(b, state, 4, y0 + 3, -3, 2, "use");
		Treasures.recvAt(b, state, 3, y0 + 2, -4, 3, "use");
		Treasures.recvAt(b, state, -2, y0 + 3, -4, 4, "use");
		state.putInt("Window", 400);
		state.putString("Needs", MINE.id);
		state.putString("NeedsMsg", "Піч холодна: без руди з шахти й без повітря з вентиляції кузня мертва.");
		state.putString("Quest", "ship_k2:3");
		state.putBoolean("Free", true);
		state.putString("Msg", "Вогонь у горні загудів синім — кузня ожила!");
		state.putString("Fail", "Полум'я чмихнуло й осіло — треба почати спочатку.");
		// гноми
		Story.actor(b, "gnome_elder", "Старший майстер Гурин", Profession.SMITH, false, true, 0, y0 + 1, -2);
		Story.actor(b, "gnome_trader", "Гномиха Лада", Profession.MERCHANT, true, false, -8, 1, 8);
		Story.actor(b, "gnome_worker", "Гном Кремінь", Profession.SMITH, false, false, 8, 11, -9);
		state.putString("Hint", "Гномське селище: тераси в урвищі, димарі, а кузня на середній терасі мовчить.");
		Treasures.boxAt(b, state, -19, -2, -16, 19, 18, 11);
		state.putLong("MineAt", b.world(22, 0, 8).asLong());
	}

	private static void mine(Builder b, CompoundTag state) {
		BlockState frame = Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y), rock = STONE.defaultBlockState();
		for (int x = -5; x <= 5; x++)
			for (int z = -5; z <= 5; z++) {
				b.foundation(x, 0, z, COBBLESTONE.defaultBlockState());
				b.clearNatural(x, 1, 9, z);
			}
		// копер над стволом
		for (int[] c : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}})
			for (int y = 1; y <= 7; y++)
				b.set(c[0], y, c[1], frame);
		b.fill(-2, 8, -2, 2, 8, 2, Builder.slab(SPRUCE_SLAB.defaultBlockState(), false));
		b.set(0, 8, 0, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		b.fill(-1, 7, 0, 1, 7, 0, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		// ствол униз
		b.fill(-2, -28, -2, 2, 0, 2, rock);
		b.air(-1, -27, -1, 1, 0, 1);
		for (int y = -27; y <= 0; y++)
			b.set(0, y, 1, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		b.set(0, 0, 1, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		b.fill(-1, 1, -1, 1, 1, 1, IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.BOTTOM));
		for (int x = -1; x <= 1; x++)
			for (int z = -1; z <= 1; z++)
				Treasures.addTo(state, "Opens2", b.world(x, 1, z));
		// лебідка, противага, запобіжний гак
		b.set(-4, 1, 0, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(-4, 2, 0, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		b.set(-4, 2, 1, Treasures.leverAt(Direction.SOUTH));
		Story.sign(b, -4, 3, 1, Direction.SOUTH, "Лебідка");
		b.set(4, 1, -1, POLISHED_ANDESITE.defaultBlockState());
		b.set(4, 2, -1, POLISHED_ANDESITE.defaultBlockState());
		b.set(4, 3, -1, CHAIN.defaultBlockState());
		b.set(4, 1, 1, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(4, 2, 1, Treasures.leverAt(Direction.SOUTH));
		b.set(4, 1, 2, AIR.defaultBlockState());
		b.set(4, 2, 2, AIR.defaultBlockState());
		b.set(4, 2, 1, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(4, 2, 2, Treasures.leverAt(Direction.SOUTH));
		Story.sign(b, 4, 3, 2, Direction.SOUTH, "Противага");
		b.set(0, 6, -2, CHAIN.defaultBlockState());
		b.set(0, 5, -2, CHAIN.defaultBlockState());
		b.set(1, 3, -3, Treasures.leverAt(Direction.NORTH));
		b.set(1, 3, -2, frame);
		Story.sign(b, 1, 4, -3, Direction.NORTH, "Запобіжний", "гак");
		Treasures.recvAt(b, state, -4, 2, 1, 0, "use");
		Treasures.recvAt(b, state, 4, 1, -1, 1, "shift2");
		Treasures.recvAt(b, state, 4, 2, -1, 1, "shift2");
		Treasures.recvAt(b, state, 4, 2, 2, 1, "use");
		Treasures.recvAt(b, state, 1, 3, -3, 2, "use");
		// нижня штольня: завал, троє стояків-підпор, заслінка, двоє шахтарів за ґратами
		b.fill(-2, -28, 2, 2, -24, 16, rock);
		b.air(-1, -27, 2, 1, -25, 15);
		for (int z : new int[] {5, 9, 13}) {
			b.set(-1, -27, z, CRACKED_STONE_BRICKS.defaultBlockState());
			b.set(-1, -26, z, AIR.defaultBlockState());
			b.set(1, -27, z, STRIPPED_SPRUCE_LOG.defaultBlockState());
			b.set(1, -26, z, STRIPPED_SPRUCE_LOG.defaultBlockState());
			b.set(1, -25, z, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		}
		int g = 3;
		for (int z : new int[] {5, 9, 13})
			Treasures.recvGroup(b, state, 1, -26, z, g++, 3, "use");
		b.set(0, -25, 14, IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP));
		b.set(-1, -26, 14, Treasures.leverAt(Direction.EAST));
		b.set(-2, -26, 14, rock);
		Story.sign(b, -1, -25, 14, Direction.EAST, "Вентиляція");
		Treasures.recvAt(b, state, -1, -26, 14, 6, "use");
		Treasures.addTo(state, "Opens", b.world(0, -25, 14));
		b.fill(-1, -27, 15, 1, -25, 15, IRON_BARS.defaultBlockState());
		for (int x = -1; x <= 1; x++)
			for (int y = -27; y <= -25; y++)
				Treasures.addTo(state, "Gates", b.world(x, y, 15));
		b.fill(-2, -28, 16, 2, -24, 20, rock);
		b.air(-1, -27, 16, 1, -25, 19);
		b.set(0, -25, 18, LANTERN.defaultBlockState());
		Story.actor(b, "gnome_miner1", "Шахтар Рудик", Profession.SMITH, false, false, -1, -27, 18);
		Story.actor(b, "gnome_miner2", "Шахтар Залізко", Profession.SMITH, false, false, 1, -27, 18);
		b.set(0, -27, 2, TORCH.defaultBlockState());
		state.putString("Quest", "ship_k2:1");
		state.putBoolean("Free", true);
		state.putString("Msg", "Ґрати відійшли, з-за завалу тягне свіжим повітрям — шахтарі вільні!");
		state.putString("Hint", "Копер шахти. Підйомник стоїть: лебідка не намотана, противага зсунута, гак заклинило.");
		Treasures.boxAt(b, state, -6, -29, -6, 6, 9, 21);
	}

	private static void minersFree(ServerLevel level, CompoundTag site, ServerPlayer p) {
		Story.step(p, Quest.SHIP_K2, 3, null);
		CompoundTag village = Story.state(level, GNOMES);
		BlockPos home = village == null ? p.blockPosition() : BlockPos.of(village.getLong("At")).offset(0, 1, 6);
		for (var e : level.getEntitiesOfClass(SettlerEntity.class, p.getBoundingBox().inflate(48), e -> Story.owns(e) && Story.role(e).startsWith("gnome_miner"))) {
			Story.setHome(e, home.offset(e.getRandom().nextInt(5) - 2, 0, 0));
			Story.setRole(e, "gnome_rescued");
		}
		Story.note(p, "Шахтарі: «Дякуємо! Ми самі піднімемося драбиною. Біжи до старого Гурина — кузня без нас холоне вже третій день.»");
	}

	// ================================================================ K3: ткач і Павуча прірва

	private static void weaver(Builder b, CompoundTag state) {
		for (int x = -7; x <= 7; x++)
			for (int z = -6; z <= 6; z++) {
				b.foundation(x, 0, z, GRASS_BLOCK.defaultBlockState());
				b.clearNatural(x, 1, 10, z);
			}
		BlockState wall = WHITE_TERRACOTTA.defaultBlockState(), post = Builder.axis(OAK_LOG.defaultBlockState(), Direction.Axis.Y);
		for (int x = -4; x <= 4; x++)
			for (int z = -3; z <= 3; z++) {
				boolean edge = Math.abs(x) == 4 || Math.abs(z) == 3;
				b.set(x, 1, z, OAK_PLANKS.defaultBlockState());
				for (int y = 2; y <= 4; y++)
					b.set(x, y, z, edge ? Math.abs(x) == 4 && Math.abs(z) == 3 ? post : wall : AIR.defaultBlockState());
			}
		for (int x = -5; x <= 5; x++)
			for (int z = -4; z <= 4; z++) {
				int y = 5 + Math.min(4 - Math.abs(z), 3);
				b.set(x, y, z, HAY_BLOCK.defaultBlockState());
			}
		b.air(0, 2, 3, 0, 3, 3);
		b.set(0, 2, 3, OAK_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
		b.set(0, 3, 3, OAK_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
				.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
		b.set(-4, 3, 0, GLASS_PANE.defaultBlockState());
		b.set(4, 3, 0, GLASS_PANE.defaultBlockState());
		for (int x = -3; x <= 3; x += 2)
			b.set(x, 2, -2, LOOM.defaultBlockState());
		b.set(-3, 2, 2, WHITE_WOOL.defaultBlockState());
		b.set(-3, 3, 2, LIGHT_GRAY_WOOL.defaultBlockState());
		b.set(3, 2, 1, BARREL.defaultBlockState());
		b.set(0, 4, 0, LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// вулики й сушарка ниток надворі
		b.set(6, 1, -4, OAK_FENCE.defaultBlockState());
		b.set(6, 2, -4, OAK_FENCE.defaultBlockState());
		b.set(6, 1, 4, OAK_FENCE.defaultBlockState());
		b.set(6, 2, 4, OAK_FENCE.defaultBlockState());
		for (int z = -3; z <= 3; z++)
			b.set(6, 3, z, WHITE_CARPET.defaultBlockState());
		Story.actor(b, "weaver_master", "Майстер-ткач Лукаш", Profession.WEAVER, false, true, 0, 2, 0);
		state.putBoolean("Free", true);
		Treasures.boxAt(b, state, -8, -1, -7, 8, 10, 7);
	}

	private static void abyss(Builder b, CompoundTag state) {
		BlockState rock = STONE.defaultBlockState(), tuff = TUFF.defaultBlockState(), web = WHITE_WOOL.defaultBlockState();
		// розколина: еліпс 30×14, глибина 40
		for (int x = -18; x <= 18; x++)
			for (int z = -10; z <= 10; z++) {
				double e = x * x / 196.0 + z * z / 49.0;
				if (e > 1.6)
					continue;
				b.clearNatural(x, 1, 8, z);
				if (e <= 1) {
					for (int y = -40; y <= 0; y++)
						b.set(x, y, z, y == -40 ? (x + z & 3) == 0 ? COBWEB.defaultBlockState() : ANDESITE.defaultBlockState() : AIR.defaultBlockState());
				} else
					for (int y = -40; y <= 0; y++)
						b.set(x, y, z, (x * 3 + y + z & 7) == 0 ? tuff : rock);
			}
		// яруси павутинних містків (з вовни), кокони, драбини-ліани
		int[][] tiers = {{-10, 0}, {-20, 1}, {-30, 2}};
		for (int[] t : tiers) {
			int y = t[0];
			for (int x = -13; x <= 13; x++)
				b.set(x, y, (x + t[1]) % 5 == 0 ? 1 : 0, web);
			for (int z = -6; z <= 6; z++)
				b.set(t[1] * 4 - 4, y, z, web);
			for (int i = 0; i < 6; i++) {
				int cx = -11 + i * 4 + t[1], cz = i % 2 == 0 ? 3 : -3;
				b.set(cx, y + 2, cz, COBWEB.defaultBlockState());
				b.set(cx, y - 1, cz, web);
				b.set(cx, y - 2, cz, web);
			}
		}
		for (int y = -39; y <= 0; y++) {
			b.set(-15, y, 0, VINE.defaultBlockState().setValue(BlockStateProperties.WEST, true));
			b.set(15, y, 0, VINE.defaultBlockState().setValue(BlockStateProperties.EAST, true));
		}
		// кокон із мандрівником на другому ярусі
		b.fill(6, -19, 3, 8, -16, 5, web);
		b.air(7, -18, 4, 7, -17, 4);
		Treasures.addTo(state, "Cocoon", b.world(6, -18, 4));
		Story.actor(b, "traveler_cocoon", "Мандрівник Остап", Profession.CHUMAK, false, false, 7, -18, 4);
		// сигнальні нитки на третьому ярусі
		for (int x = -8; x <= 8; x += 4) {
			b.set(x, -29, 0, TRIPWIRE.defaultBlockState().setValue(TripWireBlock.ATTACHED, true));
			Treasures.addTo(state, "Trip", b.world(x, -29, 0));
		}
		// центральне гніздо: стара несуча павутина на трьох кріпленнях (знизу вгору)
		b.fill(-4, -39, -2, 4, -39, 2, web);
		for (int y = -38; y <= -33; y++)
			for (int x = -3; x <= 3; x++)
				b.set(x, y, 0, (x + y & 1) == 0 ? web : COBWEB.defaultBlockState());
		int[][] anchors = {{-4, -38}, {4, -36}, {0, -32}};
		for (int i = 0; i < 3; i++) {
			b.set(anchors[i][0], anchors[i][1], 0, CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.X));
			Treasures.recvAt(b, state, anchors[i][0], anchors[i][1], 0, i, "cut");
		}
		for (int x = -3; x <= 3; x++)
			for (int y = -38; y <= -33; y++)
				Treasures.addTo(state, "Gates", b.world(x, y, 0));
		// запасний тунель на поверхню
		for (int i = 0; i < 36; i++) {
			int x = 15 + i / 6, y = -38 + i, z = -4;
			b.air(x, y, z, x, y + 2, z);
			b.set(x, y - 1, z, Builder.stairs(COBBLESTONE_STAIRS.defaultBlockState(), Direction.EAST, false));
		}
		// рештки невдалих шукачів біля входу
		Treasures.chestAt(b, -12, 1, 7, Direction.SOUTH, new ItemStack(Items.SHEARS), new ItemStack(Items.TORCH, 12), new ItemStack(Items.ROTTEN_FLESH, 3),
				new ItemStack(Items.STRING, 5));
		b.set(-13, 1, 7, SKELETON_SKULL.defaultBlockState());
		state.putString("Quest", "ship_k3:3");
		state.putBoolean("Free", true);
		state.putString("Msg", "Останнє кріплення відпустило — цільне полотно впало тобі в руки. Знизу щось заворушилось...");
		state.putString("Hint", "Павуча прірва. Звичайне липке павутиння й товсті несучі нитки — різні речі: другі тримають вагу.");
		Treasures.boxAt(b, state, -19, -41, -11, 19, 8, 11);
	}

	private static void nestCut(ServerLevel level, CompoundTag site, ServerPlayer p) {
		Story.give(p, Story.token("silk", Items.STRING, "Несучий павучий шовк", "Цільне полотно з найміцніших ниток."));
		Story.step(p, Quest.SHIP_K3, 4, null);
		Spider mother = EntityType.SPIDER.create(level);
		if (mother != null) {
			mother.moveTo(p.getX() + 4, p.getY(), p.getZ(), 0, 0);
			mother.setCustomName(Component.literal("Матір гнізда"));
			mother.getAttribute(Attributes.MAX_HEALTH).setBaseValue(120);
			mother.setHealth(120);
			mother.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(7);
			mother.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.34);
			mother.setPersistenceRequired();
			mother.setTarget(p);
			level.addFreshEntity(mother);
		}
		for (int i = 0; i < 3; i++) {
			var s = EntityType.CAVE_SPIDER.create(level);
			if (s != null) {
				s.moveTo(p.getX() - 3 + i * 3, p.getY() + 1, p.getZ() - 3, 0, 0);
				s.setTarget(p);
				level.addFreshEntity(s);
			}
		}
		level.playSound(null, p.blockPosition(), SoundEvents.SPIDER_AMBIENT, SoundSource.HOSTILE, 2F, .4F);
		Story.hint(p, "Тікай! Запасний тунель — на східній стіні, або ліанами нагору.");
	}

	// ================================================================ K4: буревійний млин

	private static void mill(Builder b, CompoundTag state) {
		BlockState wall = STONE_BRICKS.defaultBlockState(), moss = MOSSY_STONE_BRICKS.defaultBlockState();
		for (int x = -7; x <= 7; x++)
			for (int z = -7; z <= 7; z++) {
				b.foundation(x, 0, z, COBBLESTONE.defaultBlockState());
				b.clearNatural(x, 1, 26, z);
			}
		for (int x = -4; x <= 4; x++)
			for (int z = -4; z <= 4; z++)
				for (int y = 1; y <= 16; y++) {
					boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
					b.set(x, y, z, edge ? ((x * 5 + y * 3 + z) % 7 == 0 ? moss : wall) : y == 1 || y == 6 || y == 11 ? SPRUCE_PLANKS.defaultBlockState() : AIR.defaultBlockState());
				}
		for (int x = -5; x <= 5; x++)
			for (int z = -5; z <= 5; z++) {
				int d = Math.max(Math.abs(x), Math.abs(z));
				for (int y = 17; y <= 17 + (5 - d); y++)
					if (d <= 5)
						b.set(x, y, z, y == 17 + (5 - d) ? DARK_OAK_PLANKS.defaultBlockState() : AIR.defaultBlockState());
			}
		// вхід, сходи (частина розбита), віконця
		b.air(0, 2, 4, 0, 3, 4);
		for (int y = 1; y <= 15; y++)
			b.set(3, y, -3 + (y % 6), Builder.stairs(SPRUCE_STAIRS.defaultBlockState(), Direction.SOUTH, false));
		for (int y = 2; y <= 15; y++)
			b.set(-3, y, 3, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		b.air(-3, 6, 3, -3, 6, 3);
		b.air(-3, 11, 3, -3, 11, 3);
		b.set(-3, 6, 3, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		b.set(-3, 11, 3, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		// лопаті на північній стіні
		for (int i = -6; i <= 6; i++) {
			b.set(i, 13, -5, i == 0 ? Builder.axis(STRIPPED_OAK_LOG.defaultBlockState(), Direction.Axis.Z) : OAK_FENCE.defaultBlockState());
			b.set(0, 13 + i, -5, i == 0 ? Builder.axis(STRIPPED_OAK_LOG.defaultBlockState(), Direction.Axis.Z) : OAK_FENCE.defaultBlockState());
			if (Math.abs(i) >= 2) {
				b.set(i, 14, -5, WHITE_WOOL.defaultBlockState());
				b.set(-1, 13 + i, -5, WHITE_WOOL.defaultBlockState());
			}
		}
		// вал: вертикальний стовп через поверхи
		for (int y = 2; y <= 15; y++)
			if (y != 6 && y != 11)
				b.set(0, y, 0, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(0, 6, 0, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(0, 11, 0, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		// перший поверх: три заслінки (будь-який порядок), ворот валу
		b.set(-3, 3, -3, Treasures.leverAt(Direction.SOUTH));
		b.set(-3, 3, -4, wall);
		b.set(1, 3, -3, Treasures.leverAt(Direction.SOUTH));
		b.set(3, 3, 0, Treasures.leverAt(Direction.WEST));
		Story.sign(b, -3, 4, -3, Direction.SOUTH, "Заслінка I");
		Story.sign(b, 1, 4, -3, Direction.SOUTH, "Заслінка II");
		Story.sign(b, 3, 4, 0, Direction.WEST, "Заслінка III");
		Treasures.recvGroup(b, state, -3, 3, -3, 0, 0, "use");
		Treasures.recvGroup(b, state, 1, 3, -3, 1, 0, "use");
		Treasures.recvGroup(b, state, 3, 3, 0, 2, 0, "use");
		b.set(0, 2, 1, POLISHED_ANDESITE.defaultBlockState());
		b.set(-1, 2, 1, Treasures.leverAt(Direction.WEST));
		Story.sign(b, -1, 3, 1, Direction.WEST, "Ворот валу");
		Treasures.recvAt(b, state, 0, 2, 1, 3, "shift2");
		Treasures.recvAt(b, state, -1, 2, 1, 3, "use");
		// другий поверх: запуск — повітря, гальмо, вал
		b.set(-2, 8, -3, Treasures.leverAt(Direction.SOUTH));
		b.set(0, 8, -3, Treasures.leverAt(Direction.SOUTH));
		b.set(2, 8, -3, Treasures.leverAt(Direction.SOUTH));
		Story.sign(b, -2, 9, -3, Direction.SOUTH, "1. Повітря");
		Story.sign(b, 0, 9, -3, Direction.SOUTH, "2. Гальмо", "(тримати)");
		Story.sign(b, 2, 9, -3, Direction.SOUTH, "3. Вал");
		Treasures.recvAt(b, state, -2, 8, -3, 4, "use");
		Treasures.recvAt(b, state, 0, 8, -3, 5, "bind");
		Treasures.recvAt(b, state, 2, 8, -3, 6, "use");
		state.putInt("Window", 200);
		state.putInt("WindowFrom", 5);
		b.set(1, 7, 2, LECTERN.defaultBlockState());
		// третій поверх: накопичувач — барило з серцем бурі, і платформа внизу
		b.set(0, 12, 2, BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		if (b.level.getBlockEntity(b.world(0, 12, 2)) instanceof net.minecraft.world.Container c)
			c.setItem(13, Story.token("storm_heart", Items.HEART_OF_THE_SEA, "Серце бурі", "Тремтить, наче в ньому заперто вітер."));
		CompoundTag lift = new CompoundTag();
		lift.putLong("From", b.world(0, 12, 2).asLong());
		lift.putLong("To", b.world(0, 2, 2).asLong());
		state.put("Lift", lift);
		b.set(0, 17, 0, LIGHTNING_ROD.defaultBlockState());
		state.putLong("Rod", b.world(0, 22, 0).asLong());
		state.putString("Quest", "ship_k4:1");
		state.putBoolean("Free", true);
		state.putString("Msg", "Вал загудів — лопаті рвонули в небо, і небо відповіло громом!");
		state.putString("Fail", "Вал смикнувся й заклинив — гальмо відпустило зарано. Почни запуск знову.");
		state.putString("Hint", "Буревійний млин: лопаті заклинені, заслінки роз'єднано, сходи місцями розбиті.");
		Treasures.boxAt(b, state, -8, -1, -8, 8, 24, 8);
	}

	private static void storm(ServerLevel level, CompoundTag site, ServerPlayer p) {
		Story.step(p, Quest.SHIP_K4, 3, null);
		level.setWeatherParameters(0, 2400, true, true);
		BlockPos at = BlockPos.of(site.getLong("At"));
		for (int i = 0; i < 3; i++) {
			LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
			if (bolt != null) {
				bolt.moveTo(Vec3.atBottomCenterOf(at.above(18)).add(i - 1, 0, 0));
				bolt.setVisualOnly(true);
				level.addFreshEntity(bolt);
			}
		}
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
		Story.hint(p, "Тримайся за поручні! Серце бурі спустилося на платформу першого поверху.");
	}

	// ================================================================ K5: обсерваторія

	private static void observatory(Builder b, CompoundTag state) {
		BlockState wall = STONE_BRICKS.defaultBlockState(), floor = POLISHED_ANDESITE.defaultBlockState();
		for (int x = -9; x <= 9; x++)
			for (int z = -9; z <= 9; z++) {
				double r = Math.sqrt(x * x + z * z);
				if (r > 9.5)
					continue;
				b.foundation(x, 0, z, STONE.defaultBlockState());
				b.clearNatural(x, 1, 24, z);
				if (r <= 7.5) {
					b.set(x, 1, z, (x + z & 1) == 0 ? floor : SMOOTH_STONE.defaultBlockState());
					for (int y = 2; y <= 8; y++)
						b.set(x, y, z, r > 6.5 ? wall : AIR.defaultBlockState());
				}
			}
		// купол
		for (int x = -7; x <= 7; x++)
			for (int z = -7; z <= 7; z++)
				for (int y = 9; y <= 15; y++) {
					double d = Math.sqrt(x * x + z * z + (y - 8) * (y - 8) * 1.4);
					if (d > 6.5 && d <= 7.5)
						b.set(x, y, z, (x == 0 && y > 11) ? GLASS.defaultBlockState() : WEATHERED_COPPER.defaultBlockState());
				}
		// вхід
		b.air(0, 2, 7, 0, 3, 7);
		b.air(0, 2, 6, 0, 3, 6);
		// велике кільце й ворот
		for (int i = 0; i < 24; i++) {
			double a = i * Math.PI / 12;
			int x = (int) Math.round(Math.cos(a) * 3.5), z = (int) Math.round(Math.sin(a) * 3.5);
			b.set(x, 5, z, CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Math.abs(x) > Math.abs(z) ? Direction.Axis.Z : Direction.Axis.X));
		}
		b.set(0, 2, 0, CHISELED_STONE_BRICKS.defaultBlockState());
		b.set(-5, 2, 0, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(-5, 3, 0, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(-4, 3, 0, Treasures.leverAt(Direction.EAST));
		Story.sign(b, -4, 4, 0, Direction.EAST, "Ворот кільця");
		Treasures.recvAt(b, state, -4, 3, 0, 0, "use");
		Treasures.recvAt(b, state, 3, 5, 0, 0, "line|shift2");
		// три лінзи
		int[][] lenses = {{-2, 7, -6}, {2, 7, -6}, {0, 7, 6}};
		int k = 1;
		for (int[] l : lenses) {
			b.set(l[0], l[1], l[2], BROWN_STAINED_GLASS.defaultBlockState());
			Treasures.recvGroup(b, state, l[0], l[1], l[2], k++, 1, "use");
		}
		b.fill(-6, 6, -6, 6, 6, -6, Builder.slab(SPRUCE_SLAB.defaultBlockState(), false));
		// журнал астронома
		b.set(3, 2, 4, LECTERN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
		ItemStack journal = new ItemStack(Items.WRITTEN_BOOK);
		CompoundTag t = journal.getOrCreateTag();
		t.putString("title", "Журнал астронома");
		t.putString("author", "Астроном");
		net.minecraft.nbt.ListTag pages = new net.minecraft.nbt.ListTag();
		pages.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.literal(
				"Шлях за хмари видно, коли промені стануть так:\n\nСпершу — Віз (північний сектор), бо він кермує.\nТоді — Волосожар (східний).\nА наостанок — Чумацький Шлях (західний), що веде за хмари."))));
		pages.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.literal(
				"Лінзи вкриті кіптявою — протри всі три, бо інакше промінь розсіється.\n\nКільце зрушить ворот біля західної стіни.\n\n(ігрова версія)"))));
		t.put("pages", pages);
		t.putBoolean("resolved", true);
		if (b.level.getBlockEntity(b.world(3, 2, 4)) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) {
			lectern.setBook(journal);
			b.set(3, 2, 4, b.level.getBlockState(b.world(3, 2, 4)).setValue(BlockStateProperties.HAS_BOOK, true));
		}
		// три сектори — у порядку сузір'їв
		b.set(0, 3, -5, Treasures.leverAt(Direction.SOUTH));
		b.set(5, 3, 0, Treasures.leverAt(Direction.WEST));
		b.set(-5, 2, 2, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(-4, 2, 2, Treasures.leverAt(Direction.EAST));
		Story.sign(b, 0, 4, -5, Direction.SOUTH, "Північний", "сектор");
		Story.sign(b, 5, 4, 0, Direction.WEST, "Східний", "сектор");
		Story.sign(b, -4, 3, 2, Direction.EAST, "Західний", "сектор");
		Treasures.recvAt(b, state, 0, 3, -5, 4, "use");
		Treasures.recvAt(b, state, 5, 3, 0, 5, "use");
		Treasures.recvAt(b, state, -4, 2, 2, 6, "use");
		Treasures.chestAt(b, 0, 2, -3, Direction.SOUTH, Story.token("star_guide", Items.COMPASS, "Зоряний дороговказ", "Стрілка тремтить і показує вгору."));
		state.putString("Quest", "ship_k5:1");
		state.putBoolean("Free", false);
		state.putString("Msg", "Промені зійшлися — з купола піднявся світний орієнтир! Скриня біля кільця відімкнулась.");
		state.putString("Hint", "Обсерваторія: кільце стоїть, лінзи закіптявлені, на пюпітрі — розгорнутий журнал.");
		Treasures.boxAt(b, state, -10, -1, -10, 10, 16, 10);
	}

	// ================================================================ розмови

	private static void talkMaster(SettlerEntity m, ServerPlayer p, String role) {
		ServerLevel level = p.serverLevel();
		List<ForestStory.Opt> o = new ArrayList<>();
		if (!Quests.isDone(p, Quest.SHIP_K0)) {
			Story.say(p, m, "Корабель? Так, корабель. Літав колись, ось вам хрест. Люди кажуть — дурний старий, а я пам'ятаю, як під кілем пливли хмари. "
					+ "Подивись на креслення: п'ять речей бракує. Кіль і ребра з дерева, що не тримається за землю; кріплення з легкого металу; вітрила, яких не порве буря; "
					+ "серце, що ловить вітер; і дороговказ між небесними течіями. Поможеш?", List.of(Story.opt("Поможу. З чого почнемо?", () -> {
						Story.finish(p, Quest.SHIP_K0, "K0", 40, "Майстер показав креслення й п'ять етапів відбудови.");
						startK1(p);
					}), Story.bye()));
			return;
		}
		if (Quests.isActive(p, Quest.SHIP_K1)) {
			if (Story.has(p, "heartwood"))
				o.add(Story.opt("Віддати серцевину поваленого дерева", () -> {
					Story.take(p, "heartwood");
					upgrade(level, 1);
					Story.finish(p, Quest.SHIP_K1, "K1", 120, "Корпус відбудовано з серцевини дерева, що не тримається за землю.");
					Story.say(p, m, "Чуєш, яка легка? Дерево немовби пам'ятає, як не триматися за землю. Тепер — кріплення. Гноми в горах кують зоряну бронзу.", List.of(Story.bye()));
					startK2(p);
				}));
			Story.say(p, m, "Деревина з Лісу Господаря не гниє й повільно відгукується на вітер. Та рубати там не можна — тільки те, що вже впало. І то з дозволу.", add(o));
			return;
		}
		if (Quests.isActive(p, Quest.SHIP_K2)) {
			if (Story.has(p, "star_bronze"))
				o.add(Story.opt("Віддати кріплення із зоряної бронзи", () -> {
					Story.take(p, "star_bronze");
					upgrade(level, 2);
					Story.finish(p, Quest.SHIP_K2, "K2", 140, "Носові й кормові кріплення, штурвал і шарніри щогл встановлено.");
					Story.say(p, m, "Оце робота! Штурвал як влитий. Тепер щогли — а вітрил я не тчу. Спитай у ткалі, хто таке подужає.", List.of(Story.bye()));
					Story.step(p, Quest.SHIP_K3, 0, null);
				}));
			Story.say(p, m, "Гноми не продають бронзу будь-кому. Допоможи їм — і вони допоможуть тобі.", add(o));
			return;
		}
		if (Quests.isActive(p, Quest.SHIP_K3)) {
			if (Story.has(p, "sails"))
				o.add(Story.opt("Віддати вітрила з павучого шовку", () -> {
					Story.take(p, "sails");
					upgrade(level, 3);
					Story.finish(p, Quest.SHIP_K3, "K3", 165, "Щогли, вітрила й канати встановлено.");
					Story.say(p, m, "Бач, як полотна ловлять вітер? А корабель стоїть. Вітрила не підіймуть такий корпус — потрібне серце бурі зі старого буревійного млина.",
							List.of(Story.bye()));
					startK4(p);
				}));
			Story.say(p, m, "Вітрила мають бути з такої нитки, що й буря не порве. Ткаля підкаже, де шукати майстра.", add(o));
			return;
		}
		if (Quests.isActive(p, Quest.SHIP_K4)) {
			if (Story.has(p, "storm_heart"))
				o.add(Story.opt("Віддати серце бурі", () -> {
					Story.take(p, "storm_heart");
					upgrade(level, 4);
					Story.finish(p, Quest.SHIP_K4, "K4", 145, "Вітровий механізм встановлено; корабель на мить завис над опорами.");
					CompoundTag yard = Story.state(level, YARD);
					if (yard != null)
						level.sendParticles(ParticleTypes.CLOUD, BlockPos.of(yard.getLong("Ship")).getX() + .5, BlockPos.of(yard.getLong("Ship")).getY() + 3,
								BlockPos.of(yard.getLong("Ship")).getZ() + .5, 60, 3, 1, 6, .05);
					Story.say(p, m, "Він піднявся! На три подихи — а тоді назад на козли. Сили досить, та він не бачить шляху в небі. Потрібен зоряний дороговказ зі старої обсерваторії.",
							List.of(Story.bye()));
					startK5(p);
				}));
			Story.say(p, m, "Серце бурі — у буревійному млині на перевалі. Тільки не поспішай із запуском: млин нетерплячих не любить.", add(o));
			return;
		}
		if (Quests.isActive(p, Quest.SHIP_K5)) {
			if (Story.has(p, "star_guide"))
				o.add(Story.opt("Віддати зоряний дороговказ", () -> {
					Story.take(p, "star_guide");
					upgrade(level, 5);
					Story.step(p, Quest.SHIP_K5, 4, null);
					Story.say(p, m, "Встановив біля штурвала. Ну що, ставай до керма — я поруч, але кермуєш ти. Підніми його вище за навіс, на тридцять сажнів, і поверни на землю.",
							List.of(Story.bye()));
				}));
			Story.say(p, m, Quests.step(p, Quest.SHIP_K5) >= 4 ? "Корабель чекає. Штурвал — на кормі." : "Обсерваторія на кам'яному гребені — її видно здалеку.", add(o));
			return;
		}
		Story.say(p, m, Quests.isDone(p, Quest.SKY_N1) ? "Пристань у Піднебессі світить — я бачив її вогонь крізь хмари. Літай обережно."
				: "Корабель твій так само, як мій. Вище хмар є течія — вона веде в Піднебесся.", List.of(Story.bye()));
	}

	private static List<ForestStory.Opt> add(List<ForestStory.Opt> o) {
		o.add(Story.bye());
		return o;
	}

	static void startK1(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		BlockPos at = Story.anchor(level, OAK, Story.pos(level, YARD), 220, 480, b -> b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_TAIGA));
		Story.step(p, Quest.SHIP_K1, 0, at);
	}

	static void startK2(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		BlockPos at = Story.anchor(level, GNOMES, Story.pos(level, YARD), 300, 700, b -> b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL));
		Story.anchorAt(level, MINE, at.offset(26, 0, 6));
		Story.step(p, Quest.SHIP_K2, 0, at);
	}

	static void startK4(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		BlockPos at = Story.anchor(level, MILL, Story.pos(level, YARD), 300, 650, b -> b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL));
		Story.step(p, Quest.SHIP_K4, 0, at);
	}

	static void startK5(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		BlockPos at = Story.anchor(level, OBS, Story.pos(level, YARD), 300, 650,
				b -> b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL) || b.is(BiomeTags.IS_SAVANNA));
		Story.step(p, Quest.SHIP_K5, 0, at);
	}

	private static void talkGnome(SettlerEntity g, ServerPlayer p, String role) {
		if (role.equals("gnome_elder")) {
			List<ForestStory.Opt> o = new ArrayList<>();
			if (Quests.isActive(p, Quest.SHIP_K2) && Quests.step(p, Quest.SHIP_K2) == 0) {
				Story.say(p, g, "Зоряна бронза? Не продаємо, і не проси. Та й нема з чого: у шахті обвал, двоє наших унизу, плавильня стала. "
						+ "Віднови підйомник — тоді й поговоримо. Копер — на сході, за останньою терасою.", List.of(Story.opt("Піду до шахти", () -> {
							CompoundTag v = Story.state(p.serverLevel(), GNOMES);
							Story.step(p, Quest.SHIP_K2, 1, v == null ? null : BlockPos.of(v.getLong("MineAt")));
						}), Story.bye()));
				return;
			}
			if (Quests.isActive(p, Quest.SHIP_K2) && Quests.step(p, Quest.SHIP_K2) == 3) {
				Story.say(p, g, "Наші вдома — і дякую тобі. Тепер кузня. Слухай, як дід мій казав: «Спершу ліва дихне, тоді лівий міх; права дихне — правий міх; а середня — на останок». "
						+ "Як полум'я посиніє — значить, правильно. Поквапишся між кроками — вогонь осяде.", List.of(Story.bye()));
				return;
			}
			if (Quests.isActive(p, Quest.SHIP_K2) && Quests.step(p, Quest.SHIP_K2) >= 4) {
				Story.say(p, g, "Тримай кліщами... так, повертай... ще! Чуєш, як дзвенить? Це зоряна бронза. Ось кріплення для твого майстра. "
						+ "А це — наш клин і ворот. Важке в шахті не розбивають, його підважують. Бери, заслужив.", List.of(Story.opt("Взяти кріплення й клин", () -> {
							if (Story.has(p, "star_bronze"))
								return;
							Story.give(p, Story.token("star_bronze", Items.COPPER_INGOT, "Кріплення із зоряної бронзи", "Легкі, наче порожні всередині."));
							if (GnomeWedge.ITEM != null)
								Story.give(p, new ItemStack(GnomeWedge.ITEM));
							Adventurer.award(p, "k2_wedge", 0);
							Story.note(p, "Отримано: гномський клин і ворот. Майстер чекає на кріплення.");
						}), Story.bye()));
				return;
			}
			o.add(Story.opt("Купити зоряної бронзи (8 срібла)", () -> {
				if (!Quests.isDone(p, Quest.SHIP_K2) || !Economy.pay(p, 80))
					return;
				Story.give(p, Story.token("star_bronze_ingot", Items.COPPER_INGOT, "Злиток зоряної бронзи", "Легкий гномський сплав."));
			}));
			o.add(Story.bye());
			Story.say(p, g, Quests.isDone(p, Quest.SHIP_K2) ? "Кузня дихає, шахта працює. Заходь — для друзів трохи сплаву знайдеться."
					: "Чого тобі, верзило? Кузня стоїть, не до гостей.", o);
			return;
		}
		String text = switch (role) {
			case "gnome_trader" -> "Мідь, залізо, ланцюги — усе своє. А зоряну бронзу — тільки з дозволу старого Гурина.";
			case "gnome_worker" -> "Ми тут не з казки, ми з гори. Тесати камінь — то наше, а ваші хатини з глини — то, перепрошую, не для нас.";
			case "gnome_miner1", "gnome_miner2" -> "Гей! Ми тут, за завалом! Підпори хиткі, повітря мало — витягни нас!";
			default -> "Дякую ще раз. Як шахта запрацює, приходь — покажу жилу, що світиться.";
		};
		Story.say(p, g, text, List.of(Story.bye()));
	}

	private static void talkWeaver(SettlerEntity w, ServerPlayer p, String role) {
		if (!Quests.isActive(p, Quest.SHIP_K3)) {
			Story.say(p, w, "Нитка любить терпіння. А в мене його — на трьох.", List.of(Story.bye()));
			return;
		}
		int step = Quests.step(p, Quest.SHIP_K3);
		if (step <= 1) {
			Story.say(p, w, "Покажи креслення... Ге, такого полотна я не ткав сорок років. Звичайний шовк не витримає. Потрібна несуча павутина з Павучої прірви — "
					+ "товсті нитки, що тримають кокони. Тільки не чіпай сигнальних ниток: павуки чують їх, як дзвін. І ріж кріплення знизу вгору, бо порвеш полотно.",
					List.of(Story.opt("Де та прірва?", () -> {
						BlockPos at = Story.anchor(p.serverLevel(), ABYSS, w.blockPosition(), 280, 600, b -> !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_RIVER));
						Story.step(p, Quest.SHIP_K3, 2, at);
						Story.give(p, new ItemStack(Items.SHEARS));
					}), Story.bye()));
			return;
		}
		if (Story.has(p, "silk")) {
			loom(p, w, 0);
			return;
		}
		Story.say(p, w, step >= 4 ? "Де шовк? Без нього нічого не зіткати." : "Прірва чекає. Ножиці я тобі дав.", List.of(Story.bye()));
	}

	/** Ткацька сцена: три вибори — натягнути основу, переплетення, закріпити краї. */
	private static void loom(ServerPlayer p, SettlerEntity w, int stage) {
		String[][] q = {
				{"Спершу натягни основу. Як?", "Рівно, від середини до країв", "Що туги — то краще, на повну силу", "Аби як — потім підтягну"},
				{"Тепер переплетення. Яке для вітрила?", "Ріпс, щільний: вітер не проходить", "Ажур, щоб легше було", "Килимове, щоб гарніше"},
				{"Наостанок краї. Чим закріпимо?", "Подвійним швом із тієї ж нитки", "Цвяшками до рейки", "Клеєм із риб'ячого міхура"}};
		if (stage >= 3) {
			Story.take(p, "silk");
			Story.give(p, Story.token("sails", Items.WHITE_BANNER, "Вітрила з павучого шовку", "Легкі, наче повітря, і міцні, як залізо."));
			if (SpiderLine.ITEM != null)
				Story.give(p, new ItemStack(SpiderLine.ITEM));
			Story.say(p, w, "Готово. Ніколи не бачив такого полотна. А з обрізків я сплів тобі вервечку — павутинну нитку з гачком. На прірві згодиться. "
					+ "Як зітреться — приходь, полагоджу.", List.of(Story.bye()));
			return;
		}
		List<ForestStory.Opt> o = new ArrayList<>();
		int[] order = {1, 2, 3};
		int shift = Math.floorMod(p.getUUID().hashCode() + stage, 3);
		for (int i = 0; i < 3; i++) {
			int idx = order[(i + shift) % 3];
			boolean right = idx == 1;
			o.add(Story.opt(q[stage][idx], () -> {
				if (right)
					loom(p, w, stage + 1);
				else
					Story.say(p, w, "Ні-ні, так порвемо. Подумай ще.", List.of(Story.opt("Спробувати знову", () -> loom(p, w, stage)), Story.bye()));
			}));
		}
		Story.say(p, w, q[stage][0], o);
	}

	private static void talkTraveler(SettlerEntity t, ServerPlayer p, String role) {
		if (role.equals("traveler_cocoon")) {
			Story.say(p, t, "Ти живий?! Витягни мене з цього клубка... Дякую. Слухай: до гнізда йди східною стіною, там павуки рідше. "
					+ "А сигнальні нитки на третьому ярусі переступай — не торкайся.", List.of(Story.opt("Вибирайся нагору", () -> {
						Story.setRole(t, "traveler_free");
						Story.setHome(t, p.blockPosition().above(42));
						Adventurer.award(p, "k3_traveler", 20);
					}), Story.bye()));
			return;
		}
		Story.say(p, t, "Я вже майже нагорі. Дякую, що не пройшов мимо.", List.of(Story.bye()));
	}

	// ================================================================ сюжетні тригери

	private static void watch(ServerPlayer p) {
		if (!Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		// чутка про майстра — коли гравець уже трохи помандрував
		if (!Quests.isStarted(p, Quest.SHIP_K0) && p.tickCount % 400 == 13 && Adventurer.level(p) >= 2) {
			BlockPos at = Story.anchor(level, YARD, p.blockPosition(), 300, 650, b -> b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_TAIGA));
			Story.step(p, Quest.SHIP_K0, 0, at);
			Story.note(p, "Чутка з дороги: у лісі старий майстер лагодить корабель, що колись літав. Кажуть — за "
					+ Math.round(Story.hdist(p, at)) + " кроків звідси.");
		}
		// K1: прийшов до дуба → вогнища → стяжки
		if (Quests.isActive(p, Quest.SHIP_K1)) {
			CompoundTag oak = Story.state(level, OAK);
			if (oak != null && Story.hdist(p, BlockPos.of(oak.getLong("At"))) < 20) {
				int step = Quests.step(p, Quest.SHIP_K1);
				if (step == 0)
					Story.step(p, Quest.SHIP_K1, 1, null);
				if (step == 1 && Treasures.firesOut(level, oak))
					Story.step(p, Quest.SHIP_K1, 2, null);
				if (step == 2 && oak.getBoolean("Solved"))
					Story.step(p, Quest.SHIP_K1, 3, null);
			}
		}
		// K2: перше знайомство з селищем
		if (Quests.isActive(p, Quest.SHIP_K2) && Quests.step(p, Quest.SHIP_K2) == 0) {
			CompoundTag v = Story.state(level, GNOMES);
			if (v != null && Story.hdist(p, BlockPos.of(v.getLong("At"))) < 24)
				Story.hint(p, "Гномське селище. Старший майстер — у кузні на середній терасі.");
		}
		// K3: сигнальні нитки
		if (Quests.isActive(p, Quest.SHIP_K3)) {
			CompoundTag a = Story.state(level, ABYSS);
			if (a != null)
				for (long t : a.getLongArray("Trip")) {
					BlockPos q = BlockPos.of(t);
					if (q.distSqr(p.blockPosition()) <= 2 && level.getBlockState(q).is(TRIPWIRE)) {
						level.setBlock(q, AIR.defaultBlockState(), 3);
						for (int i = 0; i < 3; i++) {
							var s = EntityType.SPIDER.create(level);
							if (s != null) {
								s.moveTo(q.getX() + i * 2 - 2, q.getY() + 3, q.getZ() + 2, 0, 0);
								s.setTarget(p);
								level.addFreshEntity(s);
							}
						}
						level.playSound(null, q, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 1F, .6F);
						Story.hint(p, "Нитка задзвеніла — павуки почули!");
					}
				}
		}
		// K5: випробувальний політ — дивиться корабель-сутність
		if (Quests.isActive(p, Quest.SHIP_K5) && Quests.step(p, Quest.SHIP_K5) >= 4 && p.getVehicle() instanceof AirShipEntity ship) {
			CompoundTag yard = Story.state(level, YARD);
			int base = yard == null ? 64 : BlockPos.of(yard.getLong("At")).getY();
			CompoundTag d = Story.data(p, "MOSkyShip");
			if (ship.getY() > base + 30 && !d.getBoolean("High")) {
				d.putBoolean("High", true);
				Story.hint(p, "Висота взята! Тепер поверни корабель на землю — плавно.");
			}
			if (d.getBoolean("High") && ship.getY() - Builder.realGround(level, ship.getBlockX(), ship.getBlockZ()) < 4) {
				Story.finish(p, Quest.SHIP_K5, "K5", 180, "Випробувальний політ пройдено: корабель слухає керма.");
				Story.step(p, Quest.SKY_N1, 0, null);
				Story.note(p, "Майстер (кричить знизу): «Бачиш смугу хмар над обрієм? То небесна течія! Підніми корабель понад 230 — і вона візьме тебе в Піднебесся.»");
			}
		}
	}

	// ================================================================ події світу

	@SubscribeEvent
	public static void use(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		BlockPos pos = event.getPos();
		// серцевина поваленого дуба
		CompoundTag oak = Story.state(level, OAK);
		if (oak != null && oak.getLong("Core") == pos.asLong()) {
			event.setCanceled(true);
			if (!oak.getBoolean("Solved")) {
				Story.hint(p, "Корені стискають стовбур — його не взяти, доки на ньому стяжки.");
				return;
			}
			if (Story.data(p, "MOForest").getBoolean("Angry")) {
				Story.hint(p, "Корені стиснулися: ліс не дає дарунка тому, хто рубав живе. Посади саджанець біля стовбура.");
				return;
			}
			if (Story.has(p, "heartwood") || Quests.isDone(p, Quest.SHIP_K1))
				return;
			Story.give(p, Story.token("heartwood", Items.STRIPPED_OAK_LOG, "Серцевина летючого дерева", "Не гниє й тихо відгукується на вітер."));
			level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1F, .6F);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 16, .6, .4, .6, 0);
			Story.note(p, "Тріск дерев стих. Ліс більше не плутає стежку — ти заслужив дозвіл.");
			return;
		}
		// штурвал корабля в майстерні: відчалити
		CompoundTag yard = Story.state(level, YARD);
		if (yard != null && !yard.getBoolean("Departed") && yard.getInt("Stage") >= 5 && pos.distSqr(BlockPos.of(yard.getLong("Helm"))) <= 2) {
			event.setCanceled(true);
			depart(level, yard, p);
		}
	}

	/** Корабель знімається з козлів: блоки зникають, а їх несе сутність, і гравець стає до керма. */
	static void depart(ServerLevel level, CompoundTag yard, ServerPlayer p) {
		BlockPos ship = BlockPos.of(yard.getLong("Ship"));
		for (Piece piece : ship(5)) {
			BlockPos q = ship.offset(piece.x, piece.y, piece.z);
			if (level.getBlockState(q).getBlock() == piece.state.getBlock())
				level.setBlock(q, AIR.defaultBlockState(), 2 | 16);
		}
		yard.putBoolean("Departed", true);
		SettlementData.get(level).changed();
		AirShipEntity e = AirShipEntity.spawn(level, Vec3.atBottomCenterOf(ship), 0);
		if (e != null)
			p.startRiding(e, true);
		Story.hint(p, "W/S — хід, A/D — поворот, пробіл — угору, Ctrl — униз, Shift — зійти на палубу (корабель зависне).");
	}

	/** Ліс гнівається, коли поруч із поваленим дубом рубають живі дерева. */
	@SubscribeEvent
	public static void chop(BlockEvent.BreakEvent event) {
		if (!(event.getPlayer() instanceof ServerPlayer p) || p.isCreative() || !event.getState().is(BlockTags.LOGS) || !Story.overworld(p))
			return;
		if (!Quests.isActive(p, Quest.SHIP_K1) || Story.has(p, "heartwood"))
			return;
		CompoundTag oak = Story.state(p.serverLevel(), OAK);
		if (oak == null || BlockPos.of(oak.getLong("At")).distSqr(event.getPos()) > 48 * 48)
			return;
		if (event.getState().is(DARK_OAK_LOG) && BlockPos.of(oak.getLong("At")).distSqr(event.getPos()) < 16 * 16)
			return;
		Story.data(p, "MOForest").putBoolean("Angry", true);
		p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 600, 1));
		p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
		Story.hint(p, "Ліс загудів, мов сердитий вулик. Тут рубають тільки те, що впало саме.");
	}

	@SubscribeEvent
	public static void plant(BlockEvent.EntityPlaceEvent event) {
		if (!(event.getEntity() instanceof ServerPlayer p) || !event.getPlacedBlock().is(BlockTags.SAPLINGS) || !Story.overworld(p))
			return;
		CompoundTag oak = Story.state(p.serverLevel(), OAK);
		if (oak == null || BlockPos.of(oak.getLong("At")).distSqr(event.getPos()) > 30 * 30)
			return;
		if (Story.data(p, "MOForest").getBoolean("Angry")) {
			Story.data(p, "MOForest").putBoolean("Angry", false);
			Story.hint(p, "Ліс затих. Саджанець прийнявся — тебе простили.");
		}
	}

	static boolean departed(ServerLevel level) {
		CompoundTag yard = Story.state(level, YARD);
		return yard != null && yard.getBoolean("Departed");
	}

	static Level overworld(ServerLevel any) {
		return any.getServer().overworld();
	}
}
