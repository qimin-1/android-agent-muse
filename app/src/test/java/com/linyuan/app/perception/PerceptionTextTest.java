package com.linyuan.app.perception;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 「感知树」弹窗、编辑、详情与归档固定文案的精确值（r515 收口）。 */
public class PerceptionTextTest {

    @Test
    public void mainDialogCopyIsExact() {
        assertEquals("🗺 感知树", PerceptionText.title());
        assertEquals("＋ 新建", PerceptionText.newButton());
        assertEquals("还没有记录。", PerceptionText.emptyTree());
        assertEquals("−", PerceptionText.zoomOut());
        assertEquals("＋", PerceptionText.zoomIn());
        assertEquals("⟳ 适应", PerceptionText.fit());
        assertEquals("📦 归档", PerceptionText.archiveButton());
    }

    @Test
    public void editorCopyIsExact() {
        assertEquals("标题", PerceptionText.titleLabel());
        assertEquals("内容", PerceptionText.contentLabel());
        assertEquals("新建子级 → 主标题 / 子标题", PerceptionText.newChildHeader("主标题 / 子标题"));
        assertEquals("新建主标题", PerceptionText.newRootHeader());
        assertEquals("修改：建档标准", PerceptionText.editHeader("建档标准"));
        assertEquals("标题不能空", PerceptionText.needTitle());
        assertEquals("「建档标准」是固定标准节点的保留名，换一个", PerceptionText.reservedName("建档标准"));
        assertEquals("保存失败", PerceptionText.saveFailed());
        assertEquals("已新建", PerceptionText.savedNew());
        assertEquals("已保存", PerceptionText.saved());
    }

    @Test
    public void detailCopyIsExact() {
        assertEquals("这条已经不在了", PerceptionText.gone());
        assertEquals("🗂 主标题 / 子标题", PerceptionText.pathLine("主标题 / 子标题"));
        assertEquals("（这条还没有内容）", PerceptionText.noContent());
        assertEquals("节点 #7 · 建于 2026-11-23 10:00",
                PerceptionText.nodeMeta(7, "2026-11-23 10:00", null));
        assertEquals("节点 #7 · 建于 2026-11-23 10:00 · 改于 2026-11-23 11:00",
                PerceptionText.nodeMeta(7, "2026-11-23 10:00", "2026-11-23 11:00"));
        assertEquals("节点 #7 · 建于 2026-11-23 10:00",
                PerceptionText.nodeMeta(7, "2026-11-23 10:00", ""));
        assertEquals("🔒 内置的建档标准（固定节点）：不可修改、不可删除。", PerceptionText.frameworkLock());
    }

    @Test
    public void detailActionsCopyIsExact() {
        assertEquals("＋子级", PerceptionText.addChild());
        assertEquals("修改", PerceptionText.edit());
        assertEquals("删除「建档标准」？", PerceptionText.deleteTitle("建档标准"));
        assertEquals("删除「」？", PerceptionText.deleteTitle(null));
        assertEquals("连它下面的 3 个子级一起删。", PerceptionText.subtreeNote(3));
        assertEquals("删除的内容会进归档，可以找回；归档只有你能彻底删。", PerceptionText.archiveNote());
        assertEquals("这是固定标准节点，删不掉", PerceptionText.fixedUndeletable());
        assertEquals("归档失败，没有删除", PerceptionText.archiveFailed());
        assertEquals("已移入归档（主标题 / 子标题）", PerceptionText.archived("主标题 / 子标题"));
    }

    @Test
    public void archiveCopyIsExact() {
        assertEquals("📦 归档", PerceptionText.archiveTitle());
        assertEquals("归档是空的。", PerceptionText.archiveEmpty());
        assertEquals("🗂 主标题 / 子标题", PerceptionText.cardTitle("主标题 / 子标题", "子标题"));
        assertEquals("🗂 子标题", PerceptionText.cardTitle(null, "子标题"));
        assertEquals("🗂 子标题", PerceptionText.cardTitle("", "子标题"));
        assertEquals("🗂 ", PerceptionText.cardTitle(null, null));
        assertEquals("删除于 2026-11-23 10:00 · 含 4 个节点",
                PerceptionText.cardMeta("2026-11-23 10:00", 4));
        assertEquals("…", PerceptionText.ellipsis());
        assertEquals("🔒 内置建档标准的旧拷贝（无需恢复）。", PerceptionText.fixedCopy());
    }

    @Test
    public void archiveActionsCopyIsExact() {
        assertEquals("恢复到档案树", PerceptionText.restore());
        assertEquals("这条归档读不出来了", PerceptionText.unreadable());
        assertEquals("已恢复到档案树：4 个节点", PerceptionText.restored(4));
        assertEquals("彻底删除", PerceptionText.purge());
        assertEquals("彻底删除这条归档？", PerceptionText.purgeTitle());
        assertEquals("「主标题 / 子标题」会被永久删除，这一步无法恢复。",
                PerceptionText.purgeMessage("主标题 / 子标题"));
        assertEquals("「」会被永久删除，这一步无法恢复。", PerceptionText.purgeMessage(null));
        assertEquals("已彻底删除", PerceptionText.purged());
    }

    @Test
    public void footerCopyIsExact() {
        assertEquals("⟳ 载入更早的 200 项（当前显示 500 / 共 700 项）",
                PerceptionText.loadMore(200, 500, 700));
        assertEquals("已全部列出 700 项。", PerceptionText.allListed(700));
    }
}