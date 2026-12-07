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
 * 锁住设置页辅助区外提：MainActivity 只绑字段并调用 AuxSettingsBinder，
 * 六个密钥框打码、SHA1 展示/复制、向量/视觉选择器、压缩模型保存都在新类里。
 */
public class MainActivityAuxProvidersBindStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String BINDER_REL = "src/main/java/com/linyuan/app/ui/AuxSettingsBinder.java";

    private static final String SIG = "    private void bindAuxProviders() {";

    private static final String SIG_KEYS = "    public void attachKeyToggles(EditText... keyFields) {";

    private static final String SIG_SHA = "    public void bindAmapSha1() {";

    private static final String SIG_PICKERS = "    public void bindAuxModelPickers(EditText embeddingBase, EditText embeddingApiKey, EditText embeddingModel,";

    private static final String SIG_COMPACT = "    public void bindCompactControls() {";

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

    private static String bodyText(List<String> lines, String sig) {
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyBindsFieldsAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("bindAuxProviders must stay small: " + b.size(), b.size() <= 20);
        String all = String.join("\n", b);
        assertTrue(all.contains("auxSettings().attachKeyToggles(settingsApiKey, settingsSearchApiKey, "
                + "settingsSearchKeyPool,"));
        assertTrue(all.contains("settingsEmbeddingApiKey, settingsVisionApiKey, settingsAmapApiKey);"));
        assertTrue(all.contains("auxSettings().bindAmapSha1();"));
        assertTrue(all.contains("auxSettings().bindAuxModelPickers(settingsEmbeddingBaseUrl, "
                + "settingsEmbeddingApiKey,"));
        assertTrue(all.contains("settingsEmbeddingModel, settingsVisionBaseUrl, settingsVisionApiKey, "
                + "settingsVisionModel);"));
        assertTrue(all.contains("hideBasicFeatureSettings();"));
        assertFalse(all.contains("attachPasswordToggle("));
        assertFalse(all.contains("sha1Block("));
    }

    @Test
    public void binderOwnsKeyTogglesAndSha1() {
        String keys = bodyText(binderLines(), SIG_KEYS);
        assertTrue(keys.contains("for (EditText ke : keyFields) {"));
        assertTrue(keys.contains("host.attachPasswordToggle(ke);"));
        assertTrue(keys.contains("SettingsLogText.secretMaskInitFailed"));

        String sha = bodyText(binderLines(), SIG_SHA);
        assertTrue(sha.contains("host.activity().findViewById(R.id.amapSha1Text)"));
        assertTrue(sha.contains("String fp = host.appSigningSha1();"));
        assertTrue(sha.contains("SystemPanelText.sha1Block(fp, host.packageName())"));
        assertTrue(sha.contains("ClipData.newPlainText(\"sha1\", fpCopy)"));
        assertTrue(sha.contains("host.toast(SystemPanelText.sha1Copied());"));
    }

    @Test
    public void pickersKeepEmbeddingAndVisionApart() {
        String b = bodyText(binderLines(), SIG_PICKERS);
        assertTrue(b.contains("findViewById(R.id.pickEmbeddingProviderButton)"));
        assertTrue(b.contains("host.bindModelButton(b2, textOf(embeddingModel));"));
        assertTrue(b.contains("embeddingBase, embeddingApiKey, embeddingModel"));
        assertTrue(b.contains("findViewById(R.id.pickVisionProviderButton)"));
        assertTrue(b.contains("host.bindModelButton(b3, textOf(visionModel));"));
        assertTrue(b.contains("visionBase, visionApiKey, visionModel"));
    }

    @Test
    public void compactSaveKeepsFourPrefsAndAutoEnable() {
        String b = bodyText(binderLines(), SIG_COMPACT);
        assertTrue(b.contains("host.settings().compactModel = compactModelEt == null ? \"\""));
        assertTrue(b.contains("host.settings().compactBaseUrl = compactBaseEt == null ? \"\""));
        assertTrue(b.contains("host.settings().compactEnabled = true;"));
        assertTrue(b.contains(".putString(\"compactModel\", host.settings().compactModel)"));
        assertTrue(b.contains(".putString(\"compactBaseUrl\", host.settings().compactBaseUrl)"));
        assertTrue(b.contains(".putString(\"compactApiKey\", host.settings().compactApiKey)"));
        assertTrue(b.contains(".putBoolean(\"compactEnabled\", true)"));
        assertTrue(b.contains("host.toast(ModelConfigText.compactSaved());"));
    }

    @Test
    public void helperOrderInBinder() {
        List<String> lines = binderLines();
        int prev = signatureAt(lines, SIG_KEYS);
        for (String sig : new String[]{SIG_SHA, SIG_PICKERS, SIG_COMPACT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow: " + sig.trim(), at > prev);
            prev = at;
        }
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