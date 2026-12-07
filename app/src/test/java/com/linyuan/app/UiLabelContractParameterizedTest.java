package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.ParameterizedRobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * V3-054：界面文案的无参方法统一契约扫描。
 *
 * <p>为什么值得做：这些方法全部直接进 TextView。空串、首尾空白、未替换的 `%s`/`{}` 占位符、
 * 字面 "null" 在真机上就是「按钮空白 / 文案带占位符」的线上缺陷，而且分散在几十个类里，
 * 单点测试永远漏掉某个新加的方法。这里按类逐个调用并断言同一组契约——每一行是一个方法。
 *
 * <p>只覆盖**无参**方法（纯常量/固定句式）；带参数的格式化方法由各自的 TextTest 按输入断言。
 */
@RunWith(ParameterizedRobolectricTestRunner.class)
@Config(sdk = 34)
public class UiLabelContractParameterizedTest {

    /** 文案类清单（V3-054 扫描范围）。 */
    private static final String[] CLASSES = {
            "com.linyuan.app.ui.MapText",
            "com.linyuan.app.AssistantText",
            "com.linyuan.app.dsh.DshControlText",
            "com.linyuan.app.ui.SubAgentManagerText",
            "com.linyuan.app.assistant.SubAgentRunText",
            "com.linyuan.app.groupchat.GmProviderText",
            "com.linyuan.app.groupchat.GmMemberText",
            "com.linyuan.app.voice.WorkSoundText",
            "com.linyuan.app.ui.TimerText",
            "com.linyuan.app.perception.PerceptionText",
            "com.linyuan.app.tools.AccessibilityToolText",
            "com.linyuan.app.tools.PhoneToolText",
            "com.linyuan.app.core.MemoryPanelText",
            "com.linyuan.app.groupchat.GmRoomSettingsText",
            "com.linyuan.app.dsh.DshToolText",
    };

    /** 这些方法允许返回空串（是分隔符/前后缀，不是标签）。 */
    private static final List<String> ALLOW_EMPTY = Arrays.asList(
            "ellipsis", "sep", "listSep", "footerSep",
            "dayPrefix", "prefix", "suffix");

    /**
     * 这些方法**故意**两侧带空格：它们是行内拼装的前缀/分隔符（" · "、\" 湿度 \"），
     * 去掉空格反而会把两个词粘在一起。断言里对它们整条放行空白检查。
     */
    private static final List<String> ALLOW_PADDED = Arrays.asList(
            "blueDotEnableFailPrefix", "blueDotLocateFailPrefix", "dayDivider",
            "distanceToEnd", "distanceToStart", "drawPathFailPrefix", "humidityPrefix",
            "mapInitFailLogPrefix", "middleDot", "navViewOptionsFailPrefix", "tomorrowDivider",
            "docBlockPrefix", "statusPrefix",
            "connectionHead", "convNoBinding", "convUnbound", "deviceHead", "metaCreated",
            "metaSession", "metaTask", "promptHead", "settingsFooter", "statusFooter",
            "andMore", "narrationPrefix",
            "selfStoreTag", "userStoreTag",
            "bindingHeader", "defaultTag", "descPrefix", "failuresHeader", "modelHeader",
            "noBinding", "presetsFooter", "presetsHeader", "stillRunning", "thinkLabel",
            "truncatedSuffix",
            "ellipsis");

    private final String owner;
    private final String methodName;
    private final Method method;

    public UiLabelContractParameterizedTest(String owner, String methodName, Method method) {
        this.owner = owner;
        this.methodName = methodName;
        this.method = method;
    }

    @ParameterizedRobolectricTestRunner.Parameters(name = "{0}#{1}")
    public static Collection<Object[]> data() {
        List<Object[]> rows = new ArrayList<>();
        for (String cn : CLASSES) {
            Class<?> c;
            try {
                c = Class.forName(cn);
            } catch (ClassNotFoundException e) {
                throw new AssertionError("文案类不存在: " + cn, e);
            }
            List<Method> methods = new ArrayList<>();
            for (Method m : c.getMethods()) {
                if (!Modifier.isStatic(m.getModifiers())) continue;
                if (m.getParameterCount() != 0) continue;
                if (m.getReturnType() != String.class) continue;
                if (m.getDeclaringClass() != c) continue;
                methods.add(m);
            }
            methods.sort(Comparator.comparing(Method::getName));
            for (Method m : methods) rows.add(new Object[]{c.getSimpleName(), m.getName(), m});
        }
        assertTrue("扫描不到任何文案方法", rows.size() > 100);
        return rows;
    }

    @Test
    public void labelIsRenderable() throws Exception {
        String v = (String) method.invoke(null);
        assertNotNull(owner + "#" + methodName + " 返回 null", v);
        if (!ALLOW_PADDED.contains(methodName)) {
            assertEquals(owner + "#" + methodName + " 首尾有空白", v.trim(), v);
        }
        assertFalse(owner + "#" + methodName + " 带未替换的 %s", v.contains("%s"));
        assertFalse(owner + "#" + methodName + " 带未替换的 {}", v.contains("{}"));
        assertFalse(owner + "#" + methodName + " 带字面 null", v.contains("null"));
        assertTrue(owner + "#" + methodName + " 过长（应是短标签）: " + v.length(), v.length() <= 400);
        if (v.isEmpty()) {
            assertTrue(owner + "#" + methodName + " 空串须在 ALLOW_EMPTY 列表里",
                    ALLOW_EMPTY.contains(methodName));
        }
    }
}