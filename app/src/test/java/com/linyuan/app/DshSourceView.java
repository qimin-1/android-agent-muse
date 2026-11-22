package com.linyuan.app;

/**
 * 只给结构测试用：把第 339 轮搬进 {@code dsh/DshControl} 后按 Host 注入改写的源码，逆向归一成
 * 搬移前的写法，好让 r196/r197/r198 那几份逐字断言继续盯同一段逻辑。
 *
 * <p>这里列出的每一条替换都必须与 r339 抽取脚本里的正向改写一一对应；任何一边漏改，
 * 对应的结构测试会立刻红。
 */
final class DshSourceView {

    private DshSourceView() { }

    static String denorm(String text) {
        String t = text;
        t = t.replace("host.context().registerReceiver(", "registerReceiver(");
        t = t.replace("host.context().unregisterReceiver(", "unregisterReceiver(");
        t = t.replace("new DshPickers(pickersHost())", "new DshPickers(dshPickerHost())");
        t = t.replace("host.startPairing()", "startActivity(new Intent(this, DshPairActivity.class))");
        t = t.replace("host.postDelayed(", "callScroll.postDelayed(");
        t = t.replace("host.scrollToBottom()", "scrollToBottom(callScroll)");
        t = t.replace("host.scrollToMessage(", "scrollToMessage(");
        t = t.replace("host.sendTask(", "sendDshTaskInternal(");
        t = t.replace("host.refreshChat(", "refreshDshChat(");
        t = t.replace("host.formatMessageTime(", "formatMessageTime(");
        t = t.replace("host.conversationId()", "currentConversationId");
        t = t.replace("host.jsonText(", "jsonText(");
        t = t.replace("host.dshRpc(", "dshRpc(");
        t = t.replace("host.db().", "db.");
        t = t.replace("host.toast(", "toast(");
        t = t.replace("host.dp(", "dp(");
        t = t.replace("host.col(", "col(");
        t = t.replace("host.activity()", "this");
        t = t.replace("host.context()", "this");
        return t;
    }
}