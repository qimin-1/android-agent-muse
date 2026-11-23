package com.linyuan.app.groupchat;

/**
 * 「从角色库添加」弹窗的标题、搜索、三类候选、行内副标题与入群提示（r561 收口）。
 *
 * <p>专家/名人思维/开发角色三个分类名既用于行尾标签也用于名人判断，
 * 批量加入的 toast 会按跳过人数拼后缀；改字只改一处。
 */
public final class GmRolePickerText {

    private GmRolePickerText() {
    }

    public static String title() {
        return "从角色库添加";
    }

    public static String searchHint() {
        return "🔍 搜索角色名（如 小红书 / 马斯克）";
    }

    public static String clearSearchButton() {
        return "清搜索";
    }

    public static String selectAllButton() {
        return "全选可添加";
    }

    public static String clearAllButton() {
        return "清空选择";
    }

    public static String categoryExpert() {
        return "专家";
    }

    public static String categoryCelebrity() {
        return "名人思维";
    }

    public static String categoryDev() {
        return "开发角色";
    }

    public static String rowTitle(String icon, String name, String category) {
        return icon + " " + name + "　" + category;
    }

    public static String rowSubtitle(String description) {
        return description + "　🔍可联网";
    }

    public static String inRoomTag() {
        return "✓ 已在本群";
    }

    public static String empty() {
        return "没有匹配的角色";
    }

    public static String joinButton() {
        return "加入群聊";
    }

    public static String noSelection() {
        return "还没有勾选角色";
    }

    public static String addedToast(int added, int skippedDup) {
        String base = "已加入 " + added + " 位角色（名人思维默认待命，其余进群即参战，可随时调整）";
        return skippedDup > 0 ? base + "；跳过 " + skippedDup + " 位已在本群的" : base;
    }
}