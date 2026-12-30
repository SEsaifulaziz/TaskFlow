package com.devsaif.task.management.dto.response;


import com.devsaif.task.management.entity.TaskEntity;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;

import java.time.LocalDateTime;

// A task in the trash. Used for personal tasks (projectId is null) and project tasks.
public record TrashedTaskResponse(
        Long id,
        Long projectId,
        String title,
        TaskStatus status,
        TaskPriority priority,
        LocalDateTime deletedAt,
        Long deletedBy
) {
    public static TrashedTaskResponse of(TaskEntity task) {
        return new TrashedTaskResponse(
                task.getId(),
                task.getProjectId(),
                task.getTitle(),
                task.getStatus(),
                task.getPriority(),
                task.getDeletedAt(),
                task.getDeletedBy()
        );
    }
}
