package com.linyuan.app.voice;

/**
 * 工作音效的音色名、说明、事件名与日志（r546 收口）。
 *
 * <p>`TONES` 表里只有资源 id 是代码，音色名与听感说明都是给人看的；事件名会出现在设置页
 * 和「音效已设为」提示里。改字要同步真机设置页。
 */
public final class WorkSoundText {

    private WorkSoundText() {
    }

    // ==== 基础音色：名称 ====

    public static String toneDingLabel() {
        return "叮（清脆）";
    }

    public static String toneDingDongLabel() {
        return "叮咚（愉快）";
    }

    public static String toneChime3Label() {
        return "三音上行（正式）";
    }

    public static String tonePopLabel() {
        return "啵（极轻）";
    }

    public static String toneSoftLabel() {
        return "柔和（安静）";
    }

    public static String toneDoneLabel() {
        return "完成（四音）";
    }

    public static String toneAlertLabel() {
        return "提醒（两短一长）";
    }

    public static String toneMinimalLabel() {
        return "极简（最短）";
    }

    public static String toneRxSuccessLabel() {
        return "★ 噔噔噔（参考 Reasonix）";
    }

    public static String toneRxAttentionLabel() {
        return "★ 询问（参考 Reasonix）";
    }

    public static String toneRxToolLabel() {
        return "★ 干活（轻点）";
    }

    public static String toneRxThinkLabel() {
        return "★ 思考（最轻）";
    }

    // ==== 基础音色：听感说明 ====

    public static String toneDingDesc() {
        return "单音 A5，最简洁";
    }

    public static String toneDingDongDesc() {
        return "E5→C6 双音上行";
    }

    public static String toneChime3Desc() {
        return "C5-E5-G5，像系统提示";
    }

    public static String tonePopDesc() {
        return "0.28 秒，几乎不打扰";
    }

    public static String toneSoftDesc() {
        return "低沉温柔，适合夜间";
    }

    public static String toneDoneDesc() {
        return "C-E-G-C 上行，明确做完";
    }

    public static String toneAlertDesc() {
        return "有「请看这里」意味";
    }

    public static String toneMinimalDesc() {
        return "0.22 秒最轻一声";
    }

    public static String toneRxSuccessDesc() {
        return "E6→G6→C7 三音上行，就是那种连续感";
    }

    public static String toneRxAttentionDesc() {
        return "A6→E6 两音下行，需要你回应";
    }

    public static String toneRxToolDesc() {
        return "C7 单音极短，工具调用用";
    }

    public static String toneRxThinkDesc() {
        return "E6 极短，思考用（频繁触发）";
    }

    // ==== 事件名 ====

    public static String evTool() {
        return "工具调用";
    }

    public static String evThink() {
        return "深度思考";
    }

    public static String evReply() {
        return "生成回复";
    }

    public static String evDone() {
        return "本轮完成";
    }

    public static String evAsk() {
        return "需要你回答";
    }

    public static String evAlert() {
        return "异常告警";
    }

    public static String evUnknown() {
        return "事件";
    }

    // ==== 日志 ====

    public static String loadFailed(int sampleId, int status) {
        return "音效加载失败 sampleId=" + sampleId + " status=" + status;
    }

    public static String resourceMissing(String resName) {
        return "音效资源缺失: " + resName;
    }

    public static String preloadFailed(String message) {
        return "预加载失败: " + message;
    }

    public static String skipDisabled(String eventName) {
        return "跳过「" + eventName + "」：该事件开关未开启";
    }

    public static String skipAlreadyPlayed(String eventName) {
        return "跳过「" + eventName + "」：本轮已响过（流式事件每轮一次）";
    }

    public static String skipTooSoon(String eventName, long deltaMs, int gapMs) {
        return "跳过「" + eventName + "」：距上次仅 " + deltaMs + "ms（<" + gapMs + "ms 防重叠）";
    }

    public static String playing(String eventName, String toneLabel) {
        return "播放「" + eventName + "」音效=" + toneLabel;
    }

    public static String playFailed(String eventName, String message) {
        return "播放失败(" + eventName + "): " + message;
    }
}