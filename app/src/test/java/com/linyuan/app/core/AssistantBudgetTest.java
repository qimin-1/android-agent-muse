package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Behavior tests for the assistant memory token split. */
public class AssistantBudgetTest {

    @Test
    public void splitsOneThirdOfBothBudgets() {
        assertEquals(130000, AssistantBudget.partition(300000, 90000));
    }

    @Test
    public void zeroSelfBudgetDefaultsTo100k() {
        assertEquals(133333, AssistantBudget.partition(300000, 0));
    }

    @Test
    public void negativeSelfBudgetAlsoDefaultsTo100k() {
        assertEquals(133333, AssistantBudget.partition(300000, -5));
    }

    @Test
    public void emptyBudgetsStillUseTheSelfDefault() {
        assertEquals(33333, AssistantBudget.partition(0, 0));
    }

    @Test
    public void resultIsClampedToAtLeastOneToken() {
        assertEquals(1, AssistantBudget.partition(-300000, 1));
        assertEquals(1, AssistantBudget.partition(1, 1));
    }
}