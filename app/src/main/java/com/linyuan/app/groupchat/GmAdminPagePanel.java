package com.linyuan.app.groupchat;

import android.graphics.Typeface;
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
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.MarkdownRenderer;

import java.util.List;

/** 群管理员对话页：待确认改动、消息流、输入行与自动跟随滚动。 */
final class GmAdminPagePanel {

   interface Host {
      long currentRoomId();
      int currentPage();
      void setPage(int page);
      FrameLayout renderTarget();
      void setHeaderButtons(boolean show);
      ScrollView liveAdminScroll();
      void setLiveAdminScroll(ScrollView sv);
      LinearLayout liveAdminContainer();
      void setLiveAdminContainer(LinearLayout box);
      LinearLayout liveAdminCard();
      long liveAdminRoomId();
      boolean adminReadingHistory();
      void setAdminReadingHistory(boolean value);
      boolean adminUserTouching();
      void setAdminUserTouching(boolean value);
      boolean takeAdminForceFollowOnce();
      boolean rebuildingAdminPage();
      void setRebuildingAdminPage(boolean value);
      java.util.concurrent.atomic.AtomicBoolean adminGeneratingStop();
      long adminGeneratingRoomId();
      String pendingAdminUserText();
      void bindDraft(EditText et, String key);
      void updateAdminReadingHistoryFlag();
      void confirmDanger(String title, String message, Runnable onConfirm);
      void showAdminModelPicker();
      void confirmApplyAllProposals(List<AppDatabase.GmAdminProposal> proposals);
      void refreshAdminButtonBadge();
      void refreshAdminCardBadges();
      void sendToAdmin(String text);
      LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor,
                                int bgColor, boolean startCollapsed, boolean mono, long msgId, String sectionTag);
      LinearLayout addToolSection(LinearLayout parent, String toolLog, long msgId);
      void showToast(String text);
      android.os.Handler ui();
      AppSettings settings();
      AppDatabase db();
      String readAssetPrompt(String fileName, String fallbackDesc);
      void postRenderChat();
   }

   private static final long SECTION_BASE = 1000000000L;

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;
   private final GmAdminProposalApplier applier;
   private final GmAdminPendingView pendingView;

   GmAdminPagePanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
      this.applier = new GmAdminProposalApplier(h);
      this.pendingView = new GmAdminPendingView(this);
   }

   Host host() { return h; }

   android.app.Activity activity() { return activity; }

   AppDatabase db() { return db; }

   int dp(int v) { return kit.dp(v); }
   int col(int res) { return kit.col(res); }
   Button ghostButton(String t) { return kit.ghostButton(t); }
   Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }
   void showToast(String s) { kit.showToast(s); }

   void showAdminPage() {
      try { PhoneAwareness.noteInAppStep(this.activity, GmAdminPageText.pageStep()); } catch (Throwable ignored) { }
      final long roomId = this.h.currentRoomId();
      if (roomId <= 0L) return;

      ScrollView oldScroll = this.h.liveAdminScroll();
      final boolean isRebuild = (this.h.currentPage() == 7 && oldScroll != null);

      this.h.setPage(7);
      AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
      AdminScrollState st = captureAdminScrollState(oldScroll, isRebuild);

      final boolean forceFollow = resolveAdminForceFollow(isRebuild);
      final boolean keepFollowing = resolveAdminKeepFollowing(forceFollow, st.wasNearBottom);

      this.h.setRebuildingAdminPage(true);
      this.h.setHeaderButtons(false);
      LinearLayout root = buildAdminPageRoot();

      addAdminPageBar(root, roomId, room);
      addAdminPendingBox(root, roomId);

      AdminChatArea chat = buildAdminChatArea(root);
      ScrollView sv = chat.sv;
      LinearLayout list = chat.list;
      this.h.setLiveAdminContainer(list);
      this.h.setLiveAdminScroll(sv);

      wireAdminChatScroll(sv);

      addAdminChatContent(list, roomId);

      final EditText et = buildInputRow(root, roomId);

      applyAdminChatScrollPosition(sv, keepFollowing, st.prevScrollY);

      this.h.ui().post(() -> this.h.setRebuildingAdminPage(false));

      this.db.markGmAdminMessagesRead(roomId);
      this.h.refreshAdminButtonBadge();
      this.h.refreshAdminCardBadges();
   }

   private static final class AdminScrollState {
      final boolean wasNearBottom;
      final int prevScrollY;
      AdminScrollState(boolean wasNearBottom, int prevScrollY) {
         this.wasNearBottom = wasNearBottom;
         this.prevScrollY = prevScrollY;
      }
   }

   private static final class AdminChatArea {
      final ScrollView sv;
      final LinearLayout list;
      AdminChatArea(ScrollView sv, LinearLayout list) {
         this.sv = sv;
         this.list = list;
      }
   }

   private AdminScrollState captureAdminScrollState(ScrollView oldScroll, boolean isRebuild) {
      boolean wasNearBottom = true;
      int prevScrollY = 0;
      if (isRebuild) {
         try {
            if (oldScroll != null) {
               prevScrollY = oldScroll.getScrollY();
               View oldChild = oldScroll.getChildAt(0);
               if (oldChild != null) {
                  wasNearBottom = oldChild.getHeight()
                          - (prevScrollY + oldScroll.getHeight()) < this.dp(160);
               }
            }
         } catch (Exception ignored) { }
      } else {
         this.h.setAdminReadingHistory(false);
         this.h.setAdminUserTouching(false);
      }
      return new AdminScrollState(wasNearBottom, prevScrollY);
   }

   private boolean resolveAdminForceFollow(boolean isRebuild) {
      final boolean forceFollow = !isRebuild || this.h.takeAdminForceFollowOnce();
      return forceFollow;
   }

   private boolean resolveAdminKeepFollowing(boolean forceFollow, boolean wasNearBottom) {
      final boolean keepFollowing = forceFollow
              || (wasNearBottom && !this.h.adminReadingHistory() && !this.h.adminUserTouching());
      return keepFollowing;
   }

   private LinearLayout buildAdminPageRoot() {
      FrameLayout renderTarget = this.h.renderTarget();
      renderTarget.removeAllViews();
      LinearLayout root = new LinearLayout(this.activity);
      root.setOrientation(1);
      renderTarget.addView(root, new FrameLayout.LayoutParams(-1, -1));
      return root;
   }

   private void addAdminPageBar(LinearLayout root, long roomId, AppDatabase.GmRoom room) {
      LinearLayout bar = new LinearLayout(this.activity);
      bar.setOrientation(0);
      bar.setGravity(16);
      bar.setPadding(this.dp(14), this.dp(10), this.dp(14), this.dp(4));
      TextView title = new TextView(this.activity);
      title.setText(GmAdminPageText.pageTitle(room == null ? null : room.title));
      title.setTextColor(this.col(color.text));
      title.setTextSize(15.0F);
      title.setTypeface((Typeface) null, 1);
      bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0F));
      Button clear = this.ghostButton(GmAdminPageText.clearButton());
      clear.setTextSize(11.0F);
      clear.setOnClickListener((v) -> this.h.confirmDanger(GmAdminPageText.clearConfirmTitle(),
              GmAdminPageText.clearConfirmBody(), () -> {
                 this.db.clearGmAdminMessages(roomId);
                 this.showAdminPage();
              }));
      bar.addView(clear);
      Button cfg = this.ghostButton(GmAdminPageText.settingsButton());
      cfg.setTextSize(11.0F);
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
      clp.setMarginStart(this.dp(6));
      cfg.setOnClickListener((v) -> this.h.showAdminModelPicker());
      bar.addView(cfg, clp);
      root.addView(bar);
   }

   private void addAdminPendingBox(LinearLayout root, long roomId) {
      List<AppDatabase.GmAdminProposal> pend = this.db.listPendingGmAdminProposals(roomId);
      if (!pend.isEmpty()) {
         root.addView(buildPendingBox(pend, roomId));
      }
   }

   private AdminChatArea buildAdminChatArea(LinearLayout root) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      list.setPadding(this.dp(14), this.dp(6), this.dp(14), this.dp(10));
      sv.addView(list);
      root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1.0F));
      return new AdminChatArea(sv, list);
   }

   private void wireAdminChatScroll(ScrollView sv) {
      sv.setOnTouchListener((v, ev) -> {
         int act = ev.getActionMasked();
         if (act == 0) {
            this.h.setAdminUserTouching(true);
            this.h.updateAdminReadingHistoryFlag();
         } else if (act == 1 || act == 3) {
            this.h.setAdminUserTouching(false);
            this.h.updateAdminReadingHistoryFlag();
         }
         return false;
      });

      sv.setOnScrollChangeListener((v, sx, sy, osx, osy) -> {
         if (!this.h.adminUserTouching()) this.h.updateAdminReadingHistoryFlag();
      });
   }

   private void addAdminChatContent(LinearLayout list, long roomId) {
      addMessages(list, roomId);
      addPendingUserBubble(list);
      addLiveCard(list, roomId);
   }

   private void applyAdminChatScrollPosition(ScrollView sv, boolean keepFollowing, int prevScrollY) {
      if (keepFollowing) {
         this.h.ui().postDelayed(() -> {
            if (this.h.adminUserTouching() || this.h.adminReadingHistory()) return;
            try { sv.fullScroll(View.FOCUS_DOWN); } catch (Exception ignored) { }
         }, 80);
      } else {
         final int restoreTo = prevScrollY;
         sv.post(() -> {
            if (sv == this.h.liveAdminScroll()) sv.scrollTo(0, restoreTo);
         });
      }
   }

   String applyAdminProposal(AppDatabase.GmAdminProposal p) {
      return this.applier.apply(p);
   }

   private LinearLayout buildPendingBox(List<AppDatabase.GmAdminProposal> pend, final long roomId) {
      return this.pendingView.build(pend, roomId);
   }


   private void addMessages(LinearLayout list, long roomId) {
      List<AppDatabase.GmAdminMessage> msgs = this.db.listGmAdminMessages(roomId, 100);

      boolean trulyEmpty = msgs.isEmpty()
              && (this.h.pendingAdminUserText() == null || this.h.pendingAdminUserText().trim().isEmpty())
              && this.h.liveAdminCard() == null;
      if (trulyEmpty) {
         TextView empty = new TextView(this.activity);
         empty.setText(GmAdminPageText.emptyChat());
         empty.setTextColor(this.col(color.muted));
         empty.setTextSize(12.0F);
         empty.setLineSpacing((float) this.dp(3), 1.0F);
         list.addView(empty);
      }
      for (AppDatabase.GmAdminMessage m : msgs) {
         boolean isUser = "user".equals(m.role);

         LinearLayout wrap = new LinearLayout(this.activity);
         wrap.setOrientation(1);
         wrap.setGravity(isUser ? 8388613 : 8388611);

         if (!isUser && m.reasoning != null && !m.reasoning.trim().isEmpty()) {
            this.h.addGmSection(list, GmMessageText.thoughtSection(), m.reasoning.trim(),
                    this.col(color.accentBright), 254766054, true, false,
                    SECTION_BASE + m.id, "thought");
         }
         if (!isUser && m.toolLog != null && !m.toolLog.trim().isEmpty()) {
            this.h.addToolSection(list, m.toolLog.trim(), SECTION_BASE + m.id);
         }

         boolean hasContent = m.content != null && !m.content.trim().isEmpty();
         if (hasContent) {
            TextView bubble = new TextView(this.activity);
            bubble.setText(MarkdownRenderer.render(m.content, this.col(isUser ? color.onAccent : color.text),
                    this.col(isUser ? color.onAccent : color.muted),
                    this.col(isUser ? color.onAccent : color.accent), false));
            bubble.setTextColor(this.col(isUser ? color.onAccent : color.text));
            bubble.setTextSize(13.0F);
            bubble.setLineSpacing((float) this.dp(3), 1.0F);
            bubble.setTextIsSelectable(true);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(this.col(isUser ? color.accent : color.surface));
            bg.setCornerRadius((float) this.dp(12));
            bubble.setBackground(bg);
            bubble.setPadding(this.dp(12), this.dp(9), this.dp(12), this.dp(9));
            LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(-2, -2);
            blp2.setMargins(isUser ? this.dp(40) : 0, this.dp(5), isUser ? 0 : this.dp(40), 0);
            bubble.setLayoutParams(blp2);
            wrap.addView(bubble);
         }
         list.addView(wrap);
      }
   }

   private void addPendingUserBubble(LinearLayout list) {
      String pending = this.h.pendingAdminUserText();
      if (pending == null || pending.trim().isEmpty()) return;
      LinearLayout pwrap = new LinearLayout(this.activity);
      pwrap.setOrientation(1);
      pwrap.setGravity(8388613);
      TextView pb = new TextView(this.activity);
      pb.setText(pending);
      pb.setTextColor(this.col(color.onAccent));
      pb.setTextSize(13.0F);
      pb.setLineSpacing((float) this.dp(3), 1.0F);
      GradientDrawable pbg2 = new GradientDrawable();
      pbg2.setColor(this.col(color.accent));
      pbg2.setCornerRadius((float) this.dp(12));
      pb.setBackground(pbg2);
      pb.setPadding(this.dp(12), this.dp(9), this.dp(12), this.dp(9));
      LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(-2, -2);
      pblp.setMargins(this.dp(40), this.dp(5), 0, 0);
      pb.setLayoutParams(pblp);
      pwrap.addView(pb);
      list.addView(pwrap);
   }

   private void addLiveCard(LinearLayout list, long roomId) {
      LinearLayout card = this.h.liveAdminCard();
      if (card == null || this.h.liveAdminRoomId() != roomId) return;
      android.view.ViewParent oldParent = card.getParent();
      if (oldParent instanceof android.view.ViewGroup) {
         ((android.view.ViewGroup) oldParent).removeView(card);
      }
      LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
      llp.setMargins(0, this.dp(6), this.dp(30), 0);
      list.addView(card, llp);
   }

   private EditText buildInputRow(LinearLayout root, final long roomId) {
      LinearLayout inputRow = new LinearLayout(this.activity);
      inputRow.setOrientation(0);
      inputRow.setGravity(16);
      inputRow.setPadding(this.dp(14), this.dp(6), this.dp(14), this.dp(12));
      final EditText et = new EditText(this.activity);
      et.setHint(GmAdminPageText.inputHint());

      this.h.bindDraft(et, "admin_" + roomId);
      et.setTextColor(this.col(color.text));
      et.setHintTextColor(this.col(color.muted));
      et.setTextSize(13.0F);
      et.setBackgroundResource(drawable.bg_edit);
      et.setPadding(this.dp(12), this.dp(9), this.dp(12), this.dp(9));
      et.setMaxLines(4);
      inputRow.addView(et, new LinearLayout.LayoutParams(0, -2, 1.0F));
      final Button send = this.primaryButton(GmAdminPageText.sendButton(), this.col(color.onAccent));
      LinearLayout.LayoutParams slp3 = new LinearLayout.LayoutParams(-2, -2);
      slp3.setMarginStart(this.dp(8));
      inputRow.addView(send, slp3);
      root.addView(inputRow);

      if (isAdminBusy(roomId)) {
         send.setText("\u23f8");
         send.setContentDescription(GmAdminPageText.pauseDescription());
      }
      send.setOnClickListener((v) -> {
         if (isAdminBusy(roomId)) {
            this.h.adminGeneratingStop().set(true);
            this.showToast(GmAdminPageText.pausedToast());
            send.setText(GmAdminPageText.pausingLabel());
            return;
         }
         String text = et.getText() == null ? "" : et.getText().toString().trim();
         if (text.isEmpty()) return;
         et.setText("");
         this.h.sendToAdmin(text);
      });
      return et;
   }

   private boolean isAdminBusy(long roomId) {
      java.util.concurrent.atomic.AtomicBoolean stop = this.h.adminGeneratingStop();
      return this.h.adminGeneratingRoomId() == roomId && stop != null && !stop.get();
   }
}
