package com.voltworks.energy;

import java.util.Locale;
import java.util.Optional;

/**
 * Voltage tiers are ordered from low to high. Add new tiers in that order when
 * extending Voltworks; storage compatibility checks use this ordering.
 */
public enum VoltageTier {
    LV(32, "LV"),
    MV(128, "MV");
    // Future tier, deliberately not registered yet: HV(512, "HV"). Ordering by
    // ordinal keeps isAtMost()/tierId() working the day it is added — overload
    // checks compare maxInputTier against the source tier, so an HV source
    // feeding an MV block will abort exactly like MV feeding LV does today.

    private final int maxPacketVU;
    private final String displayName;

    VoltageTier(int maxPacketVU, String displayName) {
        if (maxPacketVU <= 0) {
            throw new IllegalArgumentException("A voltage tier needs a positive packet size");
        }
        this.maxPacketVU = maxPacketVU;
        this.displayName = displayName;
    }

    /** Maximum amount transferred in one operation by this tier. */
    public int getMaxPacketVU() {
        return maxPacketVU;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Stable ordinal used by the future overload check. */
    public int getTierId() {
        return ordinal();
    }

    public boolean isAtMost(VoltageTier other) {
        return other != null && ordinal() <= other.ordinal();
    }

    public static Optional<VoltageTier> byName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.trim().toUpperCase(Locale.ROOT);
        for (VoltageTier tier : values()) {
            if (tier.name().equals(normalized) || tier.displayName.equals(normalized)) {
                return Optional.of(tier);
            }
        }
        return Optional.empty();
    }

    public static Optional<VoltageTier> byId(int id) {
        for (VoltageTier tier : values()) {
            if (tier.getTierId() == id) {
                return Optional.of(tier);
            }
        }
        return Optional.empty();
    }
}
