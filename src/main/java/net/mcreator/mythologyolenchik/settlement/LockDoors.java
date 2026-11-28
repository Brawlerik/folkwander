package net.mcreator.mythologyolenchik.settlement;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Двері з замком (окованi дубові, з личинкою). Замок — число в нижній половині дверей; ключ (предмет {@link Inns.KeyItem})
 * з тим самим числом у тегу «Lock» відмикає. Зсередини (з того боку, куди «дивляться» двері) — засувка, відчиняються й так.
 *
 * Гравець: Shift+ПКМ по дверях із заготовкою ключа — підібрати ключ (двері без замка отримують новий замок); Shift+ПКМ
 * готовим ключем по дверях без замка — цей самий ключ відмикатиме й ці двері; заготовкою по замкненим дверям, маючи при собі
 * їхній ключ, — доробити дублікат. Моби не відчиняють і не виламують (як залізні), редстоун на замкнені не діє.
 *
 * Для квестів: {@link #place}, {@link #key}, {@link #setLock}. «Міцні» двері (sturdy) не ламаються в виживанні й не
 * дають дублікатів — для корчми, скарбниць, підвалів із квестів. Підказка (hint) показується тому, хто сіпнув замкнені.
 */
public final class LockDoors {
	private LockDoors() {
	}

	/** Як дерево, але «не рукою»: моби вважають їх залізними (не відчиняють, не ламають, не прокладають шлях крізь зачинені). */
	static final BlockSetType LOCKED = new BlockSetType("mythology_olenchik_lock", false, SoundType.WOOD, SoundEvents.WOODEN_DOOR_CLOSE, SoundEvents.WOODEN_DOOR_OPEN,
			SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_OFF, SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_ON,
			SoundEvents.WOODEN_BUTTON_CLICK_OFF, SoundEvents.WOODEN_BUTTON_CLICK_ON);

	// ------------------------------------------------------------------ дані замка

	public static class LockEntity extends BlockEntity {
		long lock;
		String hint = "";
		boolean sturdy;

		public LockEntity(BlockPos pos, BlockState state) {
			super(SettlementContent.lockDoorEntity, pos, state);
		}

		@Override
		protected void saveAdditional(CompoundTag t) {
			super.saveAdditional(t);
			t.putLong("Lock", lock);
			if (!hint.isEmpty())
				t.putString("Hint", hint);
			t.putBoolean("Sturdy", sturdy);
		}

		@Override
		public void load(CompoundTag t) {
			super.load(t);
			lock = t.getLong("Lock");
			hint = t.getString("Hint");
			sturdy = t.getBoolean("Sturdy");
		}

		@Override
		public CompoundTag getUpdateTag() {
			return saveWithoutMetadata();
		}

		@Override
		public Packet<ClientGamePacketListener> getUpdatePacket() {
			return ClientboundBlockEntityDataPacket.create(this);
		}

		void changed() {
			setChanged();
			if (level != null)
				level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
		}
	}

	// ------------------------------------------------------------------ блок

	public static class LockDoorBlock extends DoorBlock implements EntityBlock {
		public LockDoorBlock() {
			super(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_DOOR).strength(5F, 8F).sound(SoundType.WOOD).noOcclusion(), LOCKED);
		}

		@Nullable
		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new LockEntity(pos, state) : null;
		}

		@Override
		public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
			BlockPos low = lower(state, pos);
			LockEntity be = level.getBlockEntity(low) instanceof LockEntity e ? e : null;
			ItemStack held = player.getItemInHand(hand);
			if (player.isShiftKeyDown() && held.getItem() instanceof Inns.KeyItem) {
				if (!level.isClientSide && be != null)
					bind(player, held, be);
				return InteractionResult.sidedSuccess(level.isClientSide);
			}
			boolean open = state.getValue(OPEN);
			if (!open && be != null && be.lock != 0 && !hasKey(player, be.lock) && !inside(state, low, player)) {
				if (!level.isClientSide) {
					level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8F, 1.3F);
					player.displayClientMessage(Component.literal("§7Замкнено." + (be.hint.isEmpty() ? " Потрібен ключ." : " " + be.hint)), true);
				}
				return InteractionResult.sidedSuccess(level.isClientSide);
			}
			toggle(level, state, pos, player, !open);
			return InteractionResult.sidedSuccess(level.isClientSide);
		}

		@Override
		public void setOpen(@Nullable Entity entity, Level level, BlockState state, BlockPos pos, boolean open) {
			// зачинити може будь-хто (і засувка корчми); відчинити замкнені — лише з ключем
			if (open && locked(level, pos) && !(entity instanceof Player p && hasKey(p, lockAt(level, pos))))
				return;
			super.setOpen(entity, level, state, pos, open);
		}

		@Override
		public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
			if (!locked(level, pos))
				super.neighborChanged(state, level, pos, block, from, moving);
		}

		@Override
		public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
			// міцні двері (корчма, квест) у виживанні не виламати — тільки ключем
			if (!player.getAbilities().instabuild && level.getBlockEntity(lower(state, pos)) instanceof LockEntity e && e.sturdy)
				return 0;
			return super.getDestroyProgress(state, player, level, pos);
		}
	}

	private static void toggle(Level level, BlockState state, BlockPos pos, @Nullable Player player, boolean open) {
		BlockState next = state.setValue(DoorBlock.OPEN, open);
		level.setBlock(pos, next, 10);
		DoorBlock door = (DoorBlock) state.getBlock();
		level.playSound(player, pos, open ? door.type().doorOpen() : door.type().doorClose(), SoundSource.BLOCKS, 1F, level.getRandom().nextFloat() * 0.1F + 0.9F);
		level.gameEvent(player, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
	}

	static BlockPos lower(BlockState state, BlockPos pos) {
		return state.hasProperty(DoorBlock.HALF) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
	}

	private static long lockAt(Level level, BlockPos pos) {
		return level.getBlockEntity(lower(level.getBlockState(pos), pos)) instanceof LockEntity e ? e.lock : 0;
	}

	static boolean locked(Level level, BlockPos pos) {
		return lockAt(level, pos) != 0;
	}

	/** Зсередини — з того боку, куди дивляться двері (так їх ставить той, хто заходить знадвору). */
	private static boolean inside(BlockState state, BlockPos low, Player p) {
		Direction f = state.getValue(DoorBlock.FACING);
		double dx = p.getX() - (low.getX() + 0.5), dz = p.getZ() - (low.getZ() + 0.5);
		return dx * f.getStepX() + dz * f.getStepZ() > 0.05;
	}

	static long keyLock(ItemStack st) {
		return st.getItem() instanceof Inns.KeyItem && st.hasTag() ? st.getTag().getLong("Lock") : 0;
	}

	public static boolean hasKey(Player p, long lock) {
		if (lock == 0)
			return true;
		for (ItemStack st : p.getInventory().items)
			if (keyLock(st) == lock)
				return true;
		return keyLock(p.getOffhandItem()) == lock;
	}

	private static void bind(Player p, ItemStack key, LockEntity be) {
		long mine = keyLock(key);
		BlockPos at = be.getBlockPos();
		if (be.lock == 0) {
			if (mine == 0) {
				mine = newLock(p.getRandom());
				key.getOrCreateTag().putLong("Lock", mine);
				key.getTag().putLong("Door", at.asLong());
				p.displayClientMessage(Component.literal("§6Ключ підібрано: тепер ці двері замикаються, і відмикає їх тільки він."), true);
			} else
				p.displayClientMessage(Component.literal("§6Замок підігнано під цей ключ: він відмикає й ці двері."), true);
			be.lock = mine;
			be.changed();
			p.level().playSound(null, at, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4F, 1.6F);
			return;
		}
		if (mine == be.lock) {
			p.displayClientMessage(Component.literal("§7Ключ від цих дверей. Щоб зняти замок — розбери двері."), true);
			return;
		}
		if (mine == 0 && hasKey(p, be.lock)) {
			if (be.sturdy) {
				p.displayClientMessage(Component.literal("§7Такий замок не підробиш — тут хитра личинка."), true);
				return;
			}
			key.getOrCreateTag().putLong("Lock", be.lock);
			key.getTag().putLong("Door", at.asLong());
			p.level().playSound(null, at, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
			p.displayClientMessage(Component.literal("§6Доробив дублікат ключа."), true);
			return;
		}
		p.displayClientMessage(Component.literal("§7У цього замка вже є свій ключ — і це не він."), true);
	}

	static long newLock(net.minecraft.util.RandomSource r) {
		long v;
		do
			v = r.nextLong();
		while (v == 0);
		return v;
	}

	// ------------------------------------------------------------------ для квестів і будівель

	/** Поставити замкнені двері (нижня половина в pos, facing — у бік «середини»). */
	public static void place(Level level, BlockPos pos, Direction facing, long lock, String hint, boolean sturdy) {
		BlockState st = SettlementContent.lockDoor.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
				.setValue(DoorBlock.OPEN, false);
		level.setBlock(pos, st.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
		level.setBlock(pos.above(), st.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
		setLock(level, pos, lock, hint, sturdy);
	}

	/** Змінити замок (старі ключі вже не підійдуть, якщо число нове). */
	public static boolean setLock(Level level, BlockPos pos, long lock, String hint, boolean sturdy) {
		if (!(level.getBlockEntity(lower(level.getBlockState(pos), pos)) instanceof LockEntity e))
			return false;
		if (e.lock == lock && e.hint.equals(hint) && e.sturdy == sturdy)
			return true;
		e.lock = lock;
		e.hint = hint;
		e.sturdy = sturdy;
		e.changed();
		return true;
	}

	/** Ключ до замка з назвою, як-от «Ключ від комори старости». */
	public static ItemStack key(long lock, String name) {
		ItemStack st = new ItemStack(SettlementContent.key);
		CompoundTag t = st.getOrCreateTag();
		t.putLong("Lock", lock);
		if (!name.isEmpty())
			t.putString("Title", name);
		return st;
	}
}
