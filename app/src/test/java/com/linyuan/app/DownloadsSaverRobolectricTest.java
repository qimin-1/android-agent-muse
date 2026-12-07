package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * 文本导出到「下载」（DownloadsSaver，0% → 实测）。
 *
 * <p>API 29 之前直接写公共下载目录，写成功返回该文件、写不成返回 null（调用方据此提示导出失败）；
 * content 为 null 时导出空文件而不是抛 NPE。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class DownloadsSaverRobolectricTest {

    private static Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    @Test
    public void writesTheTextIntoThePublicDownloadsDirectory() throws Exception {
        File out = DownloadsSaver.save(ctx(), "saved-export.txt", "第一行\n第二行");

        assertNotNull(out);
        assertTrue(out.isFile());
        assertEquals("Download", out.getParentFile().getName());
        assertEquals("第一行\n第二行",
                new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void nullContentBecomesAnEmptyFile() throws Exception {
        File out = DownloadsSaver.save(ctx(), "saved-empty.txt", null);

        assertNotNull(out);
        assertEquals(0, Files.readAllBytes(out.toPath()).length);
    }

    @Test
    public void unwritableTargetReturnsNullInsteadOfThrowing() {
        assertNull(DownloadsSaver.save(ctx(), "no-such-subdir/saved.txt", "内容"));
    }
}