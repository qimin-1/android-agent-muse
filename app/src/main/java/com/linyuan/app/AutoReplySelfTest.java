package com.linyuan.app;

import com.linyuan.app.groupchat.AutoReply;
import android.content.Context;

public class AutoReplySelfTest extends android.content.BroadcastReceiver {

    @Override
    public void onReceive(Context context, android.content.Intent intent) {
        final Context ctx = context.getApplicationContext();

        boolean debuggable;
        try {
            debuggable = (ctx.getApplicationInfo().flags
                    & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        } catch (Throwable t) {
            debuggable = false;
        }
        if (!debuggable) {
            android.util.Log.w("VC_SELFTEST", AutoReplySelfTestText.debugOnlyIgnored());
            return;
        }

        android.util.Log.i("VC_SELFTEST", AutoReplySelfTestText.banner());
        android.util.Log.i("VC_SELFTEST", AutoReplySelfTestText.permissionLine(AutoReply.accessibilityGranted(ctx),
                AutoReply.notifGranted(ctx)));

        if (!AutoReply.tryAcquire(AutoReplySelfTestText.lockName())) {
            android.util.Log.w("VC_SELFTEST", AutoReplySelfTestText.skippedBusy());
            return;
        }
        try {
            AutoReplyService.start(ctx);
            android.util.Log.i("VC_SELFTEST", AutoReplySelfTestText.serviceStarted());
        } catch (Throwable t) {
            AutoReply.release(AutoReplySelfTestText.startFailed() + t.getMessage());
            android.util.Log.w("VC_SELFTEST", AutoReplySelfTestText.launchFailed() + t);
        }
    }
}
