package com.linyuan.app.voice;

import android.content.Context;
import android.media.MediaPlayer;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

/**
 * 实时通话的朗读状态机与消息回放：对外门面（V3-021 把流式与回放分别外提到
 * {@link SpeechStreamCore} 与 {@link SpeechFileCore}，公开入口与 Host 契约不变）。
 *
 * <p>两条链路共用一套「播放中」状态：① 流式回复边生成边切句、后台合成、逐段播放（队列、打断、
 * 收尾都在 StreamCore）；② 点某条消息的播放键，回放本地音频或按正文合成后播放（进度条、
 * 暂停/继续都在 FileCore）。
 */
public final class SpeechPlayback {

    public interface Host {
        Context context();
        AppSettings settings();
        AppDatabase db();
        boolean callActive();
        boolean uiAlive();
        int dp(int value);
        void runOnUi(Runnable task);
        void runInBackground(Runnable task);
        void toast(String message);
        void setStatus(String text);
        void setWaveformActive(boolean active);
        void onSpeechIdle();
        void pauseCallListening();
        void resumeCallListening();
        void afterPlaybackDone();
        void renderAllMessages();
        ViewGroup callMessages();
        ViewGroup messages();
        boolean isUserListInView();
        String playButtonText(long messageId);
        void setIslandAiSpeaking(boolean on);
        void pushIslandSpoken(String text, int index);
        void keepIslandSpokenAlive();
        void clearIslandSpoken();
        void stopTts();
    }

    private final Host host;

    private final SpeechPlaybackUi ui = new SpeechPlaybackUi(new SpeechPlaybackUi.Host() {
        @Override public ViewGroup callMessages() { return host.callMessages(); }
        @Override public ViewGroup messages() { return host.messages(); }
        @Override public boolean isUserListInView() { return host.isUserListInView(); }
        @Override public String playButtonText(long messageId) { return host.playButtonText(messageId); }
        @Override public int dp(int value) { return host.dp(value); }
        @Override public MediaPlayer player() { return file.player(); }
        @Override public long playingMessageId() { return file.playingMessageId(); }
        @Override public void clearPlayingMessageId(long messageId) {
            file.clearPlayingMessageId(messageId);
        }
        @Override public String durationText(int ms) { return file.formatDuration(ms); }
    });

    private final SpeechStreamCore stream;
    private final SpeechFileCore file;

    public SpeechPlayback(Host host) {
        this.host = host;
        this.stream = new SpeechStreamCore(host, ui);
        this.file = new SpeechFileCore(host, ui, stream);
        this.stream.bindFile(file);
    }

    public boolean isActive(long msgId) { return file.isActive(msgId); }

    public boolean isPlaying(long msgId) { return file.isPlaying(msgId); }

    public boolean isFilePlaying() { return file.isFilePlaying(); }

    public boolean isPaused() { return file.isPaused(); }

    public int mediaPositionMs() { return file.mediaPositionMs(); }

    public int mediaDurationMs() { return file.mediaDurationMs(); }

    public String speakingText() { return file.speakingText(); }

    public String spokenText() { return stream.spokenText(); }

    public boolean hasStreamActivity() { return stream.hasStreamActivity(); }

    /** TTS（系统朗读）播完一条：只把「正在播哪条消息」复位。 */
    public void markIdle() { file.markIdle(); }

    /** 重新生成/丢弃这一轮：清掉未播的句子与已播记录。 */
    public void discardBuffers() { stream.discardBuffers(); }

    public void registerProgressViews(View fill, FrameLayout track, TextView text) {
        file.registerProgressViews(fill, track, text);
    }

    public void setProgress(int posMs, int durMs) { file.setProgress(posMs, durMs); }

    public String formatDuration(int ms) { return file.formatDuration(ms); }

    public void startStreamingSpeech() { stream.startStreamingSpeech(); }

    public void feedStreamingSpeech(String delta) { stream.feedStreamingSpeech(delta); }

    public void flushPendingSpeech() { stream.flushPendingSpeech(); }

    public boolean finishStreamingSpeech() { return stream.finishStreamingSpeech(); }

    public void abortStreamingSpeech() { stream.abortStreamingSpeech(); }

    public void shutdownStreamingSpeech() { stream.shutdownStreamingSpeech(); }

    public void synthesizeAndPlay(long messageId, String text) {
        file.synthesizeAndPlay(messageId, text);
    }

    public void replayMessage(AppDatabase.MessageItem item) { file.replayMessage(item); }

    public void stopPlayback() { file.stopPlayback(); }
}