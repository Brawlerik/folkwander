package net.mcreator.mythologyolenchik.forest;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

public final class ForestSize extends SavedData {
    private static final String DATA_ID = "mythology_olenchik_forest_layout";
    private static final int MAX_RADIUS = 620;
    private static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue RADIUS;

    static {
        var builder = new ForgeConfigSpec.Builder();
        RADIUS = builder.comment("Master forest radius in blocks. A world keeps its initial value. Existing worlds keep the original radius.")
                .defineInRange("masterForestRadius", HiddenForests.MASTER_R, HiddenForests.MASTER_R, MAX_RADIUS);
        SPEC = builder.build();
    }

    private final int radius;

    private ForestSize(int radius) {
        this.radius = Mth.clamp(radius, HiddenForests.MASTER_R, MAX_RADIUS);
    }

    public static void registerConfig() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SPEC, "mythology_olenchik-forests.toml");
    }

    static int radius(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(tag -> new ForestSize(tag.getInt("MasterRadius")), () -> {
            int initial = level.getGameTime() == 0 && SPEC.isLoaded() ? RADIUS.get() : HiddenForests.MASTER_R;
            ForestSize size = new ForestSize(initial);
            size.setDirty();
            return size;
        }, DATA_ID).radius;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putInt("MasterRadius", radius);
        return tag;
    }
}
