package com.linyuan.app.core;

import com.linyuan.app.data.AssistantMemory;
import com.linyuan.app.perception.MemoryDim;

import java.util.Locale;

/** 记忆面板的卡片元信息、侧别标签、筛选菜单与十维说明文案。 */
public final class MemoryPanelText {

    private MemoryPanelText() { }

    public static String archivedTitle(int count) {
        return "📦 已归档的记忆（" + count + " 条）";
    }

    public static String archivedMeta(boolean assistant, String category, String date, int useCount) {
        return (assistant ? "🤖 助手·" : "👤 用户·") + categoryOrOther(category)
                + " · " + date + " · 召回 " + useCount + " 次";
    }

    public static String categoryOrOther(String category) {
        return category == null ? "其他" : category;
    }

    public static String assistantStoreTag(String tag) {
        return tag.isEmpty() ? "" : tag + " · ";
    }

    public static String selfStoreTag() {
        return "🪞 它的 · ";
    }

    public static String userStoreTag() {
        return "👤 用户 · ";
    }

    public static String cardMeta(String storeTag, String category, String date, boolean pinned,
                                  double shown, double importance, int useCount) {
        return storeTag + categoryOrOther(category) + " · " + date
                + (pinned ? " · 已置顶" : "")
                + " · ⭐ " + String.format(Locale.CHINA, "%.2f", shown)
                + "（重要 " + String.format(Locale.CHINA, "%.1f", importance)
                + " · 召回 " + useCount + " 次）";
    }

    public static String memoryFilterTitle() {
        return "记忆（筛选）";
    }

    public static String assistantFilterTitle() {
        return "助手记忆（筛选）";
    }

    public static String[] userFilterItems(String[] dims) {
        String[] out = new String[4 + dims.length];
        out[0] = "📋 全部";
        out[1] = "📌 只看置顶";
        out[2] = "🪞 它的记忆（自述）";
        for (int i = 0; i < dims.length; i++) {
            out[3 + i] = "· " + dims[i];
        }
        out[3 + dims.length] = "📦 已归档";
        return out;
    }

    public static String[] userFilterSubs(String[] dims) {
        String[] out = new String[4 + dims.length];
        out[0] = "不筛选，把所有记忆都列出来";
        out[1] = "只列出我标记为置顶的记忆";
        out[2] = "AI 给自己写的私人笔记，按十维归类";
        for (int i = 0; i < dims.length; i++) {
            out[3 + i] = userDimHint(dims[i]);
        }
        out[3 + dims.length] = "很久没用、已被自动归档的记忆（可恢复）";
        return out;
    }

    public static String[] assistantFilterItems() {
        return new String[]{"📋 全部", "📌 只看置顶", "🗂 序", "📋 事", "⚖️ 判", "🪞 自述", "📦 已归档"};
    }

    public static String[] assistantFilterSubs() {
        return new String[]{
                "助手全部的长期记忆",
                "只列出置顶的条目",
                "偏好 / 惯例 / 规则 / 技能——长期成立、每次开工必读",
                "做过的事与结果——需要时检索",
                "关键判断与规则变更史——改规则前先查",
                "它给自己写的私人笔记",
                "很久没用、已被自动归档的记忆（可恢复）"};
    }

    public static String assistantStoreEmpty(String tag) {
        return tag + " 还没有东西";
    }

    public static String assistantEmpty() {
        return "助手记忆：还没有东西";
    }

    public static String userEmpty() {
        return "没有符合条件的记忆";
    }

    public static String selfStoreEmpty() {
        return "它的记忆：还没有写东西";
    }

    public static String userDimEmpty(String dim) {
        return dim + "：没有符合条件的条目";
    }

    public static String longTermEmpty() {
        return "长期记忆：没有符合条件的条目";
    }

    public static String restoreSelected() {
        return "恢复选中";
    }

    public static String deleteSelected() {
        return "删除选中";
    }

    public static String selectAll() {
        return "全选";
    }

    public static String invert() {
        return "反选";
    }

    public static String clear() {
        return "清空";
    }

    public static String archivedOverflow(int shown, int total) {
        return "列表显示最近 " + shown + " 条，共 " + total + " 条";
    }

    public static String archivedEmpty() {
        return "还没有归档的记忆。";
    }

    public static String restoreUse() {
        return "恢复使用";
    }

    public static String restored() {
        return "已恢复到记忆库";
    }

    public static String deleteForever() {
        return "永久删除";
    }

    public static String deleteForeverTitle() {
        return "永久删除这条记忆？";
    }

    public static String deleteForeverMessage(String preview) {
        return preview + "\n\n这是从归档里彻底删除，无法恢复。";
    }

    public static String pickCount(int picked, int total) {
        return "已选 " + picked + " / 共 " + total;
    }

    public static String restoreSelectedTitle(int count) {
        return "恢复选中的 " + count + " 条记忆？";
    }

    public static String restoreSelectedMessage() {
        return "它们会回到记忆库、重新参与对话注入。";
    }

    public static String restoreConfirm() {
        return "恢复";
    }

    public static String restoredCount(int count) {
        return "已恢复 " + count + " 条到记忆库";
    }

    public static String deleteSelectedTitle(int count) {
        return "永久删除选中的 " + count + " 条记忆？";
    }

    public static String deleteSelectedMessage() {
        return "这是从归档里彻底删除，无法恢复。";
    }

    public static String deletedCount(int count) {
        return "已永久删除 " + count + " 条";
    }

    public static String pin() {
        return "置顶";
    }

    public static String unpin() {
        return "取消置顶";
    }

    public static String deleteTitle() {
        return "删除这条记忆？";
    }

    public static String deleteMessage(String preview) {
        return preview + "\n\n删除后无法恢复。";
    }

    public static String deleted() {
        return "已删除";
    }

    public static String userTab() {
        return "用户";
    }

    public static String assistantTab() {
        return "助手记忆";
    }

    public static String filterLabel(boolean pinnedOnly, String storeFilter) {
        if (pinnedOnly) {
            return "📌 只看置顶";
        }
        if ("memory".equals(storeFilter)) {
            return "🧠 这一侧的";
        }
        if (storeFilter != null && MemoryDim.isUserDim(storeFilter)) {
            return "· " + storeFilter;
        }
        if (AssistantMemory.STORE_ORDER.equals(storeFilter)) {
            return "🗂 序";
        }
        if (AssistantMemory.STORE_EPISODE.equals(storeFilter)) {
            return "📋 事";
        }
        if (AssistantMemory.STORE_JUDGE.equals(storeFilter)) {
            return "⚖️ 判";
        }
        if (AssistantMemory.STORE_SELF.equals(storeFilter)) {
            return "🪞 自述";
        }
        if ("self".equals(storeFilter)) {
            return "🪞 自述";
        }
        return "🧠 这一侧的";
    }

    public static String userDimHint(String dim) {
        if ("称呼".equals(dim)) {
            return "该叫他什么、他让你怎么自称";
        }
        if ("身份".equals(dim)) {
            return "他是谁：职业、背景、本事、经历";
        }
        if ("性格".equals(dim)) {
            return "他的性格、思维方式、做决定的路子";
        }
        if ("沟通".equals(dim)) {
            return "他喜欢你怎么跟他说话";
        }
        if ("偏好".equals(dim)) {
            return "他喜欢什么、讨厌什么、忌讳什么";
        }
        if ("学习".equals(dim)) {
            return "他想学什么、正在学什么";
        }
        if ("工作方式".equals(dim)) {
            return "他希望你怎么办事、要报告到什么程度";
        }
        if ("目标".equals(dim)) {
            return "他想要什么、在做什么东西";
        }
        if ("环境".equals(dim)) {
            return "他的设备、网络、在用的服务和工具";
        }
        if ("纠正".equals(dim)) {
            return "他纠正过你的事（最重要）";
        }
        if ("安全".equals(dim)) {
            return "他强调过的安全底线、不能碰的东西";
        }
        if ("重要".equals(dim)) {
            return "重要的日子、重要的人、要替他办的事";
        }
        return "你替他记下的结论";
    }
}