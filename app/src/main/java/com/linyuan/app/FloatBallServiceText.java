package com.linyuan.app;

/**
 * 悬浮球保活服务的渠道与通知文案（r603 收口）。
 */
public final class FloatBallServiceText {

    private FloatBallServiceText() {
    }

    public static String runningTitle() {
        return "lin渊正在后台运行";
    }

    public static String runningText() {
        return "通话中退出软件也能继续听和说；点这条通知可回到 App";
    }

    public static String channelName() {
        return "后台运行";
    }

    public static String channelDescription() {
        return "后台保持运行（通话不中断）";
    }
}