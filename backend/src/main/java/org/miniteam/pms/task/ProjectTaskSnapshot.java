package org.miniteam.pms.task;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.miniteam.pms.task.entity.Task;
import org.miniteam.pms.task.entity.TaskDependency;

/**
 * 一个项目在某一天的全部任务和依赖，以及据此算出的关键路径、优先级。
 * 不读数据库：实时数据和往期快照里存下来的数据都交给它算，所以任务、进度、报表各处的数字出自同一份代码。
 */
public final class ProjectTaskSnapshot {

    /** 这份数据对应的“今天” */
    public final LocalDate today;

    public final List<Task> tasks;
    public final Map<Long, Task> byId = new HashMap<>();
    public final List<TaskDependency> deps;
    public final Map<Long, List<Long>> preds = new HashMap<>();
    public final Map<Long, List<Long>> succs = new HashMap<>();
    /** 仅已排期任务参与的关键路径（CPM），已完成的已排期任务也在里面 */
    public final CriticalPath.Result cpm;
    /** 任务卡上的关键路径标记：在关键路径上且还没完成 */
    public final Map<Long, Boolean> critical = new HashMap<>();

    public final Map<Long, PriorityCalculator.Priority> priority;

    public ProjectTaskSnapshot(
            LocalDate today, List<Task> tasks, List<TaskDependency> deps, Map<String, String> configs) {
        this.today = today;
        this.tasks = tasks == null ? List.of() : tasks;
        this.deps = deps == null ? List.of() : deps;
        this.tasks.forEach(t -> byId.put(t.getId(), t));

        Map<Long, Set<Long>> predSets = new HashMap<>();
        Map<Long, Set<Long>> succSets = new HashMap<>();
        for (TaskDependency d : this.deps) {
            if (byId.containsKey(d.getPreTaskId()) && byId.containsKey(d.getNextTaskId())) {
                predSets.computeIfAbsent(d.getNextTaskId(), k -> new LinkedHashSet<>())
                        .add(d.getPreTaskId());
                succSets.computeIfAbsent(d.getPreTaskId(), k -> new LinkedHashSet<>())
                        .add(d.getNextTaskId());
            }
        }
        predSets.forEach((id, set) -> preds.put(id, List.copyOf(set)));
        succSets.forEach((id, set) -> succs.put(id, List.copyOf(set)));

        // 只有已排期的任务进入 CPM，未排期任务不进入网络
        this.cpm = CriticalPath.compute(this.tasks.stream()
                .filter(ProjectTaskSnapshot::isScheduled)
                .map(t -> new CriticalPath.Node(t.getId(), t.getPlanDays(), preds.getOrDefault(t.getId(), List.of())))
                .toList());
        this.tasks.forEach(t -> critical.put(t.getId(), !isDone(t) && onCriticalPath(t.getId())));
        this.priority = PriorityCalculator.calculate(
                this.tasks.stream()
                        .map(t -> new PriorityCalculator.Input(
                                t.getId(),
                                isDone(t),
                                t.getImportance() == null ? 3 : t.getImportance(),
                                t.getUrgency() == null ? 3 : t.getUrgency(),
                                remainingWorkdays(t),
                                t.getDueDate(),
                                (int) succs.getOrDefault(t.getId(), List.of()).stream()
                                        .map(byId::get)
                                        .filter(s -> s != null && !isDone(s))
                                        .count(),
                                critical.getOrDefault(t.getId(), false)))
                        .toList(),
                today,
                PriorityCalculator.Config.from(configs));
    }

    /** 是否已排期（有计划开始日且计划工期有效） */
    public static boolean isScheduled(Task t) {
        return t != null && t.getPlanStart() != null && t.getPlanDays() != null && t.getPlanDays() > 0;
    }

    /** 任务剩余工期（工作日）：已完成为 0；进行中/阻塞按进度折算且至少 1 天；未开始取 planDays */
    public static int remainingWorkdays(Task t) {
        int planDays = t.getPlanDays() == null || t.getPlanDays() <= 0 ? 1 : t.getPlanDays();
        if (isDone(t)) {
            return 0;
        }
        if (TaskStatus.DOING.name().equals(t.getStatus())
                || TaskStatus.BLOCKED.name().equals(t.getStatus())) {
            int progress = t.getProgress() == null ? 0 : Math.min(100, Math.max(0, t.getProgress()));
            long rem = ((long) planDays * (100 - progress) + 99) / 100;
            return (int) Math.max(1L, rem);
        }
        return planDays;
    }

    /** 总时差为 0，不看有没有完成（甘特图、关键路径面板用） */
    public boolean onCriticalPath(Long taskId) {
        CriticalPath.Row row = cpm.rows().get(taskId);
        return row != null && row.critical();
    }

    public PriorityCalculator.Priority priorityOf(Long taskId) {
        return priority.getOrDefault(taskId, PriorityCalculator.Priority.NONE);
    }

    /** 有“编辑任务”权限的看全部，其他人看自己负责的和关键路径上的 */
    public boolean visibleTo(boolean canEditTask, Long userId, Task task) {
        return canEditTask
                || Boolean.TRUE.equals(critical.get(task.getId()))
                || Objects.equals(userId, task.getAssigneeId());
    }

    public List<Task> visibleTasks(boolean canEditTask, Long userId) {
        return tasks.stream().filter(t -> visibleTo(canEditTask, userId, t)).toList();
    }

    public static boolean isDone(Task t) {
        return TaskStatus.DONE.name().equals(t.getStatus());
    }

    public int overdueDays(Task t) {
        return WorkdayCalendar.overdueDays(t.getDueDate(), today, isDone(t));
    }
}
