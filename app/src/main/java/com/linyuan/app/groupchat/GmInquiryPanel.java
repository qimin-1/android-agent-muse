package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;

/** 「需要你确认的问题」草稿窗：逐题作答、可反问、可稍后再填。 */
final class GmInquiryPanel {

   interface Host {
      void runClarification(long roomId, String asker, String question, String priorLog, String ask,
                            java.util.function.BiConsumer<String, String> onDone);
      void resumeAfterInquiry(long roomId);
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmInquiryPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private void showToast(String s) { kit.showToast(s); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }

   void showInquiryDraft(long inquiryId) {
      final AppDatabase.GmInquiry q = this.db.getGmInquiry(inquiryId);
      if (q == null) return;
      LinearLayout root = buildInquiryDraftRoot(q);
      final java.util.List<android.widget.EditText> answerInputs = new java.util.ArrayList<>();
      final java.util.List<AppDatabase.GmInquiryItem> items = q.items;
      android.widget.ScrollView sv = new android.widget.ScrollView(this.activity);
      sv.setVerticalScrollBarEnabled(true);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      for (int i = 0; i < items.size(); i++) {
         AppDatabase.GmInquiryItem it = items.get(i);
         LinearLayout box = buildInquiryQuestionBox(it, i, items);
         android.widget.EditText ans = new android.widget.EditText(this.activity);
         addInquiryOptionChips(box, it, ans);
         addInquiryAnswerField(box, it, i, ans, answerInputs);
         final int ansIdx = i;
         wireInquiryAnswerWatcher(ans, q, items, ansIdx);
         list.addView(box);
         final String askerName = it.asker;
         final String questionText = it.question;
         final AppDatabase.GmInquiryItem itemRef = it;
         TextView historyView = addInquiryClarifyHistory(box, itemRef, askerName);
         addInquiryClarifyAsk(box, q, items, itemRef, askerName, questionText, historyView);
      }
      sv.addView(list);
      LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      root.addView(sv, svlp);
      final android.app.Dialog dlg = new android.app.Dialog(this.activity);
      wireInquiryDismiss(dlg, q, items, answerInputs, sv);
      LinearLayout btnRow = new LinearLayout(this.activity);
      btnRow.setOrientation(0);
      btnRow.setGravity(android.view.Gravity.END);
      LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(-1, -2);
      brlp.setMargins(0, this.dp(10), 0, 0);
      addInquiryLaterButton(btnRow, dlg, q, items, answerInputs);
      addInquirySaveButton(btnRow, dlg, q, items, answerInputs);
      root.addView(btnRow, brlp);
      applyInquiryDraftWindow(dlg, root);
      dlg.show();
      restoreInquiryScroll(sv, q);
   }

   private LinearLayout buildInquiryDraftRoot(AppDatabase.GmInquiry q) {
      LinearLayout root = new LinearLayout(this.activity);
      root.setOrientation(1);

      GradientDrawable rootBg = new GradientDrawable();
      rootBg.setColor(this.col(color.surface));
      rootBg.setCornerRadius((float)this.dp(20));
      rootBg.setStroke(this.dp(1), this.col(color.border));
      root.setBackground(rootBg);

      root.setClipToPadding(false);
      root.setPadding(this.dp(16), this.dp(18), this.dp(16), this.dp(14));

      TextView title = new TextView(this.activity);
      title.setText("\u2753 " + (q.title == null ? GmDiscussionText.inquiryFallbackTitle() : q.title));
      title.setTextColor(this.col(color.text));
      title.setTextSize(16.0F);
      title.setTypeface((Typeface)null, 1);
      root.addView(title);
      TextView hint = new TextView(this.activity);
      hint.setText("请在每条问题下方填写你的回答，填完点右下角「\u2713 保存并继续」。");
      hint.setTextColor(this.col(color.muted));
      hint.setTextSize(11.0F);
      hint.setPadding(0, this.dp(6), 0, this.dp(10));
      root.addView(hint);
      return root;
   }

   private LinearLayout buildInquiryQuestionBox(AppDatabase.GmInquiryItem it, int i, java.util.List<AppDatabase.GmInquiryItem> items) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surfaceInput));
      bg.setCornerRadius((float)this.dp(12));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
      LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
      blp.setMargins(0, this.dp(8), 0, 0);
      box.setLayoutParams(blp);

      TextView who = new TextView(this.activity);

      String prevAsker = i > 0 ? items.get(i - 1).asker : null;
      boolean sameAsker = prevAsker != null && prevAsker.equals(it.asker);
      who.setText(sameAsker
              ? ("Q" + (i + 1))
              : ("Q" + (i + 1) + " · " + (it.asker == null ? "成员" : it.asker)));
      who.setTextColor(this.col(color.accent));
      who.setTextSize(12.0F);
      who.setTypeface((Typeface)null, 1);
      box.addView(who);
      TextView qt = new TextView(this.activity);
      qt.setText(it.question == null ? "" : it.question);
      qt.setTextColor(this.col(color.text));
      qt.setTextSize(13.0F);
      qt.setLineSpacing((float)this.dp(3), 1.2F);
      qt.setPadding(0, this.dp(4), 0, this.dp(8));
      box.addView(qt);
      return box;
   }

   private void addInquiryOptionChips(LinearLayout box, AppDatabase.GmInquiryItem it, android.widget.EditText ans) {
      if (it.hasOptions()) {
         TextView optHint = buildOptionHint(it);
         box.addView(optHint);
         final boolean multi = it.multi;
         final java.util.LinkedHashSet<String> picked = preselectOptions(it);
         final java.util.List<TextView> chips = new java.util.ArrayList<>();

         for (int oi = 0; oi < it.options.size(); oi++) {
            final String optText = it.options.get(oi);
            final TextView chip = buildOptionChip(optText, oi, picked.contains(optText));
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, -2);
            olp.setMargins(0, 0, 0, this.dp(5));
            chip.setOnClickListener((v) -> {
               toggleOptionPick(picked, optText, multi);
               refreshOptionChips(chips, picked, it, ans);
            });
            chips.add(chip);
            box.addView(chip, olp);
         }
      }
   }

   /** 选项提示：「可多选」/「单选」。 */
   private TextView buildOptionHint(AppDatabase.GmInquiryItem it) {
      TextView optHint = new TextView(this.activity);
      optHint.setText(it.multi
              ? "可多选"
              : "单选");
      optHint.setTextColor(this.col(color.muted));
      optHint.setTextSize(10.0F);
      optHint.setPadding(0, 0, 0, this.dp(4));
      return optHint;
   }

   /** 从已有答案里回填已选中的选项。 */
   private java.util.LinkedHashSet<String> preselectOptions(AppDatabase.GmInquiryItem it) {
      final java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<>();

      if (it.answer != null && !it.answer.trim().isEmpty()) {
         for (String seg : it.answer.split("；|;")) {
            String s = seg == null ? "" : seg.trim();
            if (!s.isEmpty() && it.options.contains(s)) picked.add(s);
         }
      }
      return picked;
   }

   /** 单个选项 chip：字母序号 + 文案 + 选中态配色。 */
   private TextView buildOptionChip(String optText, int oi, boolean preOn) {
      final TextView chip = new TextView(this.activity);
      chip.setText((char)('A' + oi) + "、" + optText);
      chip.setTextColor(this.col(color.text));
      chip.setTextSize(12.0F);
      chip.setClickable(true);
      chip.setPadding(this.dp(10), this.dp(8), this.dp(10), this.dp(8));
      GradientDrawable obg = new GradientDrawable();
      obg.setColor(this.col(preOn ? color.accent : color.surface));
      obg.setCornerRadius((float)this.dp(10));
      obg.setStroke(this.dp(1), this.col(preOn ? color.accent : color.border));
      chip.setBackground(obg);
      if (preOn) chip.setTextColor(this.col(color.onAccent));
      return chip;
   }

   /** 点一下：已选则取消；单选则先清空再加。 */
   private void toggleOptionPick(java.util.Set<String> picked, String optText, boolean multi) {
      if (picked.contains(optText)) {
         picked.remove(optText);
      } else {
         if (!multi) picked.clear();
         picked.add(optText);
      }
   }

   /** 重刷所有 chip 的配色，并把已选项写回输入框（光标放末尾）。 */
   private void refreshOptionChips(java.util.List<TextView> chips, java.util.Set<String> picked,
                                   AppDatabase.GmInquiryItem it, android.widget.EditText ans) {
      for (int k = 0; k < chips.size(); k++) {
         TextView cv = chips.get(k);
         boolean on = picked.contains(it.options.get(k));
         GradientDrawable g = new GradientDrawable();
         g.setColor(on ? this.col(color.accent) : this.col(color.surface));
         g.setCornerRadius((float)this.dp(10));
         g.setStroke(this.dp(1), on ? this.col(color.accent) : this.col(color.border));
         cv.setBackground(g);
         cv.setTextColor(on ? this.col(color.onAccent) : this.col(color.text));
      }

      ans.setText(String.join("；", picked));
      ans.setSelection(ans.getText().length());
   }

   private void addInquiryAnswerField(LinearLayout box, AppDatabase.GmInquiryItem it, int i, android.widget.EditText ans, java.util.List<android.widget.EditText> answerInputs) {
      ans.setHint(it.hasOptions()
              ? "不选上面的也行，直接在这里写你的答案…"
              : ("在这里回答 Q" + (i + 1) + " 的问题…"));
      ans.setText(it.answer == null ? "" : it.answer);
      ans.setTextColor(this.col(color.text));
      ans.setHintTextColor(this.col(color.muted));
      ans.setTextSize(13.0F);
      ans.setBackgroundResource(drawable.input_bar);
      ans.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
      ans.setMinLines(2);
      ans.setMaxLines(6);
      ans.setGravity(android.view.Gravity.START | android.view.Gravity.TOP);
      ans.setInputType(android.text.InputType.TYPE_CLASS_TEXT
              | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
      box.addView(ans);
      answerInputs.add(ans);
   }

   private void wireInquiryAnswerWatcher(android.widget.EditText ans, AppDatabase.GmInquiry q, java.util.List<AppDatabase.GmInquiryItem> items, int ansIdx) {
      ans.addTextChangedListener(new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
         public void onTextChanged(CharSequence s, int a, int b, int c) {}
         public void afterTextChanged(Editable s) {
            try {
               items.get(ansIdx).answer = s == null ? "" : s.toString();
               GmInquiryPanel.this.db.updateGmInquiryAnswers(q.id, items, "pending");
            } catch (Exception ignored) {}
         }
      });
   }

   private TextView addInquiryClarifyHistory(LinearLayout box, AppDatabase.GmInquiryItem itemRef, String askerName) {
      final TextView historyView = new TextView(this.activity);
      historyView.setTextColor(this.col(color.muted));
      historyView.setTextSize(12.0F);
      historyView.setLineSpacing((float)this.dp(3), 1.15F);
      historyView.setPadding(this.dp(10), this.dp(8), this.dp(10), this.dp(8));
      GradientDrawable hbg = new GradientDrawable();
      hbg.setColor(this.col(color.surface));
      hbg.setCornerRadius((float)this.dp(10));
      historyView.setBackground(hbg);
      LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
      hlp.setMargins(0, this.dp(6), 0, 0);
      historyView.setVisibility(8);
      if (itemRef.clarifyLog != null && !itemRef.clarifyLog.trim().isEmpty()) {
         historyView.setText(this.formatClarifyLog(itemRef.clarifyLog, askerName));
         historyView.setVisibility(0);
      }
      box.addView(historyView, hlp);
      return historyView;
   }

   private void addInquiryClarifyAsk(LinearLayout box, AppDatabase.GmInquiry q, java.util.List<AppDatabase.GmInquiryItem> items, AppDatabase.GmInquiryItem itemRef, String askerName, String questionText, TextView historyView) {
      Button clarifyBtn = this.ghostButton("\u2753 \u770b\u4e0d\u61c2 / \u53cd\u95ee");
      clarifyBtn.setTextColor(this.col(color.accent));
      clarifyBtn.setTextSize(11.0F);
      LinearLayout.LayoutParams cblp2 = new LinearLayout.LayoutParams(-2, -2);
      cblp2.setMargins(0, this.dp(6), 0, 0);

      ClarifyAsk ask = buildClarifyAskPanel(box);

      wireClarifyToggle(clarifyBtn, ask);
      box.addView(clarifyBtn, cblp2);

      wireClarifySend(ask, q, items, itemRef, askerName, questionText, historyView);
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
   private ClarifyAsk buildClarifyAskPanel(LinearLayout box) {
      final LinearLayout askPanel = new LinearLayout(this.activity);
      askPanel.setOrientation(1);
      askPanel.setVisibility(8);
      final EditText askInput = new EditText(this.activity);
      askInput.setHint("写下你看不懂的地方 / 你的反问…");
      askInput.setTextColor(this.col(color.text));
      askInput.setHintTextColor(this.col(color.muted));
      askInput.setTextSize(13.0F);
      askInput.setMinLines(2);
      askInput.setGravity(android.view.Gravity.TOP);
      askInput.setBackgroundResource(drawable.input_bar);
      askInput.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
      askPanel.addView(askInput, new LinearLayout.LayoutParams(-1, -2));
      final TextView askStatus = new TextView(this.activity);
      askStatus.setTextColor(this.col(color.accent));
      askStatus.setTextSize(11.0F);
      askStatus.setPadding(0, this.dp(6), 0, 0);
      askStatus.setVisibility(8);
      askPanel.addView(askStatus, new LinearLayout.LayoutParams(-1, -2));
      final Button sendAsk = this.primaryButton("\u27a4 \u53d1\u9001\u53cd\u95ee", this.col(color.onAccent));
      sendAsk.setTextSize(12.0F);
      LinearLayout.LayoutParams salp = new LinearLayout.LayoutParams(-2, -2);
      salp.topMargin = this.dp(8);
      salp.gravity = 5;
      askPanel.addView(sendAsk, salp);
      LinearLayout.LayoutParams palp = new LinearLayout.LayoutParams(-1, -2);
      palp.setMargins(0, this.dp(6), 0, 0);
      box.addView(askPanel, palp);
      return new ClarifyAsk(askPanel, askInput, askStatus, sendAsk);
   }

   /** 「看不懂 / 反问」按钮：展开或收起面板，展开时聚焦输入框。 */
   private void wireClarifyToggle(Button clarifyBtn, final ClarifyAsk ask) {
      clarifyBtn.setOnClickListener((v) -> {
         boolean show = ask.panel.getVisibility() != 0;
         ask.panel.setVisibility(show ? 0 : 8);
         if (show) ask.input.requestFocus();
      });
   }

   /** 发送反问：校验空输入、禁用控件、调 runClarification，回填 clarifyLog 与历史区。 */
   private void wireClarifySend(final ClarifyAsk clarify, AppDatabase.GmInquiry q,
                                java.util.List<AppDatabase.GmInquiryItem> items,
                                AppDatabase.GmInquiryItem itemRef, String askerName,
                                String questionText, TextView historyView) {
      clarify.send.setOnClickListener((v) -> {
         final String ask = clarify.input.getText().toString().trim();
         if (ask.isEmpty()) { this.showToast("先写点什么再发"); return; }
         clarify.send.setEnabled(false);
         clarify.input.setEnabled(false);
         clarify.status.setText("\u23f3 \u6b63\u5728\u8bf7 " + (askerName == null ? "\u5bf9\u65b9" : askerName) + " \u89e3\u91ca\u2026");
         clarify.status.setVisibility(0);
         final String prior = itemRef.clarifyLog == null ? "" : itemRef.clarifyLog;
         this.h.runClarification(q.roomId, askerName, questionText, prior, ask, (reply, err) -> {
            clarify.send.setEnabled(true);
            clarify.input.setEnabled(true);
            if (err != null) {
               clarify.status.setText("\u274c \u53cd\u95ee\u5931\u8d25\uff1a" + err);
               return;
            }
            clarify.status.setVisibility(8);
            clarify.input.setText("");

            itemRef.clarifyLog = (itemRef.clarifyLog == null ? "" : itemRef.clarifyLog)
                    + "[反问]" + ask + "\n[回应]" + reply + "\n\n";
            try {
               AppDatabase.GmInquiry now = this.db.getGmInquiry(q.id);
               String st = (now != null && now.status != null) ? now.status : "pending";
               this.db.updateGmInquiryAnswers(q.id, items, st);
            } catch (Exception ignored) { }
            historyView.setText(this.formatClarifyLog(itemRef.clarifyLog, askerName));
            historyView.setVisibility(0);
         });
      });
   }

   private void wireInquiryDismiss(android.app.Dialog dlg, AppDatabase.GmInquiry q, java.util.List<AppDatabase.GmInquiryItem> items, java.util.List<android.widget.EditText> answerInputs, ScrollView sv) {
      dlg.setOnDismissListener((d) -> {

         try { this.inquiryScrollY.put(q.id, sv.getScrollY()); } catch (Exception ignored) {}
         try {
            for (int i = 0; i < items.size() && i < answerInputs.size(); i++) {
               items.get(i).answer = answerInputs.get(i).getText().toString();
            }
            AppDatabase.GmInquiry now = this.db.getGmInquiry(q.id);
            String st = (now != null && now.status != null) ? now.status : "pending";
            this.db.updateGmInquiryAnswers(q.id, items, st);
         } catch (Exception ignored) {}
      });
   }

   private void addInquiryLaterButton(LinearLayout btnRow, android.app.Dialog dlg, AppDatabase.GmInquiry q, java.util.List<AppDatabase.GmInquiryItem> items, java.util.List<android.widget.EditText> answerInputs) {
      Button later = this.ghostButton("稍后再说");
      later.setOnClickListener((v) -> {

         List<AppDatabase.GmInquiryItem> save = new java.util.ArrayList<>();
         for (int i = 0; i < items.size(); i++) {
            AppDatabase.GmInquiryItem x = items.get(i);
            x.answer = answerInputs.get(i).getText().toString().trim();
            save.add(x);
         }
         this.db.updateGmInquiryAnswers(q.id, save, "pending");
         dlg.dismiss();
      });
      btnRow.addView(later);
   }

   private void addInquirySaveButton(LinearLayout btnRow, android.app.Dialog dlg, AppDatabase.GmInquiry q, java.util.List<AppDatabase.GmInquiryItem> items, java.util.List<android.widget.EditText> answerInputs) {
      Button saveGo = this.primaryButton("\u2713 保存并继续", this.col(color.onAccent));
      LinearLayout.LayoutParams sglp = new LinearLayout.LayoutParams(-2, -2);
      sglp.setMarginStart(this.dp(8));
      saveGo.setOnClickListener((v) -> {
         List<AppDatabase.GmInquiryItem> save = new java.util.ArrayList<>();
         int answered = collectAnswers(items, answerInputs, save);
         if (answered == 0) {
            this.db.updateGmInquiryAnswers(q.id, save, "pending");
            this.showToast("还没有填写任何回答");
            return;
         }
         this.db.updateGmInquiryAnswers(q.id, save, "answered");

         this.db.markGmQuestionsAnswered(q.roomId);

         archiveAnswered(q, save);
         dlg.dismiss();

         int[] skipped = new int[1];
         String transcript = buildReplyTranscript(save, skipped);
         this.db.insertGmMessage(q.roomId, 0L, "我", "\ud83d\ude4b", transcript, false, "chat", 0);
         this.showToast(skipped[0] > 0
                 ? ("已提交 " + answered + " 条回答，" + skipped[0] + " 条跳过，讨论继续")
                 : ("已提交 " + answered + " 条回答，讨论继续"));
         this.h.resumeAfterInquiry(q.roomId);
      });
      btnRow.addView(saveGo, sglp);
   }

   /** 把输入框里的答案抄回 items 并统计已答数。 */
   private int collectAnswers(java.util.List<AppDatabase.GmInquiryItem> items,
                              java.util.List<android.widget.EditText> answerInputs,
                              List<AppDatabase.GmInquiryItem> save) {
         int answered = 0;
         for (int i = 0; i < items.size(); i++) {
            AppDatabase.GmInquiryItem x = items.get(i);
            x.answer = answerInputs.get(i).getText().toString().trim();
            if (!x.answer.isEmpty()) answered++;
            save.add(x);
         }
      return answered;
   }

   /** 把已答的问答归档进用户信息库（标题/目标缺失时回退房间需求文本）。 */
   private void archiveAnswered(AppDatabase.GmInquiry q, List<AppDatabase.GmInquiryItem> save) {
         try {
            String roomTitle = null, roomGoal = null;
            AppDatabase.GmRoom r0 = this.db.getGmRoom(q.roomId);
            if (r0 != null) { roomTitle = r0.title; roomGoal = r0.goalText; }

            if (roomGoal == null || roomGoal.trim().isEmpty()) {
               roomGoal = this.db.demandTextOfRoom(q.roomId);
            }
            for (AppDatabase.GmInquiryItem x : save) {
               if (x == null || x.question == null || x.question.trim().isEmpty()) continue;
               if (x.answer == null || x.answer.trim().isEmpty()) continue;
               this.db.insertGmQaArchive(q.roomId, roomTitle, roomGoal, x.asker,
                       x.question.trim(), x.options, x.answer, System.currentTimeMillis());
            }
         } catch (Exception e) {
            android.util.Log.w("VC_GM", "归档用户信息库失败: " + e.getMessage());
         }
   }

   /** 拼提交回执：逐题列出问答，跳过的题写明原因；skipped[0] 带回跳过数。 */
   private String buildReplyTranscript(List<AppDatabase.GmInquiryItem> save, int[] skipped) {
      StringBuilder sb = new StringBuilder("【我对提问的回复】");
      int skippedCount = 0;
      for (int i = 0; i < save.size(); i++) {
         AppDatabase.GmInquiryItem x = save.get(i);
         if (x.answer == null || x.answer.isEmpty()) {
            ++skippedCount;
            sb.append("\n\nQ").append(i + 1).append("（").append(x.asker).append("提问：")
              .append(x.question).append("）\n")
              .append("（这题我暂时跳过，没有回答。如果它很关键，可以在后面的讨论里再提一次。）");
            continue;
         }
         sb.append("\n\nQ").append(i + 1).append("（").append(x.asker).append("提问：")
           .append(x.question).append("）\n我的回答：").append(x.answer);
      }
      return sb.toString();
   }

   private void applyInquiryDraftWindow(android.app.Dialog dlg, LinearLayout root) {
      dlg.setContentView(root);
      android.view.Window w = dlg.getWindow();
      if (w != null) {

         w.setBackgroundDrawable(new ColorDrawable(0));
         android.util.DisplayMetrics dm = this.activity.getResources().getDisplayMetrics();

         w.setLayout((int)((float)dm.widthPixels * 0.94F), (int)((float)dm.heightPixels * 0.82F));
      }
   }

   private void restoreInquiryScroll(ScrollView sv, AppDatabase.GmInquiry q) {
      final Integer savedY = this.inquiryScrollY.get(q.id);
      if (savedY != null && savedY > 0) {
         sv.post(() -> sv.scrollTo(0, savedY));
      }
   }

   private final java.util.HashMap<Long, Integer> inquiryScrollY = new java.util.HashMap<>();

   private String formatClarifyLog(String log, String asker) {
      if (log == null || log.trim().isEmpty()) return "";
      String t = log.trim();
      t = t.replace("[反问]", "\ud83d\ude4b 你的反问：");
      t = t.replace("[回应]", "\n\ud83d\udcac " + (asker == null ? "成员" : asker) + " 的回应：");
      return t;
   }
}
