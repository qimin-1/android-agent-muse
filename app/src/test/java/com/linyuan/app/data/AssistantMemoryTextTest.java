package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r566：锁定助手记忆六分区的显示名、筛选标签与迁移文案。 */
public class AssistantMemoryTextTest {

    @Test
    public void labels() {
        assertEquals("助手·序", AssistantMemoryText.labelOrder());
        assertEquals("助手·事", AssistantMemoryText.labelEpisode());
        assertEquals("助手·判", AssistantMemoryText.labelJudge());
        assertEquals("助手·自述", AssistantMemoryText.labelSelf());
        assertEquals("助手·画像", AssistantMemoryText.labelProfile());
        assertEquals("助手·笔记", AssistantMemoryText.labelNotes());
        assertEquals("助手记忆", AssistantMemoryText.labelFallback());
    }

    @Test
    public void tags() {
        assertEquals("🗂 序", AssistantMemoryText.tagOrder());
        assertEquals("📋 事", AssistantMemoryText.tagEpisode());
        assertEquals("⚖️ 判", AssistantMemoryText.tagJudge());
        assertEquals("🪞 自述", AssistantMemoryText.tagSelf());
        assertEquals("👤 画像", AssistantMemoryText.tagProfile());
        assertEquals("📒 笔记", AssistantMemoryText.tagNotes());
    }

    @Test
    public void migrationCategories() {
        assertEquals("偏好", AssistantMemoryText.categoryPreference());
        assertEquals("经验", AssistantMemoryText.categoryExperience());
    }

    @Test
    public void migrationLogs() {
        assertEquals("记忆分区迁移：画像/笔记 → 序，共 4 条", AssistantMemoryText.migrated(4));
        assertEquals("记忆分区迁移失败: boom", AssistantMemoryText.migrateFailed("boom"));
        assertEquals("迁移 asst:profile → asst:order 失败: boom",
                AssistantMemoryText.moveFailed("asst:profile", "asst:order", "boom"));
    }

    @Test
    public void tagsAreDistinct() {
        String[] tags = {AssistantMemoryText.tagOrder(), AssistantMemoryText.tagEpisode(),
                AssistantMemoryText.tagJudge(), AssistantMemoryText.tagSelf(),
                AssistantMemoryText.tagProfile(), AssistantMemoryText.tagNotes()};
        for (int i = 0; i < tags.length; i++) {
            for (int j = i + 1; j < tags.length; j++) {
                assertEquals(false, tags[i].equals(tags[j]));
            }
        }
    }
}