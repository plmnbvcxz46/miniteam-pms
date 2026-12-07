package org.miniteam.pms.report.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.miniteam.pms.common.result.Result;
import org.miniteam.pms.report.dto.AssignVO;
import org.miniteam.pms.report.dto.WorkloadVO;
import org.miniteam.pms.report.service.AssignService;
import org.miniteam.pms.report.service.WorkloadService;
import org.miniteam.pms.task.dto.TaskDetailVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WorkloadController {

    private final WorkloadService workloadService;

    private final AssignService assignService;

    public WorkloadController(WorkloadService workloadService, AssignService assignService) {
        this.workloadService = workloadService;
        this.assignService = assignService;
    }

    @GetMapping("/projects/{projectId}/workload")
    public Result<WorkloadVO> workload(@PathVariable Long projectId) {
        return Result.ok(workloadService.get(projectId));
    }

    @PostMapping("/projects/{projectId}/assign-suggestions")
    public Result<AssignVO.Result> suggest(
            @PathVariable Long projectId, @Valid @RequestBody(required = false) AssignVO.Request request) {
        return Result.ok(assignService.suggest(projectId, request));
    }

    @PostMapping("/projects/{projectId}/assign-suggestions/apply")
    public Result<List<TaskDetailVO>> apply(@PathVariable Long projectId, @Valid @RequestBody AssignVO.Apply request) {
        return Result.ok(assignService.apply(projectId, request));
    }
}
