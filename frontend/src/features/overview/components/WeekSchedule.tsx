import { Legend } from "../../../components/patterns/Legend";
import { Panel } from "../../../components/patterns/Panel";
import { Avatar } from "../../../components/ui/Avatar";
import { Button } from "../../../components/ui/Button";
import { taskToneLabel } from "../../../shared/constants/task";
import type { WeekRow, WeekSchedule as WeekScheduleData } from "../weekSchedule";
import styles from "./WeekSchedule.module.css";

const LEGEND = (["late", "doing", "todo", "wait"] as const).map((status) => ({
  key: status,
  label: taskToneLabel[status],
  status,
}));

interface WeekScheduleProps {
  schedule: WeekScheduleData;
  /** 有分配建议且有权限时传，显示“全部采纳” */
  onApplyAll?: (items: { taskId: number; userId: number }[]) => void;
  applying?: boolean;
  onOpenTask: (taskId: number) => void;
}

function RowOwner({ row }: { row: WeekRow }) {
  if (row.assignee) return <Avatar size="sm" name={row.assignee} label={`负责人 ${row.assignee}`} />;
  if (row.suggested) {
    return <Avatar size="sm" open name={row.suggested.name} label={`建议 ${row.suggested.name}`} />;
  }
  return <Avatar size="sm" open label="未分配" />;
}

function ScheduleRow({ row, onOpenTask }: { row: WeekRow; onOpenTask: (id: number) => void }) {
  return (
    <button
      type="button"
      className={styles.row}
      data-tone={row.tone}
      onClick={() => onOpenTask(row.id)}
      aria-label={`${row.title}，${taskToneLabel[row.tone]}`}
    >
      <span className={styles.name}>
        <span className={styles.key} title={row.critical ? "关键路径" : undefined}>
          {row.critical ? "◆" : ""}
        </span>
        {row.title}
      </span>
      <span className={styles.lane}>
        <span
          className={styles.bar}
          data-cut-start={row.cutStart ? "true" : undefined}
          data-cut-end={row.cutEnd ? "true" : undefined}
          style={{ left: `${row.left}%`, width: `${row.width}%` }}
        >
          {row.tone === "doing" && (
            <span className={styles.fill} style={{ width: `${row.progress}%` }} />
          )}
        </span>
      </span>
      <RowOwner row={row} />
    </button>
  );
}

/** 本周排期：周一到周五五列，今天的列头深绿，每个任务一行胶囊条 */
export function WeekSchedule({ schedule, onApplyAll, applying, onOpenTask }: WeekScheduleProps) {
  const pending = schedule.rows.flatMap((row) =>
    row.suggested ? [{ taskId: row.suggested.taskId, userId: row.suggested.userId }] : [],
  );

  return (
    <Panel
      title="本周"
      className={styles.panel}
      headerRight={
        <>
          <Legend items={LEGEND} />
          {onApplyAll && pending.length > 0 && (
            <Button variant="primary" size="sm" loading={applying} onClick={() => onApplyAll(pending)}>
              全部采纳
            </Button>
          )}
        </>
      }
    >
      <div className={styles.grid}>
        <div className={styles.head}>
          <span />
          <span className={styles.days}>
            {schedule.days.map((day) => (
              <span key={day.date} className={styles.day} data-today={day.isToday ? "true" : undefined}>
                {day.label}
              </span>
            ))}
          </span>
          <span />
        </div>
        <div className={styles.body}>
          <div className={styles.bodyInner}>
            <span className={styles.columns} aria-hidden="true">
              {schedule.days.map((day) => (
                <span key={day.date} className={styles.column} data-today={day.isToday ? "true" : undefined} />
              ))}
            </span>
            {schedule.rows.map((row) => (
              <ScheduleRow key={row.id} row={row} onOpenTask={onOpenTask} />
            ))}
            {schedule.rows.length === 0 && <p className={styles.empty}>本周没有排期</p>}
          </div>
        </div>
      </div>
    </Panel>
  );
}
