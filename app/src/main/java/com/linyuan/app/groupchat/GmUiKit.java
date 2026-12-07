package com.linyuan.app.groupchat;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.ui.MaskedFieldMenu;

import java.util.List;
import java.util.function.IntConsumer;

/** 群聊界面通用的控件与弹窗构造，不持有业务状态。 */
final class GmUiKit {

    private final Activity activity;
    private final GmThinkPicker thinkPicker;
    private final GmModelPicker modelPicker;

    GmUiKit(Activity activity) {
        this.activity = activity;
        this.thinkPicker = new GmThinkPicker(this);
        this.modelPicker = new GmModelPicker(this);
    }

    Activity activity() {
        return activity;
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
        this.thinkPicker.showStyledThinkPicker(anchor, current, onPick);
    }

    void showModelPicker(List<String> all, List<String> target, Runnable onChanged) {
        this.modelPicker.showModelPicker(all, target, onChanged);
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
