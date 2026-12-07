package com.linyuan.app;

import com.linyuan.app.assistant.AssistAutoRunner;
import com.linyuan.app.perception.PerceptionView;
import com.linyuan.app.ui.UiHost;
import com.linyuan.app.ui.WorkSoundUi;
import com.linyuan.app.tools.AccessibilityToolHandler;
import com.linyuan.app.tools.AppControlToolHandler;
import com.linyuan.app.tools.BrowserToolHandler;
import com.linyuan.app.tools.DiaryToolHandler;
import com.linyuan.app.tools.DocumentToolHandler;
import com.linyuan.app.tools.FileManagerToolHandler;
import com.linyuan.app.tools.GroupReadToolHandler;
import com.linyuan.app.tools.HistoryToolHandler;
import com.linyuan.app.tools.ImageToolHandler;
import com.linyuan.app.tools.IntentToolHandler;
import com.linyuan.app.tools.MapToolHandler;
import com.linyuan.app.tools.MemoryPlans;
import com.linyuan.app.tools.MemoryToolHandler;
import com.linyuan.app.tools.PhoneQueryToolHandler;
import com.linyuan.app.tools.PhoneToolHandler;
import com.linyuan.app.tools.ScreenshotToolHandler;
import com.linyuan.app.tools.SystemToolHandler;
import com.linyuan.app.tools.TapScriptToolHandler;
import com.linyuan.app.tools.TapRecordingSession;
import com.linyuan.app.tools.TaskToolHandler;
import com.linyuan.app.tools.ToolHost;
import com.linyuan.app.tools.WebLinkToolHandler;
import com.linyuan.app.tools.WebToolHandler;
import com.linyuan.app.tools.SubAgentToolCatalog;
import com.linyuan.app.ui.AmapMapPanel;
import com.linyuan.app.ui.BrowserIslandView;
import com.linyuan.app.ui.BrowserPanel;
import com.linyuan.app.ui.DshPickers;
import com.linyuan.app.ui.DshTaskCard;
import com.linyuan.app.core.AmapHolder;
import com.linyuan.app.core.AppNameResolver;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.AssistantPromptBlocks;
import com.linyuan.app.core.ProviderPickerPlans;
import com.linyuan.app.core.SearchBackfill;
import com.linyuan.app.core.SettingsForm;
import com.linyuan.app.core.SettingsLoader;
import com.linyuan.app.core.SettingsPrefs;
import com.linyuan.app.core.SettingsValues;
import com.linyuan.app.core.SpeechText;
import com.linyuan.app.core.SystemPromptText;
import com.linyuan.app.core.TextBudget;
import com.linyuan.app.core.TokenUsagePlan;
import com.linyuan.app.core.DocExtractor;
import com.linyuan.app.core.Fmt;
import com.linyuan.app.core.ImeSwitcher;
import com.linyuan.app.core.VoiceprintGate;
import com.linyuan.app.core.SecretBox;
import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.core.TaskScheduler;
import com.linyuan.app.ui.GalleryView;
import com.linyuan.app.ui.ImageGenSectionView;
import com.linyuan.app.ui.IslandBridge;
import com.linyuan.app.ui.PlusWebLinksPage;
import com.linyuan.app.ui.WindowChrome;
import com.linyuan.app.ui.InputPlusSheet;
import com.linyuan.app.ui.MarkdownRenderer;
import com.linyuan.app.ui.AuxSettingsBinder;
import com.linyuan.app.ui.EditResendDialog;
import com.linyuan.app.ui.FoldedSectionBuilder;
import com.linyuan.app.ui.MemorySettingsBinder;
import com.linyuan.app.ui.MessageBodyView;
import com.linyuan.app.ui.MessageFooterView;
import com.linyuan.app.ui.MessageMediaViews;
import com.linyuan.app.ui.MessagePlayControls;
import com.linyuan.app.ui.MessageSectionsView;
import com.linyuan.app.ui.SystemPromptEditorDialog;
import com.linyuan.app.ui.MaskedFieldMenu;
import com.linyuan.app.ui.PromptPreviewPanel;
import com.linyuan.app.ui.PhoneAwarenessSection;
import com.linyuan.app.ui.ProviderPicker;
import com.linyuan.app.ui.SavedLoginsDialog;
import com.linyuan.app.ui.StyledDialogs;
import com.linyuan.app.ui.ThinkLevelPicker;
import com.linyuan.app.ui.MaxHeightScrollView;
import com.linyuan.app.ui.LiveProcessBubble;
import com.linyuan.app.ui.MaxWidthLinearLayout;
import com.linyuan.app.ui.MessageListRenderer;
import com.linyuan.app.ui.NestedLimitScrollView;
import com.linyuan.app.ui.RippleView;
import com.linyuan.app.ui.SwipePages;
import com.linyuan.app.ui.TapRecorderOverlay;
import com.linyuan.app.ui.TokenUsagePanel;
import com.linyuan.app.ui.TokenUsageDialog;
import com.linyuan.app.ui.ThinkLevelSlider;
import com.linyuan.app.ui.WaveformView;
import com.linyuan.app.ui.WebLinkDialogs;
import com.linyuan.app.chat.ChatSendPipeline;
import com.linyuan.app.ui.AttachmentSlots;
import com.linyuan.app.voice.SpeechPlayback;
import com.linyuan.app.perception.MemoryDim;
import com.linyuan.app.groupchat.AutoReply;
import com.linyuan.app.groupchat.AutoReplyNotice;
import com.linyuan.app.groupchat.AutoReplyRule;
import com.linyuan.app.groupchat.ChatNotifier;
import com.linyuan.app.groupchat.ContactsHelper;
import com.linyuan.app.groupchat.GroupChatManager;
import com.linyuan.app.groupchat.PhoneAwareness;
import com.linyuan.app.assistant.AssistTimer;
import com.linyuan.app.assistant.AsstProviderStore;
import com.linyuan.app.assistant.ManageSubAgentTool;
import com.linyuan.app.assistant.SubAgentRunner;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.voice.ImeTypingChannel;
import com.linyuan.app.voice.OfflineAsr;
import com.linyuan.app.voice.CallSession;
import com.linyuan.app.voice.VoiceActivityDetector;
import com.linyuan.app.voice.VoiceInputFlow;
import com.linyuan.app.voice.VoiceprintManager;
import com.linyuan.app.voice.WorkSound;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.AiWebSearch;
import com.linyuan.app.ai.AiWebFetch;
import com.linyuan.app.ai.ImageGen;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.data.AssistantMemory;
import com.linyuan.app.data.BackupFlow;
import com.linyuan.app.data.CompactionPrompt;
import com.linyuan.app.data.Compactor;
import com.linyuan.app.data.DraftStore;
import com.linyuan.app.data.EmbeddingClient;
import com.linyuan.app.data.MemoryConsolidator;
import com.linyuan.app.data.MemoryExtractor;
import com.linyuan.app.data.MemoryScoring;
import com.linyuan.app.data.PerceptionStore;
import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.DocKnowledgeWriter;
import com.linyuan.app.data.StartupRepairs;
import com.linyuan.app.dsh.DshToolHandler;
import com.linyuan.app.dsh.DshClient;
import com.linyuan.app.dsh.DshControl;
import com.linyuan.app.dsh.DshStore;
import com.linyuan.app.dsh.DshNotifier;
import android.Manifest;
import android.app.NotificationManager;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import android.os.Environment;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity implements com.linyuan.app.ui.UiHost, com.linyuan.app.assistant.SubAgentHost, com.linyuan.app.ui.HistoryPanel.Host, com.linyuan.app.ui.DocsPanel.Host, com.linyuan.app.ui.TaskPanel.Host, com.linyuan.app.ui.MemoryPanel.Host {

    private static final int PERMISSION_RECORD_AUDIO = 1001;
    private static final int PERMISSION_CAMERA = 1002;

    private static final int PERMISSION_PHONE_AWARENESS = 1003;

    private boolean pendingCameraLaunch = false;
    static final String PREFS = "voice_companion";

    AppDatabase db;
    private AudioManager audioManager;
    private ExecutorService executor = Executors.newSingleThreadExecutor();

    private static java.lang.ref.WeakReference<MainActivity> sCurrent;

    /** 后台（定时任务/定时激活）用：还活着的主助手实例，没有就 null。 */
    public static MainActivity current() {
        MainActivity a = sCurrent == null ? null : sCurrent.get();
        if (a == null || a.isFinishing() || a.isDestroyed()) return null;
        return a;
    }

    /**
     * 后台要把主助手拉起来（用户定案：定时任务/定时激活必须用完整版助手，不做残缺版兜底）。
     *
     * <p>本 App 有 SYSTEM_ALERT_WINDOW（悬浮球/灵动岛），所以从后台 startActivity 是允许的。
     * 拉起来最多等 ~12 秒（onCreate 里会写 sCurrent），起不来返回 null 由调用方如实报失败。
     */
    public static MainActivity wake(Context ctx) {
        MainActivity a = current();
        if (a != null) return a;
        try {
            android.content.Intent i = new android.content.Intent(ctx, MainActivity.class);
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                    | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP);
            ctx.startActivity(i);
        } catch (Throwable t) {
            android.util.Log.w("VC_TASK", com.linyuan.app.core.FeatureLogText.taskStartFailed(t.getMessage()));
            return null;
        }
        for (int i = 0; i < 24; i++) {
            try { Thread.sleep(500L); } catch (InterruptedException ie) { return null; }
            a = current();
            if (a != null) {
                android.util.Log.i("VC_TASK", com.linyuan.app.core.FeatureLogText.taskStartedAfter((i + 1) * 500));
                return a;
            }
        }
        return null;
    }

    static boolean toggleCallFromOutside() {
        MainActivity a = sCurrent == null ? null : sCurrent.get();
        if (a == null || a.isFinishing() || a.isDestroyed()) return false;
        a.runOnUiThread(() -> a.callSession().toggle());
        return true;
    }

    static android.content.Intent launchIntent(Context ctx) {
        android.content.Intent i = new android.content.Intent(ctx, MainActivity.class);
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return i;
    }
    Handler mainHandler = new Handler(Looper.getMainLooper());

    <T> T withTimeout(java.util.concurrent.Callable<T> call, long timeoutMs, String what) {
        final java.util.concurrent.FutureTask<T> ft = new java.util.concurrent.FutureTask<>(call);
        Thread t = new Thread(ft, "vc-timeout");
        t.setDaemon(true);
        t.start();
        try {
            return ft.get(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.TimeoutException te) {
            ft.cancel(true);
            android.util.Log.w("VC_TIMEOUT", com.linyuan.app.core.FeatureLogText.operationTimeout(what, timeoutMs));
            return null;
        } catch (Throwable e) {
            return null;
        }
    }

    /** 只读的"预览实测"单独一条线程：它几毫秒就能算完，但排在那条公共单线程队列后面时
     *  会被记忆提取那种整条 LLM 请求卡住（用户 2026-10-16 报"上下文用量点开有点慢"）。 */
    private java.util.concurrent.ExecutorService probeExecutor = null;

    private void bgProbe(Runnable task) {
        if (task == null) return;
        if (probeExecutor == null || probeExecutor.isShutdown() || probeExecutor.isTerminated()) {
            probeExecutor = java.util.concurrent.Executors.newSingleThreadExecutor();
        }
        try {
            probeExecutor.execute(task);
        } catch (java.util.concurrent.RejectedExecutionException ignored) { }
    }

    @Override public void bgExecute(Runnable task) {
        if (task == null) return;
        if (executor == null) return;
        if (executor.isShutdown() || executor.isTerminated()) return;
        try {
            executor.execute(task);
        } catch (java.util.concurrent.RejectedExecutionException e) {

            android.util.Log.i("VC_LIFE", com.linyuan.app.core.BackgroundRunText.taskDropped(e.getMessage()));
        }
    }
    AppSettings settings = new AppSettings();
    private com.linyuan.app.assistant.SubAgentHosts.Provider subAgentHostProvider;
    private String systemPrompt;
    private String temperature = "0.6";
    private String maxTokens = "4000";
    private String topP = "1.0";


    private int currentTab = 0;

    private String interruptedReplyText = null;
    private float interruptedPlayedRatio = 0f;

    private String pendingResumeText = null;
    String lastSearchSessionResults = null;

    View callPanel;
    private View messagePanel;
    View memoryPanel;

    View docsPanel;

    View galleryPanel;
    View settingsPanel;
    private TextView statusText;
    private TextView headerTitle;
    private View headerActions;
    private View settingsBackBar;
    private Button settingsBackButton;
    private TextView settingsBackTitle;
    private TextView liveTranscript;
    private LinearLayout knowledgeListContainer;
    private Button importDocButton;

    private Button exportMemoryBackupButton;
    private Button importMemoryBackupButton;

    private Button shareMemoryBackupButton;
    private static final int REQ_IMPORT_DOC = 2004;

    TextView settingsHint;
    ScrollView callScroll;
    ScrollView messageScroll;
    private View knowledgeScroll;
    private LinearLayout callMessagesContainer;
    private LinearLayout messagesContainer;
    private EditText textInput;
    private Button newChatButton;
    private Button historyButton;

    long currentConversationId = 0;

    private long generatingConversationId = 0;

    private android.os.PowerManager.WakeLock chatWakeLock;

    private void acquireChatWakeLock() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm == null) return;
            if (chatWakeLock == null) {
                chatWakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK,
                        "linyuan:main_chat");
                chatWakeLock.setReferenceCounted(false);
            }
            if (!chatWakeLock.isHeld()) {
                chatWakeLock.acquire(2 * 3600_000L);
                android.util.Log.i("VC_CHAT", com.linyuan.app.core.BackgroundRunText.wakeLockAcquired());
            }
        } catch (Exception e) {
            android.util.Log.w("VC_CHAT", com.linyuan.app.core.BackgroundRunText.wakeLockFailed(e.getMessage()));
        }
    }

    private void releaseChatWakeLock() {
        try {
            if (chatWakeLock != null && chatWakeLock.isHeld()) {
                chatWakeLock.release();
                android.util.Log.i("VC_CHAT", com.linyuan.app.core.BackgroundRunText.wakeLockReleased());
            }
        } catch (Exception ignored) { }
    }
    private View progressBubbleView = null;
    private TextView progressStepText = null;

    int thinkLevel = 1;
    boolean isGenerating = false;

    private java.util.concurrent.atomic.AtomicBoolean generatingStop = null;

    View inputPlusPanel = null;
    boolean userScrolling = false;
    View scrollDownArrow = null;

    private final java.util.List<Long> lastInjectedMemoryIds = new java.util.ArrayList<>();

    private EditText settingsApiKey;

    EditText settingsLanguage;
    EditText settingsRate;
    EditText settingsSystemPrompt;
    EditText settingsTemperature;
    EditText settingsMaxTokens;
    EditText settingsTopP;
    Switch settingsThinkingSwitch;
    private Switch settingsDarkThemeSwitch;

    EditText settingsFrequencyPenalty;
    EditText settingsPresencePenalty;
    Switch settingsMemoryEnabledSwitch;
    Switch settingsMemoryUseVectorSwitch;
    Switch settingsMemoryUseLlmExtractSwitch;
    Switch settingsEntityEnabledSwitch;
    EditText settingsMemoryTimeDecay;
    EditText settingsEmbeddingModel;
    EditText settingsEmbeddingBaseUrl;
    EditText settingsEmbeddingApiKey;
    EditText settingsConnectTimeout;
    EditText settingsReadTimeout;
    EditText settingsMemoryExtractMaxTokens;
    EditText settingsMemoryExtractTemperature;
    EditText settingsMemoryWeightImportance;
    EditText settingsMemoryWeightVector;
    EditText settingsMemoryWeightTime;
    EditText settingsContextBudgetTokens;
    EditText settingsMemoryStoreBudgetTokens;
    EditText settingsShortTermBudgetTokens;
    EditText settingsSelfStoreBudgetTokens;
    EditText settingsMemorySearchLimit;
    EditText settingsMaxToolIterations;
    Switch settingsUseMemoryToolsSwitch;
    Switch settingsWebSearchSwitch;
    Switch settingsGroupNotifySwitch;
    Switch settingsChatNotifySwitch;
    TextView settingsGroupSoundButton;
    TextView settingsChatSoundButton;
    TextView settingsGroupSoundTest;
    TextView settingsChatSoundTest;
    EditText settingsSearchKeyPool;
    EditText settingsPoolCooldown;
    TextView settingsPoolStatus;
    EditText settingsWebSearchApiUrl;

    EditText settingsSearchBaseUrl;
    EditText settingsSearchApiKey;
    EditText settingsSearchCount;
    EditText settingsSearchFreshness;
    EditText settingsSearchMinGap;
    EditText settingsSearchPerMinute;
    private String lastToolLog = "";

    private int lastTotalTokens = 0;

    /** 最近一次请求模型自报的 prompt 占用（含 system + 工具 + 历史 + 本条消息）。
     *  故意不在 afterAiReply 里清零 —— 弹窗通常在两次请求之间打开，清掉就永远显示 0。 */
    private int lastContextTokens = 0;

    private final java.util.List<String> lastGenImagePaths = new java.util.ArrayList<>();

    private volatile String lastGenImageModel = "";
    GroupChatManager groupChat;
    private EditText gmAttachTarget = null;
    private RippleView rippleView;

    EditText settingsVisionBaseUrl;
    EditText settingsVisionModel;
    android.widget.Switch settingsVisionUseMain;
    EditText settingsVisionApiKey;

    EditText settingsAmapApiKey;
    private Button sendButton;
    private static final int REQ_PICK_IMAGE = 2002;
    private static final int REQ_TAKE_PHOTO = 2003;
    private android.net.Uri pendingCameraUri = null;
    private static final int REQ_DOC_SEND = 2005;

    private ChatSendPipeline sendPipeline;

    private ChatSendPipeline sendPipeline() {
        if (sendPipeline == null) sendPipeline = new ChatSendPipeline(chatSendHost());
        return sendPipeline;
    }

    private ChatSendPipeline.Host chatSendHost() {
        return new ChatSendPipeline.Host() {
            @Override public Context context() { return MainActivity.this; }
            @Override public AppDatabase db() { return db; }
            @Override public AppSettings settings() { return settings; }
            @Override public DocKnowledgeWriter.Host knowledgeHost() { return MainActivity.this.knowledgeHost(); }
            @Override public void runInBackground(Runnable task) { bgExecute(task); }
            @Override public void runOnUi(Runnable task) { runOnUiThread(task); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public void setStatus(String text) { statusText.setText(text); }
            @Override public boolean isGenerating() { return isGenerating; }
            @Override public void beginGenerating() {
                isGenerating = true;
                acquireChatWakeLock();
                generatingStop = new java.util.concurrent.atomic.AtomicBoolean(false);
                updateSendButtonMode();
            }
            @Override public void resetGenerating() {
                isGenerating = false;
                generatingStop = null;
                updateSendButtonMode();
            }
            @Override public boolean callActive() { return callSession().isActive(); }
            @Override public String inputText() { return textInput.getText().toString(); }
            @Override public void clearInputText() { textInput.setText(""); }
            @Override public void handleUserText(String text) { MainActivity.this.handleUserText(text); }
            @Override public void handleUserTextWithDoc(String prompt, String docContent, boolean truncated) {
                MainActivity.this.handleUserTextWithDoc(prompt, docContent, truncated);
            }
            @Override public void handleUserTextWithImage(String text, String imageB64) {
                MainActivity.this.handleUserTextWithImage(text, imageB64);
            }
            @Override public long conversationId() { return currentConversationId; }
            @Override public void setGeneratingConversationId(long id) { generatingConversationId = id; }
            @Override public void renderAllMessages() { MainActivity.this.renderAllMessages(); }
            @Override public boolean hasAttachments() { return !slots().isEmpty(); }
            @Override public java.util.List<AttachmentSlots.Attach> takeAttachments() { return slots().takeAll(); }
        };
    }

    private MainMediaIntake mediaIntake;

    private MainMediaIntake mediaIntake() {
        if (mediaIntake == null) mediaIntake = new MainMediaIntake(mediaIntakeHost());
        return mediaIntake;
    }

    private MainMediaIntake.Host mediaIntakeHost() {
        return new MainMediaIntake.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public AppDatabase db() { return toolDb(); }
            @Override public AppSettings settings() { return settings; }
            @Override public void runInBackground(Runnable task) { bgExecute(task); }
            @Override public void runOnUi(Runnable task) { runOnUiThread(task); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public void startForResult(Intent intent, int requestCode) { startActivityForResult(intent, requestCode); }
            @Override public void requestPermissions(String[] permissions, int requestCode) { MainActivity.this.requestPermissions(permissions, requestCode); }
            @Override public boolean hasPermission(String permission) { return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED; }
            @Override public int reqTakePhoto() { return REQ_TAKE_PHOTO; }
            @Override public int reqPickImage() { return REQ_PICK_IMAGE; }
            @Override public int reqDocSend() { return REQ_DOC_SEND; }
            @Override public int reqImportDoc() { return REQ_IMPORT_DOC; }
            @Override public int permissionCamera() { return PERMISSION_CAMERA; }
            @Override public boolean pendingCameraLaunch() { return pendingCameraLaunch; }
            @Override public void setPendingCameraLaunch(boolean value) { pendingCameraLaunch = value; }
            @Override public android.net.Uri pendingCameraUri() { return pendingCameraUri; }
            @Override public void setPendingCameraUri(android.net.Uri uri) { pendingCameraUri = uri; }
            @Override public void setAttachmentTarget(EditText target) { gmAttachTarget = target; }
            @Override public EditText attachmentTarget() { return gmAttachTarget; }
            @Override public void addAttachment(String kind, String path, String name) { MainActivity.this.addAttachment(kind, path, name); }
            @Override public void appendToGroupInput(EditText target, String text) { groupChat.appendToInput(target, text); }
            @Override public void setStatusText(String text) { statusText.setText(text); }
            @Override public void loadKnowledgeUi() { MainActivity.this.loadKnowledgeUi(); }
            @Override public void handleDocSend(Intent data) { docImportFlow.handle(data); }
        };
    }

    private MemoryPromptAssembler memoryPrompt;

    private MemoryPromptAssembler memoryPrompt() {
        if (memoryPrompt == null) memoryPrompt = new MemoryPromptAssembler(memoryPromptHost());
        return memoryPrompt;
    }

    private MemoryPromptAssembler.Host memoryPromptHost() {
        return new MemoryPromptAssembler.Host() {
            @Override public Context context() { return MainActivity.this; }
            @Override public AppSettings settings() { return settings; }
            @Override public AppDatabase db() { return db; }
            @Override public com.linyuan.app.data.KnowledgeSearch knowledgeSearch() { return knowledgeSearch; }
            @Override public java.util.List<Long> lastInjectedMemoryIds() { return lastInjectedMemoryIds; }
            @Override public boolean previewNoSideEffects() { return previewNoSideEffects; }
            @Override public String previewPromptOverride() { return previewPromptOverride; }
            @Override public int longTermBudget() { return MainActivity.this.longTermBudget(); }
            @Override public int assistantPartitionBudget() { return MainActivity.this.assistantPartitionBudget(); }
            @Override public String longTermBlockTitle() { return MainActivity.this.longTermBlockTitle(); }
            @Override public String storeFor(String store, boolean assistant) { return MainActivity.this.storeFor(store, assistant); }
            @Override public double displayScore(AppDatabase.MemoryItem item) { return MainActivity.this.displayScore(item); }
            @Override public int estimateTokens(String s) { return MainActivity.this.estimateTokens(s); }
            @Override public long currentConversationId() { return currentConversationId; }
            @Override public String dshStateLabel() { return dshControl().dshStateLabel(DshClient.get(MainActivity.this).state()); }
        };
    }

    private MainChatMedia chatMedia;

    private MainChatMedia chatMedia() {
        if (chatMedia == null) chatMedia = new MainChatMedia(chatMediaHost());
        return chatMedia;
    }

    private MainChatMedia.Host chatMediaHost() {
        return new MainChatMedia.Host() {
            @Override public Context context() { return MainActivity.this; }
            @Override public AppSettings settings() { return settings; }
            @Override public AppDatabase db() { return db; }
            @Override public long currentConversationId() { return currentConversationId; }
            @Override public boolean isGenerating() { return isGenerating; }
            @Override public void setGenerating(boolean value) { isGenerating = value; }
            @Override public void setGeneratingConversationId(long id) { generatingConversationId = id; }
            @Override public java.util.concurrent.atomic.AtomicBoolean generatingStop() { return generatingStop; }
            @Override public void setGeneratingStop(java.util.concurrent.atomic.AtomicBoolean stop) { generatingStop = stop; }
            @Override public void acquireChatWakeLock() { MainActivity.this.acquireChatWakeLock(); }
            @Override public void updateSendButtonMode() { MainActivity.this.updateSendButtonMode(); }
            @Override public boolean callActive() { return callSession().isActive(); }
            @Override public void setCallLoading(boolean on) { FloatBallService.postLoading(on); }
            @Override public void showLiveProcess() { MainActivity.this.showLiveProcess(); }
            @Override public void setLiveStatus(String text) { MainActivity.this.setLiveStatus(text); }
            @Override public void runInBackground(Runnable task) { bgExecute(task); }
            @Override public void runOnUi(Runnable task) { runOnUiThread(task); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public void setStatusText(String text) { statusText.setText(text); }
            @Override public void setLiveTranscript(String text) { liveTranscript.setText(text); }
            @Override public void renderAllMessages() { MainActivity.this.renderAllMessages(); }
            @Override public java.util.List<AppDatabase.MessageItem> contextSlice(long anchor) { return contextSlicer.build(anchor); }
            @Override public String inputModeHint() { return MainActivity.this.inputModeHint(); }
            @Override public String trimToBudget(String text, int budget) { return MainActivity.this.trimToBudget(text, budget); }
            @Override public String buildSystemPromptWithMemory(String queryText) { return MainActivity.this.buildSystemPromptWithMemory(queryText); }
            @Override public java.util.List<String> loadMemoryContents(String queryText) { return MainActivity.this.loadMemoryContents(queryText); }
            @Override public org.json.JSONArray buildAllTools() { return MainActivity.this.buildAllTools(); }
            @Override public String handleAllTool(String name, org.json.JSONObject args) throws Exception { return MainActivity.this.handleAllTool(name, args); }
            @Override public int maxToolIterations() { return settings.maxToolIterations > 0 ? settings.maxToolIterations : 500; }
            @Override public boolean mainChatUsesTools() { return MainActivity.this.mainChatUsesTools(); }
            @Override public void appendLiveReasoning(String delta) { MainActivity.this.appendLiveReasoning(delta); }
            @Override public void appendLiveContent(String delta) { MainActivity.this.appendLiveContent(delta); }
            @Override public void appendLiveTool(String name, String summary, boolean start) { MainActivity.this.appendLiveTool(name, summary, start); }
            @Override public void discardLiveRound(String reason) { MainActivity.this.discardLiveRound(reason); }
            @Override public void rememberContextTokens(int tokens) { MainActivity.this.rememberContextTokens(tokens); }
            @Override public void setLastToolLog(String toolLog) { lastToolLog = toolLog; }
            @Override public void setLastTotalTokens(int tokens) { lastTotalTokens = tokens; }
            @Override public void afterAiReply(String content, String reasoning, String userText, String error) { MainActivity.this.afterAiReply(content, reasoning, userText, error); }
            @Override public void removeLiveProcess() { MainActivity.this.removeLiveProcess(); }
            @Override public void removeProgressBubble() { MainActivity.this.removeProgressBubble(); }
            @Override public boolean needsMemoryExtraction(String userText, String reply) { return MainActivity.this.needsMemoryExtraction(userText, reply); }
            @Override public void saveExtractedMemories(String userText, String reply) { MainActivity.this.saveExtractedMemories(userText, reply); }
        };
    }

    private MainChatRunner chatRunner;

    MainChatRunner chatRunner() {
        if (chatRunner == null) chatRunner = new MainChatRunner(chatRunnerHost());
        return chatRunner;
    }

    private MainChatRunner.Host chatRunnerHost() {
        return new ChatRunnerHost();
    }

    private final class ChatRunnerHost implements MainChatRunner.Host {
            @Override public Context context() { return MainActivity.this; }
            @Override public AppSettings settings() { return settings; }
            @Override public AppDatabase db() { return db; }
            @Override public long currentConversationId() { return currentConversationId; }
            @Override public void setGeneratingConversationId(long id) { generatingConversationId = id; }
            @Override public long generatingConversationId() { return generatingConversationId; }
            @Override public boolean isGenerating() { return isGenerating; }
            @Override public void setGenerating(boolean value) { isGenerating = value; }
            @Override public java.util.concurrent.atomic.AtomicBoolean generatingStop() { return generatingStop; }
            @Override public void setGeneratingStop(java.util.concurrent.atomic.AtomicBoolean stop) { generatingStop = stop; }
            @Override public void acquireChatWakeLock() { MainActivity.this.acquireChatWakeLock(); }
            @Override public void releaseChatWakeLock() { MainActivity.this.releaseChatWakeLock(); }
            @Override public void updateSendButtonMode() { MainActivity.this.updateSendButtonMode(); }
            @Override public boolean callActive() { return callSession().isActive(); }
            @Override public void setCallLoading(boolean on) { FloatBallService.postLoading(on); }
            @Override public void renderAllMessages() { MainActivity.this.renderAllMessages(); }
            @Override public void setStatusText(String text) { statusText.setText(text); }
            @Override public void setLiveTranscript(String text) { liveTranscript.setText(text); }
            @Override public void rememberContextTokens(int tokens) { MainActivity.this.rememberContextTokens(tokens); }
            @Override public void showLiveProcess() { MainActivity.this.showLiveProcess(); }
            @Override public void setLiveStatus(String text) { MainActivity.this.setLiveStatus(text); }
            @Override public void appendLiveReasoning(String delta) { MainActivity.this.appendLiveReasoning(delta); }
            @Override public void appendLiveContent(String delta) { MainActivity.this.appendLiveContent(delta); }
            @Override public void appendLiveTool(String name, String summary, boolean start) { MainActivity.this.appendLiveTool(name, summary, start); }
            @Override public void discardLiveRound(String reason) { MainActivity.this.discardLiveRound(reason); }
            @Override public void runInBackground(Runnable task) { bgExecute(task); }
            @Override public void runOnUi(Runnable task) { runOnUiThread(task); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public java.util.List<AppDatabase.MessageItem> contextSlice(long anchor) { return contextSlicer.build(anchor); }
            @Override public String inputModeHint() { return MainActivity.this.inputModeHint(); }
            @Override public String interruptedReplyText() { return interruptedReplyText; }
            @Override public float interruptedPlayedRatio() { return interruptedPlayedRatio; }
            @Override public void clearInterruptedReply() { interruptedReplyText = null; interruptedPlayedRatio = 0f; }
            @Override public String buildSystemPromptWithMemory(String queryText) { return MainActivity.this.buildSystemPromptWithMemory(queryText); }
            @Override public java.util.List<String> loadMemoryContents(String queryText) { return MainActivity.this.loadMemoryContents(queryText); }
            @Override public org.json.JSONArray buildAllTools() { return MainActivity.this.buildAllTools(); }
            @Override public String handleAllTool(String name, org.json.JSONObject args) throws Exception { return MainActivity.this.handleAllTool(name, args); }
            @Override public int maxToolIterations() { return settings.maxToolIterations > 0 ? settings.maxToolIterations : 500; }
            @Override public boolean mainChatUsesTools() { return MainActivity.this.mainChatUsesTools(); }
            @Override public boolean needsMemoryExtraction(String userText, String reply) { return MainActivity.this.needsMemoryExtraction(userText, reply); }
            @Override public void saveExtractedMemories(String userText, String reply) { MainActivity.this.saveExtractedMemories(userText, reply); }
            @Override public String lastToolLog() { return lastToolLog; }
            @Override public void setLastToolLog(String toolLog) { lastToolLog = toolLog; }
            @Override public int lastTotalTokens() { return lastTotalTokens; }
            @Override public void setLastTotalTokens(int tokens) { lastTotalTokens = tokens; }
            @Override public java.util.List<Long> lastInjectedMemoryIds() { return lastInjectedMemoryIds; }
            @Override public String lastGenImageModel() { return lastGenImageModel; }
            @Override public void setLastGenImageModel(String model) { lastGenImageModel = model; }
            @Override public java.util.List<String> takeGeneratedImages() {
                synchronized (lastGenImagePaths) {
                    java.util.List<String> genImgs = new java.util.ArrayList<>(lastGenImagePaths);
                    lastGenImagePaths.clear();
                    return genImgs;
                }
            }
            @Override public void maybeAutoDistill() { if (persona != null) persona.maybeAutoDistill(); }
            @Override public String buildSearchBackfill(String reply) { return SearchBackfill.build(reply, lastSearchSessionResults); }
            @Override public void clearSearchSessionResults() { lastSearchSessionResults = null; }
            @Override public void loadMemoryUi() { MainActivity.this.loadMemoryUi(); }
            @Override public void flushLiveBubble() { liveBubble().flushNow(); }
            @Override public void removeLiveProcess() { MainActivity.this.removeLiveProcess(); }
            @Override public void removeProgressBubble() { MainActivity.this.removeProgressBubble(); }
            @Override public void pushIslandDone() { MainActivity.this.pushIslandDone(); }
            @Override public boolean finishStreamingSpeech() { return playback().finishStreamingSpeech(); }
            @Override public void synthesizeAndPlay(long id, String reply) { playback().synthesizeAndPlay(id, reply); }
    }

    private void sendText() {
        sendPipeline().sendText();
    }

    private AttachmentSlots attachmentSlots;
    private WaveformView waveform;
    private View fullscreenImageOverlay = null;

    private ImageGalleryOverlay galleryOverlay;

    /** 图片全屏查看：单张与相册都在 ImageGalleryOverlay 里，宿主只提供数据与回调。 */
    private ImageGalleryOverlay galleryOverlay() {
        if (galleryOverlay == null) {
            galleryOverlay = new ImageGalleryOverlay(new ImageGalleryOverlay.Host() {
                @Override public Activity activity() { return MainActivity.this; }

                @Override public AppDatabase db() { return db; }

                @Override public long conversationId() { return currentConversationId; }

                @Override public void toast(String text) { MainActivity.this.toast(text); }

                @Override public void scrollToMessage(long msgId) { MainActivity.this.scrollToMessage(msgId); }

                @Override public android.graphics.Bitmap decodeScaled(String path, int maxSide) {
                    return MainActivity.this.decodeScaled(path, maxSide);
                }

                @Override public android.view.ViewGroup contentRoot() {
                    return (android.view.ViewGroup) findViewById(android.R.id.content);
                }

                @Override public View overlayRoot() { return fullscreenImageOverlay; }

                @Override public void setOverlayRoot(View v) { fullscreenImageOverlay = v; }
            });
        }
        return galleryOverlay;
    }

    private WorkSoundUi workSoundUi;

    /** 设置页提示音与工作音：控件读写都在 WorkSoundUi 里，宿主只给控件、偏好与工具方法。 */
    WorkSoundUi workSoundUi() {
        if (workSoundUi == null) {
            workSoundUi = new WorkSoundUi(new WorkSoundUi.Host() {
                @Override public Activity activity() { return MainActivity.this; }

                @Override public <T extends View> T find(int id) { return findViewById(id); }

                @Override public android.content.SharedPreferences prefs() {
                    return getSharedPreferences(PREFS, MODE_PRIVATE);
                }

                @Override public TextView groupSoundButton() { return settingsGroupSoundButton; }

                @Override public TextView chatSoundButton() { return settingsChatSoundButton; }

                @Override public int dp(int v) { return MainActivity.this.dp(v); }

                @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }

                @Override public void toast(String text) { MainActivity.this.toast(text); }

                @Override public void showStyledListPicker(View anchor, String title, String[] items,
                        String[] subs, int currentIndex, java.util.function.IntConsumer onPick) {
                    MainActivity.this.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
                }
            });
        }
        return workSoundUi;
    }

    private ChatModelPicker chatModelPicker;

    /** 输入框上方的模型入口：档位滑杆与服务商列表都在 ChatModelPicker 里。 */
    private ChatModelPicker chatModelPicker() {
        if (chatModelPicker == null) {
            chatModelPicker = new ChatModelPicker(new ChatModelPicker.Host() {
                @Override public Activity activity() { return MainActivity.this; }

                @Override public <T extends View> T find(int id) { return findViewById(id); }

                @Override public com.linyuan.app.core.AppSettings settings() { return settings; }

                @Override public AppDatabase db() { return db; }

                @Override public com.linyuan.app.groupchat.GroupChatManager groupChat() { return groupChat; }

                @Override public android.content.SharedPreferences prefs() {
                    return getSharedPreferences(PREFS, MODE_PRIVATE);
                }

                @Override public int thinkLevel() { return thinkLevel; }

                @Override public void setThinkLevel(int level) { thinkLevel = level; }

                @Override public void setThinkingSwitchChecked(boolean on) {
                    if (settingsThinkingSwitch != null) settingsThinkingSwitch.setChecked(on);
                }

                @Override public ProviderRef providerRef(String baseUrl, boolean asstFirst, String preferModel) {
                    return providerByBaseUrl(baseUrl, asstFirst, preferModel);
                }

                @Override public boolean isDarkTheme() { return MainActivity.this.isDarkTheme(); }

                @Override public int dp(int value) { return MainActivity.this.dp(value); }

                @Override public int col(int resId) { return MainActivity.this.col(resId); }

                @Override public void toast(String text) { MainActivity.this.toast(text); }
            });
        }
        return chatModelPicker;
    }

    private TapRecordingSession tapSession;

    /** 点位录制：会话状态与悬浮层都在 TapRecordingSession 里，宿主只给库、确认框与线程跳板。 */
    private TapRecordingSession tapSession() {
        if (tapSession == null) {
            tapSession = new TapRecordingSession(new TapRecordingSession.Host() {
                @Override public Activity activity() { return MainActivity.this; }

                @Override public AppDatabase db() { return db; }

                @Override public void runUi(Runnable r) { runOnUiThread(r); }

                @Override public boolean alive() { return !isFinishing() && !isDestroyed(); }

                @Override public android.app.Dialog buildConfirm(String title, String message, String confirmText,
                        boolean danger, Runnable onConfirm, Runnable onCancelOrDismiss) {
                    return buildStyledConfirm(title, message, confirmText, danger, onConfirm, onCancelOrDismiss);
                }

                @Override public void toast(String text) { MainActivity.this.toast(text); }

                @Override public String toolOk(String message) { return MainActivity.this.toolOk(message); }

                @Override public String toolErr(String message) { return MainActivity.this.toolErr(message); }
            });
        }
        return tapSession;
    }

    private IslandBridge islandBridge;

    /** 灵动岛推送与工具日志富文本：宿主只提供岛视图、实时正文与打开链接。 */
    private IslandBridge islandBridge() {
        if (islandBridge == null) {
            islandBridge = new IslandBridge(new IslandBridge.Host() {
                @Override public com.linyuan.app.ui.BrowserIslandView island() { return browserIsland(); }

                @Override public String liveContent() { return liveBubble().contentText(); }

                @Override public boolean generating() { return isGenerating; }

                @Override public Activity activity() { return MainActivity.this; }

                @Override public int col(int resId) { return MainActivity.this.col(resId); }

                @Override public void toast(String text) { MainActivity.this.toast(text); }
            });
        }
        return islandBridge;
    }

    private PlusWebLinksPage plusWebLinks;

    /** 「＋」第三页的网页标签与登录账号：页面自持两行状态，宿主给库、按钮与打开动作。 */
    private PlusWebLinksPage plusWebLinks() {
        if (plusWebLinks == null) {
            plusWebLinks = new PlusWebLinksPage(new PlusWebLinksPage.Host() {
                @Override public Activity activity() { return MainActivity.this; }

                @Override public AppDatabase db() {
                    if (db == null) db = new AppDatabase(MainActivity.this);
                    return db;
                }

                @Override public int dp(int value) { return MainActivity.this.dp(value); }

                @Override public int col(int resId) { return MainActivity.this.col(resId); }

                @Override public void toast(String text) { MainActivity.this.toast(text); }

                @Override public void hidePlusPanel() { hideInputPlusPanel(); }

                @Override public void openWebLink(String url) { MainActivity.this.openWebLink(url); }

                @Override public Button ghostBtn(String text) { return MainActivity.this.ghostBtn(text); }

                @Override public Button primaryBtn(String text, int textColor) {
                    return MainActivity.this.primaryBtn(text, textColor);
                }

                @Override public int dialogWidthPx(float fraction) {
                    return MainActivity.this.dialogWidthPx(fraction);
                }

                @Override public void confirmDanger(String title, String message, Runnable onConfirm) {
                    showStyledConfirm(title, message,
                            com.linyuan.app.core.DestructiveConfirmText.deleteButton(), true, onConfirm);
                }
            });
        }
        return plusWebLinks;
    }

    private VoiceInputFlow voiceInput;

    /** 语音输入与 TTS：识别器/录音/TTS 引擎都在 VoiceInputFlow 里，宿主只给控件与线程跳板。 */
    VoiceInputFlow voiceInput() {
        if (voiceInput == null) {
            voiceInput = new VoiceInputFlow(new VoiceInputFlow.Host() {
                @Override public Activity activity() { return MainActivity.this; }
                @Override public com.linyuan.app.core.AppSettings settings() { return settings; }
                @Override public AppDatabase db() { return db; }
                @Override public TextView status() { return statusText; }
                @Override public TextView liveTranscript() { return liveTranscript; }
                @Override public com.linyuan.app.ui.WaveformView waveform() { return waveform; }
                @Override public boolean isGenerating() { return isGenerating; }
                @Override public boolean alive() { return !isFinishing() && !isDestroyed(); }
                @Override public void runUi(Runnable r) { runOnUiThread(r); }
                @Override public void bg(Runnable r) { bgExecute(r); }
                @Override public void toast(String text) { MainActivity.this.toast(text); }
                @Override public void handleUserText(String text) { MainActivity.this.handleUserText(text); }
                @Override public void renderAllMessages() { MainActivity.this.renderAllMessages(); }
                @Override public void markPlaybackIdle() { playback().markIdle(); }
                @Override public void maybeAutoContinue() { MainActivity.this.maybeAutoContinue(); }
                @Override public void callSessionStartListening() { callSession().startListening(); }
                @Override public boolean callSessionActive() { return callSession().isActive(); }
                @Override public int checkPermission(String permission) { return checkSelfPermission(permission); }
                @Override public void requestPermissions(String[] permissions, int code) {
                    MainActivity.this.requestPermissions(permissions, code);
                }
                @Override public int recordAudioRequestCode() { return PERMISSION_RECORD_AUDIO; }
            });
        }
        return voiceInput;
    }

    /** 点网页标签 → 在内置浏览器里打开（跟助手 browser_open 走同一条路）。 */
    private void openWebLink(String url) {
        if (url == null || url.trim().isEmpty()) { toast(com.linyuan.app.core.ExternalActionText.webUrlMissing()); return; }
        try {
            if (browserPanel == null) browserPanel = new BrowserPanel(this);
            browserPanel.openUrl(url, true);
            primeBrowserIsland();
            try { PhoneAwareness.noteInAppStep(this, com.linyuan.app.core.NavigationText.webOpenStep()); } catch (Throwable ignored) { }
        } catch (Throwable t) {
            android.util.Log.w("VC_WEBLINK", com.linyuan.app.core.FeatureLogText.webOpenFailed(t));
            toast(com.linyuan.app.core.ExternalActionText.webOpenFailed(t.getMessage()));
        }
    }

    java.util.Map<String, View> collapseContents = new java.util.HashMap<>();
    java.util.Map<String, TextView> collapseArrows = new java.util.HashMap<>();

    VoiceprintManager voiceprint;
    VoiceprintPanel vrPanel;
    private SettingsFormPanel settingsForm;
    private ToolDispatchPanel tools;

    private ToolDispatchPanel tools() {
        if (tools == null) tools = new ToolDispatchPanel(this);
        return tools;
    }
    private UiChromePanel ui;

    UiChromePanel ui() {
        if (ui == null) ui = new UiChromePanel(this);
        return ui;
    }

    LinearLayout buildInfoCard(String timeText, String tokenText) { return ui().buildInfoCard(timeText, tokenText); }

    void showSystemPromptPreview() { ui().showSystemPromptPreview(); }

    void showSystemPromptFullScreen() { ui().showSystemPromptFullScreen(); }
    private PersonaPanel persona;
    Switch vrEnableSwitch;
    EditText vrThresholdEdit;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        applyNavigationBarInset();

        initCoreServices();
        runOneTimeRepairs();
        rescheduleBackgroundWork();
        bindUiAndInteractions();
        warmUpEngines();
        restoreConversationState();
        attachOverlays();
        initPasteMenus();
        fadeInContent();
    }

    /** 数据库、音频服务、设置与子智能体宿主。 */
    private void initCoreServices() {
        db = new AppDatabase(this);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        StartupRepairs.migrateAuxThinkDefaultsOnce(getSharedPreferences(PREFS, MODE_PRIVATE));   // 必须先于 loadSettings：档位默认值改了，旧值要在这里换算
        settings = loadSettings();
        // 设置面板的控件绑定在 bindViews()，但 runOneTimeRepairs() 会先用到两个只依赖
        // prefs 的迁移方法；面板对象本身必须在这里就绪（L-016 回归修复：否则启动即 NPE）。
        settingsForm = new SettingsFormPanel(this);
        subAgentHostProvider = new com.linyuan.app.assistant.SubAgentHosts.Provider() {
            @Override public com.linyuan.app.assistant.SubAgentHost current() { return MainActivity.current(); }
            @Override public com.linyuan.app.assistant.SubAgentHost wake(android.content.Context c) { return MainActivity.wake(c); }
        };
        com.linyuan.app.assistant.SubAgentHosts.install(subAgentHostProvider);
    }

    /** 各类「只跑一次」的迁移与修补（都自带 once 标记）。 */
    private void runOneTimeRepairs() {
        settingsForm.bumpSearchPerMinuteOnce();
        settingsForm.applySearchLimitSettings();
        DocKnowledgeWriter.repairOnce(db, settings, knowledgeHost(), getSharedPreferences(PREFS, MODE_PRIVATE), executor);
        DocKnowledgeWriter.backfillSentAtOnce(db, knowledgeHost(), getSharedPreferences(PREFS, MODE_PRIVATE), executor);   // 文档卡片要显示「发送时间」，回填老文档
        maybeSleepConsolidate();
        repairMisarchivedOnce();
        AssistantMemory.migrateLegacy(this, db);
        StartupRepairs.migrateMemoryDimsOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE), settings);
        SubAgentStore.ensureBuiltins(this, "main");
        enableGroupSearchOnce();
        cleanupOrphanGmDataOnce();
        StartupRepairs.repairFakeGmThinkingOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE));
        StartupRepairs.repairSplitSessionOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE));
    }

    /** 定时任务 / 助手计时器 / 记忆整理的重排与自动重试。 */
    private void rescheduleBackgroundWork() {
        try { TaskScheduler.rescheduleAll(getApplicationContext()); } catch (Exception ignored) { }
        try { AssistTimer.reschedule(getApplicationContext()); } catch (Exception ignored) { }
        // 记忆整理自动重试：没整理成的（含失败的）进程活着就一直补，不等用户手动扫描。
        try { MemoryConsolidator.get(this, db).startAutoRetry(settings); } catch (Throwable ignored) { }
    }

    /** 视图绑定、大屏适配、屏幕方向策略与交互接线。 */
    private void bindUiAndInteractions() {
        bindViews();

        ui().applyLargeScreenAdaptation();

        applyOrientationPolicy();
        bindInteractions();
        settingsForm.bindValues();
    }

    /** 引擎预热：音效、推理协商、声纹自检与预热、语音识别与 TTS。 */
    private void warmUpEngines() {
        miscOps().warmUpEngines();
    }

    /** 记忆界面、会话 id 与历史回填，然后重绘消息并回到主对话页。 */
    private void restoreConversationState() {
        loadMemoryUi();

        SharedPreferences sessionSp = getSharedPreferences(PREFS, MODE_PRIVATE);
        long savedConv = sessionSp.getLong("lastConversationId", -1);
        if (savedConv < 0) savedConv = sessionSp.getLong("lastSessionStartId", 0);
        currentConversationId = savedConv;

        StartupRepairs.backfillConversationsOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE), currentConversationId);

        StartupRepairs.backfillProfileStoreOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE));

        StartupRepairs.migrateMisstoredSelfOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE));

        StartupRepairs.backfillMemoryEmbeddingsAsync(db, settings, executor);
        renderAllMessages();
        switchTab(0);
    }

    void requestAudioPermissionIfNeeded() { voiceInput().requestAudioPermissionIfNeeded(); }

    void applyTtsRate() { voiceInput().applyTtsRate(); }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (permissions == null) return;
        if (requestCode == PERMISSION_RECORD_AUDIO) {

            voiceInput().handleRecordAudioPermission(permissions, grantResults);
        } else if (requestCode == PERMISSION_PHONE_AWARENESS) {

            refreshPhoneAwarenessStatus();
        } else if (requestCode == PERMISSION_CAMERA) {
            boolean cameraOk = false, storageOk = true;
            for (int i = 0; i < permissions.length; i++) {
                boolean granted = grantResults.length > i && grantResults[i] == PackageManager.PERMISSION_GRANTED;
                if (Manifest.permission.CAMERA.equals(permissions[i])) cameraOk = granted;
                if (Manifest.permission.WRITE_EXTERNAL_STORAGE.equals(permissions[i])) storageOk = granted;
            }
            if (pendingCameraLaunch) {
                pendingCameraLaunch = false;
                if (cameraOk && storageOk) {
                    launchCameraNow();
                } else {
                    toast(com.linyuan.app.core.FeatureGateText.cameraPermission());
                }
            }
        }
    }

    /** dsh 伴生服务、悬浮球/后台岛、下拉箭头、主题与触摸监听。 */
    private void attachOverlays() {
        DshCompanionService.start(this);
        dshControl().handleDshIntent(getIntent());
        requestAudioPermissionIfNeeded();
        setupFloatBallAndBackground();
        ui().createScrollDownArrow();
        ui().attachScrollTouchListeners();
        applyThemeChrome();
    }

    private WindowChrome windowChrome;

    /** 启动期窗口外壳：粘贴菜单/淡入/inset/悬浮球指引/震动都在 WindowChrome 里。 */
    private WindowChrome windowChrome() {
        if (windowChrome == null) {
            windowChrome = new WindowChrome(new WindowChrome.Host() {
                @Override public Activity activity() { return MainActivity.this; }
                @Override public SharedPreferences prefs() { return getSharedPreferences(PREFS, MODE_PRIVATE); }
                @Override public void toast(String text) { MainActivity.this.toast(text); }
            });
        }
        return windowChrome;
    }

    /** 设置页输入框的「粘贴」按钮菜单。 */
    private void initPasteMenus() { windowChrome().initPasteMenus(); }

    /** 启动淡入。 */
    private void fadeInContent() { windowChrome().fadeInContent(); }

    /**
     * Android 15 强制 edge-to-edge 后，布局里的 fitsSystemWindows 不再把输入条抬到
     * 手势导航条上方 —— 发送「＋」的下半截落在导航条触摸区里，点不到。
     * 这里显式按 navigationBars inset 给根布局加底部内边距。
     */
    private void applyNavigationBarInset() { windowChrome().applyNavigationBarInset(); }

    private void setupFloatBallAndBackground() { windowChrome().setupFloatBallAndBackground(); }

    /**
     * 加号面板（用户 2026-10-14 定案）：输入框为空时右侧按钮是「＋」，
     * 点它从输入框下方展开六项——相机 / 相册 / 文件 / 新建对话 / 历史对话 / 上下文用量。
     * 原先的「T 悬浮球 + 两块面板」整体拆除，内容拆进这里。
     * 排在输入条正下方（追加在 callPanel 的 inputBarRow 之后；输入条被顶上去、面板从底部伸出）。
     */
    private void toggleInputPlusPanel() {
        if (inputPlusPanel == null) buildInputPlusPanel();
        if (inputPlusPanel == null) return;
        if (inputPlusPanel.getVisibility() == View.VISIBLE) {
            hideInputPlusPanel();
            return;
        }
        if (scrollDownArrow != null) scrollDownArrow.setVisibility(View.GONE);
        try {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager)
                    getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(textInput.getWindowToken(), 0);
        } catch (Throwable ignored) { }
        inputPlusPanel.setVisibility(View.VISIBLE);
        inputPlusPanel.setAlpha(0f);
        inputPlusPanel.setTranslationY(dp(24));
        inputPlusPanel.animate().alpha(1f).translationY(0f).setDuration(180).start();
        if (sendButton == null) sendButton = findViewById(R.id.sendButton);
        if (sendButton != null) sendButton.animate().rotation(45f).setDuration(200).start();
    }

    private void hideInputPlusPanel() {
        if (inputPlusPanel != null) inputPlusPanel.setVisibility(View.GONE);
        if (sendButton == null) sendButton = findViewById(R.id.sendButton);
        if (sendButton != null && sendButton.getRotation() != 0f) {
            sendButton.animate().rotation(0f).setDuration(200).start();
        }
    }

    // ===== 手机 ↔ 笔记本 dsh（2026-10-20） =====

    static final String DSH_TOOL = com.linyuan.app.tools.ToolRegistry.DSH_TOOL;

    private DshControl dshControl;

    private DshControl dshControl() {
        dshControl = dshBridge().dshControl();
        return dshControl;
    }

    private DshPickers.Host dshPickerHost() {
        return dshBridge().dshPickerHost();
    }

    String handleDshTool(JSONObject args) throws Exception {
        return DshToolHandler.handle(dshBridge().dshTools(), args);
    }

    private DshBridge dshBridge;

    private DshBridge dshBridge() {
        if (dshBridge == null) dshBridge = new DshBridge(new DshBridgeHost());
        return dshBridge;
    }

    private final class DshBridgeHost implements DshBridge.Host {
        @Override public MainActivity activity() { return MainActivity.this; }
        @Override public Context context() { return MainActivity.this; }
        @Override public AppDatabase db() { return db; }
        @Override public long conversationId() { return currentConversationId; }
        @Override public void setConversation(long id) { setCurrentConversation(id); }
        @Override public void renderAllMessages() { MainActivity.this.renderAllMessages(); }
        @Override public void scrollToBottom() { MainActivity.this.scrollToBottom(callScroll); }
        @Override public void scrollToMessage(long id) { MainActivity.this.scrollToMessage(id); }
        @Override public void postDelayed(Runnable task, long delayMs) { callScroll.postDelayed(task, delayMs); }
        @Override public boolean isGenerating() { return isGenerating; }
        @Override public boolean isFinishingUi() { return isFinishing() || isDestroyed(); }
        @Override public void keepScrollOnNextRender() { renderer().setKeepScrollOnNextRender(true); }
        @Override public void refreshDshControlStatus() { dshControl().refreshDshControlStatus(); }
        @Override public int dp(int value) { return MainActivity.this.dp(value); }
        @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
        @Override public void toast(String message) { MainActivity.this.toast(message); }
    }


    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        dshControl().handleDshIntent(intent);
    }

    private void buildInputPlusPanel() {
        View inputBar = findViewById(R.id.inputBarRow);
        if (inputBar == null) return;
        inputPlusPanel = InputPlusSheet.build(inputPlusHost(), inputBar);
    }

    private InputPlusSheet.Host inputPlusHost() {
        return new InputPlusSheet.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public int dp(int value) { return MainActivity.this.dp(value); }
            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
            @Override public void hidePlusPanel() { hideInputPlusPanel(); }
            @Override public void launchCamera() { MainActivity.this.launchCamera(); }
            @Override public void openGallery() { MainActivity.this.openGallery(); }
            @Override public void launchDocSendPicker() { MainActivity.this.launchDocSendPicker(); }
            @Override public void startNewChat() { MainActivity.this.startNewChat(); }
            @Override public void showHistoryPanel() { MainActivity.this.showHistoryPanel(); }
            @Override public void showTokenUsageDialog() { MainActivity.this.showTokenUsageDialog(); }
            @Override public void openPerceptionRecords() { MainActivity.this.openPerceptionRecords(); }
            @Override public void openGalleryInSettings() { MainActivity.this.openGalleryInSettings(); }
            @Override public void showTaskManager() { MainActivity.this.showTaskManager(); }
            @Override public void showProviderPicker() { MainActivity.this.showProviderPicker(); }
            @Override public void onDshEntry() { MainActivity.this.dshControl().onDshEntry(); }
            @Override public void showSavedLoginsDialog() { plusWebLinks().showSavedLoginsDialog(); }
            @Override public void bindWebLinksHost(LinearLayout host) {
                plusWebLinks().bindWebLinksHost(host);
            }
            @Override public void bindLoginRow(TextView row) {
                plusWebLinks().bindLoginRow(row);
            }
        };
    }

    private AttachmentSlots slots() {
        if (attachmentSlots == null) attachmentSlots = new AttachmentSlots(attachmentSlotsHost());
        return attachmentSlots;
    }

    private AttachmentSlots.Host attachmentSlotsHost() {
        return new AttachmentSlots.Host() {
            @Override public Context context() { return MainActivity.this; }
            @Override public int dp(int value) { return MainActivity.this.dp(value); }
            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
            @Override public ViewGroup row() { return findViewById(R.id.attachSlotsRow); }
            @Override public View emptySlot() { return buildEmptySlot(); }
            @Override public void onChanged() { updateSendButtonMode(); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
        };
    }

    private void addAttachment(String kind, String path, String name) {
        slots().add(kind, path, name);
    }

    private void removeAttachment(int index) {
        slots().remove(index);
    }

    void renderAttachmentSlots() {
        slots().render();
    }

    private View buildEmptySlot() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(android.view.Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x00000000);
        bg.setStroke(dp(1), col(R.color.border));
        bg.setCornerRadius(dp(10));
        box.setBackground(bg);
        TextView plus = new TextView(this);
        plus.setText("＋");
        plus.setTextSize(16);
        plus.setTextColor(col(R.color.faint));
        plus.setGravity(android.view.Gravity.CENTER);
        box.addView(plus);
        box.setOnClickListener(v -> showAttachChoosePicker());
        return box;
    }

    /** 点空格子后选类型（与加号面板同三项）。 */
    private void showAttachChoosePicker() {
        TextView anchor = new TextView(this);
        showStyledListPicker(anchor, com.linyuan.app.core.AttachPickerText.title(),
                com.linyuan.app.core.AttachPickerText.labels(),
                com.linyuan.app.core.AttachPickerText.hints(),
                -1, which -> {
                    if (which == 0) launchCamera();
                    else if (which == 1) openGallery();
                    else launchDocSendPicker();
                });
    }


    int estimateTokens(String text) {
        return TextBudget.estimateTokens(text);
    }

    private String trimToBudget(String text, int budget) {
        return TextBudget.trimToBudget(text, budget);
    }

    /** 上下文用量弹窗（原「T 悬浮球」里的那块内容，2026-10-14 拆进加号面板）。 */
    void showTokenUsageDialog() {
        TokenUsageDialog.show(tokenUsageHost());
    }

    /** 用量弹窗要读的宿主能力：取数顺序与兜底在 TokenUsageProbe，弹窗布局在 TokenUsageDialog。 */
    private TokenUsageDialog.Host tokenUsageHost() {
        return new ChatTokenUsageHost();
    }

    /** 上下文用量弹窗的宿主：会话、预算、预览开关与各段 token 估算都接到本 Activity。 */
    private final class ChatTokenUsageHost implements TokenUsageDialog.Host {
            private boolean prevNoSide;
            private String prevOverride;
            private boolean prevKw;

            @Override public Activity activity() { return MainActivity.this; }
            @Override public boolean darkTheme() { return isDarkTheme(); }
            @Override public long conversationId() { return currentConversationId; }
            @Override public int selfStoreBudgetTokens() {
                return settings.selfStoreBudgetTokens > 0 ? settings.selfStoreBudgetTokens : 100000;
            }
            @Override public int contextLimit() { return settings.contextBudgetTokens; }
            @Override public int reportedTokens() {
                return lastContextTokens > 0 ? lastContextTokens
                        : getSharedPreferences(PREFS, MODE_PRIVATE).getInt("lastContextTokens", 0);
            }
            @Override public void background(Runnable task) { bgProbe(task); }
            @Override public void ui(Runnable task) { runOnUiThread(task); }
            @Override public boolean alive() { return !isFinishing() && !isDestroyed(); }

            @Override public List<AppDatabase.MessageItem> messages(long convId) {
                return db.listMessagesInConversation(convId);
            }
            @Override public void beginPreview() {
                prevNoSide = previewNoSideEffects;
                prevOverride = previewPromptOverride;
                prevKw = previewKnowledgeKeywordOnly;
                previewNoSideEffects = true;
                previewPromptOverride = null;
                previewKnowledgeKeywordOnly = false;
            }
            @Override public void endPreview() {
                previewNoSideEffects = prevNoSide;
                previewPromptOverride = prevOverride;
                previewKnowledgeKeywordOnly = prevKw;
            }
            @Override public int awarenessTokens() {
                return estimateTokens(PhoneAwareness.promptBlock(MainActivity.this, db, false));
            }
            @Override public int systemPromptTokens(String lastUserText) {
                return estimateTokens(buildSystemPromptWithMemory(lastUserText));
            }
            @Override public boolean keywordOnlyKnowledge() { return previewKnowledgeKeywordOnly; }
            @Override public int longTermBlockTokens() {
                return estimateTokens(buildStoreBlock("memory", longTermBlockTitle(), longTermBudget()));
            }
            @Override public int selfBlockTokens(int budget) {
                return estimateTokens(buildStoreBlock("self",
                        "Your own notes (about yourself; you are the only one who reads these). Filed under ten dimensions: "
                                + java.util.Arrays.toString(MemoryDim.SELF_DIMS).replace("[", "").replace("]", ""),
                        budget));
            }
            @Override public int toolDefinitionTokens() {
                return estimateTokens(buildAllTools().toString());
            }
            @Override public int historyTokens(long lastUserId) {
                return AiClient.estimateSentHistoryTokens(contextSlicer.build(lastUserId, false));
            }
            @Override public int userMessageTokens(String lastUserText) {
                return estimateTokens(inputModeHint() + lastUserText);
            }
    }

    /** 记住最近一次模型自报的 prompt 占用，并落 prefs ——
     *  只存内存的话，重启 App 后面板那行就变回"暂无"，看着像功能坏了。 */
    private void rememberContextTokens(int tokens) {
        if (tokens <= 0) return;
        lastContextTokens = tokens;
        try {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putInt("lastContextTokens", tokens).apply();
        } catch (Throwable ignored) { }
    }

    /** token 数的统一显示口径（面板/弹窗/文案都用它，别在别处另写换算）。 */
    private void bindViews() {
        bindCoreViews();
        settingsForm.bindFields();
        bindHeaderNav();
        bindSystemButtons();
        bindAuxProviders();
        bindVoiceprintAndPersona();
        bindAuxModels();
        bindFinishingTouches();
    }

    /** 主对话与各面板的根控件、输入框、草稿。 */
    private void bindCoreViews() {
        statusText = findViewById(R.id.statusText);
        liveTranscript = statusText;

        settingsHint = findViewById(R.id.settingsHint);
        callPanel = findViewById(R.id.callPanel);
        messagePanel = findViewById(R.id.messagePanel);
        memoryPanel = findViewById(R.id.memoryPanel);
        docsPanel = findViewById(R.id.docsPanel);
        galleryPanel = findViewById(R.id.galleryPanel);
        settingsPanel = findViewById(R.id.settingsPanel);
        callScroll = findViewById(R.id.callScroll);
        messageScroll = findViewById(R.id.messageScroll);
        callMessagesContainer = findViewById(R.id.callMessagesContainer);
        messagesContainer = findViewById(R.id.messagesContainer);
        knowledgeListContainer = findViewById(R.id.knowledgeListContainer);

        knowledgeScroll = findViewById(R.id.knowledgeScroll);
        importDocButton = findViewById(R.id.importDocButton);
        exportMemoryBackupButton = findViewById(R.id.exportMemoryBackupButton);
        importMemoryBackupButton = findViewById(R.id.importMemoryBackupButton);
        shareMemoryBackupButton = findViewById(R.id.shareMemoryBackupButton);
        textInput = findViewById(R.id.textInput);

        DraftStore.bind(textInput, this, "main");

        newChatButton = null;
        historyButton = null;
    }

    /** 设置页的普通字段（模型参数、记忆、搜索、通知）。 */

    /** 对话域：语言/速率、系统提示词与其全屏/预览入口、采样参数。 */

    /** 记忆域：四个开关、时间衰减、Embedding 三件套、超时与抽取、三个权重、四类预算。 */

    /** 搜索与通知域：联网开关、群/聊通知与提示音、密钥池、抓取服务参数、测试按钮。 */

    /** 顶栏与返回条、深色主题开关。 */
    private void bindHeaderNav() {
        rippleView = new RippleView(this);
        headerTitle = findViewById(R.id.headerTitle);
        headerActions = findViewById(R.id.headerActions);

        settingsBackBar = findViewById(R.id.settingsBackBar);
        settingsBackButton = findViewById(R.id.settingsBackButton);
        settingsBackTitle = findViewById(R.id.settingsBackTitle);
        if (settingsBackButton != null) {
            settingsBackButton.setOnClickListener(v -> ui().navigateBackOneLevel());
        }

        if (settingsBackTitle != null) {
            settingsBackTitle.setOnClickListener(v -> ui().navigateBackOneLevel());
        }

        if (headerTitle != null) {
            headerTitle.setOnClickListener(v -> {
                if (memoryPanel != null && memoryPanel.getVisibility() == View.VISIBLE) {
                    switchTab(1);
                } else if (docsPanel != null && docsPanel.getVisibility() == View.VISIBLE) {
                    switchTab(1);
                } else if (galleryPanel != null && galleryPanel.getVisibility() == View.VISIBLE) {
                    switchTab(galleryReturnTab);
                } else if (settingsPanel != null && settingsPanel.getVisibility() == View.VISIBLE) {
                    switchTab(0);
                } else {
                    switchTab(1);
                }
            });
        }
        settingsDarkThemeSwitch = findViewById(R.id.settingsDarkThemeSwitch);
        if (settingsDarkThemeSwitch != null) {
            settingsDarkThemeSwitch.setChecked(isDarkTheme());
            settingsDarkThemeSwitch.setOnCheckedChangeListener((v, checked) -> setDarkTheme(checked));
        }
    }

    /** 通话模式、悬浮窗权限、输入法通道。 */
    private void bindSystemButtons() {
        Button callModeButton = findViewById(R.id.callModeButton);
        if (callModeButton != null) {
            callModeButton.setOnClickListener(v -> callSession().toggle());
        }

        Button overlayPermissionButton = findViewById(R.id.overlayPermissionButton);
        if (overlayPermissionButton != null) {
            overlayPermissionButton.setOnClickListener(v -> {

                boolean overlayOk = android.provider.Settings.canDrawOverlays(this);
                boolean batteryOk = com.linyuan.app.ui.ImeChannelDialog.isIgnoringBatteryOptimizations(this);
                if (overlayOk && batteryOk) {
                    FloatBallService.start(this);
                    toast(com.linyuan.app.core.SystemPanelText.backgroundReady());
                    return;
                }
                if (!overlayOk) {
                    try {
                        Intent intent = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                        toast(com.linyuan.app.core.SystemPanelText.overlayHint());
                    } catch (Exception e) {
                        toast(com.linyuan.app.core.SystemPanelText.overlayManual());
                    }
                    return;
                }

                com.linyuan.app.ui.ImeChannelDialog.requestIgnoreBatteryOptimizations(this);
            });
        }

        Button imeChannelButton = findViewById(R.id.imeChannelButton);
        if (imeChannelButton != null) {
            imeChannelButton.setOnClickListener(v -> imeChannelDialog.show());
        }
    }

    private AuxSettingsBinder auxSettings;

    private AuxSettingsBinder auxSettings() {
        if (auxSettings == null) {
            auxSettings = new AuxSettingsBinder(new AuxSettingsBinder.Host() {
                @Override public Activity activity() { return MainActivity.this; }
                @Override public AppSettings settings() { return settings; }
                @Override public android.content.SharedPreferences prefs() {
                    return getSharedPreferences(PREFS, MODE_PRIVATE);
                }
                @Override public String appSigningSha1() { return MainActivity.this.appSigningSha1(); }
                @Override public String packageName() { return getPackageName(); }
                @Override public void toast(String text) { MainActivity.this.toast(text); }
                @Override public void attachPasswordToggle(EditText field) {
                    MainActivity.this.attachPasswordToggle(field);
                }
                @Override public void bindModelButton(Button button, String modelName) {
                    MainActivity.this.bindModelButton(button, modelName);
                }
                @Override public void pickProviderThenModel(EditText base, EditText apiKey, EditText model) {
                    MainActivity.this.pickProviderThenModel(base, apiKey, model);
                }
                @Override public void pickProviderThenModel(EditText base, EditText apiKey, EditText model,
                                                           java.util.function.Consumer<String> keySink) {
                    MainActivity.this.pickProviderThenModel(base, apiKey, model, keySink);
                }
                @Override public void bindAuxThinkButton(int buttonId, String prefsKey, String label) {
                    MainActivity.this.bindAuxThinkButton(buttonId, prefsKey, label);
                }
            });
        }
        return auxSettings;
    }

    /** 视觉/高德密钥、打码开关、SHA1、辅助模型选择按钮。 */
    private void bindAuxProviders() {
        settingsVisionBaseUrl = findViewById(R.id.settingsVisionBaseUrl);
        settingsVisionModel = findViewById(R.id.settingsVisionModel);
        settingsVisionApiKey = findViewById(R.id.settingsVisionApiKey);
        settingsAmapApiKey = findViewById(R.id.settingsAmapApiKey);
        settingsVisionUseMain = findViewById(R.id.settingsVisionUseMainModel);

        auxSettings().attachKeyToggles(settingsApiKey, settingsSearchApiKey, settingsSearchKeyPool,
                settingsEmbeddingApiKey, settingsVisionApiKey, settingsAmapApiKey);
        auxSettings().bindAmapSha1();
        auxSettings().bindAuxModelPickers(settingsEmbeddingBaseUrl, settingsEmbeddingApiKey,
                settingsEmbeddingModel, settingsVisionBaseUrl, settingsVisionApiKey, settingsVisionModel);

        hideBasicFeatureSettings();
    }

    /** 声纹与自我蒸馏（persona）区。 */
    /** 声纹与自我蒸馏（persona）区。 */
    private void bindVoiceprintAndPersona() {
        bindVoiceprintControls();
        persona = new PersonaPanel(this);
        persona.bind();
        auxSettings().bindCompactControls();
        if (persona != null) persona.updateStatus();
    }

    private void bindVoiceprintControls() {
        vrEnableSwitch = findViewById(R.id.vrEnableSwitch);
        vrThresholdEdit = findViewById(R.id.vrThresholdEdit);
        vrPanel = new VoiceprintPanel(this);
        vrPanel.bind();
    }

    private MemorySettingsBinder memorySettings;

    private MemorySettingsBinder memorySettings() {
        if (memorySettings == null) {
            memorySettings = new MemorySettingsBinder(new MemorySettingsBinder.Host() {
                @Override public Activity activity() { return MainActivity.this; }
                @Override public AppSettings settings() { return settings; }
                @Override public AppDatabase db() { return db; }
                @Override public android.content.SharedPreferences prefs() {
                    return getSharedPreferences(PREFS, MODE_PRIVATE);
                }
                @Override public void toast(String text) { MainActivity.this.toast(text); }
                @Override public void bindModelButton(Button button, String modelName) {
                    MainActivity.this.bindModelButton(button, modelName);
                }
                @Override public void pickProviderThenModel(EditText baseEt, EditText modelEt,
                                                           java.util.function.Consumer<String> keySink) {
                    MainActivity.this.pickProviderThenModel(baseEt, null, modelEt, keySink);
                }
                @Override public void refreshModelButtons() { MainActivity.this.refreshModelButtons(); }
                @Override public void bindAuxThinkButton(int buttonId, String prefsKey, String label) {
                    MainActivity.this.bindAuxThinkButton(buttonId, prefsKey, label);
                }
            });
        }
        return memorySettings;
    }

    /** 记忆整理模型与历史扫描。 */
    private void bindAuxModels() {
        memorySettings().bind();
    }

    /** 收尾：声纹/离线识别初始化、折叠区与思考档位按钮。 */
    private void bindFinishingTouches() {
        memorySettings().bindLastErrorView(findViewById(R.id.memoryLastError));

        voiceprint = new VoiceprintManager(this);
        OfflineAsr.init(this);
        if (vrPanel != null) vrPanel.updateStatus();
        ui().initCollapseSections();
        chatModelPicker().init();
        waveform = null;
    }


    View wrapCollapseContent(View content) {
        return com.linyuan.app.ui.CollapseContentWrapper.wrap(this, content);
    }

    void toggleCollapse(String title) {
        View content = collapseContents.get(title);
        if (content == null) return;
        boolean show = content.getVisibility() != View.VISIBLE;
        content.setVisibility(show ? View.VISIBLE : View.GONE);
        TextView arrow = collapseArrows.get(title);
        if (arrow != null) arrow.setText(show ? "▾" : "▸");
    }

    private void collapseAllSections() {
        for (java.util.Map.Entry<String, View> e : collapseContents.entrySet()) {
            View content = e.getValue();
            if (content != null) content.setVisibility(View.GONE);
            TextView arrow = collapseArrows.get(e.getKey());
            if (arrow != null) arrow.setText("▸");
        }

        if (phoneAwareness != null) phoneAwareness.collapse();
    }

    private void bindInteractions() {
        bindGroupChat();
        bindSendAndInput();
        bindEntryButtons();
        bindSoundAndMemoryButtons();
    }

    /** 群聊管理器：创建、绑定、退出到设置、附件选择回调。 */
    private void bindGroupChat() {
        groupChat = new GroupChatManager(this, db, settings);
        browserPanel = new BrowserPanel(this);

        try { AmapHolder.init(this, settings.amapApiKey); }
        catch (Throwable t) { android.util.Log.w("VC_AMAP", com.linyuan.app.core.FeatureLogText.amapInitFailed(t)); }

        groupChat.setWebToolHandler(this::handleWebToolPublic);
        groupChat.bind();
        groupChat.setOnExitToSettings(() -> {
            switchTab(1);
            settingsPanel.setVisibility(View.VISIBLE);
        });

        groupChat.setAttachListener(new GroupChatManager.AttachListener() {
            @Override public void onPickDoc(View anchor, EditText target) {
                gmAttachTarget = target;
                launchDocSendPicker();
            }
            @Override public void onPickImage(View anchor, EditText target) {
                gmAttachTarget = target;
                imagePicker.show();
            }
        });
    }

    /** 发送/暂停按钮、输入框动作、全屏编辑入口。 */
    private void bindSendAndInput() {
        sendButtonClick();
        bindMicButton();
        sendButton = findViewById(R.id.sendButton);
        callSession().bindPauseButton(findViewById(R.id.pauseCallButton));
        textInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                sendText();
                return true;
            }
            return false;
        });
        final Button expandEditorButton = findViewById(R.id.expandEditorButton);
        if (expandEditorButton != null) {
            expandEditorButton.setOnClickListener(v -> groupChat.showFullScreenEditor(textInput));
        }

        // 「＋ ↔ ↑」跟随输入内容切换；开始打字时收起加号面板
        textInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void afterTextChanged(android.text.Editable e) {
                updateSendButtonMode();
                if (hasSendableContent()) hideInputPlusPanel();
                if (expandEditorButton != null) {
                    textInput.post(() -> {
                        boolean over = textInput.getLineCount() > textInput.getMaxLines();
                        expandEditorButton.setVisibility(over ? View.VISIBLE : View.GONE);
                    });
                }
            }
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
        });
        updateSendButtonMode();
        textInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) hideInputPlusPanel();
        });
    }

    /** 各入口按钮、文档导入、备份导入导出、保存设置。 */
    private void bindEntryButtons() {
        View memoryEntry = findViewById(R.id.memoryEntryButton);
        if (memoryEntry != null) {
            memoryEntry.setOnClickListener(v -> openMemoryInSettings());
        }

        View assistantEntry = findViewById(R.id.assistantEntryButton);
        if (assistantEntry != null) {
            assistantEntry.setOnClickListener(v -> openAssistantPanel());
        }

        View docsEntry = findViewById(R.id.docsEntryButton);
        if (docsEntry != null) {
            docsEntry.setOnClickListener(v -> openDocsInSettings());
        }
        View providerEntry = findViewById(R.id.providerEntryButton);
        if (providerEntry != null) {
            providerEntry.setOnClickListener(v -> {
                if (groupChat != null) groupChat.showProviderManagerDialog();
            });
        }
        View gmEntry = findViewById(R.id.gmEntryButton);
        if (gmEntry != null) {
            gmEntry.setOnClickListener(v -> {

                settingsPanel.setVisibility(View.GONE);
                memoryPanel.setVisibility(View.GONE);
                groupChat.show();
            });
        }
        if (importDocButton != null) {
            importDocButton.setOnClickListener(v -> launchDocPicker());
        }

        if (exportMemoryBackupButton != null) {
            exportMemoryBackupButton.setOnClickListener(v -> launchBackupExportPicker());
        }
        if (importMemoryBackupButton != null) {
            importMemoryBackupButton.setOnClickListener(v -> launchBackupImportPicker());
        }
        if (shareMemoryBackupButton != null) {
            shareMemoryBackupButton.setOnClickListener(v -> shareMemoryBackupToWeChat());
        }

        findViewById(R.id.saveSettingsButton).setOnClickListener(view -> settingsForm.save());
    }

    /** 提示音、清空、记忆库筛选按钮。 */
    private void bindSoundAndMemoryButtons() {
        if (settingsGroupSoundButton != null) {
            settingsGroupSoundButton.setOnClickListener(v -> workSoundUi().pickRingtone(true));
        }
        if (settingsChatSoundButton != null) {
            settingsChatSoundButton.setOnClickListener(v -> workSoundUi().pickRingtone(false));
        }

        if (settingsGroupSoundTest != null) {
            settingsGroupSoundTest.setOnClickListener(v -> {
                ChatNotifier.previewTone(this, ChatNotifier.toneIndex(this, true));
                toast(com.linyuan.app.core.SoundLabelText.preview(ChatNotifier.toneName(this, true)));
            });
        }
        if (settingsChatSoundTest != null) {
            settingsChatSoundTest.setOnClickListener(v -> {
                ChatNotifier.previewTone(this, ChatNotifier.toneIndex(this, false));
                toast(com.linyuan.app.core.SoundLabelText.preview(ChatNotifier.toneName(this, false)));
            });
        }
        findViewById(R.id.clearAllButton).setOnClickListener(view -> confirmClearAll());

        findViewById(R.id.allMemoryButton).setOnClickListener(view -> memoryUi().showUserTab());

        View filterDrop = findViewById(R.id.memoryFilterDropdownButton);
        if (filterDrop != null) filterDrop.setOnClickListener(view -> memoryUi().showAssistantTab());

        findViewById(R.id.pinnedMemoryButton).setOnClickListener(view -> memoryUi().togglePinned());
        View archivedBtn = findViewById(R.id.archivedMemoryButton);
        if (archivedBtn != null) archivedBtn.setOnClickListener(view -> memoryUi().showArchived());
        View storeMemoryBtn = findViewById(R.id.storeMemoryButton);
        if (storeMemoryBtn != null) storeMemoryBtn.setOnClickListener(view -> memoryUi().toggleStoreMemory());

        View storeSelfBtn = findViewById(R.id.storeSelfButton);
        if (storeSelfBtn != null) storeSelfBtn.setOnClickListener(view -> memoryUi().toggleStoreSelf());

        memoryUi().bindSearchInput();
    }

    private void sendButtonClick() {

        findViewById(R.id.sendButton).setOnClickListener(view -> {
            if (isGenerating) {
                stopGenerating();
            } else if (!hasSendableContent()) {

                toggleInputPlusPanel();
            } else {
                sendText();
            }
        });

    }

    /** 输入框有文字、或已选好图片/文档 → 右侧按钮显示「↑」；否则显示「＋」。 */
    private boolean hasSendableContent() {
        if (textInput != null && textInput.getText() != null
                && textInput.getText().toString().trim().length() > 0) {
            return true;
        }
        return !slots().isEmpty() || sendPipeline().hasPendingImageOrDoc();
    }

    private void stopGenerating() {
        if (generatingStop != null) {
            generatingStop.set(true);

            AiClient.abortGeneration(generatingStop);
            toast(com.linyuan.app.core.ChatControlText.stoppedGenerating());
        } else {

            isGenerating = false;
            updateSendButtonMode();
        }
    }

    private void updateSendButtonMode() {
        runOnUiThread(() -> {
            if (sendButton == null) sendButton = findViewById(R.id.sendButton);
            if (sendButton == null) return;
            if (isGenerating) {
                sendButton.setText("");
                sendButton.setRotation(0f);
                sendButton.setBackgroundResource(R.drawable.ic_pause_ring);
                sendButton.setContentDescription(com.linyuan.app.core.SendButtonMode.pauseDescription());
            } else if (hasSendableContent()) {
                sendButton.setText("↑");
                sendButton.setTextSize(14);
                sendButton.setRotation(0f);
                sendButton.setBackgroundResource(R.drawable.fab_accent);
                sendButton.setContentDescription(com.linyuan.app.core.SendButtonMode.sendDescription());
            } else {
                sendButton.setText("");
                sendButton.setRotation(com.linyuan.app.core.SendButtonMode.moreRotation(
                        inputPlusPanel != null && inputPlusPanel.getVisibility() == View.VISIBLE));
                sendButton.setBackgroundResource(R.drawable.ic_plus_ring);
                sendButton.setContentDescription(com.linyuan.app.core.SendButtonMode.moreDescription());
            }
        });
    }

    private void bindMicButton() {

    }

    void startNewChat() {
        if (isGenerating) {
            toast(com.linyuan.app.core.ChatControlText.busyNewChat());
            return;
        }

        setCurrentConversation(db.getFreshConversationId());
        renderAllMessages();
        statusText.setText(com.linyuan.app.core.ChatControlText.newChatStatus());
        toast(com.linyuan.app.core.ChatControlText.newChatStarted());
    }

    private void setCurrentConversation(long conversationId) {
        final long left = currentConversationId;
        currentConversationId = conversationId;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putLong("lastConversationId", conversationId)

                .putLong("lastSessionStartId", conversationId)
                .apply();
        // 切走时把刚才那个对话交给记忆整理器（用户要求：换了对话，旧对话也要照常处理）。
        // 只处理"刚离开的那个"，当前正在聊的等它自己的空闲计时。
        try {
            if (left > 0 && left != conversationId && settings != null && settings.memoryEnabled) {
                MemoryConsolidator.get(this, db).onSwitchConversation(left, settings);
            }
        } catch (Throwable ignored) { }
    }

    /**
     * 一次性：把历史上错落进用户记忆的自述条目归位到 store='self'。
     * 成因是整理模型落库时漏传 store（已修），存量数据靠这一步补。
     * 判据只认用户侧不可能出现的 9 个自述维度名；歧义的"身份"不动。
     */

    /**
     * 一次性：三个辅助模型（人格蒸馏 / 记忆整理 / 会话压缩）的思考档位默认值
     * 从 0(关) 改成 2(中)（用户 2026-10-14 要求）。存过的 0 视为"旧默认没动过"，
     * 一并改成 2；用户手动挑过的档位（1/3/4）不动。
     */

    private void jumpToNewestConversation() {
        // 列表现在"最新在前"，所以最近的那个是第 0 个（用户 2026-10-16 定）。
        // 旧写法取 size()-1 —— 那是按会话号升序时"最后一个=最新"的老假设，排序一改就会跳到最旧的那个。
        List<AppDatabase.ConversationSummary> convs = db.listConversations();
        if (convs.isEmpty()) { setCurrentConversation(0); return; }
        setCurrentConversation(convs.get(0).conversationId);
    }

    void showHistoryPanel() {
        new com.linyuan.app.ui.HistoryPanel(this, this).show();
    }

    public void showStyledConfirm(String title, String message, String confirmText,
                                   boolean danger, Runnable onConfirm) {
        buildStyledConfirm(title, message, confirmText, danger, onConfirm, null);
    }

    private android.app.Dialog buildStyledConfirm(String title, String message, String confirmText,
                                                  boolean danger, Runnable onConfirm, Runnable onCancelOrDismiss) {
        return StyledDialogs.confirm(styledDialogsHost(), title, message, confirmText, danger,
                onConfirm, onCancelOrDismiss);
    }

    private StyledDialogs.Host styledDialogsHost() {
        return new StyledDialogs.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public int dp(int value) { return MainActivity.this.dp(value); }
            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
            @Override public int dialogWidthPx(float fraction) { return MainActivity.this.dialogWidthPx(fraction); }
            @Override public Button smallButton(String text) { return MainActivity.this.smallButton(text); }
        };
    }


    private void showEditAndResendDialog(final AppDatabase.MessageItem item) {
        ChatEditResend.show(this, item);
    }


    private ProviderWiring providerWiring;

    private ProviderWiring providerWiring() {
        if (providerWiring == null) providerWiring = new ProviderWiring(new ProviderWiringHost());
        return providerWiring;
    }

    private final class ProviderWiringHost implements ProviderWiring.Host {
        @Override public MainActivity activity() { return MainActivity.this; }
        @Override public AppDatabase db() { return db; }
        @Override public AppSettings settings() { return settings; }
        @Override public GroupChatManager groupChat() { return groupChat; }
        @Override public SettingsFormPanel settingsForm() { return settingsForm; }
        @Override public android.content.SharedPreferences prefs() {
            return getSharedPreferences(PREFS, MODE_PRIVATE);
        }
        @Override public void confirm(String title, String message, String positiveText,
                                      boolean danger, Runnable onConfirmed) {
            MainActivity.this.showStyledConfirm(title, message, positiveText, danger, onConfirmed);
        }
        @Override public void listPicker(View anchor, String title, String[] items, String[] subs,
                                        int currentIndex, java.util.function.IntConsumer onPick) {
            MainActivity.this.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
        }
        @Override public void toast(String text) { MainActivity.this.toast(text); }
    }


    private String inputModeHint() {
        return com.linyuan.app.core.CallModePrompt.hint(callSession().isActive());
    }


    private void handleUserTextWithDoc(String prompt, String docContent, boolean truncated) {
        chatMedia().handleUserTextWithDoc(prompt, docContent, truncated);
    }


    private void launchCamera() {
        mediaIntake().launchCamera();
    }

    private void launchCameraNow() {
        mediaIntake().launchCameraNow();
    }

    private void openGallery() {
        mediaIntake().openGallery();
    }

    void setAttachmentTarget(EditText target) {
        mediaIntake().setAttachmentTarget(target);
    }

    void launchCameraForAttachment() {
        mediaIntake().launchCameraForAttachment();
    }

    void openGalleryForAttachment() {
        mediaIntake().openGalleryForAttachment();
    }

    void pickDocumentForAttachment() {
        mediaIntake().pickDocumentForAttachment();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == WorkSoundUi.REQ_RINGTONE_GROUP || requestCode == WorkSoundUi.REQ_RINGTONE_CHAT) {
            workSoundUi().handleRingtonePicked(requestCode, resultCode, data);
            return;
        }
        if (mediaIntake().handleActivityResult(requestCode, resultCode, data)) return;

        if (requestCode == BackupFlow.REQ_EXPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            handleBackupExportResult(data);
            return;
        }
        if (requestCode == BackupFlow.REQ_IMPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            handleBackupRestoreResult(data);
        }
    }


    private BackupFlow backupFlow;

    private BackupFlow backupFlow() {
        if (backupFlow == null) backupFlow = new BackupFlow(backupFlowHost());
        return backupFlow;
    }

    private BackupFlow.Host backupFlowHost() {
        return new BackupFlow.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public AppDatabase db() { return db; }
            @Override public void runInBackground(Runnable task) { bgExecute(task); }
            @Override public void runOnUi(Runnable task) { runOnUiThread(task); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public boolean uiAlive() { return !isFinishing() && !isDestroyed(); }
            @Override public void loadMemoryUi() { MainActivity.this.loadMemoryUi(); }
            @Override public void loadKnowledgeUi() { MainActivity.this.loadKnowledgeUi(); }
        };
    }

    /** 导出备份到用户选的文件。 */
    private void handleBackupExportResult(Intent data) {
        backupFlow().exportTo(data.getData());
    }

    /** 从用户选的文件恢复备份。 */
    private void handleBackupRestoreResult(Intent data) {
        backupFlow().restoreFrom(data.getData());
    }

    private void launchDocSendPicker() {
        mediaIntake().launchDocSendPicker();
    }

    private String queryDisplayName(android.net.Uri uri) {
        return mediaIntake().queryDisplayName(uri);
    }

    private void takePersistableUriPermission(android.net.Uri uri) {
        try {
            int flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;
            getContentResolver().takePersistableUriPermission(uri, flags);
        } catch (Exception ignored) {}
    }

    private void launchDocPicker() {
        mediaIntake().launchDocPicker();
    }


    private DocKnowledgeWriter.Host knowledgeHost() {
        return new DocKnowledgeWriter.Host() {
            @Override public void runOnUi(Runnable task) { runOnUiThread(task); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public void refreshKnowledgeUi() { loadKnowledgeUi(); }
        };
    }

    private void loadKnowledgeUi() {
        if (knowledgeListContainer == null) return;
        knowledgeListContainer.removeAllViews();

        if (knowledgeScroll != null) knowledgeScroll.setVisibility(View.GONE);
    }

    private android.graphics.Bitmap decodeScaled(String path, int maxSide) {
        try {
            android.graphics.BitmapFactory.Options probe = new android.graphics.BitmapFactory.Options();
            probe.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFile(path, probe);
            if (probe.outWidth <= 0 || probe.outHeight <= 0) return null;
            int sample = 1;

            while (probe.outWidth / (sample * 2) >= maxSide || probe.outHeight / (sample * 2) >= maxSide) {
                sample *= 2;
            }
            android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
            opts.inSampleSize = sample;
            return android.graphics.BitmapFactory.decodeFile(path, opts);
        } catch (Exception e) {
            return null;
        }
    }

    String readImageAsBase64(String path) {
        if (path == null || path.isEmpty()) return null;
        try {
            java.io.File f = new File(path);
            if (!f.exists()) return null;
            byte[] bytes = new java.io.FileInputStream(f).readAllBytes();
            return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP);
        } catch (Throwable t) {
            android.util.Log.w("VC_IMG", com.linyuan.app.core.ChatRunText.readImageFailed(String.valueOf(t)));
            return null;
        }
    }

    void showFullscreenImage(final String path) {
        galleryOverlay().showSingle(path);
    }

    private void showFullscreenImages(long currentMsgId, String currentPath) {
        galleryOverlay().show(currentMsgId, currentPath);
    }

    private void closeFullscreenImages() {
        galleryOverlay().close();
    }

    private void scrollToMessage(long msgId) {
        switchTab(0);
        View target = null;
        if (callMessagesContainer != null) target = callMessagesContainer.findViewWithTag("msg_" + msgId);
        if (target == null && messagesContainer != null) target = messagesContainer.findViewWithTag("msg_" + msgId);
        if (target == null) return;
        final View t = target;
        callScroll.post(() -> {
            int top = t.getTop();
            callScroll.smoothScrollTo(0, Math.max(0, top - dp(20)));
        });
    }

    private void handleUserTextWithImage(String text, String imageB64) {
        chatMedia().handleUserTextWithImage(text, imageB64);
    }

    private static String describeAiError(Exception e) {
        return com.linyuan.app.core.AiErrorText.describe(e);
    }


    /** 主对话/文档流的统一实时回调；logTool=true 时额外打点工具起止（排查用）。 */

    private void handleUserText(String text) {
        chatRunner().handleUserText(text);
    }

    /** 界面切到「生成中」：刷新列表、状态条、录音转写、发送按钮，并占住唤醒锁。 */

    /** 后台跑这一轮：带上中断上下文建上下文 → 走请求梯子 → 成功/暂停/失败三条路都回到 afterAiReply。 */

    /** 一次对话的结果，外加「限流等待期间用户按了暂停」这一提前退出信号。 */

    /**
     * 主对话的三级降级：流式带工具 → 限流后重试一次流式 → 完整回复（非流式带工具）。
     * 工具被端点拒绝时直接退到不带工具的流式。任一级成功都会顺带做记忆抽取。
     */

    /** 非流式带工具的最后一档；成功后顺带做记忆抽取。 */

    private void afterAiReply(String reply, String reasoning, String userText, String failure) {
        chatRunner().afterAiReply(reply, reasoning, userText, failure);
    }

    /** 收尾生成态：放掉唤醒锁、清掉「正在生成」的所有界面痕迹，再播完成音。 */

    /** 单聊回复提醒：只在「真回复、没失败」时响。 */

    /** 取走本轮生成过的图片路径（取完即清空，避免串到下一轮）。 */

    /** 落库 + 记忆计数 + 自动蒸馏 + 搜索补写 + 刷新界面，返回新消息 id。 */

    /** 通话中就念出来（流式播报优先），否则只提示「点播放可听语音」。 */


    private void removeProgressBubble() {
        if (progressBubbleView != null && progressBubbleView.getParent() != null) {
            callMessagesContainer.removeView(progressBubbleView);
        }
        progressBubbleView = null;
        progressStepText = null;
    }

    private LiveProcessBubble liveBubble;

    private LiveProcessBubble liveBubble() {
        if (liveBubble == null) liveBubble = new LiveProcessBubble(liveProcessHost());
        return liveBubble;
    }

    private LiveProcessBubble.Host liveProcessHost() {
        return new LiveProcessBubble.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public int dp(int value) { return MainActivity.this.dp(value); }
            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
            @Override public void runOnUi(Runnable task) { runOnUiThread(task); }
            @Override public void scrollToBottom() { MainActivity.this.scrollToBottom(callScroll); }
            @Override public LinearLayout messagesHost() { return callMessagesContainer; }
            @Override public boolean useShrinkWrapBubble() { return MainActivity.this.useShrinkWrapBubble(); }
            @Override public int bubbleMaxWidthPx() { return MainActivity.this.bubbleMaxWidthPx(); }
            @Override public ScrollView wrapLiveScroll(View body, int maxHeightDp) {
                return MainActivity.this.wrapLiveScroll(body, maxHeightDp);
            }
            @Override public void playbackStartStreaming() { playback().startStreamingSpeech(); }
            @Override public void playbackFeedStreaming(String delta) { playback().feedStreamingSpeech(delta); }
            @Override public void playbackDiscardBuffers() { playback().discardBuffers(); }
            @Override public void playbackFlushPendingSpeech() { playback().flushPendingSpeech(); }
            @Override public void pushIslandStatus(String status) { MainActivity.this.pushIslandStatus(status); }
            @Override public void pushIslandThink() { MainActivity.this.pushIslandThink(); }
            @Override public void pushIslandTool(String name, String argSummary) { MainActivity.this.pushIslandTool(name, argSummary); }
            @Override public void pushIslandToolDone(String name) { MainActivity.this.pushIslandToolDone(name); }
            @Override public void pushIslandStream(String delta) { MainActivity.this.pushIslandStream(delta); }
            @Override public void pushIslandReset() { MainActivity.this.pushIslandReset(); }
            @Override public void pushIslandDone() { MainActivity.this.pushIslandDone(); }
            @Override public boolean usedNewSearchService(String toolName) {
                return MainActivity.this.usedNewSearchService(toolName);
            }
            @Override public void applyClickableLinks(android.text.SpannableStringBuilder sb, int from, int to, int linkColor) {
                islandBridge().applyClickableLinks(sb, from, to, linkColor);
            }
        };
    }

    void showLiveProcess() {
        liveBubble().showLiveProcess();
    }

    private void setLiveStatus(String status) {
        liveBubble().setLiveStatus(status);
    }

    void appendLiveReasoning(String delta) {
        liveBubble().appendLiveReasoning(delta);
    }

    void appendLiveContent(String delta) {
        liveBubble().appendLiveContent(delta);
    }

    void appendLiveTool(String name, String argSummary, boolean start) {
        liveBubble().appendLiveTool(name, argSummary, start);
    }

    void discardLiveRound(String reason) {
        liveBubble().discardLiveRound(reason);
    }

    ScrollView wrapLiveScroll(final View body, int maxHeightDp) {

        final NestedLimitScrollView sv = new NestedLimitScrollView(this);
        sv.setMaxHeightPx(dp(maxHeightDp));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sv.setLayoutParams(lp);
        sv.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        body.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if ((b - t) != (ob - ot)) {
                sv.post(() -> {

                    if (!sv.isUserTouching()) sv.fullScroll(View.FOCUS_DOWN);
                });
            }
        });
        return sv;
    }

    private AmapMapPanel amapPanel() {        if (mapPanel == null) {
            mapPanel = new AmapMapPanel(this);

            final AmapMapPanel p = mapPanel;
            p.setStatusSink(status -> {
                if (status == null || status.trim().isEmpty()) return;
                BrowserIslandView v = browserIsland();
                if (v != null) {
                    v.pushStatus(com.linyuan.app.core.IslandStatusText.navigation(status));
                    v.refreshNow();
                }
            });
        }
        mapPanel.setApiKey(settings.amapApiKey);
        return mapPanel;
    }

    private String waitHolder(String[] holder, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (holder[0] == null && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(80); } catch (InterruptedException ignored) { }
        }
        return holder[0];
    }

    private double[] parseLatLon(String s) {
        return MapToolHandler.parseLatLon(s);
    }

    private double[] resolvePlace(String place) {
        double[] direct = parseLatLon(place);
        if (direct != null) return direct;
        final double[][] coord = new double[1][];
        final String[] fail = new String[1];
        amapPanel().geocodeTo(place, "", c -> coord[0] = c, msg -> fail[0] = msg);
        long deadline = System.currentTimeMillis() + 15000;
        while (coord[0] == null && fail[0] == null && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(100); } catch (InterruptedException ignored) { }
        }
        if (coord[0] != null) return coord[0];

        fail[0] = null;
        final double[][] coord2 = new double[1][];
        amapPanel().firstPlaceOf(place, "", c -> coord2[0] = c, msg -> fail[0] = msg);
        deadline = System.currentTimeMillis() + 15000;
        while (coord2[0] == null && fail[0] == null && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(100); } catch (InterruptedException ignored) { }
        }
        return coord2[0];
    }

    private BrowserIslandView browserIsland() {
        try {
            SystemIslandService sys = SystemIslandService.get(this);
            if (!sys.isAttached()) {

                if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                    sys.attach();
                } else {
                    runOnUiThread(sys::attach);
                }
            }
            if (sys.isAttached() && sys.island() != null) return sys.island();
        } catch (Throwable t) {
            android.util.Log.w("VC_ISLAND", com.linyuan.app.core.IslandLogText.islandUnavailableFallback(t));
        }
        try {
            if (browserPanel == null) return null;
            return browserPanel.island();
        } catch (Throwable t) {
            return null;
        }
    }

    private void pushIslandStatus(String status) { islandBridge().pushStatus(status); }

    private void pushIslandThink() { islandBridge().pushThink(); }

    private void pushIslandTool(String name, String argSummary) { islandBridge().pushTool(name, argSummary); }

    private void pushIslandToolDone(String name) { islandBridge().pushToolDone(name); }

    private void pushIslandStream(String delta) { islandBridge().pushStream(delta); }

    private void pushIslandReset() { islandBridge().pushReset(); }

    private void pushIslandDone() { islandBridge().pushDone(); }

    private void primeBrowserIsland() { islandBridge().primeBrowserIsland(); }

    CharSequence buildColoredToolLog(String toolLog) { return islandBridge().buildColoredToolLog(toolLog); }

    private boolean usedNewSearchService(String toolName) {
        String src;
        if ("web_search".equals(toolName)) src = AiWebSearch.LAST_SEARCH_SOURCE;
        else if ("fetch_url".equals(toolName)) src = AiWebFetch.LAST_FETCH_SOURCE;
        else return false;
        return src != null && src.startsWith("websearch");
    }

    private FoldedSectionBuilder foldedSections;

    private FoldedSectionBuilder foldedSections() {
        if (foldedSections == null) {
            foldedSections = new FoldedSectionBuilder(this, new FoldedSectionBuilder.Host() {
                @Override public int dp(int value) { return MainActivity.this.dp(value); }
                @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
                @Override public ScrollView wrapLiveScroll(View body, int maxHeightDp) {
                    return MainActivity.this.wrapLiveScroll(body, maxHeightDp);
                }
            });
        }
        return foldedSections;
    }

    void addFoldedSection(LinearLayout parent, String tag, String title, String bodyText,
                                  int accentColor, int bgColor, boolean startCollapsed, boolean mono) {
        foldedSections().add(parent, tag, title, bodyText, accentColor, bgColor, startCollapsed, mono);
    }

    void addFoldedSection(LinearLayout parent, String tag, String title, String bodyText,
                                  int accentColor, int bgColor, boolean startCollapsed, boolean mono,
                                  View titleRowTail) {
        foldedSections().add(parent, tag, title, bodyText, accentColor, bgColor, startCollapsed, mono, titleRowTail);
    }

    void removeLiveProcess() {
        liveBubble().removeLiveProcess();
    }

    /**
     * 思考档位滑杆弹窗（主对话与助手面板共用；用户 2026-10-15 定：两处要同一个面板）。
     * modelLabel 显示在档位字下方；onPicked 只在档位真的变过时回调。
     * src 是"点模型名展开的那份清单"的来源；null 或清单为空 = 名字不可点（两边各自提供）。
     */
    void showThinkLevelSlider(int currentLevel, String modelLabel, final ThinkLevelPicker.ModelSource src,
                              final java.util.function.IntConsumer onPicked) {
        chatModelPicker().showThinkLevelSlider(currentLevel, modelLabel, src, onPicked);
    }

    /** 服务商的一条（地址 + 密钥 + 模型清单）：档位卡展开清单、切服务商都要它。 */
    static final class ProviderRef {
        String baseUrl = "";
        String apiKey = "";
        final java.util.List<String> models = new java.util.ArrayList<>();
    }

    /** 比地址前去掉末尾斜杠：设置页里手打的地址常常只差一个 "/"。 */
    /**
     * 按地址找"当前服务商"：只看设置页的全局服务商（主对话与助手面板同一套清单 ——
     * 用户 2026-10-20 定：「助手服务商」更名「子智能体服务商」后只给子智能体用）。
     * `asstFirst` 是历史参数，当前没有调用方传 true（子智能体走 AsstProviderStore 自己的路）。
     * 同一个地址可能挂着好几个服务商（真机上就有这种：面板 / biji 都在 api.websearch.cn 下），
     * 这时优先要"模型清单里含当前模型"的那个，否则档位卡列出来的会是另一套清单、当前模型也高亮不上。
     * 找不到返回 null（= 地址不是从服务商列表里选的，档位卡就不给清单）。
     */
    ProviderRef providerByBaseUrl(String baseUrl, boolean asstFirst, String preferModel) {
        return providerWiring().providerByBaseUrl(baseUrl, asstFirst, preferModel);
    }

    /** 主对话当前的服务商地址（助手面板"跟随主对话"时用它找清单）。 */
    String currentChatBaseUrl() {
        return providerWiring().currentChatBaseUrl();
    }

    /**
     * 加号面板的「服务商」：**只切服务商**（用户 2026-10-15 定：模型改在档位卡里点名字切）。
     * 换服务商时尽量沿用同名模型，新服务商没有就用它的第一个模型。
     */
    void showProviderPicker() {
        chatModelPicker().showProviderPicker();
    }

    void syncSingleChatThinking() {
        chatModelPicker().updateThinkLevelUi();
    }

    private List<String> loadMemoryContents(String queryText) {
        return memoryPrompt().loadMemoryContents(queryText);
    }


    private List<String> loadKnowledgeContext(String queryText) {
        return memoryPrompt().loadKnowledgeContext(queryText);
    }

    /** 知识库注入预算：记忆存储预算的 1/5，最低 500 token。 */
    private int knowledgeContextBudget() {
        return memoryPrompt().knowledgeContextBudget();
    }


    boolean previewNoSideEffects = false;

    String previewPromptOverride = null;

    boolean previewKnowledgeKeywordOnly = false;

    public static final String DEFAULT_SYSTEM_PROMPT = com.linyuan.app.core.SystemPromptText.defaultPersonaPrompt();

    String buildSystemPromptWithMemory(String queryText) {
        return memoryPrompt().buildSystemPromptWithMemory(queryText);
    }

    String buildSystemPromptWithMemory(String queryText, boolean assistant) {
        return memoryPrompt().buildSystemPromptWithMemory(queryText, assistant);
    }

    String defaultAssistantSystemPrompt() {
        return memoryPrompt().defaultAssistantSystemPrompt();
    }

    String buildSystemPromptWithMemory(String queryText, boolean assistant,
                                               String basePromptOverride) {
        return memoryPrompt().buildSystemPromptWithMemory(queryText, assistant, basePromptOverride);
    }

    private String buildStoreBlock(String store, String title, int budget) {
        return memoryPrompt().buildStoreBlock(store, title, budget);
    }

    /**
     * 主对话要不要走"带工具的通道"。
     *
     * 旧条件 = (memoryEnabled && useMemoryTools) || webSearchEnabled。v134 把主对话的记忆工具
     * 收走之后，这个条件实际只剩"联网搜索"一个开关在管；可主对话手里还有地图/浏览器/生图/
     * 设备/文档/联系人等一大摞工具（在 buildAllTools(false) 里无条件挂），条件为 false 时
     * **它们一个都到不了模型手里**（用户把两个开关关掉，"生成图片"就整个消失，2026-10-13 排查）。
     * 所以工具通道对主对话常开：**具体哪个工具进清单由各自的开关/清单决定**，
     * 通道本身不再被记忆/搜索开关连带关闭。不支持工具的接口由 ToolsUnsupportedException 自动降级。
     */
    private boolean mainChatUsesTools() {
        return true;
    }

    private JSONArray buildAllTools() {
        return com.linyuan.app.tools.ToolRegistry.build(settings);
    }

    JSONArray buildAllTools(boolean assistant) {
        return com.linyuan.app.tools.ToolRegistry.build(settings, assistant);
    }

    private String handleAllTool(String name, JSONObject args) throws Exception {
        return tools().handleAllTool(name, args, false);
    }

    @Override
    public android.content.Context context() {
        return this;
    }

    @Override public AppDatabase db() { return db; }

    @Override public long currentConversationId() { return currentConversationId; }

    @Override public void switchConversation(long cid, int no) {
        setCurrentConversation(cid);
        renderAllMessages();
        statusText.setText(com.linyuan.app.core.NavigationText.conversationStatus(no));
        toast(com.linyuan.app.core.NavigationText.switchedConversation(no));
    }

    @Override public void onConversationDeleted(long cid) {
        if (cid == currentConversationId) {
            jumpToNewestConversation();
            renderAllMessages();
        }
    }

    @Override public boolean showDocsLibrary() {
        try { PhoneAwareness.noteInAppStep(this, com.linyuan.app.core.NavigationText.docsLibraryTitle()); } catch (Throwable ignored) { }
        settingsPanel.setVisibility(View.GONE);
        if (memoryPanel != null) memoryPanel.setVisibility(View.GONE);
        if (docsPanel == null) {
            toast(com.linyuan.app.core.NavigationText.docsOpenFailed());
            return false;
        }
        docsPanel.setVisibility(View.VISIBLE);
        if (headerTitle != null) headerTitle.setText(com.linyuan.app.core.NavigationText.docsLibraryTitle());
        return true;
    }

    @Override public void reloadKnowledgeUi() { loadKnowledgeUi(); }

    @Override
    public String handleAllToolForAssistant(String name, JSONObject args) throws Exception {
        return tools().handleAllTool(name, args, true);
    }

    int longTermBudget() {
        return com.linyuan.app.core.MemoryStoreMeta.longTermBudget(
                settings == null ? 0 : settings.memoryStoreBudgetTokens);
    }

    private String longTermBlockTitle() {
        return com.linyuan.app.core.MemoryStoreMeta.title(MemoryDim.USER_DIMS);
    }

    int assistantPartitionBudget() {
        return com.linyuan.app.core.AssistantBudget.partition(
                longTermBudget(), settings == null ? 0 : settings.selfStoreBudgetTokens);
    }

    private String storeFor(String mainStore, boolean assistant) {
        return com.linyuan.app.core.AssistantStoreRouting.forStore(mainStore, assistant);
    }


    String handleTapScriptTool(JSONObject args) throws Exception {
        String action = args.optString("action", "").trim();
        if (TapScriptToolHandler.handles(action)) {
            return TapScriptToolHandler.handle(tapSession().tools(), args);
        }
        switch (action) {
            case "start_recording":
                return tapSession().start();
            case "stop_recording":
                return tapSession().stop(true);
            default:
                return toolErr(com.linyuan.app.core.ToolReplyText.unknownAction(action));
        }
    }


    FileManagerToolHandler.Host fileManagerTools() {
        return new FileManagerToolHandler.Host() {
            public boolean hasAllFilesAccess() {
                return Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
            }

            public File storageRoot() { return Environment.getExternalStorageDirectory(); }
        };
    }


    boolean applySettingByKey(String key, String value) {
        return providerWiring().applySettingByKey(key, value);
    }


    private void hideBasicFeatureSettings() {
        SettingsSectionHider.hideBasicFeatureSettings(this);
    }

    boolean parseBool(String v) {
        return com.linyuan.app.core.SettingsValues.parseBool(v);
    }

    long parseNum(String v, long fallback) {
        return com.linyuan.app.core.SettingsValues.parseLongOr(v, fallback);
    }

    String maskKey(String key) {
        return com.linyuan.app.core.SecretMaskText.mask(key);
    }


    String typeViaImeChannel(final String input, final int speed) {
        return typeViaImeChannel(input, speed, false);
    }

    String typeViaImeChannel(final String input, final int speed, final boolean wantSend) {
        return ImeTypingChannel.type(this, settings, input, speed, wantSend);
    }

    String handleSystemTool(String name, JSONObject args) throws Exception {
        return SystemToolHandler.handle(systemTools(), name, args);
    }

    private SystemToolHandler.Host systemTools() {
        return phoneToolHosts().systemTools();
    }

    String handlePhoneTool(String name, JSONObject args) throws Exception {
        return PhoneToolHandler.handle(phoneTools(), name, args);
    }

    private PhoneToolHandler.Host phoneTools() {
        return phoneToolHosts().phoneTools();
    }

    private PhoneToolHosts phoneToolHosts;

    private PhoneToolHosts phoneToolHosts() {
        if (phoneToolHosts == null) phoneToolHosts = new PhoneToolHosts(this);
        return phoneToolHosts;
    }



    public String handleWebToolPublic(String name, JSONObject args) throws Exception {
        return WebToolHandler.handle(tools().webTools(), name, args);
    }


    String handleTaskTool(String name, JSONObject args) throws Exception {
        return TaskToolHandler.handle(taskTools(), name, args);
    }

    private TaskToolHandler.Host taskTools() {
        return new TaskToolHandler.Host() {
            public AppDatabase db() { return db; }

            public long currentConversationId() { return currentConversationId; }

            public android.content.Context context() { return MainActivity.this; }
        };
    }

    private String handleMiscTool(String name, JSONObject args) throws Exception {
        return tools().handleMiscTool(name, args, false);
    }

    BrowserToolHandler.Host browserTools() {
        return new BrowserToolHandler.Host() {
            public BrowserPanel browserPanel() {
                if (browserPanel == null) browserPanel = new BrowserPanel(MainActivity.this);
                return browserPanel;
            }

            public BrowserPanel existingBrowserPanel() { return browserPanel; }

            public void onBrowserOpened() { primeBrowserIsland(); }
        };
    }

    IntentToolHandler.Host intentTools() {
        return new IntentToolHandler.Host() {
            public android.content.Context context() { return MainActivity.this; }

            public boolean canSendSmsDirectly() {
                return checkSelfPermission("android.permission.SEND_SMS") == PackageManager.PERMISSION_GRANTED;
            }
        };
    }

    MapToolHandler.Host mapTools() {
        return new MapToolHandler.Host() {
            public AmapMapPanel panel() { return amapPanel(); }

            public AmapMapPanel existingPanel() { return mapPanel; }

            public String waitHolder(String[] holder, long timeoutMs) {
                return MainActivity.this.waitHolder(holder, timeoutMs);
            }

            public double[] resolvePlace(String place) { return MainActivity.this.resolvePlace(place); }
        };
    }

    MemoryToolHandler.Host memoryTools() {
        return new MemoryToolHandler.Host() {
            public AppDatabase db() { return db; }

            public void onMemoryChanged() { runOnUiThread(MainActivity.this::loadMemoryUi); }
        };
    }

    GroupReadToolHandler.Host groupReadTools() {
        return new GroupReadToolHandler.Host() {
            public AppDatabase db() { return db; }
        };
    }

    DocumentToolHandler.Host documentTools() {
        return new DocumentToolHandler.Host() {
            public AppDatabase db() { return db; }
        };
    }

    PhoneQueryToolHandler.Host phoneQueryTools() {
        return new PhoneQueryToolHandler.Host() {
            public Context context() { return MainActivity.this; }

            public AppDatabase db() { return db; }
        };
    }


    /** 六组执行器各自认领自己的工具名；不归它们管返回 null。 */

    /** 记忆类工具：写/改/删、助手笔记、只读记忆库；不归这里管返回 null。 */

    DiaryToolHandler.Host diaryTools() {
        return new DiaryToolHandler.Host() {
            public AppDatabase db() { return toolDb(); }
        };
    }

    WebLinkToolHandler.Host webLinkTools() {
        return new WebLinkToolHandler.Host() {
            public AppDatabase db() { return toolDb(); }

            public void onWebLinksChanged() { plusWebLinks().renderPlusWebLinks(); }
        };
    }

    private AppDatabase toolDb() {
        if (db == null) db = new AppDatabase(this);
        return db;
    }

    String toolErr(String msg) {
        try { return new JSONObject().put("success", false).put("error", msg).toString(); }
        catch (Exception e) { return "{\"success\":false}"; }
    }
    String toolOk(String msg) {
        try { return new JSONObject().put("success", true).put("message", msg).toString(); }
        catch (Exception e) { return "{\"success\":true}"; }
    }

    @Override public double displayScore(AppDatabase.MemoryItem item) {
        return MemoryScoring.displayScore(item.importance, item.lastUsedAt, item.createdAt, item.useCount,
                settings.memoryTimeDecay, settings.memoryWeightImportance, settings.memoryWeightTime,
                System.currentTimeMillis());
    }


    /**
     * 每轮对话结束后调用：把"这个对话有新内容了"告诉记忆整理器。
     *
     * 老实现（关键词粗筛 + 通话攒队列）已经去掉：
     *   · 关键词那层又漏又不准（30 字含"我"才触发这类规则太糙）；
     *   · 通话攒队列是内存里的，进程被杀就丢。
     * 现在统一由 MemoryConsolidator 在空闲 30 秒后从数据库里读未处理消息，
     * 交给专门的记忆模型判断该新增/更新/合并 —— 不再依赖关键词，也不怕被杀。
     *
     * 返回值保留只为兼容调用点的写法（现在恒为 false：不在主对话里立刻提取）。
     */
    private boolean needsMemoryExtraction(String userText, String reply) {
        return memoryPrompt().needsMemoryExtraction(userText, reply);
    }

    /**
     * 原先这里是"立刻调模型提取、再本地去重入库"。
     *
     * 现在改成只**通知整理器**（MemoryConsolidator），实际整理交给它：
     *   · 它带全量已有记忆给模型，让模型判断 add/update/merge —— 从源头去重；
     *   · 老路子的本地去重靠中文切词，对中文基本失效（实测形同虚设），
     *     而且两条路同时写会导致双份记忆，所以整条老链路下线。
     *
     * 保留这个方法名与签名，是为了 9 个调用点不用逐个改（它们都只是想"记一下这轮"）。
     */
    private void saveExtractedMemories(String userText, String reply) {
        memoryPrompt().saveExtractedMemories(userText, reply);
    }

    private static final class SpeakClip {
        final File file;
        final String text;
        SpeakClip(File f, String t) { file = f; text = t; }
    }

    private static final int SPEAK_MIN_CHARS = 4;

    private static final int SPEAK_SOFT_MAX = 45;

    private boolean isUserListInView() {
        return callPanel == null || callPanel.getVisibility() == View.VISIBLE;
    }

    private CallSession callSession;

    CallSession callSession() {
        if (callSession == null) callSession = new CallSession(callSessionHost());
        return callSession;
    }

    private CallSession.Host callSessionHost() {
        return new CallSession.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public AppSettings settings() { return settings; }
            @Override public AppDatabase db() { return db; }
            @Override public boolean hasAudioPermission() {
                return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
            }
            @Override public void requestAudioPermission() { requestAudioPermissionIfNeeded(); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public void setStatus(String text) { statusText.setText(text); }
            @Override public void setLiveTranscript(String text) { liveTranscript.setText(text); }
            @Override public void setCallIslandActive(boolean active) { MainActivity.this.setCallIslandActive(active); }
            @Override public void setAutoReplyCallActive(boolean active) { AutoReply.setCallActive(active); }
            @Override public void setCallModeText(String text) {
                Button callMode = findViewById(R.id.callModeButton);
                if (callMode != null) callMode.setText(text);
            }
            @Override public void setAudioInCall(boolean inCall) {
                try {
                    audioManager.setMode(inCall ? AudioManager.MODE_IN_COMMUNICATION : AudioManager.MODE_NORMAL);
                    audioManager.setSpeakerphoneOn(inCall);
                } catch (Exception ignored) {
                }
            }
            @Override public void setInputVisible(boolean visible) {
                if (textInput != null) textInput.setVisibility(visible ? View.VISIBLE : View.GONE);
                if (sendButton != null) sendButton.setVisibility(visible ? View.VISIBLE : View.GONE);
            }
            @Override public void hideInputPlusPanel() { MainActivity.this.hideInputPlusPanel(); }
            @Override public ViewGroup contentRoot() { return (ViewGroup) findViewById(android.R.id.content); }
            @Override public RippleView rippleView() { return rippleView; }
            @Override public int dp(int value) { return MainActivity.this.dp(value); }
            @Override public boolean isDarkTheme() { return MainActivity.this.isDarkTheme(); }
            @Override public void postFloatLoading(boolean loading) { FloatBallService.postLoading(loading); }
            @Override public void postFloatLevel(float level) { FloatBallService.postLevel(level); }
            @Override public void pushIslandLevel(float level) {
                BrowserIslandView biv = browserIsland();
                if (biv != null) biv.pushLevel(level);
            }
            @Override public void handleUserText(String text) { MainActivity.this.handleUserText(text); }
            @Override public boolean isGenerating() { return isGenerating; }
            @Override public void runInBackground(Runnable task) { bgExecute(task); }
            @Override public void runOnUi(Runnable task) { runOnUiThread(task); }
            @Override public void stopPlayback() { playback().stopPlayback(); }
            @Override public boolean isFilePlaying() { return playback().isFilePlaying(); }
            @Override public int mediaDurationMs() { return playback().mediaDurationMs(); }
            @Override public int mediaPositionMs() { return playback().mediaPositionMs(); }
            @Override public String speakingText() { return playback().speakingText(); }
            @Override public boolean hasStreamActivity() { return playback().hasStreamActivity(); }
            @Override public String spokenText() { return playback().spokenText(); }
            @Override public void abortStreamingSpeech() { playback().abortStreamingSpeech(); }
            @Override public void shutdownStreamingSpeech() { playback().shutdownStreamingSpeech(); }
            @Override public void setInterruptedReply(String text, float playedRatio) {
                interruptedReplyText = text;
                interruptedPlayedRatio = playedRatio;
            }
            @Override public void setPendingResumeText(String text) { pendingResumeText = text; }
            @Override public boolean passesVoiceprintGate(File wavFile) { return MainActivity.this.passesVoiceprintGate(wavFile); }
            @Override public void flushCallPendingMemory() { MainActivity.this.flushCallPendingMemory(); }
            @Override public void releaseChatWakeLock() { MainActivity.this.releaseChatWakeLock(); }
            @Override public long conversationId() { return currentConversationId; }
            @Override public void appendMessageBubble(long id) { MainActivity.this.appendMessageBubble(id); }
            @Override public String formatDur(long ms) { return MainActivity.this.formatDur(ms); }
        };
    }

    private boolean passesVoiceprintGate(File wavFile) {
        if (settings.voiceprintEnabled && settings.voiceprintEnrolled && !isBlank(settings.voiceprintEmbedding)) {
            float sim;
            boolean vpError = false;
            try {
                float[] emb = voiceprint.embedding(wavFile);
                float[] ref = VoiceprintManager.decode(settings.voiceprintEmbedding);
                sim = ref == null ? 0f : VoiceprintManager.cosine(emb, ref);
            } catch (Exception ve) {
                sim = (float) settings.voiceprintThreshold;
                vpError = true;
            }
            android.util.Log.i("VC_VOICEPRINT", "call sim=" + sim + " threshold=" + settings.voiceprintThreshold + (vpError ? " (vp error, pass)" : ""));
            if (VoiceprintGate.rejects(sim, settings.voiceprintThreshold)) {
                wavFile.delete();
                final float s = sim;
                runOnUiThread(() -> {
                    if (callSession().isActive()) liveTranscript.setText(VoiceprintGate.rejectMessage(s));
                });
                return false;
            }
        }
        return true;
    }

    private void maybeAutoContinue() {
    }

    private MessageListRenderer renderer;

    private MessageListRenderer renderer() {
        if (renderer == null) renderer = new MessageListRenderer(messageListHost());
        return renderer;
    }

    private MessageListRenderer.Host messageListHost() {
        return new MessageListRenderer.Host() {
            @Override public Activity activity() { return MainActivity.this; }

            @Override public int dp(int value) { return MainActivity.this.dp(value); }

            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }

            @Override public int fade(int color, int alpha) { return MainActivity.this.fade(color, alpha); }

            @Override public AppDatabase db() { return db; }

            @Override public AppSettings settings() { return settings; }

            @Override public long conversationId() { return currentConversationId; }

            @Override public LinearLayout callMessagesContainer() { return callMessagesContainer; }

            @Override public LinearLayout messagesContainer() { return messagesContainer; }

            @Override public boolean isUserListInView() { return MainActivity.this.isUserListInView(); }

            @Override public void scrollToMessage(long id) { MainActivity.this.scrollToMessage(id); }

            @Override public void scrollToBottom() { MainActivity.this.scrollToBottom(callScroll); }

            @Override public void showEditAndResendDialog(AppDatabase.MessageItem item) {
                MainActivity.this.showEditAndResendDialog(item);
            }

            @Override public void addDshTaskCard(LinearLayout container, AppDatabase.MessageItem item) {
                dshControl().addDshTaskCard(container, item);
            }

            @Override public int estimateTokens(String text) { return MainActivity.this.estimateTokens(text); }

            @Override public String formatMessageTime(long millis) { return MainActivity.this.formatMessageTime(millis); }

            @Override public String formatDur(long ms) { return MainActivity.this.formatDur(ms); }

            @Override public LinearLayout buildInfoCard(String timeText, String tokenText) {
                return MainActivity.this.buildInfoCard(timeText, tokenText);
            }

            @Override public TextView buildModelChip(String modelName) { return MainActivity.this.buildModelChip(modelName); }

            @Override public void addFoldedSection(LinearLayout parent, String tag, String title,
                                                   String bodyText, int accentColor, int bgColor,
                                                   boolean startCollapsed, boolean mono, View titleRowTail) {
                MainActivity.this.addFoldedSection(parent, tag, title, bodyText,
                        accentColor, bgColor, startCollapsed, mono, titleRowTail);
            }

            @Override public CharSequence buildColoredToolLog(String toolLog) {
                return MainActivity.this.buildColoredToolLog(toolLog);
            }

            @Override public ScrollView wrapLiveScroll(View body, int maxHeightDp) {
                return MainActivity.this.wrapLiveScroll(body, maxHeightDp);
            }

            @Override public android.graphics.Bitmap decodeScaled(String path, int maxSide) {
                return MainActivity.this.decodeScaled(path, maxSide);
            }

            @Override public void showFullscreenImages(long currentMsgId, String currentPath) {
                MainActivity.this.showFullscreenImages(currentMsgId, currentPath);
            }

            @Override public boolean useShrinkWrapBubble() { return MainActivity.this.useShrinkWrapBubble(); }

            @Override public int bubbleMaxWidthPx() { return MainActivity.this.bubbleMaxWidthPx(); }

            @Override public void addPlayControls(LinearLayout actionRow, LinearLayout progressRow,
                                                  AppDatabase.MessageItem item, boolean showModelChip) {
                MainActivity.this.addPlayControls(actionRow, progressRow, item, showModelChip);
            }

            @Override public void repairConversationBackfill() {
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .remove("msg_conversation_backfill_v1").apply();
                StartupRepairs.backfillConversationsOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE), currentConversationId);
            }
        };
    }

    private void appendMessageBubble(long id) {
        renderer().appendMessageBubble(id);
    }

    void renderAllMessages() {
        renderer().renderAllMessages();
    }

    /** 消息渲染集群见 ui/MessageListRenderer（第 344 轮外提）。 */


    TextView buildModelChip(String modelName) {
        TextView chip = new TextView(this);
        chip.setText(modelName);
        chip.setTextColor(col(R.color.accent));
        chip.setTextSize(10);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(col(R.color.accentSoft));
        bg.setCornerRadius(dp(7));
        bg.setStroke(dp(1), fade(col(R.color.accent), 0x40));
        chip.setBackground(bg);
        chip.setPadding(dp(10), dp(3), dp(10), dp(3));
        return chip;
    }

    private void addPlayControls(LinearLayout actionRow, LinearLayout progressHost,
                                AppDatabase.MessageItem item, boolean showModelChip) {
        String modelName = (item.model == null || item.model.trim().isEmpty())
                ? com.linyuan.app.core.ModelLabel.unknownModel() : item.model.trim();
        MessagePlayControls.add(messagePlayHost(item), actionRow, progressHost,
                item.id, modelName, showModelChip);
    }

    private SpeechPlayback playback;

    private SpeechPlayback playback() {
        if (playback == null) playback = new SpeechPlayback(speechPlaybackHost());
        return playback;
    }

    private SpeechPlayback.Host speechPlaybackHost() {
        return new SpeechPlayback.Host() {
            @Override public Context context() { return MainActivity.this; }
            @Override public AppSettings settings() { return settings; }
            @Override public AppDatabase db() { return db; }
            @Override public boolean callActive() { return callSession().isActive(); }
            @Override public boolean uiAlive() { return !isFinishing() && !isDestroyed(); }
            @Override public int dp(int value) { return MainActivity.this.dp(value); }
            @Override public void runOnUi(Runnable task) { runOnUiThread(task); }
            @Override public void runInBackground(Runnable task) { bgExecute(task); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public void setStatus(String text) { statusText.setText(text); }
            @Override public void setWaveformActive(boolean active) {
                if (waveform != null) waveform.setActive(active);
            }
            @Override public void onSpeechIdle() {
                liveTranscript.setText(com.linyuan.app.core.VoiceInputText.listening());
                callSession().startListening();
            }
            @Override public void pauseCallListening() { callSession().setPlaying(true); }
            @Override public void resumeCallListening() { callSession().setPlaying(false); }
            @Override public void afterPlaybackDone() { callSession().afterPlaybackDone(); }
            @Override public void renderAllMessages() { MainActivity.this.renderAllMessages(); }
            @Override public ViewGroup callMessages() { return callMessagesContainer; }
            @Override public ViewGroup messages() { return messagesContainer; }
            @Override public boolean isUserListInView() { return MainActivity.this.isUserListInView(); }
            @Override public String playButtonText(long messageId) { return MainActivity.this.playButtonText(messageId); }
            @Override public void setIslandAiSpeaking(boolean on) {
                BrowserIslandView biv = browserIsland();
                if (biv != null) biv.setAiSpeaking(on);
            }
            @Override public void pushIslandSpoken(String text, int index) {
                BrowserIslandView biv = browserIsland();
                if (biv != null) biv.pushSpoken(text, index);
            }
            @Override public void keepIslandSpokenAlive() {
                BrowserIslandView biv = browserIsland();
                if (biv != null) biv.keepSpokenAlive();
            }
            @Override public void clearIslandSpoken() {
                BrowserIslandView biv = browserIsland();
                if (biv != null) biv.clearSpoken();
            }
            @Override public void stopTts() { voiceInput().stopTts(); }
        };
    }

    private String playButtonText(long messageId) {
        return MessagePlayControls.playButtonText(messagePlayHost(null), messageId);
    }

    private MessagePlayControls.Host messagePlayHost(final AppDatabase.MessageItem item) {
        return new MessagePlayControls.Host() {
            @Override public Activity activity() { return MainActivity.this; }

            @Override public int dp(int value) { return MainActivity.this.dp(value); }

            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }

            @Override public TextView buildModelChip(String modelName) {
                return MainActivity.this.buildModelChip(modelName);
            }

            @Override public boolean isActive(long msgId) { return playback().isActive(msgId); }

            @Override public boolean isPlaying(long msgId) { return playback().isPlaying(msgId); }

            @Override public boolean isPaused() { return playback().isPaused(); }

            @Override public int mediaPositionMs() { return playback().mediaPositionMs(); }

            @Override public int mediaDurationMs() { return playback().mediaDurationMs(); }

            @Override public void onPlayToggle() { playback().replayMessage(item); }

            @Override public void registerProgressViews(View fill, android.widget.FrameLayout track, TextView text) {
                playback().registerProgressViews(fill, track, text);
            }

            @Override public void setProgress(int posMs, int durMs) { playback().setProgress(posMs, durMs); }

            @Override public String formatDuration(int ms) { return playback().formatDuration(ms); }
        };
    }

    void scrollToBottom(ScrollView scrollView) {
        scrollToBottom(scrollView, false);
    }

    void scrollToBottom(ScrollView scrollView, boolean force) {
        if (scrollView == null) return;
        scrollView.post(() -> {
            View child = scrollView.getChildAt(0);
            if (child == null) return;
            if (!force) {
                if (userScrolling) {
                    ui().updateScrollArrow(scrollView);
                    return;
                }

                if (callSession().isActive()) {
                    boolean nearBottom = child.getHeight() - (scrollView.getScrollY() + scrollView.getHeight()) < dp(120);
                    if (!nearBottom) {
                        ui().updateScrollArrow(scrollView);
                        return;
                    }
                }
            }
            scrollView.fullScroll(View.FOCUS_DOWN);
            ui().updateScrollArrow(scrollView);
        });
    }


    void loadMemoryUi() {
        memoryUi().load();
    }

    private void repairMisarchivedOnce() {
        final String FLAG = "misarchive_repaired_v1";
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (sp.getBoolean(FLAG, false)) return;
        bgExecute(() -> {
            try {
                int n = db.restoreRecentlyArchived(System.currentTimeMillis() - 30L * 24 * 3600 * 1000);
                sp.edit().putBoolean(FLAG, true).apply();
                if (n > 0) {
                    android.util.Log.i("VC_MEM", com.linyuan.app.core.MaintenanceLogText.memoryRestored(n));
                    runOnUiThread(() -> {
                        toast(com.linyuan.app.core.SettingsFeedbackText.memoryRepaired(n));
                        loadMemoryUi();
                    });
                }
            } catch (Exception e) {
                android.util.Log.w("VC_MEM", com.linyuan.app.core.MaintenanceLogText.memoryRestoreFailed(e.getMessage()));
            }
        });
    }


    private void enableGroupSearchOnce() {
        final String FLAG = "gm_search_enabled_v1";
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (sp.getBoolean(FLAG, false)) return;
        bgExecute(() -> {
            try {
                int n = db.enableSearchForAllMembers();
                sp.edit().putBoolean(FLAG, true).apply();
                if (n > 0) android.util.Log.i("VC_GM", com.linyuan.app.core.MaintenanceLogText.groupWebEnabled(n));
            } catch (Exception e) {
                android.util.Log.w("VC_GM", com.linyuan.app.core.MaintenanceLogText.groupWebEnableFailed(e.getMessage()));
            }
        });
    }

    private void cleanupOrphanGmDataOnce() {
        final String FLAG = "gm_orphan_cleanup_v1";
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (sp.getBoolean(FLAG, false)) return;
        bgExecute(() -> {
            try {
                int n = db.cleanupOrphanGmData();
                sp.edit().putBoolean(FLAG, true).apply();
                if (n > 0) android.util.Log.i("VC_DB", com.linyuan.app.core.MaintenanceLogText.orphanRowsCleaned(n));
            } catch (Exception e) {
                android.util.Log.w("VC_DB", com.linyuan.app.core.MaintenanceLogText.orphanCleanFailed(e.getMessage()));
            }
        });
    }

    /**
     * 通话结束：不再需要"攒队列然后批量提取"了。
     *
     * 旧做法把通话中的对话存在内存队列里，挂断时一次性拼起来送模型 ——
     * 进程被杀就全丢。现在改成：通知整理器一声，它按空闲计时从数据库读未处理消息，
     * 而且处理成功才打标记，断了下次还会重扫。
     */
    private void flushCallPendingMemory() {
        if (!settings.memoryEnabled) return;
        MemoryConsolidator.get(this, db).noteActivity(currentConversationId, settings);
    }

    private void maybeSleepConsolidate() {
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        long last = sp.getLong("lastSleepConsolidate", 0);
        if (System.currentTimeMillis() - last < 21L * 24 * 3600 * 1000) return;
        bgExecute(() -> {
            try {
                List<AppDatabase.MemoryItem> cands = new ArrayList<>();
                cands.addAll(db.findArchiveCandidates(240L * 24 * 3600 * 1000, 1, 500, false));
                cands.addAll(db.findArchiveCandidates(240L * 24 * 3600 * 1000, 1, 500, true));
                if (cands.isEmpty()) {
                    sp.edit().putLong("lastSleepConsolidate", System.currentTimeMillis()).apply();
                    return;
                }
                for (AppDatabase.MemoryItem it : cands) db.setMemoryArchived(it.id, true);
                sp.edit().putLong("lastSleepConsolidate", System.currentTimeMillis()).apply();
                android.util.Log.i("VC_MEM", com.linyuan.app.core.MaintenanceLogText.sleepArchiveDone(cands.size()));
            } catch (Exception e) {
                android.util.Log.w("VC_MEM", com.linyuan.app.core.MaintenanceLogText.sleepArchiveFailed(e.getMessage()));
            }
        });
    }

    private com.linyuan.app.ui.MemoryPanel memoryUi;

    private com.linyuan.app.ui.MemoryPanel memoryUi() {
        if (memoryUi == null) memoryUi = new com.linyuan.app.ui.MemoryPanel(this, this);
        return memoryUi;
    }

    private com.linyuan.app.ui.TaskPanel taskPanel;

    private com.linyuan.app.ui.TaskPanel taskUi() {
        if (taskPanel == null) taskPanel = new com.linyuan.app.ui.TaskPanel(this, this);
        return taskPanel;
    }

    private void showTaskManager() {
        taskUi().showTaskManager();
    }

    private void maybeShowAutoReplyBlockedNotice() {
        taskUi().maybeShowBlockedNotice();
    }

    @Override public Button primaryBtn(String text, int textColor) {
        Button b = smallButton(text);
        b.setTextColor(textColor);
        b.setBackgroundResource(R.drawable.btn_primary);
        b.setPadding(dp(16), dp(9), dp(16), dp(9));
        return b;
    }

    @Override public Button ghostBtn(String text) {
        Button b = smallButton(text);
        b.setTextColor(col(R.color.muted));
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setPadding(dp(16), dp(9), dp(16), dp(9));
        return b;
    }

    @Override public void showTaskModelPicker(final String[] modelOut, final String[] baseOut,
                                     final String[] keyOut, final Runnable onDone) {
        List<AppDatabase.GmProvider> provs = db.listGmProviders();
        if (provs.isEmpty()) {

            showStyledConfirm(com.linyuan.app.core.TaskModelPickerText.notConfiguredTitle(),
                    com.linyuan.app.core.TaskModelPickerText.notConfiguredBody(),
                    com.linyuan.app.core.TaskModelPickerText.acknowledgeButton(), false, null);
            return;
        }
        final java.util.List<String> names = new java.util.ArrayList<>();
        final java.util.List<String> subs = new java.util.ArrayList<>();
        final java.util.List<AppDatabase.GmProvider> ordered = new java.util.ArrayList<>();
        buildProviderChoices(provs, names, subs, ordered);

        int cur = taskModelCurrentIndex(ordered, baseOut, modelOut);
        showStyledListPicker(null, com.linyuan.app.core.TaskModelPickerText.providerPickerTitle(),
                names.toArray(new String[0]), subs.toArray(new String[0]), cur,
                which -> handleProviderPicked(which, ordered, modelOut, baseOut, keyOut, onDone));
    }

    /** 服务商选择列表：首项「跟随全局设置」，其后每个服务商一行（地址 · 模型数）。 */
    private void buildProviderChoices(List<AppDatabase.GmProvider> provs, List<String> names,
                                      List<String> subs, List<AppDatabase.GmProvider> ordered) {
        names.add(com.linyuan.app.core.TaskModelPickerText.followGlobal());
        subs.add(com.linyuan.app.core.TaskModelPickerText.followGlobalSubtitle());
        ordered.add(null);
        for (AppDatabase.GmProvider p : provs) {
            names.add(com.linyuan.app.core.ProviderChoiceText.name(p.name, p.id));
            subs.add(com.linyuan.app.core.ProviderChoiceText.subtitle(p.baseUrl, p.modelList().size()));
            ordered.add(p);
        }
    }

    /** 当前选中项：按 baseUrl 匹配服务商，匹配不到回到 0（跟随全局）。 */
    private int taskModelCurrentIndex(List<AppDatabase.GmProvider> ordered, String[] baseOut, String[] modelOut) {
        int cur = 0;
        if (baseOut[0] != null && !baseOut[0].isEmpty()) {
            for (int i = 1; i < ordered.size(); i++) {
                AppDatabase.GmProvider p = ordered.get(i);
                if (p != null && baseOut[0].equals(p.baseUrl)) { cur = i; break; }
            }

            if (cur == 0 && modelOut[0] != null && !modelOut[0].isEmpty()) cur = 0;
        }
        return cur;
    }

    /** 选中服务商之后：0 清空跟随全局；否则弹出该服务商的模型列表并写回三处输出。 */
    private void handleProviderPicked(int which, List<AppDatabase.GmProvider> ordered, String[] modelOut,
                                      String[] baseOut, String[] keyOut, Runnable onDone) {
                    if (which == 0) {

                        modelOut[0] = ""; baseOut[0] = ""; keyOut[0] = "";
                        onDone.run();
                        return;
                    }
                    AppDatabase.GmProvider p = ordered.get(which);
                    if (p == null) return;
                    List<String> models = p.modelList();
                    if (models.isEmpty()) {
                        toast(com.linyuan.app.core.ModelConfigText.noModelsHint());
                        return;
                    }

                    int mcur = models.indexOf(modelOut[0]);
                    showStyledListPicker(null, com.linyuan.app.core.TaskModelPickerText.modelPickerTitle(p.name),
                            models.toArray(new String[0]), new String[models.size()], Math.max(0, mcur),
                            mi -> {
                                modelOut[0] = models.get(mi);
                                baseOut[0] = p.baseUrl == null ? "" : p.baseUrl;
                                keyOut[0] = p.apiKey == null ? "" : p.apiKey;
                                onDone.run();
                                toast(com.linyuan.app.core.ModelConfigText.taskWillUse(modelOut[0]));
                            });
    }

    @Override public void showStyledListPicker(View anchor, String title, final String[] items, final String[] subs,
                                      int currentIndex, java.util.function.IntConsumer onPick) {
        StyledDialogs.listPicker(styledDialogsHost(), title, items, subs, currentIndex, onPick);
    }

    @Override public EditText field(LinearLayout parent, String label, String value, String hint) {
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(col(R.color.muted));
        l.setTextSize(11);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.setMargins(0, dp(10), 0, 0);
        parent.addView(l, llp);

        EditText e = new EditText(this);
        e.setText(value == null ? "" : value);
        e.setHint(hint == null ? "" : hint);
        e.setBackgroundResource(R.drawable.bg_edit);
        e.setPadding(dp(12), dp(12), dp(12), dp(12));
        e.setTextColor(col(R.color.text));
        e.setHintTextColor(col(R.color.muted));
        e.setTextSize(13);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.setMargins(0, dp(4), 0, 0);
        parent.addView(e, elp);

        MaskedFieldMenu.attach(e);
        MaskedFieldMenu.addPasteButton(e);
        return e;
    }

    private void attachPasswordToggle(EditText et) {

        MaskedFieldMenu.attachMaskToggle(et);
    }

    private String appSigningSha1() {
        String sha1 = AmapHolder.signingSha1(this);
        if (sha1 != null) return sha1;
        return com.linyuan.app.core.GuideText.sha1Unavailable();
    }

    /** 读输入框里的文字（按钮显示模型名用）。 */
    private static String textOf(EditText et) {
        return et == null ? "" : et.getText().toString().trim();
    }

    /** 把「选择模型」按钮的文字设成当前模型名；空的时候显示「选择模型」。 */
    void bindModelButton(final Button btn, String modelName) {
        if (btn == null) return;
        // Android Button 默认 textAllCaps：模型名这类标识符必须显式关掉，否则显示成大写。
        btn.setAllCaps(false);
        btn.setText(com.linyuan.app.core.ModelButtonText.label(modelName));
    }

    /** 选完模型后，把五个按钮的文字统一刷新。 */
    void refreshModelButtons() {
        bindModelButton(findViewById(R.id.pickEmbeddingProviderButton), textOf(settingsEmbeddingModel));
        bindModelButton(findViewById(R.id.pickVisionProviderButton), textOf(settingsVisionModel));
        bindModelButton(findViewById(R.id.pickPersonaProviderButton), settings.personaModel);
        bindModelButton(findViewById(R.id.pickCompactProviderButton), settings.compactModel);
        bindModelButton(findViewById(R.id.pickMemoryProviderButton), settings.memoryModel);
    }

    void pickProviderThenModel(final EditText baseUrlEt, final EditText apiKeyEt, final EditText modelEt) {
        providerWiring().pickProviderThenModel(baseUrlEt, apiKeyEt, modelEt);
    }

    /**
     * 同上；apiKeyEt 为 null 时（2026-10-14 起三个辅助模型区块不再显示 API 密钥框）
     * 把服务商自带的密钥交给 keySink，避免落到"回退主对话密钥"的错误路径。
     */
    void pickProviderThenModel(final EditText baseUrlEt, final EditText apiKeyEt, final EditText modelEt,
                               final java.util.function.Consumer<String> keySink) {
        providerWiring().pickProviderThenModel(baseUrlEt, apiKeyEt, modelEt, keySink);
    }

    @Override public Button smallButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(col(R.color.text2));
        button.setTextSize(11);
        button.setAllCaps(false);
        button.setBackgroundResource(R.drawable.btn_ghost);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setPadding(dp(10), dp(5), dp(10), dp(5));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(6), 0, 0, 0);
        button.setLayoutParams(params);
        return button;
    }

    void switchTab(int tab) {

        try { PhoneAwareness.noteInAppStep(this, tab == 1 ? com.linyuan.app.core.NavigationText.settingsPageLabel() : com.linyuan.app.core.NavigationText.chatPageLabel()); } catch (Throwable ignored) { }

        if (tab == currentTab) {
            if (tab == 0 && callPanel.getVisibility() == View.VISIBLE) return;
            if (tab == 1 && settingsPanel.getVisibility() == View.VISIBLE) return;
        }
        currentTab = tab;        imagePicker.hide();
        if (groupChat != null && groupChat.isVisible()) groupChat.hide();
        gmAttachTarget = null;
        callPanel.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        memoryPanel.setVisibility(View.GONE);

        if (docsPanel != null) docsPanel.setVisibility(View.GONE);
        if (galleryPanel != null) galleryPanel.setVisibility(View.GONE);
        if (galleryView != null) galleryView.hide();

        hideInputPlusPanel();
        settingsPanel.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);

        if (tab == 1) {
            collapseAllSections();
            syncToolIterationsFromPrefs();
        }

        if (tab != 0 && scrollDownArrow != null) scrollDownArrow.setVisibility(View.GONE);
        if (settingsBackBar != null) settingsBackBar.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        if (settingsBackTitle != null) settingsBackTitle.setText(com.linyuan.app.core.NavigationText.settingsTitle());

        if (headerActions != null) {
            headerActions.setVisibility(tab == 0 || callSession().isActive() ? View.VISIBLE : View.GONE);
        }
        if (headerTitle != null) {
            headerTitle.setText(com.linyuan.app.core.NavigationText.tabTitle(tab));

            headerTitle.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
            if (statusText != null && tab != 0) statusText.setVisibility(View.GONE);
        }
        View panel = tab == 0 ? callPanel : settingsPanel;
        animatePanelIn(panel);
        if (tab == 0) renderAllMessages();

    }


    private void openMemoryInSettings() {
        try { PhoneAwareness.noteInAppStep(this, com.linyuan.app.core.NavigationText.memoryLibraryTitle()); } catch (Throwable ignored) { }
        settingsPanel.setVisibility(View.GONE);
        memoryPanel.setVisibility(View.VISIBLE);

        if (headerTitle != null) headerTitle.setText(com.linyuan.app.core.NavigationText.memoryLibraryTitle());

        loadMemoryUi();
        loadKnowledgeUi();
        showMemoryBackButton();

        ScrollView memoryScrollView = findViewById(R.id.memoryScroll);
        if (memoryScrollView != null) memoryScrollView.scrollTo(0, 0);
    }

    private void showMemoryBackButton() {

        ViewGroup parent = (ViewGroup) memoryPanel;
        if (parent == null) return;
        View old = parent.findViewWithTag("memoryBackBtn");
        if (old != null) parent.removeView(old);
    }

    private void animatePanelIn(View v) {
        if (v == null) return;
        v.setAlpha(0f);
        v.setTranslationY(dp(10));
        v.animate().alpha(1f).translationY(0f).setDuration(260).start();
    }

    private com.linyuan.app.ui.DocsPanel docsUi;

    private void openDocsInSettings() {
        if (docsUi == null) docsUi = new com.linyuan.app.ui.DocsPanel(this, this);
        docsUi.open();
    }

    private GalleryView galleryView;
    int galleryReturnTab = 1;
    private void openGalleryInSettings() {
        try { PhoneAwareness.noteInAppStep(this, com.linyuan.app.core.NavigationText.galleryTitle()); } catch (Throwable ignored) { }
        galleryReturnTab = currentTab;
        callPanel.setVisibility(View.GONE);
        settingsPanel.setVisibility(View.GONE);
        if (memoryPanel != null) memoryPanel.setVisibility(View.GONE);
        if (docsPanel != null) docsPanel.setVisibility(View.GONE);
        if (galleryPanel == null) {
            toast(com.linyuan.app.core.NavigationText.galleryOpenFailed());
            return;
        }
        if (galleryView == null) galleryView = new GalleryView(this, galleryPanel);
        galleryView.show();
        if (headerTitle != null) headerTitle.setText(com.linyuan.app.core.NavigationText.galleryTitle());
    }

    /**
     * 面板里改了「工具轮数」之后，把内存副本也同步过来（2026-10-17 补）。
     *
     * <p>用户 2026-10-17 定：这个值只留一处可配。但盘上改了不等于内存里改了 ——
     * 主对话、设置页那个输入框、群聊手里的 `settings` 都是启动时加载的同一份内存副本；
     * 只写 prefs 的话，用户得重启才作数，正是他反复说的"我设了也不作数"。
     * 面板保存时调这里；磁盘仍是唯一事实来源（下次启动从它加载）。
     */
    void syncToolIterationsFromPrefs() {
        int itersNow = SubAgentRunner.maxIters(this);
        if (settings != null) settings.maxToolIterations = itersNow;
        if (settingsMaxToolIterations != null) {
            settingsMaxToolIterations.setText(String.valueOf(itersNow));
        }
    }

    /** 感知树（用户 2026-10-13 要求，知识图谱式档案树）。
     *  2026-10-17 用户要求：入口从设置页搬到助手加号弹窗第三页，所以改成包级可见（AssistantPanel 要调）。 */
    void openPerceptionRecords() {
        try { PhoneAwareness.noteInAppStep(this, com.linyuan.app.core.NavigationText.perceptionTitle()); } catch (Throwable ignored) { }
        try {
            new PerceptionView(this, this, db).show();
        } catch (Throwable t) {
            android.util.Log.w("VC_PERCEPTION", com.linyuan.app.core.PlatformLogText.perceptionTreeOpenFailed(t));
            toast(com.linyuan.app.core.NavigationText.perceptionOpenFailed(t.getMessage()));
        }
    }

    private void launchBackupExportPicker() {
        backupFlow().launchExportPicker();
    }

    private void launchBackupImportPicker() {
        backupFlow().launchImportPicker();
    }

    private void shareMemoryBackupToWeChat() {
        backupFlow().shareToChat();
    }

    @Override public File saveTextToDownloads(String fileName, String content) {
        return DownloadsSaver.save(this, fileName, content);
    }


    /** 基础对话 / 采样 / 超时与惩罚项。 */

    /** 记忆整理开关、权重与各 token 预算。 */

    /** 联网搜索密钥池与通知开关。 */

    /** 视觉模型、高德 Key、声纹。 */

    /** 把设置页当前输入读成一个新的 AppSettings；不动存储、不刷新界面。 */

    /** 主对话字段：语言/语速/提示词/采样参数/思考档位/限流惩罚/超时。 */

    /** 记忆与预算字段：记忆开关/衰减/整理模型权重/四类 token 预算/工具轮数。 */

    /** 搜索相关字段：通知开关/搜索接口/websearch/密钥池/间隔节流。 */

    /** 辅助模型字段：embedding/视觉/无输入框字段搬运/声纹。 */


    private AssistantSupport assistantSupport;

    private AssistantSupport assistantSupport() {
        if (assistantSupport == null) assistantSupport = new AssistantSupport(new AssistantSupportHost());
        return assistantSupport;
    }

    private final class AssistantSupportHost implements AssistantSupport.Host {
        @Override public MainActivity activity() { return MainActivity.this; }
        @Override public Context context() { return MainActivity.this; }
        @Override public AppSettings settings() { return settings; }
        @Override public AppDatabase db() { return db; }
        @Override public AppSettings loadSettings() { return MainActivity.this.loadSettings(); }
        @Override public JSONArray buildAllTools(boolean assistant) { return MainActivity.this.buildAllTools(assistant); }
        @Override public int estimateTokens(String text) { return MainActivity.this.estimateTokens(text); }
        @Override public int assistantPartitionBudget() { return MainActivity.this.assistantPartitionBudget(); }
    }


    static boolean isBlank(String value) { return value == null || value.trim().isEmpty(); }


    private void openAssistantPanel() {
        try { PhoneAwareness.noteInAppStep(this, com.linyuan.app.core.NavigationText.assistantStep()); } catch (Throwable ignored) { }
        new AssistantPanel(this).show();
    }

    /** 助手面板要在按钮上显示"当前用哪个模型"，没单独设过时显示主对话这个。 */
    String currentChatModelLabel() {
        return settings == null || settings.model == null ? "" : settings.model.trim();
    }

    public AppSettings buildAssistantSettings(String model, String baseUrl, String apiKey, int thinkLevel) {
        return assistantSupport().buildAssistantSettings(model, baseUrl, apiKey, thinkLevel);
    }

    public JSONArray buildAssistantTools() {
        return assistantSupport().buildAssistantTools();
    }

    public String buildAssistantSubAgentBlock(String agentId) {
        return assistantSupport().buildAssistantSubAgentBlock(agentId);
    }

    public static boolean isSubAgentTool(String name) {
        return com.linyuan.app.tools.ToolHost.isSubAgentTool(name);
    }

    public String handleSubAgentTool(String agentId, JSONObject args) {
        return assistantSupport().handleSubAgentTool(agentId, args);
    }

    /** 已经占着屏幕操作工具的那个子智能体（排除 excludeId），没有就返回 null。*/
    String screenToolHolder(String agentId, String excludeId) {
        return assistantSupport().screenToolHolder(agentId, excludeId);
    }

    public String handleManageSubAgent(String agentId, JSONObject args) {
        return assistantSupport().handleManageSubAgent(agentId, args);
    }

    public String buildAssistantPrompt(String queryText, String rolePrompt) {
        return assistantSupport().buildAssistantPrompt(queryText, rolePrompt);
    }

    public String buildAssistantPrompt(String queryText) {
        return assistantSupport().buildAssistantPrompt(queryText);
    }

    /**
     * 定时激活：把「现在排了哪些时间」和这套工具怎么用讲给它听。
     * 措辞用处境式（不给禁令），跟工作块、框架块的风格一致。
     */
    String buildTimerBlock() {
        return assistantSupport().buildTimerBlock();
    }

    String buildAssistantUsageReport(long convId) {
        return assistantSupport().buildAssistantUsageReport(convId);
    }

    int effectiveGlobalThinkLevel() {
        return assistantSupport().effectiveGlobalThinkLevel();
    }

    void showProviderModelPicker(final String[] modelOut, final String[] baseOut,
                                 final String[] keyOut, final Runnable onDone) {
        providerWiring().showProviderModelPicker(modelOut, baseOut, keyOut, onDone);
    }

    /**
     * 子智能体编辑弹窗的「服务商 / 模型」：清单来自**子智能体服务商**（原「助手服务商」，
     * 2026-10-20 更名）。这套是给子智能体专用的：主助手建子智能体时从这里挑。
     * 主助手自己用哪个大模型**不走这里** —— 加号面板那个按钮调的是 `showProviderModelPicker`
     * （设置页的全局服务商，用户 2026-10-20 定；此前"助手独立一套"是更早一轮的要求，已反转）。
     */
    void showAsstProviderModelPicker(final String[] modelOut, final String[] baseOut,
                                     final String[] keyOut, final Runnable onDone) {
        providerWiring().showAsstProviderModelPicker(modelOut, baseOut, keyOut, onDone);
    }

    private AppSettings loadSettings() {
        return providerWiring().loadSettings();
    }


    /** 开始说话：状态栏提示「正在听…」。 */

    /** 一句话录完：去重、退出清理、太短重来，其余交给 processVrSample 在后台分析。 */

    /** 后台分析一段录音：取声纹 → 注册就攒样本、测试就比阈值。 */

    /** 注册：还没凑够就把这一句记下并接着录，凑够就落库。 */

    /** 测试：和存的声纹比余弦相似度，把百分比与结论给用户。 */

    /** 采集被拒：记日志并把原因写到状态栏。 */

    /** 采集出错：写状态栏，第一次出错就当作「这次录音结束」。 */


    /** 蒸馏用的对话样本：单聊 + 群聊，按最近 300 条各取一份。 */

    /** 拼单聊与群聊样本并截到 12 万字符；总量不足 5 条返回 null。 */

    /** 画像落内存 + 偏好文件，并记下这次分析的条数与时间。 */

    /** 蒸馏失败：复位标志，手动模式如实报错。 */


    /**
     * 三个辅助模型（人格蒸馏 / 记忆整理 / 会话压缩）的思考档位按钮。
     *
     * 用户 2026-10-13：「记忆整理好像都没有会调节档位的思考档位的按钮」。
     * 档位值与 ReasoningNegotiator 一致（0 关 ~ 4 最高）；选择即时持久化到
     * settings 对应字段 + prefs，三个请求构建处再按各自字段调 applyReasoning。
     * 默认 0（关）——与改动前的行为一致（这几处原本都是 enable_thinking:false）。
     */
    void bindAuxThinkButton(int buttonId, final String prefsKey, final String label) {
        miscOps().bindAuxThinkButton(buttonId, prefsKey, label);
    }


    private void confirmClearAll() {
        miscOps().confirmClearAll();
    }

    private String formatDur(long ms) {
        return com.linyuan.app.core.DurationText.chip(ms);
    }

    String formatMessageTime(long millis) {
        return com.linyuan.app.core.RelativeTime.format(millis, System.currentTimeMillis());
    }

    private BrowserPanel browserPanel;

    AmapMapPanel mapPanel;

    private void requestPermissionGroup(String grantedToast, String... perms) {
        try {
            java.util.List<String> want = new java.util.ArrayList<>();
            for (String p : perms) {
                if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) want.add(p);
            }
            if (want.isEmpty()) {
                toast(grantedToast);
                refreshPhoneAwarenessStatus();
                return;
            }
            requestPermissions(want.toArray(new String[0]), PERMISSION_PHONE_AWARENESS);
        } catch (Throwable ignored) { }
    }

    private void requestLocationPermission() {
        requestPermissionGroup(com.linyuan.app.core.PermissionText.locationGranted(), "android.permission.ACCESS_FINE_LOCATION");
    }

    private void requestActivityPermission() {
        requestPermissionGroup(com.linyuan.app.core.PermissionText.activityGranted(), "android.permission.ACTIVITY_RECOGNITION");
    }

    private void requestSmsPermission() {
        requestPermissionGroup(com.linyuan.app.core.PermissionText.smsGranted(), "android.permission.READ_SMS");
    }

    private void requestContactsPermissions() {
        requestPermissionGroup(com.linyuan.app.core.PermissionText.contactsGranted(), "android.permission.READ_CONTACTS",
                "android.permission.WRITE_CONTACTS", "android.permission.CALL_PHONE");
    }

    private void requestCalendarPermission() {
        requestPermissionGroup(com.linyuan.app.core.PermissionText.calendarGranted(), "android.permission.READ_CALENDAR");
    }

    private void requestCallLogPermission() {
        requestPermissionGroup(com.linyuan.app.core.PermissionText.callLogGranted(), "android.permission.READ_CALL_LOG");
    }

    private void buildOrRefreshPhoneAwarenessUi() {
        try {
            if (phoneAwareness != null) {
                phoneAwareness.refresh();
            } else {
                ViewGroup content = settingsContentGroup();
                if (content != null) phoneAwareness = PhoneAwarenessSection.attach(phoneAwarenessHost(), content);
            }
            applySettingsLayoutForOrientation();
        } catch (Throwable ignored) { }
    }

    private PhoneAwarenessSection phoneAwareness;

    private ViewGroup settingsContentGroup() {
        if (!(settingsPanel instanceof ViewGroup)) return null;
        ViewGroup panel = (ViewGroup) settingsPanel;
        if (panel.getChildCount() == 0) return null;
        View sv = panel.getChildAt(0);
        if (!(sv instanceof ViewGroup)) return null;
        View inner = ((ViewGroup) sv).getChildAt(0);
        return inner instanceof ViewGroup ? (ViewGroup) inner : null;
    }

    private PhoneAwarenessSection.Host phoneAwarenessHost() {
        return new PhoneAwarenessSection.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public int dp(int value) { return MainActivity.this.dp(value); }
            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
            @Override public View wrapCollapseContent(View content) { return MainActivity.this.wrapCollapseContent(content); }
            @Override public void requestLocationPermission() { MainActivity.this.requestLocationPermission(); }
            @Override public void requestCallLogPermission() { MainActivity.this.requestCallLogPermission(); }
            @Override public void requestCalendarPermission() { MainActivity.this.requestCalendarPermission(); }
            @Override public void requestContactsPermissions() { MainActivity.this.requestContactsPermissions(); }
            @Override public void requestSmsPermission() { MainActivity.this.requestSmsPermission(); }
            @Override public void requestActivityPermission() { MainActivity.this.requestActivityPermission(); }
            @Override public int phoneRowCount() { return db.countPhoneAwarenessRows(); }
            @Override public int phoneTokenCost() { return PhoneAwareness.tokenCost(MainActivity.this, db); }
            @Override public void clearPhoneRows() { db.clearPhoneAwareness(); }
            @Override public void showConfirm(String title, String message, String positiveText, Runnable onConfirmed) {
                MainActivity.this.showStyledConfirm(title, message, positiveText, true, onConfirmed);
            }
            @Override public void toast(String text) { MainActivity.this.toast(text); }
        };
    }

    private void refreshPhoneAwarenessStatus() {
        if (phoneAwareness != null) phoneAwareness.refresh();
    }

    public int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    boolean isLargeScreen() {
        return getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }

    private boolean isLandscape() {
        return getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }

    private boolean isWideLayout() {
        return isLandscape() && isLargeScreen();
    }

    int contentMaxWidthPx() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        if (isWideLayout()) {

            return (int) (dm.widthPixels * 0.92F);
        }

        return Math.min(dm.widthPixels, dp(720));
    }

    private final com.linyuan.app.ui.TabletSettingsLayout tabletSettings =
            new com.linyuan.app.ui.TabletSettingsLayout(new TabletSettingsHost());

    private final class TabletSettingsHost implements com.linyuan.app.ui.TabletSettingsLayout.Host {
        @Override public android.app.Activity activity() { return MainActivity.this; }
        @Override public int dp(int value) { return MainActivity.this.dp(value); }
        @Override public boolean isWideLayout() { return MainActivity.this.isWideLayout(); }
        @Override public android.view.View collapseContent(String title) {
            return collapseContents.get(title);
        }
        @Override public android.view.View phoneAwarenessView() {
            return phoneAwareness != null ? phoneAwareness.view() : null;
        }
    }

    private void applySettingsLayoutForOrientation() {
        tabletSettings.applyForOrientation();
    }
    private final com.linyuan.app.ui.ImeChannelDialog imeChannelDialog =
            new com.linyuan.app.ui.ImeChannelDialog(new ImeChannelHost());

    private final class ImeChannelHost implements com.linyuan.app.ui.ImeChannelDialog.Host {
        @Override public android.app.Activity activity() { return MainActivity.this; }
        @Override public int dp(int value) { return MainActivity.this.dp(value); }
        @Override public boolean isRestoreAfterTyping() { return settings.imeRestoreAfterTyping; }
        @Override public void setRestoreAfterTyping(boolean value) {
            settings.imeRestoreAfterTyping = value;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putBoolean("imeRestoreAfterTyping", value).apply();
        }
        @Override public void toast(String message) { MainActivity.this.toast(message); }
        @Override public void bgExecute(Runnable task) { MainActivity.this.bgExecute(task); }
        @Override public String typeViaImeChannel(String input, int speed) {
            return MainActivity.this.typeViaImeChannel(input, speed);
        }
    }
    private final com.linyuan.app.ui.AttachmentPickerPopup imagePicker =
            new com.linyuan.app.ui.AttachmentPickerPopup(new AttachmentPickerHost());

    private final class AttachmentPickerHost implements com.linyuan.app.ui.AttachmentPickerPopup.Host {
        @Override public android.app.Activity activity() { return MainActivity.this; }
        @Override public int dp(int value) { return MainActivity.this.dp(value); }
        @Override public int col(int resId) { return MainActivity.this.col(resId); }
        @Override public void launchCamera() { MainActivity.this.launchCamera(); }
        @Override public void openGallery() { MainActivity.this.openGallery(); }
        @Override public void launchDocSendPicker() { MainActivity.this.launchDocSendPicker(); }
    }
    private final com.linyuan.app.data.KnowledgeSearch knowledgeSearch =
            new com.linyuan.app.data.KnowledgeSearch(new KnowledgeSearchHost());

    private final class KnowledgeSearchHost implements com.linyuan.app.data.KnowledgeSearch.Host {
        @Override public com.linyuan.app.data.AppDatabase db() { return MainActivity.this.db; }
        @Override public com.linyuan.app.core.AppSettings settings() { return settings; }
        @Override public boolean previewNoSideEffects() { return previewNoSideEffects; }
        @Override public void markPreviewKnowledgeKeywordOnly() { previewKnowledgeKeywordOnly = true; }
        @Override public int estimateTokens(String text) { return MainActivity.this.estimateTokens(text); }
    }
    private final com.linyuan.app.data.ContextSlicer contextSlicer =
            new com.linyuan.app.data.ContextSlicer(new ContextSlicerHost());

    private final class ContextSlicerHost implements com.linyuan.app.data.ContextSlicer.Host {
        @Override public com.linyuan.app.data.AppDatabase db() { return MainActivity.this.db; }
        @Override public android.content.Context context() { return MainActivity.this; }
        @Override public com.linyuan.app.core.AppSettings settings() { return settings; }
        @Override public long conversationId() { return currentConversationId; }
        @Override public int estimateTokens(String text) { return MainActivity.this.estimateTokens(text); }
        @Override public void runBg(Runnable task) { MainActivity.this.bgExecute(task); }
    }
    private final com.linyuan.app.chat.DocImportFlow docImportFlow =
            new com.linyuan.app.chat.DocImportFlow(new DocImportFlowHost());

    private final class DocImportFlowHost implements com.linyuan.app.chat.DocImportFlow.Host {
        @Override public android.content.Context context() { return MainActivity.this; }
        @Override public void takePersistablePermission(android.net.Uri uri) {
            MainActivity.this.takePersistableUriPermission(uri);
        }
        @Override public com.linyuan.app.chat.ChatSendPipeline pipeline() {
            return MainActivity.this.sendPipeline();
        }
        @Override public void updateSendButtonMode() { MainActivity.this.updateSendButtonMode(); }
        @Override public String displayName(android.net.Uri uri) {
            return MainActivity.this.queryDisplayName(uri);
        }
        @Override public android.widget.EditText groupTarget() { return gmAttachTarget; }
        @Override public void appendGroupInput(android.widget.EditText target, String text) {
            groupChat.appendToInput(target, text);
        }
        @Override public void setStatus(String text) { statusText.setText(text); }
        @Override public void toast(String message) { MainActivity.this.toast(message); }
        @Override public void runBg(Runnable task) { MainActivity.this.bgExecute(task); }
        @Override public void runUi(Runnable task) { MainActivity.this.runOnUiThread(task); }
        @Override public void addAttachment(String kind, String path, String label) {
            MainActivity.this.addAttachment(kind, path, label);
        }
    }


    private void applyOrientationPolicy() {
        miscOps().applyOrientationPolicy();
    }


    public int dialogWidthPx(float fraction) {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int byFraction = (int) (dm.widthPixels * fraction);
        if (!isLargeScreen()) return byFraction;

        return Math.min(byFraction, Math.min(dp(560), (int) (dm.widthPixels * 0.92F)));
    }

    private int bubbleMaxWidthPx() {
        float frac = isWideLayout() ? 0.82F : 0.85F;
        return (int) (contentMaxWidthPx() * frac);
    }

    private boolean useShrinkWrapBubble() {
        return true;
    }

    public int col(int resId) {
        return getResources().getColor(resId, getTheme());
    }

    int fade(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        boolean dark = newBase.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("darkTheme", true);
        Configuration override = new Configuration();
        int night = dark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        override.uiMode = night | (newBase.getResources().getConfiguration().uiMode & ~Configuration.UI_MODE_NIGHT_MASK);
        applyOverrideConfiguration(override);
        super.attachBaseContext(newBase);
    }

    private void applyThemeChrome() {
        miscOps().applyThemeChrome();
    }

    private boolean isDarkTheme() {
        return miscOps().isDarkTheme();
    }

    private void setDarkTheme(boolean dark) {
        miscOps().setDarkTheme(dark);
    }

    public void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    /** 记忆整理器的回调只注册一次；它跑在后台线程，回来时主线程弹公告。 */
    private void bindMemoryStoreBanner() {
        miscOps().bindMemoryStoreBanner();
    }

    /**
     * 屏幕顶部的小公告（用户 2026-10-15 定）：像通知一样从上方出现，2.6 秒后自动淡出。
     * 用于"记忆已入库"这类不需要用户操作、但要让他知道发生了的事。
     */

    private void vibrate(long ms) { windowChrome().vibrate(ms); }

    private MiscOps miscOps;

    private MiscOps miscOps() {
        if (miscOps == null) miscOps = new MiscOps(this);
        return miscOps;
    }


    private MainLifecycle lifecycle;

    private MainLifecycle lifecycle() {
        if (lifecycle == null) lifecycle = new MainLifecycle(new LifecycleHost());
        return lifecycle;
    }

    private final class LifecycleHost implements MainLifecycle.Host {
        @Override public Activity activity() { return MainActivity.this; }
        @Override public Context appContext() { return getApplicationContext(); }
        @Override public DshControl dshControl() { return MainActivity.this.dshControl(); }
        @Override public VoiceInputFlow voiceInput() { return MainActivity.this.voiceInput(); }
        @Override public CallSession callSession() { return MainActivity.this.callSession(); }
        @Override public SpeechPlayback playback() { return MainActivity.this.playback(); }
        @Override public GroupChatManager groupChat() { return groupChat; }
        @Override public VoiceprintPanel vrPanel() { return vrPanel; }
        @Override public BrowserPanel browserPanel() { return browserPanel; }
        @Override public AmapMapPanel mapPanel() { return mapPanel; }
        @Override public BrowserIslandView browserIsland() { return MainActivity.this.browserIsland(); }
        @Override public AppSettings settings() { return settings; }
        @Override public AppDatabase db() { return db; }
        @Override public AudioManager audioManager() { return audioManager; }
        @Override public Handler mainHandler() { return mainHandler; }
        @Override public ExecutorService executor() { return executor; }
        @Override public ExecutorService probeExecutor() { return probeExecutor; }
        @Override public void clearProbeExecutor() { probeExecutor = null; }
        @Override public boolean isGenerating() { return isGenerating; }
        @Override public boolean settingsVisible() { return settingsPanel != null && settingsPanel.getVisibility() == View.VISIBLE; }
        @Override public long currentConversationId() { return currentConversationId; }
        @Override public void setCurrentConversation(long id) { MainActivity.this.setCurrentConversation(id); }
        @Override public void renderAllMessages() { MainActivity.this.renderAllMessages(); }
        @Override public void applySettingsLayout() { applySettingsLayoutForOrientation(); }
        @Override public void applyLargeScreenAdaptation() { ui().applyLargeScreenAdaptation(); }
        @Override public void bindMemoryStoreBanner() { MainActivity.this.bindMemoryStoreBanner(); }
        @Override public void maybeShowAutoReplyBlockedNotice() { MainActivity.this.maybeShowAutoReplyBlockedNotice(); }
        @Override public void buildOrRefreshPhoneAwarenessUi() { MainActivity.this.buildOrRefreshPhoneAwarenessUi(); }
    }


    @Override
    public void onBackPressed() {

        if (inputPlusPanel != null && inputPlusPanel.getVisibility() == View.VISIBLE) {
            hideInputPlusPanel();
            return;
        }

        if (fullscreenImageOverlay != null) {
            closeFullscreenImages();
            return;
        }

        if (browserPanel != null && browserPanel.isVisible() && browserPanel.handleBack()) return;

        if (mapPanel != null && mapPanel.isVisible() && mapPanel.handleBack()) return;

        if (groupChat != null && groupChat.isVisible() && groupChat.handleBack()) return;
        if (memoryPanel != null && memoryPanel.getVisibility() == View.VISIBLE) {
            switchTab(1);
            return;
        }
        if (docsPanel != null && docsPanel.getVisibility() == View.VISIBLE) {
            switchTab(1);
            return;
        }
        if (galleryPanel != null && galleryPanel.getVisibility() == View.VISIBLE) {
            switchTab(galleryReturnTab);
            return;
        }
        if (settingsPanel != null && settingsPanel.getVisibility() == View.VISIBLE) {
            switchTab(0);
            return;
        }

        moveTaskToBack(true);
    }

    @Override
    protected void onPause() {
        super.onPause();
        lifecycle().onPause();
    }

    private void setCallIslandActive(boolean active) {
        lifecycle().setCallIslandActive(active);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        lifecycle().onConfigurationChanged();
    }

    @Override
    protected void onResume() {
        super.onResume();
        sCurrent = new java.lang.ref.WeakReference<>(this);
        lifecycle().onResume();
    }

    @Override
    protected void onDestroy() {
        lifecycle().onDestroy();
        if (sCurrent != null && sCurrent.get() == this) sCurrent = null;
        super.onDestroy();
    }

    /** 面板与系统岛：各自容错销毁，任何一块抛错都不影响后续收尾。 */
    /** 通话与声纹采集：关标志、停 VAD、撤超时任务、停采集 VAD。 */
    /** 音频模式复位（外放关、回 NORMAL）与主线程消息清空。 */
    /** 群聊、提示音、播报、识别器与 TTS 的释放。 */
    /** 后台线程池与数据库：最后关，前面的收尾可能还要落库。 */
}
