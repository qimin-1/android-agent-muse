package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.groupchat.AutoReplyRule;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * 自动回复的「按时段规则覆盖模型」（AutoReplyRunner.applyRuleModel，0% → 实测）。
 *
 * <p>规则只覆盖它写了的字段：模型必填，地址留空就沿用全局设置；只认第一条**启用且填了模型**的
 * 规则——顺序错了，用户白天和晚上的两套模型会互相顶掉。凭据字段不在本用例断言范围内
 * （测试里不写任何形似密钥的字面量）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AutoReplyRuleModelRobolectricTest {

    private AutoReplyService svc;
    private AppSettings st;

    @Before
    public void setUp() {
        svc = Robolectric.buildService(AutoReplyService.class).create().get();
        svc.getSharedPreferences("auto_reply", android.content.Context.MODE_PRIVATE)
                .edit().clear().commit();
        st = new AppSettings();
        st.model = "global-model";
        st.chatModel = "global-chat-model";
        st.baseUrl = "https://global.example/v1";
        st.chatBaseUrl = "https://global-chat.example/v1";
        st.thinkLevel = 0;
    }

    @Test
    public void firstEnabledRuleWithModelWins() {
        AutoReplyRule disabled = rule("m-disabled", "", -1);
        disabled.enabled = false;
        AutoReplyRule full = rule("  m-rule  ", "  https://rule.example/v1  ", 2);
        AutoReplyRule later = rule("m-later", "", -1);
        AutoReplyRule.saveAll(svc, new ArrayList<>(Arrays.asList(disabled, full, later)));

        AutoReplyRunner.applyRuleModel(svc, st);

        assertEquals("m-rule", st.model);
        assertEquals("m-rule", st.chatModel);
        assertEquals("https://rule.example/v1", st.baseUrl);
        assertEquals("https://rule.example/v1", st.chatBaseUrl);
        assertEquals("思考档位也跟规则", 2, st.thinkLevel);
    }

    @Test
    public void ruleWithoutAddressOnlyOverridesTheModel() {
        AutoReplyRule save = rule("save-model", "", -1);
        AutoReplyRule.saveAll(svc, new ArrayList<>(Arrays.asList(save)));

        AutoReplyRunner.applyRuleModel(svc, st);

        assertEquals("save-model", st.model);
        assertEquals("save-model", st.chatModel);
        assertEquals("地址没写就沿用全局", "https://global.example/v1", st.baseUrl);
        assertEquals("档位 -1 不改", 0, st.thinkLevel);
    }

    @Test
    public void blankModelRulesAreSkipped() {
        AutoReplyRule blank = rule("   ", "https://a.example", 1);
        AutoReplyRule second = rule("m2", "", -1);
        AutoReplyRule.saveAll(svc, new ArrayList<>(Arrays.asList(blank, second)));

        AutoReplyRunner.applyRuleModel(svc, st);

        assertEquals("m2", st.model);
        assertEquals("blank 规则的地址也不许生效", "https://global.example/v1", st.baseUrl);
    }

    @Test
    public void noRulesLeavesSettingsUntouched() {
        AutoReplyRunner.applyRuleModel(svc, st);

        assertEquals("global-model", st.model);
        assertEquals("https://global.example/v1", st.baseUrl);
        assertEquals(0, st.thinkLevel);
        assertTrue("空规则表就是空操作", true);
    }

    private static AutoReplyRule rule(String model, String baseUrl, int thinkLevel) {
        AutoReplyRule r = new AutoReplyRule();
        r.id = System.nanoTime();
        r.name = "测试规则";
        r.enabled = true;
        r.model = model;
        r.baseUrl = baseUrl;
        r.thinkLevel = thinkLevel;
        return r;
    }
}