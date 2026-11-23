package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 批量勾选：统一设参与状态、统一换模型（可多服务商分摊）、统一设思考档位。 */
final class GmBatchPanel {

   interface Host {
      boolean inHub();
      int page();
      long currentRoomId();
      List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> members);
      void showMemberManager();
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmBatchPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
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
   private void addWithMargin(LinearLayout p, View c, int m) { kit.addWithMargin(p, c, m); }
   private void addWithMarginWeight(LinearLayout p, View c, int m) { kit.addWithMarginWeight(p, c, m); }
   private Dialog showDialogWide(View box) { return kit.showDialogWide(box); }
   private void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                     int currentIndex, java.util.function.IntConsumer onPick) {
      kit.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
   }
   private void showStyledThinkPicker(View anchor, int current, java.util.function.IntConsumer onPick) {
      kit.showStyledThinkPicker(anchor, current, onPick);
   }

   void pickProviderThenModelForChecked(Set<Long> checked, List<AppDatabase.GmMember> members,
                                                Map<Long, String[]> modelChanges, Runnable[] render, TextView status) {
      List<AppDatabase.GmProvider> providers = this.db.listGmProviders();
      if (providers.isEmpty()) {
         this.showToast(GmBatchText.noProvidersGlobal());
         return;
      }
      if (providers.size() == 1) {

         this.pickModelThenAssign(providers, true, checked, members, modelChanges, render, status);
         return;
      }

      final Set<Integer> pickedProviders = new java.util.LinkedHashSet<>();
      LinearLayout box = buildProviderPickBox();
      buildProviderPickCards(box, providers, pickedProviders);
      ProviderFooter footer = buildProviderPickFooter(box);

      Dialog dlg = this.showDialogWide(box);
      wireProviderPickDialog(dlg, footer, pickedProviders, providers, checked, members, modelChanges, render, status);
   }

   private LinearLayout buildProviderPickBox() {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(16), this.dp(14), this.dp(16), this.dp(12));

      TextView h = new TextView(this.activity);
      h.setText(GmBatchText.pickTitle());
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface) null, 1);
      box.addView(h);

      TextView tip = new TextView(this.activity);
      tip.setVisibility(android.view.View.GONE);
      tip.setTextColor(this.col(color.muted));
      tip.setTextSize(11.0F);
      tip.setLineSpacing((float) this.dp(3), 1.0F);
      tip.setPadding(0, this.dp(6), 0, this.dp(4));
      box.addView(tip);
      return box;
   }

   private void buildProviderPickCards(LinearLayout box, List<AppDatabase.GmProvider> providers, Set<Integer> pickedProviders) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout listCol = new LinearLayout(this.activity);
      listCol.setOrientation(1);
      sv.addView(listCol);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      slp.setMargins(0, this.dp(8), 0, 0);

      for (int i = 0; i < providers.size(); ++i) {
         final int idx = i;
         AppDatabase.GmProvider p = providers.get(i);
         LinearLayout card = buildProviderPickCard(p, idx, pickedProviders);
         LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
         clp.setMargins(0, 0, 0, this.dp(7));
         listCol.addView(card, clp);
      }
      box.addView(sv, slp);
   }

   /** 服务商选择卡：勾选框 + 名称/模型数/地址，点卡片切换选中并重刷样式。 */
   private LinearLayout buildProviderPickCard(AppDatabase.GmProvider p, int idx, Set<Integer> pickedProviders) {
      LinearLayout card = new LinearLayout(this.activity);
      card.setOrientation(0);
      card.setGravity(16);
      card.setPadding(this.dp(10), this.dp(9), this.dp(12), this.dp(9));

      CheckBox cb = new CheckBox(this.activity);
      cb.setClickable(false);
      cb.setFocusable(false);

      LinearLayout infoCol = new LinearLayout(this.activity);
      infoCol.setOrientation(1);
      LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      icLp.setMarginStart(this.dp(8));

      TextView nameTv = new TextView(this.activity);
      nameTv.setText(GmBatchText.providerName(p.name));
      nameTv.setTextColor(this.col(color.text));
      nameTv.setTextSize(13.5F);
      nameTv.setTypeface((Typeface) null, 1);
      infoCol.addView(nameTv);

      TextView metaTv = new TextView(this.activity);
      metaTv.setText(GmBatchText.providerCardMeta(p.modelList().size(), p.baseUrl));
      metaTv.setTextColor(this.col(color.muted));
      metaTv.setTextSize(10.5F);
      metaTv.setPadding(0, this.dp(2), 0, 0);
      infoCol.addView(metaTv);

      card.addView(cb, new LinearLayout.LayoutParams(-2, -2));
      card.addView(infoCol, icLp);

      final boolean[] on = {false};
      styleProviderPickCard(card, on[0]);
      card.setOnClickListener((v) -> {
         on[0] = !on[0];
         cb.setChecked(on[0]);
         if (on[0]) pickedProviders.add(idx);
         else pickedProviders.remove(idx);
         styleProviderPickCard(card, on[0]);
      });
      return card;
   }

   private ProviderFooter buildProviderPickFooter(LinearLayout box) {
      LinearLayout row = new LinearLayout(this.activity);
      row.setOrientation(0);
      row.setGravity(8388613);
      Button ok = this.primaryButton(GmBatchText.nextButton(), this.col(color.onAccent));
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(-2, -2);
      clp2.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      row.addView(cancel, clp2);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(10), 0, 0);
      box.addView(row, rlp);
      return new ProviderFooter(ok, cancel);
   }

   private void wireProviderPickDialog(Dialog dlg, ProviderFooter footer, Set<Integer> pickedProviders,
                                       List<AppDatabase.GmProvider> providers, Set<Long> checked,
                                       List<AppDatabase.GmMember> members, Map<Long, String[]> modelChanges,
                                       Runnable[] render, TextView status) {
      Button ok = footer.ok;
      Button cancel = footer.cancel;
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {
         if (pickedProviders.isEmpty()) {
            this.showToast(GmBatchText.pickAtLeastOne());
            return;
         }
         List<AppDatabase.GmProvider> picked = new ArrayList<>();
         for (int i : pickedProviders) picked.add(providers.get(i));
         dlg.dismiss();
         this.pickModelThenAssign(picked, picked.size() > 1, checked, members, modelChanges, render, status);
      });
   }

   private static final class ProviderFooter {
      final Button ok;
      final Button cancel;

      ProviderFooter(Button ok, Button cancel) {
         this.ok = ok;
         this.cancel = cancel;
      }
   }

   private void styleProviderPickCard(LinearLayout card, boolean selected) {
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(selected ? color.accentSoft : color.surfaceInput));
      bg.setCornerRadius((float) this.dp(12));
      bg.setStroke(this.dp(1), this.col(selected ? color.accent : color.border));
      card.setBackground(bg);
   }

   private void pickModelThenAssign(List<AppDatabase.GmProvider> picked, boolean multiMode,
                                    Set<Long> checked, List<AppDatabase.GmMember> members,
                                    Map<Long, String[]> modelChanges, Runnable[] render, TextView status) {
      List<String> models;
      if (multiMode) {

         models = new ArrayList<>(picked.get(0).modelList());
         for (int i = 1; i < picked.size(); ++i) {
            models.retainAll(picked.get(i).modelList());
         }
         if (models.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (AppDatabase.GmProvider p : picked) {
               if (sb.length() > 0) sb.append(GmBatchText.joinSep());
               sb.append(p.name);
            }
            this.showToast(GmBatchText.noCommonModel(sb.toString()));
            return;
         }
      } else {
         models = picked.get(0).modelList();
         if (models.isEmpty()) {
            this.showToast(GmBatchText.providerNoModels());
            return;
         }
      }
      java.util.Collections.sort(models);

      String title = multiMode
              ? GmBatchText.commonModelTitle(picked.size())
              : GmBatchText.singleModelTitle(picked.get(0).name);
      String[] arr = models.toArray(new String[0]);
      String[] subs = new String[arr.length];
      for (int i = 0; i < arr.length; ++i) subs[i] = "";

      this.showStyledListPicker((View) null, title, arr, subs, -1, (m) -> {
         String model = arr[m];
         long[] ids = new long[checked.size()];
         int k = 0;
         for (AppDatabase.GmMember mem : members) {
            if (checked.contains(mem.id)) ids[k++] = mem.id;
         }

         int n = 0;
         for (long id : ids) {
            AppDatabase.GmProvider p = picked.get(n % picked.size());
            modelChanges.put(id, new String[]{p.baseUrl, p.apiKey == null ? "" : p.apiKey, model});
            ++n;
         }

         this.showToast(GmBatchText.assignedToast(n, model, picked.size()));
         render[0].run();
         status.setText(this.hintForBatch(checked.size(), modelChanges.size()));
      });
   }

   void showBatchPanel() {
      if (this.h.currentRoomId() > 0L) {

         List<AppDatabase.GmMember> members = this.h.orderMembersForRound(this.db.listGmMembers(this.h.currentRoomId()));
         if (members.isEmpty()) {
            this.showToast(GmBatchText.noMembers());
         } else {
            Set<Long> checked = new HashSet();
            Map<Long, String[]> modelChanges = new HashMap();
            LinearLayout box = buildBatchBox();
            addBatchHeader(box);
            Button[] tools = addBatchTools(box);
            Button selAll = tools[0];
            Button selActive = tools[1];
            Button selInactive = tools[2];
            LinearLayout list = addBatchList(box);
            Dialog dlg = new Dialog(this.activity);

            dlg.setOnDismissListener((d) -> { if (this.h.inHub() || this.h.page() == 2) { this.h.showMemberManager(); } });
            TextView status = createBatchStatus();
            Runnable[] render = new Runnable[1];
            render[0] = () -> {
               list.removeAllViews();

               addBatchMemberCards(list, members, checked, modelChanges, render);

               status.setText(this.hintForBatch(checked.size(), modelChanges.size()));
            };
            render[0].run();
            wireBatchSelectTools(selAll, selActive, selInactive, checked, members, render);

            attachBatchStatus(box, status);

            Button saveModels = addBatchSaveButton(box);
            Button[] activeRow = addBatchActiveRow(box);
            Button setActive = activeRow[0];
            Button setInactive = activeRow[1];
            Button batchModel = addBatchModelButton(box);
            wireBatchModel(batchModel, checked, members, modelChanges, render, status);
            Button batchThink = addBatchThinkButton(box);
            wireBatchThink(batchThink, checked, members, render);
            Button close = addBatchCloseRow(box);
            applyBatchWindow(dlg, box);

            wireBatchClose(close, dlg);
            wireBatchActive(setActive, setInactive, checked, members, render);
            wireBatchSave(saveModels, modelChanges, members, render);
            dlg.show();
         }
      }
   }

   private LinearLayout buildBatchBox() {
         LinearLayout box = new LinearLayout(this.activity);
         box.setOrientation(1);
         GradientDrawable bg = new GradientDrawable();
         bg.setColor(this.col(color.surface));
         bg.setCornerRadius((float)this.dp(20));
         bg.setStroke(this.dp(1), this.col(color.border));
         box.setBackground(bg);
         box.setPadding(this.dp(16), this.dp(14), this.dp(16), this.dp(12));
      return box;
   }

   private void addBatchHeader(LinearLayout box) {
         TextView h = new TextView(this.activity);
         h.setText(GmBatchText.header());
         h.setTextColor(this.col(color.text));
         h.setTextSize(16.0F);
         h.setTypeface((Typeface)null, 1);
         box.addView(h);
   }

   private Button[] addBatchTools(LinearLayout box) {
         LinearLayout tools = new LinearLayout(this.activity);
         LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
         tlp.setMargins(0, this.dp(10), 0, 0);
         tools.setLayoutParams(tlp);
         Button selAll = this.ghostButton(GmBatchText.selectAll());
         Button selActive = this.ghostButton(GmBatchText.selectActive());
         Button selInactive = this.ghostButton(GmBatchText.selectInactive());
         tools.addView(selAll, new LinearLayout.LayoutParams(0, -2, 1.0F));
         this.addWithMarginWeight(tools, selActive, 8);
         this.addWithMarginWeight(tools, selInactive, 8);
         box.addView(tools);
      return new Button[]{selAll, selActive, selInactive};
   }

   private LinearLayout addBatchList(LinearLayout box) {
         ScrollView sv = new ScrollView(this.activity);
         LinearLayout list = new LinearLayout(this.activity);
         list.setOrientation(1);
         sv.addView(list);
         LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
         slp.setMargins(0, this.dp(10), 0, 0);
         box.addView(sv, slp);
      return list;
   }

   private TextView createBatchStatus() {
         TextView status = new TextView(this.activity);
         status.setTextColor(this.col(color.muted));
         status.setTextSize(11.0F);
         status.setPadding(0, this.dp(6), 0, 0);
      return status;
   }

   private void addBatchMemberCards(LinearLayout list, List<AppDatabase.GmMember> members, Set<Long> checked, Map<Long, String[]> modelChanges, Runnable[] render) {
      for(AppDatabase.GmMember m : members) {
         addBatchMemberCard(list, m, checked, modelChanges, render);
      }
   }

   private void addBatchMemberCard(LinearLayout list, AppDatabase.GmMember m, Set<Long> checked, Map<Long, String[]> modelChanges, Runnable[] render) {
      boolean isChecked = checked.contains(m.id);
      LinearLayout card = buildBatchCardFrame(isChecked);
      card.addView(buildBatchTitleRow(m, isChecked, checked, render));
      card.addView(buildBatchCurrentLine(m, modelChanges));
      card.addView(buildBatchButtonsRow(m, modelChanges, render));
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, this.dp(2), 0, this.dp(6));
      list.addView(card, clp);
   }

   /** 成员卡：选中态底色 + 圆角 + 内边距。 */
   private LinearLayout buildBatchCardFrame(boolean isChecked) {
      LinearLayout card = new LinearLayout(this.activity);
      card.setOrientation(1);
      GradientDrawable cb = new GradientDrawable();
      cb.setColor(isChecked ? this.col(color.accentSoft) : this.col(color.surfaceInput));
      cb.setCornerRadius((float)this.dp(10));
      cb.setStroke(this.dp(1), isChecked ? this.col(color.accent) : this.col(color.border));
      card.setBackground(cb);

      card.setPadding(this.dp(10), this.dp(7), this.dp(10), this.dp(7));
      return card;
   }

   /** 标题行：勾选框（联动 checked 并重绘）+ 头像/名字/参与状态。 */
   private LinearLayout buildBatchTitleRow(AppDatabase.GmMember m, boolean isChecked, Set<Long> checked,
                                           Runnable[] render) {
      LinearLayout row1 = new LinearLayout(this.activity);
      row1.setOrientation(0);
      row1.setGravity(16);
      CheckBox cb2 = new CheckBox(this.activity);
      cb2.setChecked(isChecked);
      cb2.setOnCheckedChangeListener((b, v) -> {
         if (v) {
            checked.add(m.id);
         } else {
            checked.remove(m.id);
         }

         render[0].run();
      });
      row1.addView(cb2);
      TextView name = new TextView(this.activity);
      name.setText(GmBatchText.memberName(m.avatar == null ? "" : m.avatar, m.name, m.active));
      name.setTextColor(this.col(color.text));
      name.setTextSize(13.0F);
      name.setTypeface((Typeface)null, 1);
      row1.addView(name);
      return row1;
   }

   /** 当前模型行：显示 pending 或已存模型，改了未保存时用强调色。 */
   private TextView buildBatchCurrentLine(AppDatabase.GmMember m, Map<Long, String[]> modelChanges) {
      String[] pending = (String[])modelChanges.get(m.id);
      String curModel = pending != null ? pending[2] : m.model;
      if (pending != null) {
         String var10000 = pending[0];
      } else {
         String var25 = m.baseUrl;
      }

      TextView cur = new TextView(this.activity);
      cur.setText(GmBatchText.currentModel(curModel, pending != null));
      cur.setTextColor(pending != null ? this.col(color.searchAccent) : this.col(color.muted));
      cur.setTextSize(10.5F);
      cur.setPadding(this.dp(30), this.dp(2), 0, 0);
      return cur;
   }

   /** 按钮行：服务商 + 模型两个半宽按钮。 */
   private LinearLayout buildBatchButtonsRow(AppDatabase.GmMember m, Map<Long, String[]> modelChanges,
                                             Runnable[] render) {
      LinearLayout row2 = new LinearLayout(this.activity);
      row2.setOrientation(0);
      LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(-1, -2);
      r2lp.setMargins(this.dp(30), this.dp(4), 0, 0);
      row2.setLayoutParams(r2lp);
      Button provBtn = this.primaryButton(GmBatchText.providerButton(), this.col(color.accent));
      provBtn.setBackgroundResource(drawable.btn_secondary);
      provBtn.setTextSize(11.0F);
      provBtn.setPadding(this.dp(8), this.dp(6), this.dp(8), this.dp(6));
      wireBatchProviderButton(provBtn, m, modelChanges, render);
      row2.addView(provBtn, new LinearLayout.LayoutParams(0, -2, 1.0F));
      Button modelBtn = this.primaryButton(GmBatchText.modelButton(), this.col(color.accent));
      modelBtn.setBackgroundResource(drawable.btn_secondary);
      modelBtn.setTextSize(11.0F);
      modelBtn.setPadding(this.dp(8), this.dp(6), this.dp(8), this.dp(6));
      wireBatchModelButton(modelBtn, m, modelChanges, render);
      this.addWithMargin(row2, modelBtn, 12);
      LinearLayout.LayoutParams r2wrap = new LinearLayout.LayoutParams(-1, -2);
      r2wrap.setMargins(this.dp(30), this.dp(4), 0, this.dp(1));
      row2.setLayoutParams(r2wrap);
      return row2;
   }

   private void wireBatchProviderButton(Button provBtn, AppDatabase.GmMember m, Map<Long, String[]> modelChanges, Runnable[] render) {
      provBtn.setOnClickListener((v) -> {
         List<AppDatabase.GmProvider> providers = this.db.listGmProviders();
         if (providers.isEmpty()) {
            this.showToast(GmBatchText.noProvidersLocal());
         } else {
            String[] pn = new String[providers.size()];
            String[] ps = new String[providers.size()];

            for(int i = 0; i < providers.size(); ++i) {
               pn[i] = ((AppDatabase.GmProvider)providers.get(i)).name;
               ps[i] = GmBatchText.providerPickerSub(((AppDatabase.GmProvider)providers.get(i)).baseUrl,
                       ((AppDatabase.GmProvider)providers.get(i)).modelList().size());
            }

            this.showStyledListPicker((View)null, GmBatchText.pickProviderFor(m.name), pn, ps, -1, (which) -> {
               AppDatabase.GmProvider p = (AppDatabase.GmProvider)providers.get(which);
               String[] prev = (String[])modelChanges.get(m.id);
               String keepModel = prev != null ? prev[2] : m.model;
               modelChanges.put(m.id, new String[]{p.baseUrl, p.apiKey == null ? "" : p.apiKey, keepModel});
               render[0].run();
               this.showToast(GmBatchText.providerChosenToast(p.name));
            });
         }
      });
   }

   private void wireBatchModelButton(Button modelBtn, AppDatabase.GmMember m, Map<Long, String[]> modelChanges, Runnable[] render) {
      modelBtn.setOnClickListener((v) -> {
         String[] pend = (String[])modelChanges.get(m.id);
         String useBase = pend != null ? pend[0] : m.baseUrl;
         AppDatabase.GmProvider matched = null;

         for(AppDatabase.GmProvider gp : this.db.listGmProviders()) {
            if (gp.baseUrl != null && gp.baseUrl.trim().equals(useBase == null ? "" : useBase.trim())) {
               matched = gp;
               break;
            }
         }

         final AppDatabase.GmProvider matchedRef = matched;
         if (matchedRef == null) {
            this.showToast(GmBatchText.pickProviderFirst());
         } else {
            List<String> models = matchedRef.modelList();
            if (models.isEmpty()) {
               this.showToast(GmBatchText.providerNoSavedModels());
            } else {
               String[] arr = (String[])models.toArray(new String[0]);
               String[] subs = new String[arr.length];

               for(int i = 0; i < arr.length; ++i) {
                  subs[i] = "";
               }

               String curM = pend != null ? pend[2] : m.model;
               int curIdx = -1;

               for(int i = 0; i < arr.length; ++i) {
                  if (arr[i].equals(curM)) {
                     curIdx = i;
                     break;
                  }
               }

               final AppDatabase.GmMember memRef = m;
               this.showStyledListPicker((View)null, GmBatchText.pickModelFor(memRef.name, matchedRef.name), arr, subs, curIdx, (which) -> {
                  String[] p2 = (String[])modelChanges.get(memRef.id);
                  if (p2 == null) {
                     p2 = new String[]{matchedRef.baseUrl, matchedRef.apiKey == null ? "" : matchedRef.apiKey, arr[which]};
                  } else {
                     p2 = new String[]{p2[0], p2[1], arr[which]};
                  }

                  modelChanges.put(memRef.id, p2);
                  render[0].run();
               });
            }
         }
      });
   }

   private void wireBatchSelectTools(Button selAll, Button selActive, Button selInactive, Set<Long> checked, List<AppDatabase.GmMember> members, Runnable[] render) {
      selAll.setOnClickListener((v) -> {
         checked.clear();
         for(AppDatabase.GmMember m : members) {
            checked.add(m.id);
         }

         render[0].run();
      });
      selActive.setOnClickListener((v) -> {
         checked.clear();

         for(AppDatabase.GmMember m : members) {
            if (m.active) {
               checked.add(m.id);
            }
         }

         render[0].run();
      });
      selInactive.setOnClickListener((v) -> {
         checked.clear();

         for(AppDatabase.GmMember m : members) {
            if (!m.active) {
               checked.add(m.id);
            }
         }

         render[0].run();
      });
   }

   private void attachBatchStatus(LinearLayout box, TextView status) {
      box.addView(status);
   }

   private Button addBatchSaveButton(LinearLayout box) {
      Button saveModels = this.primaryButton(GmBatchText.saveModelsButton(), this.col(color.onAccent));
      saveModels.setTextSize(11.0F);
      saveModels.setPadding(this.dp(12), this.dp(7), this.dp(12), this.dp(7));
      LinearLayout.LayoutParams smLp = new LinearLayout.LayoutParams(-1, -2);
      smLp.setMargins(0, this.dp(6), 0, 0);
      box.addView(saveModels, smLp);
      return saveModels;
   }

   private Button[] addBatchActiveRow(LinearLayout box) {
      LinearLayout rowActive = new LinearLayout(this.activity);
      rowActive.setOrientation(0);
      LinearLayout.LayoutParams raLp = new LinearLayout.LayoutParams(-1, -2);
      raLp.setMargins(0, this.dp(5), 0, 0);
      Button setActive = this.primaryButton(GmBatchText.setActiveButton(), this.col(color.onAccent));
      setActive.setTextSize(11.0F);
      setActive.setPadding(this.dp(10), this.dp(7), this.dp(10), this.dp(7));
      Button setInactive = this.ghostButton(GmBatchText.setInactiveButton());
      setInactive.setTextSize(11.0F);
      setInactive.setPadding(this.dp(10), this.dp(7), this.dp(10), this.dp(7));
      rowActive.addView(setActive, new LinearLayout.LayoutParams(0, -2, 1.0F));
      LinearLayout.LayoutParams siLp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      siLp.setMarginStart(this.dp(6));
      rowActive.addView(setInactive, siLp);
      box.addView(rowActive, raLp);
      return new Button[]{setActive, setInactive};
   }

   private Button addBatchModelButton(LinearLayout box) {
      Button batchModel = this.ghostButton(GmBatchText.batchModelButton());
      batchModel.setTextColor(this.col(color.accent));
      batchModel.setTextSize(11.0F);
      batchModel.setPadding(this.dp(12), this.dp(7), this.dp(12), this.dp(7));
      LinearLayout.LayoutParams bmLp = new LinearLayout.LayoutParams(-1, -2);
      bmLp.setMargins(0, this.dp(5), 0, 0);
      box.addView(batchModel, bmLp);
      return batchModel;
   }

   private void wireBatchModel(Button batchModel, Set<Long> checked, List<AppDatabase.GmMember> members, Map<Long, String[]> modelChanges, Runnable[] render, TextView status) {
      batchModel.setOnClickListener((v) -> {
         if (checked.isEmpty()) {
            this.showToast(GmBatchText.selectFirst());
         } else {
            this.pickProviderThenModelForChecked(checked, members, modelChanges, render, status);
         }
      });
   }

   private Button addBatchThinkButton(LinearLayout box) {
      Button batchThink = this.ghostButton(GmBatchText.batchThinkButton());
      batchThink.setTextColor(this.col(color.accent));
      batchThink.setTextSize(11.0F);
      batchThink.setPadding(this.dp(12), this.dp(7), this.dp(12), this.dp(7));
      LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(-1, -2);
      btLp.setMargins(0, this.dp(5), 0, 0);
      box.addView(batchThink, btLp);
      return batchThink;
   }

   private void wireBatchThink(Button batchThink, Set<Long> checked, List<AppDatabase.GmMember> members, Runnable[] render) {
      batchThink.setOnClickListener((v) -> {
         if (checked.isEmpty()) {
            this.showToast(GmBatchText.selectFirst());
         } else {
            this.showStyledThinkPicker(batchThink, 1, (chosen) -> {
               int n = 0;

               for(AppDatabase.GmMember m : members) {
                  if (checked.contains(m.id)) {
                     m.thinkLevel = chosen;
                     this.db.updateGmMember(m);
                     ++n;
                  }
               }

               String[] tn = ReasoningNegotiator.levelNames();
               this.showToast(GmBatchText.thinkSetToast(n, tn[ReasoningNegotiator.clampLevel(chosen)]));

               render[0].run();
            });
         }
      });
   }

   private Button addBatchCloseRow(LinearLayout box) {
      LinearLayout rowClose = new LinearLayout(this.activity);
      rowClose.setGravity(8388613);
      LinearLayout.LayoutParams rcLp = new LinearLayout.LayoutParams(-1, -2);
      rcLp.setMargins(0, this.dp(5), 0, 0);
      Button close = this.ghostButton(GmShellText.closeLabel());
      close.setTextSize(11.0F);
      close.setPadding(this.dp(10), this.dp(6), this.dp(10), this.dp(6));
      rowClose.addView(close);
      box.addView(rowClose, rcLp);
      return close;
   }

   private void applyBatchWindow(Dialog dlg, LinearLayout box) {
      dlg.setContentView(box);
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int)((float)this.activity.getResources().getDisplayMetrics().widthPixels * 0.94F);

         lp.height = (int)((float)this.activity.getResources().getDisplayMetrics().heightPixels * 0.92F);
         dlg.getWindow().setAttributes(lp);
      }
   }

   private void wireBatchClose(Button close, Dialog dlg) {
      close.setOnClickListener((v) -> dlg.dismiss());
   }

   private void wireBatchActive(Button setActive, Button setInactive, Set<Long> checked, List<AppDatabase.GmMember> members, Runnable[] render) {
      setActive.setOnClickListener((v) -> {
         if (checked.isEmpty()) {
            this.showToast(GmBatchText.selectFirst());
         } else {
            int n = 0;

            for(AppDatabase.GmMember m : members) {
               if (checked.contains(m.id)) {
                  this.db.setGmMemberActive(m.id, true);
                  m.active = true;

                  ++n;
               }
            }

            this.showToast(GmBatchText.activeSetToast(n));

            render[0].run();
         }
      });
      setInactive.setOnClickListener((v) -> {
         if (checked.isEmpty()) {
            this.showToast(GmBatchText.selectFirst());
         } else {
            int n = 0;

            for(AppDatabase.GmMember m : members) {
               if (checked.contains(m.id)) {
                  this.db.setGmMemberActive(m.id, false);
                  m.active = false;
                  ++n;
               }
            }

            this.showToast(GmBatchText.inactiveSetToast(n));
            render[0].run();
         }
      });
   }

   private void wireBatchSave(Button saveModels, Map<Long, String[]> modelChanges, List<AppDatabase.GmMember> members, Runnable[] render) {
      saveModels.setOnClickListener((v) -> {
         if (modelChanges.isEmpty()) {
            this.showToast(GmBatchText.nothingChanged());
         } else {
            int n = 0;

            for(AppDatabase.GmMember m : members) {
               String[] ch = (String[])modelChanges.get(m.id);
               if (ch != null) {
                  m.baseUrl = ch[0];
                  m.apiKey = ch[1];
                  m.model = ch[2];
                  this.db.updateGmMember(m);
                  ++n;
               }
            }

            modelChanges.clear();
            this.showToast(GmBatchText.modelsSavedToast(n));

            render[0].run();
         }
      });
   }

   private String hintForBatch(int checkedCount, int changedCount) {
      return GmBatchText.hint(checkedCount, changedCount);
   }
}
