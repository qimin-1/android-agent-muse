package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.assistant.AsstProviderStore;

import com.linyuan.app.core.CommonLabels;
import java.util.ArrayList;
import java.util.List;

/** 子智能体服务商：列表 + 新建/编辑弹层。 */
public class AsstProviderPanel {

    private final Activity act;
    private final UiHost host;

    public AsstProviderPanel(Activity act, UiHost host) {
        this.act = act;
        this.host = host;
    }

    public void showManager(final Runnable onChanged) {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildManagerRoot();
        TextView add = addManagerHead(root);
        final LinearLayout list = addManagerList(root);
        addManagerClose(root, d);

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            list.removeAllViews();
            rebuildManagerList(list, rebuild, onChanged);
        };
        rebuild[0].run();
        add.setOnClickListener(v ->
                showAsstProviderEditor(null, rebuild[0], onChanged));

        d.setContentView(root);
        applyManagerWindow(d);
        d.show();
    }

    private LinearLayout buildManagerRoot() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(18));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(10));
        return root;
    }

    private TextView addManagerHead(LinearLayout root) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(act);
        title.setText(AsstProviderText.title());
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        head.addView(title);
        head.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView add = mkSheetBtn(AsstProviderText.add());
        add.setTextColor(host.col(R.color.accent));
        head.addView(add);
        root.addView(head);
        return add;
    }

    private LinearLayout addManagerList(LinearLayout root) {
        final LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.5f));
        sc.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, host.dp(8), 0, 0);
        root.addView(sc, slp);
        return list;
    }

    private void addManagerClose(LinearLayout root, final Dialog d) {
        LinearLayout foot = new LinearLayout(act);
        foot.setGravity(Gravity.END);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.setMargins(0, host.dp(10), 0, 0);
        foot.setLayoutParams(flp);
        TextView close = mkSheetBtn(CommonLabels.close());
        close.setOnClickListener(v -> d.dismiss());
        foot.addView(close);
        root.addView(foot);
    }

    private void rebuildManagerList(final LinearLayout list, final Runnable[] rebuild,
                                    final Runnable onChanged) {
        List<AsstProviderStore.Prov> provs = AsstProviderStore.list(act);
        if (provs.isEmpty()) {
            TextView empty = new TextView(act);
            empty.setText(AsstProviderText.empty());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(11.5f);
            empty.setLineSpacing(host.dp(2), 1f);
            empty.setPadding(host.dp(2), host.dp(6), host.dp(2), host.dp(8));
            list.addView(empty);
        }
        for (AsstProviderStore.Prov p : provs) {
            addProviderCard(list, p, rebuild[0], onChanged);
        }
    }

    private void addProviderCard(LinearLayout list, AsstProviderStore.Prov p,
                               Runnable rebuildOne, Runnable onChanged) {
        LinearLayout card = buildProviderCardShell();
        card.addView(buildProviderBody(p));
        addProviderEditButton(card, p, rebuildOne, onChanged);
        addProviderDeleteButton(card, p, rebuildOne, onChanged);
        list.addView(card);
    }

    /** 服务商卡片外壳：横排居中、12dp 圆角、1dp 描边、10/8/6/8 内边距、下方 6dp。 */
    private LinearLayout buildProviderCardShell() {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(host.col(R.color.bg));
        cb.setCornerRadius(host.dp(12));
        cb.setStroke(host.dp(1), host.col(R.color.border));
        card.setBackground(cb);
        card.setPadding(host.dp(10), host.dp(8), host.dp(6), host.dp(8));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, host.dp(6));
        card.setLayoutParams(cp);
        return card;
    }

    /** 卡片主体：🏢 名称（单行截断）+ 「短地址 · N 个模型」两行副标题。 */
    private LinearLayout buildProviderBody(AsstProviderStore.Prov p) {
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nm = new TextView(act);
        nm.setText("🏢 " + p.name);
        nm.setTextColor(host.col(R.color.text));
        nm.setTextSize(13);
        nm.setTypeface(null, Typeface.BOLD);
        nm.setSingleLine(true);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        body.addView(nm);
        TextView meta = new TextView(act);
        int mc = p.modelList().size();
        meta.setText(AsstProviderText.meta(shortUrl(p.baseUrl), mc));
        meta.setTextColor(host.col(R.color.muted));
        meta.setTextSize(11);
        meta.setPadding(0, host.dp(2), 0, 0);
        meta.setMaxLines(1);
        meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        body.addView(meta);
        return body;
    }

    /** 「编辑」按钮：左距 4dp，点开服务商编辑器。 */
    private void addProviderEditButton(LinearLayout card, AsstProviderStore.Prov p,
                                       Runnable rebuildOne, Runnable onChanged) {
        Button edit = mkRowBtn(CommonLabels.edit(), host.col(R.color.accent));
        edit.setOnClickListener(v -> showAsstProviderEditor(p, rebuildOne, onChanged));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.setMarginStart(host.dp(4));
        card.addView(edit, elp);
    }

    /** 「删除」按钮：危险色，二次确认后删库、重建列表并回调。 */
    private void addProviderDeleteButton(LinearLayout card, final AsstProviderStore.Prov p,
                                         final Runnable rebuildOne, final Runnable onChanged) {
        Button del = mkRowBtn(CommonLabels.delete(), host.col(R.color.danger));
        del.setOnClickListener(v -> host.showStyledConfirm(AsstProviderText.deleteTitle(),
                AsstProviderText.deleteMessage(p.name),
                CommonLabels.delete(), true, () -> {
                    AsstProviderStore.delete(act, p.id);
                    host.toast(AsstProviderText.deleted());
                    rebuildOne.run();
                    if (onChanged != null) onChanged.run();
                }));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMarginStart(host.dp(2));
        card.addView(del, dlp);
    }

    private void applyManagerWindow(Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.94F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
    }

    private void showAsstProviderEditor(final AsstProviderStore.Prov existing,
                                        final Runnable onSaved, final Runnable onChanged) {
        final AsstProviderStore.Prov cur =
                existing == null ? new AsstProviderStore.Prov() : existing;
        final Dialog d = new Dialog(act);
        LinearLayout root = buildEditorRoot();
        addEditorTitle(root, existing, cur);

        final EditorFields fields = addEditorFields(root, cur);
        final EditText urlEd = fields.urlEd;
        final EditText keyEd = fields.keyEd;

        root.addView(mkFieldLabel(AsstProviderText.modelLabel()));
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
        addToolRow(root, urlEd, keyEd, modelSel, modelPool, renderModels);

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

    private void addEditorTitle(LinearLayout root, AsstProviderStore.Prov existing, AsstProviderStore.Prov cur) {
        TextView t = new TextView(act);
        t.setText(existing == null ? AsstProviderText.newTitle() : AsstProviderText.editTitle(cur.name));
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        root.addView(t);
    }

    private EditorFields addEditorFields(LinearLayout root, AsstProviderStore.Prov cur) {
        root.addView(mkFieldLabel(AsstProviderText.nameLabel()));
        final EditText nameEd = mkEditor(cur.name, AsstProviderText.nameHint(), 1, false);
        root.addView(nameEd);

        root.addView(mkFieldLabel(AsstProviderText.urlLabel()));
        final EditText urlEd = mkEditor(cur.baseUrl, "https://…/v1", 1, false);
        root.addView(urlEd);

        root.addView(mkFieldLabel(AsstProviderText.keyLabel()));
        final EditText keyEd = mkEditor(cur.apiKey, "sk-…", 1, false);
        keyEd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(keyEd);
        return new EditorFields(nameEd, urlEd, keyEd);
    }

    private EditText addModelSearchBox(LinearLayout root) {
        final EditText modelSearch = mkEditor("", AsstProviderText.searchHint(), 1, false);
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
        TextView mClear = mkSheetBtn(AsstProviderText.clear());
        mClear.setBackgroundResource(R.drawable.btn_ghost);
        mOpRow.addView(mClear);
        TextView mAll = mkSheetBtn(AsstProviderText.selectAll());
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
            if (!f.isEmpty() && !m.toLowerCase().contains(f)) continue;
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
            final android.widget.CheckBox mcb = new android.widget.CheckBox(act);
            mcb.setText(m);
            mcb.setTextColor(host.col(R.color.text));
            mcb.setTextSize(12);
            mcb.setChecked(modelSel.contains(m));
            mcb.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            mcb.setOnCheckedChangeListener((b, on) -> {
                if (on) {
                    if (!modelSel.contains(m)) modelSel.add(m);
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

    private void addModelSearchWatcher(EditText modelSearch, String[] modelFilter, Runnable[] renderModels) {
        modelSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable e) {
                modelFilter[0] = e == null ? "" : e.toString().trim();
                renderModels[0].run();
            }
        });
    }

    private void addModelOpListeners(TextView mClear, TextView mAll, List<String> modelSel,
                                     List<String> modelPool, String[] modelFilter, Runnable[] renderModels) {
        mClear.setOnClickListener(v -> {
            modelSel.clear();
            renderModels[0].run();
        });
        mAll.setOnClickListener(v -> {
            String f = modelFilter[0].toLowerCase();
            for (String m : modelPool) {
                if (!f.isEmpty() && !m.toLowerCase().contains(f)) continue;
                if (!modelSel.contains(m)) modelSel.add(m);
            }
            renderModels[0].run();
        });
    }

    private void addManualModelRow(LinearLayout root, List<String> modelPool, List<String> modelSel,
                                    Runnable[] renderModels) {
        LinearLayout mAddRow = new LinearLayout(act);
        mAddRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams marlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        marlp.setMargins(0, host.dp(6), 0, 0);
        mAddRow.setLayoutParams(marlp);
        final EditText mOne = mkEditor("", AsstProviderText.manualHint(), 1, false);
        mAddRow.addView(mOne, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mAdd = mkSheetBtn(AsstProviderText.addModel());
        mAdd.setTextColor(host.col(R.color.accent));
        mAdd.setBackgroundResource(R.drawable.btn_secondary);
        mAdd.setPadding(host.dp(12), host.dp(6), host.dp(12), host.dp(6));
        LinearLayout.LayoutParams maalp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        maalp.setMarginStart(host.dp(6));
        mAdd.setOnClickListener(v -> {
            String nm = mOne.getText() == null ? "" : mOne.getText().toString().trim();
            if (nm.isEmpty()) { host.toast(AsstProviderText.modelNameFirst()); return; }
            if (modelPool.contains(nm)) { host.toast(AsstProviderText.modelListed()); return; }
            modelPool.add(nm);
            if (!modelSel.contains(nm)) modelSel.add(nm);
            mOne.setText("");
            renderModels[0].run();
        });
        mAddRow.addView(mAdd, maalp);
        root.addView(mAddRow);
    }

    private void addToolRow(LinearLayout root, EditText urlEd, EditText keyEd, List<String> modelSel,
                            List<String> modelPool, Runnable[] renderModels) {
        LinearLayout toolRow = buildProviderToolRow();
        toolRow.addView(buildFetchModelsButton(urlEd, keyEd, modelPool, renderModels),
                new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        toolRow.addView(buildTestAllModelsButton(urlEd, keyEd, modelSel), providerTestAllParams());
        root.addView(toolRow);
    }

    /** 工具行外壳：居中、上方 6dp。 */
    private LinearLayout buildProviderToolRow() {
        LinearLayout toolRow = new LinearLayout(act);
        toolRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trlp.setMargins(0, host.dp(6), 0, 0);
        toolRow.setLayoutParams(trlp);
        return toolRow;
    }

    /** 「一键获取模型」：后台拉取模型列表，去重并入池后刷新勾选。 */
    private TextView buildFetchModelsButton(EditText urlEd, EditText keyEd, final List<String> modelPool,
                                            final Runnable[] renderModels) {
        TextView fetch = mkSheetBtn(AsstProviderText.fetchModels());
        fetch.setTextColor(host.col(R.color.accent));
        fetch.setBackgroundResource(R.drawable.btn_secondary);
        fetch.setPadding(host.dp(12), host.dp(6), host.dp(12), host.dp(6));
        fetch.setOnClickListener(v -> {
            String bu = urlEd.getText() == null ? "" : urlEd.getText().toString().trim();
            String ak = keyEd.getText() == null ? "" : keyEd.getText().toString().trim();
            if (bu.isEmpty()) { host.toast(AsstProviderText.urlFirst()); return; }
            host.toast(AsstProviderText.fetching());
            new Thread(() -> {
                try {
                    final List<String> fetched = AiClient.fetchModelList(bu, ak);
                    act.runOnUiThread(() -> {
                        int added = 0;
                        for (String m : fetched) {
                            if (!modelPool.contains(m)) { modelPool.add(m); added++; }
                        }
                        renderModels[0].run();
                        host.toast(AsstProviderText.fetched(fetched.size(), added));
                    });
                } catch (final Exception e) {
                    final String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                    act.runOnUiThread(() -> host.toast(AsstProviderText.fetchFailed(msg)));
                }
            }).start();
        });
        return fetch;
    }

    /** 「测试全部模型」：逐个试，完成后把按钮改成「N 通 / M 不通」并提示。 */
    private TextView buildTestAllModelsButton(EditText urlEd, EditText keyEd,
                                              final List<String> modelSel) {
        TextView testAll = mkSheetBtn(AsstProviderText.testAll());
        testAll.setTextColor(host.col(R.color.accent));
        testAll.setBackgroundResource(R.drawable.btn_secondary);
        testAll.setPadding(host.dp(12), host.dp(6), host.dp(12), host.dp(6));
        testAll.setOnClickListener(v -> {
            String bu = urlEd.getText() == null ? "" : urlEd.getText().toString().trim();
            String ak = keyEd.getText() == null ? "" : keyEd.getText().toString().trim();
            final List<String> list = new ArrayList<>(modelSel);
            if (list.isEmpty()) { host.toast(AsstProviderText.nothingToTest()); return; }
            if (bu.isEmpty()) { host.toast(AsstProviderText.urlFirst()); return; }
            host.toast(AsstProviderText.testing(list.size()));
            final TextView btn = testAll;
            new Thread(() -> {
                int ok = 0, fail = 0;
                for (String m : list) {
                    String r = AiClient.testModel(bu, ak, m);
                    if (r != null && r.startsWith("✅")) ok++; else fail++;
                }
                final int fOk = ok, fFail = fail;
                act.runOnUiThread(() -> {
                    btn.setText(AsstProviderText.testResultLabel(fOk, fFail));
                    host.toast(AsstProviderText.testFinished(fOk, fFail));
                });
            }).start();
        });
        return testAll;
    }

    /** 「测试全部模型」的布局参数：与左边按钮平分宽度并留 6dp 左距。 */
    private LinearLayout.LayoutParams providerTestAllParams() {
        LinearLayout.LayoutParams talp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        talp.setMarginStart(host.dp(6));
        return talp;
    }

    private TextView addEditorFooter(LinearLayout root, final Dialog d) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(12), 0, 0);
        row.setLayoutParams(rlp);
        TextView cancel = mkSheetBtn(CommonLabels.cancel());
        cancel.setOnClickListener(v -> d.dismiss());
        row.addView(cancel);
        row.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView save = mkSheetBtn(CommonLabels.save());
        save.setTextColor(host.col(R.color.onAccent));
        save.setBackgroundResource(R.drawable.btn_primary);
        save.setPadding(host.dp(18), host.dp(6), host.dp(18), host.dp(6));
        row.addView(save);
        root.addView(row);
        return save;
    }

    private void wireEditorSave(TextView save, EditorFields fields, List<String> modelSel,
                                AsstProviderStore.Prov cur, Dialog d, Runnable onSaved, Runnable onChanged) {
        final EditText nameEd = fields.nameEd;
        final EditText urlEd = fields.urlEd;
        final EditText keyEd = fields.keyEd;
        save.setOnClickListener(v -> {
            String nm = nameEd.getText() == null ? "" : nameEd.getText().toString().trim();
            String url = urlEd.getText() == null ? "" : urlEd.getText().toString().trim();
            if (nm.isEmpty()) { host.toast(AsstProviderText.nameFirst()); return; }
            if (url.isEmpty()) { host.toast(AsstProviderText.urlRequired()); return; }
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
            if (onSaved != null) onSaved.run();
            if (onChanged != null) onChanged.run();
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


    private TextView mkSheetBtn(String text) {
        return AsstFormKit.sheetButton(act, host, text);
    }

    private Button mkRowBtn(String text, int color) {
        return AsstFormKit.rowButton(act, host, text, color);
    }

    private TextView mkFieldLabel(String text) {
        return AsstFormKit.fieldLabel(act, host, text);
    }

    private EditText mkEditor(String value, String hint, int minLines, boolean wrap) {
        return AsstFormKit.editor(act, host, value, hint, minLines, wrap);
    }

    private static String shortUrl(String u) {
        if (u == null) return "";
        String s = u.trim();
        int i = s.indexOf("://");
        if (i > 0) s = s.substring(i + 3);
        if (s.startsWith("www.")) s = s.substring(4);
        int q = s.indexOf('?');
        if (q > 0) s = s.substring(0, q);
        return s.length() > 40 ? s.substring(0, 40) + "…" : s;
    }
}

