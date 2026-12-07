package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 批量换模型的服务商选择、模型选择与分摊赋值。 */
final class GmBatchPicker {

   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmBatchPicker(android.app.Activity activity, AppDatabase db, GmUiKit kit) {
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
   private void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                     int currentIndex, java.util.function.IntConsumer onPick) {
      kit.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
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
      box.setOrientation(LinearLayout.VERTICAL);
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
      h.setTypeface(null, Typeface.BOLD);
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
      listCol.setOrientation(LinearLayout.VERTICAL);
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
      card.setOrientation(LinearLayout.HORIZONTAL);
      card.setGravity(16);
      card.setPadding(this.dp(10), this.dp(9), this.dp(12), this.dp(9));

      CheckBox cb = new CheckBox(this.activity);
      cb.setClickable(false);
      cb.setFocusable(false);

      LinearLayout infoCol = new LinearLayout(this.activity);
      infoCol.setOrientation(LinearLayout.VERTICAL);
      LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      icLp.setMarginStart(this.dp(8));

      TextView nameTv = new TextView(this.activity);
      nameTv.setText(GmBatchText.providerName(p.name));
      nameTv.setTextColor(this.col(color.text));
      nameTv.setTextSize(13.5F);
      nameTv.setTypeface(null, Typeface.BOLD);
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
         if (on[0]) {
            pickedProviders.add(idx);
         } else {
            pickedProviders.remove(idx);
         }
         styleProviderPickCard(card, on[0]);
      });
      return card;
   }

   private ProviderFooter buildProviderPickFooter(LinearLayout box) {
      LinearLayout row = new LinearLayout(this.activity);
      row.setOrientation(LinearLayout.HORIZONTAL);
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
         for (int i : pickedProviders) {
            picked.add(providers.get(i));
         }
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
               if (sb.length() > 0) {
                  sb.append(GmBatchText.joinSep());
               }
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
      for (int i = 0; i < arr.length; ++i) {
         subs[i] = "";
      }

      this.showStyledListPicker((View) null, title, arr, subs, -1, (m) ->
              assignModel(arr[m], picked, checked, members, modelChanges, render, status));
   }

   private void assignModel(String model, List<AppDatabase.GmProvider> picked, Set<Long> checked,
                            List<AppDatabase.GmMember> members, Map<Long, String[]> modelChanges,
                            Runnable[] render, TextView status) {
      long[] ids = new long[checked.size()];
      int k = 0;
      for (AppDatabase.GmMember mem : members) {
         if (checked.contains(mem.id)) {
            ids[k++] = mem.id;
         }
      }

      int n = 0;
      for (long id : ids) {
         AppDatabase.GmProvider p = picked.get(n % picked.size());
         modelChanges.put(id, new String[]{p.baseUrl, p.apiKey == null ? "" : p.apiKey, model});
         ++n;
      }

      this.showToast(GmBatchText.assignedToast(n, model, picked.size()));
      render[0].run();
      status.setText(GmBatchText.hint(checked.size(), modelChanges.size()));
   }
}