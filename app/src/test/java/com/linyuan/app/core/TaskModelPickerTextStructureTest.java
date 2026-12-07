package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r424：任务模型/服务商选择文案改走 TaskModelPickerText。 */
public class TaskModelPickerTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path PROVIDER = Path.of("src/main/java/com/linyuan/app/ProviderWiring.java");
    /** r635 起加号面板的「去添加服务商」按钮在 ChatModelPicker。 */
    private static final Path PICKER = Path.of("src/main/java/com/linyuan/app/ChatModelPicker.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/TaskModelPickerText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesTaskModelPickerTexts() throws IOException {
        String src = read(ACTIVITY) + read(PROVIDER);
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.notConfiguredTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.notConfiguredBody(),"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.acknowledgeButton(), false, null);"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.providerPickerTitle(),"));
        assertTrue(src.contains("names.add(com.linyuan.app.core.TaskModelPickerText.followGlobal());"));
        assertTrue(src.contains("subs.add(com.linyuan.app.core.TaskModelPickerText.followGlobalSubtitle());"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.modelPickerTitle(p.name),"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.noProviderTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.noProviderBody(),"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.addProviderButton(), false, () -> {"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.missingModelsHint()"));
        assertTrue(read(PICKER).contains("StyledDialog.primaryBtn(act, "
                + "TaskModelPickerText.goAddProviderButton())"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.providerModelPickerBody(),"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.providerMissingModels()"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.subagentNotConfiguredTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.subagentNotConfiguredBody(),"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.subagentProviderPickerTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.TaskModelPickerText.subagentMissingModels()"));

        assertFalse(src.contains("\"还没有配置服务商\""));
        assertFalse(src.contains("\"去「设置 → 群聊 → 服务商管理」"));
        assertFalse(src.contains("\"选择服务商\""));
        assertFalse(src.contains("\"跟随全局设置\""));
        assertFalse(src.contains("\"用设置页里那个全局模型（默认）\""));
        assertFalse(src.contains("\"选择模型（\" + p.name"));
        assertFalse(src.contains("\"还没有服务商\""));
        assertFalse(src.contains("\"服务商 = 请求地址 + 一组模型。"));
        assertFalse(src.contains("\"去添加\""));
        assertFalse(src.contains("\"该服务商还没有模型，请到「服务商（全局）」里一键获取\""));
        assertFalse(src.contains("\"还没有子智能体服务商\""));
        assertFalse(src.contains("\"子智能体只能用「主动式助手"));
        assertFalse(src.contains("\"选择服务商（子智能体专用）\""));
        assertFalse(src.contains("\"这个服务商还没填模型列表"));
        assertFalse(src.contains("\"去「设置 → 🏢 服务商」里加一个服务商"));
    }

    @Test
    public void helperOwnsTaskModelPickerTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String notConfiguredTitle()"));
        assertTrue(src.contains("public static String notConfiguredBody()"));
        assertTrue(src.contains("public static String acknowledgeButton()"));
        assertTrue(src.contains("public static String providerPickerTitle()"));
        assertTrue(src.contains("public static String followGlobal()"));
        assertTrue(src.contains("public static String followGlobalSubtitle()"));
        assertTrue(src.contains("public static String modelPickerTitle(String providerName)"));
        assertTrue(src.contains("public static String noProviderTitle()"));
        assertTrue(src.contains("public static String noProviderBody()"));
        assertTrue(src.contains("public static String addProviderButton()"));
        assertTrue(src.contains("public static String goAddProviderButton()"));
        assertTrue(src.contains("public static String missingModelsHint()"));
        assertTrue(src.contains("public static String providerModelPickerBody()"));
        assertTrue(src.contains("public static String providerMissingModels()"));
        assertTrue(src.contains("public static String subagentNotConfiguredTitle()"));
        assertTrue(src.contains("public static String subagentNotConfiguredBody()"));
        assertTrue(src.contains("public static String subagentProviderPickerTitle()"));
        assertTrue(src.contains("public static String subagentMissingModels()"));
        assertTrue(src.contains("选择模型（"));
        assertFalse(src.contains("import android."));
    }
}