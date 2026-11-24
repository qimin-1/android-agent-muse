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
 * 锁住第 199 轮对 MainActivity.initRecognizer 的拆分：原来 68 行把创建识别器 + 一个九方法的匿名
 * RecognitionListener（每个回调体 3~10 行）全塞在一条方法里，现在主方法只创建与挂监听，
 * 适配器只做转发，五个有内容的回调各成私有方法。
 *
 * <p>语音入口的行为点：开始听的双处提示、结束/出错都要熄波形并清 isListening、最终结果空白要提示重试、
 * 中间结果只更新字幕。任何一处漏掉，用户会看到「一直显示正在听」或「说完没反应」。
 */
public class MainActivityRecognizerStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/voice/VoiceInputFlow.java";

    private static final String SIG = "    public void initRecognizer() {";

    private static final String SIG_ADAPTER = "    private RecognitionListener createRecognitionListener() {";

    private static final String SIG_READY = "    private void handleSpeechReady() {";

    private static final String SIG_END = "    private void handleSpeechEnd() {";

    private static final String SIG_ERROR = "    private void handleSpeechError(int error) {";

    private static final String SIG_RESULTS = "    private void handleSpeechResults(Bundle results) {";

    private static final String SIG_PARTIAL = "    private void handleSpeechPartial(Bundle partialResults) {";

    private static final String[] MAIN = {
            "recognizer = SpeechRecognizer.createSpeechRecognizer(host.activity());",
            "if (recognizer == null) {",
            "return;",
            "}",
            "recognizer.setRecognitionListener(createRecognitionListener());",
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
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int countOf(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) if (l.contains(needle)) n++;
        return n;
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
    public void mainOnlyCreatesAndAttachesTheListener() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("initRecognizer must stay tiny (was 68 lines): " + b.size(), b.size() <= 8);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerCarriesTheCallbacks() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not start a thread", all.contains("runOnUiThread("));
        assertFalse("main must not reset listening", all.contains("isListening = false;"));
        assertFalse("main must not read results", all.contains("bestText("));
    }

    @Test
    public void adapterKeepsAllNineOverridesAndDelegatesFive() {
        String b = bodyText(SIG_ADAPTER);
        assertTrue(b.contains("return new RecognitionListener() {"));
        assertEquals("must keep nine callbacks", 9, countOf(Arrays.asList(b.split("\n")), "public void on"));
        assertTrue(b.contains("handleSpeechReady();"));
        assertTrue(b.contains("handleSpeechEnd();"));
        assertTrue(b.contains("handleSpeechError(error);"));
        assertTrue(b.contains("handleSpeechResults(results);"));
        assertTrue(b.contains("handleSpeechPartial(partialResults);"));
    }

    @Test
    public void helpersFollowTheAdapterInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_ADAPTER);
        for (String sig : new String[]{SIG_READY, SIG_END, SIG_ERROR, SIG_RESULTS, SIG_PARTIAL}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void readyShowsListeningAndLightsTheWaveform() {
        String b = bodyText(SIG_READY);
        assertTrue(b.contains("host.runUi(() -> {"));
        assertTrue(b.contains("host.status().setText(VoiceInputText.listening());"));
        assertTrue(b.contains("if (host.waveform() != null) {"));
        assertTrue(b.contains("host.waveform().setActive(true);"));
        assertTrue(b.contains("host.liveTranscript().setText(VoiceInputText.listening());"));
    }

    @Test
    public void endClearsListeningAndWaveform() {
        String b = bodyText(SIG_END);
        assertTrue(b.contains("isListening = false;"));
        assertTrue(b.contains("if (host.waveform() != null) {"));
        assertTrue(b.contains("host.waveform().setActive(false);"));
    }

    @Test
    public void errorKeepsNoMatchSilence() {
        String b = bodyText(SIG_ERROR);
        assertTrue(b.contains("String message = speechErrorText(error);"));
        assertTrue(b.contains("host.liveTranscript().setText(message);"));
        assertTrue(b.contains("host.status().setText(VoiceInputText.stopped());"));
        assertTrue(b.contains("if (error != SpeechRecognizer.ERROR_NO_MATCH) {"));
        assertTrue(b.contains("host.toast(message);"));
    }

    @Test
    public void resultsSendTheTextOrAskAgain() {
        String b = bodyText(SIG_RESULTS);
        assertTrue(b.contains("String text = bestText(results);"));
        assertTrue(b.contains("if (!text.trim().isEmpty()) {"));
        assertTrue(b.contains("host.liveTranscript().setText(\"\");"));
        assertTrue(b.contains("host.handleUserText(text.trim());"));
        assertTrue(b.contains("host.liveTranscript().setText(VoiceInputText.noMatchRetry());"));
    }

    @Test
    public void partialOnlyUpdatesTheCaption() {
        String b = bodyText(SIG_PARTIAL);
        assertTrue(b.contains("String text = bestText(partialResults);"));
        assertTrue(b.contains("host.liveTranscript().setText(text.trim());"));
        assertFalse("partial must not send", b.contains("host.handleUserText("));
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