package com.linyuan.app.groupchat;

/**
 * 房间「参数」页的标签、说明、校验提示与回执（r516 收口）。
 *
 * <p>五组字段：上下文/输出上限、全群消息上限、发言间隔（最短/最长 + 不用间隔开关）、语言模式、全群共享规则。
 * 校验提示统一句式「「字段名」……，请改后重试」，字段名由本类给常量，别在面板里手写。
 *
 * <p>语言模式四档顺序固定（0 全中文 / 1 英文思考+英文讨论+中文提问 / 2 英文思考+中文回复 / 3 全英文），
 * 越界一律回落到 1；按钮文案总是「当前：<档位名>」。
 */
public final class GmRoomSettingsText {

    private GmRoomSettingsText() {
    }

    // ==== 数字字段 ====

    public static String contextLabel() {
        return "总上下文上限（token）";
    }

    public static String contextNote() {
        return "整个群聊可容纳的上下文总量，默认 100 万";
    }

    public static String outputLabel() {
        return "单次输出上限（token）";
    }

    public static String outputNote() {
        return "每个角色单次发言的最大长度，默认 11 万";
    }

    public static String totalMsgsLabel() {
        return "全群消息上限（条）";
    }

    public static String totalMsgsHint() {
        return "0 = 不限";
    }

    public static String totalMsgsNote() {
        return "0 = 不限；达到后自动结束讨论";
    }

    public static String intervalLabel() {
        return "发言间隔 – 最短（秒）";
    }

    public static String intervalNote() {
        return "两次发言之间的最短等待。所有角色在「最短~最长」之间随机取值，不再整齐地同时请求上游（更能避开并发限流）";
    }

    public static String intervalMaxLabel() {
        return "发言间隔 – 最长（秒）";
    }

    public static String intervalMaxNote() {
        return "留 0 或填得比最短小 = 不随机，按最短值固定。例：最短 30、最长 60 → 30~60 秒随机触发";
    }

    public static String noInterval() {
        return "不用间隔";
    }

    public static String noIntervalNote() {
        return "打开后跳过等待，讨论节奏最快；适合不担心上游并发限流时使用";
    }

    // ==== 语言模式 ====

    public static String langLabel() {
        return "语言模式";
    }

    public static String[] langNames() {
        return new String[]{"全中文",
                "英文思考 + 英文讨论 + 中文提问（默认）",
                "英文思考 + 中文回复",
                "全英文"};
    }

    public static String langCurrent(String name) {
        return "当前：" + name;
    }

    public static String langPicked(String name) {
        return "已选「" + name + "」，点「保存设置」生效";
    }

    // ==== 全群共享规则 ====

    public static String globalPromptLabel() {
        return "全群共享规则（讨论纪律，注入每个角色）";
    }

    public static String resetRules() {
        return "恢复默认规则";
    }

    // ==== 保存 ====

    public static String save() {
        return "保存设置";
    }

    public static String saved() {
        return "已保存";
    }

    public static String logSaved(long roomId, int interval) {
        return "房间设置已保存 room=" + roomId + " interval=" + interval;
    }

    public static String screenName() {
        return "群聊 · 房间设置";
    }

    // ==== 校验字段名 ====

    public static String fieldContext() {
        return "总上下文上限";
    }

    public static String fieldTotalMsgs() {
        return "全群消息上限";
    }

    public static String fieldIntervalMin() {
        return "发言间隔（最短）";
    }

    public static String fieldIntervalMax() {
        return "发言间隔（最长）";
    }

    public static String fieldOutput() {
        return "单次输出上限";
    }

    // ==== 校验提示 ====

    public static String minValue(String field, int min, int value) {
        return "「" + field + "」不能小于 " + min + "（当前填的是 " + value + "），请改后重试";
    }

    public static String notNumber(String field, String raw) {
        return "「" + field + "」填的不是数字（" + (raw.isEmpty() ? "空" : raw) + "），请改后重试";
    }

    public static String negative(String field) {
        return "「" + field + "」不能填负数（0 = 不限），请改后重试";
    }

    public static String intervalOrder(int min) {
        return "「发言间隔最长」要大于最短（" + min + " 秒）；想固定间隔就把它填 0";
    }

    // ==== 默认规则的选型依据：角色名 ====

    public static String roleDocWriter() {
        return "技术文档师";
    }

    public static String roleCompliance() {
        return "资质代办参谋";
    }

    public static String roleAuditor() {
        return "合规审计员";
    }
}