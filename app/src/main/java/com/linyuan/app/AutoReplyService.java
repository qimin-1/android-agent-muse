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
    private static final String CHANNEL_ID = "vc_autoreply_run";
    private static final int NOTIFY_ID = 9311;

    private PowerManager.WakeLock wakeLock;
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

        startForeground(NOTIFY_ID, buildNotification(AutoReplyText.watching()));

        if (running) return START_NOT_STICKY;
        running = true;

        try { WorkSound.warmUp(getApplicationContext()); } catch (Throwable ignored) { }

        try { WorkSound.resetTurn(); } catch (Throwable ignored) { }

        try { WorkSound.play(this, WorkSound.EV_THINK, false); } catch (Throwable ignored) { }

        acquireWakeLock();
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
                releaseWakeLock();
                stopSelf();
            }
        }, "auto-reply").start();

        return START_NOT_STICKY;
    }

    private void applyRuleModel(AppSettings settings) {
        try {
            AutoReplyRule hit = null;
            for (AutoReplyRule r : AutoReplyRule.list(this, true)) {
                if (r.model != null && !r.model.trim().isEmpty()) { hit = r; break; }
            }
            if (hit == null) return;
            settings.model = hit.model.trim();
            settings.chatModel = hit.model.trim();
            if (hit.baseUrl != null && !hit.baseUrl.trim().isEmpty()) {
                settings.baseUrl = hit.baseUrl.trim();
                settings.chatBaseUrl = hit.baseUrl.trim();
            }
            if (hit.apiKey != null && !hit.apiKey.trim().isEmpty()) {
                settings.apiKey = hit.apiKey.trim();
                settings.chatApiKey = hit.apiKey.trim();
            }
            if (hit.thinkLevel >= 0) settings.thinkLevel = hit.thinkLevel;
            android.util.Log.i(TAG, AutoReplyLog.ruleModel(settings.chatModel, settings.thinkLevel));
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.ruleModelFailed(t));
        }
    }

    private String runAutoReply() throws Exception {
        AppSettings settings = loadSettingsHeadless(this);
        AppDatabase db = new AppDatabase(this);
        try {

            if (!AssistantAccessibilityService.isEnabled()) {
                AutoReplyNotice.markBlocked(this, AutoReplyText.blockedReason());
                return AutoReplyText.blockedOutcome();
            }

            String sys = buildAutoReplyPrompt(this, db, settings);

            String userText = AutoReplyPrompts.wakeupText();

            // 轮数跟全局一个值（2026-10-17：原来这里夹在 12~20，用户设 500 也不作数）
            int maxIter = settings.maxToolIterations > 0 ? settings.maxToolIterations : 500;

            applyRuleModel(settings);
            AiClient.ChatResult result = AiClient.chatWithToolsStream(
                    settings, sys, null, userText,
                    buildAutoReplyTools(), this::handleTool, maxIter, null);

            String reply = result == null || result.content == null ? "" : result.content.trim();
            android.util.Log.i(TAG, AutoReplyLog.result(reply));

            try {
                long cid = 0;
                // 列表现在是"最新在前"，最近的会话是第 0 个（用户 2026-10-16 定）。
                // 旧写法取 size()-1，排序一改就会把自动回复写进最旧的那个会话。
                List<AppDatabase.ConversationSummary> convs = db.listConversations();
                if (convs != null && !convs.isEmpty()) {
                    cid = convs.get(0).conversationId;
                }
                if (cid > 0) {
                    db.insertMessage("assistant",
                            AutoReplyText.replyCardHeader()
                                    + (reply.isEmpty() ? AutoReplyText.noContent() : reply),
                            null, null, 0, cid);
                }
            } catch (Throwable t) {
                android.util.Log.w(TAG, AutoReplyLog.writeFailed(t));
            }
            return reply.isEmpty() ? AutoReplyText.doneNoContent() : AutoReplyText.done();
        } finally {
            try { db.close(); } catch (Throwable ignored) { }
        }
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

    private static JSONArray buildAutoReplyTools() {
        JSONArray tools = new JSONArray();
        try {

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

        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.buildToolsFailed(t));
        }
        return tools;
    }

    private String handleTool(String name, JSONObject args) throws Exception {

        String r;
        if ("open_app".equals(name)) r = toolOpenApp(args);
        else if ("accessibility".equals(name)) r = toolAccessibility(args);
        else if ("take_screenshot".equals(name)) r = toolScreenshot(args);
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
        return searchMemory(this, q, limit);
    }

    static String searchMemoryForTest(android.content.Context ctx, String q, int limit) {
        return searchMemory(ctx, q, limit);
    }

    static String searchMemory(android.content.Context ctx, String q0, int limit0) {
        String q = q0 == null ? "" : q0.trim();
        if (q.isEmpty()) return err("query must not be empty (use a person name / matter / keywords)");
        int limit = limit0;
        if (limit < 1) limit = 1;
        if (limit > 40) limit = 40;

        AppDatabase db = null;
        try {
            db = new AppDatabase(ctx);
            AppSettings st = loadSettingsHeadless(ctx);
            JSONArray out = new JSONArray();
            java.util.Set<String> seen = new java.util.HashSet<>();
            String vecNote;

            searchMemoryKeyword(db, q, limit, out, seen);
            searchKnowledgeKeyword(db, q, out, seen);

            float[] qv = embedQuery(st, q);
            if (qv != null) {
                final float[] query = qv;

                searchMemoryVector(db, query, limit, out, seen);
                searchKnowledgeVector(db, query, out, seen);
                vecNote = AutoReplyPrompts.keywordAndVector();
            } else {
                vecNote = st.memoryUseVector
                        ? AutoReplyPrompts.noVectorThisTime()
                        : AutoReplyPrompts.vectorOff();
            }

            if (out.length() > limit) {
                JSONArray trimmed = new JSONArray();
                for (int i = 0; i < limit; i++) trimmed.put(out.opt(i));
                out = trimmed;
            }

            return new JSONObject()
                    .put("success", true)
                    .put("count", out.length())
                    .put("results", out)
                    .put("note", out.length() == 0
                            ? AutoReplyPrompts.noMemoryNote(vecNote)
                            : AutoReplyPrompts.resultsNote(vecNote))
                    .toString();
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.searchMemoryFailed(t));
            return err("Search failed: " + t.getMessage());
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
    }

    /** 第一段：关键词搜记忆。 */
    private static void searchMemoryKeyword(AppDatabase db, String q, int limit, JSONArray out,
                                            java.util.Set<String> seen) {
        try {
            List<AppDatabase.MemoryItem> memHits = db.listMemoriesFiltered(q, false, null, limit);
            for (AppDatabase.MemoryItem m : memHits) {
                String key = "m" + m.id;
                if (!seen.add(key)) continue;
                out.put(new JSONObject()
                        .put(AutoReplyText.sourceKey(), "memory · " + storeLabel(m.store))
                        .put(AutoReplyText.contentKey(), m.content));
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.keywordMemoryFailed(t));
        }
    }

    /** 第二段：关键词搜知识库片段（最多 8 条，正文截 400 字）。 */
    private static void searchKnowledgeKeyword(AppDatabase db, String q, JSONArray out,
                                               java.util.Set<String> seen) {
        try {
            List<AppDatabase.KnowledgeItem> kHits = db.searchKnowledgeLike(q, 8);
            for (AppDatabase.KnowledgeItem k : kHits) {
                String key = "k" + k.id;
                if (!seen.add(key)) continue;
                String txt = k.chunk == null ? "" : k.chunk.trim();
                if (txt.length() > 400) txt = txt.substring(0, 400) + "…";
                out.put(new JSONObject()
                        .put(AutoReplyText.sourceKey(), "knowledge base · " + (k.title == null ? "document" : k.title))
                        .put(AutoReplyText.contentKey(), txt));
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.keywordKnowledgeFailed(t));
        }
    }

    /** 向量检索可用时把查询文本嵌入；不可用（开关关掉或 embedding 失败）返回 null。 */
    private static float[] embedQuery(AppSettings st, String q) {
        float[] qv = null;
        if (st.memoryUseVector) {
            try {
                qv = EmbeddingClient.embed(st, q);
            } catch (Throwable t) {
                android.util.Log.w(TAG, AutoReplyLog.vectorUnavailable(t));
            }
        }
        return qv;
    }

    /** 第三段：向量搜记忆（余弦 ≥ 0.35，最多 limit 条）。 */
    private static void searchMemoryVector(AppDatabase db, final float[] query, int limit, JSONArray out,
                                           java.util.Set<String> seen) {
        try {
            List<AppDatabase.MemoryItem> all = db.listAllMemoriesWithEmbeddings(2000);
            List<AppDatabase.MemoryItem> scored = new java.util.ArrayList<>();
            for (AppDatabase.MemoryItem m : all) {
                if (m.embedding == null) continue;
                scored.add(m);
            }
            scored.sort((a, b) -> {
                double sa = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(a.embedding));
                double sb = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(b.embedding));
                return Double.compare(sb, sa);
            });
            int n = Math.min(limit, scored.size());
            for (int i = 0; i < n; i++) {
                AppDatabase.MemoryItem m = scored.get(i);
                String key = "m" + m.id;
                if (seen.contains(key)) continue;
                double sim = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(m.embedding));

                if (sim < 0.35d) continue;
                seen.add(key);
                out.put(new JSONObject()
                        .put(AutoReplyText.sourceKey(), "memory · " + storeLabel(m.store) + " (relevance "
                                + String.format(java.util.Locale.CHINA, "%.2f", sim) + ")")
                        .put(AutoReplyText.contentKey(), m.content));
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.vectorMemoryFailed(t));
        }
    }

    /** 第四段：向量搜知识库片段（余弦 ≥ 0.35，最多 5 条）。 */
    private static void searchKnowledgeVector(AppDatabase db, final float[] query, JSONArray out,
                                              java.util.Set<String> seen) {
        try {
            List<AppDatabase.KnowledgeItem> all = db.listKnowledgeWithEmbeddings(1000);
            List<AppDatabase.KnowledgeItem> scored = new java.util.ArrayList<>();
            for (AppDatabase.KnowledgeItem k : all) {
                if (k.embedding == null) continue;
                scored.add(k);
            }
            scored.sort((a, b) -> {
                double sa = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(a.embedding));
                double sb = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(b.embedding));
                return Double.compare(sb, sa);
            });
            int n = Math.min(5, scored.size());
            for (int i = 0; i < n; i++) {
                AppDatabase.KnowledgeItem k = scored.get(i);
                String key = "k" + k.id;
                if (seen.contains(key)) continue;
                double sim = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(k.embedding));
                if (sim < 0.35d) continue;
                seen.add(key);
                String txt = k.chunk == null ? "" : k.chunk.trim();
                if (txt.length() > 400) txt = txt.substring(0, 400) + "…";
                out.put(new JSONObject()
                        .put(AutoReplyText.sourceKey(), "knowledge base · " + (k.title == null ? "document" : k.title)
                                + " (relevance " + String.format(java.util.Locale.CHINA, "%.2f", sim) + ")")
                        .put(AutoReplyText.contentKey(), txt));
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.vectorKnowledgeFailed(t));
        }
    }

    private static String storeLabel(String store) {
        if ("self".equals(store)) return "self notes";
        if ("memory".equals(store) || store == null) return "long-term memory";
        return store;
    }

    private String toolOpenApp(JSONObject args) {
        String app = args.optString("app", "").trim();
        if (app.isEmpty()) return err("app must not be empty");
        String pkg = resolvePackage(app);
        if (pkg == null) return err("No app found matching \"" + app + "\"");
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch == null) return err("This app has no launchable screen");
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(launch);

            Thread.sleep(2200);
            return ok("Opened " + app + " (current foreground: " + AssistantAccessibilityService.foregroundPackage() + ")");
        } catch (Throwable t) {
            return err("Failed to open: " + t.getMessage());
        }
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
        if (!AssistantAccessibilityService.canScreenshot()) {
            return err("Cannot take a screenshot: the accessibility service is not enabled.");
        }
        try {
            java.io.File dir = getExternalFilesDir("screenshots_temp");
            if (dir == null) dir = new java.io.File(getFilesDir(), "screenshots_temp");
            if (!dir.exists() && !dir.mkdirs()) return err("Cannot create the screenshot directory");
            java.io.File out = new java.io.File(dir, "auto_"
                    + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                    .format(new java.util.Date()) + ".png");
            java.io.File done = AssistantAccessibilityService.screenshotTo(out);
            if (done == null) return err("The system returned no screenshot (the current screen may forbid screen capture)");

            pruneTemp(dir, 20, done);

            return new JSONObject()
                    .put("success", true)
                    .put("path", done.getAbsolutePath())
                    .put(AiClient.KEY_VISION_IMAGE, done.getAbsolutePath())
                    .put("note", "The screen image has been shown to you directly; judge from what you see, do not guess.")
                    .toString();
        } catch (Throwable t) {
            return err("Screenshot failed: " + t.getMessage());
        }
    }

    private static void pruneTemp(java.io.File dir, int maxKeep, java.io.File keep) {
        try {
            java.io.File[] files = dir.listFiles((d, n) -> n != null && n.toLowerCase().endsWith(".png"));
            if (files == null || files.length <= maxKeep) return;

            java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            int deleted = 0;
            for (int i = maxKeep; i < files.length; i++) {

                if (keep != null && files[i].equals(keep)) continue;
                if (files[i].delete()) deleted++;
            }
            if (deleted > 0) {
                android.util.Log.i(TAG, AutoReplyLog.pruned(deleted, maxKeep));
            }
        } catch (Throwable ignored) { }
    }

    public static AppSettings loadSettingsHeadless(Context ctx) {
        android.content.SharedPreferences sp =
                ctx.getSharedPreferences("voice_companion", Context.MODE_PRIVATE);
        AppSettings s = new AppSettings();

        s.mode = "openai";
        s.baseUrl = spString(sp, "baseUrl", s.baseUrl);
        s.model = spString(sp, "model", s.model);
        s.apiKey = spString(sp, "apiKey", s.apiKey);
        s.systemPrompt = spString(sp, "systemPrompt", s.systemPrompt);
        s.temperature = spString(sp, "temperature", s.temperature);
        s.maxTokens = spString(sp, "maxTokens", s.maxTokens);
        s.topP = spString(sp, "topP", s.topP);
        s.connectTimeout = sp.getInt("connectTimeout", s.connectTimeout);
        s.readTimeout = sp.getInt("readTimeout", s.readTimeout);
        s.maxToolIterations = sp.getInt("maxToolIterations", s.maxToolIterations);

        s.chatBaseUrl = spString(sp, "chatBaseUrl", s.chatBaseUrl);
        s.chatModel = spString(sp, "chatModel", s.chatModel);
        s.chatApiKey = spString(sp, "chatApiKey", s.chatApiKey);

        s.enableThinking = sp.getBoolean("enableThinking", s.enableThinking);
        s.enableDeepThinking = sp.getBoolean("enableDeepThinking", s.enableDeepThinking);
        s.thinkLevel = sp.getInt("thinkLevel5", s.thinkLevel);

        s.memoryEnabled = sp.getBoolean("memoryEnabled", s.memoryEnabled);
        s.entityEnabled = sp.getBoolean("entityEnabled", s.entityEnabled);
        s.memoryStoreBudgetTokens = sp.getInt("memoryStoreBudgetTokens", s.memoryStoreBudgetTokens);
        s.selfStoreBudgetTokens = sp.getInt("selfStoreBudgetTokens", s.selfStoreBudgetTokens);

        s.imeTypingEnabled = sp.getBoolean("imeTypingEnabled", s.imeTypingEnabled);
        s.imeRestoreAfterTyping = sp.getBoolean("imeRestoreAfterTyping", s.imeRestoreAfterTyping);

        s.visionUseMainModel = sp.getBoolean("visionUseMainModel", s.visionUseMainModel);
        s.visionBaseUrl = spString(sp, "visionBaseUrl", s.visionBaseUrl);
        s.visionModel = spString(sp, "visionModel", s.visionModel);
        s.visionApiKey = spString(sp, "visionApiKey", s.visionApiKey);

        s.embeddingModel = spString(sp, "embeddingModel", s.embeddingModel);
        s.embeddingBaseUrl = spString(sp, "embeddingBaseUrl", s.embeddingBaseUrl);
        s.embeddingApiKey = spString(sp, "embeddingApiKey", s.embeddingApiKey);
        s.memoryUseVector = sp.getBoolean("memoryUseVector", s.memoryUseVector);

        s.webSearchEnabled = sp.getBoolean("webSearchEnabled", s.webSearchEnabled);
        s.useMemoryTools = sp.getBoolean("useMemoryTools", s.useMemoryTools);
        // 工具轮数：磁盘是唯一事实来源，每轮都重新读（同 C19：改完不必重启）
        int iters = sp.getInt("maxToolIterations", s.maxToolIterations);
        s.maxToolIterations = iters > 0 ? iters : 500;
        return s;
    }

    private static String spString(android.content.SharedPreferences sp, String key, String fallback) {
        String v = sp.getString(key, "");
        return (v == null || v.trim().isEmpty()) ? fallback : v;
    }

    private String resolvePackage(String app) {
        String a = app.trim().toLowerCase();
        if (a.contains(".")) return app.trim();
        if (a.contains(AutoReplyText.wechatAlias())
                && !a.contains(AutoReplyText.enterpriseAlias())) return "com.tencent.mm";
        if (a.contains("qq")) return "com.tencent.mobileqq";

        try {
            android.content.pm.PackageManager pm = getPackageManager();
            List<android.content.pm.ApplicationInfo> apps =
                    pm.getInstalledApplications(android.content.pm.PackageManager.GET_META_DATA);
            for (android.content.pm.ApplicationInfo ai : apps) {
                CharSequence label = pm.getApplicationLabel(ai);
                if (label != null && label.toString().equalsIgnoreCase(app.trim())) return ai.packageName;
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private Notification buildNotification(String text) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, AutoReplyText.channelName(), NotificationManager.IMPORTANCE_LOW);
                ch.setDescription(AutoReplyText.channelDescription());
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(this, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(this, NOTIFY_ID, open, flags);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, CHANNEL_ID)
                    : new Notification.Builder(this);
            return b.setSmallIcon(android.R.drawable.ic_dialog_email)
                    .setContentTitle(AutoReplyText.notificationTitle())
                    .setContentText(text)
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .build();
        } catch (Throwable t) {

            return new Notification();
        }
    }

    private void acquireWakeLock() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm == null) return;
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "linyuan:autoreply");
            wakeLock.setReferenceCounted(false);
            wakeLock.acquire(10 * 60_000L);
        } catch (Throwable ignored) { }
    }

    private void releaseWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        } catch (Throwable ignored) { }
        wakeLock = null;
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
