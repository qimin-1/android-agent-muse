package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住 r631 对 AppDatabase 的拆分：表/行模型与建表、升级、自愈 DDL 搬进 {@link DbModels}，
 * AppDatabase 只留门面委托。
 *
 * <p>公开 API 不变的机制是 Java 的成员类型继承：{@code AppDatabase extends DbModels} 之后，
 * 调用方继续写 {@code AppDatabase.GmRoom} / {@code AppDatabase.ScheduledTask} 都能解析。
 * 因此本测试同时锁住「基类持有这些类型」与「门面不再自带这些类型」。
 */
public class DbModelsSplitStructureTest {

    private static final String MODELS = "src/main/java/com/linyuan/app/data/DbModels.java";

    /** V3-016：模型类型按两批外提为接口，DbModels 实现它们；接口成员类型会被实现类继承。 */
    private static final String MODEL_TYPES = "src/main/java/com/linyuan/app/data/DbModelTypes.java";

    private static final String MODEL_TYPES_GM = "src/main/java/com/linyuan/app/data/DbModelTypesGm.java";

    private static final String DB = "src/main/java/com/linyuan/app/data/AppDatabase.java";

    private static final String[] TYPES = {
            "MessageItem", "DshTask", "DshBinding", "MemoryItem", "EntityItem", "KnowledgeItem",
            "TapScript", "UserDoc", "ConversationSummary", "DiaryEntry", "WebLogin", "WebLink",
            "KnowledgeDocMeta", "GmRoom", "GmMember", "GmMessage", "PhoneEvent", "PhoneBucketCell",
            "PhoneAppTotal", "PhoneSnapshot", "PhoneCall", "PhoneNotification", "GmInquiryItem",
            "GmInquiry", "GmAdminMessage", "GmAdminProposal", "GmAdminConfig", "GmAnomaly",
            "GmFeedback", "GmBasicInfo", "GmQaPair", "GmQaRoomBrief", "GmCitation", "GmAgentMemory",
            "GmPoolItem", "ScheduledTask", "GmDoc", "GmDocGroup", "GmProvider", "GmCustomTemplate",
            "PerceptionNode", "PerceptionArchiveItem",
    };

    private static List<String> lines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    List<String> out = new ArrayList<String>();
                    for (String line : text.split("\n", -1)) {
                        out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
                    }
                    return out;
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    @Test
    public void facadeStaysUnderItsBudget() {
        int n = lines(DB).size();
        assertTrue("AppDatabase is " + n + " lines (budget 2100)", n <= 2100);
    }

    @Test
    public void baseOwnsEveryModelType() {
        String models = String.join("\n", lines(MODELS))
                + "\n" + String.join("\n", lines(MODEL_TYPES))
                + "\n" + String.join("\n", lines(MODEL_TYPES_GM));
        for (String type : TYPES) {
            assertTrue(type + " must live in DbModels",
                    models.contains("class " + type + " {"));
        }
    }

    @Test
    public void facadeNoLongerDeclaresModelTypes() {
        String db = String.join("\n", lines(DB));
        for (String type : TYPES) {
            assertFalse(type + " must not be re-declared in AppDatabase",
                    db.contains("class " + type + " {"));
        }
    }

    @Test
    public void baseOwnsTheSchemaPlumbing() {
        String models = String.join("\n", lines(MODELS));
        assertTrue(models.contains("extends SQLiteOpenHelper"));
        assertTrue(models.contains("boolean ftsReady() {"));
        assertTrue(models.contains("public void onCreate(SQLiteDatabase db) {"));
        assertTrue(models.contains("public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {"));
        for (String ensure : new String[]{"ensureUserDocsTable", "ensureTapScriptsTable",
                "ensureGmPendingQuestionsTable", "ensureGmFeedbackTable", "ensureAdminTables",
                "ensureScheduledTasksTable"}) {
            assertTrue(ensure + " must live in DbModels", models.contains("void " + ensure + "()"));
        }
    }

    @Test
    public void facadeExtendsTheBaseAndKeepsPublicApi() {
        List<String> db = lines(DB);
        String all = String.join("\n", db);
        assertTrue(all.contains("public class AppDatabase extends DbModels implements GmChatStoreFacade, GmAdminStoreFacade,"));
        assertTrue(all.contains("MessageStoreFacade, MemoryStoreFacade {"));
        assertTrue(all.contains("public AppDatabase(Context context) {"));
        assertTrue("public constants stay on the facade",
                all.contains("public static final int MSG_KIND_NORMAL = 0;"));
        assertTrue(all.contains("public static final int MATERIAL_POOL_MAX_ITEMS = 500;"));
        // 门面不再自己实现建表/升级
        assertFalse(all.contains("void ensureAdminTables()"));
        assertFalse(all.contains("DbSchema.onCreate(db);"));
        assertFalse(all.contains("AppDatabase.class"));
    }

    @Test
    public void lineEndingsStayConsistent() {
        for (String rel : new String[]{MODELS, DB, MODEL_TYPES, MODEL_TYPES_GM}) {
            String text = raw(rel);
            int crlf = text.split("\r\n", -1).length - 1;
            int lf = text.split("\n", -1).length - 1;
            if (crlf > 0) assertEquals(rel + ": no bare LF lines when CRLF is used", crlf, lf);
            else assertEquals(rel + ": no stray CR when LF is used", 0,
                    text.split("\r", -1).length - 1);
        }
    }

    private static String raw(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found");
        return "";
    }
}