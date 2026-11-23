package com.linyuan.app.groupchat;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.MaskedFieldMenu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
   private Runnable providerEditorDone = null;

   GmProviderPanel(Host h, Activity activity, AppDatabase db, GmUiKit kit, Handler ui, android.widget.FrameLayout content) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
      this.ui = ui;
      this.content = content;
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
      this.showProviderEditorInternal((AppDatabase.GmProvider)null, onDone);
   }

   void showProviderEditorFromSettings(AppDatabase.GmProvider existing, Runnable onDone) {
      this.showProviderEditorInternal(existing, onDone);
   }

   void showProviderEditor(AppDatabase.GmProvider existing) {
      this.providerEditorDone = this::showProviderManager;
      this.showProviderEditorInternal(existing, (Runnable)null);
   }

   private void showProviderEditorInternal(AppDatabase.GmProvider existing, Runnable onDone) {
      if (onDone != null) {
         this.providerEditorDone = onDone;
      }

      boolean isNew = existing == null;
      List<String> models = this.parseModels(existing, isNew);

      Map<String, String> testResults = new HashMap();

      final Set<String> checkedModels = new HashSet();
      LinearLayout box = this.buildEditorBox(isNew);
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout form = new LinearLayout(this.activity);
      form.setOrientation(1);
      sv.addView(form);
      EditText nameEt = this.field(form, GmProviderText.nameLabel(), isNew ? "" : existing.name, GmProviderText.nameHint());
      EditText baseEt = this.field(form, GmProviderText.baseLabel(), isNew ? "" : existing.baseUrl, GmProviderText.baseHint());
      EditText keyEt = this.field(form, GmProviderText.keyLabel(), isNew ? "" : existing.apiKey, GmProviderText.keyHint());
      this.attachPasswordToggleGM(keyEt);
      this.addModelLabel(form);

      Runnable[] renderModels = new Runnable[1];
      this.buildBatchRow(form, models, checkedModels, renderModels);
      this.addModelList(form, models, checkedModels, testResults, baseEt, keyEt, renderModels);
      renderModels[0].run();

      this.buildAddModelRow(form, models, renderModels);
      this.buildFetchButton(form, models, renderModels, baseEt, keyEt);
      this.buildTestAllButton(form, models, testResults, renderModels, baseEt, keyEt);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      box.addView(sv, slp);
      LinearLayout row = this.buildFooterRow();
      Button cancel = this.addCancelButton(row);
      Button ok = this.addSaveButton(row);
      box.addView(row);
      Dialog dlg = this.showDialogWide(box);
      cancel.setOnClickListener((v) -> {
         dlg.dismiss();
         if (this.providerEditorDone != null) {
            this.providerEditorDone.run();
         } else {
            this.showProviderManager();
         }

      });
      ok.setOnClickListener((v) -> this.saveProvider(existing, isNew, nameEt, baseEt, keyEt, models, dlg));
      dlg.show();
   }

   private List<String> parseModels(AppDatabase.GmProvider existing, boolean isNew) {
      List<String> models = new ArrayList();
      if (!isNew && existing.models != null) {
         for(String m : existing.models.split("\n")) {
            if (!m.trim().isEmpty()) {
               models.add(m.trim());
            }
         }
      }
      return models;
   }

   private LinearLayout buildEditorBox(boolean isNew) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(18), this.dp(18), this.dp(14));
      TextView h = new TextView(this.activity);
      h.setText(GmProviderText.editorTitle(isNew));
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface)null, 1);
      box.addView(h);
      return box;
   }

   private void addModelLabel(LinearLayout form) {
      TextView modelLabel = new TextView(this.activity);
      modelLabel.setText(GmProviderText.modelListLabel());
      modelLabel.setTextColor(this.col(color.muted));
      modelLabel.setTextSize(11.0F);
      LinearLayout.LayoutParams mllp = new LinearLayout.LayoutParams(-1, -2);
      mllp.setMargins(0, this.dp(14), 0, 0);
      form.addView(modelLabel, mllp);
   }

   private void addModelList(LinearLayout form, final List<String> models,
                             final Set<String> checkedModels,
                             final Map<String, String> testResults,
                             final EditText baseEt, final EditText keyEt,
                             Runnable[] renderModels) {
      LinearLayout modelListBox = new LinearLayout(this.activity);
      modelListBox.setOrientation(1);
      form.addView(modelListBox);
      renderModels[0] = () -> {
         modelListBox.removeAllViews();
         if (models.isEmpty()) {
            TextView empty = new TextView(this.activity);
            empty.setText(GmProviderText.emptyModels());
            empty.setTextColor(this.col(color.muted));
            empty.setTextSize(11.0F);
            empty.setPadding(0, this.dp(4), 0, this.dp(4));
            modelListBox.addView(empty);
         } else {
            for (int i = 0; i < models.size(); ++i) {
               this.buildModelRow(modelListBox, models.get(i), models, checkedModels, testResults,
                       renderModels, baseEt, keyEt);
            }
         }
      };
   }

   private LinearLayout buildFooterRow() {
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(14), 0, 0);
      row.setLayoutParams(rlp);
      return row;
   }

   private Button addCancelButton(LinearLayout row) {
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      row.addView(cancel);
      return cancel;
   }

   private Button addSaveButton(LinearLayout row) {
      Button ok = this.primaryButton(GmShellText.saveLabel(), this.col(color.onAccent));
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      return ok;
   }

   private void buildModelRow(final LinearLayout modelListBox, final String mName,
                              final List<String> models, final Set<String> checkedModels,
                              final Map<String, String> testResults, final Runnable[] renderModels,
                              final EditText baseEt, final EditText keyEt) {
      LinearLayout rowM = buildModelRowBox();
      LinearLayout top = new LinearLayout(this.activity);
      top.setOrientation(0);
      top.setGravity(16);

      top.addView(buildModelCheckbox(mName, checkedModels), new LinearLayout.LayoutParams(-2, -2));
      top.addView(buildModelNameView(mName), new LinearLayout.LayoutParams(0, -2, 1.0F));
      String cached = testResults.get(mName);
      TextView resTv = buildModelResultView(cached);
      top.addView(resTv);
      top.addView(buildModelTestButton(resTv, baseEt, keyEt, mName, testResults));
      top.addView(buildModelDeleteButton(mName, models, renderModels));
      rowM.addView(top);
      modelListBox.addView(rowM);
   }

   private LinearLayout buildModelRowBox() {
      LinearLayout rowM = new LinearLayout(this.activity);
      rowM.setOrientation(1);
      rowM.setBackgroundResource(drawable.bg_edit);
      rowM.setPadding(this.dp(10), this.dp(8), this.dp(10), this.dp(8));
      LinearLayout.LayoutParams rmlp = new LinearLayout.LayoutParams(-1, -2);
      rmlp.setMargins(0, this.dp(4), 0, 0);
      rowM.setLayoutParams(rmlp);
      return rowM;
   }

   private CheckBox buildModelCheckbox(String mName, final Set<String> checkedModels) {
      CheckBox cb = new CheckBox(this.activity);
      cb.setChecked(checkedModels.contains(mName));
      cb.setOnCheckedChangeListener((b, on) -> {
         if (on) checkedModels.add(mName); else checkedModels.remove(mName);
      });
      return cb;
   }

   private TextView buildModelNameView(String mName) {
      TextView name = new TextView(this.activity);
      name.setText(GmProviderText.modelName(mName));
      name.setTextColor(this.col(color.text));
      name.setTextSize(12.0F);
      return name;
   }

   private TextView buildModelResultView(String cached) {
      TextView resTv = new TextView(this.activity);
      resTv.setText(cached == null ? "" : cached);
      resTv.setTextSize(10.0F);
      resTv.setTextColor(cached != null && cached.startsWith("✅") ? this.col(color.accent) : this.col(color.danger));
      resTv.setPadding(0, 0, this.dp(6), 0);
      return resTv;
   }

   private Button buildModelTestButton(final TextView resTv, final EditText baseEt, final EditText keyEt,
                                      final String mName, final Map<String, String> testResults) {
      Button testBtn = this.ghostButton(GmProviderText.testButton());
      testBtn.setOnClickListener((v) -> {
         resTv.setText(GmProviderText.testingPlaceholder());
         resTv.setTextColor(this.col(color.muted));
         String bu = baseEt.getText().toString().trim();
         String ak = keyEt.getText().toString().trim();
         (new Thread(() -> {
            String r = AiClient.testModel(bu, ak, mName);
            this.ui.post(() -> {
               testResults.put(mName, r);
               resTv.setText(r);
               resTv.setTextColor(r.startsWith("✅") ? this.col(color.accent) : this.col(color.danger));
            });
         })).start();
      });
      return testBtn;
   }

   private Button buildModelDeleteButton(final String mName, final List<String> models,
                                       final Runnable[] renderModels) {
      Button del = this.ghostButton(GmProviderText.deleteModelIcon());
      del.setTextColor(this.col(color.danger));
      del.setOnClickListener((v) -> this.confirmDanger(GmProviderText.deleteModelTitle(),
              GmProviderText.deleteModelMessage(mName),
              () -> {
                 models.remove(mName);
                 renderModels[0].run();
              }));
      return del;
   }

   private void buildBatchRow(LinearLayout form, final List<String> models,
                              final Set<String> checkedModels, final Runnable[] renderModels) {
      LinearLayout batchRow = new LinearLayout(this.activity);
      batchRow.setOrientation(0);
      batchRow.setGravity(8388613);
      LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(-1, -2);
      brlp.setMargins(0, this.dp(4), 0, 0);
      batchRow.setLayoutParams(brlp);
      final Button selectAll = this.ghostButton(GmProviderText.selectAll());
      batchRow.addView(selectAll);
      Button delChecked = this.ghostButton(GmProviderText.deleteChecked());
      delChecked.setTextColor(this.col(color.danger));
      LinearLayout.LayoutParams dclp = new LinearLayout.LayoutParams(-2, -2);
      dclp.setMarginStart(this.dp(6));
      batchRow.addView(delChecked, dclp);
      form.addView(batchRow);
      selectAll.setOnClickListener((v) -> {
         boolean allChecked = !models.isEmpty() && checkedModels.containsAll(models);
         checkedModels.clear();
         if (!allChecked) checkedModels.addAll(models);
         renderModels[0].run();
         selectAll.setText(allChecked ? GmProviderText.selectAll() : GmProviderText.selectNone());
      });
      delChecked.setOnClickListener((v) -> {
         if (checkedModels.isEmpty()) {
            this.showToast(GmProviderText.needChecked());
            return;
         }
         final int n = checkedModels.size();
         this.confirmDanger(GmProviderText.deleteCheckedTitle(n),
                 GmProviderText.deleteCheckedMessage(n, new ArrayList<String>(checkedModels)),
                 () -> {
                    models.removeAll(checkedModels);
                    checkedModels.clear();
                    selectAll.setText(GmProviderText.selectAll());
                    renderModels[0].run();
                 });
      });
   }

   private void buildAddModelRow(LinearLayout form, final List<String> models, final Runnable[] renderModels) {
      LinearLayout addRow = new LinearLayout(this.activity);
      addRow.setOrientation(0);
      addRow.setGravity(16);
      LinearLayout.LayoutParams arlp = new LinearLayout.LayoutParams(-1, -2);
      arlp.setMargins(0, this.dp(8), 0, 0);
      addRow.setLayoutParams(arlp);
      EditText oneModelEt = new EditText(this.activity);
      oneModelEt.setHint(GmProviderText.modelInputHint());
      oneModelEt.setBackgroundResource(drawable.bg_edit);
      oneModelEt.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
      oneModelEt.setTextColor(this.col(color.text));
      oneModelEt.setHintTextColor(this.col(color.muted));
      oneModelEt.setTextSize(12.0F);
      addRow.addView(oneModelEt, new LinearLayout.LayoutParams(0, -2, 1.0F));
      Button addOne = this.primaryButton(GmProviderText.addShort(), this.col(color.onAccent));
      LinearLayout.LayoutParams aolp = new LinearLayout.LayoutParams(-2, -2);
      aolp.setMarginStart(this.dp(6));
      addOne.setOnClickListener((v) -> {
         String m = oneModelEt.getText().toString().trim();
         if (m.isEmpty()) {
            this.showToast(GmProviderText.needModelName());
         } else if (models.contains(m)) {
            this.showToast(GmProviderText.modelExists());
         } else {
            models.add(m);
            oneModelEt.setText("");
            renderModels[0].run();
         }
      });
      addRow.addView(addOne, aolp);
      form.addView(addRow);
   }

   private void buildFetchButton(LinearLayout form, final List<String> models, final Runnable[] renderModels,
                                 final EditText baseEt, final EditText keyEt) {
      Button fetchBtn = this.primaryButton(GmProviderText.fetchModels(), this.col(color.accent));
      fetchBtn.setBackgroundResource(drawable.btn_secondary);
      LinearLayout.LayoutParams fblp = new LinearLayout.LayoutParams(-1, -2);
      fblp.setMargins(0, this.dp(8), 0, 0);
      fetchBtn.setOnClickListener((v) -> {
         String bu = baseEt.getText().toString().trim();
         String ak = keyEt.getText().toString().trim();
         if (bu.isEmpty()) {
            this.showToast(GmProviderText.needBaseUrl());
         } else {
            this.showToast(GmProviderText.fetchingModels());
            (new Thread(() -> {
               try {
                  List<String> fetched = AiClient.fetchModelList(bu, ak);
                  this.ui.post(() -> this.showModelPicker(fetched, models, renderModels[0]));
               } catch (Exception e) {
                  String msg = e.getMessage() == null ? String.valueOf(e) : e.getMessage();

                  this.ui.post(() -> {
                     if (msg.contains("\n")) {
                        LinearLayout errBox = this.dialogBox(GmProviderText.fetchFailedTitle(), msg);
                        Button okBtn = this.primaryButton(GmProviderText.gotIt(), this.col(color.onAccent));
                        LinearLayout.LayoutParams oblp = new LinearLayout.LayoutParams(-2, -2);
                        oblp.gravity = 8388613;
                        oblp.setMargins(0, this.dp(14), 0, 0);
                        errBox.addView(okBtn, oblp);
                        Dialog errDlg = this.showDialog(errBox);
                        okBtn.setOnClickListener((x) -> errDlg.dismiss());
                     } else {
                        this.showToast(GmProviderText.fetchFailedToast(msg));
                     }
                  });
               }

            })).start();
         }
      });
      form.addView(fetchBtn, fblp);
   }

   private void buildTestAllButton(LinearLayout form, final List<String> models,
                                   final Map<String, String> testResults, final Runnable[] renderModels,
                                   final EditText baseEt, final EditText keyEt) {
      Button testAllBtn = this.primaryButton(GmProviderText.testAll(), this.col(color.accent));
      testAllBtn.setBackgroundResource(drawable.btn_secondary);
      LinearLayout.LayoutParams tblp = new LinearLayout.LayoutParams(-1, -2);
      tblp.setMargins(0, this.dp(8), 0, 0);
      testAllBtn.setOnClickListener((v) -> {
         if (models.isEmpty()) {
            this.showToast(GmProviderText.noModels());
         } else {
            String bu = baseEt.getText().toString().trim();
            String ak = keyEt.getText().toString().trim();
            this.showToast(GmProviderText.testingCount(models.size()));
            (new Thread(() -> {
               for (String mName : new ArrayList<String>(models)) {
                  String r = AiClient.testModel(bu, ak, mName);
                  this.ui.post(() -> {
                     testResults.put(mName, r);
                     renderModels[0].run();
                  });
               }

               this.ui.post(() -> this.showToast(GmProviderText.testDone()));
            })).start();
         }
      });
      form.addView(testAllBtn, tblp);
   }

   private void saveProvider(AppDatabase.GmProvider existing, boolean isNew, EditText nameEt, EditText baseEt,
                             EditText keyEt, List<String> models, Dialog dlg) {
      String nm = nameEt.getText().toString().trim();
      String bu = baseEt.getText().toString().trim();
      if (!nm.isEmpty() && !bu.isEmpty()) {
         StringBuilder msb = new StringBuilder();

         for (String m : models) {
            if (msb.length() > 0) {
               msb.append("\n");
            }

            msb.append(m);
         }

         String modelsStr = msb.toString();
         if (isNew) {
            this.db.insertGmProvider(nm, bu, keyEt.getText().toString().trim(), modelsStr);
         } else {
            String oldBase = existing.baseUrl;
            String newKey = keyEt.getText().toString().trim();
            existing.name = nm;
            existing.baseUrl = bu;
            existing.apiKey = newKey;
            existing.models = modelsStr;
            this.db.updateGmProvider(existing);

            int touched = this.db.syncGmMembersByBaseUrl(oldBase, bu, newKey);
            if (touched > 0) {
               this.showToast(GmProviderText.savedSynced(touched));
            }
         }

         dlg.dismiss();
         if (this.providerEditorDone != null) {
            this.providerEditorDone.run();
         } else {
            this.showProviderManager();
         }

      } else {
         this.showToast(GmProviderText.needNameAndBase());
      }
   }

}
