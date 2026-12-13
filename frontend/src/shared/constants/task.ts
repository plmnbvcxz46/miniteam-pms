import type { TaskStatus } from "../types/global";

/** 任务状态的先后顺序，看板列和状态按钮都按它排 */
export const taskStatusOrder: TaskStatus[] = ["TODO", "DOING", "BLOCKED", "DONE"];

/** 任务状态中文名 */
export const taskStatusLabel: Record<TaskStatus, string> = {
  TODO: "待开始",
  DOING: "进行中",
  BLOCKED: "阻塞",
  DONE: "已完成",
};

/** 任务状态对应的 .key 色块 class */
export const taskStatusKey: Record<TaskStatus, string> = {
  TODO: "",
  DOING: "on",
  BLOCKED: "stuck",
  DONE: "done",
};

/** 任务的显示状态：逾期优先于原状态，对应组件色 --comp-status-* */
export type TaskTone = "late" | "doing" | "todo" | "wait" | "done";

export function getTaskTone(task: { status: TaskStatus; overdueDays: number }): TaskTone {
  if (task.status === "DONE") return "done";
  if (task.overdueDays > 0) return "late";
  if (task.status === "BLOCKED") return "wait";
  return task.status === "DOING" ? "doing" : "todo";
}

/** 显示状态的中文名，图例和读屏文字共用 */
export const taskToneLabel: Record<TaskTone, string> = {
  late: "逾期",
  doing: "进行中",
  todo: "待开始",
  wait: "阻塞",
  done: "已完成",
};
