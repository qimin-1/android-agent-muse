package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r400：图片/文档导入提示改走 ImportStatusText。 */
public class ImportStatusTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：图片/文档导入流程外提到 MainMediaIntake。 */
    private static final Path INTAKE = Path.of("src/main/java/com/linyuan/app/MainMediaIntake.java");
    private static final Path CHAT_MEDIA = Path.of("src/main/java/com/linyuan/app/MainChatMedia.java");
    private static final Path SEARCH =
            Path.of("src/main/java/com/linyuan/app/data/KnowledgeSearch.java");
    private static final Path FLOW =
            Path.of("src/main/java/com/linyuan/app/chat/DocImportFlow.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/ImportStatusText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesImportStatusTexts() throws IOException {
        String src = read(ACTIVITY) + "\n" + read(INTAKE) + "\n" + read(CHAT_MEDIA);
        String flow = read(FLOW);
        assertTrue(src.contains("ImportStatusText.reading(label)"));
        assertTrue(flow.contains("com.linyuan.app.core.ImportStatusText.reading("));
        assertTrue(flow.contains("com.linyuan.app.core.ImportStatusText.documentLabel()));"));
        assertTrue(src.contains("host.toast(ImportStatusText.readFailed(label));"));
        assertTrue(src.contains("ImportStatusText.addedToInput(label)"));
        assertTrue(flow.contains("com.linyuan.app.core.ImportStatusText.addedToInput("));
        assertTrue(src.contains("host.toast(ImportStatusText.imported(label));"));
        assertEquals(2, count(src, "ImportStatusText.addedPending("));
        assertEquals(2, count(flow, "com.linyuan.app.core.ImportStatusText.addedPending("));
        assertTrue(src.contains("host.toast(ImportStatusText.saveFailed(label));"));
        assertTrue(flow.contains("com.linyuan.app.core.ImportStatusText.docReadFailed(e.getMessage())"));
        assertTrue(flow.contains("com.linyuan.app.core.ImportStatusText.docPickFailed(e.getMessage())"));
        assertTrue(src.contains("if (uris.isEmpty()) {"));
        assertTrue(src.contains("host.toast(ImportStatusText.noneSelected());"));
        assertTrue(src.contains("return;"));
        assertTrue(src.contains("host.toast(ImportStatusText.importing(uris.size()));"));
        assertTrue(flow.contains("com.linyuan.app.core.ImportStatusText.docTruncated("));
        assertTrue(flow.contains("com.linyuan.app.core.ImportStatusText.docComplete(imp.rawLength)"));
        assertTrue(flow.contains("new RuntimeException("
                + "com.linyuan.app.core.ImportStatusText.cannotOpenFile())"));
        assertTrue(src.contains("ImportStatusText.unnamedDocument()"));
        assertEquals(2, count(flow,
                "com.linyuan.app.core.ImportStatusText.addedPending("));
        assertTrue(src.contains("ImportStatusText.imageLabel()"));
        assertTrue(src.contains("ImportStatusText.photoLabel()"));
        assertTrue(read(SEARCH).contains("? k.title : "
                + "com.linyuan.app.core.ImportStatusText.documentLabel()"));
        assertTrue(src.contains(
                "ImportStatusText.uploadedDocBlock(docTrim)"));
        assertFalse(src.contains("reading(\"文档\")"));
        assertFalse(src.contains("addedToInput(\"文档\")"));
        assertFalse(src.contains("addedPending(\"文档\")"));
        assertFalse(src.contains("deliverPickedImage(data.getData(), \"图片\")"));
        assertFalse(src.contains("deliverPickedImage(photoUri, \"照片\")"));
        assertFalse(src.contains("【以下是用户上传的文档内容，请按要求回答】"));
        assertFalse(src.contains("\"正在读取\" + label"));
        assertFalse(src.contains("label + \"读取失败\""));
        assertFalse(src.contains("label + \"已加入输入框"));
        assertFalse(src.contains("\"已导入\" + label"));
        assertFalse(src.contains("label + \"已加入待发送\""));
        assertFalse(src.contains("label + \"保存失败\""));
        assertFalse(src.contains("\"正在读取文档…\""));
        assertFalse(src.contains("\"文档已加入输入框"));
        assertFalse(src.contains("\"文档已加入待发送\""));
        assertFalse(src.contains("\"读取文档失败：\" + e.getMessage()"));
        assertFalse(src.contains("\"选择文档失败：\" + e.getMessage()"));
        assertFalse(src.contains("\"未选择文件\""));
        assertFalse(src.contains("\"正在导入 \" + uris.size()"));
        assertFalse(src.contains("\"已导入 \" + imp.body.length()"));
        assertFalse(src.contains("\"已完整导入 \" + imp.rawLength"));
        assertFalse(src.contains("\"未命名文档\""));
        assertFalse(src.contains("new RuntimeException(\"无法打开文件\")"));
        assertFalse(flow.contains("\"正在读取文档…\""));
        assertFalse(flow.contains("\"文档已加入输入框"));
        assertFalse(flow.contains("\"读取文档失败：\" + e.getMessage()"));
        assertFalse(flow.contains("\"选择文档失败：\" + e.getMessage()"));
    }

    @Test
    public void helperOwnsImportStatusTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String reading(String label)"));
        assertTrue(src.contains("public static String readFailed(String label)"));
        assertTrue(src.contains("public static String addedToInput(String label)"));
        assertTrue(src.contains("public static String imported(String label)"));
        assertTrue(src.contains("public static String addedPending(String label)"));
        assertTrue(src.contains("public static String saveFailed(String label)"));
        assertTrue(src.contains("public static String docReadFailed(String message)"));
        assertTrue(src.contains("public static String docPickFailed(String message)"));
        assertTrue(src.contains("public static String noneSelected()"));
        assertTrue(src.contains("public static String importing(int count)"));
        assertTrue(src.contains("public static String docTruncated(int loaded, int raw)"));
        assertTrue(src.contains("public static String unnamedDocument()"));
        assertTrue(src.contains("public static String cannotOpenFile()"));
        assertTrue(src.contains("public static String documentLabel()"));
        assertTrue(src.contains("public static String imageLabel()"));
        assertTrue(src.contains("public static String photoLabel()"));
        assertTrue(src.contains("public static String uploadedDocBlock(String doc)"));
        assertTrue(src.contains("public static String docComplete(int raw)"));
        assertTrue(src.contains("正在读取"));
        assertFalse(src.contains("import android."));
    }

    private static int count(String text, String needle) {
        int n = 0;
        int at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}