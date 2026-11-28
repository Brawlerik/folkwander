package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.mcreator.mythologyolenchik.client.model.HutModelBoss;
import net.mcreator.mythologyolenchik.client.model.HutModelFour;
import net.mcreator.mythologyolenchik.client.model.HutModelOne;
import net.mcreator.mythologyolenchik.client.model.HutModelTwo;
import net.mcreator.mythologyolenchik.hut.HutKind;
import net.mcreator.mythologyolenchik.hut.HutPlacerItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

/** Uses the ordinary cabin template and the entity's resting legs without creating a world entity. */
public final class HutItemRenderer extends BlockEntityWithoutLevelRenderer {
	private record Piece(BlockPos position, BlockState state) { }
	private record Preview(ModelPart legs, List<Piece> cabin, float scale, float height) { }

	private static HutItemRenderer instance;
	private final Minecraft game;
	private final Map<HutKind, Preview> previews = new EnumMap<>(HutKind.class);

	private HutItemRenderer(Minecraft game) {
		super(game.getBlockEntityRenderDispatcher(), game.getEntityModels());
		this.game = game;
	}

	public static HutItemRenderer get() {
		if (instance == null)
			instance = new HutItemRenderer(Minecraft.getInstance());
		return instance;
	}

	private Preview load(HutKind kind) {
		var layer = switch (kind) {
			case SMALL -> HutModelOne.LAYER_LOCATION;
			case MEDIUM -> HutModelTwo.LAYER_LOCATION;
			case LARGE -> HutModelFour.LAYER_LOCATION;
			case BOSS -> HutModelBoss.LAYER_LOCATION;
		};
		var pieces = HutCabinPreview.pieces(kind);
		Map<BlockPos, BlockState> blocks = new HashMap<>();
		for (int i = 0; i < pieces.size(); i++) {
			var piece = pieces.getCompound(i);
			var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), piece.getCompound("state"));
			blocks.put(new BlockPos(piece.getByte("x"), piece.getByte("y"), piece.getByte("z")), state);
		}

		// The inventory view never needs opaque blocks buried on all six sides.
		List<Piece> cabin = new ArrayList<>();
		blocks.forEach((position, state) -> {
			for (Direction side : Direction.values()) {
				BlockPos adjacent = position.relative(side);
				BlockState neighbor = blocks.get(adjacent);
				if (neighbor == null || !neighbor.isSolidRender(EmptyBlockGetter.INSTANCE, adjacent)) {
					cabin.add(new Piece(position, state));
					return;
				}
			}
		});
		float height = kind.sizeY() + kind.legHeight();
		float scale = .9F / Math.max(height + .6F, kind.size()[0] + kind.size()[2] * .33F);
		return new Preview(game.getEntityModels().bakeLayer(layer), List.copyOf(cabin), scale, height);
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (!(stack.getItem() instanceof HutPlacerItem placer))
			return;
		HutKind kind = placer.kind();
		Preview preview = previews.computeIfAbsent(kind, this::load);
		float scale = preview.scale();
		ModelPart legs = preview.legs();
		pose.pushPose();
		pose.translate(.5, .5 - preview.height() * scale * .5, .5);
		pose.scale(-scale, -scale, scale);
		pose.translate(0, -1.5, 0);
		legs.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HutRenderer.legTexture(kind, 0))), light, overlay);

		ModelPart hut = legs.getChild("hut");
		legs.translateAndRotate(pose);
		hut.translateAndRotate(pose);
		hut.getChild("body").translateAndRotate(pose);
		pose.mulPose(Axis.XP.rotationDegrees(180));
		var renderer = game.getBlockRenderer();
		for (Piece piece : preview.cabin()) {
			BlockPos pos = piece.position();
			pose.pushPose();
			pose.translate(pos.getX() - .5, pos.getY(), pos.getZ() - .5);
			renderer.renderSingleBlock(piece.state(), pose, buffers, light, overlay, ModelData.EMPTY, null);
			pose.popPose();
		}
		pose.popPose();
	}
}
