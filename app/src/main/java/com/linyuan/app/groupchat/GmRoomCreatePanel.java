package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 建群入口：新建空白群聊、把当前群存为模板、复制群聊。 */
final class GmRoomCreatePanel {

   interface Host {
      android.app.Activity activity();
      AppDatabase db();
      long currentRoomId();
      void showToast(String text);
      void openRoom(long roomId);
      void showRoomList();
      void showRoleLibraryPicker();
      Dialog showDialogWide(android.view.View box);
   }

   private final Host h;
   private final android.app.Activity activity;
   private final GmUiKit kit;

   GmRoomCreatePanel(Host h, android.app.Activity activity, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }

      void promptNewRoom() {
      EditText input = buildRoomInput();
      LinearLayout box = buildRoomBox(input);
      LinearLayout row = buildRoomButtonRow();
      Button cancel = addRoomCancelButton(row);
      Button ok = addRoomCreateButton(row);
      box.addView(row);
      Dialog dlg = createRoomDialog(box);
      wireRoomDialog(dlg, input, cancel, ok);
      dlg.show();
   }

   private EditText buildRoomInput() {
      EditText input = new EditText(this.activity);
      input.setHint(GmRoomCreateText.nameHint());
      input.setBackgroundResource(drawable.bg_edit);
      input.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));
      input.setTextColor(this.col(color.text));
      input.setHintTextColor(this.col(color.muted));
      return input;
   }

   private LinearLayout buildRoomBox(EditText input) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      box.setPadding(this.dp(18), this.dp(18), this.dp(18), this.dp(12));
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      TextView h = new TextView(this.activity);
      h.setText(GmRoomCreateText.newRoomTitle());
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface)null, 1);
      box.addView(h);
      TextView hSub = new TextView(this.activity);
      hSub.setVisibility(android.view.View.GONE);
      hSub.setTextColor(this.col(color.muted));
      hSub.setTextSize(12.0F);
      LinearLayout.LayoutParams hsLp = new LinearLayout.LayoutParams(-1, -2);
      hsLp.setMargins(0, this.dp(6), 0, 0);
      box.addView(hSub, hsLp);
      LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
      ilp.setMargins(0, this.dp(12), 0, 0);
      box.addView(input, ilp);
      return box;
   }

   private LinearLayout buildRoomButtonRow() {
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(14), 0, 0);
      row.setLayoutParams(rlp);
      return row;
   }

   private Button addRoomCancelButton(LinearLayout row) {
      Button cancel = new Button(this.activity);
      cancel.setText(GmShellText.cancelLabel());
      cancel.setTextColor(this.col(color.muted));
      cancel.setTextSize(13.0F);
      cancel.setAllCaps(false);
      cancel.setBackgroundResource(drawable.btn_ghost);
      cancel.setMinHeight(0);
      row.addView(cancel);
      return cancel;
   }

   private Button addRoomCreateButton(LinearLayout row) {
      Button ok = new Button(this.activity);
      ok.setText(GmRoomCreateText.createButton());
      ok.setTextColor(this.col(color.onAccent));
      ok.setTextSize(13.0F);
      ok.setAllCaps(false);
      ok.setBackgroundResource(drawable.btn_primary);
      ok.setMinHeight(0);
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      return ok;
   }

   private Dialog createRoomDialog(LinearLayout box) {
      Dialog dlg = new Dialog(this.activity);
      dlg.setContentView(box);
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int)((float)this.activity.getResources().getDisplayMetrics().widthPixels * 0.88F);
         dlg.getWindow().setAttributes(lp);
      }
      return dlg;
   }

   private void wireRoomDialog(final Dialog dlg, EditText input, Button cancel, Button ok) {
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {
         String name = input.getText().toString().trim();
         if (name.isEmpty()) {
            name = GmRoomCreateText.defaultRoomName();
         }

         long rid = this.h.db().insertGmRoom(name, 1000000, 0, 30, "");
         dlg.dismiss();
         if (rid <= 0L) { this.h.showToast(GmRoomCreateText.createFailed()); return; }
         this.h.openRoom(rid);
         this.h.showToast(GmRoomCreateText.createdToast());
         this.h.showRoleLibraryPicker();
      });
   }

      void saveRoomAsTemplate() {
      if (this.h.currentRoomId() <= 0L) { this.h.showToast(GmRoomCreateText.needRoomFirst()); return; }
      final List<AppDatabase.GmMember> members = this.h.db().listGmMembers(this.h.currentRoomId());
      if (members.isEmpty()) { this.h.showToast(GmRoomCreateText.noMembersToSave()); return; }
      AppDatabase.GmRoom room = this.h.db().getGmRoom(this.h.currentRoomId());
      final String roomPrompt = (room == null || room.globalPrompt == null) ? "" : room.globalPrompt;
      final EditText et = buildTemplateNameInput(room);
      LinearLayout box = buildTemplateBox();
      addTemplateTitle(box);
      addTemplateSub(box);
      addTemplateMemberChip(box, members);
      addTemplateNameField(box, et);
      LinearLayout row = buildTemplateRow();
      Button cancel = addTemplateCancel(row);
      Button ok = addTemplateSave(row);
      box.addView(row);
      Dialog dlg = createTemplateDialog(box);
      wireTemplateActions(dlg, et, cancel, ok, members, roomPrompt);
      dlg.show();
   }

   private EditText buildTemplateNameInput(AppDatabase.GmRoom room) {
      final EditText et = new EditText(this.activity);
      et.setText((room == null || room.title == null) ? GmRoomCreateText.defaultTemplateName() : room.title);
      et.setSelectAllOnFocus(true);
      et.setSingleLine(true);
      et.setTextColor(this.col(color.text));
      et.setHintTextColor(this.col(color.muted));
      et.setTextSize(15.0F);
      et.setBackgroundResource(drawable.bg_edit);
      et.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));
      return et;
   }

   private LinearLayout buildTemplateBox() {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      box.setPadding(this.dp(20), this.dp(20), this.dp(20), this.dp(14));
      GradientDrawable boxBg = new GradientDrawable();
      boxBg.setColor(this.col(color.surface));
      boxBg.setCornerRadius((float)this.dp(20));
      boxBg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(boxBg);
      return box;
   }

   private void addTemplateTitle(LinearLayout box) {
      TextView h = new TextView(this.activity);
      h.setText(GmRoomCreateText.templateTitle());
      h.setTextColor(this.col(color.text));
      h.setTextSize(17.0F);
      h.setTypeface((Typeface)null, 1);
      box.addView(h);
   }

   private void addTemplateSub(LinearLayout box) {
      TextView sub = new TextView(this.activity);
      sub.setVisibility(android.view.View.GONE);
      sub.setTextColor(this.col(color.muted));
      sub.setTextSize(12.5F);
      LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
      subLp.setMargins(0, this.dp(6), 0, 0);
      box.addView(sub, subLp);
   }

   private void addTemplateMemberChip(LinearLayout box, List<AppDatabase.GmMember> members) {
      TextView chip = new TextView(this.activity);
      chip.setText(GmRoomCreateText.templateMemberChip(members.size()));
      chip.setTextColor(this.col(color.accent));
      chip.setTextSize(12.0F);
      chip.setPadding(this.dp(10), this.dp(5), this.dp(10), this.dp(5));
      GradientDrawable chipBg = new GradientDrawable();
      chipBg.setColor(0);
      chipBg.setCornerRadius((float)this.dp(20));
      chipBg.setStroke(this.dp(1), this.col(color.accent));
      chip.setBackground(chipBg);
      LinearLayout chipWrap = new LinearLayout(this.activity);
      chipWrap.setOrientation(0);
      chipWrap.addView(chip);
      LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(-1, -2);
      chipLp.setMargins(0, this.dp(12), 0, 0);
      box.addView(chipWrap, chipLp);
   }

   private void addTemplateNameField(LinearLayout box, EditText et) {
      LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
      ilp.setMargins(0, this.dp(12), 0, 0);
      box.addView(et, ilp);
   }

   private LinearLayout buildTemplateRow() {
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(16), 0, 0);
      row.setLayoutParams(rlp);
      return row;
   }

   private Button addTemplateCancel(LinearLayout row) {
      Button cancel = new Button(this.activity);
      cancel.setText(GmShellText.cancelLabel());
      cancel.setTextColor(this.col(color.muted));
      cancel.setTextSize(13.0F);
      cancel.setAllCaps(false);
      cancel.setBackgroundResource(drawable.btn_ghost);
      cancel.setMinHeight(0);
      row.addView(cancel);
      return cancel;
   }

   private Button addTemplateSave(LinearLayout row) {
      Button ok = new Button(this.activity);
      ok.setText(GmRoomCreateText.saveTemplateButton());
      ok.setTextColor(this.col(color.onAccent));
      ok.setTextSize(13.0F);
      ok.setAllCaps(false);
      ok.setBackgroundResource(drawable.btn_primary);
      ok.setMinHeight(0);
      LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(-2, -2);
      okLp.setMarginStart(this.dp(8));
      row.addView(ok, okLp);
      return ok;
   }

   private Dialog createTemplateDialog(LinearLayout box) {
      final Dialog dlg = new Dialog(this.activity);
      dlg.setContentView(box);
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams wlp = dlg.getWindow().getAttributes();
         wlp.width = (int)((float)this.activity.getResources().getDisplayMetrics().widthPixels * 0.88F);
         dlg.getWindow().setAttributes(wlp);
      }
      return dlg;
   }

   private void wireTemplateActions(final Dialog dlg, EditText et, Button cancel, Button ok,
                                    final List<AppDatabase.GmMember> members, final String roomPrompt) {
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {
         String name = et.getText().toString().trim();
         if (name.isEmpty()) name = GmRoomCreateText.defaultTemplateName();
         try {
            org.json.JSONArray arr = new org.json.JSONArray();
            for (AppDatabase.GmMember m : members) {
               org.json.JSONObject o = new org.json.JSONObject();
               o.put("name", m.name);
               o.put("avatar", m.avatar == null ? "" : m.avatar);
               o.put("roleDesc", m.roleDesc == null ? "" : m.roleDesc);
               o.put("prompt", m.prompt == null ? "" : m.prompt);
               o.put("canSearch", m.canSearch);
               o.put("phase", m.phase);
               o.put("thinkLevel", m.thinkLevel);
               o.put("active", m.active);
               arr.put(o);
            }
            String avatar = members.get(0).avatar;
            if (avatar == null || avatar.isEmpty()) avatar = "\ud83e\udde9";
            long id = this.h.db().insertCustomTemplate(name, avatar, arr.toString(), roomPrompt);
            this.h.showToast(id > 0 ? GmRoomCreateText.templateSaved(name) : GmRoomCreateText.saveFailed());
            dlg.dismiss();
         } catch (Exception e) {
            this.h.showToast(GmRoomCreateText.saveFailedDetail(e.getMessage()));
         }
      });
   }

      void promptDuplicateRoom(AppDatabase.GmRoom src) {
      String baseTitle = src.title != null && !src.title.isEmpty() ? src.title : GmRoomCreateText.defaultRoomName();
      EditText input = duplicateInput(baseTitle);
      LinearLayout box = duplicateBox(input);
      Button[] buttons = duplicateButtons(box);
      Dialog dlg = this.h.showDialogWide(box);
      wireDuplicateDialog(dlg, input, buttons[0], buttons[1], src, baseTitle);
      dlg.show();
   }

      /** 复制对话框的名称输入框：预填「原名-副本」，光标放到末尾。 */
      private EditText duplicateInput(String baseTitle) {
      EditText input = new EditText(this.activity);
      input.setText(GmRoomCreateText.copyName(baseTitle));
      input.setSelection(input.getText().length());
      input.setBackgroundResource(drawable.bg_edit);
      input.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));
      input.setTextColor(this.col(color.text));
      input.setHintTextColor(this.col(color.muted));
         return input;
      }

      /** 复制对话框的卡片：标题 + 会复制/不会复制说明 + 名称标签 + 输入框。 */
      private LinearLayout duplicateBox(EditText input) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(18), this.dp(18), this.dp(14));
      TextView h = new TextView(this.activity);
      h.setText(GmRoomCreateText.duplicateTitle());
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface)null, 1);
      box.addView(h);
      TextView tip = new TextView(this.activity);
      tip.setText(GmRoomCreateText.duplicateTip());
      tip.setTextColor(this.col(color.muted));
      tip.setTextSize(11.0F);
      tip.setLineSpacing((float)this.dp(3), 1.0F);
      tip.setPadding(0, this.dp(8), 0, 0);
      box.addView(tip);
      TextView lbl = new TextView(this.activity);
      lbl.setText(GmRoomCreateText.duplicateNameLabel());
      lbl.setTextColor(this.col(color.muted));
      lbl.setTextSize(11.0F);
      lbl.setPadding(0, this.dp(10), 0, 0);
      box.addView(lbl);
      box.addView(input, new LinearLayout.LayoutParams(-1, -2));
         return box;
      }

      /** 底部按钮行：取消 + 复制；返回两个按钮供挂点击。 */
      private Button[] duplicateButtons(LinearLayout box) {
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(16), 0, 0);
      row.setLayoutParams(rlp);
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      Button ok = this.primaryButton(GmRoomCreateText.duplicateButton(), this.col(color.onAccent));
      row.addView(cancel);
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      box.addView(row);
         return new Button[]{cancel, ok};
      }

      /** 两个按钮的点击：取消关闭；复制走 duplicateGmRoom 并刷新列表。 */
      private void wireDuplicateDialog(Dialog dlg, EditText input, Button cancel, Button ok,
                                       AppDatabase.GmRoom src, String baseTitle) {
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {
         String nm = input.getText().toString().trim();
         if (nm.isEmpty()) {
            nm = GmRoomCreateText.copyName(baseTitle);
         }

         long newId = this.h.db().duplicateGmRoom(src.id, nm);
         dlg.dismiss();
         if (newId > 0L) {
            this.h.showRoomList();
            this.h.showToast(GmRoomCreateText.duplicatedToast(nm, this.h.db().listGmMembers(newId).size()));
         } else {
            this.h.showToast(GmRoomCreateText.duplicateFailed());
         }

      });
      }
}
