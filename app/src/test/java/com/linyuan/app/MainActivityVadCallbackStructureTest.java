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
 * 锁住声纹录音接线（第 168 轮把 beginVrVad 里匿名 Listener 的回调体搬成
 * handleVrSpeechStart / handleVrSpeechEnd / processVrSample / recordVrEnrollment / reportVrMatch /
 * handleVrRejected / handleVrError）。
 *
 * <p>这条链路只在真机/模拟器上点「注册声纹 / 测试声纹」时才跑：回调体一改错就会出现
 * 「录完不说话」「注册永远停在第 1 句」「匹配度不显示」这类只有人耳才发现的退化。
 * 这里钉的是**接线关系、调用顺序与每个 helper 的关键落点**。
 * L-011 起这组方法住在同包的 {@code VoiceprintPanel}，宿主访问统一带 {@code a.} 前缀。
 */
public class MainActivityVadCallbackStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/VoiceprintPanel.java";
    private static final String SIG = "    private void beginVrVad(final boolean enroll) {";

    private static final String[] HELPER_SIGS = {
        "    private void handleVrSpeechStart() {",
        "    private void handleVrSpeechEnd(boolean enroll, boolean[] handed, File wavFile, long durationMs) {",
        "    private void processVrSample(boolean enroll, File wavFile) {",
        "    private void recordVrEnrollment(final float[] emb) {",
        "    private void reportVrMatch(float[] emb) {",
        "    private void handleVrRejected(String reason) {",
        "    private void handleVrError(boolean enroll, boolean[] handed, String message) {",
    };

    private static final String[] ALLOWED = {
        "final boolean[] handed = {false};",
        "vrCaptureVad = new VoiceActivityDetector(a, new VoiceActivityDetector.Listener() {",
        "@Override public void onSpeechStart() {",
        "handleVrSpeechStart();",
        "@Override public void onSpeechEnd(File wavFile, long durationMs) {",
        "handleVrSpeechEnd(enroll, handed, wavFile, durationMs);",
        "@Override public void onRejected(String reason) {",
        "handleVrRejected(reason);",
        "@Override public void onError(String message) {",
        "handleVrError(enroll, handed, message);",
        "@Override public void onLevel(double level) {",
        "});",
        "vrCaptureVad.start();",
        "scheduleVrTimeout(enroll);",
        "}",
    };

    private static final String[][] REQUIRED = {
        {
            "if (vrStatusText != null) vrStatusText.setText(com.linyuan.app.core.VoiceprintText.listening());",
        },
        {
            "if (handed[0]) { wavFile.delete(); return; }",
            "handed[0] = true;",
            "if (a.isFinishing() || a.isDestroyed()) {",
            "vrCaptureVad = null;",
            "if (vrCaptureVad != null) vrCaptureVad.stop();",
            "if (durationMs < 1500) {",
            "beginVrVad(true);",
            "onVrDone(false, com.linyuan.app.core.VoiceprintText.tooShort());",
            "a.bgExecute(() -> processVrSample(enroll, wavFile));",
            "} catch (java.util.concurrent.RejectedExecutionException rex) {",
            "try { wavFile.delete(); } catch (Exception ignored) {}",
        },
        {
            "float[] emb = a.withTimeout(() -> a.voiceprint.embedding(wavFile), 20000L,",
            "com.linyuan.app.core.VoiceprintText.analyzeTimeoutLabel());",
            "if (emb == null) throw new Exception(com.linyuan.app.core.VoiceprintText.analyzeTimeoutMessage());",
            "wavFile.delete();",
            "recordVrEnrollment(emb);",
            "reportVrMatch(emb);",
            "onVrDone(enroll, com.linyuan.app.core.VoiceprintText.processingFailed(e.getMessage()));",
        },
        {
            "vrEnrollSamples.add(emb);",
            "int have = vrEnrollSamples.size();",
            "if (have < VR_ENROLL_SAMPLES) {",
            "a.runOnUiThread(() -> {",
            "if (a.isFinishing() || a.isDestroyed()) return;",
            "beginVrVad(true);",
            "finalizeEnrollment();",
        },
        {
            "float[] ref = VoiceprintManager.decode(a.settings.voiceprintEmbedding);",
            "float sim = ref == null ? 0f : VoiceprintManager.cosine(emb, ref);",
            "boolean ok = sim >= a.settings.voiceprintThreshold;",
            "android.util.Log.i(\"VC_VOICEPRINT\", \"test sim=\" + sim + \" threshold=\" + a.settings.voiceprintThreshold);",
            "com.linyuan.app.core.VoiceprintText.matchResult(",
        },
        {
            "android.util.Log.i(\"VC_VOICEPRINT\", \"capture rejected: \" + reason);",
            "if (vrStatusText != null) vrStatusText.setText(com.linyuan.app.core.VoiceprintText.retry(reason));",
        },
        {
            "if (vrStatusText != null) vrStatusText.setText(message);",
            "if (!handed[0]) { handed[0] = true; onVrDone(enroll, null); }",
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
        fail("VoiceprintPanel.java not found from " + new File("").getAbsolutePath());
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

    private static String nameOf(String sig) {
        String head = sig.trim();
        head = head.substring(0, head.indexOf('('));
        return head.substring(head.lastIndexOf(' ') + 1);
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) {
            String t = l.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    @Test
    public void beginVrVadOnlyWiresTheListener() {
        List<String> b = bodyOf(sourceLines(), SIG);
        assertTrue("beginVrVad must stay small (was 82 lines): " + b.size(), b.size() <= 24);
        List<String> st = statements(b);
        List<String> allowed = Arrays.asList(ALLOWED);
        for (String s : st) {
            assertTrue("unexpected statement in beginVrVad: " + s, allowed.contains(s));
        }
        assertEquals("beginVrVad statement count changed", 19, st.size());
    }

    @Test
    public void everyVadCallbackIsOneDelegate() {
        List<String> lines = sourceLines();
        List<String> b = bodyOf(lines, SIG);
        String[] callbacks = {"handleVrSpeechStart", "handleVrSpeechEnd",
                              "handleVrRejected", "handleVrError"};
        String[] pipeline = {"processVrSample", "recordVrEnrollment", "reportVrMatch"};
        for (String name : callbacks) {
            assertEquals("declaration count for " + name, 1, occurrences(lines, "private void " + name + "("));
            assertEquals("delegate count for " + name, 1, occurrences(b, name + "("));
        }
        for (String name : pipeline) {
            assertEquals("declaration count for " + name, 1, occurrences(lines, "private void " + name + "("));
            assertEquals("call count for " + name, 1, countCalls(lines, name + "("));
        }
        int levelStart = indexOfFrom(b, "@Override public void onLevel(double level) {", 0);
        assertTrue("onLevel 必须保留（接口要求）", levelStart >= 0);
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("beginVrVad not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = lines.indexOf(sig);
            assertTrue("helper not found after beginVrVad: " + sig.trim(), at > prev);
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
    public void captureStartsThenTimeoutIsScheduled() {
        List<String> b = bodyOf(sourceLines(), SIG);
        int create = indexOfFrom(b, "new VoiceActivityDetector(", 0);
        int start = indexOfFrom(b, "vrCaptureVad.start();", 0);
        int timeout = indexOfFrom(b, "scheduleVrTimeout(enroll);", 0);
        assertTrue("先建 VAD", create >= 0);
        assertTrue("再 start", start > create);
        assertTrue("最后排超时", timeout > start);
    }

    @Test
    public void speechEndGuardsThenDelegatesBackgroundWork() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[1]);
        int dedupe = indexOfFrom(b, "if (handed[0]) { wavFile.delete(); return; }", 0);
        int destroyed = indexOfFrom(b, "if (a.isFinishing() || a.isDestroyed()) {", 0);
        int stop = indexOfFrom(b, "if (vrCaptureVad != null) vrCaptureVad.stop();", 0);
        int shortBranch = indexOfFrom(b, "if (durationMs < 1500) {", 0);
        int bg = indexOfFrom(b, "a.bgExecute(() -> processVrSample(enroll, wavFile));", 0);
        assertTrue("去重必须在最前", dedupe >= 0);
        assertTrue("退出清理在去重之后", destroyed > dedupe);
        assertTrue("先停 VAD 再判太短", stop > destroyed && shortBranch > stop);
        assertTrue("太短分支之后才排队后台分析", bg > shortBranch);
    }

    @Test
    public void enrollmentStopsAtThreeSamples() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[3]);
        int add = indexOfFrom(b, "vrEnrollSamples.add(emb);", 0);
        int have = indexOfFrom(b, "int have = vrEnrollSamples.size();", 0);
        int gate = indexOfFrom(b, "if (have < VR_ENROLL_SAMPLES) {", 0);
        int again = indexOfFrom(b, "beginVrVad(true);", 0);
        int done = indexOfFrom(b, "finalizeEnrollment();", 0);
        assertTrue("先攒样本再取数量", add >= 0 && have > add);
        assertTrue("按 VR_ENROLL_SAMPLES 判够不够", gate > have);
        assertTrue("没够就接着录", again > gate);
        assertTrue("够了就落库", done > again);
    }

    @Test
    public void testModeComparesAgainstThreshold() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[4]);
        int decode = indexOfFrom(b, "VoiceprintManager.decode(a.settings.voiceprintEmbedding)", 0);
        int cosine = indexOfFrom(b, "VoiceprintManager.cosine(emb, ref)", 0);
        int cmp = indexOfFrom(b, "sim >= a.settings.voiceprintThreshold", 0);
        int report = indexOfFrom(b, "onVrDone(false, com.linyuan.app.core.VoiceprintText.matchResult(", 0);
        assertTrue("先取已存声纹", decode >= 0);
        assertTrue("再算余弦", cosine > decode);
        assertTrue("和阈值比较是 >=（等于也算像）", cmp > cosine);
        assertTrue("最后把结论交给 onVrDone", report > cmp);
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
        names.add("beginVrVad");
        for (String sig : HELPER_SIGS) names.add(nameOf(sig));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    private static int countLines(List<String> lines, String exact) {
        int n = 0;
        for (String l : lines) if (l.equals(exact)) n++;
        return n;
    }

    private static int occurrences(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) if (l.contains(needle)) n++;
        return n;
    }

    private static int countCalls(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) {
            if (l.contains(needle) && !l.trim().startsWith("private ")) n++;
        }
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
