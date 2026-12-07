package com.linyuan.app.ui;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.linyuan.app.R;

/** 浏览器面板的五个浮层：进度条、状态文字、小岛、返回键、登录预填条。V3-014 外提。 */
final class BrowserOverlayViews {

    private final Activity activity;
    private final FrameLayout panel;
    private final BrowserLoginFlow loginFlow;
    private final Runnable onBack;

    private ProgressBar progress;
    private TextView statusText;
    private BrowserIslandView island;
    private TextView loginBar;

    BrowserOverlayViews(Activity activity, FrameLayout panel,
                        BrowserLoginFlow loginFlow, Runnable onBack) {
        this.activity = activity;
        this.panel = panel;
        this.loginFlow = loginFlow;
        this.onBack = onBack;
    }

    void addAll() {
        addProgressBar();
        addStatusText();
        addIsland();
        addBackButton();
        addLoginBar();
    }

    ProgressBar progress() { return progress; }

    TextView statusText() { return statusText; }

    BrowserIslandView island() { return island; }

    TextView loginBar() { return loginBar; }

    /** 顶部 3dp 细进度条（首页加载进度）。 */
    private void addProgressBar() {
        progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        plp.gravity = Gravity.TOP;
        panel.addView(progress, plp);
    }

    /** 进度条下面那条状态文字（白色半透明底）。 */
    private void addStatusText() {
        statusText = new TextView(activity);
        statusText.setTextSize(11.5f);
        statusText.setTextColor(color(R.color.text));
        statusText.setBackgroundColor(0xE6FFFFFF);
        statusText.setPadding(dp(14), dp(7), dp(14), dp(7));
        statusText.setVisibility(View.GONE);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.TOP;
        slp.topMargin = dp(3);
        panel.addView(statusText, slp);
    }

    /** 顶部居中的 34dp 小岛（页面标题滚动条）。 */
    private void addIsland() {
        island = new BrowserIslandView(activity);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        ilp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        ilp.topMargin = dp(10);
        panel.addView(island, ilp);
        island.setVisibility(View.GONE);
    }

    /** 左下角「‹」返回键（悬浮 42dp）。 */
    private void addBackButton() {
        Button back = new Button(activity);
        back.setText("‹");
        back.setTextSize(20f);
        back.setAllCaps(false);
        back.setBackgroundResource(R.drawable.btn_secondary);
        back.setTextColor(color(R.color.text));
        back.setMinWidth(0);
        back.setMinimumWidth(0);
        back.setAlpha(0.72f);
        back.setPadding(0, 0, 0, dp(2));
        back.setOnClickListener(v -> onBack.run());
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(42), dp(42));
        blp.gravity = Gravity.BOTTOM | Gravity.START;
        blp.setMargins(dp(10), 0, 0, dp(14));
        panel.addView(back, blp);
    }

    /** 底部居中的「已存账号」预填条：点一下填，长按忘掉。 */
    private void addLoginBar() {
        loginBar = new TextView(activity);
        loginBar.setTextSize(12f);
        loginBar.setTextColor(color(R.color.text));
        loginBar.setBackgroundResource(R.drawable.btn_secondary);
        loginBar.setPadding(dp(14), dp(8), dp(14), dp(8));
        loginBar.setSingleLine(true);
        loginBar.setEllipsize(android.text.TextUtils.TruncateAt.END);
        loginBar.setAlpha(0.94f);
        loginBar.setVisibility(View.GONE);
        loginBar.setOnClickListener(v -> loginFlow.fillSavedLoginAsync());
        loginBar.setOnLongClickListener(v -> {
            loginFlow.confirmForgetLogin();
            return true;
        });
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        glp.setMargins(dp(60), 0, dp(60), dp(16));
        panel.addView(loginBar, glp);
        loginFlow.bindBar(loginBar);
    }

    private int color(int resId) {
        try {
            return activity.getResources().getColor(resId, activity.getTheme());
        } catch (Throwable t) {
            return 0xFF888888;
        }
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }
}