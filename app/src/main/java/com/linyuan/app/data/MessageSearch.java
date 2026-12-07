package com.linyuan.app.data;

import android.database.Cursor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;

/** 聊天记录关键词搜索（V3-016 从 MessageStore 外提；分词、打分与分侧规则逐字不变）。 */
final class MessageSearch {

    private MessageSearch() { }

    /**
     * 按侧搜聊天记录。
     *
     * <p>2026-10-17 用户定案：两侧的记录**互不相通**——
     * 「他们不能相互缠着对方的意思对话……不然的话，混在一起就会搞混」。
     * 所以 includeAssistantSide=true 表示"这是助手侧在搜"，**只搜 asst=1 那半边**；
     * false 表示"主对话侧在搜"，只搜 asst=0 那半边。
     * （改之前 true 是不加过滤、两侧全搜，助手会读到主对话的内容。）
     */
    static List<AppDatabase.MessageItem> search(AppDatabase db, String query, int limit,
                                                boolean includeAssistantSide) {
        List<AppDatabase.MessageItem> result = new ArrayList<>();
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return result;
        }

        List<String> terms = buildTerms(q);
        if (terms.isEmpty()) {
            return result;
        }

        LinkedHashMap<Long, Integer> score = new LinkedHashMap<>();
        HashMap<Long, AppDatabase.MessageItem> byId = new HashMap<>();
        collectHits(db, terms, includeAssistantSide, score, byId);

        List<Long> ids = new ArrayList<>(score.keySet());
        ids.sort((a, b) -> Integer.compare(score.get(b), score.get(a)));
        for (int i = 0; i < Math.min(limit, ids.size()); i++) {
            result.add(byId.get(ids.get(i)));
        }
        return result;
    }

    /** 整串 + 2~4 字片段（去标点后取子串），按出现顺序去重，最多 60 个。 */
    private static List<String> buildTerms(String q) {
        LinkedHashSet<String> termSet = new LinkedHashSet<>();
        termSet.add(q);
        String clean = q.replaceAll("[\\p{P}\\p{S}\\s]+", "");
        for (int n = 4; n >= 2; n--) {
            for (int i = 0; i + n <= clean.length(); i++) {
                termSet.add(clean.substring(i, i + n));
            }
        }
        List<String> terms = new ArrayList<>();
        for (String t : termSet) {
            if (t.length() < 2) {
                continue;
            }
            terms.add(t);
            if (terms.size() >= 60) {
                break;
            }
        }
        return terms;
    }

    /** 每个词各取最多 30 条命中，按「词长平方」累加得分（长片段权重更高）。 */
    private static void collectHits(AppDatabase db, List<String> terms, boolean includeAssistantSide,
                                    LinkedHashMap<Long, Integer> score,
                                    HashMap<Long, AppDatabase.MessageItem> byId) {
        for (String t : terms) {
            Cursor c = db.getReadableDatabase().query(
                    "messages", null,
                    "content LIKE ? AND " + MessageStore.asstWhere(includeAssistantSide),
                    new String[]{"%" + t + "%"}, null, null, "id DESC", "30");
            while (c.moveToNext()) {
                long id = c.getLong(c.getColumnIndexOrThrow("id"));
                if (!byId.containsKey(id)) {
                    byId.put(id, new AppDatabase.MessageItem(
                            id,
                            c.getString(c.getColumnIndexOrThrow("role")),
                            c.getString(c.getColumnIndexOrThrow("content")),
                            c.getString(c.getColumnIndexOrThrow("audio_path")),
                            c.getLong(c.getColumnIndexOrThrow("created_at"))));
                }
                Integer old = score.get(id);
                score.put(id, (old == null ? 0 : old) + t.length() * t.length());
            }
            c.close();
        }
    }
}