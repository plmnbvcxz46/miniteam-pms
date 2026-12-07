import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { activityApi } from "../../services/projects";
import { taskApi } from "../../services/task";
import type { Activity } from "../../shared/types/global";
import type { TaskDetail } from "../../shared/types/task";
import { useAccess } from "../access/useAccess";
import { useDocumentStore } from "../document/documentStore";
import { useIssue } from "../issue/useIssue";
import { ProviderError } from "../ProviderError";
import { TaskStoreContext, type TaskStore } from "./taskStore";
import {
  useTaskMutations,
  type LoadedTaskData,
  type PendingMove,
} from "./useTaskMutations";
import { moveTaskTo } from "./utils";

const ACTIVITY_LIMIT = 100;
const NO_TASKS: Record<number, TaskDetail> = {};
const NO_ACTIVITIES: Record<number, Activity[]> = {};

async function load(projectId: number): Promise<LoadedTaskData> {
  const [list, logs] = await Promise.all([
    taskApi.list(projectId),
    activityApi.list(projectId, { targetType: "TASK", limit: ACTIVITY_LIMIT }),
  ]);
  const activities: Record<number, Activity[]> = {};
  for (const log of logs) {
    if (log.targetId !== null) (activities[log.targetId] ??= []).push(log);
  }
  return { tasks: Object.fromEntries(list.map((task) => [task.id, task])), activities };
}

function messageOf(e: unknown): string {
  return e instanceof Error ? e.message : "操作失败，请稍后再试";
}

function applyPendingMoves(
  base: LoadedTaskData,
  moves: readonly PendingMove[],
): LoadedTaskData {
  if (moves.length === 0) return base;
  let tasks = base.tasks;
  for (const move of moves) {
    tasks = moveTaskTo(tasks, move.taskId, move.status, move.index, move.today);
  }
  return { ...base, tasks };
}

function useTaskSync(
  projectId: number | null,
  attempt: number,
  documentVersion: number,
) {
  const [loaded, setLoadedState] = useState<LoadedTaskData | null>(null);
  const [version, setVersion] = useState(0);
  const [error, setError] = useState("");
  const confirmedRef = useRef<LoadedTaskData | null>(null);
  const pendingMovesRef = useRef<PendingMove[]>([]);
  const loadSeqRef = useRef(0);
  const prevProjectIdRef = useRef<number | null>(projectId);

  useEffect(() => {
    if (projectId === null) return;
    let alive = true;
    const seq = ++loadSeqRef.current;
    if (prevProjectIdRef.current !== projectId) {
      prevProjectIdRef.current = projectId;
      pendingMovesRef.current = [];
      confirmedRef.current = null;
    }
    load(projectId)
      .then((data) => {
        if (!alive || seq !== loadSeqRef.current) return;
        confirmedRef.current = data;
        setLoadedState(applyPendingMoves(data, pendingMovesRef.current));
        setVersion((n) => n + 1);
      })
      .catch((e: unknown) => {
        if (alive && seq === loadSeqRef.current) setError(messageOf(e));
      });
    return () => {
      alive = false;
    };
  }, [projectId, attempt, documentVersion]);

  const reload = async () => {
    if (projectId === null) return;
    const seq = ++loadSeqRef.current;
    const data = await load(projectId);
    if (seq !== loadSeqRef.current) return;
    confirmedRef.current = data;
    setLoadedState(applyPendingMoves(data, pendingMovesRef.current));
    setVersion((n) => n + 1);
  };

  const syncPending = () => {
    setLoadedState((prev) => {
      const base = confirmedRef.current ?? prev;
      return base ? applyPendingMoves(base, pendingMovesRef.current) : prev;
    });
  };

  return {
    loaded,
    version,
    error,
    setError,
    reload,
    beginMove: (move: PendingMove) => {
      pendingMovesRef.current = [...pendingMovesRef.current, move];
      syncPending();
    },
    rollbackMove: (seq: number) => {
      pendingMovesRef.current = pendingMovesRef.current.filter((m) => m.seq !== seq);
      syncPending();
    },
    commitMove: (move: PendingMove) => {
      pendingMovesRef.current = pendingMovesRef.current.filter((m) => m.seq !== move.seq);
      if (confirmedRef.current) {
        confirmedRef.current = applyPendingMoves(confirmedRef.current, [move]);
      }
      syncPending();
    },
  };
}

export default function TaskProvider({ children }: { children: ReactNode }) {
  const { version: documentVersion } = useDocumentStore();
  const {
    currentProject,
    permissions,
    isArchived,
    canEditTask,
    canDeleteTask,
    canMoveTask,
  } = useAccess();
  const { isPast, snapshot, snapshotStatus, snapshotError } = useIssue();
  const projectId = currentProject?.id ?? null;

  const [attempt, setAttempt] = useState(0);
  const [taskForm, setTaskForm] = useState<TaskStore["taskForm"]>(null);
  const sync = useTaskSync(projectId, attempt, documentVersion);
  const canEditSchedule = permissions.canEditSchedule && !isPast && !isArchived;

  const taskMap = useMemo(
    () =>
      isPast
        ? snapshot
          ? Object.fromEntries(snapshot.tasks.map((task) => [task.id, task]))
          : NO_TASKS
        : (sync.loaded?.tasks ?? NO_TASKS),
    [sync.loaded, isPast, snapshot],
  );

  const mutations = useTaskMutations({
    projectId,
    isPast,
    canEditTask,
    canEditSchedule,
    canDeleteTask,
    canMoveTask,
    taskMap,
    reload: sync.reload,
    beginMove: sync.beginMove,
    rollbackMove: sync.rollbackMove,
    commitMove: sync.commitMove,
    taskForm,
    setTaskForm,
  });

  if (sync.error) {
    return (
      <ProviderError
        description={sync.error}
        onRetry={() => {
          sync.setError("");
          setAttempt((n) => n + 1);
        }}
      />
    );
  }
  if (projectId !== null && sync.loaded === null) return null;

  return (
    <TaskStoreContext.Provider
      value={{
        taskMap,
        activityMap: sync.loaded?.activities ?? NO_ACTIVITIES,
        snapshotStatus,
        snapshotError,
        version: sync.version,
        reload: () => sync.reload().catch(() => undefined),
        ...mutations,
        taskForm,
        openTaskForm: (taskId) => {
          if (canEditTask && !isPast && !isArchived) {
            setTaskForm({ taskId: taskId ?? null });
          }
        },
        closeTaskForm: () => setTaskForm(null),
      }}
    >
      {children}
    </TaskStoreContext.Provider>
  );
}
