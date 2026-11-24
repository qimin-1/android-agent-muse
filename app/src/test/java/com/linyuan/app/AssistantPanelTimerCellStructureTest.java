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
 * 锁住第 187 轮对 AssistantPanel.timerCell 的拆分：原来 57 行里连做「算副标题 → 建卡片 →
 * 叠失败红点 → 接线」，现在主方法只剩 6 条语句，细节分给 timerSubtitle / attachTimerUnseenDot。
 *
 * <p>「⏰ 定时」卡是主助手定时激活的唯一入口：副标题的四档状态（关 / 没时间 / 只有自排 / 有时间点）
 * 直接决定用户看到什么；红点数字是「没看过的失败次数」，漏了就等于失败被藏起来（用户红线：静默失败）。
 */
public class AssistantPanelTimerCellStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/AsstHubPanel.java";

    private static final String SIG = "    private View timerCell(final Runnable refresh) {";

    private static final String[] MAIN = {
            "View card = mkAgentCard(AssistantText.timerTitle(), timerSubtitle(), false, true);",
            "final FrameLayout wrap = new FrameLayout(act());",
            "wrap.addView(card, new FrameLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));",
            "attachTimerUnseenDot(wrap);",
            "wrap.setOnClickListener(v -> host.showTimerSheet(refresh));",
            "return wrap;",
    };

    private static final String[] HELPERS = {"timerSubtitle", "attachTimerUnseenDot"};

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("AsstHubPanel.java not found from " + new File("").getAbsolutePath());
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
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") && t.contains(" " + name + "(")) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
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

    private static String bodyText(String name) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, declIndex(lines, name)));
    }

    @Test
    public void mainIsAShortSkeleton() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("timerCell must stay small (was 57 lines): " + b.size(), b.size() <= 14);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerComputesSubtitleOrDot() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not compute the subtitle", all.contains("AssistTimerStore.enabled"));
        assertFalse("main must not build the dot", all.contains("GradientDrawable"));
        assertFalse("main must not read the failure count", all.contains("failUnseen"));
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (String name : HELPERS) {
            int decl = 0;
            int calls = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private ") && t.contains(" " + name + "(")) decl++;
                if (t.contains(name + "(") && !t.startsWith("private ")) calls++;
            }
            assertEquals("decl count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, calls);
        }
    }

    @Test
    public void helpersFollowTheMainMethod() {
        List<String> lines = sourceLines();
        int main = signatureAt(lines, SIG);
        for (String name : HELPERS) {
            assertTrue(name + " must be declared after timerCell", declIndex(lines, name) > main);
        }
    }

    @Test
    public void subtitleKeepsAllFourStates() {
        String b = bodyText("timerSubtitle");
        assertTrue(b.contains("boolean on = AssistTimerStore.enabled(act());"));
        assertTrue(b.contains("List<String> times = AssistTimerStore.times(act());"));
        assertTrue(b.contains("int selfN = AssistTimerStore.selfList(act()).size();"));
        assertTrue(b.contains("sub = AssistantText.timerOff();"));
        assertTrue(b.contains("sub = AssistantText.timerOnNoTime();"));
        assertTrue(b.contains("sub = AssistantText.timerSelfOnly(selfN);"));
        assertTrue(b.contains("s.append(AssistantText.timerTimes(times.size()));"));
        assertTrue(b.contains("s.append(AssistantText.timerDays(days));"));
        assertTrue(b.contains("s.append(AssistantText.timerSelfJobs(selfN));"));
        assertTrue(b.contains("return sub;"));
    }

    @Test
    public void dotKeepsStyleAndCap() {
        String b = bodyText("attachTimerUnseenDot");
        assertTrue(b.contains("int unseen = AssistTimerStore.failUnseen(act());"));
        assertTrue(b.contains("if (unseen > 0) {"));
        assertTrue(b.contains("dot.setText(unseen > 99 ? AssistantText.dotCap() : String.valueOf(unseen));"));
        assertTrue(b.contains("db.setColor(act().col(R.color.danger));"));
        assertTrue(b.contains("db.setCornerRadius(act().dp(999));"));
        assertTrue(b.contains("dlp.gravity = Gravity.END | Gravity.TOP;"));
        assertTrue(b.contains("wrap.addView(dot, dlp);"));
    }

    @Test
    public void fileStaysOneConsistentLineEnding() {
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
        fail("AsstHubPanel.java not found");
    }
}