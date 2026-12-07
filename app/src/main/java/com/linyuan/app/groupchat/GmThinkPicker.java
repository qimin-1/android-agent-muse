package com.linyuan.app.groupchat;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.View.MeasureSpec;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.ai.ReasoningNegotiator;

import java.util.function.IntConsumer;

/** 思考档位弹层：卡片、六行档位与选中勾。 */
final class GmThinkPicker {

   private final GmUiKit kit;
   private final Activity activity;

   GmThinkPicker(GmUiKit kit) {
      this.kit = kit;
      this.activity = kit.activity();
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }

   void showStyledThinkPicker(View anchor, int current, IntConsumer onPick) {

      String[] icons = new String[]{"⚡", "💤", "🧠", "🔬", "🔬", "🚀"};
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
      card.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(16));
      bg.setStroke(this.dp(1), this.col(color.border));
      card.setBackground(bg);
      card.setPadding(this.dp(6), this.dp(6), this.dp(6), this.dp(6));
      card.setElevation((float) this.dp(10));
      return card;
   }

   private PopupWindow buildThinkPopup(LinearLayout card) {
      PopupWindow popup = new PopupWindow(card, this.dp(240), -2, true);
      popup.setBackgroundDrawable(new ColorDrawable(0));
      popup.setOutsideTouchable(true);
      popup.setElevation((float) this.dp(10));
      return popup;
   }

   private void addThinkRows(LinearLayout card, PopupWindow popup, String[] icons,
                             String[] titles, String[] descs, int current, IntConsumer onPick) {
      for (int i = 0; i < titles.length; ++i) {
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
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(Gravity.CENTER_VERTICAL);
      GradientDrawable rowBg = new GradientDrawable();
      rowBg.setColor(selected ? this.col(color.accentSoft) : this.col(color.surfaceInput));
      rowBg.setCornerRadius((float) this.dp(12));
      rowBg.setStroke(this.dp(1), selected ? this.col(color.accent) : this.col(color.border));
      row.setBackground(rowBg);
      row.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
      return row;
   }

   private void addThinkTexts(LinearLayout row, String title, String desc, boolean selected) {
      LinearLayout texts = new LinearLayout(this.activity);
      texts.setOrientation(LinearLayout.VERTICAL);
      LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      tlp.setMarginStart(this.dp(10));
      TextView t = new TextView(this.activity);
      t.setText(title);
      t.setTextColor(selected ? this.col(color.accent) : this.col(color.text));
      t.setTextSize(14.0F);
      if (selected) {
         t.setTypeface(null, Typeface.BOLD);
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
      check.setTypeface(null, Typeface.BOLD);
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
      card.measure(MeasureSpec.makeMeasureSpec(this.dp(240), MeasureSpec.EXACTLY),
              MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
      int h = card.getMeasuredHeight();
      int[] loc = new int[2];
      anchor.getLocationOnScreen(loc);
      int y = loc[1] - h - this.dp(8);
      if (y < this.dp(80)) {
         y = loc[1] + anchor.getHeight() + this.dp(8);
      }

      popup.showAtLocation(anchor.getRootView(), Gravity.NO_GRAVITY, loc[0], y);
   }
}