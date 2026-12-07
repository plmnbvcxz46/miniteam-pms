import { useId } from "react";
import { Badge } from "../../../components/ui/Badge";
import { Button } from "../../../components/ui/Button";
import { Field } from "../../../components/ui/Field";
import { Input } from "../../../components/ui/Input";
import { Separator } from "../../../components/ui/Separator";
import { ToggleGroup, ToggleGroupItem } from "../../../components/ui/ToggleGroup";
import { PRIORITY_LEVELS } from "../taskForm";
import styles from "./TaskDrawer.module.css";

interface TaskPriorityFieldsProps {
  isEdit: boolean;
  importance: number;
  urgency: number;
  estHours: string;
  estHoursPlaceholder: string;
  estHoursError: string;
  requiredSkills: string[];
  skillInput: string;
  skillsError: string;
  onImportanceChange: (value: number) => void;
  onUrgencyChange: (value: number) => void;
  onEstHoursChange: (value: string) => void;
  onSkillInputChange: (value: string) => void;
  onAddSkill: () => void;
  onRemoveSkill: (tag: string) => void;
}

function PriorityLevelField({
  label,
  value,
  onChange,
}: {
  label: string;
  value: number;
  onChange: (value: number) => void;
}) {
  return (
    <Field label={label} hint="1 最低 · 3 默认 · 5 最高">
      <ToggleGroup
        type="single"
        variant="segmented"
        aria-label={label}
        value={String(value)}
        onValueChange={(next) => {
          if (next) onChange(Number(next));
        }}
      >
        {PRIORITY_LEVELS.map((level) => (
          <ToggleGroupItem key={level} value={String(level)}>
            {level}
          </ToggleGroupItem>
        ))}
      </ToggleGroup>
    </Field>
  );
}

function RequiredSkillsField({
  requiredSkills,
  skillInput,
  skillsError,
  onSkillInputChange,
  onAddSkill,
  onRemoveSkill,
}: Pick<
  TaskPriorityFieldsProps,
  | "requiredSkills"
  | "skillInput"
  | "skillsError"
  | "onSkillInputChange"
  | "onAddSkill"
  | "onRemoveSkill"
>) {
  const skillInputId = useId();
  return (
    <Field
      label="所需技能"
      align="top"
      htmlFor={skillInputId}
      hint="最多 20 个，单个不超过 32 个字，输入后回车添加"
      error={skillsError || undefined}
    >
      <div className={styles.skillStack}>
        {requiredSkills.length > 0 && (
          <div className={styles.skillChips}>
            {requiredSkills.map((tag) => (
              <Badge key={tag} variant="outline" size="md">
                <span>{tag}</span>
                <button
                  type="button"
                  className={styles.skillRemove}
                  aria-label={`移除 ${tag}`}
                  onClick={() => onRemoveSkill(tag)}
                >
                  ×
                </button>
              </Badge>
            ))}
          </div>
        )}
        <div className={styles.skillInline}>
          <Input
            id={skillInputId}
            variant="underline"
            size="sm"
            className={styles.skillInput}
            placeholder="例如 React、接口"
            value={skillInput}
            onChange={(e) => onSkillInputChange(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter") {
                e.preventDefault();
                onAddSkill();
              }
            }}
          />
          <Button type="button" size="sm" variant="default" onClick={onAddSkill}>
            添加
          </Button>
        </div>
      </div>
    </Field>
  );
}

export default function TaskPriorityFields(props: TaskPriorityFieldsProps) {
  const estHoursId = useId();

  return (
    <>
      <PriorityLevelField
        label="重要度"
        value={props.importance}
        onChange={props.onImportanceChange}
      />
      <PriorityLevelField
        label="紧急度"
        value={props.urgency}
        onChange={props.onUrgencyChange}
      />
      <Separator variant="dashed" />
      <Field
        label="预估工时"
        htmlFor={estHoursId}
        hint={
          props.isEdit
            ? "0 到 9999 小时，用于成员负载统计"
            : "0 到 9999 小时，留空按工期 × 8 自动计算"
        }
        error={props.estHoursError || undefined}
      >
        <div className={styles.hoursRow}>
          <Input
            id={estHoursId}
            variant="underline"
            mono
            inputMode="decimal"
            aria-label="预估工时"
            className={styles.hoursInput}
            value={props.estHours}
            placeholder={props.estHoursPlaceholder}
            onChange={(e) => props.onEstHoursChange(e.target.value)}
          />
          <span className={styles.scheduleText}>小时</span>
        </div>
      </Field>
      <Separator variant="dashed" />
      <RequiredSkillsField
        requiredSkills={props.requiredSkills}
        skillInput={props.skillInput}
        skillsError={props.skillsError}
        onSkillInputChange={props.onSkillInputChange}
        onAddSkill={props.onAddSkill}
        onRemoveSkill={props.onRemoveSkill}
      />
    </>
  );
}
