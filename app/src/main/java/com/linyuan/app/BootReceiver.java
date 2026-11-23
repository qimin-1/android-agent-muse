package com.linyuan.app;

import com.linyuan.app.core.TaskScheduler;
import com.linyuan.app.assistant.AssistTimer;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String a = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)
                || "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(a)) {
            android.util.Log.i("VC_TASK", com.linyuan.app.core.TaskSchedulerText.received(a));
            TaskScheduler.rescheduleAll(context.getApplicationContext());
            // 主助手的定时激活同样要重排（重启后闹钟会被系统清掉）
            try { AssistTimer.reschedule(context.getApplicationContext()); } catch (Exception ignored) { }
            // 手机 ↔ 电脑的长连接：重启后自己接回来（配对过才启动）
            try { DshCompanionService.start(context.getApplicationContext()); } catch (Exception ignored) { }
        }
    }
}
