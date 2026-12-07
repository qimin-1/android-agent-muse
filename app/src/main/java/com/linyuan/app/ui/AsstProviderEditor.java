package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.assistant.AsstProviderStore;
import com.linyuan.app.core.CommonLabels;

import java.util.ArrayList;
import java.util.List;

/** 子智能体服务商编辑器：名称/地址/Key、模型池筛选与勾选、一键获取/测试、保存。V3-015 外提。 */
final class AsstProviderEditor {

    private final AsstProviderPanel p;
    private final Activity act;
    private final UiHost host;

    AsstProviderEditor(AsstProviderPanel p) {
        this.p = p;
        this.act = p.act;
        this.host = p.host;
    }

    void show(final AsstProviderStore.Prov existing, final Runnable onSaved, final Runnable onChanged) {
        final AsstProviderStore.Prov cur =
                existing == null ? new AsstProviderStore.Prov() : existing;
        final Dialog d = new Dialog(act);
        LinearLayout root = buildEditorRoot();
        addEditorTitle(root, existing, cur);

        final EditorFields fields = addEditorFields(root, cur);
        final EditText urlEd = fields.urlEd;
        final EditText keyEd = fields.keyEd;

        root.addView(p.mkFieldLabel(AsstProviderText.modelLabel()));
        final List<String> modelSel = new ArrayList<>(AsstProviderStore.parseModels(cur.models));
        final List<String> modelPool = new ArrayList<>(modelSel);
        final EditText modelSearch = addModelSearchBox(root);

        final ModelOps ops = addModelOpRow(root);
        final TextView modelCount = ops.modelCount;
        final TextView mClear = ops.mClear;
        final TextView mAll = ops.mAll;

        final ModelBox box = addModelListBox(root);
        final LinearLayout modelListBox = box.modelListBox;

        final String[] modelFilter = {""};
        final Runnable[] renderModels = new Runnable[1];
        renderModels[0] = () ->
                renderModelRows(modelListBox, modelSel, modelPool, modelCount, modelFilter);
        renderModels[0].run();

        addModelSearchWatcher(modelSearch, modelFilter, renderModels);
        addModelOpListeners(mClear, mAll, modelSel, modelPool, modelFilter, renderModels);
        addManualModelRow(root, modelPool, modelSel, renderModels);
        p.addToolRowForEditor(root, urlEd, keyEd, modelSel, modelPool, renderModels);

        final TextView save = addEditorFooter(root, d);
        wireEditorSave(save, fields, modelSel, cur, d, onSaved, onChanged);

        showEditorDialog(d, root);
    }

    private LinearLayout buildEditorRoot() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(18));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(16), host.dp(12), host.dp(16), host.dp(10));
        return root;
    }

    private void addEditorTitle(LinearLayout root, AsstProviderStore.Prov existing,
                                AsstProviderStore.Prov cur) {
        TextView t = new TextView(act);
        t.setText(existing == null ? AsstProviderText.newTitle() : AsstProviderText.editTitle(cur.name));
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        root.addView(t);
    }

    private EditorFields addEditorFields(LinearLayout root, AsstProviderStore.Prov cur) {
        root.addView(p.mkFieldLabel(AsstProviderText.nameLabel()));
        final EditText nameEd = p.mkEditor(cur.name, AsstProviderText.nameHint(), 1, false);
        root.addView(nameEd);

        root.addView(p.mkFieldLabel(AsstProviderText.urlLabel()));
        final EditText urlEd = p.mkEditor(cur.baseUrl, "https://…/v1", 1, false);
        root.addView(urlEd);

        root.addView(p.mkFieldLabel(AsstProviderText.keyLabel()));
        final EditText keyEd = p.mkEditor(cur.apiKey, "sk-…", 1, false);
        keyEd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(keyEd);
        return new EditorFields(nameEd, urlEd, keyEd);
    }

    private EditText addModelSearchBox(LinearLayout root) {
        final EditText modelSearch = p.mkEditor("", AsstProviderText.searchHint(), 1, false);
        LinearLayout.LayoutParams mslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mslp.setMargins(0, host.dp(3), 0, 0);
        root.addView(modelSearch, mslp);
        return modelSearch;
    }

    private ModelOps addModelOpRow(LinearLayout root) {
        LinearLayout mOpRow = new LinearLayout(act);
        mOpRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams morlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        morlp.setMargins(0, host.dp(6), 0, 0);
        mOpRow.setLayoutParams(morlp);
        final TextView modelCount = new TextView(act);
        modelCount.setTextColor(host.col(R.color.muted));
        modelCount.setTextSize(11);
        mOpRow.addView(modelCount, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mClear = p.mkSheetBtn(AsstProviderText.clear());
        mClear.setBackgroundResource(R.drawable.btn_ghost);
        mOpRow.addView(mClear);
        TextView mAll = p.mkSheetBtn(AsstProviderText.selectAll());
        mAll.setTextColor(host.col(R.color.onAccent));
        mAll.setBackgroundResource(R.drawable.btn_primary);
        mAll.setPadding(host.dp(14), host.dp(6), host.dp(14), host.dp(6));
        LinearLayout.LayoutParams malp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        malp.setMarginStart(host.dp(6));
        mOpRow.addView(mAll, malp);
        root.addView(mOpRow);
        return new ModelOps(modelCount, mClear, mAll);
    }

    private ModelBox addModelListBox(LinearLayout root) {
        final LinearLayout modelListBox = new LinearLayout(act);
        modelListBox.setOrientation(LinearLayout.VERTICAL);
        final MaxHeightScrollView modelScroll = new MaxHeightScrollView(act);
        modelScroll.setMaxHeightPx(
                (int) (act.getResources().getDisplayMetrics().heightPixels * 0.24f));
        modelScroll.addView(modelListBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams mscp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mscp.setMargins(0, host.dp(6), 0, 0);
        root.addView(modelScroll, mscp);
        return new ModelBox(modelListBox);
    }

    private void renderModelRows(LinearLayout modelListBox, List<String> modelSel,
                                 List<String> modelPool, TextView modelCount, String[] modelFilter) {
        modelListBox.removeAllViews();
        String f = modelFilter[0].toLowerCase();
        int shown = 0;
        for (final String m : modelPool) {
            if (!f.isEmpty() && !m.toLowerCase().contains(f)) {
                continue;
            }
            shown++;
            LinearLayout mrow = new LinearLayout(act);
            mrow.setOrientation(LinearLayout.HORIZONTAL);
            mrow.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable mrb = new GradientDrawable();
            mrb.setColor(host.col(R.color.bg));
            mrb.setCornerRadius(host.dp(10));
            mrb.setStroke(host.dp(1), modelSel.contains(m)
                    ? host.col(R.color.accent) : host.col(R.color.border));
            mrow.setBackground(mrb);
            mrow.setPadding(host.dp(10), host.dp(2), host.dp(10), host.dp(2));
            LinearLayout.LayoutParams mrp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mrp.setMargins(0, 0, 0, host.dp(4));
            mrow.setLayoutParams(mrp);
            final CheckBox mcb = new CheckBox(act);
            mcb.setText(m);
            mcb.setTextColor(host.col(R.color.text));
            mcb.setTextSize(12);
            mcb.setChecked(modelSel.contains(m));
            mcb.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            mcb.setOnCheckedChangeListener((b, on) -> {
                if (on) {
                    if (!modelSel.contains(m)) {
                        modelSel.add(m);
                    }
                } else {
                    modelSel.remove(m);
                }
                modelCount.setText(AsstProviderText.selected(modelSel.size(), modelPool.size()));
            });
            mrow.setOnClickListener(v -> mcb.setChecked(!mcb.isChecked()));
            mrow.addView(mcb);
            modelListBox.addView(mrow);
        }
        if (shown == 0) {
            TextView none = new TextView(act);
            none.setText(modelPool.isEmpty()
                    ? AsstProviderText.noModels()
                    : AsstProviderText.noMatch());
            none.setTextColor(host.col(R.color.faint));
            none.setTextSize(11.5f);
            none.setPadding(host.dp(2), host.dp(8), host.dp(2), host.dp(8));
            modelListBox.addView(none);
        }
        modelCount.setText(AsstProviderText.selected(modelSel.size(), modelPool.size()));
    }

    private void addModelSearchWatcher(EditText modelSearch, final String[] modelFilter,
                                       final Runnable[] renderModels) {
        modelSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                // 不需要处理
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                // 不需要处理
            }

            @Override
            public void afterTextChanged(Editable e) {
                modelFilter[0] = e == null ? "" : e.toString().trim();
                renderModels[0].run();
            }
        });
    }

    private void addModelOpListeners(TextView mClear, TextView mAll, final List<String> modelSel,
                                     final List<String> modelPool, final String[] modelFilter,
                                     final Runnable[] renderModels) {
        mClear.setOnClickListener(v -> {
            modelSel.clear();
            renderModels[0].run();
        });
        mAll.setOnClickListener(v -> {
            String f = modelFilter[0].toLowerCase();
            for (String m : modelPool) {
                if (!f.isEmpty() && !m.toLowerCase().contains(f)) {
                    continue;
                }
                if (!modelSel.contains(m)) {
                    modelSel.add(m);
                }
            }
            renderModels[0].run();
        });
    }

    private void addManualModelRow(LinearLayout root, final List<String> modelPool,
                                   final List<String> modelSel, final Runnable[] renderModels) {
        LinearLayout mAddRow = new LinearLayout(act);
        mAddRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams marlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        marlp.setMargins(0, host.dp(6), 0, 0);
        mAddRow.setLayoutParams(marlp);
        final EditText mOne = p.mkEditor("", AsstProviderText.manualHint(), 1, false);
        mAddRow.addView(mOne, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mAdd = p.mkSheetBtn(AsstProviderText.addModel());
        mAdd.setTextColor(host.col(R.color.accent));
        mAdd.setBackgroundResource(R.drawable.btn_secondary);
        mAdd.setPadding(host.dp(12), host.dp(6), host.dp(12), host.dp(6));
        LinearLayout.LayoutParams maalp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        maalp.setMarginStart(host.dp(6));
        mAdd.setOnClickListener(v -> {
            String nm = mOne.getText() == null ? "" : mOne.getText().toString().trim();
            if (nm.isEmpty()) {
                host.toast(AsstProviderText.modelNameFirst());
                return;
            }
            if (modelPool.contains(nm)) {
                host.toast(AsstProviderText.modelListed());
                return;
            }
            modelPool.add(nm);
            if (!modelSel.contains(nm)) {
                modelSel.add(nm);
            }
            mOne.setText("");
            renderModels[0].run();
        });
        mAddRow.addView(mAdd, maalp);
        root.addView(mAddRow);
    }

    private TextView addEditorFooter(LinearLayout root, final Dialog d) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(12), 0, 0);
        row.setLayoutParams(rlp);
        TextView cancel = p.mkSheetBtn(CommonLabels.cancel());
        cancel.setOnClickListener(v -> d.dismiss());
        row.addView(cancel);
        row.addView(new android.view.View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView save = p.mkSheetBtn(CommonLabels.save());
        save.setTextColor(host.col(R.color.onAccent));
        save.setBackgroundResource(R.drawable.btn_primary);
        save.setPadding(host.dp(18), host.dp(6), host.dp(18), host.dp(6));
        row.addView(save);
        root.addView(row);
        return save;
    }

    private void wireEditorSave(TextView save, EditorFields fields, List<String> modelSel,
                                AsstProviderStore.Prov cur, Dialog d, Runnable onSaved,
                                Runnable onChanged) {
        final EditText nameEd = fields.nameEd;
        final EditText urlEd = fields.urlEd;
        final EditText keyEd = fields.keyEd;
        save.setOnClickListener(v -> {
            String nm = nameEd.getText() == null ? "" : nameEd.getText().toString().trim();
            String url = urlEd.getText() == null ? "" : urlEd.getText().toString().trim();
            if (nm.isEmpty()) {
                host.toast(AsstProviderText.nameFirst());
                return;
            }
            if (url.isEmpty()) {
                host.toast(AsstProviderText.urlRequired());
                return;
            }
            AsstProviderStore.Prov other = AsstProviderStore.byName(act, nm);
            if (other != null && !other.id.equals(cur.id)) {
                host.toast(AsstProviderText.duplicateName(nm));
                return;
            }
            cur.name = nm;
            cur.baseUrl = url;
            cur.apiKey = keyEd.getText() == null ? "" : keyEd.getText().toString().trim();
            cur.models = AsstProviderStore.joinModels(modelSel);
            AsstProviderStore.save(act, cur);
            host.toast(AsstProviderText.saved(cur.name));
            d.dismiss();
            if (onSaved != null) {
                onSaved.run();
            }
            if (onChanged != null) {
                onChanged.run();
            }
        });
    }

    private void showEditorDialog(Dialog d, LinearLayout root) {
        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.92F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
        d.show();
    }

    /** 编辑弹层的三个输入框。 */
    private static final class EditorFields {
        final EditText nameEd;
        final EditText urlEd;
        final EditText keyEd;

        EditorFields(EditText nameEd, EditText urlEd, EditText keyEd) {
            this.nameEd = nameEd;
            this.urlEd = urlEd;
            this.keyEd = keyEd;
        }
    }

    /** 模型区顶部的计数与「清空 / 全选」两个按钮。 */
    private static final class ModelOps {
        final TextView modelCount;
        final TextView mClear;
        final TextView mAll;

        ModelOps(TextView modelCount, TextView mClear, TextView mAll) {
            this.modelCount = modelCount;
            this.mClear = mClear;
            this.mAll = mAll;
        }
    }

    /** 模型列表容器。 */
    private static final class ModelBox {
        final LinearLayout modelListBox;

        ModelBox(LinearLayout modelListBox) {
            this.modelListBox = modelListBox;
        }
    }
}