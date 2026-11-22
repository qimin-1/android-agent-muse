package com.linyuan.app.core;

/** 辅助模型选择按钮的标签：空模型显示占位，有模型名时去掉首尾空白并附下拉箭头。 */
public final class ModelButtonText {

    private ModelButtonText() { }

    public static String label(String modelName) {
        if (modelName == null || modelName.trim().isEmpty()) {
            return "选择模型  ▾";
        }
        return modelName.trim() + "  ▾";
    }
}