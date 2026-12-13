import { Fragment, type PointerEvent, type ReactNode } from "react";
import { taskStatusLabel } from "../../../shared/constants/task";
import { TaskCard } from "../../../components/patterns/TaskCard";
import type { TaskStatus } from "../../../shared/types/global";
import type { TaskDetail } from "../../../shared/types/task";
import type { CardDrag, DropTarget } from "../hooks/useCardDrag";
import styles from "./BoardColumn.module.css";

interface BoardColumnProps {
  status: TaskStatus;
  tasks: TaskDetail[];
  isPast: boolean;
  drag: CardDrag | null;
  isDimmed: (task: TaskDetail) => boolean;
  /** 没有权限改状态的卡片不能拖，只能点开看 */
  canMove: (task: TaskDetail) => boolean;
  freshTaskId: number | null;
  onPressCard: (
    e: PointerEvent<HTMLElement>,
    taskId: number,
    target: DropTarget,
  ) => void;
  onOpenTask: (taskId: number) => void;
  /** 批量指派模式下已勾选的任务，不传表示不在该模式 */
  selectedIds?: number[];
  /** 卡片列表下方的内容，例如“因此受阻” */
  children?: ReactNode;
}

export default function BoardColumn({
  status,
  tasks,
  isPast,
  drag,
  isDimmed,
  canMove,
  freshTaskId,
  onPressCard,
  onOpenTask,
  selectedIds,
  children,
}: BoardColumnProps) {
  const visible = tasks.filter((task) => task.id !== drag?.taskId);
  const placeholderIndex =
    drag?.target.status === status ? drag.target.index : -1;
  const placeholder = drag && (
    <div className={styles.placeholder} style={{ height: drag.height }} />
  );

  return (
    <section className={styles.column} data-status={status}>
      <header className={styles.header}>
        <span className={styles.count}>{String(tasks.length).padStart(2, "0")}</span>
        <h2 className={styles.title}>{taskStatusLabel[status]}</h2>
      </header>
      <div className={styles.drop} data-drop-zone="true" data-status={status}>
        {visible.map((task, index) => {
          const locked = isPast || !canMove(task);
          const selecting = selectedIds !== undefined;
          return (
            <Fragment key={task.id}>
              {index === placeholderIndex && placeholder}
              <TaskCard
                task={task}
                dimmed={isDimmed(task)}
                fresh={task.id === freshTaskId}
                locked={locked}
                boardDragging={drag !== null}
                selected={
                  selecting ? selectedIds.includes(task.id) : undefined
                }
                onPointerDown={
                  !locked && !selecting
                    ? (e) => onPressCard(e, task.id, { status, index })
                    : undefined
                }
                onClick={() => onOpenTask(task.id)}
              />
            </Fragment>
          );
        })}
        {placeholderIndex >= visible.length && placeholder}
      </div>
      {children}
    </section>
  );
}
