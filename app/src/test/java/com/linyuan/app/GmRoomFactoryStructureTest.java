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
 * 锁住第 324 轮把「建群」整段从 GroupChatManager 搬进 GmRoomFactory：开发群（solo / 全量）、平台群（手机 /
 * PC）、个人自用群，以及内置模板 / 自定义模板落库成房间并按 phase 装配专家与名人，一共 15 个方法、约 280 行。
 *
 * <p>搬迁契约：方法体逐字不动，只把跨对象的四个入口改成回跳 host——提示用 host.showToast、开房用
 * host.openRoom、读设置用 host.settings（运行中 setSettings 后仍然即时生效）；两套全局群规与专家库改成显式
 * 限定名。Manager 只留三条把模板面板/showToast 桥到工厂的私有委托，以及懒加载的 rooms() 访问器。
 */
public class GmRoomFactoryStructureTest {

    private static final String MGR_REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String FAC_REL = "src/main/java/com/linyuan/app/groupchat/GmRoomFactory.java";

    private static final String MANAGER = "   private void createRoomFromTemplate(String[] tpl) { rooms().createRoomFromTemplate(tpl); }";

    private static final String MANAGER_CUSTOM = "   private void createRoomFromCustomTemplate(AppDatabase.GmCustomTemplate ct) {";

    private static final String MANAGER_CELEB = "   private String buildCelebrityPrompt(String[] personaRow) { return rooms().buildCelebrityPrompt(personaRow); }";

    private static final String MANAGER_ROOMS = "   private GmRoomFactory rooms() {";

    private static final String[] FACTORY_ORDER = {
            "   private void createDevRoom() {",
            "   private void createDevRoom(boolean solo) {",
            "   private String devRoomPrompt(boolean solo) {",
            "   private int[] addDevMembers(long rid, boolean solo) {",
            "   private String devRoomCreatedToast(String title, int core, int later) {",
            "   private void createDevRoomPlatform(boolean mobile) {",
            "   private void createPersonalRoom() {",
            "   void createRoomFromTemplate(String[] tpl) {",
            "   private boolean createSpecialTemplateRoom(String[] tpl) {",
            "   private void createCustomTemplateRoom(String[] tpl) {",
            "   private Map<String, Integer> parseTemplatePhases(String roleNames) {",
            "   private void addTemplateExperts(long rid, Map<String, Integer> phaseByName, TemplateTally tally) {",
            "   private void addTemplateCelebrities(long rid, Map<String, Integer> phaseByName, TemplateTally tally) {",
            "   void createRoomFromCustomTemplate(AppDatabase.GmCustomTemplate ct) {",
            "   String buildCelebrityPrompt(String[] personaRow) {",
    };

    private static List<String> managerCache;

    private static List<String> factoryCache;

    private static synchronized List<String> managerLines() {
        if (managerCache == null) managerCache = readLines(MGR_REL);
        return managerCache;
    }

    private static synchronized List<String> factoryLines() {
        if (factoryCache == null) factoryCache = readLines(FAC_REL);
        return factoryCache;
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

    private static String bodyText(List<String> lines, String sig) {
        int decl = signatureAt(lines, sig);
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return j == decl ? lines.get(decl) : String.join("\n", lines.subList(decl + 1, j));
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void managerKeepsOnlyThreeThinEntryPoints() {
        List<String> m = managerLines();
        assertTrue(bodyText(m, MANAGER).contains("rooms().createRoomFromTemplate(tpl)"));
        assertTrue(bodyText(m, MANAGER_CUSTOM).contains("rooms().createRoomFromCustomTemplate(ct)"));
        assertTrue(bodyText(m, MANAGER_CELEB).contains("return rooms().buildCelebrityPrompt(personaRow);"));
        String roomsBody = bodyText(m, MANAGER_ROOMS);
        assertTrue(roomsBody.contains("if (this.roomFactory == null) this.roomFactory = new GmRoomFactory(this, this.activity, this.db);"));
        assertTrue(roomsBody.contains("return this.roomFactory;"));
        assertTrue(m.contains("   private GmRoomFactory roomFactory;"));
    }

    @Test
    public void managerNoLongerHoldsTheRoomCluster() {
        String all = String.join("\n", managerLines());
        assertFalse("dev prompt must have moved", all.contains("【本群纪律（与「开发全流程」不同，请严格遵守）】"));
        assertFalse("personal rules prompt must have moved", all.contains("【本群目的】用户是**一个人（或带一个 AI 助手）做东西**"));
        assertFalse("template tally must have moved", all.contains("private static final class TemplateTally"));
        assertFalse("template assembly must have moved", all.contains("addTemplateCelebrities("));
        assertFalse("special template switch must have moved", all.contains("__DEV_PERSONAL__"));
    }

    @Test
    public void managerWidensOnlyTheBridge() {
        String all = String.join("\n", managerLines());
        assertTrue("showToast must be reachable by the factory", all.contains("   void showToast(String s) { uiKit().showToast(s); }"));
        assertTrue("openRoom must be reachable by the factory", all.contains("   void openRoom(long roomId) { roomPage().openRoom(roomId); }"));
        assertTrue("factory reads live settings", all.contains("   volatile AppSettings settings;"));
    }

    @Test
    public void factoryKeepsClusterInOriginalOrder() {
        List<String> f = factoryLines();
        int prev = -1;
        for (String sig : FACTORY_ORDER) {
            int at = signatureAt(f, sig);
            assertTrue("cluster order changed at: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void factoryIsTheWholeRoomBuilder() {
        String all = String.join("\n", factoryLines());
        assertEquals("five room creations stay here", 5, all.split("this\\.db\\.insertGmRoom\\(", -1).length - 1);
        assertTrue(all.contains("GroupChatManager.PERSONAL_GLOBAL_RULES"));
        assertTrue(all.contains("GroupChatManager.SCENE_GLOBAL_RULES"));
        assertTrue(all.contains("for(String[] e : ExpertLibrary.EXPERTS) {"));
        assertTrue(all.contains("PersonaLibrary.CELEBRITY_PERSONAS"));
        assertTrue(all.contains("final class GmRoomFactory {"));
    }

    @Test
    public void factoryReachesManagerOnlyThroughHost() {
        String all = String.join("\n", factoryLines());
        assertTrue(all.contains("this.host.showToast("));
        assertTrue(all.contains("this.host.openRoom("));
        assertTrue(all.contains("this.host.settings."));
        assertFalse("must not grab manager db", all.contains("this.host.db"));
        assertFalse("must not grab manager activity", all.contains("this.host.activity"));
        assertFalse("must not reach panels", all.contains("this.host.uiKit"));
        assertFalse("must not reach room list", all.contains("this.host.roomList"));
    }

    @Test
    public void factoryKeepsPhaseGateAndCounts() {
        String experts = bodyText(factoryLines(), "   private void addTemplateExperts(long rid, Map<String, Integer> phaseByName, TemplateTally tally) {");
        assertTrue(experts.contains("this.db.setGmMemberActiveBySystem(mid, ph == 0);"));
        assertTrue(experts.contains("if (ph == 0) ++tally.coreCnt;"));
        String celebs = bodyText(factoryLines(), "   private void addTemplateCelebrities(long rid, Map<String, Integer> phaseByName, TemplateTally tally) {");
        assertTrue(celebs.contains("this.buildCelebrityPrompt(p)"));
        String tally = String.join("\n", factoryLines());
        assertTrue(tally.contains("int added;"));
        assertTrue(tally.contains("int coreCnt;"));
    }

    @Test
    public void managerShrankMaterially() {
        assertTrue("manager must stay under 5000 lines after r324: " + managerLines().size(), managerLines().size() < 5000);
        assertTrue("factory must hold the whole cluster: " + factoryLines().size(), factoryLines().size() > 250);
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{MGR_REL, FAC_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF lines allowed when CRLF is used: " + rel, crlf, lf);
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