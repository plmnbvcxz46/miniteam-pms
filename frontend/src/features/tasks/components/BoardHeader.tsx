import { PageHeader } from "../../../components/patterns/PageHeader";
import { Button } from "../../../components/ui/Button";
import { Progress, type ProgressPart } from "../../../components/ui/Progress";
import { ToggleGroup, ToggleGroupItem } from "../../../components/ui/ToggleGroup";
import styles from "./BoardHeader.module.css";

export type BoardFilter = "all" | "mine" | "crit";

const FILTERS: { key: BoardFilter; label: string }[] = [
  { key: "all", label: "全部" },
  { key: "mine", label: "我的" },
  { key: "crit", label: "关键路径" },
];

interface BoardHeaderProps {
  total: number;
  /** 数量构成：已完成、进行中、未开始 */
  parts: ProgressPart[];
  filter: BoardFilter;
  onChangeFilter: (filter: BoardFilter) => void;
  /** 没有“编辑任务”权限时不传，按钮不显示 */
  onCreateTask?: () => void;
  /** 没有“编辑任务”权限或在往期时不传 */
  onBatchAssign?: () => void;
}

export default function BoardHeader({
  total,
  parts,
  filter,
  onChangeFilter,
  onCreateTask,
  onBatchAssign,
}: BoardHeaderProps) {
  return (
    <PageHeader
      title="任务"
      figure={total}
      unit="任务"
      aside={
        <Progress
          variant="stack"
          className={styles.stack}
          value={total}
          max={Math.max(total, 1)}
          parts={parts}
          aria-label={parts.map((p) => `${p.label} ${p.value}`).join("，")}
        />
      }
      toolbar={
        <>
          <ToggleGroup
            type="single"
            variant="segmented"
            aria-label="筛选"
            value={filter}
            onValueChange={(next) => {
              if (next) onChangeFilter(next as BoardFilter);
            }}
          >
            {FILTERS.map((item) => (
              <ToggleGroupItem key={item.key} value={item.key}>
                {item.label}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
          <span className={styles.spacer} />
          {onBatchAssign && <Button onClick={onBatchAssign}>批量指派</Button>}
          {onCreateTask && (
            <Button variant="primary" onClick={onCreateTask}>
              新建任务
            </Button>
          )}
        </>
      }
    />
  );
}
