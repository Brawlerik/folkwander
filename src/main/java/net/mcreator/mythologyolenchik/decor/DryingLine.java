package net.mcreator.mythologyolenchik.decor;

import net.mcreator.mythologyolenchik.home.HomeContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Два гачки на блоці мотузки. Кожен тримає одну річ; сира риба й свіжі трави мають час, коли досохнуть (рахується лише
 * вдень і без дощу). Білизну, яку вивісила господиня, вона ж і знімає (Resident — коли зняти).
 */
public final class DryingLine extends BlockEntity {
	public static BlockEntityType<DryingLine> TYPE;
	public static final int SLOTS = 2;
	/** Скільки тиків сохне (лише вдень і без дощу): риба — день, трави — пів дня. */
	static final int FISH_DRY = 9000, HERB_DRY = 5000;
	final ItemStack[] items = {ItemStack.EMPTY, ItemStack.EMPTY};
	final int[] left = new int[SLOTS];
	final long[] resident = new long[SLOTS];

	public DryingLine(BlockPos pos, BlockState state) {
		super(TYPE, pos, state);
	}

	public ItemStack item(int i) {
		return items[i];
	}

	public boolean wet(int i) {
		return left[i] > 0;
	}

	// ------------------------------------------------------------------ що можна вішати
	static boolean cloth(ItemStack s) {
		if (s.is(YardItems.shirt) || s.is(Items.LEATHER_CHESTPLATE) || s.is(ItemTags.WOOL_CARPETS) || s.is(ItemTags.WOOL))
			return true;
		for (Block towel : HomeContent.towels)
			if (s.is(towel.asItem()))
				return true;
		return false;
	}

	static boolean rawFish(ItemStack s) {
		return s.is(Items.COD) || s.is(Items.SALMON);
	}

	static boolean freshHerb(ItemStack s) {
		return s.is(ItemTags.SMALL_FLOWERS) || s.is(Items.FERN) || s.is(Items.GRASS);
	}

	public static boolean hangable(ItemStack s) {
		return !s.isEmpty() && (cloth(s) || rawFish(s) || freshHerb(s) || s.is(item("taranya")) || s.is(HomeContent.herbBundle)
				|| s.is(item("tobacco")) || s.is(item("corn")) || s.is(Items.WHEAT));
	}

	static Item item(String id) {
		Item i = ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("mythology_olenchik", id));
		return i == null ? Items.AIR : i;
	}

	// ------------------------------------------------------------------ взаємодія
	/** Гачок ближче до точки, куди клацнув гравець (уздовж мотузки). */
	private int nearest(BlockHitResult hit) {
		Direction along = getBlockState().getValue(DecorBlock.FACING).getClockWise();
		double t = (hit.getLocation().x - worldPosition.getX() - .5) * along.getStepX() + (hit.getLocation().z - worldPosition.getZ() - .5) * along.getStepZ();
		return t < 0 ? 0 : 1;
	}

	boolean use(Player player, InteractionHand hand, BlockHitResult hit) {
		ItemStack held = player.getItemInHand(hand);
		int near = nearest(hit);
		if (held.isEmpty()) {
			int i = !items[near].isEmpty() ? near : !items[1 - near].isEmpty() ? 1 - near : -1;
			if (i < 0)
				return false;
			if (level != null && !level.isClientSide) {
				ItemStack got = items[i];
				items[i] = ItemStack.EMPTY;
				left[i] = 0;
				resident[i] = 0;
				if (!player.getInventory().add(got))
					player.drop(got, false);
				level.playSound(null, worldPosition, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, .6F, 1.3F);
				sync();
			}
			return true;
		}
		if (!hangable(held))
			return false;
		int i = items[near].isEmpty() ? near : items[1 - near].isEmpty() ? 1 - near : -1;
		if (i < 0)
			return true;
		if (level != null && !level.isClientSide) {
			hang(i, held.copyWithCount(1), 0);
			if (!player.getAbilities().instabuild)
				held.shrink(1);
			level.playSound(null, worldPosition, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, .7F, 1F);
		}
		return true;
	}

	void hang(int i, ItemStack s, long residentUntil) {
		items[i] = s;
		left[i] = rawFish(s) ? FISH_DRY : freshHerb(s) ? HERB_DRY : 0;
		resident[i] = residentUntil;
		sync();
	}

	/** Господиня вішає білизну на вільний гачок; сама зніме, коли висохне. */
	public boolean hangForResident(Item what, long until) {
		for (int i = 0; i < SLOTS; i++)
			if (items[i].isEmpty()) {
				hang(i, new ItemStack(what), until);
				return true;
			}
		return false;
	}

	public boolean vacant() {
		for (ItemStack s : items)
			if (s.isEmpty())
				return true;
		return false;
	}

	void dropAll() {
		if (level == null || level.isClientSide)
			return;
		for (int i = 0; i < SLOTS; i++)
			if (!items[i].isEmpty() && resident[i] == 0)
				Block.popResource(level, worldPosition, items[i]);
	}

	// ------------------------------------------------------------------ час
	private int clock;

	void serverTick() {
		if (level == null)
			return;
		BlockState st = getBlockState();
		int preset = st.getValue(LaundryLineBlock.PRESET);
		if (preset != LaundryLineBlock.NONE) {
			preset(preset);
			level.setBlock(worldPosition, st.setValue(LaundryLineBlock.PRESET, LaundryLineBlock.NONE), 2);
			return;
		}
		if (++clock % 100 != 0)
			return;
		boolean sun = level.isDay() && !level.isRainingAt(worldPosition.above());
		boolean changed = false;
		for (int i = 0; i < SLOTS; i++) {
			if (items[i].isEmpty())
				continue;
			if (resident[i] > 0 && level.getGameTime() >= resident[i]) {
				items[i] = ItemStack.EMPTY;
				resident[i] = 0;
				changed = true;
				continue;
			}
			if (left[i] > 0 && sun) {
				left[i] = Math.max(0, left[i] - 100);
				if (left[i] == 0) {
					items[i] = dried(items[i]);
					changed = true;
				}
			}
		}
		if (changed)
			sync();
		else
			setChanged();
	}

	private static ItemStack dried(ItemStack s) {
		if (rawFish(s))
			return new ItemStack(item("taranya"));
		if (freshHerb(s))
			return new ItemStack(HomeContent.herbBundle);
		return s;
	}

	private void preset(int kind) {
		var r = level.random;
		for (int i = 0; i < SLOTS; i++) {
			if (!items[i].isEmpty())
				continue;
			items[i] = switch (kind) {
				case LaundryLineBlock.FISH -> new ItemStack(item("taranya"));
				case LaundryLineBlock.HERBS -> r.nextInt(3) == 0 ? new ItemStack(Items.FERN) : new ItemStack(HomeContent.herbBundle);
				default -> i == 0 ? new ItemStack(YardItems.shirt) : new ItemStack(HomeContent.towels[r.nextInt(HomeContent.towels.length)]);
			};
			left[i] = freshHerb(items[i]) ? HERB_DRY : 0;
		}
		sync();
	}

	// ------------------------------------------------------------------ збереження
	private void sync() {
		setChanged();
		if (level != null && !level.isClientSide)
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		for (int i = 0; i < SLOTS; i++) {
			if (items[i].isEmpty())
				continue;
			CompoundTag t = items[i].save(new CompoundTag());
			t.putInt("Dry", left[i]);
			t.putLong("Resident", resident[i]);
			tag.put("Hook" + i, t);
		}
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		for (int i = 0; i < SLOTS; i++) {
			CompoundTag t = tag.getCompound("Hook" + i);
			items[i] = t.isEmpty() ? ItemStack.EMPTY : ItemStack.of(t);
			left[i] = t.getInt("Dry");
			resident[i] = t.getLong("Resident");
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
