package com.linyuan.app.dsh;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DshToolTextTest {

    @Test
    public void unknownActionKeepsName() {
        assertEquals("未知 action：laptop_x", DshToolText.unknownAction("laptop_x"));
    }

    @Test
    public void taskStatusCopy() {
        assertEquals("当前对话还没有电脑任务。", DshToolText.noTask());
        assertEquals("\n（电脑还在执行，稍后再查）", DshToolText.stillRunning());
    }

    @Test
    public void cancelCopy() {
        assertEquals("没有找到要取消的任务。", DshToolText.cancelNotFound());
        assertEquals("任务已经结束了（done），不需要取消。", DshToolText.cancelEnded("done"));
        assertEquals("取消失败：任务还没被电脑端接收，或连接已断开。", DshToolText.cancelFailed());
        assertEquals("已向电脑发送取消请求。", DshToolText.cancelSent());
    }

    @Test
    public void laptopStatusFragments() {
        assertEquals("电脑：", DshToolText.laptopHeader());
        assertEquals("\n模型：", DshToolText.modelHeader());
        assertEquals("（思考 high）", DshToolText.thinkSuffix("high"));
        assertEquals("\n本对话电脑会话：", DshToolText.bindingHeader());
        assertEquals("（角色 gm）", DshToolText.presetSuffix("gm"));
        assertEquals("\n本对话还没绑定电脑会话（先发一个任务）", DshToolText.noBinding());
        assertEquals("\n专家角色：", DshToolText.presetsHeader());
        assertEquals("跟随默认", DshToolText.followDefault());
        assertEquals("（默认 gm，共 3 个；对新会话生效）", DshToolText.presetsTail("gm", 3));
        assertEquals("\n插件：2 个", DshToolText.pluginsCount(2));
    }

    @Test
    public void modelListFragments() {
        assertEquals("默认：", DshToolText.defaultHeader());
        assertEquals(" 思考: ", DshToolText.thinkLabel());
        assertEquals("\n\n不可用：", DshToolText.failuresHeader());
        assertEquals("；", DshToolText.failureSeparator());
    }

    @Test
    public void setModelCopy() {
        assertEquals("需要 provider 和 model（先用 laptop_models 查）。", DshToolText.needProviderModel());
        assertEquals("已把本对话绑定的电脑会话切到：p / m（思考 high）",
                DshToolText.switchedTo("p / m", "high"));
        assertEquals("已把本对话绑定的电脑会话切到：p / m",
                DshToolText.switchedTo("p / m", ""));
    }

    @Test
    public void presetsCopy() {
        assertEquals("电脑端专家角色：", DshToolText.presetsTitle());
        assertEquals("（无）", DshToolText.none());
        assertEquals("（群管）", DshToolText.nameSuffix("群管"));
        assertEquals(" [默认]", DshToolText.defaultTag());
        assertEquals(" — ", DshToolText.descPrefix());
        assertEquals("\n\n用 laptop_set_preset 选择；只对之后新建的电脑会话生效。", DshToolText.presetsFooter());
        assertEquals("需要 preset（先用 laptop_presets 查）。", DshToolText.needPreset());
        assertEquals("已把电脑端之后新建会话的专家角色设为：gm（已绑定的会话不变）。",
                DshToolText.presetSet("gm"));
    }

    @Test
    public void pluginsAndSettingsCopy() {
        assertEquals("电脑端插件 5 个（启用 2）：\n", DshToolText.pluginsTitle(5, 2));
        assertEquals("…（其余省略；这里是只读清单）", DshToolText.pluginsTruncated());
        assertEquals("电脑端设置命名空间 4 组", DshToolText.settingsTitle(4));
        assertEquals("（电脑端可写）：", DshToolText.settingsWritable());
        assertEquals("（电脑端只读）：", DshToolText.settingsReadonly());
        assertEquals("\n\n这里只读；要改具体项，去电脑端设置页，或让我下发任务让电脑端 agent 改。",
                DshToolText.settingsFooter());
    }

    @Test
    public void truncateSuffixMatchesHandler() {
        String s = DshToolHandler.truncate("0123456789", 4);
        assertTrue(s.startsWith("0123"));
        assertTrue(s.endsWith(DshToolText.truncatedSuffix()));
        assertFalse(s.contains("已截断已截断"));
    }
}