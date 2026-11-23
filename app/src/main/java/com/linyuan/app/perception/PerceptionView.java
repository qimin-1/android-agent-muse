package com.linyuan.app.perception;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.ui.MaxHeightScrollView;
import com.linyuan.app.ui.UiHost;
import com.linyuan.app.data.PerceptionStore;
import com.linyuan.app.data.AppDatabase;
import android.app.Activity;
import android.app.Dialog;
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
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 「感知树」弹窗（2026-10-13 用户需求）。
 *
 * <p>一张知识图谱式的层级档案树：主标题 → 子标题 → 子子目录，每个节点带一段内容。
 * 右上角「新建」建顶层节点；每个节点行右侧有 详情/加子级/改/删。删除走 {@link PerceptionStore}
 * ——整棵子树进归档（防删错可找回）；归档页里只有用户能彻底删除（二次确认）。
 */
public class PerceptionView {

    private final Activity act;
    private final UiHost host;
    private final AppDatabase db;

    /** 重建整棵树的入口（show() 里装好；所有增删改之后都走它，界面与数据不会脱节）。 */
    private Runnable reloadTree;

    public PerceptionView(Activity act, UiHost host, AppDatabase db) {
        this.act = act;
        this.host = host;
        this.db = db;
    }

    // ------------------------------------------------------------
    // 主弹窗
    // ------------------------------------------------------------

    public void show() {
        // 播种「_framework」建档标准节点（固定节点，界面同样只读）
        PerceptionStore.ensureFrameworkNode(db);
        final Dialog dlg = new Dialog(act);

        LinearLayout box = buildBox();
        Button newBtn = addHeadRow(box);
        MapCanvas canvas = addMap(box);
        final PerceptionMapView map = canvas.map;
        final TextView empty = canvas.empty;
        addZoomRow(box, map);
        LinearLayout btnRow = buildBottomRow();
        Button archBtn = addArchiveButton(btnRow);
        Button close = addCloseButton(btnRow);
        box.addView(btnRow);

        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            List<AppDatabase.PerceptionNode> all = db.listPerceptionNodes();
            empty.setVisibility(all.isEmpty() ? View.VISIBLE : View.GONE);
            map.setData(all);
        };
        reloadTree = refresh[0];
        refresh[0].run();

        newBtn.setOnClickListener(v -> showNodeEditor(-1, 0, "", "", () -> refresh[0].run()));
        archBtn.setOnClickListener(v -> showArchive(() -> refresh[0].run()));
        close.setOnClickListener(v -> dlg.dismiss());

        dlg.setContentView(box);
        applyMainWindow(dlg);
        dlg.show();
    }

    private LinearLayout buildBox() {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(22));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        box.setPadding(host.dp(18), host.dp(16), host.dp(18), host.dp(12));
        return box;
    }

    // 标题行：左标题 + 右「新建」（用户指定的位置：右上角）
    private Button addHeadRow(LinearLayout box) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView h = new TextView(act);
        h.setText(PerceptionText.title());
        h.setTextColor(host.col(R.color.text));
        h.setTextSize(16);
        h.setTypeface(null, Typeface.BOLD);
        head.addView(h, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button newBtn = smallBtn(PerceptionText.newButton());
        newBtn.setTextColor(host.col(R.color.onAccent));
        newBtn.setBackgroundResource(R.drawable.btn_primary);
        head.addView(newBtn);
        box.addView(head);
        return newBtn;
    }

    // 画布（思维导图）：根在左、分支往右、同支同色、可拖可缩放（用户 2026-10-13 晚：
    // "就像一棵树……各个分支都能找到它的源头是哪一些的""可以放大缩小的，像一个画布一样"）
    private MapCanvas addMap(LinearLayout box) {
        FrameLayout mapWrap = new FrameLayout(act);
        PerceptionMapView map = new PerceptionMapView(act);
        map.setColors(host.col(R.color.text2), host.col(R.color.surface), host.col(R.color.accent));
        map.setListener(n -> showNodeDetail(n.id));
        mapWrap.addView(map, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView empty = new TextView(act);
        empty.setText(PerceptionText.emptyTree());
        empty.setTextColor(host.col(R.color.muted));
        empty.setTextSize(13);
        empty.setLineSpacing(host.dp(3), 1f);
        empty.setVisibility(View.GONE);
        mapWrap.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL));

        LinearLayout.LayoutParams mwlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        mwlp.topMargin = host.dp(10);
        box.addView(mapWrap, mwlp);
        return new MapCanvas(map, empty);
    }

    // 缩放小工具（等宽均分一行，不会互相挤）
    private void addZoomRow(LinearLayout box, PerceptionMapView map) {
        LinearLayout zoomRow = new LinearLayout(act);
        LinearLayout.LayoutParams zrlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        zrlp.topMargin = host.dp(8);
        zoomRow.setLayoutParams(zrlp);
        Button zoomOut = smallBtn(PerceptionText.zoomOut());
        Button zoomIn = smallBtn(PerceptionText.zoomIn());
        Button fitBtn = smallBtn(PerceptionText.fit());
        zoomRow.addView(zoomOut, flexLp(0));
        zoomRow.addView(zoomIn, flexLp(6));
        zoomRow.addView(fitBtn, flexLp(6));
        box.addView(zoomRow);
        zoomOut.setOnClickListener(v -> map.zoomBy(1f / 1.35f));
        zoomIn.setOnClickListener(v -> map.zoomBy(1.35f));
        fitBtn.setOnClickListener(v -> map.fit());
    }

    private LinearLayout buildBottomRow() {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.topMargin = host.dp(8);
        btnRow.setLayoutParams(brlp);
        return btnRow;
    }

    private Button addArchiveButton(LinearLayout btnRow) {
        Button archBtn = smallBtn(PerceptionText.archiveButton());
        btnRow.addView(archBtn);
        return archBtn;
    }

    private Button addCloseButton(LinearLayout btnRow) {
        btnRow.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        Button close = smallBtn(CommonLabels.close());
        btnRow.addView(close);
        return close;
    }

    private void applyMainWindow(Dialog dlg) {
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.94F);
            lp.height = (int) (act.getResources().getDisplayMetrics().heightPixels * 0.84f);
            dlg.getWindow().setAttributes(lp);
        }
    }

    /** 画布与空态的配对，供 show() 里的刷新闭包与监听共用。 */
    private static final class MapCanvas {
        final PerceptionMapView map;
        final TextView empty;

        MapCanvas(PerceptionMapView map, TextView empty) {
            this.map = map;
            this.empty = empty;
        }
    }

    // ------------------------------------------------------------
    // 树渲染：画布（PerceptionMapView）里画，这里只留重建入口
    // ------------------------------------------------------------

    /** 重建整棵树（增删改之后都走它）。 */
    private void requestTreeReload() {
        if (reloadTree != null) reloadTree.run();
    }

    // ------------------------------------------------------------
    // 节点编辑（新建/修改共用）
    // ------------------------------------------------------------

    private void showNodeEditor(long nodeId, long parentId, String initTitle, String initContent,
                                Runnable onDone) {
        final boolean isNew = nodeId <= 0;

        LinearLayout box = buildNodeEditorBox();
        box.addView(buildNodeEditorHeader(isNew, parentId, initTitle));
        buildNodeFieldLabel(box, PerceptionText.titleLabel(), 12);
        final EditText titleEd = addNodeTitleField(box, initTitle);
        buildNodeFieldLabel(box, PerceptionText.contentLabel(), 10);
        final EditText contentEd = addNodeContentField(box, initContent);

        final Dialog dlg = new Dialog(act);
        Button save = addNodeEditorFooter(box, dlg);
        wireNodeSave(dlg, save, titleEd, contentEd, nodeId, parentId, isNew, onDone);

        dlg.setContentView(box);
        applyNodeEditorWindow(dlg);
        dlg.show();
    }

    private LinearLayout buildNodeEditorBox() {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        box.setPadding(host.dp(18), host.dp(16), host.dp(18), host.dp(12));
        return box;
    }

    private TextView buildNodeEditorHeader(boolean isNew, long parentId, String initTitle) {
        TextView h = new TextView(act);
        if (isNew) {
            if (parentId > 0) {
                h.setText(PerceptionText.newChildHeader(PerceptionStore.pathOfId(db, parentId)));
            } else {
                h.setText(PerceptionText.newRootHeader());
            }
        } else {
            h.setText(PerceptionText.editHeader(initTitle));
        }
        h.setTextColor(host.col(R.color.text));
        h.setTextSize(15);
        h.setTypeface(null, Typeface.BOLD);
        return h;
    }

    private TextView buildNodeFieldLabel(LinearLayout box, String label, int topMarginDp) {
        TextView lt = new TextView(act);
        lt.setText(label);
        lt.setTextColor(host.col(R.color.muted));
        lt.setTextSize(11);
        LinearLayout.LayoutParams ltlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ltlp.topMargin = host.dp(topMarginDp);
        lt.setLayoutParams(ltlp);
        box.addView(lt);
        return lt;
    }

    private EditText addNodeTitleField(LinearLayout box, String initTitle) {
        final EditText titleEd = new EditText(act);
        titleEd.setText(initTitle == null ? "" : initTitle);
        titleEd.setTextColor(host.col(R.color.text));
        titleEd.setTextSize(14);
        titleEd.setBackgroundResource(R.drawable.bg_edit);
        titleEd.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = host.dp(6);
        box.addView(titleEd, tlp);
        return titleEd;
    }

    private EditText addNodeContentField(LinearLayout box, String initContent) {
        final EditText contentEd = new EditText(act);
        contentEd.setText(initContent == null ? "" : initContent);
        contentEd.setTextColor(host.col(R.color.text));
        contentEd.setTextSize(13);
        contentEd.setGravity(Gravity.TOP | Gravity.START);
        contentEd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        contentEd.setBackgroundResource(R.drawable.bg_edit);
        contentEd.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        contentEd.setMinLines(4);
        MaxHeightScrollView cs = new MaxHeightScrollView(act);
        cs.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.30f));
        cs.addView(contentEd, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = host.dp(6);
        box.addView(cs, clp);
        return contentEd;
    }

    private Button addNodeEditorFooter(LinearLayout box, final Dialog dlg) {
        Button cancel = smallBtn(CommonLabels.cancel());
        Button save = smallBtn(CommonLabels.save());
        save.setTextColor(host.col(R.color.onAccent));
        save.setBackgroundResource(R.drawable.btn_primary);
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = host.dp(12);
        row.setLayoutParams(rlp);
        row.addView(cancel);
        row.addView(save);
        box.addView(row);
        cancel.setOnClickListener(v -> dlg.dismiss());
        return save;
    }

    private void wireNodeSave(final Dialog dlg, Button save, final EditText titleEd,
                              final EditText contentEd, final long nodeId, final long parentId,
                              final boolean isNew, final Runnable onDone) {
        save.setOnClickListener(v -> {
            String ttl = titleEd.getText() == null ? "" : titleEd.getText().toString().trim();
            String body = contentEd.getText() == null ? "" : contentEd.getText().toString().trim();
            if (ttl.isEmpty()) { host.toast(PerceptionText.needTitle()); return; }
            // 固定标准节点的标题是保留名：新建/改名都不允许占用，否则会出现重名根
            if (parentId == 0 && PerceptionStore.FRAMEWORK_TITLE.equalsIgnoreCase(ttl)
                    && !PerceptionStore.isFrameworkNode(db, nodeId)) {
                host.toast(PerceptionText.reservedName(PerceptionStore.FRAMEWORK_TITLE));
                return;
            }
            if (isNew) {
                long nid = db.insertPerceptionNode(parentId, ttl, body);
                if (nid <= 0) { host.toast(PerceptionText.saveFailed()); return; }
                host.toast(PerceptionText.savedNew());
            } else {
                db.updatePerceptionNode(nodeId, ttl, body);
                host.toast(PerceptionText.saved());
            }
            dlg.dismiss();
            if (onDone != null) onDone.run();
        });
    }

    private void applyNodeEditorWindow(final Dialog dlg) {
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.92F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            dlg.getWindow().setAttributes(lp);
        }
    }

    // ------------------------------------------------------------
    // 详情
    // ------------------------------------------------------------

    private void showNodeDetail(long id) {
        AppDatabase.PerceptionNode n = db.getPerceptionNode(id);
        if (n == null) { host.toast(PerceptionText.gone()); requestTreeReload(); return; }

        LinearLayout box = buildDetailBox();
        addDetailPath(box, id);
        addDetailTitle(box, n);
        addDetailContent(box, n);
        addDetailMeta(box, n);

        final Dialog dlg = new Dialog(act);
        final boolean fixed = PerceptionStore.isFrameworkNode(db, id);
        if (fixed) addFrameworkLockNotice(box);
        addDetailButtons(box, dlg, n, fixed);

        dlg.setContentView(box);
        applyDetailWindow(dlg);
        dlg.show();
    }

    private LinearLayout buildDetailBox() {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        box.setPadding(host.dp(18), host.dp(16), host.dp(18), host.dp(12));
        return box;
    }

    private void addDetailPath(LinearLayout box, long id) {
        TextView pathView = new TextView(act);
        pathView.setText(PerceptionText.pathLine(PerceptionStore.pathOfId(db, id)));
        pathView.setTextColor(host.col(R.color.muted));
        pathView.setTextSize(11);
        box.addView(pathView);
    }

    private void addDetailTitle(LinearLayout box, AppDatabase.PerceptionNode n) {
        TextView t = new TextView(act);
        t.setText(n.title == null ? "" : n.title);
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(16);
        t.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = host.dp(6);
        t.setLayoutParams(tlp);
        box.addView(t);
    }

    private void addDetailContent(LinearLayout box, AppDatabase.PerceptionNode n) {
        TextView c = new TextView(act);
        boolean empty = n.content == null || n.content.trim().isEmpty();
        c.setText(empty ? PerceptionText.noContent() : n.content);
        c.setTextColor(host.col(empty ? R.color.faint : R.color.text2));
        c.setTextSize(13);
        c.setLineSpacing(host.dp(3), 1f);
        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.42f));
        sc.addView(c, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = host.dp(8);
        box.addView(sc, clp);
    }

    private void addDetailMeta(LinearLayout box, AppDatabase.PerceptionNode n) {
        TextView meta = new TextView(act);
        meta.setText(PerceptionText.nodeMeta(n.id, fmt(n.createdAt),
                n.updatedAt > n.createdAt ? fmt(n.updatedAt) : null));
        meta.setTextColor(host.col(R.color.faint));
        meta.setTextSize(10);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = host.dp(8);
        meta.setLayoutParams(mlp);
        box.addView(meta);
    }

    /** 固定标准节点：界面同样只读——不给修改/删除/加子级（用户 2026-10-13 晚：
     * "固定住……被AI改动了怎么办呢？或者被我不小心删了怎么办呢"）。 */
    private void addFrameworkLockNotice(LinearLayout box) {
        TextView lockInfo = new TextView(act);
        lockInfo.setText(PerceptionText.frameworkLock());
        lockInfo.setTextColor(host.col(R.color.faint));
        lockInfo.setTextSize(11);
        LinearLayout.LayoutParams lilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lilp.topMargin = host.dp(12);
        lockInfo.setLayoutParams(lilp);
        box.addView(lockInfo);
    }

    private void addDetailButtons(LinearLayout box, final Dialog dlg,
                                  final AppDatabase.PerceptionNode n, boolean fixed) {
        // 用户 2026-10-13：四个按钮缩成一行。做法是四个都设 weight=1 等分整行宽度 ——
        // 之前"一行最多两个"的教训来自不定宽按钮挤行（最后一个被压成细条），
        // 等宽均分不存在这个问题，每个按钮始终拿 1/4 宽度。
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.topMargin = host.dp(12);
        btnRow.setLayoutParams(brlp);
        Button close = flexBtn(CommonLabels.close());
        btnRow.addView(close, flexLp(0));
        if (!fixed) {
            Button del = flexBtn(CommonLabels.delete());
            del.setTextColor(host.col(R.color.danger));
            Button addKid = flexBtn(PerceptionText.addChild());
            addKid.setTextColor(host.col(R.color.accent));
            Button edit = flexBtn(PerceptionText.edit());
            edit.setTextColor(host.col(R.color.onAccent));
            edit.setBackgroundResource(R.drawable.btn_primary);
            btnRow.addView(del, flexLp(6));
            btnRow.addView(addKid, flexLp(6));
            btnRow.addView(edit, flexLp(6));
            addKid.setOnClickListener(v -> {
                dlg.dismiss();
                showNodeEditor(-1, n.id, "", "", () -> requestTreeReload());
            });
            edit.setOnClickListener(v -> {
                dlg.dismiss();
                showNodeEditor(n.id, n.parentId, n.title, n.content, () -> requestTreeReload());
            });
            del.setOnClickListener(v -> {
                String path = PerceptionStore.pathOfId(db, n.id);
                int cnt = PerceptionStore.countSubtree(db, n.id);
                host.showStyledConfirm(PerceptionText.deleteTitle(n.title),
                        (cnt > 1 ? PerceptionText.subtreeNote(cnt - 1) : "")
                                + PerceptionText.archiveNote(),
                        CommonLabels.delete(), true, () -> {
                            long[] r = PerceptionStore.deleteSubtree(db, n.id);
                            if (r == null) { host.toast(PerceptionText.gone()); }
                            else if (r[0] == -2) { host.toast(PerceptionText.fixedUndeletable()); }
                            else if (r[0] < 0) { host.toast(PerceptionText.archiveFailed()); }
                            else { host.toast(PerceptionText.archived(path)); }
                            dlg.dismiss();
                            requestTreeReload();
                        });
            });
        }
        box.addView(btnRow);

        close.setOnClickListener(v -> dlg.dismiss());
    }

    private void applyDetailWindow(Dialog dlg) {
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.92F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            dlg.getWindow().setAttributes(lp);
        }
    }

    // ------------------------------------------------------------
    // 归档页
    // ------------------------------------------------------------

    private void showArchive(Runnable onChanged) {
        final Dialog dlg = new Dialog(act);

        LinearLayout box = buildArchiveBox();
        box.addView(buildArchiveTitle());
        LinearLayout list = buildArchiveList(box);
        Button closeB = buildArchiveButtonRow(box);

        final Runnable[] refresh = new Runnable[1];
        final int[] shownCount = {500};
        refresh[0] = () -> refreshArchiveList(list, shownCount, refresh, onChanged);
        refresh[0].run();

        closeB.setOnClickListener(v -> {
            dlg.dismiss();
            if (onChanged != null) onChanged.run();
        });

        dlg.setContentView(box);
        applyArchiveWindow(dlg);
        dlg.show();
    }

    /** 归档弹窗外壳：竖排、22dp 圆角、1dp 描边、18/16/18/12 内边距。 */
    private LinearLayout buildArchiveBox() {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(22));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        box.setPadding(host.dp(18), host.dp(16), host.dp(18), host.dp(12));
        return box;
    }

    /** 标题：📦 归档，加粗 16sp。 */
    private TextView buildArchiveTitle() {
        TextView h = new TextView(act);
        h.setText(PerceptionText.archiveTitle());
        h.setTextColor(host.col(R.color.text));
        h.setTextSize(16);
        h.setTypeface(null, Typeface.BOLD);
        return h;
    }

    /** 滚动列表：占满剩余高度、上方 10dp；返回内层容器供刷新填写。 */
    private LinearLayout buildArchiveList(LinearLayout box) {
        ScrollView sv = new ScrollView(act);
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svlp.topMargin = host.dp(10);
        box.addView(sv, svlp);
        return list;
    }

    /** 底部关闭行：弹性占位把按钮推到右边、上方 8dp；返回按钮供调用方接 dismiss。 */
    private Button buildArchiveButtonRow(LinearLayout box) {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.topMargin = host.dp(8);
        btnRow.setLayoutParams(brlp);
        Button closeB = smallBtn(CommonLabels.close());
        btnRow.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        btnRow.addView(closeB);
        box.addView(btnRow);
        return closeB;
    }

    /** 重读归档：清空后按当前展示上限取一页；空则给空态，否则铺卡片再补页脚。 */
    private void refreshArchiveList(LinearLayout list, int[] shownCount, Runnable[] refresh,
                                    Runnable onChanged) {
        List<AppDatabase.PerceptionArchiveItem> items = db.listPerceptionArchive(shownCount[0], 0);
        list.removeAllViews();
        int total = db.countPerceptionArchive();
        if (items.isEmpty()) {
            TextView empty = new TextView(act);
            empty.setText(PerceptionText.archiveEmpty());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(13);
            list.addView(empty);
            return;
        }
        for (AppDatabase.PerceptionArchiveItem a : items) {
            addArchiveCard(list, a, shownCount, refresh, onChanged);
        }

        addArchiveFooter(list, items.size(), total, shownCount, refresh);
    }

    private void addArchiveCard(LinearLayout list, AppDatabase.PerceptionArchiveItem a,
                               int[] shownCount, Runnable[] refresh, Runnable onChanged) {
        LinearLayout card = buildArchiveCardShell();
        addArchiveCardTitle(card, a);
        int nodes = PerceptionStore.countSnapshotNodes(a.subtreeJson);
        addArchiveCardMeta(card, a, nodes);
        addArchiveCardContent(card, a);
        addArchiveCardActions(card, a, nodes, refresh, onChanged);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = host.dp(6);
        list.addView(card, clp);
    }

    private LinearLayout buildArchiveCardShell() {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setColor(host.col(R.color.surfaceInput));
        cbg.setCornerRadius(host.dp(12));
        cbg.setStroke(host.dp(1), host.col(R.color.border));
        card.setBackground(cbg);
        card.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(8));
        return card;
    }

    private void addArchiveCardTitle(LinearLayout card, AppDatabase.PerceptionArchiveItem a) {
        TextView t = new TextView(act);
        t.setText(PerceptionText.cardTitle(a.path, a.title));
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(13);
        t.setTypeface(null, Typeface.BOLD);
        card.addView(t);
    }

    private void addArchiveCardMeta(LinearLayout card, AppDatabase.PerceptionArchiveItem a,
                                    int nodes) {
        TextView meta = new TextView(act);
        meta.setText(PerceptionText.cardMeta(fmt(a.deletedAt), nodes));
        meta.setTextColor(host.col(R.color.faint));
        meta.setTextSize(10);
        meta.setPadding(0, host.dp(4), 0, 0);
        card.addView(meta);
    }

    private void addArchiveCardContent(LinearLayout card, AppDatabase.PerceptionArchiveItem a) {
        if (a.content != null && !a.content.trim().isEmpty()) {
            TextView c = new TextView(act);
            String txt = a.content.trim();
            c.setText(txt.length() > 160 ? txt.substring(0, 160) + PerceptionText.ellipsis() : txt);
            c.setTextColor(host.col(R.color.muted));
            c.setTextSize(12);
            c.setLineSpacing(host.dp(2), 1f);
            c.setPadding(0, host.dp(6), 0, 0);
            card.addView(c);
        }
    }

    private void addArchiveCardActions(final LinearLayout card,
                                       final AppDatabase.PerceptionArchiveItem a, int nodes,
                                       final Runnable[] refresh, final Runnable onChanged) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = host.dp(8);
        row.setLayoutParams(rlp);

        addArchiveRestoreOrNotice(row, card, a, nodes, refresh, onChanged);
        addArchivePurge(row, a, refresh, onChanged);

        card.addView(row);
    }

    private void addArchiveRestoreOrNotice(final LinearLayout row, final LinearLayout card,
                                           final AppDatabase.PerceptionArchiveItem a, int nodes,
                                           final Runnable[] refresh, final Runnable onChanged) {
        final int nodesFinal = nodes;
        final boolean fixedCopy = a.parentId == 0 && PerceptionStore.FRAMEWORK_TITLE.equals(
                a.title == null ? "" : a.title.trim());
        if (fixedCopy) {
            // 固定标准节点的旧拷贝：树里永远有一份，没有"恢复"的意义（工具侧恢复也明确拒绝），
            // 只留用户手动彻底删除这一条路。
            TextView fx = new TextView(act);
            fx.setText(PerceptionText.fixedCopy());
            fx.setTextColor(host.col(R.color.faint));
            fx.setTextSize(10);
            fx.setPadding(0, host.dp(6), 0, 0);
            card.addView(fx);
        } else {
            Button restore = smallBtn(PerceptionText.restore());
            restore.setTextColor(host.col(R.color.accent));
            restore.setOnClickListener(v -> {
                // 恢复 = 移回档案树（内容回到树里，归档这条相应移出）——数据不丢，只是换了地方。
                String r = PerceptionStore.restoreFromArchive(db, a.id);
                if (r == null) { host.toast(PerceptionText.unreadable()); return; }
                host.toast(PerceptionText.restored(nodesFinal));
                refresh[0].run();
                if (onChanged != null) onChanged.run();
            });
            row.addView(restore);
        }
    }

    private void addArchivePurge(final LinearLayout row,
                                 final AppDatabase.PerceptionArchiveItem a,
                                 final Runnable[] refresh, final Runnable onChanged) {
        Button purge = smallBtn(PerceptionText.purge());
        purge.setTextColor(host.col(R.color.danger));
        purge.setOnClickListener(v -> host.showStyledConfirm(
                PerceptionText.purgeTitle(),
                PerceptionText.purgeMessage(a.path),
                PerceptionText.purge(), true, () -> {
                    db.deletePerceptionArchiveRow(a.id);
                    host.toast(PerceptionText.purged());
                    refresh[0].run();
                    if (onChanged != null) onChanged.run();
                }));
        row.addView(purge);
    }

    private void addArchiveFooter(LinearLayout list, int itemCount, int total,
                                int[] shownCount, Runnable[] refresh) {
        // 归档无上限：超过当前渲染量时给一个"载入更早"，并明说库里还完整保留。
        if (total > itemCount) {
            TextView more = new TextView(act);
            more.setText(PerceptionText.loadMore(
                    Math.min(500, total - itemCount), itemCount, total));
            more.setTextColor(host.col(R.color.accent));
            more.setTextSize(12);
            more.setGravity(Gravity.CENTER);
            more.setPadding(0, host.dp(12), 0, host.dp(6));
            LinearLayout.LayoutParams mlp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp2.topMargin = host.dp(6);
            more.setLayoutParams(mlp2);
            more.setOnClickListener(v -> {
                shownCount[0] += 500;
                refresh[0].run();
            });
            list.addView(more);
        } else if (total > 500) {
            TextView all = new TextView(act);
            all.setText(PerceptionText.allListed(total));
            all.setTextColor(host.col(R.color.faint));
            all.setTextSize(11);
            all.setGravity(Gravity.CENTER);
            all.setPadding(0, host.dp(10), 0, 0);
            list.addView(all);
        }
    }

    private void applyArchiveWindow(Dialog dlg) {
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.94F);
            lp.height = (int) (act.getResources().getDisplayMetrics().heightPixels * 0.84f);
            dlg.getWindow().setAttributes(lp);
        }
    }

    // ------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------

    private Button smallBtn(String text) {
        Button b = new Button(act);
        b.setText(text);
        b.setTextColor(host.col(R.color.text2));
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(host.dp(10), host.dp(5), host.dp(10), host.dp(5));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(host.dp(6), 0, 0, 0);
        b.setLayoutParams(p);
        return b;
    }

    /** 等宽按钮（放进 detail 一行四个用；宽度由 flexLp 的 weight 决定，不受文字长度影响）。 */
    private Button flexBtn(String text) {
        Button b = new Button(act);
        b.setText(text);
        b.setTextColor(host.col(R.color.text2));
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setPadding(host.dp(2), host.dp(5), host.dp(2), host.dp(5));
        return b;
    }

    /** flexBtn 的布局参数：weight=1 均分整行；startMarginDp 是左边距。 */
    private LinearLayout.LayoutParams flexLp(int startMarginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (startMarginDp > 0) p.setMarginStart(host.dp(startMarginDp));
        return p;
    }

    private static String fmt(long ms) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date(ms));
    }
}

