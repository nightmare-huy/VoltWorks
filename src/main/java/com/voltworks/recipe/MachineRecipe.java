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
    /** Optional second ingredient consumed from slot 2 (e.g. coal dust + iron for steel;
     *  slot 1 is the output, so the auxiliary input lives in the discharge slot). */
    private final Ingredient input2;
    private final ItemStack output;
    private final int energyPerTick;
    private final int processTime;
    /** Empty for regular machines; "plate"/"wire"/"rod" pins the recipe to a
     * Metal Former mode so only the active mode's recipes can match. */
    private final String mode;

    public MachineRecipe(ResourceLocation id, RecipeType<MachineRecipe> type, RecipeSerializer<MachineRecipe> serializer,
                         Ingredient input, int inputCount, ItemStack output, int energyPerTick, int processTime) {
        this(id, type, serializer, input, inputCount, null, output, energyPerTick, processTime, "");
    }

    public MachineRecipe(ResourceLocation id, RecipeType<MachineRecipe> type, RecipeSerializer<MachineRecipe> serializer,
                         Ingredient input, int inputCount, Ingredient input2, ItemStack output,
                         int energyPerTick, int processTime) {
        this(id, type, serializer, input, inputCount, input2, output, energyPerTick, processTime, "");
    }

    public MachineRecipe(ResourceLocation id, RecipeType<MachineRecipe> type, RecipeSerializer<MachineRecipe> serializer,
                         Ingredient input, int inputCount, Ingredient input2, ItemStack output,
                         int energyPerTick, int processTime, String mode) {
        this.id = id;
        this.type = type;
        this.serializer = serializer;
        this.input = input;
        this.inputCount = Math.max(1, inputCount);
        this.input2 = input2;
        this.output = output;
        this.energyPerTick = Math.max(1, energyPerTick);
        this.processTime = Math.max(1, processTime);
        this.mode = mode == null ? "" : mode;
    }

    public String getMode() {
        return mode;
    }

    @Override
    public boolean matches(Container container, Level level) {
        if (container.getContainerSize() == 0) {
            return false;
        }
        ItemStack stack = container.getItem(0);
        if (stack.getCount() < inputCount || !input.test(stack)) {
            return false;
        }
        if (input2 == null) {
            return true;
        }
        if (container.getContainerSize() < 3) {
            return false;
        }
        ItemStack second = container.getItem(2);
        return second.getCount() >= 1 && input2.test(second);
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
        if (input2 != null) {
            ingredients.add(input2);
        }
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

    /** @return the optional second ingredient, or null when the recipe uses one slot. */
    public Ingredient getInput2() {
        return input2;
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
