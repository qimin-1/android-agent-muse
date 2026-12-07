package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 339 轮把整个电脑端（DSH）控制面从 MainActivity 搬进 dsh/DshControl：状态弹窗、控制面板、
 * 插件/设置清单、任务卡、审批弹窗、广播接收器与深链处理。
 *
 * <p>契约：三种广播（任务/审批/状态）必须在 registerDshReceiver 里一次注册；审批只回两种决定
 *（allowed-once / rejected）；控制面板与审批弹窗都是 0.92 宽，清单限高 430、审批参数 220、
 * 任务结果 360；插件名单最多 18 条；RPC 通道、任务投递与工具入口仍留在 Activity（经 Host 注入）。
 */
public class DshControlStructureTest {

    private static final String ACT_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String CTRL_REL = "src/main/java/com/linyuan/app/dsh/DshControl.java";
    private static final String DSH_REL = "src/main/java/com/linyuan/app/DshBridge.java";
    private static final String LIFE_REL = "src/main/java/com/linyuan/app/MainLifecycle.java";

    private static final String[] SIGS = {
            "    public void onDshEntry() {",
            "    public String dshStateLabel(String state) {",
            "    private void showDshStatusDialog() {",
            "    private String buildDshStatusSummary(DshClient c) {",
            "    private void bindDshStatusButtons(final android.app.Dialog dlg, final DshClient c, Button remote,",
            "    private static String shortSession(String sid) {",
            "    private void showDshControlDialog() {",
            "    public void refreshDshControlStatus() {",
            "    private void loadDshControlStatus(TextView body) {",
            "    private void showDshInventoryDialog() {",
            "    private TextView showDshInventoryShell() {",
            "    private String buildDshPluginSummary(boolean ok, JSONObject result, String error) {",
            "    private String buildDshSettingsSummary(CharSequence current, boolean ok, JSONObject result,",
            "    public void addDshTaskCard(LinearLayout container, AppDatabase.MessageItem item) {",
            "    private Button smallGhost(String text) {",
            "    private static String dshTaskStatusLabel(String status) {",
            "    private void showDshTaskDetailDialog(AppDatabase.DshTask t) {",
            "    private void showDshApprovalDialog(String raw) {",
            "    private void bindDshApprovalActions(final android.app.Dialog dlg, final String approvalId,",
            "    private void addDshApprovalArgsBlock(LinearLayout card, String args) {",
            "    private void answerDshApproval(String approvalId, String decision) {",
            "    public void registerDshReceiver() {",
            "    public void unregisterDshReceiver() {",
            "    public void handleDshIntent(Intent intent) {",
    };

    private static List<String> cacheAct;

    private static List<String> cacheCtrl;

    private static synchronized List<String> actLines() {
        if (cacheAct == null) cacheAct = readLines(ACT_REL);
        if (cacheAct != null) {
            cacheAct.addAll(readLines(DSH_REL));
            cacheAct.addAll(readLines(LIFE_REL));
        }
        return cacheAct;
    }

    private static synchronized List<String> ctrlLines() {
        if (cacheCtrl == null) cacheCtrl = readLines(CTRL_REL);
        return cacheCtrl;
    }

    private static List<String> readLines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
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
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static int at(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(sig)) {
                if (hit >= 0) fail("duplicate: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int decl = at(lines, sig);
        int open = decl;
        while (open < lines.size() && !lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return String.join("\n", lines.subList(open + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void mainActivityDelegatesAndKeepsOnlyPlumbing() {
        String all = String.join("\n", actLines());
        assertTrue(all.contains("dshControl().onDshEntry()"));
        assertTrue(all.contains("dshControl().registerDshReceiver();"));
        assertTrue(all.contains("dshControl().unregisterDshReceiver();"));
        assertTrue(all.contains("dshControl().handleDshIntent("));
        assertTrue(all.contains("dshControl().addDshTaskCard("));
        assertTrue(all.contains("dshControl().refreshDshControlStatus()"));
        assertTrue(all.contains("dshControl().dshStateLabel("));
        assertTrue(all.contains("private DshControl.Host dshControlHost() {"));
        assertTrue(all.contains("import com.linyuan.app.dsh.DshControl;"));
        for (String keep : new String[]{"private void dshRpc(String op, JSONObject args, DshClient.RpcCallback cb) {",
                "private JSONObject dshRpcSync(String op, JSONObject args) throws Exception {",
                "private String sendDshTaskInternal(String title, String prompt) {",
                "DshToolHandler.Host dshTools() {"}) {
            assertTrue("plumbing must stay: " + keep, all.contains(keep));
        }
        for (String gone : new String[]{"private void onDshEntry()", "private String dshStateLabel(",
                "private void showDshStatusDialog()", "private void showDshControlDialog()",
                "private void showDshApprovalDialog(", "private void registerDshReceiver()",
                "private void unregisterDshReceiver()", "private void handleDshIntent(",
                "private Button smallGhost(", "private BroadcastReceiver dshReceiver;",
                "private android.app.Dialog dshApprovalDialog;", "private TextView dshControlStatusView;"}) {
            assertFalse(gone, all.contains(gone));
        }
    }

    @Test
    public void controlKeepsDeclarationOrder() {
        List<String> c = ctrlLines();
        int prev = -1;
        for (String sig : SIGS) {
            int x = at(c, sig);
            assertTrue("order changed at: " + sig.trim(), x > prev);
            prev = x;
        }
        assertTrue(String.join("\n", c).contains("public final class DshControl {"));
        assertTrue(String.join("\n", c).contains("public DshControl(Host host) {"));
    }

    @Test
    public void hostCoversEverythingTheSurfaceNeeds() {
        String all = String.join("\n", ctrlLines());
        assertTrue(all.contains("public interface Host {"));
        for (String sig : new String[]{"Activity activity();", "Context context();", "int dp(int value);",
                "int col(int colorRes);", "void toast(String message);", "AppDatabase db();",
                "long conversationId();", "String jsonText(JSONObject obj, String key);",
                "void dshRpc(String op, JSONObject args, DshClient.RpcCallback callback);",
                "String sendTask(String title, String prompt);",
                "void refreshChat(long conversationId, long focusMessageId);",
                "String formatMessageTime(long time);", "void startPairing();",
                "void switchConversation(long conversationId);", "void scrollToBottom();",
                "void scrollToMessage(long messageId);", "void postDelayed(Runnable task, long delayMs);"}) {
            assertTrue("Host missing " + sig, all.contains(sig));
        }
        assertTrue(all.contains("private final Host host;"));
        assertFalse(all.contains("extends Activity"));
        assertFalse(all.contains("runOnUiThread("));
    }

    @Test
    public void receiverRegistersThreeActionsAndFocusesTerminalRows() {
        String b = body(ctrlLines(), "    public void registerDshReceiver() {");
        assertTrue(b.contains("if (dshReceiverRegistered) return;"));
        assertTrue(b.contains("if (DshClient.ACTION_TASK.equals(intent.getAction())) {"));
        assertTrue(b.contains("if (conv != host.conversationId()) return;"));
        assertTrue(b.contains("boolean terminal = \"done\".equals(status) || \"error\".equals(status) || \"cancelled\".equals(status);"));
        assertTrue(b.contains("host.refreshChat(conv, terminal ? mid : 0);"));
        assertTrue(b.contains("if (DshClient.ACTION_APPROVAL.equals(intent.getAction())) {"));
        assertTrue(b.contains("showDshApprovalDialog(raw);"));
        assertTrue(b.contains("if (DshClient.ACTION_STATE.equals(intent.getAction())) {"));
        assertTrue(b.contains("if (\"revoked\".equals(state)) {"));
        assertTrue(b.contains("f.addAction(DshClient.ACTION_TASK);"));
        assertTrue(b.contains("f.addAction(DshClient.ACTION_APPROVAL);"));
        assertTrue(b.contains("f.addAction(DshClient.ACTION_STATE);"));
        assertTrue(b.contains("host.context().registerReceiver(dshReceiver, f, Context.RECEIVER_NOT_EXPORTED);"));
        assertTrue(b.contains("host.context().registerReceiver(dshReceiver, f);"));
        assertEquals("one receiver, one flag", 1, countOccurrences(b, "dshReceiverRegistered = true;"));
    }

    @Test
    public void approvalKeepsTwoDecisionsAndCapsArgumentBlock() {
        String show = body(ctrlLines(), "    private void showDshApprovalDialog(String raw) {");
        assertTrue(show.contains("if (dshApprovalDialog != null && dshApprovalDialog.isShowing() && id.equals(dshApprovalDialogId)) return;"));
        assertTrue(show.contains("card.addView(StyledDialog.title(host.activity(), DshControlText.approvalTitle()));"));
        assertTrue(show.contains("card.addView(StyledDialog.body(host.activity(), DshControlText.approvalBody(tool, reason)));"));
        assertTrue(show.contains("if (!args.isEmpty()) addDshApprovalArgsBlock(card, args);"));
        assertTrue(show.contains("android.app.Dialog dlg = StyledDialog.show(host.activity(), card, 0.92f);"));
        String answer = body(ctrlLines(), "    private void answerDshApproval(String approvalId, String decision) {");
        assertTrue(answer.contains("if (!c.isConnected()) {"));
        assertTrue(answer.contains("DshCompanionService.start(host.context());"));
        assertTrue(answer.contains("if (!c.answerApproval(approvalId, decision)) {"));
        assertTrue(answer.contains("DshNotifier.cancelApproval(host.context(), approvalId);"));
        assertTrue(answer.contains("host.toast(DshControlText.approvalAnswer(decision));"));
        String args = body(ctrlLines(), "    private void addDshApprovalArgsBlock(LinearLayout card, String args) {");
        assertTrue(args.contains("args.length() > 3000 ? args.substring(0, 3000) + DshControlText.ellipsis() : args"));
        assertTrue(args.contains("scroll.setMaxHeightPx(host.dp(220));"));
    }

    @Test
    public void controlAndInventoryKeepSizesAndCaps() {
        String ctl = body(ctrlLines(), "    private void showDshControlDialog() {");
        assertTrue(ctl.contains("StyledDialog.show(host.activity(), card, 0.92f);"));
        assertTrue(ctl.contains("new DshPickers(pickersHost()).showDshModelPicker()"));
        assertTrue(ctl.contains("new DshPickers(pickersHost()).showDshPresetPicker()"));
        assertTrue(ctl.contains("inventoryBtn.setOnClickListener(v -> showDshInventoryDialog());"));
        String shell = body(ctrlLines(), "    private TextView showDshInventoryShell() {");
        assertTrue(shell.contains("scroll.setMaxHeightPx(host.dp(430));"));
        String plugin = body(ctrlLines(), "    private String buildDshPluginSummary(boolean ok, JSONObject result, String error) {");
        assertTrue(plugin.contains("for (int i = 0; i < plugins.length() && shown < 18; i++) {"));
        assertTrue(plugin.contains("if (p == null || !p.optBoolean(\"enabled\", false)) continue;"));
        String settings = body(ctrlLines(), "    private String buildDshSettingsSummary(CharSequence current, boolean ok, JSONObject result,");
        assertTrue(settings.contains("sb2.append(DshControlText.settingsFooter());"));
        assertTrue(settings.contains("sb2.append(\"\\n\\n\");"));
    }

    @Test
    public void statusAndTaskPanelsKeepTheirCopy() {
        String status = body(ctrlLines(), "    private void showDshStatusDialog() {");
        assertTrue(status.contains("Button remote = StyledDialog.primaryBtn(host.activity(), DshControlText.settingsButton());"));
        assertTrue(status.contains("StyledDialog.show(host.activity(), card, 0.9f)"));
        assertTrue(status.contains("bindDshStatusButtons(dlg, c, remote, reconnect, repair, unpair, close);"));
        String summary = body(ctrlLines(), "    private String buildDshStatusSummary(DshClient c) {");
        assertTrue(summary.contains("DshStore.serverName(host.context())"));
        assertTrue(summary.contains("host.db().getDshBinding(host.conversationId())"));
        assertTrue(summary.contains("sb.append(DshControlText.convUnbound());"));
        assertTrue(summary.contains("sb.append(DshControlText.statusFooter());"));
        String detail = body(ctrlLines(), "    private void showDshTaskDetailDialog(AppDatabase.DshTask t) {");
        assertTrue(detail.contains("scroll.setMaxHeightPx(host.dp(360));"));
        assertTrue(detail.contains("MarkdownRenderer.render(body.trim(), host.col(R.color.text),"));
        String labels = body(ctrlLines(), "    private static String dshTaskStatusLabel(String status) {");
        assertTrue(labels.contains("return DshControlText.taskStatusLabel(status);"));
    }

    @Test
    public void noActivityReceiverSurvivesTheMove() {
        String all = String.join("\n", ctrlLines());
        assertFalse(all.contains("MainActivity.this"));
        assertFalse(all.contains("extends Activity"));
        assertTrue(all.contains("host.activity()"));
        assertTrue(all.contains("host.context()"));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{ACT_REL, CTRL_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }

    private static int countOccurrences(String haystack, String needle) {
        int n = 0;
        int i = 0;
        while ((i = haystack.indexOf(needle, i)) >= 0) {
            n++;
            i += needle.length();
        }
        return n;
    }
}