package com.linyuan.app.groupchat;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.util.Base64;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * 本地文件 / 内置资源读写（GmLocalFiles，0% → 实测）。
 *
 * <p>三件事各自的可观察契约：内置角色提示词按 devroles → engineers → personas 三目录顺序找、
 * 找不到就回落描述；图片读不出来一律 null 不抛；文本导出在 API 29+ 之前直接写公共下载目录、
 * 写不成就返回 null（调用方据此提示失败）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmLocalFilesRobolectricTest {

    private Activity activity;
    private GmLocalFiles files;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        files = new GmLocalFiles(activity);
    }

    @After
    public void tearDown() {
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void blankAssetNameReturnsTheFallback() {
        assertEquals("兜底描述", files.readAssetPrompt(null, "兜底描述"));
        assertEquals("兜底描述", files.readAssetPrompt("   ", "兜底描述"));
        assertEquals("", files.readAssetPrompt("", null));
    }

    @Test
    public void missingAssetReturnsTheFallback() {
        assertEquals("角色说明", files.readAssetPrompt("no-such-role-xyz", "角色说明"));
        assertEquals("", files.readAssetPrompt("no-such-role-xyz", null));
    }

    @Test
    public void assetsAreFoundInAllThreeDirectories() throws Exception {
        assertEquals("devroles/",
                readAsset("devroles/accessibility-auditor.md"),
                files.readAssetPrompt("accessibility-auditor", "fb"));
        assertEquals("engineers/",
                readAsset("engineers/knuth.md"),
                files.readAssetPrompt("knuth", "fb"));
        assertEquals("personas/",
                readAsset("personas/bezos.md"),
                files.readAssetPrompt("bezos", "fb"));
    }

    @Test
    public void imageBase64MatchesTheFileBytes() throws Exception {
        byte[] bytes = new byte[]{1, 2, 3, 4, (byte) 0xFF, 0x00};
        File f = File.createTempFile("gm-local-files", ".png");
        Files.write(f.toPath(), bytes);

        String got = files.readImageAsBase64(f.getAbsolutePath());
        assertNotNull(got);
        assertArrayEquals("解码后必须与原字节一致",
                bytes, Base64.decode(got, Base64.NO_WRAP));
        assertTrue("必须是单行 NO_WRAP", got.indexOf('\n') < 0);
        assertTrue(f.delete());
    }

    @Test
    public void unreadableImageReturnsNull() {
        assertNull(files.readImageAsBase64(null));
        assertNull(files.readImageAsBase64("  "));
        assertNull(files.readImageAsBase64("/no/such/dir/pic.png"));
        assertNull("目录不是文件", files.readImageAsBase64(activity.getCacheDir().getAbsolutePath()));
    }

    @Test
    @Config(sdk = 28)
    public void saveBeforeApi29WritesIntoPublicDownloads() throws Exception {
        File out = files.saveTextToDownloads("gm-export.txt", "你好\n世界");

        assertNotNull(out);
        assertTrue(out.isFile());
        assertEquals("公共下载目录", "Download", out.getParentFile().getName());
        assertEquals("你好\n世界",
                new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    @Config(sdk = 28)
    public void saveFailureReturnsNullInsteadOfThrowing() {
        assertNull(files.saveTextToDownloads("no-such-subdir/gm-export.txt", "内容"));
    }

    private String readAsset(String rel) throws Exception {
        File f = new File("src/main/assets/" + rel);
        if (!f.isFile()) {
            // ascii 构建目录下测试的工作目录可能不是仓库根，向上找
            File dir = new File("").getAbsoluteFile();
            for (int i = 0; i < 10 && dir != null && !f.isFile(); i++) {
                dir = dir.getParentFile();
                if (dir != null) {
                    f = new File(dir, "src/main/assets/" + rel);
                }
            }
        }
        assertTrue("asset 不存在: " + rel, f.isFile());
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }
}