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
 * 锁住第 295 轮对 MainActivity.showTaskModelPicker 的拆分：原来 59 行里同时做「拼服务商清单、算当前选中项、
 * 再套两层列表选择器」，现在主方法只做「守卫 → 建三张表 → 交给三个 helper」。
 *
 * <p>这是任务级模型选择的唯一入口：没有服务商时只弹一次提示并保持全局设置；首项固定「跟随全局设置」，
 * 选中即清空三处输出；选了服务商后按 baseUrl 现算当前项，模型列表为空要提示，选中后写回 model/base/key
 * 三处并 toast。
 */
public class MainActivityTaskModelPickerStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG =
            "    @Override public void showTaskModelPicker(final String[] modelOut, final String[] baseOut,";

    private static final String SIG_CHOICES =
            "    private void buildProviderChoices(List<AppDatabase.GmProvider> provs, List<String> names,";

    private static final String SIG_INDEX =
            "    private int taskModelCurrentIndex(List<AppDatabase.GmProvider> ordered, String[] baseOut, String[] modelOut) {";

    private static final String SIG_PICKED =
            "    private void handleProviderPicked(int which, List<AppDatabase.GmProvider> ordered, String[] modelOut,";

    private static final String[] MAIN = {
            "List<AppDatabase.GmProvider> provs = db.listGmProviders();",
            "if (provs.isEmpty()) {",
            "showStyledConfirm(com.linyuan.app.core.TaskModelPickerText.notConfiguredTitle(),",
            "com.linyuan.app.core.TaskModelPickerText.notConfiguredBody(),",
            "com.linyuan.app.core.TaskModelPickerText.acknowledgeButton(), false, null);",
            "return;",
            "}",
            "final java.util.List<String> names = new java.util.ArrayList<>();",
            "final java.util.List<String> subs = new java.util.ArrayList<>();",
            "final java.util.List<AppDatabase.GmProvider> ordered = new java.util.ArrayList<>();",
            "buildProviderChoices(provs, names, subs, ordered);",
            "int cur = taskModelCurrentIndex(ordered, baseOut, modelOut);",
            "showStyledListPicker(null, com.linyuan.app.core.TaskModelPickerText.providerPickerTitle(),",
            "names.toArray(new String[0]), subs.toArray(new String[0]), cur,",
            "which -> handleProviderPicked(which, ordered, modelOut, baseOut, keyOut, onDone));",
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
    public void mainOnlyAssemblesThePickers() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showTaskModelPicker must stay under the 55-line bar (was 59): " + b.size(), b.size() <= 24);
        assertEquals("task model picker statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsRowsOrNestsPickers() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not loop providers", all.contains("for (AppDatabase.GmProvider p : provs)"));
        assertFalse("main must not compute model index", all.contains("models.indexOf("));
        assertFalse("main must not nest the model picker", all.contains("\"选择模型（\""));
        assertFalse("main must not write the outputs", all.contains("modelOut[0] = models.get("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_CHOICES, SIG_INDEX, SIG_PICKED}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void choicesKeepSeedAndPerProviderRows() {
        String b = bodyText(SIG_CHOICES);
        assertTrue(b.contains("names.add(com.linyuan.app.core.TaskModelPickerText.followGlobal());"));
        assertTrue(b.contains("subs.add(com.linyuan.app.core.TaskModelPickerText.followGlobalSubtitle());"));
        assertTrue(b.contains("ordered.add(null);"));
        assertTrue(b.contains("ProviderChoiceText.name(p.name, p.id)"));
        assertTrue(b.contains("ProviderChoiceText.subtitle(p.baseUrl, p.modelList().size())"));
        assertTrue(b.contains("ordered.add(p);"));
    }

    @Test
    public void indexKeepsBaseUrlMatch() {
        String b = bodyText(SIG_INDEX);
        assertTrue(b.contains("int cur = 0;"));
        assertTrue(b.contains("if (baseOut[0] != null && !baseOut[0].isEmpty()) {"));
        assertTrue(b.contains("for (int i = 1; i < ordered.size(); i++) {"));
        assertTrue(b.contains("if (p != null && baseOut[0].equals(p.baseUrl)) { cur = i; break; }"));
        assertTrue(b.contains("if (cur == 0 && modelOut[0] != null && !modelOut[0].isEmpty()) cur = 0;"));
        assertTrue(b.contains("return cur;"));
    }

    @Test
    public void pickedKeepsFollowGlobalAndModelWriteBack() {
        String b = bodyText(SIG_PICKED);
        assertTrue(b.contains("if (which == 0) {"));
        assertTrue(b.contains("modelOut[0] = \"\"; baseOut[0] = \"\"; keyOut[0] = \"\";"));
        assertTrue(b.contains("onDone.run();"));
        assertTrue(b.contains("AppDatabase.GmProvider p = ordered.get(which);"));
        assertTrue(b.contains("if (p == null) return;"));
        assertTrue(b.contains("toast(com.linyuan.app.core.ModelConfigText.noModelsHint());"));
        assertTrue(b.contains("int mcur = models.indexOf(modelOut[0]);"));
        assertTrue(b.contains("showStyledListPicker(null, "
                + "com.linyuan.app.core.TaskModelPickerText.modelPickerTitle(p.name),"));
        assertTrue(b.contains("modelOut[0] = models.get(mi);"));
        assertTrue(b.contains("baseOut[0] = p.baseUrl == null ? \"\" : p.baseUrl;"));
        assertTrue(b.contains("keyOut[0] = p.apiKey == null ? \"\" : p.apiKey;"));
        assertTrue(b.contains("toast(com.linyuan.app.core.ModelConfigText.taskWillUse(modelOut[0]));"));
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
        fail("MainActivity.java not found");
    }
}