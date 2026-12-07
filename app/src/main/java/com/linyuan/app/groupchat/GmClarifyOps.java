package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONObject;

/**
 * V3-031：提问澄清的异步回合（原 GroupChatManager.runClarification）。
 *
 * <p>搬出时逐语句保留：选服务商凭据 → 拼目标锚点 → 拼上下文 → 调一次非流式 →
 * 两条消息落库 → 回主线程渲染并回调；异常与收尾（endBgWork）顺序不变。
 */
final class GmClarifyOps {

    private GmClarifyOps() { }

    static void runClarification(final GroupChatManager m,
                                 final long roomId, final String asker, final String question,
                                 final String priorLog, final String ask,
                                 final java.util.function.BiConsumer<String, String> onDone) {
        m.bgExecute(m.executor, () -> {

            m.beginBgWork("clarify");
            try {
                String firstAsk = null;
                try {
                    firstAsk = m.firstUserAsk(m.db.listGmMessages(roomId, 500));
                } catch (Exception ignored) { }
                GmClarifyTarget t = GmClarifyTarget.resolve(m.db, m.settings, roomId, asker, firstAsk);
                AppDatabase.GmMember gm = t.member;
                String base = t.base;
                String key = t.key;
                String mdl = t.model;
                String goalLine = t.goalLine;
                String ctx = null;
                try {
                    ctx = m.buildRoomContext(roomId, 1000000, gm != null ? gm.id : 0L, 0);
                } catch (Exception ignored) { }

                String sys = GmClarifyPrompt.system(
                        asker,
                        gm == null ? null : gm.roleDesc,
                        gm == null ? null : gm.prompt,
                        goalLine, ctx, priorLog);
                String usr = GmClarifyPrompt.user(question, ask);
                JSONObject b = new JSONObject();
                b.put("model", mdl);
                org.json.JSONArray ms = new org.json.JSONArray();
                ms.put(new JSONObject().put("role", "system").put("content", sys));
                ms.put(new JSONObject().put("role", "user").put("content", usr));
                b.put("messages", ms);
                b.put("stream", false);
                b.put("temperature", 0.5);
                b.put("max_tokens", 110000);
                b.put("enable_thinking", false);
                String reply = AiClient.simpleChat(base, key, b.toString());
                if (reply == null || reply.trim().isEmpty()) {
                    reply = GmClarifyPrompt.emptyReply();
                }

                m.db.insertGmMessage(roomId, 0L, GmShellText.selfRole(), GmIcons.hand(),
                        GmClarifyPrompt.mine(ask), false, "chat", 0);
                long gmId = gm != null ? gm.id : 0L;
                String av = gm != null && gm.avatar != null ? gm.avatar : GmIcons.robot();
                m.db.insertGmMessage(roomId, gmId, GmShellText.memberName(asker), av,
                        GmClarifyPrompt.response(reply), false, "chat", 0);
                final String rp = reply.trim();
                m.ui.post(() -> {
                    m.renderChat();
                    if (onDone != null) {
                        onDone.accept(rp, null);
                    }
                });
            } catch (Exception e) {
                final String em = e.getMessage();
                m.ui.post(() -> {
                    if (onDone != null) {
                        onDone.accept(null, em);
                    }
                });
            } finally {
                m.endBgWork("clarify");
            }
        });
    }
}