package com.linyuan.app.groupchat;

/**
 * 群聊实时成员卡片的界面文案（r593 收口）：正在输入后缀、三段分区标题、
 * 降级计数与降级行前缀。
 *
 * <p>「发言：/发言:」是流里的协议标记、「思考」正则是解析规则，都不是界面文案，留在调用方。
 */
public final class GmLiveMemberCardText {

    private GmLiveMemberCardText() {
    }

    public static String typingSuffix() {
        return "  ✍️ 正在输入…";
    }

    public static String adminThinking() {
        return "\ud83e\uddd1\u200d\u2708\ufe0f 管理员 思考中…";
    }

    public static String thoughtTag() {
        return "💭 思考过程";
    }

    public static String toolTag() {
        return "🔧 工具调用";
    }

    public static String replyTag() {
        return "💬 回复";
    }

    public static String fallbackCount(int fallback, int total) {
        return "（" + fallback + "/" + total + " 条降级）";
    }

    public static String degradedPrefix() {
        return "⚠ 降级 · ";
    }
}