package com.linyuan.app.groupchat;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.MaskedFieldMenu;

import java.util.List;

/** 服务商的列表、编辑与模型测试界面。 */
final class GmProviderPanel {

   interface Host {
      void setCurrentPage(int page);
      void setHeaderButtons(boolean show);
      void showProviderManager();
      void showProviderManagerDialog();
   }

   private final Host h;
   private final Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;
   private final Handler ui;
   private final android.widget.FrameLayout content;
   private final GmProviderEditorPanel editor;

   GmProviderPanel(Host h, Activity activity, AppDatabase db, GmUiKit kit, Handler ui, android.widget.FrameLayout content) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
      this.ui = ui;
      this.content = content;
      this.editor = new GmProviderEditorPanel(h, activity, db, kit, ui);
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private void showToast(String s) { kit.showToast(s); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }
   private EditText field(LinearLayout p, String l, String v, String hint) { return kit.field(p, l, v, hint); }
   private void attachPasswordToggleGM(EditText et) { kit.attachPasswordToggleGM(et); }
   private Dialog showDialog(View box) { return kit.showDialog(box); }
   private Dialog showDialogWide(View box) { return kit.showDialogWide(box); }
   private void confirmDanger(String title, String msg, Runnable ok) { kit.confirmDanger(title, msg, ok); }
   private LinearLayout dialogBox(String t, String m) { return kit.dialogBox(t, m); }
   private void showStyledListPicker(View a, String t, String[] i, String[] s, int c, java.util.function.IntConsumer p) {
      kit.showStyledListPicker(a, t, i, s, c, p);
   }
   private void showModelPicker(List<String> all, List<String> target, Runnable onChanged) {
      kit.showModelPicker(all, target, onChanged);
   }

   void showProviderManager() {
      this.h.setCurrentPage(4);
      this.h.setHeaderButtons(false);
      this.content.removeAllViews();
      LinearLayout list = buildProviderManagerPage();
      List<AppDatabase.GmProvider> providers = this.db.listGmProviders();
      if (providers.isEmpty()) {
         addProviderManagerEmpty(list);
      }

      addProviderManagerCards(list, providers);
   }

   private LinearLayout buildProviderManagerPage() {
      LinearLayout root = new LinearLayout(this.activity);
      root.setOrientation(1);
      this.content.addView(root, new FrameLayout.LayoutParams(-1, -1));

      try { MaskedFieldMenu.attachTree(root); } catch (Throwable ignored) { }
      LinearLayout barRow = new LinearLayout(this.activity);
      barRow.setOrientation(0);
      barRow.setGravity(16);
      barRow.addView(new View(this.activity), new LinearLayout.LayoutParams(0, 1, 1.0F));
      Button add = this.primaryButton(GmProviderText.addProvider(), this.col(color.onAccent));
      add.setOnClickListener((v) -> this.showProviderEditor((AppDatabase.GmProvider)null));
      barRow.addView(add);
      root.addView(barRow);
      TextView hint = new TextView(this.activity);
      hint.setText(GmProviderText.managerHint());
      hint.setTextColor(this.col(color.muted));
      hint.setTextSize(11.0F);
      hint.setLineSpacing((float)this.dp(2), 1.0F);
      hint.setPadding(0, this.dp(8), 0, 0);
      root.addView(hint);
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      sv.addView(list);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      slp.setMargins(0, this.dp(8), 0, 0);
      root.addView(sv, slp);
      return list;
   }

   private void addProviderManagerEmpty(LinearLayout list) {
         TextView empty = new TextView(this.activity);
         empty.setText(GmProviderText.emptyList());
         empty.setTextColor(this.col(color.muted));
         empty.setTextSize(13.0F);
         list.addView(empty);
   }

   private void addProviderManagerCards(LinearLayout list, List<AppDatabase.GmProvider> providers) {
      for(AppDatabase.GmProvider p : providers) {
         LinearLayout card = new LinearLayout(this.activity);
         card.setOrientation(1);
         GradientDrawable bg = new GradientDrawable();
         bg.setColor(this.col(color.surface));
         bg.setCornerRadius((float)this.dp(14));
         bg.setStroke(this.dp(1), this.col(color.border));
         card.setBackground(bg);
         card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(12));
         TextView n = new TextView(this.activity);
         n.setText(GmProviderText.providerName(p.name));
         n.setTextColor(this.col(color.text));
         n.setTextSize(15.0F);
         n.setTypeface((Typeface)null, 1);
         card.addView(n);
         TextView d = new TextView(this.activity);
         d.setText(GmProviderText.providerModels(p.baseUrl, p.modelList()));
         d.setTextColor(this.col(color.muted));
         d.setTextSize(11.0F);
         d.setLineSpacing((float)this.dp(2), 1.0F);
         d.setPadding(0, this.dp(4), 0, 0);
         card.addView(d);
         LinearLayout row = new LinearLayout(this.activity);
         row.setGravity(8388613);
         LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
         rlp.setMargins(0, this.dp(10), 0, 0);
         row.setLayoutParams(rlp);
         Button del = this.ghostButton(GmShellText.deleteLabel());
         del.setTextColor(this.col(color.danger));
         del.setOnClickListener((v) -> this.confirmDanger(GmProviderText.deleteTitle(), GmProviderText.deleteMessage(p.name, p.baseUrl, true), () -> {
               this.db.deleteGmProvider(p.id);
               this.showProviderManager();
            }));
         row.addView(del);
         Button edit = this.primaryButton(GmShellText.editLabel(), this.col(color.onAccent));
         LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-2, -2);
         elp.setMarginStart(this.dp(8));
         edit.setOnClickListener((v) -> this.showProviderEditor(p));
         row.addView(edit, elp);
         card.addView(row);
         LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
         clp.setMargins(0, this.dp(8), 0, 0);
         list.addView(card, clp);
      }
   }


   void showProviderManagerDialog() {
      Dialog dlg = new Dialog(this.activity);
      this.renderProviderDialog(dlg);
      dlg.show();
   }

   private void renderProviderDialog(Dialog dlg) {
      LinearLayout root = buildProviderDialogRoot();
      addProviderBar(root, dlg);
      addProviderHint(root);
      LinearLayout list = addProviderList(root);
      List<AppDatabase.GmProvider> providers = this.db.listGmProviders();
      addProviderEmptyState(list, providers);
      for(AppDatabase.GmProvider p : providers) {
         addProviderCard(list, dlg, p);
      }

      Button close = addProviderCloseRow(root);
      dlg.setContentView(root);
      applyProviderDialogWindow(dlg);

      close.setOnClickListener((v) -> dlg.dismiss());
   }

   private LinearLayout buildProviderDialogRoot() {
      LinearLayout root = new LinearLayout(this.activity);
      root.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      root.setBackground(bg);
      root.setPadding(this.dp(16), this.dp(16), this.dp(16), this.dp(12));
      return root;
   }

   /** 标题行：「🏢 服务商（全局）」+ 弹簧 + 「＋ 添加」。 */
   private void addProviderBar(LinearLayout root, Dialog dlg) {
      LinearLayout barRow = new LinearLayout(this.activity);
      barRow.setOrientation(0);
      barRow.setGravity(16);
      TextView title = new TextView(this.activity);
      title.setText(GmProviderText.dialogTitle());
      title.setTextColor(this.col(color.text));
      title.setTextSize(16.0F);
      title.setTypeface((Typeface)null, 1);
      barRow.addView(title);
      barRow.addView(new View(this.activity), new LinearLayout.LayoutParams(0, 1, 1.0F));
      Button add = this.primaryButton(GmProviderText.addShort(), this.col(color.onAccent));
      add.setOnClickListener((v) -> {
         dlg.dismiss();
         this.showProviderEditorFromSettings(() -> this.showProviderManagerDialog());
      });
      barRow.addView(add);
      root.addView(barRow);
   }

   private void addProviderHint(LinearLayout root) {
      TextView hint = new TextView(this.activity);
      hint.setText(GmProviderText.dialogHint());
      hint.setTextColor(this.col(color.muted));
      hint.setTextSize(11.0F);
      hint.setLineSpacing((float)this.dp(3), 1.0F);
      hint.setPadding(0, this.dp(8), 0, 0);
      root.addView(hint);
   }

   private LinearLayout addProviderList(LinearLayout root) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      sv.addView(list);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      slp.setMargins(0, this.dp(10), 0, 0);
      root.addView(sv, slp);
      return list;
   }

   private void addProviderEmptyState(LinearLayout list, List<AppDatabase.GmProvider> providers) {
      if (!providers.isEmpty()) return;
      TextView empty = new TextView(this.activity);
      empty.setText(GmProviderText.emptyList());
      empty.setTextColor(this.col(color.muted));
      empty.setTextSize(13.0F);
      empty.setLineSpacing((float)this.dp(3), 1.0F);
      list.addView(empty);
   }

   /** 单张服务商卡片：名字、地址 + 模型数、删除（确认后删库重建）、编辑。 */
   private void addProviderCard(LinearLayout list, Dialog dlg, AppDatabase.GmProvider p) {
      LinearLayout card = new LinearLayout(this.activity);
      card.setOrientation(1);
      GradientDrawable cbg = new GradientDrawable();
      cbg.setColor(this.col(color.surfaceInput));
      cbg.setCornerRadius((float)this.dp(14));
      cbg.setStroke(this.dp(1), this.col(color.border));
      card.setBackground(cbg);
      card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(10));
      TextView n = new TextView(this.activity);
      n.setText(GmProviderText.providerName(p.name));
      n.setTextColor(this.col(color.text));
      n.setTextSize(15.0F);
      n.setTypeface((Typeface)null, 1);
      card.addView(n);
      TextView d = new TextView(this.activity);
      List<String> mlist = p.modelList();
      d.setText(GmProviderText.dialogModels(p.baseUrl, mlist));
      d.setTextColor(this.col(color.muted));
      d.setTextSize(11.0F);
      d.setLineSpacing((float)this.dp(2), 1.0F);
      d.setPadding(0, this.dp(4), 0, 0);
      card.addView(d);
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(10), 0, 0);
      row.setLayoutParams(rlp);
      Button del = this.ghostButton(GmShellText.deleteLabel());
      del.setTextColor(this.col(color.danger));
      del.setOnClickListener((v) -> this.confirmDanger(GmProviderText.deleteTitle(), GmProviderText.deleteMessage(p.name, p.baseUrl, false), () -> {
            this.db.deleteGmProvider(p.id);
            dlg.dismiss();
            this.showProviderManagerDialog();
         }));
      row.addView(del);
      Button edit = this.primaryButton(GmShellText.editLabel(), this.col(color.onAccent));
      LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-2, -2);
      elp.setMarginStart(this.dp(8));
      edit.setOnClickListener((v) -> {
         dlg.dismiss();
         this.showProviderEditorFromSettings(p, () -> this.showProviderManagerDialog());
      });
      row.addView(edit, elp);
      card.addView(row);
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, 0, 0, this.dp(10));
      list.addView(card, clp);
   }

   private Button addProviderCloseRow(LinearLayout root) {
      Button close = this.ghostButton(GmShellText.closeLabel());
      LinearLayout cRow = new LinearLayout(this.activity);
      cRow.setGravity(8388613);
      LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(-1, -2);
      crLp.setMargins(0, this.dp(6), 0, 0);
      cRow.setLayoutParams(crLp);
      cRow.addView(close);
      root.addView(cRow);
      return close;
   }

   private void applyProviderDialogWindow(Dialog dlg) {
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int)((float)this.activity.getResources().getDisplayMetrics().widthPixels * 0.94F);
         lp.height = (int)((float)this.activity.getResources().getDisplayMetrics().heightPixels * 0.84F);
         dlg.getWindow().setAttributes(lp);
      }
   }

   void showProviderEditorFromSettings(Runnable onDone) {
      editor.showProviderEditorFromSettings(onDone);
   }

   void showProviderEditorFromSettings(AppDatabase.GmProvider existing, Runnable onDone) {
      editor.showProviderEditorFromSettings(existing, onDone);
   }

   void showProviderEditor(AppDatabase.GmProvider existing) {
      editor.showProviderEditor(existing);
   }


}
