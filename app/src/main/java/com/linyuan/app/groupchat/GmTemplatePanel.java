package com.linyuan.app.groupchat;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.assistant.DevRoleLibrary;
import com.linyuan.app.assistant.TemplateLibrary;

/** 群聊模板选择：内置场景 + 自定义模板。 */
final class GmTemplatePanel {

   interface Host {
      void createRoomFromTemplate(String[] tpl);
      void createRoomFromCustomTemplate(AppDatabase.GmCustomTemplate ct);
   }

   private final Host h;
   private final Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmTemplatePanel(Host h, Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private void showToast(String s) { kit.showToast(s); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }

   void showTemplatePicker() {
      TemplatePickerShell shell = buildTemplatePickerShell();
      Dialog dlg = new Dialog(this.activity);
      addBuiltinTemplateCards(shell.list, dlg);
      addCustomTemplateCards(shell.list, dlg);
      addTemplateHowto(shell.list);
      Button cancel = buildTemplatePickerFooter(shell.card);
      applyTemplateDialogWindow(shell.card, dlg);
      cancel.setOnClickListener((v) -> dlg.dismiss());
      dlg.show();
   }

   private static final class TemplatePickerShell {
      final LinearLayout card;
      final LinearLayout list;
      TemplatePickerShell(LinearLayout card, LinearLayout list) {
         this.card = card;
         this.list = list;
      }
   }

   private TemplatePickerShell buildTemplatePickerShell() {
      LinearLayout card = new LinearLayout(this.activity);
      card.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(16));
      bg.setStroke(this.dp(1), this.col(color.border));
      card.setBackground(bg);
      card.setPadding(this.dp(16), this.dp(14), this.dp(16), this.dp(10));
      TextView h = new TextView(this.activity);
      h.setText(GmTemplateText.title());
      h.setTextColor(this.col(color.text));
      h.setTextSize(15.0F);
      h.setTypeface((Typeface)null, 1);
      card.addView(h);
      TextView tip = new TextView(this.activity);
      tip.setText(GmTemplateText.subtitle());
      tip.setTextColor(this.col(color.muted));
      tip.setTextSize(11.0F);
      tip.setPadding(0, this.dp(6), 0, this.dp(4));
      card.addView(tip);
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      sv.addView(list);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      slp.setMargins(0, this.dp(8), 0, 0);
      card.addView(sv, slp);
      return new TemplatePickerShell(card, list);
   }

   private void addBuiltinTemplateCards(LinearLayout list, Dialog dlg) {
      for(String[] tpl : TemplateLibrary.TEMPLATES) {
         LinearLayout row = new LinearLayout(this.activity);
         row.setOrientation(1);
         GradientDrawable rowBg = new GradientDrawable();
         rowBg.setColor(this.col(color.surfaceInput));
         rowBg.setCornerRadius((float)this.dp(12));
         rowBg.setStroke(this.dp(1), this.col(color.border));
         row.setBackground(rowBg);
         row.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
         TextView t = new TextView(this.activity);
         t.setText(tpl[1] + " " + tpl[0]);
         t.setTextColor(this.col(color.text));
         t.setTextSize(14.0F);
         t.setTypeface((Typeface)null, 1);
         row.addView(t);
         TextView sub = new TextView(this.activity);
         sub.setText(tpl[2]);
         sub.setTextColor(this.col(color.muted));
         sub.setTextSize(11.0F);
         sub.setLineSpacing((float)this.dp(2), 1.0F);
         sub.setPadding(0, this.dp(3), 0, 0);
         row.addView(sub);
         String rolesText = templateRolesText(tpl);
         TextView roles = new TextView(this.activity);
         roles.setText(rolesText);
         roles.setTextColor(this.col(color.accent));
         roles.setTextSize(10.0F);
         roles.setLineSpacing((float)this.dp(2), 1.0F);
         roles.setPadding(0, this.dp(5), 0, 0);
         row.addView(roles);
         row.setOnClickListener((v) -> {
            dlg.dismiss();
            this.h.createRoomFromTemplate(tpl);
         });
         LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
         rlp.setMargins(0, 0, 0, this.dp(8));
         list.addView(row, rlp);
      }
   }

   private String templateRolesText(String[] tpl) {
      return (tpl[3] == null || !tpl[3].startsWith("__DEV_")) ? summarizeTokenRoles(tpl) : summarizeDevRoles(tpl);
   }

   /** 手填角色串：「名字@阶段」逗号分隔，按阶段计数后拼一行摘要。 */
   private String summarizeTokenRoles(String[] tpl) {
      String[] toks = tpl[3].split(",");
      int core = 0;
      int mid = 0;
      int fin = 0;
      StringBuilder names = new StringBuilder();

      for(String tok : toks) {
         String tk = tok.trim();
         if (tk.isEmpty()) continue;
         int ph = 0;
         int at = tk.indexOf('@');
         if (at > 0) {
            try { ph = Integer.parseInt(tk.substring(at + 1).trim()); } catch (Exception ignored) { }
            tk = tk.substring(0, at).trim();
         }
         if (ph == 0) { ++core; } else if (ph == 1) { ++mid; } else { ++fin; }
         if (names.length() > 0) { names.append(" · "); }
         names.append(tk);
      }

      return GmTemplateText.tokenRoles(toks.length, core, mid, fin, names.toString());
   }

   /** 内置开发角色串：按 __DEV_* 选库，flat 模板说「全部参与」，其余按阶段进场。 */
   private String summarizeDevRoles(String[] tpl) {
      java.util.List<String[]> devList = "__DEV_PERSONAL__".equals(tpl[3]) ? DevRoleLibrary.personalRoles()
            : "__DEV_SOLO__".equals(tpl[3]) ? DevRoleLibrary.soloRoles()
            : "__DEV_MOBILE__".equals(tpl[3]) ? DevRoleLibrary.mobileRoles()
            : "__DEV_PC__".equals(tpl[3]) ? DevRoleLibrary.pcRoles()
            : java.util.Arrays.asList(DevRoleLibrary.DEV_ROLES);
      boolean flatTpl = "__DEV_MOBILE__".equals(tpl[3]) || "__DEV_PC__".equals(tpl[3])
              || "__DEV_PERSONAL__".equals(tpl[3]);
      int core = 0;
      int mid = 0;
      int fin = 0;
      StringBuilder names = new StringBuilder();

      for(String[] dr : devList) {
         int ph = 0;

         try {
            ph = Integer.parseInt(dr[5]);
         } catch (Exception var29) {
         }

         if (ph == 0) {
            ++core;
         } else if (ph == 1) {
            ++mid;
         } else {
            ++fin;
         }

         if (names.length() > 0) {
            names.append(" · ");
         }

         names.append(dr[0]);
      }

      return flatTpl
            ? GmTemplateText.devRolesFlat(devList.size(), names.toString())
            : GmTemplateText.devRolesStaged(devList.size(), core, mid, fin, names.toString());
   }

   private void addCustomTemplateCards(LinearLayout list, Dialog dlg) {
      java.util.List<AppDatabase.GmCustomTemplate> customTpls = this.db.listCustomTemplates();
      if (!customTpls.isEmpty()) {
         addCustomTemplateHeader(list);
         for (AppDatabase.GmCustomTemplate ct : customTpls) {
            addCustomTemplateCard(list, ct, dlg);
         }
      }
   }

   private void addCustomTemplateHeader(LinearLayout list) {
         TextView ch = new TextView(this.activity);
         ch.setText(GmTemplateText.customHeader());
         ch.setTextColor(this.col(color.muted));
         ch.setTextSize(11.0F);
         ch.setPadding(0, this.dp(8), 0, this.dp(4));
         list.addView(ch);
   }

   private void addCustomTemplateCard(LinearLayout list, AppDatabase.GmCustomTemplate ct, Dialog dlg) {
            LinearLayout crow = new LinearLayout(this.activity);
            crow.setOrientation(1);
            GradientDrawable crBg = new GradientDrawable();
            crBg.setColor(this.col(color.surfaceInput));
            crBg.setCornerRadius((float)this.dp(12));
            crBg.setStroke(this.dp(1), this.col(color.border));
            crow.setBackground(crBg);
            crow.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
            TextView ct1 = new TextView(this.activity);
            ct1.setText((ct.avatar == null || ct.avatar.isEmpty() ? "\ud83e\udde9" : ct.avatar) + " " + ct.title);
            ct1.setTextColor(this.col(color.text));
            ct1.setTextSize(14.0F);
            ct1.setTypeface((Typeface)null, 1);
            crow.addView(ct1);
            int cnt = 0;
            try { cnt = new org.json.JSONArray(ct.membersJson == null ? "[]" : ct.membersJson).length(); } catch (Exception ignored) { }
            TextView csub = new TextView(this.activity);
            csub.setText(GmTemplateText.customSubtitle(cnt));
            csub.setTextColor(this.col(color.accent));
            csub.setTextSize(10.0F);
            csub.setPadding(0, this.dp(4), 0, 0);
            crow.addView(csub);
            LinearLayout ops = new LinearLayout(this.activity);
            ops.setGravity(8388613);
            LinearLayout.LayoutParams opLp = new LinearLayout.LayoutParams(-1, -2);
            opLp.setMargins(0, this.dp(8), 0, 0);
            ops.setLayoutParams(opLp);
            Button del = this.ghostButton(GmTemplateText.deleteButton());
            del.setTextColor(this.col(color.danger));
            del.setOnClickListener((v) -> {
               StyledDialog.confirm(this.activity, GmTemplateText.deleteTitle(),
                       GmTemplateText.deleteBody(ct.title),
                       GmShellText.deleteLabel(), true,
                       () -> {
                           this.db.deleteCustomTemplate(ct.id);
                           this.showToast(GmTemplateText.deletedToast(ct.title));
                           dlg.dismiss();
                           this.showTemplatePicker();
                       });
            });
            ops.addView(del);
            crow.addView(ops);
            crow.setOnClickListener((v) -> {
               dlg.dismiss();
               this.h.createRoomFromCustomTemplate(ct);
            });
            LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(-1, -2);
            crlp.setMargins(0, 0, 0, this.dp(8));
            list.addView(crow, crlp);
   }

   private void addTemplateHowto(LinearLayout list) {
      TextView howto = new TextView(this.activity);
      howto.setVisibility(android.view.View.GONE);
      howto.setTextColor(this.col(color.muted));
      howto.setTextSize(10.0F);
      howto.setPadding(0, this.dp(2), 0, this.dp(2));
      list.addView(howto);

   }

   private Button buildTemplatePickerFooter(LinearLayout card) {
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      LinearLayout btnRow = new LinearLayout(this.activity);
      btnRow.setGravity(8388613);
      LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(-1, -2);
      brLp.setMargins(0, this.dp(6), 0, 0);
      btnRow.setLayoutParams(brLp);
      btnRow.addView(cancel);
      card.addView(btnRow);
      return cancel;
   }

   private void applyTemplateDialogWindow(LinearLayout card, Dialog dlg) {
      dlg.setContentView(card);
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int)((float)this.activity.getResources().getDisplayMetrics().widthPixels * 0.92F);
         lp.height = (int)((float)this.activity.getResources().getDisplayMetrics().heightPixels * 0.78F);
         dlg.getWindow().setAttributes(lp);
      }
   }
}
