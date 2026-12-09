import { useEffect, useRef, useState, type Dispatch, type SetStateAction } from "react";
import { taskApi } from "../../services/task";
import type { Activity, TaskStatus } from "../../shared/types/global";
import type {
  TaskCreate,
  TaskDetail,
  TaskFormValues,
  TaskUpdate,
} from "../../shared/types/task";
import { getLocalToday } from "../../shared/utils/date";
import type { TaskStore } from "./taskStore";

const FRESH_MS = 2400;

export interface LoadedTaskData {
  tasks: Record<number, TaskDetail>;
  activities: Record<number, Activity[]>;
}

export interface PendingMove {
  seq: number;
  taskId: number;
  status: TaskStatus;
  index: number;
  today: string;
}

function messageOf(e: unknown): string {
  return e instanceof Error ? e.message : "操作失败，请稍后再试";
}

function buildUpdateBody(
  values: TaskFormValues,
  canEditSchedule: boolean,
): TaskUpdate {
  const body: TaskUpdate = {
    title: values.title,
    description: values.description,
    assigneeId: values.assigneeId,
    importance: values.importance,
    urgency: values.urgency,
    estHours: values.estHours,
    requiredSkills: values.requiredSkills,
  };
  if (!canEditSchedule) return body;
  body.planStart = values.planStart || null;
  body.planDays = values.planDays;
  if (values.dueDateDirty) body.dueDate = values.dueDate || null;
  return body;
}

function buildCreateBody(
  values: TaskFormValues,
  canEditSchedule: boolean,
): TaskCreate {
  const body: TaskCreate = {
    title: values.title,
    description: values.description,
    assigneeId: values.assigneeId,
    importance: values.importance,
    urgency: values.urgency,
    estHours: values.estHours,
    requiredSkills: values.requiredSkills,
  };
  if (!canEditSchedule) return body;
  body.planStart = values.planStart || undefined;
  body.planDays = values.planDays;
  if (values.dueDate) body.dueDate = values.dueDate;
  body.predecessorIds = values.predecessorIds;
  return body;
}

async function persistTaskForm(
  projectId: number,
  editingId: number | null,
  taskMap: Record<number, TaskDetail>,
  values: TaskFormValues,
  canEditSchedule: boolean,
): Promise<number | null> {
  if (editingId === null) {
    const created = await taskApi.create(
      projectId,
      buildCreateBody(values, canEditSchedule),
    );
    return created.id;
  }
  const old = taskMap[editingId];
  await taskApi.update(editingId, buildUpdateBody(values, canEditSchedule));
  if (canEditSchedule && old) {
    const before = old.predecessors.map((d) => d.task.id).sort((a, b) => a - b);
    const after = [...values.predecessorIds].sort((a, b) => a - b);
    if (before.join() !== after.join()) {
      await taskApi.setPredecessors(editingId, values.predecessorIds);
    }
  }
  return null;
}

interface UseTaskMutationsParams {
  projectId: number | null;
  isPast: boolean;
  canEditTask: boolean;
  canEditSchedule: boolean;
  canDeleteTask: boolean;
  canMoveTask: (task: TaskDetail) => boolean;
  taskMap: Record<number, TaskDetail>;
  reload: () => Promise<void>;
  beginMove: (move: PendingMove) => void;
  rollbackMove: (seq: number) => void;
  commitMove: (move: PendingMove) => void;
  taskForm: TaskStore["taskForm"];
  setTaskForm: Dispatch<SetStateAction<TaskStore["taskForm"]>>;
}

export function useTaskMutations(params: UseTaskMutationsParams) {
  const [freshTaskId, setFreshTaskId] = useState<number | null>(null);
  const freshTimer = useRef<number | undefined>(undefined);
  const moveSeqRef = useRef(0);

  useEffect(() => () => window.clearTimeout(freshTimer.current), []);

  const moveTask = async (taskId: number, status: TaskStatus, index: number) => {
    if (params.isPast) return "过去的期只能查看";
    const task = params.taskMap[taskId];
    if (!task || !params.canMoveTask(task)) return "没有权限修改这个任务的状态";
    const op: PendingMove = {
      seq: ++moveSeqRef.current,
      taskId,
      status,
      index,
      today: getLocalToday(),
    };
    params.beginMove(op);
    try {
      await taskApi.position(taskId, status, index);
    } catch (e) {
      params.rollbackMove(op.seq);
      return messageOf(e);
    }
    params.commitMove(op);
    await params.reload().catch(() => undefined);
    return null;
  };

  const saveTaskForm = async (values: TaskFormValues) => {
    if (params.isPast) throw new Error("过去的期只能查看");
    if (!params.canEditTask || params.projectId === null) {
      throw new Error("没有编辑任务的权限");
    }
    try {
      const createdId = await persistTaskForm(
        params.projectId,
        params.taskForm?.taskId ?? null,
        params.taskMap,
        values,
        params.canEditSchedule,
      );
      if (createdId !== null) {
        setFreshTaskId(createdId);
        window.clearTimeout(freshTimer.current);
        freshTimer.current = window.setTimeout(() => setFreshTaskId(null), FRESH_MS);
      }
    } finally {
      await params.reload().catch(() => undefined);
    }
    params.setTaskForm(null);
  };

  const deleteTask = async (taskId: number) => {
    if (params.isPast) return "过去的期只能查看";
    if (!params.canDeleteTask) return "只有项目经理和系统管理员能删除任务";
    try {
      await taskApi.remove(taskId);
      await params.reload();
      return null;
    } catch (e) {
      return messageOf(e);
    }
  };

  return { moveTask, saveTaskForm, deleteTask, freshTaskId };
}
