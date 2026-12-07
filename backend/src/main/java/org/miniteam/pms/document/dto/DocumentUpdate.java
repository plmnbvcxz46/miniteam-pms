package org.miniteam.pms.document.dto;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 修改文档信息，没传（为空）的字段不变。 */
public record DocumentUpdate(
        @Size(min = 1, max = 128, message = "文档名称为 1 到 128 个字") String name,
        String category,
        Long taskId,
        Long ownerId,
        LocalDate dueDate) {}
