package com.linyuan.app;

import com.linyuan.app.assistant.AssistAutoRunner;
import com.linyuan.app.perception.PerceptionView;
import com.linyuan.app.ui.UiHost;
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
import com.linyuan.app.ui.InputPlusSheet;
import com.linyuan.app.ui.MarkdownRenderer;
import com.linyuan.app.ui.EditResendDialog;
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
    private static final String PREFS = "voice_companion";

    private AppDatabase db;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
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
            android.util.Log.w("VC_TASK", "拉起主助手失败: " + t.getMessage());
            return null;
        }
        for (int i = 0; i < 24; i++) {
            try { Thread.sleep(500L); } catch (InterruptedException ie) { return null; }
            a = current();
            if (a != null) {
                android.util.Log.i("VC_TASK", "主助手已拉起（等了 " + ((i + 1) * 500) + "ms）");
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
    private Handler mainHandler = new Handler(Looper.getMainLooper());

    private <T> T withTimeout(java.util.concurrent.Callable<T> call, long timeoutMs, String what) {
        final java.util.concurrent.FutureTask<T> ft = new java.util.concurrent.FutureTask<>(call);
        Thread t = new Thread(ft, "vc-timeout");
        t.setDaemon(true);
        t.start();
        try {
            return ft.get(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.TimeoutException te) {
            ft.cancel(true);
            android.util.Log.w("VC_TIMEOUT", what + " 超时 " + timeoutMs + "ms");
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

            android.util.Log.i("VC_LIFE", "后台任务在 Activity 销毁后到达，已丢弃: " + e.getMessage());
        }
    }
    private MediaRecorder recorder;
    private File pendingRecording;
    private boolean cloudAsrEnabled = false;
    private AppSettings settings = new AppSettings();
    private com.linyuan.app.assistant.SubAgentHosts.Provider subAgentHostProvider;
    private final ConcurrentHashMap<Long, String> pendingAudio = new ConcurrentHashMap<>();
    private String systemPrompt;
    private String temperature = "0.6";
    private String maxTokens = "4000";
    private String topP = "1.0";

    private boolean ttsReady = false;
    private boolean isListening = false;

    private int currentTab = 0;

    private String interruptedReplyText = null;
    private float interruptedPlayedRatio = 0f;

    private String pendingResumeText = null;
    private String lastSearchSessionResults = null;

    private View callPanel;
    private View messagePanel;
    private View memoryPanel;

    private View docsPanel;

    private View galleryPanel;
    private View settingsPanel;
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

    private TextView settingsHint;
    private ScrollView callScroll;
    private ScrollView messageScroll;
    private View knowledgeScroll;
    private LinearLayout callMessagesContainer;
    private LinearLayout messagesContainer;
    private EditText textInput;
    private Button newChatButton;
    private Button historyButton;

    private long currentConversationId = 0;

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
                android.util.Log.i("VC_CHAT", "已申请唤醒锁（熄屏/退后台时主对话继续生成）");
            }
        } catch (Exception e) {
            android.util.Log.w("VC_CHAT", "申请唤醒锁失败: " + e.getMessage());
        }
    }

    private void releaseChatWakeLock() {
        try {
            if (chatWakeLock != null && chatWakeLock.isHeld()) {
                chatWakeLock.release();
                android.util.Log.i("VC_CHAT", "已释放唤醒锁");
            }
        } catch (Exception ignored) { }
    }
    private View progressBubbleView = null;
    private TextView progressStepText = null;

    private Button thinkLevelButton = null;
    private TextView thinkLevelHint = null;
    private int thinkLevel = 1;
    private boolean isGenerating = false;

    private java.util.concurrent.atomic.AtomicBoolean generatingStop = null;

    private View inputPlusPanel = null;
    private boolean userScrolling = false;
    private View scrollDownArrow = null;

    private final java.util.List<Long> lastInjectedMemoryIds = new java.util.ArrayList<>();

    private EditText settingsApiKey;

    private EditText settingsLanguage;
    private EditText settingsRate;
    private EditText settingsSystemPrompt;
    private EditText settingsTemperature;
    private EditText settingsMaxTokens;
    private EditText settingsTopP;
    private Switch settingsThinkingSwitch;
    private Switch settingsDarkThemeSwitch;

    private EditText settingsFrequencyPenalty;
    private EditText settingsPresencePenalty;
    private Switch settingsMemoryEnabledSwitch;
    private Switch settingsMemoryUseVectorSwitch;
    private Switch settingsMemoryUseLlmExtractSwitch;
    private Switch settingsEntityEnabledSwitch;
    private EditText settingsMemoryTimeDecay;
    private EditText settingsEmbeddingModel;
    private EditText settingsEmbeddingBaseUrl;
    private EditText settingsEmbeddingApiKey;
    private EditText settingsConnectTimeout;
    private EditText settingsReadTimeout;
    private EditText settingsMemoryExtractMaxTokens;
    private EditText settingsMemoryExtractTemperature;
    private EditText settingsMemoryWeightImportance;
    private EditText settingsMemoryWeightVector;
    private EditText settingsMemoryWeightTime;
    private EditText settingsContextBudgetTokens;
    private EditText settingsMemoryStoreBudgetTokens;
    private EditText settingsShortTermBudgetTokens;
    private EditText settingsSelfStoreBudgetTokens;
    private EditText settingsMemorySearchLimit;
    private EditText settingsMaxToolIterations;
    private Switch settingsUseMemoryToolsSwitch;
    private Switch settingsWebSearchSwitch;
    private Switch settingsGroupNotifySwitch;
    private Switch settingsChatNotifySwitch;
    private TextView settingsGroupSoundButton;
    private TextView settingsChatSoundButton;
    private TextView settingsGroupSoundTest;
    private TextView settingsChatSoundTest;
    private EditText settingsSearchKeyPool;
    private EditText settingsPoolCooldown;
    private TextView settingsPoolStatus;
    private EditText settingsWebSearchApiUrl;

    private EditText settingsSearchBaseUrl;
    private EditText settingsSearchApiKey;
    private EditText settingsSearchCount;
    private EditText settingsSearchFreshness;
    private EditText settingsSearchMinGap;
    private EditText settingsSearchPerMinute;
    private String lastToolLog = "";

    private int lastTotalTokens = 0;

    /** 最近一次请求模型自报的 prompt 占用（含 system + 工具 + 历史 + 本条消息）。
     *  故意不在 afterAiReply 里清零 —— 弹窗通常在两次请求之间打开，清掉就永远显示 0。 */
    private int lastContextTokens = 0;

    private final java.util.List<String> lastGenImagePaths = new java.util.ArrayList<>();

    private volatile String lastGenImageModel = "";
    private GroupChatManager groupChat;
    private boolean personaDistilling = false;
    private TextView personaStatusText;
    private EditText gmAttachTarget = null;
    private RippleView rippleView;

    private EditText settingsVisionBaseUrl;
    private EditText settingsVisionModel;
    private android.widget.Switch settingsVisionUseMain;
    private EditText settingsVisionApiKey;

    private EditText settingsAmapApiKey;
    private Button sendButton;
    private static final int REQ_PICK_IMAGE = 2002;
    private static final int REQ_TAKE_PHOTO = 2003;
    private android.net.Uri pendingCameraUri = null;
    private View imagePickerPopup = null;
    private View imagePickerScrim = null;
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

    private void sendText() {
        sendPipeline().sendText();
    }

    private AttachmentSlots attachmentSlots;
    private WaveformView waveform;
    private View fullscreenImageOverlay = null;

    private java.util.Map<String, View> collapseContents = new java.util.HashMap<>();
    private java.util.Map<String, TextView> collapseArrows = new java.util.HashMap<>();

    private VoiceprintManager voiceprint;
    private TextView vrStatusText;
    private Button vrEnrollButton;
    private Button vrTestButton;
    private Button vrClearButton;
    private Switch vrEnableSwitch;
    private EditText vrThresholdEdit;
    private VoiceActivityDetector vrCaptureVad;
    private boolean vrCapturing;

    private final java.util.List<float[]> vrEnrollSamples = new java.util.ArrayList<>();
    private static final int VR_ENROLL_SAMPLES = 3;
    private Runnable vrTimeoutRunnable;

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
        subAgentHostProvider = new com.linyuan.app.assistant.SubAgentHosts.Provider() {
            @Override public com.linyuan.app.assistant.SubAgentHost current() { return MainActivity.current(); }
            @Override public com.linyuan.app.assistant.SubAgentHost wake(android.content.Context c) { return MainActivity.wake(c); }
        };
        com.linyuan.app.assistant.SubAgentHosts.install(subAgentHostProvider);
    }

    /** 各类「只跑一次」的迁移与修补（都自带 once 标记）。 */
    private void runOneTimeRepairs() {
        bumpSearchPerMinuteOnce();
        applySearchLimitSettings();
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

        applyLargeScreenAdaptation();

        applyOrientationPolicy();
        bindInteractions();
        bindSettingsValues();
    }

    /** 引擎预热：音效、推理协商、声纹自检与预热、语音识别与 TTS。 */
    private void warmUpEngines() {

        try { WorkSound.warmUp(getApplicationContext()); } catch (Exception ignored) { }

        try { ReasoningNegotiator.init(getApplicationContext()); } catch (Exception ignored) { }

        if (new File(getFilesDir(), "selftest.flag").exists()) {
            bgExecute(() -> {
                final String r = voiceprint.selfTest();
                runOnUiThread(() -> {
                    toast("端上声纹自检：" + r);
                    if (vrStatusText != null) vrStatusText.setText("自检 " + r);
                });
                android.util.Log.i("VoiceprintSelftest", r);
                new File(getFilesDir(), "selftest.flag").delete();
            });
        }
        initRecognizer();
        initTts();

        if (settings.voiceprintEnabled || settings.voiceprintEnrolled) {
            bgExecute(() -> {
                try {
                    long t0 = System.currentTimeMillis();
                    voiceprint.warmUp();
                    android.util.Log.i("VC_VOICEPRINT", "模型预热完成 " + (System.currentTimeMillis() - t0) + "ms");
                } catch (Throwable t) {
                    android.util.Log.w("VC_VOICEPRINT", "模型预热失败（不影响功能，届时再加载）: " + t);
                }
            });
        }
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

    /** dsh 伴生服务、悬浮球/后台岛、下拉箭头、主题与触摸监听。 */
    private void attachOverlays() {
        DshCompanionService.start(this);
        dshControl().handleDshIntent(getIntent());
        requestAudioPermissionIfNeeded();
        setupFloatBallAndBackground();
        createScrollDownArrow();
        attachScrollTouchListeners();
        applyThemeChrome();
    }

    /** 设置页输入框的「粘贴」按钮菜单。 */
    private void initPasteMenus() {
        try {
            View sp = findViewById(R.id.settingsPanel);
            if (sp instanceof ViewGroup) MaskedFieldMenu.attachTree((ViewGroup) sp);
        } catch (Throwable t) {
            android.util.Log.w("VC_SETTINGS", "设置页输入框粘贴按钮初始化失败: " + t);
        }
    }

    /** 启动淡入。 */
    private void fadeInContent() {
        View decorRoot = findViewById(android.R.id.content);
        decorRoot.setAlpha(0f);
        decorRoot.animate().alpha(1f).setDuration(320).start();
    }

    /**
     * Android 15 强制 edge-to-edge 后，布局里的 fitsSystemWindows 不再把输入条抬到
     * 手势导航条上方 —— 发送「＋」的下半截落在导航条触摸区里，点不到。
     * 这里显式按 navigationBars inset 给根布局加底部内边距。
     */
    private void applyNavigationBarInset() {
        if (Build.VERSION.SDK_INT < 35) return;
        View content = findViewById(android.R.id.content);
        if (content == null) return;
        final int baseBottom = content.getPaddingBottom();
        content.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom = 0;
            if (Build.VERSION.SDK_INT >= 30) {
                bottom = insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom;
            } else {
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), baseBottom + bottom);
            return insets;
        });
        content.requestApplyInsets();
    }

    private void setupFloatBallAndBackground() {
        if (android.provider.Settings.canDrawOverlays(this)) {
            FloatBallService.start(this);
            return;
        }
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (sp.getBoolean("overlayPromptShown", false)) return;
        sp.edit().putBoolean("overlayPromptShown", true).apply();
        StyledDialog.confirm(this, "开启后台运行",
                "需要先允许「显示在其他应用上层」。", "去开启", false, () -> {
                    try {
                        Intent intent = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                    } catch (Exception e) {
                        toast("请手动到 设置→应用→lin渊→悬浮窗 开启");
                    }
                });
    }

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

    private static final String DSH_TOOL = com.linyuan.app.tools.ToolRegistry.DSH_TOOL;

    private static String jsonText(JSONObject o, String key) {
        String v = o == null ? "" : o.optString(key, "");
        return "null".equals(v) ? "" : v;
    }

    private void dshRpc(String op, JSONObject args, DshClient.RpcCallback cb) {
        DshClient c = DshClient.get(this);
        if (!c.isConnected()) {
            DshCompanionService.start(this);
            if (cb != null) cb.onResult(false, null, "电脑连接断了");
            return;
        }
        c.rpc(op, args == null ? new JSONObject() : args, cb);
    }

    private JSONObject dshRpcSync(String op, JSONObject args) throws Exception {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            throw new IllegalStateException("电脑 RPC 不能在主线程同步调用");
        }
        final JSONObject[] out = new JSONObject[1];
        final String[] err = new String[1];
        CountDownLatch latch = new CountDownLatch(1);
        dshRpc(op, args, (ok, result, error) -> {
            out[0] = ok ? result : null;
            err[0] = error;
            latch.countDown();
        });
        if (!latch.await(18, TimeUnit.SECONDS)) throw new Exception("电脑端没有响应（超时）");
        if (out[0] == null) throw new Exception(err[0] == null || err[0].isEmpty() ? "电脑端返回失败" : err[0]);
        return out[0];
    }

    private DshControl dshControl;

    private DshControl dshControl() {
        if (dshControl == null) dshControl = new DshControl(dshControlHost());
        return dshControl;
    }

    private DshControl.Host dshControlHost() {
        return new DshControl.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public Context context() { return MainActivity.this; }
            @Override public int dp(int value) { return MainActivity.this.dp(value); }
            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public AppDatabase db() { return db; }
            @Override public long conversationId() { return currentConversationId; }
            @Override public String jsonText(JSONObject obj, String key) { return MainActivity.this.jsonText(obj, key); }
            @Override public void dshRpc(String op, JSONObject args, com.linyuan.app.dsh.DshClient.RpcCallback callback) {
                MainActivity.this.dshRpc(op, args, callback);
            }
            @Override public String sendTask(String title, String prompt) { return sendDshTaskInternal(title, prompt); }
            @Override public void refreshChat(long conversationId, long focusMessageId) {
                MainActivity.this.refreshDshChat(conversationId, focusMessageId);
            }
            @Override public String formatMessageTime(long time) { return MainActivity.this.formatMessageTime(time); }
            @Override public void startPairing() {
                startActivity(new Intent(MainActivity.this, DshPairActivity.class));
            }
            @Override public void switchConversation(long conversationId) {
                setCurrentConversation(conversationId);
                renderAllMessages();
            }
            @Override public void scrollToBottom() { MainActivity.this.scrollToBottom(callScroll); }
            @Override public void scrollToMessage(long messageId) { MainActivity.this.scrollToMessage(messageId); }
            @Override public void postDelayed(Runnable task, long delayMs) { callScroll.postDelayed(task, delayMs); }
        };
    }

    private DshPickers.Host dshPickerHost() {
        return new DshPickers.Host() {
            @Override public android.app.Activity activity() { return MainActivity.this; }
            @Override public int dp(int value) { return MainActivity.this.dp(value); }
            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
            @Override public void toast(String message) { MainActivity.this.toast(message); }
            @Override public void dshRpc(String op, JSONObject args, com.linyuan.app.dsh.DshClient.RpcCallback callback) {
                MainActivity.this.dshRpc(op, args, callback);
            }
            @Override public long conversationId() { return currentConversationId; }
            @Override public void refreshStatus() { dshControl().refreshDshControlStatus(); }
            @Override public String jsonText(JSONObject obj, String key) { return MainActivity.this.jsonText(obj, key); }
        };
    }

    private void refreshDshChat(long conversationId, long focusMessageId) {
        refreshDshChat(conversationId, focusMessageId, 0);
    }

    private void refreshDshChat(long conversationId, long focusMessageId, int attempt) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (isGenerating && attempt < 120) {
                mainHandler.postDelayed(() -> refreshDshChat(conversationId, focusMessageId, attempt + 1), 800);
                return;
            }
            if (conversationId != currentConversationId) return;
            if (focusMessageId > 0) renderer().setKeepScrollOnNextRender(true);
            renderAllMessages();
            if (focusMessageId > 0) {
                callScroll.postDelayed(() -> scrollToMessage(focusMessageId), 120);
            }
        });
    }

    private String sendDshTaskInternal(String title, String prompt) {
        if (!DshStore.isPaired(this)) {
            return "手机还没连接电脑。请让用户在输入框「＋」→「连电脑」里扫码配对后再试。";
        }
        if (!DshStore.enabled(this)) {
            return "手机上的电脑连接已关闭。请用户在「＋」→「连电脑」里重新连接。";
        }
        String text = prompt == null ? "" : prompt.trim();
        if (text.isEmpty()) return "任务内容是空的，没有发送。";
        final long conv = currentConversationId;
        if (conv <= 0) return "当前没有有效对话，无法绑定电脑会话。";
        DshClient client = DshClient.get(this);
        if (!client.isConnected()) {
            DshCompanionService.start(this);
            return "电脑端当前未连接（" + dshControl().dshStateLabel(client.state()) + "）。已经让它在后台重连，请稍后再发一次。";
        }
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) {
            String first = text.split("\\r?\\n", 2)[0].trim();
            t = first.length() > 30 ? first.substring(0, 30) + "…" : first;
        }
        String requestId = java.util.UUID.randomUUID().toString();
        db.createDshTask(requestId, conv, t, text);
        long mid = db.insertDshTaskMessage(conv, requestId, t);
        boolean sent = client.sendTask(requestId, conv, t, text);
        if (!sent) {
            client.failTaskLocally(requestId, "连接在发送瞬间断开，任务没有送到电脑");
            refreshDshChat(conv, mid);
            return "任务没有发出去：连接刚好断了。任务卡显示为失败，可以点「重发」。";
        }
        refreshDshChat(conv, mid);
        return "已投递到电脑（任务卡已插入当前对话，request_id=" + requestId + "）。"
                + "电脑端会异步执行，完成后会自动通知用户；不要在回复里编造执行结果。"
                + "用户问进度或结果时，用 action=task_status 读取。";
    }

    private String handleDshTool(JSONObject args) throws Exception {
        return DshToolHandler.handle(dshTools(), args);
    }

    private DshToolHandler.Host dshTools() {
        return new DshToolHandler.Host() {
            public android.content.Context context() { return MainActivity.this; }

            public DshClient client() { return DshClient.get(MainActivity.this); }

            public AppDatabase db() { return db; }

            public long conversationId() { return currentConversationId; }

            public String sendTask(String title, String task) { return sendDshTaskInternal(title, task); }

            public JSONObject rpc(String op, JSONObject a) throws Exception { return dshRpcSync(op, a); }
        };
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
            @Override public void showSavedLoginsDialog() { MainActivity.this.showSavedLoginsDialog(); }
            @Override public void bindWebLinksHost(LinearLayout host) {
                plusWebLinksHost = host;
                renderPlusWebLinks();
            }
            @Override public void bindLoginRow(TextView row) {
                loginMgmtRow = row;
                refreshLoginMgmtRow();
            }
        };
    }

    /** 「＋」弹窗第三页的宿主；助手加/删网页后要重画这一页。 */
    private LinearLayout plusWebLinksHost = null;

    /**
     * 画「我做的网页」那一页（2026-10-17 用户需求）。
     *
     * <p>布局：每行一个网页标签，点一下就在内置浏览器里打开；长按出「改名 / 删除」。
     * 空的时候给一行说明（告诉用户怎么加：把地址发给助手即可）——
     * 这不是"教程文字"，是空状态的唯一提示，没有它用户不知道该往哪加。
     */
    void renderPlusWebLinks() {
        LinearLayout host = plusWebLinksHost;
        if (host == null) return;
        host.removeAllViews();

        java.util.List<AppDatabase.WebLink> list = new java.util.ArrayList<>();
        try {
            if (db == null) db = new AppDatabase(this);
            list = db.listWebLinks();
        } catch (Throwable ignored) { }

        if (list.isEmpty()) {
            addWebLinksEmptyHint(host);
            // 空列表也要刷新这一行，否则底部只剩一条没有文字的空白按钮（2026-10-20 修）。
            refreshLoginMgmtRow();
            return;
        }

        for (final AppDatabase.WebLink w : list) {
            host.addView(buildWebLinkRow(w));
        }

        refreshLoginMgmtRow();
        addWebLinksFooterHint(host);
    }

    /** 空状态那一行说明（唯一提示：教用户把地址发给助手）。 */
    private void addWebLinksEmptyHint(LinearLayout host) {
        TextView empty = new TextView(this);
        empty.setText("还没有。把你的网页地址发给我，我就加到这里。");
        empty.setTextColor(col(R.color.muted));
        empty.setTextSize(11.5F);
        empty.setLineSpacing(dp(3), 1.0F);
        empty.setPadding(dp(10), dp(10), dp(10), dp(10));
        host.addView(empty);
    }

    /** 一行网页：🌐 标题、单行、尾巴省略；点击打开、长按改名/删除。 */
    private TextView buildWebLinkRow(final AppDatabase.WebLink w) {
        TextView row = new TextView(this);
        row.setText("🌐 " + w.title);
        row.setTextColor(col(R.color.text));
        row.setTextSize(12.5F);
        row.setSingleLine(true);
        row.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.setBackgroundResource(R.drawable.btn_secondary);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, 0, 0, dp(6));
        row.setLayoutParams(rlp);
        row.setOnClickListener(v -> {
            hideInputPlusPanel();
            openWebLink(w.url);
        });
        row.setOnLongClickListener(v -> {
            showWebLinkActions(w);
            return true;
        });
        return row;
    }

    /** 页尾一句操作提示。 */
    private void addWebLinksFooterHint(LinearLayout host) {
        TextView hint = new TextView(this);
        hint.setText("长按可改名或删除 · 发给助手就能继续加");
        hint.setTextColor(col(R.color.faint));
        hint.setTextSize(10);
        hint.setGravity(android.view.Gravity.CENTER);
        hint.setPadding(0, dp(2), 0, dp(4));
        host.addView(hint);
    }

    /** ＋弹窗第三页底部那行「已记住的登录账号」（2026-10-18）。 */
    private TextView loginMgmtRow = null;

    /** 刷新那一行的文案：没存过就写"没有"，存过就把站点数写出来。 */
    void refreshLoginMgmtRow() {
        TextView v = loginMgmtRow;
        if (v == null) return;
        int n = 0;
        try {
            if (db == null) db = new AppDatabase(this);
            n = db.listWebLogins().size();
        } catch (Throwable ignored) { }
        v.setText(n == 0 ? "🔑 已记住的登录账号：还没有"
                : "🔑 已记住的登录账号（" + n + "）");
    }

    /**
     * 已记住的登录账号：看得到站点、用户名和用过几次，可以逐个删。
     * 密码本身不显示、也不回填到任何输入框里 —— 只在打开对应网页时由预填条填进表单。
     */
    void showSavedLoginsDialog() {
        SavedLoginsDialog.show(new SavedLoginsDialog.Host() {
            @Override public Activity activity() { return MainActivity.this; }

            @Override public java.util.List<AppDatabase.WebLogin> loadLogins() {
                try {
                    if (db == null) db = new AppDatabase(MainActivity.this);
                    return db.listWebLogins();
                } catch (Throwable ignored) {
                    return new java.util.ArrayList<>();
                }
            }

            @Override public void deleteLogin(long id) {
                try {
                    if (db == null) db = new AppDatabase(MainActivity.this);
                    db.deleteWebLogin(id);
                } catch (Throwable ignored) { }
            }

            @Override public void confirm(String t, String body, Runnable onDelete) {
                showStyledConfirm(t, body, "删除", true, onDelete);
            }

            @Override public void toast(String msg) { MainActivity.this.toast(msg); }

            @Override public void onListChanged() { refreshLoginMgmtRow(); }

            @Override public int dp(int value) { return MainActivity.this.dp(value); }

            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
        });
    }

    /** 点网页标签 → 在内置浏览器里打开（跟助手 browser_open 走同一条路）。 */
    private void openWebLink(String url) {
        if (url == null || url.trim().isEmpty()) { toast("这个网页没有地址"); return; }
        try {
            if (browserPanel == null) browserPanel = new BrowserPanel(this);
            browserPanel.openUrl(url, true);
            primeBrowserIsland();
            try { PhoneAwareness.noteInAppStep(this, "打开网页"); } catch (Throwable ignored) { }
        } catch (Throwable t) {
            android.util.Log.w("VC_WEBLINK", "打开网页失败: " + t);
            toast("打不开这个网页：" + t.getMessage());
        }
    }

    /** 长按网页标签：改名 / 删除。 */
    private void showWebLinkActions(final AppDatabase.WebLink w) {
        WebLinkDialogs.showActions(webLinkDialogHost(), w);
    }

    private WebLinkDialogs.Host webLinkDialogHost() {
        return new WebLinkDialogs.Host() {
            @Override public Activity activity() { return MainActivity.this; }

            @Override public int dp(int value) { return MainActivity.this.dp(value); }

            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }

            @Override public int dialogWidthPx(float fraction) {
                return MainActivity.this.dialogWidthPx(fraction);
            }

            @Override public Button ghostBtn(String text) { return MainActivity.this.ghostBtn(text); }

            @Override public Button primaryBtn(String text, int textColor) {
                return MainActivity.this.primaryBtn(text, textColor);
            }

            @Override public void confirm(String title, String message, Runnable onConfirm) {
                showStyledConfirm(title, message, "删除", true, onConfirm);
            }

            @Override public void updateLink(long id, String title, String url) {
                try {
                    if (db == null) db = new AppDatabase(MainActivity.this);
                    db.updateWebLink(id, title, url);
                } catch (Throwable ignored) { }
            }

            @Override public void deleteLink(long id) {
                try {
                    if (db == null) db = new AppDatabase(MainActivity.this);
                    db.deleteWebLink(id);
                } catch (Throwable ignored) { }
            }

            @Override public void onLinksChanged() { renderPlusWebLinks(); }

            @Override public void toast(String msg) { MainActivity.this.toast(msg); }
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
        showStyledListPicker(anchor, "添加附件",
                new String[]{"📷 拍照", "🖼 上传图片", "📄 上传文件"},
                new String[]{"拍一张照片", "从相册选一张", "选一个文档（txt / pdf / word 等）"},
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
                return AiClient.estimateSentHistoryTokens(buildContextByTokenBudget(lastUserId, false));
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
        bindSettingsFields();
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
    private void bindSettingsFields() {
        settingsLanguage = null;
        bindChatSettingFields();
        bindMemorySettingFields();
        bindSearchSettingFields();
    }

    /** 对话域：语言/速率、系统提示词与其全屏/预览入口、采样参数。 */
    private void bindChatSettingFields() {
        settingsRate = findViewById(R.id.settingsRate);
        settingsSystemPrompt = findViewById(R.id.settingsSystemPrompt);

        settingsSystemPrompt.setVerticalScrollBarEnabled(true);
        settingsSystemPrompt.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        settingsSystemPrompt.setOnTouchListener((v, ev) -> {
            if (v.canScrollVertically(-1) || v.canScrollVertically(1)) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
            }
            return false;
        });
        Button expandSp = findViewById(R.id.expandSystemPromptButton);
        if (expandSp != null) expandSp.setOnClickListener(v -> showSystemPromptFullScreen());
        Button previewSp = findViewById(R.id.previewSystemPromptButton);
        if (previewSp != null) previewSp.setOnClickListener(v -> showSystemPromptPreview());
        settingsTemperature = findViewById(R.id.settingsTemperature);
        settingsMaxTokens = findViewById(R.id.settingsMaxTokens);
        settingsTopP = findViewById(R.id.settingsTopP);
        settingsThinkingSwitch = findViewById(R.id.settingsThinkingSwitch);
        settingsFrequencyPenalty = findViewById(R.id.settingsFrequencyPenalty);
        settingsPresencePenalty = findViewById(R.id.settingsPresencePenalty);
    }

    /** 记忆域：四个开关、时间衰减、Embedding 三件套、超时与抽取、三个权重、四类预算。 */
    private void bindMemorySettingFields() {
        settingsMemoryEnabledSwitch = findViewById(R.id.settingsMemoryEnabledSwitch);
        settingsMemoryUseVectorSwitch = findViewById(R.id.settingsMemoryUseVectorSwitch);
        settingsMemoryUseLlmExtractSwitch = findViewById(R.id.settingsMemoryUseLlmExtractSwitch);
        settingsEntityEnabledSwitch = findViewById(R.id.settingsEntityEnabledSwitch);
        settingsMemoryTimeDecay = findViewById(R.id.settingsMemoryTimeDecay);
        settingsEmbeddingModel = findViewById(R.id.settingsEmbeddingModel);
        settingsEmbeddingBaseUrl = findViewById(R.id.settingsEmbeddingBaseUrl);
        settingsEmbeddingApiKey = findViewById(R.id.settingsEmbeddingApiKey);
        settingsConnectTimeout = findViewById(R.id.settingsConnectTimeout);
        settingsReadTimeout = findViewById(R.id.settingsReadTimeout);
        settingsMemoryExtractMaxTokens = findViewById(R.id.settingsMemoryExtractMaxTokens);
        settingsMemoryExtractTemperature = findViewById(R.id.settingsMemoryExtractTemperature);
        settingsMemoryWeightImportance = findViewById(R.id.settingsMemoryWeightImportance);
        settingsMemoryWeightVector = findViewById(R.id.settingsMemoryWeightVector);
        settingsMemoryWeightTime = findViewById(R.id.settingsMemoryWeightTime);
        settingsContextBudgetTokens = findViewById(R.id.settingsContextBudgetTokens);
        settingsMemoryStoreBudgetTokens = findViewById(R.id.settingsMemoryStoreBudgetTokens);
        settingsShortTermBudgetTokens = findViewById(R.id.settingsShortTermBudgetTokens);

        settingsSelfStoreBudgetTokens = findViewById(R.id.settingsSelfStoreBudgetTokens);
        settingsMemorySearchLimit = findViewById(R.id.settingsMemorySearchLimit);
        settingsMaxToolIterations = findViewById(R.id.settingsMaxToolIterations);
        settingsUseMemoryToolsSwitch = findViewById(R.id.settingsUseMemoryToolsSwitch);
    }

    /** 搜索与通知域：联网开关、群/聊通知与提示音、密钥池、抓取服务参数、测试按钮。 */
    private void bindSearchSettingFields() {
        settingsWebSearchSwitch = findViewById(R.id.settingsWebSearchSwitch);
        settingsGroupNotifySwitch = findViewById(R.id.settingsGroupNotifySwitch);
        settingsChatNotifySwitch = findViewById(R.id.settingsChatNotifySwitch);
        settingsGroupSoundButton = findViewById(R.id.settingsGroupSoundButton);
        settingsChatSoundButton = findViewById(R.id.settingsChatSoundButton);
        settingsGroupSoundTest = findViewById(R.id.settingsGroupSoundTest);
        settingsChatSoundTest = findViewById(R.id.settingsChatSoundTest);
        settingsSearchKeyPool = findViewById(R.id.settingsSearchKeyPool);
        settingsPoolCooldown = findViewById(R.id.settingsPoolCooldown);
        settingsPoolStatus = findViewById(R.id.settingsPoolStatus);
        settingsWebSearchApiUrl = findViewById(R.id.settingsWebSearchApiUrl);
        settingsSearchBaseUrl = findViewById(R.id.settingsSearchBaseUrl);
        settingsSearchApiKey = findViewById(R.id.settingsSearchApiKey);
        settingsSearchCount = findViewById(R.id.settingsSearchCount);
        settingsSearchFreshness = findViewById(R.id.settingsSearchFreshness);
        settingsSearchMinGap = findViewById(R.id.settingsSearchMinGap);
        settingsSearchPerMinute = findViewById(R.id.settingsSearchPerMinute);
        Button testSearchBtn = findViewById(R.id.testSearchServiceButton);
        if (testSearchBtn != null) testSearchBtn.setOnClickListener(v -> testSearchService());
    }

    /** 顶栏与返回条、深色主题开关。 */
    private void bindHeaderNav() {
        rippleView = new RippleView(this);
        headerTitle = findViewById(R.id.headerTitle);
        headerActions = findViewById(R.id.headerActions);

        settingsBackBar = findViewById(R.id.settingsBackBar);
        settingsBackButton = findViewById(R.id.settingsBackButton);
        settingsBackTitle = findViewById(R.id.settingsBackTitle);
        if (settingsBackButton != null) {
            settingsBackButton.setOnClickListener(v -> navigateBackOneLevel());
        }

        if (settingsBackTitle != null) {
            settingsBackTitle.setOnClickListener(v -> navigateBackOneLevel());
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
                boolean batteryOk = isIgnoringBatteryOptimizations(this);
                if (overlayOk && batteryOk) {
                    FloatBallService.start(this);
                    toast("后台运行已就绪（熄屏不中断）");
                    return;
                }
                if (!overlayOk) {
                    try {
                        Intent intent = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                        toast("请开启「显示在其他应用上层」，返回后再点一次本按钮设置熄屏");
                    } catch (Exception e) {
                        toast("请手动到 设置→应用→lin渊→悬浮窗 开启");
                    }
                    return;
                }

                requestIgnoreBatteryOptimizations(this);
            });
        }

        Button imeChannelButton = findViewById(R.id.imeChannelButton);
        if (imeChannelButton != null) {
            imeChannelButton.setOnClickListener(v -> showImeChannelDialog());
        }
    }

    /** 视觉/高德密钥、打码开关、SHA1、辅助模型选择按钮。 */
    private void bindAuxProviders() {
        settingsVisionBaseUrl = findViewById(R.id.settingsVisionBaseUrl);
        settingsVisionModel = findViewById(R.id.settingsVisionModel);
        settingsVisionApiKey = findViewById(R.id.settingsVisionApiKey);
        settingsAmapApiKey = findViewById(R.id.settingsAmapApiKey);
        settingsVisionUseMain = findViewById(R.id.settingsVisionUseMainModel);

        attachAuxKeyToggles();
        bindAmapSha1Text();
        bindAuxModelPickers();

        hideBasicFeatureSettings();
    }

    private void attachAuxKeyToggles() {
        try {
            EditText[] keyFields = new EditText[]{
                    settingsApiKey,
                    settingsSearchApiKey,
                    settingsSearchKeyPool,
                    settingsEmbeddingApiKey,
                    settingsVisionApiKey,
                    settingsAmapApiKey
            };
            for (EditText ke : keyFields) {
                if (ke != null) attachPasswordToggle(ke);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_SETTINGS", "密钥打码初始化失败: " + e.getMessage());
        }
    }

    private void bindAmapSha1Text() {
        try {
            TextView sha = findViewById(R.id.amapSha1Text);
            if (sha != null) {
                String fp = appSigningSha1();
                sha.setText("本机签名 SHA1：\n" + fp
                        + "\n包名：" + getPackageName());
                final String fpCopy = fp;
                sha.setOnClickListener(v -> {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("sha1", fpCopy));
                        toast("已复制 SHA1");
                    }
                });
            }
        } catch (Exception e) {
            android.util.Log.w("VC_SETTINGS", "高德 SHA1 显示失败: " + e.getMessage());
        }
    }

    private void bindAuxModelPickers() {
        try {
            Button b2 = findViewById(R.id.pickEmbeddingProviderButton);
            if (b2 != null) {
                bindModelButton(b2, textOf(settingsEmbeddingModel));
                b2.setOnClickListener(v -> pickProviderThenModel(settingsEmbeddingBaseUrl, settingsEmbeddingApiKey, settingsEmbeddingModel));
            }
            Button b3 = findViewById(R.id.pickVisionProviderButton);
            if (b3 != null) {
                bindModelButton(b3, textOf(settingsVisionModel));
                b3.setOnClickListener(v -> pickProviderThenModel(settingsVisionBaseUrl, settingsVisionApiKey, settingsVisionModel));
            }
        } catch (Exception ignored) { }
    }

    /** 声纹与自我蒸馏（persona）区。 */
    /** 声纹与自我蒸馏（persona）区。 */
    private void bindVoiceprintAndPersona() {
        bindVoiceprintControls();
        bindPersonaControls();
        bindCompactModelControls();
        updatePersonaStatusUi();
    }

    private void bindVoiceprintControls() {
        vrStatusText = findViewById(R.id.vrStatusText);
        vrEnrollButton = findViewById(R.id.vrEnrollButton);
        vrTestButton = findViewById(R.id.vrTestButton);
        vrClearButton = findViewById(R.id.vrClearButton);
        vrEnableSwitch = findViewById(R.id.vrEnableSwitch);
        vrThresholdEdit = findViewById(R.id.vrThresholdEdit);
        if (vrEnrollButton != null) vrEnrollButton.setOnClickListener(v -> startVrCapture(true));
        if (vrTestButton != null) vrTestButton.setOnClickListener(v -> startVrCapture(false));
        if (vrClearButton != null) vrClearButton.setOnClickListener(v -> clearVoiceprint());
    }

    private void bindPersonaControls() {
        personaStatusText = findViewById(R.id.personaStatusText);
        Switch personaSw = findViewById(R.id.personaDistillSwitch);
        Button personaNowBtn = findViewById(R.id.personaDistillNowButton);
        Button personaViewBtn = findViewById(R.id.personaViewButton);
        Button personaClearBtn = findViewById(R.id.personaClearButton);
        EditText personaModelEt = findViewById(R.id.personaModelEdit);
        EditText personaBaseEt = findViewById(R.id.personaBaseUrlEdit);
        Button personaSaveBtn = findViewById(R.id.personaSaveModelButton);
        if (personaSw != null) {
            personaSw.setChecked(settings.personaDistillEnabled);
            personaSw.setOnCheckedChangeListener((v, checked) -> {
                settings.personaDistillEnabled = checked;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putBoolean("personaDistillEnabled", checked).apply();
                toast(checked ? "已开启自动蒸馏" : "已关闭自动蒸馏");
            });
        }
        if (personaNowBtn != null) personaNowBtn.setOnClickListener(v -> runPersonaDistillation(true));
        if (personaViewBtn != null) personaViewBtn.setOnClickListener(v -> showPersonaProfile());
        if (personaClearBtn != null) personaClearBtn.setOnClickListener(v -> confirmClearPersona());
        bindPersonaModelControls(personaModelEt, personaBaseEt, personaSaveBtn);
    }

    private void bindPersonaModelControls(EditText personaModelEt, EditText personaBaseEt, Button personaSaveBtn) {
        Button pickPersona = findViewById(R.id.pickPersonaProviderButton);
        if (pickPersona != null && personaBaseEt != null && personaModelEt != null) {
            final EditText pb = personaBaseEt, pm = personaModelEt;
            bindModelButton(pickPersona, settings.personaModel);
            pickPersona.setOnClickListener(v -> pickProviderThenModel(pb, null, pm, key -> {
                settings.personaApiKey = key;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("personaApiKey", key).apply();
            }));
        }
        if (personaModelEt != null) personaModelEt.setText(settings.personaModel);
        if (personaBaseEt != null) personaBaseEt.setText(settings.personaBaseUrl);
        bindAuxThinkButton(R.id.personaThinkButton, "personaThinkLevel", "蒸馏");
        if (personaSaveBtn != null) {
            personaSaveBtn.setOnClickListener(v -> {
                settings.personaModel = personaModelEt == null ? "" : personaModelEt.getText().toString().trim();
                settings.personaBaseUrl = personaBaseEt == null ? "" : personaBaseEt.getText().toString().trim();
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putString("personaModel", settings.personaModel)
                        .putString("personaBaseUrl", settings.personaBaseUrl)
                        .putString("personaApiKey", settings.personaApiKey)
                        .apply();
                toast("蒸馏模型配置已保存");
            });
        }
    }

    private void bindCompactModelControls() {
        EditText compactModelEt = findViewById(R.id.compactModelEdit);
        EditText compactBaseEt = findViewById(R.id.compactBaseUrlEdit);
        Button compactSaveBtn = findViewById(R.id.compactSaveModelButton);
        Button pickCompact = findViewById(R.id.pickCompactProviderButton);
        if (pickCompact != null && compactBaseEt != null && compactModelEt != null) {
            final EditText cb = compactBaseEt, cm = compactModelEt;
            bindModelButton(pickCompact, settings.compactModel);
            pickCompact.setOnClickListener(v -> pickProviderThenModel(cb, null, cm, key -> {
                settings.compactApiKey = key;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("compactApiKey", key).apply();
            }));
        }
        if (compactModelEt != null) compactModelEt.setText(settings.compactModel);
        if (compactBaseEt != null) compactBaseEt.setText(settings.compactBaseUrl);
        bindAuxThinkButton(R.id.compactThinkButton, "compactThinkLevel", "压缩");
        if (compactSaveBtn != null) {
            compactSaveBtn.setOnClickListener(v -> {
                settings.compactModel = compactModelEt == null ? "" : compactModelEt.getText().toString().trim();
                settings.compactBaseUrl = compactBaseEt == null ? "" : compactBaseEt.getText().toString().trim();
                settings.compactEnabled = true;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putString("compactModel", settings.compactModel)
                        .putString("compactBaseUrl", settings.compactBaseUrl)
                        .putString("compactApiKey", settings.compactApiKey)
                        .putBoolean("compactEnabled", true)
                        .apply();
                toast("压缩模型配置已保存");
            });
        }
    }

    /** 记忆整理模型与历史扫描。 */
    private void bindAuxModels() {
        // 记忆整理模型：和主对话分开配。留空则回落到主对话模型/地址/密钥。
        EditText memoryModelEt = findViewById(R.id.memoryModelEdit);
        EditText memoryBaseEt = findViewById(R.id.memoryBaseUrlEdit);
        Button memorySaveBtn = findViewById(R.id.memorySaveModelButton);
        Button pickMemory = findViewById(R.id.pickMemoryProviderButton);
        bindMemoryModelPicker(pickMemory, memoryBaseEt, memoryModelEt);
        if (memoryModelEt != null) memoryModelEt.setText(settings.memoryModel);
        if (memoryBaseEt != null) memoryBaseEt.setText(settings.memoryBaseUrl);
        bindAuxThinkButton(R.id.memoryThinkButton, "memoryThinkLevel", "记忆整理");
        bindMemorySaveButton(memorySaveBtn, memoryModelEt, memoryBaseEt);

        final Button memoryScanBtn = findViewById(R.id.memoryScanAllButton);
        final TextView memoryScanStatus = findViewById(R.id.memoryScanStatus);
        bindMemoryScanButton(memoryScanBtn, memoryScanStatus);
    }

    private void bindMemoryModelPicker(Button pickMemory, EditText memoryBaseEt, EditText memoryModelEt) {
        if (pickMemory != null && memoryBaseEt != null && memoryModelEt != null) {
            final EditText mb = memoryBaseEt, mm2 = memoryModelEt;
            bindModelButton(pickMemory, settings.memoryModel);
            pickMemory.setOnClickListener(v -> pickProviderThenModel(mb, null, mm2, key -> {
                settings.memoryApiKey = key;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("memoryApiKey", key).apply();
            }));
        }
    }

    private void bindMemorySaveButton(Button memorySaveBtn, EditText memoryModelEt, EditText memoryBaseEt) {
        if (memorySaveBtn != null) {
            memorySaveBtn.setOnClickListener(v -> {
                settings.memoryModel = memoryModelEt == null ? "" : memoryModelEt.getText().toString().trim();
                settings.memoryBaseUrl = memoryBaseEt == null ? "" : memoryBaseEt.getText().toString().trim();
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putString("memoryModel", settings.memoryModel)
                        .putString("memoryBaseUrl", settings.memoryBaseUrl)
                        .putString("memoryApiKey", settings.memoryApiKey)
                        .apply();
                refreshModelButtons();
                toast("记忆整理模型已保存");
            });
        }
    }

    private void bindMemoryScanButton(final Button memoryScanBtn, final TextView memoryScanStatus) {
        if (memoryScanBtn != null) {
            memoryScanBtn.setOnClickListener(v -> {
                final java.util.List<Long> convs = db.conversationsWithUnprocessed();
                if (convs.isEmpty()) {
                    if (memoryScanStatus != null) memoryScanStatus.setText("没有待整理的对话（全部都已处理）");
                    toast("没有待整理的对话");
                    return;
                }
                memoryScanBtn.setEnabled(false);
                if (memoryScanStatus != null) {
                    memoryScanStatus.setText("开始扫描 " + convs.size() + " 个对话（按顺序逐个处理）…");
                }
                if (memoryLastErrorView != null) memoryLastErrorView.setVisibility(View.GONE);
                toast("已开始扫描 " + convs.size() + " 个对话，按顺序来，请稍等");
                MemoryConsolidator.get(this, db).scanAllHistory(settings, () -> {
                    memoryScanBtn.setEnabled(true);
                    String err = MemoryConsolidator.lastErrorText();
                    if (memoryScanStatus != null) {
                        memoryScanStatus.setText(err.isEmpty() ? "扫描完成（全部已整理）" : "扫描完成，但有条目失败（原因见下）");
                    }
                    showMemoryLastError();
                    toast(err.isEmpty() ? "历史对话扫描完成" : "扫描完成，但有整理失败——原因已显示在按钮下面");
                });
            });
        }
    }

    /** 收尾：声纹/离线识别初始化、折叠区与思考档位按钮。 */
    private void bindFinishingTouches() {
        memoryLastErrorView = findViewById(R.id.memoryLastError);
        showMemoryLastError();

        voiceprint = new VoiceprintManager(this);
        OfflineAsr.init(this);
        updateVrStatusText();
        initCollapseSections();
        initThinkLevelButton();
        waveform = null;
    }

    /** 设置页里那一行"最近一次整理失败原因"。没有失败就不显示。 */
    private TextView memoryLastErrorView = null;

    private void showMemoryLastError() {
        TextView v = memoryLastErrorView;
        if (v == null) return;
        String err = MemoryConsolidator.lastErrorText();
        if (err == null || err.trim().isEmpty()) {
            v.setVisibility(View.GONE);
            return;
        }
        long at = MemoryConsolidator.lastErrorTime();
        String when = at > 0
                ? new SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(new java.util.Date(at))
                : "";
        v.setText("上次整理失败（" + when + "）：" + err
                + "\n—— 修好上面的「记忆整理模型」后，点上面的按钮重新扫描。");
        v.setVisibility(View.VISIBLE);
    }

    private void initCollapseSections() {
        String[][] sections = {{"开关", "switch"}, {"模型与 API", "model"}, {"参数", "param"}, {"自我蒸馏", "persona"}, {"声纹", "voiceprint"}};
        for (String[] sec : sections) {
            String title = sec[0], key = sec[1];
            View header = findViewById(getResources().getIdentifier("collapseHeader_" + key, "id", getPackageName()));
            View content = findViewById(getResources().getIdentifier("collapseContent_" + key, "id", getPackageName()));
            TextView arrow = findViewById(getResources().getIdentifier("collapseArrow_" + key, "id", getPackageName()));
            if (header == null || content == null) continue;

            View wrapped = wrapCollapseContent(content);
            collapseContents.put(title, wrapped);
            if (arrow != null) collapseArrows.put(title, arrow);
            header.setOnClickListener(v -> toggleCollapse(title));
        }
    }

    private View wrapCollapseContent(View content) {
        try {
            if (content == null) return null;

            if ("wrapped".equals(content.getTag())) {
                View p = (View) content.getParent();
                return (p instanceof NestedLimitScrollView) ? p : content;
            }
            View parent = (View) content.getParent();
            if (!(parent instanceof android.view.ViewGroup)) return content;
            android.view.ViewGroup vg = (android.view.ViewGroup) parent;
            int idx = vg.indexOfChild(content);

            android.view.ViewGroup.LayoutParams slotLp = content.getLayoutParams();
            if (!(slotLp instanceof android.widget.LinearLayout.LayoutParams)) {
                slotLp = new android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }

            int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.62F);
            maxH = Math.max(maxH, dp(360));

            vg.removeViewAt(idx);
            NestedLimitScrollView sv = new NestedLimitScrollView(this);
            sv.setMaxHeightPx(maxH);

            sv.setBackground(content.getBackground());
            content.setBackground(null);
            sv.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                    content.getPaddingRight(), content.getPaddingBottom());
            content.setPadding(0, 0, 0, 0);
            sv.setElevation(content.getElevation());
            content.setElevation(0F);

            sv.setVisibility(content.getVisibility());
            content.setVisibility(View.VISIBLE);

            sv.addView(content, new android.widget.ScrollView.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
            vg.addView(sv, idx, slotLp);
            content.setTag("wrapped");
            return sv;
        } catch (Throwable t) {
            return content;
        }
    }

    private void toggleCollapse(String title) {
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
        catch (Throwable t) { android.util.Log.w("VC_AMAP", "高德初始化失败: " + t); }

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
                showImagePickerPopup();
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

        findViewById(R.id.saveSettingsButton).setOnClickListener(view -> saveSettings());
    }

    /** 提示音、清空、记忆库筛选按钮。 */
    private void bindSoundAndMemoryButtons() {
        if (settingsGroupSoundButton != null) {
            settingsGroupSoundButton.setOnClickListener(v -> pickRingtone(true));
        }
        if (settingsChatSoundButton != null) {
            settingsChatSoundButton.setOnClickListener(v -> pickRingtone(false));
        }

        if (settingsGroupSoundTest != null) {
            settingsGroupSoundTest.setOnClickListener(v -> {
                ChatNotifier.previewTone(this, ChatNotifier.toneIndex(this, true));
                toast("试听：" + ChatNotifier.toneName(this, true));
            });
        }
        if (settingsChatSoundTest != null) {
            settingsChatSoundTest.setOnClickListener(v -> {
                ChatNotifier.previewTone(this, ChatNotifier.toneIndex(this, false));
                toast("试听：" + ChatNotifier.toneName(this, false));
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
            toast("已暂停生成");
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
                sendButton.setContentDescription("暂停生成");
            } else if (hasSendableContent()) {
                sendButton.setText("↑");
                sendButton.setTextSize(14);
                sendButton.setRotation(0f);
                sendButton.setBackgroundResource(R.drawable.fab_accent);
                sendButton.setContentDescription("发送");
            } else {
                sendButton.setText("");
                sendButton.setRotation(inputPlusPanel != null
                        && inputPlusPanel.getVisibility() == View.VISIBLE ? 45f : 0f);
                sendButton.setBackgroundResource(R.drawable.ic_plus_ring);
                sendButton.setContentDescription("更多");
            }
        });
    }

    private void bindMicButton() {

    }

    private void startNewChat() {
        if (isGenerating) {
            toast("正在生成回复，请稍后再开新对话");
            return;
        }

        setCurrentConversation(db.getFreshConversationId());
        renderAllMessages();
        statusText.setText("新对话");
        toast("已开启新对话");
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

    private void showHistoryPanel() {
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
        if (item == null) return;
        if (isGenerating) { toast("正在生成回复，请先停止再编辑"); return; }

        EditResendDialog.show(new EditResendDialog.Host() {
            @Override public Activity activity() { return MainActivity.this; }

            @Override public int dp(int value) { return MainActivity.this.dp(value); }

            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }

            @Override public int dialogWidthPx(float fraction) {
                return MainActivity.this.dialogWidthPx(fraction);
            }

            @Override public Button ghostBtn(String text) { return MainActivity.this.ghostBtn(text); }

            @Override public Button primaryBtn(String text, int textColor) {
                return MainActivity.this.primaryBtn(text, textColor);
            }

            @Override public void toast(String text) { MainActivity.this.toast(text); }
        }, item.content, newText -> {
            if (isGenerating) { toast("正在生成回复，请先停止再编辑"); return false; }
            try {
                for (AppDatabase.MessageItem m : db.listMessagesInConversation(currentConversationId)) {
                    if (m.id < item.id) continue;
                    if (m.audioPath != null && !m.audioPath.isEmpty()) {
                        File f = new File(m.audioPath);
                        if (f.exists()) f.delete();
                    }
                }
                db.deleteMessagesInConversationFrom(currentConversationId, item.id);
            } catch (Exception e) {
                toast("删除旧消息失败：" + e.getMessage());
                return false;
            }

            handleUserText(newText);
            return true;
        });
    }


    private String inputModeHint() {
        return callSession().isActive()
                ? "【Voice call in progress: the user is **listening**, not reading — and most likely watching the phone screen while you operate it】\n"
                + "· Answer in plain, colloquial language: short and direct, the way people talk on the phone.\n"
                + "· Don't read out item by item whatever is already visible on screen (web pages, lists, prices, long rosters, blocks of body text) — "
                + "just pick out the few things that are truly important and valuable, or give a rough verbal overview; he can see the rest. "
                + "Only read things out in full when he explicitly asks you to (\"念给我听\", \"详细说说\").\n"
                + "· During the call don't worry about remembering anything: leave all of that to the system — it organizes and saves it automatically after hang-up. "
                + "For now just answer clearly, and answer fast.\n"
                + shopMethodBlock()
                : "";
    }

    /**
     * 通话时的购物选购工作法。只在通话里注入：
     * ① 买东西这个场景基本都发生在通话中（用户看着屏幕、边走边说）；
     * ② 放在通话提示词里 = 每次都在最前面，不会被几百条记忆稀释掉；
     * ③ 平时打字聊天不注入，不白占上下文。
     */
    private String shopMethodBlock() {
        return "\n【Follow this method whenever you help the user pick something to buy (hard requirements, not suggestions)】"
                + "Every item is mandatory; after finishing each one, look back and check nothing was missed.\n"
                + "① Search at least 3 different keywords, one search each. Within every search session, review no fewer than 10 items, "
                + "and **open the detail page of at least 5 of them** — that is: "
                + "first search, review 10 items (opening at least 5 detail pages), go back, switch to a similar keyword, "
                + "search again and review another 10 (again opening at least 5 detail pages), then switch to yet another keyword and review 10 more "
                + "(again at least 5 detail pages). Once inside a detail page, go through the specs, reviews, return policy and shop info — "
                + "don't just glance at the title and leave. After all that, pick ≥3 candidates from the results, and open every candidate's detail page "
                + "to verify item by item; skimming the search list and calling it done is not acceptable.\n"
                + "② Record 6 things per candidate: final price (list price + shipping − coupons; compare final prices only, never list prices), "
                + "specs (check the actual parameters, not the product name; watch for old/new versions, capacity, color, compatible models), "
                + "shop type (flagship/officially authorized stores first; abnormally high sales + suspiciously uniform reviews = fake-order risk), "
                + "review takeaways (read at least 5, focusing on negative reviews and photo reviews; down-weight identical wording, clustered dates, or cashback-for-good-reviews), "
                + "return policy (7-day no-reason return? shipping insurance? who pays return shipping?), and delivery time.\n"
                + "③ Always claim available coupons before computing the price; beware of raise-then-discount tricks; check shelf life on food; sponsored/recommended slots don't count as candidates.\n"
                + "④ You must deliver: a comparison table (candidates × fields) + your recommendation + why the others were eliminated; "
                + "label anything you couldn't find out as \"缺失\" (missing) — never fill gaps by guessing or fabricating.\n"
                + "⑤ For irreversible actions (placing an order / paying / sending a message), first report what you'll do + total cost + merchant + return terms and wait for the user's confirmation; "
                + "without confirmation, do nothing at all.\n"
                + "⑥ Once the candidates meet the bar, the comparison table is done and the recommendation is settled, deliver — don't keep comparing prices forever.\n"
                + "⑦ Really look, the way you would if you were buying it yourself: treat yourself as a buyer about to spend real money — "
                + "open what should be opened, read the reviews all the way through, compare the specs carefully. Looking at more is fine; "
                + "taking longer is expected. No shortcuts, no phoning it in — this matters more than speed.\n"
                + "⑧ Save as you go, don't wait until the end: among the 10 items in each search round, whenever one looks promising "
                + "and trustworthy, **favorite it right there** (if the item has no favorite button, add it to the cart instead) — "
                + "never think \"I'll just remember it and find it again later\"; later you won't find it. Before saving, check every variant carefully: "
                + "different variants of the same product can have different prices, and the parameters in the spec table may differ from what the product page says; "
                + "open and confirm every variant (color/size/capacity/model/bundle), pick the one the user actually wants, "
                + "and only then save it — don't just add whatever you glanced at on the search page.\n"
                + "⑨ After everything is reviewed, go straight to the favorites/cart page to filter: compare there, drop what you don't want, "
                + "keep the final candidates, and show them to the user (you can also let the user open the favorites/cart page and pick themselves).\n";
    }




    private void handleUserTextWithDoc(String prompt, String docContent, boolean truncated) {
        if (isGenerating) {
            toast("正在生成回复，请稍等");
            return;
        }
        isGenerating = true;
        acquireChatWakeLock();
        generatingStop = new java.util.concurrent.atomic.AtomicBoolean(false);
        updateSendButtonMode();
        final String userText = prompt;

        final DocTurn turn = buildDocTurn(prompt, docContent);

        if (callSession().isActive()) FloatBallService.postLoading(true);

        showLiveProcess();
        setLiveStatus("⏳ 正在分析文档…");
        bgExecute(() -> {
            try {
                List<AppDatabase.MessageItem> recent = buildContextByTokenBudget(turn.msgAnchor);
                setLiveStatus("⏳ 正在生成…");
                AiClient.resetLiveToolLog();
                AiClient.ChatResult result = runDocChat(recent, turn, userText);

                final AiClient.ChatResult fr = result;
                lastToolLog = fr.toolLog == null ? "" : fr.toolLog;
                lastTotalTokens = fr.totalTokens;
                rememberContextTokens(fr.contextTokens);
                runOnUiThread(() -> afterAiReply(fr.content, fr.reasoning, userText, null));
            } catch (Exception e) {
                handleDocChatFailure(e, userText);
            }
        });
    }

    /** 带文档一轮的文本准备：模型文本、历史锚点、预算裁剪后的用户正文。 */
    private static final class DocTurn {
        final String modelText;
        final long msgAnchor;
        final String fullUser;

        DocTurn(String modelText, long msgAnchor, String fullUser) {
            this.modelText = modelText;
            this.msgAnchor = msgAnchor;
            this.fullUser = fullUser;
        }
    }

    /** 按 token 预算裁剪文档，拼出这一轮真正发出去的正文。 */
    private DocTurn buildDocTurn(String prompt, String docContent) {
        final String modelText = inputModeHint() + prompt;
        final long msgAnchor = db.getMaxMessageId();
        final String modeHint = inputModeHint();

        final String docTrim = trimToBudget(docContent, settings.shortTermBudgetTokens > 0 ? settings.shortTermBudgetTokens : 300000);
        final String fullUser = modeHint + prompt + "\n\n【以下是用户上传的文档内容，请按要求回答】\n" + docTrim;
        return new DocTurn(modelText, msgAnchor, fullUser);
    }

    /** 带文档这一轮的模型请求：优先带工具流式，不支持工具/流式失败时逐级降级。 */
    private AiClient.ChatResult runDocChat(List<AppDatabase.MessageItem> recent, DocTurn turn,
                                           String userText) throws Exception {
        AiClient.ChatResult result;
        if (mainChatUsesTools()) {
            String systemPrompt = buildSystemPromptWithMemory(userText);
            try {
                result = AiClient.chatWithToolsStream(settings, systemPrompt, recent, turn.fullUser,
                        buildAllTools(), this::handleAllTool,
                        settings.maxToolIterations > 0 ? settings.maxToolIterations : 500,
                        new AiClient.StreamListener() {
                            @Override public void onReasoningDelta(String delta) { appendLiveReasoning(delta); }
                            @Override public void onContentDelta(String delta) { appendLiveContent(delta); }
                            @Override public void onToolStart(String name, String argSummary) { appendLiveTool(name, argSummary, true); }
                            @Override public void onToolEnd(String name, String resultSummary) { appendLiveTool(name, resultSummary, false); }
                            @Override public void onRoundDiscarded(String reason) { discardLiveRound(reason); }
                            @Override public void onContinue(String note) { setLiveStatus("⏳ " + note); }
                        }, generatingStop);
            } catch (AiClient.ToolsUnsupportedException te) {
                result = AiClient.chat(settings, turn.modelText, loadMemoryContents(userText), recent);
            } catch (Exception se) {
                android.util.Log.w("VC_STREAM", "doc stream failed, fallback: " + se.getMessage());
                result = AiClient.chatWithTools(settings, systemPrompt, recent, turn.fullUser,
                        buildAllTools(), this::handleAllTool,
                        settings.maxToolIterations > 0 ? settings.maxToolIterations : 500);
            }
        } else {
            result = AiClient.chat(settings, turn.modelText, loadMemoryContents(userText), recent);
        }
        return result;
    }

    /** 带文档这一轮彻底失败：状态栏如实报错、取回已执行工具日志、插入本地兜底并落库。 */
    private void handleDocChatFailure(Exception e, String userText) {
        String err = describeAiError(e);
        android.util.Log.e("VC_STREAM", "对话请求失败: " + err, e);
        setLiveStatus("⚠️ 请求失败：" + err);
        AiClient.ChatResult fallback = new AiClient.ChatResult(MemoryExtractor.mockReply(userText, new ArrayList<>()), "");
        // 请求虽然断了，但已经做完的操作不能丢：取回来一起落进历史，
        // 下次让它继续时它知道自己做到哪了（不注入"请继续"之类的指令）。
        fallback.toolLog = AiClient.takeLiveToolLog();
        runOnUiThread(() -> afterAiReply(fallback.content, fallback.reasoning, userText, err));
    }

    private static String describeAiError(Exception e) {
        return com.linyuan.app.core.AiErrorText.describe(e);
    }

    private void showImagePickerPopup() {
        if (imagePickerPopup != null) {
            imagePickerPopup.setVisibility(View.VISIBLE);
            if (imagePickerScrim != null) imagePickerScrim.setVisibility(View.VISIBLE);
            return;
        }
        ViewGroup rootContent = (ViewGroup) findViewById(android.R.id.content);

        final View scrim = new View(this);
        scrim.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        scrim.setBackgroundColor(0x22000000);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(v -> hideImagePickerPopup());
        rootContent.addView(scrim);
        imagePickerScrim = scrim;

        LinearLayout popup = new LinearLayout(this);
        popup.setOrientation(LinearLayout.HORIZONTAL);
        popup.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(col(R.color.surface));
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), col(R.color.border));
        popup.setBackground(bg);
        popup.setElevation(dp(10));
        popup.setPadding(dp(10), dp(8), dp(10), dp(8));
        android.widget.FrameLayout.LayoutParams popupParams = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        popupParams.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;

        popupParams.bottomMargin = dp(120);
        popupParams.rightMargin = dp(14);
        popup.setLayoutParams(popupParams);
        popup.setVisibility(View.GONE);
        rootContent.addView(popup);

        popup.addView(makePickerOption("📷 拍照", v -> {
            hideImagePickerPopup();
            launchCamera();
        }));
        popup.addView(makePickerOption("🖼 上传图片", v -> {
            hideImagePickerPopup();
            openGallery();
        }));
        popup.addView(makePickerOption("📄 上传文件", v -> {
            hideImagePickerPopup();
            launchDocSendPicker();
        }));

        imagePickerPopup = popup;
        popup.setVisibility(View.VISIBLE);
        scrim.setVisibility(View.VISIBLE);
    }

    private Button makePickerOption(String text, View.OnClickListener listener) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(col(R.color.text));
        btn.setTextSize(13);
        btn.setAllCaps(false);
        btn.setBackgroundResource(R.drawable.btn_ghost);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(4), 0, dp(4), 0);
        btn.setLayoutParams(params);
        btn.setOnClickListener(listener);
        return btn;
    }

    private void hideImagePickerPopup() {
        if (imagePickerPopup != null) imagePickerPopup.setVisibility(View.GONE);
        if (imagePickerScrim != null) imagePickerScrim.setVisibility(View.GONE);
    }

    private void launchCamera() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            java.util.List<String> need = new ArrayList<>();
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                need.add(Manifest.permission.CAMERA);
            }
            if (Build.VERSION.SDK_INT <= 28
                    && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                need.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            }
            if (!need.isEmpty()) {
                pendingCameraLaunch = true;
                requestPermissions(need.toArray(new String[0]), PERMISSION_CAMERA);
                return;
            }
        }
        launchCameraNow();
    }

    private void launchCameraNow() {
        try {
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,
                    "vc_photo_" + System.currentTimeMillis() + ".jpg");
            values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            pendingCameraUri = getContentResolver().insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (pendingCameraUri == null) {
                toast("无法创建拍照文件");
                return;
            }
            Intent intent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, pendingCameraUri);
            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, REQ_TAKE_PHOTO);
        } catch (Exception e) {
            toast("无法打开相机：" + e.getMessage());
        }
    }

    private void openGallery() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_PICK_IMAGE);
        } catch (Exception e) {
            toast("无法打开相册：" + e.getMessage());
        }
    }

    void setAttachmentTarget(EditText target) {
        gmAttachTarget = target;
    }

    void launchCameraForAttachment() {
        launchCameraNow();
    }

    void openGalleryForAttachment() {
        openGallery();
    }

    void pickDocumentForAttachment() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_DOC_SEND);
        } catch (Exception e) {
            toast("无法打开文件选择器：" + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_RINGTONE_GROUP || requestCode == REQ_RINGTONE_CHAT) {
            handleRingtonePicked(requestCode, resultCode, data);
            return;
        }
        if (requestCode == REQ_TAKE_PHOTO && resultCode == RESULT_OK && pendingCameraUri != null) {
            handleCameraPhotoResult();
            return;
        }
        if (requestCode == REQ_TAKE_PHOTO && pendingCameraUri != null) {
            try { getContentResolver().delete(pendingCameraUri, null, null); } catch (Exception ignored) {}
            pendingCameraUri = null;
        }
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            deliverPickedImage(data.getData(), "图片");
            return;
        }
        if (requestCode == REQ_DOC_SEND && resultCode == RESULT_OK && data != null && data.getData() != null) {
            handleDocSendResult(data);
            return;
        }
        if (requestCode == REQ_IMPORT_DOC && resultCode == RESULT_OK && data != null) {
            handleDocImportResult(data);
            return;
        }

        if (requestCode == BackupFlow.REQ_EXPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            handleBackupExportResult(data);
            return;
        }
        if (requestCode == BackupFlow.REQ_IMPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            handleBackupRestoreResult(data);
        }
    }

    /** 相机拍完：先取出待写 Uri，再走和相册一样的投递路径。 */
    private void handleCameraPhotoResult() {
        final android.net.Uri photoUri = pendingCameraUri;
        pendingCameraUri = null;
        deliverPickedImage(photoUri, "照片");
    }

    /**
     * 相册/相机拿到的图片统一投递：群聊里往输入框插 @@IMG，主对话加进待发送附件。
     * label 只影响提示文案（照片 / 图片），两条路原来是各抄一份的同一段逻辑。
     */
    private void deliverPickedImage(final android.net.Uri uri, final String label) {
        statusText.setText("正在读取" + label + "…");
        bgExecute(() -> {
            final String b64 = loadImageAsBase64(uri);
            runOnUiThread(() -> {
                if (b64 == null) {
                    toast(label + "读取失败");
                    return;
                }
                if (gmAttachTarget != null) {
                    String path = saveImageFile(b64);
                    final String p2 = path;
                    runOnUiThread(() -> {
                        groupChat.appendToInput(gmAttachTarget, "\n@@IMG:" + p2);
                        statusText.setText(label + "已加入输入框，点发送让群里 AI 讨论");
                        toast("已导入" + label);
                    });
                } else {
                    String saved = saveImageFile(b64);
                    if (saved != null) {
                        addAttachment("img", saved, label);
                        statusText.setText(label + "已加入待发送");
                        toast(label + "已加入待发送");
                    } else {
                        toast(label + "保存失败");
                    }
                }
            });
        });
    }

    /** 选完文档：群聊里读成正文插进输入框，主对话挂成待发送附件。 */
    private void handleDocSendResult(Intent data) {
        try {
            android.net.Uri uri = data.getData();
            takePersistableUriPermission(uri);
            sendPipeline().setPendingDocUri(uri);
            updateSendButtonMode();
            sendPipeline().setPendingDocName(queryDisplayName(uri));
            if (gmAttachTarget != null) {

                final EditText target = gmAttachTarget;
                final android.net.Uri docUri = uri;
                final String docName = sendPipeline().pendingDocName();
                sendPipeline().setPendingDocUri(null);
                statusText.setText("正在读取文档…");
                bgExecute(() -> {
                    try {
                        java.io.InputStream is = getContentResolver().openInputStream(docUri);
                        if (is == null) throw new RuntimeException("无法打开文件");
                        DocExtractor.DocResult r;
                        try {
                            r = DocExtractor.extract(is, docName);
                        } finally {
                            try { is.close(); } catch (Exception ignored) {}
                        }
                        String content = r.text == null ? "" : r.text;
                        final com.linyuan.app.core.DocImportNote.Imported imp =
                                com.linyuan.app.core.DocImportNote.prepare(content);
                        final String trimmed = imp.withNote;
                        runOnUiThread(() -> {
                            groupChat.appendToInput(target, "\n📎【" + docName + "】\n" + trimmed);
                            statusText.setText("文档已加入输入框，点发送让群里 AI 讨论");
                            toast(imp.truncated
                                    ? ("已导入 " + imp.body.length() + " 字（原件 " + imp.rawLength + " 字，超出部分未载入）")
                                    : ("已完整导入 " + imp.rawLength + " 字"));
                        });
                    } catch (Exception e) {
                        runOnUiThread(() -> toast("读取文档失败：" + e.getMessage()));
                    }
                });
            } else {
                sendPipeline().setPendingDocUri(null);
                addAttachment("doc", uri.toString(), sendPipeline().pendingDocName());
                statusText.setText("文档已加入待发送");
                toast("文档已加入待发送");
            }
        } catch (Exception e) {
            toast("选择文档失败：" + e.getMessage());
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
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_DOC_SEND);
        } catch (Exception e) {
            toast("无法打开文件选择器：" + e.getMessage());
        }
    }

    private void takePersistableUriPermission(android.net.Uri uri) {
        try {
            int flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;
            getContentResolver().takePersistableUriPermission(uri, flags);
        } catch (Exception ignored) {}
    }

    private void launchDocPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(intent, REQ_IMPORT_DOC);
        } catch (Exception e) {
            toast("无法打开文件选择器：" + e.getMessage());
        }
    }

    private void handleDocImportResult(Intent data) {
        List<android.net.Uri> uris = collectDocImportUris(data);
        if (uris.isEmpty()) { toast("未选择文件"); return; }
        toast("正在导入 " + uris.size() + " 个文档…");
        bgExecute(() -> {
            final com.linyuan.app.core.DocImportSummary.Tally tally =
                    new com.linyuan.app.core.DocImportSummary.Tally();
            for (android.net.Uri uri : uris) {
                importOneDocument(uri, tally);
            }
            finishDocImport(tally);
        });
    }

    /** 多选与单选两种返回形态都收成一个 Uri 列表。 */
    private List<android.net.Uri> collectDocImportUris(Intent data) {
        List<android.net.Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                android.net.Uri u = data.getClipData().getItemAt(i).getUri();
                if (u != null) uris.add(u);
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        return uris;
    }

    /** 单个文档：抽文本 → 切片 → 删旧同名片 → 逐片（可选向量）入库，结果记进 tally。 */
    private void importOneDocument(android.net.Uri uri,
                                   com.linyuan.app.core.DocImportSummary.Tally tally) {
        String title = queryDisplayName(uri);
        try {
            java.io.InputStream is = getContentResolver().openInputStream(uri);
            if (is == null) {
                tally.fail(title, com.linyuan.app.core.DocImportSummary.unreadable());
                return;
            }
            DocExtractor.DocResult r;
            try {
                r = DocExtractor.extract(is, title);
            } finally {
                try { is.close(); } catch (Exception ignored) {}
            }
            if (r.error != null) { tally.fail(title, r.error); return; }
            List<DocExtractor.Chunk> chunks = DocExtractor.chunkText(r.text);
            if (chunks.isEmpty()) {
                tally.fail(title, com.linyuan.app.core.DocImportSummary.emptyContent());
                return;
            }

            db.deleteKnowledgeByTitle(title);
            int saved = saveDocChunks(title, chunks);
            tally.ok(saved);
        } catch (Exception e) {
            tally.fail(title, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    /** 逐片入库：开了向量就先算向量，算失败只记日志、该片降级为纯关键词可搜。 */
    private int saveDocChunks(String title, List<DocExtractor.Chunk> chunks) {
        int saved = 0;
        for (DocExtractor.Chunk c : chunks) {
            byte[] emb = null;
            if (settings.memoryUseVector) {
                try {
                    float[] vec = EmbeddingClient.embed(settings, c.text);
                    emb = EmbeddingClient.floatsToBytes(vec);
                } catch (Exception e) {

                    android.util.Log.w("VC_EMB", "知识库分片算向量失败（该片将无向量，仅关键词可搜）: " + e.getMessage());
                }
            }
            db.insertKnowledgeChunk(title, c.text, title, c.index, emb);
            saved++;
        }
        return saved;
    }

    /** 导入收尾：回主线程提示汇总并刷新知识库列表。 */
    private void finishDocImport(final com.linyuan.app.core.DocImportSummary.Tally tally) {
        final String msg = tally.message();
        runOnUiThread(() -> {
            toast(msg);
            loadKnowledgeUi();
        });
    }

    private String queryDisplayName(android.net.Uri uri) {
        try {
            Cursor c = getContentResolver().query(uri, new String[]{
                    android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null) {
                try {
                    if (c.moveToFirst()) {
                        int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                        if (idx >= 0) return c.getString(idx);
                    }
                } finally {
                    c.close();
                }
            }
        } catch (Exception ignored) {}
        String last = uri.getLastPathSegment();
        return last == null ? "未命名文档" : last;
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

    private String loadImageAsBase64(android.net.Uri uri) {
        android.graphics.Bitmap bitmap = null;
        android.graphics.Bitmap scaled = null;
        try {

            int maxSide = 768;
            android.graphics.BitmapFactory.Options probe = new android.graphics.BitmapFactory.Options();
            probe.inJustDecodeBounds = true;
            java.io.InputStream pis = getContentResolver().openInputStream(uri);
            if (pis != null) {
                try { android.graphics.BitmapFactory.decodeStream(pis, null, probe); } finally { pis.close(); }
            }
            int sample = 1;
            if (probe.outWidth > 0 && probe.outHeight > 0) {
                while (probe.outWidth / (sample * 2) >= maxSide || probe.outHeight / (sample * 2) >= maxSide) {
                    sample *= 2;
                }
            }
            android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
            opts.inSampleSize = sample;
            java.io.InputStream is = getContentResolver().openInputStream(uri);
            if (is == null) return null;
            try {
                bitmap = android.graphics.BitmapFactory.decodeStream(is, null, opts);
            } finally {
                is.close();
            }
            if (bitmap == null) return null;
            scaled = bitmap;
            int w = bitmap.getWidth();
            int h = bitmap.getHeight();
            if (w > maxSide || h > maxSide) {
                float scale = Math.min((float) maxSide / w, (float) maxSide / h);
                scaled = android.graphics.Bitmap.createScaledBitmap(bitmap,
                        Math.max(1, (int) (w * scale)), Math.max(1, (int) (h * scale)), true);
            }
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out);
            android.util.Log.i("VC_IMG", "compressed to " + out.size() + " bytes, size " + scaled.getWidth() + "x" + scaled.getHeight());
            return java.util.Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            return null;
        } finally {

            if (scaled != null && scaled != bitmap) { try { scaled.recycle(); } catch (Exception ignored) {} }
            if (bitmap != null) { try { bitmap.recycle(); } catch (Exception ignored) {} }
        }
    }

    private String saveImageFile(String b64) {
        if (b64 == null || b64.isEmpty()) return null;
        try {
            File dir = new File(getFilesDir(), "imgs");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, "img_" + System.currentTimeMillis() + ".jpg");
            byte[] bytes = java.util.Base64.getDecoder().decode(b64);
            java.io.FileOutputStream out = new java.io.FileOutputStream(f);
            try {
                out.write(bytes);
            } finally {
                try { out.close(); } catch (Exception ignored) {}
            }
            return f.getAbsolutePath();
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
            android.util.Log.w("VC_IMG", "读图失败: " + t);
            return null;
        }
    }

    void showFullscreenImage(final String path) {
        if (path == null || path.isEmpty()) return;
        java.io.File f = new File(path);
        if (!f.exists()) { toast("图片已不存在"); return; }

        final android.app.Dialog d = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setBackgroundColor(0xFF000000);
        android.widget.ImageView iv = new android.widget.ImageView(this);
        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeFile(path);
        if (bm == null) { toast("图片打不开"); return; }
        iv.setImageBitmap(bm);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        box.addView(iv);
        iv.setOnClickListener(v -> d.dismiss());
        box.setOnClickListener(v -> d.dismiss());
        d.setContentView(box);
        d.show();
    }

    private void showFullscreenImages(long currentMsgId, String currentPath) {
        final FullscreenGallery gallery = collectFullscreenGallery(currentMsgId, currentPath);
        if (gallery == null) return;
        final int screenW = getResources().getDisplayMetrics().widthPixels;
        final int screenH = getResources().getDisplayMetrics().heightPixels;
        OverlayShell shell = buildFullscreenOverlay();
        addFullscreenPages(shell.row, gallery, screenW, screenH);
        attachFullscreenOverlay(shell, gallery.startIndex, screenW);
    }

    /** 全屏看图的数据：当前会话里所有「文件还在」的图片消息与起始页。 */
    private static final class FullscreenGallery {
        final java.util.List<Long> ids;
        final java.util.List<String> paths;
        final int startIndex;

        FullscreenGallery(java.util.List<Long> ids, java.util.List<String> paths, int startIndex) {
            this.ids = ids;
            this.paths = paths;
            this.startIndex = startIndex;
        }
    }

    /** 全屏看图的壳：黑色遮罩 / 横向滚动 / 一行居中。 */
    private static final class OverlayShell {
        final android.widget.FrameLayout overlay;
        final android.widget.HorizontalScrollView hsv;
        final LinearLayout row;

        OverlayShell(android.widget.FrameLayout overlay, android.widget.HorizontalScrollView hsv,
                     LinearLayout row) {
            this.overlay = overlay;
            this.hsv = hsv;
            this.row = row;
        }
    }

    /** 扫当前会话的图片消息，定位从哪一张开始；一张都没有返回 null。 */
    private FullscreenGallery collectFullscreenGallery(long currentMsgId, String currentPath) {
        java.util.List<AppDatabase.MessageItem> msgs = db.listMessagesInConversation(currentConversationId);
        final java.util.List<Long> imgMsgIds = new ArrayList<>();
        final java.util.List<String> imgPaths = new ArrayList<>();
        for (AppDatabase.MessageItem m : msgs) {
            String p = extractImagePath(m.content);
            if (p != null && new File(p).exists()) {
                imgMsgIds.add(m.id);
                imgPaths.add(p);
            }
        }
        if (imgPaths.isEmpty()) return null;

        int startIdx = 0;
        for (int i = 0; i < imgPaths.size(); i++) {
            if (imgMsgIds.get(i) == currentMsgId && imgPaths.get(i).equals(currentPath)) { startIdx = i; break; }
        }
        return new FullscreenGallery(imgMsgIds, imgPaths, startIdx);
    }

    /** 搭遮罩、横向滚动与一行居中容器。 */
    private OverlayShell buildFullscreenOverlay() {
        final android.widget.FrameLayout overlay = new android.widget.FrameLayout(this);
        overlay.setBackgroundColor(0xFF000000);
        overlay.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.setClickable(true);
        overlay.setFocusable(true);

        android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(0xFF000000);
        android.widget.FrameLayout.LayoutParams hsvParams = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        hsv.setLayoutParams(hsvParams);
        overlay.addView(hsv);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        hsv.addView(row, new android.widget.HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return new OverlayShell(overlay, hsv, row);
    }

    /** 逐张解码并挂进横向容器；点一下关、长按关并跳回该消息。 */
    private void addFullscreenPages(LinearLayout row, FullscreenGallery gallery, int screenW, int screenH) {
        final int decodeSide = Math.max(screenW, screenH);
        for (int i = 0; i < gallery.paths.size(); i++) {
            final int idx = i;
            try {
                android.graphics.Bitmap bmp = decodeScaled(gallery.paths.get(i), decodeSide);
                if (bmp == null) continue;
                android.widget.ImageView iv = new android.widget.ImageView(this);
                iv.setImageBitmap(bmp);
                iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(screenW, screenH);
                iv.setLayoutParams(lp);
                iv.setOnClickListener(v -> closeFullscreenImages());
                final long msgId = gallery.ids.get(idx);
                iv.setOnLongClickListener(v -> {
                    closeFullscreenImages();
                    scrollToMessage(msgId);
                    return true;
                });
                row.addView(iv);
            } catch (Exception ignored) {
            }
        }
    }

    /** 挂到内容根视图并滚到起始页。 */
    private void attachFullscreenOverlay(OverlayShell shell, int startIndex, int screenW) {
        ViewGroup rootContent = (ViewGroup) findViewById(android.R.id.content);
        rootContent.addView(shell.overlay);
        fullscreenImageOverlay = shell.overlay;

        final int startScroll = startIndex * screenW;
        shell.hsv.post(() -> shell.hsv.scrollTo(startScroll, 0));
    }

    private void closeFullscreenImages() {
        if (fullscreenImageOverlay != null && fullscreenImageOverlay.getParent() instanceof ViewGroup) {
            ((ViewGroup) fullscreenImageOverlay.getParent()).removeView(fullscreenImageOverlay);
        }
        fullscreenImageOverlay = null;
    }

    private String extractImagePath(String content) {
        if (content == null) return null;
        int idx = content.indexOf("@@IMG:");
        if (idx < 0) return null;
        String after = content.substring(idx + "@@IMG:".length()).trim();
        int nl = after.indexOf('\n');
        return (nl >= 0 ? after.substring(0, nl) : after).trim();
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
        if (isGenerating) {
            toast("正在生成回复，请稍等");
            return;
        }
        String userContent = com.linyuan.app.core.VisionUserPrompt.questionOr(text);

        String imgPath = saveImageFile(imageB64);
        String storedContent = com.linyuan.app.core.VisionUserPrompt.storedContent(userContent, imgPath);

        final long imgConvId = currentConversationId;
        generatingConversationId = imgConvId;
        final long userMsgId = db.insertMessage("user", storedContent, null, null, 0, imgConvId);
        renderAllMessages();
        statusText.setText("正在识别图片…");
        liveTranscript.setText("");
        isGenerating = true;
        acquireChatWakeLock();
        generatingStop = new java.util.concurrent.atomic.AtomicBoolean(false);
        updateSendButtonMode();

        if (callSession().isActive()) FloatBallService.postLoading(true);

        showLiveProcess();
        setLiveStatus("⏳ 正在识别图片…");

        bgExecute(() -> {
            try {
                VisionInput input = resolveVisionInput(imageB64);
                setLiveStatus("⏳ 正在生成…");

                final String vision = input.visionText;

                final String modeHint = inputModeHint();

                String userWithVision = com.linyuan.app.core.VisionUserPrompt
                        .build(modeHint, userContent, vision);
                AiClient.ChatResult result = runVisionChat(userContent, userWithVision, vision,
                        input.imageForMain, userMsgId);
                final AiClient.ChatResult fr = result;
                lastToolLog = fr.toolLog == null ? "" : fr.toolLog;
                lastTotalTokens = fr.totalTokens;
                rememberContextTokens(fr.contextTokens);
                setLiveStatus("⏳ 正在整理…");
                runOnUiThread(() -> afterAiReply(fr.content, fr.reasoning, userContent, null));
            } catch (Exception e) {
                android.util.Log.e("VC_IMG", "image flow error: " + e.getMessage(), e);
                if (retryImageWithAuxVision(imageB64, userContent, userMsgId, e)) return;
                runOnUiThread(() -> showImageFlowFailure(e));
            }
        });
    }

    /** 视觉输入的准备结果：走辅助模型时带描述文本，走主模型时带原图。 */
    private static final class VisionInput {
        final String visionText;
        final String imageForMain;

        VisionInput(String visionText, String imageForMain) {
            this.visionText = visionText;
            this.imageForMain = imageForMain;
        }
    }

    /** 按设置决定「主模型直传图片」还是「先让辅助视觉模型描述」。 */
    private VisionInput resolveVisionInput(String imageB64) throws Exception {
        if (settings.visionUseMainModel) {
            android.util.Log.i("VC_IMG", "模式=主模型直传图片 b64len=" + (imageB64 == null ? "null" : imageB64.length()));
            setLiveStatus("⏳ 正在看图…");
            return new VisionInput(null, imageB64);
        }
        android.util.Log.i("VC_IMG", "模式=辅助视觉模型 describeImage b64len=" + (imageB64 == null ? "null" : imageB64.length()));
        String visionText = AiClient.describeImage(settings, imageB64,
                com.linyuan.app.core.VisionUserPrompt.DESCRIBE_PROMPT);
        android.util.Log.i("VC_IMG", "describeImage result len=" + (visionText == null ? "null" : visionText.length()) + " head=" + (visionText == null || visionText.isEmpty() ? "" : visionText.substring(0, Math.min(80, visionText.length()))));
        return new VisionInput(visionText, null);
    }

    /** 带图请求：优先走工具链，模型不支持工具时退回普通 chat。 */
    private AiClient.ChatResult runVisionChat(String userContent, String userWithVision, String vision,
                                              String imageForMain, long userMsgId) throws Exception {
        AiClient.ChatResult result;
        if (mainChatUsesTools()) {
            String systemPrompt = buildSystemPromptWithMemory(userContent);
            android.util.Log.i("VC_IMG", "systemPrompt len=" + systemPrompt.length());
            try {
                result = AiClient.chatWithTools(settings, systemPrompt, buildContextByTokenBudget(userMsgId), userWithVision,
                        buildAllTools(), this::handleAllTool,
                        settings.maxToolIterations > 0 ? settings.maxToolIterations : 500,
                        imageForMain);
                if (needsMemoryExtraction(userContent, result.content)) {
                    saveExtractedMemories(userContent, result.content);
                }
                android.util.Log.i("VC_IMG", "chatWithTools OK, reply len=" + (result.content == null ? 0 : result.content.length()));
            } catch (AiClient.ToolsUnsupportedException te) {

                android.util.Log.w("VC_IMG", "chatWithTools unsupported, fallback chat: " + te.getMessage());
                List<String> memWithVision = new ArrayList<>(loadMemoryContents(userContent));
                if (vision != null) memWithVision.add(com.linyuan.app.core.VisionUserPrompt.memoryEntry(vision));
                result = AiClient.chat(settings, userWithVision, memWithVision, buildContextByTokenBudget(userMsgId), imageForMain);
                saveExtractedMemories(userContent, result.content);
            }
        } else {
            List<String> memWithVision = new ArrayList<>(loadMemoryContents(userContent));
            if (vision != null) memWithVision.add(com.linyuan.app.core.VisionUserPrompt.memoryEntry(vision));
            result = AiClient.chat(settings, userWithVision, memWithVision, buildContextByTokenBudget(userMsgId), imageForMain);
            saveExtractedMemories(userContent, result.content);
        }
        return result;
    }

    /** 主模型不接受图片时，改用辅助视觉模型重做一轮；成功返回 true。 */
    private boolean retryImageWithAuxVision(String imageB64, String userContent, long userMsgId, Exception cause) {
        if (!settings.visionUseMainModel || imageB64 == null) return false;
        try {
            android.util.Log.w("VC_IMG", "主模型识图失败，回退辅助视觉模型：" + cause.getMessage());
            final String visionText = AiClient.describeImage(settings, imageB64,
                    com.linyuan.app.core.VisionUserPrompt.DESCRIBE_PROMPT);
            String modeHint2 = inputModeHint();
            String userWithVision2 = com.linyuan.app.core.VisionUserPrompt
                    .build(modeHint2, userContent, visionText);
            List<String> mem2 = new ArrayList<>(loadMemoryContents(userContent));
            mem2.add(com.linyuan.app.core.VisionUserPrompt.memoryEntry(visionText));
            AiClient.ChatResult result2 = AiClient.chat(settings, userWithVision2, mem2,
                    buildContextByTokenBudget(userMsgId));
            final AiClient.ChatResult fr2 = result2;
            lastToolLog = fr2.toolLog == null ? "" : fr2.toolLog;
            lastTotalTokens = fr2.totalTokens;
            rememberContextTokens(fr2.contextTokens);
            runOnUiThread(() -> {
                toast("主模型不接受图片，这次改用辅助视觉模型识别");
                afterAiReply(fr2.content, fr2.reasoning, userContent, null);
            });
            return true;
        } catch (Exception e2) {
            android.util.Log.e("VC_IMG", "回退辅助视觉模型也失败: " + e2.getMessage(), e2);
            return false;
        }
    }

    /** 带图链路彻底失败时的界面复位。 */
    private void showImageFlowFailure(Exception e) {
        generatingStop = null;
        isGenerating = false;
        updateSendButtonMode();
        try { removeLiveProcess(); } catch (Exception ignored) {}
        removeProgressBubble();
        if (callSession().isActive()) {
            try { FloatBallService.postLoading(false); } catch (Exception ignored) {}
        }
        statusText.setText("图片识别失败");
        toast("图片识别失败：" + e.getMessage() + "，可改文字提问");
    }

    private void initRecognizer() {
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);

        if (recognizer == null) return;
        recognizer.setRecognitionListener(createRecognitionListener());
    }

    /** 系统语音识别回调：适配器只做转发，具体处理按事件拆在下面五个方法里。 */
    private RecognitionListener createRecognitionListener() {
        return new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                handleSpeechReady();
            }

            @Override
            public void onBeginningOfSpeech() {
            }

            @Override
            public void onRmsChanged(float rmsdB) {
            }

            @Override
            public void onBufferReceived(byte[] buffer) {
            }

            @Override
            public void onEndOfSpeech() {
                handleSpeechEnd();
            }

            @Override
            public void onError(int error) {
                handleSpeechError(error);
            }

            @Override
            public void onResults(Bundle results) {
                handleSpeechResults(results);
            }

            @Override
            public void onPartialResults(Bundle partialResults) {
                handleSpeechPartial(partialResults);
            }

            @Override
            public void onEvent(int eventType, Bundle params) {
            }
        };
    }

    /** 开始收音：状态行与实时字幕都显示「正在听…」，波形点亮。 */
    private void handleSpeechReady() {
        runOnUiThread(() -> {
            statusText.setText("正在听…");
            if (waveform != null) waveform.setActive(true);
            liveTranscript.setText("正在听…");
        });
    }

    /** 收音结束：清监听标志并熄灭波形（结果/错误分支也会各自再清一次）。 */
    private void handleSpeechEnd() {
        isListening = false;
        if (waveform != null) waveform.setActive(false);
    }

    /** 识别出错：除「没匹配到」之外都弹提示，状态行统一改成「语音已停止」。 */
    private void handleSpeechError(int error) {
        isListening = false;
        if (waveform != null) waveform.setActive(false);
        String message = speechErrorText(error);
        liveTranscript.setText(message);
        statusText.setText("语音已停止");
        if (error != SpeechRecognizer.ERROR_NO_MATCH) {
            toast(message);
        }
    }

    /** 最终结果：有文字就送进主对话，空白则提示重试。 */
    private void handleSpeechResults(Bundle results) {
        isListening = false;
        if (waveform != null) waveform.setActive(false);
        String text = bestText(results);
        if (!text.trim().isEmpty()) {
            liveTranscript.setText("");
            handleUserText(text.trim());
        } else {
            liveTranscript.setText("没有听清，请再试一次");
        }
    }

    /** 中间结果：只刷新实时字幕，不触发发送。 */
    private void handleSpeechPartial(Bundle partialResults) {
        String text = bestText(partialResults);
        if (!text.trim().isEmpty()) {
            liveTranscript.setText(text.trim());
        }
    }

    private void initTts() {
        tts = new TextToSpeech(this, this::handleTtsInit);
    }

    /** 引擎初始化：中文不可用就禁用朗读，否则就绪并按设置设速、挂播报进度监听。 */
    private void handleTtsInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            int result = tts.setLanguage(Locale.CHINESE);
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                ttsReady = false;
                toast("本机没有可用中文语音");
                return;
            }
            ttsReady = true;
            applyTtsRate();
            tts.setOnUtteranceProgressListener(createTtsProgressListener());
        } else {
            ttsReady = false;
            toast("语音合成初始化失败");
        }
    }

    /** 播报进度：适配器只转发，三种事件各一个方法。 */
    private UtteranceProgressListener createTtsProgressListener() {
        return new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
                handleTtsStart();
            }

            @Override
            public void onDone(String utteranceId) {
                handleTtsDone(utteranceId);
            }

            @Override
            public void onError(String utteranceId) {
                handleTtsError(utteranceId);
            }
        };
    }

    /** 开始播报：状态行提示并点亮波形。 */
    private void handleTtsStart() {
        runOnUiThread(() -> {
            statusText.setText("正在播放回答");
            if (waveform != null) waveform.setActive(true);
        });
    }

    /** 播报完成：save_ 落音频路径并重渲染，replay_ 回放结束，其余按「回答完成」收尾。 */
    private void handleTtsDone(String utteranceId) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (waveform != null) waveform.setActive(false);
            if (utteranceId != null && utteranceId.startsWith("save_")) {
                long messageId = parseId(utteranceId.substring(5));
                String path = pendingAudio.remove(messageId);
                if (path != null) {
                    db.updateAudioPath(messageId, path);
                    renderAllMessages();
                    statusText.setText("回答已保存，可随时播放");
                }
            } else if (utteranceId != null && utteranceId.startsWith("replay_")) {
                playback().markIdle();
                statusText.setText("回放完成");
            } else {
                statusText.setText("回答完成");
            }
            maybeAutoContinue();
        });
    }

    /** 播报失败：熄波形，save_ 清掉待存音频并提示仍可看文字。 */
    private void handleTtsError(String utteranceId) {
        runOnUiThread(() -> {
            if (waveform != null) waveform.setActive(false);
            if (utteranceId != null && utteranceId.startsWith("save_")) {
                pendingAudio.remove(parseId(utteranceId.substring(5)));
                statusText.setText("语音保存失败，仍可重播文字");
            } else {
                statusText.setText("语音播放失败");
            }
        });
    }

    private void applyTtsRate() {
        if (tts == null) return;
        try {
            float rate = Float.parseFloat(settings.rate);
            tts.setSpeechRate(Math.max(0.5f, Math.min(2.0f, rate)));
        } catch (Exception ignored) {
            tts.setSpeechRate(1.0f);
        }
    }

    private void requestAudioPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
        java.util.List<String> wanted = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            wanted.add(Manifest.permission.RECORD_AUDIO);
        }

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            wanted.add("android.permission.POST_NOTIFICATIONS");
        }
        if (!wanted.isEmpty()) {
            requestPermissions(wanted.toArray(new String[0]), PERMISSION_RECORD_AUDIO);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (permissions == null) return;
        if (requestCode == PERMISSION_RECORD_AUDIO) {

            for (int i = 0; i < permissions.length; i++) {
                if (Manifest.permission.RECORD_AUDIO.equals(permissions[i])) {
                    if (grantResults.length > i && grantResults[i] == PackageManager.PERMISSION_GRANTED) {

                        if (callSession().isActive()) callSession().startListening();
                    } else {
                        toast("需要麦克风权限才能语音通话");
                    }
                    break;
                }
            }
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
                    toast("未获得相机权限，无法拍照");
                }
            }
        }
    }

    private Intent buildRecognizerIntent() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.language == null ? "zh-CN" : settings.language);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        return intent;
    }

    private void startListening() {
        if (isGenerating) {
            toast("正在生成回复，请稍后再说话");
            return;
        }
        if (isListening) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestAudioPermissionIfNeeded();
            return;
        }
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            startSystemListening();
            return;
        }
        startCloudRecording();
    }

    private void startSystemListening() {
        if (recognizer == null) return;
        try {
            isListening = true;
            cloudAsrEnabled = false;
            if (waveform != null) waveform.setActive(true);
            liveTranscript.setText("正在听…");
            recognizer.startListening(buildRecognizerIntent());
        } catch (Exception e) {
            isListening = false;
            if (waveform != null) waveform.setActive(false);
            toast("无法启动语音识别：" + e.getMessage());
        }
    }

    private void startCloudRecording() {

        toast("语音转文字由输入法支持，无需 App 内录音");
    }

    private void stopListening() {
        if (cloudAsrEnabled) {
            stopCloudRecordingAndTranscribe();
            return;
        }
        if (!isListening) return;
        isListening = false;
        if (waveform != null) waveform.setActive(false);
        try {
            recognizer.stopListening();
        } catch (Exception ignored) {
        }
    }

    private void stopCloudRecordingAndTranscribe() {
        cloudAsrEnabled = false;
        isListening = false;
        if (waveform != null) waveform.setActive(false);
        if (recorder == null) return;
        try {
            recorder.stop();
        } catch (Exception ignored) {
        }
        recorder.release();
        recorder = null;
        final File audioFile = pendingRecording;
        pendingRecording = null;
        if (audioFile == null || !audioFile.exists()) return;
        liveTranscript.setText("正在转写…");
        bgExecute(() -> {
            try {
                String text = AiClient.transcribeWav(settings, audioFile);
                audioFile.delete();
                runOnUiThread(() -> {
                    if (!text.trim().isEmpty()) {
                        handleUserText(text.trim());
                    } else {
                        toast("没有识别到文字");
                    }
                });
            } catch (Exception e) {
                audioFile.delete();
                runOnUiThread(() -> {
                    toast("云端转写失败：" + e.getMessage() + "，可改用文字输入");
                    liveTranscript.setText("转写失败");
                });
            }
        });
    }
    private void cancelCloudRecording() {

        cloudAsrEnabled = false;
        isListening = false;
        if (waveform != null) waveform.setActive(false);
        if (recorder != null) {
            try { recorder.stop(); } catch (Exception ignored) {}
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }
        if (pendingRecording != null) {
            pendingRecording.delete();
            pendingRecording = null;
        }
        if (liveTranscript != null) liveTranscript.setText("");
    }

    private String bestText(Bundle results) {
        List<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return matches == null || matches.isEmpty() ? "" : matches.get(0);
    }

    private String speechErrorText(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return "没有麦克风权限";
            case SpeechRecognizer.ERROR_NETWORK:
                return "语音识别网络失败，可改用文字输入";
            case SpeechRecognizer.ERROR_AUDIO:
                return "录音失败，请检查麦克风";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "没有听清，请再试一次";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return "语音服务正忙，请稍后再试";
            case SpeechRecognizer.ERROR_NO_MATCH:
                return "没有匹配到文字";
            default:
                return "语音识别出错，代码 " + error;
        }
    }

    /** 主对话/文档流的统一实时回调；logTool=true 时额外打点工具起止（排查用）。 */
    private AiClient.StreamListener liveStreamListener(final boolean logTool) {
        return new AiClient.StreamListener() {
            @Override public void onReasoningDelta(String delta) { appendLiveReasoning(delta); }
            @Override public void onContentDelta(String delta) { appendLiveContent(delta); }
            @Override public void onToolStart(String name, String argSummary) {
                if (logTool) android.util.Log.i("VC_LIVE", "toolStart " + name);
                appendLiveTool(name, argSummary, true);
            }
            @Override public void onToolEnd(String name, String resultSummary) {
                if (logTool) android.util.Log.i("VC_LIVE", "toolEnd " + name);
                appendLiveTool(name, resultSummary, false);
            }
            @Override public void onRoundDiscarded(String reason) { discardLiveRound(reason); }
            @Override public void onContinue(String note) { setLiveStatus("⏳ " + note); }
        };
    }

    private void handleUserText(String text) {
        if (text.trim().isEmpty()) return;
        if (isGenerating) {
            toast("正在生成回复，请稍等");
            return;
        }

        final long textConvId = currentConversationId;
        generatingConversationId = textConvId;
        final long userMsgId = db.insertMessage("user", text.trim(), null, null, 0, textConvId);
        enterGeneratingState();

        final String interruptedCtx = interruptedReplyText;
        final float interruptedRatio = interruptedPlayedRatio;
        interruptedReplyText = null;
        interruptedPlayedRatio = 0f;

        showLiveProcess();
        setLiveStatus("⏳ 正在加载记忆与上下文…");

        final String cleanUserText = com.linyuan.app.core.DurationMarker.strip(text).trim();
        final String userText = cleanUserText;

        final String modePrefix = inputModeHint();
        final String modelText = modePrefix + "\n" + cleanUserText;
        final java.util.concurrent.atomic.AtomicBoolean stopToken = generatingStop;
        bgExecute(() -> runUserTurn(userMsgId, interruptedCtx, interruptedRatio, userText, modelText, stopToken));
    }

    /** 界面切到「生成中」：刷新列表、状态条、录音转写、发送按钮，并占住唤醒锁。 */
    private void enterGeneratingState() {
        renderAllMessages();
        statusText.setText("正在思考…");
        liveTranscript.setText("");
        isGenerating = true;
        acquireChatWakeLock();
        generatingStop = new java.util.concurrent.atomic.AtomicBoolean(false);
        updateSendButtonMode();

        if (callSession().isActive()) FloatBallService.postLoading(true);
    }

    /** 后台跑这一轮：带上中断上下文建上下文 → 走请求梯子 → 成功/暂停/失败三条路都回到 afterAiReply。 */
    private void runUserTurn(long userMsgId, String interruptedCtx, float interruptedRatio,
                             String userText, String modelText,
                             java.util.concurrent.atomic.AtomicBoolean stopToken) {
        AiClient.bindGenerationToken(stopToken);
        try {
            List<AppDatabase.MessageItem> recent = buildContextByTokenBudget(userMsgId);
            String interruptedNote = com.linyuan.app.core.InterruptedReplyContext
                    .build(interruptedCtx, interruptedRatio);
            if (interruptedNote != null) {
                recent.add(new AppDatabase.MessageItem(-1, "assistant",
                        interruptedNote, null, System.currentTimeMillis()));
            }

            setLiveStatus("⏳ 正在生成…");
            AiClient.resetLiveToolLog();
            ChatOutcome outcome = runChatLadder(userText, modelText, recent, stopToken);
            if (outcome.paused) {
                runOnUiThread(() -> afterAiReply("", "", userText, null));
                return;
            }
            AiClient.ChatResult result = outcome.result;

            final AiClient.ChatResult fr = result;
            lastToolLog = fr.toolLog == null ? "" : fr.toolLog;
            lastTotalTokens = fr.totalTokens;
            rememberContextTokens(fr.contextTokens);
            final String frText = (fr.content == null || fr.content.trim().isEmpty())
                    && AiClient.isAborted(stopToken)
                    ? "（已暂停，还没有生成内容）" : fr.content;
            runOnUiThread(() -> afterAiReply(frText, fr.reasoning, userText, null));
        } catch (Exception e) {
            if (AiClient.isAborted(stopToken)) {

                android.util.Log.i("VC_STREAM", "用户暂停 → 丢弃这次请求，按暂停处理");
                runOnUiThread(() -> afterAiReply("（已暂停，还没有生成内容）", "", userText, null));
                return;
            }

            String err = describeAiError(e);
            android.util.Log.e("VC_STREAM", "对话请求失败: " + err, e);
            setLiveStatus("⚠️ 请求失败：" + err);
            AiClient.ChatResult fallback = new AiClient.ChatResult(MemoryExtractor.mockReply(userText, new ArrayList<>()), "");
            // 请求断了但操作已经做过：取回来记进历史，别让用户白等一场。
            // （用户主动暂停走的是上面那条分支，不会走到这里。）
            fallback.toolLog = AiClient.takeLiveToolLog();
            runOnUiThread(() -> afterAiReply(fallback.content, fallback.reasoning, userText, err));
        } finally {
            AiClient.clearGenerationToken();
        }
    }

    /** 一次对话的结果，外加「限流等待期间用户按了暂停」这一提前退出信号。 */
    private static final class ChatOutcome {
        final AiClient.ChatResult result;
        final boolean paused;

        ChatOutcome(AiClient.ChatResult result, boolean paused) {
            this.result = result;
            this.paused = paused;
        }
    }

    /**
     * 主对话的三级降级：流式带工具 → 限流后重试一次流式 → 完整回复（非流式带工具）。
     * 工具被端点拒绝时直接退到不带工具的流式。任一级成功都会顺带做记忆抽取。
     */
    private ChatOutcome runChatLadder(String userText, String modelText,
            List<AppDatabase.MessageItem> recent,
            final java.util.concurrent.atomic.AtomicBoolean stopToken) throws Exception {
        final int maxIters = settings.maxToolIterations > 0 ? settings.maxToolIterations : 500;
        if (!mainChatUsesTools()) {
            AiClient.ChatResult r = AiClient.chat(settings, modelText, loadMemoryContents(userText), recent);
            saveExtractedMemories(userText, r.content);
            return new ChatOutcome(r, false);
        }

        String systemPrompt = buildSystemPromptWithMemory(userText);
        try {
            AiClient.ChatResult r = AiClient.chatWithToolsStream(settings, systemPrompt, recent, modelText,
                    buildAllTools(), this::handleAllTool, maxIters,
                    liveStreamListener(true), stopToken);
            if (needsMemoryExtraction(userText, r.content)) {
                saveExtractedMemories(userText, r.content);
            }
            return new ChatOutcome(r, false);
        } catch (AiClient.ToolsUnsupportedException te) {
            AiClient.ChatResult r = AiClient.chat(settings, modelText, loadMemoryContents(userText), recent);
            saveExtractedMemories(userText, r.content);
            return new ChatOutcome(r, false);
        } catch (Exception se) {
            String em = se.getMessage() == null ? "" : se.getMessage();
            if (!com.linyuan.app.core.AiErrorText.isRateLimited(em)) {
                android.util.Log.w("VC_STREAM", "stream failed, fallback to non-stream: " + em);
                setLiveStatus("⏳ 流式不可用，改用完整回复模式（要等生成完才显示）…");
                return new ChatOutcome(chatWithToolsFull(userText, modelText, systemPrompt, recent, maxIters), false);
            }

            setLiveStatus("⏳ 接口限流，重试中（若仍不行会自动改用完整回复模式）…");
            android.util.Log.w("VC_STREAM", "流式被限流，3 秒后重试一次: " + em);
            try { Thread.sleep(3000L); } catch (InterruptedException ignored) { }

            if (stopToken != null && stopToken.get()) {
                android.util.Log.i("VC_STREAM", "限流等待期间用户已暂停，不再重试");
                return new ChatOutcome(null, true);
            }
            try {
                AiClient.ChatResult r = AiClient.chatWithToolsStream(settings, systemPrompt, recent, modelText,
                        buildAllTools(), this::handleAllTool, maxIters,
                        liveStreamListener(false), stopToken);
                if (needsMemoryExtraction(userText, r.content)) {
                    saveExtractedMemories(userText, r.content);
                }
                return new ChatOutcome(r, false);
            } catch (Exception se2) {
                setLiveStatus("⏳ 仍在限流，改用完整回复模式（要等生成完才显示）…");
                android.util.Log.w("VC_STREAM", "重试仍失败，降级非流式: " + se2.getMessage());
                return new ChatOutcome(chatWithToolsFull(userText, modelText, systemPrompt, recent, maxIters), false);
            }
        }
    }

    /** 非流式带工具的最后一档；成功后顺带做记忆抽取。 */
    private AiClient.ChatResult chatWithToolsFull(String userText, String modelText,
            String systemPrompt, List<AppDatabase.MessageItem> recent, int maxIters) throws Exception {
        AiClient.ChatResult r = AiClient.chatWithTools(settings, systemPrompt, recent, modelText,
                buildAllTools(), this::handleAllTool, maxIters);
        if (needsMemoryExtraction(userText, r.content)) {
            saveExtractedMemories(userText, r.content);
        }
        return r;
    }

    private static final int REQ_RINGTONE_GROUP = 8801;
    private static final int REQ_RINGTONE_CHAT = 8802;

    private void pickRingtone(final boolean group) {
        final int count = ChatNotifier.builtinToneCount();
        String[] items = new String[count];
        String[] subs = new String[count];
        for (int i = 0; i < count; i++) {
            items[i] = ChatNotifier.BUILTIN_TONES[i][0];
            subs[i] = ChatNotifier.BUILTIN_TONES[i][2];
        }
        final int cur = ChatNotifier.toneIndex(this, group);

        this.showStyledListPicker(null,
                group ? "选择群聊结束提示音" : "选择单聊回复提示音",
                items, subs, cur, (which) -> {
                    ChatNotifier.previewTone(this, which);
                    ChatNotifier.setToneIndex(this, group, which);
                    if (group) {
                        if (settingsGroupSoundButton != null) {
                            settingsGroupSoundButton.setText("群聊提示音：" + ChatNotifier.toneName(this, true) + " ▶");
                        }
                    } else {
                        if (settingsChatSoundButton != null) {
                            settingsChatSoundButton.setText("单聊提示音：" + ChatNotifier.toneName(this, false) + " ▶");
                        }
                    }
                    toast("已设为「" + ChatNotifier.builtinToneName(which) + "」");
                    refreshToneButtons();
                });
    }

    @SuppressWarnings("SetTextI18n")
    private void buildWorkSoundUi() {
        bindWorkSoundMaster();
        bindWorkSoundVolume();
        bindWorkSoundRows();
        applyWorkSoundEnabledState();
    }

    private void bindWorkSoundMaster() {
        Switch master = findViewById(R.id.workSoundMasterSwitch);
        if (master != null) {
            master.setChecked(WorkSound.masterOn(this));

            applyWorkSoundEnabledState();
            master.setOnCheckedChangeListener((b, on) -> {
                WorkSound.setMaster(this, on);
                applyWorkSoundEnabledState();
            });
        }
    }

    private void bindWorkSoundVolume() {
        android.widget.SeekBar volBar = findViewById(R.id.workSoundVolumeBar);
        if (volBar != null) {
            volBar.setProgress(WorkSound.volume(this));
            volBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(android.widget.SeekBar sb, int p, boolean fromUser) {
                    WorkSound.setVolume(MainActivity.this, p);
                }
                @Override public void onStartTrackingTouch(android.widget.SeekBar sb) { }
                @Override public void onStopTrackingTouch(android.widget.SeekBar sb) {

                    WorkSound.preview(MainActivity.this, WorkSound.toneOf(MainActivity.this, WorkSound.EV_DONE));
                }
            });
        }
    }

    private void bindWorkSoundRows() {
        int[] rowIds = {R.id.workSoundRow0, R.id.workSoundRow1, R.id.workSoundRow2,
                R.id.workSoundRow3, R.id.workSoundRow4, R.id.workSoundRow5};
        for (int ev = 0; ev < WorkSound.EV_COUNT; ev++) {
            if (ev >= rowIds.length) {
                android.util.Log.w("VC_SETTINGS",
                        "音效事件 " + ev + " 没有对应的界面行（rowIds 长度 " + rowIds.length + "），已跳过");
                break;
            }
            LinearLayout row = findViewById(rowIds[ev]);
            if (row == null) continue;
            row.removeAllViews();
            final int event = ev;

            Switch sw = new Switch(this);
            sw.setText(WorkSound.evName(ev));
            sw.setTextColor(col(R.color.text));
            sw.setTextSize(13);
            sw.setChecked(WorkSound.isEnabled(this, ev));
            row.addView(sw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            final Button pick = new Button(this);
            pick.setText(WorkSound.toneLabel(WorkSound.toneOf(this, ev)));
            pick.setTextSize(12);
            pick.setAllCaps(false);
            pick.setTextColor(col(R.color.accent));
            pick.setBackgroundResource(R.drawable.btn_secondary);
            pick.setMinHeight(0);
            pick.setMinimumHeight(0);
            pick.setPadding(dp(10), dp(6), dp(10), dp(6));
            pick.setOnClickListener(v -> showWorkSoundTonePicker(pick, event));
            row.addView(pick);

            sw.setOnCheckedChangeListener((b, on) -> {
                WorkSound.setEnabled(this, event, on);
                if (on) WorkSound.preview(this, WorkSound.toneOf(this, event));
            });
        }
    }

    private void showWorkSoundTonePicker(Button pick, int event) {
        int n = WorkSound.toneCount();
        String[] labels = new String[n];
        String[] descs = new String[n];
        for (int i = 0; i < n; i++) {
            labels[i] = WorkSound.toneLabel(i);
            descs[i] = WorkSound.toneDesc(i);
        }
        showStyledListPicker(pick, "给「" + WorkSound.evName(event) + "」选音效（点一下试听）",
                labels, descs, WorkSound.toneOf(this, event), (which) -> {
                    WorkSound.setTone(this, event, which);
                    WorkSound.preview(this, which);
                    pick.setText(WorkSound.toneLabel(which));
                    toast("「" + WorkSound.evName(event) + "」音效已设为：" + WorkSound.toneLabel(which));
                });
    }

    private void applyWorkSoundEnabledState() {
        boolean master = WorkSound.masterOn(this);
        int[] rowIds = {R.id.workSoundRow0, R.id.workSoundRow1, R.id.workSoundRow2,
                R.id.workSoundRow3, R.id.workSoundRow4, R.id.workSoundRow5};
        for (int rowId : rowIds) {
            LinearLayout row = findViewById(rowId);
            if (row == null) continue;
            row.setAlpha(master ? 1f : 0.4f);
            row.setEnabled(master);
            for (int i = 0; i < row.getChildCount(); i++) {
                row.getChildAt(i).setEnabled(master);
            }
        }
    }

    private void refreshToneButtons() {
        if (settingsGroupSoundButton != null) {
            String extra = ChatNotifier.isChannelBlocked(this, true) ? "　⚠️ 系统已关闭该通知" : "";
            settingsGroupSoundButton.setText("群聊提示音："
                    + ChatNotifier.toneName(this, true) + " ▶" + extra);
        }
        if (settingsChatSoundButton != null) {
            String extra = ChatNotifier.isChannelBlocked(this, false) ? "　⚠️ 系统已关闭该通知" : "";
            settingsChatSoundButton.setText("单聊提示音："
                    + ChatNotifier.toneName(this, false) + " ▶" + extra);
        }
    }

    private void handleRingtonePicked(int requestCode, int resultCode, Intent data) {
        if (resultCode != RESULT_OK || data == null) return;
        boolean group = (requestCode == REQ_RINGTONE_GROUP);
        android.net.Uri picked = data.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI);

        String store = (picked == null) ? "" : picked.toString();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(group ? ChatNotifier.KEY_GROUP_SOUND : ChatNotifier.KEY_CHAT_SOUND, store)
                .apply();

        String name = (picked == null) ? "静音" : ChatNotifier.soundName(this, picked);
        if (group) {
            if (settingsGroupSoundButton != null) settingsGroupSoundButton.setText("群聊提示音：" + name + " ▶");
        } else {
            if (settingsChatSoundButton != null) settingsChatSoundButton.setText("单聊提示音：" + name + " ▶");
        }
        if (picked != null) ChatNotifier.playSound(this, picked);
        toast("已设置" + (group ? "群聊" : "单聊") + "提示音：" + name);
    }

    private void afterAiReply(String reply, String reasoning, String userText, String failure) {

        finishReplyUi();

        notifyReplyIfReady(reply, failure);

        FloatBallService.postLoading(false);

        if (reply == null || reply.trim().isEmpty()) {
            reply = com.linyuan.app.core.AssistantReplyStored
                    .emptyReplyFallback(lastToolLog != null && !lastToolLog.trim().isEmpty());
        }

        java.util.List<String> genImgs = takeGeneratedImages();

        String stored = com.linyuan.app.core.AssistantReplyStored.build(
                reply, failure, lastInjectedMemoryIds,
                reasoning, settings.enableThinking,
                lastToolLog, genImgs, lastGenImageModel);

        long id = storeAssistantReply(stored, reply);

        if (failure != null) {
            toast("AI接口失败，已用本地演示回复：" + failure);
        }

        playbackAfterReply(id, reply);
    }

    /** 收尾生成态：放掉唤醒锁、清掉「正在生成」的所有界面痕迹，再播完成音。 */
    private void finishReplyUi() {

        if (!callSession().isActive()) releaseChatWakeLock();

        generatingStop = null;
        isGenerating = false;
        updateSendButtonMode();

        try {
            liveBubble().flushNow();
        } catch (Exception ignored) { }
        removeLiveProcess();
        removeProgressBubble();
        pushIslandDone();
        isGenerating = false;

        try { WorkSound.play(this, WorkSound.EV_DONE, true); } catch (Exception ignored) {}
    }

    /** 单聊回复提醒：只在「真回复、没失败」时响。 */
    private void notifyReplyIfReady(String reply, String failure) {
        if (failure == null && reply != null && !reply.trim().isEmpty()) {
            try {

                if (ChatNotifier.isEnabled(getApplicationContext(), false)) {
                    ChatNotifier.playAlertInApp(getApplicationContext(), false);
                }

                ChatNotifier.notifyChatReply(getApplicationContext(), reply);
            } catch (Exception e) {
                android.util.Log.w("VC_NOTIFY", "单聊提醒失败: " + e.getMessage());
            }
        }
    }

    /** 取走本轮生成过的图片路径（取完即清空，避免串到下一轮）。 */
    private java.util.List<String> takeGeneratedImages() {
        java.util.List<String> genImgs;
        synchronized (lastGenImagePaths) {
            genImgs = new java.util.ArrayList<>(lastGenImagePaths);
            lastGenImagePaths.clear();
        }
        return genImgs;
    }

    /** 落库 + 记忆计数 + 自动蒸馏 + 搜索补写 + 刷新界面，返回新消息 id。 */
    private long storeAssistantReply(String stored, String reply) {

        if (!lastInjectedMemoryIds.isEmpty()) {
            for (Long mid : lastInjectedMemoryIds) {
                try { db.touchMemory(mid); } catch (Exception ignored) { }
            }
            lastInjectedMemoryIds.clear();
        }
        lastToolLog = "";
        lastGenImageModel = "";

        long id = db.insertMessage("assistant", stored, null,
                settings == null ? null : settings.chatModel, lastTotalTokens,
                generatingConversationId);
        lastTotalTokens = 0;

        maybeAutoDistill();

        String backfill = buildSearchBackfill(reply);
        if (backfill != null) {
            db.insertMessage("assistant", backfill, null, null, 0, generatingConversationId);
        }
        lastSearchSessionResults = null;
        loadMemoryUi();
        renderAllMessages();
        return id;
    }

    /** 通话中就念出来（流式播报优先），否则只提示「点播放可听语音」。 */
    private void playbackAfterReply(long id, String reply) {
        statusText.setText("回复完成，点播放可听语音");
        if (callSession().isActive()) {

            if (playback().finishStreamingSpeech()) {
                statusText.setText("正在播报…");
            } else {
                statusText.setText("正在朗读回复…");
                playback().synthesizeAndPlay(id, reply);
            }
        }
    }

    private String buildSearchBackfill(String reply) {
        if (reply == null || reply.isEmpty()) return null;
        if (lastSearchSessionResults == null) return null;
        try {
            JSONObject snap = new JSONObject(lastSearchSessionResults);
            JSONArray results = snap.optJSONArray("results");
            if (results == null || results.length() == 0) return null;

            boolean referring = reply.contains("记得") || reply.contains("之前") || reply.contains("上次")
                    || reply.contains("以前") || reply.contains("我们聊过") || reply.contains("你提到过")
                    || reply.contains("你说过");

            boolean contentHit = false;
            String cited = "";
            for (int i = 0; i < results.length(); i++) {
                JSONObject r = results.optJSONObject(i);
                if (r == null) continue;
                String text = r.optString("text", "").trim();
                if (text.length() < 4) continue;
                String probe = text.length() > 12 ? text.substring(0, 12) : text;
                if (reply.contains(probe)) { contentHit = true; cited = text; break; }

                String[] words = probe.split("[，。！？、\\s:：]");
                for (String w : words) {
                    if (w.length() >= 2 && reply.contains(w)) { contentHit = true; cited = text; break; }
                }
                if (contentHit) break;
            }
            if (!referring && !contentHit) return null;

            StringBuilder sb = new StringBuilder();
            sb.append("📎 历史对话回忆\n");
            sb.append("用户提到了相关旧话题，AI 从历史对话中检索到以下内容：\n");
            int shown = 0;
            for (int i = 0; i < results.length() && shown < 3; i++) {
                JSONObject r = results.optJSONObject(i);
                if (r == null) continue;
                String text = r.optString("text", "").trim();
                if (text.isEmpty()) continue;
                if (text.startsWith("📎")) continue;
                sb.append("- ").append(text).append("\n");
                shown++;
            }
            if (shown == 0) return null;
            return sb.toString().trim();
        } catch (Exception e) {
            return null;
        }
    }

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
                MainActivity.this.applyClickableLinks(sb, from, to, linkColor);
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
                    v.pushStatus("导航：" + status);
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
            android.util.Log.w("VC_ISLAND", "系统岛不可用，回退应用内岛: " + t);
        }
        try {
            if (browserPanel == null) return null;
            return browserPanel.island();
        } catch (Throwable t) {
            return null;
        }
    }

    private void pushIslandStatus(String status) {
        BrowserIslandView v = browserIsland();
        if (v == null) return;
        String s = status == null ? "" : status.trim();

        int cp;
        while (s.length() > 0 && isIslandStatusEmoji(cp = s.codePointAt(0))) {
            s = s.substring(Character.charCount(cp)).trim();
        }
        v.pushStatus(s.isEmpty() ? "正在处理…" : s);
    }

    private static boolean isIslandStatusEmoji(int cp) {
        return cp == 0x23F3
                || cp == 0x1F4AD
                || cp == 0x1F527
                || cp == 0x2705
                || cp == 0x1F4DE
                || cp == 0x1F4AC
                || cp == 0x26A0
                || cp == 0xFE0F;
    }

    private void pushIslandThink() {
        BrowserIslandView v = browserIsland();
        if (v != null) v.pushThink();
    }

    private void pushIslandTool(String name, String argSummary) {
        BrowserIslandView v = browserIsland();
        if (v != null) v.pushTool(name, argSummary);
    }

    private void pushIslandToolDone(String name) {
        BrowserIslandView v = browserIsland();
        if (v != null) v.pushToolDone(name);
    }

    private void pushIslandStream(String delta) {
        BrowserIslandView v = browserIsland();
        if (v != null) v.pushStream(delta);
    }

    private void pushIslandReset() {
        BrowserIslandView v = browserIsland();
        if (v != null) v.pushReset();
    }

    private void pushIslandDone() {
        BrowserIslandView v = browserIsland();
        if (v != null) v.pushDone();
    }

    private void primeBrowserIsland() {
        BrowserIslandView v = browserIsland();
        if (v == null) return;
        try {
            String c = liveBubble().contentText();
            if (!c.isEmpty()) {
                v.setStream(c);
            } else if (isGenerating) {
                v.pushStatus("正在处理…");
            }
            v.refreshNow();
        } catch (Throwable ignored) { }
    }

    CharSequence buildColoredToolLog(String toolLog) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        String[] lines = toolLog.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            boolean isNew = line.startsWith("[WS] ");
            if (isNew) line = line.substring(5);
            int start = sb.length();
            sb.append(line);
            if (isNew) {
                sb.setSpan(new android.text.style.ForegroundColorSpan(col(R.color.searchAccent)),
                        start, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            applyClickableLinks(sb, start, sb.length(), isNew ? col(R.color.searchAccent) : col(R.color.accent));
            if (i < lines.length - 1) sb.append("\n");
        }
        return sb;
    }

    private void applyClickableLinks(android.text.SpannableStringBuilder sb, int from, int to, final int linkColor) {
        String seg = sb.subSequence(from, to).toString();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("https?://[^\\s，。；、）】\"'<>\\]]+")
                .matcher(seg);
        while (m.find()) {
            final String url = m.group();
            int s = from + m.start();
            int e = from + m.end();
            sb.setSpan(new android.text.style.ForegroundColorSpan(linkColor), s, e,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.UnderlineSpan(), s, e,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), s, e,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.ClickableSpan() {
                @Override public void onClick(android.view.View widget) {
                    openUrlInBrowser(url);
                }
                @Override public void updateDrawState(android.text.TextPaint ds) {
                    ds.setColor(linkColor);
                    ds.setUnderlineText(true);
                }
            }, s, e, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void openUrlInBrowser(String url) {
        try {
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(url));
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            toast("无法打开链接：" + e.getMessage());
        }
    }

    private boolean usedNewSearchService(String toolName) {
        String src;
        if ("web_search".equals(toolName)) src = AiWebSearch.LAST_SEARCH_SOURCE;
        else if ("fetch_url".equals(toolName)) src = AiWebFetch.LAST_FETCH_SOURCE;
        else return false;
        return src != null && src.startsWith("websearch");
    }

    void addFoldedSection(LinearLayout parent, String tag, String title, String bodyText,
                                  int accentColor, int bgColor, boolean startCollapsed, boolean mono) {
        addFoldedSection(parent, tag, title, bodyText, accentColor, bgColor, startCollapsed, mono, null);
    }

    void addFoldedSection(LinearLayout parent, String tag, String title, String bodyText,
                                  int accentColor, int bgColor, boolean startCollapsed, boolean mono,
                                  View titleRowTail) {
        LinearLayout box = buildFoldedBox(bgColor);

        final TextView titleView = new TextView(this);
        LinearLayout head = buildFoldedHead(title, accentColor, titleRowTail, titleView);

        final View[] clickTarget = {titleView};
        box.addView(head);

        final TextView body = buildFoldedBody(tag, bodyText, mono, startCollapsed);

        box.addView(wrapLiveScroll(body, mono ? 140 : 200));

        wireFoldedToggle(clickTarget, body, title, startCollapsed);
        parent.addView(box);
    }

    /** 折叠块的底板：圆角 10、10/6 内距、下留 8。 */
    private LinearLayout buildFoldedBox(int bgColor) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(10));
        box.setBackground(bg);
        box.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(0, 0, 0, dp(8));
        box.setLayoutParams(bp);
        return box;
    }

    /** 折叠块的头：左侧竖条 + 「标题 ▾」，可带右侧尾巴（如删除键）。 */
    private LinearLayout buildFoldedHead(String title, int accentColor, View titleRowTail,
                                         TextView titleView) {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        if (titleRowTail != null) {

            head.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        View bar = new View(this);
        bar.setBackgroundColor(accentColor);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(3), dp(14));
        barLp.setMarginEnd(dp(8));
        head.addView(bar, barLp);
        titleView.setText(title + "  ▾");
        titleView.setTextColor(accentColor);
        titleView.setTextSize(12);
        titleView.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(titleView);
        if (titleRowTail != null) {
            View spacer = new View(this);
            LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, 1, 1f);
            head.addView(spacer, spLp);
            LinearLayout.LayoutParams tailLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tailLp.setMarginStart(dp(6));
            head.addView(titleRowTail, tailLp);
        }
        return head;
    }

    /** 折叠块的正文：tag 便于外部刷新、等宽可选 11sp、按 startCollapsed 决定初始显隐。 */
    private TextView buildFoldedBody(String tag, String bodyText, boolean mono, boolean startCollapsed) {
        final TextView body = new TextView(this);
        body.setTag("sectionBody_" + tag);
        body.setTextColor(col(R.color.text2));
        body.setTextSize(mono ? 11 : 12);
        body.setLineSpacing(dp(2), 1.15f);
        if (bodyText != null) body.setText(bodyText);
        body.setPadding(dp(11), dp(6), 0, dp(2));
        body.setVisibility(startCollapsed ? View.GONE : View.VISIBLE);
        return body;
    }

    /** 点标题展开/收起，并换 ▴/▾。 */
    private void wireFoldedToggle(View[] clickTarget, TextView body, String title, boolean startCollapsed) {
        final boolean[] open = {!startCollapsed};
        final TextView titleView = (TextView) clickTarget[0];
        titleView.setText(title + (open[0] ? "  ▴" : "  ▾"));
        clickTarget[0].setOnClickListener(v -> {
            open[0] = !open[0];
            body.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            titleView.setText(title + (open[0] ? "  ▴" : "  ▾"));

        });
    }

    void removeLiveProcess() {
        liveBubble().removeLiveProcess();
    }

    private void initThinkLevelButton() {
        thinkLevelButton = findViewById(R.id.thinkLevelButton);
        thinkLevelHint = findViewById(R.id.thinkLevelHint);

        thinkLevel = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("thinkLevel5",
                settings.enableThinking ? (settings.enableDeepThinking ? 4 : 2) : 0);
        thinkLevel = ReasoningNegotiator.clampLevel(thinkLevel);
        settings.thinkLevel = thinkLevel;
        updateThinkLevelUi();
        if (thinkLevelButton != null) {
            thinkLevelButton.setOnClickListener(v -> showThinkLevelPicker());
        }
    }

    private void updateThinkLevelUi() {
        if (thinkLevelButton == null) return;
        thinkLevelButton.setAllCaps(false);
        thinkLevelButton.setText(shortModelLabel());
        if (thinkLevelHint != null) thinkLevelHint.setText("");
    }

    private String shortModelLabel() {
        String m = settings.model == null ? "" : settings.model.trim();
        if (m.isEmpty()) return "选模型";
        int i = m.lastIndexOf('/');
        if (i >= 0 && i < m.length() - 1) m = m.substring(i + 1);
        return m.toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * 输入框上方模型按钮的弹窗：思考档位 + 点模型名切模型（用户 2026-10-15 定）。
     * 加号面板的「服务商」只切服务商，模型清单改在这里点名字展开（{@link #showProviderPicker()}）。
     */
    private void showThinkLevelPicker() {
        showThinkLevelSlider(thinkLevel, shortModelLabel(), chatModelSource(),
                lv -> applyThinkLevel(lv));
    }

    /**
     * 思考档位滑杆弹窗（主对话与助手面板共用；用户 2026-10-15 定：两处要同一个面板）。
     * modelLabel 显示在档位字下方；onPicked 只在档位真的变过时回调。
     * src 是"点模型名展开的那份清单"的来源；null 或清单为空 = 名字不可点（两边各自提供）。
     */
    void showThinkLevelSlider(int currentLevel, String modelLabel, final ThinkLevelPicker.ModelSource src,
                              final java.util.function.IntConsumer onPicked) {
        ThinkLevelPicker.show(this, isDarkTheme(), this::dp, currentLevel, modelLabel, src, onPicked);
    }

    /** 服务商的一条（地址 + 密钥 + 模型清单）：档位卡展开清单、切服务商都要它。 */
    static final class ProviderRef {
        String baseUrl = "";
        String apiKey = "";
        final java.util.List<String> models = new java.util.ArrayList<>();
    }

    /** 比地址前去掉末尾斜杠：设置页里手打的地址常常只差一个 "/"。 */
    private static String normBaseUrl(String u) {
        if (u == null) return "";
        String s = u.trim();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    /**
     * 按地址找"当前服务商"：只看设置页的全局服务商（主对话与助手面板同一套清单 ——
     * 用户 2026-10-20 定：「助手服务商」更名「子智能体服务商」后只给子智能体用）。
     * `asstFirst` 是历史参数，当前没有调用方传 true（子智能体走 AsstProviderStore 自己的路）。
     * 同一个地址可能挂着好几个服务商（真机上就有这种：面板 / biji 都在 api.websearch.cn 下），
     * 这时优先要"模型清单里含当前模型"的那个，否则档位卡列出来的会是另一套清单、当前模型也高亮不上。
     * 找不到返回 null（= 地址不是从服务商列表里选的，档位卡就不给清单）。
     */
    ProviderRef providerByBaseUrl(String baseUrl, boolean asstFirst, String preferModel) {
        String want = normBaseUrl(baseUrl);
        if (want.isEmpty()) return null;
        ProviderRef first = null;
        if (asstFirst) {
            for (AsstProviderStore.Prov p : AsstProviderStore.list(this)) {
                if (!normBaseUrl(p.baseUrl).equalsIgnoreCase(want)) continue;
                ProviderRef r = refOf(p.baseUrl, p.apiKey, p.modelList());
                if (first == null) first = r;
                if (modelIn(r.models, preferModel)) return r;
            }
        }
        for (AppDatabase.GmProvider p : db.listGmProviders()) {
            if (!normBaseUrl(p.baseUrl).equalsIgnoreCase(want)) continue;
            ProviderRef r = refOf(p.baseUrl, p.apiKey, p.modelList());
            if (first == null) first = r;
            if (modelIn(r.models, preferModel)) return r;
        }
        return first;
    }

    private static ProviderRef refOf(String baseUrl, String apiKey, List<String> models) {
        ProviderRef r = new ProviderRef();
        r.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        r.apiKey = apiKey == null ? "" : apiKey;
        if (models != null) r.models.addAll(models);
        return r;
    }

    private static boolean modelIn(List<String> models, String m) {
        if (models == null || m == null || m.trim().isEmpty()) return false;
        for (String x : models) {
            if (x != null && x.trim().equalsIgnoreCase(m.trim())) return true;
        }
        return false;
    }

    /** 主对话当前的服务商地址（助手面板"跟随主对话"时用它找清单）。 */
    String currentChatBaseUrl() {
        return settings == null || settings.baseUrl == null ? "" : settings.baseUrl.trim();
    }

    /** 档位卡的清单来源（主对话）：当前全局服务商的模型；只写 model，不动地址和密钥。 */
    private ThinkLevelPicker.ModelSource chatModelSource() {
        if (settings == null) return null;
        final ProviderRef ref = providerByBaseUrl(settings.baseUrl, false, settings.model);
        if (ref == null || ref.models.isEmpty()) return null;
        return new ThinkLevelPicker.ModelSource() {
            @Override public java.util.List<String> models() { return ref.models; }

            @Override public String current() {
                return settings.model == null ? "" : settings.model.trim();
            }

            @Override public void pick(String m) {
                settings.model = m;
                settings.chatModel = m;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putString("model", m)
                        .putString("chatModel", m)
                        .apply();
                updateThinkLevelUi();
                toast("已切换到：" + m);
            }
        };
    }

    /**
     * 加号面板的「服务商」：**只切服务商**（用户 2026-10-15 定：模型改在档位卡里点名字切）。
     * 换服务商时尽量沿用同名模型，新服务商没有就用它的第一个模型。
     */
    /** 跟随主题的弹窗卡片底。`StyledDialog.card()` 是硬编码白底 —— 深色主题下会露出一圈白边
     *  （用户 2026-10-16 报的就是这个）。 */
    private LinearLayout themedCard() {
        final boolean dark = isDarkTheme();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(dark ? 0xFF141A28 : 0xFFFFFFFF);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), dark ? 0xFF273349 : 0xFFE7E1D6);
        box.setBackground(bg);
        box.setPadding(dp(18), dp(16), dp(18), dp(14));
        return box;
    }

    void showProviderPicker() {
        LinearLayout box = themedCard();
        final android.app.Dialog[] dref = new android.app.Dialog[1];

        final List<AppDatabase.GmProvider> providers = db.listGmProviders();
        if (providers.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("还没有服务商。服务商 = 请求地址 + 一组模型，先在「设置 → 🏢 服务商（全局）」里添加。");
            empty.setTextColor(col(R.color.muted));
            empty.setTextSize(12);
            empty.setLineSpacing(dp(2), 1f);
            box.addView(empty);
            Button go = StyledDialog.primaryBtn(this, "去添加服务商");
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.topMargin = dp(10);
            box.addView(go, glp);
            go.setOnClickListener(v -> {
                if (dref[0] != null) dref[0].dismiss();
                if (groupChat != null) groupChat.showProviderManagerDialog();
            });
        } else {
            MaxHeightScrollView sv = new MaxHeightScrollView(this);
            sv.setMaxHeightPx((int) (getResources().getDisplayMetrics().heightPixels * 0.52f));
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            sv.addView(list);
            for (final AppDatabase.GmProvider p : providers) {
                LinearLayout row = buildProviderPickRow(p);
                row.setOnClickListener(v -> {
                    if (dref[0] != null) dref[0].dismiss();
                    applyProviderOnly(p);
                });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.setMargins(0, 0, 0, dp(6));
                list.addView(row, rlp);
            }
            box.addView(sv);
        }

        dref[0] = StyledDialog.show(this, box);
    }

    /** 弹窗里的一行服务商（当前在用的那个高亮）。 */
    private LinearLayout buildProviderPickRow(final AppDatabase.GmProvider p) {
        boolean current = p.baseUrl != null && settings.baseUrl != null
                && p.baseUrl.equalsIgnoreCase(settings.baseUrl.trim());
        // 同一个地址可能挂着两个服务商（真机：面板 / biji 都在 api.websearch.cn 下）。
        // 那种情况下"当前"只算清单里含当前模型的那个，否则两行都标当前，点错一行模型就被换掉了。
        String curModel = settings.model == null ? "" : settings.model.trim();
        if (current && !modelIn(p.modelList(), curModel)) {
            for (AppDatabase.GmProvider q : db.listGmProviders()) {
                if (q.id == p.id) continue;
                if (!normBaseUrl(q.baseUrl).equalsIgnoreCase(normBaseUrl(p.baseUrl))) continue;
                if (modelIn(q.modelList(), curModel)) { current = false; break; }
            }
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable rowBg = new GradientDrawable();
        rowBg.setColor(col(current ? R.color.accentSoft : R.color.surfaceInput));
        rowBg.setCornerRadius(dp(12));
        rowBg.setStroke(dp(1), col(current ? R.color.accent : R.color.border));
        row.setBackground(rowBg);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));

        TextView t = new TextView(this);
        t.setText("🏢 " + p.name + (current ? "（当前）" : ""));
        t.setTextColor(col(current ? R.color.accent : R.color.text));
        t.setTextSize(14);
        if (current) t.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(t);

        TextView d = new TextView(this);
        d.setText(p.baseUrl + " · " + p.modelList().size() + " 个模型");
        d.setTextColor(col(R.color.muted));
        d.setTextSize(11);
        d.setPadding(0, dp(3), 0, 0);
        row.addView(d);
        return row;
    }

    /**
     * 选中一个服务商：地址 + 密钥整体换过去，模型尽量沿用同名的（新服务商没有就用它第一个）。
     * 模型不再在这里走第二步选择（用户 2026-10-15 定）。
     */
    private void applyProviderOnly(final AppDatabase.GmProvider p) {
        List<String> models = p.modelList();
        String cur = settings.model == null ? "" : settings.model.trim();
        String next = models.isEmpty() ? cur : models.get(0);
        for (String m : models) {
            if (m != null && m.trim().equalsIgnoreCase(cur)) { next = m.trim(); break; }
        }
        settings.baseUrl = p.baseUrl;
        settings.chatBaseUrl = p.baseUrl;
        settings.apiKey = p.apiKey == null ? "" : p.apiKey;
        settings.chatApiKey = settings.apiKey;
        settings.model = next;
        settings.chatModel = next;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("baseUrl", settings.baseUrl)
                .putString("chatBaseUrl", settings.chatBaseUrl)
                .putString("apiKey", settings.apiKey)
                .putString("chatApiKey", settings.chatApiKey)
                .putString("model", settings.model)
                .putString("chatModel", settings.chatModel)
                .apply();
        updateThinkLevelUi();
        if (models.isEmpty()) {
            toast("已切到服务商：" + p.name + "（它的模型列表是空的，去「服务商（全局）」里补上）");
        } else {
            toast("已切到服务商：" + p.name + " · " + next);
        }
    }

    private void applyThinkLevel(int level) {
        thinkLevel = ReasoningNegotiator.clampLevel(level);

        settings.enableThinking = thinkLevel >= 1;
        settings.enableDeepThinking = thinkLevel >= 3;
        settings.thinkLevel = thinkLevel;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("enableThinking", settings.enableThinking)
                .putBoolean("enableDeepThinking", settings.enableDeepThinking)
                .putInt("thinkLevel5", thinkLevel)
                .apply();
        if (settingsThinkingSwitch != null) settingsThinkingSwitch.setChecked(settings.enableThinking);
        updateThinkLevelUi();
        toast("思考：" + ReasoningNegotiator.levelName(thinkLevel) + "（已生效）");
    }

    private void syncSingleChatThinking() {
        updateThinkLevelUi();
    }

    private List<String> loadMemoryContents(String queryText) {
        List<String> result = new ArrayList<>();
        if (!settings.memoryEnabled) return result;

        int budgetMemory = longTermBudget();
        int budgetUser = budgetMemory;
        int budgetSelf = settings.selfStoreBudgetTokens > 0 ? settings.selfStoreBudgetTokens : 100000;
        List<AppDatabase.MemoryItem> items = db.listAllMemoriesWithEmbeddings(1000);

        sortMemoriesForInjection(items, queryText);
        appendMemoryItems(result, items, budgetMemory, budgetUser, budgetSelf);
        appendEntityBlock(result);

        List<String> kb = loadKnowledgeContext(queryText);
        result.addAll(kb);
        return result;
    }

    private void sortMemoriesForInjection(List<AppDatabase.MemoryItem> items, String queryText) {
        float[] queryVec = null;
        if (settings.memoryUseVector && queryText != null && !queryText.trim().isEmpty()) {

            try { queryVec = EmbeddingClient.embed(settings, queryText.trim()); }
            catch (Exception e) {

                android.util.Log.w("VC_EMB", "记忆检索查询向量失败（本轮退化为纯关键词排序）: " + e.getMessage());
            }
        }

        final float[] qv = queryVec;
        final double decay = settings.memoryTimeDecay > 0 ? settings.memoryTimeDecay : 0.95;
        Collections.sort(items, (a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            boolean aProfile = MemoryDim.isUserDim(a.category);
            boolean bProfile = MemoryDim.isUserDim(b.category);
            if (aProfile != bProfile) return aProfile ? -1 : 1;
            double scoreA = scoreMemory(a, qv, decay);
            double scoreB = scoreMemory(b, qv, decay);
            return Double.compare(scoreB, scoreA);
        });
    }

    private void appendMemoryItems(List<String> result, List<AppDatabase.MemoryItem> items,
                                   int budgetMemory, int budgetUser, int budgetSelf) {
        int usedMemory = 0, usedUser = 0, usedSelf = 0;
        for (AppDatabase.MemoryItem item : items) {
            int t = estimateTokens(item.content);
            String store = item.store == null ? "memory" : item.store;
            int used, cap;
            if ("user".equals(store)) { used = usedUser; cap = budgetUser; }
            else if ("self".equals(store)) { used = usedSelf; cap = budgetSelf; }
            else { used = usedMemory; cap = budgetMemory; }

            if (used + t > cap && used > 0) continue;
            result.add("[" + item.category + "] " + item.content);
            db.touchMemory(item.id);
            if ("user".equals(store)) usedUser += t;
            else if ("self".equals(store)) usedSelf += t;
            else usedMemory += t;
        }
    }

    private void appendEntityBlock(List<String> result) {
        if (settings.entityEnabled) {
            List<AppDatabase.EntityItem> entities = db.listEntities(100);
            for (AppDatabase.EntityItem ent : entities) {
                result.add("[实体:" + ent.type + "] " + ent.name + (ent.attributes != null && !ent.attributes.isEmpty() && !ent.attributes.equals("null") ? " — " + ent.attributes : ""));
                db.touchEntity(ent.id);
            }
        }
    }

    private List<String> loadKnowledgeContext(String queryText) {
        List<String> result = new ArrayList<>();
        try {
            int total = db.countKnowledge();
            if (total == 0) return result;
            int budget = knowledgeContextBudget();

            java.util.Set<Long> seen = new java.util.HashSet<>();
            List<AppDatabase.KnowledgeItem> hits = collectKnowledgeHits(queryText, seen);
            appendKnowledgeHits(result, hits, budget);
        } catch (Exception e) {
            android.util.Log.w("VC_KB", "loadKnowledgeContext error: " + e.getMessage());
        }
        return result;
    }

    /** 知识库注入预算：记忆存储预算的 1/5，最低 500 token。 */
    private int knowledgeContextBudget() {
        int budget = (settings.memoryStoreBudgetTokens > 0 ? settings.memoryStoreBudgetTokens : 8000) / 5;
        if (budget < 500) budget = 500;
        return budget;
    }

    /** 先关键词命中 8 条，再（非预览且开启向量时）按余弦相似度补最多 5 条且相似度 ≥0.35。 */
    private List<AppDatabase.KnowledgeItem> collectKnowledgeHits(String queryText, java.util.Set<Long> seen) {
        List<AppDatabase.KnowledgeItem> hits = new ArrayList<>();
        if (queryText != null && !queryText.trim().isEmpty()) {
            hits.addAll(db.searchKnowledgeLike(queryText.trim(), 8));
        }
        for (AppDatabase.KnowledgeItem k : hits) seen.add(k.id);

        float[] queryVec = null;

        if (previewNoSideEffects) previewKnowledgeKeywordOnly = true;
        if (!previewNoSideEffects && settings.memoryUseVector
                && queryText != null && !queryText.trim().isEmpty()) {
            try { queryVec = EmbeddingClient.embed(settings, queryText.trim()); }
            catch (Exception e) {

                android.util.Log.w("VC_EMB", "知识库检索查询向量失败（本轮退化为纯关键词命中）: " + e.getMessage());
            }
        }
        if (queryVec != null) {
            List<AppDatabase.KnowledgeItem> all = db.listKnowledgeWithEmbeddings(1000);
            java.util.List<AppDatabase.KnowledgeItem> scored = new ArrayList<>();
            for (AppDatabase.KnowledgeItem k : all) {
                if (k.embedding == null || seen.contains(k.id)) continue;
                float[] v = EmbeddingClient.bytesToFloats(k.embedding);
                if (v != null) scored.add(k);
            }
            final float[] qv2 = queryVec;
            scored.sort((a, b) -> {
                double sa = EmbeddingClient.cosineSimilarity(qv2, EmbeddingClient.bytesToFloats(a.embedding));
                double sb = EmbeddingClient.cosineSimilarity(qv2, EmbeddingClient.bytesToFloats(b.embedding));
                return Double.compare(sb, sa);
            });
            int n = Math.min(5, scored.size());
            for (int i = 0; i < n; i++) {
                AppDatabase.KnowledgeItem k = scored.get(i);
                double sim = EmbeddingClient.cosineSimilarity(qv2, EmbeddingClient.bytesToFloats(k.embedding));
                if (sim < 0.35d) continue;
                hits.add(k);
                seen.add(k.id);
            }
        }
        return hits;
    }

    /** 按预算把命中拼成「[知识库 标题 #片号] 正文」。 */
    private void appendKnowledgeHits(List<String> result, List<AppDatabase.KnowledgeItem> hits, int budget) {
        int used = 0;
        for (AppDatabase.KnowledgeItem k : hits) {
            int t = estimateTokens(k.chunk);
            if (used + t > budget && !result.isEmpty()) break;
            String head = k.title != null && !k.title.isEmpty() ? k.title : "文档";
            result.add("[知识库 " + head + " #" + k.chunkIndex + "] " + k.chunk.trim());
            used += t;
        }
    }

    private List<AppDatabase.MessageItem> buildContextByTokenBudget(long excludeId) {
        return buildContextByTokenBudget(excludeId, true);
    }

    /** @param allowCompaction false = 只读取一次切片（上下文用量弹窗用：量一量不能顺手写用户数据） */
    private List<AppDatabase.MessageItem> buildContextByTokenBudget(long excludeId, boolean allowCompaction) {
        List<AppDatabase.MessageItem> recent;

        recent = db.listRecentMessagesInConversation(currentConversationId, 1000);
        for (int i = recent.size() - 1; i >= 0; i--) {
            if (recent.get(i).id == excludeId) { recent.remove(i); break; }
        }

        int budget = settings.shortTermBudgetTokens > 0 ? settings.shortTermBudgetTokens : 400000;
        int used = 0;
        List<AppDatabase.MessageItem> keptRev = new ArrayList<>();
        for (int i = recent.size() - 1; i >= 0; i--) {
            int t = estimateTokens(recent.get(i).content);
            if (used + t > budget && !keptRev.isEmpty()) break;
            keptRev.add(recent.get(i));
            used += t;
        }
        Collections.reverse(keptRev);

        if (allowCompaction && settings.compactEnabled) {
            final List<AppDatabase.MessageItem> forCompact = new ArrayList<>(recent);
            final AppSettings st = settings;
            final long compactConvId = currentConversationId;
            bgExecute(() -> {
                try { Compactor.compactIfNeeded(this, st, db, forCompact, 40, compactConvId); }
                catch (Exception ignored) { }
            });
        }

        List<AppDatabase.MessageItem> result = new ArrayList<>();
        for (AppDatabase.MessageItem m : recent) {
            if (Compactor.ROLE_SUMMARY.equals(m.role)) {
                result.add(new AppDatabase.MessageItem(m.id, "user",
                        CompactionPrompt.summaryPrefix() + AiClient.stripMarkersPublic(m.content), null, m.createdAt));
            }
        }

        int alreadyUsed = 0;
        for (AppDatabase.MessageItem m : result) alreadyUsed += estimateTokens(m.content);
        for (AppDatabase.MessageItem m : keptRev) {
            if (Compactor.ROLE_SUMMARY.equals(m.role)) continue;
            alreadyUsed += estimateTokens(m.content);
            result.add(m);
        }
        return result;
    }

    private boolean previewNoSideEffects = false;

    private String previewPromptOverride = null;

    private boolean previewKnowledgeKeywordOnly = false;

    public static final String DEFAULT_SYSTEM_PROMPT =
            "你是lin渊。回答自然、口语化、适合朗读，通常1-3句话，不要出现markdown。";

    private String buildSystemPromptWithMemory(String queryText) {
        return buildSystemPromptWithMemory(queryText, false, null);
    }

    private String buildSystemPromptWithMemory(String queryText, boolean assistant) {
        return buildSystemPromptWithMemory(queryText, assistant, null);
    }

    String defaultAssistantSystemPrompt() {
        return isBlank(settings.systemPrompt)
                ? DEFAULT_SYSTEM_PROMPT
                : settings.systemPrompt.trim();
    }

    private String buildSystemPromptWithMemory(String queryText, boolean assistant,
                                               String basePromptOverride) {
        String basePrompt = defaultAssistantSystemPrompt();
        if (previewPromptOverride != null && !previewPromptOverride.trim().isEmpty()) {
            basePrompt = previewPromptOverride.trim();
        }
        if (basePromptOverride != null && !basePromptOverride.trim().isEmpty()) {
            basePrompt = basePromptOverride.trim();
        }

        SystemPromptText.Input in = new SystemPromptText.Input();
        in.timeLine = AiClient.timeLineForPrompt();
        in.phoneBlock = PhoneAwareness.promptBlock(this, db, assistant);
        in.basePrompt = basePrompt;
        in.memoryEnabled = settings.memoryEnabled;
        in.assistant = assistant;
        in.useMemoryTools = settings.useMemoryTools;
        in.webSearchEnabled = settings.webSearchEnabled;
        if (settings.memoryEnabled) {
            if (assistant) {
                in.orderBlock = buildStoreBlock(storeFor("order", assistant),
                        "order - preferences / conventions / rules / skills (these hold long-term; read them before starting any job)",
                        assistantPartitionBudget());
                in.episodeBlock = buildStoreBlock(storeFor("episode", assistant),
                        "episode - things you did and how they turned out (look these up when you need them; they are not standing rules)",
                        assistantPartitionBudget());
                in.judgeBlock = buildStoreBlock(storeFor("judge", assistant),
                        "judge - key judgments and the history of rule changes (check here before you change a rule)",
                        assistantPartitionBudget());
                in.selfBlock = buildStoreBlock(storeFor("self", assistant),
                        "self - your private notes; you are the only one who reads these",
                        settings.selfStoreBudgetTokens > 0 ? settings.selfStoreBudgetTokens : 100000);
            } else {
                in.longTermBlock = buildStoreBlock("memory", longTermBlockTitle(), longTermBudget());
                // 这里必须直接传 "self"：storeFor("self", false) 会返回 "memory"，把长期记忆再注入一遍。
                in.selfBlock = buildStoreBlock("self",
                        "Your own notes (about yourself; you are the only one who reads these). Filed under ten dimensions: "
                                + java.util.Arrays.toString(MemoryDim.SELF_DIMS).replace("[", "").replace("]", ""),
                        settings.selfStoreBudgetTokens > 0 ? settings.selfStoreBudgetTokens : 100000);
            }
            in.pinnedNotes = settings.memoryPinnedNotes;
            in.knowledgeHits = loadKnowledgeContext(queryText);
            in.phoneAwarenessEnabled = PhoneAwareness.enabled(this);
            in.phoneAwarenessLocationOn = PhoneAwareness.locationOn(this);
        }
        if (assistant) {
            try { in.perceptionSkeleton = PerceptionStore.skeletonBlock(db); } catch (Throwable ignored) { }
        }
        if (!assistant && DshStore.isPaired(this)) {
            in.dshPaired = true;
            in.dshServerLabel = DshStore.serverName(this).isEmpty() ? DshStore.baseUrl(this) : DshStore.serverName(this);
            in.dshStateLabel = dshControl().dshStateLabel(DshClient.get(this).state());
        }
        return SystemPromptText.build(in);
    }

    private String buildStoreBlock(String store, String title, int budget) {
        List<AppDatabase.MemoryItem> items = db.listMemoriesByStore(store);

        items.sort((a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            return Double.compare(displayScore(b), displayScore(a));
        });
        StringBuilder body = new StringBuilder();
        int used = 0, included = 0;
        for (AppDatabase.MemoryItem it : items) {
            int t = estimateTokens(it.content);

            if (used + t > budget && included > 0) break;
            body.append("- ").append(it.content.trim()).append("\n");
            used += t; included++;

            if (!previewNoSideEffects && (AssistantMemory.isAssistantStore(store)
                    || "memory".equals(store) || "user".equals(store) || "self".equals(store))) {
                lastInjectedMemoryIds.add(it.id);
            }
        }
        StringBuilder head = new StringBuilder();
        head.append("【").append(title).append("】[").append(used).append("/").append(budget)
                .append(" tokens used, ").append(items.size()).append(" entries]\n");
        head.append(body.length() == 0 ? "(none yet)\n" : body.toString());
        return head.toString();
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

    private JSONArray buildAllTools(boolean assistant) {
        return com.linyuan.app.tools.ToolRegistry.build(settings, assistant);
    }

    private String handleAllTool(String name, JSONObject args) throws Exception {
        return handleAllTool(name, args, false);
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
        statusText.setText("对话" + no);
        toast("已切换到对话" + no);
    }

    @Override public void onConversationDeleted(long cid) {
        if (cid == currentConversationId) {
            jumpToNewestConversation();
            renderAllMessages();
        }
    }

    @Override public boolean showDocsLibrary() {
        try { PhoneAwareness.noteInAppStep(this, "文档库"); } catch (Throwable ignored) { }
        settingsPanel.setVisibility(View.GONE);
        if (memoryPanel != null) memoryPanel.setVisibility(View.GONE);
        if (docsPanel == null) {
            toast("文档库界面打开失败");
            return false;
        }
        docsPanel.setVisibility(View.VISIBLE);
        if (headerTitle != null) headerTitle.setText("文档库");
        return true;
    }

    @Override public void reloadKnowledgeUi() { loadKnowledgeUi(); }

    @Override
    public String handleAllToolForAssistant(String name, JSONObject args) throws Exception {
        return handleAllTool(name, args, true);
    }

    private int longTermBudget() {
        int mm = settings == null ? 0 : settings.memoryStoreBudgetTokens;
        if (mm <= 0) mm = 350000;
        return mm;
    }

    private String longTermBlockTitle() {
        StringBuilder t = new StringBuilder("Long-term memory (about the user: " + MemoryDim.USER_DIMS[0]);
        for (int i = 1; i < MemoryDim.USER_DIMS.length; i++) {
            t.append(" / ").append(MemoryDim.USER_DIMS[i]);
        }
        return t.append(")").toString();
    }

    private int assistantPartitionBudget() {
        int mm = longTermBudget();
        int s = settings == null ? 0 : settings.selfStoreBudgetTokens;
        if (s <= 0) s = 100000;
        return Math.max(1, (mm + s) / 3);
    }

    private String storeFor(String mainStore, boolean assistant) {
        if (!assistant) {
            return "memory";
        }
        if ("order".equals(mainStore) || "user".equals(mainStore)) return AssistantMemory.STORE_ORDER;
        if ("episode".equals(mainStore) || "memory".equals(mainStore)) return AssistantMemory.STORE_EPISODE;
        if ("judge".equals(mainStore)) return AssistantMemory.STORE_JUDGE;
        if ("self".equals(mainStore)) return AssistantMemory.STORE_SELF;
        return mainStore;
    }

    private String handleAllTool(String name, JSONObject args, boolean assistant) throws Exception {
        if (WebToolHandler.handles(name)) {
            return WebToolHandler.handle(webTools(), name, args);
        }
        if ("get_device_status".equals(name) || "flashlight".equals(name)
                || "open_app".equals(name) || "make_call".equals(name)) {
            return handleSystemTool(name, args);
        }
        if ("read_photos".equals(name) || "set_volume".equals(name) || "set_brightness".equals(name)
                || "set_dnd".equals(name) || "set_alarm".equals(name) || "list_apps".equals(name)
                || "read_sms".equals(name) || "list_contacts".equals(name) || "read_calendar".equals(name)
                || "add_calendar_event".equals(name)
                || "get_system_info".equals(name)) {
            return handlePhoneTool(name, args);
        }
        if ("accessibility".equals(name)) {
            return handleAccessibilityTool(args);
        }
        if ("tap_script".equals(name)) {
            return handleTapScriptTool(args);
        }
        if ("app_control".equals(name)) {
            return handleAppControlTool(args);
        }
        if (DSH_TOOL.equals(name)) {
            return handleDshTool(args);
        }
        if (FileManagerToolHandler.handles(name)) {
            return FileManagerToolHandler.handle(fileManagerTools(), args);
        }
        if ("create_task".equals(name) || "list_tasks".equals(name) || "manage_task".equals(name)) {
            return handleTaskTool(name, args);
        }
        if (DiaryToolHandler.handles(name)) {
            return DiaryToolHandler.handle(diaryTools(), args);
        }
        if (WebLinkToolHandler.handles(name)) {
            return WebLinkToolHandler.handle(webLinkTools(), args);
        }
        if ("schedule_self".equals(name)) {
            return AssistAutoRunner.runScheduleTool(this, args);
        }
        return handleMiscTool(name, args, assistant);
    }

    private TapRecorderOverlay tapRecorder;

    private String tapRecorderFlow = null;

    private String tapRecorderFlowDesc = null;

    private final java.util.List<Long> tapRecorderIds = new java.util.ArrayList<>();

    private static final long TAP_DELETE_CONFIRM_WAIT_MS = 90000;

    private boolean awaitTapDeleteConfirm(String title, String message) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            android.util.Log.w("VC_TAPSCRIPT", "awaitTapDeleteConfirm 在主线程上被调用，跳过");
            return false;
        }
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final boolean[] ok = new boolean[]{false};
        final android.app.Dialog[] holder = new android.app.Dialog[1];
        runOnUiThread(() -> {
            try {
                if (isFinishing() || isDestroyed()) { latch.countDown(); return; }
                holder[0] = buildStyledConfirm(title, message, "删除", true,
                        () -> { ok[0] = true; latch.countDown(); },
                        latch::countDown);
            } catch (Throwable t) {
                android.util.Log.w("VC_TAPSCRIPT", "确认框弹不出来: " + t);
                latch.countDown();
            }
        });
        boolean decided = false;
        try {
            decided = latch.await(TAP_DELETE_CONFIRM_WAIT_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
        if (!decided) {
            runOnUiThread(() -> {
                try { if (holder[0] != null) holder[0].dismiss(); } catch (Throwable ignored) { }
            });
        }
        return ok[0];
    }

    private String handleTapScriptTool(JSONObject args) throws Exception {
        String action = args.optString("action", "").trim();
        if (TapScriptToolHandler.handles(action)) {
            return TapScriptToolHandler.handle(tapScriptTools(), args);
        }
        switch (action) {
            case "start_recording":
                return startTapRecording();
            case "stop_recording":
                return stopTapRecording(true);
            default:
                return toolErr("未知 action：" + action);
        }
    }

    private String startTapRecording() throws Exception {
        if (tapRecorder != null) {
            return toolOk(com.linyuan.app.tools.TapRecordingNotes
                    .alreadyRecording(tapRecorder.count()));
        }
        final boolean axOk = AssistantAccessibilityService.isEnabled();
        final String flow = "flow-" + System.currentTimeMillis();
        final OverlayAttach attach = attachTapRecorderOverlay(flow);
        if (attach.error != null) return toolErr("录制层打开失败：" + attach.error);
        if (!attach.attached) return toolErr("录制层打开失败（界面还没准备好）");
        String note = com.linyuan.app.tools.TapRecordingNotes.startRecordingNote(axOk);
        return new JSONObject().put("ok", true)
                .put("mode", attach.mode)
                .put("accessibility_ready", axOk)
                .put("note", note)
                .put("flow", flow).toString();
    }

    private static final class OverlayAttach {
        final boolean attached;
        final String mode;
        final String error;

        OverlayAttach(boolean attached, String mode, String error) {
            this.attached = attached;
            this.mode = mode;
            this.error = error;
        }
    }

    private OverlayAttach attachTapRecorderOverlay(String flow) throws InterruptedException {
        final String[] err = new String[]{null};
        final boolean[] overlayUsed = new boolean[]{false};
        runOnUiThread(() -> {
            try {
                tapRecorderFlow = flow;
                tapRecorderFlowDesc = null;
                tapRecorderIds.clear();
                TapRecorderOverlay.Listener lis = createTapRecorderListener(flow);
                TapRecorderOverlay ov = TapRecorderOverlay.attachOverlay(MainActivity.this, "任意界面", lis);
                if (ov != null) {
                    overlayUsed[0] = true;
                } else {
                    ov = TapRecorderOverlay.attach(MainActivity.this, "本应用", lis);
                }
                tapRecorder = ov;
                if (ov == null) err[0] = "没能挂上录制层";
            } catch (Throwable t) {
                err[0] = String.valueOf(t.getMessage());
            }
        });

        for (int i = 0; i < 40 && tapRecorder == null && err[0] == null; i++) {
            Thread.sleep(50);
        }
        if (err[0] != null) return new OverlayAttach(false, null, err[0]);
        if (tapRecorder == null) return new OverlayAttach(false, null, null);
        return new OverlayAttach(true, overlayUsed[0] ? "system_overlay" : "in_app", null);
    }

    private TapRecorderOverlay.Listener createTapRecorderListener(String flow) {
        return new TapRecorderListener(flow);
    }

    private final class TapRecorderListener implements TapRecorderOverlay.Listener {
        private final String flow;

        private TapRecorderListener(String flow) {
            this.flow = flow;
        }

        @Override
            public void onTapRecorded(int index, double xPercent, double yPercent) {

                String pkgNow = currentForegroundPackage();
                String actNow = currentForegroundActivity();
                String label = pkgNow.isEmpty()
                        ? "点位 " + (index + 1)
                        : PhoneAwareness.appLabel(MainActivity.this, pkgNow) + " 点位 " + (index + 1);
                long id = db.insertTapScript(
                        label, pkgNow, actNow, screenTextSnapshot(),
                        xPercent, yPercent, index, flow, null);

                tapRecorderIds.add(id);
                android.util.Log.i("VC_TAPSCRIPT",
                        "recorded #" + (index + 1) + " " + xPercent + "%," + yPercent
                                + "% pkg=" + pkgNow + " id=" + id);
            }

            @Override
            public void onTapMoved(int index, double xPercent, double yPercent) {

                if (index < 0 || index >= tapRecorderIds.size()) return;
                long id = tapRecorderIds.get(index);
                db.updateTapScriptPos(id, xPercent, yPercent);
                android.util.Log.i("VC_TAPSCRIPT",
                        "moved #" + (index + 1) + " -> " + xPercent + "%," + yPercent + "% id=" + id);
            }

            @Override
            public void onTapDeleted(int index) {

                if (index < 0 || index >= tapRecorderIds.size()) return;
                long id = tapRecorderIds.remove(index);
                db.deleteTapScript(id);
                android.util.Log.i("VC_TAPSCRIPT", "deleted #" + (index + 1) + " id=" + id);
            }

            @Override
            public void onClearRequested() {

                showStyledConfirm("清空重录？",
                        "会删掉这次已录的全部 " + tapRecorderIds.size()
                                + " 个点位，然后从第 1 个重新开始。\n\n"
                                + "删掉后无法恢复；只想退掉最后几个点位的话，用「撤销」。",
                        "清空重录", true, () -> {

                            stopTapRecordingFlow("用户按了「清空重录」并确认");

                            TapRecorderOverlay rec = tapRecorder;
                            if (rec != null) rec.clearAll();
                        });
            }

            @Override
            public void onFinish() {
                stopTapRecording(true);
            }
    }

    private TapScriptToolHandler.Host tapScriptTools() {
        return new TapScriptToolHandler.Host() {
            public AppDatabase db() { return MainActivity.this.db; }

            public boolean accessibilityEnabled() { return AssistantAccessibilityService.isEnabled(); }

            public boolean tap(float xPercent, float yPercent) {
                return AssistantAccessibilityService.tap(xPercent, yPercent);
            }

            public String foregroundPackage() { return currentForegroundPackage(); }

            public String screenTextSnapshot() { return screenTextSnapshot(); }

            public String appLabel(String pkg) { return PhoneAwareness.appLabel(MainActivity.this, pkg); }

            public boolean recording() { return tapRecorder != null; }

            public boolean confirmDelete(String title, String message) {
                return awaitTapDeleteConfirm(title, message);
            }
        };
    }

    private String stopTapRecording(boolean fromUi) {
        final int[] n = {0};
        final String[] flow = {tapRecorderFlow};
        final TapRecorderOverlay rec = tapRecorder;
        tapRecorder = null;
        tapRecorderFlow = null;
        tapRecorderIds.clear();
        if (rec == null) {
            return fromUi ? "录制已结束" : new JSONObject().quote("还没有在录制");
        }
        runOnUiThread(() -> {
            n[0] = rec.count();
            rec.detachAny();
        });

        for (int i = 0; i < 20 && rec.getParent() != null; i++) {
            try { Thread.sleep(50); } catch (InterruptedException ignored) { }
        }
        if (fromUi) {
            final int cnt = n[0];
            runOnUiThread(() -> toast("录制结束：记了 " + cnt + " 个点"));
            return null;
        }
        try {
            return new JSONObject().put("ok", true)
                    .put("recorded", n[0])
                    .put("flow", flow[0] == null ? "" : flow[0])
                    .put("note", com.linyuan.app.tools.TapRecordingNotes.stopRecordingNote(n[0])).toString();
        } catch (Exception e) {
            return "{\"ok\":true,\"recorded\":" + n[0] + "}";
        }
    }

    private void stopTapRecordingFlow(String reason) {
        final String flow = tapRecorderFlow;
        final int n = tapRecorderIds.size();
        tapRecorderIds.clear();
        if (flow != null && !flow.isEmpty()) db.deleteTapScriptFlow(flow);
        android.util.Log.i("VC_TAPSCRIPT", "clear flow=" + flow + " 删了 " + n + " 个点 —— " + reason);
    }

    private String currentForegroundPackage() {
        try {
            String pkg = AssistantAccessibilityService.foregroundPackage();
            if (pkg != null && !pkg.trim().isEmpty()) return pkg.trim();
        } catch (Throwable ignored) { }
        return "";
    }

    private String currentForegroundActivity() {
        try {
            return AssistantAccessibilityService.foregroundActivity();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private String screenTextSnapshot() {
        try {
            String t = AssistantAccessibilityService.getScreenText();
            if (t == null) return "";
            t = t.replace("\n", " ").trim();
            return t.length() > 120 ? t.substring(0, 120) : t;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private FileManagerToolHandler.Host fileManagerTools() {
        return new FileManagerToolHandler.Host() {
            public boolean hasAllFilesAccess() {
                return Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
            }

            public File storageRoot() { return Environment.getExternalStorageDirectory(); }
        };
    }

    private String handleAppControlTool(JSONObject args) throws Exception {
        return AppControlToolHandler.handle(appControlTools(), args);
    }

    private AppControlToolHandler.Host appControlTools() {
        return new AppControlToolHandler.Host() {
            public android.content.Context context() { return MainActivity.this; }

            public com.linyuan.app.core.AppSettings settings() { return settings; }

            public void runOnUi(Runnable r) { runOnUiThread(r); }

            public void startCallIfIdle() {
                runOnUiThread(() -> {
                    if (!callSession().isActive()) callSession().toggle();
                });
            }

            public void endCallIfActive() {
                runOnUiThread(() -> {
                    if (callSession().isActive()) callSession().toggle();
                });
            }

            public void newChat() { runOnUiThread(MainActivity.this::startNewChat); }

            public void switchTab(int tab) {
                runOnUiThread(() -> MainActivity.this.switchTab(tab));
            }

            public void showHistory() {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    showHistoryPanel();
                });
            }

            public String maskKey(String key) { return MainActivity.this.maskKey(key); }

            public boolean applySetting(String key, String value) {
                return applySettingByKey(key, value);
            }
        };
    }

    private enum SettingApply { DONE, REJECT, UNKNOWN }

    private boolean applySettingByKey(String key, String value) {
        String k = key.trim().toLowerCase();
        String v = value == null ? "" : value.trim();
        try {
            android.content.SharedPreferences.Editor ed = getSharedPreferences(PREFS, MODE_PRIVATE).edit();
            SettingApply r = applyChatSetting(k, v, ed);
            if (r == SettingApply.UNKNOWN) r = applyMemorySetting(k, v, ed);
            if (r == SettingApply.UNKNOWN) r = applySearchSetting(k, v, ed);
            if (r == SettingApply.UNKNOWN) r = applyMediaSetting(k, v, ed);
            if (r == SettingApply.UNKNOWN) r = applyOtherSetting(k, v, ed);
            if (r != SettingApply.DONE) return false;
            ed.apply();
            syncSettingsControls(k);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private SettingApply applyChatSetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "api_key":
                if (v.contains("****")) return SettingApply.REJECT;
                settings.apiKey = v; settings.chatApiKey = v;
                ed.putString("apiKey", v).putString("chatApiKey", v);
                return SettingApply.DONE;
            case "model":
                settings.model = v; settings.chatModel = v;
                ed.putString("model", v).putString("chatModel", v);
                return SettingApply.DONE;
            case "base_url":
                settings.baseUrl = v; settings.chatBaseUrl = v;
                ed.putString("baseUrl", v).putString("chatBaseUrl", v);
                return SettingApply.DONE;
            case "system_prompt":
                settings.systemPrompt = v; ed.putString("systemPrompt", v); return SettingApply.DONE;
            case "max_tokens":
                settings.maxTokens = v; ed.putString("maxTokens", v); return SettingApply.DONE;
            case "temperature":
                settings.temperature = v; ed.putString("temperature", v); return SettingApply.DONE;
            case "top_p":
                settings.topP = v; ed.putString("topP", v); return SettingApply.DONE;
            case "thinking":
                settings.enableThinking = parseBool(v); ed.putBoolean("enableThinking", settings.enableThinking); return SettingApply.DONE;
            case "deep_thinking":
                settings.enableDeepThinking = parseBool(v); ed.putBoolean("enableDeepThinking", settings.enableDeepThinking); return SettingApply.DONE;
            case "voice_rate":
                settings.rate = v; ed.putString("rate", v); return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    private SettingApply applyMemorySetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "memory_enabled":
                settings.memoryEnabled = parseBool(v); ed.putBoolean("memoryEnabled", settings.memoryEnabled); return SettingApply.DONE;
            case "memory_tools":
                settings.useMemoryTools = parseBool(v); ed.putBoolean("useMemoryTools", settings.useMemoryTools); return SettingApply.DONE;
            case "embedding_base_url": settings.embeddingBaseUrl = v; ed.putString("embeddingBaseUrl", v); return SettingApply.DONE;
            case "embedding_model": settings.embeddingModel = v; ed.putString("embeddingModel", v); return SettingApply.DONE;
            case "embedding_api_key":
                if (v.contains("****")) return SettingApply.REJECT;
                settings.embeddingApiKey = v; ed.putString("embeddingApiKey", v); return SettingApply.DONE;
            case "embedding_enabled": settings.memoryUseVector = parseBool(v);
                ed.putBoolean("memoryUseVector", settings.memoryUseVector);
                return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    private SettingApply applySearchSetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "web_search":
                settings.webSearchEnabled = parseBool(v); ed.putBoolean("webSearchEnabled", settings.webSearchEnabled); return SettingApply.DONE;
            case "search_base_url":
                settings.searchBaseUrl = v; ed.putString("searchBaseUrl", v);
                try { AiClient.refreshSearchPool(settings); } catch (Throwable ignored) { }
                return SettingApply.DONE;
            case "search_api_key":
                if (v.contains("****")) return SettingApply.REJECT;
                settings.searchApiKey = v; ed.putString("searchApiKey", v); return SettingApply.DONE;
            case "search_key_pool":
                settings.searchKeyPool = v; ed.putString("searchKeyPool", v);
                try { AiClient.refreshSearchPool(settings); } catch (Throwable ignored) { }
                return SettingApply.DONE;
            case "search_count": settings.searchCount = (int) parseNum(v, settings.searchCount);
                ed.putInt("searchCount", settings.searchCount); return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    private SettingApply applyMediaSetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "image_base_url":
                settings.imageGenBaseUrl = v; ed.putString("imageGenBaseUrl", v);
                try { ImageGen.refreshPool(settings); } catch (Throwable ignored) { }
                return SettingApply.DONE;
            case "image_model":
                if (!ImageGen.MODEL_FAST.equals(v) && !ImageGen.MODEL_PRO.equals(v)) return SettingApply.REJECT;
                settings.imageGenModel = v; ed.putString("imageGenModel", v); return SettingApply.DONE;
            case "image_key_pool":
                settings.imageGenKeyPool = v; ed.putString("imageGenKeyPool", v);
                try { ImageGen.refreshPool(settings); } catch (Throwable ignored) { }
                return SettingApply.DONE;
            case "image_concurrency": settings.imageGenConcurrency = (int) parseNum(v, settings.imageGenConcurrency);
                ed.putInt("imageGenConcurrency", settings.imageGenConcurrency); return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    private SettingApply applyOtherSetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "amap_api_key":
                if (v.contains("****")) return SettingApply.REJECT;
                settings.amapApiKey = v; ed.putString("amapApiKey", v); return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    private void syncSettingsControls(String k) {
        runOnUiThread(() -> {
            try {
                switch (k) {
                    case "api_key": case "model": case "base_url": break;
                    case "system_prompt": if (settingsSystemPrompt != null) settingsSystemPrompt.setText(settings.systemPrompt); break;
                    case "max_tokens": if (settingsMaxTokens != null) settingsMaxTokens.setText(settings.maxTokens); break;
                    case "temperature": if (settingsTemperature != null) settingsTemperature.setText(settings.temperature); break;
                    case "top_p": if (settingsTopP != null) settingsTopP.setText(settings.topP); break;
                    case "thinking": if (settingsThinkingSwitch != null) settingsThinkingSwitch.setChecked(settings.enableThinking); break;
                    case "memory_enabled": if (settingsMemoryEnabledSwitch != null) settingsMemoryEnabledSwitch.setChecked(settings.memoryEnabled); break;
                    case "memory_tools": if (settingsUseMemoryToolsSwitch != null) settingsUseMemoryToolsSwitch.setChecked(settings.useMemoryTools); break;
                    case "web_search": if (settingsWebSearchSwitch != null) settingsWebSearchSwitch.setChecked(settings.webSearchEnabled); break;
                    case "voice_rate": if (settingsRate != null) settingsRate.setText(settings.rate); break;
                    default: break;
                }
            } catch (Exception ignored) { }
        });
    }

    private void hideBasicFeatureSettings() {
        try {

            hideNode(R.id.settingsWebSearchSwitch);
            hideNode(R.id.settingsMemoryUseVectorSwitch);

            hideSection(R.id.collapseContent_switch, "搜索 API 地址（可选）", "🌀 后台运行");

            android.util.Log.i("VC_SETTINGS", "基础功能设置已整段隐藏");
        } catch (Throwable t) {
            android.util.Log.w("VC_SETTINGS", "隐藏基础功能设置失败: " + t.getMessage());
        }
    }

    private void hideNode(int viewId) {
        View v = findViewById(viewId);
        if (v != null) hideTree(v);
    }

    private void hideSection(int containerId, String startTitle, String endTitle) {
        View c = findViewById(containerId);
        if (!(c instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup g = (android.view.ViewGroup) c;
        int start = -1, end = g.getChildCount();
        for (int i = 0; i < g.getChildCount(); i++) {
            String t = childText(g.getChildAt(i));
            if (start < 0 && t.startsWith(startTitle)) { start = i; continue; }
            if (start >= 0 && !endTitle.isEmpty() && t.startsWith(endTitle)) { end = i; break; }
        }
        if (start < 0) {
            android.util.Log.w("VC_SETTINGS", "找不到段标题：" + startTitle);
            return;
        }

        for (int i = start; i < end; i++) {
            hideTree(g.getChildAt(i));
        }
        android.util.Log.i("VC_SETTINGS", "隐藏段 [" + startTitle + "] 子节点 " + start + "~" + (end - 1));
    }

    private void hideTree(View v) {
        if (v == null) return;
        v.setVisibility(View.GONE);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                hideTree(g.getChildAt(i));
            }
        }
    }

    private String childText(View v) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            return t == null ? "" : t.toString();
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                CharSequence t = null;
                View ch = g.getChildAt(i);
                if (ch instanceof TextView) t = ((TextView) ch).getText();
                if (t != null && t.length() > 0) return t.toString();
            }
        }
        return "";
    }

    private int indexOfChild(android.view.ViewGroup p, View child) {
        for (int i = 0; i < p.getChildCount(); i++) {
            if (p.getChildAt(i) == child) return i;
        }
        return -1;
    }

    private boolean parseBool(String v) {
        return "true".equalsIgnoreCase(v) || "1".equals(v) || "开".equals(v) || "是".equals(v);
    }

    private long parseNum(String v, long fallback) {
        try {
            return Long.parseLong(v.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private String maskKey(String key) {
        if (key == null || key.isEmpty()) return "";
        if (key.length() <= 10) return "****";
        return key.substring(0, 6) + "****" + key.substring(key.length() - 4);
    }

    private String handleAccessibilityTool(JSONObject args) throws Exception {
        return AccessibilityToolHandler.handle(accessibilityTools(), args);
    }

    private AccessibilityToolHandler.Host accessibilityTools() {
        return new AccessibilityToolHandler.Host() {
            public android.content.Context context() { return MainActivity.this; }

            public boolean imeTypingEnabled() { return settings.imeTypingEnabled; }

            public boolean imeInstalled() { return LinYuanImeService.isEnabledInSystem(MainActivity.this); }

            public String typeViaIme(String input, int speed, boolean send) {
                return typeViaImeChannel(input, speed, send);
            }
        };
    }

    private String typeViaImeChannel(final String input, final int speed) {
        return typeViaImeChannel(input, speed, false);
    }

    private String typeViaImeChannel(final String input, final int speed, final boolean wantSend) {
        return ImeTypingChannel.type(this, settings, input, speed, wantSend);
    }

    private String handleSystemTool(String name, JSONObject args) throws Exception {
        return SystemToolHandler.handle(systemTools(), name, args);
    }

    private SystemToolHandler.Host systemTools() {
        return new SystemToolHandler.Host() {
            public android.content.Context context() { return MainActivity.this; }

            public boolean hasPermission(String permission) {
                return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
            }

            public String openApp(String app) throws Exception { return openAppByName(app); }

            public String lookupContact(String name) { return lookupContactNumber(name); }

            public void runOnUi(Runnable r) { runOnUiThread(r); }

            public void placeCall(String number) { MainActivity.this.placeCall(number); }
        };
    }

    private String handlePhoneTool(String name, JSONObject args) throws Exception {
        return PhoneToolHandler.handle(phoneTools(), name, args);
    }

    private PhoneToolHandler.Host phoneTools() {
        return new PhoneToolHandler.Host() {
            public android.content.Context context() { return MainActivity.this; }

            public boolean hasPermission(String permission) {
                return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
            }

            public void runOnUi(Runnable r) { runOnUiThread(r); }

            public void applyAppBrightness(float value) {
                try {
                    android.view.Window win = getWindow();
                    android.view.WindowManager.LayoutParams lp = win.getAttributes();
                    lp.screenBrightness = value;
                    win.setAttributes(lp);
                } catch (Exception ignored) { }
            }

            public long defaultCalendarId() { return MainActivity.this.getDefaultCalendarId(); }
        };
    }

    private String openAppByName(String app) throws Exception {
        final String pkg = resolveAppPackage(app);
        if (pkg == null) {
            if (lastAmbiguousApps != null) {
                // 有多个都叫这个名（拼多多 / 拼多多商家版）：不猜，让模型报完整名或包名
                return toolErr("「" + app + "」匹配到多个应用：" + lastAmbiguousApps
                        + "。请用**完整名字**或**包名**再调一次 open_app，别用简称。");
            }
            return toolErr("没找到应用「" + app + "」，可以先调 list_apps 看完整名字，或直接给包名");
        }
        runOnUiThread(() -> {
            try {
                Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch == null) launch = new Intent(Intent.ACTION_MAIN);
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
            } catch (Exception e) {
                toast("打开应用失败：" + e.getMessage());
            }
        });
        return toolOk("正在打开 " + app);
    }

    /** 匹配不唯一时的说明（给模型看，让它改用完整名或包名）。null = 能唯一定位。 */
    private String lastAmbiguousApps = null;

    private String resolveAppPackage(String app) {
        AppNameResolver.Result r = AppNameResolver.resolve(this::installedAppsForResolver, app);
        lastAmbiguousApps = r.ambiguous;
        return r.pkg;
    }

    private java.util.List<String[]> installedAppsForResolver() {
        java.util.List<String[]> list = new java.util.ArrayList<>();
        try {
            Intent mainIntent = new Intent(Intent.ACTION_MAIN, null)
                    .addCategory(Intent.CATEGORY_LAUNCHER);
            java.util.List<android.content.pm.ResolveInfo> infos =
                    getPackageManager().queryIntentActivities(mainIntent, 0);
            for (android.content.pm.ResolveInfo info : infos) {
                list.add(new String[]{
                        info.loadLabel(getPackageManager()).toString(),
                        info.activityInfo.packageName});
            }
        } catch (Exception ignored) {}
        return list;
    }

    private String lookupContactNumber(String name) {
        Cursor cursor = null;
        try {
            android.net.Uri uri = android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
            String[] projection = {
                    android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER
            };
            cursor = getContentResolver().query(uri, projection, null, null, null);
            if (cursor == null) return null;
            String best = null;
            while (cursor.moveToNext()) {
                String n = cursor.getString(0);
                String num = cursor.getString(1);
                if (num == null) continue;
                if (n != null && n.equals(name)) return num.trim();
                if (best == null && n != null && n.contains(name)) best = num.trim();
            }
            return best;
        } catch (Exception e) {
            return null;
        } finally {

            if (cursor != null) try { cursor.close(); } catch (Exception ignored) {}
        }
    }

    private void placeCall(String number) {
        try {
            Intent intent;
            if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                intent = new Intent(Intent.ACTION_CALL, android.net.Uri.parse("tel:" + number));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            } else {
                toast("未授予直接拨号权限，已打开拨号盘，请手动按拨打");
                intent = new Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + number));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            startActivity(intent);
        } catch (Exception e) {
            toast("拨号失败：" + e.getMessage());
        }
    }

    public String handleWebToolPublic(String name, JSONObject args) throws Exception {
        return WebToolHandler.handle(webTools(), name, args);
    }

    private WebToolHandler.Host webTools() {
        return new WebToolHandler.Host() {
            public JSONArray searchWeb(String query, String freshness) throws Exception {
                return AiClient.searchWebPublic(settings, query, freshness);
            }

            public String fetchUrl(String url, int offset, int maxChars) throws Exception {
                return AiClient.fetchUrlText(settings, url, offset, maxChars);
            }

            public String nowText() { return AiClient.nowText(); }
        };
    }

    private String handleTaskTool(String name, JSONObject args) throws Exception {
        return TaskToolHandler.handle(taskTools(), name, args);
    }

    private TaskToolHandler.Host taskTools() {
        return new TaskToolHandler.Host() {
            public AppDatabase db() { return db; }

            public long currentConversationId() { return currentConversationId; }

            public android.content.Context context() { return MainActivity.this; }
        };
    }

    private long getDefaultCalendarId() {
        try {
            Cursor c = getContentResolver().query(
                    android.provider.CalendarContract.Calendars.CONTENT_URI,
                    new String[]{android.provider.CalendarContract.Calendars._ID,
                            android.provider.CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL},
                    null, null, null);
            if (c != null) {
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    int access = c.getInt(1);
                    if (access >= android.provider.CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) {
                        c.close();
                        return id;
                    }
                }
                c.close();
            }
        } catch (Exception ignored) { }
        return 1L;
    }

    private String handleMiscTool(String name, JSONObject args) throws Exception {
        return handleMiscTool(name, args, false);
    }

    private BrowserToolHandler.Host browserTools() {
        return new BrowserToolHandler.Host() {
            public BrowserPanel browserPanel() {
                if (browserPanel == null) browserPanel = new BrowserPanel(MainActivity.this);
                return browserPanel;
            }

            public BrowserPanel existingBrowserPanel() { return browserPanel; }

            public void onBrowserOpened() { primeBrowserIsland(); }
        };
    }

    private IntentToolHandler.Host intentTools() {
        return new IntentToolHandler.Host() {
            public android.content.Context context() { return MainActivity.this; }

            public boolean canSendSmsDirectly() {
                return checkSelfPermission("android.permission.SEND_SMS") == PackageManager.PERMISSION_GRANTED;
            }
        };
    }

    private MapToolHandler.Host mapTools() {
        return new MapToolHandler.Host() {
            public AmapMapPanel panel() { return amapPanel(); }

            public AmapMapPanel existingPanel() { return mapPanel; }

            public String waitHolder(String[] holder, long timeoutMs) {
                return MainActivity.this.waitHolder(holder, timeoutMs);
            }

            public double[] resolvePlace(String place) { return MainActivity.this.resolvePlace(place); }
        };
    }

    private MemoryToolHandler.Host memoryTools() {
        return new MemoryToolHandler.Host() {
            public AppDatabase db() { return db; }

            public void onMemoryChanged() { runOnUiThread(MainActivity.this::loadMemoryUi); }
        };
    }

    private GroupReadToolHandler.Host groupReadTools() {
        return new GroupReadToolHandler.Host() {
            public AppDatabase db() { return db; }
        };
    }

    private DocumentToolHandler.Host documentTools() {
        return new DocumentToolHandler.Host() {
            public AppDatabase db() { return db; }
        };
    }

    private PhoneQueryToolHandler.Host phoneQueryTools() {
        return new PhoneQueryToolHandler.Host() {
            public Context context() { return MainActivity.this; }

            public AppDatabase db() { return db; }
        };
    }

    private HistoryToolHandler.Host historyTools(final boolean assistant) {
        return new HistoryToolHandler.Host() {
            public Context context() { return MainActivity.this; }

            public AppDatabase db() { return db; }

            public boolean assistant() { return assistant; }

            public int searchLimit() { return settings.memorySearchLimit; }

            public void rememberSearch(String snapshot) { lastSearchSessionResults = snapshot; }
        };
    }

    private String handleMiscTool(String name, JSONObject args, boolean assistant) throws Exception {
        String delegated = handleDelegatedTool(name, args, assistant);
        if (delegated != null) return delegated;

        if ("save_document".equals(name)) {
            return DocumentToolHandler.handle(documentTools(), args);
        }

        String memory = handleMemoryMiscTool(name, args, assistant);
        if (memory != null) return memory;

        // 感知树（用户 2026-10-13 要求）：手机档案树。两侧都用全套。
        if ("perception".equals(name)) {
            return PerceptionStore.handleTool(db, args);
        }
        return toolErr("未知工具");
    }

    /** 六组执行器各自认领自己的工具名；不归它们管返回 null。 */
    private String handleDelegatedTool(String name, JSONObject args, boolean assistant) throws Exception {
        if (IntentToolHandler.handles(name)) {
            return IntentToolHandler.handle(intentTools(), name, args);
        }

        if (BrowserToolHandler.handles(name)) {
            return BrowserToolHandler.handle(browserTools(), name, args);
        }

        if (MapToolHandler.handles(name)) {
            return MapToolHandler.handle(mapTools(), name, args);
        }

        if (PhoneQueryToolHandler.handles(name)) {
            return PhoneQueryToolHandler.handle(phoneQueryTools(), name, args);
        }

        if (HistoryToolHandler.handles(name)) {
            return HistoryToolHandler.handle(historyTools(assistant), name, args);
        }

        if (GroupReadToolHandler.handles(name)) {
            return GroupReadToolHandler.handle(groupReadTools(), name, args);
        }
        return null;
    }

    /** 记忆类工具：写/改/删、助手笔记、只读记忆库；不归这里管返回 null。 */
    private String handleMemoryMiscTool(String name, JSONObject args, boolean assistant) throws Exception {
        if ("manage_memory".equals(name)) {

            // 2026-10-13 用户要求：主对话恢复这个工具——查看/修改/删除随时可用，新增只在用户
            // 点名要求时用（由工具描述与提示词约束，不靠"不给工具"）。通话中的旧禁令也一并去掉：
            // 整理模型只读聊天记录、看不到当场从屏幕读到的内容，而用户会当场说"帮我存下这个号码"；
            // 且写库现在是纯本地插入，不再有额外的模型调用。
            // 不能走 storeFor(…, false)：它对非助手侧恒定返回 "memory"
            //（那是给注入用的语义），主对话侧由 MemoryPlans.manage 按 target 直接定 store。
            return MemoryToolHandler.manage(memoryTools(),
                    MemoryPlans.manage(assistant,
                            args.optString("target", ""),
                            args.optString("category", ""),
                            longTermBudget(), assistantPartitionBudget(),
                            settings.selfStoreBudgetTokens),
                    args);
        }

        if ("self_note".equals(name)) {

            // 同 manage_memory：只有助手侧有这本笔记，主对话清单里没有它。
            if (!assistant) {
                return toolErr("主对话没有这本笔记（self_note 只属于助手）。");
            }
            return MemoryToolHandler.manage(memoryTools(),
                    MemoryPlans.selfNote(args.optString("category", "").trim(),
                            settings.selfStoreBudgetTokens),
                    args);
        }

        // 记忆库只读查看（助手专属；用户 2026-10-13 定：助手能看用户侧记忆、不能改）。
        // 实现上只有"读"这一条路——没有任何写分支，只读保证不靠调用方自律。
        if ("read_memory_library".equals(name)) {
            if (!assistant) return toolErr("read_memory_library 只属于助手。");
            return MemoryToolHandler.readLibrary(memoryTools(), args);
        }
        return null;
    }

    private DiaryToolHandler.Host diaryTools() {
        return new DiaryToolHandler.Host() {
            public AppDatabase db() { return toolDb(); }
        };
    }

    private WebLinkToolHandler.Host webLinkTools() {
        return new WebLinkToolHandler.Host() {
            public AppDatabase db() { return toolDb(); }

            public void onWebLinksChanged() { renderPlusWebLinks(); }
        };
    }

    private AppDatabase toolDb() {
        if (db == null) db = new AppDatabase(this);
        return db;
    }

    private String toolErr(String msg) {
        try { return new JSONObject().put("success", false).put("error", msg).toString(); }
        catch (Exception e) { return "{\"success\":false}"; }
    }
    private String toolOk(String msg) {
        try { return new JSONObject().put("success", true).put("message", msg).toString(); }
        catch (Exception e) { return "{\"success\":true}"; }
    }

    @Override public double displayScore(AppDatabase.MemoryItem item) {
        return MemoryScoring.displayScore(item.importance, item.lastUsedAt, item.createdAt, item.useCount,
                settings.memoryTimeDecay, settings.memoryWeightImportance, settings.memoryWeightTime,
                System.currentTimeMillis());
    }

    private double scoreMemory(AppDatabase.MemoryItem item, float[] queryVec, double decay) {
        double vecScore = 0;
        if (queryVec != null && item.embedding != null) {
            float[] itemVec = EmbeddingClient.bytesToFloats(item.embedding);
            if (itemVec != null) {
                vecScore = EmbeddingClient.cosineSimilarity(queryVec, itemVec);
            }
        }
        return MemoryScoring.relevanceScore(item.importance, vecScore, item.lastUsedAt, item.createdAt,
                decay, settings.memoryWeightImportance, settings.memoryWeightVector,
                settings.memoryWeightTime, System.currentTimeMillis());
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
        if (!settings.memoryEnabled) return false;
        MemoryConsolidator.get(this, db).noteActivity(currentConversationId, settings);
        return false;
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
        if (!settings.memoryEnabled) return;
        MemoryConsolidator.get(this, db).noteActivity(currentConversationId, settings);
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

    private CallSession callSession() {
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

    private void renderAllMessages() {
        renderer().renderAllMessages();
    }

    /** 消息渲染集群见 ui/MessageListRenderer（第 344 轮外提）。 */

    LinearLayout buildInfoCard(String timeText, String tokenText) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(col(R.color.accentSoft));
        bg.setCornerRadius(dp(7));
        bg.setStroke(dp(1), fade(col(R.color.accent), 0x40));
        card.setBackground(bg);
        card.setPadding(dp(7), dp(2), dp(7), dp(2));

        TextView tv = new TextView(this);
        tv.setText(timeText);
        tv.setTextColor(col(R.color.accent));
        tv.setTextSize(10);
        card.addView(tv);

        if (tokenText == null) return card;

        View dot = new View(this);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(3), dp(3));
        dotLp.setMargins(dp(5), 0, dp(5), 0);
        android.graphics.drawable.GradientDrawable dotBg =
                new android.graphics.drawable.GradientDrawable();
        dotBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dotBg.setColor(fade(col(R.color.accent), 0x99));
        dot.setBackground(dotBg);
        dot.setLayoutParams(dotLp);
        card.addView(dot);

        TextView tok = new TextView(this);
        tok.setText(tokenText);
        tok.setTextColor(col(R.color.accent));
        tok.setTextSize(10);
        card.addView(tok);
        return card;
    }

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
                ? "未知模型" : item.model.trim();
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
                liveTranscript.setText("正在听…");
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
            @Override public void stopTts() { if (tts != null) tts.stop(); }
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

    private void scrollToBottom(ScrollView scrollView) {
        scrollToBottom(scrollView, false);
    }

    private void scrollToBottom(ScrollView scrollView, boolean force) {
        if (scrollView == null) return;
        scrollView.post(() -> {
            View child = scrollView.getChildAt(0);
            if (child == null) return;
            if (!force) {
                if (userScrolling) {
                    updateScrollArrow(scrollView);
                    return;
                }

                if (callSession().isActive()) {
                    boolean nearBottom = child.getHeight() - (scrollView.getScrollY() + scrollView.getHeight()) < dp(120);
                    if (!nearBottom) {
                        updateScrollArrow(scrollView);
                        return;
                    }
                }
            }
            scrollView.fullScroll(View.FOCUS_DOWN);
            updateScrollArrow(scrollView);
        });
    }

    private void createScrollDownArrow() {
        ViewGroup rootContent = (ViewGroup) findViewById(android.R.id.content);
        scrollDownArrow = new android.widget.FrameLayout(this);
        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(dp(44), dp(44));
        params.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;

        params.bottomMargin = dp(150);
        params.rightMargin = dp(14);
        scrollDownArrow.setLayoutParams(params);

        TextView icon = new TextView(this);
        icon.setText("↓");
        icon.setTextColor(col(R.color.onAccent));
        icon.setTextSize(20);
        icon.setTypeface(null, android.graphics.Typeface.BOLD);
        icon.setGravity(android.view.Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(col(R.color.accentBright));
        bg.setShape(GradientDrawable.OVAL);
        icon.setBackground(bg);
        icon.setElevation(dp(4));
        ((android.widget.FrameLayout) scrollDownArrow).addView(icon);

        scrollDownArrow.setOnClickListener(v -> {
            userScrolling = false;

            scrollToBottom(callScroll, true);
            scrollToBottom(messageScroll, true);
            if (scrollDownArrow != null) scrollDownArrow.setVisibility(View.GONE);
        });
        scrollDownArrow.setVisibility(View.GONE);
        rootContent.addView(scrollDownArrow);
    }

    private void updateScrollArrow(ScrollView scrollView) {
        if (scrollDownArrow == null || scrollView == null) return;
        if (inputPlusPanel != null && inputPlusPanel.getVisibility() == View.VISIBLE) {
            scrollDownArrow.setVisibility(View.GONE);
            return;
        }

        if (callPanel == null || callPanel.getVisibility() != View.VISIBLE
                || (settingsPanel != null && settingsPanel.getVisibility() == View.VISIBLE)
                || (groupChat != null && groupChat.isVisible())) {
            scrollDownArrow.setVisibility(View.GONE);
            return;
        }
        View child = scrollView.getChildAt(0);
        if (child == null) return;
        boolean nearBottom = child.getHeight() - (scrollView.getScrollY() + scrollView.getHeight()) < dp(120);
        scrollDownArrow.setVisibility(nearBottom ? View.GONE : View.VISIBLE);
    }

    private void attachScrollTouchListeners() {
        View.OnTouchListener touch = new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                    case MotionEvent.ACTION_MOVE:
                        userScrolling = true;
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:

                        userScrolling = true;
                        mainHandler.postDelayed(() -> {
                            userScrolling = false;
                            if (callSession().isActive()) {

                                View child = callScroll.getChildAt(0);
                                boolean nearBottom = child != null && (child.getHeight() - (callScroll.getScrollY() + callScroll.getHeight()) < dp(120));
                                if (nearBottom) {
                                    scrollToBottom(callScroll);
                                }
                            }
                        }, 1200);
                        break;
                }
                return false;
            }
        };
        if (callScroll != null) {
            callScroll.setOnTouchListener(touch);

            callScroll.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> updateScrollArrow(callScroll));
        }
        if (messageScroll != null) {
            messageScroll.setOnTouchListener(touch);
            messageScroll.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> updateScrollArrow(messageScroll));
        }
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
                    android.util.Log.i("VC_MEM", "已恢复被误归档的记忆 " + n + " 条");
                    runOnUiThread(() -> {
                        toast("已恢复 " + n + " 条被误归档的记忆");
                        loadMemoryUi();
                    });
                }
            } catch (Exception e) {
                android.util.Log.w("VC_MEM", "修复误归档失败: " + e.getMessage());
            }
        });
    }

    private void bumpSearchPerMinuteOnce() {
        final String FLAG = "search_per_minute_bump_v1";
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (sp.getBoolean(FLAG, false)) return;
        try {

            if (sp.contains("searchPerMinute") && sp.getInt("searchPerMinute", 0) == 6) {
                sp.edit().putInt("searchPerMinute", 30).apply();
                settings.searchPerMinute = 30;
                AiWebSearch.searchPerMinute = 30;
                android.util.Log.i("VC_SEARCH", "搜索每分钟上限由旧默认 6 抬到 30");
            }
            sp.edit().putBoolean(FLAG, true).apply();
        } catch (Exception e) {
            android.util.Log.w("VC_SEARCH", "抬升搜索每分钟上限失败: " + e.getMessage());
        }
    }

    private void enableGroupSearchOnce() {
        final String FLAG = "gm_search_enabled_v1";
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (sp.getBoolean(FLAG, false)) return;
        bgExecute(() -> {
            try {
                int n = db.enableSearchForAllMembers();
                sp.edit().putBoolean(FLAG, true).apply();
                if (n > 0) android.util.Log.i("VC_GM", "已为 " + n + " 个群聊角色打开联网");
            } catch (Exception e) {
                android.util.Log.w("VC_GM", "打开群聊联网失败: " + e.getMessage());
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
                if (n > 0) android.util.Log.i("VC_DB", "清理已删群聊的孤儿数据：" + n + " 行");
            } catch (Exception e) {
                android.util.Log.w("VC_DB", "清理孤儿数据失败: " + e.getMessage());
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
                android.util.Log.i("VC_MEM", "睡眠整理：归档 " + cands.size() + " 条");
            } catch (Exception e) {
                android.util.Log.w("VC_MEM", "睡眠整理失败: " + e.getMessage());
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

            showStyledConfirm("还没有配置服务商",
                    "去「设置 → 群聊 → 服务商管理」里加一个服务商（地址 + 密钥 + 模型列表），"
                            + "回来就能给每个任务单独选模型了。\n\n"
                            + "现在这个任务会继续使用全局的模型设置。",
                    "知道了", false, null);
            return;
        }
        final java.util.List<String> names = new java.util.ArrayList<>();
        final java.util.List<String> subs = new java.util.ArrayList<>();
        final java.util.List<AppDatabase.GmProvider> ordered = new java.util.ArrayList<>();
        buildProviderChoices(provs, names, subs, ordered);

        int cur = taskModelCurrentIndex(ordered, baseOut, modelOut);
        showStyledListPicker(null, "选择服务商",
                names.toArray(new String[0]), subs.toArray(new String[0]), cur,
                which -> handleProviderPicked(which, ordered, modelOut, baseOut, keyOut, onDone));
    }

    /** 服务商选择列表：首项「跟随全局设置」，其后每个服务商一行（地址 · 模型数）。 */
    private void buildProviderChoices(List<AppDatabase.GmProvider> provs, List<String> names,
                                      List<String> subs, List<AppDatabase.GmProvider> ordered) {
        names.add("跟随全局设置");
        subs.add("用设置页里那个全局模型（默认）");
        ordered.add(null);
        for (AppDatabase.GmProvider p : provs) {
            names.add(p.name == null || p.name.isEmpty() ? ("服务商 " + p.id) : p.name);
            int n = p.modelList().size();
            subs.add((p.baseUrl == null ? "" : p.baseUrl) + "　·　" + n + " 个模型");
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
                        toast("这个服务商还没有填模型列表，先去「服务商管理」里补上");
                        return;
                    }

                    int mcur = models.indexOf(modelOut[0]);
                    showStyledListPicker(null, "选择模型（" + p.name + "）",
                            models.toArray(new String[0]), new String[models.size()], Math.max(0, mcur),
                            mi -> {
                                modelOut[0] = models.get(mi);
                                baseOut[0] = p.baseUrl == null ? "" : p.baseUrl;
                                keyOut[0] = p.apiKey == null ? "" : p.apiKey;
                                onDone.run();
                                toast("这个任务将使用：" + modelOut[0]);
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
        return "（读取失败，可在电脑上执行 apksigner verify --print-certs 查看）";
    }

    /** 读输入框里的文字（按钮显示模型名用）。 */
    private static String textOf(EditText et) {
        return et == null ? "" : et.getText().toString().trim();
    }

    /** 把「选择模型」按钮的文字设成当前模型名；空的时候显示「选择模型」。 */
    private void bindModelButton(final Button btn, String modelName) {
        if (btn == null) return;
        // Android Button 默认 textAllCaps：模型名这类标识符必须显式关掉，否则显示成大写。
        btn.setAllCaps(false);
        btn.setText(isBlank(modelName) ? "选择模型  ▾" : modelName.trim() + "  ▾");
    }

    /** 选完模型后，把五个按钮的文字统一刷新。 */
    private void refreshModelButtons() {
        bindModelButton(findViewById(R.id.pickEmbeddingProviderButton), textOf(settingsEmbeddingModel));
        bindModelButton(findViewById(R.id.pickVisionProviderButton), textOf(settingsVisionModel));
        bindModelButton(findViewById(R.id.pickPersonaProviderButton), settings.personaModel);
        bindModelButton(findViewById(R.id.pickCompactProviderButton), settings.compactModel);
        bindModelButton(findViewById(R.id.pickMemoryProviderButton), settings.memoryModel);
    }

    private void pickProviderThenModel(final EditText baseUrlEt, final EditText apiKeyEt, final EditText modelEt) {
        pickProviderThenModel(baseUrlEt, apiKeyEt, modelEt, null);
    }

    /**
     * 同上；apiKeyEt 为 null 时（2026-10-14 起三个辅助模型区块不再显示 API 密钥框）
     * 把服务商自带的密钥交给 keySink，避免落到"回退主对话密钥"的错误路径。
     */
    private void pickProviderThenModel(final EditText baseUrlEt, final EditText apiKeyEt, final EditText modelEt,
                                       final java.util.function.Consumer<String> keySink) {
        final List<AppDatabase.GmProvider> providers = db.listGmProviders();
        if (providers.isEmpty()) {
            showStyledConfirm("还没有服务商",
                    "服务商 = 请求地址 + 一组模型。\n先到「设置 → 🏢 服务商（全局）」里添加，"
                            + "之后所有需要填模型的地方都能直接选。\n\n现在去添加吗？",
                    "去添加", false, () -> {
                        if (groupChat != null) groupChat.showProviderManagerDialog();
                    });
            return;
        }
        final java.util.List<ProviderPickerPlans.Choice> choices = new java.util.ArrayList<>();
        for (AppDatabase.GmProvider p : providers) {
            choices.add(new ProviderPickerPlans.Choice(p.name, p.baseUrl, p.apiKey, p.modelList()));
        }
        ProviderPicker.pickIntoFields(pickerHost(), choices, baseUrlEt, apiKeyEt, modelEt, keySink,
                "该服务商还没有模型，请到「服务商（全局）」里一键获取");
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

    private void switchTab(int tab) {

        try { PhoneAwareness.noteInAppStep(this, tab == 1 ? "设置页" : "对话页"); } catch (Throwable ignored) { }

        if (tab == currentTab) {
            if (tab == 0 && callPanel.getVisibility() == View.VISIBLE) return;
            if (tab == 1 && settingsPanel.getVisibility() == View.VISIBLE) return;
        }
        currentTab = tab;        hideImagePickerPopup();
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
        if (settingsBackTitle != null) settingsBackTitle.setText("设置");

        if (headerActions != null) {
            headerActions.setVisibility(tab == 0 || callSession().isActive() ? View.VISIBLE : View.GONE);
        }
        if (headerTitle != null) {
            headerTitle.setText(tab == 0 ? "lin渊" : "设置");

            headerTitle.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
            if (statusText != null && tab != 0) statusText.setVisibility(View.GONE);
        }
        View panel = tab == 0 ? callPanel : settingsPanel;
        animatePanelIn(panel);
        if (tab == 0) renderAllMessages();

    }

    private void navigateBackOneLevel() {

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

    private void openMemoryInSettings() {
        try { PhoneAwareness.noteInAppStep(this, "记忆库"); } catch (Throwable ignored) { }
        settingsPanel.setVisibility(View.GONE);
        memoryPanel.setVisibility(View.VISIBLE);

        if (headerTitle != null) headerTitle.setText("记忆库");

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
    private int galleryReturnTab = 1;
    private void openGalleryInSettings() {
        try { PhoneAwareness.noteInAppStep(this, "画廊"); } catch (Throwable ignored) { }
        galleryReturnTab = currentTab;
        callPanel.setVisibility(View.GONE);
        settingsPanel.setVisibility(View.GONE);
        if (memoryPanel != null) memoryPanel.setVisibility(View.GONE);
        if (docsPanel != null) docsPanel.setVisibility(View.GONE);
        if (galleryPanel == null) {
            toast("画廊界面打开失败");
            return;
        }
        if (galleryView == null) galleryView = new GalleryView(this, galleryPanel);
        galleryView.show();
        if (headerTitle != null) headerTitle.setText("画廊");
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
        try { PhoneAwareness.noteInAppStep(this, "感知树"); } catch (Throwable ignored) { }
        try {
            new PerceptionView(this, this, db).show();
        } catch (Throwable t) {
            android.util.Log.w("VC_PERCEPTION", "打开感知树失败: " + t);
            toast("感知树打开失败：" + t.getMessage());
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
        byte[] bytes = (content == null ? "" : content).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                android.content.ContentValues v = new android.content.ContentValues();
                v.put("_display_name", fileName);
                v.put("mime_type", "text/plain");
                v.put("relative_path", Environment.DIRECTORY_DOWNLOADS);
                android.net.Uri uri = getContentResolver().insert(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri != null) {
                    java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os != null) {
                        os.write(bytes);
                        os.flush();
                        os.close();
                        return new File("/sdcard/Download/" + fileName);
                    }
                }
            } catch (Exception e) {
                android.util.Log.w("VC_EXPORT", "MediaStore 写入失败，试直接写: " + e.getMessage());
            }
        }
        try {
            File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, fileName);
            java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
            fos.write(bytes);
            fos.flush();
            fos.close();
            return out;
        } catch (Exception e) {
            android.util.Log.w("VC_EXPORT", "直接写入也失败: " + e.getMessage());
            return null;
        }
    }

    private void bindSettingsValues() {
        bindChatSettingsValues();
        bindMemorySettingsValues();
        bindSearchSettingsValues();
        bindAuxSettingsValues();
    }

    /** 基础对话 / 采样 / 超时与惩罚项。 */
    private void bindChatSettingsValues() {
        if (settingsLanguage != null) settingsLanguage.setText(settings.language);
        settingsRate.setText(settings.rate);
        settingsSystemPrompt.setText(settings.systemPrompt);
        settingsTemperature.setText(settings.temperature);
        settingsMaxTokens.setText(settings.maxTokens);
        settingsTopP.setText(settings.topP);
        settingsThinkingSwitch.setChecked(settings.enableThinking);
        settingsEmbeddingModel.setText(settings.embeddingModel);
        settingsEmbeddingBaseUrl.setText(settings.embeddingBaseUrl);
        settingsEmbeddingApiKey.setText(settings.embeddingApiKey);
        refreshModelButtons();
        settingsConnectTimeout.setText(String.valueOf(settings.connectTimeout));
        settingsReadTimeout.setText(String.valueOf(settings.readTimeout));
        settingsMemoryExtractMaxTokens.setText(String.valueOf(settings.memoryExtractMaxTokens));
        settingsMemoryExtractTemperature.setText(String.valueOf(settings.memoryExtractTemperature));
        settingsMemoryWeightImportance.setText(String.valueOf(settings.memoryWeightImportance));
        settingsMemoryWeightVector.setText(String.valueOf(settings.memoryWeightVector));
        settingsMemoryWeightTime.setText(String.valueOf(settings.memoryWeightTime));
        settingsFrequencyPenalty.setText(String.valueOf(settings.frequencyPenalty));
        settingsPresencePenalty.setText(String.valueOf(settings.presencePenalty));
    }

    /** 记忆整理开关、权重与各 token 预算。 */
    private void bindMemorySettingsValues() {
        settingsMemoryEnabledSwitch.setChecked(settings.memoryEnabled);
        settingsMemoryUseVectorSwitch.setChecked(settings.memoryUseVector);
        settingsMemoryUseLlmExtractSwitch.setChecked(settings.memoryUseLlmExtract);
        settingsEntityEnabledSwitch.setChecked(settings.entityEnabled);
        settingsMemoryTimeDecay.setText(String.valueOf(settings.memoryTimeDecay));
        settingsContextBudgetTokens.setText(String.valueOf(settings.contextBudgetTokens));
        settingsMemoryStoreBudgetTokens.setText(String.valueOf(settings.memoryStoreBudgetTokens));
        settingsShortTermBudgetTokens.setText(String.valueOf(settings.shortTermBudgetTokens));
        settingsMemoryStoreBudgetTokens.setText(String.valueOf(longTermBudget()));
        settingsSelfStoreBudgetTokens.setText(String.valueOf(settings.selfStoreBudgetTokens));
        settingsMemorySearchLimit.setText(String.valueOf(settings.memorySearchLimit));
        settingsMaxToolIterations.setText(String.valueOf(settings.maxToolIterations));
        settingsUseMemoryToolsSwitch.setChecked(settings.useMemoryTools);
    }

    /** 联网搜索密钥池与通知开关。 */
    private void bindSearchSettingsValues() {
        settingsWebSearchSwitch.setChecked(settings.webSearchEnabled);

        {
            android.content.SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
            if (settingsGroupNotifySwitch != null) {
                settingsGroupNotifySwitch.setChecked(sp.getBoolean(ChatNotifier.KEY_GROUP_ENABLED, false));
            }
            if (settingsChatNotifySwitch != null) {
                settingsChatNotifySwitch.setChecked(sp.getBoolean(ChatNotifier.KEY_CHAT_ENABLED, false));
            }

            refreshToneButtons();

            buildWorkSoundUi();

            if (settingsSearchKeyPool != null) {
                settingsSearchKeyPool.setText(settings.searchKeyPool == null ? "" : settings.searchKeyPool);
            }
            if (settingsPoolCooldown != null) {
                settingsPoolCooldown.setText(String.valueOf(settings.searchPoolCooldownSec));
            }
            AiClient.refreshSearchPool(settings);
            try { ImageGen.refreshPool(settings); } catch (Throwable ignored) { }
            if (settingsPoolStatus != null) {
                int n = AiClient.searchPoolSize();
                settingsPoolStatus.setText(n > 0
                        ? "池子状态：已启用 " + n + " 个密钥（轮询 + 冷却 " + Math.max(0, settings.searchPoolCooldownSec) + " 秒）"
                        : "池子状态：未启用（用上面的单密钥）");
            }
        }
        settingsWebSearchApiUrl.setText(settings.webSearchApiUrl);
        if (settingsSearchBaseUrl != null) settingsSearchBaseUrl.setText(settings.searchBaseUrl);
        if (settingsSearchApiKey != null) settingsSearchApiKey.setText(settings.searchApiKey);
        if (settingsSearchCount != null) settingsSearchCount.setText(String.valueOf(settings.searchCount));
        if (settingsSearchFreshness != null) settingsSearchFreshness.setText(settings.searchFreshness);
        if (settingsSearchMinGap != null) settingsSearchMinGap.setText(String.valueOf(settings.searchMinGapSec));
        if (settingsSearchPerMinute != null) settingsSearchPerMinute.setText(String.valueOf(settings.searchPerMinute));

    }

    /** 视觉模型、高德 Key、声纹。 */
    private void bindAuxSettingsValues() {
        settingsVisionBaseUrl.setText(settings.visionBaseUrl);
        settingsVisionModel.setText(settings.visionModel);
        settingsVisionApiKey.setText(settings.visionApiKey);
        if (settingsAmapApiKey != null) settingsAmapApiKey.setText(settings.amapApiKey);
        if (settingsVisionUseMain != null) settingsVisionUseMain.setChecked(settings.visionUseMainModel);

        if (vrEnableSwitch != null) vrEnableSwitch.setChecked(settings.voiceprintEnabled);
        if (vrThresholdEdit != null) vrThresholdEdit.setText(String.valueOf(settings.voiceprintThreshold));
        updateSettingsHint();
    }

    /** 把设置页当前输入读成一个新的 AppSettings；不动存储、不刷新界面。 */
    private AppSettings readSettingsFromUi() {
        String mode = "openai";
        String base = SettingsForm.baseUrlOr(settings.baseUrl, AiClient.defaultBaseUrl(mode));
        AppSettings next = new AppSettings();
        next.mode = mode;
        next.baseUrl = base;
        next.model = settings.model == null ? "" : settings.model.trim();
        next.apiKey = settings.apiKey == null ? "" : settings.apiKey.trim();

        next.chatBaseUrl = base;
        next.chatModel = next.model;
        next.chatApiKey = next.apiKey;

        readChatFieldsFromUi(next);
        readMemoryFieldsFromUi(next);
        readSearchFieldsFromUi(next);
        readAuxModelFieldsFromUi(next);
        return next;
    }

    /** 主对话字段：语言/语速/提示词/采样参数/思考档位/限流惩罚/超时。 */
    private void readChatFieldsFromUi(AppSettings next) {
        if (settingsLanguage != null) {
            next.language = SettingsForm.languageOr(settingsLanguage.getText().toString(), settings.language);
        } else {
            next.language = settings.language;
            if (next.language.isEmpty()) next.language = "zh-CN";
        }
        next.rate = SettingsForm.rateOr(settingsRate.getText().toString());
        next.systemPrompt = settingsSystemPrompt.getText().toString().trim();
        next.temperature = settingsTemperature.getText().toString().trim();
        next.maxTokens = settingsMaxTokens.getText().toString().trim();
        next.topP = settingsTopP.getText().toString().trim();
        next.enableThinking = settingsThinkingSwitch.isChecked();

        {
            // 深度思考开关已删除（用户 2026-10-14）：思考档位就是唯一真相，
            // enableThinking / enableDeepThinking 两个布尔位由档位推导，不再各自成开关。
            int stored = ReasoningNegotiator.clampLevel(getSharedPreferences(PREFS, MODE_PRIVATE)
                    .getInt("thinkLevel5", this.thinkLevel));
            SettingsForm.ThinkingChoice thinking = SettingsForm.thinkingLevel(next.enableThinking, stored,
                    ReasoningNegotiator.LEVEL_OFF, ReasoningNegotiator.LEVEL_MEDIUM, ReasoningNegotiator.LEVEL_HIGH);
            next.thinkLevel = thinking.level;
            next.enableDeepThinking = thinking.deep;

            this.thinkLevel = next.thinkLevel;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putInt("thinkLevel5", next.thinkLevel).apply();
        }
        next.frequencyPenalty = SettingsValues.parseDoubleOr(settingsFrequencyPenalty.getText().toString(), 0);
        next.presencePenalty = SettingsValues.parseDoubleOr(settingsPresencePenalty.getText().toString(), 0);

        next.connectTimeout = SettingsValues.parsePositiveOrCap(settingsConnectTimeout.getText().toString(), 20000, 120000);
        next.readTimeout = SettingsValues.parsePositiveOrCap(settingsReadTimeout.getText().toString(), 120000, 600000);
    }

    /** 记忆与预算字段：记忆开关/衰减/整理模型权重/四类 token 预算/工具轮数。 */
    private void readMemoryFieldsFromUi(AppSettings next) {
        next.memoryEnabled = settingsMemoryEnabledSwitch.isChecked();
        next.memoryUseVector = settingsMemoryUseVectorSwitch.isChecked();
        next.memoryUseLlmExtract = settingsMemoryUseLlmExtractSwitch.isChecked();
        next.entityEnabled = settingsEntityEnabledSwitch.isChecked();
        next.memoryTimeDecay = SettingsValues.parseDoubleOr(settingsMemoryTimeDecay.getText().toString(), 0.9);
        // 输出额度默认 11 万（用户 2026-10-18 定）。原来这里兜底成 2000，
        // 配合思考档位一开，正文会被思考吃光、交不出 JSON，整理必然失败。
        next.memoryExtractMaxTokens = SettingsValues.parseIntOr(settingsMemoryExtractMaxTokens.getText().toString(), 110000);
        next.memoryExtractTemperature = SettingsValues.parseDoubleOr(settingsMemoryExtractTemperature.getText().toString(), 0.1);
        next.memoryWeightImportance = SettingsValues.parseDoubleOr(settingsMemoryWeightImportance.getText().toString(), 0.3);
        next.memoryWeightVector = SettingsValues.parseDoubleOr(settingsMemoryWeightVector.getText().toString(), 0.5);
        next.memoryWeightTime = SettingsValues.parseDoubleOr(settingsMemoryWeightTime.getText().toString(), 0.2);

        next.contextBudgetTokens = SettingsValues.parsePositiveOrCap(settingsContextBudgetTokens.getText().toString(), 1000000, 1000000);
        next.memoryStoreBudgetTokens = SettingsValues.parsePositiveOrCap(settingsMemoryStoreBudgetTokens.getText().toString(), 350000, 1000000);
        next.shortTermBudgetTokens = SettingsValues.parsePositiveOrCap(settingsShortTermBudgetTokens.getText().toString(), 300000, 1000000);
        next.selfStoreBudgetTokens = SettingsValues.parsePositiveOrCap(settingsSelfStoreBudgetTokens.getText().toString(), 100000, 1000000);
        next.memorySearchLimit = SettingsValues.parseIntOr(settingsMemorySearchLimit.getText().toString(), 20);
        next.maxToolIterations = SettingsValues.parseIntOr(settingsMaxToolIterations.getText().toString(), 500);
        next.useMemoryTools = settingsUseMemoryToolsSwitch.isChecked();
        next.webSearchEnabled = settingsWebSearchSwitch.isChecked();
    }

    /** 搜索相关字段：通知开关/搜索接口/websearch/密钥池/间隔节流。 */
    private void readSearchFieldsFromUi(AppSettings next) {
        {
            android.content.SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
            sp.edit()
                    .putBoolean(ChatNotifier.KEY_GROUP_ENABLED, settingsGroupNotifySwitch != null && settingsGroupNotifySwitch.isChecked())
                    .putBoolean(ChatNotifier.KEY_CHAT_ENABLED, settingsChatNotifySwitch != null && settingsChatNotifySwitch.isChecked())
                    .apply();
        }
        next.webSearchApiUrl = settingsWebSearchApiUrl.getText().toString().trim();

        next.searchBaseUrl = settingsSearchBaseUrl == null ? settings.searchBaseUrl
                : settingsSearchBaseUrl.getText().toString().trim();
        next.searchApiKey = settingsSearchApiKey == null ? settings.searchApiKey
                : settingsSearchApiKey.getText().toString().trim();

        if (settingsSearchKeyPool != null) {
            next.searchKeyPool = settingsSearchKeyPool.getText().toString().trim();
        }
        if (settingsPoolCooldown != null) {
            next.searchPoolCooldownSec = SettingsForm.poolCooldownSec(settingsPoolCooldown.getText().toString());
        }
        AiClient.refreshSearchPool(next);
        try { ImageGen.refreshPool(next); } catch (Throwable ignored) { }
        if (settingsSearchCount != null) {
            next.searchCount = SettingsValues.parsePositiveOr(settingsSearchCount.getText().toString(), 20);
        }
        next.searchFreshness = settingsSearchFreshness == null ? settings.searchFreshness
                : settingsSearchFreshness.getText().toString().trim();
        if (settingsSearchMinGap != null) {
            next.searchMinGapSec = SettingsForm.searchMinGapSec(
                    settingsSearchMinGap.getText().toString(), settings.searchMinGapSec);
        }
        if (settingsSearchPerMinute != null) {
            next.searchPerMinute = SettingsForm.searchPerMinute(
                    settingsSearchPerMinute.getText().toString(), settings.searchPerMinute);
        }
    }

    /** 辅助模型字段：embedding/视觉/无输入框字段搬运/声纹。 */
    private void readAuxModelFieldsFromUi(AppSettings next) {
        next.embeddingModel = settingsEmbeddingModel.getText().toString().trim();
        next.embeddingBaseUrl = settingsEmbeddingBaseUrl.getText().toString().trim();
        next.embeddingApiKey = settingsEmbeddingApiKey.getText().toString().trim();

        next.visionBaseUrl = SettingsForm.visionBaseUrlOr(settingsVisionBaseUrl.getText().toString());
        next.visionModel = settingsVisionModel.getText().toString().trim();
        next.visionApiKey = settingsVisionApiKey.getText().toString().trim();
        next.visionUseMainModel = settingsVisionUseMain != null && settingsVisionUseMain.isChecked();

        // 记忆整理模型/自我蒸馏/压缩/声纹档案这些字段页面上没有输入框，
        // 重建对象时必须原样搬过去（项目踩过漏搬的坑），统一在 SettingsCarryOver。
        com.linyuan.app.core.SettingsCarryOver.carryPlain(next, settings);
        next.voiceprintEnabled = vrEnableSwitch != null && vrEnableSwitch.isChecked();
        next.voiceprintThreshold = com.linyuan.app.core.SettingsCarryOver
                .voiceprintThreshold(vrThresholdEdit.getText().toString(), settings.voiceprintThreshold);
    }

    private void saveSettings() {
        AppSettings next = readSettingsFromUi();

        SharedPreferences.Editor editor = getSharedPreferences(PREFS, MODE_PRIVATE).edit();
        SettingsPrefs.write(new SettingsPrefs.Sink() {
            public void putString(String key, String value) { editor.putString(key, value); }

            public void putBoolean(String key, boolean value) { editor.putBoolean(key, value); }

            public void putInt(String key, int value) { editor.putInt(key, value); }

            public void putFloat(String key, float value) { editor.putFloat(key, value); }

            public void putLong(String key, long value) { editor.putLong(key, value); }
        }, next);
        editor.apply();
        settings = next;

        if (groupChat != null) groupChat.setSettings(next);

        // 让自动重试用最新配置（换了记忆模型/密钥后，下一轮重试就按新配置走）。
        try { MemoryConsolidator.get(this, db).updateSettings(next); } catch (Throwable ignored) { }

        try {
            AmapHolder.init(this, next.amapApiKey);
            if (mapPanel != null) mapPanel.setApiKey(next.amapApiKey);
        } catch (Throwable ignored) { }
        applyTtsRate();
        applySearchLimitSettings();

        syncSingleChatThinking();

        try {
            renderAllMessages();

            if (next.chatBaseUrl != null && !next.chatBaseUrl.trim().isEmpty()) {
                ReasoningNegotiator.forget(next.chatBaseUrl, next.chatModel);
            }
        } catch (Exception ignored) { }
        toast("设置已保存");
    }

    private void testSearchService() {
        final String base = settingsSearchBaseUrl == null ? "" : settingsSearchBaseUrl.getText().toString().trim();
        final String key = settingsSearchApiKey == null ? "" : settingsSearchApiKey.getText().toString().trim();
        if (key.isEmpty()) {
            toast("请先填写搜索服务密钥");
            return;
        }
        toast("正在测试搜索服务…");
        bgExecute(() -> {
            AppSettings probe = new AppSettings();
            probe.searchBaseUrl = base;
            probe.searchApiKey = key;
            probe.searchCount = 3;
            probe.connectTimeout = settings.connectTimeout;
            probe.readTimeout = settings.readTimeout;
            String msg;
            try {
                org.json.JSONArray results = AiClient.searchWebPublic(probe, "测试");
                msg = "✅ 搜索服务可用（返回 " + results.length() + " 条结果）";
            } catch (Exception e) {
                msg = "❌ 搜索服务不可用：" + e.getMessage();
            }
            final String m = msg;
            runOnUiThread(() -> {
                toast(m);
                if (vrStatusText == null) {  }
            });
        });
    }

    private void showSystemPromptFullScreen() {
        final String cur = settingsSystemPrompt == null ? "" : settingsSystemPrompt.getText().toString();
        SystemPromptEditorDialog.show(new SystemPromptEditorDialog.Host() {
            @Override public Activity activity() { return MainActivity.this; }

            @Override public int dp(int value) { return MainActivity.this.dp(value); }

            @Override public int col(int colorRes) { return MainActivity.this.col(colorRes); }
        }, cur, text -> {
            if (settingsSystemPrompt != null) settingsSystemPrompt.setText(text);
            toast("已更新系统提示词，点「保存设置」生效");
        });
    }

    private void showSystemPromptPreview() {
        PromptPreviewPanel.show(new PromptPreviewPanel.Host() {
            public android.content.Context context() { return MainActivity.this; }

            public String currentPrompt() {
                return settingsSystemPrompt == null ? "" : settingsSystemPrompt.getText().toString();
            }

            public String lastUserMessage() {
                try {
                    List<AppDatabase.MessageItem> recentAll = db.listRecentMessages(20);
                    if (recentAll != null) {
                        for (AppDatabase.MessageItem m : recentAll) {
                            if ("user".equals(m.role) && m.content != null && !m.content.trim().isEmpty()) {
                                return m.content.trim();
                            }
                        }
                    }
                } catch (Exception ignored) { }
                return "";
            }

            public String buildPreview(String query, String override, boolean[] keywordOnlyOut) {
                try {
                    previewNoSideEffects = true;
                    previewPromptOverride = override;
                    previewKnowledgeKeywordOnly = false;
                    String text = buildSystemPromptWithMemory(query);
                    keywordOnlyOut[0] = previewKnowledgeKeywordOnly;
                    return text;
                } catch (Exception e) {
                    return "（生成预览失败：" + e.getMessage() + "）";
                } finally {
                    previewNoSideEffects = false;
                    previewPromptOverride = null;
                    previewKnowledgeKeywordOnly = false;
                }
            }

            public int estimateTokens(String text) { return MainActivity.this.estimateTokens(text); }

            public void runBg(Runnable r) { bgExecute(r); }

            public void runUi(Runnable r) { runOnUiThread(r); }

            public void toast(String msg) { MainActivity.this.toast(msg); }

            public int color(int resId) { return col(resId); }

            public int dp(int value) { return MainActivity.this.dp(value); }
        });
    }

    private void updateSettingsHint() {
        StringBuilder sb = new StringBuilder();
        sb.append("OpenAI 兼容服务：填写 API 地址、模型名和 Key 即可使用。\n");
        sb.append("语音：语音合成用免费的 Edge-TTS（晓晓音色）；语音转文字用端上离线 SenseVoice，都不消耗付费额度。\n");
        sb.append(settings.visionUseMainModel
                ? "图片识别：用主模型识图（图片直接发给 "
                        + (settings.chatModel == null || settings.chatModel.trim().isEmpty()
                                ? settings.model : settings.chatModel.trim())
                        + "，它必须是多模态模型；不接受图片时会自动改用下面的辅助视觉模型并告知）。\n"
                : "图片识别：上传图片时先用独立视觉模型（默认 ").append(settings.visionModel)
                        .append("）识别成文字，再让主模型基于文字回答；地址/模型/Key 可在上面修改。\n");
        sb.append("联网搜索：优先用「搜索服务地址+密钥」（默认 websearch，结构化结果更稳）；额度用完或换服务时，在上方改地址/密钥并保存即可，改完可点「🧪 测试搜索服务」验证。留空密钥或调用失败会自动回退内置 Bing 搜索。");
        settingsHint.setText(sb.toString());
    }

    private static boolean isBlank(String value) { return value == null || value.trim().isEmpty(); }

    private void applySearchLimitSettings() {

        AiWebSearch.searchMinGapMs = Math.max(0, settings.searchMinGapSec) * 1000L;
        AiWebSearch.searchPerMinute = Math.max(0, settings.searchPerMinute);

        AiClient.refreshSearchPool(settings);
        try { ImageGen.refreshPool(settings); } catch (Throwable ignored) { }
    }

    private void openAssistantPanel() {
        try { PhoneAwareness.noteInAppStep(this, "主动式助手"); } catch (Throwable ignored) { }
        new AssistantPanel(this).show();
    }

    /** 助手面板要在按钮上显示"当前用哪个模型"，没单独设过时显示主对话这个。 */
    String currentChatModelLabel() {
        return settings == null || settings.model == null ? "" : settings.model.trim();
    }

    public AppSettings buildAssistantSettings(String model, String baseUrl, String apiKey, int thinkLevel) {
        AppSettings base = loadSettings();
        if (model != null && !model.trim().isEmpty()) {
            base.model = model.trim();
            base.chatModel = model.trim();
            if (baseUrl != null && !baseUrl.trim().isEmpty()) {
                base.baseUrl = baseUrl.trim();
                base.chatBaseUrl = baseUrl.trim();
            }
            if (apiKey != null && !apiKey.trim().isEmpty()) {
                base.apiKey = apiKey.trim();
                base.chatApiKey = apiKey.trim();
            }
        }
        if (thinkLevel >= 0) base.thinkLevel = thinkLevel;
        return base;
    }

    public JSONArray buildAssistantTools() {
        return buildAllTools(true);
    }

    public String buildAssistantSubAgentBlock(String agentId) {
        List<String> names = SubAgentToolCatalog.grantableNames(true);
        List<String> provs = new ArrayList<>();
        for (AsstProviderStore.Prov p : AsstProviderStore.list(this)) {
            provs.add(p.name + "（" + SubAgentRunner.joinText(p.modelList()) + "）");
        }
        return SubAgentRunner.promptBlock(SubAgentStore.list(this, agentId), names, provs);
    }

    public static boolean isSubAgentTool(String name) {
        return com.linyuan.app.tools.ToolHost.isSubAgentTool(name);
    }

    public String handleSubAgentTool(String agentId, JSONObject args) {
        String who = args == null ? "" : args.optString("agent", "").trim();
        String task = args == null ? "" : args.optString("task", "").trim();
        SubAgentStore.Sub sub = SubAgentStore.byName(this, agentId, who);
        if (sub == null) {
            sub = SubAgentStore.byId(this, agentId, who);
        }
        if (sub == null) {
            String names = SubAgentRunner.listText(SubAgentStore.list(this, agentId));
            try {
                return new JSONObject().put("success", false)
                        .put("error", "没有叫「" + who + "」的子智能体。可用的有：\n" + names).toString();
            } catch (Exception e) {
                return "{\"success\":false,\"error\":\"没有这个子智能体\"}";
            }
        }
        return SubAgentRunner.dispatch(getApplicationContext(), this, sub, task, agentId,
                args.optInt("delay_minutes", 0));
    }

    /** 已经占着屏幕操作工具的那个子智能体（排除 excludeId），没有就返回 null。*/
    String screenToolHolder(String agentId, String excludeId) {
        for (SubAgentStore.Sub s : SubAgentStore.list(this, agentId)) {
            if (s == null) continue;
            if (excludeId != null && excludeId.equals(s.id)) continue;
            if (SubAgentToolCatalog.usesScreenTools(s.toolList())) return s.name;
        }
        return null;
    }

    public String handleManageSubAgent(String agentId, JSONObject args) {
        return ManageSubAgentTool.handle(new ManageSubAgentTool.Host() {
            public android.content.Context context() { return MainActivity.this; }

            public String screenToolHolder(String agentId, String excludeId) {
                return MainActivity.this.screenToolHolder(agentId, excludeId);
            }
        }, agentId, args);
    }

    public String buildAssistantPrompt(String queryText, String rolePrompt) {
        return buildSystemPromptWithMemory(queryText, true, rolePrompt)
                + AssistantPromptBlocks.work()
                + AssistantPromptBlocks.businessFramework()
                + buildTimerBlock();
    }

    public String buildAssistantPrompt(String queryText) {
        return buildSystemPromptWithMemory(queryText, true)
                + AssistantPromptBlocks.work()
                + AssistantPromptBlocks.businessFramework()
                + buildTimerBlock();
    }

    /**
     * 定时激活：把「现在排了哪些时间」和这套工具怎么用讲给它听。
     * 措辞用处境式（不给禁令），跟工作块、框架块的风格一致。
     */
    String buildTimerBlock() {
        StringBuilder sb = new StringBuilder();
        sb.append("\n【定时激活】");
        sb.append("除了用户找你，你自己也可以排时间让自己醒来接着干一件事——用 schedule_self。\n");
        sb.append("· 它有两种排法：给 delay_minutes（从现在起多少分钟后，5 到 21600＝15 天），")
                .append("或者给 date（YYYY-MM-DD）加 time（HH:mm）。最远只能排到 15 天以后。\n");
        sb.append("· **每次排的时间只响一次**：到点叫醒你，那一刻它就从名单上消失了。")
                .append("要接着往下做，就在那一轮里再排下一次——这样你能一步步往下走，而不是定一个死循环。\n");
        sb.append("· 到点醒来时没有人在等你回话：你看到的是自己先前留下的记忆、任务进展和手机状态，")
                .append("做完把结果写下来就行（会落进你的对话，用户打开时看得到）。\n");
        sb.append("· 自己排的时间可以随时用 schedule_self 的 list / remove 查和撤。")
                .append("**用户手动设的那些周期时间点不属于你**，你改不了也不用管（工具只管你自己那份）。\n");
        sb.append("· 什么时候值得用：手上有事要等（等回复、等结果、等某个时间点）、")
                .append("或者你判断这一步做完之后隔一段时间该再跟进一次。什么时候不该用，你自己判断。\n");
        try { AssistAutoRunner.appendTimerStatePublic(sb, this); } catch (Throwable ignored) { }
        return sb.toString();
    }

    String buildAssistantUsageReport(long convId) {
        int order = 0, episode = 0, judge = 0, self = 0, shortTerm = 0;
        try {
            for (AppDatabase.MemoryItem m : db.listMemoriesFiltered(null, false, null, 5000, true)) {
                int t = estimateTokens(m.content);
                if (AssistantMemory.STORE_SELF.equals(m.store)) self += t;
                else if (AssistantMemory.STORE_JUDGE.equals(m.store)) judge += t;
                else if (AssistantMemory.STORE_EPISODE.equals(m.store)) episode += t;
                else order += t;
            }
            // 这个会话里的消息全是 asst=1；默认那个重载只查 asst=0，所以「这段对话」一直是 0
            for (AppDatabase.MessageItem m : db.listMessagesInConversation(convId, true)) {
                shortTerm += estimateTokens(m.content);
            }
        } catch (Throwable t) {
            return "统计没跑起来：" + t.getMessage();
        }
        AppSettings st = settings == null ? new AppSettings() : settings;
        int contextLimit = st.contextBudgetTokens > 0 ? st.contextBudgetTokens : 1000000;
        int selfCap = st.selfStoreBudgetTokens > 0 ? st.selfStoreBudgetTokens : 100000;
        int each = assistantPartitionBudget();
        int orderCap = each;
        int episodeCap = each;
        int judgeCap = each;
        int shortCap = st.shortTermBudgetTokens > 0 ? st.shortTermBudgetTokens : 400000;
        int total = order + episode + judge + self + shortTerm;
        int percent = contextLimit > 0 ? (int) Math.min(100L, total * 100L / contextLimit) : 0;

        StringBuilder sb = new StringBuilder();
        sb.append("这个助手自己的三本记忆 + 自述 + 这一段对话，都算在这里。\n\n");
        sb.append("🗂 序（偏好/规则/技能）: ").append(Fmt.num(order)).append(" / ").append(Fmt.num(orderCap)).append(" tok\n");
        sb.append("📋 事（做过的事与结果）: ").append(Fmt.num(episode)).append(" / ").append(Fmt.num(episodeCap)).append(" tok\n");
        sb.append("⚖️ 判（判断与规则变更）: ").append(Fmt.num(judge)).append(" / ").append(Fmt.num(judgeCap)).append(" tok\n");
        sb.append("🪞 自述（私人笔记）: ").append(Fmt.num(self)).append(" / ").append(Fmt.num(selfCap)).append(" tok\n");
        sb.append("💬 这段对话: ").append(Fmt.num(shortTerm)).append(" / ").append(Fmt.num(shortCap)).append(" tok\n\n");
        sb.append("总占用: ").append(Fmt.num(total)).append(" / ").append(Fmt.num(contextLimit))
                .append(" tok（").append(percent).append("%）\n");
        sb.append("剩余可用: ").append(Fmt.num(Math.max(0, contextLimit - total))).append(" tok\n");
        return sb.toString();
    }

    int effectiveGlobalThinkLevel() {
        int v = settings != null ? settings.thinkLevel : -1;
        if (v >= 0) return ReasoningNegotiator.clampLevel(v);
        return settings != null && settings.enableThinking
                ? (settings.enableDeepThinking ? 4 : 2)
                : 0;
    }

    private ProviderPicker.Host pickerHost() {
        return new ProviderPicker.Host() {
            @Override public void listPicker(String title, String[] items, String[] subs,
                                             int currentIndex, java.util.function.IntConsumer onPick) {
                MainActivity.this.showStyledListPicker(null, title, items, subs, currentIndex, onPick);
            }
            @Override public void confirm(String title, String message, String positiveText, Runnable onConfirmed) {
                MainActivity.this.showStyledConfirm(title, message, positiveText, false, onConfirmed);
            }
            @Override public void toast(String text) { MainActivity.this.toast(text); }
        };
    }

    void showProviderModelPicker(final String[] modelOut, final String[] baseOut,
                                 final String[] keyOut, final Runnable onDone) {
        List<AppDatabase.GmProvider> provs = db.listGmProviders();
        if (provs.isEmpty()) {
            showStyledConfirm("还没有服务商",
                    "去「设置 → 🏢 服务商」里加一个服务商（地址 + 密钥 + 模型列表），"
                            + "回来就能给这个助手选模型了。",
                    "知道了", false, null);
            return;
        }
        final java.util.List<ProviderPickerPlans.Choice> choices = new java.util.ArrayList<>();
        for (AppDatabase.GmProvider p : provs) {
            String name = p.name == null || p.name.isEmpty() ? ("服务商 " + p.id) : p.name;
            choices.add(new ProviderPickerPlans.Choice(name, p.baseUrl, p.apiKey, p.modelList()));
        }
        ProviderPicker.pickArrays(pickerHost(), choices, "选择服务商",
                modelOut, baseOut, keyOut, onDone,
                "这个服务商还没填模型列表，先去「设置 → 🏢 服务商」补上");
    }

    /**
     * 子智能体编辑弹窗的「服务商 / 模型」：清单来自**子智能体服务商**（原「助手服务商」，
     * 2026-10-20 更名）。这套是给子智能体专用的：主助手建子智能体时从这里挑。
     * 主助手自己用哪个大模型**不走这里** —— 加号面板那个按钮调的是 `showProviderModelPicker`
     * （设置页的全局服务商，用户 2026-10-20 定；此前"助手独立一套"是更早一轮的要求，已反转）。
     */
    void showAsstProviderModelPicker(final String[] modelOut, final String[] baseOut,
                                     final String[] keyOut, final Runnable onDone) {
        List<AsstProviderStore.Prov> provs = AsstProviderStore.list(this);
        if (provs.isEmpty() && baseOut[0] != null && !baseOut[0].trim().isEmpty()) {
            AsstProviderStore.Prov seed = new AsstProviderStore.Prov();
            seed.name = "默认（当前在用）";
            seed.baseUrl = baseOut[0].trim();
            seed.apiKey = keyOut[0] == null ? "" : keyOut[0];
            seed.models = modelOut[0] == null ? "" : modelOut[0];
            AsstProviderStore.save(this, seed);
            provs = AsstProviderStore.list(this);
        }
        if (provs.isEmpty()) {
            showStyledConfirm("还没有子智能体服务商",
                    "子智能体只能用「主动式助手 → 设置 → 🏢 子智能体服务商」里的服务商，"
                            + "跟设置里的全局那套是分开的。先去那里加一个（地址 + 密钥 + 模型列表）。",
                    "知道了", false, null);
            return;
        }
        final java.util.List<ProviderPickerPlans.Choice> choices = new java.util.ArrayList<>();
        for (AsstProviderStore.Prov p : provs) {
            String name = p.name == null || p.name.isEmpty() ? "服务商" : p.name;
            choices.add(new ProviderPickerPlans.Choice(name, p.baseUrl, p.apiKey, p.modelList()));
        }
        ProviderPicker.pickArrays(pickerHost(), choices, "选择服务商（子智能体专用）",
                modelOut, baseOut, keyOut, onDone,
                "这个服务商还没填模型列表，先去「子智能体服务商」补上");
    }

    private AppSettings loadSettings() {
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        return SettingsLoader.load(new SettingsLoader.Source() {
            public String getString(String key, String fallback) { return sp.getString(key, fallback); }
            public boolean getBoolean(String key, boolean fallback) { return sp.getBoolean(key, fallback); }
            public int getInt(String key, int fallback) { return sp.getInt(key, fallback); }
            public float getFloat(String key, float fallback) { return sp.getFloat(key, fallback); }
            public long getLong(String key, long fallback) { return sp.getLong(key, fallback); }
            public void putString(String key, String value) { sp.edit().putString(key, value).apply(); }
        });
    }

    private void updateVrStatusText() {
        if (vrStatusText == null) return;
        boolean en = settings.voiceprintEnrolled && !isBlank(settings.voiceprintEmbedding);
        vrStatusText.setText(en
                    ? "已注册 ✅（阈值 " + String.format("%.2f", settings.voiceprintThreshold) + "）"
                    : "未注册");
        if (vrClearButton != null) vrClearButton.setEnabled(en);
        if (vrTestButton != null) vrTestButton.setEnabled(en);
    }

    private void startVrCapture(final boolean enroll) {
        if (vrCapturing) { toast("正在录音中，请稍候"); return; }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestAudioPermissionIfNeeded();
            toast("需要先允许麦克风权限");
            return;
        }
        vrCapturing = true;
        vrEnrollSamples.clear();
        if (vrEnrollButton != null) vrEnrollButton.setEnabled(false);
        if (vrTestButton != null) vrTestButton.setEnabled(false);
        if (vrClearButton != null) vrClearButton.setEnabled(false);

        if (vrEnrollButton != null) vrEnrollButton.setText(enroll ? "🎙 录音中…" : vrEnrollButton.getText());
        if (vrTestButton != null) vrTestButton.setText(enroll ? "🎙 录音中…" : vrTestButton.getText());
        if (vrStatusText != null) vrStatusText.setText(enroll
                ? "注册需录 3 句话（每句 1-2 秒）。第 1/3 句，请说…"
                : "开始录音… 说一句话，测匹配度");
        beginVrVad(enroll);
    }

    private void beginVrVad(final boolean enroll) {
        final boolean[] handed = {false};
        vrCaptureVad = new VoiceActivityDetector(this, new VoiceActivityDetector.Listener() {
            @Override public void onSpeechStart() {
                handleVrSpeechStart();
            }
            @Override public void onSpeechEnd(File wavFile, long durationMs) {
                handleVrSpeechEnd(enroll, handed, wavFile, durationMs);
            }
            @Override public void onRejected(String reason) {
                handleVrRejected(reason);
            }
            @Override public void onError(String message) {
                handleVrError(enroll, handed, message);
            }
            @Override public void onLevel(double level) {
            }
        });
        vrCaptureVad.start();
        scheduleVrTimeout(enroll);
    }

    /** 开始说话：状态栏提示「正在听…」。 */
    private void handleVrSpeechStart() {
        if (vrStatusText != null) vrStatusText.setText("正在听… 说完请停一下");
    }

    /** 一句话录完：去重、退出清理、太短重来，其余交给 processVrSample 在后台分析。 */
    private void handleVrSpeechEnd(boolean enroll, boolean[] handed, File wavFile, long durationMs) {
        if (handed[0]) { wavFile.delete(); return; }
        handed[0] = true;

        if (isFinishing() || isDestroyed()) {
            try { wavFile.delete(); } catch (Exception ignored) {}
            if (vrCaptureVad != null) {
                try { vrCaptureVad.stop(); } catch (Exception ignored) {}
                vrCaptureVad = null;
            }
            return;
        }
        if (vrCaptureVad != null) vrCaptureVad.stop();
        if (durationMs < 1500) {
            wavFile.delete();
            if (enroll) {
                if (vrStatusText != null) vrStatusText.setText("太短了，请再说一句");
                beginVrVad(true);
            } else {
                onVrDone(false, "太短了，请再说一句");
            }
            return;
        }
        try {

            if (vrStatusText != null) vrStatusText.setText("正在分析声音…");
            bgExecute(() -> processVrSample(enroll, wavFile));
        } catch (java.util.concurrent.RejectedExecutionException rex) {

            try { wavFile.delete(); } catch (Exception ignored) {}
        }
    }

    /** 后台分析一段录音：取声纹 → 注册就攒样本、测试就比阈值。 */
    private void processVrSample(boolean enroll, File wavFile) {
        try {
            float[] emb = withTimeout(() -> voiceprint.embedding(wavFile), 20000L, "声纹分析超时");
            if (emb == null) throw new Exception("声纹分析超时（模型可能仍在加载，请再试一次）");
            wavFile.delete();
            if (enroll) {
                recordVrEnrollment(emb);
            } else {
                reportVrMatch(emb);
            }
        } catch (Exception e) {
            wavFile.delete();
            onVrDone(enroll, "声纹处理失败：" + e.getMessage());
        }
    }

    /** 注册：还没凑够就把这一句记下并接着录，凑够就落库。 */
    private void recordVrEnrollment(final float[] emb) {
        vrEnrollSamples.add(emb);
        int have = vrEnrollSamples.size();
        if (have < VR_ENROLL_SAMPLES) {
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (vrStatusText != null) vrStatusText.setText("第 " + have + " 句已录好 ✅ 请说第 " + (have + 1) + "/" + VR_ENROLL_SAMPLES + " 句…");
                beginVrVad(true);
            });
        } else {
            finalizeEnrollment();
        }
    }

    /** 测试：和存的声纹比余弦相似度，把百分比与结论给用户。 */
    private void reportVrMatch(float[] emb) {
        float[] ref = VoiceprintManager.decode(settings.voiceprintEmbedding);
        float sim = ref == null ? 0f : VoiceprintManager.cosine(emb, ref);
        boolean ok = sim >= settings.voiceprintThreshold;
        android.util.Log.i("VC_VOICEPRINT", "test sim=" + sim + " threshold=" + settings.voiceprintThreshold);
        onVrDone(false, "匹配度 " + Math.round(sim * 100) + "% — "
                + (ok ? "✅ 是主人的声音" : "❌ 不像主人（低于阈值 " + String.format("%.2f", settings.voiceprintThreshold) + "）"));
    }

    /** 采集被拒：记日志并把原因写到状态栏。 */
    private void handleVrRejected(String reason) {

        android.util.Log.i("VC_VOICEPRINT", "capture rejected: " + reason);
        if (vrStatusText != null) vrStatusText.setText(reason + " 请再试一次");
    }

    /** 采集出错：写状态栏，第一次出错就当作「这次录音结束」。 */
    private void handleVrError(boolean enroll, boolean[] handed, String message) {
        if (vrStatusText != null) vrStatusText.setText(message);
        if (!handed[0]) { handed[0] = true; onVrDone(enroll, null); }
    }

    private void scheduleVrTimeout(final boolean enroll) {
        if (vrTimeoutRunnable != null) mainHandler.removeCallbacks(vrTimeoutRunnable);
        vrTimeoutRunnable = () -> {
            if (vrCapturing && vrCaptureVad != null) {
                vrCaptureVad.stop();
                if (enroll && !vrEnrollSamples.isEmpty()) {

                    finalizeEnrollment();
                } else {
                    onVrDone(enroll, "听不到说话声，已自动取消（请靠近手机再说）");
                }
            }
        };
        mainHandler.postDelayed(vrTimeoutRunnable, 25000);
    }

    private void finalizeEnrollment() {
        if (vrEnrollSamples.isEmpty()) { onVrDone(true, "没录到有效声音，请重新注册"); return; }
        float[] mean = VoiceprintManager.average(vrEnrollSamples);

        float minSim = 1f;
        for (float[] s : vrEnrollSamples) {
            float sim = VoiceprintManager.cosine(s, mean);
            if (sim < minSim) minSim = sim;
        }

        double thr = Math.max(0.45, Math.min(0.58, minSim - 0.15));
        int n = vrEnrollSamples.size();
        settings.voiceprintEmbedding = VoiceprintManager.encode(mean);
        settings.voiceprintEnrolled = true;
        settings.voiceprintThreshold = thr;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("voiceprintEmbedding", settings.voiceprintEmbedding)
                .putBoolean("voiceprintEnrolled", true)
                .putFloat("voiceprintThreshold", (float) thr)
                .apply();
        vrEnrollSamples.clear();
        android.util.Log.i("VC_VOICEPRINT", "enrolled n=" + n + " minSim=" + minSim + " threshold=" + thr);
        String quality = minSim >= 0.7 ? "注册质量良好" : (minSim >= 0.55 ? "注册质量一般，建议在安静处重录" : "注册质量偏低，建议在安静处重录");
        onVrDone(true, "已注册 ✅（" + n + " 句平均，阈值自动 " + String.format("%.2f", thr) + "，" + quality + "）。请点「✔️ 测试」验证");
    }

    private void onVrDone(boolean enroll, String status) {
        runOnUiThread(() -> {
            vrCapturing = false;
            if (vrTimeoutRunnable != null) { mainHandler.removeCallbacks(vrTimeoutRunnable); vrTimeoutRunnable = null; }

            if (vrCaptureVad != null) {
                try { vrCaptureVad.stop(); } catch (Exception ignored) {}
                vrCaptureVad = null;
            }
            if (vrEnrollButton != null) { vrEnrollButton.setEnabled(true); vrEnrollButton.setText("🎙 注册声纹"); }
            if (vrTestButton != null) { vrTestButton.setEnabled(true); vrTestButton.setText("✔️ 测试"); }
            if (vrClearButton != null) vrClearButton.setEnabled(true);
            updateVrStatusText();
            if (status != null) {
                if (vrStatusText != null) vrStatusText.setText(status);
                toast(status);
            }
        });
    }

    private void clearVoiceprint() {
        if (vrCapturing) { toast("正在录音中，请稍候"); return; }
        showStyledConfirm("清除声纹？",
                "清除后，通话里的「只认你的声音」会立即失效（任何人的声音都会被识别）。\n\n"
                        + "重新使用需要再录制 3 句样本重新注册。清除后无法恢复。",
                "清除", true, () -> {
                    settings.voiceprintEnrolled = false;
                    settings.voiceprintEmbedding = "";
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                            .putBoolean("voiceprintEnrolled", false)
                            .putString("voiceprintEmbedding", "")
                            .apply();
                    updateVrStatusText();
                    toast("声纹已清除");
                });
    }

    private void maybeAutoDistill() {
        if (!settings.personaDistillEnabled || personaDistilling) return;
        bgExecute(() -> {
            try {
                int total = db.listRecentMessages(500).size() + db.listRecentGmMessages(500).size();
                if (total - settings.personaDistilledMsgCount >= Math.max(5, settings.personaDistillInterval)) {
                    runPersonaDistillation(false);
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void runPersonaDistillation(boolean manual) {
        if (personaDistilling) { if (manual) toast("正在蒸馏中…"); return; }
        if (!settings.personaDistillEnabled && !manual) return;
        personaDistilling = true;
        if (manual) toast("开始蒸馏（分析你的所有对话）…");

        bgExecute(() -> {
            try {
                final PersonaDialogue dialogue = buildPersonaDialogue();
                if (dialogue == null) {
                    personaDistilling = false;
                    runOnUiThread(() -> { if (manual) toast("对话太少（少于 5 条），暂时无法判断你是什么样的人"); });
                    return;
                }

                String model = isBlank(settings.personaModel) ? settings.chatModel : settings.personaModel;
                String baseUrl = isBlank(settings.personaBaseUrl) ? settings.chatBaseUrl : settings.personaBaseUrl;
                String apiKey = isBlank(settings.personaApiKey) ? settings.chatApiKey : settings.personaApiKey;
                String profile = AiClient.distillUserPersona(model, baseUrl, apiKey,
                        settings.personaProfile, dialogue.text, dialogue.privateCount, dialogue.groupCount,
                        settings.personaThinkLevel);

                persistPersonaProfile(profile, dialogue.privateCount + dialogue.groupCount);
                syncSelfPersonaToGroup();
                personaDistilling = false;
                final int pc = dialogue.privateCount, gc = dialogue.groupCount;
                runOnUiThread(() -> {
                    if (manual) toast("蒸馏完成（分析了 " + pc + " 条单聊 + " + gc + " 条群聊）");
                    updatePersonaStatusUi();
                });
            } catch (Exception e) {
                failPersonaDistillation(e, manual);
            }
        });
    }

    /** 蒸馏用的对话样本：单聊 + 群聊，按最近 300 条各取一份。 */
    private static final class PersonaDialogue {
        final String text;
        final int privateCount;
        final int groupCount;

        PersonaDialogue(String text, int privateCount, int groupCount) {
            this.text = text;
            this.privateCount = privateCount;
            this.groupCount = groupCount;
        }
    }

    /** 拼单聊与群聊样本并截到 12 万字符；总量不足 5 条返回 null。 */
    private PersonaDialogue buildPersonaDialogue() {
        List<AppDatabase.MessageItem> msgs = db.listRecentMessages(300);
        List<AppDatabase.GmMessage> gmMsgs = db.listRecentGmMessages(300);
        StringBuilder sb = new StringBuilder();
        int privateCount = 0, groupCount = 0;
        for (AppDatabase.MessageItem m : msgs) {
            String role = "user".equals(m.role) ? "我" : "AI";
            String content = stripInternalMarkers(m.content);
            if (content.isEmpty()) continue;
            sb.append("[").append(role).append("] ").append(content).append("\n");
            privateCount++;
        }
        if (!gmMsgs.isEmpty()) {
            sb.append("\n=== 群聊记录（多人讨论）===\n");
            for (AppDatabase.GmMessage g : gmMsgs) {
                if ("system".equals(g.kind)) continue;
                sb.append("[").append(g.speaker == null ? "成员" : g.speaker).append("] ")
                        .append(g.content).append("\n");
                groupCount++;
            }
        }
        if (privateCount + groupCount < 5) return null;

        String dialogue = sb.toString();
        final int MAX_CHARS = 120000;
        if (dialogue.length() > MAX_CHARS) {
            dialogue = "（较早的对话已省略）\n" + dialogue.substring(dialogue.length() - MAX_CHARS);
        }
        return new PersonaDialogue(dialogue, privateCount, groupCount);
    }

    /** 画像落内存 + 偏好文件，并记下这次分析的条数与时间。 */
    private void persistPersonaProfile(String profile, int totalCount) {
        settings.personaProfile = profile;
        settings.personaDistilledMsgCount = totalCount;
        settings.personaLastDistillAt = System.currentTimeMillis();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("personaProfile", profile)
                .putInt("personaDistilledMsgCount", settings.personaDistilledMsgCount)
                .putLong("personaLastDistillAt", settings.personaLastDistillAt)
                .apply();
    }

    /** 蒸馏失败：复位标志，手动模式如实报错。 */
    private void failPersonaDistillation(Exception e, boolean manual) {
        personaDistilling = false;
        final String err = e.getMessage();
        runOnUiThread(() -> { if (manual) toast("蒸馏失败：" + err); });
    }

    private String stripInternalMarkers(String content) {
        if (content == null) return "";
        String c = content;
        int i = c.indexOf("@@");
        if (i >= 0) c = c.substring(0, i);
        return c.trim();
    }

    private void syncSelfPersonaToGroup() {
        try {
            if (groupChat == null) return;

            for (AppDatabase.GmRoom room : db.listGmRooms()) {
                for (AppDatabase.GmMember m : db.listGmMembers(room.id)) {
                    if (PersonaLibrary.SELF_PERSONA_NAME.equals(m.name)) {
                        m.prompt = PersonaLibrary.SELF_PERSONA_NAME + "的人格档案（自动蒸馏，随时间不断完善）：\n"
                                + settings.personaProfile;
                        m.roleDesc = "用户本人的思维分身（由对话自动蒸馏，默认不参与讨论）";
                        db.updateGmMember(m);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * 三个辅助模型（人格蒸馏 / 记忆整理 / 会话压缩）的思考档位按钮。
     *
     * 用户 2026-10-13：「记忆整理好像都没有会调节档位的思考档位的按钮」。
     * 档位值与 ReasoningNegotiator 一致（0 关 ~ 4 最高）；选择即时持久化到
     * settings 对应字段 + prefs，三个请求构建处再按各自字段调 applyReasoning。
     * 默认 0（关）——与改动前的行为一致（这几处原本都是 enable_thinking:false）。
     */
    private void bindAuxThinkButton(int buttonId, final String prefsKey, final String label) {
        final Button btn = findViewById(buttonId);
        if (btn == null) return;
        final java.util.function.IntSupplier cur = () -> {
            switch (prefsKey) {
                case "personaThinkLevel": return settings.personaThinkLevel;
                case "compactThinkLevel": return settings.compactThinkLevel;
                default: return settings.memoryThinkLevel;
            }
        };
        final java.util.function.IntConsumer save = lv -> {
            switch (prefsKey) {
                case "personaThinkLevel": settings.personaThinkLevel = lv; break;
                case "compactThinkLevel": settings.compactThinkLevel = lv; break;
                default: settings.memoryThinkLevel = lv; break;
            }
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt(prefsKey, lv).apply();
        };
        final Runnable refresh = () -> {
            int lv = ReasoningNegotiator.clampLevel(cur.getAsInt());
            btn.setText("🧠 思考档位：" + ReasoningNegotiator.levelName(lv));
        };
        refresh.run();
        btn.setOnClickListener(v -> showStyledListPicker(btn, label + " · 思考档位",
                ReasoningNegotiator.levelNames(),
                new String[ReasoningNegotiator.LEVEL_COUNT],
                ReasoningNegotiator.clampLevel(cur.getAsInt()), which -> {
                    save.accept(which);
                    refresh.run();
                    toast(label + "思考档位：" + ReasoningNegotiator.levelName(which) + "（已生效）");
                }));
    }

    private void updatePersonaStatusUi() {
        if (personaStatusText == null) return;
        StringBuilder sb = new StringBuilder();
        if (isBlank(settings.personaProfile)) {
            sb.append("尚未蒸馏。点「立即蒸馏」，模型会分析你的所有对话（单聊 + 群聊），");
            sb.append("提炼出你的思维方式（表达习惯 / 心智模型 / 决策规则 / 价值观）。");
        } else {
            sb.append("已蒸馏 ").append(settings.personaDistilledMsgCount).append(" 条对话");
            if (settings.personaLastDistillAt > 0) {
                sb.append("（")
                  .append(new java.text.SimpleDateFormat("M月d日 HH:mm", java.util.Locale.CHINA)
                          .format(new java.util.Date(settings.personaLastDistillAt)))
                  .append("）");
            }
            int preview = Math.min(200, settings.personaProfile.length());
            sb.append("\n\n档案预览：\n").append(settings.personaProfile, 0, preview);
            if (settings.personaProfile.length() > preview) sb.append("…");
        }
        personaStatusText.setText(sb.toString());
    }

    private void showPersonaProfile() {
        if (isBlank(settings.personaProfile)) {
            toast("还没有人格档案，先点「立即蒸馏」");
            return;
        }
        LinearLayout box = buildPersonaProfileCard();
        showPersonaProfileDialog(box);
    }

    private LinearLayout buildPersonaProfileCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(col(R.color.surface));
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), col(R.color.border));
        box.setBackground(bg);
        box.setPadding(dp(18), dp(18), dp(18), dp(14));
        box.addView(buildPersonaProfileHeader());
        ScrollView sv = new ScrollView(this);
        final TextView body = new TextView(this);
        body.setText(settings.personaProfile);
        body.setTextColor(col(R.color.text));
        body.setTextSize(13);
        body.setLineSpacing(dp(3), 1f);
        body.setTextIsSelectable(true);
        sv.addView(body);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.setMargins(0, dp(10), 0, 0);
        box.addView(sv, slp);
        box.addView(buildPersonaProfileCopyRow());
        return box;
    }

    private TextView buildPersonaProfileHeader() {
        TextView h = new TextView(this);
        h.setText("我的人格档案（四层结构）");
        h.setTextColor(col(R.color.text));
        h.setTextSize(16);
        h.setTypeface(null, android.graphics.Typeface.BOLD);
        return h;
    }

    private LinearLayout buildPersonaProfileCopyRow() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.END);
        Button copy = new Button(this);
        copy.setText("复制全文");
        copy.setTextColor(col(R.color.accent));
        copy.setTextSize(13);
        copy.setAllCaps(false);
        copy.setBackgroundResource(R.drawable.btn_ghost);
        copy.setMinHeight(0);
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("persona", settings.personaProfile));
            toast("已复制到剪贴板");
        });
        row.addView(copy);
        return row;
    }

    private void showPersonaProfileDialog(LinearLayout box) {
        final android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            android.view.WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = dialogWidthPx(0.92F);
            lp.height = (int) (getResources().getDisplayMetrics().heightPixels * 0.8f);
            dlg.getWindow().setAttributes(lp);
        }
        dlg.show();
    }

    private void confirmClearPersona() {
        if (isBlank(settings.personaProfile)) { toast("还没有档案"); return; }
        showStyledConfirm("清除人格档案",
                "将清除已蒸馏出的人格档案和进度，下次会从零开始重新学习。",
                "清除", true,
                () -> {
                    settings.personaProfile = "";
                    settings.personaDistilledMsgCount = 0;
                    settings.personaLastDistillAt = 0;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                            .putString("personaProfile", "")
                            .putInt("personaDistilledMsgCount", 0)
                            .putLong("personaLastDistillAt", 0)
                            .apply();
                    updatePersonaStatusUi();
                    toast("档案已清除");
                });
    }

    private void confirmClearAll() {
        showStyledConfirm("清空数据",
                "将删除全部通话记录、长期记忆、感知树（含归档）和已保存语音，无法恢复。",
                "清空", true,
                () -> {
                    db.clearAll();
                    deleteSavedAudio();
                    renderAllMessages();
                    loadMemoryUi();
                    toast("已清空");
                });
    }

    private void deleteSavedAudio() {
        File[] files = getFilesDir().listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.getName().startsWith("reply_")) {
                file.delete();
            }
        }
    }

    private long parseId(String value) {
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            return -1;
        }
    }

    private String formatDur(long ms) {
        return com.linyuan.app.core.DurationText.chip(ms);
    }

    String formatMessageTime(long millis) {
        return com.linyuan.app.core.RelativeTime.format(millis, System.currentTimeMillis());
    }

    private BrowserPanel browserPanel;

    private AmapMapPanel mapPanel;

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
        requestPermissionGroup("位置权限已授权", "android.permission.ACCESS_FINE_LOCATION");
    }

    private void requestActivityPermission() {
        requestPermissionGroup("运动权限已授权", "android.permission.ACTIVITY_RECOGNITION");
    }

    private void requestSmsPermission() {
        requestPermissionGroup("短信权限已授权", "android.permission.READ_SMS");
    }

    private void requestContactsPermissions() {
        requestPermissionGroup("联系人权限已授权", "android.permission.READ_CONTACTS",
                "android.permission.WRITE_CONTACTS", "android.permission.CALL_PHONE");
    }

    private void requestCalendarPermission() {
        requestPermissionGroup("日历权限已授权", "android.permission.READ_CALENDAR");
    }

    private void requestCallLogPermission() {
        requestPermissionGroup("通话记录权限已授权", "android.permission.READ_CALL_LOG");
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

    private boolean isLargeScreen() {
        return getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }

    private boolean isLandscape() {
        return getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }

    private boolean isWideLayout() {
        return isLandscape() && isLargeScreen();
    }

    private int contentMaxWidthPx() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        if (isWideLayout()) {

            return (int) (dm.widthPixels * 0.92F);
        }

        return Math.min(dm.widthPixels, dp(720));
    }

    private boolean tabletSettingsApplied = false;

    private final java.util.List<Object[]> settingsOriginalOrder = new java.util.ArrayList<>();

    private void applySettingsLayoutForOrientation() {
        if (isWideLayout()) {
            applyTabletSettingsLayout();
        } else {
            restoreSettingsSingleColumn();
        }
    }

    private void restoreSettingsSingleColumn() {
        if (!tabletSettingsApplied) return;
        View sv = findViewById(R.id.settingsContent);
        if (!(sv instanceof LinearLayout)) return;
        LinearLayout content = (LinearLayout) sv;
        try {
            content.removeAllViews();
            for (Object[] rec : settingsOriginalOrder) {
                View v = (View) rec[0];
                ViewGroup.LayoutParams lp = (ViewGroup.LayoutParams) rec[1];
                if (v == null) continue;
                if (lp != null) content.addView(v, lp); else content.addView(v);
            }
            tabletSettingsApplied = false;
        } catch (Throwable t) {
            android.util.Log.w("VC_TABLET", "设置页还原失败: " + t);
        }
    }

    private void applyTabletSettingsLayout() {
        if (!isWideLayout() || tabletSettingsApplied) return;
        View sv = findViewById(R.id.settingsContent);
        if (!(sv instanceof LinearLayout)) return;
        LinearLayout content = (LinearLayout) sv;
        try {

            TabletSettingsParts parts = collectTabletSettingsParts(content);
            if (parts == null) return;

            java.util.List<View> others = parts.others;

            settingsOriginalOrder.clear();
            for (int i = 0; i < content.getChildCount(); i++) {
                View c = content.getChildAt(i);
                settingsOriginalOrder.add(new Object[]{c, c.getLayoutParams()});
            }
            content.removeAllViews();

            addTabletEntryRows(content, parts.entries);

            addTabletColumns(content, parts.sections, parts.phone);

            if (parts.hint != null) content.addView(parts.hint);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, heightOf(parts.save));
            slp.topMargin = dp(14);
            content.addView(parts.save, slp);
            for (View o : others) content.addView(o);

            tabletSettingsApplied = true;
        } catch (Throwable t) {
            android.util.Log.w("VC_TABLET", "设置页两列布局失败（保持原样）: " + t);
        }
    }

    private static final class TabletSettingsParts {
        final java.util.List<View> entries;
        final java.util.List<View[]> sections;
        final View phone;
        final View hint;
        final View save;
        final java.util.List<View> others;

        TabletSettingsParts(java.util.List<View> entries, java.util.List<View[]> sections,
                            View phone, View hint, View save, java.util.List<View> others) {
            this.entries = entries;
            this.sections = sections;
            this.phone = phone;
            this.hint = hint;
            this.save = save;
            this.others = others;
        }
    }

    private TabletSettingsParts collectTabletSettingsParts(LinearLayout content) {
        // 感知树按钮 2026-10-17 搬去助手加号弹窗第三页，这里少了一个入口（5 → 4）。
        int[] entryIds = {R.id.memoryEntryButton, R.id.docsEntryButton,
                R.id.gmEntryButton, R.id.providerEntryButton};
        java.util.List<View> entries = new java.util.ArrayList<>();
        java.util.Set<View> claimed = new java.util.HashSet<>();
        for (int id : entryIds) {
            View x = content.findViewById(id);
            if (x != null && x.getParent() == content) { entries.add(x); claimed.add(x); }
        }
        String[] keys = {"switch", "model", "param", "persona", "voiceprint"};
        String[] titles = {"开关", "模型与 API", "参数", "自我蒸馏", "声纹"};
        java.util.List<View[]> sections = new java.util.ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            String k = keys[i];
            View h = content.findViewById(getResources().getIdentifier("collapseHeader_" + k, "id", getPackageName()));

            View shell = collapseContents.get(titles[i]);
            if (h != null && shell != null && h.getParent() == content && shell.getParent() == content) {
                sections.add(new View[]{h, shell});
                claimed.add(h);
                claimed.add(shell);
            }
        }
        View phone = (phoneAwareness != null && phoneAwareness.view().getParent() == content)
                ? phoneAwareness.view() : null;
        if (phone != null) claimed.add(phone);
        View hint = content.findViewById(R.id.settingsHint);
        if (hint != null && hint.getParent() == content) claimed.add(hint);
        View save = content.findViewById(R.id.saveSettingsButton);
        if (save != null && save.getParent() == content) claimed.add(save);

        if (entries.size() < 4 || sections.size() < 5 || save == null) return null;

        java.util.List<View> others = new java.util.ArrayList<>();
        for (int i = 0; i < content.getChildCount(); i++) {
            View c = content.getChildAt(i);
            if (!claimed.contains(c)) others.add(c);
        }
        return new TabletSettingsParts(entries, sections, phone, hint, save, others);
    }

    private void addTabletEntryRows(LinearLayout content, java.util.List<View> entries) {
        for (int i = 0; i < entries.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rlp.topMargin = dp(8);
            row.setLayoutParams(rlp);

            int h0 = heightOf(entries.get(i));
            LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, h0, 1F);
            row.addView(entries.get(i), c1);
            if (i + 1 < entries.size()) {
                LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(0, heightOf(entries.get(i + 1)), 1F);
                c2.setMarginStart(dp(8));
                row.addView(entries.get(i + 1), c2);
            } else {
                View spacer = new View(this);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, h0, 1F);
                sp.setMarginStart(dp(8));
                row.addView(spacer, sp);
            }
            content.addView(row);
        }
    }

    private void addTabletColumns(LinearLayout content, java.util.List<View[]> sections, View phone) {
        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(10);
        cols.setLayoutParams(clp);
        LinearLayout colL = new LinearLayout(this);
        colL.setOrientation(LinearLayout.VERTICAL);
        LinearLayout colR = new LinearLayout(this);
        colR.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F);
        LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F);
        lpR.setMarginStart(dp(10));
        cols.addView(colL, lpL);
        cols.addView(colR, lpR);

        LinearLayout[] target = {colL, colR, colL, colR, colL};
        for (int i = 0; i < sections.size(); i++) {
            LinearLayout col = target[Math.min(i, target.length - 1)];
            col.addView(sections.get(i)[0]);
            col.addView(sections.get(i)[1]);
        }
        if (phone != null) colR.addView(phone);
        content.addView(cols);
    }

    private int heightOf(View v) {
        ViewGroup.LayoutParams lp = v == null ? null : v.getLayoutParams();
        return lp == null ? ViewGroup.LayoutParams.WRAP_CONTENT : lp.height;
    }

    private void applyOrientationPolicy() {
        try {
            if (isLargeScreen()) {

                setRequestedOrientation(
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER);
            }
        } catch (Throwable ignored) { }
    }

    private void applyLargeScreenAdaptation() {
        View rootColumn = findViewById(R.id.rootColumn);
        if (rootColumn != null) {
            ViewGroup.LayoutParams lp = rootColumn.getLayoutParams();
            if (lp instanceof android.widget.FrameLayout.LayoutParams) {
                android.widget.FrameLayout.LayoutParams flp = (android.widget.FrameLayout.LayoutParams) lp;
                flp.width = isLargeScreen()
                        ? contentMaxWidthPx()
                        : ViewGroup.LayoutParams.MATCH_PARENT;
                flp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
                rootColumn.setLayoutParams(flp);
            }
        }

        View headerColumn = findViewById(R.id.headerColumn);
        if (headerColumn != null) {
            ViewGroup.LayoutParams hp = headerColumn.getLayoutParams();
            if (hp instanceof android.widget.FrameLayout.LayoutParams) {
                android.widget.FrameLayout.LayoutParams hflp = (android.widget.FrameLayout.LayoutParams) hp;
                if (isLargeScreen()) {
                    hflp.width = contentMaxWidthPx();
                    hflp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
                    headerColumn.setLayoutParams(hflp);
                } else {

                    hflp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
                    hflp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
                    headerColumn.setLayoutParams(hflp);
                }
            }
        }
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
        View decor = getWindow().getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (isDarkTheme()) {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    private boolean isDarkTheme() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("darkTheme", true);
    }

    private void setDarkTheme(boolean dark) {
        if (dark == isDarkTheme()) return;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("darkTheme", dark).apply();
        View root = findViewById(android.R.id.content);
        if (root != null) {
            root.animate().alpha(0f).setDuration(180).withEndAction(this::recreate).start();
        } else {
            recreate();
        }
    }

    private static boolean isIgnoringBatteryOptimizations(android.content.Context ctx) {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) ctx.getSystemService(POWER_SERVICE);
            if (pm == null) return false;
            return pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    private void showImeChannelDialog() {
        boolean enabled = LinYuanImeService.isEnabledInSystem(this);
        boolean canSilent = ImeSwitcher.canSwitchSilently(this);
        boolean isCurrent = LinYuanImeService.isCurrentInSystem(this);

        String summary = buildImeChannelSummary(enabled, canSilent, isCurrent);

        final java.util.List<String> actions = new java.util.ArrayList<>();
        final java.util.List<Runnable> runnables = new java.util.ArrayList<>();
        buildImeChannelActions(enabled, canSilent, actions, runnables);

        LinearLayout box = StyledDialog.card(this);
        box.addView(StyledDialog.title(this, "⌨️ 打字通道"));
        box.addView(StyledDialog.body(this, summary));
        final android.app.Dialog[] holder = new android.app.Dialog[1];
        addImeChannelActionButtons(box, actions, runnables, holder);
        addImeChannelCloseButton(box, holder);
        holder[0] = StyledDialog.show(this, box);
    }

    private String buildImeChannelSummary(boolean enabled, boolean canSilent, boolean isCurrent) {
        StringBuilder sb = new StringBuilder();
        sb.append("系统里已启用：").append(enabled ? "✅" : "❌");
        sb.append("\n能全自动切换输入法：").append(canSilent ? "✅" : "❌");
        sb.append("\n现在是当前输入法：").append(isCurrent ? "是" : "否");
        sb.append("\n打完自动切回：").append(settings.imeRestoreAfterTyping ? "是" : "否");
        if (enabled && canSilent) sb.append("\n\n一切就绪 ✅");
        return sb.toString();
    }

    private void buildImeChannelActions(boolean enabled, boolean canSilent,
                                        java.util.List<String> actions, java.util.List<Runnable> runnables) {
        if (!enabled) {
            actions.add("去开启打字通道");
            runnables.add(() -> ImeSwitcher.openImeSettings(this));
        }
        if (!canSilent) {
            actions.add("重新尝试自动切换授权");
            runnables.add(this::retryImeGrant);
        }
        actions.add(settings.imeRestoreAfterTyping ? "改成：打完不切回" : "改成：打完自动切回");
        runnables.add(this::toggleImeRestore);
        actions.add("立即切回我的输入法");
        runnables.add(this::switchImeBackNow);
        actions.add("测试一下能不能打进去");
        runnables.add(this::testImeChannel);
    }

    private void addImeChannelActionButtons(LinearLayout box, java.util.List<String> actions,
                                            java.util.List<Runnable> runnables, final android.app.Dialog[] holder) {
        for (int i = 0; i < actions.size(); i++) {
            final Runnable r = runnables.get(i);
            Button b = StyledDialog.ghostBtn(this, actions.get(i));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = dp(8);
            b.setLayoutParams(blp);
            b.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                if (r != null) r.run();
            });
            box.addView(b);
        }
    }

    private void addImeChannelCloseButton(LinearLayout box, final android.app.Dialog[] holder) {
        Button imeClose = StyledDialog.ghostBtn(this, "关闭");
        LinearLayout.LayoutParams imeCloseLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        imeCloseLp.topMargin = dp(12);
        imeClose.setLayoutParams(imeCloseLp);
        imeClose.setOnClickListener(v -> {
            if (holder[0] != null) holder[0].dismiss();
        });
        box.addView(imeClose);
    }

    private void retryImeGrant() {
        if (ImeSwitcher.canSwitchSilently(this)) {
            toast("✅ 已拿到权限，现在可以全自动切换输入法了");
            showImeChannelDialog();
            return;
        }
        String cmd = "adb shell pm grant " + getPackageName()
                + " android.permission.WRITE_SECURE_SETTINGS";
        StyledDialog.confirm(this, "还缺一个系统级权限",
                "自动切换输入法需要下面这条命令，用电脑执行一次：\n\n" + cmd
                        + "\n\n执行完点「重新尝试自动切换授权」。\n\n"
                        + "如果提示 SecurityException，先在 开发者选项 打开「USB 调试（安全设置）」，再执行一次。",
                "复制命令", false, () -> {
                    AssistantAccessibilityService.copyToClipboard(cmd);
                    toast("已复制，粘到电脑终端执行");
                });
    }

    private void toggleImeRestore() {
        settings.imeRestoreAfterTyping = !settings.imeRestoreAfterTyping;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("imeRestoreAfterTyping", settings.imeRestoreAfterTyping).apply();

        if (settings.imeRestoreAfterTyping) {
            toast("已设为：打完自动切回你的输入法");
        } else {
            toast("已设为：打完保留打字通道（你自己打字时需手动切回，面板里有「立即切回」）");
        }
        showImeChannelDialog();
    }

    private void switchImeBackNow() {

        LinYuanImeService svc = LinYuanImeService.instance();
        if (svc != null && svc.switchToUserImeNow()) {
            String saved = AppSettings.getSavedUserIme(this);
            toast("已切回你的输入法" + (saved == null || saved.isEmpty() ? "" : "（" + saved + "）"));
            return;
        }
        String saved = AppSettings.getSavedUserIme(this);
        if (saved == null || saved.isEmpty()) {
            toast("没记录过你原来的输入法，请到系统设置里手动切换");
        } else {
            toast("自动切回没成功（打字通道服务没在运行），请到系统设置里手动切换");
        }
    }

    private void testImeChannel() {
        if (!LinYuanImeService.isEnabledInSystem(this)) {
            toast("打字通道还没启用，请先点「去开启」在系统里勾选它");
            return;
        }
        toast("3 秒内请点到任意输入框（微信/备忘录都行），让光标出现…");
        new android.os.Handler(getMainLooper()).postDelayed(() -> bgExecute(() -> {
            String r = typeViaImeChannel("lin渊打字通道测试", 40);
            runOnUiThread(() -> toast(r != null && r.contains("\"success\":true")
                    ? "测试成功：字已经打进那个输入框了 ✅"
                    : "没打进去：" + (r == null ? "通道不可用" : r)));
        }), 3000);
    }

    private static void requestIgnoreBatteryOptimizations(android.app.Activity act) {
        try {
            Intent intent = new Intent(
                    android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    android.net.Uri.parse("package:" + act.getPackageName()));
            act.startActivity(intent);
        } catch (Exception e) {

            try {
                act.startActivity(new Intent(
                        android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e2) {
                android.widget.Toast.makeText(act,
                        "请手动到 设置→电池→应用耗电管理 里把「lin渊」设为不限制",
                        android.widget.Toast.LENGTH_LONG).show();
            }
        }
    }

    public void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    /** 记忆整理器的回调只注册一次；它跑在后台线程，回来时主线程弹公告。 */
    private void bindMemoryStoreBanner() {
        MemoryConsolidator.setStoreListener((added, updated) -> showTopBanner(
                updated > 0
                        ? "已记住 " + added + " 条、更新 " + updated + " 条"
                        : "已记住 " + added + " 条"));
    }

    /**
     * 屏幕顶部的小公告（用户 2026-10-15 定）：像通知一样从上方出现，2.6 秒后自动淡出。
     * 用于"记忆已入库"这类不需要用户操作、但要让他知道发生了的事。
     */
    void showTopBanner(String text) {
        try {
            if (isFinishing() || isDestroyed()) return;
            ViewGroup decor = (ViewGroup) getWindow().getDecorView();
            if (decor == null) return;

            final TextView tv = new TextView(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xF21E2433);
            bg.setCornerRadius(dp(14));
            tv.setBackground(bg);
            tv.setTextColor(0xFFFFFFFF);
            tv.setTextSize(13);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(16), dp(10), dp(16), dp(10));
            tv.setText(text);

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = dp(64);

            tv.setAlpha(0f);
            tv.setTranslationY(-dp(18));
            decor.addView(tv, lp);
            tv.animate().alpha(1f).translationY(0f).setDuration(180).start();

            tv.postDelayed(() -> tv.animate().alpha(0f).translationY(-dp(18))
                    .setDuration(220)
                    .withEndAction(() -> {
                        try { decor.removeView(tv); } catch (Throwable ignored) { }
                    }).start(), 2600);
        } catch (Throwable t) {
            android.util.Log.w("VC_MEMCONS", "顶部公告失败: " + t.getMessage());
        }
    }

    private void vibrate(long ms) {
        try {
            android.os.Vibrator vibrator = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(android.os.VibrationEffect.createOneShot(ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(ms);
            }
        } catch (Exception ignored) {}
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
        dshControl().unregisterDshReceiver();

        AutoReply.setUserInMainChat(false);

        setCurrentConversation(currentConversationId);

        if (cloudAsrEnabled) {
            cancelCloudRecording();
        } else if (isListening && recognizer != null) {
            isListening = false;
            if (waveform != null) waveform.setActive(false);
            try { recognizer.cancel(); } catch (Exception ignored) {}
        }

        FloatBallService.hideBallForForeground();

        try {
            final Context appCtx = getApplicationContext();
            SystemIslandService.get(this).setDesktopPersistent(true, () -> {

                if (!toggleCallFromOutside()) {
                    try { appCtx.startActivity(launchIntent(appCtx)); } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable t) {
            android.util.Log.w("VC_ISLAND", "退后台开桌面常驻失败: " + t);
        }

        try { if (mapPanel != null) mapPanel.onPause(); } catch (Throwable ignored) { }
    }

    private void setCallIslandActive(boolean active) {
        try {
            SystemIslandService sys = SystemIslandService.get(this);

            try {
                BrowserIslandView biv = sys.island();
                if (biv == null) biv = browserIsland();
                if (biv != null) biv.setInCall(active);
            } catch (Throwable ignored) { }
            if (active) {

                sys.enterSticky();
            } else {
                sys.exitStandby();
            }
        } catch (Throwable t) {
            android.util.Log.w("VC_ISLAND", "通话岛开关失败: " + t);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        try { applyLargeScreenAdaptation(); } catch (Throwable ignored) { }

        try { applySettingsLayoutForOrientation(); } catch (Throwable ignored) { }
        try {

            boolean generating = isGenerating;
            boolean onSettings = settingsPanel != null && settingsPanel.getVisibility() == View.VISIBLE;
            if (!generating && !onSettings) {
                renderAllMessages();
            }
        } catch (Throwable ignored) { }
    }

    @Override
    protected void onResume() {
        super.onResume();
        sCurrent = new java.lang.ref.WeakReference<>(this);
        dshControl().registerDshReceiver();
        bindMemoryStoreBanner();

        AutoReply.setUserInMainChat(true);

        maybeShowAutoReplyBlockedNotice();

        FloatBallService.hideBallForForeground();

        try {
            SystemIslandService.get(this).setDesktopPersistent(false, null);
        } catch (Throwable t) {
            android.util.Log.w("VC_ISLAND", "回前台关桌面常驻失败: " + t);
        }

        buildOrRefreshPhoneAwarenessUi();

        try { if (mapPanel != null) mapPanel.onResume(); } catch (Throwable ignored) { }

        // 回前台就补一轮未整理的（含之前失败的），不用等 2 分钟计时器。
        try { MemoryConsolidator.get(this, db).retrySweep(settings); } catch (Throwable ignored) { }
    }

    @Override
    protected void onDestroy() {
        releaseUiPanels();
        stopCallAndCapture();
        restoreAudioAndHandlers();
        releaseServicesAndEngines();
        shutdownExecutorsAndDb();

        if (sCurrent != null && sCurrent.get() == this) sCurrent = null;
        super.onDestroy();
    }

    /** 面板与系统岛：各自容错销毁，任何一块抛错都不影响后续收尾。 */
    private void releaseUiPanels() {
        dshControl().unregisterDshReceiver();

        try { if (browserPanel != null) browserPanel.destroy(); } catch (Throwable ignored) { }

        try { if (mapPanel != null) mapPanel.onDestroy(); } catch (Throwable ignored) { }

        try { SystemIslandService.get(this).onHostDestroyed(); } catch (Throwable ignored) { }
    }

    /** 通话与声纹采集：关标志、停 VAD、撤超时任务、停采集 VAD。 */
    private void stopCallAndCapture() {
        callSession().forceStop();

        vrCapturing = false;
        if (vrTimeoutRunnable != null) {
            mainHandler.removeCallbacks(vrTimeoutRunnable);
            vrTimeoutRunnable = null;
        }
        if (vrCaptureVad != null) {
            try { vrCaptureVad.stop(); } catch (Exception ignored) {}
            vrCaptureVad = null;
        }
    }

    /** 音频模式复位（外放关、回 NORMAL）与主线程消息清空。 */
    private void restoreAudioAndHandlers() {
        try {
            if (audioManager != null) {
                audioManager.setMode(AudioManager.MODE_NORMAL);
                audioManager.setSpeakerphoneOn(false);
            }
        } catch (Exception ignored) {}

        try { mainHandler.removeCallbacksAndMessages(null); } catch (Exception ignored) {}
    }

    /** 群聊、提示音、播报、识别器与 TTS 的释放。 */
    private void releaseServicesAndEngines() {
        if (groupChat != null) {
            try { groupChat.shutdown(); } catch (Exception ignored) {}
        }

        try { ChatNotifier.releaseTonePlayer(); } catch (Exception ignored) {}

        try { WorkSound.releaseAll(); } catch (Exception ignored) {}
        playback().stopPlayback();

        playback().shutdownStreamingSpeech();
        if (recognizer != null) {
            recognizer.destroy();
        }
        if (tts != null) {
            tts.shutdown();
        }
    }

    /** 后台线程池与数据库：最后关，前面的收尾可能还要落库。 */
    private void shutdownExecutorsAndDb() {
        if (executor != null) {
            executor.shutdownNow();
        }
        if (probeExecutor != null) {
            probeExecutor.shutdownNow();
            probeExecutor = null;
        }
        if (db != null) {
            db.close();
        }
    }
}
