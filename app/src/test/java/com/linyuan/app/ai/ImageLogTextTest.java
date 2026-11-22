package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 截图链路日志文案的行为测试。 */
public class ImageLogTextTest {

    @Test
    public void foundAndReadFailedKeepPath() {
        assertEquals("发现截图，准备送进模型: /sdcard/a.png", ImageLogText.found("/sdcard/a.png"));
        assertEquals("图片读取/编码失败，AI 看不到画面: /sdcard/a.png",
                ImageLogText.readFailed("/sdcard/a.png"));
    }

    @Test
    public void toolResultNotJsonKeepsMessage() {
        assertEquals("工具结果不是合法 JSON，无法取图: boom",
                ImageLogText.toolResultNotJson("boom"));
        assertEquals("工具结果不是合法 JSON，无法取图: null",
                ImageLogText.toolResultNotJson(null));
    }

    @Test
    public void attachedToMainReportsLength() {
        assertEquals("截图已原生送进主模型 b64len=1024", ImageLogText.attachedToMain(1024));
        assertEquals("截图已原生送进主模型 b64len=0", ImageLogText.attachedToMain(0));
    }

    @Test
    public void mainAttachFailedKeepsThrowable() {
        assertEquals("主模型附图失败: java.lang.IllegalStateException: x",
                ImageLogText.mainAttachFailed(new IllegalStateException("x")));
    }

    @Test
    public void auxDescribedReportsLength() {
        assertEquals("截图走辅助视觉模型 descLen=88", ImageLogText.auxDescribed(88));
        assertEquals("截图走辅助视觉模型 descLen=0", ImageLogText.auxDescribed(0));
    }

    @Test
    public void auxFailedKeepsThrowable() {
        assertEquals("辅助视觉模型识图失败: java.lang.RuntimeException: y",
                ImageLogText.auxFailed(new RuntimeException("y")));
    }
}