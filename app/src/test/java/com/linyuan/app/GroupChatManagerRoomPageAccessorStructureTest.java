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
 * 锁住第 202 轮对 GroupChatManager.roomPage() 的拆分：原来 75 行的懒加载访问器把「房间页宿主适配器」
 * 的 60 多个回调全裹在 new GmRoomPagePanel(host, activity, db, uiKit()) 里，现在访问器只做「有就返回、
 * 没有就建」，宿主适配器单独成 createRoomPageHost。
 *
 * <p>这里是房间页的唯一装配点：任何一个回调没接上，房间页就会在某个动作上静默无响应（例如开始讨论、
 * 导出、跳最新、草稿保存）。宿主代理条目数只许增不许减，全部转发到 GroupChatManager.this。
 */
public class GroupChatManagerRoomPageAccessorStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String SIG = "   private GmRoomPagePanel roomPage() {";

    private static final String SIG_HOST = "   private GmRoomPagePanel.Host createRoomPageHost() {";

    private static final String[] MAIN = {
            "if (this.roomPagePanel == null) {",
            "this.roomPagePanel = new GmRoomPagePanel(createRoomPageHost(), this.activity, this.db, this.uiKit());",
            "}",
            "return this.roomPagePanel;",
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
        assertTrue("roomPage must stay small (was 75 lines): " + b.size(), b.size() <= 8);
        assertEquals("accessor statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void accessorNoLongerDeclaresTheHostInline() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("accessor must not declare the host adapter", all.contains("new GmRoomPagePanel.Host()"));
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
            if (l.trim().startsWith("private GmRoomPagePanel.Host createRoomPageHost(")) decl++;
        }
        assertEquals("decl count", 1, decl);
    }

    @Test
    public void hostKeepsItsProxySurface() {
        String b = bodyText(SIG_HOST);
        assertTrue(b.contains("return new GmRoomPagePanel.Host() {"));
        for (String member : new String[]{
                "public FrameLayout content()", "public void setCurrentRoomId(long id)",
                "public void renderChat()", "public void startExportFlow(Long reExportOf)",
                "public void showPlanList()", "public void scrollChatToBottom()"}) {
            assertTrue("host must keep " + member, b.contains(member));
        }
        // 60 多条代理只许增不许减。
        int proxies = 0;
        for (String l : b.split("\n")) if (l.trim().startsWith("public ")) proxies++;
        assertTrue("host proxy surface shrank: " + proxies, proxies >= 55);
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