package com.linyuan.app.core;

import com.linyuan.app.data.AppDatabase;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 消息列表渲染前的纯计算：记忆 id 收集、历史回填的吸收。 */
public final class MessageRenderPlan {

    private MessageRenderPlan() {
    }

    /** 从所有助手消息的 @@MEMUSE: 回执里收集被引用的记忆 id。 */
    public static Set<Long> collectMemoryIds(List<AppDatabase.MessageItem> items) {
        Set<Long> ids = new HashSet<>();
        if (items == null) return ids;
        for (AppDatabase.MessageItem it : items) {
            if (it == null || it.content == null || "user".equals(it.role)) continue;
            int mu = it.content.indexOf("@@MEMUSE:");
            if (mu < 0) continue;
            String tail = it.content.substring(mu + "@@MEMUSE:".length());
            int nl = tail.indexOf('\n');
            String idList = nl >= 0 ? tail.substring(nl + 1) : "";
            int nl2 = idList.indexOf('\n');
            if (nl2 >= 0) idList = idList.substring(0, nl2);
            for (String s : idList.split(",")) {
                try {
                    ids.add(Long.parseLong(s.trim()));
                } catch (Exception ignored) {
                }
            }
        }
        return ids;
    }

    public static boolean isBackfillMessage(AppDatabase.MessageItem it) {
        return it != null && it.content != null
                && it.content.startsWith("📎 历史对话回忆");
    }

    public static String backfillBodyOf(AppDatabase.MessageItem it) {
        if (!isBackfillMessage(it)) return "";
        int nl = it.content.indexOf('\n');
        return nl >= 0 ? it.content.substring(nl + 1).trim() : "";
    }

    /** 一条「📎 历史对话回忆」紧跟在上一条助手消息后时，正文并进上一条气泡，自己不再单独成气泡。 */
    public static final class BackfillPlan {
        public final Map<Long, String> bodyOfBubble = new HashMap<>();
        public final Set<Long> absorbedIds = new HashSet<>();
    }

    public static BackfillPlan planBackfill(List<AppDatabase.MessageItem> items) {
        BackfillPlan plan = new BackfillPlan();
        if (items == null) return plan;
        for (int bi = 1; bi < items.size(); bi++) {
            AppDatabase.MessageItem cur = items.get(bi);
            if (!isBackfillMessage(cur)) continue;
            AppDatabase.MessageItem prev = items.get(bi - 1);
            if (isBackfillMessage(prev) || "user".equals(prev.role)) continue;
            plan.bodyOfBubble.put(prev.id, backfillBodyOf(cur));
            plan.absorbedIds.add(cur.id);
        }
        return plan;
    }
}
