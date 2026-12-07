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
 * 锁住第 251 轮对 TimerSheet.show 的拆分：原来 67 行里「暂存区 → 总开关 → 三块可刷新列表 →
 * 逐块挂载（每块 3–6 行、含 12dp 上边距）→ 失败记录 → 底部按钮 → 显示」连写，现在挂载收敛成三个小方法。
 *
 * <p>定时面板是助手唤醒的唯一配置口：四个区块（时间/子智能体任务/重复/失败记录）的挂载顺序与 12dp
 * 间距是用户看到的既有层次；`times` 与 `notes` 必须平行传给「保存」，任何一处走动都会让保存丢内容。
 */
public class TimerSheetShowStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/TimerSheet.java";

    private static final String SIG = "    public void show(final Runnable onSaved) {";

    private static final String SIG_PLAIN = "    private void mountBox(LinearLayout body, final LinearLayout[] slot, Runnable refresh) {";

    private static final String SIG_SPACED = "    private void mountSpacedBox(LinearLayout body, final LinearLayout[] slot, Runnable refresh) {";

    private static final String SIG_FAIL = "    private void mountFailBox(LinearLayout body, LinearLayout failBox) {";

    private static final String[] MAIN = {
            "final Dialog d = new Dialog(act);",
            "LinearLayout root = buildRootShell();",
            "final LinearLayout body = buildScrollBody(root);",
            "final boolean[] on = {AssistTimerStore.enabled(act)};",
            "final List<String> times = new ArrayList<>(AssistTimerStore.times(act));",
            "final String[] days = {AssistTimerStore.daysRaw(act) == null ? \"\" : AssistTimerStore.daysRaw(act)};",
            "final java.util.Map<String, String> notes =",
            "new java.util.LinkedHashMap<>(AssistTimerStore.notesMap(act));",
            "final android.widget.Switch sw = buildMasterSwitch(body, on);",
            "final LinearLayout[] timesBox = new LinearLayout[1];",
            "final Runnable[] refreshTimes = new Runnable[1];",
            "refreshTimes[0] = rows.buildTimesRefresher(timesBox, times, notes);",
            "final LinearLayout[] jobsBox = new LinearLayout[1];",
            "final Runnable[] refreshJobs = new Runnable[1];",
            "refreshJobs[0] = rows.buildJobsRefresher(jobsBox);",
            "final LinearLayout[] daysBox = new LinearLayout[1];",
            "final Runnable[] refreshDays = new Runnable[1];",
            "refreshDays[0] = buildDaysRefresher(days, daysBox);",
            "LinearLayout failBox = buildFailSection(onSaved, d);",
            "mountBox(body, timesBox, refreshTimes[0]);",
            "mountSpacedBox(body, jobsBox, refreshJobs[0]);",
            "mountSpacedBox(body, daysBox, refreshDays[0]);",
            "mountFailBox(body, failBox);",
            "buildButtonRow(root, d, sw, times, notes, days, onSaved);",
            "applyAndShow(d, root);",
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
        fail("TimerSheet.java not found from " + new File("").getAbsolutePath());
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
        for (String l : body) if (!l.trim().isEmpty() && !l.trim().startsWith("//")) out.add(l.trim());
        return out;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyStagesAndMounts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("show must stay under the 55-line bar (was 67): " + b.size(), b.size() <= 52);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerSetsLayoutParams() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build layout params", all.contains("new LinearLayout.LayoutParams("));
        assertFalse("main must not set margins", all.contains("setMargins("));
        assertFalse("main must not add boxes directly", all.contains("body.addView("));
    }

    @Test
    public void sectionCommentsSurvive() {
        String b = bodyText(SIG);
        assertTrue(b.contains("// ---- 暂存区（保存才落盘） ----"));
        assertTrue(b.contains("// ===== 1) 总开关 ====="));
        assertTrue(b.contains("// ===== 2.5) 子智能体的活儿（用户 2026-10-20 定）====="));
        assertTrue(b.contains("// ===== 4) 失败记录 ====="));
        assertTrue(b.contains("// ===== 底部：取消 / 保存 ====="));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PLAIN, SIG_SPACED, SIG_FAIL}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void plainMountAddsAndFills() {
        String b = bodyText(SIG_PLAIN);
        assertTrue(b.contains("body.addView(slot[0] = new LinearLayout(act));"));
        assertTrue(b.contains("slot[0].setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("refresh.run();"));
    }

    @Test
    public void spacedMountSetsTwelveDpBeforeFilling() {
        String b = bodyText(SIG_SPACED);
        assertTrue(b.contains("body.addView(slot[0] = new LinearLayout(act));"));
        assertTrue(b.contains("LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams("));
        assertTrue(b.contains("lp.setMargins(0, ui.dp(12), 0, 0);"));
        assertTrue(b.contains("slot[0].setLayoutParams(lp);"));
        assertTrue(b.contains("refresh.run();"));
        int params = b.indexOf("slot[0].setLayoutParams(lp);");
        int refresh = b.indexOf("refresh.run();");
        assertTrue("params must be set before filling", params >= 0 && refresh > params);
    }

    @Test
    public void failMountKeepsMarginAndOrder() {
        String b = bodyText(SIG_FAIL);
        assertTrue(b.contains("flp.setMargins(0, ui.dp(12), 0, 0);"));
        assertTrue(b.contains("failBox.setLayoutParams(flp);"));
        assertTrue(b.contains("body.addView(failBox);"));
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
        fail("TimerSheet.java not found");
    }
}