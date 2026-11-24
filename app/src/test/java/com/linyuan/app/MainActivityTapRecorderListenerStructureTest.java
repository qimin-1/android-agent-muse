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
 * 锁住第 220 轮对 createTapRecorderListener 的改造，以及 r636 的外提：具名内部类
 * TapRecorderListener 现在住在 tools/TapRecordingSession，录制流程名仍由构造器持有。
 *
 * <p>点位录制是「录一遍再回放」的入口：每次点击要落库并带包名/Activity/屏上文字、移动要按下标更新、
 * 删除要按下标 remove 再删库、清空要走确认并先停流程再清层、完成要收尾。任何一处下标或落库字段
 * 改动，都会让脚本点位错位或丢记录。
 */
public class MainActivityTapRecorderListenerStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/tools/TapRecordingSession.java";

    private static final String SIG = "    private TapRecorderOverlay.Listener createTapRecorderListener(String flow) {";

    private static final String SIG_CLASS =
            "    private final class TapRecorderListener implements TapRecorderOverlay.Listener {";

    private static final String[] MAIN = {
            "return new TapRecorderListener(flow);",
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
        fail("TapRecordingSession.java not found from " + new File("").getAbsolutePath());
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
        throw new AssertionError("unterminated block at line " + (decl + 1));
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
    public void accessorOnlyReturnsTheNamedListener() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("createTapRecorderListener must stay tiny (was 60 lines): " + b.size(), b.size() <= 4);
        assertEquals("accessor statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void accessorNoLongerHoldsAnonymousBody() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("accessor must not declare an anonymous listener", all.contains("new TapRecorderOverlay.Listener()"));
        assertFalse("accessor must not insert scripts", all.contains("insertTapScript("));
    }

    @Test
    public void namedListenerFollowsTheAccessor() {
        List<String> lines = sourceLines();
        assertTrue("named listener must follow the accessor",
                signatureAt(lines, SIG_CLASS) > signatureAt(lines, SIG));
        int decl = 0;
        for (String l : lines) if (l.equals(SIG_CLASS)) decl++;
        assertEquals("declaration count", 1, decl);
        String b = bodyText(SIG_CLASS);
        assertTrue(b.contains("private final String flow;"));
        assertTrue(b.contains("this.flow = flow;"));
    }

    @Test
    public void recordedTapInsertsFullRowAndLogs() {
        String b = bodyText(SIG_CLASS);
        assertTrue(b.contains("String pkgNow = currentForegroundPackage();"));
        assertTrue(b.contains("String actNow = currentForegroundActivity();"));
        assertTrue(b.contains("? TapRecordingText.pointLabel(index)"));
        assertTrue(b.contains("TapRecordingText.pointLabelForApp("));
        assertTrue(b.contains("PhoneAwareness.appLabel(host.activity(), pkgNow), index);"));
        assertTrue(b.contains("label, pkgNow, actNow, screenTextSnapshot(),"));
        assertTrue(b.contains("xPercent, yPercent, index, flow, null);"));
        assertTrue(b.contains("tapRecorderIds.add(id);"));
        assertTrue(b.contains("\"recorded #\" + (index + 1)"));
    }

    @Test
    public void moveAndDeleteGuardTheIndex() {
        String b = bodyText(SIG_CLASS);
        assertEquals("both move and delete must range-check", 2,
                b.split("if \\(index < 0 \\|\\| index >= tapRecorderIds.size\\(\\)\\)", -1).length - 1);
        assertTrue(b.contains("host.db().updateTapScriptPos(id, xPercent, yPercent);"));
        assertTrue(b.contains("long id = tapRecorderIds.remove(index);"));
        assertTrue(b.contains("host.db().deleteTapScript(id);"));
        assertTrue(b.contains("\"moved #\" + (index + 1)"));
        assertTrue(b.contains("\"deleted #\" + (index + 1)"));
    }

    @Test
    public void clearRequestedConfirmsThenStopsThenClears() {
        String b = bodyText(SIG_CLASS);
        assertTrue(b.contains("TapRecordingText.clearTitle(),"));
        assertTrue(b.contains("TapRecordingText.clearButton(), true, () -> {"));
        assertTrue(b.contains("stopTapRecordingFlow("
                + "TapRecordingText.clearConfirmReason());"));
        assertTrue(b.contains("TapRecorderOverlay rec = tapRecorder;"));
        assertTrue(b.contains("if (rec != null) {"));
        assertTrue(b.contains("rec.clearAll();"));
        assertTrue(b.contains("stop(true);"));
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
        fail("TapRecordingSession.java not found");
    }
}