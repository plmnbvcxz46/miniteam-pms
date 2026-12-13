import { PageHeader } from "../../../components/patterns/PageHeader";
import { Button } from "../../../components/ui/Button";
import { formatDayLabel, formatWeekday } from "../../../shared/utils/date";

interface OverviewHeaderProps {
  /** yyyy-MM-dd */
  today: string;
  /** 如“第 4 周” */
  weekLabel: string;
  /** 没有“编辑任务”权限时不传，按钮不显示 */
  onCreateTask?: () => void;
}

export default function OverviewHeader({
  today,
  weekLabel,
  onCreateTask,
}: OverviewHeaderProps) {
  return (
    <PageHeader
      title="概览"
      figure={formatDayLabel(today)}
      aside={
        <>
          <b>{formatWeekday(today)}</b>
          {weekLabel}
        </>
      }
      actions={
        onCreateTask ? (
          <Button variant="primary" onClick={onCreateTask}>
            新建任务
          </Button>
        ) : undefined
      }
    />
  );
}
