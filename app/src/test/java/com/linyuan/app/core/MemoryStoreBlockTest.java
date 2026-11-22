package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class MemoryStoreBlockTest {

    private static MemoryStoreBlock.Item item(long id, String content, boolean pinned,
                                              double score, int tokens) {
        return new MemoryStoreBlock.Item(id, content, pinned, score, tokens);
    }

    private static MemoryStoreBlock.Plan build(int budget, MemoryStoreBlock.Item... items) {
        return MemoryStoreBlock.build("记忆", budget, Arrays.asList(items));
    }

    @Test
    public void pinnedComesFirstThenHigherScore() {
        MemoryStoreBlock.Plan plan = build(1000,
                item(1, "普通-高分", false, 0.9, 1),
                item(2, "置顶-低分", true, 0.1, 1),
                item(3, "普通-低分", false, 0.5, 1),
                item(4, "置顶-高分", true, 0.95, 1));
        assertEquals(4, plan.included);
        assertEquals(Arrays.asList(4L, 2L, 1L, 3L), plan.injectedIds);
        assertTrue(plan.text.endsWith("- 置顶-高分\n- 置顶-低分\n- 普通-高分\n- 普通-低分\n"));
    }

    @Test
    public void equalScoresKeepTheirRelativeOrder() {
        MemoryStoreBlock.Plan plan = build(1000,
                item(7, "先", false, 0.5, 1),
                item(8, "后", false, 0.5, 1));
        assertEquals(Arrays.asList(7L, 8L), plan.injectedIds);
    }

    @Test
    public void firstEntryStaysEvenWhenItAloneOverflows() {
        MemoryStoreBlock.Plan plan = build(5, item(1, "很长", false, 0.5, 10));
        assertEquals(1, plan.included);
        assertEquals(10, plan.used);
        assertTrue(plan.text.startsWith("【记忆】[10/5 tokens used, 1 entries]\n"));
        assertTrue(plan.text.endsWith("- 很长\n"));
    }

    @Test
    public void stopsBeforeTheEntryThatWouldOverflow() {
        MemoryStoreBlock.Plan plan = build(6,
                item(1, "一", false, 0.9, 3),
                item(2, "二", false, 0.8, 3),
                item(3, "三", false, 0.7, 3));
        assertEquals(Arrays.asList(1L, 2L), plan.injectedIds);
        assertEquals(6, plan.used);
    }

    @Test
    public void headerCountsAllEntriesNotOnlyIncluded() {
        MemoryStoreBlock.Plan plan = build(2,
                item(1, "一", false, 0.9, 2),
                item(2, "二", false, 0.8, 2),
                item(3, "三", false, 0.7, 2));
        assertEquals(1, plan.included);
        assertTrue(plan.text.startsWith("【记忆】[2/2 tokens used, 3 entries]\n"));
    }

    @Test
    public void emptyStoreSaysNoneYet() {
        MemoryStoreBlock.Plan plan = MemoryStoreBlock.build("空", 100, new ArrayList<>());
        assertEquals("【空】[0/100 tokens used, 0 entries]\n(none yet)\n", plan.text);
        assertEquals(0, plan.included);
        assertTrue(plan.injectedIds.isEmpty());
    }

    @Test
    public void contentIsTrimmedAndPrefixedWithDash() {
        MemoryStoreBlock.Plan plan = build(100, item(1, "  带空格  ", false, 0.5, 1));
        assertEquals("【记忆】[1/100 tokens used, 1 entries]\n- 带空格\n", plan.text);
    }

    @Test
    public void inputListIsNotReordered() {
        List<MemoryStoreBlock.Item> items = new ArrayList<>(Arrays.asList(
                item(1, "低", false, 0.1, 1),
                item(2, "高", false, 0.9, 1)));
        MemoryStoreBlock.build("记忆", 100, items);
        assertEquals(1L, items.get(0).id);
        assertEquals(2L, items.get(1).id);
    }
}