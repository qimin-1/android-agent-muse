package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r442：向量退化诊断文案改走 EmbeddingLogText。 */
public class EmbeddingLogTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：文档切片向量日志随导入流程外提到 MainMediaIntake。 */
    private static final Path INTAKE = Path.of("src/main/java/com/linyuan/app/MainMediaIntake.java");
    private static final Path SEARCH =
            Path.of("src/main/java/com/linyuan/app/data/KnowledgeSearch.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/EmbeddingLogText.java");
    private static final Path WRITER =
            Path.of("src/main/java/com/linyuan/app/data/DocKnowledgeWriter.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesEmbeddingLogTexts() throws IOException {
        String src = read(ACTIVITY) + "\n" + read(INTAKE)
                + "\n" + read(Path.of("src/main/java/com/linyuan/app/MemoryPromptAssembler.java"));
        assertEquals(1, count(src,
                "com.linyuan.app.core.EmbeddingLogText.chunkVectorFailed(e.getMessage())"));
        assertEquals(1, count(src,
                "com.linyuan.app.core.EmbeddingLogText.memoryQueryVectorFailed(e.getMessage())"));
        assertEquals(1, count(read(SEARCH),
                "android.util.Log.w(\"VC_EMB\", "
                        + "com.linyuan.app.core.EmbeddingLogText.knowledgeQueryVectorFailed(e.getMessage()));"));

        assertFalse(src.contains("\"知识库分片算向量失败（该片将无向量，仅关键词可搜）: \""));
        assertFalse(src.contains("\"记忆检索查询向量失败（本轮退化为纯关键词排序）: \""));
        assertFalse(src.contains("\"知识库检索查询向量失败（本轮退化为纯关键词命中）: \""));
    }

    @Test
    public void dataLayerOwnsItsOwnCopies() throws IOException {
        String writer = read(WRITER);
        assertTrue(writer.contains("DocKnowledgeWriterText.embedFailLog(e.getMessage())"));

        String src = read(HELPER);
        assertTrue(src.contains("public static String chunkVectorFailed(String message)"));
        assertTrue(src.contains("public static String memoryQueryVectorFailed(String message)"));
        assertTrue(src.contains("public static String knowledgeQueryVectorFailed(String message)"));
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