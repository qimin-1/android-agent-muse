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
    /** r634 起提示音/工作音按钮文案在 WorkSoundUi（仍走 SoundLabelText）。 */
    private static final Path WORK_SOUND = Path.of("src/main/java/com/linyuan/app/ui/WorkSoundUi.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/SoundLabelText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesSoundLabels() throws IOException {
        String src = read(ACTIVITY);
        String ui = read(WORK_SOUND);
        assertTrue(ui.contains(
                "host.groupSoundButton().setText(SoundLabelText.group(ChatNotifier.toneName(act, true)));"));
        assertTrue(ui.contains(
                "host.chatSoundButton().setText(SoundLabelText.chat(ChatNotifier.toneName(act, false)));"));
        assertTrue(ui.contains(
                "host.groupSoundButton().setText(SoundLabelText.group(ChatNotifier.toneName(host.activity(), true)) + extra);"));
        assertTrue(ui.contains(
                "host.chatSoundButton().setText(SoundLabelText.chat(ChatNotifier.toneName(host.activity(), false)) + extra);"));
        assertTrue(ui.contains("String extra = SoundLabelText.blockedSuffix("
                + "ChatNotifier.isChannelBlocked(host.activity(), true));"));
        assertTrue(ui.contains("String extra = SoundLabelText.blockedSuffix("
                + "ChatNotifier.isChannelBlocked(host.activity(), false));"));
        assertTrue(ui.contains(
                "host.groupSoundButton().setText(SoundLabelText.group(name));"));
        assertTrue(ui.contains(
                "host.chatSoundButton().setText(SoundLabelText.chat(name));"));
        assertTrue(ui.contains("host.toast(SoundLabelText.picked(group, name));"));
        assertTrue(ui.contains("? SoundLabelText.silent() "
                + ": ChatNotifier.soundName(host.activity(), picked)"));
        assertTrue(ui.contains("SoundLabelText.eventRowSkipped("
                + "ev, rowIds.length)"));
        assertFalse(src.contains("SoundLabelText.group("));
        assertFalse(src.contains("SoundLabelText.chat("));
        assertFalse(src.contains("\"群聊提示音：\""));
        assertFalse(src.contains("\"单聊提示音：\""));
        assertFalse(src.contains("\"已设置\" + (group ? \"群聊\" : \"单聊\") + \"提示音：\""));
        assertFalse(src.contains("\"　⚠️ 系统已关闭该通知\""));
        assertFalse(ui.contains("\"群聊提示音：\""));
        assertFalse(ui.contains("\"单聊提示音：\""));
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