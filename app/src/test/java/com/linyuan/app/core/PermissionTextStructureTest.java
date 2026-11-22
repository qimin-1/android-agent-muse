package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r448：权限授权标签改走 PermissionText。 */
public class PermissionTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/PermissionText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesPermissionTexts() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains(
                "requestPermissionGroup(com.linyuan.app.core.PermissionText.locationGranted(), "
                        + "\"android.permission.ACCESS_FINE_LOCATION\");"));
        assertTrue(src.contains(
                "requestPermissionGroup(com.linyuan.app.core.PermissionText.activityGranted(), "
                        + "\"android.permission.ACTIVITY_RECOGNITION\");"));
        assertTrue(src.contains(
                "requestPermissionGroup(com.linyuan.app.core.PermissionText.smsGranted(), "
                        + "\"android.permission.READ_SMS\");"));
        assertTrue(src.contains(
                "requestPermissionGroup(com.linyuan.app.core.PermissionText.contactsGranted(),"));
        assertTrue(src.contains(
                "requestPermissionGroup(com.linyuan.app.core.PermissionText.calendarGranted(), "
                        + "\"android.permission.READ_CALENDAR\");"));
        assertTrue(src.contains(
                "requestPermissionGroup(com.linyuan.app.core.PermissionText.callLogGranted(), "
                        + "\"android.permission.READ_CALL_LOG\");"));

        assertFalse(src.contains("\"位置权限已授权\""));
        assertFalse(src.contains("\"运动权限已授权\""));
        assertFalse(src.contains("\"短信权限已授权\""));
        assertFalse(src.contains("\"联系人权限已授权\""));
        assertFalse(src.contains("\"日历权限已授权\""));
        assertFalse(src.contains("\"通话记录权限已授权\""));
    }

    @Test
    public void helperStaysPureJvm() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String locationGranted()"));
        assertTrue(src.contains("public static String activityGranted()"));
        assertTrue(src.contains("public static String smsGranted()"));
        assertTrue(src.contains("public static String contactsGranted()"));
        assertTrue(src.contains("public static String calendarGranted()"));
        assertTrue(src.contains("public static String callLogGranted()"));
        assertFalse(src.contains("import android."));
    }
}