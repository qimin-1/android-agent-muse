package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r561：锁定「从角色库添加」弹窗的标题、分类、行文案与批量加入回执。 */
public class GmRolePickerTextTest {

    @Test
    public void chromeAndTools() {
        assertEquals("从角色库添加", GmRolePickerText.title());
        assertEquals("🔍 搜索角色名（如 小红书 / 马斯克）", GmRolePickerText.searchHint());
        assertEquals("清搜索", GmRolePickerText.clearSearchButton());
        assertEquals("全选可添加", GmRolePickerText.selectAllButton());
        assertEquals("清空选择", GmRolePickerText.clearAllButton());
    }

    @Test
    public void categories() {
        assertEquals("专家", GmRolePickerText.categoryExpert());
        assertEquals("名人思维", GmRolePickerText.categoryCelebrity());
        assertEquals("开发角色", GmRolePickerText.categoryDev());
    }

    @Test
    public void rowAndEmptyState() {
        assertEquals("🧠 马斯克　名人思维", GmRolePickerText.rowTitle("🧠", "马斯克", "名人思维"));
        assertEquals("写代码　🔍可联网", GmRolePickerText.rowSubtitle("写代码"));
        assertEquals("✓ 已在本群", GmRolePickerText.inRoomTag());
        assertEquals("没有匹配的角色", GmRolePickerText.empty());
    }

    @Test
    public void footerAndValidation() {
        assertEquals("加入群聊", GmRolePickerText.joinButton());
        assertEquals("还没有勾选角色", GmRolePickerText.noSelection());
    }

    @Test
    public void addedToastSkipsSuffixWhenNoDuplicate() {
        assertEquals("已加入 3 位角色（名人思维默认待命，其余进群即参战，可随时调整）",
                GmRolePickerText.addedToast(3, 0));
        assertEquals("已加入 3 位角色（名人思维默认待命，其余进群即参战，可随时调整）；跳过 2 位已在本群的",
                GmRolePickerText.addedToast(3, 2));
    }
}