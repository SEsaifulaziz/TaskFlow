package com.devsaif.task.management.dto.request;

import com.devsaif.task.management.entity.ProjectRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record InviteRequest(

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,

        // MEMBER when omitted
        ProjectRole role
) {
}
