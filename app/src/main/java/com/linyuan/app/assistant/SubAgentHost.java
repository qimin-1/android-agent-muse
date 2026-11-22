package com.linyuan.app.assistant;

import android.content.Context;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.tools.ToolHost;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 子智能体执行需要的宿主能力。MainActivity 实现它，子智能体运行器不再直接依赖 Activity 类型。
 */
public interface SubAgentHost extends ToolHost {

    Context context();

    JSONArray buildAssistantTools();

    AppSettings buildAssistantSettings(String model, String baseUrl, String apiKey, int thinkLevel);

    String buildAssistantPrompt(String queryText, String rolePrompt);

    String buildAssistantPrompt(String queryText);

    String buildAssistantSubAgentBlock(String agentId);

    String handleAllToolForAssistant(String name, JSONObject args) throws Exception;
}
