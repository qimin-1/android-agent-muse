package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.os.Looper;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.R.id;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.MaskedFieldMenu;

import java.util.List;

/** 群聊房间页骨架：标题、聊天滚动区、悬浮回底箭头与底部输入栏。 */
final class GmRoomPagePanel {

   interface Host {
      android.os.Handler ui();
      void stopUsageTicker();
      void setInHub(boolean inHub);
      FrameLayout content();
      void setRenderTarget(FrameLayout target);
      void setPage(int page);
      void setCurrentRoomId(long id);
      void setViewRoomId(long id);
      void setChatUserTouching(boolean value);
      int renderMaxMsgs();
      void maybeShowPendingInquiry(long roomId);
      void maybeResumeInterrupted(long roomId);
      void showRoomList();
      void setTitleText(String text);
      void syncTopBarTitle(String text);
      void setHeaderButtons(boolean show);
      void setStartButton(Button b);
      void setStartButtonRoomId(long id);
      void refreshStartButton();
      void onStartButtonClick(long roomId);
      void startExportFlow(Long reExportOf);
      void detachLiveMemberCard();
      void setChatScroll(ScrollView sv);
      void setChatList(LinearLayout list);
      void setChatJumpArrow(TextView tv);
      void updateChatArrow();
      void updateReadingHistoryFlag();
      void jumpToLatest();
      GroupChatManager.AttachListener attachListener();
      void showFullScreenEditor(EditText input);
      void setConfirmButton(Button b);
      void showConfirmList();
      void bindDraft(EditText et, String key);
      void saveDraft(String key, String text);
      boolean onUserSays(String text);
      void renderChat();
      void flushLiveBuffersToChat();
      void refreshConfirmButton();
      boolean chatUserTouching();
      LinearLayout chatList();
      long viewRoomId();
      boolean isVisible();
      ScrollView chatScroll();
      boolean userReadingHistory();
      void setUserReadingHistory(boolean value);
      int renderMsgLimit();
      void setRenderMsgLimit(int limit);
      void setRebuildingChat(boolean value);
      View buildMessageCard(AppDatabase.GmMessage m);
      void appendVisionRetryCard(long roomId);
      void appendFailureCard(long roomId);
      void appendInquiryCard(long roomId);
      boolean exportRunning();
      long exportLiveRoomId();
      java.util.concurrent.atomic.AtomicBoolean exportCancel();
      void showActionSheet(String title, String[] opts, java.util.function.IntConsumer onPick);
      void showRefineLiveView(long roomId);
      void pickModelThenExport(Long reExportOf);
      void showPlanDetail(AppDatabase.GmDoc doc);
      void showPlanList();
      void scrollChatToBottom();
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmRoomPagePanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private void showToast(String s) { kit.showToast(s); }

   void openRoom(long roomId) {
      this.h.stopUsageTicker();
      this.h.setInHub(false);
      this.h.setRenderTarget(this.h.content());
      this.h.setPage(1);
      this.h.setCurrentRoomId(roomId);
      this.h.setViewRoomId(roomId);

      this.h.setUserReadingHistory(false);
      this.h.setChatUserTouching(false);

      this.h.setRenderMsgLimit(this.h.renderMaxMsgs());

      this.h.ui().post(() -> {
         this.h.maybeShowPendingInquiry(roomId);
         this.h.maybeResumeInterrupted(roomId);
      });
      AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
      if (room == null) {
         this.h.showRoomList();
         return;
      }
      this.h.setTitleText(room.title == null ? GmRoomPagePanelText.fallbackTitle() : room.title);
      this.h.syncTopBarTitle(room.title == null ? GmRoomPagePanelText.fallbackTitle() : room.title);
      this.h.setHeaderButtons(true);
      FrameLayout content = this.h.content();
      content.removeAllViews();

      FrameLayout root = buildRoomRoot(content);
      Button[] btns = buildStartAndExportButtons(roomId);
      Button startBtn = btns[0];
      Button exportBtn = btns[1];
      RoomChatArea chat = buildChatScroll(root);
      ScrollView chatScroll = chat.scroll;
      LinearLayout chatList = chat.list;
      TextView chatJumpArrow = buildJumpArrow(content);
      this.h.setChatScroll(chatScroll);
      this.h.setChatList(chatList);
      this.h.setChatJumpArrow(chatJumpArrow);
      LinearLayout inputWrap = buildInputWrap();
      EditText input = buildRoomInput();
      TextView expandBtn = addRoomTools(inputWrap, input, startBtn, exportBtn);
      addInputWatcher(input, expandBtn);
      Button send = buildRoomInputRow(inputWrap, input);
      root.addView(inputWrap);
      wireRoomDraftAndSend(input, send, roomId);
      this.h.renderChat();
      this.h.flushLiveBuffersToChat();
      this.h.refreshConfirmButton();
   }

   private static final class RoomChatArea {
      final ScrollView scroll;
      final LinearLayout list;
      RoomChatArea(ScrollView scroll, LinearLayout list) {
         this.scroll = scroll;
         this.list = list;
      }
   }

   private FrameLayout buildRoomRoot(FrameLayout content) {
      FrameLayout root = new FrameLayout(this.activity);
      root.setPadding(this.dp(14), 0, this.dp(14), 0);
      content.addView(root, new FrameLayout.LayoutParams(-1, -1));
      try { MaskedFieldMenu.attachTree(root); } catch (Throwable ignored) { }

      try { MaskedFieldMenu.attachTree(root); } catch (Throwable ignored) { }
      return root;
   }

   private Button[] buildStartAndExportButtons(long roomId) {
      Button startBtn = this.primaryButton("", this.col(color.onAccent));
      LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(-1, -2);
      stlp.setMargins(0, this.dp(6), 0, 0);

      this.h.setStartButton(startBtn);
      this.h.setStartButtonRoomId(roomId);
      this.h.refreshStartButton();
      startBtn.setOnClickListener((v) -> this.h.onStartButtonClick(roomId));
      Button exportBtn = this.primaryButton(GmRoomPagePanelText.exportButton(), this.col(color.accent));
      exportBtn.setBackgroundResource(drawable.btn_secondary);
      exportBtn.setOnClickListener((v) -> this.h.startExportFlow((Long)null));

      return new Button[]{startBtn, exportBtn};
   }

   private RoomChatArea buildChatScroll(FrameLayout root) {
      ScrollView chatScroll = new ScrollView(this.activity);
      chatScroll.setClipToPadding(false);
      LinearLayout chatList = new LinearLayout(this.activity);
      chatList.setOrientation(1);

      this.h.detachLiveMemberCard();

      chatList.setPadding(0, 0, 0, this.dp(96));
      chatScroll.addView(chatList);
      chatScroll.setOnScrollChangeListener((v, sx, sy, osx, osy) -> {
         this.h.updateChatArrow();
         this.h.updateReadingHistoryFlag();
      });
      chatScroll.setOnTouchListener((v, ev) -> {
         int act = ev.getActionMasked();
         if (act == 0) {
            this.h.setChatUserTouching(true);
            this.h.updateReadingHistoryFlag();
         } else if (act == 1 || act == 3) {
            this.h.setChatUserTouching(false);
            this.h.updateReadingHistoryFlag();
         }
         return false;
      });

      root.addView(chatScroll, new FrameLayout.LayoutParams(-1, -1));
      return new RoomChatArea(chatScroll, chatList);
   }

   private TextView buildJumpArrow(FrameLayout content) {
      TextView chatJumpArrow = new TextView(this.activity);
      chatJumpArrow.setText("↓");
      chatJumpArrow.setTextColor(this.col(color.onAccent));
      chatJumpArrow.setTextSize(20.0F);
      chatJumpArrow.setTypeface((Typeface)null, 1);
      chatJumpArrow.setGravity(17);
      GradientDrawable arrowBg = new GradientDrawable();
      arrowBg.setColor(this.col(color.accentBright));
      arrowBg.setShape(1);
      chatJumpArrow.setBackground(arrowBg);
      chatJumpArrow.setElevation((float)this.dp(4));
      FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(this.dp(44), this.dp(44));
      alp.gravity = 8388693;
      alp.rightMargin = this.dp(14);
      alp.bottomMargin = this.dp(14);
      chatJumpArrow.setLayoutParams(alp);
      chatJumpArrow.setVisibility(8);
      chatJumpArrow.setOnClickListener((v) -> {
         this.h.jumpToLatest();
         chatJumpArrow.setVisibility(8);
      });
      content.addView(chatJumpArrow, alp);
      return chatJumpArrow;
   }

   private LinearLayout buildInputWrap() {
      LinearLayout inputWrap = new LinearLayout(this.activity);
      inputWrap.setOrientation(1);
      inputWrap.setBaselineAligned(false);

      FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(-1, -2);
      wlp.gravity = android.view.Gravity.BOTTOM;
      wlp.setMargins(0, 0, 0, this.dp(6));
      inputWrap.setLayoutParams(wlp);
      return inputWrap;
   }

   private EditText buildRoomInput() {
      EditText input = new EditText(this.activity);
      input.setHint(GmRoomPagePanelText.inputHint());
      input.setBackgroundColor(0);
      input.setTextColor(this.col(color.text));
      input.setHintTextColor(this.col(color.muted));
      input.setTextSize(14.0F);
      input.setMaxLines(5);
      input.setMinLines(1);
      input.setGravity(8388659);
      input.setInputType(131073);

      input.setPadding(this.dp(4), this.dp(6), this.dp(4), this.dp(6));
      input.setVerticalScrollBarEnabled(true);
      input.setScrollBarStyle(0);
      input.setOverScrollMode(1);
      return input;
   }

   private TextView addRoomTools(LinearLayout inputWrap, EditText input, Button startBtn, Button exportBtn) {
      LinearLayout toolsRow = new LinearLayout(this.activity);
      toolsRow.setOrientation(0);
      toolsRow.setGravity(16);
      toolsRow.setBaselineAligned(false);
      toolsRow.setPadding(this.dp(2), 0, this.dp(2), this.dp(2));

      int toolW = this.dp(34);
      int toolH = this.dp(30);
      addAttachButtons(toolsRow, toolW, toolH, inputWrap, input);

      final TextView expandBtn = addExpandButton(toolsRow, toolW, toolH, input);

      wireConfirmButton();

      toolsRow.addView(new View(this.activity), new LinearLayout.LayoutParams(0, 1, 1.0F));

      styleStartButton(startBtn, toolsRow);
      styleExportButton(exportBtn, toolsRow);
      inputWrap.addView(toolsRow, new LinearLayout.LayoutParams(-1, -2));
      return expandBtn;
   }

   private void addAttachButtons(LinearLayout toolsRow, int toolW, int toolH, LinearLayout inputWrap,
                                   EditText input) {
      TextView docBtn = this.bareIcon("\ud83d\udcce", GmRoomPagePanelText.attachDoc());
      docBtn.setOnClickListener((v) -> {
         GroupChatManager.AttachListener l = this.h.attachListener();
         if (l != null) l.onPickDoc(inputWrap, input);
      });
      toolsRow.addView(docBtn, new LinearLayout.LayoutParams(toolW, toolH));
      TextView imgBtn = this.bareIcon("\ud83d\udcf7", GmRoomPagePanelText.attachImage());
      imgBtn.setOnClickListener((v) -> {
         GroupChatManager.AttachListener l = this.h.attachListener();
         if (l != null) l.onPickImage(inputWrap, input);
      });
      toolsRow.addView(imgBtn, new LinearLayout.LayoutParams(toolW, toolH));
   }

   private TextView addExpandButton(LinearLayout toolsRow, int toolW, int toolH, EditText input) {
      final TextView expandBtn = this.bareIcon("\u2922", GmRoomPagePanelText.expand());
      expandBtn.setTextSize(16.0F);
      expandBtn.setContentDescription(GmRoomPagePanelText.expand());
      expandBtn.setVisibility(8);
      expandBtn.setOnClickListener((v) -> this.h.showFullScreenEditor(input));
      toolsRow.addView(expandBtn, new LinearLayout.LayoutParams(toolW, toolH));
      return expandBtn;
   }

   private void wireConfirmButton() {
      Button confirmButton = (Button) this.activity.findViewById(id.gmConfirmButton);
      if (confirmButton != null) {
         confirmButton.setVisibility(8);
         confirmButton.setOnClickListener((v) -> this.h.showConfirmList());
      }
      this.h.setConfirmButton(confirmButton);
   }

   private void styleStartButton(Button startBtn, LinearLayout toolsRow) {
      LinearLayout.LayoutParams sbl = new LinearLayout.LayoutParams(-2, this.dp(30));
      sbl.setMarginEnd(this.dp(6));
      startBtn.setTextSize(12.0F);
      startBtn.setPadding(this.dp(10), 0, this.dp(10), 0);
      startBtn.setElevation(0.0F);
      startBtn.setMinWidth(0);
      startBtn.setMinimumWidth(0);
      startBtn.setMinHeight(0);
      startBtn.setMinimumHeight(0);

      startBtn.setMaxWidth(this.dp(76));
      toolsRow.addView(startBtn, sbl);
   }

   private void styleExportButton(Button exportBtn, LinearLayout toolsRow) {

      LinearLayout.LayoutParams ebl = new LinearLayout.LayoutParams(-2, this.dp(30));
      exportBtn.setTextSize(12.0F);
      exportBtn.setPadding(this.dp(10), 0, this.dp(10), 0);
      exportBtn.setElevation(0.0F);
      exportBtn.setMinWidth(0);
      exportBtn.setMinimumWidth(0);
      exportBtn.setMinHeight(0);
      exportBtn.setMinimumHeight(0);
      toolsRow.addView(exportBtn, ebl);
   }

   private void addInputWatcher(EditText input, TextView expandBtn) {
      input.addTextChangedListener(new android.text.TextWatcher() {
         public void afterTextChanged(android.text.Editable e) {
            input.post(() -> {
               boolean over = input.getLineCount() > input.getMaxLines();
               expandBtn.setVisibility(over ? 0 : 8);
            });
         }
         public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
         public void onTextChanged(CharSequence s, int a, int b, int c) { }
      });
   }

   private Button buildRoomInputRow(LinearLayout inputWrap, EditText input) {
      LinearLayout inputRow = new LinearLayout(this.activity);
      inputRow.setOrientation(0);

      inputRow.setGravity(16);
      inputRow.setBaselineAligned(false);

      inputRow.setBackgroundResource(drawable.input_bar);

      inputRow.setClipToOutline(true);
      inputRow.setPadding(this.dp(10), this.dp(4), this.dp(4), this.dp(4));
      inputRow.addView(input, new LinearLayout.LayoutParams(0, -2, 1.0F));
      Button send = new Button(this.activity);
      send.setText("↑");
      send.setTextColor(this.col(color.onAccent));
      send.setTextSize(17.0F);
      send.setTypeface((Typeface)null, 1);
      send.setBackgroundResource(drawable.fab_accent);
      send.setMinWidth(0);
      send.setMinimumWidth(0);
      send.setMinHeight(0);
      send.setMinimumHeight(0);
      send.setPadding(0, 0, 0, 0);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(this.dp(36), this.dp(36));
      slp.setMarginStart(this.dp(6));

      inputRow.addView(send, slp);
      inputWrap.addView(inputRow, new LinearLayout.LayoutParams(-1, -2));
      return send;
   }

   private void wireRoomDraftAndSend(EditText input, Button send, long roomId) {
      final String draftKey = "room_" + roomId;
      this.h.bindDraft(input, draftKey);
      send.setOnClickListener((v) -> {
         String t = input.getText().toString().trim();
         if (!t.isEmpty()) {
            if (this.h.onUserSays(t)) {
               input.setText("");
               this.h.saveDraft(draftKey, "");
            }
         }
      });
   }

      void renderChat() {
      if (Looper.myLooper() != Looper.getMainLooper()) {
         this.h.ui().post(this::renderChat);
      } else if (this.h.chatList() != null) {

         long viewRoom = this.h.viewRoomId();
         if (viewRoom <= 0 || !this.h.isVisible()) return;
         boolean wasNearBottom = computeNearBottom();

         this.h.setRebuildingChat(true);
         this.h.chatList().removeAllViews();

         this.h.detachLiveMemberCard();

         List<AppDatabase.GmMessage> shownMsgs = this.db.listGmMessages(viewRoom, this.h.renderMsgLimit());
         int totalMsgs = this.db.countGmMessages(viewRoom);

         if (totalMsgs > shownMsgs.size()) {
            this.appendLoadMore(totalMsgs - shownMsgs.size());
         }

         appendMessageRows(shownMsgs);

         this.h.appendVisionRetryCard(viewRoom);

         this.h.setRebuildingChat(false);

         this.h.appendFailureCard(viewRoom);

         this.h.appendInquiryCard(viewRoom);

         appendExportCardIfNeeded(viewRoom);

         if (wasNearBottom && !this.h.userReadingHistory() && !this.h.chatUserTouching()) {
            this.h.scrollChatToBottom();
         }

      }
   }

      /** 是否接近底部（160dp 内）：重绘后决定要不要自动滚到底。 */
      private boolean computeNearBottom() {
         boolean wasNearBottom = true;

         try {
            View child = this.h.chatScroll() == null ? null : this.h.chatScroll().getChildAt(0);
            if (child != null) {
               wasNearBottom = child.getHeight() - (this.h.chatScroll().getScrollY() + this.h.chatScroll().getHeight()) < this.dp(160);
            }
         } catch (Exception var6) {
         }
         return wasNearBottom;
      }

      /** 逐条挂消息：system 单独一行灰字居中，其余交给 buildMessageCard。 */
      private void appendMessageRows(List<AppDatabase.GmMessage> shownMsgs) {
         for(AppDatabase.GmMessage m : shownMsgs) {
            if ("system".equals(m.kind)) {
               TextView sys = new TextView(this.activity);
               sys.setText(m.content);
               sys.setTextColor(this.col(color.muted));
               sys.setTextSize(11.0F);
               sys.setGravity(17);
               sys.setPadding(0, this.dp(8), 0, this.dp(8));
               this.h.chatList().addView(sys);
            } else {
               this.h.chatList().addView(this.h.buildMessageCard(m));
            }
         }
      }

      /** 导出状态卡：running / failed / 有历史文档时显示。 */
      private void appendExportCardIfNeeded(long viewRoom) {
         AppDatabase.GmRoom cardRoom = this.db.getGmRoom(viewRoom);
         String exportState = cardRoom == null || cardRoom.exportState == null ? "idle" : cardRoom.exportState;

         final boolean runningStale = "running".equals(exportState)
                 && !(this.h.exportRunning() && this.h.exportLiveRoomId() == viewRoom);
         List<AppDatabase.GmDoc> docs = this.db.listGmDocs(viewRoom);
         AppDatabase.GmDoc latest = docs.isEmpty() ? null : (AppDatabase.GmDoc) docs.get(0);
         if ("running".equals(exportState) || "failed".equals(exportState) || latest != null) {
            this.appendExportCard(viewRoom, cardRoom, exportState, runningStale, latest);
         }
      }

   private void appendLoadMore(int remaining) {
      TextView loadMore = new TextView(this.activity);
      loadMore.setText(GmRoomPagePanelText.loadEarlier(remaining));
      loadMore.setTextColor(this.col(color.accent));
      loadMore.setTextSize(12.0F);
      loadMore.setGravity(17);
      loadMore.setPadding(0, this.dp(10), 0, this.dp(10));
      loadMore.setOnClickListener((v) -> {
         int prevHeight = this.h.chatList().getHeight();
         int prevScroll = this.h.chatScroll() == null ? 0 : this.h.chatScroll().getScrollY();
         this.h.setUserReadingHistory(true);
         this.h.setRenderMsgLimit(this.h.renderMsgLimit() + 60);
         this.renderChat();
         if (this.h.chatScroll() != null) {

            this.h.chatScroll().post(() -> {
               if (this.h.chatScroll() == null || this.h.chatList() == null) return;
               int delta = this.h.chatList().getHeight() - prevHeight;
               this.h.chatScroll().scrollTo(0, Math.max(0, prevScroll + delta));
            });
         }
      });
      this.h.chatList().addView(loadMore);
   }

   private void appendExportCard(long viewRoom, AppDatabase.GmRoom cardRoom,
                                 String exportState, boolean runningStale, AppDatabase.GmDoc latest) {
      ExportCard card = buildExportCardShell(exportState, runningStale);
      fillExportCardText(card.textCol, exportState, runningStale, cardRoom, latest);
      card.card.addView(card.textCol);
      Button fbtn = this.ghostButton(("running".equals(exportState) && !runningStale) ? "\u67e5\u770b" : ("failed".equals(exportState) || runningStale ? "\u5904\u7406" : "\u6253\u5f00"));
      fbtn.setTextColor(0xFF7A4BD0);
      card.card.addView(fbtn, new LinearLayout.LayoutParams(-2, -2));
      wireExportButton(fbtn, viewRoom, exportState, runningStale, latest);
      card.card.setOnClickListener((v) -> fbtn.performClick());
      this.h.chatList().addView(card.card);
   }

   /** 提炼卡片的外壳：圆角底 + 左侧图标 + 右侧文字列。 */
   private ExportCard buildExportCardShell(String exportState, boolean runningStale) {
      LinearLayout finCard = new LinearLayout(this.activity);
      finCard.setOrientation(0);
      finCard.setGravity(16);
      GradientDrawable fbg = new GradientDrawable();
      fbg.setColor(0x1A7A4BD0);
      fbg.setCornerRadius((float) this.dp(14));
      fbg.setStroke(this.dp(1), 0xFF7A4BD0);
      finCard.setBackground(fbg);
      finCard.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(12));
      LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
      flp.setMargins(0, this.dp(10), 0, this.dp(4));
      finCard.setLayoutParams(flp);
      TextView ficon = new TextView(this.activity);
      ficon.setText(("running".equals(exportState) && !runningStale) ? "\ud83d\udd04" : ("failed".equals(exportState) ? "\u26a0\ufe0f" : "\ud83d\udccc"));
      ficon.setTextSize(20.0F);
      finCard.addView(ficon, new LinearLayout.LayoutParams(-2, -2));
      LinearLayout ftextCol = new LinearLayout(this.activity);
      ftextCol.setOrientation(1);
      LinearLayout.LayoutParams ftlp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      ftlp.setMarginStart(this.dp(10));
      ftextCol.setLayoutParams(ftlp);
      return new ExportCard(finCard, ftextCol);
   }

   /** 按提炼状态填标题与副标题（运行中 / 已中断 / 失败 / 有终稿）。 */
   private void fillExportCardText(LinearLayout ftextCol, String exportState, boolean runningStale,
                                   AppDatabase.GmRoom cardRoom, AppDatabase.GmDoc latest) {
      TextView ftitle = new TextView(this.activity);
      TextView fsub = new TextView(this.activity);
      if ("running".equals(exportState) && !runningStale) {
         ftitle.setText("\u6b63\u5728\u63d0\u70bc\u65b9\u6848\u2026");
         fsub.setText((cardRoom.exportNote == null ? "" : cardRoom.exportNote + " \u00b7 ") + "\u70b9\u53f3\u4fa7\u300c\u67e5\u770b\u300d\u770b\u5b9e\u65f6\u8fc7\u7a0b / \u53d6\u6d88 / \u91cd\u8bd5");
      } else if (runningStale) {
         ftitle.setText("\u63d0\u70bc\u5df2\u4e2d\u65ad\uff08\u53ef\u80fd\u5361\u4f4f\uff09");
         fsub.setText("\u4e0a\u6b21\u63d0\u70bc\u6ca1\u8dd1\u5b8c\uff08\u91cd\u88c5/\u6740\u8fdb\u7a0b\u4f1a\u4e2d\u65ad\uff09\u3002\u70b9\u53f3\u4fa7\u91cd\u8bd5\u6216\u6e05\u9664");
      } else if ("failed".equals(exportState)) {
         ftitle.setText("\u63d0\u70bc\u5931\u8d25");
         String note = cardRoom.exportNote == null ? "" : cardRoom.exportNote;
         fsub.setText((note.length() > 60 ? note.substring(0, 60) + "\u2026" : note) + " \u00b7 \u70b9\u53f3\u4fa7\u91cd\u8bd5");
      } else {

         int[] tagStyle = GmText.exportKindTagStyle(latest.modelName, this.col(color.accent), this.col(color.onAccent));
         TextView fkind = new TextView(this.activity);
         fkind.setText(GmText.exportKindTagText(latest.modelName));
         fkind.setTextColor(tagStyle[1]);
         fkind.setTextSize(11.0F);
         fkind.setTypeface((Typeface) null, 1);
         GradientDrawable ftbg = new GradientDrawable();
         ftbg.setColor(tagStyle[0]);
         ftbg.setCornerRadius((float) this.dp(7));
         fkind.setBackground(ftbg);
         fkind.setPadding(this.dp(8), this.dp(3), this.dp(8), this.dp(3));
         LinearLayout.LayoutParams fklp = new LinearLayout.LayoutParams(-2, -2);
         fklp.setMargins(0, 0, 0, this.dp(4));
         ftextCol.addView(fkind, fklp);
         ftitle.setText("\u7ec8\u7a3f \u00b7 " + (latest.title == null ? GmRoomPagePanelText.planFallbackTitle() : latest.title));

         fsub.setText(latest.contentLength + " \u5b57 \u00b7 \u70b9\u53f3\u4fa7\u4fdd\u5b58\u4e3a TXT \u6216\u53d1\u9001\u6587\u4ef6");
      }
      ftitle.setTextColor(0xFF7A4BD0);
      ftitle.setTextSize(14.0F);
      ftitle.setTypeface((Typeface) null, 1);
      fsub.setTextColor(this.col(color.muted));
      fsub.setTextSize(11.0F);
      fsub.setPadding(0, this.dp(2), 0, 0);
      ftextCol.addView(ftitle);
      ftextCol.addView(fsub);
   }

   /** 卡片右侧按钮：按状态给「查看 / 处理 / 打开」三套动作。 */
   private void wireExportButton(Button fbtn, long viewRoom, String exportState,
                                 boolean runningStale, AppDatabase.GmDoc latest) {
      final AppDatabase.GmDoc fd = latest;
      final long fRoomLive = viewRoom;
      final boolean fStale = runningStale;
      final String fState = exportState;
      fbtn.setOnClickListener((v) -> {
         if ("running".equals(fState) && !fStale) {

            String[] opts = new String[]{"\ud83d\udc40 \u67e5\u770b\u5b9e\u65f6\u63d0\u70bc\u8fc7\u7a0b", "\u23f9 \u53d6\u6d88\u672c\u6b21\u63d0\u70bc", "\ud83d\udd01 \u653e\u5f03\u5e76\u91cd\u65b0\u63d0\u70bc"};
            this.h.showActionSheet("\u6b63\u5728\u63d0\u70bc\u65b9\u6848", opts, (w) -> {
               if (w == 0) { this.h.showRefineLiveView(fRoomLive); }
               else if (w == 1) {
                  this.h.exportCancel().set(true);
                  this.db.setGmRoomExportState(fRoomLive, "idle", null);
                  this.showToast("\u5df2\u53d6\u6d88\u63d0\u70bc");
                  this.renderChat();
               } else {
                  this.h.exportCancel().set(true);
                  this.db.setGmRoomExportState(fRoomLive, "idle", null);
                  this.h.pickModelThenExport((Long) null);
               }
            });
         } else if (fStale || "failed".equals(fState)) {

            String[] opts = new String[]{"\ud83d\udd01 \u91cd\u65b0\u63d0\u70bc", "\ud83d\uddd1 \u6e05\u9664\u8be5\u72b6\u6001"};
            this.h.showActionSheet(fStale ? "\u63d0\u70bc\u5df2\u4e2d\u65ad" : "\u63d0\u70bc\u5931\u8d25", opts, (w) -> {
               if (w == 0) { this.db.setGmRoomExportState(fRoomLive, "idle", null); this.h.pickModelThenExport((Long) null); }
               else { this.db.setGmRoomExportState(fRoomLive, "idle", null); this.renderChat(); }
            });
         } else if (fd != null) {
            this.h.showPlanDetail(fd);
         } else {
            this.h.showPlanList();
         }
      });
   }

   /** 提炼卡片的两块视图（外壳 + 承载标题/副标题/类型标签的列）。 */
   private static final class ExportCard {
      final LinearLayout card;
      final LinearLayout textCol;

      ExportCard(LinearLayout card, LinearLayout textCol) {
         this.card = card;
         this.textCol = textCol;
      }
   }

   private TextView bareIcon(String glyph, String desc) {
      TextView t = new TextView(this.activity);
      t.setText(glyph);
      t.setTextSize(17.0F);
      t.setTextColor(this.col(color.text2));
      t.setGravity(17);
      t.setContentDescription(desc);
      t.setClickable(true);
      t.setFocusable(true);
      return t;
   }
}
