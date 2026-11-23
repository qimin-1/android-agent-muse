package com.linyuan.app.data;

import com.linyuan.app.data.AppDatabase;
import android.content.Context;

public final class AssistantMemory {

    private AssistantMemory() { }

    public static final String PREFIX = "asst:";

    public static final String STORE_ORDER = PREFIX + "order";

    public static final String STORE_EPISODE = PREFIX + "episode";

    public static final String STORE_JUDGE = PREFIX + "judge";

    public static final String STORE_SELF = PREFIX + "self";

    public static final String STORE_PROFILE = PREFIX + "profile";

    public static final String STORE_NOTES = PREFIX + "notes";

    private static final String MIGRATED_KEY = "asst_partition_migrated_v1";

    public static boolean isAssistantStore(String store) {
        return store != null && store.startsWith(PREFIX);
    }

    public static boolean isUserStore(String store) {
        return store == null || !store.startsWith(PREFIX);
    }

    public static String label(String store) {
        if (STORE_ORDER.equals(store)) return AssistantMemoryText.labelOrder();
        if (STORE_EPISODE.equals(store)) return AssistantMemoryText.labelEpisode();
        if (STORE_JUDGE.equals(store)) return AssistantMemoryText.labelJudge();
        if (STORE_SELF.equals(store)) return AssistantMemoryText.labelSelf();
        if (STORE_PROFILE.equals(store)) return AssistantMemoryText.labelProfile();
        if (STORE_NOTES.equals(store)) return AssistantMemoryText.labelNotes();
        return AssistantMemoryText.labelFallback();
    }

    public static String tag(String store) {
        if (STORE_ORDER.equals(store)) return AssistantMemoryText.tagOrder();
        if (STORE_EPISODE.equals(store)) return AssistantMemoryText.tagEpisode();
        if (STORE_JUDGE.equals(store)) return AssistantMemoryText.tagJudge();
        if (STORE_SELF.equals(store)) return AssistantMemoryText.tagSelf();
        if (STORE_PROFILE.equals(store)) return AssistantMemoryText.tagProfile();
        if (STORE_NOTES.equals(store)) return AssistantMemoryText.tagNotes();
        return "";
    }

    public static void migrateLegacy(Context c, AppDatabase db) {
        try {
            android.content.SharedPreferences sp =
                    c.getSharedPreferences(SubAgentStore.PREFS, Context.MODE_PRIVATE);
            if (sp.getBoolean(MIGRATED_KEY, false)) return;
            int moved = 0;
            moved += move(db, STORE_PROFILE, STORE_ORDER, AssistantMemoryText.categoryPreference());
            moved += move(db, STORE_NOTES, STORE_ORDER, AssistantMemoryText.categoryExperience());
            sp.edit().putBoolean(MIGRATED_KEY, true).apply();
            if (moved > 0) {
                android.util.Log.i("VC_MEM", AssistantMemoryText.migrated(moved));
            }
        } catch (Throwable t) {
            android.util.Log.w("VC_MEM", AssistantMemoryText.migrateFailed(t.getMessage()));
        }
    }

    private static int move(AppDatabase db, String from, String to, String category) {
        try {
            java.util.List<AppDatabase.MemoryItem> old = db.listMemoriesByStore(from);
            int n = 0;
            for (AppDatabase.MemoryItem it : old) {
                db.reassignMemoryStore(it.id, to, category);
                n++;
            }
            return n;
        } catch (Throwable t) {
            android.util.Log.w("VC_MEM", AssistantMemoryText.moveFailed(from, to, t.getMessage()));
            return 0;
        }
    }
}
