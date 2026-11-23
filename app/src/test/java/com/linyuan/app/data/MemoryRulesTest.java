package com.linyuan.app.data;

import org.junit.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MemoryRulesTest {

    private static String group1(String regex, String text) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1).trim() : null;
    }

    @Test
    public void namePatternsMatch() {
        assertEquals("我叫([\\u4e00-\\u9fa5A-Za-z]{1,20})", MemoryRules.PATTERN_NAME);
        assertEquals("请叫我([\\u4e00-\\u9fa5A-Za-z]{1,20})", MemoryRules.PATTERN_CALL_ME);
        assertEquals("小明", group1(MemoryRules.PATTERN_NAME, "我叫小明，请多关照"));
        assertEquals("阿Ken", group1(MemoryRules.PATTERN_CALL_ME, "请叫我阿Ken"));
    }

    @Test
    public void identityAndPreferencePatternsMatch() {
        assertEquals("一名学生", group1(MemoryRules.PATTERN_IDENTITY, "我是一名学生"));
        assertEquals("喝美式", group1(MemoryRules.PATTERN_LIKE, "我喜欢喝美式"));
        assertEquals("香菜", group1(MemoryRules.PATTERN_DISLIKE, "我不喜欢香菜"));
        assertEquals("加班", group1(MemoryRules.PATTERN_HATE, "我讨厌加班"));
    }

    @Test
    public void learningGoalAndWorkPatternsMatch() {
        assertEquals("英语", group1(MemoryRules.PATTERN_WANT_LEARN, "我想学英语"));
        assertEquals("日语", group1(MemoryRules.PATTERN_RECENT_LEARN, "我最近在学日语"));
        assertEquals("跑半马", group1(MemoryRules.PATTERN_GOAL, "我的目标是跑半马"));
        assertEquals("设计公司", group1(MemoryRules.PATTERN_WORK, "我在设计公司工作"));
        assertEquals("买牛奶和面包", group1(MemoryRules.PATTERN_DONT_FORGET, "别忘了买牛奶和面包"));
        assertEquals("明天开会", group1(MemoryRules.PATTERN_REMEMBER, "记住明天开会"));
    }

    @Test
    public void categoriesPrefixesAndKeywords() {
        assertEquals("称呼", MemoryRules.CAT_NAME);
        assertEquals("身份", MemoryRules.CAT_IDENTITY);
        assertEquals("偏好", MemoryRules.CAT_PREFERENCE);
        assertEquals("学习", MemoryRules.CAT_LEARNING);
        assertEquals("目标", MemoryRules.CAT_GOAL);
        assertEquals("工作方式", MemoryRules.CAT_WORK);
        assertEquals("重要", MemoryRules.CAT_IMPORTANT);

        assertEquals("用户称呼：", MemoryRules.PREFIX_NAME);
        assertEquals("用户身份：", MemoryRules.PREFIX_IDENTITY);
        assertEquals("偏好：", MemoryRules.PREFIX_LIKE);
        assertEquals("不喜欢：", MemoryRules.PREFIX_DISLIKE);
        assertEquals("学习目标：", MemoryRules.PREFIX_LEARN_GOAL);
        assertEquals("最近学习：", MemoryRules.PREFIX_RECENT_LEARN);
        assertEquals("目标：", MemoryRules.PREFIX_GOAL);
        assertEquals("工作：", MemoryRules.PREFIX_WORK);
        assertEquals("重要事项：", MemoryRules.PREFIX_IMPORTANT);

        assertEquals("我叫", MemoryRules.SAY_NAME);
        assertEquals("请叫我", MemoryRules.CALL_ME);
        assertEquals("喜欢", MemoryRules.KEY_LIKE);
        assertEquals("不喜欢", MemoryRules.KEY_DISLIKE);
        assertEquals("讨厌", MemoryRules.KEY_HATE);
        assertEquals("想学", MemoryRules.KEY_WANT_LEARN);
        assertEquals("教", MemoryRules.KEY_TEACH);
        assertEquals("怎么学", MemoryRules.KEY_HOW_LEARN);
        assertEquals("帮我", MemoryRules.KEY_HELP);
    }

    @Test
    public void replies() {
        assertEquals("好的，我已经记住你的称呼了。以后我会一直用这个方式叫你。",
                MemoryRules.replyNameRemembered());
        assertEquals("这个我记住了。以后聊天和学习的时候，我会按你的偏好来调整。",
                MemoryRules.replyPreferenceRemembered());
        assertEquals("没问题。你先告诉我今天想学什么，我可以把它拆成几步，一边讲一边陪你练。",
                MemoryRules.replyLearningOffered());
        assertEquals("我记得你之前提到过：喜欢喝美式。我们可以接着这个话题继续。",
                MemoryRules.replyContinueMemory("喜欢喝美式"));
        assertEquals("我在听。你继续说，我会尽量记住你提到的重点，不会聊着聊着就忘。",
                MemoryRules.replyListening());
        assertTrue(MemoryRules.PATTERN_IDENTITY.contains("学生"));
    }
}