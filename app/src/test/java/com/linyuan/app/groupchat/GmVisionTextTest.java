package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 图片重新识别提示的行为测试。 */
public class GmVisionTextTest {

    @Test
    public void retryingIsExact() {
        assertEquals("正在重新识别图片…", GmVisionText.retrying());
    }

    @Test
    public void retryResultWhenNoFailure() {
        assertEquals("图片识别完成，内容已交给群里讨论",
                GmVisionText.retryResult(0));
    }

    @Test
    public void retryResultWhenSingleFailure() {
        assertEquals("识别还是失败，可以过会儿再试",
                GmVisionText.retryResult(1));
    }

    @Test
    public void retryResultWhenManyFailures() {
        assertEquals("识别还是失败，可以过会儿再试",
                GmVisionText.retryResult(5));
    }

    @Test
    public void retryErrorKeepsTheMessage() {
        assertEquals("重新识别失败：boom", GmVisionText.retryError("boom"));
    }

    @Test
    public void retryErrorKeepsNullAsText() {
        assertEquals("重新识别失败：null", GmVisionText.retryError(null));
    }
}