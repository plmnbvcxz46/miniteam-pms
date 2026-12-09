import type { PermKey, ProjectRole } from "../../../shared/types/global";
import type { Member, PermDef } from "../../../shared/types/members";
import CrewLabels from "./CrewLabels";
import MemberColumn from "./MemberColumn";
import styles from "./MemberCrew.module.css";

interface MemberCrewProps {
  members: Member[];
  pmCount: number;
  capacityText: string;
  loadScale: number;
  permDefs: PermDef[];
  searchKeyword: string;
  onSearchChange: (keyword: string) => void;
  canManageMember: boolean;
  canManagePm: boolean;
  pendingPerms: Record<number, PermKey>;
  pendingRoles: Record<number, boolean>;
  onTogglePerm: (userId: number, key: PermKey) => void;
  onChangeRole: (userId: number, role: ProjectRole) => void;
}

export default function MemberCrew({
  members,
  pmCount,
  capacityText,
  loadScale,
  permDefs,
  searchKeyword,
  onSearchChange,
  canManageMember,
  canManagePm,
  pendingPerms,
  pendingRoles,
  onTogglePerm,
  onChangeRole,
}: MemberCrewProps) {
  const columnCount = Math.max(members.length, 1);

  return (
    <div className={styles.scrollWrap}>
      <div
        className={styles.crew}
        style={{
          gridTemplateColumns: `230px repeat(${columnCount}, minmax(150px, 240px))`,
        }}
      >
        <CrewLabels
          searchKeyword={searchKeyword}
          onSearchChange={onSearchChange}
          permDefs={permDefs}
          capacityText={capacityText}
        />

        {members.length > 0 ? (
          members.map((member) => (
            <MemberColumn
              key={member.user.id}
              member={member}
              loadScale={loadScale}
              permDefs={permDefs}
              canManageMember={canManageMember}
              canAssignPm={canManagePm}
              // 只有项目经理/系统管理员可以改已有 PM 的角色，且项目至少要留一位 PM
              canChangeRole={
                canManageMember &&
                (member.projectRole !== "PM" || (canManagePm && pmCount > 1))
              }
              pendingPermKey={pendingPerms[member.user.id] ?? null}
              pendingRole={Boolean(pendingRoles[member.user.id])}
              onTogglePerm={(key) => onTogglePerm(member.user.id, key)}
              onChangeRole={(role) => onChangeRole(member.user.id, role)}
            />
          ))
        ) : (
          <div className={styles.emptyCell}>未找到匹配的成员</div>
        )}
      </div>
    </div>
  );
}
