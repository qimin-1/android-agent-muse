package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.data.AppDatabase;

/** 房间「参数」页：上下文/输出上限、消息上限、发言间隔、语言模式、全群规则。 */
final class GmRoomSettingsPanel {

   interface Host {
      boolean inHub();
      void setPage(int page);
      long currentRoomId();
      FrameLayout renderTarget();
      void setHeaderButtons(boolean show);
      void stopUsageTicker();
      void openRoom(long roomId);
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmRoomSettingsPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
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
   private EditText field(LinearLayout p, String l, String v, String hint) { return kit.field(p, l, v, hint); }
   private void fieldNote(LinearLayout p, String n) { kit.fieldNote(p, n); }
   private void showStyledListPicker(android.view.View anchor, String title, String[] items, String[] subs,
                                     int currentIndex, java.util.function.IntConsumer onPick) {
      kit.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
   }

   private Integer parsePositiveInt(EditText et, String fieldName, int min) {
      String raw = et.getText().toString().trim();
      try {
         int v = Integer.parseInt(raw);
         if (v < min) {
            this.showToast("「" + fieldName + "」不能小于 " + min + "（当前填的是 " + v + "），请改后重试");
            return null;
         }
         return v;
      } catch (Exception e) {
         this.showToast("「" + fieldName + "」填的不是数字（" + (raw.isEmpty() ? "空" : raw) + "），请改后重试");
         return null;
      }
   }

   private Integer parseNonNegativeInt(EditText et, String fieldName) {
      String raw = et.getText().toString().trim();
      try {
         int v = Integer.parseInt(raw);
         if (v < 0) {
            this.showToast("「" + fieldName + "」不能填负数（0 = 不限），请改后重试");
            return null;
         }
         return v;
      } catch (Exception e) {
         this.showToast("「" + fieldName + "」填的不是数字（" + (raw.isEmpty() ? "空" : raw) + "），请改后重试");
         return null;
      }
   }

   void showRoomSettings() {
      try { PhoneAwareness.noteInAppStep(this.activity, "群聊 · 房间设置"); } catch (Throwable ignored) { }
      this.h.stopUsageTicker();
      if (!this.h.inHub()) this.h.setPage(3);
      if (this.h.currentRoomId() > 0L) {
         AppDatabase.GmRoom room = this.db.getGmRoom(this.h.currentRoomId());
         if (room != null) {
            this.h.setHeaderButtons(false);
            this.h.renderTarget().removeAllViews();
            LinearLayout root = buildSettingsRoot();
            LinearLayout form = buildSettingsForm(root);
            EditText ctxEt = addContextField(form, room);
            EditText outEt = addOutputField(form, room);
            EditText totalEt = addTotalMsgsField(form, room);
            EditText intervalEt = addIntervalField(form, room);
            EditText intervalMaxEt = addIntervalMaxField(form, room);
            android.widget.Switch noIntervalSw = addNoIntervalSwitch(form, room);
            int[] langChoice = addLangPicker(form, room);
            EditText gpEt = addGlobalPromptField(form, room);
            addResetRulesButton(form, room, gpEt);
            addSaveButton(form, room, ctxEt, outEt, totalEt, intervalEt, intervalMaxEt,
                    noIntervalSw, langChoice, gpEt);
         }
      }
   }

   private LinearLayout buildSettingsRoot() {
      LinearLayout root = new LinearLayout(this.activity);
      root.setOrientation(1);
      root.setPadding(0, 0, 0, 0);
      this.h.renderTarget().addView(root, new FrameLayout.LayoutParams(-1, -1));
      return root;
   }

   private LinearLayout buildSettingsForm(LinearLayout root) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout form = new LinearLayout(this.activity);
      form.setOrientation(1);
      sv.addView(form);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      slp.setMargins(0, this.dp(8), 0, 0);
      root.addView(sv, slp);
      return form;
   }

   private EditText addContextField(LinearLayout form, AppDatabase.GmRoom room) {
      EditText ctxEt = this.field(form, "总上下文上限（token）", String.valueOf(room.contextLimit), "1000000");
      this.fieldNote(form, "整个群聊可容纳的上下文总量，默认 100 万");
      return ctxEt;
   }

   private EditText addOutputField(LinearLayout form, AppDatabase.GmRoom room) {
      EditText outEt = this.field(form, "单次输出上限（token）", String.valueOf(room.maxOutputTokens), "110000");
      this.fieldNote(form, "每个角色单次发言的最大长度，默认 11 万");
      return outEt;
   }

   private EditText addTotalMsgsField(LinearLayout form, AppDatabase.GmRoom room) {
      EditText totalEt = this.field(form, "全群消息上限（条）", String.valueOf(room.maxTotalMsgs), "0 = 不限");
      this.fieldNote(form, "0 = 不限；达到后自动结束讨论");
      return totalEt;
   }

   private EditText addIntervalField(LinearLayout form, AppDatabase.GmRoom room) {
      EditText intervalEt = this.field(form, "发言间隔 – 最短（秒）", String.valueOf(room.speakIntervalSec), "30");
      this.fieldNote(form, "两次发言之间的最短等待。所有角色在「最短~最长」之间随机取值，不再整齐地同时请求上游（更能避开并发限流）");
      return intervalEt;
   }

   private EditText addIntervalMaxField(LinearLayout form, AppDatabase.GmRoom room) {
      EditText intervalMaxEt = this.field(form, "发言间隔 – 最长（秒）", String.valueOf(room.speakIntervalMaxSec), "60");
      this.fieldNote(form, "留 0 或填得比最短小 = 不随机，按最短值固定。例：最短 30、最长 60 → 30~60 秒随机触发");
      return intervalMaxEt;
   }

   private android.widget.Switch addNoIntervalSwitch(LinearLayout form, AppDatabase.GmRoom room) {
      final android.widget.Switch noIntervalSw = new android.widget.Switch(this.activity);
      noIntervalSw.setText("不用间隔");
      noIntervalSw.setTextSize(12.5F);
      noIntervalSw.setTextColor(this.col(color.text2));
      noIntervalSw.setChecked(room.noInterval);
      LinearLayout.LayoutParams nislp = new LinearLayout.LayoutParams(-1, -2);
      nislp.setMargins(0, this.dp(14), 0, 0);
      form.addView(noIntervalSw, nislp);
      this.fieldNote(form, "打开后跳过等待，讨论节奏最快；适合不担心上游并发限流时使用");
      return noIntervalSw;
   }

   private int[] addLangPicker(LinearLayout form, AppDatabase.GmRoom room) {
      TextView langLabel = new TextView(this.activity);
      langLabel.setText("语言模式");
      langLabel.setTextColor(this.col(color.muted));
      langLabel.setTextSize(11.0F);
      LinearLayout.LayoutParams lllp = new LinearLayout.LayoutParams(-1, -2);
      lllp.setMargins(0, this.dp(14), 0, 0);
      form.addView(langLabel, lllp);
      final int[] langChoice = new int[]{room.langMode};

      final String[] langNames = new String[]{"全中文",
              "英文思考 + 英文讨论 + 中文提问（默认）",
              "英文思考 + 中文回复",
              "全英文"};
      if (langChoice[0] < 0 || langChoice[0] > 3) langChoice[0] = 1;
      Button langBtn = this.primaryButton("当前：" + langNames[Math.max(0, Math.min(3, langChoice[0]))], this.col(color.accent));
      langBtn.setBackgroundResource(drawable.btn_secondary);
      LinearLayout.LayoutParams lblp = new LinearLayout.LayoutParams(-1, -2);
      lblp.setMargins(0, this.dp(6), 0, 0);
      langBtn.setOnClickListener((v) -> this.showStyledListPicker(null, "语言模式", langNames, null, langChoice[0], (which) -> {
         langChoice[0] = which;
         langBtn.setText("当前：" + langNames[which]);
         this.showToast("已选「" + langNames[which] + "」，点「保存设置」生效");
      }));
      form.addView(langBtn, lblp);
      return langChoice;
   }

   private EditText addGlobalPromptField(LinearLayout form, AppDatabase.GmRoom room) {
      TextView gpLabel = new TextView(this.activity);
      gpLabel.setText("全群共享规则（讨论纪律，注入每个角色）");
      gpLabel.setTextColor(this.col(color.muted));
      gpLabel.setTextSize(11.0F);
      LinearLayout.LayoutParams gplp = new LinearLayout.LayoutParams(-1, -2);
      gplp.setMargins(0, this.dp(14), 0, 0);
      form.addView(gpLabel, gplp);
      EditText gpEt = new EditText(this.activity);
      gpEt.setText(room.globalPrompt == null ? "" : room.globalPrompt);
      gpEt.setBackgroundResource(drawable.bg_edit);
      gpEt.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));
      gpEt.setTextColor(this.col(color.text));
      gpEt.setHintTextColor(this.col(color.muted));
      gpEt.setTextSize(12.0F);
      gpEt.setMinLines(4);
      gpEt.setGravity(8388659);
      LinearLayout.LayoutParams gpelp = new LinearLayout.LayoutParams(-1, -2);
      gpelp.setMargins(0, this.dp(4), 0, 0);
      form.addView(gpEt, gpelp);
      return gpEt;
   }

   private void addResetRulesButton(LinearLayout form, final AppDatabase.GmRoom room, final EditText gpEt) {
      Button resetRules = this.ghostButton("恢复默认规则");
      LinearLayout.LayoutParams rrlp = new LinearLayout.LayoutParams(-2, -2);
      rrlp.setMargins(0, this.dp(6), 0, 0);
      resetRules.setOnClickListener((v) -> {

         boolean devStyle = false;
         boolean hasCompliance = false;
         for (AppDatabase.GmMember mm : this.db.listGmMembers(room.id)) {
            if ("技术文档师".equals(mm.name)) devStyle = true;
            if ("资质代办参谋".equals(mm.name) || "合规审计员".equals(mm.name)) hasCompliance = true;
         }
         gpEt.setText(!devStyle ? GroupChatManager.SCENE_GLOBAL_RULES
                 : (hasCompliance ? GroupChatManager.DEV_GLOBAL_RULES : GroupChatManager.PERSONAL_GLOBAL_RULES));
      });
      form.addView(resetRules, rrlp);
   }

   private void addSaveButton(LinearLayout form, final AppDatabase.GmRoom room, final EditText ctxEt,
                              final EditText outEt, final EditText totalEt, final EditText intervalEt,
                              final EditText intervalMaxEt, final android.widget.Switch noIntervalSw,
                              final int[] langChoice, final EditText gpEt) {
      Button save = this.primaryButton("保存设置", this.col(color.onAccent));
      LinearLayout.LayoutParams savlp = new LinearLayout.LayoutParams(-1, -2);
      savlp.setMargins(0, this.dp(16), 0, this.dp(10));
      save.setOnClickListener((v) -> {

         Integer c = this.parsePositiveInt(ctxEt, "总上下文上限", 2000);
         if (c == null) return;
         Integer t = this.parseNonNegativeInt(totalEt, "全群消息上限");
         if (t == null) return;
         Integer iv = this.parsePositiveInt(intervalEt, "发言间隔（最短）", 1);
         if (iv == null) return;
         Integer ivMax = this.parseNonNegativeInt(intervalMaxEt, "发言间隔（最长）");
         if (ivMax == null) return;
         Integer mo = this.parsePositiveInt(outEt, "单次输出上限", 256);
         if (mo == null) return;
         if (ivMax > 0 && ivMax <= iv) {
            this.showToast("「发言间隔最长」要大于最短（" + iv + " 秒）；想固定间隔就把它填 0");
            return;
         }

         this.db.updateGmRoomSettings(this.h.currentRoomId(),
                 Math.max(2000, c), Math.max(0, t), Math.max(1, iv), Math.max(256, mo));

         this.db.setGmRoomIntervalRange(this.h.currentRoomId(), iv, ivMax);

         this.db.setGmRoomNoInterval(this.h.currentRoomId(), noIntervalSw.isChecked());

         this.db.setGmRoomLangMode(this.h.currentRoomId(), langChoice[0]);
         this.db.setGmRoomGlobalPrompt(this.h.currentRoomId(), gpEt.getText().toString());

         this.showToast("已保存");
         android.util.Log.i("VC_GM", "房间设置已保存 room=" + this.h.currentRoomId()
                 + " interval=" + iv);
         if (!this.h.inHub()) this.h.openRoom(this.h.currentRoomId());
      });
      form.addView(save, savlp);
   }
}
