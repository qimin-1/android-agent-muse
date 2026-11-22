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

public class AppDatabase extends SQLiteOpenHelper {

    public static class MessageItem {
        public long id;
        public String role;
        public String content;
        public String audioPath;
        public String note;

        public String model;

        public int totalTokens;
        public long createdAt;

        /** 0 = 普通聊天；1 = 电脑端任务卡（content 存 requestId，不喂给手机模型）。 */
        public int kind;
        public String taskId;

        public MessageItem(long id, String role, String content, String audioPath, long createdAt) {
            this.id = id;
            this.role = role;
            this.content = content;
            this.audioPath = audioPath;
            this.note = null;
            this.model = null;
            this.totalTokens = 0;
            this.createdAt = createdAt;
        }
    }

    public static final int MSG_KIND_NORMAL = 0;
    public static final int MSG_KIND_DSH_TASK = 1;

    public static class DshTask {
        public String requestId;
        public String dshTaskId;
        public String sessionId;
        public long conversationId;
        public String title;
        public String prompt;
        public String status;
        public String result;
        public String error;
        public long createdAt;
        public long updatedAt;
    }

    public static class DshBinding {
        public long conversationId;
        public String sessionId;
        public String title;
        public long createdAt;
        public long updatedAt;
    }

    public static class MemoryItem {
        public long id;
        public String content;
        public String category;
        public boolean pinned;
        public long createdAt;
        public long lastUsedAt;
        public int useCount;
        public byte[] embedding;
        public double importance;

        public String store;

        public MemoryItem(long id, String content, String category, boolean pinned, long createdAt,
                          long lastUsedAt, int useCount, byte[] embedding, double importance) {
            this(id, content, category, pinned, createdAt, lastUsedAt, useCount, embedding, importance, null);
        }

        public MemoryItem(long id, String content, String category, boolean pinned, long createdAt,
                          long lastUsedAt, int useCount, byte[] embedding, double importance, String store) {
            this.id = id;
            this.content = content;
            this.category = category;
            this.pinned = pinned;
            this.createdAt = createdAt;
            this.lastUsedAt = lastUsedAt;
            this.useCount = useCount;
            this.embedding = embedding;
            this.importance = importance;
            this.store = store;
        }
    }

    public static class EntityItem {
        public long id;
        public String name;
        public String type;
        public String attributes;
        public long createdAt;
        public long lastUsedAt;
        public int useCount;

        public EntityItem(long id, String name, String type, String attributes, long createdAt, long lastUsedAt, int useCount) {
            this.id = id;
            this.name = name;
            this.type = type;
            this.attributes = attributes;
            this.createdAt = createdAt;
            this.lastUsedAt = lastUsedAt;
            this.useCount = useCount;
        }
    }

    public static class KnowledgeItem {
        public long id;
        public String title;
        public String chunk;
        public String source;
        public int chunkIndex;
        public byte[] embedding;
        public long createdAt;

        public KnowledgeItem(long id, String title, String chunk, String source, int chunkIndex, byte[] embedding, long createdAt) {
            this.id = id;
            this.title = title;
            this.chunk = chunk;
            this.source = source;
            this.chunkIndex = chunkIndex;
            this.embedding = embedding;
            this.createdAt = createdAt;
        }
    }

    private static final String DB_NAME = "voice_companion.db";

    private static final int DB_VERSION = 64;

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

    private WebLoginStore webLoginStore() {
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

    private PhoneStore phoneStore() {
        if (phoneStore == null) phoneStore = new PhoneStore(this);
        return phoneStore;
    }

    private DshTaskStore dshTaskStore() {
        if (dshTaskStore == null) dshTaskStore = new DshTaskStore(this);
        return dshTaskStore;
    }

    private MessageStore messageStore() {
        if (messageStore == null) messageStore = new MessageStore(this);
        return messageStore;
    }

    private MemoryStore memoryStore() {
        if (memoryStore == null) memoryStore = new MemoryStore(this);
        return memoryStore;
    }

    private KnowledgeStore knowledgeStore() {
        if (knowledgeStore == null) knowledgeStore = new KnowledgeStore(this);
        return knowledgeStore;
    }

    private DiaryStore diaryStore() {
        if (diaryStore == null) diaryStore = new DiaryStore(this);
        return diaryStore;
    }

    private PerceptionTreeStore perceptionTreeStore() {
        if (perceptionTreeStore == null) perceptionTreeStore = new PerceptionTreeStore(this);
        return perceptionTreeStore;
    }

    private GmAdminStore gmAdminStore() {
        if (gmAdminStore == null) gmAdminStore = new GmAdminStore(this);
        return gmAdminStore;
    }

    private GmQaStore gmQaStore() {
        if (gmQaStore == null) gmQaStore = new GmQaStore(this);
        return gmQaStore;
    }

    private GmRoomStore gmRoomStore() {
        if (gmRoomStore == null) gmRoomStore = new GmRoomStore(this);
        return gmRoomStore;
    }

    private GmMemberStore gmMemberStore() {
        if (gmMemberStore == null) gmMemberStore = new GmMemberStore(this);
        return gmMemberStore;
    }

    private GmProviderStore gmProviderStore() {
        if (gmProviderStore == null) gmProviderStore = new GmProviderStore(this);
        return gmProviderStore;
    }

    private GmDocStore gmDocStore() {
        if (gmDocStore == null) gmDocStore = new GmDocStore(this);
        return gmDocStore;
    }

    private GmTemplateStore gmTemplateStore() {
        if (gmTemplateStore == null) gmTemplateStore = new GmTemplateStore(this);
        return gmTemplateStore;
    }

    private GmPoolStore gmPoolStore() {
        if (gmPoolStore == null) gmPoolStore = new GmPoolStore(this);
        return gmPoolStore;
    }

    private GmMessageStore gmMessageStore() {
        if (gmMessageStore == null) gmMessageStore = new GmMessageStore(this);
        return gmMessageStore;
    }

    public AppDatabase(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        this.dbContext = context.getApplicationContext();
    }

    private static volatile int sFtsState = 0;

    boolean ftsReady() {
        int st = sFtsState;
        if (st != 0) return st == 1;
        synchronized (AppDatabase.class) {
            if (sFtsState != 0) return sFtsState == 1;
            boolean ok;
            try {
                Cursor c = getReadableDatabase().rawQuery(
                        "SELECT 1 FROM sqlite_master WHERE type='table' AND name='messages_fts'", null);
                ok = c.moveToFirst();
                c.close();
            } catch (Exception e) {
                ok = false;
            }
            sFtsState = ok ? 1 : 2;
            return ok;
        }
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);

        try { db.enableWriteAheadLogging(); } catch (Exception ignored) {}
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        DbSchema.onCreate(db);
    }

    public static final int MATERIAL_POOL_MAX_ITEMS = 500;

    private android.content.Context dbContext;

    @Override
    public void onDowngrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        android.util.Log.w("VC_DB", "库版本降级 " + oldVersion + " → " + newVersion
                + "：放行（旧代码忽略多余的表/列）");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        DbSchema.onUpgrade(db, oldVersion, newVersion, dbContext);
    }

    void ensureUserDocsTable() {
        DbSchema.createUserDocsTable(getWritableDatabase());
    }

    void ensureTapScriptsTable() {
        DbSchema.createTapScriptsTable(getWritableDatabase());
    }

    public static class TapScript {
        public long id;
        public String label;
        public String packageName;
        public String activityName;
        public String screenHint;
        public double xPercent;
        public double yPercent;
        public int stepIndex;
        public String flowName;
        public String description;
        public long createdAt;
        public int usedCount;
    }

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

    public static class UserDoc {
        public long id;
        public String title;
        public String content;
        public String source;
        public long createdAt;

        public long contentLength;

        public String preview;
    }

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

    public List<MessageItem> listRecentMessagesSince(long sinceId, int limit) {
        return messageStore().listRecentMessagesSince(sinceId, limit);
    }

    public long insertMessage(String role, String content, String audioPath, String model,
                              int totalTokens, long conversationId) {
        return messageStore().insertMessage(role, content, audioPath, model, totalTokens, conversationId);
    }

    public long insertMessage(String role, String content, String audioPath, String model,
                              int totalTokens, long conversationId, boolean asst) {
        return messageStore().insertMessage(role, content, audioPath, model, totalTokens, conversationId, asst);
    }

    public void updateAudioPath(long id, String path) { messageStore().updateAudioPath(id, path); }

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

    public void updateMessageContent(long id, String content) {
        messageStore().updateMessageContent(id, content);
    }

    public List<MessageItem> listMessages(int limit) { return messageStore().listMessages(limit); }

    public List<MessageItem> listRecentMessages(int limit) {
        return messageStore().listRecentMessages(limit);
    }

    public long getMaxMessageId() { return messageStore().getMaxMessageId(); }

    public String getMessageRole(long id) { return messageStore().getMessageRole(id); }

    public List<MessageItem> listMessagesInConversation(long conversationId) {
        return messageStore().listMessagesInConversation(conversationId);
    }

    public List<MessageItem> listMessagesInConversation(long conversationId, boolean assistant) {
        return messageStore().listMessagesInConversation(conversationId, assistant);
    }

    public List<MessageItem> listRecentMessagesInConversation(long conversationId, int limit) {
        return messageStore().listRecentMessagesInConversation(conversationId, limit);
    }

    public List<MessageItem> listMessagesInConversationBefore(long conversationId, long beforeId, int limit) {
        return messageStore().listMessagesInConversationBefore(conversationId, beforeId, limit);
    }

    public int countMessagesInConversationBefore(long conversationId, long beforeId) {
        return messageStore().countMessagesInConversationBefore(conversationId, beforeId);
    }

    public long lastUserMessageIdInConversation(long conversationId) {
        return messageStore().lastUserMessageIdInConversation(conversationId);
    }

    public static class ConversationSummary {
        public long conversationId;
        public int count;
        public String preview = "";
        /** 该会话**第一条**消息的时间。列表显示它、也按它排序 —— 两处必须同一个口径，
         *  否则跨天会话会出现"显示 10-12、却排在 10-13 前面"这种看起来没排好的列表。 */
        public long firstCreatedAt;
        public String note;
    }

    public List<ConversationSummary> listConversations() { return messageStore().listConversations(); }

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

    public int countMessagesWithoutConversation() {
        return messageStore().countMessagesWithoutConversation();
    }

    public java.util.Map<Long, MemoryItem> getMemoriesByIds(java.util.Collection<Long> ids) {
        return memoryStore().getMemoriesByIds(ids);
    }

    public long insertMemory(String content, String category) {
        return memoryStore().insertMemory(content, category);
    }

    public long insertMemory(String content, String category, byte[] embedding, double importance) {
        return memoryStore().insertMemory(content, category, embedding, importance);
    }

    public long insertMemory(String content, String category, byte[] embedding, double importance, String store) {
        return memoryStore().insertMemory(content, category, embedding, importance, store);
    }

    public void updateMemoryEmbedding(long id, byte[] embedding) {
        memoryStore().updateMemoryEmbedding(id, embedding);
    }

    public List<MemoryItem> listMemoriesWithoutEmbedding(int limit) {
        return memoryStore().listMemoriesWithoutEmbedding(limit);
    }

    public int countMemoriesWithoutEmbedding() { return memoryStore().countMemoriesWithoutEmbedding(); }

    public List<MemoryItem> listMemories(String query, boolean pinnedOnly, int limit) {
        return memoryStore().listMemories(query, pinnedOnly, limit);
    }

    public int migrateUserDimToLongTerm() { return memoryStore().migrateUserDimToLongTerm(); }

    public int migrateSelfDim() { return memoryStore().migrateSelfDim(); }

    public int migrateMisstoredSelfMemories() { return memoryStore().migrateMisstoredSelfMemories(); }

    public List<MemoryItem> listMemoriesFiltered(String query, boolean pinnedOnly, String store, int limit) {
        return memoryStore().listMemoriesFiltered(query, pinnedOnly, store, limit);
    }

    public List<MemoryItem> listMemoriesFiltered(String query, boolean pinnedOnly, String store,
                                                 int limit, boolean assistantOnly) {
        return memoryStore().listMemoriesFiltered(query, pinnedOnly, store, limit, assistantOnly);
    }

    public List<MemoryItem> listMemoriesFiltered(String query, boolean pinnedOnly, String store,
                                                 String category, int limit, boolean assistantOnly) {
        return memoryStore().listMemoriesFiltered(query, pinnedOnly, store, category, limit, assistantOnly);
    }

    public List<MemoryItem> listAllMemoriesWithEmbeddings(int limit) {
        return memoryStore().listAllMemoriesWithEmbeddings(limit);
    }

    public List<MemoryItem> listAllMemoriesWithEmbeddings(int limit, boolean assistantOnly) {
        return memoryStore().listAllMemoriesWithEmbeddings(limit, assistantOnly);
    }

    public MemoryItem getMemory(long id) { return memoryStore().getMemory(id); }

    public void touchMemory(long id) { memoryStore().touchMemory(id); }

    public List<MemoryItem> listOldestMemories(int count) { return memoryStore().listOldestMemories(count); }

    public int countMemories() { return memoryStore().countMemories(); }

    public void togglePin(long id, boolean pinned) { memoryStore().togglePin(id, pinned); }

    public void deleteMemory(long id) { memoryStore().deleteMemory(id); }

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

    public long upsertEntity(String name, String type, String attributes) {
        return memoryStore().upsertEntity(name, type, attributes);
    }

    public List<EntityItem> listEntities(int limit) { return memoryStore().listEntities(limit); }

    public void touchEntity(long id) { memoryStore().touchEntity(id); }

    public List<MemoryItem> listMemoriesByStore(String store) {
        return memoryStore().listMemoriesByStore(store);
    }

    public void setMemoryArchived(long id, boolean archived) {
        memoryStore().setMemoryArchived(id, archived);
    }

    public void reassignMemoryStore(long id, String store, String category) {
        memoryStore().reassignMemoryStore(id, store, category);
    }

    public int restoreRecentlyArchived(long newerThanMs) {
        return memoryStore().restoreRecentlyArchived(newerThanMs);
    }

    public List<MemoryItem> listArchivedMemories(int limit) {
        return memoryStore().listArchivedMemories(limit);
    }

    public List<MemoryItem> listArchivedMemories(int limit, boolean assistantOnly) {
        return memoryStore().listArchivedMemories(limit, assistantOnly);
    }

    public int countArchivedMemories() { return memoryStore().countArchivedMemories(); }

    public int countArchivedMemories(boolean assistantOnly) {
        return memoryStore().countArchivedMemories(assistantOnly);
    }

    public List<MemoryItem> findArchiveCandidates(long olderThanMs, int minUseCount, int limit) {
        return memoryStore().findArchiveCandidates(olderThanMs, minUseCount, limit);
    }

    public List<MemoryItem> findArchiveCandidates(long olderThanMs, int minUseCount, int limit,
                                                  boolean assistantOnly) {
        return memoryStore().findArchiveCandidates(olderThanMs, minUseCount, limit, assistantOnly);
    }

    public long insertMemoryStore(String content, String category, String store) {
        return memoryStore().insertMemoryStore(content, category, store);
    }

    public List<Long> findMemoryIdsBySubstring(String store, String sub) {
        return memoryStore().findMemoryIdsBySubstring(store, sub);
    }

    public void updateMemoryContent(long id, String content) {
        memoryStore().updateMemoryContent(id, content);
    }

    public List<MessageItem> searchMessages(String query, int limit) {
        return messageStore().searchMessages(query, limit);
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

    public static class DiaryEntry {
        public long id;
        public String title;
        public long createdAt;
        public long updatedAt;
        /** 正文字数。 */
        public int chars;
        /** 列表里给人瞥一眼的开头。 */
        public String preview;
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

    /** 一条网页登录记录（密码已解密，只给界面用；库里的 password 是 SecretBox 密文）。 */
    public static class WebLogin {
        public long id;
        public String host;
        public String username;
        public String password;
        public long createdAt;
        public int useCount;
    }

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

    /** 一条网页快捷入口。 */
    public static class WebLink {
        public long id;
        public String title;
        public String url;
        public long createdAt;
    }

    public List<WebLink> listWebLinks() { return webLinkStore.list(); }

    public long findWebLinkByUrl(String url) { return webLinkStore.findByUrl(url); }

    public long insertWebLink(String title, String url) { return webLinkStore.insert(title, url); }

    public int updateWebLink(long id, String title, String url) { return webLinkStore.update(id, title, url); }

    public int deleteWebLink(long id) { return webLinkStore.delete(id); }

    /** 一份文档在列表里需要的元信息：标题 + 块数 + 最早入库时间。 */
    public static class KnowledgeDocMeta {
        public String title;
        public int chunks;
        public long createdAt;
        /** 用户发送这份文档的时间；0 表示当时没记（显示时退回 createdAt）。 */
        public long sentAt;
    }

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

    public static class GmRoom {
        public long id;
        public String title;
        public int contextLimit;
        public int maxOutputTokens;
        public int maxTotalMsgs;
        public int speakIntervalSec;
        public long blockedUntil;
        public String globalPrompt;
        public boolean started;

        public boolean goalMode;

        public String goalText;

        public String exportState = "idle";

        public String exportNote;

        public int lastRound;

        public long lastMemberId;

        public int speakIntervalMaxSec;

        public boolean noInterval;

        public int langMode;
        public long createdAt;
    }

    public static class GmMember {
        public long id;
        public long roomId;
        public String name;
        public String avatar;
        public String roleDesc;
        public String prompt;
        public String model;
        public String baseUrl;
        public String apiKey;
        public boolean canSearch;
        public int maxMsgs;
        public int usedMsgs;
        public long usedTokens;
        public long lastSpokeAt;
        public boolean injected;
        public int thinkLevel = 2;
        public boolean active = true;
        public boolean isDefault;
        public int phase = 0;

        public int sortOrder = 0;

        public boolean manualStandby;

        public int confirmedRound = 0;
        public long createdAt;
    }

    public static class GmMessage {
        public long id;
        public long roomId;
        public long memberId;
        public String speaker;
        public String avatar;
        public String content;
        public boolean isThought;
        public String kind;
        public int tokens;

        public int promptTokens;

        public int completionTokens;

        public long genMs;
        public long durationMs;
        public long createdAt;

        public boolean collapsed = true;

        public int seq;

    }



















































































































































    public static final class PhoneEvent {
        public long ts;
        public String app;
        public String kind;
        public String detail;
    }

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

    public static final class PhoneBucketCell {
        public long bucketTs;
        public String app;
        public long fgMs;
        public int switches;
        public int clicks;
        public int scrolls;
    }

    public static final class PhoneAppTotal {
        public String app;
        public long fgMs;
        public int switches;
        public int clicks;
        public int scrolls;
    }

    public static final class PhoneSnapshot {
        public long ts;
        public int battery;
        public int charging;
        public String foreground;
        public double lat;
        public double lon;
        public String place;
    }

    public static final class PhoneCall {
        public long ts;
        public String name;
        public String number;
        public int type;
        public long dur;
    }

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

    public static final class PhoneNotification {
        public long ts;
        public String app;
        public String title;
        public String text;
        public String category;
        public boolean ongoing;
    }

    public void insertPhoneNotification(long ts, String app, String title, String text,
                                        String category, boolean ongoing) {
        phoneStore().insertPhoneNotification(ts, app, title, text, category, ongoing);
    }

    public List<PhoneNotification> listPhoneNotifications(long fromTs, int limit) {
        return phoneStore().listPhoneNotifications(fromTs, limit);
    }

    public void prunePhoneNotifications(int keep) { phoneStore().prunePhoneNotifications(keep); }















    public static class GmInquiryItem {
        public String asker;
        public String question;
        public String answer;

        public List<String> options = new ArrayList<>();

        public boolean multi = false;

        public String clarifyLog = "";
        public GmInquiryItem() { }
        public GmInquiryItem(String asker, String question) {
            this.asker = asker;
            this.question = question;
        }
        public GmInquiryItem(String asker, String question, List<String> options, boolean multi) {
            this.asker = asker;
            this.question = question;
            if (options != null) this.options = options;
            this.multi = multi;
        }
        public boolean hasOptions() { return this.options != null && !this.options.isEmpty(); }
    }

    public static class GmInquiry {
        public long id;
        public long roomId;
        public String title;
        public List<GmInquiryItem> items = new ArrayList<>();
        public String status = "pending";
        public long createdAt;
    }

















    void ensureGmPendingQuestionsTable() {
        try {
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_pending_questions ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "room_id INTEGER NOT NULL,"
                    + "member_id INTEGER NOT NULL,"
                    + "asker TEXT,"
                    + "question TEXT,"
                    + "options TEXT,"
                    + "multi INTEGER DEFAULT 0,"
                    + "status TEXT DEFAULT 'pending',"
                    + "created_at INTEGER NOT NULL)");
            getWritableDatabase().execSQL("CREATE INDEX IF NOT EXISTS idx_gm_pq_room ON gm_pending_questions(room_id, status)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "ensureGmPendingQuestionsTable 失败: " + e.getMessage());
        }
    }

    void ensureGmFeedbackTable() {
        try {
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_feedback ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "room_id INTEGER NOT NULL,"
                    + "member_id INTEGER NOT NULL,"
                    + "author TEXT,"
                    + "avatar TEXT,"
                    + "category TEXT DEFAULT 'issue',"
                    + "title TEXT,"
                    + "detail TEXT,"
                    + "context TEXT,"
                    + "status TEXT DEFAULT 'unread',"
                    + "created_at INTEGER NOT NULL)");
            getWritableDatabase().execSQL("CREATE INDEX IF NOT EXISTS idx_gm_fb_room ON gm_feedback(room_id, status)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "ensureGmFeedbackTable 失败: " + e.getMessage());
        }
    }

    public static class GmAdminMessage {
        public long id;
        public long roomId;
        public String role;
        public String content;
        public String reasoning;

        public String toolLog;
        public long createdAt;
    }

    public static class GmAdminProposal {
        public long id;
        public long roomId;
        public String kind;
        public String payload;
        public String summary;
        public String status;
        public long createdAt;
    }

    void ensureAdminTables() {
        try {

            try { getWritableDatabase().execSQL("ALTER TABLE gm_members ADD COLUMN sort_order INTEGER DEFAULT 0"); } catch (Exception ignored) { }
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_admin_messages ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, room_id INTEGER NOT NULL,"
                    + "role TEXT, content TEXT, reasoning TEXT,"

                    + "read_by_user INTEGER DEFAULT 0, created_at INTEGER NOT NULL)");
            try { getWritableDatabase().execSQL("ALTER TABLE gm_admin_messages ADD COLUMN read_by_user INTEGER DEFAULT 0"); } catch (Exception ignored) { }

            try { getWritableDatabase().execSQL("ALTER TABLE gm_admin_messages ADD COLUMN tool_log TEXT"); } catch (Exception ignored) { }
            getWritableDatabase().execSQL("CREATE INDEX IF NOT EXISTS idx_gm_admin_room ON gm_admin_messages(room_id, id)");
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_admin_proposals ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, room_id INTEGER NOT NULL,"
                    + "kind TEXT, payload TEXT, summary TEXT,"
                    + "status TEXT DEFAULT 'pending', created_at INTEGER NOT NULL)");
            getWritableDatabase().execSQL("CREATE INDEX IF NOT EXISTS idx_gm_ap_room ON gm_admin_proposals(room_id, status)");
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_admin_config ("
                    + "room_id INTEGER PRIMARY KEY, base_url TEXT, api_key TEXT, model TEXT,"
                    + "context_limit INTEGER DEFAULT 0, think_level INTEGER DEFAULT -1,"

                    + "repeat_min_chars INTEGER DEFAULT 3000,"
                    + "repeat_len INTEGER DEFAULT 500,"
                    + "repeat_window INTEGER DEFAULT 2000,"
                    + "repeat_max INTEGER DEFAULT 3,"
                    + "tool_max_iter INTEGER DEFAULT 37,"
                    + "repeat_retry INTEGER DEFAULT 3)");

            for (String col : new String[]{
                    "repeat_min_chars INTEGER DEFAULT 3000",
                    "repeat_len INTEGER DEFAULT 500",
                    "repeat_window INTEGER DEFAULT 2000",
                    "repeat_max INTEGER DEFAULT 3",
                    "tool_max_iter INTEGER DEFAULT 37",
                    "repeat_retry INTEGER DEFAULT 3"}) {
                try { getWritableDatabase().execSQL("ALTER TABLE gm_admin_config ADD COLUMN " + col); }
                catch (Exception ignored) { }
            }

            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_anomalies ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, room_id INTEGER NOT NULL,"
                    + "round INTEGER DEFAULT 0, member_id INTEGER DEFAULT 0, member_name TEXT,"
                    + "kind TEXT, detail TEXT, sample TEXT, created_at INTEGER NOT NULL)");
            getWritableDatabase().execSQL(
                    "CREATE INDEX IF NOT EXISTS idx_gm_anomaly_room ON gm_anomalies(room_id, id)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "ensureAdminTables 失败: " + e.getMessage());
        }
    }







    public static class GmAdminConfig {
        public long roomId;
        public String baseUrl = "";
        public String apiKey = "";
        public String model = "";
        public int contextLimit = 0;
        public int thinkLevel = -1;

        public int repeatMinChars = 3000;

        public int repeatLen = 500;

        public int repeatWindow = 2000;

        public int repeatMax = 3;

        public int toolMaxIter = 37;

        public int repeatRetry = 3;
    }









    public static class GmAnomaly {
        public long id;
        public long roomId;
        public int round;
        public long memberId;
        public String memberName;
        public String kind;
        public String detail;
        public String sample;
        public long createdAt;
    }































    public static class GmFeedback {        public long id;
        public long roomId;
        public long memberId;
        public String author;
        public String avatar;
        public String category;
        public String title;
        public String detail;
        public String context;
        public String status;
        public long createdAt;
    }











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
















    public static class GmBasicInfo {
        public long id;
        public String title;
        public String content;
        public String category;
        public int sortOrder;
        public long createdAt;
        public long updatedAt;
    }















    public static class GmQaPair {
        public long id;
        public long roomId;
        public String roomTitle;
        public String roomGoal;
        public String asker;
        public String question;
        public String answer;
        public boolean answered;
        public long createdAt;
        public long answeredAt;
    }

















    public static class GmQaRoomBrief {
        public long roomId;
        public String roomTitle;
        public String roomGoal;
        public int pairCount;
        public int answeredCount;
        public long lastAt;
    }











    public static class GmCitation {
        public long id;
        public long roomId;
        public String memberName;
        public long demandRoomId;
        public String demandTitle;
        public String demandGoal;
        public long qaArchiveId;
        public String asker;
        public String question;
        public String answer;
        public long createdAt;
        public boolean isRead;
    }











    public static class GmAgentMemory {
        public String content = "";

        public boolean dropRaw = false;
    }

    public GmAgentMemory getGmAgentMemory(long roomId, long memberId) {
        return gmPoolStore().getGmAgentMemory(roomId, memberId);
    }

    public boolean setGmAgentMemory(long roomId, long memberId, String content, boolean dropRaw) {
        return gmPoolStore().setGmAgentMemory(roomId, memberId, content, dropRaw);
    }

    public static class GmPoolItem {
        public long id;
        public long roomId;
        public String owner;
        public String sourceTag;
        public String content;
        public long contentLen;
        public int tokens;
        public long createdAt;
    }

    public long insertGmPoolItem(long roomId, String owner, String sourceTag, String content) {
        return gmPoolStore().insertGmPoolItem(roomId, owner, sourceTag, content);
    }

    public long[] poolStats(long roomId) {
        return gmPoolStore().poolStats(roomId);
    }

    public List<GmPoolItem> searchGmPool(long roomId, String keyword, int limit) {
        return gmPoolStore().searchGmPool(roomId, keyword, limit);
    }

    public String fetchGmPoolContent(long roomId, long id, int offsetChars, int maxChars) {
        return gmPoolStore().fetchGmPoolContent(roomId, id, offsetChars, maxChars);
    }

    public long gmPoolContentLen(long roomId, long id) {
        return gmPoolStore().gmPoolContentLen(roomId, id);
    }

    public static class ScheduledTask {
        public long id;
        public String title;
        public String prompt;
        public int scheduleType;
        public long timeMillis;
        public int dayOfWeek;
        public long conversationStart;
        public boolean enabled;
        public long lastRunAt;
        public int runCount;
        public int failCount;
        public boolean onlyIfImportant;
        public boolean notify;

        public String model = "";
        public String baseUrl = "";
        public String apiKey = "";
        public int thinkLevel = -1;
        public long createdAt;
    }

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

    void ensureScheduledTasksTable() {
        try { DbSchema.createScheduledTasksTable(getWritableDatabase()); } catch (Exception ignored) { }
    }

    public static class GmDoc {
        public long id;
        public long roomId;
        public String title;

        public String content;
        public String modelName;
        public long createdAt;

        public long contentLength;
    }

    public static class GmDocGroup {
        public long roomId;
        public String roomTitle;
        public java.util.List<GmDoc> docs = new java.util.ArrayList<>();
    }

    public long insertGmDoc(long roomId, String title, String content, String modelName) {
        return gmDocStore().insert(roomId, title, content, modelName);
    }

    public java.util.List<GmDocGroup> listAllGmDocsGrouped() {
        return gmDocStore().listAllGrouped();
    }

    public java.util.List<GmDoc> listGmDocs(long roomId) {
        return gmDocStore().list(roomId);
    }

    public GmDoc getGmDoc(long id) {
        return gmDocStore().get(id);
    }

    public String getGmDocContent(long id) {
        return gmDocStore().getContent(id);
    }

    public String getGmDocPreview(long id, int maxChars) {
        return gmDocStore().getPreview(id, maxChars);
    }

    public void deleteGmDoc(long id) {
        gmDocStore().delete(id);
    }

    public static class GmProvider {
        public long id;
        public String name;
        public String baseUrl;
        public String apiKey;
        public String models;
        public long createdAt;
        public List<String> modelList() {
            List<String> out = new ArrayList<>();
            if (models == null) return out;
            for (String s : models.split("\n")) {
                String t = s.trim();
                if (!t.isEmpty()) out.add(t);
            }
            return out;
        }
    }

    public long insertGmProvider(String name, String baseUrl, String apiKey, String models) {
        return gmProviderStore().insert(name, baseUrl, apiKey, models);
    }

    public void updateGmProvider(GmProvider p) {
        gmProviderStore().update(p);
    }

    public void deleteGmProvider(long id) {
        gmProviderStore().delete(id);
    }

    public List<GmProvider> listGmProviders() {
        return gmProviderStore().list();
    }

    public static class GmCustomTemplate {
        public long id;
        public String title;
        public String avatar;
        public String membersJson;
        public String roomPrompt;
        public long createdAt;
    }

    public long insertCustomTemplate(String title, String avatar, String membersJson, String roomPrompt) {
        return gmTemplateStore().insert(title, avatar, membersJson, roomPrompt);
    }

    public List<GmCustomTemplate> listCustomTemplates() {
        return gmTemplateStore().list();
    }

    public void deleteCustomTemplate(long id) {
        gmTemplateStore().delete(id);
    }

    // ============================================================
    // 感知树（v59，2026-10-13 用户需求）
    // 一棵任意深度的标题树（知识图谱/思维导图骨架）：节点带标题+内容。
    // 删除不落库就是删：整棵子树快照进 perception_archive（防删错可找回）；
    // 归档行只有用户在界面上手动删，助手侧没有这个分支。
    // ============================================================

    public static class PerceptionNode {
        public long id;
        public long parentId;
        public String title;
        public String content;
        public long createdAt;
        public long updatedAt;
    }

    public static class PerceptionArchiveItem {
        public long id;
        public long nodeId;
        public long parentId;
        public String path;
        public String title;
        public String content;
        public String subtreeJson;
        public long deletedAt;
    }

    public long insertGmInquiry(long roomId, String title, List<GmInquiryItem> items) {
        return gmQaStore().insertGmInquiry(roomId, title, items);
    }
    public GmInquiry latestGmInquiry(long roomId) {
        return gmQaStore().latestGmInquiry(roomId);
    }
    public GmInquiry getGmInquiry(long id) {
        return gmQaStore().getGmInquiry(id);
    }
    public List<GmInquiry> listGmInquiries(long roomId) {
        return gmQaStore().listGmInquiries(roomId);
    }
    public void updateGmInquiryAnswers(long inquiryId, List<GmInquiryItem> items, String status) {
        gmQaStore().updateGmInquiryAnswers(inquiryId, items, status);
    }
    private GmInquiry cursorToInquiry(Cursor c) {
        return gmQaStore().cursorToInquiry(c);
    }
    private String inquiryItemsToJson(List<GmInquiryItem> items) {
        return gmQaStore().inquiryItemsToJson(items);
    }
    private List<GmInquiryItem> inquiryItemsFromJson(String json) {
        return gmQaStore().inquiryItemsFromJson(json);
    }
    public long insertGmAdminMessage(long roomId, String role, String content, String reasoning) {
        return gmAdminStore().insertGmAdminMessage(roomId, role, content, reasoning);
    }
    public long insertGmAdminMessage(long roomId, String role, String content, String reasoning, boolean unread) {
        return gmAdminStore().insertGmAdminMessage(roomId, role, content, reasoning, unread);
    }
    public long insertGmAdminMessage(long roomId, String role, String content, String reasoning, boolean unread, String toolLog) {
        return gmAdminStore().insertGmAdminMessage(roomId, role, content, reasoning, unread, toolLog);
    }
    public GmAdminConfig getGmAdminConfig(long roomId) {
        return gmAdminStore().getGmAdminConfig(roomId);
    }
    public static boolean normalizeRepeat(GmAdminConfig cfg) {
        return GmAdminStore.normalizeRepeat(cfg);
    }
    private static ContentValues cfgValues(GmAdminConfig cfg) {
        return GmAdminStore.cfgValues(cfg);
    }
    public void setGmAdminConfig(GmAdminConfig cfg) {
        gmAdminStore().setGmAdminConfig(cfg);
    }
    public void insertGmAnomaly(long roomId, int round, long memberId, String memberName, String kind, String detail, String sample) {
        gmAdminStore().insertGmAnomaly(roomId, round, memberId, memberName, kind, detail, sample);
    }
    public List<GmAnomaly> listGmAnomalies(long roomId, int limit) {
        return gmAdminStore().listGmAnomalies(roomId, limit);
    }
    public int countGmAnomalies(long roomId) {
        return gmAdminStore().countGmAnomalies(roomId);
    }
    public int countUnreadGmAdminMessages(long roomId) {
        return gmAdminStore().countUnreadGmAdminMessages(roomId);
    }
    public java.util.HashMap<Long, Integer> mapUnreadGmAdminMessages() {
        return gmAdminStore().mapUnreadGmAdminMessages();
    }
    public void markGmAdminMessagesRead(long roomId) {
        gmAdminStore().markGmAdminMessagesRead(roomId);
    }
    public List<GmAdminMessage> listGmAdminMessages(long roomId, int limit) {
        return gmAdminStore().listGmAdminMessages(roomId, limit);
    }
    private GmAdminMessage cursorToAdminMsg(Cursor c) {
        return gmAdminStore().cursorToAdminMsg(c);
    }
    public void clearGmAdminMessages(long roomId) {
        gmAdminStore().clearGmAdminMessages(roomId);
    }
    public long insertGmAdminProposal(long roomId, String kind, String payload, String summary) {
        return gmAdminStore().insertGmAdminProposal(roomId, kind, payload, summary);
    }
    public List<GmAdminProposal> listPendingGmAdminProposals(long roomId) {
        return gmAdminStore().listPendingGmAdminProposals(roomId);
    }
    public int countPendingGmAdminProposals(long roomId) {
        return gmAdminStore().countPendingGmAdminProposals(roomId);
    }
    public void setGmAdminProposalStatus(long proposalId, String status) {
        gmAdminStore().setGmAdminProposalStatus(proposalId, status);
    }
    private GmAdminProposal cursorToProposal(Cursor c) {
        return gmAdminStore().cursorToProposal(c);
    }
    public void setGmMemberSortOrder(long roomId, List<Long> orderedIds) {
        gmAdminStore().setGmMemberSortOrder(roomId, orderedIds);
    }
    public long insertGmFeedback(long roomId, long memberId, String author, String avatar, String category, String title, String detail, String context) {
        return gmAdminStore().insertGmFeedback(roomId, memberId, author, avatar, category, title, detail, context);
    }
    public List<GmFeedback> listGmFeedback(long roomId) {
        return gmAdminStore().listGmFeedback(roomId);
    }
    public int countUnreadGmFeedback(long roomId) {
        return gmAdminStore().countUnreadGmFeedback(roomId);
    }
    public void markGmFeedbackRead(long roomId) {
        gmAdminStore().markGmFeedbackRead(roomId);
    }
    private GmFeedback cursorToGmFeedback(Cursor c) {
        return gmAdminStore().cursorToGmFeedback(c);
    }
    public void addGmPendingQuestion(long roomId, long memberId, String asker, String question, List<String> options, boolean multi) {
        gmAdminStore().addGmPendingQuestion(roomId, memberId, asker, question, options, multi);
    }
    private List<GmInquiryItem> queryPendingQuestions(long roomId, String where, String[] args) {
        return gmAdminStore().queryPendingQuestions(roomId, where, args);
    }
    public List<GmInquiryItem> listGmPendingQuestions(long roomId) {
        return gmAdminStore().listGmPendingQuestions(roomId);
    }
    public List<GmInquiryItem> listGmUnansweredQuestions(long roomId) {
        return gmAdminStore().listGmUnansweredQuestions(roomId);
    }
    public int countGmUnansweredQuestions(long roomId) {
        return gmAdminStore().countGmUnansweredQuestions(roomId);
    }
    public long sumGmRoomTokens(long roomId) {
        return gmAdminStore().sumGmRoomTokens(roomId);
    }
    public void markGmPendingQuestionsAsked(long roomId) {
        gmAdminStore().markGmPendingQuestionsAsked(roomId);
    }
    public void markGmQuestionsAnswered(long roomId) {
        gmAdminStore().markGmQuestionsAnswered(roomId);
    }
    public void clearGmPendingQuestions(long roomId) {
        gmAdminStore().clearGmPendingQuestions(roomId);
    }
    public List<GmBasicInfo> listGmBasicInfo() {
        return gmQaStore().listGmBasicInfo();
    }
    public long insertGmBasicInfo(String title, String content, String category) {
        return gmQaStore().insertGmBasicInfo(title, content, category);
    }
    public void updateGmBasicInfo(long id, String title, String content, String category) {
        gmQaStore().updateGmBasicInfo(id, title, content, category);
    }
    public void deleteGmBasicInfo(long id) {
        gmQaStore().deleteGmBasicInfo(id);
    }
    public java.util.Set<Long> getInjectedBasicInfoIds(long roomId) {
        return gmQaStore().getInjectedBasicInfoIds(roomId);
    }
    public void setInjectedBasicInfoIds(long roomId, java.util.Set<Long> ids) {
        gmQaStore().setInjectedBasicInfoIds(roomId, ids);
    }
    public List<GmBasicInfo> listInjectedBasicInfo(long roomId) {
        return gmQaStore().listInjectedBasicInfo(roomId);
    }
    public long insertGmQaArchive(long roomId, String roomTitle, String roomGoal, String asker, String question, List<String> options, String answer, long askedAt) {
        return gmQaStore().insertGmQaArchive(roomId, roomTitle, roomGoal, asker, question, options, answer, askedAt);
    }
    public boolean gmQaArchiveExists(long roomId, String question) {
        return gmQaStore().gmQaArchiveExists(roomId, question);
    }
    public void updateGmQaArchiveAnswer(long roomId, String question, String answer) {
        gmQaStore().updateGmQaArchiveAnswer(roomId, question, answer);
    }
    public List<GmQaPair> listGmQaArchive() {
        return gmQaStore().listGmQaArchive();
    }
    public List<GmQaPair> listGmQaArchiveByRoom(long roomId) {
        return gmQaStore().listGmQaArchiveByRoom(roomId);
    }
    private List<GmQaPair> queryGmQaArchive(String sql, String[] args) {
        return gmQaStore().queryGmQaArchive(sql, args);
    }
    public int countGmQaArchive() {
        return gmQaStore().countGmQaArchive();
    }
    public int countGmQaArchiveRooms() {
        return gmQaStore().countGmQaArchiveRooms();
    }
    public List<GmQaRoomBrief> searchGmQaRooms(String keyword, int limit) {
        return gmQaStore().searchGmQaRooms(keyword, limit);
    }
    public List<GmQaPair> fetchGmQaPairs(long roomId, String keyword, int offset, int limit) {
        return gmQaStore().fetchGmQaPairs(roomId, keyword, offset, limit);
    }
    public int countGmQaPairs(long roomId, String keyword) {
        return gmQaStore().countGmQaPairs(roomId, keyword);
    }
    public String demandTextOfRoom(long roomId) {
        return gmQaStore().demandTextOfRoom(roomId);
    }
    public int backfillGmQaArchiveFromInquiries() {
        return gmQaStore().backfillGmQaArchiveFromInquiries();
    }
    public void insertGmCitation(long roomId, String memberName, long demandRoomId, String demandTitle, String demandGoal, long qaArchiveId, String asker, String question, String answer) {
        gmQaStore().insertGmCitation(roomId, memberName, demandRoomId, demandTitle, demandGoal, qaArchiveId, asker, question, answer);
    }
    public int countUnreadGmCitations(long roomId) {
        return gmQaStore().countUnreadGmCitations(roomId);
    }
    public List<GmCitation> listGmCitations(long roomId) {
        return gmQaStore().listGmCitations(roomId);
    }
    public int countGmCitationDemands(long roomId) {
        return gmQaStore().countGmCitationDemands(roomId);
    }
    public void markGmCitationsRead(long roomId) {
        gmQaStore().markGmCitationsRead(roomId);
    }
    public long insertGmRoom(String title, int contextLimit, int maxTotalMsgs, int speakIntervalSec) {
        return gmRoomStore().insertGmRoom(title, contextLimit, maxTotalMsgs, speakIntervalSec);
    }
    public long insertGmRoom(String title, int contextLimit, int maxTotalMsgs, int speakIntervalSec, String globalPrompt) {
        return gmRoomStore().insertGmRoom(title, contextLimit, maxTotalMsgs, speakIntervalSec, globalPrompt);
    }
    public void setGmRoomGlobalPrompt(long roomId, String globalPrompt) {
        gmRoomStore().setGmRoomGlobalPrompt(roomId, globalPrompt);
    }
    public GmRoom getGmRoom(long roomId) {
        return gmRoomStore().getGmRoom(roomId);
    }
    public void setGmRoomGoalMode(long roomId, boolean on, String goalText) {
        gmRoomStore().setGmRoomGoalMode(roomId, on, goalText);
    }
    public void setGmRoomExportState(long roomId, String state, String note) {
        gmRoomStore().setGmRoomExportState(roomId, state, note);
    }
    public List<GmRoom> listGmRooms() {
        return gmRoomStore().listGmRooms();
    }
    public void updateGmRoomSettings(long roomId, int contextLimit, int maxTotalMsgs, int speakIntervalSec) {
        gmRoomStore().updateGmRoomSettings(roomId, contextLimit, maxTotalMsgs, speakIntervalSec);
    }
    public void updateGmRoomSettings(long roomId, int contextLimit, int maxTotalMsgs, int speakIntervalSec, int maxOutputTokens) {
        gmRoomStore().updateGmRoomSettings(roomId, contextLimit, maxTotalMsgs, speakIntervalSec, maxOutputTokens);
    }
    public void setGmRoomNoInterval(long roomId, boolean on) {
        gmRoomStore().setGmRoomNoInterval(roomId, on);
    }
    public void setGmRoomIntervalRange(long roomId, int minSec, int maxSec) {
        gmRoomStore().setGmRoomIntervalRange(roomId, minSec, maxSec);
    }
    public void setGmRoomBlockedUntil(long roomId, long until) {
        gmRoomStore().setGmRoomBlockedUntil(roomId, until);
    }
    public void setGmRoomLangMode(long roomId, int mode) {
        gmRoomStore().setGmRoomLangMode(roomId, mode);
    }
    public void setGmRoomTitle(long roomId, String title) {
        gmRoomStore().setGmRoomTitle(roomId, title);
    }
    public void setGmRoomStarted(long roomId, boolean started) {
        gmRoomStore().setGmRoomStarted(roomId, started);
    }
    public void setGmRoomProgress(long roomId, int round, long memberId) {
        gmRoomStore().setGmRoomProgress(roomId, round, memberId);
    }
    public void clearGmRoomProgress(long roomId) {
        gmRoomStore().clearGmRoomProgress(roomId);
    }
    public int syncGmMembersToProvider(long roomId, String baseUrl, String apiKey, String model) {
        return gmMemberStore().syncGmMembersToProvider(roomId, baseUrl, apiKey, model);
    }
    public int syncAllGmMembersToProvider(String baseUrl, String apiKey) {
        return gmMemberStore().syncAllGmMembersToProvider(baseUrl, apiKey);
    }
    public int syncGmMembersByBaseUrl(String oldBaseUrl, String newBaseUrl, String newApiKey) {
        return gmMemberStore().syncGmMembersByBaseUrl(oldBaseUrl, newBaseUrl, newApiKey);
    }
    public int countGmMembersByBaseUrl(String baseUrl) {
        return gmMemberStore().countGmMembersByBaseUrl(baseUrl);
    }
    public void setGmMemberActive(long memberId, boolean active) {
        gmMemberStore().setGmMemberActive(memberId, active);
    }
    public void setGmMemberActiveBySystem(long memberId, boolean active) {
        gmMemberStore().setGmMemberActiveBySystem(memberId, active);
    }
    public void setAllGmMembersActive(long roomId, boolean active) {
        gmMemberStore().setAllGmMembersActive(roomId, active);
    }
    public void deleteGmRoom(long roomId) {
        gmRoomStore().deleteGmRoom(roomId);
    }
    public int cleanupOrphanGmData() {
        return gmRoomStore().cleanupOrphanGmData();
    }
    public long duplicateGmRoom(long srcRoomId, String newTitle) {
        return gmRoomStore().duplicateGmRoom(srcRoomId, newTitle);
    }
    public long insertGmMember(long roomId, String name, String avatar, String roleDesc, String prompt, String model, String baseUrl, String apiKey, boolean canSearch, int maxMsgs) {
        return gmMemberStore().insertGmMember(roomId, name, avatar, roleDesc, prompt, model, baseUrl, apiKey, canSearch, maxMsgs);
    }
    public long insertGmMember(long roomId, String name, String avatar, String roleDesc, String prompt, String model, String baseUrl, String apiKey, boolean canSearch, int maxMsgs, boolean isDefault, int phase) {
        return gmMemberStore().insertGmMember(roomId, name, avatar, roleDesc, prompt, model, baseUrl, apiKey, canSearch, maxMsgs, isDefault, phase);
    }
    public long insertGmMember(long roomId, String name, String avatar, String roleDesc, String prompt, String model, String baseUrl, String apiKey, boolean canSearch, int maxMsgs, boolean isDefault) {
        return gmMemberStore().insertGmMember(roomId, name, avatar, roleDesc, prompt, model, baseUrl, apiKey, canSearch, maxMsgs, isDefault);
    }
    public void updateGmMember(GmMember m) {
        gmMemberStore().updateGmMember(m);
    }
    public void setAllGmMembersThinkLevel(long roomId, int thinkLevel) {
        gmMemberStore().setAllGmMembersThinkLevel(roomId, thinkLevel);
    }
    public int enableSearchForAllMembers() {
        return gmMemberStore().enableSearchForAllMembers();
    }
    public void setAllGmMembersMaxMsgs(long roomId, int maxMsgs) {
        gmMemberStore().setAllGmMembersMaxMsgs(roomId, maxMsgs);
    }
    public void markGmMemberInjected(long memberId) {
        gmMemberStore().markGmMemberInjected(memberId);
    }
    public void addGmMemberUsage(long memberId, int msgs, long tokens) {
        gmMemberStore().addGmMemberUsage(memberId, msgs, tokens);
    }
    public void deleteGmMember(long memberId) {
        gmMemberStore().deleteGmMember(memberId);
    }
    public List<GmMember> listGmMembers(long roomId) {
        return gmMemberStore().listGmMembers(roomId);
    }
    public GmMember getGmMember(long memberId) {
        return gmMemberStore().getGmMember(memberId);
    }
    public void setGmMemberConfirmedRound(long memberId, int round) {
        gmMemberStore().setGmMemberConfirmedRound(memberId, round);
    }
    public long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content, boolean isThought, String kind, int tokens) {
        return gmMessageStore().insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens);
    }
    public long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content, boolean isThought, String kind, int tokens, long durationMs) {
        return gmMessageStore().insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens, durationMs);
    }
    public long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content, boolean isThought, String kind, int tokens, long durationMs, int promptTokens) {
        return gmMessageStore().insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens, durationMs, promptTokens);
    }
    public long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content, boolean isThought, String kind, int tokens, long durationMs, int promptTokens, int completionTokens, long genMs) {
        return gmMessageStore().insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens, durationMs, promptTokens, completionTokens, genMs);
    }
    public List<GmMessage> listGmMessages(long roomId, int limit) {
        return gmMessageStore().listGmMessages(roomId, limit);
    }
    public static boolean isGmSpeech(String kind) {
        return GmMessageStore.isGmSpeech(kind);
    }
    public int countGmSpeechesUpTo(long roomId, long msgId) {
        return gmMessageStore().countGmSpeechesUpTo(roomId, msgId);
    }
    public int countGmMessagesUpTo(long roomId, long msgId) {
        return gmMessageStore().countGmMessagesUpTo(roomId, msgId);
    }
    public List<GmMessage> listGmMessagesBySpeaker(long roomId, String speaker) {
        return gmMessageStore().listGmMessagesBySpeaker(roomId, speaker);
    }
    public long sumGmMessageChars(long roomId) {
        return gmMessageStore().sumGmMessageChars(roomId);
    }
    public long sumGmPublicTokens(long roomId) {
        return gmMessageStore().sumGmPublicTokens(roomId);
    }
    public long sumGmPublicChars(long roomId) {
        return gmMessageStore().sumGmPublicChars(roomId);
    }
    public long sumGmMemberChars(long roomId, long memberId) {
        return gmMessageStore().sumGmMemberChars(roomId, memberId);
    }
    public java.util.HashMap<Long, Integer> mapGmMemberLastPromptTokens(long roomId) {
        return gmMessageStore().mapGmMemberLastPromptTokens(roomId);
    }
    public java.util.HashMap<Long, Long> mapGmMemberToolTokens(long roomId) {
        return gmMessageStore().mapGmMemberToolTokens(roomId);
    }
    public java.util.HashMap<Long, Long> mapGmMemberPrivateTokens(long roomId) {
        return gmMessageStore().mapGmMemberPrivateTokens(roomId);
    }
    public java.util.HashMap<Long, Long> mapGmMemberPrivateChars(long roomId) {
        return gmMessageStore().mapGmMemberPrivateChars(roomId);
    }
    public java.util.HashMap<Long, Long> mapGmMemberOwnTokens(long roomId) {
        return gmMessageStore().mapGmMemberOwnTokens(roomId);
    }
    public void reconcileGmMemberUsage(long roomId) {
        gmMessageStore().reconcileGmMemberUsage(roomId);
    }
    public GmMessage getFirstGmUserMessage(long roomId) {
        return gmMessageStore().getFirstGmUserMessage(roomId);
    }
    public List<GmMessage> listGmUserMessages(long roomId) {
        return gmMessageStore().listGmUserMessages(roomId);
    }
    public long getLastGmUserMessageId(long roomId) {
        return gmMessageStore().getLastGmUserMessageId(roomId);
    }
    public GmMessage getLastGmSpeech(long roomId, long memberId) {
        return gmMessageStore().getLastGmSpeech(roomId, memberId);
    }
    public int countGmTrailingThoughts(long roomId, long memberId) {
        return gmMessageStore().countGmTrailingThoughts(roomId, memberId);
    }
    public void updateGmMessageContent(long msgId, String content) {
        gmMessageStore().updateGmMessageContent(msgId, content);
    }
    public List<Long> listGmMessageIdsWithThinking() {
        return gmMessageStore().listGmMessageIdsWithThinking();
    }
    public String getGmMessageContent(long msgId) {
        return gmMessageStore().getGmMessageContent(msgId);
    }
    public List<GmMessage> listRecentGmMessages(int limit) {
        return gmMessageStore().listRecentGmMessages(limit);
    }
    public int countAllGmMessages() {
        return gmMessageStore().countAllGmMessages();
    }
    public int countGmMessages(long roomId) {
        return gmMessageStore().countGmMessages(roomId);
    }
    public int countGmMemberSpeeches(long roomId, long memberId) {
        return gmMessageStore().countGmMemberSpeeches(roomId, memberId);
    }
    public int countGmSpeeches(long roomId) {
        return gmMessageStore().countGmSpeeches(roomId);
    }
    public long lastGmRoundBoundaryId(long roomId) {
        return gmMessageStore().lastGmRoundBoundaryId(roomId);
    }
    public java.util.Set<Long> gmRoundMemberIds(long roomId, long afterMsgId, boolean isThought) {
        return gmMessageStore().gmRoundMemberIds(roomId, afterMsgId, isThought);
    }
    public int countGmUserMessages(long roomId) {
        return gmMessageStore().countGmUserMessages(roomId);
    }
    public int countGmMemberMessages(long roomId) {
        return gmMessageStore().countGmMemberMessages(roomId);
    }
    public void clearGmMessages(long roomId) {
        gmMessageStore().clearGmMessages(roomId);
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
