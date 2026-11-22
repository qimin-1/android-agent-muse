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
 * 锁住第 321 轮对 GroupChatManager.createDevRoom 的拆分：原来 59 行把「选标题、拼两套超长群规、建群、按 solo /
 * 全量选角色、逐角色读档案建成员并按阶段计数、回执文案」全放在一个方法里。
 *
 * <p>建群契约：solo 用「个人小项目」标题与 soloRoles 的极简纪律（默认没有团队与预算、反对过度设计、成本是硬
 * 约束）；非 solo 用「开发全流程」标题与 DEV_ROLES 全量角色。每个角色档案为空时退回模板文，否则拼阶段化提示
 * 词；阶段 0 的人设 active 并计入 core，其余计入 later；最后回执列出两个数字并打开房间。
 */
public class GroupChatManagerDevRoomStructureTest {

    /** 第 324 轮起这段代码整块住在 GmRoomFactory，本测试跟着搬家，契约一字未改。 */
    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmRoomFactory.java";

    private static final String SIG = "   private void createDevRoom(boolean solo) {";

    private static final String SIG_PROMPT = "   private String devRoomPrompt(boolean solo) {";

    private static final String SIG_MEMBERS = "   private int[] addDevMembers(long rid, boolean solo) {";

    private static final String SIG_TOAST = "   private String devRoomCreatedToast(String title, int core, int later) {";

    private static final String[] MAIN = {
            "String title = solo ? \"个人小项目\" : \"开发全流程\";",
            "String roomPrompt = devRoomPrompt(solo);",
            "long rid = this.db.insertGmRoom(title, 1000000, 0, 30, roomPrompt);",
            "if (rid <= 0L) {",
            "this.host.showToast(\"创建失败，请重试\");",
            "} else {",
            "int[] counts = addDevMembers(rid, solo);",
            "this.host.showToast(devRoomCreatedToast(title, counts[0], counts[1]));",
            "this.host.openRoom(rid);",
            "}",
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
    public void mainOnlyCreatesAndReports() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("createDevRoom must stay small (was 59 lines): " + b.size(), b.size() <= 16);
        assertEquals("dev room statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerHoldsPromptOrRoles() {
        String all = bodyText(SIG);
        assertFalse("main must not hold the room prompt", all.contains("【本群目的】"));
        assertFalse("main must not loop roles", all.contains("for(String[] r : roles)"));
        assertFalse("main must not read archives", all.contains("loadRole("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PROMPT, SIG_MEMBERS, SIG_TOAST}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void promptKeepsBothDisciplines() {
        String b = bodyText(SIG_PROMPT);
        assertTrue(b.contains("return solo"));
        assertTrue(b.contains("【本群目的】用户是**一个人（或带一个 AI 助手）做东西**"));
        assertTrue(b.contains("【本群纪律（与「开发全流程」不同，请严格遵守）】"));
        assertTrue(b.contains("1. **默认假定没有团队、没有预算、没有运维、用户很少**"));
        assertTrue(b.contains("**反对过度设计**"));
        assertTrue(b.contains("**成本是硬约束**"));
        assertTrue(b.contains(": \"【本群目的】用户说出想做什么软件/系统/小程序"));
        assertTrue(b.contains("【最终产出】"));
    }

    @Test
    public void membersKeepPhaseCounting() {
        String b = bodyText(SIG_MEMBERS);
        assertTrue(b.contains("int core = 0;"));
        assertTrue(b.contains("int later = 0;"));
        assertTrue(b.contains("java.util.List<String[]> roles = solo"));
        assertTrue(b.contains("? DevRoleLibrary.soloRoles()"));
        assertTrue(b.contains(": java.util.Arrays.asList(DevRoleLibrary.DEV_ROLES);"));
        assertTrue(b.contains("phase = Integer.parseInt(r[5]);"));
        assertTrue(b.contains("catch (Exception var16) {"));
        assertTrue(b.contains("Log.w(\"VC_DEVROLE\", \"角色档案为空: \" + asset);"));
        assertTrue(b.contains("prompt = DevRoleLibrary.buildDevPrompt(r[0], DevRoleLibrary.phaseName(phase), archive);"));
        assertTrue(b.contains("this.db.setGmMemberActiveBySystem(mid, phase == 0);"));
        assertTrue(b.contains("++core;"));
        assertTrue(b.contains("++later;"));
        assertTrue(b.contains("return new int[]{core, later};"));
    }

    @Test
    public void toastKeepsBothCounts() {
        String b = bodyText(SIG_TOAST);
        assertTrue(b.contains("return \"已创建「\" + title + \"」：前期 \" + core"));
        assertTrue(b.contains("+ later"));
        assertTrue(b.contains("位配在中期"));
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
        fail("GmRoomFactory.java not found");
    }
}