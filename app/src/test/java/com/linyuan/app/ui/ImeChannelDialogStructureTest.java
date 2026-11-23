package com.linyuan.app.ui;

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
 * 锁住 r608：原始第 222 轮拆出的「打字通道」弹窗整段（状态探测 → 摘要 → 动态动作表 → 逐行按钮 →
 * 关闭按钮 → 显示，外加授权重试/切回开关/立即切回/自测）从 MainActivity 外提到
 * {@code ui/ImeChannelDialog}。动作表仍按状态增减（未启用才出现「去开启」、无静默权限才出现
 * 「重试授权」）、切回开关文案反映当前值、每个按钮先关弹窗再执行、关闭按钮也能关。
 */
public class ImeChannelDialogStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/ImeChannelDialog.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    public void show() {";

    private static final String SIG_SUMMARY =
            "    private String buildSummary(boolean enabled, boolean canSilent, boolean isCurrent) {";

    private static final String SIG_ACTIONS = "    private void buildActions(boolean enabled, boolean canSilent,";

    private static final String SIG_BUTTONS = "    private void addActionButtons(Activity act, LinearLayout box, java.util.List<String> actions,";

    private static final String SIG_CLOSE = "    private void addCloseButton(Activity act, LinearLayout box, final Dialog[] holder) {";

    private static final String[] MAIN = {
            "Activity act = host.activity();",
            "boolean enabled = LinYuanImeService.isEnabledInSystem(act);",
            "boolean canSilent = ImeSwitcher.canSwitchSilently(act);",
            "boolean isCurrent = LinYuanImeService.isCurrentInSystem(act);",
            "String summary = buildSummary(enabled, canSilent, isCurrent);",
            "final java.util.List<String> actions = new java.util.ArrayList<>();",
            "final java.util.List<Runnable> runnables = new java.util.ArrayList<>();",
            "buildActions(enabled, canSilent, actions, runnables);",
            "LinearLayout box = StyledDialog.card(act);",
            "box.addView(StyledDialog.title(act, "
                    + "com.linyuan.app.core.ImeChannelText.panelTitle()));",
            "box.addView(StyledDialog.body(act, summary));",
            "final Dialog[] holder = new Dialog[1];",
            "addActionButtons(act, box, actions, runnables, holder);",
            "addCloseButton(act, box, holder);",
            "holder[0] = StyledDialog.show(act, box);",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(find(REL));
    }

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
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

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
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
    public void showOnlyProbesAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("show() must stay small (was 57 lines): " + b.size(), b.size() <= 20);
        assertEquals("show statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void showNoLongerBuildsRowsOrActions() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("show must not build the summary", all.contains("sb.append("));
        assertFalse("show must not add actions", all.contains("actions.add("));
        assertFalse("show must not build buttons", all.contains("StyledDialog.ghostBtn("));
    }

    @Test
    public void helpersFollowTheShowMethodInPipelineOrder() {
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
        assertTrue(b.contains("ImeChannelText.summary("));
        assertTrue(b.contains("enabled, canSilent, isCurrent, host.isRestoreAfterTyping()"));
        assertFalse(b.contains("sb.append(\"系统里已启用：\")"));
        assertFalse(b.contains("一切就绪 ✅"));
        assertFalse(b.contains("return sb.toString();"));
    }

    @Test
    public void actionsDelegateLabelsAndKeepRunnableOrder() {
        String b = bodyText(SIG_ACTIONS);
        assertTrue(b.contains("ImeChannelText.actions("));
        assertTrue(b.contains("enabled, canSilent, host.isRestoreAfterTyping()"));
        assertFalse(b.contains("actions.add(\"去开启打字通道\");"));
        assertFalse(b.contains("actions.add(\"重新尝试自动切换授权\");"));
        assertFalse(b.contains("actions.add(\"立即切回我的输入法\");"));
        assertFalse(b.contains("actions.add(\"测试一下能不能打进去\");"));
        assertTrue(b.contains("if (!enabled) {"));
        assertTrue(b.contains("runnables.add(() -> ImeSwitcher.openImeSettings(host.activity()));"));
        assertTrue(b.contains("if (!canSilent) {"));
        assertTrue(b.contains("runnables.add(this::retryGrant);"));
        assertTrue(b.contains("runnables.add(this::toggleRestore);"));
        assertTrue(b.contains("runnables.add(this::switchBackNow);"));
        assertTrue(b.contains("runnables.add(this::testChannel);"));
    }

    @Test
    public void actionButtonsDismissThenRun() {
        String b = bodyText(SIG_BUTTONS);
        assertTrue(b.contains("for (int i = 0; i < actions.size(); i++) {"));
        assertTrue(b.contains("final Runnable r = runnables.get(i);"));
        assertTrue(b.contains("Button b = StyledDialog.ghostBtn(act, actions.get(i));"));
        assertTrue(b.contains("blp.topMargin = host.dp(8);"));
        assertTrue(b.contains("if (holder[0] != null) {"));
        assertTrue(b.contains("holder[0].dismiss();"));
        assertTrue(b.contains("if (r != null) {"));
        assertTrue(b.contains("r.run();"));
        assertTrue(b.contains("box.addView(b);"));
    }

    @Test
    public void closeButtonKeepsTwelveDpAndDismiss() {
        String b = bodyText(SIG_CLOSE);
        assertTrue(b.contains("Button imeClose = StyledDialog.ghostBtn("));
        assertTrue(b.contains("com.linyuan.app.core.ImeChannelText.closeButton());"));
        assertTrue(b.contains("imeCloseLp.topMargin = host.dp(12);"));
        assertTrue(b.contains("holder[0].dismiss();"));
        assertTrue(b.contains("box.addView(imeClose);"));
    }

    @Test
    public void hostIsTheOnlyActivityCoupling() {
        String src = read(REL);
        assertFalse("must not import MainActivity",
                src.contains("import com.linyuan.app.MainActivity"));
        assertFalse("must not reach into MainActivity.this", src.contains("MainActivity.this"));
        assertTrue(src.contains("public interface Host {"));
        assertTrue(src.contains("Activity activity();"));
        assertTrue(src.contains("boolean isRestoreAfterTyping();"));
        assertTrue(src.contains("void setRestoreAfterTyping(boolean value);"));
    }

    @Test
    public void mainActivityDelegatesAndDropsOldDialogCode() {
        String src = read(MAIN_REL);
        assertTrue(src.contains("private final com.linyuan.app.ui.ImeChannelDialog imeChannelDialog ="));
        assertTrue(src.contains("imeChannelButton.setOnClickListener(v -> imeChannelDialog.show());"));
        assertTrue(src.contains("com.linyuan.app.ui.ImeChannelDialog.isIgnoringBatteryOptimizations(this)"));
        assertTrue(src.contains("com.linyuan.app.ui.ImeChannelDialog.requestIgnoreBatteryOptimizations(this)"));
        assertFalse(src.contains("private void showImeChannelDialog()"));
        assertFalse(src.contains("private String buildImeChannelSummary("));
        assertFalse(src.contains("private void buildImeChannelActions("));
        assertFalse(src.contains("private void addImeChannelActionButtons("));
        assertFalse(src.contains("private void addImeChannelCloseButton("));
        assertFalse(src.contains("private void retryImeGrant("));
        assertFalse(src.contains("private void toggleImeRestore("));
        assertFalse(src.contains("private void switchImeBackNow("));
        assertFalse(src.contains("private void testImeChannel("));
    }

    @Test
    public void bothFilesKeepTheirLineEndings() {
        assertTrue("ImeChannelDialog.java must stay LF", !read(REL).contains("\r\n"));
        assertTrue("MainActivity.java must stay CRLF", read(MAIN_REL).contains("\r\n"));
    }
}