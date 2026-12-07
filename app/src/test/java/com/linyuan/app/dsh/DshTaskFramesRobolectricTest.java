package com.linyuan.app.dsh;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.app.Activity;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/**
 * V3-079：DSH 下行任务帧的落库行为。
 *
 * <p>DshTaskFrames 此前 0 行执行。这里用真实 SQLite 验证 accepted 回填、进度只写 result、
 * task.list 的终态收尾，以及快照一定会触发一次任务列表请求；通知/广播失败不影响状态断言。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DshTaskFramesRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private Map<String, JSONObject> approvals;
    private int[] listRequests;
    private DshTaskFrames frames;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        approvals = new HashMap<>();
        listRequests = new int[]{0};
        frames = new DshTaskFrames(activity, db, approvals, () -> listRequests[0]++);
        db.createDshTask("r1", 7L, "旧标题", "提示词");
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void acceptedFillsServerIdSessionAndTitle() throws Exception {
        frames.handleAccepted(new JSONObject("{\"requestId\":\"r1\",\"taskId\":\"srv1\","
                + "\"sessionId\":\"sess1\",\"title\":\"新标题\"}"));

        AppDatabase.DshTask task = db.getDshTask("r1");
        assertEquals("srv1", task.dshTaskId);
        assertEquals("sess1", task.sessionId);
        assertEquals("running", task.status);

        AppDatabase.DshBinding binding = db.getDshBinding(7L);
        assertEquals("sess1", binding.sessionId);
        assertEquals("新标题", binding.title);
    }

    @Test
    public void taskEventWritesProgressOnlyForAssistantText() throws Exception {
        db.updateDshTaskAccepted("r1", "srv1", "sess1");
        frames.handleTaskEvent(new JSONObject("{\"requestId\":\"r1\","
                + "\"event\":{\"kind\":\"assistant\",\"text\":\"半截结果\"}}"));

        AppDatabase.DshTask task = db.getDshTask("r1");
        assertEquals("running", task.status);
        assertEquals("半截结果", task.result);

        frames.handleTaskEvent(new JSONObject("{\"requestId\":\"r1\","
                + "\"event\":{\"kind\":\"tool\",\"text\":\"不该落库\"}}"));
        assertEquals("半截结果", db.getDshTask("r1").result);
    }

    @Test
    public void taskListFinishesLocallyUnfinishedTerminalTask() throws Exception {
        db.updateDshTaskAccepted("r1", "srv1", "sess1");
        JSONArray tasks = new JSONArray("[{\"requestId\":\"r1\",\"status\":\"done\","
                + "\"text\":\"完成了\"}]");

        frames.handleTaskList(tasks);

        AppDatabase.DshTask task = db.getDshTask("r1");
        assertEquals("done", task.status);
        assertEquals("完成了", task.result);
        assertEquals(0, db.listUnfinishedDshTasks().size());
    }

    @Test
    public void snapshotAlwaysRequestsTaskListEvenWhenEmpty() throws Exception {
        frames.handleSnapshot(new JSONObject("{\"tasks\":[]}"));
        assertEquals(1, listRequests[0]);

        frames.handleSnapshot(new JSONObject("{\"tasks\":[{\"requestId\":\"unknown\"}]}"));
        assertEquals(2, listRequests[0]);
        assertNull(db.getDshTask("unknown"));
    }
}