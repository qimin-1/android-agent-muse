package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.SettingsLoader;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * 第 325 轮把 MainActivity 的 loadSettings 集群（聊天 / 记忆 / 搜索 / 辅助四段 + pref + 两次旧默认提示词迁移）
 * 搬进 core.SettingsLoader 后的行为与结构双重锁定。
 *
 * <p>行为面用 Map 支撑的假 Source 真跑：空来源必须得到 AppSettings 的默认值；全空白的字符串按缺省处理；
 * 类型化键位（int/float/long/boolean）按原键名读出；两条「发布过的旧默认提示词」要被换成当前默认并写回，
 * 用户自己写的提示词一个字都不许动。
 *
 * <p>结构面钉住：SettingsLoader 只经 Source 取数（不 import SharedPreferences），MainActivity 只剩一个
 * 匿名适配器，四段加载按 聊天 → 记忆 → 搜索 → 辅助 的顺序调用。
 */
public class SettingsLoaderTest {

    private static final String LOADER_REL = "src/main/java/com/linyuan/app/core/SettingsLoader.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";
    private static final String PROVIDER_REL = "src/main/java/com/linyuan/app/ProviderWiring.java";

    private static final class FakeSource implements SettingsLoader.Source {
        final Map<String, Object> values = new LinkedHashMap<String, Object>();
        final Map<String, String> writes = new LinkedHashMap<String, String>();

        FakeSource put(String key, Object value) {
            values.put(key, value);
            return this;
        }

        public String getString(String key, String fallback) {
            Object v = values.get(key);
            return v instanceof String ? (String) v : fallback;
        }

        public boolean getBoolean(String key, boolean fallback) {
            Object v = values.get(key);
            return v instanceof Boolean ? (Boolean) v : fallback;
        }

        public int getInt(String key, int fallback) {
            Object v = values.get(key);
            return v instanceof Integer ? (Integer) v : fallback;
        }

        public float getFloat(String key, float fallback) {
            Object v = values.get(key);
            return v instanceof Float ? (Float) v : fallback;
        }

        public long getLong(String key, long fallback) {
            Object v = values.get(key);
            return v instanceof Long ? (Long) v : fallback;
        }

        public void putString(String key, String value) {
            writes.put(key, value);
            values.put(key, value);
        }
    }

    private static List<String> cacheLoader;

    private static List<String> cacheMain;

    private static synchronized List<String> loaderLines() {
        if (cacheLoader == null) cacheLoader = readLines(LOADER_REL);
        return cacheLoader;
    }

    private static synchronized List<String> mainLines() {
        if (cacheMain == null) {
            cacheMain = readLines(MAIN_REL);
            cacheMain.addAll(readLines(PROVIDER_REL));
        }
        return cacheMain;
    }

    private static List<String> readLines(String rel) {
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

    private static int at(List<String> lines, String sig) {
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).equals(sig)) return i;
        fail("not found: " + sig);
        return -1;
    }

    /** 从源码里取出某个 `private static final String NAME =` 常量拼接后的字面量值。 */
    private static String constantText(String name) {
        List<String> lines = loaderLines();
        StringBuilder sb = new StringBuilder();
        boolean in = false;
        for (String line : lines) {
            if (!in && line.contains("String " + name + " =")) in = true;
            if (in) {
                Matcher m = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(line);
                while (m.find()) sb.append(unescape(m.group(1)));
                if (line.trim().endsWith(";")) break;
            }
        }
        assertTrue("constant not found: " + name, sb.length() > 0);
        return sb.toString();
    }

    private static String unescape(String s) {
        return s.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
    }

    @Test
    public void emptySourceYieldsDefaults() {
        AppSettings def = new AppSettings();
        AppSettings r = SettingsLoader.load(new FakeSource());
        assertNotNull(r);
        assertEquals("mode is pinned for old installs", "openai", r.mode);
        assertEquals(def.baseUrl, r.baseUrl);
        assertEquals(def.systemPrompt, r.systemPrompt);
        assertEquals(def.memoryIdleSeconds, r.memoryIdleSeconds);
        assertEquals(def.voiceprintThreshold, r.voiceprintThreshold, 0.0001);
    }

    @Test
    public void blankStringsFallBackButTypedValuesWin() {
        FakeSource f = new FakeSource()
                .put("baseUrl", "   ")
                .put("chatModel", "model-x")
                .put("memoryIdleSeconds", 42)
                .put("voiceprintThreshold", 0.51f)
                .put("personaLastDistillAt", 1700000000000L)
                .put("visionUseMainModel", true);
        AppSettings def = new AppSettings();
        AppSettings r = SettingsLoader.load(f);
        assertEquals("blank string must fall back", def.baseUrl, r.baseUrl);
        assertEquals("model-x", r.chatModel);
        assertEquals(42, r.memoryIdleSeconds);
        assertEquals(0.51, r.voiceprintThreshold, 0.0001);
        assertEquals(1700000000000L, r.personaLastDistillAt);
        assertTrue(r.visionUseMainModel);
    }

    @Test
    public void oldPromptWithMemoryMigratesAndWritesBack() {
        String old = constantText("OLD_DEFAULT_PROMPT_WITH_MEMORY");
        FakeSource f = new FakeSource().put("systemPrompt", old);
        AppSettings r = SettingsLoader.load(f);
        assertEquals("old prompt must be replaced by the current default",
                new AppSettings().systemPrompt, r.systemPrompt);
        assertEquals("migration must be persisted", r.systemPrompt, f.writes.get("systemPrompt"));
    }

    @Test
    public void oldPromptCallingManageMemoryMigratesAndWritesBack() {
        String old = constantText("OLD_DEFAULT_PROMPT_CALLING_MANAGE_MEMORY");
        FakeSource f = new FakeSource().put("systemPrompt", old);
        AppSettings r = SettingsLoader.load(f);
        assertEquals(new AppSettings().systemPrompt, r.systemPrompt);
        assertEquals(r.systemPrompt, f.writes.get("systemPrompt"));
    }

    @Test
    public void customPromptIsNeverTouched() {
        FakeSource f = new FakeSource().put("systemPrompt", "我自己的提示词，别动");
        AppSettings r = SettingsLoader.load(f);
        assertEquals("我自己的提示词，别动", r.systemPrompt);
        assertTrue("custom prompt must not be rewritten", f.writes.isEmpty());
    }

    @Test
    public void loaderOnlyUsesTheSourceInterface() {
        String all = String.join("\n", loaderLines());
        assertFalse("must not import Android prefs", all.contains("import android.content.SharedPreferences;"));
        assertTrue(all.contains("public interface Source {"));
        assertTrue(all.contains("public static AppSettings load(Source src) {"));
        assertTrue(all.contains("src.getString(key, \"\")"));
        assertTrue(all.contains("src.putString(\"systemPrompt\", result.systemPrompt);"));
    }

    @Test
    public void sectionsRunInOriginalOrder() {
        List<String> l = loaderLines();
        int load = at(l, "    public static AppSettings load(Source src) {");
        int chat = at(l, "    private static void loadChatFields(Source src, AppSettings d, AppSettings result) {");
        int mem = at(l, "    private static void loadMemoryFields(Source src, AppSettings d, AppSettings result) {");
        int sea = at(l, "    private static void loadSearchFields(Source src, AppSettings d, AppSettings result) {");
        int aux = at(l, "    private static void loadAuxFields(Source src, AppSettings d, AppSettings result) {");
        assertTrue(load < chat && chat < mem && mem < sea && sea < aux);
        String loadBody = String.join("\n", l.subList(load, chat));
        int c = loadBody.indexOf("loadChatFields(src, d, result);");
        int m = loadBody.indexOf("loadMemoryFields(src, d, result);");
        int s = loadBody.indexOf("loadSearchFields(src, d, result);");
        int a = loadBody.indexOf("loadAuxFields(src, d, result);");
        assertTrue(c >= 0 && c < m && m < s && s < a);
    }

    @Test
    public void mainActivityKeepsOnlyTheAdapter() {
        String all = String.join("\n", mainLines());
        assertTrue(all.contains("return SettingsLoader.load(new SettingsLoader.Source() {"));
        assertFalse("section loaders must have moved", all.contains("private void loadChatFields("));
        assertFalse("pref must have moved", all.contains("private String pref(SharedPreferences sp"));
        assertFalse("old prompt constants must have moved", all.contains("OLD_DEFAULT_PROMPT_WITH_MEMORY"));
        assertTrue("typed getters must be bridged", all.contains("public long getLong(String key, long fallback) { return sp.getLong(key, fallback); }"));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{LOADER_REL, MAIN_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }
}