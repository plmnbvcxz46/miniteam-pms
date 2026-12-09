package org.miniteam.pms.project.service;

import java.util.ArrayList;
import java.util.List;
import org.miniteam.pms.progress.service.ProjectDataLoader;
import org.miniteam.pms.project.ProjectAccess;
import org.miniteam.pms.project.ProjectContext;
import org.miniteam.pms.project.ProjectPerm;
import org.miniteam.pms.project.dto.ActivityVO;
import org.miniteam.pms.system.entity.LogRow;
import org.miniteam.pms.system.service.OperationLogService;
import org.miniteam.pms.task.ProjectTaskSnapshot;
import org.miniteam.pms.task.entity.Task;
import org.springframework.stereotype.Service;

/**
 * 项目动态：协作页动态栏、成员页的权限变更记录。项目成员（和系统管理员）可看；
 * 任务相关的记录与任务列表同一可见范围，看不到的任务，它的动态也不返回。
 */
@Service
public class ActivityService {

    private static final String TARGET_TASK = "TASK";
    /** 过滤后不足一页时最多再往前翻几批，避免空页被前端当成“没有更多” */
    private static final int MAX_BATCHES = 5;

    private final ProjectAccess access;
    private final OperationLogService logService;
    private final ProjectDataLoader dataLoader;

    public ActivityService(ProjectAccess access, OperationLogService logService, ProjectDataLoader dataLoader) {
        this.access = access;
        this.logService = logService;
        this.dataLoader = dataLoader;
    }

    public List<ActivityVO> list(Long projectId, String targetType, Long targetId, Long before, int limit) {
        ProjectContext ctx = access.require(projectId);
        if (ctx.can(ProjectPerm.EDIT_TASK)) {
            return logService.listByProject(projectId, targetType, targetId, before, limit).stream()
                    .map(ActivityVO::of)
                    .toList();
        }
        ProjectTaskSnapshot snap = dataLoader.load(ctx.project()).snap();
        Long userId = ctx.user().id();
        List<ActivityVO> result = new ArrayList<>();
        Long cursor = before;
        for (int batch = 0; batch < MAX_BATCHES && result.size() < limit; batch++) {
            List<LogRow> rows = logService.listByProject(projectId, targetType, targetId, cursor, limit);
            for (LogRow r : rows) {
                if (result.size() < limit && visible(snap, userId, r)) {
                    result.add(ActivityVO.of(r));
                }
            }
            if (rows.size() < limit) {
                break;
            }
            cursor = rows.get(rows.size() - 1).getId();
        }
        return result;
    }

    /** 非任务记录照常返回；已删除的任务不在快照里，按不可见处理 */
    private static boolean visible(ProjectTaskSnapshot snap, Long userId, LogRow r) {
        if (!TARGET_TASK.equals(r.getTargetType())) {
            return true;
        }
        Task task = snap.byId.get(r.getTargetId());
        return task != null && snap.visibleTo(false, userId, task);
    }
}
