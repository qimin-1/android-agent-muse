package com.linyuan.app.dsh;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 电脑端（DSH）控制面固定文案的精确值（r508 收口）。 */
public class DshControlTextTest {

    @Test
    public void pairAndStateLabelsAreExact() {
        assertEquals("连接电脑", DshControlText.pairTitle());
        assertEquals("扫一下电脑 dsh 设置页里的二维码，就能把任务交给笔记本上的智能体。\n\n"
                + "只走公网 HTTPS（https://x）。", DshControlText.pairMessage("https://x"));
        assertEquals("去扫码", DshControlText.pairAction());
        assertEquals("已连接", DshControlText.stateLabel("connected"));
        assertEquals("正在连接", DshControlText.stateLabel("connecting"));
        assertEquals("已断开（自动重连中）", DshControlText.stateLabel("disconnected"));
        assertEquals("配对已失效", DshControlText.stateLabel("revoked"));
        assertEquals("已关闭", DshControlText.stateLabel("disabled"));
        assertEquals("连接出错", DshControlText.stateLabel("error"));
        assertEquals("未启动", DshControlText.stateLabel(null));
        assertEquals("未启动", DshControlText.stateLabel("whatever"));
    }

    @Test
    public void statusDialogLinesAreExact() {
        assertEquals("💻 电脑端 dsh", DshControlText.statusTitle());
        assertEquals("电脑设置", DshControlText.settingsButton());
        assertEquals("重新连接", DshControlText.reconnectButton());
        assertEquals("重新配对", DshControlText.repairButton());
        assertEquals("断开并忘记电脑", DshControlText.unpairLabel());
        assertEquals("服务器：", DshControlText.serverHead());
        assertEquals("https://x", DshControlText.serverLine("", "https://x"));
        assertEquals("home（https://x）", DshControlText.serverLine("home", "https://x"));
        assertEquals("\n设备：", DshControlText.deviceHead());
        assertEquals("\n连接：", DshControlText.connectionHead());
        assertEquals("（detail）", DshControlText.detailWrap("detail"));
        assertEquals("\n当前对话：还没绑定（第一次发任务时自动建电脑会话）", DshControlText.convUnbound());
        assertEquals("\n当前对话：已绑定 abc…", DshControlText.convBound("abc…"));
        assertEquals("\n\n任务在这个对话里以卡片显示；电脑端要审批的操作会弹通知，只由手机处理。",
                DshControlText.statusFooter());
        assertEquals("正在重新连接电脑…", DshControlText.reconnecting());
        assertEquals("断开", DshControlText.unpairAction());
        assertEquals("已断开电脑", DshControlText.unpairedToast());
        assertEquals("（未知会话）", DshControlText.unknownSession());
        assertEquals("…", DshControlText.ellipsis());
    }

    @Test
    public void controlPanelCopyIsExact() {
        assertEquals("🎛 电脑设置", DshControlText.controlTitle());
        assertEquals("读取中…", DshControlText.loading());
        assertEquals("模型和思考强度改的是当前对话绑定的电脑会话；专家角色对之后新建的电脑会话生效。",
                DshControlText.controlHint());
        assertEquals("模型 / 思考", DshControlText.modelButton());
        assertEquals("专家角色", DshControlText.presetButton());
        assertEquals("插件 / 设置", DshControlText.inventoryButton());
        assertEquals("刷新", DshControlText.refreshButton());
    }

    @Test
    public void statusLoadLinesAreExact() {
        assertEquals("读取失败：电脑端没有响应", DshControlText.readFailed(""));
        assertEquals("读取失败：电脑端没有响应", DshControlText.readFailed(null));
        assertEquals("读取失败：boom", DshControlText.readFailed("boom"));
        assertEquals("模型：未知", DshControlText.modelUnknown());
        assertEquals("模型：p / m", DshControlText.modelLine("p", "m"));
        assertEquals(" · 思考 high", DshControlText.effortSuffix("high"));
        assertEquals("\n默认：p / m", DshControlText.catalogLine("p", "m"));
        assertEquals("\n当前对话还没绑定电脑会话（先发一个任务）", DshControlText.convNoBinding());
        assertEquals("\n会话：s1", DshControlText.sessionLine("s1"));
        assertEquals(" · 角色 writer", DshControlText.presetSuffix("writer"));
        assertEquals("\n专家角色：跟随默认（默认 d，共 5 个）", DshControlText.presetsLine("", "d", 5));
        assertEquals("\n专家角色：writer（默认 d，共 2 个）", DshControlText.presetsLine("writer", "d", 2));
        assertEquals("\n插件：3 个", DshControlText.pluginsLine(3));
    }

    @Test
    public void inventoryCopyIsExact() {
        assertEquals("插件与设置", DshControlText.inventoryTitle());
        assertEquals("插件读取失败：x\n\n", DshControlText.pluginsFailed("x"));
        assertEquals("插件 4 个（启用 2）\n", DshControlText.pluginsHead(4, 2));
        assertEquals("设置读取失败：e", DshControlText.settingsFailed("e"));
        assertEquals("设置命名空间 0 组", DshControlText.namespacesHead(0));
        assertEquals("（电脑端可写）\n", DshControlText.writableSuffix(true));
        assertEquals("（电脑端只读）\n", DshControlText.writableSuffix(false));
        assertEquals("\n\n首版这里只读；要改具体项，去电脑端设置页，或让我下发任务让电脑端 agent 改。",
                DshControlText.settingsFooter());
    }

    @Test
    public void taskAndApprovalCopyIsExact() {
        assertEquals("未知", DshControlText.taskStatusLabel(null));
        assertEquals("待发送", DshControlText.taskStatusLabel("queued"));
        assertEquals("执行中", DshControlText.taskStatusLabel("running"));
        assertEquals("已完成", DshControlText.taskStatusLabel("done"));
        assertEquals("失败", DshControlText.taskStatusLabel("error"));
        assertEquals("已取消", DshControlText.taskStatusLabel("cancelled"));
        assertEquals("other", DshControlText.taskStatusLabel("other"));
        assertEquals("💻 电脑任务", DshControlText.taskDetailTitle(null));
        assertEquals("💻 标题", DshControlText.taskDetailTitle("标题"));
        assertEquals("状态：", DshControlText.metaStatus());
        assertEquals("\n发起：", DshControlText.metaCreated());
        assertEquals("\n电脑会话：", DshControlText.metaSession());
        assertEquals("\n电脑任务：", DshControlText.metaTask());
        assertEquals("发给电脑的指令\n", DshControlText.promptHead());
        assertEquals("未知操作", DshControlText.approvalUnknownTool());
        assertEquals("🛡 电脑请求审批", DshControlText.approvalTitle());
        assertEquals("操作：bash\n\n允许只生效这一次；不处理的话 30 分钟后自动拒绝。",
                DshControlText.approvalBody("bash", ""));
        assertEquals("操作：bash\n危险\n\n允许只生效这一次；不处理的话 30 分钟后自动拒绝。",
                DshControlText.approvalBody("bash", "危险"));
        assertEquals("允许这一次", DshControlText.allowOnce());
        assertEquals("拒绝", DshControlText.deny());
        assertEquals("电脑连接断了，审批没发出去", DshControlText.approvalNotSent());
        assertEquals("审批发送失败", DshControlText.approvalSendFailed());
        assertEquals("已允许这一次", DshControlText.approvalAnswer("allowed-once"));
        assertEquals("已拒绝", DshControlText.approvalAnswer("rejected"));
        assertEquals("电脑端配对被移除了，请重新扫码", DshControlText.revokedToast(null));
        assertEquals("配对被移除了", DshControlText.revokedToast("配对被移除了"));
        assertEquals("注册广播失败: boom", DshControlText.registerFailed("boom"));
    }
}