package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.mcreator.mythologyolenchik.settlement.*;

public final class FairAttractionRenderer implements BlockEntityRenderer<FairAttractionEntity> {
    private static final ResourceLocation TEXTURE=new ResourceLocation("mythology_olenchik","textures/block/fair_games.png");
    private final Font font;
    private static final ItemStack EMERALD=new ItemStack(Items.EMERALD);
    public FairAttractionRenderer(BlockEntityRendererProvider.Context context){font=context.getFont();}
    @Override public void render(FairAttractionEntity game,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        pose.pushPose();pose.translate(.5,0,.5);pose.mulPose(Axis.YP.rotationDegrees(-game.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot()));
        double elapsed=game.phase==3?game.sinceResult(partial):game.elapsed(partial);
        for(var face:FairDisplayGeometry.scene(game.kind(),elapsed,game.phase,game.seed,game.stake,game.ball,game.score,game.vision)) {
            VertexConsumer consumer=buffers.getBuffer(face.alpha()<1?RenderType.entityTranslucent(TEXTURE):RenderType.entityCutoutNoCull(TEXTURE));
            float[][] p=face.vertices();float ux=p[1][0]-p[0][0],uy=p[1][1]-p[0][1],uz=p[1][2]-p[0][2],vx=p[3][0]-p[0][0],vy=p[3][1]-p[0][1],vz=p[3][2]-p[0][2];
            float nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx,length=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);if(length<.00001F){nx=0;ny=0;nz=1;length=1;}
            float u=(face.tile()%8)*.125F,v=(face.tile()/8)*.125F;float[][] uv={{u,v+.125F},{u+.125F,v+.125F},{u+.125F,v},{u,v}};
            int color=face.color(),packed=face.glow()?LightTexture.FULL_BRIGHT:light;
            for(int i=0;i<4;i++)consumer.vertex(pose.last().pose(),p[i][0],p[i][1],p[i][2]).color((color>>16)&255,(color>>8)&255,color&255,(int)(face.alpha()*255)).uv(uv[i][0],uv[i][1]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(packed).normal(pose.last().normal(),nx/length,ny/length,nz/length).endVertex();
        }
        if(Minecraft.getInstance().player!=null&&Minecraft.getInstance().player.distanceToSqr(game.getBlockPos().getX()+.5,game.getBlockPos().getY()+1,game.getBlockPos().getZ()+.5)<20*20) {
            String title=switch(game.kind()){case 0->"Видіння у скляній кулі";case 1->"Випробування силача";case 2->"Де горошина?";default->"Колесо фортуни";};
            String status=game.phase==3?game.result:game.kind()==1&&game.phase==1?"СИЛА: "+(int)FairGameRules.power(game.elapsed(partial))+" / 100 · бий молотом на піку":game.kind()==2&&game.phase==2?"Обери кухоль":game.phase>0?"Стеж за атракціоном…":game.kind()==2?"Ставка 1, 3 чи 5 смар. · плату бере наперсточник":game.kind()==0?"Передбачення: 3 смар. · плату бере ворожка":"Гра: 2 смар. · плату бере господар шатра";
            if(game.kind()==3)wheelLabels(game,elapsed,pose,buffers,light);
            if(game.kind()==3&&game.phase==0)status=status+" · виграш — кількість мідяків у секторі під червоною стрілкою";
            double y=game.kind()==1?3.85:game.kind()==3?2.95:1.95;
            text(pose,buffers,title,y,0xffe4a3);text(pose,buffers,status,y-.18,game.phase==3?0xc0f5af:0xffffff);
        }
        pose.popPose();
    }
    /**
     * Підписи секторів колеса фортуни: велике число виграшу (0 — сірий, джекпот 6 — золотий) і справжня іконка смарагду,
     * повернуті «головою» назовні та крутяться разом з колесом — що випаде під стрілкою, видно здалеку.
     */
    private void wheelLabels(FairAttractionEntity game,double elapsed,PoseStack pose,MultiBufferSource buffers,int light) {
        double rotation=Math.toRadians(game.phase==0?0:FairGameRules.wheelAngle(game.seed,game.phase==3?FairGameRules.WHEEL_TIME:elapsed));
        var items=Minecraft.getInstance().getItemRenderer();
        pose.pushPose();pose.translate(0,1.63,0);pose.mulPose(Axis.ZP.rotation((float)-rotation));
        for(int sector=0;sector<8;sector++) {
            double a=(sector+.5)*Math.PI/4;int prize=FairGameRules.WHEEL_PRIZES[sector];
            pose.pushPose();pose.mulPose(Axis.ZP.rotation((float)-a));
            // число — ближче до обода
            pose.pushPose();pose.translate(0,.60,.142);pose.scale(-.024F,-.024F,.024F);
            var label=net.minecraft.network.chat.Component.literal(String.valueOf(prize * 5)).getVisualOrderText();
            int color=prize==0?0xb8b8b8:prize>=6?0xffd23c:prize>=3?0xfff27a:0xffffff;
            font.drawInBatch8xOutline(label,-font.width(label)/2F,-4,color,0x1a1210,pose.last().pose(),buffers,LightTexture.FULL_BRIGHT);
            pose.popPose();
            // іконка смарагду — ближче до осі; у порожньому секторі її нема
            if(prize>0) {
                pose.pushPose();pose.translate(0,.33,.15);pose.scale(.30F,.30F,.30F);
                items.renderStatic(new ItemStack(net.mcreator.mythologyolenchik.settlement.Economy.copper),ItemDisplayContext.FIXED,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,pose,buffers,game.getLevel(),0);
                pose.popPose();
            }
            pose.popPose();
        }
        pose.popPose();
    }
    private void text(PoseStack pose,MultiBufferSource buffers,String text,double y,int color) {
        pose.pushPose();pose.translate(0,y,.68);pose.scale(-.007F,-.007F,.007F);
        var lines=font.split(net.minecraft.network.chat.Component.literal(text),220);int row=0;
        for(var line:lines)font.drawInBatch(line,-font.width(line)/2F,row++*10,color,false,pose.last().pose(),buffers,Font.DisplayMode.NORMAL,0x550e1020,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
    @Override public boolean shouldRenderOffScreen(FairAttractionEntity game){return true;}
}
