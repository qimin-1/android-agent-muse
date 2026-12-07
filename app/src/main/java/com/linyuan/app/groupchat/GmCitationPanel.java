package com.linyuan.app.groupchat;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/** 跨群引用弹窗：按需求/问题/回答三层列出引用次数与未读。 */
final class GmCitationPanel {

   private final GmQaPanel.Host h;
   private final Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmCitationPanel(GmQaPanel.Host h, Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }

   void showCitationsDialog(long roomId) {
      final Dialog dlg = new Dialog(this.activity);
      LinearLayout box = buildCitationBox();
      List<AppDatabase.GmCitation> all = null;
      try {
         all = this.db.listGmCitations(roomId);
      } catch (Exception ignored) {
      }
      if (all == null) {
         all = new ArrayList<>();
      }
      int demandCount = 0;
      try {
         demandCount = this.db.countGmCitationDemands(roomId);
      } catch (Exception ignored) {
      }

      java.util.HashSet<String> distinctPairs = new java.util.HashSet<>();
      for (AppDatabase.GmCitation cx : all) {
         distinctPairs.add(cx.demandRoomId + "\u0000" + cx.question);
      }
      final int atLeastOnce = distinctPairs.size();
      addCitationHeader(box, all, atLeastOnce, demandCount);
      LinearLayout list = addCitationList(box);
      addCitationPairs(list, all);
      addCitationEmptyState(list, all);
      addCitationNote(box);
      addCitationClose(box, dlg);
      boolean hadUnread = citationHadUnread(all);
      applyCitationUnread(dlg, roomId, hadUnread);
      applyCitationWindow(dlg, box);
      dlg.show();
   }

   private LinearLayout buildCitationBox() {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(LinearLayout.VERTICAL);

      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(16), this.dp(18), this.dp(14));
      return box;
   }

   private void addCitationHeader(LinearLayout box, List<AppDatabase.GmCitation> all, int atLeastOnce, int demandCount) {
      TextView h = new TextView(this.activity);
      h.setText(GmQaText.citationTitle());
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface(null, Typeface.BOLD);
      box.addView(h);

      TextView sub = new TextView(this.activity);
      sub.setText(all.isEmpty() ? GmQaText.citationEmpty()
              : GmQaText.citationSummary(atLeastOnce, demandCount, all.size()));
      sub.setTextColor(this.col(color.muted));
      sub.setTextSize(11.5F);
      sub.setLineSpacing((float) this.dp(3), 1.0F);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
      slp.setMargins(0, this.dp(6), 0, 0);
      box.addView(sub, slp);
   }

   private LinearLayout addCitationList(LinearLayout box) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(LinearLayout.VERTICAL);
      sv.addView(list);
      LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      svlp.setMargins(0, this.dp(12), 0, 0);
      box.addView(sv, svlp);
      return list;
   }

   private void addCitationPairs(LinearLayout list, List<AppDatabase.GmCitation> all) {
      final int cAsk = this.col(color.accent);
      final int cQ = 0xFF7A4BD0;
      final int cA = 0xFF2E7D46;
      final int cABg = 0xFFEAF5EC;
      final int cQBg = 0xFFF3EEFC;
      long curDemand = Long.MIN_VALUE;
      LinearLayout demandBody = null;
      for (AppDatabase.GmCitation x : all) {

         if (x.demandRoomId != curDemand) {
            curDemand = x.demandRoomId;
            demandBody = addCitationDemand(list, x);
         }
         if (demandBody == null) {
            continue;
         }

         addCitationPair(demandBody, x, cAsk, cQ, cA, cABg, cQBg);
      }
   }

   private LinearLayout addCitationDemand(LinearLayout list, AppDatabase.GmCitation x) {
      LinearLayout demand = new LinearLayout(this.activity);
      demand.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable dbg = new GradientDrawable();
      dbg.setColor(this.col(color.accentSoft));
      dbg.setCornerRadius((float) this.dp(14));
      dbg.setStroke(this.dp(1), this.col(color.accent));
      demand.setBackground(dbg);
      demand.setPadding(this.dp(12), this.dp(11), this.dp(12), this.dp(12));
      LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
      dlp.setMargins(0, this.dp(6), 0, this.dp(12));
      demand.setLayoutParams(dlp);

      TextView dt = new TextView(this.activity);
      String t = x.demandTitle == null || x.demandTitle.trim().isEmpty()
              ? GmQaText.demandFallback(x.demandRoomId) : x.demandTitle.trim();
      dt.setText(GmQaText.demandHead(t));
      dt.setTextColor(this.col(color.accent));
      dt.setTextSize(12.5F);
      dt.setTypeface(null, Typeface.BOLD);
      dt.setLineSpacing((float) this.dp(2), 1.0F);
      demand.addView(dt);

      String goal = x.demandGoal == null ? "" : x.demandGoal.trim();

      goal = goal.replaceAll("\\s*\\n+\\s*", " ").trim();
      if (goal.length() > 90) {
         goal = goal.substring(0, 90) + GmQaText.ellipsis();
      }
      if (!goal.isEmpty() && !goal.equals(t)) {
         TextView dg = new TextView(this.activity);
         dg.setText(goal);
         dg.setTextColor(this.col(color.text2));
         dg.setTextSize(11.5F);
         dg.setLineSpacing((float) this.dp(2), 1.0F);
         LinearLayout.LayoutParams dglp = new LinearLayout.LayoutParams(-1, -2);
         dglp.setMargins(0, this.dp(4), 0, 0);
         demand.addView(dg, dglp);
      }

      LinearLayout demandBody;
      demandBody = new LinearLayout(this.activity);
      demandBody.setOrientation(LinearLayout.VERTICAL);
      LinearLayout.LayoutParams dblp = new LinearLayout.LayoutParams(-1, -2);
      dblp.setMargins(0, this.dp(8), 0, 0);
      demand.addView(demandBody, dblp);
      list.addView(demand);
      return demandBody;
   }

   private void addCitationPair(LinearLayout demandBody, AppDatabase.GmCitation x, int cAsk, int cQ, int cA, int cABg, int cQBg) {
      LinearLayout pair = new LinearLayout(this.activity);
      pair.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable pbg = new GradientDrawable();
      pbg.setColor(this.col(color.surface));
      pbg.setCornerRadius((float) this.dp(11));
      pbg.setStroke(this.dp(1), this.col(color.border));
      pair.setBackground(pbg);
      pair.setPadding(this.dp(11), this.dp(10), this.dp(11), this.dp(10));
      LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
      plp.setMargins(0, 0, 0, this.dp(8));
      pair.setLayoutParams(plp);

      addCitationWho(pair, x, cAsk);
      addCitationQuestion(pair, x, cQ, cQBg);
      addCitationAnswer(pair, x, cA, cABg);

      demandBody.addView(pair);
   }

   private void addCitationWho(LinearLayout pair, AppDatabase.GmCitation x, int cAsk) {
      TextView who = new TextView(this.activity);
      who.setText(GmQaText.whoLine(x.asker, x.memberName));
      who.setTextColor(0xFFFFFFFF);
      who.setTextSize(11.0F);
      GradientDrawable wbg = new GradientDrawable();
      wbg.setColor(cAsk);
      wbg.setCornerRadius((float) this.dp(8));
      who.setBackground(wbg);
      who.setPadding(this.dp(8), this.dp(4), this.dp(8), this.dp(4));
      who.setLineSpacing((float) this.dp(2), 1.0F);
      pair.addView(who);
   }

   private void addCitationQuestion(LinearLayout pair, AppDatabase.GmCitation x, int cQ, int cQBg) {
      TextView q = new TextView(this.activity);
      q.setText(GmQaText.questionLine(x.question));
      q.setTextColor(cQ);
      q.setTextSize(12.0F);
      q.setLineSpacing((float) this.dp(3), 1.0F);
      GradientDrawable qbg = new GradientDrawable();
      qbg.setColor(cQBg);
      qbg.setCornerRadius((float) this.dp(9));
      q.setBackground(qbg);
      q.setPadding(this.dp(9), this.dp(7), this.dp(9), this.dp(7));
      LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(-1, -2);
      qlp.setMargins(0, this.dp(7), 0, 0);
      pair.addView(q, qlp);
   }

   private void addCitationAnswer(LinearLayout pair, AppDatabase.GmCitation x, int cA, int cABg) {
      TextView a = new TextView(this.activity);
      if (x.answer == null || x.answer.trim().isEmpty()) {
         a.setText(GmQaText.questionSkipped());
         a.setTextColor(this.col(color.muted));
         a.setBackground(null);
      } else {
         a.setText(GmQaText.answerLine(x.answer));
         a.setTextColor(cA);
         GradientDrawable abg = new GradientDrawable();
         abg.setColor(cABg);
         abg.setCornerRadius((float) this.dp(9));
         a.setBackground(abg);
         a.setPadding(this.dp(9), this.dp(7), this.dp(9), this.dp(7));
      }
      a.setTextSize(12.0F);
      a.setLineSpacing((float) this.dp(3), 1.0F);
      LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, -2);
      alp.setMargins(0, this.dp(6), 0, 0);
      pair.addView(a, alp);
   }

   private void addCitationEmptyState(LinearLayout list, List<AppDatabase.GmCitation> all) {
      if (all.isEmpty()) {
         TextView empty = new TextView(this.activity);
         empty.setText(GmQaText.emptyMark());
         empty.setTextColor(this.col(color.muted));
         empty.setTextSize(12.5F);
         empty.setPadding(this.dp(2), this.dp(10), this.dp(2), 0);
         list.addView(empty);
      }
   }

   private void addCitationNote(LinearLayout box) {
      TextView note = new TextView(this.activity);
      note.setText(GmQaText.citationNote());
      note.setTextColor(this.col(color.muted));
      note.setTextSize(11.0F);
      note.setLineSpacing((float) this.dp(2), 1.0F);
      LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
      nlp.setMargins(0, this.dp(10), 0, 0);
      box.addView(note, nlp);
   }

   private void addCitationClose(LinearLayout box, Dialog dlg) {
      Button close = this.ghostButton(GmShellText.closeLabel());
      close.setTextSize(13.0F);
      close.setPadding(this.dp(14), this.dp(10), this.dp(14), this.dp(10));
      close.setOnClickListener((v) -> dlg.dismiss());
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, this.dp(12), 0, 0);
      box.addView(close, clp);
   }

   private boolean citationHadUnread(List<AppDatabase.GmCitation> all) {
      boolean hadUnread = false;
      for (AppDatabase.GmCitation cx : all) {
         if (!cx.isRead) {
            hadUnread = true;
            break;
         }
      }
      return hadUnread;
   }

   private void applyCitationUnread(Dialog dlg, long roomId, boolean hadUnread) {
      if (hadUnread) {
         try {
            this.db.markGmCitationsRead(roomId);
         } catch (Exception ignored) {
         }
      }

      if (hadUnread) {
         dlg.setOnDismissListener((d) -> {
            if (this.h.currentPage() == 0) {
               this.h.showRoomList();
            }
         });
      }
   }

   private void applyCitationWindow(Dialog dlg, LinearLayout box) {
      dlg.setContentView(box);
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int) ((float) this.activity.getResources().getDisplayMetrics().widthPixels * 0.92F);
         lp.height = (int) ((float) this.activity.getResources().getDisplayMetrics().heightPixels * 0.82F);
         dlg.getWindow().setAttributes(lp);
      }
   }
}