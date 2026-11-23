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
 * 锁住第 254 轮对 DocExtractor.extract 的拆分：原来 67 行里「读全（5MB 上限）→ 空文件 → 二进制拦截 →
 * PDF/纯文本解码 → 乱码占比判定 → 记字数并截断」连读，现在四个阶段各自成方法，主方法只串联。
 *
 * <p>文档导入是「把文件喂给模型」的入口：超过 5MB 必须拒、图片/音视频要指引用 📷、扫描件 PDF 要标记
 * `scannedPdf`、乱码占比超 5% 判为非文本、超过上限按字符截断并标记 `truncated`。任何阈值或文案
 * 走动都会让用户拿到半截或乱码正文。
 */
public class DocExtractorExtractStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/core/DocExtractor.java";

    private static final String SIG = "    public static DocResult extract(InputStream in, String fileName) {";

    private static final String SIG_READ = "    private static byte[] readAllBytes(InputStream in, DocResult result) {";

    private static final String SIG_DECODE = "    private static boolean decodeDocumentText(String name, byte[] bytes, DocResult result) {";

    private static final String SIG_FINISH = "    private static boolean finishExtract(DocResult result) {";

    private static final String SIG_COUNT = "    private static int countReplacementChars(String text) {";

    private static final String[] MAIN = {
            "DocResult result = new DocResult();",
            "byte[] bytes = readAllBytes(in, result);",
            "if (bytes == null) return result;",
            "if (bytes.length == 0) {",
            "result.error = DocExtractorText.fileEmpty();",
            "return result;",
            "}",
            "String name = fileName == null ? \"\" : fileName.toLowerCase();",
            "if (!decodeDocumentText(name, bytes, result)) return result;",
            "finishExtract(result);",
            "return result;",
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
        fail("DocExtractor.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyChainsFourStages() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("extract must stay small (was 67 lines): " + b.size(), b.size() <= 14);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerDecodesOrCounts() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not read streams", all.contains("in.read("));
        assertFalse("main must not branch on pdf", all.contains("endsWith(\".pdf\")"));
        assertFalse("main must not scan for U+FFFD", all.contains("'\\uFFFD'"));
        assertFalse("main must not truncate", all.contains("MAX_DOC_CHARS"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_READ, SIG_DECODE, SIG_FINISH, SIG_COUNT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void readKeepsFiveMegabyteCap() {
        String b = bodyText(SIG_READ);
        assertTrue(b.contains("byte[] buf = new byte[8192];"));
        assertTrue(b.contains("while ((n = in.read(buf)) > 0) {"));
        assertTrue(b.contains("if (total > MAX_FILE_BYTES) {"));
        assertTrue(b.contains("result.error = DocExtractorText.tooLarge();"));
        assertTrue(b.contains("return null;"));
        assertTrue(b.contains("result.error = DocExtractorText.readFailed() + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());"));
        assertTrue(b.contains("return bos.toByteArray();"));
    }

    @Test
    public void decodeKeepsBinaryAndPdfBranches() {
        String b = bodyText(SIG_DECODE);
        assertTrue(b.contains("if (isImageOrMediaFile(name, bytes)) {"));
        assertTrue(b.contains("result.error = DocExtractorText.binaryNotText();"));
        assertTrue(b.contains("if (name.endsWith(\".pdf\")) {"));
        assertTrue(b.contains("if (pdfText == null || pdfText.trim().length() < 30) {"));
        assertTrue(b.contains("result.scannedPdf = true;"));
        assertTrue(b.contains("result.error = DocExtractorText.scannedPdf();"));
        assertTrue(b.contains("result.text = decodeText(bytes);"));
        assertTrue(b.contains("result.error = DocExtractorText.decodeFailed();"));
    }

    @Test
    public void finishKeepsFivePercentRuleAndTruncation() {
        String b = bodyText(SIG_FINISH);
        assertTrue(b.contains("int bad = countReplacementChars(result.text);"));
        assertTrue(b.contains("if (bad * 20 > result.text.length()) {"));
        assertTrue(b.contains("result.error = DocExtractorText.garbledTooMuch(Math.round(bad * 100.0 / result.text.length()));"));
        assertTrue(b.contains("result.charCount = result.text.length();"));
        assertTrue(b.contains("if (result.text.length() > MAX_DOC_CHARS) {"));
        assertTrue(b.contains("result.text = result.text.substring(0, MAX_DOC_CHARS);"));
        assertTrue(b.contains("result.truncated = true;"));
    }

    @Test
    public void countHelperKeepsReplacementScan() {
        String b = bodyText(SIG_COUNT);
        assertTrue(b.contains("for (int i = 0; i < text.length(); i++) {"));
        assertTrue(b.contains("if (text.charAt(i) == '\\uFFFD') bad++;"));
        assertTrue(b.contains("return bad;"));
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
        fail("DocExtractor.java not found");
    }
}