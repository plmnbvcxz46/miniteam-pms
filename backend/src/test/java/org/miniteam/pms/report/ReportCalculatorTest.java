package org.miniteam.pms.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.miniteam.pms.progress.ProgressCalculatorTest;
import org.miniteam.pms.progress.ProgressForecast;
import org.miniteam.pms.progress.ProjectData;
import org.miniteam.pms.progress.Viewer;
import org.miniteam.pms.project.entity.ProjectMember;
import org.miniteam.pms.report.dto.ReportsVO;
import org.miniteam.pms.task.ProjectTaskSnapshot;
import org.miniteam.pms.task.entity.Task;

/** 报表计算：用 ProgressCalculatorTest 里那组 5 个任务，今天是 2026-11-04（周三）。 */
class ReportCalculatorTest {

    final ProjectData data = ProgressCalculatorTest.data();
    final Viewer pm = ProgressCalculatorTest.PM;

    @Test
    void summaryCountsAndRates() {
        ReportsVO.Summary s = ReportCalculator.build(data, pm).summary();
        assertEquals(5, s.total());
        assertEquals(2, s.done());
        assertEquals(3, s.remaining());
        assertEquals(0.4, s.completionRate(), 1e-9);
        // A 按期（完成 10-22 ≤ 截止 10-23），B 晚了（11-02 > 10-30）
        assertEquals(0.5, s.onTimeRate(), 1e-9);
        assertEquals(0.5, s.delayRate(), 1e-9);
        // 10-19 到 11-13 共 26 天，4 周；11-04 在第 3 周
        assertEquals(4, s.totalWeeks());
        assertEquals(3, s.weekNo());
    }

    @Test
    void weeklyCompletedHasOneEntryPerWeek() {
        List<ReportsVO.WeeklyCompleted> weeks = ReportCalculator.build(data, pm).weeklyCompleted();
        assertEquals(4, weeks.size());
        assertEquals(LocalDate.parse("2026-10-19"), weeks.get(0).weekStart());
        // A 在第 1 周完成，B（11-02）在第 3 周完成
        assertEquals(
                List.of(1, 0, 1, 0),
                weeks.stream().map(ReportsVO.WeeklyCompleted::count).toList());
        assertEquals(
                List.of(false, false, true, false),
                weeks.stream().map(ReportsVO.WeeklyCompleted::current).toList());
    }

    @Test
    void durationDeviationCountsWorkdaysInclusive() {
        List<ReportsVO.DurationDeviation> list =
                ReportCalculator.build(data, pm).deviations();
        assertEquals(2, list.size());
        // 最近完成的在前：B 10-26（周一）到 11-02（周一）跨一个周末，共 6 个工作日，计划 5 天
        assertEquals("任务2", list.get(0).label());
        assertEquals(6, list.get(0).actualDays());
        assertEquals(1, list.get(0).deviationDays());
        // A 10-19 到 10-22 共 4 个工作日，计划 5 天，提前 1 天
        assertEquals(-1, list.get(1).deviationDays());
    }

    @Test
    void forecastReportsRiskAndRemaining() {
        ReportsVO.Forecast f = ReportCalculator.build(data, pm).forecast();
        assertEquals(LocalDate.parse("2026-11-06"), f.plannedEnd());
        assertEquals(LocalDate.parse("2026-11-09"), f.predictedEnd());
        // 延期天数取计划完工（周五 11-06）与预测完工（周一 11-09）的自然日差
        assertEquals(3, f.delayDays());
        assertEquals(3, f.remaining());
        assertTrue(f.risk());
    }

    @Test
    void burndownWeekCoversMondayToSunday() {
        ReportsVO.Burndown b = ReportCalculator.build(data, pm).burndownWeek();
        assertEquals("项", b.unit());
        assertEquals(7, b.points().size());
        assertEquals(LocalDate.parse("2026-11-02"), b.points().get(0).date());
        assertEquals(LocalDate.parse("2026-11-08"), b.points().get(6).date());
        // 周一结束时 A、B 都已完成（B 是 11-02），剩 3 项；今天之后没有实际值
        assertEquals(3.0, b.points().get(0).actual());
        assertEquals(3.0, b.points().get(2).actual());
        assertNull(b.points().get(3).actual());
        // 今天之前没有预测值，今天起有
        assertNull(b.points().get(1).predicted());
        assertEquals(3.0, b.points().get(2).predicted());
    }

    @Test
    void burndownPlannedCountsTasksDueAfterTheDate() {
        ReportsVO.Burndown b = ReportCalculator.build(data, pm).burndownAll();
        // 项目开始当天：5 个任务截止日都在之后
        assertEquals(5.0, b.points().get(0).planned());
        // 预测线最后一点（预测完成日）降到 0
        ReportsVO.BurndownPoint last = b.points().get(b.points().size() - 1);
        assertEquals(b.predictedEnd(), last.date());
        assertEquals(0.0, last.predicted());
        assertEquals(0.0, last.planned());
    }

    @Test
    void restrictedViewerOnlyCountsVisibleTasks() {
        ReportsVO r = ReportCalculator.build(data, new Viewer(3L, false));
        assertEquals(3, r.summary().total());
        // 预测完工是整个项目的，不随可见范围变
        assertEquals(LocalDate.parse("2026-11-09"), r.forecast().predictedEnd());
    }

    @Test
    void workloadSumsOpenTaskHoursPerMember() {
        var w = ReportCalculator.build(data, pm).workload();
        assertEquals(3, w.members().size());
        // 用户 2：C 16 小时 + D 16 小时
        assertEquals(32.0, w.members().get(1).loadHours());
        assertEquals(2, w.members().get(1).taskCount());
        // 用户 1 只有已完成的任务
        assertEquals(0.0, w.members().get(0).loadHours());
        assertEquals(8.0, w.members().get(2).loadHours());
        assertTrue(w.variance() > 0);
    }

    @Test
    void workloadProratesCrossWeekTasksAndChecksOverload() {
        // 手算（今天 2026-11-04 周三，本周为 2026-11-02 周一至 2026-11-08 周日）：
        // 成员 1（容量 40）：
        //   T1：10-29(四)~11-04(三)，40h。总工作日 5（10-29,30,11-02,03,04），本周交集 3（11-02,03,04）-> 本周 40*3/5 = 24.0h；
        //   T2：未排期（起止为空），10h -> 按全部工时计入本周 = 10.0h；
        //   T3：10-26~10-30（上周），16h -> 本周交集 0h；
        //   T4：11-09~11-13（下周），24h -> 本周交集 0h；
        //   T5：11-02~11-03 已完成（DONE），8h -> 不计入负载。
        //   汇总：loadHours = 40 + 10 + 16 + 24 = 90.0h，weeklyHours = 24.0 + 10.0 = 34.0h，
        //         taskCount = 4，overCapacity = (34.0 > 40) = false（避免跨周任务触发误超载）。
        // 成员 2（容量 30）：T6 11-02~11-06，30h -> weeklyHours = 30.0，边界相等 30.0 > 30 为 false。
        // 成员 3（容量 30）：T7 11-02~11-06，32h -> weeklyHours = 32.0 > 30，overCapacity = true。
        // 总体方差（按 loadHours 90, 30, 32）：均值 152/3，((118/3)^2 + (-62/3)^2 + (-56/3)^2)/3 = 20904/27 = 774.22。
        LocalDate today = LocalDate.parse("2026-11-04");
        var t1 = scheduledTask(1L, "DOING", "2026-10-29", "2026-11-04", 40.0, 1L);
        var t2 = scheduledTask(2L, "TODO", null, null, 10.0, 1L);
        var t3 = scheduledTask(3L, "TODO", "2026-10-26", "2026-10-30", 16.0, 1L);
        var t4 = scheduledTask(4L, "TODO", "2026-11-09", "2026-11-13", 24.0, 1L);
        var t5 = scheduledTask(5L, "DONE", "2026-11-02", "2026-11-03", 8.0, 1L);
        var t6 = scheduledTask(6L, "DOING", "2026-11-02", "2026-11-06", 30.0, 2L);
        var t7 = scheduledTask(7L, "DOING", "2026-11-02", "2026-11-06", 32.0, 3L);

        var w = ReportCalculator.workload(
                List.of(t1, t2, t3, t4, t5, t6, t7),
                today,
                List.of(memberWithCapacity(1L, 40), memberWithCapacity(2L, 30), memberWithCapacity(3L, 30)));
        assertEquals(90.0, w.members().get(0).loadHours());
        assertEquals(34.0, w.members().get(0).weeklyHours());
        assertEquals(4, w.members().get(0).taskCount());
        assertFalse(w.members().get(0).overCapacity());
        assertEquals(30.0, w.members().get(1).weeklyHours());
        assertFalse(w.members().get(1).overCapacity());
        assertEquals(32.0, w.members().get(2).weeklyHours());
        assertTrue(w.members().get(2).overCapacity());
        assertEquals(774.22, w.variance());
    }

    @Test
    void overdueProjectSummaryKeepsActualWeekNo() {
        // 手算：项目 2026-10-19 ~ 2026-11-13 共 26 天，totalWeeks = (26 + 6) / 7 = 4 周。
        // today = 2026-11-16 时距 startDate 28 天，weekNo = 28 / 7 + 1 = 5（超期后保持第 5 周，不再归 0）。
        // today = 2026-10-18（项目尚未开始）时 weekNo = 0。
        LocalDate start = LocalDate.parse("2026-10-19");
        LocalDate planEnd = LocalDate.parse("2026-11-13");
        var snapWeek5 = new ProjectTaskSnapshot(LocalDate.parse("2026-11-16"), List.of(), List.of(), Map.of());
        ReportsVO.Summary overdue =
                ReportCalculator.summary(new ProjectData(start, planEnd, snapWeek5, List.of()), List.of());
        assertEquals(4, overdue.totalWeeks());
        assertEquals(5, overdue.weekNo());

        var snapBefore = new ProjectTaskSnapshot(LocalDate.parse("2026-10-18"), List.of(), List.of(), Map.of());
        ReportsVO.Summary notStarted =
                ReportCalculator.summary(new ProjectData(start, planEnd, snapBefore, List.of()), List.of());
        assertEquals(0, notStarted.weekNo());
    }

    @Test
    void burndownPredictionDoesNotDropToZeroWhenPredictedEndNotAfterToday() {
        // 手算：today = 2026-11-04（本周 11-02 ~ 11-08），尚有 2 项未完成且无截止日任务（remainingToday = 2）。
        // 当预测完工日为 2026-10-25（早于今天）或 2026-11-04（等于今天）时，
        // 11-04 及之后日期（11-05 ~ 11-08）预测线均应保持 2.0，不能按 1 天断崖归 0；且预测依据文案为“按关键路径动态重算”。
        LocalDate today = LocalDate.parse("2026-11-04");
        List<Task> openTasks = List.of(
                scheduledTask(1L, "TODO", null, null, 8.0, 1L), scheduledTask(2L, "DOING", null, null, 8.0, 1L));
        List<LocalDate> weekDates = List.of(
                LocalDate.parse("2026-11-02"),
                LocalDate.parse("2026-11-03"),
                LocalDate.parse("2026-11-04"),
                LocalDate.parse("2026-11-05"),
                LocalDate.parse("2026-11-06"),
                LocalDate.parse("2026-11-07"),
                LocalDate.parse("2026-11-08"));

        var pastPredicted = new ProgressForecast(LocalDate.parse("2026-10-25"), LocalDate.parse("2026-10-25"), 0, null);
        ReportsVO.Burndown b1 = ReportCalculator.burndown(openTasks, weekDates, today, pastPredicted);
        assertNull(b1.points().get(1).predicted());
        for (int i = 2; i < b1.points().size(); i++) {
            assertEquals(2.0, b1.points().get(i).predicted());
        }

        var todayPredicted = new ProgressForecast(today, today, 0, null);
        ReportsVO.Burndown b2 = ReportCalculator.burndown(openTasks, weekDates, today, todayPredicted);
        for (int i = 2; i < b2.points().size(); i++) {
            assertEquals(2.0, b2.points().get(i).predicted());
        }

        assertEquals("按关键路径动态重算", ReportCalculator.build(data, pm).forecast().basis());
    }

    private static Task scheduledTask(
            long id, String status, String start, String due, double estHours, Long assigneeId) {
        var t = new Task();
        t.setId(id);
        t.setTaskNo((int) id);
        t.setTitle("任务" + id);
        t.setStatus(status);
        t.setAssigneeId(assigneeId);
        t.setImportance(3);
        t.setUrgency(3);
        t.setPlanDays(1);
        t.setEstHours(estHours);
        t.setPlanStart(start == null ? null : LocalDate.parse(start));
        t.setDueDate(due == null ? null : LocalDate.parse(due));
        return t;
    }

    private static ProjectMember memberWithCapacity(long userId, int capacity) {
        var m = new ProjectMember();
        m.setUserId(userId);
        m.setUsername("u" + userId);
        m.setRealName("成员" + userId);
        m.setWeeklyCapacity(capacity);
        return m;
    }
}
