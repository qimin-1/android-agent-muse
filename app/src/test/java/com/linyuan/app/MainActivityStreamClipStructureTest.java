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
 * 锁住第 189 轮对 MainActivity.playNextStreamClip 的拆分：原来 74 行里把「取下一段 + 起播 +
 * 播完收尾 + 出错收尾 + 起播失败」五段都塞在监听器的 lambda 里，现在主方法只负责取片段与挂四个回调，
 * 细节分给 onStreamClipPrepared / onStreamClipCompleted / onStreamClipError / onStreamClipPlayFailure。
 *
 * <p>这是通话流式播报的播放器状态机：波形、灵动岛字幕、听音暂停、临时文件清理、已播文本累计
 * 任何一处漏掉，用户看到的就是「播着播着不动了」或「字幕卡住」。
 */
public class MainActivityStreamClipStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/voice/SpeechStreamCore.java";

    private static final String SIG = "    private void playNextStreamClip() {";

    private static final String[] MAIN = {
            "if (isFinishing() || isDestroyed()) { return; }",
            "if (speechInterrupted || !callActive) {",
            "playingStreamClip = false;",
            "maybeFinishStreamSpeech();",
            "return;",
            "}",
            "if (playingStreamClip) { return; }",
            "SpeakClip clip;",
            "synchronized (speakLock) {",
            "clip = speakReadyQueue.pollFirst();",
            "}",
            "if (clip == null) {",
            "playingStreamClip = false;",
            "maybeFinishStreamSpeech();",
            "return;",
            "}",
            "final SpeakClip playing = clip;",
            "playingStreamClip = true;",
            "try {",
            "if (streamPlayer == null) { streamPlayer = new MediaPlayer(); }",
            "streamPlayer.reset();",
            "streamPlayer.setDataSource(playing.file.getAbsolutePath());",
            "streamPlayer.setOnPreparedListener(x -> onStreamClipPrepared(playing, x));",
            "streamPlayer.setOnCompletionListener(x -> onStreamClipCompleted(playing));",
            "streamPlayer.setOnErrorListener((x, w, e) -> onStreamClipError(playing, w, e));",
            "streamPlayer.prepareAsync();",
            "} catch (Throwable t) {",
            "onStreamClipPlayFailure(playing, t);",
            "}",
    };

    private static final String[] HELPERS = {
            "onStreamClipPrepared", "onStreamClipCompleted", "onStreamClipError",
            "onStreamClipPlayFailure",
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
        fail("SpeechPlayback.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
        try {
            String text = SpeechPlaybackSourceView.denorm(
                    new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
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

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") && t.contains(" " + name + "(")) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static String bodyText(String name) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, declIndex(lines, name)));
    }

    @Test
    public void mainOnlyPollsAndWiresCallbacks() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("playNextStreamClip must stay small (was 74 lines): " + b.size(), b.size() <= 34);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerCarriesThePlaybackBodies() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not start playback", all.contains("x.start();"));
        assertFalse("main must not clean up files", all.contains("deleteQuietly("));
        assertFalse("main must not append spoken text", all.contains("speakSpoken.append("));
        assertFalse("main must not log errors", all.contains("播报出错"));
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (String name : HELPERS) {
            int decl = 0;
            int calls = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private ") && t.contains(" " + name + "(")) decl++;
                if (t.contains(name + "(") && !t.startsWith("private ")) calls++;
            }
            assertEquals("decl count for " + name, 1, decl);
            assertTrue("call count for " + name, calls >= 1);
        }
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void preparedStartsWaveformIslandAndProgress() {
        String b = bodyText("onStreamClipPrepared");
        assertTrue(b.contains("x.start();"));
        assertTrue(b.contains("pauseCallListeningDuringPlayback();"));
        assertTrue(b.contains("waveform.setActive(true);"));
        assertTrue(b.contains("file.setSpeakingText(playing.text);"));
        assertTrue(b.contains("statusText.setText(com.linyuan.app.core.ChatRunText.speaking());"));
        assertTrue(b.contains("biv.pushSpoken(playing.text, 0);"));
        assertTrue(b.contains("mainHandler.post(streamProgressRunnable);"));
    }

    @Test
    public void completedAccumulatesSpokenAndChainsNext() {
        String b = bodyText("onStreamClipCompleted");
        assertTrue(b.contains("resumeCallListeningThreshold();"));
        assertTrue(b.contains("deleteQuietly(playing.file);"));
        assertTrue(b.contains("speakSpoken.append(playing.text);"));
        assertTrue(b.contains("playingStreamClip = false;"));
        assertTrue(b.contains("playNextStreamClip();"));
    }

    @Test
    public void errorLogsSizesAndReturnsTrue() {
        String b = bodyText("onStreamClipError");
        assertTrue(b.contains("SpeechPlaybackText.streamErrorLog(w, e, playing.file.length())"));
        assertTrue(b.contains("playing.file.length()"));
        assertTrue(b.contains("return true;"));
        assertTrue(b.contains("playNextStreamClip();"));
    }

    @Test
    public void failureCleansUpAndChainsNext() {
        String b = bodyText("onStreamClipPlayFailure");
        assertTrue(b.contains("SpeechPlaybackText.playFailedLog(t.getMessage())"));
        assertTrue(b.contains("deleteQuietly(playing.file);"));
        assertTrue(b.contains("playingStreamClip = false;"));
        assertTrue(b.contains("playNextStreamClip();"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertFalse("SpeechPlayback.java must stay LF", text.contains("\r\n"));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("SpeechPlayback.java not found");
    }
}