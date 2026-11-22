package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r398：提示音按钮与设置结果文案改走 SoundLabelText。 */
public class SoundLabelTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/SoundLabelText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesSoundLabels() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains(
                "settingsGroupSoundButton.setText(com.linyuan.app.core.SoundLabelText.group(ChatNotifier.toneName(this, true)));"));
        assertTrue(src.contains(
                "settingsChatSoundButton.setText(com.linyuan.app.core.SoundLabelText.chat(ChatNotifier.toneName(this, false)));"));
        assertTrue(src.contains(
                "settingsGroupSoundButton.setText(com.linyuan.app.core.SoundLabelText.group(ChatNotifier.toneName(this, true)) + extra);"));
        assertTrue(src.contains(
                "settingsChatSoundButton.setText(com.linyuan.app.core.SoundLabelText.chat(ChatNotifier.toneName(this, false)) + extra);"));
        assertTrue(src.contains("String extra = com.linyuan.app.core.SoundLabelText.blockedSuffix("
                + "ChatNotifier.isChannelBlocked(this, true));"));
        assertTrue(src.contains("String extra = com.linyuan.app.core.SoundLabelText.blockedSuffix("
                + "ChatNotifier.isChannelBlocked(this, false));"));
        assertTrue(src.contains(
                "settingsGroupSoundButton.setText(com.linyuan.app.core.SoundLabelText.group(name));"));
        assertTrue(src.contains(
                "settingsChatSoundButton.setText(com.linyuan.app.core.SoundLabelText.chat(name));"));
        assertTrue(src.contains("toast(com.linyuan.app.core.SoundLabelText.picked(group, name));"));
        assertTrue(src.contains("? com.linyuan.app.core.SoundLabelText.silent() "
                + ": ChatNotifier.soundName(this, picked)"));
        assertTrue(src.contains("com.linyuan.app.core.SoundLabelText.eventRowSkipped("
                + "ev, rowIds.length)"));
        assertFalse(src.contains("\"群聊提示音：\""));
        assertFalse(src.contains("\"单聊提示音：\""));
        assertFalse(src.contains("\"已设置\" + (group ? \"群聊\" : \"单聊\") + \"提示音：\""));
        assertFalse(src.contains("\"　⚠️ 系统已关闭该通知\""));
    }

    @Test
    public void helperOwnsSoundLabels() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String group(String toneName)"));
        assertTrue(src.contains("public static String chat(String toneName)"));
        assertTrue(src.contains("public static String picked(boolean group, String name)"));
        assertTrue(src.contains("public static String channelBlocked()"));
        assertTrue(src.contains("public static String blockedSuffix(boolean blocked)"));
        assertTrue(src.contains("public static String silent()"));
        assertTrue(src.contains("public static String eventRowSkipped(int event, int rowCount)"));
        assertTrue(src.contains("群聊提示音："));
        assertTrue(src.contains("单聊提示音："));
        assertTrue(src.contains("已设置"));
        assertFalse(src.contains("import android."));
    }
}