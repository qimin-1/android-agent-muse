package com.linyuan.app.data;

/**
 * 从用户原话里抽长期记忆的规则表（r545 收口）。
 *
 * <p>左边是 12 条正则（把「我叫/我喜欢/我最近在学」等句式抽成一条记忆），中间是记忆分类与
 * 落库前缀，右边是兜底回复的触发词与句子。正则和分类是**数据**：调顺序、加句式都在这里改。
 */
public final class MemoryRules {

    private MemoryRules() {
    }

    // ==== 抽取用的正则（必须带一个捕获组） ====

    public static final String PATTERN_NAME = "我叫([\\u4e00-\\u9fa5A-Za-z]{1,20})";

    public static final String PATTERN_CALL_ME = "请叫我([\\u4e00-\\u9fa5A-Za-z]{1,20})";

    public static final String PATTERN_IDENTITY =
            "我是([\\u4e00-\\u9fa5]{0,20}?(?:学生|老师|程序员|工程师|医生|护士|妈妈|爸爸|上班族|创业者|老板))";

    public static final String PATTERN_LIKE = "我喜欢([\\u4e00-\\u9fa5A-Za-z0-9，,、 ]{2,40})";

    public static final String PATTERN_DISLIKE = "我不喜欢([\\u4e00-\\u9fa5A-Za-z0-9，,、 ]{2,40})";

    public static final String PATTERN_HATE = "我讨厌([\\u4e00-\\u9fa5A-Za-z0-9，,、 ]{2,40})";

    public static final String PATTERN_WANT_LEARN = "我想学([\\u4e00-\\u9fa5A-Za-z0-9，,、 ]{2,60})";

    public static final String PATTERN_RECENT_LEARN = "我最近在学([\\u4e00-\\u9fa5A-Za-z0-9，,、 ]{2,60})";

    public static final String PATTERN_GOAL = "我的目标是([\\u4e00-\\u9fa5A-Za-z0-9，,、 ]{2,60})";

    public static final String PATTERN_WORK = "我在([\\u4e00-\\u9fa5A-Za-z0-9，,、 ]{2,30}?)工作";

    public static final String PATTERN_DONT_FORGET = "别忘了([\\u4e00-\\u9fa5A-Za-z0-9，,、 ]{4,60})";

    public static final String PATTERN_REMEMBER = "记住([\\u4e00-\\u9fa5A-Za-z0-9，,、 ]{4,60})";

    // ==== 记忆分类 ====

    public static final String CAT_NAME = "称呼";

    public static final String CAT_IDENTITY = "身份";

    public static final String CAT_PREFERENCE = "偏好";

    public static final String CAT_LEARNING = "学习";

    public static final String CAT_GOAL = "目标";

    public static final String CAT_WORK = "工作方式";

    public static final String CAT_IMPORTANT = "重要";

    // ==== 落库前缀 ====

    public static final String PREFIX_NAME = "用户称呼：";

    public static final String PREFIX_IDENTITY = "用户身份：";

    public static final String PREFIX_LIKE = "偏好：";

    public static final String PREFIX_DISLIKE = "不喜欢：";

    public static final String PREFIX_LEARN_GOAL = "学习目标：";

    public static final String PREFIX_RECENT_LEARN = "最近学习：";

    public static final String PREFIX_GOAL = "目标：";

    public static final String PREFIX_WORK = "工作：";

    public static final String PREFIX_IMPORTANT = "重要事项：";

    // ==== 兜底回复的触发词 ====

    public static final String SAY_NAME = "我叫";

    public static final String CALL_ME = "请叫我";

    public static final String KEY_LIKE = "喜欢";

    public static final String KEY_DISLIKE = "不喜欢";

    public static final String KEY_HATE = "讨厌";

    public static final String KEY_WANT_LEARN = "想学";

    public static final String KEY_TEACH = "教";

    public static final String KEY_HOW_LEARN = "怎么学";

    public static final String KEY_HELP = "帮我";

    // ==== 兜底回复 ====

    public static String replyNameRemembered() {
        return "好的，我已经记住你的称呼了。以后我会一直用这个方式叫你。";
    }

    public static String replyPreferenceRemembered() {
        return "这个我记住了。以后聊天和学习的时候，我会按你的偏好来调整。";
    }

    public static String replyLearningOffered() {
        return "没问题。你先告诉我今天想学什么，我可以把它拆成几步，一边讲一边陪你练。";
    }

    public static String replyContinueMemory(String firstMemory) {
        return "我记得你之前提到过：" + firstMemory + "。我们可以接着这个话题继续。";
    }

    public static String replyListening() {
        return "我在听。你继续说，我会尽量记住你提到的重点，不会聊着聊着就忘。";
    }
}