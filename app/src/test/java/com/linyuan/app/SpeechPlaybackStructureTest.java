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
 * 锁住第 341 轮把 MainActivity 的「通话朗读 / 消息回放」整块状态机搬进
 * {@code voice/SpeechPlayback} 之后的结构。
 *
 * <p>这一块是**唯一持有 MediaPlayer、合成线程、句子队列与 playingMessageId 的地方**：搬完之后
 * MainActivity 只剩一个懒建字段与 Host 适配器，任何一处又长出本地副本（第二个 MediaPlayer、
 * 第二套队列、或直接 deref 还没建好的字段）都会让「念到一半被打断」「进度条不走」「回放按钮没反应」
 * 这类问题只在真机上出现。所以这里钉：类形状、Host 只有 25 个口子、主类零残留声明、
 * 所有调用都走 {@code playback()}、流式流水线声明顺序、切句阈值、文件回放回调顺序、
 * 进度节拍、回放选路与换行符。
 */
public class SpeechPlaybackStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/voice/SpeechPlayback.java";

    /** V3-021：流式/回放逻辑分别外提到两个核心类，逻辑断言读这两份。 */
    private static final String STREAM_REL = "src/main/java/com/linyuan/app/voice/SpeechStreamCore.java";
    private static final String FILE_REL = "src/main/java/com/linyuan/app/voice/SpeechFileCore.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    /** Host 的 25 个口子，顺序 = 声明顺序，一个都不许少、不许换位置。 */
    private static final String[] HOST_SIGS = {
        "        Context context();",
        "        AppSettings settings();",
        "        AppDatabase db();",
        "        boolean callActive();",
        "        boolean uiAlive();",
        "        int dp(int value);",
        "        void runOnUi(Runnable task);",
        "        void runInBackground(Runnable task);",
        "        void toast(String message);",
        "        void setStatus(String text);",
        "        void setWaveformActive(boolean active);",
        "        void onSpeechIdle();",
        "        void pauseCallListening();",
        "        void resumeCallListening();",
        "        void afterPlaybackDone();",
        "        void renderAllMessages();",
        "        ViewGroup callMessages();",
        "        ViewGroup messages();",
        "        boolean isUserListInView();",
        "        String playButtonText(long messageId);",
        "        void setIslandAiSpeaking(boolean on);",
        "        void pushIslandSpoken(String text, int index);",
        "        void keepIslandSpokenAlive();",
        "        void clearIslandSpoken();",
        "        void stopTts();",
    };

    /** 搬到 SpeechPlayback 之后，MainActivity 里不许再出现的声明（Host 适配器除外）。 */
    private static final String[] MOVED_NAMES = {
        "cleanForSpeech", "hasAnyCloudTts", "startStreamingSpeech", "feedStreamingSpeech",
        "findSpeakCut", "ensureSynthWorker", "synthWorkerLoop", "flushPendingSpeech",
        "playNextStreamClip", "onStreamClipPrepared", "onStreamClipCompleted",
        "onStreamClipError", "onStreamClipPlayFailure", "maybeFinishStreamSpeech",
        "finishStreamingSpeech", "abortStreamingSpeech", "shutdownStreamingSpeech",
        "clearSpeechQueues", "deleteQuietly", "synthesizeAndPlay", "playAudioFile",
        "replayMessage", "pauseReplay", "resumeReplay", "refreshSpeakingText",
        "startFilePlayback", "playSynthesized", "findViewByTag", "setProgressFillByView",
        "setProgressFill", "startPlaybackProgress", "stopPlaybackProgress",
        "refreshReplayButtons", "updatePlaybackUi", "finishPlaybackUi", "stopPlayback",
    };

    /** 流式朗读流水线，顺序 = 数据流方向。 */
    private static final String[] PIPELINE = {
        "    public void startStreamingSpeech() {",
        "    public void feedStreamingSpeech(String delta) {",
        "    private static int findSpeakCut(CharSequence sb) {",
        "    private void ensureSynthWorker() {",
        "    private void synthWorkerLoop() {",
        "    public void flushPendingSpeech() {",
        "    private void playNextStreamClip() {",
        "    private void onStreamClipPrepared(final SpeakClip playing, MediaPlayer x) {",
        "    private void onStreamClipCompleted(final SpeakClip playing) {",
        "    private boolean onStreamClipError(final SpeakClip playing, int w, int e) {",
        "    private void onStreamClipPlayFailure(final SpeakClip playing, Throwable t) {",
        "    private void maybeFinishStreamSpeech() {",
        "    public boolean finishStreamingSpeech() {",
        "    public void abortStreamingSpeech() {",
        "    public void shutdownStreamingSpeech() {",
        "    private void clearSpeechQueues() {",
    };

    private static List<String> cache;
    private static List<String> mainCache;
    private static List<String> facadeCache;

    private static synchronized List<String> sourceLines() {
        if (cache == null) {
            List<String> merged = new ArrayList<String>();
            merged.addAll(read(new File(STREAM_REL)));
            merged.add("");
            merged.addAll(read(new File(FILE_REL)));
            cache = merged;
        }
        return cache;
    }

    private static synchronized List<String> facadeLines() {
        if (facadeCache == null) facadeCache = read(new File(REL));
        return facadeCache;
    }

    private static synchronized List<String> mainLines() {
        if (mainCache == null) mainCache = read(new File(MAIN_REL));
        return mainCache;
    }

    private static List<String> read(File rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel.getPath());
            if (f.isFile()) return linesOf(f);
            File f2 = new File(dir, "app/" + rel.getPath());
            if (f2.isFile()) return linesOf(f2);
            dir = dir.getParentFile();
        }
        fail(rel.getPath() + " not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
    }

    private static List<String> linesOf(File f) {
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

    private static int at(List<String> lines, String exact) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(exact)) {
                if (hit >= 0) fail("duplicate declaration: " + exact.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + exact.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, String exactSig) {
        int decl = at(lines, exactSig);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated: " + exactSig.trim());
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

    @Test
    public void classShapeIsTheVoiceLayer() {
        List<String> l = facadeLines();
        assertEquals("package com.linyuan.app.voice;", l.get(0));
        assertTrue("must stay a final host-injected class", l.contains("public final class SpeechPlayback {"));
        assertTrue("constructor must take the Host", l.contains("    public SpeechPlayback(Host host) {"));
        assertTrue("host must be the only collaborator", l.contains("    private final Host host;"));
                StringBuilder code = new StringBuilder();
        List<String> all = new ArrayList<String>(l);
        all.addAll(sourceLines());
        for (String line : all) {
            String t = line.trim();
            if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") || t.startsWith("*/")) continue;
            code.append(line).append("\n");
        }
        String text = code.toString();
        assertFalse("no Activity reference allowed", text.contains("MainActivity"));
        assertFalse("no Context downcast", text.contains("(MainActivity)"));
        assertFalse("no global app context reaching back", text.contains("getApplicationContext"));
    }

    @Test
    public void hostContractHasExactlyTwentyFiveMembersInOrder() {
        List<String> l = facadeLines();
        List<String> hostBody = bodyAt(l, "    public interface Host {");
        List<String> members = new ArrayList<String>();
        for (String s : hostBody) {
            if (s.trim().isEmpty() || s.trim().startsWith("//")) continue;
            members.add(s);
        }
        assertEquals("Host member count changed", 25, members.size());
        assertEquals("Host signature order changed", Arrays.asList(HOST_SIGS), members);
        assertFalse("Host must not expose Activity", hostBody.toString().contains("Activity"));
    }

    @Test
    public void mainActivityKeepsNoLocalCopies() {
        List<String> l = mainLines();
        for (String name : MOVED_NAMES) {
            for (String line : l) {
                String t = line.trim();
                if (!t.contains(" " + name + "(")) continue;
                boolean declares = t.startsWith("private ") || t.startsWith("protected ")
                        || t.startsWith("static ") || t.startsWith("public ")
                        || t.startsWith("void ") || t.startsWith("boolean ")
                        || t.startsWith("String ") || t.startsWith("int ");
                if (!declares) continue;
                assertFalse("moved method re-declared in MainActivity: " + t, true);
            }
        }
    }

    @Test
    public void everyMainActivityCallGoesThroughTheLazyAccessor() {
        List<String> l = mainLines();
        int field = -1;
        int accessor = -1;
        for (int i = 0; i < l.size(); i++) {
            String s = l.get(i).trim();
            if (s.equals("private SpeechPlayback playback;")) field = i;
            if (s.equals("private SpeechPlayback playback() {")) accessor = i;
        }
        assertTrue("lazy field missing", field >= 0);
        assertTrue("lazy accessor missing", accessor > field);
        String acc = String.join("\n", bodyAt(l, "    private SpeechPlayback playback() {"));
        assertTrue("accessor must create once", acc.contains("if (playback == null) playback = new SpeechPlayback(speechPlaybackHost());"));
        assertTrue("accessor must return the field", acc.contains("return playback;"));
        for (int i = 0; i < l.size(); i++) {
            String s = l.get(i);
            if (!s.contains("playback.")) continue;
            if (s.contains("playback()")) continue;
            if (s.contains("private SpeechPlayback playback;")) continue;
            fail("bare playback dereference at line " + (i + 1) + " (NPE before first accessor call): " + s.trim());
        }
        String all = String.join("\n", l);
        for (String call : new String[]{
            "playback().startStreamingSpeech();",
            "playback().feedStreamingSpeech(delta);",
            "playback().finishStreamingSpeech()",
            "playback().synthesizeAndPlay(",
            "playback().abortStreamingSpeech();",
            "playback().shutdownStreamingSpeech();",
            "playback().stopPlayback();",
            "playback().replayMessage(item);",
            "playback().flushPendingSpeech();",
        }) {
            assertTrue("delegation lost: " + call, all.contains(call));
        }
    }

    @Test
    public void hostAdapterProvidesAllTwentyFiveMembers() {
        List<String> l = mainLines();
        List<String> adapter = bodyAt(l, "    private SpeechPlayback.Host speechPlaybackHost() {");
        int overrides = 0;
        for (String s : adapter) {
            String t = s.trim();
            if (t.startsWith("@Override public") || t.startsWith("@Override")) overrides++;
        }
        assertEquals("adapter must implement every Host member", 25, overrides);
        assertTrue("adapter must hand the Activity as Context", adapter.toString().contains(
                "public Context context() { return MainActivity.this; }"));
        assertTrue("island must stay an indirection", adapter.toString().contains("browserIsland()"));
    }

    @Test
    public void streamingPipelineKeepsItsOrder() {
        List<String> l = sourceLines();
        int prev = -1;
        for (String sig : PIPELINE) {
            int at = at(l, sig);
            assertTrue("pipeline step out of order: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void cutHeuristicStillHardStopsAndSoftWraps() {
        String all = String.join("\n", sourceLines());
        assertTrue("min chars constant lost", all.contains("private static final int SPEAK_MIN_CHARS = 4;"));
        assertTrue("soft max constant lost", all.contains("private static final int SPEAK_SOFT_MAX = 45;"));
        String b = String.join("\n", bodyAt(sourceLines(), "    private static int findSpeakCut(CharSequence sb) {"));
        assertTrue("hard punctuation lost", b.contains("c == '。'") && b.contains("c == '！'") && b.contains("c == '？'"));
        assertTrue("parenthesis guard lost", b.contains("inParen") && b.contains("'（'") && b.contains("'）'"));
        assertTrue("soft punctuation lost", b.contains("c == '，'") && b.contains("c == '、'"));
        assertTrue("min cut distance lost", b.contains("i + 1 >= SPEAK_MIN_CHARS"));
        assertTrue("soft wrap distance lost", b.contains("n >= SPEAK_SOFT_MAX"));
    }

    @Test
    public void streamingFlagsAndQueuesLiveOnlyHere() {
        List<String> l = sourceLines();
        String all = String.join("\n", l);
        for (String field : new String[]{
            "private final java.util.ArrayDeque<String> speakTextQueue = new java.util.ArrayDeque<>();",
            "private final java.util.ArrayDeque<SpeakClip> speakReadyQueue = new java.util.ArrayDeque<>();",
            "private final java.util.concurrent.atomic.AtomicBoolean synthWorkerRunning =",
            "private MediaPlayer streamPlayer = null;",
            "private long playingMessageId = -1;",
        }) {
            assertTrue("state field lost: " + field, all.contains(field));
        }
        String start = String.join("\n", bodyAt(l, "    public void startStreamingSpeech() {"));
        assertTrue("start must clear queues", start.contains("clearSpeechQueues();"));
        assertTrue("start must arm the stream", start.contains("speechStreamActive = true;"));
        assertTrue("start must reset interrupt", start.contains("speechInterrupted = false;"));
        String finish = String.join("\n", bodyAt(l, "    public boolean finishStreamingSpeech() {"));
        assertTrue("finish must短-circuit before the tail", finish.contains("if (!speechStreamActive) { return speechOwned; }"));
        String abort = String.join("\n", bodyAt(l, "    public void abortStreamingSpeech() {"));
        assertTrue("abort must drop queues", abort.contains("clearSpeechQueues();"));
        assertTrue("abort must resume listening", abort.contains("host.resumeCallListening();"));
        assertTrue("abort must quiet the island", abort.contains("setIslandAiSpeaking(false);"));
        String shutdown = String.join("\n", bodyAt(l, "    public void shutdownStreamingSpeech() {"));
        assertTrue("shutdown must release the stream player", shutdown.contains("streamPlayer.release();"));
        assertTrue("shutdown must drop the executor", shutdown.contains("speakSynthExecutor = null;"));
    }

    @Test
    public void synthWorkerSynthesizesOutsideTheUiThread() {
        String b = String.join("\n", bodyAt(sourceLines(), "    private void synthWorkerLoop() {"));
        String[] order = {
            "sentence = speakTextQueue.pollFirst();",
            "if (speechInterrupted || !host.callActive()) { break; }",
            "String toSay = cleanForSpeech(sentence).trim();",
            "File.createTempFile(\"stream_\", \".mp3\", host.context().getCacheDir());",
            "AiClient.synthesize(host.settings(), toSay, out);",
            "speakReadyQueue.addLast(new SpeakClip(out, toSay));",
            "speechOwned = true;",
            "host.runOnUi(this::playNextStreamClip);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(Arrays.asList(b.split("\n")), needle, from);
            assertTrue("synth pipeline out of order: " + needle, at >= 0);
            from = at + 1;
        }
        assertTrue("worker must clear its running flag", b.contains("synthWorkerRunning.set(false);"));
        assertTrue("worker must re-arm on new text", b.contains("if (more && host.callActive() && !speechInterrupted) {")
                && b.contains("ensureSynthWorker();"));
    }

    @Test
    public void filePlaybackWiresCallbacksBeforePrepareAsync() {
        String b = String.join("\n", bodyAt(sourceLines(), "    private void startFilePlayback(AppDatabase.MessageItem item) {"));
        List<String> lines = Arrays.asList(b.split("\n"));
        String[] order = {
            "mediaPlayer = new MediaPlayer();",
            "mediaPlayer.setDataSource(item.audioPath);",
            "mediaPlayer.setOnPreparedListener(mp -> {",
            "host.setWaveformActive(true);",
            "startPlaybackProgress();",
            "mediaPlayer.setOnCompletionListener(mp -> {",
            "host.setStatus(SpeechPlaybackText.statusReplayDone());",
            "ui.finish(item.id);",
            "host.resumeCallListening();",
            "mediaPlayer.setOnErrorListener((mp, what, extra) -> {",
            "mediaPlayer.prepareAsync();",
            "host.setStatus(SpeechPlaybackText.audioPlayFailed(e.getMessage()));",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(lines, needle, from);
            assertTrue("file playback out of order: " + needle, at >= 0);
            from = at + 1;
        }
        assertTrue("error listener must swallow", b.contains("return true;"));
    }

    @Test
    public void progressCadenceTicksEveryTwoHundredMs() {
        List<String> l = sourceLines();
        String stream = String.join("\n", bodyAt(l,
                "    private final Runnable streamProgressRunnable = new Runnable() {"));
        assertTrue("stream progress must tick", stream.contains("if (playingStreamClip) { mainHandler.postDelayed(this, 200); }"));
        assertTrue("stream progress must push speech index", stream.contains("host.pushIslandSpoken(currentSpeakingText, idx);"));
        assertTrue("stream progress must compute index from position", stream.contains(
                "int idx = (int) ((long) currentSpeakingText.length() * pos / dur);"));
        assertTrue("stream progress must keep island alive between clips", stream.contains("host.keepIslandSpokenAlive();"));
        String file = String.join("\n", bodyAt(l,
                "    private final Runnable playbackProgressRunnable = new Runnable() {"));
        assertTrue("file progress must tick", file.contains("mainHandler.postDelayed(this, 200);"));
        assertTrue("file progress must paint", file.contains("ui.fill(fill, track, pos, dur);"));
        assertTrue("file progress must show clock", file.contains("formatDuration(pos) + \" / \" + formatDuration(dur)"));
    }

    @Test
    public void replayRoutingStillAbortsPausesResumesAndFallsBack() {
        String b = String.join("\n", bodyAt(sourceLines(), "    public void replayMessage(AppDatabase.MessageItem item) {"));
        List<String> lines = Arrays.asList(b.split("\n"));
        String[] order = {
            "if (stream.streamActive() || stream.isOwned() || stream.isPlayingClip() || stream.synthFlag().get()) {",
            "abortStreamingSpeech();",
            "if (playingMessageId == item.id && mediaPlayer != null && mediaPlayer.isPlaying()) {",
            "pauseReplay(item);",
            "if (playingMessageId == item.id && mediaPlayer != null && playbackPaused) {",
            "resumeReplay(item);",
            "stopPlayback();",
            "playingMessageId = item.id;",
            "refreshSpeakingText(item);",
            "if (item.audioPath != null && new File(item.audioPath).exists()) {",
            "startFilePlayback(item);",
            "playSynthesized(item);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(lines, needle, from);
            assertTrue("replay routing out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void islandIsOnlyReachedThroughTheHost() {
        List<String> l = sourceLines();
        String all = String.join("\n", l);
        assertFalse("direct island class access is back", all.contains("BrowserIslandView"));
        assertFalse("direct browserIsland() call is back", all.contains("browserIsland("));
        for (String hostCall : new String[]{
            "host.setIslandAiSpeaking(", "host.pushIslandSpoken(", "host.keepIslandSpokenAlive();", "host.clearIslandSpoken();",
        }) {
            assertTrue("island host call lost: " + hostCall, all.contains(hostCall));
        }
        String tts = String.join("\n", bodyAt(l, "    public void stopPlayback() {"));
        assertTrue("TTS must stop through the host", tts.contains("host.stopTts();"));
    }

    @Test
    public void newFileIsLfOnly() {
        for (String rel : new String[]{REL, STREAM_REL, FILE_REL}) {
            List<String> ignored = read(new File(rel));
            // V3-021：三个文件都必须各自留在 500 行以内。
            assertTrue(rel + " must stay within 500 lines", ignored.size() <= 500);
            assertTrue(ignored.size() > 100);
            File dir = new File("").getAbsoluteFile();
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        assertFalse(rel + " must stay LF", text.contains("\r\n"));
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    break;
                }
                dir = dir.getParentFile();
            }
        }
    }
}