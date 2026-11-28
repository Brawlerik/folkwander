package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class DecorPicker {
	public static Item poster, shopSign;
	private static final String[] SIGN_TITLES = {"Хліб", "Чобіт", "Кухоль", "Пляшка", "Ножиці", "Горщик", "Книга", "Ковадло"};
	private static final String[] TITLES = {"Театр", "Ярмарок", "Розшук", "Зниклий кіт", "Гільдія", "Рейс корабля"};

	private DecorPicker() {}

	private static ResourceLocation posterPath(int size, int design) {
		return new ResourceLocation("mythology_olenchik", "wall_poster_" + size + "_" + design);
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.PAINTING_VARIANT, h -> {
			for (int size = 0; size < 2; size++)
				for (int design = 0; design < TITLES.length; design++)
					h.register(posterPath(size, design), new PaintingVariant(16 * (size + 1), 16 * (size + 1)));
		});
		event.register(Registries.ITEM, h -> h.register(new ResourceLocation("mythology_olenchik", "wall_poster"),
				poster = new Item(new Item.Properties().stacksTo(16)) {
			@Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
				return open(level, player, hand);
			}
			@Override public InteractionResult useOn(UseOnContext ctx) {
				if (!ctx.getClickedFace().getAxis().isHorizontal())
					return InteractionResult.FAIL;
				ItemStack held = ctx.getItemInHand();
				Player player = ctx.getPlayer();
				BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
				if (player != null && !player.mayUseItemAt(at, ctx.getClickedFace(), held))
					return InteractionResult.FAIL;
				Level level = ctx.getLevel();
				var variant = level.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT)
						.getHolder(ResourceKey.create(Registries.PAINTING_VARIANT, posterPath(size(held), design(held))));
				if (variant.isEmpty())
					return InteractionResult.FAIL;
				Painting painting = new Painting(level, at, ctx.getClickedFace(), variant.get());
				if (!painting.survives())
					return InteractionResult.FAIL;
				if (!level.isClientSide) {
					if (!level.addFreshEntity(painting))
						return InteractionResult.FAIL;
					painting.playPlacementSound();
					if (player == null || !player.getAbilities().instabuild)
						held.shrink(1);
				}
				return InteractionResult.sidedSuccess(level.isClientSide);
			}
		}));
		event.register(Registries.ITEM, registry -> registry.register(new ResourceLocation("mythology_olenchik", "shop_sign"),
				shopSign = new net.minecraft.world.item.BlockItem(CityDecorBlocks.SIGNS[0], new Item.Properties()) {
			@Override public String getDescriptionId() {
				return "item.mythology_olenchik.shop_sign";
			}

			@Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
				return open(level, player, hand);
			}

			@Override protected net.minecraft.world.level.block.state.BlockState getPlacementState(net.minecraft.world.item.context.BlockPlaceContext context) {
				if (!context.getClickedFace().getAxis().isHorizontal())
					return null;
				var state = CityDecorBlocks.SIGNS[design(context.getItemInHand())].getStateForPlacement(context);
				return state == null ? null : state.setValue(DecorBlock.FACING, context.getClickedFace());
			}
		}));
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void tabs(net.minecraftforge.event.BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
			event.accept(poster);
			event.accept(shopSign);
		}
		for (var sign : CityDecorBlocks.SIGNS)
			event.getEntries().remove(new ItemStack(sign));
		for (var block : CityDecorBlocks.POSTERS)
			event.getEntries().remove(new ItemStack(block));
		event.getEntries().remove(new ItemStack(CityDecorBlocks.HOLY_ICON));
	}

	static ItemStack drop(Painting painting) {
		var key = painting.getVariant().unwrapKey().orElse(null);
		if (key != null)
			for (int s = 0; s < 2; s++)
				for (int d = 0; d < TITLES.length; d++)
					if (key.location().equals(posterPath(s, d)))
						return preview(new ItemStack(poster), s, d);
		return ItemStack.EMPTY;
	}

	public static boolean hasSize(ItemStack item) {
		return !item.is(shopSign) && !item.is(net.mcreator.mythologyolenchik.forest.ForestPages.item);
	}

	public static int[][] sizes(ItemStack item) {
		if (!hasSize(item))
			return new int[][] {{1,1}};
		return item.is(RugBlocks.RUG_ITEM) ? RugBlocks.SIZES : item.is(BigIcons.ITEM) ? BigIcons.SIZES : new int[][] {{1,1},{2,2}};
	}
	public static int size(ItemStack item) {
		if (!hasSize(item)) return 0;
		return item.is(RugBlocks.RUG_ITEM) ? RugBlocks.size(item) : item.is(BigIcons.ITEM) ? BigIcons.size(item)
				: item.hasTag() ? Math.floorMod(item.getTag().getInt("Size"), 2) : 0;
	}
	public static int count(ItemStack item) {
		if (item.is(shopSign)) return SIGN_TITLES.length;
		if (item.is(net.mcreator.mythologyolenchik.forest.ForestPages.item))
			return net.mcreator.mythologyolenchik.forest.ForestPages.KINDS;
		return item.is(RugBlocks.RUG_ITEM) ? RugBlocks.PATTERNS : item.is(BigIcons.ITEM) ? BigIcons.PER : TITLES.length;
	}
	public static int design(ItemStack item) {
		if (item.is(net.mcreator.mythologyolenchik.forest.ForestPages.item))
			return net.mcreator.mythologyolenchik.forest.ForestPages.screenKind(item);
		if (item.is(shopSign))
			return item.hasTag() ? Math.floorMod(item.getTag().getInt("Variant"), SIGN_TITLES.length) : 0;
		return item.is(RugBlocks.RUG_ITEM) ? RugBlocks.pattern(item) : item.is(BigIcons.ITEM) ? BigIcons.variant(item)
				: item.hasTag() ? Math.floorMod(item.getTag().getInt("Variant"), TITLES.length) : 0;
	}
	public static String title(ItemStack item, int size, int design) {
		if (item.is(shopSign)) return SIGN_TITLES[design];
		if (item.is(net.mcreator.mythologyolenchik.forest.ForestPages.item))
			return net.minecraft.network.chat.Component.translatable("forest.mythology_olenchik.page.kind." + design).getString();
		return item.is(RugBlocks.RUG_ITEM) ? "Візерунок " + (design + 1) : item.is(BigIcons.ITEM) ? BigIcons.TITLES[size][design] : TITLES[design];
	}
	public static ItemStack preview(ItemStack item, int size, int design) {
		ItemStack copy = item.copyWithCount(1);
		select(copy, size, design);
		return copy;
	}
	private static void select(ItemStack item, int size, int design) {
		if (item.is(net.mcreator.mythologyolenchik.forest.ForestPages.item)) {
			// Change the material of the sheet while preserving its text and quest clue.
			item.getOrCreateTag().putInt("Kind", design);
			item.getOrCreateTag().putInt("CustomModelData", design + 1);
			return;
		}
		item.getOrCreateTag().putInt("Size", size);
		item.getOrCreateTag().putInt(item.is(RugBlocks.RUG_ITEM) ? "Pattern" : "Variant", design);
	}

	public static InteractionResultHolder<ItemStack> open(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide)
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.mcreator.mythologyolenchik.client.gui.DecorPickerScreen.open(hand, stack));
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	public record Choice(InteractionHand hand, int size, int design, int slot, int item) {}
	public static void network(SimpleChannel channel) {
		channel.messageBuilder(Choice.class, 11, NetworkDirection.PLAY_TO_SERVER)
			.encoder((m, b) -> { b.writeEnum(m.hand); b.writeVarInt(m.size); b.writeVarInt(m.design); b.writeVarInt(m.slot); b.writeVarInt(m.item); })
			.decoder(b -> new Choice(b.readEnum(InteractionHand.class), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()))
			.consumerMainThread((m, ctx) -> {
				var player = ctx.get().getSender();
				if (player == null || m.hand == InteractionHand.MAIN_HAND && player.getInventory().selected != m.slot)
					return;
				ItemStack held = player.getItemInHand(m.hand);
				if (Item.getId(held.getItem()) == m.item && (held.is(RugBlocks.RUG_ITEM) || held.is(BigIcons.ITEM) || held.is(poster) || held.is(shopSign) || held.is(net.mcreator.mythologyolenchik.forest.ForestPages.item))
						&& m.size >= 0 && m.size < sizes(held).length && m.design >= 0 && m.design < count(held)) {
					select(held, m.size, m.design);
					player.getInventory().setChanged();
					player.containerMenu.broadcastChanges();
				}
			}).add();
	}
}

