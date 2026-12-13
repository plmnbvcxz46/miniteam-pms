import type { ReactNode } from "react";
import styles from "./Panel.module.css";

export type PanelVariant = "plain" | "card" | "tint";

export interface PanelProps {
  /** 视觉变体：plain（无底，标题下 2px 墨线，默认）| card（白底圆角卡片）| tint（浅灰绿底） */
  variant?: PanelVariant;
  /** 可选大号计数，放在标题前 */
  count?: ReactNode;
  /** 区块标题，用中文短词 */
  title?: ReactNode;
  /** 标题行右侧操作或图例 */
  headerRight?: ReactNode;
  /** 内容区是否开启纵向内联滚动 */
  scrollable?: boolean;
  className?: string;
  children: ReactNode;
}

export function Panel({
  variant = "plain",
  count,
  title,
  headerRight,
  scrollable = false,
  className,
  children,
}: PanelProps) {
  const hasHeader = count != null || title != null || headerRight != null;

  return (
    <section
      data-variant={variant}
      data-scrollable={scrollable ? "true" : undefined}
      className={className ? `${styles.panel} ${className}` : styles.panel}
    >
      {hasHeader && (
        <header className={styles.header}>
          {count != null && <span className={styles.count}>{count}</span>}
          {title != null && <h2 className={styles.title}>{title}</h2>}
          {headerRight != null && (
            <div className={styles.headerRight}>{headerRight}</div>
          )}
        </header>
      )}
      <div className={styles.body}>{children}</div>
    </section>
  );
}
