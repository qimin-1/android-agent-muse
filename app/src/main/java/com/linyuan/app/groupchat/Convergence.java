package com.linyuan.app.groupchat;

import java.util.ArrayList;
import java.util.List;

/** 群聊收敛度：确定当前该探索、深化、收敛还是定稿。纯计数，不碰数据库和界面。 */
final class Convergence {

    int active;
    int confirmed;
    final List<String> notConfirmed = new ArrayList<>();

    int notConfirmedButSilent2;

    boolean done() {
        return active > 0 && confirmed == active;
    }

    boolean doneByDefault() {
        if (active <= 0 || confirmed >= active) return false;
        if (confirmed * 100 < active * 90) return false;
        return notConfirmedButSilent2 >= notConfirmed.size();
    }

    int phase(int budgetUsedPct) {
        if (budgetUsedPct >= 95) return 3;
        if (active <= 0 || confirmed == 0) return 0;
        if (confirmed * 100 < active * 50) return 1;
        if (confirmed * 100 < active * 80) return 2;
        return 3;
    }

    static String phaseName(int p) {
        switch (p) {
            case 1: return "深化";
            case 2: return "收敛";
            case 3: return "定稿";
            default: return "探索";
        }
    }

    static String phaseHint(int p) {
        switch (p) {
            case 1: return "已经有角色认可当前方案。继续细化执行细节、对方案挑错；你自己没有遗留异议时再确认。";
            case 2: return "过半数已确认。只处理遗留争议；认同就用 confirm_convergence 工具确认，不要开新话题。";
            case 3: return "只剩少数未确认或预算紧张。直接确认（confirm_convergence），或指出必须改的地方；不再展开。";
            default: return "把做什么、怎么做讨论清楚：充分发散、互相质疑，不要急着收口。";
        }
    }
}
