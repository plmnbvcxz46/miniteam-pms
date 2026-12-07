package org.miniteam.pms.report.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.miniteam.pms.common.exception.BusinessException;
import org.miniteam.pms.common.result.ResultCode;
import org.miniteam.pms.project.ProjectAccess;
import org.miniteam.pms.project.ProjectContext;
import org.miniteam.pms.project.ProjectPerm;
import org.miniteam.pms.project.entity.ProjectMember;
import org.miniteam.pms.project.mapper.MemberMapper;
import org.miniteam.pms.report.AssignSuggester;
import org.miniteam.pms.report.dto.AssignVO;
import org.miniteam.pms.task.TaskStatus;
import org.miniteam.pms.task.dto.TaskDetailVO;
import org.miniteam.pms.task.dto.TaskRefVO;
import org.miniteam.pms.task.dto.TaskUpdate;
import org.miniteam.pms.task.entity.Task;
import org.miniteam.pms.task.entity.WorkloadRow;
import org.miniteam.pms.task.mapper.TaskMapper;
import org.miniteam.pms.task.service.TaskService;
import org.miniteam.pms.user.dto.UserBriefVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 分配建议：只算不存；确认后逐个走任务模块的修改（权限、通知、日志都在那里）。需要“编辑任务”权限。 */
@Service
public class AssignService {

    private final ProjectAccess access;
    private final MemberMapper memberMapper;
    private final TaskMapper taskMapper;
    private final TaskService taskService;

    public AssignService(
            ProjectAccess access, MemberMapper memberMapper, TaskMapper taskMapper, TaskService taskService) {
        this.access = access;
        this.memberMapper = memberMapper;
        this.taskMapper = taskMapper;
        this.taskService = taskService;
    }

    public AssignVO.Result suggest(Long projectId, AssignVO.Request req) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePermission(ProjectPerm.EDIT_TASK);
        Set<Long> wanted =
                req == null || req.taskIds() == null || req.taskIds().isEmpty() ? null : new HashSet<>(req.taskIds());

        List<AssignSuggester.Item> tasks = taskMapper.listByProject(projectId).stream()
                .filter(t -> t.getAssigneeId() == null)
                .filter(t -> !TaskStatus.DONE.name().equals(t.getStatus()))
                .filter(t -> wanted == null || wanted.contains(t.getId()))
                .sorted(java.util.Comparator.comparingInt((Task t) -> -(nz(t.getImportance()) * nz(t.getUrgency())))
                        .thenComparing(
                                Task::getDueDate, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))
                        .thenComparing(Task::getTaskNo))
                .map(t -> new AssignSuggester.Item(
                        t.getId(),
                        t.getTaskNo(),
                        t.getTitle(),
                        t.getDescription(),
                        t.getRequiredSkills(),
                        t.getEstHours() == null ? 8.0 : t.getEstHours()))
                .toList();

        Map<Long, WorkloadRow> stats = WorkloadService.byUser(taskMapper, projectId);
        List<ProjectMember> projectMembers = memberMapper.listByProject(projectId);
        Map<Long, ProjectMember> byId = new HashMap<>();
        List<AssignSuggester.Member> members = new ArrayList<>();
        for (ProjectMember m : projectMembers) {
            byId.put(m.getUserId(), m);
            WorkloadRow r = stats.get(m.getUserId());
            members.add(new AssignSuggester.Member(
                    m.getUserId(), m.getRealName(), m.getSkillTags(), r == null ? 0 : r.getLoadHours()));
        }

        AssignSuggester.Result result = AssignSuggester.suggest(tasks, members);
        List<AssignVO.Suggestion> items = result.items().stream()
                .map(s -> {
                    AssignSuggester.Item it = s.item();
                    TaskRefVO ref = new TaskRefVO(it.id(), it.taskNo(), it.title());
                    if (s.suggested() == null) {
                        return new AssignVO.Suggestion(ref, null, "没有技能匹配的成员，需要人工指派", List.of());
                    }
                    AssignSuggester.Member pick = s.suggested();
                    String reason = "技能匹配（" + String.join("、", s.hitSkills()) + "），当前负载最低（"
                            + trim(result.loadBefore().get(pick.userId())) + " 小时）";
                    List<AssignVO.Candidate> candidates = s.candidates().stream()
                            .map(c -> new AssignVO.Candidate(brief(byId.get(c.userId())), c.load()))
                            .toList();
                    return new AssignVO.Suggestion(ref, brief(byId.get(pick.userId())), reason, candidates);
                })
                .toList();
        List<TaskRefVO> unmatched = result.unmatched().stream()
                .map(i -> new TaskRefVO(i.id(), i.taskNo(), i.title()))
                .toList();
        return new AssignVO.Result(
                items,
                unmatched,
                loads(result.loadBefore(), projectMembers),
                loads(result.loadAfter(), projectMembers),
                result.varianceBefore(),
                result.varianceAfter());
    }

    @Transactional
    public List<TaskDetailVO> apply(Long projectId, AssignVO.Apply req) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePermission(ProjectPerm.EDIT_TASK);
        ctx.requireWritable();
        Set<Long> seen = new HashSet<>();
        List<TaskDetailVO> out = new ArrayList<>();
        for (AssignVO.ApplyItem item : req.items()) {
            if (!seen.add(item.taskId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "同一个任务不能重复分配");
            }
            Task task = taskMapper.findById(item.taskId());
            if (task == null || !task.getProjectId().equals(projectId)) {
                throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在，或不在这个项目里");
            }
            TaskUpdate update = new TaskUpdate();
            update.setAssigneeId(item.userId());
            out.add(taskService.update(item.taskId(), update));
        }
        return out;
    }

    private static List<AssignVO.UserLoad> loads(Map<Long, Double> load, List<ProjectMember> members) {
        return members.stream()
                .map(m -> new AssignVO.UserLoad(m.getUserId(), load.getOrDefault(m.getUserId(), 0.0)))
                .toList();
    }

    private static UserBriefVO brief(ProjectMember m) {
        return new UserBriefVO(m.getUserId(), m.getUsername(), m.getRealName());
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    private static String trim(Double v) {
        double d = v == null ? 0 : v;
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
