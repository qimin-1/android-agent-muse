package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住 voice/VoiceActivityDetector 的采集循环结构（第 165 轮把 83 行的 loop 拆成 38 行采集循环 +
 * adaptNoiseAndThreshold / countSilence / beginUtterance / rememberPreRoll / appendSpeechFrame）。
 *
 * <p>这条链路整段是真机麦克风行为（AudioRecord、主线程回调、预录环形队列），JVM 里跑不出采集，
 * 所以这里钉的是**顺序与接线**：必须「先按噪声算阈值 → 判响不响 → 记静音帧 → 起句 → 补预录 → 并句」，
 * 顺序错了照样编译通过，但会出现「刚开始说话就把第一个字吞掉」或者「句中被切断」这类只在真机上才听得出来的问题。
 */
public class VoiceActivityDetectorLoopStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/voice/VoiceActivityDetector.java";
    private static final String SIG = "    private void loop(long gen) {";

    /** 5 个新方法，顺序 = 声明顺序。 */
    private static final String[] HELPER_SIGS = {
        "    private double adaptNoiseAndThreshold(double rms) {",
        "    private void countSilence(boolean loud, boolean stillLoud) {",
        "    private void beginUtterance() {",
        "    private void rememberPreRoll(byte[] buf, int n) {",
        "    private void appendSpeechFrame(ByteArrayOutputStream cur, byte[] buf, int n, boolean voiced) {",
    };

    private static final String[][] REQUIRED = {
        {
            "if (!inSpeech) {",
            "if (rms < noiseFloor) noiseFloor = rms;",
            "if (noiseFloor < 30) noiseFloor = 30;",
            "double threshold = Math.max(MIN_THRESHOLD, noiseFloor * NOISE_FACTOR);",
            "if (playing && aecAvailable) threshold *= PLAYING_THRESHOLD_FACTOR;",
            "return threshold;",
        },
        {
            "if (!stillLoud) silentFrames = silentFrames + 1;",
            "else if (inSpeech) silentFrames = 0;",
        },
        {
            "inSpeech = true; sawSpeech = true;",
            "current = new ByteArrayOutputStream();",
            "speechBytes = 0; silentFrames = 0; totalMs = 0; voicedMs = 0;",
            "preRoll.clear();",
            "handler.post(() -> listener.onSpeechStart());",
        },
        {
            "byte[] copy = new byte[n];",
            "System.arraycopy(buf, 0, copy, 0, n);",
            "while (preRoll.size() > PRE_ROLL_FRAMES) preRoll.pollFirst();",
        },
        {
            "cur.write(buf, 0, n);",
            "if (voiced) voicedMs += FRAME_MS;",
            "if (totalMs >= ABANDON_AFTER_MS && voicedMs == 0) {",
            "abandonUtterance(VoiceActivityText.ambientIgnored());",
            "} else if (silentFrames >= TAIL_MS / FRAME_MS) {",
            "} else if (totalMs >= MAX_SPEECH_MS) {",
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
        fail("VoiceActivityDetector.java not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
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

    private static List<String> body(List<String> lines, String sig, int sigExtra) {
        int i = lines.indexOf(sig);
        assertTrue("method not found: " + sig, i >= 0);
        int depth = 0;
        boolean started = false;
        for (int j = i; j < lines.size(); j++) {
            String l = lines.get(j);
            depth += count(l, '{') - count(l, '}');
            if (l.contains("{")) started = true;
            if (started && depth == 0) return lines.subList(i + 1 + sigExtra, j);
        }
        throw new AssertionError("unterminated method: " + sig);
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int countLines(List<String> lines, String exact) {
        int n = 0;
        for (String l : lines) if (l.equals(exact)) n++;
        return n;
    }

    private static int localCalls(List<String> lines, String name) {
        int n = 0;
        for (String l : lines) {
            String t = l.trim();
            if (t.startsWith("private ") || t.startsWith("public ")) continue;
            for (int at = l.indexOf(name + "("); at >= 0; at = l.indexOf(name + "(", at + 1)) {
                if (at == 0 || l.charAt(at - 1) != '.') n++;
            }
        }
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static String nameOf(String sig) {
        String head = sig.trim();
        head = head.substring(0, head.indexOf('('));
        return head.substring(head.lastIndexOf(' ') + 1);
    }

    @Test
    public void loopIsShortAndWiredInOrder() {
        List<String> b = body(sourceLines(), SIG, 0);
        assertTrue("loop must stay small (was 83 lines): " + b.size(), b.size() <= 38);
        String[] order = {
            "double rms = rms(buf, n);",
            "handler.post(() -> listener.onLevel(lvl));",
            "double threshold = adaptNoiseAndThreshold(rms);",
            "boolean voiced = isVoicedFrame(buf, n);",
            "countSilence(loud, stillLoud);",
            "if (loud && !inSpeech) beginUtterance();",
            "if (!inSpeech) rememberPreRoll(buf, n);",
            "appendSpeechFrame(cur, buf, n, voiced);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("out of order or missing in loop: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void everyStepIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        List<String> loopBody = body(lines, SIG, 0);
        for (String sig : HELPER_SIGS) {
            String name = nameOf(sig);
            assertEquals("declaration count for " + name, 1, countLines(lines, sig));
            assertEquals("call count for " + name, 1, localCalls(loopBody, name));
        }
    }

    @Test
    public void stepsAreDeclaredInCallOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("loop not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = lines.indexOf(sig);
            assertTrue("helper not found after loop: " + sig, at > prev);
            prev = at;
        }
    }

    @Test
    public void eachStepKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helperBody = body(lines, HELPER_SIGS[i], 0);
            int from = 0;
            for (String needle : REQUIRED[i]) {
                int at = indexOfFrom(helperBody, needle, from);
                assertTrue(HELPER_SIGS[i].trim() + " lost or reordered: " + needle, at >= 0);
                from = at + 1;
            }
        }
    }

    @Test
    public void noiseFloorOnlyLearnsWhileNobodyIsSpeaking() {
        List<String> b = body(sourceLines(), HELPER_SIGS[0], 0);
        int guard = indexOfFrom(b, "if (!inSpeech) {", 0);
        int adapt = indexOfFrom(b, "noiseFloor += (rms - noiseFloor) * NOISE_ADAPT_RATE;", 0);
        int floor = indexOfFrom(b, "if (noiseFloor < 30) noiseFloor = 30;", 0);
        assertTrue("adaptation must be inside the !inSpeech guard",
                guard >= 0 && adapt > guard && floor > adapt);
    }

    @Test
    public void preRollIsClearedWhenAnUtteranceStarts() {
        List<String> lines = sourceLines();
        List<String> begin = body(lines, HELPER_SIGS[2], 0);
        assertTrue("pre-roll must be drained into the new utterance",
                indexOfFrom(begin, "current.write(f, 0, f.length);", 0) >= 0);
        assertTrue("pre-roll must be cleared after draining",
                indexOfFrom(begin, "preRoll.clear();", 0) >= 0);
        List<String> keep = body(lines, HELPER_SIGS[3], 0);
        assertTrue("pre-roll must be bounded", indexOfFrom(keep, "PRE_ROLL_FRAMES", 0) >= 0);
    }

    @Test
    public void threeWaysToEndAnUtteranceAreAllStillThere() {
        List<String> b = body(sourceLines(), HELPER_SIGS[4], 0);
        assertEquals("abandon 环境声", 1, occurrences(b, "abandonUtterance(VoiceActivityText.ambientIgnored());"));
        assertEquals("尾巴静音 / 说太久 各一次", 2, occurrences(b, "finalizeUtterance();"));
        assertTrue(indexOfFrom(b, "} else if (totalMs >= MAX_SPEECH_MS) {", 0) >
                indexOfFrom(b, "} else if (silentFrames >= TAIL_MS / FRAME_MS) {", 0));
    }

    private static int occurrences(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) if (l.contains(needle)) n++;
        return n;
    }

    @Test
    public void noBareBlockScope() {
        List<String> body = body(sourceLines(), SIG, 0);
        for (String l : body) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("loop");
        for (String sig : HELPER_SIGS) names.add(nameOf(sig));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    private static List<Integer> indentOffenders(List<String> lines, String name) {
        int sigLine = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") || t.startsWith("public ")) {
                if (t.contains(" " + name + "(")) sigLine = i;
            }
        }
        assertTrue("method not found: " + name, sigLine >= 0);
        int open = sigLine;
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
