package com.linyuan.app.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * 输入框上方那三格附件预览：第 342 轮从 MainActivity 原样搬出的「待发附件清单 + 格子渲染」。
 *
 * <p>状态只有一份：{@link #pending}（最多 {@link #MAX} 个）。加/删都先重画三格、再通知 Activity
 * 刷新发送按钮；发送时由 Activity 用 {@link #takeAll()} 一次取走并清空（旧实现里
 * 「new ArrayList(副本) + clear + render」三步合并成这一步，顺序与旧代码相同）。
 *
 * <p>空格子的点击选类型属于输入区交互，仍留在 Activity（Host 的 {@code emptySlot()}）。
 */
public final class AttachmentSlots {

    public static final int MAX = 3;

    public interface Host {
        Context context();
        int dp(int value);
        int col(int colorRes);
        ViewGroup row();
        View emptySlot();
        void onChanged();
        void toast(String message);
    }

    /** 待发送附件（旧 PendingAttach，逐字段原样）。 */
    public static final class Attach {
        public final String kind;   // "img" | "doc"
        public final String path;   // img: 图片文件路径；doc: content uri 字符串
        public final String name;   // 显示名

        public Attach(String kind, String path, String name) {
            this.kind = kind;
            this.path = path;
            this.name = name;
        }
    }

    private final Host host;
    private final List<Attach> pending = new ArrayList<Attach>();

    public AttachmentSlots(Host host) {
        this.host = host;
    }

    /** 附件预览：三格固定（有内容的显示 + ✕，第一个空格点一下继续加）。 */
    public void add(String kind, String path, String name) {
        if (pending.size() >= MAX) { host.toast(AttachmentSlotsText.maxAttachments(MAX)); return; }
        pending.add(new Attach(kind, path, name));
        render();
        host.onChanged();
    }

    public void remove(int index) {
        if (index < 0 || index >= pending.size()) return;
        pending.remove(index);
        render();
        host.onChanged();
    }

    public boolean isEmpty() {
        return pending.isEmpty();
    }

    /** 发送前取走整批：返回副本并清空，随后立刻重画（原来的三步）。 */
    public List<Attach> takeAll() {
        List<Attach> batch = new ArrayList<Attach>(pending);
        pending.clear();
        render();
        return batch;
    }

    public void render() {
        ViewGroup slotsRow = host.row();
        if (slotsRow == null) return;
        LinearLayout row = (LinearLayout) slotsRow;
        row.removeAllViews();
        if (pending.isEmpty()) {
            row.setVisibility(View.GONE);
            return;
        }
        row.setVisibility(View.VISIBLE);
        LinearLayout.LayoutParams rowLp = (LinearLayout.LayoutParams) row.getLayoutParams();
        rowLp.bottomMargin = host.dp(6);
        row.setLayoutParams(rowLp);

        for (int i = 0; i < MAX; i++) {
            View cell = i < pending.size() ? buildFilledSlot(i) : host.emptySlot();
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, host.dp(52), 1f);
            if (i > 0) lp.setMarginStart(host.dp(6));
            row.addView(cell, lp);
        }
    }

    private View buildFilledSlot(final int index) {
        Attach a = pending.get(index);
        FrameLayout box = buildSlotBox();

        LinearLayout content = buildSlotContent(a);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        box.addView(content, clp);

        box.addView(buildSlotRemoveBadge(index));

        return box;
    }

    /** 附件格底板：浅底、10dp 圆角、1dp 描边。 */
    private FrameLayout buildSlotBox() {
        FrameLayout box = new FrameLayout(host.context());
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.bg));
        bg.setCornerRadius(host.dp(10));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        return box;
    }

    /** 格子内容：图片走缩略图（解不出就用占位图），文档用 📄；下方一行 9sp 文件名（中间省略）。 */
    private LinearLayout buildSlotContent(Attach a) {
        LinearLayout content = new LinearLayout(host.context());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(android.view.Gravity.CENTER);
        content.setPadding(host.dp(4), host.dp(4), host.dp(4), host.dp(4));

        if ("img".equals(a.kind)) {
            ImageView iv = new ImageView(host.context());
            Bitmap bm = decodeThumb(a.path, host.dp(40));
            if (bm != null) {
                iv.setImageBitmap(bm);
            } else {
                iv.setImageResource(android.R.drawable.ic_menu_gallery);
            }
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            content.addView(iv, new LinearLayout.LayoutParams(host.dp(42), host.dp(42)));
        } else {
            TextView ic = new TextView(host.context());
            ic.setText("📄");
            ic.setTextSize(20);
            ic.setGravity(android.view.Gravity.CENTER);
            content.addView(ic);
        }
        TextView nm = new TextView(host.context());
        nm.setText(a.name == null ? "" : a.name);
        nm.setTextSize(9);
        nm.setTextColor(host.col(R.color.muted));
        nm.setSingleLine(true);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        nm.setGravity(android.view.Gravity.CENTER);
        content.addView(nm);
        return content;
    }

    /** 右上角 16dp 圆形「✕」：点了移除该附件。 */
    private TextView buildSlotRemoveBadge(final int index) {
        TextView x = new TextView(host.context());
        x.setText("✕");
        x.setTextSize(10);
        x.setTextColor(0xFFFFFFFF);
        x.setGravity(android.view.Gravity.CENTER);
        GradientDrawable xbg = new GradientDrawable();
        xbg.setColor(0xCC3A4152);
        xbg.setShape(GradientDrawable.OVAL);
        x.setBackground(xbg);
        FrameLayout.LayoutParams xlp = new FrameLayout.LayoutParams(
                host.dp(16), host.dp(16));
        xlp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
        xlp.topMargin = host.dp(2);
        xlp.rightMargin = host.dp(2);
        x.setLayoutParams(xlp);
        x.setOnClickListener(v -> remove(index));
        return x;
    }

    private Bitmap decodeThumb(String path, int reqPx) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int sample = 1;
            if (o.outWidth > 0) {
                while (o.outWidth / (sample * 2) >= reqPx) sample *= 2;
            }
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, o2);
        } catch (Throwable t) {
            return null;
        }
    }
}