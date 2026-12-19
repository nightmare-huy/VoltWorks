package com.voltworks.block;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Transformer wiring: step-down feeds LV machines from an MV face, step-up
 * collects LV into the MV face. The primary face is the configured FACING.
 */
public enum TransformerMode implements StringRepresentable {
    STEP_DOWN,
    STEP_UP;

    public static final TransformerMode[] VALUES = values();

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public TransformerMode next() {
        return this == STEP_DOWN ? STEP_UP : STEP_DOWN;
    }

    /** In step-down mode the primary (MV) face is the input. */
    public boolean receivesOnPrimary() {
        return this == STEP_DOWN;
    }
}
