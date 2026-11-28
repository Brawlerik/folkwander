package net.mcreator.mythologyolenchik.home;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.network.chat.Component;

/**
 * Мишоловка: дощечка з пружиною й шматочком сиру. Насторожена (ARMED) вабить мишей (MouseEntity.StealFoodGoal):
 * миша обережно підходить, принюхується — і клац. Спрацьовану настороджують знову, клацнувши по ній порожньою рукою
 * (приманку — сир, хліб чи інше їстівне — треба мати в руці). Наступити самому — боляче щипне.
 */
public class MousetrapBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty ARMED = BooleanProperty.create("armed");
	private static final VoxelShape NS = Block.box(5, 0, 2, 11, 2, 14), EW = Block.box(2, 0, 5, 14, 2, 11);

	public MousetrapBlock() {
		super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.4F).sound(SoundType.WOOD).noCollission().noOcclusion());
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ARMED, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, ARMED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
	}

	@Override
	public VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext c) {
		return s.getValue(FACING).getAxis() == Direction.Axis.Z ? NS : EW;
	}

	@Override
	public boolean canSurvive(BlockState s, LevelReader w, BlockPos p) {
		return w.getBlockState(p.below()).isFaceSturdy(w, p.below(), Direction.UP);
	}

	public static boolean armed(BlockState s) {
		return s.getBlock() instanceof MousetrapBlock && s.getValue(ARMED);
	}

	/** Клац! Миша — упіймана. */
	public static void snap(Level l, BlockPos p, LivingEntity victim) {
		BlockState s = l.getBlockState(p);
		if (!armed(s))
			return;
		l.setBlock(p, s.setValue(ARMED, false), 3);
		l.playSound(null, p, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 1.9F);
		if (l instanceof ServerLevel sl)
			sl.sendParticles(ParticleTypes.CRIT, p.getX() + 0.5, p.getY() + 0.15, p.getZ() + 0.5, 4, 0.1, 0.05, 0.1, 0.05);
		if (victim instanceof MouseEntity)
			victim.hurt(l.damageSources().generic(), 100);
		else
			victim.hurt(l.damageSources().generic(), 1);
	}

	@Override
	public void entityInside(BlockState s, Level l, BlockPos p, Entity e) {
		if (!l.isClientSide() && s.getValue(ARMED) && e instanceof LivingEntity le && (e instanceof MouseEntity || e instanceof Player))
			snap(l, p, le);
	}

	@Override
	public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand hand, BlockHitResult hit) {
		if (s.getValue(ARMED))
			return InteractionResult.PASS;
		ItemStack st = pl.getItemInHand(hand);
		if (!st.isEdible()) {
			if (l.isClientSide())
				pl.displayClientMessage(Component.literal("§7Щоб насторожити, потрібна приманка — шматочок сиру чи хліба."), true);
			return InteractionResult.sidedSuccess(l.isClientSide());
		}
		if (!l.isClientSide()) {
			if (!pl.getAbilities().instabuild)
				st.shrink(1);
			l.setBlock(p, s.setValue(ARMED, true), 3);
			l.playSound(null, p, SoundEvents.TRIPWIRE_ATTACH, SoundSource.BLOCKS, 0.6F, 1.6F);
		}
		return InteractionResult.sidedSuccess(l.isClientSide());
	}
}
