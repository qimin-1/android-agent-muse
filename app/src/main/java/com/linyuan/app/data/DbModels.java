package com.linyuan.app.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * 库模型与建表基类（r631 从 {@link AppDatabase} 拆出）。
 *
 * <p>这里只放两件事：**表/行的数据类型**（静态成员类）与**打开数据库时的建表、升级、自愈 DDL**。
 * 拆分后调用方写 {@code AppDatabase.GmRoom} 依然合法 —— Java 的成员类型与静态字段会被子类继承，
 * 所以公开 API 一个字都没变，只是这些类型的「家」搬到了基类。
 */
public abstract class DbModels extends SQLiteOpenHelper {

    private static final String DB_NAME = "voice_companion.db";

    protected static final int DB_VERSION = 64;

    private static volatile int sFtsState = 0;

    protected android.content.Context dbContext;

    protected DbModels(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        this.dbContext = context.getApplicationContext();
    }

    boolean ftsReady() {
        int st = sFtsState;
        if (st != 0) {
            return st == 1;
        }
        synchronized (DbModels.class) {
            if (sFtsState != 0) {
                return sFtsState == 1;
            }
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

    @Override
    public void onDowngrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        android.util.Log.w("VC_DB", AppDatabaseText.downgrade(oldVersion, newVersion));
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        DbSchema.onUpgrade(db, oldVersion, newVersion, dbContext);
    }

    void ensureUserDocsTable() {
        DbTablesExtra.createUserDocsTable(getWritableDatabase());
    }

    void ensureTapScriptsTable() {
        DbTablesExtra.createTapScriptsTable(getWritableDatabase());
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
            android.util.Log.w("VC_DB", AppDatabaseText.ensurePendingQuestionsFailed(e.getMessage()));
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
            android.util.Log.w("VC_DB", AppDatabaseText.ensureFeedbackFailed(e.getMessage()));
        }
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
            android.util.Log.w("VC_DB", AppDatabaseText.ensureAdminFailed(e.getMessage()));
        }
    }

    void ensureScheduledTasksTable() {
        try { DbTablesExtra.createScheduledTasksTable(getWritableDatabase()); } catch (Exception ignored) { }
    }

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

    public static class UserDoc {
        public long id;
        public String title;
        public String content;
        public String source;
        public long createdAt;

        public long contentLength;

        public String preview;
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

    /** 一条网页登录记录（密码已解密，只给界面用；库里的 password 是 SecretBox 密文）。 */
    public static class WebLogin {
        public long id;
        public String host;
        public String username;
        public String password;
        public long createdAt;
        public int useCount;
    }

    /** 一条网页快捷入口。 */
    public static class WebLink {
        public long id;
        public String title;
        public String url;
        public long createdAt;
    }

    /** 一份文档在列表里需要的元信息：标题 + 块数 + 最早入库时间。 */
    public static class KnowledgeDocMeta {
        public String title;
        public int chunks;
        public long createdAt;
        /** 用户发送这份文档的时间；0 表示当时没记（显示时退回 createdAt）。 */
        public long sentAt;
    }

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

    public static final class PhoneNotification {
        public long ts;
        public String app;
        public String title;
        public String text;
        public String category;
        public boolean ongoing;
    }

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
            if (options != null) {
                this.options = options;
            }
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

    public static class GmProvider {
        public long id;
        public String name;
        public String baseUrl;
        public String apiKey;
        public String models;
        public long createdAt;
        public List<String> modelList() {
            List<String> out = new ArrayList<>();
            if (models == null) {
                return out;
            }
            for (String s : models.split("\n")) {
                String t = s.trim();
                if (!t.isEmpty()) {
                    out.add(t);
                }
            }
            return out;
        }
    }

    public static class GmCustomTemplate {
        public long id;
        public String title;
        public String avatar;
        public String membersJson;
        public String roomPrompt;
        public long createdAt;
    }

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
}