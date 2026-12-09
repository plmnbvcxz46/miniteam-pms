import type { TaskFormErrors } from "../taskForm";
import {
  getEstHoursPlaceholder,
  type usePriorityState,
  type useScheduleState,
} from "./useTaskDrawerFields";

type PriorityState = ReturnType<typeof usePriorityState>;
type ScheduleState = ReturnType<typeof useScheduleState>;
type ClearError = (...keys: Array<keyof TaskFormErrors>) => void;

interface FieldContext {
  errors: TaskFormErrors;
  clearError: ClearError;
}

export function buildPriorityProps(
  priority: PriorityState,
  { errors, clearError }: FieldContext,
  options: { isEdit: boolean; canEditSchedule: boolean; planDays: string; onAddSkill: () => void },
) {
  return {
    isEdit: options.isEdit,
    importance: priority.importance,
    urgency: priority.urgency,
    estHours: priority.estHours,
    estHoursPlaceholder: getEstHoursPlaceholder(options.canEditSchedule, options.planDays),
    estHoursError: errors.estHours,
    requiredSkills: priority.requiredSkills,
    skillInput: priority.skillInput,
    skillsError: errors.skills,
    onImportanceChange: priority.setImportance,
    onUrgencyChange: priority.setUrgency,
    onEstHoursChange: (next: string) => (priority.setEstHours(next), clearError("estHours")),
    onSkillInputChange: (next: string) => (priority.setSkillInput(next), clearError("skills")),
    onAddSkill: options.onAddSkill,
    onRemoveSkill: (tag: string) => {
      priority.setRequiredSkills(priority.requiredSkills.filter((i) => i !== tag));
      clearError("skills");
    },
  };
}

export function buildScheduleProps<O>(
  schedule: ScheduleState,
  { errors, clearError }: FieldContext,
  options: { canEditSchedule: boolean; predecessorOptions: O },
) {
  return {
    canEditSchedule: options.canEditSchedule,
    planStart: schedule.planStart,
    planDays: schedule.planDays,
    dueDate: schedule.dueDate,
    predecessorIds: schedule.predecessorIds,
    predecessorOptions: options.predecessorOptions,
    planStartError: errors.planStart,
    planDaysError: errors.planDays,
    dueDateError: errors.dueDate,
    onPlanStartChange: (next: string) => {
      schedule.setPlanStart(next);
      schedule.syncDueDate(next, schedule.planDays);
      clearError("planStart", "dueDate");
    },
    onPlanDaysChange: (next: string) => {
      schedule.setPlanDays(next);
      schedule.syncDueDate(schedule.planStart, next);
      clearError("planDays", "dueDate");
    },
    onDueDateChange: (next: string) => {
      schedule.setDueDate(next);
      schedule.setDueDateManual(true);
      clearError("dueDate");
    },
    onPredecessorsChange: schedule.setPredecessorIds,
  };
}
