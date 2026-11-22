package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 群聊纯规则：角色分组、区块 key、反馈分类、提案排序/名称、问题归一化。 */
public class GroupChatRulesTest {

    @Test
    public void roleGroupsFollowKeywords() {
        assertEquals(2, GroupChatRules.roleGroupOf("总协调"));
        assertEquals(2, GroupChatRules.roleGroupOf("风险定级专家"));
        assertEquals(1, GroupChatRules.roleGroupOf("安全审查"));
        assertEquals(1, GroupChatRules.roleGroupOf("可行性分析师"));
        assertEquals(0, GroupChatRules.roleGroupOf("普通角色"));
        assertEquals(0, GroupChatRules.roleGroupOf(null));
    }

    @Test
    public void sectionKeyCombinesMessageAndSection() {
        assertEquals("5|tool", GroupChatRules.sectionKey(5, "tool"));
        assertEquals("-1|thought", GroupChatRules.sectionKey(-1, "thought"));
    }

    @Test
    public void feedbackCategoryTextFallsBackToException() {
        assertEquals("BUG", GroupChatRules.feedbackCategoryText("bug")[1]);
        assertEquals("改进建议", GroupChatRules.feedbackCategoryText("suggestion")[1]);
        assertEquals("想要的新工具", GroupChatRules.feedbackCategoryText("tool")[1]);
        assertEquals("发言顺序建议", GroupChatRules.feedbackCategoryText("order")[1]);
        assertEquals("异常", GroupChatRules.feedbackCategoryText("unknown")[1]);
        assertEquals("异常", GroupChatRules.feedbackCategoryText(null)[1]);
    }

    @Test
    public void proposalOrderIsAddThenOrderThenConfigThenRemove() {
        assertEquals(0, GroupChatRules.kindPriority("add_member"));
        assertEquals(1, GroupChatRules.kindPriority("order"));
        assertEquals(2, GroupChatRules.kindPriority("config"));
        assertEquals(3, GroupChatRules.kindPriority("remove_member"));

        assertTrue(GroupChatRules.kindNameOf("add_member").contains("添加角色"));
        assertTrue(GroupChatRules.kindNameOf("order").contains("发言顺序"));
        assertTrue(GroupChatRules.kindNameOf("remove_member").contains("移除角色"));
        assertTrue(GroupChatRules.kindNameOf("config").contains("专家配置"));
    }

    @Test
    public void containsAnyWordHandlesNullAndEmpty() {
        assertFalse(GroupChatRules.containsAnyWord(null, new String[]{"a"}));
        assertFalse(GroupChatRules.containsAnyWord("", new String[]{"a"}));
        assertTrue(GroupChatRules.containsAnyWord("已经改好了", new String[]{"改好", "完成"}));
        assertFalse(GroupChatRules.containsAnyWord("没有", new String[]{"改好", "完成"}));
    }

    @Test
    public void normalizeQuestionStripsPunctuationAndFillers() {
        assertEquals("", GroupChatRules.normalizeQuestion(null));
        assertEquals("好", GroupChatRules.normalizeQuestion("你 好，吗？"));
        assertEquals("这什么", GroupChatRules.normalizeQuestion("这是 什么?"));
        assertEquals("abc", GroupChatRules.normalizeQuestion("A B C"));
    }
}
