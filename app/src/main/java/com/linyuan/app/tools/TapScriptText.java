package com.linyuan.app.tools;

import java.util.Locale;

/** tap_script 工具的回执、失败说明、列表说明与删除确认文案。 */
public final class TapScriptText {

    private TapScriptText() { }

    public static String unknownAction(String action) {
        return "未知 action：" + action;
    }

    public static String noPointsYet() {
        return "还没有录过任何点位";
    }

    public static String pointNotFound(long id) {
        return "找不到 id=" + id + " 的点位";
    }

    public static String updated(long id, String label, String desc) {
        return "已更新点位 " + id + "："
                + (label.isEmpty() ? "" : "名字=" + label + " ")
                + (desc.isEmpty() ? "" : "说明=" + desc);
    }

    public static String coordsOutOfRange() {
        return "x/y 要在 0-100 之间";
    }

    public static String defaultPointLabel() {
        return "点位";
    }

    public static String savePointFailed() {
        return "保存点位失败";
    }

    public static String pointRecorded(long id, double x, double y, String pkg) {
        return String.format(Locale.CHINA, "已记下点位 %d（%d%%,%d%%，%s）",
                id, Math.round(x), Math.round(y), pkg);
    }

    public static String noPointsGlobal() {
        return "还没有录过任何点击点位。可以让用户说「进入录制模式」，你调 start_recording。";
    }

    public static String noPointsInApp(String pkg) {
        return "这个应用（" + pkg + "）下还没有录过点位。"
                + "注意：录制时若没拿到前台包名（比如刚开录制就点），点位会存在**无包名**下，"
                + "不带 package 再 list 一次能看到。";
    }

    public static String listNote() {
        return "x/y 是屏幕百分比坐标。要执行某条用 run（可只给 id，或给 flow 按顺序全走）。"
                + "package 是录制时的前台应用；为空表示当时没取到（点位仍可用，只是不能按应用筛）。"
                + "点位只在录制时那个界面/那个应用里可靠，换页面后点了没反应就用 read_screen 看真实状态。";
    }

    public static String accessibilityOff() {
        return "无障碍服务当前没开启，点位点击没法执行。"
                + "请让用户到 系统设置 → 无障碍 → 已下载的服务 → lin渊无障碍控制 打开开关"
                + "（有些系统在 App 更新/被清理后台后会自己把开关关掉，需要重新打开一次）。"
                + "开好了再让我点。";
    }

    public static String flowNotFound(String flow) {
        return "没有叫「" + flow + "」的流程";
    }

    public static String stepFailed(int step, String label) {
        return "第 " + step + " 步（" + label + "）点击失败，已停住。"
                + "当前界面可能不是录制时那个页面，先用 read_screen 看一下再决定。";
    }

    public static String flowNote(int done) {
        return "已按顺序点完 " + done + " 步。每步之间停了约 0.9 秒等页面响应；"
                + "点完用 read_screen 或 take_screenshot 确认结果。";
    }

    public static String needIdOrFlow() {
        return "要给 id 或 flow";
    }

    public static String tapFailed() {
        return "点击失败（无障碍服务可能没开）";
    }

    public static String clickedPoint(String label, double x, double y) {
        return String.format(Locale.CHINA, "已点击「%s」（%d%%,%d%%）。要我确认结果的话，用 read_screen 看当前屏幕。",
                label, Math.round(x), Math.round(y));
    }

    public static String recordingDeleteBlocked() {
        return "现在正在录制中，删点位会跟屏幕上的录制层打架（确认框会被挡住点不到）。"
                + "请让用户先点「完成录制」或说一声结束录制，然后再删。";
    }

    public static String deleteConfirmTitle() {
        return "删除已保存的点击点位？";
    }

    public static String deleteNotConfirmed() {
        return "用户没有点确认（取消或没回应），**一个点位都没删**。"
                + "不要跟用户说删好了；他要是还想删，你再说一次我来弹框。";
    }

    public static String deletedByUser(int removed) {
        return "用户点了确认，已删除 " + removed + " 个点位。";
    }

    public static String needIdIdsOrFlow() {
        return "要给 id、ids 或 flow";
    }

    public static String pointsGone() {
        return "这些点位都不存在了（可能之前已经删过）";
    }

    public static String previewHead(String flow, int count) {
        return "将删除" + (flow.isEmpty() ? (count + " 个点位")
                : ("整条流程的 " + count + " 个点位")) + "：\n";
    }

    public static String previewItemLine(String label, long id) {
        return "· " + (label == null || label.isEmpty() ? ("点位 " + id) : label);
    }

    public static String previewAppSuffix(String appLabel) {
        return "（" + appLabel + "）";
    }

    public static String previewMore(int total) {
        return "… 等共 " + total + " 个\n";
    }

    public static String deleteIrreversible() {
        return "\n删除后无法恢复。";
    }

    public static String deleteLog(int removed, String flow) {
        return "用户确认后删除 " + removed + " 个点位" + (flow.isEmpty() ? "" : "（流程 " + flow + "）");
    }
}