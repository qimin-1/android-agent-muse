package com.linyuan.app;

import com.linyuan.app.assistant.TaskRunner;

import com.linyuan.app.core.TaskScheduler;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class TaskAlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !TaskScheduler.ACTION_FIRE.equals(intent.getAction())) return;
        final long taskId = intent.getLongExtra(TaskScheduler.EXTRA_TASK_ID, 0);
        if (taskId <= 0) return;
        android.util.Log.i("VC_TASK", com.linyuan.app.assistant.TaskRunnerText.alarmTriggered(taskId));

        final Context appCtx = context.getApplicationContext();
        Intent svc = new Intent(appCtx, TaskRunnerService.class);
        svc.putExtra(TaskRunnerService.EXTRA_TASK_ID, taskId);
        try {

            appCtx.startForegroundService(svc);
        } catch (Exception e) {

            android.util.Log.w("VC_TASK", com.linyuan.app.assistant.TaskRunnerText.foregroundFallback(e.getMessage()));
            final PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    TaskRunner.run(appCtx, taskId);
                } catch (Throwable t) {
                    android.util.Log.w("VC_TASK", com.linyuan.app.assistant.TaskRunnerText.execFailed(t.getMessage()));
                } finally {
                    try { pr.finish(); } catch (Exception ignored) { }
                }
            }, "vc-task-run").start();
        }
    }
}
