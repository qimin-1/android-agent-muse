package com.linyuan.app.voice;

import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.DurationText;
import com.linyuan.app.data.AppDatabase;

import java.io.File;

/** 音频回放核心：合成/落盘/进度/暂停续播/回放选路（V3-021 从 SpeechPlayback 外提）。 */
final class SpeechFileCore {

    private final SpeechPlayback.Host host;
    private final SpeechPlaybackUi ui;
    private final SpeechStreamCore stream;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private MediaPlayer mediaPlayer;
    private long playingMessageId = -1;
    private String currentSpeakingText = null;
    private boolean playbackPaused = false;
    private int pausePositionMs = 0;
    private View currentProgressFill = null;
    private FrameLayout currentProgressTrack = null;
    private TextView currentProgressText = null;

    SpeechFileCore(SpeechPlayback.Host host, SpeechPlaybackUi ui, SpeechStreamCore stream) {
        this.host = host;
        this.ui = ui;
        this.stream = stream;
    }

    private String cleanForSpeech(String text) {
        return stream.cleanForSpeech(text);
    }

    private boolean hasAnyCloudTts() {
        return host.settings() != null;
    }

    boolean isActive(long msgId) { return msgId == playingMessageId; }

    boolean isPlaying(long msgId) { return msgId == playingMessageId && mediaPlayer != null; }

    boolean isFilePlaying() { return mediaPlayer != null && mediaPlayer.isPlaying(); }

    boolean isPaused() { return playbackPaused; }

    int mediaPositionMs() {
        try { return mediaPlayer == null ? 0 : mediaPlayer.getCurrentPosition(); }
        catch (Exception ignored) { return 0; }
    }

    int mediaDurationMs() {
        try { return mediaPlayer == null ? 0 : mediaPlayer.getDuration(); }
        catch (Exception ignored) { return 0; }
    }

    String speakingText() { return currentSpeakingText; }

    void setSpeakingText(String text) { currentSpeakingText = text; }

    MediaPlayer player() { return mediaPlayer; }

    long playingMessageId() { return playingMessageId; }

    void clearPlayingMessageId(long messageId) {
        if (playingMessageId == messageId) { playingMessageId = -1; }
    }

    void markIdle() { playingMessageId = -1; }

    void registerProgressViews(View fill, FrameLayout track, TextView text) {
        currentProgressFill = fill;
        currentProgressTrack = track;
        currentProgressText = text;
    }

    void setProgress(int posMs, int durMs) {
        if (currentProgressFill != null && currentProgressTrack != null) {
            ui.fill(currentProgressFill, currentProgressTrack, posMs, durMs);
        }
    }

    String formatDuration(int ms) { return DurationText.clock(ms); }

    public void synthesizeAndPlay(long messageId, String text) {
        String speechText = cleanForSpeech(text);
        if (speechText.isEmpty()) {
            host.toast(SpeechPlaybackText.noSpeakableText());
            return;
        }
        android.util.Log.i("VC_TTS", "clean speech msg=" + messageId + " len=" + speechText.length() + " text=" + speechText);
        stopPlayback();
        currentSpeakingText = speechText;

        final String ttsText = speechText;
        host.pauseCallListening();
        File cached = new File(host.context().getFilesDir(), "reply_" + messageId + ".mp3");
        if (cached.exists() && cached.length() > 1024) {
            host.setStatus(SpeechPlaybackText.statusPlaying());
            playAudioFile(cached.getAbsolutePath(), messageId);
            return;
        }

        if (!hasAnyCloudTts()) {
            host.toast(SpeechPlaybackText.ttsNotConfigured());
            return;
        }
        host.setStatus(SpeechPlaybackText.statusSynthesizing());
        File out = cached;
        host.runInBackground(() -> {
            try {
                String path = AiClient.synthesize(host.settings(), ttsText, out);
                host.runOnUi(() -> {

                    if (!host.uiAlive()) { return; }
                    host.db().updateAudioPath(messageId, path);
                    host.renderAllMessages();
                    host.setStatus(SpeechPlaybackText.statusSynthesized());
                    playAudioFile(path, messageId);
                });
            } catch (Exception e) {
                out.delete();
                host.runOnUi(() -> {
                    host.setStatus(SpeechPlaybackText.synthFailed(e.getMessage()));
                    host.toast(SpeechPlaybackText.synthFailed(e.getMessage()));
                });
            }
        });
    }

    private void playAudioFile(String path, long messageId) {
        stopPlayback();

        if (messageId > 0) { playingMessageId = messageId; }
        mediaPlayer = new MediaPlayer();
        try {
            mediaPlayer.setDataSource(path);
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                host.setWaveformActive(true);
                host.setStatus(SpeechPlaybackText.statusSpeaking());
                playbackPaused = false;
                ui.refresh();
                startPlaybackProgress();
            });
            mediaPlayer.setOnCompletionListener(mp -> {
                host.setWaveformActive(false);
                host.setStatus(SpeechPlaybackText.statusSpeakDone());
                currentSpeakingText = null;
                stopPlaybackProgress();
                playbackPaused = false;
                ui.finish(messageId);
                host.resumeCallListening();
                host.afterPlaybackDone();
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                host.setWaveformActive(false);
                host.setStatus(SpeechPlaybackText.voiceFileUnplayable());
                currentSpeakingText = null;
                stopPlaybackProgress();
                playbackPaused = false;
                ui.finish(messageId);
                host.resumeCallListening();
                host.afterPlaybackDone();

                mainHandler.post(() -> {
                    stopPlayback();
                    ui.refresh();
                });
                return true;
            });
            mediaPlayer.prepareAsync();

            host.pauseCallListening();
        } catch (Exception e) {
            host.setStatus(SpeechPlaybackText.voicePlayFailed(e.getMessage()));

            stopPlayback();
            ui.refresh();
        }
    }

    public void replayMessage(AppDatabase.MessageItem item) {
        if (stream.streamActive() || stream.isOwned() || stream.isPlayingClip() || stream.synthFlag().get()) {
            abortStreamingSpeech();
        }

        if (playingMessageId == item.id && mediaPlayer != null && mediaPlayer.isPlaying()) {
            pauseReplay(item);
            return;
        }

        if (playingMessageId == item.id && mediaPlayer != null && playbackPaused) {
            resumeReplay(item);
            return;
        }
        stopPlayback();
        playingMessageId = item.id;
        playbackPaused = false;

        refreshSpeakingText(item);
        if (item.audioPath != null && new File(item.audioPath).exists()) {
            startFilePlayback(item);
        } else {
            playSynthesized(item);
        }
    }

    private void abortStreamingSpeech() {
        stream.abortStreamingSpeech();
    }

    /** 再点一次同一条：记下进度并暂停。 */
    private void pauseReplay(AppDatabase.MessageItem item) {
        pausePositionMs = mediaPlayer.getCurrentPosition();
        mediaPlayer.pause();
        playbackPaused = true;
        host.setStatus(SpeechPlaybackText.statusPaused());
        ui.refresh();
    }

    /** 暂停后再点：接着放，必要时把朗读文本补回来。 */
    private void resumeReplay(AppDatabase.MessageItem item) {
        mediaPlayer.start();
        playbackPaused = false;
        host.setStatus(SpeechPlaybackText.statusResume());
        ui.refresh();
        startPlaybackProgress();

        if (currentSpeakingText == null) { refreshSpeakingText(item); }
    }

    /** 从消息正文取一份干净可朗读的文本（去掉模型标记），失败就保持原样。 */
    private void refreshSpeakingText(AppDatabase.MessageItem item) {
        try {
            currentSpeakingText = cleanForSpeech(
                    AiClient.stripMarkersPublic(item.content).trim());
        } catch (Throwable ignored) { }
    }

    /** 有本地音频就回放文件：准备、完成、出错三种回调都回到同一套收尾。 */
    private void startFilePlayback(AppDatabase.MessageItem item) {
        host.setStatus(SpeechPlaybackText.statusReplaying());
        mediaPlayer = new MediaPlayer();
        try {
            mediaPlayer.setDataSource(item.audioPath);
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                host.setWaveformActive(true);
                host.setStatus(SpeechPlaybackText.statusReplaying());
                ui.refresh();
                startPlaybackProgress();
            });
            mediaPlayer.setOnCompletionListener(mp -> {
                host.setWaveformActive(false);
                host.setStatus(SpeechPlaybackText.statusReplayDone());
                currentSpeakingText = null;
                stopPlaybackProgress();
                playbackPaused = false;
                ui.finish(item.id);
                host.resumeCallListening();
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                host.setWaveformActive(false);
                host.setStatus(SpeechPlaybackText.audioFileUnplayable());
                currentSpeakingText = null;
                stopPlaybackProgress();
                playbackPaused = false;
                ui.finish(item.id);
                host.resumeCallListening();
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            host.setStatus(SpeechPlaybackText.audioPlayFailed(e.getMessage()));

            stopPlayback();
        }
    }

    /** 没有本地音频：拿正文去合成，正文为空就直接收工。 */
    private void playSynthesized(AppDatabase.MessageItem item) {

        String speakText = AiClient.stripMarkersPublic(item.content).trim();
        if (speakText.isEmpty()) {
            host.toast(SpeechPlaybackText.noSpeakableText());
            playingMessageId = -1;
            return;
        }
        synthesizeAndPlay(item.id, speakText);
    }

    private final Runnable playbackProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer == null || playingMessageId < 0) { return; }
            try {
                if (mediaPlayer.isPlaying()) {
                    int pos = mediaPlayer.getCurrentPosition();
                    int dur = mediaPlayer.getDuration();
                    View fill = SpeechPlaybackUi.findByTag(host.callMessages(), "progressFill_" + playingMessageId);
                    if (fill == null) { fill = SpeechPlaybackUi.findByTag(host.messages(), "progressFill_" + playingMessageId); }
                    View track = SpeechPlaybackUi.findByTag(host.callMessages(), "progressTrack_" + playingMessageId);
                    if (track == null) { track = SpeechPlaybackUi.findByTag(host.messages(), "progressTrack_" + playingMessageId); }
                    TextView text = (TextView) SpeechPlaybackUi.findByTag(host.callMessages(), "progressText_" + playingMessageId);
                    if (text == null) { text = (TextView) SpeechPlaybackUi.findByTag(host.messages(), "progressText_" + playingMessageId); }
                    if (fill != null && track != null) { ui.fill(fill, track, pos, dur); }
                    if (text != null) { text.setText(formatDuration(pos) + " / " + formatDuration(dur)); }

                    if (dur > 0 && currentSpeakingText != null && !currentSpeakingText.isEmpty()) {
                        int idx = (int) ((long) currentSpeakingText.length() * pos / dur);
                        
                        host.pushIslandSpoken(currentSpeakingText, idx);
                    }
                }
                mainHandler.postDelayed(this, 200);
            } catch (Exception ignored) {
            }
        }
    };

    private void startPlaybackProgress() {
        mainHandler.removeCallbacks(playbackProgressRunnable);
        mainHandler.post(playbackProgressRunnable);
    }

    private void stopPlaybackProgress() {
        mainHandler.removeCallbacks(playbackProgressRunnable);
        currentProgressFill = null;
        currentProgressTrack = null;
        currentProgressText = null;

    }

    public void stopPlayback() {
        playingMessageId = -1;
        currentSpeakingText = null;
        playbackPaused = false;
        stopPlaybackProgress();
        host.resumeCallListening();
        if (mediaPlayer != null) {
            try {
                mediaPlayer.stop();
            } catch (Exception ignored) {
            }
            mediaPlayer.release();
            mediaPlayer = null;
        }
        host.stopTts();
        host.setWaveformActive(false);
    }
}