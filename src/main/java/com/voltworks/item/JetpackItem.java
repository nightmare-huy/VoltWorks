package com.voltworks.item;

import com.voltworks.energy.VoltageTier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Electric Jetpack: a chest-slot thruster. Right-clicking in the air spends
 * charge for a vertical boost; once the buffer runs dry mid-flight the
 * wearer simply falls.
 */
public final class JetpackItem extends ArmorItem {
    public static final int CAPACITY = 100_000;
    /** Charge one boost costs. */
    public static final int BOOST_COST = 500;
    /** Ticks between boosts so a held click cannot spam the server. */
    public static final int BOOST_COOLDOWN = 8;

    public JetpackItem(Properties properties) {
        super(ArmorMaterials.IRON, Type.CHESTPLATE, properties);
    }

    public int getCharge(ItemStack stack) {
        return VUItemCharge.get(stack, CAPACITY);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return VUItemCharge.capability(stack, CAPACITY);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getCharge(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float ratio = (float) getCharge(stack) / CAPACITY;
        return ratio < 0.25F ? 0xD94B3D : ratio < 0.6F ? 0xE0A32E : 0x55C77A;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.voltworks.vu", getCharge(stack), CAPACITY));
        tooltip.add(Component.translatable("tooltip.voltworks.tier", VoltageTier.LV.getDisplayName(),
                VoltageTier.LV.getMaxPacketVU()));
        tooltip.add(Component.translatable("tooltip.voltworks.jetpack"));
    }
}
