package com.linyuan.app.ui;

import com.linyuan.app.R;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 灵动岛的状态机与逐帧推进：快照、空闲收敛、分瓣/普通两种画法、跑马灯推进与显隐
 * （L-010 从 BrowserIslandView 外提为抽象基类）。
 *
 * <p>分屏文本的三段画法留在子类，通过 {@link SplitPainter} 回调进来，避免动到既有结构测试。
 */
public abstract class IslandViewCore extends LinearLayout {

    interface SplitPainter {
        void waves(boolean work);

        void idleBar();

        void text(String text, boolean spoken);
    }

    protected SplitPainter splitPainter;

    protected int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    protected IslandViewCore(Context context) {
        super(context);
    }

    protected static final int ST_IDLE = 0;
    protected static final int ST_STATUS = 1;
    protected static final int ST_THINK = 2;
    protected static final int ST_TOOL = 3;
    protected static final int ST_STREAM = 4;
    protected static final int ST_DONE = 5;
    protected static final long TICK_MS = 80;
    protected static final long TICK_FAST_MS = 33;
    protected static final long TICK_TEXT_MS = 50;
    protected static final long TICK_IDLE_MS = 400;
    protected static final long HIDE_AFTER_MS = 9000;
    protected static final long DONE_HIDE_MS = 2200;
    protected static final long USER_DECAY_MS = 650;
    protected static final float USER_ON_LEVEL = 0.07f;
    protected static final int TAIL_CHARS = 26;
    protected static final long SPOKEN_STALE_MS = 700;
    protected static final int SPOKEN_LEAD_CHARS = 6;
    protected static final long DOUBLE_TAP_MS = 400L;
    protected static final float SCROLL_CPS_CALM = 5.5f;
    protected static final float SCROLL_CPS_FAST = 11.0f;
    protected static final float SCROLL_CPS_CATCHUP = 30f;
    protected static final int MARQUEE_LAG_FAST = 12;
    protected static final int MARQUEE_LAG_CATCHUP = 34;
    protected Handler ui = new Handler(Looper.getMainLooper());
    protected TextView label;
    protected TextView labelRight;
    protected IslandWaveBarsView bars;
    protected IslandWaveBarsView barsRight;
    protected Object lock = new Object();
    protected boolean splitMode = false;
    protected int narrowLobeW = 0, idleLobeW = 0, workLobeW = 0, splitGapW = 0;
    protected int appliedLobeW = 0;
    protected int labelLW = 0, labelRW = 0;
    protected String spokenText = null;
    protected volatile int spokenIdx = 0;
    protected boolean spokenActive = false;
    protected volatile long lastSpokenAt = 0L;
    protected int shownEnd = 0;
    protected int charsLeft = 12, charsRight = 12;
    protected String lastLeft = "", lastRight = "";
    protected String lastMarqueeSrc = null;
    protected String lastSpokenSrc = null;
    protected int lastMarqueeLen = 0;
    protected android.widget.FrameLayout leftSlot;
    protected android.widget.FrameLayout rightSlot;
    protected View gapSpacer;
    protected IslandCapsuleBg capsuleBg;
    protected volatile long lastEventAt = 0L;
    protected volatile float level = 0f;
    protected volatile long lastLevelAt = 0L;
    protected volatile boolean tickerOn = false;
    protected volatile boolean dirty = true;
    protected int mode = ST_IDLE;
    protected String statusText = "";
    protected String toolText = "";
    protected StringBuilder streamBuf = new StringBuilder();
    protected boolean shown = false;
    protected boolean wavesVisibleNow = false;
    protected volatile boolean sticky = false;
    protected volatile boolean desktopPersistent = false;
    protected volatile boolean inCall = false;
    protected volatile boolean aiSpeaking = false;
    protected int savedGapW = 0;
    protected int savedGapCenter = 0;
    protected int labelFixedW = 0;
    protected android.widget.FrameLayout labelSlot;
    protected android.widget.FrameLayout spareSlot;
    protected float hanPx = 0f;
    protected volatile Runnable doubleTapAction = null;
    protected volatile Runnable tripleTapAction = null;
    protected volatile boolean tappable = false;
    protected long[] tapTimes = new long[3];
    protected int tapCount = 0;
    protected Runnable fireDouble = () -> {
        if (tapCount >= 3) return;
        tapCount = 0;
        Runnable r = doubleTapAction;
        if (r != null) {
            try { r.run(); } catch (Throwable t) {
                android.util.Log.w("VC_ISLAND", BrowserIslandText.doubleTapFailed(t));
            }
        }
    };
    protected volatile Runnable detachCallback = null;
    protected Runnable kick = new Runnable() {
        @Override
        public void run() {
            if (tickerOn) return;
            tickerOn = true;
            tick();
        }
    };
    protected Runnable cont = new Runnable() {
        @Override
        public void run() {
            if (!tickerOn) return;
            tick();
        }
    };
    protected boolean idleStaticNow = false;
    protected long marqueeAt = 0L;
    protected float marqueeFrac = 0f;
    protected boolean marqueeInit = false;
    protected volatile boolean marqueeDone = false;

    protected boolean tick() {
        long now = System.currentTimeMillis();

        IslandSnapshot snap = snapshot(now);
        if (handleIdle(now, snap)) return false;
        showIsland();

        if (splitMode) {
            renderSplit(now, snap);
        } else {
            renderNormal(now, snap);
        }
        dirty = false;

        ui.postDelayed(cont, nextDelay(snap));
        return true;
    }

    protected long nextDelay(IslandSnapshot snap) {
        long delay = TICK_MS;
        if (splitMode ? wavesVisibleNow : (bars.getVisibility() == VISIBLE)) {
            delay = TICK_FAST_MS;
        } else if (splitMode && idleStaticNow) {

            delay = TICK_IDLE_MS;
        } else if (snap.mode == ST_STREAM || snap.mode == ST_THINK || snap.spoken) {
            delay = TICK_TEXT_MS;
        }
        return delay;
    }

    protected IslandSnapshot snapshot(long now) {
        IslandSnapshot snap = new IslandSnapshot();
        snap.userSpeaking = !aiSpeaking
                && (now - lastLevelAt) < USER_DECAY_MS && level >= USER_ON_LEVEL;

        synchronized (lock) {
            snap.mode = mode;

            if (spokenActive && System.currentTimeMillis() - lastSpokenAt > SPOKEN_STALE_MS) {
                spokenActive = false;
                mode = ST_DONE;
                lastEventAt = System.currentTimeMillis();
            }
            snap.spoken = spokenActive && spokenText != null && !spokenText.isEmpty();
            if (snap.spoken) {

                snap.text = spokenText;
            } else {
                snap.text = renderText(snap.mode);

                if (snap.mode == ST_STREAM) snap.text = streamBuf.toString();
            }
        }

        snap.hasContent = snap.mode != ST_IDLE
                && !(snap.mode == ST_STATUS && (statusText == null || statusText.trim().isEmpty()));
        return snap;
    }

    protected boolean handleIdle(long now, IslandSnapshot snap) {
        if (!snap.userSpeaking) {
            long idleFor = now - lastEventAt;
            if (sticky || desktopPersistent) {

                if (snap.mode == ST_DONE && idleFor > DONE_HIDE_MS) resetToIdle();
            } else {
                long hideAfter = snap.mode == ST_DONE ? DONE_HIDE_MS : HIDE_AFTER_MS;
                if (snap.mode == ST_IDLE || idleFor > hideAfter) {
                    hideIsland();
                    return true;
                }
            }
        }
        return false;
    }

    protected void renderSplit(long now, IslandSnapshot snap) {
        if (snap.userSpeaking) {

            applyLobeWidth(workLobeW);
            splitPainter.waves(true);
        } else if (snap.hasContent && !marqueeDone) {

            applyLobeWidth(workLobeW);
            String text = snap.text;
            if (snap.mode == ST_THINK) text = BrowserIslandText.thinking() + IslandMarqueeText.dots(now, 3);
            splitPainter.text(text, snap.spoken);
        } else if (marqueeDone && snap.mode == ST_STREAM && !snap.spoken) {

            applyLobeWidth(inCall ? idleLobeW : narrowLobeW);
            splitPainter.idleBar();
        } else {

            if (inCall) {
                applyLobeWidth(idleLobeW);
                splitPainter.waves(false);
            } else {
                applyLobeWidth(narrowLobeW);
                splitPainter.idleBar();
            }
        }
    }

    protected void renderNormal(long now, IslandSnapshot snap) {
        if (snap.userSpeaking) {
            if (bars.getVisibility() != VISIBLE) {
                bars.setVisibility(VISIBLE);
                label.setVisibility(GONE);
            }
            bars.setLevel(level);
        } else {
            if (bars.getVisibility() == VISIBLE) {
                bars.setVisibility(GONE);
                label.setVisibility(VISIBLE);
                dirty = true;
            }
            if (snap.mode == ST_THINK) {
                label.setText(BrowserIslandText.thinking() + IslandMarqueeText.dots(now, 3));
            } else if (dirty) {
                label.setText(IslandMarqueeText.tail(snap.text, TAIL_CHARS));
            }
        }
    }

    protected static int safeCut(String s, int cut) {
        if (cut <= 0 || cut >= s.length()) return cut;
        if (Character.isHighSurrogate(s.charAt(cut - 1)) && Character.isLowSurrogate(s.charAt(cut))) {
            return cut - 1;
        }
        return cut;
    }

    protected void advanceMarquee(int len, int totalChars, boolean spoken, boolean growing) {
        long now = System.currentTimeMillis();

        if (!marqueeInit) {
            marqueeInit = true;
            marqueeAt = now;
            marqueeFrac = 0f;
            return;
        }
        long dt = now - marqueeAt;
        marqueeAt = now;

        if (dt > 200L) dt = 200L;
        if (dt <= 0L) return;

        int target = spoken
                ? Math.min(len, spokenIdx + SPOKEN_LEAD_CHARS)
                : len + totalChars;
        int lag = target - shownEnd;

        if (growing && lag > MARQUEE_LAG_CATCHUP) {
            shownEnd = Math.max(totalChars, target - totalChars);
            marqueeFrac = 0f;
            return;
        }

        if (lag <= 0) {
            marqueeFrac = 0f;
            if (!spoken && shownEnd >= len + totalChars) marqueeDone = true;
            return;
        }

        float cps = SCROLL_CPS_CALM;
        if (len > 60) cps = SCROLL_CPS_FAST;
        if (growing && lag > MARQUEE_LAG_FAST) cps = Math.max(cps, SCROLL_CPS_FAST);
        if (growing && lag > MARQUEE_LAG_FAST * 3) cps = SCROLL_CPS_CATCHUP;
        float step = dt / 1000f * cps + marqueeFrac;
        int whole = (int) step;
        marqueeFrac = step - whole;
        if (whole <= 0) return;
        shownEnd = Math.min(target, shownEnd + whole);
    }

    protected void ensureTicker() {
        ui.post(kick);
    }

    protected void stopTicker() {
        tickerOn = false;
    }

    protected void resetToIdle() {
        synchronized (lock) {
            mode = ST_IDLE;
            statusText = "";
            toolText = "";
            streamBuf.setLength(0);
            spokenActive = false;
        }
        shownEnd = 0;
        lastLeft = "";
        lastRight = "";
        marqueeInit = false;
        marqueeDone = false;
        marqueeFrac = 0f;
        lastMarqueeSrc = null;
        lastSpokenSrc = null;
        lastMarqueeLen = 0;
    }

    protected void showIsland() {
        if (shown && getVisibility() == VISIBLE) return;
        shown = true;
        setVisibility(VISIBLE);
        setAlpha(0f);
        animate().alpha(1f).setDuration(140).start();
    }

    protected void hideIsland() {
        stopTicker();
        shown = false;
        animate().alpha(0f).setDuration(180).withEndAction(() -> {
            setVisibility(GONE);
            label.setText("");
            lastLeft = "";
            if (labelRight != null) labelRight.setText("");
            lastRight = "";
            bars.setVisibility(GONE);
            if (barsRight != null) barsRight.setVisibility(GONE);
        }).start();
        synchronized (lock) {
            mode = ST_IDLE;
            toolText = "";
            streamBuf.setLength(0);
            spokenActive = false;
        }
    }

    protected void applyLobeWidth(int lobe) {
        if (lobe <= 0 || lobe == appliedLobeW) return;
        appliedLobeW = lobe;
        LayoutParams llp = (LayoutParams) leftSlot.getLayoutParams();
        llp.width = lobe;
        leftSlot.setLayoutParams(llp);
        LayoutParams rlp = (LayoutParams) rightSlot.getLayoutParams();
        rlp.width = lobe;
        rightSlot.setLayoutParams(rlp);

        int bw = Math.min(dp(56), Math.max(dp(20), lobe * 2 / 3));
        android.widget.FrameLayout.LayoutParams blp =
                (android.widget.FrameLayout.LayoutParams) bars.getLayoutParams();
        blp.width = bw;
        blp.height = dp(14);
        blp.rightMargin = 0;
        blp.gravity = Gravity.CENTER;
        bars.setLayoutParams(blp);
        if (barsRight != null) {
            android.widget.FrameLayout.LayoutParams bp =
                    (android.widget.FrameLayout.LayoutParams) barsRight.getLayoutParams();
            bp.width = bw;
            bp.height = dp(14);
            bp.gravity = Gravity.CENTER;
            barsRight.setLayoutParams(bp);
        }
        requestLayout();
    }

    protected String renderText(int m) {
        switch (m) {

            case ST_STATUS: return statusText == null ? "" : statusText;
            case ST_THINK:  return BrowserIslandText.thinking();
            case ST_TOOL:   return "🔧 " + toolText;
            case ST_STREAM: return IslandMarqueeText.tail(streamBuf.toString(), TAIL_CHARS);
            case ST_DONE:   return BrowserIslandText.done();
            default:        return "";
        }
    }

    protected static final class IslandSnapshot {
        boolean userSpeaking;
        int mode;
        String text;
        boolean spoken;
        boolean hasContent;
    }

}
