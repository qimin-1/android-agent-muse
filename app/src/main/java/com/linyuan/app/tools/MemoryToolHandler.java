package com.linyuan.app.tools;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** 记忆库的增删改查：manage_memory / self_note 共用一套逻辑，read_memory_library 只读。 */
public final class MemoryToolHandler {

    public interface Host {
        AppDatabase db();

        /** 记忆变更后刷新界面的记忆面板。 */
        void onMemoryChanged();
    }

    /** 调用方决定「写到哪本、预算多少、提示语怎么说」，处理器只管执行。 */
    public static final class Plan {
        final String store;
        final String target;
        final String category;
        final int budget;
        final String addOk;
        final String fullErrorFmt;

        public Plan(String store, String target, String category, int budget,
                    String addOk, String fullErrorFmt) {
            this.store = store;
            this.target = target;
            this.category = category;
            this.budget = budget;
            this.addOk = addOk;
            this.fullErrorFmt = fullErrorFmt;
        }
    }

    private MemoryToolHandler() { }

    public static String manage(Host host, Plan plan, JSONObject args) throws Exception {
        AppDatabase db = host.db();
        String action = args.optString("action", "").trim();
        String content = args.optString("content", "").trim();
        String oldText = args.optString("old_text", "").trim();
        List<AppDatabase.MemoryItem> cur = db.listMemoriesByStore(plan.store);

        if ("list".equals(action)) {
            JSONArray entries = new JSONArray();
            int used = 0;
            for (AppDatabase.MemoryItem it : cur) {
                entries.put(it.content);
                used += tokens(it.content);
            }
            return new JSONObject().put("success", true).put("entries", entries)
                    .put("usage", used + "/" + plan.budget).toString();
        }
        if ("add".equals(action)) {
            if (content.isEmpty()) return err(MemoryToolText.contentRequired());
            int used = 0;
            for (AppDatabase.MemoryItem it : cur) {
                used += tokens(it.content);
                if (it.content.trim().equals(content)) return ok(MemoryToolText.alreadyExists());
            }
            if (used + tokens(content) > plan.budget) {
                JSONArray entries = new JSONArray();
                for (AppDatabase.MemoryItem it : cur) entries.put(it.content);
                return new JSONObject().put("success", false)
                        .put("error", String.format(plan.fullErrorFmt, used, plan.budget))
                        .put("current_entries", entries).put("usage", used + "/" + plan.budget).toString();
            }
            db.insertMemoryStore(content, plan.category, plan.store);
            host.onMemoryChanged();
            return ok(plan.addOk);
        }
        if ("replace".equals(action)) {
            if (oldText.isEmpty() || content.isEmpty()) return err(MemoryToolText.replaceNeedsFields());
            List<Long> ids = db.findMemoryIdsBySubstring(plan.store, oldText);
            if (ids.isEmpty()) return err(MemoryToolText.noOldTextMatch());
            if (ids.size() > 1) return err(MemoryToolText.oldTextAmbiguous());
            db.updateMemoryContent(ids.get(0), content);
            host.onMemoryChanged();
            return ok(MemoryToolText.updated());
        }
        if ("remove".equals(action)) {
            if (oldText.isEmpty()) return err(MemoryToolText.removeNeedsOldText());
            List<Long> ids = db.findMemoryIdsBySubstring(plan.store, oldText);
            if (ids.isEmpty()) return err(MemoryToolText.noOldTextMatch());
            for (Long id : ids) db.deleteMemory(id);
            host.onMemoryChanged();
            return ok(MemoryToolText.removed(ids.size()));
        }
        return err(MemoryToolText.unknownAction());
    }

    public static String readLibrary(Host host, JSONObject args) throws Exception {
        String q = args.optString("query", "").trim();
        int limit = args.optInt("limit", 30);
        limit = Math.max(1, Math.min(100, limit));
        JSONArray arr = new JSONArray();
        try {
            for (AppDatabase.MemoryItem it : host.db().searchUserSideMemories(q, limit)) {
                arr.put(new JSONObject()
                        .put("content", it.content == null ? "" : it.content)
                        .put("category", it.category == null ? "" : it.category)
                        .put("who", "self".equals(it.store) ? MemoryToolText.whoSelf() : MemoryToolText.whoUser())
                        .put("pinned", it.pinned));
            }
        } catch (Exception e) {
            return err(MemoryToolText.readFailed(e.getMessage()));
        }
        return new JSONObject().put("success", true).put("entries", arr)
                .put("note", MemoryToolText.libraryNote())
                .toString();
    }

    static int tokens(String text) {
        return AiClient.estimateTokensText(text);
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}