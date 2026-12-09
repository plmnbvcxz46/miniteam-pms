package org.miniteam.pms.progress.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.miniteam.pms.collab.DiscussionViews;
import org.miniteam.pms.collab.entity.DiscussionWithComments;
import org.miniteam.pms.collab.service.DiscussionService;
import org.miniteam.pms.common.exception.BusinessException;
import org.miniteam.pms.common.result.ResultCode;
import org.miniteam.pms.document.DocumentViews;
import org.miniteam.pms.document.entity.DocumentWithVersions;
import org.miniteam.pms.document.service.DocumentService;
import org.miniteam.pms.progress.ProgressCalculator;
import org.miniteam.pms.progress.ProjectData;
import org.miniteam.pms.progress.Viewer;
import org.miniteam.pms.progress.dto.IssueSnapshotVO;
import org.miniteam.pms.progress.dto.OverviewVO;
import org.miniteam.pms.progress.dto.PastMemberVO;
import org.miniteam.pms.progress.entity.DailyIssue;
import org.miniteam.pms.progress.mapper.DailyIssueMapper;
import org.miniteam.pms.project.IssueCalendar;
import org.miniteam.pms.project.ProjectAccess;
import org.miniteam.pms.project.ProjectContext;
import org.miniteam.pms.project.dto.IssueSummaryVO;
import org.miniteam.pms.project.entity.Project;
import org.miniteam.pms.project.entity.ProjectMember;
import org.miniteam.pms.project.mapper.ProjectMapper;
import org.miniteam.pms.report.ReportCalculator;
import org.miniteam.pms.report.dto.ReportsVO;
import org.miniteam.pms.report.dto.WorkloadVO;
import org.miniteam.pms.task.ProjectTaskSnapshot;
import org.miniteam.pms.task.dto.TaskDetailVO;
import org.miniteam.pms.task.entity.Task;
import org.miniteam.pms.task.entity.TaskDependency;
import org.miniteam.pms.task.service.TaskService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * 往期日报：每天零点给每个还在进行的项目存一份“昨天结束时”的任务、依赖、成员，
 * 读往期时用同一套计算类、按这份数据和那一天的日期重新算出各页面的数据，再按调用人的权限过滤。
 * 项目当前所在的那一天（今天，已归档的停在结束日期）不用存档，直接按实时数据算。
 */
@Service
public class IssueSnapshotService {

    private static final Logger log = LoggerFactory.getLogger(IssueSnapshotService.class);
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();
    /** 生成头条、预测时用：看全部任务 */
    private static final Viewer EVERYTHING = new Viewer(0L, true);

    private static final String NO_OVERDUE = "无逾期任务，进度正常";

    /** 存进 daily_issue.snapshot 的内容：原始数据，不含各页面算好的结果 */
    public record StoredState(
            List<Task> tasks,
            List<TaskDependency> dependencies,
            List<ProjectMember> members,
            List<DocumentWithVersions> documents,
            List<DiscussionWithComments> discussions) {

        /** 旧存档没有文档这一项，按没有文档算 */
        public List<DocumentWithVersions> documentsOrEmpty() {
            return documents == null ? List.of() : documents;
        }

        /** 旧存档没有讨论这一项，按没有讨论算 */
        public List<DiscussionWithComments> discussionsOrEmpty() {
            return discussions == null ? List.of() : discussions;
        }
    }

    private final ProjectAccess access;
    private final ProjectMapper projectMapper;
    private final DailyIssueMapper issueMapper;
    private final ProjectDataLoader loader;
    private final TaskService taskService;
    private final DocumentService documentService;
    private final DiscussionService discussionService;

    public IssueSnapshotService(
            ProjectAccess access,
            ProjectMapper projectMapper,
            DailyIssueMapper issueMapper,
            ProjectDataLoader loader,
            TaskService taskService,
            DocumentService documentService,
            DiscussionService discussionService) {
        this.access = access;
        this.projectMapper = projectMapper;
        this.issueMapper = issueMapper;
        this.loader = loader;
        this.taskService = taskService;
        this.documentService = documentService;
        this.discussionService = discussionService;
    }

    public static String encode(StoredState state) {
        return MAPPER.writeValueAsString(state);
    }

    public static StoredState decode(String json) {
        return MAPPER.readValue(json, StoredState.class);
    }

    // ---------- 生成 ----------

    /** 存下 date 这一天结束时的状态，同一天已有就覆盖 */
    public void generate(Project project, LocalDate date) {
        ProjectData data = loader.load(project, date);
        OverviewVO.Headline headline =
                ProgressCalculator.overview(data, EVERYTHING, 0).headline();
        DailyIssue issue = new DailyIssue();
        issue.setProjectId(project.getId());
        issue.setIssueDate(date);
        issue.setIssueNo(IssueCalendar.issueNo(project.getStartDate(), date));
        issue.setHeadline(headline.title());
        issue.setPredictedEnd(headline.predictedEnd());
        issue.setDelayDays(headline.delayDays());
        issue.setSnapshot(MAPPER.writeValueAsString(new StoredState(
                data.snap().tasks,
                data.snap().deps,
                data.members(),
                documentService.loadAll(project.getId()),
                discussionService.loadAll(project.getId()))));
        issueMapper.upsert(issue);
    }

    /** 每天零点给所有还在进行的项目存昨天那一期 */
    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Shanghai")
    public void generateYesterday() {
        LocalDate yesterday = IssueCalendar.today().minusDays(1);
        for (Project project : projectMapper.listForSnapshot(yesterday)) {
            try {
                generate(project, yesterday);
            } catch (RuntimeException e) {
                log.error("生成往期快照失败：项目 {} 日期 {}", project.getId(), yesterday, e);
            }
        }
    }

    /** 启动时补一次：昨天那一期没有存档的补上（服务昨天零点没开着的兜底，存的是此刻的状态）。排在任务自动开始之前 */
    @EventListener(ApplicationReadyEvent.class)
    @Order(1)
    public void catchUp() {
        LocalDate yesterday = IssueCalendar.today().minusDays(1);
        try {
            for (Project project : projectMapper.listForSnapshot(yesterday)) {
                if (issueMapper.count(project.getId(), yesterday) == 0) {
                    generate(project, yesterday);
                }
            }
        } catch (RuntimeException e) {
            log.error("补生成往期快照失败", e);
        }
    }

    // ---------- 读 ----------

    /** 往期列表，最近一期在前：存过档的用存档里的头条和预测，当前这一期用实时数据 */
    public List<IssueSummaryVO> list(Long projectId) {
        ProjectContext ctx = access.require(projectId);
        Project project = ctx.project();
        LocalDate current = currentDate(project);
        Map<LocalDate, DailyIssue> stored = new LinkedHashMap<>();
        issueMapper.listByProject(projectId).forEach(i -> stored.put(i.getIssueDate(), i));
        List<IssueSummaryVO> list = new ArrayList<>();
        Viewer viewer = ProjectDataLoader.viewer(ctx);
        for (IssueSummaryVO base : IssueCalendar.issues(project.getStartDate(), current)) {
            if (base.issueDate().equals(current)) {
                list.add(liveSummary(base, loader.load(project), viewer));
                continue;
            }
            DailyIssue row = stored.get(base.issueDate());
            list.add(
                    row == null
                            ? base
                            : new IssueSummaryVO(
                                    base.issueNo(),
                                    base.issueDate(),
                                    viewer.canEditTask() ? row.getHeadline() : neutralHeadline(row),
                                    row.getPredictedEnd(),
                                    row.getDelayDays(),
                                    row.getDelayDays() > 0));
        }
        return list;
    }

    /** 某一期。当前这一期按实时数据算，过去的期按存档算，没存档 404，日期不在项目里 404。 */
    public IssueSnapshotVO get(Long projectId, LocalDate issueDate) {
        ProjectContext ctx = access.require(projectId);
        Project project = ctx.project();
        LocalDate current = currentDate(project);
        if (issueDate.isBefore(project.getStartDate()) || issueDate.isAfter(current)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "没有这一期");
        }
        ProjectData data;
        List<DocumentWithVersions> docs;
        List<DiscussionWithComments> discussions;
        IssueSummaryVO summary;
        IssueSummaryVO base = new IssueSummaryVO(
                IssueCalendar.issueNo(project.getStartDate(), issueDate), issueDate, null, null, 0, false);
        if (issueDate.equals(current)) {
            data = loader.load(project);
            docs = documentService.loadAll(projectId);
            discussions = discussionService.loadAll(projectId);
            summary = liveSummary(base, data, ProjectDataLoader.viewer(ctx));
        } else {
            DailyIssue row = issueMapper.find(projectId, issueDate);
            if (row == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "这一期没有存档");
            }
            StoredState state = decode(row.getSnapshot());
            data = fromStored(project, issueDate, state);
            docs = DocumentViews.asOf(state.documentsOrEmpty(), issueDate);
            discussions = state.discussionsOrEmpty();
            Viewer viewer = ProjectDataLoader.viewer(ctx);
            summary = new IssueSummaryVO(
                    base.issueNo(),
                    issueDate,
                    viewer.canEditTask()
                            ? row.getHeadline()
                            : ProgressCalculator.overview(data, viewer, 0)
                                    .headline()
                                    .title(),
                    row.getPredictedEnd(),
                    row.getDelayDays(),
                    row.getDelayDays() > 0);
        }
        return new IssueSnapshotVO(
                summary.issueNo(),
                summary.issueDate(),
                summary.headline(),
                summary.predictedEnd(),
                summary.delayDays(),
                summary.risk(),
                pages(projectId, data, ProjectDataLoader.viewer(ctx), docs, discussions));
    }

    /** 各页面当天的数据，键见 {@link IssueSnapshotVO} */
    private Map<String, Object> pages(
            Long projectId,
            ProjectData data,
            Viewer viewer,
            List<DocumentWithVersions> docs,
            List<DiscussionWithComments> allDiscussions) {
        List<DiscussionWithComments> discussions = DiscussionViews.asOf(allDiscussions, data.today());
        ReportsVO reports = ReportCalculator.build(data, viewer);
        Map<String, Object> pages = new LinkedHashMap<>();
        List<TaskDetailVO> tasks = taskService.visibleDetails(
                data.snap(),
                viewer.canEditTask(),
                viewer.userId(),
                new TaskService.Links(
                        DocumentViews.briefsByTask(
                                docs.stream()
                                        .map(DocumentWithVersions::document)
                                        .toList(),
                                data.snap().byId,
                                data.today()),
                        DiscussionViews.briefsByTask(discussions.stream()
                                .map(DiscussionWithComments::discussion)
                                .toList())));
        pages.put("tasks", tasks);
        pages.put("overview", ProgressCalculator.overview(data, viewer, loader.topN()));
        pages.put("gantt", ProgressCalculator.gantt(data, viewer, null, null));
        pages.put("criticalPath", ProgressCalculator.criticalPath(data, viewer));
        pages.put("reports", reports);
        pages.put("members", pastMembers(data, reports.workload()));
        pages.put("discussions", discussionService.details(projectId, discussions, data.snap().byId, data.today()));
        pages.put(
                "documents",
                docs.stream()
                        .map(d -> DocumentViews.detail(d, data.snap().byId, data.today()))
                        .toList());
        return pages;
    }

    private static List<PastMemberVO> pastMembers(ProjectData data, WorkloadVO workload) {
        LocalDate today = data.today();
        List<PastMemberVO> list = new ArrayList<>();
        for (ProjectMember m : data.members()) {
            if (m.getJoinedAt() != null && m.getJoinedAt().toLocalDate().isAfter(today)) {
                continue;
            }
            WorkloadVO.Member w = workload.members().stream()
                    .filter(x -> x.user().id().equals(m.getUserId()))
                    .findFirst()
                    .orElseThrow();
            list.add(new PastMemberVO(
                    w.user(), m.getJoinedAt(), w.capacity(), w.weeklyHours(), w.taskCount(), w.overCapacity()));
        }
        return list;
    }

    private ProjectData fromStored(Project project, LocalDate date, StoredState state) {
        ProjectTaskSnapshot snap = new ProjectTaskSnapshot(date, state.tasks(), state.dependencies(), loader.configs());
        return new ProjectData(project.getStartDate(), project.getPlanEnd(), snap, state.members());
    }

    /** 头条会点名任务，按查看人的可见范围重新生成 */
    private static IssueSummaryVO liveSummary(IssueSummaryVO base, ProjectData data, Viewer viewer) {
        OverviewVO.Headline h = ProgressCalculator.overview(data, viewer, 0).headline();
        return new IssueSummaryVO(
                base.issueNo(), base.issueDate(), h.title(), h.predictedEnd(), h.delayDays(), h.delayDays() > 0);
    }

    /** 往期列表不逐期解档：看不到全部任务的人只看不点名任务的头条 */
    private static String neutralHeadline(DailyIssue row) {
        if (row.getDelayDays() > 0) {
            return "按关键路径动态重算，项目预计延期 " + row.getDelayDays() + " 天";
        }
        return NO_OVERDUE.equals(row.getHeadline()) ? NO_OVERDUE : "有任务逾期，项目工期暂未受影响";
    }

    private static LocalDate currentDate(Project p) {
        return IssueCalendar.effectiveDate(p.getStartDate(), p.getActualEnd(), IssueCalendar.today());
    }
}
