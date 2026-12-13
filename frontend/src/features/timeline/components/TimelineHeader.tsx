import { PageHeader } from "../../../components/patterns/PageHeader";
import { Badge } from "../../../components/ui/Badge";
import { Button } from "../../../components/ui/Button";
import { ToggleGroup, ToggleGroupItem } from "../../../components/ui/ToggleGroup";
import { formatDayLabel } from "../../../shared/utils/date";
import type { TimelineScale } from "../hooks/useTimelinePage";
import styles from "./TimelineHeader.module.css";

const SCALES: { key: TimelineScale; label: string }[] = [
  { key: "week", label: "按周" },
  { key: "month", label: "按月" },
];

interface TimelineHeaderProps {
  /** yyyy-MM-dd，计划完工日 */
  plannedEnd: string;
  /** yyyy-MM-dd，预测完工日；还算不出来时为空 */
  predictedEnd: string | null;
  /** 预测比计划晚的天数，提前为负 */
  delayDays: number;
  scale: TimelineScale;
  onChangeScale: (scale: TimelineScale) => void;
  onCreateTask?: () => void;
}

export default function TimelineHeader({
  plannedEnd,
  predictedEnd,
  delayDays,
  scale,
  onChangeScale,
  onCreateTask,
}: TimelineHeaderProps) {
  return (
    <PageHeader
      title="时间线"
      label="计划"
      figure={formatDayLabel(plannedEnd)}
      aside={
        predictedEnd && (
          <div className={styles.forecast}>
            <span className={styles.forecastLabel}>预测</span>
            <span className={styles.forecastValue}>
              {formatDayLabel(predictedEnd)}
              {delayDays !== 0 && (
                <Badge variant="accent" size="sm">
                  {delayDays > 0 ? `+${delayDays}` : delayDays}
                </Badge>
              )}
            </span>
          </div>
        )
      }
      toolbar={
        <>
          <ToggleGroup
            type="single"
            variant="segmented"
            aria-label="刻度"
            value={scale}
            onValueChange={(next) => {
              if (next) onChangeScale(next as TimelineScale);
            }}
          >
            {SCALES.map((item) => (
              <ToggleGroupItem key={item.key} value={item.key}>
                {item.label}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
          <span className={styles.spacer} />
          {onCreateTask && (
            <Button variant="primary" onClick={onCreateTask}>
              新建任务
            </Button>
          )}
        </>
      }
    />
  );
}
