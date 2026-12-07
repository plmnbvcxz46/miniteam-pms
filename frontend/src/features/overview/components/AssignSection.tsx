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

/** 建议人 + 行内“采纳”；没有合适人选时只提示需人工指派 */
function AssignTrailing({
  item,
  applying,
  canApply,
  onApply,
}: Omit<RowProps, "onOpenTask">) {
  const { task, suggested, reason } = item;
  if (!suggested) return <span className={styles.manual}>需人工指派</span>;
  return (
    <span className={styles.trailing}>
      <span className={styles.who} title={reason}>
        <span className={styles.arrow} aria-hidden="true">
          →
        </span>
        <span className={styles.name}>{suggested.realName}</span>
      </span>
      {canApply && (
        <Button
          variant="link"
          size="sm"
          loading={applying}
          aria-label={`采纳：把“${task.title}”指派给 ${suggested.realName}`}
          onClick={() => onApply([{ taskId: task.id, userId: suggested.id }])}
        >
          采纳
        </Button>
      )}
    </span>
  );
}

function AssignRow({ item, onOpenTask, ...rest }: RowProps) {
  return (
    <ListRow
      density="compact"
      className={styles.row}
      title={
        <button
          type="button"
          className={styles.titleLink}
          title={item.reason || item.task.title}
          onClick={() => onOpenTask(item.task.id)}
        >
          {item.task.title}
        </button>
      }
      trailing={<AssignTrailing item={item} {...rest} />}
    />
  );
}

interface HeadProps {
  count: number;
  variance: string;
  applyAll: ApplyItems;
  applying: boolean;
  canApply: boolean;
  onApply: (items: ApplyItems) => void;
}

/** 小标题 + 负载方差变化，右侧“全部采纳” */
function AssignHead({
  count,
  variance,
  applyAll,
  applying,
  canApply,
  onApply,
}: HeadProps) {
  return (
    <div className={styles.head}>
      <div className={styles.headText}>
        <span className={styles.label}>待分配 · {count}</span>
        <span className={styles.variance}>{variance}</span>
      </div>
      {canApply && applyAll.length > 1 && (
        <Button
          size="sm"
          variant="primary"
          loading={applying}
          onClick={() => onApply(applyAll)}
        >
          全部采纳
        </Button>
      )}
    </div>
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
    <section className={styles.section} aria-label="待分配">
      <AssignHead
        count={items.length}
        variance={`负载方差 ${result.varianceBefore} → ${result.varianceAfter}`}
        applyAll={all}
        applying={applying}
        canApply={canApply}
        onApply={onApply}
      />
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
      {hidden > 0 && <p className={styles.note}>还有 {hidden} 项…</p>}
    </section>
  );
}
