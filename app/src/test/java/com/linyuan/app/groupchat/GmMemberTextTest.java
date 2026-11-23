package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 群成员页与角色编辑弹窗固定文案的精确值（r512 收口）。 */
public class GmMemberTextTest {

    @Test
    public void listHeaderCopyIsExact() {
        assertEquals("👥 群成员", GmMemberText.title());
        assertEquals("💾 存为模板", GmMemberText.saveTemplate());
        assertEquals("添加角色", GmMemberText.addRole());
        assertEquals("批量勾选", GmMemberText.batchButton());
        assertEquals("自定义", GmMemberText.customButton());
        assertEquals("还没有成员。", GmMemberText.emptyList());
    }

    @Test
    public void memberCardCopyIsExact() {
        assertEquals("🤖", GmMemberText.defaultAvatar());
        assertEquals("🤖 小明", GmMemberText.memberName(null, "小明"));
        assertEquals("🦊 小明", GmMemberText.memberName("🦊", "小明"));
        assertEquals("", GmMemberText.phaseTag(0));
        assertEquals(" · 📌中期进场", GmMemberText.phaseTag(1));
        assertEquals(" · 📌收尾进场", GmMemberText.phaseTag(2));
        assertEquals("思考关", GmMemberText.thinkShort(0));
        assertEquals("思考高", GmMemberText.thinkShort(3));
        assertEquals("思考Ultra", GmMemberText.thinkShort(5));
        assertEquals("思考关", GmMemberText.thinkShort(-1));
        assertEquals("思考Ultra", GmMemberText.thinkShort(9));
        assertEquals("前线记者 · 📌中期进场\n模型：gpt-5 · 🔍可联网 · 🧠思考高",
                GmMemberText.memberMeta("前线记者", " · 📌中期进场", "gpt-5", true, "思考高"));
        assertEquals("\n模型：- · 🧠思考关",
                GmMemberText.memberMeta(null, "", null, false, "思考关"));
    }

    @Test
    public void quotaAndUsageCopyIsExact() {
        assertEquals("3/10 条（正式发言；共激活 7 次）", GmMemberText.quota(3, 10, 7));
        assertEquals("3 条（不限；共激活 7 次）", GmMemberText.quota(3, 0, 7));
        assertEquals("📊 已发言 3/10 条（正式发言；共激活 7 次） · 本人累计 1.2k tok\n"
                        + "🧠 上次读入上下文 8.0k / 1.0M tok（剩余 992.0k）",
                GmMemberText.usageWithCtx("3/10 条（正式发言；共激活 7 次）", "1.2k", "8.0k", "1.0M", "992.0k"));
        assertEquals("📊 已发言 3 条（不限；共激活 7 次） · 本人累计 1.2k tok\n"
                        + "🧠 本轮尚未调用（还没有读到任何上下文）",
                GmMemberText.usageNoCtx("3 条（不限；共激活 7 次）", "1.2k"));
    }

    @Test
    public void memberActionsCopyIsExact() {
        assertEquals("暂停讨论", GmMemberText.pauseDiscussion());
        assertEquals("参与讨论", GmMemberText.joinDiscussion());
        assertEquals("🧠 标准", GmMemberText.thinkButton("标准"));
        assertEquals("内置", GmMemberText.builtinLabel());
    }

    @Test
    public void editorTitlesAndLabelsAreExact() {
        assertEquals("添加角色", GmMemberText.editorTitle(true));
        assertEquals("编辑角色", GmMemberText.editorTitle(false));
        assertEquals("角色名", GmMemberText.nameLabel());
        assertEquals("如：资料员、战略专家", GmMemberText.nameHint());
        assertEquals("头像 emoji", GmMemberText.avatarLabel());
        assertEquals("如：🔍 🧠 🔴 ✍️", GmMemberText.avatarHint());
        assertEquals("身份定位", GmMemberText.descLabel());
        assertEquals("一句话说明这个角色负责什么", GmMemberText.descHint());
        assertEquals("角色提示词", GmMemberText.promptLabel());
        assertEquals("详细说明它的思考方式和发言风格", GmMemberText.promptHint());
    }

    @Test
    public void editorProviderFieldsAreExact() {
        assertEquals("请求地址（点下面「切换服务商」自动填）", GmMemberText.baseLabel());
        assertEquals("OpenAI 兼容地址", GmMemberText.baseHint());
        assertEquals("API Key（点下面「切换服务商」自动填）", GmMemberText.keyLabel());
        assertEquals("留空用默认", GmMemberText.keyHint());
        assertEquals("模型（可点下拉选择）", GmMemberText.modelLabel());
        assertEquals("如 deepseek-v4-flash-0731", GmMemberText.modelHint());
        assertEquals("发言上限（条，按正式发言计；沉默轮不吃配额）", GmMemberText.quotaLabel());
        assertEquals("0 = 不限", GmMemberText.quotaHint());
        assertEquals("0", GmMemberText.quotaDefault());
        assertEquals("🏢 切换服务商  ▾", GmMemberText.providerDrop());
        assertEquals("🤖 选择模型  ▾", GmMemberText.modelDrop());
        assertEquals("还没有服务商，先去「🏢 服务商」添加", GmMemberText.noProviders());
        assertEquals("🧠 思考档位：标准  ▾", GmMemberText.thinkRow("标准"));
        assertEquals("允许联网搜索", GmMemberText.searchLabel());
        assertEquals("请填角色名", GmMemberText.needName());
    }

    @Test
    public void deleteConfirmCopyIsExact() {
        assertEquals("删除角色", GmMemberText.deleteTitle());
        assertEquals("将删除「小明」。\n\n它的历史发言会保留在群聊记录里，但之后不再参与讨论。",
                GmMemberText.deleteMessage("小明"));
        assertEquals("将删除「该角色」。\n\n它的历史发言会保留在群聊记录里，但之后不再参与讨论。",
                GmMemberText.deleteMessage(null));
    }
}