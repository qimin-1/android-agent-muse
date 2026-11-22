package com.linyuan.app.tools;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FileManagerToolHandlerTest {

    @Test
    public void onlyFileManagerIsHandledHere() {
        assertTrue(FileManagerToolHandler.handles("file_manager"));
        assertFalse(FileManagerToolHandler.handles("diary"));
        assertFalse(FileManagerToolHandler.handles(""));
    }

    @Test
    public void blankPathFallsBackToStorageRoot() {
        assertEquals("/sdcard", FileManagerToolHandler.normalizePath(null, "/sdcard"));
        assertEquals("/sdcard", FileManagerToolHandler.normalizePath("   ", "/sdcard"));
    }

    @Test
    public void fileUriPrefixIsStripped() {
        assertEquals("/sdcard/a.txt", FileManagerToolHandler.normalizePath("file:///sdcard/a.txt", "/sdcard"));
        assertEquals("/sdcard/a.txt", FileManagerToolHandler.normalizePath("  /sdcard/a.txt  ", "/sdcard"));
    }

    @Test
    public void humanSizeUsesBinaryUnits() {
        assertEquals("0B", FileManagerToolHandler.humanSize(0));
        assertEquals("1023B", FileManagerToolHandler.humanSize(1023));
        assertEquals("1.0KB", FileManagerToolHandler.humanSize(1024));
        assertEquals("1.0MB", FileManagerToolHandler.humanSize(1024 * 1024));
        assertEquals("1.0GB", FileManagerToolHandler.humanSize(1024L * 1024 * 1024));
    }

    @Test
    public void readTextFileReadsUtf8AndRejectsBinary() throws Exception {
        File dir = Files.createTempDirectory("fmtest").toFile();
        try {
            File txt = new File(dir, "a.txt");
            try (FileOutputStream fos = new FileOutputStream(txt)) {
                fos.write("你好\nworld".getBytes(StandardCharsets.UTF_8));
            }
            assertEquals("你好\nworld", FileManagerToolHandler.readTextFile(txt));

            File bin = new File(dir, "b.bin");
            try (FileOutputStream fos = new FileOutputStream(bin)) {
                fos.write(new byte[]{'a', 0, 'b'});
            }
            assertNull(FileManagerToolHandler.readTextFile(bin));
            assertNull(FileManagerToolHandler.readTextFile(new File(dir, "missing.txt")));
        } finally {
            FileManagerToolHandler.deleteRecursive(dir);
        }
    }

    @Test
    public void deleteRecursiveRemovesNestedTree() throws Exception {
        File dir = Files.createTempDirectory("fmtest").toFile();
        File nested = new File(dir, "x/y");
        assertTrue(nested.mkdirs());
        assertTrue(new File(nested, "z.txt").createNewFile());
        assertTrue(FileManagerToolHandler.deleteRecursive(dir));
        assertFalse(dir.exists());
    }
}
