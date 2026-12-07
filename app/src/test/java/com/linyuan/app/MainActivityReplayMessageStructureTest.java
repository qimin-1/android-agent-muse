package com.linyuan.app;

import static org.junit.Assert.assertEquals;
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
 * 锁住 MainActivity 的回放选路（第 169 轮把 replayMessage 里的暂停 / 续播 / 文件回放 / 合成兜底
 * 搬成 pauseReplay / resumeReplay / refreshSpeakingText / startFilePlayback / playSynthesized）。
 *
 * <p>这段逻辑只在用户点气泡上的「回放」时才跑：暂停分支丢了进度、续播丢了朗读文本、
 * 文件回放少了完成收尾，都是要靠耳朵才能发现的问题。这里钉的是**三条早退分支的顺序、
 * 五个 helper 的委托次数与每段关键落点**。
 */
public class MainActivityReplayMessageStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/voice/SpeechFileCore.java";
    private static final String SIG = "    public void replayMessage(AppDatabase.MessageItem item) {";

    private static final String[] HELPER_SIGS = {
        "    private void pauseReplay(AppDatabase.MessageItem item) {",
        "    private void resumeReplay(AppDatabase.MessageItem item) {",
        "    private void refreshSpeakingText(AppDatabase.MessageItem item) {",
        "    private void startFilePlayback(AppDatabase.MessageItem item) {",
        "    private void playSynthesized(AppDatabase.MessageItem item) {",
    };

    private static final int[] CALLS = {1, 1, 2, 1, 1};

    private static final String[] ALLOWED = {
        "if (stream.streamActive() || stream.isOwned() || stream.isPlayingClip() || stream.synthFlag().get()) {",
        "abortStreamingSpeech();",
        "if (playingMessageId == item.id && mediaPlayer != null && mediaPlayer.isPlaying()) {",
        "pauseReplay(item);",
        "return;",
        "if (playingMessageId == item.id && mediaPlayer != null && playbackPaused) {",
        "resumeReplay(item);",
        "stopPlayback();",
        "playingMessageId = item.id;",
        "playbackPaused = false;",
        "refreshSpeakingText(item);",
        "if (item.audioPath != null && new File(item.audioPath).exists()) {",
        "startFilePlayback(item);",
        "} else {",
        "playSynthesized(item);",
        "}",
    };

    private static final String[][] REQUIRED = {
        {
            "pausePositionMs = mediaPlayer.getCurrentPosition();",
            "mediaPlayer.pause();",
            "playbackPaused = true;",
            "statusText.setText(SpeechPlaybackText.statusPaused());",
            "ui.refresh();",
        },
        {
            "mediaPlayer.start();",
            "playbackPaused = false;",
            "statusText.setText(SpeechPlaybackText.statusResume());",
            "ui.refresh();",
            "startPlaybackProgress();",
            "if (currentSpeakingText == null) { refreshSpeakingText(item); }",
        },
        {
            "try {",
            "currentSpeakingText = cleanForSpeech(",
            "AiClient.stripMarkersPublic(item.content).trim());",
            "} catch (Throwable ignored) { }",
        },
        {
            "statusText.setText(SpeechPlaybackText.statusReplaying());",
            "mediaPlayer = new MediaPlayer();",
            "mediaPlayer.setDataSource(item.audioPath);",
            "mediaPlayer.setOnPreparedListener(mp -> {",
            "if (waveform != null) waveform.setActive(true);",
            "startPlaybackProgress();",
            "mediaPlayer.setOnCompletionListener(mp -> {",
            "statusText.setText(SpeechPlaybackText.statusReplayDone());",
            "ui.finish(item.id);",
            "resumeCallListeningThreshold();",
            "mediaPlayer.setOnErrorListener((mp, what, extra) -> {",
            "statusText.setText(SpeechPlaybackText.audioFileUnplayable());",
            "return true;",
            "mediaPlayer.prepareAsync();",
            "statusText.setText(SpeechPlaybackText.audioPlayFailed(e.getMessage()));",
            "stopPlayback();",
        },
        {
            "String speakText = AiClient.stripMarkersPublic(item.content).trim();",
            "if (speakText.isEmpty()) {",
            "toast(SpeechPlaybackText.noSpeakableText());",
            "playingMessageId = -1;",
            "return;",
            "}",
            "synthesizeAndPlay(item.id, speakText);",
        },
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return cache = readLines(f2);
            dir = dir.getParentFile();
        }
        fail("SpeechPlayback.java not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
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

    private static List<String> bodyOf(List<String> lines, String sig) {
        int decl = lines.indexOf(sig);
        assertTrue("method not found: " + sig.trim(), decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static int countCalls(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) {
            if (l.contains(needle) && !l.trim().startsWith("private ")) n++;
        }
        return n;
    }

    private static String nameOf(String sig) {
        String head = sig.trim();
        head = head.substring(0, head.indexOf('('));
        return head.substring(head.lastIndexOf(' ') + 1);
    }

    @Test
    public void replayMessageOnlyRoutes() {
        List<String> b = bodyOf(sourceLines(), SIG);
        assertTrue("replayMessage must stay small (was 82 lines): " + b.size(), b.size() <= 28);
        List<String> st = new ArrayList<String>();
        for (String l : b) if (!l.trim().isEmpty()) st.add(l.trim());
        List<String> allowed = Arrays.asList(ALLOWED);
        for (String s : st) {
            assertTrue("unexpected statement in replayMessage: " + s, allowed.contains(s));
        }
        // 20 = 检查器里的 21 条去掉方法末尾那个收尾的 }
        assertEquals("replayMessage statement count changed", 20, st.size());
    }

    @Test
    public void earlyBranchesKeepTheirOrder() {
        List<String> b = bodyOf(sourceLines(), SIG);
        String[] order = {
            "if (stream.streamActive() || stream.isOwned() || stream.isPlayingClip() || stream.synthFlag().get()) {",
            "abortStreamingSpeech();",
            "mediaPlayer.isPlaying()) {",
            "pauseReplay(item);",
            "playbackPaused) {",
            "resumeReplay(item);",
            "stopPlayback();",
            "refreshSpeakingText(item);",
            "new File(item.audioPath).exists()",
            "startFilePlayback(item);",
            "playSynthesized(item);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("branch missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void everyHelperIsDeclaredOnceWithExpectedCalls() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            String name = nameOf(HELPER_SIGS[i]);
            assertEquals("declaration count for " + name, 1, occurrences(lines, "private void " + name + "("));
            assertEquals("call count for " + name, CALLS[i], countCalls(lines, name + "("));
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("replayMessage not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = lines.indexOf(sig);
            assertTrue("helper not found after replayMessage: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void eachHelperKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helper = bodyOf(lines, HELPER_SIGS[i]);
            int from = 0;
            for (String needle : REQUIRED[i]) {
                int at = indexOfFrom(helper, needle, from);
                assertTrue(HELPER_SIGS[i].trim() + " lost or reordered: " + needle, at >= 0);
                from = at + 1;
            }
        }
    }

    @Test
    public void pauseSavesPositionBeforePausing() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[0]);
        int pos = indexOfFrom(b, "pausePositionMs = mediaPlayer.getCurrentPosition();", 0);
        int pause = indexOfFrom(b, "mediaPlayer.pause();", 0);
        int flag = indexOfFrom(b, "playbackPaused = true;", 0);
        int status = indexOfFrom(b, "statusText.setText(SpeechPlaybackText.statusPaused());", 0);
        int ui = indexOfFrom(b, "ui.refresh();", 0);
        assertTrue("先记进度再暂停", pos >= 0 && pause > pos);
        assertTrue("暂停后置标记", flag > pause);
        assertTrue("再写状态与刷新按钮", status > flag && ui > status);
    }

    @Test
    public void resumeRestartsThenRefillsTextLast() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[1]);
        int start = indexOfFrom(b, "mediaPlayer.start();", 0);
        int flag = indexOfFrom(b, "playbackPaused = false;", 0);
        int progress = indexOfFrom(b, "startPlaybackProgress();", 0);
        int text = indexOfFrom(b, "if (currentSpeakingText == null) { refreshSpeakingText(item); }", 0);
        assertTrue("先 start", start >= 0);
        assertTrue("再清暂停标记", flag > start);
        assertTrue("进度条跟上", progress > flag);
        assertTrue("朗读文本补在最后", text > progress);
    }

    @Test
    public void filePlaybackWiresThreeCallbacksBeforePrepare() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[3]);
        int data = indexOfFrom(b, "mediaPlayer.setDataSource(item.audioPath);", 0);
        int prepared = indexOfFrom(b, "mediaPlayer.setOnPreparedListener(mp -> {", 0);
        int completion = indexOfFrom(b, "mediaPlayer.setOnCompletionListener(mp -> {", 0);
        int error = indexOfFrom(b, "mediaPlayer.setOnErrorListener((mp, what, extra) -> {", 0);
        int prepare = indexOfFrom(b, "mediaPlayer.prepareAsync();", 0);
        assertTrue("先设数据源", data >= 0);
        assertTrue("三个监听按 准备→完成→错误 接上", prepared > data && completion > prepared && error > completion);
        assertTrue("最后才 prepareAsync", prepare > error);
        int ok = indexOfFrom(b, "return true;", 0);
        int fail = indexOfFrom(b, "statusText.setText(SpeechPlaybackText.audioPlayFailed(e.getMessage()));", 0);
        assertTrue("错误监听要吞掉（return true）", ok > error);
        assertTrue("catch 里先写失败原因再 stopPlayback", fail > prepare
                && indexOfFrom(b, "stopPlayback();", fail) > fail);
    }

    @Test
    public void synthesizedPathGuardsEmptyText() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[4]);
        int strip = indexOfFrom(b, "String speakText = AiClient.stripMarkersPublic(item.content).trim();", 0);
        int guard = indexOfFrom(b, "if (speakText.isEmpty())", 0);
        int synth = indexOfFrom(b, "synthesizeAndPlay(item.id, speakText);", 0);
        assertTrue("先取正文", strip >= 0);
        assertTrue("空正文直接收工", guard > strip);
        assertTrue("非空才合成", synth > guard);
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), SIG)) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("replayMessage");
        for (String sig : HELPER_SIGS) names.add(nameOf(sig));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    private static int occurrences(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) if (l.contains(needle)) n++;
        return n;
    }

    private static List<Integer> indentOffenders(List<String> lines, String name) {
        int decl = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") || t.startsWith("public ")) {
                if (t.contains(" " + name + "(")) decl = i;
            }
        }
        assertTrue("method not found: " + name, decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        String prev = "";
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            if (t.startsWith("//") || t.startsWith("/*") || t.startsWith("*")) {
                depth += count(l, '{') - count(l, '}');
                continue;
            }
            boolean close = t.startsWith("}");
            if (close) depth--;
            if (depth < 0) {
                if (ind != 4) bad.add(i + 1);
                return bad;
            }
            if (close || (!t.startsWith("//") && !isContinuation(prev, t))) {
                if (ind != 8 + 4 * depth) bad.add(i + 1);
            }
            if (close) depth++;
            depth += count(l, '{') - count(l, '}');
            prev = t;
        }
        return bad;
    }

    private static boolean isContinuation(String prev, String cur) {
        if (prev.endsWith("+") || prev.endsWith("?") || prev.endsWith(":")
                || prev.endsWith("&&") || prev.endsWith("||")
                || prev.endsWith(",") || prev.endsWith("=") || prev.endsWith("(")) {
            return true;
        }
        return cur.startsWith("+") || cur.startsWith("?") || cur.startsWith(":")
                || cur.startsWith("&&") || cur.startsWith("||") || cur.startsWith(".");
    }
}
