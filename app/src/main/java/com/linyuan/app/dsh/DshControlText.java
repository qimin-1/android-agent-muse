package com.linyuan.app.dsh;

/**
 * 电脑端（DSH）控制面的全部固定文案（r508 收口）。
 *
 * <p>四块：配对入口与连接状态标签、状态弹窗与控制面板、插件/设置只读清单、任务卡/详情与审批弹窗。
 * 危险操作（断开配对、放行一次）的标题与说明也在这里，改字必须同步改测试。
 */
public final class DshControlText {

    private DshControlText() {
    }

    // ==== 配对入口 / 连接状态 ====

    public static String pairTitle() {
        return "连接电脑";
    }

    public static String pairMessage(String baseUrl) {
        return "扫一下电脑 dsh 设置页里的二维码，就能把任务交给笔记本上的智能体。\n\n"
                + "只走公网 HTTPS（" + baseUrl + "）。";
    }

    public static String pairAction() {
        return "去扫码";
    }

    public static String stateLabel(String state) {
        switch (state == null ? "" : state) {
            case "connected":
                return "已连接";
            case "connecting":
                return "正在连接";
            case "disconnected":
                return "已断开（自动重连中）";
            case "revoked":
                return "配对已失效";
            case "unpaired":
                return "未配对";
            case "disabled":
                return "已关闭";
            case "error":
                return "连接出错";
            default:
                return "未启动";
        }
    }

    // ==== 状态弹窗 ====

    public static String statusTitle() {
        return "💻 电脑端 dsh";
    }

    public static String settingsButton() {
        return "电脑设置";
    }

    public static String reconnectButton() {
        return "重新连接";
    }

    public static String repairButton() {
        return "重新配对";
    }

    public static String unpairLabel() {
        return "断开并忘记电脑";
    }

    public static String serverHead() {
        return "服务器：";
    }

    /** 有显示名时写成「名字（地址）」，没有就只写地址。 */
    public static String serverLine(String name, String baseUrl) {
        return name.isEmpty() ? baseUrl : name + "（" + baseUrl + "）";
    }

    public static String deviceHead() {
        return "\n设备：";
    }

    public static String connectionHead() {
        return "\n连接：";
    }

    public static String detailWrap(String detail) {
        return "（" + detail + "）";
    }

    public static String convUnbound() {
        return "\n当前对话：还没绑定（第一次发任务时自动建电脑会话）";
    }

    public static String convBound(String shortSid) {
        return "\n当前对话：已绑定 " + shortSid;
    }

    public static String statusFooter() {
        return "\n\n任务在这个对话里以卡片显示；电脑端要审批的操作会弹通知，只由手机处理。";
    }

    public static String reconnecting() {
        return "正在重新连接电脑…";
    }

    public static String unpairMessage() {
        return "会删除手机上的配对令牌，并停止后台连接。电脑端的这台设备记录需要你在电脑设置页里撤销。";
    }

    public static String unpairAction() {
        return "断开";
    }

    public static String unpairedToast() {
        return "已断开电脑";
    }

    public static String unknownSession() {
        return "（未知会话）";
    }

    public static String ellipsis() {
        return "…";
    }

    // ==== 控制面板 ====

    public static String controlTitle() {
        return "🎛 电脑设置";
    }

    public static String loading() {
        return "读取中…";
    }

    public static String controlHint() {
        return "模型和思考强度改的是当前对话绑定的电脑会话；专家角色对之后新建的电脑会话生效。";
    }

    public static String modelButton() {
        return "模型 / 思考";
    }

    public static String presetButton() {
        return "专家角色";
    }

    public static String inventoryButton() {
        return "插件 / 设置";
    }

    public static String refreshButton() {
        return "刷新";
    }

    // ==== 状态装载 ====

    public static String readFailed(String error) {
        return "读取失败：" + (error == null || error.isEmpty() ? "电脑端没有响应" : error);
    }

    public static String modelUnknown() {
        return "模型：未知";
    }

    public static String modelLine(String provider, String model) {
        return "模型：" + provider + " / " + model;
    }

    public static String effortSuffix(String effort) {
        return " · 思考 " + effort;
    }

    public static String catalogLine(String provider, String model) {
        return "\n默认：" + provider + " / " + model;
    }

    public static String convNoBinding() {
        return "\n当前对话还没绑定电脑会话（先发一个任务）";
    }

    public static String sessionLine(String shortSid) {
        return "\n会话：" + shortSid;
    }

    public static String presetSuffix(String preset) {
        return " · 角色 " + preset;
    }

    public static String presetsLine(String preferred, String defaultPreset, int count) {
        return "\n专家角色：" + (preferred.isEmpty() ? "跟随默认" : preferred)
                + "（默认 " + defaultPreset + "，共 " + count + " 个）";
    }

    public static String pluginsLine(int count) {
        return "\n插件：" + count + " 个";
    }

    // ==== 插件 / 设置清单 ====

    public static String inventoryTitle() {
        return "插件与设置";
    }

    public static String pluginsFailed(String error) {
        return "插件读取失败：" + error + "\n\n";
    }

    public static String pluginsHead(int total, int enabled) {
        return "插件 " + total + " 个（启用 " + enabled + "）\n";
    }

    public static String settingsFailed(String error) {
        return "设置读取失败：" + error;
    }

    public static String namespacesHead(int count) {
        return "设置命名空间 " + count + " 组";
    }

    public static String writableSuffix(boolean writable) {
        return writable ? "（电脑端可写）\n" : "（电脑端只读）\n";
    }

    public static String settingsFooter() {
        return "\n\n首版这里只读；要改具体项，去电脑端设置页，或让我下发任务让电脑端 agent 改。";
    }

    // ==== 任务卡 / 详情 ====

    public static String taskStatusLabel(String status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case "queued":
                return "待发送";
            case "running":
                return "执行中";
            case "done":
                return "已完成";
            case "error":
                return "失败";
            case "cancelled":
                return "已取消";
            default:
                return status;
        }
    }

    public static String taskDetailTitle(String title) {
        return "💻 " + (title == null ? "电脑任务" : title);
    }

    public static String metaStatus() {
        return "状态：";
    }

    public static String metaCreated() {
        return "\n发起：";
    }

    public static String metaSession() {
        return "\n电脑会话：";
    }

    public static String metaTask() {
        return "\n电脑任务：";
    }

    public static String promptHead() {
        return "发给电脑的指令\n";
    }

    // ==== 审批弹窗 ====

    public static String approvalUnknownTool() {
        return "未知操作";
    }

    public static String approvalTitle() {
        return "🛡 电脑请求审批";
    }

    public static String approvalBody(String tool, String reason) {
        return "操作：" + tool + (reason.isEmpty() ? "" : "\n" + reason)
                + "\n\n允许只生效这一次；不处理的话 30 分钟后自动拒绝。";
    }

    public static String allowOnce() {
        return "允许这一次";
    }

    public static String deny() {
        return "拒绝";
    }

    public static String approvalNotSent() {
        return "电脑连接断了，审批没发出去";
    }

    public static String approvalSendFailed() {
        return "审批发送失败";
    }

    public static String approvalAnswer(String decision) {
        return "allowed-once".equals(decision) ? "已允许这一次" : "已拒绝";
    }

    // ==== 广播 ====

    public static String revokedToast(String detail) {
        return detail == null || detail.isEmpty() ? "电脑端配对被移除了，请重新扫码" : detail;
    }

    public static String registerFailed(String msg) {
        return "注册广播失败: " + msg;
    }
}