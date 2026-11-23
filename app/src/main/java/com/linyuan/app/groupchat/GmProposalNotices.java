package com.linyuan.app.groupchat;

/**
 * User-facing text for applying a batch of admin proposals.
 *
 * <p>The order of operations and the fail-fast rule are stated once here so the
 * confirmation dialog and the result toasts cannot drift apart.
 */
final class GmProposalNotices {

    private GmProposalNotices() { }

    static String confirmTitle(int total) {
        return "确认应用全部 " + total + " 项？";
    }

    static String confirmBody() {
        return "将按这个顺序依次生效：先添加角色 → 再排发言顺序 → 最后改配置。\n\n"
                + "中途某一项失败会停下并告诉你停在哪一项，后面的不会继续。";
    }

    static String failedAt(int itemNumber, String error) {
        return "第 " + itemNumber + " 项失败：" + error + "（后面的没有应用）";
    }

    static String appliedAll(int total) {
        return "已应用全部 " + total + " 项";
    }

    static String applyAllLabel() {
        return "应用全部";
    }

    static String addedRoles(int count, String names) {
        return "添加 " + count + " 位角色：" + names;
    }

    static String addedRole(String names) {
        return "添加角色「" + names + "」";
    }
}