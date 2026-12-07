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
 * 锁住第 211 轮对 MainActivity.onDestroy 的拆分：原来 62 行按「面板 → 通话/采集 → 音频与主线程 →
 * 服务与引擎 → 线程池与数据库」一路平铺，现在主方法只按原顺序调五个区块方法再收尾。
 *
 * <p>销毁顺序是有讲究的：先停采集与播报，再放引擎，最后才关线程池与数据库（前面的收尾可能还要落库）。
 * 任何一块漏掉，用户会看到「退出后还在说话」「后台线程拿着已关的库」。
 */
public class MainActivityOnDestroyStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainLifecycle.java";
    private static final String ACT_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    void onDestroy() {";

    private static final String SIG_PANELS = "    private void releaseUiPanels() {";

    private static final String SIG_CALL = "    private void stopCallAndCapture() {";

    private static final String SIG_AUDIO = "    private void restoreAudioAndHandlers() {";

    private static final String SIG_SERVICES = "    private void releaseServicesAndEngines() {";

    private static final String SIG_DB = "    private void shutdownExecutorsAndDb() {";

    private static final String[] MAIN = {
            "releaseUiPanels();",
            "stopCallAndCapture();",
            "restoreAudioAndHandlers();",
            "releaseServicesAndEngines();",
            "shutdownExecutorsAndDb();",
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


    private static String readFlow() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, "src/main/java/com/linyuan/app/voice/VoiceInputFlow.java");
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail("VoiceInputFlow.java not found");
        return "";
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

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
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

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainIsFiveBlocksPlusFinish() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("onDestroy must stay small (was 62 lines): " + b.size(), b.size() <= 10);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerReleasesAnythingInline() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not unregister receivers", all.contains("unregisterDshReceiver("));
        assertFalse("main must not stop engines", all.contains(".shutdownNow("));
        assertFalse("main must not close the db", all.contains("db.close("));
    }

    @Test
    public void blocksFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PANELS, SIG_CALL, SIG_AUDIO, SIG_SERVICES, SIG_DB}) {
            int at = signatureAt(lines, sig);
            assertTrue("block must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void panelsAreReleasedDefensively() {
        String b = bodyText(SIG_PANELS);
        assertTrue(b.contains("unregisterDshReceiver();"));
        assertTrue(b.contains("if (host.browserPanel() != null)") && b.contains("host.browserPanel().destroy();"));
        assertTrue(b.contains("if (host.mapPanel() != null)") && b.contains("host.mapPanel().onDestroy();"));
        assertTrue(b.contains("SystemIslandService.get(host.activity()).onHostDestroyed();"));
        assertEquals("panel releases must stay fault tolerant", 3, countOf(b, "catch (Throwable ignored)"));
    }

    @Test
    public void callAndCaptureAreStopped() {
        String b = bodyText(SIG_CALL);
        assertTrue("通话状态机由 CallSession 统一收口", b.contains("callSession().forceStop();"));
        // L-011：声纹采集状态外提到 VoiceprintPanel，主类只留一句委托，细节在面板里。
        assertTrue(b.contains("if (host.vrPanel() != null)") && b.contains("host.vrPanel().cancelForCall();"));
        String panel = readPanel();
        assertTrue("vrCapturing = false;", panel.contains("vrCapturing = false;"));
        assertTrue("mainHandler.removeCallbacks(vrTimeoutRunnable);", panel.contains("mainHandler.removeCallbacks(vrTimeoutRunnable);"));
        assertTrue("vrTimeoutRunnable = null;", panel.contains("vrTimeoutRunnable = null;"));
        assertTrue("vrCaptureVad.stop();", panel.contains("vrCaptureVad.stop();"));
        assertTrue("vrCaptureVad = null;", panel.contains("vrCaptureVad = null;"));
    }

    private static String readPanel() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, "src/main/java/com/linyuan/app/VoiceprintPanel.java");
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail("VoiceprintPanel.java not found");
        return "";
    }

    @Test
    public void audioAndHandlerAreReset() {
        String b = bodyText(SIG_AUDIO);
        assertTrue(b.contains("host.audioManager().setMode(AudioManager.MODE_NORMAL);"));
        assertTrue(b.contains("host.audioManager().setSpeakerphoneOn(false);"));
        assertTrue(b.contains("host.mainHandler().removeCallbacksAndMessages(null);"));
    }

    @Test
    public void servicesAndEnginesAreReleased() {
        String b = bodyText(SIG_SERVICES);
        assertTrue(b.contains("host.groupChat().shutdown();"));
        assertTrue(b.contains("ChatNotifier.releaseTonePlayer();"));
        assertTrue(b.contains("WorkSound.releaseAll();"));
        assertTrue(b.contains("host.playback().stopPlayback();"));
        assertTrue(b.contains("host.playback().shutdownStreamingSpeech();"));
        assertTrue(b.contains("host.voiceInput().shutdown();"));
        String flow = readFlow();
        assertTrue(flow.contains("recognizer.destroy();"));
        assertTrue(flow.contains("tts.shutdown();"));
    }

    @Test
    public void dbAndPoolsGoLast() {
        String b = bodyText(SIG_DB);
        assertTrue(b.contains("host.executor().shutdownNow();"));
        assertTrue(b.contains("host.probeExecutor().shutdownNow();"));
        assertTrue(b.contains("host.clearProbeExecutor();"));
        assertTrue(b.contains("host.db().close();"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, ACT_REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("MainActivity.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                    String life = new String(Files.readAllBytes(new File(dir, REL).toPath()),
                            StandardCharsets.UTF_8);
                    assertTrue("MainLifecycle.java must be LF", !life.contains("\r\n"));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found");
    }
}