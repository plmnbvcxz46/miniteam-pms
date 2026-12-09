import { useId } from "react";
import { Field } from "../../../components/ui/Field";
import { Input } from "../../../components/ui/Input";
import { Separator } from "../../../components/ui/Separator";
import { ToggleGroup, ToggleGroupItem } from "../../../components/ui/ToggleGroup";
import type { TaskDetail } from "../../../shared/types/task";
import styles from "./TaskDrawer.module.css";

interface TaskScheduleFieldsProps {
  canEditSchedule: boolean;
  planStart: string;
  planDays: string;
  dueDate: string;
  predecessorIds: number[];
  predecessorOptions: TaskDetail[];
  planStartError: string;
  planDaysError: string;
  dueDateError: string;
  onPlanStartChange: (value: string) => void;
  onPlanDaysChange: (value: string) => void;
  onDueDateChange: (value: string) => void;
  onPredecessorsChange: (ids: number[]) => void;
}

export default function TaskScheduleFields(props: TaskScheduleFieldsProps) {
  const planStartId = useId();
  const planDaysId = useId();
  const dueDateId = useId();
  const scheduleError = props.planStartError || props.planDaysError || undefined;
  const readOnlyHint = !props.canEditSchedule
    ? "需要“调整排期”权限才能修改排期和前置任务"
    : undefined;

  return (
    <>
      <Field
        label="排期"
        required={props.canEditSchedule}
        htmlFor={planStartId}
        error={scheduleError}
      >
        <div className={styles.scheduleRow}>
          <span className={styles.scheduleText}>从</span>
          <Input
            id={planStartId}
            variant="underline"
            type="date"
            aria-label="计划开始日期"
            className={styles.dateInput}
            value={props.planStart}
            disabled={!props.canEditSchedule}
            invalid={Boolean(props.planStartError)}
            onChange={(e) => props.onPlanStartChange(e.target.value)}
          />
          <span className={styles.scheduleText}>开始，做</span>
          <Input
            id={planDaysId}
            variant="underline"
            mono
            inputMode="numeric"
            aria-label="计划工作日"
            className={styles.daysInput}
            value={props.planDays}
            disabled={!props.canEditSchedule}
            invalid={Boolean(props.planDaysError)}
            onChange={(e) => props.onPlanDaysChange(e.target.value)}
          />
          <span className={styles.scheduleText}>个工作日</span>
        </div>
      </Field>

      <Field
        label="截止日期"
        htmlFor={dueDateId}
        hint={readOnlyHint ?? "不填则按计划开始和工期（工作日）自动计算"}
        error={props.dueDateError || undefined}
      >
        <Input
          id={dueDateId}
          variant="underline"
          type="date"
          aria-label="截止日期"
          className={styles.dateInput}
          value={props.dueDate}
          disabled={!props.canEditSchedule}
          invalid={Boolean(props.dueDateError)}
          onChange={(e) => props.onDueDateChange(e.target.value)}
        />
      </Field>

      <Separator variant="dashed" />

      <PredecessorField {...props} hint={readOnlyHint} />
    </>
  );
}

function PredecessorField(props: TaskScheduleFieldsProps & { hint?: string }) {
  return (
    <Field label="前置任务" align="top" hint={props.hint}>
      {props.predecessorOptions.length > 0 ? (
        <ToggleGroup
          type="multiple"
          variant="chips"
          aria-label="前置任务"
          disabled={!props.canEditSchedule}
          value={props.predecessorIds.map(String)}
          onValueChange={(ids) => props.onPredecessorsChange(ids.map(Number))}
        >
          {props.predecessorOptions.map((item) => (
            <ToggleGroupItem key={item.id} value={String(item.id)}>
              {item.title}
            </ToggleGroupItem>
          ))}
        </ToggleGroup>
      ) : (
        <span className={styles.emptyText}>没有可选的前置任务</span>
      )}
    </Field>
  );
}
