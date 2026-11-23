package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.data.AppDatabase;

import java.util.List;
import java.util.Map;

/** 群聊列表页：新建入口、每个群聊的状态徽标与操作行。 */
final class GmRoomListPanel {

   interface Host {
      void stopUsageTicker();
      void stopRoomTypeAnimations();
      FrameLayout content();
      void setPage(int page);
      void setInHub(boolean inHub);
      void setCurrentRoomId(long id);
      void setViewRoomId(long id);
      void setTitleText(String text);
      void syncTopBarTitle(String text);
      void setHeaderButtons(boolean show);
      void detachLiveMemberCard();
      void backfillArchiveOnce();
      void promptNewRoom();
      void showTemplatePicker();
      void showBasicInfoManager();
      int roomStatusOf(long roomId);
      void startRoomTypewriter(TextView tv, String text);
      void showCitationsDialog(long roomId);
      void showFeedbackInbox(long roomId);
      void confirmDeleteRoom(AppDatabase.GmRoom room);
      void promptDuplicateRoom(AppDatabase.GmRoom room);
      void openRoom(long roomId);
      Map<Long, View> cardAdminBadges();
   }

   private static final int ST_NONE = 0;
   private static final int ST_ALL_SUBMITTED = 2;
   private static final int ST_NEED_ANSWER = 3;
   private static final int ST_DELIVERED = 4;

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmRoomListPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }

   void showRoomList() {
      resetRoomListState();
      FrameLayout content = prepareRoomListContent();
      LinearLayout root = new LinearLayout(this.activity);
      root.setOrientation(1);
      root.setPadding(this.dp(14), 0, this.dp(14), 0);
      content.addView(root, new FrameLayout.LayoutParams(-1, -1));

      try { com.linyuan.app.ui.MaskedFieldMenu.attachTree(root); } catch (Throwable ignored) { }
      addNewRoomRow(root);
      addProviderHint(root);
      fillRoomList(root, this.db.listGmRooms());
   }

   /** 回到列表页的顶栏与页面状态。 */
   private void resetRoomListState() {
      try { PhoneAwareness.noteInAppStep(this.activity, GmRoomListText.pageStep()); } catch (Throwable ignored) { }
      this.h.stopUsageTicker();
      this.h.stopRoomTypeAnimations();
      this.h.setInHub(false);

      this.h.setPage(0);
      this.h.setCurrentRoomId(0L);
      this.h.setViewRoomId(0L);
      this.h.setTitleText(GmRoomListText.pageTitle());

      this.h.syncTopBarTitle(GmRoomListText.pageTitle());
      this.h.setHeaderButtons(false);
   }

   /** 清空内容区并摘掉直播卡，返回内容容器。 */
   private FrameLayout prepareRoomListContent() {
      FrameLayout content = this.h.content();
      content.removeAllViews();

      this.h.detachLiveMemberCard();

      this.h.backfillArchiveOnce();
      return content;
   }

   /** 顶部三个入口按钮：空白群聊 / 模板 / 基础信息。 */
   private void addNewRoomRow(LinearLayout root) {
      LinearLayout newRow = new LinearLayout(this.activity);
      newRow.setOrientation(0);
      LinearLayout.LayoutParams nrLp = new LinearLayout.LayoutParams(-1, -2);
      nrLp.setMargins(0, 0, 0, this.dp(10));

      Button newBtn = this.compactRowButton(GmRoomListText.newRoomButton(), true, (v) -> this.h.promptNewRoom());
      Button tplBtn = this.compactRowButton(GmRoomListText.templateButton(), false, (v) -> this.h.showTemplatePicker());
      Button infoBtn = this.compactRowButton(GmRoomListText.basicInfoButton(), false, (v) -> this.h.showBasicInfoManager());
      newRow.addView(newBtn, new LinearLayout.LayoutParams(0, -2, 1.0F));
      LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1.0F);
      tl.setMarginStart(this.dp(6));
      newRow.addView(tplBtn, tl);
      LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(0, -2, 1.0F);
      il.setMarginStart(this.dp(6));
      newRow.addView(infoBtn, il);
      nrLp.setMargins(0, this.dp(2), 0, this.dp(12));
      root.addView(newRow, nrLp);
   }

   /** 服务商提示占位（默认隐藏，列表逻辑按需显示）。 */
   private void addProviderHint(LinearLayout root) {
      TextView provHint = new TextView(this.activity);
      provHint.setVisibility(View.GONE);
      provHint.setTextColor(this.col(color.muted));
      provHint.setTextSize(11.0F);
      provHint.setLineSpacing((float)this.dp(2), 1.0F);
      LinearLayout.LayoutParams phlp = new LinearLayout.LayoutParams(-1, -2);
      phlp.setMargins(0, this.dp(2), 0, this.dp(12));
      root.addView(provHint, phlp);
   }

   /** 列表主体：空态提示或可滚动的房间卡列表。 */
   private void fillRoomList(LinearLayout root, List<AppDatabase.GmRoom> rooms) {
      if (rooms.isEmpty()) {
         TextView empty = new TextView(this.activity);
         empty.setText(GmRoomListText.emptyList());
         empty.setTextColor(this.col(color.muted));
         empty.setTextSize(13.0F);
         empty.setLineSpacing((float)this.dp(3), 1.0F);
         root.addView(empty);
      } else {
         ScrollView sv = new ScrollView(this.activity);
         LinearLayout list = new LinearLayout(this.activity);
         list.setOrientation(1);
         sv.addView(list);
         root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1.0F));

         for (AppDatabase.GmRoom r : rooms) {
            addRoomCard(list, r);
         }
      }
   }

   private void addRoomCard(LinearLayout list, AppDatabase.GmRoom r) {
      int memberCount = this.db.listGmMembers(r.id).size();
      int msgCount = this.db.countGmSpeeches(r.id);
      LinearLayout card = new LinearLayout(this.activity);
      card.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(14));
      bg.setStroke(this.dp(1), this.col(color.border));
      card.setBackground(bg);
      card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(12));

      LinearLayout titleRow = new LinearLayout(this.activity);
      titleRow.setOrientation(0);
      titleRow.setGravity(16);
      TextView t = new TextView(this.activity);
      t.setText(r.title != null && !r.title.isEmpty() ? r.title : GmRoomListText.roomFallback());
      t.setTextColor(this.col(color.text));
      t.setTextSize(15.0F);
      t.setTypeface((Typeface)null, 1);
      t.setSingleLine(true);
      t.setEllipsize(android.text.TextUtils.TruncateAt.END);
      titleRow.addView(t, new LinearLayout.LayoutParams(0, -2, 1.0F));

      addAdminBadge(titleRow, r.id);
      addStatusTag(titleRow, r.id);
      card.addView(titleRow);

      TextView sub = new TextView(this.activity);
      int pendingQ = 0;
      try { pendingQ = this.db.countGmUnansweredQuestions(r.id); } catch (Exception ignored) { }
      long roomTok = 0L;
      try { roomTok = this.db.sumGmRoomTokens(r.id); } catch (Exception ignored) { }
      StringBuilder subSb = new StringBuilder();
      subSb.append(GmRoomListText.subMembers(memberCount))
           .append(GmRoomListText.subSeparator()).append(GmRoomListText.subMessages(msgCount));
      if (pendingQ > 0) {
         subSb.append(GmRoomListText.subSeparator()).append(GmRoomListText.subQuestions(pendingQ));
      }
      if (roomTok > 0L) {
         subSb.append(GmRoomListText.subSeparator()).append(GmRoomListText.subTokens(GmText.fmtTokens(roomTok)));
      }
      sub.setText(subSb.toString());
      sub.setTextColor(this.col(color.muted));
      sub.setTextSize(12.0F);
      sub.setPadding(0, this.dp(4), 0, 0);
      card.addView(sub);

      card.addView(buildButtonRow(r));
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, this.dp(8), 0, 0);
      list.addView(card, clp);
   }

   private void addAdminBadge(LinearLayout titleRow, long roomId) {
      int adminUnread = 0;
      try { adminUnread = this.db.countUnreadGmAdminMessages(roomId); } catch (Exception ignored) { }
      Map<Long, View> badges = this.h.cardAdminBadges();
      if (adminUnread <= 0) {
         badges.remove(roomId);
         return;
      }
      TextView badge = new TextView(this.activity);
      badge.setText(String.valueOf(adminUnread));
      badge.setTextColor(0xFFFFFFFF);
      badge.setTextSize(10.0F);
      badge.setTypeface((Typeface) null, 1);
      badge.setGravity(17);
      GradientDrawable bgbg = new GradientDrawable();
      bgbg.setColor(0xFFC93B3B);
      bgbg.setCornerRadius((float) this.dp(9));
      badge.setBackground(bgbg);
      badge.setMinWidth(this.dp(18));
      badge.setMinHeight(this.dp(18));
      badge.setPadding(this.dp(5), 0, this.dp(5), 0);
      LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, this.dp(18));
      blp.setMarginStart(this.dp(6));
      titleRow.addView(badge, blp);
      badges.put(roomId, badge);
   }

   private void addStatusTag(LinearLayout titleRow, long roomId) {
      int st = this.h.roomStatusOf(roomId);
      if (st == ST_NONE) return;
      TextView status = new TextView(this.activity);
      status.setTextSize(12.0F);
      status.setTypeface((Typeface)null, 1);
      status.setTextColor(st == ST_DELIVERED ? 0xFF3FB950
              : (st == ST_NEED_ANSWER ? 0xFFD98324 : this.col(color.accent)));
      LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(-2, -2);
      stLp.setMarginStart(this.dp(8));
      titleRow.addView(status, stLp);
      String stText;
      switch (st) {
         case ST_DELIVERED:      stText = GmRoomListText.statusDelivered(); break;
         case ST_NEED_ANSWER:    stText = GmRoomListText.statusNeedAnswer(); break;
         case ST_ALL_SUBMITTED:  stText = GmRoomListText.statusAllSubmitted(); break;
         default:                stText = GmRoomListText.statusDiscussing(); break;
      }
      if (st == ST_DELIVERED) {
         status.setText(stText);
      } else {
         this.h.startRoomTypewriter(status, stText);
      }
   }

   private LinearLayout buildButtonRow(AppDatabase.GmRoom r) {
      LinearLayout btnRow = new LinearLayout(this.activity);
      btnRow.setOrientation(0);
      btnRow.setGravity(8388613);
      LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(-1, -2);
      brLp.setMargins(0, this.dp(10), 0, 0);
      btnRow.setLayoutParams(brLp);
      final int cardBtnH = this.dp(28);

      int unreadCite = 0;
      try { unreadCite = this.db.countUnreadGmCitations(r.id); } catch (Exception ignored) { }
      Button cite = this.smallCardButton(GmRoomListText.citeButton(unreadCite),
              drawable.btn_ghost, unreadCite > 0 ? color.danger : color.accent, 11.0F);
      final long citeRoomId = r.id;
      cite.setOnClickListener((v) -> this.h.showCitationsDialog(citeRoomId));
      btnRow.addView(cite, new LinearLayout.LayoutParams(0, cardBtnH, 1.0F));

      int unreadFb = 0;
      try { unreadFb = this.db.countUnreadGmFeedback(r.id); } catch (Exception ignored) { }
      Button fb = this.smallCardButton(GmRoomListText.feedbackButton(unreadFb),
              drawable.btn_ghost, unreadFb > 0 ? color.danger : color.accent, 11.0F);
      final long fbRoomId = r.id;
      fb.setOnClickListener((v) -> this.h.showFeedbackInbox(fbRoomId));
      LinearLayout.LayoutParams fblp = new LinearLayout.LayoutParams(0, cardBtnH, 1.0F);
      fblp.setMarginStart(this.dp(5));
      btnRow.addView(fb, fblp);

      Button del = this.smallCardButton(GmShellText.deleteLabel(), drawable.btn_ghost, color.danger, 11.0F);
      del.setOnClickListener((v) -> this.h.confirmDeleteRoom(r));
      LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, cardBtnH, 1.0F);
      blp.setMarginStart(this.dp(5));
      btnRow.addView(del, blp);

      Button dup = this.smallCardButton(GmRoomListText.duplicateButton(), drawable.btn_ghost, color.accent, 11.0F);
      dup.setOnClickListener((v) -> this.h.promptDuplicateRoom(r));
      LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, cardBtnH, 1.0F);
      dlp.setMarginStart(this.dp(5));
      btnRow.addView(dup, dlp);

      Button open = this.smallCardButton(GmRoomListText.enterButton(), drawable.btn_primary, color.onAccent, 11.0F);
      open.setOnClickListener((v) -> this.h.openRoom(r.id));
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, cardBtnH, 1.0F);
      olp.setMarginStart(this.dp(5));
      btnRow.addView(open, olp);
      return btnRow;
   }

   private Button compactRowButton(String text, boolean primary, View.OnClickListener onClick) {
      Button b = new Button(this.activity);
      b.setText(text);
      b.setTextColor(this.col(primary ? color.onAccent : color.accent));
      b.setTextSize(13.0F);
      b.setAllCaps(false);
      b.setBackgroundResource(primary ? drawable.btn_primary : drawable.btn_secondary);
      b.setMinHeight(0);
      b.setMinimumHeight(0);
      b.setMinWidth(0);
      b.setMinimumWidth(0);
      b.setPadding(this.dp(6), this.dp(5), this.dp(6), this.dp(5));
      b.setSingleLine(true);
      b.setEllipsize(android.text.TextUtils.TruncateAt.END);
      if (onClick != null) b.setOnClickListener(onClick);
      return b;
   }

   private Button smallCardButton(String text, int bgRes, int textColorRes, float textSizeSp) {
      return this.kit.smallCardButton(text, bgRes, textColorRes, textSizeSp);
   }
}
