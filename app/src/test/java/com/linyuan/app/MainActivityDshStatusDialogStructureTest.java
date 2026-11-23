package com.linyuan.app;

import com.linyuan.app.core.CommonLabels;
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
 * 锁住第 219 轮对 MainActivity.showDshStatusDialog 的拆分：原来 57 行里连做「卡片与标题 → 状态文案
 * （服务器/设备/连接详情/当前对话绑定）→ 五个按钮 → 各自回调」，现在主方法只排版、显示与两处调用。
 *
 * <p>电脑端状态页是排障入口：服务器名空要回落到地址、连接详情只在未连接时追加、当前对话要区分
 * 「没绑定」和「已绑定短会话」、断开并忘记电脑要走确认框并真的停客户端/停服务/清令牌。
 */
public class MainActivityDshStatusDialogStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/dsh/DshControl.java";

    private static final String SIG = "    private void showDshStatusDialog() {";

    private static final String SIG_SUMMARY = "    private String buildDshStatusSummary(DshClient c) {";

    private static final String SIG_BUTTONS =
            "    private void bindDshStatusButtons(final android.app.Dialog dlg, final DshClient c, Button remote,";

    private static final String[] MAIN = {
            "DshClient c = DshClient.get(this);",
            "LinearLayout card = StyledDialog.card(this);",
            "card.addView(StyledDialog.title(this, DshControlText.statusTitle()));",
            "card.addView(StyledDialog.body(this, buildDshStatusSummary(c)));",
            "Button remote = StyledDialog.primaryBtn(this, DshControlText.settingsButton());",
            "Button reconnect = StyledDialog.ghostBtn(this, DshControlText.reconnectButton());",
            "Button repair = StyledDialog.ghostBtn(this, DshControlText.repairButton());",
            "Button unpair = StyledDialog.dangerBtn(this, DshControlText.unpairLabel());",
            "Button close = StyledDialog.ghostBtn(this, CommonLabels.close());",
            "card.addView(StyledDialog.buttonRows(this, remote, reconnect, repair, unpair, close));",
            "android.app.Dialog dlg = StyledDialog.show(this, card, 0.9f);",
            "bindDshStatusButtons(dlg, c, remote, reconnect, repair, unpair, close);",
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
        fail("DshControl.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
        try {
            String text = DshSourceView.denorm(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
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
    public void mainOnlyBuildsCardAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showDshStatusDialog must stay small (was 57 lines): " + b.size(), b.size() <= 16);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsSummaryOrListeners() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the summary", all.contains("new StringBuilder()"));
        assertFalse("main must not wire listeners", all.contains("setOnClickListener("));
        assertFalse("main must not know the unpair copy", all.contains("断开并忘记电脑\","));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int main = signatureAt(lines, SIG);
        int summary = signatureAt(lines, SIG_SUMMARY);
        int buttons = signatureAt(lines, SIG_BUTTONS);
        assertTrue("summary must follow the main method", summary > main);
        assertTrue("buttons must follow the summary", buttons > summary);
    }

    @Test
    public void summaryKeepsServerDeviceAndBindingBranches() {
        String b = bodyText(SIG_SUMMARY);
        assertTrue(b.contains("DshStore.serverName(this)"));
        assertTrue(b.contains("sb.append(DshControlText.serverHead()).append(DshControlText.serverLine("));
        assertTrue(b.contains("sb.append(DshControlText.deviceHead()).append(DshStore.deviceName(this));"));
        assertTrue(b.contains("sb.append(DshControlText.connectionHead()).append(dshStateLabel(c.state()));"));
        assertTrue(b.contains("&& !\"connected\".equals(c.state())"));
        assertTrue(b.contains("AppDatabase.DshBinding b = db.getDshBinding(currentConversationId);"));
        assertTrue(b.contains("sb.append(DshControlText.convUnbound());"));
        assertTrue(b.contains("sb.append(DshControlText.convBound(shortSession(b.sessionId)));"));
        assertTrue(b.contains("sb.append(DshControlText.statusFooter());"));
        assertTrue(b.contains("return sb.toString();"));
    }

    @Test
    public void buttonsKeepAllFiveActions() {
        String b = bodyText(SIG_BUTTONS);
        assertTrue(b.contains("if (dshControlDialog != null && dshControlDialog.isShowing()) return;"));
        assertTrue(b.contains("showDshControlDialog();"));
        assertTrue(b.contains("DshCompanionService.start(this);"));
        assertTrue(b.contains("c.reconnectNow();"));
        assertTrue(b.contains("toast(DshControlText.reconnecting());"));
        assertTrue(b.contains("startActivity(new Intent(this, DshPairActivity.class));"));
        assertTrue(b.contains("StyledDialog.confirm(this, DshControlText.unpairLabel(),"));
        assertTrue(b.contains("DshClient.get(this).stop();"));
        assertTrue(b.contains("DshCompanionService.stop(this);"));
        assertTrue(b.contains("DshStore.clearPairing(this);"));
        assertTrue(b.contains("toast(DshControlText.unpairedToast());"));
        assertTrue(b.contains("close.setOnClickListener(v -> dlg.dismiss());"));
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
                    if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used", crlf, lf);
                    else assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("DshControl.java not found");
    }
}