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
 * 锁住第 240 轮对 PhoneAwarenessSection.attach 的拆分：原来 73 行里「容器 → 折叠头（箭头 + 标题）→
 * 折叠体 → 折叠交互 → 五个开关 → 状态行 → 接线 → 插到保存按钮前」连写，现在主方法只按顺序装配。
 *
 * <p>手机感知面板是用户授权与开关的唯一入口：五个开关顺序（总开关 / 空闲 / 位置 / 通话 / 通知）绑定到
 * 构造函数的位置参数，一旦换序就会把权限开关接错；折叠体的默认隐藏与箭头翻转也必须保持。
 */
public class PhoneAwarenessSectionAttachStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/PhoneAwarenessSection.java";

    private static final String SIG = "    public static PhoneAwarenessSection attach(Host host, ViewGroup content) {";

    private static final String SIG_SECTION = "    private static LinearLayout buildSectionShell(Activity act) {";

    private static final String SIG_HEAD = "    private static LinearLayout buildHeadRow(Host host, Activity act) {";

    private static final String SIG_ARROW = "    private static TextView addHeadArrow(LinearLayout head, Activity act, Host host) {";

    private static final String SIG_TITLE = "    private static void addHeadTitle(LinearLayout head, Activity act, Host host) {";

    private static final String SIG_BOX = "    private static LinearLayout buildPhoneBox(Host host, Activity act) {";

    private static final String SIG_TOGGLE = "    private static void bindCollapseToggle(final LinearLayout head, final TextView arrow,";

    private static final String SIG_STATUS = "    private static TextView buildStatusText(Activity act, Host host, LinearLayout box) {";

    private static final String[] MAIN = {
            "Activity act = host.activity();",
            "final LinearLayout section = buildSectionShell(act);",
            "final LinearLayout head = buildHeadRow(host, act);",
            "final TextView arrow = addHeadArrow(head, act, host);",
            "addHeadTitle(head, act, host);",
            "LinearLayout box = buildPhoneBox(host, act);",
            "section.addView(head);",
            "LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT,",
            "ViewGroup.LayoutParams.WRAP_CONTENT);",
            "blp.topMargin = host.dp(6);",
            "section.addView(box, blp);",
            "final View boxShell = host.wrapCollapseContent(box);",
            "bindCollapseToggle(head, arrow, boxShell);",
            "addDescription(box, host, act);",
            "Switch[] sw = createSwitches(act, host, box);",
            "final Switch masterSw = sw[0];",
            "final Switch idleSw = sw[1];",
            "final Switch locSw = sw[2];",
            "final Switch callSw = sw[3];",
            "final Switch notifSw = sw[4];",
            "TextView statusText = buildStatusText(act, host, box);",
            "final PhoneAwarenessSection self = new PhoneAwarenessSection(host, section, arrow, boxShell,",
            "statusText, masterSw, idleSw, locSw, callSw, notifSw);",
            "wireSwitchListeners(act, host, self, masterSw, idleSw, locSw, callSw, notifSw);",
            "addPermissionRows(act, host, self, box);",
            "insertBeforeSaveButton(host, content, section);",
            "self.refresh();",
            "return self;",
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
        fail("PhoneAwarenessSection.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesInOrder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("attach must stay small (was 73 lines): " + b.size(), b.size() <= 42);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not style the head", all.contains("setBackgroundResource("));
        assertFalse("main must not set text sizes", all.contains("setTextSize("));
        assertFalse("main must not wire the collapse click", all.contains("setOnClickListener"));
    }

    @Test
    public void switchOrderIsPinned() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        int master = all.indexOf("final Switch masterSw = sw[0];");
        int idle = all.indexOf("final Switch idleSw = sw[1];");
        int loc = all.indexOf("final Switch locSw = sw[2];");
        int call = all.indexOf("final Switch callSw = sw[3];");
        int notif = all.indexOf("final Switch notifSw = sw[4];");
        assertTrue("switch slot order changed", master >= 0 && idle > master && loc > idle
                && call > loc && notif > call);
        assertTrue(all.contains("statusText, masterSw, idleSw, locSw, callSw, notifSw);"));
    }

    @Test
    public void helpersFollowTheMainMethodInAssemblyOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SECTION, SIG_HEAD, SIG_ARROW, SIG_TITLE, SIG_BOX,
                SIG_TOGGLE, SIG_STATUS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void headKeepsCardChromeAndArrowAndTitle() {
        String head = bodyText(SIG_HEAD);
        assertTrue(head.contains("head.setOrientation(LinearLayout.HORIZONTAL);"));
        assertTrue(head.contains("head.setGravity(Gravity.CENTER_VERTICAL);"));
        assertTrue(head.contains("head.setBackgroundResource(R.drawable.card);"));
        assertTrue(head.contains("head.setPadding(host.dp(14), host.dp(13), host.dp(14), host.dp(13));"));

        String arrow = bodyText(SIG_ARROW);
        assertTrue(arrow.contains("arrow.setText(PhoneAwarenessText.expandGlyph());"));
        assertTrue(arrow.contains("arrow.setTextSize(14.0F);"));
        assertTrue(arrow.contains("alp.setMarginEnd(host.dp(8));"));
        assertTrue(arrow.contains("head.addView(arrow, alp);"));

        String title = bodyText(SIG_TITLE);
        assertTrue(title.contains("headTitle.setText(PhoneAwarenessText.sectionTitle());"));
        assertTrue(title.contains("headTitle.setTextSize(14.0F);"));
        assertTrue(title.contains("headTitle.setTypeface((Typeface) null, 1);"));
    }

    @Test
    public void boxKeepsHiddenDefault() {
        String b = bodyText(SIG_BOX);
        assertTrue(b.contains("box.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("box.setBackgroundResource(R.drawable.card);"));
        assertTrue(b.contains("box.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));"));
        assertTrue(b.contains("box.setVisibility(View.GONE);"));
        assertTrue(b.contains("return box;"));
    }

    @Test
    public void toggleKeepsFlipLogic() {
        String b = bodyText(SIG_TOGGLE);
        assertTrue(b.contains("boolean show = boxShell.getVisibility() != View.VISIBLE;"));
        assertTrue(b.contains("boxShell.setVisibility(show ? View.VISIBLE : View.GONE);"));
        assertTrue(b.contains("arrow.setText(show ? PhoneAwarenessText.collapseGlyph() : PhoneAwarenessText.expandGlyph());"));
    }

    @Test
    public void statusKeepsSizeAndPadding() {
        String b = bodyText(SIG_STATUS);
        assertTrue(b.contains("statusText.setTextSize(12.0F);"));
        assertTrue(b.contains("statusText.setTextColor(host.col(R.color.text2));"));
        assertTrue(b.contains("statusText.setPadding(0, host.dp(6), 0, host.dp(6));"));
        assertTrue(b.contains("box.addView(statusText);"));
        assertTrue(b.contains("return statusText;"));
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
        fail("PhoneAwarenessSection.java not found");
    }
}