package com.linyuan.app.groupchat;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.data.AppDatabase;

/** 房间页底部的方案提炼卡片：外壳、状态文案与按钮动作。 */
final class GmRoomExportCard {

   private final GmRoomPagePanel.Host h;
   private final Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmRoomExportCard(GmRoomPagePanel.Host h, Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private void showToast(String s) { kit.showToast(s); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }

   void append(long viewRoom, AppDatabase.GmRoom cardRoom, String exportState,
               boolean runningStale, AppDatabase.GmDoc latest) {
      ExportCard card = buildExportCardShell(exportState, runningStale);
      fillExportCardText(card.textCol, exportState, runningStale, cardRoom, latest);
      card.card.addView(card.textCol);
      Button fbtn = this.ghostButton(("running".equals(exportState) && !runningStale) ? "查看"
              : ("failed".equals(exportState) || runningStale ? "处理" : "打开"));
      fbtn.setTextColor(0xFF7A4BD0);
      card.card.addView(fbtn, new LinearLayout.LayoutParams(-2, -2));
      wireExportButton(fbtn, viewRoom, exportState, runningStale, latest);
      card.card.setOnClickListener((v) -> fbtn.performClick());
      this.h.chatList().addView(card.card);
   }

   /** 提炼卡片的外壳：圆角底 + 左侧图标 + 右侧文字列。 */
   private ExportCard buildExportCardShell(String exportState, boolean runningStale) {
      LinearLayout finCard = new LinearLayout(this.activity);
      finCard.setOrientation(LinearLayout.HORIZONTAL);
      finCard.setGravity(16);
      GradientDrawable fbg = new GradientDrawable();
      fbg.setColor(0x1A7A4BD0);
      fbg.setCornerRadius((float) this.dp(14));
      fbg.setStroke(this.dp(1), 0xFF7A4BD0);
      finCard.setBackground(fbg);
      finCard.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(12));
      LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
      flp.setMargins(0, this.dp(10), 0, this.dp(4));
      finCard.setLayoutParams(flp);
      TextView ficon = new TextView(this.activity);
      ficon.setText(("running".equals(exportState) && !runningStale) ? "\ud83d\udd04"
              : ("failed".equals(exportState) ? "\u26a0\ufe0f" : "\ud83d\udccc"));
      ficon.setTextSize(20.0F);
      finCard.addView(ficon, new LinearLayout.LayoutParams(-2, -2));
      LinearLayout ftextCol = new LinearLayout(this.activity);
      ftextCol.setOrientation(LinearLayout.VERTICAL);
      LinearLayout.LayoutParams ftlp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      ftlp.setMarginStart(this.dp(10));
      ftextCol.setLayoutParams(ftlp);
      return new ExportCard(finCard, ftextCol);
   }

   /** 按提炼状态填标题与副标题（运行中 / 已中断 / 失败 / 有终稿）。 */
   private void fillExportCardText(LinearLayout ftextCol, String exportState, boolean runningStale,
                                   AppDatabase.GmRoom cardRoom, AppDatabase.GmDoc latest) {
      TextView ftitle = new TextView(this.activity);
      TextView fsub = new TextView(this.activity);
      if ("running".equals(exportState) && !runningStale) {
         ftitle.setText("正在提炼方案…");
         fsub.setText((cardRoom.exportNote == null ? "" : cardRoom.exportNote + " · ")
                 + "点右侧「查看」看实时过程 / 取消 / 重试");
      } else if (runningStale) {
         ftitle.setText("提炼已中断（可能卡住）");
         fsub.setText("上次提炼没跑完（重装/杀进程会中断）。点右侧重试或清除");
      } else if ("failed".equals(exportState)) {
         ftitle.setText("提炼失败");
         String note = cardRoom.exportNote == null ? "" : cardRoom.exportNote;
         fsub.setText((note.length() > 60 ? note.substring(0, 60) + "…" : note) + " · 点右侧重试");
      } else {

         int[] tagStyle = GmText.exportKindTagStyle(latest.modelName, this.col(color.accent), this.col(color.onAccent));
         TextView fkind = new TextView(this.activity);
         fkind.setText(GmText.exportKindTagText(latest.modelName));
         fkind.setTextColor(tagStyle[1]);
         fkind.setTextSize(11.0F);
         fkind.setTypeface(null, Typeface.BOLD);
         GradientDrawable ftbg = new GradientDrawable();
         ftbg.setColor(tagStyle[0]);
         ftbg.setCornerRadius((float) this.dp(7));
         fkind.setBackground(ftbg);
         fkind.setPadding(this.dp(8), this.dp(3), this.dp(8), this.dp(3));
         LinearLayout.LayoutParams fklp = new LinearLayout.LayoutParams(-2, -2);
         fklp.setMargins(0, 0, 0, this.dp(4));
         ftextCol.addView(fkind, fklp);
         ftitle.setText("终稿 · " + (latest.title == null ? GmRoomPagePanelText.planFallbackTitle() : latest.title));

         fsub.setText(latest.contentLength + " 字 · 点右侧保存为 TXT 或发送文件");
      }
      ftitle.setTextColor(0xFF7A4BD0);
      ftitle.setTextSize(14.0F);
      ftitle.setTypeface(null, Typeface.BOLD);
      fsub.setTextColor(this.col(color.muted));
      fsub.setTextSize(11.0F);
      fsub.setPadding(0, this.dp(2), 0, 0);
      ftextCol.addView(ftitle);
      ftextCol.addView(fsub);
   }

   /** 卡片右侧按钮：按状态给「查看 / 处理 / 打开」三套动作。 */
   private void wireExportButton(Button fbtn, long viewRoom, String exportState,
                                 boolean runningStale, AppDatabase.GmDoc latest) {
      final AppDatabase.GmDoc fd = latest;
      final long fRoomLive = viewRoom;
      final boolean fStale = runningStale;
      final String fState = exportState;
      fbtn.setOnClickListener((v) -> {
         if ("running".equals(fState) && !fStale) {

            String[] opts = new String[]{"👀 查看实时提炼过程", "⏹ 取消本次提炼", "🔁 放弃并重新提炼"};
            this.h.showActionSheet("正在提炼方案", opts, (w) -> {
               if (w == 0) {
                  this.h.showRefineLiveView(fRoomLive);
               } else if (w == 1) {
                  this.h.exportCancel().set(true);
                  this.db.setGmRoomExportState(fRoomLive, "idle", null);
                  this.showToast("已取消提炼");
                  this.h.renderChat();
               } else {
                  this.h.exportCancel().set(true);
                  this.db.setGmRoomExportState(fRoomLive, "idle", null);
                  this.h.pickModelThenExport((Long) null);
               }
            });
         } else if (fStale || "failed".equals(fState)) {

            String[] opts = new String[]{"🔁 重新提炼", "🗑 清除该状态"};
            this.h.showActionSheet(fStale ? "提炼已中断" : "提炼失败", opts, (w) -> {
               if (w == 0) {
                  this.db.setGmRoomExportState(fRoomLive, "idle", null);
                  this.h.pickModelThenExport((Long) null);
               } else {
                  this.db.setGmRoomExportState(fRoomLive, "idle", null);
                  this.h.renderChat();
               }
            });
         } else if (fd != null) {
            this.h.showPlanDetail(fd);
         } else {
            this.h.showPlanList();
         }
      });
   }

   /** 提炼卡片的两块视图（外壳 + 承载标题/副标题/类型标签的列）。 */
   private static final class ExportCard {
      final LinearLayout card;
      final LinearLayout textCol;

      ExportCard(LinearLayout card, LinearLayout textCol) {
         this.card = card;
         this.textCol = textCol;
      }
   }
}