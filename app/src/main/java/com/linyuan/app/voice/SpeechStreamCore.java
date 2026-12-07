package com.linyuan.app.voice;

import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.SpeechText;

import java.io.File;

/** 流式朗读核心：切句、合成线程、播放器状态机与队列（V3-021 从 SpeechPlayback 外提）。 */
final class SpeechStreamCore {

    private final SpeechPlayback.Host host;
    private final SpeechPlaybackUi ui;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private SpeechFileCore file;

    private MediaPlayer streamPlayer = null;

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
        SpeakClip(File f, String t) {
            file = f;
            text = t;
        }
    }

    private static final int SPEAK_MIN_CHARS = 4;
    private static final int SPEAK_SOFT_MAX = 45;

    SpeechStreamCore(SpeechPlayback.Host host, SpeechPlaybackUi ui) {
        this.host = host;
        this.ui = ui;
    }

    void bindFile(SpeechFileCore file) {
        this.file = file;
    }

    String cleanForSpeech(String text) {
        return SpeechText.cleanForSpeech(text);
    }

    private boolean hasAnyCloudTts() {
        // 合成走可插拔 Tts.Provider，永远可用；不再是"语音未配置"的拦截点。
        return host.settings() != null;
    }

    public void startStreamingSpeech() {
        if (!host.callActive()) { return; }

        boolean canSpeak;
        try {
            canSpeak = hasAnyCloudTts();
        } catch (Throwable t) {
            canSpeak = false;
        }
        if (!canSpeak) { return; }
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
        if (!speechStreamActive || !host.callActive() || delta == null || delta.isEmpty()) { return; }
        if (speechInterrupted) { return; }
        java.util.List<String> ready = null;
        synchronized (speakLock) {
            speakPending.append(delta);

            while (true) {
                int cut = findSpeakCut(speakPending);
                if (cut <= 0) { break; }
                String one = speakPending.substring(0, cut).trim();
                speakPending.delete(0, cut);
                if (!one.isEmpty()) {
                    if (ready == null) { ready = new java.util.ArrayList<>(); }
                    ready.add(one);
                }
            }
        }
        if (ready == null) { return; }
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

            if (c == '（' || c == '(' || c == '《') {
                inParen = true;
            }
            else if (c == '）' || c == ')' || c == '》') {
                inParen = false;
            }

            boolean hard = (c == '。' || c == '！' || c == '？' || c == '\n'
                    || c == '；' || c == '!' || c == '?' || c == ';');
            if (hard && !inParen) {
                if (i + 1 >= SPEAK_MIN_CHARS) { return i + 1; }
            }
        }
        if (n >= SPEAK_SOFT_MAX) {
            for (int i = n - 1; i >= SPEAK_MIN_CHARS; i--) {
                char c = sb.charAt(i);
                if (c == '，' || c == ',' || c == '、' || c == '：' || c == ':') { return i + 1; }
            }
            return n;
        }
        return 0;
    }

    private void ensureSynthWorker() {
        java.util.concurrent.ExecutorService ex = speakSynthExecutor;
        if (ex == null || ex.isShutdown()) { return; }
        if (!synthWorkerRunning.compareAndSet(false, true)) { return; }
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
                if (sentence == null) { break; }
                if (speechInterrupted || !host.callActive()) { break; }
                String toSay = cleanForSpeech(sentence).trim();
                if (toSay.isEmpty()) { continue; }

                if (!toSay.matches(".*[\\u4e00-\\u9fffA-Za-z0-9].*")) { continue; }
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
                    if (out != null) { out.delete(); }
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
        if (!speechStreamActive || speechInterrupted || !host.callActive()) { return; }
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
        if (!host.uiAlive()) { return; }
        if (speechInterrupted || !host.callActive()) {
            playingStreamClip = false;
            maybeFinishStreamSpeech();
            return;
        }

        if (playingStreamClip) { return; }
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
            if (streamPlayer == null) { streamPlayer = new MediaPlayer(); }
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
            file.setSpeakingText(playing.text);
            host.setStatus(com.linyuan.app.core.ChatRunText.speaking());
            ui.refresh();

            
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
        if (!idle || playingStreamClip || synthWorkerRunning.get()) { return; }
        if (speechStreamActive) { return; }
        if (speechInterrupted) { return; }
        setIslandAiSpeaking(false);
        mainHandler.removeCallbacks(streamProgressRunnable);
        host.resumeCallListening();
        if (!host.callActive()) { return; }
        host.onSpeechIdle();
    }

    private final Runnable streamProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (!playingStreamClip) { return; }
            
            try {
                if (streamPlayer != null && streamPlayer.isPlaying()) {
                    int pos = streamPlayer.getCurrentPosition();
                    int dur = streamPlayer.getDuration();
                    String currentSpeakingText = file.speakingText();
                    if (dur > 0 && currentSpeakingText != null && !currentSpeakingText.isEmpty()) {
                        int idx = (int) ((long) currentSpeakingText.length() * pos / dur);
                        host.pushIslandSpoken(currentSpeakingText, idx);
                    }
                } else {
                    host.keepIslandSpokenAlive();
                }
            } catch (Exception ignored) { }
            if (playingStreamClip) { mainHandler.postDelayed(this, 200); }
        }
    };

    private void setIslandAiSpeaking(boolean on) {
        try {
            
            host.setIslandAiSpeaking(on);
        } catch (Throwable ignored) { }
    }

    public boolean finishStreamingSpeech() {
        if (!speechStreamActive) { return speechOwned; }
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
        for (SpeakClip c : junk) { deleteQuietly(c.file); }
    }

    private static void deleteQuietly(File f) {
        if (f == null) { return; }
        try {
            if (f.exists()) {
                f.delete();
            }
        } catch (Throwable ignored) {
            // 删不掉就留在缓存目录，交给系统清理
        }
    }

    void discardBuffers() {
        synchronized (speakLock) {
            speakPending.setLength(0);
            speakSpoken.setLength(0);
        }
        clearSpeechQueues();
    }

    String spokenText() {
        synchronized (speakLock) {
            return speakSpoken.toString().trim();
        }
    }

    boolean hasStreamActivity() {
        return speechStreamActive || speechOwned || playingStreamClip;
    }

    boolean streamActive() {
        return speechStreamActive;
    }

    boolean isOwned() {
        return speechOwned;
    }

    boolean isPlayingClip() {
        return playingStreamClip;
    }

    java.util.concurrent.atomic.AtomicBoolean synthFlag() {
        return synthWorkerRunning;
    }
}