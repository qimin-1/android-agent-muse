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
 * 锁住第 191 轮对 MainActivity.runPersonaDistillation 的拆分：原来 71 行里连做「守卫 → 拼单聊/群聊样本 →
 * 截断 → 选模型 → 调蒸馏 → 落库/同步/提示 → 失败复位」，现在主方法只做状态与编排，细节分给
 * buildPersonaDialogue / persistPersonaProfile / failPersonaDistillation。
 *
 * <p>画像蒸馏决定「它眼里我是什么样的人」，样本范围、12 万字符截断、不足 5 条放弃、
 * 失败必须复位 personaDistilling（否则永远显示蒸馏中）——这四处都不能漏。
 */
public class MainActivityPersonaDistillStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/PersonaPanel.java";

    private static final String MAIN_FILE = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private void runPersonaDistillation(boolean manual) {";

    private static final String[] MAIN = {
            "if (personaDistilling) { if (manual) toast(com.linyuan.app.core.PersonaActionText.distilling()); return; }",
            "if (!settings.personaDistillEnabled && !manual) return;",
            "personaDistilling = true;",
            "if (manual) toast(com.linyuan.app.core.PersonaActionText.start());",
            "bgExecute(() -> {",
            "try {",
            "final PersonaDialogue dialogue = buildPersonaDialogue();",
            "if (dialogue == null) {",
            "personaDistilling = false;",
            "runOnUiThread(() -> { if (manual) toast(com.linyuan.app.core.PersonaActionText.tooFew()); });",
            "return;",
            "}",
            "String model = isBlank(settings.personaModel) ? settings.chatModel : settings.personaModel;",
            "String baseUrl = isBlank(settings.personaBaseUrl) ? settings.chatBaseUrl : settings.personaBaseUrl;",
            "String apiKey = isBlank(settings.personaApiKey) ? settings.chatApiKey : settings.personaApiKey;",
            "String profile = AiClient.distillUserPersona(model, baseUrl, apiKey,",
            "settings.personaProfile, dialogue.text, dialogue.privateCount, dialogue.groupCount,",
            "settings.personaThinkLevel);",
            "persistPersonaProfile(profile, dialogue.privateCount + dialogue.groupCount);",
            "syncSelfPersonaToGroup();",
            "personaDistilling = false;",
            "final int pc = dialogue.privateCount, gc = dialogue.groupCount;",
            "runOnUiThread(() -> {",
            "if (manual) toast(com.linyuan.app.core.PersonaActionText.done(pc, gc));",
            "updatePersonaStatusUi();",
            "});",
            "} catch (Exception e) {",
            "failPersonaDistillation(e, manual);",
            "}",
            "});",
    };

    private static final String[] HELPERS = {
            "buildPersonaDialogue", "persistPersonaProfile", "failPersonaDistillation",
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

    /** L-011：外提后的宿主前缀 a. 在断言层面还原，保持原语句文本不变。 */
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
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") && t.contains(" " + name + "(")) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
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

    private static String bodyText(String name) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, declIndex(lines, name)));
    }

    @Test
    public void mainKeepsOnlyStateAndOrchestration() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("runPersonaDistillation must stay small (was 71 lines): " + b.size(), b.size() <= 36);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTheSample() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not query messages", all.contains("listRecentMessages("));
        assertFalse("main must not query group messages", all.contains("listRecentGmMessages("));
        assertFalse("main must not persist prefs", all.contains("getSharedPreferences(PREFS, MODE_PRIVATE).edit()"));
    }

    @Test
    public void everyHelperIsDeclaredOnce() {
        List<String> lines = sourceLines();
        for (String name : HELPERS) {
            int decl = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private ") && t.contains(" " + name + "(")) decl++;
            }
            assertEquals("decl count for " + name, 1, decl);
        }
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void sampleHolderHasCounts() {
        String all = String.join("\n", sourceLines());
        assertTrue("PersonaDialogue holder missing", all.contains("private static final class PersonaDialogue"));
        assertTrue(all.contains("final String text;"));
        assertTrue(all.contains("final int privateCount;"));
        assertTrue(all.contains("final int groupCount;"));
    }

    @Test
    public void sampleKeepsScopeAndTrim() {
        String b = bodyText("buildPersonaDialogue");
        assertTrue(b.contains("db.listRecentMessages(300)"));
        assertTrue(b.contains("db.listRecentGmMessages(300)"));
        assertTrue(b.contains("PersonaDialogueText.stripInternalMarkers(m.content)"));
        assertTrue(b.contains("com.linyuan.app.core.GmExportText.groupHeader()"));
        assertTrue(b.contains("PersonaDialogueText.hasEnough(privateCount, groupCount)"));
        assertTrue(b.contains("PersonaDialogueText.cap(sb.toString())"));
        assertFalse(b.contains("MAX_CHARS = 120000"));
        assertFalse(b.contains("（较早的对话已省略）"));
        assertTrue(b.contains("return new PersonaDialogue(dialogue, privateCount, groupCount);"));
    }

    @Test
    public void persistWritesAllThreeKeys() {
        String b = bodyText("persistPersonaProfile");
        assertTrue(b.contains("settings.personaProfile = profile;"));
        assertTrue(b.contains("settings.personaDistilledMsgCount = totalCount;"));
        assertTrue(b.contains("settings.personaLastDistillAt = System.currentTimeMillis();"));
        assertTrue(b.contains(".putString(\"personaProfile\", profile)"));
        assertTrue(b.contains(".putInt(\"personaDistilledMsgCount\", settings.personaDistilledMsgCount)"));
        assertTrue(b.contains(".putLong(\"personaLastDistillAt\", settings.personaLastDistillAt)"));
    }

    @Test
    public void failureAlwaysResetsTheFlag() {
        String b = bodyText("failPersonaDistillation");
        assertTrue(b.contains("personaDistilling = false;"));
        assertTrue(b.contains("final String err = e.getMessage();"));
        assertTrue(b.contains("PersonaActionText.failed(err)"));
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