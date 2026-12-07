package com.linyuan.app.groupchat;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 模型多选弹窗：搜索、全选/清空、勾选计数与保存。 */
final class GmModelPicker {

   private final GmUiKit kit;
   private final Activity activity;

   GmModelPicker(GmUiKit kit) {
      this.kit = kit;
      this.activity = kit.activity();
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }
   private void showToast(String s) { kit.showToast(s); }
   private Dialog showDialogWide(android.view.View box) { return kit.showDialogWide(box); }

   void showModelPicker(List<String> all, List<String> target, Runnable onChanged) {
      Set<String> checked = modelPickerChecked(all, target);

      LinearLayout box = buildModelPickerBox();
      addModelPickerHeader(box, all);
      EditText searchEt = addModelPickerSearch(box);
      TextView countTv = addModelPickerCount(box);
      Button[] ops = buildModelPickerOps(box);
      Button clearAll = ops[0];
      Button selectAllFiltered = ops[1];
      LinearLayout listBox = buildModelPickerList(box);
      final String[] filter = new String[]{""};
      final Runnable[] renderList = new Runnable[1];
      buildModelRender(renderList, listBox, all, target, checked, countTv, filter);
      renderList[0].run();
      addModelPickerWatcher(searchEt, filter, renderList);
      wireModelPickerOps(clearAll, selectAllFiltered, all, checked, filter, renderList);
      Button[] btns = buildModelPickerFooter(box);
      Button cancel = btns[0];
      Button ok = btns[1];
      Dialog dlg = this.showDialogWide(box);
      wireModelPickerDialog(dlg, cancel, ok, target, all, checked, onChanged);
      dlg.show();
   }

   private Set<String> modelPickerChecked(List<String> all, List<String> target) {
      Set<String> checked = new HashSet();

      for (String m : all) {
         if (target.contains(m)) {
            checked.add(m);
         }
      }
      return checked;
   }

   private LinearLayout buildModelPickerBox() {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(18), this.dp(18), this.dp(14));
      return box;
   }

   private void addModelPickerHeader(LinearLayout box, List<String> all) {
      TextView h = new TextView(this.activity);
      h.setText(GmUiKitText.modelHeader(all.size()));
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface(null, Typeface.BOLD);
      box.addView(h);
   }

   private EditText addModelPickerSearch(LinearLayout box) {
      EditText searchEt = new EditText(this.activity);
      searchEt.setHint(GmUiKitText.modelSearchHint());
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

   private TextView addModelPickerCount(LinearLayout box) {
      TextView countTv = new TextView(this.activity);
      countTv.setTextColor(this.col(color.muted));
      countTv.setTextSize(11.0F);
      countTv.setPadding(0, this.dp(6), 0, 0);
      box.addView(countTv);
      return countTv;
   }

   private Button[] buildModelPickerOps(LinearLayout box) {
      LinearLayout opRow = new LinearLayout(this.activity);
      opRow.setOrientation(LinearLayout.HORIZONTAL);
      opRow.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
      LinearLayout.LayoutParams orlp = new LinearLayout.LayoutParams(-1, -2);
      orlp.setMargins(0, this.dp(6), 0, 0);
      opRow.setLayoutParams(orlp);
      Button clearAll = this.ghostButton(GmUiKitText.clearAllButton());
      opRow.addView(clearAll);
      Button selectAllFiltered = this.primaryButton(GmUiKitText.selectAllFilteredButton(), this.col(color.onAccent));
      LinearLayout.LayoutParams salp = new LinearLayout.LayoutParams(-2, -2);
      salp.setMarginStart(this.dp(8));
      opRow.addView(selectAllFiltered, salp);
      box.addView(opRow);
      return new Button[]{clearAll, selectAllFiltered};
   }

   private LinearLayout buildModelPickerList(LinearLayout box) {
      LinearLayout listBox = new LinearLayout(this.activity);
      listBox.setOrientation(LinearLayout.VERTICAL);
      ScrollView lsv = new ScrollView(this.activity);
      lsv.addView(listBox);
      LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      llp.setMargins(0, this.dp(8), 0, 0);
      box.addView(lsv, llp);
      return listBox;
   }

   private void buildModelRender(Runnable[] renderList, LinearLayout listBox, List<String> all,
                                 List<String> target, Set<String> checked, TextView countTv,
                                 String[] filter) {
      renderList[0] = () -> {
         listBox.removeAllViews();
         String f = filter[0].toLowerCase(Locale.ROOT);
         int shown = 0;

         for (String m : all) {
            if (f.isEmpty() || m.toLowerCase(Locale.ROOT).contains(f)) {
               ++shown;
               boolean[] on = new boolean[]{checked.contains(m)};
               LinearLayout row = new LinearLayout(this.activity);
               row.setOrientation(LinearLayout.HORIZONTAL);
               row.setGravity(Gravity.CENTER_VERTICAL);
               row.setPadding(this.dp(8), this.dp(10), this.dp(8), this.dp(10));
               TextView cb = new TextView(this.activity);
               cb.setText(on[0] ? "☑" : "☐");
               cb.setTextSize(17.0F);
               cb.setTextColor(on[0] ? this.col(color.accent) : this.col(color.muted));
               row.addView(cb);
               TextView nm = new TextView(this.activity);
               nm.setText(m + (target.contains(m) ? GmUiKitText.addedSuffix() : ""));
               nm.setTextColor(this.col(color.text));
               nm.setTextSize(12.0F);
               nm.setPadding(this.dp(8), 0, 0, 0);
               row.addView(nm, new LinearLayout.LayoutParams(0, -2, 1.0F));
               row.setOnClickListener((v) -> {
                  if (checked.contains(m)) {
                     checked.remove(m);
                  } else {
                     checked.add(m);
                  }

                  on[0] = checked.contains(m);
                  cb.setText(on[0] ? "☑" : "☐");
                  cb.setTextColor(on[0] ? this.col(color.accent) : this.col(color.muted));
                  countTv.setText(GmUiKitText.selectedCount(checked.size()));
               });
               listBox.addView(row);
            }
         }

         if (shown == 0) {
            TextView none = new TextView(this.activity);
            none.setText(GmUiKitText.noModelMatch());
            none.setTextColor(this.col(color.muted));
            none.setTextSize(12.0F);
            listBox.addView(none);
         }

         countTv.setText(GmUiKitText.selectedCountWithShown(checked.size(), shown));
      };
   }

   private void addModelPickerWatcher(EditText searchEt, String[] filter, Runnable[] renderList) {
      searchEt.addTextChangedListener(new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void onTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void afterTextChanged(Editable e) {
            filter[0] = e.toString().trim();
            renderList[0].run();
         }
      });
   }

   private void wireModelPickerOps(Button clearAll, Button selectAllFiltered, List<String> all,
                                   Set<String> checked, String[] filter, Runnable[] renderList) {
      clearAll.setOnClickListener((v) -> {
         checked.clear();
         renderList[0].run();
      });
      selectAllFiltered.setOnClickListener((v) -> {
         String f = filter[0].toLowerCase(Locale.ROOT);

         for (String m : all) {
            if (f.isEmpty() || m.toLowerCase(Locale.ROOT).contains(f)) {
               checked.add(m);
            }
         }

         renderList[0].run();
      });
   }

   private Button[] buildModelPickerFooter(LinearLayout box) {
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(12), 0, 0);
      row.setLayoutParams(rlp);
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      row.addView(cancel);
      Button ok = this.primaryButton(GmUiKitText.saveCheckedButton(), this.col(color.onAccent));
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      box.addView(row);
      return new Button[]{cancel, ok};
   }

   private void wireModelPickerDialog(Dialog dlg, Button cancel, Button ok, List<String> target,
                                      List<String> all, Set<String> checked, Runnable onChanged) {
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {
         target.clear();

         for (String m : all) {
            if (checked.contains(m)) {
               target.add(m);
            }
         }

         onChanged.run();
         dlg.dismiss();
         this.showToast(GmUiKitText.savedToast(target.size()));
      });
   }
}