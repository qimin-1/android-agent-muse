package com.linyuan.app;

import com.linyuan.app.assistant.SubAgentRunner;
import com.linyuan.app.ui.TimerSheet;

import java.util.ArrayList;
import java.util.List;

/**
 * 把子 Agent 的运行中任务映射成定时弹窗的行（L-010 从 AssistantPanel 外提）。
 */
final class AsstTimerJobs {

    private AsstTimerJobs() { }

    static List<TimerSheet.JobInfo> collect() {
        List<TimerSheet.JobInfo> out = new ArrayList<>();
        for (SubAgentRunner.Job j : SubAgentRunner.jobs()) {
            TimerSheet.JobInfo info = new TimerSheet.JobInfo();
            info.who = j.sub == null ? "?" : j.sub.name;
            info.task = j.task;
            info.state = j.state;
            info.startedAt = j.startedAt;
            info.dueAt = j.dueAt;
            out.add(info);
        }
        return out;
    }
}