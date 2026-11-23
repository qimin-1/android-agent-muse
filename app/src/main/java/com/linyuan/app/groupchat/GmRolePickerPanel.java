package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.assistant.DevRoleLibrary;
import com.linyuan.app.assistant.ExpertLibrary;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 「从角色库添加」：专家 / 名人思维 / 开发角色三类候选，可搜索、多选、批量入群。 */
final class GmRolePickerPanel {

   interface Host {
      long currentRoomId();
      AppSettings settings();
      String celebrityPrompt(String[] personaRow);
      String assetPrompt(String fileName, String fallbackDesc);
      void showMemberManager();
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmRolePickerPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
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

   void showRoleLibraryPicker() {
      final long roomId = this.h.currentRoomId();
      Set<String> inRoom = rolePickerInRoom(roomId);
      List<String[]> candidates = buildRoleCandidates();
      final Set<Integer> checked = new HashSet();
      final String[] keyword = new String[]{""};
      LinearLayout box = buildRolePickerBox();
      EditText searchEt = addRoleSearchField(box);
      Button[] tools = buildRolePickerTools(box);
      Button clearSearch = tools[0];
      Button selectAll = tools[1];
      Button clearAll = tools[2];
      LinearLayout list = buildRolePickerList(box);
      Dialog dlg = new Dialog(this.activity);
      final Runnable[] render = buildRoleRender(list, candidates, inRoom, checked, keyword);
      render[0].run();
      wireRoleSearch(searchEt, keyword, render);
      wireRoleTools(selectAll, clearAll, clearSearch, searchEt, keyword, candidates, inRoom, checked, render);
      Button[] btns = buildRolePickerFooter(box);
      Button cancel = btns[0];
      Button ok = btns[1];
      createRoleDialog(box, dlg);
      wireRolePickerActions(dlg, cancel, ok, checked, candidates, roomId);
      dlg.show();
   }

   private Set<String> rolePickerInRoom(long roomId) {
      List<AppDatabase.GmMember> existing = this.db.listGmMembers(roomId);
      Set<String> inRoom = new HashSet();

      for (AppDatabase.GmMember m : existing) {
         inRoom.add(m.name);
      }
      return inRoom;
   }

   private List<String[]> buildRoleCandidates() {
      List<String[]> candidates = new ArrayList();

      for (String[] e : ExpertLibrary.EXPERTS) {
         candidates.add(new String[]{e[0], e[1], e[2], e[3], e[4], GmRolePickerText.categoryExpert()});
      }

      for (String[] p : PersonaLibrary.CELEBRITY_PERSONAS) {
         candidates.add(new String[]{p[0], p[1], p[2], this.h.celebrityPrompt(p), p[4], GmRolePickerText.categoryCelebrity()});
      }

      for (String[] r : DevRoleLibrary.DEV_ROLES) {
         if (r == null || r.length < 5) continue;
         candidates.add(new String[]{r[0], r[1], r[2], this.h.assetPrompt(r[3], r[2]), r[4], GmRolePickerText.categoryDev()});
      }
      return candidates;
   }

   private LinearLayout buildRolePickerBox() {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(16), this.dp(14), this.dp(16), this.dp(12));
      TextView hTitle = new TextView(this.activity);
      hTitle.setText(GmRolePickerText.title());
      hTitle.setTextColor(this.col(color.text));
      hTitle.setTextSize(16.0F);
      hTitle.setTypeface((Typeface) null, 1);
      box.addView(hTitle);
      return box;
   }

   private EditText addRoleSearchField(LinearLayout box) {
      EditText searchEt = new EditText(this.activity);
      searchEt.setHint(GmRolePickerText.searchHint());
      searchEt.setBackgroundResource(drawable.bg_edit);
      searchEt.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
      searchEt.setTextColor(this.col(color.text));
      searchEt.setHintTextColor(this.col(color.muted));
      searchEt.setTextSize(13.0F);
      LinearLayout.LayoutParams selp = new LinearLayout.LayoutParams(-1, -2);
      selp.setMargins(0, this.dp(10), 0, 0);
      box.addView(searchEt, selp);
      return searchEt;
   }

   private Button[] buildRolePickerTools(LinearLayout box) {
      LinearLayout tools = new LinearLayout(this.activity);
      tools.setGravity(8388613);
      LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
      tlp.setMargins(0, this.dp(8), 0, 0);
      tools.setLayoutParams(tlp);
      Button clearSearch = this.ghostButton(GmRolePickerText.clearSearchButton());
      Button selectAll = this.ghostButton(GmRolePickerText.selectAllButton());
      Button clearAll = this.ghostButton(GmRolePickerText.clearAllButton());
      tools.addView(clearSearch);
      LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(-2, -2);
      csLp.setMarginStart(this.dp(8));
      tools.addView(selectAll, csLp);
      LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(-2, -2);
      clp2.setMarginStart(this.dp(8));
      tools.addView(clearAll, clp2);
      box.addView(tools);
      return new Button[]{clearSearch, selectAll, clearAll};
   }

   private LinearLayout buildRolePickerList(LinearLayout box) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      sv.addView(list);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      slp.setMargins(0, this.dp(8), 0, 0);
      box.addView(sv, slp);
      return list;
   }

   private Runnable[] buildRoleRender(LinearLayout list, List<String[]> candidates,
                                      Set<String> inRoom, Set<Integer> checked, String[] keyword) {
      final Runnable[] render = new Runnable[1];
      render[0] = () -> {
         list.removeAllViews();
         String kw = keyword[0].trim();
         int shown = renderRoleRows(list, candidates, inRoom, checked, kw, render);
         if (shown == 0) {
            addRoleEmptyHint(list);
         }
      };
      return render;
   }

   private int renderRoleRows(LinearLayout list, List<String[]> candidates, Set<String> inRoom,
                              Set<Integer> checked, String kw, Runnable[] render) {
      int shown = 0;
      for (int i = 0; i < candidates.size(); ++i) {
         String[] c = candidates.get(i);
         if (kw.isEmpty() || c[0].contains(kw)) {
            ++shown;
            LinearLayout row = buildRoleRow(c, i, inRoom, checked, render);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.setMargins(0, 0, 0, this.dp(8));
            list.addView(row, rlp);
         }
      }
      return shown;
   }

   private LinearLayout buildRoleRow(String[] c, int i, Set<String> inRoom, Set<Integer> checked,
                                     Runnable[] render) {
      boolean already = inRoom.contains(c[0]);
      LinearLayout row = new LinearLayout(this.activity);
      row.setOrientation(1);
      boolean isChecked = checked.contains(i);
      GradientDrawable rowBg = new GradientDrawable();
      rowBg.setColor(already ? this.col(color.surfaceInput) : (isChecked ? this.col(color.accentSoft) : 0));
      rowBg.setCornerRadius((float) this.dp(12));
      rowBg.setStroke(this.dp(1), isChecked ? this.col(color.accent) : this.col(color.border));
      row.setBackground(rowBg);
      row.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
      TextView t = new TextView(this.activity);
      t.setText(GmRolePickerText.rowTitle(c[1], c[0], c[5]));
      t.setTextColor(already ? this.col(color.muted) : this.col(color.text));
      t.setTextSize(14.0F);
      t.setTypeface((Typeface) null, 1);
      row.addView(t);
      TextView sub = new TextView(this.activity);

      sub.setText(GmRolePickerText.rowSubtitle(c[2]));
      sub.setTextColor(this.col(color.muted));
      sub.setTextSize(11.0F);
      sub.setLineSpacing((float) this.dp(2), 1.0F);
      sub.setPadding(0, this.dp(3), 0, 0);
      row.addView(sub);
      if (already) {
         addRoleInRoomTag(row);
      } else {
         wireRoleRowClick(row, i, checked, render);
      }
      return row;
   }

   private void addRoleInRoomTag(LinearLayout row) {
         TextView tag = new TextView(this.activity);
         tag.setText(GmRolePickerText.inRoomTag());
         tag.setTextColor(this.col(color.accent));
         tag.setTextSize(11.0F);
         tag.setPadding(0, this.dp(5), 0, 0);
         row.addView(tag);
   }

   private void wireRoleRowClick(LinearLayout row, int i, Set<Integer> checked, Runnable[] render) {
         final int idx = i;
         row.setOnClickListener((v) -> {
            if (checked.contains(idx)) {
               checked.remove(idx);
            } else {
               checked.add(idx);
            }

            render[0].run();
         });
   }

   private void addRoleEmptyHint(LinearLayout list) {
      TextView empty = new TextView(this.activity);
      empty.setText(GmRolePickerText.empty());
      empty.setTextColor(this.col(color.muted));
      empty.setTextSize(12.0F);
      list.addView(empty);
   }

   private void wireRoleSearch(EditText searchEt, String[] keyword, Runnable[] render) {
      searchEt.addTextChangedListener(new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void onTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void afterTextChanged(Editable e) {
            keyword[0] = e.toString();
            render[0].run();
         }
      });
   }

   private void wireRoleTools(Button selectAll, Button clearAll, Button clearSearch, EditText searchEt,
                             String[] keyword, List<String[]> candidates, Set<String> inRoom,
                             Set<Integer> checked, Runnable[] render) {
      selectAll.setOnClickListener((v) -> {
         String kw = keyword[0].trim();

         for (int i = 0; i < candidates.size(); ++i) {
            String[] c = candidates.get(i);
            if (!inRoom.contains(c[0]) && (kw.isEmpty() || c[0].contains(kw))) {
               checked.add(i);
            }
         }

         render[0].run();
      });
      clearAll.setOnClickListener((v) -> {
         checked.clear();
         render[0].run();
      });
      clearSearch.setOnClickListener((v) -> {
         searchEt.setText("");
         keyword[0] = "";
         render[0].run();
      });
   }

   private Button[] buildRolePickerFooter(LinearLayout box) {
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp2 = new LinearLayout.LayoutParams(-1, -2);
      rlp2.setMargins(0, this.dp(12), 0, 0);
      row.setLayoutParams(rlp2);
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      Button ok = this.primaryButton(GmRolePickerText.joinButton(), this.col(color.onAccent));
      row.addView(cancel);
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      box.addView(row);
      return new Button[]{cancel, ok};
   }

   private void createRoleDialog(LinearLayout box, Dialog dlg) {
      dlg.setContentView(box);
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int) ((float) this.activity.getResources().getDisplayMetrics().widthPixels * 0.92F);
         lp.height = (int) ((float) this.activity.getResources().getDisplayMetrics().heightPixels * 0.82F);
         dlg.getWindow().setAttributes(lp);
      }
   }

   private void wireRolePickerActions(Dialog dlg, Button cancel, Button ok, Set<Integer> checked,
                                      List<String[]> candidates, long roomId) {
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {
         if (checked.isEmpty()) {
            this.showToast(GmRolePickerText.noSelection());
         } else {
            int added = 0;
            int skippedDup = 0;

            Set<String> haveNames = new HashSet<>();
            for (AppDatabase.GmMember em : this.db.listGmMembers(roomId)) {
               if (em.name != null) haveNames.add(em.name);
            }
            List<Integer> ids = new ArrayList(checked);
            Collections.sort(ids);

            for (int idx : ids) {
               String[] c = candidates.get(idx);
               if (haveNames.contains(c[0])) { ++skippedDup; continue; }
               haveNames.add(c[0]);
               boolean isCelebrity = GmRolePickerText.categoryCelebrity().equals(c[5]);

               AppSettings st = this.h.settings();
               long mid = this.db.insertGmMember(roomId, c[0], c[1], c[2], c[3],
                       st.chatModel, st.chatBaseUrl, st.chatApiKey, true, 0, false);

               this.db.setGmMemberActiveBySystem(mid, !isCelebrity);
               ++added;
            }

            dlg.dismiss();
            this.h.showMemberManager();
            this.showToast(GmRolePickerText.addedToast(added, skippedDup));
         }
      });
   }
}
