import { useState } from "react";
import { useLocation, useNavigate, useSearchParams, type NavigateFunction } from "react-router-dom";
import { useToast } from "../../../components/patterns/ToastHost";
import type { TaskStatus } from "../../../shared/types/global";
import { useAccess } from "../../../stores/access/useAccess";
import { useIssue } from "../../../stores/issue/useIssue";
import { useTaskStore } from "../../../stores/task/taskStore";

function createTaskNav(
  navigate: NavigateFunction,
  openedDirectly: boolean,
  taskId: number | undefined,
  canUploadDocument: boolean,
  canCreateDiscussion: boolean,
) {
  return {
    handleBack: () => {
      if (openedDirectly) navigate("/board");
      else navigate(-1);
    },
    handleOpenTask: (id: number) =>
      navigate(`/board/task?id=${id}`, { replace: true }),
    handleOpenDocument: (id: number) => navigate(`/documents?id=${id}`),
    handleOpenDiscussion: (id: number) =>
      navigate(`/collab?discussionId=${id}`),
    handleUploadDocument: () => {
      if (taskId !== undefined && canUploadDocument) {
        navigate("/documents", { state: { uploadTaskId: taskId } });
      }
    },
    handleCreateDiscussion: () => {
      if (taskId !== undefined && canCreateDiscussion) {
        navigate("/collab", { state: { newDiscussionTaskId: taskId } });
      }
    },
  };
}

export function useTaskPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const toast = useToast();
  const access = useAccess();
  const { today, isPast } = useIssue();
  const store = useTaskStore();

  const [openedDirectly] = useState(location.key === "default");
  const [deleteDialogOpen, setDeleteDialogOpen] = useState(false);
  const [deleting, setDeleting] = useState(false);

  const task = store.taskMap[Number(searchParams.get("id"))];
  const canUploadDocument =
    Boolean(task) &&
    access.permissions.canEditDoc &&
    !isPast &&
    !access.isArchived &&
    task.status !== "DONE";
  const canCreateDiscussion = Boolean(task) && !isPast && !access.isArchived;

  const handleChangeStatus = async (status: TaskStatus) => {
    if (!task || status === task.status) return;
    const blocked = await store.moveTask(task.id, status, 0);
    if (blocked) toast(blocked, { tone: "danger" });
  };

  const handleConfirmDelete = async () => {
    if (!task || deleting) return;
    setDeleting(true);
    const blocked = await store.deleteTask(task.id);
    setDeleting(false);
    setDeleteDialogOpen(false);
    if (blocked) toast(blocked, { tone: "danger" });
  };

  return {
    task,
    today,
    isPast,
    snapshotStatus: store.snapshotStatus,
    snapshotError: store.snapshotError,
    activities: task ? store.activityMap[task.id] ?? [] : [],
    hasAccess: task ? access.canViewTask(task) : false,
    canMove: task ? access.canMoveTask(task) : false,
    canEdit: access.canEditTask,
    canDelete: access.canDeleteTask,
    canUploadDocument,
    canCreateDiscussion,
    deleteDialogOpen,
    setDeleteDialogOpen,
    deleting,
    handleChangeStatus,
    handleConfirmDelete,
    handleOpenEdit: () => {
      if (task) store.openTaskForm(task.id);
    },
    ...createTaskNav(
      navigate,
      openedDirectly,
      task?.id,
      canUploadDocument,
      canCreateDiscussion,
    ),
  };
}
