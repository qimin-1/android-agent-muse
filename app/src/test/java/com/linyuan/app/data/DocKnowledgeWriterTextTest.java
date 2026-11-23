package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r573：锁定知识库写入/补录/回填的日志与回执文案。 */
public class DocKnowledgeWriterTextTest {

    @Test
    public void writeFlow() {
        assertEquals("知识库分片算向量失败（该片将无向量，仅关键词可搜）: timeout",
                DocKnowledgeWriterText.embedFailLog("timeout"));
        assertEquals("文档已写入知识库: 合同.pdf (3 块)",
                DocKnowledgeWriterText.savedLog("合同.pdf", 3));
        assertEquals("已记入知识库：合同.pdf（3 块），以后提问会自动检索",
                DocKnowledgeWriterText.savedToast("合同.pdf", 3));
        assertEquals("写入知识库失败: disk full", DocKnowledgeWriterText.writeFailLog("disk full"));
    }

    @Test
    public void repairFlow() {
        assertEquals("历史文档补录完成，共 5 份", DocKnowledgeWriterText.repairDoneLog(5));
        assertEquals("已把以前发过的 5 份文档补进知识库（以后提问会自动检索）",
                DocKnowledgeWriterText.repairToast(5));
        assertEquals("补录失败: oom", DocKnowledgeWriterText.repairFailLog("oom"));
    }

    @Test
    public void backfillFlow() {
        assertEquals("回填文档发送时间完成，改了 7 行", DocKnowledgeWriterText.backfillDoneLog(7));
        assertEquals("回填文档发送时间失败: locked",
                DocKnowledgeWriterText.backfillFailLog("locked"));
        assertEquals("silent 写入失败: no space", DocKnowledgeWriterText.silentFailLog("no space"));
    }

    @Test
    public void marks() {
        assertEquals("（文档过长已截断）", DocKnowledgeWriterText.truncatedMark());
        assertEquals("【文档：", DocKnowledgeWriterText.wrapperOpen());
    }
}