package com.linyuan.app.groupchat;

/**
 * 系统通知与提示音的固定文案（r520 收口）。
 *
 * <p>三块：铃声名回退（跟随系统默认 / 已选铃声）、群聊结束与单聊回复两条通知、群聊请求失败通知
 * （渠道名与说明、标题、正文、续跑提示）。
 *
 * <p>内置音效表是「显示名 / raw 资源名 / 一句说明」三列；资源名同时用于 `getIdentifier`，改它等于改资源。
 */
public final class ChatNotifyText {

    private ChatNotifyText() {
    }

    // ==== 铃声名 ====

    public static String ringtoneSystem() {
        return "跟随系统默认";
    }

    public static String ringtoneChosen() {
        return "已选铃声";
    }

    public static String ringtoneName(String title) {
        return (title == null || title.isEmpty()) ? ringtoneChosen() : title;
    }

    // ==== 完成通知 ====

    public static String roomFallback() {
        return "群聊";
    }

    public static String doneSummaryFallback() {
        return "讨论已结束";
    }

    public static String groupDoneChannel() {
        return "群聊讨论已完成";
    }

    public static String groupDoneTitle(String title) {
        return "\ud83d\udcac " + title + " · 讨论结束";
    }

    public static String chatChannel() {
        return "AI 回复";
    }

    public static String chatTitle() {
        return "\ud83e\udd16 lin渊";
    }

    // ==== 内置音效 ====

    public static String[][] tones() {
        return new String[][]{
                {"叮（默认·清脆）", "tone_ding", "单音，最简洁"},
                {"叮咚（愉快）", "tone_dingdong", "双音上行，轻快"},
                {"三音上行（正式）", "tone_chime3", "C-E-G，像提示音"},
                {"啵（轻量）", "tone_pop", "短促一声，几乎不打扰"},
                {"柔和（安静）", "tone_soft", "低沉温柔，适合夜间"},
                {"完成（四音上行）", "tone_done", "明确的\"事情做完了\""},
                {"提醒（两短一长）", "tone_alert", "有\"请看这里\"的意味"},
                {"极简（最低调）", "tone_minimal", "最轻的一声"}};
    }

    public static String toneResMissingLog() {
        return "自带音效资源缺失，跳过提示音";
    }

    public static String groupLabel(boolean group) {
        return group ? "群聊" : "单聊";
    }

    public static String tonePlayedLog(String groupLabel, String toneName) {
        return "应用内提示音已播放（" + groupLabel + "，音效=" + toneName + "）";
    }

    public static String tonePlayFailedLog(String message) {
        return "应用内提示音播放失败: " + message;
    }

    // ==== 失败通知 ====

    public static String roleFallback() {
        return "某个角色";
    }

    public static String reasonFallback() {
        return "请求失败";
    }

    public static String failureText(String roleName, String reason) {
        return roleName + " 请求失败，讨论已暂停。\n" + reason
                + "\n\n回到群聊，卡片右下角点「\ud83d\udd04 重试」接着跑（会从它断掉的位置继续）。";
    }

    public static String failureChannelName() {
        return "群聊请求失败";
    }

    public static String failureChannelDesc() {
        return "群聊里某个角色的模型请求失败（讨论被暂停）时提醒";
    }

    public static String failureTitle(String roomTitle, String roleName) {
        return "\u26a0\ufe0f " + roomTitle + " · " + roleName + " 请求失败";
    }

    public static String failureContent() {
        return "讨论已暂停，点底部「▶ 继续」接着跑";
    }

    public static String failureLog(String message) {
        return "失败通知发送失败: " + message;
    }

    public static String channelDesc(boolean group) {
        return group ? "群聊讨论结束提醒" : "单聊回复提醒";
    }

    public static String notifyLog(String message) {
        return "通知失败: " + message;
    }

    public static String previewFailedLog(String message) {
        return "试听失败: " + message;
    }
}