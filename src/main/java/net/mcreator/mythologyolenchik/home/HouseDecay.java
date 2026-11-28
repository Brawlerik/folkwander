package net.mcreator.mythologyolenchik.home;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.world.entity.item.ItemEntity;

import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Containers;
import net.minecraft.world.Container;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.item.DomovykNotesItem;
import net.mcreator.mythologyolenchik.entity.DomovykEntity;

import javax.annotation.Nullable;

import java.util.function.Predicate;
import java.util.Set;
import java.util.Map;
import java.util.List;
import java.util.Iterator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.ArrayList;
import java.lang.reflect.Field;

/**
 * Занепад дому й лиха в хаті без задобреного Домовика.
 *
 * Дім гравця — хата навколо ліжка, де він востаннє спав (HomeScanner). Якщо в хаті живе Домовик, хата — його дім,
 * і лиха "насилає" він сам (DomovykEntity): поки не задобрений — лиха тривають, задобрений — їх немає, а пил,
 * павутиння й мишачу нору він прибирає віником, зів'ялі квіти оживляє. Убив Домовика — хата миттю занепадає (ruin).
 *
 * Раз на CHECK_INTERVAL з імовірністю DECAY_CHANCE стається одне лихо (зважений вибір; неможливе — пробуємо інше):
 *  мишача нора в дерев'яній стіні (одна на хату), їжа псується (цвілий хліб, кисле молоко, гниле м'ясо),
 *  вночі рипають двері й чути кроки, піч згасає (і не розгориться, поки не перекладеш паливо чи те, що плавиться),
 *  квіти у вазонах в'януть (HomeMemory пам'ятає, які), рідше — пил на підлозі й павутиння в кутах.
 *
 * Гравцям поруч рахуються лиха (persisted NBT). Коли їх назбирається TROUBLES_FOR_HINT, а гравець ще не знає обряду,
 * приходить підказка: "може, у селищі хтось знає, що робити?" — там живе мудрий старець (village/ElderEntity).
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class HouseDecay {
	public static final int CHECK_INTERVAL = 600; // 30 с
	public static final float DECAY_CHANCE = 0.5F;
	public static final int TROUBLES_FOR_HINT = 6;
	public static final int MAX_MOUSE_HOLES = 1;
	public static final String TROUBLES_TAG = "mythology_olenchik_troubles";
	public static final String NEXT_HINT_TAG = "mythology_olenchik_next_hint";
	public static final String ELDER_TALKED_TAG = "mythology_olenchik_elder_talked";
	/** Які саме лиха гравець бачив (біти за Trouble.ordinal()) — про них він розповідає старцеві. */
	public static final String TROUBLE_KINDS_TAG = "mythology_olenchik_trouble_kinds";
	/** Порядок бітів у TROUBLE_KINDS_TAG (як у Trouble). */
	public static final int KIND_MOUSE_HOLE = 0, KIND_SPOIL = 1, KIND_NIGHT_NOISES = 2, KIND_FURNACE = 3, KIND_FLOWERS = 4, KIND_DUST = 5, KIND_WEB = 6;

	private record Cached(HomeScanner.Home home, long time) {
	}

	private static final Map<GlobalPos, Cached> CACHE = new HashMap<>();

	private HouseDecay() {
	}

	public static Block dust() {
		return HomeContent.dust;
	}

	// ------------------------------------------------------------------ хати гравців (біля ліжка)

	@SubscribeEvent
	public static void onLevelTick(TickEvent.LevelTickEvent event) {
		if (!(event.level instanceof ServerLevel level))
			return;
		deadFurnaceTick(level, event.phase);
		if (event.phase != TickEvent.Phase.END || level.getGameTime() % CHECK_INTERVAL != 0)
			return;
		Set<BlockPos> handled = new HashSet<>();
		for (ServerPlayer player : level.players()) {
			BlockPos bed = player.getRespawnPosition();
			if (bed == null || player.getRespawnDimension() != level.dimension() || !level.isLoaded(bed) || !level.getBlockState(bed).is(BlockTags.BEDS))
				continue;
			if (!handled.add(bed))
				continue;
			HomeScanner.Home home = homeAt(level, bed);
			if (home.outdoors || hasDomovyk(level, home))
				continue;
			decayStep(level, home, level.random);
			// звідси прогнали господаря — лихо вдвічі частіше
			if (HomeMemory.get(level).isCursed(bed))
				decayStep(level, home, level.random);
		}
		if (level.getGameTime() % (CHECK_INTERVAL * 20L) == 0)
			CACHE.values().removeIf(c -> level.getGameTime() - c.time > CHECK_INTERVAL * 4L);
	}

	private static HomeScanner.Home homeAt(ServerLevel level, BlockPos origin) {
		GlobalPos key = GlobalPos.of(level.dimension(), origin);
		Cached c = CACHE.get(key);
		if (c == null || level.getGameTime() - c.time > CHECK_INTERVAL * 2L) {
			c = new Cached(HomeScanner.scan(level, origin), level.getGameTime());
			CACHE.put(key, c);
		}
		return c.home;
	}

	/** У хаті живе Домовик — тоді хатою займається він (див. DomovykEntity). */
	private static boolean hasDomovyk(ServerLevel level, HomeScanner.Home home) {
		return !level.getEntitiesOfClass(DomovykEntity.class, home.bounds.inflate(4), d -> {
			BlockPos h = d.getHome();
			return home.contains(d.blockPosition()) || (h != null && (home.contains(h) || home.contains(h.above())));
		}).isEmpty();
	}

	// ------------------------------------------------------------------ лиха

	private enum Trouble {
		MOUSE_HOLE(14), SPOIL(14), NIGHT_NOISES(12), FURNACE(10), FLOWERS(9), DUST(8), WEB(6);

		final int weight;

		Trouble(int weight) {
			this.weight = weight;
		}
	}

	/** Одне лихо (з імовірністю DECAY_CHANCE). Якщо вибране неможливе (нема печі, квітів...) — пробуємо інші. */
	public static void decayStep(ServerLevel level, HomeScanner.Home home, RandomSource random) {
		if (home.outdoors || random.nextFloat() > DECAY_CHANCE)
			return;
		List<Trouble> pool = new ArrayList<>(List.of(Trouble.values()));
		while (!pool.isEmpty()) {
			int total = 0;
			for (Trouble t : pool)
				total += t.weight;
			int roll = random.nextInt(total);
			Trouble chosen = pool.get(0);
			for (Trouble t : pool) {
				if ((roll -= t.weight) < 0) {
					chosen = t;
					break;
				}
			}
			String notice = happen(level, home, random, chosen);
			if (notice != null) {
				noteTrouble(level, home, notice.isEmpty() ? null : notice, chosen);
				return;
			}
			pool.remove(chosen);
		}
	}

	/** Повертає null — не вийшло; "" — сталося тихо; інакше текст для гравців поруч. */
	@Nullable
	private static String happen(ServerLevel level, HomeScanner.Home home, RandomSource random, Trouble t) {
		switch (t) {
			case DUST -> {
				if (count(level, home, HomeContent.dust) >= Math.max(3, home.standCells.size() / 5))
					return null;
				return placeRandom(level, new ArrayList<>(home.standCells), p -> canDustAt(level, p), HomeContent.dust.defaultBlockState(), random, 1) > 0 ? "" : null;
			}
			case WEB -> {
				if (count(level, home, Blocks.COBWEB) >= Math.max(2, home.cells.size() / 50))
					return null;
				return placeRandom(level, new ArrayList<>(home.cells), p -> canWebAt(level, home, p), Blocks.COBWEB.defaultBlockState(), random, 1) > 0
						? "§7У кутку під стелею звисає свіже павутиння..."
						: null;
			}
			case MOUSE_HOLE -> {
				return makeMouseHole(level, home, random) ? "§7У стіні щось шкрябає... Здається, завелися миші." : null;
			}
			case SPOIL -> {
				return spoilFood(level, home, random);
			}
			case NIGHT_NOISES -> {
				return nightNoises(level, home, random) ? "§7Уночі хатою хтось ходить, рипнули двері..." : null;
			}
			case FURNACE -> {
				return putOutFurnace(level, home, random) ? "§7Піч раптом згасла й захолола... Сама вже не розгориться." : null;
			}
			case FLOWERS -> {
				return witherFlowers(level, home, random) ? "§7Квіти у вазоні зів'яли за одну ніч." : null;
			}
		}
		return null;
	}

	private static boolean canDustAt(ServerLevel level, BlockPos p) {
		return level.getBlockState(p).isAir() && HomeContent.dust.defaultBlockState().canSurvive(level, p);
	}

	/** Павутиння — під стелею: над клітинкою суцільний блок, поруч стіна (або кут). */
	private static boolean canWebAt(ServerLevel level, HomeScanner.Home home, BlockPos p) {
		if (!level.getBlockState(p).isAir() || HomeScanner.isPassable(level, p.above()))
			return false;
		for (Direction d : Direction.Plane.HORIZONTAL)
			if (!HomeScanner.isPassable(level, p.relative(d)))
				return true;
		return false;
	}

	private static int count(ServerLevel level, HomeScanner.Home home, Block block) {
		int n = 0;
		for (BlockPos p : home.cells)
			if (level.getBlockState(p).is(block))
				n++;
		return n;
	}

	private static int placeRandom(ServerLevel level, List<BlockPos> candidates, Predicate<BlockPos> ok, BlockState state, RandomSource random, int amount) {
		int placed = 0;
		for (int tries = 0; tries < 60 && placed < amount && !candidates.isEmpty(); tries++) {
			BlockPos p = candidates.remove(random.nextInt(candidates.size()));
			if (ok.test(p)) {
				level.setBlock(p, state, 3);
				placed++;
			}
		}
		return placed;
	}

	/**
	 * Миші прогризають нору внизу дерев'яної стіни — одна нора на хату, лише на рівні підлоги
	 * (найнижчий поверх, і під норою звичайна підлога, а не піч, скриня чи стіл).
	 */
	private static boolean makeMouseHole(ServerLevel level, HomeScanner.Home home, RandomSource random) {
		if (count(level, home, HomeContent.mouseHole) >= MAX_MOUSE_HOLES)
			return false;
		int floorY = Integer.MAX_VALUE;
		for (BlockPos p : home.standCells)
			floorY = Math.min(floorY, p.getY());
		List<BlockPos> cells = new ArrayList<>();
		for (BlockPos p : home.standCells)
			if (p.getY() == floorY)
				cells.add(p);
		for (int tries = 0; tries < 60 && !cells.isEmpty(); tries++) {
			BlockPos p = cells.remove(random.nextInt(cells.size()));
			BlockPos below = p.below();
			BlockState floor = level.getBlockState(below);
			if (!level.getBlockState(p).isAir() || !floor.isCollisionShapeFullBlock(level, below) || level.getBlockEntity(below) != null)
				continue;
			for (Direction d : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
				BlockPos wall = p.relative(d);
				if (!home.contains(wall) && MouseHoleBlock.isWoodenWall(level, wall) && level.getBlockState(wall.below()).isCollisionShapeFullBlock(level, wall.below())) {
					level.setBlock(p, HomeContent.mouseHole.defaultBlockState().setValue(MouseHoleBlock.FACING, d.getOpposite()), 3);
					level.sendParticles(ParticleTypes.ASH, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.01);
					level.playSound(null, p, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6f, 1.6f);
					return true;
				}
			}
		}
		return false;
	}

	@Nullable
	private static Container containerAt(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (s.getBlock() instanceof ChestBlock chest)
			return ChestBlock.getContainer(chest, s, level, pos, true);
		return level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel ? barrel : null;
	}

	private static final Set<Item> ROTTING = Set.of(Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON, Items.RABBIT, Items.COD, Items.SALMON, Items.COOKED_BEEF,
			Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN, Items.COOKED_MUTTON, Items.COOKED_RABBIT, Items.COOKED_COD, Items.COOKED_SALMON, Items.RABBIT_STEW, Items.MUSHROOM_STEW,
			Items.BEETROOT_SOUP);

	/** Що з чого стає: хліб і пиріг — цвілий хліб, молоко — кисле молоко, м'ясо й страви — гниле м'ясо. */
	@Nullable
	private static Item spoiledOf(ItemStack st) {
		if (st.is(Items.MILK_BUCKET))
			return HomeContent.sourMilk;
		if (st.is(Items.BREAD) || st.is(Items.PUMPKIN_PIE) || st.is(Items.CAKE))
			return HomeContent.moldyBread;
		if (ROTTING.contains(st.getItem()))
			return Items.ROTTEN_FLESH;
		return null;
	}

	/** Їжа в скрині псується: 1-3 шматки перетворюються на зіпсовані. */
	@Nullable
	private static String spoilFood(ServerLevel level, HomeScanner.Home home, RandomSource random) {
		List<BlockPos> containers = new ArrayList<>();
		for (BlockPos p : home.blocks) {
			BlockEntity be = level.getBlockEntity(p);
			if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity)
				containers.add(p);
		}
		while (!containers.isEmpty()) {
			BlockPos pos = containers.remove(random.nextInt(containers.size()));
			Container c = containerAt(level, pos);
			if (c == null)
				continue;
			List<Integer> slots = new ArrayList<>();
			for (int i = 0; i < c.getContainerSize(); i++)
				if (spoiledOf(c.getItem(i)) != null)
					slots.add(i);
			if (slots.isEmpty())
				continue;
			int slot = slots.get(random.nextInt(slots.size()));
			ItemStack st = c.getItem(slot);
			Item result = spoiledOf(st);
			boolean milk = st.is(Items.MILK_BUCKET);
			int n = milk ? 1 : Math.min(st.getCount(), 1 + random.nextInt(3));
			st.shrink(n);
			c.setItem(slot, st);
			ItemStack spoiled = new ItemStack(result, n);
			for (int i = 0; i < c.getContainerSize() && !spoiled.isEmpty(); i++) {
				ItemStack o = c.getItem(i);
				if (o.isEmpty()) {
					c.setItem(i, spoiled);
					spoiled = ItemStack.EMPTY;
				} else if (ItemStack.isSameItemSameTags(o, spoiled) && o.getCount() < o.getMaxStackSize()) {
					int add = Math.min(spoiled.getCount(), o.getMaxStackSize() - o.getCount());
					o.grow(add);
					spoiled.shrink(add);
				}
			}
			if (!spoiled.isEmpty())
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, spoiled);
			c.setChanged();
			if (milk)
				return "§7Молоко в скрині скисло...";
			if (result == HomeContent.moldyBread)
				return "§7Хліб у скрині взявся цвіллю...";
			return "§7Із комори тягне чимось зіпсованим...";
		}
		return null;
	}

	/** Вночі самі рипають і відчиняються двері, хатою чути кроки. */
	private static boolean nightNoises(ServerLevel level, HomeScanner.Home home, RandomSource random) {
		if (level.isDay())
			return false;
		List<BlockPos> doors = new ArrayList<>();
		for (BlockPos p : home.blocks) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
				if (HorseshoeBlock.protects(level, p))
					return false; // підкова над дверима — лихо не переходить порогу
				if (DoorBlock.isWoodenDoor(s))
					doors.add(p);
			}
		}
		BlockPos where = home.standCells.isEmpty() ? home.origin : home.standCells.get(random.nextInt(home.standCells.size()));
		for (int i = 0; i < 4; i++)
			level.playSound(null, where.getX() + random.nextInt(3) - 1, where.getY(), where.getZ() + random.nextInt(3) - 1, SoundEvents.WOOD_STEP, SoundSource.AMBIENT, 0.5f, 0.7f);
		if (!doors.isEmpty()) {
			BlockPos d = doors.get(random.nextInt(doors.size()));
			BlockState s = level.getBlockState(d);
			((DoorBlock) s.getBlock()).setOpen(null, level, s, d, !s.getValue(DoorBlock.OPEN));
			level.playSound(null, d, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.AMBIENT, 0.8f, 0.55f);
		}
		return true;
	}

	// ------------------------------------------------------------------ згасла піч

	@Nullable
	private static Field furnaceDataField;

	@Nullable
	public static ContainerData furnaceData(AbstractFurnaceBlockEntity furnace) {
		try {
			if (furnaceDataField == null) {
				for (Field f : AbstractFurnaceBlockEntity.class.getDeclaredFields()) {
					if (f.getType() == ContainerData.class) {
						f.setAccessible(true);
						furnaceDataField = f;
					}
				}
			}
			return furnaceDataField == null ? null : (ContainerData) furnaceDataField.get(furnace);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}

	/** Позначка на паливі згаслої печі: поки вона є, паливо не горить (FurnaceFuelBurnTimeEvent дає 0). */
	public static final String DEAD_FUEL_TAG = "mythology_olenchik_dead_fuel";

	public static boolean isDeadFuel(ItemStack stack) {
		return !stack.isEmpty() && stack.hasTag() && stack.getTag().getBoolean(DEAD_FUEL_TAG);
	}

	/** Знімає позначку (паливо знову звичайне — горить і складається в стос з іншим). */
	public static void clearDeadFuel(ItemStack stack) {
		if (!stack.isEmpty() && stack.hasTag() && stack.getTag().contains(DEAD_FUEL_TAG)) {
			stack.getTag().remove(DEAD_FUEL_TAG);
			if (stack.getTag().isEmpty())
				stack.setTag(null);
		}
	}

	/**
	 * Гасить запалену піч у хаті — одразу: вогонь зникає, плавлення скидається.
	 * Паливо лишається в комірці, але позначене: не горить, поки гравець не перекладе паливо чи те, що плавиться.
	 */
	private static boolean putOutFurnace(ServerLevel level, HomeScanner.Home home, RandomSource random) {
		List<AbstractFurnaceBlockEntity> lit = new ArrayList<>();
		for (BlockPos p : home.blocks) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof AbstractFurnaceBlock && s.getValue(BlockStateProperties.LIT) && level.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity f)
				lit.add(f);
		}
		if (lit.isEmpty())
			return false;
		AbstractFurnaceBlockEntity furnace = lit.get(random.nextInt(lit.size()));
		ContainerData data = furnaceData(furnace);
		if (data == null)
			return false;
		data.set(0, 0); // litTime = 0
		data.set(2, 0); // cookingProgress = 0
		BlockPos p = furnace.getBlockPos();
		ItemStack fuel = furnace.getItem(1);
		if (!fuel.isEmpty())
			fuel.getOrCreateTag().putBoolean(DEAD_FUEL_TAG, true);
		// сама піч цього не помітить (вона вже вважає себе згаслою) — гасимо вогонь на блоці вручну
		BlockState state = level.getBlockState(p);
		level.setBlock(p, state.setValue(BlockStateProperties.LIT, false), 3);
		furnace.setChanged();
		HomeMemory.get(level).killFurnace(p, furnace.getItem(0), fuel);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, 8, 0.2, 0.1, 0.2, 0.02);
		level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 0.8f);
		return true;
	}

	/** Позначене паливо згаслої печі не горить. */
	@SubscribeEvent
	public static void onFuelBurnTime(FurnaceFuelBurnTimeEvent event) {
		if (isDeadFuel(event.getItemStack()))
			event.setBurnTime(0);
	}

	/** Позначка живе лише в печі: що гравець витяг (у руку, в інвентар) — знову звичайне паливо. */
	@SubscribeEvent
	public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide())
			return;
		Player player = event.player;
		ItemStack carried = player.containerMenu.getCarried();
		if (isDeadFuel(carried))
			clearDeadFuel(carried);
		if (player.tickCount % 20 == 0)
			for (int i = 0; i < player.getInventory().getContainerSize(); i++)
				clearDeadFuel(player.getInventory().getItem(i));
	}

	/** Паливо випало (піч зламали) — теж знову звичайне. */
	@SubscribeEvent
	public static void onItemJoin(EntityJoinLevelEvent event) {
		if (!event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity item && isDeadFuel(item.getItem())) {
			ItemStack st = item.getItem().copy();
			clearDeadFuel(st);
			item.setItem(st);
		}
	}

	/**
	 * Згасла піч: стежимо, чи гравець переклав вхід або паливо. Щойно переклав — з палива знімається позначка, піч знову робоча.
	 */
	private static void deadFurnaceTick(ServerLevel level, TickEvent.Phase phase) {
		if (phase != TickEvent.Phase.END || level.getGameTime() % 5 != 0)
			return;
		HomeMemory memory = HomeMemory.get(level);
		if (memory.deadFurnaces.isEmpty())
			return;
		Iterator<Map.Entry<BlockPos, HomeMemory.DeadFurnace>> it = memory.deadFurnaces.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<BlockPos, HomeMemory.DeadFurnace> e = it.next();
			BlockPos pos = e.getKey();
			if (!level.isLoaded(pos))
				continue;
			if (!(level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace)) {
				it.remove();
				memory.setDirty();
				continue;
			}
			ItemStack fuel = furnace.getItem(1);
			boolean inputSame = ItemStack.matches(e.getValue().input(), furnace.getItem(0));
			if (!inputSame || !isDeadFuel(fuel)) {
				clearDeadFuel(fuel); // гравець переклав — піч знову робоча
				furnace.setChanged();
				it.remove();
				memory.setDirty();
			}
		}
	}

	// ------------------------------------------------------------------ зів'ялі квіти

	/** Квітка у вазоні в'яне (стає сухим кущем); яка це була квітка — пам'ятає HomeMemory. */
	private static boolean witherFlowers(ServerLevel level, HomeScanner.Home home, RandomSource random) {
		List<BlockPos> pots = new ArrayList<>();
		for (BlockPos p : home.blocks) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof FlowerPotBlock pot && pot.getContent() != Blocks.AIR && !s.is(Blocks.POTTED_DEAD_BUSH) && !s.is(Blocks.POTTED_CACTUS))
				pots.add(p);
		}
		if (pots.isEmpty())
			return false;
		BlockPos p = pots.get(random.nextInt(pots.size()));
		HomeMemory.get(level).witherPot(p, level.getBlockState(p).getBlock());
		level.setBlock(p, Blocks.POTTED_DEAD_BUSH.defaultBlockState(), 3);
		level.sendParticles(ParticleTypes.ASH, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 6, 0.15, 0.15, 0.15, 0.01);
		return true;
	}

	/** Зів'ялий вазон у хаті, який можна оживити (або null). Забуті/зламані вазони прибираються з пам'яті. */
	@Nullable
	public static BlockPos findWitheredPot(ServerLevel level, HomeScanner.Home home) {
		HomeMemory memory = HomeMemory.get(level);
		for (BlockPos p : new ArrayList<>(memory.witheredPots.keySet())) {
			if (!home.blocks.contains(p) || !level.isLoaded(p))
				continue;
			if (!level.getBlockState(p).is(Blocks.POTTED_DEAD_BUSH) || memory.witheredOriginal(p) == null) {
				memory.forgetPot(p);
				continue;
			}
			return p;
		}
		return null;
	}

	/** Оживляє квітку, що була у вазоні. */
	public static boolean revivePot(ServerLevel level, BlockPos p) {
		HomeMemory memory = HomeMemory.get(level);
		Block original = memory.witheredOriginal(p);
		memory.forgetPot(p);
		if (original == null || !level.getBlockState(p).is(Blocks.POTTED_DEAD_BUSH))
			return false;
		level.setBlock(p, original.defaultBlockState(), 3);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.01);
		level.playSound(null, p, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
		return true;
	}

	// ------------------------------------------------------------------ лічильник лих і підказка про селище

	private static CompoundTag persisted(Player p) {
		CompoundTag data = p.getPersistentData();
		if (!data.contains(Player.PERSISTED_NBT_TAG))
			data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
		return data.getCompound(Player.PERSISTED_NBT_TAG);
	}

	public static int getTroubles(Player p) {
		return persisted(p).getInt(TROUBLES_TAG);
	}

	public static int getTroubleKinds(Player p) {
		return persisted(p).getInt(TROUBLE_KINDS_TAG);
	}

	public static boolean hasTalkedToElder(Player p) {
		return persisted(p).getBoolean(ELDER_TALKED_TAG);
	}

	public static void setTalkedToElder(Player p) {
		persisted(p).putBoolean(ELDER_TALKED_TAG, true);
	}

	/** Лихо сталося: гравцям поруч — повідомлення й +1 до лічильника; іноді — підказка, де шукати допомоги. */
	private static void noteTrouble(ServerLevel level, HomeScanner.Home home, @Nullable String notice, Trouble kind) {
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, home.bounds.inflate(24))) {
			if (notice != null)
				p.displayClientMessage(Component.literal(notice), true);
			CompoundTag tag = persisted(p);
			int troubles = tag.getInt(TROUBLES_TAG) + 1;
			tag.putInt(TROUBLES_TAG, troubles);
			tag.putInt(TROUBLE_KINDS_TAG, tag.getInt(TROUBLE_KINDS_TAG) | (1 << kind.ordinal()));
			if (troubles >= 3 && !DomovykNotesItem.knowsRitual(p) && !DomovykEntity.hadDomovyk(p))
				net.mcreator.mythologyolenchik.quest.Quests.start(p, net.mcreator.mythologyolenchik.quest.Quest.TROUBLES);
			if (DomovykNotesItem.knowsRitual(p))
				continue;
			int next = tag.contains(NEXT_HINT_TAG) ? tag.getInt(NEXT_HINT_TAG) : TROUBLES_FOR_HINT;
			if (troubles < next)
				continue;
			tag.putInt(NEXT_HINT_TAG, troubles + 10);
			if (!hasTalkedToElder(p)) {
				p.sendSystemMessage(Component.literal("§6Хата наче занепадає: миші, псується їжа, гасне піч... Без господаря в домі ладу немає."));
				p.sendSystemMessage(Component.literal("§7Може, хтось у селищі знає, що з цим робити? Кажуть, у селищах живуть мудрі старці."));
			} else {
				p.sendSystemMessage(Component.literal("§7Ви згадуєте слова старця: про духів дому найбільше знають відьми з боліт..."));
			}
		}
	}

	// ------------------------------------------------------------------ загибель Домовика і прибирання

	/** Домовика вбито: хата миттю вкривається пилом і павутинням, у стінах заводяться миші. */
	public static void ruin(ServerLevel level, HomeScanner.Home home) {
		if (home.outdoors)
			return;
		RandomSource random = level.random;
		for (BlockPos p : home.standCells) {
			if (random.nextFloat() < 0.6F && canDustAt(level, p)) {
				level.setBlock(p, HomeContent.dust.defaultBlockState(), 3);
				if (random.nextInt(4) == 0)
					level.sendParticles(ParticleTypes.ASH, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.01);
			}
		}
		for (BlockPos p : home.cells)
			if (random.nextFloat() < 0.45F && canWebAt(level, home, p))
				level.setBlock(p, Blocks.COBWEB.defaultBlockState(), 3);
		makeMouseHole(level, home, random);
		witherFlowers(level, home, random);
		putOutFurnace(level, home, random);
		BlockPos o = home.origin;
		level.playSound(null, o, SoundEvents.SOUL_ESCAPE, SoundSource.AMBIENT, 2f, 0.6f);
		level.playSound(null, o, SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 1.5f, 0.8f);
	}

	/** Чи це безлад, який Домовик прибирає віником: пил, павутиння, мишача нора. */
	public static boolean isMess(BlockState s) {
		return s.is(HomeContent.dust) || s.is(Blocks.COBWEB) || s.is(HomeContent.mouseHole);
	}

	/** Увесь безлад у хаті. */
	public static List<BlockPos> findMess(ServerLevel level, HomeScanner.Home home) {
		List<BlockPos> mess = new ArrayList<>();
		for (BlockPos p : home.cells)
			if (isMess(level.getBlockState(p)))
				mess.add(p);
		return mess;
	}

	/** Прибирає один безлад (змітає пил/павутиння, замазує нору). */
	public static boolean cleanAt(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		if (!isMess(s))
			return false;
		level.removeBlock(p, false);
		level.sendParticles(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.01);
		if (s.is(HomeContent.mouseHole))
			level.playSound(null, p, SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.7f, 1.1f);
		else
			level.playSound(null, p, SoundEvents.BRUSH_GENERIC, SoundSource.NEUTRAL, 0.6f, 1.2f);
		return true;
	}

	/** У доглянутій хаті теж зрідка набирається пилу чи павутиння (без лиха й повідомлень) — Домовикові є що замітати. */
	public static boolean lightMess(ServerLevel level, HomeScanner.Home home, RandomSource random) {
		if (home.outdoors)
			return false;
		if (random.nextBoolean())
			return count(level, home, HomeContent.dust) < 2 && placeRandom(level, new ArrayList<>(home.standCells), p -> canDustAt(level, p), HomeContent.dust.defaultBlockState(), random, 1) > 0;
		return count(level, home, Blocks.COBWEB) < 1 && placeRandom(level, new ArrayList<>(home.cells), p -> canWebAt(level, home, p), Blocks.COBWEB.defaultBlockState(), random, 1) > 0;
	}

	/** Миттєве прибирання одного безладу (запасний шлях, якщо Домовик не може дійти). */
	public static boolean cleanStep(ServerLevel level, HomeScanner.Home home, RandomSource random) {
		List<BlockPos> mess = findMess(level, home);
		if (mess.isEmpty())
			return false;
		return cleanAt(level, mess.get(random.nextInt(mess.size())));
	}
}
