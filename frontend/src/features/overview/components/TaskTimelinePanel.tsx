import type { CSSProperties } from "react";
import { Legend, type LegendItem } from "../../../components/patterns/Legend";
import { Panel } from "../../../components/patterns/Panel";
import type { TaskBar, TaskTimeline } from "../utils";
import styles from "./TaskTimelinePanel.module.css";

const LEGENDS: readonly LegendItem[] = [
  { key: "on", label: "进行中", swatch: "solid" },
  { key: "next", label: "待开始", swatch: "outline" },
  { key: "stuck", label: "阻塞", swatch: "striped" },
];

interface TaskTimelinePanelProps {
  timeline: TaskTimeline;
  /** 此刻是当天的几分之几，决定今天线在今天那一天里的位置 */
  dayProgress: number;
  onOpenTask: (taskId: number) => void;
}

export default function TaskTimelinePanel({
  timeline,
  dayProgress,
  onOpenTask,
}: TaskTimelinePanelProps) {
  const { bars, ticks, todayAt } = timeline;
  const at = Math.min(100, todayAt + dayProgress * timeline.dayWidth);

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
          <div
            className={styles.todayLine}
            aria-hidden="true"
            style={{ "--at": at / 100 } as CSSProperties}
          />
          {bars.length === 0 && (
            <div className={styles.empty}>还没有排期的任务</div>
          )}
          {bars.map((bar: TaskBar) => (
            <div key={bar.id} className={styles.row}>
              <span className={styles.who} title={bar.title}>
                {bar.title}
              </span>
              <div className={styles.lane}>
                <button
                  type="button"
                  className={styles.bar}
                  data-tone={bar.tone}
                  title={`${bar.title}：${bar.planStart} 至 ${bar.dueDate}`}
                  style={
                    {
                      left: `${bar.left}%`,
                      width: `${bar.width}%`,
                      "--fill": bar.tone === "next" ? 0 : bar.progress,
                    } as CSSProperties
                  }
                  onClick={() => onOpenTask(bar.id)}
                >
                  <span className={styles.barLabel}>
                    {Math.round(bar.progress * 100)}%
                  </span>
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </Panel>
  );
}
