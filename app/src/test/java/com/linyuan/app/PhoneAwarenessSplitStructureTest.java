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
 * 锁住 r628 对 PhoneAwareness 的三向拆分：文本格式化与分桶（PhoneText）、状态注入块（PhonePrompt）、
 * 自检文本（PhoneStatus）各成一类；PhoneAwareness 只保留采集、存储与权限入口。
 */
public class PhoneAwarenessSplitStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/groupchat/PhoneAwareness.java";

    private static final String[] PARTS = {"PhoneText", "PhonePrompt", "PhoneStatus"};

    private static List<String> lines(String rel) {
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

    @Test
    public void panelStaysUnderTheLineLimit() {
        int n = lines(PANEL).size();
        assertTrue("PhoneAwareness is " + n + " lines", n <= 1000);
    }

    @Test
    public void everyPartFileExists() {
        for (String name : PARTS) {
            List<String> src = lines("src/main/java/com/linyuan/app/groupchat/" + name + ".java");
            assertTrue(name + " is a shell", src.size() > 20);
        }
    }

    @Test
    public void panelOnlyKeepsThinDelegates() {
        String all = String.join("\n", lines(PANEL));
        assertTrue(all.contains("return PhonePrompt.promptBlock(c, d, false);"));
        assertTrue(all.contains("return PhonePrompt.promptBlock(c, d, assistant);"));
        assertTrue(all.contains("return PhoneStatus.statusText(c, d);"));
        // 搬走的实现不许回流
        for (String gone : new String[]{"appendStatusHeadline", "appendFactsFooter",
                "appendFootprintLine", "bucketLine(", "groupLine("}) {
            assertFalse(gone + " must not be back in PhoneAwareness", all.contains(gone));
        }
    }

    @Test
    public void textHolderStaysAndroidFree() {
        List<String> src = lines("src/main/java/com/linyuan/app/groupchat/PhoneText.java");
        for (String l : src) {
            assertFalse("PhoneText must not import android: " + l, l.trim().startsWith("import android."));
        }
        assertTrue(String.join("\n", src).contains("static String cellText(AppDatabase.PhoneBucketCell cell)"));
    }
}