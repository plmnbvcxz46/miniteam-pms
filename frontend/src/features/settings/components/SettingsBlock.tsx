import { Children, Fragment, type ReactNode } from "react";
import { Separator } from "../../../components/ui/Separator";
import styles from "./SettingsBlock.module.css";

interface SettingsBlockProps {
  /** 分块标题，中文短词 */
  title: string;
  children: ReactNode;
}

/** 设置分区里的一块：标题下 2px 墨线，表单行之间用细线隔开 */
export function SettingsBlock({ title, children }: SettingsBlockProps) {
  const rows = Children.toArray(children);
  return (
    <section className={styles.block}>
      <h2 className={styles.title}>{title}</h2>
      <div className={styles.rows}>
        {rows.map((row, i) => (
          <Fragment key={i}>
            {i > 0 && <Separator />}
            {row}
          </Fragment>
        ))}
      </div>
    </section>
  );
}
