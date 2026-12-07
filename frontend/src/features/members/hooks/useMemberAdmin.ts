import { useMemo, useRef, useState } from "react";
import { useToast } from "../../../components/patterns/ToastHost";
import { permDefs } from "../../../shared/constants/permissions";
import type {
  MemberPermissions,
  PermKey,
  ProjectRole,
} from "../../../shared/types/global";
import type { Member, MemberAdd } from "../../../shared/types/members";
import { getLoadScale } from "../../../shared/utils/load";
import { useAccess } from "../../../stores/access/useAccess";
import { useIssue } from "../../../stores/issue/useIssue";
import { formatCapacity, getOverCapacityCount } from "../utils";

function filterMembers(members: Member[], keyword: string): Member[] {
  const q = keyword.trim().toLowerCase();
  if (!q) return members;
  return members.filter(
    (m) =>
      m.user.realName.toLowerCase().includes(q) ||
      m.user.username.toLowerCase().includes(q),
  );
}

function togglePermission(member: Member, permKey: PermKey): MemberPermissions {
  return {
    canEditTask: member.canEditTask,
    canEditSchedule: member.canEditSchedule,
    canEditDoc: member.canEditDoc,
    canManageMember: member.canManageMember,
    [permKey]: !member[permKey],
  };
}

function omitUserKey<T>(prev: Record<number, T>, userId: number): Record<number, T> {
  const next = { ...prev };
  delete next[userId];
  return next;
}

function useMemberPendingActions({
  memberList,
  isPm,
  pmCount,
  setMemberPermissions,
  changeMemberRole,
  setActionError,
}: {
  memberList: Member[];
  isPm: boolean;
  pmCount: number;
  setMemberPermissions: (userId: number, permissions: MemberPermissions) => Promise<void>;
  changeMemberRole: (userId: number, role: ProjectRole) => Promise<void>;
  setActionError: (msg: string) => void;
}) {
  const toast = useToast();
  const pendingUsersRef = useRef(new Set<number>());
  const [pendingPerms, setPendingPerms] = useState<Record<number, PermKey>>({});
  const [pendingRoles, setPendingRoles] = useState<Record<number, boolean>>({});

  const runAction = async (action: () => Promise<void>, successMessage: string) => {
    setActionError("");
    try {
      await action();
      toast(successMessage);
    } catch (e) {
      setActionError(e instanceof Error ? e.message : "操作失败，请稍后再试");
    }
  };

  const handleTogglePerm = (userId: number, permKey: PermKey) => {
    if (pendingUsersRef.current.has(userId)) return;
    const target = memberList.find((m) => m.user.id === userId);
    if (!target || target.projectRole === "PM") return;
    pendingUsersRef.current.add(userId);
    setPendingPerms((prev) => ({ ...prev, [userId]: permKey }));
    void runAction(
      () => setMemberPermissions(userId, togglePermission(target, permKey)),
      "成员权限已更新",
    ).finally(() => {
      pendingUsersRef.current.delete(userId);
      setPendingPerms((prev) => omitUserKey(prev, userId));
    });
  };

  const handleChangeRole = (userId: number, role: ProjectRole) => {
    if (pendingUsersRef.current.has(userId)) return;
    const target = memberList.find((m) => m.user.id === userId);
    if (!target || target.projectRole === role) return;
    if (!isPm && (target.projectRole === "PM" || role === "PM")) return;
    if (target.projectRole === "PM" && pmCount <= 1) return;
    pendingUsersRef.current.add(userId);
    setPendingRoles((prev) => ({ ...prev, [userId]: true }));
    void runAction(
      () => changeMemberRole(userId, role),
      "项目角色已更新",
    ).finally(() => {
      pendingUsersRef.current.delete(userId);
      setPendingRoles((prev) => omitUserKey(prev, userId));
    });
  };

  return { pendingPerms, pendingRoles, handleTogglePerm, handleChangeRole };
}

export function useMemberAdmin() {
  const toast = useToast();
  const {
    isAdmin,
    projectRole,
    permissions,
    isArchived,
    members: memberList,
    permLogs: logList,
    inviteMember,
    changeMemberRole,
    setMemberPermissions,
  } = useAccess();
  const { isPast } = useIssue();

  const [searchKeyword, setSearchKeyword] = useState("");
  const [isDrawerOpen, setIsDrawerOpen] = useState(false);
  const [actionError, setActionError] = useState("");

  const isPm = isAdmin || projectRole === "PM";
  const canManageMember = permissions.canManageMember && !isPast && !isArchived;
  const pmCount = useMemo(
    () => memberList.filter((m) => m.projectRole === "PM").length,
    [memberList],
  );
  const overCapacityCount = useMemo(() => getOverCapacityCount(memberList), [memberList]);
  const capacityText = useMemo(() => formatCapacity(memberList), [memberList]);
  const loadScale = useMemo(
    () =>
      getLoadScale(
        memberList.map((m) => m.weeklyHours),
        memberList.map((m) => m.weeklyCapacity),
      ),
    [memberList],
  );
  const filteredMembers = useMemo(
    () => filterMembers(memberList, searchKeyword),
    [memberList, searchKeyword],
  );

  const actions = useMemberPendingActions({
    memberList,
    isPm,
    pmCount,
    setMemberPermissions,
    changeMemberRole,
    setActionError,
  });

  const handleInviteSubmit = async (body: MemberAdd) => {
    await inviteMember(body);
    toast("已邀请成员加入项目");
  };

  return {
    memberCount: memberList.length,
    pmCount,
    isPm,
    overCapacityCount,
    capacityText,
    loadScale,
    filteredMembers,
    memberIds: memberList.map((m) => m.user.id),
    permDefs,
    logList,
    searchKeyword,
    setSearchKeyword,
    isDrawerOpen,
    setIsDrawerOpen,
    actionError,
    canManageMember,
    ...actions,
    handleInviteSubmit,
  };
}
