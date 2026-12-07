import { useRef, useState, type Dispatch, type SetStateAction } from "react";
import { useToast } from "../../../components/patterns/ToastHost";
import { userApi } from "../../../services/system";
import type { SystemUser, UserCreate } from "../../../shared/types/settings";
import { messageOf } from "./usePeopleData";

interface Options {
  selfUserId: number;
  list: SystemUser[];
  setList: Dispatch<SetStateAction<SystemUser[]>>;
  selected: SystemUser | undefined;
  setSelectedId: (id: number | null) => void;
  setCreating: (creating: boolean) => void;
}

/** 对选中人员的操作：改角色、启停、新增、重置密码、删除；失败用红色 Toast */
export function usePersonActions(o: Options) {
  const toast = useToast();
  const [resetNotice, setResetNotice] = useState("");
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [removing, setRemoving] = useState(false);
  const roleAction = useGuardedAction();
  const statusAction = useGuardedAction();
  const resetAction = useGuardedAction();

  const selected = o.selected;
  const fail = (e: unknown) => toast(messageOf(e), { tone: "danger" });
  const replace = (user: SystemUser) =>
    o.setList((prev) => prev.map((u) => (u.id === user.id ? user : u)));

  // PUT /users/{userId}：改账号类型（防连点及防止修改自己）
  const changeRole = async (roleId: number) => {
    const target = selected;
    if (!target || target.id === o.selfUserId || roleId === target.roleId) return;
    await roleAction.run(target.id, async () => replace(await userApi.update(target.id, { roleId })), fail);
  };

  // PUT /users/{userId}/status（防连点及禁止停用自己）
  const changeStatus = async (enabled: boolean) => {
    const target = selected;
    if (!target || target.id === o.selfUserId) return;
    await statusAction.run(
      target.id,
      async () => {
        await userApi.setStatus(target.id, enabled ? 1 : 0);
        replace({ ...target, status: enabled ? 1 : 0 });
      },
      fail,
    );
  };

  // POST /users/{userId}/reset-password：返回新的随机密码，要留在页面上让管理员抄给本人
  const resetPassword = async () => {
    const target = selected;
    if (!target) return;
    await resetAction.run(
      target.id,
      async () => {
        const { password } = await userApi.resetPassword(target.id);
        setResetNotice(`密码已重置为 ${password}，请告知本人`);
      },
      fail,
    );
  };

  // DELETE /users/{userId}，由 ConfirmDialog 二次确认后调用
  const remove = async () => {
    const target = selected;
    if (!target || target.id === o.selfUserId) return;
    setRemoving(true);
    try {
      await userApi.remove(target.id);
      const rest = o.list.filter((u) => u.id !== target.id);
      o.setList(rest);
      o.setSelectedId(rest[0]?.id ?? null);
      setResetNotice("");
      toast("账号已删除");
    } catch (e) {
      fail(e);
    } finally {
      setRemoving(false);
      setConfirmDelete(false);
    }
  };

  return {
    resetNotice,
    clearNotice: () => setResetNotice(""),
    confirmDelete,
    removing,
    updatingRole: roleAction.isBusy(selected?.id),
    updatingStatus: statusAction.isBusy(selected?.id),
    resetting: resetAction.isBusy(selected?.id),
    setConfirmDelete,
    changeRole,
    changeStatus,
    create: (values: UserCreate) => createPerson(o, toast, values),
    resetPassword,
    remove,
  };
}

// POST /users：返回 null 表示成功，否则是要显示的错误
async function createPerson(
  o: Options,
  toast: ReturnType<typeof useToast>,
  values: UserCreate,
): Promise<string | null> {
  try {
    const user = await userApi.create(values);
    o.setList((prev) => [...prev, user]);
    o.setSelectedId(user.id);
    o.setCreating(false);
    toast("已新增人员");
    return null;
  } catch (e) {
    return messageOf(e);
  }
}

/** 同一类操作同时只跑一个：用 ref 挡连点，用 busyId 标出正在处理的人 */
function useGuardedAction() {
  const lockRef = useRef(false);
  const [busyId, setBusyId] = useState<number | null>(null);
  const run = async (id: number, action: () => Promise<void>, onError: (e: unknown) => void) => {
    if (lockRef.current) return;
    lockRef.current = true;
    setBusyId(id);
    try {
      await action();
    } catch (e) {
      onError(e);
    } finally {
      lockRef.current = false;
      setBusyId(null);
    }
  };
  return { run, isBusy: (id: number | undefined) => id !== undefined && busyId === id };
}
