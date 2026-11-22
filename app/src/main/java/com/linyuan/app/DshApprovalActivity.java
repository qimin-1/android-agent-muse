package com.linyuan.app;

import com.linyuan.app.dsh.DshClient;
import com.linyuan.app.dsh.DshNotifier;
import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/** 电脑端有风险操作时，手机上的审批页（从通知点进来）。 */
public class DshApprovalActivity extends Activity {

    private JSONObject approval;
    private TextView countdown;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateCountdown();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String raw = getIntent() == null ? null : getIntent().getStringExtra("approval");
        try {
            approval = raw == null ? null : new JSONObject(raw);
        } catch (Throwable t) {
            approval = null;
        }
        if (approval == null) {
            finish();
            return;
        }
        buildUi();
        updateCountdown();
        handler.postDelayed(tick, 1000);
    }

    private void buildUi() {
        LinearLayout page = createPage();
        LinearLayout card = createCard(page);
        addHeader(card);
        addArgsSection(card);
        addCountdown(card);
        addButtons(card);
        addNote(card);
        attachPage(page);
    }

    /** 深色整页。 */
    private LinearLayout createPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xFF0D1220);
        page.setPadding(dp(18), dp(48), dp(18), dp(24));
        return page;
    }

    /** 卡片底（20dp 圆角、描边），并挂到页面上。 */
    private LinearLayout createCard(LinearLayout page) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF141A28);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), 0xFF2A3B5A);
        card.setBackground(bg);
        card.setPadding(dp(18), dp(16), dp(18), dp(14));
        page.addView(card);
        return card;
    }

    /** 标题 + 操作名 + 审批理由（理由为空就不加）。 */
    private void addHeader(LinearLayout card) {
        TextView title = new TextView(this);
        title.setText("🛡 电脑端请求审批");
        title.setTextColor(0xFFEAF0FB);
        title.setTextSize(18);
        title.setTypeface(null, Typeface.BOLD);
        card.addView(title);

        TextView tool = new TextView(this);
        tool.setText("操作：" + approval.optString("toolName", "未知"));
        tool.setTextColor(0xFF6AA4FF);
        tool.setTextSize(13);
        tool.setPadding(0, dp(10), 0, 0);
        card.addView(tool);

        String reason = DshClient.approvalReason(approval);
        if (!reason.isEmpty()) {
            TextView r = new TextView(this);
            r.setText(reason);
            r.setTextColor(0xFFC9D4E6);
            r.setTextSize(13);
            r.setLineSpacing(dp(3), 1f);
            r.setPadding(0, dp(8), 0, 0);
            card.addView(r);
        }
    }

    /** 参数区（等宽字体、可选中、高 220dp），没有参数就整段省略。 */
    private void addArgsSection(LinearLayout card) {
        JSONObject detail = approval.optJSONObject("detail");
        String args = detail == null ? "" : detail.optString("arguments", "");
        if (!args.isEmpty()) {
            TextView argsTitle = new TextView(this);
            argsTitle.setText("具体参数（电脑端将执行的内容）");
            argsTitle.setTextColor(0xFF8C9CB5);
            argsTitle.setTextSize(11.5f);
            argsTitle.setPadding(0, dp(14), 0, dp(6));
            card.addView(argsTitle);
            ScrollView scroll = new ScrollView(this);
            TextView body = new TextView(this);
            body.setText(args);
            body.setTextColor(0xFFDCE5F5);
            body.setTextSize(11.5f);
            body.setTypeface(Typeface.MONOSPACE);
            body.setTextIsSelectable(true);
            body.setLineSpacing(dp(2), 1f);
            GradientDrawable codeBg = new GradientDrawable();
            codeBg.setColor(0xFF0B1120);
            codeBg.setCornerRadius(dp(10));
            body.setBackground(codeBg);
            body.setPadding(dp(12), dp(10), dp(12), dp(10));
            scroll.addView(body);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(220));
            card.addView(scroll, slp);
        }
    }

    /** 倒计时行（每秒由 tick 刷新）。 */
    private void addCountdown(LinearLayout card) {
        countdown = new TextView(this);
        countdown.setTextColor(0xFF8C9CB5);
        countdown.setTextSize(11.5f);
        countdown.setPadding(0, dp(14), 0, 0);
        card.addView(countdown);
    }

    /** 拒绝 / 允许一次两个按钮。 */
    private void addButtons(LinearLayout card) {
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(16);
        card.addView(buttons, blp);

        Button deny = new Button(this);
        deny.setText("⛔ 拒绝");
        deny.setAllCaps(false);
        deny.setTextColor(0xFFEAF0FB);
        deny.setTextSize(14);
        deny.setBackground(tint(0xFF2A1420, 0xFF5A2438));
        deny.setOnClickListener(v -> answer("rejected"));
        buttons.addView(deny, new LinearLayout.LayoutParams(0, dp(48), 1f));

        Button allow = new Button(this);
        allow.setText("✅ 允许一次");
        allow.setTextColor(0xFFFFFFFF);
        allow.setTextSize(14);
        allow.setTypeface(null, Typeface.BOLD);
        allow.setBackground(tint(0xFF2F6BE6, 0xFF4C8DFF));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, dp(48), 1.3f);
        alp.leftMargin = dp(10);
        allow.setOnClickListener(v -> answer("allowed-once"));
        buttons.addView(allow, alp);
    }

    /** 底部说明。 */
    private void addNote(LinearLayout card) {
        TextView note = new TextView(this);
        note.setText("只允许这一次；任务结束后权限自动收回。手机不在线时，电脑端会一直等到超时。");
        note.setTextColor(0xFF6B7C96);
        note.setTextSize(10.5f);
        note.setLineSpacing(dp(2), 1f);
        note.setPadding(0, dp(12), 0, 0);
        card.addView(note);
    }

    /** 包一层滚动容器并设为内容视图。 */
    private void attachPage(LinearLayout page) {
        ScrollView pageScroll = new ScrollView(this);
        pageScroll.setBackgroundColor(0xFF0D1220);
        pageScroll.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(pageScroll);
    }

    private GradientDrawable tint(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(12));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private void updateCountdown() {
        if (countdown == null || approval == null) return;
        long created = approval.optLong("createdAt", System.currentTimeMillis());
        long left = 30 * 60 * 1000L - (System.currentTimeMillis() - created);
        if (left <= 0) {
            countdown.setText("审批已超时；可以回到对话查看任务状态。");
            return;
        }
        long sec = left / 1000;
        countdown.setText("剩余 " + (sec / 60) + " 分 " + (sec % 60) + " 秒（超时视为拒绝）");
    }

    private void answer(String decision) {
        String id = approval.optString("approvalId");
        DshClient c = DshClient.get(this);
        if (!c.isConnected()) {
            DshCompanionService.start(this);
            Toast.makeText(this, "电脑连接已断开，暂时发不出审批结果", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean ok = c.answerApproval(id, decision);
        DshNotifier.cancelApproval(this, id);
        if (!ok) {
            Toast.makeText(this, "发送失败，请重试", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "allowed-once".equals(decision) ? "已允许这一次" : "已拒绝",
                Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
