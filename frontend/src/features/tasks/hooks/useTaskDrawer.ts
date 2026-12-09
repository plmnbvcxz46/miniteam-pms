import { useState, type FormEvent } from "react";
import type { TaskDetail, TaskFormValues } from "../../../shared/types/task";
import { useAccess } from "../../../stores/access/useAccess";
import { useIssue } from "../../../stores/issue/useIssue";
import { getPredecessorOptions } from "../../../stores/task/utils";
import {
  addRequiredSkill,
  EMPTY_TASK_ERRORS,
  hasTaskErrors,
  parseEstHours,
  parsePlanDays,
  validateTaskForm,
  type TaskFormErrors,
} from "../taskForm";
import { buildPriorityProps, buildScheduleProps } from "./taskDrawerProps";
import {
  usePriorityState,
  useScheduleState,
  useWorkloadCandidates,
} from "./useTaskDrawerFields";

interface UseTaskDrawerParams {
  taskId: number | null;
  tasks: Record<number, TaskDetail>;
  onSubmit: (values: TaskFormValues) => Promise<void>;
}

export function useTaskDrawer({
  taskId,
  tasks,
  onSubmit,
}: UseTaskDrawerParams) {
  const task = taskId === null ? null : (tasks[taskId] ?? null);
  const { currentProject, permissions, isArchived } = useAccess();
  const { today, isPast } = useIssue();
  const canEditSchedule = permissions.canEditSchedule && !isPast && !isArchived;
  const candidates = useWorkloadCandidates(currentProject?.id ?? null);
  const schedule = useScheduleState(task, today, canEditSchedule);
  const priority = usePriorityState(task);

  const [title, setTitle] = useState(task?.title ?? "");
  const [assigneeId, setAssigneeId] = useState<number | null>(
    task?.assignee?.id ?? null,
  );
  const [description, setDescription] = useState(task?.description ?? "");
  const [errors, setErrors] = useState<TaskFormErrors>(EMPTY_TASK_ERRORS);
  const [submitError, setSubmitError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const clearError = (...keys: Array<keyof TaskFormErrors>) =>
    setErrors((prev) => {
      if (!keys.some((k) => prev[k])) return prev;
      const next = { ...prev };
      for (const k of keys) next[k] = "";
      return next;
    });

  const handleAddSkill = () => {
    const result = addRequiredSkill(priority.requiredSkills, priority.skillInput);
    priority.setRequiredSkills(result.tags);
    setErrors((prev) => ({ ...prev, skills: result.error }));
    if (!result.error) priority.setSkillInput("");
  };

  const fields = { errors, clearError };
  const predecessorOptions = getPredecessorOptions(tasks, task);

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const result = collectTaskValues({ task, title, description, assigneeId, priority, schedule, canEditSchedule });
    if (!result.ok) return setErrors(result.errors);
    if (priority.skillInput.trim()) {
      priority.setRequiredSkills(result.values.requiredSkills);
      priority.setSkillInput("");
    }
    setSubmitError("");
    setSubmitting(true);
    try {
      await onSubmit(result.values);
    } catch (err) {
      setSubmitError(err instanceof Error ? err.message : "保存失败，请稍后再试");
      setSubmitting(false);
    }
  };

  return {
    isEdit: Boolean(task),
    canEditSchedule,
    candidates,
    predecessorOptions,
    title,
    assigneeId,
    description,
    errors,
    submitError,
    submitting,
    handleTitleChange: (next: string) => (setTitle(next), clearError("title")),
    setAssigneeId,
    handleDescriptionChange: (next: string) => (setDescription(next), clearError("description")),
    handleSubmit,
    priorityProps: buildPriorityProps(priority, fields, {
      isEdit: Boolean(task),
      canEditSchedule,
      planDays: schedule.planDays,
      onAddSkill: handleAddSkill,
    }),
    scheduleProps: buildScheduleProps(schedule, fields, { canEditSchedule, predecessorOptions }),
  };
}

interface CollectInput {
  task: TaskDetail | null;
  title: string;
  description: string;
  assigneeId: number | null;
  priority: ReturnType<typeof usePriorityState>;
  schedule: ReturnType<typeof useScheduleState>;
  canEditSchedule: boolean;
}

/** 校验表单并整理成提交值；输入框里还没按回车的技能也一并收进来 */
function collectTaskValues({
  task,
  title,
  description,
  assigneeId,
  priority,
  schedule,
  canEditSchedule,
}: CollectInput): { ok: true; values: TaskFormValues } | { ok: false; errors: TaskFormErrors } {
  const pendingSkill = addRequiredSkill(priority.requiredSkills, priority.skillInput);
  const requiredSkills = pendingSkill.tags;
  const errors = validateTaskForm({
    title,
    description,
    planStart: schedule.planStart,
    planDays: schedule.planDays,
    dueDate: schedule.dueDate,
    estHours: priority.estHours,
    requiredSkills,
    isEdit: Boolean(task),
    canEditSchedule,
  });
  if (pendingSkill.error) errors.skills = pendingSkill.error;
  if (hasTaskErrors(errors)) return { ok: false, errors };
  return {
    ok: true,
    values: {
      title: title.trim(),
      description: description.trim(),
      assigneeId,
      importance: priority.importance,
      urgency: priority.urgency,
      estHours: parseEstHours(priority.estHours, Boolean(task)).value,
      requiredSkills,
      planStart: schedule.planStart,
      planDays: canEditSchedule ? (parsePlanDays(schedule.planDays) ?? 1) : (task?.planDays ?? 1),
      dueDate: schedule.dueDate,
      dueDateDirty: schedule.dueDateManual,
      predecessorIds: schedule.predecessorIds,
    },
  };
}
