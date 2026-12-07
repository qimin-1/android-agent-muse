package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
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

    final Activity act;
    final UiHost host;
    private final AsstProviderEditor editor;

    public AsstProviderPanel(Activity act, UiHost host) {
        this.act = act;
        this.host = host;
        this.editor = new AsstProviderEditor(this);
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

    /** 编辑器（AsstProviderEditor）共用这条工具行的入口。 */
    void addToolRowForEditor(LinearLayout root, EditText urlEd, EditText keyEd,
                             List<String> modelSel, List<String> modelPool, Runnable[] renderModels) {
        addToolRow(root, urlEd, keyEd, modelSel, modelPool, renderModels);
    }

    private void showAsstProviderEditor(final AsstProviderStore.Prov existing,
                                        final Runnable onSaved, final Runnable onChanged) {
        editor.show(existing, onSaved, onChanged);
    }

    TextView mkSheetBtn(String text) {
        return AsstFormKit.sheetButton(act, host, text);
    }

    private Button mkRowBtn(String text, int color) {
        return AsstFormKit.rowButton(act, host, text, color);
    }

    TextView mkFieldLabel(String text) {
        return AsstFormKit.fieldLabel(act, host, text);
    }

    EditText mkEditor(String value, String hint, int minLines, boolean wrap) {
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

