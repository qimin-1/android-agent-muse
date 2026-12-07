package com.linyuan.app;

import android.content.SharedPreferences;

import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/** 助手面板的会话解析、消息装载与落库（V3-018 从面板外提，行为逐字不变）。 */
final class AsstPanelConvIo {

    private AsstPanelConvIo() { }

    /** 存着的会话号可能是修复前留下的；没有助手消息就回到最近的助手会话，别给用户一个空面板。 */
    static long resolveConversation(SharedPreferences prefs, AppDatabase db) {
        long saved = prefs.getLong("convId", 0);
        List<AppDatabase.ConversationSummary> list = db.listAssistantConversations();
        if (saved > 0 && !db.listMessagesInConversation(saved, true).isEmpty()) {
            return saved;
        }
        if (!list.isEmpty()) {
            long id = list.get(0).conversationId;
            prefs.edit().putLong("convId", id).apply();
            return id;
        }
        long id = db.getFreshAssistantConversationId();
        prefs.edit().putLong("convId", id).apply();
        return id;
    }

    /** 读回本会话消息；返回最后一条用户消息 id（可编辑用），seq[0] 回写序号。 */
    static long load(AppDatabase db, long convId, List<AsstMsg> msgs, int[] seq) {
        long lastUserMsgId = -1L;
        List<AppDatabase.MessageItem> items = db.listMessagesInConversation(convId, true);
        for (AppDatabase.MessageItem it : items) {
            AsstMsg m = new AsstMsg(it.role, "");
            parse(m, it.content);
            m.seq = ++seq[0];
            m.dbId = it.id;
            m.createdAt = it.createdAt;
            m.model = it.model;
            m.totalTokens = it.totalTokens;
            m.audioPath = it.audioPath;
            if (AsstPanelPrefs.notBlank(m.text) || AsstPanelPrefs.notBlank(m.thinking)
                    || AsstPanelPrefs.notBlank(m.toolLog)) {
                msgs.add(m);
                if ("user".equals(m.role)) {
                    lastUserMsgId = it.id;
                }
            }
        }
        return lastUserMsgId;
    }

    static void parse(AsstMsg m, String stored) {
        com.linyuan.app.core.AssistantStoredText.Parts p =
                com.linyuan.app.core.AssistantStoredText.decode(stored);
        m.text = p.text;
        m.thinking = p.thinking;
        m.toolLog = p.toolLog;
        m.memoryLog = p.memoryLog;
        m.memUse = p.memUse;
        m.docBody = p.docBody;
        m.imgPaths = p.imgPaths.isEmpty() ? null : new ArrayList<>(p.imgPaths);
    }

    /** 落库一条消息；成功返回行号，失败返回 -1。 */
    static long persist(AppDatabase db, long convId, AsstMsg m, String effectiveModel) {
        if (db == null) {
            return -1L;
        }
        try {
            String stored = com.linyuan.app.core.AssistantStoredText.encode(
                    m.text, m.docBody, m.imgPaths, m.thinking, m.toolLog, m.memoryLog, m.memUse);
            long id = db.insertMessage(m.role, stored, m.audioPath,
                    "assistant".equals(m.role) ? effectiveModel : null,
                    0, convId, true);
            if (id > 0) {
                m.dbId = id;
            }
            return id;
        } catch (Throwable t) {
            android.util.Log.w("VC_ASSISTANT", AssistantText.persistFailed(String.valueOf(t)));
            return -1L;
        }
    }
}