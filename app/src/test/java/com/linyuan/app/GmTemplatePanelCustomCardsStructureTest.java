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
 * 锁住第 308 轮对 GmTemplatePanel.addCustomTemplateCards 的拆分：原来 60 行里「小标题 + 每张自定义模板卡
 * （底、标题、角色数副标题、删除按钮行、整卡点击建群、外边距）」全挤在一起，现在标题与单卡各成一个方法。
 *
 * <p>自定义模板卡契约：卡片底用 surfaceInput + 圆角 dp(12) + dp(1) 描边；标题优先用保存时的 avatar，空则回退；
 * 副标题数 membersJson 里的角色个数；删除按钮走二次确认，删完关弹窗重开模板选择；点卡片其余区域直接关弹窗建群。
 */
public class GmTemplatePanelCustomCardsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmTemplatePanel.java";

    private static final String SIG = "   private void addCustomTemplateCards(LinearLayout list, Dialog dlg) {";

    private static final String SIG_HEAD = "   private void addCustomTemplateHeader(LinearLayout list) {";

    private static final String SIG_CARD =
            "   private void addCustomTemplateCard(LinearLayout list, AppDatabase.GmCustomTemplate ct, Dialog dlg) {";

    private static final String[] MAIN = {
            "java.util.List<AppDatabase.GmCustomTemplate> customTpls = this.db.listCustomTemplates();",
            "if (!customTpls.isEmpty()) {",
            "addCustomTemplateHeader(list);",
            "for (AppDatabase.GmCustomTemplate ct : customTpls) {",
            "addCustomTemplateCard(list, ct, dlg);",
            "}",
            "}",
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
        fail("GmTemplatePanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyLoopsTheCards() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addCustomTemplateCards must stay small (was 60 lines): " + b.size(), b.size() <= 12);
        assertEquals("custom template statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_HEAD, SIG_CARD}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void headerKeepsSectionStyle() {
        String b = bodyText(SIG_HEAD);
        assertTrue(b.contains("ch.setText(GmTemplateText.customHeader());"));
        assertTrue(b.contains("ch.setTextColor(this.col(color.muted));"));
        assertTrue(b.contains("ch.setTextSize(11.0F);"));
        assertTrue(b.contains("ch.setPadding(0, this.dp(8), 0, this.dp(4));"));
        assertTrue(b.contains("list.addView(ch);"));
    }

    @Test
    public void cardKeepsFrameAndTitle() {
        String b = bodyText(SIG_CARD);
        assertTrue(b.contains("crBg.setColor(this.col(color.surfaceInput));"));
        assertTrue(b.contains("crBg.setCornerRadius((float)this.dp(12));"));
        assertTrue(b.contains("crBg.setStroke(this.dp(1), this.col(color.border));"));
        assertTrue(b.contains("crow.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));"));
        assertTrue(b.contains("ct.avatar == null || ct.avatar.isEmpty()"));
        assertTrue(b.contains("ct1.setTypeface((Typeface)null, 1);"));
        assertTrue(b.contains("crow.addView(ct1);"));
    }

    @Test
    public void cardKeepsMemberCountAndDeleteFlow() {
        String b = bodyText(SIG_CARD);
        assertTrue(b.contains("int cnt = 0;"));
        assertTrue(b.contains("new org.json.JSONArray(ct.membersJson == null ? \"[]\" : ct.membersJson).length()"));
        assertTrue(b.contains("GmTemplateText.customSubtitle(cnt)"));
        assertTrue(b.contains("ops.setGravity(8388613);"));
        assertTrue(b.contains("opLp.setMargins(0, this.dp(8), 0, 0);"));
        assertTrue(b.contains("Button del = this.ghostButton(GmTemplateText.deleteButton());"));
        assertTrue(b.contains("StyledDialog.confirm(this.activity, GmTemplateText.deleteTitle(),"));
        assertTrue(b.contains("this.db.deleteCustomTemplate(ct.id);"));
        assertTrue(b.contains("this.showTemplatePicker();"));
        assertTrue(b.contains("this.h.createRoomFromCustomTemplate(ct);"));
        assertTrue(b.contains("crlp.setMargins(0, 0, 0, this.dp(8));"));
        assertTrue(b.contains("list.addView(crow, crlp);"));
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
        fail("GmTemplatePanel.java not found");
    }
}