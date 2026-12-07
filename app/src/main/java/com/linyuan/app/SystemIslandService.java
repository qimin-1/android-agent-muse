package com.linyuan.app;

import com.linyuan.app.assistant.SubAgentRunner;
import com.linyuan.app.core.SystemIslandLog;

import com.linyuan.app.ui.BrowserIslandView;
import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;

public class SystemIslandService {

    private static SystemIslandService sInstance;

    private static final int CAPSULE_MIN_H_DP = 26;

    private static final int CAPSULE_PAD_Y_DP = 4;

    private static final int CAPSULE_MAX_H_DP = 34;

    private static final int IDLE_LOBE_DP = 34;

    private static final int NARROW_LOBE_DP = 18;

    private static final int WORK_LOBE_DP = 58;

    private int normalX = 0;

    private static final int GAP_SIDE_MARGIN_DP = 2;

    private final Context appCtx;
    private WindowManager wm;
    BrowserIslandView island;
    private WindowManager.LayoutParams lp;
    private volatile boolean attached = false;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final IslandModes modes = new IslandModes(this);

    /** 主线程直接跑，否则投到 UI 队列（模式编排统一走这里）。 */
    void runNow(Runnable job) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            job.run();
        } else {
            ui.post(job);
        }
    }

    volatile boolean stickyWanted = false;
    volatile Runnable tapActionWanted = null;

    private final Runnable reattachSoon = new Runnable() {
        @Override
        public void run() {
            if (islandDetachIsFinal) return;
            try {
                android.util.Log.w("VC_ISLAND", SystemIslandLog.removedRewarn());
                detach();
                if (attach() && island != null && (stickyWanted || desktopPersistentWanted)) {

                    island.setSticky(true);
                    if (desktopPersistentWanted) {
                        island.setDesktopPersistent(true);
                    }
                    applyTapActions();
                    setTouchable(desktopPersistentWanted);
                    island.refreshNow();
                }
            } catch (Throwable t) {
                android.util.Log.w("VC_ISLAND", SystemIslandLog.immediateRewarnFailed(t));
            }
        }
    };

    private volatile boolean islandDetachIsFinal = false;

    private SystemIslandService(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
    }

    public static synchronized SystemIslandService get(Context ctx) {
        if (sInstance == null) sInstance = new SystemIslandService(ctx);
        return sInstance;
    }

    public BrowserIslandView island() {
        return island;
    }

    public boolean isAttached() {
        return attached && island != null;
    }

    public boolean attach() {
        if (isAlreadyOnScreen()) return true;
        if (!canDrawOverlays()) return false;
        if (Looper.myLooper() != Looper.getMainLooper()) {

            ui.post(this::attach);
            return false;
        }
        try {
            return mountIsland();
        } catch (Throwable t) {
            android.util.Log.w("VC_ISLAND", SystemIslandLog.mountFailed(t));
            island = null;
            lp = null;
            attached = false;
            return false;
        }
    }

    private boolean isAlreadyOnScreen() {
        if (!(attached && island != null)) return false;
        if (island.isAttachedToWindow()) return true;
        android.util.Log.w("VC_ISLAND", SystemIslandLog.windowGoneCleanup());
        detach();
        return false;
    }

    private boolean mountIsland() {
        int type = overlayType();
        android.util.Log.i("VC_ISLAND", SystemIslandLog.mountStart(type));

        Context winCtx = resolveWindowContext(type);
        wm = (WindowManager) winCtx.getSystemService(Context.WINDOW_SERVICE);
        if (wm == null) return false;
        island = new BrowserIslandView(winCtx);

        wireDetachCallback();

        int[] capsule = measureCapsule();
        int capH = capsule[0];
        int holeH = capsule[1];
        int y = capsuleWindowY(capH, holeH);

        lp = buildIslandParams(type, capH, y);

        wm.addView(island, lp);
        attached = true;

        applyCameraGap();

        android.util.Log.i("VC_ISLAND", SystemIslandLog.mounted(capH, holeH, dp(CAPSULE_PAD_Y_DP), y));
        return true;
    }

    private Context resolveWindowContext(int type) {
        Context winCtx;
        AssistantAccessibilityService acc = AssistantAccessibilityService.instance();
        if (type == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY && acc != null) {
            winCtx = acc;
        } else {
            winCtx = appCtx;
        }
        return winCtx;
    }

    private void wireDetachCallback() {
        island.setDetachCallback(() -> {
            if (Looper.myLooper() == Looper.getMainLooper()) reattachSoon.run();
            else ui.post(reattachSoon);
        });
    }

    private int[] measureCapsule() {
        int[] hole = cameraHoleRect(appCtx);
        int holeH = hole != null ? (hole[3] - hole[1]) : 0;
        int capH = holeH > 0
                ? holeH + dp(CAPSULE_PAD_Y_DP) * 2
                : Math.max(dp(CAPSULE_MIN_H_DP), IslandGeometry.cutoutBottom(appCtx) / 2);
        capH = Math.min(capH, dp(CAPSULE_MAX_H_DP));
        return new int[]{capH, holeH};
    }

    private int capsuleWindowY(int capH, int holeH) {
        int y = 0;
        int camCy = cameraHoleCenterY(appCtx);
        if (camCy > 0) {
            y = Math.max(0, camCy - capH / 2);
            android.util.Log.i("VC_ISLAND", SystemIslandLog.cameraCenter(camCy, holeH, capH, y));
        } else {
            android.util.Log.i("VC_ISLAND", SystemIslandLog.noCameraCenter());
        }
        return y;
    }

    private WindowManager.LayoutParams buildIslandParams(int type, int capH, int y) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                capH,
                type,

                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | (touchableMode ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.x = 0;
        lp.y = y;

        if (Build.VERSION.SDK_INT >= 30) {
            try { lp.setFitInsetsTypes(0); } catch (Throwable ignored) { }
        }
        return lp;
    }

    private void applyCameraGap() {
        Rect cr = cutoutRect(appCtx);
        if (cr != null && cr.width() > 0) {
            int gapW = cr.width() + dp(GAP_SIDE_MARGIN_DP) * 2;
            int[] lobes = lobeWidths(gapW);
            island.enableCameraGap(gapW, lobes[0], lobes[1], lobes[2]);
            alignGapToCutout(cr, gapW, lobes);
            android.util.Log.i("VC_ISLAND", SystemIslandLog.cutoutLobes(cr.width(), gapW, lobes[0], lobes[1], lobes[2]));
        } else {

            android.util.Log.i("VC_ISLAND", SystemIslandLog.noCutoutGeometry());
        }
    }

    public void setTouchable(final boolean touchable) {
        final Runnable job = () -> {
            try {

                boolean wantAcc = touchable && AssistantAccessibilityService.instance() != null;
                boolean curAcc = usedType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
                touchableMode = touchable;
                if (attached && wantAcc != curAcc) {
                    android.util.Log.i("VC_ISLAND", SystemIslandLog.typeSwitch(touchable, curAcc));
                    detach();
                    boolean ok = attach();
                    if (ok && island != null) {

                        island.setSticky(stickyWanted || desktopPersistentWanted);
                        if (desktopPersistentWanted) {
                            island.setDesktopPersistent(true);
                        }
                        applyTapActions();
                        island.refreshNow();
                    }
                    return;
                }
                if (!attached || lp == null) return;
                if (touchable) {
                    lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                } else {
                    lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                }
                if (wm != null && island != null) wm.updateViewLayout(island, lp);
            } catch (Throwable t) {
                android.util.Log.w("VC_ISLAND", SystemIslandLog.switchTouchFailed(t));
            }
        };
        if (Looper.myLooper() == Looper.getMainLooper()) job.run();
        else ui.post(job);
    }

    private volatile boolean touchableMode = false;

    public void enterSticky() {
        modes.enterSticky();
    }

    public void exitStandby() {
        modes.exitStandby();
    }

    public boolean isReady() {
        return attached && island != null;
    }

    volatile boolean desktopPersistentWanted = false;
    volatile Runnable doubleTapAction = null;

    /** 连点三下的动作（只暂停屏幕操作员）。存字段：重挂会换掉 View，必须能恢复。 */
    volatile Runnable tripleTapAction = null;

    /** 双击/三连点动作统一从这里下发：重挂后的每条路径都调它，别各写各的。 */
    void applyTapActions() {
        if (island == null) return;
        island.setDoubleTapAction(doubleTapAction);
        island.setTripleTapAction(tripleTapAction);
    }

    public boolean isDesktopPersistent() {
        return desktopPersistentWanted;
    }

    public void setDesktopPersistent(final boolean on, final Runnable onDoubleTap) {
        modes.setDesktopPersistent(on, onDoubleTap);
    }

    /**
     * 连点三下 = 只暂停屏幕操作员（用户 2026-10-16 定）。
     *
     * <p>屏幕操作员抢着用屏幕和输入的时候，用户来不及跟主助手说话去停它，所以给这个手势。
     * 只停带屏幕工具的活儿（accessibility / tap_script），别的子智能体一律不动。
     */
    void pauseScreenOperator() {
        int n = 0;
        try { n = SubAgentRunner.stopJobs(null, true); } catch (Throwable ignored) { }
        String msg = SystemIslandLog.operatorPaused(n);
        android.util.Log.i("VC_ISLAND", SystemIslandLog.tripleTap(msg));
        // 岛上直接显示这句话：走"助手说话"那条已经在用的渲染路径（后台 toast 会被系统吞掉）
        try {
            final BrowserIslandView isl = island;
            if (isl != null) {
                isl.pushSpoken(msg, msg.length());
                for (int i = 1; i <= 4; i++) ui.postDelayed(isl::keepSpokenAlive, i * 500L);
                ui.postDelayed(isl::clearSpoken, 2500L);
            }
        } catch (Throwable ignored) { }
        try {
            android.widget.Toast.makeText(appCtx, msg, android.widget.Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { }
    }

    private static final long WATCHDOG_MS = 30000L;
    private boolean watchdogOn = false;

    private final Runnable watchdog = new Runnable() {
        @Override
        public void run() {
            if (!watchdogOn) return;
            try {

                boolean missing = island == null || !island.isAttachedToWindow();
                if (missing) {
                    android.util.Log.w("VC_ISLAND", SystemIslandLog.watchdogMissing(island != null));
                    if (island != null) detach();
                    if (attach() && island != null && stickyWanted) {
                        island.setSticky(true);
                        if (desktopPersistentWanted) {
                            island.setDesktopPersistent(true);
                        }
                        applyTapActions();
                        setTouchable(desktopPersistentWanted);
                    }
                }
            } catch (Throwable t) {
                android.util.Log.w("VC_ISLAND", SystemIslandLog.watchdogFailed(t));
            }
            ui.postDelayed(this, WATCHDOG_MS);
        }
    };

    void startWatchdog() {
        if (watchdogOn) return;
        watchdogOn = true;
        ui.postDelayed(watchdog, WATCHDOG_MS);
    }

    void stopWatchdog() {
        watchdogOn = false;
        ui.removeCallbacks(watchdog);
    }

    public void noteShouldBeVisible() {
        stickyWanted = true;
        startWatchdog();
    }

    public void detach() {
        if (!attached) return;
        if (Looper.myLooper() != Looper.getMainLooper()) {
            ui.post(this::detach);
            return;
        }

        islandDetachIsFinal = true;

        try {
            if (island != null) island.setDetachCallback(null);
        } catch (Throwable ignored) { }
        try {
            if (wm != null && island != null) wm.removeView(island);
        } catch (Throwable ignored) { }
        island = null;
        lp = null;
        attached = false;
        islandDetachIsFinal = false;
    }

    public void onHostDestroyed() {
        final Runnable job = this::detach;
        if (Looper.myLooper() == Looper.getMainLooper()) job.run();
        else ui.post(job);
    }

    private int usedType = 0;

    private int overlayType() {
        if (touchableMode) {
            AssistantAccessibilityService acc = AssistantAccessibilityService.instance();
            if (acc != null) {
                usedType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
                return usedType;
            }

            android.util.Log.w("VC_ISLAND", SystemIslandLog.accessibilityMissing());
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            usedType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        } else {
            usedType = WindowManager.LayoutParams.TYPE_PHONE;
        }
        return usedType;
    }

    public boolean canTapInStatusBar() {
        return usedType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
    }

    public void onAccessibilityReady() {
        final Runnable job = () -> {
            try {
                if (island == null) return;
                boolean upgraded = usedType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
                if (island.isAttachedToWindow() && upgraded) return;
                android.util.Log.i("VC_ISLAND", SystemIslandLog.accessibilityReady(upgraded, touchableMode));
                detach();
                if (!attach()) return;
                if (island == null) return;

                island.setSticky(stickyWanted || desktopPersistentWanted);
                if (desktopPersistentWanted) {
                    island.setDesktopPersistent(true);
                }
                applyTapActions();
                island.refreshNow();
                if (lp != null) {
                    if (touchableMode) lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                    else lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                    try { if (wm != null) wm.updateViewLayout(island, lp); } catch (Throwable ignored) { }
                }
            } catch (Throwable t) {
                android.util.Log.w("VC_ISLAND", SystemIslandLog.rewarnFailed(t));
            }
        };
        if (Looper.myLooper() == Looper.getMainLooper()) job.run();
        else ui.post(job);
    }

    private boolean canDrawOverlays() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
        try {
            return android.provider.Settings.canDrawOverlays(appCtx);
        } catch (Throwable t) {
            return false;
        }
    }

    static int[] cameraHoleRect(Context ctx) {
        return IslandGeometry.cameraHoleRect(ctx);
    }

    static int cameraHoleCenterY(Context ctx) {
        return IslandGeometry.cameraHoleCenterY(ctx);
    }

    static Rect cutoutRect(Context ctx) {
        return IslandGeometry.cutoutRect(ctx);
    }

    private int dp(int v) {
        return Math.round(v * appCtx.getResources().getDisplayMetrics().density);
    }

    private int[] lobeWidths(int gapW) {
        return IslandGeometry.lobeWidths(gapW, appCtx, dp(6), dp(30),
                dp(WORK_LOBE_DP), dp(IDLE_LOBE_DP), dp(NARROW_LOBE_DP));
    }

    private void alignGapToCutout(Rect cr, int gapW, int[] lobes) {
        if (lp == null || island == null || wm == null) return;
        try {
            normalX = 0;
            lp.x = 0;
            wm.updateViewLayout(island, lp);
        } catch (Throwable t) {
            android.util.Log.w("VC_ISLAND", SystemIslandLog.seamAlignFailed(t));
        }
    }
}
