import { Navigate } from "react-router-dom";
import { ConfirmDialog } from "../../../components/patterns/ConfirmDialog";
import { PageState } from "../../../components/patterns/PageState";
import { Button } from "../../../components/ui/Button";
import { useTaskPage } from "../hooks/useTaskPage";
import NoAccess from "./NoAccess";
import SchedulePanel from "./SchedulePanel";
import TaskFigures from "./TaskFigures";
import TaskHeader from "./TaskHeader";
import TaskInfoPanel from "./TaskInfoPanel";
import TaskLogPanel from "./TaskLogPanel";
import styles from "./TaskPage.module.css";

function renderPastState(p: ReturnType<typeof useTaskPage>) {
  const backAction = (
    <Button size="sm" variant="default" onClick={p.handleBack}>
      ← 返回
    </Button>
  );
  if (p.snapshotStatus === "loading") {
    return <PageState status="loading" description="正在加载往期任务详情…" />;
  }
  if (p.snapshotStatus === "missing") {
    return (
      <PageState
        status="missing"
        description="这一期没有存档，看不到当时的任务详情。"
        action={backAction}
      />
    );
  }
  if (p.snapshotStatus === "error") {
    return (
      <PageState
        status="error"
        description={p.snapshotError || "往期数据取失败了，请稍后再试"}
        action={backAction}
      />
    );
  }
  return (
    <PageState
      status="empty"
      description="这一期中找不到该任务，可能当时尚未创建或已无权查看。"
      action={backAction}
    />
  );
}

export default function TaskPage() {
  const p = useTaskPage();

  if (p.isPast && (p.snapshotStatus !== "ready" || !p.task)) {
    return renderPastState(p);
  }
  if (!p.task) return <Navigate to="/board" replace />;
  if (!p.hasAccess) return <NoAccess onBack={p.handleBack} />;

  return (
    <section className={styles.page} id="view-task" data-view="task">
      <TaskHeader
        task={p.task}
        onBack={p.handleBack}
        onChangeStatus={p.canMove ? p.handleChangeStatus : undefined}
        onEdit={p.canEdit ? p.handleOpenEdit : undefined}
        onRequestDelete={
          p.canDelete ? () => p.setDeleteDialogOpen(true) : undefined
        }
      />
      <TaskFigures task={p.task} />
      <div className={styles.grid}>
        <SchedulePanel
          task={p.task}
          activities={p.activities}
          today={p.today}
          onOpenTask={p.handleOpenTask}
        />
        <TaskInfoPanel
          task={p.task}
          onOpenDocument={p.handleOpenDocument}
          onOpenDiscussion={p.handleOpenDiscussion}
          onUploadDocument={
            p.canUploadDocument ? p.handleUploadDocument : undefined
          }
          onCreateDiscussion={
            p.canCreateDiscussion ? p.handleCreateDiscussion : undefined
          }
        />
        <TaskLogPanel activities={p.activities} today={p.today} />
      </div>

      <ConfirmDialog
        open={p.deleteDialogOpen}
        onOpenChange={p.setDeleteDialogOpen}
        title="删除任务？"
        description={`确认删除“${p.task.title}”吗？删除后任务及其排期、依赖关系将永久移除，无法恢复。`}
        confirmLabel="确认删除"
        loading={p.deleting}
        onConfirm={() => void p.handleConfirmDelete()}
      />
    </section>
  );
}
