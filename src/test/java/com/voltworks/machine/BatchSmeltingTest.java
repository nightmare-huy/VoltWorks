package com.voltworks.machine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BatchSmeltingTest {
    @Test
    void demandIsBoundedByBatchInputAndOutputSpace() {
        assertEquals(8, BatchSmelting.demand(8, 64, 64));
        assertEquals(3, BatchSmelting.demand(8, 3, 64));
        assertEquals(5, BatchSmelting.demand(8, 64, 5));
        assertEquals(0, BatchSmelting.demand(8, 0, 64));
        assertEquals(0, BatchSmelting.demand(8, 64, 0));
    }

    @Test
    void fundedCountsWholeItemsAndRefundReturnsRemainder() {
        assertEquals(8, BatchSmelting.funded(2_400, 300));
        assertEquals(7, BatchSmelting.funded(2_399, 300));
        assertEquals(0, BatchSmelting.funded(299, 300));
        assertEquals(0, BatchSmelting.funded(0, 300));
        assertEquals(0, BatchSmelting.funded(100, 0));

        assertEquals(0, BatchSmelting.refund(2_400, 8, 300));
        assertEquals(299, BatchSmelting.refund(2_399, 7, 300));
        assertEquals(299, BatchSmelting.refund(299, 0, 300));
    }

    @Test
    void modeCycleWalksSingle81664AndBack() {
        assertEquals(1, BatchSmelting.nextMode(0));
        assertEquals(2, BatchSmelting.nextMode(1));
        assertEquals(3, BatchSmelting.nextMode(2));
        assertEquals(0, BatchSmelting.nextMode(3));
        assertEquals(0, BatchSmelting.nextMode(-5));
        assertEquals(0, BatchSmelting.nextMode(99));
    }

    @Test
    void sizeLookupMatchesModeIndex() {
        assertEquals(1, BatchSmelting.sizeOf(0));
        assertEquals(8, BatchSmelting.sizeOf(1));
        assertEquals(16, BatchSmelting.sizeOf(2));
        assertEquals(64, BatchSmelting.sizeOf(3));
        assertFalse(BatchSmelting.isBatch(0));
        assertTrue(BatchSmelting.isBatch(3));
    }
}
