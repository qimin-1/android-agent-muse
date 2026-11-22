package com.linyuan.app.core;

/**
 * Token budget for injecting knowledge-base hits into the prompt.
 *
 * <p>The knowledge budget is one fifth of the memory-store budget, with the
 * store budget falling back to 8000 and the result floored at 500 tokens.
 */
public final class KnowledgeBudget {

    private KnowledgeBudget() { }

    public static int fromMemoryStore(int memoryStoreBudget) {
        int store = memoryStoreBudget > 0 ? memoryStoreBudget : 8000;
        int budget = store / 5;
        if (budget < 500) {
            budget = 500;
        }
        return budget;
    }
}