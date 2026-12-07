package org.miniteam.pms.report.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.miniteam.pms.collab.DiscussionViews;
import org.miniteam.pms.collab.mapper.DiscussionMapper;
import org.miniteam.pms.collab.service.NotificationService;
import org.miniteam.pms.common.exception.BusinessException;
import org.miniteam.pms.common.result.ResultCode;
import org.miniteam.pms.document.DocumentViews;
import org.miniteam.pms.document.mapper.DocumentMapper;
import org.miniteam.pms.progress.ProjectData;
import org.miniteam.pms.progress.service.ProjectDataLoader;
import org.miniteam.pms.project.ProjectAccess;
import org.miniteam.pms.project.ProjectContext;
import org.miniteam.pms.project.ProjectPerm;
import org.miniteam.pms.project.entity.ProjectMember;
import org.miniteam.pms.project.mapper.MemberMapper;
import org.miniteam.pms.report.AssignSuggester;
import org.miniteam.pms.report.dto.AssignVO;
import org.miniteam.pms.system.service.OperationLogService;
import org.miniteam.pms.task.TaskStatus;
import org.miniteam.pms.task.dto.TaskDetailVO;
import org.miniteam.pms.task.dto.TaskRefVO;
import org.miniteam.pms.task.entity.Task;
import org.miniteam.pms.task.entity.WorkloadRow;
import org.miniteam.pms.task.mapper.TaskMapper;
import org.miniteam.pms.task.service.TaskService;
import org.miniteam.pms.user.dto.UserBriefVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 分配建议：只算不存；确认后锁定项目批量落库，并复用任务详情组装。需要“编辑任务”权限。 */
@Service
public class AssignService {

    private final ProjectAccess access;
    private final MemberMapper memberMapper;
    private final TaskMapper taskMapper;
    private final TaskService taskService;
    private final ProjectDataLoader dataLoader;
    private final DocumentMapper documentMapper;
    private final DiscussionMapper discussionMapper;
    private final OperationLogService logService;
    private final NotificationService notificationService;

    public AssignService(
            ProjectAccess access,
            MemberMapper memberMapper,
            TaskMapper taskMapper,
            TaskService taskService,
            ProjectDataLoader dataLoader,
            DocumentMapper documentMapper,
            DiscussionMapper discussionMapper,
            OperationLogService logService,
            NotificationService notificationService) {
        this.access = access;
        this.memberMapper = memberMapper;
        this.taskMapper = taskMapper;
        this.taskService = taskService;
        this.dataLoader = dataLoader;
        this.documentMapper = documentMapper;
        this.discussionMapper = discussionMapper;
        this.logService = logService;
        this.notificationService = notificationService;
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
                .sorted(Comparator.comparingInt((Task t) -> -(nz(t.getImportance()) * nz(t.getUrgency())))
                        .thenComparing(Task::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Task::getTaskNo))
                .map(t -> new AssignSuggester.Item(
                        t.getId(),
                        t.getTaskNo(),
                        t.getTitle(),
                        t.getDescription(),
                        t.getRequiredSkills(),
                        defaultEstHours(t)))
                .toList();

        Map<Long, WorkloadRow> stats = WorkloadService.byUser(taskMapper, projectId);
        List<ProjectMember> projectMembers = memberMapper.listByProject(projectId);
        Map<Long, ProjectMember> byId = new HashMap<>();
        List<AssignSuggester.Member> members = new ArrayList<>();
        for (ProjectMember m : projectMembers) {
            byId.put(m.getUserId(), m);
            WorkloadRow r = stats.get(m.getUserId());
            int capacity = (m.getWeeklyCapacity() == null || m.getWeeklyCapacity() <= 0)
                    ? AssignSuggester.DEFAULT_CAPACITY
                    : m.getWeeklyCapacity();
            members.add(new AssignSuggester.Member(
                    m.getUserId(), m.getRealName(), m.getSkillTags(), r == null ? 0 : r.getLoadHours(), capacity));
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
                    // 推荐理由与候选列表均读取同一份滚动负载快照，避免多任务连分时前后矛盾
                    double ratio = AssignSuggester.loadRatio(pick.load(), it.estHours(), pick.weeklyCapacity());
                    String reason = "技能匹配（" + String.join("、", s.hitSkills()) + "），当前负载 "
                            + trim(pick.load()) + "/" + pick.weeklyCapacity() + " 小时，计入本任务后负载率最低（"
                            + trim(round1(ratio * 100)) + "%）";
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
        // 锁定项目行并一次性加载任务/成员，消除逐项调用 taskService.update 带来的 O(N^2) 全项目重算
        taskMapper.lockProject(projectId);

        Map<Long, Task> tasksById = taskMapper.listByProject(projectId).stream()
                .collect(Collectors.toMap(Task::getId, Function.identity()));
        Set<Long> memberIds = memberMapper.listByProject(projectId).stream()
                .map(ProjectMember::getUserId)
                .collect(Collectors.toSet());

        Set<Long> seen = new HashSet<>();
        List<Task> changed = new ArrayList<>();
        for (AssignVO.ApplyItem item : req.items()) {
            if (!seen.add(item.taskId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "同一个任务不能重复分配");
            }
            Task task = tasksById.get(item.taskId());
            if (task == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在，或不在这个项目里");
            }
            if (!memberIds.contains(item.userId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "负责人必须是项目成员");
            }
            if (!Objects.equals(item.userId(), task.getAssigneeId())) {
                task.setAssigneeId(item.userId());
                changed.add(task);
            }
        }

        for (Task task : changed) {
            taskMapper.update(task);
            logService.record(
                    ctx.user().id(),
                    projectId,
                    "TASK",
                    task.getId(),
                    "UPDATE",
                    ctx.user().realName() + " 修改了任务（负责人）");
            if (!task.getAssigneeId().equals(ctx.user().id())) {
                notificationService.send(
                        task.getAssigneeId(),
                        projectId,
                        NotificationService.ASSIGN,
                        ctx.user().realName() + " 把任务指派给了你",
                        "T-" + task.getTaskNo() + " " + task.getTitle(),
                        "/board/task?id=" + task.getId());
            }
        }

        ProjectData data = dataLoader.load(ctx.project());
        TaskService.Links links = new TaskService.Links(
                DocumentViews.briefsByTask(documentMapper.listByProject(projectId), data.snap().byId, data.today()),
                DiscussionViews.briefsByTask(discussionMapper.listByProject(projectId, null)));
        Map<Long, TaskDetailVO> detailById =
                taskService.visibleDetails(data.snap(), true, ctx.user().id(), links).stream()
                        .collect(Collectors.toMap(TaskDetailVO::id, Function.identity()));
        return req.items().stream().map(item -> detailById.get(item.taskId())).toList();
    }

    private static double defaultEstHours(Task t) {
        if (t.getEstHours() != null) {
            return t.getEstHours();
        }
        return t.getPlanDays() != null ? t.getPlanDays() * 8.0 : 8.0;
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

    private static double round1(double n) {
        return Math.round(n * 10) / 10.0;
    }

    private static String trim(Double v) {
        double d = Math.round((v == null ? 0 : v) * 100) / 100.0;
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
