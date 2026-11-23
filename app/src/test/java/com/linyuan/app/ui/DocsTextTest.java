package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 「文档库」面板固定文案的精确值（r501 收口）。 */
public class DocsTextTest {

    @Test
    public void iconsAndGlyphsAreExact() {
        assertEquals("📄", DocsText.docIcon());
        assertEquals("📖", DocsText.diaryIcon());
        assertEquals("▸", DocsText.expandGlyph());
        assertEquals("▾", DocsText.collapseGlyph());
    }

    @Test
    public void emptyStatesAndButtonsAreExact() {
        assertEquals("还没有文档。", DocsText.emptyDocs());
        assertEquals("还没有日记。", DocsText.emptyDiary());
        assertEquals("还没有群聊文档。", DocsText.emptyGroupDocs());
        assertEquals("查看内容", DocsText.peek());
        assertEquals("查看全文", DocsText.peekFull());
        assertEquals("导出文档", DocsText.export());
        assertEquals("发送文件", DocsText.share());
        assertEquals("复制全文", DocsText.copyAll());
        assertEquals("已复制全文", DocsText.copiedAll());
    }

    @Test
    public void summariesAndMetasAreExact() {
        assertEquals("共 3 份文档。这些是你发给我看的原文，提问时会按你问的话自动检索相关段落。",
                DocsText.docsSummary(3));
        assertEquals("共 2 篇。你在对话里讲自己的经历、让我整理保存的，都在这儿。",
                DocsText.diarySummary(2));
        assertEquals("共 7 份方案，分在 2 个群里。", DocsText.groupDocsSummary(7, 2));
        assertEquals("2026-11-23 10:00 · 分成 9 块供检索",
                DocsText.knowledgeMeta("2026-11-23 10:00", 9));
        assertEquals("2026-11-23 10:00 · 128 字", DocsText.charsMeta("2026-11-23 10:00", 128));
    }

    @Test
    public void titlesAndFallbacksAreExact() {
        assertEquals("📄 周报", DocsText.docTitle("周报"));
        assertEquals("📖 周三", DocsText.diaryTitle("周三"));
        assertEquals("👥 产品群", DocsText.groupTitle("产品群"));
        assertEquals("3 份", DocsText.groupCount(3));
        assertEquals("未命名文档", DocsText.unnamedDoc());
        assertEquals("未命名方案", DocsText.unnamedPlan());
        assertEquals("未命名群聊", DocsText.unnamedRoom());
    }

    @Test
    public void deleteConfirmationsAreExact() {
        assertEquals("删除这份文档？", DocsText.deleteDocTitle());
        assertEquals("周报\n共 9 块内容\n\n删除后我提问时将不再参考它（聊天记录里那条消息还在），且无法恢复。",
                DocsText.deleteDocMessage("周报", 9));
        assertEquals("已删除文档：周报", DocsText.deletedDoc("周报"));
        assertEquals("删除这篇日记？", DocsText.deleteDiaryTitle());
        assertEquals("周三\n共 128 字\n\n删除后无法恢复。", DocsText.deleteDiaryMessage("周三", 128));
        assertEquals("已删除日记：周三", DocsText.deletedDiary("周三"));
        assertEquals("删除这份方案？", DocsText.deletePlanTitle());
        assertTrue(DocsText.deletePlanMessage("方案 A")
                .endsWith("也**无法恢复**（已导出到 Download 的 TXT 不受影响）。"));
        assertTrue(DocsText.deleteUserDocMessage("文档 A")
                .endsWith("（已经导出到手机 Download 的 TXT 文件不受影响）。"));
        assertEquals("已删除", DocsText.deleted());
    }

    @Test
    public void saveAndShareMessagesAreExact() {
        assertEquals("正在生成「周报」文档…", DocsText.generatingDoc("周报"));
        assertEquals("正在生成「周三」…", DocsText.generating("周三"));
        assertEquals("已保存到 手机存储/Download/周报_1.txt（1024 字）",
                DocsText.savedTo("周报_1.txt", 1024));
        assertEquals("保存失败，请检查存储权限", DocsText.saveFailedStorage());
        assertEquals("保存失败：磁盘满", DocsText.saveFailed("磁盘满"));
        assertEquals("发送失败：没有应用", DocsText.sendFailed("没有应用"));
        assertEquals("分享失败：权限不足", DocsText.shareFailed("权限不足"));
        assertEquals("没有可用的发送应用", DocsText.noSendApp());
        assertEquals("发送「周报」", DocsText.sendTitle("周报"));
        assertEquals("发送文件到（微信/QQ/邮箱等）", DocsText.sendFileTo());
    }
}