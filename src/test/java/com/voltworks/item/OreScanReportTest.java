package com.voltworks.item;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OreScanReportTest {
    @Test
    void totalSumsAllCounts() {
        Map<String, Integer> counts = Map.of("iron", 12, "tin", 5, "coal", 0);
        assertEquals(17, OreScanReport.total(counts));
        assertEquals(0, OreScanReport.total(Map.of()));
    }

    @Test
    void summarizeOrdersByDensityThenAlphabetically() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("minecraft:tin_ore", 8);
        counts.put("minecraft:iron_ore", 12);
        counts.put("minecraft:coal_ore", 12);
        counts.put("minecraft:air", 0);

        List<String> top = OreScanReport.summarize(counts, 3);
        assertEquals(List.of(
                "minecraft:coal_ore x12",
                "minecraft:iron_ore x12",
                "minecraft:tin_ore x8"), top);
    }

    @Test
    void summarizeHonoursTopLimitAndSkipsZeroCounts() {
        Map<String, Integer> counts = Map.of("a", 1, "b", 2, "c", 3, "d", 0);
        List<String> top = OreScanReport.summarize(counts, 2);
        assertEquals(2, top.size());
        assertEquals("c x3", top.get(0));
        assertEquals("b x2", top.get(1));
        assertTrue(top.stream().noneMatch(line -> line.startsWith("d ")));
    }
}
