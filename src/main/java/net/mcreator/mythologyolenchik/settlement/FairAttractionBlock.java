package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class FairAttractionBlock extends BaseEntityBlock {
    public static final IntegerProperty KIND=IntegerProperty.create("kind",0,3);
    public FairAttractionBlock(){super(Properties.of().strength(1.5F).sound(SoundType.WOOD).noOcclusion());registerDefaultState(stateDefinition.any().setValue(KIND,0).setValue(HorizontalDirectionalBlock.FACING,Direction.SOUTH));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(KIND,HorizontalDirectionalBlock.FACING);}
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(HorizontalDirectionalBlock.FACING,r.rotate(s.getValue(HorizontalDirectionalBlock.FACING)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(HorizontalDirectionalBlock.FACING)));}
    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c){return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,c.getHorizontalDirection().getOpposite());}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new FairAttractionEntity(p,s);}
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return Block.box(0,0,0,16,s.getValue(KIND)==1?8:16,16);}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(!l.isClientSide&&player instanceof net.minecraft.server.level.ServerPlayer sp&&l.getBlockEntity(p) instanceof FairAttractionEntity game)game.interact(sp,hit.getLocation());
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> type){return l.isClientSide?null:createTickerHelper(type,SettlementContent.fairAttractionEntity,FairAttractionEntity::tick);}
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){if(s.getBlock()!=next.getBlock()&&l.getBlockEntity(p) instanceof FairAttractionEntity game)game.cancel();super.onRemove(s,l,p,next,moving);}
}
