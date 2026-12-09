package org.miniteam.pms.progress;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.miniteam.pms.task.DependencyGraph;
import org.miniteam.pms.task.ProjectTaskSnapshot;
import org.miniteam.pms.task.TaskStatus;
import org.miniteam.pms.task.WorkdayCalendar;
import org.miniteam.pms.task.entity.Task;

/**
 * 按关键路径动态重算的进度预测（开题报告式 3.7–3.9）：
 * 以“今天”为基准按拓扑序对已排期任务重新正推：
 * 已完成任务按 actualEnd（缺失时用 dueDate）结束、剩余工期为 0；
 * 进行中任务剩余工期 = max(1, ceil(planDays × (100 - progress) / 100))，从今天起算；
 * 未开始/阻塞任务开始日不早于今天、计划开始日、前置预测完成日的下一个工作日，按剩余工期向后推进。
 * 预测完工日取全部已排期任务预测完成日最大值；计划完工日取其 dueDate 最大值（无排期任务时取项目计划结束日）；
 * 延期天数为两者自然日差（不为负）；cause 为预测关键链上预测完成日比自身 dueDate 晚得最多的任务。
 */
public record ProgressForecast(
        LocalDate plannedEnd, LocalDate predictedEnd, int delayDays, Task cause, List<Long> criticalChain) {

    public ProgressForecast(LocalDate plannedEnd, LocalDate predictedEnd, int delayDays, Task cause) {
        this(plannedEnd, predictedEnd, delayDays, cause, List.of());
    }

    public static ProgressForecast of(ProjectTaskSnapshot snap, LocalDate projectPlanEnd) {
        List<Task> scheduled =
                snap.tasks.stream().filter(ProjectTaskSnapshot::isScheduled).toList();
        if (scheduled.isEmpty()) {
            return new ProgressForecast(projectPlanEnd, projectPlanEnd, 0, null, List.of());
        }

        LocalDate plannedEnd = scheduled.stream()
                .map(Task::getDueDate)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(projectPlanEnd);

        List<Long> scheduledIds = scheduled.stream().map(Task::getId).toList();
        DependencyGraph.TopoOrder topo = DependencyGraph.topologicalSort(scheduledIds, snap.preds);
        List<Long> order = topo.order();
        if (order.isEmpty()) {
            return new ProgressForecast(plannedEnd, plannedEnd, 0, null, List.of());
        }
        Set<Long> acyclic = new HashSet<>(order);

        LocalDate today = snap.today;
        Map<Long, LocalDate> predFinish = new HashMap<>(order.size());
        Map<Long, List<Long>> drivingPreds = new HashMap<>(order.size());

        for (long id : order) {
            Task t = snap.byId.get(id);
            if (ProjectTaskSnapshot.isDone(t)) {
                LocalDate finish = t.getActualEnd() != null
                        ? t.getActualEnd()
                        : (t.getDueDate() != null
                                ? t.getDueDate()
                                : WorkdayCalendar.dueDate(t.getPlanStart(), t.getPlanDays()));
                predFinish.put(id, finish);
                drivingPreds.put(id, List.of());
            } else if (TaskStatus.DOING.name().equals(t.getStatus())) {
                int rem = ProjectTaskSnapshot.remainingWorkdays(t);
                LocalDate finish = WorkdayCalendar.dueDate(today, rem);
                predFinish.put(id, finish);
                drivingPreds.put(id, List.of());
            } else {
                int rem = ProjectTaskSnapshot.remainingWorkdays(t);
                LocalDate baseStart = today.isAfter(t.getPlanStart()) ? today : t.getPlanStart();
                LocalDate earliest = baseStart;
                List<Long> scheduledPreds = new ArrayList<>();
                for (long p : snap.preds.getOrDefault(id, List.of())) {
                    if (!acyclic.contains(p)) {
                        continue;
                    }
                    scheduledPreds.add(p);
                    LocalDate nextWorkday = WorkdayCalendar.plusWorkdays(predFinish.get(p), 1);
                    if (nextWorkday.isAfter(earliest)) {
                        earliest = nextWorkday;
                    }
                }
                LocalDate baseEffective = WorkdayCalendar.dueDate(baseStart, 1);
                LocalDate effectiveStart = WorkdayCalendar.dueDate(earliest, 1);
                LocalDate finish = WorkdayCalendar.dueDate(earliest, rem);
                predFinish.put(id, finish);

                List<Long> drivers = new ArrayList<>();
                for (long p : scheduledPreds) {
                    LocalDate predNext = WorkdayCalendar.plusWorkdays(predFinish.get(p), 1);
                    if (predNext.equals(effectiveStart)
                            && (!ProjectTaskSnapshot.isDone(snap.byId.get(p)) || predNext.isAfter(baseEffective))) {
                        drivers.add(p);
                    }
                }
                drivingPreds.put(id, drivers);
            }
        }

        LocalDate predictedEnd =
                predFinish.values().stream().max(Comparator.naturalOrder()).orElse(projectPlanEnd);
        int delayDays = (plannedEnd == null || predictedEnd == null)
                ? 0
                : (int) Math.max(0L, Math.min(Integer.MAX_VALUE, ChronoUnit.DAYS.between(plannedEnd, predictedEnd)));

        Set<Long> chainSet = new HashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        for (long id : order) {
            if (predFinish.get(id).equals(predictedEnd) && chainSet.add(id)) {
                stack.push(id);
            }
        }
        while (!stack.isEmpty()) {
            long cur = stack.pop();
            for (long p : drivingPreds.getOrDefault(cur, List.of())) {
                if (chainSet.add(p)) {
                    stack.push(p);
                }
            }
        }
        List<Long> criticalChain = order.stream().filter(chainSet::contains).toList();

        Task cause = null;
        if (delayDays > 0) {
            cause = criticalChain.stream()
                    .map(snap.byId::get)
                    .filter(t ->
                            t.getDueDate() != null && predFinish.get(t.getId()).isAfter(t.getDueDate()))
                    .min(Comparator.comparingLong(
                                    (Task t) -> -ChronoUnit.DAYS.between(t.getDueDate(), predFinish.get(t.getId())))
                            .thenComparing(ProjectTaskSnapshot::isDone)
                            .thenComparing(Task::getTaskNo, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(Task::getId))
                    .orElse(null);
        }
        return new ProgressForecast(plannedEnd, predictedEnd, delayDays, cause, criticalChain);
    }
}
