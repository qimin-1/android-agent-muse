package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r588：锁定生图工具的参数校验、失败原因与型号说明。 */
public class ImageToolTextTest {

    @Test
    public void argumentAndConfigErrors() {
        assertEquals("prompt 是必填：写清楚要画什么", ImageToolText.promptRequired());
        assertEquals("生图密钥池为空，检查 AppSettings.BUILTIN_IMAGE_KEY_POOL",
                ImageToolText.poolEmpty());
    }

    @Test
    public void failureKeepsHeadAndUnknownReason() {
        assertEquals("未知原因", ImageToolText.unknownReason());
        assertEquals("生图失败：未知原因", ImageToolText.failed(ImageToolText.unknownReason()));
        assertEquals("生图失败：boom", ImageToolText.failed("boom"));
        assertEquals("超时或中断：timeout", ImageToolText.timeout("timeout"));
    }

    @Test
    public void responseNoteMentionsGallery() {
        String note = ImageToolText.responseNote();
        assertEquals(true, note.startsWith("图片已生成"));
        assertEquals(true, note.contains("「画廊」"));
        assertEquals(true, note.endsWith("不要重复列出图片路径。"));
    }

    @Test
    public void modelNotes() {
        assertEquals("高版本，质量更好（约 9 秒）—— **默认首选**", ImageToolText.modelProNote());
        assertEquals("低版本，快一点（约 8 秒）—— 只在用户要「快」时用", ImageToolText.modelFastNote());
        assertEquals(true, ImageToolText.countPerRequestHint().endsWith("填 count 即可"));
    }
}