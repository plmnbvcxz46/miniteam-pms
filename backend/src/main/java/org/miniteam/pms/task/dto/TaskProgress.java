package org.miniteam.pms.task.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record TaskProgress(
        @NotNull(message = "进度不能为空") @Min(value = 0, message = "进度为 0 到 100") @Max(value = 100, message = "进度为 0 到 100")
                Integer progress) {}
