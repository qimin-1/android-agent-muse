package com.linyuan.app.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 「上下文用量」面板的数据计算：把实测的几项 token 拼成总量、剩余量与明细行。
 *
 * 纯算术，不碰 Android —— 面板只管画，口径全在这里，免得「合计」和「明细」两处各算一遍对不上。
 */
public final class TokenUsagePlan {

    /** 与 TokenUsagePanel 的四个配色角色一一对应。 */
    public static final int SYS = 0;
    public static final int TOOLS = 1;
    public static final int HIST = 2;
    public static final int USER = 3;

    private TokenUsagePlan() {
    }

    public static final class Row {
        public final String name;
        public final int tokens;
        public final int role;
        public final boolean sub;
        public final boolean note;

        Row(String name, int tokens, int role, boolean sub, boolean note) {
            this.name = name;
            this.tokens = tokens;
            this.role = role;
            this.sub = sub;
            this.note = note;
        }
    }

    public static final class Result {
        public int total;
        public int limit;
        public int remaining;
        public final List<Row> stack = new ArrayList<>();
        public final List<Row> rows = new ArrayList<>();
    }

    public static final class Input {
        public int sysTokens;
        public int awarenessTokens;
        public int toolsTokens;
        public int historyTokens;
        public int userTokens;
        public int longTermBlock;
        public int selfBlock;
        public int contextLimit;
        public boolean keywordOnlyKnowledge;
    }

    public static Result build(Input in) {
        Result r = new Result();
        if (in == null) return r;

        int limit = in.contextLimit > 0 ? in.contextLimit : 1000000;
        // 合计 = 实测四项相加；不用「上限相减」反推（反推会把没测的项算成剩余）
        int total = in.sysTokens + in.toolsTokens + in.historyTokens + in.userTokens;
        int otherSys = Math.max(0, in.sysTokens - in.longTermBlock - in.selfBlock - in.awarenessTokens);

        r.total = total;
        r.limit = limit;
        r.remaining = Math.max(0, limit - total);

        r.stack.add(new Row(TokenUsagePlanText.systemPrompt(), in.sysTokens, SYS, false, false));
        r.stack.add(new Row(TokenUsagePlanText.toolDefs(), in.toolsTokens, TOOLS, false, false));
        r.stack.add(new Row(TokenUsagePlanText.history(), in.historyTokens, HIST, false, false));
        r.stack.add(new Row(TokenUsagePlanText.thisMessage(), in.userTokens, USER, false, false));

        r.rows.add(new Row(TokenUsagePlanText.systemPrompt(), in.sysTokens, SYS, false, false));
        if (in.longTermBlock > 0) {
            r.rows.add(new Row(TokenUsagePlanText.longTermBlock(), in.longTermBlock, SYS, true, false));
        }
        if (otherSys > 0) {
            r.rows.add(new Row(TokenUsagePlanText.basePromptBlock(), otherSys, SYS, true, false));
        }
        if (in.awarenessTokens > 0) {
            r.rows.add(new Row(TokenUsagePlanText.awareness(), in.awarenessTokens, SYS, true, false));
        }
        if (in.selfBlock > 0) {
            r.rows.add(new Row(TokenUsagePlanText.selfBlock(), in.selfBlock, SYS, true, false));
        }
        r.rows.add(new Row(TokenUsagePlanText.toolDefs(), in.toolsTokens, TOOLS, false, false));
        r.rows.add(new Row(TokenUsagePlanText.history(), in.historyTokens, HIST, false, false));
        r.rows.add(new Row(TokenUsagePlanText.thisMessage(), in.userTokens, USER, false, false));
        if (in.keywordOnlyKnowledge) {
            r.rows.add(new Row(TokenUsagePlanText.keywordOnlyNote(), 0, SYS, true, true));
        }
        return r;
    }
}
