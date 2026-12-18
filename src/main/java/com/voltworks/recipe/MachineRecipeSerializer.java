package com.voltworks.recipe;

import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.function.Supplier;

public final class MachineRecipeSerializer implements RecipeSerializer<MachineRecipe> {
    private final Supplier<RecipeType<MachineRecipe>> typeSupplier;

    public MachineRecipeSerializer(Supplier<RecipeType<MachineRecipe>> typeSupplier) {
        this.typeSupplier = typeSupplier;
    }

    @Override
    public MachineRecipe fromJson(ResourceLocation id, JsonObject json) {
        Ingredient input = Ingredient.fromJson(json.get("input"));
        ItemStack output = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
        int inputCount = GsonHelper.getAsInt(json, "input_count", 1);
        int energy = GsonHelper.getAsInt(json, "energy", 8);
        int time = GsonHelper.getAsInt(json, "time", 200);
        return new MachineRecipe(id, typeSupplier.get(), this, input, inputCount, output, energy, time);
    }

    @Override
    public MachineRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
        Ingredient input = Ingredient.fromNetwork(buffer);
        int inputCount = buffer.readVarInt();
        ItemStack output = buffer.readItemStack();
        int energy = buffer.readVarInt();
        int time = buffer.readVarInt();
        return new MachineRecipe(id, typeSupplier.get(), this, input, inputCount, output, energy, time);
    }

    @Override
    public void toNetwork(FriendlyByteBuf buffer, MachineRecipe recipe) {
        recipe.getInput().toNetwork(buffer);
        buffer.writeVarInt(recipe.getInputCount());
        buffer.writeItemStack(recipe.getOutput());
        buffer.writeVarInt(recipe.getEnergyPerTick());
        buffer.writeVarInt(recipe.getProcessTime());
    }
}
