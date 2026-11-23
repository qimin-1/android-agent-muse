package com.linyuan.app.core;

import android.app.KeyguardManager;
import android.content.Context;
import android.os.PowerManager;

/**
 * 点亮屏幕 / 解开非安全锁屏（用户 2026-10-19 需求）。
 *
 * <p>场景：定时任务/定时激活在**息屏或锁屏**状态下触发时，需要先把屏幕点亮、把滑动锁屏划开，
 * 屏幕操作员子智能体才能接着操作界面。
 *
 * <p>两个刻意的边界：
 * <ul>
 *   <li>点亮屏幕**只用 Context**（PowerManager），不依赖无障碍服务 —— 定时任务触发时
 *       无障碍可能压根没开，绑上去会让"点亮"也跟着失效。</li>
 *   <li>**安全锁屏不碰**：要密码/图案/指纹的锁屏，Android 从设计上禁止应用操作密码框；
 *       盲敲会触发系统锁定。这里如实返回 false，绝不猜密码。</li>
 * </ul>
 */
public final class ScreenWake {

    private ScreenWake() { }

    private static PowerManager pm(Context c) {
        return (PowerManager) c.getApplicationContext().getSystemService(Context.POWER_SERVICE);
    }

    private static KeyguardManager km(Context c) {
        return (KeyguardManager) c.getApplicationContext().getSystemService(Context.KEYGUARD_SERVICE);
    }

    /** 屏幕现在亮着（可交互）吗。 */
    public static boolean isScreenOn(Context c) {
        try {
            PowerManager p = pm(c);
            return p == null || p.isInteractive();
        } catch (Throwable ignored) {
            return true;
        }
    }

    /** 是否处于锁屏（含安全锁屏）。 */
    public static boolean isLocked(Context c) {
        try {
            KeyguardManager k = km(c);
            return k != null && k.isKeyguardLocked();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 安全锁屏（要密码/图案/指纹）。 */
    public static boolean isSecureLock(Context c) {
        try {
            KeyguardManager k = km(c);
            return k != null && k.isKeyguardSecure();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 点亮屏幕（息屏时）。
     *
     * <p>{@code ACQUIRE_CAUSES_WAKEUP} 是必须的：普通 PARTIAL_WAKE_LOCK 只保 CPU 不点屏。
     * 点亮后留 3 秒再释放，否则系统会立刻又息屏、锁屏画面都来不及画出来。
     */
    @SuppressWarnings("deprecation")
    public static boolean wakeScreen(Context c) {
        if (isScreenOn(c)) return true;
        try {
            PowerManager p = pm(c);
            if (p == null) return false;
            PowerManager.WakeLock wl = p.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK
                            | PowerManager.ACQUIRE_CAUSES_WAKEUP
                            | PowerManager.ON_AFTER_RELEASE,
                    "linyuan:wakescreen");
            wl.acquire(10_000L);
            final PowerManager.WakeLock hold = wl;
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                try { if (hold.isHeld()) hold.release(); } catch (Throwable ignored) { }
            }, 3000L);
            return true;
        } catch (Throwable t) {
            android.util.Log.w("VC_WAKE", ScreenWakeText.screenOnFailed(t.getMessage()));
            return false;
        }
    }
}
