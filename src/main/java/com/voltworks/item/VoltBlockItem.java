package com.voltworks.item;

import com.voltworks.block.CableBlock;
import com.voltworks.block.MachineBlock;
import com.voltworks.machine.MachineType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class VoltBlockItem extends BlockItem {
    public VoltBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (getBlock() instanceof MachineBlock machineBlock) {
            MachineType type = machineBlock.getMachineType();
            tooltip.add(Component.translatable("tooltip.voltworks.capacity", type.getCapacity()));
            tooltip.add(Component.translatable("tooltip.voltworks.tier", "LV", 32));
        } else if (getBlock() instanceof CableBlock) {
            tooltip.add(Component.translatable("tooltip.voltworks.tier", "LV", 32));
        }
    }
}
