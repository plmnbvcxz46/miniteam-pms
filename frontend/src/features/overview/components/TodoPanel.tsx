import { EmptyState } from "../../../components/patterns/EmptyState";
import { ListRow } from "../../../components/patterns/ListRow";
import { Panel } from "../../../components/patterns/Panel";
import { Badge, type BadgeVariant } from "../../../components/ui/Badge";
import { taskStatusKey } from "../../../shared/constants/task";
import type { AssignSuggestionResult } from "../../../shared/types/reports";
import { pad2 } from "../../../shared/utils/date";
import type { TodoRow } from "../utils";
import AssignSection, { type AssignState } from "./AssignSection";
import styles from "./TodoPanel.module.css";

interface TodoPanelProps {
  todos: TodoRow[];
  total: number;
  assign: AssignState & { result: AssignSuggestionResult | null };
  onOpenTask: (taskId: number) => void;
}

/** 逾期用橙色提醒，今天到期用墨底，其余只描边 */
const TAG_VARIANT: Record<TodoRow["tone"], BadgeVariant> = {
  late: "accent",
  now: "solid",
  "": "outline",
};

function TodoRowView({
  row,
  onOpenTask,
}: {
  row: TodoRow;
  onOpenTask: (taskId: number) => void;
}) {
  const statusKey = row.status ? taskStatusKey[row.status] : undefined;
  return (
    <ListRow
      density="compact"
      tone={row.tone === "late" ? "alert" : "default"}
      onClick={() => onOpenTask(row.id)}
      accessibleTitle={row.title}
      className={styles.row}
      leading={
        <span
          className={styles.statusKey}
          data-status={statusKey || undefined}
          aria-hidden="true"
        />
      }
      title={row.title}
      trailing={
        <Badge variant={TAG_VARIANT[row.tone]} size="sm">
          {row.tag}
        </Badge>
      }
    />
  );
}

export default function TodoPanel({
  todos,
  total,
  assign,
  onOpenTask,
}: TodoPanelProps) {
  const hasSuggestions = (assign.result?.items.length ?? 0) > 0;
  const overflow = total - todos.length;

  return (
    <Panel
      variant="flat"
      kicker="// TODAY"
      title="今日待办"
      scrollable
      className={styles.panel}
      headerRight={<span className={styles.count}>{pad2(total)}</span>}
    >
      <div className={styles.list}>
        {(todos.length > 0 || overflow > 0) && (
          <div className={styles.todos}>
            {todos.map((row) => (
              <TodoRowView key={row.id} row={row} onOpenTask={onOpenTask} />
            ))}
            {overflow > 0 && <p className={styles.note}>还有 {overflow} 项…</p>}
          </div>
        )}
        {total === 0 && !hasSuggestions && (
          <div className={styles.empty}>
            <EmptyState variant="compact" description="今日无待办任务" />
          </div>
        )}
        <AssignSection {...assign} onOpenTask={onOpenTask} />
      </div>
    </Panel>
  );
}
