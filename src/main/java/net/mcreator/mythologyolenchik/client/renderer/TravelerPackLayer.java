package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.mcreator.mythologyolenchik.client.model.SettlerModel;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

/** Полотняна торба: шкіряна кришка, бічні кишені, ремені, пряжки, скатана ковдра й кухоль. */
public final class TravelerPackLayer extends RenderLayer<SettlerEntity,SettlerModel> {
	public static final ModelLayerLocation LAYER=new ModelLayerLocation(new ResourceLocation("mythology_olenchik","traveler_pack"),"main");
	private static final ResourceLocation TEXTURE=new ResourceLocation("mythology_olenchik","textures/entities/traveler_pack.png");
	private static final ResourceLocation SACK_TEXTURE=new ResourceLocation("mythology_olenchik","textures/entities/traveler_sack.png");
	private final ModelPart pack;
	public TravelerPackLayer(RenderLayerParent<SettlerEntity,SettlerModel> renderer,ModelPart pack) { super(renderer);this.pack=pack; }
	public static LayerDefinition createLayer() {
		MeshDefinition mesh=new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("pack",CubeListBuilder.create()
				.texOffs(0,0).addBox(-4,1,0,8,9,4)
				.texOffs(0,26).addBox(-4.2F,8.7F,-0.1F,8.4F,1.3F,4.2F)
				.texOffs(26,0).addBox(-4.25F,0.2F,-0.25F,8.5F,2,4.6F)
				.texOffs(26,12).addBox(-5.5F,4,1,1.6F,4,2.8F)
				.texOffs(40,12).addBox(3.9F,4,1,1.6F,4,2.8F)
				.texOffs(56,20).addBox(-3.5F,1,-5.2F,1,8,0.6F)
				.texOffs(56,20).addBox(2.5F,1,-5.2F,1,8,0.6F)
				.texOffs(50,30).addBox(-3.5F,0,-4.7F,1,0.6F,5)
				.texOffs(50,30).addBox(2.5F,0,-4.7F,1,0.6F,5)
				.texOffs(0,40).addBox(-5.5F,-2,0.2F,11,2.5F,4)
				.texOffs(42,40).addBox(5.5F,5,0.5F,2.2F,3,2.4F)
				.texOffs(54,44).addBox(-3.4F,5,-5.4F,0.8F,1.3F,0.8F)
				.texOffs(54,44).addBox(2.6F,5,-5.4F,0.8F,1.3F,0.8F),PartPose.offset(0,-12,2.4F));
		// М'який мішок зі звуженим зав'язаним горлом, без клапана й кишень рюкзака.
		mesh.getRoot().addOrReplaceChild("sack",CubeListBuilder.create()
				.texOffs(0,0).addBox(-4.8F,3,-0.1F,9.6F,5.5F,5.8F)
				.texOffs(0,16).addBox(-4.2F,1,0.25F,8.4F,2,5)
				.texOffs(0,26).addBox(-3.8F,8.5F,0.3F,7.6F,2,4.8F)
				.texOffs(32,0).addBox(-2,-1,1.3F,4,2,3.4F)
				.texOffs(32,8).addBox(-2.5F,-2.2F,1.1F,5,1.2F,3.8F)
				.texOffs(50,0).addBox(-2.6F,-0.5F,1,5.2F,0.7F,0.6F)
				.texOffs(50,0).addBox(-2.6F,-0.5F,4.6F,5.2F,0.7F,0.6F)
				.texOffs(50,4).addBox(-2.6F,-0.5F,1,0.6F,0.7F,4.2F)
				.texOffs(50,4).addBox(2,-0.5F,1,0.6F,0.7F,4.2F)
				.texOffs(50,10).addBox(-0.7F,-0.5F,4.9F,1.4F,1.2F,0.8F)
				.texOffs(49,16).addBox(-3.3F,0,-5.2F,0.8F,0.7F,6.3F)
				.texOffs(49,16).addBox(2.5F,0,-5.2F,0.8F,0.7F,6.3F)
				.texOffs(50,24).addBox(-3.3F,0.5F,-5.2F,0.8F,7.5F,0.6F)
				.texOffs(50,24).addBox(2.5F,0.5F,-5.2F,0.8F,7.5F,0.6F)
				.texOffs(48,36).addBox(-3.3F,7.5F,-5.4F,6.6F,0.7F,0.8F)
				.texOffs(50,24).addBox(-0.4F,0.5F,5.75F,0.8F,7,0.6F)
				.texOffs(52,25).addBox(-3.3F,0.5F,-5.1F,0.8F,9,0.7F)
				.texOffs(52,25).addBox(2.5F,0.5F,-5.1F,0.8F,9,0.7F)
				.texOffs(0,40).addBox(1.8F,-4.5F,3.1F,0.7F,4,0.6F)
				.texOffs(5,40).addBox(1.2F,-5.5F,2.8F,1.9F,1.5F,1.1F)
				.texOffs(16,40).addBox(-1.9F,-2.6F,2.9F,2.5F,0.7F,1.8F),PartPose.offset(0,-12,2.5F));
		return LayerDefinition.create(mesh,64,64);
	}
	@Override public void render(PoseStack pose,MultiBufferSource buffers,int light,SettlerEntity e,float swing,float amount,float partial,float age,float yaw,float pitch) {
		int style=e.travelLook();
		if(style!=2&&style!=4||e.isInvisible()||e.corpse())return;
		pose.pushPose();
		getParentModel().translateToUpper(pose);
		pack.getChild("pack").visible=style==2;
		pack.getChild("sack").visible=style==4;
		pack.getChild("pack").zRot=Mth.sin(swing*0.6662F)*amount*0.025F;
		pack.getChild("sack").zRot=Mth.sin(swing*0.6662F)*amount*0.04F;
		pack.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(style==4?SACK_TEXTURE:TEXTURE)),light,OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}
}
