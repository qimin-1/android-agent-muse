package com.linyuan.app.core;

/** 点击录制（tap_script）的确认、结束与失败文案。 */
public final class TapRecordingText {

    private TapRecordingText() { }

    public static String clearTitle() {
        return "清空重录？";
    }

    public static String clearBody(int count) {
        return "会删掉这次已录的全部 " + count + " 个点位，然后从第 1 个重新开始。\n\n"
                + "删掉后无法恢复；只想退掉最后几个点位的话，用「撤销」。";
    }

    public static String clearButton() {
        return "清空重录";
    }

    public static String alreadyStopped() {
        return "录制已结束";
    }

    public static String notRecording() {
        return "还没有在录制";
    }

    public static String stoppedToast(int count) {
        return "录制结束：记了 " + count + " 个点";
    }

    public static String overlayOpenFailed(String detail) {
        return "录制层打开失败：" + detail;
    }

    public static String overlayNotReady() {
        return "录制层打开失败（界面还没准备好）";
    }

    public static String overlayNotAttached() {
        return "没能挂上录制层";
    }
}