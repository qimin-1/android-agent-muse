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
 * 锁住第 312 轮对 GmRoomPagePanel.addRoomTools 的拆分：原来 61 行把「工具行底、上传/拍照、全屏编辑、确认按钮
 * 接线、弹性空白、开始/导出两个按钮的样式」全堆在一起，现在按部件拆成五个方法，主方法只负责编排。
 *
 * <p>工具行契约：图标按钮统一 dp(34)×dp(30)，上传与拍照都通过 attachListener 转发（无监听则忽略）；全屏编辑
 * 按钮默认隐藏（可见性 8），点击开全屏编辑器；确认按钮存在才隐藏并接 showConfirmList，且回填给 manager；
 * 中间用 1 权重空白把开始/导出顶到右侧，两者 dp(30) 高、12 号字、最小尺寸清零。
 */
public class GmRoomPagePanelToolsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmRoomPagePanel.java";

    private static final String SIG =
            "   private TextView addRoomTools(LinearLayout inputWrap, EditText input, Button startBtn, Button exportBtn) {";

    private static final String SIG_ATTACH = "   private void addAttachButtons(LinearLayout toolsRow, int toolW, int toolH, LinearLayout inputWrap,";

    private static final String SIG_EXPAND = "   private TextView addExpandButton(LinearLayout toolsRow, int toolW, int toolH, EditText input) {";

    private static final String SIG_CONFIRM = "   private void wireConfirmButton() {";

    private static final String SIG_START = "   private void styleStartButton(Button startBtn, LinearLayout toolsRow) {";

    private static final String SIG_EXPORT = "   private void styleExportButton(Button exportBtn, LinearLayout toolsRow) {";

    private static final String[] MAIN = {
            "LinearLayout toolsRow = new LinearLayout(this.activity);",
            "toolsRow.setOrientation(0);",
            "toolsRow.setGravity(16);",
            "toolsRow.setBaselineAligned(false);",
            "toolsRow.setPadding(this.dp(2), 0, this.dp(2), this.dp(2));",
            "int toolW = this.dp(34);",
            "int toolH = this.dp(30);",
            "addAttachButtons(toolsRow, toolW, toolH, inputWrap, input);",
            "final TextView expandBtn = addExpandButton(toolsRow, toolW, toolH, input);",
            "wireConfirmButton();",
            "toolsRow.addView(new View(this.activity), new LinearLayout.LayoutParams(0, 1, 1.0F));",
            "styleStartButton(startBtn, toolsRow);",
            "styleExportButton(exportBtn, toolsRow);",
            "inputWrap.addView(toolsRow, new LinearLayout.LayoutParams(-1, -2));",
            "return expandBtn;",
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
        fail("GmRoomPagePanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesTheRow() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addRoomTools must stay small (was 61 lines): " + b.size(), b.size() <= 25);
        assertEquals("tools row statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesButtons() {
        String all = bodyText(SIG);
        assertFalse("main must not style buttons", all.contains("setMinWidth("));
        assertFalse("main must not build icons", all.contains("bareIcon("));
        assertFalse("main must not wire attach listeners", all.contains("attachListener()"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ATTACH, SIG_EXPAND, SIG_CONFIRM, SIG_START, SIG_EXPORT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void attachButtonsKeepListeners() {
        String b = bodyText(SIG_ATTACH);
        assertTrue(b.contains("TextView docBtn = this.bareIcon(\"\\ud83d\\udcce\", GmRoomPagePanelText.attachDoc());"));
        assertTrue(b.contains("GroupChatManager.AttachListener l = this.h.attachListener();"));
        assertTrue(b.contains("if (l != null) l.onPickDoc(inputWrap, input);"));
        assertTrue(b.contains("TextView imgBtn = this.bareIcon(\"\\ud83d\\udcf7\", GmRoomPagePanelText.attachImage());"));
        assertTrue(b.contains("if (l != null) l.onPickImage(inputWrap, input);"));
        assertTrue(b.contains("toolsRow.addView(imgBtn, new LinearLayout.LayoutParams(toolW, toolH));"));
    }

    @Test
    public void expandButtonKeepsHiddenState() {
        String b = bodyText(SIG_EXPAND);
        assertTrue(b.contains("final TextView expandBtn = this.bareIcon(\"\\u2922\", GmRoomPagePanelText.expand());"));
        assertTrue(b.contains("expandBtn.setTextSize(16.0F);"));
        assertTrue(b.contains("expandBtn.setContentDescription(GmRoomPagePanelText.expand());"));
        assertTrue(b.contains("expandBtn.setVisibility(8);"));
        assertTrue(b.contains("expandBtn.setOnClickListener((v) -> this.h.showFullScreenEditor(input));"));
        assertTrue(b.contains("return expandBtn;"));
    }

    @Test
    public void confirmButtonKeepsWiring() {
        String b = bodyText(SIG_CONFIRM);
        assertTrue(b.contains("Button confirmButton = (Button) this.activity.findViewById(id.gmConfirmButton);"));
        assertTrue(b.contains("if (confirmButton != null) {"));
        assertTrue(b.contains("confirmButton.setVisibility(8);"));
        assertTrue(b.contains("confirmButton.setOnClickListener((v) -> this.h.showConfirmList());"));
        assertTrue(b.contains("this.h.setConfirmButton(confirmButton);"));
    }

    @Test
    public void sendAndExportKeepCompactStyle() {
        String s = bodyText(SIG_START);
        assertTrue(s.contains("LinearLayout.LayoutParams sbl = new LinearLayout.LayoutParams(-2, this.dp(30));"));
        assertTrue(s.contains("sbl.setMarginEnd(this.dp(6));"));
        assertTrue(s.contains("startBtn.setTextSize(12.0F);"));
        assertTrue(s.contains("startBtn.setMaxWidth(this.dp(76));"));
        assertTrue(s.contains("toolsRow.addView(startBtn, sbl);"));
        String e = bodyText(SIG_EXPORT);
        assertTrue(e.contains("LinearLayout.LayoutParams ebl = new LinearLayout.LayoutParams(-2, this.dp(30));"));
        assertTrue(e.contains("exportBtn.setTextSize(12.0F);"));
        assertTrue(e.contains("exportBtn.setMinimumWidth(0);"));
        assertTrue(e.contains("toolsRow.addView(exportBtn, ebl);"));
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
        fail("GmRoomPagePanel.java not found");
    }
}