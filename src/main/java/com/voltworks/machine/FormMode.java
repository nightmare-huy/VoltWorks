package com.voltworks.machine;

/** Metal Former output mode. Cycled by the GUI button: Plate -> Wire -> Rod. */
public enum FormMode {
    PLATE("plate"),
    WIRE("wire"),
    ROD("rod");

    /** Recipe JSON key matching this mode. */
    public final String key;

    FormMode(String key) {
        this.key = key;
    }

    public FormMode next() {
        return switch (this) {
            case PLATE -> WIRE;
            case WIRE -> ROD;
            case ROD -> PLATE;
        };
    }

    /** Safe lookup for NBT; unknown values fall back to Plate. */
    public static FormMode byName(String name) {
        for (FormMode mode : values()) {
            if (mode.name().equals(name)) {
                return mode;
            }
        }
        return PLATE;
    }

    /** Container data ordinal -> mode. */
    public static FormMode byOrdinal(int ordinal) {
        FormMode[] modes = values();
        return modes[Math.floorMod(ordinal, modes.length)];
    }
}
