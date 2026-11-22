package com.linyuan.app.core;

/** 群聊导出文本的角色标签、分段标题与成员兜底名。 */
public final class GmExportText {

    private GmExportText() { }

    public static String roleLabel(boolean user) {
        return user ? "我" : "AI";
    }

    public static String groupHeader() {
        return "\n=== 群聊记录（多人讨论）===\n";
    }

    public static String memberFallback() {
        return "成员";
    }

    public static String docGenerated(long docId, String title) {
        return "文档已生成 id=" + docId + " title=" + (title == null ? "?" : title);
    }

    public static String finalizeLabel() {
        return "定稿";
    }
}
