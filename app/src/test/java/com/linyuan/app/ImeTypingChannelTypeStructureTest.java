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
 * 锁住第 276 轮对 ImeTypingChannel.type 的拆分：原来 59 行里「前置守卫 → IME 选择/静默切换 → 等 700ms
 * → 敲字 → 超时 → 没敲全的两种原因 → 等发送回执 → 成功/失败回包」连读，现在「没敲全的原因」与
 * 「等发送回执」各成一个方法。
 *
 * <p>这是 WX 输入框唯一的打字通道：能静默切就必须静默、不能静默且在 Activity 里要弹出选择器并给出
 * 「点 lin渊打字通道再试一次」的指引、切换后要等 700ms、敲字 15s 超时、发送回执 8s。
 * 微信把发送按钮攥在自己手里，所以失败文案必须明确「文字已输进去了，去点屏幕上的发送键」。
 */
public class ImeTypingChannelTypeStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/voice/ImeTypingChannel.java";

    private static final String SIG = "    public static String type(Context ctx, AppSettings settings, String input, int speed, boolean wantSend) {";

    private static final String SIG_PARTIAL = "    private static String partialTypeError(TypeWait tw, String input) {";

    private static final String SIG_SEND = "    private static String awaitSendResult(TypeWait tw, String input, boolean canSilent) {";

    private static final String[] MAIN = {
            "if (ctx == null || input == null || input.isEmpty()) return null;",
            "if (!LinYuanImeService.isEnabledInSystem(ctx)) return null;",
            "final boolean canSilent = ImeSwitcher.canSwitchSilently(ctx);",
            "final boolean alreadyOurs = LinYuanImeService.isCurrentInSystem(ctx);",
            "if (canSilent) {",
            "if (!alreadyOurs && !ImeSwitcher.switchToOurs(ctx)) return null;",
            "} else if (!alreadyOurs) {",
            "if (ctx instanceof android.app.Activity) {",
            "MAIN.post(() -> ImeSwitcher.showPicker(ctx));",
            "return err(\"This input field cannot be read (apps like 微信 block accessibility reading). The IME picker has been opened for you - \"",
            "+ \"tap \\\"lin渊打字通道\\\", then let me try again. \"",
            "+ \"(To make this fully automatic with no popup: connect the phone to a computer and run the one-time adb authorization; see the instructions on the settings page)\");",
            "}",
            "return null;",
            "}",
            "if (!alreadyOurs) {",
            "try { Thread.sleep(700); } catch (InterruptedException ignored) { }",
            "}",
            "TypeWait tw = typeAndWait(input, speed, wantSend);",
            "if (!tw.finished) return err(\"The typing channel timed out (no response in 15s); please retry\");",
            "boolean typedAll = tw.typed >= 0 && tw.typed == input.length();",
            "if (!typedAll) return err(partialTypeError(tw, input));",
            "if (wantSend) return awaitSendResult(tw, input, canSilent);",
            "String restoredNote = canSilent ? \" (your IME was automatically restored after typing)\" : \"\";",
            "return ok(\"Typed character by character: \" + input + restoredNote);",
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
        fail("ImeTypingChannel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyDrivesTheChannel() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("type must stay small (was 59 lines): " + b.size(), b.size() <= 42);
        assertEquals("type statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerComposesFailureTexts() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not compose the partial message", all.contains("Only the first "));
        assertFalse("main must not wait on the send latch", all.contains("tw.sendLatch.await("));
        assertFalse("main must not branch on sendOk", all.contains("tw.sendOk[0]"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PARTIAL, SIG_SEND}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void partialKeepsTwoReasons() {
        String b = bodyText(SIG_PARTIAL);
        assertTrue(b.contains("if (tw.typed > 0) {"));
        assertTrue(b.contains("return \"Only the first \" + tw.typed + \"/\" + input.length() + \" characters got typed (\""));
        assertTrue(b.contains("(tw.reason == null ? \"the input field interrupted\" : tw.reason) + \")\""));
        assertTrue(b.contains("? \"no typeable input field - tap the input field first so the cursor appears\" : tw.reason"));
    }

    @Test
    public void sendKeepsTimeoutAndSuccessNote() {
        String b = bodyText(SIG_SEND);
        assertTrue(b.contains("gotSend = tw.sendLatch.await(8, java.util.concurrent.TimeUnit.SECONDS);"));
        assertTrue(b.contains("Thread.currentThread().interrupt();"));
        assertTrue(b.contains("gotSend = false;"));
        assertTrue(b.contains("return ok(\"Typed character by character and **sent successfully**: \" + input"));
        assertTrue(b.contains("+ (canSilent ? \" (your IME was automatically restored after typing)\" : \"\"));"));
        assertTrue(b.contains("return err(sendFailureText(tw, gotSend));"));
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
        fail("ImeTypingChannel.java not found");
    }
}