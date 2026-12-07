package com.linyuan.app;

import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 设备冒烟（L-005）：冷启动进主对话，再走一次「输入 → 发送」。
 *
 * <p>CI 只编译这个 APK（应用只有 arm64-v8a / armeabi-v7a 原生库，x86_64 模拟器装不上）；
 * 真机执行：{@code ./gradlew :app:connectedDebugAndroidTest}（Gradle 会按类名传 -e class）。
 * 手工 {@code am instrument} 不带 {@code -e class/-e package} 时，Legacy runner 会在启动阶段
 * 扫描整个 classpath，三星 Android 16 实测会被系统按启动超时判 ANR——务必带过滤参数。
 */
public class ColdStartSendInstrumentedTest extends ActivityInstrumentationTestCase2<MainActivity> {

    public ColdStartSendInstrumentedTest() {
        super(MainActivity.class);
    }

    /** 冷启动后主界面三件套必须在场。 */
    public void testColdStartShowsMainShell() {
        MainActivity act = getActivity();
        assertNotNull("MainActivity 冷启动为空", act);
        assertNotNull("消息面板缺失", act.findViewById(R.id.messagePanel));
        assertNotNull("对话面板缺失", act.findViewById(R.id.callPanel));
        assertNotNull("输入框缺失", act.findViewById(R.id.textInput));
        assertNotNull("发送按钮缺失", act.findViewById(R.id.sendButton));
    }

    /**
     * 输入一句话点发送，消息列表必须立刻多出一条（不依赖网络）。
     *
     * <p>主界面渲染进 {@code callMessagesContainer}；{@code messagePanel} 里那个
     * {@code messagesContainer} 是隐藏的旧容器，每轮渲染只会被清空、不会挂消息，
     * 所以断言必须盯当前在用的 call 容器。
     */
    public void testSendAppendsUserMessage() {
        final MainActivity act = getActivity();
        final LinearLayout list = act.findViewById(R.id.callMessagesContainer);
        assertNotNull("对话容器缺失", list);
        final String text = "instrumented ping " + System.currentTimeMillis();
        final int before = list.getChildCount();
        getInstrumentation().runOnMainSync(() -> {
            EditText input = act.findViewById(R.id.textInput);
            assertNotNull("输入框缺失", input);
            input.setText(text);
            View send = act.findViewById(R.id.sendButton);
            assertNotNull("发送按钮缺失", send);
            send.performClick();
        });
        for (int i = 0; i < 50; i++) {
            getInstrumentation().waitForIdleSync();
            if (list.getChildCount() > before && containsText(list, text)) {
                break;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException ignored) {
            }
        }
        assertTrue("发送后消息列表没有增长（before=" + before + "）", list.getChildCount() > before);
        assertTrue("消息列表里找不到刚发送的文字", containsText(list, text));
    }

    private static boolean containsText(View v, String needle) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.toString().contains(needle)) {
                return true;
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (containsText(g.getChildAt(i), needle)) {
                    return true;
                }
            }
        }
        return false;
    }
}