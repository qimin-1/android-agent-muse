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
 * 锁住第 256 轮对 FileManagerToolHandler.handle 的拆分：原来 66 行里「所有文件访问权限闸门 → 取 action/root
 * → switch 五个分支各自内联（列目录/读/写/删/新建文件夹）→ 统一 catch」连读，现在每个动作一个方法。
 *
 * <p>这是模型动用户文件系统的唯一入口：未授权时那句权限引导是用户唯一能照着做的指示；读文件 200KB 上限、
 * 写文件 new_path 优先且自动建父目录、删除递归、mkdir 的结果文案都直接决定用户看到的是成功还是误判。
 * 任何一条文案或阈值走动都会让模型把失败当成功或反过来。
 */
public class FileManagerToolHandlerStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/tools/FileManagerToolHandler.java";

    private static final String SIG = "    public static String handle(Host host, JSONObject args) throws Exception {";

    private static final String[] HELPERS = {
            "    private static String listDir(JSONObject args, String root) throws Exception {",
            "    private static String readFile(JSONObject args, String root) {",
            "    private static String writeFile(JSONObject args, String root) throws Exception {",
            "    private static String deleteFile(JSONObject args, String root) {",
            "    private static String makeDir(JSONObject args, String root) {",
    };

    private static final String[] MAIN = {
            "if (!host.hasAllFilesAccess()) {",
            "return err(FileManagerToolText.needsAllFilesAccess());",
            "}",
            "String action = args.optString(\"action\", \"\");",
            "String root = host.storageRoot().getPath();",
            "try {",
            "switch (action) {",
            "case \"list_dir\": return listDir(args, root);",
            "case \"read_file\": return readFile(args, root);",
            "case \"write_file\": return writeFile(args, root);",
            "case \"delete_file\": return deleteFile(args, root);",
            "case \"mkdir\": return makeDir(args, root);",
            "default:",
            "return err(FileManagerToolText.unknownAction());",
            "}",
            "} catch (Exception e) {",
            "return err(FileManagerToolText.operationFailed(",
            "e.getMessage() == null ? e.toString() : e.getMessage()));",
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
        fail("FileManagerToolHandler.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyGatesAndDispatches() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("handle must stay small (was 66 lines): " + b.size(), b.size() <= 30);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerTouchesFiles() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build File objects", all.contains("new File("));
        assertFalse("main must not normalize paths", all.contains("normalizePath("));
        assertFalse("main must not read files", all.contains("readTextFile("));
        assertFalse("main must not delete", all.contains("deleteRecursive("));
        assertFalse("main must not mkdir", all.contains("mkdirs()"));
    }

    @Test
    public void helpersFollowTheMainMethodInActionOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : HELPERS) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void listDirKeepsEntryFields() {
        String b = bodyText(HELPERS[0]);
        assertTrue(b.contains("String path = normalizePath(args.optString(\"path\", root), root);"));
        assertTrue(b.contains("if (!dir.exists() || !dir.isDirectory()) return err(FileManagerToolText.notDirectory(path));"));
        assertTrue(b.contains(".put(\"name\", f.getName())"));
        assertTrue(b.contains(".put(\"type\", isDir ? FileManagerToolText.typeDir() : FileManagerToolText.typeFile())"));
        assertTrue(b.contains(".put(\"path\", f.getAbsolutePath())"));
        assertTrue(b.contains(".put(\"size\", f.isFile() ? humanSize(f.length()) : \"-\")"));
        assertTrue(b.contains("return ok(FileManagerToolText.dirListing(dir.getPath(), out.length(), out.toString()));"));
    }

    @Test
    public void readFileKeepsTwoHundredKbCap() {
        String b = bodyText(HELPERS[1]);
        assertTrue(b.contains("if (!f.exists() || !f.isFile()) return err(FileManagerToolText.fileMissing(path));"));
        assertTrue(b.contains("if (f.length() > 200 * 1024) {"));
        assertTrue(b.contains("return err(FileManagerToolText.fileTooLarge(humanSize(200 * 1024)));"));
        assertTrue(b.contains("String content = readTextFile(f);"));
        assertTrue(b.contains("if (content == null) return err(FileManagerToolText.unreadable(path));"));
        assertTrue(b.contains("return ok(FileManagerToolText.fileContent(path, content));"));
    }

    @Test
    public void writeFileKeepsNewPathFallbackAndUtf8() {
        String b = bodyText(HELPERS[2]);
        assertTrue(b.contains("String path = normalizePath(args.optString(\"new_path\", args.optString(\"path\", \"\")), root);"));
        assertTrue(b.contains("if (path.isEmpty()) return err(FileManagerToolText.writeNeedsPath());"));
        assertTrue(b.contains("if (parent != null && !parent.exists()) parent.mkdirs();"));
        assertTrue(b.contains("fos.write(content.getBytes(StandardCharsets.UTF_8));"));
        assertTrue(b.contains("return ok(FileManagerToolText.written(f.getPath(), content.length()));"));
    }

    @Test
    public void deleteAndMkdirKeepResultWording() {
        String del = bodyText(HELPERS[3]);
        assertTrue(del.contains("if (!f.exists()) return err(FileManagerToolText.pathMissing(path));"));
        assertTrue(del.contains("boolean deleted = deleteRecursive(f);"));
        assertTrue(del.contains("return deleted ? ok(FileManagerToolText.deleted(path))"));
        assertTrue(del.contains("err(FileManagerToolText.deleteFailed(path));"));
        String mk = bodyText(HELPERS[4]);
        assertTrue(mk.contains("boolean created = f.mkdirs();"));
        assertTrue(mk.contains("return created ? ok(FileManagerToolText.dirCreated(path))"));
        assertTrue(mk.contains("err(FileManagerToolText.dirCreateFailed(path));"));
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
        fail("FileManagerToolHandler.java not found");
    }
}