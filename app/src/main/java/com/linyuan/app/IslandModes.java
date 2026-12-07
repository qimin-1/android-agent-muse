package com.linyuan.app;

import com.linyuan.app.core.SystemIslandLog;

/** 灵动岛的待命/桌面常驻/触摸三态编排（V3-019 从 SystemIslandService 外提，顺序与日志不变）。 */
final class IslandModes {

    private final SystemIslandService p;

    IslandModes(SystemIslandService p) {
        this.p = p;
    }

    void enterSticky() {
        p.runNow(() -> {
            p.stickyWanted = true;
            p.tapActionWanted = null;
            p.startWatchdog();
            if (!p.attach()) {
                return;
            }
            try {
                if (p.island == null) {
                    return;
                }
                p.island.setSticky(true);

                p.setTouchable(p.desktopPersistentWanted);
            } catch (Throwable t) {
                android.util.Log.w("VC_ISLAND", SystemIslandLog.callStickyFailed(t));
            }
        });
    }

    void exitStandby() {
        p.stickyWanted = false;
        p.tapActionWanted = null;

        if (!p.desktopPersistentWanted) {
            p.stopWatchdog();
        }
        p.runNow(() -> {
            try {
                if (p.island != null) {
                    p.island.setSticky(false);
                }

                p.setTouchable(p.desktopPersistentWanted);
            } catch (Throwable ignored) {
                /* 岛已销毁时忽略 */
            }
        });
    }

    void setDesktopPersistent(final boolean on, final Runnable onDoubleTap) {
        p.runNow(() -> {
            try {
                p.desktopPersistentWanted = on;
                p.doubleTapAction = onDoubleTap;
                p.tripleTapAction = on ? p::pauseScreenOperator : null;
                if (on) {
                    if (!p.attach()) {
                        return;
                    }
                    if (p.island == null) {
                        return;
                    }

                    p.island.setSticky(true);
                    p.island.setDesktopPersistent(true);
                    p.applyTapActions();
                    p.setTouchable(true);
                    p.island.refreshNow();
                } else {
                    if (p.island != null) {
                        p.applyTapActions();
                        p.island.setDesktopPersistent(false);

                        if (p.stickyWanted) {
                            p.island.setSticky(true);
                        } else {
                            p.island.setSticky(false);
                        }
                    }
                    p.setTouchable(false);
                    if (!p.stickyWanted) {
                        p.stopWatchdog();
                    }
                }
            } catch (Throwable t) {
                android.util.Log.w("VC_ISLAND", SystemIslandLog.desktopPersistFailed(t));
            }
        });
    }
}