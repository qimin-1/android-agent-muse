package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r588：锁定日记工具的校验与回执文案。 */
public class DiaryToolTextTest {

    @Test
    public void argumentErrors() {
        assertEquals("action 只能是 save / list / read", DiaryToolText.actionInvalid());
        assertEquals("content 是空的 —— 先把用户讲的事整理成一段正文，放进 content 再存",
                DiaryToolText.emptyContent());
        assertEquals("read 要带上标题（先用 list 看看有哪些）", DiaryToolText.readNeedsTitle());
        assertEquals("没有标题正好叫「买菜」的日记；先 list 看看标题", DiaryToolText.missing("买菜"));
    }

    @Test
    public void defaultTitlePattern() {
        assertEquals("yyyy年M月d日", DiaryToolText.defaultTitlePattern());
    }

    @Test
    public void receipts() {
        assertEquals("已接在日记「买菜」后面（这篇现在共 120 字）", DiaryToolText.appended("买菜", 120));
        assertEquals("写入失败", DiaryToolText.writeFailed());
        assertEquals("已存成日记「买菜」（120 字，文档库 → 日记 里能看到）",
                DiaryToolText.saved("买菜", 120));
    }
}