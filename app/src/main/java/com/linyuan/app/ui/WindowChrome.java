package com.linyuan.app.ui;

import com.linyuan.app.FloatBallService;
import com.linyuan.app.R;
import com.linyuan.app.core.SettingsLogText;
import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.core.SystemPanelText;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;

/**
 * 启动期的窗口外壳（r640 从 MainActivity 外提）：设置页粘贴菜单、启动淡入、导航条 inset、
 * 悬浮球权限引导与震动。
 *
 * <p>都是「界面边缘」的一次性动作：不改业务状态，只碰 decor 树、系统权限与系统服务。
 */
public final class WindowChrome {

    public interface Host {
        Activity activity();

        SharedPreferences prefs();

        void toast(String text);
    }

    private final Host host;

    public WindowChrome(Host host) {
        this.host = host;
    }

    /** 设置页输入框的「粘贴」按钮菜单。 */
    public void initPasteMenus() {
        try {
            View sp = host.activity().findViewById(R.id.settingsPanel);
            if (sp instanceof ViewGroup) {
                MaskedFieldMenu.attachTree((ViewGroup) sp);
            }
        } catch (Throwable t) {
            android.util.Log.w("VC_SETTINGS", SettingsLogText.pasteButtonInitFailed(t));
        }
    }

    /** 启动淡入。 */
    public void fadeInContent() {
        View decorRoot = host.activity().findViewById(android.R.id.content);
        decorRoot.setAlpha(0f);
        decorRoot.animate().alpha(1f).setDuration(320).start();
    }

    /**
     * Android 15 强制 edge-to-edge 后，布局里的 fitsSystemWindows 不再把输入条抬到
     * 手势导航条上方 —— 发送「＋」的下半截落在导航条触摸区里，点不到。
     * 这里显式按 navigationBars inset 给根布局加底部内边距。
     */
    public void applyNavigationBarInset() {
        if (Build.VERSION.SDK_INT < 35) {
            return;
        }
        View content = host.activity().findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        final int baseBottom = content.getPaddingBottom();
        content.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom = 0;
            if (Build.VERSION.SDK_INT >= 30) {
                bottom = insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom;
            } else {
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), baseBottom + bottom);
            return insets;
        });
        content.requestApplyInsets();
    }

    public void setupFloatBallAndBackground() {
        final Activity act = host.activity();
        if (Settings.canDrawOverlays(act)) {
            FloatBallService.start(act);
            return;
        }
        SharedPreferences sp = host.prefs();
        if (sp.getBoolean("overlayPromptShown", false)) {
            return;
        }
        sp.edit().putBoolean("overlayPromptShown", true).apply();
        StyledDialog.confirm(act, SystemPanelText.overlayConfirmTitle(),
                SystemPanelText.overlayConfirmBody(),
                SystemPanelText.overlayConfirmButton(), false, () -> {
                    try {
                        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:" + act.getPackageName()));
                        act.startActivity(intent);
                    } catch (Exception e) {
                        host.toast(SystemPanelText.overlayManual());
                    }
                });
    }

    public void vibrate(long ms) {
        try {
            android.os.Vibrator vibrator = (android.os.Vibrator)
                    host.activity().getSystemService(Activity.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) {
                return;
            }
            vibrator.vibrate(android.os.VibrationEffect.createOneShot(ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {}
    }
}