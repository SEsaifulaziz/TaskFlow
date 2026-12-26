package com.devsaif.task.management.dto.request;

import com.devsaif.task.management.entity.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record ChangeTaskStatusRequest(
        @NotNull(message = "Status is required")
        TaskStatus status
) {
}
