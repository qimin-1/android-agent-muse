package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SpeechTextTest {

    @Test
    public void nullBecomesEmpty() {
        assertEquals("", SpeechText.cleanForSpeech(null));
    }

    @Test
    public void thinkingAndDocSectionsAreCut() {
        assertEquals("正文", SpeechText.cleanForSpeech("正文@@THINKING:推理"));
        assertEquals("正文", SpeechText.cleanForSpeech("正文@@DOC:文件.txt\n内容"));
    }

    @Test
    public void markdownEmphasisIsStripped() {
        assertEquals("很重要", SpeechText.cleanForSpeech("**很重要**"));
        assertEquals("强调和删除", SpeechText.cleanForSpeech("__强调__和~~删除~~"));
        assertEquals("代码", SpeechText.cleanForSpeech("`代码`"));
    }

    @Test
    public void headingAndListPrefixesAreRemoved() {
        assertEquals("标题", SpeechText.cleanForSpeech("# 标题"));
        assertEquals("一 二", SpeechText.cleanForSpeech("- 一\n* 二"));
        assertEquals("第一 第二", SpeechText.cleanForSpeech("1. 第一\n2、第二"));
    }

    @Test
    public void tablePipesAndRulesBecomeCommas() {
        assertEquals("甲，乙，，", SpeechText.cleanForSpeech("甲|乙|---"));
    }

    @Test
    public void bracketsAreNormalized() {
        assertEquals("，说明", SpeechText.cleanForSpeech("（说明）"));
        assertEquals("，说明", SpeechText.cleanForSpeech("(说明)"));
        assertEquals("书名", SpeechText.cleanForSpeech("《书名》"));
        assertEquals("，标题，", SpeechText.cleanForSpeech("【标题】"));
    }

    @Test
    public void ellipsisBecomesFullStop() {
        assertEquals("等等。", SpeechText.cleanForSpeech("等等…"));
        assertEquals("等等。", SpeechText.cleanForSpeech("等等..."));
    }

    @Test
    public void whitespaceIsCollapsed() {
        assertEquals("a b c", SpeechText.cleanForSpeech("  a \n\n b\t c  "));
    }
}
