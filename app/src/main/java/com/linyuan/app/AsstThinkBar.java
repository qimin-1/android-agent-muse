package com.linyuan.app;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.ui.ThinkLevelPicker;
import com.linyuan.app.R;

/** 输入框上方的模型名按钮与思考档位滑杆（r627 从 AssistantPanel 外提）。 */
final class AsstThinkBar {

    interface Host {
        MainActivity activity();

        String model();

        void model(String m);

        String baseUrl();

        void baseUrl(String b);

        String apiKey();

        void apiKey(String k);

        int thinkLevel();

        void thinkLevel(int lv);

        void saveConfig();

        void refreshPlusModel();

        void refreshModelLine();
    }

    private final Host host;

    AsstThinkBar(Host host) {
        this.host = host;
    }

    private MainActivity act() { return host.activity(); }

    /** 输入框上方这个按钮：外观与主对话那个一致（模型名卡片），点开是思考档位滑杆。 */
    TextView addTo(LinearLayout root) {
        LinearLayout thinkBar = new LinearLayout(act());
        thinkBar.setGravity(Gravity.CENTER_VERTICAL);
        thinkBar.setMinimumHeight(act().dp(48));

        // 输入框上方这个按钮：外观与主对话那个一致（模型名卡片），
        // 点开是**思考档位滑杆**（与主对话同一个弹窗）。
        // 服务商/模型的选择在加号面板里，不在这里重复（用户 2026-10-15 定）。
        TextView thinkBtn = new TextView(act());
        thinkBtn.setTextColor(act().col(R.color.accent));
        thinkBtn.setTextSize(13);
        thinkBtn.setBackgroundResource(R.drawable.model_btn_card);
        thinkBtn.setGravity(Gravity.CENTER);
        thinkBtn.setPadding(act().dp(14), 0, act().dp(14), 0);
        thinkBtn.setOnClickListener(v -> pickLevel());
        thinkBar.addView(thinkBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, act().dp(28)));
        refreshLabel(thinkBtn);

        thinkBar.addView(new View(act()), new LinearLayout.LayoutParams(0, 1, 1f));

        root.addView(thinkBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return thinkBtn;
    }

    /** 按钮上显示当前模型名；面板没单独设过就显示主对话在用的那个（与发送时一致）。 */
    void refreshLabel(TextView thinkBtn) {
        if (thinkBtn == null) return;
        String m = notBlank(host.model()) ? host.model() : act().currentChatModelLabel();
        thinkBtn.setText(notBlank(m) ? AsstHubPanel.shortModel(m) : AssistantText.pickModel());
    }

    /**
     * 思考档位滑杆：与主对话同一个弹窗（用户 2026-10-15 定）。
     *
     * <p>模型清单来源（用户 2026-10-19 定）：**主助手只看设置页的全局服务商**
     * （`asstFirst=false`）。「子智能体服务商」（原「助手服务商」，2026-10-20 更名）
     * 是**子智能体专用**的，不该出现在主助手这里 —— 加号面板的「选模型」同样只列全局服务商。
     */
    void pickLevel() {
        final String effBase = notBlank(host.baseUrl()) ? host.baseUrl().trim() : act().currentChatBaseUrl();
        final String effModel = notBlank(host.model()) ? host.model().trim() : act().currentChatModelLabel();
        final MainActivity.ProviderRef ref = act().providerByBaseUrl(effBase, false, effModel);
        final ThinkLevelPicker.ModelSource src = (ref == null || ref.models.isEmpty())
                ? null : new ThinkLevelPicker.ModelSource() {
            @Override public java.util.List<String> models() { return ref.models; }

            @Override public String current() {
                return notBlank(host.model()) ? host.model().trim() : act().currentChatModelLabel();
            }

            @Override public void pick(String m) {
                host.model(m);
                // 选完把服务商钉在这一个上：之前"跟随主对话"的话，
                // 主对话以后换了服务商，这个模型可能在新服务商里不存在。
                if (notBlank(ref.baseUrl)) {
                    host.baseUrl(ref.baseUrl);
                    host.apiKey(ref.apiKey == null ? "" : ref.apiKey);
                }
                host.saveConfig();
                host.refreshPlusModel();
                host.refreshModelLine();
                act().toast(AssistantText.assistantWillUse(m));
            }
        };
        act().showThinkLevelSlider(host.thinkLevel(),
                notBlank(host.model()) ? AsstHubPanel.shortModel(host.model()) : act().currentChatModelLabel(),
                src,
                lv -> {
                    host.thinkLevel(ReasoningNegotiator.clampLevel(lv));
                    host.saveConfig();
                });
    }

    private static boolean notBlank(String s) { return s != null && !s.trim().isEmpty(); }
}