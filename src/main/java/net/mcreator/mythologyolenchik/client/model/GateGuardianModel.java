package net.mcreator.mythologyolenchik.client.model;

import net.mcreator.mythologyolenchik.settlement.GateGuardian;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

public final class GateGuardianModel extends HierarchicalModel<GateGuardian> {
	private final ModelPart root, rig, chest, head, jaw, tail, hammer;
	private final ModelPart[] arms = new ModelPart[2], forearms = new ModelPart[2], thighs = new ModelPart[2], shins = new ModelPart[2];

	public GateGuardianModel(ModelPart root) {
		this.root = root;
		rig = root.getChild("rig");
		chest = rig.getChild("chest");
		head = chest.getChild("head");
		jaw = head.getChild("jaw");
		tail = rig.getChild("tail");
		for (int i = 0; i < 2; i++) {
			arms[i] = chest.getChild("arm" + i);
			forearms[i] = arms[i].getChild("elbow");
			thighs[i] = rig.getChild("leg" + i);
			shins[i] = thighs[i].getChild("hock");
		}
		hammer = forearms[1].getChild("hammer");
	}

	@Override public ModelPart root() { return root; }

	public static LayerDefinition layer() {
		var mesh = new MeshDefinition();
		var rig = part(mesh.getRoot(), "rig", CubeListBuilder.create().texOffs(0,37).addBox(-7,-2,-4,14,8,9)
				.texOffs(82,43).addBox(-7,3,-5,14,3,10)
				.texOffs(104,92).addBox(-2,3,-5.5F,4,3,1), 0, 2, 0);
		var chest = part(rig, "chest", CubeListBuilder.create().texOffs(0,0).addBox(-10,-15,-6,20,16,12)
				.texOffs(0,33).addBox(-8,-5,-7,16,7,8)
				.texOffs(59,10).addBox(-12,-15,-5,24,5,10)
				.texOffs(93,93).addBox(-5,-11,-6.6F,10,2,1), 0, 0, 0);
		var head = part(chest, "head", CubeListBuilder.create().texOffs(0,63).addBox(-5,-9,-5,10,10,8)
				.texOffs(35,65).addBox(-4,-5,-9,8,4,5)
				.texOffs(34,70).addBox(-2,-5.8F,-9.25F,4,2,1), 0,-14,-2);
		part(head,"brow",CubeListBuilder.create().texOffs(36,74).addBox(-5,-.4F,-1.5F,10,2,2)
				.texOffs(96,100).addBox(-4.3F,1,-1.9F,2.7F,1.4F,.7F)
				.texOffs(96,100).addBox(1.6F,1,-1.9F,2.7F,1.4F,.7F),0,-7,-5);
		part(head,"jaw",CubeListBuilder.create().texOffs(45,65).addBox(-3.7F,0,-5.7F,7.4F,2,6)
				.texOffs(108,98).addBox(-3, -2,-4.8F,1.5F,3,1.5F)
				.texOffs(108,98).addBox(1.6F,-2,-4.8F,1.5F,3,1.5F),0,-.7F,-3);
		for (int sign : new int[]{-1,1}) {
			var horn = head.addOrReplaceChild("horn"+sign,CubeListBuilder.create().texOffs(85,65).addBox(-2,-5,-2,4,6,4),
					PartPose.offsetAndRotation(4.1F*sign,-7,1.1F,-.28F,0,.38F*sign));
			var bend = horn.addOrReplaceChild("bend",CubeListBuilder.create().texOffs(102,64).addBox(-1.5F,-5,-1.5F,3,6,3),
					PartPose.offsetAndRotation(0,-4.7F,0,.49F,0,-.62F*sign));
			bend.addOrReplaceChild("tip",CubeListBuilder.create().texOffs(114,66).addBox(-.8F,-4,-.9F,1.6F,4.5F,1.8F),
					PartPose.offsetAndRotation(0,-4.5F,0,.34F,0,-.25F*sign));
			part(head,"ear"+sign,CubeListBuilder.create().texOffs(34,86).addBox(sign<0?-4:0,0,0,4,2,3),sign*4,-4,0);
		}
		for (int i=0; i<2; i++) {
			int sign = i == 0 ? 1 : -1;
			var arm=part(chest,"arm"+i,CubeListBuilder.create().texOffs(53,0).addBox(-3,-3,-3.5F,6,10,7)
					.texOffs(80,24).addBox(-4,-4,-4.5F,8,5,8)
					.texOffs(113,42).addBox(-1.4F,-6,-1.5F,2.8F,3,3),11*sign,-10,0);
			var elbow=part(arm,"elbow",CubeListBuilder.create().texOffs(55,21).addBox(-3,-.5F,-3,6,10,6)
					.texOffs(52,43).addBox(-3.5F,1,-3.5F,7,4,7)
					.texOffs(52,54).addBox(-2.7F,8.3F,-3.3F,5.4F,3.8F,6.6F),0,6,0);
			if (i==1)
				part(elbow,"hammer",CubeListBuilder.create().texOffs(71,80).addBox(-1,7,-15,2,2,27)
						.texOffs(0,106).addBox(-5.5F,2,-20,11,12,9)
						.texOffs(47,104).addBox(-6.5F,3,-19,13,10,7)
						.texOffs(104,92).addBox(-2,6,-20.6F,4,4,1),-.4F,1.5F,0);
			var leg=part(rig,"leg"+i,CubeListBuilder.create().texOffs(0,82).addBox(-3.5F,-1,-3,7,8,6)
					.texOffs(30,82).addBox(-3,-.5F,-3.8F,6,5,1),sign*4.5F,5,0);
			var shin=part(leg,"hock",CubeListBuilder.create().texOffs(60,65).addBox(-2.7F,-.1F,-2.4F,5.4F,7,5),0,7,0);
			part(shin,"hoof",CubeListBuilder.create().texOffs(53,85)
					.addBox(-3,0,-5,2.8F,3,7).texOffs(53,85).addBox(.2F,0,-5,2.8F,3,7),0,5,0);
		}
		var tail=part(rig,"tail",CubeListBuilder.create().texOffs(95,43).addBox(-2,-1,0,4,4,9),0,3,4);
		var end=tail.addOrReplaceChild("end",CubeListBuilder.create().texOffs(96,56).addBox(-1.35F,-1,0,2.7F,2.7F,7),
				PartPose.offsetAndRotation(0,0,7,-.42F,0,0));
		part(end,"tip",CubeListBuilder.create().texOffs(113,48).addBox(-2,-1,0,4,3,4),0,0,6);
		return LayerDefinition.create(mesh,128,128);
	}

	private static PartDefinition part(PartDefinition parent,String name,CubeListBuilder cubes,float x,float y,float z){
		return parent.addOrReplaceChild(name,cubes,PartPose.offset(x,y,z));
	}

	@Override public void setupAnim(GateGuardian g,float phase,float speed,float age,float yaw,float pitch){
		root.getAllParts().forEach(ModelPart::resetPose);
		float breath=Mth.sin(age*.091F);
		float walk=Mth.cos(phase*.61F)*speed;
		rig.y += Mth.abs(walk)*.9F;
		chest.xRot=.10F + .035F*breath;
		head.yRot=Mth.clamp(yaw,-37,37)*Mth.DEG_TO_RAD;
		head.xRot=Mth.clamp(pitch,-25,25)*Mth.DEG_TO_RAD-.1F;
		jaw.xRot=.055F+ .045F*breath;
		tail.xRot=-.15F;
		tail.yRot=Mth.sin(age*.10F)*.33F + walk*.2F;
		for(int i=0;i<2;i++){
			float swing=i==0?walk:-walk;
			arms[i].xRot=-.11F-swing*.4F;
			arms[i].zRot=i==0?-.13F:.16F;
			forearms[i].xRot=i==1?-.59F:-.17F;
			thighs[i].xRot=swing*.72F-.10F;
			shins[i].xRot=Math.max(0,-swing*.8F)+.12F;
		}
		hammer.xRot=-.35F;
		if(g.isDeadOrDying()){
			float q=smooth((g.deathTime + age-g.tickCount)/12);
			rig.y=2+6.3F*q;
			chest.xRot=.33F*q;
			head.xRot=.63F*q;
			thighs[0].xRot=-1.39F*q; shins[0].xRot=1.48F*q;
			thighs[1].xRot=.46F*q; shins[1].xRot=-1.66F*q;
			arms[0].xRot=-.56F*q; arms[1].xRot=.63F*q;
			tail.xRot=-.34F*q;
			return;
		}
		int attack=g.attackKind();
		if(attack==0) return;
		float frame=g.attackFrame()+age-g.tickCount, hit=GateGuardian.impact(attack);
		float ready=smooth(frame/(hit-5)), blow=smooth((frame-(hit-5))/5);
		float recover=smooth((frame-hit)/(attack==2?18:12));
		float strength=1-recover;
		chest.yRot=(attack==1 ? .68F*ready-1.47F*blow : .11F*ready)*strength;
		chest.xRot=(.10F-.23F*ready+(attack==2?.90F:.45F)*blow)*strength;
		jaw.xRot=.44F*ready*strength;
		arms[1].xRot=(attack==2 ? -.28F-2.63F*ready+2.61F*blow : -.42F-1.4F*ready+1.94F*blow)*strength;
		arms[1].yRot=(attack==2 ? .05F : 1.17F*ready-2.26F*blow)*strength;
		forearms[1].xRot=-.57F - (.86F*ready-1.29F*blow)*strength;
		hammer.xRot=(attack==2 ? .67F:.27F)*ready*strength - .42F*blow*strength;
		arms[0].xRot=-.45F*ready*strength-.42F*blow*strength;
		thighs[0].xRot=-.47F*blow*strength;
		shins[0].xRot=.32F*blow*strength;
		tail.yRot=-chest.yRot*.68F;
	}
	private static float smooth(float t){
		t=Mth.clamp(t,0,1);
		return t*t*(3-2*t);
	}
}

