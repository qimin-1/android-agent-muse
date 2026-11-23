package com.linyuan.app;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public class MemorySelfTest extends android.content.BroadcastReceiver {

    @Override
    public void onReceive(Context context, android.content.Intent intent) {
        final Context ctx = context.getApplicationContext();

        boolean debuggable;
        try {
            debuggable = (ctx.getApplicationInfo().flags
                    & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        } catch (Throwable t) {
            debuggable = false;
        }
        if (!debuggable) {
            android.util.Log.w("VC_SELFTEST", MemorySelfTestText.debugOnly());
            return;
        }
        new Thread(() -> {
            try {
                runSelfTest(ctx, intent);
            } catch (Throwable t) {
                android.util.Log.w("VC_SELFTEST", MemorySelfTestText.failed(t));
            }
        }, "memselftest").start();
    }

    private static void runSelfTest(Context ctx, android.content.Intent intent) {
        AppSettings s = AutoReplyService.loadSettingsHeadless(ctx);
        AppDatabase db = new AppDatabase(ctx);
        StringBuilder sb = new StringBuilder();
        AutoReplyService.injectLongTermMemoryForTest(sb, db, s);
        String out = sb.toString();

        android.util.Log.i("VC_SELFTEST", MemorySelfTestText.header());
        android.util.Log.i("VC_SELFTEST", "memoryEnabled=" + s.memoryEnabled
                + " entityEnabled=" + s.entityEnabled);

        logSections(out);
        android.util.Log.i("VC_SELFTEST", MemorySelfTestText.searchHeader());

        logVectorCoverage(db);

        logQueries(ctx, intent);
        db.close();

        android.util.Log.i("VC_SELFTEST", MemorySelfTestText.previewHeader()
                + (out.length() > 1500 ? out.substring(0, 1500) : out));
        db.close();
    }

    private static void logSections(String out) {
        String[] titles = MemorySelfTestText.sectionTitles();
        for (int i = 0; i < titles.length; i++) {
            String title = titles[i];
            int start = out.indexOf(title);
            if (start < 0) {
                android.util.Log.i("VC_SELFTEST", MemorySelfTestText.missingSection(title));
                continue;
            }

            int end = out.length();
            for (String t2 : titles) {
                int p = out.indexOf(t2, start + title.length());
                if (p > 0 && p < end) end = p;
            }
            String section = out.substring(start, end);
            int lines = 0;
            for (String ln : section.split("\n")) {
                if (ln.startsWith("- ")) lines++;
            }
            android.util.Log.i("VC_SELFTEST", MemorySelfTestText.sectionFound(title, lines, section.length()));
        }
        android.util.Log.i("VC_SELFTEST", MemorySelfTestText.totalLength(out.length()));
    }

    private static void logVectorCoverage(AppDatabase db) {
        try {
            java.util.List<AppDatabase.MemoryItem> mems =
                    db.listAllMemoriesWithEmbeddings(5000);
            int withVec = 0;
            for (AppDatabase.MemoryItem m : mems) if (m.embedding != null) withVec++;
            android.util.Log.i("VC_SELFTEST", MemorySelfTestText.vectorCoverage(withVec, mems.size()));
        } catch (Throwable t) {
            android.util.Log.w("VC_SELFTEST", MemorySelfTestText.coverageFailed(t));
        }
    }

    private static void logQueries(Context ctx, android.content.Intent intent) {
        String custom = intent.getStringExtra("q");
        String[] queries = (custom != null && !custom.trim().isEmpty())
                ? new String[]{custom.trim()}
                : MemorySelfTestText.defaultQueries();
        for (String q : queries) {
            try {
                long t0 = System.currentTimeMillis();
                String res = AutoReplyService.searchMemoryForTest(ctx, q, 6);
                long ms = System.currentTimeMillis() - t0;
                android.util.Log.i("VC_SELFTEST", MemorySelfTestText.queryResult(q, ms, res));
            } catch (Throwable t) {
                android.util.Log.w("VC_SELFTEST", MemorySelfTestText.queryFailed(q, t));
            }
        }
    }
}
