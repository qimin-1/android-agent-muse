package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r594：锁定网页编辑/删除弹窗的按钮、确认、占位与回执。 */
public class WebLinkDialogsTextTest {

    @Test
    public void renameAndEditHeader() {
        assertEquals("改名", WebLinkDialogsText.renameButton());
        assertEquals("✏️ 编辑网页", WebLinkDialogsText.editTitle());
    }

    @Test
    public void deleteCarriesTitleAndUrl() {
        assertEquals("删除这个网页？", WebLinkDialogsText.deleteTitle());
        assertEquals("记账\nhttps://a.com\n\n删掉后「＋」里就没有它了。",
                WebLinkDialogsText.deleteBody("记账", "https://a.com"));
        assertEquals("已删除：记账", WebLinkDialogsText.deleted("记账"));
    }

    @Test
    public void inputHintsAndValidation() {
        assertEquals("名称（比如：我的记账页）", WebLinkDialogsText.nameHint());
        assertEquals("网址", WebLinkDialogsText.urlHint());
        assertEquals("网址不能为空", WebLinkDialogsText.urlRequired());
        assertTrue(WebLinkDialogsText.nameHint().contains("记账页"));
    }

    @Test
    public void savedToast() {
        assertEquals("已保存", WebLinkDialogsText.saved());
    }
}