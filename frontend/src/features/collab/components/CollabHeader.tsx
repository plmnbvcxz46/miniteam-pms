import { PageHeader } from "../../../components/patterns/PageHeader";
import { Button } from "../../../components/ui/Button";

interface CollabHeaderProps {
  /** 右侧短标签，如“讨论 6 · 今日 2” */
  summary: string;
  readOnly: boolean;
  onOpenNew: () => void;
}

export function CollabHeader({ summary, readOnly, onOpenNew }: CollabHeaderProps) {
  return (
    <PageHeader
      title="团队协作"
      aside={summary}
      actions={
        !readOnly ? (
          <Button variant="primary" size="md" onClick={onOpenNew}>
            发起讨论
          </Button>
        ) : undefined
      }
    />
  );
}
