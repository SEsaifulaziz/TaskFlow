package com.devsaif.task.management.entity;


import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.TimeZone;


@Getter
@Setter
@Table(name = "tasks")
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Builder
public class TaskEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private TaskStatus status;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private TaskPriority priority;

    private LocalDate dueDate;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // I'd of the user who owns the tasks. It is set once by the service and never changed.
    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    // The project the task belongs to. NULL means a personal task. Never changed after creation.
    @Column(name = "project_id", updatable = false)
    private Long projectId;

    // The project member the task is assigned to. Only used when projectId is set.
    @Column(name = "assigned_to")
    private Long assignedTo;


    // When the task was moved to the trash. NULL means the task is not deleted.
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    // The user who moved the task to the trash.
    @Column(name = "deleted_by")
    private Long deletedBy;

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        createdAt = now;
        updatedAt = now;

        if(status == null){
            status = TaskStatus.TODO;
        }

        if(priority == null) {
            priority = TaskPriority.MEDIUM;
        }
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void moveToTrash(Long userId) {
        deletedAt = LocalDateTime.now(ZoneOffset.UTC);
        deletedBy = userId;
    }

    public void restoreFromTrash() {
        deletedAt = null;
        deletedBy = null;
    }
}