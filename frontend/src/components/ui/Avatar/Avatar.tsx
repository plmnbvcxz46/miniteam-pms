import type { ComponentPropsWithRef } from "react";
import styles from "./Avatar.module.css";

export type AvatarSize = "sm" | "md" | "lg";

export interface AvatarProps extends Omit<ComponentPropsWithRef<"span">, "children"> {
  /** 人名，圆圈内显示第一个字；为空时显示“?” */
  name?: string | null;
  /** 可读名称，如“负责人 赵鹏”“建议 刘洋”；不传时用 name */
  label?: string;
  /** true 表示未分配（虚线圈），name 此时为建议人选 */
  open?: boolean;
  /** 尺寸：sm 24px / md 28px（默认）/ lg 32px */
  size?: AvatarSize;
}

/** 圆形头像：实线圈为负责人，虚线圈为未分配；颜色继承 currentColor，在深色块上自动反白 */
export function Avatar({ name, label, open = false, size = "md", className, ...rest }: AvatarProps) {
  const text = name?.trim() ? name.trim().charAt(0) : "?";
  const readable = label ?? name ?? "未分配";
  return (
    <span
      role="img"
      aria-label={readable}
      title={readable}
      data-size={size}
      data-open={open ? "true" : undefined}
      className={className ? `${styles.avatar} ${className}` : styles.avatar}
      {...rest}
    >
      <span aria-hidden="true">{text}</span>
    </span>
  );
}
