package com.linyuan.app.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.data.AppDatabase;

/**
 * 文档库的页签接线与按页签分发渲染（L-010 从 DocsPanel 外提）。
 */
final class DocsShell {

    private DocsShell() { }

    static void wireTabs(DocsPanel p) {
        Button tabMain = p.act.findViewById(R.id.docsTabMain);
        Button tabGroup = p.act.findViewById(R.id.docsTabGroup);
        Button tabKb = p.act.findViewById(R.id.docsTabKnowledge);
        if (tabMain != null && tabMain.getTag() == null) {
            tabMain.setTag("wired");
            tabMain.setOnClickListener(v -> { p.docsTab = 0; p.paintDocsTabs(); p.renderDocsUi(); });
        }
        if (tabGroup != null && tabGroup.getTag() == null) {
            tabGroup.setTag("wired");
            tabGroup.setOnClickListener(v -> { p.docsTab = 1; p.paintDocsTabs(); p.renderDocsUi(); });
        }
        if (tabKb != null && tabKb.getTag() == null) {
            tabKb.setTag("wired");
            tabKb.setOnClickListener(v -> { p.docsTab = 2; p.paintDocsTabs(); p.renderDocsUi(); });
        }
        Button tabDiary = p.act.findViewById(R.id.docsTabDiary);
        if (tabDiary != null && tabDiary.getTag() == null) {
            tabDiary.setTag("wired");
            tabDiary.setOnClickListener(v -> { p.docsTab = 3; p.paintDocsTabs(); p.renderDocsUi(); });
        }
        p.paintDocsTabs();
    }
    static void render(DocsPanel p) {
        ViewGroup container = p.act.findViewById(R.id.docsListContainer);
        if (container == null) return;
        container.removeAllViews();
        if (p.docsTab == 1) { p.renderGmDocsUi(container); return; }
        if (p.docsTab == 2) { p.renderKnowledgeDocsUi(container); return; }
        if (p.docsTab == 3) { p.renderDiaryUi(container); return; }
        java.util.List<AppDatabase.UserDoc> docs;
        try {
            docs = p.host.db().listUserDocs();
        } catch (Exception e) {
            docs = new java.util.ArrayList<>();
        }
        if (docs.isEmpty()) {
            TextView empty = new TextView(p);
            empty.setText(DocsText.emptyDocs());
            empty.setTextColor(p.host.col(R.color.muted));
            empty.setTextSize(12.5F);
            empty.setLineSpacing(p.host.dp(3), 1.0F);
            empty.setPadding(p.host.dp(4), p.host.dp(20), p.host.dp(4), p.host.dp(4));
            container.addView(empty);
            return;
        }
        for (AppDatabase.UserDoc d : docs) {

            View card = p.buildDocCard(d);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, 0, 0, p.host.dp(10));
            card.setLayoutParams(clp);
            container.addView(card);
        }
    }
}
