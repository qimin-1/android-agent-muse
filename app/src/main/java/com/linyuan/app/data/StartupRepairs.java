package com.linyuan.app.data;

import android.content.SharedPreferences;

import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.AppSettings;

import java.util.ArrayList;
import java.util.List;

/**
 * 启动时只跑一次的迁移与修补：第 336 轮从 MainActivity 原样搬出的纯数据逻辑（会话归属、记忆维度与
 * 画像归位、辅助模型思考档位默认值、记忆向量回填、会话边界与伪造思考区块修补）。
 *
 * <p>每个方法都自带 once 标记：成功才写标记，失败只记日志、下次启动重试。它们只依赖
 * SharedPreferences / AppDatabase / AppSettings 与一个后台 Executor，不碰任何 View；
 * 这样迁移逻辑可以在 JVM 单测里用假 prefs 与假库跑，不必启动 Activity。
 *
 * <p>顺序：辅助思考档位必须在 loadSettings 之前；其余可在 runOneTimeRepairs 与恢复会话时分散调用。
 */
public final class StartupRepairs {

    private StartupRepairs() { }

    private static List<Long> loadSessionBoundaries(SharedPreferences sp) {
        String raw = sp.getString("sessionBoundaries", "");
        List<Long> result = new ArrayList<>();
        if (raw.isEmpty()) return result;
        for (String part : raw.split(",")) {
            try { result.add(Long.parseLong(part.trim())); } catch (Exception ignored) {}
        }
        return result;
    }

    public static void backfillConversationsOnce(AppDatabase db, SharedPreferences sp, long currentConversationId) {
        final String FLAG = "msg_conversation_backfill_v1";
        if (sp.getBoolean(FLAG, false)) return;
        try {
            List<Long> bs = new ArrayList<>(new java.util.TreeSet<>(loadSessionBoundaries(sp)));
            List<long[]> ranges = new ArrayList<>();
            if (bs.isEmpty()) {

                ranges.add(new long[]{0, 0, Long.MAX_VALUE});
            } else {
                ranges.add(new long[]{0, 0, bs.get(0) - 1});
                for (int i = 0; i < bs.size(); i++) {
                    long start = bs.get(i);
                    long end = (i + 1 < bs.size()) ? bs.get(i + 1) - 1 : Long.MAX_VALUE;
                    ranges.add(new long[]{start, start, end});
                }
            }
            int n = db.backfillConversationIds(ranges);
            sp.edit().putBoolean(FLAG, true).putLong("lastConversationId", currentConversationId).apply();
            android.util.Log.i("VC_SESSION", "会话归属回填完成：" + n + " 条 / " + ranges.size() + " 段");
        } catch (Exception e) {
            android.util.Log.w("VC_SESSION", "会话归属回填失败（下次启动重试）: " + e.getMessage());
        }
    }

    public static void migrateMemoryDimsOnce(AppDatabase db, SharedPreferences sp, AppSettings settings) {
        final String FLAG = "memory_dims_v1";
        final String BFLAG = "memory_budget_merge_v1";
        final String MFLAG = "memory_extract_maxtok_v1";
        if (!sp.getBoolean(MFLAG, false)) {
            // 2026-10-18：记忆提取的输出额度原来被兜底成 2000/3000，太小 —— 思考一开就
            // 把额度吃光、正文交不出 JSON，整理永远失败（用户就是被这个坑到的）。
            // 只把这两个"已知的老默认值"提到 11 万；用户自己填的其它值不动。
            int cur = sp.getInt("memoryExtractMaxTokens", 0);
            if (cur == 2000 || cur == 3000) {
                sp.edit().putInt("memoryExtractMaxTokens", 110000).apply();
                if (settings != null) settings.memoryExtractMaxTokens = 110000;
                android.util.Log.i("VC_MEMCONS", "记忆提取额度 " + cur + " → 110000（老的过小默认值）");
            }
            sp.edit().putBoolean(MFLAG, true).apply();
        }
        if (!sp.getBoolean(BFLAG, false)) {
            // 用户画像那本并进长期记忆后，它原来的 5 万预算也要并过来（老默认值 30万 → 35万），
            // 这样序/事/判 三区平分仍是 15 万，总量守恒。用户自己改过就不动。
            // 独立 flag：维度迁移先跑过，用同一个 flag 会把这段一起挡住。
            if (sp.getInt("memoryStoreBudgetTokens", 0) == 300000) {
                sp.edit().putInt("memoryStoreBudgetTokens", 350000).apply();
                if (settings != null) settings.memoryStoreBudgetTokens = 350000;
            }
            sp.edit().putBoolean(BFLAG, true).apply();
        }
        if (sp.getBoolean(FLAG, false)) return;
        try {
            int moved = db.migrateUserDimToLongTerm();
            int self = db.migrateSelfDim();
            sp.edit().putBoolean(FLAG, true).apply();
            if (moved > 0 || self > 0) {
                android.util.Log.i("VC_MEM", "记忆维度迁移：用户侧 " + moved + " 条归入长期记忆，自述 " + self + " 条归入十维");
            }
        } catch (Exception e) {
            android.util.Log.w("VC_MEM", "记忆维度迁移失败（下次启动重试）: " + e.getMessage());
        }
    }

    public static void backfillProfileStoreOnce(AppDatabase db, SharedPreferences sp) {
        final String FLAG = "memory_profile_store_backfill_v1";
        if (sp.getBoolean(FLAG, false)) return;
        try {
            int n = db.backfillProfileStore();
            sp.edit().putBoolean(FLAG, true).apply();
            android.util.Log.i("VC_MEM", "画像归位完成：" + n + " 条从长期记忆挪到用户画像");
        } catch (Exception e) {
            android.util.Log.w("VC_MEM", "画像归位失败（下次启动重试）: " + e.getMessage());
        }
    }

    public static void migrateMisstoredSelfOnce(AppDatabase db, SharedPreferences sp) {
        final String FLAG = "memory_self_store_fix_v1";
        if (sp.getBoolean(FLAG, false)) return;
        try {
            int n = db.migrateMisstoredSelfMemories();
            sp.edit().putBoolean(FLAG, true).apply();
            if (n > 0) {
                android.util.Log.i("VC_MEM", "自述归位完成：" + n + " 条从长期记忆挪到自述（store=self）");
            }
        } catch (Exception e) {
            android.util.Log.w("VC_MEM", "自述归位失败（下次启动重试）: " + e.getMessage());
        }
    }

    public static void migrateAuxThinkDefaultsOnce(SharedPreferences sp) {
        final String FLAG = "aux_think_default_medium_v1";
        if (sp.getBoolean(FLAG, false)) return;
        SharedPreferences.Editor ed = sp.edit().putBoolean(FLAG, true);
        for (String k : new String[]{"personaThinkLevel", "memoryThinkLevel", "compactThinkLevel"}) {
            if (sp.getInt(k, 0) == ReasoningNegotiator.LEVEL_OFF) {
                ed.putInt(k, ReasoningNegotiator.LEVEL_MEDIUM);
            }
        }
        ed.apply();
    }

    public static void backfillMemoryEmbeddingsAsync(AppDatabase db, AppSettings settings, java.util.concurrent.Executor bg) {
        bg.execute(() -> {
            try {
                if (!settings.memoryUseVector) return;
                int missing = db.countMemoriesWithoutEmbedding();
                if (missing <= 0) {

                    android.util.Log.i("VC_EMB", "记忆向量无缺口，无需回填");
                    return;
                }
                android.util.Log.i("VC_EMB", "发现 " + missing + " 条记忆缺向量，开始后台补算");
                int done = 0, failed = 0;

                for (int batch = 0; batch < 20; batch++) {
                    List<AppDatabase.MemoryItem> todo = db.listMemoriesWithoutEmbedding(20);
                    if (todo.isEmpty()) break;
                    int okThisBatch = 0;
                    for (AppDatabase.MemoryItem m : todo) {
                        try {
                            float[] vec = EmbeddingClient.embed(settings, m.content);
                            if (vec != null && vec.length > 0) {
                                db.updateMemoryEmbedding(m.id, EmbeddingClient.floatsToBytes(vec));
                                done++;
                                okThisBatch++;
                            } else {
                                failed++;
                            }
                        } catch (Exception e) {
                            failed++;

                            android.util.Log.w("VC_EMB", "补向量失败（本批中止，下次启动再试）: " + e.getMessage());
                            break;
                        }
                    }
                    if (okThisBatch == 0) break;
                    try { Thread.sleep(300); } catch (InterruptedException ignored) { break; }
                }
                android.util.Log.i("VC_EMB", "向量回填结束：成功 " + done + " 条，失败 " + failed
                        + "，剩余 " + db.countMemoriesWithoutEmbedding() + " 条");
            } catch (Throwable t) {
                android.util.Log.w("VC_EMB", "向量回填异常（下次启动重试）: " + t.getMessage());
            }
        });
    }

    public static void repairSplitSessionOnce(AppDatabase db, SharedPreferences sp) {
        final String FLAG = "session_split_repair_v1";
        if (sp.getBoolean(FLAG, false)) return;
        try {
            List<Long> bs = loadSessionBoundaries(sp);
            long maxId = db.getMaxMessageId();
            long savedStart = sp.getLong("lastSessionStartId", 0);
            long newSavedStart = savedStart;
            java.util.TreeSet<Long> fixed = new java.util.TreeSet<>();
            int moved = 0;
            for (Long b : bs) {
                if (b == null || b <= 1) continue;
                long nb = b;
                if (b <= maxId
                        && "assistant".equals(db.getMessageRole(b))
                        && "user".equals(db.getMessageRole(b - 1))) {
                    nb = b - 1;
                    moved++;
                }
                if (savedStart == b && nb != b) newSavedStart = nb;
                fixed.add(nb);
            }
            if (moved > 0) {
                StringBuilder sb = new StringBuilder();
                for (Long v : fixed) {
                    if (sb.length() > 0) sb.append(",");
                    sb.append(v);
                }
                sp.edit().putString("sessionBoundaries", sb.toString())
                        .putLong("lastSessionStartId", newSavedStart)
                        .apply();
                android.util.Log.i("VC_LIFE", "修正被拆散的一问一答边界 " + moved + " 处 → " + sb);
            }
            sp.edit().putBoolean(FLAG, true).apply();
        } catch (Exception e) {
            android.util.Log.w("VC_LIFE", "会话边界自检失败: " + e.getMessage());
        }
    }

    public static void repairFakeGmThinkingOnce(AppDatabase db, SharedPreferences sp) {
        final String FLAG = "gm_fake_thinking_repair_v1";
        if (sp.getBoolean(FLAG, false)) return;
        try {
            java.util.List<Long> ids = db.listGmMessageIdsWithThinking();
            int fixed = 0;
            for (Long mid : ids) {
                if (mid == null) continue;
                String raw = db.getGmMessageContent(mid);
                if (raw == null || raw.isEmpty()) continue;
                int ti = raw.indexOf("@@THINKING:");
                if (ti < 0) continue;
                int bodyStart = ti + "@@THINKING:".length();

                int next = raw.indexOf("@@", bodyStart);
                int bodyEnd = next < 0 ? raw.length() : next;
                String th = raw.substring(bodyStart, bodyEnd).trim();
                String speech = raw.substring(0, ti).trim();
                boolean truncatedPreview = th.length() == 81 && th.endsWith("…");
                boolean duplicateOfSpeech = !th.isEmpty() && th.equals(speech);
                if (!truncatedPreview && !duplicateOfSpeech) continue;
                String patched = raw.substring(0, ti) + raw.substring(bodyEnd);
                db.updateGmMessageContent(mid, patched.trim());
                fixed++;
            }
            if (fixed > 0) {
                android.util.Log.i("VC_LIFE", "清理伪造的思考区块 " + fixed + " 处");
            }
            sp.edit().putBoolean(FLAG, true).apply();
        } catch (Exception e) {
            android.util.Log.w("VC_LIFE", "清理伪造思考区块失败: " + e.getMessage());
        }
    }
}
