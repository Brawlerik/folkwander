package net.mcreator.mythologyolenchik.client.renderer;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.mcreator.mythologyolenchik.forest.ForestRoots;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Живе коріння малюється з коротких звужених відтинків уздовж кривої. Хватка (GRIP) — п'ять-шість пагонів,
 * що виринають із землі навколо ніг, спіраллю обвиваються вгору до колін і безперервно звиваються; наприкінці
 * втягуються в землю. Батіг (LASH) — товстий корінь, що гойдається, тягнеться до гравця і хльоскає.
 */
public class RootsRenderer extends EntityRenderer<ForestRoots> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ForestContent.id("living_roots"), "main");
    private static final ResourceLocation TEX = ForestContent.id("textures/entities/living_roots.png");
    private final ModelPart thin, thick, twig;

    public RootsRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        ModelPart root = ctx.bakeLayer(LAYER);
        thin = root.getChild("thin");
        thick = root.getChild("thick");
        twig = root.getChild("twig");
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        var r = mesh.getRoot();
        // відтинок довжиною 4 px (0.25 блока) уздовж осі Y; товщину й довжину масштабує рендер
        r.addOrReplaceChild("thin", CubeListBuilder.create().texOffs(0, 0).addBox(-1, 0, -1, 2, 4, 2), PartPose.ZERO);
        r.addOrReplaceChild("thick", CubeListBuilder.create().texOffs(0, 6).addBox(-1.5F, 0, -1.5F, 3, 4, 3), PartPose.ZERO);
        r.addOrReplaceChild("twig", CubeListBuilder.create().texOffs(12, 0).addBox(-.5F, 0, -.5F, 1, 3, 1), PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16);
    }

    @Override
    public void render(ForestRoots e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(TEX));
        float age = e.tickCount + pt;
        float life = e.life() - pt;
        float grow = Mth.clamp(age / 12F, 0, 1);
        float shrink = Mth.clamp(life / 10F, 0, 1);
        float k = ease(Math.min(grow, shrink));
        if (k <= 0.01F) return;
        pose.pushPose();
        if (e.mode() == ForestRoots.GRIP) {
            Entity t = e.target();
            if (t != null) {
                // тримаємося саме ніг, без запізнення сервера
                Vec3 at = t.getPosition(pt).subtract(e.getPosition(pt));
                pose.translate(at.x, at.y, at.z);
            }
            grip(e, pose, vc, light, age, k);
        } else {
            lash(e, pose, vc, light, age, pt, k);
        }
        pose.popPose();
        super.render(e, yaw, pt, pose, buf, light);
    }

    private void grip(ForestRoots e, PoseStack pose, VertexConsumer vc, int light, float age, float k) {
        int seed = e.seed();
        int tendrils = 5 + Math.floorMod(seed, 2);
        int n = 9;
        for (int i = 0; i < tendrils; i++) {
            float base = i * Mth.TWO_PI / tendrils + (Math.floorMod(seed >> 2, 7) * .3F);
            float dir = (i & 1) == 0 ? 1 : -1;
            float reach = (.85F + .25F * Mth.sin(seed + i * 1.7F)) * k;
            Vector3f prev = null;
            for (int j = 0; j <= n; j++) {
                float u = j / (float) n;
                if (u > reach) break;
                float wr = Mth.sin(age * .23F + i * 1.3F + u * 4) * .12F;
                float a = base + dir * (u * 2.9F) + wr;
                float rad = (.55F - .3F * u) * (1 + .08F * Mth.sin(age * .4F + i));
                float y = u * 1.05F - (1 - k) * .4F;
                Vector3f p = new Vector3f(Mth.cos(a) * rad, y, Mth.sin(a) * rad);
                if (prev != null) segment(pose, vc, light, prev, p, j < 3 ? thick : thin, Mth.lerp(u, 1.1F, .45F));
                if (prev != null && j % 3 == 2) {
                    // волосинки-корінці, що стирчать убік і тремтять
                    Vector3f tip = new Vector3f(p).add(Mth.cos(a + 1.3F) * .16F, .05F + Mth.sin(age * .5F + j) * .04F, Mth.sin(a + 1.3F) * .16F);
                    segment(pose, vc, light, p, tip, twig, .8F);
                }
                prev = p;
            }
        }
    }

    private void lash(ForestRoots e, PoseStack pose, VertexConsumer vc, int light, float age, float pt, float k) {
        int seed = e.seed();
        float yawTo = 0, lean = .25F;
        Entity t = e.target();
        if (t != null) {
            Vec3 d = t.getPosition(pt).subtract(e.getPosition(pt));
            yawTo = (float) Math.atan2(d.z, d.x);
            lean = Mth.clamp((float) d.horizontalDistance() / 6F, .15F, .7F);
        } else yawTo = Math.floorMod(seed, 360) * Mth.DEG_TO_RAD;
        float since = age - e.strikeAt();
        float strike = since >= 0 && since < 14 ? Mth.sin(since / 14F * Mth.PI) : 0;
        float wind = since >= -10 && since < 0 ? (since + 10) / 10F : 0;
        int n = 13;
        float height = 2.6F * k;
        Vector3f prev = null;
        for (int j = 0; j <= n; j++) {
            float u = j / (float) n;
            float sway = Mth.sin(age * .11F + u * 3.2F + seed) * .35F * u;
            float bend = (lean + strike * 1.4F - wind * .5F) * u * u;
            float up = u * height * (1 - strike * .45F * u);
            float fx = Mth.cos(yawTo) * bend * 2.2F + Mth.cos(yawTo + Mth.HALF_PI) * sway;
            float fz = Mth.sin(yawTo) * bend * 2.2F + Mth.sin(yawTo + Mth.HALF_PI) * sway;
            Vector3f p = new Vector3f(fx, up, fz);
            if (prev != null) {
                segment(pose, vc, light, prev, p, j < 9 ? thick : thin, Mth.lerp(u, 2.1F, .6F));
                if (j % 2 == 0 && j < n) {
                    float side = (j & 2) == 0 ? 1 : -1;
                    Vector3f tip = new Vector3f(p).add(Mth.cos(yawTo + side * 1.8F) * .28F, -.06F + Mth.sin(age * .3F + j) * .06F,
                            Mth.sin(yawTo + side * 1.8F) * .28F);
                    segment(pose, vc, light, p, tip, twig, 1.1F);
                }
            }
            prev = p;
        }
        // корені біля основи, наче земля розірвалась
        for (int i = 0; i < 4; i++) {
            float a = i * Mth.HALF_PI + seed;
            Vector3f a0 = new Vector3f(0, .02F, 0);
            Vector3f a1 = new Vector3f(Mth.cos(a) * .7F * k, .12F, Mth.sin(a) * .7F * k);
            Vector3f a2 = new Vector3f(Mth.cos(a + .3F) * 1.1F * k, -.05F, Mth.sin(a + .3F) * 1.1F * k);
            segment(pose, vc, light, a0, a1, thick, 1.3F);
            segment(pose, vc, light, a1, a2, thin, .9F);
        }
    }

    /** Відтинок від a до b: повертаємо вісь Y кубика вздовж відрізка й розтягуємо на його довжину. */
    private static void segment(PoseStack pose, VertexConsumer vc, int light, Vector3f a, Vector3f b, ModelPart part, float girth) {
        Vector3f d = new Vector3f(b).sub(a);
        float len = d.length();
        if (len < 1e-3F) return;
        pose.pushPose();
        pose.translate(a.x, a.y, a.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, d.x / len, d.y / len, d.z / len));
        pose.scale(girth, len / .25F * 1.08F, girth);
        part.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private static float ease(float x) {
        return x * x * (3 - 2 * x);
    }

    @Override
    public ResourceLocation getTextureLocation(ForestRoots e) {
        return TEX;
    }
}
