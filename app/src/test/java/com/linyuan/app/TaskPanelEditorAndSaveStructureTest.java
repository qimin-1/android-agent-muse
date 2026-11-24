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
 * 锁住第 271 轮对 TaskPanel 两处长方法的拆分（r629 起自动回复编辑器整体外提到 AutoReplyEditor）：
 * <ul>
 *   <li>{@code showEditor} 主方法搭壳，日期/快捷/时间/预览四段交给 {@code wireSchedule}；</li>
 *   <li>{@code saveScheduledTask} 60 行 → 解析时分交给 {@code parseTimeFields}，新建与保存各成一个方法。</li>
 * </ul>
 *
 * <p>自动回复编辑器的默认值是产品语义：新建默认「周一到周日全选 + 21:00–03:00」（0x7F / 1380 / 180）；
 * 定时任务保存时「时非法退回 8、分非法退回 0、延迟非法退回 10」，并夹在 0–23 / 0–59；
 * 新建只在「填了模型或选了思考档」时才写覆盖字段，保存已有则无条件写回并「先取消旧排班再按启用状态重排」。
 * 任何一处走动都会让用户保存出一条时间错或排班重复的任务。
 */
public class TaskPanelEditorAndSaveStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/TaskPanel.java";

    /** r629 起自动回复编辑器整体外提到 AutoReplyEditor，编辑器结构断言跟着这个文件走。 */
    private static final String REL_EDITOR = "src/main/java/com/linyuan/app/ui/AutoReplyEditor.java";

    private static final String SIG_EDITOR = "    void showEditor(final AutoReplyRule existing) {";

    private static final String SIG_SCHED = "    private void wireSchedule(LinearLayout form, final int[] mask, final int[] startMin,";

    private static final String SIG_SAVE = "    private void saveScheduledTask(boolean isNew, AppDatabase.ScheduledTask existing, EditText titleEt,";

    private static final String SIG_PARSE = "    private static int[] parseTimeFields(EditText hourEt, EditText minEt, EditText delayEt) {";

    private static final String SIG_CREATE = "    private void createScheduledTask(String title, String prompt, int[] type, long timeMillis, int[] dow,";

    private static final String SIG_UPDATE = "    private void updateScheduledTask(AppDatabase.ScheduledTask existing, String title, String prompt, int[] type,";

    private static final String[] EDITOR_MAIN = {
            "final boolean isNew = existing == null;",
            "final AutoReplyRule r = isNew ? new AutoReplyRule() : existing;",
            "final Dialog dlg = new Dialog(ctx);",
            "LinearLayout root = buildEditorRoot();",
            "LinearLayout form = addForm(root);",
            "final EditText nameEt = host.field(form, com.linyuan.app.core.TaskFormText.ruleNameLabel(),",
            "isNew ? \"\" : r.name, com.linyuan.app.core.TaskFormText.ruleNameHint());",
            "addDaysLabel(form);",
            "final int[] mask = {isNew ? 0x7F : r.dayMask};",
            "final int[] startMin = {isNew ? 1380 : r.startMinute};",
            "final int[] endMin = {isNew ? 180 : r.endMinute};",
            "wireSchedule(form, mask, startMin, endMin);",
            "final String[] ruleModel = {r.model == null ? \"\" : r.model};",
            "final String[] ruleBase = {r.baseUrl == null ? \"\" : r.baseUrl};",
            "final String[] ruleKey = {r.apiKey == null ? \"\" : r.apiKey};",
            "final int[] ruleThink = {r.thinkLevel};",
            "addRuleModelRow(form, ruleModel, ruleBase, ruleKey);",
            "addRuleThinkRow(form, ruleThink);",
            "Button[] btns = addEditorButtons(root, isNew);",
            "final Button cancel = btns[0];",
            "final Button okBtn = btns[1];",
            "dlg.setContentView(root);",
            "host.applyWindow(dlg, 0.86f);",
            "dlg.show();",
            "cancel.setOnClickListener(v -> {",
            "dlg.dismiss();",
            "host.openManager();",
            "});",
            "okBtn.setOnClickListener(v -> saveRule(isNew, r, nameEt, mask, startMin, endMin,",
            "ruleModel, ruleBase, ruleKey, ruleThink, dlg));",
    };

    private static final String[] SAVE_MAIN = {
            "String title = titleEt.getText().toString().trim();",
            "String prompt = promptEt.getText().toString().trim();",
            "if (prompt.isEmpty()) { host.toast(com.linyuan.app.core.TaskFormText.promptRequired()); return; }",
            "if (title.isEmpty()) title = prompt.length() > 12 ? prompt.substring(0, 12) : prompt;",
            "int[] hm = parseTimeFields(hourEt, minEt, delayEt);",
            "int h = hm[0], m = hm[1], delay = hm[2];",
            "long timeMillis;",
            "if (type[0] == 0) {",
            "timeMillis = System.currentTimeMillis() + Math.max(1, delay) * 60_000L;",
            "} else {",
            "timeMillis = (long) h * 60 + m;",
            "}",
            "if (isNew) {",
            "createScheduledTask(title, prompt, type, timeMillis, dow, importantSw, notifySw,",
            "taskModel, taskBase, taskKey, taskThink);",
            "} else {",
            "updateScheduledTask(existing, title, prompt, type, timeMillis, dow, importantSw, notifySw,",
            "taskModel, taskBase, taskKey, taskThink);",
            "}",
            "showTaskManager();",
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

    private static List<String> editorCache;

    private static synchronized List<String> editorLines() {
        if (editorCache != null) return editorCache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL_EDITOR);
            if (f.isFile()) return editorCache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("AutoReplyEditor.java not found from " + new File("").getAbsolutePath());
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

    private static String editorBodyText(String sig) {
        List<String> lines = editorLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void editorMainOnlyAssemblesShell() {
        List<String> b = bodyAt(editorLines(), signatureAt(editorLines(), SIG_EDITOR));
        assertTrue("showEditor must stay small (was 58 lines): " + b.size(), b.size() <= 40);
        assertEquals("editor statement list changed", Arrays.asList(EDITOR_MAIN), statements(b));
    }

    @Test
    public void editorNoLongerWiresTheScheduleInline() {
        String all = editorBodyText(SIG_EDITOR);
        assertFalse("editor must not build the day picker", all.contains("buildDayPicker("));
        assertFalse("editor must not build time rows", all.contains("buildTimeRow("));
        assertFalse("editor must not run the refresh", all.contains("refreshAll[0].run();"));
    }

    @Test
    public void scheduleHelperKeepsOrderAndDefaults() {
        String b = editorBodyText(SIG_SCHED);
        assertTrue(b.contains("refreshAll[0] = buildRefreshAll(dayBtns, mask, startMin, endMin, startRef, endRef, previewRef);"));
        assertTrue(b.contains("this.buildDayPicker(form, mask, refreshAll, dayBtns);"));
        assertTrue(b.contains("this.buildDayQuickRow(form, mask, refreshAll);"));
        assertTrue(b.contains("TaskScheduleText.startLabel()"));
        assertTrue(b.contains("TaskScheduleText.startHint()"));
        assertTrue(b.contains("TaskScheduleText.endLabel()"));
        assertTrue(b.contains("TaskScheduleText.endHint()"));
        assertTrue(b.contains("previewRef[0] = addPreviewLine(form);"));
        assertTrue(b.contains("refreshAll[0].run();"));
        String main = editorBodyText(SIG_EDITOR);
        assertTrue("new-rule default week mask", main.contains("final int[] mask = {isNew ? 0x7F : r.dayMask};"));
        assertTrue("new-rule default start", main.contains("final int[] startMin = {isNew ? 1380 : r.startMinute};"));
        assertTrue("new-rule default end", main.contains("final int[] endMin = {isNew ? 180 : r.endMinute};"));
    }

    @Test
    public void saveMainOnlyParsesThenBranches() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_SAVE));
        assertTrue("saveScheduledTask must stay small (was 60 lines): " + b.size(), b.size() <= 26);
        assertEquals("save statement list changed", Arrays.asList(SAVE_MAIN), statements(b));
    }

    @Test
    public void saveHelpersFollowInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_SAVE);
        for (String sig : new String[]{SIG_PARSE, SIG_CREATE, SIG_UPDATE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the next step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void parseKeepsFallbacksAndClamps() {
        String b = bodyText(SIG_PARSE);
        assertTrue(b.contains("catch (Exception e) { h = 8; }"));
        assertTrue(b.contains("catch (Exception e) { m = 0; }"));
        assertTrue(b.contains("catch (Exception e) { delay = 10; }"));
        assertTrue(b.contains("h = Math.max(0, Math.min(23, h));"));
        assertTrue(b.contains("m = Math.max(0, Math.min(59, m));"));
        assertTrue(b.contains("return new int[]{h, m, delay};"));
    }

    @Test
    public void createKeepsOverrideGuardAndToast() {
        String b = bodyText(SIG_CREATE);
        assertTrue(b.contains("long id = host.db().insertScheduledTask(title, prompt, type[0], timeMillis, dow[0],"));
        assertTrue(b.contains("host.currentConversationId(), importantSw.isChecked(), notifySw.isChecked());"));
        assertTrue(b.contains("if (t != null && ((taskModel[0] != null && !taskModel[0].isEmpty()) || taskThink[0] >= 0)) {"));
        assertTrue(b.contains("t.baseUrl = taskBase[0];"));
        assertTrue(b.contains("TaskScheduler.schedule(this, t);"));
        assertTrue(b.contains("host.toast(com.linyuan.app.core.TaskFormText.created(scheduleText(t)));"));
    }

    @Test
    public void updateKeepsCancelThenRescheduleOnlyWhenEnabled() {
        String b = bodyText(SIG_UPDATE);
        assertTrue(b.contains("existing.scheduleType = type[0];"));
        assertTrue(b.contains("existing.model = taskModel[0] == null ? \"\" : taskModel[0];"));
        assertTrue(b.contains("host.db().updateScheduledTask(existing);"));
        assertTrue(b.contains("TaskScheduler.cancel(this, existing.id);"));
        assertTrue(b.contains("if (existing.enabled) {"));
        assertTrue(b.contains("AppDatabase.ScheduledTask fresh = host.db().getScheduledTask(existing.id);"));
        assertTrue(b.contains("TaskScheduler.schedule(this, fresh);"));
        assertTrue(b.contains("host.toast(com.linyuan.app.core.TaskFormText.saved());"));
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