import { useState } from "react";
import { Button } from "../../../components/ui/Button";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "../../../components/ui/Select";
import type { BatchMember } from "../hooks/useBatchAssign";
import styles from "./BatchAssignBar.module.css";

interface BatchAssignBarProps {
  count: number;
  members: BatchMember[];
  applying: boolean;
  onApply: (userId: number) => void;
  onCancel: () => void;
}

export default function BatchAssignBar({
  count,
  members,
  applying,
  onApply,
  onCancel,
}: BatchAssignBarProps) {
  const [userId, setUserId] = useState("");
  return (
    <div className={styles.bar} role="region" aria-label="批量指派">
      <span className={styles.count}>已选 {count} 项</span>
      <Select value={userId} onValueChange={setUserId}>
        <SelectTrigger className={styles.select} aria-label="指派给">
          <SelectValue placeholder="选择负责人" />
        </SelectTrigger>
        <SelectContent>
          {members.map((m) => (
            <SelectItem key={m.id} value={String(m.id)}>
              {m.name} · {m.load}/{m.capacity}h
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
      <Button
        variant="primary"
        disabled={count === 0 || userId === "" || applying}
        onClick={() => onApply(Number(userId))}
      >
        {applying ? "指派中…" : "指派"}
      </Button>
      <Button variant="default" onClick={onCancel}>
        取消
      </Button>
    </div>
  );
}
