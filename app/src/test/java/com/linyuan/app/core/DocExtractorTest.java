package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * V3-080：文档抽取的纯 JVM 行为。
 *
 * <p>DocExtractor 此前 0 行执行。这里覆盖 UTF-8/BOM、空文件、图片/二进制拒绝、
 * 乱码比例、40 万字截断、5MB 上限和分块边界；不依赖 Android，也不读真实文件。
 */
public class DocExtractorTest {

    @Test
    public void utf8TextIsDecodedWithCharCount() {
        DocExtractor.DocResult r = DocExtractor.extract(stream("你好，世界"), "a.txt");
        assertEquals("你好，世界", r.text);
        assertEquals(5, r.charCount);
        assertFalse(r.truncated);
        assertEquals(null, r.error);
    }

    @Test
    public void utf8BomIsStripped() {
        byte[] body = "hello".getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[body.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(body, 0, withBom, 3, body.length);

        DocExtractor.DocResult r = DocExtractor.extract(new ByteArrayInputStream(withBom), "b.txt");
        assertEquals("hello", r.text);
    }

    @Test
    public void emptyAndBinaryFilesAreRejected() {
        DocExtractor.DocResult empty = DocExtractor.extract(stream(""), "empty.txt");
        assertNotNull(empty.error);
        assertEquals("", empty.text);

        DocExtractor.DocResult image = DocExtractor.extract(stream("not an image"),
                "photo.png");
        assertNotNull(image.error);

        byte[] png = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0, 0, 0, 0, 1, 2, 3, 4};
        DocExtractor.DocResult magic = DocExtractor.extract(new ByteArrayInputStream(png), "noext");
        assertNotNull(magic.error);
    }

    @Test
    public void garbledTextIsRejected() {
        byte[] bad = new byte[200];
        java.util.Arrays.fill(bad, (byte) 0xFF);
        DocExtractor.DocResult r = DocExtractor.extract(new ByteArrayInputStream(bad), "bad.txt");
        assertNotNull(r.error);
    }

    @Test
    public void longTextIsTruncatedAtLimit() {
        StringBuilder sb = new StringBuilder(DocExtractor.MAX_DOC_CHARS + 100);
        for (int i = 0; i < DocExtractor.MAX_DOC_CHARS + 100; i++) {
            sb.append('a');
        }
        DocExtractor.DocResult r = DocExtractor.extract(stream(sb.toString()), "big.txt");
        assertTrue(r.truncated);
        assertEquals(DocExtractor.MAX_DOC_CHARS, r.text.length());
        assertEquals(DocExtractor.MAX_DOC_CHARS + 100, r.charCount);
    }

    @Test
    public void oversizedFileIsRejectedBeforeDecode() {
        byte[] big = new byte[DocExtractor.MAX_FILE_BYTES + 1];
        java.util.Arrays.fill(big, (byte) 'a');
        DocExtractor.DocResult r = DocExtractor.extract(new ByteArrayInputStream(big), "huge.txt");
        assertNotNull(r.error);
        assertEquals("", r.text);
    }

    @Test
    public void chunkTextSplitsOnSentenceEndAndKeepsOrder() {
        String text = "第一句。第二句！第三句？第四句";
        List<DocExtractor.Chunk> chunks = DocExtractor.chunkText(text);
        assertFalse(chunks.isEmpty());
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            assertEquals(i, chunks.get(i).index);
            joined.append(chunks.get(i).text);
        }
        assertTrue(joined.toString().contains("第一句"));
        assertTrue(joined.toString().contains("第四句"));
        assertTrue(DocExtractor.chunkText("").isEmpty());
        assertTrue(DocExtractor.chunkText(null).isEmpty());
    }

    private static InputStream stream(String s) {
        return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
    }
}