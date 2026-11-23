package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;

/** 主对话输入框上方「＋」弹出的两页面板：第一页 10 个功能格，第二页连电脑 / 我做的网页 / 登录账号。 */
public final class InputPlusSheet {

    public interface Host {
        Activity activity();
        int dp(int value);
        int col(int colorRes);

        void hidePlusPanel();
        void launchCamera();
        void openGallery();
        void launchDocSendPicker();
        void startNewChat();
        void showHistoryPanel();
        void showTokenUsageDialog();
        void openPerceptionRecords();
        void openGalleryInSettings();
        void showTaskManager();
        void showProviderPicker();
        void onDshEntry();
        void showSavedLoginsDialog();

        void bindWebLinksHost(LinearLayout host);
        void bindLoginRow(TextView row);
    }

    /** 建出面板，插到输入条下一行；调用方自己保存返回的卡片。 */
    public static View build(Host host, View inputBar) {
        final Activity act = host.activity();
        ViewGroup parentP = (ViewGroup) inputBar.getParent();
        if (parentP == null) return null;

        LinearLayout card = buildCard(host);
        final SwipePages pages = new SwipePages(act);
        LinearLayout page1 = buildFirstPage(host, act);

        // 第二页（原第三页，2026-10-17 用户需求）：我自己做的网页。
        final LinearLayout pageWeb = new LinearLayout(act);
        pageWeb.setOrientation(LinearLayout.VERTICAL);
        addConnectButton(host, pageWeb);

        final LinearLayout webInner = new LinearLayout(act);
        webInner.setOrientation(LinearLayout.VERTICAL);
        addWebLinksScroll(host, pageWeb, webInner);

        final TextView loginRow = new TextView(act);
        addLoginRow(host, pageWeb, loginRow);

        pages.addView(page1, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pages.addView(pageWeb, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        host.bindWebLinksHost(webInner);
        host.bindLoginRow(loginRow);

        card.addView(pages);
        addPageMark(host, card, pages);

        parentP.addView(card, parentP.indexOfChild(inputBar) + 1);
        return card;
    }

    private static LinearLayout buildCard(Host host) {
        Activity act = host.activity();
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(host.col(R.color.surface));
        cardBg.setCornerRadius(host.dp(16));
        cardBg.setStroke(host.dp(1), host.col(R.color.border));
        card.setBackground(cardBg);
        card.setPadding(host.dp(6), host.dp(4), host.dp(6), host.dp(4));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(host.dp(10), 0, host.dp(10), host.dp(12));
        card.setLayoutParams(cardLp);
        card.setVisibility(View.GONE);
        return card;
    }

    /** 第一页：两行、每行 5 格，共 10 个入口。 */
    private static LinearLayout buildFirstPage(Host host, Activity act) {
        LinearLayout page1 = new LinearLayout(act);
        page1.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row1 = new LinearLayout(act);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout row2 = new LinearLayout(act);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams row2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row2.setLayoutParams(row2Lp);
        page1.addView(row1);
        page1.addView(row2);

        // 2026-10-20 用户要求：一排从 3 个改成 5 个（挤一挤）。每行刚好 5 项才能均分，
        // 所以第 1 页排满两行 10 项；「连电脑」原是第 2 页的格子，现在单独做成第 2 页顶部整行按钮。
        row1.addView(makePlusOption(host, "📷", PlusSheetText.photo(), v -> { host.hidePlusPanel(); host.launchCamera(); }));
        row1.addView(makePlusOption(host, "🖼", PlusSheetText.album(), v -> { host.hidePlusPanel(); host.openGallery(); }));
        row1.addView(makePlusOption(host, "📄", PlusSheetText.file(), v -> { host.hidePlusPanel(); host.launchDocSendPicker(); }));
        row1.addView(makePlusOption(host, "＋", PlusSheetText.newConversation(), v -> { host.hidePlusPanel(); host.startNewChat(); }));
        row1.addView(makePlusOption(host, "🕘", PlusSheetText.history(), v -> { host.hidePlusPanel(); host.showHistoryPanel(); }));
        row2.addView(makePlusOption(host, "📊", PlusSheetText.tokenUsage(), v -> { host.hidePlusPanel(); host.showTokenUsageDialog(); }));
        // 主助手加号面板第三页有「感知树」，用户习惯叫它知识树；这里放同一入口（2026-10-20 要求）。
        row2.addView(makePlusOption(host, "🗺", PlusSheetText.perceptionTree(), v -> { host.hidePlusPanel(); host.openPerceptionRecords(); }));
        row2.addView(makePlusOption(host, "🖼️", PlusSheetText.gallery(), v -> { host.hidePlusPanel(); host.openGalleryInSettings(); }));
        row2.addView(makePlusOption(host, "⏰", PlusSheetText.scheduledTasks(), v -> { host.hidePlusPanel(); host.showTaskManager(); }));
        row2.addView(makePlusOption(host, "🏢", PlusSheetText.provider(), v -> { host.hidePlusPanel(); host.showProviderPicker(); }));
        return page1;
    }

    /** 「连电脑」整行按钮（2026-10-20）：第一页改成 5 列后没它的位置，挪到第二页顶部。 */
    private static void addConnectButton(Host host, LinearLayout pageWeb) {
        Activity act = host.activity();
        TextView connectBtn = new TextView(act);
        connectBtn.setText(PlusSheetText.connectPc());
        connectBtn.setTextSize(12.5F);
        connectBtn.setTextColor(host.col(R.color.accent));
        connectBtn.setGravity(Gravity.CENTER);
        connectBtn.setBackgroundResource(R.drawable.btn_secondary);
        connectBtn.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cblp.setMargins(0, 0, 0, host.dp(6));
        connectBtn.setLayoutParams(cblp);
        connectBtn.setOnClickListener(v -> { host.hidePlusPanel(); host.onDshEntry(); });
        pageWeb.addView(connectBtn);
    }

    /**
     * 「我做的网页」限高滚动列表。
     *
     * <p>用户原来把这些网页「添加到手机桌面」，但浏览器给的快捷方式每次重启就被系统清空；
     * 存进 App 自己的库（web_links 表）就不丢，还能进一键备份。条目一多，wrap_content 的页会把
     * 整个弹窗撑高、把输入条顶出屏幕 —— 所以高度封在 ~5 条，多的自己滚（同 GalleryView 做法）。
     */
    private static void addWebLinksScroll(Host host, LinearLayout pageWeb, LinearLayout webInner) {
        final NestedLimitScrollView webScroll = new NestedLimitScrollView(host.activity());
        webScroll.setMaxHeightPx(host.dp(240));
        webScroll.addView(webInner, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pageWeb.addView(webScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /**
     * 已记住的登录账号入口（2026-10-18）。放这一页是因为它跟"我做的网页"是同一件事：
     * 登录过一次的站点会加密记住账号，下次打开自动给一条预填条。长按预填条也能删，
     * 但用户不一定摸得到 —— 所以这里给一个看得见的入口。
     */
    private static void addLoginRow(Host host, LinearLayout pageWeb, TextView loginRow) {
        loginRow.setTextSize(11.5F);
        loginRow.setTextColor(host.col(R.color.accent));
        loginRow.setGravity(Gravity.CENTER);
        loginRow.setBackgroundResource(R.drawable.btn_secondary);
        loginRow.setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8));
        LinearLayout.LayoutParams lmlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lmlp.setMargins(0, host.dp(6), 0, 0);
        loginRow.setLayoutParams(lmlp);
        loginRow.setOnClickListener(v -> { host.hidePlusPanel(); host.showSavedLoginsDialog(); });
        pageWeb.addView(loginRow);
    }

    private static void addPageMark(Host host, LinearLayout card, final SwipePages pages) {
        Activity act = host.activity();
        final TextView pageMark = new TextView(act);
        pageMark.setTextColor(host.col(R.color.faint));
        pageMark.setTextSize(10);
        pageMark.setGravity(Gravity.CENTER);
        pages.setOnPageChanged(() -> pageMark.setText(
                (pages.currentPage() + 1) + " / " + pages.pageCount()));
        pageMark.setText("1 / " + pages.pageCount());
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        markLp.setMargins(0, host.dp(2), 0, 0);
        card.addView(pageMark, markLp);
    }

    private static View makePlusOption(Host host, String icon, String label, View.OnClickListener listener) {
        Activity act = host.activity();
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        // 2026-10-20：一行 5 格（每格约 65dp），纵向内边距和字号都收紧一档，
        // 「上下文用量」这种 5 个字刚好一行放得下（单行 + 省略号兜底，避免换行把行高撑歪）。
        box.setPadding(0, host.dp(6), 0, host.dp(6));
        box.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.setBackgroundResource(R.drawable.input_plus_item);

        TextView ic = new TextView(act);
        ic.setText(icon);
        ic.setTextSize(17);
        ic.setGravity(Gravity.CENTER);
        TextView lb = new TextView(act);
        lb.setText(label);
        lb.setTextSize(10.5F);
        lb.setTextColor(host.col(R.color.muted));
        lb.setGravity(Gravity.CENTER);
        lb.setSingleLine(true);
        lb.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.bottomMargin = host.dp(2);
        box.addView(ic, ilp);
        box.addView(lb);
        box.setOnClickListener(listener);
        return box;
    }
}
