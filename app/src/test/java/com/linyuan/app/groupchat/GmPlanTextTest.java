package com.linyuan.app.groupchat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GmPlanTextTest {

    @Test
    public void listCopy() {
        assertEquals("＋ 导出新方案", GmPlanText.exportNew());
        assertEquals("对本群讨论做全量提炼后保存的实施方案。", GmPlanText.hint());
        assertEquals("还没有导出过方案。", GmPlanText.empty());
        assertEquals("📄 实施方案", GmPlanText.cardTitle(null));
        assertEquals("📄 周五复盘方案", GmPlanText.cardTitle("周五复盘方案"));
    }

    @Test
    public void cardSubLine() {
        assertEquals("2026-11-23 10:00 · 模型：gpt-5 · 1200 字 · 完整内容见 Download 里的 TXT",
                GmPlanText.cardSub("2026-11-23 10:00", "gpt-5", 1200));
        assertEquals("2026-11-23 10:00 · 1200 字 · 完整内容见 Download 里的 TXT",
                GmPlanText.cardSub("2026-11-23 10:00", "", 1200));
        assertEquals("全量对话原文", GmPlanText.rawTranscriptMark());
        assertEquals("重新导出", GmPlanText.redo());
        assertEquals("查看", GmPlanText.view());
    }

    @Test
    public void deleteDialog() {
        assertEquals("删除这份方案？", GmPlanText.deleteTitle());
        assertEquals("周五复盘方案\n删除后无法恢复（手机 Download 里已导出的 TXT 文件不受影响）。",
                GmPlanText.deleteBody("周五复盘方案"));
        assertEquals("实施方案\n删除后无法恢复（手机 Download 里已导出的 TXT 文件不受影响）。",
                GmPlanText.deleteBody(null));
        assertEquals("已删除", GmPlanText.deleted());
    }

    @Test
    public void detailKindAndMeta() {
        assertEquals("全部对话原文（不调模型，逐条发言）",
                GmPlanText.kindLine("全量对话原文"));
        assertEquals("文档", GmPlanText.kindLine(""));
        assertEquals("大模型提炼的实施方案 · 模型：gpt-5", GmPlanText.kindLine("gpt-5"));
        assertEquals("文档 · 800 字\n已保存为 TXT（手机 Download）。",
                GmPlanText.detailMeta("文档", 800));
    }

    @Test
    public void saveAndShare() {
        assertEquals("保存为 TXT", GmPlanText.saveTxt());
        assertEquals("发送文件", GmPlanText.shareFile());
        assertEquals("正在保存…", GmPlanText.saving());
        assertEquals("计划_2026_11_23.txt", GmPlanText.safeTitle("计划/2026:11|23.txt"));
        assertEquals("实施方案", GmPlanText.safeTitle(null));
        assertEquals("保存失败", GmPlanText.saveFailed());
        assertEquals("已保存到 手机存储/Download/plan.txt（360 字）",
                GmPlanText.savedTo("plan.txt", 360));
        assertEquals("发送文件到（微信/QQ/邮箱等）", GmPlanText.chooserTitle());
        assertEquals("分享文件失败：io", GmPlanText.shareFailed("io"));
    }
}