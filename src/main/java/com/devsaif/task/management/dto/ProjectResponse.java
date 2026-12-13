package com.devsaif.task.management.dto;

import com.devsaif.task.management.entity.ProjectRole;

import java.time.LocalDateTime;

// A project is seen by one user. myRole is that user's role in the project
public record ProjectResponse(
        Long id,
        String name,
        String description,
        boolean archived,
        LocalDateTime archivedAt,
        ProjectRole myRole,
        LocalDateTime createdAt
) {

}
