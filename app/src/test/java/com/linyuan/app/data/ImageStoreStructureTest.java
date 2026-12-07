package com.linyuan.app.data;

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
 * 锁住 r610：Uri→Base64 与 Base64→文件的图片落地从 MainActivity 外提到
 * {@code data/ImageStore}。探测/解码各开一次流、按 768 长边降采样、超长再等比缩、
 * JPEG 82、finally 里回收两张位图；保存仍落在 {@code files/imgs/img_<时间戳>.jpg}。
 */
public class ImageStoreStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/data/ImageStore.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";
    /** V3-030：图片投递外提到 MainMediaIntake。 */
    private static final String INTAKE_REL = "src/main/java/com/linyuan/app/MainMediaIntake.java";
    private static final String CHAT_MEDIA_REL = "src/main/java/com/linyuan/app/MainChatMedia.java";

    private static final String PROBE =
            "    private static int probeSampleSize(Context ctx, Uri uri) throws Exception {";

    private static final String LOAD = "    public static String load(Context ctx, Uri uri) {";

    private static final String SAVE = "    public static String save(Context ctx, String b64) {";

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(find(REL));
    }

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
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

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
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

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    private static int occurrences(String text, String needle) {
        int n = 0;
        int at = text.indexOf(needle);
        while (at >= 0) {
            n++;
            at = text.indexOf(needle, at + needle.length());
        }
        return n;
    }

    @Test
    public void constantsKeepTheHistoricalCompressionBudget() {
        String src = read(REL);
        assertTrue(src.contains("public static final int MAX_SIDE = 768;"));
        assertTrue(src.contains("public static final int JPEG_QUALITY = 82;"));
    }

    @Test
    public void probeReadsBoundsThenConvertsToSampleSize() {
        String b = bodyText(PROBE);
        assertTrue(b.contains("probe.inJustDecodeBounds = true;"));
        assertTrue(b.contains("BitmapFactory.decodeStream(pis, null, probe);"));
        assertTrue(b.contains("pis.close();"));
        assertTrue(b.contains("return sampleSize(probe.outWidth, probe.outHeight, MAX_SIDE);"));
    }

    @Test
    public void loadProbesThenDecodesAndRecycles() {
        String b = bodyText(LOAD);
        assertTrue(b.contains("opts.inSampleSize = probeSampleSize(ctx, uri);"));
        assertEquals("decode must open the Uri once", 1,
                occurrences(b, "ctx.getContentResolver().openInputStream(uri)"));
        assertTrue(b.contains("if (bitmap == null) {"));
        assertTrue(b.contains("if (w > MAX_SIDE || h > MAX_SIDE) {"));
        assertTrue(b.contains("int[] target = targetSize(w, h, MAX_SIDE);"));
        assertTrue(b.contains("scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);"));
        assertTrue(b.contains("Log.i(\"VC_IMG\", \"compressed to \""));
        assertTrue(b.contains("java.util.Base64.getEncoder().encodeToString(out.toByteArray());"));
        assertTrue(b.contains("if (scaled != null && scaled != bitmap) {"));
        assertTrue(b.contains("scaled.recycle();"));
        assertTrue(b.contains("bitmap.recycle();"));
        assertFalse("must not build the payload from the unscaled bitmap",
                b.contains("bitmap.compress("));
    }

    @Test
    public void saveWritesIntoTheImgsDirectory() {
        String b = bodyText(SAVE);
        assertTrue(b.contains("if (b64 == null || b64.isEmpty()) {"));
        assertTrue(b.contains("new File(ctx.getFilesDir(), \"imgs\")"));
        assertTrue(b.contains("if (!dir.exists()) {"));
        assertTrue(b.contains("dir.mkdirs();"));
        assertTrue(b.contains("\"img_\" + System.currentTimeMillis() + \".jpg\""));
        assertTrue(b.contains("java.util.Base64.getDecoder().decode(b64)"));
        assertTrue(b.contains("out.write(bytes);"));
        assertTrue(b.contains("out.close();"));
        assertTrue(b.contains("return f.getAbsolutePath();"));
    }

    @Test
    public void mainActivityDelegatesAndDropsOldImageIo() {
        String src = read(MAIN_REL) + "\n" + read(INTAKE_REL) + "\n" + read(CHAT_MEDIA_REL);
        assertTrue(src.contains("ImageStore.load(host.activity(), uri)"));
        assertEquals(3, occurrences(src, "ImageStore.save("));
        assertFalse(src.contains("private String loadImageAsBase64("));
        assertFalse(src.contains("private String saveImageFile("));
    }

    @Test
    public void fileStaysLf() {
        assertTrue("ImageStore.java must stay LF", !read(REL).contains("\r\n"));
    }
}