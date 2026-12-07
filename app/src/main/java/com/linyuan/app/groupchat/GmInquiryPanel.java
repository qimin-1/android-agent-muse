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
   private final GmInquiryClarifyView clarify;

   GmInquiryPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
      this.clarify = new GmInquiryClarifyView(this);
   }

   Host host() { return h; }

   AppDatabase db() { return db; }

   android.app.Activity activity() { return activity; }

   int dp(int v) { return kit.dp(v); }
   int col(int res) { return kit.col(res); }
   void showToast(String s) { kit.showToast(s); }
   Button ghostButton(String t) { return kit.ghostButton(t); }
   Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }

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
         TextView historyView = this.clarify.addHistory(box, itemRef, askerName);
         this.clarify.addAsk(box, q, items, itemRef, askerName, questionText, historyView);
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
      hint.setText(GmInquiryText.draftHint());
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
              ? GmInquiryText.questionTag(i)
              : GmInquiryText.questionTagWithAsker(i, it.asker));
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
      optHint.setText(GmInquiryText.optionHint(it.multi));
      optHint.setTextColor(this.col(color.muted));
      optHint.setTextSize(10.0F);
      optHint.setPadding(0, 0, 0, this.dp(4));
      return optHint;
   }

   /** 从已有答案里回填已选中的选项。 */
   private java.util.LinkedHashSet<String> preselectOptions(AppDatabase.GmInquiryItem it) {
      final java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<>();

      if (it.answer != null && !it.answer.trim().isEmpty()) {
         for (String seg : it.answer.split(GmInquiryText.answerSplitRegex())) {
            String s = seg == null ? "" : seg.trim();
            if (!s.isEmpty() && it.options.contains(s)) picked.add(s);
         }
      }
      return picked;
   }

   /** 单个选项 chip：字母序号 + 文案 + 选中态配色。 */
   private TextView buildOptionChip(String optText, int oi, boolean preOn) {
      final TextView chip = new TextView(this.activity);
      chip.setText(GmInquiryText.optionChip(oi, optText));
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

      ans.setText(String.join(GmInquiryText.joinDelimiter(), picked));
      ans.setSelection(ans.getText().length());
   }

   private void addInquiryAnswerField(LinearLayout box, AppDatabase.GmInquiryItem it, int i, android.widget.EditText ans, java.util.List<android.widget.EditText> answerInputs) {
      ans.setHint(GmInquiryText.answerHint(it.hasOptions(), i));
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
      Button later = this.ghostButton(GmInquiryText.laterButton());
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
      Button saveGo = this.primaryButton(GmInquiryText.saveButton(), this.col(color.onAccent));
      LinearLayout.LayoutParams sglp = new LinearLayout.LayoutParams(-2, -2);
      sglp.setMarginStart(this.dp(8));
      saveGo.setOnClickListener((v) -> {
         List<AppDatabase.GmInquiryItem> save = new java.util.ArrayList<>();
         int answered = collectAnswers(items, answerInputs, save);
         if (answered == 0) {
            this.db.updateGmInquiryAnswers(q.id, save, "pending");
            this.showToast(GmInquiryText.noAnswerToast());
            return;
         }
         this.db.updateGmInquiryAnswers(q.id, save, "answered");

         this.db.markGmQuestionsAnswered(q.roomId);

         archiveAnswered(q, save);
         dlg.dismiss();

         int[] skipped = new int[1];
         String transcript = buildReplyTranscript(save, skipped);
         this.db.insertGmMessage(q.roomId, 0L, GmInquiryText.selfLabel(), GmInquiryText.selfAvatar(), transcript, false, "chat", 0);
         this.showToast(GmInquiryText.submitToast(answered, skipped[0]));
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
            android.util.Log.w("VC_GM", GmInquiryText.archiveFailed(e.getMessage()));
         }
   }

   /** 拼提交回执：逐题列出问答，跳过的题写明原因；skipped[0] 带回跳过数。 */
   private String buildReplyTranscript(List<AppDatabase.GmInquiryItem> save, int[] skipped) {
      StringBuilder sb = new StringBuilder(GmInquiryText.replyTitle());
      int skippedCount = 0;
      for (int i = 0; i < save.size(); i++) {
         AppDatabase.GmInquiryItem x = save.get(i);
         if (x.answer == null || x.answer.isEmpty()) {
            ++skippedCount;
            sb.append(GmInquiryText.skippedReply(i, x.asker, x.question));
            continue;
         }
         sb.append(GmInquiryText.answeredReply(i, x.asker, x.question, x.answer));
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
}
