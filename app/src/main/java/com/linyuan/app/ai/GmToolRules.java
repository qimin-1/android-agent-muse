package com.linyuan.app.ai;

import java.util.Locale;

/** 群聊成员工具的两条纯规则：失败计数与反馈分类。 */
public final class GmToolRules {

    /** 这些工具「没办成」不算工具失败（用户没答、已记录、已标记沉默等都属正常流程）。 */
    private static final String[] NEVER_FAILS = {
            "ask_user", "report_to_user", "read_questions",
            "search_user_archive", "fetch_user_archive", "remember_research",
            "search_material_pool", "fetch_material_pool",
            "confirm_convergence", "pass_round"
    };

    private GmToolRules() {
    }

    /**
     * @param name   工具名
     * @param result 工具返回的 JSON 文本（可能为 null）
     */
    public static boolean countsAsToolFailure(String name, String result) {
        if (result == null) return false;
        if (!result.contains("\"error\"") && !result.contains("已取消")) return false;
        for (String exempt : NEVER_FAILS) {
            if (exempt.equals(name)) return false;
        }
        return true;
    }

    /** 把模型给的反馈分类归一到 bug / tool / suggestion / order / issue，空值默认 issue。 */
    public static String feedbackCategory(String raw) {
        String cat = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (cat.isEmpty()) return "issue";
        if (cat.contains("bug") || cat.contains("故障") || cat.contains("错误")) return "bug";
        if (cat.contains("tool") || cat.contains("工具") || cat.contains("功能")) return "tool";
        if (cat.contains("suggest") || cat.contains("建议") || cat.contains("改进")) return "suggestion";
        if (cat.contains("order") || cat.contains("顺序") || cat.contains("位置")) return "order";
        return "issue";
    }
}
