package net.mcreator.mythologyolenchik.mortar;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.pockyl.diegesis.impl.client.ClientStations;
import com.pockyl.diegesis.impl.client.focus.FocusController;
import java.util.List;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.init.MythologyOlenchikModBlocks;
import net.mcreator.mythologyolenchik.item.StupaItem;
import net.mcreator.mythologyolenchik.pottery.PotteryClient;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = MortarContent.MOD, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class MortarClient {
    private static final float BOWL_Y = 1.25F;
    private static final float PX = 1F / 16;
    private static final ResourceLocation MUSHROOM = new ResourceLocation(MortarContent.MOD, "textures/block/mushoom.png");
    private static final ResourceLocation POPPY = new ResourceLocation(MortarContent.MOD, "textures/item/poppy_seeds.png");
    private static final ResourceLocation POPPY_POWDER = new ResourceLocation(MortarContent.MOD, "textures/item/tertyi_mak.png");
    private static final ResourceLocation POWDER = new ResourceLocation(MortarContent.MOD, "textures/item/peretertyy.png");
    private static StationView focused;
    private static BlockEntityWithoutLevelRenderer itemRenderer;

    private MortarClient() {}

    static void focusPortable(BlockPos pos) {
        // Beta.11 confirms a server-opened station but expects the camera to have
        // started locally. The portable station has no block the player can click.
        var station = ClientStations.get().at(pos);
        if (station != null && station.type().id().equals(MortarContent.HANDHELD) && station.isInSession())
            FocusController.get().begin(station, false);
    }

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            DiegesisClient.registerBehavior(MortarContent.ID, view -> new Grinding());
            DiegesisClient.registerBehavior(MortarContent.HANDHELD, view -> new Grinding());
            MinecraftForge.EVENT_BUS.addListener(MortarClient::handFov);
        });
    }

    private static void handFov(ViewportEvent.ComputeFov event) {
        var mc = Minecraft.getInstance();
        if (event.usedConfiguredFov() || event.getCamera().getFluidInCamera() != FogType.WATER
                || DiegesisClient.isFocused() || mc.player == null) return;
        if (mc.player.getMainHandItem().getItem() instanceof StupaItem || mc.player.getOffhandItem().getItem() instanceof StupaItem) {
            // Undo the fluid multiplier for the first-person item projection.
            double fluidScale = Mth.lerp(mc.options.fovEffectScale().get(), 1, 60F / 70F);
            event.setFOV(event.getFOV() / fluidScale);
        }
    }

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MortarContent.ENTITY, context -> (BlockEntityRenderer<MortarEntity>) (mortar, partial, pose, buffers, light, overlay) -> {
            if (!mortar.getBlockState().is(MortarContent.BLOCK)) return;
            pose.pushPose();
            pose.translate(.5, 0, .5);
            var facing = mortar.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
            PotteryClient.renderClayBowl(pose, buffers, light, overlay);
            if (!workingAt(mortar.getLevel(), mortar.getBlockPos())) {
                pose.scale(PX, PX, PX);
                restingPestle(pose, buffers, light);
            }
            pose.popPose();
        });
    }

    private static boolean workingAt(Level level, BlockPos pos) {
        return focused != null && focused.isFocused() && focused.level() == level && focused.pos().equals(pos);
    }

    public static BlockEntityWithoutLevelRenderer itemRenderer() {
        if (itemRenderer == null) {
            var mc = Minecraft.getInstance();
            itemRenderer = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                @Override
                public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
                    pose.pushPose();
                    pose.translate(.5, .31, .5);
                    PotteryClient.renderClayBowl(pose, buffers, light, overlay);
                    pose.scale(PX, PX, PX);
                    restingPestle(pose, buffers, light);
                    pose.popPose();
                }
            };
        }
        return itemRenderer;
    }

    private static void restingPestle(PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(-2.6F, 3.7F, .9F);
        pose.mulPose(Axis.YP.rotationDegrees(-17));
        pose.mulPose(Axis.ZP.rotationDegrees(-80));
        pestle(pose, buffers, light);
        pose.popPose();
    }

    private static void pestle(PoseStack pose, MultiBufferSource buffers, int light) {
        BlockState wood = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState trim = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        cube(pose, buffers, light, trim, -.79F, 0, -.79F, 1.58F, .36F, 1.58F);
        cube(pose, buffers, light, wood, -.92F, .36F, -.92F, 1.84F, 1.15F, 1.84F);
        cube(pose, buffers, light, wood, -.51F, 1.49F, -.51F, 1.02F, 4.48F, 1.02F);
        cube(pose, buffers, light, trim, -.62F, 5.92F, -.62F, 1.24F, .47F, 1.24F);
    }

    private static void cube(PoseStack pose, MultiBufferSource buffers, int light, BlockState state,
                             float x, float y, float z, float w, float h, float d) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(w, h, d);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, light,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        pose.popPose();
    }

    private static void sprite(PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation texture,
                               float x, float y, float z, float size, boolean flat) {
        sprite(pose, buffers, light, texture, x, y, z, size, flat, 0, 1, 0, 1);
    }

    private static void ingredientSprite(PoseStack pose, MultiBufferSource buffers, int light, ItemStack ingredient,
                                         float x, float y, float z, float size, boolean flat) {
        if (ingredient.is(DecorBlocks.POPPY_SEEDS)) {
            sprite(pose, buffers, light, POPPY, x, y, z, size, flat);
            return;
        }
        if (ingredient.is(MythologyOlenchikModBlocks.FOREST_MUSHROOM.get().asItem())) {
            sprite(pose, buffers, light, MUSHROOM, x, y, z, size, flat);
            return;
        }
        var mc = Minecraft.getInstance();
        var tile = mc.getItemRenderer().getModel(ingredient, mc.level, mc.player, 0).getParticleIcon();
        sprite(pose, buffers, light, tile.atlasLocation(), x, y, z, size, flat, tile.getU0(), tile.getU1(), tile.getV0(), tile.getV1());
    }

    private static void sprite(PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation texture,
                               float x, float y, float z, float size, boolean flat, float u0, float u1, float v0, float v1) {
        pose.pushPose();
        pose.translate(x, y, z);
        if (flat) pose.mulPose(Axis.XP.rotationDegrees(-90));
        float half = size / 2, bottom = flat ? -half : 0, top = bottom + size;
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        var transform = pose.last();
        vertices.vertex(transform.pose(), -half, bottom, 0).color(255, 255, 255, 255).uv(u0, v1)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(transform.normal(), 0, 0, 1).endVertex();
        vertices.vertex(transform.pose(), half, bottom, 0).color(255, 255, 255, 255).uv(u1, v1)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(transform.normal(), 0, 0, 1).endVertex();
        vertices.vertex(transform.pose(), half, top, 0).color(255, 255, 255, 255).uv(u1, v0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(transform.normal(), 0, 0, 1).endVertex();
        vertices.vertex(transform.pose(), -half, top, 0).color(255, 255, 255, 255).uv(u0, v0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(transform.normal(), 0, 0, 1).endVertex();
        pose.popPose();
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("mortar.mythology_olenchik." + key, args);
    }

    private static final class Grinding implements StationBehavior {
        private static final double STEP = Math.PI / 3;
        private int stage;
        private int strokes;
        private float progress;
        private double angle, previous, travel;
        private double impactAngle;
        private boolean dragging, calibrated;
        private long sent, loadedAt, impactAt;
        private long lastMove;
        private List<Item> ingredients = List.of();
        private Item selected;
        private ItemStack source = ItemStack.EMPTY;
        private ItemStack loaded = ItemStack.EMPTY;
        private boolean poppy;

        @Override
        public void onSceneReady(StationView view) {
            if (view.type().id().equals(MortarContent.HANDHELD)) {
                view.node("bowl").ifPresent(node -> node.setPainter((pose, buffers, light) -> {
                    pose.pushPose();
                    pose.scale(16, 16, 16);
                    PotteryClient.renderClayBowl(pose, buffers, light, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }));
            }
            view.node("source").ifPresent(node -> node.setPainter((pose, buffers, light) -> {
                if (!source.isEmpty()) ingredientSprite(pose, buffers, light, source, 0, 0, 0, 2.65F, false);
            }));
            view.node("contents").ifPresent(node -> node.setPainter(this::contents));
            view.node("pestle").ifPresent(node -> node.setPainter(this::drawPestle));
        }

        @Override
        public void onOpen(StationView view) {
            focused = view;
            updateIngredients(view);
            view.showCaption(ingredients.isEmpty() ? text("missing")
                    : ingredients.size() > 1 ? text("choose") : text("load"), 3);
        }

        @Override
        public void onClose(StationView view) {
            if (focused == view) focused = null;
            dragging = false;
        }

        @Override
        public void frame(StationView view, float delta) {
            ItemStack content = view.state().getItem(MortarStation.BOWL);
            int nextStrokes = Math.round(view.state().getControl(MortarStation.PROGRESS));
            int next = content.isEmpty() ? 0 : nextStrokes >= MortarStation.STROKES ? 2 : 1;
            if (nextStrokes > strokes) {
                impactAt = Util.getMillis();
                impactAngle = angle;
            }
            strokes = nextStrokes;
            if (next != stage) {
                if (next == 1) {
                    loaded = content;
                    loadedAt = Util.getMillis();
                    if (view.isFocused()) view.showCaption(text("grind"), 3);
                } else if (next == 2 && view.isFocused()) view.showCaption(text("collect"), 3);
                poppy = content.is(DecorBlocks.POPPY_SEEDS) || content.is(DecorBlocks.TERTYI_MAK);
                stage = next;
                dragging = false;
            }
            progress = strokes / (float)MortarStation.STROKES;
            updateIngredients(view);
            boolean supply = stage == 0 && selected != null;
            view.node("source").ifPresent(node -> {
                node.setVisible(supply);
                node.setEnabled(supply);
            });
            view.node("grind").ifPresent(node -> node.setEnabled(stage == 1));
            view.node("collect").ifPresent(node -> node.setEnabled(stage == 2));
        }

        private void updateIngredients(StationView view) {
            var player = Minecraft.getInstance().player;
            if (!view.isFocused() || player == null || stage != 0) return;
            var available = MortarStation.ingredients(player);
            if (!available.equals(ingredients)) {
                ingredients = available;
                if (selected == null || !ingredients.contains(selected)) selected = ingredients.isEmpty() ? null : ingredients.get(0);
                updateTooltip(view);
            }
        }

        private void updateTooltip(StationView view) {
            if (selected == null) return;
            source = new ItemStack(selected);
            Component name = selected.getDescription();
            Component tip = ingredients.size() > 1
                    ? text("choice_named", name, ingredients.indexOf(selected) + 1, ingredients.size())
                    : text("load_named", name);
            view.node("source").ifPresent(node -> node.setTooltip(tip));
        }

        @Override
        public boolean onScroll(StationView view, String node, double delta) {
            if (!"source".equals(node) || stage != 0 || ingredients.size() < 2 || delta == 0) return false;
            selectIngredient(view, delta > 0 ? -1 : 1);
            return true;
        }

        private void selectIngredient(StationView view, int shift) {
            if (ingredients.size() < 2) return;
            selected = ingredients.get(Math.floorMod(ingredients.indexOf(selected) + shift, ingredients.size()));
            updateTooltip(view);
            view.showCaption(text("load_named", selected.getDescription()), 1.5F);
        }

        @Override
        public void onEvent(StationView view, SceneEvent event) {
            if (event instanceof SceneEvent.Click click) {
                if ("source".equals(click.node()) && stage == 0 && selected != null && view.isFocused()) {
                    if (click.button() == 0) {
                        CompoundTag data = new CompoundTag();
                        data.putString("Ingredient", BuiltInRegistries.ITEM.getKey(selected).toString());
                        view.sendAction("load", data);
                    } else if (click.button() == 1) selectIngredient(view, 1);
                }
                if ("collect".equals(click.node()) && click.button() == 0 && stage == 2) send(view, "collect");
                return;
            }
            if (!(event instanceof SceneEvent.Stroke stroke) || !"grind".equals(stroke.node()) || stroke.button() != 0) return;
            switch (stroke.phase()) {
                case START -> {
                    dragging = stage == 1;
                    calibrated = false;
                    travel = 0;
                    track(view);
                }
                case MOVE -> {
                    if (dragging) track(view);
                }
                case END -> dragging = false;
                default -> { }
            }
        }

        private void track(StationView view) {
            view.pointerOn("grind", 0).ifPresent(point -> {
                float x = point.x(), z = point.z();
                float radius = x * x + z * z;
                if (radius < .14F || radius > 46F) return;
                double current = Math.atan2(z, x);
                double movement = Math.IEEEremainder(current - previous, Math.PI * 2);
                if (calibrated && Math.abs(movement) < 1.5 && Math.abs(movement) > .008) {
                    angle = current;
                    lastMove = Util.getMillis();
                    travel = Mth.clamp(travel + movement, -2 * STEP, 2 * STEP);
                    if (Math.abs(travel) >= STEP && lastMove - sent >= 170) {
                        travel -= Math.copySign(STEP, travel);
                        sent = lastMove;
                        send(view, "grind");
                    }
                } else if (!calibrated) angle = current;
                calibrated = true;
                previous = current;
            });
        }

        private static void send(StationView view, String action) {
            if (view.isFocused()) view.sendAction(action, new CompoundTag());
        }

        private void drawPestle(PoseStack pose, MultiBufferSource buffers, int light) {
            long age = Util.getMillis() - lastMove;
            if (stage != 1 || !dragging && age > 450) {
                restingPestle(pose, buffers, light);
                return;
            }
            pose.pushPose();
            float impact = Mth.clamp(1 - (Util.getMillis() - impactAt) / 175F, 0, 1);
            pose.translate(Math.cos(angle) * 1.24, BOWL_Y + .3 - .33 * impact + .18 * Math.sin(angle * 3), Math.sin(angle) * 1.24);
            pose.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(-angle)));
            pose.mulPose(Axis.ZP.rotationDegrees(-14));
            pestle(pose, buffers, light);
            pose.popPose();
        }

        private void contents(PoseStack pose, MultiBufferSource buffers, int light) {
            if (stage == 0) return;
            long now = Util.getMillis();
            float toss = Math.min(1, (now - loadedAt) / 340F);
            if (stage == 1 && toss < 1) {
                ingredientSprite(pose, buffers, light, loaded, -6 * (1 - toss), BOWL_Y + 2.5F * Mth.sin(toss * Mth.PI),
                        -1.6F * (1 - toss), 2.45F, false);
                return;
            }
            ResourceLocation powder = poppy ? POPPY_POWDER : POWDER;
            int crumbs = stage == 2 ? 13 : (int) (progress * 12);
            if (stage == 1 && progress < .83F) {
                float fragment = 2.38F - progress * 1.85F;
                ingredientSprite(pose, buffers, light, loaded, -.28F, BOWL_Y, -.22F, fragment, true);
            }
            for (int i = 0; i < crumbs; i++) {
                double a = i * 2.4 + angle * .16;
                float distance = .34F * (float) Math.sqrt(i + 1);
                float width = 1.06F - i % 3 * .18F;
                float y = BOWL_Y - .08F + i * .009F;
                sprite(pose, buffers, light, powder, (float) Math.cos(a) * distance, y,
                        (float) Math.sin(a) * distance, width, true);
            }
            float dustAge = (now - impactAt) / 510F;
            if (dustAge >= 0 && dustAge < 1) {
                int count = stage == 2 ? 10 : 6;
                for (int i = 0; i < count; i++) {
                    double a = impactAngle + i * 2.4;
                    float r = dustAge * (1.18F + i % 3 * .43F);
                    float sourceX = (float)Math.cos(impactAngle) * .88F;
                    float sourceZ = (float)Math.sin(impactAngle) * .88F;
                    float y = BOWL_Y + (.8F + i % 4 * .32F) * 4 * dustAge * (1 - dustAge);
                    sprite(pose, buffers, light, i % 3 == 0 && progress < .62F ? (poppy ? POPPY : MUSHROOM) : powder,
                            sourceX + (float)Math.cos(a) * r, y, sourceZ + (float)Math.sin(a) * r,
                            (.44F + i % 3 * .12F) * (1 - .6F * dustAge), false);
                }
            }
        }
    }
}
