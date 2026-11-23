package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 管理员（群主）的模型 / 思考档位设置弹窗。 */
final class GmAdminModelPanel {

   interface Host {
      long currentRoomId();
      AppSettings settings();
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmAdminModelPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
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
   private void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                     int currentIndex, java.util.function.IntConsumer onPick) {
      kit.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
   }

   private void settingsSectionLabel(LinearLayout parent, String text) {
      TextView t = new TextView(this.activity);
      t.setText(text);
      t.setTextColor(this.col(color.accent));
      t.setTextSize(12.0F);
      t.setTypeface((Typeface) null, 1);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.setMargins(0, this.dp(14), 0, 0);
      parent.addView(t, lp);
   }

   private String providerNameOf(String baseUrl) {
      return GmProviderNames.of(this.db, baseUrl);
   }

   void showAdminModelPicker() {
      final long roomId = this.h.currentRoomId();
      final AppDatabase.GmAdminConfig[] cfg = new AppDatabase.GmAdminConfig[]{
              this.db.getGmAdminConfig(roomId)};


      android.content.SharedPreferences legacy = this.activity.getSharedPreferences("vc_admin", 0);
      String lb = legacy.getString("adminBase", "").trim();
      if (cfg[0].baseUrl.isEmpty() && !lb.isEmpty()) {
         cfg[0].baseUrl = lb;
         cfg[0].apiKey = legacy.getString("adminKey", "").trim();
         cfg[0].model = legacy.getString("adminModel", "").trim();
         this.db.setGmAdminConfig(cfg[0]);
         legacy.edit().remove("adminBase").remove("adminKey").remove("adminModel").apply();
      }

      LinearLayout card = buildAdminModelCard();

      ScrollView sv = buildAdminScroll();
      LinearLayout box = buildAdminBox(sv);

      addAdminModelHeader(box);

      AdminModelViews mv = addAdminModelRows(box, cfg);

      AdminThinkViews tv = addAdminThinkRows(box, cfg);

      wireAdminThink(tv.thinkBtn, tv.think, tv.syncThink);
      wireAdminThinkFollow(tv.thinkFollow, tv.think, tv.syncThink);
      wireAdminPickProvider(mv.pickProv, cfg, mv.modelVal, mv.modelSub);
      wireAdminModelFollow(mv.follow, cfg, mv.modelVal, mv.modelSub);

      card.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1.0F));

      Button[] btns = buildAdminModelFooter(card);
      Button ok = btns[0];
      Button cancel = btns[1];

      Dialog dlg = this.showDialogWide(card);
      wireAdminModelDialog(dlg, ok, cancel, cfg, tv.think);
   }

   private static final class AdminModelViews {
      final TextView modelVal;
      final TextView modelSub;
      final Button pickProv;
      final Button follow;
      AdminModelViews(TextView modelVal, TextView modelSub, Button pickProv, Button follow) {
         this.modelVal = modelVal;
         this.modelSub = modelSub;
         this.pickProv = pickProv;
         this.follow = follow;
      }
   }

   private static final class AdminThinkViews {
      final int[] think;
      final Button thinkBtn;
      final Runnable syncThink;
      final Button thinkFollow;
      AdminThinkViews(int[] think, Button thinkBtn, Runnable syncThink, Button thinkFollow) {
         this.think = think;
         this.thinkBtn = thinkBtn;
         this.syncThink = syncThink;
         this.thinkFollow = thinkFollow;
      }
   }

   private LinearLayout buildAdminModelCard() {
      LinearLayout card = new LinearLayout(this.activity);
      card.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      card.setBackground(bg);
      card.setPadding(this.dp(16), this.dp(14), this.dp(16), this.dp(12));
      return card;
   }

   private ScrollView buildAdminScroll() {
      ScrollView sv = new ScrollView(this.activity);
      return sv;
   }

   private LinearLayout buildAdminBox(ScrollView sv) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      sv.addView(box);
      return box;
   }

   private void addAdminModelHeader(LinearLayout box) {
      TextView h = new TextView(this.activity);
      h.setText(GmAdminPageText.settingsButton());
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface) null, 1);
      box.addView(h);

      TextView tip = new TextView(this.activity);
      tip.setVisibility(android.view.View.GONE);
      tip.setTextColor(this.col(color.muted));
      tip.setTextSize(11.0F);
      tip.setLineSpacing((float) this.dp(3), 1.0F);
      tip.setPadding(0, this.dp(6), 0, this.dp(2));
      box.addView(tip);
   }

   private AdminModelViews addAdminModelRows(LinearLayout box, AppDatabase.GmAdminConfig[] cfg) {
      this.settingsSectionLabel(box, GmAdminModelText.modelSection());
      String modelShown = cfg[0].model.isEmpty()
              ? GmAdminModelText.followMainModel(this.h.settings().model)
              : cfg[0].model;
      final TextView modelVal = new TextView(this.activity);
      modelVal.setText(modelShown);
      modelVal.setTextColor(this.col(color.text));
      modelVal.setTextSize(13.0F);
      modelVal.setPadding(0, this.dp(2), 0, 0);
      box.addView(modelVal);
      final TextView modelSub = new TextView(this.activity);
      modelSub.setText(cfg[0].baseUrl.isEmpty()
              ? GmAdminModelText.providerFollowMain()
              : GmAdminModelText.providerDetail(this.providerNameOf(cfg[0].baseUrl), cfg[0].baseUrl));
      modelSub.setTextColor(this.col(color.muted));
      modelSub.setTextSize(10.0F);
      modelSub.setLineSpacing((float) this.dp(2), 1.0F);
      modelSub.setPadding(0, this.dp(2), 0, 0);
      box.addView(modelSub);

      LinearLayout modelRow = new LinearLayout(this.activity);
      modelRow.setOrientation(0);
      modelRow.setPadding(0, this.dp(8), 0, 0);
      Button pickProv = this.primaryButton(GmAdminModelText.pickProviderButton(), this.col(color.onAccent));
      pickProv.setTextSize(12.0F);
      modelRow.addView(pickProv);
      Button follow = this.ghostButton(GmAdminModelText.followMainModelShort());
      follow.setTextSize(12.0F);
      LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-2, -2);
      flp.setMarginStart(this.dp(8));
      modelRow.addView(follow, flp);
      box.addView(modelRow);
      return new AdminModelViews(modelVal, modelSub, pickProv, follow);
   }

   private AdminThinkViews addAdminThinkRows(LinearLayout box, AppDatabase.GmAdminConfig[] cfg) {
      this.settingsSectionLabel(box, GmAdminModelText.thinkSection());
      final int[] think = new int[]{cfg[0].thinkLevel};
      final Button thinkBtn = this.ghostButton("");
      thinkBtn.setTextSize(12.0F);
      thinkBtn.setTextColor(this.col(color.accent));
      Runnable syncThink = () -> {
         String nm = think[0] < 0
                 ? GmAdminModelText.thinkFollowMainDetail(GmText.thinkNameOf(this.h.settings().thinkLevel, this.h.settings()))
                 : ReasoningNegotiator.levelName(think[0]);
         thinkBtn.setText(GmAdminModelText.thinkExpanded(nm));
      };
      syncThink.run();
      LinearLayout thinkRow = new LinearLayout(this.activity);
      thinkRow.setOrientation(0);
      thinkRow.setPadding(0, this.dp(6), 0, 0);
      thinkRow.addView(thinkBtn);
      Button thinkFollow = this.ghostButton(GmAdminModelText.followMainModelShort());
      thinkFollow.setTextSize(12.0F);
      LinearLayout.LayoutParams tflp = new LinearLayout.LayoutParams(-2, -2);
      tflp.setMarginStart(this.dp(8));
      thinkRow.addView(thinkFollow, tflp);
      box.addView(thinkRow);
      TextView thinkHint = new TextView(this.activity);
      thinkHint.setVisibility(android.view.View.GONE);
      thinkHint.setTextColor(this.col(color.muted));
      thinkHint.setTextSize(10.0F);
      thinkHint.setLineSpacing((float) this.dp(2), 1.0F);
      thinkHint.setPadding(0, this.dp(4), 0, 0);
      box.addView(thinkHint);
      return new AdminThinkViews(think, thinkBtn, syncThink, thinkFollow);
   }

   private void wireAdminThink(final Button thinkBtn, final int[] think, final Runnable syncThink) {
      thinkBtn.setOnClickListener((v) -> {
         String[] names = ReasoningNegotiator.levelNames();
         String[] icons = new String[]{"\u26a1", "\ud83d\udca4", "\ud83e\udde0", "\ud83d\udd2c",
                 "\ud83d\udd2c", "\ud83d\ude80"};
         String[] descs = GmAdminModelText.thinkDescriptions();
         String[] items = new String[names.length];
         for (int i = 0; i < names.length; ++i) items[i] = icons[i] + " " + names[i];
         this.showStyledListPicker((View) null, GmAdminModelText.thinkPickerTitle(),
                 items, descs, think[0] < 0 ? -1 : think[0], (chosen) -> {
                    think[0] = chosen;
                    syncThink.run();
                 });
      });
   }

   private void wireAdminThinkFollow(Button thinkFollow, final int[] think, final Runnable syncThink) {
      thinkFollow.setOnClickListener((v) -> {
         think[0] = -1;
         syncThink.run();
      });
   }

   private void wireAdminPickProvider(Button pickProv, final AppDatabase.GmAdminConfig[] cfg,
                                     final TextView modelVal, final TextView modelSub) {
      pickProv.setOnClickListener((v) -> {
         List<AppDatabase.GmProvider> providers = this.db.listGmProviders();
         if (providers.isEmpty()) {
            this.showToast(GmAdminModelText.noProvidersToast());
            return;
         }
         String[] names = new String[providers.size()];
         String[] subs = new String[providers.size()];
         for (int i = 0; i < providers.size(); ++i) {
            AppDatabase.GmProvider p = providers.get(i);
            names[i] = GmAdminModelText.providerItem(p.name);
            subs[i] = GmAdminModelText.providerSub(p.baseUrl, p.modelList().size());
         }
         this.showStyledListPicker((View) null, GmAdminModelText.providerPickerTitle(), names, subs, -1, (which) -> {
            AppDatabase.GmProvider p = providers.get(which);
            List<String> models = p.modelList();
            if (models.isEmpty()) {

               cfg[0].baseUrl = p.baseUrl;
               cfg[0].apiKey = p.apiKey == null ? "" : p.apiKey;
               this.db.setGmAdminConfig(cfg[0]);
               modelVal.setText(cfg[0].model.isEmpty()
                       ? GmAdminModelText.followMainModelShort() : cfg[0].model);
               modelSub.setText(GmAdminModelText.providerDetail(p.name, p.baseUrl));
               this.showToast(GmAdminModelText.noModelsToast());
               return;
            }
            String[] arr = models.toArray(new String[0]);
            String[] msubs = new String[arr.length];
            for (int i = 0; i < msubs.length; ++i) msubs[i] = "";
            this.showStyledListPicker((View) null, GmAdminModelText.modelPickerTitle(p.name), arr, msubs, -1, (mi) -> {
               cfg[0].baseUrl = p.baseUrl;
               cfg[0].apiKey = p.apiKey == null ? "" : p.apiKey;
               cfg[0].model = arr[mi];
               this.db.setGmAdminConfig(cfg[0]);
               modelVal.setText(arr[mi]);
               modelSub.setText(GmAdminModelText.providerDetail(p.name, p.baseUrl));
            });
         });
      });
   }

   private void wireAdminModelFollow(Button follow, final AppDatabase.GmAdminConfig[] cfg,
                                     final TextView modelVal, final TextView modelSub) {
      follow.setOnClickListener((v) -> {
         cfg[0].baseUrl = "";
         cfg[0].apiKey = "";
         cfg[0].model = "";
         this.db.setGmAdminConfig(cfg[0]);
         modelVal.setText(GmAdminModelText.followMainModel(this.h.settings().model));
         modelSub.setText(GmAdminModelText.providerFollowMain());
      });
   }

   private Button[] buildAdminModelFooter(LinearLayout card) {
      LinearLayout row = new LinearLayout(this.activity);
      row.setOrientation(0);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(8), 0, 0);
      row.setLayoutParams(rlp);
      Button ok = this.primaryButton(GmShellText.saveLabel(), this.col(color.onAccent));
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      LinearLayout.LayoutParams clp3 = new LinearLayout.LayoutParams(-2, -2);
      clp3.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      row.addView(cancel, clp3);
      card.addView(row);
      return new Button[]{ok, cancel};
   }

   private void wireAdminModelDialog(Dialog dlg, Button ok, Button cancel,
                                      final AppDatabase.GmAdminConfig[] cfg, final int[] think) {
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {

         cfg[0].contextLimit = GroupChatManager.ADMIN_CONTEXT_FIXED;
         cfg[0].thinkLevel = think[0];
         this.db.setGmAdminConfig(cfg[0]);
         dlg.dismiss();
         this.showToast(GmAdminModelText.savedToast());
      });
   }
}
