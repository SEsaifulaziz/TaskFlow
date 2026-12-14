package com.devsaif.task.management.dto.request;

import com.devsaif.task.management.entity.ProjectRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ChangeRoleRequest(
        @NotNull(message = "Role is required")
        ProjectRole role
) {
}
