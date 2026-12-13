import { PageState } from "../../../components/patterns/PageState";
import { useOverviewPage } from "../hooks/useOverviewPage";
import { DoingCards, ForecastCard, UrgentCard } from "./OverviewCards";
import OverviewHeader from "./OverviewHeader";
import styles from "./OverviewPage.module.css";
import { WeekSchedule } from "./WeekSchedule";

export function OverviewPage() {
  const page = useOverviewPage();

  if (page.missing) {
    return <PageState status="missing" description="这一期没有存档" />;
  }
  if (page.error) {
    return <PageState status="error" description={page.error} />;
  }
  if (!page.overview || !page.forecast) {
    return <PageState status="loading" />;
  }

  return (
    <section className={styles.page}>
      <OverviewHeader
        today={page.today}
        weekLabel={page.weekLabel}
        onCreateTask={page.onCreateTask}
      />
      <div className={styles.cards}>
        <UrgentCard task={page.urgentTask} blocked={page.blocked} onOpenTask={page.openTask} />
        <DoingCards tasks={page.doingTasks} onOpenTask={page.openTask} />
        <ForecastCard forecast={page.forecast} parts={page.parts} />
      </div>
      <WeekSchedule
        schedule={page.schedule}
        applying={page.applying}
        onApplyAll={page.onApplyAll}
        onOpenTask={page.openTask}
      />
    </section>
  );
}
