package com.voltworks.energy;

/**
 * Per-face configuration of a machine. Cycled by the wrench in the order
 * Input -> Output -> Disabled -> Input. BatBoxes expose a single movable
 * output face instead of a free cycle on every side.
 */
public enum SideMode {
    INPUT,
    OUTPUT,
    DISABLED;

    /** Next mode in the wrench cycle order. */
    public SideMode next() {
        return switch (this) {
            case INPUT -> OUTPUT;
            case OUTPUT -> DISABLED;
            case DISABLED -> INPUT;
        };
    }

    /** Whether the face accepts energy. */
    public boolean accepts() {
        return this == INPUT;
    }

    /** Whether the face provides energy. */
    public boolean provides() {
        return this == OUTPUT;
    }

    /** Whether the face is completely inert. */
    public boolean isDisabled() {
        return this == DISABLED;
    }
}
