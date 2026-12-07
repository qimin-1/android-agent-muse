package com.linyuan.app;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.linyuan.app.AsstPanelPrefs.notBlank;

/**
 * 助手面板的一轮入口（发送 → 落库占位 → 历史切片）与流式绘制（L-010 从 AssistantPanel 外提）。
 *
 * <p>状态仍由 {@link AssistantPanel} 持有，这里只通过 {@link Host} 读写；流式绘制的
 * 折叠区/状态轮询逻辑与原实现逐行一致。
 */
final class AsstTurnKit {

    interface Host {
        MainActivity act();

        AsstMsgView msgView();

        List<AsstMsg> msgs();

        void persist(AsstMsg m);

        int nextSeq();

        String inputText();

        void clearInput();

        boolean busy();

        void busy(boolean value);

        String model();

        void streamingMsg(AsstMsg m);

        void renderMsgs();

        void paintLiveStatus();

        void scrollToBottom();

        void streamPhase(String phase);

        void streamStart(long ms);

        void startStatusTick();

        void stopStatusTick();

        AtomicBoolean stopFlag();

        void stopFlag(AtomicBoolean flag);

        void toast(String message);

        void updateSendBtnMode();

        void startAssistantTurn(AsstMsg am, String sendText, String promptText,
                                List<AppDatabase.MessageItem> hist, String imgB64);
    }

    private final Host host;

    AsstTurnKit(Host host) {
        this.host = host;
    }

    /** 停止本轮生成：置中断标记、叫停流，再给用户一句「已暂停」。 */
    void stop() {
        final AtomicBoolean sf = host.stopFlag();
        if (sf != null) {
            sf.set(true);
            AiClient.abortGeneration(sf);
        }
        host.toast(AssistantText.pausedToast());
    }

    /** 输入栏「发送」：解析附件/文档，落库用户消息与助手占位，再把历史交给面板开跑。 */
    void send() {
        final String rawInput = host.inputText().trim();
        if (rawInput.isEmpty()) return;
        if (host.busy()) { host.toast(AssistantText.busyToast()); return; }
        if (!notBlank(host.model())) {
            host.toast(AssistantText.needProvider());
            return;
        }

        com.linyuan.app.core.ComposedInput.Parts parts =
                com.linyuan.app.core.ComposedInput.parse(rawInput);
        String text = parts.text;
        String imagePath = parts.imagePath;
        String docBody = parts.docBody;

        final AsstMsg am = beginAssistantTurn(text, imagePath, docBody);
        final String imgB64 = imagePath == null ? null : host.act().readImageAsBase64(imagePath);
        final String sendText = docBody == null ? text
                : text + AssistantText.docBlockPrefix() + docBody;
        final String promptText = text;
        host.updateSendBtnMode();

        final List<AppDatabase.MessageItem> hist = buildConversationHistory();
        host.startAssistantTurn(am, sendText, promptText, hist, imgB64);
    }

    /** 本条用户消息落库、插入助手占位、进入 busy 与状态轮询；返回助手占位消息。 */
    private AsstMsg beginAssistantTurn(String text, String imagePath, String docBody) {
        host.clearInput();
        final AsstMsg um = new AsstMsg("user", text);
        um.seq = host.nextSeq();
        um.imgPaths = imagePath == null ? null : new ArrayList<>(java.util.Collections.singletonList(imagePath));
        um.docBody = docBody;
        host.msgs().add(um);
        host.persist(um);
        final AsstMsg am = new AsstMsg("assistant", "");
        am.seq = host.nextSeq();
        host.msgs().add(am);
        host.streamingMsg(am);
        host.renderMsgs();
        host.busy(true);
        host.streamStart(System.currentTimeMillis());
        host.streamPhase(null);
        host.startStatusTick();
        host.stopFlag(new AtomicBoolean(false));
        return am;
    }

    /** 本次请求要带的历史（跳过末尾两条：本轮用户消息与助手占位）。 */
    private List<AppDatabase.MessageItem> buildConversationHistory() {
        final List<AppDatabase.MessageItem> hist = new ArrayList<>();
        final List<AsstMsg> msgs = host.msgs();
        for (int i = 0; i + 2 < msgs.size(); i++) {
            AsstMsg m = msgs.get(i);
            if (m == null || !notBlank(m.text)) continue;
            hist.add(new AppDatabase.MessageItem(-1,
                    "assistant".equals(m.role) ? "assistant" : "user", m.text, null, 0));
        }
        return hist;
    }

    /** 流式回调：增量只改内存中的这一条，按 60ms 合帧刷 UI。 */
    final class StreamPainter implements AiClient.StreamListener {
        private final AsstMsg am;
        private boolean materialized = false;
        private long lastPaintMs = 0;

        StreamPainter(AsstMsg am) { this.am = am; }

        @Override
        public void onReasoningDelta(String delta) {
            if (delta == null || delta.isEmpty()) return;
            am.thinking = (am.thinking == null ? "" : am.thinking) + delta;
            schedulePaint();
        }

        @Override
        public void onContentDelta(String delta) {
            if (delta == null || delta.isEmpty()) return;
            am.text = (am.text == null ? "" : am.text) + delta;
            schedulePaint();
        }

        @Override
        public void onToolStart(String name, String argSummary) {
            host.streamPhase(AssistantText.usingTool(name));
            appendTool("▶ " + name + "（" + nz(argSummary) + "）");
        }

        @Override
        public void onToolEnd(String name, String resultSummary) {
            host.streamPhase(null);
            appendTool("✓ " + name + " → " + nz(resultSummary));
        }

        @Override
        public void onRoundDiscarded(String reason) {
            host.streamPhase(reason == null || reason.trim().isEmpty()
                    ? AssistantText.roundDiscarded() : AssistantText.roundRetrying(reason));
            host.act().runOnUiThread(host::paintLiveStatus);
        }

        private void appendTool(String line) {
            am.toolLog = (am.toolLog == null ? "" : am.toolLog + "\n") + line;
            schedulePaint();
        }

        private void schedulePaint() {
            long now = android.os.SystemClock.uptimeMillis();
            if (now - lastPaintMs < 60) return;
            lastPaintMs = now;
            host.act().runOnUiThread(this::paint);
        }

        private void paint() {
            MainActivity act = host.act();
            if (act.isFinishing() || act.isDestroyed()) return;
            AsstMsgView msgView = host.msgView();
            if (!materialized) {
                materialized = true;
                host.renderMsgs();
                return;
            }

            if (msgView.liveThinking == null && notBlank(am.thinking)) { host.renderMsgs(); return; }
            if (msgView.liveTools == null && notBlank(am.toolLog)) { host.renderMsgs(); return; }
            if (msgView.liveMemory == null && notBlank(am.memoryLog)) { host.renderMsgs(); return; }
            if (notBlank(am.text) && msgView.liveBody != null
                    && "livePlaceholder".equals(msgView.liveBody.getTag())) { host.renderMsgs(); return; }

            if (msgView.liveThinking != null) msgView.liveThinking.setText(am.thinking == null ? "" : am.thinking);
            if (msgView.liveTools != null) msgView.liveTools.setText(am.toolLog == null ? "" : am.toolLog);
            if (msgView.liveMemory != null) msgView.liveMemory.setText(am.memoryLog == null ? "" : am.memoryLog);
            if (notBlank(am.text) && msgView.liveBody != null) msgView.liveBody.setText(am.text);
            host.paintLiveStatus();
            host.scrollToBottom();
        }
    }

    private static String nz(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').trim();
        return t.length() <= 40 ? t : t.substring(0, 40) + "…";
    }
}