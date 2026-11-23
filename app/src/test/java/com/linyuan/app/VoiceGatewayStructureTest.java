package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 335 轮把语音出入口从 AiClient 搬进 ai/VoiceGateway：transcribeWav（端上离线 SenseVoice）与
 * synthesize（可插拔 Tts.Provider，输出同名 .mp3）。
 *
 * <p>契约：转写失败如实抛错，绝不静默回退云端（回退等于偷偷烧额度）；模型没识别出内容与模型未就绪
 * 各有原文错误；合成只走 Tts.Provider，任何异常都包成「语音合成失败：原因」抛出。
 */
public class VoiceGatewayStructureTest {

    private static final String AI_REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String VOICE_REL = "src/main/java/com/linyuan/app/ai/VoiceGateway.java";

    private static final String AI_ASR = "    public static String transcribeWav(AppSettings settings, File wavFile) throws Exception {";

    private static final String AI_TTS = "    public static String synthesize(AppSettings settings, String text, File outputFile) throws Exception {";

    private static final String V_ASR = "    public static String transcribeWav(AppSettings settings, File wavFile) throws Exception {";

    private static final String V_TTS = "    public static String synthesize(AppSettings settings, String text, File outputFile) throws Exception {";

    private static List<String> cacheAi;

    private static List<String> cacheVoice;

    private static synchronized List<String> aiLines() {
        if (cacheAi == null) cacheAi = readLines(AI_REL);
        return cacheAi;
    }

    private static synchronized List<String> voiceLines() {
        if (cacheVoice == null) cacheVoice = readLines(VOICE_REL);
        return cacheVoice;
    }

    private static List<String> readLines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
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
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static int at(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("duplicate: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int decl = at(lines, sig);
        int open = decl;
        while (open < lines.size() && !lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return String.join("\n", lines.subList(open + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void aiClientKeepsTwoDelegates() {
        List<String> a = aiLines();
        assertEquals("return VoiceGateway.transcribeWav(settings, wavFile);", body(a, AI_ASR).trim());
        assertEquals("return VoiceGateway.synthesize(settings, text, outputFile);", body(a, AI_TTS).trim());
        String all = String.join("\n", a);
        assertFalse("offline ASR must have moved", all.contains("OfflineAsr.get()"));
        assertFalse("Edge TTS must have moved", all.contains("EdgeTts.synthesize"));
        assertFalse(all.contains("import com.linyuan.app.voice.OfflineAsr;"));
        assertFalse(all.contains("import com.linyuan.app.voice.EdgeTts;"));
    }

    @Test
    public void voiceKeepsBothInOrder() {
        List<String> v = voiceLines();
        int asr = at(v, V_ASR);
        int tts = at(v, V_TTS);
        assertTrue(asr < tts);
        assertTrue(String.join("\n", v).contains("public final class VoiceGateway {"));
    }

    @Test
    public void transcribeIsOfflineOnlyAndFailsLoud() {
        String b = body(voiceLines(), V_ASR);
        assertTrue(b.contains("OfflineAsr asr = OfflineAsr.get();"));
        assertTrue(b.contains("String text = asr.transcribe(wavFile);"));
        assertTrue(b.contains("Log.i(\"VC_ASR\", VoiceGatewayText.transcribeDone("));
        assertTrue(b.contains("if (text != null && !text.isEmpty()) return text;"));
        assertTrue(b.contains("VoiceGatewayText.emptyResult()"));
        assertTrue(b.contains("VoiceGatewayText.notReady()"));
        assertFalse("must not fall back to cloud", b.contains("http"));
        assertFalse(b.contains("websearch"));
    }

    @Test
    public void synthesizeUsesProviderAndRewritesExtension() {
        String b = body(voiceLines(), V_TTS);
        assertTrue(b.contains("File mp3 = new File(outputFile.getParentFile(),"));
        assertTrue(b.contains("outputFile.getName().replaceAll(\"\\\\.[A-Za-z0-9]+$\", \"\") + \".mp3\");"));
        assertTrue(b.contains("return Tts.synthesize(text, null, mp3);"));
        assertTrue(b.contains("throw new RuntimeException(VoiceGatewayText.synthFailed(t.getMessage()), t);"));
        assertFalse(b.contains("EdgeTts"));
    }

    @Test
    public void gatewayHasNoStateAndKeepsItsImports() {
        String all = String.join("\n", voiceLines());
        assertTrue(all.contains("private VoiceGateway() { }"));
        assertFalse(all.contains("private final "));
        assertFalse(all.contains("static volatile "));
        assertTrue(all.contains("import com.linyuan.app.voice.OfflineAsr;"));
        assertTrue(all.contains("import com.linyuan.app.voice.Tts;"));
        assertFalse(all.contains("EdgeTts"));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{AI_REL, VOICE_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }
}