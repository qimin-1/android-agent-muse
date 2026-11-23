package com.linyuan.app.assistant;

/**
 * 后台触发主助手时（AsstTurn）的拉起日志与失败提示（r602 收口）。
 */
public final class AsstTurnText {

    private AsstTurnText() {
    }

    public static String wakingUp() {
        return "主助手不在，拉起它";
    }

    public static String wakeFailed() {
        return "主助手起不来（后台拉 Activity 被拦），这一轮没跑";
    }

    public static String fullToolset(int tools) {
        return "走主助手完整工具集（" + tools + " 个工具）";
    }
}