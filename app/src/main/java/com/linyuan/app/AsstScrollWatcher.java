package com.linyuan.app;

import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ScrollView;


/** 助手面板的贴底与「↓」悬浮按钮（r627 从 AssistantPanel 外提）。 */
final class AsstScrollWatcher {

    interface Host {
        MainActivity activity();
    }

    private final Host host;
    private final ScrollView scroll;
    private final FrameLayout downLayer;

    private boolean userTouching = false;
    private Button scrollDownBtn;

    AsstScrollWatcher(Host host, ScrollView scroll, FrameLayout downLayer) {
        this.host = host;
        this.scroll = scroll;
        this.downLayer = downLayer;
    }

    private MainActivity act() { return host.activity(); }

    void bind() {
        attachTouchWatcher();
        createScrollDownButton();
        attachVisibilityWatcher();
    }

    void scrollToBottom() {
        scroll.post(() -> {
            if (userTouching) {
                return;
            }
            scroll.fullScroll(View.FOCUS_DOWN);
        });
    }

    /** 手指按住期间不自动贴底；松手/取消 1.2 秒后才恢复贴底。 */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void attachTouchWatcher() {
        scroll.setOnTouchListener((v, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                userTouching = true;
            } else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                    || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                scroll.postDelayed(() -> { userTouching = false; }, 1200);
            }
            return false;
        });
    }

    /** 右下角「↓」悬浮按钮：点了就取消触摸态、直接贴底并自我隐藏。 */
    private void createScrollDownButton() {
        scrollDownBtn = new Button(act());
        scrollDownBtn.setText("↓");
        scrollDownBtn.setTextColor(act().col(R.color.text));
        scrollDownBtn.setTextSize(14);
        scrollDownBtn.setAllCaps(false);
        scrollDownBtn.setBackgroundResource(R.drawable.fab_accent);
        scrollDownBtn.setMinWidth(0);
        scrollDownBtn.setMinHeight(0);
        scrollDownBtn.setPadding(0, 0, 0, 0);
        scrollDownBtn.setVisibility(View.GONE);
        scrollDownBtn.setOnClickListener(v -> {
            userTouching = false;
            scroll.fullScroll(View.FOCUS_DOWN);
            scrollDownBtn.setVisibility(View.GONE);
        });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                act().dp(40), act().dp(40));
        blp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;
        blp.setMargins(0, 0, act().dp(10), act().dp(10));
        downLayer.addView(scrollDownBtn, blp);
    }

    /** 滚离底部超过 80dp 才显示「↓」，回到附近就收起。 */
    private void attachVisibilityWatcher() {
        scroll.getViewTreeObserver().addOnScrollChangedListener(() -> {
            if (scrollDownBtn == null) {
                return;
            }
            View child = scroll.getChildAt(0);
            if (child == null) {
                return;
            }
            int diff = child.getBottom() - (scroll.getHeight() + scroll.getScrollY());
            scrollDownBtn.setVisibility(diff > act().dp(80) ? View.VISIBLE : View.GONE);
        });
    }
}