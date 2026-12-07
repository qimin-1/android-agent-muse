package com.linyuan.app.tools;

import com.linyuan.app.ai.ImageGen;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.PerceptionStore;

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

        TaskToolCatalog.addTaskTools(tools);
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
        if (assistant) TaskToolCatalog.addScheduleSelfTool(tools);
        WebToolCatalog.addWebTools(tools, settings);

        try {
            DeviceToolCatalog.addTo(tools);
            addAccessibilityTools(tools);
            DshToolCatalog.addDshTool(tools, assistant);
            addAppControlTools(tools);
            addFileManagerTool(tools);
        } catch (Exception ignored) {}
        return tools;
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

            addTapScriptTool(tools);
    }

    /** tap_script：用户录制的坐标点（录制/描述/列表/运行/删除）。 */
    private static void addTapScriptTool(JSONArray tools) throws Exception {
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
        MapToolCatalog.addTo(tools);
    }

    private static JSONArray buildMemoryTools(boolean assistant) {
        JSONArray tools = new JSONArray();
        try {
            MemoryToolCatalog.addMemoryCoreTools(tools, assistant);
            MemoryToolCatalog.addMemoryLibraryTools(tools, assistant);
            addPerceptionTool(tools);
            DeviceToolCatalog.addPhoneExtra(tools, assistant);
            BrowserToolCatalog.addBrowserNavTools(tools);
            BrowserToolCatalog.addBrowserPageTools(tools);
            addPhoneStatusTools(tools);
            addGroupReadTools(tools, assistant);
            addDocImageTools(tools);
            addDiaryWebTools(tools, assistant);
        } catch (Exception ignored) {}
        return tools;
    }

    private static void addPerceptionTool(JSONArray tools) throws Exception {
            tools.put(new JSONObject().put("type", "function").put("function",
                    PerceptionStore.buildToolSchema()));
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

            addContactsScreenshotTools(tools);
    }

    /** contacts 与 take_screenshot 两个工具的 schema。 */
    private static void addContactsScreenshotTools(JSONArray tools) throws Exception {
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

            addGenerateImageTools(tools);
    }

    /** generate_image 与 list_image_models 的 schema。 */
    private static void addGenerateImageTools(JSONArray tools) throws Exception {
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
