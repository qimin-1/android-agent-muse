package com.linyuan.app.ai;

/**
 * 思考档位与参数协商的固定文案（r534 收口）。
 *
 * <p>六档中文名（简洁版与设置页版）、各服务商思考写法的说明标签、后台探测与缓存迁移日志都在这里；
 * 档位名会出现在设置页与状态行，改字必须同步改测试。
 */
public final class ReasoningText {

    /** 服务商思考写法的说明标签（与 Style.id 一一对应，日志与设置页用）。 */
    public static final String STYLE_BAILIAN = "enable_thinking + thinking_budget（阿里百炼 / 火山方舟）";
    public static final String STYLE_OPENROUTER = "reasoning_effort + reasoning:{enabled}（OpenRouter / OpenAI 标准）";
    public static final String STYLE_ANTHROPIC = "thinking:{type,budget_tokens} + effort（Anthropic 系）";
    public static final String STYLE_ZHIPU = "thinking:{type} + reasoning_effort（智谱 GLM / 部分中转）";
    public static final String STYLE_INCLUDE = "include_reasoning + reasoning_effort（部分中转）";
    public static final String STYLE_EFFORT_PLAIN = "reasoning_effort（裸传，部分中转不接受 reasoning 对象）";
    public static final String STYLE_NESTED = "reasoning:{effort}（把档位名嵌在对象里，Groq / Together 系）";
    public static final String STYLE_BUDGET = "thinking_budget（顶层整数，0 表示关闭）";
    public static final String STYLE_CHAT_TEMPLATE = "chat_template_kwargs:{enable_thinking,budget}（vLLM / Qwen 自建）";
    public static final String STYLE_OUTPUT_CONFIG = "output_config:{effort}（Anthropic 新版 / 部分中转）";

    private ReasoningText() {
    }

    /** 六档简洁名，下标即档位（0=关 … 5=Ultra）。 */
    public static String[] levelNamesSimple() {
        return new String[]{"关", "轻度", "中", "高", "极高", "Ultra"};
    }

    /** 六档设置页名，带首尾说明。 */
    public static String[] levelNamesDetailed() {
        return new String[]{"关（不思考，最快）", "轻度", "中", "高", "极高", "Ultra（最深入）"};
    }

    // ==== 后台探测 / 缓存 ====

    public static String cachedStyleInvalid() {
        return "缓存里的思考写法实测拿不到思考，已作废并重新探测";
    }

    public static String probeSuccess(String styleId, int step, int depth) {
        return "后台探测成功：" + styleId
                + "（阶梯第 " + step + "/" + depth + " 级，已缓存，下次生效）";
    }

    public static String probeAllFailed() {
        return "后台探测：所有思考参数写法都拿不到思考，标记失败缓存";
    }

    public static String probeError(String reason) {
        return "后台探测异常: " + reason;
    }

    public static String cacheMigrated(int from, int to) {
        return "思考参数缓存格式从 v" + from + " 升到 v" + to + "，旧结论已全部作废";
    }

    public static String cacheMigrationFailed(String reason) {
        return "思考参数缓存迁移失败: " + reason;
    }

    public static String cacheRestored(int count) {
        return "已从磁盘恢复 " + count + " 条思考参数记忆";
    }

    public static String cacheRestoreFailed(String reason) {
        return "恢复思考参数记忆失败: " + reason;
    }
}