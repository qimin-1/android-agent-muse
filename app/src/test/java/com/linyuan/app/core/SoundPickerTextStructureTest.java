package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r415：提示音选择与试听文案改走 SoundLabelText。 */
public class SoundPickerTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** r634 起选音/试听文案在 WorkSoundUi（仍走 SoundLabelText）。 */
    private static final Path WORK_SOUND = Path.of("src/main/java/com/linyuan/app/ui/WorkSoundUi.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/SoundLabelText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesSoundPickerTexts() throws IOException {
        String src = read(ACTIVITY);
        String ui = read(WORK_SOUND);
        assertTrue(ui.contains("group ? SoundLabelText.pickerTitle(true) "
                + ": SoundLabelText.pickerTitle(false),"));
        assertTrue(ui.contains("host.toast(SoundLabelText.ringtoneSet("
                + "ChatNotifier.builtinToneName(which)));"));
        assertTrue(ui.contains("SoundLabelText.workToneTitle("
                + "WorkSound.evName(event)),"));
        assertTrue(ui.contains("host.toast(SoundLabelText.workToneSet("
                + "WorkSound.evName(event), WorkSound.toneLabel(which)));"));
        assertEquals(2, count(src, "SoundLabelText.preview("));

        assertFalse(src.contains("\"选择群聊结束提示音\" : \"选择单聊回复提示音\""));
        assertFalse(src.contains("\"已设为「\" + ChatNotifier.builtinToneName"));
        assertFalse(src.contains("\"给「\" + WorkSound.evName(event)"));
        assertFalse(src.contains("\"」音效已设为：\" + WorkSound.toneLabel"));
        assertFalse(src.contains("\"试听：\" + ChatNotifier.toneName"));
        assertFalse(ui.contains("\"选择群聊结束提示音\" : \"选择单聊回复提示音\""));
        assertFalse(ui.contains("\"给「\" + WorkSound.evName(event)"));
    }

    @Test
    public void helperOwnsSoundPickerTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String pickerTitle(boolean group)"));
        assertTrue(src.contains("public static String ringtoneSet(String name)"));
        assertTrue(src.contains("public static String workToneTitle(String eventName)"));
        assertTrue(src.contains("public static String workToneSet(String eventName, String toneLabel)"));
        assertTrue(src.contains("public static String preview(String toneName)"));
        assertTrue(src.contains("选择群聊结束提示音"));
        assertTrue(src.contains("选音效（点一下试听）"));
        assertFalse(src.contains("import android."));
    }

    private static int count(String text, String needle) {
        int n = 0;
        int at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}