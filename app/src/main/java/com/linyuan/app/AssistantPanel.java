package com.linyuan.app;

import com.linyuan.app.tools.AssistantToolHandler;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.assistant.SubAgentRunner;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.data.AppDatabase;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.linyuan.app.AsstPanelPrefs.notBlank;
import static com.linyuan.app.AssistantText.friendlyError;

public class AssistantPanel implements com.linyuan.app.ui.TimerSheet.Host {

    private static final String TAG = "VC_ASSISTANT";

    public static final String PREFS = "assistant_panel";

    private static final String AGENT_MAIN = AsstPanelPrefs.AGENT_MAIN;

    int msgSeq = 0;

    final MainActivity act;

    final AsstPlusPane plusPane = AsstPanelWiring.plus(this);

    /** 一轮对话用到的面板状态（L-010 外提到 AsstTurnKit 后由这里回接）。 */
    private final AsstTurnKit turnKit = AsstPanelWiring.turn(this);

    private final Dialog dlg;
    final AsstHubPanel hub;
    final AsstMsgView msgView;
    private final AsstInputBar inputBarUi;
    private final AsstThinkBar thinkBarUi;
    final AsstConversationOps convOps;

    private com.linyuan.app.ui.SubAgentManagerPanel subAgentUi;

    com.linyuan.app.ui.SubAgentManagerPanel subAgentUi() {
        if (subAgentUi == null) {
            subAgentUi = new com.linyuan.app.ui.SubAgentManagerPanel(act,
                    AsstPanelWiring.subAgentHost(this));
        }
        return subAgentUi;
    }

    String model = "";
    String baseUrl = "";
    String apiKey = "";

    String activeAgent = AGENT_MAIN;

    int thinkLevel = ReasoningNegotiator.LEVEL_MEDIUM;

    final List<AsstMsg> msgs = new ArrayList<>();
    volatile boolean busy = false;

    volatile java.util.concurrent.atomic.AtomicBoolean stopFlag = null;

    Button sendBtn;

    long convId = 0;
    AppDatabase db;
    private int bubbleWidthCache = 0;
    private long lastUserMsgIdForEdit = -1L;

    private LinearLayout msgContainer;
    private ScrollView scroll;
    private FrameLayout downLayer;
    EditText input;
    private TextView thinkBtn;
    private TextView modelLine;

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
            @Override public void onSend() { turnKit.send(); }
            @Override public TextView sheetBtn(String text) { return mkSheetBtn(text); }
        };
    }

    private AsstInputBar.Host makeInputBarHost() {
        return new AsstInputBar.Host() {
            @Override public MainActivity activity() { return act; }
            @Override public boolean busy() { return busy; }
            @Override public void setInput(EditText e) { input = e; }
            @Override public void setSendBtn(Button b) { sendBtn = b; }
            @Override public void onSend() { turnKit.send(); }
            @Override public void stopGenerating() { turnKit.stop(); }
            @Override public void togglePlusPanel() { plusPane.toggle(); }
            @Override public void hidePlusPanel() { plusPane.hide(); }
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
            @Override public void refreshPlusModel() { plusPane.runRefreshModel(); }
            @Override public void refreshModelLine() { AssistantPanel.this.refreshModelLine(); }
        };
    }

    private AsstMsgView.Host makeMsgViewHost() {
        return new AsstMsgView.Host() {
            @Override public MainActivity activity() { return act; }
            @Override public int bubbleMaxWidthPx() {
                if (bubbleWidthCache <= 0) {
                    bubbleWidthCache = (int) (act.dialogWidthPx(0.94F) * 0.85F);
                }
                return bubbleWidthCache;
            }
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
            @Override public void refreshThinkLabel() { thinkBarUi.refreshLabel(thinkBtn); }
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
            @Override public void hidePlusPanel() { plusPane.hide(); }
            @Override public String rolePromptOf(String id) { return AssistantPanel.this.rolePromptOf(id); }
            @Override public String agentName(String id) { return AssistantPanel.this.agentName(id); }
            @Override public String activeAgent() { return activeAgent; }
        };
    }

    private void initConversation() {
        try {
            db = new AppDatabase(act);
            convId = AsstPanelConvIo.resolveConversation(prefs(), db);
            loadMessages();
        } catch (Throwable t) {
            android.util.Log.w(TAG, AssistantText.loadChatFailed(String.valueOf(t)));
        }
    }

    void setConversation(long id) {
        convId = id;
        prefs().edit().putLong("convId", id).apply();
        loadMessages();
        renderMsgs();
    }

    private void loadMessages() {
        msgs.clear();
        lastUserMsgIdForEdit = -1L;
        if (db == null) {
            return;
        }
        int[] seq = {msgSeq};
        lastUserMsgIdForEdit = AsstPanelConvIo.load(db, convId, msgs, seq);
        msgSeq = seq[0];
    }

    void persist(AsstMsg m) {
        long id = AsstPanelConvIo.persist(db, convId, m,
                notBlank(model) ? model : AssistantText.unsetModel());
        if (id > 0 && "user".equals(m.role)) {
            lastUserMsgIdForEdit = id;
        }
    }

    @Override public SharedPreferences prefs() {
        return act.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private void loadConfig() {
        AsstPanelPrefs.load(this, prefs());
    }

    private void saveConfig() {
        AsstPanelPrefs.save(prefs(), model, baseUrl, apiKey, thinkLevel);
    }

    void buildUi() {
        AsstPanelChrome.Shell shell = AsstPanelChrome.build(act);
        scroll = shell.scroll;
        msgContainer = shell.msgContainer;
        downLayer = shell.downLayer;
        modelLine = shell.modelLine;
        scrollWatcher = new AsstScrollWatcher(() -> act, scroll, downLayer);
        scrollWatcher.bind();
        addThinkBar(shell.root);
        LinearLayout inputBar = addInputBar(shell.root);
        plusPane.build(shell.root, inputBar);
        dlg.setContentView(shell.root);
        inputBarUi.applyWindow(dlg);
        refreshModelLine();
        renderMsgs();
        updateSendBtnMode();
    }

    private void addThinkBar(LinearLayout root) {
        thinkBtn = thinkBarUi.addTo(root);
    }

    /** 输入条（输入框 + 发送/＋ 圆钮）挂到 root 上，返回 inputBar 供「＋」面板定位。 */
    private LinearLayout addInputBar(LinearLayout root) {
        return inputBarUi.addTo(root);
    }

    /** 按钮上显示当前模型名；面板没单独设过就显示主对话在用的那个（与发送时一致）。 */
    private void showEditAndResendDialog(final AsstMsg target) {
        convOps.showEditAndResend(target);
    }

    void refreshModelLine() {
        AsstPanelChrome.refreshModelLine(modelLine, model);
    }

    void renderMsgs() {
        msgView.render(msgContainer, msgs, streamingMsg, this::scrollToBottom);
    }

    private AsstScrollWatcher scrollWatcher;

    void scrollToBottom() {
        if (scrollWatcher != null) scrollWatcher.scrollToBottom();
    }

    /** 气泡上半部分：流式状态、思考/工具/记忆折叠区、记忆用量与模型条。 */
    AsstMsg streamingMsg;
    volatile long streamStartMs = 0L;
    volatile String streamPhase = null;
    final android.os.Handler uiTicker =
            new android.os.Handler(android.os.Looper.getMainLooper());
    final Runnable statusTick = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            paintLiveStatus();
            uiTicker.postDelayed(this, 1000);
        }
    };

    void paintLiveStatus() {
        msgView.paintLiveStatus(streamingMsg, streamPhase, streamStartMs);
    }


    void updateSendBtnMode() {
        AsstPanelChrome.updateSendBtn(this);
    }

    /** 主助手工具 + 当前子智能体工具 + 子智能体管理工具，合成一份清单。 */
    private JSONArray buildAssistantToolsForTurn() throws Exception {
        return AsstPanelWiring.buildTools(this);
    }

    /** Host 适配器入口：转发到私有的一轮对话线程。 */
    void startAssistantTurnFromHost(AsstMsg am, String sendText, String promptText,
                                     List<AppDatabase.MessageItem> hist, String imgB64) {
        startAssistantChat(am, sendText, promptText, hist, imgB64);
    }

    /** worker 线程：拼设置与提示词、跑一轮带工具的流式对话、落库并复位状态。 */
    private void startAssistantChat(final AsstMsg am, final String sendText, final String promptText,
                                    final List<AppDatabase.MessageItem> hist, final String imgB64) {
        new Thread(() -> {
            AiClient.bindGenerationToken(stopFlag);
            final AsstTurnKit.StreamPainter listener = turnKit.new StreamPainter(am);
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
                                  AsstTurnKit.StreamPainter listener) throws Exception {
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
        return AsstPanelPrefs.agentExists(id);
    }

    public String agentName(String id) {
        return AsstPanelPrefs.agentName(id);
    }

    public String callerName(String id) {
        return AsstPanelPrefs.callerName(id);
    }

    String rolePromptOf(String id) {
        return AsstPanelPrefs.rolePromptOf(prefs(), id);
    }

    void saveRolePrompt(String id, String text) {
        AsstPanelPrefs.saveRolePrompt(prefs(), id, text);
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
        return AsstTimerJobs.collect();
    }

    @Override public int stopTimerJob(String who) { return SubAgentRunner.stopJobs(who, false); }

    static List<String> defaultGrantedTools() {
        return AsstToolGrants.defaults();
    }

    private void showMainToolPicker(final Runnable onSaved) {
        AsstPanelWiring.showMainToolPicker(this, onSaved);
    }

    private void showAsstProviderManager(final Runnable onChanged) {
        AsstPanelWiring.showAsstProviderManager(this, onChanged);
    }

    private void showRolePromptDialog(final String agentId, final String aName,
                                      final Runnable onSaved) {
        AsstPanelWiring.showRolePromptDialog(this, agentId, aName, onSaved);
    }


    TextView mkSheetBtn(String text) {
        return com.linyuan.app.ui.AsstFormKit.sheetButton(act, act, text);
    }

    public void show() { dlg.show(); }
}
