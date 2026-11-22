package com.linyuan.app.ui;

/**
 * 自绘面板需要的宿主 UI 能力。MainActivity 实现它，面板不再直接抓 Activity 的包内方法。
 */
public interface UiHost {

    int dp(int value);

    int col(int resId);

    void toast(String message);

    int dialogWidthPx(float fraction);

    void showStyledConfirm(String title, String message, String confirmText,
                           boolean danger, Runnable onConfirm);
}
