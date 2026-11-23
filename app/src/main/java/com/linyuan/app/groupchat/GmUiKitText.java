package com.linyuan.app.groupchat;

/**
 * 群聊通用控件里的思考档位说明与模型多选弹窗文案（r564 收口）。
 *
 * <p>六档思考说明、模型选择标题/搜索提示/两个批量按钮/已添加后缀/选中计数/
 * 空态/保存按钮与保存回执都在这里；改字只改一处。
 */
public final class GmUiKitText {

    private GmUiKitText() {
    }

    public static String pasteInitFailed(Object error) {
        return "弹窗输入框粘贴按钮初始化失败: " + error;
    }

    /** 六个思考档位的说明，下标与 ReasoningNegotiator.levelNames() 对齐。 */
    public static String[] thinkDescriptions() {
        return new String[]{"直接回答，最快", "想一点点", "先想再答", "想得更深",
                "想得很深，慢一些", "想得最深，最慢"};
    }

    public static String modelHeader(int total) {
        return "选择要保存的模型（共 " + total + " 个）";
    }

    public static String modelSearchHint() {
        return "🔍 搜索模型名（如 deepseek / claude）";
    }

    public static String clearAllButton() {
        return "清空选择";
    }

    public static String selectAllFilteredButton() {
        return "全选当前筛选结果";
    }

    public static String addedSuffix() {
        return "  （已添加）";
    }

    public static String selectedCount(int selected) {
        return "已选 " + selected + " 个";
    }

    public static String noModelMatch() {
        return "没有匹配的模型";
    }

    public static String selectedCountWithShown(int selected, int shown) {
        return "已选 " + selected + " 个（显示 " + shown + " 个）";
    }

    public static String saveCheckedButton() {
        return "保存勾选的";
    }

    public static String savedToast(int count) {
        return "已保存 " + count + " 个模型到列表（记得点「保存」写入服务商）";
    }
}