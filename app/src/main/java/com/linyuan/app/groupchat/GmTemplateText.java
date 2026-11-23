package com.linyuan.app.groupchat;

/**
 * 「群聊模板」选择弹窗的标题、角色摘要、自定义模板区与删除确认（r570 收口）。
 *
 * <p>内置模板的两套角色摘要（手填角色按前期/中期/收尾计数、开发角色分全程或分阶段）、
 * 自定义模板区标题与副标题、删除按钮/确认/回执都在这里；改字只改一处。
 */
public final class GmTemplateText {

    private GmTemplateText() {
    }

    public static String title() {
        return "群聊模板";
    }

    public static String subtitle() {
        return "选一个场景，自动建群并配好对应角色（模板角色默认全部参与讨论，可再调整）";
    }

    public static String tokenRoles(int total, int core, int mid, int fin, String names) {
        return "👥 " + total + " 位（前期 " + core + " / 中期 " + mid + " / 收尾 " + fin + "）：" + names;
    }

    public static String devRolesFlat(int total, String names) {
        return "👥 " + total + " 位全部参与讨论：" + names;
    }

    public static String devRolesStaged(int total, int core, int mid, int fin, String names) {
        return "👥 " + total + " 位（全程 " + core + " / 中期 " + mid + " / 收尾 " + fin + " 分阶段进场）：" + names;
    }

    public static String customHeader() {
        return "── 我自己保存的模板 ──";
    }

    public static String customSubtitle(int memberCount) {
        return "👥 " + memberCount + " 个角色 · 我自己保存的模板（点卡片建群）";
    }

    public static String deleteButton() {
        return "🗑 删除";
    }

    public static String deleteTitle() {
        return "删除模板";
    }

    public static String deleteBody(String templateTitle) {
        return "确定删除自定义模板「" + templateTitle + "」吗？";
    }

    public static String deletedToast(String templateTitle) {
        return "已删除模板「" + templateTitle + "」";
    }
}