package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r426：登录账号管理行两态文案改走 LoginMgmtText。 */
public class LoginMgmtTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** r638 起登录账号行在 PlusWebLinksPage。 */
    private static final Path PAGE = Path.of("src/main/java/com/linyuan/app/ui/PlusWebLinksPage.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/LoginMgmtText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesLoginMgmtRow() throws IOException {
        String src = read(PAGE);
        assertTrue(src.contains("v.setText(LoginMgmtText.row(n));"));
        assertFalse(src.contains("\"🔑 已记住的登录账号：还没有\""));
        assertFalse(src.contains("\"🔑 已记住的登录账号（\" + n"));
    }

    @Test
    public void helperOwnsBothStates() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String row(int savedCount)"));
        assertTrue(src.contains("savedCount == 0"));
        assertTrue(src.contains("已记住的登录账号"));
        assertFalse(src.contains("import android."));
    }
}