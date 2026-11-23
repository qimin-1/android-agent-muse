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
 * 锁住第 297 轮对 GmRoomListPanel.showRoomList 的拆分：原来 68 行里同时做「复位顶栏、清内容区、搭三个入口
 * 按钮、搭服务商提示、填列表」。
 *
 * <p>群聊列表页的入口顺序是契约：空白群聊 / 模板 / 基础信息三个等宽按钮，服务商提示默认隐藏，列表为空时显示
 * 「还没有群聊。」，否则是可滚动的房间卡列表（每个房间卡交给 addRoomCard）。
 */
public class GmRoomListPanelShowRoomListStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmRoomListPanel.java";

    private static final String SIG = "   void showRoomList() {";

    private static final String SIG_RESET = "   private void resetRoomListState() {";

    private static final String SIG_PREP = "   private FrameLayout prepareRoomListContent() {";

    private static final String SIG_ROW = "   private void addNewRoomRow(LinearLayout root) {";

    private static final String SIG_HINT = "   private void addProviderHint(LinearLayout root) {";

    private static final String SIG_FILL = "   private void fillRoomList(LinearLayout root, List<AppDatabase.GmRoom> rooms) {";

    private static final String[] MAIN = {
            "resetRoomListState();",
            "FrameLayout content = prepareRoomListContent();",
            "LinearLayout root = new LinearLayout(this.activity);",
            "root.setOrientation(1);",
            "root.setPadding(this.dp(14), 0, this.dp(14), 0);",
            "content.addView(root, new FrameLayout.LayoutParams(-1, -1));",
            "try { com.linyuan.app.ui.MaskedFieldMenu.attachTree(root); } catch (Throwable ignored) { }",
            "addNewRoomRow(root);",
            "addProviderHint(root);",
            "fillRoomList(root, this.db.listGmRooms());",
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
        fail("GmRoomListPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesThePage() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showRoomList must stay small (was 68 lines): " + b.size(), b.size() <= 16);
        assertEquals("room list statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsRowsOrState() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not reset the ticker", all.contains("stopUsageTicker("));
        assertFalse("main must not create entry buttons", all.contains("compactRowButton("));
        assertFalse("main must not fill the list", all.contains("addRoomCard("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_RESET, SIG_PREP, SIG_ROW, SIG_HINT, SIG_FILL}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void resetKeepsTitleAndZeroIds() {
        String b = bodyText(SIG_RESET);
        assertTrue(b.contains("PhoneAwareness.noteInAppStep(this.activity, GmRoomListText.pageStep())"));
        assertTrue(b.contains("this.h.setPage(0);"));
        assertTrue(b.contains("this.h.setCurrentRoomId(0L);"));
        assertTrue(b.contains("this.h.setViewRoomId(0L);"));
        assertTrue(b.contains("this.h.setTitleText(GmRoomListText.pageTitle());"));
        assertTrue(b.contains("this.h.syncTopBarTitle(GmRoomListText.pageTitle());"));
        assertTrue(b.contains("this.h.setHeaderButtons(false);"));
    }

    @Test
    public void rowKeepsThreeEqualButtons() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("GmRoomListText.newRoomButton()"));
        assertTrue(b.contains("this.h.showTemplatePicker()"));
        assertTrue(b.contains("this.h.showBasicInfoManager()"));
        assertTrue(b.contains("newRow.addView(newBtn, new LinearLayout.LayoutParams(0, -2, 1.0F));"));
        assertTrue(b.contains("tl.setMarginStart(this.dp(6));"));
        assertTrue(b.contains("root.addView(newRow, nrLp);"));
    }

    @Test
    public void fillKeepsEmptyStateAndScrollingList() {
        String b = bodyText(SIG_FILL);
        assertTrue(b.contains("if (rooms.isEmpty()) {"));
        assertTrue(b.contains("empty.setText(GmRoomListText.emptyList());"));
        assertTrue(b.contains("empty.setTextSize(13.0F);"));
        assertTrue(b.contains("ScrollView sv = new ScrollView(this.activity);"));
        assertTrue(b.contains("root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1.0F));"));
        assertTrue(b.contains("addRoomCard(list, r);"));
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
        fail("GmRoomListPanel.java not found");
    }
}