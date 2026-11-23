package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r584：锁定编辑重发、编辑备注与角色提示词三个弹窗的文案。 */
public class AsstDialogsTextTest {

    @Test
    public void resendDialog() {
        assertEquals("✏️ 编辑并重新发送", AsstDialogsText.editResendTitle());
        assertEquals("重发后，这条消息和它之后的回复会被删除。", AsstDialogsText.resendWarning());
        assertEquals("重新发送", AsstDialogsText.resendButton());
        assertEquals("重发后，这条消息和它之后的 AI 回复会被删除。",
                AsstDialogsText.editResendWarn(false));
        assertTrue(AsstDialogsText.editResendWarn(true).contains("图片/文档附件不会随重发带过去"));
        assertEquals("内容不能为空", AsstDialogsText.emptyContent());
        assertEquals("助手正在思考…", AsstDialogsText.busyThinking());
    }

    @Test
    public void noteDialog() {
        assertEquals("✏️ 编辑备注", AsstDialogsText.editNoteTitle());
        assertEquals("比如：买手机那次", AsstDialogsText.noteHint());
    }

    @Test
    public void rolePromptDialog() {
        assertEquals("🎭 角色提示词 · 写作助手", AsstDialogsText.rolePromptTitle("写作助手"));
        assertEquals("只对写作助手生效，不影响主对话。", AsstDialogsText.rolePromptTip("写作助手"));
        assertEquals("比如：你是一个耐心的健身教练，说话直接，每次都追问进度",
                AsstDialogsText.rolePromptHint());
        assertEquals("恢复默认", AsstDialogsText.restoreDefault());
        assertEquals("已填回默认，点「保存」生效", AsstDialogsText.restoredDefaultToast());
    }
}