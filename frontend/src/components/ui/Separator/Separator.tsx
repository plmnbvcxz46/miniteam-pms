import type { ComponentPropsWithRef } from "react";
import { Separator as RadixSeparator } from "radix-ui";
import styles from "./Separator.module.css";

export type SeparatorVariant = "hair" | "rule" | "dashed";
export type SeparatorOrientation = "horizontal" | "vertical";

export interface SeparatorProps
  extends Omit<
    ComponentPropsWithRef<typeof RadixSeparator.Root>,
    "asChild" | "children"
  > {
  /**
   * 视觉变体：
   * - hair：1px 浅色细线（默认）
   * - rule：2px 墨线，用于区块标题下方
   * - dashed：1px 浅色虚线（表单字段分隔）
   */
  variant?: SeparatorVariant;
  /** 方向：horizontal（默认）| vertical */
  orientation?: SeparatorOrientation;
}

export function Separator({
  variant = "hair",
  orientation = "horizontal",
  decorative = true,
  className,
  ref,
  ...rest
}: SeparatorProps) {
  return (
    <RadixSeparator.Root
      ref={ref}
      orientation={orientation}
      decorative={decorative}
      data-variant={variant}
      className={
        className ? `${styles.separator} ${className}` : styles.separator
      }
      {...rest}
    />
  );
}
