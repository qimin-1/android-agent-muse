package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import com.linyuan.app.PhoneNotificationListener;
import com.linyuan.app.R;
import com.linyuan.app.core.SecretBox;
import com.linyuan.app.groupchat.ContactsHelper;
import com.linyuan.app.groupchat.PhoneAwareness;

/** 设置页里的「📱 手机感知」折叠段：总开关、各子项、权限入口与占用状态。 */
public final class PhoneAwarenessSection {

    public interface Host {
        Activity activity();
        int dp(int value);
        int col(int colorRes);
        View wrapCollapseContent(View content);

        void requestLocationPermission();
        void requestCallLogPermission();
        void requestCalendarPermission();
        void requestContactsPermissions();
        void requestSmsPermission();
        void requestActivityPermission();

        int phoneRowCount();
        int phoneTokenCost();
        void clearPhoneRows();
        void showConfirm(String title, String message, String positiveText, Runnable onConfirmed);
        void toast(String text);
    }

    private final Host host;
    private final Activity act;
    private final LinearLayout section;
    private final TextView arrow;
    private final View boxShell;
    private final TextView statusText;
    private final Switch masterSw;
    private final Switch idleSw;
    private final Switch locSw;
    private final Switch callSw;
    private final Switch notifSw;

    private PhoneAwarenessSection(Host host, LinearLayout section, TextView arrow, View boxShell,
                                  TextView statusText, Switch masterSw, Switch idleSw,
                                  Switch locSw, Switch callSw, Switch notifSw) {
        this.host = host;
        this.act = host.activity();
        this.section = section;
        this.arrow = arrow;
        this.boxShell = boxShell;
        this.statusText = statusText;
        this.masterSw = masterSw;
        this.idleSw = idleSw;
        this.locSw = locSw;
        this.callSw = callSw;
        this.notifSw = notifSw;
    }

    private int dp(int value) {
        return host.dp(value);
    }

    private int col(int colorRes) {
        return host.col(colorRes);
    }

    /** 在设置页容器里建出这一段，插在「保存设置」按钮之前。 */
    public static PhoneAwarenessSection attach(Host host, ViewGroup content) {
        Activity act = host.activity();
        final LinearLayout section = buildSectionShell(act);

        final LinearLayout head = buildHeadRow(host, act);
        final TextView arrow = addHeadArrow(head, act, host);
        addHeadTitle(head, act, host);

        LinearLayout box = buildPhoneBox(host, act);

        section.addView(head);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = host.dp(6);
        section.addView(box, blp);

        final View boxShell = host.wrapCollapseContent(box);
        bindCollapseToggle(head, arrow, boxShell);

        addDescription(box, host, act);

        Switch[] sw = createSwitches(act, host, box);
        final Switch masterSw = sw[0];
        final Switch idleSw = sw[1];
        final Switch locSw = sw[2];
        final Switch callSw = sw[3];
        final Switch notifSw = sw[4];

        TextView statusText = buildStatusText(act, host, box);

        final PhoneAwarenessSection self = new PhoneAwarenessSection(host, section, arrow, boxShell,
                statusText, masterSw, idleSw, locSw, callSw, notifSw);

        wireSwitchListeners(act, host, self, masterSw, idleSw, locSw, callSw, notifSw);

        addPermissionRows(act, host, self, box);

        insertBeforeSaveButton(host, content, section);
        self.refresh();
        return self;
    }

    /** 整段容器：竖向排列。 */
    private static LinearLayout buildSectionShell(Activity act) {
        final LinearLayout section = new LinearLayout(act);
        section.setOrientation(LinearLayout.VERTICAL);
        return section;
    }

    /** 折叠头：横排、居中、卡片底、14/13 内边距。 */
    private static LinearLayout buildHeadRow(Host host, Activity act) {
        final LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackgroundResource(R.drawable.card);
        head.setPadding(host.dp(14), host.dp(13), host.dp(14), host.dp(13));
        return head;
    }

    /** 折叠箭头：默认 ▸，右侧留 8dp。 */
    private static TextView addHeadArrow(LinearLayout head, Activity act, Host host) {
        final TextView arrow = new TextView(act);
        arrow.setText("▸");
        arrow.setTextColor(host.col(R.color.accent));
        arrow.setTextSize(14.0F);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMarginEnd(host.dp(8));
        head.addView(arrow, alp);
        return arrow;
    }

    /** 折叠头标题：📱 手机感知，加粗。 */
    private static void addHeadTitle(LinearLayout head, Activity act, Host host) {
        TextView headTitle = new TextView(act);
        headTitle.setText("\ud83d\udcf1 手机感知");
        headTitle.setTextColor(host.col(R.color.text));
        headTitle.setTextSize(14.0F);
        headTitle.setTypeface((Typeface) null, 1);
        head.addView(headTitle);
    }

    /** 折叠体：竖向、卡片底、12dp 内边距，默认隐藏。 */
    private static LinearLayout buildPhoneBox(Host host, Activity act) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.card);
        box.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));
        box.setVisibility(View.GONE);
        return box;
    }

    /** 点头部展开/收起折叠体并翻转箭头。 */
    private static void bindCollapseToggle(final LinearLayout head, final TextView arrow,
                                           final View boxShell) {
        head.setOnClickListener(v -> {
            boolean show = boxShell.getVisibility() != View.VISIBLE;
            boxShell.setVisibility(show ? View.VISIBLE : View.GONE);
            arrow.setText(show ? "▾" : "▸");
        });
    }

    /** 状态行：12sp、次要色、上下 6dp。 */
    private static TextView buildStatusText(Activity act, Host host, LinearLayout box) {
        TextView statusText = new TextView(act);
        statusText.setTextSize(12.0F);
        statusText.setTextColor(host.col(R.color.text2));
        statusText.setPadding(0, host.dp(6), 0, host.dp(6));
        box.addView(statusText);
        return statusText;
    }


    private static void addDescription(LinearLayout box, Host host, Activity act) {
        TextView desc = new TextView(act);
        desc.setText("让主对话的 AI 每一轮都知道手机在发生什么：电量、今天各 App 用了多久、最近 1 小时/"
                + "今天/最近 7 天的分层统计、刚点了什么、本应用内走到了哪一页，另有位置、通话记录、"
                + "其它 App 的通知、今日日程（各自可单独关）。\n"
                + "保存：5 分钟粒度留 7 天，7 天以前自动滚成「每天每 App 一行」归档保留 1 年 ——"
                + "归档只占手机空间，不进每一轮的上下文；要看更早的由 AI 自己调 read_phone_history 查。\n"
                + "隐私：全部只存在本机数据库里（位置/通话/通知正文/操作明细用系统密钥加密存储），"
                + "只随提示词发给你自己配置的模型；只记应用名、动作和控件文字，密码框一律不记，"
                + "你输入的内容永远不记。");
        desc.setTextColor(host.col(R.color.text2));
        desc.setTextSize(12.0F);
        desc.setPadding(0, host.dp(6), 0, host.dp(4));
        box.addView(desc);
    }

    private static Switch[] createSwitches(Activity act, Host host, LinearLayout box) {
        final Switch masterSw = new Switch(act);
        masterSw.setText("开启手机感知");
        masterSw.setTextColor(host.col(R.color.text));
        masterSw.setTextSize(13.0F);
        masterSw.setChecked(PhoneAwareness.enabled(act));
        box.addView(masterSw);

        final Switch idleSw = new Switch(act);
        idleSw.setText("后台静默记录");
        idleSw.setTextColor(host.col(R.color.text));
        idleSw.setTextSize(13.0F);
        idleSw.setChecked(PhoneAwareness.idleLog(act));
        idleSw.setEnabled(PhoneAwareness.enabled(act));
        idleSw.setOnCheckedChangeListener((b, on) -> PhoneAwareness.setIdleLog(act, on));
        box.addView(idleSw);

        final Switch locSw = new Switch(act);
        locSw.setText("位置感知");
        locSw.setTextColor(host.col(R.color.text));
        locSw.setTextSize(13.0F);
        locSw.setChecked(PhoneAwareness.locationOn(act));
        locSw.setEnabled(PhoneAwareness.enabled(act));
        box.addView(locSw);

        final Switch callSw = new Switch(act);
        callSw.setText("通话记录");
        callSw.setTextColor(host.col(R.color.text));
        callSw.setTextSize(13.0F);
        callSw.setChecked(PhoneAwareness.callsOn(act));
        callSw.setEnabled(PhoneAwareness.enabled(act));
        box.addView(callSw);

        final Switch notifSw = new Switch(act);
        notifSw.setText("通知读取");
        notifSw.setTextColor(host.col(R.color.text));
        notifSw.setTextSize(13.0F);
        notifSw.setChecked(PhoneAwareness.notifOn(act));
        notifSw.setEnabled(PhoneAwareness.enabled(act));
        box.addView(notifSw);
        return new Switch[]{masterSw, idleSw, locSw, callSw, notifSw};
    }

    private static void wireSwitchListeners(Activity act, Host host, PhoneAwarenessSection self, Switch masterSw, Switch idleSw, Switch locSw, Switch callSw, Switch notifSw) {
        masterSw.setOnCheckedChangeListener((b, on) -> {
            PhoneAwareness.setEnabled(act, on);
            idleSw.setEnabled(on);
            locSw.setEnabled(on);
            callSw.setEnabled(on);
            self.refresh();
        });
        locSw.setOnCheckedChangeListener((b, on) -> {
            PhoneAwareness.setLocationOn(act, on);
            if (on && !PhoneAwareness.hasLocationPermission(act)) host.requestLocationPermission();
            self.refresh();
        });
        callSw.setOnCheckedChangeListener((b, on) -> {
            PhoneAwareness.setCallsOn(act, on);
            if (on && !PhoneAwareness.hasCallLogPermission(act)) host.requestCallLogPermission();
            self.refresh();
        });
        notifSw.setOnCheckedChangeListener((b, on) -> {
            PhoneAwareness.setNotifOn(act, on);
            if (on && !PhoneNotificationListener.granted(act)) PhoneAwareness.openNotificationSettings(act);
            self.refresh();
        });
    }

    private static void addPermissionRows(Activity act, Host host, PhoneAwarenessSection self, LinearLayout box) {
        final String[] btnTexts = permissionButtonTexts();
        final View.OnClickListener[] btnActions = permissionButtonActions(act, host, self);
        for (int i = 0; i < btnTexts.length; i += 3) {
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rlp.topMargin = host.dp(8);
            row.setLayoutParams(rlp);
            for (int j = 0; j < 3; j++) {
                addPermissionCell(act, host, self, row, btnTexts, btnActions, i + j, j);
            }
            box.addView(row);
        }
    }

    /** 11 个权限入口的按钮文案（按 3 列排）。 */
    private static String[] permissionButtonTexts() {
        return new String[]{
                "使用情况访问", "无障碍设置", "位置权限",
                "通话权限", "通知使用权", "日历权限",
                "联系人权限", "短信权限", "运动权限",
                "应用权限总览", "清空全部记录"
        };
    }

    /** 11 个权限入口的点击行为；最后一个「清空全部记录」先弹确认再清。 */
    private static View.OnClickListener[] permissionButtonActions(Activity act, Host host, PhoneAwarenessSection self) {
        return new View.OnClickListener[]{
                v -> PhoneAwareness.openUsageAccessSettings(act),
                v -> PhoneAwareness.openAccessibilitySettings(act),
                v -> host.requestLocationPermission(),
                v -> host.requestCallLogPermission(),
                v -> PhoneAwareness.openNotificationSettings(act),
                v -> host.requestCalendarPermission(),
                v -> host.requestContactsPermissions(),
                v -> host.requestSmsPermission(),
                v -> host.requestActivityPermission(),
                v -> PhoneAwareness.openAppDetailSettings(act),
                v -> {
                    int rows = host.phoneRowCount();
                    host.showConfirm("清空全部记录？",
                            "将删除手机感知库里的**全部**记录：\n"
                                    + "· 操作流水（点按/滑动/切换应用）\n"
                                    + "· 位置、通话记录、其它 App 的通知\n"
                                    + "· 按天归档的统计（保留 1 年的那份也会删）\n\n"
                                    + "共 " + rows + " 行。"
                                    + "删除后无法恢复（设置开关与权限不受影响）。",
                            "全部清空", () -> {
                                host.clearPhoneRows();
                                self.refresh();
                                host.toast("已清空手机感知的全部记录");
                            });
                }
        };
    }

    /** 一格：按钮，或（不足 3 个时的）1px 占位，保证每列等宽。 */
    private static void addPermissionCell(Activity act, Host host, PhoneAwarenessSection self, LinearLayout row,
                                          String[] btnTexts, View.OnClickListener[] btnActions, int idx, int j) {
        if (idx >= btnTexts.length) {
            View ph = new View(act);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, 1, 1f);
            if (j > 0) plp.setMarginStart(host.dp(8));
            row.addView(ph, plp);
            return;
        }
        Button b = self.phoneBtn(btnTexts[idx], btnActions[idx]);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (j > 0) blp2.setMarginStart(host.dp(8));
        row.addView(b, blp2);
    }

    private static void insertBeforeSaveButton(Host host, ViewGroup content, LinearLayout section) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = host.dp(10);
        int insertAt = content.getChildCount();
        for (int i = 0; i < content.getChildCount(); i++) {
            if (content.getChildAt(i) instanceof Button
                    && content.getChildAt(i).getId() == R.id.saveSettingsButton) {
                insertAt = i;
                break;
            }
        }
        content.addView(section, insertAt, lp);
    }

    public View view() {
        return section;
    }

    public void collapse() {
        boxShell.setVisibility(View.GONE);
        arrow.setText("▸");
    }

    public void refresh() {
        boolean on = PhoneAwareness.enabled(act);
        String bat = PhoneAwareness.batteryText(act);
        boolean usage = PhoneAwareness.hasUsageAccess(act);
        boolean acc = PhoneAwareness.accessibilityOn();
        int rows = 0, tok = 0;
        try { rows = host.phoneRowCount(); } catch (Throwable ignored) { }
        try { tok = host.phoneTokenCost(); } catch (Throwable ignored) { }
        boolean notif = PhoneAwareness.notifOn(act) && PhoneNotificationListener.granted(act);
        statusText.setText("状态：" + (on ? "已开启" : "已关闭")
                + " · 电量 " + (bat == null ? "读不到" : bat)
                + "\n权限：使用情况访问 " + (usage ? "已授权" : "未授权")
                + " · 无障碍服务 " + (acc ? "已开启" : "未开启")
                + " · 位置 " + (PhoneAwareness.locationOn(act)
                        ? (PhoneAwareness.hasLocationPermission(act) ? "已授权" : "缺权限") : "已关闭")
                + " · 通话 " + (PhoneAwareness.callsOn(act)
                        ? (PhoneAwareness.hasCallLogPermission(act) ? "已授权" : "缺权限") : "已关闭")
                + " · 通知 " + (notif ? "已授权"
                        : (PhoneAwareness.notifOn(act) ? "缺授权" : "已关闭"))
                + " · 日历 " + (PhoneAwareness.hasCalendarPermission(act) ? "已授权" : "未授权")
                + " · 联系人 " + (ContactsHelper.canRead(act) ? "已授权" : "未授权")
                + " · 短信 " + (PhoneAwareness.hasSmsPermission(act) ? "已授权" : "未授权")
                + "\n占用：库里 " + rows + " 行（5 分钟粒度 7 天 + 每天合计归档 1 年）；"
                + "每轮随提示词注入约 " + tok + " token（上限 " + PhoneAwareness.PROMPT_TOKEN_CAP + "）"
                + " · 加密 " + (SecretBox.active(act) ? "已开启（系统密钥）" : "不可用，明文存储"));
    }

    private Button phoneBtn(String text, View.OnClickListener l) {
        Button b = new Button(act);
        b.setText(text);
        b.setTextSize(12.0F);
        b.setAllCaps(false);
        b.setTextColor(host.col(R.color.accent));
        b.setBackgroundResource(R.drawable.phone_btn);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(6), dp(8), dp(6), dp(8));
        b.setOnClickListener(l);
        return b;
    }
}
