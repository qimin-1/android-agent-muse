package com.linyuan.app;

import android.content.Context;
import android.content.SharedPreferences;

import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.tools.SubAgentToolCatalog;

import java.util.ArrayList;
import java.util.List;

/** 主助手的工具授权（r627 从 AssistantPanel 外提：默认清单、读写与"主动取消"记忆）。 */
final class AsstToolGrants {

    private AsstToolGrants() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(AssistantPanel.PREFS, Context.MODE_PRIVATE);
    }

    static List<String> mainGranted(Context c) {
        String raw = prefs(c).getString("mainTools", "");
        // 定时任务三件套 2026-10-17 从主助手剥离：老 prefs 里存着也要排掉，不然它还拿得到
        {
            List<String> cleaned = new ArrayList<>();
            for (String t : SubAgentStore.subList(raw)) {
                if (!SubAgentToolCatalog.isMainChatOnly(t)) {
                    cleaned.add(t);
                }
            }
            if (cleaned.size() != SubAgentStore.subList(raw).size()) {
                StringBuilder sb = new StringBuilder();
                for (String t : cleaned) {
                    if (sb.length() > 0) {
                        sb.append(",");
                    }
                    sb.append(t);
                }
                prefs(c).edit().putString("mainTools", sb.toString()).apply();
                raw = sb.toString();
            }
        }
        List<String> l = SubAgentStore.subList(raw);
        if (l.isEmpty()) {
            l.addAll(defaults());
        } else {
            // 老用户存的是旧列表：新加的工具（比如第一三九轮的 schedule_self）
            // 不在里面，不补的话他永远拿不到。这里按"清单里新出现的一律补上"处理，
            // 用户在工具授权里**主动取消勾选**的则尊重他的选择（记在 mainToolsOff）。
            List<String> off = SubAgentStore.subList(prefs(c).getString("mainToolsOff", ""));
            for (String t : defaults()) {
                if (!l.contains(t) && !off.contains(t)) {
                    l.add(t);
                }
            }
        }
        return l;
    }

    /** 工具授权弹窗保存时调用：把"这次没勾的"记下来，别在下次读取时又给补回来。 */
    static void saveGranted(Context c, List<String> sel) {
        StringBuilder sb = new StringBuilder();
        for (String t : sel) {
            if (sb.length() > 0) {
                sb.append(",");
            }
            sb.append(t);
        }
        StringBuilder off = new StringBuilder();
        for (String t : defaults()) {
            if (!sel.contains(t)) {
                if (off.length() > 0) {
                    off.append(",");
                }
                off.append(t);
            }
        }
        prefs(c).edit()
                .putString("mainTools", sb.toString())
                .putString("mainToolsOff", off.toString())
                .apply();
    }

    static List<String> defaults() {
        return SubAgentToolCatalog.grantableNames(false);
    }
}