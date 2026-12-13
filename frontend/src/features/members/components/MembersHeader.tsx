import { PageHeader } from "../../../components/patterns/PageHeader";
import { Button } from "../../../components/ui/Button";

interface MembersHeaderProps {
  memberCount: number;
  overCapacityCount: number;
  canInvite?: boolean;
  onInviteClick: () => void;
}

export default function MembersHeader({
  memberCount,
  overCapacityCount,
  canInvite = true,
  onInviteClick,
}: MembersHeaderProps) {
  return (
    <PageHeader
      title="成员与权限"
      aside={`${memberCount} 人 · 本周超时 ${overCapacityCount} 人`}
      actions={
        canInvite ? (
          <Button variant="primary" onClick={onInviteClick}>
            邀请成员
          </Button>
        ) : undefined
      }
    />
  );
}
