package com.voltworks.item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Pure formatting of ore scanner results: totals and a density-sorted top
 * list. Kept registry-free so unit tests can exercise it directly.
 */
public final class OreScanReport {
    private OreScanReport() {
    }

    /** Total number of scanned ore blocks. */
    public static int total(Map<String, Integer> counts) {
        int sum = 0;
        for (int value : counts.values()) {
            sum += Math.max(0, value);
        }
        return sum;
    }

    /**
     * Top entries ordered by descending count (ties broken alphabetically),
     * rendered as "minecraft:iron_ore x12".
     */
    public static List<String> summarize(Map<String, Integer> counts, int top) {
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
        entries.sort(Comparator
                .comparingInt((Map.Entry<String, Integer> entry) -> entry.getValue()).reversed()
                .thenComparing(Map.Entry::getKey));
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : entries) {
            if (lines.size() >= top || entry.getValue() <= 0) {
                break;
            }
            lines.add(entry.getKey() + " x" + entry.getValue());
        }
        return lines;
    }
}
