package com.linyuan.app;

import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

/**
 * 设备冒烟（L-005）：冷启动进主对话，再走一次「输入 → 发送」。
 *
 * <p>CI 只编译这个 APK（应用只有 arm64-v8a / armeabi-v7a 原生库，x86_64 模拟器装不上）；
 * 真机执行：{@code ./gradlew :app:connectedDebugAndroidTest}。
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
        assertNotNull("输入框缺失", act.findViewById(R.id.textInput));
        assertNotNull("发送按钮缺失", act.findViewById(R.id.sendButton));
    }

    /** 输入一句话点发送，消息列表必须立刻多出一条（不依赖网络）。 */
    public void testSendAppendsUserMessage() {
        final MainActivity act = getActivity();
        final LinearLayout list = act.findViewById(R.id.messagesContainer);
        assertNotNull("消息容器缺失", list);
        final int before = list.getChildCount();
        getInstrumentation().runOnMainSync(() -> {
            EditText input = act.findViewById(R.id.textInput);
            assertNotNull("输入框缺失", input);
            input.setText("instrumented ping");
            View send = act.findViewById(R.id.sendButton);
            assertNotNull("发送按钮缺失", send);
            send.performClick();
        });
        for (int i = 0; i < 50 && list.getChildCount() <= before; i++) {
            getInstrumentation().waitForIdleSync();
            try {
                Thread.sleep(100);
            } catch (InterruptedException ignored) {
            }
        }
        assertTrue("发送后消息列表没有增长（before=" + before + "）", list.getChildCount() > before);
    }
}