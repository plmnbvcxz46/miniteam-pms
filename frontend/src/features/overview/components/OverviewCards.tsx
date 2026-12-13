import { HeroCard } from "../../../components/patterns/HeroCard";
import { Avatar } from "../../../components/ui/Avatar";
import { Badge } from "../../../components/ui/Badge";
import { Button } from "../../../components/ui/Button";
import { Progress, type ProgressPart } from "../../../components/ui/Progress";
import type { TaskRef } from "../../../shared/types/global";
import type { TaskDetail } from "../../../shared/types/task";
import { formatDayLabel } from "../../../shared/utils/date";
import type { TimelineForecast } from "../../../shared/utils/forecast";
import styles from "./OverviewCards.module.css";

function TaskLine({ task, onOpen }: { task: TaskDetail; onOpen?: () => void }) {
  return (
    <div className={styles.taskLine}>
      <Avatar
        name={task.assignee?.realName}
        open={!task.assignee}
        label={task.assignee ? `负责人 ${task.assignee.realName}` : "未分配"}
      />
      <b className={styles.taskTitle}>{task.title}</b>
      {task.critical && (
        <span className={styles.key} title="关键路径">
          ◆
        </span>
      )}
      {onOpen && (
        <Button size="sm" className={styles.open} onClick={onOpen}>
          查看
        </Button>
      )}
    </div>
  );
}

function Percent({ value, tone, surface }: { value: number; tone?: "accent"; surface?: "inverse" }) {
  return (
    <div className={styles.percent}>
      <Progress value={value} tone={tone} surface={surface} aria-label={`进度 ${value}%`} />
      <span>{value}%</span>
    </div>
  );
}

/** 最紧急的一项：逾期任务深绿实底，大号逾期天数，右侧列出被它挡住的任务 */
export function UrgentCard(props: {
  task: TaskDetail | null;
  blocked: TaskRef[];
  onOpenTask: (taskId: number) => void;
}) {
  const { task, blocked } = props;
  if (!task) {
    return (
      <HeroCard tone="calm" className={styles.urgent}>
        <span className={styles.label}>逾期</span>
        <span className={styles.huge}>0</span>
      </HeroCard>
    );
  }
  return (
    <HeroCard tone="alert" className={styles.urgent}>
      <TaskLine task={task} onOpen={() => props.onOpenTask(task.id)} />
      <Percent value={task.progress} surface="inverse" />
      <div className={styles.urgentFoot}>
        <div>
          <span className={styles.label}>逾期</span>
          <span className={styles.huge}>{task.overdueDays}</span>
          <span className={styles.unit}>天</span>
        </div>
        {blocked.length > 0 && (
          <ul className={styles.blocked} aria-label="被挡住的任务">
            {blocked.map((ref) => (
              <li key={ref.id}>
                <span aria-hidden="true">→</span>
                {ref.title}
              </li>
            ))}
          </ul>
        )}
      </div>
    </HeroCard>
  );
}

/** 进行中的任务：浅灰绿底，进度条和截止日 */
export function DoingCards(props: { tasks: TaskDetail[]; onOpenTask: (taskId: number) => void }) {
  return (
    <div className={styles.doing}>
      {props.tasks.map((task) => (
        <button
          key={task.id}
          type="button"
          className={styles.doingCard}
          onClick={() => props.onOpenTask(task.id)}
        >
          <TaskLine task={task} />
          <div className={styles.doingFoot}>
            <Percent value={task.progress} tone="accent" />
            {task.dueDate && <b className={styles.date}>{formatDayLabel(task.dueDate)}</b>}
          </div>
        </button>
      ))}
    </div>
  );
}

/** 完工预测：计划日（推迟时划掉）、预测日和推迟天数、任务数量构成 */
export function ForecastCard(props: { forecast: TimelineForecast; parts: ProgressPart[] }) {
  const { forecast, parts } = props;
  const late = forecast.delayDays > 0;
  const total = parts.reduce((sum, part) => sum + part.value, 0);
  return (
    <HeroCard tone="surface" className={styles.forecast}>
      <div className={styles.plan} data-late={late ? "true" : undefined}>
        <span className={styles.label}>计划</span>
        {late ? <s>{formatDayLabel(forecast.planEnd)}</s> : <b>{formatDayLabel(forecast.planEnd)}</b>}
      </div>
      <div>
        <span className={styles.label} data-tone="accent">
          预测
        </span>
        <div className={styles.predicted}>
          {formatDayLabel(forecast.predictedEnd)}
          {forecast.delayDays !== 0 && (
            <Badge variant="accent" size="sm">
              {late ? `+${forecast.delayDays}` : forecast.delayDays}
            </Badge>
          )}
        </div>
      </div>
      <div className={styles.counts}>
        <Progress variant="stack" value={total} max={Math.max(total, 1)} parts={parts} aria-hidden="true" />
        <dl className={styles.countList}>
          {parts.map((part) => (
            <div key={part.key} style={{ flexGrow: Math.max(part.value, 1) }}>
              <dd>{part.value}</dd>
              <dt>{part.label}</dt>
            </div>
          ))}
        </dl>
      </div>
    </HeroCard>
  );
}
