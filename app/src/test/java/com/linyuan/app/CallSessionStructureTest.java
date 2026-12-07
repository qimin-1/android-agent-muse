package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * 第 347 轮：通话状态机从 MainActivity 外提到 {@code voice/CallSession}。
 *
 * <p>锁住：① 呼叫生命周期与 VAD 五个回调只在 CallSession 里；② Activity 不再持有
 * callActive / callStartTime / vad / vadPaused / pauseCallButton；③ 所有外部判定都走
 * {@code callSession().isActive()}；④ 播放侧的暂停/继续与「播完继续收音」只经 setPlaying /
 * afterPlaybackDone 转发；⑤ 结束通话仍写「本次通话 N」摘要，退出路径 forceStop 不写。
 */
public class CallSessionStructureTest {

    private static final String ACT = "src/main/java/com/linyuan/app/MainActivity.java";
    private static final String SESSION = "src/main/java/com/linyuan/app/voice/CallSession.java";

    private static String act;
    private static String session;

    private static synchronized String read(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String act() {
        if (act == null) act = read(ACT);
        return act;
    }

    private static String session() {
        if (session == null) session = read(SESSION);
        return session;
    }

    private static List<String> lines(String text) {
        List<String> out = new ArrayList<String>();
        for (String line : text.split("\n", -1)) {
            out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
        }
        return out;
    }

    private static int bodyStart(List<String> ls, String sig) {
        int hit = -1;
        for (int i = 0; i < ls.size(); i++) {
            if (ls.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> body(List<String> ls, String sig) {
        int decl = bodyStart(ls, sig);
        int open = decl;
        while (!ls.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < ls.size(); j++) {
            depth += count(ls.get(j), '{') - count(ls.get(j), '}');
            if (depth == 0) return ls.subList(open + 1, j);
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int occurrences(String text, String needle) {
        int n = 0, at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }

    @Test
    public void hostCoversCallPrimitivesAndIsImplemented() {
        Set<String> names = new LinkedHashSet<String>();
        Matcher p = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^;()]*\\)\\s*;")
                .matcher(String.join("\n", body(lines(session()), "    public interface Host {")));
        while (p.find()) names.add(p.group(1));
        assertEquals("Host method set changed: " + names, 42, names.size());
        String adapter = String.join("\n", body(lines(act()), "    private CallSession.Host callSessionHost() {"));
        for (String name : names) {
            assertTrue("Activity must implement Host." + name + "()", adapter.contains(" " + name + "("));
        }
    }

    @Test
    public void activityKeepsOnlyLazyWiring() {
        List<String> ls = lines(act());
        assertEquals("    private CallSession callSession;",
                ls.get(bodyStart(ls, "    private CallSession callSession;")));
        assertTrue(String.join("\n", body(ls, "    CallSession callSession() {"))
                .contains("if (callSession == null) callSession = new CallSession(callSessionHost());"));
        assertTrue("Activity source must contain the one-line pause binding",
                act().contains("callSession().bindPauseButton(findViewById(R.id.pauseCallButton));"));
        assertFalse("按钮监听必须由 CallSession 安装", act().contains("pauseCallButton.setOnClickListener"));
    }

    @Test
    public void activityNoLongerOwnsCallStateOrMachine() {
        String src = act();
        assertFalse("callActive 字段必须已外提", src.contains("private volatile boolean callActive"));
        assertFalse("callStartTime 字段必须已外提", src.contains("private long callStartTime"));
        assertFalse("vad 字段必须已外提", src.contains("private VoiceActivityDetector vad;"));
        assertFalse("pauseCallButton 字段必须已外提", src.contains("private Button pauseCallButton;"));
        assertFalse("vadPaused 字段必须已外提", src.contains("private boolean vadPaused"));
        assertFalse(src.contains("private void toggleCall() {"));
        assertFalse(src.contains("private void startCallListening() {"));
        assertFalse(src.contains("private void handleCallLevel("));
        assertFalse(src.contains("private void handleCallSpeechStart("));
        assertFalse(src.contains("private void handleCallSpeechEnd("));
        assertFalse(src.contains("private void handleCallRejected("));
        assertFalse(src.contains("private void handleCallError("));
        assertFalse(src.contains("private void endCall() {"));
        assertFalse(src.contains("private void togglePauseRecording() {"));
        assertFalse(src.contains("private void setCallInputWaveform("));
        assertFalse("播放侧的三个转发也必须已收进 CallSession",
                src.contains("callAfterPlaybackDone") || src.contains("pauseCallListeningDuringPlayback")
                        || src.contains("resumeCallListeningThreshold"));
    }

    @Test
    public void allCallSitesGoThroughSession() {
        // L-011：navigateBackOneLevel 外提到 UiChromePanel，站点总数不变。
        String src = act() + "\n" + read("src/main/java/com/linyuan/app/UiChromePanel.java") + "\n" + read("src/main/java/com/linyuan/app/ToolDispatchPanel.java") + "\n" + read("src/main/java/com/linyuan/app/MainLifecycle.java");
        assertEquals("生命周期判定必须全部改写（聊天/媒体回合经 Host.callActive 转发）", 12, occurrences(src, "callSession().isActive()"));
        assertEquals("开关通话只有四个入口", 4, occurrences(src, "callSession().toggle()"));
        assertEquals("继续收音两个入口", 2, occurrences(src, "callSession().startListening()"));
        assertEquals("播放暂停/继续各一次", 2, occurrences(src, "callSession().setPlaying("));
        assertEquals(1, occurrences(src, "callSession().afterPlaybackDone()"));
        assertEquals("退出路径只留 forceStop", 1, occurrences(src, "callSession().forceStop()"));
        assertEquals("AutoReply 的通话标志只由适配器转发", 1, occurrences(src, "AutoReply.setCallActive("));
        assertTrue("语音权限通过 Host 查询",
                src.contains("checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED"));
    }

    @Test
    public void sessionOwnsStateAndLifecycleOrder() {
        String src = session();
        assertTrue(src.contains("private volatile boolean active = false;"));
        assertTrue(src.contains("private long startTime = 0;"));
        assertTrue(src.contains("private VoiceActivityDetector vad;"));
        assertTrue(src.contains("private Button pauseButton;"));
        assertTrue(src.contains("private boolean vadPaused = false;"));
        assertTrue("开始通话先置标志再收音",
                src.indexOf("active = true;") < src.indexOf("startListening();"));
        assertTrue("结束通话先清标志", src.indexOf("active = false;") < src.indexOf("host.setAutoReplyCallActive(false);"));
        assertTrue("静音/播放期间仍挡自己的声音", src.contains("vad.setPlaying(playing);"));
        assertTrue("VAD 五个回调齐全", src.contains("public void onLevel(double level)")
                && src.contains("public void onSpeechStart()")
                && src.contains("public void onSpeechEnd(File wavFile, long durationMs)")
                && src.contains("public void onRejected(String reason)")
                && src.contains("public void onError(String message)"));
    }

    @Test
    public void endWritesSummaryButForceStopDoesNot() {
        String end = String.join("\n", body(lines(session()), "    public void end() {"));
        String force = String.join("\n", body(lines(session()), "    public void forceStop() {"));
        assertTrue("摘要文案与模型回退保留", end.contains("String summary = CallSessionText.callSummary(host.formatDur(totalMs));"));
        assertTrue(end.contains("s.chatModel != null && !s.chatModel.trim().isEmpty()"));
        assertTrue("摘要必须落库并插入气泡",
                end.contains("host.db().insertMessage(\"assistant\", summary, null, callModel, 0, host.conversationId())")
                        && end.contains("host.appendMessageBubble(id);"));
        assertTrue("不足 1 秒不写摘要", end.contains("if (totalMs >= 1000) {"));
        assertFalse("退出路径不写摘要", force.contains("insertMessage"));
        assertFalse("退出路径不动界面", force.contains("host.setStatus") || force.contains("host.toast"));
    }

    @Test
    public void pauseButtonAndWaveformStayWired() {
        String src = session();
        assertTrue("暂停键文案切换在 CallSession", src.contains("pauseButton.setText(\"▶\");")
                && src.contains("pauseButton.setText(\"⏸\");"));
        assertTrue("波形复用 RippleView 覆盖", src.contains("rootContent.addView(ripple);")
                && src.contains("((ViewGroup) ripple.getParent()).removeView(ripple);"));
        assertTrue("通话时隐藏输入区", src.contains("host.setInputVisible(!showWaveform);"));
        assertTrue("权限被拒仍给可操作提示", src.contains("host.toast(CallSessionText.micPermissionNeeded());"));
    }

    @Test
    public void fileEndingsMatchHouseStyle() {
        assertFalse("CallSession.java must be LF", session().contains("\r\n"));
        assertTrue("MainActivity.java must stay CRLF", act().contains("\r\n"));
    }
}