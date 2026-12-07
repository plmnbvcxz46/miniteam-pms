import {
  logActionLabel,
  logTargetLabel,
} from "../../shared/constants/labels";
import { weekdayOf } from "../../shared/utils/date";
import type { LogItem } from "../../shared/types/settings";

/** 补全操作日志 targetType 中文映射（在 shared/constants/labels 基础上扩展） */
export const LOG_TARGET_LABEL: Record<string, string> = {
  ...logTargetLabel,
  PROJECT: "项目",
  MEMBER: "成员",
};

/** 补全操作日志 action 中文映射（在 shared/constants/labels 基础上扩展） */
export const LOG_ACTION_LABEL: Record<string, string> = {
  ...logActionLabel,
  STATUS: "变更状态",
  UPDATE: "修改",
  ARCHIVE: "归档项目",
  RESTORE: "取消归档",
  INVITE: "邀请成员",
  ROLE: "修改角色",
  POSITION: "修改岗位",
  GRANT: "授予权限",
  REVOKE: "收回权限",
  REMOVE: "移出成员",
  VERSION: "上传新版本",
  FINALIZE: "文档定稿",
  DELETE_COMMENT: "删除回复",
};

const WEEKDAY_LABELS = ["日", "一", "二", "三", "四", "五", "六"];

/** yyyy-MM-dd HH:mm:ss 里的日期转成 “10 月 22 日 周四” */
export function formatLogDay(createdAt: string): string {
  const date = createdAt.slice(0, 10);
  const [, month, day] = date.split("-").map(Number);
  return `${month} 月 ${day} 日 周${WEEKDAY_LABELS[weekdayOf(date)]}`;
}

/** 日志按天分组，保持传入顺序（时间倒序） */
export function groupLogsByDay(
  logs: LogItem[],
): { day: string; items: LogItem[] }[] {
  const groups: { day: string; items: LogItem[] }[] = [];
  for (const log of logs) {
    const day = formatLogDay(log.createdAt);
    const last = groups[groups.length - 1];
    if (last && last.day === day) last.items.push(log);
    else groups.push({ day, items: [log] });
  }
  return groups;
}
