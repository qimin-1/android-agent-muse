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

/** 问答档案弹窗：按房间分组、展开正文、关闭。 */
final class GmQaArchivePanel {

   private final Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmQaArchivePanel(Activity activity, AppDatabase db, GmUiKit kit) {
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }

   void showQaArchiveDialog() {
      final Dialog dlg = new Dialog(this.activity);
      LinearLayout box = buildQaArchiveBox();
      List<AppDatabase.GmQaPair> all = null;
      try {
         all = this.db.listGmQaArchive();
      } catch (Exception ignored) {
      }
      if (all == null) {
         all = new ArrayList<>();
      }
      int roomCount = 0;
      int answeredCount = 0;
      String lastRoom = null;
      for (AppDatabase.GmQaPair p : all) {
         if (p.roomTitle != null && !p.roomTitle.equals(lastRoom)) {
            ++roomCount;
            lastRoom = p.roomTitle;
         }
         if (p.answered) {
            ++answeredCount;
         }
      }
      addQaArchiveHeader(box, all, roomCount, answeredCount);
      LinearLayout list = addQaArchiveList(box);
      addQaArchiveGroups(list, all);
      addQaArchiveEmptyState(list, all);
      addQaArchiveClose(box, dlg);
      applyQaArchiveWindow(dlg, box);
      dlg.show();
   }

   private LinearLayout buildQaArchiveBox() {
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

   private void addQaArchiveHeader(LinearLayout box, List<AppDatabase.GmQaPair> all, int roomCount, int answeredCount) {
      TextView h = new TextView(this.activity);
      h.setText(GmQaText.qaTitle());
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface(null, Typeface.BOLD);
      box.addView(h);

      TextView sub = new TextView(this.activity);
      sub.setText(all.isEmpty() ? GmQaText.qaEmpty()
              : GmQaText.qaSummary(roomCount, all.size(), answeredCount));
      sub.setTextColor(this.col(color.muted));
      sub.setTextSize(11.5F);
      sub.setLineSpacing((float) this.dp(3), 1.0F);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
      slp.setMargins(0, this.dp(6), 0, 0);
      box.addView(sub, slp);
   }

   private LinearLayout addQaArchiveList(LinearLayout box) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(LinearLayout.VERTICAL);
      sv.addView(list);
      LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      svlp.setMargins(0, this.dp(12), 0, 0);
      box.addView(sv, svlp);
      return list;
   }

   private void addQaArchiveGroups(LinearLayout list, List<AppDatabase.GmQaPair> all) {
      String curRoom = null;
      for (AppDatabase.GmQaPair p : all) {
         String title = (p.roomTitle == null || p.roomTitle.trim().isEmpty())
                 ? GmQaText.roomFallback(p.roomId) : p.roomTitle.trim();
         if (!title.equals(curRoom)) {
            curRoom = title;
            addQaArchiveGroupHead(list, p, title);
         }

         addQaArchivePair(list, p);
      }
   }

   private void addQaArchiveGroupHead(LinearLayout list, AppDatabase.GmQaPair p, String title) {
      LinearLayout groupHead = new LinearLayout(this.activity);
      groupHead.setOrientation(LinearLayout.VERTICAL);
      TextView gt = new TextView(this.activity);
      gt.setText(GmQaText.roomHead(title));
      gt.setTextColor(this.col(color.accent));
      gt.setTextSize(13.0F);
      gt.setTypeface(null, Typeface.BOLD);
      groupHead.addView(gt);
      String goal = p.roomGoal == null ? "" : p.roomGoal.trim();
      if (!goal.isEmpty() && !goal.equals(title)) {
         TextView gd = new TextView(this.activity);
         gd.setText(goal);
         gd.setTextColor(this.col(color.muted));
         gd.setTextSize(11.0F);
         gd.setLineSpacing((float) this.dp(2), 1.0F);
         gd.setPadding(0, this.dp(3), 0, 0);
         groupHead.addView(gd);
      }
      LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, -2);
      glp.setMargins(0, this.dp(14), 0, this.dp(6));
      list.addView(groupHead, glp);
   }

   private void addQaArchivePair(LinearLayout list, AppDatabase.GmQaPair p) {
      LinearLayout pair = new LinearLayout(this.activity);
      pair.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable pbg = new GradientDrawable();
      pbg.setColor(this.col(color.surfaceInput));
      pbg.setCornerRadius((float) this.dp(12));
      pbg.setStroke(this.dp(1), this.col(color.border));
      pair.setBackground(pbg);
      pair.setPadding(this.dp(13), this.dp(11), this.dp(13), this.dp(11));
      LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
      plp.setMargins(0, 0, 0, this.dp(8));
      pair.setLayoutParams(plp);

      TextView q = new TextView(this.activity);
      q.setText(GmQaText.pairQuestion(p.asker, p.question));
      q.setTextColor(this.col(color.text));
      q.setTextSize(12.5F);
      q.setLineSpacing((float) this.dp(3), 1.0F);
      pair.addView(q);

      TextView a = new TextView(this.activity);
      if (p.answered) {
         a.setText(GmQaText.answerMine(p.answer));
         a.setTextColor(this.col(color.text2));
      } else {
         a.setText(GmQaText.answerSkipped());
         a.setTextColor(this.col(color.muted));
      }
      a.setTextSize(12.5F);
      a.setLineSpacing((float) this.dp(3), 1.0F);
      LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, -2);
      alp.setMargins(0, this.dp(7), 0, 0);
      pair.addView(a, alp);

      list.addView(pair);
   }

   private void addQaArchiveEmptyState(LinearLayout list, List<AppDatabase.GmQaPair> all) {
      if (all.isEmpty()) {
         TextView empty = new TextView(this.activity);
         empty.setText(GmQaText.emptyMark());
         empty.setTextColor(this.col(color.muted));
         empty.setTextSize(12.5F);
         empty.setPadding(this.dp(2), this.dp(10), this.dp(2), 0);
         list.addView(empty);
      }
   }

   private void addQaArchiveClose(LinearLayout box, Dialog dlg) {
      Button close = this.ghostButton(GmShellText.closeLabel());
      close.setTextSize(13.0F);
      close.setPadding(this.dp(14), this.dp(10), this.dp(14), this.dp(10));
      close.setOnClickListener((v) -> dlg.dismiss());
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, this.dp(12), 0, 0);
      box.addView(close, clp);
   }

   private void applyQaArchiveWindow(Dialog dlg, LinearLayout box) {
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