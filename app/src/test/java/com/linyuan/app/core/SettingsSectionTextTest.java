package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r431：设置页折叠段标题的行为用例。 */
public class SettingsSectionTextTest {

    @Test
    public void switchSectionIsExact() {
        assertEquals("开关", SettingsSectionText.switchSection());
    }

    @Test
    public void modelSectionIsExact() {
        assertEquals("模型与 API", SettingsSectionText.modelSection());
    }

    @Test
    public void parameterSectionIsExact() {
        assertEquals("参数", SettingsSectionText.parameterSection());
    }

    @Test
    public void personaSectionIsExact() {
        assertEquals("自我蒸馏", SettingsSectionText.personaSection());
    }

    @Test
    public void voiceprintSectionIsExact() {
        assertEquals("声纹", SettingsSectionText.voiceprintSection());
    }

    @Test
    public void searchApiTitleIsExact() {
        assertEquals("搜索 API 地址（可选）", SettingsSectionText.searchApiTitle());
    }

    @Test
    public void backgroundTitleKeepsEmoji() {
        assertEquals("🌀 后台运行", SettingsSectionText.backgroundTitle());
    }

    @Test
    public void sectionsKeepTitleAndKeyOrder() {
        String[][] sections = SettingsSectionText.sections();
        assertEquals(5, sections.length);
        assertEquals("开关", sections[0][0]);
        assertEquals("switch", sections[0][1]);
        assertEquals("模型与 API", sections[1][0]);
        assertEquals("model", sections[1][1]);
        assertEquals("参数", sections[2][0]);
        assertEquals("param", sections[2][1]);
        assertEquals("自我蒸馏", sections[3][0]);
        assertEquals("persona", sections[3][1]);
        assertEquals("声纹", sections[4][0]);
        assertEquals("voiceprint", sections[4][1]);
    }

    @Test
    public void titlesFollowSectionOrder() {
        String[] titles = SettingsSectionText.titles();
        assertEquals(5, titles.length);
        assertEquals("开关", titles[0]);
        assertEquals("模型与 API", titles[1]);
        assertEquals("参数", titles[2]);
        assertEquals("自我蒸馏", titles[3]);
        assertEquals("声纹", titles[4]);
    }
}