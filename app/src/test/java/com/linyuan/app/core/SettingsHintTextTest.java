package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 设置页说明文案的行为测试。 */
public class SettingsHintTextTest {

    private static final String SERVICE = "OpenAI 兼容服务：填写 API 地址、模型名和 Key 即可使用。\n";
    private static final String VOICE =
            "语音：语音合成需自行接入 Tts.Provider（见 README「语音」一节）；"
                    + "语音转文字用端上离线 SenseVoice，都不消耗付费额度。\n";
    private static final String SEARCH =
            "联网搜索：优先用「搜索服务地址+密钥」（默认 websearch，结构化结果更稳）；额度用完或换服务时，"
                    + "在上方改地址/密钥并保存即可，改完可点「🧪 测试搜索服务」验证。"
                    + "留空密钥或调用失败会自动回退内置 Bing 搜索。";

    @Test
    public void alwaysStartsWithServiceAndVoiceLines() {
        String text = SettingsHintText.build(false, "", "base", "vision");
        assertTrue(text.startsWith(SERVICE + VOICE));
    }

    @Test
    public void mainModelVisionUsesTrimmedChatModel() {
        String text = SettingsHintText.build(true, "  gpt-4o  ", "base", "vision");
        assertTrue(text.contains("图片识别：用主模型识图（图片直接发给 gpt-4o，它必须是多模态模型；"
                + "不接受图片时会自动改用下面的辅助视觉模型并告知）。\n"));
    }

    @Test
    public void mainModelVisionFallsBackWhenChatModelBlank() {
        String withNull = SettingsHintText.build(true, null, "base-model", "vision");
        String withSpaces = SettingsHintText.build(true, "   ", "base-model", "vision");
        assertTrue(withNull.contains("图片直接发给 base-model，"));
        assertTrue(withSpaces.contains("图片直接发给 base-model，"));
    }

    @Test
    public void independentVisionNamesTheVisionModel() {
        String text = SettingsHintText.build(false, "gpt-4o", "base", "vision-x");
        assertTrue(text.contains("图片识别：上传图片时先用独立视觉模型（默认 vision-x）识别成文字，"
                + "再让主模型基于文字回答；地址/模型/Key 可在上面修改。\n"));
        assertFalse(text.contains("主模型识图"));
    }

    @Test
    public void independentVisionKeepsNullVerbatim() {
        String text = SettingsHintText.build(false, "", "base", null);
        assertTrue(text.contains("（默认 null）"));
    }

    @Test
    public void searchParagraphIsAlwaysLast() {
        String text = SettingsHintText.build(true, "m", "m", "v");
        assertTrue(text.endsWith(SEARCH));
        assertEquals(SEARCH, text.substring(text.lastIndexOf("联网搜索：")));
    }

    @Test
    public void paragraphsAreSeparatedByThreeNewlines() {
        String text = SettingsHintText.build(true, "m", "m", "v");
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                count++;
            }
        }
        assertEquals(3, count);
    }

    @Test
    public void mainModelVisionDoesNotUseTheFallbackVisionModel() {
        String text = SettingsHintText.build(true, "chat", "base", "vision-x");
        assertFalse(text.contains("vision-x"));
        assertFalse(text.contains("默认 base"));
    }
}