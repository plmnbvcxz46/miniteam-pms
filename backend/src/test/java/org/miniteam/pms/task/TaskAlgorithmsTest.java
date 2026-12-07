package org.miniteam.pms.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.miniteam.pms.system.entity.LogRow;
import org.miniteam.pms.task.CriticalPath.Node;
import org.miniteam.pms.task.PriorityCalculator.Config;
import org.miniteam.pms.task.PriorityCalculator.Input;
import org.miniteam.pms.task.entity.Task;
import org.miniteam.pms.task.entity.TaskDependency;

class TaskAlgorithmsTest {

    // 2026-10-19 是周一
    private static final LocalDate MON = LocalDate.of(2026, 10, 19);

    @Test
    void dueDateSkipsWeekend() {
        assertEquals(MON, WorkdayCalendar.dueDate(MON, 1));
        assertEquals(LocalDate.of(2026, 10, 23), WorkdayCalendar.dueDate(MON, 5));
        // 周一开始做 6 个工作日，跳过周末到下周一
        assertEquals(LocalDate.of(2026, 10, 26), WorkdayCalendar.dueDate(MON, 6));
        // 周六开始，第 1 个工作日是下周一
        assertEquals(LocalDate.of(2026, 10, 26), WorkdayCalendar.dueDate(LocalDate.of(2026, 10, 24), 1));
    }

    @Test
    void workdayCounting() {
        assertEquals(5, WorkdayCalendar.countWorkdays(MON, LocalDate.of(2026, 10, 25)));
        assertEquals(1, WorkdayCalendar.countWorkdays(MON, MON));
        assertEquals(LocalDate.of(2026, 10, 26), WorkdayCalendar.plusWorkdays(LocalDate.of(2026, 10, 23), 1));
        assertEquals(3, WorkdayCalendar.overdueDays(MON, MON.plusDays(3), false));
        assertEquals(0, WorkdayCalendar.overdueDays(MON, MON.plusDays(3), true));
        assertEquals(0, WorkdayCalendar.overdueDays(MON, MON.minusDays(1), false));
    }

    @Test
    void workdayCalendarRemainingAndMultiYearSpan() {
        // 手算 1：2026-10-19(周一) 到 10-23(周五)，次日起剩余周二~周五共 4 个工作日
        assertEquals(4, WorkdayCalendar.remainingWorkdays(MON, LocalDate.of(2026, 10, 23)));
        // 手算 2：2026-10-23(周五) 到下周五 10-30，跳过周六日共 5 个工作日
        assertEquals(5, WorkdayCalendar.remainingWorkdays(LocalDate.of(2026, 10, 23), LocalDate.of(2026, 10, 30)));
        // 手算 3：到期当日、已逾期、周六到周日，剩余工作日均为 0
        assertEquals(0, WorkdayCalendar.remainingWorkdays(MON, MON));
        assertEquals(0, WorkdayCalendar.remainingWorkdays(MON.plusDays(1), MON));
        assertEquals(0, WorkdayCalendar.remainingWorkdays(LocalDate.of(2026, 10, 24), LocalDate.of(2026, 10, 25)));
        // 手算 4：周六到下周二 10-27，剩余周一、周二共 2 个工作日
        assertEquals(2, WorkdayCalendar.remainingWorkdays(LocalDate.of(2026, 10, 24), LocalDate.of(2026, 10, 27)));
        // 手算 5：2020-01-01(周三) ~ 2029-12-31(周一)，10 年含 3 个闰年共 3653 天 = 521*7 + 6，
        // 工作日 = 521*5 + 4（周三、四、五、一）= 2609
        assertEquals(2609, WorkdayCalendar.countWorkdays(LocalDate.of(2020, 1, 1), LocalDate.of(2029, 12, 31)));
        assertEquals(LocalDate.of(2029, 12, 31), WorkdayCalendar.plusWorkdays(LocalDate.of(2019, 12, 31), 2609));
    }

    @Test
    void criticalPathFindsLongestChain() {
        // 1(3) -> 2(2) -> 4(1) 总工期 6；3(1) -> 4 有 4 天富余
        CriticalPath.Result r = CriticalPath.compute(List.of(
                new Node(1, 3, List.of()),
                new Node(2, 2, List.of(1L)),
                new Node(3, 1, List.of()),
                new Node(4, 1, List.of(2L, 3L))));
        assertFalse(r.hasCycle());
        assertEquals(6, r.total());
        assertTrue(r.rows().get(1L).critical());
        assertTrue(r.rows().get(2L).critical());
        assertTrue(r.rows().get(4L).critical());
        assertFalse(r.rows().get(3L).critical());
        assertEquals(4, r.rows().get(3L).slack());
        assertEquals(3, r.rows().get(2L).es());
        assertEquals(5, r.rows().get(2L).lf());
    }

    @Test
    void criticalPathDiamondAndJoinNetworkWithKahn() {
        // 分叉汇合 DAG 手算：
        // 节点：1(3), 2(4, pred=[1]), 3(2, pred=[1]), 4(3, pred=[2]), 5(1, pred=[3]), 6(2, pred=[4,5])
        // Kahn 拓扑序：[1, 2, 3, 4, 5, 6]
        // 正推：1[0,3], 2[3,7], 3[3,5], 4[7,10], 5[5,6], 6[max(10,6)=10, 12]，总工期 total = 12
        // 逆推：6[10,12,TF=0], 5[9,10,TF=4], 4[7,10,TF=0], 3[7,9,TF=4], 2[3,7,TF=0], 1[0,3,TF=0]
        // 关键路径：1 -> 2 -> 4 -> 6
        CriticalPath.Result r = CriticalPath.compute(List.of(
                new Node(6, 2, List.of(4L, 5L)),
                new Node(4, 3, List.of(2L)),
                new Node(5, 1, List.of(3L)),
                new Node(2, 4, List.of(1L)),
                new Node(3, 2, List.of(1L)),
                new Node(1, 3, List.of())));
        assertFalse(r.hasCycle());
        assertEquals(12, r.total());
        assertEquals(new CriticalPath.Row(0, 3, 0, 3, 0), r.rows().get(1L));
        assertEquals(new CriticalPath.Row(3, 7, 3, 7, 0), r.rows().get(2L));
        assertEquals(new CriticalPath.Row(3, 5, 7, 9, 4), r.rows().get(3L));
        assertEquals(new CriticalPath.Row(7, 10, 7, 10, 0), r.rows().get(4L));
        assertEquals(new CriticalPath.Row(5, 6, 9, 10, 4), r.rows().get(5L));
        assertEquals(new CriticalPath.Row(10, 12, 10, 12, 0), r.rows().get(6L));
    }

    @Test
    void criticalPathIgnoresUnknownPredecessorsAndHandlesCyclesDeterministically() {
        // 忽略不存在的前驱 99
        CriticalPath.Result r = CriticalPath.compute(List.of(new Node(1, 2, List.of(99L))));
        assertFalse(r.hasCycle());
        assertEquals(2, r.total());
        assertTrue(r.rows().get(1L).critical());

        // 纯环 1(5)<->2(5)：无论输入顺序如何，都标记 hasCycle=true，环上节点不参与计算
        CriticalPath.Result c1 =
                CriticalPath.compute(List.of(new Node(1, 5, List.of(2L)), new Node(2, 5, List.of(1L))));
        CriticalPath.Result c2 =
                CriticalPath.compute(List.of(new Node(2, 5, List.of(1L)), new Node(1, 5, List.of(2L))));
        assertTrue(c1.hasCycle());
        assertTrue(c2.hasCycle());
        assertTrue(c1.rows().isEmpty());
        assertTrue(c2.rows().isEmpty());
        assertEquals(0, c1.total());
        assertEquals(0, c2.total());

        // 混合图：节点 1(4) 独立无环，2(3)<->3(5) 成环且阻塞 4(2)
        // Kahn 仅输出 [1]，2/3/4 均不写入 rows，与输入顺序无关
        CriticalPath.Result mixed = CriticalPath.compute(List.of(
                new Node(4, 2, List.of(3L)),
                new Node(3, 5, List.of(2L)),
                new Node(2, 3, List.of(3L)),
                new Node(1, 4, List.of())));
        assertTrue(mixed.hasCycle());
        assertEquals(4, mixed.total());
        assertEquals(1, mixed.rows().size());
        assertEquals(new CriticalPath.Row(0, 4, 0, 4, 0), mixed.rows().get(1L));
        assertFalse(mixed.rows().containsKey(2L));
        assertFalse(mixed.rows().containsKey(3L));
        assertFalse(mixed.rows().containsKey(4L));
    }

    @Test
    void criticalPathGuardsAgainstIntOverflowAndNegativeDuration() {
        // 两段 20 亿工期相加超过 Integer.MAX_VALUE，应抛出 ArithmeticException 而非静默溢出成负数
        assertThrows(
                ArithmeticException.class,
                () -> CriticalPath.compute(
                        List.of(new Node(1, 2_000_000_000, List.of()), new Node(2, 2_000_000_000, List.of(1L)))));
        // 负工期应被拒绝
        assertThrows(IllegalArgumentException.class, () -> CriticalPath.compute(List.of(new Node(1, -1, List.of()))));
        // 未溢出但贴近上限时正常计算
        CriticalPath.Result maxRes =
                CriticalPath.compute(List.of(new Node(1, Integer.MAX_VALUE, List.of()), new Node(2, 1, List.of())));
        assertEquals(Integer.MAX_VALUE, maxRes.total());
        assertEquals(Integer.MAX_VALUE - 1, maxRes.rows().get(2L).slack());
    }

    @Test
    void graphReachesAndTopologicalSort() {
        Map<Long, List<Long>> next = Map.of(1L, List.of(2L), 2L, List.of(3L));
        assertTrue(DependencyGraph.reaches(next, 1, 3));
        assertTrue(DependencyGraph.reaches(next, 2, 2));
        assertFalse(DependencyGraph.reaches(next, 3, 1));

        // 重复前驱去重后正确输出拓扑序
        DependencyGraph.TopoOrder ok =
                DependencyGraph.topologicalSort(List.of(1L, 2L, 3L), Map.of(2L, List.of(1L, 1L), 3L, List.of(2L)));
        assertFalse(ok.hasCycle());
        assertEquals(List.of(1L, 2L, 3L), ok.order());

        // 自环检测
        DependencyGraph.TopoOrder selfLoop =
                DependencyGraph.topologicalSort(List.of(1L, 2L), Map.of(1L, List.of(1L), 2L, List.of(1L)));
        assertTrue(selfLoop.hasCycle());
        assertTrue(selfLoop.order().isEmpty());
    }

    @Test
    void unscheduledTasksAreExcludedFromCpm() {
        // 手算：T1 未排期（planStart=null, planDays=20），T2(5天) -> T3(10天) 已排期
        // T1 不参与 CPM，不抢占总工期；CPM 总工期 = 5 + 10 = 15，T1.onCriticalPath = false
        Task t1 = new Task();
        t1.setId(1L);
        t1.setTaskNo(1);
        t1.setTitle("未排期任务");
        t1.setStatus(TaskStatus.TODO.name());
        t1.setPlanDays(20);

        Task t2 = new Task();
        t2.setId(2L);
        t2.setTaskNo(2);
        t2.setTitle("前置排期任务");
        t2.setStatus(TaskStatus.TODO.name());
        t2.setPlanStart(MON);
        t2.setPlanDays(5);
        t2.setDueDate(LocalDate.of(2026, 10, 23));

        Task t3 = new Task();
        t3.setId(3L);
        t3.setTaskNo(3);
        t3.setTitle("后续排期任务");
        t3.setStatus(TaskStatus.TODO.name());
        t3.setPlanStart(LocalDate.of(2026, 10, 26));
        t3.setPlanDays(10);
        t3.setDueDate(LocalDate.of(2026, 11, 6));

        TaskDependency d13 = new TaskDependency();
        d13.setId(1L);
        d13.setPreTaskId(1L);
        d13.setNextTaskId(3L);
        TaskDependency d23 = new TaskDependency();
        d23.setId(2L);
        d23.setPreTaskId(2L);
        d23.setNextTaskId(3L);

        ProjectTaskSnapshot snap = new ProjectTaskSnapshot(MON, List.of(t1, t2, t3), List.of(d13, d23), Map.of());
        assertEquals(15, snap.cpm.total());
        assertFalse(snap.cpm.rows().containsKey(1L));
        assertFalse(snap.onCriticalPath(1L));
        assertFalse(snap.critical.get(1L));
        assertTrue(snap.onCriticalPath(2L));
        assertTrue(snap.onCriticalPath(3L));
    }

    @Test
    void priorityScore() {
        LocalDate today = MON;
        // 任务 1：重要度 5 紧急度 5，明天截止、工期 2 天（u=1），后续 1 个、在关键路径（b=1）→ 满分
        // 任务 2：重要度 1 紧急度 1，没有截止日，没有后续 → 0
        // 任务 3 已完成不参与
        Map<Long, PriorityCalculator.Priority> r = PriorityCalculator.calculate(
                List.of(
                        new Input(1, false, 5, 5, 2, today.plusDays(1), 1, true),
                        new Input(2, false, 1, 1, 1, null, 0, false),
                        new Input(3, true, 3, 3, 1, today, 0, false)),
                today,
                Config.DEFAULT);
        assertEquals(100, r.get(1L).score());
        assertEquals("高", r.get(1L).label());
        assertEquals(0, r.get(2L).score());
        assertEquals("低", r.get(2L).label());
        assertFalse(r.containsKey(3L));
    }

    @Test
    void priorityMiddle() {
        // 重要度 3 紧急度 3 → 各 0.5；u: 工期 2 / 剩余 4 = 0.5；b = 0。
        // (0.3*0.5 + 0.3*0.5 + 0.25*0.5 + 0) / 1.0 = 0.425 → 43（四舍五入）
        Map<Long, PriorityCalculator.Priority> r = PriorityCalculator.calculate(
                List.of(new Input(1, false, 3, 3, 2, MON.plusDays(4), 0, false)), MON, Config.DEFAULT);
        assertEquals(43, r.get(1L).score());
        assertEquals("中", r.get(1L).label());
    }

    @Test
    void priorityTimeUrgencyUsesWorkdaysAcrossWeekend() {
        // 手算 1（跨周末）：today = 2026-10-23(周五)，dueDate = 2026-10-30(下周五)，planDays = 5。
        // 距截止日剩余工作日 = 下周一~周五共 5 天（自然日 7 天）；
        // u = 5 / 5 = 1.0；imp=0.5, urg=0.5, b=0；
        // S = round((0.3*0.5 + 0.3*0.5 + 0.25*1.0 + 0) * 100) = 55（中）。
        LocalDate fri = LocalDate.of(2026, 10, 23);
        Map<Long, PriorityCalculator.Priority> r1 = PriorityCalculator.calculate(
                List.of(new Input(1, false, 3, 3, 5, LocalDate.of(2026, 10, 30), 0, false)), fri, Config.DEFAULT);
        assertEquals(1.0, r1.get(1L).timeUrgency(), 1e-9);
        assertEquals(55, r1.get(1L).score());

        // 手算 2（跨两个周末）：today = 2026-10-23(周五)，dueDate = 2026-11-02(下下周一)，planDays = 3。
        // 剩余工作日 = 10-26~10-30(5 天) + 11-02(1 天) = 6 天；
        // u = 3 / 6 = 0.5；S = round((0.3*0.5 + 0.3*0.5 + 0.25*0.5) * 100) = round(42.5) = 43。
        Map<Long, PriorityCalculator.Priority> r2 = PriorityCalculator.calculate(
                List.of(new Input(1, false, 3, 3, 3, LocalDate.of(2026, 11, 2), 0, false)), fri, Config.DEFAULT);
        assertEquals(0.5, r2.get(1L).timeUrgency(), 1e-9);
        assertEquals(43, r2.get(1L).score());

        // 手算 3（周末无剩余工作日 & 到期日当天）：today = 2026-10-24(周六)，dueDate = 2026-10-25(周日)，
        // 剩余工作日 = 0 -> u = 1.0；today = 周六，dueDate = 周二 10-27，剩余工作日 = 2 -> u = 1/2 = 0.5
        Map<Long, PriorityCalculator.Priority> r3 = PriorityCalculator.calculate(
                List.of(
                        new Input(1, false, 3, 3, 1, LocalDate.of(2026, 10, 25), 0, false),
                        new Input(2, false, 3, 3, 1, LocalDate.of(2026, 10, 27), 0, false)),
                LocalDate.of(2026, 10, 24),
                Config.DEFAULT);
        assertEquals(1.0, r3.get(1L).timeUrgency(), 1e-9);
        assertEquals(0.5, r3.get(2L).timeUrgency(), 1e-9);
    }

    @Test
    void priorityZeroWeightsFallbackToEqualWeights() {
        // 手算：四项权重全为 0 时退化为等权 (0.25, 0.25, 0.25, 0.25)，不除零且不返回全 0：
        // 任务 1：imp=5(1.0), urg=1(0.0), dueDate=null(u=0.0), openSuccessors=0, critical=false(b=0.0)
        //   -> (1.0 + 0 + 0 + 0) / 4 * 100 = 25（低）
        // 任务 2：imp=5(1.0), urg=5(1.0), dueDate=MON(u=1.0), openSuccessors=1, critical=true(b=1.0)
        //   -> (1.0 + 1.0 + 1.0 + 1.0) / 4 * 100 = 100（高）
        Config zero = Config.from(Map.of(
                "priority.weight.importance", "0",
                "priority.weight.urgency", "0",
                "priority.weight.time", "0",
                "priority.weight.block", "0"));
        assertEquals(0.0, zero.importance(), 1e-9);
        Map<Long, PriorityCalculator.Priority> r = PriorityCalculator.calculate(
                List.of(new Input(1, false, 5, 1, 1, null, 0, false), new Input(2, false, 5, 5, 2, MON, 1, true)),
                MON,
                zero);
        assertEquals(25, r.get(1L).score());
        assertEquals("低", r.get(1L).label());
        assertEquals(100, r.get(2L).score());
        assertEquals("高", r.get(2L).label());

        // 负数配置在 Config.from 时回退默认；直接传入负数权重在 calculate 中截断为 0 后退化等权且不越界
        Config sanitized = Config.from(Map.of("priority.weight.importance", "-0.5", "priority.alpha", "-1"));
        assertEquals(0.3, sanitized.importance(), 1e-9);
        assertEquals(0.5, sanitized.alpha(), 1e-9);

        Map<Long, PriorityCalculator.Priority> negDirect = PriorityCalculator.calculate(
                List.of(new Input(1, false, 5, 1, 1, null, 0, false)), MON, new Config(-1, -2, 0, 0, -1));
        assertEquals(25, negDirect.get(1L).score());
    }

    @Test
    void configFallsBack() {
        Config c = Config.from(Map.of("priority.weight.time", "0.4", "priority.alpha", "abc"));
        assertEquals(0.4, c.time());
        assertEquals(0.5, c.alpha());
        assertEquals(0.3, c.importance());
    }

    private static org.miniteam.pms.task.entity.Task task(TaskStatus status, LocalDate planStart) {
        org.miniteam.pms.task.entity.Task t = new org.miniteam.pms.task.entity.Task();
        t.setStatus(status.name());
        t.setPlanStart(planStart);
        return t;
    }

    @Test
    void autoStartOnPlanStart() {
        var todo = task(TaskStatus.TODO, MON);
        // 还没到开始日、没排期、已经不是待开始的，都不动
        assertEquals(null, TaskAutoStart.decide(todo, List.of(), MON.minusDays(1)));
        assertEquals(null, TaskAutoStart.decide(task(TaskStatus.TODO, null), List.of(), MON));
        assertEquals(null, TaskAutoStart.decide(task(TaskStatus.DOING, MON), List.of(), MON));
        // 到了开始日（含已经过了的）：前置都完成了进行中，否则阻塞
        assertEquals(TaskStatus.DOING, TaskAutoStart.decide(todo, List.of(), MON));
        assertEquals(
                TaskStatus.DOING, TaskAutoStart.decide(todo, List.of(task(TaskStatus.DONE, MON)), MON.plusDays(3)));
        assertEquals(
                TaskStatus.BLOCKED,
                TaskAutoStart.decide(todo, List.of(task(TaskStatus.DONE, MON), task(TaskStatus.DOING, MON)), MON));
    }

    private static LogRow statusLog(Long userId, String action, String detail) {
        LogRow row = new LogRow();
        row.setUserId(userId);
        row.setAction(action);
        row.setDetail(detail);
        return row;
    }

    @Test
    void unblockOnlyAutoBlockedWhenAllPredsDone() {
        var blocked = task(TaskStatus.BLOCKED, MON);
        // 系统自动阻塞 + 全部前置完成 → 自动解阻为 DOING
        assertEquals(TaskStatus.DOING, TaskAutoStart.decideUnblock(blocked, List.of(task(TaskStatus.DONE, MON)), true));
        assertEquals(TaskStatus.DOING, TaskAutoStart.decideUnblock(blocked, List.of(), true));
        // 人工手动移入的阻塞，即使前置全完成也不自动解阻
        assertEquals(null, TaskAutoStart.decideUnblock(blocked, List.of(task(TaskStatus.DONE, MON)), false));
        // 仍有未完成前置时不解阻
        assertEquals(
                null,
                TaskAutoStart.decideUnblock(
                        blocked, List.of(task(TaskStatus.DONE, MON), task(TaskStatus.DOING, MON)), true));
        // 非 BLOCKED 状态不处理
        assertEquals(
                null,
                TaskAutoStart.decideUnblock(task(TaskStatus.DOING, MON), List.of(task(TaskStatus.DONE, MON)), true));
    }

    @Test
    void reblockOnlyUnstartedWhenPredReopened() {
        var unfinishedPred = List.of(task(TaskStatus.DOING, MON));
        // TODO 已到计划开始日 → 进入 BLOCKED；未到计划开始日 → 不动
        assertEquals(
                TaskStatus.BLOCKED,
                TaskAutoStart.decideReblock(task(TaskStatus.TODO, MON), unfinishedPred, MON, false));
        assertEquals(
                null, TaskAutoStart.decideReblock(task(TaskStatus.TODO, MON.plusDays(1)), unfinishedPred, MON, false));
        // DOING 但尚未实际开工（刚自动解阻或 actualStart 为空）→ 重新进入 BLOCKED
        var autoUnblockedDoing = task(TaskStatus.DOING, MON);
        autoUnblockedDoing.setActualStart(MON);
        assertEquals(TaskStatus.BLOCKED, TaskAutoStart.decideReblock(autoUnblockedDoing, unfinishedPred, MON, true));
        assertEquals(
                TaskStatus.BLOCKED,
                TaskAutoStart.decideReblock(task(TaskStatus.DOING, MON), unfinishedPred, MON, false));
        // 已经实际开工的 DOING → 不动
        var startedDoing = task(TaskStatus.DOING, MON);
        startedDoing.setActualStart(MON);
        assertEquals(null, TaskAutoStart.decideReblock(startedDoing, unfinishedPred, MON, false));
        // 已完成的 DONE 或前置全 DONE → 不动
        assertEquals(null, TaskAutoStart.decideReblock(task(TaskStatus.DONE, MON), unfinishedPred, MON, true));
        assertEquals(
                null, TaskAutoStart.decideReblock(autoUnblockedDoing, List.of(task(TaskStatus.DONE, MON)), MON, true));
    }

    @Test
    void autoBlockAndUnblockLogDetection() {
        // 最新 STATUS 是系统自动移入阻塞（忽略更早的记录和非 STATUS 记录）
        assertTrue(TaskAutoStart.isAutoBlocked(List.of(
                statusLog(1L, "UPDATE", "修改了任务"),
                statusLog(null, "STATUS", TaskAutoStart.DETAIL_AUTO_BLOCKED),
                statusLog(1L, "STATUS", "张三 把任务移到进行中"))));
        // 最新 STATUS 是人工移入阻塞 → false
        assertFalse(TaskAutoStart.isAutoBlocked(List.of(
                statusLog(1L, "STATUS", "张三 把任务移到阻塞"), statusLog(null, "STATUS", TaskAutoStart.DETAIL_AUTO_BLOCKED))));
        // 最新 STATUS 是系统自动解阻 → isUnstartedAutoDoing 为 true
        assertTrue(TaskAutoStart.isUnstartedAutoDoing(List.of(
                statusLog(null, "STATUS", TaskAutoStart.DETAIL_AUTO_UNBLOCKED),
                statusLog(null, "STATUS", TaskAutoStart.DETAIL_AUTO_BLOCKED))));
        // 人工移入进行中 → isUnstartedAutoDoing 为 false
        assertFalse(TaskAutoStart.isUnstartedAutoDoing(List.of(
                statusLog(1L, "STATUS", "张三 把任务移到进行中"),
                statusLog(null, "STATUS", TaskAutoStart.DETAIL_AUTO_UNBLOCKED))));
    }
}
