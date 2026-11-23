package com.linyuan.app.ai;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class ReasoningTextTest {

    @Test
    public void simpleLevelNames() {
        assertArrayEquals(new String[]{"关", "轻度", "中", "高", "极高", "Ultra"},
                ReasoningText.levelNamesSimple());
    }

    @Test
    public void detailedLevelNames() {
        assertArrayEquals(new String[]{"关（不思考，最快）", "轻度", "中", "高", "极高", "Ultra（最深入）"},
                ReasoningText.levelNamesDetailed());
    }

    @Test
    public void styleLabels() {
        assertEquals("enable_thinking + thinking_budget（阿里百炼 / 火山方舟）", ReasoningText.STYLE_BAILIAN);
        assertEquals("reasoning_effort + reasoning:{enabled}（OpenRouter / OpenAI 标准）",
                ReasoningText.STYLE_OPENROUTER);
        assertEquals("thinking:{type,budget_tokens} + effort（Anthropic 系）", ReasoningText.STYLE_ANTHROPIC);
        assertEquals("thinking:{type} + reasoning_effort（智谱 GLM / 部分中转）", ReasoningText.STYLE_ZHIPU);
        assertEquals("include_reasoning + reasoning_effort（部分中转）", ReasoningText.STYLE_INCLUDE);
        assertEquals("reasoning_effort（裸传，部分中转不接受 reasoning 对象）", ReasoningText.STYLE_EFFORT_PLAIN);
        assertEquals("reasoning:{effort}（把档位名嵌在对象里，Groq / Together 系）", ReasoningText.STYLE_NESTED);
        assertEquals("thinking_budget（顶层整数，0 表示关闭）", ReasoningText.STYLE_BUDGET);
        assertEquals("chat_template_kwargs:{enable_thinking,budget}（vLLM / Qwen 自建）",
                ReasoningText.STYLE_CHAT_TEMPLATE);
        assertEquals("output_config:{effort}（Anthropic 新版 / 部分中转）", ReasoningText.STYLE_OUTPUT_CONFIG);
    }

    @Test
    public void probeLogsCopy() {
        assertEquals("缓存里的思考写法实测拿不到思考，已作废并重新探测", ReasoningText.cachedStyleInvalid());
        assertEquals("后台探测成功：bailian（阶梯第 2/3 级，已缓存，下次生效）",
                ReasoningText.probeSuccess("bailian", 2, 3));
        assertEquals("后台探测：所有思考参数写法都拿不到思考，标记失败缓存", ReasoningText.probeAllFailed());
        assertEquals("后台探测异常: timeout", ReasoningText.probeError("timeout"));
    }

    @Test
    public void cacheLogsCopy() {
        assertEquals("思考参数缓存格式从 v1 升到 v2，旧结论已全部作废", ReasoningText.cacheMigrated(1, 2));
        assertEquals("思考参数缓存迁移失败: disk", ReasoningText.cacheMigrationFailed("disk"));
        assertEquals("已从磁盘恢复 7 条思考参数记忆", ReasoningText.cacheRestored(7));
        assertEquals("恢复思考参数记忆失败: disk", ReasoningText.cacheRestoreFailed("disk"));
    }
}