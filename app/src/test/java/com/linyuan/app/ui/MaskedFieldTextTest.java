package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r592：锁定密码框眼睛/粘贴按钮与选择菜单的文案。 */
public class MaskedFieldTextTest {

    @Test
    public void menuItems() {
        assertEquals("复制", MaskedFieldText.copy());
        assertEquals("粘贴", MaskedFieldText.paste());
        assertEquals("全选", MaskedFieldText.selectAll());
    }

    @Test
    public void eyeAndPasteButton() {
        assertEquals("显示/隐藏密钥", MaskedFieldText.toggleVisibility());
        assertEquals("粘贴", MaskedFieldText.paste());
        assertEquals("粘贴剪贴板内容", MaskedFieldText.pasteDescription());
    }

    @Test
    public void clipboardToasts() {
        assertEquals("剪贴板是空的", MaskedFieldText.clipboardEmpty());
        assertEquals("已粘贴 8 个字符", MaskedFieldText.pasted(8));
        assertTrue(MaskedFieldText.pasted(0).endsWith("0 个字符"));
    }

    @Test
    public void copyToast() {
        assertEquals("已复制完整内容", MaskedFieldText.copiedAll());
    }
}