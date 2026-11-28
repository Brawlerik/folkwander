package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Кінська упряж для коня в запрягу кибитки — у координатах ванільної HorseModel (земля на y=24, голова до -z):
 * хомут на шиї з кленовими клешнями, сіделко й черезсідельник, шлея ззаду, посторонки вздовж боків до ваги (вальок)
 * перед самим передком воза. Текстура: blockbench/harness_gen.py (64x64).
 */
public class HarnessModel {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "harness"), "main");
	/** Де закінчуються посторонки (вага) — пікселі моделі коня позаду крупа. */
	public static final float TRACE_END = 25.8F;
	private final ModelPart root;

	public HarnessModel(ModelPart root) {
		this.root = root;
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition r = mesh.getRoot();
		// A narrow padded collar hugs the vanilla neck; brass fittings do not form a wooden cage around the head.
		r.addOrReplaceChild("collar",CubeListBuilder.create()
			.texOffs(0,0).addBox(-2.8F,3.6F,-2.5F,.65F,1.4F,8)
			.texOffs(0,0).addBox(2.15F,3.6F,-2.5F,.65F,1.4F,8)
			.texOffs(0,14).addBox(-2.15F,3.6F,-2.5F,4.3F,1.4F,.65F)
			.texOffs(0,14).addBox(-2.15F,3.6F,4.85F,4.3F,1.4F,.65F)
			.texOffs(24,40).addBox(-3.0F,3.4F,3.8F,.4F,1.6F,.8F)
			.texOffs(24,40).addBox(2.6F,3.4F,3.8F,.4F,1.6F,.8F),PartPose.offsetAndRotation(0,4,-12,(float)Math.PI/6,0,0));
		r.addOrReplaceChild("pad",CubeListBuilder.create()
			.texOffs(0,24).addBox(-5.35F,2.7F,-6,10.7F,.4F,3)
			.texOffs(0,32).addBox(5.1F,3,-4.8F,.25F,10.2F,.7F)
			.texOffs(0,32).addBox(-5.35F,3,-4.8F,.25F,10.2F,.7F)
			.texOffs(8,32).addBox(-5.35F,13,-4.8F,10.7F,.25F,.7F),PartPose.ZERO);
		r.addOrReplaceChild("breeching",CubeListBuilder.create()
			.texOffs(0,36).addBox(-5.35F,9.2F,10.1F,10.7F,.5F,.3F)
			.texOffs(30,24).addBox(5.1F,9.2F,2,.25F,.5F,8.4F)
			.texOffs(30,24).addBox(-5.35F,9.2F,2,.25F,.5F,8.4F)
			.texOffs(30,36).addBox(-.3F,3,2,.6F,.25F,8.3F),PartPose.ZERO);
		float len=TRACE_END+11;
		r.addOrReplaceChild("traces",CubeListBuilder.create()
			.texOffs(40,0).addBox(5.25F,7.8F,-11,.3F,.5F,len)
			.texOffs(40,0).addBox(-5.55F,7.8F,-11,.3F,.5F,len)
			.texOffs(0,52).addBox(-6.1F,7.5F,TRACE_END,12.2F,.7F,.8F)
			.texOffs(24,46).addBox(-.4F,7.3F,TRACE_END+.6F,.8F,1.2F,.8F),PartPose.ZERO);
		return LayerDefinition.create(mesh, 128, 64);
	}

	public void render(PoseStack pose, VertexConsumer v, int light, int overlay) {
		root.render(pose, v, light, overlay);
	}

	/** Ends are transformed from the wagon's real hitch into this horse's local frame every frame. */
	public void renderConnected(PoseStack pose,VertexConsumer consumer,int light,int overlay,org.joml.Vector3f left,org.joml.Vector3f right) {
		root.getChild("traces").visible=false;
		root.render(pose,consumer,light,overlay);
		strap(pose,consumer,light,overlay,new org.joml.Vector3f(-5.4F/16,7.8F/16,-11F/16),left,.022F,false);
		strap(pose,consumer,light,overlay,new org.joml.Vector3f(5.4F/16,7.8F/16,-11F/16),right,.022F,false);
		strap(pose,consumer,light,overlay,left,right,.045F,true);
	}
	private static void strap(PoseStack pose,VertexConsumer consumer,int light,int overlay,org.joml.Vector3f from,org.joml.Vector3f to,float width,boolean wood) {
		org.joml.Vector3f delta=new org.joml.Vector3f(to).sub(from);float length=delta.length();if(length<.001F)return;
		pose.pushPose();pose.translate(from.x,from.y,from.z);delta.div(length);pose.mulPose(new org.joml.Quaternionf().rotationTo(0,0,1,delta.x,delta.y,delta.z));
		float r=width/2;float[][] vertices={{-r,-r,0},{r,-r,0},{r,r,0},{-r,r,0},{-r,-r,length},{r,-r,length},{r,r,length},{-r,r,length}};
		int[][] faces={{0,3,2,1},{4,5,6,7},{0,1,5,4},{3,7,6,2},{0,4,7,3},{1,2,6,5}};float[][] normals={{0,0,-1},{0,0,1},{0,-1,0},{0,1,0},{-1,0,0},{1,0,0}};
		float u=wood?0:40F/128,v=wood?52F/64:0;
		for(int i=0;i<6;i++)for(int corner=0;corner<4;corner++){float[] p=vertices[faces[i][corner]],n=normals[i];consumer.vertex(pose.last().pose(),p[0],p[1],p[2]).color(255,255,255,255).uv(u+(corner==1||corner==2?.12F:0),v+(corner>=2?.04F:0)).overlayCoords(overlay).uv2(light).normal(pose.last().normal(),n[0],n[1],n[2]).endVertex();}
		pose.popPose();
	}
}
