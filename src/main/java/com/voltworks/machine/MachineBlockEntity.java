package com.voltworks.machine;

import com.voltworks.block.MachineBlock;
import com.voltworks.energy.VUData;
import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;
import com.voltworks.item.BatteryItem;
import com.voltworks.registration.Registration;
import com.voltworks.recipe.MachineRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.inventory.ContainerData;


public final class MachineBlockEntity extends com.voltworks.block.entity.VoltBlockEntity implements Container {
    public static final int SLOT_COUNT = 4;
    public static final int DATA_COUNT = 7;
    private static final int FUEL_SLOT = 0;
    private static final int BATTERY_SLOT = 1;
    private static final int INPUT_SLOT = 0;
    private static final int OUTPUT_SLOT = 1;
    private static final int DISCHARGE_SLOT = 2;

    private final MachineType type;
    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private int progress;
    private int maxProgress;
    private int burnTime;
    private int maxBurnTime;
    private boolean lit;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> VUData.high(getStoredVU());
                case 1 -> VUData.low(getStoredVU());
                case 2 -> VUData.high(getMaxVU());
                case 3 -> VUData.low(getMaxVU());
                case 4 -> progress;
                case 5 -> maxProgress;
                case 6 -> lit ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // The server reads live values. Clients use SimpleContainerData.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, ((MachineBlock) state.getBlock()).getMachineType());
    }

    private MachineBlockEntity(BlockPos pos, BlockState state, MachineType type) {
        super(Registration.MACHINE_BLOCK_ENTITY.get(), pos, state, new VUStorage(type.getCapacity(),
                VoltageTier.LV, VoltageTier.LV, type.canReceive(), type.canExtract()));
        this.type = type;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MachineBlockEntity machine) {
        if (!level.isClientSide) {
            machine.serverTick(level, pos, state);
        }
    }

    private void serverTick(Level level, BlockPos pos, BlockState state) {
        boolean oldLit = lit;
        if (type.isGenerator()) {
            tickGenerator(level);
        } else if (type.isBatBox()) {
            tickBatBox();
        } else {
            tickMachine(level);
        }
        if (oldLit != lit) {
            level.setBlock(pos, state.setValue(MachineBlock.LIT, lit), 3);
        }
        setChanged();
    }

    private void tickGenerator(Level level) {
        chargeBattery(items.get(BATTERY_SLOT));
        if (burnTime <= 0 && getStoredVU() < getMaxVU()) {
            ItemStack fuel = items.get(FUEL_SLOT);
            Integer fuelValue = AbstractFurnaceBlockEntity.getFuel().get(fuel.getItem());
            if (!fuel.isEmpty() && fuelValue != null && fuelValue > 0) {
                fuel.shrink(1);
                burnTime = fuelValue;
                maxBurnTime = fuelValue;
            }
        }
        if (burnTime > 0 && getStoredVU() < getMaxVU()) {
            int produced = Math.min(10, getMaxVU() - getStoredVU());
            setStoredVU(getStoredVU() + produced);
            burnTime--;
            lit = true;
        } else {
            lit = false;
        }
    }

    private void tickBatBox() {
        // Top slot charges a battery from the BatBox; bottom slot discharges one into it.
        chargeBattery(items.get(0));
        dischargeBattery(items.get(1));
        lit = getStoredVU() > 0;
    }

    private void tickMachine(Level level) {
        dischargeBattery(items.get(DISCHARGE_SLOT));
        CurrentRecipe recipe = findRecipe(level);
        if (recipe == null) {
            progress = 0;
            maxProgress = 0;
            lit = false;
            return;
        }
        maxProgress = recipe.time;
        ItemStack result = recipe.result.copy();
        if (!canOutput(result) || getStoredVU() < recipe.energy) {
            lit = false;
            return;
        }
        int extracted = vuStorage.consumeVU(recipe.energy);
        if (extracted != recipe.energy) {
            lit = false;
            return;
        }
        progress++;
        lit = true;
        if (progress >= recipe.time) {
            outputResult(result);
            items.get(INPUT_SLOT).shrink(recipe.inputCount);
            progress = 0;
        }
    }

    private CurrentRecipe findRecipe(Level level) {
        if (type == MachineType.ELECTRIC_FURNACE) {
            for (SmeltingRecipe recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING)) {
                if (recipe.matches(this, level)) {
                    return new CurrentRecipe(recipe.getResultItem(level.registryAccess()), 1, 3, 100);
                }
            }
            return null;
        }
        if (!type.hasCustomRecipe()) {
            return null;
        }
        RecipeType<MachineRecipe> recipeType = getCustomRecipeType();
        for (MachineRecipe recipe : level.getRecipeManager().getAllRecipesFor(recipeType)) {
            if (recipe.matches(this, level)) {
                return new CurrentRecipe(recipe.getOutput(), recipe.getInputCount(),
                        recipe.getEnergyPerTick(), recipe.getProcessTime());
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private RecipeType<MachineRecipe> getCustomRecipeType() {
        return switch (type) {
            case MACERATOR -> (RecipeType<MachineRecipe>) Registration.MACERATOR_RECIPE_TYPE.get();
            case EXTRACTOR -> (RecipeType<MachineRecipe>) Registration.EXTRACTOR_RECIPE_TYPE.get();
            case COMPRESSOR -> (RecipeType<MachineRecipe>) Registration.COMPRESSOR_RECIPE_TYPE.get();
            default -> throw new IllegalStateException("No custom recipe type for " + type);
        };
    }

    private boolean canOutput(ItemStack result) {
        if (result.isEmpty()) {
            return false;
        }
        ItemStack current = items.get(OUTPUT_SLOT);
        if (current.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameTags(current, result)
                && current.getCount() + result.getCount() <= Math.min(current.getMaxStackSize(), getMaxStackSize());
    }

    private void outputResult(ItemStack result) {
        ItemStack current = items.get(OUTPUT_SLOT);
        if (current.isEmpty()) {
            items.set(OUTPUT_SLOT, result.copy());
        } else {
            current.grow(result.getCount());
        }
        setChanged();
    }

    private void chargeBattery(ItemStack stack) {
        if (!(stack.getItem() instanceof BatteryItem) || stack.isEmpty()) {
            return;
        }
        int accepted = BatteryItem.receiveVU(stack, Math.min(32, getStoredVU()), true);
        if (accepted <= 0) {
            return;
        }
        int extracted = vuStorage.extractVU(VoltageTier.LV, accepted, false);
        if (extracted > 0) {
            BatteryItem.receiveVU(stack, extracted, false);
        }
    }

    private void dischargeBattery(ItemStack stack) {
        if (!(stack.getItem() instanceof BatteryItem) || stack.isEmpty()) {
            return;
        }
        int available = BatteryItem.extractVU(stack, 32, true);
        if (available <= 0) {
            return;
        }
        int accepted = vuStorage.receiveVU(VoltageTier.LV, available, true);
        if (accepted <= 0) {
            return;
        }
        int extracted = BatteryItem.extractVU(stack, accepted, false);
        if (extracted > 0) {
            vuStorage.receiveVU(VoltageTier.LV, extracted, false);
        }
    }

    public void dropContents(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return;
        }
        for (int slot = 0; slot < items.size(); slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty()) {
                Block.popResource(level, pos, stack.copy());
                items.set(slot, ItemStack.EMPTY);
            }
        }
    }

    public MachineType getMachineType() {
        return type;
    }

    @Override
    protected boolean canReceiveFrom(Direction side) {
        if (type.isBatBox()) {
            Direction outputFace = getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
            return side != outputFace && super.canReceiveFrom(side);
        }
        return super.canReceiveFrom(side);
    }

    @Override
    protected boolean canExtractFrom(Direction side) {
        if (type.isBatBox()) {
            Direction outputFace = getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
            return side == outputFace && super.canExtractFrom(side);
        }
        return super.canExtractFrom(side);
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public boolean isLit() {
        return lit;
    }

    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(getBlockPos().getX() + 0.5, getBlockPos().getY() + 0.5,
                getBlockPos().getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        for (int slot = 0; slot < items.size(); slot++) {
            items.set(slot, ItemStack.EMPTY);
        }
        setChanged();
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        for (int slot = 0; slot < items.size(); slot++) {
            items.set(slot, ItemStack.EMPTY);
        }
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag itemTag = list.getCompound(i);
            int slot = itemTag.getByte("Slot") & 0xFF;
            if (slot < items.size()) {
                items.set(slot, ItemStack.of(itemTag));
            }
        }
        progress = tag.getInt("Progress");
        maxProgress = tag.getInt("MaxProgress");
        burnTime = tag.getInt("BurnTime");
        maxBurnTime = tag.getInt("MaxBurnTime");
        lit = tag.getBoolean("Lit");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (int slot = 0; slot < items.size(); slot++) {
            if (!items.get(slot).isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putByte("Slot", (byte) slot);
                items.get(slot).save(itemTag);
                list.add(itemTag);
            }
        }
        tag.put("Items", list);
        tag.putInt("Progress", progress);
        tag.putInt("MaxProgress", maxProgress);
        tag.putInt("BurnTime", burnTime);
        tag.putInt("MaxBurnTime", maxBurnTime);
        tag.putBoolean("Lit", lit);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        load(tag);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private record CurrentRecipe(ItemStack result, int inputCount, int energy, int time) {
    }
}
