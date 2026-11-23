package com.linyuan.app.data;

import android.content.SharedPreferences;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.DocExtractor;

import java.util.List;

/**
 * 文档写入知识库与两条一次性补录：第 337 轮从 MainActivity 原样搬出的纯数据逻辑。
 *
 * <p>写入按标题先删后插（同标题重发不会叠两份），按 DocExtractor 分块；开了向量记忆就逐块算向量，
 * 单块失败只让该块无向量、关键词仍可搜。两条补录各自带 once 标记：历史 @@DOC 消息补进知识库、
 * knowledge.sent_at 回填成用户当初发文档那条消息的时间。
 *
 * <p>只把 UI 反馈收成一个 Host（跑在主线程 / toast / 刷新知识库列表），不持有 Activity。
 */
public final class DocKnowledgeWriter {

    public interface Host {
        void runOnUi(Runnable task);
        void toast(String message);
        void refreshKnowledgeUi();
    }

    private DocKnowledgeWriter() { }

    public static void save(AppDatabase db, AppSettings settings, Host host, String title, String fullText) {
        save(db, settings, host, title, fullText, System.currentTimeMillis());
    }

    /** sentAt = 用户发送这份文档的时间（存进文档自己那列，跟对话解耦）。 */
    public static void save(AppDatabase db, AppSettings settings, Host host, String title, String fullText, long sentAt) {
        try {
            if (title == null || title.trim().isEmpty() || fullText == null || fullText.trim().isEmpty()) return;
            java.util.List<DocExtractor.Chunk> chunks = DocExtractor.chunkText(fullText);
            if (chunks.isEmpty()) return;
            db.deleteKnowledgeByTitle(title);
            int saved = 0;
            for (DocExtractor.Chunk c : chunks) {
                byte[] emb = null;
                if (settings.memoryUseVector) {
                    try {
                        float[] vec = EmbeddingClient.embed(settings, c.text);
                        emb = EmbeddingClient.floatsToBytes(vec);
                    } catch (Exception e) {

                        android.util.Log.w("VC_EMB", DocKnowledgeWriterText.embedFailLog(e.getMessage()));
                    }
                }
                db.insertKnowledgeChunk(title, c.text, title, c.index, emb, sentAt);
                saved++;
            }
            android.util.Log.i("VC_DOC", DocKnowledgeWriterText.savedLog(title, saved));
            final int n = saved;
            host.runOnUi(() -> {
                host.toast(DocKnowledgeWriterText.savedToast(title, n));
                host.refreshKnowledgeUi();
            });
        } catch (Exception e) {
            android.util.Log.w("VC_DOC", DocKnowledgeWriterText.writeFailLog(e.getMessage()));
        }
    }

    public static void repairOnce(AppDatabase db, AppSettings settings, Host host, SharedPreferences sp, java.util.concurrent.Executor bg) {
        final String FLAG = "doc_kb_repaired_v1";
        if (sp.getBoolean(FLAG, false)) return;
        bg.execute(() -> {
            try {
                List<AppDatabase.MessageItem> docs = db.listMessagesWithDocMarker(50);
                int n = 0;
                for (AppDatabase.MessageItem m : docs) {
                    String c = m.content;
                    int di = c.indexOf("@@DOC:");
                    if (di < 0) continue;
                    String after = c.substring(di + "@@DOC:".length());
                    int nl = after.indexOf("\n");
                    if (nl < 0) continue;
                    String title = after.substring(0, nl).trim();
                    String body = after.substring(nl + 1).trim();
                    // 批量附件路存下来的正文外面包了一层"【文档：xxx】"（2026-10-17 修）：
                    // 补录时剥掉，否则那行标记会被当成正文开头写进知识库。
                    body = stripDocWrapper(body);
                    body = body.replace(DocKnowledgeWriterText.truncatedMark(), "").trim();
                    if (title.isEmpty() || body.isEmpty()) continue;
                    // 补录用"那条消息当初的时间"当发送时间，这样老文档的卡片显示的是真实发送时间
                    //（而不是补录时的今天）。补完之后时间已存在 knowledge 表里，不再依赖消息。
                    saveSilently(db, settings, title, body, m.createdAt);
                    n++;
                }
                sp.edit().putBoolean(FLAG, true).apply();
                android.util.Log.i("VC_DOC", DocKnowledgeWriterText.repairDoneLog(n));
                if (n > 0) {
                    final int cnt = n;
                    host.runOnUi(() -> {
                        host.toast(DocKnowledgeWriterText.repairToast(cnt));
                        host.refreshKnowledgeUi();
                    });
                }
            } catch (Exception e) {
                android.util.Log.w("VC_DOC", DocKnowledgeWriterText.repairFailLog(e.getMessage()));
            }
        });
    }

    /**
     * 一次性回填：把 knowledge 里每份文档的 sent_at 设成「用户当初发它那条消息的时间」
     *（2026-10-17）。
     *
     * <p>为什么不写在 AppDatabase.onUpgrade 里：那里是主线程、又落在广播超时窗口内，
     * 而回填需要把 knowledge 每行跟 messages 做一次 LIKE 关联，1077 行 × 3.5 MB 正文
     * 直接把 MY_PACKAGE_REPLACED 拖成 ANR、事务回滚（详见 AppDatabase.onUpgrade 注释）。
     *
     * <p>这里只有 5 条 @@DOC 消息、每份文档一条 UPDATE，走 idx_knowledge_title，毫秒级。
     * 回填完之后时间就存在 knowledge 自己那一列，删对话也不会把时间弄丢。
     */
    public static void backfillSentAtOnce(AppDatabase db, Host host, SharedPreferences sp, java.util.concurrent.Executor bg) {
        final String FLAG = "doc_sentat_backfilled_v1";
        if (sp.getBoolean(FLAG, false)) return;
        bg.execute(() -> {
            int n = 0;
            try {
                List<AppDatabase.MessageItem> docs = db.listMessagesWithDocMarker(50);
                for (AppDatabase.MessageItem m : docs) {
                    String c = m.content;
                    int di = c.indexOf("@@DOC:");
                    if (di < 0) continue;
                    String after = c.substring(di + "@@DOC:".length());
                    int nl = after.indexOf("\n");
                    if (nl < 0) continue;
                    String title = after.substring(0, nl).trim();
                    if (title.isEmpty()) continue;
                    n += db.setKnowledgeSentAtByTitle(title, m.createdAt);
                }
                sp.edit().putBoolean(FLAG, true).apply();
                android.util.Log.i("VC_DOC", DocKnowledgeWriterText.backfillDoneLog(n));
                if (n > 0) host.runOnUi(host::refreshKnowledgeUi);
            } catch (Exception e) {
                android.util.Log.w("VC_DOC", DocKnowledgeWriterText.backfillFailLog(e.getMessage()));
            }
        });
    }

    /** 剥掉批量附件路多出来的"【文档：xxx】"包裹（一份文档一层，可能有多份连着）。 */
    private static String stripDocWrapper(String body) {
        if (body == null) return "";
        String b = body.trim();
        StringBuilder out = new StringBuilder();
        int guard = 0;
        while (guard++ < 50) {
            int i = b.indexOf(DocKnowledgeWriterText.wrapperOpen());
            if (i < 0) break;
            int j = b.indexOf("】", i);
            if (j < 0) break;
            String before = b.substring(0, i).trim();
            if (!before.isEmpty()) out.append(before).append("\n\n");
            b = b.substring(j + 1).trim();
        }
        if (b.isEmpty()) return out.toString().trim();
        return (out.length() == 0 ? b : out.append(b).toString()).trim();
    }

    private static void saveSilently(AppDatabase db, AppSettings settings, String title, String fullText) {
        saveSilently(db, settings, title, fullText, System.currentTimeMillis());
    }

    private static void saveSilently(AppDatabase db, AppSettings settings, String title, String fullText, long sentAt) {
        try {
            java.util.List<DocExtractor.Chunk> chunks = DocExtractor.chunkText(fullText);
            if (chunks.isEmpty()) return;
            db.deleteKnowledgeByTitle(title);
            for (DocExtractor.Chunk c : chunks) {
                byte[] emb = null;
                if (settings.memoryUseVector) {
                    try {
                        float[] vec = EmbeddingClient.embed(settings, c.text);
                        emb = EmbeddingClient.floatsToBytes(vec);
                    } catch (Exception e) {

                        android.util.Log.w("VC_EMB", DocKnowledgeWriterText.embedFailLog(e.getMessage()));
                    }
                }
                db.insertKnowledgeChunk(title, c.text, title, c.index, emb, sentAt);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DOC", DocKnowledgeWriterText.silentFailLog(e.getMessage()));
        }
    }
}
