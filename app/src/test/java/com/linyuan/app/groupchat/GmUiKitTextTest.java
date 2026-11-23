package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r564：锁定思考档位说明与模型多选弹窗的标题、批量按钮、计数与保存回执。 */
public class GmUiKitTextTest {

    @Test
    public void thinkDescriptionsKeepSixLevels() {
        String[] d = GmUiKitText.thinkDescriptions();
        assertEquals(6, d.length);
        assertEquals("直接回答，最快", d[0]);
        assertEquals("想一点点", d[1]);
        assertEquals("先想再答", d[2]);
        assertEquals("想得更深", d[3]);
        assertEquals("想得很深，慢一些", d[4]);
        assertEquals("想得最深，最慢", d[5]);
    }

    @Test
    public void modelPickerChrome() {
        assertEquals("选择要保存的模型（共 12 个）", GmUiKitText.modelHeader(12));
        assertEquals("🔍 搜索模型名（如 deepseek / claude）", GmUiKitText.modelSearchHint());
        assertEquals("清空选择", GmUiKitText.clearAllButton());
        assertEquals("全选当前筛选结果", GmUiKitText.selectAllFilteredButton());
        assertEquals("保存勾选的", GmUiKitText.saveCheckedButton());
    }

    @Test
    public void selectionCounts() {
        assertEquals("已选 3 个", GmUiKitText.selectedCount(3));
        assertEquals("已选 3 个（显示 5 个）", GmUiKitText.selectedCountWithShown(3, 5));
    }

    @Test
    public void rowSuffixAndEmptyState() {
        assertEquals("  （已添加）", GmUiKitText.addedSuffix());
        assertEquals("没有匹配的模型", GmUiKitText.noModelMatch());
    }

    @Test
    public void savedToastAndLog() {
        assertEquals("已保存 4 个模型到列表（记得点「保存」写入服务商）", GmUiKitText.savedToast(4));
        assertEquals("弹窗输入框粘贴按钮初始化失败: boom", GmUiKitText.pasteInitFailed("boom"));
    }
}