package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.FileProvider;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.data.AppDatabase;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;

/** 方案列表、方案详情、删除、保存为 TXT、发送文件。 */
final class GmPlanPanel {

   interface Host {
      boolean inHub();
      void setPage(int page);
      long currentRoomId();
      FrameLayout renderTarget();
      void setHeaderButtons(boolean show);
      void stopUsageTicker();
      void startExportFlow(Long reExportOf);
      void pickModelThenExport(Long reExportOf);
      android.os.Handler ui();
      ExecutorService executor();
      void bgExecute(ExecutorService pool, Runnable task);
      File saveTextToDownloads(String fileName, String content);
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmPlanPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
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
   private Dialog showDialogWide(View box) { return kit.showDialogWide(box); }

   void showPlanList() {
      this.h.stopUsageTicker();
      if (this.h.currentRoomId() > 0L) {
         if (!this.h.inHub()) this.h.setPage(5);
         this.h.setHeaderButtons(false);
         this.h.renderTarget().removeAllViews();
         LinearLayout root = buildPlanListRoot();
         addPlanBarRow(root);
         addPlanHint(root);
         List<AppDatabase.GmDoc> docs = this.db.listGmDocs(this.h.currentRoomId());
         if (docs.isEmpty()) {
            addPlanEmptyState(root);
         } else {
            LinearLayout list = buildPlanDocList(root);
            addPlanCards(list, docs);
         }
      }
   }

   private LinearLayout buildPlanListRoot() {
         LinearLayout root = new LinearLayout(this.activity);
         root.setOrientation(1);
         this.h.renderTarget().addView(root, new FrameLayout.LayoutParams(-1, -1));
      return root;
   }

   private void addPlanBarRow(LinearLayout root) {
         LinearLayout barRow = new LinearLayout(this.activity);
         barRow.setOrientation(0);
         barRow.setGravity(16);
         barRow.addView(new View(this.activity), new LinearLayout.LayoutParams(0, 1, 1.0F));
         Button newBtn = this.primaryButton("＋ 导出新方案", this.col(color.onAccent));
         newBtn.setOnClickListener((v) -> this.h.startExportFlow((Long)null));
         barRow.addView(newBtn);
         root.addView(barRow);
   }

   private void addPlanHint(LinearLayout root) {
         TextView hint = new TextView(this.activity);
         hint.setText("对本群讨论做全量提炼后保存的实施方案。");
         hint.setTextColor(this.col(color.muted));
         hint.setTextSize(11.0F);
         hint.setLineSpacing((float)this.dp(2), 1.0F);
         hint.setPadding(0, this.dp(8), 0, 0);
         root.addView(hint);
   }

   private void addPlanEmptyState(LinearLayout root) {
            TextView empty = new TextView(this.activity);
            empty.setText("还没有导出过方案。");
            empty.setTextColor(this.col(color.muted));
            empty.setTextSize(13.0F);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
            elp.setMargins(0, this.dp(12), 0, 0);
            root.addView(empty, elp);
   }

   private LinearLayout buildPlanDocList(LinearLayout root) {
            ScrollView sv = new ScrollView(this.activity);
            LinearLayout list = new LinearLayout(this.activity);
            list.setOrientation(1);
            sv.addView(list);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
            slp.setMargins(0, this.dp(8), 0, 0);
            root.addView(sv, slp);
      return list;
   }

   private void addPlanCards(LinearLayout list, List<AppDatabase.GmDoc> docs) {
            SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);

            for(AppDatabase.GmDoc d : docs) {
      addPlanCard(list, d, fmt);
            }
   }

   private void addPlanCard(LinearLayout list, AppDatabase.GmDoc d, SimpleDateFormat fmt) {
      LinearLayout card = buildPlanCardShell();
      String mn0 = planModelName(d);
      addPlanTypeTag(card, mn0);
      addPlanTitle(card, d);
      addPlanSub(card, d, fmt, mn0);
      addPlanPreview(card, d);
      addPlanActions(card, d);
               LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
               clp.setMargins(0, this.dp(8), 0, 0);
               list.addView(card, clp);
   }

   private LinearLayout buildPlanCardShell() {
               LinearLayout card = new LinearLayout(this.activity);
               card.setOrientation(1);
               GradientDrawable bg = new GradientDrawable();
               bg.setColor(this.col(color.surface));
               bg.setCornerRadius((float)this.dp(14));
               bg.setStroke(this.dp(1), this.col(color.border));
               card.setBackground(bg);
               card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(12));
      return card;
   }

   private String planModelName(AppDatabase.GmDoc d) {
               String mn0 = d.modelName == null ? "" : d.modelName.trim();
      return mn0;
   }

   private void addPlanTypeTag(LinearLayout card, String mn0) {
               String typeTag; int tagBg; int tagFg;
               typeTag = GmText.exportKindTagText(mn0);
               int[] tagStyle = GmText.exportKindTagStyle(mn0, this.col(color.accent), this.col(color.onAccent));
               tagBg = tagStyle[0]; tagFg = tagStyle[1];
               TextView tag = new TextView(this.activity);
               tag.setText(typeTag);
               tag.setTextColor(tagFg);
               tag.setTextSize(11.5F);
               tag.setTypeface((Typeface)null, 1);
               GradientDrawable tbg = new GradientDrawable();
               tbg.setColor(tagBg);
               tbg.setCornerRadius((float)this.dp(7));
               tag.setBackground(tbg);

               tag.setPadding(this.dp(9), this.dp(4), this.dp(9), this.dp(4));
               LinearLayout.LayoutParams tglp = new LinearLayout.LayoutParams(-2, -2);
               tglp.setMargins(0, 0, 0, this.dp(7));
               card.addView(tag, tglp);
   }

   private void addPlanTitle(LinearLayout card, AppDatabase.GmDoc d) {
               TextView t = new TextView(this.activity);
               t.setText("\ud83d\udcc4 " + (d.title == null ? "实施方案" : d.title));
               t.setTextColor(this.col(color.text));
               t.setTextSize(15.0F);
               t.setTypeface((Typeface)null, 1);
               card.addView(t);
   }

   private void addPlanSub(LinearLayout card, AppDatabase.GmDoc d, SimpleDateFormat fmt, String mn0) {
               TextView sub = new TextView(this.activity);

               boolean isRealModel = !mn0.isEmpty() && !"全量对话原文".equals(mn0);
               sub.setText(fmt.format(new Date(d.createdAt))
                       + (isRealModel ? " · 模型：" + mn0 : "")
                       + " · " + d.contentLength + " 字 · 完整内容见 Download 里的 TXT");
               sub.setTextColor(this.col(color.muted));
               sub.setTextSize(11.0F);
               sub.setPadding(0, this.dp(4), 0, 0);
               card.addView(sub);
   }

   private void addPlanPreview(LinearLayout card, AppDatabase.GmDoc d) {
               TextView preview = new TextView(this.activity);

               String pc = this.db.getGmDocPreview(d.id, 160);
               if (pc.length() > 160) {
                  pc = pc.substring(0, 160) + "…";
               }

               preview.setText(pc);
               preview.setTextColor(this.col(color.text2));
               preview.setTextSize(11.0F);
               preview.setLineSpacing((float)this.dp(2), 1.0F);
               preview.setPadding(0, this.dp(6), 0, 0);
               card.addView(preview);
   }

   private void addPlanActions(LinearLayout card, AppDatabase.GmDoc d) {
               LinearLayout row = new LinearLayout(this.activity);
               row.setGravity(8388613);
               LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
               rlp.setMargins(0, this.dp(10), 0, 0);
               row.setLayoutParams(rlp);
               Button del = this.ghostButton(GmShellText.deleteLabel());
               del.setTextColor(this.col(color.danger));
               del.setOnClickListener((v) -> this.confirmDeleteDoc(d));
               row.addView(del);
               Button redo = this.ghostButton("重新导出");
               redo.setTextColor(this.col(color.accent));
               LinearLayout.LayoutParams r2 = new LinearLayout.LayoutParams(-2, -2);
               r2.setMarginStart(this.dp(8));
               redo.setOnClickListener((v) -> this.h.pickModelThenExport(d.id));
               row.addView(redo, r2);
               Button open = this.primaryButton("查看", this.col(color.onAccent));
               LinearLayout.LayoutParams r3 = new LinearLayout.LayoutParams(-2, -2);
               r3.setMarginStart(this.dp(8));
               open.setOnClickListener((v) -> this.showPlanDetail(d));
               row.addView(open, r3);
               card.addView(row);
   }

   private void confirmDeleteDoc(AppDatabase.GmDoc d) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(18), this.dp(18), this.dp(14));
      TextView h = new TextView(this.activity);
      h.setText("删除这份方案？");
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface)null, 1);
      box.addView(h);
      TextView tip = new TextView(this.activity);
      tip.setText((d.title == null ? "实施方案" : d.title) + "\n删除后无法恢复（手机 Download 里已导出的 TXT 文件不受影响）。");
      tip.setTextColor(this.col(color.muted));
      tip.setTextSize(12.0F);
      tip.setLineSpacing((float)this.dp(3), 1.0F);
      tip.setPadding(0, this.dp(8), 0, 0);
      box.addView(tip);
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(14), 0, 0);
      row.setLayoutParams(rlp);
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      Button ok = this.primaryButton(GmShellText.deleteLabel(), this.col(color.onAccent));
      ok.setBackgroundResource(drawable.btn_ghost);
      ok.setTextColor(this.col(color.danger));
      row.addView(cancel);
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      box.addView(row);
      Dialog dlg = this.showDialogWide(box);
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {
         this.db.deleteGmDoc(d.id);
         dlg.dismiss();
         this.showPlanList();
         this.showToast("已删除");
      });
   }

   void showPlanDetail(final AppDatabase.GmDoc d) {
      final Dialog dlg = new Dialog(this.activity);

      final LinearLayout box = buildDetailBox();
      addDetailHeader(box, d);
      addDetailMeta(box, d);
      Button[] buttons = buildDetailButtons(box);
      Button close = buttons[0];
      Button save = buttons[1];
      Button shareFile = buttons[2];

      final Dialog fdlg = this.showDialogWide(box);
      close.setOnClickListener((v) -> fdlg.dismiss());

      save.setOnClickListener((v) -> this.savePlanToFile(d, fdlg));
      shareFile.setOnClickListener((v) -> this.sharePlanFile(d));
      fdlg.show();
   }

   private LinearLayout buildDetailBox() {
      final LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(16), this.dp(16), this.dp(16), this.dp(12));
      return box;
   }

   private void addDetailHeader(LinearLayout box, AppDatabase.GmDoc d) {
      TextView h = new TextView(this.activity);
      h.setText("\ud83d\udcc4 " + (d.title == null ? "实施方案" : d.title));
      h.setTextColor(this.col(color.text));
      h.setTextSize(15.0F);
      h.setTypeface((Typeface)null, 1);
      box.addView(h);
   }

   private void addDetailMeta(LinearLayout box, AppDatabase.GmDoc d) {
      final TextView meta = new TextView(this.activity);

      String kind;
      String mn = d.modelName == null ? "" : d.modelName.trim();
      if ("全量对话原文".equals(mn)) kind = "全部对话原文（不调模型，逐条发言）";
      else if (mn.isEmpty()) kind = "文档";
      else kind = "大模型提炼的实施方案 · 模型：" + mn;
      meta.setText(kind + " · " + d.contentLength + " 字\n"
              + "已保存为 TXT（手机 Download）。");
      meta.setTextColor(this.col(color.muted));
      meta.setTextSize(11.5F);
      meta.setLineSpacing((float)this.dp(2), 1.0F);
      meta.setPadding(0, this.dp(6), 0, 0);
      box.addView(meta);
   }

   private Button[] buildDetailButtons(LinearLayout box) {
      LinearLayout row1 = new LinearLayout(this.activity);
      row1.setGravity(8388613);
      LinearLayout.LayoutParams r1lp = new LinearLayout.LayoutParams(-1, -2);
      r1lp.setMargins(0, this.dp(12), 0, 0);
      row1.setLayoutParams(r1lp);
      Button close = this.ghostButton(GmShellText.closeLabel());

      Button save = this.primaryButton("保存为 TXT", this.col(color.onAccent));

      Button shareFile = this.primaryButton("发送文件", this.col(color.onAccent));

      shareFile.setBackgroundResource(drawable.btn_secondary);
      shareFile.setTextColor(this.col(color.accent));
      row1.addView(close);
      LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(-2, -2);
      c2.setMarginStart(this.dp(8));
      row1.addView(save, c2);
      LinearLayout.LayoutParams c3 = new LinearLayout.LayoutParams(-2, -2);
      c3.setMarginStart(this.dp(8));
      row1.addView(shareFile, c3);
      box.addView(row1);
      return new Button[]{close, save, shareFile};
   }

   private void savePlanToFile(final AppDatabase.GmDoc d, final Dialog dlg) {
      this.showToast("正在保存…");
      this.h.bgExecute(this.h.executor(), () -> {
         String txt = (d.content != null && !d.content.isEmpty())
                 ? d.content
                 : this.db.getGmDocContent(d.id);
         String stamp = (new SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA)).format(new Date(d.createdAt));
         String safe = (d.title == null ? "实施方案" : d.title).replaceAll("[\\\\/:*?\"<>|]", "_");
         final String fileName = safe + "_" + stamp + ".txt";
         final File out = this.h.saveTextToDownloads(fileName, txt == null ? "" : txt);
         final int len = txt == null ? 0 : txt.length();
         this.h.ui().post(() -> {
            if (this.activity.isFinishing() || this.activity.isDestroyed()) return;
            if (out == null) {
               this.showToast("保存失败");
            } else {
               this.showToast("已保存到 手机存储/Download/" + fileName + "（" + len + " 字）");
               if (dlg != null && dlg.isShowing()) dlg.dismiss();
            }
         });
      });
   }

   private void sharePlanFile(final AppDatabase.GmDoc d) {

      this.h.bgExecute(this.h.executor(), () -> {
         try {
            String stamp = (new SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA)).format(new Date(d.createdAt));
            String safe = (d.title == null ? "实施方案" : d.title).replaceAll("[\\\\/:*?\"<>|]", "_");
            final String fileName = safe + "_" + stamp + ".txt";
            File dir = new File(this.activity.getCacheDir(), "shared_plans");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, fileName);
            FileOutputStream fos = new FileOutputStream(f);

            String body = (d.content != null && !d.content.isEmpty()) ? d.content : this.db.getGmDocContent(d.id);
            fos.write(body.getBytes(StandardCharsets.UTF_8));
            fos.flush();
            fos.close();
            final Uri uri = FileProvider.getUriForFile(this.activity, FileProvider.AUTHORITY, f);
            this.h.ui().post(() -> {
               if (this.activity.isFinishing() || this.activity.isDestroyed()) return;
               Intent it = new Intent("android.intent.action.SEND");
               it.setType("text/plain");
               it.putExtra("android.intent.extra.STREAM", uri);
               it.putExtra("android.intent.extra.SUBJECT", fileName);
               it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
               try {
                  this.activity.startActivity(Intent.createChooser(it, "发送文件到（微信/QQ/邮箱等）"));
               } catch (Exception e2) {
                  this.showToast("分享文件失败：" + e2.getMessage());
               }
            });
         } catch (Exception e) {
            final String em = e.getMessage();
            this.h.ui().post(() -> this.showToast("分享文件失败：" + em));
         }
      });
   }
}
