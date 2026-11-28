package net.mcreator.mythologyolenchik.pottery;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class PotteryModels {
    private record Mesh(float[][] vertices, int[][] faces) {}
    private static final Map<String, Mesh> BAKED = new HashMap<>();
    private static final float[] BLANK = PotteryForm.blank();
    private static final ResourceLocation WET = texture("wet");

    static void reload() { BAKED.clear(); }
    private static ResourceLocation texture(String id) { return PotteryContent.id("textures/pottery/" + id + ".png"); }

    private static Mesh mesh(String id) {
        return BAKED.computeIfAbsent(id, key -> {
            var resource = PotteryContent.id("pottery/" + key + ".json");
            try (var reader = Minecraft.getInstance().getResourceManager().openAsReader(resource)) {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                var vertices = json.getAsJsonArray("vertices");
                var faces = json.getAsJsonArray("faces");
                float[][] points = new float[vertices.size()][4];
                int[][] indices = new int[faces.size()][4];
                for (int i = 0; i < vertices.size(); i++)
                    for (int j = 0; j < 4; j++) points[i][j] = vertices.get(i).getAsJsonArray().get(j).getAsFloat();
                for (int i = 0; i < faces.size(); i++)
                    for (int j = 0; j < 4; j++) indices[i][j] = faces.get(i).getAsJsonArray().get(j).getAsInt();
                return new Mesh(points, indices);
            } catch (IOException error) {
                throw new IllegalStateException("Cannot load pottery asset " + resource, error);
            }
        });
    }

    static void vessel(PotteryForm form, boolean raw, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Mesh model = mesh(form.id());
        ResourceLocation material = raw ? WET : texture(form.id());
        draw(model, model.vertices, material, pose, buffers, light, overlay);
        if (form == PotteryForm.JUG) {
            Mesh spout = mesh("jug_spout");
            draw(spout, spout.vertices, material, pose, buffers, light, overlay);
        }
    }

    static void disk(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Mesh model = mesh("disk");
        draw(model, model.vertices, texture("wheel"), pose, buffers, light, overlay);
    }

    static void clay(float[] profile, PotteryForm target, float progress, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (target != null && progress >= 1) {
            vessel(target, true, pose, buffers, light, overlay);
            return;
        }
        Mesh blank = mesh("blank");
        float[][] destination = target == null ? null : mesh(target.id()).vertices;
        // Skin the baked continuous cage. Every face sharing a vertex reads the same transformed vertex.
        float[][] positions = new float[blank.vertices.length][4];
        for (int i = 0; i < positions.length; i++) {
            float[] rest = blank.vertices[i];
            float bind = rest[3];
            float width = PotteryForm.radius(profile, bind) / PotteryForm.radius(BLANK, bind);
            float step = PotteryForm.clamp((progress - bind * .53F) / .47F, 0, 1);
            float mix = step * step * (3 - 2 * step);
            positions[i][0] = rest[0] * width;
            positions[i][1] = rest[1] * profile[0] / BLANK[0];
            positions[i][2] = rest[2] * width;
            positions[i][3] = bind;
            if (destination != null) {
                positions[i][0] = PotteryForm.mix(positions[i][0], destination[i][0], mix);
                positions[i][1] = PotteryForm.mix(positions[i][1], destination[i][1], progress);
                positions[i][2] = PotteryForm.mix(positions[i][2], destination[i][2], mix);
            }
        }
        draw(blank, positions, WET, pose, buffers, light, overlay);
    }

    static void book(float progress, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float lift = PotteryForm.ease(progress / .54F);
        float open = PotteryForm.ease((progress - .44F) / .43F);
        float turn = PotteryForm.ease((progress - .57F) / .43F);
        pose.pushPose();
        pose.translate(PotteryForm.mix(PotteryLayout.BOOK_X - 8, 3.4F, lift) / 16,
            PotteryForm.mix(PotteryLayout.BOOK_Y, 23F, lift) / 16,
            PotteryForm.mix(PotteryLayout.BOOK_Z - 8, -20, lift) / 16);
        pose.mulPose(Axis.XP.rotationDegrees(-32 * lift));
        float size = PotteryForm.mix(PotteryLayout.BOOK_SCALE, 1, lift);
        pose.scale(size, size, size);
        bookPart("book_base", "book_leather", pose, buffers, light, overlay);
        bookPart("book_pages", "book_sketches", pose, buffers, light, overlay);
        bookPart("book_spine", "book_leather", pose, buffers, light, overlay);
        pose.translate(-3.6F / 16, 1.05F / 16, 0);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(154 * open));
        bookPart("book_cover", "book_cover", pose, buffers, light, overlay);
        bookPart("book_clasp", "book_metal", pose, buffers, light, overlay);
        pose.popPose();
        if (turn > 0) {
            pose.mulPose(Axis.ZP.rotationDegrees(145 * turn));
            bookPart("book_leaf", "book_sketches", pose, buffers, light, overlay);
        }
        pose.popPose();
    }

    private static void bookPart(String modelId, String material, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Mesh model = mesh(modelId);
        draw(model, model.vertices, texture(material), pose, buffers, light, overlay, true);
    }

    private record GuidePoint(float x, float y) {}
    private static final float GUIDE_Z = -10.65F;

    static void outline(PotteryForm form, float angle, float eyeX, float eyeY, float eyeZ, PoseStack pose, MultiBufferSource buffers) {
        // Project the target from the same fixed angle as the clay.
        if (eyeZ > GUIDE_Z - 2) return;
        float[][] vertices = mesh(form.id()).vertices;
        float sin = (float)Math.sin(angle), cos = (float)Math.cos(angle);
        GuidePoint[] left = new GuidePoint[11], right = new GuidePoint[11];
        GuidePoint[] foot = new GuidePoint[8], rim = new GuidePoint[9];
        int footLeft = 0, footRight = 0, footFront = 0;
        float frontDepth = Float.POSITIVE_INFINITY;
        for (int ring = 0; ring < 11; ring++) {
            for (int corner = 0; corner < 8; corner++) {
                float[] point = vertices[ring * 8 + corner];
                float x = point[0] * cos + point[2] * sin;
                float z = point[2] * cos - point[0] * sin;
                float factor = (GUIDE_Z - eyeZ) / (z - eyeZ);
                GuidePoint mark = new GuidePoint(PotteryForm.mix(eyeX, x, factor), PotteryForm.mix(eyeY, point[1], factor));
                if (left[ring] == null || mark.x < left[ring].x) {
                    left[ring] = mark;
                    if (ring == 0) footLeft = corner;
                }
                if (right[ring] == null || mark.x > right[ring].x) {
                    right[ring] = mark;
                    if (ring == 0) footRight = corner;
                }
                if (ring == 0) {
                    foot[corner] = mark;
                    if (z < frontDepth) {
                        frontDepth = z;
                        footFront = corner;
                    }
                } else if (ring == 10) rim[corner] = mark;
            }
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture("guide")));
        trace(left, pose.last(), out);
        trace(right, pose.last(), out);
        int step = Math.floorMod(footFront - footLeft, 8) <= Math.floorMod(footRight - footLeft, 8) ? 1 : -1;
        GuidePoint[] visibleFoot = new GuidePoint[Math.floorMod((footRight - footLeft) * step, 8) + 1];
        for (int i = 0; i < visibleFoot.length; i++) visibleFoot[i] = foot[Math.floorMod(footLeft + i * step, 8)];
        trace(visibleFoot, pose.last(), out);
        rim[8] = rim[0];
        trace(rim, pose.last(), out);
    }

    private static void trace(GuidePoint[] points, PoseStack.Pose pose, VertexConsumer out) {
        float next = 0;
        for (int i = 1; i < points.length; i++) {
            GuidePoint a = points[i - 1], b = points[i];
            float length = (float) Math.hypot(b.x - a.x, b.y - a.y);
            if (length < .001F) continue;
            while (next <= length) {
                float t = next / length;
                dot(PotteryForm.mix(a.x, b.x, t), PotteryForm.mix(a.y, b.y, t), pose, out);
                next += .64F;
            }
            next -= length;
        }
    }

    private static void dot(float x, float y, PoseStack.Pose pose, VertexConsumer out) {
        for (int i = 0; i < 4; i++) {
            float px = (x + (i < 2 ? -.135F : .135F)) / 16;
            float py = (y + (i == 0 || i == 3 ? -.095F : .095F)) / 16;
            out.vertex(pose.pose(), px, py, GUIDE_Z / 16).color(255, 219, 134, 255).uv(.5F, .5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0, 0, -1).endVertex();
        }
    }

    private static void draw(Mesh mesh, float[][] positions, ResourceLocation texture, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        draw(mesh, positions, texture, stack, buffers, light, overlay, false);
    }

    private static void draw(Mesh mesh, float[][] positions, ResourceLocation texture, PoseStack stack, MultiBufferSource buffers, int light, int overlay, boolean book) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose pose = stack.last();
        for (int index = 0; index < mesh.faces.length; index++) {
            int[] face = mesh.faces[index];
            float[] a = positions[face[0]], b = positions[face[1]], d = positions[face[3]];
            float bx = b[0] - a[0], by = b[1] - a[1], bz = b[2] - a[2];
            float dx = d[0] - a[0], dy = d[1] - a[1], dz = d[2] - a[2];
            float nx = by * dz - bz * dy, ny = bz * dx - bx * dz, nz = bx * dy - by * dx;
            float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length < .0001F) continue;
            boolean cap = !book && index >= mesh.faces.length - 6;
            for (int i = 0; i < 4; i++) {
                float[] p = positions[face[i]];
                float u = cap ? .5F + p[0] / 16 : i < 2 ? .02F : .98F;
                float v = cap ? .5F + p[2] / 16 : p[3] == a[3] && by == 0 ? (i < 2 ? .025F : .08F) : .98F - .96F * p[3];
                if (book) {
                    u = (i == 0 || i == 3) ? .01F : .99F;
                    v = index == 5 ? (i < 2 ? .015F : .985F) : (i < 2 ? .985F : .88F);
                }
                out.vertex(pose.pose(), p[0] / 16, p[1] / 16, p[2] / 16).color(255, 255, 255, 255).uv(u, v)
                    .overlayCoords(overlay).uv2(light).normal(pose.normal(), nx / length, ny / length, nz / length).endVertex();
            }
        }
    }

    private PotteryModels() {}
}
