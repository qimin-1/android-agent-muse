package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.data.AppDatabase;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** 批量面板的成员卡：勾选、当前模型行、服务商/模型两个按钮。 */
final class GmBatchMemberCard {

   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmBatchMemberCard(android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private void showToast(String s) { kit.showToast(s); }
   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }
   private void addWithMargin(LinearLayout p, View c, int m) { kit.addWithMargin(p, c, m); }
   private void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                     int currentIndex, java.util.function.IntConsumer onPick) {
      kit.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
   }

   void addBatchMemberCards(LinearLayout list, List<AppDatabase.GmMember> members, Set<Long> checked,
                            Map<Long, String[]> modelChanges, Runnable[] render) {
      for (AppDatabase.GmMember m : members) {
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
      card.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable cb = new GradientDrawable();
      cb.setColor(isChecked ? this.col(color.accentSoft) : this.col(color.surfaceInput));
      cb.setCornerRadius((float) this.dp(10));
      cb.setStroke(this.dp(1), isChecked ? this.col(color.accent) : this.col(color.border));
      card.setBackground(cb);

      card.setPadding(this.dp(10), this.dp(7), this.dp(10), this.dp(7));
      return card;
   }

   /** 标题行：勾选框（联动 checked 并重绘）+ 头像/名字/参与状态。 */
   private LinearLayout buildBatchTitleRow(AppDatabase.GmMember m, boolean isChecked, Set<Long> checked,
                                           Runnable[] render) {
      LinearLayout row1 = new LinearLayout(this.activity);
      row1.setOrientation(LinearLayout.HORIZONTAL);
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
      name.setTypeface(null, Typeface.BOLD);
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
      row2.setOrientation(LinearLayout.HORIZONTAL);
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

   private void wireBatchProviderButton(Button provBtn, AppDatabase.GmMember m, Map<Long, String[]> modelChanges,
                                        Runnable[] render) {
      provBtn.setOnClickListener((v) -> {
         List<AppDatabase.GmProvider> providers = this.db.listGmProviders();
         if (providers.isEmpty()) {
            this.showToast(GmBatchText.noProvidersLocal());
         } else {
            String[] pn = new String[providers.size()];
            String[] ps = new String[providers.size()];

            for (int i = 0; i < providers.size(); ++i) {
               pn[i] = ((AppDatabase.GmProvider) providers.get(i)).name;
               ps[i] = GmBatchText.providerPickerSub(((AppDatabase.GmProvider) providers.get(i)).baseUrl,
                       ((AppDatabase.GmProvider) providers.get(i)).modelList().size());
            }

            this.showStyledListPicker((View) null, GmBatchText.pickProviderFor(m.name), pn, ps, -1, (which) -> {
               AppDatabase.GmProvider p = (AppDatabase.GmProvider) providers.get(which);
               String[] prev = (String[]) modelChanges.get(m.id);
               String keepModel = prev != null ? prev[2] : m.model;
               modelChanges.put(m.id, new String[]{p.baseUrl, p.apiKey == null ? "" : p.apiKey, keepModel});
               render[0].run();
               this.showToast(GmBatchText.providerChosenToast(p.name));
            });
         }
      });
   }

   private void wireBatchModelButton(Button modelBtn, AppDatabase.GmMember m, Map<Long, String[]> modelChanges,
                                     Runnable[] render) {
      modelBtn.setOnClickListener((v) -> {
         String[] pend = (String[]) modelChanges.get(m.id);
         String useBase = pend != null ? pend[0] : m.baseUrl;
         AppDatabase.GmProvider matched = null;

         for (AppDatabase.GmProvider gp : this.db.listGmProviders()) {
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
               String[] arr = (String[]) models.toArray(new String[0]);
               String[] subs = new String[arr.length];

               for (int i = 0; i < arr.length; ++i) {
                  subs[i] = "";
               }

               String curM = pend != null ? pend[2] : m.model;
               int curIdx = -1;

               for (int i = 0; i < arr.length; ++i) {
                  if (arr[i].equals(curM)) {
                     curIdx = i;
                     break;
                  }
               }

               final AppDatabase.GmMember memRef = m;
               this.showStyledListPicker((View) null, GmBatchText.pickModelFor(memRef.name, matchedRef.name), arr, subs,
                       curIdx, (which) -> {
                          String[] p2 = (String[]) modelChanges.get(memRef.id);
                          if (p2 == null) {
                             p2 = new String[]{matchedRef.baseUrl, matchedRef.apiKey == null ? "" : matchedRef.apiKey,
                                     arr[which]};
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
}