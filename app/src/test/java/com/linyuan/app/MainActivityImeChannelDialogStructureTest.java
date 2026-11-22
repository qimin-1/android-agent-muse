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
 * 锁住第 222 轮对 MainActivity.showImeChannelDialog 的拆分：原来 57 行里连做「三项状态探测 →
 * 四行状态文案 → 动态动作表（开启通道/重试授权/切回开关/立即切回/测试）→ 逐行按钮 → 关闭按钮 → 显示」，
 * 现在主方法只探测、组卡片与四段调用。
 *
 * <p>打字通道是给第三方输入法打字的入口：动作表必须按状态增减（未启用才出现「去开启」、无静默权限才
 * 出现「重试授权」）、切回开关的文案要反映当前值、每个按钮点了先关弹窗再执行、关闭按钮也要能关。
 */
public class MainActivityImeChannelDialogStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private void showImeChannelDialog() {";

    private static final String SIG_SUMMARY =
            "    private String buildImeChannelSummary(boolean enabled, boolean canSilent, boolean isCurrent) {";

    private static final String SIG_ACTIONS = "    private void buildImeChannelActions(boolean enabled, boolean canSilent,";

    private static final String SIG_BUTTONS = "    private void addImeChannelActionButtons(LinearLayout box, java.util.List<String> actions,";

    private static final String SIG_CLOSE = "    private void addImeChannelCloseButton(LinearLayout box, final android.app.Dialog[] holder) {";

    private static final String[] MAIN = {
            "boolean enabled = LinYuanImeService.isEnabledInSystem(this);",
            "boolean canSilent = ImeSwitcher.canSwitchSilently(this);",
            "boolean isCurrent = LinYuanImeService.isCurrentInSystem(this);",
            "String summary = buildImeChannelSummary(enabled, canSilent, isCurrent);",
            "final java.util.List<String> actions = new java.util.ArrayList<>();",
            "final java.util.List<Runnable> runnables = new java.util.ArrayList<>();",
            "buildImeChannelActions(enabled, canSilent, actions, runnables);",
            "LinearLayout box = StyledDialog.card(this);",
            "box.addView(StyledDialog.title(this, \"⌨️ 打字通道\"));",
            "box.addView(StyledDialog.body(this, summary));",
            "final android.app.Dialog[] holder = new android.app.Dialog[1];",
            "addImeChannelActionButtons(box, actions, runnables, holder);",
            "addImeChannelCloseButton(box, holder);",
            "holder[0] = StyledDialog.show(this, box);",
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
    public void mainOnlyProbesAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showImeChannelDialog must stay small (was 57 lines): " + b.size(), b.size() <= 20);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsRowsOrActions() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the summary", all.contains("sb.append("));
        assertFalse("main must not add actions", all.contains("actions.add("));
        assertFalse("main must not build buttons", all.contains("StyledDialog.ghostBtn("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SUMMARY, SIG_ACTIONS, SIG_BUTTONS, SIG_CLOSE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void summaryKeepsFourStatusLines() {
        String b = bodyText(SIG_SUMMARY);
        assertTrue(b.contains("sb.append(\"系统里已启用：\").append(enabled ? \"✅\" : \"❌\");"));
        assertTrue(b.contains("sb.append(\"\\n能全自动切换输入法：\").append(canSilent ? \"✅\" : \"❌\");"));
        assertTrue(b.contains("sb.append(\"\\n现在是当前输入法：\").append(isCurrent ? \"是\" : \"否\");"));
        assertTrue(b.contains("sb.append(\"\\n打完自动切回：\").append(settings.imeRestoreAfterTyping ? \"是\" : \"否\");"));
        assertTrue(b.contains("if (enabled && canSilent) sb.append(\"\\n\\n一切就绪 ✅\");"));
        assertTrue(b.contains("return sb.toString();"));
    }

    @Test
    public void actionsKeepConditionalOrderAndToggleText() {
        String b = bodyText(SIG_ACTIONS);
        assertTrue(b.contains("if (!enabled) {"));
        assertTrue(b.contains("actions.add(\"去开启打字通道\");"));
        assertTrue(b.contains("runnables.add(() -> ImeSwitcher.openImeSettings(this));"));
        assertTrue(b.contains("if (!canSilent) {"));
        assertTrue(b.contains("actions.add(\"重新尝试自动切换授权\");"));
        assertTrue(b.contains("runnables.add(this::retryImeGrant);"));
        assertTrue(b.contains("actions.add(settings.imeRestoreAfterTyping ? \"改成：打完不切回\" : \"改成：打完自动切回\");"));
        assertTrue(b.contains("runnables.add(this::toggleImeRestore);"));
        assertTrue(b.contains("actions.add(\"立即切回我的输入法\");"));
        assertTrue(b.contains("runnables.add(this::switchImeBackNow);"));
        assertTrue(b.contains("actions.add(\"测试一下能不能打进去\");"));
        assertTrue(b.contains("runnables.add(this::testImeChannel);"));
    }

    @Test
    public void actionButtonsDismissThenRun() {
        String b = bodyText(SIG_BUTTONS);
        assertTrue(b.contains("for (int i = 0; i < actions.size(); i++) {"));
        assertTrue(b.contains("final Runnable r = runnables.get(i);"));
        assertTrue(b.contains("Button b = StyledDialog.ghostBtn(this, actions.get(i));"));
        assertTrue(b.contains("blp.topMargin = dp(8);"));
        assertTrue(b.contains("if (holder[0] != null) holder[0].dismiss();"));
        assertTrue(b.contains("if (r != null) r.run();"));
        assertTrue(b.contains("box.addView(b);"));
    }

    @Test
    public void closeButtonKeepsTwelveDpAndDismiss() {
        String b = bodyText(SIG_CLOSE);
        assertTrue(b.contains("Button imeClose = StyledDialog.ghostBtn(this, \"关闭\");"));
        assertTrue(b.contains("imeCloseLp.topMargin = dp(12);"));
        assertTrue(b.contains("if (holder[0] != null) holder[0].dismiss();"));
        assertTrue(b.contains("box.addView(imeClose);"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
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
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found");
    }
}