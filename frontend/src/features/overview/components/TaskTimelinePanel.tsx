import { Legend, type LegendItem } from "../../../components/patterns/Legend";
import { Panel } from "../../../components/patterns/Panel";
import { TaskBar } from "../../../components/patterns/TaskBar";
import type { Activity } from "../../../shared/types/global";
import type { TaskTimeline } from "../utils";
import styles from "./TaskTimelinePanel.module.css";

const LEGENDS: readonly LegendItem[] = [
  { key: "inProgress", label: "已进行", swatch: "solid" },
  { key: "planned", label: "计划", swatch: "outline" },
  { key: "done", label: "已完成", swatch: "dashed" },
  { key: "blocked", label: "阻塞 / 逾期", swatch: "striped" },
];

interface TaskTimelinePanelProps {
  timeline: TaskTimeline;
  today: string;
  activityMap: Record<number, Activity[]>;
  onOpenTask: (taskId: number) => void;
}

export default function TaskTimelinePanel({
  timeline,
  today,
  activityMap,
  onOpenTask,
}: TaskTimelinePanelProps) {
  const { tasks, range, ticks } = timeline;

  return (
    <Panel
      variant="default"
      kicker="// TIMELINE"
      title="近期任务"
      className={styles.panel}
      headerRight={<Legend items={LEGENDS} />}
    >
      <div className={styles.chart}>
        <div className={styles.axis}>
          <span className={styles.gutter} />
          <div className={styles.ticks}>
            {ticks.map((tick) => (
              <span
                key={tick.label}
                className={styles.tick}
                style={{ left: `${tick.left}%` }}
              >
                {tick.label}
              </span>
            ))}
          </div>
        </div>

        <div className={styles.rows}>
          {tasks.length === 0 && (
            <div className={styles.empty}>还没有排期的任务</div>
          )}
          {tasks.map((task) => (
            <div key={task.id} className={styles.row}>
              <button
                type="button"
                className={styles.who}
                title={task.title}
                onClick={() => onOpenTask(task.id)}
              >
                {task.title}
              </button>
              <div className={styles.lane}>
                <TaskBar
                  task={task}
                  today={today}
                  activities={activityMap[task.id]}
                  range={range}
                  variant="gantt"
                />
              </div>
            </div>
          ))}
        </div>
      </div>
    </Panel>
  );
}
