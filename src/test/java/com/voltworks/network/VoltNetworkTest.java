package com.voltworks.network;

import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class VoltNetworkTest {
    @Test
    void bfsHandlesCyclesAndFindsWholeNetwork() {
        Map<String, List<String>> graph = Map.of(
                "a", List.of("b"),
                "b", List.of("a", "c"),
                "c", List.of("b", "a"),
                "d", List.of("d"));
        List<Set<String>> components = VoltNetwork.connectedComponents(graph.keySet(), graph::get);
        assertEquals(2, components.size());
        assertTrue(components.stream().anyMatch(c -> c.equals(Set.of("a", "b", "c"))));
        assertTrue(components.stream().anyMatch(c -> c.equals(Set.of("d"))));
    }

    @Test
    void transfersBetweenStorageThroughNetworkWithoutLoss() {
        VUStorage batBox = new VUStorage(40_000);
        VUStorage machine = new VUStorage(4_000, VoltageTier.LV, true, false);
        batBox.setStoredVU(1_000);
        List<VoltNetwork.Endpoint> endpoints = List.of(
                new VoltNetwork.Endpoint(batBox, "batbox"),
                new VoltNetwork.Endpoint(machine, "machine"));

        assertEquals(32, VoltNetwork.transfer(endpoints, 32));
        assertEquals(968, batBox.getStoredVU());
        assertEquals(32, machine.getStoredVU());
    }

    @Test
    void networkPacketLimitIsNeverExceeded() {
        VUStorage source = new VUStorage(1_000);
        VUStorage sink = new VUStorage(1_000, VoltageTier.LV, true, false);
        source.setStoredVU(1_000);
        List<VoltNetwork.Endpoint> endpoints = List.of(
                new VoltNetwork.Endpoint(source, "source"),
                new VoltNetwork.Endpoint(sink, "sink"));

        assertEquals(32, VoltNetwork.transfer(endpoints, 1_000));
        assertEquals(968, source.getStoredVU());
        assertEquals(32, sink.getStoredVU());
    }

    @Test
    void fullSinkDoesNotDrainSourceAndOwnerCannotSelfTransfer() {
        VUStorage source = new VUStorage(100);
        VUStorage fullSink = new VUStorage(100, VoltageTier.LV, true, false);
        fullSink.setStoredVU(100);
        source.setStoredVU(50);
        List<VoltNetwork.Endpoint> endpoints = List.of(
                new VoltNetwork.Endpoint(source, "source"),
                new VoltNetwork.Endpoint(fullSink, "sink"),
                new VoltNetwork.Endpoint(source, "source"));

        assertEquals(0, VoltNetwork.transfer(endpoints, 32));
        assertEquals(50, source.getStoredVU());
        assertEquals(100, fullSink.getStoredVU());
    }

    @Test
    void mvSourceIntoLvSinkFlagsOverloadAndMovesNothing() {
        VUStorage mvSource = new VUStorage(1_000, VoltageTier.MV, VoltageTier.MV, true, true);
        VUStorage lvSink = new VUStorage(4_000, VoltageTier.LV, VoltageTier.LV, true, false);
        mvSource.setStoredVU(1_000);
        List<VoltNetwork.Endpoint> endpoints = List.of(
                new VoltNetwork.Endpoint(mvSource, "mv-source"),
                new VoltNetwork.Endpoint(lvSink, "lv-machine"));

        VoltNetwork.TransferResult result = VoltNetwork.transferTiered(endpoints, VoltageTier.MV, 128);

        assertTrue(result.isOverloaded());
        assertEquals(List.of("lv-machine"), result.overloaded());
        assertEquals(0, result.moved());
        assertEquals(1_000, mvSource.getStoredVU());
        assertEquals(0, lvSink.getStoredVU());
    }

    @Test
    void lvTransferThroughTieredApiMatchesLegacyBehaviour() {
        VUStorage batBox = new VUStorage(40_000);
        VUStorage machine = new VUStorage(4_000, VoltageTier.LV, true, false);
        batBox.setStoredVU(1_000);
        List<VoltNetwork.Endpoint> endpoints = List.of(
                new VoltNetwork.Endpoint(batBox, "batbox"),
                new VoltNetwork.Endpoint(machine, "machine"));

        VoltNetwork.TransferResult result = VoltNetwork.transferTiered(endpoints, VoltageTier.LV, 32);

        assertFalse(result.isOverloaded());
        assertEquals(32, result.moved());
        assertEquals(968, batBox.getStoredVU());
        assertEquals(32, machine.getStoredVU());
    }
}
