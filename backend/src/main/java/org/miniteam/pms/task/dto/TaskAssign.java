package org.miniteam.pms.task.dto;

/** 指派负责人；assigneeId 为空表示取消分配。 */
public record TaskAssign(Long assigneeId) {}
