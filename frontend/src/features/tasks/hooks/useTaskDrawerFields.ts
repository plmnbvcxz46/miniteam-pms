import { useEffect, useState } from "react";
import { workloadApi } from "../../../services/task";
import type { AssigneeCandidate, TaskDetail } from "../../../shared/types/task";
import { computeWorkdayDueDate, parsePlanDays } from "../taskForm";

function clampRating(value: number): number {
  return Math.min(5, Math.max(1, Math.round(value)));
}

export function getEstHoursPlaceholder(
  canEditSchedule: boolean,
  planDays: string,
): string {
  const days = canEditSchedule ? parsePlanDays(planDays) : 1;
  return days !== null ? `默认 ${days * 8}（工期 × 8）` : "例如 8";
}

export function useWorkloadCandidates(
  projectId: number | null,
): AssigneeCandidate[] {
  const [candidates, setCandidates] = useState<AssigneeCandidate[]>([]);
  useEffect(() => {
    if (projectId === null) return;
    let alive = true;
    workloadApi
      .get(projectId)
      .then((data) => {
        if (!alive) return;
        setCandidates(
          data.members.map((item) => ({
            user: item.user,
            skillTags: item.skillTags ?? [],
            load: item.loadHours,
            capacity: item.capacity,
          })),
        );
      })
      .catch(() => undefined);
    return () => {
      alive = false;
    };
  }, [projectId]);
  return candidates;
}

export function useScheduleState(
  task: TaskDetail | null,
  today: string,
  canEditSchedule: boolean,
) {
  const [planStart, setPlanStart] = useState(
    task ? (task.planStart ?? "") : canEditSchedule ? today : "",
  );
  const [planDays, setPlanDays] = useState(
    task ? String(task.planDays) : canEditSchedule ? "2" : "1",
  );
  const [dueDate, setDueDate] = useState(
    task
      ? (task.dueDate ?? "")
      : canEditSchedule
        ? computeWorkdayDueDate(today, 2)
        : "",
  );
  const [dueDateManual, setDueDateManual] = useState(false);
  const [predecessorIds, setPredecessorIds] = useState<number[]>(
    task?.predecessors.map((dep) => dep.task.id) ?? [],
  );

  const syncDueDate = (nextStart: string, nextDaysRaw: string) => {
    if (dueDateManual) return;
    const days = parsePlanDays(nextDaysRaw);
    if (nextStart && days !== null) {
      setDueDate(computeWorkdayDueDate(nextStart, days));
    } else if (!nextStart) {
      setDueDate("");
    }
  };

  return {
    planStart,
    planDays,
    dueDate,
    dueDateManual,
    predecessorIds,
    setPlanStart,
    setPlanDays,
    setDueDate,
    setDueDateManual,
    setPredecessorIds,
    syncDueDate,
  };
}

export function usePriorityState(task: TaskDetail | null) {
  const [importance, setImportance] = useState(() =>
    clampRating(task?.importance ?? 3),
  );
  const [urgency, setUrgency] = useState(() =>
    clampRating(task?.urgency ?? 3),
  );
  const [estHours, setEstHours] = useState(task ? String(task.estHours) : "");
  const [requiredSkills, setRequiredSkills] = useState<string[]>(
    task?.requiredSkills ?? [],
  );
  const [skillInput, setSkillInput] = useState("");

  return {
    importance,
    setImportance,
    urgency,
    setUrgency,
    estHours,
    setEstHours,
    requiredSkills,
    setRequiredSkills,
    skillInput,
    setSkillInput,
  };
}
