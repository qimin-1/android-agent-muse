package com.linyuan.app.core;

/**
 * Token budget split for the assistant memory partition.
 *
 * <p>Kept out of MainActivity so the 100k self-store default, the one-third
 * split, and the minimum of one token are all covered by JVM tests.
 */
public final class AssistantBudget {

    private AssistantBudget() { }

    /** One third of long-term plus self-store budgets; self store defaults to 100k. */
    public static int partition(int longTermBudget, int selfStoreBudget) {
        int self = selfStoreBudget > 0 ? selfStoreBudget : 100000;
        return Math.max(1, (longTermBudget + self) / 3);
    }
}