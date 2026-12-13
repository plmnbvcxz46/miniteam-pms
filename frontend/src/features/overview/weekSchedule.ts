import { getTaskTone, type TaskTone } from "../../shared/constants/task";
import type { AssignSuggestionResult } from "../../shared/types/reports";
import type { TaskDetail } from "../../shared/types/task";
import {
  addDays,
  formatDayLabel,
  toDateString,
  toDay,
  weekStartTime,
  weekdayOf,
} from "../../shared/utils/date";

/** 周视图最多显示几行 */
const MAX_ROWS = 8;
const WORKDAYS = 5;

export interface WeekDay {
  date: string;
  /** 周一 12.14 */
  label: string;
  isToday: boolean;
}

export interface WeekRow {
  id: number;
  title: string;
  critical: boolean;
  tone: TaskTone;
  progress: number;
  /** 条在本周 5 个工作日里的位置，百分比 */
  left: number;
  width: number;
  /** 条在周一前或周五后还有，切掉的一侧不画圆角 */
  cutStart: boolean;
  cutEnd: boolean;
  /** 负责人；为空时看 suggested */
  assignee: string | null;
  /** 分配建议的人选 */
  suggested: { taskId: number; userId: number; name: string } | null;
}

export interface WeekSchedule {
  days: WeekDay[];
  rows: WeekRow[];
}

const DAY_NAMES = ["一", "二", "三", "四", "五"];

/**
 * 本周（周一到周五，周末时为下一周）有排期的任务：按待办优先级排在前，其余按开始日；
 * 每行一条从计划开始到截止日的胶囊条，跨出本周的一侧切平
 */
export function toWeekSchedule(
  tasks: TaskDetail[],
  today: string,
  priorityIds: number[],
  assign: AssignSuggestionResult | null,
): WeekSchedule {
  // 周末看下一周
  const weekend = [0, 6].includes(weekdayOf(today));
  const monday = toDateString(weekStartTime(toDay(today)) + (weekend ? 7 : 0));
  const friday = addDays(monday, WORKDAYS - 1);
  const days = DAY_NAMES.map((name, i) => {
    const date = addDays(monday, i);
    return { date, label: `周${name} ${formatDayLabel(date)}`, isToday: date === today };
  });

  const rank = (id: number) => {
    const at = priorityIds.indexOf(id);
    return at < 0 ? Number.MAX_SAFE_INTEGER : at;
  };
  const suggestions = new Map(
    (assign?.items ?? []).flatMap((item) =>
      item.suggested ? [[item.task.id, item.suggested] as const] : [],
    ),
  );

  const span = (date: string) => toDay(date) - toDay(monday);
  const rows = tasks
    .filter(
      (t): t is TaskDetail & { planStart: string; dueDate: string } =>
        t.planStart !== null &&
        t.dueDate !== null &&
        t.planStart <= friday &&
        t.dueDate >= monday,
    )
    .sort((a, b) => rank(a.id) - rank(b.id) || a.planStart.localeCompare(b.planStart))
    .slice(0, MAX_ROWS)
    .map((t): WeekRow => {
      const from = Math.max(0, span(t.planStart));
      const to = Math.min(WORKDAYS, span(t.dueDate) + 1);
      const user = suggestions.get(t.id);
      return {
        id: t.id,
        title: t.title,
        critical: t.critical,
        tone: getTaskTone(t),
        progress: t.progress,
        left: (from / WORKDAYS) * 100,
        width: (Math.max(to - from, 0.5) / WORKDAYS) * 100,
        cutStart: t.planStart < monday,
        cutEnd: t.dueDate > friday,
        assignee: t.assignee?.realName ?? null,
        suggested:
          !t.assignee && user ? { taskId: t.id, userId: user.id, name: user.realName } : null,
      };
    });

  return { days, rows };
}
