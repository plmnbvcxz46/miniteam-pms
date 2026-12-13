import styles from "./BrandMark.module.css";

export type BrandMarkSize = "sm" | "md";
export type BrandMarkTone = "default" | "inverse";

export interface BrandMarkProps {
  /** 字标尺寸：sm（15px）| md（20px，默认） */
  size?: BrandMarkSize;
  /** 底色语义：default（浅底墨色）| inverse（深底反白） */
  tone?: BrandMarkTone;
  /** 仅限外部布局定位类（如宽/边距/显隐控制） */
  className?: string;
}

/** 品牌字标 MINITEAM */
export function BrandMark({ size = "md", tone = "default", className }: BrandMarkProps) {
  return (
    <span
      data-size={size}
      data-tone={tone}
      className={className ? `${styles.brand} ${className}` : styles.brand}
    >
      MINITEAM
    </span>
  );
}
