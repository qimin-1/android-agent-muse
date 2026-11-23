package com.linyuan.app.data;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.MemoryConsolidation;
import com.linyuan.app.ai.MemoryOpsParser;
import com.linyuan.app.data.AppDatabase;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 记忆整理调度器。
 *
 * 设计（用户定的）：
 *   · 和主对话完全分开：主对话聊天/通话时不跑任何记忆任务，不占它的线程、不抢它的额度
 *   · 触发时机：**空闲 N 秒**（默认 30）没有人说话，或**切换对话**时
 *   · **串行排队**：一次只处理一个对话，处理完再下一个 —— 不并发（并发容易报错）
 *   · 整理时带**全量长期记忆**，让模型判断是新增/更新/合并，从源头避免重复
 *   · 模型只能 add/update/merge，**不能删除**
 *
 * 兜底（用户明确要求）：
 *   处理成功才把消息标记为"已处理"。中途被杀进程/清后台/请求失败，
 *   消息仍是"未处理"，下次触发会重扫 —— 不会漏。
 */
public final class MemoryConsolidator {

    /** 单次最多整理一个对话里的多少条消息（防止一次拉太多）。*/
    private static final int MAX_MSGS_PER_RUN = 300;

    /** 已有记忆清单最多带多少条（全量，但给个硬上限防爆）。*/
    private static final int MAX_EXISTING_LINES = 5000;

    /** 自动重试间隔：**固定 2 分钟**（用户 2026-10-19 定：没标徽章的必须每 2 分钟准时重试）。*/
    private static final long SWEEP_INTERVAL_MS = 2 * 60_000L;

    /** 失败计数落在这里（prefs）：conversationId -> 连续失败次数。成功即清零。*/
    private static final String FAIL_PREFS = "voice_companion";
    private static final String FAIL_KEY = "mem_fail_counts";     // JSON {cid: n}

    private final Context ctx;
    private final AppDatabase db;

    /** 串行队列：待整理的对话 id（去重、保持顺序）。*/
    private final LinkedHashSet<Long> queue = new LinkedHashSet<>();
    private boolean running = false;

    private static MemoryConsolidator sInstance;

    /** 记忆真正入库时的回调（主对话注册，用来弹顶部小公告）。 */
    public interface StoreListener {
        /**
         * @param added   本次新增条数
         * @param updated 本次更新/合并条数
         */
        void onMemoriesStored(int added, int updated);
    }

    private static volatile StoreListener sStoreListener;

    public static void setStoreListener(StoreListener l) { sStoreListener = l; }

    private static void notifyStored(int added, int updated) {
        StoreListener l = sStoreListener;
        if (l == null || added + updated <= 0) return;
        new Handler(Looper.getMainLooper()).post(() -> {
            try { l.onMemoriesStored(added, updated); } catch (Throwable ignored) { }
        });
    }

    private MemoryConsolidator(Context c, AppDatabase d) {
        this.ctx = c.getApplicationContext();
        this.db = d;
    }

    public static synchronized MemoryConsolidator get(Context c, AppDatabase d) {
        if (sInstance == null) sInstance = new MemoryConsolidator(c, d);
        return sInstance;
    }

    /** 空闲计时器：有新消息就重置，连续 N 秒没动静才真正触发。*/
    private final Handler idleHandler = new Handler(Looper.getMainLooper());
    private Runnable idleTask;

    /**
     * 用户又说话了 → 重置空闲计时。N 秒内没有新动静才触发整理。
     * 每轮对话结束后调这个。
     */
    /**
     * 最近一次整理失败的原因（2026-10-18 加）。
     *
     * <p>为什么必须有：整理失败原来只写 logcat，而 ColorOS 的日志几十秒就被清掉——
     * 用户看到的现象只是"历史对话一直没有「记忆」徽章"，**完全不知道是整理失败了**，
     * 更看不到失败原因。2026-10-18 查实的真实案例：设备上把记忆整理模型配成了
     * `trae/qwen3.8-max`，而密钥是 codebuddy 平台的，服务端直接回
     * HTTP 403「这条密钥属于 codebuddy 平台，不能调用 trae 平台的模型」——
     * 于是每次整理都失败、永远不打标。失败原因是模型唯一的真相来源，必须能看见。
     */
    private static volatile String lastError = "";
    private static volatile long lastErrorAt = 0L;

    public static String lastErrorText() {
        return lastError;
    }

    public static long lastErrorTime() {
        return lastErrorAt;
    }

    private static void rememberError(String msg) {
        lastError = msg == null ? "" : msg;
        lastErrorAt = System.currentTimeMillis();
    }

    // ---------- 连续失败计数（用户 2026-10-19 定）----------
    // 「没整理成的必须自动重试，不能一次失败就不管」。失败计数落 prefs，成功清零；
    // 徽章上显示「失败 N」。重试间隔固定 2 分钟，不做退避（用户定：准时重试）。

    private static JSONObject readJson(Context c, String key) {
        try {
            String raw = c.getSharedPreferences(FAIL_PREFS, Context.MODE_PRIVATE).getString(key, "{}");
            return new JSONObject(raw == null || raw.trim().isEmpty() ? "{}" : raw);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static void writeJson(Context c, String key, JSONObject o) {
        try {
            c.getSharedPreferences(FAIL_PREFS, Context.MODE_PRIVATE)
                    .edit().putString(key, o.toString()).apply();
        } catch (Exception ignored) { }
    }

    /** 某对话连续失败了几次（0 = 没失败过 / 已成功）。 */
    public static int failCount(Context c, long conversationId) {
        try { return readJson(c, FAIL_KEY).optInt(String.valueOf(conversationId), 0); }
        catch (Exception e) { return 0; }
    }

    private static void bumpFail(Context c, long conversationId) {
        try {
            JSONObject o = readJson(c, FAIL_KEY);
            int n = o.optInt(String.valueOf(conversationId), 0) + 1;
            o.put(String.valueOf(conversationId), n);
            writeJson(c, FAIL_KEY, o);
        } catch (Exception ignored) { }
    }

    private static void clearFail(Context c, long conversationId) {
        try {
            JSONObject o = readJson(c, FAIL_KEY);
            o.remove(String.valueOf(conversationId));
            writeJson(c, FAIL_KEY, o);
        } catch (Exception ignored) { }
    }

    public void noteActivity(long conversationId, AppSettings s) {
        enqueue(conversationId);
        int idleSec = s != null && s.memoryIdleSeconds > 0 ? s.memoryIdleSeconds : 30;
        android.util.Log.i("VC_MEMCONS", MemoryConsolidatorText.activityLogged(idleSec, conversationId));
        if (idleTask != null) idleHandler.removeCallbacks(idleTask);
        idleTask = () -> pump(null, s);
        idleHandler.postDelayed(idleTask, idleSec * 1000L);
    }

    /** 切换对话时触发（把刚离开的那个对话排队，并立刻尝试处理）。*/
    public void onSwitchConversation(long leftConversationId, AppSettings s) {
        if (leftConversationId > 0) enqueue(leftConversationId);
        if (idleTask != null) idleHandler.removeCallbacks(idleTask);
        pump(null, s);
    }

    /** 手动补扫全部历史对话（设置页按钮）。按对话逐个排队，不并发。*/
    public void scanAllHistory(AppSettings s, Runnable onDone) {
        for (Long cid : db.conversationsWithUnprocessed()) enqueue(cid);
        pump(onDone, s);
    }

    /**
     * 自动重试扫描（用户 2026-10-19 定「没整理成的必须自动重试」）。
     *
     * <p>把「还有未处理消息」的对话重新入队 —— **不设退避**（用户定：没标徽章的就每 2 分钟
     * 准时重试，不能一次失败就不管）。由 {@link #startAutoRetry} 每 2 分钟调一次。
     */
    public void retrySweep(AppSettings s) {
        if (s == null || !s.memoryEnabled) return;
        int n = 0;
        for (Long cid : db.conversationsWithUnprocessed()) {
            enqueue(cid);
            n++;
        }
        if (n > 0) android.util.Log.i("VC_MEMCONS", MemoryConsolidatorText.retryQueued(n));
        pump(null, s);
    }

    /** 周期性重试计时器（进程活着就一直转）。*/
    private final Handler retryHandler = new Handler(Looper.getMainLooper());
    private Runnable retryTask;
    private AppSettings lastSettings;

    /** 启动自动重试循环（App 起来时调一次；重复调用无副作用）。*/
    public void startAutoRetry(AppSettings s) {
        if (s != null) lastSettings = s;
        armRetry();
    }

    private void armRetry() {
        if (retryTask != null) retryHandler.removeCallbacks(retryTask);
        retryTask = () -> {
            try { retrySweep(lastSettings); } catch (Throwable ignored) { }
            armRetry();   // 继续下一轮
        };
        retryHandler.postDelayed(retryTask, SWEEP_INTERVAL_MS);
    }

    /** 有新设置时更新（保存设置后调，让重试用的是最新模型/额度）。*/
    public void updateSettings(AppSettings s) {
        if (s != null) lastSettings = s;
    }

    public synchronized void enqueue(long conversationId) {
        if (conversationId > 0) queue.add(conversationId);
    }

    public synchronized int pendingCount() {
        return queue.size() + (running ? 1 : 0);
    }

    /**
     * 开始跑（如果没在跑）。串行：一次一个对话，跑完自动看还有没有下一个。
     */
    public synchronized void pump(final Runnable onAllDone, final AppSettings s) {
        if (running) return;
        if (queue.isEmpty()) {
            if (onAllDone != null) new Handler(Looper.getMainLooper()).post(onAllDone);
            return;
        }
        running = true;
        final long cid = queue.iterator().next();
        queue.remove(cid);

        Thread t = new Thread(() -> {
            try {
                consolidateOne(cid, s);
            } catch (Throwable e) {
                android.util.Log.w("VC_MEMCONS", MemoryConsolidatorText.consolidateFailed(cid, e.getMessage()));
                rememberError(MemoryConsolidatorText.consolidateException(cid, e.getMessage()));
                bumpFail(ctx, cid);   // 记一次失败 → 退避后自动重试
            } finally {
                synchronized (MemoryConsolidator.this) { running = false; }
                // 继续下一个（串行）
                if (queue.isEmpty()) {
                    if (onAllDone != null) new Handler(Looper.getMainLooper()).post(onAllDone);
                } else {
                    pump(onAllDone, s);
                }
            }
        }, "mem-consolidate");
        t.setDaemon(true);
        t.start();
    }

    /** 整理一个对话：拉未处理消息 → 带全量记忆请求模型 → 执行 → 标记。*/
    private void consolidateOne(long conversationId, AppSettings s) {
        if (s == null || !s.memoryEnabled) return;

        List<AppDatabase.MessageItem> msgs = db.listUnprocessedMessages(conversationId, MAX_MSGS_PER_RUN);
        if (msgs.isEmpty()) return;

        Dump dump = buildDump(msgs);
        if (dump.text.length() == 0) {
            db.markMessagesProcessed(dump.ids);
            return;
        }

        List<String> existing = buildExistingList();

        MemoryConsolidation.ConsolidateResult r = MemoryConsolidation.consolidateMemories(s, existing, dump.text.toString());
        if (!r.ok) {
            reportFailure(conversationId, r.error);
            return;   // ★ 失败不标记 → 兜底
        }

        Applied applied = new Applied();
        applyMemoryOps(s, r.ops, applied);
        int entCount = writeEntityCards(s, r.entities);

        db.markMessagesProcessed(dump.ids);
        clearFail(ctx, conversationId);   // 成功 → 失败计数清零
        // 只有真的写进记忆库才通知（added+updated>0；只触发了模型、没存 → 不弹）。
        notifyStored(applied.added, applied.updated);
        rememberError("");
        android.util.Log.i("VC_MEMCONS", MemoryConsolidatorText.consolidateDone(
                conversationId, msgs.size(), applied.added, applied.updated, entCount));
    }

    /** 一次整理要发给模型的原文，以及它覆盖到的消息 id（空壳消息也要算处理过）。 */
    private static final class Dump {
        final StringBuilder text = new StringBuilder();
        final List<Long> ids = new ArrayList<>();
    }

    /** add / update 各自成功的条数（只用于日志与「要不要弹通知」）。 */
    private static final class Applied {
        int added;
        int updated;
    }

    /** 1) 把这一段对话拼成给模型看的原文；空内容（纯标记）直接进 ids、不发给模型。 */
    private static Dump buildDump(List<AppDatabase.MessageItem> msgs) {
        Dump dump = new Dump();
        for (AppDatabase.MessageItem m : msgs) {
            if (m == null || m.content == null) continue;
            String text = cleanForConsolidate(m.content);
            if (text.isEmpty()) {
                dump.ids.add(m.id);   // 空内容（纯标记）直接算处理过，不发给模型
                continue;
            }
            dump.text.append("user".equals(m.role) ? "[User] " : "[AI] ").append(text).append("\n");
            dump.ids.add(m.id);
        }
        return dump;
    }

    /** 2) 全量长期记忆清单（id | store | category | content）。 */
    private List<String> buildExistingList() {
        List<String> existing = new ArrayList<>();
        List<AppDatabase.MemoryItem> all = db.listMemories("", false, MAX_EXISTING_LINES);
        for (AppDatabase.MemoryItem it : all) {
            if (it == null || it.content == null) continue;
            existing.add(it.id + " | " + (it.store == null ? "memory" : it.store)
                    + " | " + (it.category == null ? "" : it.category)
                    + " | " + it.content.replace("\n", " "));
        }
        return existing;
    }

    /** 模型请求失败：记日志、留错误、退避重试；消息保持未处理。 */
    private void reportFailure(long conversationId, String error) {
        android.util.Log.w("VC_MEMCONS", MemoryConsolidatorText.failureKept(conversationId, error));
        rememberError(MemoryConsolidatorText.failureRemembered(conversationId, error));
        bumpFail(ctx, conversationId);   // 记一次失败 → 退避后自动重试
    }

    /** 4) 执行 add / update / merge（没有 delete）。 */
    private void applyMemoryOps(AppSettings s, List<MemoryOpsParser.MemoryOp> ops, Applied applied) {
        for (MemoryOpsParser.MemoryOp op : ops) {
            try {
                if ("add".equals(op.op)) {
                    byte[] emb = null;
                    if (s.memoryUseVector) {
                        try {
                            emb = EmbeddingClient.floatsToBytes(EmbeddingClient.embed(s, op.content));
                        } catch (Exception ignored) { }
                    }
                    double imp = MemoryConsolidatorText.importantCategory().equals(op.category) ? 0.8 : 0.5;
                    // ★ 必须带上模型判定的 store（memory=关于用户 / self=关于你自己）。
                    //   漏传会走 autoStoreFor() 兜底，而它恒定返回 "memory" ——
                    //   于是"自述"全部落进用户记忆，提示词里那块"你自己的笔记"永远是空的
                    //   （2026-10-13 查实并修复）。
                    db.insertMemory(op.content, op.category, emb, imp, op.store);
                    applied.added++;
                } else {
                    // update / merge：都是"用新内容覆盖这一条"，保留 id 与召回数据
                    AppDatabase.MemoryItem old = db.getMemory(op.id);
                    if (old == null) continue;   // 模型给了不存在的 id → 跳过
                    db.updateMemoryContent(op.id, op.content);
                    // 顺手把向量更新到最新（内容变了，旧向量就不准了）
                    if (s.memoryUseVector) {
                        try {
                            db.updateMemoryEmbedding(op.id,
                                    EmbeddingClient.floatsToBytes(EmbeddingClient.embed(s, op.content)));
                        } catch (Exception ignored) { }
                    }
                    applied.updated++;
                }
            } catch (Exception e) {
                android.util.Log.w("VC_MEMCONS", MemoryConsolidatorText.opFailed(op.op, e.getMessage()));
            }
        }
    }

    /** 5) 顺便写实体卡片（人物/地点/项目/技术/失败经验），按名字 upsert。 */
    private int writeEntityCards(AppSettings s, List<MemoryOpsParser.EntityOp> entities) {
        int entCount = 0;
        if (s.entityEnabled) {
            for (MemoryOpsParser.EntityOp eo : entities) {
                try {
                    String attrs = eo.attributes == null || eo.attributes.isEmpty() ? null : eo.attributes;
                    db.upsertEntity(eo.name, eo.type, attrs);
                    entCount++;
                } catch (Exception e) {
                    android.util.Log.w("VC_MEMCONS", MemoryConsolidatorText.entityWriteFailed(e.getMessage()));
                }
            }
        }
        return entCount;
    }

    /**
     * 清掉消息里的系统标记，只留人话 —— 记忆模型不该看到 @@THINKING/@ @TOOLS 这些。
     * 同时丢掉空壳（比如只有标记的通话时长行）。
     */
    static String cleanForConsolidate(String content) {
        if (content == null) return "";
        String[] parts = AiClient.splitSpeechAndTools(content);
        String speech = parts[0] == null ? "" : parts[0].trim();
        if (speech.isEmpty()) return "";
        // 通话时长这种纯记录不进记忆
        if (speech.startsWith(MemoryConsolidatorText.callSummaryPrefix())) return "";
        return speech;
    }
}
