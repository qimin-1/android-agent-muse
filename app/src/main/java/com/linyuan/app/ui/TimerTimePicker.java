package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;

import java.util.function.Consumer;

/** 助手定时面板的「时:分」滚轮选择弹窗（r620 从 TimerSheet 外提，行为与原实现逐行一致）。 */
public class TimerTimePicker {

    /** 按钮工厂：由发起方提供，保证与其它弹窗同一套按钮样式。 */
    public interface BtnFactory {
        TextView make(String text);
    }

    private final Activity act;
    private final UiHost ui;
    private final BtnFactory buttons;

    public TimerTimePicker(Activity act, UiHost ui, BtnFactory buttons) {
        this.act = act;
        this.ui = ui;
        this.buttons = buttons;
    }

    public void pick(final Consumer<String> onPicked) {
        pick(onPicked, 0, 0);
    }

    public void pick(final Consumer<String> onPicked, int initH, int initM) {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildTimePickerRoot();

        // ---- 两个自绘滚轮（上/中/下三行都画）----
        WheelView[] picks = addWheelPickers(root, initH, initM);
        final WheelView hourPick = picks[0];
        final WheelView minPick = picks[1];

        // ---- 底部按钮（跟 App 其它弹窗同一套样式）----
        addTimeFooterButtons(root, d, hourPick, minPick, onPicked);

        d.setContentView(root);
        applyTimePickerWindow(d);
        d.show();
    }

    private LinearLayout buildTimePickerRoot() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.col(R.color.surface));
        bg.setCornerRadius(ui.dp(18));
        bg.setStroke(ui.dp(1), ui.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(12));

        TextView title = new TextView(act);
        title.setText(TimerText.pickTimeTitle());
        title.setTextColor(ui.col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
        return root;
    }

    /** 加滚轮 + 预览行 + 提示，返回 {时, 分} 两个滚轮供按钮读值。 */
    private WheelView[] addWheelPickers(LinearLayout root, int initH, int initM) {
        LinearLayout wheels = buildWheelRow();

        // 预览行：随滚轮实时更新（"当前是几点了"一眼可见）
        TextView preview = buildWheelPreview();

        final WheelView hourPick = new WheelView(act);
        final WheelView minPick = new WheelView(act);
        for (WheelView w : new WheelView[]{hourPick, minPick}) {
            w.applyColors(ui.col(R.color.text), ui.col(R.color.accent),
                    ui.col(R.color.accentSoft), ui.col(R.color.border), ui.col(R.color.surface));
        }
        String[] hours = new String[24];
        for (int i = 0; i < 24; i++) {
            hours[i] = TimerText.hourLabel(i);
        }
        String[] mins = new String[60];
        for (int i = 0; i < 60; i++) {
            mins[i] = TimerText.minuteLabel(i);
        }

        final Runnable refreshPreview = buildWheelPreviewRefresher(preview, hourPick, minPick);
        hourPick.setUp(hours, Math.max(0, Math.min(23, initH)), refreshPreview);
        minPick.setUp(mins, Math.max(0, Math.min(59, initM)), refreshPreview);
        refreshPreview.run();

        addWheelColumn(wheels, hourPick, 0);
        addWheelColumn(wheels, minPick, ui.dp(10));
        root.addView(wheels);

        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.setMargins(0, ui.dp(6), 0, 0);
        root.addView(preview, plp);

        addWheelTip(root);
        return new WheelView[]{hourPick, minPick};
    }

    /** 两轮并排的容器：水平居中、上 12dp 下 4dp。 */
    private LinearLayout buildWheelRow() {
        LinearLayout wheels = new LinearLayout(act);
        wheels.setOrientation(LinearLayout.HORIZONTAL);
        wheels.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.setMargins(0, ui.dp(12), 0, ui.dp(4));
        wheels.setLayoutParams(wlp);
        return wheels;
    }

    /** 22sp 加粗 accent 色的预览文字（内容由 refresher 填）。 */
    private TextView buildWheelPreview() {
        TextView preview = new TextView(act);
        preview.setTextSize(22);
        preview.setTypeface(null, Typeface.BOLD);
        preview.setTextColor(ui.col(R.color.accent));
        preview.setGravity(Gravity.CENTER);
        return preview;
    }

    /** 滚轮一动就把预览刷成「时:分」。 */
    private Runnable buildWheelPreviewRefresher(TextView preview, WheelView hourPick, WheelView minPick) {
        return () -> preview.setText(
                String.format(java.util.Locale.ROOT, "%02d:%02d",
                        hourPick.getIndex(), minPick.getIndex()));
    }

    /** 两个滚轮各占一半宽度；第二个用 marginStartPx 与第一个隔开。 */
    private void addWheelColumn(LinearLayout wheels, WheelView w, int marginStartPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(marginStartPx);
        w.setLayoutParams(lp);
        wheels.addView(w);
    }

    /** 底部一行「上下滑动选择」提示。 */
    private void addWheelTip(LinearLayout root) {
        TextView tip = new TextView(act);
        tip.setText(TimerText.wheelTip());
        tip.setTextColor(ui.col(R.color.faint));
        tip.setTextSize(11);
        tip.setGravity(Gravity.CENTER);
        root.addView(tip);
    }

    private void addTimeFooterButtons(LinearLayout root, final Dialog d,
                                      final WheelView hourPick, final WheelView minPick,
                                      final Consumer<String> onPicked) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, ui.dp(14), 0, 0);
        row.setLayoutParams(rlp);

        TextView cancel = buttons.make(CommonLabels.cancel());
        cancel.setTextColor(ui.col(R.color.muted));
        cancel.setBackgroundResource(R.drawable.btn_ghost);
        cancel.setOnClickListener(v -> d.dismiss());
        row.addView(cancel);

        TextView ok = buttons.make(CommonLabels.confirm());
        ok.setTextColor(ui.col(R.color.onAccent));
        ok.setTypeface(null, Typeface.BOLD);
        ok.setBackgroundResource(R.drawable.btn_primary);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.setMarginStart(ui.dp(8));
        ok.setOnClickListener(v -> {
            int h = hourPick.getIndex();
            int m = minPick.getIndex();
            d.dismiss();
            onPicked.accept(String.format(java.util.Locale.ROOT, "%02d:%02d", h, m));
        });
        row.addView(ok, olp);
        root.addView(row);
    }

    private void applyTimePickerWindow(Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = ui.dialogWidthPx(0.86F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
    }
}