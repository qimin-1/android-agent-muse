package com.linyuan.app;

import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.tools.AssistantToolHandler;
import com.linyuan.app.tools.SubAgentToolCatalog;
import com.linyuan.app.ui.SubAgentLog;
import com.linyuan.app.ui.AsstDialogs;
import com.linyuan.app.ui.AsstPlusSheet;
import com.linyuan.app.ui.AsstHistoryDialog;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.ui.MarkdownRenderer;
import com.linyuan.app.ui.MaxHeightScrollView;
import com.linyuan.app.ui.MaxWidthLinearLayout;
import com.linyuan.app.ui.SwipePages;
import com.linyuan.app.ui.WheelView;
import com.linyuan.app.ui.ThinkLevelPicker;
import com.linyuan.app.assistant.AssistTimer;
import com.linyuan.app.assistant.AsstProviderStore;
import com.linyuan.app.assistant.SubAgentRunner;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.data.AssistTimerStore;
import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.data.AppDatabase;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

public class AssistantPanel implements com.linyuan.app.ui.TimerSheet.Host {

    private static final String TAG = "VC_ASSISTANT";

    public static final String PREFS = "assistant_panel";

    private static final String AGENT_MAIN = "main";

    private static final String[][] AGENTS = {
            {AGENT_MAIN, AssistantText.agentMainName(), AssistantText.agentMainDesc()},
    };

    private int msgSeq = 0;

    private final MainActivity act;
    private final Dialog dlg;
    private final AsstHubPanel hub;
    private final AsstMsgView msgView;
    private final AsstInputBar inputBarUi;
    private final AsstThinkBar thinkBarUi;
    private final AsstConversationOps convOps;

    private com.linyuan.app.ui.SubAgentManagerPanel subAgentUi;

    private com.linyuan.app.ui.SubAgentManagerPanel subAgentUi() {
        if (subAgentUi == null) subAgentUi = new com.linyuan.app.ui.SubAgentManagerPanel(act, new SubAgentUiHost());
        return subAgentUi;
    }

    private final class SubAgentUiHost implements com.linyuan.app.ui.SubAgentManagerPanel.Host {
        @Override public int dp(int value) { return act.dp(value); }
        @Override public int col(int resId) { return act.col(resId); }
        @Override public void toast(String message) { act.toast(message); }
        @Override public int dialogWidthPx(float fraction) { return act.dialogWidthPx(fraction); }
        @Override public void showStyledConfirm(String title, String message, String confirmText,
                                                boolean danger, Runnable onConfirm) {
            act.showStyledConfirm(title, message, confirmText, danger, onConfirm);
        }
        @Override public void showAsstProviderModelPicker(String[] mo, String[] bo, String[] ko,
                                                          Runnable onDone) {
            act.showAsstProviderModelPicker(mo, bo, ko, onDone);
        }
        @Override public void showStyledListPicker(View anchor, String title, String[] items,
                                                   String[] subs, int currentIndex,
                                                   java.util.function.IntConsumer onPick) {
            act.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
        }
        @Override public String agentName(String id) { return AssistantPanel.this.agentName(id); }
        @Override public String callerName(String id) { return AssistantPanel.this.callerName(id); }
        @Override public String[][] toolCatalog() { return SubAgentToolCatalog.TOOL_CATALOG; }
        @Override public boolean asstOnly(String tool) { return SubAgentToolCatalog.asstOnly(tool); }
        @Override public boolean isMainChatOnly(String tool) { return SubAgentToolCatalog.isMainChatOnly(tool); }
        @Override public String toolLabel(String tool) { return SubAgentToolCatalog.toolLabel(tool); }
        @Override public int defaultCtxTokens() { return SubAgentRunner.DEFAULT_CTX_TOKENS; }
    }

    private String model = "";
    private String baseUrl = "";
    private String apiKey = "";

    private String activeAgent = AGENT_MAIN;

    private int thinkLevel = ReasoningNegotiator.LEVEL_MEDIUM;

    private final List<AsstMsg> msgs = new ArrayList<>();
    private volatile boolean busy = false;

    private volatile java.util.concurrent.atomic.AtomicBoolean stopFlag = null;

    private Button sendBtn;

    private long convId = 0;
    private AppDatabase db;
    private int bubbleWidthCache = 0;
    private long lastUserMsgIdForEdit = -1L;

    private LinearLayout msgContainer;
    private ScrollView scroll;
    private FrameLayout downLayer;
    private EditText input;
    private TextView thinkBtn;
    private TextView modelLine;
    private View inputPlusPanel;
    private Runnable refreshPlusConv;
    private Runnable refreshPlusModel;

    public AssistantPanel(MainActivity act) {
        this.act = act;
        this.dlg = new Dialog(act);
        loadConfig();
        initConversation();
        this.hub = new AsstHubPanel(makeHubHost());
        this.msgView = new AsstMsgView(makeMsgViewHost());
        this.inputBarUi = new AsstInputBar(makeInputBarHost());
        this.thinkBarUi = new AsstThinkBar(makeThinkBarHost());
        this.convOps = new AsstConversationOps(makeConvOpsHost());
        buildUi();
    }

    private AsstConversationOps.Host makeConvOpsHost() {
        return new AsstConversationOps.Host() {
            @Override public MainActivity activity() { return act; }
            @Override public boolean busy() { return busy; }
            @Override public long conversationId() { return convId; }
            @Override public AppDatabase db() {
                if (db == null) db = new AppDatabase(act);
                return db;
            }
            @Override public void setConversation(long id) { AssistantPanel.this.setConversation(id); }
            @Override public void loadMessages() { AssistantPanel.this.loadMessages(); }
            @Override public void renderMsgs() { AssistantPanel.this.renderMsgs(); }
            @Override public EditText input() { return input; }
            @Override public void onSend() { AssistantPanel.this.onSend(); }
            @Override public TextView sheetBtn(String text) { return mkSheetBtn(text); }
        };
    }

    private AsstInputBar.Host makeInputBarHost() {
        return new AsstInputBar.Host() {
            @Override public MainActivity activity() { return act; }
            @Override public boolean busy() { return busy; }
            @Override public void setInput(EditText e) { input = e; }
            @Override public void setSendBtn(Button b) { sendBtn = b; }
            @Override public void onSend() { AssistantPanel.this.onSend(); }
            @Override public void stopGenerating() { AssistantPanel.this.stopGenerating(); }
            @Override public void togglePlusPanel() { AssistantPanel.this.toggleAsstPlusPanel(); }
            @Override public void hidePlusPanel() { AssistantPanel.this.hideAsstPlusPanel(); }
            @Override public void updateSendBtnMode() { AssistantPanel.this.updateSendBtnMode(); }
        };
    }

    private AsstThinkBar.Host makeThinkBarHost() {
        return new AsstThinkBar.Host() {
            @Override public MainActivity activity() { return act; }
            @Override public String model() { return model; }
            @Override public void model(String m) { model = m; }
            @Override public String baseUrl() { return baseUrl; }
            @Override public void baseUrl(String b) { baseUrl = b; }
            @Override public String apiKey() { return apiKey; }
            @Override public void apiKey(String k) { apiKey = k; }
            @Override public int thinkLevel() { return thinkLevel; }
            @Override public void thinkLevel(int lv) { thinkLevel = lv; }
            @Override public void saveConfig() { AssistantPanel.this.saveConfig(); }
            @Override public void refreshPlusModel() {
                if (refreshPlusModel != null) refreshPlusModel.run();
            }
            @Override public void refreshModelLine() { AssistantPanel.this.refreshModelLine(); }
        };
    }

    private AsstMsgView.Host makeMsgViewHost() {
        return new AsstMsgView.Host() {
            @Override public MainActivity activity() { return act; }
            @Override public int bubbleMaxWidthPx() { return AssistantPanel.this.bubbleMaxWidthPx(); }
            @Override public long lastUserMsgIdForEdit() { return lastUserMsgIdForEdit; }
            @Override public void showEditAndResend(AsstMsg m) {
                AssistantPanel.this.showEditAndResendDialog(m);
            }
            @Override public boolean isStreaming(AsstMsg m) { return m == streamingMsg; }
            @Override public String model() { return model; }
        };
    }

    private AsstHubPanel.Host makeHubHost() {
        return new AsstHubPanel.Host() {
            @Override public MainActivity activity() { return act; }
            @Override public String model() { return model; }
            @Override public void model(String m) { model = m; }
            @Override public String baseUrl() { return baseUrl; }
            @Override public void baseUrl(String b) { baseUrl = b; }
            @Override public String apiKey() { return apiKey; }
            @Override public void apiKey(String k) { apiKey = k; }
            @Override public void saveConfig() { AssistantPanel.this.saveConfig(); }
            @Override public void refreshThinkLabel() { AssistantPanel.this.refreshThinkLabel(); }
            @Override public void refreshModelLine() { AssistantPanel.this.refreshModelLine(); }
            @Override public List<String> mainGrantedTools() { return AssistantPanel.this.mainGrantedTools(); }
            @Override public void showMainToolPicker() { AssistantPanel.this.showMainToolPicker(null); }
            @Override public void showSubAgents(Runnable refresh) {
                subAgentUi().showManager(activeAgent, refresh);
            }
            @Override public void showRolePrompt(String agentId, String name, Runnable refresh) {
                AssistantPanel.this.showRolePromptDialog(agentId, name, refresh);
            }
            @Override public void showProviders(Runnable refresh) {
                AssistantPanel.this.showAsstProviderManager(refresh);
            }
            @Override public void showTimerSheet(Runnable refresh) {
                AssistantPanel.this.showTimerSheet(refresh);
            }
            @Override public void hidePlusPanel() { AssistantPanel.this.hideAsstPlusPanel(); }
            @Override public String rolePromptOf(String id) { return AssistantPanel.this.rolePromptOf(id); }
            @Override public String agentName(String id) { return AssistantPanel.this.agentName(id); }
            @Override public String activeAgent() { return activeAgent; }
        };
    }

    private void initConversation() {
        try {
            db = new AppDatabase(act);
            long saved = prefs().getLong("convId", 0);
            List<AppDatabase.ConversationSummary> list = db.listAssistantConversations();
            // 存着的会话号可能是修复前留下的：那时助手的会话号会撞上主对话已占用的号，
            // 里面一条助手消息都没有。这种情况回到最近的助手会话，别给用户一个空面板。
            if (saved > 0 && !db.listMessagesInConversation(saved, true).isEmpty()) {
                convId = saved;
            } else if (!list.isEmpty()) {
                convId = list.get(0).conversationId;
                prefs().edit().putLong("convId", convId).apply();
            } else {
                convId = db.getFreshAssistantConversationId();
                prefs().edit().putLong("convId", convId).apply();
            }
            loadMessages();
        } catch (Throwable t) {
            android.util.Log.w(TAG, AssistantText.loadChatFailed(String.valueOf(t)));
        }
    }

    private void setConversation(long id) {
        convId = id;
        prefs().edit().putLong("convId", id).apply();
        loadMessages();
        renderMsgs();
    }

    private void loadMessages() {
        msgs.clear();
        lastUserMsgIdForEdit = -1L;
        if (db == null) return;
        List<AppDatabase.MessageItem> items = db.listMessagesInConversation(convId, true);
        for (AppDatabase.MessageItem it : items) {
            AsstMsg m = new AsstMsg(it.role, "");
            parseStored(m, it.content);
            m.seq = ++msgSeq;
            m.dbId = it.id;
            m.createdAt = it.createdAt;
            m.model = it.model;
            m.totalTokens = it.totalTokens;
            m.audioPath = it.audioPath;
            if (notBlank(m.text) || notBlank(m.thinking) || notBlank(m.toolLog)) {
                msgs.add(m);
                if ("user".equals(m.role)) lastUserMsgIdForEdit = it.id;
            }
        }
    }

    private void parseStored(AsstMsg m, String stored) {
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

    private void persist(AsstMsg m) {
        if (db == null) return;
        try {
            String stored = com.linyuan.app.core.AssistantStoredText.encode(
                    m.text, m.docBody, m.imgPaths, m.thinking, m.toolLog, m.memoryLog, m.memUse);
            long id = db.insertMessage(m.role, stored, m.audioPath,
                    "assistant".equals(m.role) ? effectiveModelName() : null,
                    0, convId, true);
            if (id > 0) {
                m.dbId = id;
                if ("user".equals(m.role)) lastUserMsgIdForEdit = id;
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AssistantText.persistFailed(String.valueOf(t)));
        }
    }

    @Override public SharedPreferences prefs() {
        return act.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private void loadConfig() {
        SharedPreferences sp = prefs();
        model = sp.getString("model", "");
        baseUrl = sp.getString("baseUrl", "");
        apiKey = sp.getString("apiKey", "");
        activeAgent = sp.getString("activeAgent", AGENT_MAIN);
        if (!agentExists(activeAgent)) activeAgent = AGENT_MAIN;
        // 面板的思考档位是它自己的（输入框上方那个按钮点开就能调滑杆）；
        // 从没设过时跟随主对话，避免新面板一上来就是错的档位。
        if (sp.contains("thinkLevel")) {
            thinkLevel = ReasoningNegotiator.clampLevel(sp.getInt("thinkLevel", thinkLevel));
        } else {
            thinkLevel = ReasoningNegotiator.clampLevel(act.effectiveGlobalThinkLevel());
            saveConfig();
        }
    }

    private void saveConfig() {
        prefs().edit()
                .putString("model", model == null ? "" : model)
                .putString("baseUrl", baseUrl == null ? "" : baseUrl)
                .putString("apiKey", apiKey == null ? "" : apiKey)
                .putInt("thinkLevel", thinkLevel)
                .apply();
    }

    private void buildUi() {
        LinearLayout root = buildAsstRoot();
        addModelLine(root);
        addMessageArea(root);
        addThinkBar(root);
        LinearLayout inputBar = addInputBar(root);

        buildAsstPlusPanel(root, inputBar);

        dlg.setContentView(root);
        applyAsstWindow();
        refreshModelLine();
        renderMsgs();
        updateSendBtnMode();
    }

    private LinearLayout buildAsstRoot() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(act.col(R.color.bg));
        bg.setCornerRadius(act.dp(20));
        root.setBackground(bg);
        root.setPadding(act.dp(10), act.dp(12), act.dp(10), act.dp(8));
        // 顶部整块不要了：标题对用户没信息量，✕ 也不需要（手机返回键就能关）。
        // 这一整行的高度全部让给下面的对话区。
        return root;
    }

    private void addModelLine(LinearLayout root) {
        modelLine = new TextView(act);
        modelLine.setTextColor(act.col(R.color.searchAccent));
        modelLine.setTextSize(12);
        modelLine.setPadding(act.dp(4), act.dp(2), 0, act.dp(2));
        modelLine.setVisibility(View.GONE);
        root.addView(modelLine);
    }

    private void addMessageArea(LinearLayout root) {
        scroll = new ScrollView(act);
        msgContainer = new LinearLayout(act);
        msgContainer.setOrientation(LinearLayout.VERTICAL);
        msgContainer.setPadding(act.dp(4), act.dp(8), act.dp(4), act.dp(8));
        scroll.addView(msgContainer);
        downLayer = new FrameLayout(act);
        downLayer.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(downLayer, slp);
        scrollWatcher = new AsstScrollWatcher(() -> act, scroll, downLayer);
        scrollWatcher.bind();
    }

    private void addThinkBar(LinearLayout root) {
        thinkBtn = thinkBarUi.addTo(root);
    }

    /** 输入条（输入框 + 发送/＋ 圆钮）挂到 root 上，返回 inputBar 供「＋」面板定位。 */
    private LinearLayout addInputBar(LinearLayout root) {
        return inputBarUi.addTo(root);
    }

    private void applyAsstWindow() {
        inputBarUi.applyWindow(dlg);
    }

    private void showEditAndResendDialog(final AsstMsg target) {
        convOps.showEditAndResend(target);
    }

    private void showHistoryList() {
        convOps.showHistory();
    }

    private void pickAttachmentForPanel(int kind) {
        convOps.pickAttachment(kind);
    }

    /** 按钮上显示当前模型名；面板没单独设过就显示主对话在用的那个（与发送时一致）。 */
    private void refreshThinkLabel() {
        thinkBarUi.refreshLabel(thinkBtn);
    }

    /**
     * 思考档位滑杆：与主对话同一个弹窗（用户 2026-10-15 定）。
     *
     * <p>模型清单来源（用户 2026-10-19 定）：**主助手只看设置页的全局服务商**
     * （`asstFirst=false`）。「子智能体服务商」（原「助手服务商」，2026-10-20 更名）
     * 是**子智能体专用**的，不该出现在主助手这里 —— 加号面板的「选模型」同样只列全局服务商。
     */
    private void pickThinkLevel() {
        thinkBarUi.pickLevel();
    }

    private void refreshModelLine() {
        if (modelLine == null) return;
        if (notBlank(model)) {
            modelLine.setVisibility(View.GONE);
        } else {
            modelLine.setVisibility(View.VISIBLE);
            modelLine.setText(AssistantText.pickProviderHint());
        }
    }

    private int bubbleMaxWidthPx() {
        if (bubbleWidthCache <= 0) {
            bubbleWidthCache = (int) (act.dialogWidthPx(0.94F) * 0.85F);
        }
        return bubbleWidthCache;
    }

    private void renderMsgs() {
        msgView.render(msgContainer, msgs, streamingMsg, this::scrollToBottom);
    }

    private AsstScrollWatcher scrollWatcher;

    private void scrollToBottom() {
        if (scrollWatcher != null) scrollWatcher.scrollToBottom();
    }

    /** 气泡上半部分：流式状态、思考/工具/记忆折叠区、记忆用量与模型条。 */
    private AsstMsg streamingMsg;
    private volatile long streamStartMs = 0L;
    private volatile String streamPhase = null;
    private final android.os.Handler uiTicker =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable statusTick = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            paintLiveStatus();
            uiTicker.postDelayed(this, 1000);
        }
    };

    private void paintLiveStatus() {
        msgView.paintLiveStatus(streamingMsg, streamPhase, streamStartMs);
    }

    private class PanelStreamListener implements AiClient.StreamListener {
        private final AsstMsg am;
        private boolean materialized = false;
        private long lastPaintMs = 0;

        PanelStreamListener(AsstMsg am) { this.am = am; }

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
            streamPhase = AssistantText.usingTool(name);
            appendTool("▶ " + name + "（" + nz(argSummary) + "）");
        }

        @Override
        public void onToolEnd(String name, String resultSummary) {
            streamPhase = null;
            appendTool("✓ " + name + " → " + nz(resultSummary));
        }

        @Override
        public void onRoundDiscarded(String reason) {
            streamPhase = reason == null || reason.trim().isEmpty()
                    ? AssistantText.roundDiscarded() : AssistantText.roundRetrying(reason);
            act.runOnUiThread(AssistantPanel.this::paintLiveStatus);
        }

        private void appendTool(String line) {
            am.toolLog = (am.toolLog == null ? "" : am.toolLog + "\n") + line;
            schedulePaint();
        }

        private void schedulePaint() {
            long now = android.os.SystemClock.uptimeMillis();
            if (now - lastPaintMs < 60) return;
            lastPaintMs = now;
            act.runOnUiThread(this::paint);
        }

        private void paint() {
            if (act.isFinishing() || act.isDestroyed()) return;
            if (!materialized) {
                materialized = true;
                renderMsgs();
                return;
            }

            if (msgView.liveThinking == null && notBlank(am.thinking)) { renderMsgs(); return; }
            if (msgView.liveTools == null && notBlank(am.toolLog)) { renderMsgs(); return; }
            if (msgView.liveMemory == null && notBlank(am.memoryLog)) { renderMsgs(); return; }
            if (notBlank(am.text) && msgView.liveBody != null
                    && "livePlaceholder".equals(msgView.liveBody.getTag())) { renderMsgs(); return; }

            if (msgView.liveThinking != null) msgView.liveThinking.setText(am.thinking == null ? "" : am.thinking);
            if (msgView.liveTools != null) msgView.liveTools.setText(am.toolLog == null ? "" : am.toolLog);
            if (msgView.liveMemory != null) msgView.liveMemory.setText(am.memoryLog == null ? "" : am.memoryLog);
            if (notBlank(am.text) && msgView.liveBody != null) msgView.liveBody.setText(am.text);
            paintLiveStatus();
            scrollToBottom();
        }
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private String effectiveModelName() {
        return notBlank(model) ? model : AssistantText.unsetModel();
    }

    private static String nz(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').trim();
        return t.length() <= 40 ? t : t.substring(0, 40) + "…";
    }

    static String friendlyError(Throwable t) {
        String m = t == null || t.getMessage() == null ? "" : t.getMessage();
        String low = m.toLowerCase();
        if (com.linyuan.app.core.AiErrorText.isRateLimited(m)) {
            return AssistantText.rateLimited();
        }
        if (low.contains("timeout") || low.contains("timed out")) {
            return AssistantText.timeout();
        }
        if (low.contains("401") || low.contains("unauthorized") || low.contains("invalid api key")) {
            return AssistantText.badKey();
        }
        if (low.contains("404") || low.contains("model_not_found")) {
            return AssistantText.modelMissing();
        }
        return AssistantText.errorPrefix() + (m.isEmpty() ? t : m);
    }

    private void stopGenerating() {
        final java.util.concurrent.atomic.AtomicBoolean sf = stopFlag;
        if (sf != null) {
            sf.set(true);

            AiClient.abortGeneration(sf);
        }
        act.toast(AssistantText.pausedToast());
    }

    private void updateSendBtnMode() {
        act.runOnUiThread(() -> {
            if (sendBtn == null) return;
            if (busy) {
                sendBtn.setText("");
                sendBtn.setRotation(0f);
                sendBtn.setBackgroundResource(R.drawable.ic_pause_ring);
                sendBtn.setContentDescription(AssistantText.pauseDesc());
            } else if (input != null && !input.getText().toString().trim().isEmpty()) {
                sendBtn.setText("↑");
                sendBtn.setRotation(0f);
                sendBtn.setBackgroundResource(R.drawable.fab_accent);
                sendBtn.setContentDescription(AssistantText.sendDesc());
            } else {
                sendBtn.setText("");
                sendBtn.setRotation(inputPlusPanel != null
                        && inputPlusPanel.getVisibility() == View.VISIBLE ? 45f : 0f);
                sendBtn.setBackgroundResource(R.drawable.ic_plus_ring);
                sendBtn.setContentDescription(AssistantText.moreDesc());
            }
        });
    }

    private void onSend() {
        final String rawInput = input.getText().toString().trim();
        if (rawInput.isEmpty()) return;
        if (busy) { act.toast(AssistantText.busyToast()); return; }
        if (!notBlank(model)) {

            act.toast(AssistantText.needProvider());
            return;
        }

        com.linyuan.app.core.ComposedInput.Parts parts =
                com.linyuan.app.core.ComposedInput.parse(rawInput);
        String text = parts.text;
        String imagePath = parts.imagePath;
        String docBody = parts.docBody;

        final AsstMsg am = beginAssistantTurn(text, imagePath, docBody);
        final String imgB64 = imagePath == null ? null : act.readImageAsBase64(imagePath);
        final String sendText = docBody == null ? text
                : text + AssistantText.docBlockPrefix() + docBody;
        final String promptText = text;
        updateSendBtnMode();

        final List<AppDatabase.MessageItem> hist = buildConversationHistory();

        startAssistantChat(am, sendText, promptText, hist, imgB64);
    }

    /** 本条用户消息落库、插入助手占位、进入 busy 与状态轮询；返回助手占位消息。 */
    private AsstMsg beginAssistantTurn(String text, String imagePath, String docBody) {
        input.setText("");
        final AsstMsg um = new AsstMsg("user", text);
        um.seq = ++msgSeq;
        um.imgPaths = imagePath == null ? null : new ArrayList<>(java.util.Collections.singletonList(imagePath));
        um.docBody = docBody;
        msgs.add(um);
        persist(um);
        final AsstMsg am = new AsstMsg("assistant", "");
        am.seq = ++msgSeq;
        msgs.add(am);
        streamingMsg = am;
        renderMsgs();
        busy = true;
        streamStartMs = System.currentTimeMillis();
        streamPhase = null;
        uiTicker.removeCallbacks(statusTick);
        uiTicker.post(statusTick);
        stopFlag = new java.util.concurrent.atomic.AtomicBoolean(false);
        return am;
    }

    /** 本次请求要带的历史（跳过末尾两条：本轮用户消息与助手占位）。 */
    private List<AppDatabase.MessageItem> buildConversationHistory() {
        final List<AppDatabase.MessageItem> hist = new ArrayList<>();
        for (int i = 0; i + 2 < msgs.size(); i++) {
            AsstMsg m = msgs.get(i);
            if (m == null || !notBlank(m.text)) continue;
            hist.add(new AppDatabase.MessageItem(-1,
                    "assistant".equals(m.role) ? "assistant" : "user", m.text, null, 0));
        }
        return hist;
    }

    /** 主助手工具 + 当前子智能体工具 + 子智能体管理工具，合成一份清单。 */
    private JSONArray buildAssistantToolsForTurn() throws Exception {
        JSONArray asstTools = SubAgentRunner.buildTools(act, mainGrantedTools());
        JSONArray subTools = SubAgentRunner.buildTool(
                SubAgentStore.list(act, activeAgent));
        for (int i = 0; i < subTools.length(); i++) {
            asstTools.put(subTools.get(i));
        }
        List<String> grantable = SubAgentToolCatalog.grantableNames(true);
        List<String> provNames = new ArrayList<>();
        for (AsstProviderStore.Prov p : AsstProviderStore.list(act)) {
            provNames.add(p.name + "（" + SubAgentRunner.joinText(p.modelList()) + "）");
        }
        JSONArray mgTools = SubAgentRunner.buildManageTool(grantable, provNames);
        for (int i = 0; i < mgTools.length(); i++) {
            asstTools.put(mgTools.get(i));
        }
        return asstTools;
    }

    /** worker 线程：拼设置与提示词、跑一轮带工具的流式对话、落库并复位状态。 */
    private void startAssistantChat(final AsstMsg am, final String sendText, final String promptText,
                                    final List<AppDatabase.MessageItem> hist, final String imgB64) {
        new Thread(() -> {
            AiClient.bindGenerationToken(stopFlag);
            final PanelStreamListener listener = new PanelStreamListener(am);
            try {
                runAssistantTurn(am, sendText, promptText, hist, imgB64, listener);
            } catch (Throwable t) {
                handleAssistantChatFailure(am, t);
            } finally {
                finishAssistantChatTurn();
            }
        }, "assistant-chat").start();
    }

    private void runAssistantTurn(final AsstMsg am, final String sendText, final String promptText,
                                  final List<AppDatabase.MessageItem> hist, final String imgB64,
                                  PanelStreamListener listener) throws Exception {
        AppSettings s = act.buildAssistantSettings(model, baseUrl, apiKey, thinkLevel);
        String sys = act.buildAssistantPrompt(promptText, rolePromptOf(activeAgent));
        sys = sys + act.buildAssistantSubAgentBlock(activeAgent);
        // 轮数只读设置里那一个值（2026-10-17 改：原来这里额外夹在 4~20，
        // 用户在设置里填 500 也没用）。上限由设置页那个输入框管。
        int maxIter = SubAgentRunner.maxIters(act);
        AssistantToolHandler handler = new AssistantToolHandler(act, activeAgent);
        JSONArray asstTools = buildAssistantToolsForTurn();
        AiClient.ChatResult r = AiClient.chatWithToolsStream(
                s, sys, hist, sendText, asstTools, handler, maxIter, listener,
                stopFlag, imgB64);
        applyAssistantChatResult(am, r, handler);
        applyAssistantChatOutcome(am, r);
        persist(am);
    }

    private void applyAssistantChatResult(final AsstMsg am, AiClient.ChatResult r,
                                          AssistantToolHandler handler) {
        if (r != null) {
            if (r.content != null && !r.content.trim().isEmpty()) am.text = r.content.trim();
            if (r.reasoning != null && !r.reasoning.trim().isEmpty()) am.thinking = r.reasoning;
            if (r.toolLog != null && !r.toolLog.trim().isEmpty()) am.toolLog = r.toolLog;
            am.memoryLog = handler.memoryLog();
        }
    }

    private void applyAssistantChatOutcome(final AsstMsg am, AiClient.ChatResult r) {
        boolean paused = stopFlag != null && stopFlag.get();
        if (paused) {
            if (!notBlank(am.text)) am.text = AssistantText.pausedNoContent();
        } else {

            if (!notBlank(am.text)) am.text = AssistantText.noContent();
            else if (r != null && r.truncated) {
                am.text = am.text + AssistantText.truncatedSuffix(r.continueRounds);
            }
        }
    }

    private void handleAssistantChatFailure(final AsstMsg am, Throwable t) {
        if (stopFlag != null && stopFlag.get()) {

            if (!notBlank(am.text)) am.text = AssistantText.pausedShort();
            persist(am);
        } else {
            am.text = friendlyError(t);
            android.util.Log.w(TAG, AssistantText.chatFailedLog(String.valueOf(t)));
        }
    }

    private void finishAssistantChatTurn() {
        busy = false;
        stopFlag = null;
        streamPhase = null;
        uiTicker.removeCallbacks(statusTick);
        AiClient.clearGenerationToken();
        act.runOnUiThread(() -> {
            if (act.isFinishing() || act.isDestroyed()) return;
            streamingMsg = null;
            updateSendBtnMode();
            renderMsgs();
        });
    }

    private boolean agentExists(String id) {
        if (id == null) return false;
        for (String[] a : AGENTS) if (a[0].equals(id)) return true;
        return false;
    }

    public String agentName(String id) {
        for (String[] a : AGENTS) if (a[0].equals(id)) return a[1];
        return AGENTS[0][1];
    }

    public String callerName(String id) {
        if (id == null || id.trim().isEmpty()) return AssistantText.unknownCaller();
        for (String[] a : AGENTS) if (a[0].equals(id)) return a[1];
        return id;
    }

    private String rolePromptOf(String id) {
        return prefs().getString("role_" + id, "");
    }

    private void saveRolePrompt(String id, String text) {
        prefs().edit().putString("role_" + id, text == null ? "" : text.trim()).apply();
    }

    private void buildAgentGrid(LinearLayout grid, final Runnable refresh) {
        hub.buildAgentGrid(grid, refresh);
    }

    private void showAsstHubDialog() {
        hub.showHub();
    }

    /**
     * 「定时」设置弹窗。
     * 层次：总开关 → 触发时间（可多个）→ 重复（每天/星期几）→ 它自己排的 → 失败记录 → 保存。
     * 全部改动先存在临时变量里，点「保存」才落盘（用户定：默认关闭，必须选好保存）。
     */
    private void showTimerSheet(final Runnable onSaved) {
        new com.linyuan.app.ui.TimerSheet(act, this).show(onSaved);
    }

    @Override public List<String> mainGrantedTools() {
        return AsstToolGrants.mainGranted(act);
    }

    /** 工具授权弹窗保存时调用：把"这次没勾的"记下来，别在下次读取时又给补回来。 */
    @Override public void saveGrantedTools(List<String> sel) {
        AsstToolGrants.saveGranted(act, sel);
    }

    @Override public com.linyuan.app.ui.UiHost ui() { return act; }

    @Override public List<String> defaults() { return defaultGrantedTools(); }

    @Override public List<com.linyuan.app.ui.TimerSheet.JobInfo> timerJobs() {
        List<com.linyuan.app.ui.TimerSheet.JobInfo> out = new ArrayList<>();
        for (SubAgentRunner.Job j : SubAgentRunner.jobs()) {
            com.linyuan.app.ui.TimerSheet.JobInfo info = new com.linyuan.app.ui.TimerSheet.JobInfo();
            info.who = j.sub == null ? "?" : j.sub.name;
            info.task = j.task;
            info.state = j.state;
            info.startedAt = j.startedAt;
            info.dueAt = j.dueAt;
            out.add(info);
        }
        return out;
    }

    @Override public int stopTimerJob(String who) { return SubAgentRunner.stopJobs(who, false); }

    static List<String> defaultGrantedTools() {
        return AsstToolGrants.defaults();
    }

    private void showMainToolPicker(final Runnable onSaved) {
        final List<String> sel = new ArrayList<>(mainGrantedTools());
        subAgentUi().showToolPicker(sel, false, () -> {
            saveGrantedTools(sel);
            act.toast(AssistantText.toolsGranted(sel.size()));
            if (onSaved != null) onSaved.run();
        });
    }

    private void showAsstProviderManager(final Runnable onChanged) {
        new com.linyuan.app.ui.AsstProviderPanel(act, act).showManager(onChanged);
    }

    private void showRolePromptDialog(final String agentId, final String aName,
                                      final Runnable onSaved) {
        AsstDialogs.showRolePrompt(convOps.dialogUi(), aName, rolePromptOf(agentId),
                act.defaultAssistantSystemPrompt(), t -> {
                    saveRolePrompt(agentId, t);
                    act.toast(notBlank(rolePromptOf(agentId))
                            ? AssistantText.roleSaved(aName)
                            : AssistantText.roleReset(aName));
                }, onSaved);
    }

    private void showUsageSheet() {
        final long cid = convId;
        act.toast(AssistantText.countingToast());
        new Thread(() -> {
            final String report = act.buildAssistantUsageReport(cid);
            act.runOnUiThread(() -> {
                if (act.isFinishing() || act.isDestroyed()) return;
                act.showStyledConfirm(AssistantText.usageTitle(), report, AssistantText.gotIt(), false, null);
            });
        }, "asst-usage").start();
    }

    /**
     * 加号面板（2026-10-14，与主对话同构）：输入框为空时右侧是「＋」，点它从输入框下方展开。
     * 第一页：拍照 / 相册 / 文件 + 新建对话 / 历史对话 + 用量 / 模型；
     * 第二页：智能体与角色提示词等（原「设置」弹窗的全部内容）；
     * 第三页（2026-10-17 用户要求）：感知树入口（从设置页搬来）+ 工具轮数。三页可左右滑动。
     */
    private void buildAsstPlusPanel(LinearLayout root, final View inputBar) {
        inputPlusPanel = AsstPlusSheet.build(asstPlusHost(), root, inputBar);
    }

    private AsstPlusSheet.Host asstPlusHost() {
        return new AsstPlusSheet.Host() {
            @Override public Activity activity() { return act; }
            @Override public int dp(int value) { return act.dp(value); }
            @Override public int col(int colorRes) { return act.col(colorRes); }
            @Override public TextView sheetBtn(String text) { return mkSheetBtn(text); }
            @Override public void hidePlusPanel() { hideAsstPlusPanel(); }
            @Override public void pickAttachment(int kind) { pickAttachmentForPanel(kind); }
            @Override public void showHistory() { showHistoryList(); }
            @Override public void showUsage() { showUsageSheet(); }
            @Override public void showAsstHub() { showAsstHubDialog(); }
            @Override public void buildAgentGrid(LinearLayout grid, Runnable refresh) {
                AssistantPanel.this.buildAgentGrid(grid, refresh);
            }
            @Override public boolean busy() { return busy; }
            @Override public void newAssistantConversation() {
                if (db == null) db = new AppDatabase(act);
                setConversation(db.getFreshAssistantConversationId());
            }
            @Override public int assistantConversationCount() {
                if (db == null) db = new AppDatabase(act);
                return db.listAssistantConversations().size();
            }
            @Override public void setRefreshConversation(Runnable refresh) { refreshPlusConv = refresh; }
            @Override public void setRefreshModel(Runnable refresh) { refreshPlusModel = refresh; }
            @Override public void applyToolIterations(int value) {
                act.getSharedPreferences("voice_companion", Context.MODE_PRIVATE)
                        .edit().putInt("maxToolIterations", value).apply();
                act.syncToolIterationsFromPrefs();
            }
            @Override public void toast(String text) { act.toast(text); }
        };
    }

    private void toggleAsstPlusPanel() {
        if (inputPlusPanel == null) return;
        if (inputPlusPanel.getVisibility() == View.VISIBLE) {
            hideAsstPlusPanel();
            return;
        }
        if (refreshPlusConv != null) refreshPlusConv.run();
        if (refreshPlusModel != null) refreshPlusModel.run();
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (Throwable ignored) { }
        inputPlusPanel.setVisibility(View.VISIBLE);
        inputPlusPanel.setAlpha(0f);
        inputPlusPanel.setTranslationY(act.dp(24));
        inputPlusPanel.animate().alpha(1f).translationY(0f).setDuration(180).start();
        if (sendBtn != null) sendBtn.animate().rotation(45f).setDuration(200).start();
    }

    private void hideAsstPlusPanel() {
        if (inputPlusPanel != null) inputPlusPanel.setVisibility(View.GONE);
        if (sendBtn != null && sendBtn.getRotation() != 0f) {
            sendBtn.animate().rotation(0f).setDuration(200).start();
        }
    }

    private TextView mkSheetBtn(String text) {
        return com.linyuan.app.ui.AsstFormKit.sheetButton(act, act, text);
    }


    private static String shortModel(String m) {
        if (m == null) return "";
        String s = m.trim();
        int i = s.lastIndexOf('/');
        if (i >= 0 && i < s.length() - 1) s = s.substring(i + 1);
        return s.length() > 18 ? s.substring(0, 18) + "…" : s;
    }

    public void show() { dlg.show(); }
}
