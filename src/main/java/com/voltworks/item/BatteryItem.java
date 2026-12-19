package com.voltworks.item;

import com.voltworks.energy.IVUStorage;
import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;
import com.voltworks.energy.VUCapability;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class BatteryItem extends Item {
    public static final int CAPACITY = 10_000;
    private static final String TAG = "StoredVU";

    public BatteryItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static int getStoredVU(ItemStack stack) {
        return stack.hasTag() ? stack.getOrCreateTag().getInt(TAG) : 0;
    }

    public static void setStoredVU(ItemStack stack, int value) {
        stack.getOrCreateTag().putInt(TAG, Math.max(0, Math.min(CAPACITY, value)));
    }

    public static int receiveVU(ItemStack stack, int amount, boolean simulate) {
        return receiveVU(stack, amount, simulate, VoltageTier.LV);
    }

    public static int receiveVU(ItemStack stack, int amount, boolean simulate, VoltageTier sourceTier) {
        VUStorage storage = storageFor(stack);
        int received = storage.receiveVU(sourceTier, amount, simulate);
        if (!simulate) {
            setStoredVU(stack, storage.getStoredVU());
        }
        return received;
    }

    public static int extractVU(ItemStack stack, int amount, boolean simulate) {
        return extractVU(stack, amount, simulate, VoltageTier.LV);
    }

    public static int extractVU(ItemStack stack, int amount, boolean simulate, VoltageTier requestedTier) {
        VUStorage storage = storageFor(stack);
        int extracted = storage.extractVU(requestedTier, amount, simulate);
        if (!simulate) {
            setStoredVU(stack, storage.getStoredVU());
        }
        return extracted;
    }

    private static VUStorage storageFor(ItemStack stack) {
        VUStorage storage = new VUStorage(CAPACITY);
        storage.setStoredVU(getStoredVU(stack));
        return storage;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new BatteryCapability(stack);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getStoredVU(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float ratio = (float) getStoredVU(stack) / CAPACITY;
        return ratio < 0.25F ? 0xD94B3D : ratio < 0.6F ? 0xE0A32E : 0x55C77A;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.voltworks.vu", getStoredVU(stack), CAPACITY));
        tooltip.add(Component.translatable("tooltip.voltworks.tier", VoltageTier.LV.getDisplayName(),
                VoltageTier.LV.getMaxPacketVU()));
    }

    private static final class BatteryCapability implements ICapabilityProvider, IVUStorage {
        private final ItemStack stack;
        private final LazyOptional<IVUStorage> optional = LazyOptional.of(() -> this);

        private BatteryCapability(ItemStack stack) {
            this.stack = stack;
        }

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            return capability == VUCapability.VU_STORAGE ? optional.cast() : LazyOptional.empty();
        }

        @Override
        public int getStoredVU() {
            return BatteryItem.getStoredVU(stack);
        }

        @Override
        public int getMaxVU() {
            return CAPACITY;
        }

        @Override
        public VoltageTier getMaxInputTier() {
            return VoltageTier.LV;
        }

        @Override
        public VoltageTier getMaxOutputTier() {
            return VoltageTier.LV;
        }

        @Override
        public boolean canReceive() {
            return true;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public int receiveVU(VoltageTier sourceTier, int maxReceive, boolean simulate) {
            // Read through the live item NBT on every call: a cached storage
            // snapshot would go stale as soon as the stack charge changes
            // outside this capability (charging helpers, other mods, packets).
            return BatteryItem.receiveVU(stack, maxReceive, simulate, sourceTier);
        }

        @Override
        public int extractVU(VoltageTier requestedTier, int maxExtract, boolean simulate) {
            return BatteryItem.extractVU(stack, maxExtract, simulate, requestedTier);
        }
    }
}
