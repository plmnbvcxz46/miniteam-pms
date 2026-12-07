import { PageHeader } from "../../../components/patterns/PageHeader";
import { Button } from "../../../components/ui/Button";

interface CollabHeaderProps {
  kicker: string;
  readOnly: boolean;
  onOpenNew: () => void;
}

export function CollabHeader({ kicker, readOnly, onOpenNew }: CollabHeaderProps) {
  return (
    <PageHeader
      kicker={kicker}
      title="团队"
      accentTitle="协作"
      actions={
        !readOnly ? (
          <Button variant="accent" size="md" onClick={onOpenNew}>
            + 发起讨论
          </Button>
        ) : undefined
      }
    />
  );
}
