package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 破坏性操作确认文案的行为测试。 */
public class DestructiveConfirmTextTest {

    @org.junit.Test
    public void deleteRoomFamily() {
        org.junit.Assert.assertEquals("取消", DestructiveConfirmText.cancelButton());
        org.junit.Assert.assertEquals("删除群聊", DestructiveConfirmText.deleteRoomTitle());
        org.junit.Assert.assertEquals("将删除「方案群」及其全部成员和消息，无法恢复。",
                DestructiveConfirmText.deleteRoomBody("方案群"));
    }


    @Test
    public void clearAllTitleIsExact() {
        assertEquals("清空数据", DestructiveConfirmText.clearAllTitle());
    }

    @Test
    public void clearAllBodyIsExact() {
        assertEquals("将删除全部通话记录、长期记忆、感知树（含归档）和已保存语音，无法恢复。",
                DestructiveConfirmText.clearAllBody());
    }

    @Test
    public void clearAllButtonIsExact() {
        assertEquals("清空", DestructiveConfirmText.clearAllButton());
    }

    @Test
    public void clearedAllIsExact() {
        assertEquals("已清空", DestructiveConfirmText.clearedAll());
    }

    @Test
    public void voiceprintClearTitleIsExact() {
        assertEquals("清除声纹？", DestructiveConfirmText.voiceprintClearTitle());
    }

    @Test
    public void voiceprintClearBodyKeepsParagraphs() {
        assertEquals("清除后，通话里的「只认你的声音」会立即失效（任何人的声音都会被识别）。\n\n"
                + "重新使用需要再录制 3 句样本重新注册。清除后无法恢复。",
                DestructiveConfirmText.voiceprintClearBody());
    }

    @Test
    public void personaClearTitleIsExact() {
        assertEquals("清除人格档案", DestructiveConfirmText.personaClearTitle());
    }

    @Test
    public void personaClearBodyIsExact() {
        assertEquals("将清除已蒸馏出的人格档案和进度，下次会从零开始重新学习。",
                DestructiveConfirmText.personaClearBody());
    }

    @Test
    public void clearButtonIsExact() {
        assertEquals("清除", DestructiveConfirmText.clearButton());
    }

    @Test
    public void deleteButtonIsExact() {
        assertEquals("删除", DestructiveConfirmText.deleteButton());
    }
}