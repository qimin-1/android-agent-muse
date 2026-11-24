package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r407：服务商/模型切换反馈文案改走 ProviderChoiceText。 */
public class ProviderChoiceSwitchTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** r635 起服务商切换与档位反馈在 ChatModelPicker。 */
    private static final Path PICKER = Path.of("src/main/java/com/linyuan/app/ChatModelPicker.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/ProviderChoiceText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesProviderSwitchTexts() throws IOException {
        String src = read(ACTIVITY);
        String picker = read(PICKER);
        assertTrue(picker.contains("host.toast(ProviderChoiceText.switchedModel(m));"));
        assertTrue(picker.contains("empty.setText(ProviderChoiceText.emptyProviders());"));
        assertTrue(picker.contains("t.setText(ProviderChoiceText.providerRow(p.name, current));"));
        assertTrue(picker.contains("host.toast(ProviderChoiceText.appliedEmpty(p.name));"));
        assertTrue(picker.contains("host.toast(ProviderChoiceText.appliedWithModel(p.name, next));"));
        assertTrue(picker.contains("host.toast(ProviderChoiceText.thinkApplied("
                + "ReasoningNegotiator.levelName(host.thinkLevel())));"));

        assertFalse(src.contains("\"已切换到：\" + m"));
        assertFalse(src.contains("\"还没有服务商。服务商 = 请求地址"));
        assertFalse(src.contains("\"🏢 \" + p.name + (current ? \"（当前）\" : \"\")"));
        assertFalse(src.contains("\"已切到服务商：\" + p.name"));
        assertFalse(src.contains("\"思考：\" + ReasoningNegotiator.levelName"));
        assertFalse(picker.contains("\"已切换到：\" + m"));
        assertFalse(picker.contains("\"已切到服务商：\" + p.name"));
        assertFalse(picker.contains("\"思考：\" + ReasoningNegotiator.levelName"));
    }

    @Test
    public void helperOwnsProviderSwitchTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String switchedModel(String model)"));
        assertTrue(src.contains("public static String emptyProviders()"));
        assertTrue(src.contains("public static String providerRow(String providerName, boolean current)"));
        assertTrue(src.contains("public static String appliedEmpty(String providerName)"));
        assertTrue(src.contains("public static String appliedWithModel(String providerName, String nextModel)"));
        assertTrue(src.contains("public static String thinkApplied(String levelName)"));
        assertTrue(src.contains("还没有服务商"));
        assertTrue(src.contains("（已生效）"));
        assertFalse(src.contains("import android."));
    }
}