package com.linyuan.app.voice;

import android.content.Context;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.DurationText;
import com.linyuan.app.core.SpeechText;
import com.linyuan.app.data.AppDatabase;

import java.io.File;

/**
 * 实时通话的朗读状态机与消息回放：第 341 轮从 MainActivity 原样搬出的整块播放层。
 *
 * <p>两条链路共用一套「播放中」状态：① 流式回复边生成边切句、后台合成、逐段播放（队列、打断、
 * 收尾都在这）；② 点某条消息的播放键，回放本地音频或按正文合成后播放（进度条、暂停/继续）。
 *
 * <p>MediaPlayer、合成线程、句子队列与「当前在播哪条消息」全部由本类持有；Activity 只通过 Host
 * 提供设置/数据库/通话态、界面文案与波形/灵动岛，不再直接碰这些可变状态。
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
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private MediaPlayer mediaPlayer;
    private MediaPlayer streamPlayer = null;
    private long playingMessageId = -1;
    private String currentSpeakingText = null;
    private boolean playbackPaused = false;
    private int pausePositionMs = 0;
    private View currentProgressFill = null;
    private FrameLayout currentProgressTrack = null;
    private TextView currentProgressText = null;

    private final java.util.ArrayDeque<String> speakTextQueue = new java.util.ArrayDeque<>();
    private final java.util.ArrayDeque<SpeakClip> speakReadyQueue = new java.util.ArrayDeque<>();
    private final Object speakLock = new Object();
    private final StringBuilder speakPending = new StringBuilder();
    private final StringBuilder speakSpoken = new StringBuilder();
    private volatile boolean speechStreamActive = false;
    private volatile boolean speechInterrupted = false;
    private volatile boolean speechOwned = false;
    private volatile boolean playingStreamClip = false;
    private final java.util.concurrent.atomic.AtomicBoolean synthWorkerRunning =
            new java.util.concurrent.atomic.AtomicBoolean(false);
    private java.util.concurrent.ExecutorService speakSynthExecutor = null;

    private static final class SpeakClip {
        final File file;
        final String text;
        SpeakClip(File f, String t) { file = f; text = t; }
    }

    private static final int SPEAK_MIN_CHARS = 4;
    private static final int SPEAK_SOFT_MAX = 45;

    public SpeechPlayback(Host host) {
        this.host = host;
    }

    public boolean isActive(long msgId) { return msgId == playingMessageId; }

    public boolean isPlaying(long msgId) { return msgId == playingMessageId && mediaPlayer != null; }

    public boolean isFilePlaying() { return mediaPlayer != null && mediaPlayer.isPlaying(); }

    public boolean isPaused() { return playbackPaused; }

    public int mediaPositionMs() {
        try { return mediaPlayer == null ? 0 : mediaPlayer.getCurrentPosition(); }
        catch (Exception ignored) { return 0; }
    }

    public int mediaDurationMs() {
        try { return mediaPlayer == null ? 0 : mediaPlayer.getDuration(); }
        catch (Exception ignored) { return 0; }
    }

    public String speakingText() { return currentSpeakingText; }

    public String spokenText() {
        synchronized (speakLock) { return speakSpoken.toString().trim(); }
    }

    public boolean hasStreamActivity() {
        return speechStreamActive || speechOwned || playingStreamClip;
    }

    /** TTS（系统朗读）播完一条：只把「正在播哪条消息」复位。 */
    public void markIdle() { playingMessageId = -1; }

    /** 重新生成/丢弃这一轮：清掉未播的句子与已播记录。 */
    public void discardBuffers() {
        synchronized (speakLock) {
            speakPending.setLength(0);
            speakSpoken.setLength(0);
        }
        clearSpeechQueues();
    }

    public void registerProgressViews(View fill, FrameLayout track, TextView text) {
        currentProgressFill = fill;
        currentProgressTrack = track;
        currentProgressText = text;
    }

    public void setProgress(int posMs, int durMs) {
        if (currentProgressFill != null && currentProgressTrack != null) {
            setProgressFillByView(currentProgressFill, currentProgressTrack, posMs, durMs);
        }
    }

    public String formatDuration(int ms) { return DurationText.clock(ms); }

    private String cleanForSpeech(String text) {
        return SpeechText.cleanForSpeech(text);
    }

    private boolean hasAnyCloudTts() {
        // 只剩 Edge-TTS（免费云端）一个通道，永远可用；不再是"语音未配置"的拦截点。
        return host.settings() != null;
    }

    public void startStreamingSpeech() {
        if (!host.callActive()) return;

        boolean canSpeak;
        try { canSpeak = hasAnyCloudTts(); } catch (Throwable t) { canSpeak = false; }
        if (!canSpeak) return;
        clearSpeechQueues();
        synchronized (speakLock) {
            speakPending.setLength(0);
            speakSpoken.setLength(0);
        }
        speechInterrupted = false;
        speechOwned = false;
        speechStreamActive = true;
        if (speakSynthExecutor == null || speakSynthExecutor.isShutdown()) {
            speakSynthExecutor = java.util.concurrent.Executors.newSingleThreadExecutor();
        }
    }

    public void feedStreamingSpeech(String delta) {
        if (!speechStreamActive || !host.callActive() || delta == null || delta.isEmpty()) return;
        if (speechInterrupted) return;
        java.util.List<String> ready = null;
        synchronized (speakLock) {
            speakPending.append(delta);

            while (true) {
                int cut = findSpeakCut(speakPending);
                if (cut <= 0) break;
                String one = speakPending.substring(0, cut).trim();
                speakPending.delete(0, cut);
                if (!one.isEmpty()) {
                    if (ready == null) ready = new java.util.ArrayList<>();
                    ready.add(one);
                }
            }
        }
        if (ready == null) return;
        synchronized (speakLock) {
            speakTextQueue.addAll(ready);
        }
        ensureSynthWorker();
    }

    private static int findSpeakCut(CharSequence sb) {
        int n = sb.length();
        boolean inParen = false;
        for (int i = 0; i < n; i++) {
            char c = sb.charAt(i);

            if (c == '（' || c == '(' || c == '《') inParen = true;
            else if (c == '）' || c == ')' || c == '》') inParen = false;

            boolean hard = (c == '。' || c == '！' || c == '？' || c == '\n'
                    || c == '；' || c == '!' || c == '?' || c == ';');
            if (hard && !inParen) {
                if (i + 1 >= SPEAK_MIN_CHARS) return i + 1;
            }
        }
        if (n >= SPEAK_SOFT_MAX) {
            for (int i = n - 1; i >= SPEAK_MIN_CHARS; i--) {
                char c = sb.charAt(i);
                if (c == '，' || c == ',' || c == '、' || c == '：' || c == ':') return i + 1;
            }
            return n;
        }
        return 0;
    }

    private void ensureSynthWorker() {
        java.util.concurrent.ExecutorService ex = speakSynthExecutor;
        if (ex == null || ex.isShutdown()) return;
        if (!synthWorkerRunning.compareAndSet(false, true)) return;
        try {
            ex.execute(this::synthWorkerLoop);
        } catch (java.util.concurrent.RejectedExecutionException e) {
            synthWorkerRunning.set(false);
        }
    }

    private void synthWorkerLoop() {
        try {
            while (true) {
                String sentence;
                synchronized (speakLock) {
                    sentence = speakTextQueue.pollFirst();
                }
                if (sentence == null) break;
                if (speechInterrupted || !host.callActive()) break;
                String toSay = cleanForSpeech(sentence).trim();
                if (toSay.isEmpty()) continue;

                if (!toSay.matches(".*[\\u4e00-\\u9fffA-Za-z0-9].*")) continue;
                File out = null;
                try {
                    out = File.createTempFile("stream_", ".mp3", host.context().getCacheDir());
                    AiClient.synthesize(host.settings(), toSay, out);
                    if (speechInterrupted || !host.callActive()) {
                        out.delete();
                        break;
                    }
                    synchronized (speakLock) {
                        speakReadyQueue.addLast(new SpeakClip(out, toSay));
                    }
                    speechOwned = true;

                    host.runOnUi(this::playNextStreamClip);
                } catch (Throwable t) {
                    android.util.Log.w("VC_TTS", SpeechPlaybackText.streamSynthFailedLog(t.getMessage()));
                    if (out != null) out.delete();
                }
            }
        } catch (Throwable t) {
            android.util.Log.w("VC_TTS", SpeechPlaybackText.synthThreadFailedLog(t));
        } finally {
            synthWorkerRunning.set(false);
            boolean more;
            synchronized (speakLock) {
                more = !speakTextQueue.isEmpty();
            }
            if (more && host.callActive() && !speechInterrupted) {
                ensureSynthWorker();
            } else {
                host.runOnUi(this::maybeFinishStreamSpeech);
            }
        }
    }

    public void flushPendingSpeech() {
        if (!speechStreamActive || speechInterrupted || !host.callActive()) return;
        String tail;
        synchronized (speakLock) {
            tail = speakPending.toString().trim();
            speakPending.setLength(0);
        }

        if (tail.isEmpty() || tail.length() < SPEAK_MIN_CHARS) {
            if (!tail.isEmpty()) {
                synchronized (speakLock) { speakPending.append(tail); }
            }
            return;
        }
        synchronized (speakLock) {
            speakTextQueue.addLast(tail);
        }
        ensureSynthWorker();
    }

    private void playNextStreamClip() {
        if (!host.uiAlive()) return;
        if (speechInterrupted || !host.callActive()) {
            playingStreamClip = false;
            maybeFinishStreamSpeech();
            return;
        }

        if (playingStreamClip) return;
        SpeakClip clip;
        synchronized (speakLock) {
            clip = speakReadyQueue.pollFirst();
        }
        if (clip == null) {
            playingStreamClip = false;
            maybeFinishStreamSpeech();
            return;
        }
        final SpeakClip playing = clip;
        playingStreamClip = true;
        try {
            if (streamPlayer == null) streamPlayer = new MediaPlayer();
            streamPlayer.reset();
            streamPlayer.setDataSource(playing.file.getAbsolutePath());
            streamPlayer.setOnPreparedListener(x -> onStreamClipPrepared(playing, x));
            streamPlayer.setOnCompletionListener(x -> onStreamClipCompleted(playing));
            streamPlayer.setOnErrorListener((x, w, e) -> onStreamClipError(playing, w, e));
            streamPlayer.prepareAsync();
        } catch (Throwable t) {
            onStreamClipPlayFailure(playing, t);
        }
    }

    /** 开播：记日志、暂停听音、点亮波形、推灵动岛字幕、启动进度刷新。 */
    private void onStreamClipPrepared(final SpeakClip playing, MediaPlayer x) {
        try {
            x.start();
            android.util.Log.i("VC_TTS", SpeechPlaybackText.streamStartLog(playing.text, x.getDuration()));

            host.pauseCallListening();
            host.setWaveformActive(true);
            currentSpeakingText = playing.text;
            host.setStatus(com.linyuan.app.core.ChatRunText.speaking());
            refreshReplayButtons();

            
            host.pushIslandSpoken(playing.text, 0);
            host.setIslandAiSpeaking(true);
            mainHandler.removeCallbacks(streamProgressRunnable);
            mainHandler.post(streamProgressRunnable);
        } catch (Throwable ignored) { }
    }

    /** 播完：收尾听音与波形、删临时文件、累计已播文本，然后接下一段。 */
    private void onStreamClipCompleted(final SpeakClip playing) {
        android.util.Log.i("VC_TTS", SpeechPlaybackText.streamDoneLog(playing.text));
        host.resumeCallListening();
        host.setWaveformActive(false);
        deleteQuietly(playing.file);
        synchronized (speakLock) {
            speakSpoken.append(playing.text);
        }

        playingStreamClip = false;
        playNextStreamClip();
    }

    /** 播报出错：记下 what/extra 与文件大小，同样收尾后接下一段。 */
    private boolean onStreamClipError(final SpeakClip playing, int w, int e) {
        android.util.Log.w("VC_TTS", SpeechPlaybackText.streamErrorLog(w, e, playing.file.length()));
        host.resumeCallListening();
        host.setWaveformActive(false);
        deleteQuietly(playing.file);
        playingStreamClip = false;
        playNextStreamClip();
        return true;
    }

    /** 起播失败（reset/setDataSource 抛异常）：删文件、复位状态、接下一段。 */
    private void onStreamClipPlayFailure(final SpeakClip playing, Throwable t) {
        android.util.Log.w("VC_TTS", SpeechPlaybackText.playFailedLog(t.getMessage()));
        deleteQuietly(playing.file);
        playingStreamClip = false;
        playNextStreamClip();
    }

    private void maybeFinishStreamSpeech() {
        boolean idle;
        synchronized (speakLock) {
            idle = speakTextQueue.isEmpty() && speakReadyQueue.isEmpty();
        }
        if (!idle || playingStreamClip || synthWorkerRunning.get()) return;
        if (speechStreamActive) return;
        if (speechInterrupted) return;
        setIslandAiSpeaking(false);
        mainHandler.removeCallbacks(streamProgressRunnable);
        host.resumeCallListening();
        if (!host.callActive()) return;
        host.onSpeechIdle();
    }

    private final Runnable streamProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (!playingStreamClip) return;
            
            try {
                if (streamPlayer != null && streamPlayer.isPlaying()) {
                    int pos = streamPlayer.getCurrentPosition();
                    int dur = streamPlayer.getDuration();
                    if (dur > 0 && currentSpeakingText != null && !currentSpeakingText.isEmpty()) {
                        int idx = (int) ((long) currentSpeakingText.length() * pos / dur);
                        host.pushIslandSpoken(currentSpeakingText, idx);
                    }
                } else {
                    host.keepIslandSpokenAlive();
                }
            } catch (Exception ignored) { }
            if (playingStreamClip) mainHandler.postDelayed(this, 200);
        }
    };

    private void setIslandAiSpeaking(boolean on) {
        try {
            
            host.setIslandAiSpeaking(on);
        } catch (Throwable ignored) { }
    }

    public boolean finishStreamingSpeech() {
        if (!speechStreamActive) return speechOwned;
        String tail;
        synchronized (speakLock) {
            tail = speakPending.toString().trim();
            speakPending.setLength(0);
        }
        if (!tail.isEmpty() && !speechInterrupted) {
            synchronized (speakLock) {
                speakTextQueue.addLast(tail);
            }
            ensureSynthWorker();
        }
        speechStreamActive = false;

        boolean busy;
        synchronized (speakLock) {
            busy = !speakTextQueue.isEmpty() || !speakReadyQueue.isEmpty();
        }
        if (speechOwned || busy || playingStreamClip || synthWorkerRunning.get()) {
            maybeFinishStreamSpeech();
            return true;
        }

        return false;
    }

    public void abortStreamingSpeech() {
        speechInterrupted = true;
        clearSpeechQueues();
        synchronized (speakLock) {
            speakPending.setLength(0);
        }
        host.runOnUi(() -> {
            playingStreamClip = false;
            if (streamPlayer != null) {
                try { streamPlayer.stop(); } catch (Throwable ignored) { }
                try { streamPlayer.release(); } catch (Throwable ignored) { }
                streamPlayer = null;
            }

            host.resumeCallListening();

            setIslandAiSpeaking(false);
            
            host.clearIslandSpoken();
            mainHandler.removeCallbacks(streamProgressRunnable);
        });
    }

    public void shutdownStreamingSpeech() {
        speechStreamActive = false;
        speechInterrupted = true;
        clearSpeechQueues();
        synchronized (speakLock) {
            speakPending.setLength(0);
        }
        host.runOnUi(() -> {
            playingStreamClip = false;
            if (streamPlayer != null) {
                try { streamPlayer.stop(); } catch (Throwable ignored) { }
                try { streamPlayer.release(); } catch (Throwable ignored) { }
                streamPlayer = null;
            }
            setIslandAiSpeaking(false);
            mainHandler.removeCallbacks(streamProgressRunnable);
        });
        if (speakSynthExecutor != null) {
            try { speakSynthExecutor.shutdownNow(); } catch (Throwable ignored) { }
            speakSynthExecutor = null;
        }
    }

    private void clearSpeechQueues() {
        java.util.List<SpeakClip> junk = new java.util.ArrayList<>();
        synchronized (speakLock) {
            speakTextQueue.clear();
            junk.addAll(speakReadyQueue);
            speakReadyQueue.clear();
        }
        for (SpeakClip c : junk) deleteQuietly(c.file);
    }

    private static void deleteQuietly(File f) {
        if (f == null) return;
        try { if (f.exists()) f.delete(); } catch (Throwable ignored) { }
    }
    public void synthesizeAndPlay(long messageId, String text) {
        String speechText = cleanForSpeech(text);
        if (speechText.isEmpty()) { host.toast(SpeechPlaybackText.noSpeakableText()); return; }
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

        if (!hasAnyCloudTts()) { host.toast(SpeechPlaybackText.ttsNotConfigured()); return; }
        host.setStatus(SpeechPlaybackText.statusSynthesizing());
        File out = cached;
        host.runInBackground(() -> {
            try {
                String path = AiClient.synthesize(host.settings(), ttsText, out);
                host.runOnUi(() -> {

                    if (!host.uiAlive()) return;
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

        if (messageId > 0) playingMessageId = messageId;
        mediaPlayer = new MediaPlayer();
        try {
            mediaPlayer.setDataSource(path);
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                host.setWaveformActive(true);
                host.setStatus(SpeechPlaybackText.statusSpeaking());
                playbackPaused = false;
                refreshReplayButtons();
                startPlaybackProgress();
            });
            mediaPlayer.setOnCompletionListener(mp -> {
                host.setWaveformActive(false);
                host.setStatus(SpeechPlaybackText.statusSpeakDone());
                currentSpeakingText = null;
                stopPlaybackProgress();
                playbackPaused = false;
                finishPlaybackUi(messageId);
                host.resumeCallListening();
                host.afterPlaybackDone();
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                host.setWaveformActive(false);
                host.setStatus(SpeechPlaybackText.voiceFileUnplayable());
                currentSpeakingText = null;
                stopPlaybackProgress();
                playbackPaused = false;
                finishPlaybackUi(messageId);
                host.resumeCallListening();
                host.afterPlaybackDone();

                mainHandler.post(() -> {
                    stopPlayback();
                    refreshReplayButtons();
                });
                return true;
            });
            mediaPlayer.prepareAsync();

            host.pauseCallListening();
        } catch (Exception e) {
            host.setStatus(SpeechPlaybackText.voicePlayFailed(e.getMessage()));

            stopPlayback();
            refreshReplayButtons();
        }
    }

    public void replayMessage(AppDatabase.MessageItem item) {

        if (speechStreamActive || speechOwned || playingStreamClip || synthWorkerRunning.get()) {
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

    /** 再点一次同一条：记下进度并暂停。 */
    private void pauseReplay(AppDatabase.MessageItem item) {
        pausePositionMs = mediaPlayer.getCurrentPosition();
        mediaPlayer.pause();
        playbackPaused = true;
        host.setStatus(SpeechPlaybackText.statusPaused());
        refreshReplayButtons();
    }

    /** 暂停后再点：接着放，必要时把朗读文本补回来。 */
    private void resumeReplay(AppDatabase.MessageItem item) {
        mediaPlayer.start();
        playbackPaused = false;
        host.setStatus(SpeechPlaybackText.statusResume());
        refreshReplayButtons();
        startPlaybackProgress();

        if (currentSpeakingText == null) refreshSpeakingText(item);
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
                refreshReplayButtons();
                startPlaybackProgress();
            });
            mediaPlayer.setOnCompletionListener(mp -> {
                host.setWaveformActive(false);
                host.setStatus(SpeechPlaybackText.statusReplayDone());
                currentSpeakingText = null;
                stopPlaybackProgress();
                playbackPaused = false;
                finishPlaybackUi(item.id);
                host.resumeCallListening();
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                host.setWaveformActive(false);
                host.setStatus(SpeechPlaybackText.audioFileUnplayable());
                currentSpeakingText = null;
                stopPlaybackProgress();
                playbackPaused = false;
                finishPlaybackUi(item.id);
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
        if (speakText.isEmpty()) { host.toast(SpeechPlaybackText.noSpeakableText()); playingMessageId = -1; return; }
        synthesizeAndPlay(item.id, speakText);
    }
    private final Runnable playbackProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer == null || playingMessageId < 0) return;
            try {
                if (mediaPlayer.isPlaying()) {
                    int pos = mediaPlayer.getCurrentPosition();
                    int dur = mediaPlayer.getDuration();
                    View fill = findViewByTag(host.callMessages(), "progressFill_" + playingMessageId);
                    if (fill == null) fill = findViewByTag(host.messages(), "progressFill_" + playingMessageId);
                    View track = findViewByTag(host.callMessages(), "progressTrack_" + playingMessageId);
                    if (track == null) track = findViewByTag(host.messages(), "progressTrack_" + playingMessageId);
                    TextView text = (TextView) findViewByTag(host.callMessages(), "progressText_" + playingMessageId);
                    if (text == null) text = (TextView) findViewByTag(host.messages(), "progressText_" + playingMessageId);
                    if (fill != null && track != null) setProgressFillByView(fill, track, pos, dur);
                    if (text != null) text.setText(formatDuration(pos) + " / " + formatDuration(dur));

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
    private View findViewByTag(ViewGroup root, String tag) {
        if (root == null) return null;
        View direct = root.findViewWithTag(tag);
        if (direct != null) return direct;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof ViewGroup) {
                View found = findViewByTag((ViewGroup) child, tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void setProgressFillByView(View fill, View track, int posMs, int durMs) {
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

    private void setProgressFill(int posMs, int durMs) {
        if (currentProgressFill != null && currentProgressTrack != null) {
            setProgressFillByView(currentProgressFill, currentProgressTrack, posMs, durMs);
        }
    }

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

    private void refreshReplayButtons() {
        if (!host.isUserListInView()) return;

        if (playingMessageId <= 0) return;
        updatePlaybackUi(playingMessageId);
    }
    private void updatePlaybackUi(long msgId) {
        final String id = String.valueOf(msgId);
        View btn = findViewByTag(host.callMessages(), "playBtn_" + id);
        if (btn == null) btn = findViewByTag(host.messages(), "playBtn_" + id);
        if (btn instanceof Button) {
            ((Button) btn).setText(host.playButtonText(msgId));
        }
        View row = findViewByTag(host.callMessages(), "progressRow_" + id);
        if (row == null) row = findViewByTag(host.messages(), "progressRow_" + id);
        View fill = findViewByTag(host.callMessages(), "progressFill_" + id);
        if (fill == null) fill = findViewByTag(host.messages(), "progressFill_" + id);
        View track = findViewByTag(host.callMessages(), "progressTrack_" + id);
        if (track == null) track = findViewByTag(host.messages(), "progressTrack_" + id);
        TextView text = (TextView) findViewByTag(host.callMessages(), "progressText_" + id);
        if (text == null) text = (TextView) findViewByTag(host.messages(), "progressText_" + id);

        boolean active = (msgId == playingMessageId);
        if (row != null) row.setVisibility(active ? View.VISIBLE : View.GONE);
        if (!active) return;

        if (mediaPlayer != null) {
            try {
                int dur = mediaPlayer.getDuration();
                int pos = mediaPlayer.getCurrentPosition();
                if (dur > 0) {
                    if (fill != null && track != null) setProgressFillByView(fill, track, pos, dur);

                    if (text != null) text.setText(formatDuration(pos) + " / " + formatDuration(dur));
                }
            } catch (Exception ignored) { }
        }
    }

    /** 播放结束/失败后复位这条消息的按钮与进度行；refreshReplayButtons 在 playingMessageId 已清空时会直接返回。 */
    private void finishPlaybackUi(long msgId) {
        if (msgId <= 0) return;
        if (playingMessageId == msgId) playingMessageId = -1;
        String id = String.valueOf(msgId);
        View btn = findViewByTag(host.callMessages(), "playBtn_" + id);
        if (btn == null) btn = findViewByTag(host.messages(), "playBtn_" + id);
        if (btn instanceof Button) ((Button) btn).setText(SpeechPlaybackText.playButtonLabel());
        View row = findViewByTag(host.callMessages(), "progressRow_" + id);
        if (row == null) row = findViewByTag(host.messages(), "progressRow_" + id);
        if (row != null) row.setVisibility(View.GONE);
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
