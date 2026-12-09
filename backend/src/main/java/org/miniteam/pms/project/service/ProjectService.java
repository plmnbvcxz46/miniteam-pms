package org.miniteam.pms.project.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.miniteam.pms.auth.AuthContext;
import org.miniteam.pms.auth.LoginUser;
import org.miniteam.pms.common.exception.BusinessException;
import org.miniteam.pms.common.result.ResultCode;
import org.miniteam.pms.document.mapper.DocumentMapper;
import org.miniteam.pms.project.IssueCalendar;
import org.miniteam.pms.project.ProjectAccess;
import org.miniteam.pms.project.ProjectContext;
import org.miniteam.pms.project.ProjectPerm;
import org.miniteam.pms.project.ProjectRole;
import org.miniteam.pms.project.dto.PermissionsVO;
import org.miniteam.pms.project.dto.ProjectSave;
import org.miniteam.pms.project.dto.ProjectSummaryVO;
import org.miniteam.pms.project.dto.ProjectVO;
import org.miniteam.pms.project.entity.Project;
import org.miniteam.pms.project.entity.ProjectMember;
import org.miniteam.pms.project.mapper.MemberMapper;
import org.miniteam.pms.project.mapper.ProjectMapper;
import org.miniteam.pms.system.service.OperationLogService;
import org.miniteam.pms.task.mapper.TaskMapper;
import org.miniteam.pms.user.dto.UserBriefVO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 项目的增删改查和归档。往期列表、往期快照见 progress 包的 IssueSnapshotService。 */
@Service
public class ProjectService {

    private static final String TARGET_PROJECT = "PROJECT";
    private static final int MAX_DAYS = 3650;

    private final ProjectMapper projectMapper;
    private final MemberMapper memberMapper;
    private final TaskMapper taskMapper;
    private final DocumentMapper documentMapper;
    private final ProjectAccess access;
    private final OperationLogService logService;

    public ProjectService(
            ProjectMapper projectMapper,
            MemberMapper memberMapper,
            TaskMapper taskMapper,
            DocumentMapper documentMapper,
            ProjectAccess access,
            OperationLogService logService) {
        this.projectMapper = projectMapper;
        this.memberMapper = memberMapper;
        this.taskMapper = taskMapper;
        this.documentMapper = documentMapper;
        this.access = access;
        this.logService = logService;
    }

    /** 系统管理员看全部，其他人只看自己加入的 */
    public List<ProjectSummaryVO> list(String status) {
        LoginUser user = AuthContext.require();
        if (status != null && !status.isBlank() && !"ACTIVE".equals(status) && !"ARCHIVED".equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "项目状态不正确");
        }
        LocalDate today = IssueCalendar.today();
        return projectMapper.list(user.id(), user.isAdmin(), status).stream()
                .map(p -> toSummary(p, today))
                .toList();
    }

    @Transactional
    public ProjectVO create(ProjectSave request) {
        LoginUser user = AuthContext.require();
        checkDates(request.startDate(), request.planEnd());
        Project project = new Project();
        project.setName(request.name().trim());
        project.setDescription(blankToNull(request.description()));
        project.setOwnerId(user.id());
        project.setStatus("ACTIVE");
        project.setStartDate(request.startDate());
        project.setPlanEnd(request.planEnd());
        projectMapper.insert(project);

        ProjectMember pm = new ProjectMember();
        pm.setProjectId(project.getId());
        pm.setUserId(user.id());
        pm.setProjectRole(ProjectRole.PM.name());
        pm.setPosition(ProjectRole.PM.label());
        MemberService.applyDefaultPermissions(pm, ProjectRole.PM);
        memberMapper.insert(pm);

        logService.record(
                user.id(), project.getId(), TARGET_PROJECT, project.getId(), "CREATE", user.realName() + " 创建项目");
        return toDetail(access.require(project.getId()));
    }

    public ProjectVO get(Long projectId) {
        return toDetail(access.require(projectId));
    }

    @Transactional
    public ProjectVO update(Long projectId, ProjectSave request) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePm();
        ctx.requireWritable();
        checkDates(request.startDate(), request.planEnd());
        projectMapper.update(
                projectId,
                request.name().trim(),
                blankToNull(request.description()),
                request.startDate(),
                request.planEnd());
        logService.record(
                ctx.user().id(),
                projectId,
                TARGET_PROJECT,
                projectId,
                "UPDATE",
                ctx.user().realName() + " 修改了项目信息");
        return toDetail(access.require(projectId));
    }

    @Transactional
    public void archive(Long projectId) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePm();
        ctx.requireWritable();
        projectMapper.archive(projectId, IssueCalendar.today());
        logService.record(
                ctx.user().id(),
                projectId,
                TARGET_PROJECT,
                projectId,
                "ARCHIVE",
                ctx.user().realName() + " 归档了项目");
    }

    @Transactional
    public void restore(Long projectId) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePm();
        if (!ctx.isArchived()) {
            throw new BusinessException(ResultCode.CONFLICT, "项目没有归档");
        }
        projectMapper.restore(projectId);
        logService.record(
                ctx.user().id(),
                projectId,
                TARGET_PROJECT,
                projectId,
                "RESTORE",
                ctx.user().realName() + " 取消了项目归档");
    }

    /** 项目里还有任务或文档时不让删（文档的文件在对象存储里，要先在文档页删掉） */
    @Transactional
    public void delete(Long projectId) {
        ProjectContext ctx = access.require(projectId);
        ctx.requirePm();
        // 锁住项目行，避免检查为空后又有人并发建了任务或文档
        taskMapper.lockProject(projectId);
        int tasks = taskMapper.listByProject(projectId).size();
        if (tasks > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "项目里还有 " + tasks + " 个任务，先删除任务再删项目");
        }
        int documents = documentMapper.listByProject(projectId).size();
        if (documents > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "项目里还有 " + documents + " 份文档，先删除文档再删项目");
        }
        logService.record(
                ctx.user().id(),
                null,
                TARGET_PROJECT,
                projectId,
                "DELETE",
                ctx.user().realName() + " 删除了项目「" + ctx.project().getName() + "」");
        try {
            projectMapper.delete(projectId);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ResultCode.CONFLICT, "项目里还有关联数据，暂时不能删除");
        }
    }

    private ProjectSummaryVO toSummary(Project p, LocalDate today) {
        int issueNo = IssueCalendar.issueNo(p.getStartDate(), effectiveDate(p, today));
        return new ProjectSummaryVO(
                p.getId(), p.getName(), p.getStatus(), p.getStartDate(), p.getPlanEnd(), issueNo, null, p.getMyRole());
    }

    private ProjectVO toDetail(ProjectContext ctx) {
        Project p = ctx.project();
        LocalDate date = effectiveDate(p, IssueCalendar.today());
        PermissionsVO permissions = new PermissionsVO(
                ctx.can(ProjectPerm.EDIT_TASK),
                ctx.can(ProjectPerm.EDIT_SCHEDULE),
                ctx.can(ProjectPerm.EDIT_DOC),
                ctx.can(ProjectPerm.MANAGE_MEMBER));
        return new ProjectVO(
                p.getId(),
                p.getName(),
                p.getDescription(),
                new UserBriefVO(p.getOwnerId(), p.getOwnerUsername(), p.getOwnerRealName()),
                p.getStatus(),
                p.getStartDate(),
                p.getPlanEnd(),
                p.getActualEnd(),
                IssueCalendar.issueNo(p.getStartDate(), date),
                IssueCalendar.totalWeeks(p.getStartDate(), p.getPlanEnd()),
                IssueCalendar.currentWeek(p.getStartDate(), date),
                ctx.myRole(),
                permissions,
                p.getCreatedAt());
    }

    private static LocalDate effectiveDate(Project p, LocalDate today) {
        return IssueCalendar.effectiveDate(p.getStartDate(), p.getActualEnd(), today);
    }

    private static void checkDates(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "计划结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_DAYS) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "项目时间跨度不能超过 10 年");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
