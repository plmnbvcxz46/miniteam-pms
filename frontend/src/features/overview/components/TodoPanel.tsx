import { ListRow } from "../../../components/patterns/ListRow";
import { Panel } from "../../../components/patterns/Panel";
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
      leading={<span className={styles.statusKey} data-status={statusKey} />}
      title={row.title}
      trailing={
        <span className={styles.tag} data-tone={row.tone || undefined}>
          {row.tag}
        </span>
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
        {todos.map((row) => (
          <TodoRowView key={row.id} row={row} onOpenTask={onOpenTask} />
        ))}
        {overflow > 0 && (
          <ListRow
            density="compact"
            title={
              <span className={styles.mutedText}>还有 {overflow} 项…</span>
            }
          />
        )}
        {total === 0 && !hasSuggestions && (
          <ListRow
            density="compact"
            title={<span className={styles.mutedText}>今日无待办任务</span>}
          />
        )}
        <AssignSection {...assign} onOpenTask={onOpenTask} />
      </div>
    </Panel>
  );
}
