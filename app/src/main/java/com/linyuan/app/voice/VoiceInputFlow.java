package com.linyuan.app.voice;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.FeatureGateText;
import com.linyuan.app.core.SpeechErrorText;
import com.linyuan.app.core.TtsRate;
import com.linyuan.app.core.TtsStatusText;
import com.linyuan.app.core.TtsUtterance;
import com.linyuan.app.core.VoiceInputText;
import com.linyuan.app.data.AppDatabase;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 语音输入与 TTS 引擎（r639 从 MainActivity 外提）：系统识别器的创建/回调、录音与云转写、
 * 权限请求、TTS 初始化与三种播报事件。
 *
 * <p>识别回调只做转发，具体处理按「开始/结束/出错/结果/中间结果」五个方法；播报的 save_ 分支
 * 要把临时音频路径写回消息并重渲染，replay_ 要复位播放态。宿主只提供控件、设置、库与线程跳板。
 */
public final class VoiceInputFlow {

    public interface Host {
        Activity activity();

        AppSettings settings();

        AppDatabase db();

        /** 主状态行。 */
        TextView status();

        /** 实时字幕行。 */
        TextView liveTranscript();

        com.linyuan.app.ui.WaveformView waveform();

        boolean isGenerating();

        boolean alive();

        void runUi(Runnable r);

        void bg(Runnable r);

        void toast(String text);

        void handleUserText(String text);

        void renderAllMessages();

        void markPlaybackIdle();

        void maybeAutoContinue();

        void callSessionStartListening();

        boolean callSessionActive();

        int checkPermission(String permission);

        void requestPermissions(String[] permissions, int code);

        /** 录音权限的请求码（与宿主的 onRequestPermissionsResult 分发一致）。 */
        int recordAudioRequestCode();
    }

    private final Host host;

    private SpeechRecognizer recognizer;
    private boolean isListening = false;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean cloudAsrEnabled = false;
    private MediaRecorder recorder;
    private File pendingRecording;
    private final ConcurrentHashMap<Long, String> pendingAudio = new ConcurrentHashMap<>();

    public VoiceInputFlow(Host host) {
        this.host = host;
    }

    public void initRecognizer() {
        recognizer = SpeechRecognizer.createSpeechRecognizer(host.activity());

        if (recognizer == null) {
            return;
        }
        recognizer.setRecognitionListener(createRecognitionListener());
    }

    /** 系统语音识别回调：适配器只做转发，具体处理按事件拆在下面五个方法里。 */
    private RecognitionListener createRecognitionListener() {
        return new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                handleSpeechReady();
            }

            @Override
            public void onBeginningOfSpeech() {
            }

            @Override
            public void onRmsChanged(float rmsdB) {
            }

            @Override
            public void onBufferReceived(byte[] buffer) {
            }

            @Override
            public void onEndOfSpeech() {
                handleSpeechEnd();
            }

            @Override
            public void onError(int error) {
                handleSpeechError(error);
            }

            @Override
            public void onResults(Bundle results) {
                handleSpeechResults(results);
            }

            @Override
            public void onPartialResults(Bundle partialResults) {
                handleSpeechPartial(partialResults);
            }

            @Override
            public void onEvent(int eventType, Bundle params) {
            }
        };
    }

    /** 开始收音：状态行与实时字幕都显示「正在听…」，波形点亮。 */
    private void handleSpeechReady() {
        host.runUi(() -> {
            host.status().setText(VoiceInputText.listening());
            if (host.waveform() != null) {
                host.waveform().setActive(true);
            }
            host.liveTranscript().setText(VoiceInputText.listening());
        });
    }

    /** 收音结束：清监听标志并熄灭波形（结果/错误分支也会各自再清一次）。 */
    private void handleSpeechEnd() {
        isListening = false;
        if (host.waveform() != null) {
            host.waveform().setActive(false);
        }
    }

    /** 识别出错：除「没匹配到」之外都弹提示，状态行统一改成「语音已停止」。 */
    private void handleSpeechError(int error) {
        isListening = false;
        if (host.waveform() != null) {
            host.waveform().setActive(false);
        }
        String message = speechErrorText(error);
        host.liveTranscript().setText(message);
        host.status().setText(VoiceInputText.stopped());
        if (error != SpeechRecognizer.ERROR_NO_MATCH) {
            host.toast(message);
        }
    }

    /** 最终结果：有文字就送进主对话，空白则提示重试。 */
    private void handleSpeechResults(Bundle results) {
        isListening = false;
        if (host.waveform() != null) {
            host.waveform().setActive(false);
        }
        String text = bestText(results);
        if (!text.trim().isEmpty()) {
            host.liveTranscript().setText("");
            host.handleUserText(text.trim());
        } else {
            host.liveTranscript().setText(VoiceInputText.noMatchRetry());
        }
    }

    /** 中间结果：只刷新实时字幕，不触发发送。 */
    private void handleSpeechPartial(Bundle partialResults) {
        String text = bestText(partialResults);
        if (!text.trim().isEmpty()) {
            host.liveTranscript().setText(text.trim());
        }
    }

    public void initTts() {
        tts = new TextToSpeech(host.activity(), this::handleTtsInit);
    }

    /** 引擎初始化：中文不可用就禁用朗读，否则就绪并按设置设速、挂播报进度监听。 */
    private void handleTtsInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            int result = tts.setLanguage(Locale.CHINESE);
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                ttsReady = false;
                host.toast(FeatureGateText.noChineseVoice());
                return;
            }
            ttsReady = true;
            applyTtsRate();
            tts.setOnUtteranceProgressListener(createTtsProgressListener());
        } else {
            ttsReady = false;
            host.toast(FeatureGateText.ttsInitFailed());
        }
    }

    /** 播报进度：适配器只转发，三种事件各一个方法。 */
    private UtteranceProgressListener createTtsProgressListener() {
        return new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
                handleTtsStart();
            }

            @Override
            public void onDone(String utteranceId) {
                handleTtsDone(utteranceId);
            }

            @Override
            public void onError(String utteranceId) {
                handleTtsError(utteranceId);
            }
        };
    }

    /** 开始播报：状态行提示并点亮波形。 */
    private void handleTtsStart() {
        host.runUi(() -> {
            host.status().setText(TtsStatusText.playing());
            if (host.waveform() != null) {
                host.waveform().setActive(true);
            }
        });
    }

    /** 播报完成：save_ 落音频路径并重渲染，replay_ 回放结束，其余按「回答完成」收尾。 */
    private void handleTtsDone(String utteranceId) {
        host.runUi(() -> {
            if (!host.alive()) {
                return;
            }
            if (host.waveform() != null) {
                host.waveform().setActive(false);
            }
            if (TtsUtterance.isSave(utteranceId)) {
                long messageId = TtsUtterance.messageId(utteranceId);
                String path = pendingAudio.remove(messageId);
                if (path != null) {
                    host.db().updateAudioPath(messageId, path);
                    host.renderAllMessages();
                    host.status().setText(TtsStatusText.saveDone());
                }
            } else if (TtsUtterance.isReplay(utteranceId)) {
                host.markPlaybackIdle();
                host.status().setText(TtsStatusText.replayDone());
            } else {
                host.status().setText(TtsStatusText.answerDone());
            }
            host.maybeAutoContinue();
        });
    }

    /** 播报失败：熄波形，save_ 清掉待存音频并提示仍可看文字。 */
    private void handleTtsError(String utteranceId) {
        host.runUi(() -> {
            if (host.waveform() != null) {
                host.waveform().setActive(false);
            }
            if (TtsUtterance.isSave(utteranceId)) {
                pendingAudio.remove(TtsUtterance.messageId(utteranceId));
                host.status().setText(TtsStatusText.error(true));
            } else {
                host.status().setText(TtsStatusText.error(false));
            }
        });
    }

    public void applyTtsRate() {
        if (tts == null) {
            return;
        }
        tts.setSpeechRate(TtsRate.of(host.settings().rate));
    }

    public void stopTts() {
        if (tts != null) {
            tts.stop();
        }
    }

    public void requestAudioPermissionIfNeeded() {
        List<String> wanted = new ArrayList<>();
        if (host.checkPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            wanted.add(Manifest.permission.RECORD_AUDIO);
        }

        if (Build.VERSION.SDK_INT >= 33
                && host.checkPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            wanted.add("android.permission.POST_NOTIFICATIONS");
        }
        if (!wanted.isEmpty()) {
            host.requestPermissions(wanted.toArray(new String[0]), host.recordAudioRequestCode());
        }
    }

    /** 宿主把录音权限的结果转进来：拿到就接着听，拒绝就提示。 */
    public void handleRecordAudioPermission(String[] permissions, int[] grantResults) {
        if (permissions == null) {
            return;
        }
        for (int i = 0; i < permissions.length; i++) {
            if (Manifest.permission.RECORD_AUDIO.equals(permissions[i])) {
                if (grantResults.length > i && grantResults[i] == PackageManager.PERMISSION_GRANTED) {

                    if (host.callSessionActive()) {
                        host.callSessionStartListening();
                    }
                } else {
                    host.toast(FeatureGateText.micPermission());
                }
                break;
            }
        }
    }

    public Intent buildRecognizerIntent() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,
                host.settings().language == null ? "zh-CN" : host.settings().language);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, host.activity().getPackageName());
        return intent;
    }

    public void startListening() {
        if (host.isGenerating()) {
            host.toast(FeatureGateText.busyCannotSpeak());
            return;
        }
        if (isListening) {
            return;
        }
        if (host.checkPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestAudioPermissionIfNeeded();
            return;
        }
        if (SpeechRecognizer.isRecognitionAvailable(host.activity())) {
            startSystemListening();
            return;
        }
        startCloudRecording();
    }

    private void startSystemListening() {
        if (recognizer == null) {
            return;
        }
        try {
            isListening = true;
            cloudAsrEnabled = false;
            if (host.waveform() != null) {
                host.waveform().setActive(true);
            }
            host.liveTranscript().setText(VoiceInputText.listening());
            recognizer.startListening(buildRecognizerIntent());
        } catch (Exception e) {
            isListening = false;
            if (host.waveform() != null) {
                host.waveform().setActive(false);
            }
            host.toast(VoiceInputText.startFailed(e.getMessage()));
        }
    }

    private void startCloudRecording() {

        host.toast(VoiceInputText.imeOnly());
    }

    public void stopListening() {
        if (cloudAsrEnabled) {
            stopCloudRecordingAndTranscribe();
            return;
        }
        if (!isListening) {
            return;
        }
        isListening = false;
        if (host.waveform() != null) {
            host.waveform().setActive(false);
        }
        try {
            recognizer.stopListening();
        } catch (Exception ignored) {
        }
    }

    private void stopCloudRecordingAndTranscribe() {
        cloudAsrEnabled = false;
        isListening = false;
        if (host.waveform() != null) {
            host.waveform().setActive(false);
        }
        if (recorder == null) {
            return;
        }
        try {
            recorder.stop();
        } catch (Exception ignored) {
        }
        recorder.release();
        recorder = null;
        final File audioFile = pendingRecording;
        pendingRecording = null;
        if (audioFile == null || !audioFile.exists()) {
            return;
        }
        host.liveTranscript().setText(VoiceInputText.transcribing());
        host.bg(() -> {
            try {
                String text = AiClient.transcribeWav(host.settings(), audioFile);
                audioFile.delete();
                host.runUi(() -> {
                    if (!text.trim().isEmpty()) {
                        host.handleUserText(text.trim());
                    } else {
                        host.toast(VoiceInputText.noText());
                    }
                });
            } catch (Exception e) {
                audioFile.delete();
                host.runUi(() -> {
                    host.toast(VoiceInputText.transcribeFailed(e.getMessage()));
                    host.liveTranscript().setText(VoiceInputText.transcribeFailedStatus());
                });
            }
        });
    }
    private void cancelCloudRecording() {

        cloudAsrEnabled = false;
        isListening = false;
        if (host.waveform() != null) {
            host.waveform().setActive(false);
        }
        if (recorder != null) {
            try { recorder.stop(); } catch (Exception ignored) {}
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }
        if (pendingRecording != null) {
            pendingRecording.delete();
            pendingRecording = null;
        }
        if (host.liveTranscript() != null) {
            host.liveTranscript().setText("");
        }
    }

    private String bestText(Bundle results) {
        List<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return matches == null || matches.isEmpty() ? "" : matches.get(0);
    }

    private String speechErrorText(int error) {
        return SpeechErrorText.describe(error);
    }

    /** 退到后台：云录音直接取消，系统识别器 cancel 掉。 */
    public void onPause() {
        if (cloudAsrEnabled) {
            cancelCloudRecording();
        } else if (isListening && recognizer != null) {
            isListening = false;
            if (host.waveform() != null) {
                host.waveform().setActive(false);
            }
            try { recognizer.cancel(); } catch (Exception ignored) {}
        }
    }

    /** 销毁：识别器与 TTS 引擎释放。 */
    public void shutdown() {
        if (recognizer != null) {
            recognizer.destroy();
        }
        if (tts != null) {
            tts.shutdown();
        }
    }
}