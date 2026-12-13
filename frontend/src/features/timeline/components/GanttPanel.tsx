import { useEffect, useRef, useState } from "react";
import { EmptyState } from "../../../components/patterns/EmptyState";
import { Legend, type LegendItem } from "../../../components/patterns/Legend";
import { Panel } from "../../../components/patterns/Panel";
import type { Activity } from "../../../shared/types/global";
import type { TaskDetail } from "../../../shared/types/task";
import { taskToneLabel } from "../../../shared/constants/task";
import type { AxisRange } from "../../../shared/utils/date";
import type { TimelineScale } from "../hooks/useTimelinePage";
import {
  computeGanttFlags,
  type CpmResult,
  type GanttFlag,
  type TimelineForecast,
} from "../utils";
import GanttAxis from "./GanttAxis";
import GanttBody from "./GanttBody";
import { type DepHover } from "./GanttDeps";
import styles from "./GanttPanel.module.css";

const NAME_WIDTH = 180;
/** 右侧头像列 */
const OWNER_WIDTH = 48;
const MIN_DAY_WIDTH: Record<TimelineScale, number> = { week: 36, month: 16 };

const GANTT_LEGENDS: readonly LegendItem[] = (
  ["late", "doing", "todo", "wait", "done"] as const
).map((status) => ({ key: status, label: taskToneLabel[status], status }));

interface GanttPanelProps {
  tasks: TaskDetail[];
  activityMap: Record<number, Activity[]>;
  cpm: CpmResult;
  forecast: TimelineForecast;
  range: AxisRange;
  today: string;
  scale: TimelineScale;
  onOpenTask: (taskId: number) => void;
}

function GanttFlagStrip({
  flags,
  inHead = false,
}: {
  flags: GanttFlag[];
  inHead?: boolean;
}) {
  return (
    <div className={styles.flags} data-in-head={inHead ? "true" : undefined}>
      {flags.map((flag) => (
        <span
          key={flag.key}
          className={styles.flag}
          data-late={flag.late ? "true" : undefined}
          style={{ left: flag.left, width: flag.width }}
        >
          {flag.text}
        </span>
      ))}
    </div>
  );
}

export default function GanttPanel({
  tasks,
  activityMap,
  cpm,
  forecast,
  range,
  today,
  scale,
  onOpenTask,
}: GanttPanelProps) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const [available, setAvailable] = useState(0);
  const [hover, setHover] = useState<DepHover>(null);

  useEffect(() => {
    const el = scrollRef.current;
    if (!el) return;
    const observer = new ResizeObserver(() => setAvailable(el.clientWidth));
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  const days = range.end - range.start;
  const dayWidth = Math.max(
    MIN_DAY_WIDTH[scale],
    (available - NAME_WIDTH - OWNER_WIDTH) / days,
  );
  const width = Math.floor(dayWidth * days);
  const flags = computeGanttFlags({
    range,
    width,
    nameWidth: NAME_WIDTH,
    today,
    forecast,
  });

  return (
    <Panel
      variant="plain"
      title="任务"
      className={styles.panel}
      headerRight={<Legend items={GANTT_LEGENDS} />}
    >
      {tasks.length === 0 ? (
        <div className={styles.empty}>
          <EmptyState variant="compact" description="还没有排期的任务" />
        </div>
      ) : (
        <div className={styles.scrollArea} ref={scrollRef}>
          <div className={styles.chart} style={{ width: NAME_WIDTH + width + OWNER_WIDTH }}>
            <div className={styles.head}>
              <span className={styles.gutter} style={{ width: NAME_WIDTH }} />
              <GanttAxis
                range={range}
                width={width}
                today={today}
                showDays={scale === "week"}
              />
              {scale !== "week" && <GanttFlagStrip flags={flags} inHead />}
            </div>
            {scale === "week" && <GanttFlagStrip flags={flags} />}

            <GanttBody
              tasks={tasks}
              activityMap={activityMap}
              cpm={cpm}
              forecast={forecast}
              range={range}
              width={width}
              nameWidth={NAME_WIDTH}
              today={today}
              hover={hover}
              onHover={setHover}
              onOpenTask={onOpenTask}
            />
          </div>
        </div>
      )}
    </Panel>
  );
}
