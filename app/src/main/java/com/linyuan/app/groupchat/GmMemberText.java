package com.linyuan.app.groupchat;

/**
 * 群成员页与角色编辑弹窗的固定文案（r512 收口）。
 *
 * <p>三块：成员列表（标题行、三枚工具按钮、成员卡的名字/阶段/模型/思考标签/配额与上下文用量、参与状态与内置标记）、
 * 角色编辑器（八个字段的标签与提示、服务商/模型两个下拉、思考档位行、联网开关、校验）、删除确认。
 *
 * <p>成员卡里「思考」有两种写法：卡片副标题用短名（思考高），编辑器按钮用档位全名，别混用。
 */
public final class GmMemberText {

    private GmMemberText() {
    }

    // ==== 列表头与工具条 ====

    public static String title() {
        return "\ud83d\udc65 群成员";
    }

    public static String saveTemplate() {
        return "\ud83d\udcbe 存为模板";
    }

    public static String addRole() {
        return "添加角色";
    }

    public static String batchButton() {
        return "批量勾选";
    }

    public static String customButton() {
        return "自定义";
    }

    // ==== 成员卡 ====

    public static String defaultAvatar() {
        return "\ud83e\udd16";
    }

    public static String memberName(String avatar, String name) {
        return (avatar == null ? defaultAvatar() : avatar) + " " + name;
    }

    public static String phaseTag(int phase) {
        if (phase == 1) {
            return " · \ud83d\udccc中期进场";
        }
        return phase == 2 ? " · \ud83d\udccc收尾进场" : "";
    }

    /** 成员卡副标题里的思考短名（索引 0..5）。 */
    public static String thinkShort(int level) {
        String[] names = new String[]{"思考关", "思考轻度", "思考中", "思考高", "思考极高", "思考Ultra"};
        int idx = level;
        if (idx < 0) {
            idx = 0;
        }
        if (idx >= names.length) {
            idx = names.length - 1;
        }
        return names[idx];
    }

    public static String memberMeta(String roleDesc, String phaseTag, String model, boolean canSearch,
                                    String thinkShort) {
        return (roleDesc == null ? "" : roleDesc) + phaseTag
                + "\n模型：" + (model == null ? "-" : model)
                + (canSearch ? " · \ud83d\udd0d可联网" : "")
                + " · \ud83e\udde0" + thinkShort;
    }

    public static String quota(int spoken, int maxMsgs, int usedMsgs) {
        if (maxMsgs > 0) {
            return spoken + "/" + maxMsgs + " 条（正式发言；共激活 " + usedMsgs + " 次）";
        }
        return spoken + " 条（不限；共激活 " + usedMsgs + " 次）";
    }

    public static String usageWithCtx(String quota, String ownTok, String ctxNow, String ctxLimit, String remain) {
        return "\ud83d\udcca 已发言 " + quota + " · 本人累计 " + ownTok + " tok\n"
                + "\ud83e\udde0 上次读入上下文 " + ctxNow + " / " + ctxLimit + " tok"
                + "（剩余 " + remain + "）";
    }

    public static String usageNoCtx(String quota, String ownTok) {
        return "\ud83d\udcca 已发言 " + quota + " · 本人累计 " + ownTok + " tok\n"
                + "\ud83e\udde0 本轮尚未调用（还没有读到任何上下文）";
    }

    public static String pauseDiscussion() {
        return "暂停讨论";
    }

    public static String joinDiscussion() {
        return "参与讨论";
    }

    public static String thinkButton(String levelName) {
        return "\ud83e\udde0 " + levelName;
    }

    public static String builtinLabel() {
        return "内置";
    }

    public static String emptyList() {
        return "还没有成员。";
    }

    // ==== 角色编辑器 ====

    public static String editorTitle(boolean isNew) {
        return isNew ? "添加角色" : "编辑角色";
    }

    public static String nameLabel() {
        return "角色名";
    }

    public static String nameHint() {
        return "如：资料员、战略专家";
    }

    public static String avatarLabel() {
        return "头像 emoji";
    }

    public static String avatarHint() {
        return "如：\ud83d\udd0d \ud83e\udde0 \ud83d\udd34 ✍️";
    }

    public static String descLabel() {
        return "身份定位";
    }

    public static String descHint() {
        return "一句话说明这个角色负责什么";
    }

    public static String promptLabel() {
        return "角色提示词";
    }

    public static String promptHint() {
        return "详细说明它的思考方式和发言风格";
    }

    public static String baseLabel() {
        return "请求地址（点下面「切换服务商」自动填）";
    }

    public static String baseHint() {
        return "OpenAI 兼容地址";
    }

    public static String keyLabel() {
        return "API Key（点下面「切换服务商」自动填）";
    }

    public static String keyHint() {
        return "留空用默认";
    }

    public static String modelLabel() {
        return "模型（可点下拉选择）";
    }

    public static String modelHint() {
        return "如 deepseek-v4-flash-0731";
    }

    public static String quotaLabel() {
        return "发言上限（条，按正式发言计；沉默轮不吃配额）";
    }

    public static String quotaHint() {
        return "0 = 不限";
    }

    public static String quotaDefault() {
        return "0";
    }

    public static String providerDrop() {
        return "\ud83c\udfe2 切换服务商  ▾";
    }

    public static String modelDrop() {
        return "\ud83e\udd16 选择模型  ▾";
    }

    public static String noProviders() {
        return "还没有服务商，先去「\ud83c\udfe2 服务商」添加";
    }

    public static String thinkRow(String levelName) {
        return "\ud83e\udde0 思考档位：" + levelName + "  ▾";
    }

    public static String searchLabel() {
        return "允许联网搜索";
    }

    public static String needName() {
        return "请填角色名";
    }

    // ==== 删除确认 ====

    public static String deleteTitle() {
        return "删除角色";
    }

    public static String deleteMessage(String name) {
        return "将删除「" + (name == null ? "该角色" : name) + "」。\n\n它的历史发言会保留在群聊记录里，但之后不再参与讨论。";
    }
}