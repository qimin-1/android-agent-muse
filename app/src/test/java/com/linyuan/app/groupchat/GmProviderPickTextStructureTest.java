package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r394：角色编辑的服务商/模型选择器文案改走 GmProviderPickText。 */
public class GmProviderPickTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmProviderPickText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAllProviderPickTexts() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmProviderPickText.noProviders()"));
        assertTrue(src.contains("GmProviderPickText.pickerTitle()"));
        assertTrue(src.contains("GmProviderPickText.providerSubtitle(p.baseUrl, p.modelList().size())"));
        assertTrue(src.contains("GmProviderPickText.noModels()"));
        assertTrue(src.contains("GmProviderPickText.modelPickerTitle(p.name)"));
        assertFalse(src.contains("\"还没有服务商，先去「\\ud83c\\udfe2 服务商」添加\""));
        assertFalse(src.contains("\"切换服务商\""));
        assertFalse(src.contains("p.baseUrl + \" · \" + p.modelList().size() + \" 个模型\""));
        assertFalse(src.contains("\"该服务商还没保存模型，可手动填写\""));
        assertFalse(src.contains("\"选择模型（\" + p.name + \"）\""));
    }

    @Test
    public void helperOwnsTheProviderPickTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String noProviders()"));
        assertTrue(src.contains("static String pickerTitle()"));
        assertTrue(src.contains("static String providerSubtitle(String baseUrl, int modelCount)"));
        assertTrue(src.contains("static String noModels()"));
        assertTrue(src.contains("static String modelPickerTitle(String providerName)"));
        assertTrue(src.contains(" · \" + modelCount + \" 个模型"));
        assertTrue(src.contains("选择模型（"));
        assertFalse(src.contains("import android."));
    }
}