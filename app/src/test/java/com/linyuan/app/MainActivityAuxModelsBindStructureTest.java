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
 * 锁住第 218 轮对 MainActivity.bindAuxModels 的拆分：原来 57 行里连做「记忆整理模型字段与选择器 →
 * 保存按钮 → 历史扫描按钮（空列表提示、禁用、完成回调）」，现在主方法只取控件、填值、四段调用。
 *
 * <p>记忆整理是后台批量任务：扫描时按钮必须禁用、结束必须恢复；空列表要提示「没有待整理」且立刻返回；
 * 失败原因要落在按钮下方的视图里。任何一处走动，用户会看到按钮卡死或重复扫描。
 */
public class MainActivityAuxModelsBindStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private void bindAuxModels() {";

    private static final String SIG_PICKER =
            "    private void bindMemoryModelPicker(Button pickMemory, EditText memoryBaseEt, EditText memoryModelEt) {";

    private static final String SIG_SAVE =
            "    private void bindMemorySaveButton(Button memorySaveBtn, EditText memoryModelEt, EditText memoryBaseEt) {";

    private static final String SIG_SCAN =
            "    private void bindMemoryScanButton(final Button memoryScanBtn, final TextView memoryScanStatus) {";

    private static final String[] MAIN = {
            "// 记忆整理模型：和主对话分开配。留空则回落到主对话模型/地址/密钥。",
            "EditText memoryModelEt = findViewById(R.id.memoryModelEdit);",
            "EditText memoryBaseEt = findViewById(R.id.memoryBaseUrlEdit);",
            "Button memorySaveBtn = findViewById(R.id.memorySaveModelButton);",
            "Button pickMemory = findViewById(R.id.pickMemoryProviderButton);",
            "bindMemoryModelPicker(pickMemory, memoryBaseEt, memoryModelEt);",
            "if (memoryModelEt != null) memoryModelEt.setText(settings.memoryModel);",
            "if (memoryBaseEt != null) memoryBaseEt.setText(settings.memoryBaseUrl);",
            "bindAuxThinkButton(R.id.memoryThinkButton, \"memoryThinkLevel\", "
            + "com.linyuan.app.core.ThinkLevelText.memoryLabel());",
            "bindMemorySaveButton(memorySaveBtn, memoryModelEt, memoryBaseEt);",
            "final Button memoryScanBtn = findViewById(R.id.memoryScanAllButton);",
            "final TextView memoryScanStatus = findViewById(R.id.memoryScanStatus);",
            "bindMemoryScanButton(memoryScanBtn, memoryScanStatus);",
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
    public void mainOnlyCollectsFillsAndCallsThreeSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("bindAuxModels must stay small (was 57 lines): " + b.size(), b.size() <= 20);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerSavesOrScans() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not persist models", all.contains("putString(\"memoryModel\""));
        assertFalse("main must not scan history", all.contains("scanAllHistory("));
        assertFalse("main must not query conversations", all.contains("conversationsWithUnprocessed("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PICKER, SIG_SAVE, SIG_SCAN}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void pickerKeepsKeyWriteback() {
        String b = bodyText(SIG_PICKER);
        assertTrue(b.contains("if (pickMemory != null && memoryBaseEt != null && memoryModelEt != null) {"));
        assertTrue(b.contains("bindModelButton(pickMemory, settings.memoryModel);"));
        assertTrue(b.contains("pickProviderThenModel(mb, null, mm2, key -> {"));
        assertTrue(b.contains("settings.memoryApiKey = key;"));
        assertTrue(b.contains("putString(\"memoryApiKey\", key).apply();"));
    }

    @Test
    public void saveKeepsThreeFieldsAndRefresh() {
        String b = bodyText(SIG_SAVE);
        assertTrue(b.contains("settings.memoryModel = memoryModelEt == null ? \"\" : memoryModelEt.getText().toString().trim();"));
        assertTrue(b.contains("settings.memoryBaseUrl = memoryBaseEt == null ? \"\" : memoryBaseEt.getText().toString().trim();"));
        assertTrue(b.contains(".putString(\"memoryModel\", settings.memoryModel)"));
        assertTrue(b.contains(".putString(\"memoryBaseUrl\", settings.memoryBaseUrl)"));
        assertTrue(b.contains(".putString(\"memoryApiKey\", settings.memoryApiKey)"));
        assertTrue(b.contains("refreshModelButtons();"));
        assertTrue(b.contains("toast(com.linyuan.app.core.ModelConfigText.memorySaved());"));
    }

    @Test
    public void scanKeepsEmptyGuardAndCompletionCallback() {
        String b = bodyText(SIG_SCAN);
        assertTrue(b.contains("final java.util.List<Long> convs = db.conversationsWithUnprocessed();"));
        assertTrue(b.contains("if (convs.isEmpty()) {"));
        assertTrue(b.contains("memoryScanStatus.setText(com.linyuan.app.core.MemoryScanText.emptyStatus());"));
        assertTrue(b.contains("toast(com.linyuan.app.core.MemoryScanText.emptyToast());"));
        assertTrue(b.contains("memoryScanBtn.setEnabled(false);"));
        assertTrue(b.contains("memoryScanStatus.setText(com.linyuan.app.core.MemoryScanText.startStatus(convs.size()));"));
        assertTrue(b.contains("memoryLastErrorView.setVisibility(View.GONE);"));
        assertTrue(b.contains("MemoryConsolidator.get(this, db).scanAllHistory(settings, () -> {"));
        assertTrue(b.contains("memoryScanBtn.setEnabled(true);"));
        assertTrue(b.contains("String err = MemoryConsolidator.lastErrorText();"));
        assertTrue(b.contains("showMemoryLastError();"));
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