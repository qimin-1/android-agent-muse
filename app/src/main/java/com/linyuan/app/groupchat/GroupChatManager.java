package com.linyuan.app.groupchat;

import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.VisionUserPrompt;
import com.linyuan.app.ui.MaskedFieldMenu;
import com.linyuan.app.ui.MarkdownRenderer;
import com.linyuan.app.ui.NestedLimitScrollView;
import com.linyuan.app.ui.MaxHeightScrollView;
import com.linyuan.app.FileProvider;
import com.linyuan.app.GroupDiscussService;
import com.linyuan.app.R;
import com.linyuan.app.assistant.DevRoleLibrary;
import com.linyuan.app.assistant.ExpertLibrary;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.assistant.TemplateLibrary;
import com.linyuan.app.voice.WorkSound;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.data.DraftStore;
import com.linyuan.app.data.AppDatabase;
import android.app.Activity;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Build.VERSION;
import android.provider.MediaStore.Downloads;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.View.MeasureSpec;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.R.id;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import org.json.JSONArray;
import org.json.JSONObject;

public class GroupChatManager {
   private final Activity activity;
   private final AppDatabase db;

   volatile AppSettings settings;
   private LinearLayout gmPanel;
   private FrameLayout content;
   private TextView titleText;
   private Button membersButton;
   private Button settingsButton;
   private Button adminButton;
   private Button backButton;
   private final Handler ui = new Handler(Looper.getMainLooper());
   private GmUiKit uiKit;
   private GmQaPanel qaPanel;
   private GmProviderPanel providerPanel;
   private GmUsagePanel usagePanel;
   private GmRolePickerPanel rolePickerPanel;
   private GmMemberPanel memberPanel;
   private GmBatchPanel batchPanel;
   private GmPlanPanel planPanel;
   private GmAdminModelPanel adminModelPanel;
   private GmFeedbackPanel feedbackPanel;
   private GmRoomSettingsPanel roomSettingsPanel;
   private GmRoomListPanel roomListPanel;
   private GmAdminPagePanel adminPagePanel;
   private GmRoomPagePanel roomPagePanel;
   private GmContextBuilder contextBuilder;
   private GmExportFlow exportFlow;
   private GmRoomCreatePanel roomCreate;
   private GmAdminToolHandler adminToolHandler;
   private GmAdminDb adminDb;

   private static final long LIVE_REPAINT_MS = 80L;
   private long liveLastRepaintAt = 0L;
   private boolean liveRepaintPosted = false;

   private void requestLiveRepaint() {
      long now = System.currentTimeMillis();
      long since = now - this.liveLastRepaintAt;
      if (since >= LIVE_REPAINT_MS) {
         this.liveLastRepaintAt = now;
         this.ui.post(this::repaintLiveFromBuffers);
         return;
      }
      if (this.liveRepaintPosted) return;
      this.liveRepaintPosted = true;
      this.ui.postDelayed(() -> {
         this.liveRepaintPosted = false;
         this.liveLastRepaintAt = System.currentTimeMillis();
         this.repaintLiveFromBuffers();
      }, LIVE_REPAINT_MS - since);
   }

   private final ExecutorService executor = Executors.newFixedThreadPool(5);

   private final ExecutorService discussExecutor =
           Executors.newFixedThreadPool(MAX_PARALLEL_ROOMS + 1);

   private volatile boolean shutDown = false;

   private void bgExecute(ExecutorService pool, Runnable task) {
      if (task == null || pool == null || this.shutDown) return;
      if (pool.isShutdown() || pool.isTerminated()) return;
      try {
         pool.execute(task);
      } catch (java.util.concurrent.RejectedExecutionException e) {
         android.util.Log.i("VC_GM", "后台任务在 shutdown 后到达，已丢弃: " + e.getMessage());
      }
   }

   private final java.util.concurrent.ConcurrentHashMap<Long, Integer> pendingStartTries =
           new java.util.concurrent.ConcurrentHashMap<>();

   private Convergence computeConvergence(long roomId, RoomRun run) {
      Convergence c = new Convergence();
      for (AppDatabase.GmMember m : this.db.listGmMembers(roomId)) {
         if (!m.active) continue;
         c.active++;
         if (m.confirmedRound > 0) {
            c.confirmed++;
         } else {
            c.notConfirmed.add(m.name);

            if (this.db.countGmTrailingThoughts(roomId, m.id) >= 2) c.notConfirmedButSilent2++;
         }
      }
      return c;
   }

   private List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> members) {
      return GmRoundPlan.orderMembers(members);
   }

   private List<AppDatabase.GmMember> computeMinority(long roomId, List<AppDatabase.GmMember> orderedMembers) {
      Convergence c = this.computeConvergence(roomId, this.roomRuns.get(roomId));
      return GmRoundPlan.minority(orderedMembers, c.confirmed, c.notConfirmed);
   }

   private String buildPullableNames(long roomId, RoomRun run) {
      if (run == null || !run.minorityPhase) return null;
      List<AppDatabase.GmMember> all = this.orderMembersForRound(this.db.listGmMembers(roomId));
      StringBuilder sb = new StringBuilder();
      Convergence c = this.computeConvergence(roomId, run);
      for (AppDatabase.GmMember m : all) {
         if (!m.active) continue;
         if (c.notConfirmed.indexOf(m.name) >= 0) continue;
         if (run.pulledMemberIds.contains(m.id)) continue;
         sb.append(m.name).append("\n");
      }
      return sb.length() == 0 ? null : sb.toString();
   }

   private final java.util.concurrent.ConcurrentHashMap<Long, RoomRun> roomRuns = new java.util.concurrent.ConcurrentHashMap<>();

   private static final int MAX_PARALLEL_ROOMS = 20;

   private static final int INSTANT_QUESTION_FROM_ROUND = 3;

   private static final int MINORITY_SPLIT_FROM_ROUND = 3;

   private static final long ADMIN_TAKEOVER_WAIT_MS = 600000L;

   private static final int MAX_ADMIN_TAKEOVER = 2;

   private static final java.util.Random RANDOM = new java.util.Random();

   private android.os.PowerManager.WakeLock discussWakeLock;

   private void acquireDiscussWakeLock() {
      try {
         if (this.discussWakeLock != null && this.discussWakeLock.isHeld()) return;
         android.os.PowerManager pm = (android.os.PowerManager)
                 this.activity.getSystemService(android.content.Context.POWER_SERVICE);
         if (pm == null) return;
         if (this.discussWakeLock == null) {
            this.discussWakeLock = pm.newWakeLock(
                    android.os.PowerManager.PARTIAL_WAKE_LOCK, "linyuan:group_discuss");
            this.discussWakeLock.setReferenceCounted(false);
         }

         this.discussWakeLock.acquire(6 * 3600_000L);
         android.util.Log.i("VC_GM", "已申请唤醒锁（熄屏后讨论继续）");

         GroupDiscussService.start(this.activity.getApplicationContext());
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "申请唤醒锁失败: " + e.getMessage());
      }
   }

   private final java.util.Set<String> bgWorkActive =
           java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

   private void beginBgWork(String who) {
      boolean first;
      synchronized (this.bgWorkActive) {
         first = this.bgWorkActive.isEmpty();
         this.bgWorkActive.add(who);
      }
      if (first) this.acquireDiscussWakeLock();
   }

   private void endBgWork(String who) {
      boolean none;
      synchronized (this.bgWorkActive) {
         this.bgWorkActive.remove(who);
         none = this.bgWorkActive.isEmpty();
      }
      if (none) this.releaseDiscussWakeLock();
   }

   private void releaseDiscussWakeLock() {
      try {
         if (this.discussWakeLock != null && this.discussWakeLock.isHeld()) {
            this.discussWakeLock.release();
            android.util.Log.i("VC_GM", "已释放唤醒锁");
         }

         GroupDiscussService.stop(this.activity.getApplicationContext());
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "释放唤醒锁失败: " + e.getMessage());
      }
   }

   private RoomRun runOf(long roomId) {
      return this.roomRuns.computeIfAbsent(roomId, k -> new RoomRun());
   }

   private void restoreMinorityIfNeeded(long roomId, RoomRun run, int startRound) {
      if (run == null || run.minorityPhase) return;
      if (startRound < MINORITY_SPLIT_FROM_ROUND) return;
      List<AppDatabase.GmMember> orderedAll = this.orderMembersForRound(this.db.listGmMembers(roomId));
      List<AppDatabase.GmMember> minority = this.computeMinority(roomId, orderedAll);
      if (minority.isEmpty()) return;
      run.minorityPhase = true;
      run.minorityStartRound = startRound;
      android.util.Log.i("VC_GM", "续跑恢复少数派续议 room=" + roomId
              + " round=" + startRound + " minority=" + minority.size());
   }

   private boolean isRoomRunning(long roomId) {
      return roomId > 0L && this.roomRuns.containsKey(roomId);
   }


   private int roomStatusOf(long roomId) {
      boolean exportDone = false;
      try {
         AppDatabase.GmRoom r = this.db.getGmRoom(roomId);
         exportDone = r != null && "done".equals(r.exportState);
      } catch (Exception ignored) { }
      boolean running = this.isRoomRunning(roomId);

      int pendingQ = 0;
      try { pendingQ = this.db.countGmUnansweredQuestions(roomId); } catch (Exception ignored) { }
      boolean allConfirmed = running && this.isRoomDelivered(roomId);
      return GmRoomStatus.of(exportDone, running, pendingQ, allConfirmed);
   }

   private boolean isRoomDelivered(long roomId) {
      Convergence c = this.computeConvergence(roomId, this.roomRuns.get(roomId));
      return c.active > 0 && c.confirmed == c.active;
   }

   private final java.util.List<Runnable> roomTypeRunnables = new java.util.ArrayList<>();

   private void stopRoomTypeAnimations() {
      for (Runnable r : this.roomTypeRunnables) this.ui.removeCallbacks(r);
      this.roomTypeRunnables.clear();
   }

   private void startRoomTypewriter(TextView tv, String fullText) {
      final int[] idx = new int[]{0};
      final Runnable tick = new Runnable() {
         public void run() {
            if (GroupChatManager.this.currentPage != 0 || !GroupChatManager.this.isVisible()) return;
            if (idx[0] <= fullText.length()) {
               tv.setText(fullText.substring(0, idx[0]));
               idx[0]++;
               GroupChatManager.this.ui.postDelayed(this, 180L);
            } else {
               idx[0] = 0;
               GroupChatManager.this.ui.postDelayed(this, 1000L);
            }
         }
      };
      this.roomTypeRunnables.add(tick);
      this.ui.post(tick);
   }

   private boolean isRoomStopped(long roomId) {
      RoomRun r = this.roomRuns.get(roomId);
      return r == null || r.stop.get();
   }

   private volatile boolean running = false;

   private volatile long runningRoomId = 0L;
   private long currentRoomId = 0L;
   private Runnable onExitToSettings = () -> {
   };
   private int pageBeforeSub = 1;
   private int currentPage = 0;

   private FrameLayout renderTarget;
   private boolean inHub = false;
   private int hubTab = 3;
   private FrameLayout hubBody;
   private Button[] hubTabButtons;
   private static final String[][] DEFAULT_EXPERTS = ExpertLibrary.EXPERTS;


   static final String DEV_GLOBAL_RULES = "【本群目的】用户说出想做什么软件/系统/小程序，各角色围绕它讨论出一份**可直接交给开发执行的实施方案**。\n【讨论纪律】\n1. 按阶段推进：先定「做什么、给谁用、核心功能」→ 再定「技术方案与架构」→ 再打磨「界面与交互设计」→ 最后做「安全、合规、上线与验收」。\n2. 不要跳步：方案还没定就讨论资质、备案、安全加固，是浪费时间——后面还会改，之前的结论会作废。\n3. 每个角色发言必须**具体到别人能照着做**：说清楚是什么、放哪里、长什么样、点了会怎样、为什么这么选。\n4. 指出问题时给可执行的修改方案，不要只说「不行」；不同意见要摆出取舍（成本/工期/风险）。\n5. 涉及外部事实（平台规则、资质要求、价格、技术版本）一律**联网核实**，不凭记忆编造。\n6. 人性化与可用性是硬要求：布局别拥挤、对比度要够（严禁白字白底）、危险操作必须有二次确认、返回层级要清晰。\n7. **分清「讨论」与「提问」两种输出，不要混淆**：\n   · **讨论的受众是其他专家，不是用户** —— 讨论本身才是这个群的核心价值，靠的是你们相互挑错、相互补全、把方案打磨到能落地。**绝不能因为「用户可能不看」就写简短、省细节**；恰恰相反，用户不看过程，所以方案更必须在讨论里做扎实（最终交给他的是讨论的产物，不是过程）。\n   · **提问的受众是用户** —— 他不会逐条读讨论（产出太快太多，看不过来），所以凡是需要他拍板的事（选方向、定边界、确认预算/资质、选平台…）**必须调用 ask_user 工具**，否则他不知道你们在等他决定，讨论会空转；不值得他决策的别去问，不要打扰。\n   · ⚠️ **只有调用了 ask_user 工具才算提问**：在发言正文里写「我要提一个问题」「这个问题需要用户拍板」这类话，系统不会把它变成提问，同伴却会以为你在等用户回答，全群白白空等。要问就调工具；不打算调工具就别在正文里写这种话。\n   · 能列选项的一律给选项，且选项要**具体到他能不看讨论就做决定**（如「按月 29.9 元 / 按次 0.5 元」比「方案 A / 方案 B」有用得多）。\n【最终产出】讨论充分后，由「技术文档师」汇总一份实施方案，包含：需求与范围、技术选型与架构、数据与接口设计、界面与交互明细（逐页面逐按钮）、阶段计划、风险与对策、验收标准。";

   static final String SCENE_GLOBAL_RULES =
           "【讨论纪律】\n"
         + "1. 每个角色只贡献**你自己专业范围内**的判断，不要越界替别人下结论，也不要综合所有人的视角写大而全的东西。\n"
         + "2. 发言要具体到能照着做：给出依据、数字、边界条件；指出问题时同时给可执行的修改方案。\n"
         + "3. 不要重复别人已说过的内容；只在你有实质补充、质疑或需要回应时发言。\n"
         + "4. 涉及外部事实（政策、价格、平台规则、最新数据）一律**联网核实**，不凭记忆编造。\n"
         + "5. 需要用户拍板的事（选方向、定边界、确认预算/资质）走 ask_user 工具提问，不要只在讨论里说。";

   static final String PERSONAL_GLOBAL_RULES =
           "【本群目的】用户说出想做什么软件/系统/小程序，各角色围绕它讨论出一份**可直接交给开发执行的实施方案**。\n"

         + "【本群阵容】这是用户自己选定的一套核心班底，全部参与讨论。\n"
         + "【讨论纪律】\n"
         + "1. 按阶段推进：先定「做什么、给谁用、核心功能」→ 再定「技术方案与架构」→ 再打磨「界面与交互设计」→ 最后做「安全、上线与验收」。\n"
         + "2. 每个角色发言必须**具体到别人能照着做**：说清楚是什么、放哪里、长什么样、点了会怎样、为什么这么选。\n"
         + "3. 指出问题时给可执行的修改方案，不要只说「不行」；不同意见要摆出取舍（成本/工期/风险）。\n"
         + "4. 涉及外部事实（平台规则、价格、技术版本）一律**联网核实**，不凭记忆编造。\n"
         + "5. 人性化与可用性是硬要求：布局别拥挤、对比度要够（严禁白字白底）、危险操作必须有二次确认、返回层级要清晰。\n"
         + "【最终产出】讨论充分后，由「技术文档师」汇总一份实施方案，包含：需求与范围、技术选型与架构、"
         + "数据与接口设计、界面与交互明细（逐页面逐按钮）、阶段计划、风险与对策、验收标准。";
   private ScrollView chatScroll;
   private LinearLayout chatList;
   private AiClient.ToolHandler webToolHandler;
   private AttachListener attachListener;
   private GmLiveMemberCard liveCard;

   private GmLiveMemberCard liveCard() {
      if (liveCard == null) liveCard = new GmLiveMemberCard(liveCardHost());
      return liveCard;
   }

   private GmLiveMemberCard.Host liveCardHost() {
      return new GmLiveMemberCard.Host() {
         public Activity activity() { return GroupChatManager.this.activity; }

         public int dp(int value) { return GroupChatManager.this.dp(value); }

         public int col(int colorRes) { return GroupChatManager.this.col(colorRes); }

         public TextView sectionTag(String text, int color) {
            return GroupChatManager.this.sectionTag(text, color);
         }

         public View wrapScroll(View body, int maxHeightDp) {
            return GroupChatManager.this.wrapMemberScroll(body, maxHeightDp);
         }

         public ViewGroup chatList() { return GroupChatManager.this.chatList; }
      };
   }
   private static final int RENDER_MAX_MSGS = 60;

   private int renderMsgLimit = RENDER_MAX_MSGS;

   private int exportThinkLevel = 0;

   private volatile long refineRoomId = 0L;
   private GmRefineLivePanel refineLivePanel;
   private GmInquiryPanel inquiryPanel;
   private GmMessageCard messageCard;

   private final AtomicBoolean exportCancel = new AtomicBoolean(false);
   private volatile boolean exportRunning = false;
   private volatile long exportLiveRoomId = 0L;
   private TextView chatJumpArrow;
   private volatile boolean userReadingHistory = false;

   private volatile boolean chatUserTouching = false;

   private volatile boolean rebuildingChat = false;

   private final java.util.HashMap<Long, RoomLiveBuf> liveBufs = new java.util.HashMap<>();

   private RoomLiveBuf bufOf(long roomId) {
      RoomLiveBuf b = this.liveBufs.get(roomId);
      if (b == null) {
         b = new RoomLiveBuf();
         this.liveBufs.put(roomId, b);
      }
      return b;
   }

   private static void clearBuf(RoomLiveBuf b) {
      b.content.setLength(0);
      b.thought.setLength(0);
      b.tool.setLength(0);
   }

   private void resetRoomBuf(long roomId) {
      if (roomId <= 0L) this.liveBufs.clear();
      else this.liveBufs.remove(roomId);
   }

   private volatile long viewRoomId = 0L;

   private Button confirmButton;

   private final java.util.Set<Long> expandedMsgIds = java.util.Collections.synchronizedSet(new java.util.HashSet<Long>());

   private final java.util.Set<String> expandedSections = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

   private Runnable providerEditorDone = null;

   public GroupChatManager(Activity activity, AppDatabase db, AppSettings settings) {
      this.activity = activity;
      this.db = db;
      this.settings = settings;
   }

   public void setOnExitToSettings(Runnable r) {
      this.onExitToSettings = r == null ? () -> {
      } : r;
   }

   public void setSettings(AppSettings s) {
      if (s != null) this.settings = s;
   }

   public void bind() {
      this.gmPanel = (LinearLayout)this.activity.findViewById(id.gmPanel);
      this.content = (FrameLayout)this.activity.findViewById(id.gmContent);
      this.renderTarget = this.content;
      this.titleText = (TextView)this.activity.findViewById(id.gmTitleText);

      this.membersButton = (Button)this.activity.findViewById(id.gmMembersButton);
      this.adminButton = (Button)this.activity.findViewById(id.gmAdminButton);
      this.settingsButton = (Button)this.activity.findViewById(id.gmSettingsButton);
      this.backButton = (Button)this.activity.findViewById(id.gmBackButton);
      if (this.backButton != null) {
         this.backButton.setOnClickListener((v) -> this.handleBack());
      }

      if (this.confirmButton != null) {
         this.confirmButton.setOnClickListener((v) -> this.showConfirmList());
      }

      if (this.membersButton != null) {
         this.membersButton.setOnClickListener((v) -> {
            this.pageBeforeSub = 1;
            this.showSettingsHub(0);
         });
      }

      if (this.adminButton != null) {
         this.adminButton.setOnClickListener((v) -> this.showAdminPage());
      }

      if (this.settingsButton != null) {
         this.settingsButton.setOnClickListener((v) -> {
            this.pageBeforeSub = 1;
            this.showSettingsHub(3);
         });
      }

   }

   public void show() {
      if (this.gmPanel != null) {
         this.gmPanel.setVisibility(0);
         this.gmPanelVisible = true;
         this.setTopBarVisible(false);
         this.showRoomList();
      }
   }

   private void setTopBarVisible(boolean visible) {
      View bar = this.activity.findViewById(id.settingsBackBar);
      if (bar != null) {
         bar.setVisibility(visible ? 0 : 8);
      }

   }

   private void syncTopBarTitle(String text) {
   }

   public boolean handleBack() {
      if (!this.isVisible()) {
         return false;
      } else {
         switch (this.currentPage) {
            case 1:
               this.showRoomList();
               return true;
            case 2:
            case 3:
               if (this.pageBeforeSub == 1 && this.currentRoomId > 0L) {
                  this.openRoom(this.currentRoomId);
               } else {
                  this.showRoomList();
               }

               return true;
            case 4:
               this.showRoomList();
               return true;
            case 5:
               if (this.pageBeforeSub == 3 && this.currentRoomId > 0L) {
                  this.showRoomSettings();
               } else if (this.currentRoomId > 0L) {
                  this.openRoom(this.currentRoomId);
               } else {
                  this.showRoomList();
               }

               return true;
            case 6:

               this.showRoomList();
               return true;
            case 7:

               if (this.currentRoomId > 0L) {
                  this.openRoom(this.currentRoomId);
               } else {
                  this.showRoomList();
               }
               return true;
            default:
               this.hide();
               this.onExitToSettings.run();
               return true;
         }
      }
   }

   public void hide() {
      if (this.gmPanel != null) {
         this.gmPanel.setVisibility(8);
         this.gmPanelVisible = false;
      }

      this.setTopBarVisible(true);
   }

   private volatile boolean gmPanelVisible = false;

   public boolean isVisible() {
      return this.gmPanelVisible;
   }

   void showToast(String s) { uiKit().showToast(s); }

   private static volatile boolean archiveBackfilled = false;

   private void backfillArchiveOnce() {
      if (archiveBackfilled) return;
      archiveBackfilled = true;
      this.bgExecute(this.executor, () -> {
         try {
            this.db.backfillGmQaArchiveFromInquiries();
         } catch (Exception e) {
            android.util.Log.w("VC_GM", "补档用户信息库失败: " + e.getMessage());
         }
      });
   }

   private void showRoomList() { roomList().showRoomList(); }

   private GmRoomFactory roomFactory;

   private void createRoomFromTemplate(String[] tpl) { rooms().createRoomFromTemplate(tpl); }

   private void createRoomFromCustomTemplate(AppDatabase.GmCustomTemplate ct) {
      rooms().createRoomFromCustomTemplate(ct);
   }

   private String buildCelebrityPrompt(String[] personaRow) { return rooms().buildCelebrityPrompt(personaRow); }

   private GmRoomFactory rooms() {
      if (this.roomFactory == null) this.roomFactory = new GmRoomFactory(this, this.activity, this.db);
      return this.roomFactory;
   }

   private void announcePhaseIfNeeded(long roomId, int round) {
      AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
      int budget = room == null || room.contextLimit <= 0 ? 1000000 : room.contextLimit;
      int usedPct = (int) Math.min(100L, this.estimateRoomTokens(roomId) * 100L / Math.max(1, budget));
      RoomRun run = this.runOf(roomId);
      Convergence conv = this.computeConvergence(roomId, run);
      int wantPhase = conv.phase(usedPct);
      if (wantPhase == 0) return;

      if (run.announcedPhases.contains(wantPhase)) return;

      int memberPhaseNow = GmPhaseNotice.memberPhaseFor(wantPhase);
      List<AppDatabase.GmMember> members = this.db.listGmMembers(roomId);

      List<String> pending = GmPhaseNotice.pendingNames(members, memberPhaseNow);

      String stageName = Convergence.phaseName(wantPhase);
      String marker = GmPhaseNotice.marker(stageName);

      try {
         for (AppDatabase.GmMessage gm : this.db.listGmMessages(roomId, 400)) {
            if ("system".equals(gm.kind) && gm.content != null && gm.content.contains(marker)) {
               run.announcedPhases.add(wantPhase);
               return;
            }
         }
      } catch (Exception ignored) { }
      run.announcedPhases.add(wantPhase);

      this.db.insertGmMessage(roomId, 0L, "系统", "\ud83d\udccc",
              GmPhaseNotice.text(stageName, conv.confirmed, conv.active, pending),
              false, "system", 0);
   }


   private GmTemplatePanel templatePanel;

   private GmTemplatePanel templates() {
      if (this.templatePanel == null) {
         this.templatePanel = new GmTemplatePanel(new GmTemplatePanel.Host() {
            public void createRoomFromTemplate(String[] tpl) { GroupChatManager.this.createRoomFromTemplate(tpl); }
            public void createRoomFromCustomTemplate(AppDatabase.GmCustomTemplate ct) {
               GroupChatManager.this.createRoomFromCustomTemplate(ct);
            }
         }, this.activity, this.db, this.uiKit());
      }
      return this.templatePanel;
   }

   private void showTemplatePicker() { templates().showTemplatePicker(); }

   private void confirmDeleteRoom(AppDatabase.GmRoom r) {
      LinearLayout box = this.dialogBox("删除群聊", "将删除「" + (r.title == null ? "群聊" : r.title) + "」及其全部成员和消息，无法恢复。");
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(16), 0, 0);
      row.setLayoutParams(rlp);
      Button cancel = this.ghostButton("取消");
      Button ok = this.primaryButton("删除", this.col(color.danger));
      ok.setBackgroundResource(drawable.btn_danger);
      row.addView(cancel);
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      box.addView(row);
      Dialog dlg = this.showDialog(box);
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {

         this.stopDiscussion(r.id);

         this.resetRoomBuf(r.id);
         if (this.viewRoomId == r.id) {
            this.detachLiveMemberCard();
         }
         this.db.deleteGmRoom(r.id);
         dlg.dismiss();
         this.showRoomList();
      });
   }

   void openRoom(long roomId) { roomPage().openRoom(roomId); }

   public void setWebToolHandler(AiClient.ToolHandler h) {
      this.webToolHandler = h;
   }

   private String handleAdminTool(long roomId, String name, org.json.JSONObject args) throws Exception {
      return adminTools().handleAdminTool(roomId, name, args);
   }

   private String handleGroupTool(long roomId, String name, org.json.JSONObject args) throws Exception {
      return this.handleGroupTool(roomId, name, args, null);
   }

   private String handleGroupTool(long roomId, String name, org.json.JSONObject args,
                                  String citeOwnerOverride) throws Exception {
      return this.groupTools().handle(roomId, name, args, citeOwnerOverride);
   }

   private GmGroupToolHandler groupToolHandler;
   private GmGroupDb groupDb;

   private GmGroupDb groupDb() {
      if (this.groupDb == null) {
         this.groupDb = new GmGroupDb(this.db);
      }
      return this.groupDb;
   }

   private GmGroupToolHandler groupTools() {
      if (this.groupToolHandler == null) {
         this.groupToolHandler = new GmGroupToolHandler(new GmGroupToolHandler.Host() {
            public GmGroupToolHandler.Db db() { return GroupChatManager.this.groupDb(); }

            public long speakingMemberId(long roomId) {
               Long v = GroupChatManager.this.roomSpeakMemberId.get(roomId);
               return v == null ? 0L : v;
            }

            public String currentSpeakerName(long roomId) {
               return GroupChatManager.this.currentSpeakerName(roomId);
            }

            public String buildQuestionBoard(long roomId, boolean includeAnswered) {
               return GroupChatManager.this.buildQuestionBoard(roomId, includeAnswered);
            }

            public AiClient.ToolHandler webToolHandler() {
               return GroupChatManager.this.webToolHandler;
            }

            public void logWarn(String tag, String msg) { android.util.Log.w(tag, msg); }
         });
      }
      return this.groupToolHandler;
   }

   private final java.util.concurrent.ConcurrentHashMap<Long, Long> roomSpeakMemberId =
           new java.util.concurrent.ConcurrentHashMap<>();

   private String currentSpeakerName(long roomId) {
      Long boxed = this.roomSpeakMemberId.get(roomId);
      long mid = boxed == null ? 0L : boxed;
      if (mid <= 0L) return null;
      try {
         for (AppDatabase.GmMember m : this.db.listGmMembers(roomId)) {
            if (m.id == mid) return m.name == null ? "成员" : m.name;
         }
      } catch (Exception ignored) { }
      return "成员";
   }

   public void setAttachListener(AttachListener l) {
      this.attachListener = l;
   }

   public void appendToInput(EditText target, String text) {
      if (target != null) {
         target.setText(target.getText().toString() + text);
         target.setSelection(target.getText().length());
      }
   }

   private void saveDraft(String key, String text) {
      DraftStore.save(this.activity, key, text);
   }

   private void bindDraft(final EditText et, final String key) {
      DraftStore.bind(et, this.activity, key);
   }

   private ScrollView wrapMemberScroll(View body, int maxHeightDp) {
      NestedLimitScrollView sv = new NestedLimitScrollView(this.activity);
      sv.setMaxHeightPx(this.dp(maxHeightDp));
      sv.addView(body, new FrameLayout.LayoutParams(-1, -2));
      body.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
         if (b != ob || t != ot) {
            sv.post(() -> {
               if (!sv.isUserTouching()) {
                  sv.fullScroll(130);
               }

            });
         }

      });
      return sv;
   }

   private void appendLiveMemberTool(long roomId, String name, String avatar, String line, boolean isStart) {
      if (line != null && !line.isEmpty()) {

         if (isStart) {
            try { WorkSound.play(this.activity, WorkSound.EV_TOOL, false); } catch (Exception ignored) {}
         }
         this.ui.post(() -> {

            if (this.isRoomStopped(roomId)) return;
            RoomLiveBuf buf = this.bufOf(roomId);

            if (buf.memberName != null && !buf.memberName.equals(name)) {
               clearBuf(buf);
               this.detachCardForSwitch(roomId);
            }
            buf.memberName = name;
            if (buf.tool.length() > 0) buf.tool.append("\n");
            buf.tool.append(line);
            if (this.viewRoomId != roomId || this.chatList == null) return;

            this.ensureLiveMemberCard(name, avatar);

            this.requestLiveRepaint();
            this.followLiveScrollIfWatching();
         });
      }
   }

   private void detachLiveMemberCard() {
      liveCard().detach();
   }

   private void detachCardForSwitch(long roomId) {
      if (this.viewRoomId != roomId) return;
      liveCard().detachFromParent();
      this.detachLiveMemberCard();
   }

   private void ensureLiveMemberCard(String name, String avatar) {
      boolean roleChanged = liveCard().name() != null && name != null && !name.equals(liveCard().name());
      if (roleChanged) {

         RoomLiveBuf b = this.liveBufs.get(this.viewRoomId);
         if (b != null) clearBuf(b);
      }
      if (liveCard().ensure(name, avatar)) {
         this.repaintLiveFromBuffers();
      }
   }

   private void repaintLiveFromBuffers() {

      RoomLiveBuf buf = this.viewRoomId > 0L ? this.liveBufs.get(this.viewRoomId) : null;
      String think = buf == null ? "" : buf.thought.toString();
      String tool = buf == null ? "" : buf.tool.toString();
      String all = buf == null ? "" : buf.content.toString();

      liveCard().render(think, tool, all);
   }

   private TextView sectionTag(String text, int color) {
      TextView t = new TextView(this.activity);
      t.setText(text);
      t.setTextColor(color);
      t.setTextSize(11.0F);
      t.setTypeface((Typeface)null, 1);
      t.setPadding(0, this.dp(6), 0, this.dp(2));
      t.setVisibility(8);
      return t;
   }

   private void appendLiveMemberContent(long roomId, String name, String avatar, String delta) {
      if (delta == null || delta.isEmpty()) return;

      try { WorkSound.play(this.activity, WorkSound.EV_REPLY, false); } catch (Exception ignored) {}
      this.ui.post(() -> {

         if (this.isRoomStopped(roomId)) return;
         RoomLiveBuf buf = this.bufOf(roomId);

         if (buf.memberName != null && !buf.memberName.equals(name)) {
            clearBuf(buf);
            this.detachCardForSwitch(roomId);
         }
         buf.memberName = name;
         buf.content.append(delta);

         if (this.viewRoomId != roomId || this.chatList == null) return;

         this.ensureLiveMemberCard(name, avatar);

         this.requestLiveRepaint();

         this.followLiveScrollIfWatching();
      });
   }

   private void flushLiveBuffersToChat() {
      this.ui.post(() -> {
         if (this.chatList == null || this.viewRoomId <= 0L) return;

         RoomLiveBuf buf = this.liveBufs.get(this.viewRoomId);
         if (buf == null) return;
         if (buf.content.length() == 0 && buf.thought.length() == 0 && buf.tool.length() == 0) {
            return;
         }

         String who = buf.memberName != null ? buf.memberName : liveCard().name();
         if (who == null) return;
         this.ensureLiveMemberCard(who, null);
         this.repaintLiveFromBuffers();
      });
   }

   private void appendLiveMemberText(long roomId, String name, String avatar, String delta, boolean isThought) {
      if (delta != null && !delta.isEmpty()) {

         if (isThought) {
            try { WorkSound.play(this.activity, WorkSound.EV_THINK, false); } catch (Exception ignored) {}
         }
         this.ui.post(() -> {

            if (this.isRoomStopped(roomId)) return;
            RoomLiveBuf buf = this.bufOf(roomId);

            if (buf.memberName != null && !buf.memberName.equals(name)) {
               clearBuf(buf);
               this.detachCardForSwitch(roomId);
            }
            buf.memberName = name;

            if (isThought) {
               buf.thought.append(delta);
            } else {
               buf.content.append(delta);
            }
            if (this.viewRoomId != roomId || this.chatList == null) return;

            this.ensureLiveMemberCard(name, avatar);

            this.requestLiveRepaint();

            this.followLiveScrollIfWatching();
         });
      }
   }

   private void discardLiveMemberRound(long roomId, String reason) {
      this.ui.post(() -> {

         RoomLiveBuf buf = this.liveBufs.get(roomId);
         if (buf != null) clearBuf(buf);
         this.liveRepaintPosted = false;
         this.liveLastRepaintAt = 0L;
         if (this.viewRoomId == roomId) {

            liveCard().detachFromParent();
            this.detachLiveMemberCard();
            if (reason != null) this.showToast(reason);
         }
      });
   }

   private void clearLiveMemberCard(long roomId) {
      this.ui.post(() -> {

         this.liveRepaintPosted = false;
         this.liveLastRepaintAt = 0L;
         this.repaintLiveFromBuffers();
         this.resetRoomBuf(roomId);
         if (this.viewRoomId != roomId) return;
         liveCard().detachFromParent();
         this.detachLiveMemberCard();
      });
   }

   private void refreshConfirmButton() {
      if (this.confirmButton == null) return;
      final long roomId = this.currentRoomId;
      if (roomId <= 0) return;
      int active = 0, confirmed = 0;
      try {
         Convergence c = this.computeConvergence(roomId, this.roomRuns.get(roomId));
         active = c.active;
         confirmed = c.confirmed;
      } catch (Exception ignored) { }
      final int a = active, cf = confirmed;
      this.ui.post(() -> {
         if (this.confirmButton == null || this.currentRoomId != roomId) return;

         if (a <= 0 || cf <= 0) {
            this.confirmButton.setVisibility(8);
            this.confirmButton.setText("定稿");
            this.confirmButton.setTextColor(this.col(color.text2));
            this.confirmButton.setTypeface(null, 0);
            return;
         }

         this.confirmButton.setText("定稿 " + cf + "/" + a);
         this.confirmButton.setTextColor(this.col(color.accent));
         this.confirmButton.setTypeface(null, cf >= a ? 1 : 0);
         this.confirmButton.setVisibility(0);
      });
   }

   private void showConfirmList() {
      if (this.currentRoomId <= 0) return;
      final long roomId = this.currentRoomId;
      Convergence c = this.computeConvergence(roomId, this.roomRuns.get(roomId));
      if (c.active <= 0) {
         this.showToast("这个群还没有参战角色");
         return;
      }
      List<AppDatabase.GmMember> members = this.orderMembersForRound(this.db.listGmMembers(roomId));
      List<String> labels = new ArrayList<>();
      final List<Integer> seqs = new ArrayList<>();
      int waiting = 0;
      for (AppDatabase.GmMember m : members) {
         if (!m.active || c.notConfirmed.indexOf(m.name) < 0) continue;
         waiting++;
         labels.add("\u23f3 " + m.name + "（还没确认）");
         seqs.add(this.lastSeqOf(roomId, m.id));
      }
      for (AppDatabase.GmMember m : members) {
         if (!m.active || c.notConfirmed.indexOf(m.name) >= 0) continue;
         labels.add("\u2705 " + m.name + "（已确认）");
         seqs.add(this.lastSeqOf(roomId, m.id));
      }

      String title = "定稿 " + c.confirmed + "/" + c.active
              + (waiting == 0 ? "（全员已确认，讨论可以结束）" : "（还差 " + waiting + " 人）");
      this.showActionSheet(title, labels.toArray(new String[0]), (w) -> {
         if (w >= 0 && w < seqs.size() && seqs.get(w) > 0) this.jumpToMessageSeq(seqs.get(w));
      });
   }

   private int lastSeqOf(long roomId, long memberId) {
      try {
         AppDatabase.GmMessage last = this.db.getLastGmSpeech(roomId, memberId);
         return last == null ? 0 : last.seq;
      } catch (Exception ignored) {
         return 0;
      }
   }

   private void notifyInquiry(long roomId, int count) {      final boolean watching = this.isVisible() && this.viewRoomId == roomId;
      if (watching) {

         try {
            com.linyuan.app.groupchat.ChatNotifier.playSound(
                    this.activity.getApplicationContext(),
                    com.linyuan.app.groupchat.ChatNotifier.soundUri(this.activity.getApplicationContext(), true));
         } catch (Exception ignored) { }
         return;
      }
      try {
         AppDatabase.GmRoom r = this.db.getGmRoom(roomId);
         String t = (r == null || r.title == null) ? "群聊" : r.title;
         com.linyuan.app.groupchat.ChatNotifier.notifyGroupDone(
                 this.activity.getApplicationContext(), roomId + 100, t,
                 "有 " + count + " 个问题需要你确认，点开填写后继续讨论");
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "询问稿提醒失败: " + e.getMessage());
      }
   }

   private void showFeedbackInbox(long roomId) { feedback().showFeedbackInbox(roomId); }

   private void showAdminPage() { adminPage().showAdminPage(); }

   private GmLocalFiles localFiles;

   private GmLocalFiles files() {
      if (this.localFiles == null) this.localFiles = new GmLocalFiles(this.activity);
      return this.localFiles;
   }

   private String readAssetPrompt(String fileName, String fallbackDesc) {
      return files().readAssetPrompt(fileName, fallbackDesc);
   }

   private boolean isCelebrityRole(String nm) { return GmProposalBuilder.isCelebrityRole(nm); }

   private String[] lookupRoleInLibraries(String nm) {
      return GmProposalBuilder.lookupRoleInLibraries(nm);
   }

   private org.json.JSONObject buildAddMemberPayload(org.json.JSONObject src) {
      return GmProposalBuilder.toPayload(
              GmProposalBuilder.resolve(GmProposalBuilder.fromJson(src)));
   }

   private String resolveLibraryPrompt(String nm, String promptOrAsset, String desc) {
      if (promptOrAsset == null) return desc == null ? "" : desc;
      if (!promptOrAsset.startsWith("@@ASSET:")) return promptOrAsset;
      String file = promptOrAsset.substring("@@ASSET:".length()).trim();
      String body = this.readAssetPrompt(file, null);
      if (body == null || body.trim().isEmpty()) {
         android.util.Log.w("VC_GM", "读不到角色「" + nm + "」的 assets 提示词: " + file);
         return desc == null ? "" : desc;
      }
      return body;
   }

   private void confirmApplyAllProposals(List<AppDatabase.GmAdminProposal> pend) {
      final int total = pend.size();

      this.confirmDanger("确认应用全部 " + total + " 项？",
              "将按这个顺序依次生效：先添加角色 → 再排发言顺序 → 最后改配置。\n\n"
                      + "中途某一项失败会停下并告诉你停在哪一项，后面的不会继续。",
              "应用全部", () -> {
                 int done = 0;
                 for (AppDatabase.GmAdminProposal p : pend) {
                    String err = this.applyAdminProposal(p);
                    if (err != null) {
                       this.showToast("第 " + (done + 1) + " 项失败：" + err + "（后面的没有应用）");
                       this.showAdminPage();
                       this.refreshAdminButtonBadge();
                       return;
                    }
                    this.db.setGmAdminProposalStatus(p.id, "applied");
                    ++done;
                 }
                 this.showToast("已应用全部 " + done + " 项");
                 this.showAdminPage();
                 this.refreshAdminButtonBadge();
              });
   }

   private String applyAdminProposal(AppDatabase.GmAdminProposal p) {
      return adminPage().applyAdminProposal(p);
   }

   private void showAdminModelPicker() { admin().showAdminModelPicker(); }

   static final int ADMIN_CONTEXT_FIXED = 1000000;

   private void sendToAdmin(final String text) {
      final long roomId = this.currentRoomId;
      if (roomId <= 0L || text == null || text.trim().isEmpty()) return;
      final String userText = text.trim();

      this.pendingAdminUserText = userText;

      this.adminReadingHistory = false;
      this.adminUserTouching = false;
      this.adminForceFollowOnce = true;

      final java.util.concurrent.atomic.AtomicBoolean stopFlag = new java.util.concurrent.atomic.AtomicBoolean(false);
      this.adminGeneratingStop = stopFlag;
      this.adminGeneratingRoomId = roomId;
      this.showAdminPage();
      this.beginLiveAdminCard(roomId);

      this.bgExecute(this.executor, () -> this.runAdminTurn(roomId, userText, stopFlag));
   }

   private void runAdminTurn(final long roomId, final String userText,
                             final java.util.concurrent.atomic.AtomicBoolean stopFlag) {
      final StringBuilder thinkBuf = new StringBuilder();
      final StringBuilder toolBuf = new StringBuilder();
      final String[] streamed = new String[]{""};

      this.beginBgWork("admin");
      try {
         AppSettings st = this.adminSettings(roomId);
         int ctxLimit = this.adminContextLimit(roomId);

         List<AppDatabase.GmMember> members = this.db.listGmMembers(roomId);
         int active = 0;
         for (AppDatabase.GmMember m : members) if (m.active) active++;
         AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
         String sys = AiClient.buildAdminSystemPrompt(
                 room == null ? "群聊" : room.title, members.size(), active)
                 + "\n\n【你能装载的上下文上限】约 " + ctxLimit + " token。超出时更早的内容会被裁掉。";

         List<AppDatabase.MessageItem> history =
                 GmAdminHistory.build(this.db.listGmAdminMessages(roomId, 1000), userText);

         final AiClient.StreamListener listen = adminTurnListener(roomId, thinkBuf, toolBuf, streamed);
         AiClient.ChatResult res = AiClient.chatWithToolsStream(
                 st, sys, history, userText,
                 AiClient.buildAdminTools(), (name, args) -> this.handleAdminTool(roomId, name, args),
                 adminIters(st), listen, stopFlag);

         res = this.recheckPhantomClaim(roomId, res, st, sys, history, userText, listen, stopFlag);

         final boolean paused = stopFlag.get();
         String answer = res != null && res.content != null && !res.content.trim().isEmpty()
                 ? res.content.trim()
                 : streamed[0].trim();
         if (answer.isEmpty()) {

            answer = paused
                    ? "（已暂停：本轮只生成了思考，还没有正文）"
                    : "（管理员没有返回内容）";
         }
         if (paused && !answer.startsWith("（已暂停")) answer = answer + "\n\n⏸ （已暂停，内容未生成完）";

         String toolLog = res != null && res.toolLog != null && !res.toolLog.trim().isEmpty()
                 ? res.toolLog.trim() : toolBuf.toString().trim();

         saveAdminTurnResult(roomId, stopFlag, userText, answer,
                 res != null && res.reasoning != null && !res.reasoning.isEmpty()
                         ? res.reasoning : thinkBuf.toString(),
                 toolLog);
      } catch (Exception e) {
         saveAdminTurnFailure(roomId, stopFlag, userText, e, toolBuf);
      }
   }

   private AiClient.StreamListener adminTurnListener(final long roomId, final StringBuilder thinkBuf,
                                                     final StringBuilder toolBuf, final String[] streamed) {
      return new AiClient.StreamListener() {
         public void onReasoningDelta(String delta) {
            thinkBuf.append(delta);
            GroupChatManager.this.appendLiveAdminText(roomId, delta, true);
         }

         public void onContentDelta(String delta) {
            streamed[0] += delta;
            GroupChatManager.this.appendLiveAdminText(roomId, delta, false);
         }

         public void onToolStart(String name, String argSummary) {
            String line = "调用 " + name
                    + (argSummary != null && !argSummary.isEmpty() ? "（" + argSummary + "）" : "");
            if (toolBuf.length() > 0) toolBuf.append("\n");
            toolBuf.append(line);
            GroupChatManager.this.appendLiveAdminTool(roomId, line, true);
         }

         public void onToolEnd(String name, String resultSummary) {
            String line = "✅ " + name + " 返回"
                    + (resultSummary != null && !resultSummary.isEmpty() ? "：" + resultSummary : "");
            if (toolBuf.length() > 0) toolBuf.append("\n");
            toolBuf.append(line);
            GroupChatManager.this.appendLiveAdminTool(roomId, line, false);
         }
      };
   }

   private void saveAdminTurnResult(long roomId, java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                    String userText, String answer, String reasoning, String toolLog) {
      final boolean stillCurrent = (this.adminGeneratingStop == stopFlag);
      if (stillCurrent) {
         this.clearLiveAdminCard(roomId);
         this.adminGeneratingStop = null;
         this.adminGeneratingRoomId = 0L;
      }

      this.db.insertGmAdminMessage(roomId, "user", userText, "");
      this.pendingAdminUserText = null;
      this.db.insertGmAdminMessage(roomId, "assistant", answer, reasoning, false, toolLog);
      this.ui.post(() -> {

         if (this.currentRoomId == roomId && this.currentPage == 7) this.showAdminPage();
         this.refreshAdminButtonBadge();
      });
      this.endBgWork("discuss");
   }

   private void saveAdminTurnFailure(long roomId, java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                     String userText, Exception e, StringBuilder toolBuf) {
      final String err = e.getMessage() == null ? e.toString() : e.getMessage();
      if (this.adminGeneratingStop == stopFlag) {
         this.clearLiveAdminCard(roomId);
         this.adminGeneratingStop = null;
         this.adminGeneratingRoomId = 0L;
      }
      this.db.insertGmAdminMessage(roomId, "user", userText, "");
      this.pendingAdminUserText = null;
      this.db.insertGmAdminMessage(roomId, "assistant", "❌ 出错了：" + err, "",
              false, toolBuf.toString().trim());
      this.ui.post(() -> {
         if (this.currentRoomId == roomId && this.currentPage == 7) this.showAdminPage();
      });
      this.endBgWork("discuss");
   }

   
   private AiClient.ChatResult recheckPhantomClaim(long roomId, AiClient.ChatResult res,
           AppSettings st, String sys, List<AppDatabase.MessageItem> history, String userText,
           AiClient.StreamListener listen, java.util.concurrent.atomic.AtomicBoolean stopFlag) {
      try {
         if (res == null || res.content == null || res.content.trim().isEmpty()) return res;
         if (stopFlag != null && stopFlag.get()) return res;
         String answer = res.content.trim();
         String what = this.phantomClaim(answer, res.toolLog, roomId);
         if (what == null) return res;
         android.util.Log.i("VC_GM", "假完成复检命中（" + what + "）：正文说做了，库里没有对应记录");
         List<AppDatabase.MessageItem> h2 = new ArrayList<>(history);
         h2.add(new AppDatabase.MessageItem(0L, "ai", answer, null, System.currentTimeMillis()));
         String fix = "【系统核对】你刚才的回答里说已经完成了「" + what + "」，但系统里**查不到对应记录**——"
                 + "这类改动只有**调用工具**才会真的生成提案，写在正文里不算。\n"
                 + "请立刻调用相应工具把它提交。如果你指的是**之前**已经提交过、或者用户已经确认过的那一条，"
                 + "就直接说明清楚，不要重复提交。";
         AiClient.ChatResult res2 = AiClient.chatWithToolsStream(st, sys, h2, fix,
                 AiClient.buildAdminTools(), (name, args) -> this.handleAdminTool(roomId, name, args),
                 adminIters(st), listen, stopFlag);
         if (res2 != null && res2.content != null && !res2.content.trim().isEmpty()) {
            res2.content = answer + "\n\n" + res2.content.trim();
            res2.toolLog = (res.toolLog == null ? "" : res.toolLog)
                    + (res2.toolLog == null ? "" : res2.toolLog);
            return res2;
         }
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "假完成复检失败（保留原回答）: " + e.getMessage());
      }
      return res;
   }

   private String phantomClaim(String answer, String toolLog, long roomId) {
      boolean hasPending = false, hasOrder = false, hasConfig = false;
      try {
         List<AppDatabase.GmAdminProposal> pend = this.db.listPendingGmAdminProposals(roomId);
         if (pend != null) {
            for (AppDatabase.GmAdminProposal pr : pend) {
               if (pr == null) continue;
               hasPending = true;
               if ("order".equals(pr.kind)) hasOrder = true;
               if ("member_config".equals(pr.kind)) hasConfig = true;
            }
         }
      } catch (Exception ignored) { }
      return GmPhantomClaim.detect(answer, toolLog, hasPending, hasOrder, hasConfig);
   }

   private GmLiveAdminCard liveAdmin;

   private GmLiveAdminCard liveAdmin() {
      if (liveAdmin == null) liveAdmin = new GmLiveAdminCard(liveAdminHost());
      return liveAdmin;
   }

   private GmLiveAdminCard.Host liveAdminHost() {
      return new GmLiveAdminCard.Host() {
         public Activity activity() { return GroupChatManager.this.activity; }

         public int dp(int value) { return GroupChatManager.this.dp(value); }

         public int col(int colorRes) { return GroupChatManager.this.col(colorRes); }

         public TextView sectionTag(String text, int color) {
            return GroupChatManager.this.sectionTag(text, color);
         }

         public View wrapScroll(View body, int maxHeightDp) {
            return GroupChatManager.this.wrapMemberScroll(body, maxHeightDp);
         }

         public LinearLayout container() { return GroupChatManager.this.liveAdminContainer; }
      };
   }

   private LinearLayout liveAdminContainer;
   private ScrollView liveAdminScroll;

   private volatile boolean adminUserTouching = false;
   private volatile boolean adminReadingHistory = false;

   private volatile boolean rebuildingAdminPage = false;

   private final java.util.Set<Long> adminApprovedRetry =
           java.util.Collections.synchronizedSet(new java.util.HashSet<Long>());

   private volatile boolean adminForceFollowOnce = false;

   private java.util.concurrent.atomic.AtomicBoolean adminGeneratingStop;

   private long adminGeneratingRoomId;

   private String pendingAdminUserText;

   private void beginLiveAdminCard(long roomId) {
      this.ui.post(() -> {
         if (liveAdmin().begin(roomId)) {
            this.scrollLiveAdminToBottom();
         }
      });
   }

   /** 先摘掉上一张管理员实时卡（若有），避免两张卡叠在容器里。 */
   private void detachLiveAdminCard() {
      liveAdmin().detach();
   }

   /** 管理员实时卡的骨架与字段都在 {@link GmLiveAdminCard}，这里只保留调用线程与贴底节奏。 */
   private void appendLiveAdminText(long roomId, String delta, boolean isThink) {
      this.ui.post(() -> {
         if (liveAdmin().appendText(roomId, delta, isThink)) {
            this.requestAdminScrollFollow();
         }
      });
   }

   private long adminLastScrollAt = 0L;
   private boolean adminScrollPosted = false;

   private void requestAdminScrollFollow() {
      long now = System.currentTimeMillis();
      long since = now - this.adminLastScrollAt;
      if (since >= LIVE_REPAINT_MS) {
         this.adminLastScrollAt = now;
         this.scrollLiveAdminToBottom();
         return;
      }
      if (this.adminScrollPosted) return;
      this.adminScrollPosted = true;
      this.ui.postDelayed(() -> {
         this.adminScrollPosted = false;
         this.adminLastScrollAt = System.currentTimeMillis();
         this.scrollLiveAdminToBottom();
      }, LIVE_REPAINT_MS - since);
   }

   private void appendLiveAdminTool(long roomId, String line, boolean running) {
      this.ui.post(() -> {
         if (liveAdmin().appendTool(roomId, line)) {
            this.scrollLiveAdminToBottom();
         }
      });
   }

   private void clearLiveAdminCard(long roomId) {
      this.ui.post(() -> liveAdmin().clear());
   }

   private void scrollLiveAdminToBottom() {
      if (this.liveAdminScroll == null) return;

      if (this.adminUserTouching) return;
      if (this.adminReadingHistory) return;
      this.liveAdminScroll.post(() -> {
         if (this.liveAdminScroll == null) return;
         if (this.adminUserTouching || this.adminReadingHistory) return;
         this.liveAdminScroll.fullScroll(130);
      });
   }

   private void updateAdminReadingHistoryFlag() {

      if (this.rebuildingAdminPage) return;
      if (this.liveAdminScroll == null) return;

      if (this.liveAdminScroll.getHeight() <= 0) return;
      View child = this.liveAdminScroll.getChildAt(0);
      if (child == null || child.getHeight() <= 0) return;
      try {
         boolean nearBottom = child.getHeight()
                 - (this.liveAdminScroll.getScrollY() + this.liveAdminScroll.getHeight()) < this.dp(80);
         this.adminReadingHistory = !nearBottom;
      } catch (Exception ignored) { }
   }

   private String adminReadBasicInfo(long roomId) {
      StringBuilder sb = new StringBuilder();
      sb.append("{\"basic_info\":[");
      try {
         List<AppDatabase.GmBasicInfo> all = this.db.listGmBasicInfo();
         java.util.Set<Long> injected = this.db.getInjectedBasicInfoIds(roomId);
         for (int i = 0; i < all.size(); i++) {
            AppDatabase.GmBasicInfo b = all.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"id\":").append(b.id)
              .append(",\"title\":").append(org.json.JSONObject.quote(b.title == null ? "" : b.title))
              .append(",\"content\":").append(org.json.JSONObject.quote(b.content == null ? "" : b.content))
              .append(",\"category\":").append(org.json.JSONObject.quote(b.category == null ? "" : b.category))
              .append(",\"already_injected\":").append(injected.contains(b.id));
         }
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "adminReadBasicInfo 读基础信息失败: " + e.getMessage());
      }
      sb.append("],\"user_archive_demands\":[");
      try {

         List<AppDatabase.GmQaRoomBrief> briefs = this.db.searchGmQaRooms("", 100);
         boolean first = true;
         for (AppDatabase.GmQaRoomBrief b : briefs) {
            if (b.roomId == roomId) continue;
            if (!first) sb.append(",");
            first = false;
            sb.append("{\"demand_id\":").append(b.roomId)
              .append(",\"demand\":").append(org.json.JSONObject.quote(
                      b.roomTitle == null ? ("需求#" + b.roomId) : b.roomTitle))
              .append(",\"pairs\":").append(b.pairCount)
              .append(",\"answered\":").append(b.answeredCount).append("}");
         }
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "adminReadBasicInfo 读信息库失败: " + e.getMessage());
      }
      sb.append("],\"hint\":");
      sb.append(org.json.JSONObject.quote(
              "basic_info = 用户的基础事实（服务器/域名/营业执照…）。"
              + "你判断当前这个群需不需要哪几条，然后用 apply_basic_info 传 ids 注入；"
              + "已注入过的（already_injected=true）不用重复注入。\n"
              + "user_archive_demands = 用户在**其它群**提过的需求清单（demand_id + 该需求下有多少组问答）。"
              + "要看某个需求下具体「谁问了什么、用户怎么答的」，用 fetch_user_archive 传 demand_id 抓取"
              + "（可加 keyword 只看相关的，或加 offset/limit 分页）。\n"
              + "⚠️ 不要把所有需求都抓一遍——先看清单判断哪些与当前群相关，再抓那几个。"));
      sb.append("}");
      return sb.toString();
   }

   private String adminApplyBasicInfo(long roomId, org.json.JSONObject args) {
      try {

         if (args == null || !args.has("ids")) {
            return "{\"success\":false,\"error\":\"缺少 ids 参数。要注入哪几条基础信息，请用 read_basic_info "
                    + "拿到的 id 以逗号分隔传给 ids（例如 ids=\\\"3,7\\\"）。"
                    + "确实想清空本群公告时，请显式传 ids=\\\"\\\"（空字符串）。\"}";
         }
         String idsStr = args.optString("ids", "").trim();
         java.util.Set<Long> want = parseIdSet(idsStr);
         java.util.Set<Long> before = this.db.getInjectedBasicInfoIds(roomId);
         this.db.setInjectedBasicInfoIds(roomId, want);

         StringBuilder names = new StringBuilder();
         int matched = collectBasicInfoNames(want, names);
         int added = 0, removed = 0;
         for (Long id : want) if (!before.contains(id)) ++added;
         for (Long id : before) if (!want.contains(id)) ++removed;

         String note = basicInfoNote(want, matched, names, added, removed);
         this.db.insertGmMessage(roomId, 0L, "系统", "\ud83d\udccc", note, false, "system", 0);
         this.ui.post(this::renderChat);
         return new org.json.JSONObject()
                 .put("success", true)
                 .put("injected_count", matched)
                 .put("message", note + " 下一轮起，所有角色都会在上下文顶部看到这些事实，"
                         + "不会再为它们提问。你应该给用户写一条说明：你选了哪几条、为什么。")
                 .toString();
      } catch (Exception e) {
         return "{\"success\":false,\"error\":\"注入基础信息时出错：" + e.getMessage() + "\"}";
      }
   }

   private java.util.Set<Long> parseIdSet(String idsStr) {
      java.util.Set<Long> want = new java.util.HashSet<>();
      if (!idsStr.isEmpty()) {
         for (String p : idsStr.split(",")) {
            try { long v = Long.parseLong(p.trim()); if (v > 0) want.add(v); }
            catch (Exception ignored) { }
         }
      }
      return want;
   }

   private int collectBasicInfoNames(java.util.Set<Long> want, StringBuilder names) {
      int matched = 0;
      try {
         for (AppDatabase.GmBasicInfo b : this.db.listGmBasicInfo()) {
            if (!want.contains(b.id)) continue;
            ++matched;
            if (names.length() > 0) names.append("、");
            names.append(b.title == null ? "" : b.title.trim());
         }
      } catch (Exception ignored) { }
      return matched;
   }

   private String basicInfoNote(java.util.Set<Long> want, int matched, StringBuilder names, int added, int removed) {
      String unknownNote = want.size() > matched
              ? "（其中 " + (want.size() - matched) + " 个 id 在基础信息库里不存在，已忽略，"
                + "请用 read_basic_info 核对后重传）"
              : "";
      String note;
      if (want.isEmpty()) {
         note = "管理员已清空本群的基础信息公告。";
      } else {
         note = "管理员把 " + matched + " 条基础信息设为本群公告（" + names + "）"
                 + (added > 0 || removed > 0 ? "；本次新增 " + added + " 条、移除 " + removed + " 条。" : "。")
                 + unknownNote;
      }
      return note;
   }

   private void processRoundEndOrderRequests(long roomId, int round) {
      List<AppDatabase.GmFeedback> all;
      try { all = this.db.listGmFeedback(roomId); } catch (Exception e) { return; }

      final List<AppDatabase.GmFeedback> orders = new ArrayList<>();
      for (AppDatabase.GmFeedback f : all) {
         if (!"order".equals(f.category)) continue;
         if (this.handledOrderFeedback.contains(f.id)) continue;
         orders.add(f);
      }
      if (orders.isEmpty()) return;

      for (AppDatabase.GmFeedback f : orders) this.handledOrderFeedback.add(f.id);

      android.util.Log.i("VC_GM", "轮末发现 " + orders.size() + " 条顺序类反馈，交给管理员分析 room=" + roomId);

      StringBuilder names = new StringBuilder();
      for (AppDatabase.GmFeedback f : orders) {
         if (names.length() > 0) names.append("、");
         names.append(f.author == null ? "成员" : f.author);
      }
      this.db.insertGmMessage(roomId, 0L, "系统", "\ud83d\udd22",
              "本轮有 " + orders.size() + " 位专家对发言顺序提出了建议（" + names + "），已交给管理员评估。",
              false, "system", 0);
      this.ui.post(this::renderChat);

      this.bgExecute(this.executor, () -> {
         this.beginBgWork("order");
         try {
            this.runAdminOrderReview(roomId, round, orders);
         } catch (Exception e) {
            android.util.Log.w("VC_GM", "管理员顺序评估失败: " + e.getMessage());
         } finally {
            this.endBgWork("discuss");
         }
      });
   }

   private final java.util.Set<Long> handledOrderFeedback =
           java.util.Collections.synchronizedSet(new java.util.HashSet<Long>());

   private void runAdminOrderReview(long roomId, int round, List<AppDatabase.GmFeedback> orders) throws Exception {
      AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
      List<AppDatabase.GmMember> members = this.db.listGmMembers(roomId);
      int active = 0;
      for (AppDatabase.GmMember m : members) if (m.active) active++;
      String sys = AiClient.buildAdminSystemPrompt(
              room == null ? "群聊" : room.title, members.size(), active);

      String task = GmAdminPrompts.orderReview(round, orders);

      AppSettings st = this.adminSettings(roomId);
      final StringBuilder thinkBuf = new StringBuilder();
      final StringBuilder toolBuf = new StringBuilder();
      final String[] streamed = new String[]{""};
      AiClient.ChatResult res = AiClient.chatWithToolsStream(
              st, sys, new ArrayList<AppDatabase.MessageItem>(), task.toString(),
              AiClient.buildAdminTools(), (name, args) -> this.handleAdminTool(roomId, name, args),
              adminIters(st), new AiClient.StreamListener() {
                 public void onReasoningDelta(String delta) { thinkBuf.append(delta); }
                 public void onContentDelta(String delta) { streamed[0] += delta; }
                 public void onToolStart(String name, String argSummary) {
                    if (toolBuf.length() > 0) toolBuf.append("\n");
                    toolBuf.append("调用 ").append(name)
                            .append(argSummary != null && !argSummary.isEmpty() ? "（" + argSummary + "）" : "");
                 }
                 public void onToolEnd(String name, String resultSummary) {
                    if (toolBuf.length() > 0) toolBuf.append("\n");
                    toolBuf.append("✅ ").append(name).append(" 返回")
                            .append(resultSummary != null && !resultSummary.isEmpty() ? "：" + resultSummary : "");
                 }
              });

      String answer = res != null && res.content != null && !res.content.trim().isEmpty()
              ? res.content.trim() : streamed[0].trim();
      if (answer.isEmpty()) answer = "（管理员分析了顺序建议，但没有给出结论）";
      String toolLog = res != null && res.toolLog != null && !res.toolLog.trim().isEmpty()
              ? res.toolLog.trim() : toolBuf.toString().trim();

      this.db.insertGmAdminMessage(roomId, "assistant",
              "【第 " + round + " 轮顺序评估】\n" + answer,
              res != null && res.reasoning != null ? res.reasoning : thinkBuf.toString(),
              true, toolLog);

      final String firstLine = answer.length() > 80 ? answer.substring(0, 80) + "…" : answer;
      try {
         com.linyuan.app.groupchat.ChatNotifier.notifyGroupFailure(
                 this.activity.getApplicationContext(), roomId,
                 room == null ? "群聊" : room.title,
                 "🧑‍✈️ 管理员有话要说",
                 firstLine + "\n（点群聊卡片的「🧑‍✈️」查看）");
      } catch (Exception ignored) { }

      this.ui.post(() -> {
         this.refreshAdminButtonBadge();
         this.refreshAdminCardBadges();
         if (this.currentRoomId == roomId && this.currentPage == 7) this.showAdminPage();
      });
   }

   private AppSettings adminSettings() {
      return this.adminSettings(this.currentRoomId);
   }

   private GmAdminConfigResolver adminConfigResolver;

   private GmAdminConfigResolver resolver() {
      if (this.adminConfigResolver == null) {
         this.adminConfigResolver = new GmAdminConfigResolver(this, this.db);
      }
      return this.adminConfigResolver;
   }

   private AppSettings adminSettings(long roomId) {
      return resolver().adminSettings(roomId);
   }

   /** 管理员那几轮的轮数：跟全局同一个值（2026-10-17：原来 5 处硬编码 500）。 */
   private int adminIters(AppSettings st) {
      return resolver().adminIters(st);
   }

   private int adminContextLimit(long roomId) {
      return resolver().adminContextLimit(roomId);
   }

   private AiClient.SpeakLimits speakLimitsFor(long roomId) {
      return resolver().speakLimitsFor(roomId);
   }

   private void askAdminForRepeatFailure(long roomId, AppDatabase.GmMember member, int round,
                                         String sample, int count) {
      final String who = member == null ? "某个专家" : member.name;

      try { this.db.setGmRoomBlockedUntil(roomId, System.currentTimeMillis() + 86400000L); }
      catch (Exception ignored) { }

      try {
         this.db.insertGmMessage(roomId, 0L, "系统", "\u26a0\ufe0f",
                 who + " 连续 " + (count > 0 ? count : 0) + " 次出现生成循环（重复片段："
                         + (sample == null ? "—" : sample.replace("\n", " ")) + "），已暂停等管理员核验。",
                 false, "system", 0);
      } catch (Exception ignored) { }
      this.ui.post(() -> {
         this.renderChat();
         this.refreshRetryButton();
      });

      try { WorkSound.play(this.activity, WorkSound.EV_ALERT, true); } catch (Exception ignored) { }
      try {
         AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
         ChatNotifier.notifyGroupFailure(this.activity.getApplicationContext(), roomId,
                 room == null ? "群聊" : room.title,
                 "⚠️ " + who + " 生成循环，讨论已暂停等你判断",
                 "重复内容：" + (sample == null ? "—" : sample.replace("\n", " ")));
      } catch (Exception ignored) { }

      this.bgExecute(this.executor, () -> {
         this.beginBgWork("repeat");
         try {
            this.runAdminRepeatReview(roomId, round, who, sample, count);
         } finally {
            this.endBgWork("discuss");
         }
      });
   }

   private void runAdminRepeatReview(long roomId, int round, String who, String sample, int count) {
      try {
         AppSettings st = this.adminSettings(roomId);
         StringBuilder sys = new StringBuilder(AiClient.buildAdminSystemPrompt(
                 this.roomTitleOf(roomId), 0, 0));
         sys.append("\n\n【本次请你处理的突发事件】\n")
            .append("群里的「").append(who).append("」在第 ").append(round)
            .append(" 轮的生成里检测到**退化重复**（模型复读故障）：")
            .append("同一段内容重复了约 ").append(count).append(" 次，重复片段开头是「")
            .append(sample == null ? "—" : sample.replace("\n", " ")).append("」。\n")
            .append("系统已经丢弃了那次产出并自动重跑了若干次，仍然复现，所以暂停讨论交给你。\n")
            .append("请你：① 用 read_discussion / list_experts 看一眼这位专家最近的表现和配置；")
            .append("② 判断这更像是**模型/服务商的问题**（比如该模型不稳定）还是**任务本身太难**；")
            .append("③ 给用户写一段简短说明：你看到什么、建议怎么处理（换模型？换服务商？等用户判断？）。")
            .append("如果确实需要换模型或服务商，就提提案（propose_member_config），等用户点允许。\n");
         StringBuilder usr = new StringBuilder();
         usr.append("专家「").append(who).append("」连续生成循环，请核验并给我处理建议。");
         AiClient.ChatResult res = AiClient.chatWithToolsStream(
                 st, sys.toString(), new ArrayList<AppDatabase.MessageItem>(), usr.toString(),
                 AiClient.buildAdminTools(), (name, args) -> this.handleAdminTool(roomId, name, args),
                 adminIters(st), null, (java.util.concurrent.atomic.AtomicBoolean) null);
         String answer = res != null && res.content != null && !res.content.trim().isEmpty()
                 ? res.content.trim() : "（管理员没有返回内容）";
         this.db.insertGmAdminMessage(roomId, "assistant",
                 "⚠️ 「" + who + "」生成循环，我已核验：\n\n" + answer,
                 res != null ? res.reasoning : "", true, res != null ? res.toolLog : "");
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "管理员核验生成循环失败: " + e.getMessage());
      }
      this.ui.post(() -> {
         this.refreshAdminButtonBadge();
         this.refreshAdminCardBadges();
      });
   }

   private String roomTitleOf(long roomId) {
      try {
         AppDatabase.GmRoom r = this.db.getGmRoom(roomId);
         return r == null || r.title == null ? "群聊" : r.title;
      } catch (Exception e) {
         return "群聊";
      }
   }

   private void askAdminToHandleFailure(long roomId, AppDatabase.GmMember member, int round,
                                        String errShown, boolean rateLimited, int cooldownSec, int attempts) {
      final String who = member == null ? "某个专家" : member.name;

      try {
         this.db.insertGmMessage(roomId, 0L, "系统", "\u26a0\ufe0f",
                 who + " 连续 " + attempts + " 次请求失败"
                         + (rateLimited ? "（上游限流）" : "") + "，已交给管理员判断下一步。",
                 false, "system", 0);
      } catch (Exception ignored) { }
      this.ui.post(() -> {
         this.renderChat();
         this.refreshRetryButton();
         this.refreshStartButton();
      });

      try { WorkSound.play(this.activity, WorkSound.EV_ALERT, true); } catch (Exception ignored) { }
      try {
         ChatNotifier.notifyGroupFailure(this.activity.getApplicationContext(), roomId,
                 this.roomTitleOf(roomId),
                 "⚠️ " + who + " 反复请求失败，已交管理员判断",
                 (errShown == null ? "" : errShown) + "\n（管理员会给你发消息说明情况）");
      } catch (Exception ignored) { }

      this.bgExecute(this.executor, () -> {
         this.beginBgWork("takeover");
         try {
            this.runAdminFailureTakeover(roomId, member, round, errShown, rateLimited, cooldownSec, attempts);
         } finally {
            this.endBgWork("discuss");
         }
      });
   }

   private void runAdminFailureTakeover(long roomId, AppDatabase.GmMember member, int round,
                                        String errShown, boolean rateLimited, int cooldownSec, int attempts) {
      try {
         AppSettings st = this.adminSettings(roomId);
         int ctxLimit = this.adminContextLimit(roomId);
         List<AppDatabase.GmMember> members = this.db.listGmMembers(roomId);
         int active = 0;
         for (AppDatabase.GmMember m : members) if (m.active) active++;

         String base = AiClient.buildAdminSystemPrompt(this.roomTitleOf(roomId), members.size(), active)
                 + "\n\n【你能装载的上下文上限】约 " + ctxLimit + " token。超出时更早的内容会被裁掉。";

         List<AppDatabase.MessageItem> history = new ArrayList<>();
         try {
            for (AppDatabase.GmAdminMessage am : this.db.listGmAdminMessages(roomId, 1000)) {
               if (am.content == null || am.content.trim().isEmpty()) continue;
               history.add(new AppDatabase.MessageItem(
                       0L, "user".equals(am.role) ? "user" : "ai", am.content, null, am.createdAt));
            }
         } catch (Exception ignored) { }

         String who = member == null ? "某个专家" : member.name;
         String task = GmAdminPrompts.failureTakeover(who, round, attempts, rateLimited, cooldownSec, errShown);
         AiClient.ChatResult res = AiClient.chatWithToolsStream(
                 st, base, history, task,
                 AiClient.buildAdminTools(), (name, args) -> this.handleAdminTool(roomId, name, args),
                 adminIters(st), null, (java.util.concurrent.atomic.AtomicBoolean) null);

         String answer = res != null && res.content != null && !res.content.trim().isEmpty()
                 ? res.content.trim() : "";
         if (answer.isEmpty()) {

            answer = "我收到了「" + who + "」反复请求失败的通知，但这次我没能给出判断"
                    + "（我的模型请求可能也受到了同一问题影响）。\n"
                    + "错误信息：" + (errShown == null ? "—" : errShown);
         }
         this.db.insertGmAdminMessage(roomId, "assistant",
                 "⚠️ 「" + who + "」反复请求失败（已试 " + attempts + " 次），我的判断：\n\n" + answer,
                 res != null ? res.reasoning : "", true, res != null ? res.toolLog : "");

         final String firstLine = answer.length() > 80 ? answer.substring(0, 80) + "…" : answer;
         try {
            ChatNotifier.notifyGroupFailure(this.activity.getApplicationContext(), roomId,
                    this.roomTitleOf(roomId), "🧑‍✈️ 管理员有话要说", firstLine);
         } catch (Exception ignored) { }

         this.ui.post(() -> {
            this.refreshAdminButtonBadge();
            this.refreshAdminCardBadges();
            if (this.currentRoomId == roomId && this.currentPage == 7) this.showAdminPage();
         });
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "管理员接管失败事件出错: " + e.getMessage());

         try {
            this.db.insertGmAdminMessage(roomId, "assistant",
                    "⚠️ 有角色反复请求失败，但我在尝试分析时也出错了："
                            + (e.getMessage() == null ? "未知错误" : e.getMessage()),
                    "", true, "");
            this.ui.post(() -> this.refreshAdminButtonBadge());
         } catch (Exception ignored) { }
      }
   }

   private void refreshAdminCardBadges() {
      try {
         java.util.HashMap<Long, Integer> unread = this.db.mapUnreadGmAdminMessages();
         for (java.util.Map.Entry<Long, Integer> e : unread.entrySet()) {
            android.view.View badge = this.cardAdminBadges.get(e.getKey());
            if (badge == null) continue;
            final int n = e.getValue();
            this.ui.post(() -> {
               badge.setVisibility(n > 0 ? 0 : 8);
               if (badge instanceof TextView) ((TextView) badge).setText(String.valueOf(n));
            });
         }
      } catch (Exception ignored) { }
   }

   private final java.util.Map<Long, android.view.View> cardAdminBadges = new java.util.HashMap<>();

   private void resumeAfterInquiry(long roomId) {
      if (roomId <= 0) return;
      RoomRun r = this.roomRuns.get(roomId);      if (r != null) r.awaitingInquiry = false;

      AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
      boolean started = room != null && room.started;
      this.db.insertGmMessage(roomId, 0L, "系统", "\u25b6\ufe0f",
              started ? "已收到你的确认，继续讨论。"
                      : "已保存你的回答。重新打开「▶ 讨论」开关后继续讨论。",
              false, "system", 0);
      this.renderChat();
      if (started && this.currentRoomId == roomId && !this.isRoomRunning(roomId)) {
         this.startDiscussion();
      }
   }

   private void maybeShowPendingInquiry(long roomId) {
      AppDatabase.GmInquiry q = this.db.latestGmInquiry(roomId);
      if (q != null && "pending".equals(q.status)) {
         this.ui.post(() -> this.showInquiryDraft(q.id));
      }
   }

   private void maybeResumeInterrupted(long roomId) {
      if (roomId <= 0L) return;
      if (this.currentRoomId != roomId) return;
      if (this.isRoomRunning(roomId)) return;
      if (this.roomRuns.size() >= MAX_PARALLEL_ROOMS) return;
      AppDatabase.GmRoom r = this.db.getGmRoom(roomId);
      if (r == null || !r.started) return;
      if (r.lastRound <= 0) return;

      AppDatabase.GmInquiry q = this.db.latestGmInquiry(roomId);
      if (q != null && "pending".equals(q.status)) return;
      android.util.Log.i("VC_GM", "自动续跑被中断的讨论 room=" + roomId + " round=" + r.lastRound);
      this.startDiscussion();
   }

   private void showInquiryDraft(long inquiryId) { inquiry().showInquiryDraft(inquiryId); }



   private void setHeaderButtons(boolean inRoom) {

      if (this.confirmButton != null) {
         this.confirmButton.setVisibility(inRoom ? this.confirmButton.getVisibility() : 8);
         if (inRoom) this.refreshConfirmButton();
      }

      if (this.membersButton != null) {

         this.membersButton.setVisibility(8);
      }

      if (this.adminButton != null) {

         this.adminButton.setVisibility(inRoom ? 0 : 8);
         if (inRoom && this.currentRoomId > 0L) this.refreshAdminButtonBadge();
      }

      if (this.settingsButton != null) {
         this.settingsButton.setVisibility(inRoom ? 0 : 8);
      }
   }

   private void refreshAdminButtonBadge() {
      if (this.adminButton == null || this.currentRoomId <= 0L) return;

      int n = 0;
      try { n = this.db.countUnreadGmAdminMessages(this.currentRoomId); } catch (Exception ignored) { }
      this.adminButton.setText(n > 0 ? "🧑‍✈️ 管理员 " + n : "🧑‍✈️ 管理员");
      this.adminButton.setTextColor(this.col(n > 0 ? color.danger : color.accent));
   }

   private Button startButton;

   private long startButtonRoomId = 0L;

   private void refreshStartButton() {
      if (this.startButton == null || this.startButtonRoomId <= 0L) return;
      AppDatabase.GmRoom r = this.db.getGmRoom(this.startButtonRoomId);
      if (r == null) return;

      boolean on = r.started;
      if (on) {
         this.startButton.setText("\u23f9 停止");
         this.startButton.setBackgroundResource(drawable.btn_secondary);
         this.startButton.setTextColor(this.col(color.danger));
      } else {
         this.startButton.setText("\u25b6 讨论");
         this.startButton.setBackgroundResource(drawable.btn_primary);
         this.startButton.setTextColor(this.col(color.onAccent));
      }
   }

   private void refreshRetryButton() {

      this.renderChat();
   }

   private void onStartButtonClick(long roomId) {
      AppDatabase.GmRoom rr = this.db.getGmRoom(roomId);
      if (rr == null) return;

      if (rr.started) {

         this.db.setGmRoomStarted(roomId, false);
         this.db.setGmRoomBlockedUntil(roomId, 0L);
         this.stopDiscussion(roomId);

         this.resetRoomBuf(roomId);
         this.detachLiveMemberCard();
         this.db.insertGmMessage(roomId, 0L, "系统", "⚙️",
                 "已暂停讨论（重新打开「▶ 讨论」后才能继续）。", false, "system", 0);
         this.renderChat();
      } else {

         List<AppDatabase.GmMember> members = this.db.listGmMembers(roomId);
         if (members.isEmpty()) {
            this.showToast("先添加成员（点右上角「\ud83d\udc65 成员」）");
            return;
         }
         this.db.setGmRoomStarted(roomId, true);

         this.db.setGmRoomBlockedUntil(roomId, 0L);

         boolean hasAsk = this.db.countGmUserMessages(roomId) > 0;
         boolean alreadyDiscussed = this.db.countGmMemberMessages(roomId) > 0;
         if (hasAsk) {
            this.db.insertGmMessage(roomId, 0L, "系统", "⚙️",
                    alreadyDiscussed ? "已开启讨论：接着之前的内容继续。"
                                     : "已开启讨论：开始讨论你说的需求。", false, "system", 0);
            this.renderChat();
            this.startDiscussion();
         } else {
            this.db.insertGmMessage(roomId, 0L, "系统", "⚙️",
                    "已开启讨论：说出你的需求，成员们就会开始讨论。", false, "system", 0);
            this.showToast("已开启讨论：说出你的需求，他们就会开始");
            this.renderChat();
         }
      }
      this.refreshStartButton();
   }

   private void onRetryButtonClick(long roomId) {
      AppDatabase.GmRoom rr = this.db.getGmRoom(roomId);
      if (rr == null) return;
      if (!rr.started) {
         this.showToast("先打开「▶ 讨论」开关，再点重试");
         return;
      }

      String failed = this.pendingFailureRoleName(roomId);
      long left = rr.blockedUntil - System.currentTimeMillis();
      this.db.setGmRoomBlockedUntil(roomId, 0L);

      if (this.isRoomRunning(roomId)) {

         this.showToast("已重试：" + (failed == null ? "继续讨论" : "接着 " + failed + " 继续")
                 + (left > 5000L ? "（原冷却还剩 " + this.fmtDuration((int) (left / 1000L)) + "）" : ""));
      } else {

         this.showToast("重新开始讨论（从断掉的角色继续）");
         this.startDiscussion();
      }
      this.refreshRetryButton();
   }

   private String pendingFailureRoleName(long roomId) {
      try {
         List<AppDatabase.GmMessage> msgs = this.db.listGmMessages(roomId, 200);
         if (msgs.isEmpty()) return null;

         for (int i = msgs.size() - 1; i >= 0; --i) {
            AppDatabase.GmMessage m = msgs.get(i);
            String kind = m.kind == null ? "" : m.kind;
            if (!"system".equals(kind)) break;
            String c = m.content == null ? "" : m.content;
            if (!c.contains("请求失败")) continue;

            String name = this.roleNameFromFailureNotice(c);
            if (name == null) continue;

            AppDatabase.GmMember failed = this.findMemberByName(roomId, name);
            if (failed == null) continue;

            boolean recovered = false;
            for (AppDatabase.GmMessage mm : msgs) {
               if (mm.id > m.id && mm.memberId == failed.id && !mm.isThought) {
                  recovered = true;
                  break;
               }
            }
            return recovered ? null : failed.name;
         }
         return null;
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "判定失败角色异常: " + e.getMessage());
         return null;
      }
   }

   private String fmtDuration(int seconds) {
      return com.linyuan.app.core.DurationText.cooldown(seconds);
   }

   private String stripCooldownMarker(String err) {
      return GmRetryPolicy.stripCooldownMarker(err);
   }

   private void renderChat() { roomPage().renderChat(); }


   private void jumpToMessageSeq(final int seq) {
      if (this.chatList == null) return;
      final String tag = "gmseq_" + seq;
      View target = this.chatList.findViewWithTag(tag);
      if (target == null) {
         if (this.renderMsgLimit < this.db.countGmMessages(this.viewRoomId)) {
            this.userReadingHistory = true;
            this.renderMsgLimit = Math.max(this.renderMsgLimit + 120, seq + 60);
            this.renderChat();
            this.chatList.post(() -> this.jumpToMessageSeq(seq));
         } else {
            this.showToast("找不到 #" + seq);
         }
         return;
      }
      this.userReadingHistory = true;
      if (this.chatScroll != null) {
         int y = target.getTop();
         View p = (View) target.getParent();
         while (p != null && p != this.chatList) { y += p.getTop(); p = (View) p.getParent(); }
         this.chatScroll.smoothScrollTo(0, Math.max(0, y - this.dp(80)));
      }
      android.graphics.drawable.Drawable old = target.getBackground();
      target.setBackgroundColor(0x33E8791A);
      target.postDelayed(() -> target.setBackground(old), 1600L);
   }

   private void showActionSheet(String title, String[] opts, java.util.function.IntConsumer onPick) {
      LinearLayout box = new LinearLayout(this.activity);
      buildActionSheetShell(box, title);
      final Dialog dlg = new Dialog(this.activity);

      addActionSheetRows(box, opts, dlg, onPick);
      addActionSheetCancel(box, dlg);
      dlg.setContentView(box);
      sizeActionSheetWindow(dlg, opts.length);
      dlg.show();
   }

   /** 底板：圆角 20dp、描边、18/16/18/12 内边距；有标题就加一行 16sp 粗体。 */
   private void buildActionSheetShell(LinearLayout box, String title) {
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(16), this.dp(18), this.dp(12));
      if (title != null && !title.isEmpty()) {
         TextView h = new TextView(this.activity);
         h.setText(title);
         h.setTextColor(this.col(color.text));
         h.setTextSize(16.0F);
         h.setTypeface((Typeface) null, 1);
         box.addView(h);
      }
   }

   /** 可滚动的选项列表：每行一个圆角卡片，点按先关窗再回传下标。 */
   private void addActionSheetRows(LinearLayout box, String[] opts, final Dialog dlg,
                                   java.util.function.IntConsumer onPick) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout rows = new LinearLayout(this.activity);
      rows.setOrientation(1);
      sv.addView(rows);
      for (int i = 0; i < opts.length; i++) {
         final int idx = i;
         TextView row = new TextView(this.activity);
         row.setText(opts[i]);
         row.setTextColor(this.col(color.text));
         row.setTextSize(14.0F);
         row.setPadding(this.dp(14), this.dp(13), this.dp(14), this.dp(13));
         GradientDrawable rbg = new GradientDrawable();
         rbg.setColor(this.col(color.surfaceInput));
         rbg.setCornerRadius((float) this.dp(12));
         rbg.setStroke(this.dp(1), this.col(color.border));
         row.setBackground(rbg);
         LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
         rlp.setMargins(0, this.dp(8), 0, 0);
         row.setOnClickListener((v) -> { dlg.dismiss(); if (onPick != null) onPick.accept(idx); });
         rows.addView(row, rlp);
      }

      LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      svlp.setMargins(0, this.dp(4), 0, 0);
      box.addView(sv, svlp);
   }

   /** 底部「取消」：只关窗。 */
   private void addActionSheetCancel(LinearLayout box, final Dialog dlg) {
      Button cancel = this.ghostButton("\u53d6\u6d88");
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, this.dp(12), 0, 0);
      cancel.setOnClickListener((v) -> dlg.dismiss());
      box.addView(cancel, clp);
   }

   /** 窗口尺寸：宽 86%，高按「130dp + 每项 76dp」估，最多 85% 屏高。 */
   private void sizeActionSheetWindow(Dialog dlg, int optionCount) {
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int) (this.activity.getResources().getDisplayMetrics().widthPixels * 0.86F);

         int estDp = 130 + optionCount * 76;
         int maxPx = (int) (this.activity.getResources().getDisplayMetrics().heightPixels * 0.85F);
         lp.height = Math.min(this.dp(estDp), maxPx);
         dlg.getWindow().setAttributes(lp);
      }
   }

   private void appendInquiryCard(long roomId) { cards().appendInquiryCard(roomId); }

   private void appendVisionRetryCard(long roomId) { cards().appendVisionRetryCard(roomId); }

   private void appendFailureCard(long roomId) { cards().appendFailureCard(roomId); }

   private View buildMessageCard(AppDatabase.GmMessage m) { return cards().buildMessageCard(m); }

   private LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor,
                                       int bgColor, boolean startCollapsed, boolean mono) {
      return cards().addGmSection(parent, title, bodyText, accentColor, bgColor, startCollapsed, mono);
   }

   private LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor,
                                       int bgColor, boolean startCollapsed, boolean mono, long msgId, String sectionTag) {
      return cards().addGmSection(parent, title, bodyText, accentColor, bgColor, startCollapsed, mono, msgId, sectionTag);
   }

   private LinearLayout addToolSection(LinearLayout parent, String toolLog, long msgId) {
      return cards().addToolSection(parent, toolLog, msgId);
   }

   private long inferResumeAnchor(long roomId) {
      try {
         List<AppDatabase.GmMessage> msgs = this.db.listGmMessages(roomId, 200);
         if (msgs.isEmpty()) return -1L;

         for (int i = msgs.size() - 1; i >= 0; --i) {
            AppDatabase.GmMessage m = msgs.get(i);
            String kind = m.kind == null ? "" : m.kind;
            if (!"system".equals(kind)) break;
            String c = m.content == null ? "" : m.content;
            if (!c.contains("请求失败")) continue;

            String name = GmResumeAnchor.roleNameFromFailureNotice(c);
            if (name == null) continue;
            AppDatabase.GmMember failed = this.findMemberByName(roomId, name);
            if (failed == null) continue;

            if (GmResumeAnchor.memberSpokeAfter(msgs, m.id, failed.id)) continue;

            long anchor = GmResumeAnchor.anchorBefore(
                    this.orderMembersForRound(this.db.listGmMembers(roomId)), failed.id);
            android.util.Log.i("VC_GM", "续跑锚点=重试失败角色 room=" + roomId
                    + " failed=" + failed.name + "(id=" + failed.id + ") anchor=" + anchor);
            return anchor;
         }

         long lastSpeaker = GmResumeAnchor.lastSpeakingMemberId(msgs);
         return lastSpeaker > 0L ? lastSpeaker : -1L;
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "推断续跑点失败: " + e.getMessage());
         return -1L;
      }
   }

   private String roleNameFromFailureNotice(String content) {
      return GmResumeAnchor.roleNameFromFailureNotice(content);
   }

   private AppDatabase.GmMember findMemberByName(long roomId, String name) {
      if (name == null) return null;
      for (AppDatabase.GmMember m : this.db.listGmMembers(roomId)) {
         if (name.equals(m.name)) return m;
      }
      return null;
   }

   private void scrollChatToBottom() {
      if (this.chatScroll != null) {
         this.chatScroll.post(() -> this.chatScroll.fullScroll(130));
      }
   }

   private void followLiveScrollIfWatching() {
      if (this.chatScroll == null) return;

      if (this.chatUserTouching) return;
      if (this.userReadingHistory) return;
      this.chatScroll.post(() -> {
         if (this.chatUserTouching || this.userReadingHistory) return;
         this.chatScroll.fullScroll(130);
      });
   }

   private void jumpToLatest() {
      this.userReadingHistory = false;
      this.scrollChatToBottom();
   }

   private void updateReadingHistoryFlag() {

      if (this.rebuildingChat) return;
      if (this.chatScroll != null) {
         View child = this.chatScroll.getChildAt(0);
         if (child != null) {
            boolean nearBottom;
            try {
               nearBottom = child.getHeight() - (this.chatScroll.getScrollY() + this.chatScroll.getHeight()) < this.dp(80);
            } catch (Exception var4) {
               return;
            }

            this.userReadingHistory = !nearBottom;
         }
      }
   }

   private void updateChatArrow() {
      if (this.chatJumpArrow != null && this.chatScroll != null) {
         View child = this.chatScroll.getChildAt(0);
         if (child != null) {
            boolean nearBottom = child.getHeight() - (this.chatScroll.getScrollY() + this.chatScroll.getHeight()) < this.dp(120);
            this.chatJumpArrow.setVisibility(nearBottom ? 8 : 0);
         }
      }
   }

   private String describeGroupImages(String text) {
      GmImageVision.Result r = GmImageVision.describe(text, path -> {
         try {
            String b64 = this.readImageAsBase64(path);
            if (b64 == null) return null;
            return AiClient.describeImage(this.settings,
                    b64, VisionUserPrompt.DESCRIBE_PROMPT);
         } catch (Exception e) {
            android.util.Log.w("VC_IMG", "群聊图片识别失败: " + e.getMessage());
            return null;
         }
      });
      this.lastImageVisionFailed = r.failed;
      return r.text;
   }

   private String readImageAsBase64(String path) {
      return files().readImageAsBase64(path);
   }

   private int lastImageVisionFailed = 0;

   private boolean onUserSays(String text) {
      if (this.currentRoomId <= 0L) {
         return false;
      } else if (this.isRoomRunning(this.currentRoomId)) {
         this.showToast("这个群正在讨论中…可先暂停");
         return false;
      } else {
         AppDatabase.GmRoom room = this.db.getGmRoom(this.currentRoomId);
         if (room == null) {
            return false;
         } else {
            List<AppDatabase.GmMember> members = this.db.listGmMembers(this.currentRoomId);
            if (members.isEmpty()) {
               this.showToast("先添加成员（点右上角「\ud83d\udc65 成员」）");
               return false;
            }

            final String textToStore = text.contains("@@IMG:") ? this.describeGroupImages(text) : text;
            final int visionFailed = this.lastImageVisionFailed;
            if (visionFailed > 0) {

               this.showToast("有 " + visionFailed + " 张图片没识别成功，可以点聊天区的「重新识别」再试");
            }

            if (!room.started) {

               this.db.insertGmMessage(this.currentRoomId, 0L, "我", "\ud83d\ude4b", textToStore, false, "chat", 0);
               this.renderChat();
               this.showToast("已记下你的需求。点下面「▶ 讨论」开启，他们就会开始讨论");
               return true;
            } else {
               this.db.insertGmMessage(this.currentRoomId, 0L, "我", "\ud83d\ude4b", textToStore, false, "chat", 0);
               this.renderChat();
               this.startDiscussion();
               return true;
            }
         }
      }
   }

   public void showFullScreenEditor(EditText target) {
      GmFullScreenEditor.show(new GmFullScreenEditor.Host() {
         public Activity activity() { return GroupChatManager.this.activity; }
         public int dp(int v) { return GroupChatManager.this.dp(v); }
         public int col(int res) { return GroupChatManager.this.col(res); }
         public Button ghostButton(String text) { return GroupChatManager.this.ghostButton(text); }
      }, target);
   }

   private void startDiscussion() {
      long roomId = this.currentRoomId;
      if (roomId <= 0L) return;
      if (!admitDiscussionStart(roomId)) return;

      final RoomRun run = this.runOf(roomId);
      run.stop.set(false);
      run.awaitingInquiry = false;

      this.resetRoomBuf(roomId);
      this.detachLiveMemberCard();

      prepareDiscussionSession(roomId);
      startDiscussionThread(roomId, run);
   }

   /** 启动闸门：同群在跑、上一场迟迟未收尾（最多等 20×300ms 后接管）、并行上限三道检查。 */
   private boolean admitDiscussionStart(long roomId) {
      RoomRun priorRun = this.roomRuns.get(roomId);
      if (priorRun != null && !priorRun.stop.get()) {
         this.showToast("这个群正在讨论中");
         return false;
      }
      if (priorRun != null) {
         int tries = this.pendingStartTries.merge(roomId, 1, Integer::sum);
         if (tries <= 20) {
            this.ui.postDelayed(this::startDiscussion, 300L);
            return false;
         }

         android.util.Log.w("VC_GM", "room=" + roomId + " 上一场讨论迟迟未收尾，强制接管重启");
         this.roomRuns.remove(roomId);
      }
      this.pendingStartTries.remove(roomId);

      if (this.roomRuns.size() >= MAX_PARALLEL_ROOMS) {
         this.showToast("已有 " + this.roomRuns.size() + " 个群在同时讨论（上限 " + MAX_PARALLEL_ROOMS + "），请先停一个再开");
         return false;
      }
      return true;
   }

   /** 进场：占用后台工作、点亮运行态、刷新开始按钮、落系统消息并重绘。 */
   private void prepareDiscussionSession(long roomId) {
      this.beginBgWork("discuss");
      this.running = true;
      this.runningRoomId = roomId;
      this.refreshStartButton();
      this.db.insertGmMessage(roomId, 0L, "系统", "⚙️", "\ud83e\udd16 讨论开始（自由发言，可沉默；一直讨论到全员确认最终方案为止）", false, "system", 0);
      this.renderChat();
   }

   /** 讨论线程：进入主循环；任何未捕获异常都交给 handleDiscussionCrash 收尾。 */
   private void startDiscussionThread(long roomId, final RoomRun run) {
      this.bgExecute(this.discussExecutor, () -> {

         android.util.Log.i("VC_GM", "讨论线程启动 room=" + roomId + " | " + this.discussPoolStat());
         try {
            this.runDiscussionLoop(roomId, run);
         } catch (Throwable t) {
            handleDiscussionCrash(roomId, t);
         }
      });
   }

   /** 线程崩溃收尾：摘运行态、关后台工作、复位前台标志与阻塞时间、插系统消息。 */
   private void handleDiscussionCrash(long roomId, Throwable t) {
      android.util.Log.w("VC_GM", "讨论线程异常退出 room=" + roomId + " : " + t);

      try { this.roomRuns.remove(roomId); } catch (Throwable ignored) { }
      if (this.roomRuns.isEmpty()) {
         try { this.endBgWork("discuss"); } catch (Throwable ignored) { }
      }
      if (this.runningRoomId == roomId) {
         this.running = false;
         this.runningRoomId = 0L;
      }
      try { this.db.setGmRoomBlockedUntil(roomId, 0L); } catch (Throwable ignored) { }
      this.ui.post(() -> this.resetRoomBuf(roomId));
      try {
         this.db.insertGmMessage(roomId, 0L, "系统", "⚠️",
                 "讨论异常结束：" + t, false, "system", 0);
      } catch (Throwable ignored) { }
   }

   private static final class SpeakGate {
      enum Kind { SKIP_MEMBER, BREAK, END_LIMIT, DELIVERED }

      final Kind kind;
      final SpeakOutcome outcome;

      SpeakGate(Kind kind, SpeakOutcome outcome) {
         this.kind = kind;
         this.outcome = outcome;
      }
   }

   private SpeakGate speakMemberTurn(final long roomId, final int round,
                                     final AppDatabase.GmMember mem, final RoomRun run,
                                     final int ctxBudget, final String pullableNamesThisRound)
           throws InterruptedException {
      AppDatabase.GmMember memNow = this.db.getGmMember(mem.id);
      if (memNow == null) memNow = mem;

      int spokenNow = memNow.maxMsgs > 0 ? this.db.countGmMemberSpeeches(roomId, memNow.id) : 0;
      if (!(memNow.active && (memNow.maxMsgs <= 0 || spokenNow < memNow.maxMsgs))) {
         return new SpeakGate(SpeakGate.Kind.SKIP_MEMBER, null);
      }

      AppDatabase.GmRoom roomNow = this.db.getGmRoom(roomId);
      if (roomNow != null && roomNow.maxTotalMsgs > 0 && this.db.countGmMessages(roomId) >= roomNow.maxTotalMsgs) {
         this.db.insertGmMessage(roomId, 0L, "系统", "⚙️", "已达全群消息上限，讨论结束。", false, "system", 0);
         return new SpeakGate(SpeakGate.Kind.END_LIMIT, null);
      }

      if (!this.waitWhilePaused(roomId)) {
         return new SpeakGate(SpeakGate.Kind.BREAK, null);
      }

      long paceWaitMs = GmSpeakPacing.waitMs(roomNow, run.lastTurnEndAt,
              System.currentTimeMillis(), RANDOM);
      if (paceWaitMs > 0L) {
         this.ui.post(() -> {
            if (this.titleText != null && this.currentRoomId == roomId) {
               this.titleText.setText("群聊（" + mem.name + " " + paceWaitMs / 1000L + " 秒后发言）");
            }

         });
         long end = System.currentTimeMillis() + paceWaitMs;

         boolean waitOk = true;
         while(System.currentTimeMillis() < end && !run.stop.get()) {
            if (!this.waitWhilePaused(roomId)) { waitOk = false; break; }
            Thread.sleep(300L);
         }

         if (run.stop.get() || !waitOk) {
            return new SpeakGate(SpeakGate.Kind.BREAK, null);
         }
      }

      try { WorkSound.resetTurn(); } catch (Exception ignored) {}

      SpeakOutcome outcome = this.speakMemberWithRetries(roomId, round, mem, run, ctxBudget, pullableNamesThisRound);
      if (outcome.skipped) {
         return new SpeakGate(SpeakGate.Kind.SKIP_MEMBER, outcome);
      }
      return new SpeakGate(SpeakGate.Kind.DELIVERED, outcome);
   }

   /** 一次发言请求的结果：成功时带 res 与耗时，失败时带异常（不重试）。 */
   private static final class SpeakAttempt {
      final AiClient.GmSpeakResult res;
      final long durationMs;
      final Exception error;

      SpeakAttempt(AiClient.GmSpeakResult res, long durationMs, Exception error) {
         this.res = res;
         this.durationMs = durationMs;
         this.error = error;
      }
   }

   /** 真正发一次发言请求：拼上下文、发请求、记耗时。失败原样返回，由调用方决定重试。 */
   private SpeakAttempt speakMemberAttempt(final long roomId, final int round,
                                           final AppDatabase.GmMember cur, final RoomRun run,
                                           final int ctxBudget, final String pullableNamesThisRound,
                                           final boolean retrying, final AiClient.SpeakLimits speakLimits) {
      AppDatabase.GmRoom snapRoom = this.db.getGmRoom(roomId);
      String ctx = this.buildRoomContext(roomId, snapRoom == null ? 100000 : snapRoom.contextLimit, cur.id, round);

      final long toolMemTok = this.toolDetailTokOf.getOrDefault(cur.id, 0L);
      final long sharedTok = this.estimateRoomTokens(roomId);
      final long ownCtxTok = sharedTok
              + AiClient.estimateTokensText(cur.prompt)
              + toolMemTok;
      final int sharedTokInt = (int) Math.min((long) Integer.MAX_VALUE, sharedTok);
      final String mName = cur.name;

      this.ui.post(() -> {
         if (this.titleText != null && this.currentRoomId == roomId) {
            this.titleText.setText("群聊（" + mName + (retrying ? " 重试中…" : " 思考中…"));
         }
      });
      try {
         final long t0 = System.currentTimeMillis();
         this.roomSpeakMemberId.put(roomId, cur.id);
         AiClient.GmSpeakResult res = AiClient.groupChatSpeak(cur.baseUrl, cur.apiKey, cur.model, cur.name, cur.roleDesc, cur.prompt, ctx, cur.canSearch, snapRoom == null ? 110000 : snapRoom.maxOutputTokens, cur.thinkLevel, run.stop, (toolName, toolArgs) -> this.handleGroupTool(roomId, toolName, toolArgs), this.memberSpeakListener(roomId, cur), ctxBudget, sharedTokInt, snapRoom == null ? 0 : snapRoom.langMode, speakLimits, toolMemTok, ownCtxTok,

                 round,
                 pullableNamesThisRound, run.minorityPhase,

                 this.memStoreTokOf.getOrDefault(cur.id, 0L));
         return new SpeakAttempt(res, System.currentTimeMillis() - t0, null);
      } catch (Exception e) {
         return new SpeakAttempt(null, 0L, e);
      }
   }

   /** 单个成员的一次发言（含重试、重复退化、管理员接管），返回最终结果。 */
   private SpeakOutcome speakMemberWithRetries(final long roomId, final int round,
                                              final AppDatabase.GmMember mem, final RoomRun run,
                                              final int ctxBudget, final String pullableNamesThisRound) {
      AiClient.GmSpeakResult res = null;
      long speakDurMs = 0L;
      int retryCount = 0;
      boolean skipped = false;

      int repeatRetryCount = 0;

      String lastRepeatSample = null;
      int lastRepeatCount = 0;

      int takeoverCount = 0;
      while (true) {
         AppDatabase.GmMember fetched = this.db.getGmMember(mem.id);
         if (fetched == null) fetched = mem;
         if (fetched == null) { skipped = true; break; }

         final AppDatabase.GmMember cur = fetched;
         final AiClient.SpeakLimits speakLimits = this.speakLimitsFor(roomId);
         if (cur.name != null && cur.name.contains("阈值")) {
            speakLimits.toolMaxIter = 100;
         }

         SpeakAttempt attempt = this.speakMemberAttempt(roomId, round, cur, run, ctxBudget,
                 pullableNamesThisRound, retryCount > 0, speakLimits);

         if (attempt.error != null) {
            SpeakErrorStep step = handleSpeakError(roomId, round, cur, attempt.error,
                    retryCount, takeoverCount, run.stop.get());
            takeoverCount = step.takeoverCount;
            if (step.retry) {
               ++retryCount;
               continue;
            }
            if (step.waitThenRetry) {
               if (!this.waitWhilePaused(roomId)) { skipped = true; break; }
               ++retryCount;
               continue;
            }
            skipped = true;
            break;
         }

         res = attempt.res;
         speakDurMs = attempt.durationMs;

         if (res != null && res.repeatAborted) {
            lastRepeatSample = res.repeatSample;
            lastRepeatCount = res.repeatCount;
            if (retryAfterRepeatAbort(roomId, round, cur, res, speakLimits, repeatRetryCount)) {
               ++repeatRetryCount;
               continue;
            }
            this.askAdminForRepeatFailure(roomId, cur, round, lastRepeatSample, lastRepeatCount);
            skipped = true;
            break;
         }

         if (res != null && res.toolFailCount > 0) {
            if (retryAfterToolFail(roomId, round, cur, res, speakLimits, repeatRetryCount)) {
               ++repeatRetryCount;
               continue;
            }
         }

         break;
      }
      return new SpeakOutcome(res, speakDurMs, skipped);
   }

   private static final class SpeakErrorStep {
      final int takeoverCount;
      final boolean retry;
      final boolean waitThenRetry;

      SpeakErrorStep(int takeoverCount, boolean retry, boolean waitThenRetry) {
         this.takeoverCount = takeoverCount;
         this.retry = retry;
         this.waitThenRetry = waitThenRetry;
      }
   }

   /** 一次请求失败后的处置：记账/通知/必要时找管理员，返回下一步是重试、等待后重试还是跳过。 */
   private SpeakErrorStep handleSpeakError(final long roomId, final int round,
                                           final AppDatabase.GmMember cur, final Throwable error,
                                           final int retryCount, final int takeoverCount,
                                           final boolean stopped) {
      String err = error.getMessage();
      this.clearLiveMemberCard(roomId);

      this.db.insertGmAnomaly(roomId, round, cur.id, cur.name, "api_fail",
              "角色调用失败：" + (err == null ? "未知" : err), null);
      if (stopped) {
         this.db.insertGmMessage(roomId, 0L, "系统", "⚠️", cur.name + " 调用失败，已按「停止」跳过：" + err, false, "system", 0);
         this.ui.post(this::renderChat);
         return new SpeakErrorStep(takeoverCount, false, false);
      }

      FailureVerdict verdict = this.handleSpeakFailure(
              roomId, round, cur, err, retryCount, takeoverCount);
      if (verdict.kind == FailureVerdict.Kind.RETRY) {
         return new SpeakErrorStep(verdict.takeoverCount, true, false);
      }
      if (verdict.kind == FailureVerdict.Kind.WAIT_THEN_RETRY) {
         return new SpeakErrorStep(verdict.takeoverCount, false, true);
      }
      return new SpeakErrorStep(verdict.takeoverCount, false, false);
   }

   /** 生成退化重复：记异常；还能原参数重跑就返回 true（调用方负责计数后 continue）。 */
   private boolean retryAfterRepeatAbort(final long roomId, final int round,
                                         final AppDatabase.GmMember cur, final AiClient.GmSpeakResult res,
                                         final AiClient.SpeakLimits speakLimits, final int repeatRetryCount) {
      this.clearLiveMemberCard(roomId);

      this.db.insertGmAnomaly(roomId, round, cur.id, cur.name, "repeat",
              "生成退化重复：同一片段重复约 " + res.repeatCount + " 次",
              res.repeatSample);
      if (repeatRetryCount < speakLimits.repeatRetry) {
         android.util.Log.w("VC_GM", "「" + cur.name + "」本轮生成循环（"
                 + res.repeatCount + " 次 × " + res.repeatSample + "），"
                 + "丢弃并原参数重跑第 " + (repeatRetryCount + 1) + "/" + speakLimits.repeatRetry + " 次");
         this.db.insertGmAnomaly(roomId, round, cur.id, cur.name, "repeat_retry",
                 "第 " + (repeatRetryCount + 1) + "/" + speakLimits.repeatRetry
                         + " 次重跑（参数不变）", null);
         return true;
      }

      android.util.Log.w("VC_GM", "「" + cur.name + "」连续 "
              + (speakLimits.repeatRetry + 1) + " 次生成循环，转管理员校验");
      return false;
   }

   /** 本轮有工具调用失败：还能重跑就返回 true；用尽则照常采信本轮产出。 */
   private boolean retryAfterToolFail(final long roomId, final int round,
                                      final AppDatabase.GmMember cur, final AiClient.GmSpeakResult res,
                                      final AiClient.SpeakLimits speakLimits, final int repeatRetryCount) {
      this.db.insertGmAnomaly(roomId, round, cur.id, cur.name, "tool_fail",
              "本轮有 " + res.toolFailCount + " 次工具调用失败", null);
      if (repeatRetryCount < speakLimits.repeatRetry) {
         android.util.Log.w("VC_GM", "「" + cur.name + "」本轮有 "
                 + res.toolFailCount + " 次工具调用失败，丢弃产出重跑第 "
                 + (repeatRetryCount + 1) + "/" + speakLimits.repeatRetry + " 次");
         this.clearLiveMemberCard(roomId);
         return true;
      }
      android.util.Log.w("VC_GM", "「" + cur.name + "」工具反复失败且重跑用尽，"
              + "照常采信本轮产出（不阻塞讨论）");
      return false;
   }

   /** 一次请求失败后的处置：通知/记账/找管理员；返回下一步是重试、等待后重试，还是跳过该角色。 */
   private FailureVerdict handleSpeakFailure(final long roomId, final int round,
                                             final AppDatabase.GmMember cur, String err,
                                             int retryCount, int takeoverCount) {
      final GmRetryPolicy.Decision pd = GmRetryPolicy.decide(retryCount, err, cur.name);
      final int cooldownSec = pd.cooldownSec;
      final boolean rateLimited = pd.rateLimited;
      final boolean canAutoRetry = pd.canAutoRetry;
      final long waitMs = pd.waitMs;

      if (canAutoRetry) {
         this.db.setGmRoomBlockedUntil(roomId, System.currentTimeMillis() + waitMs);
      }
      String errShown = GmRetryPolicy.stripCooldownMarker(err);

      final String cardTip = pd.tip;

      recordSpeakFailure(roomId, round, cur, err, errShown, retryCount, cooldownSec, rateLimited, canAutoRetry);

      notifySpeakFailure(roomId, cur, errShown, cardTip);

      this.ui.post(() -> { this.renderChat(); this.refreshStartButton(); });
      if (canAutoRetry) {
         return new FailureVerdict(FailureVerdict.Kind.WAIT_THEN_RETRY, takeoverCount);
      }

      this.askAdminToHandleFailure(roomId, cur, round, errShown,
              rateLimited, cooldownSec, retryCount + 1);

      if (takeoverCount < MAX_ADMIN_TAKEOVER) {
         ++takeoverCount;
         this.db.setGmRoomBlockedUntil(roomId,
                 System.currentTimeMillis() + ADMIN_TAKEOVER_WAIT_MS);
         AdminWait wait = this.awaitAdminRetryDecision(roomId);
         this.adminApprovedRetry.remove(roomId);
         if (wait == AdminWait.STOPPED) {
            try { this.db.setGmRoomBlockedUntil(roomId, 0L); } catch (Exception ignored) { }
            return new FailureVerdict(FailureVerdict.Kind.SKIP, takeoverCount);
         }
         if (wait == AdminWait.APPROVED) {
            android.util.Log.i("VC_GM", "管理员/用户已批准重试「" + cur.name + "」，重新发起请求");
            return new FailureVerdict(FailureVerdict.Kind.RETRY, takeoverCount);
         }
         try { this.db.setGmRoomBlockedUntil(roomId, 0L); } catch (Exception ignored) { }
      } else {
         android.util.Log.w("VC_GM", "「" + cur.name + "」本轮已让管理员接管 "
                 + takeoverCount + " 次，不再重复，跳过该角色");
      }
      android.util.Log.w("VC_GM", "「" + cur.name + "」反复失败且管理员未批准重试，跳过该角色");
      return new FailureVerdict(FailureVerdict.Kind.SKIP, takeoverCount);
   }

   /** 失败记账：聊天里插系统提示 + 日志一行 + 异常表一条。 */
   private void recordSpeakFailure(long roomId, int round, AppDatabase.GmMember cur, String err,
                                   String errShown, int retryCount, int cooldownSec,
                                   boolean rateLimited, boolean canAutoRetry) {
      this.db.insertGmMessage(roomId, 0L, "系统", "⚠️",
              "⚠️ " + cur.name + " 请求失败：" + err, false, "system", 0);
      android.util.Log.w("VC_GM", "角色请求失败 room=" + roomId + " role=" + cur.name
              + " cooldown=" + cooldownSec + "s rateLimited=" + rateLimited
              + " canAutoRetry=" + canAutoRetry + " retry=" + retryCount
              + " : " + errShown);

      this.db.insertGmAnomaly(roomId, round, cur.id, cur.name, "api_fail",
              "请求失败" + (rateLimited ? "（限流，冷却 " + cooldownSec + "s）" : "（非限流）")
                      + "，第 " + (retryCount + 1) + " 次失败"
                      + (canAutoRetry ? "，将自动重试" : "，自动重试已用完，转管理员"),
              errShown);
   }

   /** 失败通知：群聊标题 + 角色 + 原因 + 卡片提示，通知异常只记日志。 */
   private void notifySpeakFailure(long roomId, AppDatabase.GmMember cur, String errShown, String cardTip) {
      final String failRole = cur.name;
      final String failWhy = errShown;
      try {
         AppDatabase.GmRoom roomForMsg = this.db.getGmRoom(roomId);
         com.linyuan.app.groupchat.ChatNotifier.notifyGroupFailure(
                 this.activity.getApplicationContext(), roomId,
                 roomForMsg == null ? "群聊" : roomForMsg.title,
                 failRole, failWhy + "\n" + cardTip);
      } catch (Exception ne) {
         android.util.Log.w("VC_GM", "失败通知发送异常: " + ne.getMessage());
      }
   }

   private static final class FailureVerdict {
      enum Kind { RETRY, WAIT_THEN_RETRY, SKIP }

      final Kind kind;
      final int takeoverCount;

      FailureVerdict(Kind kind, int takeoverCount) {
         this.kind = kind;
         this.takeoverCount = takeoverCount;
      }
   }

   /** 成员发言的流式回调：实时思考/正文、工具行、整轮丢弃。 */
   private AiClient.StreamListener memberSpeakListener(final long roomId, final AppDatabase.GmMember cur) {
      return new AiClient.StreamListener() {
         public void onReasoningDelta(String delta) {
            GroupChatManager.this.appendLiveMemberText(roomId, cur.name, cur.avatar, delta, true);
         }

         public void onContentDelta(String delta) {
            GroupChatManager.this.appendLiveMemberContent(roomId, cur.name, cur.avatar, delta);
         }

         public void onToolStart(String name, String argSummary) {
            GroupChatManager.this.appendLiveMemberTool(roomId, cur.name, cur.avatar, "调用 " + name + (argSummary != null && !argSummary.isEmpty() ? "（" + argSummary + "）" : ""), true);
         }

         public void onToolEnd(String name, String resultSummary) {
            GroupChatManager.this.appendLiveMemberTool(roomId, cur.name, cur.avatar, "✅ " + name + " 返回" + (resultSummary != null && !resultSummary.isEmpty() ? "：" + resultSummary : ""), false);
         }

         public void onRoundDiscarded(String reason) {
            GroupChatManager.this.discardLiveMemberRound(roomId, reason);
         }
      };
   }

   private enum AdminWait { APPROVED, REJECTED, STOPPED }

   /** 管理员接管后等结果：批准重试、明确拒绝，或房间已停/被删。 */
   private AdminWait awaitAdminRetryDecision(long roomId) {
      while (true) {
         if (this.isRoomStopped(roomId)) return AdminWait.STOPPED;
         if (this.adminApprovedRetry.contains(roomId)) {
            this.adminApprovedRetry.remove(roomId);
            return AdminWait.APPROVED;
         }
         AppDatabase.GmRoom parked = this.db.getGmRoom(roomId);
         if (parked == null) return AdminWait.STOPPED;
         long left = parked.blockedUntil - System.currentTimeMillis();
         if (left <= 0L) return parked.blockedUntil == 0L ? AdminWait.APPROVED : AdminWait.REJECTED;
         try { Thread.sleep(500L); } catch (InterruptedException ie) { return AdminWait.STOPPED; }
      }
   }

   /** 成员发言的最终结果；skipped=true 表示本轮跳过该成员。 */
   private static final class SpeakOutcome {
      final AiClient.GmSpeakResult res;
      final long durationMs;
      final boolean skipped;

      SpeakOutcome(AiClient.GmSpeakResult res, long durationMs, boolean skipped) {
         this.res = res;
         this.durationMs = durationMs;
         this.skipped = skipped;
      }
   }

   private enum RoundOutcome { CONTINUE, SKIPPED_TO_NEXT, AWAITING_INQUIRY, END, STOP }

   private static final class MemberTurn {
      final boolean spoke;
      final boolean askedNewQuestion;
      final boolean urgent;

      MemberTurn(boolean spoke, boolean askedNewQuestion, boolean urgent) {
         this.spoke = spoke;
         this.askedNewQuestion = askedNewQuestion;
         this.urgent = urgent;
      }
   }

   private MemberTurn applySpeakResult(final long roomId, final int round,
                                       final AppDatabase.GmMember mem, final AiClient.GmSpeakResult res,
                                       final RoomRun run, final long speakDurMs) {
      boolean spoke = res.speech != null && !res.speech.trim().isEmpty();
      String stored = GmText.storedContent(res.speech, res.thought, res.toolLog, res.finalConfirmed);

      QuestionStep qs = collectMemberQuestions(roomId, mem, res);
      deliverMemberFeedback(roomId, mem, res);
      pullBackExperts(roomId, mem, res, run);
      persistMemberSpeech(roomId, round, mem, res, stored, spoke, speakDurMs);

      this.clearLiveMemberCard(roomId);

      run.lastTurnEndAt = System.currentTimeMillis();

      this.db.setGmRoomProgress(roomId, round, mem.id);

      return new MemberTurn(spoke, qs.asked, qs.urgent);
   }

   private static final class QuestionStep {
      final boolean asked;
      final boolean urgent;

      QuestionStep(boolean asked, boolean urgent) {
         this.asked = asked;
         this.urgent = urgent;
      }
   }

   /** 成员本轮提的问题：去重后登记为待确认（没有新问题就不动库）。 */
   private QuestionStep collectMemberQuestions(final long roomId, final AppDatabase.GmMember mem,
                                               final AiClient.GmSpeakResult res) {
      if (res.question == null || res.question.trim().isEmpty()) return new QuestionStep(false, false);
      List<AppDatabase.GmInquiryItem> existing = this.db.listGmUnansweredQuestions(roomId);
      List<AppDatabase.GmInquiryItem> newQs = GmQuestionCollector.collect(
              existing, res.questions, res.question,
              res.questionOptions, res.questionMulti, mem.name);
      for (AppDatabase.GmInquiryItem q : newQs) {
         this.db.addGmPendingQuestion(roomId, mem.id, mem.name, q.question, q.options, q.multi);
      }
      return new QuestionStep(!newQs.isEmpty(), res.questionUrgent);
   }

   /** 成员本轮给的反馈：逐条入库，并推一条「群里有人提反馈」的通知。 */
   private void deliverMemberFeedback(final long roomId, final AppDatabase.GmMember mem,
                                      final AiClient.GmSpeakResult res) {
      if (res.feedback == null || res.feedback.isEmpty()) return;
      for (AiClient.GmFeedbackItem fb : res.feedback) {
         if (fb == null || fb.title == null) continue;
         this.db.insertGmFeedback(roomId, mem.id, mem.name, mem.avatar,
                 fb.category, fb.title, fb.detail, fb.context);
      }

      final int fbCount = res.feedback.size();
      final String fbFirst = res.feedback.get(0).title;
      try {
         AppDatabase.GmRoom roomForFb = this.db.getGmRoom(roomId);
         com.linyuan.app.groupchat.ChatNotifier.notifyGroupFailure(
                 this.activity.getApplicationContext(), roomId,
                 roomForFb == null ? "群聊" : roomForFb.title,
                 mem.name + (fbCount > 1 ? " 等 " + fbCount + " 条反馈" : " 反馈"),
                 fbFirst + "\n（在群聊列表点「💬 反馈」查看）");
      } catch (Exception ne) {
         android.util.Log.w("VC_GM", "反馈通知发送异常: " + ne.getMessage());
      }
   }

   /** 少数派续议时，把成员点名的人重新拉回讨论（每人只拉一次）。 */
   private void pullBackExperts(final long roomId, final AppDatabase.GmMember mem,
                                final AiClient.GmSpeakResult res, final RoomRun run) {
      if (!run.minorityPhase || res.pulledExperts == null || res.pulledExperts.isEmpty()) return;
      List<AppDatabase.GmMember> pool = this.db.listGmMembers(roomId);

      Convergence pullConv = this.computeConvergence(roomId, run);
      for (String pn : res.pulledExperts) {
         for (AppDatabase.GmMember cand : pool) {
            if (!cand.active || cand.name == null || !cand.name.equals(pn)) continue;
            if (pullConv.notConfirmed.indexOf(cand.name) >= 0) continue;
            if (!run.pulledMemberIds.add(cand.id)) continue;
            String why = res.pulledReasons == null ? null : res.pulledReasons.get(pn);
            this.db.insertGmMessage(roomId, 0L, "系统", "\ud83d\udd17",
                    mem.name + " 把「" + cand.name + "」拉回了讨论"
                            + (why == null || why.trim().isEmpty() ? "。" : "：" + why.trim()),
                    false, "system", 0);
         }
      }
      this.ui.post(this::renderChat);
   }

   /** 落库本轮发言（或声明沉默）：消息、用量、确认轮次。 */
   private void persistMemberSpeech(final long roomId, final int round, final AppDatabase.GmMember mem,
                                    final AiClient.GmSpeakResult res, final String stored,
                                    final boolean spoke, final long speakDurMs) {
      if (spoke) {
         this.db.insertGmMessage(roomId, mem.id, mem.name, mem.avatar, stored, false, "chat", res.tokens, speakDurMs, res.contextTokens, res.completionTokens, res.genMs);
         this.db.addGmMemberUsage(mem.id, 1, (long)res.tokens);

         if (res.finalConfirmed) {
            this.db.setGmMemberConfirmedRound(mem.id, round);
         } else if (mem.confirmedRound > 0) {
            this.db.setGmMemberConfirmedRound(mem.id, 0);
         }
      } else if (res.declaredSilent) {

         this.db.insertGmMessage(roomId, mem.id, mem.name, mem.avatar, stored, true, "chat", res.tokens, speakDurMs, res.contextTokens, res.completionTokens, res.genMs);

         this.db.addGmMemberUsage(mem.id, 1, (long)res.tokens);
      }
   }

   private RoundOutcome finishRound(final long roomId, final int round, final boolean anySpokeThisRound,
                                    final int resumeSkipped, final boolean brokeForQuestion,
                                    final boolean urgentQuestion, final RoomRun run) {
      if (run.stop.get()) {
         return RoundOutcome.STOP;
      }

      boolean onlyResumeSkipped = GmRoundEnd.onlyResumeSkipped(anySpokeThisRound, resumeSkipped, brokeForQuestion);
      if (onlyResumeSkipped) {

         this.db.setGmRoomProgress(roomId, round + 1, 0L);
         this.db.insertGmMessage(roomId, 0L, "系统", "⚙️",
                 "本轮的 " + resumeSkipped + " 位角色上次已发言，直接进入第 " + (round + 1) + " 轮。",
                 false, "system", 0);
         this.ui.post(this::renderChat);
         return RoundOutcome.SKIPPED_TO_NEXT;
      }

      if (pauseForRoundInquiry(roomId, round, urgentQuestion, run)) {
         return RoundOutcome.AWAITING_INQUIRY;
      }

      this.processRoundEndOrderRequests(roomId, round);

      RoundOutcome minorityEnd = this.advanceMinorityPhase(roomId, round, run);
      if (minorityEnd != null) return minorityEnd;

      Convergence conv = this.computeConvergence(roomId, run);
      if (!anySpokeThisRound) {
         run.allSilentRounds++;
      } else {
         run.allSilentRounds = 0;
      }
      GmRoundEnd.Kind endKind = GmRoundEnd.decide(conv, anySpokeThisRound, run.allSilentRounds);
      if (announceRoundEnd(roomId, conv, endKind)) return RoundOutcome.END;

      this.db.insertGmMessage(roomId, 0L, "系统", "⚙️",
              "第 " + round + " 轮结束 · 已确认 " + conv.confirmed + "/" + conv.active + "。",
              false, "system", 0);
      this.ui.post(this::renderChat);
      return RoundOutcome.CONTINUE;
   }

   /** 轮末还有问题待确认：汇总成询问稿（或沿用没答完的那份）并挂起本轮，返回 true。 */
   private boolean pauseForRoundInquiry(final long roomId, final int round,
                                        final boolean urgentQuestion, final RoomRun run) {
      List<AppDatabase.GmInquiryItem> pend = this.db.listGmPendingQuestions(roomId);
      AppDatabase.GmInquiry openInq = this.db.latestGmInquiry(roomId);
      boolean hasOpenInquiry = openInq != null && "pending".equals(openInq.status);
      if (pend.isEmpty() && !hasOpenInquiry) return false;

      final long inqId;
      final int qCount;
      if (!pend.isEmpty() && !hasOpenInquiry) {

         this.db.insertGmMessage(roomId, 0L, "系统", "❓",
                 "有 " + pend.size() + " 个问题需要向你确认，已汇总成询问稿。"
                         + "（你方便时回答即可；他们不会因为你还没答就停下讨论。）"
                         + (urgentQuestion ? "（含紧急提问）" : ""),
                 false, "system", 0);
         inqId = this.db.insertGmInquiry(roomId, "第 " + round + " 轮 · 需要你确认的问题", pend);
         this.db.markGmPendingQuestionsAsked(roomId);
         qCount = pend.size();
      } else {

         inqId = openInq.id;
         qCount = openInq.items == null ? 0 : openInq.items.size();
      }

      this.ui.post(() -> {
         this.renderChat();

         if (this.isVisible() && this.viewRoomId == roomId
                 && !this.activity.isFinishing() && !this.activity.isDestroyed()) {
            this.showInquiryDraft(inqId);
         }
      });
      this.notifyInquiry(roomId, qCount);

      run.awaitingInquiry = true;
      return true;
   }

   /** 轮末判定为「该结束了」时插一条对应文案，返回 true。 */
   private boolean announceRoundEnd(final long roomId, final Convergence conv,
                                    final GmRoundEnd.Kind endKind) {
      if (endKind == GmRoundEnd.Kind.DONE) {
         this.db.insertGmMessage(roomId, 0L, "系统", "\u2705",
                 "全员（" + conv.active + " 位）都确认了最终方案，讨论完成。"
                         + "需要文档就在底部「\ud83d\udcc4 导出」里选一种。",
                 false, "system", 0);
         return true;
      }

      if (endKind == GmRoundEnd.Kind.DONE_BY_DEFAULT) {
         this.db.insertGmMessage(roomId, 0L, "系统", "\ud83d\udccc",
                 conv.confirmed + "/" + conv.active + " 位已确认，其余 "
                         + conv.notConfirmed.size() + " 位（" + GmText.joinNames(conv.notConfirmed, 6)
                         + "）连续两轮无新意见，视为默认同意，讨论完成。",
                 false, "system", 0);
         return true;
      }

      if (endKind == GmRoundEnd.Kind.ALL_SILENT) {
         this.db.insertGmMessage(roomId, 0L, "系统", "⚙️",
                 "连续两轮所有角色都选择了不发言，讨论结束。"
                         + (conv.notConfirmed.isEmpty() ? "" : " 未确认：" + GmText.joinNames(conv.notConfirmed, 8) + "。"),
                 false, "system", 0);
         return true;
      }
      return false;
   }

   /**
    * 轮末的少数派续议推进：够轮次且出现少数派就激活；已在续议中且少数派消失、全员确认就收尾。
    *
    * @return 需要直接结束整场讨论时返回 {@link RoundOutcome#END}；否则 null（继续常规判定）
    */
   private RoundOutcome advanceMinorityPhase(long roomId, int round, RoomRun run) {
      if (!run.minorityPhase && round < MINORITY_SPLIT_FROM_ROUND) return null;

      List<AppDatabase.GmMember> orderedAll = this.orderMembersForRound(this.db.listGmMembers(roomId));
      List<AppDatabase.GmMember> minority = this.computeMinority(roomId, orderedAll);
      Convergence conv = this.computeConvergence(roomId, run);
      GmMinorityPhase.Step step = GmMinorityPhase.decide(
              run.minorityPhase, round, MINORITY_SPLIT_FROM_ROUND, minority.size(), conv.done());

      if (step == GmMinorityPhase.Step.ACTIVATE) {
         run.minorityPhase = true;
         run.minorityStartRound = round;
         run.allSilentRounds = 0;

         this.db.insertGmMessage(roomId, 0L, "系统", "\ud83e\udd1d",
                 GmMinorityNotice.activated(conv.confirmed, conv.active, minority),
                 false, "system", 0);
         android.util.Log.i("VC_GM", "少数派续议激活 room=" + roomId + " round=" + round
                 + " minority=" + minority.size() + "/" + orderedAll.size());
         this.ui.post(this::renderChat);
         return null;
      }

      if (step == GmMinorityPhase.Step.END) {
         this.db.insertGmMessage(roomId, 0L, "系统", "\u2705",
                 GmMinorityNotice.doneAfter(round - run.minorityStartRound),
                 false, "system", 0);
         return RoundOutcome.END;
      }
      return null;
   }

   /** 一轮里所有成员的发言汇总，供轮末收尾使用。 */
   private static final class RoundTally {
      boolean anySpoke;
      boolean urgent;
      boolean brokeForQuestion;
      boolean endLimit;
      int resumeSkipped;
   }

   /**
    * 跑完一轮里的所有成员：续跑跳过、配额门槛、单成员发言、结果落库与界面刷新。
    * 这里只做「这一轮内」的事，轮末的收尾交给 finishRound。
    */
   private RoundTally runRoundMembers(long roomId, int round, int startRound, long resumeAfterMemberId,
         List<AppDatabase.GmMember> members, RoomRun run, int ctxBudget, String pullableNamesThisRound)
         throws InterruptedException {
      RoundTally tally = new RoundTally();
      int resumeSkipUntil = round == startRound
              ? GmResumeAnchor.skipUntilIndex(members, resumeAfterMemberId) : -1;
      for (int mi = 0; mi < members.size(); mi++) {
         final AppDatabase.GmMember mem = members.get(mi);
         if (run.stop.get()) break;

         if (round == startRound && GmResumeAnchor.skipForResume(
                 mi, mem.id, resumeSkipUntil, resumeAfterMemberId)) {
            ++tally.resumeSkipped;
            continue;
         }

         SpeakGate gate = this.speakMemberTurn(roomId, round, mem, run, ctxBudget, pullableNamesThisRound);
         if (gate.kind == SpeakGate.Kind.SKIP_MEMBER) continue;
         if (gate.kind == SpeakGate.Kind.BREAK) break;
         if (gate.kind == SpeakGate.Kind.END_LIMIT) {
            tally.endLimit = true;
            run.stop.set(true);
            break;
         }
         AiClient.GmSpeakResult res = gate.outcome.res;
         long speakDurMs = gate.outcome.durationMs;

         if (run.stop.get()) break;
         if (res == null) continue;

         MemberTurn turn = this.applySpeakResult(roomId, round, mem, res, run, speakDurMs);
         if (turn.spoke) tally.anySpoke = true;
         if (turn.urgent) tally.urgent = true;

         if (round >= INSTANT_QUESTION_FROM_ROUND && turn.askedNewQuestion) {
            tally.brokeForQuestion = true;
            break;
         }

         this.ui.post(() -> {
            this.renderChat();
            this.refreshRetryButton();
            this.refreshConfirmButton();
         });
      }
      return tally;
   }

   /** 讨论主循环的起点：词元预算、硬停线、断点轮次与「从哪位成员之后继续」。 */
   private static final class DiscussionStart {
      final int ctxBudget;
      final int ctxHardStop;
      final int startRound;
      final long resumeAfterMemberId;

      DiscussionStart(int ctxBudget, int ctxHardStop, int startRound, long resumeAfterMemberId) {
         this.ctxBudget = ctxBudget;
         this.ctxHardStop = ctxHardStop;
         this.startRound = startRound;
         this.resumeAfterMemberId = resumeAfterMemberId;
      }
   }

   private static final int MAX_DISCUSSION_ROUNDS = 9999;

   /** 读房间配置、算断点起点，续跑时插一条系统消息。 */
   private DiscussionStart prepareDiscussion(final long roomId, final RoomRun run) {
      AppDatabase.GmRoom roomCfg = this.db.getGmRoom(roomId);

      final int ctxBudget = roomCfg == null || roomCfg.contextLimit <= 0 ? 1000000 : roomCfg.contextLimit;
      final int ctxHardStop = (int) (ctxBudget * 0.95);

      final int lastRound = roomCfg != null ? roomCfg.lastRound : 0;
      final long lastMemberId = roomCfg != null ? roomCfg.lastMemberId : 0L;
      final long inferredAnchor = lastRound <= 0 ? this.inferResumeAnchor(roomId) : -1L;
      final GmResumeAnchor.Resume resume =
              GmResumeAnchor.resolve(lastRound, lastMemberId, inferredAnchor, MAX_DISCUSSION_ROUNDS);
      if (lastRound <= 0 && inferredAnchor >= 0L) {
         android.util.Log.i("VC_GM", "断点由消息历史推断 room=" + roomId
                 + " anchor=" + inferredAnchor + "（本次之前跑的讨论没有断点字段）");
      }

      final int resumeRound = resume.round;
      final long resumeAfterMemberId = resume.afterMemberId;
      final int startRound = resume.startRound;
      if (resume.resumed) {
         final int rr0 = resumeRound;
         this.db.insertGmMessage(roomId, 0L, "系统", "\u23e9",
                 "从上次中断处继续：第 " + rr0 + " 轮（本轮已发言的角色不重复）。", false, "system", 0);
         this.ui.post(this::renderChat);
         android.util.Log.i("VC_GM", "断点续跑 room=" + roomId + " round=" + rr0
                 + " afterMember=" + resumeAfterMemberId);
      }

      this.restoreMinorityIfNeeded(roomId, run, startRound);
      return new DiscussionStart(ctxBudget, ctxHardStop, startRound, resumeAfterMemberId);
   }

   /** 上一轮提问还没答完：展开问句草稿并挂起本轮，返回 true。 */
   private boolean pauseForPendingInquiry(final long roomId, final RoomRun run) {
      AppDatabase.GmInquiry openInq0 = this.db.latestGmInquiry(roomId);
      if (openInq0 == null || !"pending".equals(openInq0.status)) return false;
      final long iq0 = openInq0.id;
      this.ui.post(() -> {
         this.renderChat();
         if (this.isVisible() && this.viewRoomId == roomId
                 && !this.activity.isFinishing() && !this.activity.isDestroyed()) {
            this.showInquiryDraft(iq0);
         }
      });
      run.awaitingInquiry = true;
      return true;
   }

   /** 上下文接近上限：插一条系统提示并返回 true（调用方结束讨论）。 */
   private boolean stopForContextLimit(final long roomId, final int ctxBudget, final int ctxHardStop) {
      if (this.estimateRoomTokens(roomId) < ctxHardStop) return false;
      this.db.insertGmMessage(roomId, 0L, "系统", "\ud83d\udccc",
              "上下文已接近上限（约 " + (ctxBudget / 10000) + " 万 token 预算），为安全起见结束讨论。"
                      + "若还需继续，请导出方案后另开新群继续。",
              false, "system", 0);
      return true;
   }

   private void runDiscussionLoop(final long roomId, final RoomRun run) {
      final DiscussionStart start = prepareDiscussion(roomId, run);
      boolean naturalEnd = false;

      try {

         if (pauseForPendingInquiry(roomId, run)) return;
         for (int round = start.startRound; round <= MAX_DISCUSSION_ROUNDS && !run.stop.get(); ++round) {

            if (stopForContextLimit(roomId, start.ctxBudget, start.ctxHardStop)) {
               naturalEnd = true;
               break;
            }

            this.announcePhaseIfNeeded(roomId, round);

            List<AppDatabase.GmMember> members = this.orderMembersForRound(this.db.listGmMembers(roomId));

            if (run.minorityPhase) {
               Convergence leaveConv = this.computeConvergence(roomId, run);
               members = GmRoundPlan.narrowToMinority(
                       members, leaveConv.notConfirmed, run.pulledMemberIds);
            }
            final String pullableNamesThisRound = run.minorityPhase ? this.buildPullableNames(roomId, run) : null;

            RoundTally tally = this.runRoundMembers(roomId, round, start.startRound, start.resumeAfterMemberId,
                    members, run, start.ctxBudget, pullableNamesThisRound);
            if (tally.endLimit) naturalEnd = true;

            RoundOutcome roundOutcome = this.finishRound(roomId, round, tally.anySpoke,
                    tally.resumeSkipped, tally.brokeForQuestion, tally.urgent, run);
            if (roundOutcome == RoundOutcome.SKIPPED_TO_NEXT) {
               continue;
            }
            if (roundOutcome == RoundOutcome.AWAITING_INQUIRY) {
               return;
            }
            if (roundOutcome == RoundOutcome.END) {
               naturalEnd = true;
               break;
            }
            if (roundOutcome == RoundOutcome.STOP) {
               break;
            }
         }

         if (!run.stop.get()) {
            naturalEnd = true;
         }
      } catch (Throwable t) {
         String msg = String.valueOf(t.getMessage());
         try {
            this.db.insertGmMessage(roomId, 0L, "系统", "⚠️", "讨论异常结束：" + msg, false, "system", 0);
         } catch (Throwable ignored) {

         }
      } finally {
         this.teardownDiscussion(roomId, run, naturalEnd);
      }
   }

   /** 讨论收尾：清理断点/运行态、收前台服务、重置缓冲、必要时发结束通知并刷新界面。 */
   private void teardownDiscussion(final long roomId, final RoomRun run, boolean naturalEnd) {
      if (naturalEnd) {
         try { this.db.clearGmRoomProgress(roomId); } catch (Throwable ignored) { }
      }

      this.roomRuns.remove(roomId);

      if (this.roomRuns.isEmpty()) {
         this.endBgWork("discuss");
      }

      this.ui.post(() -> this.resetRoomBuf(roomId));
      if (this.runningRoomId == roomId) {
         this.running = false;
         this.runningRoomId = 0L;
      }
      try { this.db.setGmRoomBlockedUntil(roomId, 0L); } catch (Throwable ignored) { }

      final boolean wasWatching = this.isVisible() && this.viewRoomId == roomId;
      if (!wasWatching && !run.awaitingInquiry) {
         try {
            AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
            if (room != null) {
               String t = room.title == null ? "群聊" : room.title;

               try { WorkSound.play(this.activity, WorkSound.EV_DONE, true); } catch (Exception ignored) {}

               com.linyuan.app.groupchat.ChatNotifier.playAlertInApp(
                       this.activity.getApplicationContext(), true);
               com.linyuan.app.groupchat.ChatNotifier.notifyGroupDone(
                       this.activity.getApplicationContext(), roomId, t, "讨论已结束，回来看结论");
            }
         } catch (Exception e) {
            android.util.Log.w("VC_GM", "讨论结束通知失败: " + e.getMessage());
         }
      }
      this.ui.post(() -> {
         try {
            if (this.activity.isFinishing() || this.activity.isDestroyed()) return;
            this.renderChat();
            this.refreshStartButton();
            AppDatabase.GmRoom r = this.db.getGmRoom(roomId);
            if (this.titleText != null && r != null && this.currentRoomId == roomId) {
               this.titleText.setText(r.title == null ? "群聊" : r.title);
            }
         } catch (Throwable ignored) {

         }
      });
   }

   private boolean waitWhilePaused(long roomId) {
      while (true) {
         if (this.isRoomStopped(roomId)) return false;

         AppDatabase.GmRoom r = this.db.getGmRoom(roomId);
         if (r == null) return false;

         long now = System.currentTimeMillis();
         if (r.blockedUntil <= now) return true;

         try {
            Thread.sleep(400L);
         } catch (InterruptedException e) {
            return false;
         }
      }
   }

   private String buildRoomContext(long roomId, int contextLimit, long forMemberId) {
      return this.buildRoomContext(roomId, contextLimit, forMemberId, 0);
   }

   private String buildRoomContext(long roomId, int contextLimit, long forMemberId, int round) {
      return this.contextBuilder().buildRoomContext(roomId, contextLimit, forMemberId, round);
   }

   private GmQuestionBoard questionBoard;

   private GmQuestionBoard questionBoard() {
      if (this.questionBoard == null) this.questionBoard = new GmQuestionBoard(this.db);
      return this.questionBoard;
   }

   private String buildQuestionBoard(long roomId, boolean forTool) {
      return questionBoard().buildQuestionBoard(roomId, forTool);
   }

   private String selfToolsOnly(long roomId, String name, long stashMemberId) {
      return this.selfToolsOnly(roomId, name, stashMemberId, false);
   }

   private String selfToolsOnly(long roomId, String name, long stashMemberId, boolean onlyCalls) {
      return this.selfToolsOnly(roomId, name, stashMemberId, onlyCalls, 0L);
   }

   private String selfToolsOnly(long roomId, String name, long stashMemberId, boolean onlyCalls,
                                long digestTok) {
      if (name == null) return "";
      List<AppDatabase.GmMessage> own = null;
      try { own = this.db.listGmMessagesBySpeaker(roomId, name); } catch (Exception ignored) { }
      GmToolLog.Result r = GmToolLog.build(own, onlyCalls, digestTok);
      for (String ln : r.dropped) {
         try {
            this.db.insertGmPoolItem(roomId, name, "预算超限移出", ln);
         } catch (Exception ignored) { }
      }
      if (stashMemberId > 0L) this.toolDetailTokOf.put(stashMemberId, r.retainedTok);
      return r.text;
   }

   private final java.util.concurrent.ConcurrentHashMap<Long, Long> toolDetailTokOf =
           new java.util.concurrent.ConcurrentHashMap<>();

   private final java.util.concurrent.ConcurrentHashMap<Long, Long> memStoreTokOf =
           new java.util.concurrent.ConcurrentHashMap<>();

   private String firstUserAsk(List<AppDatabase.GmMessage> msgs) {
      return GmQuestionBoard.firstUserAsk(msgs);
   }

   private String firstUserAskFull(long roomId, List<AppDatabase.GmMessage> msgs) {
      try {
         AppDatabase.GmMessage first = this.db.getFirstGmUserMessage(roomId);
         if (first != null) {
            String s = AiClient.stripMarkersPublic(first.content).trim();
            if (!s.isEmpty()) return s;
         }
      } catch (Exception ignored) { }
      return this.firstUserAsk(msgs);
   }

   private AppDatabase.GmMessage findPendingVisionMessage(long roomId) {
      return questionBoard().findPendingVisionMessage(roomId);
   }

   private void retryVisionForMessage(long roomId, long msgId) {
      this.showToast("正在重新识别图片…");
      this.bgExecute(this.executor, () -> {

         this.beginBgWork("vision");
         try {
            AppDatabase.GmMessage m = null;
            for (AppDatabase.GmMessage x : this.db.listGmMessages(roomId, 200)) {
               if (x.id == msgId) { m = x; break; }
            }
            if (m == null) return;

            String updated = this.describeGroupImages(m.content == null ? "" : m.content);
            final int stillFailed = this.lastImageVisionFailed;
            if (stillFailed == 0) {
               this.db.updateGmMessageContent(msgId, updated);
            }
            this.ui.post(() -> {
               this.renderChat();
               this.showToast(stillFailed == 0 ? "图片识别完成，内容已交给群里讨论" : "识别还是失败，可以过会儿再试");
            });
         } catch (Exception e) {
            this.ui.post(() -> this.showToast("重新识别失败：" + e.getMessage()));
         } finally {
            this.endBgWork("discuss");
         }
      });
   }

   private void stopDiscussion(long roomId) {
      RoomRun r = this.roomRuns.get(roomId);
      if (r != null) r.stop.set(true);
      if (this.runningRoomId == roomId) this.running = false;
   }

   public void shutdown() {
      this.shutDown = true;
      try {
         for (Long roomId : this.roomRuns.keySet()) {
            RoomRun r = this.roomRuns.get(roomId);
            if (r != null) r.stop.set(true);
         }
         this.roomRuns.clear();
      } catch (Exception ignored) { }
      this.pendingStartTries.clear();
      this.running = false;
      this.runningRoomId = 0L;
      try { this.releaseDiscussWakeLock(); } catch (Exception ignored) { }

      try { this.ui.removeCallbacksAndMessages(null); } catch (Exception ignored) { }
      try { this.executor.shutdownNow(); } catch (Exception ignored) { }
      try { this.discussExecutor.shutdownNow(); } catch (Exception ignored) { }
   }

   private String discussPoolStat() {
      try {
         if (this.discussExecutor instanceof java.util.concurrent.ThreadPoolExecutor) {
            java.util.concurrent.ThreadPoolExecutor t = (java.util.concurrent.ThreadPoolExecutor) this.discussExecutor;
            return "讨论池 active=" + t.getActiveCount() + "/" + t.getMaximumPoolSize()
                    + " queued=" + t.getQueue().size()
                    + " | 后台池 active=" + ((java.util.concurrent.ThreadPoolExecutor) this.executor).getActiveCount()
                    + "/" + ((java.util.concurrent.ThreadPoolExecutor) this.executor).getMaximumPoolSize()
                    + " | 在跑房间=" + this.roomRuns.size();
         }
      } catch (Exception ignored) { }
      return "讨论池状态不可用";
   }

   private void showRoleLibraryPicker() { roles().showRoleLibraryPicker(); }

   private void showBatchPanel() { batch().showBatchPanel(); }

   private void pickProviderThenModelForChecked(Set<Long> checked, List<AppDatabase.GmMember> members,
                                                Map<Long, String[]> modelChanges, Runnable[] render, TextView status) {
      batch().pickProviderThenModelForChecked(checked, members, modelChanges, render, status);
   }

   private void addWithMargin(LinearLayout parent, View child, int marginDp) {
      uiKit().addWithMargin(parent, child, marginDp);
   }

   private void addWithMarginWeight(LinearLayout parent, View child, int marginDp) {
      uiKit().addWithMarginWeight(parent, child, marginDp);
   }


   private void showMemberManager() { members().showMemberManager(); }

   private void showMemberEditor(AppDatabase.GmMember m) { members().showMemberEditor(m); }

   private int estimateRoomTokens(long roomId) {
      long tok = this.db.sumGmPublicTokens(roomId);
      return (int) Math.min((long) Integer.MAX_VALUE, tok);
   }


   private void startExportFlow(Long reExportOf) { exportFlow().startExportFlow(reExportOf); }

   private void pickModelThenExport(Long reExportOf) { exportFlow().pickModelThenExport(reExportOf); }

   private String apiKeyFallbackFor(String baseUrl) { return exportFlow().apiKeyFallbackFor(baseUrl); }

   private boolean isBlankSafe(String s) { return exportFlow().isBlankSafe(s); }

   private void exportFullTranscript() { exportFlow().exportFullTranscript(); }

   private void showRefineLiveView(long roomId) { refineLive().show(roomId); }


   private void refineLiveReset() { refineLive().reset(); }

   private void refineLiveAppend(String s) { refineLive().append(s); }

   private void promptNewRoom() { roomCreate().promptNewRoom(); }

   private void saveRoomAsTemplate() { roomCreate().saveRoomAsTemplate(); }

   private void promptDuplicateRoom(AppDatabase.GmRoom src) { roomCreate().promptDuplicateRoom(src); }

   private File saveTextToDownloads(String fileName, String content) {
      return files().saveTextToDownloads(fileName, content);
   }

   private void runClarification(final long roomId, final String asker, final String question,
                                 final String priorLog, final String ask,
                                 final java.util.function.BiConsumer<String, String> onDone) {
      this.bgExecute(this.executor, () -> {

         this.beginBgWork("clarify");
         try {
            AppDatabase.GmMember gm = null;
            for (AppDatabase.GmMember mm : this.db.listGmMembers(roomId)) {
               if (mm.name != null && mm.name.equals(asker)) { gm = mm; break; }
            }
            String base = gm != null && gm.baseUrl != null && !gm.baseUrl.trim().isEmpty() ? gm.baseUrl.trim() : this.settings.chatBaseUrl;
            String key = gm != null && gm.apiKey != null && !gm.apiKey.trim().isEmpty() ? gm.apiKey : this.settings.chatApiKey;
            String mdl = gm != null && gm.model != null && !gm.model.trim().isEmpty() ? gm.model : this.settings.chatModel;
            if (base == null || base.trim().isEmpty()) base = "https://dashscope.aliyuncs.com/compatible-mode/v1";

            String goalLine = "";
            try {
               AppDatabase.GmRoom rr = this.db.getGmRoom(roomId);
               List<AppDatabase.GmMessage> all = this.db.listGmMessages(roomId, 500);
               String anchor = rr != null && rr.goalText != null && !rr.goalText.trim().isEmpty()
                       ? rr.goalText.trim() : this.firstUserAsk(all);
               if (anchor != null && !anchor.isEmpty()) {

                  goalLine = anchor;
               }
            } catch (Exception ignored) { }
            String ctx = null;
            try {
               ctx = this.buildRoomContext(roomId, 1000000, gm != null ? gm.id : 0L, 0);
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
            if (reply == null || reply.trim().isEmpty()) reply = "（没返回内容）";

            this.db.insertGmMessage(roomId, 0L, "我", "\ud83d\ude4b", "【我的反问】" + ask, false, "chat", 0);
            long gmId = gm != null ? gm.id : 0L;
            String av = gm != null && gm.avatar != null ? gm.avatar : "\ud83e\udd16";
            this.db.insertGmMessage(roomId, gmId, asker == null ? "成员" : asker, av,
                    "【回应反问】" + reply.trim(), false, "chat", 0);
            final String rp = reply.trim();
            this.ui.post(() -> {
               this.renderChat();
               if (onDone != null) onDone.accept(rp, null);
            });
         } catch (Exception e) {
            final String em = e.getMessage();
            this.ui.post(() -> { if (onDone != null) onDone.accept(null, em); });
         } finally {
            this.endBgWork("discuss");
         }
      });
   }

   private void showPlanReadyDialog(long docId) {

      AppDatabase.GmDoc doc = this.db.getGmDoc(docId);
      android.util.Log.i("VC_EXPORT", "文档已生成 id=" + docId
              + " title=" + (doc == null ? "?" : doc.title));
   }

   private void showUsagePanel() { usage().showUsagePanel(); }

   private Runnable usageStopTicker;

   private void stopUsageTicker() {
      Runnable r = this.usageStopTicker;
      if (r != null) {
         try { r.run(); } catch (Exception ignored) { }
         this.usageStopTicker = null;
      }
   }

   private String fmtTokens(long n) { return GmText.fmtTokens(n); }


   private void showPlanList() { plans().showPlanList(); }

   private void showPlanDetail(AppDatabase.GmDoc d) { plans().showPlanDetail(d); }

   private void showSettingsHub(int tab) {
      if (this.currentRoomId <= 0L) return;
      this.stopUsageTicker();
      this.inHub = true;
      this.currentPage = 3;
      this.pageBeforeSub = 1;
      this.setHeaderButtons(false);
      AppDatabase.GmRoom hr = this.db.getGmRoom(this.currentRoomId);
      String ht = hr != null && hr.title != null ? hr.title : "群聊设置";
      if (this.titleText != null) this.titleText.setText(ht);
      this.syncTopBarTitle(ht);

      this.renderTarget = this.content;
      this.content.removeAllViews();
      LinearLayout shell = new LinearLayout(this.activity);
      shell.setOrientation(1);
      this.content.addView(shell, new FrameLayout.LayoutParams(-1, -1));

      LinearLayout tabBar = new LinearLayout(this.activity);
      tabBar.setOrientation(0);
      tabBar.setGravity(16);
      tabBar.setPadding(this.dp(10), this.dp(8), this.dp(10), this.dp(2));
      String[] labels = {"\ud83d\udc65 成员", "\ud83d\udcc4 方案", "\ud83d\udcca 用量", "\u2699 参数"};
      this.hubTabButtons = new Button[labels.length];
      for (int i = 0; i < labels.length; i++) {
         final int idx = i;
         Button b = new Button(this.activity);
         b.setText(labels[i]);
         b.setAllCaps(false);
         b.setTextSize(11.5F);
         b.setMinHeight(0);
         b.setMinimumHeight(0);
         b.setPadding(this.dp(2), this.dp(9), this.dp(2), this.dp(9));
         b.setOnClickListener((v) -> this.switchHubTab(idx, true));
         this.hubTabButtons[i] = b;
         LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1.0F);
         if (i > 0) lp.setMarginStart(this.dp(6));
         tabBar.addView(b, lp);
      }
      shell.addView(tabBar);

      FrameLayout body = new FrameLayout(this.activity);
      this.hubBody = body;
      shell.addView(body, new LinearLayout.LayoutParams(-1, 0, 1.0F));

      this.switchHubTab(tab, false);
   }

   private void switchHubTab(int tab, boolean animate) {
      if (this.hubBody == null) return;
      this.hubTab = tab;
      this.inHub = true;
      this.updateHubTabStyles();
      this.stopUsageTicker();
      this.renderTarget = this.hubBody;
      switch (tab) {
         case 0: this.showMemberManager(); break;
         case 1: this.showPlanList(); break;
         case 2: this.showUsagePanel(); break;
         default: this.showRoomSettings(); break;
      }
      if (animate) {
         View child = this.hubBody.getChildAt(0);
         if (child != null) {
            float dx = this.hubBody.getWidth() > 0 ? this.hubBody.getWidth() * 0.12F : (float) this.dp(40);
            child.setAlpha(0.0F);
            child.setTranslationX(dx);
            child.animate().alpha(1.0F).translationX(0.0F).setDuration(200L).start();
         }
      }
   }

   private void updateHubTabStyles() {
      if (this.hubTabButtons == null) return;
      for (int i = 0; i < this.hubTabButtons.length; i++) {
         Button b = this.hubTabButtons[i];
         if (b == null) continue;
         if (i == this.hubTab) {
            b.setBackgroundResource(drawable.btn_primary);
            b.setTextColor(this.col(color.onAccent));
         } else {
            b.setBackgroundResource(drawable.btn_ghost);
            b.setTextColor(this.col(color.muted));
         }
      }
   }

   private void showRoomSettings() { roomSettings().showRoomSettings(); }

   private GmProviderPanel providerPanel() {
      if (this.providerPanel == null) {
         this.providerPanel = new GmProviderPanel(new GmProviderPanel.Host() {
            public void setCurrentPage(int page) { GroupChatManager.this.currentPage = page; }
            public void setHeaderButtons(boolean show) { GroupChatManager.this.setHeaderButtons(show); }
            public void showProviderManager() { GroupChatManager.this.showProviderManager(); }
            public void showProviderManagerDialog() { GroupChatManager.this.showProviderManagerDialog(); }
         }, this.activity, this.db, this.uiKit(), this.ui, this.content);
      }
      return this.providerPanel;
   }

   private void showProviderManager() { providerPanel().showProviderManager(); }

   public void showProviderManagerDialog() { providerPanel().showProviderManagerDialog(); }

   private void showProviderEditor(AppDatabase.GmProvider existing) { providerPanel().showProviderEditor(existing); }

   private void showProviderEditorFromSettings(Runnable onDone) { providerPanel().showProviderEditorFromSettings(onDone); }

   private void showProviderEditorFromSettings(AppDatabase.GmProvider existing, Runnable onDone) {
      providerPanel().showProviderEditorFromSettings(existing, onDone);
   }


   private void pickProviderForRole(EditText baseEt, EditText keyEt, EditText modelEt) {
      List<AppDatabase.GmProvider> providers = this.db.listGmProviders();
      if (providers.isEmpty()) {
         this.showToast("还没有服务商，先去「\ud83c\udfe2 服务商」添加");
      } else {
         String[] names = new String[providers.size()];
         String[] subs = new String[providers.size()];

         for(int i = 0; i < providers.size(); ++i) {
            AppDatabase.GmProvider p = (AppDatabase.GmProvider)providers.get(i);
            names[i] = p.name;
            subs[i] = p.baseUrl + " · " + p.modelList().size() + " 个模型";
         }

         this.showStyledListPicker((View)null, "切换服务商", names, subs, -1, (which) -> {
            AppDatabase.GmProvider p = (AppDatabase.GmProvider)providers.get(which);
            baseEt.setText(p.baseUrl);
            keyEt.setText(p.apiKey == null ? "" : p.apiKey);
            keyEt.setTag("reveal?false");

            keyEt.setInputType(129);

            MaskedFieldMenu.attach(keyEt);
            this.pickModelForRole(p, modelEt);
         });
      }
   }

   private void pickModelForRole(AppDatabase.GmProvider p, EditText modelEt) {
      List<String> models = p.modelList();
      if (models.isEmpty()) {
         this.showToast("该服务商还没保存模型，可手动填写");
      } else {
         String[] arr = (String[])models.toArray(new String[0]);
         String[] subs = new String[arr.length];

         for(int i = 0; i < arr.length; ++i) {
            subs[i] = "";
         }

         this.showStyledListPicker((View)null, "选择模型（" + p.name + "）", arr, subs, -1, (which) -> modelEt.setText(arr[which]));
      }
   }

   private void showStyledListPicker(View anchor, String title, String[] items, String[] subs, int currentIndex, IntConsumer onPick) {
      uiKit().showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
   }


   private void showStyledThinkPicker(View anchor, int current, IntConsumer onPick) {
      uiKit().showStyledThinkPicker(anchor, current, onPick);
   }


   private GmUiKit uiKit() {
      if (this.uiKit == null) this.uiKit = new GmUiKit(this.activity);
      return this.uiKit;
   }

   private int dp(int v) { return uiKit().dp(v); }

   private int col(int res) { return uiKit().col(res); }

   private String hhmm(long ts) { return uiKit().hhmm(ts); }

   private Button smallCardButton(String text, int bgRes, int textColorRes) {
      return uiKit().smallCardButton(text, bgRes, textColorRes);
   }

   private Button smallCardButton(String text, int bgRes, int textColorRes, float textSizeSp) {
      return uiKit().smallCardButton(text, bgRes, textColorRes, textSizeSp);
   }

   private Button ghostButton(String text) { return uiKit().ghostButton(text); }

   private Button primaryButton(String text, int color) { return uiKit().primaryButton(text, color); }

   private EditText field(LinearLayout parent, String label, String value, String hint) {
      return uiKit().field(parent, label, value, hint);
   }

   private void fieldNote(LinearLayout parent, String note) { uiKit().fieldNote(parent, note); }

   private void attachPasswordToggleGM(EditText et) { uiKit().attachPasswordToggleGM(et); }

   private LinearLayout dialogBox(String title, String message) { return uiKit().dialogBox(title, message); }

   private Dialog showDialog(View box) { return uiKit().showDialog(box); }

   private Dialog showDialogWide(View box) { return uiKit().showDialogWide(box); }

   private void confirmDanger(String title, String message, Runnable onConfirm) {
      uiKit().confirmDanger(title, message, onConfirm);
   }

   private void confirmDanger(String title, String message, String okLabel, Runnable onConfirm) {
      uiKit().confirmDanger(title, message, okLabel, onConfirm);
   }



   public interface AttachListener {
      void onPickDoc(View var1, EditText var2);

      void onPickImage(View var1, EditText var2);
   }

   private GmQaPanel qaPanel() {
      if (this.qaPanel == null) {
         this.qaPanel = new GmQaPanel(new GmQaPanel.Host() {
            public void setCurrentPage(int page) { GroupChatManager.this.currentPage = page; }
            public int currentPage() { return GroupChatManager.this.currentPage; }
            public void showRoomList() { GroupChatManager.this.showRoomList(); }
         }, this.activity, this.db, this.uiKit());
      }
      return this.qaPanel;
   }

   private void showBasicInfoManager() { qaPanel().showBasicInfoManager(); }

   private void showQaArchiveDialog() { qaPanel().showQaArchiveDialog(); }

   private void showCitationsDialog(long roomId) { qaPanel().showCitationsDialog(roomId); }

   private GmUsagePanel usage() {
      if (this.usagePanel == null) {
         this.usagePanel = new GmUsagePanel(new GmUsagePanel.Host() {
            public boolean inHub() { return GroupChatManager.this.inHub; }
            public void setPage(int page) { GroupChatManager.this.currentPage = page; }
            public int page() { return GroupChatManager.this.currentPage; }
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public long viewRoomId() { return GroupChatManager.this.viewRoomId; }
            public FrameLayout renderTarget() { return GroupChatManager.this.renderTarget; }
            public void setHeaderButtons(boolean show) { GroupChatManager.this.setHeaderButtons(show); }
            public void setStopTicker(Runnable r) { GroupChatManager.this.usageStopTicker = r; }
         }, this.activity, this.db, this.uiKit());
      }
      return this.usagePanel;
   }


   private GmRolePickerPanel roles() {
      if (this.rolePickerPanel == null) {
         this.rolePickerPanel = new GmRolePickerPanel(new GmRolePickerPanel.Host() {
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public AppSettings settings() { return GroupChatManager.this.settings; }
            public String celebrityPrompt(String[] p) { return GroupChatManager.this.buildCelebrityPrompt(p); }
            public String assetPrompt(String f, String d) { return GroupChatManager.this.readAssetPrompt(f, d); }
            public void showMemberManager() { GroupChatManager.this.showMemberManager(); }
         }, this.activity, this.db, this.uiKit());
      }
      return this.rolePickerPanel;
   }

   private GmMemberPanel members() {
      if (this.memberPanel == null) {
         this.memberPanel = new GmMemberPanel(new GmMemberPanel.Host() {
            public boolean inHub() { return GroupChatManager.this.inHub; }
            public void setPage(int page) { GroupChatManager.this.currentPage = page; }
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public FrameLayout renderTarget() { return GroupChatManager.this.renderTarget; }
            public void setHeaderButtons(boolean show) { GroupChatManager.this.setHeaderButtons(show); }
            public void stopUsageTicker() { GroupChatManager.this.stopUsageTicker(); }
            public void saveRoomAsTemplate() { GroupChatManager.this.saveRoomAsTemplate(); }
            public void showRoleLibraryPicker() { GroupChatManager.this.showRoleLibraryPicker(); }
            public void showBatchPanel() { GroupChatManager.this.showBatchPanel(); }
            public List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> m) {
               return GroupChatManager.this.orderMembersForRound(m);
            }
            public AppSettings settings() { return GroupChatManager.this.settings; }
            public void pickProviderForRole(EditText b, EditText k, EditText m) {
               GroupChatManager.this.pickProviderForRole(b, k, m);
            }
            public void pickModelForRole(AppDatabase.GmProvider p, EditText m) {
               GroupChatManager.this.pickModelForRole(p, m);
            }
         }, this.activity, this.db, this.uiKit());
      }
      return this.memberPanel;
   }

   private GmBatchPanel batch() {
      if (this.batchPanel == null) {
         this.batchPanel = new GmBatchPanel(new GmBatchPanel.Host() {
            public boolean inHub() { return GroupChatManager.this.inHub; }
            public int page() { return GroupChatManager.this.currentPage; }
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> m) {
               return GroupChatManager.this.orderMembersForRound(m);
            }
            public void showMemberManager() { GroupChatManager.this.showMemberManager(); }
         }, this.activity, this.db, this.uiKit());
      }
      return this.batchPanel;
   }

   private GmPlanPanel plans() {
      if (this.planPanel == null) {
         this.planPanel = new GmPlanPanel(new GmPlanPanel.Host() {
            public boolean inHub() { return GroupChatManager.this.inHub; }
            public void setPage(int page) { GroupChatManager.this.currentPage = page; }
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public FrameLayout renderTarget() { return GroupChatManager.this.renderTarget; }
            public void setHeaderButtons(boolean show) { GroupChatManager.this.setHeaderButtons(show); }
            public void stopUsageTicker() { GroupChatManager.this.stopUsageTicker(); }
            public void startExportFlow(Long reExportOf) { GroupChatManager.this.startExportFlow(reExportOf); }
            public void pickModelThenExport(Long reExportOf) { GroupChatManager.this.pickModelThenExport(reExportOf); }
            public android.os.Handler ui() { return GroupChatManager.this.ui; }
            public java.util.concurrent.ExecutorService executor() { return GroupChatManager.this.executor; }
            public void bgExecute(java.util.concurrent.ExecutorService pool, Runnable task) {
               GroupChatManager.this.bgExecute(pool, task);
            }
            public File saveTextToDownloads(String name, String content) {
               return GroupChatManager.this.saveTextToDownloads(name, content);
            }
         }, this.activity, this.db, this.uiKit());
      }
      return this.planPanel;
   }

   private GmAdminModelPanel admin() {
      if (this.adminModelPanel == null) {
         this.adminModelPanel = new GmAdminModelPanel(new GmAdminModelPanel.Host() {
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public AppSettings settings() { return GroupChatManager.this.settings; }
         }, this.activity, this.db, this.uiKit());
      }
      return this.adminModelPanel;
   }

   private GmFeedbackPanel feedback() {
      if (this.feedbackPanel == null) {
         this.feedbackPanel = new GmFeedbackPanel(new GmFeedbackPanel.Host() {
            public void setPage(int page) { GroupChatManager.this.currentPage = page; }
            public FrameLayout renderTarget() { return GroupChatManager.this.renderTarget; }
            public void setHeaderButtons(boolean show) { GroupChatManager.this.setHeaderButtons(show); }
         }, this.activity, this.db, this.uiKit());
      }
      return this.feedbackPanel;
   }

   private GmRoomSettingsPanel roomSettings() {
      if (this.roomSettingsPanel == null) {
         this.roomSettingsPanel = new GmRoomSettingsPanel(new GmRoomSettingsPanel.Host() {
            public boolean inHub() { return GroupChatManager.this.inHub; }
            public void setPage(int page) { GroupChatManager.this.currentPage = page; }
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public FrameLayout renderTarget() { return GroupChatManager.this.renderTarget; }
            public void setHeaderButtons(boolean show) { GroupChatManager.this.setHeaderButtons(show); }
            public void stopUsageTicker() { GroupChatManager.this.stopUsageTicker(); }
            public void openRoom(long roomId) { GroupChatManager.this.openRoom(roomId); }
         }, this.activity, this.db, this.uiKit());
      }
      return this.roomSettingsPanel;
   }

   private GmRefineLivePanel refineLive() {
      if (this.refineLivePanel == null) {
         this.refineLivePanel = new GmRefineLivePanel(new GmRefineLivePanel.Host() {
            public android.os.Handler ui() { return GroupChatManager.this.ui; }
         }, this.activity, this.uiKit());
      }
      return this.refineLivePanel;
   }

   private GmInquiryPanel inquiry() {
      if (this.inquiryPanel == null) {
         this.inquiryPanel = new GmInquiryPanel(new GmInquiryPanel.Host() {
            public void runClarification(long roomId, String asker, String question, String priorLog,
                                         String ask, java.util.function.BiConsumer<String, String> onDone) {
               GroupChatManager.this.runClarification(roomId, asker, question, priorLog, ask, onDone);
            }
            public void resumeAfterInquiry(long roomId) {
               GroupChatManager.this.resumeAfterInquiry(roomId);
            }
         }, this.activity, this.db, this.uiKit());
      }
      return this.inquiryPanel;
   }

   private GmContextBuilder contextBuilder() {
      if (this.contextBuilder == null) {
         this.contextBuilder = new GmContextBuilder(new GmContextBuilder.Host() {
            public GmContextBuilder.Source source() { return GmContextBuilder.of(GroupChatManager.this.db); }
            public String firstUserAskFull(long roomId, java.util.List<AppDatabase.GmMessage> msgs) {
               return GroupChatManager.this.firstUserAskFull(roomId, msgs);
            }
            public String buildQuestionBoard(long roomId, boolean forTool) {
               return GroupChatManager.this.buildQuestionBoard(roomId, forTool);
            }
            public java.util.List<AppDatabase.GmMember> orderMembersForRound(
                    java.util.List<AppDatabase.GmMember> members) {
               return GroupChatManager.this.orderMembersForRound(members);
            }
            public java.util.Map<Long, RoomRun> roomRuns() { return GroupChatManager.this.roomRuns; }
            public Convergence computeConvergence(long roomId, RoomRun run) {
               return GroupChatManager.this.computeConvergence(roomId, run);
            }
            public long estimateRoomTokens(long roomId) { return GroupChatManager.this.estimateRoomTokens(roomId); }
            public java.util.Map<Long, Long> memStoreTokOf() { return GroupChatManager.this.memStoreTokOf; }
            public String selfToolsOnly(long roomId, String name, long stashMemberId,
                                        boolean onlyCalls, long memStoreTok) {
               return GroupChatManager.this.selfToolsOnly(roomId, name, stashMemberId, onlyCalls, memStoreTok);
            }
         });
      }
      return this.contextBuilder;
   }

   private GmAdminDb adminDb() {
      if (this.adminDb == null) {
         this.adminDb = new GmAdminDb(this.db);
      }
      return this.adminDb;
   }

   private GmAdminToolHandler adminTools() {
      if (this.adminToolHandler == null) {
         this.adminToolHandler = new GmAdminToolHandler(new GmAdminToolHandler.Host() {
            public GmAdminToolHandler.Db db() { return GroupChatManager.this.adminDb(); }
            public String adminReadBasicInfo(long roomId) { return GroupChatManager.this.adminReadBasicInfo(roomId); }
            public String adminApplyBasicInfo(long roomId, org.json.JSONObject args) {
               return GroupChatManager.this.adminApplyBasicInfo(roomId, args);
            }
            public java.util.Set<Long> adminApprovedRetry() { return GroupChatManager.this.adminApprovedRetry; }
            public Convergence computeConvergence(long roomId, RoomRun run) {
               return GroupChatManager.this.computeConvergence(roomId, run);
            }
            public long estimateRoomTokens(long roomId) { return GroupChatManager.this.estimateRoomTokens(roomId); }
            public String handleGroupTool(long roomId, String name, org.json.JSONObject args, String asker)
                    throws Exception {
               return GroupChatManager.this.handleGroupTool(roomId, name, args, asker);
            }
            public boolean isRoomRunning(long roomId) { return GroupChatManager.this.isRoomRunning(roomId); }
            public String pendingFailureRoleName(long roomId) {
               return GroupChatManager.this.pendingFailureRoleName(roomId);
            }
            public void refreshStartButton() { GroupChatManager.this.refreshStartButton(); }
            public java.util.Map<Long, RoomRun> roomRuns() { return GroupChatManager.this.roomRuns; }
            public AiClient.ToolHandler webToolHandler() { return GroupChatManager.this.webToolHandler; }
            public org.json.JSONObject buildAddMemberPayloadJson(org.json.JSONObject src) {
               return GroupChatManager.this.buildAddMemberPayload(src);
            }
            public String[] lookupRoleInLibraries(String name) {
               return GroupChatManager.this.lookupRoleInLibraries(name);
            }
            public String resolveLibraryPrompt(String nm, String promptOrAsset, String desc) {
               return GroupChatManager.this.resolveLibraryPrompt(nm, promptOrAsset, desc);
            }
            public void postRenderChat() { GroupChatManager.this.ui.post(GroupChatManager.this::renderChat); }
            public void startDiscussion() { GroupChatManager.this.startDiscussion(); }
            public void postToUi(Runnable r) { GroupChatManager.this.ui.post(r); }
            public void logInfo(String tag, String msg) { android.util.Log.i(tag, msg); }
         });
      }
      return this.adminToolHandler;
   }

   private GmRoomCreatePanel roomCreate() {
      if (this.roomCreate == null) {
         this.roomCreate = new GmRoomCreatePanel(new GmRoomCreatePanel.Host() {
            public android.app.Activity activity() { return GroupChatManager.this.activity; }
            public AppDatabase db() { return GroupChatManager.this.db; }
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public void showToast(String text) { GroupChatManager.this.uiKit().showToast(text); }
            public void openRoom(long roomId) { GroupChatManager.this.openRoom(roomId); }
            public void showRoomList() { GroupChatManager.this.showRoomList(); }
            public void showRoleLibraryPicker() { GroupChatManager.this.showRoleLibraryPicker(); }
            public android.app.Dialog showDialogWide(android.view.View box) {
               return GroupChatManager.this.uiKit().showDialogWide(box);
            }
         }, this.activity, this.uiKit());
      }
      return this.roomCreate;
   }

   private GmExportFlow exportFlow() {
      if (this.exportFlow == null) {
         this.exportFlow = new GmExportFlow(new GmExportFlow.Host() {
            public android.app.Activity activity() { return GroupChatManager.this.activity; }
            public android.os.Handler ui() { return GroupChatManager.this.ui; }
            public AppDatabase db() { return GroupChatManager.this.db; }
            public AppSettings settings() { return GroupChatManager.this.settings; }
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public java.util.concurrent.ExecutorService executor() { return GroupChatManager.this.executor; }
            public void bgExecute(Runnable task) { GroupChatManager.this.bgExecute(GroupChatManager.this.executor, task); }
            public void beginBgWork(String who) { GroupChatManager.this.beginBgWork(who); }
            public void endBgWork(String who) { GroupChatManager.this.endBgWork(who); }
            public void postRenderChat() { GroupChatManager.this.ui.post(GroupChatManager.this::renderChat); }
            public void showToast(String text) { GroupChatManager.this.uiKit().showToast(text); }
            public void showActionSheet(String title, String[] opts, java.util.function.IntConsumer onPick) {
               GroupChatManager.this.showActionSheet(title, opts, onPick);
            }
            public void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                             int currentIndex, java.util.function.IntConsumer onPick) {
               GroupChatManager.this.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
            }
            public File saveTextToDownloads(String fileName, String content) {
               return GroupChatManager.this.saveTextToDownloads(fileName, content);
            }
            public void showPlanReadyDialog(long docId) { GroupChatManager.this.showPlanReadyDialog(docId); }
            public void refineLiveReset() { GroupChatManager.this.refineLiveReset(); }
            public void refineLiveAppend(String text) { GroupChatManager.this.refineLiveAppend(text); }
            public void setRefineRoomId(long roomId) { GroupChatManager.this.refineRoomId = roomId; }
            public java.util.concurrent.atomic.AtomicBoolean exportCancel() {
               return GroupChatManager.this.exportCancel;
            }
            public boolean exportRunning() { return GroupChatManager.this.exportRunning; }
            public void setExportRunning(boolean running) { GroupChatManager.this.exportRunning = running; }
            public long exportLiveRoomId() { return GroupChatManager.this.exportLiveRoomId; }
            public void setExportLiveRoomId(long roomId) { GroupChatManager.this.exportLiveRoomId = roomId; }
            public int exportThinkLevel() { return GroupChatManager.this.exportThinkLevel; }
            public void setExportThinkLevel(int level) { GroupChatManager.this.exportThinkLevel = level; }
            public Button ghostButton(String text) { return GroupChatManager.this.uiKit().ghostButton(text); }
            public Button primaryButton(String text, int color) {
               return GroupChatManager.this.uiKit().primaryButton(text, color);
            }
            public android.app.Dialog showDialog(View box) { return GroupChatManager.this.uiKit().showDialog(box); }
         }, this.activity, this.uiKit());
      }
      return this.exportFlow;
   }

   private GmRoomPagePanel roomPage() {
      if (this.roomPagePanel == null) {
         this.roomPagePanel = new GmRoomPagePanel(createRoomPageHost(), this.activity, this.db, this.uiKit());
      }
      return this.roomPagePanel;
   }

   /** 房间页宿主适配器：面板要的回调全部转接到本管理器。 */
   private GmRoomPagePanel.Host createRoomPageHost() {
      return new GmRoomPagePanel.Host() {
            public android.os.Handler ui() { return GroupChatManager.this.ui; }
            public void stopUsageTicker() { GroupChatManager.this.stopUsageTicker(); }
            public void setInHub(boolean inHub) { GroupChatManager.this.inHub = inHub; }
            public FrameLayout content() { return GroupChatManager.this.content; }
            public void setRenderTarget(FrameLayout target) { GroupChatManager.this.renderTarget = target; }
            public void setPage(int page) { GroupChatManager.this.currentPage = page; }
            public void setCurrentRoomId(long id) { GroupChatManager.this.currentRoomId = id; }
            public void setViewRoomId(long id) { GroupChatManager.this.viewRoomId = id; }
            public void setUserReadingHistory(boolean value) { GroupChatManager.this.userReadingHistory = value; }
            public void setChatUserTouching(boolean value) { GroupChatManager.this.chatUserTouching = value; }
            public void setRenderMsgLimit(int limit) { GroupChatManager.this.renderMsgLimit = limit; }
            public int renderMaxMsgs() { return GroupChatManager.RENDER_MAX_MSGS; }
            public void maybeShowPendingInquiry(long roomId) { GroupChatManager.this.maybeShowPendingInquiry(roomId); }
            public void maybeResumeInterrupted(long roomId) { GroupChatManager.this.maybeResumeInterrupted(roomId); }
            public void showRoomList() { GroupChatManager.this.showRoomList(); }
            public void setTitleText(String text) {
               if (GroupChatManager.this.titleText != null) GroupChatManager.this.titleText.setText(text);
            }
            public void syncTopBarTitle(String text) { GroupChatManager.this.syncTopBarTitle(text); }
            public void setHeaderButtons(boolean show) { GroupChatManager.this.setHeaderButtons(show); }
            public void setStartButton(Button b) { GroupChatManager.this.startButton = b; }
            public void setStartButtonRoomId(long id) { GroupChatManager.this.startButtonRoomId = id; }
            public void refreshStartButton() { GroupChatManager.this.refreshStartButton(); }
            public void onStartButtonClick(long roomId) { GroupChatManager.this.onStartButtonClick(roomId); }
            public void startExportFlow(Long reExportOf) { GroupChatManager.this.startExportFlow(reExportOf); }
            public void detachLiveMemberCard() { GroupChatManager.this.detachLiveMemberCard(); }
            public void setChatScroll(ScrollView sv) { GroupChatManager.this.chatScroll = sv; }
            public void setChatList(LinearLayout list) { GroupChatManager.this.chatList = list; }
            public void setChatJumpArrow(TextView tv) { GroupChatManager.this.chatJumpArrow = tv; }
            public void updateChatArrow() { GroupChatManager.this.updateChatArrow(); }
            public void updateReadingHistoryFlag() { GroupChatManager.this.updateReadingHistoryFlag(); }
            public void jumpToLatest() { GroupChatManager.this.jumpToLatest(); }
            public AttachListener attachListener() { return GroupChatManager.this.attachListener; }
            public void showFullScreenEditor(EditText input) { GroupChatManager.this.showFullScreenEditor(input); }
            public void setConfirmButton(Button b) { GroupChatManager.this.confirmButton = b; }
            public void showConfirmList() { GroupChatManager.this.showConfirmList(); }
            public void bindDraft(EditText et, String key) { GroupChatManager.this.bindDraft(et, key); }
            public void saveDraft(String key, String text) { GroupChatManager.this.saveDraft(key, text); }
            public boolean onUserSays(String text) { return GroupChatManager.this.onUserSays(text); }
            public void renderChat() { GroupChatManager.this.renderChat(); }
            public void flushLiveBuffersToChat() { GroupChatManager.this.flushLiveBuffersToChat(); }
            public void refreshConfirmButton() { GroupChatManager.this.refreshConfirmButton(); }
            public boolean chatUserTouching() { return GroupChatManager.this.chatUserTouching; }
            public LinearLayout chatList() { return GroupChatManager.this.chatList; }
            public long viewRoomId() { return GroupChatManager.this.viewRoomId; }
            public boolean isVisible() { return GroupChatManager.this.isVisible(); }
            public ScrollView chatScroll() { return GroupChatManager.this.chatScroll; }
            public boolean userReadingHistory() { return GroupChatManager.this.userReadingHistory; }
            public int renderMsgLimit() { return GroupChatManager.this.renderMsgLimit; }
            public void setRebuildingChat(boolean value) { GroupChatManager.this.rebuildingChat = value; }
            public View buildMessageCard(AppDatabase.GmMessage m) {
               return GroupChatManager.this.buildMessageCard(m);
            }
            public void appendVisionRetryCard(long roomId) { GroupChatManager.this.appendVisionRetryCard(roomId); }
            public void appendFailureCard(long roomId) { GroupChatManager.this.appendFailureCard(roomId); }
            public void appendInquiryCard(long roomId) { GroupChatManager.this.appendInquiryCard(roomId); }
            public boolean exportRunning() { return GroupChatManager.this.exportRunning; }
            public long exportLiveRoomId() { return GroupChatManager.this.exportLiveRoomId; }
            public void setExportLiveRoomId(long roomId) { GroupChatManager.this.exportLiveRoomId = roomId; }
            public java.util.concurrent.atomic.AtomicBoolean exportCancel() {
               return GroupChatManager.this.exportCancel;
            }
            public void showActionSheet(String title, String[] opts, java.util.function.IntConsumer onPick) {
               GroupChatManager.this.showActionSheet(title, opts, onPick);
            }
            public void showRefineLiveView(long roomId) { GroupChatManager.this.showRefineLiveView(roomId); }
            public void pickModelThenExport(Long reExportOf) { GroupChatManager.this.pickModelThenExport(reExportOf); }
            public void showPlanDetail(AppDatabase.GmDoc doc) { GroupChatManager.this.showPlanDetail(doc); }
            public void showPlanList() { GroupChatManager.this.showPlanList(); }
            public void scrollChatToBottom() { GroupChatManager.this.scrollChatToBottom(); }
         };
   }

   private GmAdminPagePanel adminPage() {
      if (this.adminPagePanel == null) {
         this.adminPagePanel = new GmAdminPagePanel(createAdminPageHost(), this.activity, this.db, this.uiKit());
      }
      return this.adminPagePanel;
   }

   /** 管理员页宿主适配器：面板要的回调全部转接到本管理器。 */
   private GmAdminPagePanel.Host createAdminPageHost() {
      return new GmAdminPagePanel.Host() {
            public long currentRoomId() { return GroupChatManager.this.currentRoomId; }
            public int currentPage() { return GroupChatManager.this.currentPage; }
            public void setPage(int page) { GroupChatManager.this.currentPage = page; }
            public FrameLayout renderTarget() { return GroupChatManager.this.renderTarget; }
            public void setHeaderButtons(boolean show) { GroupChatManager.this.setHeaderButtons(show); }
            public ScrollView liveAdminScroll() { return GroupChatManager.this.liveAdminScroll; }
            public void setLiveAdminScroll(ScrollView sv) { GroupChatManager.this.liveAdminScroll = sv; }
            public LinearLayout liveAdminContainer() { return GroupChatManager.this.liveAdminContainer; }
            public void setLiveAdminContainer(LinearLayout box) { GroupChatManager.this.liveAdminContainer = box; }
            public LinearLayout liveAdminCard() { return GroupChatManager.this.liveAdmin().card(); }
            public long liveAdminRoomId() { return GroupChatManager.this.liveAdmin().roomId(); }
            public boolean adminReadingHistory() { return GroupChatManager.this.adminReadingHistory; }
            public void setAdminReadingHistory(boolean value) { GroupChatManager.this.adminReadingHistory = value; }
            public boolean adminUserTouching() { return GroupChatManager.this.adminUserTouching; }
            public void setAdminUserTouching(boolean value) { GroupChatManager.this.adminUserTouching = value; }
            public boolean takeAdminForceFollowOnce() {
               boolean once = GroupChatManager.this.adminForceFollowOnce;
               GroupChatManager.this.adminForceFollowOnce = false;
               return once;
            }
            public boolean rebuildingAdminPage() { return GroupChatManager.this.rebuildingAdminPage; }
            public void setRebuildingAdminPage(boolean value) { GroupChatManager.this.rebuildingAdminPage = value; }
            public java.util.concurrent.atomic.AtomicBoolean adminGeneratingStop() {
               return GroupChatManager.this.adminGeneratingStop;
            }
            public long adminGeneratingRoomId() { return GroupChatManager.this.adminGeneratingRoomId; }
            public String pendingAdminUserText() { return GroupChatManager.this.pendingAdminUserText; }
            public void bindDraft(EditText et, String key) { GroupChatManager.this.bindDraft(et, key); }
            public void updateAdminReadingHistoryFlag() { GroupChatManager.this.updateAdminReadingHistoryFlag(); }
            public void confirmDanger(String title, String message, Runnable onConfirm) {
               GroupChatManager.this.confirmDanger(title, message, onConfirm);
            }
            public void showAdminModelPicker() { GroupChatManager.this.showAdminModelPicker(); }
            public String applyAdminProposal(AppDatabase.GmAdminProposal proposal) {
               return GroupChatManager.this.applyAdminProposal(proposal);
            }
            public void confirmApplyAllProposals(java.util.List<AppDatabase.GmAdminProposal> proposals) {
               GroupChatManager.this.confirmApplyAllProposals(proposals);
            }
            public void refreshAdminButtonBadge() { GroupChatManager.this.refreshAdminButtonBadge(); }
            public void refreshAdminCardBadges() { GroupChatManager.this.refreshAdminCardBadges(); }
            public void sendToAdmin(String text) { GroupChatManager.this.sendToAdmin(text); }
            public LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor,
                                             int bgColor, boolean startCollapsed, boolean mono,
                                             long msgId, String sectionTag) {
               return GroupChatManager.this.addGmSection(parent, title, bodyText, accentColor,
                       bgColor, startCollapsed, mono, msgId, sectionTag);
            }
            public LinearLayout addToolSection(LinearLayout parent, String toolLog, long msgId) {
               return GroupChatManager.this.addToolSection(parent, toolLog, msgId);
            }
            public void showToast(String text) { GroupChatManager.this.uiKit().showToast(text); }
            public android.os.Handler ui() { return GroupChatManager.this.ui; }
            public AppSettings settings() { return GroupChatManager.this.settings; }
            public AppDatabase db() { return GroupChatManager.this.db; }
            public String readAssetPrompt(String fileName, String fallbackDesc) {
               return GroupChatManager.this.readAssetPrompt(fileName, fallbackDesc);
            }
            public void postRenderChat() { GroupChatManager.this.ui.post(GroupChatManager.this::renderChat); }
         };
   }

   private GmRoomListPanel roomList() {
      if (this.roomListPanel == null) {
         this.roomListPanel = new GmRoomListPanel(new GmRoomListPanel.Host() {
            public void stopUsageTicker() { GroupChatManager.this.stopUsageTicker(); }
            public void stopRoomTypeAnimations() { GroupChatManager.this.stopRoomTypeAnimations(); }
            public FrameLayout content() { return GroupChatManager.this.content; }
            public void setPage(int page) { GroupChatManager.this.currentPage = page; }
            public void setInHub(boolean inHub) { GroupChatManager.this.inHub = inHub; }
            public void setCurrentRoomId(long id) { GroupChatManager.this.currentRoomId = id; }
            public void setViewRoomId(long id) { GroupChatManager.this.viewRoomId = id; }
            public void setTitleText(String text) {
               if (GroupChatManager.this.titleText != null) GroupChatManager.this.titleText.setText(text);
            }
            public void syncTopBarTitle(String text) { GroupChatManager.this.syncTopBarTitle(text); }
            public void setHeaderButtons(boolean show) { GroupChatManager.this.setHeaderButtons(show); }
            public void detachLiveMemberCard() { GroupChatManager.this.detachLiveMemberCard(); }
            public void backfillArchiveOnce() { GroupChatManager.this.backfillArchiveOnce(); }
            public void promptNewRoom() { GroupChatManager.this.promptNewRoom(); }
            public void showTemplatePicker() { GroupChatManager.this.showTemplatePicker(); }
            public void showBasicInfoManager() { GroupChatManager.this.showBasicInfoManager(); }
            public int roomStatusOf(long roomId) { return GroupChatManager.this.roomStatusOf(roomId); }
            public void startRoomTypewriter(TextView tv, String text) {
               GroupChatManager.this.startRoomTypewriter(tv, text);
            }
            public void showCitationsDialog(long roomId) { GroupChatManager.this.showCitationsDialog(roomId); }
            public void showFeedbackInbox(long roomId) { GroupChatManager.this.showFeedbackInbox(roomId); }
            public void confirmDeleteRoom(AppDatabase.GmRoom room) { GroupChatManager.this.confirmDeleteRoom(room); }
            public void promptDuplicateRoom(AppDatabase.GmRoom room) { GroupChatManager.this.promptDuplicateRoom(room); }
            public void openRoom(long roomId) { GroupChatManager.this.openRoom(roomId); }
            public java.util.Map<Long, View> cardAdminBadges() { return GroupChatManager.this.cardAdminBadges; }
         }, this.activity, this.db, this.uiKit());
      }
      return this.roomListPanel;
   }

   private GmMessageCard cards() {
      if (this.messageCard == null) {
         this.messageCard = new GmMessageCard(new GmMessageCard.Host() {
            public long viewRoomId() { return GroupChatManager.this.viewRoomId; }
            public java.util.Set<Long> expandedMsgIds() { return GroupChatManager.this.expandedMsgIds; }
            public java.util.Set<String> expandedSections() { return GroupChatManager.this.expandedSections; }
            public void jumpToMessageSeq(int seq) { GroupChatManager.this.jumpToMessageSeq(seq); }
            public LinearLayout chatList() { return GroupChatManager.this.chatList; }
            public String pendingFailureRoleName(long roomId) {
               return GroupChatManager.this.pendingFailureRoleName(roomId);
            }
            public String stripCooldownMarker(String reason) {
               return GroupChatManager.this.stripCooldownMarker(reason);
            }
            public String fmtDuration(int seconds) { return GroupChatManager.this.fmtDuration(seconds); }
            public void onRetryButtonClick(long roomId) { GroupChatManager.this.onRetryButtonClick(roomId); }
            public AppDatabase.GmMessage findPendingVisionMessage(long roomId) {
               return GroupChatManager.this.findPendingVisionMessage(roomId);
            }
            public void retryVisionForMessage(long roomId, long messageId) {
               GroupChatManager.this.retryVisionForMessage(roomId, messageId);
            }
            public void showInquiryDraft(long inquiryId) { GroupChatManager.this.showInquiryDraft(inquiryId); }
         }, this.activity, this.db, this.uiKit());
      }
      return this.messageCard;
   }
}
