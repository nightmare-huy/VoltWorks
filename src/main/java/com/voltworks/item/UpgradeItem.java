package com.voltworks.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Machine upgrade modules. Two slots per machine; effects stack (see
 * {@link com.voltworks.machine.UpgradeEffects}).
 */
public final class UpgradeItem extends Item {
    public enum Kind {
        OVERCLOCKER,
        ENERGY
    }

    private final Kind kind;

    public UpgradeItem(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind getKind() {
        return kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(kind == Kind.OVERCLOCKER
                ? "tooltip.voltworks.upgrade_overclocker" : "tooltip.voltworks.upgrade_energy"));
    }
}
