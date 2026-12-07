package com.linyuan.app.tools;

import org.json.JSONArray;
import org.json.JSONObject;

/** 定时任务与自我唤醒的工具 schema（V3-021 从 ToolRegistry 外提，字段与文案不变）。 */
final class TaskToolCatalog {

    private TaskToolCatalog() { }

    static void addTaskTools(JSONArray tools) {
        try {
            JSONObject ct = new JSONObject();
            ct.put("name", "create_task");
            ct.put("description", "Create a scheduled task (runs automatically at its time; the result is written back into the current conversation and you are notified)."
                    + "Use it for: ① reminding the user of something (\"remind me about the meeting at 3 pm tomorrow\"); ② scheduled automatic searches (\"every morning at 8, search the latest news on AI短剧 and 可灵AI\");"
                    + "③ periodic reports (\"every Monday morning give me a summary of last week\")."
                    + "title is a short name (no time info); prompt is the sentence to execute when the time comes (an instruction to yourself — don't include time info in it)."
                    + "Timing parameters: schedule_type 0=run once, 1=daily, 2=weekly; hour/minute are 24-hour;"
                    + "day_of_week is weekly only (1=Monday…7=Sunday); once_delay_minutes is one-shot only (how many minutes from now).");
            JSONObject cprops = new JSONObject();
            cprops.put("title", new JSONObject().put("type", "string").put("description", "Short task name, e.g. \"AI新闻早报\" (AI news morning brief)"));
            cprops.put("prompt", new JSONObject().put("type", "string").put("description", "The natural-language instruction to execute when the time comes (written to the AI itself, no time info)"));
            cprops.put("schedule_type", new JSONObject().put("type", "integer").put("description", "0=one-shot, 1=daily, 2=weekly"));
            cprops.put("hour", new JSONObject().put("type", "integer").put("description", "Hour (0-23), for daily/weekly"));
            cprops.put("minute", new JSONObject().put("type", "integer").put("description", "Minute (0-59), for daily/weekly"));
            cprops.put("day_of_week", new JSONObject().put("type", "integer").put("description", "Day of week (1=Monday…7=Sunday), weekly only"));
            cprops.put("once_delay_minutes", new JSONObject().put("type", "integer").put("description", "Run once after this many minutes; one-shot only"));
            cprops.put("only_if_important", new JSONObject().put("type", "boolean").put("description", "true=notify only when the result is genuinely worth notifying (for \"tell me if...\" style monitoring tasks)"));
            ct.put("parameters", new JSONObject().put("type", "object").put("properties", cprops)
                    .put("required", new JSONArray().put("title").put("prompt").put("schedule_type")));
            tools.put(new JSONObject().put("type", "function").put("function", ct));

            JSONObject lt = new JSONObject();
            lt.put("name", "list_tasks");
            lt.put("description", "List the currently configured scheduled tasks (with next run time and enabled state). Call it when the user asks what reminders/tasks they have set.");
            lt.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            tools.put(new JSONObject().put("type", "function").put("function", lt));

            JSONObject dt = new JSONObject();
            dt.put("name", "manage_task");
            dt.put("description", "Manage scheduled tasks: action=cancel cancels (will never run again; requires an explicit user request); action=pause pauses; action=resume resumes.");
            JSONObject dprops = new JSONObject();
            dprops.put("action", new JSONObject().put("type", "string").put("enum", new JSONArray().put("cancel").put("pause").put("resume")));
            dprops.put("task_id", new JSONObject().put("type", "integer").put("description", "Task id (look it up with list_tasks first)"));
            dt.put("parameters", new JSONObject().put("type", "object").put("properties", dprops)
                    .put("required", new JSONArray().put("action").put("task_id")));
            tools.put(new JSONObject().put("type", "function").put("function", dt));
        } catch (Exception ignored) { }
    }

    static void addScheduleSelfTool(JSONArray tools) {
            try {
                JSONObject sst = new JSONObject();
                sst.put("name", "schedule_self");
                sst.put("description", "Set, list or remove your OWN one-shot wake-up times (for continuing a task later). "
                        + "Each time you set fires ONCE and then disappears - if you need it again after that, set it again at that point. "
                        + "Limits (enforced by the system): at least 5 minutes ahead, at most 15 days ahead, "
                        + "one created per 5 minutes at most (you cannot set a dozen in the same minute), "
                        + "and any two of yours at least 5 minutes apart. A rejected add comes back with the reason and your current list. "
                        + "To repeat a step, wake yourself, do it, then set the next one from there. "
                        + "The user's repeating times are not yours to touch - this tool only manages what you set.");
                JSONObject ssp = new JSONObject();
                ssp.put("action", new JSONObject().put("type", "string")
                        .put("enum", new JSONArray().put("add").put("list").put("remove")));
                ssp.put("delay_minutes", new JSONObject().put("type", "integer")
                        .put("description", "For add, relative form: wake me in N minutes (at least 5, at most 21600 = 15 days). E.g. 60 = one hour from now."));
                ssp.put("date", new JSONObject().put("type", "string")
                        .put("description", "For add, absolute form: the date, format YYYY-MM-DD (within 15 days). Use together with time."));
                ssp.put("times", new JSONObject().put("type", "string")
                        .put("description", "For add, absolute form: one or more clock times, HH:mm (24-hour), comma-separated, "
                                + "e.g. \"03:00, 09:30, 21:00\". Use together with date - this is how you set several times on one day."));
                ssp.put("note", new JSONObject().put("type", "string")
                        .put("description", "For add, optional: one line on what this wake-up is for (your own note)."));
                ssp.put("id", new JSONObject().put("type", "integer")
                        .put("description", "For remove: the id of the entry to drop (see action=list)."));
                sst.put("parameters", new JSONObject().put("type", "object").put("properties", ssp)
                        .put("required", new JSONArray().put("action")));
                tools.put(new JSONObject().put("type", "function").put("function", sst));
            } catch (Exception ignored) { }
    }
}