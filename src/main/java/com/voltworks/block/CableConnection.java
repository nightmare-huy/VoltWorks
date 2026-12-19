package com.voltworks.block;

/**
 * Per-face state of a cable. Pure logic shared by the block, the wire
 * cutters and unit tests:
 * <ul>
 *   <li>{@link #NONE} – no connectable neighbour on that face;</li>
 *   <li>{@link #CONNECTED} – arm rendered and the side conducts;</li>
 *   <li>{@link #DISABLED} – neighbour present but manually severed by the
 *       wire cutters; the arm is hidden and no energy flows.</li>
 * </ul>
 */
public enum CableConnection {
    NONE,
    CONNECTED,
    DISABLED;

    /** Toggles a manually severable side; {@link #NONE} stays untouched. */
    public CableConnection toggleCut() {
        return switch (this) {
            case CONNECTED -> DISABLED;
            case DISABLED -> CONNECTED;
            case NONE -> NONE;
        };
    }

    /** Whether this face renders an arm. */
    public boolean hasArm() {
        return this == CONNECTED;
    }

    /** Whether this face carries current. */
    public boolean conducts() {
        return this == CONNECTED;
    }
}
