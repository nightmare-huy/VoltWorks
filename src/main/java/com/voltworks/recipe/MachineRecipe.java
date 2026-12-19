package com.voltworks.recipe;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

public final class MachineRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final RecipeType<MachineRecipe> type;
    private final RecipeSerializer<MachineRecipe> serializer;
    private final Ingredient input;
    private final int inputCount;
    private final ItemStack output;
    private final int energyPerTick;
    private final int processTime;

    public MachineRecipe(ResourceLocation id, RecipeType<MachineRecipe> type, RecipeSerializer<MachineRecipe> serializer,
                         Ingredient input, int inputCount, ItemStack output, int energyPerTick, int processTime) {
        this.id = id;
        this.type = type;
        this.serializer = serializer;
        this.input = input;
        this.inputCount = Math.max(1, inputCount);
        this.output = output;
        this.energyPerTick = Math.max(1, energyPerTick);
        this.processTime = Math.max(1, processTime);
    }

    @Override
    public boolean matches(Container container, Level level) {
        if (container.getContainerSize() == 0) {
            return false;
        }
        ItemStack stack = container.getItem(0);
        return stack.getCount() >= inputCount && input.test(stack);
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return output.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        return output.copy();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(input);
        return ingredients;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return serializer;
    }

    @Override
    public RecipeType<?> getType() {
        return type;
    }

    public Ingredient getInput() {
        return input;
    }

    public int getInputCount() {
        return inputCount;
    }

    public ItemStack getOutput() {
        return output.copy();
    }

    public int getEnergyPerTick() {
        return energyPerTick;
    }

    public int getProcessTime() {
        return processTime;
    }
}
