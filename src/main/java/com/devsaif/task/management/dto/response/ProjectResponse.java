package com.devsaif.task.management.dto.response;

import com.devsaif.task.management.entity.ProjectEntity;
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
    public static ProjectResponse of(ProjectEntity project, ProjectRole myRole) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.isArchived(),
                project.getArchivedAt(),
                myRole,
                project.getCreatedAt()
        );
    }
}
