package com.linyuan.app.auto;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 自动回复日志行精确值（r524 收口）。 */
public class AutoReplyLogTest {

    @Test
    public void runLogsAreExact() {
        assertEquals("自动回复异常: java.lang.IllegalStateException: x",
                AutoReplyLog.exception(new IllegalStateException("x")));
        assertEquals("本轮使用时段规则自己的模型：m1（思考档位 2）",
                AutoReplyLog.ruleModel("m1", 2));
        assertEquals("应用规则模型失败（继续用全局设置）: java.lang.IllegalStateException: x",
                AutoReplyLog.ruleModelFailed(new IllegalStateException("x")));
        assertEquals("本轮结果: 完成", AutoReplyLog.result("完成"));
        assertEquals("写库失败: java.lang.IllegalStateException: x",
                AutoReplyLog.writeFailed(new IllegalStateException("x")));
    }

    @Test
    public void injectionLogsAreExact() {
        assertEquals("注入长期记忆失败: java.lang.IllegalStateException: x",
                AutoReplyLog.injectMemoryFailed(new IllegalStateException("x")));
        assertEquals("注入实体记忆失败: java.lang.IllegalStateException: x",
                AutoReplyLog.injectEntityFailed(new IllegalStateException("x")));
        assertEquals("注入知识库失败: java.lang.IllegalStateException: x",
                AutoReplyLog.injectKnowledgeFailed(new IllegalStateException("x")));
        assertEquals("注入 memory 失败: java.lang.IllegalStateException: x",
                AutoReplyLog.injectStoreFailed("memory", new IllegalStateException("x")));
        assertEquals("构建工具失败: java.lang.IllegalStateException: x",
                AutoReplyLog.buildToolsFailed(new IllegalStateException("x")));
    }

    @Test
    public void toolAndSearchLogsAreExact() {
        assertEquals("工具 open_app({\"app\":\"微信\"}) → ok",
                AutoReplyLog.toolCall("open_app", "{\"app\":\"微信\"}", "ok"));
        assertEquals("search_memory 失败: java.lang.IllegalStateException: x",
                AutoReplyLog.searchMemoryFailed(new IllegalStateException("x")));
        assertEquals("关键词搜记忆失败: java.lang.IllegalStateException: x",
                AutoReplyLog.keywordMemoryFailed(new IllegalStateException("x")));
        assertEquals("关键词搜知识库失败: java.lang.IllegalStateException: x",
                AutoReplyLog.keywordKnowledgeFailed(new IllegalStateException("x")));
        assertEquals("向量检索不可用（将只用关键词）: java.lang.IllegalStateException: x",
                AutoReplyLog.vectorUnavailable(new IllegalStateException("x")));
        assertEquals("向量搜记忆失败: java.lang.IllegalStateException: x",
                AutoReplyLog.vectorMemoryFailed(new IllegalStateException("x")));
        assertEquals("向量搜知识库失败: java.lang.IllegalStateException: x",
                AutoReplyLog.vectorKnowledgeFailed(new IllegalStateException("x")));
        assertEquals("清理临时截图 3 张（保留最新 20）", AutoReplyLog.pruned(3, 20));
        assertEquals("记录拦截失败: java.lang.IllegalStateException: x",
                AutoReplyLog.recordBlockedFailed(new IllegalStateException("x")));
        assertEquals("发提醒通知失败: java.lang.IllegalStateException: x",
                AutoReplyLog.notifyBlockedFailed(new IllegalStateException("x")));
    }
}