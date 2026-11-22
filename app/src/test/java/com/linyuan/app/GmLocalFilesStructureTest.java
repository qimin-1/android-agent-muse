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
 * 锁住第 326 轮把「本地文件 / 内置资源读写」三个方法从 GroupChatManager 搬进 GmLocalFiles：
 * readAssetPrompt（三目录顺序找角色 md）、readImageAsBase64（失败返回 null）、saveTextToDownloads
 * （API 29+ MediaStore 优先、失败回落公共下载目录）。
 *
 * <p>搬迁契约：方法体逐字不动，只把签名从 private 放宽到包内可见；Manager 留三条一行委托与懒加载
 * files()。工厂只拿 Activity，不碰群聊状态。
 */
public class GmLocalFilesStructureTest {

    private static final String MGR_REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String FAC_REL = "src/main/java/com/linyuan/app/groupchat/GmLocalFiles.java";

    private static final String MGR_ASSET = "   private String readAssetPrompt(String fileName, String fallbackDesc) {";

    private static final String MGR_IMAGE = "   private String readImageAsBase64(String path) {";

    private static final String MGR_SAVE = "   private File saveTextToDownloads(String fileName, String content) {";

    private static final String FAC_ASSET = "   String readAssetPrompt(String fileName, String fallbackDesc) {";

    private static final String FAC_IMAGE = "   String readImageAsBase64(String path) {";

    private static final String FAC_SAVE = "   File saveTextToDownloads(String fileName, String content) {";

    private static List<String> cacheMgr;

    private static List<String> cacheFac;

    private static synchronized List<String> managerLines() {
        if (cacheMgr == null) cacheMgr = readLines(MGR_REL);
        return cacheMgr;
    }

    private static synchronized List<String> factoryLines() {
        if (cacheFac == null) cacheFac = readLines(FAC_REL);
        return cacheFac;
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
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("duplicate signature: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int decl = at(lines, sig);
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return j == decl ? lines.get(decl) : String.join("\n", lines.subList(decl + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void managerKeepsThreeOneLineDelegates() {
        List<String> m = managerLines();
        assertEquals("return files().readAssetPrompt(fileName, fallbackDesc);", body(m, MGR_ASSET).trim());
        assertEquals("return files().readImageAsBase64(path);", body(m, MGR_IMAGE).trim());
        assertEquals("return files().saveTextToDownloads(fileName, content);", body(m, MGR_SAVE).trim());
        assertTrue(m.contains("   private GmLocalFiles localFiles;"));
        assertTrue(body(m, "   private GmLocalFiles files() {")
                .contains("if (this.localFiles == null) this.localFiles = new GmLocalFiles(this.activity);"));
    }

    @Test
    public void managerNoLongerHoldsTheFileCode() {
        String all = String.join("\n", managerLines());
        assertFalse("asset dirs moved", all.contains("new String[]{\"devroles/\", \"engineers/\", \"personas/\"}"));
        assertFalse("MediaStore columns moved", all.contains("\"_display_name\""));
        assertFalse("sdcard literal moved", all.contains("\"/sdcard/Download/\""));
    }

    @Test
    public void factoryKeepsAllThreeInOrder() {
        List<String> f = factoryLines();
        int a = at(f, FAC_ASSET);
        int i = at(f, FAC_IMAGE);
        int s = at(f, FAC_SAVE);
        assertTrue(a < i && i < s);
        assertTrue(String.join("\n", f).contains("final class GmLocalFiles {"));
    }

    @Test
    public void assetLookupKeepsDirectoryOrderAndFallback() {
        String b = body(factoryLines(), FAC_ASSET);
        assertTrue(b.contains("new String[]{\"devroles/\", \"engineers/\", \"personas/\"}"));
        assertTrue(b.contains("this.activity.getAssets().open(dir + fileName + \".md\")"));
        assertTrue(b.contains("if (n > 0) return new String(buf, 0, n, java.nio.charset.StandardCharsets.UTF_8);"));
        assertTrue(b.contains("Log.w(\"VC_GM\", \"读不到内置角色提示词 assets: \" + fileName);"));
        assertTrue(b.contains("return fallbackDesc == null ? \"\" : fallbackDesc;"));
    }

    @Test
    public void imageReadIsSilentOnFailure() {
        String b = body(factoryLines(), FAC_IMAGE);
        assertTrue(b.contains("if (!f.exists() || !f.isFile()) return null;"));
        assertTrue(b.contains("android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)"));
        assertTrue(b.contains("} catch (Exception e) {"));
        assertTrue(b.contains("return null;"));
    }

    @Test
    public void downloadsKeepMediaStoreThenFallback() {
        String b = body(factoryLines(), FAC_SAVE);
        assertTrue(b.contains("if (VERSION.SDK_INT >= 29) {"));
        assertTrue(b.contains("v.put(\"relative_path\", Environment.DIRECTORY_DOWNLOADS);"));
        assertTrue(b.contains("this.activity.getContentResolver().insert(Downloads.EXTERNAL_CONTENT_URI, v);"));
        assertTrue(b.contains("return new File(\"/sdcard/Download/\" + fileName);"));
        assertTrue(b.contains("Log.w(\"VC_EXPORT\", \"MediaStore 写入失败，试直接写: \" + e.getMessage());"));
        assertTrue(b.contains("File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);"));
        assertTrue(b.contains("Log.w(\"VC_EXPORT\", \"直接写入也失败: \" + e.getMessage());"));
    }

    @Test
    public void factoryOnlyNeedsTheActivity() {
        String all = String.join("\n", factoryLines());
        assertFalse(all.contains("this.db"));
        assertFalse(all.contains("this.settings"));
        assertFalse(all.contains("this.ui"));
        assertFalse(all.contains("this.host"));
        assertTrue(all.contains("private final Activity activity;"));
        assertTrue(all.contains("this.activity = activity;"));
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