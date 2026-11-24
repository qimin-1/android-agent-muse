package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 200 轮对 MainActivity.initTts 的拆分：原来 60 行把「引擎初始化 → 设中文 → 设速 → 挂播报进度
 * 监听（三个回调体）」全裹在 TextToSpeech 的构造 lambda 里，现在构造只留一行，初始化与三种播报事件
 * 分给五个方法，监听器本体只做转发。
 *
 * <p>播报收尾决定「🔊 保存」与「回放」是否落库/复位：save_ 要把临时音频路径写进消息、replay_ 要复位
 * playingMessageId，任何一支漏掉，用户点保存后重开就找不到音频。
 */
public class MainActivityTtsInitStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/voice/VoiceInputFlow.java";

    private static final String SIG = "    public void initTts() {";

    private static final String SIG_INIT = "    private void handleTtsInit(int status) {";

    private static final String SIG_LISTENER = "    private UtteranceProgressListener createTtsProgressListener() {";

    private static final String SIG_START = "    private void handleTtsStart() {";

    private static final String SIG_DONE = "    private void handleTtsDone(String utteranceId) {";

    private static final String SIG_ERROR = "    private void handleTtsError(String utteranceId) {";

    private static final String[] MAIN = {
            "tts = new TextToSpeech(host.activity(), this::handleTtsInit);",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            List<String> out = new ArrayList<String>();
            for (String line : text.split("\n", -1)) {
                out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
            }
            return out;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int signatureAt(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int countOf(String text, String needle) {
        int n = 0;
        int from = 0;
        while (true) {
            int at = text.indexOf(needle, from);
            if (at < 0) return n;
            n++;
            from = at + needle.length();
        }
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainIsOneConstruction() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("initTts must stay tiny (was 60 lines): " + b.size(), b.size() <= 5);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerCarriesInitOrCallbacks() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not set language", all.contains("setLanguage("));
        assertFalse("main must not build the listener", all.contains("new UtteranceProgressListener()"));
        assertFalse("main must not touch prefs", all.contains("applyTtsRate("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_INIT, SIG_LISTENER, SIG_START, SIG_DONE, SIG_ERROR}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void initKeepsLanguageCheckAndFailureBranches() {
        String b = bodyText(SIG_INIT);
        assertTrue(b.contains("if (status == TextToSpeech.SUCCESS) {"));
        assertTrue(b.contains("int result = tts.setLanguage(Locale.CHINESE);"));
        assertTrue(b.contains("if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {"));
        assertTrue(b.contains("ttsReady = false;"));
        assertTrue(b.contains("host.toast(FeatureGateText.noChineseVoice());"));
        assertTrue(b.contains("ttsReady = true;"));
        assertTrue(b.contains("applyTtsRate();"));
        assertTrue(b.contains("tts.setOnUtteranceProgressListener(createTtsProgressListener());"));
        assertTrue(b.contains("host.toast(FeatureGateText.ttsInitFailed());"));
    }

    @Test
    public void listenerAdapterForwardsThreeEvents() {
        String b = bodyText(SIG_LISTENER);
        assertTrue(b.contains("return new UtteranceProgressListener() {"));
        assertEquals("must keep three callbacks", 3, countOf(b, "public void on"));
        assertTrue(b.contains("handleTtsStart();"));
        assertTrue(b.contains("handleTtsDone(utteranceId);"));
        assertTrue(b.contains("handleTtsError(utteranceId);"));
    }

    @Test
    public void startShowsPlayingAndLightsWaveform() {
        String b = bodyText(SIG_START);
        assertTrue(b.contains("host.status().setText(TtsStatusText.playing());"));
        assertTrue(b.contains("if (host.waveform() != null) {"));
        assertTrue(b.contains("host.waveform().setActive(true);"));
    }

    @Test
    public void doneKeepsSaveReplayAndDefaultBranches() {
        String b = bodyText(SIG_DONE);
        assertTrue(b.contains("if (!host.alive()) {"));
        assertTrue(b.contains("if (host.waveform() != null) {"));
        assertTrue(b.contains("host.waveform().setActive(false);"));
        assertTrue(b.contains("TtsUtterance.isSave(utteranceId)"));
        assertTrue(b.contains("TtsUtterance.messageId(utteranceId)"));
        assertTrue(b.contains("String path = pendingAudio.remove(messageId);"));
        assertTrue(b.contains("host.db().updateAudioPath(messageId, path);"));
        assertTrue(b.contains("host.renderAllMessages();"));
        assertTrue(b.contains("host.status().setText(TtsStatusText.saveDone());"));
        assertTrue(b.contains("TtsUtterance.isReplay(utteranceId)"));
        assertTrue(b.contains("host.markPlaybackIdle();"));
        assertTrue(b.contains("host.status().setText(TtsStatusText.replayDone());"));
        assertTrue(b.contains("host.status().setText(TtsStatusText.answerDone());"));
        assertTrue(b.contains("host.maybeAutoContinue();"));
    }

    @Test
    public void errorKeepsSaveCleanup() {
        String b = bodyText(SIG_ERROR);
        assertTrue(b.contains("if (host.waveform() != null) {"));
        assertTrue(b.contains("host.waveform().setActive(false);"));
        assertTrue(b.contains("pendingAudio.remove(TtsUtterance.messageId(utteranceId));"));
        assertTrue(b.contains("host.status().setText(TtsStatusText.error(true));"));
        assertTrue(b.contains("host.status().setText(TtsStatusText.error(false));"));
    }

    @Test
    public void fileKeepsOneConsistentLineEnding() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    int crlf = text.split("\r\n", -1).length - 1;
                    int lf = text.split("\n", -1).length - 1;
                    if (crlf > 0) assertEquals("no bare LF lines allowed when CRLF is used", crlf, lf);
                    else assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("VoiceInputFlow.java not found");
    }
}