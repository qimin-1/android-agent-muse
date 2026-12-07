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
   private final GmRoomExportCard exportCard;
   private final GmRoomInputBar inputBar;

   GmRoomPagePanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
      this.exportCard = new GmRoomExportCard(h, activity, db, kit);
      this.inputBar = new GmRoomInputBar(h, activity, kit);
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
      return inputBar.buildInputWrap();
   }

   private EditText buildRoomInput() {
      return inputBar.buildRoomInput();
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
      inputBar.addInputWatcher(input, expandBtn);
   }

   private Button buildRoomInputRow(LinearLayout inputWrap, EditText input) {
      return inputBar.buildRoomInputRow(inputWrap, input);
   }

   private void wireRoomDraftAndSend(EditText input, Button send, long roomId) {
      inputBar.wireRoomDraftAndSend(input, send, roomId);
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
      exportCard.append(viewRoom, cardRoom, exportState, runningStale, latest);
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
