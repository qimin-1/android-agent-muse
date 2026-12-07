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
 * 锁住 r627 对 AssistantPanel 的七向拆分：消息气泡、主助手弹窗/卡片网格、输入条、思考档位条、
 * 工具授权、对话操作、贴底监听各成一类；面板只保留流程编排与 Host 适配器工厂。
 */
public class AssistantPanelSplitStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/AssistantPanel.java";

    private static final String[] PARTS = {
            "AsstMsg", "AsstMsgView", "AsstHubPanel", "AsstInputBar",
            "AsstThinkBar", "AsstToolGrants", "AsstConversationOps", "AsstScrollWatcher",
    };

    private static List<String> lines(String rel) {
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

    @Test
    public void panelStaysUnderTheLineLimit() {
        int n = lines(PANEL).size();
        assertTrue("AssistantPanel is " + n + " lines", n <= 1000);
    }

    @Test
    public void everyPartFileExists() {
        for (String name : PARTS) {
            List<String> src = lines("src/main/java/com/linyuan/app/" + name + ".java");
            assertTrue(name + " is a shell", src.size() > 5);
        }
    }

    @Test
    public void panelOnlyKeepsThinDelegates() {
        String all = String.join("\n", lines(PANEL))
                + "\n" + String.join("\n", lines("src/main/java/com/linyuan/app/AsstPanelWiring.java"))
                + "\n" + String.join("\n", lines("src/main/java/com/linyuan/app/AsstPanelChrome.java"));
        for (String delegate : new String[]{
                "msgView.render(msgContainer, msgs, streamingMsg, this::scrollToBottom);",
                "return inputBarUi.addTo(root);",
                "thinkBtn = thinkBarUi.addTo(root);",
                "hub.showHub();",
                "hub.buildAgentGrid(grid, refresh);",
                "convOps.showEditAndResend(target);",
                "convOps.showHistory();",
                "convOps.pickAttachment(kind);",
                "return AsstToolGrants.mainGranted(act);",
        }) {
            assertTrue("missing delegate: " + delegate, all.contains(delegate));
        }
        // 搬走的实现不许回流
        for (String gone : new String[]{"buildMsgBubble", "addMsgSections", "attachTimerUnseenDot",
                "buildAsstHubShell", "createScrollDownButton", "buildAsstSendButton",
                "AsstHistoryDialog.Host", "grantableNames(false)"}) {
            assertFalse(gone + " must not be back in the panel", all.contains(gone));
        }
    }

    @Test
    public void hostFactoriesStayShort() {
        List<String> src = lines(PANEL);
        String[] names = {"makeHubHost", "makeMsgViewHost", "makeInputBarHost", "makeThinkBarHost",
                "makeConvOpsHost"};
        for (String name : names) {
            int at = -1;
            for (int i = 0; i < src.size(); i++) {
                if (src.get(i).contains(name + "() {")) at = i;
            }
            assertTrue(name + " not found", at >= 0);
            int depth = 0;
            int end = at;
            for (int i = at; i < src.size(); i++) {
                depth += count(src.get(i), '{') - count(src.get(i), '}');
                if (depth == 0) { end = i; break; }
            }
            int n = end - at + 1;
            assertTrue(name + " is " + n + " lines", n <= 35);
        }
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }
}