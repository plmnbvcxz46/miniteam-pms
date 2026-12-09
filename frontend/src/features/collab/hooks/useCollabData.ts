import { useCallback, useEffect, useState } from "react";
import { collabApi } from "../../../services/collab";
import type { DiscussionDetail } from "../../../shared/types/collab";
import type { Activity } from "../../../shared/types/global";
import { useIssue } from "../../../stores/issue/useIssue";
import { useProject } from "../../../stores/project/useProject";

interface Loaded<T> {
  projectId: number;
  data: T;
}

interface Failed {
  projectId: number;
  message: string;
}

const ERR_MSG = "数据取失败了，请稍后再试";

async function loadDetails(projectId: number): Promise<DiscussionDetail[]> {
  const briefs = await collabApi.listDiscussions(projectId);
  return Promise.all(briefs.map((b) => collabApi.getDiscussion(b.id)));
}

function useLiveResource<T>(
  projectId: number | null,
  enabled: boolean,
  fetcher: (id: number) => Promise<T>,
) {
  const [loaded, setLoaded] = useState<Loaded<T> | null>(null);
  const [failed, setFailed] = useState<Failed | null>(null);

  useEffect(() => {
    if (!enabled || projectId === null) return;
    let alive = true;
    fetcher(projectId)
      .then((data) => {
        if (!alive) return;
        setLoaded({ projectId, data });
        setFailed(null);
      })
      .catch((e: unknown) => {
        if (alive) {
          setFailed({
            projectId,
            message: e instanceof Error ? e.message : ERR_MSG,
          });
        }
      });
    return () => {
      alive = false;
    };
  }, [enabled, projectId, fetcher]);

  const data = loaded && loaded.projectId === projectId ? loaded.data : null;
  const error =
    failed && failed.projectId === projectId && data === null
      ? failed.message
      : "";

  return { data, error, setLoaded, setFailed };
}

export interface CollabData {
  details: DiscussionDetail[];
  activities: Activity[];
  ready: boolean;
  error: string;
  missing: boolean;
  refresh: () => Promise<void>;
  retry: () => Promise<void>;
}

/** 团队协作数据 hook：看今天调实时接口，看过去的期讨论用快照（不再拉全量讨论详情） */
export function useCollabData(): CollabData {
  const { currentProject } = useProject();
  const { isPast, snapshot, snapshotStatus, snapshotError } = useIssue();
  const projectId = currentProject?.id ?? null;

  const act = useLiveResource(projectId, true, collabApi.listActivities);
  const det = useLiveResource(projectId, !isPast, loadDetails);

  const refresh = useCallback(async () => {
    if (projectId === null) return;
    if (isPast) {
      const activities = await collabApi.listActivities(projectId);
      act.setLoaded({ projectId, data: activities });
      act.setFailed(null);
      return;
    }
    const [activities, details] = await Promise.all([
      collabApi.listActivities(projectId),
      loadDetails(projectId),
    ]);
    act.setLoaded({ projectId, data: activities });
    det.setLoaded({ projectId, data: details });
    act.setFailed(null);
    det.setFailed(null);
  }, [projectId, isPast, act.setLoaded, act.setFailed, det.setLoaded, det.setFailed]);

  const retry = useCallback(async () => {
    try {
      await refresh();
    } catch (e: unknown) {
      if (projectId === null) return;
      const message = e instanceof Error ? e.message : ERR_MSG;
      act.setFailed({ projectId, message });
      if (!isPast) det.setFailed({ projectId, message });
    }
  }, [refresh, projectId, isPast, act.setFailed, det.setFailed]);

  if (isPast) {
    return {
      details: snapshot?.discussions ?? [],
      activities: act.data ?? [],
      ready: snapshot !== null && act.data !== null,
      error: snapshotStatus === "error" ? snapshotError : act.error,
      missing: snapshotStatus === "missing",
      refresh,
      retry,
    };
  }
  return {
    details: det.data ?? [],
    activities: act.data ?? [],
    ready: act.data !== null && det.data !== null,
    error: act.error || det.error,
    missing: false,
    refresh,
    retry,
  };
}
