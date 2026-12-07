import type { CSSProperties, KeyboardEvent, PointerEvent } from "react";
import { TaskBar } from "../../../components/patterns/TaskBar";
import { Badge } from "../../../components/ui/Badge";
import type { Activity } from "../../../shared/types/global";
import type { TaskDetail } from "../../../shared/types/task";
import { formatMonthDay } from "../../../shared/utils/date";
import styles from "./TaskCard.module.css";

interface TaskCardProps {
  task: TaskDetail;
  today: string;
  activities?: Activity[];
  dimmed?: boolean;
  fresh?: boolean;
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

function priorityTone(label: string): "high" | "medium" | "low" {
  if (label === "高") return "high";
  if (label === "中") return "medium";
  return "low";
}

function CardDue({ task, today }: { task: TaskDetail; today: string }) {
  if (task.overdueDays > 0) {
    return (
      <Badge variant="accent" size="sm">
        逾期 {task.overdueDays} 天
      </Badge>
    );
  }
  if (task.status !== "DONE" && task.dueDate === today) {
    return <span className={styles.dueToday}>今天</span>;
  }
  const date = task.actualEnd ?? task.dueDate;
  return <span className={styles.dueText}>{date ? formatMonthDay(date) : "—"}</span>;
}

function CardTag({
  task,
  selected,
}: {
  task: TaskDetail;
  selected?: boolean;
}) {
  if (task.critical) {
    return (
      <Badge variant="solid" size="sm">
        ■ 关键路径
      </Badge>
    );
  }
  return (
    <span className={styles.tag}>
      {selected !== undefined && (selected ? "☑ " : "☐ ")}T-{task.taskNo}
    </span>
  );
}

export default function TaskCard({
  task,
  today,
  activities = [],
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
  const { label, score } = task.priority;
  const interactive = !floating && Boolean(onClick);

  const handleKeyDown = (e: KeyboardEvent<HTMLElement>) => {
    if (!interactive) return;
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
      data-drag-card="true"
      data-status={task.status}
      data-critical={task.critical ? "true" : undefined}
      data-dimmed={dimmed ? "true" : undefined}
      data-fresh={fresh ? "true" : undefined}
      data-locked={locked ? "true" : undefined}
      data-lifted={lifted ? "true" : undefined}
      data-floating={floating ? "true" : undefined}
      data-board-dragging={boardDragging ? "true" : undefined}
      data-selectable={selected !== undefined ? "true" : undefined}
      data-selected={selected ? "true" : undefined}
      style={style}
      onPointerDown={onPointerDown}
      onClick={onClick}
      onKeyDown={interactive ? handleKeyDown : undefined}
    >
      <div className={styles.top}>
        <CardTag task={task} selected={selected} />
        {task.status !== "DONE" && (
          <span
            className={styles.score}
            data-level={priorityTone(label)}
            title={`优先级得分 ${score}`}
          >
            {label}
            <small>{score}</small>
          </span>
        )}
      </div>

      <span className={styles.title}>{task.title}</span>

      {task.status === "DOING" && (
        <TaskBar
          task={task}
          today={today}
          activities={activities}
          variant="compact"
          title={`进度 ${task.progress}%`}
        />
      )}

      <div className={styles.meta}>
        <span className={styles.assignee}>
          {task.assignee?.realName ?? "未分配"}
        </span>
        <CardDue task={task} today={today} />
      </div>
    </article>
  );
}
