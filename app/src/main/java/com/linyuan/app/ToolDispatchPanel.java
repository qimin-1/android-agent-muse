package com.linyuan.app;

import android.content.Context;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.assistant.AssistAutoRunner;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.PerceptionStore;
import com.linyuan.app.tools.AccessibilityToolHandler;
import com.linyuan.app.tools.AppControlToolHandler;
import com.linyuan.app.tools.BrowserToolHandler;
import com.linyuan.app.tools.DiaryToolHandler;
import com.linyuan.app.tools.DocumentToolHandler;
import com.linyuan.app.tools.FileManagerToolHandler;
import com.linyuan.app.tools.GroupReadToolHandler;
import com.linyuan.app.tools.HistoryToolHandler;
import com.linyuan.app.tools.IntentToolHandler;
import com.linyuan.app.tools.MapToolHandler;
import com.linyuan.app.tools.MemoryPlans;
import com.linyuan.app.tools.MemoryToolHandler;
import com.linyuan.app.tools.PhoneQueryToolHandler;
import com.linyuan.app.tools.WebLinkToolHandler;
import com.linyuan.app.tools.WebToolHandler;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 工具派发：总入口、意图/浏览器/地图/手机查询/历史/群读六个处理器链、应用控制与无障碍桥、
 * 记忆类工具与感知树（L-011 从 MainActivity 外提；宿主字段与工具走 {@code a.*}）。
 */
final class ToolDispatchPanel {

    private final MainActivity a;

    ToolDispatchPanel(MainActivity a) { this.a = a; }

    String handleAllTool(String name, JSONObject args, boolean assistant) throws Exception {
        if (WebToolHandler.handles(name)) {
            return WebToolHandler.handle(webTools(), name, args);
        }
        if ("get_device_status".equals(name) || "flashlight".equals(name)
                || "open_app".equals(name) || "make_call".equals(name)) {
            return a.handleSystemTool(name, args);
        }
        if ("read_photos".equals(name) || "set_volume".equals(name) || "set_brightness".equals(name)
                || "set_dnd".equals(name) || "set_alarm".equals(name) || "list_apps".equals(name)
                || "read_sms".equals(name) || "list_contacts".equals(name) || "read_calendar".equals(name)
                || "add_calendar_event".equals(name)
                || "get_system_info".equals(name)) {
            return a.handlePhoneTool(name, args);
        }
        if ("accessibility".equals(name)) {
            return handleAccessibilityTool(args);
        }
        if ("tap_script".equals(name)) {
            return a.handleTapScriptTool(args);
        }
        if ("app_control".equals(name)) {
            return handleAppControlTool(args);
        }
        if (a.DSH_TOOL.equals(name)) {
            return a.handleDshTool(args);
        }
        if (FileManagerToolHandler.handles(name)) {
            return FileManagerToolHandler.handle(a.fileManagerTools(), args);
        }
        if ("create_task".equals(name) || "list_tasks".equals(name) || "manage_task".equals(name)) {
            return a.handleTaskTool(name, args);
        }
        if (DiaryToolHandler.handles(name)) {
            return DiaryToolHandler.handle(a.diaryTools(), args);
        }
        if (WebLinkToolHandler.handles(name)) {
            return WebLinkToolHandler.handle(a.webLinkTools(), args);
        }
        if ("schedule_self".equals(name)) {
            return AssistAutoRunner.runScheduleTool(a, args);
        }
        return handleMiscTool(name, args, assistant);
    }

    private String handleAppControlTool(JSONObject args) throws Exception {
        return AppControlToolHandler.handle(appControlTools(), args);
    }

    private AppControlToolHandler.Host appControlTools() {
        return new AppControlToolHandler.Host() {
            public android.content.Context context() { return a; }

            public com.linyuan.app.core.AppSettings settings() { return a.settings; }

            public void runOnUi(Runnable r) { a.runOnUiThread(r); }

            public void startCallIfIdle() {
                a.runOnUiThread(() -> {
                    if (!a.callSession().isActive()) a.callSession().toggle();
                });
            }

            public void endCallIfActive() {
                a.runOnUiThread(() -> {
                    if (a.callSession().isActive()) a.callSession().toggle();
                });
            }

            public void newChat() { a.runOnUiThread(a::startNewChat); }

            public void switchTab(int tab) {
                a.runOnUiThread(() -> a.switchTab(tab));
            }

            public void showHistory() {
                a.runOnUiThread(() -> {
                    if (a.isFinishing() || a.isDestroyed()) return;
                    a.showHistoryPanel();
                });
            }

            public String maskKey(String key) { return a.maskKey(key); }

            public boolean applySetting(String key, String value) {
                return a.applySettingByKey(key, value);
            }
        };
    }

    private String handleAccessibilityTool(JSONObject args) throws Exception {
        return AccessibilityToolHandler.handle(accessibilityTools(), args);
    }

    private AccessibilityToolHandler.Host accessibilityTools() {
        return new AccessibilityToolHandler.Host() {
            public android.content.Context context() { return a; }

            public boolean imeTypingEnabled() { return a.settings.imeTypingEnabled; }

            public boolean imeInstalled() { return LinYuanImeService.isEnabledInSystem(a); }

            public String typeViaIme(String input, int speed, boolean send) {
                return a.typeViaImeChannel(input, speed, send);
            }
        };
    }

    WebToolHandler.Host webTools() {
        return new WebToolHandler.Host() {
            public JSONArray searchWeb(String query, String freshness) throws Exception {
                return AiClient.searchWebPublic(a.settings, query, freshness);
            }

            public String fetchUrl(String url, int offset, int maxChars) throws Exception {
                return AiClient.fetchUrlText(a.settings, url, offset, maxChars);
            }

            public String nowText() { return AiClient.nowText(); }
        };
    }

    private HistoryToolHandler.Host historyTools(final boolean assistant) {
        return new HistoryToolHandler.Host() {
            public Context context() { return a; }

            public AppDatabase db() { return a.db; }

            public boolean assistant() { return assistant; }

            public int searchLimit() { return a.settings.memorySearchLimit; }

            public void rememberSearch(String snapshot) { a.lastSearchSessionResults = snapshot; }
        };
    }

    String handleMiscTool(String name, JSONObject args, boolean assistant) throws Exception {
        String delegated = handleDelegatedTool(name, args, assistant);
        if (delegated != null) return delegated;

        if ("save_document".equals(name)) {
            return DocumentToolHandler.handle(a.documentTools(), args);
        }

        String memory = handleMemoryMiscTool(name, args, assistant);
        if (memory != null) return memory;

        // 感知树（用户 2026-10-13 要求）：手机档案树。两侧都用全套。
        if ("perception".equals(name)) {
            return PerceptionStore.handleTool(a.db, args);
        }
        return a.toolErr(com.linyuan.app.core.ToolReplyText.unknownTool());
    }

    private String handleDelegatedTool(String name, JSONObject args, boolean assistant) throws Exception {
        if (IntentToolHandler.handles(name)) {
            return IntentToolHandler.handle(a.intentTools(), name, args);
        }

        if (BrowserToolHandler.handles(name)) {
            return BrowserToolHandler.handle(a.browserTools(), name, args);
        }

        if (MapToolHandler.handles(name)) {
            return MapToolHandler.handle(a.mapTools(), name, args);
        }

        if (PhoneQueryToolHandler.handles(name)) {
            return PhoneQueryToolHandler.handle(a.phoneQueryTools(), name, args);
        }

        if (HistoryToolHandler.handles(name)) {
            return HistoryToolHandler.handle(historyTools(assistant), name, args);
        }

        if (GroupReadToolHandler.handles(name)) {
            return GroupReadToolHandler.handle(a.groupReadTools(), name, args);
        }
        return null;
    }

    private String handleMemoryMiscTool(String name, JSONObject args, boolean assistant) throws Exception {
        if ("manage_memory".equals(name)) {

            // 2026-10-13 用户要求：主对话恢复这个工具——查看/修改/删除随时可用，新增只在用户
            // 点名要求时用（由工具描述与提示词约束，不靠"不给工具"）。通话中的旧禁令也一并去掉：
            // 整理模型只读聊天记录、看不到当场从屏幕读到的内容，而用户会当场说"帮我存下这个号码"；
            // 且写库现在是纯本地插入，不再有额外的模型调用。
            // 不能走 storeFor(…, false)：它对非助手侧恒定返回 "memory"
            //（那是给注入用的语义），主对话侧由 MemoryPlans.manage 按 target 直接定 store。
            return MemoryToolHandler.manage(a.memoryTools(),
                    MemoryPlans.manage(assistant,
                            args.optString("target", ""),
                            args.optString("category", ""),
                            a.longTermBudget(), a.assistantPartitionBudget(),
                            a.settings.selfStoreBudgetTokens),
                    args);
        }

        if ("self_note".equals(name)) {

            // 同 manage_memory：只有助手侧有这本笔记，主对话清单里没有它。
            if (!assistant) {
                return a.toolErr(com.linyuan.app.core.ToolReplyText.noteNotInMainChat());
            }
            return MemoryToolHandler.manage(a.memoryTools(),
                    MemoryPlans.selfNote(args.optString("category", "").trim(),
                            a.settings.selfStoreBudgetTokens),
                    args);
        }

        // 记忆库只读查看（助手专属；用户 2026-10-13 定：助手能看用户侧记忆、不能改）。
        // 实现上只有"读"这一条路——没有任何写分支，只读保证不靠调用方自律。
        if ("read_memory_library".equals(name)) {
            if (!assistant) return a.toolErr(com.linyuan.app.core.ToolReplyText.memoryLibraryAssistantOnly());
            return MemoryToolHandler.readLibrary(a.memoryTools(), args);
        }
        return null;
    }

}
