package com.linyuan.app.tools;

/** tap_script 录制流程给模型看的说明文案（纯字符串拼装）。 */
public final class TapRecordingNotes {

    private TapRecordingNotes() {
    }

    /** 已经开着录制时的回执。 */
    public static String alreadyRecording(int recordedCount) {
        return "录制已经开着（已记 " + recordedCount + " 个点）。点完按屏幕底部的「完成录制」，或用 stop_recording。";
    }

    /** start_recording 成功后给模型的说明：怎么点、怎么改、怎么收尾。 */
    public static String startRecordingNote(boolean accessibilityReady) {
        String note = "已进入录制模式。让用户切到要录的那个 App（微信/淘宝等），"
                + "点一下他想让我点的位置，屏幕上会留下一个带序号的色块；"
                + "他可以跨 App 连着点几个，每个点会各自记下当时的应用。"
                + "**录错了不用重来**，录制层自带上手修正：按住某个点位拖动 = 挪到别的位置；"
                + "按住某个点位别动、屏幕上出现「松手删除」再松手 = 删掉那一个；"
                + "底部三个按钮 =「撤销」删最后一个、「清空重录」把整条作废从头录、"
                + "「完成录制」收工（那条按钮栏浮在所有界面之上，在任何 App 里都点得到）。"
                + "这些修正都会**实时同步进库**，他改完就是最终结果。"
                + "他也可以直接跟我说好了、我调 stop_recording 收尾。"
                + "录完记得用 describe 把用途说清楚（例如「这个是发送按钮」）。";
        if (!accessibilityReady) {
            note = note + " ⚠️ 另外：无障碍服务现在没开着，录完的点位**还点不了** —— "
                    + "请顺便提醒用户去 系统设置 → 无障碍 → 已下载的服务 → lin渊无障碍控制 打开开关。";
        }
        return note;
    }

    /** stop_recording 成功后给模型的说明：录了几个点、下一步做什么。 */
    public static String stopRecordingNote(int recordedCount) {
        return "录制结束，共 " + recordedCount + " 个点。现在请用 describe 给它们补上名字和用途"
                + "（例如「这个点位是发送按钮」），下次要操作这个界面就可以直接 run 了。";
    }
}
