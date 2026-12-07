package com.linyuan.app.core;

/** 设置页底部说明：服务、语音、图片识别与联网搜索四段固定文案。 */
public final class SettingsHintText {

    private SettingsHintText() { }

    public static String build(boolean visionUseMainModel, String chatModel,
                               String mainModel, String visionModel) {
        StringBuilder sb = new StringBuilder();
        sb.append("OpenAI 兼容服务：填写 API 地址、模型名和 Key 即可使用。\n");
        sb.append("语音：语音合成需自行接入 Tts.Provider（见 README「语音」一节）；语音转文字用端上离线 SenseVoice，都不消耗付费额度。\n");
        sb.append("图片识别：");
        if (visionUseMainModel) {
            sb.append("用主模型识图（图片直接发给 ")
                    .append(chatModel == null || chatModel.trim().isEmpty() ? mainModel : chatModel.trim())
                    .append("，它必须是多模态模型；不接受图片时会自动改用下面的辅助视觉模型并告知）。\n");
        } else {
            sb.append("上传图片时先用独立视觉模型（默认 ")
                    .append(visionModel)
                    .append("）识别成文字，再让主模型基于文字回答；地址/模型/Key 可在上面修改。\n");
        }
        sb.append("联网搜索：优先用「搜索服务地址+密钥」（默认 websearch，结构化结果更稳）；额度用完或换服务时，")
                .append("在上方改地址/密钥并保存即可，改完可点「🧪 测试搜索服务」验证。")
                .append("留空密钥或调用失败会自动回退内置 Bing 搜索。");
        return sb.toString();
    }
}