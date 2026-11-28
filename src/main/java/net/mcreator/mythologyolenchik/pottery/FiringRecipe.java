package net.mcreator.mythologyolenchik.pottery;

import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

final class FiringRecipe extends SmeltingRecipe {
    FiringRecipe(ResourceLocation id, String group, CookingBookCategory category, Ingredient input, ItemStack result, float experience, int time) {
        super(id, group, category, input, result, experience, time);
    }

    @Override public RecipeSerializer<?> getSerializer() { return PotteryContent.FIRING; }

    @Override public ItemStack assemble(Container inventory, RegistryAccess registry) {
        ItemStack input = inventory.getItem(0);
        PotteryForm form = PotteryContent.form(input.getItem());
        return form == null || !PotteryContent.raw(input.getItem()) ? ItemStack.EMPTY
            : PotteryContent.stack(form, false, PotteryContent.quality(input));
    }

    static final class Serializer implements RecipeSerializer<FiringRecipe> {
        private static FiringRecipe wrap(SmeltingRecipe recipe) {
            return new FiringRecipe(recipe.getId(), recipe.getGroup(), recipe.category(), recipe.getIngredients().get(0),
                recipe.getResultItem(RegistryAccess.EMPTY), recipe.getExperience(), recipe.getCookingTime());
        }

        @Override public FiringRecipe fromJson(ResourceLocation id, JsonObject json) {
            return wrap(RecipeSerializer.SMELTING_RECIPE.fromJson(id, json));
        }

        @Override public FiringRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return wrap(RecipeSerializer.SMELTING_RECIPE.fromNetwork(id, buffer));
        }

        @Override public void toNetwork(FriendlyByteBuf buffer, FiringRecipe recipe) {
            RecipeSerializer.SMELTING_RECIPE.toNetwork(buffer, recipe);
        }
    }
}
