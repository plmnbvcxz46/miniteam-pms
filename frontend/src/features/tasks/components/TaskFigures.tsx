import {
  MetricStrip,
  type MetricStripItem,
} from "../../../components/patterns/MetricStrip";
import type { TaskDetail } from "../../../shared/types/task";
import { formatDayLabel } from "../../../shared/utils/date";

interface TaskFiguresProps {
  task: TaskDetail;
}

export default function TaskFigures({ task }: TaskFiguresProps) {
  const waitingCount = task.successors.filter(
    (dep) => dep.status !== "DONE",
  ).length;

  const items: MetricStripItem[] = [
    {
      key: "estimate",
      label: "计划工期",
      value: task.planDays,
      unit: "工作日",
    },
    {
      key: "spent",
      label: "已用",
      value: task.usedDays,
      unit: "工作日",
    },
    {
      key: "deadline",
      label: "截止",
      value: task.dueDate ? formatDayLabel(task.dueDate) : "—",
      tone: task.overdueDays > 0 ? "alert" : "default",
    },
    {
      key: "waiting",
      label: "等它的任务",
      value: waitingCount,
      unit: "项",
    },
  ];

  return <MetricStrip items={items} />;
}
