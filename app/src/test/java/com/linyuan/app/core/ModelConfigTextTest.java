package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 模型配置文案的行为测试。 */
public class ModelConfigTextTest {

    @Test
    public void personaSavedIsExact() {
        assertEquals("蒸馏模型配置已保存", ModelConfigText.personaSaved());
    }

    @Test
    public void compactSavedIsExact() {
        assertEquals("压缩模型配置已保存", ModelConfigText.compactSaved());
    }

    @Test
    public void memorySavedIsExact() {
        assertEquals("记忆整理模型已保存", ModelConfigText.memorySaved());
    }

    @Test
    public void noModelsHintIsExact() {
        assertEquals("这个服务商还没有填模型列表，先去「服务商管理」里补上",
                ModelConfigText.noModelsHint());
    }

    @Test
    public void taskWillUseKeepsModel() {
        assertEquals("这个任务将使用：gpt-x", ModelConfigText.taskWillUse("gpt-x"));
    }

    @Test
    public void taskWillUseKeepsNullAsText() {
        assertEquals("这个任务将使用：null", ModelConfigText.taskWillUse(null));
    }
}