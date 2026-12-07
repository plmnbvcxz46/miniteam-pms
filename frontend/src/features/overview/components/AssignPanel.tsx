import { ListRow } from "../../../components/patterns/ListRow";
import { Panel } from "../../../components/patterns/Panel";
import { Button } from "../../../components/ui/Button";
import type {
  AssignSuggestion,
  AssignSuggestionResult,
} from "../../../shared/types/reports";
import { pad2 } from "../../../shared/utils/date";
import styles from "./AssignPanel.module.css";

const MAX_ROWS = 3;

type ApplyItems = { taskId: number; userId: number }[];

interface AssignPanelProps {
  /** 往期不提供建议 */
  past: boolean;
  result: AssignSuggestionResult | null;
  error: string;
  applying: boolean;
  /** 没有“编辑任务”权限时为 false，不显示采纳按钮 */
  canApply: boolean;
  onApply: (items: ApplyItems) => void;
  onOpenTask: (taskId: number) => void;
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

function noteOf(
  past: boolean,
  error: string,
  result: AssignSuggestionResult | null,
): string | null {
  if (past) return "往期不提供分配建议";
  if (error) return error;
  if (!result) return "正在计算…";
  return result.items.length === 0 ? "没有待分配的任务" : null;
}

export default function AssignPanel({
  past,
  result,
  error,
  applying,
  canApply,
  onApply,
  onOpenTask,
}: AssignPanelProps) {
  const items = result?.items ?? [];
  const shown = items.slice(0, MAX_ROWS);
  const hidden = items.length - shown.length;
  const note = noteOf(past, error, result);
  const all: ApplyItems = items.flatMap((item) =>
    item.suggested ? [{ taskId: item.task.id, userId: item.suggested.id }] : [],
  );

  return (
    <Panel
      variant="flat"
      kicker="// ASSIGN"
      title="分配建议"
      scrollable
      className={styles.panel}
      headerRight={
        <>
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
          <span className={styles.count}>{pad2(items.length)}</span>
        </>
      }
    >
      <div className={styles.list}>
        {note && (
          <ListRow
            density="compact"
            title={<span className={styles.mutedText}>{note}</span>}
          />
        )}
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
        {result && items.length > 0 && (
          <ListRow
            density="compact"
            title={
              <span className={styles.mutedText}>
                {hidden > 0 ? `还有 ${hidden} 项 · ` : ""}负载方差{" "}
                {result.varianceBefore} → {result.varianceAfter}
              </span>
            }
          />
        )}
      </div>
    </Panel>
  );
}
