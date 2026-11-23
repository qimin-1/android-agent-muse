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
 * 锁住第 293 轮对 GmRoomCreatePanel.promptDuplicateRoom 的拆分：原来 67 行里同时做「建输入框、搭说明卡片、
 * 拼底部按钮、挂两个点击」，现在主方法只做「取名 → 四步搭对话框 → 挂点击 → show」。
 *
 * <p>这是「复制群聊」的唯一入口：输入框预填「原名-副本」并把光标放到末尾；卡片必须说明会复制角色与房间设置、
 * 不会复制聊天记录；取消只关窗；复制走 duplicateGmRoom，成功后回列表并 toast 角色数，失败 toast「复制失败」。
 */
public class GmRoomCreatePanelDuplicateStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmRoomCreatePanel.java";

    private static final String SIG = "      void promptDuplicateRoom(AppDatabase.GmRoom src) {";

    private static final String SIG_INPUT = "      private EditText duplicateInput(String baseTitle) {";

    private static final String SIG_BOX = "      private LinearLayout duplicateBox(EditText input) {";

    private static final String SIG_BUTTONS = "      private Button[] duplicateButtons(LinearLayout box) {";

    private static final String SIG_WIRE =
            "      private void wireDuplicateDialog(Dialog dlg, EditText input, Button cancel, Button ok,";

    private static final String[] MAIN = {
            "String baseTitle = src.title != null && !src.title.isEmpty() ? src.title : GmRoomCreateText.defaultRoomName();",
            "EditText input = duplicateInput(baseTitle);",
            "LinearLayout box = duplicateBox(input);",
            "Button[] buttons = duplicateButtons(box);",
            "Dialog dlg = this.h.showDialogWide(box);",
            "wireDuplicateDialog(dlg, input, buttons[0], buttons[1], src, baseTitle);",
            "dlg.show();",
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
        fail("GmRoomCreatePanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesTheDialog() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("promptDuplicateRoom must stay small (was 67 lines): " + b.size(), b.size() <= 10);
        assertEquals("duplicate dialog statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not create widgets", all.contains("new EditText("));
        assertFalse("main must not style widgets", all.contains("setTextColor("));
        assertFalse("main must not wire clicks", all.contains("setOnClickListener("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_INPUT, SIG_BOX, SIG_BUTTONS, SIG_WIRE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void inputKeepsPrefillAndCursor() {
        String b = bodyText(SIG_INPUT);
        assertTrue(b.contains("input.setText(GmRoomCreateText.copyName(baseTitle));"));
        assertTrue(b.contains("input.setSelection(input.getText().length());"));
        assertTrue(b.contains("input.setBackgroundResource(drawable.bg_edit);"));
        assertTrue(b.contains("input.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));"));
        assertTrue(b.contains("input.setTextColor(this.col(color.text));"));
        assertTrue(b.contains("input.setHintTextColor(this.col(color.muted));"));
        assertTrue(b.contains("return input;"));
    }

    @Test
    public void boxKeepsCopyNoticeAndStyle() {
        String b = bodyText(SIG_BOX);
        assertTrue(b.contains("bg.setColor(this.col(color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius((float)this.dp(20));"));
        assertTrue(b.contains("bg.setStroke(this.dp(1), this.col(color.border));"));
        assertTrue(b.contains("h.setText(GmRoomCreateText.duplicateTitle());"));
        assertTrue(b.contains("tip.setText(GmRoomCreateText.duplicateTip());"));
        assertFalse(b.contains("会复制：全部角色"));
        assertTrue(b.contains("lbl.setText(GmRoomCreateText.duplicateNameLabel());"));
        assertTrue(b.contains("box.addView(input, new LinearLayout.LayoutParams(-1, -2));"));
        assertTrue(b.contains("return box;"));
    }

    @Test
    public void buttonsKeepLabelsAndRightAlign() {
        String b = bodyText(SIG_BUTTONS);
        assertTrue(b.contains("row.setGravity(8388613);"));
        assertTrue(b.contains("Button cancel = this.ghostButton(GmShellText.cancelLabel());"));
        assertTrue(b.contains("Button ok = this.primaryButton(GmRoomCreateText.duplicateButton(), this.col(color.onAccent));"));
        assertTrue(b.contains("olp.setMarginStart(this.dp(8));"));
        assertTrue(b.contains("box.addView(row);"));
        assertTrue(b.contains("return new Button[]{cancel, ok};"));
    }

    @Test
    public void wireKeepsFallbackAndRefresh() {
        String b = bodyText(SIG_WIRE);
        assertTrue(b.contains("cancel.setOnClickListener((v) -> dlg.dismiss());"));
        assertTrue(b.contains("String nm = input.getText().toString().trim();"));
        assertTrue(b.contains("nm = GmRoomCreateText.copyName(baseTitle);"));
        assertTrue(b.contains("long newId = this.h.db().duplicateGmRoom(src.id, nm);"));
        assertTrue(b.contains("dlg.dismiss();"));
        assertTrue(b.contains("this.h.showRoomList();"));
        assertTrue(b.contains("this.h.showToast(GmRoomCreateText.duplicateFailed());"));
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
        fail("GmRoomCreatePanel.java not found");
    }
}