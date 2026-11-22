package com.linyuan.app.core;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MessageRenderPlanTest {

    private static AppDatabase.MessageItem msg(long id, String role, String content) {
        return new AppDatabase.MessageItem(id, role, content, null, 0L);
    }

    @Test
    public void collectsMemoryIdsFromAssistantReceipts() {
        List<AppDatabase.MessageItem> items = Arrays.asList(
                msg(1, "user", "hi\n@@MEMUSE:9\n99"),
                msg(2, "assistant", "答\n@@MEMUSE:2\n12,34\n更多正文"),
                msg(3, "assistant", "没有回执"));

        Set<Long> ids = MessageRenderPlan.collectMemoryIds(items);

        assertEquals(2, ids.size());
        assertTrue(ids.contains(12L));
        assertTrue(ids.contains(34L));
        assertFalse(ids.contains(99L));
    }

    @Test
    public void collectMemoryIdsToleratesNullsAndGarbage() {
        List<AppDatabase.MessageItem> items = new ArrayList<>();
        items.add(null);
        items.add(msg(1, "assistant", null));
        items.add(msg(2, "assistant", "@@MEMUSE:1\nabc,7"));

        Set<Long> ids = MessageRenderPlan.collectMemoryIds(items);

        assertEquals(1, ids.size());
        assertTrue(ids.contains(7L));
        assertTrue(MessageRenderPlan.collectMemoryIds(null).isEmpty());
    }

    @Test
    public void backfillAfterAssistantIsAbsorbedIntoPreviousBubble() {
        List<AppDatabase.MessageItem> items = Arrays.asList(
                msg(1, "user", "问"),
                msg(2, "assistant", "答"),
                msg(3, "assistant", "📎 历史对话回忆\n旧的对话内容"));

        MessageRenderPlan.BackfillPlan plan = MessageRenderPlan.planBackfill(items);

        assertEquals("旧的对话内容", plan.bodyOfBubble.get(2L));
        assertTrue(plan.absorbedIds.contains(3L));
        assertFalse(plan.absorbedIds.contains(2L));
    }

    @Test
    public void backfillAfterUserOrAfterAnotherBackfillStaysStandalone() {
        List<AppDatabase.MessageItem> items = Arrays.asList(
                msg(1, "assistant", "答"),
                msg(2, "user", "问"),
                msg(3, "assistant", "📎 历史对话回忆\nA"),
                msg(4, "assistant", "📎 历史对话回忆\nB"));

        MessageRenderPlan.BackfillPlan plan = MessageRenderPlan.planBackfill(items);

        assertTrue(plan.bodyOfBubble.isEmpty());
        assertTrue(plan.absorbedIds.isEmpty());
    }

    @Test
    public void backfillBodyIsEmptyForNormalMessages() {
        assertEquals("", MessageRenderPlan.backfillBodyOf(msg(1, "assistant", "普通回复")));
        assertEquals("", MessageRenderPlan.backfillBodyOf(null));
        assertFalse(MessageRenderPlan.isBackfillMessage(null));
    }
}
