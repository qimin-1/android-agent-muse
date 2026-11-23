package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 角色反馈收件箱：按分类展示、支持一键复制。 */
final class GmFeedbackPanel {

   interface Host {
      void setPage(int page);
      FrameLayout renderTarget();
      void setHeaderButtons(boolean show);
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmFeedbackPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private String hhmm(long ts) { return kit.hhmm(ts); }
   private void showToast(String s) { kit.showToast(s); }
   private Button smallCardButton(String text, int bgRes, int textColorRes) {
      return kit.smallCardButton(text, bgRes, textColorRes);
   }

   void showFeedbackInbox(long roomId) {
      if (roomId <= 0L) return;

      this.h.setPage(6);
      AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
      this.h.setHeaderButtons(false);
      this.h.renderTarget().removeAllViews();
      LinearLayout root = buildFeedbackRoot();

      FeedbackHead head = addFeedbackBar(root, room, roomId);
      List<AppDatabase.GmFeedback> items = head.items;
      int unread = head.unread;

      addFeedbackHint(root);

      LinearLayout list = buildFeedbackList(root);

      addFeedbackEmptyState(list, items);

      addFeedbackCards(list, items);

      if (unread > 0) this.db.markGmFeedbackRead(roomId);
   }

   private static final class FeedbackHead {
      final List<AppDatabase.GmFeedback> items;
      final int unread;
      FeedbackHead(List<AppDatabase.GmFeedback> items, int unread) {
         this.items = items;
         this.unread = unread;
      }
   }

   private LinearLayout buildFeedbackRoot() {
      LinearLayout root = new LinearLayout(this.activity);
      root.setOrientation(1);
      this.h.renderTarget().addView(root, new FrameLayout.LayoutParams(-1, -1));
      return root;
   }

   private FeedbackHead addFeedbackBar(LinearLayout root, AppDatabase.GmRoom room, long roomId) {
      LinearLayout bar = new LinearLayout(this.activity);
      bar.setOrientation(0);
      bar.setGravity(16);
      bar.setPadding(this.dp(14), this.dp(10), this.dp(14), this.dp(4));
      TextView title = new TextView(this.activity);
      List<AppDatabase.GmFeedback> items = this.db.listGmFeedback(roomId);
      int unread = 0;
      for (AppDatabase.GmFeedback f : items) if ("unread".equals(f.status)) unread++;
      title.setText(GmFeedbackPanelText.title(room == null ? null : room.title, unread));
      title.setTextColor(this.col(color.text));
      title.setTextSize(15.0F);
      title.setTypeface((Typeface) null, 1);
      bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0F));
      root.addView(bar);
      return new FeedbackHead(items, unread);
   }

   private void addFeedbackHint(LinearLayout root) {
      TextView hint = new TextView(this.activity);
      hint.setVisibility(android.view.View.GONE);
      hint.setTextColor(this.col(color.muted));
      hint.setTextSize(11.0F);
      hint.setLineSpacing((float) this.dp(2), 1.0F);
      hint.setPadding(this.dp(14), 0, this.dp(14), this.dp(8));
      root.addView(hint);
   }

   private LinearLayout buildFeedbackList(LinearLayout root) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      list.setPadding(this.dp(14), 0, this.dp(14), this.dp(14));
      sv.addView(list);
      root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1.0F));
      return list;
   }

   private void addFeedbackEmptyState(LinearLayout list, List<AppDatabase.GmFeedback> items) {
      if (items.isEmpty()) {
         TextView empty = new TextView(this.activity);
         empty.setText(GmFeedbackPanelText.empty());
         empty.setTextColor(this.col(color.muted));
         empty.setTextSize(13.0F);
         empty.setLineSpacing((float) this.dp(3), 1.0F);
         list.addView(empty);
      }
   }

   private void addFeedbackCards(LinearLayout list, List<AppDatabase.GmFeedback> items) {
      for (AppDatabase.GmFeedback f : items) {
      addFeedbackCard(list, f);
      }
   }

   private void addFeedbackCard(LinearLayout list, AppDatabase.GmFeedback f) {
      LinearLayout card = buildFeedbackCardShell(f);
      String[] catText = addFeedbackHead(card, f);
      addFeedbackTitle(card, f);
      addFeedbackDetail(card, f);
      addFeedbackActions(card, f, catText);
         LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
         clp.setMargins(0, this.dp(8), 0, 0);
         list.addView(card, clp);
   }

   private LinearLayout buildFeedbackCardShell(AppDatabase.GmFeedback f) {
         LinearLayout card = new LinearLayout(this.activity);
         card.setOrientation(1);
         GradientDrawable bg = new GradientDrawable();
         bg.setColor(this.col(color.surface));
         bg.setCornerRadius((float) this.dp(14));

         boolean isUnread = "unread".equals(f.status);
         bg.setStroke(this.dp(1), this.col(isUnread ? color.accent : color.border));
         card.setBackground(bg);
         card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(12));
      return card;
   }

   private String[] addFeedbackHead(LinearLayout card, AppDatabase.GmFeedback f) {
         LinearLayout head = new LinearLayout(this.activity);
         head.setOrientation(0);
         head.setGravity(16);
         TextView tag = new TextView(this.activity);
         String[] catText = GroupChatRules.feedbackCategoryText(f.category);
         tag.setText(catText[0]);

         tag.setTextColor("bug".equals(f.category) ? this.col(color.danger) : this.col(color.accent));
         tag.setTextSize(10.0F);
         tag.setTypeface((Typeface) null, 1);
         GradientDrawable tbg = new GradientDrawable();
         tbg.setColor("bug".equals(f.category) ? 0x1AC93B3B : 0x1A2F6BE6);
         tbg.setCornerRadius((float) this.dp(6));
         tbg.setStroke(this.dp(1), this.col(color.border));
         tag.setBackground(tbg);
         tag.setPadding(this.dp(6), this.dp(2), this.dp(6), this.dp(2));
         head.addView(tag);
         TextView who = new TextView(this.activity);
         who.setText((f.avatar == null ? "" : f.avatar) + (f.author == null ? GmFeedbackPanelText.memberFallback() : f.author)
                 + " · " + this.hhmm(f.createdAt)
                 + (f.context != null && !f.context.isEmpty() ? " · " + f.context : ""));
         who.setTextColor(this.col(color.muted));
         who.setTextSize(11.0F);
         head.addView(who);
         card.addView(head);
      return catText;
   }

   private void addFeedbackTitle(LinearLayout card, AppDatabase.GmFeedback f) {
         TextView t = new TextView(this.activity);
         t.setText(f.title == null ? "" : f.title);
         t.setTextColor(this.col(color.text));
         t.setTextSize(14.0F);
         t.setTypeface((Typeface) null, 1);
         t.setPadding(0, this.dp(6), 0, 0);
         card.addView(t);
   }

   private void addFeedbackDetail(LinearLayout card, AppDatabase.GmFeedback f) {
         if (f.detail != null && !f.detail.trim().isEmpty()) {
            TextView d = new TextView(this.activity);
            d.setText(f.detail);
            d.setTextColor(this.col(color.text2));
            d.setTextSize(12.0F);
            d.setLineSpacing((float) this.dp(3), 1.0F);
            d.setPadding(0, this.dp(4), 0, 0);
            card.addView(d);
         }
   }

   private void addFeedbackActions(LinearLayout card, AppDatabase.GmFeedback f, String[] catText) {
         LinearLayout row = new LinearLayout(this.activity);
         row.setGravity(8388613);
         LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
         rlp.setMargins(0, this.dp(10), 0, 0);
         row.setLayoutParams(rlp);
         Button copy = this.smallCardButton(GmFeedbackPanelText.copyButton(), drawable.btn_ghost, color.accent);
         copy.setOnClickListener((v) -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    this.activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (cm != null) {
               String txt = "[" + (f.author == null ? GmFeedbackPanelText.memberFallback() : f.author) + " · " + catText[1] + "]\n"
                       + (f.title == null ? "" : f.title) + "\n\n" + (f.detail == null ? "" : f.detail);
               cm.setPrimaryClip(android.content.ClipData.newPlainText("feedback", txt));
               this.showToast(GmFeedbackPanelText.copied());
            }
         });
         row.addView(copy, new LinearLayout.LayoutParams(this.dp(64), this.dp(30)));
         card.addView(row);
   }
}
