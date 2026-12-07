package org.miniteam.pms;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.miniteam.pms.progress.ProgressCalculator;
import org.miniteam.pms.progress.ProjectData;
import org.miniteam.pms.progress.Viewer;
import org.miniteam.pms.project.entity.ProjectMember;
import org.miniteam.pms.report.AssignSuggester;
import org.miniteam.pms.task.ProjectTaskSnapshot;
import org.miniteam.pms.task.entity.Task;
import org.miniteam.pms.task.entity.TaskDependency;

/**
 * 三个算法在需求规模（单项目 500 个任务、20 名成员）及更大规模下的耗时，需求指标是算法接口 ≤ 1 秒。
 * 只测纯计算，不含数据库和网络；结果写到 target/algorithm-performance.csv 供报告使用。
 */
public class AlgorithmPerformanceTest {

    static final LocalDate TODAY = LocalDate.parse("2026-11-18");
    static final String[] SKILLS = {"前端", "后端", "数据库", "测试", "设计", "部署"};
    static final int RUNS = 31;

    /** 生成一个随机项目：任务按编号排成有向无环图，每个任务最多依赖 3 个编号更小的任务，约三成已完成、一成未分配。 */
    static ProjectData project(int taskCount, int memberCount, long seed) {
        Random rnd = new Random(seed);
        List<Task> tasks = new ArrayList<>();
        List<TaskDependency> deps = new ArrayList<>();
        long depId = 1;
        for (int i = 1; i <= taskCount; i++) {
            Task t = new Task();
            t.setId((long) i);
            t.setTaskNo(i);
            t.setTitle("任务" + i);
            double r = rnd.nextDouble();
            t.setStatus(r < 0.3 ? "DONE" : r < 0.6 ? "DOING" : "TODO");
            long assignee = 1 + rnd.nextInt(memberCount);
            t.setAssigneeId(rnd.nextDouble() < 0.1 ? null : assignee);
            t.setImportance(1 + rnd.nextInt(5));
            t.setUrgency(1 + rnd.nextInt(5));
            int days = 1 + rnd.nextInt(8);
            t.setPlanDays(days);
            t.setEstHours(days * 8.0);
            LocalDate start = TODAY.minusDays(30).plusDays(rnd.nextInt(60));
            t.setPlanStart(start);
            t.setDueDate(start.plusDays(days + 2));
            if ("DONE".equals(t.getStatus())) {
                t.setActualStart(start);
                t.setActualEnd(start.plusDays(days));
            }
            tasks.add(t);
            int preCount = i == 1 ? 0 : rnd.nextInt(Math.min(3, i - 1) + 1);
            for (int k = 0; k < preCount; k++) {
                long pre = 1 + rnd.nextInt(i - 1);
                TaskDependency d = new TaskDependency();
                d.setId(depId++);
                d.setPreTaskId(pre);
                d.setNextTaskId((long) i);
                deps.add(d);
            }
        }
        List<ProjectMember> members = new ArrayList<>();
        for (int j = 1; j <= memberCount; j++) {
            ProjectMember m = new ProjectMember();
            m.setUserId((long) j);
            m.setUsername("u" + j);
            m.setRealName("成员" + j);
            m.setWeeklyCapacity(40);
            m.setCanEditTask(j == 1);
            members.add(m);
        }
        ProjectTaskSnapshot snap = new ProjectTaskSnapshot(TODAY, tasks, deps, Map.of());
        return new ProjectData(TODAY.minusDays(30), TODAY.plusDays(60), snap, members);
    }

    /** 先预热 30 次，再测 RUNS 次，返回中位数（毫秒）。 */
    static double medianMillis(Supplier<?> work) {
        for (int i = 0; i < 30; i++) {
            work.get();
        }
        double[] samples = new double[RUNS];
        for (int i = 0; i < RUNS; i++) {
            long t0 = System.nanoTime();
            work.get();
            samples[i] = (System.nanoTime() - t0) / 1e6;
        }
        Arrays.sort(samples);
        return samples[RUNS / 2];
    }

    @Test
    void algorithmsStayWithinOneSecond() throws IOException {
        Viewer pm = new Viewer(1L, true);
        StringBuilder csv = new StringBuilder("任务数,依赖数,成员数,快照构建(CPM+优先级)ms,关键路径面板ms,甘特图ms,概览ms,分配建议ms\n");
        for (int n : new int[] {100, 500, 1000, 2000, 5000}) {
            int members = 20;
            ProjectData d = project(n, members, 42L + n);
            double snapMs = medianMillis(() -> new ProjectTaskSnapshot(TODAY, d.snap().tasks, d.snap().deps, Map.of()));
            double cpMs = medianMillis(() -> ProgressCalculator.criticalPath(d, pm));
            double ganttMs =
                    medianMillis(() -> ProgressCalculator.gantt(d, pm, TODAY.minusDays(30), TODAY.plusDays(60)));
            double overviewMs = medianMillis(() -> ProgressCalculator.overview(d, pm, 5));
            List<AssignSuggester.Item> unassigned = d.snap().tasks.stream()
                    .filter(t -> t.getAssigneeId() == null)
                    .map(t -> new AssignSuggester.Item(
                            t.getId(),
                            t.getTaskNo(),
                            t.getTitle(),
                            "",
                            List.of(SKILLS[(int) (t.getId() % SKILLS.length)]),
                            t.getEstHours()))
                    .toList();
            List<AssignSuggester.Member> pool = new ArrayList<>();
            for (int j = 1; j <= members; j++) {
                pool.add(new AssignSuggester.Member(
                        (long) j,
                        "成员" + j,
                        List.of(SKILLS[j % SKILLS.length], SKILLS[(j + 2) % SKILLS.length]),
                        j * 4.0));
            }
            double assignMs = medianMillis(() -> AssignSuggester.suggest(unassigned, pool));
            csv.append(String.format(
                    "%d,%d,%d,%.2f,%.2f,%.2f,%.2f,%.2f%n",
                    n, d.snap().deps.size(), members, snapMs, cpMs, ganttMs, overviewMs, assignMs));
            if (n == 500) {
                assertTrue(
                        snapMs < 1000 && cpMs < 1000 && ganttMs < 1000 && overviewMs < 1000 && assignMs < 1000,
                        "500 个任务时算法耗时超过 1 秒");
            }
        }
        Path out = Path.of("target", "algorithm-performance.csv");
        Files.createDirectories(out.getParent());
        Files.writeString(out, csv.toString());
        System.out.print(csv);
    }
}
