package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r589：锁定生图客户端的状态、失败与落盘文案。 */
public class ImageGenTextTest {

    @Test
    public void poolAndPrompt() {
        assertEquals("生图密钥池已加载 3 个密钥", ImageGenText.poolLoaded(3));
        assertEquals("提示词为空", ImageGenText.promptEmpty());
        assertEquals("生图密钥池为空（内置池没加载？）", ImageGenText.poolEmpty());
    }

    @Test
    public void requestAndHttp() {
        assertEquals("请求异常：timeout", ImageGenText.requestFailed("timeout"));
        assertEquals("HTTP 500：bad gateway", ImageGenText.httpError(500, "bad gateway"));
    }

    @Test
    public void responseShapeErrors() {
        assertEquals("返回里没有图片：{\"data\":[]}", ImageGenText.noImage("{\"data\":[]}"));
        assertEquals("返回里没有 url：{}", ImageGenText.noUrl("{}"));
        assertEquals("(空响应)", ImageGenText.emptyResponse());
    }

    @Test
    public void saveAndDownload() {
        assertEquals("base64 图片落盘失败", ImageGenText.base64SaveFailed());
        assertEquals("图片下到本地失败（URL 到手了但下载不成功）", ImageGenText.localSaveFailed());
        assertEquals("下载失败: socket", ImageGenText.downloadFailed("socket"));
        assertEquals("base64 落盘失败: disk", ImageGenText.base64SaveLog("disk"));
    }
}