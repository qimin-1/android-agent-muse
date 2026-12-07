package com.linyuan.app.ui;

import android.view.MotionEvent;

/**
 * 灵动岛的状态推送与手势判定：语音/工具/流式/朗读各状态的写入、常驻与置顶开关、
 * 双击/三连点识别。V3-014 从 BrowserIslandView 外提，视图只保留公开门面。
 */
final class BrowserIslandPusher {

    private final BrowserIslandView v;

    BrowserIslandPusher(BrowserIslandView v) {
        this.v = v;
    }

    void setDesktopPersistent(boolean on) {
        v.desktopPersistent = on;
        v.ui.post(() -> {
            if (!on && !v.sticky) {
                v.hideIsland();
            } else {
                touchEvent();
            }
        });
    }

    void setInCall(boolean on) {
        v.inCall = on;
        v.ui.post(this::touchEvent);
    }

    void setAiSpeaking(boolean on) {
        v.aiSpeaking = on;
        v.ui.post(this::touchEvent);
    }

    void keepSpokenAlive() {
        if (v.spokenActive) {
            v.lastSpokenAt = System.currentTimeMillis();
        }
    }

    void pushReset() {
        synchronized (v.lock) {
            v.mode = IslandViewCore.ST_IDLE;
            v.statusText = "";
            v.toolText = "";
            v.streamBuf.setLength(0);
            v.spokenActive = false;
        }
        v.shownEnd = 0;
        v.lastLeft = "";
        v.lastRight = "";
        v.marqueeInit = false;
        v.marqueeDone = false;
        v.marqueeFrac = 0f;
        v.lastMarqueeSrc = null;
        v.lastSpokenSrc = null;
        v.lastMarqueeLen = 0;
        touchEvent();
    }

    void pushStatus(String s) {
        synchronized (v.lock) {
            v.mode = IslandViewCore.ST_STATUS;
            v.statusText = s == null ? "" : s;
        }
        unlockMarquee();
        touchEvent();
    }

    void pushThink() {
        synchronized (v.lock) {
            v.mode = IslandViewCore.ST_THINK;
        }
        unlockMarquee();
        touchEvent();
    }

    void pushTool(String name, String argSummary) {
        synchronized (v.lock) {
            v.mode = IslandViewCore.ST_TOOL;
            String a = argSummary == null ? "" : argSummary.replace("\n", " ").trim();
            if (a.length() > 30) {
                a = a.substring(0, 30) + "…";
            }
            v.toolText = (name == null ? "" : name) + (a.isEmpty() ? "" : "  " + a);
        }
        unlockMarquee();
        touchEvent();
    }

    void pushToolDone(String name) {
        synchronized (v.lock) {
            v.mode = IslandViewCore.ST_TOOL;
            v.toolText = BrowserIslandText.toolReturned(name);
        }
        unlockMarquee();
        touchEvent();
    }

    void pushStream(String delta) {
        if (delta == null || delta.isEmpty()) {
            return;
        }
        synchronized (v.lock) {
            v.mode = IslandViewCore.ST_STREAM;
            v.streamBuf.append(delta);

            if (v.streamBuf.length() > 400) {
                v.streamBuf.delete(0, v.streamBuf.length() - 400);
            }
        }
        unlockMarquee();
        touchEvent();
    }

    void setStream(String full) {
        synchronized (v.lock) {
            v.mode = IslandViewCore.ST_STREAM;
            v.streamBuf.setLength(0);
            if (full != null) {
                v.streamBuf.append(full);
            }
        }
        unlockMarquee();
        touchEvent();
    }

    void pushDone() {
        synchronized (v.lock) {
            v.mode = IslandViewCore.ST_DONE;
        }
        unlockMarquee();
        touchEvent();
    }

    void pushSpoken(String full, int idx) {
        if (full == null || full.isEmpty()) {
            return;
        }
        synchronized (v.lock) {
            v.mode = IslandViewCore.ST_STREAM;
            v.spokenText = full;
            v.spokenActive = true;
            v.spokenIdx = Math.max(0, Math.min(full.length(), idx));
        }

        unlockMarquee();
        v.lastSpokenAt = System.currentTimeMillis();
        touchEvent();
    }

    void clearSpoken() {
        synchronized (v.lock) {
            v.spokenActive = false;
            v.spokenText = null;
        }
        touchEvent();
    }

    void pushLevel(float lv) {
        v.level = Math.max(0f, Math.min(1f, lv));
        v.lastLevelAt = System.currentTimeMillis();
        v.ensureTicker();
    }

    void setSticky(boolean on) {
        v.sticky = on;
        v.ui.post(() -> {
            if (!on) {
                return;
            }
            v.dirty = true;
            v.ensureTicker();
        });
    }

    void setDoubleTapAction(Runnable r) {
        v.ui.post(() -> {
            v.doubleTapAction = r;
            refreshTappable();
        });
    }

    /** 连点三下（灵动岛常驻时的手势）：给"暂停屏幕操作员"用。 */
    void setTripleTapAction(Runnable r) {
        v.ui.post(() -> {
            v.tripleTapAction = r;
            refreshTappable();
        });
    }

    private void refreshTappable() {
        v.tappable = (v.doubleTapAction != null) || (v.tripleTapAction != null);
        v.setClickable(v.tappable);
        v.setFocusable(v.tappable);
    }

    boolean onTouch(MotionEvent ev) {

        if (!v.tappable) {
            return false;
        }
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            long now = System.currentTimeMillis();
            if (v.tapCount > 0 && now - v.tapTimes[v.tapCount - 1] > IslandViewCore.DOUBLE_TAP_MS) {
                v.tapCount = 0;
            }
            if (v.tapCount < 3) {
                v.tapTimes[v.tapCount] = now;
            }
            v.tapCount++;
            if (v.tapCount == 2) {
                // 不当场判双击：可能是三连点的第二下，等一个间隔再说
                v.ui.removeCallbacks(v.fireDouble);
                v.ui.postDelayed(v.fireDouble, IslandViewCore.DOUBLE_TAP_MS);
            } else if (v.tapCount >= 3) {
                v.ui.removeCallbacks(v.fireDouble);
                v.tapCount = 0;
                Runnable r = v.tripleTapAction;
                if (r != null) {
                    try { r.run(); } catch (Throwable t) {
                        android.util.Log.w("VC_ISLAND", BrowserIslandText.tripleTapFailed(t));
                    }
                }
            }
            return true;
        }

        return action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_MOVE
                || action == MotionEvent.ACTION_CANCEL;
    }

    void setDetachCallback(Runnable r) {
        v.detachCallback = r;
    }

    void refreshNow() {
        v.dirty = true;
        v.ensureTicker();
    }

    void touchEvent() {
        v.lastEventAt = System.currentTimeMillis();
        v.dirty = true;
        v.ensureTicker();
    }

    private void unlockMarquee() {
        v.marqueeDone = false;
    }
}