package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * 「确认发言顺序」列表的装配（V3-036 从 GroupChatManager 外提）。
 *
 * <p>待确认的排在前面、已确认的排在后面，未激活成员整个跳过；每行附带该成员最后一条
 * 发言的 seq，点行可直接跳过去。取 seq 用注入的查询器，便于在测试里脱离数据库。
 */
final class GmConfirmListOps {

    private GmConfirmListOps() { }

    /** 行文案 + 对应 seq + 待确认人数。 */
    static final class Plan {
        final List<String> labels = new ArrayList<String>();
        final List<Integer> seqs = new ArrayList<Integer>();
        int waiting;
    }

    interface SeqLookup {
        int lastSeq(long memberId);
    }

    static Plan build(List<AppDatabase.GmMember> members, List<String> notConfirmed, SeqLookup lookup) {
        Plan plan = new Plan();
        if (members == null) {
            return plan;
        }
        for (AppDatabase.GmMember m : members) {
            if (!m.active || notConfirmed.indexOf(m.name) < 0) {
                continue;
            }
            plan.waiting++;
            plan.labels.add(GmConfirmText.pending(m.name));
            plan.seqs.add(lookup.lastSeq(m.id));
        }
        for (AppDatabase.GmMember m : members) {
            if (!m.active || notConfirmed.indexOf(m.name) >= 0) {
                continue;
            }
            plan.labels.add(GmConfirmText.confirmed(m.name));
            plan.seqs.add(lookup.lastSeq(m.id));
        }
        return plan;
    }
}