package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r356 responsibility extraction: MainActivity must delegate memory
 * store routing to AssistantStoreRouting and keep no inline table.
 */
public class AssistantStoreRoutingStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path ROUTING =
            Path.of("src/main/java/com/linyuan/app/core/AssistantStoreRouting.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesToTheRoutingTable() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("private String storeFor(String mainStore, boolean assistant) {"));
        assertTrue(src.contains("AssistantStoreRouting.forStore(mainStore, assistant)"));
        assertFalse(src.contains("\"order\".equals(mainStore)"));
        assertFalse(src.contains("\"episode\".equals(mainStore)"));
        assertFalse(src.contains("\"judge\".equals(mainStore)"));
        assertFalse(src.contains("\"self\".equals(mainStore)"));
    }

    @Test
    public void helperOwnsEveryRoute() throws IOException {
        String src = read(ROUTING);
        assertTrue(src.contains("public static String forStore(String mainStore, boolean assistant)"));
        assertTrue(src.contains("AssistantMemory.STORE_ORDER"));
        assertTrue(src.contains("AssistantMemory.STORE_EPISODE"));
        assertTrue(src.contains("AssistantMemory.STORE_JUDGE"));
        assertTrue(src.contains("AssistantMemory.STORE_SELF"));
        assertTrue(src.contains("return mainStore;"));
    }
}