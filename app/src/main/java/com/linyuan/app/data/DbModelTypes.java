package com.linyuan.app.data;

/** 库模型第一批（V3-016 从 DbModels 外提；接口成员类型会被实现类继承，AppDatabase.X 仍可用）。 */
public interface DbModelTypes {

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
}
