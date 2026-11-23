package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r601：锁定联系人工具的权限提示与无名兜底。 */
public class ContactsTextTest {

    @Test
    public void readAndWritePermissionsDiffer() {
        assertEquals("No permission to read contacts (设置 → 手机感知 → 联系人权限).",
                ContactsText.readPermission());
        assertEquals("No permission to write contacts (设置 → 手机感知 → 联系人权限).",
                ContactsText.writePermission());
        assertTrue(!ContactsText.readPermission().equals(ContactsText.writePermission()));
    }

    @Test
    public void unnamedIsExact() {
        assertEquals("(无名)", ContactsText.unnamed());
    }
}