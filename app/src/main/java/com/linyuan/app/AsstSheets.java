package com.linyuan.app;

/**
 * 助手面板里几个一次性弹层（用量报告）（L-010 从 AssistantPanel 外提）。
 */
final class AsstSheets {

    private AsstSheets() { }

    /** 「用量」：后台算完再回到 UI 线程弹确认框，期间先给一颗计数中的 toast。 */
    static void showUsage(MainActivity act, long convId) {
        final long cid = convId;
        act.toast(AssistantText.countingToast());
        new Thread(() -> {
            final String report = act.buildAssistantUsageReport(cid);
            act.runOnUiThread(() -> {
                if (act.isFinishing() || act.isDestroyed()) return;
                act.showStyledConfirm(AssistantText.usageTitle(), report, AssistantText.gotIt(), false, null);
            });
        }, "asst-usage").start();
    }
}