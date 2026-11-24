package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.data.AppDatabase;

/**
 * 图片没送进模型时的「重试视觉」卡片（L-010 从 GmMessageCard 外提）。
 */
final class GmVisionRetryCardView {

   private GmVisionRetryCardView() { }

      static void append(GmMessageCard c, long roomId) {
      try {
         final AppDatabase.GmMessage target = c.host().findPendingVisionMessage(roomId);
         if (target == null) return;

         int imgCount = 0;
         for (String line : (target.content == null ? "" : target.content).split("\n")) {
            if (line.trim().startsWith("@@IMG:")) ++imgCount;
         }
         if (imgCount == 0) return;

         LinearLayout card = new LinearLayout(c.activity());
         card.setOrientation(1);
         GradientDrawable bg = new GradientDrawable();
         bg.setColor(0x14FF9800);
         bg.setCornerRadius((float) c.dp(14));
         bg.setStroke(c.dp(1), 0xFFFF9800);
         card.setBackground(bg);
         card.setPadding(c.dp(14), c.dp(12), c.dp(14), c.dp(8));

         TextView title = new TextView(c.activity());
         title.setText(GmMessageText.visionTitle(imgCount));
         title.setTextColor(0xFFFF9800);
         title.setTextSize(13.0F);
         title.setTypeface((Typeface) null, 1);
         card.addView(title);

         TextView body = new TextView(c.activity());
          body.setText(GmMessageText.visionBody());
         body.setTextColor(c.col(color.text2));
         body.setTextSize(11.5F);
         body.setLineSpacing((float) c.dp(2), 1.0F);
         body.setPadding(0, c.dp(6), 0, 0);
         card.addView(body);

         Button retry = c.primaryButton(GmMessageText.visionRetry(), c.col(color.onAccent));
         retry.setTextSize(12.0F);
         retry.setPadding(c.dp(14), 0, c.dp(14), 0);
         retry.setMinWidth(0);
         retry.setMinimumWidth(0);
         retry.setMinHeight(0);
         retry.setMinimumHeight(0);
         LinearLayout row = new LinearLayout(c.activity());
         row.setOrientation(0);
         row.setGravity(8388613);
         LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, c.dp(32));
         rlp.setMargins(0, c.dp(10), 0, 0);
         row.addView(retry, rlp);
         card.addView(row);

         retry.setOnClickListener((v) -> c.host().retryVisionForMessage(roomId, target.id));
         c.host().chatList().addView(card);
      } catch (Exception ignored) { }
   }
}
