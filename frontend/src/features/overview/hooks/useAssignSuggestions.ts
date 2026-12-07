import { useCallback, useEffect, useState } from "react";
import { useToast } from "../../../components/patterns/ToastHost";
import { assignApi } from "../../../services/task";
import { useProject } from "../../../stores/project/useProject";
import { useIssue } from "../../../stores/issue/useIssue";
import { useTaskStore } from "../../../stores/task/taskStore";
import type { AssignSuggestionResult } from "../../../shared/types/reports";

interface Loaded {
  projectId: number;
  result: AssignSuggestionResult;
}

/**
 * 概览页的分配建议：看今天时取接口，任务有变动（version 变了）就重新取；
 * 往期不提供。采纳后走确认接口，再重新取任务表，建议跟着刷新
 */
export function useAssignSuggestions() {
  const toast = useToast();
  const { currentProject } = useProject();
  const { isPast } = useIssue();
  const { version, reload } = useTaskStore();
  const projectId = currentProject?.id ?? null;
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const [error, setError] = useState("");
  const [applying, setApplying] = useState(false);

  useEffect(() => {
    if (isPast || projectId === null) return;
    let alive = true;
    assignApi
      .suggest(projectId)
      .then((result) => {
        if (!alive) return;
        setLoaded({ projectId, result });
        setError("");
      })
      .catch((e: unknown) => {
        if (alive)
          setError(e instanceof Error ? e.message : "分配建议取失败了");
      });
    return () => {
      alive = false;
    };
  }, [isPast, projectId, version]);

  const apply = useCallback(
    async (items: { taskId: number; userId: number }[]) => {
      if (projectId === null || items.length === 0) return;
      setApplying(true);
      try {
        await assignApi.apply(projectId, items);
        toast(items.length === 1 ? "已指派" : `已指派 ${items.length} 个任务`);
        await reload();
      } catch (e) {
        toast("指派失败", {
          tone: "danger",
          description: e instanceof Error ? e.message : "请稍后再试",
        });
      } finally {
        setApplying(false);
      }
    },
    [projectId, reload, toast],
  );

  return {
    isPast,
    result: loaded && loaded.projectId === projectId ? loaded.result : null,
    error,
    applying,
    apply,
  };
}
