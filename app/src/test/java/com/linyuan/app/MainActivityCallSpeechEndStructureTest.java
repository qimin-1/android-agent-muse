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
 * 锁住第 224 轮对 MainActivity.handleCallSpeechEnd 的拆分：原来 55 行把「前台守卫 → 后台转写 →
 * 声纹闸门 → 失败提示」全塞在一条方法里（含两层 try/catch 与 UI 回投），现在主方法只做守卫与投递。
 *
 * <p>通话链路：不在通话中要删 wav 并返回；正在回复要提示「等我说完」并删 wav；声纹拒绝要删 wav 并只在
 * 仍通话时显示拒绝原因；转写失败要删 wav、写 `VC_ASR`、同时更新状态栏与 toast 并重新收音。任一处漏掉，
 * wav 会残留或用户听不到原因。
 */
public class MainActivityCallSpeechEndStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/voice/CallSession.java";
    private static final String ACT = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private void handleSpeechEnd(File wavFile, long durationMs) {";

    private static final String SIG_BG =
            "    private void handleSpeechEndBackground(File wavFile, long durMs) {";

    private static final String SIG_GATE = "    private boolean passesVoiceprintGate(File wavFile) {";

    private static final String[] MAIN = {
            "if (!active) { wavFile.delete(); return; }",
            "if (host.isGenerating()) {",
            "wavFile.delete();",
            "host.setLiveTranscript(CallSessionText.waitReply());",
            "return;",
            "}",
            "host.setLiveTranscript(CallSessionText.recognizing());",
            "final long durMs = durationMs;",
            "host.runInBackground(() -> handleSpeechEndBackground(wavFile, durMs));",
    };

    private static List<String> cache;

    private static List<String> actCache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("CallSession.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static synchronized List<String> actLines() {
        if (actCache != null) return actCache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, ACT);
            if (f.isFile()) return actCache = readLines(f);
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
    public void mainOnlyGuardsAndDispatches() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("handleCallSpeechEnd must stay small (was 55 lines): " + b.size(), b.size() <= 14);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerTranscribesOrGates() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not transcribe", all.contains("AiClient.transcribeWav("));
        assertFalse("main must not run the voiceprint gate", all.contains("VoiceprintManager."));
        assertFalse("main must not try/catch", all.contains("catch (Exception"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int main = signatureAt(lines, SIG);
        int bg = signatureAt(lines, SIG_BG);
        assertTrue("background step must follow the main method", bg > main);
        assertTrue("gate stays in Activity but must still exist",
                signatureAt(actLines(), SIG_GATE) >= 0);
    }

    @Test
    public void backgroundKeepsGateThenTranscribeThenUI() {
        String b = bodyText(SIG_BG);
        assertTrue(b.contains("if (!host.passesVoiceprintGate(wavFile)) return;"));
        assertTrue(b.contains("String text = AiClient.transcribeWav(host.settings(), wavFile);"));
        assertTrue(b.contains("wavFile.delete();"));
        assertTrue(b.contains("if (!active) return;"));
        assertTrue(b.contains("host.runOnUi(() -> host.handleUserText(text.trim() + \"\\n@@DUR:\" + durMs));"));
        assertTrue(b.contains("host.setLiveTranscript(CallSessionText.notHeard()); startListening();"));
        assertTrue(b.contains("android.util.Log.w(\"VC_ASR\", CallSessionText.transcribeFailedLog(msg));"));
        assertTrue(b.contains("host.setStatus(CallSessionText.transcribeFailed(msg));"));
        assertTrue(b.contains("host.toast(CallSessionText.transcribeFailed(msg));"));
    }

    @Test
    public void gateKeepsThresholdFallbackAndRejectPath() {
        String b = String.join("\n",
                bodyAt(actLines(), signatureAt(actLines(), SIG_GATE)));
        assertTrue(b.contains("settings.voiceprintEnabled && settings.voiceprintEnrolled && !isBlank(settings.voiceprintEmbedding)"));
        assertTrue(b.contains("float[] emb = voiceprint.embedding(wavFile);"));
        assertTrue(b.contains("sim = ref == null ? 0f : VoiceprintManager.cosine(emb, ref);"));
        assertTrue(b.contains("sim = (float) settings.voiceprintThreshold;"));
        assertTrue(b.contains("vpError = true;"));
        assertTrue(b.contains("(vpError ? \" (vp error, pass)\" : \"\")"));
        assertTrue(b.contains("if (VoiceprintGate.rejects(sim, settings.voiceprintThreshold)) {"));
        assertTrue(b.contains("if (callSession().isActive()) liveTranscript.setText(VoiceprintGate.rejectMessage(s));"));
        assertTrue(b.contains("return false;"));
        assertTrue(b.contains("return true;"));
    }

    @Test
    public void fileEndingsMatchHouseStyle() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertFalse("CallSession.java must be LF", text.contains("\r\n"));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                break;
            }
            dir = dir.getParentFile();
        }
        File dir2 = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir2 != null; i++) {
            File f = new File(dir2, ACT);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("MainActivity.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir2 = dir2.getParentFile();
        }
        fail("MainActivity.java not found");
    }
}