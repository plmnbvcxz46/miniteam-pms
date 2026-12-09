import { addDays, isWeekend } from "../../shared/utils/date";

const MAX_TITLE_LENGTH = 128;
const MAX_DESC_LENGTH = 2000;
const MAX_SKILL_COUNT = 20;
const MAX_SKILL_LENGTH = 32;
const MAX_EST_HOURS = 9999;
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;
const INT_PATTERN = /^\d+$/;
const NUM_PATTERN = /^-?\d+(?:\.\d+)?$/;

export const PRIORITY_LEVELS = [1, 2, 3, 4, 5] as const;

export interface TaskFormErrors {
  title: string;
  planStart: string;
  planDays: string;
  dueDate: string;
  estHours: string;
  skills: string;
  description: string;
}

export const EMPTY_TASK_ERRORS: TaskFormErrors = {
  title: "",
  planStart: "",
  planDays: "",
  dueDate: "",
  estHours: "",
  skills: "",
  description: "",
};

/** 从计划开始日起算第 days 个工作日（开始日是工作日算第 1 个），与后端 WorkdayCalendar.dueDate 一致 */
export function computeWorkdayDueDate(start: string, days: number): string {
  if (!DATE_PATTERN.test(start)) return "";
  let current = start;
  let left = Math.max(days, 1);
  while (left > 0) {
    if (!isWeekend(current)) {
      left--;
      if (left === 0) return current;
    }
    current = addDays(current, 1);
  }
  return current;
}

export function parsePlanDays(value: string): number | null {
  const trimmed = value.trim();
  if (!INT_PATTERN.test(trimmed)) return null;
  const days = Number(trimmed);
  return Number.isInteger(days) && days >= 1 && days <= 365 ? days : null;
}

export function parseEstHours(
  value: string,
  required: boolean,
): { value?: number; error: string } {
  const trimmed = value.trim();
  if (!trimmed) {
    return required
      ? { error: "预估工时不能为空，请填 0 到 9999 的数字" }
      : { value: undefined, error: "" };
  }
  if (!NUM_PATTERN.test(trimmed)) {
    return { error: "预估工时请填 0 到 9999 的数字" };
  }
  const num = Number(trimmed);
  if (!Number.isFinite(num)) {
    return { error: "预估工时请填 0 到 9999 的数字" };
  }
  if (num < 0) return { error: "预估工时不能为负" };
  if (num > MAX_EST_HOURS) return { error: "预估工时不能超过 9999 小时" };
  return { value: num, error: "" };
}

export function addRequiredSkill(
  tags: string[],
  raw: string,
): { tags: string[]; error: string } {
  const tag = raw.trim();
  if (!tag) return { tags, error: "" };
  if (tag.length > MAX_SKILL_LENGTH) {
    return { tags, error: `技能标签不能超过 ${MAX_SKILL_LENGTH} 个字` };
  }
  const exists = tags.some((t) => t.toLowerCase() === tag.toLowerCase());
  if (exists) return { tags, error: "" };
  if (tags.length >= MAX_SKILL_COUNT) {
    return { tags, error: `所需技能最多 ${MAX_SKILL_COUNT} 个` };
  }
  return { tags: [...tags, tag], error: "" };
}

interface TaskValidationInput {
  title: string;
  description: string;
  planStart: string;
  planDays: string;
  dueDate: string;
  estHours: string;
  requiredSkills: string[];
  isEdit: boolean;
  canEditSchedule: boolean;
}

function validateSchedule(
  errors: TaskFormErrors,
  input: Pick<TaskValidationInput, "planStart" | "planDays" | "dueDate">,
) {
  if (!input.planStart) {
    errors.planStart = "请选择计划开始日期";
  } else if (!DATE_PATTERN.test(input.planStart)) {
    errors.planStart = "计划开始日期格式不对";
  }
  if (parsePlanDays(input.planDays) === null) {
    errors.planDays = "做几个工作日要填 1 到 365 的整数";
  }
  if (input.dueDate) {
    if (!DATE_PATTERN.test(input.dueDate)) {
      errors.dueDate = "截止日期格式不对";
    } else if (input.planStart && input.dueDate < input.planStart) {
      errors.dueDate = "截止日期不能早于计划开始";
    }
  }
}

export function validateTaskForm(input: TaskValidationInput): TaskFormErrors {
  const errors: TaskFormErrors = { ...EMPTY_TASK_ERRORS };
  const trimmedTitle = input.title.trim();
  if (!trimmedTitle) errors.title = "填写任务名称后才能保存";
  else if (trimmedTitle.length > MAX_TITLE_LENGTH) {
    errors.title = `任务名称不能超过 ${MAX_TITLE_LENGTH} 个字`;
  }

  if (input.description.trim().length > MAX_DESC_LENGTH) {
    errors.description = `任务说明不能超过 ${MAX_DESC_LENGTH} 个字`;
  }

  const hours = parseEstHours(input.estHours, input.isEdit);
  if (hours.error) errors.estHours = hours.error;

  if (input.requiredSkills.length > MAX_SKILL_COUNT) {
    errors.skills = `所需技能最多 ${MAX_SKILL_COUNT} 个`;
  } else if (
    input.requiredSkills.some((s) => s.trim().length > MAX_SKILL_LENGTH)
  ) {
    errors.skills = `技能标签不能超过 ${MAX_SKILL_LENGTH} 个字`;
  }

  if (input.canEditSchedule) validateSchedule(errors, input);
  return errors;
}

export function hasTaskErrors(errors: TaskFormErrors): boolean {
  return Object.values(errors).some(Boolean);
}
