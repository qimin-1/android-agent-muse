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
 * 锁住第 206 轮对 GroupChatManager.createRoomFromTemplate 的拆分：原来 61 行里把五个特殊模板的
 * 分支链与普通模板的整段建群（解析角色@阶段 → 建专家 → 建名人 → 提示 → 进房间）都塞在一条方法里，
 * 现在主方法只有两行，特殊模板、普通模板、阶段解析、两族角色各自成方法。
 *
 * <p>建群这一步决定「模板里点名的角色会不会真的进群、阶段配得对不对、提示的人数是不是实际人数」。
 * 阶段默认 0、`@` 解析失败保持 0、两族角色都按 `ph == 0` 决定是否前期参与——都不能变。
 */
public class GroupChatManagerTemplateRoomStructureTest {

    /** 第 324 轮起这段代码整块住在 GmRoomFactory，本测试跟着搬家，契约一字未改。 */
    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmRoomFactory.java";

    private static final String SIG = "   void createRoomFromTemplate(String[] tpl) {";

    private static final String SIG_SPECIAL = "   private boolean createSpecialTemplateRoom(String[] tpl) {";

    private static final String SIG_CUSTOM = "   private void createCustomTemplateRoom(String[] tpl) {";

    private static final String SIG_PHASES = "   private Map<String, Integer> parseTemplatePhases(String roleNames) {";

    private static final String SIG_EXPERTS =
            "   private void addTemplateExperts(long rid, Map<String, Integer> phaseByName, TemplateTally tally) {";

    private static final String SIG_CELEBS =
            "   private void addTemplateCelebrities(long rid, Map<String, Integer> phaseByName, TemplateTally tally) {";

    private static final String[] MAIN = {
            "if (createSpecialTemplateRoom(tpl)) return;",
            "createCustomTemplateRoom(tpl);",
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
        fail("GmRoomFactory.java not found from " + new File("").getAbsolutePath());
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
    public void mainIsTwoLines() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("createRoomFromTemplate must stay tiny (was 61 lines): " + b.size(), b.size() <= 6);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsAnything() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not branch on templates", all.contains("__DEV_"));
        assertFalse("main must not touch the database", all.contains("insertGm"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SPECIAL, SIG_CUSTOM, SIG_PHASES, SIG_EXPERTS, SIG_CELEBS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void specialTemplatesKeepAllFiveBranches() {
        String b = bodyText(SIG_SPECIAL);
        assertTrue(b.contains("__DEV_PERSONAL__"));
        assertTrue(b.contains("this.createPersonalRoom();"));
        assertTrue(b.contains("__DEV_FULL__"));
        assertTrue(b.contains("this.createDevRoom(false);"));
        assertTrue(b.contains("__DEV_SOLO__"));
        assertTrue(b.contains("this.createDevRoom(true);"));
        assertTrue(b.contains("__DEV_MOBILE__"));
        assertTrue(b.contains("this.createDevRoomPlatform(true);"));
        assertTrue(b.contains("__DEV_PC__"));
        assertTrue(b.contains("this.createDevRoomPlatform(false);"));
        assertEquals("five branches must each return true", 5, b.split("return true;", -1).length - 1);
        assertTrue(b.contains("return false;"));
    }

    @Test
    public void customPathKeepsOrderAndMessage() {
        String b = bodyText(SIG_CUSTOM);
        assertTrue(b.contains("String title = tpl[0];"));
        assertTrue(b.contains("String roleNames = tpl[3];"));
        assertTrue(b.contains("this.db.insertGmRoom(title, 1000000, 0, 30, GmGlobalRules.SCENE);"));
        assertTrue(b.contains("this.host.showToast(GmRoomText.createFailed());"));
        assertTrue(b.indexOf("parseTemplatePhases(roleNames)") < b.indexOf("addTemplateExperts("));
        assertTrue(b.indexOf("addTemplateExperts(") < b.indexOf("addTemplateCelebrities("));
        assertTrue(b.contains("this.host.showToast(GmRoomText.templateCreated(title, tally.added, tally.coreCnt));"));
        assertFalse("template copy must not come back", b.contains("位参与讨论，其余配在中期/收尾阶段、当前待命）"));
        assertTrue(b.contains("this.host.openRoom(rid);"));
    }

    @Test
    public void phasesKeepDefaultAndAtParsing() {
        String b = bodyText(SIG_PHASES);
        assertTrue(b.contains("for(String tok : roleNames.split(\",\")) {"));
        assertTrue(b.contains("if (t.isEmpty()) continue;"));
        assertTrue(b.contains("int ph = 0;"));
        assertTrue(b.contains("int at = t.indexOf('@');"));
        assertTrue(b.contains("try { ph = Integer.parseInt(t.substring(at + 1).trim()); } catch (Exception ignored) { }"));
        assertTrue(b.contains("t = t.substring(0, at).trim();"));
        assertTrue(b.contains("phaseByName.put(t, ph);"));
        assertTrue(b.contains("return phaseByName;"));
    }

    @Test
    public void bothLibrariesInsertWithPhaseGate() {
        String experts = bodyText(SIG_EXPERTS);
        assertTrue(experts.contains("for(String[] e : ExpertLibrary.EXPERTS) {"));
        assertTrue(experts.contains("if (phaseByName.containsKey(e[0])) {"));
        assertTrue(experts.contains("this.db.insertGmMember(rid, e[0], e[1], e[2], e[3],"));
        assertTrue(experts.contains("this.db.setGmMemberActiveBySystem(mid, ph == 0);"));
        assertTrue(experts.contains("if (ph == 0) ++tally.coreCnt;"));
        assertTrue(experts.contains("++tally.added;"));

        String celebs = bodyText(SIG_CELEBS);
        assertTrue(celebs.contains("for(String[] p : PersonaLibrary.CELEBRITY_PERSONAS) {"));
        assertTrue(celebs.contains("this.buildCelebrityPrompt(p)"));
        assertTrue(celebs.contains("this.db.setGmMemberActiveBySystem(mid, ph == 0);"));
        assertTrue(celebs.contains("++tally.added;"));
    }

    @Test
    public void tallyHolderHasBothCounters() {
        String all = String.join("\n", sourceLines());
        assertTrue(all.contains("private static final class TemplateTally"));
        assertTrue(all.contains("int added;"));
        assertTrue(all.contains("int coreCnt;"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("GmRoomFactory.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("GmRoomFactory.java not found");
    }
}