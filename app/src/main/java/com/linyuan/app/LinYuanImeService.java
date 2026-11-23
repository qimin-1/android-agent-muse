package com.linyuan.app;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.ImeServiceLog;
import com.linyuan.app.core.ImeServiceText;
import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.InputConnection;

public class LinYuanImeService extends InputMethodService {

    private static final String TAG = "VC_IME";

    public static final String ACTION_TYPE = "com.linyuan.app.IME_TYPE";

    public static final String ACTION_CLEAR = "com.linyuan.app.IME_CLEAR";

    public static final String ACTION_RESULT = "com.linyuan.app.IME_RESULT";
    public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_SPEED = "speed";
    public static final String EXTRA_STATE = "state";
    public static final String EXTRA_MSG = "msg";
    public static final String EXTRA_DONE = "done";

    public static final String EXTRA_SEND = "send";

    public static final String ACTION_SEND = "com.linyuan.app.IME_SEND";

    public interface TypeCallback {
        void onDone(int done, String reason);
    }

    private static volatile boolean sUserHoldsUs;

    private static volatile long sAiSwitchAt;

    public static boolean isHeldByUser() {
        return sUserHoldsUs;
    }

    public static void setHeldByUser(boolean held) {
        sUserHoldsUs = held;
        Log.i(TAG, ImeServiceLog.holdState(held));
    }

    public static void noteAiSwitch() {
        sAiSwitchAt = android.os.SystemClock.uptimeMillis();
        sUserHoldsUs = false;
        Log.i(TAG, ImeServiceLog.aiSwitch());
    }

    public boolean isBusyTyping() {
        return pendingText != null;
    }

    public interface SendCallback {
        void onSendResult(boolean sent, String detail);
    }

    private static volatile SendCallback sSendCb;

    public static void setSendCallback(SendCallback cb) {
        sSendCb = cb;
    }

    private static volatile Boolean sLastSendOk;
    private static volatile String sLastSendDetail;

    public static Boolean lastSendResult() {
        return sLastSendOk;
    }

    public static String lastSendDetail() {
        return sLastSendDetail;
    }

    private static volatile LinYuanImeService sInstance;

    private static volatile String sFallbackUserIme;

    public static void rememberUserIme(String imeId) {
        if (imeId == null || imeId.isEmpty()) return;
        sFallbackUserIme = imeId;
        Log.i(TAG, ImeServiceLog.rememberedIme(imeId));
    }

    private static volatile boolean sConnected = false;

    private final Handler ui = new Handler(Looper.getMainLooper());

    private Runnable pendingChar;
    private TypeCallback pendingCb;
    private String pendingText;
    private int pendingIndex;
    private int pendingDelay;
    private boolean pendingCancelled;

    private boolean pendingSend;
    private android.content.BroadcastReceiver rx;

    public static LinYuanImeService instance() {
        return sInstance;
    }

    public static boolean isReady() {
        return sInstance != null;
    }

    public static boolean hasInputTarget() {
        return sConnected;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        rememberOtherImeIfAny();

        rx = new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(android.content.Context c, android.content.Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (ACTION_TYPE.equals(action)) {
                    String text = intent.getStringExtra(EXTRA_TEXT);
                    int speed = intent.getIntExtra(EXTRA_SPEED, 0);
                    final boolean send = intent.getBooleanExtra(EXTRA_SEND, false);
                    typeTextAsync(text, speed, send, new TypeCallback() {
                        @Override
                        public void onDone(int done, String reason) {
                            broadcastResult(done, reason, text == null ? 0 : text.length());
                        }
                    });
                } else if (ACTION_SEND.equals(action)) {

                    if (!triggerSendAction(null)) broadcastSendResult(false);
                } else if (ACTION_CLEAR.equals(action)) {
                    cancelTyping();
                }
            }
        };
        android.content.IntentFilter f = new android.content.IntentFilter();
        f.addAction(ACTION_TYPE);
        f.addAction(ACTION_SEND);
        f.addAction(ACTION_CLEAR);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(rx, f, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(rx, f);
        }
        Log.i(TAG, ImeServiceLog.ready());
    }

    private void broadcastResult(int done, String reason, int total) {
        try {
            android.content.Intent r = new android.content.Intent(ACTION_RESULT);
            r.setPackage(getPackageName());
            boolean full = (done == total && reason == null && total > 0);
            r.putExtra(EXTRA_STATE, full ? "ok" : "fail");
            r.putExtra(EXTRA_DONE, done);
            if (full) {
                r.putExtra(EXTRA_MSG, ImeServiceText.typingDone(done));
            } else if (done > 0) {
                r.putExtra(EXTRA_MSG, ImeServiceText.typingPartial(done, total, reason));
            } else {
                r.putExtra(EXTRA_MSG, ImeServiceText.typingNone(reason));
            }
            sendBroadcast(r);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onDestroy() {
        sInstance = null;
        sConnected = false;
        cancelTyping();
        try {
            if (rx != null) unregisterReceiver(rx);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @Override
    public boolean onEvaluateInputViewShown() {
        return false;
    }

    @Override
    public View onCreateInputView() {
        return null;
    }

    @Override
    public View onCreateCandidatesView() {
        return null;
    }

    @Override
    public void onStartInput(android.view.inputmethod.EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        sConnected = true;
        currentEditor = attribute;
        Log.i(TAG, "onStartInput: actionId=" + (attribute == null ? -1 : attribute.actionId)
                + " imeOptions=0x" + Integer.toHexString(attribute == null ? 0 : attribute.imeOptions)
                + " pkg=" + (attribute == null ? "?" : attribute.packageName));

        boolean inAiWindow = (android.os.SystemClock.uptimeMillis() - sAiSwitchAt) < 10_000L;
        if (!inAiWindow && !isBusyTyping() && !sUserHoldsUs && isCurrentInSystem(this)) {
            setHeldByUser(true);
        }
    }

    private void rememberOtherImeIfAny() {
        try {
            String cur = android.provider.Settings.Secure.getString(getContentResolver(),
                    android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
            if (cur == null || cur.isEmpty()) return;
            if (cur.startsWith(getPackageName())) return;
            if (cur.equals(AppSettings.getSavedUserIme(this))) return;
            AppSettings.setSavedUserIme(this, cur);
            Log.i(TAG, ImeServiceLog.rememberedIme(cur));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onFinishInput() {
        sConnected = false;
        currentEditor = null;
        rememberOtherImeIfAny();
        super.onFinishInput();
    }

    private static volatile android.view.inputmethod.EditorInfo currentEditor;

    public static int currentActionId() {
        android.view.inputmethod.EditorInfo ei = currentEditor;
        if (ei == null) return 0;
        return ei.imeOptions & android.view.inputmethod.EditorInfo.IME_MASK_ACTION;
    }

    public static String currentActionName() {
        switch (currentActionId()) {
            case android.view.inputmethod.EditorInfo.IME_ACTION_SEND: return ImeServiceText.actionSend();
            case android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH: return ImeServiceText.actionSearch();
            case android.view.inputmethod.EditorInfo.IME_ACTION_GO: return ImeServiceText.actionGo();
            case android.view.inputmethod.EditorInfo.IME_ACTION_DONE: return ImeServiceText.actionDone();
            case android.view.inputmethod.EditorInfo.IME_ACTION_NEXT: return ImeServiceText.actionNext();
            case android.view.inputmethod.EditorInfo.IME_ACTION_PREVIOUS: return ImeServiceText.actionPrevious();
            case android.view.inputmethod.EditorInfo.IME_ACTION_NONE: return ImeServiceText.actionNone();
            case android.view.inputmethod.EditorInfo.IME_ACTION_UNSPECIFIED: return ImeServiceText.actionUnspecified();
            default: return ImeServiceText.actionUnknown(currentActionId());
        }
    }

    public boolean triggerSendAction() {
        return triggerSendAction(null, null);
    }

    public boolean triggerSendAction(String justTyped) {
        return triggerSendAction(justTyped, null);
    }

    public boolean triggerSendAction(String justTyped, final VerifyCallback whenDone) {
        android.view.inputmethod.InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            Log.w(TAG, ImeServiceLog.sendNoConnection());
            return false;
        }
        int action = currentActionId();
        Log.i(TAG, ImeServiceLog.sendAttempt(currentActionName()));
        boolean acted = false;
        try {

            if (action != 0
                    && action != android.view.inputmethod.EditorInfo.IME_ACTION_NONE
                    && action != android.view.inputmethod.EditorInfo.IME_ACTION_UNSPECIFIED) {
                acted = ic.performEditorAction(action);
            }

            if (!acted) {
                acted = ic.performEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
            }
        } catch (Throwable t) {
            Log.w(TAG, ImeServiceLog.performThrew(t));
        }

        if (!acted && action != 0 && action != android.view.inputmethod.EditorInfo.IME_ACTION_NONE) {
            try {
                long now = android.os.SystemClock.uptimeMillis();
                boolean down = ic.sendKeyEvent(new android.view.KeyEvent(now, now,
                        android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER, 0));
                boolean up = ic.sendKeyEvent(new android.view.KeyEvent(now, now,
                        android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_ENTER, 0));
                acted = down || up;
            } catch (Throwable t) {
                Log.w(TAG, ImeServiceLog.keyEventFailed(t));
            }
        }
        Log.i(TAG, ImeServiceLog.actedDispatched(acted));

        if (!acted) return false;

        final boolean readbackOk = canReadBack(justTyped);
        scheduleVerify(600, readbackOk, whenDone);
        return true;
    }

    private boolean canReadBack() {
        return canReadBack(null);
    }

    private boolean canReadBack(String justTyped) {
        try {
            android.view.inputmethod.InputConnection ic = getCurrentInputConnection();
            if (ic == null) return false;
            CharSequence before = ic.getTextBeforeCursor(200, 0);
            CharSequence after = ic.getTextAfterCursor(200, 0);
            String got = (before == null ? "" : before.toString()) + (after == null ? "" : after.toString());
            boolean ok = got.length() > 0;

            if (ok && justTyped != null && !justTyped.isEmpty()) {
                String head = justTyped.length() > 4 ? justTyped.substring(0, 4) : justTyped;
                ok = got.contains(head) || got.contains(justTyped);
            }
            Log.i(TAG, ImeServiceLog.readback(got.length(), ok, justTyped));
            return ok;
        } catch (Throwable t) {
            return false;
        }
    }

    private void scheduleVerify(int delayMs, final boolean readbackOk, final VerifyCallback whenDone) {
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!readbackOk) {

                    Log.i(TAG, ImeServiceLog.unreadable());
                    sLastSendOk = null;
                    sLastSendDetail = ImeServiceText.sendUnverified();
                    if (whenDone != null) whenDone.onVerified(false);
                    SendCallback cb = sSendCb;
                    sSendCb = null;
                    if (cb != null) {
                        try { cb.onSendResult(false, sLastSendDetail); } catch (Throwable ignored) { }
                    }
                    return;
                }
                boolean sent = checkInputCleared();
                Log.i(TAG, ImeServiceLog.verifyResult(sent));
                if (whenDone != null) whenDone.onVerified(sent);
            }
        }, delayMs);
    }

    public interface VerifyCallback {
        void onVerified(boolean sent);
    }

    private boolean checkInputCleared() {
        try {
            android.view.inputmethod.InputConnection ic = getCurrentInputConnection();
            if (ic == null) {
                Log.i(TAG, ImeServiceLog.connectionGone());
                return true;
            }

            CharSequence before = ic.getTextBeforeCursor(200, 0);
            CharSequence after = ic.getTextAfterCursor(200, 0);
            int n = (before == null ? 0 : before.length()) + (after == null ? 0 : after.length());
            boolean stillThere = n > 0;
            Log.i(TAG, ImeServiceLog.residue(n, before == null ? 0 : before.length(),
                    after == null ? 0 : after.length(), stillThere));
            return !stillThere;
        } catch (Throwable t) {
            Log.w(TAG, ImeServiceLog.verifyFailed(t));
            return false;
        }
    }

    private void broadcastSendResult(boolean ok) {
        String detail;
        if (ok) {
            detail = ImeServiceText.sendVerified(currentActionName());
        } else {
            detail = ImeServiceText.sendRejected(currentActionName());
        }
        sLastSendOk = ok;
        sLastSendDetail = detail;
        SendCallback cb = sSendCb;
        sSendCb = null;
        if (cb != null) {
            try { cb.onSendResult(ok, detail); } catch (Throwable ignored) { }
        }
        try {
            android.content.Intent r = new android.content.Intent(ACTION_RESULT);
            r.setPackage(getPackageName());
            r.putExtra(EXTRA_STATE, ok ? "ok" : "fail");
            r.putExtra(EXTRA_MSG, detail);
            sendBroadcast(r);
        } catch (Throwable ignored) {
        }
    }

    public void typeTextAsync(String text, int perCharMs, TypeCallback cb) {
        typeTextAsync(text, perCharMs, false, cb);
    }

    public void typeTextAsync(String text, int perCharMs, boolean sendAfter, TypeCallback cb) {
        if (TextUtils.isEmpty(text)) return;
        cancelTyping();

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

    public void cancelTyping() {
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
        if (pendingCancelled || pendingText == null) return;

        if (pendingIndex >= pendingText.length()) {
            finishTyping(pendingIndex, null);
            return;
        }

        InputConnection ic = getCurrentInputConnection();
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
        if (pendingChar != null) ui.postDelayed(pendingChar, pendingDelay);
    }

    private void finishTyping(int done, String reason) {
        TypeCallback cb = pendingCb;
        String text = pendingText;
        boolean wantSend = pendingSend;
        pendingCb = null;
        pendingText = null;
        pendingChar = null;
        pendingSend = false;
        Log.i(TAG, ImeServiceLog.typingResult(done, text == null ? 0 : text.length(),
                reason, wantSend));

        final boolean wantSendFinal = wantSend && done > 0 && text != null && done == text.length();

        if (cb != null) cb.onDone(done, reason);

        if (done > 0) {
            if (wantSendFinal) {

                boolean acted = triggerSendAction(text, new VerifyCallback() {
                    @Override
                    public void onVerified(boolean sent) {
                        switchBackLater(0);
                    }
                });
                if (!acted) {
                    broadcastSendResult(false);
                    switchBackLater(0);
                }
            } else {
                switchBackLater(700);
            }
        }
    }

    public boolean switchToUserImeNow() {
        setHeldByUser(false);
        return restoreUserIme();
    }

    private boolean shouldRestoreAfterTyping() {

        if (sUserHoldsUs) {
            Log.i(TAG, ImeServiceLog.userHoldsNoSwitch());
            return false;
        }

        try {
            return AppSettings.isImeRestoreAfterTyping(this);
        } catch (Throwable t) {
            return true;
        }
    }

    private void switchBackLater(int delayMs) {
        if (!shouldRestoreAfterTyping()) {
            Log.i(TAG, ImeServiceLog.keepBecauseSetting());
            return;
        }
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!restoreUserIme()) {
                    Log.i(TAG, ImeServiceLog.autoSwitchBackFailed());
                }
            }
        }, delayMs);
    }

    private boolean restoreUserIme() {
        String saved = AppSettings.getSavedUserIme(this);
        if (saved == null || saved.isEmpty()) {
            saved = sFallbackUserIme;
        }
        if (saved == null || saved.isEmpty() || saved.startsWith(getPackageName())) {

            saved = pickOtherEnabledIme();
        }
        if (saved == null || saved.isEmpty()) return false;
        try {
            switchInputMethod(saved);
            Log.i(TAG, ImeServiceLog.switchedBack(saved));
            return true;
        } catch (Throwable t) {
            Log.w(TAG, ImeServiceLog.switchBackFailed(t));
            return false;
        }
    }

    private String pickOtherEnabledIme() {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm == null) return null;
            java.util.List<android.view.inputmethod.InputMethodInfo> list = imm.getEnabledInputMethodList();
            if (list == null) return null;
            for (android.view.inputmethod.InputMethodInfo info : list) {
                if (info == null) continue;
                String id = info.getId();
                if (id == null || id.isEmpty()) continue;
                if (id.startsWith(getPackageName())) continue;
                return id;
            }
        } catch (Throwable t) {
            Log.w(TAG, ImeServiceLog.listImeFailed(t.getMessage()));
        }
        return null;
    }

    public static boolean isEnabledInSystem(Context ctx) {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm == null) return false;
            java.util.List<android.view.inputmethod.InputMethodInfo> list = imm.getEnabledInputMethodList();
            if (list == null) return false;
            for (android.view.inputmethod.InputMethodInfo info : list) {
                if (info != null && info.getId() != null && info.getId().startsWith(ctx.getPackageName())) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean isCurrentInSystem(Context ctx) {
        try {
            String cur = android.provider.Settings.Secure.getString(
                    ctx.getContentResolver(), android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
            return cur != null && cur.startsWith(ctx.getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    public static String componentName(Context ctx) {
        return ctx.getPackageName() + "/" + LinYuanImeService.class.getName();
    }
}
