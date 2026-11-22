package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class GmToolRepliesTest {

    @Test
    public void pullExpertRepliesKeepJsonShape() {
        assertEquals("{\"success\":false,\"error\":\"name 参数不能为空，请填要拉回的专家名字\"}",
                GmToolReplies.pullEmptyName());
        assertEquals("{\"success\":false,\"error\":\"本次发言拉人过多（上限 5 位），只拉真正需要的\"}",
                GmToolReplies.pullLimit());
        assertEquals("{\"success\":true,\"message\":\"张三 已经在你要拉的名单里了\"}",
                GmToolReplies.pullAlready("张三"));
        assertEquals("{\"success\":true,\"message\":\"已安排把 张三"
                        + " 拉回讨论（从下一轮开始他会重新参与）。请继续按格式输出你的正式发言。\"}",
                GmToolReplies.pullScheduled("张三"));
    }

    @Test
    public void pullNotInListKeepsNameInsideBrackets() {
        assertEquals("{\"success\":false,\"error\":\"名单里没有叫「李四」的专家。"
                        + "只能用工具描述里列出的名字（他可能已经回来了，或本来就在讨论）\"}",
                GmToolReplies.pullNotInList("李四"));
    }

    @Test
    public void askUserRepliesAreExact() {
        assertEquals("{\"success\":false,\"error\":\"question 参数不能为空，请填写要问用户的完整问题文字\"}",
                GmToolReplies.askEmpty());
        assertEquals("{\"success\":false,\"error\":\"本轮提问过多（上限 8 条），只保留真正需要用户拍板的问题\"}",
                GmToolReplies.askLimit());
        assertEquals("{\"success\":true,\"message\":\"问题已记录，将汇总进询问稿统一问用户。"
                        + "发言里不用再写「【提问】」字样，请继续按格式输出正式发言。\"}",
                GmToolReplies.askRecorded());
    }

    @Test
    public void convergenceRepliesArePlainMessages() {
        assertEquals("当前环境不支持收敛确认（没有可用的群工具通道）",
                GmToolReplies.confirmUnsupported());
        assertEquals("收敛确认未返回结果", GmToolReplies.confirmNoResult());
    }

    @Test
    public void passRoundReplyMentionsInvisibility() {
        assertEquals("{\"success\":true,\"message\":\"已记为沉默轮次（其他角色看不到这条）。"
                        + "如果你其实有实质内容要补充，现在就在发言里写出来并不要调用本工具。\"}",
                GmToolReplies.passRecorded());
    }

    @Test
    public void reportRepliesAreExact() {
        assertEquals("{\"success\":false,\"error\":\"title 与 detail 不能同时为空，请说清你要反馈什么\"}",
                GmToolReplies.reportEmpty());
        assertEquals("{\"success\":false,\"error\":\"本轮反馈过多（上限 5 条），请只报最重要的\"}",
                GmToolReplies.reportLimit());
        assertEquals("{\"success\":true,\"message\":\"已记录，用户会在「💬 反馈」里看到。"
                        + "这**不会暂停讨论**，请继续按格式输出正式发言。\"}",
                GmToolReplies.reportRecorded());
    }

    @Test
    public void webToolRepliesAreExact() {
        assertEquals("该角色没有配置联网工具", GmToolReplies.webNotConfigured());
        assertEquals("{\"error\":\"已取消\"}", GmToolReplies.webCanceled());
    }
}