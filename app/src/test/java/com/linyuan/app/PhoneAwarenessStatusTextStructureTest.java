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
 * 锁住第 255 轮对 PhoneAwareness.statusText 的拆分：原来 66 行是一条 StringBuilder 连拼 13 条自检项
 * （用量/无障碍/位置/通话/通知/日程/联系人/步数/短信/可做之事/归档/加密），现在每条自检项一个方法。
 *
 * <p>自检是模型判断「手机感知为什么没数据」的唯一依据：每项都要区分「开关关着」「权限没给」「设备不支持」
 * 并给出对应动作；步数还有四种状态与统计口径说明。任何一条文案或阈值走动都会让模型给错排查建议。
 */
public class PhoneAwarenessStatusTextStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/PhoneStatus.java";

    private static final String SIG = "    static String statusText(Context c, AppDatabase d) {";

    private static final String[] HELPERS = {
            "    private static void appendUsageLine(Context c, StringBuilder sb) {",
            "    private static void appendAccessibilityLine(Context c, StringBuilder sb) {",
            "    private static void appendLocationLine(Context c, AppDatabase d, StringBuilder sb) {",
            "    private static void appendCallsLine(Context c, AppDatabase d, StringBuilder sb) {",
            "    private static void appendNotificationsLine(Context c, AppDatabase d, StringBuilder sb) {",
            "    private static void appendCalendarLine(Context c, StringBuilder sb) {",
            "    private static void appendContactsLine(Context c, StringBuilder sb) {",
            "    private static void appendStepsLine(Context c, StringBuilder sb) {",
            "    private static void appendSmsLine(Context c, StringBuilder sb) {",
            "    private static void appendCapabilityLine(Context c, StringBuilder sb) {",
            "    private static void appendFootprintLine(Context c, AppDatabase d, StringBuilder sb) {",
    };

    private static final String[] MAIN = {
            "if (c == null || d == null) {",
            "return \"Phone awareness is unavailable.\";",
            "}",
            "StringBuilder sb = new StringBuilder();",
            "sb.append(\"[Phone awareness self-check] \").append(AiClient.nowText()).append(\"\\n\");",
            "sb.append(\"· Master switch: \").append(PhoneAwareness.enabled(c) ? \"on\" : \"off\")",
            ".append(\" (background silent logging \").append(PhoneAwareness.idleLog(c) ? \"on\" : \"off (only logs during conversations)\").append(\")\\n\");",
            "appendUsageLine(c, sb);",
            "appendAccessibilityLine(c, sb);",
            "appendLocationLine(c, d, sb);",
            "appendCallsLine(c, d, sb);",
            "appendNotificationsLine(c, d, sb);",
            "appendCalendarLine(c, sb);",
            "appendContactsLine(c, sb);",
            "appendStepsLine(c, sb);",
            "appendSmsLine(c, sb);",
            "appendCapabilityLine(c, sb);",
            "appendFootprintLine(c, d, sb);",
            "sb.append(\"(If the data you want is not here: first check which item is missing permission and turn on the corresponding switch or grant; \"",
            "+ \"parameters and thresholds like these need not be asked of the user - this self-check can verify them.)\");",
            "return sb.toString();",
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
        fail("PhoneStatus.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAppendsHeadAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("statusText must stay small (was 66 lines): " + b.size(), b.size() <= 24);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerQueriesAnything() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not read calls", all.contains("listPhoneCalls("));
        assertFalse("main must not read steps", all.contains("stepsToday("));
        assertFalse("main must not read contacts", all.contains("ContactsHelper."));
        assertFalse("main must not check encryption", all.contains("SecretBox."));
    }

    @Test
    public void helpersFollowTheMainMethodInBulletOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : HELPERS) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void usageAndAccessibilityKeepStates() {
        String usage = bodyText(HELPERS[0]);
        assertTrue(usage.contains("boolean usage = PhoneAwareness.hasUsageAccess(c);"));
        assertTrue(usage.contains("List<String[]> u = usage ? PhoneAwareness.usageToday(c) : null;"));
        assertTrue(usage.contains("+ (u == null ? 0 : u.size()) + \" apps today)"));
        String acc = bodyText(HELPERS[1]);
        assertTrue(acc.contains("PhoneAwareness.accessibilityOn() ? \"on (app action log available)\""));
        assertTrue(acc.contains("\"off (cannot read taps/scrolls in other apps)\""));
    }

    @Test
    public void locationKeepsThreeWayBranch() {
        String b = bodyText(HELPERS[2]);
        assertTrue(b.contains("sb.append(\"· Location: \").append(!PhoneAwareness.locationOn(c) ? \"off\" : (loc ? \"granted\" : \"missing permission\"))"));
        assertTrue(b.contains("String.format(Locale.US, \" (latest coords %.5f,%.5f)\", coords[0], coords[1])"));
    }

    @Test
    public void callsAndNotificationsKeepRowCounts() {
        String calls = bodyText(HELPERS[3]);
        assertTrue(calls.contains("int callCnt = d.listPhoneCalls(0, 500).size();"));
        assertTrue(calls.contains(".append(\" (\").append(callCnt).append(\" rows in DB)\").append(\"\\n\");"));
        String notif = bodyText(HELPERS[4]);
        assertTrue(notif.contains("int notifCnt = d.listPhoneNotifications(0, 500).size();"));
        assertTrue(notif.contains("PhoneNotificationListener.granted(c) ? \"granted\" : \"missing grant\""));
    }

    @Test
    public void calendarAndContactsKeepCounts() {
        String cal = bodyText(HELPERS[5]);
        assertTrue(cal.contains("List<String> cal = PhoneAwareness.calendarSoon(c);"));
        assertTrue(cal.contains("(\" (\" + cal.size() + \" upcoming events)\")"));
        String contacts = bodyText(HELPERS[6]);
        assertTrue(contacts.contains("ContactsHelper.canRead(c) ? \"OK\" : \"missing permission\""));
        assertTrue(contacts.contains("ContactsHelper.canWrite(c) ? \"OK\" : \"missing permission\""));
        assertTrue(contacts.contains("ContactsHelper.canCall(c) ? \"OK\" : \"missing permission\""));
        assertTrue(contacts.contains("(\" (\" + contacts + \" contacts total)\")"));
    }

    @Test
    public void stepsKeepFourStatesAndBasisNote() {
        String b = bodyText(HELPERS[7]);
        assertTrue(b.contains("if (st >= 0) {"));
        assertTrue(b.contains("stepText = st + \" steps today\";"));
        assertTrue(b.contains("if (since != null) {"));
        assertTrue(b.contains("stepText += since;"));
        assertTrue(b.contains("(counting basis: the sensor reports a total since boot and we take the difference for the day; "));
        assertTrue(b.contains("else if (st == PhoneAwareness.STEP_NO_PERM) {"));
        assertTrue(b.contains("stepText = PhoneAwarenessText.stepPermissionMissing();"));
        assertTrue(b.contains("else if (st == PhoneAwareness.STEP_PENDING) {"));
        assertTrue(b.contains("stepText = \"sensor present but no reading yet; try again shortly\";"));
        assertTrue(b.contains("else {"));
        assertTrue(b.contains("stepText = \"this device has no step sensor\";"));
        assertTrue(b.contains("nt == null ? \"network unreadable\" : nt"));
    }

    @Test
    public void smsCapabilityFootprintKeepCopy() {
        String sms = bodyText(HELPERS[8]);
        assertTrue(sms.contains("\" today, read live, not stored)\""));
        assertTrue(sms.contains("\"not granted (cannot read today's SMS)\""));
        String cap = bodyText(HELPERS[9]);
        assertTrue(cap.contains("AssistantAccessibilityService.canScreenshot() ? \"OK\" : \"not possible (accessibility off)\""));
        assertTrue(cap.contains("PhoneNotificationListener.sessionCount(c)"));
        assertTrue(cap.contains("playing == null ? \", nothing playing now\" : (\", now playing: \" + playing)"));
        String foot = bodyText(HELPERS[10]);
        assertTrue(foot.contains("\"· Archive & footprint: 5-minute granularity kept 7 days, daily totals kept 1 year; \""));
        assertTrue(foot.contains("d.countPhoneAwarenessRows()"));
        assertTrue(foot.contains("PhoneAwareness.tokenCost(c, d)"));
        assertTrue(foot.contains("PROMPT_TOKEN_CAP"));
        assertTrue(foot.contains("SecretBox.active(c) ? \"on (system key)\" : \"unavailable, stored in plaintext\""));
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
        fail("PhoneStatus.java not found");
    }
}