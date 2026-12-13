import { useMemo } from "react";
import { useNavigate } from "react-router-dom";
import type { ProgressPart } from "../../../components/ui/Progress";
import { useProjectPeriod } from "../../../layout/useProjectPeriod";
import { progressApi } from "../../../services/progress";
import type { Overview } from "../../../shared/types/progress";
import type { TaskDetail } from "../../../shared/types/task";
import { toForecast } from "../../../shared/utils/forecast";
import { useAccess } from "../../../stores/access/useAccess";
import { useIssue } from "../../../stores/issue/useIssue";
import { useIssueData } from "../../../stores/issue/useIssueData";
import { useTaskStore } from "../../../stores/task/taskStore";
import { formatWeekLabel } from "../utils";
import { toWeekSchedule } from "../weekSchedule";
import { useAssignSuggestions } from "./useAssignSuggestions";

/** 概览首行最多放几张进行中卡片 */
const MAX_DOING = 2;

function toParts(overview: Overview, tasks: TaskDetail[]): ProgressPart[] {
  const doing = tasks.filter((t) => t.status === "DOING").length;
  const { done, total } = overview.progress;
  return [
    { key: "done", label: "已完成", value: done, tone: "ink" },
    { key: "doing", label: "进行中", value: doing, tone: "accent" },
    { key: "todo", label: "未开始", value: Math.max(total - done - doing, 0), tone: "open" },
  ];
}

export function useOverviewPage() {
  const navigate = useNavigate();
  const { canEditTask } = useAccess();
  const period = useProjectPeriod();
  const { taskMap, openTaskForm, version } = useTaskStore();
  const assign = useAssignSuggestions(canEditTask);
  const { today } = useIssue();

  const {
    data: overview,
    error,
    missing,
  } = useIssueData(progressApi.overview, (pages) => pages.overview, version);

  const tasks = useMemo(() => Object.values(taskMap), [taskMap]);
  const urgentId = overview?.headline.targetTaskId ?? null;

  const doingTasks = useMemo(
    () =>
      tasks
        .filter((t) => t.status === "DOING" && t.id !== urgentId)
        .sort((a, b) => (a.dueDate ?? "9").localeCompare(b.dueDate ?? "9") || a.id - b.id)
        .slice(0, MAX_DOING),
    [tasks, urgentId],
  );

  const schedule = useMemo(
    () =>
      toWeekSchedule(
        tasks,
        today,
        overview?.todo.map((item) => item.task.id) ?? [],
        assign.result,
      ),
    [tasks, today, overview, assign.result],
  );

  const forecast = overview
    ? toForecast({
        plannedEnd: overview.criticalPath.plannedEnd,
        predictedEnd: overview.criticalPath.predictedEnd,
        delayDays: overview.headline.delayDays,
      })
    : null;

  const canAssign = canEditTask && !assign.isPast;

  return {
    missing,
    error,
    overview,
    today,
    weekLabel: formatWeekLabel(today, period),
    urgentTask: urgentId === null ? null : (taskMap[urgentId] ?? null),
    blocked: overview?.headline.blockedTasks ?? [],
    doingTasks,
    parts: overview ? toParts(overview, tasks) : [],
    schedule,
    forecast,
    applying: assign.applying,
    onApplyAll: canAssign ? (items: { taskId: number; userId: number }[]) => void assign.apply(items) : undefined,
    onCreateTask: canEditTask ? () => openTaskForm() : undefined,
    openTask: (taskId: number) => navigate(`/board/task?id=${taskId}`),
  };
}
