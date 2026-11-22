package com.linyuan.app.groupchat;

/** 群聊的纯规则：角色分组、区块 key、反馈分类、提案排序/名称、问题归一化。 */
final class GroupChatRules {

    private GroupChatRules() { }

    static final String[] CHALLENGER_KEYS = {
            "质疑", "核查", "可行性", "逻辑架构", "测试", "审查", "审计", "安全", "合规", "法务", "法律", "防呆", "苏格拉底", "塔勒布"
    };

    static final String[] SUMMARIZER_KEYS = {
            "总协调", "统筹", "技术文档", "全局参谋", "风险定级", "决策分析"
    };

    static int roleGroupOf(String name) {
        if (name == null) return 0;
        for (String k : SUMMARIZER_KEYS) if (name.contains(k)) return 2;
        for (String k : CHALLENGER_KEYS) if (name.contains(k)) return 1;
        return 0;
    }

    static String sectionKey(long msgId, String section) {
        return msgId + "|" + section;
    }

    static String[] feedbackCategoryText(String category) {
        if (category == null) return new String[]{"\u2753 异常", "异常"};
        switch (category) {
            case "bug": return new String[]{"\ud83d\udc1b BUG", "BUG"};
            case "suggestion": return new String[]{"\ud83d\udca1 建议", "改进建议"};
            case "tool": return new String[]{"\ud83e\uddf0 求工具", "想要的新工具"};
            case "order": return new String[]{"\ud83d\udd22 顺序", "发言顺序建议"};
            default: return new String[]{"\u2753 异常", "异常"};
        }
    }

    static int kindPriority(String kind) {
        if ("add_member".equals(kind)) return 0;
        if ("order".equals(kind)) return 1;

        if ("remove_member".equals(kind)) return 3;
        return 2;
    }

    static String kindNameOf(String kind) {
        if ("add_member".equals(kind)) return "\u2795 添加角色";
        if ("order".equals(kind)) return "\ud83d\udd22 发言顺序";
        if ("remove_member".equals(kind)) return "\ud83d\uddd1 移除角色";
        return "\u2699 专家配置";
    }

    static boolean containsAnyWord(String text, String[] words) {
        if (text == null || text.isEmpty()) return false;
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }

    static String normalizeQuestion(String q) {
        if (q == null) return "";
        String s = q.replaceAll("[\\s\\p{Punct}，。、；：？！「」『』（）《》…—·~【】]", "");
        s = s.replace("*", "").replace("#", "").replace("`", "");
        s = s.replaceAll("[的了呢吗是你您请]", "");
        return s.toLowerCase(java.util.Locale.ROOT);
    }
}
