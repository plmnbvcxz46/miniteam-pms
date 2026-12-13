import type { ReactNode } from "react";
import styles from "./HeroCard.module.css";

export type HeroCardTone = "alert" | "calm" | "surface";

export interface HeroCardProps {
  /** 底色：alert（深绿实底白字，每页最多一处）| calm（浅灰绿底）| surface（白底深绿 2px 描边） */
  tone?: HeroCardTone;
  /** 可选标题 */
  title?: ReactNode;
  /** 可选右上角标签或操作 */
  badge?: ReactNode;
  /** 可选底部摘要区 */
  footer?: ReactNode;
  className?: string;
  children: ReactNode;
}

export function HeroCard({
  tone = "alert",
  title,
  badge,
  footer,
  className,
  children,
}: HeroCardProps) {
  const hasHeader = title != null || badge != null;

  return (
    <section
      data-tone={tone}
      className={className ? `${styles.card} ${className}` : styles.card}
    >
      {hasHeader && (
        <header className={styles.header}>
          {title != null && <h2 className={styles.title}>{title}</h2>}
          {badge != null && <div className={styles.badge}>{badge}</div>}
        </header>
      )}
      <div className={styles.body}>{children}</div>
      {footer != null && <footer className={styles.footer}>{footer}</footer>}
    </section>
  );
}
