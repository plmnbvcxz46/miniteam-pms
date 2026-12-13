import type { ReactNode } from "react";
import styles from "./MetricStrip.module.css";

export interface MetricStripItem {
  key?: string;
  label: string;
  value: number | string;
  /** 紧跟数值的弱化小字，如 /18、工作日、项 */
  unit?: string;
  /** 可选右下角补充说明 */
  sub?: string;
  /** default 常态 | alert 数值用深绿 */
  tone?: "default" | "alert";
  /** 可选右上角标签，如差值 Badge(accent) */
  badge?: ReactNode;
}

export interface MetricStripProps {
  items: readonly MetricStripItem[];
  className?: string;
}

/** 数字格：每格一个标签和一个数值，格间 1px 浅线 */
export function MetricStrip({ items, className }: MetricStripProps) {
  return (
    <div className={className ? `${styles.strip} ${className}` : styles.strip}>
      {items.map((item, idx) => (
        <div
          key={item.key ?? `${item.label}-${idx}`}
          className={styles.cell}
          data-tone={item.tone === "alert" ? "alert" : undefined}
        >
          <div className={styles.top}>
            <span className={styles.label}>{item.label}</span>
            {item.badge != null && (
              <span className={styles.badge}>{item.badge}</span>
            )}
          </div>
          <div className={styles.bottom}>
            <div className={styles.valueGroup}>
              <span className={styles.value}>{item.value}</span>
              {item.unit && <small className={styles.unit}>{item.unit}</small>}
            </div>
            {item.sub && <span className={styles.sub}>{item.sub}</span>}
          </div>
        </div>
      ))}
    </div>
  );
}
