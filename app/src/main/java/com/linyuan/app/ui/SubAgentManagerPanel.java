package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.SubAgentStore;

import java.util.ArrayList;
import java.util.List;

/** 主助手面板的「子智能体」管理：列表、编辑器、提示词、工具授权、任务记录。 */
public class SubAgentManagerPanel {

    public interface Host extends UiHost {
        void showAsstProviderModelPicker(String[] modelOut, String[] baseOut, String[] keyOut,
                                         Runnable onDone);

        void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                  int currentIndex, java.util.function.IntConsumer onPick);

        String agentName(String id);

        String callerName(String id);

        String[][] toolCatalog();

        boolean asstOnly(String tool);

        boolean isMainChatOnly(String tool);

        String toolLabel(String tool);

        int defaultCtxTokens();
    }

    private final Activity act;
    private final Host host;

    public SubAgentManagerPanel(Activity act, Host host) {
        this.act = act;
        this.host = host;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static String joinNonBlank(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(p.trim());
        }
        return sb.toString();
    }

    private static String briefText(String s, int max) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').trim();
        return t.length() <= max ? t : t.substring(0, max) + SubAgentManagerText.ellipsis();
    }

    static String toolNamesShort(List<String> names, Host host) {
        if (names == null || names.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String name : names) {
            if (n >= 3) { sb.append(SubAgentManagerText.andMore()); break; }
            if (sb.length() > 0) sb.append(SubAgentManagerText.listSep());
            sb.append(host.toolLabel(name));
            n++;
        }
        return sb.toString();
    }

    private int parseCtx(String raw) {
        if (raw == null) return host.defaultCtxTokens();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= '0' && c <= '9') sb.append(c);
        }
        if (sb.length() == 0) return host.defaultCtxTokens();
        if (sb.length() > 9) return 2000000;
        try {
            long v = Long.parseLong(sb.toString());
            if (v <= 0) return host.defaultCtxTokens();
            if (v > 2000000) return 2000000;
            return (int) v;
        } catch (Exception e) {
            return host.defaultCtxTokens();
        }
    }

    private TextView mkSheetBtn(String text) {
        return AsstFormKit.sheetButton(act, host, text);
    }

    private TextView mkSheetWideBtn(String text) {
        TextView b = mkSheetBtn(text);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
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

    private TextView logLine(String label, String body) {
        TextView v = new TextView(act);
        v.setText(SubAgentManagerText.logLine(label, body));
        v.setTextColor(host.col(R.color.muted));
        v.setTextSize(11);
        v.setPadding(host.dp(14), host.dp(3), 0, 0);
        v.setLineSpacing(host.dp(2), 1f);
        return v;
    }

    public void showManager(final String agentId, final Runnable onChanged) {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildSubAgentSheetRoot();

        final Runnable[] refresh = new Runnable[1];

        root.addView(buildSubAgentManagerHead(agentId, refresh, onChanged));
        addSubAgentManagerScroll(root, refresh, agentId, onChanged);
        root.addView(buildSubAgentManagerCloseRow(d, onChanged));

        showSubAgentSheetDialog(d, root);
    }

    /** 头部：🧩 子智能体（吃满剩余宽度）+ 「＋ 新建」，新建完成后刷新列表并回调。 */
    private LinearLayout buildSubAgentManagerHead(final String agentId, final Runnable[] refresh,
                                                  final Runnable onChanged) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(act);
        t.setText(SubAgentManagerText.title());
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = mkSheetBtn(SubAgentManagerText.newButton());
        add.setOnClickListener(v -> showSubAgentEditor(agentId, null, () -> {
            if (refresh[0] != null) refresh[0].run();
            if (onChanged != null) onChanged.run();
        }));
        head.addView(add);
        return head;
    }

    /** 列表区：限高 62% 屏高减 140dp；挂好后把刷新闭包写进 refresh 并立即跑一次。 */
    private void addSubAgentManagerScroll(LinearLayout root, final Runnable[] refresh,
                                          final String agentId, final Runnable onChanged) {
        final LinearLayout listBox = new LinearLayout(act);
        listBox.setOrientation(LinearLayout.VERTICAL);
        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.62f)
                - host.dp(140));
        sc.addView(listBox);
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        refresh[0] = () -> buildSubAgentList(listBox, agentId, refresh[0], onChanged);
        refresh[0].run();
    }

    /** 底部关闭行：右对齐、上方 8dp；关闭时通知调用方。 */
    private LinearLayout buildSubAgentManagerCloseRow(final Dialog d, final Runnable onChanged) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(8), 0, 0);
        row.setLayoutParams(rlp);
        TextView close = mkSheetBtn(CommonLabels.close());
        close.setTextColor(host.col(R.color.muted));
        close.setBackgroundResource(R.drawable.btn_ghost);
        close.setOnClickListener(v -> {
            d.dismiss();
            if (onChanged != null) onChanged.run();
        });
        row.addView(close);
        return row;
    }

    private void buildSubAgentList(LinearLayout list, final String agentId,
                                   final Runnable refresh, final Runnable onChanged) {
        list.removeAllViews();
        SubAgentStore.ensureBuiltins(act, agentId);
        List<SubAgentStore.Sub> subs = SubAgentStore.list(act, agentId);
        if (subs.isEmpty()) {
            addEmptySubList(list);
            return;
        }
        for (SubAgentStore.Sub s : subs) {
            LinearLayout card = buildSubCard(agentId, s, refresh, onChanged);
            list.addView(card);
        }
    }

    private void addEmptySubList(LinearLayout list) {
        TextView empty = new TextView(act);
        empty.setText(SubAgentManagerText.empty());
        empty.setTextColor(host.col(R.color.faint));
        empty.setTextSize(12);
        empty.setPadding(host.dp(4), host.dp(6), host.dp(4), host.dp(10));
        list.addView(empty);
    }

    private LinearLayout buildSubCard(final String agentId, SubAgentStore.Sub s,
                                      final Runnable refresh, final Runnable onChanged) {
        LinearLayout card = buildSubCardShell();
        addSubName(card, s);
        addSubLogButton(card, agentId, s);
        addSubEditButton(card, agentId, s, refresh);
        addSubDeleteButton(card, s, agentId, refresh, onChanged);
        return card;
    }

    private LinearLayout buildSubCardShell() {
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

    private void addSubName(LinearLayout card, SubAgentStore.Sub s) {
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView name = new TextView(act);
        name.setText(SubAgentManagerText.cardName(s.name, s.usable()));
        name.setTextColor(s.usable() ? host.col(R.color.text) : host.col(R.color.danger));
        name.setTextSize(13);
        name.setTypeface(null, Typeface.BOLD);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        body.addView(name);
        card.addView(body);
    }

    private void addSubLogButton(LinearLayout card, final String agentId, SubAgentStore.Sub s) {
        Button log = mkRowBtn(SubAgentManagerText.logButton(), host.col(R.color.searchAccent));
        log.setOnClickListener(v -> showSubAgentLog(agentId, s));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.setMarginStart(host.dp(4));
        card.addView(log, llp);
    }

    private void addSubEditButton(LinearLayout card, final String agentId, SubAgentStore.Sub s,
                                  final Runnable refresh) {
        Button edit = mkRowBtn(CommonLabels.edit(), host.col(R.color.accent));
        edit.setOnClickListener(v -> showSubAgentEditor(agentId, s, refresh));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.setMarginStart(host.dp(4));
        card.addView(edit, elp);
    }

    private void addSubDeleteButton(LinearLayout card, SubAgentStore.Sub s,
                                    final String agentId, final Runnable refresh,
                                    final Runnable onChanged) {
        Button del = mkRowBtn(CommonLabels.delete(), host.col(R.color.danger));
        if (s.fixed) {
            del.setVisibility(View.GONE);
        } else {
            del.setOnClickListener(v -> host.showStyledConfirm(SubAgentManagerText.deleteTitle(),
                    SubAgentManagerText.deleteMessage(s.name, host.agentName(agentId)),
                    CommonLabels.delete(), true, () -> {
                        SubAgentStore.delete(act, agentId, s.id);
                        host.toast(SubAgentManagerText.deletedToast());
                        refresh.run();
                        if (onChanged != null) onChanged.run();
                    }));
        }
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMarginStart(host.dp(2));
        card.addView(del, dlp);
    }

    private void showSubAgentEditor(final String agentId, final SubAgentStore.Sub existing,
                                    final Runnable onSaved) {
        final SubAgentStore.Sub cur = existing == null ? new SubAgentStore.Sub() : existing;
        final Dialog d = new Dialog(act);
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(18));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(16), host.dp(12), host.dp(16), host.dp(10));

        final boolean locked = cur.fixed && SubAgentStore.SCREEN_AGENT_ID.equals(cur.id);

        final EditorInputs in = buildEditorForm(root, existing, cur, locked);

        LinearLayout outer = wrapEditorBody(root, bg);
        TextView save = addEditorFooter(outer, d);
        applyEditorWindow(d, outer);
        save.setOnClickListener(v -> saveSubAgent(d, agentId, cur, locked, onSaved, in));
        d.show();
    }

    /** 编辑器表单：建出各个输入项，打包成一份给保存流程用。 */
    private EditorInputs buildEditorForm(LinearLayout root, SubAgentStore.Sub existing,
                                         SubAgentStore.Sub cur, boolean locked) {
        addEditorTitle(root, existing, cur, locked);
        final EditText nameEd = addNameField(root, cur);
        final EditText purposeEd = addPurposeField(root, cur);
        final String[] mo = {cur.model}, bo = {cur.baseUrl}, ko = {cur.apiKey};
        addModelRow(root, mo, bo, ko);
        final int[] lv = {cur.thinkLevel};
        addThinkRow(root, lv);
        final EditText ctxEd = addCtxField(root, cur);
        final List<String> toolSel = new ArrayList<>(cur.toolList());
        if (toolSel.isEmpty()) toolSel.addAll(SubAgentStore.subList(SubAgentStore.DEFAULT_TOOLS));
        addToolsRow(root, toolSel);
        final EditText promptEd = addPromptSection(root, cur, locked);
        final EditText appendEd = addAppendField(root, cur);
        return new EditorInputs(nameEd, purposeEd, promptEd, appendEd, ctxEd,
                mo, bo, ko, lv, toolSel);
    }

    /** 保存流程：先过三道校验，再把表单写回子智能体，最后存盘收尾。 */
    private void saveSubAgent(final Dialog d, final String agentId, final SubAgentStore.Sub cur,
                              final boolean locked, final Runnable onSaved, final EditorInputs in) {
        final String nm = in.name.getText() == null ? "" : in.name.getText().toString().trim();
        final String bad = subAgentSaveError(agentId, cur, nm, in);
        if (bad != null) {
            host.toast(bad);
            return;
        }
        applySubAgentFields(cur, in, nm);
        applySubAgentPrompt(cur, in, locked);
        SubAgentStore.save(act, agentId, cur);
        host.toast(subAgentSaveToast(cur, locked));
        d.dismiss();
        if (onSaved != null) onSaved.run();
    }

    /** 三道校验：名字不能空、不能重名、选了模型就得有服务商地址。返回要拦下的提示语，通过就返回 null。 */
    private String subAgentSaveError(String agentId, SubAgentStore.Sub cur, String nm, EditorInputs in) {
        if (nm.isEmpty()) return SubAgentManagerText.nameRequired();
        SubAgentStore.Sub other = SubAgentStore.byName(act, agentId, nm);
        if (other != null && !other.id.equals(cur.id)) {
            return SubAgentManagerText.nameDuplicate(nm);
        }
        if (notBlank(in.model[0]) && !notBlank(in.baseUrl[0])) {
            return SubAgentManagerText.modelNeedsBaseUrl();
        }
        return null;
    }

    /** 把表单里的值写回子智能体（提示词正文不在这里，它有自己的一套规矩）。 */
    private void applySubAgentFields(SubAgentStore.Sub cur, EditorInputs in, String nm) {
        cur.model = in.model[0] == null ? "" : in.model[0].trim();
        cur.baseUrl = in.baseUrl[0] == null ? "" : in.baseUrl[0].trim();
        cur.apiKey = in.apiKey[0] == null ? "" : in.apiKey[0].trim();
        // 只有提示词正文例外：锁定态一律从代码取，表单里那份是只读镜像，
        // 不读它 —— 万一有人绕过 UI 改了内存里的文本，保存也不会把它写下去。
        cur.name = nm;
        cur.purpose = in.purpose.getText() == null ? ""
                : in.purpose.getText().toString().trim();
        cur.thinkLevel = in.think[0];
        cur.ctxTokens = parseCtx(in.ctx.getText() == null ? "" : in.ctx.getText().toString());
        cur.setTools(in.tools);
        cur.promptAppend = in.append.getText() == null ? ""
                : in.append.getText().toString().trim();
    }

    /** 提示词正文：锁定态从代码取（表单里那份是只读镜像），否则看用户改没改。 */
    private void applySubAgentPrompt(SubAgentStore.Sub cur, EditorInputs in, boolean locked) {
        if (locked) {
            cur.prompt = SubAgentStore.builtinScreenPrompt();
            cur.promptCustom = false;
        } else {
            String newPrompt = in.prompt.getText() == null ? ""
                    : in.prompt.getText().toString().trim();
            if (newPrompt.isEmpty()) {
                cur.promptCustom = false;
            } else if (!newPrompt.equals(cur.prompt == null ? "" : cur.prompt.trim())) {
                cur.promptCustom = true;
            }
            cur.prompt = newPrompt;
        }
    }

    /** 存完的提示语：有没有选模型、是不是锁定态，说法不一样。 */
    private String subAgentSaveToast(SubAgentStore.Sub cur, boolean locked) {
        return SubAgentManagerText.saveToast(cur.name, notBlank(cur.model), locked);
    }

    /** 编辑器表单里的输入项：保存流程要用的都在这儿，免得传一长串参数。 */
    private static final class EditorInputs {
        final EditText name;
        final EditText purpose;
        final EditText prompt;
        final EditText append;
        final EditText ctx;
        final String[] model;
        final String[] baseUrl;
        final String[] apiKey;
        final int[] think;
        final List<String> tools;

        EditorInputs(EditText name, EditText purpose, EditText prompt, EditText append, EditText ctx,
                     String[] model, String[] baseUrl, String[] apiKey, int[] think, List<String> tools) {
            this.name = name;
            this.purpose = purpose;
            this.prompt = prompt;
            this.append = append;
            this.ctx = ctx;
            this.model = model;
            this.baseUrl = baseUrl;
            this.apiKey = apiKey;
            this.think = think;
            this.tools = tools;
        }
    }

    private void addEditorTitle(LinearLayout root, SubAgentStore.Sub existing,
                                SubAgentStore.Sub cur, boolean locked) {
        TextView t = new TextView(act);
        t.setText(existing == null ? SubAgentManagerText.editorTitleNew()
                : SubAgentManagerText.editorTitleEdit(cur.name, locked));
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        root.addView(t);
    }

    private EditText addNameField(LinearLayout root, SubAgentStore.Sub cur) {
        root.addView(mkFieldLabel(SubAgentManagerText.nameLabel()));
        final EditText nameEd = mkEditor(cur.name, SubAgentManagerText.nameHint(), 1, false);
        root.addView(nameEd);
        return nameEd;
    }

    private EditText addPurposeField(LinearLayout root, SubAgentStore.Sub cur) {
        root.addView(mkFieldLabel(SubAgentManagerText.purposeLabel()));
        final EditText purposeEd = mkEditor(cur.purpose,
                SubAgentManagerText.purposeHint(), 1, false);
        root.addView(purposeEd);
        return purposeEd;
    }

    private void addModelRow(LinearLayout root, final String[] mo, final String[] bo, final String[] ko) {
        root.addView(mkFieldLabel(SubAgentManagerText.modelLabel()));
        final TextView modelBtn = mkSheetWideBtn("");
        modelBtn.setBackgroundResource(R.drawable.bg_edit);
        modelBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        final Runnable refreshModel = () -> modelBtn.setText(
                notBlank(mo[0]) ? SubAgentManagerText.modelValue(mo[0]) : SubAgentManagerText.modelPlaceholder());
        refreshModel.run();
        modelBtn.setOnClickListener(v -> host.showAsstProviderModelPicker(mo, bo, ko, () -> {
            refreshModel.run();
        }));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.setMargins(0, host.dp(3), 0, 0);
        root.addView(modelBtn, mlp);
    }

    private void addThinkRow(LinearLayout root, final int[] lv) {
        root.addView(mkFieldLabel(SubAgentManagerText.thinkLabel()));
        final TextView thinkPick = mkSheetWideBtn("");
        thinkPick.setBackgroundResource(R.drawable.bg_edit);
        thinkPick.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        final Runnable refreshThink = () -> {
            String cur0 = lv[0] >= 0
                    ? ReasoningNegotiator.levelName(lv[0])
                    : SubAgentManagerText.providerDefault();
            thinkPick.setText(SubAgentManagerText.thinkValue(cur0));
        };
        refreshThink.run();
        thinkPick.setOnClickListener(v -> {
            String[] names = ReasoningNegotiator.levelNames();
            String[] items = new String[names.length + 1];
            String[] subs2 = new String[names.length + 1];
            items[0] = SubAgentManagerText.providerDefault();
            subs2[0] = SubAgentManagerText.providerDefaultSub();
            for (int i = 0; i < names.length; i++) {
                items[i + 1] = names[i];
                subs2[i + 1] = SubAgentManagerText.thinkLevelSub(i);
            }
            host.showStyledListPicker(thinkPick, SubAgentManagerText.thinkPickerTitle(), items, subs2,
                    lv[0] < 0 ? 0 : lv[0] + 1, which -> {
                        lv[0] = which == 0 ? -1 : which - 1;
                        refreshThink.run();
                    });
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, host.dp(3), 0, 0);
        root.addView(thinkPick, tlp);
    }

    private EditText addCtxField(LinearLayout root, SubAgentStore.Sub cur) {
        root.addView(mkFieldLabel(SubAgentManagerText.ctxLabel()));
        final EditText ctxEd = new EditText(act);
        ctxEd.setText(String.valueOf(cur.ctxTokens > 0 ? cur.ctxTokens : host.defaultCtxTokens()));
        ctxEd.setSelection(ctxEd.getText().length());
        ctxEd.setHint(String.valueOf(host.defaultCtxTokens()));
        ctxEd.setHintTextColor(host.col(R.color.muted));
        ctxEd.setTextColor(host.col(R.color.text));
        ctxEd.setTextSize(13);
        ctxEd.setBackgroundResource(R.drawable.bg_edit);
        ctxEd.setPadding(host.dp(10), host.dp(7), host.dp(10), host.dp(7));
        ctxEd.setSingleLine(true);
        ctxEd.setInputType(InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp2.setMargins(0, host.dp(3), 0, 0);
        root.addView(ctxEd, clp2);
        return ctxEd;
    }

    private void addToolsRow(LinearLayout root, final List<String> toolSel) {
        root.addView(mkFieldLabel(SubAgentManagerText.toolsLabel()));
        final TextView toolBtn = mkSheetWideBtn("");
        toolBtn.setBackgroundResource(R.drawable.bg_edit);
        toolBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        toolBtn.setSingleLine(true);
        toolBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        final Runnable refreshTools = () -> toolBtn.setText(
                toolSel.isEmpty() ? SubAgentManagerText.toolsNone()
                        : SubAgentManagerText.toolsValue(toolSel.size(), toolNamesShort(toolSel, host)));
        refreshTools.run();
        toolBtn.setOnClickListener(v -> showToolPicker(toolSel, refreshTools));
        LinearLayout.LayoutParams tpl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tpl.setMargins(0, host.dp(3), 0, 0);
        root.addView(toolBtn, tpl);
    }

    private EditText addPromptSection(LinearLayout root, SubAgentStore.Sub cur, boolean locked) {
        root.addView(mkFieldLabel(SubAgentManagerText.promptLabel(locked)));

        FrameLayout promptWrap = new FrameLayout(act);
        final EditText promptEd = mkEditor(cur.prompt, SubAgentManagerText.promptHint(), 6, true);
        promptEd.setPadding(host.dp(10), host.dp(7), host.dp(10), host.dp(30));
        if (locked) {
            // 只读正文用 TextView，不用 EditText：
            // 禁用的 EditText 仍然会消费触摸（Android 的既定行为），手势传不到外面，
            // 所以既滚不动它、也滚不动父容器。TextView + ScrollingMovementMethod 自己处理
            // 拖动并滚动，高度固定，不牵扯任何外层容器。
            TextView ro = new TextView(act);
            ro.setText(cur.prompt == null ? "" : cur.prompt);
            ro.setTextColor(host.col(R.color.text));
            ro.setTextSize(13);
            ro.setBackgroundResource(R.drawable.bg_edit);
            ro.setPadding(host.dp(10), host.dp(7), host.dp(10), host.dp(30));
            ro.setGravity(Gravity.TOP | Gravity.START);
            ro.setVerticalScrollBarEnabled(true);
            ro.setMovementMethod(new android.text.method.ScrollingMovementMethod());
            // 0.12 屏高：再高就会把底部的保存/取消挤出可视区。
            int roH = (int) (act.getResources().getDisplayMetrics().heightPixels * 0.12f);
            promptWrap.addView(ro, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, roH));
        } else {
            promptWrap.addView(promptEd, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        final TextView promptExpand = new TextView(act);
        promptExpand.setText(SubAgentManagerText.promptToggle(locked));
        promptExpand.setTextSize(11);
        promptExpand.setTextColor(host.col(R.color.accent));
        promptExpand.setContentDescription(SubAgentManagerText.promptToggleDesc(locked));
        promptExpand.setPadding(host.dp(6), host.dp(2), host.dp(6), host.dp(2));
        promptExpand.setOnClickListener(v ->
                showSubAgentPromptEditor(promptEd, locked, () -> { }));
        FrameLayout.LayoutParams pelp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pelp.gravity = Gravity.END | Gravity.BOTTOM;
        pelp.setMargins(0, 0, host.dp(6), host.dp(4));
        promptWrap.addView(promptExpand, pelp);
        root.addView(promptWrap);
        return promptEd;
    }

    private EditText addAppendField(LinearLayout root, SubAgentStore.Sub cur) {
        final EditText appendEd = mkEditor(cur.promptAppend, "", 2, true);
        root.addView(mkFieldLabel(SubAgentManagerText.appendLabel()));
        root.addView(appendEd);
        return appendEd;
    }

    private LinearLayout wrapEditorBody(LinearLayout root, GradientDrawable bg) {
        // 表单放进 ScrollView，保存/取消固定在底部 —— 内容多时不再把按钮挤出屏幕
        // （用户 2026-10-19 报：子智能体编辑弹窗内容过多时底部两个按钮看不到字）。
        // 圆角背景挪到 outer（含按钮行），root 只是纯表单内容。
        root.setBackground(null);
        root.setPadding(0, 0, 0, 0);
        LinearLayout outer = new LinearLayout(act);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(bg);
        ScrollView formScroll = new ScrollView(act);
        formScroll.setFillViewport(true);
        formScroll.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.setMargins(host.dp(16), host.dp(12), host.dp(16), 0);
        outer.addView(formScroll, scrollLp);
        return outer;
    }

    private TextView addEditorFooter(LinearLayout outer, final Dialog d) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(host.dp(16), host.dp(10), host.dp(16), host.dp(10));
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
        outer.addView(row);
        return save;
    }

    private void applyEditorWindow(final Dialog d, LinearLayout outer) {
        d.setContentView(outer);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.92F);
            // 给死高度（屏高 0.88）：不再 WRAP_CONTENT —— 否则内容多时窗口比屏幕还高、按钮看不见。
            lp.height = (int) (act.getResources().getDisplayMetrics().heightPixels * 0.88f);
            d.getWindow().setAttributes(lp);
        }
    }

    void showSubAgentPromptEditor(final EditText target, final Runnable onDone) {
        showSubAgentPromptEditor(target, false, onDone);
    }

    void showSubAgentPromptEditor(final EditText target, boolean readOnly,
                                  final Runnable onDone) {
        final Dialog fd = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout fr = new LinearLayout(act);
        fr.setOrientation(LinearLayout.VERTICAL);
        fr.setBackgroundColor(host.col(R.color.bg));
        fr.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(16));

        final TextView cnt = addPromptHead(fr, readOnly);

        final EditText big = makeBigEditor(target);
        addPromptBody(fr, big, readOnly);
        cnt.setText(SubAgentManagerText.charCount(big.getText().length()));
        watchPromptCount(big, cnt);

        addPromptActions(fr, fd, target, big, readOnly, onDone);

        fd.setContentView(fr);
        applyPromptWindow(fd);
        fd.show();
    }

    private TextView addPromptHead(LinearLayout fr, boolean readOnly) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView ht = new TextView(act);
        ht.setText(SubAgentManagerText.promptEditorTitle(readOnly));
        ht.setTextColor(host.col(R.color.text));
        ht.setTextSize(17);
        ht.setTypeface(null, Typeface.BOLD);
        head.addView(ht, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView cnt = new TextView(act);
        cnt.setTextColor(host.col(R.color.muted));
        cnt.setTextSize(12);
        head.addView(cnt);
        fr.addView(head);
        return cnt;
    }

    private EditText makeBigEditor(EditText target) {
        final EditText big = new EditText(act);
        big.setText(target.getText() == null ? "" : target.getText().toString());
        big.setSelection(big.getText().length());
        big.setHint(target.getHint() == null ? "" : target.getHint());
        big.setBackgroundResource(R.drawable.bg_edit);
        big.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        big.setTextColor(host.col(R.color.text));
        big.setHintTextColor(host.col(R.color.muted));
        big.setTextSize(14);
        big.setGravity(Gravity.TOP | Gravity.START);
        big.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        big.setVerticalScrollBarEnabled(true);
        return big;
    }

    private void addPromptBody(LinearLayout fr, EditText big, boolean readOnly) {
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        blp.setMargins(0, host.dp(10), 0, host.dp(10));
        if (readOnly) {
            // 只读展示不用 EditText：它被禁用后仍会吃掉手势。
            // TextView 不消费触摸，套 ScrollView 由父容器滚 —— 这是标准做法。
            TextView tv = new TextView(act);
            tv.setText(big.getText() == null ? "" : big.getText().toString());
            tv.setBackgroundResource(R.drawable.bg_edit);
            tv.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
            tv.setTextColor(host.col(R.color.text));
            tv.setTextSize(14);
            tv.setGravity(Gravity.TOP | Gravity.START);
            tv.setLineSpacing(host.dp(2), 1f);
            ScrollView vs = new ScrollView(act);
            vs.addView(tv);
            fr.addView(vs, blp);
        } else {
            fr.addView(big, blp);
        }
    }

    private void watchPromptCount(final EditText big, final TextView cnt) {
        big.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                cnt.setText(SubAgentManagerText.charCount(s.length()));
            }
        });
    }

    private void addPromptActions(LinearLayout fr, final Dialog fd, final EditText target,
                                  final EditText big, final boolean readOnly,
                                  final Runnable onDone) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView cancel = mkSheetBtn(CommonLabels.cancel());
        cancel.setOnClickListener(v -> fd.dismiss());
        row.addView(cancel);
        row.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView ok = mkSheetBtn(readOnly ? CommonLabels.close() : CommonLabels.done());
        ok.setTextColor(host.col(R.color.onAccent));
        ok.setBackgroundResource(R.drawable.btn_primary);
        ok.setPadding(host.dp(18), host.dp(6), host.dp(18), host.dp(6));
        ok.setOnClickListener(v -> {
            if (!readOnly) {
                target.setText(big.getText() == null ? "" : big.getText().toString());
                target.setSelection(target.getText().length());
            }
            fd.dismiss();
            if (onDone != null) onDone.run();
        });
        row.addView(ok);
        fr.addView(row);
    }

    private void applyPromptWindow(final Dialog fd) {
        if (fd.getWindow() != null) {
            fd.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            fd.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }
    private void showToolPicker(final List<String> sel, final Runnable onDone) {
        showToolPicker(sel, true, onDone);
    }

    public void showToolPicker(final List<String> sel, final boolean forSubAgent,
                                final Runnable onDone) {
        final Dialog d = new Dialog(act);
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(18));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(10));

        TextView title = new TextView(act);
        title.setText(SubAgentManagerText.toolsTitle());
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.52f));
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        sc.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final List<android.widget.CheckBox> boxes = new ArrayList<>();
        final List<String> shown = new ArrayList<>();
        buildToolRows(list, sel, forSubAgent, boxes, shown);
        wireToolChecks(sel, boxes, shown);

        addToolFooter(root, sel, boxes, shown, d, onDone);

        d.setContentView(root);
        applyToolWindow(d);
        d.show();
    }

    private void buildToolRows(LinearLayout list, final List<String> sel, boolean forSubAgent,
                               List<android.widget.CheckBox> boxes, List<String> shown) {
        String lastGroup = null;
        for (final String[] row : host.toolCatalog()) {
            if (forSubAgent && host.asstOnly(row[0])) continue;
            if (!forSubAgent && host.isMainChatOnly(row[0])) continue;
            shown.add(row[0]);
            if (!row[2].equals(lastGroup)) {
                lastGroup = row[2];
                addToolGroupHeader(list, lastGroup);
            }
            addToolCard(list, row, sel, boxes);
        }
    }

    private void addToolGroupHeader(LinearLayout list, String group) {
        TextView gl = new TextView(act);
        gl.setText(group);
        gl.setTextColor(host.col(R.color.accent));
        gl.setTextSize(11);
        gl.setTypeface(null, Typeface.BOLD);
        gl.setPadding(host.dp(2), host.dp(10), 0, host.dp(4));
        list.addView(gl);
    }

    private void addToolCard(LinearLayout list, final String[] row, final List<String> sel,
                             List<android.widget.CheckBox> boxes) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(host.col(R.color.bg));
        cb.setCornerRadius(host.dp(10));
        cb.setStroke(host.dp(1), sel.contains(row[0])
                ? host.col(R.color.accent) : host.col(R.color.border));
        card.setBackground(cb);
        card.setPadding(host.dp(10), host.dp(7), host.dp(10), host.dp(7));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, host.dp(5));
        card.setLayoutParams(cp);

        final android.widget.CheckBox cbx = new android.widget.CheckBox(act);
        cbx.setText(row[1]);
        cbx.setTextColor(host.col(R.color.text));
        cbx.setTextSize(12.5f);
        cbx.setChecked(sel.contains(row[0]));
        cbx.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boxes.add(cbx);

        card.setOnClickListener(v -> cbx.setChecked(!cbx.isChecked()));
        card.addView(cbx);
        list.addView(card);
    }

    private void wireToolChecks(final List<String> sel, List<android.widget.CheckBox> boxes,
                                List<String> shown) {
        for (int i = 0; i < boxes.size(); i++) {
            final android.widget.CheckBox cb = boxes.get(i);
            final String name = shown.get(i);
            final View parent = (View) cb.getParent();
            Runnable sync = () -> {
                GradientDrawable bg2 = new GradientDrawable();
                bg2.setColor(host.col(R.color.bg));
                bg2.setCornerRadius(host.dp(10));
                bg2.setStroke(host.dp(1), sel.contains(name)
                        ? host.col(R.color.accent) : host.col(R.color.border));
                parent.setBackground(bg2);
            };
            cb.setOnCheckedChangeListener((b, checked) -> {
                if (checked) {
                    if (!sel.contains(name)) sel.add(name);
                } else {
                    sel.remove(name);
                }
                sync.run();
            });
        }
    }

    private void addToolFooter(final LinearLayout root, final List<String> sel,
                               final List<android.widget.CheckBox> boxes,
                               final List<String> shown, final Dialog d,
                               final Runnable onDone) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(10), 0, 0);
        row.setLayoutParams(rlp);
        TextView onlyWeb = mkSheetBtn(SubAgentManagerText.onlyWeb());
        onlyWeb.setOnClickListener(v -> {
            final List<String> web = SubAgentStore.subList(SubAgentStore.DEFAULT_TOOLS);
            sel.clear();
            for (int i = 0; i < boxes.size(); i++) {
                boolean want = web.contains(shown.get(i));
                if (boxes.get(i).isChecked() != want) boxes.get(i).setChecked(want);
                else if (want) sel.add(shown.get(i));
            }
        });
        row.addView(onlyWeb);
        row.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView done = mkSheetBtn(CommonLabels.done());
        done.setTextColor(host.col(R.color.onAccent));
        done.setBackgroundResource(R.drawable.btn_primary);
        done.setPadding(host.dp(18), host.dp(6), host.dp(18), host.dp(6));
        done.setOnClickListener(v -> {
            d.dismiss();
            if (onDone != null) onDone.run();
        });
        row.addView(done);
        root.addView(row);
    }

    private void applyToolWindow(final Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.92F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
    }

    private void showSubAgentLog(final String agentId, final SubAgentStore.Sub s) {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildSubAgentSheetRoot();
        root.addView(buildSubAgentLogHead(d, agentId, s));
        addSubAgentLogScroll(root, s);
        root.addView(buildSubAgentLogCloseRow(d));
        showSubAgentSheetDialog(d, root);
    }

    /** 子智能体相关弹窗共用的外壳：竖排、18dp 圆角、1dp 描边、16/12/16/10 内边距。 */
    private LinearLayout buildSubAgentSheetRoot() {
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

    /** 头部：📒 + 子智能体名（吃满剩余宽度，单行截断）+ 清空（二次确认后清库并重开本弹窗）。 */
    private LinearLayout buildSubAgentLogHead(final Dialog d, final String agentId,
                                              final SubAgentStore.Sub s) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(act);
        t.setText(SubAgentManagerText.logTitle(s.name));
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = mkSheetBtn(SubAgentManagerText.clearButton());
        clear.setTextColor(host.col(R.color.danger));
        clear.setOnClickListener(v -> host.showStyledConfirm(SubAgentManagerText.clearTitle(),
                SubAgentManagerText.clearMessage(s.name), SubAgentManagerText.clearButton(), true, () -> {
                    SubAgentLog.clear(act, s.id);
                    host.toast(SubAgentManagerText.clearedToast());
                    d.dismiss();
                    showSubAgentLog(agentId, s);
                }));
        head.addView(clear);
        return head;
    }

    /** 记录列表：限高 68% 屏高再减 150dp 的滚动区，挂进 root 后填条目。 */
    private void addSubAgentLogScroll(LinearLayout root, SubAgentStore.Sub s) {
        final LinearLayout listBox = new LinearLayout(act);
        listBox.setOrientation(LinearLayout.VERTICAL);
        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.68f)
                - host.dp(150));
        sc.addView(listBox);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, host.dp(8), 0, 0);
        root.addView(sc, slp);

        buildSubAgentLog(listBox, s);
    }

    /** 底部关闭行：右对齐、上方 8dp、ghost 底。 */
    private LinearLayout buildSubAgentLogCloseRow(final Dialog d) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(8), 0, 0);
        row.setLayoutParams(rlp);
        TextView close = mkSheetBtn(CommonLabels.close());
        close.setTextColor(host.col(R.color.muted));
        close.setBackgroundResource(R.drawable.btn_ghost);
        close.setOnClickListener(v -> d.dismiss());
        row.addView(close);
        return row;
    }

    /** 透明底、宽度 92%、高度自适应，然后显示。 */
    private void showSubAgentSheetDialog(Dialog d, LinearLayout root) {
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

    private void buildSubAgentLog(LinearLayout list, SubAgentStore.Sub s) {
        list.removeAllViews();
        List<SubAgentLog.Run> runs = SubAgentLog.list(act, s.id);
        if (runs.isEmpty()) {
            list.addView(emptyLogView());
            return;
        }
        for (SubAgentLog.Run r : runs) {
            list.addView(buildLogCard(r));
        }
    }

    private TextView emptyLogView() {
        TextView empty = new TextView(act);
        empty.setText(SubAgentManagerText.empty());
        empty.setTextColor(host.col(R.color.faint));
        empty.setTextSize(12);
        empty.setPadding(host.dp(4), host.dp(6), host.dp(4), host.dp(10));
        return empty;
    }

    private LinearLayout buildLogCard(SubAgentLog.Run r) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(host.col(R.color.bg));
        cb.setCornerRadius(host.dp(12));
        cb.setStroke(host.dp(1), r.ok() ? host.col(R.color.border) : host.col(R.color.danger));
        card.setBackground(cb);
        card.setPadding(host.dp(10), host.dp(8), host.dp(10), host.dp(8));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, host.dp(6));
        card.setLayoutParams(cp);

        final TextView arrow = new TextView(act);
        card.addView(buildLogHead(r, arrow));
        final LinearLayout detail = buildLogDetail(r);
        card.addView(detail);

        card.setOnClickListener(v -> {
            boolean open = detail.getVisibility() != View.VISIBLE;
            detail.setVisibility(open ? View.VISIBLE : View.GONE);
            arrow.setText(open ? "▾" : "▸");
        });
        return card;
    }

    private LinearLayout buildLogHead(SubAgentLog.Run r, TextView arrow) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);

        arrow.setText("▸");
        arrow.setTextColor(host.col(R.color.muted));
        arrow.setTextSize(11);
        arrow.setPadding(0, 0, host.dp(5), 0);
        head.addView(arrow);

        String mark = "ok".equals(r.outcome) ? "✅" : ("part".equals(r.outcome) ? "⚠️" : "❌");
        TextView title = new TextView(act);
        title.setText(mark + " " + briefText(r.task, 30));
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(12);
        title.setTypeface(null, Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        head.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView when = new TextView(act);
        when.setText(SubAgentLog.fmtTime(r.at)
                + (SubAgentLog.fmtCost(r.costMs).isEmpty() ? "" : " · " + SubAgentLog.fmtCost(r.costMs)));
        when.setTextColor(host.col(R.color.faint));
        when.setTextSize(10);
        when.setPadding(host.dp(6), 0, 0, 0);
        head.addView(when);
        return head;
    }

    private LinearLayout buildLogDetail(SubAgentLog.Run r) {
        final LinearLayout detail = new LinearLayout(act);
        detail.setOrientation(LinearLayout.VERTICAL);
        detail.setVisibility(View.GONE);

        TextView taskLine = logLine(SubAgentManagerText.logCaller(), host.callerName(r.caller));
        detail.addView(taskLine);
        detail.addView(logLine(SubAgentManagerText.logTask(), r.task));
        detail.addView(logLine(SubAgentManagerText.logResult(), SubAgentManagerText.outcome(r.outcome)));
        if (notBlank(r.summary)) detail.addView(logLine(SubAgentManagerText.logSummary(), r.summary));
        for (int i = 0; i < r.steps.size(); i++) {
            SubAgentLog.Node n = r.steps.get(i);
            detail.addView(logLine(SubAgentManagerText.logNode(i + 1, SubAgentLog.typeName(n.type)),
                    joinNonBlank(n.judge, n.action, n.result, n.remark)));
        }
        if (notBlank(r.lesson)) detail.addView(logLine(SubAgentManagerText.logLesson(), r.lesson));
        return detail;
    }
}
