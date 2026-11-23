package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r579：锁定记忆工具的校验回执、删除计数、归属标签与只读说明。 */
public class MemoryToolTextTest {

    @Test
    public void validation() {
        assertEquals("content 不能为空", MemoryToolText.contentRequired());
        assertEquals("replace 需要 old_text 与 content", MemoryToolText.replaceNeedsFields());
        assertEquals("没有匹配 old_text 的条目", MemoryToolText.noOldTextMatch());
        assertEquals("old_text 匹配到多条，请更具体", MemoryToolText.oldTextAmbiguous());
        assertEquals("remove 需要 old_text", MemoryToolText.removeNeedsOldText());
    }

    @Test
    public void outcomes() {
        assertEquals("已存在，未重复添加", MemoryToolText.alreadyExists());
        assertEquals("已更新", MemoryToolText.updated());
        assertEquals("已删除 3 条", MemoryToolText.removed(3));
        assertEquals("未知 action", MemoryToolText.unknownAction());
    }

    @Test
    public void libraryView() {
        assertEquals("主对话自己的笔记", MemoryToolText.whoSelf());
        assertEquals("用户", MemoryToolText.whoUser());
        assertEquals("读取记忆库失败：db closed", MemoryToolText.readFailed("db closed"));
        assertEquals("这是记忆库（关于用户 + 主对话自己的笔记），只读。你自己那三本在 manage_memory，私人笔记在 self_note。",
                MemoryToolText.libraryNote());
    }
}