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
 * 锁住第 203 轮对 GroupChatManager.adminPage() 的拆分：与 r202 同一手法——原来 64 行的懒加载访问器
 * 把管理员页宿主的 38 条回调全裹在构造里，现在访问器只做「有就返回、没有就建」，
 * 宿主适配器单独成 createAdminPageHost。
 *
 * <p>管理员页靠这些回调拿房间状态、滚动位置、草稿与「强制跟随一次」这类一次性开关；接错一条
 * 就会出现「发送后不贴底」「模型选择不开」「提案应用失败」等静默问题。
 */
public class GroupChatManagerAdminPageAccessorStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String SIG = "   private GmAdminPagePanel adminPage() {";

    private static final String SIG_HOST = "   private GmAdminPagePanel.Host createAdminPageHost() {";

    private static final String[] MAIN = {
            "if (this.adminPagePanel == null) {",
            "this.adminPagePanel = new GmAdminPagePanel(createAdminPageHost(), this.activity, this.db, this.uiKit());",
            "}",
            "return this.adminPagePanel;",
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
        fail("GroupChatManager.java not found from " + new File("").getAbsolutePath());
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
    public void accessorOnlyLazyBuildsAndReturns() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("adminPage must stay small (was 64 lines): " + b.size(), b.size() <= 8);
        assertEquals("accessor statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void accessorNoLongerDeclaresTheHostInline() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("accessor must not declare the host adapter", all.contains("new GmAdminPagePanel.Host()"));
        assertFalse("accessor must not forward callbacks", all.contains("GroupChatManager.this."));
    }

    @Test
    public void hostIsDeclaredOnceAfterTheAccessor() {
        List<String> lines = sourceLines();
        int accessor = signatureAt(lines, SIG);
        int host = signatureAt(lines, SIG_HOST);
        assertTrue("host must follow the accessor", host > accessor);
        int decl = 0;
        for (String l : lines) {
            if (l.trim().startsWith("private GmAdminPagePanel.Host createAdminPageHost(")) decl++;
        }
        assertEquals("decl count", 1, decl);
    }

    @Test
    public void hostKeepsItsProxySurface() {
        String b = bodyText(SIG_HOST);
        assertTrue(b.contains("return new GmAdminPagePanel.Host() {"));
        for (String member : new String[]{
                "public long currentRoomId()", "public void setPage(int page)",
                "public boolean takeAdminForceFollowOnce()", "public String pendingAdminUserText()",
                "public void showAdminModelPicker()", "public String applyAdminProposal(AppDatabase.GmAdminProposal proposal)",
                "public void sendToAdmin(String text)", "public void postRenderChat()"}) {
            assertTrue("host must keep " + member, b.contains(member));
        }
        // 「强制跟随一次」必须仍然读后即清。
        assertTrue(b.contains("boolean once = GroupChatManager.this.adminForceFollowOnce;"));
        assertTrue(b.contains("GroupChatManager.this.adminForceFollowOnce = false;"));
        int proxies = 0;
        for (String l : b.split("\n")) if (l.trim().startsWith("public ")) proxies++;
        assertTrue("host proxy surface shrank: " + proxies, proxies >= 30);
        assertTrue("host must forward to the manager", b.contains("GroupChatManager.this."));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("GroupChatManager.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("GroupChatManager.java not found");
    }
}