import { useCallback, useEffect, useState } from "react";
import { useToast } from "../../../components/patterns/ToastHost";
import { assignApi, workloadApi } from "../../../services/task";
import { useAccess } from "../../../stores/access/useAccess";
import { useTaskStore } from "../../../stores/task/taskStore";

export interface BatchMember {
  id: number;
  name: string;
  load: number;
  capacity: number;
}

/**
 * 看板上的手动批量指派：进入选择模式后点卡片勾选，选一个负责人一次指派。
 * 复用 /assign-suggestions/apply，该接口按任务逐个改负责人，权限在后端校验
 */
export function useBatchAssign() {
  const toast = useToast();
  const { currentProject } = useAccess();
  const { reload, version } = useTaskStore();
  const projectId = currentProject?.id ?? null;
  const [selecting, setSelecting] = useState(false);
  const [selected, setSelected] = useState<number[]>([]);
  const [members, setMembers] = useState<BatchMember[]>([]);
  const [applying, setApplying] = useState(false);

  useEffect(() => {
    if (!selecting || projectId === null) return;
    let alive = true;
    workloadApi
      .get(projectId)
      .then((data) => {
        if (!alive) return;
        setMembers(
          data.members.map((m) => ({
            id: m.user.id,
            name: m.user.realName,
            load: m.loadHours,
            capacity: m.capacity,
          })),
        );
      })
      .catch(() => undefined);
    return () => {
      alive = false;
    };
  }, [selecting, projectId, version]);

  const exit = useCallback(() => {
    setSelecting(false);
    setSelected([]);
  }, []);

  const toggle = useCallback((taskId: number) => {
    setSelected((prev) =>
      prev.includes(taskId)
        ? prev.filter((id) => id !== taskId)
        : [...prev, taskId],
    );
  }, []);

  const apply = async (userId: number) => {
    if (projectId === null || selected.length === 0) return;
    setApplying(true);
    try {
      await assignApi.apply(
        projectId,
        selected.map((taskId) => ({ taskId, userId })),
      );
      toast(`已指派 ${selected.length} 个任务`);
      await reload();
      exit();
    } catch (e) {
      toast("批量指派失败", {
        tone: "danger",
        description: e instanceof Error ? e.message : "请稍后再试",
      });
    } finally {
      setApplying(false);
    }
  };

  return {
    selecting,
    start: () => setSelecting(true),
    exit,
    selected,
    toggle,
    members,
    applying,
    apply,
  };
}
