package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.ui.MarkdownRenderer;

/** 提炼过程实时窗口：跟随最新输出、触摸即暂停跟随、可跳回底部。 */
final class GmRefineLivePanel {

   interface Host {
      Handler ui();
   }

   private static final Object TICK_TOKEN = new Object();

   private final Host h;
   private final android.app.Activity activity;
   private final GmUiKit kit;

   private final StringBuilder buf = new StringBuilder();
   private Dialog dialog;
   private TextView bodyView;
   private ScrollView scroll;
   private TextView jumpBtn;
   private volatile boolean userTouching = false;
   private volatile boolean followPaused = false;

   private final Runnable tick = new Runnable() {
      public void run() {
         if (GmRefineLivePanel.this.dialog != null && GmRefineLivePanel.this.dialog.isShowing()) {
            GmRefineLivePanel.this.refresh();
            GmRefineLivePanel.this.h.ui().postAtTime(this, TICK_TOKEN, SystemClock.uptimeMillis() + 700L);
         }
      }
   };

   GmRefineLivePanel(Host h, android.app.Activity activity, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }

   void reset() {
      synchronized (this.buf) { this.buf.setLength(0); }
   }

   /** 后台线程安全：追加一段并触发一次刷新。 */
   void append(String s) {
      synchronized (this.buf) { this.buf.append(s); }
      refresh();
   }

   void refresh() {
      this.h.ui().post(() -> {
         if (this.dialog != null && this.dialog.isShowing() && this.bodyView != null) {
            String txt;
            synchronized (this.buf) { txt = this.buf.toString(); }

            this.bodyView.setText(txt.isEmpty()
                    ? "\u6b63\u5728\u8fde\u63a5\u6a21\u578b\u2026"
                    : MarkdownRenderer.render(txt, this.col(color.text2), this.col(color.muted),
                            this.col(color.accent), false));

            boolean follow = !this.userTouching && !this.followPaused;
            this.setJumpVisible(!follow);
            if (this.scroll != null && follow) {
               this.scroll.post(() -> {
                  if (this.scroll != null && !this.userTouching && !this.followPaused) {
                     this.scroll.fullScroll(130);
                  }
               });
            }
         }
      });
   }

   private void setJumpVisible(boolean visible) {
      if (this.jumpBtn == null) return;
      int want = visible ? View.VISIBLE : View.GONE;
      if (this.jumpBtn.getVisibility() != want) this.jumpBtn.setVisibility(want);
   }

   private boolean isNearBottom(ScrollView sv) {
      if (sv == null || sv.getChildCount() == 0) return true;
      View child = sv.getChildAt(0);
      if (child == null) return true;
      int diff = child.getBottom() - (sv.getScrollY() + sv.getHeight());
      return diff <= this.dp(120);
   }

   private LinearLayout buildRootBox() {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(18));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(16), this.dp(16), this.dp(16), this.dp(12));
      return box;
   }

   private void addTitle(LinearLayout box) {
      TextView hTitle = new TextView(this.activity);
      hTitle.setText("\ud83d\udd04 \u63d0\u70bc\u8fc7\u7a0b\uff08\u5b9e\u65f6\uff09");
      hTitle.setTextColor(this.col(color.text));
      hTitle.setTextSize(15.0F);
      hTitle.setTypeface((Typeface) null, 1);
      box.addView(hTitle);
   }

   private void addTip(LinearLayout box) {
      TextView tip = new TextView(this.activity);
      tip.setText("\u6b63\u5728\u628a\u5168\u90e8\u8ba8\u8bba\u63d0\u70bc\u6210\u5b9e\u65bd\u65b9\u6848\uff0c\u4e0b\u9762\u662f\u6a21\u578b\u7684\u5b9e\u65f6\u8f93\u51fa\uff08\ud83d\udcad=\u601d\u8003\uff0c\u5176\u4f59=\u6b63\u6587\uff09\u3002\u5185\u5bb9\u5728\u6eda\u52a8=\u6ca1\u5361\u4f4f\uff1b\u5173\u95ed\u672c\u7a97\u4e0d\u5f71\u54cd\u63d0\u70bc\u3002\n"
              + "\ud83d\udc46 \u4f60\u53ef\u4ee5\u968f\u65f6\u4e0a\u4e0b\u6ed1\u7ffb\u770b\uff1a\u4e00\u78b0\u5c4f\u5c31\u505c\u6b62\u81ea\u52a8\u8ddf\u968f\uff0c\u4e0d\u4f1a\u518d\u628a\u4f60\u62c9\u56de\u5e95\u90e8\u3002");
      tip.setTextColor(this.col(color.muted));
      tip.setTextSize(11.0F);
      tip.setPadding(0, this.dp(4), 0, this.dp(8));
      box.addView(tip);
   }

   private ScrollBody buildScrollBody() {
      ScrollView sv = new ScrollView(this.activity);
      TextView body = new TextView(this.activity);
      String init;
      synchronized (this.buf) { init = this.buf.toString(); }
      body.setText(init.isEmpty() ? "\u6b63\u5728\u8fde\u63a5\u6a21\u578b\u2026"
              : MarkdownRenderer.render(init, this.col(color.text2), this.col(color.muted),
                      this.col(color.accent), false));
      body.setTextColor(this.col(color.text2));
      body.setTextSize(12.0F);
      body.setTextIsSelectable(true);
      body.setLineSpacing((float) this.dp(2), 1.1F);
      sv.addView(body);
      return new ScrollBody(sv, body);
   }

   private void bindScrollGestures(ScrollView sv) {
      this.userTouching = false;
      this.followPaused = false;
      sv.setOnTouchListener((v, ev) -> {
         int a = ev.getActionMasked();
         if (a == MotionEvent.ACTION_DOWN) {
            this.userTouching = true;
         } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            this.userTouching = false;
            sv.post(() -> this.followPaused = !this.isNearBottom(sv));
            this.setJumpVisible(this.followPaused);
         }
         return false;
      });
      sv.setOnScrollChangeListener((v, sx, sy, osx, osy) -> {
         if (!this.userTouching) return;
         this.followPaused = !this.isNearBottom(sv);
      });
   }

   private FrameLayout buildJumpHolder(ScrollView sv) {
      FrameLayout holder = new FrameLayout(this.activity);
      holder.addView(sv, new FrameLayout.LayoutParams(-1, -1));
      TextView jump = this.ghostButton("\u2193 \u56de\u5230\u6700\u65b0");
      jump.setTextColor(this.col(color.accent));
      jump.setVisibility(View.GONE);
      jump.setOnClickListener((v2) -> {
         this.followPaused = false;
         this.setJumpVisible(false);
         if (this.scroll != null) this.scroll.fullScroll(130);
      });
      FrameLayout.LayoutParams jlp = new FrameLayout.LayoutParams(-2, -2);
      jlp.gravity = 8388693;
      jlp.setMargins(0, 0, this.dp(4), this.dp(8));
      holder.addView(jump, jlp);
      this.jumpBtn = jump;
      return holder;
   }

   private void addCloseRow(LinearLayout box) {
      Button close = this.ghostButton(GmShellText.closeLabel());
      close.setOnClickListener((v) -> {
         if (this.dialog != null) this.dialog.dismiss();
      });
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      row.addView(close);
      box.addView(row, new LinearLayout.LayoutParams(-1, -2));
   }

   private Dialog buildDialog(LinearLayout box) {
      Dialog dlg = new Dialog(this.activity);
      dlg.setContentView(box);
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int) (this.activity.getResources().getDisplayMetrics().widthPixels * 0.94F);
         lp.height = (int) (this.activity.getResources().getDisplayMetrics().heightPixels * 0.8F);
         dlg.getWindow().setAttributes(lp);
      }
      return dlg;
   }

   private void bindDialogState(Dialog dlg, TextView body, ScrollView sv) {
      this.dialog = dlg;
      this.bodyView = body;
      this.scroll = sv;
      dlg.setOnDismissListener((d) -> {
         this.h.ui().removeCallbacksAndMessages(TICK_TOKEN);
         this.dialog = null;
         this.bodyView = null;
         this.scroll = null;
         this.jumpBtn = null;
         this.userTouching = false;
         this.followPaused = false;
      });
   }

   private static final class ScrollBody {
      final ScrollView sv;
      final TextView body;

      ScrollBody(ScrollView sv, TextView body) {
         this.sv = sv;
         this.body = body;
      }
   }

   void show(long roomId) {
      LinearLayout box = this.buildRootBox();
      this.addTitle(box);
      this.addTip(box);
      ScrollBody sb = this.buildScrollBody();
      ScrollView sv = sb.sv;
      TextView body = sb.body;
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      this.bindScrollGestures(sv);
      FrameLayout holder = this.buildJumpHolder(sv);
      box.addView(holder, slp);
      this.addCloseRow(box);
      Dialog dlg = this.buildDialog(box);
      this.bindDialogState(dlg, body, sv);
      dlg.show();
      this.h.ui().postAtTime(this.tick, TICK_TOKEN, SystemClock.uptimeMillis() + 700L);
   }
}
