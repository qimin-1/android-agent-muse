package com.linyuan.app.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.core.Fmt;
import com.linyuan.app.core.TokenUsagePlanText;
import com.linyuan.app.ui.TokenUsagePanel.DashedRuleDrawable;
import com.linyuan.app.ui.TokenUsagePanel.Data;
import com.linyuan.app.ui.TokenUsagePanel.Item;
import com.linyuan.app.ui.TokenUsagePanel.Pal;
import com.linyuan.app.ui.TokenUsagePanel.TechBarView;

import static com.linyuan.app.ui.TokenUsagePanel.dp;
import static com.linyuan.app.ui.TokenUsagePanel.lighten;
import static com.linyuan.app.ui.TokenUsagePanel.lp;
import static com.linyuan.app.ui.TokenUsagePanel.round;

import java.util.List;

/** 用量卡的明细区：分段条、图例、逐项条形、页脚与数字排版。 */
final class TokenUsageDetailView {

    private TokenUsageDetailView() {
    }

    static View buildStack(Activity act, float den, Data d, Pal pal) {
        LinearLayout stack = new LinearLayout(act);
        stack.setOrientation(LinearLayout.HORIZONTAL);
        float sum = 0f;
        for (Item it : d.stack) {
            sum += it.tokens;
        }
        for (int i = 0; i < d.stack.size(); i++) {
            Item it = d.stack.get(i);
            View seg = new View(act);
            seg.setBackground(round(pal.colorOf(it.role), dp(den, 3)));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, -1,
                    sum > 0 ? Math.max(0.006f, it.tokens / sum) : 1f);
            if (i > 0) {
                slp.setMarginStart(dp(den, 2));
            }
            stack.addView(seg, slp);
        }
        LinearLayout.LayoutParams stlp = lp(-1, dp(den, 12));
        stlp.topMargin = dp(den, 14);
        stlp.bottomMargin = dp(den, 5);
        stack.setLayoutParams(stlp);
        return stack;
    }

    static View buildLegend(Activity act, float den, Data d, Pal pal) {
        LinearLayout legend = new LinearLayout(act);
        legend.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < d.stack.size(); i++) {
            Item it = d.stack.get(i);
            LinearLayout cell = new LinearLayout(act);
            cell.setOrientation(LinearLayout.HORIZONTAL);
            cell.setGravity(Gravity.CENTER_VERTICAL);

            View dot = new View(act);
            dot.setBackground(round(pal.colorOf(it.role), dp(den, 2)));
            cell.addView(dot, lp(dp(den, 7), dp(den, 7)));

            TextView tv = new TextView(act);
            tv.setText(it.name);
            tv.setTextColor(pal.dim);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tlp = lp(-2, -2);
            tlp.setMarginStart(dp(den, 5));
            cell.addView(tv, tlp);

            legend.addView(cell, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        LinearLayout.LayoutParams llp = lp(-1, -2);
        llp.bottomMargin = dp(den, 11);
        legend.setLayoutParams(llp);
        return legend;
    }

    static View renderRows(Activity act, float den, Data d, Pal pal, List<TechBarView> bars) {
        return buildRows(act, den, d, pal, bars);
    }

    private static View buildRows(Activity act, float den, Data d, Pal pal, List<TechBarView> bars) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        int maxTokens = 0;
        for (Item it : d.rows) {
            maxTokens = Math.max(maxTokens, it.tokens);
        }

        for (int i = 0; i < d.rows.size(); i++) {
            Item it = d.rows.get(i);
            if (it.note) {
                box.addView(buildNoteRow(act, den, pal, it), lp(-1, -2));
                continue;
            }
            int color = it.sub ? pal.subColorOf(it.role) : pal.colorOf(it.role);
            if (i > 0) {
                box.addView(buildRowDivider(act, den, pal), lp(-1, Math.max(2, Math.round(den))));
            }
            box.addView(buildRowItem(act, den, pal, it, color, d.total, maxTokens, bars), lp(-1, -2));
        }
        return box;
    }

    private static TextView buildNoteRow(Activity act, float den, Pal pal, Item it) {
        TextView note = new TextView(act);
        note.setText(it.name);
        note.setTextColor(pal.dim);
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        note.setPadding(0, dp(den, 6), 0, dp(den, 2));
        return note;
    }

    private static View buildRowDivider(Activity act, float den, Pal pal) {
        View line = new View(act);
        line.setBackground(new DashedRuleDrawable(pal.dashed, den));
        return line;
    }

    private static LinearLayout buildRowItem(Activity act, float den, Pal pal, Item it, int color,
                                             int total, int maxTokens, List<TechBarView> bars) {
        LinearLayout wrap = new LinearLayout(act);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(den, 5), 0, dp(den, 6));
        wrap.addView(buildRowLine(act, den, pal, it, color, total), lp(-1, -2));
        addRowBar(wrap, act, den, pal, it, color, maxTokens, bars);
        return wrap;
    }

    private static LinearLayout buildRowLine(Activity act, float den, Pal pal, Item it, int color, int total) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        View dot = new View(act);
        dot.setBackground(round(color, dp(den, 2)));
        row.addView(dot, lp(dp(den, 8), dp(den, 8)));

        TextView name = new TextView(act);
        name.setText(it.name);
        name.setTextColor(it.sub ? pal.dim : pal.name);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, it.sub ? 12 : 13);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1f);
        nlp.setMarginStart(dp(den, 9));
        row.addView(name, nlp);

        TextView val = new TextView(act);
        val.setText(Fmt.num(it.tokens));
        val.setTextColor(it.sub ? pal.dim : pal.fg);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, it.sub ? 12 : 13);
        row.addView(val, lp(-2, -2));

        TextView pct = new TextView(act);
        pct.setText(percentText(it.tokens, total));
        pct.setTextColor(pal.dim);
        pct.setTextSize(TypedValue.COMPLEX_UNIT_SP, it.sub ? 11 : 12);
        pct.setGravity(Gravity.END);
        row.addView(pct, lp(dp(den, 48), -2));
        return row;
    }

    private static void addRowBar(LinearLayout wrap, Activity act, float den, Pal pal, Item it, int color,
                                  int maxTokens, List<TechBarView> bars) {
        TechBarView bar = new TechBarView(act);
        bar.configure(color, it.sub ? color : lighten(color, pal), pal.track, dp(den, 999));
        bar.target = maxTokens > 0 ? clamp01(it.tokens / (float) maxTokens) : 0f;
        bars.add(bar);
        LinearLayout.LayoutParams blp = lp(-1, dp(den, it.sub ? 3 : 4));
        blp.topMargin = dp(den, 7);
        blp.setMarginStart(dp(den, it.sub ? 26 : 17));
        wrap.addView(bar, blp);
    }

    static View buildFoot(Activity act, float den, Data d, Pal pal) {
        LinearLayout foot = new LinearLayout(act);
        foot.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams flp = lp(-1, -2);
        flp.topMargin = dp(den, 12);
        foot.setLayoutParams(flp);

        View dashed = new View(act);
        dashed.setBackground(new DashedRuleDrawable(pal.dashed, den));
        foot.addView(dashed, lp(-1, Math.max(2, Math.round(den))));

        LinearLayout line = new LinearLayout(act);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, dp(den, 10), 0, 0);

        TextView label = new TextView(act);
        label.setText(TokenUsagePlanText.lastActual());
        label.setTextColor(pal.dim);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        line.addView(label, lp(-2, -2));

        TextView val = new TextView(act);
        if (d.reported > 0) {
            val.setText(figure(" ", Fmt.num(d.reported), " tok", 11f, 11f,
                    pal.dark ? 0xFFBCD2F5 : pal.accent, pal.dim));
        } else {
            val.setText(TokenUsagePlanText.noneYet());
            val.setTextColor(pal.dim);
            val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        }
        line.addView(val, lp(-2, -2));
        foot.addView(line, lp(-1, -2));

        if (d.reported > 0) {
            View sp = new View(act);
            LinearLayout.LayoutParams slp = lp(0, 1);
            slp.weight = 1f;
            line.addView(sp, slp);

            TextView tag = new TextView(act);
            tag.setText(TokenUsagePlanText.calibrateHint());
            tag.setTextColor(pal.tagFg);
            tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            GradientDrawable tbg = round(pal.tagBg, dp(den, 6));
            tbg.setStroke(Math.max(1, dp(den, 1)), pal.tagStroke);
            tag.setBackground(tbg);
            tag.setPadding(dp(den, 7), dp(den, 2),
                    dp(den, 7), dp(den, 2));
            line.addView(tag, lp(-2, -2));
        }
        return foot;
    }

    static void animateBars(List<TechBarView> bars) {
        if (bars.isEmpty()) {
            return;
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            for (TechBarView b : bars) {
                b.fraction = b.target;
                b.invalidate();
            }
            return;
        }
        for (int i = 0; i < bars.size(); i++) {
            final TechBarView b = bars.get(i);
            b.fraction = 0f;
            ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(460);
            va.setStartDelay(Math.min(180, i * 25L));
            va.addUpdateListener(a -> {
                float p = (float) a.getAnimatedValue();
                float e = 1f - (1f - p) * (1f - p) * (1f - p);
                b.fraction = b.target * e;
                b.invalidate();
            });
            va.start();
        }
    }

    /** 把"前缀 + 数字 + 单位"拼成一段，数字部分单独放大/提亮。 */
    static CharSequence figure(String prefix, String num, String suffix,
                               float numSp, float unitSp, int numColor, int unitColor) {
        SpannableString s = new SpannableString(prefix + num + suffix);
        int a = prefix.length();
        int b = a + num.length();
        s.setSpan(new AbsoluteSizeSpan(Math.round(numSp), true), a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(numColor), a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (!suffix.isEmpty()) {
            s.setSpan(new AbsoluteSizeSpan(Math.round(unitSp), true), b, s.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(unitColor), b, s.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (!prefix.isEmpty()) {
            s.setSpan(new AbsoluteSizeSpan(Math.round(unitSp), true), 0, a,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(unitColor), 0, a, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return s;
    }

    /** 占比文案：0 就是 0%；非零但很小则显示 <0.1%。 */
    private static String percentText(int tokens, int total) {
        if (total <= 0) {
            return "—";
        }
        if (tokens <= 0) {
            return "0%";
        }
        float pct = tokens * 100f / total;
        if (pct < 0.1f) {
            return "<0.1%";
        }
        return oneDecimal(pct) + "%";
    }

    static String oneDecimal(float v) {
        int x10 = Math.round(v * 10f);
        return x10 % 10 == 0 ? String.valueOf(x10 / 10) : (x10 / 10) + "." + (x10 % 10);
    }

    static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}