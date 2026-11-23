package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * 第 346 轮：记忆/对话备份三条路从 MainActivity 外提到 {@code data/BackupFlow}。
 *
 * <p>锁住：① 导出/恢复/分享三支都只通过 Host 取 Activity、数据库与线程；② 两个请求码只在
 * BackupFlow 定义；③ 恢复成功必须依次刷新记忆库与知识库；④ 后台回到 UI 前必须做 uiAlive 判定；
 * ⑤ Activity 只剩懒加载、适配器与五个一行转发。
 */
public class BackupFlowStructureTest {

    private static final String ACT = "src/main/java/com/linyuan/app/MainActivity.java";
    private static final String FLOW = "src/main/java/com/linyuan/app/data/BackupFlow.java";

    private static String act;
    private static String flow;

    private static synchronized String read(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String act() {
        if (act == null) act = read(ACT);
        return act;
    }

    private static String flow() {
        if (flow == null) flow = read(FLOW);
        return flow;
    }

    private static List<String> lines(String text) {
        List<String> out = new ArrayList<String>();
        for (String line : text.split("\n", -1)) {
            out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
        }
        return out;
    }

    private static int bodyStart(List<String> ls, String sig) {
        int hit = -1;
        for (int i = 0; i < ls.size(); i++) {
            if (ls.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> body(List<String> ls, String sig) {
        int decl = bodyStart(ls, sig);
        int open = decl;
        while (!ls.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < ls.size(); j++) {
            depth += count(ls.get(j), '{') - count(ls.get(j), '}');
            if (depth == 0) return ls.subList(open + 1, j);
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int occurrences(String text, String needle) {
        int n = 0, at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }

    @Test
    public void hostCoversActivityPrimitivesAndIsImplemented() {
        Set<String> names = new LinkedHashSet<String>();
        Matcher p = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^;()]*\\)\\s*;")
                .matcher(String.join("\n", body(lines(flow()), "    public interface Host {")));
        while (p.find()) names.add(p.group(1));
        assertEquals("Host method set changed: " + names, 8, names.size());
        String adapter = String.join("\n", body(lines(act()), "    private BackupFlow.Host backupFlowHost() {"));
        for (String name : names) {
            assertTrue("Activity must implement Host." + name + "()", adapter.contains(" " + name + "("));
        }
    }

    @Test
    public void activityKeepsOnlyLazyWiringAndOneLineForwards() {
        List<String> ls = lines(act());
        assertEquals("    private BackupFlow backupFlow;", ls.get(bodyStart(ls, "    private BackupFlow backupFlow;")));
        assertTrue(String.join("\n", body(ls, "    private BackupFlow backupFlow() {"))
                .contains("if (backupFlow == null) backupFlow = new BackupFlow(backupFlowHost());"));
        assertTrue(String.join("\n", body(ls, "    private void handleBackupExportResult(Intent data) {"))
                .contains("backupFlow().exportTo(data.getData());"));
        assertTrue(String.join("\n", body(ls, "    private void handleBackupRestoreResult(Intent data) {"))
                .contains("backupFlow().restoreFrom(data.getData());"));
        assertTrue(String.join("\n", body(ls, "    private void launchBackupExportPicker() {"))
                .contains("backupFlow().launchExportPicker();"));
        assertTrue(String.join("\n", body(ls, "    private void launchBackupImportPicker() {"))
                .contains("backupFlow().launchImportPicker();"));
        assertTrue(String.join("\n", body(ls, "    private void shareMemoryBackupToWeChat() {"))
                .contains("backupFlow().shareToChat();"));
    }

    @Test
    public void activityNoLongerOwnsBackupIo() {
        String src = act();
        assertFalse(src.contains("exportBackupTo("));
        assertFalse(src.contains("restoreBackupFrom("));
        assertFalse(src.contains("ACTION_CREATE_DOCUMENT"));
        assertFalse(src.contains("REQ_EXPORT_BACKUP"));
        assertFalse(src.contains("REQ_IMPORT_BACKUP"));
        assertEquals("导出请求码只引用一次", 1, occurrences(src, "BackupFlow.REQ_EXPORT"));
        assertEquals("导入请求码只引用一次", 1, occurrences(src, "BackupFlow.REQ_IMPORT"));
    }

    @Test
    public void flowKeepsOrderAndSafetyChecks() {
        String src = flow();
        assertTrue(src.contains("public static final int REQ_EXPORT = 2006;"));
        assertTrue(src.contains("public static final int REQ_IMPORT = 2007;"));
        assertTrue("恢复后先刷记忆库再刷知识库",
                src.indexOf("host.loadMemoryUi();") < src.indexOf("host.loadKnowledgeUi();"));
        assertEquals("每个后台回 UI 的出口都要 uiAlive 判定", 3, occurrences(src, "if (!host.uiAlive()) return;"));
        assertTrue("导出失败提示保留", src.contains("host.toast(BackupFlowText.backupFailed() + e2);"));
        assertTrue("恢复失败提示保留", src.contains("host.toast(BackupFlowText.restoreFailed() + e2);"));
        assertTrue("分享走 FileProvider", src.contains("FileProvider.getUriForFile(host.activity(), FileProvider.AUTHORITY, f)"));
        assertTrue("导出文件名保留秒级以外的时间戳格式", src.contains("\"voice_companion_backup_\" + stamp + \".json\""));
    }

    @Test
    public void fileEndingsMatchHouseStyle() {
        assertFalse("BackupFlow.java must be LF", flow().contains("\r\n"));
        assertTrue("MainActivity.java must stay CRLF", act().contains("\r\n"));
    }
}