package com.linyuan.app.core;

import com.linyuan.app.data.AssistantMemory;

/**
 * Routes a main memory store name to the assistant memory partition.
 *
 * <p>Kept out of MainActivity so the routing table is covered by JVM tests and
 * a new assistant store cannot silently fall into the user partition.
 */
public final class AssistantStoreRouting {

    private AssistantStoreRouting() { }

    /** Returns the store name to write when the assistant partition is active. */
    public static String forStore(String mainStore, boolean assistant) {
        if (!assistant) {
            return "memory";
        }
        if ("order".equals(mainStore) || "user".equals(mainStore)) {
            return AssistantMemory.STORE_ORDER;
        }
        if ("episode".equals(mainStore) || "memory".equals(mainStore)) {
            return AssistantMemory.STORE_EPISODE;
        }
        if ("judge".equals(mainStore)) {
            return AssistantMemory.STORE_JUDGE;
        }
        if ("self".equals(mainStore)) {
            return AssistantMemory.STORE_SELF;
        }
        return mainStore;
    }
}