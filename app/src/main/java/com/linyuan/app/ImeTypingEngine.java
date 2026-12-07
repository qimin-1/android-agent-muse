package com.linyuan.app;

import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.view.inputmethod.InputConnection;

import com.linyuan.app.core.ImeServiceLog;
import com.linyuan.app.core.ImeServiceText;

/** 逐字输入引擎：分片提交、超时/失败回包与收尾（V3-019 从 LinYuanImeService 外提）。 */
final class ImeTypingEngine {

    private static final String TAG = "VC_IME";

    private final LinYuanImeService svc;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private Runnable pendingChar;
    private LinYuanImeService.TypeCallback pendingCb;
    private String pendingText;
    private int pendingIndex;
    private int pendingDelay;
    private boolean pendingCancelled;
    private boolean pendingSend;

    ImeTypingEngine(LinYuanImeService svc) {
        this.svc = svc;
    }

    boolean isBusy() {
        return pendingText != null;
    }

    void typeTextAsync(String text, int perCharMs, boolean sendAfter,
                       LinYuanImeService.TypeCallback cb) {
        if (TextUtils.isEmpty(text)) {
            return;
        }
        cancel();

        pendingSend = sendAfter;
        pendingText = text;
        pendingIndex = 0;
        pendingCb = cb;
        pendingCancelled = false;
        pendingDelay = perCharMs > 0
                ? perCharMs
                : Math.min(45, Math.max(8, (int) (2500L / Math.max(1, text.length()))));

        pendingChar = new Runnable() {
            @Override
            public void run() {
                step();
            }
        };
        ui.post(pendingChar);
    }

    void cancel() {
        if (pendingChar != null) {
            ui.removeCallbacks(pendingChar);
            pendingChar = null;
        }
        pendingCancelled = true;
        pendingCb = null;
        pendingText = null;
        pendingIndex = 0;
    }

    private void step() {
        if (pendingCancelled || pendingText == null) {
            return;
        }

        if (pendingIndex >= pendingText.length()) {
            finishTyping(pendingIndex, null);
            return;
        }

        InputConnection ic = svc.getCurrentInputConnection();
        if (ic == null) {
            finishTyping(pendingIndex, ImeServiceText.noInputTarget());
            return;
        }

        String chunk = pendingText.substring(pendingIndex, pendingIndex + 1);
        boolean ok;
        try {
            ok = ic.commitText(chunk, 1);
        } catch (Throwable e) {
            ok = false;
            finishTyping(pendingIndex, ImeServiceText.submitFailed(e.getMessage()));
            return;
        }
        if (!ok) {
            finishTyping(pendingIndex, ImeServiceText.commitRejected());
            return;
        }

        pendingIndex++;
        if (pendingIndex >= pendingText.length()) {
            finishTyping(pendingIndex, null);
            return;
        }
        if (pendingChar != null) {
            ui.postDelayed(pendingChar, pendingDelay);
        }
    }

    private void finishTyping(int done, String reason) {
        LinYuanImeService.TypeCallback cb = pendingCb;
        String text = pendingText;
        boolean wantSend = pendingSend;
        pendingCb = null;
        pendingText = null;
        pendingChar = null;
        pendingSend = false;
        Log.i(TAG, ImeServiceLog.typingResult(done, text == null ? 0 : text.length(),
                reason, wantSend));

        final boolean wantSendFinal = wantSend && done > 0 && text != null
                && done == text.length();

        if (cb != null) {
            cb.onDone(done, reason);
        }

        if (done > 0) {
            if (wantSendFinal) {

                boolean acted = svc.triggerSendAction(text, new LinYuanImeService.VerifyCallback() {
                    @Override
                    public void onVerified(boolean sent) {
                        svc.switchBackLater(0);
                    }
                });
                if (!acted) {
                    svc.broadcastSendResult(false);
                    svc.switchBackLater(0);
                }
            } else {
                svc.switchBackLater(700);
            }
        }
    }
}