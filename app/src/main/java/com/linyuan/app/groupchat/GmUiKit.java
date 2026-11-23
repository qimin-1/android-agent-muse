package com.linyuan.app.groupchat;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.View.MeasureSpec;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.ui.MaskedFieldMenu;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;

/** 群聊界面通用的控件与弹窗构造，不持有业务状态。 */
final class GmUiKit {

    private final Activity activity;

    GmUiKit(Activity activity) {
        this.activity = activity;
    }

    int dp(int v) {
        return Math.round((float) v * this.activity.getResources().getDisplayMetrics().density);
    }

    int col(int res) {
        return this.activity.getResources().getColor(res);
    }

    String hhmm(long ts) {
        return com.linyuan.app.core.RelativeTime.clock(ts);
    }

    void showToast(String s) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            this.activity.runOnUiThread(() -> Toast.makeText(this.activity, s, 0).show());
        } else {
            Toast.makeText(this.activity, s, 0).show();
        }
    }

    void addWithMargin(LinearLayout parent, View child, int marginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginStart(this.dp(marginDp));
        parent.addView(child, lp);
    }

    void addWithMarginWeight(LinearLayout parent, View child, int marginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1.0F);
        lp.setMarginStart(this.dp(marginDp));
        parent.addView(child, lp);
    }

    Button smallCardButton(String text, int bgRes, int textColorRes) {
        return this.smallCardButton(text, bgRes, textColorRes, 12.0F);
    }

    Button smallCardButton(String text, int bgRes, int textColorRes, float textSizeSp) {
        Button b = new Button(this.activity);
        b.setText(text);
        b.setTextColor(this.col(textColorRes));
        b.setTextSize(textSizeSp);
        b.setAllCaps(false);
        b.setBackgroundResource(bgRes);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        b.setGravity(17);
        b.setIncludeFontPadding(false);
        return b;
    }

    Button ghostButton(String text) {
        Button b = new Button(this.activity);
        b.setText(text);
        b.setTextColor(this.col(color.muted));
        b.setTextSize(12.0F);
        b.setAllCaps(false);
        b.setBackgroundResource(drawable.btn_ghost);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(this.dp(14), this.dp(6), this.dp(14), this.dp(6));
        return b;
    }

    Button primaryButton(String text, int color) {
        Button b = new Button(this.activity);
        b.setText(text);
        b.setTextColor(color);
        b.setTextSize(12.0F);
        b.setAllCaps(false);
        b.setBackgroundResource(drawable.btn_primary);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(this.dp(16), this.dp(6), this.dp(16), this.dp(6));
        return b;
    }

    EditText field(LinearLayout parent, String label, String value, String hint) {
        TextView l = new TextView(this.activity);
        l.setText(label);
        l.setTextColor(this.col(color.muted));
        l.setTextSize(11.0F);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
        llp.setMargins(0, this.dp(10), 0, 0);
        parent.addView(l, llp);
        EditText e = new EditText(this.activity);
        e.setText(value == null ? "" : value);
        e.setHint(hint == null ? "" : hint);
        e.setBackgroundResource(drawable.bg_edit);
        e.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));
        e.setTextColor(this.col(color.text));
        e.setHintTextColor(this.col(color.muted));
        e.setTextSize(13.0F);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.setMargins(0, this.dp(4), 0, 0);
        parent.addView(e, elp);

        MaskedFieldMenu.attach(e);
        MaskedFieldMenu.addPasteButton(e);
        return e;
    }

    void fieldNote(LinearLayout parent, String note) {
        if (note == null || note.isEmpty()) return;
        TextView t = new TextView(this.activity);
        t.setText(note);
        t.setTextColor(this.col(color.muted));
        t.setTextSize(10.5F);
        t.setLineSpacing(0.0F, 1.15F);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(this.dp(2), this.dp(4), 0, 0);
        parent.addView(t, lp);
    }

    void attachPasswordToggleGM(EditText et) {
        MaskedFieldMenu.attachMaskToggle(et);
    }

    LinearLayout dialogBox(String title, String message) {
        LinearLayout box = new LinearLayout(this.activity);
        box.setOrientation(1);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(this.col(color.surface));
        bg.setCornerRadius((float) this.dp(20));
        bg.setStroke(this.dp(1), this.col(color.border));
        box.setBackground(bg);
        box.setPadding(this.dp(18), this.dp(18), this.dp(18), this.dp(14));
        TextView h = new TextView(this.activity);
        h.setText(title);
        h.setTextColor(this.col(color.text));
        h.setTextSize(16.0F);
        h.setTypeface((Typeface) null, 1);
        box.addView(h);
        TextView m = new TextView(this.activity);
        m.setText(message);
        m.setTextColor(this.col(color.muted));
        m.setTextSize(13.0F);
        m.setLineSpacing((float) this.dp(3), 1.0F);
        m.setPadding(0, this.dp(8), 0, 0);
        box.addView(m);
        return box;
    }

    Dialog showDialog(View box) {
        Dialog dlg = new Dialog(this.activity);
        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = (int) ((float) this.activity.getResources().getDisplayMetrics().widthPixels * 0.88F);
            dlg.getWindow().setAttributes(lp);
        }

        dlg.show();
        return dlg;
    }

    Dialog showDialogWide(View box) {
        Dialog dlg = new Dialog(this.activity);
        dlg.setContentView(box);

        try {
            if (box instanceof ViewGroup) MaskedFieldMenu.attachTree((ViewGroup) box);
        } catch (Throwable t) {
            android.util.Log.w("VC_GM", GmUiKitText.pasteInitFailed(t));
        }
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            DisplayMetrics dm = this.activity.getResources().getDisplayMetrics();
            int w = (int) ((float) dm.widthPixels * 0.94F);
            int maxH = (int) ((float) dm.heightPixels * 0.88F);
            int natural = maxH;
            try {
                box.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.AT_MOST),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                int m = box.getMeasuredHeight();
                if (m > 0) natural = m;
            } catch (Exception ignored) { }
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = w;
            lp.height = Math.min(natural, maxH);
            dlg.getWindow().setAttributes(lp);
        }

        dlg.show();
        return dlg;
    }

    void showStyledListPicker(View anchor, String title, String[] items, String[] subs, int currentIndex, IntConsumer onPick) {
      LinearLayout card = buildListCardShell();
      addListTitle(card, title);
      LinearLayout list = addListScroll(card);
      Dialog dlg = new Dialog(this.activity);
      addListRows(list, dlg, items, subs, currentIndex, onPick);
      Button cancel = addListCancel(card);
      dlg.setContentView(card);
      applyListWindow(dlg, items, subs);
      cancel.setOnClickListener((v) -> dlg.dismiss());
      dlg.show();
   }

   private LinearLayout buildListCardShell() {
      LinearLayout card = new LinearLayout(this.activity);
      card.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(16));
      bg.setStroke(this.dp(1), this.col(color.border));
      card.setBackground(bg);
      card.setPadding(this.dp(16), this.dp(14), this.dp(16), this.dp(10));
      return card;
   }

   private void addListTitle(LinearLayout card, String title) {
      TextView h = new TextView(this.activity);
      h.setText(title);
      h.setTextColor(this.col(color.text));
      h.setTextSize(15.0F);
      h.setTypeface((Typeface)null, 1);
      card.addView(h);
   }

   private LinearLayout addListScroll(LinearLayout card) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      sv.addView(list);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      slp.setMargins(0, this.dp(10), 0, 0);
      card.addView(sv, slp);
      return list;
   }

   private void addListRows(LinearLayout list, final Dialog dlg, String[] items, String[] subs,
                            int currentIndex, IntConsumer onPick) {
      for(int i = 0; i < items.length; ++i) {
         boolean selected = i == currentIndex;
         LinearLayout row = new LinearLayout(this.activity);
         row.setOrientation(1);
         GradientDrawable rowBg = new GradientDrawable();
         rowBg.setColor(selected ? this.col(color.accentSoft) : this.col(color.surfaceInput));
         rowBg.setCornerRadius((float)this.dp(12));
         rowBg.setStroke(this.dp(1), selected ? this.col(color.accent) : this.col(color.border));
         row.setBackground(rowBg);
         row.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
         TextView t = new TextView(this.activity);
         t.setText(items[i]);
         t.setTextColor(selected ? this.col(color.accent) : this.col(color.text));
         t.setTextSize(14.0F);
         if (selected) {
            t.setTypeface((Typeface)null, 1);
         }

         row.addView(t);
         if (subs != null && i < subs.length && subs[i] != null && !subs[i].isEmpty()) {
            TextView d = new TextView(this.activity);
            d.setText(subs[i]);
            d.setTextColor(this.col(color.muted));
            d.setTextSize(11.0F);
            d.setPadding(0, this.dp(3), 0, 0);
            row.addView(d);
         }

         final int selIdx = i;
         row.setOnClickListener((v) -> {
            dlg.dismiss();
            onPick.accept(selIdx);
         });
         LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
         if (i > 0) {
            rlp.setMargins(0, this.dp(3), 0, 0);
         }

         list.addView(row, rlp);
      }
   }

   private Button addListCancel(LinearLayout card) {
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, this.dp(8), 0, 0);
      card.addView(cancel, clp);
      return cancel;
   }

   private void applyListWindow(Dialog dlg, String[] items, String[] subs) {
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int)((float)this.activity.getResources().getDisplayMetrics().widthPixels * 0.88F);

         int rowsDp = 0;
         for (int i = 0; i < items.length; ++i) {
            rowsDp += (subs != null && i < subs.length && subs[i] != null && !subs[i].isEmpty()) ? 68 : 46;
         }
         int estDp = 100 + rowsDp;
         int maxPx = (int)((float)this.activity.getResources().getDisplayMetrics().heightPixels * 0.7F);
         lp.height = Math.min(this.dp(estDp), maxPx);
         dlg.getWindow().setAttributes(lp);
      }
   }

    void showStyledThinkPicker(View anchor, int current, IntConsumer onPick) {

      String[] icons = new String[]{"⚡", "\ud83d\udca4", "\ud83e\udde0", "\ud83d\udd2c", "\ud83d\udd2c", "\ud83d\ude80"};
      String[] titles = ReasoningNegotiator.levelNames();
      String[] descs = GmUiKitText.thinkDescriptions();
      LinearLayout card = buildThinkCard();
      PopupWindow popup = buildThinkPopup(card);

      current = Math.max(0, Math.min(titles.length - 1, current));
      addThinkRows(card, popup, icons, titles, descs, current, onPick);

      showThinkPopup(anchor, card, popup);
   }

   private LinearLayout buildThinkCard() {
      LinearLayout card = new LinearLayout(this.activity);
      card.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(16));
      bg.setStroke(this.dp(1), this.col(color.border));
      card.setBackground(bg);
      card.setPadding(this.dp(6), this.dp(6), this.dp(6), this.dp(6));
      card.setElevation((float)this.dp(10));
      return card;
   }

   private PopupWindow buildThinkPopup(LinearLayout card) {
      PopupWindow popup = new PopupWindow(card, this.dp(240), -2, true);
      popup.setBackgroundDrawable(new ColorDrawable(0));
      popup.setOutsideTouchable(true);
      popup.setElevation((float)this.dp(10));
      return popup;
   }

   private void addThinkRows(LinearLayout card, PopupWindow popup, String[] icons,
                             String[] titles, String[] descs, int current, IntConsumer onPick) {
      for(int i = 0; i < titles.length; ++i) {
         boolean selected = i == current;
         LinearLayout row = buildThinkRow(icons[i], titles[i], descs[i], selected);
         wireThinkPick(row, i, onPick, popup);
         card.addView(row, buildThinkRowParams(i));
      }
   }

   private LinearLayout buildThinkRow(String icon, String title, String desc, boolean selected) {
      LinearLayout row = buildThinkRowFrame(selected);
      TextView ic = new TextView(this.activity);
      ic.setText(icon);
      ic.setTextSize(16.0F);
      row.addView(ic);
      addThinkTexts(row, title, desc, selected);
      if (selected) {
         addThinkCheck(row);
      }
      return row;
   }

   private LinearLayout buildThinkRowFrame(boolean selected) {
         LinearLayout row = new LinearLayout(this.activity);
         row.setOrientation(0);
         row.setGravity(16);
         GradientDrawable rowBg = new GradientDrawable();
         rowBg.setColor(selected ? this.col(color.accentSoft) : this.col(color.surfaceInput));
         rowBg.setCornerRadius((float)this.dp(12));
         rowBg.setStroke(this.dp(1), selected ? this.col(color.accent) : this.col(color.border));
         row.setBackground(rowBg);
         row.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
      return row;
   }

   private void addThinkTexts(LinearLayout row, String title, String desc, boolean selected) {
         LinearLayout texts = new LinearLayout(this.activity);
         texts.setOrientation(1);
         LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1.0F);
         tlp.setMarginStart(this.dp(10));
         TextView t = new TextView(this.activity);
         t.setText(title);
         t.setTextColor(selected ? this.col(color.accent) : this.col(color.text));
         t.setTextSize(14.0F);
         if (selected) {
            t.setTypeface((Typeface)null, 1);
         }

         texts.addView(t);
         TextView d = new TextView(this.activity);
         d.setText(desc);
         d.setTextColor(this.col(color.muted));
         d.setTextSize(11.0F);
         texts.addView(d);
         row.addView(texts, tlp);
   }

   private void addThinkCheck(LinearLayout row) {
            TextView check = new TextView(this.activity);
            check.setText("✓");
            check.setTextColor(this.col(color.accent));
            check.setTextSize(15.0F);
            check.setTypeface((Typeface)null, 1);
            row.addView(check);
   }

   private void wireThinkPick(LinearLayout row, int i, IntConsumer onPick, PopupWindow popup) {
         final int popupIdx = i;
         row.setOnClickListener((v2) -> {
            onPick.accept(popupIdx);
            popup.dismiss();
         });
   }

   private LinearLayout.LayoutParams buildThinkRowParams(int i) {
         LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
         if (i > 0) {
            rowLp.setMargins(0, this.dp(2), 0, 0);
         }
      return rowLp;
   }

   private void showThinkPopup(View anchor, LinearLayout card, PopupWindow popup) {
      card.measure(MeasureSpec.makeMeasureSpec(this.dp(240), 1073741824), MeasureSpec.makeMeasureSpec(0, 0));
      int h = card.getMeasuredHeight();
      int[] loc = new int[2];
      anchor.getLocationOnScreen(loc);
      int y = loc[1] - h - this.dp(8);
      if (y < this.dp(80)) {
         y = loc[1] + anchor.getHeight() + this.dp(8);
      }

      popup.showAtLocation(anchor.getRootView(), 0, loc[0], y);
   }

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

      for(String m : all) {
         if (target.contains(m)) {
            checked.add(m);
         }
      }
      return checked;
    }

    private LinearLayout buildModelPickerBox() {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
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
      h.setTypeface((Typeface)null, 1);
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
      opRow.setOrientation(0);
      opRow.setGravity(8388613);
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
      listBox.setOrientation(1);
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
         String f = filter[0].toLowerCase();
         int shown = 0;

         for(String m : all) {
            if (f.isEmpty() || m.toLowerCase().contains(f)) {
               ++shown;
               boolean[] on = new boolean[]{checked.contains(m)};
               LinearLayout row = new LinearLayout(this.activity);
               row.setOrientation(0);
               row.setGravity(16);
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
         String f = filter[0].toLowerCase();

         for(String m : all) {
            if (f.isEmpty() || m.toLowerCase().contains(f)) {
               checked.add(m);
            }
         }

         renderList[0].run();
      });
    }

    private Button[] buildModelPickerFooter(LinearLayout box) {
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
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

         for(String m : all) {
            if (checked.contains(m)) {
               target.add(m);
            }
         }

         onChanged.run();
         dlg.dismiss();
         this.showToast(GmUiKitText.savedToast(target.size()));
      });
    }

    void confirmDanger(String title, String message, Runnable onConfirm) {
        this.confirmDanger(title, message, GmShellText.deleteLabel(), onConfirm);
    }

    void confirmDanger(String title, String message, String okLabel, Runnable onConfirm) {
        LinearLayout box = this.dialogBox(title, message);
        LinearLayout row = new LinearLayout(this.activity);
        row.setGravity(8388613);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.setMargins(0, this.dp(16), 0, 0);
        row.setLayoutParams(rlp);
        Button cancel = this.ghostButton(GmShellText.cancelLabel());
        Button ok = this.primaryButton(okLabel, this.col(color.danger));
        row.addView(cancel);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
        olp.setMarginStart(this.dp(8));
        row.addView(ok, olp);
        box.addView(row);
        Dialog dlg = this.showDialog(box);
        cancel.setOnClickListener((v) -> dlg.dismiss());
        ok.setOnClickListener((v) -> {
            dlg.dismiss();
            onConfirm.run();
        });
        dlg.show();
    }
}
