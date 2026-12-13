import type { ProjectPeriod } from "../../shared/types/global";
import {
  formatWeekRangeLabel,
  getTotalWeeks,
  getWeekIndex,
} from "../../shared/utils/date";

/** 页头周次：第 05/10 周 */
export function formatWeekLabel(today: string, period: ProjectPeriod): string {
  const week = getWeekIndex(period.startDate, today);
  const weeks = getTotalWeeks(period.startDate, period.planEnd);
  return formatWeekRangeLabel(week, weeks);
}
