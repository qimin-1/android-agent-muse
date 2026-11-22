package com.linyuan.app.groupchat;

/** 群聊失败/反馈通知的角色、正文与卡片提示文案。 */
final class GmNotifyText {

    private GmNotifyText() { }

    static String failureBody(String why, String cardTip) {
        return why + "\n" + cardTip;
    }

    static String feedbackRole(String name, int count) {
        return name + (count > 1 ? " 等 " + count + " 条反馈" : " 反馈");
    }

    static String feedbackBody(String firstTitle) {
        return firstTitle + "\n（在群聊列表点「💬 反馈」查看）";
    }

    static String doneTitle() {
        return "讨论已结束，回来看结论";
    }
}