package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.ModelNames;
import com.linyuan.app.core.StyledDialog;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;

/** 思考档位滑杆弹窗（主对话与助手面板共用）。 */
public final class ThinkLevelPicker {

    /** 档位卡里"点模型名展开"的清单来源；主对话与助手面板各自实现。 */
    public interface ModelSource {
        List<String> models();

        String current();

        void pick(String model);
    }

    private ThinkLevelPicker() { }

    /** 主题配色（深浅两套）：卡片底/描边/正文/次要/更淡/强调/强调亮色。 */
    private static final class Theme {
        final int cardBg;
        final int cardStroke;
        final int fg;
        final int muted;
        final int faint;
        final int accent;
        final int accentBright;

        Theme(int cardBg, int cardStroke, int fg, int muted, int faint,
              int accent, int accentBright) {
            this.cardBg = cardBg;
            this.cardStroke = cardStroke;
            this.fg = fg;
            this.muted = muted;
            this.faint = faint;
            this.accent = accent;
            this.accentBright = accentBright;
        }
    }

    /** 弹窗顶部一组：档位字 + 居中模型名。 */
    private static final class Header {
        final TextView lvLabel;
        final TextView modelName;

        Header(TextView lvLabel, TextView modelName) {
            this.lvLabel = lvLabel;
            this.modelName = modelName;
        }
    }

    /** 「点模型名展开」的清单区：只把刷新标题的动作交回给外层。 */
    private static final class ModelList {
        final Runnable refreshName;

        ModelList(Runnable refreshName) {
            this.refreshName = refreshName;
        }
    }

    /** 档位滑杆 + 档位字行：外层负责 setLevel / 监听拖动。 */
    private static final class LevelSlider {
        final ThinkLevelSlider slider;
        final int[] level;
        final Runnable refresh;

        LevelSlider(ThinkLevelSlider slider, int[] level, Runnable refresh) {
            this.slider = slider;
            this.level = level;
            this.refresh = refresh;
        }
    }

    public static void show(Activity act, boolean dark, IntUnaryOperator dp,
                            int currentLevel, String modelLabel, final ModelSource src,
                            final IntConsumer onPicked) {
        // 档位卡跟随主题（用户 2026-10-15）：不再用 StyledDialog.card() 那张硬编码白底，
        // 否则深色主题下这张卡还是白的。主对话与助手面板共用这个方法，两边一起生效。
        final int cardBg = dark ? 0xFF141A28 : 0xFFFFFFFF;
        final int cardStroke = dark ? 0xFF273349 : 0xFFE7E1D6;
        final int fgColor = dark ? 0xFFEAF0FB : 0xFF202632;
        final int mutedColor = dark ? 0xFF9AACC6 : 0xFF6B7280;
        final int faintColor = dark ? 0xFF55637C : 0xFFB4BAC6;
        final int accentColor = dark ? 0xFF4C8DFF : 0xFF2F6BE6;
        final int accentBrightColor = dark ? 0xFF6AA4FF : 0xFF4C8DFF;
        Theme th = new Theme(cardBg, cardStroke, fgColor, mutedColor, faintColor,
                accentColor, accentBrightColor);

        LinearLayout box = buildCardBox(act, dp, th);
        Header head = addHeader(act, dp, box, th);
        ModelList models = addModelList(act, dp, box, th, dark, head.modelName, modelLabel, src);
        LevelSlider levels = addLevelSlider(act, dp, box, th, dark, head.lvLabel, currentLevel);

        models.refreshName.run();
        levels.refresh.run();
        levels.slider.setLevel(levels.level[0]);
        levels.slider.setOnLevelChanged((lvl, fromUser) -> {
            levels.level[0] = lvl;
            levels.refresh.run();
        });

        final int opened = levels.level[0];
        final android.app.Dialog dlg = StyledDialog.show(act, box);
        dlg.setCanceledOnTouchOutside(true);
        dlg.setOnDismissListener(d -> {
            if (levels.level[0] != opened && onPicked != null) onPicked.accept(levels.level[0]);
        });
    }

    /** 卡片外框：圆角底 + 描边 + 内边距。 */
    private static LinearLayout buildCardBox(Activity act, IntUnaryOperator dp, Theme th) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable cardBgDraw = new android.graphics.drawable.GradientDrawable();
        cardBgDraw.setColor(th.cardBg);
        cardBgDraw.setCornerRadius(dp.applyAsInt(20));
        cardBgDraw.setStroke(dp.applyAsInt(1), th.cardStroke);
        box.setBackground(cardBgDraw);
        box.setPadding(dp.applyAsInt(18), dp.applyAsInt(16), dp.applyAsInt(18), dp.applyAsInt(14));
        return box;
    }

    /** 顶部一组：档位字 + 横线 + 居中模型名（用户 2026-10-14 定案的移植版）。 */
    private static Header addHeader(Activity act, IntUnaryOperator dp, LinearLayout box, Theme th) {
        final TextView lvLabel = new TextView(act);
        lvLabel.setTextColor(th.accent);
        lvLabel.setTextSize(20);
        lvLabel.setGravity(Gravity.CENTER);
        lvLabel.setPadding(0, 0, 0, dp.applyAsInt(11));
        box.addView(lvLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View hairline = new View(act);
        // 跟随主题：这张卡现在自带背景色，横线用同一支描边色
        hairline.setBackgroundColor(th.cardStroke);
        box.addView(hairline, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp.applyAsInt(1)));

        final TextView modelName = new TextView(act);
        modelName.setTextColor(th.muted);
        modelName.setTextSize(12);
        modelName.setGravity(Gravity.CENTER);
        modelName.setPadding(0, dp.applyAsInt(3), 0, dp.applyAsInt(3));
        LinearLayout.LayoutParams mnlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mnlp.topMargin = dp.applyAsInt(11);
        box.addView(modelName, mnlp);
        return new Header(lvLabel, modelName);
    }

    /**
     * 点模型名 → 展开"当前服务商的模型清单"（用户 2026-10-15 定）：
     * 切模型不再去加号面板的「服务商」里走两步，那边只切服务商。
     * 清单由调用方给（主对话与助手面板都是全局服务商，没设过就跟随主对话）；
     * 给不出清单（地址没配成服务商）就保持纯文字，不可点。
     */
    private static ModelList addModelList(Activity act, IntUnaryOperator dp, LinearLayout box, Theme th,
                                           boolean dark, final TextView modelName, String modelLabel,
                                           final ModelSource src) {
        final java.util.List<String> modelOpts = src == null ? null : src.models();
        final boolean expandable = modelOpts != null && !modelOpts.isEmpty();
        final String[] curModel = {src == null || src.current() == null ? "" : src.current().trim()};
        final String[] nameTxt = {modelLabel == null ? "" : modelLabel};
        final boolean[] modelOpen = {false};
        final View[] curRowRef = {null};
        final MaxHeightScrollView[] listSvRef = {null};

        final LinearLayout modelBox = createModelListBox(act, dp, box);

        final Runnable[] refreshModelName = new Runnable[1];
        final Runnable[] renderModels = new Runnable[1];
        refreshModelName[0] = () -> modelName.setText(expandable
                ? (nameTxt[0] + (modelOpen[0] ? "  \u25b4" : "  \u25be"))
                : nameTxt[0]);
        renderModels[0] = () -> renderModelList(act, dp, th, dark, modelOpts, curModel,
                nameTxt, modelOpen, curRowRef, modelBox, listSvRef, refreshModelName, src);
        final Runnable toggleModels = () -> toggleModelList(dp, modelOpen, modelBox,
                renderModels, curRowRef, listSvRef, refreshModelName);
        if (expandable) modelName.setOnClickListener(v -> toggleModels.run());
        return new ModelList(() -> refreshModelName[0].run());
    }

    /** 模型清单的容器（默认收起）。 */
    private static LinearLayout createModelListBox(Activity act, IntUnaryOperator dp, LinearLayout box) {
        final LinearLayout modelBox = new LinearLayout(act);
        modelBox.setOrientation(LinearLayout.VERTICAL);
        modelBox.setVisibility(View.GONE);
        LinearLayout.LayoutParams mboxLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mboxLp.topMargin = dp.applyAsInt(9);
        box.addView(modelBox, mboxLp);
        return modelBox;
    }

    /** 重建模型清单行（当前模型高亮 + 勾），并把选中的那一行滚进视野。 */
    private static void renderModelList(Activity act, IntUnaryOperator dp, Theme th, boolean dark,
                                        java.util.List<String> modelOpts, String[] curModel, String[] nameTxt,
                                        boolean[] modelOpen, View[] curRowRef, LinearLayout modelBox,
                                        MaxHeightScrollView[] listSvRef, Runnable[] refreshModelName,
                                        ModelSource src) {
            modelBox.removeAllViews();
            curRowRef[0] = null;
            MaxHeightScrollView msv = new MaxHeightScrollView(act);
            msv.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.34f));
            LinearLayout mlist = new LinearLayout(act);
            mlist.setOrientation(LinearLayout.VERTICAL);
            msv.addView(mlist);
            for (final String m : modelOpts) {
                final String mm = m == null ? "" : m.trim();
                final boolean on = !curModel[0].isEmpty() && mm.equalsIgnoreCase(curModel[0]);
                LinearLayout row = buildModelRow(act, dp, th, dark, mm, on);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.setMargins(0, 0, 0, dp.applyAsInt(6));
                mlist.addView(row, rlp);
                if (on) curRowRef[0] = row;
                bindModelRowClick(row, on, mm, curModel, nameTxt, modelOpen, modelBox, refreshModelName, src);
            }
            modelBox.addView(msv);
            listSvRef[0] = msv;
    }

    /** 一行模型：选中态浅蓝底 + accent 描边 + 勾，长名字中间省略。 */
    private static LinearLayout buildModelRow(Activity act, IntUnaryOperator dp, Theme th, boolean dark,
                                              String mm, boolean on) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable rb = new GradientDrawable();
        rb.setColor(on ? (dark ? 0x1F4C8DFF : 0xFFE6EEFF)
                : (dark ? 0xFF1A2233 : 0xFFFBF9F5));
        rb.setCornerRadius(dp.applyAsInt(11));
        rb.setStroke(dp.applyAsInt(1), on ? th.accent : th.cardStroke);
        row.setBackground(rb);
        row.setPadding(dp.applyAsInt(12), dp.applyAsInt(9), dp.applyAsInt(12), dp.applyAsInt(9));
        TextView mt = new TextView(act);
        mt.setText(mm);
        mt.setTextColor(on ? th.accentBright : th.fg);
        mt.setTextSize(13);
        if (on) mt.setTypeface(null, android.graphics.Typeface.BOLD);
        mt.setSingleLine(true);
        mt.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        row.addView(mt, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (on) {
            TextView ck = new TextView(act);
            ck.setText("\u2713");
            ck.setTextColor(th.accentBright);
            ck.setTextSize(12);
            ck.setPadding(dp.applyAsInt(8), 0, 0, 0);
            row.addView(ck);
        }
        return row;
    }

    /** 点一行：点的就是当前项只收起；否则换模型、回调 src、收起并刷新名字。 */
    private static void bindModelRowClick(LinearLayout row, boolean on, String mm, String[] curModel,
                                          String[] nameTxt, boolean[] modelOpen, LinearLayout modelBox,
                                          Runnable[] refreshModelName, ModelSource src) {
        row.setOnClickListener(v -> {
            if (on) {   // 点的就是当前这个：只收起
                modelOpen[0] = false;
                modelBox.setVisibility(View.GONE);
                refreshModelName[0].run();
                return;
            }
            curModel[0] = mm;
            nameTxt[0] = ModelNames.shortName(mm);
            if (src != null) src.pick(mm);
            modelOpen[0] = false;
            modelBox.setVisibility(View.GONE);
            refreshModelName[0].run();
        });
    }

    /** 展开 / 收起模型清单（展开时重绘并做一次 170ms 的淡入下移）。 */
    private static void toggleModelList(IntUnaryOperator dp, boolean[] modelOpen, LinearLayout modelBox,
                                        Runnable[] renderModels, View[] curRowRef,
                                        MaxHeightScrollView[] listSvRef, Runnable[] refreshModelName) {
            modelOpen[0] = !modelOpen[0];
            if (modelOpen[0]) {
                renderModels[0].run();
                modelBox.setVisibility(View.VISIBLE);
                modelBox.setAlpha(0f);
                modelBox.setTranslationY(-dp.applyAsInt(6));
                modelBox.animate().alpha(1f).translationY(0f).setDuration(170).start();
                if (curRowRef[0] != null) {
                    final View cr = curRowRef[0];
                    modelBox.post(() -> {
                        if (listSvRef[0] != null) {
                            listSvRef[0].scrollTo(0, Math.max(0, cr.getTop() - dp.applyAsInt(6)));
                        }
                    });
                }
            } else {
                modelBox.setVisibility(View.GONE);
            }
            refreshModelName[0].run();
    }

    /** 思考档位：自绘灵液轨道滑杆（6 档，Ultra 档有流星；用户 2026-10-14 定案）。 */
    private static LevelSlider addLevelSlider(Activity act, IntUnaryOperator dp, LinearLayout box, Theme th,
                                               boolean dark, final TextView lvLabel, int currentLevel) {
        final int[] lv = {ReasoningNegotiator.clampLevel(currentLevel)};

        final ThinkLevelSlider slider = new ThinkLevelSlider(act);
        slider.setColors(dark ? 0xFF1A2233 : 0xFFFBF9F5,
                th.accent, th.accentBright,
                dark ? 0xFF141A28 : 0xFFFFFFFF, th.faint);
        // 六个档位字平铺在滑杆下面，当前档高亮（原型 .tls-stops span.on 的移植）。
        final TextView[] stopViews = new TextView[ReasoningNegotiator.LEVEL_COUNT];
        LinearLayout stopsRow = new LinearLayout(act);
        stopsRow.setOrientation(LinearLayout.HORIZONTAL);

        final Runnable refreshLv = () -> {
            int l = lv[0];
            lvLabel.setText(ReasoningNegotiator.levelName(l));
            lvLabel.setTextColor(l >= ReasoningNegotiator.LEVEL_ULTRA
                    ? th.accentBright : (l <= ReasoningNegotiator.LEVEL_OFF
                    ? th.faint : th.accent));
            for (int i = 0; i < stopViews.length; i++) {
                boolean on = (i == l);
                stopViews[i].setTextColor(on ? th.accentBright : th.faint);
                stopViews[i].setTypeface(null, on ? android.graphics.Typeface.BOLD
                        : android.graphics.Typeface.NORMAL);
            }
        };
        String[] names = com.linyuan.app.ai.ReasoningText.levelNamesSimple();
        for (int i = 0; i < names.length; i++) {
            TextView s = new TextView(act);
            s.setText(names[i]);
            s.setTextSize(11);
            s.setGravity(Gravity.CENTER);
            s.setTextColor(th.faint);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            stopsRow.addView(s, sp);
            stopViews[i] = s;
        }

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp.applyAsInt(48));
        blp.topMargin = dp.applyAsInt(14);
        box.addView(slider, blp);

        LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp2.topMargin = dp.applyAsInt(7);
        box.addView(stopsRow, slp2);

        return new LevelSlider(slider, lv, refreshLv);
    }
}
