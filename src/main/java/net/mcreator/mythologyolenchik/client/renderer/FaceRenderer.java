package net.mcreator.mythologyolenchik.client.renderer;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.mcreator.mythologyolenchik.forest.ForestFace;
import net.mcreator.mythologyolenchik.forest.ForestTrees;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Обличчя дерева малюється з кори того самого стовбура: беремо спрайт блоку, на якому воно проступило, і
 * накладаємо його площинно на кожен виступ рельєфу — тож брови, ніс, вилиці, губи й зморшки «виростають» із кори,
 * а не приклеєні латкою. Западини (очниці, рот, рана) — та сама кора, але глибоко затінена. Зіниці світяться
 * окремим шаром і стежать за гостем; повіки кліпають; губи ворушаться, коли дерево говорить.
 */
public class FaceRenderer extends EntityRenderer<ForestFace> {
    private static final ResourceLocation GLOW = ForestContent.id("textures/entities/tree_face_glow.png");
    private static final Map<Block, Block> STRIPPED = new HashMap<>();

    // поточний кадр
    private PoseStack ps;
    private VertexConsumer vc;
    private final java.util.List<Glint> glints = new java.util.ArrayList<>();

    private record Glint(Matrix4f m, Matrix3f n, float x, float y, float z, float h, float r, float g, float b) {
        void emit(VertexConsumer glow) {
            glow.vertex(m, x - h, y - h, z).color(r, g, b, 1).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, 0, 0, 1).endVertex();
            glow.vertex(m, x + h, y - h, z).color(r, g, b, 1).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, 0, 0, 1).endVertex();
            glow.vertex(m, x + h, y + h, z).color(r, g, b, 1).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, 0, 0, 1).endVertex();
            glow.vertex(m, x - h, y + h, z).color(r, g, b, 1).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, 0, 0, 1).endVertex();
        }
    }
    private int light;
    private TextureAtlasSprite bark, inner, moss, clay, iron;
    private float rz;

    public FaceRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0;
    }

    @Override
    public ResourceLocation getTextureLocation(ForestFace e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    protected int getBlockLightLevel(ForestFace e, BlockPos pos) {
        return e.level().getBrightness(LightLayer.BLOCK, e.anchor().relative(e.side()));
    }

    @Override
    protected int getSkyLightLevel(ForestFace e, BlockPos pos) {
        return e.level().getBrightness(LightLayer.SKY, e.anchor().relative(e.side()));
    }

    private static TextureAtlasSprite sprite(BlockState s) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(s);
    }

    private static Block stripped(Block log) {
        return STRIPPED.computeIfAbsent(log, b -> {
            ResourceLocation key = ForgeRegistries.BLOCKS.getKey(b);
            if (key != null) {
                String path = key.getPath().replace("_wood", "_log");
                Block s = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(key.getNamespace(), "stripped_" + path));
                if (s != null && s != Blocks.AIR) return s;
            }
            return Blocks.STRIPPED_OAK_LOG;
        });
    }

    @Override
    public void render(ForestFace e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int packedLight) {
        BlockState trunk = e.level().getBlockState(e.anchor());
        if (trunk.isAir()) return;
        bark = sprite(trunk);
        inner = sprite(stripped(trunk.getBlock()).defaultBlockState());
        moss = sprite(Blocks.MOSS_BLOCK.defaultBlockState());
        clay = sprite(Blocks.CLAY.defaultBlockState());
        iron = sprite(Blocks.IRON_BLOCK.defaultBlockState());
        ps = pose;
        vc = buf.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        glints.clear();
        light = packedLight;

        float age = e.tickCount + pt;
        float emerge = Mth.lerp(pt, e.emergeO, e.emerge);
        float open = Mth.lerp(pt, e.openO, e.open);
        float lx = Mth.lerp(pt, e.lookXO, e.lookX), ly = Mth.lerp(pt, e.lookYO, e.lookY);
        float anger = Mth.lerp(pt, e.angerO, e.anger);
        float lid = e.lid(pt);
        int seed = e.variant();

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-e.side().toYRot()));
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        ForestTrees.Kind kind = e.kind();
        if (kind == ForestTrees.Kind.MANY) {
            float[][] spots = {{0, 22, .62F}, {-4, 2, .56F}, {4.3F, 11.5F, .52F}};
            for (int i = 0; i < 3; i++) {
                boolean real = i == e.extra();
                pose.pushPose();
                pose.translate(spots[i][0], spots[i][1], 0);
                pose.scale(spots[i][2], spots[i][2], 1);
                pose.translate(0, -12, 0);
                ForestTrees.Kind look = i == 0 ? ForestTrees.Kind.OBSERVER : i == 1 ? ForestTrees.Kind.WHISPER : ForestTrees.Kind.SCREAM;
                float o = real ? 0 : i == 2 ? .35F + .3F * Math.abs(Mth.sin(age * .4F)) * Math.min(1, e.talk() / 10F + .3F) : open;
                face(e, look, real ? Math.min(emerge, .45F) : emerge, o, lx, ly, anger, real ? 1 : lid, age + i * 37, seed + i * 977, true);
                pose.popPose();
            }
        } else if (kind == ForestTrees.Kind.MAW) {
            pose.scale(1.7F, 1.7F, 1.25F);
            maw(e, emerge, open, lx, ly, anger, lid, age, seed);
        } else {
            face(e, kind, emerge, open, lx, ly, anger, lid, age, seed, false);
        }
        pose.popPose();
        if (!glints.isEmpty()) {
            VertexConsumer g = buf.getBuffer(RenderType.eyes(GLOW));
            for (Glint q : glints) q.emit(g);
            glints.clear();
        }
        super.render(e, yaw, pt, pose, buf, packedLight);
    }

    // ================================================================ звичайне обличчя

    private void face(ForestFace e, ForestTrees.Kind kind, float emerge, float open, float lx, float ly, float anger, float lid,
            float age, int seed, boolean small) {
        rz = .2F + .8F * emerge;
        float dark = Mth.lerp(emerge, .62F, .1F);
        float eyeY = 15, eyeW = 3.6F, eyeH = 3.2F, gap = 1.8F, brow = .1F, browH = 1.3F, noseLen = 4.2F, mouthY = 6.4F,
                mouthW = 6F, openMax = 3.2F;
        float gr = .85F, gg = .95F, gb = .55F;
        int why = kind == ForestTrees.Kind.WEEP ? ForestTrees.weepWhy(e) : 0;
        switch (kind) {
            case SCREAM -> {
                eyeH = 3.9F; eyeW = 3.3F; brow = .42F; mouthW = 4.6F; openMax = 6.2F; mouthY = 7.2F;
                gr = 1; gg = .66F; gb = .3F;
            }
            case WHISPER -> {
                eyeW = 3.8F; eyeH = 2.6F; brow = .05F; mouthW = 3F; openMax = 2.4F; noseLen = 5;
                gr = .6F; gg = .95F; gb = .75F;
            }
            case WEEP -> {
                brow = .38F; eyeH = 3F; mouthW = 5.2F; mouthY = 5.8F;
                gr = .55F; gg = .78F; gb = 1;
                if (!e.has(ForestFace.F_QUIET)) switch (why) {
                    case 1 -> { // сестра: погляд убік, туди, де був пень; плечі здригаються від ридань
                        lx = Mth.lerp(.85F, lx, -.95F);
                        ly = Mth.lerp(.6F, ly, -.25F);
                        float sob = Math.max(0, Mth.sin(age * .55F)) * Math.max(0, Mth.sin(age * .07F));
                        ps.translate(0, sob * .45F, 0);
                        open = Math.max(open, .25F + sob * .45F);
                        brow = .5F;
                    }
                    case 2 -> { // пісня: очі майже заплющені, ледь гойдається, ніби в такт
                        lid = Math.max(lid, .78F + .08F * Mth.sin(age * .05F));
                        ps.mulPose(Axis.ZP.rotation(Mth.sin(age * .04F) * .035F));
                        open = Math.max(open, .12F + .1F * Math.max(0, Mth.sin(age * .09F)));
                        brow = .3F;
                    }
                    case 3 -> { // спрага: ловить повітря ротом, повіки важкі, брови обвисли
                        float gasp = .5F + .5F * Mth.sin(age * .11F);
                        open = Math.max(open, .4F + .45F * gasp * gasp);
                        lid = Math.max(lid, .45F);
                        brow = .62F; mouthW = 4.4F;
                        gr = .8F; gg = .7F; gb = .45F;
                    }
                    default -> { }
                }
            }
            case GUARD -> {
                eyeW = 3.2F; eyeH = 2.4F; gap = 2.2F; brow = -.3F; browH = 2.2F; mouthW = 7.4F; noseLen = 3.6F; openMax = 3.4F;
                gr = .95F + .05F * anger; gg = .72F - .3F * anger; gb = .35F - .15F * anger;
            }
            default -> { }
        }
        if (kind == ForestTrees.Kind.GUARD) brow -= .25F * anger;
        else brow -= .3F * anger;
        if (!small) {
            // вузли й наплив кори довкола обличчя — обличчя «вросле» в стовбур
            knot(-6.6F + (seed & 3) * .3F, 21 + (seed >> 2 & 3), 2.4F, 2F, 1.1F);
            knot(5.9F, 4 + (seed >> 4 & 3), 2.2F, 2.6F, .9F);
            if ((seed & 32) != 0) knot(-5.8F, 2.5F, 1.8F, 1.6F, .8F);
        }
        // чоло: зморшки, злегка вигнуті
        int wrinkles = kind == ForestTrees.Kind.OBSERVER ? 2 : 3;
        for (int i = 0; i < wrinkles; i++) {
            float y = eyeY + eyeH / 2 + 3.4F + i * 1.5F + (kind == ForestTrees.Kind.SCREAM ? .6F : 0);
            float w = 4.6F - i * .7F;
            box(bark, -w, y, 0, -w / 3, y + .55F, .55F * rz, .96F);
            box(bark, -w / 3, y + .35F, 0, w / 3, y + .9F, .6F * rz, .98F);
            box(bark, w / 3, y, 0, w, y + .55F, .55F * rz, .96F);
        }
        for (int s = -1; s <= 1; s += 2) {
            float ex = s * (gap / 2 + eyeW / 2), ey = eyeY;
            // очниця — глибока тінь
            box(bark, ex - eyeW / 2, ey - eyeH / 2, 0, ex + eyeW / 2, ey + eyeH / 2, .12F, dark);
            // верхня повіка опускається на око
            float lidBottom = ey + eyeH / 2 - lid * eyeH;
            box(bark, ex - eyeW / 2 - .35F, lidBottom, 0, ex + eyeW / 2 + .35F, ey + eyeH / 2 + .7F, 1.15F * rz, .97F);
            // нижня повіка й мішки
            box(bark, ex - eyeW / 2, ey - eyeH / 2 - 1F, 0, ex + eyeW / 2, ey - eyeH / 2 + .2F, .95F * rz, .93F);
            if (kind != ForestTrees.Kind.OBSERVER)
                box(bark, ex - eyeW / 2 + .4F, ey - eyeH / 2 - 1.9F, 0, ex + eyeW / 2 - .2F, ey - eyeH / 2 - 1F, .6F * rz, .9F);
            // брова — повернута довкола внутрішнього краю
            ps.pushPose();
            ps.translate(ex - s * (eyeW / 2), ey + eyeH / 2 + 1.25F, 0);
            ps.mulPose(Axis.ZP.rotation(s * brow));
            if (s > 0) box(bark, -.5F, -.6F, 0, eyeW + 1.7F, browH, 2.2F * rz, 1F);
            else box(bark, -eyeW - 1.7F, -.6F, 0, .5F, browH, 2.2F * rz, 1F);
            ps.popPose();
            // вилиця
            box(bark, ex - 1.9F, ey - eyeH / 2 - 4.3F, 0, ex + 1.9F, ey - eyeH / 2 - 1.6F, 1.45F * rz, .98F);
            // «гусячі лапки» в старих дерев
            if (kind == ForestTrees.Kind.WHISPER || kind == ForestTrees.Kind.WEEP || kind == ForestTrees.Kind.GUARD) {
                ps.pushPose();
                ps.translate(ex + s * (eyeW / 2 + .6F), ey - .3F, 0);
                ps.mulPose(Axis.ZP.rotation(s * -.5F));
                box(bark, -.25F, -1.5F, 0, .25F, 0, .5F * rz, .95F);
                ps.popPose();
            }
            // зіниця — світиться і стежить
            float g = (1 - lid) * Mth.clamp(emerge * 1.3F - .2F, 0, 1);
            if (g > .02F) {
                float px = ex + lx * eyeW * .26F, py = ey - eyeH * .08F + ly * eyeH * .2F - lid * eyeH * .25F;
                float sz = (kind == ForestTrees.Kind.OBSERVER ? 1.6F : 1.25F) * (.6F + .4F * (1 - lid));
                glint(px, py, .2F, sz, gr * g, gg * g, gb * g);
            }
            // сльози
            if (kind == ForestTrees.Kind.WEEP && why != 3 && !e.has(ForestFace.F_QUIET) && emerge > .6F)
                for (int i = 0; i < 2; i++) {
                    float t = (age * (why == 2 ? .025F : why == 1 ? .07F : .045F) + i * .5F + (s > 0 ? .25F : 0)) % 1F;
                    glint(ex + (i == 0 ? -.6F : .7F), ey - eyeH / 2 - .5F - t * 9, .5F + (1 - t) * .9F, .8F, 1F * (1 - t * .5F), .62F * (1 - t * .5F), .14F);
                }
        }
        // ніс: перенісся, горбинка і кінчик
        box(bark, -1.15F, eyeY - noseLen - .4F, 0, 1.15F, eyeY + 1.2F, 1.9F * rz, 1F);
        box(bark, -1.4F, eyeY - noseLen * .45F, 0, 1.4F, eyeY - noseLen * .45F + 1.1F, 2.3F * rz, 1F);
        box(bark, -1.95F, eyeY - noseLen - 2.3F, 0, 1.95F, eyeY - noseLen + .1F, 3.1F * rz, 1.02F);
        box(bark, -1.5F, eyeY - noseLen - 2.4F, 0, -.45F, eyeY - noseLen - 1.7F, 3.15F * rz, dark * 1.4F);
        box(bark, .45F, eyeY - noseLen - 2.4F, 0, 1.5F, eyeY - noseLen - 1.7F, 3.15F * rz, dark * 1.4F);
        // рот
        float o = open * openMax;
        float hw = mouthW / 2;
        box(bark, -hw, mouthY - o - .6F, 0, hw, mouthY + .45F, .12F, dark * .8F);
        box(bark, -hw - .7F, mouthY + .45F, 0, hw + .7F, mouthY + 1.7F, 1.65F * rz, .95F);
        box(bark, -hw - .9F, mouthY + .9F, 0, -hw, mouthY - 1.2F - o * .5F, 1.2F * rz, .93F);
        box(bark, hw, mouthY + .9F, 0, hw + .9F, mouthY - 1.2F - o * .5F, 1.2F * rz, .93F);
        box(bark, -hw - .3F, mouthY - o - 1.9F, 0, hw + .3F, mouthY - o - .6F, 1.85F * rz, .97F);
        box(bark, -hw + .6F, mouthY - o - 4.8F, 0, hw - .6F, mouthY - o - 1.9F, 1.3F * rz, 1F);
        if (o > 2.5F) {
            // язик-корінь у роті крикуна
            box(inner, -1.2F, mouthY - o + .2F, .05F, 1.2F, mouthY - o + 1.2F, .5F, .55F);
        }
        switch (kind) {
            case SCREAM -> wedge(e);
            case WEEP -> { if (why == 0) wound(e); }
            case GUARD -> {
                // кореневі вуса і важка щелепа
                for (int s = -1; s <= 1; s += 2) {
                    ps.pushPose();
                    ps.translate(s * 1.6F, mouthY + 1.9F, 0);
                    ps.mulPose(Axis.ZP.rotation(s * (1.05F + .1F * Mth.sin(age * .05F))));
                    box(bark, -.45F, -5.2F, 0, .45F, 0, 1.5F * rz, .92F);
                    ps.popPose();
                }
                box(bark, -hw - 1.6F, mouthY - o - 5.6F, 0, hw + 1.6F, mouthY - o - 3.8F, 1.6F * rz, .95F);
                beard(age, mouthY - o - 5.4F, 5, 6.5F, seed);
            }
            case WHISPER -> beard(age, mouthY - o - 4.6F, 6, 9F, seed);
            default -> {
                if ((seed & 64) != 0 && !small) beard(age, mouthY - o - 4.6F, 3, 4.5F, seed);
            }
        }
    }

    private void wedge(ForestFace e) {
        ps.pushPose();
        ps.translate(3.4F, 21.6F, 0);
        ps.mulPose(Axis.ZP.rotation(-.55F));
        box(bark, -.35F, -3.6F, 0, .35F, 3.2F, .1F, .08F);
        if (!e.has(ForestFace.F_WEDGE_OUT)) {
            box(iron, -1.1F, -.6F, 0, 1.1F, 1.8F, 3.4F * rz + .6F, .82F);
            box(iron, -1.4F, 1.8F, 0, 1.4F, 2.6F, 4F * rz + .6F, .7F);
            glint(0, -3.4F, .3F, .9F, .55F, .12F, .05F);
        } else box(inner, -.9F, -1, 0, .9F, 1.6F, .3F, .75F);
        ps.popPose();
    }

    private void wound(ForestFace e) {
        ps.pushPose();
        ps.translate(-4.4F, 7.4F, 0);
        ps.mulPose(Axis.ZP.rotation(.62F));
        box(bark, -.55F, -3.4F, 0, .55F, 3.4F, .1F, .08F);
        box(inner, -1.3F, -3.2F, 0, -.55F, 3.2F, .9F * rz, .85F);
        box(inner, .55F, -3.2F, 0, 1.3F, 3.2F, .9F * rz, .8F);
        if (e.has(ForestFace.F_CLAY)) box(clay, -1.6F, -3.6F, 0, 1.6F, 3.6F, 1.1F * rz + .2F, .95F);
        if (e.has(ForestFace.F_MOSS)) {
            box(moss, -2F, -1.6F, 0, 2F, 1.2F, 1.5F * rz + .25F, 1F);
            box(moss, -1.7F, -3.3F, 0, 1.4F, -2.3F, 1.4F * rz + .25F, .95F);
        }
        ps.popPose();
    }

    private void beard(float age, float top, int strands, float length, int seed) {
        for (int i = 0; i < strands; i++) {
            float x = (i - (strands - 1) / 2F) * 1.3F;
            float len = length * (.6F + .4F * ((seed >> i & 3) / 3F));
            ps.pushPose();
            ps.translate(x, top, .6F * rz);
            ps.mulPose(Axis.XP.rotation(.12F + Mth.sin(age * .06F + i * .9F) * .08F));
            ps.mulPose(Axis.ZP.rotation(Mth.sin(age * .045F + i) * .05F));
            box(moss, -.45F, -len, 0, .45F, 0, .6F, .95F);
            ps.popPose();
        }
    }

    private void knot(float x, float y, float w, float h, float depth) {
        box(bark, x - w / 2, y - h / 2, 0, x + w / 2, y + h / 2, depth * rz, .97F);
        box(bark, x - w / 4, y - h / 4, 0, x + w / 4, y + h / 4, depth * rz + .3F, .82F);
    }

    // ================================================================ паща пожирача

    private void maw(ForestFace e, float emerge, float open, float lx, float ly, float anger, float lid, float age, int seed) {
        rz = .25F + .75F * emerge;
        float dark = Mth.lerp(emerge, .45F, .04F);
        boolean dead = e.has(ForestFace.F_QUIET);
        float o = open * 6.2F;
        float top = 8.4F;
        // величезна западина рота
        box(bark, -6.2F, 1.2F, 0, 6.2F, top + .2F, .1F, dark * .6F);
        box(bark, -5.2F, 1.2F + o * .2F, 0, 5.2F, top - 1, .08F, dark * .3F);
        // верхня губа — важкий наплив
        box(bark, -7.2F, top, 0, 7.2F, top + 2.1F, 2.6F * rz, .93F);
        box(bark, -5.4F, top + 2.1F, 0, 5.4F, top + 3.2F, 1.6F * rz, .9F);
        // нижня щелепа опускається
        float jaw = 1.2F - o * .25F;
        box(bark, -7F, jaw - 1.9F, 0, 7F, jaw + .3F, 2.8F * rz, .95F);
        // зуби з білястої деревини
        for (int i = 0; i < 6; i++) {
            float x = -5 + i * 2F, len = 1.6F + ((seed >> i & 1) == 0 ? 1.1F : .3F) + (i == 1 || i == 4 ? 1F : 0);
            box(inner, x - .55F, top - len, .4F, x + .55F, top, 1.5F * rz, dead ? .6F : .95F);
        }
        for (int i = 0; i < 5; i++) {
            float x = -4 + i * 2F, len = 1.2F + ((seed >> (i + 6) & 1) == 0 ? .9F : .2F);
            box(inner, x - .5F, jaw + .3F, .4F, x + .5F, jaw + .3F + len, 1.4F * rz, dead ? .55F : .92F);
        }
        // язик із коріння
        if (!dead) {
            float sw = Mth.sin(age * .12F) * .3F;
            ps.pushPose();
            ps.translate(0, jaw + .4F, .3F);
            ps.mulPose(Axis.XP.rotation(-1.2F - open * .3F));
            ps.mulPose(Axis.ZP.rotation(sw));
            box(bark, -1.1F, 0, -.6F, 1.1F, 3.5F + open * 2.5F, .6F, .7F);
            ps.popPose();
        }
        // крихітні глибокі очі високо над пащею
        for (int s = -1; s <= 1; s += 2) {
            float ex = s * 3.2F, ey = top + 6.2F;
            box(bark, ex - 1.3F, ey - 1, 0, ex + 1.3F, ey + 1, .1F, dark);
            box(bark, ex - 1.6F, ey + 1 - lid * 2, 0, ex + 1.6F, ey + 1.6F, 1.3F * rz, .95F);
            ps.pushPose();
            ps.translate(ex - s * 1.3F, ey + 1.9F, 0);
            ps.mulPose(Axis.ZP.rotation(s * (-.35F - .25F * anger)));
            if (s > 0) box(bark, -.4F, -.5F, 0, 3.6F, 1.1F, 2.2F * rz, 1F);
            else box(bark, -3.6F, -.5F, 0, .4F, 1.1F, 2.2F * rz, 1F);
            ps.popPose();
            float g = dead ? 0 : (1 - lid) * Mth.clamp(emerge * 1.3F - .2F, 0, 1);
            if (g > .02F) glint(ex + lx * .5F, ey + ly * .4F, .2F, .95F, g, .38F * g + .2F * g * (1 - anger), .12F * g);
        }
        // наплив кори довкола пащі
        knot(-7.6F, 4, 2.4F, 5, 1.6F);
        knot(7.6F, 5.2F, 2.2F, 4.4F, 1.5F);
        knot(0, top + 9.6F, 4, 2, 1);
        if (!dead) beard(age, jaw - 1.8F, 6, 3.5F, seed);
    }

    // ================================================================ примітиви

    /** Світна пляма (зіниця, сльоза, іржа). */
    private void glint(float x, float y, float z, float size, float r, float g, float b) {
        glints.add(new Glint(new Matrix4f(ps.last().pose()), new Matrix3f(ps.last().normal()), x, y, z, size / 2, r, g, b));
    }

    /** Кубик рельєфу (у пікселях) з площинним накладанням кори: виступ продовжує візерунок стовбура. */
    private void box(TextureAtlasSprite sp, float x0, float y0, float z0, float x1, float y1, float z1, float shade) {
        if (x1 < x0) { float t = x0; x0 = x1; x1 = t; }
        if (y1 < y0) { float t = y0; y0 = y1; y1 = t; }
        if (z1 - z0 < 1e-3F) z1 = z0 + .02F;
        float c = Mth.clamp(shade, 0, 1.1F);
        // передня грань
        face(sp, x0, x1, y0, y1, z1, 0, c);
        // верх і низ: u — уздовж x, v — уздовж глибини
        face(sp, x0, x1, z0, z1, y1, 1, c * 1.04F);
        face(sp, x0, x1, z0, z1, y0, 2, c * .72F);
        // боки: u — уздовж глибини, v — уздовж y
        face(sp, z0, z1, y0, y1, x0, 3, c * .86F);
        face(sp, z0, z1, y0, y1, x1, 4, c * .86F);
    }

    /** Грань, розбита на шматки по межах 16 px, щоб кора лягала без розтягування. */
    private void face(TextureAtlasSprite sp, float a0, float a1, float b0, float b1, float fixed, int dir, float c) {
        float k = Math.min(1, c);
        for (float a = a0; a < a1 - 1e-4F; ) {
            float aEnd = Math.min(a1, (float) (Math.floor(a / 16) + 1) * 16);
            for (float b = b0; b < b1 - 1e-4F; ) {
                float bEnd = Math.min(b1, (float) (Math.floor(b / 16) + 1) * 16);
                quad(sp, a, aEnd, b, bEnd, fixed, dir, k);
                b = bEnd;
            }
            a = aEnd;
        }
    }

    private void quad(TextureAtlasSprite sp, float a0, float a1, float b0, float b1, float fixed, int dir, float c) {
        float ba = (float) Math.floor(a0 / 16) * 16, bb = (float) Math.floor(b0 / 16) * 16;
        float u0 = sp.getU(a0 - ba), u1 = sp.getU(a1 - ba);
        // вертикальні осі — текстура йде зверху вниз
        float v0 = sp.getV(16 - (b0 - bb)), v1 = sp.getV(16 - (b1 - bb));
        if (dir == 1 || dir == 2) {
            v0 = sp.getV(b0 - bb);
            v1 = sp.getV(b1 - bb);
        }
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        switch (dir) {
            case 0 -> { // +Z
                v(m, n, a0, b0, fixed, u0, v0, c, 0, 0, 1);
                v(m, n, a1, b0, fixed, u1, v0, c, 0, 0, 1);
                v(m, n, a1, b1, fixed, u1, v1, c, 0, 0, 1);
                v(m, n, a0, b1, fixed, u0, v1, c, 0, 0, 1);
            }
            case 1 -> { // +Y, b = z
                v(m, n, a0, fixed, b0, u0, v0, c, 0, 1, 0);
                v(m, n, a0, fixed, b1, u0, v1, c, 0, 1, 0);
                v(m, n, a1, fixed, b1, u1, v1, c, 0, 1, 0);
                v(m, n, a1, fixed, b0, u1, v0, c, 0, 1, 0);
            }
            case 2 -> { // -Y
                v(m, n, a0, fixed, b0, u0, v0, c, 0, -1, 0);
                v(m, n, a1, fixed, b0, u1, v0, c, 0, -1, 0);
                v(m, n, a1, fixed, b1, u1, v1, c, 0, -1, 0);
                v(m, n, a0, fixed, b1, u0, v1, c, 0, -1, 0);
            }
            case 3 -> { // -X, a = z, b = y
                v(m, n, fixed, b0, a0, u0, v0, c, -1, 0, 0);
                v(m, n, fixed, b0, a1, u1, v0, c, -1, 0, 0);
                v(m, n, fixed, b1, a1, u1, v1, c, -1, 0, 0);
                v(m, n, fixed, b1, a0, u0, v1, c, -1, 0, 0);
            }
            default -> { // +X
                v(m, n, fixed, b0, a0, u0, v0, c, 1, 0, 0);
                v(m, n, fixed, b1, a0, u0, v1, c, 1, 0, 0);
                v(m, n, fixed, b1, a1, u1, v1, c, 1, 0, 0);
                v(m, n, fixed, b0, a1, u1, v0, c, 1, 0, 0);
            }
        }
    }

    private void v(Matrix4f m, Matrix3f n, float x, float y, float z, float u, float vv, float c, float nx, float ny, float nz) {
        vc.vertex(m, x, y, z).color(c, c, c, 1).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
    }
}
