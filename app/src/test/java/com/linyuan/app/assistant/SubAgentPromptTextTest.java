package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 子智能体提示词里带中文的片段精确值（r528 收口）。 */
public class SubAgentPromptTextTest {

    @Test
    public void reportLinesAreExact() {
        assertEquals("1) 做了什么: one line on what you did.\n",
                SubAgentPromptText.reportLine1());
        assertEquals("2) 结果: the result itself - the answer / the data / the concrete outcome.\n",
                SubAgentPromptText.reportLine2());
        assertEquals("3) 证据: what you actually saw or called that backs it up"
                        + " (screen text, tool output, order number...).\n",
                SubAgentPromptText.reportLine3());
        assertEquals("4) 没做到: which step failed and why; write 无 when every step worked.\n",
                SubAgentPromptText.reportLine4());
    }

    @Test
    public void screenOperatorFragmentsAreExact() {
        assertEquals("For example, if 屏幕操作员 (the built-in screen operator) already controls"
                        + " the phone screen, do not create a second screen-controlling agent; ",
                SubAgentPromptText.screenOperatorExample());
        assertEquals("Note: the ones marked built-in (e.g. 屏幕操作员) you cannot even modify - ",
                SubAgentPromptText.builtinCannotModify());
        assertEquals("(e.g. 屏幕操作员 handles the screen, a dedicated one handles research),"
                        + " do not build a duplicate - ",
                SubAgentPromptText.existingScreenOperator());
        assertEquals("Note: sub-agents the user has fixed in place (e.g. the built-in 屏幕操作员) ",
                SubAgentPromptText.fixedBuiltinNote());
    }
}