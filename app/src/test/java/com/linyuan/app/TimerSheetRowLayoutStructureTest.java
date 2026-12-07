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
 * 锁住第 265 轮对 TimerSheet 三处长方法的拆分：
 * <ul>
 *   <li>{@code addUserTimeRow} 62 行 → 共用外壳 + 时间/备注列 + 编辑键 + 删除键；</li>
 *   <li>{@code addJobRow} 60 行 → 同一外壳 + 活儿列（时间推算/状态/40 字截断）+ 撤掉键；</li>
 *   <li>{@code addWheelPickers} 57 行 → 双轮容器 + 预览 + 预览刷新 + 列布局 + 底部提示。</li>
 * </ul>
 *
 * <p>这两行是「用户定的时间」与「它自己接的活儿」的唯一列表样式：外底/圆角/边框/内距/行距必须一致，
 * 时间行的编辑要「去重后 sort」、删除要连备注一起删；活儿行要显示「约 N 分钟后开工」或「已跑 N 秒」，
 * 任务描述截到 40 字。滚轮是 24 时 × 60 分、夹在范围内、预览实时是「时:分」。任何一处走动都会让
 * 用户看到两个不一致的行样式，或滚出 25 点、负分钟。
 */
public class TimerSheetRowLayoutStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/TimerRows.java";

    private static final String WHEEL_REL = "src/main/java/com/linyuan/app/ui/TimerTimePicker.java";

    private static final String SIG_USER = "    private void addUserTimeRow(LinearLayout box, final String t, final String note,";

    private static final String SIG_JOB = "    private void addJobRow(LinearLayout box, final JobInfo j, final Runnable[] refreshJobs) {";

    private static final String SIG_WHEEL = "    private WheelView[] addWheelPickers(LinearLayout root, int initH, int initM) {";

    private static final String SIG_SHELL = "    private LinearLayout newTimerRow() {";

    private static final String SIG_LABEL = "    private LinearLayout buildUserTimeLabel(String t, String note) {";

    private static final String SIG_EDIT = "    private void addEditUserTimeButton(LinearLayout row, final String t, final String note,";

    private static final String SIG_DEL = "    private void addDeleteUserTimeButton(LinearLayout row, final String t,";

    private static final String SIG_JOBLABEL = "    private LinearLayout buildJobLabel(JobInfo j) {";

    private static final String SIG_STOP = "    private void addStopJobButton(LinearLayout row, final JobInfo j, final Runnable[] refreshJobs) {";

    private static final String SIG_WROW = "    private LinearLayout buildWheelRow() {";

    private static final String SIG_WPREV = "    private TextView buildWheelPreview() {";

    private static final String SIG_WREFRESH = "    private Runnable buildWheelPreviewRefresher(TextView preview, WheelView hourPick, WheelView minPick) {";

    private static final String SIG_WCOL = "    private void addWheelColumn(LinearLayout wheels, WheelView w, int marginStartPx) {";

    private static final String SIG_WTIP = "    private void addWheelTip(LinearLayout root) {";

    private static final String[] USER_MAIN = {
            "LinearLayout row = newTimerRow();",
            "row.addView(ownerTag(TimerText.ownerUser(), false));",
            "row.addView(buildUserTimeLabel(t, note),",
            "new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));",
            "addEditUserTimeButton(row, t, note, times, notes, refreshTimes);",
            "addDeleteUserTimeButton(row, t, times, notes, refreshTimes);",
            "box.addView(row);",
    };

    private static final String[] JOB_MAIN = {
            "LinearLayout row = newTimerRow();",
            "// 专属标签：只有两个字，塞得下（用户 2026-10-20：长标签会把文字挤掉）",
            "row.addView(ownerTag(TimerText.ownerJob(), false));",
            "LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(",
            "0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);",
            "clp.setMarginStart(ui.dp(6));",
            "row.addView(buildJobLabel(j), clp);",
            "addStopJobButton(row, j, refreshJobs);",
            "box.addView(row);",
    };

    private static final String[] WHEEL_MAIN = {
            "LinearLayout wheels = buildWheelRow();",
            "// 预览行：随滚轮实时更新（\"当前是几点了\"一眼可见）",
            "TextView preview = buildWheelPreview();",
            "final WheelView hourPick = new WheelView(act);",
            "final WheelView minPick = new WheelView(act);",
            "for (WheelView w : new WheelView[]{hourPick, minPick}) {",
            "w.applyColors(ui.col(R.color.text), ui.col(R.color.accent),",
            "ui.col(R.color.accentSoft), ui.col(R.color.border), ui.col(R.color.surface));",
            "}",
            "String[] hours = new String[24];",
            "for (int i = 0; i < 24; i++) hours[i] = TimerText.hourLabel(i);",
            "String[] mins = new String[60];",
            "for (int i = 0; i < 60; i++) mins[i] = TimerText.minuteLabel(i);",
            "final Runnable refreshPreview = buildWheelPreviewRefresher(preview, hourPick, minPick);",
            "hourPick.setUp(hours, Math.max(0, Math.min(23, initH)), refreshPreview);",
            "minPick.setUp(mins, Math.max(0, Math.min(59, initM)), refreshPreview);",
            "refreshPreview.run();",
            "addWheelColumn(wheels, hourPick, 0);",
            "addWheelColumn(wheels, minPick, ui.dp(10));",
            "root.addView(wheels);",
            "LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
            "plp.setMargins(0, ui.dp(6), 0, 0);",
            "root.addView(preview, plp);",
            "addWheelTip(root);",
            "return new WheelView[]{hourPick, minPick};",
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

    private static List<String> wheelCache;

    /** r620：滚轮实现已外提到 TimerTimePicker，相关断言改读新文件。 */
    private static synchronized List<String> wheelLines() {
        if (wheelCache != null) return wheelCache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, WHEEL_REL);
            if (f.isFile()) return wheelCache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("TimerTimePicker.java not found from " + new File("").getAbsolutePath());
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

    private static String bodyTextIn(List<String> lines, String sig) {
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void userRowOnlyComposesParts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_USER));
        assertTrue("addUserTimeRow must stay small (was 62 lines): " + b.size(), b.size() <= 14);
        assertEquals("user row statement list changed", Arrays.asList(USER_MAIN), statements(b));
    }

    @Test
    public void jobRowOnlyComposesParts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_JOB));
        assertTrue("addJobRow must stay small (was 60 lines): " + b.size(), b.size() <= 16);
        assertEquals("job row statement list changed", Arrays.asList(JOB_MAIN), statements(b));
    }

    @Test
    public void wheelMainOnlyComposesParts() {
        List<String> b = bodyAt(wheelLines(), signatureAt(wheelLines(), SIG_WHEEL));
        assertTrue("addWheelPickers must stay small (was 57 lines): " + b.size(), b.size() <= 36);
        assertEquals("wheel statement list changed", Arrays.asList(WHEEL_MAIN), statements(b));
    }

    @Test
    public void rowsNoLongerStyleThemselves() {
        String user = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_USER)));
        String job = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_JOB)));
        for (String all : new String[]{user, job}) {
            assertFalse("rows must not build backgrounds", all.contains("GradientDrawable"));
            assertFalse("rows must not set padding", all.contains("setPadding("));
            assertFalse("rows must not set their own LayoutParams", all.contains("setLayoutParams("));
        }
        assertFalse("user row must not size text", user.contains("setTextSize("));
        assertFalse("job row must not compute the countdown", job.contains("59_999L"));
    }

    @Test
    public void helpersFollowTheirOwners() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_USER);
        for (String sig : new String[]{SIG_SHELL, SIG_LABEL, SIG_EDIT, SIG_DEL}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow addUserTimeRow: " + sig.trim(), at > prev);
            prev = at;
        }
        int job = signatureAt(lines, SIG_JOB);
        prev = job;
        for (String sig : new String[]{SIG_JOBLABEL, SIG_STOP}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow addJobRow: " + sig.trim(), at > prev);
            prev = at;
        }
        List<String> wheel = wheelLines();
        int prevWheel = signatureAt(wheel, SIG_WHEEL);
        for (String sig : new String[]{SIG_WROW, SIG_WPREV, SIG_WREFRESH, SIG_WCOL, SIG_WTIP}) {
            int at = signatureAt(wheel, sig);
            assertTrue("helper must follow addWheelPickers: " + sig.trim(), at > prevWheel);
            prevWheel = at;
        }
    }

    @Test
    public void sharedShellKeepsOneLook() {
        String b = bodyText(SIG_SHELL);
        assertTrue(b.contains("row.setGravity(Gravity.CENTER_VERTICAL);"));
        assertTrue(b.contains("rb.setColor(ui.col(R.color.bg));"));
        assertTrue(b.contains("rb.setCornerRadius(ui.dp(10));"));
        assertTrue(b.contains("rb.setStroke(ui.dp(1), ui.col(R.color.border));"));
        assertTrue(b.contains("row.setPadding(ui.dp(10), ui.dp(8), ui.dp(8), ui.dp(8));"));
        assertTrue(b.contains("rlp.setMargins(0, 0, 0, ui.dp(5));"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void userLabelAndButtonsKeepBehaviour() {
        String label = bodyText(SIG_LABEL);
        assertTrue(label.contains("tv.setText(\"🕐 \" + t);"));
        assertTrue(label.contains("tv.setTextSize(14);"));
        assertTrue(label.contains("if (!note.trim().isEmpty()) {"));
        assertTrue(label.contains("nt.setTextSize(10.5f);"));
        String edit = bodyText(SIG_EDIT);
        assertTrue(edit.contains("edit.setTextColor(ui.col(R.color.accent));"));
        assertTrue(edit.contains("String nt = AssistTimerStore.norm(newTm);"));
        assertTrue(edit.contains("if (!times.contains(nt)) {"));
        assertTrue(edit.contains("times.add(nt);"));
        assertTrue(edit.contains("notes.put(nt, newNote);"));
        assertTrue(edit.contains("java.util.Collections.sort(times);"));
        assertTrue(edit.contains("refreshTimes[0].run();"));
        String del = bodyText(SIG_DEL);
        assertTrue(del.contains("del.setTextColor(ui.col(R.color.danger));"));
        assertTrue(del.contains("times.remove(t);"));
        assertTrue(del.contains("notes.remove(t);"));
        assertTrue(del.contains("refreshTimes[0].run();"));
    }

    @Test
    public void jobLabelAndStopKeepBehaviour() {
        String label = bodyText(SIG_JOBLABEL);
        assertTrue(label.contains("long leftMin = Math.max(0, (j.dueAt - nowMs + 59_999L) / 60_000L);"));
        assertTrue(label.contains("when = TimerText.jobDue(leftMin);"));
        assertTrue(label.contains("when = TimerText.jobRunning(Math.max(0, (nowMs - j.startedAt) / 1000));"));
        assertTrue(label.contains("tv.setText(TimerText.jobLine(who, when));"));
        assertTrue(label.contains("if (brief.length() > 40) {"));
        assertTrue(label.contains("brief = brief.substring(0, 40) + \"…\";"));
        String stop = bodyText(SIG_STOP);
        assertTrue(stop.contains("final String who = j.who;"));
        assertTrue(stop.contains("int n = host.stopTimerJob(who);"));
        assertTrue(stop.contains("ui.toast(n == 0 ? TimerText.jobGone() : TimerText.jobStopped(who));"));
        assertTrue(stop.contains("refreshJobs[0].run();"));
    }

    @Test
    public void wheelHelpersKeepRangesAndPreview() {
        String row = bodyTextIn(wheelLines(), SIG_WROW);
        assertTrue(row.contains("wheels.setGravity(Gravity.CENTER);"));
        assertTrue(row.contains("wlp.setMargins(0, ui.dp(12), 0, ui.dp(4));"));
        String prev = bodyTextIn(wheelLines(), SIG_WPREV);
        assertTrue(prev.contains("preview.setTextSize(22);"));
        assertTrue(prev.contains("preview.setTextColor(ui.col(R.color.accent));"));
        String refresh = bodyTextIn(wheelLines(), SIG_WREFRESH);
        assertTrue(refresh.contains("String.format(java.util.Locale.ROOT, \"%02d:%02d\","));
        assertTrue(refresh.contains("hourPick.getIndex(), minPick.getIndex()));"));
        String col = bodyTextIn(wheelLines(), SIG_WCOL);
        assertTrue(col.contains("LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,"));
        assertTrue(col.contains("lp.setMarginStart(marginStartPx);"));
        String tip = bodyTextIn(wheelLines(), SIG_WTIP);
        assertTrue(tip.contains("tip.setText(TimerText.wheelTip());"));
        assertTrue(tip.contains("tip.setTextSize(11);"));
    }

    @Test
    public void fileKeepsOneConsistentLineEnding() {
        assertConsistentEnding(REL);
        assertConsistentEnding(WHEEL_REL);
    }

    private static void assertConsistentEnding(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    int crlf = text.split("\r\n", -1).length - 1;
                    int lf = text.split("\n", -1).length - 1;
                    if (crlf > 0) assertEquals(rel + ": no bare LF lines allowed when CRLF is used", crlf, lf);
                    else assertEquals(rel + ": no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found");
    }
}