import { createPortal } from "react-dom";
import { TaskCard } from "../../../components/patterns/TaskCard";
import { useBoardPage } from "../hooks/useBoardPage";
import BatchAssignBar from "./BatchAssignBar";
import BlockedBy from "./BlockedBy";
import BoardColumn from "./BoardColumn";
import BoardHeader from "./BoardHeader";
import styles from "./BoardPage.module.css";

function DragGhost({ b }: { b: ReturnType<typeof useBoardPage> }) {
  if (!b.drag) return null;
  const task = b.taskMap[b.drag.taskId];
  if (!task) return null;
  return createPortal(
    <TaskCard
      task={task}
      lifted
      floating
      style={{ left: b.drag.left, top: b.drag.top, width: b.drag.width }}
    />,
    document.body,
  );
}

export default function BoardPage() {
  const b = useBoardPage();

  return (
    <section className={styles.page} id="view-board" data-view="board">
      <BoardHeader
        total={b.total}
        parts={b.parts}
        filter={b.filter}
        onChangeFilter={b.setFilter}
        onCreateTask={b.handleCreateTask}
        onBatchAssign={b.batch.selecting ? undefined : b.handleBatchAssign}
      />

      {b.batch.selecting && (
        <BatchAssignBar
          count={b.batch.selected.length}
          members={b.batch.members}
          applying={b.batch.applying}
          onApply={b.batch.apply}
          onCancel={b.batch.exit}
        />
      )}

      <div className={styles.scrollX}>
        <div className={styles.board} id="board">
          {b.columns.map(({ status, tasks }) => (
            <BoardColumn
              key={status}
              status={status}
              tasks={tasks}
              isPast={b.isPast}
              drag={b.drag}
              isDimmed={b.isDimmed}
              canMove={b.canMove}
              freshTaskId={b.freshTaskId}
              selectedIds={b.batch.selecting ? b.batch.selected : undefined}
              onPressCard={b.handlePress}
              onOpenTask={b.handleOpenTask}
            >
              {status === "BLOCKED" && (
                <BlockedBy
                  tasks={b.blockedTasks}
                  onOpenTask={b.handleOpenTask}
                />
              )}
            </BoardColumn>
          ))}
        </div>
      </div>

      <DragGhost b={b} />
    </section>
  );
}
