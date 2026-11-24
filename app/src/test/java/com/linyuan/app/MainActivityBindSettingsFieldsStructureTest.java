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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

/**
 * 锁住第 198 轮对 MainActivity.bindSettingsFields 的拆分：原来 64 行把设置页 49 个控件的 findViewById
 * 和系统提示词的滚动/全屏/预览接线全铺在一条方法里，现在主方法只清语言占位并按域调三次。
 *
 * <p>设置页控件一旦漏绑，回填与保存就会静默失效（有的字段读不到就写默认值）。所以这里既钉每个域的
 * 控件清单，也钉「同一个 id 不许在两个域里各绑一次」。
 */
public class MainActivityBindSettingsFieldsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/SettingsFormPanel.java";

    private static final String MAIN_FILE = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private void bindSettingsFields() {";

    private static final String SIG_CHAT = "    private void bindChatSettingFields() {";

    private static final String SIG_MEMORY = "    private void bindMemorySettingFields() {";

    private static final String SIG_SEARCH = "    private void bindSearchSettingFields() {";

    private static final String[] MAIN = {
            "settingsLanguage = null;",
            "bindChatSettingFields();",
            "bindMemorySettingFields();",
            "bindSearchSettingFields();",
    };

    private static final String[] CHAT_IDS = {
            "settingsRate", "settingsSystemPrompt", "settingsTemperature", "settingsMaxTokens",
            "settingsTopP", "settingsThinkingSwitch", "settingsFrequencyPenalty", "settingsPresencePenalty",
    };

    private static final String[] MEMORY_IDS = {
            "settingsMemoryEnabledSwitch", "settingsMemoryUseVectorSwitch",
            "settingsMemoryUseLlmExtractSwitch", "settingsEntityEnabledSwitch", "settingsMemoryTimeDecay",
            "settingsEmbeddingModel", "settingsEmbeddingBaseUrl", "settingsEmbeddingApiKey",
            "settingsConnectTimeout", "settingsReadTimeout", "settingsMemoryExtractMaxTokens",
            "settingsMemoryExtractTemperature", "settingsMemoryWeightImportance",
            "settingsMemoryWeightVector", "settingsMemoryWeightTime", "settingsContextBudgetTokens",
            "settingsMemoryStoreBudgetTokens", "settingsShortTermBudgetTokens",
            "settingsSelfStoreBudgetTokens", "settingsMemorySearchLimit", "settingsMaxToolIterations",
            "settingsUseMemoryToolsSwitch",
    };

    private static final String[] SEARCH_IDS = {
            "settingsWebSearchSwitch", "settingsGroupNotifySwitch", "settingsChatNotifySwitch",
            "settingsGroupSoundButton", "settingsChatSoundButton", "settingsGroupSoundTest",
            "settingsChatSoundTest", "settingsSearchKeyPool", "settingsPoolCooldown", "settingsPoolStatus",
            "settingsWebSearchApiUrl", "settingsSearchBaseUrl", "settingsSearchApiKey",
            "settingsSearchCount", "settingsSearchFreshness", "settingsSearchMinGap",
            "settingsSearchPerMinute", "testSearchServiceButton",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = hostless(readLines(f));
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    /** L-011：外提后的宿主前缀 a. 在断言层面还原。 */
    private static List<String> hostless(List<String> lines) {
        List<String> out = new ArrayList<String>();
        for (String l : lines) out.add(l.replaceAll("(?<![\\w])a\\.", ""));
        return out;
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
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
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
    public void mainOnlyClearsLanguageAndCallsThreeGroups() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("bindSettingsFields must stay tiny (was 64 lines): " + b.size(), b.size() <= 8);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBindsAnything() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not call findViewById", all.contains("findViewById("));
        assertFalse("main must not wire listeners", all.contains("setOnClickListener("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_CHAT, SIG_MEMORY, SIG_SEARCH}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void chatGroupBindsItsIdsAndWiresThePrompt() {
        String b = bodyText(SIG_CHAT);
        for (String id : CHAT_IDS) assertTrue("chat must bind " + id, b.contains("R.id." + id));
        assertTrue(b.contains("settingsSystemPrompt.setVerticalScrollBarEnabled(true);"));
        assertTrue(b.contains("settingsSystemPrompt.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);"));
        assertTrue(b.contains("requestDisallowInterceptTouchEvent(true);"));
        assertTrue(b.contains("expandSp.setOnClickListener(v -> showSystemPromptFullScreen());"));
        assertTrue(b.contains("previewSp.setOnClickListener(v -> showSystemPromptPreview());"));
    }

    @Test
    public void memoryGroupBindsItsIds() {
        String b = bodyText(SIG_MEMORY);
        for (String id : MEMORY_IDS) assertTrue("memory must bind " + id, b.contains("R.id." + id));
    }

    @Test
    public void searchGroupBindsItsIdsAndTestButton() {
        String b = bodyText(SIG_SEARCH);
        for (String id : SEARCH_IDS) assertTrue("search must bind " + id, b.contains("R.id." + id));
        assertTrue(b.contains("if (testSearchBtn != null) testSearchBtn.setOnClickListener(v -> testSearchService());"));
    }

    @Test
    public void noIdIsBoundTwice() {
        Set<String> seen = new HashSet<String>();
        for (String sig : new String[]{SIG_CHAT, SIG_MEMORY, SIG_SEARCH}) {
            String b = bodyText(sig);
            int from = 0;
            while (true) {
                int at = b.indexOf("R.id.", from);
                if (at < 0) break;
                int end = at + 5;
                while (end < b.length() && (Character.isLetterOrDigit(b.charAt(end)) || b.charAt(end) == '_')) end++;
                String id = b.substring(at + 5, end);
                assertTrue("id bound twice: " + id, seen.add(id));
                from = end;
            }
        }
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, MAIN_FILE);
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