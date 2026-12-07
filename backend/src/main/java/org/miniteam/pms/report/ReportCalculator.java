package org.miniteam.pms.report;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.miniteam.pms.progress.ProgressForecast;
import org.miniteam.pms.progress.ProjectData;
import org.miniteam.pms.progress.Viewer;
import org.miniteam.pms.project.IssueCalendar;
import org.miniteam.pms.project.entity.ProjectMember;
import org.miniteam.pms.report.dto.ReportsVO;
import org.miniteam.pms.report.dto.WorkloadVO;
import org.miniteam.pms.task.ProjectTaskSnapshot;
import org.miniteam.pms.task.WorkdayCalendar;
import org.miniteam.pms.task.dto.TaskRefVO;
import org.miniteam.pms.task.entity.Task;
import org.miniteam.pms.user.dto.UserBriefVO;

/**
 * 统计报表的计算：概况、燃尽图、每周完成、工期偏差、预测完工、成员负载。纯函数，实时接口和往期快照共用。
 * 数量只算看得见的任务；预测完工是整个项目的。口径和前端原来的 pages/reports/derive.ts 一致。
 */
public final class ReportCalculator {

    static final String UNIT = "项";
    static final String FORECAST_BASIS = "按关键路径动态重算";

    private ReportCalculator() {}

    public static ReportsVO build(ProjectData d, Viewer v) {
        ProjectTaskSnapshot snap = d.snap();
        List<Task> scope = snap.visibleTasks(v.canEditTask(), v.userId());
        ProgressForecast forecast = ProgressForecast.of(snap, d.planEnd());
        ReportsVO.Summary summary = summary(d, scope);
        return new ReportsVO(
                summary,
                burndownAll(d, scope, forecast),
                burndownWeek(d, scope, forecast),
                weeklyCompleted(d, scope),
                durationDeviation(scope),
                forecast(summary, forecast),
                workload(snap, d.members()));
    }

    // ---------- 概况 ----------

    public static ReportsVO.Summary summary(ProjectData d, List<Task> scope) {
        LocalDate today = d.today();
        int totalWeeks = IssueCalendar.totalWeeks(d.startDate(), d.planEnd());
        int week = IssueCalendar.currentWeek(d.startDate(), today);
        List<Task> done = scope.stream().filter(ProjectTaskSnapshot::isDone).toList();
        long onTime = done.stream()
                .filter(t -> t.getActualEnd() != null
                        && t.getDueDate() != null
                        && !t.getActualEnd().isAfter(t.getDueDate()))
                .count();
        return new ReportsVO.Summary(
                // 项目尚未开始记第 0 周；超期后保留实际周次，不再归 0
                today.isBefore(d.startDate()) ? 0 : week,
                totalWeeks,
                scope.size(),
                done.size(),
                scope.size() - done.size(),
                scope.isEmpty() ? 0 : (double) done.size() / scope.size(),
                done.isEmpty() ? 0 : (double) onTime / done.size(),
                done.isEmpty() ? 0 : 1 - (double) onTime / done.size());
    }

    // ---------- 燃尽图 ----------

    /** 某天结束时还没完成的任务数 */
    private static int remainingOn(List<Task> tasks, LocalDate date) {
        return (int) tasks.stream()
                .filter(t -> !(t.getActualEnd() != null && !t.getActualEnd().isAfter(date)))
                .count();
    }

    /** 计划上某天结束时还剩几项：截止日在这天之后的任务数 */
    private static int plannedOn(List<Task> tasks, LocalDate date) {
        return (int) tasks.stream()
                .filter(t -> t.getDueDate() == null || t.getDueDate().isAfter(date))
                .count();
    }

    private static double round1(double n) {
        return Math.round(n * 10) / 10.0;
    }

    private static double round2(double n) {
        return Math.round(n * 100) / 100.0;
    }

    static ReportsVO.Burndown burndown(
            List<Task> tasks, List<LocalDate> dates, LocalDate today, ProgressForecast forecast) {
        int remainingToday = remainingOn(tasks, today);
        long daysToFinish =
                forecast.predictedEnd() == null ? 0 : ChronoUnit.DAYS.between(today, forecast.predictedEnd());
        TreeSet<LocalDate> all = new TreeSet<>(dates);
        all.add(today);
        List<ReportsVO.BurndownPoint> points = new ArrayList<>();
        for (LocalDate date : all) {
            Double actual = date.isAfter(today) ? null : (double) remainingOn(tasks, date);
            Double predicted;
            if (date.isBefore(today)) {
                predicted = null;
            } else if (daysToFinish <= 0) {
                // 预测完工日不晚于今天但仍有剩余任务时，不按 1 天断崖归 0，保持当前剩余量
                predicted = (double) remainingToday;
            } else {
                predicted = round1(Math.max(
                        0,
                        remainingToday
                                * (1 - Math.min(1, (double) ChronoUnit.DAYS.between(today, date) / daysToFinish))));
            }
            points.add(new ReportsVO.BurndownPoint(date, plannedOn(tasks, date), actual, predicted));
        }
        return new ReportsVO.Burndown(UNIT, today, points, forecast.plannedEnd(), forecast.predictedEnd());
    }

    /** 从项目开始日起每 7 天一个点，直到预测完成日，再加上计划、预测完成日 */
    private static ReportsVO.Burndown burndownAll(ProjectData d, List<Task> scope, ProgressForecast forecast) {
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate date = d.startDate(); !date.isAfter(forecast.predictedEnd()); date = date.plusDays(7)) {
            dates.add(date);
        }
        dates.add(forecast.plannedEnd());
        dates.add(forecast.predictedEnd());
        return burndown(scope, dates, d.today(), forecast);
    }

    /** 今天所在这一周，周一到周日 */
    private static ReportsVO.Burndown burndownWeek(ProjectData d, List<Task> scope, ProgressForecast forecast) {
        LocalDate monday = d.today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<LocalDate> dates = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            dates.add(monday.plusDays(i));
        }
        return burndown(scope, dates, d.today(), forecast);
    }

    // ---------- 每周完成、工期偏差、预测 ----------

    /** 项目计划的每一周完成了几个任务，周从项目开始日起算 */
    static List<ReportsVO.WeeklyCompleted> weeklyCompleted(ProjectData d, List<Task> scope) {
        int weeks = IssueCalendar.totalWeeks(d.startDate(), d.planEnd());
        LocalDate today = d.today();
        List<ReportsVO.WeeklyCompleted> list = new ArrayList<>();
        for (int i = 0; i < weeks; i++) {
            LocalDate start = d.startDate().plusDays(7L * i);
            LocalDate end = start.plusDays(6);
            int count = (int) scope.stream()
                    .filter(ProjectTaskSnapshot::isDone)
                    .filter(t -> t.getActualEnd() != null
                            && !t.getActualEnd().isBefore(start)
                            && !t.getActualEnd().isAfter(end))
                    .count();
            list.add(new ReportsVO.WeeklyCompleted(start, count, !today.isBefore(start) && !today.isAfter(end)));
        }
        return list;
    }

    /** 最近完成的 5 个任务，实际天数按日历天（含首尾）算，和计划天数的差为正表示超期 */
    static List<ReportsVO.DurationDeviation> durationDeviation(List<Task> scope) {
        return scope.stream()
                .filter(ProjectTaskSnapshot::isDone)
                .filter(t -> t.getActualStart() != null && t.getActualEnd() != null)
                .sorted(Comparator.comparing(Task::getActualEnd).reversed().thenComparing(Task::getTaskNo))
                .limit(5)
                .map(t -> {
                    // 计划工期按工作日计，实际工期同样只数工作日，否则跨周末的任务会被误报拖期
                    int actual = Math.max(1, WorkdayCalendar.countWorkdays(t.getActualStart(), t.getActualEnd()));
                    return new ReportsVO.DurationDeviation(
                            TaskRefVO.of(t), t.getTitle(), t.getPlanDays(), actual, actual - t.getPlanDays());
                })
                .toList();
    }

    static ReportsVO.Forecast forecast(ReportsVO.Summary summary, ProgressForecast f) {
        return new ReportsVO.Forecast(
                f.plannedEnd(),
                f.predictedEnd(),
                f.delayDays(),
                summary.remaining(),
                f.delayDays() > 0,
                FORECAST_BASIS);
    }

    public static ReportsVO.Forecast forecastOf(ProjectData d, Viewer v) {
        ProjectTaskSnapshot snap = d.snap();
        return forecast(
                summary(d, snap.visibleTasks(v.canEditTask(), v.userId())), ProgressForecast.of(snap, d.planEnd()));
    }

    // ---------- 成员负载 ----------

    /**
     * 成员负载计算：
     * - loadHours 为成员名下全部未完成任务的预估工时之和；
     * - weeklyHours 仅统计计划区间与本周（周一至周日）有交集的未完成任务，按交集工作日占计划总工作日的比例折算；
     *   未排期任务（缺少 planStart 或 dueDate）因无法定位周区间，按全部预估工时计入本周以避免漏算；
     * - overCapacity 与前端一致，按本周工时 > 周容量判定；方差为各成员 loadHours 的总体方差，保留两位小数。
     */
    public static WorkloadVO workload(ProjectTaskSnapshot snap, List<ProjectMember> members) {
        return workload(snap.tasks, snap.today, members);
    }

    public static WorkloadVO workload(List<Task> tasks, LocalDate today, List<ProjectMember> members) {
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate sunday = monday.plusDays(6);
        Map<Long, double[]> byUser = new HashMap<>();
        for (Task t : tasks) {
            if (ProjectTaskSnapshot.isDone(t) || t.getAssigneeId() == null) {
                continue;
            }
            double est = t.getEstHours() == null ? 0 : t.getEstHours();
            double[] row = byUser.computeIfAbsent(t.getAssigneeId(), k -> new double[3]);
            row[0] += est;
            row[1] += weeklyTaskHours(t, est, monday, sunday);
            row[2] += 1;
        }
        List<WorkloadVO.Member> list = members.stream()
                .map(m -> {
                    double[] row = byUser.getOrDefault(m.getUserId(), new double[3]);
                    double loadHours = round2(row[0]);
                    double weeklyHours = round2(row[1]);
                    int capacity = m.getWeeklyCapacity() == null ? 0 : m.getWeeklyCapacity();
                    return new WorkloadVO.Member(
                            new UserBriefVO(m.getUserId(), m.getUsername(), m.getRealName()),
                            loadHours,
                            weeklyHours,
                            capacity,
                            (int) row[2],
                            weeklyHours > capacity,
                            m.getSkillTags() == null ? List.of() : m.getSkillTags());
                })
                .toList();
        double mean = list.stream()
                .mapToDouble(WorkloadVO.Member::loadHours)
                .average()
                .orElse(0);
        double variance = list.stream()
                .mapToDouble(m -> Math.pow(m.loadHours() - mean, 2))
                .average()
                .orElse(0);
        return new WorkloadVO(list, round2(variance));
    }

    /**
     * 折算单个未完成任务的本周工时：
     * 未排期任务（planStart 或 dueDate 缺失）按全部预估工时计入；
     * 已排期任务求 [planStart, dueDate] 与 [monday, sunday] 的交集，按交集工作日占计划区间总工作日比例折算。
     */
    static double weeklyTaskHours(Task t, double est, LocalDate monday, LocalDate sunday) {
        if (est <= 0) {
            return 0;
        }
        LocalDate start = t.getPlanStart();
        LocalDate end = t.getDueDate();
        // 未排期（缺少起止日期）无法定位归属周，按全部工时计入本周
        if (start == null || end == null) {
            return est;
        }
        if (end.isBefore(start)) {
            return 0;
        }
        LocalDate overlapStart = start.isAfter(monday) ? start : monday;
        LocalDate overlapEnd = end.isBefore(sunday) ? end : sunday;
        if (overlapEnd.isBefore(overlapStart)) {
            return 0;
        }
        long totalWorkdays = workdaysBetween(start, end);
        if (totalWorkdays > 0) {
            long overlapWorkdays = workdaysBetween(overlapStart, overlapEnd);
            return est * overlapWorkdays / totalWorkdays;
        }
        // 计划区间全部落在周末且与本周有交集时，退化按自然日比例折算
        long totalDays = ChronoUnit.DAYS.between(start, end) + 1;
        long overlapDays = ChronoUnit.DAYS.between(overlapStart, overlapEnd) + 1;
        return est * overlapDays / totalDays;
    }

    /** O(1) 计算闭区间 [start, end] 内的工作日数（周六日不计，与 WorkdayCalendar 口径一致）。 */
    private static long workdaysBetween(LocalDate start, LocalDate end) {
        long totalDays = ChronoUnit.DAYS.between(start, end) + 1;
        if (totalDays <= 0) {
            return 0;
        }
        long fullWeeks = totalDays / 7;
        long workdays = fullWeeks * 5;
        for (LocalDate d = start.plusDays(fullWeeks * 7); !d.isAfter(end); d = d.plusDays(1)) {
            if (WorkdayCalendar.isWorkday(d)) {
                workdays++;
            }
        }
        return workdays;
    }
}
