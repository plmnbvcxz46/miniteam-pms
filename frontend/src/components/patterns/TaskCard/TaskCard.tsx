import type { CSSProperties, KeyboardEvent, PointerEvent } from "react";
import { getTaskTone, taskToneLabel, type TaskTone } from "../../../shared/constants/task";
import type { TaskDetail } from "../../../shared/types/task";
import { formatDayLabel } from "../../../shared/utils/date";
import { Avatar } from "../../ui/Avatar";
import { Progress } from "../../ui/Progress";
import styles from "./TaskCard.module.css";

export interface TaskCardProps {
  task: TaskDetail;
  dimmed?: boolean;
  /** 刚新建或刚移动过，短暂描边提示 */
  fresh?: boolean;
  /** 不能拖，只能点开 */
  locked?: boolean;
  lifted?: boolean;
  floating?: boolean;
  boardDragging?: boolean;
  /** 批量指派模式：undefined 不在选择模式，否则表示是否已勾选 */
  selected?: boolean;
  style?: CSSProperties;
  onPointerDown?: (e: PointerEvent<HTMLElement>) => void;
  onClick?: () => void;
}

/** 还没完成的第一个前置任务名，阻塞卡显示“← 名称” */
function waitingFor(task: TaskDetail): string | null {
  if (task.status !== "BLOCKED") return null;
  return task.predecessors.find((dep) => dep.status !== "DONE")?.task.title ?? null;
}

/** 卡片第二行：进行中的进度、阻塞的前置任务、逾期天数 */
function CardDetail({ task, tone }: { task: TaskDetail; tone: TaskTone }) {
  const waiting = waitingFor(task);
  return (
    <>
        {task.status === "DOING" && (
          <div className={styles.progress}>
            <Progress
              value={task.progress}
              tone={tone === "late" ? undefined : "accent"}
              surface={tone === "late" ? "inverse" : undefined}
              aria-label={`进度 ${task.progress}%`}
            />
            <span>{task.progress}%</span>
          </div>
        )}

        {waiting && (
          <span className={styles.waiting}>
            <span aria-hidden="true">←</span>
            {waiting}
          </span>
        )}

        {tone === "late" && (
          <div className={styles.late}>
            <span>逾期</span>
            <b>{task.overdueDays}</b>
            <span>天</span>
          </div>
        )}
    </>
  );
}

/**
 * 任务卡：头像、任务名、◆、日期；进行中带进度条，阻塞带前置任务，逾期带大号天数。
 * 外观按显示状态：逾期深绿反白、进行中浅灰绿、待开始白底、阻塞虚线、已完成透明
 */
export function TaskCard({
  task,
  dimmed = false,
  fresh = false,
  locked = false,
  lifted = false,
  floating = false,
  boardDragging = false,
  selected,
  style,
  onPointerDown,
  onClick,
}: TaskCardProps) {
  const tone = getTaskTone(task);
  const interactive = !floating && Boolean(onClick);
  const date = task.status === "DONE" ? (task.actualEnd ?? task.dueDate) : task.dueDate;

  const handleKeyDown = (e: KeyboardEvent<HTMLElement>) => {
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      onClick?.();
    }
  };

  return (
    <article
      className={styles.card}
      role={interactive ? "button" : undefined}
      tabIndex={interactive ? 0 : undefined}
      aria-label={`${task.title}，${taskToneLabel[tone]}`}
      data-drag-card="true"
      data-tone={tone}
      data-dimmed={dimmed ? "true" : undefined}
      data-fresh={fresh ? "true" : undefined}
      data-locked={locked ? "true" : undefined}
      data-lifted={lifted ? "true" : undefined}
      data-floating={floating ? "true" : undefined}
      data-board-dragging={boardDragging ? "true" : undefined}
      data-selected={selected ? "true" : undefined}
      style={style}
      onPointerDown={onPointerDown}
      onClick={onClick}
      onKeyDown={interactive ? handleKeyDown : undefined}
    >
      <div className={styles.top}>
        {selected !== undefined && (
          <span className={styles.check} aria-hidden="true" data-checked={selected ? "true" : undefined} />
        )}
        <Avatar
          name={task.assignee?.realName}
          open={!task.assignee}
          label={task.assignee ? `负责人 ${task.assignee.realName}` : "未分配"}
        />
        <b className={styles.title}>{task.title}</b>
        {task.critical && (
          <span className={styles.key} title="关键路径">
            ◆
          </span>
        )}
        {date && <b className={styles.date}>{formatDayLabel(date)}</b>}
      </div>

      <CardDetail task={task} tone={tone} />
    </article>
  );
}
