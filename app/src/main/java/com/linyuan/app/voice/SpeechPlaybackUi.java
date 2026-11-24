package com.linyuan.app.voice;

import android.media.MediaPlayer;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

/**
 * 朗读/回放的进度条与播放按钮刷新（L-010 从 SpeechPlayback 外提）。
 *
 * <p>只做「按 tag 找视图 → 画进度条 → 刷新播放键文案」；播放器状态与当前消息号仍由
 * {@link SpeechPlayback} 持有，通过 {@link Host} 只读或回调清除，避免两处各存一份。
 */
public final class SpeechPlaybackUi {

    public interface Host {
        ViewGroup callMessages();

        ViewGroup messages();

        boolean isUserListInView();

        String playButtonText(long messageId);

        int dp(int value);

        MediaPlayer player();

        long playingMessageId();

        void clearPlayingMessageId(long messageId);

        String durationText(int ms);
    }

    private final Host host;

    public SpeechPlaybackUi(Host host) {
        this.host = host;
    }

    static View findByTag(ViewGroup root, String tag) {
        if (root == null) return null;
        View direct = root.findViewWithTag(tag);
        if (direct != null) return direct;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof ViewGroup) {
                View found = findByTag((ViewGroup) child, tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    void fill(View fill, View track, int posMs, int durMs) {
        if (fill == null || track == null || durMs <= 0) return;
        float ratio = Math.min(1f, Math.max(0f, (float) posMs / durMs));
        int trackWidthPx = track.getWidth();
        if (trackWidthPx <= 0) trackWidthPx = host.dp(160);
        int fillWidth = Math.max(0, Math.round(trackWidthPx * ratio));

        int h = track.getHeight() > 0 ? track.getHeight() : host.dp(4);
        android.widget.FrameLayout.LayoutParams lp =
                new android.widget.FrameLayout.LayoutParams(fillWidth, h, android.view.Gravity.START);
        fill.setLayoutParams(lp);
        fill.requestLayout();
    }

    void refresh() {
        if (!host.isUserListInView()) return;

        long playing = host.playingMessageId();
        if (playing <= 0) return;
        update(playing);
    }

    void update(long msgId) {
        final String id = String.valueOf(msgId);
        View btn = findByTag(host.callMessages(), "playBtn_" + id);
        if (btn == null) btn = findByTag(host.messages(), "playBtn_" + id);
        if (btn instanceof Button) {
            ((Button) btn).setText(host.playButtonText(msgId));
        }
        View row = findByTag(host.callMessages(), "progressRow_" + id);
        if (row == null) row = findByTag(host.messages(), "progressRow_" + id);
        View fill = findByTag(host.callMessages(), "progressFill_" + id);
        if (fill == null) fill = findByTag(host.messages(), "progressFill_" + id);
        View track = findByTag(host.callMessages(), "progressTrack_" + id);
        if (track == null) track = findByTag(host.messages(), "progressTrack_" + id);
        TextView text = (TextView) findByTag(host.callMessages(), "progressText_" + id);
        if (text == null) text = (TextView) findByTag(host.messages(), "progressText_" + id);

        boolean active = (msgId == host.playingMessageId());
        if (row != null) row.setVisibility(active ? View.VISIBLE : View.GONE);
        if (!active) return;

        if (host.player() != null) {
            try {
                int dur = host.player().getDuration();
                int pos = host.player().getCurrentPosition();
                if (dur > 0) {
                    if (fill != null && track != null) fill(fill, track, pos, dur);

                    if (text != null) text.setText(host.durationText(pos) + " / " + host.durationText(dur));
                }
            } catch (Exception ignored) { }
        }
    }

    /** 播放结束/失败后复位这条消息的按钮与进度行；refreshReplayButtons 在 playingMessageId 已清空时会直接返回。 */
    void finish(long msgId) {
        if (msgId <= 0) return;
        host.clearPlayingMessageId(msgId);
        String id = String.valueOf(msgId);
        View btn = findByTag(host.callMessages(), "playBtn_" + id);
        if (btn == null) btn = findByTag(host.messages(), "playBtn_" + id);
        if (btn instanceof Button) ((Button) btn).setText(SpeechPlaybackText.playButtonLabel());
        View row = findByTag(host.callMessages(), "progressRow_" + id);
        if (row == null) row = findByTag(host.messages(), "progressRow_" + id);
        if (row != null) row.setVisibility(View.GONE);
    }
}
