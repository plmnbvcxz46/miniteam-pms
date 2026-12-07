package org.miniteam.pms.project.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.miniteam.pms.common.exception.BusinessException;
import org.miniteam.pms.common.result.ResultCode;
import org.miniteam.pms.project.IssueCalendar;
import org.miniteam.pms.project.ProjectAccess;
import org.miniteam.pms.project.ProjectContext;
import org.miniteam.pms.project.ProjectPerm;
import org.miniteam.pms.project.ProjectRole;
import org.miniteam.pms.project.dto.MemberAdd;
import org.miniteam.pms.project.dto.MemberUpdate;
import org.miniteam.pms.project.dto.MemberVO;
import org.miniteam.pms.project.dto.PermissionsUpdate;
import org.miniteam.pms.project.entity.Project;
import org.miniteam.pms.project.entity.ProjectMember;
import org.miniteam.pms.project.mapper.MemberMapper;
import org.miniteam.pms.report.ReportCalculator;
import org.miniteam.pms.report.dto.WorkloadVO;
import org.miniteam.pms.system.service.OperationLogService;
import org.miniteam.pms.task.mapper.TaskMapper;
import org.miniteam.pms.user.entity.SysUser;
import org.miniteam.pms.user.mapper.UserMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 项目成员：列表、邀请、改角色岗位、改权限。 */
@Service
public class MemberService {

    private static final String TARGET_MEMBER = "MEMBER";

    private final MemberMapper memberMapper;
    private final TaskMapper taskMapper;
    private final UserMapper userMapper;
    private final ProjectAccess access;
    private final OperationLogService logService;

    public MemberService(
            MemberMapper memberMapper,
            TaskMapper taskMapper,
            UserMapper userMapper,
            ProjectAccess access,
            OperationLogService logService) {
        this.memberMapper = memberMapper;
        this.taskMapper = taskMapper;
        this.userMapper = userMapper;
        this.access = access;
        this.logService = logService;
    }

    /** 项目经理四项权限全开，其他人只有编辑文档 */
    static void applyDefaultPermissions(ProjectMember m, ProjectRole role) {
        boolean pm = role == ProjectRole.PM;
        m.setCanEditTask(pm);
        m.setCanEditSchedule(pm);
        m.setCanEditDoc(true);
        m.setCanManageMember(pm);
    }

    /**
     * 非项目经理用“管理成员”权限改权限时：不能改自己的，也不能授出自己没有的权限。
     * 参数只传本次新授予的开关，原本就有的不受影响。
     */
    private static void requireGrantable(
            ProjectContext ctx, Long targetUserId, boolean task, boolean schedule, boolean doc, boolean manage) {
        if (ctx.isPm()) {
            return;
        }
        if (targetUserId.equals(ctx.user().id())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不能修改自己的项目权限");
        }
        requireOwned(ctx, task, ProjectPerm.EDIT_TASK);
        requireOwned(ctx, schedule, ProjectPerm.EDIT_SCHEDULE);
        requireOwned(ctx, doc, ProjectPerm.EDIT_DOC);
        requireOwned(ctx, manage, ProjectPerm.MANAGE_MEMBER);
    }

    private static void requireOwned(ProjectContext ctx, boolean granting, ProjectPerm perm) {
        if (granting && !ctx.can(perm)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不能授予自己没有的「" + perm.label() + "」权限");
        }
    }

    public List<MemberVO> list(Long projectId) {
        ProjectContext ctx = access.require(projectId);
        var load = weeklyLoad(ctx.project());
        return memberMapper.listByProject(projectId).stream()
                .map(m -> MemberVO.of(m, load.get(m.getUserId())))
                .toList();
    }

    @Transactional
    public MemberVO add(Long projectId, MemberAdd request) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePermission(ProjectPerm.MANAGE_MEMBER);
        ctx.requireWritable();
        ProjectRole role =
                request.projectRole() == null ? ProjectRole.MEMBER : ProjectRole.parse(request.projectRole());
        if (role == ProjectRole.PM) {
            // 管理成员权限不能用来给人提升成项目经理
            ctx.requirePm();
        }
        SysUser user = userMapper.findById(request.userId());
        if (user == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "用户不存在");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该账号已停用，不能邀请");
        }
        ProjectMember member = new ProjectMember();
        member.setProjectId(projectId);
        member.setUserId(user.getId());
        member.setProjectRole(role.name());
        member.setPosition(blankToNull(request.position()));
        applyDefaultPermissions(member, role);
        if (role != ProjectRole.PM) {
            requireGrantable(
                    ctx,
                    user.getId(),
                    Boolean.TRUE.equals(request.canEditTask()),
                    Boolean.TRUE.equals(request.canEditSchedule()),
                    Boolean.TRUE.equals(request.canEditDoc()),
                    Boolean.TRUE.equals(request.canManageMember()));
            if (request.canEditTask() != null) member.setCanEditTask(request.canEditTask());
            if (request.canEditSchedule() != null) member.setCanEditSchedule(request.canEditSchedule());
            if (request.canEditDoc() != null) member.setCanEditDoc(request.canEditDoc());
            if (request.canManageMember() != null) member.setCanManageMember(request.canManageMember());
        }
        try {
            memberMapper.insert(member);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.CONFLICT, "该用户已经是项目成员");
        }
        logService.record(
                ctx.user().id(),
                projectId,
                TARGET_MEMBER,
                user.getId(),
                "INVITE",
                ctx.user().realName() + " 邀请 " + user.getRealName() + " 加入项目");
        return toVO(ctx, user.getId());
    }

    @Transactional
    public MemberVO update(Long projectId, Long userId, MemberUpdate request) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePermission(ProjectPerm.MANAGE_MEMBER);
        ctx.requireWritable();
        // 与其他成员变更串行，避免并发降级把项目经理减到 0 位
        taskMapper.lockProject(projectId);
        ProjectMember target = load(projectId, userId);
        ProjectRole oldRole = ProjectRole.parse(target.getProjectRole());
        ProjectRole newRole = request.projectRole() == null ? oldRole : ProjectRole.parse(request.projectRole());
        String oldPosition = target.getPosition();

        if (newRole != oldRole) {
            if (newRole == ProjectRole.PM || oldRole == ProjectRole.PM) {
                ctx.requirePm();
            }
            if (oldRole == ProjectRole.PM && memberMapper.countByRole(projectId, ProjectRole.PM.name()) <= 1) {
                throw new BusinessException(ResultCode.CONFLICT, "项目至少要有一位项目经理");
            }
            target.setProjectRole(newRole.name());
            // 改成项目经理时权限全开；从项目经理改回去恢复默认；其他角色之间互改不动权限
            if (newRole == ProjectRole.PM || oldRole == ProjectRole.PM) {
                applyDefaultPermissions(target, newRole);
            }
        }
        if (request.position() != null) {
            target.setPosition(blankToNull(request.position()));
        }
        memberMapper.update(target);

        if (newRole != oldRole) {
            logService.record(
                    ctx.user().id(),
                    projectId,
                    TARGET_MEMBER,
                    userId,
                    "ROLE",
                    ctx.user().realName() + " 把 " + target.getRealName() + " 的角色改为" + newRole.label());
        }
        if (request.position() != null && !Objects.equals(oldPosition, target.getPosition())) {
            logService.record(
                    ctx.user().id(),
                    projectId,
                    TARGET_MEMBER,
                    userId,
                    "POSITION",
                    ctx.user().realName() + " 把 " + target.getRealName() + " 的岗位改为"
                            + (target.getPosition() == null ? "空" : target.getPosition()));
        }
        return toVO(ctx, userId);
    }

    @Transactional
    public MemberVO updatePermissions(Long projectId, Long userId, PermissionsUpdate request) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePermission(ProjectPerm.MANAGE_MEMBER);
        ctx.requireWritable();
        ProjectMember target = load(projectId, userId);
        if (ProjectRole.PM.name().equals(target.getProjectRole())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "项目经理的权限不能修改");
        }
        boolean oldTask = target.isCanEditTask();
        boolean oldSchedule = target.isCanEditSchedule();
        boolean oldDoc = target.isCanEditDoc();
        boolean oldManage = target.isCanManageMember();
        requireGrantable(
                ctx,
                userId,
                request.canEditTask() && !oldTask,
                request.canEditSchedule() && !oldSchedule,
                request.canEditDoc() && !oldDoc,
                request.canManageMember() && !oldManage);
        target.setCanEditTask(request.canEditTask());
        target.setCanEditSchedule(request.canEditSchedule());
        target.setCanEditDoc(request.canEditDoc());
        target.setCanManageMember(request.canManageMember());
        memberMapper.update(target);

        logChange(ctx, target, ProjectPerm.EDIT_TASK, oldTask, target.isCanEditTask());
        logChange(ctx, target, ProjectPerm.EDIT_SCHEDULE, oldSchedule, target.isCanEditSchedule());
        logChange(ctx, target, ProjectPerm.EDIT_DOC, oldDoc, target.isCanEditDoc());
        logChange(ctx, target, ProjectPerm.MANAGE_MEMBER, oldManage, target.isCanManageMember());
        return toVO(ctx, userId);
    }

    private void logChange(ProjectContext ctx, ProjectMember target, ProjectPerm perm, boolean before, boolean after) {
        if (before == after) {
            return;
        }
        logService.record(
                ctx.user().id(),
                target.getProjectId(),
                TARGET_MEMBER,
                target.getUserId(),
                after ? "GRANT" : "REVOKE",
                ctx.user().realName() + (after ? " 授予 " : " 收回 ") + target.getRealName() + " " + perm.label());
    }

    /** 移出项目：他负责的任务变成没有负责人；项目至少要留一位项目经理 */
    @Transactional
    public void remove(Long projectId, Long userId) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePermission(ProjectPerm.MANAGE_MEMBER);
        ctx.requireWritable();
        taskMapper.lockProject(projectId);
        ProjectMember target = load(projectId, userId);
        if (ProjectRole.PM.name().equals(target.getProjectRole())) {
            ctx.requirePm();
            if (memberMapper.countByRole(projectId, ProjectRole.PM.name()) <= 1) {
                throw new BusinessException(ResultCode.CONFLICT, "项目至少要有一位项目经理");
            }
        }
        int tasks = taskMapper.unassignByUser(projectId, userId);
        memberMapper.delete(projectId, userId);
        logService.record(
                ctx.user().id(),
                projectId,
                TARGET_MEMBER,
                userId,
                "REMOVE",
                ctx.user().realName() + " 把 " + target.getRealName() + " 移出了项目"
                        + (tasks > 0 ? "，他负责的 " + tasks + " 个任务变成未指派" : ""));
    }

    private MemberVO toVO(ProjectContext ctx, Long userId) {
        return MemberVO.of(
                memberMapper.find(ctx.project().getId(), userId),
                weeklyLoad(ctx.project()).get(userId));
    }

    /** 成员的本周工时与未完成任务数，与统计报表同一口径：按任务排期与本周的交集折算 */
    private Map<Long, WorkloadVO.Member> weeklyLoad(Project project) {
        LocalDate today =
                IssueCalendar.effectiveDate(project.getStartDate(), project.getActualEnd(), IssueCalendar.today());
        return ReportCalculator.workload(
                        taskMapper.listByProject(project.getId()), today, memberMapper.listByProject(project.getId()))
                .members()
                .stream()
                .collect(Collectors.toMap(w -> w.user().id(), w -> w));
    }

    private ProjectMember load(Long projectId, Long userId) {
        ProjectMember member = memberMapper.find(projectId, userId);
        if (member == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "该用户不是项目成员");
        }
        return member;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
