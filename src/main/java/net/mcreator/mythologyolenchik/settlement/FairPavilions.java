package net.mcreator.mythologyolenchik.settlement;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

/** Eight-block pavilions around the market: wide entrances, seats, linen roofs and individual furnishings. */
final class FairPavilions {
    public static final String[] TITLES={"Ворожка","Ярмарковий силач","Наперсточник","Господар колеса фортуни","Крамар оберегів і книжок","Кондитерка"};
    private static final int[][] SITES={{-11,23,1},{-11,10,1},{1,25,0},{13,25,0},{27,2,3},{27,14,3}};
    static int[] point(int role,int x,int z) {
        int[] site=SITES[role];return switch(site[2]){case 1->new int[]{site[0]+7-z,site[1]+x};case 3->new int[]{site[0]+z,site[1]+7-x};default->new int[]{site[0]+x,site[1]+z};};
    }
    static Direction direction(int role){return switch(SITES[role][2]){case 1->Direction.EAST;case 3->Direction.WEST;default->Direction.NORTH;};}
    static int height(CompoundTag fair,int role) {int[] pads=fair.getIntArray("Pads");return pads.length>role+10?pads[role+10]:0;}
    static void levels(CompoundTag fair,int[] pads) {
        int[] ground=fair.getIntArray("Ground");
        for(int role=0;role<6;role++){int[] a=point(role,0,0),b=point(role,7,7);pads[10+role]=FairGround.median(ground,Math.min(a[0],b[0]),Math.min(a[1],b[1]),Math.max(a[0],b[0]),Math.max(a[1],b[1]));}
    }
    static BlockPos at(Builder b,CompoundTag fair,int role,int x,int y,int z){int[] p=point(role,x,z);return b.world(p[0],height(fair,role)+y,p[1]);}
    static List<Builder.Rec> pieces(Builder builder,CompoundTag fair,int role) {
        List<Builder.Rec> raw=new ArrayList<>();Builder b=builder.recorder(raw);
        int color=role==0?10:role==1?14:role==2?11:role==3?4:role==4?9:1;
        var dye=DyeColor.byId(color);var white=DyeColor.WHITE;
        // Чотири жердини по кутах (до самого даху), двосхилий дах від піддашка над входом до піддашка ззаду: схил лежить
        // на верхівках жердин; бічні й задня завіси — по осі жердин, від землі до даху, без щілин.
        for(int x:new int[]{0,7})for(int z:new int[]{0,7})b.fill(x,1,z,x,4,z,Blocks.SPRUCE_FENCE.defaultBlockState());
        for(int x=0;x<8;x++)for(int z=-1;z<=8;z++) {
            boolean side=x==0||x==7;
            int form=!side?FairCanvasBlock.SLOPE:z==0||z==7?FairCanvasBlock.POST_CAP:FairCanvasBlock.SLOPE;
            b.set(x,roof(z),z,cloth(x%3==2?white:dye,form,slope(z)));
        }
        // задня завіса з виходом посередині: крайні полотнища — до жердин, верхній ряд — під самий скат
        for(int x=1;x<=6;x++)for(int y=1;y<roof(7);y++) {
            if((x==3||x==4)&&y<=2)continue;
            boolean top=y==roof(7)-1,end=x==1||x==6;
            int form=end?(top?FairCanvasBlock.PANEL_TALL_EXT:FairCanvasBlock.PANEL_EXT):top?FairCanvasBlock.PANEL_TALL:FairCanvasBlock.PANEL;
            b.set(x,y,7,cloth(x%3==2?white:dye,form,x==6?Direction.NORTH:Direction.SOUTH));
        }
        // бічні завіси (фронтони): крайні — до жердин, верхній блок зрізаний по скату, разом із трикутником під скатом
        for(int x:new int[]{0,7})for(int z=1;z<=6;z++)for(int y=1;y<roof(z);y++) {
            DyeColor c=z%3==2?white:dye;
            if(y==roof(z)-1)b.set(x,y,z,cloth(c,z==1||z==6?FairCanvasBlock.GABLE_CUT_EXT:FairCanvasBlock.GABLE_CUT,slope(z)));
            else if(z==1||z==6)b.set(x,y,z,cloth(c,FairCanvasBlock.PANEL_EXT,z==1?Direction.WEST:Direction.EAST));
            else b.set(x,y,z,cloth(c,FairCanvasBlock.PANEL,Direction.WEST));
        }
        for(int x:new int[]{1,6}){b.set(x,1,0,Blocks.BARREL.defaultBlockState());b.set(x,2,0,Blocks.LANTERN.defaultBlockState());}
        for(int x=2;x<=5;x++)for(int z=0;z<=5;z++)b.set(x,1,z,(role==0?Blocks.PURPLE_CARPET:role==1?Blocks.RED_CARPET:Blocks.BLUE_CARPET).defaultBlockState());
        b.set(1,1,5,Builder.facing(DecorBlocks.LAVA.defaultBlockState(),Direction.EAST));
        b.set(6,1,5,Builder.facing(DecorBlocks.LAVA.defaultBlockState(),Direction.WEST));
        if(role<4) {
            b.set(3,1,3,SettlementContent.fairAttraction.defaultBlockState().setValue(FairAttractionBlock.KIND,role).setValue(HorizontalDirectionalBlock.FACING,Direction.NORTH));
            b.set(5,1,6,DecorBlocks.SKRYNIA.defaultBlockState());
            if(role==0){b.set(2,1,6,Blocks.BOOKSHELF.defaultBlockState());b.set(2,2,6,Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT,true));}
            if(role==1){b.set(1,1,3,Blocks.HAY_BLOCK.defaultBlockState());b.set(6,1,3,Blocks.ANVIL.defaultBlockState());}
            if(role==2)b.set(5,1,3,net.mcreator.mythologyolenchik.decor.Retired.jug());
            if(role==3)b.set(5,2,6,Blocks.GOLD_BLOCK.defaultBlockState());
        } else {
            for(int x=1;x<=5;x++){if(x==4)continue;b.set(x,1,3,Builder.slab(Blocks.SPRUCE_SLAB.defaultBlockState(),true));}
            if(role==4){b.fill(1,1,6,2,2,6,Blocks.BOOKSHELF.defaultBlockState());b.set(2,2,3,Blocks.AMETHYST_CLUSTER.defaultBlockState());b.set(3,2,3,net.mcreator.mythologyolenchik.decor.Retired.jug());}
            else {b.set(1,2,3,Blocks.CAKE.defaultBlockState());b.set(3,2,3,Blocks.PUMPKIN.defaultBlockState());b.set(2,1,6,Blocks.SMOKER.defaultBlockState());b.set(5,1,6,Blocks.HAY_BLOCK.defaultBlockState());}
        }
        Map<BlockPos,Builder.Rec> result=new LinkedHashMap<>();Rotation rotation=Builder.rotationFor(direction(role));
        for(Builder.Rec pc:raw){int[] p=point(role,pc.x(),pc.z());var rec=new Builder.Rec(p[0],pc.y()+height(fair,role),p[1],pc.state().rotate(rotation));result.put(new BlockPos(rec.x(),rec.y(),rec.z()),rec);}
        return new ArrayList<>(result.values());
    }
    /** Висота схилу даху над рядом z: піддашки -1 і 8 — на 4, гребінь між рядами 3 і 4 — на 8,5. */
    private static int roof(int z){return 4+Math.min(z+1,8-z);}
    /** Куди здіймається скат над рядом z: перед — до гребеня на південь, зад — на північ. */
    private static Direction slope(int z){return z<=3?Direction.SOUTH:Direction.NORTH;}
    private static BlockState cloth(DyeColor color,int form,Direction facing){return SettlementContent.fairCanvas.defaultBlockState().setValue(FairCanvasBlock.COLOR,color).setValue(FairCanvasBlock.FORM,form).setValue(FairCanvasBlock.FACING,facing);}
    static MerchantOffers offers(int role) {
        MerchantOffers out=new MerchantOffers();Object[][] goods=role==4?new Object[][]{{Items.BOOK,2,1},{Items.AMETHYST_SHARD,4,2},{Items.COMPASS,1,4},{Items.NAME_TAG,1,5},{Items.GLOW_BERRIES,3,2},{Items.ENDER_PEARL,1,7}}:new Object[][]{{Items.COOKIE,8,1},{Items.PUMPKIN_PIE,2,2},{Items.HONEY_BOTTLE,1,2},{Items.CAKE,1,4},{Items.APPLE,4,1},{Items.GOLDEN_CARROT,2,3}};
        out.add(new MerchantOffer(new ItemStack(SettlementContent.fairMedal,role==4?4:2),new ItemStack(role==4?Items.NAME_TAG:Items.CAKE),4,2,.05F));
        for(Object[] g:goods)out.add(new MerchantOffer(new ItemStack(Items.EMERALD,(int)g[2]),new ItemStack((Item)g[0],(int)g[1]),8,2,.05F));return out;
    }
    private FairPavilions() {}
}
