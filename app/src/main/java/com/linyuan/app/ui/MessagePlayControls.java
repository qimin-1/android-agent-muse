package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;

/** 气泡底部操作行里的「▶ 播放」按钮 + 进度条。 */
public final class MessagePlayControls {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        TextView buildModelChip(String modelName);

        /** 这条消息是不是当前正在播的那条（进度行判据，TTS 合成中也算）。 */
        boolean isActive(long msgId);

        /** 播放器已就绪且是这条（按钮文案判据）。 */
        boolean isPlaying(long msgId);

        boolean isPaused();

        int mediaPositionMs();

        int mediaDurationMs();

        void onPlayToggle();

        /** 记住当前正在播的那条消息的进度视图，供播放进度回调刷新。 */
        void registerProgressViews(View fill, FrameLayout track, TextView text);

        void setProgress(int posMs, int durMs);

        String formatDuration(int ms);
    }

    private MessagePlayControls() { }

    public static void add(Host host, LinearLayout actionRow, LinearLayout progressHost,
                           long msgId, String modelName, boolean showModelChip) {
        final Activity act = host.activity();
        final int dp = host.dp(1);

        LinearLayout playWrap = buildPlayWrap(act, actionRow);
        addReplayButton(host, playWrap, msgId, dp);
        LinearLayout progressRow = buildProgressRow(act, playWrap, progressHost, msgId);
        FrameLayout progressTrack = buildProgressTrack(host, progressRow, dp);
        View progressFill = buildProgressFill(host, progressTrack, dp);
        TextView progressText = buildProgressText(host, progressRow, dp);

        if (showModelChip) addModelChip(host, playWrap, modelName, dp);

        showActiveProgress(host, msgId, progressRow, progressFill, progressTrack, progressText);

        progressFill.setTag("progressFill_" + msgId);
        progressTrack.setTag("progressTrack_" + msgId);
        progressText.setTag("progressText_" + msgId);
    }

    private static LinearLayout buildPlayWrap(Activity act, LinearLayout actionRow) {
        LinearLayout playWrap = new LinearLayout(act);
        playWrap.setOrientation(LinearLayout.HORIZONTAL);
        playWrap.setGravity(Gravity.CENTER_VERTICAL);
        playWrap.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        actionRow.addView(playWrap);
        return playWrap;
    }

    private static void addReplayButton(Host host, LinearLayout playWrap, long msgId, int dp) {
        final Activity act = host.activity();
        Button replay = new Button(act);
        replay.setText(playButtonText(host, msgId));
        replay.setTextColor(host.col(R.color.text2));
        replay.setTextSize(11);
        replay.setAllCaps(false);
        replay.setBackgroundResource(R.drawable.btn_ghost);
        replay.setMinHeight(0);
        replay.setMinimumHeight(0);
        replay.setPadding(dp * 12, dp * 4, dp * 12, dp * 4);
        replay.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        replay.setOnClickListener(view -> host.onPlayToggle());
        replay.setTag("playBtn_" + msgId);
        playWrap.addView(replay);
    }

    private static LinearLayout buildProgressRow(Activity act, LinearLayout playWrap,
                                                LinearLayout progressHost, long msgId) {
        LinearLayout progressRow = new LinearLayout(act);
        progressRow.setOrientation(LinearLayout.HORIZONTAL);
        progressRow.setGravity(Gravity.CENTER_VERTICAL);
        progressRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        progressRow.setVisibility(View.GONE);
        progressRow.setTag("progressRow_" + msgId);
        if (progressHost != null) progressHost.addView(progressRow);
        else playWrap.addView(progressRow);
        return progressRow;
    }

    private static FrameLayout buildProgressTrack(Host host, LinearLayout progressRow, int dp) {
        final Activity act = host.activity();
        FrameLayout progressTrack = new FrameLayout(act);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setCornerRadius(dp * 2);
        trackBg.setColor(host.col(R.color.border));
        progressTrack.setBackground(trackBg);
        progressTrack.setLayoutParams(new LinearLayout.LayoutParams(dp * 160, dp * 4));
        progressRow.addView(progressTrack);
        return progressTrack;
    }

    private static View buildProgressFill(Host host, FrameLayout progressTrack, int dp) {
        final Activity act = host.activity();
        View progressFill = new View(act);
        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setCornerRadius(dp * 2);
        fillBg.setColor(host.col(R.color.accentBright));
        progressFill.setBackground(fillBg);
        progressFill.setLayoutParams(new FrameLayout.LayoutParams(
                0, dp * 4, Gravity.START));
        progressTrack.addView(progressFill);
        return progressFill;
    }

    private static TextView buildProgressText(Host host, LinearLayout progressRow, int dp) {
        final Activity act = host.activity();
        TextView progressText = new TextView(act);
        progressText.setTextColor(host.col(R.color.muted));
        progressText.setTextSize(10);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textParams.setMarginStart(dp * 6);
        progressText.setLayoutParams(textParams);
        progressRow.addView(progressText);
        return progressText;
    }

    private static void addModelChip(Host host, LinearLayout playWrap, String modelName, int dp) {
        final Activity act = host.activity();
            View spacer = new View(act);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
            playWrap.addView(spacer);

            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipParams.setMarginStart(dp * 6);
            TextView modelChip = host.buildModelChip(modelName);
            modelChip.setLayoutParams(chipParams);
            playWrap.addView(modelChip);
    }

    private static void showActiveProgress(Host host, long msgId, LinearLayout progressRow,
                                           View progressFill, FrameLayout progressTrack,
                                           TextView progressText) {
        if (host.isActive(msgId)) {
            host.registerProgressViews(progressFill, progressTrack, progressText);
            progressRow.setVisibility(View.VISIBLE);
            int dur = host.mediaDurationMs();
            int pos = host.mediaPositionMs();
            if (dur > 0) host.setProgress(pos, dur);
            progressText.setText(host.formatDuration(pos) + " / " + host.formatDuration(dur));
        }
    }

    /** 播放按钮文案（重渲染时也要用同一份逻辑）。 */
    public static String playButtonText(Host host, long msgId) {
        if (host.isPlaying(msgId)) {
            return host.isPaused()
                    ? com.linyuan.app.voice.SpeechPlaybackText.continueLabel()
                    : com.linyuan.app.voice.SpeechPlaybackText.pauseLabel();
        }
        return com.linyuan.app.voice.SpeechPlaybackText.playButtonLabel();
    }
}
