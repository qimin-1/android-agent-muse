package com.linyuan.app.ui;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.voice.WorkSound;

/**
 * 主对话的「实时过程气泡」：第 345 轮从 MainActivity 原样搬出的流式思考/工具/正文三段。
 *
 * <p>一个气泡三块折叠区（💭 思考 / 🔧 工具调用 / 💬 回答）+ 顶部状态行；缓冲与节流全部在本类里：
 * 80ms 合并刷新、摘掉后自动重建、思考/工具/正文首次出现时展开并各响一次提示音。Activity 只提供
 * 容器、dp/col、滚动、播放器入口与系统岛推送。
 *
 * <p>渲染仍在主线程；{@code liveBufLock} 保护后台流式回调与主线程刷新之间的并发读写。
 */
public final class LiveProcessBubble {

    public interface Host {
        Activity activity();
        int dp(int value);
        int col(int colorRes);
        /** 与 Activity.runOnUiThread 等价（已在主线程时立即执行）。 */
        void runOnUi(Runnable task);
        void scrollToBottom();
        LinearLayout messagesHost();
        boolean useShrinkWrapBubble();
        int bubbleMaxWidthPx();
        ScrollView wrapLiveScroll(View body, int maxHeightDp);
        void playbackStartStreaming();
        void playbackFeedStreaming(String delta);
        void playbackDiscardBuffers();
        void playbackFlushPendingSpeech();
        void pushIslandStatus(String status);
        void pushIslandThink();
        void pushIslandTool(String name, String argSummary);
        void pushIslandToolDone(String name);
        void pushIslandStream(String delta);
        void pushIslandReset();
        void pushIslandDone();
        boolean usedNewSearchService(String toolName);
        void applyClickableLinks(SpannableStringBuilder sb, int from, int to, int linkColor);
    }

    private static final long LIVE_FLUSH_MS = 80L;

    private final Host host;

    private final Handler ui = new Handler(Looper.getMainLooper());

    private View liveProcessView = null;
    private LinearLayout liveProcessContainer = null;
    private TextView liveProcessStatusText = null;

    private final StringBuilder liveReasoningBuf = new StringBuilder();
    private final StringBuilder liveContentBuf = new StringBuilder();
    private boolean liveReasoningSectionOpen = false;
    private boolean liveContentSectionOpen = false;

    private LinearLayout liveToolBoxBody = null;

    private TextView liveReasoningHeader, liveToolHeader, liveContentHeader;
    private ScrollView liveReasoningWrapper, liveToolWrapper;

    private long liveLastFlushAt = 0L;
    private boolean liveFlushPosted = false;

    private final Object liveBufLock = new Object();

    private TextView liveReasoningBodyView = null;
    private TextView liveContentBodyView = null;

    private String liveStatusText = LiveProcessBubbleText.preparing();

    public LiveProcessBubble(Host host) {
        this.host = host;
    }

    public void showLiveProcess() {
        host.runOnUi(() -> {
            removeLiveProcess();
            synchronized (liveBufLock) {
                liveReasoningBuf.setLength(0);
                liveContentBuf.setLength(0);
            }
            liveReasoningSectionOpen = false;
            liveContentSectionOpen = false;
            liveLastFlushAt = 0L;
            liveStatusText = LiveProcessBubbleText.preparing();
            buildLiveProcessViews();
            host.pushIslandReset();
            host.pushIslandStatus(liveStatusText);
        });

        host.playbackStartStreaming();
    }

    private void buildLiveProcessViews() {
        resetLiveProcessRefs();

        LinearLayout wrapper = buildLiveProcessWrapper();
        LinearLayout bubble = buildLiveProcessBubble(wrapper);
        addLiveProcessStatusText(bubble);
        attachLiveProcessContainer(bubble);

        host.messagesHost().addView(wrapper);
        liveProcessView = wrapper;
        host.scrollToBottom();
    }

    /** 重建前先把上一轮的 8 个引用置空，避免旧消息的视图被误用。 */
    private void resetLiveProcessRefs() {
        liveReasoningBodyView = null;
        liveContentBodyView = null;
        liveToolBoxBody = null;
        liveReasoningHeader = null;
        liveToolHeader = null;
        liveContentHeader = null;
        liveReasoningWrapper = null;
        liveToolWrapper = null;
    }

    /** 外层竖排容器：占满宽度、左右各留 10dp，气泡上下各 4dp。 */
    private LinearLayout buildLiveProcessWrapper() {
        LinearLayout wrapper = new LinearLayout(host.activity());
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(android.view.Gravity.START);

        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.setMargins(0, host.dp(4), host.dp(10), host.dp(4));
        wrapper.setLayoutParams(wp);
        return wrapper;
    }

    /** AI 气泡底：窄屏收缩包裹（MaxWidthLinearLayout），宽屏固定最大宽度。 */
    private LinearLayout buildLiveProcessBubble(LinearLayout wrapper) {
        LinearLayout bubble = new LinearLayout(host.activity());
        bubble.setOrientation(LinearLayout.VERTICAL);

        bubble.setBackgroundResource(R.drawable.bubble_ai);
        bubble.setElevation(host.dp(1));

        if (host.useShrinkWrapBubble()) {
            MaxWidthLinearLayout mw = new MaxWidthLinearLayout(host.activity());
            mw.setMaxWidthPx(host.bubbleMaxWidthPx());
            mw.setOrientation(LinearLayout.VERTICAL);
            mw.setBackgroundResource(R.drawable.bubble_ai);
            mw.setElevation(host.dp(1));
            mw.setPadding(host.dp(15), host.dp(11), host.dp(15), host.dp(11));
            mw.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            wrapper.addView(mw);
            bubble = mw;
        } else {
            int maxBubbleWidth = host.bubbleMaxWidthPx();
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    maxBubbleWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            bubble.setLayoutParams(bp);
            bubble.setPadding(host.dp(15), host.dp(11), host.dp(15), host.dp(11));
            wrapper.addView(bubble);
        }
        return bubble;
    }

    /** 状态行：沿用当前 liveStatusText，没有就给「正在准备…」。 */
    private void addLiveProcessStatusText(LinearLayout bubble) {
        liveProcessStatusText = new TextView(host.activity());

        liveProcessStatusText.setText(liveStatusText == null ? LiveProcessBubbleText.preparing() : liveStatusText);
        liveProcessStatusText.setTextColor(host.col(R.color.muted));
        liveProcessStatusText.setTextSize(12);
        bubble.addView(liveProcessStatusText);
    }

    /** 三个折叠区（思考/工具/正文）的容器：顶 8dp 留白，挂进气泡。 */
    private void attachLiveProcessContainer(LinearLayout bubble) {
        liveProcessContainer = new LinearLayout(host.activity());
        liveProcessContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, host.dp(8), 0, 0);
        liveProcessContainer.setLayoutParams(cp);

        buildThreeLiveSections();
        bubble.addView(liveProcessContainer);
    }

    private boolean isLiveProcessAttached() {
        return liveProcessView != null && liveProcessView.getParent() == host.messagesHost();
    }

    public void setLiveStatus(String status) {

        host.pushIslandStatus(status);
        host.runOnUi(() -> {
            liveStatusText = status;

            if (liveProcessContainer != null && !isLiveProcessAttached()) buildLiveProcessViews();
            if (liveProcessStatusText != null) liveProcessStatusText.setText(status);
            host.scrollToBottom();
        });
    }

    public void appendLiveReasoning(String delta) {
        if (delta == null || delta.isEmpty()) return;

        host.pushIslandThink();

        boolean needOpen;
        synchronized (liveBufLock) {
            liveReasoningBuf.append(delta);
            needOpen = !liveReasoningSectionOpen;

            if (needOpen) liveReasoningSectionOpen = true;
        }

        if (needOpen) WorkSound.play(host.activity(), WorkSound.EV_THINK, false);

        requestLiveFlush();
    }

    public void discardLiveRound(String reason) {
        host.runOnUi(() -> {
            synchronized (liveBufLock) {
                liveReasoningBuf.setLength(0);
                liveContentBuf.setLength(0);
            }

            host.playbackDiscardBuffers();
            liveReasoningSectionOpen = false;
            liveContentSectionOpen = false;

            if (liveReasoningBodyView != null) liveReasoningBodyView.setText("");
            if (liveContentBodyView != null) liveContentBodyView.setText("");
            if (liveToolBoxBody != null) liveToolBoxBody.removeAllViews();
            if (liveReasoningHeader != null) liveReasoningHeader.setVisibility(View.GONE);
            if (liveReasoningWrapper != null) liveReasoningWrapper.setVisibility(View.GONE);
            if (liveToolHeader != null) liveToolHeader.setVisibility(View.GONE);
            if (liveToolWrapper != null) liveToolWrapper.setVisibility(View.GONE);
            if (liveContentHeader != null) liveContentHeader.setVisibility(View.GONE);
            liveLastFlushAt = 0L;
            liveFlushPosted = false;
            if (liveProcessStatusText != null) {
                liveProcessStatusText.setText(LiveProcessBubbleText.restarted(reason));
            }
        });
    }

    public void appendLiveContent(String delta) {
        if (delta == null || delta.isEmpty()) return;

        host.pushIslandStream(delta);

        host.playbackFeedStreaming(delta);
        boolean needOpen;
        synchronized (liveBufLock) {
            liveContentBuf.append(delta);
            needOpen = !liveContentSectionOpen;
            if (needOpen) liveContentSectionOpen = true;
        }
        if (needOpen) WorkSound.play(host.activity(), WorkSound.EV_REPLY, false);
        requestLiveFlush();
    }

    private void buildThreeLiveSections() {

        liveReasoningHeader = new TextView(host.activity());
        liveReasoningHeader.setText(LiveProcessBubbleText.thinkingHeader());
        liveReasoningHeader.setTextColor(host.col(R.color.accentBright));
        liveReasoningHeader.setTextSize(12);
        liveReasoningHeader.setPadding(0, host.dp(2), 0, host.dp(2));
        liveReasoningHeader.setVisibility(View.GONE);
        liveProcessContainer.addView(liveReasoningHeader);

        TextView rBody = new TextView(host.activity());
        rBody.setTextColor(host.col(R.color.muted));
        rBody.setTextSize(12);
        rBody.setTag("liveReasoningBody");

        liveReasoningWrapper = host.wrapLiveScroll(rBody, 140);
        liveReasoningWrapper.setVisibility(View.GONE);
        liveProcessContainer.addView(liveReasoningWrapper);
        liveReasoningBodyView = rBody;

        liveToolHeader = new TextView(host.activity());
        liveToolHeader.setText(LiveProcessBubbleText.toolHeader());
        liveToolHeader.setTextColor(host.col(R.color.searchAccent));
        liveToolHeader.setTextSize(12);
        liveToolHeader.setPadding(0, host.dp(6), 0, host.dp(2));
        liveToolHeader.setVisibility(View.GONE);
        liveProcessContainer.addView(liveToolHeader);

        liveToolBoxBody = new LinearLayout(host.activity());
        liveToolBoxBody.setOrientation(LinearLayout.VERTICAL);
        liveToolWrapper = host.wrapLiveScroll(liveToolBoxBody, 120);
        liveToolWrapper.setVisibility(View.GONE);
        liveProcessContainer.addView(liveToolWrapper);

        liveContentHeader = new TextView(host.activity());
        liveContentHeader.setText(LiveProcessBubbleText.answerHeader());
        liveContentHeader.setTextColor(host.col(R.color.accentBright));
        liveContentHeader.setTextSize(12);
        liveContentHeader.setPadding(0, host.dp(6), 0, host.dp(2));
        liveContentHeader.setVisibility(View.GONE);
        liveProcessContainer.addView(liveContentHeader);

        TextView cBody = new TextView(host.activity());
        cBody.setTextColor(host.col(R.color.text));
        cBody.setTextSize(13);
        cBody.setTag("liveContentBody");
        liveProcessContainer.addView(cBody);
        liveContentBodyView = cBody;
    }

    private void requestLiveFlush() {
        if (host.activity().isFinishing()) return;
        long now = System.currentTimeMillis();
        long since = now - liveLastFlushAt;
        if (since >= LIVE_FLUSH_MS) {
            liveLastFlushAt = now;
            ui.post(this::flushLiveBuffers);
            return;
        }
        if (liveFlushPosted) return;
        liveFlushPosted = true;
        ui.postDelayed(() -> {
            liveFlushPosted = false;
            liveLastFlushAt = System.currentTimeMillis();
            flushLiveBuffers();
        }, LIVE_FLUSH_MS - since);
    }

    private void flushLiveBuffers() {
        if (liveProcessContainer == null) {

            return;
        }
        if (!isLiveProcessAttached()) {

            android.util.Log.w("VC_LIVE",
                    LiveProcessBubbleText.detachedRebuild(liveReasoningBuf.length(), liveContentBuf.length()));
            buildLiveProcessViews();
        }
        String rText, cText;
        synchronized (liveBufLock) {
            rText = liveReasoningBuf.toString();
            cText = liveContentBuf.toString();
        }

        if (liveReasoningBodyView != null && !rText.isEmpty()) {
            if (liveReasoningHeader.getVisibility() != View.VISIBLE) {
                liveReasoningHeader.setVisibility(View.VISIBLE);
                liveReasoningWrapper.setVisibility(View.VISIBLE);
            }
            if (!rText.contentEquals(liveReasoningBodyView.getText())) {
                liveReasoningBodyView.setText(rText);
            }
        }

        if (liveContentBodyView != null && !cText.isEmpty()) {
            if (liveContentHeader.getVisibility() != View.VISIBLE) {
                liveContentHeader.setVisibility(View.VISIBLE);
            }
            if (!cText.contentEquals(liveContentBodyView.getText())) {
                liveContentBodyView.setText(cText);
            }
        }

        host.scrollToBottom();
    }

    public void appendLiveTool(String name, String argSummary, boolean start) {

        if (start) host.pushIslandTool(name, argSummary);
        else host.pushIslandToolDone(name);

        if (start) host.playbackFlushPendingSpeech();

        if (start) {
            try { WorkSound.play(host.activity(), WorkSound.EV_TOOL, false); } catch (Exception ignored) { }
        }
        host.runOnUi(() -> {
            if (liveToolBoxBody == null) return;

            if (!isLiveProcessAttached()) buildLiveProcessViews();
            final boolean viaNew = host.usedNewSearchService(name);

            if (liveToolHeader.getVisibility() != View.VISIBLE) {
                liveToolHeader.setVisibility(View.VISIBLE);
                liveToolWrapper.setVisibility(View.VISIBLE);
            }
            TextView tv = new TextView(host.activity());
            tv.setTextColor(viaNew ? host.col(R.color.searchAccent) : host.col(R.color.accentBright));
            tv.setTextSize(12);
            tv.setPadding(0, host.dp(4), 0, host.dp(2));
            if (start) {
                tv.setText(LiveProcessBubbleText.toolStart(name, argSummary));
            } else {
                tv.setText(LiveProcessBubbleText.toolDone(name, argSummary, viaNew));
                tv.setTextColor(viaNew ? host.col(R.color.searchAccent) : host.col(R.color.muted));
            }

            String plain = tv.getText().toString();
            int urlIdx = plain.indexOf("http");
            if (urlIdx >= 0) {
                SpannableStringBuilder sp = new SpannableStringBuilder(plain);
                host.applyClickableLinks(sp, 0, sp.length(),
                        viaNew ? host.col(R.color.searchAccent) : host.col(R.color.accentBright));
                tv.setText(sp);
                tv.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
                tv.setClickable(true);
                tv.setFocusable(true);
            }
            liveToolBoxBody.addView(tv);
            host.scrollToBottom();
        });
    }

    public void removeLiveProcess() {

        liveFlushPosted = false;
        liveReasoningBodyView = null;
        liveContentBodyView = null;
        if (liveProcessView != null && liveProcessView.getParent() != null) {
            if (liveProcessView != null && liveProcessView.getParent() instanceof android.view.ViewGroup) { ((android.view.ViewGroup) liveProcessView.getParent()).removeView(liveProcessView); }
        }
        liveProcessView = null;
        liveProcessContainer = null;
        liveProcessStatusText = null;

        liveToolBoxBody = null;
        liveToolHeader = null;
        liveToolWrapper = null;
        liveReasoningHeader = null;
        liveReasoningWrapper = null;
        liveContentHeader = null;
    }

    /** 收尾：清掉待刷新标记后立即刷一次（原 finishReplyUi 的两行）。 */
    public void flushNow() {
        liveFlushPosted = false;
        flushLiveBuffers();
    }

    /** 供系统岛在重连后补内容（原 primeBrowserIsland 读缓冲区）。 */
    public String contentText() {
        synchronized (liveBufLock) {
            return liveContentBuf.toString();
        }
    }
}