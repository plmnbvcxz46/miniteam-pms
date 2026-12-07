import { useMemo } from "react";
import { useNavigate } from "react-router-dom";
import { useProjectPeriod } from "../../../layout/useProjectPeriod";
import { progressApi } from "../../../services/progress";
import { toForecast } from "../../../shared/utils/forecast";
import { useAccess } from "../../../stores/access/useAccess";
import { useIssue } from "../../../stores/issue/useIssue";
import { useIssueData } from "../../../stores/issue/useIssueData";
import { useTaskStore } from "../../../stores/task/taskStore";
import {
  formatKicker,
  getDayProgress,
  toTaskTimeline,
  toTodoRows,
} from "../utils";
import { useAssignSuggestions } from "./useAssignSuggestions";

export function useOverviewPage() {
  const navigate = useNavigate();
  const { canEditTask } = useAccess();
  const period = useProjectPeriod();
  const { taskMap, openTaskForm, version } = useTaskStore();
  const assign = useAssignSuggestions();
  const { today } = useIssue();

  const {
    data: overview,
    error,
    missing,
  } = useIssueData(progressApi.overview, (pages) => pages.overview, version);

  const timeline = useMemo(
    () => toTaskTimeline(Object.values(taskMap), today),
    [taskMap, today],
  );

  const todos = useMemo(
    () => (overview ? toTodoRows(overview.todo, taskMap) : []),
    [overview, taskMap],
  );

  const forecast = overview
    ? toForecast({
        plannedEnd: overview.criticalPath.plannedEnd,
        predictedEnd: overview.criticalPath.predictedEnd,
        delayDays: overview.headline.delayDays,
      })
    : null;

  return {
    missing,
    error,
    overview,
    timeline,
    todos,
    assign,
    canAssign: canEditTask && !assign.isPast,
    forecast,
    dayProgress: getDayProgress(),
    kicker: overview ? formatKicker(overview.stats, today, period) : "",
    onCreateTask: canEditTask ? () => openTaskForm() : undefined,
    openTask: (taskId: number) => navigate(`/board/task?id=${taskId}`),
    openBoard: () => navigate("/board"),
  };
}
