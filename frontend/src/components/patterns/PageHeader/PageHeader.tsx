import type { ReactNode } from "react";
import styles from "./PageHeader.module.css";

export type PageHeaderSize = "default" | "compact";

export interface PageHeaderProps {
  /** 外层语义容器标签：默认 header，在已有 <header> 内部嵌套时传 div */
  as?: "header" | "div";
  /** 页面名称，写入 <h1>；有 figure 时只给读屏软件读，页面上显示 figure */
  title: ReactNode;
  /** 页头数字，回答这一页最重要的问题（如今天日期、任务总数、计划完工日） */
  figure?: ReactNode;
  /** 数字旁的短词，如“任务” */
  unit?: ReactNode;
  /** 数字上方的小标签，如“计划” */
  label?: ReactNode;
  /** 标题下方一行信息（详情页的状态、负责人等） */
  meta?: ReactNode;
  /** 右侧短标签或数量构成条，与数字底部对齐 */
  aside?: ReactNode;
  /** 可选返回条（详情页） */
  breadcrumb?: ReactNode;
  /** 字号档位：default（112px，窄屏 72px）| compact（详情页，恒定 72px） */
  size?: PageHeaderSize;
  /** 页头行右侧操作（详情页的编辑、返回等） */
  actions?: ReactNode;
  /** 页头下方工具行：左侧筛选，右侧主按钮 */
  toolbar?: ReactNode;
  className?: string;
}

export function PageHeader({
  as = "header",
  title,
  figure,
  unit,
  label,
  meta,
  aside,
  breadcrumb,
  size = "default",
  actions,
  toolbar,
  className,
}: PageHeaderProps) {
  const Tag = as;
  const hasFigure = figure != null;

  return (
    <Tag
      data-size={size}
      data-figure={hasFigure ? "true" : undefined}
      className={className ? `${styles.pageHeader} ${className}` : styles.pageHeader}
    >
      {breadcrumb != null && <div className={styles.breadcrumb}>{breadcrumb}</div>}
      <div className={styles.row}>
        <div className={styles.main}>
          {label != null && <div className={styles.label}>{label}</div>}
          <h1 className={hasFigure ? "sr-only" : styles.title}>{title}</h1>
          {hasFigure && (
            <p className={styles.figureLine} aria-hidden="true">
              <span className={styles.figure}>{figure}</span>
              {unit != null && <span className={styles.unit}>{unit}</span>}
            </p>
          )}
          {meta != null && <div className={styles.meta}>{meta}</div>}
        </div>
        {aside != null && <div className={styles.aside}>{aside}</div>}
        {actions != null && <div className={styles.actions}>{actions}</div>}
      </div>
      {toolbar != null && <div className={styles.toolbar}>{toolbar}</div>}
    </Tag>
  );
}
