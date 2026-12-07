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
   private final GmBatchPicker picker;
   private final GmBatchMemberCard cards;

   GmBatchPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
      this.picker = new GmBatchPicker(activity, db, kit);
      this.cards = new GmBatchMemberCard(activity, db, kit);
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
      this.picker.pickProviderThenModelForChecked(checked, members, modelChanges, render, status);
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

               this.cards.addBatchMemberCards(list, members, checked, modelChanges, render);

               status.setText(GmBatchText.hint(checked.size(), modelChanges.size()));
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
            this.picker.pickProviderThenModelForChecked(checked, members, modelChanges, render, status);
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

}
