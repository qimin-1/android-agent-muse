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
 * 锁住第 314 轮对 GmMemberPanel.addMemberActions 的拆分：原来 60 行（且整体多缩进一层）把「操作行、参与开关、
 * 思考档、内置标记或删除、编辑」全堆着，现在五个部件各成一个方法，主方法只剩六行编排。
 *
 * <p>成员操作契约：操作行右对齐、上边距 dp(10)；参与开关立刻写库并改按钮文案与主/幽灵底色；思考档按钮点开
 * 档位选择器并回写成员；内置成员显示灰字「内置」且不可删，自定义成员显示红色「删除」走二次确认；编辑按钮用
 * 主按钮样式、与左侧间距 dp(8)。
 */
public class GmMemberPanelActionsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmMemberPanel.java";

    private static final String SIG = "   private void addMemberActions(LinearLayout card, AppDatabase.GmMember m) {";

    private static final String SIG_ROW = "   private LinearLayout buildMemberActionRow() {";

    private static final String SIG_TOGGLE = "   private void addActiveToggle(LinearLayout row, AppDatabase.GmMember m) {";

    private static final String SIG_THINK = "   private void addThinkButton(LinearLayout row, AppDatabase.GmMember m) {";

    private static final String SIG_TAIL = "   private void addMemberTailActions(LinearLayout row, AppDatabase.GmMember m) {";

    private static final String SIG_EDIT = "   private void addEditButton(LinearLayout row, AppDatabase.GmMember m) {";

    private static final String[] MAIN = {
            "LinearLayout row = buildMemberActionRow();",
            "addActiveToggle(row, m);",
            "addThinkButton(row, m);",
            "addMemberTailActions(row, m);",
            "addEditButton(row, m);",
            "card.addView(row);",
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
        fail("GmMemberPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyCallsTheParts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addMemberActions must stay tiny (was 60 lines): " + b.size(), b.size() <= 8);
        assertEquals("member actions statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsButtons() {
        String all = bodyText(SIG);
        assertFalse("main must not create buttons", all.contains("ghostButton("));
        assertFalse("main must not touch the database", all.contains("setGmMemberActive"));
        assertFalse("main must not create views", all.contains("new TextView("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ROW, SIG_TOGGLE, SIG_THINK, SIG_TAIL, SIG_EDIT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void actionRowKeepsAlignment() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("row.setGravity(8388613);"));
        assertTrue(b.contains("LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);"));
        assertTrue(b.contains("rlp.setMargins(0, this.dp(10), 0, 0);"));
        assertTrue(b.contains("row.setLayoutParams(rlp);"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void toggleKeepsPersistAndPaint() {
        String b = bodyText(SIG_TOGGLE);
        assertTrue(b.contains("boolean[] isActive = new boolean[]{m.active};"));
        assertTrue(b.contains("? GmMemberText.pauseDiscussion() : GmMemberText.joinDiscussion());"));
        assertTrue(b.contains("paintToggle[0] = () -> {"));
        assertTrue(b.contains("toggle.setBackgroundResource(drawable.btn_primary);"));
        assertTrue(b.contains("toggle.setTextColor(this.col(color.onAccent));"));
        assertTrue(b.contains("toggle.setBackgroundResource(drawable.btn_ghost);"));
        assertTrue(b.contains("this.db.setGmMemberActive(m.id, isActive[0]);"));
        assertTrue(b.contains("m.active = isActive[0];"));
        assertTrue(b.contains("row.addView(toggle);"));
    }

    @Test
    public void thinkButtonKeepsPicker() {
        String b = bodyText(SIG_THINK);
        assertTrue(b.contains("Button thinkBtn = this.ghostButton(GmMemberText.thinkButton(ReasoningNegotiator.levelName(m.thinkLevel)));"));
        assertTrue(b.contains("this.showStyledThinkPicker(thinkBtn, m.thinkLevel, (chosen) -> {"));
        assertTrue(b.contains("this.db.updateGmMember(m);"));
        assertTrue(b.contains("tklp.setMarginStart(this.dp(8));"));
        assertTrue(b.contains("row.addView(thinkBtn, tklp);"));
    }

    @Test
    public void tailKeepsBuiltinAndDelete() {
        String b = bodyText(SIG_TAIL);
        assertTrue(b.contains("if (m.isDefault) {"));
        assertTrue(b.contains("builtin.setText(GmMemberText.builtinLabel());"));
        assertTrue(b.contains("builtin.setPadding(this.dp(10), this.dp(6), this.dp(6), this.dp(6));"));
        assertTrue(b.contains("Button del = this.ghostButton(GmShellText.deleteLabel());"));
        assertTrue(b.contains("del.setOnClickListener((v) -> this.confirmDeleteMember(m));"));
    }

    @Test
    public void editButtonKeepsPrimaryStyle() {
        String b = bodyText(SIG_EDIT);
        assertTrue(b.contains("Button edit = this.primaryButton(GmShellText.editLabel(), this.col(color.onAccent));"));
        assertTrue(b.contains("elp.setMarginStart(this.dp(8));"));
        assertTrue(b.contains("edit.setOnClickListener((v) -> this.showMemberEditor(m));"));
        assertTrue(b.contains("row.addView(edit, elp);"));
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
        fail("GmMemberPanel.java not found");
    }
}