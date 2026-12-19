package com.voltworks.item;

import com.voltworks.energy.IVUStorage;
import com.voltworks.energy.VoltageTier;
import com.voltworks.energy.VUCapability;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

/**
 * Charge helpers for VU-powered items (tools, batteries, BatPack). The
 * charge lives in the stack NBT and is exposed to machines through the
 * native VU capability, so any charger slot accepts any electric item.
 */
public final class VUItemCharge {
    private static final String TAG = "StoredVU";

    private VUItemCharge() {
    }

    public static int get(ItemStack stack, int capacity) {
        if (stack.isEmpty() || !stack.hasTag()) {
            return 0;
        }
        return Math.max(0, Math.min(capacity, stack.getOrCreateTag().getInt(TAG)));
    }

    public static void set(ItemStack stack, int capacity, int value) {
        stack.getOrCreateTag().putInt(TAG, Math.max(0, Math.min(capacity, value)));
    }

    /** Adds charge up to {@code capacity}; returns the accepted amount. */
    public static int receive(ItemStack stack, int capacity, int amount, boolean simulate) {
        if (amount <= 0) {
            return 0;
        }
        int stored = get(stack, capacity);
        int accepted = Math.min(amount, capacity - stored);
        if (!simulate && accepted > 0) {
            set(stack, capacity, stored + accepted);
        }
        return accepted;
    }

    /** Removes charge; returns the extracted amount. */
    public static int extract(ItemStack stack, int amount, boolean simulate) {
        if (amount <= 0 || stack.isEmpty() || !stack.hasTag()) {
            return 0;
        }
        CompoundTag tag = stack.getOrCreateTag();
        int stored = Math.max(0, tag.getInt(TAG));
        int extracted = Math.min(amount, stored);
        if (!simulate && extracted > 0) {
            tag.putInt(TAG, stored - extracted);
        }
        return extracted;
    }

    /** Capability provider so machines and the BatPack can move VU in/out. */
    public static ICapabilityProvider capability(ItemStack stack, int capacity) {
        return new Provider(stack, capacity);
    }

    private static final class Provider implements ICapabilityProvider, IVUStorage {
        private final ItemStack stack;
        private final int capacity;
        private final LazyOptional<IVUStorage> optional = LazyOptional.of(() -> this);

        private Provider(ItemStack stack, int capacity) {
            this.stack = stack;
            this.capacity = capacity;
        }

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            return capability == VUCapability.VU_STORAGE ? optional.cast() : LazyOptional.empty();
        }

        @Override
        public int getStoredVU() {
            return VUItemCharge.get(stack, capacity);
        }

        @Override
        public int getMaxVU() {
            return capacity;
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
            if (!sourceTier.isAtMost(VoltageTier.LV)) {
                return 0;
            }
            return VUItemCharge.receive(stack, capacity, maxReceive, simulate);
        }

        @Override
        public int extractVU(VoltageTier requestedTier, int maxExtract, boolean simulate) {
            if (!requestedTier.isAtMost(VoltageTier.LV)) {
                return 0;
            }
            return VUItemCharge.extract(stack, maxExtract, simulate);
        }
    }
}
