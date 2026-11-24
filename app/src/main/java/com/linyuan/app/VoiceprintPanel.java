package com.linyuan.app;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.Button;
import android.widget.TextView;

import com.linyuan.app.core.VoiceprintText;
import com.linyuan.app.voice.VoiceActivityDetector;
import com.linyuan.app.voice.VoiceprintManager;

import java.io.File;

/**
 * 「声纹」板块：录入三句取平均、阈值自适应、测试比对与清除
 * （L-011 从 MainActivity 外提；宿主字段与后台工具仍走 {@code a.*}）。
 */
final class VoiceprintPanel {

    private final MainActivity a;

    private static final int VR_ENROLL_SAMPLES = 3;

    private TextView vrStatusText;
    private Button vrEnrollButton;
    private Button vrTestButton;
    private Button vrClearButton;
    private VoiceActivityDetector vrCaptureVad;
    private boolean vrCapturing;
    private final java.util.List<float[]> vrEnrollSamples = new java.util.ArrayList<>();
    private Runnable vrTimeoutRunnable;

    VoiceprintPanel(MainActivity a) { this.a = a; }

    /** 绑定声纹区的四个控件；开关与阈值输入仍留在 MainActivity。 */
    void bind() {
        vrStatusText = a.findViewById(R.id.vrStatusText);
        vrEnrollButton = a.findViewById(R.id.vrEnrollButton);
        vrTestButton = a.findViewById(R.id.vrTestButton);
        vrClearButton = a.findViewById(R.id.vrClearButton);
        if (vrEnrollButton != null) vrEnrollButton.setOnClickListener(v -> startVrCapture(true));
        if (vrTestButton != null) vrTestButton.setOnClickListener(v -> startVrCapture(false));
        if (vrClearButton != null) vrClearButton.setOnClickListener(v -> clearVoiceprint());
    }

    /** 自检结果：只更新那一行状态文本。 */
    void showSelfCheck(String r) {
        if (vrStatusText != null) vrStatusText.setText(com.linyuan.app.core.VoiceprintText.selfCheckStatus(r));
    }

    /** 开关/阈值或档案变化后刷新状态行。 */
    void updateStatus() { updateVrStatusText(); }

    /** 通话开始或页面退出：停采集、撤超时任务。 */
    void cancelForCall() {
        vrCapturing = false;
        if (vrTimeoutRunnable != null) {
            a.mainHandler.removeCallbacks(vrTimeoutRunnable);
            vrTimeoutRunnable = null;
        }
        if (vrCaptureVad != null) {
            try { vrCaptureVad.stop(); } catch (Exception ignored) {}
            vrCaptureVad = null;
        }
    }

    private void updateVrStatusText() {
        if (vrStatusText == null) return;
        boolean en = a.settings.voiceprintEnrolled && !a.isBlank(a.settings.voiceprintEmbedding);
        vrStatusText.setText(com.linyuan.app.core.VoiceprintText.statusLabel(en, a.settings.voiceprintThreshold));
        if (vrClearButton != null) vrClearButton.setEnabled(en);
        if (vrTestButton != null) vrTestButton.setEnabled(en);
    }

    private void startVrCapture(final boolean enroll) {
        if (vrCapturing) { a.toast(com.linyuan.app.core.VoiceprintText.busyRecording()); return; }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && a.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            a.requestAudioPermissionIfNeeded();
            a.toast(com.linyuan.app.core.VoiceprintText.micPermission());
            return;
        }
        vrCapturing = true;
        vrEnrollSamples.clear();
        if (vrEnrollButton != null) vrEnrollButton.setEnabled(false);
        if (vrTestButton != null) vrTestButton.setEnabled(false);
        if (vrClearButton != null) vrClearButton.setEnabled(false);

        if (vrEnrollButton != null) vrEnrollButton.setText(enroll ? com.linyuan.app.core.VoiceprintText.recordingButton() : vrEnrollButton.getText());
        if (vrTestButton != null) vrTestButton.setText(enroll ? com.linyuan.app.core.VoiceprintText.recordingButton() : vrTestButton.getText());
        if (vrStatusText != null) vrStatusText.setText(
                com.linyuan.app.core.VoiceprintText.capturePrompt(enroll));
        beginVrVad(enroll);
    }

    private void beginVrVad(final boolean enroll) {
        final boolean[] handed = {false};
        vrCaptureVad = new VoiceActivityDetector(a, new VoiceActivityDetector.Listener() {
            @Override public void onSpeechStart() {
                handleVrSpeechStart();
            }
            @Override public void onSpeechEnd(File wavFile, long durationMs) {
                handleVrSpeechEnd(enroll, handed, wavFile, durationMs);
            }
            @Override public void onRejected(String reason) {
                handleVrRejected(reason);
            }
            @Override public void onError(String message) {
                handleVrError(enroll, handed, message);
            }
            @Override public void onLevel(double level) {
            }
        });
        vrCaptureVad.start();
        scheduleVrTimeout(enroll);
    }

    private void handleVrSpeechStart() {
        if (vrStatusText != null) vrStatusText.setText(com.linyuan.app.core.VoiceprintText.listening());
    }

    private void handleVrSpeechEnd(boolean enroll, boolean[] handed, File wavFile, long durationMs) {
        if (handed[0]) { wavFile.delete(); return; }
        handed[0] = true;

        if (a.isFinishing() || a.isDestroyed()) {
            try { wavFile.delete(); } catch (Exception ignored) {}
            if (vrCaptureVad != null) {
                try { vrCaptureVad.stop(); } catch (Exception ignored) {}
                vrCaptureVad = null;
            }
            return;
        }
        if (vrCaptureVad != null) vrCaptureVad.stop();
        if (durationMs < 1500) {
            wavFile.delete();
            if (enroll) {
                if (vrStatusText != null) vrStatusText.setText(com.linyuan.app.core.VoiceprintText.tooShort());
                beginVrVad(true);
            } else {
                onVrDone(false, com.linyuan.app.core.VoiceprintText.tooShort());
            }
            return;
        }
        try {

            if (vrStatusText != null) vrStatusText.setText(com.linyuan.app.core.VoiceprintText.analyzing());
            a.bgExecute(() -> processVrSample(enroll, wavFile));
        } catch (java.util.concurrent.RejectedExecutionException rex) {

            try { wavFile.delete(); } catch (Exception ignored) {}
        }
    }

    private void processVrSample(boolean enroll, File wavFile) {
        try {
            float[] emb = a.withTimeout(() -> a.voiceprint.embedding(wavFile), 20000L,
                    com.linyuan.app.core.VoiceprintText.analyzeTimeoutLabel());
            if (emb == null) throw new Exception(com.linyuan.app.core.VoiceprintText.analyzeTimeoutMessage());
            wavFile.delete();
            if (enroll) {
                recordVrEnrollment(emb);
            } else {
                reportVrMatch(emb);
            }
        } catch (Exception e) {
            wavFile.delete();
            onVrDone(enroll, com.linyuan.app.core.VoiceprintText.processingFailed(e.getMessage()));
        }
    }

    private void recordVrEnrollment(final float[] emb) {
        vrEnrollSamples.add(emb);
        int have = vrEnrollSamples.size();
        if (have < VR_ENROLL_SAMPLES) {
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (vrStatusText != null) vrStatusText.setText(com.linyuan.app.core.VoiceprintText.enrollProgress(have, VR_ENROLL_SAMPLES));
                beginVrVad(true);
            });
        } else {
            finalizeEnrollment();
        }
    }

    private void reportVrMatch(float[] emb) {
        float[] ref = VoiceprintManager.decode(a.settings.voiceprintEmbedding);
        float sim = ref == null ? 0f : VoiceprintManager.cosine(emb, ref);
        boolean ok = sim >= a.settings.voiceprintThreshold;
        android.util.Log.i("VC_VOICEPRINT", "test sim=" + sim + " threshold=" + a.settings.voiceprintThreshold);
        onVrDone(false, com.linyuan.app.core.VoiceprintText.matchResult(
                Math.round(sim * 100), ok, a.settings.voiceprintThreshold));
    }

    private void handleVrRejected(String reason) {

        android.util.Log.i("VC_VOICEPRINT", "capture rejected: " + reason);
        if (vrStatusText != null) vrStatusText.setText(com.linyuan.app.core.VoiceprintText.retry(reason));
    }

    private void handleVrError(boolean enroll, boolean[] handed, String message) {
        if (vrStatusText != null) vrStatusText.setText(message);
        if (!handed[0]) { handed[0] = true; onVrDone(enroll, null); }
    }

    private void scheduleVrTimeout(final boolean enroll) {
        if (vrTimeoutRunnable != null) a.mainHandler.removeCallbacks(vrTimeoutRunnable);
        vrTimeoutRunnable = () -> {
            if (vrCapturing && vrCaptureVad != null) {
                vrCaptureVad.stop();
                if (enroll && !vrEnrollSamples.isEmpty()) {

                    finalizeEnrollment();
                } else {
                    onVrDone(enroll, com.linyuan.app.core.VoiceprintText.noSpeech());
                }
            }
        };
        a.mainHandler.postDelayed(vrTimeoutRunnable, 25000);
    }

    private void finalizeEnrollment() {
        if (vrEnrollSamples.isEmpty()) { onVrDone(true, com.linyuan.app.core.VoiceprintText.noSamples()); return; }
        float[] mean = VoiceprintManager.average(vrEnrollSamples);

        float minSim = 1f;
        for (float[] s : vrEnrollSamples) {
            float sim = VoiceprintManager.cosine(s, mean);
            if (sim < minSim) minSim = sim;
        }

        double thr = Math.max(0.45, Math.min(0.58, minSim - 0.15));
        int n = vrEnrollSamples.size();
        a.settings.voiceprintEmbedding = VoiceprintManager.encode(mean);
        a.settings.voiceprintEnrolled = true;
        a.settings.voiceprintThreshold = thr;
        a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE).edit()
                .putString("voiceprintEmbedding", a.settings.voiceprintEmbedding)
                .putBoolean("voiceprintEnrolled", true)
                .putFloat("voiceprintThreshold", (float) thr)
                .apply();
        vrEnrollSamples.clear();
        android.util.Log.i("VC_VOICEPRINT", "enrolled n=" + n + " minSim=" + minSim + " threshold=" + thr);
        String quality = com.linyuan.app.core.VoiceprintText.qualityHint(minSim);
        onVrDone(true, com.linyuan.app.core.VoiceprintText.enrollDone(n, thr, quality));
    }

    private void onVrDone(boolean enroll, String status) {
        a.runOnUiThread(() -> {
            vrCapturing = false;
            if (vrTimeoutRunnable != null) { a.mainHandler.removeCallbacks(vrTimeoutRunnable); vrTimeoutRunnable = null; }

            if (vrCaptureVad != null) {
                try { vrCaptureVad.stop(); } catch (Exception ignored) {}
                vrCaptureVad = null;
            }
            if (vrEnrollButton != null) { vrEnrollButton.setEnabled(true); vrEnrollButton.setText(com.linyuan.app.core.VoiceprintText.enrollButton()); }
            if (vrTestButton != null) { vrTestButton.setEnabled(true); vrTestButton.setText(com.linyuan.app.core.VoiceprintText.testButton()); }
            if (vrClearButton != null) vrClearButton.setEnabled(true);
            updateVrStatusText();
            if (status != null) {
                if (vrStatusText != null) vrStatusText.setText(status);
                a.toast(status);
            }
        });
    }

    private void clearVoiceprint() {
        if (vrCapturing) { a.toast(com.linyuan.app.core.VoiceprintText.busyRecording()); return; }
        a.showStyledConfirm(
                com.linyuan.app.core.DestructiveConfirmText.voiceprintClearTitle(),
                com.linyuan.app.core.DestructiveConfirmText.voiceprintClearBody(),
                com.linyuan.app.core.DestructiveConfirmText.clearButton(), true, () -> {
                    a.settings.voiceprintEnrolled = false;
                    a.settings.voiceprintEmbedding = "";
                    a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE).edit()
                            .putBoolean("voiceprintEnrolled", false)
                            .putString("voiceprintEmbedding", "")
                            .apply();
                    updateVrStatusText();
                    a.toast(com.linyuan.app.core.VoiceprintText.cleared());
                });
    }

}
