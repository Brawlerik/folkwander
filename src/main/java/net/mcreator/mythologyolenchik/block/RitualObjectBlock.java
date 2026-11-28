
package net.mcreator.mythologyolenchik.block;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.procedures.SummonDomovykProcedure;
import net.mcreator.mythologyolenchik.init.MythologyOlenchikModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.RegisterEvent;

import java.util.UUID;

import java.util.List;

/**
 * Пригощення для Домовика — миска молочної каші.
 * Вночі домовик приходить до каші на запаленій печі, коли господар відходить.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public class RitualObjectBlock extends Block implements EntityBlock {
	private static BlockEntityType<Offering> offeringType;

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.BLOCK_ENTITY_TYPE, helper -> helper.register(
				new ResourceLocation("mythology_olenchik", "ritual_offering"),
				offeringType = BlockEntityType.Builder.of(Offering::new, MythologyOlenchikModBlocks.RITUAL_OBJECT.get()).build(null)));
	}
	private static final VoxelShape SHAPE = Block.box(4.0D, 0.0D, 4.0D, 12.0D, 4.0D, 12.0D);

	public RitualObjectBlock() {
		super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(0.5f).noOcclusion().pushReaction(PushReaction.DESTROY)
				.isRedstoneConductor((bs, br, bp) -> false));
	}

	@Override
	public void appendHoverText(ItemStack itemstack, BlockGetter world, List<Component> list, TooltipFlag flag) {
		super.appendHoverText(itemstack, world, list, flag);
		list.add(Component.literal("§7Миска теплої молочної каші."));
		list.add(Component.literal("§8Кажуть, Домовики не можуть устояти..."));
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public boolean propagatesSkylightDown(BlockState state, BlockGetter reader, BlockPos pos) {
		return true;
	}

	@Override
	public int getLightBlock(BlockState state, BlockGetter worldIn, BlockPos pos) {
		return 0;
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
		return Block.canSupportCenter(world, pos.below(), Direction.UP);
	}

	@Override
	public BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor world, BlockPos currentPos, BlockPos facingPos) {
		if (facing == Direction.DOWN && !state.canSurvive(world, currentPos))
			return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
		return super.updateShape(state, facing, facingState, world, currentPos, facingPos);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Offering(pos, state);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof Offering offering) {
			offering.owner = player.getUUID();
			offering.setChanged();
		}
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide || type != offeringType)
			return null;
		return (world, pos, block, entity) -> ((Offering) entity).tick((ServerLevel) world);
	}

	private static final class Offering extends BlockEntity {
		private UUID owner;
		private int quiet;

		Offering(BlockPos pos, BlockState state) {
			super(offeringType, pos, state);
		}

		void tick(ServerLevel level) {
			BlockPos pos = getBlockPos();
			if (owner == null || (level.getGameTime() + pos.asLong()) % 10 != 0)
				return;
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
			BlockState stove = level.getBlockState(pos.below());
			if (player == null || player.level() != level || player.isSpectator() || level.isDay()
					|| level.dimensionType().hasFixedTime() || !(stove.is(Blocks.FURNACE) || stove.is(Blocks.SMOKER) || stove.is(net.mcreator.mythologyolenchik.decor.DecorBlocks.PICH_CHELO))
					|| !stove.getValue(AbstractFurnaceBlock.LIT)
					|| !pos.closerToCenterThan(player.position(), 24)
					|| level.getNearestPlayer(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 5, false) != null) {
				quiet = 0;
				return;
			}
			if (++quiet < 5)
				return;
			owner = null;
			setChanged();
			SummonDomovykProcedure.execute(level, pos.getX(), pos.getY(), pos.getZ(), player);
		}

		@Override
		protected void saveAdditional(CompoundTag tag) {
			super.saveAdditional(tag);
			if (owner != null)
				tag.putUUID("Owner", owner);
		}

		@Override
		public void load(CompoundTag tag) {
			super.load(tag);
			owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
		}
	}
}
