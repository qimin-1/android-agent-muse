package com.linyuan.app.tools;

import java.util.ArrayList;
import java.util.List;

/**
 * 子智能体工具目录与授权边界。
 *
 * <p>只放数据和纯判断，不碰 UI、网络和存储；改这里会直接影响"谁能用哪些工具"，
 * 所以单独成类，并有一组纯 JVM 单测兜底。
 */
public final class SubAgentToolCatalog {

    private SubAgentToolCatalog() { }

    public static final String[][] TOOL_CATALOG = {
            {"web_search", "联网搜索", "网络"},
            {"fetch_url", "抓取网页正文", "网络"},
            {"browser_open", "打开网址", "浏览器"},
            {"browser_search", "在搜索引擎里搜", "浏览器"},
            {"browser_read", "读当前网页正文", "浏览器"},
            {"browser_click", "点网页上的链接或按钮", "浏览器"},
            {"browser_links", "列出页面可点项", "浏览器"},
            {"browser_type", "在网页输入框里打字", "浏览器"},
            {"browser_back", "网页后退", "浏览器"},
            {"browser_close", "关掉内置浏览器", "浏览器"},
            {"get_device_status", "看设备状态（电量/网络等）", "设备"},
            {"get_system_info", "看系统信息", "设备"},
            {"phone_status", "看手机状态", "设备"},
            {"list_apps", "列出已装应用", "设备"},
            {"read_sms", "读短信", "设备"},
            {"list_contacts", "查联系人", "设备"},
            {"read_calendar", "读日历", "设备"},
            {"read_photos", "看相册照片", "设备"},
            {"read_phone_history", "读通话记录", "设备"},
            {"take_screenshot", "截屏", "设备"},
            {"media_control", "控制媒体播放", "设备"},
            {"flashlight", "开关手电筒", "设备"},
            {"set_volume", "调音量", "设备"},
            {"set_brightness", "调亮度", "设备"},
            {"set_dnd", "开关免打扰", "设备"},
            {"set_alarm", "设闹钟", "设备"},
            {"add_calendar_event", "加日历日程", "设备"},
            {"open_app", "打开应用", "设备"},
            {"open_maps_app", "调起地图 App", "设备"},
            {"make_call", "打电话", "设备"},
            {"send_sms", "发短信", "设备"},
            {"contacts", "通讯录相关", "设备"},
            {"accessibility", "按无障碍操作界面", "操作"},
            {"tap_script", "按脚本点击", "操作"},
            {"app_control", "控制应用", "操作"},
            {"file_manager", "读写文件", "文件"},
            {"save_document", "存文档", "文件"},
            {"generate_image", "生成图片", "生成"},
            {"list_image_models", "列出画图模型", "生成"},
            {"map_open", "地图上显示位置", "地图"},
            {"map_search", "按关键词找地点", "地图"},
            {"map_route", "路线规划", "地图"},
            {"map_navigate", "开始导航", "地图"},
            {"map_locate", "定位当前位置", "地图"},
            {"map_weather", "查天气", "地图"},
            {"map_layer", "切换地图图层", "地图"},
            {"map_stop", "停止导航", "地图"},
            {"map_close", "关掉地图", "地图"},
            {"create_task", "创建定时任务", "任务"},
            {"list_tasks", "列出定时任务", "任务"},
            {"manage_task", "暂停/恢复/取消任务", "任务"},
            {"manage_memory", "读写长期记忆", "记忆"},
            {"self_note", "写自我笔记", "记忆"},
            {"read_memory_library", "查看用户侧记忆库（只读）", "记忆"},
            {"perception", "感知树（手机档案树）", "记忆"},
            {"search_sessions", "翻自己的聊天记录", "隐私"},
            {"list_group_rooms", "列出群聊房间", "隐私"},
            {"read_group_chat", "读群聊内容", "隐私"},
            {"schedule_self", "设置自己的触发时间", "定时"},
    };

    public static final String[] ASST_ONLY_GROUPS = {"记忆", "隐私", "定时"};

    /**
     * 主对话专属的工具（主助手侧一律不给）。
     *
     * <p>用户 2026-10-17 定案：定时任务三件套从主助手**剥离**（不是禁用）。
     * 区别在于——定时激活（schedule_self）到点是"叫醒一个有判断力的助手"，
     * 它可以自己决定干什么、怎么干、派谁去干；定时任务（create_task）到点只能照着一条
     * 写死的指令垂直执行。两者不是一回事，不一样的东西不该给同一个人同时用。
     * 主助手要排时间就用 schedule_self，不要用这套。
     */
    public static final String[] MAIN_CHAT_ONLY_TOOLS = {
            // 定时任务三件套：到点只能照一条写死的指令垂直跑，那是主对话那套（用户 2026-10-17 剥离）
            "create_task", "list_tasks", "manage_task",
            // 内置浏览器 8 件套：要有人看着（主对话里用户能看见网页在动）；主助手无人值守跑，
            // 浏览器没人看，联网搜索已经够用（用户 2026-10-17 剥离）
            "browser_open", "browser_search", "browser_read", "browser_click",
            "browser_links", "browser_type", "browser_back", "browser_close",
            // 用户自己那一排网页入口：只有主对话能读写（助手/子智能体碰它没有意义）
            "web_link",
    };

    /** 屏幕操作类工具：一台手机同一时刻只能有一个无障碍操作者，
     *  两个人同时驱动会互相抢焦点、抢输入框，谁都干不成。
     *  所以这类工具是独占的，第二个带它的子智能体不许建。*/
    public static final String[] SCREEN_TOOLS = {"accessibility", "tap_script"};

    public static boolean isMainChatOnly(String tool) {
        if (tool == null) return false;
        for (String t : MAIN_CHAT_ONLY_TOOLS) if (t.equals(tool)) return true;
        return false;
    }

    public static boolean isScreenTool(String tool) {
        if (tool == null) return false;
        for (String s : SCREEN_TOOLS) if (s.equals(tool)) return true;
        return false;
    }

    public static boolean usesScreenTools(List<String> tools) {
        if (tools == null) return false;
        for (String s : tools) if (isScreenTool(s)) return true;
        return false;
    }

    public static boolean asstOnly(String tool) {
        for (String group : ASST_ONLY_GROUPS) {
            for (String[] row : TOOL_CATALOG) {
                if (row[0].equals(tool) && row[2].equals(group)) return true;
            }
        }
        return false;
    }

    /**
     * 可以勾选的工具清单。
     *
     * <p>forSubAgent=true  = 能授权给子智能体（排掉助手专属的记忆/隐私/定时）；
     * forSubAgent=false = 主助手自己能用的（排掉主对话专属的定时任务三件套）。
     */
    public static List<String> grantableNames(boolean forSubAgent) {
        List<String> out = new ArrayList<>();
        for (String[] row : TOOL_CATALOG) {
            if (forSubAgent && asstOnly(row[0])) continue;
            if (!forSubAgent && isMainChatOnly(row[0])) continue;
            out.add(row[0]);
        }
        return out;
    }

    public static String toolLabel(String name) {
        if (name == null) return "";
        for (String[] row : TOOL_CATALOG) {
            if (row[0].equals(name)) return row[1];
        }
        return name;
    }

    public static boolean knownTool(String name) {
        if (name == null) return false;
        for (String[] row : TOOL_CATALOG) {
            if (row[0].equals(name)) return true;
        }
        return false;
    }

    public static String toolsText(List<String> granted) {
        if (granted == null || granted.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String t : granted) {
            if (sb.length() > 0) sb.append("、");
            sb.append(toolLabel(t));
        }
        return sb.toString();
    }
}
