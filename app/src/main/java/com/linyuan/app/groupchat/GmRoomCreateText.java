package com.linyuan.app.groupchat;

/**
 * 建群入口的文案：新建空白群聊、存为模板、复制群聊（r553 收口）。
 *
 * <p>默认名回退、创建/保存/复制三段的成功与失败提示、复制说明卡与「原名-副本」
 * 都在这里；复制说明会列出复制与不复制的内容，改字只改一处。
 */
public final class GmRoomCreateText {

    private GmRoomCreateText() {
    }

    public static String nameHint() {
        return "群聊名称，如：AI 创业讨论组";
    }

    public static String newRoomTitle() {
        return "新建空白群聊";
    }

    public static String createButton() {
        return "创建";
    }

    public static String defaultRoomName() {
        return "群聊";
    }

    public static String createFailed() {
        return "创建失败，请重试";
    }

    public static String createdToast() {
        return "已创建空白群聊，勾选要加入的角色（也可直接关掉，稍后在成员页再加）";
    }

    public static String needRoomFirst() {
        return "先进入一个群聊，再存为模板";
    }

    public static String noMembersToSave() {
        return "这个群还没有角色，先添加角色再存";
    }

    public static String defaultTemplateName() {
        return "我的模板";
    }

    public static String templateTitle() {
        return "💾 存为自定义模板";
    }

    public static String templateMemberChip(int count) {
        return "🧩 含当前 " + count + " 位角色";
    }

    public static String saveTemplateButton() {
        return "保存模板";
    }

    public static String templateSaved(String name) {
        return "已存为模板「" + name + "」，去「群聊模板」里能看到";
    }

    public static String saveFailed() {
        return "保存失败，请重试";
    }

    public static String saveFailedDetail(String message) {
        return "保存失败：" + message;
    }

    public static String copyName(String baseTitle) {
        return baseTitle + "-副本";
    }

    public static String duplicateTitle() {
        return "复制群聊";
    }

    public static String duplicateTip() {
        return "会复制：全部角色（人设/提示词/模型/额度/思考档位/是否参与讨论）、房间设置（上下文与输出上限、配额、发言间隔、共享规则）。\n"
                + "不会复制：聊天记录（新房间从空开始，角色用量清零，状态为待命）。";
    }

    public static String duplicateNameLabel() {
        return "新群聊名称";
    }

    public static String duplicateButton() {
        return "复制";
    }

    public static String duplicateFailed() {
        return "复制失败";
    }

    public static String duplicatedToast(String name, int members) {
        return "已复制群聊「" + name + "」（含 " + members + " 个角色，无聊天记录）";
    }
}