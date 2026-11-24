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

public class BrowserIslandView extends IslandViewCore {































    public void setDesktopPersistent(boolean on) {
        desktopPersistent = on;
        ui.post(() -> {
            if (!on && !sticky) {

                hideIsland();
            } else {
                touchEvent();
            }
        });
    }


    public void setInCall(boolean on) {
        inCall = on;
        ui.post(this::touchEvent);
    }


    public void setAiSpeaking(boolean on) {
        aiSpeaking = on;
        ui.post(this::touchEvent);
    }

    public void keepSpokenAlive() {
        if (spokenActive) lastSpokenAt = System.currentTimeMillis();
    }

    public BrowserIslandView(Context context) {
        super(context);
        splitPainter = new SplitPainter() {
            @Override public void waves(boolean work) { renderSplitWaves(work); }
            @Override public void idleBar() { renderSplitIdleBar(); }
            @Override public void text(String text, boolean spoken) { renderSplitText(text, spoken); }
        };
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);

        capsuleBg = new IslandCapsuleBg(0xF0121216, 0x33FFFFFF, dp(1));
        setBackground(capsuleBg);
        setElevation(dp(6));
        setPadding(dp(13), 0, dp(13), 0);
        setMinimumHeight(dp(34));
        setClickable(false);
        setFocusable(false);
        setVisibility(GONE);

        leftSlot = new android.widget.FrameLayout(context);
        LayoutParams llp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT);
        addView(leftSlot, llp);
        bars = new IslandWaveBarsView(context);
        android.widget.FrameLayout.LayoutParams blp = new android.widget.FrameLayout.LayoutParams(
                dp(30), dp(16));
        blp.gravity = Gravity.CENTER;
        blp.rightMargin = dp(6);
        leftSlot.addView(bars, blp);
        bars.setVisibility(GONE);

        gapSpacer = new View(context);
        LayoutParams glp = new LayoutParams(0, 1);
        glp.weight = 0;
        addView(gapSpacer, glp);
        gapSpacer.setVisibility(GONE);

        rightSlot = new android.widget.FrameLayout(context);
        LayoutParams rlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT);
        addView(rightSlot, rlp);
        label = new TextView(context);
        setLabelLook(label);
        android.widget.FrameLayout.LayoutParams tlp = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.CENTER;
        rightSlot.addView(label, tlp);
    }

    private void ensureSplitViews() {
        if (labelRight != null) return;
        Context ctx = getContext();

        ((android.view.ViewGroup) label.getParent()).removeView(label);

        label.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        android.widget.FrameLayout.LayoutParams tlp =
                new android.widget.FrameLayout.LayoutParams(
                        android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                        android.widget.FrameLayout.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.CENTER;
        leftSlot.addView(label, tlp);

        labelRight = new TextView(ctx);
        setLabelLook(labelRight);
        labelRight.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        android.widget.FrameLayout.LayoutParams tlp2 = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT);
        tlp2.gravity = Gravity.CENTER;
        rightSlot.addView(labelRight, tlp2);

        barsRight = new IslandWaveBarsView(ctx);

        barsRight.setPhaseBase(5f);
        android.widget.FrameLayout.LayoutParams bp2 = new android.widget.FrameLayout.LayoutParams(
                dp(30), dp(14));
        bp2.gravity = Gravity.CENTER;
        rightSlot.addView(barsRight, bp2);
        barsRight.setVisibility(GONE);
    }

    private void setLabelLook(TextView tv) {
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(12);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.66f));
    }

    public void setCompactMode(boolean compact) {
        if (splitMode) return;
        ui.post(() -> {
            try {
                android.widget.FrameLayout lbl = (labelSlot != null) ? labelSlot : rightSlot;
                android.widget.FrameLayout spr = (spareSlot != null) ? spareSlot : leftSlot;
                lbl.setVisibility(VISIBLE);
                spr.setVisibility(compact ? GONE : VISIBLE);
                if (compact) {
                    gapSpacer.setVisibility(GONE);
                } else if (savedGapW > 0) {
                    gapSpacer.setVisibility(VISIBLE);
                }

                android.widget.FrameLayout.LayoutParams tlp =
                        (android.widget.FrameLayout.LayoutParams) label.getLayoutParams();
                tlp.width = compact ? android.widget.FrameLayout.LayoutParams.WRAP_CONTENT : labelFixedW;
                label.setLayoutParams(tlp);
                setPadding(compact ? dp(13) : 0, 0, compact ? dp(13) : 0, 0);
                capsuleBg.setGap(compact ? 0 : savedGapW, savedGapCenter);
                requestLayout();
            } catch (Throwable ignored) { }
        });
    }



    public void enableCameraGap(int gapWidthPx, int narrowLobePx, int idleLobePx, int workLobePx) {
        if (gapWidthPx <= 0 || idleLobePx <= 0) return;
        splitMode = true;
        splitGapW = gapWidthPx;
        idleLobeW = idleLobePx;
        narrowLobeW = narrowLobePx > 0 ? Math.min(narrowLobePx, idleLobePx) : idleLobePx;
        workLobeW = Math.max(idleLobePx, workLobePx);
        ensureSplitViews();

        LayoutParams glp = (LayoutParams) gapSpacer.getLayoutParams();
        glp.width = gapWidthPx;
        glp.height = 1;
        gapSpacer.setLayoutParams(glp);
        gapSpacer.setVisibility(VISIBLE);

        int labelW = Math.max(dp(16), workLobeW);
        labelLW = labelW;
        labelRW = labelW;
        android.widget.FrameLayout.LayoutParams tlp =
                (android.widget.FrameLayout.LayoutParams) label.getLayoutParams();
        tlp.width = labelLW;
        tlp.gravity = Gravity.CENTER;
        label.setLayoutParams(tlp);
        label.setMaxWidth(Integer.MAX_VALUE);
        android.widget.FrameLayout.LayoutParams tlp2 =
                (android.widget.FrameLayout.LayoutParams) labelRight.getLayoutParams();
        tlp2.width = labelRW;
        tlp2.gravity = Gravity.CENTER;
        labelRight.setLayoutParams(tlp2);
        labelRight.setMaxWidth(Integer.MAX_VALUE);

        labelFixedW = 0;
        savedGapW = gapWidthPx;
        savedGapCenter = idleLobeW + gapWidthPx / 2;
        capsuleBg.setGap(gapWidthPx, savedGapCenter);

        applyLobeWidth(idleLobeW);

        charsLeft = Math.max(2, (int) (labelLW / measureHanPx()));
        charsRight = charsLeft;

        setPadding(0, 0, 0, 0);
        android.util.Log.i("VC_ISLAND",
                BrowserIslandText.splitLog(gapWidthPx, narrowLobeW, idleLobeW, workLobeW));
    }



    private float measureHanPx() {
        if (hanPx > 0) return hanPx;
        try {
            hanPx = label.getPaint().measureText(BrowserIslandText.measureSample());
        } catch (Throwable ignored) { }
        if (hanPx <= 0) hanPx = getResources().getDisplayMetrics().scaledDensity * 12f;
        return hanPx;
    }

    public void pushReset() {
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
        touchEvent();
    }

    public void pushStatus(String s) {
        synchronized (lock) {
            mode = ST_STATUS;
            statusText = s == null ? "" : s;
        }
        unlockMarquee();
        touchEvent();
    }

    public void pushThink() {
        synchronized (lock) {
            mode = ST_THINK;
        }
        unlockMarquee();
        touchEvent();
    }

    public void pushTool(String name, String argSummary) {
        synchronized (lock) {
            mode = ST_TOOL;
            String a = argSummary == null ? "" : argSummary.replace("\n", " ").trim();
            if (a.length() > 30) a = a.substring(0, 30) + "…";
            toolText = (name == null ? "" : name) + (a.isEmpty() ? "" : "  " + a);
        }
        unlockMarquee();
        touchEvent();
    }

    public void pushToolDone(String name) {
        synchronized (lock) {
            mode = ST_TOOL;
            toolText = BrowserIslandText.toolReturned(name);
        }
        unlockMarquee();
        touchEvent();
    }

    public void pushStream(String delta) {
        if (delta == null || delta.isEmpty()) return;
        synchronized (lock) {
            mode = ST_STREAM;
            streamBuf.append(delta);

            if (streamBuf.length() > 400) streamBuf.delete(0, streamBuf.length() - 400);
        }
        unlockMarquee();
        touchEvent();
    }

    public void setStream(String full) {
        synchronized (lock) {
            mode = ST_STREAM;
            streamBuf.setLength(0);
            if (full != null) streamBuf.append(full);
        }
        unlockMarquee();
        touchEvent();
    }

    public void pushDone() {
        synchronized (lock) {
            mode = ST_DONE;
        }
        unlockMarquee();
        touchEvent();
    }

    public void pushSpoken(String full, int idx) {
        if (full == null || full.isEmpty()) return;
        synchronized (lock) {
            mode = ST_STREAM;
            spokenText = full;
            spokenActive = true;
            spokenIdx = Math.max(0, Math.min(full.length(), idx));
        }

        unlockMarquee();
        lastSpokenAt = System.currentTimeMillis();
        touchEvent();
    }

    public void clearSpoken() {
        synchronized (lock) {
            spokenActive = false;
            spokenText = null;
        }
        touchEvent();
    }

    public void pushLevel(float lv) {
        level = Math.max(0f, Math.min(1f, lv));
        lastLevelAt = System.currentTimeMillis();
        ensureTicker();
    }

    public void setSticky(boolean on) {
        sticky = on;
        ui.post(() -> {
            if (!on) return;
            dirty = true;
            ensureTicker();
        });
    }

    public void setDoubleTapAction(Runnable r) {
        ui.post(() -> {
            doubleTapAction = r;
            refreshTappable();
        });
    }

    /** 连点三下（灵动岛常驻时的手势）：给"暂停屏幕操作员"用。 */
    public void setTripleTapAction(Runnable r) {
        ui.post(() -> {
            tripleTapAction = r;
            refreshTappable();
        });
    }

    private void refreshTappable() {
        tappable = (doubleTapAction != null) || (tripleTapAction != null);
        setClickable(tappable);
        setFocusable(tappable);
    }


    /** 最近三下的按下时刻，用来分辨双击还是三连点。 */


    /** 第二下之后的双击：先等一个间隔，看第三下会不会来（三连点要吃掉这次双击）。 */

    @Deprecated
    public void setTapAction(Runnable r) {
        ui.post(() -> setClickable(false));
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent ev) {

        if (!tappable) return false;
        int action = ev.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            long now = System.currentTimeMillis();
            if (tapCount > 0 && now - tapTimes[tapCount - 1] > DOUBLE_TAP_MS) tapCount = 0;
            if (tapCount < 3) tapTimes[tapCount] = now;
            tapCount++;
            if (tapCount == 2) {
                // 不当场判双击：可能是三连点的第二下，等一个间隔再说
                ui.removeCallbacks(fireDouble);
                ui.postDelayed(fireDouble, DOUBLE_TAP_MS);
            } else if (tapCount >= 3) {
                ui.removeCallbacks(fireDouble);
                tapCount = 0;
                Runnable r = tripleTapAction;
                if (r != null) {
                    try { r.run(); } catch (Throwable t) {
                        android.util.Log.w("VC_ISLAND", BrowserIslandText.tripleTapFailed(t));
                    }
                }
            }
            return true;
        }

        return action == android.view.MotionEvent.ACTION_UP
                || action == android.view.MotionEvent.ACTION_MOVE
                || action == android.view.MotionEvent.ACTION_CANCEL;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();

        Runnable r = detachCallback;
        if (r != null) r.run();
    }

    public void setDetachCallback(Runnable r) { this.detachCallback = r; }

    public void refreshNow() {
        dirty = true;
        ensureTicker();
    }

    private void touchEvent() {
        lastEventAt = System.currentTimeMillis();
        dirty = true;
        ensureTicker();
    }





    /** 本拍的输入：是否用户说话、当前模式/文本、有没有内容可显示。 */

    /** 读状态（含「停顿太久就落到完成态」的清理），并算出这一拍要不要显示成说话波形。 */

    /** 空闲时按「常驻/完成态/普通态」决定收不收岛；返回 true 表示这一拍结束（不再重排）。 */

    /** 分瓣（挖孔）布局下的四种画法。 */

    /** 普通胶囊：说话时显示波形，否则显示文本（思考态优先）。 */

    /** 下一拍的间隔：波形最快、静态分瓣居中、文本态次之、其余最慢。 */

    private void renderSplitWaves(boolean userSpeaking) {
        wavesVisibleNow = true;
        idleStaticNow = false;
        if (bars.getVisibility() != VISIBLE) {
            bars.setVisibility(VISIBLE);
            label.setVisibility(GONE);
        }
        if (labelRight != null && labelRight.getVisibility() == VISIBLE) {
            labelRight.setVisibility(GONE);
        }
        if (barsRight != null && barsRight.getVisibility() != VISIBLE) {
            barsRight.setVisibility(VISIBLE);
        }
        bars.setLevel(userSpeaking ? level : 0f);
        if (barsRight != null) barsRight.setLevel(userSpeaking ? level : 0f);
    }


    private void renderSplitIdleBar() {
        wavesVisibleNow = false;
        idleStaticNow = true;

        if (bars.getVisibility() == VISIBLE) bars.setVisibility(GONE);
        if (barsRight != null && barsRight.getVisibility() == VISIBLE) {
            barsRight.setVisibility(GONE);
        }
        if (label.getVisibility() == VISIBLE) label.setVisibility(GONE);
        if (labelRight != null && labelRight.getVisibility() == VISIBLE) {
            labelRight.setVisibility(GONE);
        }
    }

    private void renderSplitText(String full, boolean spoken) {
        ensureSplitLabelsVisible();
        if (full == null) full = "";
        int len = full.length();
        int totalChars = Math.max(4, charsLeft + charsRight);

        int hardMax = len + totalChars;
        if (shownEnd > hardMax) shownEnd = hardMax;
        if (shownEnd < 0) shownEnd = 0;

        updateMarqueeSource(full, spoken);

        boolean growing = len > lastMarqueeLen;
        lastMarqueeLen = len;
        advanceMarquee(len, totalChars, spoken, growing);
        int start = Math.max(0, shownEnd - totalChars);

        if (start > 0 && start < len
                && Character.isLowSurrogate(full.charAt(start))
                && Character.isHighSurrogate(full.charAt(start - 1))) {
            start++;
        }
        int end = Math.min(len, Math.max(start, shownEnd));
        String body = full.substring(start, end);

        applySplitHalves(buildMarqueeWindow(body, totalChars, shownEnd, len));
    }

    /** 分行显示模式：收掉波浪与静态符号，露出左右两个标签。 */
    private void ensureSplitLabelsVisible() {
        wavesVisibleNow = false;

        idleStaticNow = false;
        if (label.getVisibility() != VISIBLE) {
            label.setVisibility(VISIBLE);
            if (labelRight != null) labelRight.setVisibility(VISIBLE);
            bars.setVisibility(GONE);
            if (barsRight != null) barsRight.setVisibility(GONE);
        }
    }

    /** 朗读源变化或正文换了开头时，把跑马灯位置复位到 0。 */
    private void updateMarqueeSource(String full, boolean spoken) {
        boolean spokenChanged = spoken
                && (lastSpokenSrc == null || !full.equals(lastSpokenSrc));
        if (spokenChanged) lastSpokenSrc = full;
        else if (!spoken) lastSpokenSrc = null;
        if (spokenChanged
                || lastMarqueeSrc == null
                || (!full.startsWith(lastMarqueeSrc) && !lastMarqueeSrc.startsWith(full))) {
            shownEnd = 0;
            marqueeInit = false;
            marqueeFrac = 0f;
            marqueeDone = false;
        }
        lastMarqueeSrc = full;
    }

    /** 用全角空格把正文补到整窗宽度；两端都补满时直接用原串。 */
    private static String buildMarqueeWindow(String body, int totalChars, int shownEnd, int len) {
        int blankBefore = Math.max(0, totalChars - shownEnd);
        int blankAfter = Math.max(0, shownEnd - len);
        if (blankBefore == 0 && blankAfter == 0) return body;

        StringBuilder b = new StringBuilder(totalChars + 2);
        for (int i = 0; i < blankBefore; i++) b.append('\u3000');
        b.append(body);
        for (int i = 0; i < blankAfter; i++) b.append('\u3000');
        return b.toString();
    }

    /** 按右栏字数切分窗口，只在变化时 setText 以免打断动画。 */
    private void applySplitHalves(String win) {
        int cut = Math.max(0, win.length() - charsRight);
        cut = safeCut(win, cut);
        String L = win.substring(0, cut);
        String R = win.substring(cut);
        if (!L.equals(lastLeft)) {
            label.setText(L);
            lastLeft = L;
        }
        if (labelRight != null && !R.equals(lastRight)) {
            labelRight.setText(R);
            lastRight = R;
        }
    }









    public boolean isMarqueeDone() {
        return marqueeDone;
    }

    private void unlockMarquee() {
        marqueeDone = false;
    }






    
    }
