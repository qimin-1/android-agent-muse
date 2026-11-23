package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r559：锁定定时任务工具的错误与成功文案，以及每天/每周的排程描述。 */
public class TaskToolTextTest {

    @Test
    public void errors() {
        assertEquals("未知任务工具", TaskToolText.unknownTool());
        assertEquals("prompt 不能为空（到点要执行什么）", TaskToolText.promptRequired());
        assertEquals("活动定时任务已达上限 15 个。请先取消一些不用的任务（用 list_tasks 查看）。",
                TaskToolText.activeLimit(15));
        assertEquals("没有找到 id=42 的任务，请先用 list_tasks 查看", TaskToolText.taskNotFound(42));
        assertEquals("未知 action：boom", TaskToolText.unknownAction("boom"));
    }

    @Test
    public void successMessages() {
        assertEquals("已创建定时任务「早报」，执行时间：每天 09:05",
                TaskToolText.created("早报", "每天 09:05"));
        assertEquals("已取消并删除任务「早报」", TaskToolText.cancelled("早报"));
        assertEquals("已暂停任务「早报」", TaskToolText.paused("早报"));
        assertEquals("已恢复任务「早报」", TaskToolText.resumed("早报"));
        assertEquals("（不再执行）", TaskToolText.neverAgain());
    }

    @Test
    public void scheduleDescriptions() {
        assertEquals("每天 09:05", TaskToolText.daily("09:05"));
        assertEquals("周一", TaskToolText.weekday(1));
        assertEquals("周三", TaskToolText.weekday(3));
        assertEquals("周日", TaskToolText.weekday(7));
    }

    @Test
    public void weekdayClampsOutOfRange() {
        assertEquals("周一", TaskToolText.weekday(0));
        assertEquals("周一", TaskToolText.weekday(-3));
        assertEquals("周日", TaskToolText.weekday(99));
    }

    @Test
    public void composedScheduleLine() {
        String line = TaskToolText.weekday(3) + " " + "18:30";
        assertEquals("周三 18:30", line);
    }
}