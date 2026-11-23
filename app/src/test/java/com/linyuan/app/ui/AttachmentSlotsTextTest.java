package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r605：锁定附件槽的数量上限提示。 */
public class AttachmentSlotsTextTest {

    @Test
    public void maxAttachmentsCarriesLimit() {
        assertEquals("最多同时带 3 个附件", AttachmentSlotsText.maxAttachments(3));
    }
}