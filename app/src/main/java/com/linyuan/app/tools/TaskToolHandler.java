package com.linyuan.app.tools;

import android.content.Context;

import com.linyuan.app.core.TaskScheduler;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** create_task / list_tasks / manage_task 三个定时任务的工具实现。 */
public final class TaskToolHandler {

    public interface Host {
        AppDatabase db();

        long currentConversationId();

        Context context();
    }

    static final int MAX_ACTIVE_TASKS = 15;

    private TaskToolHandler() { }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        if ("create_task".equals(name)) return create(host, args);
        if ("list_tasks".equals(name)) return list(host);
        if ("manage_task".equals(name)) return manage(host, args);
        return err(TaskToolText.unknownTool());
    }

    private static String create(Host host, JSONObject args) throws Exception {
        AppDatabase db = host.db();
        String title = args.optString("title", "").trim();
        String prompt = args.optString("prompt", "").trim();
        int type = args.optInt("schedule_type", 1);
        int hour = clamp(args.optInt("hour", 9), 0, 23);
        int minute = clamp(args.optInt("minute", 0), 0, 59);
        int dow = clamp(args.optInt("day_of_week", 1), 1, 7);
        int delayMin = args.optInt("once_delay_minutes", 0);
        boolean onlyIfImportant = args.optBoolean("only_if_important", false);
        if (prompt.isEmpty()) return err(TaskToolText.promptRequired());
        if (title.isEmpty()) title = prompt.length() > 12 ? prompt.substring(0, 12) : prompt;

        long timeMillis = type == 0
                ? onceAt(System.currentTimeMillis(), delayMin)
                : (long) hour * 60 + minute;

        if (db.listScheduledTasks(true).size() >= MAX_ACTIVE_TASKS) {
            return err(TaskToolText.activeLimit(MAX_ACTIVE_TASKS));
        }
        long id = db.insertScheduledTask(title, prompt, type, timeMillis, dow,
                host.currentConversationId(), onlyIfImportant, true);
        TaskScheduler.schedule(host.context(), db.getScheduledTask(id));

        String when = describeWhen(type, hour, minute, dow, timeMillis);
        return new JSONObject().put("ok", true).put("task_id", id).put("title", title)
                .put("when", when).put("message", TaskToolText.created(title, when)).toString();
    }

    private static String list(Host host) throws Exception {
        List<AppDatabase.ScheduledTask> tasks = host.db().listScheduledTasks(false);
        JSONArray arr = new JSONArray();
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
        for (AppDatabase.ScheduledTask t : tasks) {
            long next = TaskScheduler.nextTriggerAt(t);
            arr.put(new JSONObject()
                    .put("task_id", t.id)
                    .put("title", t.title)
                    .put("prompt", t.prompt)
                    .put("enabled", t.enabled)
                    .put("next_run", next > 0 ? fmt.format(new Date(next)) : TaskToolText.neverAgain()));
        }
        return new JSONObject().put("ok", true).put("count", tasks.size()).put("tasks", arr).toString();
    }

    private static String manage(Host host, JSONObject args) throws Exception {
        AppDatabase db = host.db();
        String action = args.optString("action", "");
        long id = args.optLong("task_id", 0);
        AppDatabase.ScheduledTask t = db.getScheduledTask(id);
        if (t == null) return err(TaskToolText.taskNotFound(id));
        if ("cancel".equals(action)) {
            TaskScheduler.cancel(host.context(), id);
            db.deleteScheduledTask(id);
            return new JSONObject().put("ok", true).put("message", TaskToolText.cancelled(t.title)).toString();
        }
        if ("pause".equals(action)) {
            db.setScheduledTaskEnabled(id, false);
            TaskScheduler.cancel(host.context(), id);
            return new JSONObject().put("ok", true).put("message", TaskToolText.paused(t.title)).toString();
        }
        if ("resume".equals(action)) {
            db.setScheduledTaskEnabled(id, true);
            TaskScheduler.schedule(host.context(), db.getScheduledTask(id));
            return new JSONObject().put("ok", true).put("message", TaskToolText.resumed(t.title)).toString();
        }
        return err(TaskToolText.unknownAction(action));
    }

    /** 一次性任务：给了延迟就按延迟，没给就 1 分钟后。 */
    static long onceAt(long now, int delayMin) {
        return now + (delayMin > 0 ? delayMin * 60_000L : 60_000L);
    }

    static String describeWhen(int type, int hour, int minute, int dow, long timeMillis) {
        String hm = String.format(Locale.CHINA, "%02d:%02d", hour, minute);
        if (type == 0) {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date(timeMillis));
        }
        if (type == 1) return TaskToolText.daily(hm);
        return TaskToolText.weekday(dow) + " " + hm;
    }

    static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static String err(String msg) { return ToolJson.err(msg); }
}