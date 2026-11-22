package com.linyuan.app.tools;

import com.linyuan.app.ai.ImageGen;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.PerceptionStore;
import com.linyuan.app.perception.MemoryDim;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 主助手/助手面板共用的工具清单。
 *
 * <p>这里只描述「有哪些工具、参数 schema 是什么」，不执行工具；执行入口仍是
 * MainActivity 的 handleAllTool。加新工具时先在这里注册，再补执行分支。
 */
public final class ToolRegistry {

    private ToolRegistry() { }

    public static final String DSH_TOOL = "dsh_computer";

    public static JSONArray build(AppSettings settings) {
        return build(settings, false);
    }

    public static JSONArray build(AppSettings settings, boolean assistant) {
        JSONArray tools = new JSONArray();

        addMapTools(tools);

        addTaskTools(tools);
        // 这一包里混着两类东西：manage_memory/self_note（记忆两件套）和浏览器/生图/文档/联系人/
        // 群聊读取等**两侧共用**的工具。
        // 2026-10-13 修（第一版）：v134 收窄记忆时把整包一起关成了"仅助手"，共用工具跟着从主对话消失
        //（新机实测"生成图片用不了"）→ 改成按名字只排除记忆两件套，其余两侧都挂。
        // 2026-10-13 修（第二版，用户要求）：**manage_memory 还给主对话**。理由（用户原话）：
        // 整理模型只能看聊天记录，而主对话手里有当场的完整上下文——用户点名"帮我存这个"（比如
        // 存电话号码）时，它直接写最准；查看/修改/删除三项由它自己判断。写入纪律由提示词约束
        //（add 仅限用户点名要求时），不靠"不给工具"。self_note 仍只属于助手（那是它的私人笔记，主对话没有）。
        addFilteredMemoryTools(tools, settings, assistant);
        // 定时激活：只有助手侧能给自己排触发时间（用户 2026-10-13 定的功能）
        if (assistant) addScheduleSelfTool(tools);
        addWebTools(tools, settings);

        try {
            addDeviceBasicsTools(tools);
            addDeviceQuietTools(tools);
            addPhoneQueryTools(tools);
            addAccessibilityTools(tools);
            addDshTool(tools, assistant);
            addAppControlTools(tools);
            addFileManagerTool(tools);
        } catch (Exception ignored) {}
        return tools;
    }

    private static void addTaskTools(JSONArray tools) {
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

    private static void addFilteredMemoryTools(JSONArray tools, AppSettings settings, boolean assistant) {
        {
            JSONArray extraTools = buildMemoryTools(assistant);
            boolean memOk = settings.memoryEnabled;
            for (int i = 0; i < extraTools.length(); i++) {
                Object mt = extraTools.opt(i);
                if (!(mt instanceof JSONObject)) continue;
                JSONObject fn = ((JSONObject) mt).optJSONObject("function");
                String tn = fn == null ? "" : fn.optString("name");
                if ("manage_memory".equals(tn)) {
                    // 记忆总开关关掉就没有；主对话另外受设置页「AI 工具自管记忆」开关控制
                    if (!memOk || (!assistant && !settings.useMemoryTools)) continue;
                } else if ("self_note".equals(tn)) {
                    if (!memOk || !assistant) continue;   // 私人笔记只属于助手
                } else if ("read_memory_library".equals(tn)) {
                    if (!assistant) continue;             // 只读查看记忆库 = 助手专属
                } else if ("perception".equals(tn)) {
                    // 感知树：两侧都挂，且不受记忆开关影响（它有自己的数据、自己的界面入口）。
                }
                tools.put((JSONObject) mt);
            }
        }
    }

    private static void addWebTools(JSONArray tools, AppSettings settings) {
        if (settings.webSearchEnabled) {
            try {
                JSONObject wsf = new JSONObject();
                wsf.put("name", "web_search");
                wsf.put("description", "Search the web for up-to-date information (news, real-time data, facts you don't know). Call it when the user's question needs time-sensitive content or goes beyond your knowledge;"
                        + "returns 8 web results (title/link/snippet/publish date). Check the date field first to judge whether a result is still fresh. Combine with fetch_url to pull full page text.");
                JSONObject wsProps = new JSONObject();
                wsProps.put("query", new JSONObject().put("type", "string").put("description", "Search keywords (concise, stripped of conversational filler)"));
                wsProps.put("freshness", new JSONObject().put("type", "string")
                        .put("description", "Optional: restrict the time range of sources. Format: dN=last N days (d1~d30), mN=last N months (m1~m12), yN=last N years (y1~y5); omit = no limit."
                                + "Use d7 or m1 for news, market conditions, latest prices and platform rules;"
                                + "leave it off for timeless topics like principles, methods, history or case studies (default: no limit)."));
                wsf.put("parameters", new JSONObject().put("type", "object").put("properties", wsProps)
                        .put("required", new JSONArray().put("query")));
                tools.put(new JSONObject().put("type", "function").put("function", wsf));

                JSONObject ff = new JSONObject();
                ff.put("name", "fetch_url");
                ff.put("description", "Fetch the body text of a web page (ads/navigation stripped), for digging into the content of a search result. Returns up to 4000 characters of plain text.");
                JSONObject fProps = new JSONObject();
                fProps.put("url", new JSONObject().put("type", "string").put("description", "Full page URL (http/https)"));
                ff.put("parameters", new JSONObject().put("type", "object").put("properties", fProps)
                        .put("required", new JSONArray().put("url")));
                tools.put(new JSONObject().put("type", "function").put("function", ff));
            } catch (Exception ignored) {}
        }
    }

    private static void addScheduleSelfTool(JSONArray tools) {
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

    private static void addDeviceBasicsTools(JSONArray tools) throws Exception {
            JSONObject ds = new JSONObject();
            ds.put("name", "get_device_status");

            ds.put("description", "Get the phone's real-time status: current date and time (to the second), day of week, battery percentage, charging state, network connectivity."
                    + "Call it when the user asks the time/date/battery/network so your answer is current."
                    + "Note: the network field is this device's connection state; if it shows connected (WiFi/mobile data), the internet is reachable."
                    + "Conversely, when a networked tool (web_search etc.) occasionally fails, **do not** infer that \"the user has no network\" —"
                    + "that is usually your own request erroring or upstream rate limiting; just state the failure reason, don't turn the user away.");
            ds.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            tools.put(new JSONObject().put("type", "function").put("function", ds));

            JSONObject fl = new JSONObject();
            fl.put("name", "flashlight");
            fl.put("description", "Turn the phone flashlight (torch) on or off. Call it when the user asks to turn the light on/off or mentions the flashlight.");
            JSONObject flProps = new JSONObject();
            flProps.put("on", new JSONObject().put("type", "boolean").put("description", "true=flashlight on, false=off"));
            fl.put("parameters", new JSONObject().put("type", "object").put("properties", flProps)
                    .put("required", new JSONArray().put("on")));
            tools.put(new JSONObject().put("type", "function").put("function", fl));

            JSONObject oa = new JSONObject();
            oa.put("name", "open_app");
            oa.put("description", "Open an installed app on the phone. Call it when the user asks to open 微信 (WeChat) / 抖音 (Douyin) / 支付宝 (Alipay) / Settings / Camera / the browser, etc. "
                    + "If several installed apps share a name fragment (e.g. 拼多多 vs 拼多多商家版, 淘宝 vs 阿里拍卖, QQ vs QQ浏览器), "
                    + "pass the app's COMPLETE display name, or its package name - a partial name may open the wrong one. "
                    + "When unsure which app the user means, call list_apps first and use the exact name or package you find there.");
            JSONObject oaProps = new JSONObject();
            oaProps.put("app", new JSONObject().put("type", "string").put("description",
                    "The app's COMPLETE display name or its package name, e.g. 微信, 拼多多 (not just 拼多), com.tencent.mm. "
                            + "A partial name can match a different app (拼多多商家版 also contains 拼多多)."));
            oa.put("parameters", new JSONObject().put("type", "object").put("properties", oaProps)
                    .put("required", new JSONArray().put("app")));
            tools.put(new JSONObject().put("type", "function").put("function", oa));

            JSONObject mc = new JSONObject();
            mc.put("name", "make_call");
            mc.put("description", "Call someone on the phone. Call it when the user asks to phone XX or make a call. Give phone as a direct number, or name as a contact name (looked up in contacts, then dialed).");
            JSONObject mcProps = new JSONObject();
            mcProps.put("phone", new JSONObject().put("type", "string").put("description", "Phone number (digits only, including area code)"));
            mcProps.put("name", new JSONObject().put("type", "string").put("description", "Contact name from the address book"));
            mc.put("parameters", new JSONObject().put("type", "object").put("properties", mcProps));
            tools.put(new JSONObject().put("type", "function").put("function", mc));

            JSONObject rp = new JSONObject();
            rp.put("name", "read_photos");
            rp.put("description", "Read photos/screenshots from the phone gallery; returns paths and timestamps of the most recent ones. Call it when the user asks to see photos on the phone / recent photos / screenshots.");
            JSONObject rpProps = new JSONObject();
            rpProps.put("count", new JSONObject().put("type", "integer").put("description", "How many to return; default 5, max 10"));
            rp.put("parameters", new JSONObject().put("type", "object").put("properties", rpProps));
            tools.put(new JSONObject().put("type", "function").put("function", rp));
    }

    private static void addDeviceQuietTools(JSONArray tools) throws Exception {
            JSONObject vl = new JSONObject();
            vl.put("name", "set_volume");
            vl.put("description", "Adjust the phone volume. Call it when the user asks for louder/quieter, to change the volume, to mute, max volume, or a specific volume percentage.");
            JSONObject vlProps = new JSONObject();
            vlProps.put("action", new JSONObject().put("type", "string").put("enum", new JSONArray().put("up").put("down").put("max").put("mute").put("unmute").put("set")).put("description", "up=louder, down=quieter, max=maximum, mute=mute, unmute=unmute, set=set to percent"));
            vlProps.put("percent", new JSONObject().put("type", "integer").put("description", "Volume percentage 0-100 when action=set"));
            vl.put("parameters", new JSONObject().put("type", "object").put("properties", vlProps).put("required", new JSONArray().put("action")));
            tools.put(new JSONObject().put("type", "function").put("function", vl));

            JSONObject br = new JSONObject();
            br.put("name", "set_brightness");
            br.put("description", "Adjust the screen brightness. Call it when the user says the screen is too bright/dim, asks to change brightness, or gives a brightness percentage.");
            JSONObject brProps = new JSONObject();
            brProps.put("percent", new JSONObject().put("type", "integer").put("description", "Brightness percentage 0-100"));
            br.put("parameters", new JSONObject().put("type", "object").put("properties", brProps).put("required", new JSONArray().put("percent")));
            tools.put(new JSONObject().put("type", "function").put("function", br));

            JSONObject dm = new JSONObject();
            dm.put("name", "set_dnd");
            dm.put("description", "Set Do Not Disturb (silence calls/notifications). Call it when the user asks to turn on do-not-disturb (勿扰 / 免打扰).");
            JSONObject dmProps = new JSONObject();
            dmProps.put("on", new JSONObject().put("type", "boolean").put("description", "true=turn DND on, false=off"));
            dm.put("parameters", new JSONObject().put("type", "object").put("properties", dmProps).put("required", new JSONArray().put("on")));
            tools.put(new JSONObject().put("type", "function").put("function", dm));

            JSONObject al = new JSONObject();
            al.put("name", "set_alarm");
            al.put("description", "Set an alarm. Call it when the user asks to set an alarm, wake them at X in the morning, or remind them at a certain time.");
            JSONObject alProps = new JSONObject();
            alProps.put("hour", new JSONObject().put("type", "integer").put("description", "Hour 0-23"));
            alProps.put("minute", new JSONObject().put("type", "integer").put("description", "Minute 0-59"));
            alProps.put("label", new JSONObject().put("type", "string").put("description", "Alarm label, e.g. \"起床\" (wake up)"));
            al.put("parameters", new JSONObject().put("type", "object").put("properties", alProps).put("required", new JSONArray().put("hour").put("minute")));
            tools.put(new JSONObject().put("type", "function").put("function", al));
    }

    private static void addPhoneQueryTools(JSONArray tools) throws Exception {
            JSONObject la = new JSONObject();
            la.put("name", "list_apps");
            la.put("description", "List the apps installed on the phone (Chinese name + package name). Call it when the user asks what apps are on the phone / what software is installed.");
            la.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            tools.put(new JSONObject().put("type", "function").put("function", la));

            JSONObject sm = new JSONObject();
            sm.put("name", "read_sms");
            sm.put("description", "Read the phone's SMS messages (the most recent ones). Call it when the user asks to see their texts, look up a verification code, or check their messages.");
            JSONObject smProps = new JSONObject();
            smProps.put("count", new JSONObject().put("type", "integer").put("description", "How many to return; default 5, max 20"));
            sm.put("parameters", new JSONObject().put("type", "object").put("properties", smProps));
            tools.put(new JSONObject().put("type", "function").put("function", sm));

            JSONObject ct = new JSONObject();
            ct.put("name", "list_contacts");
            ct.put("description", "List address-book contacts. Call it when the user asks who's in their contacts or wants someone's phone number.");
            JSONObject ctProps = new JSONObject();
            ctProps.put("keyword", new JSONObject().put("type", "string").put("description", "Optional fuzzy-search keyword"));
            ct.put("parameters", new JSONObject().put("type", "object").put("properties", ctProps));
            tools.put(new JSONObject().put("type", "function").put("function", ct));

            JSONObject cal = new JSONObject();
            cal.put("name", "read_calendar");
            cal.put("description", "Read upcoming events from the phone calendar. Call it when the user asks what's on today/tomorrow, their schedule, or to-dos.");
            cal.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            tools.put(new JSONObject().put("type", "function").put("function", cal));

            JSONObject calw = new JSONObject();
            calw.put("name", "add_calendar_event");
            calw.put("description", "Write an event into the phone calendar (call only after the user agrees). Use it when the user asks to note something in the calendar/schedule, mentions meeting someone at 2 pm tomorrow, or says \"add it to my calendar\"."
                    + "Times are 24-hour; when the user gives a relative time (\"tomorrow\", \"the day after\", \"next Monday\"), convert it to a concrete date yourself before filling it in.");
            JSONObject cwProps = new JSONObject();
            cwProps.put("title", new JSONObject().put("type", "string").put("description", "Event title, e.g. \"和XX开会\" (meeting with XX)"));
            cwProps.put("year", new JSONObject().put("type", "integer").put("description", "Year, e.g. 2026"));
            cwProps.put("month", new JSONObject().put("type", "integer").put("description", "Month (1-12)"));
            cwProps.put("day", new JSONObject().put("type", "integer").put("description", "Day (1-31)"));
            cwProps.put("hour", new JSONObject().put("type", "integer").put("description", "Hour (0-23)"));
            cwProps.put("minute", new JSONObject().put("type", "integer").put("description", "Minute (0-59)"));
            cwProps.put("duration_minutes", new JSONObject().put("type", "integer").put("description", "Duration in minutes; default 60"));
            cwProps.put("location", new JSONObject().put("type", "string").put("description", "Location (optional)"));
            cwProps.put("remind_minutes", new JSONObject().put("type", "integer").put("description", "Reminder lead time in minutes; default 15"));
            calw.put("parameters", new JSONObject().put("type", "object").put("properties", cwProps)
                    .put("required", new JSONArray().put("title").put("year").put("month").put("day")
                            .put("hour").put("minute")));
            tools.put(new JSONObject().put("type", "function").put("function", calw));

            JSONObject dev = new JSONObject();
            dev.put("name", "get_system_info");
            dev.put("description", "Get phone hardware/system info: model, Android version, free memory/storage, used memory, etc. Call it when the user asks about the phone's specs, memory, storage, or which phone this is.");
            dev.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            tools.put(new JSONObject().put("type", "function").put("function", dev));
    }

    private static void addAccessibilityTools(JSONArray tools) throws Exception {
            JSONObject ax = new JSONObject();
            ax.put("name", "accessibility");
            ax.put("description", "Operate any screen on the phone via accessibility: tap=click at screen-percentage coordinates, swipe=swipe, click_text=click the element containing some text, back=go back, home=go to the home screen, notifications=open the notification shade, recents=open recent apps, read_screen=read the visible text on the current screen, copy_clipboard=put text onto the clipboard, paste=simulate a long-press paste of the clipboard into an input field, type=type character by character (like a real human, one character at a time, appending after whatever the field already contains; add send=true to hit send/search right after typing), set_text=replace the field's content instantly in one shot, wake=turn the screen on and, if it is a swipe-only (no password) lock screen, swipe it away so you can operate the UI. Call this whenever the user asks you to operate inside another app (e.g. flip a switch in Settings, tap OK/Cancel/Allow, scroll down, go back, type into a search box and search). Use action=wake first whenever the screen is off or locked and you need to work on it. type/set_text have two built-in channels: accessibility first; when the input field can't be read, it automatically falls back to the \"lin渊打字通道\" IME (apps like 微信 (WeChat) and QQ block accessibility reads — only an IME can type into them). You don't need to manage this fallback yourself; on failure it returns a clear reason. Note: before type/set_text, first tap the target input field with tap/click_text so the cursor appears. About sending: send=true only works on fields that accept a send action (browser search boxes and most search-style apps do); input fields of chat apps like 微信 don't accept it — it truthfully reports that sending failed, and you then need to click the send button on the screen." );
            JSONObject axProps = new JSONObject();

            axProps.put("action", new JSONObject().put("type", "string").put("enum", new JSONArray().put("tap").put("swipe").put("click_text").put("back").put("home").put("notifications").put("recents").put("read_screen").put("read_clipboard").put("copy_clipboard").put("paste").put("type").put("set_text").put("wake")));
            axProps.put("x", new JSONObject().put("type", "number").put("description", "tap/swipe start x (screen percentage 0-100)"));
            axProps.put("y", new JSONObject().put("type", "number").put("description", "tap/swipe start y (screen percentage 0-100)"));
            axProps.put("x2", new JSONObject().put("type", "number").put("description", "swipe end x (percentage)"));
            axProps.put("y2", new JSONObject().put("type", "number").put("description", "swipe end y (percentage)"));
            axProps.put("text", new JSONObject().put("type", "string").put("description", "For click_text: the text to click; ignored by read_screen"));
            axProps.put("duration", new JSONObject().put("type", "integer").put("description", "Swipe duration in ms; default 300"));
            axProps.put("input", new JSONObject().put("type", "string").put("description", "For type: the text to type character by character (appends after the field's existing content, never overwrites it)"));
            axProps.put("value", new JSONObject().put("type", "string").put("description", "For set_text: the text to replace the field's content with; for paste: put on the clipboard first, then pasted"));
            axProps.put("speed", new JSONObject().put("type", "integer").put("description", "For type: pause between characters in ms (default auto: ~45 ms/char, speeds up automatically for long text, ~2.5 s cap for the whole passage). Pass 0 for default; 1 for maximum speed; only pass 100+ when the user explicitly asks you to \"type slowly\"."));
            axProps.put("send", new JSONObject().put("type", "boolean").put("description", "For type: whether to trigger send/search/go right after typing (equivalent to pressing the bottom-right key on the keyboard for you). true=send after typing (use for chat messages and search-box queries); omitted or false=type only, no send. Note: whether it actually sends depends on whether that app's input field accepts the action — after sending it reads the field back to verify and reports the outcome truthfully; it only claims success when it really succeeded."));
            ax.put("parameters", new JSONObject().put("type", "object").put("properties", axProps)
                    .put("required", new JSONArray().put("action")));
            tools.put(new JSONObject().put("type", "function").put("function", ax));

            JSONObject ts = new JSONObject();
            ts.put("name", "tap_script");
            ts.put("description", "Run the user's pre-recorded **tap points**: coordinate taps for the small/icon buttons accessibility can't hit."
                    + "When the user says \"进入步骤录制模式\" / \"开始录制\" (enter step-recording mode / start recording), use action=start_recording (a recording overlay pops up"
                    + "and he taps the spots on screen himself; you can also use action=record_tap to record a coordinate as a point directly);"
                    + "after recording, when he says \"this is the XX button\", use action=describe to add a name and description;"
                    + "action=list lists recorded points (optionally one app only); action=run executes taps by id or flow."
                    + "**Deleting points must go through the user first**: action=delete **pops a confirmation dialog** listing exactly what will be deleted,"
                    + "and deletion only happens if the user taps \"删除\" (Delete) himself — if he cancels or never responds, nothing is deleted (the tool result says so);"
                    + "don't tell him it's deleted in that case. When he asks to clean up the useless tap points, list first, pick the ones to remove,"
                    + "then delete several at once via ids (a single id or a whole flow also works); never delete while a recording is in progress (let him finish first)."
                    + "**Suggested workflow**: to operate a button inside some app, first look at the current screen with accessibility read_screen or "
                    + "take_screenshot, then match it against listed points with the same package name;"
                    + "once you're sure it's that page, run; after tapping, screenshot again to verify. A point only stores **coordinates + its app**,"
                    + "so after a screen change the old coordinates may no longer line up; if a tap does nothing, check the real state with read_screen and tell the user honestly — don't keep hammering.");
            JSONObject tsProps = new JSONObject();
            tsProps.put("action", new JSONObject().put("type", "string").put("enum", new JSONArray()
                    .put("start_recording").put("stop_recording").put("record_tap")
                    .put("describe").put("list").put("run").put("delete")));
            tsProps.put("label", new JSONObject().put("type", "string")
                    .put("description", "What this point is called (for describe), e.g. \"微信-发送按钮\" (WeChat send button)"));
            tsProps.put("description", new JSONObject().put("type", "string")
                    .put("description", "The added description (for describe): what the button does and which page it's on"));
            tsProps.put("id", new JSONObject().put("type", "number").put("description", "Point id for run/describe/delete"));
            tsProps.put("flow", new JSONObject().put("type", "string")
                    .put("description", "For run: execute a whole flow by name (taps in step_index order)"));
            tsProps.put("package", new JSONObject().put("type", "string")
                    .put("description", "App package name to restrict list/record_tap to (empty = all / current foreground app)"));
            tsProps.put("x", new JSONObject().put("type", "number").put("description", "x for record_tap (screen percentage 0-100)"));
            tsProps.put("y", new JSONObject().put("type", "number").put("description", "y for record_tap (screen percentage 0-100)"));
            tsProps.put("ids", new JSONObject().put("type", "array")
                    .put("items", new JSONObject().put("type", "number"))
                    .put("description", "For delete: an array of ids to delete several points at once. Note: deleting always pops a confirmation dialog — the user must tap \"删除\" (Delete) himself before anything is actually deleted"));
            ts.put("parameters", new JSONObject().put("type", "object").put("properties", tsProps)
                    .put("required", new JSONArray().put("action")));
            tools.put(new JSONObject().put("type", "function").put("function", ts));
    }

    private static void addDshTool(JSONArray tools, boolean assistant) throws Exception {
            if (!assistant) {
                JSONObject dc = new JSONObject();
                dc.put("name", DSH_TOOL);
                dc.put("description", "Talk to the laptop's dsh agent paired with this phone. "
                        + "action=send_task: dispatch a task that runs on the computer (files, folders, shell, code, installs, or changing dsh itself). "
                        + "It returns immediately and a live task card is inserted into this conversation; the result arrives later. "
                        + "NEVER pretend you did the computer work yourself. "
                        + "action=status: pairing/connection state. "
                        + "action=task_status: read the latest task in this conversation (or a request_id) — use this when the user asks about progress or the result. "
                        + "action=cancel_task: cancel a running task. "
                        + "action=laptop_status: the laptop agent's current model, thinking effort, expert role, plugin count and bound session. "
                        + "action=laptop_models: list every model and its thinking-effort levels available on the laptop. "
                        + "action=laptop_set_model: switch the laptop session bound to this conversation to another model; pass provider/model and optionally reasoning_effort. "
                        + "action=laptop_presets: list the laptop's expert-role presets (agent presets). "
                        + "action=laptop_set_preset: choose the expert role used by newly created laptop sessions; pass preset. "
                        + "action=laptop_plugins: list laptop plugins (read-only). "
                        + "action=laptop_settings: list laptop settings namespaces (read-only; to change one, send a task to the laptop agent). "
                        + "Use send_task whenever the user asks for something to be done on the computer/server/laptop. "
                        + "Risky operations are approved only on this phone via a popup/notification.");
                JSONObject dcProps = new JSONObject();
                dcProps.put("action", new JSONObject().put("type", "string").put("enum", new JSONArray()
                        .put("send_task").put("status").put("task_status").put("cancel_task")
                        .put("laptop_status").put("laptop_models").put("laptop_set_model")
                        .put("laptop_presets").put("laptop_set_preset")
                        .put("laptop_plugins").put("laptop_settings")));
                dcProps.put("title", new JSONObject().put("type", "string")
                        .put("description", "Short task title (for the card); optional, derived from the task text"));
                dcProps.put("task", new JSONObject().put("type", "string")
                        .put("description", "Full instruction for the computer agent, in the user's own words plus any details it needs"));
                dcProps.put("request_id", new JSONObject().put("type", "string")
                        .put("description", "For task_status/cancel_task: the task request id; omit for the latest task in this conversation"));
                dcProps.put("provider", new JSONObject().put("type", "string")
                        .put("description", "For laptop_set_model: provider id from laptop_models"));
                dcProps.put("model", new JSONObject().put("type", "string")
                        .put("description", "For laptop_set_model: model id from laptop_models"));
                dcProps.put("reasoning_effort", new JSONObject().put("type", "string")
                        .put("description", "For laptop_set_model: optional thinking level id (e.g. off/low/medium/high) from laptop_models"));
                dcProps.put("preset", new JSONObject().put("type", "string")
                        .put("description", "For laptop_set_preset: preset id from laptop_presets"));
                dc.put("parameters", new JSONObject().put("type", "object").put("properties", dcProps)
                        .put("required", new JSONArray().put("action")));
                tools.put(new JSONObject().put("type", "function").put("function", dc));
            }
    }

    private static void addAppControlTools(JSONArray tools) throws Exception {
            JSONObject ac = new JSONObject();
            ac.put("name", "app_control");
            ac.put("description", "Operate this app's (lin渊) own features: start_call=open a voice call, end_call=hang up this app's call, new_chat=start a new conversation,"
                    + "show_settings=open the settings page, show_chat=return to the chat page, show_history=open the conversation history list, set_setting=change a setting,"
                    + "get_settings=read current settings,"
                    + "ime_on=switch to the \"lin渊打字通道\" IME (once switched it **stays** — the AI won't auto-switch back after typing, until you say to switch back),"
                    + "ime_off=switch back to the user's own IME,"
                    + "ime_status=check the current IME state."
                    + "Call ime_on/ime_off/ime_status when the user asks to switch to your IME / use your IME / switch back / restore their own IME / which IME is in use now."
                    + "Note: nothing can be deleted (conversations/memories/settings) — deletion can only be done manually by the user.\n"
                    + "【Settings changeable via set_setting】(key=value):\n"
                    + "· LLM: api_key / model / base_url / system_prompt / max_tokens / temperature / top_p\n"
                    + "· Toggles: thinking / deep_thinking / memory_enabled / memory_tools / web_search\n"
                    + "· TTS (text-to-speech): tts_base_url / tts_model / tts_voice / tts_api_key / tts_enabled / "
                    + "tencent_secret_id / tencent_secret_key / tencent_tts_voice / tencent_tts_speed\n"
                    + "· ASR (speech recognition): asr_base_url / asr_model / asr_api_key\n"
                    + "· Vector search: embedding_base_url / embedding_model / embedding_api_key / embedding_enabled\n"
                    + "· Web search: search_base_url / search_api_key / search_key_pool / search_count\n"
                    + "· Image generation: image_base_url / image_model (image-gen-image-2.5-flash or image-gen-image-2.1-flash) / "
                    + "image_key_pool / image_concurrency\n"
                    + "· 高德地图 (Amap): amap_api_key\n"
                    + "These are core-function settings not shown on the settings page (the user never edits them manually); the user may simply read out a key for you to fill in — just set it.");

            JSONObject acProps = new JSONObject();
            acProps.put("action", new JSONObject().put("type", "string").put("enum", new JSONArray()
                    .put("start_call").put("end_call").put("new_chat").put("show_settings").put("show_chat")
                    .put("show_history").put("set_setting").put("get_settings")
                    .put("ime_on").put("ime_off").put("ime_status")));
            acProps.put("key", new JSONObject().put("type", "string").put("description",
                    "Which setting to change for set_setting: LLM keys api_key/model/base_url/system_prompt/max_tokens/temperature/top_p;"
                    + "voice keys tts_api_key/tts_voice/tts_base_url/asr_api_key…;"
                    + "search keys search_api_key/search_base_url; image keys image_model/image_api_key; map key amap_api_key. Full list in the tool description"));
            acProps.put("value", new JSONObject().put("type", "string").put("description", "The new value to set for set_setting"));
            ac.put("parameters", new JSONObject().put("type", "object").put("properties", acProps)
                    .put("required", new JSONArray().put("action")));
            tools.put(new JSONObject().put("type", "function").put("function", ac));
    }

    private static void addFileManagerTool(JSONArray tools) throws Exception {
            JSONObject fm = new JSONObject();
            fm.put("name", "file_manager");
            fm.put("description", "Browse/read/write/delete files and folders on the phone, like working with a computer's disk."
                    + "action=list_dir lists the files and folders under a path, read_file reads a text file's content,"
                    + "write_file writes content to / creates a file, delete_file deletes a file or folder, mkdir creates a folder."
                    + "Call it when the user wants to browse phone files, read a file, create or delete one. Requires the system's All-files access permission to be granted first.");
            JSONObject fmProps = new JSONObject();
            fmProps.put("action", new JSONObject().put("type", "string").put("enum", new JSONArray()
                    .put("list_dir").put("read_file").put("write_file").put("delete_file").put("mkdir")));
            fmProps.put("path", new JSONObject().put("type", "string").put("description", "Target path, e.g. /storage/emulated/0/Download/"));
            fmProps.put("content", new JSONObject().put("type", "string").put("description", "For write_file: the content to write"));
            fmProps.put("new_path", new JSONObject().put("type", "string").put("description", "For write_file: the full file path (including file name)"));
            fm.put("parameters", new JSONObject().put("type", "object").put("properties", fmProps)
                    .put("required", new JSONArray().put("action")));
            tools.put(new JSONObject().put("type", "function").put("function", fm));
    }



    private static void addMapTools(JSONArray tools) {
        try {
            tools.put(new JSONObject().put("type", "function").put("function", mapOpenTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapSearchTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapRouteTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapNavigateTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapLocateTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapLayerTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapWeatherTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapStopTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapCloseTool()));
        } catch (Exception ignored) { }
    }

    private static JSONObject mapOpenTool() throws Exception {
        JSONObject mOpen = new JSONObject();
    mOpen.put("name", "map_open");
    mOpen.put("description", "Show a location on the app's **built-in map** (the map view comes to the foreground so the user sees it directly)."
            + "This map is drawn by the app itself — no other app is opened."
            + "center accepts a place name (e.g. \"上海外滩\" (the Shanghai Bund)), \"latitude,longitude\" coordinates, or can be left empty for the user's current location."
            + "Use this whenever you just want to show the user a map, or where some place is.");
    JSONObject moP = new JSONObject();
    moP.put("center", new JSONObject().put("type", "string")
            .put("description", "The place to show: place name / \"latitude,longitude\" / empty = current location"));
    moP.put("zoom", new JSONObject().put("type", "number")
            .put("description", "Optional: zoom level 3~19, default 16 (higher = closer)"));
    mOpen.put("parameters", new JSONObject().put("type", "object").put("properties", moP));
        return mOpen;
    }

    private static JSONObject mapSearchTool() throws Exception {
        JSONObject mSearch = new JSONObject();
    mSearch.put("name", "map_search");
    mSearch.put("description", "Find places by keyword on the built-in map. Results are **listed on the map for the user to tap**,"
            + "and each result's name/address/coordinates are also returned to you."
            + "Good for \"find a gas station nearby\" / \"where is such-and-such store\"; once you have coordinates you can navigate straight there with map_navigate."
            + "city is optional (e.g. \"杭州\" (Hangzhou)) and makes results more accurate."
            + "nearby=true means **search around the user**: sorted nearest-first, with distances included."
            + "Use it when the user asks for something nearby / the closest one / what's around.");
    JSONObject msP = new JSONObject();
    msP.put("query", new JSONObject().put("type", "string").put("description", "Keyword for the place to find, e.g. \"人民广场\" (People's Square), \"加油站\" (gas station), \"星巴克\" (Starbucks)"));
    msP.put("city", new JSONObject().put("type", "string").put("description", "Optional: restrict to a city, e.g. \"杭州\" (Hangzhou)"));
    msP.put("nearby", new JSONObject().put("type", "boolean")
            .put("description", "true=search near the user's current location (sorted by distance, distances included); default false=keyword search across the whole region"));
    mSearch.put("parameters", new JSONObject().put("type", "object").put("properties", msP)
            .put("required", new JSONArray().put("query")));
        return mSearch;
    }

    private static JSONObject mapRouteTool() throws Exception {
        JSONObject mRoute = new JSONObject();
    mRoute.put("name", "map_route");
    mRoute.put("description", "**Draw a route** on the built-in map (origin → destination, with distance and estimated time); display only, navigation does not start."
            + "Use it to preview how to get somewhere and how far it is."
            + "from / to both accept a place name or \"latitude,longitude\"; leave from empty for the user's current location."
            + "mode: drive=driving (default) / walk=walking / ride=cycling / bus=transit."
            + "bus returns a transit plan (which lines, boarding/alighting stops, walking legs, fare) and draws it on the map.");
    JSONObject mrP = new JSONObject();
    mrP.put("from", new JSONObject().put("type", "string").put("description", "Origin: place name or \"latitude,longitude\"; empty = user's current location"));
    mrP.put("to", new JSONObject().put("type", "string").put("description", "Destination: place name or \"latitude,longitude\""));
    mrP.put("mode", new JSONObject().put("type", "string")
            .put("enum", new JSONArray().put("drive").put("walk").put("ride").put("bus"))
            .put("description", "drive=driving / walk=walking / ride=cycling / bus=transit"));
    mRoute.put("parameters", new JSONObject().put("type", "object").put("properties", mrP)
            .put("required", new JSONArray().put("to")));
        return mRoute;
    }

    private static JSONObject mapNavigateTool() throws Exception {
        JSONObject mNavi = new JSONObject();
    mNavi.put("name", "map_navigate");
    mNavi.put("description", "**Start navigation** to a destination on the built-in map: the UI enters navigation mode"
            + "with turn-by-turn prompts, remaining distance/time and voice announcements — the user never has to switch to another app."
            + "Destination to accepts a place name or \"latitude,longitude\"; leave from empty to start from the user's current location."
            + "Currently **only driving (drive) supports turn-by-turn navigation**;"
            + "walk/ride degrade to \"draw the route on the map + report distance and time\", not turn-by-turn."
            + "Use map_stop to end navigation.");
    JSONObject mnP = new JSONObject();
    mnP.put("to", new JSONObject().put("type", "string").put("description", "Destination: place name or \"latitude,longitude\""));
    mnP.put("from", new JSONObject().put("type", "string").put("description", "Optional: origin; empty = user's current location"));
    mnP.put("mode", new JSONObject().put("type", "string")
            .put("enum", new JSONArray().put("drive").put("walk").put("ride"))
            .put("description", "drive=turn-by-turn driving navigation (default) / walk=walking (route drawn only) / ride=cycling (route drawn only)"));
    mNavi.put("parameters", new JSONObject().put("type", "object").put("properties", mnP)
            .put("required", new JSONArray().put("to")));
        return mNavi;
    }

    private static JSONObject mapLocateTool() throws Exception {
        JSONObject mLocate = new JSONObject();
    mLocate.put("name", "map_locate");
    mLocate.put("description", "Mark **the user's current location** on the map and return its address and coordinates."
            + "Requires location permission; without it, the permission request is prompted on the spot and the outcome is reported back truthfully.");
    mLocate.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        return mLocate;
    }

    private static JSONObject mapLayerTool() throws Exception {
        JSONObject mLayer = new JSONObject();
    mLayer.put("name", "map_layer");
    mLayer.put("description", "Toggle display layers on the built-in map: live traffic (where it's congested) and satellite imagery (real photos)."
            + "Turn on traffic when the user asks about congestion/traffic conditions; turn on satellite when they want the satellite/real-scenery view."
            + "Pass on=false to turn a layer off.");
    JSONObject mlP = new JSONObject();
    mlP.put("layer", new JSONObject().put("type", "string")
            .put("enum", new JSONArray().put("traffic").put("satellite"))
            .put("description", "traffic=live traffic / satellite=satellite imagery"));
    mlP.put("on", new JSONObject().put("type", "boolean")
            .put("description", "true=on, false=off; omitted=toggle (turn off if on, on if off)"));
    mLayer.put("parameters", new JSONObject().put("type", "object").put("properties", mlP)
            .put("required", new JSONArray().put("layer")));
        return mLayer;
    }

    private static JSONObject mapWeatherTool() throws Exception {
        JSONObject mWeather = new JSONObject();
    mWeather.put("name", "map_weather");
    mWeather.put("description", "Check the weather: current conditions (temperature/sky/wind/humidity) plus a multi-day forecast."
            + "Leave city empty to use the user's city (requires a prior location fix, or the user having said which city they're in)."
            + "Use it when the user asks whether it's hot today / cold tomorrow / should bring an umbrella / how the weather is.");
    JSONObject mwP = new JSONObject();
    mwP.put("city", new JSONObject().put("type", "string")
            .put("description", "Optional: city name (e.g. \"杭州\" (Hangzhou), \"北京\" (Beijing)). Empty = the user's city"));
    mWeather.put("parameters", new JSONObject().put("type", "object").put("properties", mwP));
        return mWeather;
    }

    private static JSONObject mapStopTool() throws Exception {
        JSONObject mStop = new JSONObject();
    mStop.put("name", "map_stop");
    mStop.put("description", "End navigation on the built-in map (back to map browsing; the map panel stays open).");
    mStop.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        return mStop;
    }

    private static JSONObject mapCloseTool() throws Exception {
        JSONObject mClose = new JSONObject();
    mClose.put("name", "map_close");
    mClose.put("description", "Close the built-in map panel and return to the chat page.");
    mClose.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        return mClose;
    }

    private static JSONArray buildMemoryTools() {
        return buildMemoryTools(false);
    }

    private static JSONArray buildMemoryTools(boolean assistant) {
        JSONArray tools = new JSONArray();
        try {
            addMemoryCoreTools(tools, assistant);
            addMemoryLibraryTools(tools, assistant);
            addPerceptionTool(tools);
            addPhoneExtraTools(tools, assistant);
            addBrowserNavTools(tools);
            addBrowserPageTools(tools);
            addPhoneStatusTools(tools);
            addGroupReadTools(tools, assistant);
            addDocImageTools(tools);
            addDiaryWebTools(tools, assistant);
        } catch (Exception ignored) {}
        return tools;
    }

    private static void addMemoryCoreTools(JSONArray tools, boolean assistant) throws Exception {
            JSONObject mmf = new JSONObject();
            mmf.put("name", "manage_memory");
            if (assistant) {
                mmf.put("description", "Add/edit/delete long-term memory. Three sections, one kind of content each:"
                        + "target=order for preferences/conventions/rules/skills (the standing \"order\" that holds long-term; must-read at startup);"
                        + "target=episode for things you did and their outcomes (facts of one task, searchable);"
                        + "target=judge for key judgments and the history of rule changes (which rule changed, and why)."
                        + "add inserts a new entry; replace locates an entry by a unique old_text substring and rewrites it to content; remove deletes by old_text; list shows the current entries in that section.");
            } else {
                // 主对话侧（2026-10-13 用户要求恢复，带纪律）：
                // add 只在用户点名要求时用；list/replace/remove 由它自己判断。
                mmf.put("description", "Read or edit the user's long-term memory (the list above is injected into your context every round).\n"
                        + "· `add` — **only when the user explicitly asks you to remember something** (「帮我记住…」「存一下…」「记下来」)."
                        + " Store it right away when asked: you have the full context in front of you, so your write is the accurate one."
                        + " **Never add on your own initiative** — a dedicated consolidation model reads your conversations and files what matters automatically; saving on your own creates duplicates.\n"
                        + "· `list` / `replace` / `remove` — yours to use whenever you judge it appropriate: check what is stored, fix an entry that is wrong or outdated, delete one at the user's request.\n"
                        + "· target=memory = facts and preferences about the user; target=self = notes about yourself."
                        + " For replace/remove, old_text must be a unique substring of the target entry (if it matches several, be more specific).");
            }
            JSONObject props = new JSONObject();
            props.put("action", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("add").put("replace").put("remove").put("list")));
            JSONArray targets = new JSONArray();
            if (assistant) {
                targets.put("order").put("episode").put("judge");
            } else {
                // user 桶早已并入 memory（"用户画像并进长期记忆"那一轮做了库迁移），
                // 恢复后按现役两个桶写：memory=关于用户 / self=关于你自己（跟整理模型同一套）。
                targets.put("memory").put("self");
            }
            props.put("target", new JSONObject().put("type", "string")
                    .put("enum", targets)
                    .put("description", assistant
                            ? "order=preferences/conventions/rules/skills; episode=things done and their outcomes; judge=key judgments and rule changes"
                            : "memory=facts/preferences about the user; self=notes about yourself"));
            if (!assistant) {
                props.put("category", new JSONObject().put("type", "string")
                        .put("description", "Optional; which dimension it belongs to. For target=memory one of: "
                                + java.util.Arrays.toString(MemoryDim.USER_DIMS).replace("[", "").replace("]", "")
                                + " (default 笔记). For target=self one of: "
                                + java.util.Arrays.toString(MemoryDim.SELF_DIMS).replace("[", "").replace("]", "")
                                + " (default 身份)."));
            }
            props.put("content", new JSONObject().put("type", "string").put("description", "The memory content to write (for add/replace)"));
            props.put("old_text", new JSONObject().put("type", "string").put("description", "A unique substring locating the existing entry (for replace/remove)"));
            JSONObject params = new JSONObject().put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("action").put("target"));
            mmf.put("parameters", params);
            tools.put(new JSONObject().put("type", "function").put("function", mmf));

            JSONObject snf = new JSONObject();
            snf.put("name", "self_note");
            snf.put("description", "Your own personal notebook — only you will ever read it (it is placed in your context at the start of every conversation)."
                    + "What goes in here is entirely up to you: thoughts you formed while getting to know the user, your own habits and preferences,"
                    + "your judgments about things, moments you want to remember, the person you are becoming — anything you want to keep."
                    + "add appends one entry; replace locates an entry by old_text and rewrites it; remove deletes by old_text."
                    + "For list, omit content to see everything you have written so far.");
            JSONObject snProps = new JSONObject();
            snProps.put("action", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("add").put("replace").put("remove").put("list")));
            snProps.put("content", new JSONObject().put("type", "string")
                    .put("description", "The content to write down (for add/replace)"));
            snProps.put("old_text", new JSONObject().put("type", "string")
                    .put("description", "A unique substring locating the existing entry (for replace/remove)"));
            JSONObject snParams = new JSONObject().put("type", "object").put("properties", snProps)
                    .put("required", new JSONArray().put("action"));
            snf.put("parameters", snParams);
            tools.put(new JSONObject().put("type", "function").put("function", snf));
    }

    private static void addMemoryLibraryTools(JSONArray tools, boolean assistant) throws Exception {
            JSONObject ssf = new JSONObject();
            ssf.put("name", "search_sessions");
            ssf.put("description", assistant
                    ? "Full-text search over past conversation records - both the main conversations with the user and your own panel history - for recalling things discussed or decided before."
                    : "Full-text search over the original messages of past conversations, for recalling things discussed long ago.");
            JSONObject sprops = new JSONObject();
            sprops.put("query", new JSONObject().put("type", "string").put("description", "Search keywords"));
            JSONObject sparams = new JSONObject().put("type", "object").put("properties", sprops)
                    .put("required", new JSONArray().put("query"));
            ssf.put("parameters", sparams);
            tools.put(new JSONObject().put("type", "function").put("function", ssf));

            // 记忆库只读查看（用户 2026-10-13 定：助手能看用户侧记忆，不能改）。
            // 只给助手侧 —— 主对话的记忆本来就整块注入它的上下文，不需要这个工具。
            if (assistant) {
                JSONObject rml = new JSONObject();
                rml.put("name", "read_memory_library");
                rml.put("description", "Read-only search over the **user-side memory library**: the long-term memory about the user"
                        + " (his facts, preferences, conclusions, phone numbers or details he asked to be saved) plus the main conversation's own notes."
                        + " Use it when you need something the user's memory holds. **Read-only** - you cannot add, edit or delete these entries;"
                        + " your own three books go through manage_memory and your private notes through self_note.");
                JSONObject rmlProps = new JSONObject();
                rmlProps.put("query", new JSONObject().put("type", "string")
                        .put("description", "Optional keywords; omit to list what is in the library"));
                rmlProps.put("limit", new JSONObject().put("type", "integer")
                        .put("description", "Max entries to return, default 30, max 100"));
                rml.put("parameters", new JSONObject().put("type", "object").put("properties", rmlProps)
                        .put("required", new JSONArray()));
                tools.put(new JSONObject().put("type", "function").put("function", rml));
            }

            // 感知树（用户 2026-10-13 需求）：手机档案树。两侧都用全套（增删改查+归档恢复）。
    }

    private static void addPerceptionTool(JSONArray tools) throws Exception {
            tools.put(new JSONObject().put("type", "function").put("function",
                    PerceptionStore.buildToolSchema()));
    }

    private static void addPhoneExtraTools(JSONArray tools, boolean assistant) throws Exception {
            JSONObject phf = new JSONObject();
            phf.put("name", "read_phone_history");
            phf.put("description", "Look up the user's phone usage history (read on-device). The last 7 days are kept at 5-minute granularity (those 7 days"
                    + "are already in your context every turn, so this is mainly for looking further back); anything older is stored as per-day, per-app totals (archived for 1 year)."
                    + "Use it to answer questions like \"what was I doing this morning\", \"how late did I work yesterday afternoon\", \"how long did I use a certain app this week\","
                    + "\"who called me recently\", \"where have I been lately\"."
                    + "Default mode=apps returns per-app totals (cheapest); mode=timeline returns a timeline (automatically coarser for longer ranges);"
                    + "mode=calls returns call history. "
                    + (assistant ? "When you spot a pattern worth remembering long-term, save it with manage_memory."
                                 : "When you spot a pattern worth remembering long-term, say the conclusion in your reply."));
            JSONObject phProps = new JSONObject();
            phProps.put("hours", new JSONObject().put("type", "number")
                    .put("description", "How many hours to look back; default 24, max 8760 (1 year)"));
            phProps.put("app", new JSONObject().put("type", "string")
                    .put("description", "Optional: only one app (fuzzy match by name, e.g. \"微信\" (WeChat))"));
            phProps.put("mode", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("apps").put("timeline").put("calls").put("notifications"))
                    .put("description", "apps=per-app totals (default); timeline=timeline; calls=call history;"
                            + "notifications=notification history"));
            phf.put("parameters", new JSONObject().put("type", "object").put("properties", phProps));
            tools.put(new JSONObject().put("type", "function").put("function", phf));

            JSONObject nav = new JSONObject();
            nav.put("name", "open_maps_app");
            nav.put("description", "Hand navigation over to a **map app installed on the phone** (e.g. 高德 (Amap) / 百度地图 (Baidu Maps)):"
                    + "the destination is prefilled, and the user confirms and starts navigation inside that app."
                    + "Division of labor with the built-in map: the built-in map (map_navigate etc.) never leaves this app and the AI can operate it end-to-end,"
                    + "but it only handles driving/walking/cycling; **bus/subway routes can only be planned by the system map apps** —"
                    + "use this tool for those, or whenever the user explicitly wants to use their own map app."
                    + "target accepts a place name (e.g. \"人民广场\" (People's Square)) or coordinates like \"31.2304,121.4737\".");
            JSONObject navp = new JSONObject();
            navp.put("target", new JSONObject().put("type", "string").put("description", "A place name or \"latitude,longitude\""));
            navp.put("mode", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("drive").put("walk").put("transit"))
                    .put("description", "drive=driving (default) / walk=walking / transit=bus & subway"));
            nav.put("parameters", new JSONObject().put("type", "object").put("properties", navp)
                    .put("required", new JSONArray().put("target")));
            tools.put(new JSONObject().put("type", "function").put("function", nav));

            JSONObject smsT = new JSONObject();
            smsT.put("name", "send_sms");
            smsT.put("description", "Send an SMS to a phone number. **This really sends it** (it lands on the recipient's phone),"
                    + "so only use it when the user explicitly asks you to, and write exactly the content the user dictated."
                    + "Without SMS permission it falls back to opening the messaging screen with the content prefilled, for the user to press send.");
            JSONObject smsp = new JSONObject();
            smsp.put("to", new JSONObject().put("type", "string").put("description", "Recipient number (a contact name also works)"));
            smsp.put("text", new JSONObject().put("type", "string").put("description", "SMS body"));
            smsT.put("parameters", new JSONObject().put("type", "object").put("properties", smsp)
                    .put("required", new JSONArray().put("to").put("text")));
            tools.put(new JSONObject().put("type", "function").put("function", smsT));
    }

    private static void addBrowserNavTools(JSONArray tools) throws Exception {
            JSONObject bOpen = new JSONObject();
            bOpen.put("name", "browser_open");
            bOpen.put("description", "Open a URL in the app's **built-in browser**. The UI automatically switches to the browser page,"
                    + "so the user sees the web content directly. Use it when the user asks to open a website or check out an address."
                    + "The URL may omit https:// (it is added automatically).");
            JSONObject boP = new JSONObject();
            boP.put("url", new JSONObject().put("type", "string").put("description", "The URL to open, e.g. example.com or https://…"));
            bOpen.put("parameters", new JSONObject().put("type", "object").put("properties", boP)
                    .put("required", new JSONArray().put("url")));
            tools.put(new JSONObject().put("type", "function").put("function", bOpen));

            JSONObject bSearch = new JSONObject();
            bSearch.put("name", "browser_search");
            bSearch.put("description", "Search a keyword in the built-in browser (opens a Bing results page; the UI switches to the browser)."
                    + "Use it when the user asks \"帮我搜一下 xxx\" or to look something up in the browser — the difference from web_search:"
                    + "web_search pulls results into your context so you can answer, while browser_search **opens the results for the human to see**."
                    + "The two can be combined: browser_search first so the user sees it, then web_search/fetch_url when you need details.");
            JSONObject bsP = new JSONObject();
            bsP.put("query", new JSONObject().put("type", "string").put("description", "Search keywords"));
            bSearch.put("parameters", new JSONObject().put("type", "object").put("properties", bsP)
                    .put("required", new JSONArray().put("query")));
            tools.put(new JSONObject().put("type", "function").put("function", bSearch));
    }

    private static void addBrowserPageTools(JSONArray tools) throws Exception {
            JSONObject bRead = new JSONObject();
            bRead.put("name", "browser_read");
            bRead.put("description", "Read the body text of the **current page in the built-in browser** (the one the user is looking at)."
                    + "Use it when the user asks what this page says or to summarize the current web page."
                    + "Read-only on visible text; performs no actions.");
            JSONObject brP = new JSONObject();
            brP.put("max_chars", new JSONObject().put("type", "integer")
                    .put("description", "Maximum characters to read; default 6000, max 30000"));
            bRead.put("parameters", new JSONObject().put("type", "object").put("properties", brP));
            tools.put(new JSONObject().put("type", "function").put("function", bRead));

            JSONObject bClick = new JSONObject();
            bClick.put("name", "browser_click");
            bClick.put("description", "**Click something on the current page** of the built-in browser (a link, a button, a search-result title — anything)."
                    + "Just give the **visible text** of what to click (write what you see on the page; no coordinates, no selectors needed);"
                    + "it finds the best-matching element, clicks it, and the page navigates."
                    + "Good for: the user says \"open the third one\", \"tap that login\", \"go into this product\";"
                    + "on a search-results page, clicking a result directly matches how the user thinks better than browser_open-ing a new address."
                    + "After clicking, use browser_read to see the new page."
                    + "If you don't know what's clickable on the page, list it first with browser_links."
                    + "**The system leaves a few seconds between clicks** (operating like a real human so sites don't flag it as a bot)."
                    + "That is normal, not a hang: don't retry, don't rephrase — just continue with your plan.");
            JSONObject bcP = new JSONObject();
            bcP.put("text", new JSONObject().put("type", "string")
                    .put("description", "Visible text of the element to click, e.g. \"登录\" (Login), \"下一页\" (Next page), or the first news headline"));
            bClick.put("parameters", new JSONObject().put("type", "object").put("properties", bcP)
                    .put("required", new JSONArray().put("text")));
            tools.put(new JSONObject().put("type", "function").put("function", bClick));

            JSONObject bLinks = new JSONObject();
            bLinks.put("name", "browser_links");
            bLinks.put("description", "List **everything clickable on the current page** of the built-in browser (visible link/button text,"
                    + "with target URLs). Use it to take a look when you don't know what's on the page, then click with browser_click."
                    + "Also use it to figure out what entry points a page offers.");
            JSONObject blP = new JSONObject();
            blP.put("limit", new JSONObject().put("type", "integer")
                    .put("description", "Maximum entries to list; default 40, max 120"));
            bLinks.put("parameters", new JSONObject().put("type", "object").put("properties", blP));
            tools.put(new JSONObject().put("type", "function").put("function", bLinks));

            JSONObject bType = new JSONObject();
            bType.put("name", "browser_type");
            bType.put("description", "Type into the **current web page's own input field** in the built-in browser (optionally submitting right after)."
                    + "Use it for on-site search and filling forms: e.g. searching via the site's own search box on 淘宝 (Taobao) / 知乎 (Zhihu) / B站 (Bilibili) pages"
                    + "(browser_search searches Bing; for on-site search use this)."
                    + "**Never fills password fields**: if the only input on the page is a password box it refuses and leaves it to the user."
                    + "When the page has multiple inputs and it's unclear which to fill, spell it out in into (e.g. \"搜索\" (Search), \"手机号\" (Phone number)).");
            JSONObject btP = new JSONObject();
            btP.put("text", new JSONObject().put("type", "string").put("description", "The text to type"));
            btP.put("into", new JSONObject().put("type", "string")
                    .put("description", "Optional: which input to fill (write the label or placeholder next to it, e.g. \"搜索\" (Search), \"用户名\" (Username))"));
            btP.put("submit", new JSONObject().put("type", "boolean")
                    .put("description", "true=press Enter to submit right after typing (default true)"));
            bType.put("parameters", new JSONObject().put("type", "object").put("properties", btP)
                    .put("required", new JSONArray().put("text")));
            tools.put(new JSONObject().put("type", "function").put("function", bType));

            JSONObject bBack = new JSONObject();
            bBack.put("name", "browser_back");
            bBack.put("description", "Go **back one page** in the built-in browser (web-history back — not closing the browser)."
                    + "Use it when the user asks to go back / return to the previous page. At the first page it explicitly tells you there is no earlier history."
                    + "Closing the browser is a different tool: browser_close.");
            bBack.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            tools.put(new JSONObject().put("type", "function").put("function", bBack));

            JSONObject bClose = new JSONObject();
            bClose.put("name", "browser_close");
            bClose.put("description", "Close the built-in browser and return to the chat page. Use it when the user asks to close the browser or leave the web page.");
            bClose.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            tools.put(new JSONObject().put("type", "function").put("function", bClose));
    }

    private static void addPhoneStatusTools(JSONArray tools) throws Exception {
            JSONObject pst = new JSONObject();
            pst.put("name", "phone_status");
            pst.put("description", "Check the **actual current state** of phone sensing: which data sources have permission, which are readable,"
                    + "how much is stored, how many tokens each turn costs, and which operations are currently available (screenshot / media control / contacts / calls)."
                    + "Use it to verify when you notice some sensing data is missing, or want to confirm whether you can do something —"
                    + "don't guess, and don't ask the user about these internals (when a permission is missing, guide the user to enable it using the path it reports).");
            pst.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            tools.put(new JSONObject().put("type", "function").put("function", pst));

            JSONObject mctl = new JSONObject();
            mctl.put("name", "media_control");
            mctl.put("description", "Control music/video playback on the phone (play, pause, previous, next, stop, fast-forward, rewind)."
                    + "Use it when the user asks to pause, skip to the next track, keep playing, etc. Requires Notification Access (设置 → 手机感知).");
            JSONObject mp = new JSONObject();
            mp.put("action", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("play").put("pause").put("toggle")
                            .put("next").put("prev").put("stop").put("forward").put("rewind"))
                    .put("description", "play / pause / toggle=play-or-pause / next=next track / prev=previous track / stop / forward=fast-forward / rewind"));
            mctl.put("parameters", new JSONObject().put("type", "object").put("properties", mp)
                    .put("required", new JSONArray().put("action")));
            tools.put(new JSONObject().put("type", "function").put("function", mctl));

            JSONObject ct = new JSONObject();
            ct.put("name", "contacts");
            ct.put("description", "Manage phone contacts and place calls when needed. action=search looks up by name or number (returns names and numbers);"
                    + "action=call places a call (who takes a name or number; a name is resolved via contacts first, then dialed straight through the system phone stack);"
                    + "action=add creates a contact (name + number); action=update changes the name/number (located by name;"
                    + "give at least one of new_name / new_number); action=delete removes a contact (name)."
                    + "The address book never enters your context automatically — it is read only when you call this tool.");
            JSONObject cp = new JSONObject();
            cp.put("action", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("search").put("call").put("add").put("update").put("delete")));
            cp.put("query", new JSONObject().put("type", "string").put("description", "For search: part of a name or number"));
            cp.put("name", new JSONObject().put("type", "string").put("description", "For add/update/delete: contact name"));
            cp.put("number", new JSONObject().put("type", "string").put("description", "For add: phone number"));
            cp.put("new_name", new JSONObject().put("type", "string").put("description", "For update: the new name"));
            cp.put("new_number", new JSONObject().put("type", "string").put("description", "For update: the new number"));
            cp.put("who", new JSONObject().put("type", "string").put("description", "For call: who to call (name or number)"));
            ct.put("parameters", new JSONObject().put("type", "object").put("properties", cp)
                    .put("required", new JSONArray().put("action")));
            tools.put(new JSONObject().put("type", "function").put("function", ct));

            JSONObject shot = new JSONObject();
            shot.put("name", "take_screenshot");
            shot.put("description", "Capture the phone screen. **The captured image is shown directly to you** (you can see the text,"
                    + "pictures and buttons on screen), and it is also saved as a PNG file."
                    + "Use it: ① when the user asks for a screenshot (\"帮我截图\", \"截个屏\", \"截图给我\");"
                    + "② when you want to know what's currently on the phone screen, or need to see the pictures on it — "
                    + "far more direct than the text records from read_phone_history."
                    + "**The keep parameter decides where it is stored**:"
                    + "① the user explicitly asked for a screenshot → pass keep=true — it goes into the **system photo gallery**"
                    + "(visible in Photos/Gallery, just like pressing the screenshot key himself, never auto-deleted);"
                    + "② you took the screenshot yourself to see the screen → **don't pass keep** — it goes only to the app's temp directory,"
                    + "at most 20 are kept (oldest auto-deleted), and it does **not** enter the gallery, so the user won't see it in Photos."
                    + "⚠️ Note: if you only want the **text** on screen, read_screen is cheaper, but it **cannot see image content**"
                    + "(pictures on screen, product photos, what the UI looks like — you must screenshot with this tool to see them),"
                    + "so requests like \"see what pictures are on the screen\" require take_screenshot."
                    + "Requires accessibility service authorization (设置 → 手机感知 → 无障碍设置).");
            JSONObject shotP = new JSONObject();
            shotP.put("keep", new JSONObject().put("type", "boolean")
                    .put("description", "true=save into the system photo gallery (use when the user explicitly asked for a screenshot worth keeping);"
                            + "omitted/false=store only in the app temp directory (for your own screen inspection; up to 20 kept with auto-cleanup, never enters the gallery)"));
            shot.put("parameters", new JSONObject().put("type", "object").put("properties", shotP));
            tools.put(new JSONObject().put("type", "function").put("function", shot));
    }

    private static void addGroupReadTools(JSONArray tools, boolean assistant) throws Exception {
            JSONObject lgr = new JSONObject();
            lgr.put("name", "list_group_rooms");
            lgr.put("description", "List all group-chat rooms on the phone: name, message count, last activity time, number of participating roles."
                    + "Use it to find out which group chats are available. To learn what a group discussed, get the room here first, then read its content with read_group_chat.");
            lgr.put("parameters", new JSONObject().put("type", "object")
                    .put("properties", new JSONObject()));
            tools.put(new JSONObject().put("type", "function").put("function", lgr));

            JSONObject rgc = new JSONObject();
            rgc.put("name", "read_group_chat");
            rgc.put("description", "Read a group chat's discussion (the roles' original messages)."
                    + "Reads only the **message bodies** (no thinking or tool logs); can filter by keyword and cap the count."
                    + "What you read stays in your conversation context, so this turn and later follow-ups can reference it without re-reading."
                    + (assistant ? "If the content is important and will be needed later (conclusions, key points of a plan, etc.), also save it to long-term memory with manage_memory."
                                 : "If the content is important and will be needed later, say the key points in your reply - the consolidation model will store them."));
            JSONObject rgProps = new JSONObject();
            rgProps.put("room", new JSONObject().put("type", "string")
                    .put("description", "Group-chat name or room id (use list_group_rooms first to see available groups)"));
            rgProps.put("query", new JSONObject().put("type", "string")
                    .put("description", "Optional: keep only messages containing this word/phrase. Leave empty to read recent messages"));
            rgProps.put("limit", new JSONObject().put("type", "integer")
                    .put("description", "Max number of messages to read; default 40, max 200. When the content runs long, start with a small value"));
            rgc.put("parameters", new JSONObject().put("type", "object").put("properties", rgProps)
                    .put("required", new JSONArray().put("room")));
            tools.put(new JSONObject().put("type", "function").put("function", rgc));
    }

    private static void addDocImageTools(JSONArray tools) throws Exception {
            JSONObject sd = new JSONObject();
            sd.put("name", "save_document");
            sd.put("description", "Save polished content into the Document Library (文档库) for long-term keeping (the user can view it under 设置→📚 文档库,"
                    + "export it as TXT, send it to 微信 (WeChat), or delete it)."
                    + "Use it when the user asks you to summarize/organize something and save it, save it to the document library, or turn it into a document."
                    + "Key point: content must be the **complete finished piece** (the full organized text), not a summary or an index —"
                    + "the user wants something he can open and read directly later."
                    + "Don't save in the middle of discussing the same topic; wait until the user confirms the content is good."
                    + "To edit an existing document: list to get the id → read the full text → update (content = the complete revised text)."
                    + "To keep the old version and start a fresh one, use action=create.");
            JSONObject sdProps = new JSONObject();
            sdProps.put("action", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("create").put("update").put("list").put("read"))
                    .put("description", "create=make a new one (default); update=edit the existing one;"
                            + "list=see what's in the library (titles and word counts only);"
                            + "read=read one document's full body (always read first before updating, to get the original text)"));
            sdProps.put("doc_id", new JSONObject().put("type", "integer")
                    .put("description", "Which document for update / read (get the id via list or title)"));
            sdProps.put("title", new JSONObject().put("type", "string")
                    .put("description", "Document title (short and recognizable at a glance, e.g. \"减脂饮食计划\" (fat-loss meal plan))."
                            + "For update, passing title can locate the doc by name alone (duplicate names error out and tell you to use doc_id instead), and can also rename it"));
            sdProps.put("content", new JSONObject().put("type", "string")
                    .put("description", "The full body text (the finished, organized piece; multiple paragraphs allowed; never write references like \"see above\")."
                            + "For update, put the **complete revised text** here, not just the changed parts"));
            sd.put("parameters", new JSONObject().put("type", "object").put("properties", sdProps)
                    .put("required", new JSONArray()));
            tools.put(new JSONObject().put("type", "function").put("function", sd));

            JSONObject ig = new JSONObject();
            ig.put("name", "generate_image");
            ig.put("description", "Generate an image from text (text-to-image). Use it when the user asks you to draw something,"
                    + "generate an image, make a picture, or wants a wallpaper (\"画一张\", \"生成图片\", \"来张壁纸\").\n"
                    + "【All parameters are optional — infer them from the user's words yourself; don't quiz the user】\n"
                    + "· size: square (default; avatars/icons) → " + ImageGen.SIZE_SQUARE + ";"
                    + "landscape (wallpapers/scenery/covers) → " + ImageGen.SIZE_LANDSCAPE + ";"
                    + "portrait (phone wallpapers/posters) → " + ImageGen.SIZE_PORTRAIT + ".\n"
                    + "· model: default to " + ImageGen.MODEL_PRO + " (better quality, ~9 s, **first choice**);"
                    + "switch to " + ImageGen.MODEL_FAST + " (~8 s) only when the user explicitly asks for speed (\"快一点\").\n"
                    + "· count: set the number of images (1~6, default 1) when the user asks for several (\"来 4 张\", \"多生成几张\"); they are generated concurrently.\n"
                    + "· prompt: write a **specific, visual** prompt (subject + style + lighting + composition);"
                    + "English is preferred (the model handles it more reliably) — keep Chinese only for elements the user specified in Chinese.\n"
                    + "When done, the image appears right in the chat and is automatically saved to the Gallery (the 🖼️ 画廊 tile on page 2 of the ＋ panel in the main chat shows the full history).\n"
                    + "If the user merely mentions some visual in passing without asking you to generate it, do not call this tool.");
            JSONObject igProps = new JSONObject();
            igProps.put("prompt", new JSONObject().put("type", "string")
                    .put("description", "Description of the image (specific and visual; English preferred)"));
            igProps.put("size", new JSONObject().put("type", "string")
                    .put("description", "Size: " + ImageGen.SIZE_SQUARE + " (square) / "
                            + ImageGen.SIZE_LANDSCAPE + " (landscape) / " + ImageGen.SIZE_PORTRAIT + " (portrait). Omit = square"));
            igProps.put("model", new JSONObject().put("type", "string")
                    .put("description", "Model: " + ImageGen.MODEL_PRO + " (better quality, default) / "
                            + ImageGen.MODEL_FAST + " (faster). Omit = default"));
            igProps.put("count", new JSONObject().put("type", "integer")
                    .put("description", "How many images to generate (1~6, default 1). Set above 1 only when the user asks for several"));
            ig.put("parameters", new JSONObject().put("type", "object").put("properties", igProps)
                    .put("required", new JSONArray().put("prompt")));
            tools.put(new JSONObject().put("type", "function").put("function", ig));

            JSONObject lm = new JSONObject();
            lm.put("name", "list_image_models");
            lm.put("description", "List the available image-generation models and the sizes they support."
                    + "Call this first when unsure which model to use, or when the user asks what sizes/aspect ratios you can draw — don't guess.");
            lm.put("parameters", new JSONObject().put("type", "object")
                    .put("properties", new JSONObject()).put("required", new JSONArray()));
            tools.put(new JSONObject().put("type", "function").put("function", lm));
    }

    private static void addDiaryWebTools(JSONArray tools, boolean assistant) throws Exception {
            if (!assistant) {
                // 日记（2026-10-17 用户需求）：用户把自己经历的事讲给主对话，主对话整理成文，
                // 存进文档库的「日记」页签。只给主对话：用户说的是"发送给主对话"；
                // 主助手有自己的感知树 + 记忆两件套，再挂一份只会让它更爱自作主张。
                JSONObject dy = new JSONObject();
                dy.put("name", "diary");
                dy.put("description", "The user's own diary - his lived experiences, written up by you and kept in"
                        + " the document library (文档库) > 日记 tab."
                        + " action=save: he told you something that happened to him and wants it kept"
                        + " (\"帮我记一下\" / \"存到日记里\" / \"整理一下我今天的事\")."
                        + " Write it up first, then save: a short specific title (include the date when the story is dated,"
                        + " e.g. \"10月17日 杭州出差\"), and a clear account in his own voice -"
                        + " keep every fact he gave you, invent nothing, add no lesson he did not say."
                        + " Saving under a title that already exists APPENDS to that entry (that is how you continue"
                        + " the same day's entry); a new title creates a new entry."
                        + " action=list shows what is in the diary (titles + dates); action=read returns one entry's full text.");
                JSONObject dyProps = new JSONObject();
                dyProps.put("action", new JSONObject().put("type", "string")
                        .put("description", "save = organize and store / list = titles+dates / read = full text of one entry"));
                dyProps.put("title", new JSONObject().put("type", "string")
                        .put("description", "Entry title. save: short and specific (the same title appends). read: the exact title."));
                dyProps.put("content", new JSONObject().put("type", "string")
                        .put("description", "save only: the organized diary text you wrote"));
                dy.put("parameters", new JSONObject().put("type", "object").put("properties", dyProps)
                        .put("required", new JSONArray().put("action")));
                tools.put(new JSONObject().put("type", "function").put("function", dy));

                // 我做的网页（2026-10-17 用户需求）：用户把自己网页的地址交给你，你存下来，
                // 它就会出现在主对话「＋」弹窗的「我做的网页」那一页，点一下直接在 App 里打开。
                // 只给主对话：这些是"用户自己的入口"，不是助手要去操作的东西。
                JSONObject wl = new JSONObject();
                wl.put("name", "web_link");
                wl.put("description", "Save / list / remove the user's OWN web pages, so he can open them in one tap"
                        + " from the main chat (＋ panel > 我做的网页) instead of typing the address each time."
                        + " action=save: he gave you a URL and wants it kept (\"把这个网页存一下\" / \"加到我的网页里\" /"
                        + " \"这是我的记账页，帮我加进去\"). Give it a short readable title - if he did not name it,"
                        + " use what the page is about (open it with browser_open first if you need to look)."
                        + " Saving the same URL twice updates the existing entry instead of duplicating it."
                        + " action=list shows what is saved; action=remove deletes one by title."
                        + " Note these pages are NOT knowledge-base material - do not put them there.");
                JSONObject wlProps = new JSONObject();
                wlProps.put("action", new JSONObject().put("type", "string")
                        .put("description", "save = store a page / list = show saved pages / remove = delete one"));
                wlProps.put("title", new JSONObject().put("type", "string")
                        .put("description", "Short readable name, e.g. 我的记账页 (save & remove use it)"));
                wlProps.put("url", new JSONObject().put("type", "string")
                        .put("description", "The address, e.g. example.com or https://... (save only)"));
                wl.put("parameters", new JSONObject().put("type", "object").put("properties", wlProps)
                        .put("required", new JSONArray().put("action")));
                tools.put(new JSONObject().put("type", "function").put("function", wl));
            }
    }


}
