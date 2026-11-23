package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 打字通道对用户/对广播的固定文案精确值（r523 收口）。 */
public class ImeServiceTextTest {

    @Test
    public void typingCopyIsExact() {
        assertEquals("已逐字打进去 5 个字", ImeServiceText.typingDone(5));
        assertEquals("只打进去前 2/5 个字就停了（超时）",
                ImeServiceText.typingPartial(2, 5, "超时"));
        assertEquals("一个字都没打进去（没有输入框）",
                ImeServiceText.typingNone("没有输入框"));
        assertEquals("当前没有正在等待输入的输入框（请先点一下要输入的框，让光标出现）",
                ImeServiceText.noInputTarget());
        assertEquals("提交失败：boom", ImeServiceText.submitFailed("boom"));
        assertEquals("输入框拒绝了这次提交", ImeServiceText.commitRejected());
    }

    @Test
    public void actionNamesAreExact() {
        assertEquals("SEND(发送)", ImeServiceText.actionSend());
        assertEquals("SEARCH(搜索)", ImeServiceText.actionSearch());
        assertEquals("GO(前往)", ImeServiceText.actionGo());
        assertEquals("DONE(完成)", ImeServiceText.actionDone());
        assertEquals("NEXT(下一项)", ImeServiceText.actionNext());
        assertEquals("PREVIOUS(上一项)", ImeServiceText.actionPrevious());
        assertEquals("NONE(不动作，回车=换行)", ImeServiceText.actionNone());
        assertEquals("UNSPECIFIED(未声明)", ImeServiceText.actionUnspecified());
        assertEquals("未知(7)", ImeServiceText.actionUnknown(7));
    }

    @Test
    public void sendVerdictsAreExact() {
        assertEquals("已投递发送动作，但这个输入框读不回内容，无法确认是否真的发出去了",
                ImeServiceText.sendUnverified());
        assertEquals("已触发发送并核实成功（SEND(发送)）",
                ImeServiceText.sendVerified("SEND(发送)"));
        assertEquals("没能发送：这个输入框不接受发送动作（它声明的是 NONE(不动作，回车=换行)，"
                        + "发送按钮在应用自己手里，只能点击屏幕上的发送按钮）",
                ImeServiceText.sendRejected("NONE(不动作，回车=换行)"));
    }
}