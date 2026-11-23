package com.linyuan.app.ui;

/**
 * 电脑端（DSH）模型 / 思考强度 / 专家角色三个选择器的文案（r555 收口）。
 *
 * <p>读取与切换失败的两套兜底（error 可能为 null 或空串）、分组标题、思考档位摘要、
 * 默认档位与「跟随默认」行、应用成功回执都在这里；改字只改一处。
 */
public final class DshPickerText {

    private DshPickerText() {
    }

    public static String modelsFailed(String error) {
        return "读取模型失败：" + (error == null ? "电脑端没有响应" : error);
    }

    public static String modelPickerTitle() {
        return "选择电脑模型";
    }

    public static String modelPickerHint() {
        return "点击模型即可切换；带思考档位的会再选强度。";
    }

    public static String groupHeader(String name, String id) {
        return name + "（" + id + "）";
    }

    public static String thinkingMarker() {
        return " · 思考 ";
    }

    public static String effortPickerTitle() {
        return "思考强度";
    }

    public static String effortPickerHint(String modelId) {
        return modelId + " 支持这些档位；不选则用模型默认。";
    }

    public static String defaultEffortLabel(String def) {
        return "用模型默认" + (def.isEmpty() ? "" : "（" + def + "）");
    }

    public static String switchingToast() {
        return "正在切换电脑模型…";
    }

    public static String switchFailed(String error) {
        return "切换失败：" + (error == null || error.isEmpty() ? "电脑端没有响应" : error);
    }

    public static String switchedToast(String label, String effort) {
        return "已切到 " + label + (effort.isEmpty() ? "" : " · " + effort);
    }

    public static String presetsFailed(String error) {
        return "读取专家角色失败：" + (error == null ? "电脑端没有响应" : error);
    }

    public static String presetPickerTitle() {
        return "专家角色";
    }

    public static String presetPickerHint() {
        return "选中的角色只对之后新建的电脑会话生效；已经绑定的会话保持原角色。";
    }

    public static String followDefault() {
        return "跟随默认";
    }

    public static String followDefaultSub() {
        return "不指定，使用电脑端的默认专家角色";
    }

    public static String presetSetFailed(String error) {
        return "设置失败：" + (error == null || error.isEmpty() ? "电脑端没有响应" : error);
    }

    public static String followDefaultToast() {
        return "已改为跟随电脑默认角色";
    }

    public static String presetDefaultMarker() {
        return " · 默认";
    }

    public static String presetAppliedToast(String name, String id) {
        return "新电脑会话将使用角色：" + (name.isEmpty() ? id : name);
    }
}