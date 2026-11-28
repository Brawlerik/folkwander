package net.mcreator.mythologyolenchik.pottery;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = PotteryContent.MOD, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PotteryContent {
    public static final String MOD = "mythology_olenchik";
    public static final String QUALITY = "PotteryQuality";
    public static WheelBlock WHEEL;
    public static VesselBlock VESSEL;
    public static BlockEntityType<WheelEntity> WHEEL_ENTITY;
    public static BlockEntityType<VesselEntity> VESSEL_ENTITY;
    public static Item WHEEL_ITEM, BOOK;
    static RecipeSerializer<FiringRecipe> FIRING;
    private static final Item[] RAW = new Item[PotteryForm.ALL.length];
    private static final Item[] FIRED = new Item[PotteryForm.ALL.length];
    private static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue GUIDED_MIN, FREE_MIN;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        GUIDED_MIN = builder.comment("Minimum shape similarity with a selected pattern.")
            .defineInRange("guidedMinimum", PotteryForm.GUIDED_MIN, 1, 100);
        FREE_MIN = builder.comment("Minimum shape similarity when sculpting without a pattern.")
            .defineInRange("freeMinimum", PotteryForm.FREE_MIN, 1, 100);
        SPEC = builder.build();
    }

    private PotteryContent() {}

    public static void registerConfig() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SPEC, MOD + "-pottery.toml");
    }

    static int guidedMinimum() { return SPEC.isLoaded() ? GUIDED_MIN.get() : PotteryForm.GUIDED_MIN; }
    static int freeMinimum() { return SPEC.isLoaded() ? FREE_MIN.get() : PotteryForm.FREE_MIN; }

    public static ResourceLocation id(String path) { return new ResourceLocation(MOD, path); }

    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(ForgeRegistries.Keys.BLOCKS, registry -> {
            registry.register(id("pottery_wheel"), WHEEL = new WheelBlock());
            registry.register(id("pottery_vessel"), VESSEL = new VesselBlock());
        });
        event.register(ForgeRegistries.Keys.BLOCK_ENTITY_TYPES, registry -> {
            registry.register(id("pottery_wheel"), WHEEL_ENTITY = BlockEntityType.Builder.of(WheelEntity::new, WHEEL).build(null));
            registry.register(id("pottery_vessel"), VESSEL_ENTITY = BlockEntityType.Builder.of(VesselEntity::new, VESSEL).build(null));
        });
        event.register(ForgeRegistries.Keys.ITEMS, registry -> {
            registry.register(id("pottery_wheel"), WHEEL_ITEM = new BlockItem(WHEEL, new Item.Properties()));
            registry.register(id("pottery_book"), BOOK = new PatternBookItem());
            for (PotteryForm form : PotteryForm.ALL) {
                int index = form.ordinal();
                registry.register(id("raw_" + form.id()), RAW[index] = new RawVesselItem());
                registry.register(id("ceramic_" + form.id()), FIRED[index] = new FiredVesselItem(form));
            }
        });
        event.register(ForgeRegistries.Keys.RECIPE_SERIALIZERS, registry ->
            registry.register(id("pottery_firing"), FIRING = new FiringRecipe.Serializer()));
    }

    @SubscribeEvent public static void tabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(WHEEL_ITEM);
            event.accept(BOOK);
            for (PotteryForm form : PotteryForm.ALL) event.accept(stack(form, false, 1));
        }
    }

    public static int quality(int grade) { return Math.max(0, Math.min(3, grade)); }
    public static int quality(ItemStack stack) { return stack.hasTag() && stack.getTag().contains(QUALITY) ? quality(stack.getTag().getInt(QUALITY)) : 1; }
    public static MutableComponent grade(int grade) { return Component.translatable("pottery." + MOD + ".quality." + quality(grade)); }
    public static Component name(PotteryForm form) { return FIRED[form.ordinal()].getDescription(); }

    public static Item item(PotteryForm form, boolean raw) { return (raw ? RAW : FIRED)[form.ordinal()]; }
    public static ItemStack stack(PotteryForm form, boolean raw, int grade) {
        ItemStack stack = new ItemStack(item(form, raw));
        stack.getOrCreateTag().putInt(QUALITY, quality(grade));
        return stack;
    }
    public static PotteryForm form(Item item) {
        for (PotteryForm form : PotteryForm.ALL)
            if (item == RAW[form.ordinal()] || item == FIRED[form.ordinal()]) return form;
        return null;
    }

    public static boolean raw(Item item) {
        PotteryForm form = form(item);
        return form != null && item == RAW[form.ordinal()];
    }

    private static void tooltip(ItemStack stack, List<Component> lines) {
        lines.add(grade(quality(stack)).withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    private static void renderWithModel(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return PotteryClient.itemRenderer();
            }
        });
    }

    private static final class RawVesselItem extends Item {
        RawVesselItem() { super(new Properties().stacksTo(16)); }
        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) { renderWithModel(consumer); }
        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            tooltip(stack, lines);
            lines.add(Component.translatable("pottery." + MOD + ".unfired").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    private static final class FiredVesselItem extends BlockItem {
        private final PotteryForm form;
        FiredVesselItem(PotteryForm form) {
            // A furnace's single output slot must never merge two different grades.
            super(VESSEL, new Properties().stacksTo(1));
            this.form = form;
        }
        @Override public String getDescriptionId() { return getOrCreateDescriptionId(); }
        @Override protected net.minecraft.world.level.block.state.BlockState getPlacementState(net.minecraft.world.item.context.BlockPlaceContext context) {
            var state = super.getPlacementState(context);
            return state == null ? null : state.setValue(VesselBlock.FORM, form.ordinal());
        }
        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) { renderWithModel(consumer); }
        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) { tooltip(stack, lines); }
    }
}
