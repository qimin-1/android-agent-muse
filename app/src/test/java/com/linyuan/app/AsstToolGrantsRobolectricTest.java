package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.linyuan.app.tools.SubAgentToolCatalog;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 主助手的工具授权（AsstToolGrants，0% → 实测）。
 *
 * <p>三条规则值得钉住：主对话专属工具（定时任务三件套、内置浏览器八件套）哪怕老 prefs 里还存着也要排掉；
 * 老用户存的旧清单要自动补齐后来新增的可授权工具；但用户在弹窗里**主动取消**的必须记住不再补回来。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AsstToolGrantsRobolectricTest {

    @Before
    public void setUp() {
        prefs().edit().clear().commit();
    }

    @Test
    public void emptyPrefsFallBackToTheCatalogDefaults() {
        List<String> got = AsstToolGrants.mainGranted(ctx());

        assertEquals(new ArrayList<>(SubAgentToolCatalog.grantableNames(false)), got);
        assertFalse("默认清单不能空", got.isEmpty());
        assertFalse("主对话专属工具不许出现在主助手清单",
                got.contains("create_task") || got.contains("browser_open"));
    }

    @Test
    public void savedSelectionIsReturnedAsIs() {
        List<String> pick = new ArrayList<>(Arrays.asList(defaults().get(0), defaults().get(2)));
        AsstToolGrants.saveGranted(ctx(), pick);

        assertEquals(pick, AsstToolGrants.mainGranted(ctx()));
    }

    @Test
    public void legacyListDropsMainChatOnlyTools() {
        prefs().edit().putString("mainTools", "create_task,list_tasks,browser_open").commit();

        List<String> got = AsstToolGrants.mainGranted(ctx());

        assertFalse(got.contains("create_task"));
        assertFalse(got.contains("list_tasks"));
        assertFalse(got.contains("browser_open"));
        assertEquals("清空后应回到完整默认清单", defaults(), got);
        assertEquals("脏数据要顺手写回干净值", "", prefs().getString("mainTools", "x"));
    }

    @Test
    public void toolsAddedLaterAreBackfilledIntoAnOldSelection() {
        String keep = defaults().get(0);
        prefs().edit().putString("mainTools", keep).commit();

        List<String> got = AsstToolGrants.mainGranted(ctx());

        assertEquals("只勾过的那个排最前", keep, got.get(0));
        assertEquals("其余默认值全部补上", defaults().size(), got.size());
        assertTrue(got.containsAll(defaults()));
    }

    @Test
    public void explicitlyUncheckedToolsStayOff() {
        List<String> all = defaults();
        String dropped = all.get(1);
        List<String> pick = new ArrayList<>(all);
        pick.remove(dropped);
        AsstToolGrants.saveGranted(ctx(), pick);

        List<String> got = AsstToolGrants.mainGranted(ctx());

        assertFalse("主动取消的不许补回来", got.contains(dropped));
        assertEquals(pick.size(), got.size());
        assertEquals(dropped, prefs().getString("mainToolsOff", ""));
    }

    private static Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    private static android.content.SharedPreferences prefs() {
        return ctx().getSharedPreferences(AssistantPanel.PREFS, Context.MODE_PRIVATE);
    }

    private static List<String> defaults() {
        return AsstToolGrants.defaults();
    }
}