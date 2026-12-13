import { PageHeader } from "../../../components/patterns/PageHeader";

interface SelfHeaderProps {
  openCount: number;
  hours: number;
}

export default function SelfHeader({ openCount, hours }: SelfHeaderProps) {
  return (
    <PageHeader
      title="我的信息"
      aside={`未完成 ${openCount} · 本周 ${hours} 小时`}
    />
  );
}
