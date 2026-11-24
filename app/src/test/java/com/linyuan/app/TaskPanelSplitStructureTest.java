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
 * 锁住 r629 对 TaskPanel 第四刀的外提：自动回复的权限行、总开关与规则编辑器
 * （含日期/快捷/时间/预览与保存）整体搬进 AutoReplyEditor，TaskPanel 只留一行委托，
 * 并把「新建规则默认周一到周日全选 + 21:00–03:00」这类产品语义冻在新文件里。
 */
public class TaskPanelSplitStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/TaskPanel.java";

    private static final String EDITOR = "src/main/java/com/linyuan/app/ui/AutoReplyEditor.java";

    private static List<String> lines(String rel) {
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

    private static int bodySize(List<String> src, String sig) {
        int decl = -1;
        for (int i = 0; i < src.size(); i++) {
            if (src.get(i).equals(sig)) decl = i;
        }
        assertTrue("method not found: " + sig.trim(), decl >= 0);
        int open = decl;
        while (!src.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < src.size(); j++) {
            for (char c : src.get(j).toCharArray()) {
                if (c == '{') depth++;
                if (c == '}') depth--;
            }
            if (depth == 0) return j - open - 1;
        }
        throw new AssertionError("unterminated method: " + sig.trim());
    }

    @Test
    public void panelStaysUnderTheLineLimit() {
        int n = lines(PANEL).size();
        assertTrue("TaskPanel is " + n + " lines", n <= 1000);
    }

    @Test
    public void editorCarriesTheWholeAutoReplyCluster() {
        List<String> src = lines(EDITOR);
        String all = String.join("\n", src);
        assertTrue("AutoReplyEditor is only " + src.size() + " lines", src.size() > 300);
        for (String moved : new String[]{
                "void wireMasterSwitch(",
                "void refreshLastEvent(",
                "void refreshPermHint(",
                "void showPermissionPrompt(",
                "void maybeShowBlockedNotice(",
                "void showEditor(",
                "private void saveRule(",
                "private void wireSchedule(",
                "private void buildDayPicker(",
                "private Runnable buildRefreshAll(",
                "private void refreshDayButtons(",
                "private void pickTime("}) {
            assertTrue(moved + " must live in AutoReplyEditor", all.contains(moved));
        }
    }

    @Test
    public void panelOnlyKeepsThinDelegates() {
        String all = String.join("\n", lines(PANEL));
        for (String call : new String[]{
                "autoReplyEditor.wireMasterSwitch(master, perm);",
                "autoReplyEditor.refreshLastEvent(tv);",
                "autoReplyEditor.refreshPermHint(tv);",
                "autoReplyEditor.showPermissionPrompt();",
                "autoReplyEditor.showEditor(existing);",
                "autoReplyEditor.maybeShowBlockedNotice();"}) {
            assertTrue("missing delegate: " + call, all.contains(call));
        }
        // 搬走的实现不许回流
        for (String gone : new String[]{
                "private void buildDayPicker(",
                "buildAutoReplyEditorRoot(",
                "private void saveAutoReplyRule(",
                "private void pickTime(",
                "refreshDayButtons("}) {
            assertFalse(gone + " must not be back in TaskPanel", all.contains(gone));
        }
    }

    @Test
    public void editorKeepsDefaultsAndWording() {
        String all = String.join("\n", lines(EDITOR));
        // 新建默认：周一到周日全选 + 21:00–03:00
        assertTrue(all.contains("final int[] mask = {isNew ? 0x7F : r.dayMask};"));
        assertTrue(all.contains("final int[] startMin = {isNew ? 1380 : r.startMinute};"));
        assertTrue(all.contains("final int[] endMin = {isNew ? 180 : r.endMinute};"));
        // 日历按钮尺寸与对话框高度属于视觉契约
        assertTrue(all.contains("final int DAY_BTN = host.dp(44);"));
        assertTrue(all.contains("host.applyWindow(dlg, 0.86f);"));
        // 文案仍走 core 的文本助手
        assertTrue(all.contains("TaskFormText.atLeastOneDay()"));
        assertTrue(all.contains("AutoReplyText.weekdayButton("));
        assertTrue(all.contains("TaskScheduleText.hourPickerTitle(title)"));
    }

    @Test
    public void hostFactoryStaysSmall() {
        int n = bodySize(lines(PANEL), "    private AutoReplyEditor.Host makeEditorHost() {");
        assertTrue("makeEditorHost body is " + n + " lines (budget 40)", n <= 40);
    }

    @Test
    public void lineEndingsStayConsistent() {
        for (String rel : new String[]{PANEL, EDITOR}) {
            String text = raw(rel);
            int crlf = text.split("\r\n", -1).length - 1;
            int lf = text.split("\n", -1).length - 1;
            if (crlf > 0) assertEquals(rel + ": no bare LF lines when CRLF is used", crlf, lf);
            else assertEquals(rel + ": no stray CR when LF is used", 0,
                    text.split("\r", -1).length - 1);
        }
    }

    private static String raw(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found");
        return null;
    }
}