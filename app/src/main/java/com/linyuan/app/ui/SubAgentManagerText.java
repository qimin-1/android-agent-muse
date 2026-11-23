package com.linyuan.app.ui;

import com.linyuan.app.ai.ReasoningNegotiator;

/**
 * 「子智能体」管理面板的固定文案（r509 收口）：列表、编辑器、提示词全屏编辑、工具授权与任务记录。
 *
 * <p>删除/清空属于不可恢复操作，确认标题与正文单独成方法；保存回执有三种说法（锁定态 / 普通 / 未选模型），
 * 由 {@link #saveToast(String, boolean, boolean)} 统一裁决。改字必须同步改测试。
 */
public final class SubAgentManagerText {

    private SubAgentManagerText() {
    }

    // ==== 通用标点 ====

    public static String ellipsis() {
        return "…";
    }

    public static String listSep() {
        return "、";
    }

    public static String andMore() {
        return " 等";
    }

    /** 任务记录每行「标签：正文」。 */
    public static String logLine(String label, String body) {
        return label + "：" + (body == null ? "" : body);
    }

    // ==== 管理列表 ====

    public static String title() {
        return "🧩 子智能体";
    }

    public static String newButton() {
        return "＋ 新建";
    }

    public static String empty() {
        return "还没有";
    }

    public static String cardName(String name, boolean usable) {
        return "🤖 " + name + (usable ? "" : "（还没配好）");
    }

    public static String logButton() {
        return "记录";
    }

    public static String deleteTitle() {
        return "删除子智能体";
    }

    public static String deleteMessage(String name, String agentName) {
        return "「" + name + "」会从「" + agentName + "」手下移除，不可恢复。";
    }

    public static String deletedToast() {
        return "已删除";
    }

    // ==== 编辑器：标题与保存 ====

    public static String editorTitleNew() {
        return "新建子智能体";
    }

    public static String editorTitleEdit(String name, boolean locked) {
        return locked ? "编辑：" + name + "（提示词正文只读）" : "编辑：" + name;
    }

    public static String nameRequired() {
        return "先给它起个名字";
    }

    public static String nameDuplicate(String name) {
        return "已经有一个叫「" + name + "」的了，换个名字";
    }

    public static String modelNeedsBaseUrl() {
        return "这个模型没带服务商地址，重新选一次";
    }

    public static String saveToast(String name, boolean hasModel, boolean locked) {
        if (!hasModel) {
            return "已保存 " + name + "（还没选模型，它暂时不能干活）";
        }
        return locked ? "已保存「" + name + "」（提示词正文没动）" : "已保存：" + name;
    }

    // ==== 编辑器：表单标签与占位 ====

    public static String nameLabel() {
        return "名字";
    }

    public static String nameHint() {
        return "比如：新闻搜索员";
    }

    public static String purposeLabel() {
        return "用途";
    }

    public static String purposeHint() {
        return "比如：查最新的科技/财经新闻，只要最近三天的";
    }

    public static String modelLabel() {
        return "服务商 / 模型";
    }

    public static String modelValue(String model) {
        return model + "  ▾";
    }

    public static String modelPlaceholder() {
        return "选服务商和模型  ▾";
    }

    public static String thinkLabel() {
        return "思考档位";
    }

    public static String thinkValue(String label) {
        return label + "  ▾";
    }

    public static String providerDefault() {
        return "跟服务商默认";
    }

    public static String providerDefaultSub() {
        return "不指定，由服务商决定怎么思考";
    }

    /** 思考档位列表的副标题：关 / 最深 / 其余。 */
    public static String thinkLevelSub(int level) {
        if (level == ReasoningNegotiator.LEVEL_OFF) {
            return "不思考，最快最省";
        }
        return level == ReasoningNegotiator.LEVEL_MAX ? "Ultra：最深，最慢但最稳" : "越深越慢";
    }

    public static String thinkPickerTitle() {
        return "子智能体的思考档位";
    }

    public static String ctxLabel() {
        return "上下文（token）";
    }

    public static String toolsLabel() {
        return "工具权限";
    }

    public static String toolsNone() {
        return "没给工具  ▾";
    }

    public static String toolsValue(int count, String names) {
        return count + " 个：" + names + "  ▾";
    }

    public static String promptLabel(boolean locked) {
        return locked ? "提示词正文（代码内置 · 只读）" : "提示词";
    }

    public static String promptHint() {
        return "比如：只找最近三天内的新闻；每条给出标题、发布时间、链接和一句话摘要；"
                + "找不到就直说，不要编。";
    }

    public static String promptToggle(boolean locked) {
        return locked ? "⤢ 查看" : "⤢ 放大";
    }

    public static String promptToggleDesc(boolean locked) {
        return locked ? "查看全文" : "放大编辑";
    }

    public static String appendLabel() {
        return "追加要求";
    }

    // ==== 提示词全屏编辑 ====

    public static String charCount(int chars) {
        return chars + " 字";
    }

    public static String promptEditorTitle(boolean readOnly) {
        return readOnly ? "查看提示词（只读）" : "编辑提示词";
    }

    // ==== 工具授权 ====

    public static String toolsTitle() {
        return "工具授权";
    }

    public static String onlyWeb() {
        return "只要联网";
    }

    // ==== 任务记录 ====

    public static String logTitle(String name) {
        return "📒 " + name;
    }

    public static String clearButton() {
        return "清空";
    }

    public static String clearTitle() {
        return "清空记录";
    }

    public static String clearMessage(String name) {
        return "「" + name + "」的全部任务记录会被删掉，不可恢复。";
    }

    public static String clearedToast() {
        return "已清空";
    }

    public static String logCaller() {
        return "委托方";
    }

    public static String logTask() {
        return "任务";
    }

    public static String logResult() {
        return "结果";
    }

    public static String outcome(String outcome) {
        if ("ok".equals(outcome)) {
            return "成功";
        }
        return "part".equals(outcome) ? "部分完成" : "失败";
    }

    public static String logSummary() {
        return "交付";
    }

    public static String logLesson() {
        return "教训";
    }

    public static String logNode(int index, String type) {
        return "节点 " + index + " · " + type;
    }
}