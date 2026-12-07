package com.linyuan.app;

import android.content.SharedPreferences;

import com.linyuan.app.ai.ReasoningNegotiator;

/** AssistantPanel 的配置与智能体文案（V3-018 从面板外提，键名与默认值不变）。 */
final class AsstPanelPrefs {

    static final String AGENT_MAIN = "main";

    static final String[][] AGENTS = {
            {AGENT_MAIN, AssistantText.agentMainName(), AssistantText.agentMainDesc()},
    };

    private AsstPanelPrefs() { }

    static void load(AssistantPanel p, SharedPreferences sp) {
        p.model = sp.getString("model", "");
        p.baseUrl = sp.getString("baseUrl", "");
        p.apiKey = sp.getString("apiKey", "");
        p.activeAgent = sp.getString("activeAgent", AGENT_MAIN);
        if (!agentExists(p.activeAgent)) {
            p.activeAgent = AGENT_MAIN;
        }
        // 面板的思考档位是它自己的（输入框上方那个按钮点开就能调滑杆）；
        // 从没设过时跟随主对话，避免新面板一上来就是错的档位。
        if (sp.contains("thinkLevel")) {
            p.thinkLevel = ReasoningNegotiator.clampLevel(sp.getInt("thinkLevel", p.thinkLevel));
        } else {
            p.thinkLevel = ReasoningNegotiator.clampLevel(p.act.effectiveGlobalThinkLevel());
            save(sp, p.model, p.baseUrl, p.apiKey, p.thinkLevel);
        }
    }

    static void save(SharedPreferences sp, String model, String baseUrl, String apiKey, int thinkLevel) {
        sp.edit()
                .putString("model", model == null ? "" : model)
                .putString("baseUrl", baseUrl == null ? "" : baseUrl)
                .putString("apiKey", apiKey == null ? "" : apiKey)
                .putInt("thinkLevel", thinkLevel)
                .apply();
    }

    static boolean agentExists(String id) {
        if (id == null) {
            return false;
        }
        for (String[] a : AGENTS) {
            if (a[0].equals(id)) {
                return true;
            }
        }
        return false;
    }

    static String agentName(String id) {
        for (String[] a : AGENTS) {
            if (a[0].equals(id)) {
                return a[1];
            }
        }
        return AGENTS[0][1];
    }

    static String callerName(String id) {
        if (id == null || id.trim().isEmpty()) {
            return AssistantText.unknownCaller();
        }
        for (String[] a : AGENTS) {
            if (a[0].equals(id)) {
                return a[1];
            }
        }
        return id;
    }

    static String rolePromptOf(SharedPreferences sp, String id) {
        return sp.getString("role_" + id, "");
    }

    static void saveRolePrompt(SharedPreferences sp, String id, String text) {
        sp.edit().putString("role_" + id, text == null ? "" : text.trim()).apply();
    }
    static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
