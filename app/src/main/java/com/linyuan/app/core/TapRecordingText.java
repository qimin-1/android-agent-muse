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

    public static String anyScreenLabel() {
        return "任意界面";
    }

    public static String thisAppLabel() {
        return "本应用";
    }

    public static String pointLabel(int index) {
        return "点位 " + (index + 1);
    }

    public static String pointLabelForApp(String app, int index) {
        return app + " 点位 " + (index + 1);
    }

    public static String clearConfirmReason() {
        return "用户按了「清空重录」并确认";
    }

    public static String overlayHintHead() {
        return "● 正在录制点击步骤（在任意界面都有效）";
    }

    public static String overlayHintBody() {
        return "\n点一下 = 记一个点；按住点位拖动 = 挪到别处；按住点位别动、松手 = 删掉那一个。";
    }

    public static String overlayHintBar() {
        return "\n底部：撤销上一步 / 清空重录 / 完成录制";
    }

    public static String undoButton() {
        return "撤销";
    }

    public static String finishButton() {
        return "完成录制";
    }

    public static String releaseToDelete() {
        return "松手删除";
    }

    public static String overlayPermissionMissing() {
        return "没有悬浮窗权限，无法开系统级录制层";
    }

    public static String addViewFailed() {
        return "addView 失败: ";
    }
}
