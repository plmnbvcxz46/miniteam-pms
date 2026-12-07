package org.miniteam.pms.report.service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.miniteam.pms.project.IssueCalendar;
import org.miniteam.pms.project.ProjectAccess;
import org.miniteam.pms.project.ProjectContext;
import org.miniteam.pms.project.mapper.MemberMapper;
import org.miniteam.pms.report.ReportCalculator;
import org.miniteam.pms.report.dto.WorkloadVO;
import org.miniteam.pms.task.entity.WorkloadRow;
import org.miniteam.pms.task.mapper.TaskMapper;
import org.springframework.stereotype.Service;

/**
 * 成员负载：每个成员未完成任务的总预估工时、本周折算工时、任务数与超载判定（本周工时 > 周容量）。
 * 项目成员（和系统管理员）可看。
 */
@Service
public class WorkloadService {

    private final MemberMapper memberMapper;
    private final TaskMapper taskMapper;
    private final ProjectAccess access;

    public WorkloadService(MemberMapper memberMapper, TaskMapper taskMapper, ProjectAccess access) {
        this.memberMapper = memberMapper;
        this.taskMapper = taskMapper;
        this.access = access;
    }

    /** 成员 id → 未完成任务总工时与任务数汇总，没有任务的成员不在里面（供分配建议统计当前总负载）。 */
    public static Map<Long, WorkloadRow> byUser(TaskMapper taskMapper, Long projectId) {
        Map<Long, WorkloadRow> map = new HashMap<>();
        taskMapper.workloadByProject(projectId).forEach(r -> map.put(r.getUserId(), r));
        return map;
    }

    public WorkloadVO get(Long projectId) {
        ProjectContext ctx = access.require(projectId);
        LocalDate today = IssueCalendar.effectiveDate(
                ctx.project().getStartDate(), ctx.project().getActualEnd(), IssueCalendar.today());
        return ReportCalculator.workload(
                taskMapper.listByProject(projectId), today, memberMapper.listByProject(projectId));
    }
}
