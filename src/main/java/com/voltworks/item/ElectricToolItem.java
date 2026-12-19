package com.voltworks.item;

import com.voltworks.energy.VoltageTier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Base class for VU-powered electric tools: they spend charge instead of
 * durability, show a charge bar and expose the VU capability.
 */
public abstract class ElectricToolItem extends Item {
    private final int capacity;

    protected ElectricToolItem(Properties properties, int capacity) {
        super(properties.stacksTo(1));
        this.capacity = capacity;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getCharge(ItemStack stack) {
        return VUItemCharge.get(stack, capacity);
    }

    public boolean hasCharge(ItemStack stack) {
        return getCharge(stack) > 0;
    }

    /** Spends charge; returns the amount actually spent. */
    public int spendCharge(ItemStack stack, int amount) {
        return VUItemCharge.extract(stack, amount, false);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return VUItemCharge.capability(stack, capacity);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getCharge(stack) / capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float ratio = (float) getCharge(stack) / capacity;
        return ratio < 0.25F ? 0xD94B3D : ratio < 0.6F ? 0xE0A32E : 0x55C77A;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.voltworks.vu", getCharge(stack), capacity));
        tooltip.add(Component.translatable("tooltip.voltworks.tier", VoltageTier.LV.getDisplayName(),
                VoltageTier.LV.getMaxPacketVU()));
        appendModeTooltip(stack, tooltip);
    }

    /** Extra tooltip line for tools with selectable modes. */
    protected void appendModeTooltip(ItemStack stack, List<Component> tooltip) {
    }
}
