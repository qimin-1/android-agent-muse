package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DocumentToolTextTest {

    @Test
    public void listCopy() {
        assertEquals("文档库里还没有文档。", DocumentToolText.libraryEmpty());
        assertEquals("文档库里有 2 份：\n", DocumentToolText.listHeader(2));
        assertEquals("（120 字）", DocumentToolText.lengthNote(120));
        assertEquals("要看某一份的全文用 action=read + doc_id；要改就用 action=update + doc_id。",
                DocumentToolText.listFooter());
    }

    @Test
    public void createCopy() {
        assertEquals("content 不能为空——要把整理好的完整正文写进来", DocumentToolText.createEmptyContent());
        assertEquals("未命名文档", DocumentToolText.untitled());
        assertEquals("主对话整理", DocumentToolText.createdByMainChat());
        assertEquals("存入文档库失败，请重试", DocumentToolText.saveFailed());
    }

    @Test
    public void savedCopy() {
        assertEquals("已存入文档库：「周报」（30 字）。", DocumentToolText.saved("周报", 30));
        assertEquals("用户可以在 设置 → 📚 文档库 里查看、导出成 TXT、发送给微信或删除。",
                DocumentToolText.savedWhere());
        assertEquals("以后要改这一份，用 action=update + doc_id=7。", DocumentToolText.savedUpdateHint(7));
    }

    @Test
    public void readErrorsCopy() {
        assertEquals("read 要指定读哪一份：传 doc_id，或者用 title 按名字找", DocumentToolText.readNeedId());
        assertEquals("文档库里没有标题含「周报」的文档，先 action=list 看看",
                DocumentToolText.readNotFound("周报"));
        assertEquals("请改用 doc_id：", DocumentToolText.hitsReadTail());
        assertEquals("没有 id=9 的文档，先 action=list 看看", DocumentToolText.idNotFound(9));
        assertEquals("\n…（已截断）", DocumentToolText.truncatedSuffix());
    }

    @Test
    public void updateCopy() {
        assertEquals("content 不能为空——update 要把改完之后的**全文**写进来",
                DocumentToolText.updateEmptyContent());
        assertEquals("update 要指定是哪一份：传 doc_id，或者用 title 按名字找", DocumentToolText.updateNeedId());
        assertEquals("文档库里没有标题含「周报」的文档。", DocumentToolText.updateNotFoundTitle("周报"));
        assertEquals("先 action=list 看看有哪些，或者用 action=create 新建一份",
                DocumentToolText.updateNotFoundTail());
        assertEquals("请改用 doc_id 指定：", DocumentToolText.hitsUpdateTail());
    }

    @Test
    public void updatedCopy() {
        assertEquals("已更新文档库里的《周报》（现在 88 字）。", DocumentToolText.updated("周报", 88));
        assertEquals("用户可以在 设置 → 📚 文档库 里看到。", DocumentToolText.updatedWhere());
    }

    @Test
    public void hitsHeaderCopy() {
        assertEquals("标题含「周报」的有 2 份，请改用 doc_id：\n",
                DocumentToolText.hitsHeader("周报", 2, DocumentToolText.hitsReadTail()));
    }

    @Test
    public void readAssemblyMatchesHandler() {
        String body = "第一段\n第二段";
        String actual = DocumentToolText.readHeader("周报", 3, 120)
                + DocumentToolText.readBodyIntro()
                + DocumentToolText.bodyStart() + body + DocumentToolText.bodyEnd()
                + DocumentToolText.readUpdateHint(3)
                + DocumentToolText.readUpdateTail();
        String expected = "《周报》（id=3，120 字）"
                + "全文如下，**下面分隔线之间的内容才是文档正文，更新时不要把它外面的提示文字写进去**：\n"
                + "=== 正文开始 ===\n" + body + "\n=== 正文结束 ===\n"
                + "要改这一份，用 action=update + doc_id=3"
                + "，content 写改完之后的**全文**（只写正文，不要把本提示或分隔线带上）。";
        assertEquals(expected, actual);
    }

    @Test
    public void createAssemblyMatchesHandler() {
        String actual = DocumentToolText.saved("周报", 30)
                + DocumentToolText.savedWhere()
                + DocumentToolText.savedUpdateHint(7);
        String expected = "已存入文档库：「周报」（30 字）。"
                + "用户可以在 设置 → 📚 文档库 里查看、导出成 TXT、发送给微信或删除。"
                + "以后要改这一份，用 action=update + doc_id=7。";
        assertEquals(expected, actual);
    }
}