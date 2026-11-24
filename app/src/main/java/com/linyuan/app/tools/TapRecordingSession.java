package com.linyuan.app.tools;

import com.linyuan.app.AssistantAccessibilityService;
import com.linyuan.app.core.DestructiveConfirmText;
import com.linyuan.app.core.PlatformLogText;
import com.linyuan.app.core.TapRecordingText;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.groupchat.PhoneAwareness;
import com.linyuan.app.ui.TapRecorderOverlay;

import android.app.Activity;
import android.app.Dialog;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 点位录制的一整场会话（r636 从 MainActivity 外提）：挂悬浮录制层、听点击/移动/删除回调、
 * 把每个点位落库，并在停止/清空时收干净。
 *
 * <p>录制的每个动作都要带上「当前前台包名 + Activity + 屏上文字快照」；移动/删除按下标
 * 对应到已落库的行 id。停止与清空都走同一条「先拆层、再清 ids」的路径。
 */
public final class TapRecordingSession {

    public interface Host {
        Activity activity();

        AppDatabase db();

        void runUi(Runnable r);

        boolean alive();

        Dialog buildConfirm(String title, String message, String confirmText, boolean danger,
                            Runnable onConfirm, Runnable onCancelOrDismiss);

        void toast(String text);

        String toolOk(String message);

        String toolErr(String message);
    }

    private static final long TAP_DELETE_CONFIRM_WAIT_MS = 90000;

    private final Host host;

    private TapRecorderOverlay tapRecorder;

    private String tapRecorderFlow = null;

    private String tapRecorderFlowDesc = null;

    private final List<Long> tapRecorderIds = new ArrayList<>();

    public TapRecordingSession(Host host) {
        this.host = host;
    }

    public boolean isRecording() {
        return tapRecorder != null;
    }

    public boolean awaitDeleteConfirm(String title, String message) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            android.util.Log.w("VC_TAPSCRIPT", PlatformLogText.tapScriptMainThreadSkipped());
            return false;
        }
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final boolean[] ok = new boolean[]{false};
        final Dialog[] holder = new Dialog[1];
        host.runUi(() -> {
            try {
                if (!host.alive()) {
                    latch.countDown();
                    return;
                }
                holder[0] = host.buildConfirm(title, message, DestructiveConfirmText.deleteButton(), true,
                        () -> {
                            ok[0] = true;
                            latch.countDown();
                        },
                        latch::countDown);
            } catch (Throwable t) {
                android.util.Log.w("VC_TAPSCRIPT", PlatformLogText.confirmDialogFailed(t));
                latch.countDown();
            }
        });
        boolean decided = false;
        try {
            decided = latch.await(TAP_DELETE_CONFIRM_WAIT_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
        if (!decided) {
            host.runUi(() -> {
                try {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                } catch (Throwable ignored) {
                }
            });
        }
        return ok[0];
    }

    public String start() throws Exception {
        if (tapRecorder != null) {
            return host.toolOk(TapRecordingNotes
                    .alreadyRecording(tapRecorder.count()));
        }
        final boolean axOk = AssistantAccessibilityService.isEnabled();
        final String flow = "flow-" + System.currentTimeMillis();
        final OverlayAttach attach = attachTapRecorderOverlay(flow);
        if (attach.error != null) {
            return host.toolErr(TapRecordingText.overlayOpenFailed(attach.error));
        }
        if (!attach.attached) {
            return host.toolErr(TapRecordingText.overlayNotReady());
        }
        String note = TapRecordingNotes.startRecordingNote(axOk);
        return new JSONObject().put("ok", true)
                .put("mode", attach.mode)
                .put("accessibility_ready", axOk)
                .put("note", note)
                .put("flow", flow).toString();
    }

    public String stop(boolean fromUi) {
        final int[] n = {0};
        final String[] flow = {tapRecorderFlow};
        final TapRecorderOverlay rec = tapRecorder;
        tapRecorder = null;
        tapRecorderFlow = null;
        tapRecorderIds.clear();
        if (rec == null) {
            return fromUi ? TapRecordingText.alreadyStopped() : new JSONObject().quote(TapRecordingText.notRecording());
        }
        host.runUi(() -> {
            n[0] = rec.count();
            rec.detachAny();
        });

        for (int i = 0; i < 20 && rec.getParent() != null; i++) {
            try { Thread.sleep(50); } catch (InterruptedException ignored) { }
        }
        if (fromUi) {
            final int cnt = n[0];
            host.runUi(() -> host.toast(TapRecordingText.stoppedToast(cnt)));
            return null;
        }
        try {
            return new JSONObject().put("ok", true)
                    .put("recorded", n[0])
                    .put("flow", flow[0] == null ? "" : flow[0])
                    .put("note", TapRecordingNotes.stopRecordingNote(n[0])).toString();
        } catch (Exception e) {
            return "{\"ok\":true,\"recorded\":" + n[0] + "}";
        }
    }

    /** tap_script 工具的执行宿主（点位查询/点击/删除都走这里）。 */
    public TapScriptToolHandler.Host tools() {
        return new TapScriptToolHandler.Host() {
            public AppDatabase db() { return host.db(); }

            public boolean accessibilityEnabled() { return AssistantAccessibilityService.isEnabled(); }

            public boolean tap(float xPercent, float yPercent) {
                return AssistantAccessibilityService.tap(xPercent, yPercent);
            }

            public String foregroundPackage() { return currentForegroundPackage(); }

            public String screenTextSnapshot() { return TapRecordingSession.this.screenTextSnapshot(); }

            public String appLabel(String pkg) { return PhoneAwareness.appLabel(host.activity(), pkg); }

            public boolean recording() { return tapRecorder != null; }

            public boolean confirmDelete(String title, String message) {
                return awaitDeleteConfirm(title, message);
            }
        };
    }

    private static final class OverlayAttach {
        final boolean attached;
        final String mode;
        final String error;

        OverlayAttach(boolean attached, String mode, String error) {
            this.attached = attached;
            this.mode = mode;
            this.error = error;
        }
    }

    private OverlayAttach attachTapRecorderOverlay(String flow) throws InterruptedException {
        final String[] err = new String[]{null};
        final boolean[] overlayUsed = new boolean[]{false};
        host.runUi(() -> {
            try {
                tapRecorderFlow = flow;
                tapRecorderFlowDesc = null;
                tapRecorderIds.clear();
                TapRecorderOverlay.Listener lis = createTapRecorderListener(flow);
                TapRecorderOverlay ov = TapRecorderOverlay.attachOverlay(host.activity(), TapRecordingText.anyScreenLabel(), lis);
                if (ov != null) {
                    overlayUsed[0] = true;
                } else {
                    ov = TapRecorderOverlay.attach(host.activity(), TapRecordingText.thisAppLabel(), lis);
                }
                tapRecorder = ov;
                if (ov == null) {
                    err[0] = TapRecordingText.overlayNotAttached();
                }
            } catch (Throwable t) {
                err[0] = String.valueOf(t.getMessage());
            }
        });

        for (int i = 0; i < 40 && tapRecorder == null && err[0] == null; i++) {
            Thread.sleep(50);
        }
        if (err[0] != null) {
            return new OverlayAttach(false, null, err[0]);
        }
        if (tapRecorder == null) {
            return new OverlayAttach(false, null, null);
        }
        return new OverlayAttach(true, overlayUsed[0] ? "system_overlay" : "in_app", null);
    }

    private TapRecorderOverlay.Listener createTapRecorderListener(String flow) {
        return new TapRecorderListener(flow);
    }

    private final class TapRecorderListener implements TapRecorderOverlay.Listener {
        private final String flow;

        private TapRecorderListener(String flow) {
            this.flow = flow;
        }

        @Override
        public void onTapRecorded(int index, double xPercent, double yPercent) {

            String pkgNow = currentForegroundPackage();
            String actNow = currentForegroundActivity();
            String label = pkgNow.isEmpty()
                    ? TapRecordingText.pointLabel(index)
                    : TapRecordingText.pointLabelForApp(
                            PhoneAwareness.appLabel(host.activity(), pkgNow), index);
            long id = host.db().insertTapScript(
                    label, pkgNow, actNow, screenTextSnapshot(),
                    xPercent, yPercent, index, flow, null);

            tapRecorderIds.add(id);
            android.util.Log.i("VC_TAPSCRIPT",
                    "recorded #" + (index + 1) + " " + xPercent + "%," + yPercent
                            + "% pkg=" + pkgNow + " id=" + id);
        }

        @Override
        public void onTapMoved(int index, double xPercent, double yPercent) {

            if (index < 0 || index >= tapRecorderIds.size()) {
                return;
            }
            long id = tapRecorderIds.get(index);
            host.db().updateTapScriptPos(id, xPercent, yPercent);
            android.util.Log.i("VC_TAPSCRIPT",
                    "moved #" + (index + 1) + " -> " + xPercent + "%," + yPercent + "% id=" + id);
        }

        @Override
        public void onTapDeleted(int index) {

            if (index < 0 || index >= tapRecorderIds.size()) {
                return;
            }
            long id = tapRecorderIds.remove(index);
            host.db().deleteTapScript(id);
            android.util.Log.i("VC_TAPSCRIPT", "deleted #" + (index + 1) + " id=" + id);
        }

        @Override
        public void onClearRequested() {

            host.buildConfirm(
                    TapRecordingText.clearTitle(),
                    TapRecordingText.clearBody(tapRecorderIds.size()),
                    TapRecordingText.clearButton(), true, () -> {

                        stopTapRecordingFlow(TapRecordingText.clearConfirmReason());

                        TapRecorderOverlay rec = tapRecorder;
                        if (rec != null) {
                            rec.clearAll();
                        }
                    }, null);
        }

        @Override
        public void onFinish() {
            stop(true);
        }
    }

    private void stopTapRecordingFlow(String reason) {
        final String flow = tapRecorderFlow;
        final int n = tapRecorderIds.size();
        tapRecorderIds.clear();
        if (flow != null && !flow.isEmpty()) {
            host.db().deleteTapScriptFlow(flow);
        }
        android.util.Log.i("VC_TAPSCRIPT", PlatformLogText.tapPointsCleared(flow, n, reason));
    }

    private String currentForegroundPackage() {
        try {
            String pkg = AssistantAccessibilityService.foregroundPackage();
            if (pkg != null && !pkg.trim().isEmpty()) {
                return pkg.trim();
            }
        } catch (Throwable ignored) { }
        return "";
    }

    private String currentForegroundActivity() {
        try {
            return AssistantAccessibilityService.foregroundActivity();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private String screenTextSnapshot() {
        try {
            String t = AssistantAccessibilityService.getScreenText();
            if (t == null) {
                return "";
            }
            t = t.replace("\n", " ").trim();
            return t.length() > 120 ? t.substring(0, 120) : t;
        } catch (Throwable ignored) {
            return "";
        }
    }
}