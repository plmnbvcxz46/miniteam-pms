import { ListRow } from "../../../components/patterns/ListRow";
import { Button } from "../../../components/ui/Button";
import type {
  AssignSuggestion,
  AssignSuggestionResult,
} from "../../../shared/types/reports";
import styles from "./AssignSection.module.css";

/** 一屏最多列几条建议，其余折成“还有 N 项” */
const MAX_ROWS = 3;

type ApplyItems = { taskId: number; userId: number }[];

export interface AssignState {
  /** 往期不提供建议，整块不显示 */
  past: boolean;
  result: AssignSuggestionResult | null;
  error: string;
  applying: boolean;
  /** 没有“编辑任务”权限时为 false，不显示采纳按钮 */
  canApply: boolean;
  onApply: (items: ApplyItems) => void;
}

interface RowProps {
  item: AssignSuggestion;
  applying: boolean;
  canApply: boolean;
  onApply: (items: ApplyItems) => void;
  onOpenTask: (taskId: number) => void;
}

function AssignRow({
  item,
  applying,
  canApply,
  onApply,
  onOpenTask,
}: RowProps) {
  const { task, suggested, reason } = item;
  return (
    <ListRow
      density="compact"
      title={
        <button
          type="button"
          className={styles.titleLink}
          title={reason}
          onClick={() => onOpenTask(task.id)}
        >
          {task.title}
        </button>
      }
      trailing={
        <span className={styles.trailing}>
          {suggested ? (
            <>
              <span className={styles.who} title={reason}>
                → {suggested.realName}
              </span>
              {canApply && (
                <Button
                  size="sm"
                  loading={applying}
                  onClick={() =>
                    onApply([{ taskId: task.id, userId: suggested.id }])
                  }
                >
                  采纳
                </Button>
              )}
            </>
          ) : (
            <span className={styles.manual}>需人工指派</span>
          )}
        </span>
      }
    />
  );
}

/** 今日待办下面的“待分配”：没有未分配的任务时什么也不显示 */
export default function AssignSection({
  past,
  result,
  error,
  applying,
  canApply,
  onApply,
  onOpenTask,
}: AssignState & { onOpenTask: (taskId: number) => void }) {
  if (past || error || !result || result.items.length === 0) return null;
  const items = result.items;
  const shown = items.slice(0, MAX_ROWS);
  const hidden = items.length - shown.length;
  const all: ApplyItems = items.flatMap((item) =>
    item.suggested ? [{ taskId: item.task.id, userId: item.suggested.id }] : [],
  );

  return (
    <>
      <div className={styles.head}>
        <span className={styles.label}>待分配 · {items.length}</span>
        {canApply && all.length > 1 && (
          <Button
            size="sm"
            variant="accent"
            loading={applying}
            onClick={() => onApply(all)}
          >
            全部采纳
          </Button>
        )}
      </div>
      {shown.map((item) => (
        <AssignRow
          key={item.task.id}
          item={item}
          applying={applying}
          canApply={canApply}
          onApply={onApply}
          onOpenTask={onOpenTask}
        />
      ))}
      <ListRow
        density="compact"
        title={
          <span className={styles.muted}>
            {hidden > 0 ? `还有 ${hidden} 项 · ` : ""}负载方差{" "}
            {result.varianceBefore} → {result.varianceAfter}
          </span>
        }
      />
    </>
  );
}
