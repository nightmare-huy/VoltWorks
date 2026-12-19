package com.voltworks.block;

import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Side/tier matrix of the LV/MV transformer over a shared pool. */
class TransformerLogicTest {
    private final VUStorage pool = new VUStorage(8_192, VoltageTier.MV, VoltageTier.MV, true, true);
    private final TransformerLogic logic = new TransformerLogic(pool);

    @Test
    void stepDownReceivesMvOnPrimaryAndExtractsLvOnSecondary() {
        assertTrue(TransformerLogic.canReceive(TransformerMode.STEP_DOWN, true));
        assertFalse(TransformerLogic.canReceive(TransformerMode.STEP_DOWN, false));
        assertTrue(TransformerLogic.canExtract(TransformerMode.STEP_DOWN, false));
        assertFalse(TransformerLogic.canExtract(TransformerMode.STEP_DOWN, true));

        int accepted = logic.receive(TransformerMode.STEP_DOWN, true, VoltageTier.MV, 128, false);
        assertEquals(128, accepted);
        int out = logic.extract(TransformerMode.STEP_DOWN, false, VoltageTier.LV, 32, false);
        assertEquals(32, out);
        assertEquals(96, logic.getStoredVU());
    }

    @Test
    void stepUpCollectsLvOnSecondaryAndEmitsMvOnPrimary() {
        assertTrue(TransformerLogic.canReceive(TransformerMode.STEP_UP, false));
        assertTrue(TransformerLogic.canExtract(TransformerMode.STEP_UP, true));

        assertEquals(32, logic.receive(TransformerMode.STEP_UP, false, VoltageTier.LV, 64, false));
        assertEquals(32, logic.extract(TransformerMode.STEP_UP, true, VoltageTier.MV, 128, false));
        assertEquals(0, logic.getStoredVU());
    }

    @Test
    void secondaryFaceRejectsMvAndPrimaryFaceRejectsLvExtractionAboveCap() {
        // MV pushed into the LV-rated secondary face must not enter.
        assertEquals(0, logic.receive(TransformerMode.STEP_UP, false, VoltageTier.MV, 128, false));
        // An MV request against the LV-rated secondary output is refused.
        logic.receive(TransformerMode.STEP_DOWN, true, VoltageTier.MV, 128, false);
        assertEquals(0, logic.extract(TransformerMode.STEP_DOWN, false, VoltageTier.MV, 128, false));
    }

    @Test
    void modeToggleSwitchesFlowDirection() {
        assertEquals(TransformerMode.STEP_UP, TransformerMode.STEP_DOWN.next());
        assertEquals(TransformerMode.STEP_DOWN, TransformerMode.STEP_UP.next());
        assertTrue(TransformerLogic.canReceive(TransformerMode.STEP_DOWN, true));
        assertFalse(TransformerLogic.canReceive(TransformerMode.STEP_UP, true));
    }

    @Test
    void poolBackpressureStopsIntake() {
        for (int i = 0; i < 100; i++) {
            logic.receive(TransformerMode.STEP_DOWN, true, VoltageTier.MV, 128, false);
        }
        assertEquals(8_192, logic.getStoredVU());
        assertEquals(0, logic.receive(TransformerMode.STEP_DOWN, true, VoltageTier.MV, 128, false));
    }

    @Test
    void faceTierCapsAreGeometric() {
        assertEquals(VoltageTier.MV, TransformerLogic.inputCap(true));
        assertEquals(VoltageTier.LV, TransformerLogic.inputCap(false));
        assertEquals(VoltageTier.MV, TransformerLogic.outputCap(true));
        assertEquals(VoltageTier.LV, TransformerLogic.outputCap(false));
    }
}
