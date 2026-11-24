package com.linyuan.app.tools;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 设备/电话能力（设备状态、免打扰、通话短信、历史、地图跳转）的工具 schema（L-010 从 ToolRegistry 外提）。
 *
 * <p>只描述有哪些工具与参数，不执行；注册顺序与拆分前完全一致，由 ToolRegistryTest 的
 * schema 快照守住。
 */
final class DeviceToolCatalog {

    private DeviceToolCatalog() { }

    static void addTo(JSONArray tools) throws Exception {
        addDeviceBasicsTools(tools);
        addDeviceQuietTools(tools);
        addPhoneQueryTools(tools);
    }

    static void addPhoneExtra(JSONArray tools, boolean assistant) throws Exception {
        addPhoneExtraTools(tools, assistant);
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
}
