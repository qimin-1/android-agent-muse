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
 * 锁住第 217 轮对 MainActivity.bindAuxProviders 的拆分：原来 57 行里连做「视觉/高德字段绑定 →
 * 六个密钥框打码开关 → 高德 SHA1 展示与复制 → 向量/视觉模型选择按钮」，现在主方法只留字段与三段调用。
 *
 * <p>这些是设置页的辅助区：六个密钥框必须全部挂上打码开关（漏一个就明文常显）、SHA1 文案要带包名且
 * 点击复制、两个「选择模型」按钮各自的 Provider→Model 二级选择不能串线（向量 vs 视觉）。
 */
public class MainActivityAuxProvidersBindStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private void bindAuxProviders() {";

    private static final String SIG_KEYS = "    private void attachAuxKeyToggles() {";

    private static final String SIG_SHA = "    private void bindAmapSha1Text() {";

    private static final String SIG_PICKERS = "    private void bindAuxModelPickers() {";

    private static final String[] MAIN = {
            "settingsVisionBaseUrl = findViewById(R.id.settingsVisionBaseUrl);",
            "settingsVisionModel = findViewById(R.id.settingsVisionModel);",
            "settingsVisionApiKey = findViewById(R.id.settingsVisionApiKey);",
            "settingsAmapApiKey = findViewById(R.id.settingsAmapApiKey);",
            "settingsVisionUseMain = findViewById(R.id.settingsVisionUseMainModel);",
            "attachAuxKeyToggles();",
            "bindAmapSha1Text();",
            "bindAuxModelPickers();",
            "hideBasicFeatureSettings();",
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
    public void mainOnlyBindsFieldsAndCallsThreeSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("bindAuxProviders must stay small (was 57 lines): " + b.size(), b.size() <= 14);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerMasksKeysOrWiresPickers() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not toggle masks", all.contains("attachPasswordToggle("));
        assertFalse("main must not read sha1 view", all.contains("amapSha1Text"));
        assertFalse("main must not wire model pickers", all.contains("pickProviderThenModel("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_KEYS, SIG_SHA, SIG_PICKERS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void keyTogglesCoverAllSixSecretFields() {
        String b = bodyText(SIG_KEYS);
        assertTrue(b.contains("EditText[] keyFields = new EditText[]{"));
        for (String f : new String[]{"settingsApiKey", "settingsSearchApiKey", "settingsSearchKeyPool",
                "settingsEmbeddingApiKey", "settingsVisionApiKey", "settingsAmapApiKey"}) {
            assertTrue("key field must stay masked-toggleable: " + f, b.contains(f));
        }
        assertTrue(b.contains("if (ke != null) attachPasswordToggle(ke);"));
        assertTrue(b.contains("com.linyuan.app.core.SettingsLogText.secretMaskInitFailed(e.getMessage())"));
    }

    @Test
    public void sha1TextKeepsPackageAndCopy() {
        String b = bodyText(SIG_SHA);
        assertTrue(b.contains("TextView sha = findViewById(R.id.amapSha1Text);"));
        assertTrue(b.contains("String fp = appSigningSha1();"));
        assertTrue(b.contains("sha.setText(com.linyuan.app.core.SystemPanelText.sha1Block(fp, getPackageName()));"));
        assertTrue(b.contains("cm.setPrimaryClip(android.content.ClipData.newPlainText(\"sha1\", fpCopy));"));
        assertTrue(b.contains("toast(com.linyuan.app.core.SystemPanelText.sha1Copied());"));
        assertTrue(b.contains("com.linyuan.app.core.SettingsLogText.amapSha1Failed(e.getMessage())"));
    }

    @Test
    public void modelPickersKeepEmbeddingAndVisionApart() {
        String b = bodyText(SIG_PICKERS);
        assertTrue(b.contains("findViewById(R.id.pickEmbeddingProviderButton)"));
        assertTrue(b.contains("bindModelButton(b2, textOf(settingsEmbeddingModel));"));
        assertTrue(b.contains("pickProviderThenModel(settingsEmbeddingBaseUrl, settingsEmbeddingApiKey, settingsEmbeddingModel)"));
        assertTrue(b.contains("findViewById(R.id.pickVisionProviderButton)"));
        assertTrue(b.contains("bindModelButton(b3, textOf(settingsVisionModel));"));
        assertTrue(b.contains("pickProviderThenModel(settingsVisionBaseUrl, settingsVisionApiKey, settingsVisionModel)"));
        assertTrue(b.contains("} catch (Exception ignored) { }"));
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