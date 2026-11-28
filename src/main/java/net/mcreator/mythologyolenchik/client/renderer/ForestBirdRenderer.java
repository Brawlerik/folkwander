package net.mcreator.mythologyolenchik.client.renderer;

import net.mcreator.mythologyolenchik.forest.ForestBird;
import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class ForestBirdRenderer extends MobRenderer<ForestBird, HierarchicalModel<ForestBird>> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ForestContent.id("woodland_bird"), "main");
    private static final ResourceLocation CROW = ForestContent.id("textures/entities/woodland_crow.png");
    // Пані Сова — та сама нова модель, що й у диких сов (сіра неясить)
    private static final ResourceLocation OWL = ForestContent.id("textures/entities/owl_tawny.png");
    private final HierarchicalModel<ForestBird> crow, owl;

    ForestBirdRenderer(EntityRendererProvider.Context context) {
        super(context, new BirdModel(context.bakeLayer(LAYER)), .23F);
        crow = model;
        owl = new OwlModel(context.bakeLayer(WildOwlRenderer.OWL));
    }

    @Override
    public void render(ForestBird bird, float yaw, float pt, com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        model = bird.owl() ? owl : crow;
        shadowRadius = bird.owl() ? .3F : .23F;
        super.render(bird, yaw, pt, pose, buffers, light);
    }

    @Override
    protected void scale(ForestBird bird, com.mojang.blaze3d.vertex.PoseStack pose, float pt) {
        if (bird.owl())
            pose.scale(.72F, .72F, .72F);
    }

    /** Пані Сова на новій моделі: сидить, повертає голову до 135°, кліпає, ночує, чистить пір'я, літає. */
    static final class OwlModel extends HierarchicalModel<ForestBird> {
        private final ModelPart root, body, head, lidL, lidR, wingL, wingR, tipL, tipR, tail, legL, legR;

        OwlModel(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            head = body.getChild("head");
            lidL = head.getChild("lid_l");
            lidR = head.getChild("lid_r");
            head.getChild("tufts").visible = false;
            wingL = body.getChild("wing_l");
            tipL = wingL.getChild("tip_l");
            wingR = body.getChild("wing_r");
            tipR = wingR.getChild("tip_r");
            tail = body.getChild("tail");
            legL = root.getChild("leg_l");
            legR = root.getChild("leg_r");
            root.getChild("prey").visible = false;
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(ForestBird bird, float swing, float step, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            float air = bird.flying() ? 1 : 0, sleep = bird.roosting() ? 1 : 0, preen = bird.preening() ? 1 : 0;
            head.yRot = Mth.clamp(yaw, -135, 135) * Mth.DEG_TO_RAD * (1 - air);
            head.xRot = pitch * Mth.DEG_TO_RAD * .6F * (1 - air);
            boolean blink = ((int) age + bird.getId() * 7) % 110 < 3;
            lidL.visible = lidR.visible = sleep > 0 || blink;
            head.y += .9F * sleep;
            head.xRot += .2F * sleep;
            body.xScale = body.zScale = 1 + .06F * sleep;
            float side = ((int) (age / 80) + bird.getId()) % 2 == 0 ? 1 : -1;
            head.yRot += 1.3F * side * preen;
            head.xRot += (.7F + Mth.sin(age * 1.7F) * .15F) * preen;
            if (air > 0) {
                float f = Mth.sin(age * .45F) * .55F * ((int) (age / 40) % 3 == 0 ? 1 : .3F);
                wingL.xRot -= Mth.HALF_PI;
                wingR.xRot -= Mth.HALF_PI;
                wingL.yRot += -Mth.HALF_PI + f;
                wingR.yRot += Mth.HALF_PI - f;
                tipL.xRot -= .35F;
                tipR.xRot -= .35F;
                body.xRot += 1.1F;
                head.xRot -= 1.0F;
                legL.xRot += 1.3F;
                legR.xRot += 1.3F;
                tail.xRot -= .45F;
            }
            body.yScale = 1 + Mth.sin(age * .08F) * .012F;
        }
    }

    @Override public ResourceLocation getTextureLocation(ForestBird bird) { return bird.owl() ? OWL : CROW; }


    static LayerDefinition layer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-2.5F, -3, -3, 5, 6, 7),
                PartPose.offset(0, 20, 0));
        var head = body.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0, -3, -2));
        head.addOrReplaceChild("crow", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -4, -2, 4, 4, 4)
                        .texOffs(20, 0).addBox(-.75F, -2.8F, -5, 1.5F, 1.5F, 3), PartPose.ZERO);
        head.addOrReplaceChild("owl", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -5, -2.5F, 6, 5, 5)
                        .texOffs(24, 0).addBox(-2.7F, -6, 0, 1, 2, 1).addBox(1.7F, -6, 0, 1, 2, 1)
                        .texOffs(20, 4).addBox(-.6F, -2.8F, -3.6F, 1.2F, 1.5F, 2), PartPose.ZERO);
        body.addOrReplaceChild("right", CubeListBuilder.create().texOffs(28, 14).addBox(-6, 0, -2.1F, 6, 1.8F, 6),
                PartPose.offset(-2.2F, -.6F, -.8F));
        body.addOrReplaceChild("left", CubeListBuilder.create().texOffs(28, 14).mirror().addBox(0, 0, -2.1F, 6, 1.8F, 6),
                PartPose.offset(2.2F, -.6F, -.8F));
        body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 32).addBox(-1.6F, 0, 0, 3.2F, 1, 4),
                PartPose.offset(0, .6F, 3));
        body.addOrReplaceChild("grip", CubeListBuilder.create().texOffs(14, 33).addBox(-1.9F, 1, -2, 1, 1, 3)
                        .addBox(.9F, 1, -2, 1, 1, 3), PartPose.offset(0, 2, 0));
        return LayerDefinition.create(mesh, 64, 48);
    }

    static final class BirdModel extends HierarchicalModel<ForestBird> {
        private final ModelPart root, head, left, right, body, feet;

        BirdModel(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            head = body.getChild("head");
            left = body.getChild("left");
            right = body.getChild("right");
            feet = body.getChild("grip");
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(ForestBird bird, float swing, float step, float age, float yaw, float pitch) {
            head.getChild("owl").visible = false;
            head.getChild("crow").visible = true;
            feet.visible = !bird.flying();
            head.yRot = Mth.clamp(yaw, -80, 80) * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD * .65F;
            if (bird.roosting()) {
                head.yRot = .8F;
                head.xRot = .48F;
            } else if (bird.preening()) {
                head.yRot = .9F + Mth.sin(age * .14F) * .27F;
                head.xRot = .55F + Mth.sin(age * .25F) * .15F;
            }
            body.xRot = bird.flying() ? -.2F : .07F;
            float flap = bird.flying() ? Mth.cos(age * 1.05F) * .68F : 1.37F;
            left.zRot = flap;
            right.zRot = -flap;
            left.yRot = bird.flying() ? -.22F : -.69F;
            right.yRot = -left.yRot;
        }
    }
}
