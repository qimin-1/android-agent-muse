package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 记忆扫描状态文案的行为测试。 */
public class MemoryScanTextTest {

    @Test
    public void emptyStatusIsExact() {
        assertEquals("没有待整理的对话（全部都已处理）", MemoryScanText.emptyStatus());
    }

    @Test
    public void emptyToastIsExact() {
        assertEquals("没有待整理的对话", MemoryScanText.emptyToast());
    }

    @Test
    public void startStatusKeepsCount() {
        assertEquals("开始扫描 3 个对话（按顺序逐个处理）…", MemoryScanText.startStatus(3));
    }

    @Test
    public void startToastKeepsCount() {
        assertEquals("已开始扫描 1 个对话，按顺序来，请稍等", MemoryScanText.startToast(1));
    }

    @Test
    public void doneStatusWithoutError() {
        assertEquals("扫描完成（全部已整理）", MemoryScanText.doneStatus(false));
    }

    @Test
    public void doneStatusWithError() {
        assertEquals("扫描完成，但有条目失败（原因见下）", MemoryScanText.doneStatus(true));
    }

    @Test
    public void doneToastWithoutError() {
        assertEquals("历史对话扫描完成", MemoryScanText.doneToast(false));
    }

    @Test
    public void doneToastWithError() {
        assertEquals("扫描完成，但有整理失败——原因已显示在按钮下面",
                MemoryScanText.doneToast(true));
    }

    @Test
    public void lastErrorKeepsTimeAndMessage() {
        assertEquals("上次整理失败（11-22 10:00）：boom"
                        + "\n—— 修好上面的「记忆整理模型」后，点上面的按钮重新扫描。",
                MemoryScanText.lastError("11-22 10:00", "boom"));
    }

    @Test
    public void lastErrorKeepsEmptyTime() {
        assertEquals("上次整理失败（）："
                        + "\n—— 修好上面的「记忆整理模型」后，点上面的按钮重新扫描。",
                MemoryScanText.lastError("", ""));
    }

    @Test
    public void storeBannerWithUpdates() {
        assertEquals("已记住 3 条、更新 2 条", MemoryScanText.storeBanner(3, 2));
    }

    @Test
    public void storeBannerOnlyAdded() {
        assertEquals("已记住 3 条", MemoryScanText.storeBanner(3, 0));
    }

    @Test
    public void storeBannerNegativeUpdatesCountsAsZero() {
        assertEquals("已记住 3 条", MemoryScanText.storeBanner(3, -1));
    }
}