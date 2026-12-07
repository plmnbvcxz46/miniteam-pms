package org.miniteam.pms.report.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.miniteam.pms.task.dto.TaskRefVO;
import org.miniteam.pms.user.dto.UserBriefVO;

/** 分配建议接口的请求和返回，对应 openapi 的 AssignSuggestion*、AssignApply。 */
public final class AssignVO {

    private AssignVO() {}

    public record Request(@Size(max = 500, message = "一次最多 500 个任务") List<Long> taskIds) {}

    public record Candidate(UserBriefVO user, double loadHours) {}

    public record Suggestion(TaskRefVO task, UserBriefVO suggested, String reason, List<Candidate> candidates) {}

    public record UserLoad(Long userId, double hours) {}

    public record Result(
            List<Suggestion> items,
            List<TaskRefVO> unmatched,
            List<UserLoad> loadBefore,
            List<UserLoad> loadAfter,
            double varianceBefore,
            double varianceAfter) {}

    public record ApplyItem(@NotNull(message = "缺少任务") Long taskId, @NotNull(message = "缺少负责人") Long userId) {}

    public record Apply(
            @NotEmpty(message = "没有要确认的分配") @Size(max = 500, message = "一次最多 500 个任务") List<@Valid ApplyItem> items) {}
}
