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

interface Failed {
  projectId: number;
  message: string;
}

/**
 * 概览页的分配建议：有编辑任务权限且看今天时取接口，任务有变动（version 变了）就重新取；
 * 无权限或往期不请求。采纳后走确认接口，再重新取任务表，建议跟着刷新
 */
export function useAssignSuggestions(enabled = true) {
  const toast = useToast();
  const { currentProject } = useProject();
  const { isPast } = useIssue();
  const { version, reload } = useTaskStore();
  const projectId = currentProject?.id ?? null;
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const [failed, setFailed] = useState<Failed | null>(null);
  const [applying, setApplying] = useState(false);

  useEffect(() => {
    if (!enabled || isPast || projectId === null) return;
    let alive = true;
    assignApi
      .suggest(projectId)
      .then((result) => {
        if (!alive) return;
        setLoaded({ projectId, result });
        setFailed(null);
      })
      .catch((e: unknown) => {
        if (alive) {
          setFailed({
            projectId,
            message: e instanceof Error ? e.message : "分配建议取失败了",
          });
        }
      });
    return () => {
      alive = false;
    };
  }, [enabled, isPast, projectId, version]);

  const apply = useCallback(
    async (items: { taskId: number; userId: number }[]) => {
      if (!enabled || projectId === null || items.length === 0) return;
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
    [enabled, projectId, reload, toast],
  );

  const result =
    enabled && loaded && loaded.projectId === projectId ? loaded.result : null;
  const error =
    enabled && result === null && failed && failed.projectId === projectId
      ? failed.message
      : "";

  return {
    isPast,
    result,
    error,
    applying,
    apply,
  };
}
