package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Behavior tests for the knowledge-base injection budget. */
public class KnowledgeBudgetTest {

    @Test
    public void nonPositiveStoreUsesDefault() {
        assertEquals(1600, KnowledgeBudget.fromMemoryStore(0));
        assertEquals(1600, KnowledgeBudget.fromMemoryStore(-1));
    }

    @Test
    public void positiveStoreIsDividedByFive() {
        assertEquals(1000, KnowledgeBudget.fromMemoryStore(5000));
        assertEquals(1600, KnowledgeBudget.fromMemoryStore(8000));
        assertEquals(8000, KnowledgeBudget.fromMemoryStore(40000));
    }

    @Test
    public void tinyStoreHitsTheFloor() {
        assertEquals(500, KnowledgeBudget.fromMemoryStore(1));
        assertEquals(500, KnowledgeBudget.fromMemoryStore(1000));
        assertEquals(500, KnowledgeBudget.fromMemoryStore(2499));
    }

    @Test
    public void floorBoundaryIsInclusive() {
        assertEquals(500, KnowledgeBudget.fromMemoryStore(2500));
        assertEquals(500, KnowledgeBudget.fromMemoryStore(2501));
    }

    @Test
    public void largeStoreStillScales() {
        assertEquals(20000, KnowledgeBudget.fromMemoryStore(100000));
    }
}