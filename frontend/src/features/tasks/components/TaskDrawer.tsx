import { useId, useState } from "react";
import { FormDrawer } from "../../../components/patterns/FormDrawer";
import { Field } from "../../../components/ui/Field";
import { Input } from "../../../components/ui/Input";
import { Separator } from "../../../components/ui/Separator";
import { Textarea } from "../../../components/ui/Textarea";
import type { TaskDetail, TaskFormValues } from "../../../shared/types/task";
import { useTaskDrawer } from "../hooks/useTaskDrawer";
import AssigneePicker from "./AssigneePicker";
import TaskPriorityFields from "./TaskPriorityFields";
import TaskScheduleFields from "./TaskScheduleFields";

interface TaskDrawerProps {
  /** 为空是新建，否则编辑这个任务 */
  taskId: number | null;
  tasks: Record<number, TaskDetail>;
  onClose: () => void;
  /** 保存失败时抛错，message 显示在表单里 */
  onSubmit: (values: TaskFormValues) => Promise<void>;
}

export default function TaskDrawer({
  taskId,
  tasks,
  onClose,
  onSubmit,
}: TaskDrawerProps) {
  const assigneeLabelId = useId();
  const assigneeInputId = useId();
  const [assigneeQuery, setAssigneeQuery] = useState("");
  const form = useTaskDrawer({ taskId, tasks, onSubmit });

  return (
    <FormDrawer
      open
      onOpenChange={(next) => {
        if (!next) onClose();
      }}
      title={form.isEdit ? "编辑任务" : "新建任务"}
      submitLabel={form.isEdit ? "保存" : "创建任务"}
      submitting={form.submitting}
      submitError={form.submitError || undefined}
      onSubmit={form.handleSubmit}
    >
      <Field label="任务名称" required error={form.errors.title || undefined}>
        <Input
          variant="underline"
          autoFocus
          value={form.title}
          placeholder="例如 菜单接口"
          onChange={(e) => form.handleTitleChange(e.target.value)}
        />
      </Field>

      <Separator variant="dashed" />

      <Field
        label={<span id={assigneeLabelId}>负责人</span>}
        htmlFor={assigneeInputId}
      >
        <AssigneePicker
          candidates={form.candidates}
          value={form.assigneeId}
          labelId={assigneeLabelId}
          inputId={assigneeInputId}
          query={assigneeQuery}
          onQueryChange={setAssigneeQuery}
          onChange={form.setAssigneeId}
        />
      </Field>

      <Separator variant="dashed" />

      <TaskPriorityFields {...form.priorityProps} />

      <Separator variant="dashed" />

      <TaskScheduleFields {...form.scheduleProps} />

      <Separator variant="dashed" />

      <Field
        label="说明"
        align="top"
        error={form.errors.description || undefined}
      >
        <Textarea
          variant="underline"
          value={form.description}
          placeholder="验收标准、注意事项"
          onChange={(e) => form.handleDescriptionChange(e.target.value)}
        />
      </Field>
    </FormDrawer>
  );
}
