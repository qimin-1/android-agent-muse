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
 * 锁住第 239 轮对 TaskPanel.showTaskManager 的拆分：原来 71 行里「外壳 → 小标题 → 两个新建入口 →
 * 隐藏提示 → 空态 → 滚动列表 → 关闭行 → 显示」连写，现在主方法只按顺序装配，五段各自成方法。
 *
 * <p>任务总览是自动回复与定时任务的唯一入口：两个新建入口的文案与目标页不能错、空态要交给
 * showEmptyTaskManager、列表顺序是时段在前任务在后、关闭按钮必须在 setContentView 之后接 dismiss。
 */
public class TaskPanelShowTaskManagerStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/TaskPanel.java";

    private static final String SIG = "    public void showTaskManager() {";

    private static final String SIG_ROOT = "    private LinearLayout buildTaskManagerRoot() {";

    private static final String SIG_LABEL = "    private TextView buildTaskManagerNewLabel() {";

    private static final String SIG_HINT = "    private TextView buildTaskManagerHint() {";

    private static final String SIG_LIST = "    private void addTaskManagerList(LinearLayout root, final android.app.Dialog dlg,";

    private static final String SIG_CLOSE = "    private Button addTaskManagerCloseRow(LinearLayout root) {";

    private static final String[] MAIN = {
            "final android.app.Dialog dlg = new android.app.Dialog(act);",
            "LinearLayout root = buildTaskManagerRoot();",
            "root.addView(buildTaskManagerNewLabel());",
            "addTypeRow(root, dlg, com.linyuan.app.core.TaskFormText.typeAutoReply(),",
            "\"\",",
            "() -> showAutoReplyManager());",
            "addTypeRow(root, dlg, com.linyuan.app.core.TaskFormText.typeScheduledTask(),",
            "\"\",",
            "() -> showNormalTaskEditor(null));",
            "root.addView(buildTaskManagerHint());",
            "List<AutoReplyRule> rules = AutoReplyRule.list(this, false);",
            "List<AppDatabase.ScheduledTask> tasks = host.db().listScheduledTasks(false);",
            "if (rules.isEmpty() && tasks.isEmpty()) {",
            "this.showEmptyTaskManager(dlg, root);",
            "return;",
            "}",
            "addTaskManagerList(root, dlg, rules, tasks);",
            "Button close = addTaskManagerCloseRow(root);",
            "dlg.setContentView(root);",
            "this.applyDialogWindow(dlg, 0f);",
            "close.setOnClickListener(v -> dlg.dismiss());",
            "dlg.show();",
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
        fail("TaskPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesInOrder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showTaskManager must stay small (was 71 lines): " + b.size(), b.size() <= 30);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the background", all.contains("GradientDrawable"));
        assertFalse("main must not build a ScrollView", all.contains("new ScrollView("));
        assertFalse("main must not instantiate TextViews", all.contains("new TextView("));
        assertFalse("main must not format dates", all.contains("SimpleDateFormat"));
    }

    @Test
    public void helpersFollowTheMainMethodInAssemblyOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ROOT, SIG_LABEL, SIG_HINT, SIG_LIST, SIG_CLOSE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void rootKeepsRoundedSurface() {
        String b = bodyText(SIG_ROOT);
        assertTrue(b.contains("root.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("mbg.setColor(host.col(R.color.surface));"));
        assertTrue(b.contains("mbg.setCornerRadius(host.dp(20));"));
        assertTrue(b.contains("mbg.setStroke(host.dp(1), host.col(R.color.border));"));
        assertTrue(b.contains("root.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(12));"));
        assertTrue(b.contains("return root;"));
    }

    @Test
    public void labelAndHintKeepCopyAndVisibility() {
        String label = bodyText(SIG_LABEL);
        assertTrue(label.contains("newLabel.setText(com.linyuan.app.core.AutoReplyText.newManageLabel());"));
        assertTrue(label.contains("newLabel.setTextColor(host.col(R.color.muted));"));
        assertTrue(label.contains("newLabel.setTextSize(11);"));
        String hint = bodyText(SIG_HINT);
        assertTrue(hint.contains("hint.setVisibility(android.view.View.GONE);"));
        assertTrue(hint.contains("hint.setLineSpacing(host.dp(3), 1f);"));
        assertTrue(hint.contains("return hint;"));
    }

    @Test
    public void listKeepsScrollSizingAndCardOrder() {
        String b = bodyText(SIG_LIST);
        assertTrue(b.contains("ScrollView sv = new ScrollView(this);"));
        assertTrue(b.contains("LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams("));
        assertTrue(b.contains("ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);"));
        assertTrue(b.contains("slp.setMargins(0, host.dp(10), 0, 0);"));
        assertTrue(b.contains("new java.text.SimpleDateFormat(\"MM-dd HH:mm\", Locale.CHINA);"));
        int rulesLoop = b.indexOf("for (final AutoReplyRule r : rules)");
        int tasksLoop = b.indexOf("for (final AppDatabase.ScheduledTask t : tasks)");
        assertTrue("auto-reply cards must come first", rulesLoop >= 0 && tasksLoop > rulesLoop);
        assertTrue(b.contains("this.addAutoReplyCard(list, dlg, r, true);"));
        assertTrue(b.contains("this.buildTaskCard(list, dlg, t, fmt);"));
    }

    @Test
    public void closeRowKeepsGhostButton() {
        String b = bodyText(SIG_CLOSE);
        assertTrue(b.contains("cRow.setGravity(Gravity.END);"));
        assertTrue(b.contains("crLp.setMargins(0, host.dp(6), 0, 0);"));
        assertTrue(b.contains("Button cBtn = host.ghostBtn(CommonLabels.close());"));
        assertTrue(b.contains("root.addView(cRow, crLp);"));
        assertTrue(b.contains("return cBtn;"));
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
        fail("TaskPanel.java not found");
    }
}