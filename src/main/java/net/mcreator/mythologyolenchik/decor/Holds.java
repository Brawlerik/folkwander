package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Начиння, яке тримає речі й показує їх на моделі (ТЗ IV.56, IV.60, V.3, V.5):
 * <ul>
 * <li>{@link Yoke} — коромисло на стіні: по відру з кожного боку (дерев'яне чи залізне, порожнє чи з водою);</li>
 * <li>{@link Trough} — корито: вода й корм; тварини підходять, їдять, а дорослі після того паруються (ванільне розмноження);</li>
 * <li>{@link Grill} — мангал: 4 шампури, паливо й жар (сильний / помірний / слабкий), м'ясо рум'яниться й може підгоріти;</li>
 * <li>{@link Net} — рибальська сіть між кілками у воді: сама ловить до 4 риб, рветься від уловів, латається нитками.</li>
 * </ul>
 * Генерація ставить їх без вмісту; при першому тику згенероване начиння «оживає» (відра, вода й корм), поставлене
 * гравцем — лишається порожнім.
 */
public final class Holds {
	private Holds() {}

	public static BlockEntityType<Yoke> YOKE;
	public static BlockEntityType<Trough> TROUGH;
	public static BlockEntityType<Grill> GRILL;
	public static BlockEntityType<Net> NET;
	public static Item BURNT, MUSHROOMS;

	static void say(Player p, String s) {
		p.displayClientMessage(Component.literal(s), true);
	}

	/** Яким боком (уздовж довгої осі блока) клацнули: 0 — лівий, 1 — правий. */
	static int side(BlockEntity be, Vec3 hit) {
		Direction along = be.getBlockState().getValue(DecorBlock.FACING).getClockWise();
		BlockPos p = be.getBlockPos();
		double t = (hit.x - p.getX() - .5) * along.getStepX() + (hit.z - p.getZ() - .5) * along.getStepZ();
		return t < 0 ? 0 : 1;
	}

	/** Точка вздовж короткої осі (0..1), куди клацнули, — для вибору шампура. */
	static double depth(BlockEntity be, Vec3 hit) {
		Direction f = be.getBlockState().getValue(DecorBlock.FACING);
		BlockPos p = be.getBlockPos();
		double t = (hit.x - p.getX() - .5) * f.getStepX() + (hit.z - p.getZ() - .5) * f.getStepZ();
		return .5 - t; // north-модель: z росте від переду (0) до заду (1)
	}

	// ================================================================== спільна основа
	public abstract static class Hold extends BlockEntity {
		protected final ItemStack[] items;
		/** false — щойно з генерації, вміст ще не розкладено. */
		protected boolean init;

		Hold(BlockEntityType<?> type, BlockPos pos, BlockState st, int slots) {
			super(type, pos, st);
			items = new ItemStack[slots];
			java.util.Arrays.fill(items, ItemStack.EMPTY);
		}

		public ItemStack item(int i) {
			return items[i];
		}

		public int slots() {
			return items.length;
		}

		void sync() {
			setChanged();
			if (level != null && !level.isClientSide)
				level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
		}

		void give(Player p, ItemStack s) {
			if (!p.getInventory().add(s))
				p.drop(s, false);
		}

		void dropAll() {
			if (level == null || level.isClientSide)
				return;
			for (int i = 0; i < items.length; i++)
				if (!items[i].isEmpty()) {
					Block.popResource(level, worldPosition, items[i]);
					items[i] = ItemStack.EMPTY;
				}
		}

		/** Перший тик згенерованого блока. */
		void populate() {}

		abstract boolean use(Player p, ItemStack held, BlockHitResult hit);

		void serverTick() {
			if (!init) {
				init = true;
				populate();
				sync();
			}
		}

		@Override
		protected void saveAdditional(CompoundTag tag) {
			super.saveAdditional(tag);
			tag.putBoolean("Init", init);
			for (int i = 0; i < items.length; i++)
				if (!items[i].isEmpty())
					tag.put("Slot" + i, items[i].save(new CompoundTag()));
		}

		@Override
		public void load(CompoundTag tag) {
			super.load(tag);
			init = tag.getBoolean("Init");
			for (int i = 0; i < items.length; i++) {
				CompoundTag t = tag.getCompound("Slot" + i);
				items[i] = t.isEmpty() ? ItemStack.EMPTY : ItemStack.of(t);
			}
		}

		@Override
		public CompoundTag getUpdateTag() {
			return saveWithoutMetadata();
		}

		@Override
		public ClientboundBlockEntityDataPacket getUpdatePacket() {
			return ClientboundBlockEntityDataPacket.create(this);
		}
	}

	static <T extends BlockEntity> BlockEntityTicker<T> ticker(Level level) {
		return level.isClientSide ? null : (l, p, s, be) -> {
			if (be instanceof Hold h)
				h.serverTick();
		};
	}

	/** Гравець поставив — нічого не розкладати. */
	static void placed(Level level, BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof Hold h) {
			h.init = true;
			h.setChanged();
		}
	}

	// ================================================================== коромисло
	public static final class Yoke extends Hold {
		public Yoke(BlockPos pos, BlockState st) {
			super(YOKE, pos, st, 2);
		}

		static boolean bucket(ItemStack s) {
			return s.is(Items.BUCKET) || s.is(Items.WATER_BUCKET) || s.is(Items.MILK_BUCKET) || s.is(WoodenBucket.EMPTY) || s.is(WoodenBucket.WATER);
		}

		@Override
		void populate() {
			var r = level.random;
			for (int i = 0; i < 2; i++)
				if (r.nextInt(3) != 0)
					items[i] = new ItemStack(r.nextBoolean() ? WoodenBucket.EMPTY : r.nextInt(3) == 0 ? Items.BUCKET : WoodenBucket.WATER);
		}

		@Override
		boolean use(Player p, ItemStack held, BlockHitResult hit) {
			int s = side(this, hit.getLocation());
			if (held.isEmpty()) {
				int i = !items[s].isEmpty() ? s : !items[1 - s].isEmpty() ? 1 - s : -1;
				if (i < 0)
					return false;
				if (!level.isClientSide) {
					give(p, items[i]);
					items[i] = ItemStack.EMPTY;
					level.playSound(null, worldPosition, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, .5F, 1.4F);
					sync();
				}
				return true;
			}
			if (!bucket(held))
				return false;
			int i = items[s].isEmpty() ? s : items[1 - s].isEmpty() ? 1 - s : -1;
			if (i < 0) {
				if (!level.isClientSide)
					say(p, "§7На коромислі вже два відра.");
				return true;
			}
			if (!level.isClientSide) {
				items[i] = held.copyWithCount(1);
				if (!p.getAbilities().instabuild)
					held.shrink(1);
				level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .5F, 1.3F);
				sync();
			}
			return true;
		}
	}

	public static final class YokeBlock extends DecorWallBlock implements EntityBlock {
		public YokeBlock(BlockBehaviour.Properties props, double x0, double y0, double x1, double y1) {
			super(props, x0, y0, x1, y1);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
			return new Yoke(pos, st);
		}

		@Override
		public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState st, BlockEntityType<T> type) {
			return ticker(level);
		}

		@Override
		public net.minecraft.world.InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
			if (level.getBlockEntity(pos) instanceof Yoke y && y.use(p, p.getItemInHand(hand), hit))
				return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
			return net.minecraft.world.InteractionResult.PASS;
		}

		@Override
		public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity who, ItemStack stack) {
			placed(level, pos);
		}

		@Override
		public void onRemove(BlockState st, Level level, BlockPos pos, BlockState next, boolean moving) {
			if (!st.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Hold h)
				h.dropAll();
			super.onRemove(st, level, pos, next, moving);
		}
	}

	// ================================================================== корито
	public static final class Trough extends Hold {
		int water;
		private int clock, eaten;

		public Trough(BlockPos pos, BlockState st) {
			super(TROUGH, pos, st, 1);
		}

		public int water() {
			return water;
		}

		static boolean feed(ItemStack s) {
			return s.is(Items.WHEAT) || s.is(Items.WHEAT_SEEDS) || s.is(Items.CARROT) || s.is(Items.POTATO) || s.is(Items.BEETROOT)
					|| s.is(Items.BEETROOT_SEEDS) || s.is(Items.HAY_BLOCK);
		}

		@Override
		void populate() {
			var r = level.random;
			water = r.nextInt(4);
			if (r.nextBoolean())
				items[0] = new ItemStack(r.nextInt(3) == 0 ? Items.WHEAT_SEEDS : Items.WHEAT, 3 + r.nextInt(6));
		}

		@Override
		boolean use(Player p, ItemStack held, BlockHitResult hit) {
			boolean server = !level.isClientSide;
			if (held.is(Items.WATER_BUCKET) || held.is(WoodenBucket.WATER)) {
				if (water >= 3) {
					if (server)
						say(p, "§7Корито й так повне води.");
					return true;
				}
				if (server) {
					water = 3;
					if (!p.getAbilities().instabuild) {
						ItemStack empty = new ItemStack(held.is(Items.WATER_BUCKET) ? Items.BUCKET : WoodenBucket.EMPTY);
						held.shrink(1);
						give(p, empty);
					}
					level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1, 1);
					sync();
				}
				return true;
			}
			if ((held.is(Items.BUCKET) || held.is(WoodenBucket.EMPTY)) && water > 0) {
				if (server) {
					water = 0;
					ItemStack full = new ItemStack(held.is(Items.BUCKET) ? Items.WATER_BUCKET : WoodenBucket.WATER);
					held.shrink(1);
					give(p, full);
					level.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1, 1);
					sync();
				}
				return true;
			}
			if (feed(held)) {
				ItemStack in = held.is(Items.HAY_BLOCK) ? new ItemStack(Items.WHEAT, 9) : held.copyWithCount(1);
				if (!items[0].isEmpty() && !ItemStack.isSameItem(items[0], in)) {
					if (server)
						say(p, "§7У кориті вже інший корм — спершу забери його рукою.");
					return true;
				}
				if (items[0].getCount() + in.getCount() > 32) {
					if (server)
						say(p, "§7Корито повне корму.");
					return true;
				}
				if (server) {
					if (items[0].isEmpty())
						items[0] = in;
					else
						items[0].grow(in.getCount());
					if (!p.getAbilities().instabuild)
						held.shrink(1);
					level.playSound(null, worldPosition, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1, .8F);
					sync();
				}
				return true;
			}
			if (held.isEmpty() && !items[0].isEmpty()) {
				if (server) {
					give(p, items[0]);
					items[0] = ItemStack.EMPTY;
					sync();
				}
				return true;
			}
			if (held.isEmpty() && server)
				say(p, "§7Корито: " + (water > 0 ? "є вода" : "сухе") + ", " + (items[0].isEmpty() ? "корму нема" : "корму: " + items[0].getCount()) + ".");
			return held.isEmpty();
		}

		@Override
		void serverTick() {
			super.serverTick();
			if (++clock % 40 != 0)
				return;
			Vec3 c = Vec3.atBottomCenterOf(worldPosition);
			int served = 0;
			for (Animal a : level.getEntitiesOfClass(Animal.class, new AABB(worldPosition).inflate(8, 3, 8))) {
				if (served >= 2)
					break;
				boolean thirsty = water > 0 && a.getHealth() < a.getMaxHealth() && level.random.nextInt(4) == 0;
				boolean hungry = !items[0].isEmpty() && a.isFood(items[0]) && (a.isBaby() || a.getAge() == 0 && a.canFallInLove());
				if (!thirsty && !hungry)
					continue;
				if (a.position().distanceToSqr(c) > 2.6 * 2.6) {
					if (a.getNavigation().isDone() && !a.isLeashed())
						a.getNavigation().moveTo(c.x, c.y, c.z, 1.0);
					continue;
				}
				served++;
				a.getLookControl().setLookAt(c.x, c.y + .3, c.z);
				if (hungry) {
					ItemStack bite = items[0].split(1);
					if (a.isBaby())
						a.ageUp(AgeableMob.getSpeedUpSecondsWhenFeeding(-a.getAge()), true);
					else
						a.setInLove(null);
					((ServerLevel) level).sendParticles(new ItemParticleOption(ParticleTypes.ITEM, bite), c.x, c.y + .35, c.z, 6, .2, .05, .2, .05);
					level.playSound(null, worldPosition, SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, .6F, .9F);
					if (++eaten % 4 == 0 && water > 0)
						water--;
				} else {
					a.heal(2);
					((ServerLevel) level).sendParticles(ParticleTypes.SPLASH, c.x, c.y + .3, c.z, 5, .2, .02, .2, .05);
					level.playSound(null, worldPosition, SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, .4F, .8F);
					if (level.random.nextInt(3) == 0)
						water--;
				}
				sync();
			}
			// дощ доливає
			if (water < 3 && level.isRainingAt(worldPosition.above()) && level.random.nextInt(30) == 0) {
				water++;
				sync();
			}
		}

		@Override
		protected void saveAdditional(CompoundTag tag) {
			super.saveAdditional(tag);
			tag.putInt("Water", water);
		}

		@Override
		public void load(CompoundTag tag) {
			super.load(tag);
			water = tag.getInt("Water");
		}
	}

	public static final class TroughBlock extends DecorBlock implements EntityBlock {
		public TroughBlock(BlockBehaviour.Properties props, double[][] boxes) {
			super(props, 0, 0, boxes);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
			return new Trough(pos, st);
		}

		@Override
		public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState st, BlockEntityType<T> type) {
			return ticker(level);
		}

		@Override
		public net.minecraft.world.InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
			if (level.getBlockEntity(pos) instanceof Trough t && t.use(p, p.getItemInHand(hand), hit))
				return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
			return net.minecraft.world.InteractionResult.PASS;
		}

		@Override
		public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity who, ItemStack stack) {
			placed(level, pos);
		}

		@Override
		public void onRemove(BlockState st, Level level, BlockPos pos, BlockState next, boolean moving) {
			if (!st.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Hold h)
				h.dropAll();
			super.onRemove(st, level, pos, next, moving);
		}
	}

	// ================================================================== мангал
	public static final class Grill extends Hold {
		/** Одиниці готовності: 900 — готове, 1500 — підгоріле. */
		public static final int DONE = 900, BURN = 1500, MAX_FUEL = 3200;
		final int[] cook = new int[4];
		int fuel;
		boolean lit;
		private int clock;

		public Grill(BlockPos pos, BlockState st) {
			super(GRILL, pos, st, 4);
		}

		public int cook(int i) {
			return cook[i];
		}

		public boolean lit() {
			return lit;
		}

		/** Жар: 3 — сильний, 2 — помірний, 1 — слабкий, 0 — холодний. */
		public int heat() {
			return !lit || fuel <= 0 ? 0 : fuel > 2000 ? 3 : fuel > 600 ? 2 : 1;
		}

		static boolean raw(ItemStack s) {
			return s.is(Items.BEEF) || s.is(Items.PORKCHOP) || s.is(Items.MUTTON) || s.is(Items.CHICKEN) || s.is(Items.RABBIT) || s.is(Items.COD)
					|| s.is(Items.SALMON) || s.is(Items.POTATO) || s.is(Items.BROWN_MUSHROOM) || s.is(Items.RED_MUSHROOM);
		}

		static int fuelValue(ItemStack s) {
			if (s.is(Items.COAL) || s.is(Items.CHARCOAL))
				return 1600;
			if (s.is(ItemTags.LOGS_THAT_BURN))
				return 1000;
			if (s.is(ItemTags.PLANKS))
				return 300;
			if (s.is(Items.STICK))
				return 100;
			return 0;
		}

		ItemStack result(int i) {
			ItemStack s = items[i];
			if (cook[i] < DONE)
				return s.copy();
			if (cook[i] >= BURN)
				return new ItemStack(BURNT);
			if (s.is(Items.COD))
				return new ItemStack(Items.COOKED_COD);
			if (s.is(Items.SALMON))
				return new ItemStack(Items.COOKED_SALMON);
			if (s.is(Items.POTATO))
				return new ItemStack(Items.BAKED_POTATO);
			if (s.is(Items.BROWN_MUSHROOM) || s.is(Items.RED_MUSHROOM))
				return new ItemStack(MUSHROOMS);
			return DecorUse.stack("shashlyk", 1);
		}

		@Override
		boolean use(Player p, ItemStack held, BlockHitResult hit) {
			boolean server = !level.isClientSide;
			int f = fuelValue(held);
			if (f > 0) {
				if (fuel + f > MAX_FUEL) {
					if (server)
						say(p, "§7Мангал повний палива.");
					return true;
				}
				if (server) {
					fuel += f;
					if (!p.getAbilities().instabuild)
						held.shrink(1);
					level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, .8F, 1.2F);
					say(p, lit ? "§7Підкинув — жар " + HEAT[heat()] + "." : "§7Палива досить. Розпали кресалом.");
					sync();
				}
				return true;
			}
			if (held.is(Items.FLINT_AND_STEEL) || held.is(Items.FIRE_CHARGE)) {
				if (lit)
					return false;
				if (fuel <= 0) {
					if (server)
						say(p, "§7Спершу поклади вугілля чи дрова.");
					return true;
				}
				if (server) {
					lit = true;
					if (held.is(Items.FIRE_CHARGE))
						held.shrink(1);
					else
						held.hurtAndBreak(1, p, e -> e.broadcastBreakEvent(p.getMainHandItem() == held ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND));
					level.playSound(null, worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1, 1);
					stage();
					sync();
				}
				return true;
			}
			int near = Math.min(3, Math.max(0, (int) (depth(this, hit.getLocation()) * 4)));
			if (raw(held)) {
				int i = slotNear(near, true);
				if (i < 0) {
					if (server)
						say(p, "§7Усі чотири шампури зайняті.");
					return true;
				}
				if (server) {
					items[i] = held.copyWithCount(1);
					cook[i] = 0;
					if (!p.getAbilities().instabuild)
						held.shrink(1);
					level.playSound(null, worldPosition, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1, 1);
					if (!lit)
						say(p, fuel > 0 ? "§7Мангал не розпалений — розпали кресалом." : "§7Мангал холодний: поклади вугілля чи дрова й розпали.");
					sync();
				}
				return true;
			}
			if (held.isEmpty()) {
				int i = slotNear(near, false);
				if (i < 0) {
					if (server)
						say(p, lit ? "§7Жар " + HEAT[heat()] + "." : "§7Мангал холодний.");
					return true;
				}
				if (server) {
					give(p, result(i));
					items[i] = ItemStack.EMPTY;
					cook[i] = 0;
					level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, .6F, 1);
					sync();
				}
				return true;
			}
			return false;
		}

		static final String[] HEAT = {"згас", "слабкий", "помірний", "сильний"};

		private int slotNear(int near, boolean free) {
			for (int d = 0; d < 4; d++)
				for (int s : new int[] {near - d, near + d})
					if (s >= 0 && s < 4 && items[s].isEmpty() == free)
						return s;
			return -1;
		}

		private void stage() {
			int want = lit ? 1 : 0;
			if (getBlockState().getValue(WorkBlock.STAGE) != want)
				level.setBlock(worldPosition, getBlockState().setValue(WorkBlock.STAGE, want), 3);
		}

		@Override
		void serverTick() {
			super.serverTick();
			if (!lit)
				return;
			int h = heat();
			fuel--;
			boolean changed = false;
			for (int i = 0; i < 4; i++) {
				if (items[i].isEmpty())
					continue;
				int before = cook[i];
				cook[i] = Math.min(BURN, cook[i] + h);
				if (before < DONE && cook[i] >= DONE)
					level.playSound(null, worldPosition, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1, 1.3F);
				if (before < BURN && cook[i] >= BURN)
					((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + .5, worldPosition.getY() + .9, worldPosition.getZ() + .5, 6, .2, .05, .2, .01);
				changed |= cook[i] != before;
			}
			if (fuel <= 0) {
				fuel = 0;
				lit = false;
				stage();
				changed = true;
				level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .4F, 1.3F);
			}
			if (++clock % 40 == 0 || !lit)
				sync();
			else if (changed)
				setChanged();
		}

		@Override
		protected void saveAdditional(CompoundTag tag) {
			super.saveAdditional(tag);
			tag.putIntArray("Cook", cook);
			tag.putInt("Fuel", fuel);
			tag.putBoolean("Lit", lit);
		}

		@Override
		public void load(CompoundTag tag) {
			super.load(tag);
			int[] c = tag.getIntArray("Cook");
			for (int i = 0; i < 4 && i < c.length; i++)
				cook[i] = c[i];
			fuel = tag.getInt("Fuel");
			lit = tag.getBoolean("Lit");
		}
	}

	public static final class GrillBlock extends WorkBlock implements EntityBlock {
		public GrillBlock(BlockBehaviour.Properties props, double[][] boxes) {
			super(props, 0, 0, boxes);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
			return new Grill(pos, st);
		}

		@Override
		public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState st, BlockEntityType<T> type) {
			return ticker(level);
		}

		@Override
		public net.minecraft.world.InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
			if (level.getBlockEntity(pos) instanceof Grill g && g.use(p, p.getItemInHand(hand), hit))
				return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
			return net.minecraft.world.InteractionResult.PASS;
		}

		@Override
		public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity who, ItemStack stack) {
			placed(level, pos);
		}

		@Override
		public void onRemove(BlockState st, Level level, BlockPos pos, BlockState next, boolean moving) {
			if (!st.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Grill g) {
				for (int i = 0; i < 4; i++)
					if (!g.items[i].isEmpty())
						Block.popResource(level, pos, g.result(i));
				java.util.Arrays.fill(g.items, ItemStack.EMPTY);
			}
			super.onRemove(st, level, pos, next, moving);
		}

		@Override
		public void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource r) {}
	}

	// ================================================================== рибальська сіть
	public static final class Net extends Hold {
		public static final int TORN = 32;
		int wear;
		private int clock;

		public Net(BlockPos pos, BlockState st) {
			super(NET, pos, st, 4);
		}

		public boolean torn() {
			return wear >= TORN;
		}

		int count() {
			int n = 0;
			for (ItemStack s : items)
				if (!s.isEmpty())
					n++;
			return n;
		}

		/** Скільки води довкола: замала калюжа риби не дасть. */
		int water() {
			int n = 0;
			for (BlockPos q : BlockPos.betweenClosed(worldPosition.offset(-2, -2, -2), worldPosition.offset(2, 0, 2)))
				if (level.getFluidState(q).is(FluidTags.WATER))
					n++;
			return n;
		}

		ItemStack catchOne() {
			var r = level.random;
			if (r.nextInt(100) < 6) {
				return switch (r.nextInt(6)) {
					case 0 -> {
						ItemStack b = new ItemStack(Items.LEATHER_BOOTS);
						b.setDamageValue(b.getMaxDamage() - 1 - r.nextInt(b.getMaxDamage() / 3));
						yield b;
					}
					case 1 -> new ItemStack(Items.GLASS_BOTTLE);
					case 2 -> new ItemStack(Items.STICK);
					case 3 -> new ItemStack(Items.BONE);
					case 4 -> new ItemStack(Items.STRING);
					default -> new ItemStack(r.nextInt(3) == 0 ? Items.NAME_TAG : Items.GOLD_NUGGET);
				};
			}
			var biome = level.getBiome(worldPosition);
			String path = biome.unwrapKey().map(k -> k.location().getPath()).orElse("");
			if (biome.is(BiomeTags.IS_RIVER))
				return new ItemStack(r.nextInt(5) < 2 ? Items.SALMON : Items.COD);
			if (biome.is(BiomeTags.IS_OCEAN))
				return new ItemStack(r.nextInt(12) == 0 ? Items.PUFFERFISH : path.contains("warm") && r.nextInt(3) == 0 ? Items.TROPICAL_FISH : Items.COD);
			if (path.contains("swamp"))
				return new ItemStack(Items.COD); // болото: лише дрібна риба, і рідко
			if (path.contains("taiga") || path.contains("snowy") || path.contains("frozen"))
				return new ItemStack(r.nextInt(3) == 0 ? Items.SALMON : Items.COD);
			return new ItemStack(Items.COD);
		}

		@Override
		void serverTick() {
			super.serverTick();
			if (++clock % 20 != 0)
				return;
			if (!getBlockState().getValue(BlockStateProperties.WATERLOGGED) || torn() || count() >= 4)
				return;
			int w = water();
			if (w < 14)
				return;
			String path = level.getBiome(worldPosition).unwrapKey().map(k -> k.location().getPath()).orElse("");
			int chance = (path.contains("swamp") ? 160 : 90) * 40 / Math.min(60, w + 10);
			if (level.random.nextInt(chance) != 0)
				return;
			for (int i = 0; i < 4; i++)
				if (items[i].isEmpty()) {
					items[i] = catchOne();
					break;
				}
			wear++;
			((ServerLevel) level).sendParticles(ParticleTypes.SPLASH, worldPosition.getX() + .5, worldPosition.getY() + 1, worldPosition.getZ() + .5, 10, .4, .05, .1, .1);
			level.playSound(null, worldPosition, SoundEvents.FISH_SWIM, SoundSource.BLOCKS, .6F, 1);
			sync();
		}

		@Override
		boolean use(Player p, ItemStack held, BlockHitResult hit) {
			boolean server = !level.isClientSide;
			if (held.is(Items.STRING) && wear > 0) {
				if (server) {
					wear = Math.max(0, wear - 8);
					if (!p.getAbilities().instabuild)
						held.shrink(1);
					level.playSound(null, worldPosition, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1, 1.2F);
					say(p, wear == 0 ? "§7Сіть залатано." : "§7Латаєш сіть... ще трохи ниток.");
					sync();
				}
				return true;
			}
			if (!held.isEmpty())
				return false;
			if (count() == 0) {
				if (server)
					say(p, torn() ? "§7Сіть порвана — залатай нитками." : !getBlockState().getValue(BlockStateProperties.WATERLOGGED) ? "§7Сіть треба поставити у воду."
							: water() < 14 ? "§7Замала водойма — риба сюди не йде." : "§7Поки порожньо. Зазирни згодом.");
				return true;
			}
			if (server) {
				for (int i = 0; i < 4; i++)
					if (!items[i].isEmpty()) {
						give(p, items[i]);
						items[i] = ItemStack.EMPTY;
					}
				level.playSound(null, worldPosition, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.BLOCKS, .7F, 1);
				if (wear > TORN * 3 / 4)
					say(p, "§7Сіть уже благенька — латай нитками.");
				sync();
			}
			return true;
		}

		@Override
		protected void saveAdditional(CompoundTag tag) {
			super.saveAdditional(tag);
			tag.putInt("Wear", wear);
		}

		@Override
		public void load(CompoundTag tag) {
			super.load(tag);
			wear = tag.getInt("Wear");
		}
	}

	public static final class NetBlock extends DecorBlock implements EntityBlock, SimpleWaterloggedBlock {
		static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

		public NetBlock(BlockBehaviour.Properties props) {
			super(props, 0, 0, new double[][] {{0, 0, 7, 16, 16, 9}});
			registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			super.createBlockStateDefinition(b);
			b.add(WATERLOGGED);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext ctx) {
			return super.getStateForPlacement(ctx).setValue(WATERLOGGED, ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER);
		}

		@Override
		public FluidState getFluidState(BlockState st) {
			return st.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(st);
		}

		@Override
		public BlockState updateShape(BlockState st, Direction d, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
			if (st.getValue(WATERLOGGED))
				level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
			return super.updateShape(st, d, other, level, pos, otherPos);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
			return new Net(pos, st);
		}

		@Override
		public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState st, BlockEntityType<T> type) {
			return ticker(level);
		}

		@Override
		public net.minecraft.world.InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
			if (level.getBlockEntity(pos) instanceof Net n && n.use(p, p.getItemInHand(hand), hit))
				return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
			return net.minecraft.world.InteractionResult.PASS;
		}

		@Override
		public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity who, ItemStack stack) {
			placed(level, pos);
		}

		@Override
		public void onRemove(BlockState st, Level level, BlockPos pos, BlockState next, boolean moving) {
			if (!st.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Hold h)
				h.dropAll();
			super.onRemove(st, level, pos, next, moving);
		}
	}
	// ================================================================== показ: піднос, софра, дошка трофеїв, щит
	/** Що на чому показують (ТЗ IV.26, 27, 41, 42). */
	public enum Show {
		TRAY(4), SOFRA(4), TROPHY(1), SHIELD(1);

		public final int slots;

		Show(int n) {
			slots = n;
		}

		boolean fits(ItemStack s) {
			return switch (this) {
				case TRAY, SOFRA -> s.isEdible() || s.getItem() instanceof net.minecraft.world.item.BowlFoodItem;
				case SHIELD -> s.getItem() instanceof net.minecraft.world.item.ShieldItem;
				case TROPHY -> true;
			};
		}

		public static Show of(BlockState st) {
			String id = DecorUse.id(st.getBlock());
			return switch (id) {
				case "sofra" -> SOFRA;
				case "rih" -> TROPHY;
				case "shchyt" -> SHIELD;
				default -> TRAY;
			};
		}
	}

	public static BlockEntityType<Display> DISPLAY;

	public static final class Display extends Hold {
		public Display(BlockPos pos, BlockState st) {
			super(DISPLAY, pos, st, 4);
		}

		public Show show() {
			return Show.of(getBlockState());
		}

		@Override
		void populate() {
			var r = level.random;
			switch (show()) {
				case TRAY -> {
					for (int i = 0; i < 4; i++)
						if (r.nextInt(4) != 0)
							items[i] = new ItemStack(r.nextInt(3) == 0 ? Items.COOKIE : Items.BREAD);
				}
				case SOFRA -> {
					items[0] = new ItemStack(Items.BREAD);
					if (r.nextBoolean())
						items[2] = DecorUse.stack("kava", 1);
					if (r.nextBoolean())
						items[3] = new ItemStack(Items.APPLE);
				}
				case TROPHY -> items[0] = new ItemStack(r.nextInt(3) == 0 ? Items.SKELETON_SKULL : Items.GOAT_HORN);
				case SHIELD -> items[0] = new ItemStack(Items.SHIELD);
			}
		}

		@Override
		boolean use(Player p, ItemStack held, BlockHitResult hit) {
			Show sh = show();
			boolean server = !level.isClientSide;
			int n = sh.slots;
			int near = n == 1 ? 0 : quarter(hit);
			if (held.isEmpty()) {
				int i = find(near, n, false);
				if (i < 0)
					return false;
				if (server) {
					ItemStack got = items[i];
					items[i] = ItemStack.EMPTY;
					give(p, got);
					if (sh == Show.SOFRA && got.isEdible()) // частування на софрі
						p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DIG_SPEED, 2400, 0));
					level.playSound(null, worldPosition, sh == Show.SHIELD ? SoundEvents.ARMOR_EQUIP_IRON : SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, .7F, 1);
					sync();
				}
				return true;
			}
			if (!sh.fits(held))
				return false;
			int i = find(near, n, true);
			if (i < 0) {
				if (server)
					say(p, "§7Місця вже нема.");
				return true;
			}
			if (server) {
				items[i] = held.copyWithCount(1);
				if (!p.getAbilities().instabuild)
					held.shrink(1);
				level.playSound(null, worldPosition, sh == Show.SHIELD ? SoundEvents.ARMOR_EQUIP_IRON : SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, .7F, 1.2F);
				sync();
			}
			return true;
		}

		private int find(int near, int n, boolean free) {
			for (int d = 0; d < n; d++) {
				int k = (near + d) % n;
				if (items[k].isEmpty() == free)
					return k;
			}
			return -1;
		}

		/** Чверть поверхні, куди клацнули (2×2), у системі north-моделі. */
		private int quarter(BlockHitResult hit) {
			int a = side(this, hit.getLocation());
			int b = depth(this, hit.getLocation()) < .5 ? 0 : 1;
			return b * 2 + a;
		}
	}

	public static final class DisplayBlock extends DecorBlock implements EntityBlock {
		public DisplayBlock(BlockBehaviour.Properties props, double[][] boxes) {
			super(props, 0, 0, boxes);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
			return new Display(pos, st);
		}

		@Override
		public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState st, BlockEntityType<T> type) {
			return ticker(level);
		}

		@Override
		public net.minecraft.world.InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
			if (level.getBlockEntity(pos) instanceof Display d && d.use(p, p.getItemInHand(hand), hit))
				return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
			return net.minecraft.world.InteractionResult.PASS;
		}

		@Override
		public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity who, ItemStack stack) {
			placed(level, pos);
		}

		@Override
		public void onRemove(BlockState st, Level level, BlockPos pos, BlockState next, boolean moving) {
			if (!st.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Hold h)
				h.dropAll();
			super.onRemove(st, level, pos, next, moving);
		}
	}

	public static final class DisplayWallBlock extends DecorWallBlock implements EntityBlock {
		public DisplayWallBlock(BlockBehaviour.Properties props, double x0, double y0, double x1, double y1) {
			super(props, x0, y0, x1, y1);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
			return new Display(pos, st);
		}

		@Override
		public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState st, BlockEntityType<T> type) {
			return ticker(level);
		}

		@Override
		public net.minecraft.world.InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
			if (level.getBlockEntity(pos) instanceof Display d && d.use(p, p.getItemInHand(hand), hit))
				return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
			return net.minecraft.world.InteractionResult.PASS;
		}

		@Override
		public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity who, ItemStack stack) {
			placed(level, pos);
		}

		@Override
		public void onRemove(BlockState st, Level level, BlockPos pos, BlockState next, boolean moving) {
			if (!st.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Hold h)
				h.dropAll();
			super.onRemove(st, level, pos, next, moving);
		}
	}
}
