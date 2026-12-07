package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 角色编辑弹窗：字段装配、服务商/模型选择、思考档位与保存。 */
final class GmMemberEditorPanel {

   private final GmMemberPanel.Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmMemberEditorPanel(GmMemberPanel.Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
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
   private EditText field(LinearLayout parent, String label, String value, String hint) {
      return kit.field(parent, label, value, hint);
   }
   private void attachPasswordToggleGM(EditText et) { kit.attachPasswordToggleGM(et); }
   private Dialog showDialogWide(View box) { return kit.showDialogWide(box); }
   private void showStyledThinkPicker(View anchor, int current, java.util.function.IntConsumer onPick) {
      kit.showStyledThinkPicker(anchor, current, onPick);
   }

   void showMemberEditor(AppDatabase.GmMember existing) {
      boolean isNew = existing == null;
      MemberEditorShell shell = buildMemberEditorShell(isNew);
      LinearLayout box = shell.box;
      MemberEditorFields f = addMemberEditorFields(shell.form, existing, isNew);
      Button[] btns = buildMemberEditorFooter(box, shell.sv);
      Dialog dlg = this.showDialogWide(box);
      wireMemberEditor(dlg, btns[0], btns[1], f, existing, isNew);
      dlg.show();
   }

   private static final class MemberEditorShell {
      final LinearLayout box;
      final ScrollView sv;
      final LinearLayout form;
      MemberEditorShell(LinearLayout box, ScrollView sv, LinearLayout form) {
         this.box = box;
         this.sv = sv;
         this.form = form;
      }
   }

   private static final class MemberEditorFields {
      final EditText nameEt;
      final EditText avatarEt;
      final EditText descEt;
      final EditText promptEt;
      final EditText baseEt;
      final EditText keyEt;
      final EditText modelEt;
      final EditText quotaEt;
      final Switch searchSw;
      final int[] thinkLevel;
      MemberEditorFields(EditText nameEt, EditText avatarEt, EditText descEt, EditText promptEt,
                         EditText baseEt, EditText keyEt, EditText modelEt, EditText quotaEt,
                         Switch searchSw, int[] thinkLevel) {
         this.nameEt = nameEt;
         this.avatarEt = avatarEt;
         this.descEt = descEt;
         this.promptEt = promptEt;
         this.baseEt = baseEt;
         this.keyEt = keyEt;
         this.modelEt = modelEt;
         this.quotaEt = quotaEt;
         this.searchSw = searchSw;
         this.thinkLevel = thinkLevel;
      }
   }

   private MemberEditorShell buildMemberEditorShell(boolean isNew) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(18), this.dp(18), this.dp(14));
      TextView h = new TextView(this.activity);
      h.setText(GmMemberText.editorTitle(isNew));
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface(null, Typeface.BOLD);
      box.addView(h);
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout form = new LinearLayout(this.activity);
      form.setOrientation(LinearLayout.VERTICAL);
      sv.addView(form);
      return new MemberEditorShell(box, sv, form);
   }

   private MemberEditorFields addMemberEditorFields(LinearLayout form, AppDatabase.GmMember existing,
                                                    boolean isNew) {
      EditText nameEt = this.field(form, GmMemberText.nameLabel(), isNew ? "" : existing.name, GmMemberText.nameHint());
      EditText avatarEt = this.field(form, GmMemberText.avatarLabel(),
            isNew ? GmMemberText.defaultAvatar() : existing.avatar, GmMemberText.avatarHint());
      EditText descEt = this.field(form, GmMemberText.descLabel(), isNew ? "" : existing.roleDesc, GmMemberText.descHint());
      EditText promptEt = this.field(form, GmMemberText.promptLabel(), isNew ? "" : existing.prompt, GmMemberText.promptHint());
      EditText baseEt = this.field(form, GmMemberText.baseLabel(),
            isNew ? this.h.settings().chatBaseUrl : existing.baseUrl, GmMemberText.baseHint());
      EditText keyEt = this.field(form, GmMemberText.keyLabel(),
            isNew ? this.h.settings().chatApiKey : existing.apiKey, GmMemberText.keyHint());

      this.attachPasswordToggleGM(keyEt);
      EditText modelEt = this.field(form, GmMemberText.modelLabel(),
            isNew ? this.h.settings().chatModel : existing.model, GmMemberText.modelHint());
      EditText quotaEt = this.field(form, GmMemberText.quotaLabel(),
            isNew ? GmMemberText.quotaDefault() : String.valueOf(existing.maxMsgs), GmMemberText.quotaHint());
      addMemberPickRow(form, baseEt, keyEt, modelEt);
      int[] thinkLevel = addMemberThinkRow(form, existing, isNew);
      Switch searchSw = addMemberSearchSwitch(form, existing, isNew);
      return new MemberEditorFields(nameEt, avatarEt, descEt, promptEt, baseEt, keyEt, modelEt, quotaEt,
                                     searchSw, thinkLevel);
   }

   private void addMemberPickRow(LinearLayout form, EditText baseEt, EditText keyEt, EditText modelEt) {
      LinearLayout pickRow = new LinearLayout(this.activity);
      pickRow.setOrientation(LinearLayout.HORIZONTAL);
      pickRow.setGravity(16);
      LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(-1, -2);
      prlp.setMargins(0, this.dp(12), 0, 0);
      pickRow.setLayoutParams(prlp);
      Button provDrop = this.primaryButton(GmMemberText.providerDrop(), this.col(color.onAccent));
      provDrop.setBackgroundResource(drawable.btn_secondary);
      provDrop.setTextColor(this.col(color.accent));
      provDrop.setOnClickListener((v) -> this.h.pickProviderForRole(baseEt, keyEt, modelEt));
      pickRow.addView(provDrop, new LinearLayout.LayoutParams(0, -2, 1.0F));
      Button modelDrop = this.primaryButton(GmMemberText.modelDrop(), this.col(color.onAccent));
      modelDrop.setBackgroundResource(drawable.btn_secondary);
      modelDrop.setTextColor(this.col(color.accent));
      LinearLayout.LayoutParams mdlp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      mdlp.setMarginStart(this.dp(8));
      modelDrop.setOnClickListener((v) -> {
         String cur = baseEt.getText().toString().trim();
         AppDatabase.GmProvider matched = null;

         for(AppDatabase.GmProvider gp : this.db.listGmProviders()) {
            if (gp.baseUrl != null && gp.baseUrl.trim().equals(cur)) {
               matched = gp;
               break;
            }
         }

         if (matched == null) {
            List<AppDatabase.GmProvider> all = this.db.listGmProviders();
            if (all.isEmpty()) {
               this.showToast(GmMemberText.noProviders());
               return;
            }

            matched = (AppDatabase.GmProvider)all.get(0);
            baseEt.setText(matched.baseUrl);
            keyEt.setText(matched.apiKey == null ? "" : matched.apiKey);
         }

         this.h.pickModelForRole(matched, modelEt);
      });
      pickRow.addView(modelDrop, mdlp);
      form.addView(pickRow);
   }

   private int[] addMemberThinkRow(LinearLayout form, AppDatabase.GmMember existing, boolean isNew) {
      int[] thinkLevel = new int[]{isNew ? ReasoningNegotiator.LEVEL_LOW : existing.thinkLevel};
      TextView thinkBtn = new TextView(this.activity);
      Runnable updateThinkLabel = () -> {
         String[] names = ReasoningNegotiator.levelNames();
         thinkBtn.setText(GmMemberText.thinkRow(names[ReasoningNegotiator.clampLevel(thinkLevel[0])]));
      };
      updateThinkLabel.run();
      thinkBtn.setTextColor(this.col(color.text));
      thinkBtn.setTextSize(13.0F);
      thinkBtn.setBackgroundResource(drawable.bg_edit);
      thinkBtn.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));
      LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
      tlp.setMargins(0, this.dp(12), 0, 0);
      thinkBtn.setOnClickListener((v) -> this.showStyledThinkPicker(thinkBtn, thinkLevel[0], (chosen) -> {
            thinkLevel[0] = chosen;
            updateThinkLabel.run();
         }));
      form.addView(thinkBtn, tlp);
      return thinkLevel;
   }

   private Switch addMemberSearchSwitch(LinearLayout form, AppDatabase.GmMember existing, boolean isNew) {
      Switch searchSw = new Switch(this.activity);
      searchSw.setText(GmMemberText.searchLabel());
      searchSw.setTextColor(this.col(color.text));
      searchSw.setTextSize(13.0F);
      searchSw.setChecked(!isNew && existing.canSearch);
      LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(-1, -2);
      swlp.setMargins(0, this.dp(10), 0, 0);
      form.addView(searchSw, swlp);
      return searchSw;
   }

   private Button[] buildMemberEditorFooter(LinearLayout box, ScrollView sv) {
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      box.addView(sv, slp);
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(14), 0, 0);
      row.setLayoutParams(rlp);
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      row.addView(cancel);
      Button ok = this.primaryButton(GmShellText.saveLabel(), this.col(color.onAccent));
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      box.addView(row);
      return new Button[]{cancel, ok};
   }

   private void wireMemberEditor(Dialog dlg, Button cancel, Button ok, MemberEditorFields f,
                                 AppDatabase.GmMember existing, boolean isNew) {
      cancel.setOnClickListener((v) -> dlg.dismiss());
      wireMemberEditorSave(dlg, ok, f, existing, isNew);
   }

   private void wireMemberEditorSave(Dialog dlg, Button ok, MemberEditorFields f,
                                     AppDatabase.GmMember existing, boolean isNew) {
      final EditText nameEt = f.nameEt;
      final EditText avatarEt = f.avatarEt;
      final EditText descEt = f.descEt;
      final EditText promptEt = f.promptEt;
      final EditText baseEt = f.baseEt;
      final EditText keyEt = f.keyEt;
      final EditText modelEt = f.modelEt;
      final EditText quotaEt = f.quotaEt;
      final Switch searchSw = f.searchSw;
      final int[] thinkLevel = f.thinkLevel;
      ok.setOnClickListener((v) -> {
         String nm = nameEt.getText().toString().trim();
         if (nm.isEmpty()) {
            this.showToast(GmMemberText.needName());
         } else {
            int quota;
            try {
               quota = Integer.parseInt(quotaEt.getText().toString().trim());
            } catch (Exception var20) {
               quota = 0;
            }

            if (isNew) {
               long newId = this.db.insertGmMember(this.h.currentRoomId(), nm,
                     avatarEt.getText().toString().trim(), descEt.getText().toString().trim(),
                     promptEt.getText().toString().trim(), modelEt.getText().toString().trim(),
                     baseEt.getText().toString().trim(), keyEt.getText().toString().trim(),
                     searchSw.isChecked(), quota);
               AppDatabase.GmMember created = this.db.getGmMember(newId);
               if (created != null && thinkLevel[0] != 1) {
                  created.thinkLevel = thinkLevel[0];
                  this.db.updateGmMember(created);
               }

            } else {
               existing.name = nm;
               existing.avatar = avatarEt.getText().toString().trim();
               existing.roleDesc = descEt.getText().toString().trim();
               existing.prompt = promptEt.getText().toString().trim();
               existing.model = modelEt.getText().toString().trim();
               existing.baseUrl = baseEt.getText().toString().trim();
               existing.apiKey = keyEt.getText().toString().trim();
               existing.canSearch = searchSw.isChecked();
               existing.maxMsgs = quota;
               existing.thinkLevel = thinkLevel[0];

               this.db.updateGmMember(existing);
            }

            dlg.dismiss();
            this.h.showMemberManager();
         }
      });
   }
}
