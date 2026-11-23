package com.linyuan.app.ui;

/**
 * 灵动岛的文本常量（r587 收口）：中缝日志、量字样本、工具返回、两条手势失败日志、
 * 「正在思考」与「完成」两态。
 *
 * <p>思考文案在分栏与整条两种渲染里都要带省略号，所以只提供不带点的基础串，
 * 由调用方拼 `dots(...)`。
 */
public final class BrowserIslandText {

    private BrowserIslandText() {
    }

    public static String splitLog(int gapWidthPx, int narrowLobeW, int idleLobeW, int workLobeW) {
        return "灵动岛已开中缝：让位 " + gapWidthPx
                + "px，瓣宽 桌面待命" + narrowLobeW + "/通话待命" + idleLobeW
                + "/干活" + workLobeW + "px";
    }

    public static String measureSample() {
        return "汉";
    }

    public static String toolReturned(String name) {
        return (name == null ? "" : name) + " 已返回";
    }

    public static String doubleTapFailed(Object error) {
        return "双击动作失败: " + error;
    }

    public static String tripleTapFailed(Object error) {
        return "三连点动作失败: " + error;
    }

    public static String thinking() {
        return "💭 正在思考";
    }

    public static String done() {
        return "✅ 完成";
    }
}