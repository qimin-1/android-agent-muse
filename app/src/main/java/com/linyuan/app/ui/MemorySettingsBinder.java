package com.linyuan.app.ui;

import android.app.Activity;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.MemoryScanText;
import com.linyuan.app.core.ModelConfigText;
import com.linyuan.app.core.ThinkLevelText;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.MemoryConsolidator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * 设置页「记忆整理模型 + 历史扫描」的绑定（V3-081 从 MainActivity 原样外提）。
 *
 * <p>模型选择器、保存按钮、扫描按钮与失败原因行都只通过 Host 访问 Activity/设置/数据库；
 * 留空仍回落到主对话模型/地址/密钥，扫描空列表仍立刻返回，按钮禁用/恢复顺序不变。
 */
public final class MemorySettingsBinder {

    public interface Host {
        Activity activity();

        AppSettings settings();

        AppDatabase db();

        SharedPreferences prefs();

        void toast(String text);

        void bindModelButton(Button button, String modelName);

        void pickProviderThenModel(EditText baseEt, EditText modelEt, Consumer<String> keySink);

        void refreshModelButtons();

        void bindAuxThinkButton(int buttonId, String prefsKey, String label);
    }

    private final Host host;
    private TextView lastErrorView;

    public MemorySettingsBinder(Host host) {
        this.host = host;
    }

    /** 收尾时把「最近一次整理失败原因」视图交给本类，并立即刷新一次。 */
    public void bindLastErrorView(TextView view) {
        lastErrorView = view;
        showLastError();
    }

    /** 绑定整块设置：字段、选择器、保存、扫描。 */
    public void bind() {
        Activity activity = host.activity();
        EditText memoryModelEt = activity.findViewById(R.id.memoryModelEdit);
        EditText memoryBaseEt = activity.findViewById(R.id.memoryBaseUrlEdit);
        Button memorySaveBtn = activity.findViewById(R.id.memorySaveModelButton);
        Button pickMemory = activity.findViewById(R.id.pickMemoryProviderButton);
        bindModelPicker(pickMemory, memoryBaseEt, memoryModelEt);
        if (memoryModelEt != null) {
            memoryModelEt.setText(host.settings().memoryModel);
        }
        if (memoryBaseEt != null) {
            memoryBaseEt.setText(host.settings().memoryBaseUrl);
        }
        host.bindAuxThinkButton(R.id.memoryThinkButton, "memoryThinkLevel", ThinkLevelText.memoryLabel());
        bindSaveButton(memorySaveBtn, memoryModelEt, memoryBaseEt);

        final Button memoryScanBtn = activity.findViewById(R.id.memoryScanAllButton);
        final TextView memoryScanStatus = activity.findViewById(R.id.memoryScanStatus);
        bindScanButton(memoryScanBtn, memoryScanStatus);
    }

    private void bindModelPicker(Button pickMemory, EditText memoryBaseEt, EditText memoryModelEt) {
        if (pickMemory != null && memoryBaseEt != null && memoryModelEt != null) {
            final EditText mb = memoryBaseEt;
            final EditText mm = memoryModelEt;
            host.bindModelButton(pickMemory, host.settings().memoryModel);
            pickMemory.setOnClickListener(v -> host.pickProviderThenModel(mb, mm, key -> {
                host.settings().memoryApiKey = key;
                host.prefs().edit().putString("memoryApiKey", key).apply();
            }));
        }
    }

    private void bindSaveButton(Button memorySaveBtn, EditText memoryModelEt, EditText memoryBaseEt) {
        if (memorySaveBtn != null) {
            memorySaveBtn.setOnClickListener(v -> {
                host.settings().memoryModel = memoryModelEt == null ? "" : memoryModelEt.getText().toString().trim();
                host.settings().memoryBaseUrl = memoryBaseEt == null ? "" : memoryBaseEt.getText().toString().trim();
                host.prefs().edit()
                        .putString("memoryModel", host.settings().memoryModel)
                        .putString("memoryBaseUrl", host.settings().memoryBaseUrl)
                        .putString("memoryApiKey", host.settings().memoryApiKey)
                        .apply();
                host.refreshModelButtons();
                host.toast(ModelConfigText.memorySaved());
            });
        }
    }

    private void bindScanButton(final Button memoryScanBtn, final TextView memoryScanStatus) {
        if (memoryScanBtn != null) {
            memoryScanBtn.setOnClickListener(v -> {
                final List<Long> convs = host.db().conversationsWithUnprocessed();
                if (convs.isEmpty()) {
                    if (memoryScanStatus != null) {
                        memoryScanStatus.setText(MemoryScanText.emptyStatus());
                    }
                    host.toast(MemoryScanText.emptyToast());
                    return;
                }
                memoryScanBtn.setEnabled(false);
                if (memoryScanStatus != null) {
                    memoryScanStatus.setText(MemoryScanText.startStatus(convs.size()));
                }
                if (lastErrorView != null) {
                    lastErrorView.setVisibility(TextView.GONE);
                }
                host.toast(MemoryScanText.startToast(convs.size()));
                MemoryConsolidator.get(host.activity(), host.db()).scanAllHistory(host.settings(), () -> {
                    memoryScanBtn.setEnabled(true);
                    String err = MemoryConsolidator.lastErrorText();
                    if (memoryScanStatus != null) {
                        memoryScanStatus.setText(MemoryScanText.doneStatus(!err.isEmpty()));
                    }
                    showLastError();
                    host.toast(MemoryScanText.doneToast(!err.isEmpty()));
                });
            });
        }
    }

    /** 最近一次整理失败原因；没有失败就隐藏。 */
    public void showLastError() {
        TextView v = lastErrorView;
        if (v == null) {
            return;
        }
        String err = MemoryConsolidator.lastErrorText();
        if (err == null || err.trim().isEmpty()) {
            v.setVisibility(TextView.GONE);
            return;
        }
        long at = MemoryConsolidator.lastErrorTime();
        String when = at > 0
                ? new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(at))
                : "";
        v.setText(MemoryScanText.lastError(when, err));
        v.setVisibility(TextView.VISIBLE);
    }
}