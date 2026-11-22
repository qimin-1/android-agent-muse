package com.linyuan.app;

/**
 * 只给结构测试用：把第 341 轮搬进 {@code voice/SpeechPlayback} 后按 Host 注入改写的源码，逆向归一成
 * 搬移前的写法，好让第 169 轮那份回放选路断言继续盯同一段逻辑。
 *
 * <p>每条替换都必须与 r341 抽取脚本里的正向改写一一对应；任何一边漏改，对应的结构测试会立刻红。
 */
final class SpeechPlaybackSourceView {

    private SpeechPlaybackSourceView() { }

    static String denorm(String text) {
        String t = text;
        t = t.replace("host.context().getCacheDir()", "getCacheDir()");
        t = t.replace("host.context().getFilesDir()", "getFilesDir()");
        t = t.replace("host.settings()", "settings");
        t = t.replace("host.db().", "db.");
        t = t.replace("host.runInBackground(", "bgExecute(");
        t = t.replace("host.runOnUi(", "runOnUiThread(");
        t = t.replace("!host.uiAlive()", "isFinishing() || isDestroyed()");
        t = t.replace("host.setStatus(", "statusText.setText(");
        t = t.replace("host.setWaveformActive(", "if (waveform != null) waveform.setActive(");
        t = t.replace("host.pauseCallListening()", "pauseCallListeningDuringPlayback()");
        t = t.replace("host.resumeCallListening()", "resumeCallListeningThreshold()");
        t = t.replace("host.afterPlaybackDone()", "callAfterPlaybackDone()");
        t = t.replace("host.renderAllMessages()", "renderAllMessages()");
        t = t.replace("host.callMessages()", "callMessagesContainer");
        t = t.replace("host.messages()", "messagesContainer");
        t = t.replace("host.isUserListInView()", "isUserListInView()");
        t = t.replace("host.playButtonText(", "playButtonText(");
        t = t.replace("host.toast(", "toast(");
        t = t.replace("host.dp(", "dp(");
        t = t.replace("host.callActive()", "callActive");
        t = t.replaceAll("(?s)host\\.pushIslandSpoken\\(([^;]+), 0\\);\\s*host\\.setIslandAiSpeaking\\(true\\);",
                "if (biv != null) { biv.pushSpoken($1, 0); biv.setAiSpeaking(true); }");
        t = t.replace("host.pushIslandSpoken(", "if (biv != null) biv.pushSpoken(");
        t = t.replace("host.setIslandAiSpeaking(", "if (biv != null) biv.setAiSpeaking(");
        t = t.replace("host.keepIslandSpokenAlive();", "if (biv != null) biv.keepSpokenAlive();");
        t = t.replace("host.clearIslandSpoken();", "if (biv != null) biv.clearSpoken();");
        t = t.replace("host.stopTts();", "if (tts != null) { tts.stop(); }");
        t = t.replace("host.onSpeechIdle();", "liveTranscript.setText(\"正在听…\"); startCallListening();");
        return t;
    }
}