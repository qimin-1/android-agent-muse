package com.linyuan.app.tools;

import org.json.JSONObject;

/**
 * 工具执行需要的宿主能力。MainActivity 实现它，工具层不再直接依赖 Activity。
 */
public interface ToolHost {

    static boolean isSubAgentTool(String name) {
        return "call_subagent".equals(name) || "manage_subagent".equals(name);
    }

    String handleAllToolForAssistant(String name, JSONObject args) throws Exception;

    String handleSubAgentTool(String agentId, JSONObject args);

    String handleManageSubAgent(String agentId, JSONObject args);
}
