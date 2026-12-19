package com.voltworks.menu;

import com.voltworks.block.MachineBlock;
import com.voltworks.energy.VUData;
import com.voltworks.machine.MachineBlockEntity;
import com.voltworks.machine.MachineType;
import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerData;
import com.voltworks.item.BatteryItem;

public class MachineMenu extends AbstractContainerMenu {
    private final MachineType type;
    private final Container container;
    private final ContainerData data;
    private final int machineSlotCount;

    public MachineMenu(int id, Inventory playerInventory, MachineBlockEntity blockEntity) {
        this(id, playerInventory, blockEntity.getMachineType(), blockEntity, blockEntity.getContainerData());
    }

    private MachineMenu(int id, Inventory playerInventory, MachineType type, Container container, ContainerData data) {
        super(Registration.MACHINE_MENU.get(), id);
        this.type = type;
        this.container = container;
        this.data = data;
        checkContainerSize(container, type.getSlotCount());
        checkContainerDataCount(data, MachineBlockEntity.DATA_COUNT);
        addDataSlots(data);
        this.machineSlotCount = type.getMachineSlots() + type.getUpgradeSlots();
        addMachineSlots();
        addPlayerSlots(playerInventory);
    }

    public static MachineMenu createClient(int id, Inventory playerInventory, FriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        MachineType type = playerInventory.player.level().getBlockState(pos).getBlock() instanceof MachineBlock block
                ? block.getMachineType() : MachineType.ELECTRIC_FURNACE;
        return new MachineMenu(id, playerInventory, type, new SimpleContainer(type.getSlotCount()),
                new SimpleContainerData(MachineBlockEntity.DATA_COUNT));
    }

    private void addMachineSlots() {
        if (type.isBatteryBox()) {
            // Top slot charges a battery; bottom slot discharges one into the box.
            addSlot(new MachineSlot(container, 0, 26, 35, 0));
            addSlot(new MachineSlot(container, 1, 26, 62, 1));
        } else if (type.isGenerator()) {
            addSlot(new MachineSlot(container, 0, 26, 35, 0));
            addSlot(new MachineSlot(container, 1, 116, 35, 1));
        } else if (type.isBoiler()) {
            // Fuel only: water and steam live in tanks, not item slots.
            addSlot(new MachineSlot(container, 0, 26, 35, 0));
        } else if (type.getMachineSlots() == 3) {
            addSlot(new MachineSlot(container, 0, 26, 35, 0));
            addSlot(new MachineSlot(container, 1, 116, 35, 1));
            addSlot(new MachineSlot(container, 2, 71, 62, 2));
        }
        // Two upgrade slots on every LV type; the MFE carries a2x2 grid.
        int start = type.getUpgradeSlotStart();
        if (type.getUpgradeSlots() == 4) {
            addSlot(new MachineSlot(container, start, 134, 35, start));
            addSlot(new MachineSlot(container, start + 1, 152, 35, start + 1));
            addSlot(new MachineSlot(container, start + 2, 134, 62, start + 2));
            addSlot(new MachineSlot(container, start + 3, 152, 62, start + 3));
        } else if (type.getUpgradeSlots() == 2) {
            addSlot(new MachineSlot(container, start, 152, 35, start));
            addSlot(new MachineSlot(container, start + 1, 152, 62, start + 1));
        }
    }

    /** Server-side GUI button: cycles the furnace smelting mode. */
    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId == 0 && type.hasBatch() && container instanceof MachineBlockEntity machine) {
            machine.cycleBatchMode();
            return true;
        }
        if (buttonId == 1 && type.hasFormMode() && container instanceof MachineBlockEntity machine) {
            machine.cycleFormMode();
            return true;
        }
        return super.clickMenuButton(player, buttonId);
    }

    public int getBatchMode() {
        return data.get(7);
    }

    /** Container-data ordinal of the Metal Former Plate/Wire/Rod mode. */
    public int getFormMode() {
        return data.get(8);
    }

    /** Fluid tanks exposed by the machine (0 on dry machines). */
    public int getTankCount() {
        return type.getTankCount();
    }

    /** Registry id of the fluid in tank {@code index} (0 = empty). */
    public int getTankFluidId(int index) {
        return data.get(9 + index * 2);
    }

    /** Millibuckets in tank {@code index}. */
    public int getTankAmount(int index) {
        return data.get(10 + index * 2);
    }

    /** Static capacity of tank {@code index}. */
    public int getTankCapacity(int index) {
        return type.getTankCapacity(index);
    }

    /** Multiblock structure error code:0 formed, otherwise the GUI shows why. */
    public int getStructureError() {
        return data.get(15);
    }

    private void addPlayerSlots(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < machineSlotCount) {
            if (!moveItemStackTo(stack, machineSlotCount, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, machineSlotCount, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    public int getStoredVU() {
        return VUData.combine(data.get(0), data.get(1));
    }

    public int getMaxVU() {
        return VUData.combine(data.get(2), data.get(3));
    }

    public int getProgress() {
        return data.get(4);
    }

    public int getMaxProgress() {
        return data.get(5);
    }

    public boolean isLit() {
        return data.get(6) != 0;
    }

    public MachineType getMachineType() {
        return type;
    }

    private final class MachineSlot extends Slot {
        private final int machineIndex;

        private MachineSlot(Container container, int index, int x, int y, int machineIndex) {
            super(container, index, x, y);
            this.machineIndex = machineIndex;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (type.isUpgradeSlot(machineIndex)) {
                return stack.getItem() instanceof com.voltworks.item.UpgradeItem;
            }
            if (type.isBatteryBox() || (type.isGenerator() && machineIndex == 1) || machineIndex == 2) {
                if ((type == MachineType.ELECTRIC_BLAST_FURNACE
                        || type == MachineType.INDUSTRIAL_BLAST_FURNACE) && machineIndex == 2) {
                    // The blast furnace feeds its auxiliary ingredient
                    // (coal dust) through the discharge slot.
                    return true;
                }
                // Battery and discharge slots accept any chargeable VU item.
                return stack.getCapability(com.voltworks.energy.VUCapability.VU_STORAGE, null).isPresent();
            }
            if (!type.isGenerator() && machineIndex == 1) {
                return false;
            }
            return true;
        }
    }
}
