package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TokenUsageProbeTest {

    private static AppDatabase.MessageItem msg(long id, String role, String content) {
        return new AppDatabase.MessageItem(id, role, content, null, 0L);
    }

    private static class Fake implements TokenUsageProbe.Source {
        List<AppDatabase.MessageItem> msgs = new ArrayList<>();
        boolean beginCalled;
        boolean endCalled;
        boolean previewOnDuringMeasure;
        String promptText;
        long historyExcludeId = -1L;
        int selfBudget = -1;
        boolean keywordOnly;
        boolean throwTools;
        RuntimeException messagesError;

        public List<AppDatabase.MessageItem> messages(long convId) {
            if (messagesError != null) throw messagesError;
            return msgs;
        }
        public void beginPreview() { beginCalled = true; previewOnDuringMeasure = true; }
        public void endPreview() { endCalled = true; previewOnDuringMeasure = false; }
        public int awarenessTokens() { return 11; }
        public int systemPromptTokens(String lastUserText) {
            promptText = lastUserText;
            return 22;
        }
        public boolean keywordOnlyKnowledge() { return keywordOnly; }
        public int longTermBlockTokens() { return 33; }
        public int selfBlockTokens(int budget) { selfBudget = budget; return 44; }
        public int toolDefinitionTokens() {
            if (throwTools) throw new IllegalStateException("boom");
            return 55;
        }
        public int historyTokens(long lastUserId) { historyExcludeId = lastUserId; return 66; }
        public int userMessageTokens(String lastUserText) { return 77; }
    }

    @Test
    public void findsLastUserMessageAndItsId() {
        Fake f = new Fake();
        f.msgs = Arrays.asList(
                msg(1, "user", "早"),
                msg(2, "ai", "好"),
                msg(3, "user", "最新问题"),
                msg(4, "ai", "回答"));
        TokenUsageProbe.Result r = TokenUsageProbe.measure(f, 9L, 1000);
        assertEquals("最新问题", r.lastUserText);
        assertEquals(3L, r.lastUserId);
        assertEquals("最新问题", f.promptText);
        assertEquals(3L, f.historyExcludeId);
    }

    @Test
    public void noUserMessageFallsBackToEmptyText() {
        Fake f = new Fake();
        f.msgs = Arrays.asList(msg(1, "ai", "只有回答"));
        TokenUsageProbe.Result r = TokenUsageProbe.measure(f, 9L, 1000);
        assertEquals("", r.lastUserText);
        assertEquals(0L, r.lastUserId);
        assertEquals("", f.promptText);
    }

    @Test
    public void nullContentBecomesEmpty() {
        Fake f = new Fake();
        f.msgs = Arrays.asList(msg(1, "user", null));
        TokenUsageProbe.Result r = TokenUsageProbe.measure(f, 9L, 1000);
        assertEquals("", r.lastUserText);
        assertEquals("", f.promptText);
    }

    @Test
    public void copiesAllMeasuredValues() {
        Fake f = new Fake();
        f.msgs = Arrays.asList(msg(1, "user", "问"));
        f.keywordOnly = true;
        TokenUsageProbe.Result r = TokenUsageProbe.measure(f, 9L, 1234);
        assertEquals(11, r.awarenessTokens);
        assertEquals(22, r.sysTokens);
        assertEquals(33, r.longTermBlock);
        assertEquals(44, r.selfBlock);
        assertEquals(55, r.toolsTokens);
        assertEquals(66, r.historyTokens);
        assertEquals(77, r.userTokens);
        assertTrue(r.keywordOnlyKnowledge);
        assertEquals(1234, f.selfBudget);
    }

    @Test
    public void previewWrapsMeasurement() {
        Fake f = new Fake();
        f.msgs = Arrays.asList(msg(1, "user", "问"));
        TokenUsageProbe.measure(f, 9L, 1000);
        assertTrue(f.beginCalled);
        assertTrue(f.endCalled);
        assertFalse(f.previewOnDuringMeasure);
    }

    @Test
    public void previewEndsEvenWhenOneItemThrows() {
        Fake f = new Fake();
        f.msgs = Arrays.asList(msg(1, "user", "问"));
        f.throwTools = true;
        TokenUsageProbe.Result r = TokenUsageProbe.measure(f, 9L, 1000);
        assertEquals(0, r.toolsTokens);
        assertEquals(66, r.historyTokens);
        assertTrue(f.endCalled);
        assertFalse(f.previewOnDuringMeasure);
    }

    @Test
    public void messageLoadFailurePropagates() {
        Fake f = new Fake();
        f.messagesError = new IllegalStateException("db down");
        try {
            TokenUsageProbe.measure(f, 9L, 1000);
            fail("expected exception");
        } catch (IllegalStateException expected) {
            assertFalse(f.beginCalled);
        }
    }
}