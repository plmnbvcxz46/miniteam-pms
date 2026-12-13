import type { ReactNode } from "react";
import styles from "./Legend.module.css";

export type LegendSwatch =
  | "solid"
  | "outline"
  | "dashed"
  | "striped"
  | "line-solid"
  | "line-dashed"
  | "line-accent-dashed"
  | "vline-dashed"
  | "vline-accent";

/** 任务状态图例，颜色取组件色 --comp-status-* */
export type LegendStatus = "late" | "doing" | "todo" | "wait" | "done";

export interface LegendItem {
  key: string;
  label: ReactNode;
  /** 任务状态样本，优先于 swatch */
  status?: LegendStatus;
  swatch?: LegendSwatch;
}

export interface LegendProps {
  items: readonly LegendItem[];
  className?: string;
}

export function Legend({ items, className }: LegendProps) {
  return (
    <div className={className ? `${styles.legend} ${className}` : styles.legend}>
      {items.map((item) => (
        <span key={item.key} className={styles.item}>
          <i
            className={styles.swatch}
            data-swatch={item.status ? "status" : item.swatch}
            data-status={item.status}
            aria-hidden="true"
          />
          <span className={styles.label}>{item.label}</span>
        </span>
      ))}
    </div>
  );
}
