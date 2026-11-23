package com.linyuan.app.groupchat;

/**
 * 群聊讨论四个阶段的名字（r606 收口）。
 */
public final class GmPhaseText {

    private GmPhaseText() {
    }

    public static String phaseName(int phase) {
        switch (phase) {
            case 1: return "深化";
            case 2: return "收敛";
            case 3: return "定稿";
            default: return "探索";
        }
    }
}