import { taskStatusKey } from "../../shared/constants/task";
import type { ProjectPeriod, TaskStatus } from "../../shared/types/global";
import type { OverviewStats, TodoItem } from "../../shared/types/progress";
import type { TaskDetail } from "../../shared/types/task";
import {
  dateToX,
  dayEnd,
  formatDayLabel,
  formatWeekNo,
  getAxisTicks,
  getTotalWeeks,
  getWeekIndex,
  toDay,
} from "../../shared/utils/date";
import type { TimelineForecast } from "../../shared/utils/forecast";

/** 此刻是当天的几分之几（0 点为 0，正午为 0.5），按 Asia/Shanghai */
export function getDayProgress(): number {
  const now = new Date(
    new Date().toLocaleString("en-US", { timeZone: "Asia/Shanghai" }),
  );
  return (now.getHours() * 60 + now.getMinutes()) / (24 * 60);
}

/** 页头小标题：第 05/10 周 · 已完成 3 项 · 待推进 8 项 · 逾期 1 项 */
export function formatKicker(
  stats: OverviewStats,
  today: string,
  period: ProjectPeriod,
): string {
  const week = getWeekIndex(period.startDate, today);
  const weeks = getTotalWeeks(period.startDate, period.planEnd);
  return `第 ${formatWeekNo(week, weeks)} 周 · 已完成 ${stats.done} 项 · 待推进 ${stats.remaining} 项 · 逾期 ${stats.overdue} 项`;
}

export interface TodoRow {
  id: number;
  title: string;
  /** 任务现在的状态，决定前面小方块的颜色；任务表里还没有这个任务时为空 */
  status: TaskStatus | null;
  tag: string;
  tone: "late" | "now" | "";
}

/** 接口的待办（按得分排好）换成面板的行；状态从任务表里按 id 找 */
export function toTodoRows(
  items: TodoItem[],
  taskMap: Record<number, TaskDetail>,
): TodoRow[] {
  return items.map((item) => ({
    id: item.task.id,
    title: item.task.title,
    status: taskMap[item.task.id]?.status ?? null,
    tag: item.overdueDays > 0 ? `逾期 ${item.overdueDays} 天` : item.dueTag,
    tone: item.overdueDays > 0 ? "late" : item.dueTag === "今天" ? "now" : "",
  }));
}

export interface TaskBar {
  id: number;
  title: string;
  planStart: string;
  dueDate: string;
  /** 在进行中 / 待开始 / 阻塞 / 已完成 */
  tone: "on" | "next" | "stuck" | "done";
  /** 左边缘和宽度，占时间轴的百分比 */
  left: number;
  width: number;
  /** 任务进度 0 到 1 */
  progress: number;
}

export interface TaskTimeline {
  bars: TaskBar[];
  ticks: { label: string; left: number }[];
  /** 今天 0 点在时间轴上的位置（百分比） */
  todayAt: number;
  /** 一天在时间轴上占的百分比 */
  dayWidth: number;
}

/** 概览里最多画几个任务 */
const MAX_TASKS = 6;

/**
 * 近期任务的时序图：在有排期的任务里取离今天最近的几个（今天落在排期里的最近），
 * 放在同一条时间轴上，每个任务一条从计划开始到截止日的横条
 */
export function toTaskTimeline(
  tasks: TaskDetail[],
  today: string,
): TaskTimeline {
  const now = toDay(today);
  const gap = (t: { planStart: string; dueDate: string }) =>
    Math.max(toDay(t.planStart) - now, now - dayEnd(t.dueDate), 0);
  const scheduled = tasks.filter(
    (t): t is TaskDetail & { planStart: string; dueDate: string } =>
      t.planStart !== null && t.dueDate !== null,
  );
  const picked = [...scheduled]
    .sort((a, b) => gap(a) - gap(b) || a.id - b.id)
    .slice(0, MAX_TASKS)
    .sort((a, b) => a.planStart.localeCompare(b.planStart) || a.id - b.id);

  const pad = 1;
  const range = {
    start: Math.min(now, ...picked.map((t) => toDay(t.planStart))) - pad,
    end: Math.max(dayEnd(today), ...picked.map((t) => dayEnd(t.dueDate))) + pad,
  };
  const bars = picked.map((t): TaskBar => {
    const left = dateToX(t.planStart, range, 100);
    const right = dateToX(dayEnd(t.dueDate), range, 100);
    const key = taskStatusKey[t.status];
    return {
      id: t.id,
      title: t.title,
      planStart: t.planStart,
      dueDate: t.dueDate,
      tone:
        t.status === "DONE"
          ? "done"
          : key === "on" || key === "stuck"
            ? key
            : "next",
      left,
      width: Math.max(0.5, right - left),
      progress: Math.min(1, Math.max(0, t.progress / 100)),
    };
  });
  return {
    bars,
    ticks: getAxisTicks(range, 4).map((tick) => ({
      label: tick.label,
      left: dateToX(tick.date, range, 100),
    })),
    todayAt: dateToX(today, range, 100),
    dayWidth: 100 / (range.end - range.start),
  };
}

/** 预测比计划晚了没有 */
export function isLate(forecast: { delayDays: number }): boolean {
  return forecast.delayDays > 0;
}

/** 计划 → 预测 的日期文字，没晚就只写计划 */
export function formatForecastRange(forecast: TimelineForecast): string {
  const plan = formatDayLabel(forecast.planEnd);
  return isLate(forecast)
    ? `${plan} → ${formatDayLabel(forecast.predictedEnd)}`
    : `${plan} 按时`;
}
