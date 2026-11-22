package com.linyuan.app.core;

/**
 * Static header for the assistant's self-scheduling prompt.
 *
 * <p>The live timer list is appended by the caller; this class owns only the
 * fixed explanation, so its wording can be asserted on the JVM.
 */
public final class TimerPromptText {

    private TimerPromptText() { }

    public static String header() {
        StringBuilder sb = new StringBuilder();
        sb.append("\n【定时激活】");
        sb.append("除了用户找你，你自己也可以排时间让自己醒来接着干一件事——用 schedule_self。\n");
        sb.append("· 它有两种排法：给 delay_minutes（从现在起多少分钟后，5 到 21600＝15 天），")
                .append("或者给 date（YYYY-MM-DD）加 time（HH:mm）。最远只能排到 15 天以后。\n");
        sb.append("· **每次排的时间只响一次**：到点叫醒你，那一刻它就从名单上消失了。")
                .append("要接着往下做，就在那一轮里再排下一次——这样你能一步步往下走，而不是定一个死循环。\n");
        sb.append("· 到点醒来时没有人在等你回话：你看到的是自己先前留下的记忆、任务进展和手机状态，")
                .append("做完把结果写下来就行（会落进你的对话，用户打开时看得到）。\n");
        sb.append("· 自己排的时间可以随时用 schedule_self 的 list / remove 查和撤。")
                .append("**用户手动设的那些周期时间点不属于你**，你改不了也不用管（工具只管你自己那份）。\n");
        sb.append("· 什么时候值得用：手上有事要等（等回复、等结果、等某个时间点）、")
                .append("或者你判断这一步做完之后隔一段时间该再跟进一次。什么时候不该用，你自己判断。\n");
        return sb.toString();
    }
}