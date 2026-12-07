package com.linyuan.app;

import com.linyuan.app.auto.AutoReplyLog;
import com.linyuan.app.auto.AutoReplyPrompts;
import com.linyuan.app.auto.AutoReplyText;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.perception.MemoryDim;
import com.linyuan.app.groupchat.AutoReply;
import com.linyuan.app.groupchat.AutoReplyNotice;
import com.linyuan.app.groupchat.AutoReplyRule;
import com.linyuan.app.voice.ImeTypingChannel;
import com.linyuan.app.voice.WorkSound;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.EmbeddingClient;
import com.linyuan.app.data.AppDatabase;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

public class AutoReplyService extends Service {

    private static final String TAG = "VC_AUTOREPLY";
    private static final int NOTIFY_ID = 9311;

    private volatile boolean running = false;

    public static void start(Context ctx) {
        Intent i = new Intent(ctx, AutoReplyService.class);
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
        else ctx.startService(i);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        startForeground(NOTIFY_ID, AutoReplyRuntime.notification(this, AutoReplyText.watching()));

        if (running) return START_NOT_STICKY;
        running = true;

        try { WorkSound.warmUp(getApplicationContext()); } catch (Throwable ignored) { }

        try { WorkSound.resetTurn(); } catch (Throwable ignored) { }

        try { WorkSound.play(this, WorkSound.EV_THINK, false); } catch (Throwable ignored) { }

        AutoReplyRuntime.acquireWakeLock(this);
        new Thread(() -> {

            String outcome = AutoReplyText.unfinished();
            try {
                outcome = runAutoReply();
            } catch (Throwable t) {
                android.util.Log.w(TAG, AutoReplyLog.exception(t));
                outcome = AutoReplyText.errorOutcome(t.getMessage());
            } finally {

                AutoReply.release(outcome);

                try { AutoReply.rememberEvent(this, AutoReplyText.completedPrefix(outcome)); }
                catch (Throwable ignored) { }

                try { WorkSound.play(this, WorkSound.EV_DONE, true); } catch (Throwable ignored) { }
                running = false;
                try { stopForeground(true); } catch (Throwable ignored) { }
                AutoReplyRuntime.releaseWakeLock();
                stopSelf();
            }
        }, "auto-reply").start();

        return START_NOT_STICKY;
    }

    private String runAutoReply() throws Exception {
        return AutoReplyRunner.run(this);
    }

    private static String buildAutoReplyPrompt(Context ctx, AppDatabase db, AppSettings settings) {
        StringBuilder sb = new StringBuilder();
        appendAutoReplyRole(sb);
        appendAutoReplyWorkSteps(sb);
        appendAutoReplyTypingGuide(sb);
        appendAutoReplyFrugality(sb);
        appendAutoReplyIronRules(sb);
        injectLongTermMemory(sb, db, settings);
        sb.append(AutoReplyPrompts.currentTimeNote());
        return sb.toString();
    }

    /** 第一段：时间线 + 你现在是谁 + 为什么被唤醒 + 你的活是什么。 */
    private static void appendAutoReplyRole(StringBuilder sb) {
        sb.append(AiClient.timeLineForPrompt());

        sb.append(AutoReplyPrompts.roleBlock());
    }

    /** 第二段：六步工作流程（开微信→截图→看上下文→先查记忆→判断要不要回→收尾复原）。 */
    private static void appendAutoReplyWorkSteps(StringBuilder sb) {
        sb.append(AutoReplyPrompts.workStepsBlock());
    }

    /** 第三段：怎么打字怎么发（点输入框 → IME 兜底 → 点「发送」→ 截图确认）。 */
    private static void appendAutoReplyTypingGuide(StringBuilder sb) {
        sb.append(AutoReplyPrompts.typingGuideBlock());
    }

    /** 第四段：别打转（同一动作不超 3 次、看过就动手、一次唤醒 ≤10 步）。 */
    private static void appendAutoReplyFrugality(StringBuilder sb) {
        sb.append(AutoReplyPrompts.frugalityBlock());
    }

    /** 第五段：铁律（只回消息、不替用户答应、宁可不回、说人话、别停在计划句）。 */
    private static void appendAutoReplyIronRules(StringBuilder sb) {
        sb.append(AutoReplyPrompts.ironRulesBlock());
    }

    private static void injectLongTermMemory(StringBuilder sb, AppDatabase db, AppSettings settings) {
        injectLongTermMemoryImpl(sb, db, settings);
    }

    static void injectLongTermMemoryForTest(StringBuilder sb, AppDatabase db, AppSettings settings) {
        injectLongTermMemoryImpl(sb, db, settings);
    }

    private static void injectLongTermMemoryImpl(StringBuilder sb, AppDatabase db, AppSettings settings) {
        if (!settings.memoryEnabled) return;
        try {
            appendMemoryStores(sb, db, settings);
            appendEntityMemory(sb, db, settings);
            appendKnowledgeExcerpts(sb, db);
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.injectMemoryFailed(t));
        }
    }

    /** 两个记忆库：用户长期记忆（默认 350000 预算）与自己的笔记（默认 100000 预算）。 */
    private static void appendMemoryStores(StringBuilder sb, AppDatabase db, AppSettings settings) {
        int ltBudget = settings.memoryStoreBudgetTokens > 0 ? settings.memoryStoreBudgetTokens : 350000;
        String dims = java.util.Arrays.toString(MemoryDim.USER_DIMS).replace("[", "").replace("]", "");
        appendStore(sb, db, "memory", AutoReplyPrompts.longTermTitle(dims),
                AutoReplyPrompts.longTermHint(), ltBudget);

        appendStore(sb, db, "self", AutoReplyPrompts.selfTitle(),
                AutoReplyPrompts.selfHint(),
                settings.selfStoreBudgetTokens > 0 ? settings.selfStoreBudgetTokens : 100000);
    }

    /** 实体记忆：最多 80 条、按字数折半记预算、12000 封顶；失败只记日志不影响回包。 */
    private static void appendEntityMemory(StringBuilder sb, AppDatabase db, AppSettings settings) {
        if (settings.entityEnabled) {
            try {
                List<AppDatabase.EntityItem> entities = db.listEntities(80);
                if (entities != null && !entities.isEmpty()) {
                    sb.append(AutoReplyPrompts.entityTitle());
                    int used = 0;
                    for (AppDatabase.EntityItem e : entities) {
                        String attrs = (e.attributes != null && !e.attributes.isEmpty()
                                && !"null".equals(e.attributes)) ? " — " + e.attributes : "";
                        String line = "- [" + e.type + "] " + e.name + attrs + "\n";
                        int t = line.length() / 2;
                        if (used + t > 12000 && used > 0) break;
                        sb.append(line);
                        used += t;
                    }
                    sb.append("\n");
                }
            } catch (Throwable t) {
                android.util.Log.w(TAG, AutoReplyLog.injectEntityFailed(t));
            }
        }
    }

    /** 知识库摘录：取 6 段、每段截 300 字；失败只记日志。 */
    private static void appendKnowledgeExcerpts(StringBuilder sb, AppDatabase db) {
        try {
            int total = db.countKnowledge();
            if (total > 0) {

                List<AppDatabase.KnowledgeItem> docs = db.listKnowledgeChunks(6);
                if (docs != null && !docs.isEmpty()) {
                    sb.append(AutoReplyPrompts.knowledgeTitle());
                    for (AppDatabase.KnowledgeItem k : docs) {
                        String txt = k.chunk == null ? "" : k.chunk.trim();
                        if (txt.isEmpty()) continue;
                        if (txt.length() > 300) txt = txt.substring(0, 300) + "…";
                        sb.append("- ").append(k.title == null ? "" : k.title).append(": ").append(txt).append("\n");
                    }
                    sb.append("\n");
                }
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.injectKnowledgeFailed(t));
        }
    }

    private static void appendStore(StringBuilder sb, AppDatabase db, String store,
                                    String title, String hint, int budget) {
        try {
            List<AppDatabase.MemoryItem> items = db.listMemoriesByStore(store);
            if (items == null || items.isEmpty()) return;

            items.sort((a, b) -> {
                if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
                return Double.compare(b.importance, a.importance);
            });
            StringBuilder body = new StringBuilder();
            int used = 0, included = 0;
            for (AppDatabase.MemoryItem it : items) {
                if (it.content == null || it.content.trim().isEmpty()) continue;
                String line = "- " + it.content.trim() + "\n";
                int t = line.length() / 2;

                if (used + t > budget && included > 0) break;
                body.append(line);
                used += t;
                included++;
            }
            if (included > 0) {
                sb.append(title).append("\n").append(hint).append("\n").append(body).append("\n");
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.injectStoreFailed(store, t));
        }
    }

    static String buildPromptForRunner(Context ctx, AppDatabase db, AppSettings settings) {
        return buildAutoReplyPrompt(ctx, db, settings);
    }

    static JSONArray buildToolsForRunner() {
        return buildAutoReplyTools();
    }

    private static JSONArray buildAutoReplyTools() {
        JSONArray tools = new JSONArray();
        try {
            addAutoReplyDeviceTools(tools);
            addAutoReplyLookupTools(tools);
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.buildToolsFailed(t));
        }
        return tools;
    }

    /** open_app / accessibility：自动回复能动手的两个工具。 */
    private static void addAutoReplyDeviceTools(JSONArray tools) throws Exception {
        JSONObject oa = new JSONObject();
        oa.put("name", "open_app");
        oa.put("description", AutoReplyPrompts.openAppDescription());
        JSONObject op = new JSONObject();
        op.put("app", new JSONObject().put("type", "string")
                .put("description", AutoReplyPrompts.openAppParam()));
        oa.put("parameters", new JSONObject().put("type", "object").put("properties", op)
                .put("required", new JSONArray().put("app")));
        tools.put(new JSONObject().put("type", "function").put("function", oa));

        JSONObject ax = new JSONObject();
        ax.put("name", "accessibility");
        ax.put("description", AutoReplyPrompts.accessibilityDescription());
        JSONObject axp = new JSONObject();
        axp.put("action", new JSONObject().put("type", "string")
                .put("enum", new JSONArray().put("tap").put("swipe").put("click_text")
                        .put("back").put("home").put("read_screen").put("type").put("set_text")
                        .put("copy_clipboard").put("paste")));
        axp.put("x", new JSONObject().put("type", "number").put("description", "tap/swipe start x (screen percentage 0-100)"));
        axp.put("y", new JSONObject().put("type", "number").put("description", "tap/swipe start y (screen percentage 0-100)"));
        axp.put("x2", new JSONObject().put("type", "number").put("description", "swipe end x (percentage)"));
        axp.put("y2", new JSONObject().put("type", "number").put("description", "swipe end y (percentage)"));
        axp.put("text", new JSONObject().put("type", "string").put("description", "Text for click_text to tap"));
        axp.put("input", new JSONObject().put("type", "string").put("description", "Text to type for the type action"));
        axp.put("value", new JSONObject().put("type", "string").put("description", "Text for set_text / content to put on the clipboard before paste"));
        axp.put("duration", new JSONObject().put("type", "integer").put("description", "swipe duration in ms, default 300"));
        axp.put("send", new JSONObject().put("type", "boolean")
                .put("description", AutoReplyPrompts.accessibilitySendParam()));
        ax.put("parameters", new JSONObject().put("type", "object").put("properties", axp)
                .put("required", new JSONArray().put("action")));
        tools.put(new JSONObject().put("type", "function").put("function", ax));
    }

    /** take_screenshot / search_memory：看一眼与查记忆。 */
    private static void addAutoReplyLookupTools(JSONArray tools) throws Exception {
        JSONObject ss = new JSONObject();
        ss.put("name", "take_screenshot");
        ss.put("description", AutoReplyPrompts.screenshotDescription());
        JSONObject sp = new JSONObject();
        sp.put("keep", new JSONObject().put("type", "boolean")
                .put("description", AutoReplyPrompts.screenshotKeepParam()));
        ss.put("parameters", new JSONObject().put("type", "object").put("properties", sp));
        tools.put(new JSONObject().put("type", "function").put("function", ss));

        JSONObject sm = new JSONObject();
        sm.put("name", "search_memory");
        sm.put("description", AutoReplyPrompts.searchMemoryDescription());
        JSONObject smp = new JSONObject();
        smp.put("query", new JSONObject().put("type", "string")
                .put("description", AutoReplyPrompts.searchQueryParam()));
        smp.put("limit", new JSONObject().put("type", "integer")
                .put("description", AutoReplyPrompts.searchLimitParam()));
        sm.put("parameters", new JSONObject().put("type", "object").put("properties", smp)
                .put("required", new JSONArray().put("query")));
        tools.put(new JSONObject().put("type", "function").put("function", sm));
    }

    String handleTool(String name, JSONObject args) throws Exception {

        String r;
        if ("open_app".equals(name)) r = AutoReplyDeviceTools.openApp(this, args);
        else if ("accessibility".equals(name)) r = toolAccessibility(args);
        else if ("take_screenshot".equals(name)) r = AutoReplyDeviceTools.screenshot(this, args);
        else if ("search_memory".equals(name)) r = toolSearchMemory(args);
        else r = err("Tool not available in auto-reply mode: " + name);

        try { WorkSound.play(this, WorkSound.EV_TOOL, false); } catch (Throwable ignored) { }
        android.util.Log.i(TAG, AutoReplyLog.toolCall(name, String.valueOf(args),
                r == null ? "null" : r.substring(0, Math.min(160, r.length()))));
        return r;
    }

    private String toolSearchMemory(JSONObject args) {
        String q = args.optString("query", "").trim();
        if (q.isEmpty()) return err("query must not be empty (use a person name / matter / keywords)");
        int limit = args.optInt("limit", 12);
        return AutoReplyMemorySearch.search(this, q, limit);
    }

    static String searchMemoryForTest(Context ctx, String q, int limit) {
        return AutoReplyMemorySearch.forTest(ctx, q, limit);
    }

    static String searchMemory(Context ctx, String q, int limit) {
        return AutoReplyMemorySearch.search(ctx, q, limit);
    }

    static String storeLabel(String store) {
        return AutoReplyMemorySearch.storeLabel(store);
    }

    private String toolAccessibility(JSONObject args) throws Exception {
        String action = args.optString("action", "");
        if (!AssistantAccessibilityService.isEnabled()) {
            return err("The accessibility service is not enabled; the phone cannot be operated.");
        }
        switch (action) {
            case "tap": return accessibilityTap(args);
            case "swipe": return accessibilitySwipe(args);
            case "click_text": return accessibilityClickText(args);
            case "back": return accessibilityBack();
            case "home": return accessibilityHome();
            case "read_screen": return accessibilityReadScreen();
            case "type": return accessibilityType(args);
            case "set_text": return accessibilitySetText(args);
            case "copy_clipboard": return accessibilityCopyClipboard(args);
            case "paste": return accessibilityPaste();
            default:
                return err("Unsupported action: " + action);
        }
    }

    private String accessibilityTap(JSONObject args) throws Exception {
        float x = (float) args.optDouble("x", 50);
        float y = (float) args.optDouble("y", 50);
        boolean okTap = AssistantAccessibilityService.tap(x, y);
        if (okTap) Thread.sleep(900);
        return okTap ? ok("Tapped " + Math.round(x) + "%," + Math.round(y) + "%") : err("Tap failed");
    }

    private String accessibilitySwipe(JSONObject args) throws Exception {
        float x1 = (float) args.optDouble("x", 50), y1 = (float) args.optDouble("y", 80);
        float x2 = (float) args.optDouble("x2", 50), y2 = (float) args.optDouble("y2", 20);
        int dur = args.optInt("duration", 300);
        boolean okSw = AssistantAccessibilityService.swipe(x1, y1, x2, y2, dur);
        if (okSw) Thread.sleep(700);
        return okSw ? ok("Swiped") : err("Swipe failed");
    }

    private String accessibilityClickText(JSONObject args) throws Exception {
        String text = args.optString("text", "").trim();
        if (text.isEmpty()) return err("click_text needs text");
        boolean okC = AssistantAccessibilityService.clickByText(text);
        if (okC) Thread.sleep(900);
        return okC ? ok("Tapped \"" + text + "\"")
                : err(AutoReplyPrompts.clickTextNotFound(text));
    }

    private String accessibilityBack() throws Exception {
        boolean okB = AssistantAccessibilityService.goBack();
        if (okB) Thread.sleep(900);
        return okB ? ok("Went back") : err("Back failed");
    }

    private String accessibilityHome() throws Exception {
        boolean okH = AssistantAccessibilityService.goHome();
        if (okH) Thread.sleep(800);
        return okH ? ok("Went home") : err("Home failed");
    }

    private String accessibilityReadScreen() {
        String t = AssistantAccessibilityService.getScreenText();
        if (t == null || t.trim().isEmpty()) {
            return ok(AutoReplyPrompts.noScreenText());
        }
        return ok(t.length() > 3000 ? t.substring(0, 3000) + "…" : t);
    }

    private String accessibilityType(JSONObject args) {
        String input = args.optString("input", "");
        if (input.isEmpty()) return err("type needs input");
        int speed = args.optInt("speed", 0);
        boolean wantSend = args.optBoolean("send", false);

        int done = AssistantAccessibilityService.typeGradually(input, speed);
        if (done >= input.length()) {
            return wantSend
                    ? ok("Typed: " + input + " (not sent - tap the send button)")
                    : ok("Typed: " + input);
        }

        AppSettings st = loadSettingsHeadless(this);
        String viaIme = ImeTypingChannel.type(this, st, input, speed, wantSend);
        if (viaIme != null) return viaIme;
        if (done > 0) return err("Only the first " + done + " characters got typed");
        return err("Could not type: tap the input box once so the cursor appears, then try again");
    }

    private String accessibilitySetText(JSONObject args) {
        String value = args.optString("value", "").trim();
        if (value.isEmpty()) return err("set_text needs value");
        if (AssistantAccessibilityService.isEnabled() && AssistantAccessibilityService.setText(value)) {
            return ok("Filled in: \"" + value + "\"");
        }
        AppSettings st2 = loadSettingsHeadless(this);
        String viaIme2 = ImeTypingChannel.type(this, st2, value, 1, false);
        if (viaIme2 != null && viaIme2.contains("\"success\":true")) {
            return ok("Filled in: \"" + value + "\" (via the IME channel)");
        }
        return err("Could not fill in: tap the input box first so the cursor appears");
    }

    private String accessibilityCopyClipboard(JSONObject args) {
        String v = args.optString("value", "").trim();
        if (v.isEmpty()) return err("copy_clipboard needs value");
        AssistantAccessibilityService.copyToClipboard(v);
        return ok("Copied to clipboard");
    }

    private String accessibilityPaste() throws Exception {
        boolean okP = AssistantAccessibilityService.paste();
        if (okP) Thread.sleep(600);
        return okP ? ok("Pasted") : err("Paste failed: no input box found");
    }

    private String toolScreenshot(JSONObject args) {
        return AutoReplyDeviceTools.screenshot(this, args);
    }

    public static AppSettings loadSettingsHeadless(Context ctx) {
        return AutoReplyHeadless.load(ctx);
    }

    private static String ok(String msg) {
        try { return new JSONObject().put("success", true).put("message", msg).toString(); }
        catch (Exception e) { return "{\"success\":true}"; }
    }

    private static String err(String msg) {
        try { return new JSONObject().put("success", false).put("error", msg).toString(); }
        catch (Exception e) { return "{\"success\":false}"; }
    }
}