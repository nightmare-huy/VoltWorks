package com.voltworks.machine;

import com.voltworks.block.MachineBlock;
import com.voltworks.energy.IVUStorage;
import com.voltworks.energy.SideMode;
import com.voltworks.energy.VUData;
import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;
import com.voltworks.energy.VUCapability;
import com.voltworks.item.UpgradeItem;
import com.voltworks.recipe.MachineRecipe;
import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.inventory.ContainerData;
import net.minecraftforge.common.util.LazyOptional;

import java.util.EnumMap;
import java.util.Map;


public final class MachineBlockEntity extends com.voltworks.block.entity.VoltBlockEntity implements Container {
    public static final int DATA_COUNT = 9;
    private static final int FUEL_SLOT = 0;
    private static final int BATTERY_SLOT = 1;
    private static final int INPUT_SLOT = 0;
    private static final int OUTPUT_SLOT = 1;
    private static final int DISCHARGE_SLOT = 2;
    /** Upgrade slots shared by every machine type. */
    public static final int UPGRADE_SLOT_1 = 3;
    public static final int UPGRADE_SLOT_2 = 4;

    private final MachineType type;
    private final NonNullList<ItemStack> items;
    private final EnumMap<Direction, SideMode> sideModes = new EnumMap<>(Direction.class);
    private int progress;
    private int maxProgress;
    private FormMode formMode = FormMode.PLATE;
    private int burnTime;
    private int maxBurnTime;
    private boolean lit;
    private Direction outputFace;
    private boolean autoEject;
    private boolean suspended;
    private int batchMode;
    private int batchDemand;
    private int batchPaid;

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
                case 7 -> batchMode;
                case 8 -> formMode.ordinal();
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
                type.getInputTier(), type.getOutputTier(), type.canReceive(), type.canExtract()));
        this.type = type;
        this.items = NonNullList.withSize(type.getSlotCount(), ItemStack.EMPTY);
        this.outputFace = state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                : Direction.NORTH;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MachineBlockEntity machine) {
        if (!level.isClientSide) {
            machine.serverTick(level, pos, state);
        }
    }

    private void serverTick(Level level, BlockPos pos, BlockState state) {
        if (suspended) {
            if (lit) {
                lit = false;
                level.setBlock(pos, state.setValue(MachineBlock.LIT, false), 3);
            }
            return;
        }
        boolean oldLit = lit;
        if (type.isGenerator()) {
            tickGenerator(level);
        } else if (type.isBatteryBox()) {
            tickBatBox();
        } else {
            tickMachine(level);
            autoEjectItems(level);
        }
        if (oldLit != lit) {
            level.setBlock(pos, state.setValue(MachineBlock.LIT, lit), 3);
        }
        emitWorkParticles(level, pos, state);
        setChanged();
    }

    /** Smoke from the generator, sparks from the macerator, steam from the extractor. */
    private void emitWorkParticles(Level level, BlockPos pos, BlockState state) {
        MachineType kind = switch (type) {
            case MV_MACERATOR -> MachineType.MACERATOR;
            case MV_EXTRACTOR -> MachineType.EXTRACTOR;
            default -> type;
        };
        if (!lit || level.random.nextInt(kind == MachineType.MACERATOR ? 4 : 7) != 0) {
            return;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        switch (kind) {
            case GENERATOR -> serverLevel.sendParticles(ParticleTypes.SMOKE,
                    pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 1, 0.05, 0.0, 0.05, 0.01);
            case MACERATOR -> {
                Direction front = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
                BlockPos face = pos.relative(front);
                serverLevel.sendParticles(ParticleTypes.CRIT,
                        face.getX() + 0.5, face.getY() + 0.6, face.getZ() + 0.5, 2, 0.05, 0.05, 0.05, 0.02);
            }
            case EXTRACTOR -> serverLevel.sendParticles(ParticleTypes.CLOUD,
                    pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 1, 0.08, 0.0, 0.08, 0.01);
            default -> {
            }
        }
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
            resetBatch();
            lit = false;
            return;
        }
        int overclockers = upgradeCount(UpgradeItem.Kind.OVERCLOCKER);
        int energy = UpgradeEffects.effectiveEnergy(recipe.energy, overclockers);
        int time = UpgradeEffects.effectiveTime(recipe.time, overclockers);
        int speed = type.getSpeed();
        if (speed > 1) {
            // MV machines drain four times the VU per tick at a quarter
            // of the LV duration: same total cost, four times the rate.
            energy *= speed;
            time = Math.max(1, time / speed);
        }
        if (type.hasBatch() && BatchSmelting.isBatch(batchMode)) {
            tickBatch(recipe, energy, time);
            return;
        }
        maxProgress = time;
        ItemStack result = recipe.result.copy();
        if (!canOutput(result) || getStoredVU() < energy) {
            lit = false;
            return;
        }
        int extracted = vuStorage.consumeVU(energy);
        if (extracted != energy) {
            lit = false;
            return;
        }
        progress++;
        lit = true;
        if (progress >= time) {
            outputResult(result);
            items.get(INPUT_SLOT).shrink(recipe.inputCount);
            if (recipe.second) {
                items.get(2).shrink(1);
            }
            progress = 0;
        }
    }

    /**
     * Batch cycle: pays for the whole batch over {@code time} ticks at
     * {@code demand * energy} VU per tick (bounded by the LV packet). When the
     * buffer runs dry the cycle stalls; on completion only the items covered
     * by the paid VU are smelted and the remainder is refunded.
     */
    private void tickBatch(CurrentRecipe recipe, int energy, int time) {
        if (batchDemand <= 0) {
            batchDemand = BatchSmelting.demand(BatchSmelting.sizeOf(batchMode),
                    items.get(INPUT_SLOT).getCount(), outputSpaceUnits(recipe.result));
            if (batchDemand == 0) {
                resetBatch();
                lit = false;
                return;
            }
        }
        int perItemCost = time * energy;
        int cycleCost = batchDemand * perItemCost;
        int rate = batchDemand * energy;
        int due = cycleCost - batchPaid;
        int paid = vuStorage.consumeVU(Math.min(due, rate));
        if (paid <= 0) {
            lit = false;
            return;
        }
        batchPaid += paid;
        progress++;
        lit = true;
        maxProgress = time;
        if (progress < time) {
            return;
        }
        int funded = Math.min(batchDemand, BatchSmelting.funded(batchPaid, perItemCost));
        int refund = BatchSmelting.refund(batchPaid, funded, perItemCost);
        if (refund > 0) {
            vuStorage.setStoredVU(getStoredVU() + refund);
        }
        if (funded > 0) {
            ItemStack result = recipe.result.copy();
            result.setCount(recipe.result.getCount() * funded);
            if (canOutput(result)) {
                outputResult(result);
                items.get(INPUT_SLOT).shrink(funded);
            }
        }
        resetBatch();
    }

    private void resetBatch() {
        batchDemand = 0;
        batchPaid = 0;
    }

    /** How many more result units fit into the output slot. */
    private int outputSpaceUnits(ItemStack result) {
        int unit = Math.max(1, result.getCount());
        ItemStack output = items.get(OUTPUT_SLOT);
        if (output.isEmpty()) {
            return getMaxStackSize() / unit;
        }
        if (!ItemStack.isSameItemSameTags(output, result)) {
            return 0;
        }
        int free = Math.min(output.getMaxStackSize(), getMaxStackSize()) - output.getCount();
        return Math.max(0, free / unit);
    }

    private CurrentRecipe findRecipe(Level level) {
        if (type == MachineType.ELECTRIC_FURNACE || type == MachineType.MV_ELECTRIC_FURNACE) {
            for (SmeltingRecipe recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING)) {
                if (recipe.matches(this, level)) {
                    return new CurrentRecipe(recipe.getResultItem(level.registryAccess()), 1, 3, 100, false);
                }
            }
            return null;
        }
        if (!type.hasCustomRecipe()) {
            return null;
        }
        RecipeType<MachineRecipe> recipeType = getCustomRecipeType();
        String requiredMode = type.hasFormMode() ? formMode.key : null;
        for (MachineRecipe recipe : level.getRecipeManager().getAllRecipesFor(recipeType)) {
            if (requiredMode != null && !requiredMode.equals(recipe.getMode())) {
                continue;
            }
            if (recipe.matches(this, level)) {
                return new CurrentRecipe(recipe.getOutput(), recipe.getInputCount(),
                        recipe.getEnergyPerTick(), recipe.getProcessTime(), recipe.getInput2() != null);
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private RecipeType<MachineRecipe> getCustomRecipeType() {
        return switch (type) {
            case MACERATOR, MV_MACERATOR -> (RecipeType<MachineRecipe>) Registration.MACERATOR_RECIPE_TYPE.get();
            case EXTRACTOR, MV_EXTRACTOR -> (RecipeType<MachineRecipe>) Registration.EXTRACTOR_RECIPE_TYPE.get();
            case COMPRESSOR, MV_COMPRESSOR -> (RecipeType<MachineRecipe>) Registration.COMPRESSOR_RECIPE_TYPE.get();
            case ELECTRIC_BLAST_FURNACE -> (RecipeType<MachineRecipe>) Registration.BLAST_FURNACE_RECIPE_TYPE.get();
            case METAL_FORMER -> (RecipeType<MachineRecipe>) Registration.METAL_FORMER_RECIPE_TYPE.get();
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

    /** Pushes finished items into an adjacent chest/hopper when enabled. */
    private void autoEjectItems(Level level) {
        if (!autoEject || type.isGenerator() || type.isBatteryBox()) {
            return;
        }
        ItemStack output = items.get(OUTPUT_SLOT);
        if (output.isEmpty()) {
            return;
        }
        for (Direction direction : Direction.values()) {
            BlockEntity neighbour = level.getBlockEntity(worldPosition.relative(direction));
            if (!(neighbour instanceof Container container) || neighbour instanceof MachineBlockEntity) {
                continue;
            }
            ItemStack probe = output.copy();
            ItemStack leftover = HopperBlockEntity.addItem(this, container, probe, direction);
            int moved = probe.getCount() - leftover.getCount();
            if (moved > 0) {
                output.shrink(moved);
                setChanged();
            }
            if (output.isEmpty()) {
                return;
            }
        }
    }

    private void chargeBattery(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        LazyOptional<IVUStorage> capability = stack.getCapability(VUCapability.VU_STORAGE, null);
        if (!capability.isPresent()) {
            return;
        }
        IVUStorage storage = capability.orElseThrow(() -> new IllegalStateException("Empty VU capability"));
        int accepted = storage.receiveVU(VoltageTier.LV, Math.min(32, getStoredVU()), true);
        if (accepted <= 0) {
            return;
        }
        int extracted = vuStorage.extractVU(VoltageTier.LV, accepted, false);
        if (extracted > 0) {
            storage.receiveVU(VoltageTier.LV, extracted, false);
        }
    }

    private void dischargeBattery(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        LazyOptional<IVUStorage> capability = stack.getCapability(VUCapability.VU_STORAGE, null);
        if (!capability.isPresent()) {
            return;
        }
        IVUStorage storage = capability.orElseThrow(() -> new IllegalStateException("Empty VU capability"));
        int available = storage.extractVU(VoltageTier.LV, 32, true);
        if (available <= 0) {
            return;
        }
        int accepted = vuStorage.receiveVU(VoltageTier.LV, available, true);
        if (accepted <= 0) {
            return;
        }
        int extracted = storage.extractVU(VoltageTier.LV, accepted, false);
        if (extracted > 0) {
            vuStorage.receiveVU(VoltageTier.LV, extracted, false);
        }
    }

    // ------------------------------------------------------------------
    // Side configuration, auto-eject, suspend and batch mode (wrench/GUI)
    // ------------------------------------------------------------------

    /** Effective mode of a face, including type defaults. */
    public SideMode getSideMode(Direction side) {
        if (type.isBatteryBox()) {
            return side == outputFace ? SideMode.OUTPUT : SideMode.INPUT;
        }
        SideMode stored = sideModes.get(side);
        if (stored != null) {
            return stored;
        }
        return type.isGenerator() ? SideMode.OUTPUT : SideMode.INPUT;
    }

    public void setSideMode(Direction side, SideMode mode) {
        sideModes.put(side, mode);
        setChanged();
    }

    /** Wrench cycle on one face; returns the new mode. */
    public SideMode cycleSideMode(Direction side) {
        SideMode next = getSideMode(side).next();
        setSideMode(side, next);
        return next;
    }

    /** Moves the single BatBox output port to {@code side}. */
    public void setOutputFace(Direction side) {
        if (type.isBatteryBox()) {
            outputFace = side;
            setChanged();
        }
    }

    public Direction getOutputFace() {
        return outputFace;
    }

    public boolean isAutoEject() {
        return autoEject;
    }

    public boolean toggleAutoEject() {
        autoEject = !autoEject;
        setChanged();
        return autoEject;
    }

    public boolean isSuspended() {
        return suspended;
    }

    public boolean setSuspended(boolean value) {
        suspended = value;
        setChanged();
        return suspended;
    }

    public int getBatchMode() {
        return batchMode;
    }

    /** GUI button: cycles Single -> 8 -> 16 -> 64 -> Single (furnace only). */
    public int cycleBatchMode() {
        if (type.hasBatch()) {
            batchMode = BatchSmelting.nextMode(batchMode);
            resetBatch();
            progress = 0;
            setChanged();
        }
        return batchMode;
    }

    /** Current Metal Former output mode (Plate/Wire/Rod). */
    public FormMode getFormMode() {
        return formMode;
    }

    /** Cycles the Metal Former output mode from the GUI button. */
    public void cycleFormMode() {
        formMode = formMode.next();
        setChanged();
    }

    /** Number of installed upgrades of one kind. */
    public int upgradeCount(UpgradeItem.Kind kind) {
        int count = 0;
        for (int slot = type.getUpgradeSlotStart();
             slot < type.getUpgradeSlotStart() + type.getUpgradeSlots(); slot++) {
            ItemStack stack = items.get(slot);
            if (stack.getItem() instanceof UpgradeItem upgrade && upgrade.getKind() == kind) {
                count++;
            }
        }
        return count;
    }

    /** Recomputes buffer capacity from installed Energy Storage upgrades. */
    private void refreshUpgradeCapacity() {
        int bonus = UpgradeEffects.capacityBonus(upgradeCount(UpgradeItem.Kind.ENERGY));
        vuStorage.setCapacity(type.getCapacity() + bonus);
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
        return getSideMode(side).accepts() && super.canReceiveFrom(side);
    }

    @Override
    protected boolean canExtractFrom(Direction side) {
        return getSideMode(side).provides() && super.canExtractFrom(side);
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
        return items.size();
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
            if (type.isUpgradeSlot(slot)) {
                refreshUpgradeCapacity();
            }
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
        if (type.isUpgradeSlot(slot)) {
            refreshUpgradeCapacity();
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
        refreshUpgradeCapacity();
        setChanged();
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        formMode = FormMode.byName(tag.getString("FormMode"));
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
        autoEject = tag.getBoolean("AutoEject");
        suspended = tag.getBoolean("Suspended");
        batchMode = tag.getInt("BatchMode");
        batchDemand = tag.getInt("BatchDemand");
        batchPaid = tag.getInt("BatchPaid");
        if (tag.contains("OutputFace")) {
            outputFace = Direction.from3DDataValue(tag.getByte("OutputFace"));
        }
        sideModes.clear();
        CompoundTag modes = tag.getCompound("SideModes");
        for (Direction direction : Direction.values()) {
            if (modes.contains(direction.getName())) {
                SideMode mode = SideMode.values()[modes.getByte(direction.getName())];
                sideModes.put(direction, mode);
            }
        }
        refreshUpgradeCapacity();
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
        tag.putString("FormMode", formMode.name());
        tag.putInt("MaxProgress", maxProgress);
        tag.putInt("BurnTime", burnTime);
        tag.putInt("MaxBurnTime", maxBurnTime);
        tag.putBoolean("Lit", lit);
        tag.putBoolean("AutoEject", autoEject);
        tag.putBoolean("Suspended", suspended);
        tag.putInt("BatchMode", batchMode);
        tag.putInt("BatchDemand", batchDemand);
        tag.putInt("BatchPaid", batchPaid);
        tag.putByte("OutputFace", (byte) outputFace.get3DDataValue());
        CompoundTag modes = new CompoundTag();
        for (Map.Entry<Direction, SideMode> entry : sideModes.entrySet()) {
            modes.putByte(entry.getKey().getName(), (byte) entry.getValue().ordinal());
        }
        tag.put("SideModes", modes);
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

    private record CurrentRecipe(ItemStack result, int inputCount, int energy, int time, boolean second) {
    }
}
