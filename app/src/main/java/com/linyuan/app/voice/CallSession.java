package com.linyuan.app.voice;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.InterruptionPlan;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.RippleView;

import java.io.File;

/**
 * 实时通话状态机：第 347 轮从 MainActivity 原样搬出的呼叫生命周期与 VAD 接线。
 *
 * <p>负责：开始/结束通话（权限、音频模式、波纹、暂停键、系统岛）、VAD 五个回调（音量/开口/说完/
 * 被拒/出错）、打断朗读并把剩余文本交接给下一轮、以及「说完一段」后的声纹闸门 → 转写 → 交给
 * 主对话。通话标志 {@code active} 从这里读，Activity 侧只做展示与转发。
 */
public final class CallSession {

    public interface Host {
        Activity activity();
        AppSettings settings();
        AppDatabase db();
        boolean hasAudioPermission();
        void requestAudioPermission();
        void toast(String message);
        void setStatus(String text);
        void setLiveTranscript(String text);
        void setCallIslandActive(boolean active);
        void setAutoReplyCallActive(boolean active);
        void setCallModeText(String text);
        void setAudioInCall(boolean inCall);
        void setInputVisible(boolean visible);
        void hideInputPlusPanel();
        ViewGroup contentRoot();
        RippleView rippleView();
        int dp(int value);
        boolean isDarkTheme();
        void postFloatLoading(boolean loading);
        void postFloatLevel(float level);
        void pushIslandLevel(float level);
        void handleUserText(String text);
        boolean isGenerating();
        void runInBackground(Runnable task);
        void runOnUi(Runnable task);
        void stopPlayback();
        boolean isFilePlaying();
        int mediaDurationMs();
        int mediaPositionMs();
        String speakingText();
        boolean hasStreamActivity();
        String spokenText();
        void abortStreamingSpeech();
        void shutdownStreamingSpeech();
        void setInterruptedReply(String text, float playedRatio);
        void setPendingResumeText(String text);
        boolean passesVoiceprintGate(File wavFile);
        void flushCallPendingMemory();
        void releaseChatWakeLock();
        long conversationId();
        void appendMessageBubble(long id);
        String formatDur(long ms);
    }

    private final Host host;

    private volatile boolean active = false;

    private long startTime = 0;

    private VoiceActivityDetector vad;

    private Button pauseButton;

    private boolean vadPaused = false;

    public CallSession(Host host) {
        this.host = host;
    }

    public boolean isActive() {
        return active;
    }

    /** 暂停键在 Activity 的 bind 阶段交进来；按钮文案的切换由本类负责。 */
    public void bindPauseButton(Button button) {
        pauseButton = button;
        if (pauseButton != null) {
            pauseButton.setOnClickListener(v -> togglePause());
        }
    }

    public void toggle() {
        if (active) {
            end();
            return;
        }

        if (!host.hasAudioPermission()) {
            host.requestAudioPermission();
            host.toast(CallSessionText.micPermissionNeeded());
            return;
        }

        active = true;

        host.setAutoReplyCallActive(true);

        host.setCallIslandActive(true);
        startTime = System.currentTimeMillis();
        host.setCallModeText(CallSessionText.callModeActive());
        host.setStatus(CallSessionText.statusLive());
        host.setLiveTranscript(CallSessionText.listening());

        setInputWaveform(true);
        if (host.rippleView() != null) host.rippleView().setCalling(true);
        if (pauseButton != null) pauseButton.setVisibility(View.VISIBLE);
        host.setAudioInCall(true);
        startListening();
    }

    public void startListening() {
        host.stopPlayback();
        if (vad == null) {
            vad = new VoiceActivityDetector(host.activity(), new VoiceActivityDetector.Listener() {
                @Override
                public void onLevel(double level) {
                    handleLevel(level);
                }

                @Override
                public void onSpeechStart() {
                    handleSpeechStart();
                }

                @Override
                public void onSpeechEnd(File wavFile, long durationMs) {
                    handleSpeechEnd(wavFile, durationMs);
                }

                @Override
                public void onRejected(String reason) {
                    handleRejected(reason);
                }

                @Override
                public void onError(String message) {
                    handleError(message);
                }
            });
        }
        vad.start();
    }

    /** 通话中 VAD 的音量回调：驱动主界面波纹、悬浮球和网页岛。 */
    private void handleLevel(double level) {
        if (!active) return;
        if (host.rippleView() != null) host.rippleView().setLevel((float) level);
        host.postFloatLevel((float) level);

        host.pushIslandLevel((float) level);
    }

    /** 用户开口：先处理「打断当前朗读」，再进入收音提示。 */
    private void handleSpeechStart() {
        if (!active) return;

        if (host.isFilePlaying()) {
            int durMs = host.mediaDurationMs();
            int posMs = host.mediaPositionMs();
            InterruptionPlan plan = InterruptionPlan.of(host.speakingText(), durMs, posMs);
            host.setInterruptedReply(plan.text, plan.playedRatio);
            if (plan.hasText) host.setPendingResumeText(plan.rest);
            host.setStatus(CallSessionText.interrupted());
            host.stopPlayback();
        }

        if (host.hasStreamActivity()) {
            String spoken = host.spokenText();
            if (!spoken.isEmpty()) {
                host.setInterruptedReply(spoken, 1f);
            }
            host.abortStreamingSpeech();
            host.setStatus(CallSessionText.interrupted());
        }
        host.setLiveTranscript(CallSessionText.listening());
    }

    /** 一段话说完：声纹闸门 → 转写 → 交给主对话；失败或没听清就重新收音。 */
    private void handleSpeechEnd(File wavFile, long durationMs) {
        if (!active) { wavFile.delete(); return; }
        if (host.isGenerating()) {

            wavFile.delete();
            host.setLiveTranscript(CallSessionText.waitReply());
            return;
        }
        host.setLiveTranscript(CallSessionText.recognizing());
        final long durMs = durationMs;
        host.runInBackground(() -> handleSpeechEndBackground(wavFile, durMs));
    }

    private void handleSpeechEndBackground(File wavFile, long durMs) {
        try {

            if (!host.passesVoiceprintGate(wavFile)) return;
            String text = AiClient.transcribeWav(host.settings(), wavFile);
            wavFile.delete();
            if (!active) return;
            if (!text.trim().isEmpty()) {

                host.runOnUi(() -> host.handleUserText(text.trim() + "\n@@DUR:" + durMs));
            } else {
                host.runOnUi(() -> { host.setLiveTranscript(CallSessionText.notHeard()); startListening(); });
            }
        } catch (Exception e) {
            wavFile.delete();

            final String msg = e.getMessage() == null ? CallSessionText.unknownError() : e.getMessage();
            android.util.Log.w("VC_ASR", CallSessionText.transcribeFailedLog(msg));
            host.runOnUi(() -> {
                host.setStatus(CallSessionText.transcribeFailed(msg));
                host.toast(CallSessionText.transcribeFailed(msg));
            });
            startListening();
        }
    }

    private void handleRejected(String reason) {
        if (!active) return;

        android.util.Log.i("VC_VOICEPRINT", "call VAD rejected: " + reason);
        host.setLiveTranscript(reason);
    }

    private void handleError(String message) {
        if (!active) return;
        host.setLiveTranscript(message);
    }

    public void end() {
        active = false;
        host.setAutoReplyCallActive(false);

        host.setCallIslandActive(false);

        host.flushCallPendingMemory();
        host.releaseChatWakeLock();
        host.shutdownStreamingSpeech();
        host.stopPlayback();
        if (vad != null) vad.stop();

        host.postFloatLoading(false);
        host.postFloatLevel(0f);

        if (startTime > 0) {
            long totalMs = System.currentTimeMillis() - startTime;
            if (totalMs >= 1000) {
                String summary = CallSessionText.callSummary(host.formatDur(totalMs));

                AppSettings s = host.settings();
                String callModel = (s == null) ? null
                        : (s.chatModel != null && !s.chatModel.trim().isEmpty()
                            ? s.chatModel.trim() : s.model);
                long id = host.db().insertMessage("assistant", summary, null, callModel, 0, host.conversationId());

                host.appendMessageBubble(id);
            }
            startTime = 0;
        }
        host.setCallModeText(CallSessionText.callModeIdle());
        host.setStatus(CallSessionText.callEnded());
        host.setLiveTranscript(CallSessionText.transcriptKept());

        setInputWaveform(false);
        if (host.rippleView() != null) host.rippleView().setCalling(false);
        if (pauseButton != null) {
            pauseButton.setVisibility(View.GONE);
            pauseButton.setText("⏸");

            vadPaused = false;
        }
        host.setAudioInCall(false);
    }

    /** 仅停状态与 VAD（退出/销毁时用；不写通话摘要）。 */
    public void forceStop() {
        active = false;
        host.setAutoReplyCallActive(false);
        if (vad != null) {
            try { vad.stop(); } catch (Exception ignored) {}
        }
    }

    /** 播放开始/结束时把 VAD 置为「正在播放」，避免把自己的声音收进去。 */
    public void setPlaying(boolean playing) {
        if (vad != null) vad.setPlaying(playing);
    }

    /** 朗读播完：还在通话就继续收音。 */
    public void afterPlaybackDone() {
        if (active) {
            host.setLiveTranscript(CallSessionText.listening());
            startListening();
        }
    }

    private void togglePause() {
        if (vad == null || pauseButton == null) return;
        if (!vadPaused) {
            vad.pause();
            vadPaused = true;
            pauseButton.setText("▶");
            host.setStatus(CallSessionText.pausedHint());
            host.setLiveTranscript(CallSessionText.pausedTranscript());
        } else {
            vad.resume();
            vadPaused = false;
            pauseButton.setText("⏸");
            host.setStatus(CallSessionText.resumeHint());
            host.setLiveTranscript(CallSessionText.listening());
        }
    }

    private void setInputWaveform(boolean showWaveform) {
        host.setInputVisible(!showWaveform);
        if (showWaveform) host.hideInputPlusPanel();

        if (pauseButton != null) {
            pauseButton.setVisibility(showWaveform ? View.VISIBLE : View.GONE);
        }
        RippleView ripple = host.rippleView();
        if (ripple == null) return;
        if (showWaveform) {
            ViewGroup rootContent = host.contentRoot();
            if (ripple.getParent() == null) {

                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, host.dp(150));
                lp.gravity = Gravity.BOTTOM;
                lp.bottomMargin = host.dp(10);
                ripple.setLayoutParams(lp);
                rootContent.addView(ripple);
            }
            ripple.setCalling(true);
            ripple.setDarkTheme(host.isDarkTheme());
            ripple.setVisibility(View.VISIBLE);
        } else {
            ripple.setCalling(false);
            ripple.setLevel(0f);
            ripple.setVisibility(View.GONE);
            if (ripple.getParent() != null) {
                ((ViewGroup) ripple.getParent()).removeView(ripple);
            }
        }
    }
}