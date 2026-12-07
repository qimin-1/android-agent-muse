package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.ai.HttpErrorRules;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 房间里的「角色回复失败」卡片：原因摘要、冷却提示与重试入口。 */
final class GmFailureCardView {

   private final GmMessageCard c;

   private GmFailureCardView(GmMessageCard c) {
      this.c = c;
   }

   static void append(GmMessageCard c, long roomId) {
      new GmFailureCardView(c).append(roomId);
   }

   void append(long roomId) {
      try {
         final String failedName = c.host().pendingFailureRoleName(roomId);
         if (failedName == null) {
            return;
         }

         String rawReason = this.scanFailureReason(roomId);

         int cdSec = HttpErrorRules.parseCooldownSeconds(rawReason);

         String reason = this.cleanFailureReason(rawReason, failedName);

         LinearLayout card = this.buildFailureCard(roomId, failedName, reason, cdSec);

         LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
         clp.setMargins(0, c.dp(10), 0, c.dp(6));
         card.setLayoutParams(clp);
         c.host().chatList().addView(card);
      } catch (Exception e) {
         android.util.Log.w("VC_GM", GmMessageText.failureLog(e.getMessage()));
      }
   }

   private String scanFailureReason(long roomId) {
      String reason = "";
      try {
         List<AppDatabase.GmMessage> msgs = c.db().listGmMessages(roomId, 200);
         for (int i = msgs.size() - 1; i >= 0; --i) {
            AppDatabase.GmMessage m = msgs.get(i);
            if (!"system".equals(m.kind == null ? "" : m.kind)) {
               break;
            }
            String content = m.content == null ? "" : m.content;
            if (content.contains(GmMessageText.failureMarker())) {
               reason = content;
               break;
            }
         }
      } catch (Exception ignored) {
      }
      return reason;
   }

   private String cleanFailureReason(String reason, String failedName) {
      reason = c.host().stripCooldownMarker(reason);
      reason = reason.replaceFirst("^\\s*(?:\u26a0\ufe0f|\u26a0|\\s)+", "").trim();
      String prefix = GmMessageText.failurePrefixColon(failedName);
      if (reason.startsWith(prefix)) {
         reason = reason.substring(prefix.length()).trim();
      }
      String prefix2 = GmMessageText.failurePrefixAscii(failedName);
      if (reason.startsWith(prefix2)) {
         reason = reason.substring(prefix2.length()).trim();
      }
      if (reason.length() > 300) {
         reason = reason.substring(0, 300) + GmMessageText.ellipsis();
      }
      return reason;
   }

   private LinearLayout buildFailureCard(long roomId, String failedName, String reason, int cdSec) {
      LinearLayout card = new LinearLayout(c.activity());
      card.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(0x14FF5252);
      bg.setCornerRadius((float) c.dp(14));
      bg.setStroke(c.dp(1), c.col(color.danger));
      card.setBackground(bg);
      card.setPadding(c.dp(14), c.dp(12), c.dp(14), c.dp(8));

      this.addFailureTitle(card, failedName);
      this.addFailureBody(card, reason);
      this.addFailureHint(card, failedName, cdSec);
      this.addFailureRetry(card, roomId);
      return card;
   }

   private void addFailureTitle(LinearLayout card, String failedName) {
      TextView title = new TextView(c.activity());
      title.setText(GmMessageText.failureTitle(failedName));
      title.setTextColor(c.col(color.danger));
      title.setTextSize(13.0F);
      title.setTypeface(null, Typeface.BOLD);
      card.addView(title);
   }

   private void addFailureBody(LinearLayout card, String reason) {
      TextView body = new TextView(c.activity());
      body.setText(reason.isEmpty() ? GmMessageText.failureBodyEmpty() : reason);
      body.setTextColor(c.col(color.text2));
      body.setTextSize(11.5F);
      body.setLineSpacing((float) c.dp(2), 1.0F);
      body.setPadding(0, c.dp(6), 0, 0);
      card.addView(body);
   }

   private void addFailureHint(LinearLayout card, String failedName, int cdSec) {
      TextView hint = new TextView(c.activity());

      String hintText = GmMessageText.retryHint(failedName);
      if (cdSec > 0) {
         hintText = GmMessageText.retryHintCooldown(c.host().fmtDuration(cdSec), failedName);
      }
      hint.setText(hintText);
      hint.setTextColor(c.col(color.muted));
      hint.setTextSize(10.5F);
      hint.setPadding(0, c.dp(6), 0, 0);
      card.addView(hint);
   }

   private void addFailureRetry(LinearLayout card, long roomId) {
      Button retry = c.primaryButton(GmMessageText.retryButton(), c.col(color.onAccent));
      retry.setTextSize(12.0F);
      retry.setPadding(c.dp(14), 0, c.dp(14), 0);
      retry.setMinWidth(0);
      retry.setMinimumWidth(0);
      retry.setMinHeight(0);
      retry.setMinimumHeight(0);
      LinearLayout row = new LinearLayout(c.activity());
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(android.view.Gravity.END);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, c.dp(32));
      rlp.setMargins(0, c.dp(10), 0, 0);
      row.addView(retry, rlp);
      card.addView(row);

      retry.setOnClickListener((v) -> c.host().onRetryButtonClick(roomId));
   }
}