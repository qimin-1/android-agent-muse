package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

/**
 * 永久守卫：文案持有类（*Text / *Log / *Notices / *Prompts / *Rules / *Labels / *Replies /
 * *Notice / *Summary / *Notes）默认不得 import android.*，这样它们能在 JVM 上直接跑、
 * 也不会悄悄把 Context 带进纯文案层。
 *
 * <p>允许清单只有三个，且理由固定：{@code SpeechErrorText} 用 {@code SpeechRecognizer}
 * 的错误码常量；{@code AutoReplyNotice} 本身就是通知构建器；{@code SubAgentLog} 是
 * SharedPreferences 持久化。新增条目必须在提交里说明为什么它不是纯文案。
 */
public class TextHelperPurityStructureTest {

    private static final String[] SUFFIXES = {
        "Text", "Log", "Notices", "Prompts", "Rules", "Labels", "Replies",
        "Notice", "Summary", "Notes",
    };

    private static final Set<String> ANDROID_ALLOWED = new LinkedHashSet<>(Arrays.asList(
            "com/linyuan/app/core/SpeechErrorText.java",
            "com/linyuan/app/groupchat/AutoReplyNotice.java",
            "com/linyuan/app/ui/SubAgentLog.java"));

    private static File sourceRoot() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, "app/src/main/java");
            if (f.isDirectory()) return f;
            dir = dir.getParentFile();
        }
        fail("app/src/main/java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<File> holders(File root) {
        List<File> out = new ArrayList<>();
        File[] files = root.listFiles();
        if (files == null) return out;
        for (File f : files) {
            if (f.isDirectory()) {
                out.addAll(holders(f));
                continue;
            }
            String name = f.getName();
            if (!name.endsWith(".java")) continue;
            String stem = name.substring(0, name.length() - 5);
            for (String suffix : SUFFIXES) {
                if (stem.endsWith(suffix)) {
                    out.add(f);
                    break;
                }
            }
        }
        return out;
    }

    private static String rel(File root, File f) {
        return root.toPath().relativize(f.toPath()).toString().replace('\\', '/');
    }

    @Test
    public void textHoldersStayAndroidFree() throws IOException {
        File root = sourceRoot();
        List<File> all = holders(root);
        assertTrue("walker found too few holders: " + all.size(), all.size() >= 200);

        List<String> offenders = new ArrayList<>();
        for (File f : all) {
            String src = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            if (!src.contains("import android.")) continue;
            String rel = rel(root, f);
            if (!ANDROID_ALLOWED.contains(rel)) {
                offenders.add(rel);
            }
        }
        assertTrue("new Android import in a text holder: " + offenders, offenders.isEmpty());
    }

    @Test
    public void allowlistStaysTinyAndExists() {
        assertEquals("allowlist grew; document the reason for each entry",
                3, ANDROID_ALLOWED.size());
        File root = sourceRoot();
        for (String rel : ANDROID_ALLOWED) {
            assertTrue("allowlisted holder missing: " + rel, new File(root, rel).isFile());
        }
    }

    @Test
    public void everySuffixIsStillRepresented() {
        File root = sourceRoot();
        List<File> all = holders(root);
        for (String suffix : SUFFIXES) {
            boolean hit = false;
            for (File f : all) {
                String stem = f.getName().substring(0, f.getName().length() - 5);
                if (stem.endsWith(suffix)) {
                    hit = true;
                    break;
                }
            }
            assertTrue("no holder ends with " + suffix, hit);
        }
    }
}