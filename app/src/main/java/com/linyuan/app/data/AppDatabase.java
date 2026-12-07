package com.linyuan.app.data;

import com.linyuan.app.core.SecretBox;
import com.linyuan.app.perception.MemoryDim;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.ai.AiClient;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AppDatabase extends DbModels implements GmChatStoreFacade, GmAdminStoreFacade,
        MessageStoreFacade, MemoryStoreFacade {

    public static final int MSG_KIND_NORMAL = 0;
    public static final int MSG_KIND_DSH_TASK = 1;

    private final WebLinkStore webLinkStore = new WebLinkStore(this);

    private WebLoginStore webLoginStore;

    private TapScriptStore tapScriptStore;

    private ScheduledTaskStore scheduledTaskStore;

    private UserDocStore userDocStore;

    private PhoneStore phoneStore;

    private DshTaskStore dshTaskStore;

    private MessageStore messageStore;

    private MemoryStore memoryStore;

    private KnowledgeStore knowledgeStore;

    private DiaryStore diaryStore;

    private PerceptionTreeStore perceptionTreeStore;

    private GmAdminStore gmAdminStore;

    private GmQaStore gmQaStore;

    private GmRoomStore gmRoomStore;

    private GmMemberStore gmMemberStore;

    private GmMessageStore gmMessageStore;

    private GmPoolStore gmPoolStore;

    private GmProviderStore gmProviderStore;

    private GmTemplateStore gmTemplateStore;

    private GmDocStore gmDocStore;

    /** 同包 Store 用（SecretBox 加解密要 Context）。 */
    android.content.Context context() { return dbContext; }

    public WebLoginStore webLoginStore() {
        if (webLoginStore == null) webLoginStore = new WebLoginStore(this);
        return webLoginStore;
    }

    private TapScriptStore tapScriptStore() {
        if (tapScriptStore == null) tapScriptStore = new TapScriptStore(this);
        return tapScriptStore;
    }

    private ScheduledTaskStore scheduledTaskStore() {
        if (scheduledTaskStore == null) scheduledTaskStore = new ScheduledTaskStore(this);
        return scheduledTaskStore;
    }

    private UserDocStore userDocStore() {
        if (userDocStore == null) userDocStore = new UserDocStore(this);
        return userDocStore;
    }

    public PhoneStore phoneStore() {
        if (phoneStore == null) phoneStore = new PhoneStore(this);
        return phoneStore;
    }

    private DshTaskStore dshTaskStore() {
        if (dshTaskStore == null) dshTaskStore = new DshTaskStore(this);
        return dshTaskStore;
    }

    public MessageStore messageStore() {
        if (messageStore == null) messageStore = new MessageStore(this);
        return messageStore;
    }

    public MemoryStore memoryStore() {
        if (memoryStore == null) memoryStore = new MemoryStore(this);
        return memoryStore;
    }

    public KnowledgeStore knowledgeStore() {
        if (knowledgeStore == null) knowledgeStore = new KnowledgeStore(this);
        return knowledgeStore;
    }

    public DiaryStore diaryStore() {
        if (diaryStore == null) diaryStore = new DiaryStore(this);
        return diaryStore;
    }

    private PerceptionTreeStore perceptionTreeStore() {
        if (perceptionTreeStore == null) perceptionTreeStore = new PerceptionTreeStore(this);
        return perceptionTreeStore;
    }

    public GmAdminStore gmAdminStore() {
        if (gmAdminStore == null) gmAdminStore = new GmAdminStore(this);
        return gmAdminStore;
    }

    public GmQaStore gmQaStore() {
        if (gmQaStore == null) gmQaStore = new GmQaStore(this);
        return gmQaStore;
    }

    public GmRoomStore gmRoomStore() {
        if (gmRoomStore == null) gmRoomStore = new GmRoomStore(this);
        return gmRoomStore;
    }

    public GmMemberStore gmMemberStore() {
        if (gmMemberStore == null) gmMemberStore = new GmMemberStore(this);
        return gmMemberStore;
    }

    public GmProviderStore gmProviderStore() {
        if (gmProviderStore == null) gmProviderStore = new GmProviderStore(this);
        return gmProviderStore;
    }

    public GmDocStore gmDocStore() {
        if (gmDocStore == null) gmDocStore = new GmDocStore(this);
        return gmDocStore;
    }

    public GmTemplateStore gmTemplateStore() {
        if (gmTemplateStore == null) gmTemplateStore = new GmTemplateStore(this);
        return gmTemplateStore;
    }

    public GmPoolStore gmPoolStore() {
        if (gmPoolStore == null) gmPoolStore = new GmPoolStore(this);
        return gmPoolStore;
    }

    public GmMessageStore gmMessageStore() {
        if (gmMessageStore == null) gmMessageStore = new GmMessageStore(this);
        return gmMessageStore;
    }

    public AppDatabase(Context context) {
        super(context);
    }

    public static final int MATERIAL_POOL_MAX_ITEMS = 500;

    public long insertTapScript(String label, String pkg, String activity, String screenHint,
                               double xPercent, double yPercent, int stepIndex,
                               String flowName, String description) {
        return tapScriptStore().insert(label, pkg, activity, screenHint,
                xPercent, yPercent, stepIndex, flowName, description);
    }

    public List<TapScript> listTapScripts(String pkg, int limit) {
        return tapScriptStore().list(pkg, limit);
    }

    public TapScript getTapScript(long id) { return tapScriptStore().get(id); }

    public List<TapScript> listTapScriptsByFlow(String flowName) {
        return tapScriptStore().listByFlow(flowName);
    }

    public void updateTapScript(long id, String label, String description) {
        tapScriptStore().update(id, label, description);
    }

    public void updateTapScriptPos(long id, double xPercent, double yPercent) {
        tapScriptStore().updatePos(id, xPercent, yPercent);
    }

    public void touchTapScript(long id) { tapScriptStore().touch(id); }

    public void deleteTapScript(long id) { tapScriptStore().delete(id); }

    public void deleteTapScriptFlow(String flowName) { tapScriptStore().deleteFlow(flowName); }

    public long insertUserDoc(String title, String content, String source) {
        return userDocStore().insert(title, content, source);
    }

    public UserDoc getUserDoc(long id) { return userDocStore().get(id); }

    public java.util.List<UserDoc> listUserDocs() { return userDocStore().list(); }

    public String getUserDocContent(long id) { return userDocStore().content(id); }

    public void deleteUserDoc(long id) { userDocStore().delete(id); }

    public void updateUserDoc(long id, String title, String content) {
        userDocStore().update(id, title, content);
    }

    public java.util.List<UserDoc> findUserDocsByTitle(String title) {
        return userDocStore().findByTitle(title);
    }

    
    public long insertDshTaskMessage(long conversationId, String requestId, String title) {
        return dshTaskStore().insertTaskMessage(conversationId, requestId, title);
    }

    public long findDshTaskMessageId(String requestId) {
        return dshTaskStore().findTaskMessageId(requestId);
    }

    public void createDshTask(String requestId, long conversationId, String title, String prompt) {
        dshTaskStore().createTask(requestId, conversationId, title, prompt);
    }

    public void updateDshTaskAccepted(String requestId, String dshTaskId, String sessionId) {
        dshTaskStore().updateAccepted(requestId, dshTaskId, sessionId);
    }

    public void updateDshTaskProgress(String requestId, String preview) {
        dshTaskStore().updateProgress(requestId, preview);
    }

    public void finishDshTask(String requestId, String status, String text) {
        dshTaskStore().finish(requestId, status, text);
    }

    public DshTask getDshTask(String requestId) { return dshTaskStore().get(requestId); }

    public DshTask latestDshTask(long conversationId) { return dshTaskStore().latest(conversationId); }

    /** 进程重启后能补齐结果的任务（本机记录尚未结束的）。 */
    public List<DshTask> listUnfinishedDshTasks() { return dshTaskStore().listUnfinished(); }

    /** 断线重连后，用电脑端的 task.list 校准（能对上 dsh_task_id 的优先）。 */
    public DshTask findDshTaskByServerId(String dshTaskId) {
        return dshTaskStore().findByServerId(dshTaskId);
    }

    public DshTask findLatestDshTaskForConversation(long conversationId) {
        return dshTaskStore().latest(conversationId);
    }

    public void bindConversation(long conversationId, String sessionId, String title) {
        dshTaskStore().bindConversation(conversationId, sessionId, title);
    }

    public DshBinding getDshBinding(long conversationId) {
        return dshTaskStore().getBinding(conversationId);
    }

    public void deleteDshConversationData(long conversationId) {
        dshTaskStore().deleteConversationData(conversationId);
    }

    
    // ===== 记忆整理（mem_done）=====

    /**
     * 某对话里"还没被记忆整理模型看过"的消息，按时间正序。
     * 只取用户和 AI 的正文，跳过 @@ 标记之类由调用方自己清洗。
     * 只取主对话侧（asst=0）—— 整理模型只负责主对话；助手面板的记忆由它自己的
     * 工具写 asst:* 三本，不进这条链路（用户 2026-10-13 定案）。
     */
    public List<MessageItem> listUnprocessedMessages(long conversationId, int limit) {
        return messageStore().listUnprocessedMessages(conversationId, limit);
    }

    /** 把一批消息标记为"已被记忆模型处理过"。整理成功后调用，失败不要调用（下次重扫）。 */
    public void markMessagesProcessed(List<Long> ids) { messageStore().markMessagesProcessed(ids); }

    /**
     * 某个对话**最新一条主对话消息**是否已被记忆模型处理过。
     * 历史列表的「记忆」小徽章用它决定显不显示。
     * 只看主对话侧：整理模型只处理主对话，助手面板的消息永远不会被打标。
     */
    public boolean isLatestMessageProcessed(long conversationId) {
        return messageStore().isLatestMessageProcessed(conversationId);
    }

    /**
     * 还有未处理消息的对话 id 列表（给"全量扫描"和定时整理用）。
     * 只列主对话侧：助手面板的会话不进这个清单，全量扫描碰不到它（用户 2026-10-13 定案）。
     */
    public List<Long> conversationsWithUnprocessed() {
        return messageStore().conversationsWithUnprocessed();
    }

    public void deleteConversation(long conversationId) { messageStore().deleteConversation(conversationId); }

    /** 主动式助手的会话列表（只含 asst=1 的对话），最新的在前。 */
    public List<ConversationSummary> listAssistantConversations() {
        return messageStore().listAssistantConversations();
    }

    /**
     * 助手的会话 id 分配：从 900001 起，避开主对话的 id 空间。
     * 这里取的是 90 万号段里**所有**已用过的会话号（不看 asst）：主对话历史上曾经
     * 分配进这个号段，只按 asst=1 取 MAX 会撞上已被主对话占用的会话号，
     * 表现就是"新建对话没反应，还是旧对话"。
     */
    public long getFreshAssistantConversationId() {
        return messageStore().getFreshAssistantConversationId();
    }

    public void deleteAssistantConversation(long conversationId) {
        messageStore().deleteAssistantConversation(conversationId);
    }

    public void deleteMessagesInConversationFrom(long conversationId, long fromId) {
        messageStore().deleteMessagesInConversationFrom(conversationId, fromId);
    }

    public void deleteMessagesInConversationFrom(long conversationId, long fromId, boolean assistant) {
        messageStore().deleteMessagesInConversationFrom(conversationId, fromId, assistant);
    }

    public void updateConversationNote(long conversationId, String note) {
        messageStore().updateConversationNote(conversationId, note);
    }

    public void updateConversationNote(long conversationId, String note, boolean assistant) {
        messageStore().updateConversationNote(conversationId, note, assistant);
    }

    /** 主对话的会话号：只在 90 万以下分配，90 万起是主动式助手的号段。 */
    public long getFreshConversationId() { return messageStore().getFreshConversationId(); }

    public int backfillConversationIds(List<long[]> ranges) {
        return messageStore().backfillConversationIds(ranges);
    }

    public int backfillProfileStore() {
        return 0;
    }

    
    public void clearAll() {
        getWritableDatabase().delete("messages", null, null);
        getWritableDatabase().delete("memories", null, null);
        getWritableDatabase().delete("entities", null, null);
        getWritableDatabase().delete("knowledge", null, null);
        // 感知树也一起清（这是用户手动点「清空数据」+二次确认的路径；
        // 助手侧的删除永远只进归档，只有用户能走到这里）。
        try { getWritableDatabase().delete("perception_nodes", null, null); } catch (Exception ignored) { }
        try { getWritableDatabase().delete("perception_archive", null, null); } catch (Exception ignored) { }
        try { getWritableDatabase().execSQL("DELETE FROM memories_fts"); } catch (Exception ignored) {}
        try { getWritableDatabase().execSQL("DELETE FROM messages_fts"); } catch (Exception ignored) {}
        try { getWritableDatabase().execSQL("DELETE FROM knowledge_fts"); } catch (Exception ignored) {}
        try { getWritableDatabase().delete("dsh_tasks", null, null); } catch (Exception ignored) { }
        try { getWritableDatabase().delete("conversation_bindings", null, null); } catch (Exception ignored) { }
    }

    public int[] exportBackupTo(java.io.OutputStream os) throws Exception {
        return DbBackup.export(backupHost(), os);
    }

    public int[] restoreBackupFrom(java.io.InputStream is) throws Exception {
        return DbBackup.restore(backupHost(), is);
    }

    private DbBackup.Host backupHost() {
        return new DbBackup.Host() {
            @Override public SQLiteDatabase writable() { return getWritableDatabase(); }

            @Override public SQLiteDatabase readable() { return getReadableDatabase(); }

            @Override public int dbVersion() { return DB_VERSION; }

            @Override public java.util.List<UserDoc> userDocs() { return AppDatabase.this.listUserDocs(); }

            @Override public String userDocContent(long id) {
                return AppDatabase.this.getUserDocContent(id);
            }

            @Override public boolean ftsReady() { return AppDatabase.this.ftsReady(); }
        };
    }

    
    /**
     * 按侧搜聊天记录。
     *
     * <p>2026-10-17 用户定案：两侧的记录**互不相通**——
     * 「他们不能相互缠着对方的意思对话……不然的话，混在一起就会搞混」。
     * 所以 includeAssistantSide=true 表示"这是助手侧在搜"，**只搜 asst=1 那半边**；
     * false 表示"主对话侧在搜"，只搜 asst=0 那半边。
     * （改之前 true 是不加过滤、两侧全搜，助手会读到主对话的内容。）
     */
    public List<MessageItem> searchMessages(String query, int limit, boolean includeAssistantSide) {
        return messageStore().searchMessages(query, limit, includeAssistantSide);
    }

    /**
     * 主对话侧的记忆（关于用户 store=memory + 主对话自己的笔记 store=self），只读检索。
     *
     * <p>给助手端的 read_memory_library 用（用户 2026-10-13 定：助手可以看用户侧记忆、
     * 不能改）。中文没有空格，整串 LIKE 会漏，所以用"整串 + 2~4 字片段"子串匹配打分，
     * 与 searchMessages 的做法一致；条目量不大（千级），在内存里筛足够快。
     * 这里**没有任何写入口** —— 只读保证靠"只管读"实现，不靠调用方自律。
     */
    public List<MemoryItem> searchUserSideMemories(String query, int limit) {
        List<MemoryItem> out = new ArrayList<>();
        List<MemoryItem> all = listMemoriesFiltered(null, false, null, null, 2000, false);
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            for (int i = 0; i < all.size() && i < limit; i++) out.add(all.get(i));
            return out;
        }
        java.util.LinkedHashSet<String> termSet = new java.util.LinkedHashSet<>();
        termSet.add(q);
        String clean = q.replaceAll("[\\p{P}\\p{S}\\s]+", "");
        for (int n = 4; n >= 2; n--) {
            for (int i = 0; i + n <= clean.length(); i++) termSet.add(clean.substring(i, i + n));
        }
        java.util.List<String> terms = new ArrayList<>();
        for (String t : termSet) {
            if (t.length() < 2) continue;
            terms.add(t);
            if (terms.size() >= 60) break;
        }
        if (terms.isEmpty()) terms.add(q);
        java.util.List<long[]> score = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            String content = all.get(i).content == null ? "" : all.get(i).content;
            int s = 0;
            for (String t : terms) if (content.contains(t)) s += t.length() * t.length();
            if (s > 0) score.add(new long[]{i, s});
        }
        score.sort((a, b) -> Long.compare(b[1], a[1]));
        for (int i = 0; i < score.size() && out.size() < limit; i++) out.add(all.get((int) score.get(i)[0]));
        return out;
    }

    public long insertKnowledgeChunk(String title, String chunk, String source, int chunkIndex, byte[] embedding) {
        return knowledgeStore().insertKnowledgeChunk(title, chunk, source, chunkIndex, embedding);
    }

    public long insertKnowledgeChunk(String title, String chunk, String source, int chunkIndex,
                                     byte[] embedding, long sentAt) {
        return knowledgeStore().insertKnowledgeChunk(title, chunk, source, chunkIndex, embedding, sentAt);
    }

    public int setKnowledgeSentAtByTitle(String title, long sentAt) {
        return knowledgeStore().setKnowledgeSentAtByTitle(title, sentAt);
    }

    public List<KnowledgeItem> listKnowledgeChunks(int limit) {
        return knowledgeStore().listKnowledgeChunks(limit);
    }

    public List<DiaryEntry> listDiaryEntries() { return diaryStore().listDiaryEntries(); }

    public long findDiaryIdByTitle(String title) { return diaryStore().findDiaryIdByTitle(title); }

    public long insertDiaryEntry(String title, String content) {
        return diaryStore().insertDiaryEntry(title, content);
    }

    public int appendDiaryEntry(long id, String extra) { return diaryStore().appendDiaryEntry(id, extra); }

    public String getDiaryContent(long id) { return diaryStore().getDiaryContent(id); }

    public int deleteDiaryEntry(long id) { return diaryStore().deleteDiaryEntry(id); }

    // ================= 网页登录账号记忆（2026-10-18 用户要求）=================

    /** URL → host（拿掉协议、路径、端口、www）。同一站点不同页面共用一个账号。 */
    public static String hostOf(String url) {
        if (url == null) return "";
        String u = url.trim().toLowerCase();
        int i = u.indexOf("://");
        if (i >= 0) u = u.substring(i + 3);
        int s = u.indexOf('/');
        if (s >= 0) u = u.substring(0, s);
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        int c = u.indexOf(':');
        if (c >= 0) u = u.substring(0, c);
        if (u.startsWith("www.")) u = u.substring(4);
        return u;
    }

    /** 某站点保存的登录账号（没有就返回 null）。密码在这里解密。 */
    public WebLogin findWebLoginByHost(String host) { return webLoginStore().findByHost(host); }

    public List<WebLogin> listWebLogins() { return webLoginStore().list(); }

    /** 存/更新某站点的登录账号（同一站点只留最新一条）。密码加密后落库。 */
    public long saveWebLogin(String host, String username, String password) {
        return webLoginStore().save(host, username, password);
    }

    public int bumpWebLoginUse(String host) { return webLoginStore().bumpUse(host); }

    public int deleteWebLogin(long id) { return webLoginStore().delete(id); }

    public int deleteWebLoginByHost(String host) { return webLoginStore().deleteByHost(host); }

    // ================= 我做的网页（2026-10-17 用户需求）=================

    public List<WebLink> listWebLinks() { return webLinkStore.list(); }

    public long findWebLinkByUrl(String url) { return webLinkStore.findByUrl(url); }

    public long insertWebLink(String title, String url) { return webLinkStore.insert(title, url); }

    public int updateWebLink(long id, String title, String url) { return webLinkStore.update(id, title, url); }

    public int deleteWebLink(long id) { return webLinkStore.delete(id); }

    public List<KnowledgeDocMeta> listKnowledgeDocs() { return knowledgeStore().listKnowledgeDocs(); }

    public List<KnowledgeItem> listKnowledgeByTitle(String title) {
        return knowledgeStore().listKnowledgeByTitle(title);
    }

    public List<KnowledgeItem> listKnowledgeWithEmbeddings(int limit) {
        return knowledgeStore().listKnowledgeWithEmbeddings(limit);
    }

    public List<KnowledgeItem> searchKnowledgeLike(String query, int limit) {
        return knowledgeStore().searchKnowledgeLike(query, limit);
    }

    public int countKnowledge() { return knowledgeStore().countKnowledge(); }

    public List<MessageItem> listMessagesWithDocMarker(int limit) {
        return knowledgeStore().listMessagesWithDocMarker(limit);
    }

    public int countKnowledgeTitles() { return knowledgeStore().countKnowledgeTitles(); }

    public void deleteKnowledgeByTitle(String title) { knowledgeStore().deleteKnowledgeByTitle(title); }

    public void clearKnowledge() { knowledgeStore().clearKnowledge(); }

    


















































































































































    
    public void insertPhoneEvent(long ts, String app, String kind, String detail) {
        phoneStore().insertPhoneEvent(ts, app, kind, detail);
    }

    public void prunePhoneEvents(int keep) { phoneStore().prunePhoneEvents(keep); }

    public List<PhoneEvent> listRecentPhoneEvents(int limit) {
        return phoneStore().listRecentPhoneEvents(limit);
    }

    public int[] countPhoneEventsToday() { return phoneStore().countPhoneEventsToday(); }

    public void clearPhoneEvents() { phoneStore().clearPhoneEvents(); }

    public int countPhoneEvents() { return phoneStore().countPhoneEvents(); }

    public void upsertPhoneBucket(long bucketTs, String app, long fgMs, long sw, long cl, long sc) {
        phoneStore().upsertPhoneBucket(bucketTs, app, fgMs, sw, cl, sc);
    }

    public void insertPhoneSnapshot(long bucketTs, int battery, int charging, String foreground,
                                    Double lat, Double lon, String place) {
        phoneStore().insertPhoneSnapshot(bucketTs, battery, charging, foreground, lat, lon, place);
    }

    public String latestPhonePlace() { return phoneStore().latestPhonePlace(); }

    public double[] latestPhoneCoords() { return phoneStore().latestPhoneCoords(); }

    public List<PhoneBucketCell> listPhoneBuckets(long fromTs, long toTs, int limit) {
        return phoneStore().listPhoneBuckets(fromTs, toTs, limit);
    }

    public List<PhoneBucketCell> aggregatePhoneBuckets(long fromTs, long toTs, long chunkMs,
                                                       String appFilter, int limit) {
        return phoneStore().aggregatePhoneBuckets(fromTs, toTs, chunkMs, appFilter, limit);
    }

    public List<PhoneAppTotal> phoneAppTotals(long fromTs, long toTs, String appFilter) {
        return phoneStore().phoneAppTotals(fromTs, toTs, appFilter);
    }

    public List<PhoneSnapshot> listPhoneSnapshots(long fromTs, long toTs, int limit) {
        return phoneStore().listPhoneSnapshots(fromTs, toTs, limit);
    }

    public void insertPhoneCall(long ts, String name, String number, int type, long dur) {
        phoneStore().insertPhoneCall(ts, name, number, type, dur);
    }

    public List<PhoneCall> listPhoneCalls(long fromTs, int limit) {
        return phoneStore().listPhoneCalls(fromTs, limit);
    }

    public void rollupAndPrunePhone(long bucketsKeepMs, long daysKeepMs, long callsKeepMs,
                                    long notifKeepMs, int keepEvents, int notifMaxRows) {
        phoneStore().rollupAndPrunePhone(bucketsKeepMs, daysKeepMs, callsKeepMs,
                notifKeepMs, keepEvents, notifMaxRows);
    }

    public int countPhoneAwarenessRows() { return phoneStore().countPhoneAwarenessRows(); }

    public void clearPhoneAwareness() { phoneStore().clearPhoneAwareness(); }

    public void insertPhoneNotification(long ts, String app, String title, String text,
                                        String category, boolean ongoing) {
        phoneStore().insertPhoneNotification(ts, app, title, text, category, ongoing);
    }

    public List<PhoneNotification> listPhoneNotifications(long fromTs, int limit) {
        return phoneStore().listPhoneNotifications(fromTs, limit);
    }

    public void prunePhoneNotifications(int keep) { phoneStore().prunePhoneNotifications(keep); }















    
















    






    








    






























    










    static String optionsToJson(List<String> options) {        org.json.JSONArray arr = new org.json.JSONArray();
        if (options != null) for (String o : options) if (o != null && !o.trim().isEmpty()) arr.put(o.trim());
        return arr.toString();
    }

    static List<String> optionsFromJson(String json) {
        List<String> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            org.json.JSONArray arr = new org.json.JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "");
                if (!s.trim().isEmpty()) out.add(s.trim());
            }
        } catch (Exception ignored) { }
        return out;
    }



    static final int MAX_QUESTION_CHARS = 400;
















    














    
















    










    










    
    
    
    
    
    public long insertScheduledTask(String title, String prompt, int scheduleType, long timeMillis,
                                    int dayOfWeek, long conversationStart, boolean onlyIfImportant, boolean notify) {
        return scheduledTaskStore().insert(title, prompt, scheduleType, timeMillis,
                dayOfWeek, conversationStart, onlyIfImportant, notify);
    }

    public List<ScheduledTask> listScheduledTasks(boolean onlyEnabled) {
        return scheduledTaskStore().list(onlyEnabled);
    }

    public ScheduledTask getScheduledTask(long id) { return scheduledTaskStore().get(id); }

    public void updateScheduledTask(ScheduledTask t) { scheduledTaskStore().update(t); }

    public void setScheduledTaskEnabled(long id, boolean enabled) {
        scheduledTaskStore().setEnabled(id, enabled);
    }

    public void deleteScheduledTask(long id) { scheduledTaskStore().delete(id); }

    public void markScheduledTaskRun(long id, boolean success) {
        scheduledTaskStore().markRun(id, success);
    }

    
    // ============================================================
    // 感知树（v59，2026-10-13 用户需求）
    // 一棵任意深度的标题树（知识图谱/思维导图骨架）：节点带标题+内容。
    // 删除不落库就是删：整棵子树快照进 perception_archive（防删错可找回）；
    // 归档行只有用户在界面上手动删，助手侧没有这个分支。
    // ============================================================

    
        private GmInquiry cursorToInquiry(Cursor c) {
        return gmQaStore().cursorToInquiry(c);
    }
    private String inquiryItemsToJson(List<GmInquiryItem> items) {
        return gmQaStore().inquiryItemsToJson(items);
    }
    private List<GmInquiryItem> inquiryItemsFromJson(String json) {
        return gmQaStore().inquiryItemsFromJson(json);
    }
        public static boolean normalizeRepeat(GmAdminConfig cfg) {
        return GmAdminStore.normalizeRepeat(cfg);
    }
    private static ContentValues cfgValues(GmAdminConfig cfg) {
        return GmAdminStore.cfgValues(cfg);
    }
        private GmAdminMessage cursorToAdminMsg(Cursor c) {
        return gmAdminStore().cursorToAdminMsg(c);
    }
        private GmAdminProposal cursorToProposal(Cursor c) {
        return gmAdminStore().cursorToProposal(c);
    }
        private GmFeedback cursorToGmFeedback(Cursor c) {
        return gmAdminStore().cursorToGmFeedback(c);
    }
        private List<GmInquiryItem> queryPendingQuestions(long roomId, String where, String[] args) {
        return gmAdminStore().queryPendingQuestions(roomId, where, args);
    }
            private List<GmQaPair> queryGmQaArchive(String sql, String[] args) {
        return gmQaStore().queryGmQaArchive(sql, args);
    }
    public static boolean isGmSpeech(String kind) {
        return GmMessageStore.isGmSpeech(kind);
    }

    public long insertPerceptionNode(long parentId, String title, String content) {
        return perceptionTreeStore().insertNode(parentId, title, content);
    }

    public List<PerceptionNode> listPerceptionNodes() { return perceptionTreeStore().listNodes(); }

    public PerceptionNode getPerceptionNode(long id) { return perceptionTreeStore().getNode(id); }

    public void updatePerceptionNode(long id, String title, String content) {
        perceptionTreeStore().updateNode(id, title, content);
    }

    public void deletePerceptionNode(long id) { perceptionTreeStore().deleteNode(id); }

    public long insertPerceptionArchive(long nodeId, long parentId, String path, String title,
                                        String content, String subtreeJson) {
        return perceptionTreeStore().insertArchive(nodeId, parentId, path, title, content, subtreeJson);
    }

    public List<PerceptionArchiveItem> listPerceptionArchive(int limit) {
        return perceptionTreeStore().listArchive(limit);
    }

    /** offset 用于"载入更早"：归档无上限，界面一次渲染不完，要能往后翻。 */
    public List<PerceptionArchiveItem> listPerceptionArchive(int limit, int offset) {
        return perceptionTreeStore().listArchive(limit, offset);
    }

    public PerceptionArchiveItem getPerceptionArchive(long id) {
        return perceptionTreeStore().getArchive(id);
    }

    public int countPerceptionArchive() { return perceptionTreeStore().countArchive(); }

    /** 只有用户界面上的手动删除（二次确认后）会调它；助手侧没有这条路径。 */
    public void deletePerceptionArchiveRow(long id) { perceptionTreeStore().deleteArchiveRow(id); }
}
