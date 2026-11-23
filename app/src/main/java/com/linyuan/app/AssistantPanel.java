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

    private final List<ChatMsg> msgs = new ArrayList<>();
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

    private static class ChatMsg {
        String role;
        String text;
        String thinking;
        String toolLog;
        String memoryLog;
        String memUse;
        String docBody;
        java.util.List<String> imgPaths;
        int seq;
        long dbId = -1L;
        long createdAt = 0L;
        String model;
        int totalTokens;
        String audioPath;
        ChatMsg(String role, String text) { this.role = role; this.text = text; }
    }

    public AssistantPanel(MainActivity act) {
        this.act = act;
        this.dlg = new Dialog(act);
        loadConfig();
        initConversation();
        buildUi();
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
            ChatMsg m = new ChatMsg(it.role, "");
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

    private void parseStored(ChatMsg m, String stored) {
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

    private void persist(ChatMsg m) {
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

        refillInputWidth();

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
        bindScrollWatcher(root);
    }

    private void addThinkBar(LinearLayout root) {
        LinearLayout thinkBar = new LinearLayout(act);
        thinkBar.setGravity(Gravity.CENTER_VERTICAL);
        thinkBar.setMinimumHeight(act.dp(48));

        // 输入框上方这个按钮：外观与主对话那个一致（模型名卡片），
        // 点开是**思考档位滑杆**（与主对话同一个弹窗）。
        // 服务商/模型的选择在加号面板里，不在这里重复（用户 2026-10-15 定）。
        thinkBtn = new TextView(act);
        thinkBtn.setTextColor(act.col(R.color.accent));
        thinkBtn.setTextSize(13);
        thinkBtn.setBackgroundResource(R.drawable.model_btn_card);
        thinkBtn.setGravity(Gravity.CENTER);
        thinkBtn.setPadding(act.dp(14), 0, act.dp(14), 0);
        thinkBtn.setOnClickListener(v -> pickThinkLevel());
        thinkBar.addView(thinkBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, act.dp(28)));
        refreshThinkLabel();

        thinkBar.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));

        root.addView(thinkBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** 输入条（输入框 + 发送/＋ 圆钮）挂到 root 上，返回 inputBar 供「＋」面板定位。 */
    private LinearLayout addInputBar(LinearLayout root) {
        LinearLayout inputBar = buildInputBarShell();
        input = buildAsstInput();
        inputBar.addView(input, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        wireAsstInput();
        Button send = buildAsstSendButton();
        sendBtn = send;
        inputBar.addView(send, new LinearLayout.LayoutParams(act.dp(32), act.dp(32)));
        attachInputBar(root, inputBar);
        return inputBar;
    }

    private LinearLayout buildInputBarShell() {
        LinearLayout inputBar = new LinearLayout(act);
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setGravity(Gravity.CENTER_VERTICAL);
        inputBar.setBackgroundResource(R.drawable.input_bar_soft);
        inputBar.setClipToOutline(true);
        inputBar.setClipChildren(true);
        inputBar.setClipToPadding(true);
        // 高度与主对话输入条一致（用户 2026-10-15：「框不要那么大，缩小一些」）。
        // 主对话那边是 layout minHeight=46dp，这里原来是 58dp，视觉上明显更大。
        inputBar.setMinimumHeight(act.dp(46));
        inputBar.setPadding(act.dp(16), act.dp(5), act.dp(6), act.dp(5));
        return inputBar;
    }

    private EditText buildAsstInput() {
        input = new EditText(act);
        input.setHint(AssistantText.inputHint());
        input.setTextColor(act.col(R.color.text));
        input.setHintTextColor(act.col(R.color.muted));
        input.setTextSize(15);
        input.setBackgroundColor(0x00000000);
        input.setGravity(Gravity.CENTER_VERTICAL);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setMaxLines(6);
        input.setMinLines(1);
        input.setPadding(0, act.dp(6), 0, act.dp(6));
        input.setVerticalScrollBarEnabled(true);
        input.setOnEditorActionListener((v, actionId, ev) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                onSend();
                return true;
            }
            return false;
        });
        return input;
    }

    private void wireAsstInput() {
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void afterTextChanged(android.text.Editable e) {
                updateSendBtnMode();
                if (!input.getText().toString().trim().isEmpty()) hideAsstPlusPanel();
            }
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
        });
        input.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) hideAsstPlusPanel();
        });
    }

    private Button buildAsstSendButton() {
        Button send = new Button(act);
        send.setText("");
        send.setTextColor(act.col(R.color.onAccent));
        send.setTextSize(14);
        send.setTypeface(null, Typeface.BOLD);
        send.setAllCaps(false);
        send.setBackgroundResource(R.drawable.ic_plus_ring);
        send.setMinWidth(0);
        send.setMinHeight(0);
        send.setPadding(0, 0, 0, 0);
        send.setOnClickListener(v -> {
            if (busy) stopGenerating();
            else if (input.getText().toString().trim().isEmpty()) toggleAsstPlusPanel();
            else onSend();
        });
        return send;
    }

    private void attachInputBar(LinearLayout root, LinearLayout inputBar) {
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.setMargins(0, act.dp(6), 0, act.dp(4));
        root.addView(inputBar, ilp);
    }

    private void applyAsstWindow() {
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = act.dialogWidthPx(0.94F);
            lp.height = (int) (act.getResources().getDisplayMetrics().heightPixels * 0.88f);
            dlg.getWindow().setAttributes(lp);
        }
    }

    private void refillInputWidth() {

    }

    private void showEditAndResendDialog(final ChatMsg target) {
        if (target == null) return;
        if (busy) { act.toast(AssistantText.busyToast()); return; }
        AsstDialogs.showEditAndResend(asstDialogUi(), target.text, () -> busy,
                newText -> deleteFromAndResend(target, newText));
    }

    private AsstDialogs.Ui asstDialogUi() {
        return new AsstDialogs.Ui() {
            @Override public android.app.Activity activity() { return act; }

            @Override public int dp(int value) { return act.dp(value); }

            @Override public int col(int colorRes) { return act.col(colorRes); }

            @Override public int dialogWidthPx(float fraction) { return act.dialogWidthPx(fraction); }

            @Override public TextView mkSheetBtn(String text) {
                return AssistantPanel.this.mkSheetBtn(text);
            }

            @Override public void toast(String msg) { act.toast(msg); }
        };
    }

    private void deleteFromAndResend(ChatMsg target, String newText) {
        if (db == null) db = new AppDatabase(act);
        try {
            db.deleteMessagesInConversationFrom(convId, target.dbId, true);
        } catch (Throwable t) {
            act.toast(AssistantText.deleteOldFailed(String.valueOf(t.getMessage())));
            return;
        }
        loadMessages();
        renderMsgs();

        input.setText(newText);
        input.setSelection(input.getText().length());
        onSend();
    }

    private void showHistoryList() {
        AsstHistoryDialog.show(asstHistoryHost());
    }

    private AsstHistoryDialog.Host asstHistoryHost() {
        return new AsstHistoryDialog.Host() {
            @Override public android.app.Activity activity() { return act; }

            @Override public int dp(int value) { return act.dp(value); }

            @Override public int col(int colorRes) { return act.col(colorRes); }

            @Override public int dialogWidthPx(float fraction) { return act.dialogWidthPx(fraction); }

            @Override public boolean busy() { return busy; }

            @Override public long currentConversationId() { return convId; }

            @Override public List<AppDatabase.ConversationSummary> listConversations() {
                if (db == null) db = new AppDatabase(act);
                return db.listAssistantConversations();
            }

            @Override public void switchConversation(long conversationId) {
                setConversation(conversationId);
            }

            @Override public void confirmDelete(AppDatabase.ConversationSummary s,
                                                Runnable refresh, Dialog dlg) {
                confirmDeleteConversation(s, refresh, dlg);
            }

            @Override public void editNote(AppDatabase.ConversationSummary s, Runnable refresh) {
                showEditNoteDialog(s, refresh);
            }

            @Override public void toast(String msg) { act.toast(msg); }
        };
    }

    private void showEditNoteDialog(final AppDatabase.ConversationSummary s, final Runnable onSaved) {
        AsstDialogs.showEditNote(asstDialogUi(), s.note, note -> {
            try {
                db.updateConversationNote(s.conversationId, note, true);
                act.toast(note.isEmpty() ? AssistantText.noteCleared() : AssistantText.noteSaved());
            } catch (Throwable t) {
                act.toast(AssistantText.saveFailed(String.valueOf(t.getMessage())));
            }
        }, onSaved);
    }

    private void confirmDeleteConversation(final AppDatabase.ConversationSummary s,
                                           final Runnable onSaved, final Dialog dlg) {
        act.showStyledConfirm(AssistantText.deleteConversationTitle(),
                AssistantText.deleteConversationMessage(s.count),
                CommonLabels.delete(), true, () -> {
                    try {
                        db.deleteAssistantConversation(s.conversationId);
                        act.toast(AssistantText.deletedToast());
                    } catch (Throwable t) {
                        act.toast(AssistantText.deleteFailed(String.valueOf(t.getMessage())));
                        return;
                    }
                    if (s.conversationId == convId) {
                        List<AppDatabase.ConversationSummary> rest = db.listAssistantConversations();
                        setConversation(rest.isEmpty()
                                ? db.getFreshAssistantConversationId()
                                : rest.get(0).conversationId);
                    }
                    if (onSaved != null) onSaved.run();
                    if (db.listAssistantConversations().isEmpty() && dlg != null) dlg.dismiss();
                });
    }

    private void pickAttachmentForPanel(int kind) {
        if (input == null) return;

        act.setAttachmentTarget(input);
        if (kind == 0) act.launchCameraForAttachment();
        else if (kind == 1) act.openGalleryForAttachment();
        else act.pickDocumentForAttachment();
    }

    /** 按钮上显示当前模型名；面板没单独设过就显示主对话在用的那个（与发送时一致）。 */
    private void refreshThinkLabel() {
        if (thinkBtn == null) return;
        String m = notBlank(model) ? model : act.currentChatModelLabel();
        thinkBtn.setText(notBlank(m) ? shortModel(m) : AssistantText.pickModel());
    }

    /**
     * 思考档位滑杆：与主对话同一个弹窗（用户 2026-10-15 定）。
     *
     * <p>模型清单来源（用户 2026-10-19 定）：**主助手只看设置页的全局服务商**
     * （`asstFirst=false`）。「子智能体服务商」（原「助手服务商」，2026-10-20 更名）
     * 是**子智能体专用**的，不该出现在主助手这里 —— 加号面板的「选模型」同样只列全局服务商。
     */
    private void pickThinkLevel() {
        final String effBase = notBlank(baseUrl) ? baseUrl.trim() : act.currentChatBaseUrl();
        final String effModel = notBlank(model) ? model.trim() : act.currentChatModelLabel();
        final MainActivity.ProviderRef ref = act.providerByBaseUrl(effBase, false, effModel);
        final ThinkLevelPicker.ModelSource src = (ref == null || ref.models.isEmpty())
                ? null : new ThinkLevelPicker.ModelSource() {
            @Override public java.util.List<String> models() { return ref.models; }

            @Override public String current() {
                return notBlank(model) ? model.trim() : act.currentChatModelLabel();
            }

            @Override public void pick(String m) {
                model = m;
                // 选完把服务商钉在这一个上：之前"跟随主对话"的话，
                // 主对话以后换了服务商，这个模型可能在新服务商里不存在。
                if (notBlank(ref.baseUrl)) {
                    baseUrl = ref.baseUrl;
                    apiKey = ref.apiKey == null ? "" : ref.apiKey;
                }
                saveConfig();
                refreshThinkLabel();
                if (refreshPlusModel != null) refreshPlusModel.run();
                refreshModelLine();
                act.toast(AssistantText.assistantWillUse(m));
            }
        };
        act.showThinkLevelSlider(thinkLevel,
                notBlank(model) ? shortModel(model) : act.currentChatModelLabel(),
                src,
                lv -> {
                    thinkLevel = ReasoningNegotiator.clampLevel(lv);
                    saveConfig();
                });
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
        msgContainer.removeAllViews();
        liveThinking = liveTools = liveMemory = liveBody = null;
        liveStatus = null;
        if (msgs.isEmpty()) {

            TextView empty = new TextView(act);
            empty.setText(AssistantText.emptyChat());
            empty.setTextColor(act.col(R.color.faint));
            empty.setTextSize(13);
            empty.setLineSpacing(act.dp(3), 1.2f);
            empty.setPadding(act.dp(8), act.dp(16), act.dp(8), act.dp(16));
            msgContainer.addView(empty);
            return;
        }
        for (ChatMsg m : msgs) msgContainer.addView(buildMsgView(m));
        scrollToBottom();
    }

    private boolean userTouching = false;
    private Button scrollDownBtn;

    private void scrollToBottom() {
        scroll.post(() -> {
            if (userTouching) return;
            scroll.fullScroll(View.FOCUS_DOWN);
        });
    }

    private void bindScrollWatcher(LinearLayout root) {
        attachScrollTouchWatcher();
        createScrollDownButton();
        attachScrollDownVisibilityWatcher();
    }

    /** 手指按住期间不自动贴底；松手/取消 1.2 秒后才恢复贴底。 */
    private void attachScrollTouchWatcher() {
        scroll.setOnTouchListener((v, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) userTouching = true;
            else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                    || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                scroll.postDelayed(() -> { userTouching = false; }, 1200);
            }
            return false;
        });
    }

    /** 右下角「↓」悬浮按钮：点了就取消触摸态、直接贴底并自我隐藏。 */
    private void createScrollDownButton() {
        scrollDownBtn = new Button(act);
        scrollDownBtn.setText("↓");
        scrollDownBtn.setTextColor(act.col(R.color.text));
        scrollDownBtn.setTextSize(14);
        scrollDownBtn.setAllCaps(false);
        scrollDownBtn.setBackgroundResource(R.drawable.fab_accent);
        scrollDownBtn.setMinWidth(0);
        scrollDownBtn.setMinHeight(0);
        scrollDownBtn.setPadding(0, 0, 0, 0);
        scrollDownBtn.setVisibility(View.GONE);
        scrollDownBtn.setOnClickListener(v -> {
            userTouching = false;
            scroll.fullScroll(View.FOCUS_DOWN);
            scrollDownBtn.setVisibility(View.GONE);
        });
        android.widget.FrameLayout.LayoutParams blp = new android.widget.FrameLayout.LayoutParams(
                act.dp(40), act.dp(40));
        blp.gravity = Gravity.BOTTOM | Gravity.END;
        blp.setMargins(0, 0, act.dp(10), act.dp(10));
        downLayer.addView(scrollDownBtn, blp);
    }

    /** 滚离底部超过 80dp 才显示「↓」，回到附近就收起。 */
    private void attachScrollDownVisibilityWatcher() {
        scroll.getViewTreeObserver().addOnScrollChangedListener(() -> {
            if (scrollDownBtn == null) return;
            View child = scroll.getChildAt(0);
            if (child == null) return;
            int diff = child.getBottom() - (scroll.getHeight() + scroll.getScrollY());
            scrollDownBtn.setVisibility(diff > act.dp(80) ? View.VISIBLE : View.GONE);
        });
    }

    private View buildMsgView(ChatMsg m) {
        boolean isUser = "user".equals(m.role);
        boolean live = (m == streamingMsg);

        LinearLayout row = buildMsgRow(isUser);
        MaxWidthLinearLayout bubble = buildMsgBubble(isUser);

        final String tagBase = "asst" + m.seq + "_";
        final boolean hasThinking = notBlank(m.thinking);
        final String timeText = timeTextOf(m);

        LinearLayout headerInfoCard = null;
        if (!isUser && hasThinking) {
            headerInfoCard = act.buildInfoCard(timeText, tokenTextOf(m));
        }

        addMsgSections(bubble, m, tagBase, isUser, live, headerInfoCard);
        addMsgBody(bubble, m, tagBase, isUser, live);

        makeToolLogClickable(bubble, tagBase + "tools");

        if (isUser && m.dbId > 0 && m.dbId == lastUserMsgIdForEdit) {
            bubble.setOnClickListener(v -> showEditAndResendDialog(m));
        }

        row.addView(bubble);
        addMsgFooter(bubble, m, isUser, live, hasThinking, timeText);
        return wrapMsgRow(row);
    }

    /** 一条消息的横向行：用户靠右、助手靠左。 */
    private LinearLayout buildMsgRow(boolean isUser) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setGravity(isUser ? Gravity.END : Gravity.START);
        return row;
    }

    /** 气泡本体：限宽、圆角背景、内边距。 */
    private MaxWidthLinearLayout buildMsgBubble(boolean isUser) {
        MaxWidthLinearLayout bubble = new MaxWidthLinearLayout(act);
        bubble.setMaxWidthPx(bubbleMaxWidthPx());
        bubble.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setBackgroundResource(isUser ? R.drawable.bubble_user : R.drawable.bubble_ai);
        bubble.setElevation(act.dp(1));
        bubble.setPadding(act.dp(15), act.dp(11), act.dp(15), act.dp(11));
        return bubble;
    }

    /** 外层竖向容器：整行下方留 10dp。 */
    private LinearLayout wrapMsgRow(LinearLayout row) {
        LinearLayout wrapper = new LinearLayout(act);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.setMargins(0, 0, 0, act.dp(10));
        wrapper.setLayoutParams(wlp);
        wrapper.addView(row);
        return wrapper;
    }

    /** 气泡上半部分：流式状态、思考/工具/记忆折叠区、记忆用量与模型条。 */
    private void addMsgSections(LinearLayout bubble, ChatMsg m, String tagBase,
                              boolean isUser, boolean live, LinearLayout headerInfoCard) {
        final boolean hasThinking = notBlank(m.thinking);
        final boolean hasTools = notBlank(m.toolLog);
        final boolean hasMemory = notBlank(m.memoryLog);
        final boolean hasMemUse = notBlank(m.memUse);

        if (live && !isUser) {
            TextView st = new TextView(act);
            st.setText(AssistantText.preparingStatus());
            st.setTextColor(act.col(R.color.muted));
            st.setTextSize(11);
            st.setPadding(act.dp(2), 0, 0, act.dp(4));
            st.setTag("liveStatus");
            bubble.addView(st);
            liveStatus = st;
        }

        if (!isUser && hasThinking) {
            act.addFoldedSection(bubble, tagBase + "think", AssistantText.thinkingSection(),
                    m.thinking, act.col(R.color.accentBright), 0x0F2F6BE6, true, false,
                    headerInfoCard);
            if (live) liveThinking = bubble.findViewWithTag("sectionBody_" + tagBase + "think");
        }
        if (!isUser && hasTools) {
            act.addFoldedSection(bubble, tagBase + "tools", toolSectionTitle(m.toolLog),
                    m.toolLog, act.col(R.color.searchAccent), 0x14E8791A, true, true);
            if (live) liveTools = bubble.findViewWithTag("sectionBody_" + tagBase + "tools");
        }
        if (!isUser && hasMemory) {
            act.addFoldedSection(bubble, tagBase + "mem", AssistantText.memorySection(),
                    m.memoryLog, act.col(R.color.muted), 0x0F8A8A8A, true, false);
            if (live) liveMemory = bubble.findViewWithTag("sectionBody_" + tagBase + "mem");
        }
        if (!isUser && hasMemUse) {
            TextView mu = new TextView(act);
            mu.setText(AssistantText.memUsed(m.memUse));
            mu.setTextColor(act.col(R.color.muted));
            mu.setTextSize(11);
            mu.setPadding(act.dp(4), act.dp(2), 0, act.dp(2));
            bubble.addView(mu);
        }

        boolean hasUpper = !isUser && (hasThinking || hasTools || hasMemory);
        if (hasUpper) {
            com.linyuan.app.ui.ReplyHeaderView.add(act, act.dp(1), act.col(R.color.accent),
                    act.buildModelChip(modelNameOf(m)), bubble);
        }
    }

    /** 气泡正文：普通文本、长回复折叠、图片附件与文档折叠区。 */
    /** 气泡正文：普通文本、长回复折叠、图片附件与文档折叠区。 */
    private void addMsgBody(LinearLayout bubble, ChatMsg m, String tagBase, boolean isUser, boolean live) {
        final String raw = m.text == null ? "" : m.text;

        TextView body = new TextView(act);
        body.setTextIsSelectable(!isUser);
        if (isUser) {
            addUserBody(bubble, body, raw);
        } else if (raw.isEmpty() && live) {
            addLivePlaceholder(bubble, body);
        } else if (raw.length() > LONG_REPLY_CHARS && !live) {
            addLongReply(bubble, raw);
        } else {
            addAiBody(bubble, body, raw);
        }
        if (live) liveBody = body;

        addInlineImages(bubble, m);

        if (notBlank(m.docBody)) {
            act.addFoldedSection(bubble, tagBase + "doc", AssistantText.docSection(),
                    m.docBody, act.col(R.color.accent), 0x0F2F6BE6, true, true);
        }
    }

    private void addUserBody(LinearLayout bubble, TextView body, String raw) {
            body.setText(raw);
            body.setTextColor(act.col(R.color.userBubbleText));
            body.setTextSize(15);
            body.setLineSpacing(0f, 1.18f);
            bubble.addView(body);
    }

    private void addLivePlaceholder(LinearLayout bubble, TextView body) {
            body.setText("…");
            body.setTextColor(act.col(R.color.muted));
            body.setTextSize(15);
            body.setTag("livePlaceholder");
            bubble.addView(body);
            liveBody = body;
    }

    private void addLongReply(LinearLayout bubble, String raw) {
            LinearLayout head = new LinearLayout(act);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            final TextView toggle = new TextView(act);
            toggle.setText(AssistantText.longReplyHead(raw.length()));
            toggle.setTextColor(act.col(R.color.accent));
            toggle.setTextSize(12);
            toggle.setTypeface(null, Typeface.BOLD);
            head.addView(toggle);
            bubble.addView(head);

            TextView inner = new TextView(act);
            inner.setTextIsSelectable(true);
            inner.setText(MarkdownRenderer.render(raw,
                    act.col(R.color.aiBubbleText), act.col(R.color.muted),
                    act.col(R.color.accent), false));
            inner.setTextColor(act.col(R.color.aiBubbleText));
            inner.setTextSize(15);
            inner.setLineSpacing(0f, 1.18f);
            inner.setVisibility(View.GONE);
            ScrollView box = act.wrapLiveScroll(inner, 460);
            box.setVisibility(View.GONE);
            bubble.addView(box);
            toggle.setOnClickListener(v -> {
                boolean show = box.getVisibility() != View.VISIBLE;
                box.setVisibility(show ? View.VISIBLE : View.GONE);
                toggle.setText(AssistantText.longReplyHead(raw.length(), show));
            });
    }

    private void addAiBody(LinearLayout bubble, TextView body, String raw) {
            body.setText(MarkdownRenderer.render(raw,
                    act.col(R.color.aiBubbleText), act.col(R.color.muted),
                    act.col(R.color.accent), false));
            body.setTextColor(act.col(R.color.aiBubbleText));
            body.setTextSize(15);
            body.setLineSpacing(0f, 1.18f);
            bubble.addView(body);
    }

    private void addInlineImages(LinearLayout bubble, ChatMsg m) {
        if (m.imgPaths != null && !m.imgPaths.isEmpty()) {
            for (String p : m.imgPaths) {
                final String path = p;
                java.io.File f = new java.io.File(path);
                if (!f.exists()) continue;
                android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeFile(path);
                if (bm == null) continue;
                android.widget.ImageView iv = new android.widget.ImageView(act);
                iv.setImageBitmap(bm);
                iv.setAdjustViewBounds(true);
                iv.setScaleType(android.widget.ImageView.ScaleType.FIT_START);
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                ip.topMargin = act.dp(6);
                iv.setLayoutParams(ip);
                iv.setOnClickListener(v -> act.showFullscreenImage(path));
                bubble.addView(iv);
            }
        }
    }

    /** 气泡底部：用户消息时间、AI 消息的时间/token 信息卡。 */
    private void addMsgFooter(LinearLayout bubble, ChatMsg m, boolean isUser, boolean live,
                              boolean hasThinking, String timeText) {
        LinearLayout infoRow = new LinearLayout(act);
        infoRow.setOrientation(LinearLayout.HORIZONTAL);
        infoRow.setGravity(Gravity.CENTER_VERTICAL);
        infoRow.setPadding(act.dp(6), act.dp(4), act.dp(6), 0);
        if (isUser) {
            TextView time = new TextView(act);
            time.setText(timeText);
            time.setTextColor(act.fade(act.col(R.color.userBubbleText), 0xB3));
            time.setTextSize(11);
            infoRow.addView(time);
        } else if (!hasThinking && !live) {
            infoRow.addView(act.buildInfoCard(timeText, tokenTextOf(m)));
        }
        if (infoRow.getChildCount() > 0) {
            bubble.addView(infoRow);
        }
    }

    private static final int LONG_REPLY_CHARS = 1500;

    private String toolSectionTitle(String toolLog) {
        return com.linyuan.app.core.ToolCallSummary.title(toolLog);
    }

    private void makeToolLogClickable(View bubble, String tag) {
        View body = bubble.findViewWithTag("sectionBody_" + tag);
        if (!(body instanceof TextView)) return;
        TextView tv = (TextView) body;
        CharSequence cs = act.buildColoredToolLog(tv.getText() == null ? "" : tv.getText().toString());
        tv.setText(cs);
        tv.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        tv.setClickable(true);
        tv.setFocusable(true);
    }

    private String timeTextOf(ChatMsg m) {
        if (m.createdAt > 0) return nowTimeText(m.createdAt);
        return nowTimeText();
    }

    private String modelNameOf(ChatMsg m) {
        return notBlank(m.model) ? m.model : effectiveModelName();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private String tokenTextOf(ChatMsg m) {
        if (m.totalTokens > 0) return m.totalTokens + " tok";
        return act.estimateTokens(m.text == null ? "" : m.text) + " tok";
    }

    private String nowTimeText() {
        return nowTimeText(System.currentTimeMillis());
    }

    private String nowTimeText(long millis) {
        return com.linyuan.app.core.RelativeTime.clock(millis);
    }

    private String effectiveModelName() {
        return notBlank(model) ? model : AssistantText.unsetModel();
    }

    private ChatMsg streamingMsg;
    private TextView liveThinking, liveTools, liveMemory, liveBody;
    private TextView liveStatus;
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
        TextView v = liveStatus;
        if (v == null) return;
        ChatMsg am = streamingMsg;
        String phase = streamPhase;
        String s;
        if (phase != null) {
            s = phase;
        } else if (am != null && notBlank(am.text)) {
            s = AssistantText.generating(am.text.length());
        } else if (am != null && notBlank(am.thinking)) {
            s = AssistantText.thinkingNow();
        } else {
            s = AssistantText.preparingNow();
        }
        long sec = streamStartMs <= 0 ? 0
                : (System.currentTimeMillis() - streamStartMs) / 1000;
        if (sec > 0) s += " · " + sec + "s";
        v.setText(AssistantText.statusPrefix() + s);
    }

    private class PanelStreamListener implements AiClient.StreamListener {
        private final ChatMsg am;
        private boolean materialized = false;
        private long lastPaintMs = 0;

        PanelStreamListener(ChatMsg am) { this.am = am; }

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

            if (liveThinking == null && notBlank(am.thinking)) { renderMsgs(); return; }
            if (liveTools == null && notBlank(am.toolLog)) { renderMsgs(); return; }
            if (liveMemory == null && notBlank(am.memoryLog)) { renderMsgs(); return; }
            if (notBlank(am.text) && liveBody != null
                    && "livePlaceholder".equals(liveBody.getTag())) { renderMsgs(); return; }

            if (liveThinking != null) liveThinking.setText(am.thinking == null ? "" : am.thinking);
            if (liveTools != null) liveTools.setText(am.toolLog == null ? "" : am.toolLog);
            if (liveMemory != null) liveMemory.setText(am.memoryLog == null ? "" : am.memoryLog);
            if (notBlank(am.text) && liveBody != null) liveBody.setText(am.text);
            paintLiveStatus();
            scrollToBottom();
        }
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

        final ChatMsg am = beginAssistantTurn(text, imagePath, docBody);
        final String imgB64 = imagePath == null ? null : act.readImageAsBase64(imagePath);
        final String sendText = docBody == null ? text
                : text + AssistantText.docBlockPrefix() + docBody;
        final String promptText = text;
        updateSendBtnMode();

        final List<AppDatabase.MessageItem> hist = buildConversationHistory();

        startAssistantChat(am, sendText, promptText, hist, imgB64);
    }

    /** 本条用户消息落库、插入助手占位、进入 busy 与状态轮询；返回助手占位消息。 */
    private ChatMsg beginAssistantTurn(String text, String imagePath, String docBody) {
        input.setText("");
        final ChatMsg um = new ChatMsg("user", text);
        um.seq = ++msgSeq;
        um.imgPaths = imagePath == null ? null : new ArrayList<>(java.util.Collections.singletonList(imagePath));
        um.docBody = docBody;
        msgs.add(um);
        persist(um);
        final ChatMsg am = new ChatMsg("assistant", "");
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
            ChatMsg m = msgs.get(i);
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
    private void startAssistantChat(final ChatMsg am, final String sendText, final String promptText,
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

    private void runAssistantTurn(final ChatMsg am, final String sendText, final String promptText,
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

    private void applyAssistantChatResult(final ChatMsg am, AiClient.ChatResult r,
                                          AssistantToolHandler handler) {
        if (r != null) {
            if (r.content != null && !r.content.trim().isEmpty()) am.text = r.content.trim();
            if (r.reasoning != null && !r.reasoning.trim().isEmpty()) am.thinking = r.reasoning;
            if (r.toolLog != null && !r.toolLog.trim().isEmpty()) am.toolLog = r.toolLog;
            am.memoryLog = handler.memoryLog();
        }
    }

    private void applyAssistantChatOutcome(final ChatMsg am, AiClient.ChatResult r) {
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

    private void handleAssistantChatFailure(final ChatMsg am, Throwable t) {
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
        grid.removeAllViews();
        List<View> cells = new ArrayList<>();
        // 「主助手」卡搬去第一页那个按钮了（用户 2026-10-20 定），这个位置让给「感知树」
        // （感知树原来在第三页）；「助手的工具」并进「主助手」弹窗，不再单独一张卡。
        cells.add(perceptionCell());
        cells.add(subAgentsCell(refresh));
        cells.add(rolePromptCell(refresh));
        cells.add(asstProviderCell(refresh));
        cells.add(timerCell(refresh));

        final int cols = 2;
        final int cardH = act.dp(44);
        for (int i = 0; i < cells.size(); i += cols) {
            int n = Math.min(cols, cells.size() - i);
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < n; j++) {
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        0, cardH, 1f);
                if (j < n - 1) clp.setMarginEnd(act.dp(6));
                row.addView(cells.get(i + j), clp);
            }
            if (n < cols) {
                row.addView(new View(act), new LinearLayout.LayoutParams(
                        0, cardH, 1f));
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, cardH);
            rlp.setMargins(0, 0, 0, act.dp(6));
            grid.addView(row, rlp);
        }
    }

    /** 感知树（原来在第三页的按钮；用户 2026-10-20 让挪到第二页原来「主助手」卡的位置）。 */
    private View perceptionCell() {
        View card = mkAgentCard(AssistantText.perceptionTitle(), AssistantText.openHint(), false, true);
        card.setOnClickListener(v -> {
            hideAsstPlusPanel();
            act.openPerceptionRecords();
        });
        return card;
    }

    /**
     * 「主助手」弹窗（用户 2026-10-20 定）：点第一页那个按钮弹出来，里面两件事 ——
     * 「服务商 / 模型」和「助手的工具授权」。点哪一行再弹它自己的弹窗，
     * 返回时只退一层（都是 Dialog，系统天然一层一层退）。
     */
    private void showAsstHubDialog() {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildAsstHubShell();
        addAsstProviderRow(root);
        addAsstToolRow(root);
        addAsstHubCloseRow(d, root);
        showAsstHubWindow(d, root);
    }

    /** 弹窗外壳：竖向卡片 + 标题「主助手」。 */
    private LinearLayout buildAsstHubShell() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(act.col(R.color.surface));
        bg.setCornerRadius(act.dp(18));
        bg.setStroke(act.dp(1), act.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(act.dp(14), act.dp(12), act.dp(14), act.dp(10));

        TextView title = new TextView(act);
        title.setText(AssistantText.hubTitle());                       // 不带机器人表情（用户 2026-10-20 定）
        title.setTextColor(act.col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
        return root;
    }

    /** ① 服务商 / 模型（从第一页那个位置搬进来）。 */
    private void addAsstProviderRow(LinearLayout root) {
        final String[] mo = {model}, bo = {baseUrl}, ko = {apiKey};
        View provCard = mkAgentCard(AssistantText.providerCardTitle(),
                notBlank(model) ? shortModel(model) : AssistantText.followMain(), false, true);
        provCard.setOnClickListener(v -> act.showProviderModelPicker(mo, bo, ko, () -> {
            model = mo[0]; baseUrl = bo[0]; apiKey = ko[0];
            saveConfig();
            refreshThinkLabel();
            refreshModelLine();
            act.toast(AssistantText.assistantWillUse(model));
        }));
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, act.dp(48));
        c1.setMargins(0, act.dp(10), 0, 0);
        root.addView(provCard, c1);
    }

    /** ② 助手的工具授权（原来第二页那张单独的卡，并进来）。 */
    private void addAsstToolRow(LinearLayout root) {
        View toolCard = mkAgentCard(AssistantText.toolCardTitle(),
                AssistantText.toolCountSub(mainGrantedTools().size()), false, true);
        toolCard.setOnClickListener(v -> showMainToolPicker(null));
        LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, act.dp(48));
        c2.setMargins(0, act.dp(6), 0, 0);
        root.addView(toolCard, c2);
    }

    /** 底部「关闭」按钮（右对齐）。 */
    private void addAsstHubCloseRow(Dialog d, LinearLayout root) {
        TextView close = mkSheetBtn(CommonLabels.close());
        close.setOnClickListener(v -> d.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, act.dp(10), 0, 0);
        clp.gravity = Gravity.END;
        root.addView(close, clp);
    }

    /** 透明底、固定宽度、按内容高，然后弹出。 */
    private void showAsstHubWindow(Dialog d, LinearLayout root) {
        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = act.dialogWidthPx(0.88F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
        d.show();
    }

    private View mkAgentCard(String title, String sub, boolean current, boolean action) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(act.col(R.color.bg));
        cb.setCornerRadius(act.dp(14));
        cb.setStroke(act.dp(current ? 2 : 1),
                act.col(current ? R.color.accent : R.color.border));
        card.setBackground(cb);
        card.setPadding(act.dp(9), act.dp(6), act.dp(9), act.dp(6));
        card.setMinimumHeight(act.dp(44));

        TextView t = new TextView(act);
        t.setText(title);
        t.setTextColor(act.col(current || action ? R.color.accent : R.color.text));
        t.setTextSize(13);
        t.setTypeface(null, Typeface.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(t);

        TextView s = new TextView(act);
        s.setText(sub);
        s.setTextColor(act.col(R.color.muted));
        s.setTextSize(10);
        s.setPadding(0, act.dp(2), 0, 0);
        s.setMaxLines(1);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(s);
        return card;
    }

    private View subAgentsCell(final Runnable refresh) {
        int n = SubAgentStore.list(act, activeAgent).size();
        String sub = AssistantText.subAgentsSub(n);
        View card = mkAgentCard(AssistantText.subAgentsTitle(), sub, false, true);
        card.setOnClickListener(v -> subAgentUi().showManager(activeAgent, refresh));
        return card;
    }

    private View rolePromptCell(final Runnable refresh) {
        final String rp = rolePromptOf(activeAgent);
        String sub = AssistantText.roleSub(notBlank(rp));
        View card = mkAgentCard(AssistantText.roleCardTitle(), sub, false, true);
        card.setOnClickListener(v ->
                showRolePromptDialog(activeAgent, agentName(activeAgent), refresh));
        return card;
    }

    private View asstProviderCell(final Runnable refresh) {
        int n = AsstProviderStore.list(act).size();
        String sub = AssistantText.asstProviderSub(n);
        View card = mkAgentCard(AssistantText.asstProviderTitle(), sub, false, true);
        card.setOnClickListener(v -> showAsstProviderManager(refresh));
        return card;
    }

    /**
     * 「定时」卡片：主助手自己按时醒来干活。
     * 右边挂一个红色小气泡显示"没看过的失败次数"（跟微信那个一个意思）。
     */
    private View timerCell(final Runnable refresh) {
        View card = mkAgentCard(AssistantText.timerTitle(), timerSubtitle(), false, true);
        final FrameLayout wrap = new FrameLayout(act);
        wrap.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        attachTimerUnseenDot(wrap);
        wrap.setOnClickListener(v -> showTimerSheet(refresh));
        return wrap;
    }

    /** 卡片副标题：开关状态 + 时间点/自排数量。 */
    private String timerSubtitle() {
        boolean on = AssistTimerStore.enabled(act);
        List<String> times = AssistTimerStore.times(act);
        int selfN = AssistTimerStore.selfList(act).size();
        String sub;
        if (!on) {
            sub = AssistantText.timerOff();
        } else if (times.isEmpty() && selfN == 0) {
            sub = AssistantText.timerOnNoTime();
        } else if (times.isEmpty()) {
            sub = AssistantText.timerSelfOnly(selfN);
        } else {
            StringBuilder s = new StringBuilder();
            if (!times.isEmpty()) {
                s.append(AssistantText.timerTimes(times.size()));
                String days = AssistTimerStore.daysRaw(act);
                s.append(AssistantText.timerDays(days));
            }
            if (selfN > 0) {
                if (s.length() > 0) s.append(" · ");
                s.append(AssistantText.timerSelfJobs(selfN));
            }
            sub = s.toString();
        }
        return sub;
    }

    /** 没看过的失败次数红点，叠在卡片右上角。 */
    private void attachTimerUnseenDot(FrameLayout wrap) {
        int unseen = AssistTimerStore.failUnseen(act);
        if (unseen > 0) {
            TextView dot = new TextView(act);
            dot.setText(unseen > 99 ? AssistantText.dotCap() : String.valueOf(unseen));
            dot.setTextColor(act.col(R.color.onAccent));
            dot.setTextSize(9);
            dot.setTypeface(null, Typeface.BOLD);
            dot.setGravity(Gravity.CENTER);
            GradientDrawable db = new GradientDrawable();
            db.setColor(act.col(R.color.danger));
            db.setCornerRadius(act.dp(999));
            dot.setBackground(db);
            int w = act.dp(16);
            dot.setMinWidth(w);
            dot.setMinimumWidth(w);
            dot.setPadding(act.dp(4), 0, act.dp(4), 0);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, w);
            dlp.gravity = Gravity.END | Gravity.TOP;
            dlp.setMargins(0, act.dp(-4), act.dp(2), 0);
            wrap.addView(dot, dlp);
        }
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
        String raw = prefs().getString("mainTools", "");
        // 定时任务三件套 2026-10-17 从主助手剥离：老 prefs 里存着也要排掉，不然它还拿得到
        {
            List<String> cleaned = new ArrayList<>();
            for (String t : SubAgentStore.subList(raw)) {
                if (!SubAgentToolCatalog.isMainChatOnly(t)) cleaned.add(t);
            }
            if (cleaned.size() != SubAgentStore.subList(raw).size()) {
                StringBuilder sb = new StringBuilder();
                for (String t : cleaned) {
                    if (sb.length() > 0) sb.append(",");
                    sb.append(t);
                }
                prefs().edit().putString("mainTools", sb.toString()).apply();
                raw = sb.toString();
            }
        }
        List<String> l = SubAgentStore.subList(raw);
        if (l.isEmpty()) {
            l.addAll(defaultGrantedTools());
        } else {
            // 老用户存的是旧列表：新加的工具（比如第一三九轮的 schedule_self）
            // 不在里面，不补的话他永远拿不到。这里按"清单里新出现的一律补上"处理，
            // 用户在工具授权里**主动取消勾选**的则尊重他的选择（记在 mainToolsOff）。
            List<String> off = SubAgentStore.subList(prefs().getString("mainToolsOff", ""));
            for (String t : defaultGrantedTools()) {
                if (!l.contains(t) && !off.contains(t)) l.add(t);
            }
        }
        return l;
    }

    /** 工具授权弹窗保存时调用：把"这次没勾的"记下来，别在下次读取时又给补回来。 */
    @Override public void saveGrantedTools(List<String> sel) {
        StringBuilder sb = new StringBuilder();
        for (String t : sel) {
            if (sb.length() > 0) sb.append(",");
            sb.append(t);
        }
        StringBuilder off = new StringBuilder();
        for (String t : defaultGrantedTools()) {
            if (!sel.contains(t)) {
                if (off.length() > 0) off.append(",");
                off.append(t);
            }
        }
        prefs().edit()
                .putString("mainTools", sb.toString())
                .putString("mainToolsOff", off.toString())
                .apply();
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
        return SubAgentToolCatalog.grantableNames(false);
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
        AsstDialogs.showRolePrompt(asstDialogUi(), aName, rolePromptOf(agentId),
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
        TextView b = new TextView(act);
        b.setText(text);
        b.setTextColor(act.col(R.color.text));
        b.setTextSize(12);
        b.setBackgroundResource(R.drawable.btn_secondary);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setPadding(act.dp(10), act.dp(6), act.dp(10), act.dp(6));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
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
