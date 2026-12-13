import type { TaskDetail } from "../../../shared/types/task";
import type { CpmRow } from "../utils";
import styles from "./CriticalPanel.module.css";

interface CriticalRowProps {
  task: TaskDetail;
  cpm: CpmRow;
}

export default function CriticalRow({ task, cpm }: CriticalRowProps) {
  return (
    <tr
      className={styles.row}
      data-critical={cpm.slack === 0 ? "true" : undefined}
    >
      <td>
        <span className={styles.key} title={cpm.slack === 0 ? "关键路径" : undefined}>
          {cpm.slack === 0 ? "◆" : ""}
        </span>
        {task.title}
      </td>
      <td>{task.planDays}</td>
      <td>{cpm.es}</td>
      <td>{cpm.ef}</td>
      <td>{cpm.ls}</td>
      <td>{cpm.lf}</td>
      <td>{cpm.slack}</td>
    </tr>
  );
}
