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
 * 锁住记忆整理设置块的拆分：MainActivity 只留一行委托，字段/选择器/保存/扫描/失败原因行
 * 都在 ui/MemorySettingsBinder 里；保存仍写三个字段，扫描空列表仍立刻返回，按钮禁用/恢复顺序不变。
 */
public class MainActivityAuxModelsBindStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String BINDER_REL = "src/main/java/com/linyuan/app/ui/MemorySettingsBinder.java";

    private static final String SIG_MAIN = "    private void bindAuxModels() {";

    private static final String SIG_BIND = "    public void bind() {";

    private static final String SIG_PICKER =
            "    private void bindModelPicker(Button pickMemory, EditText memoryBaseEt, EditText memoryModelEt) {";

    private static final String SIG_SAVE =
            "    private void bindSaveButton(Button memorySaveBtn, EditText memoryModelEt, EditText memoryBaseEt) {";

    private static final String SIG_SCAN =
            "    private void bindScanButton(final Button memoryScanBtn, final TextView memoryScanStatus) {";

    private static List<String> cache;

    private static List<String> binderCache;

    private static synchronized List<String> sourceLines() {
        if (cache == null) {
            cache = readLines(find(REL));
        }
        return cache;
    }

    private static synchronized List<String> binderLines() {
        if (binderCache == null) {
            binderCache = readLines(find(BINDER_REL));
        }
        return binderCache;
    }

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                return f;
            }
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

    private static int signatureAt(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) {
                    fail("signature appears more than once: " + sig.trim());
                }
                hit = i;
            }
        }
        assertTrue("method not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) {
            open++;
        }
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) {
                return lines.subList(open + 1, j);
            }
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) {
            if (!l.trim().isEmpty()) {
                out.add(l.trim());
            }
        }
        return out;
    }

    private static String bodyText(List<String> lines, String sig) {
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyDelegatesToBinder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_MAIN));
        assertEquals(java.util.Arrays.asList("memorySettings().bind();"), statements(b));
        assertFalse(String.join("\n", b).contains("scanAllHistory("));
    }

    @Test
    public void binderCollectsFieldsAndCallsThreeSteps() {
        List<String> b = bodyAt(binderLines(), signatureAt(binderLines(), SIG_BIND));
        assertTrue("bind() must stay small: " + b.size(), b.size() <= 25);
        String all = String.join("\n", b);
        assertTrue(all.contains("findViewById(R.id.memoryModelEdit)"));
        assertTrue(all.contains("findViewById(R.id.memoryBaseUrlEdit)"));
        assertTrue(all.contains("bindModelPicker(pickMemory, memoryBaseEt, memoryModelEt);"));
        assertTrue(all.contains("host.bindAuxThinkButton(R.id.memoryThinkButton, \"memoryThinkLevel\", ThinkLevelText.memoryLabel());"));
        assertTrue(all.contains("bindSaveButton(memorySaveBtn, memoryModelEt, memoryBaseEt);"));
        assertTrue(all.contains("bindScanButton(memoryScanBtn, memoryScanStatus);"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = binderLines();
        int prev = signatureAt(lines, SIG_BIND);
        for (String sig : new String[]{SIG_PICKER, SIG_SAVE, SIG_SCAN}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void pickerKeepsKeyWriteback() {
        String b = bodyText(binderLines(), SIG_PICKER);
        assertTrue(b.contains("if (pickMemory != null && memoryBaseEt != null && memoryModelEt != null) {"));
        assertTrue(b.contains("host.bindModelButton(pickMemory, host.settings().memoryModel);"));
        assertTrue(b.contains("host.pickProviderThenModel(mb, mm, key -> {"));
        assertTrue(b.contains("host.settings().memoryApiKey = key;"));
        assertTrue(b.contains("host.prefs().edit().putString(\"memoryApiKey\", key).apply();"));
    }

    @Test
    public void saveKeepsThreeFieldsAndRefresh() {
        String b = bodyText(binderLines(), SIG_SAVE);
        assertTrue(b.contains("host.settings().memoryModel = memoryModelEt == null ? \"\" : "
                + "memoryModelEt.getText().toString().trim();"));
        assertTrue(b.contains("host.settings().memoryBaseUrl = memoryBaseEt == null ? \"\" : "
                + "memoryBaseEt.getText().toString().trim();"));
        assertTrue(b.contains(".putString(\"memoryModel\", host.settings().memoryModel)"));
        assertTrue(b.contains(".putString(\"memoryBaseUrl\", host.settings().memoryBaseUrl)"));
        assertTrue(b.contains(".putString(\"memoryApiKey\", host.settings().memoryApiKey)"));
        assertTrue(b.contains("host.refreshModelButtons();"));
        assertTrue(b.contains("host.toast(ModelConfigText.memorySaved());"));
    }

    @Test
    public void scanKeepsEmptyGuardAndCompletionCallback() {
        String b = bodyText(binderLines(), SIG_SCAN);
        assertTrue(b.contains("final List<Long> convs = host.db().conversationsWithUnprocessed();"));
        assertTrue(b.contains("if (convs.isEmpty()) {"));
        assertTrue(b.contains("memoryScanStatus.setText(MemoryScanText.emptyStatus());"));
        assertTrue(b.contains("host.toast(MemoryScanText.emptyToast());"));
        assertTrue(b.contains("memoryScanBtn.setEnabled(false);"));
        assertTrue(b.contains("memoryScanStatus.setText(MemoryScanText.startStatus(convs.size()));"));
        assertTrue(b.contains("lastErrorView.setVisibility(TextView.GONE);"));
        assertTrue(b.contains("MemoryConsolidator.get(host.activity(), host.db()).scanAllHistory(host.settings(), () -> {"));
        assertTrue(b.contains("memoryScanBtn.setEnabled(true);"));
        assertTrue(b.contains("String err = MemoryConsolidator.lastErrorText();"));
        assertTrue(b.contains("showLastError();"));
    }

    @Test
    public void bothFilesStayCrlf() {
        assertCrlf(find(REL));
        assertCrlf(find(BINDER_REL));
    }

    private static void assertCrlf(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            assertTrue(f.getName() + " must stay CRLF", text.contains("\r\n"));
            assertEquals("no bare LF lines allowed in " + f.getName(),
                    text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}