package com.linyuan.app.assistant;

/**
 * Prompt fragments that still carried Chinese in the sub-agent runner (r528).
 *
 * <p>The report-format lines and the screen-operator examples are the parts a
 * wording change must touch together; the rest of the prompts are already ASCII
 * and stay in the runner.
 */
public final class SubAgentPromptText {

    private SubAgentPromptText() { }

    public static String reportLine1() {
        return "1) 做了什么: one line on what you did.\n";
    }

    public static String reportLine2() {
        return "2) 结果: the result itself - the answer / the data / the concrete outcome.\n";
    }

    public static String reportLine3() {
        return "3) 证据: what you actually saw or called that backs it up"
                + " (screen text, tool output, order number...).\n";
    }

    public static String reportLine4() {
        return "4) 没做到: which step failed and why; write 无 when every step worked.\n";
    }

    public static String screenOperatorExample() {
        return "For example, if 屏幕操作员 (the built-in screen operator) already controls"
                + " the phone screen, do not create a second screen-controlling agent; ";
    }

    public static String builtinCannotModify() {
        return "Note: the ones marked built-in (e.g. 屏幕操作员) you cannot even modify - ";
    }

    public static String existingScreenOperator() {
        return "(e.g. 屏幕操作员 handles the screen, a dedicated one handles research),"
                + " do not build a duplicate - ";
    }

    public static String fixedBuiltinNote() {
        return "Note: sub-agents the user has fixed in place (e.g. the built-in 屏幕操作员) ";
    }
}