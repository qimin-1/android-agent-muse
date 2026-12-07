package com.linyuan.app.groupchat;

import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.data.AppDatabase;

/** 待回复卡里的「反问」区：历史记录、输入面板与发送接线。 */
final class GmInquiryClarifyView {

   private final GmInquiryPanel p;

   GmInquiryClarifyView(GmInquiryPanel p) {
      this.p = p;
   }

   TextView addHistory(LinearLayout box, AppDatabase.GmInquiryItem itemRef, String askerName) {
      final TextView historyView = new TextView(p.activity());
      historyView.setTextColor(p.col(color.muted));
      historyView.setTextSize(12.0F);
      historyView.setLineSpacing((float) p.dp(3), 1.15F);
      historyView.setPadding(p.dp(10), p.dp(8), p.dp(10), p.dp(8));
      GradientDrawable hbg = new GradientDrawable();
      hbg.setColor(p.col(color.surface));
      hbg.setCornerRadius((float) p.dp(10));
      historyView.setBackground(hbg);
      LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
      hlp.setMargins(0, p.dp(6), 0, 0);
      historyView.setVisibility(View.GONE);
      if (itemRef.clarifyLog != null && !itemRef.clarifyLog.trim().isEmpty()) {
         historyView.setText(this.formatLog(itemRef.clarifyLog, askerName));
         historyView.setVisibility(View.VISIBLE);
      }
      box.addView(historyView, hlp);
      return historyView;
   }

   void addAsk(LinearLayout box, AppDatabase.GmInquiry q, java.util.List<AppDatabase.GmInquiryItem> items,
               AppDatabase.GmInquiryItem itemRef, String askerName, String questionText,
               TextView historyView) {
      Button clarifyBtn = p.ghostButton(GmInquiryText.clarifyButton());
      clarifyBtn.setTextColor(p.col(color.accent));
      clarifyBtn.setTextSize(11.0F);
      LinearLayout.LayoutParams cblp2 = new LinearLayout.LayoutParams(-2, -2);
      cblp2.setMargins(0, p.dp(6), 0, 0);

      ClarifyAsk ask = buildPanel(box);

      wireToggle(clarifyBtn, ask);
      box.addView(clarifyBtn, cblp2);

      wireSend(ask, q, items, itemRef, askerName, questionText, historyView);
   }

   /** 反问面板的四个控件。 */
   private static final class ClarifyAsk {
      final LinearLayout panel;
      final EditText input;
      final TextView status;
      final Button send;

      ClarifyAsk(LinearLayout panel, EditText input, TextView status, Button send) {
         this.panel = panel;
         this.input = input;
         this.status = status;
         this.send = send;
      }
   }

   /** 反问面板：输入框 + 状态行 + 发送按钮（默认隐藏）。 */
   private ClarifyAsk buildPanel(LinearLayout box) {
      final LinearLayout askPanel = new LinearLayout(p.activity());
      askPanel.setOrientation(LinearLayout.VERTICAL);
      askPanel.setVisibility(View.GONE);
      final EditText askInput = new EditText(p.activity());
      askInput.setHint(GmInquiryText.clarifyHint());
      askInput.setTextColor(p.col(color.text));
      askInput.setHintTextColor(p.col(color.muted));
      askInput.setTextSize(13.0F);
      askInput.setMinLines(2);
      askInput.setGravity(android.view.Gravity.TOP);
      askInput.setBackgroundResource(drawable.input_bar);
      askInput.setPadding(p.dp(12), p.dp(10), p.dp(12), p.dp(10));
      askPanel.addView(askInput, new LinearLayout.LayoutParams(-1, -2));
      final TextView askStatus = new TextView(p.activity());
      askStatus.setTextColor(p.col(color.accent));
      askStatus.setTextSize(11.0F);
      askStatus.setPadding(0, p.dp(6), 0, 0);
      askStatus.setVisibility(View.GONE);
      askPanel.addView(askStatus, new LinearLayout.LayoutParams(-1, -2));
      final Button sendAsk = p.primaryButton(GmInquiryText.clarifySend(), p.col(color.onAccent));
      sendAsk.setTextSize(12.0F);
      LinearLayout.LayoutParams salp = new LinearLayout.LayoutParams(-2, -2);
      salp.topMargin = p.dp(8);
      salp.gravity = 5;
      askPanel.addView(sendAsk, salp);
      LinearLayout.LayoutParams palp = new LinearLayout.LayoutParams(-1, -2);
      palp.setMargins(0, p.dp(6), 0, 0);
      box.addView(askPanel, palp);
      return new ClarifyAsk(askPanel, askInput, askStatus, sendAsk);
   }

   /** 「看不懂 / 反问」按钮：展开或收起面板，展开时聚焦输入框。 */
   private void wireToggle(Button clarifyBtn, final ClarifyAsk ask) {
      clarifyBtn.setOnClickListener((v) -> {
         boolean show = ask.panel.getVisibility() != View.VISIBLE;
         ask.panel.setVisibility(show ? View.VISIBLE : View.GONE);
         if (show) {
            ask.input.requestFocus();
         }
      });
   }

   /** 发送反问：校验空输入、禁用控件、调 runClarification，回填 clarifyLog 与历史区。 */
   private void wireSend(final ClarifyAsk clarify, AppDatabase.GmInquiry q,
                         java.util.List<AppDatabase.GmInquiryItem> items,
                         AppDatabase.GmInquiryItem itemRef, String askerName,
                         String questionText, TextView historyView) {
      clarify.send.setOnClickListener((v) -> {
         final String ask = clarify.input.getText().toString().trim();
         if (ask.isEmpty()) {
            p.showToast(GmInquiryText.emptyAskToast());
            return;
         }
         clarify.send.setEnabled(false);
         clarify.input.setEnabled(false);
         clarify.status.setText(GmInquiryText.clarifyPending(askerName));
         clarify.status.setVisibility(View.VISIBLE);
         final String prior = itemRef.clarifyLog == null ? "" : itemRef.clarifyLog;
         p.host().runClarification(q.roomId, askerName, questionText, prior, ask, (reply, err) -> {
            clarify.send.setEnabled(true);
            clarify.input.setEnabled(true);
            if (err != null) {
               clarify.status.setText(GmInquiryText.clarifyFailed(err));
               return;
            }
            clarify.status.setVisibility(View.GONE);
            clarify.input.setText("");

            itemRef.clarifyLog = GmInquiryText.appendClarifyExchange(itemRef.clarifyLog, ask, reply);
            try {
               AppDatabase.GmInquiry now = p.db().getGmInquiry(q.id);
               String st = (now != null && now.status != null) ? now.status : "pending";
               p.db().updateGmInquiryAnswers(q.id, items, st);
            } catch (Exception ignored) {
            }
            historyView.setText(this.formatLog(itemRef.clarifyLog, askerName));
            historyView.setVisibility(View.VISIBLE);
         });
      });
   }

   private String formatLog(String log, String asker) {
      return GmInquiryText.formatClarifyLog(log, asker);
   }
}