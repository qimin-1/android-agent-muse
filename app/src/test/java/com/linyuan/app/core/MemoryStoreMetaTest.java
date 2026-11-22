package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Behavior tests for long-term memory title and budget metadata. */
public class MemoryStoreMetaTest {

    @Test
    public void titleJoinsDimensionsWithSlash() {
        assertEquals("Long-term memory (about the user: a / b / c)",
                MemoryStoreMeta.title(new String[]{"a", "b", "c"}));
    }

    @Test
    public void titleWorksWithASingleDimension() {
        assertEquals("Long-term memory (about the user: only)",
                MemoryStoreMeta.title(new String[]{"only"}));
    }

    @Test
    public void emptyOrNullDimensionsStayReadable() {
        assertEquals("Long-term memory (about the user: )",
                MemoryStoreMeta.title(new String[0]));
        assertEquals("Long-term memory (about the user: )",
                MemoryStoreMeta.title(null));
    }

    @Test
    public void positiveBudgetIsKept() {
        assertEquals(120000, MemoryStoreMeta.longTermBudget(120000));
    }

    @Test
    public void nonPositiveBudgetFallsBack() {
        assertEquals(350000, MemoryStoreMeta.longTermBudget(0));
        assertEquals(350000, MemoryStoreMeta.longTermBudget(-1));
    }

    @Test
    public void largeBudgetIsNotCapped() {
        assertEquals(900000, MemoryStoreMeta.longTermBudget(900000));
    }
}