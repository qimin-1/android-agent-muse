package com.linyuan.app.data;

import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** 会话列表与摘要补全（V3-016 从 MessageStore 外提，口径与排序逐字不变）。 */
final class MessageConversations {

    private MessageConversations() { }

    /** 主对话会话列表：按最后一条消息时间倒序（用户 2026-10-16 定）。 */
    static List<AppDatabase.ConversationSummary> listConversations(AppDatabase db) {
        // 按"最后一条消息的时间"排，**最新在前**（用户 2026-10-16 定）。
        // 旧写法是 ORDER BY conversation_id —— 那是"会话号的分配顺序"，不是时间：
        // 会话号是按消息行号 +1 发的，助手面板那批 90 万号段（10-09~10-14）
        // 数值上比 10-16 的新会话还大，于是新会话被排到了最底下、看着像"混在中间"。
        // 另外旧写法是升序 = 最旧的在最上面，与"打开就该看到最近的"正好相反。
        // 这里必须把会话号原样带出来，所以不用 ORDER BY 表达式，改成取回后按时间排序。
        List<AppDatabase.ConversationSummary> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT conversation_id, COUNT(*) FROM messages"
                            + " WHERE conversation_id IS NOT NULL AND COALESCE(asst,0)=0"
                            + " GROUP BY conversation_id", null);
            while (c.moveToNext()) {
                AppDatabase.ConversationSummary s = new AppDatabase.ConversationSummary();
                s.conversationId = c.getLong(0);
                s.count = c.getInt(1);
                out.add(s);
            }
        } catch (Exception ignored) {
            // 查询失败返回空列表，与既有语义一致
        } finally {
            closeQuietly(c);
        }

        fillSummaryPreviews(db, out, false);
        sortNewestFirst(out);
        return out;
    }

    /** 最新在前，按**界面显示的那个时间**排（firstCreatedAt）。时间相同的用会话号兜底，保证顺序稳定。 */
    static void sortNewestFirst(List<AppDatabase.ConversationSummary> out) {
        java.util.Collections.sort(out, (a, b) -> {
            if (a.firstCreatedAt != b.firstCreatedAt) {
                return Long.compare(b.firstCreatedAt, a.firstCreatedAt);
            }
            return Long.compare(b.conversationId, a.conversationId);
        });
    }

    /**
     * 给会话摘要补预览、首条时间和备注。取的是该会话**本侧**的第一条消息：
     * 主对话与主动式助手可能共用同一个会话号，不加归属过滤就会把对方的备注和预览显示过来。
     */
    static void fillSummaryPreviews(AppDatabase db, List<AppDatabase.ConversationSummary> out,
                                    boolean assistant) {
        for (AppDatabase.ConversationSummary s : out) {
            Cursor f = null;
            try {
                f = db.getReadableDatabase().rawQuery(
                        "SELECT content, created_at, note FROM messages WHERE conversation_id = ?"
                                + " AND " + MessageStore.asstWhere(assistant) + " ORDER BY id ASC LIMIT 1",
                        new String[]{String.valueOf(s.conversationId)});
                if (f.moveToFirst()) {
                    String content = f.getString(0);
                    if (content != null) {
                        s.preview = content.length() > 200 ? content.substring(0, 200) : content;
                    }
                    s.firstCreatedAt = f.getLong(1);
                    if (!f.isNull(2)) {
                        s.note = f.getString(2);
                    }
                }
            } catch (Exception ignored) {
                // 单条摘要补全失败不影响列表
            } finally {
                closeQuietly(f);
            }
        }
    }

    /** 主动式助手的会话列表（只含 asst=1 的对话），最新的在前。 */
    static List<AppDatabase.ConversationSummary> listAssistantConversations(AppDatabase db) {
        // 与 listConversations 同一口径：按最后一条消息的时间，**最新在前**
        // （用户 2026-10-16 定）。旧写法 ORDER BY conversation_id DESC 只是
        // "号大的在前"，助手号段内部碰巧跟时间同序，但一旦有会话跨号段就错。
        List<AppDatabase.ConversationSummary> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT conversation_id, COUNT(*) FROM messages"
                            + " WHERE conversation_id IS NOT NULL AND asst=1"
                            + " GROUP BY conversation_id", null);
            while (c.moveToNext()) {
                AppDatabase.ConversationSummary s = new AppDatabase.ConversationSummary();
                s.conversationId = c.getLong(0);
                s.count = c.getInt(1);
                out.add(s);
            }
        } catch (Exception ignored) {
            // 查询失败返回空列表，与既有语义一致
        } finally {
            closeQuietly(c);
        }
        fillSummaryPreviews(db, out, true);
        sortNewestFirst(out);
        return out;
    }

    private static void closeQuietly(Cursor c) {
        if (c == null) {
            return;
        }
        try {
            c.close();
        } catch (Exception ignored) {
            // 关闭失败不影响结果
        }
    }
}