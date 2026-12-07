package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r361 responsibility extraction: MainActivity must delegate the
 * fixed timer prompt to TimerPromptText and still append the live timer state.
 */
public class TimerPromptTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path ASSIST = Path.of("src/main/java/com/linyuan/app/AssistantSupport.java");
    private static final Path TEXT =
            Path.of("src/main/java/com/linyuan/app/core/TimerPromptText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndStillAppendsLiveState() throws IOException {
        String src = read(ACTIVITY) + read(ASSIST);
        assertTrue(src.contains("TimerPromptText.header()"));
        assertTrue(src.contains("AssistAutoRunner.appendTimerStatePublic(sb, host.context())"));
        assertFalse(src.contains("【定时激活】"));
        assertFalse(src.contains("给 delay_minutes"));
        assertFalse(src.contains("每次排的时间只响一次"));
    }

    @Test
    public void helperOwnsTheFixedHeader() throws IOException {
        String src = read(TEXT);
        assertTrue(src.contains("public static String header()"));
        assertTrue(src.contains("【定时激活】"));
        assertTrue(src.contains("schedule_self"));
        assertTrue(src.contains("5 到 21600＝15 天"));
        assertTrue(src.contains("list / remove"));
    }
}