package org.miniteam.pms.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.miniteam.pms.progress.dto.CriticalPathVO;
import org.miniteam.pms.progress.dto.GanttVO;
import org.miniteam.pms.progress.dto.OverviewVO;
import org.miniteam.pms.project.entity.ProjectMember;
import org.miniteam.pms.task.ProjectTaskSnapshot;
import org.miniteam.pms.task.entity.Task;
import org.miniteam.pms.task.entity.TaskDependency;

/** 进度计算：预测完工、字母编号、待办标签、甘特图、关键路径、总览，以及可见范围。 */
public class ProgressCalculatorTest {

    static final LocalDate START = LocalDate.parse("2026-10-19");
    static final LocalDate PLAN_END = LocalDate.parse("2026-11-13");
    /** 周三 */
    static final LocalDate TODAY = LocalDate.parse("2026-11-04");

    static Task task(long id, String status, String start, int days, String due, Long assignee) {
        Task t = new Task();
        t.setId(id);
        t.setTaskNo((int) id);
        t.setTitle("任务" + id);
        t.setStatus(status);
        t.setAssigneeId(assignee);
        t.setAssigneeUsername(assignee == null ? null : "u" + assignee);
        t.setAssigneeRealName(assignee == null ? null : "成员" + assignee);
        t.setImportance(3);
        t.setUrgency(3);
        t.setPlanDays(days);
        t.setEstHours(days * 8.0);
        t.setPlanStart(start == null ? null : LocalDate.parse(start));
        t.setDueDate(due == null ? null : LocalDate.parse(due));
        return t;
    }

    static TaskDependency dep(long id, long pre, long next) {
        TaskDependency d = new TaskDependency();
        d.setId(id);
        d.setPreTaskId(pre);
        d.setNextTaskId(next);
        return d;
    }

    static ProjectMember member(long userId, boolean canEdit) {
        ProjectMember m = new ProjectMember();
        m.setUserId(userId);
        m.setUsername("u" + userId);
        m.setRealName("成员" + userId);
        m.setWeeklyCapacity(40);
        m.setCanEditTask(canEdit);
        return m;
    }

    /**
     * A(已完成) → B(已完成) → C(进行中，逾期 1 天) → D；E 单独一个，时差很大。
     * 关键路径 A→B→C→D，总工期 14 个工作日。
     */
    public static ProjectData data() {
        Task a = task(1, "DONE", "2026-10-19", 5, "2026-10-23", 1L);
        a.setActualStart(LocalDate.parse("2026-10-19"));
        a.setActualEnd(LocalDate.parse("2026-10-22"));
        Task b = task(2, "DONE", "2026-10-26", 5, "2026-10-30", 1L);
        b.setActualStart(LocalDate.parse("2026-10-26"));
        b.setActualEnd(LocalDate.parse("2026-11-02"));
        Task c = task(3, "DOING", "2026-11-02", 2, "2026-11-03", 2L);
        Task d = task(4, "TODO", "2026-11-05", 2, "2026-11-06", 2L);
        Task e = task(5, "TODO", "2026-11-02", 1, "2026-11-02", 3L);
        ProjectTaskSnapshot snap = new ProjectTaskSnapshot(
                TODAY, List.of(a, b, c, d, e), List.of(dep(1, 1, 2), dep(2, 2, 3), dep(3, 3, 4)), Map.of());
        return new ProjectData(START, PLAN_END, snap, List.of(member(1, true), member(2, false), member(3, false)));
    }

    public static final Viewer PM = new Viewer(1L, true);

    @Test
    void forecastPushesPlannedEndByDynamicCpm() {
        // 手算过程（today = 2026-11-04 周三）：
        // 1(DONE): actualEnd = 10-22
        // 2(DONE): actualEnd = 11-02
        // 3(DOING, planDays=2, progress=0, due=11-03): rem=2，从今天 11-04 起算，11-05(周四) 完工（比 11-03 晚 2 自然日）
        // 4(TODO, pred=3, planStart=11-05, planDays=2, due=11-06): nextWorkday(11-05)=11-06(周五)，跳过周末到 11-09(周一) 完工（比
        // 11-06 晚 3 自然日）
        // 5(TODO, planStart=11-02, planDays=1, due=11-02): 从今天 11-04 起算，11-04 完工
        // plannedEnd = max(dueDate) = 2026-11-06；predictedEnd = 2026-11-09；delayDays = 3（自然日）；
        // 预测关键链 = [3, 4]，链上晚得最多的是任务 4（+3 天 > 任务 3 的 +2 天）。
        ProgressForecast f = ProgressForecast.of(data().snap(), PLAN_END);
        assertEquals(LocalDate.parse("2026-11-06"), f.plannedEnd());
        assertEquals(LocalDate.parse("2026-11-09"), f.predictedEnd());
        assertEquals(3, f.delayDays());
        assertEquals(List.of(3L, 4L), f.criticalChain());
        assertEquals(4L, f.cause().getId());
    }

    @Test
    void forecastWithoutTasksFallsBackToProjectEnd() {
        ProjectTaskSnapshot empty = new ProjectTaskSnapshot(TODAY, List.of(), List.of(), Map.of());
        ProgressForecast f = ProgressForecast.of(empty, PLAN_END);
        assertEquals(PLAN_END, f.plannedEnd());
        assertEquals(0, f.delayDays());
        assertNull(f.cause());
    }

    @Test
    void lettersRunPastZ() {
        assertEquals("A", ProgressCalculator.letters(0));
        assertEquals("Z", ProgressCalculator.letters(25));
        assertEquals("AA", ProgressCalculator.letters(26));
        assertEquals("AB", ProgressCalculator.letters(27));
        assertEquals("BA", ProgressCalculator.letters(52));
    }

    @Test
    void labelsFollowPlanStartThenTaskNo() {
        Map<Long, String> labels = ProgressCalculator.labels(data().snap());
        // 开始日：A 10-19，B 10-26，C、E 都是 11-02（编号 3 在前），D 11-05
        assertEquals("A", labels.get(1L));
        assertEquals("B", labels.get(2L));
        assertEquals("C", labels.get(3L));
        assertEquals("D", labels.get(5L));
        assertEquals("E", labels.get(4L));
    }

    @Test
    void dueTags() {
        assertEquals("逾期", ProgressCalculator.dueTag(TODAY.minusDays(1), TODAY, 1));
        assertEquals("今天", ProgressCalculator.dueTag(TODAY, TODAY, 0));
        assertEquals("周五", ProgressCalculator.dueTag(LocalDate.parse("2026-11-06"), TODAY, 0));
        assertEquals("下周二", ProgressCalculator.dueTag(LocalDate.parse("2026-11-10"), TODAY, 0));
        assertEquals("11月24日", ProgressCalculator.dueTag(LocalDate.parse("2026-11-24"), TODAY, 0));
        assertEquals("无截止", ProgressCalculator.dueTag(null, TODAY, 0));
    }

    @Test
    void ganttMarksCriticalTasksAndOverrun() {
        GanttVO g = ProgressCalculator.gantt(data(), PM, null, null);
        assertEquals(5, g.tasks().size());
        assertEquals(14, g.totalDuration());
        assertEquals(LocalDate.parse("2026-11-09"), g.predictedEnd());
        assertEquals(3, g.delayDays());
        GanttVO.Task c =
                g.tasks().stream().filter(t -> t.taskId() == 3L).findFirst().orElseThrow();
        assertTrue(c.critical());
        assertEquals(0, c.totalFloat());
        assertEquals(1, c.overrunDays());
        // 逾期的任务画到今天
        assertEquals(TODAY, c.predictedEnd());
        GanttVO.Task e =
                g.tasks().stream().filter(t -> t.taskId() == 5L).findFirst().orElseThrow();
        assertFalse(e.critical());
        assertEquals(13, e.totalFloat());
        assertEquals(3, g.dependencies().size());
    }

    @Test
    void ganttCanBeClippedByDate() {
        GanttVO g = ProgressCalculator.gantt(data(), PM, LocalDate.parse("2026-11-03"), null);
        // 11-03 之前就结束的 A、B、E 不返回，C（到 11-03）和 D 留着
        assertEquals(
                List.of(3L, 4L), g.tasks().stream().map(GanttVO.Task::taskId).toList());
        // 依赖只留两端都在的
        assertEquals(1, g.dependencies().size());
    }

    @Test
    void criticalPathListsOnlyZeroSlackTasksInOrder() {
        CriticalPathVO cp = ProgressCalculator.criticalPath(data(), PM);
        assertEquals(List.of(1L, 2L, 3L, 4L), cp.path());
        assertEquals(List.of("A", "B", "C", "E"), cp.pathLabels());
        assertEquals(3, cp.delayDays());
        assertEquals(4L, cp.delayCause().id());
        assertEquals(5, cp.rows().size());
    }

    @Test
    void forecastAccountsForInProgressRemainingWorkdays() {
        // 手算（today = 2026-11-04 周三）：
        // T1(DONE, actualEnd=11-03) -> T2(DOING, 11-02..11-06, planDays=5) -> T3(TODO, 11-09..11-10, planDays=2)
        // 情景 A：T2 progress=60% -> 剩余工期 max(1, ceil(5 * 40 / 100)) = 2 工作日；
        //   从今天 11-04 起算 2 个工作日，11-05(周四) 完成；T3 最早开始 max(11-04, 11-09, next(11-05)=11-06) = 11-09，
        //   11-10(周二) 完工 -> plannedEnd=11-10, predictedEnd=11-10, delayDays=0, cause=null。
        // 情景 B：T2 progress=20% -> 剩余工期 max(1, ceil(5 * 80 / 100)) = 4 工作日；
        //   从 11-04(周三) 起算：11-04, 11-05, 11-06, 11-09(周一) 完成（比自身 11-06 晚 3 天）；
        //   T3 从 nextWorkday(11-09)=11-10(周二) 起算 2 天到 11-11(周三)（比自身 11-10 晚 1 天）；
        //   plannedEnd=11-10, predictedEnd=11-11, delayDays=1, criticalChain=[2, 3], cause=T2(+3 > +1)。
        Task t1 = task(1, "DONE", "2026-10-26", 5, "2026-10-30", 1L);
        t1.setActualEnd(LocalDate.parse("2026-11-03"));
        Task t2 = task(2, "DOING", "2026-11-02", 5, "2026-11-06", 2L);
        t2.setProgress(60);
        Task t3 = task(3, "TODO", "2026-11-09", 2, "2026-11-10", 2L);
        List<TaskDependency> deps = List.of(dep(1, 1, 2), dep(2, 2, 3));

        ProjectTaskSnapshot onTrack = new ProjectTaskSnapshot(TODAY, List.of(t1, t2, t3), deps, Map.of());
        ProgressForecast f1 = ProgressForecast.of(onTrack, PLAN_END);
        assertEquals(LocalDate.parse("2026-11-10"), f1.predictedEnd());
        assertEquals(0, f1.delayDays());
        assertNull(f1.cause());

        t2.setProgress(20);
        ProjectTaskSnapshot behind = new ProjectTaskSnapshot(TODAY, List.of(t1, t2, t3), deps, Map.of());
        ProgressForecast f2 = ProgressForecast.of(behind, PLAN_END);
        assertEquals(LocalDate.parse("2026-11-10"), f2.plannedEnd());
        assertEquals(LocalDate.parse("2026-11-11"), f2.predictedEnd());
        assertEquals(1, f2.delayDays());
        assertEquals(List.of(2L, 3L), f2.criticalChain());
        assertEquals(2L, f2.cause().getId());

        // 情景 C：T2 progress=95% -> ceil(5 * 5 / 100) = 1，当天完成，不延期
        t2.setProgress(95);
        ProjectTaskSnapshot almostDone = new ProjectTaskSnapshot(TODAY, List.of(t1, t2, t3), deps, Map.of());
        ProgressForecast f3 = ProgressForecast.of(almostDone, PLAN_END);
        assertEquals(0, f3.delayDays());
    }

    @Test
    void forecastDetectsNonCriticalTaskBecomingNewBottleneck() {
        // 手算（today = 2026-10-26 周一）：
        // 静态 CPM 关键链：T1(DONE, 10-19..10-20, 2d, actualEnd=10-20) -> T2(DOING, 10-21..10-23, 3d, progress=50)
        //   静态总工期 5，T1/T2 的 slack = 0；T2 剩余工期 = ceil(3*0.5)=2，从 10-26 起算至 10-27(周二) 完工。
        // 非关键任务 T3(TODO, 10-19..10-21, 3d, due=10-21)：静态 slack = 2（非关键），但尚未开始，
        //   从 10-26(周一) 起算需 3 工作日至 10-28(周三) 完工（比自身 dueDate 10-21 晚 7 自然日），反超成为新瓶颈！
        // 结果：plannedEnd=10-23, predictedEnd=10-28, delayDays=5, criticalChain=[3], cause=T3。
        LocalDate today = LocalDate.parse("2026-10-26");
        Task t1 = task(1, "DONE", "2026-10-19", 2, "2026-10-20", 1L);
        t1.setActualEnd(LocalDate.parse("2026-10-20"));
        Task t2 = task(2, "DOING", "2026-10-21", 3, "2026-10-23", 1L);
        t2.setProgress(50);
        Task t3 = task(3, "TODO", "2026-10-19", 3, "2026-10-21", 2L);

        ProjectTaskSnapshot snap = new ProjectTaskSnapshot(today, List.of(t1, t2, t3), List.of(dep(1, 1, 2)), Map.of());
        assertFalse(snap.onCriticalPath(3L));
        ProgressForecast f = ProgressForecast.of(snap, LocalDate.parse("2026-10-30"));
        assertEquals(LocalDate.parse("2026-10-23"), f.plannedEnd());
        assertEquals(LocalDate.parse("2026-10-28"), f.predictedEnd());
        assertEquals(5, f.delayDays());
        assertEquals(List.of(3L), f.criticalChain());
        assertEquals(3L, f.cause().getId());
    }

    @Test
    void forecastWarnsEarlyBeforeDueDateAndProtectsVisibility() {
        // 手算（today = 2026-11-04 周三）：
        // T1(DOING, 10-19..11-05, 14d, progress=95, assignee=1)：静态关键路径(slack=0)，剩余 1 天今日 11-04 完成。
        // T2(TODO, 11-02..11-06, 5d, due=11-06, assignee=2)：静态非关键(slack=9)且尚未到截止日(overdue=0)，
        //   但尚未开始，从 11-04 起算 5 工作日将在 11-10(周二) 完工 -> plannedEnd=11-06, predictedEnd=11-10, delayDays=4。
        // 无编辑权限的成员 3 看不到非关键且非自己负责的 T2，头条只提示预计延期天数，不泄露 T2 标题或 id。
        Task t1 = task(1, "DOING", "2026-10-19", 14, "2026-11-05", 1L);
        t1.setProgress(95);
        Task t2 = task(2, "TODO", "2026-11-02", 5, "2026-11-06", 2L);
        ProjectTaskSnapshot snap = new ProjectTaskSnapshot(TODAY, List.of(t1, t2), List.of(), Map.of());
        ProjectData pd =
                new ProjectData(START, PLAN_END, snap, List.of(member(1, true), member(2, false), member(3, false)));

        OverviewVO pmOverview = ProgressCalculator.overview(pd, PM, 5);
        assertTrue(pmOverview.headline().risk());
        assertEquals(4, pmOverview.headline().delayDays());
        assertEquals(2L, pmOverview.headline().targetTaskId());
        assertTrue(pmOverview.headline().title().contains("按关键路径动态重算"));

        OverviewVO member3Overview = ProgressCalculator.overview(pd, new Viewer(3L, false), 5);
        assertTrue(member3Overview.headline().risk());
        assertEquals(4, member3Overview.headline().delayDays());
        assertNull(member3Overview.headline().targetTaskId());
        assertFalse(member3Overview.headline().title().contains("任务2"));
        assertTrue(member3Overview.headline().title().contains("按关键路径动态重算"));
    }

    @Test
    void headlineFiltersBlockedTasksByViewerVisibility() {
        // 手算：T4(10d) 在关键路径上；T1(2d, 逾期 1 天, 负责人 2) 阻塞 T2(2d, 负责人 2) 和 T3(2d, 负责人 3)，
        // T1/T2/T3 均不在关键路径上。成员 2 查看概览时，headline.blockedTasks 只能看到 T2，不能泄露成员 3 的 T3。
        Task t1 = task(1, "DOING", "2026-11-02", 2, "2026-11-03", 2L);
        Task t2 = task(2, "TODO", "2026-11-04", 2, "2026-11-05", 2L);
        Task t3 = task(3, "TODO", "2026-11-04", 2, "2026-11-05", 3L);
        Task t4 = task(4, "TODO", "2026-11-02", 10, "2026-11-13", 1L);
        ProjectTaskSnapshot snap =
                new ProjectTaskSnapshot(TODAY, List.of(t1, t2, t3, t4), List.of(dep(1, 1, 2), dep(2, 1, 3)), Map.of());
        ProjectData pd =
                new ProjectData(START, PLAN_END, snap, List.of(member(1, true), member(2, false), member(3, false)));

        OverviewVO pmOverview = ProgressCalculator.overview(pd, PM, 5);
        assertEquals(2, pmOverview.headline().blockedTasks().size());
        assertTrue(pmOverview.headline().title().contains("2 项任务因此受阻"));

        OverviewVO member2Overview = ProgressCalculator.overview(pd, new Viewer(2L, false), 5);
        assertEquals(
                List.of(2L),
                member2Overview.headline().blockedTasks().stream()
                        .map(x -> x.id())
                        .toList());
        assertTrue(member2Overview.headline().title().contains("1 项任务因此受阻"));
    }

    @Test
    void criticalPathAndForecastIgnoreUnscheduledTasks() {
        // 手算（today = 2026-10-26 周一）：
        // T1 未排期（planStart=null, due=null, planDays=20），不入 CPM/预测网络；
        // T2(TODO, 10-19..10-23, 5d) -> T3(TODO, 10-26..10-30, 5d)：
        //   CPM 总工期 = 10，path = [2, 3]；
        //   动态预测：T2 从 10-26 到 10-30(+7 天)，T3 从 11-02 到 11-06(+7 天)，
        //   plannedEnd=10-30, predictedEnd=11-06, delayDays=7, cause=T2(同晚 7 天取编号小的 2)。
        LocalDate today = LocalDate.parse("2026-10-26");
        Task t1 = task(1, "TODO", null, 20, null, 1L);
        Task t2 = task(2, "TODO", "2026-10-19", 5, "2026-10-23", 1L);
        Task t3 = task(3, "TODO", "2026-10-26", 5, "2026-10-30", 1L);
        ProjectTaskSnapshot snap = new ProjectTaskSnapshot(today, List.of(t1, t2, t3), List.of(dep(1, 2, 3)), Map.of());
        ProjectData pd = new ProjectData(START, PLAN_END, snap, List.of(member(1, true)));

        CriticalPathVO cp = ProgressCalculator.criticalPath(pd, PM);
        assertEquals(List.of(2L, 3L), cp.path());
        assertEquals(10, cp.totalDuration());
        assertEquals(LocalDate.parse("2026-10-30"), cp.plannedEnd());
        assertEquals(LocalDate.parse("2026-11-06"), cp.predictedEnd());
        assertEquals(7, cp.delayDays());
        assertEquals(2L, cp.delayCause().id());
    }

    @Test
    void overviewStatsHeadlineAndTodo() {
        OverviewVO o = ProgressCalculator.overview(data(), PM, 5);
        assertEquals(TODAY, o.date());
        assertEquals(17, o.issueNo());
        assertEquals(5, o.stats().total());
        assertEquals(2, o.stats().done());
        assertEquals(3, o.stats().remaining());
        // 未完成的关键任务：C、D
        assertEquals(2, o.stats().criticalRemaining());
        // C 逾期 1 天，E 逾期 2 天
        assertEquals(2, o.stats().overdue());
        assertEquals(9, o.stats().remainingDays());
        assertTrue(o.headline().risk());
        assertEquals(3L, o.headline().targetTaskId());
        assertEquals("任务3逾期 1 天，1 项任务因此受阻", o.headline().title());
        assertEquals(40, o.progress().percent());
        // PM（用户 1）自己没有未完成任务
        assertEquals(0, o.todoTotal());
        assertEquals(3, o.schedule().rows().size());
        assertEquals(LocalDate.parse("2026-11-02"), o.schedule().from());
        assertEquals(LocalDate.parse("2026-11-08"), o.schedule().to());
        // 用户 2 本周的任务条：C（逾期，画到今天）和 D
        assertEquals(2, o.schedule().rows().get(1).bars().size());
    }

    @Test
    void todoOnlyHasMyOpenTasks() {
        List<?> mine = ProgressCalculator.todo(data(), new Viewer(2L, false));
        assertEquals(2, mine.size());
        assertEquals(
                "逾期",
                ProgressCalculator.todo(data(), new Viewer(2L, false)).get(0).dueTag());
    }

    @Test
    void membersWithoutEditPermissionOnlySeeOwnAndCriticalTasks() {
        // 用户 3 只负责 E；E 不在关键路径上，A、B 已完成，C、D 在关键路径上
        GanttVO g = ProgressCalculator.gantt(data(), new Viewer(3L, false), null, null);
        assertEquals(
                List.of(3L, 4L, 5L),
                g.tasks().stream().map(GanttVO.Task::taskId).sorted().toList());
        OverviewVO o = ProgressCalculator.overview(data(), new Viewer(3L, false), 5);
        assertEquals(3, o.stats().total());
    }

    @Test
    void priorityRankingIsSortedAndRanked() {
        var ranking = ProgressCalculator.priorityRanking(data(), PM);
        assertEquals(3, ranking.size());
        for (int i = 0; i < ranking.size(); i++) {
            assertEquals(i + 1, ranking.get(i).rank());
            if (i > 0) {
                assertTrue(ranking.get(i - 1).score() >= ranking.get(i).score());
            }
        }
        assertTrue(ranking.stream().allMatch(r -> r.timeUrgency() >= 0 && r.timeUrgency() <= 1));
    }
}
