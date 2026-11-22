package com.linyuan.app.voice;

import com.linyuan.app.core.ImeSwitcher;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.LinYuanImeService;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

public final class ImeTypingChannel {

    private ImeTypingChannel() { }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static String type(Context ctx, AppSettings settings, String input, int speed, boolean wantSend) {
        if (ctx == null || input == null || input.isEmpty()) return null;

        if (!LinYuanImeService.isEnabledInSystem(ctx)) return null;

        final boolean canSilent = ImeSwitcher.canSwitchSilently(ctx);
        final boolean alreadyOurs = LinYuanImeService.isCurrentInSystem(ctx);

        if (canSilent) {

            if (!alreadyOurs && !ImeSwitcher.switchToOurs(ctx)) return null;
        } else if (!alreadyOurs) {

            if (ctx instanceof android.app.Activity) {
                MAIN.post(() -> ImeSwitcher.showPicker(ctx));
                return err("This input field cannot be read (apps like 微信 block accessibility reading). The IME picker has been opened for you - "
                        + "tap \"lin渊打字通道\", then let me try again. "
                        + "(To make this fully automatic with no popup: connect the phone to a computer and run the one-time adb authorization; see the instructions on the settings page)");
            }
            return null;
        }

        if (!alreadyOurs) {
            try { Thread.sleep(700); } catch (InterruptedException ignored) { }
        }

        TypeWait tw = typeAndWait(input, speed, wantSend);

        if (!tw.finished) return err("The typing channel timed out (no response in 15s); please retry");

        boolean typedAll = tw.typed >= 0 && tw.typed == input.length();
        if (!typedAll) return err(partialTypeError(tw, input));

        if (wantSend) return awaitSendResult(tw, input, canSilent);

        String restoredNote = canSilent ? " (your IME was automatically restored after typing)" : "";
        return ok("Typed character by character: " + input + restoredNote);
    }

    /** 没敲全时的原因：敲了一部分说「只敲了前 N 个」，一个没敲说「找不到可输入框」。 */
    private static String partialTypeError(TypeWait tw, String input) {
        if (tw.typed > 0) {
            return "Only the first " + tw.typed + "/" + input.length() + " characters got typed ("
                    + (tw.reason == null ? "the input field interrupted" : tw.reason) + ")";
        }
        return "The typing channel could not type either (" + (tw.reason == null
                ? "no typeable input field - tap the input field first so the cursor appears" : tw.reason) + ")";
    }

    /** 等发送回执（8s）：成功报「已发送」，失败或中断交给 sendFailureText。 */
    private static String awaitSendResult(TypeWait tw, String input, boolean canSilent) {
        boolean gotSend;
        try {
            gotSend = tw.sendLatch.await(8, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            gotSend = false;
        }
        if (tw.sendOk[0]) {
            return ok("Typed character by character and **sent successfully**: " + input
                    + (canSilent ? " (your IME was automatically restored after typing)" : ""));
        }

        return err(sendFailureText(tw, gotSend));
    }

    /** 等输入通道与发送回执需要的所有跨线程状态。 */
    private static final class TypeWait {
        final java.util.concurrent.CountDownLatch sendLatch;
        final boolean[] sendOk;
        final String[] sendDetail;
        int typed;
        String reason;
        boolean finished;

        TypeWait(boolean wantSend) {
            sendLatch = wantSend ? new java.util.concurrent.CountDownLatch(1) : null;
            sendOk = new boolean[]{false};
            sendDetail = new String[]{null};
        }
    }

    /** 发到主线程真的敲字；等「敲完」的回执（发送回执由调用方再等）。 */
    private static TypeWait typeAndWait(String input, int speed, boolean wantSend) {
        final TypeWait tw = new TypeWait(wantSend);
        if (wantSend) {
            LinYuanImeService.setSendCallback((sent, detail) -> {
                tw.sendOk[0] = sent;
                tw.sendDetail[0] = detail;
                tw.sendLatch.countDown();
            });
        }

        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final int[] result = new int[]{-1};
        final String[] reason = new String[]{null};

        MAIN.post(() -> {
            LinYuanImeService svc = LinYuanImeService.instance();
            if (svc == null) {
                latch.countDown();
                return;
            }
            svc.typeTextAsync(input, speed, wantSend, (d, r) -> {
                result[0] = d;
                reason[0] = r;
                latch.countDown();
            });
        });

        try {

            tw.finished = latch.await(15, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            tw.finished = false;
        }
        tw.typed = result[0];
        tw.reason = reason[0];
        return tw;
    }

    /** 发送失败的文案（区分「应用自己接管发送按钮」）。 */
    private static String sendFailureText(TypeWait tw, boolean gotSend) {
        String d = tw.sendDetail[0] != null ? tw.sendDetail[0]
                : (gotSend ? "the input field does not accept the send action" : "send verification timed out");
        String extra = (d.contains("发送按钮在应用自己手里"))
                ? "-> This app keeps the send button in its own hands (微信 does this); the only way is to tap the on-screen send button, "
                  + "or let the user press it. The text has already been typed in - you can locate the send button by screen coordinates and tap it."
                : "";
        return "The text was typed in, but **sending failed**: " + d + extra;
    }

    private static String ok(String msg) {
        try { return new org.json.JSONObject().put("success", true).put("message", msg).toString(); }
        catch (Exception e) { return "{\"success\":true}"; }
    }

    private static String err(String msg) {
        try { return new org.json.JSONObject().put("success", false).put("error", msg).toString(); }
        catch (Exception e) { return "{\"success\":false}"; }
    }
}
