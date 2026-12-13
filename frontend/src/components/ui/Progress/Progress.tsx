import type { ComponentPropsWithRef } from "react";
import { Progress as RadixProgress } from "radix-ui";
import styles from "./Progress.module.css";

export type ProgressVariant = "bar" | "stack" | "segmented" | "dual";
export type ProgressTone = "default" | "accent" | "warning";
export type ProgressSurface = "default" | "inverse";
export type ProgressSegmentState = "past" | "today" | "future";

/** stack 的一段：ink 墨黑、accent 深绿、open 白底描边 */
export interface ProgressPart {
  key: string;
  label: string;
  value: number;
  tone: "ink" | "accent" | "open";
}

export interface ProgressSegment {
  key: string;
  state: ProgressSegmentState;
  title?: string;
}

export interface ProgressProps
  extends Omit<
    ComponentPropsWithRef<typeof RadixProgress.Root>,
    "asChild" | "children" | "value"
  > {
  value: number;
  max?: number;
  variant?: ProgressVariant;
  tone?: ProgressTone;
  /** 底色：default（浅底）| inverse（深绿块上） */
  surface?: ProgressSurface;
  striped?: boolean;
  thresholdPercent?: number;
  secondaryValue?: number;
  segments?: ProgressSegment[];
  /** stack 的各段，段宽按 value 比例 */
  parts?: ProgressPart[];
  totalSegments?: number;
  /** 可选固定单格宽度（px），不传则撑满容器均分 */
  segmentWidth?: number;
}

function clampPercent(val: number, max: number): number {
  return max <= 0 ? 0 : Math.min(100, Math.max(0, (val / max) * 100));
}

function buildSegments(
  segments: ProgressSegment[] | undefined,
  totalSegments: number,
  primaryPercent: number,
): ProgressSegment[] {
  if (segments) return segments;
  const count = Math.max(1, totalSegments);
  return Array.from({ length: count }, (_, idx) => {
    const ratio = ((idx + 1) / count) * 100;
    const prevRatio = (idx / count) * 100;
    const state: ProgressSegmentState =
      primaryPercent >= ratio
        ? "past"
        : primaryPercent > prevRatio
          ? "today"
          : "future";
    return { key: `seg-${idx}`, state };
  });
}

function ProgressTracks(props: {
  variant: ProgressVariant;
  primaryPercent: number;
  secondaryPercent: number;
  thresholdPercent?: number;
  segments: ProgressSegment[];
  parts: ProgressPart[];
  segmentWidth?: number;
}) {
  if (props.variant === "stack") {
    return (
      <div className={styles.stack}>
        {props.parts
          .filter((part) => part.value > 0)
          .map((part) => (
            <span
              key={part.key}
              title={`${part.label} ${part.value}`}
              data-tone={part.tone}
              className={styles.part}
              style={{ flexGrow: part.value }}
            />
          ))}
      </div>
    );
  }
  if (props.variant === "dual") {
    return (
      <div className={styles.dualTrack}>
        <span
          className={styles.secondaryFill}
          style={{ width: `${props.secondaryPercent}%` }}
          aria-hidden="true"
        />
        <RadixProgress.Indicator
          className={styles.dualIndicator}
          style={{ width: `${props.primaryPercent}%` }}
        />
      </div>
    );
  }
  if (props.variant === "segmented") {
    return (
      <div
        className={styles.segmentGrid}
        style={
          props.segmentWidth != null
            ? { gridAutoColumns: `${props.segmentWidth}px` }
            : undefined
        }
      >
        {props.segments.map((seg) => (
          <span
            key={seg.key}
            title={seg.title}
            data-seg-state={seg.state}
            className={styles.segmentCell}
          />
        ))}
      </div>
    );
  }
  return (
    <div className={styles.barTrack}>
      <RadixProgress.Indicator className={styles.indicator} style={{ width: `${props.primaryPercent}%` }} />
      {props.thresholdPercent != null && (
        <span
          className={styles.thresholdLine}
          style={{ left: `${Math.min(100, Math.max(0, props.thresholdPercent))}%` }}
          aria-hidden="true"
        />
      )}
    </div>
  );
}

export function Progress({
  value,
  max = 100,
  variant = "bar",
  tone = "default",
  surface = "default",
  striped = false,
  thresholdPercent,
  secondaryValue = 0,
  segments,
  parts = [],
  totalSegments = 7,
  segmentWidth,
  className,
  ref,
  ...rest
}: ProgressProps) {
  const safeMax = max > 0 ? max : 100;
  const clampedValue = Math.min(safeMax, Math.max(0, value));
  const primaryPercent = clampPercent(clampedValue, safeMax);
  const secondaryPercent = clampPercent(secondaryValue, safeMax);
  const resolvedSegments = buildSegments(segments, totalSegments, primaryPercent);

  return (
    <RadixProgress.Root
      ref={ref}
      value={clampedValue}
      max={safeMax}
      aria-valuemin={0}
      aria-valuemax={safeMax}
      aria-valuenow={clampedValue}
      data-variant={variant}
      data-tone={tone}
      data-surface={surface}
      data-striped={striped ? "true" : undefined}
      data-fixed-segments={segmentWidth != null ? "true" : undefined}
      className={className ? `${styles.root} ${className}` : styles.root}
      {...rest}
    >
      <ProgressTracks
        variant={variant}
        primaryPercent={primaryPercent}
        secondaryPercent={secondaryPercent}
        thresholdPercent={thresholdPercent}
        segments={resolvedSegments}
        parts={parts}
        segmentWidth={segmentWidth}
      />
    </RadixProgress.Root>
  );
}
