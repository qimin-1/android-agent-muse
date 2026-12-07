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
 * 锁住 SystemIslandService 挂载链路的结构（r156 把 attach 95 行拆成 8 个具名私有成员之后）。
 *
 * <p>为什么是「读源码」而不是跑逻辑：挂载链路依赖 WindowManager / 视图 / 无障碍服务，
 * JVM 单测里没有这些东西可注入，能被单测覆盖的只有「代码结构」本身。
 * 这里把「守卫顺序、每个成员的原始语句、语句次序、日志面」钉死，
 * 以后谁再动这块，测试会先告诉他动的是哪一处。
 */
public class SystemIslandServiceAttachStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/SystemIslandService.java";

    private static final String SIG_ATTACH = "    public boolean attach() {";
    private static final String SIG_ON_SCREEN = "    private boolean isAlreadyOnScreen() {";
    private static final String SIG_MOUNT = "    private boolean mountIsland() {";
    private static final String SIG_CTX = "    private Context resolveWindowContext(int type) {";
    private static final String SIG_DETACH_CB = "    private void wireDetachCallback() {";
    private static final String SIG_MEASURE = "    private int[] measureCapsule() {";
    private static final String SIG_WINDOW_Y = "    private int capsuleWindowY(int capH, int holeH) {";
    private static final String SIG_PARAMS = "    private WindowManager.LayoutParams buildIslandParams(int type, int capH, int y) {";
    private static final String SIG_GAP = "    private void applyCameraGap() {";

    private static final List<String> HELPER_SIGS = Arrays.asList(
            SIG_ON_SCREEN, SIG_MOUNT, SIG_CTX, SIG_DETACH_CB,
            SIG_MEASURE, SIG_WINDOW_Y, SIG_PARAMS, SIG_GAP);

    private static List<String> sourceLines() {
        return linesOf(REL);
    }

    /** V3-019 把待命/常驻三态搬进 IslandModes，日志面统计要跟着读那边。 */
    private static List<String> linesOf(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return readLines(f);
            File f2 = new File(dir, "app/" + rel);
            if (f2.isFile()) return readLines(f2);
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
    }

    private static List<String> readLines(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            return Arrays.asList(text.split("\n", -1));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** 取某个方法的大括号内部（不含方法头/方法尾那两行）。 */
    private static List<String> body(List<String> lines, String sig) {
        int i = lines.indexOf(sig);
        assertTrue("method not found: " + sig, i >= 0);
        int depth = 0;
        boolean started = false;
        for (int j = i; j < lines.size(); j++) {
            String l = lines.get(j);
            depth += count(l, '{') - count(l, '}');
            if (l.contains("{")) started = true;
            if (started && depth == 0) {
                return lines.subList(i + 1, j);
            }
        }
        throw new AssertionError("unterminated method: " + sig);
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int indexOfLine(List<String> body, String needle) {
        for (int i = 0; i < body.size(); i++) if (body.get(i).contains(needle)) return i;
        return -1;
    }

    /** 从 from 之后找第一处包含 needle 的行（用于「同一个 return false; 出现多次」的场景）。 */
    private static int indexOfLineFrom(List<String> body, String needle, int from) {
        for (int i = from; i < body.size(); i++) if (body.get(i).contains(needle)) return i;
        return -1;
    }

    @Test
    public void attachKeepsItsGuardOrderAndFailureReset() {
        List<String> body = body(sourceLines(), SIG_ATTACH);
        assertEquals("attach body must stay 16 lines", 16, body.size());
        String[] chain = {
                "if (isAlreadyOnScreen()) return true;",
                "if (!canDrawOverlays()) return false;",
                "if (Looper.myLooper() != Looper.getMainLooper()) {",
                "ui.post(this::attach);",
                "try {",
                "return mountIsland();",
                "} catch (Throwable t) {",
                "island = null;",
                "lp = null;",
                "attached = false;",
                "return false;",
        };
        int prev = -1;
        for (String needle : chain) {
            int at = indexOfLineFrom(body, needle, prev + 1);
            assertTrue("missing in attach(): " + needle, at >= 0);
            assertTrue("out of order in attach(): " + needle, at > prev);
            prev = at;
        }
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (String sig : HELPER_SIGS) {
            int decls = 0;
            for (String l : lines) if (l.equals(sig)) decls++;
            assertEquals("declaration count for " + sig, 1, decls);
            String head = sig.trim();
            head = head.substring(0, head.indexOf('('));
            String name = head.substring(head.lastIndexOf(' ') + 1);
            int calls = 0;
            for (String l : lines) {
                int from = 0;
                while (true) {
                    int at = l.indexOf(name + "(", from);
                    if (at < 0) break;
                    calls++;
                    from = at + name.length();
                }
            }
            calls -= decls; // 去掉声明自身
            assertEquals("call count for " + name, 1, calls);
        }
    }

    @Test
    public void eachHelperStillHoldsItsOriginalStatements() {
        List<String> lines = sourceLines();
        String[][] required = {
                {SIG_ON_SCREEN, "island.isAttachedToWindow()", "detach();"},
                {SIG_MOUNT, "overlayType()", "new BrowserIslandView(winCtx)", "wm.addView(island, lp);", "attached = true;"},
                {SIG_CTX, "TYPE_ACCESSIBILITY_OVERLAY", "winCtx = acc;", "winCtx = appCtx;"},
                {SIG_DETACH_CB, "setDetachCallback", "reattachSoon.run();", "ui.post(reattachSoon);"},
                {SIG_MEASURE, "cameraHoleRect(appCtx)", "(hole[3] - hole[1])", "dp(CAPSULE_PAD_Y_DP) * 2",
                        "dp(CAPSULE_MIN_H_DP)", "dp(CAPSULE_MAX_H_DP)"},
                {SIG_WINDOW_Y, "cameraHoleCenterY(appCtx)", "camCy - capH / 2", "camCy > 0"},
                {SIG_PARAMS, "FLAG_NOT_FOCUSABLE", "FLAG_NOT_TOUCHABLE", "FLAG_LAYOUT_IN_SCREEN",
                        "FLAG_LAYOUT_NO_LIMITS", "PixelFormat.TRANSLUCENT", "Gravity.CENTER_HORIZONTAL",
                        "setFitInsetsTypes(0)"},
                {SIG_GAP, "cutoutRect(appCtx)", "dp(GAP_SIDE_MARGIN_DP) * 2", "lobeWidths(gapW)",
                        "enableCameraGap", "alignGapToCutout"},
        };
        for (String[] row : required) {
            List<String> body = body(lines, row[0]);
            for (int i = 1; i < row.length; i++) {
                assertTrue(row[0] + " lost: " + row[i], indexOfLine(body, row[i]) >= 0);
            }
        }
    }

    @Test
    public void mountIslandKeepsTheOriginalStatementOrder() {
        List<String> body = body(sourceLines(), SIG_MOUNT);
        String[] seq = {
                "int type = overlayType();",
                "Context winCtx = resolveWindowContext(type);",
                "wm = (WindowManager) winCtx.getSystemService(Context.WINDOW_SERVICE);",
                "island = new BrowserIslandView(winCtx);",
                "wireDetachCallback();",
                "int[] capsule = measureCapsule();",
                "int y = capsuleWindowY(capH, holeH);",
                "lp = buildIslandParams(type, capH, y);",
                "wm.addView(island, lp);",
                "attached = true;",
                "applyCameraGap();",
                "return true;",
        };
        int prev = -1;
        for (String needle : seq) {
            int at = indexOfLine(body, needle);
            assertTrue("missing in mountIsland(): " + needle, at >= 0);
            assertTrue("out of order in mountIsland(): " + needle, at > prev);
            prev = at;
        }
    }

    @Test
    public void islandLogSurfaceIsUnchanged() {
        List<String> lines = sourceLines();
        List<String> modes = linesOf("src/main/java/com/linyuan/app/IslandModes.java");
        int total = 0;
        for (String l : lines) if (l.contains("VC_ISLAND")) total++;
        for (String l : modes) if (l.contains("VC_ISLAND")) total++;
        assertEquals("VC_ISLAND log statement count", 21, total);

        String[] mountLogs = {
                "SystemIslandLog.windowGoneCleanup()",
                "SystemIslandLog.mountStart(",
                "SystemIslandLog.cameraCenter(",
                "SystemIslandLog.noCameraCenter()",
                "SystemIslandLog.cutoutLobes(",
                "SystemIslandLog.noCutoutGeometry()",
                "SystemIslandLog.mounted(",
                "SystemIslandLog.mountFailed(",
        };
        for (String needle : mountLogs) {
            int hits = 0;
            for (String l : lines) if (l.contains(needle)) hits++;
            assertEquals("log text " + needle, 1, hits);
        }
    }
}
