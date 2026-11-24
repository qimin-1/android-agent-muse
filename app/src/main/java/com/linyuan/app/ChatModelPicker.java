package com.linyuan.app;

import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.BaseUrlText;
import com.linyuan.app.core.ModelMatch;
import com.linyuan.app.core.ProviderChoiceText;
import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.core.TaskModelPickerText;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.groupchat.GroupChatManager;
import com.linyuan.app.ui.MaxHeightScrollView;
import com.linyuan.app.ui.ThinkLevelPicker;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * 输入框上方的模型入口（r635 从 MainActivity 外提）：思考档位滑杆 + 加号面板的「只切服务商」。
 *
 * <p>「服务商 → 模型」两步选择里，档位卡点模型名只改 model，服务商列表点一行整体换地址与密钥；
 * 档位值同时写进 settings 与偏好（`thinkLevel5`），并同步设置页那个思考开关。
 */
final class ChatModelPicker {

    interface Host {
        Activity activity();

        <T extends View> T find(int id);

        AppSettings settings();

        AppDatabase db();

        GroupChatManager groupChat();

        SharedPreferences prefs();

        int thinkLevel();

        void setThinkLevel(int level);

        /** 设置页的「思考」开关跟着档位走。 */
        void setThinkingSwitchChecked(boolean on);

        MainActivity.ProviderRef providerRef(String baseUrl, boolean asstFirst, String preferModel);

        boolean isDarkTheme();

        int dp(int value);

        int col(int resId);

        void toast(String text);
    }

    private final Host host;

    private Button thinkLevelButton;
    private TextView thinkLevelHint;

    ChatModelPicker(Host host) {
        this.host = host;
    }

    /** 读档位偏好 → 写回 settings → 渲染按钮 → 接上弹窗。 */
    void init() {
        final Activity act = host.activity();
        thinkLevelButton = host.find(R.id.thinkLevelButton);
        thinkLevelHint = host.find(R.id.thinkLevelHint);

        int level = host.prefs().getInt("thinkLevel5",
                host.settings().enableThinking ? (host.settings().enableDeepThinking ? 4 : 2) : 0);
        host.setThinkLevel(ReasoningNegotiator.clampLevel(level));
        host.settings().thinkLevel = host.thinkLevel();
        updateThinkLevelUi();
        if (thinkLevelButton != null) {
            thinkLevelButton.setOnClickListener(v -> showThinkLevelPicker());
        }
    }

    void updateThinkLevelUi() {
        if (thinkLevelButton == null) {
            return;
        }
        thinkLevelButton.setAllCaps(false);
        thinkLevelButton.setText(shortModelLabel());
        if (thinkLevelHint != null) {
            thinkLevelHint.setText("");
        }
    }

    private String shortModelLabel() {
        return com.linyuan.app.core.ModelLabel.shortName(host.settings().model);
    }

    /**
     * 输入框上方模型按钮的弹窗：思考档位 + 点模型名切模型（用户 2026-10-15 定）。
     * 加号面板的「服务商」只切服务商，模型清单改在这里点名字展开（{@link #showProviderPicker()}）。
     */
    private void showThinkLevelPicker() {
        showThinkLevelSlider(host.thinkLevel(), shortModelLabel(), chatModelSource(),
                lv -> applyThinkLevel(lv));
    }

    /**
     * 思考档位滑杆弹窗（主对话与助手面板共用；用户 2026-10-15 定：两处要同一个面板）。
     * modelLabel 显示在档位字下方；onPicked 只在档位真的变过时回调。
     * src 是"点模型名展开的那份清单"的来源；null 或清单为空 = 名字不可点（两边各自提供）。
     */
    void showThinkLevelSlider(int currentLevel, String modelLabel, final ThinkLevelPicker.ModelSource src,
                              final java.util.function.IntConsumer onPicked) {
        ThinkLevelPicker.show(host.activity(), host.isDarkTheme(), host::dp, currentLevel, modelLabel, src, onPicked);
    }

    /** 档位卡的清单来源（主对话）：当前全局服务商的模型；只写 model，不动地址和密钥。 */
    private ThinkLevelPicker.ModelSource chatModelSource() {
        if (host.settings() == null) {
            return null;
        }
        final MainActivity.ProviderRef ref = host.providerRef(
                host.settings().baseUrl, false, host.settings().model);
        if (ref == null || ref.models.isEmpty()) {
            return null;
        }
        return new ThinkLevelPicker.ModelSource() {
            @Override public java.util.List<String> models() { return ref.models; }

            @Override public String current() {
                return host.settings().model == null ? "" : host.settings().model.trim();
            }

            @Override public void pick(String m) {
                host.settings().model = m;
                host.settings().chatModel = m;
                host.prefs().edit()
                        .putString("model", m)
                        .putString("chatModel", m)
                        .apply();
                updateThinkLevelUi();
                host.toast(ProviderChoiceText.switchedModel(m));
            }
        };
    }

    /**
     * 加号面板的「服务商」：**只切服务商**（用户 2026-10-15 定：模型改在档位卡里点名字切）。
     * 换服务商时尽量沿用同名模型，新服务商没有就用它的第一个模型。
     */
    /** 跟随主题的弹窗卡片底。`StyledDialog.card()` 是硬编码白底 —— 深色主题下会露出一圈白边
     *  （用户 2026-10-16 报的就是这个）。 */
    private LinearLayout themedCard() {
        final boolean dark = host.isDarkTheme();
        LinearLayout box = new LinearLayout(host.activity());
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(dark ? 0xFF141A28 : 0xFFFFFFFF);
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), dark ? 0xFF273349 : 0xFFE7E1D6);
        box.setBackground(bg);
        box.setPadding(host.dp(18), host.dp(16), host.dp(18), host.dp(14));
        return box;
    }

    void showProviderPicker() {
        final Activity act = host.activity();
        LinearLayout box = themedCard();
        final android.app.Dialog[] dref = new android.app.Dialog[1];

        final List<AppDatabase.GmProvider> providers = host.db().listGmProviders();
        if (providers.isEmpty()) {
            TextView empty = new TextView(act);
            empty.setText(ProviderChoiceText.emptyProviders());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(12);
            empty.setLineSpacing(host.dp(2), 1f);
            box.addView(empty);
            Button go = StyledDialog.primaryBtn(act, TaskModelPickerText.goAddProviderButton());
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.topMargin = host.dp(10);
            box.addView(go, glp);
            go.setOnClickListener(v -> {
                if (dref[0] != null) {
                    dref[0].dismiss();
                }
                if (host.groupChat() != null) {
                    host.groupChat().showProviderManagerDialog();
                }
            });
        } else {
            MaxHeightScrollView sv = new MaxHeightScrollView(act);
            sv.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.52f));
            LinearLayout list = new LinearLayout(act);
            list.setOrientation(LinearLayout.VERTICAL);
            sv.addView(list);
            for (final AppDatabase.GmProvider p : providers) {
                LinearLayout row = buildProviderPickRow(p);
                row.setOnClickListener(v -> {
                    if (dref[0] != null) {
                        dref[0].dismiss();
                    }
                    applyProviderOnly(p);
                });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.setMargins(0, 0, 0, host.dp(6));
                list.addView(row, rlp);
            }
            box.addView(sv);
        }

        dref[0] = StyledDialog.show(act, box);
    }

    /** 弹窗里的一行服务商（当前在用的那个高亮）。 */
    private LinearLayout buildProviderPickRow(final AppDatabase.GmProvider p) {
        final Activity act = host.activity();
        AppSettings settings = host.settings();
        boolean current = p.baseUrl != null && settings.baseUrl != null
                && p.baseUrl.equalsIgnoreCase(settings.baseUrl.trim());
        // 同一个地址可能挂着两个服务商（真机：面板 / biji 都在 api.websearch.cn 下）。
        // 那种情况下"当前"只算清单里含当前模型的那个，否则两行都标当前，点错一行模型就被换掉了。
        String curModel = settings.model == null ? "" : settings.model.trim();
        if (current && !ModelMatch.contains(p.modelList(), curModel)) {
            for (AppDatabase.GmProvider q : host.db().listGmProviders()) {
                if (q.id == p.id) {
                    continue;
                }
                if (!BaseUrlText.normalize(q.baseUrl).equalsIgnoreCase(BaseUrlText.normalize(p.baseUrl))) {
                    continue;
                }
                if (ModelMatch.contains(q.modelList(), curModel)) {
                    current = false;
                    break;
                }
            }
        }
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable rowBg = new GradientDrawable();
        rowBg.setColor(host.col(current ? R.color.accentSoft : R.color.surfaceInput));
        rowBg.setCornerRadius(host.dp(12));
        rowBg.setStroke(host.dp(1), host.col(current ? R.color.accent : R.color.border));
        row.setBackground(rowBg);
        row.setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(10));

        TextView t = new TextView(act);
        t.setText(ProviderChoiceText.providerRow(p.name, current));
        t.setTextColor(host.col(current ? R.color.accent : R.color.text));
        t.setTextSize(14);
        if (current) {
            t.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        row.addView(t);

        TextView d = new TextView(act);
        d.setText(ProviderChoiceText.plainSubtitle(p.baseUrl, p.modelList().size()));
        d.setTextColor(host.col(R.color.muted));
        d.setTextSize(11);
        d.setPadding(0, host.dp(3), 0, 0);
        row.addView(d);
        return row;
    }

    /**
     * 选中一个服务商：地址 + 密钥整体换过去，模型尽量沿用同名的（新服务商没有就用它第一个）。
     * 模型不再在这里走第二步选择（用户 2026-10-15 定）。
     */
    private void applyProviderOnly(final AppDatabase.GmProvider p) {
        AppSettings settings = host.settings();
        List<String> models = p.modelList();
        String cur = settings.model == null ? "" : settings.model.trim();
        String next = models.isEmpty() ? cur : models.get(0);
        for (String m : models) {
            if (m != null && m.trim().equalsIgnoreCase(cur)) {
                next = m.trim();
                break;
            }
        }
        settings.baseUrl = p.baseUrl;
        settings.chatBaseUrl = p.baseUrl;
        settings.apiKey = p.apiKey == null ? "" : p.apiKey;
        settings.chatApiKey = settings.apiKey;
        settings.model = next;
        settings.chatModel = next;
        host.prefs().edit()
                .putString("baseUrl", settings.baseUrl)
                .putString("chatBaseUrl", settings.chatBaseUrl)
                .putString("apiKey", settings.apiKey)
                .putString("chatApiKey", settings.chatApiKey)
                .putString("model", settings.model)
                .putString("chatModel", settings.chatModel)
                .apply();
        updateThinkLevelUi();
        if (models.isEmpty()) {
            host.toast(ProviderChoiceText.appliedEmpty(p.name));
        } else {
            host.toast(ProviderChoiceText.appliedWithModel(p.name, next));
        }
    }

    private void applyThinkLevel(int level) {
        host.setThinkLevel(ReasoningNegotiator.clampLevel(level));

        AppSettings settings = host.settings();
        settings.enableThinking = host.thinkLevel() >= 1;
        settings.enableDeepThinking = host.thinkLevel() >= 3;
        settings.thinkLevel = host.thinkLevel();
        host.prefs().edit()
                .putBoolean("enableThinking", settings.enableThinking)
                .putBoolean("enableDeepThinking", settings.enableDeepThinking)
                .putInt("thinkLevel5", host.thinkLevel())
                .apply();
        host.setThinkingSwitchChecked(settings.enableThinking);
        updateThinkLevelUi();
        host.toast(ProviderChoiceText.thinkApplied(ReasoningNegotiator.levelName(host.thinkLevel())));
    }
}