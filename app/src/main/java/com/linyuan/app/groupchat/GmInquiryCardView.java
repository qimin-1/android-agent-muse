package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.data.AppDatabase;

/** 房间里的「待回复问题」卡片：进度统计与问答入口。 */
final class GmInquiryCardView {

   private final GmMessageCard c;

   private GmInquiryCardView(GmMessageCard c) {
      this.c = c;
   }

   static void append(GmMessageCard c, long roomId) {
      new GmInquiryCardView(c).append(roomId);
   }

   void append(long roomId) {
      try {
         final AppDatabase.GmInquiry q = c.db().latestGmInquiry(roomId);
         if (q == null || !"pending".equals(q.status)) {
            return;
         }

         int[] progress = inquiryProgress(q);
         LinearLayout card = buildInquiryCard(q, progress[0], progress[1], inquiryAskers(q));
         c.host().chatList().addView(card);
      } catch (Exception e) {
         android.util.Log.w("VC_GM", GmMessageText.inquiryLog(e.getMessage()));
      }
   }

   /** 问题总数与已填数。 */
   private int[] inquiryProgress(AppDatabase.GmInquiry q) {
      int total = 0;
      int filled = 0;
      if (q.items != null) {
         for (AppDatabase.GmInquiryItem it : q.items) {
            ++total;
            if (it.answer != null && !it.answer.trim().isEmpty()) {
               ++filled;
            }
         }
      }
      return new int[]{total, filled};
   }

   /** 提问者去重（中文顿号连接）。 */
   private String inquiryAskers(AppDatabase.GmInquiry q) {
      String who = "";
      if (q.items != null && !q.items.isEmpty() && q.items.get(0).asker != null) {
         java.util.LinkedHashSet<String> askers = new java.util.LinkedHashSet<>();
         for (AppDatabase.GmInquiryItem it : q.items) {
            if (it.asker != null && !it.asker.trim().isEmpty()) {
               askers.add(it.asker.trim());
            }
         }
         who = String.join("、", askers);
      }
      return who;
   }

   /** 待回复卡片：标题 + 统计正文 + 「问答」按钮行。 */
   private LinearLayout buildInquiryCard(AppDatabase.GmInquiry q, int total, int filled, String who) {
      LinearLayout card = new LinearLayout(c.activity());
      card.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(0x1A2F6BE6);
      bg.setCornerRadius((float) c.dp(14));
      bg.setStroke(c.dp(1), c.col(color.accent));
      card.setBackground(bg);
      card.setPadding(c.dp(14), c.dp(12), c.dp(14), c.dp(8));

      TextView title = new TextView(c.activity());
      title.setText(GmMessageText.inquiryTitle(q.title));
      title.setTextColor(c.col(color.accent));
      title.setTextSize(13.0F);
      title.setTypeface(null, Typeface.BOLD);
      card.addView(title);

      TextView body = new TextView(c.activity());
      body.setText(GmMessageText.inquiryBody(total, filled, who));
      body.setTextColor(c.col(color.text2));
      body.setTextSize(11.5F);
      body.setLineSpacing((float) c.dp(2), 1.0F);
      body.setPadding(0, c.dp(6), 0, 0);
      card.addView(body);
      card.addView(buildInquiryButtonRow(q));
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, c.dp(10), 0, 0);
      card.setLayoutParams(clp);
      return card;
   }

   /** 「问答」按钮行：点开草稿窗。 */
   private LinearLayout buildInquiryButtonRow(AppDatabase.GmInquiry q) {
      Button ask = c.primaryButton(GmMessageText.inquiryButton(), c.col(color.onAccent));
      ask.setTextSize(12.0F);
      ask.setPadding(c.dp(14), 0, c.dp(14), 0);
      ask.setMinWidth(0);
      ask.setMinimumWidth(0);
      ask.setMinHeight(0);
      ask.setMinimumHeight(0);
      LinearLayout row = new LinearLayout(c.activity());
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(android.view.Gravity.END);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, c.dp(32));
      rlp.setMargins(0, c.dp(10), 0, 0);
      row.addView(ask, rlp);
      ask.setOnClickListener((v) -> c.host().showInquiryDraft(q.id));
      return row;
   }
}