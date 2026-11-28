package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Thin stretched linen: flat awning, sloping roof or hanging curtain. Can be recoloured with dye. */
public final class FairCanvasBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<DyeColor> COLOR=EnumProperty.create("color",DyeColor.class);
    /** 0 плаский піддашок, 1 скат, 2 завіса, 3 завіса до жердини (заходить у сусідній блок), 4 завіса під скат (вища),
     *  5 — обидва, 6 верх фронтону, зрізаний по скату, 7 скат із трикутником фронтону, 8 скат над жердиною (клин), 9 верх фронтону до жердини.
     *  Трикутник фронтону належить стіні (тому він її кольору), 7 лишився простим скатом для старих шатер. */
    public static final int FLAT=0,SLOPE=1,PANEL=2,PANEL_EXT=3,PANEL_TALL=4,PANEL_TALL_EXT=5,GABLE_CUT=6,GABLE_FILL=7,POST_CAP=8,GABLE_CUT_EXT=9;
    public static final IntegerProperty FORM=IntegerProperty.create("form",0,9);
    public FairCanvasBlock() {
        super(Properties.of().strength(.4F).sound(SoundType.WOOL).noOcclusion().ignitedByLava());
        registerDefaultState(stateDefinition.any().setValue(FACING,Direction.SOUTH).setValue(COLOR,DyeColor.WHITE).setValue(FORM,0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(FACING,COLOR,FORM);}
    @Override public BlockState rotate(BlockState state,Rotation rotation){return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));}
    @Override public BlockState mirror(BlockState state,Mirror mirror){return state.rotate(mirror.getRotation(state.getValue(FACING)));}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        int form=state.getValue(FORM);Direction face=state.getValue(FACING);
        if(form==0)return Block.box(0,0,0,16,2,16);
        boolean z=face.getAxis()==Direction.Axis.Z;
        if(form>=PANEL&&form<=PANEL_TALL_EXT)return z?Block.box(0,0,7,16,16,9):Block.box(7,0,0,9,16,16); // завіса по осі стовпців
        if(form==GABLE_CUT||form==GABLE_CUT_EXT)return z?Block.box(7,0,0,9,16,16):Block.box(0,0,7,16,16,9); // фронтон — поперек ската
        // скат: нижня поверхня від -6 px до +10 px — у цьому блоці лише його верхня частина
        VoxelShape shape=Shapes.empty();
        if(form==POST_CAP)shape=z?Block.box(7,0,6,9,4,16):Block.box(6,0,7,16,4,9);
        for(int i=6;i<16;i++) {
            int lo=i-6,hi=Math.min(16,i-4);
            VoxelShape strip=switch(face){case NORTH->Block.box(0,lo,15-i,16,hi,16-i);case WEST->Block.box(15-i,lo,0,16-i,hi,16);case EAST->Block.box(i,lo,0,i+1,hi,16);default->Block.box(0,lo,i,16,hi,i+1);};
            shape=Shapes.or(shape,strip);
        }return shape;
    }
    /** Похилий дах і завіси — тонке полотно: крізь завісу проходиш (відхиляєш), на дах не вилізти; плаский піддашок тримає. */
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        return state.getValue(FORM)==0?Block.box(0,0,0,16,2,16):Shapes.empty();
    }
    public static ItemStack stack(DyeColor color) {
        ItemStack item = new ItemStack(SettlementContent.fairCanvas);
        item.getOrCreateTagElement("BlockStateTag").putString("color", color.getName());
        return item;
    }

    @Override public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return stack(state.getValue(COLOR));
    }

    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
        // поруч уже натягнуте полотно — продовжити його (той самий нахил, бік і колір): так полотна зростаються в одне
        BlockState near = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(face.getOpposite()));
        if (near.is(this) && !ctx.isSecondaryUseActive()) {
            int f = near.getValue(FORM);
            if (f == FLAT || f == SLOPE || f == PANEL || f == PANEL_TALL)
                return defaultBlockState().setValue(FACING, near.getValue(FACING)).setValue(FORM, f).setValue(COLOR, colorOf(ctx.getItemInHand(), near.getValue(COLOR)));
        }
        return defaultBlockState().setValue(FACING, facing).setValue(FORM, face.getAxis().isHorizontal() ? PANEL : FLAT).setValue(COLOR, colorOf(ctx.getItemInHand(), DyeColor.WHITE));
    }

    static DyeColor colorOf(ItemStack s, DyeColor def) {
        var t = s.getTag();
        if (t != null && t.contains("BlockStateTag")) {
            DyeColor c = DyeColor.byName(t.getCompound("BlockStateTag").getString("color"), null);
            if (c != null)
                return c;
        }
        return def;
    }

    /** Порядок форм, які гравець перебирає Shift + порожньою рукою: рівно, під кутом, стінка, висока стінка. */
    static final int[] CYCLE = {FLAT, SLOPE, PANEL, PANEL_TALL};

    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        ItemStack stack=player.getItemInHand(hand);
        if (stack.isEmpty() && player.isShiftKeyDown()) { // натягнути інакше: рівно → під кутом → стінкою → високою стінкою
            if (!level.isClientSide) {
                int f = state.getValue(FORM), k = 0;
                for (int i = 0; i < CYCLE.length; i++) if (CYCLE[i] == f) k = i + 1;
                level.setBlock(pos, state.setValue(FORM, CYCLE[k % CYCLE.length]), 3);
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.WOOL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, .8F, 1.1F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(net.minecraft.world.item.Items.STICK)) { // повернути нахил
            if (!level.isClientSide) level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()), 3);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if(!(stack.getItem() instanceof DyeItem dye))return InteractionResult.PASS;
        if(!level.isClientSide){level.setBlock(pos,state.setValue(COLOR,dye.getDyeColor()),3);if(!player.getAbilities().instabuild)stack.shrink(1);}
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
