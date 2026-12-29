package com.devsaif.task.management.repository;

import com.devsaif.task.management.entity.TaskEntity;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// The queries below are about personal tasks only (tasks without a project) and are limited to the
// tasks created by one user, so a user can never reach another user's tasks.
//
// Every normal query skips deleted tasks (deletedAt IS NULL). The method names did not change, so the
// services and tests that use them stay as they are. Deleted tasks are reached only through the
// "trash" queries at the bottom.
@Repository
public interface TaskRepository extends JpaRepository<TaskEntity, Long> {

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.createdBy = :createdBy
            AND t.projectId IS NULL
            AND t.deletedAt IS NULL
            AND (:status IS NULL OR t.status = :status)
            AND (:priority IS NULL OR t.priority = :priority)
            """)
    Page<TaskEntity> findPersonalByFilters(
            @Param("createdBy") Long createdBy,
            @Param("status") TaskStatus status,
            @Param("priority") TaskPriority priority,
            Pageable pageable
    );

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.id = :id
            AND t.createdBy = :createdBy
            AND t.projectId IS NULL
            AND t.deletedAt IS NULL
            """)
    Optional<TaskEntity> findByIdAndCreatedByAndProjectIdIsNull(
            @Param("id") Long id,
            @Param("createdBy") Long createdBy
    );

    @Query("""
            SELECT COUNT(t) FROM TaskEntity t
            WHERE t.createdBy = :createdBy AND t.projectId IS NULL AND t.deletedAt IS NULL
            """)
    long countByCreatedByAndProjectIdIsNull(@Param("createdBy") Long createdBy);

    @Query("""
            SELECT COUNT(t) FROM TaskEntity t
            WHERE t.createdBy = :createdBy AND t.projectId IS NULL AND t.deletedAt IS NULL
            AND t.status = :status
            """)
    long countByCreatedByAndProjectIdIsNullAndStatus(
            @Param("createdBy") Long createdBy,
            @Param("status") TaskStatus status
    );

    @Query("""
            SELECT COUNT(t) FROM TaskEntity t
            WHERE t.createdBy = :createdBy AND t.projectId IS NULL AND t.deletedAt IS NULL
            AND t.priority = :priority
            """)
    long countByCreatedByAndProjectIdIsNullAndPriority(
            @Param("createdBy") Long createdBy,
            @Param("priority") TaskPriority priority
    );

    @Query("""
            SELECT COUNT(t) FROM TaskEntity t
            WHERE t.createdBy = :createdBy AND t.projectId IS NULL AND t.deletedAt IS NULL
            AND t.dueDate < :date AND t.status <> :status
            """)
    long countByCreatedByAndProjectIdIsNullAndDueDateBeforeAndStatusNot(
            @Param("createdBy") Long createdBy,
            @Param("date") LocalDate date,
            @Param("status") TaskStatus status
    );

    // ---------- project tasks ----------

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.projectId = :projectId
            AND t.deletedAt IS NULL
            AND (:status IS NULL OR t.status = :status)
            AND (:priority IS NULL OR t.priority = :priority)
            AND (:assignedTo IS NULL OR t.assignedTo = :assignedTo)
            """)
    Page<TaskEntity> findProjectTasks(
            @Param("projectId") Long projectId,
            @Param("status") TaskStatus status,
            @Param("priority") TaskPriority priority,
            @Param("assignedTo") Long assignedTo,
            Pageable pageable
    );

    // A task is looked up together with its project, so a task id from another project is "not found".
    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.id = :id AND t.projectId = :projectId AND t.deletedAt IS NULL
            """)
    Optional<TaskEntity> findByIdAndProjectId(@Param("id") Long id, @Param("projectId") Long projectId);

    // Called before a member is removed or leaves: their tasks go back to "unassigned".
    // This also covers tasks in the trash, because the database would otherwise refuse to remove the member.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE TaskEntity t SET t.assignedTo = NULL
            WHERE t.projectId = :projectId AND t.assignedTo = :userId
            """)
    int unassignTasksOf(@Param("projectId") Long projectId, @Param("userId") Long userId);

    // ---------- trash (deleted tasks) ----------

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.createdBy = :createdBy AND t.projectId IS NULL AND t.deletedAt IS NOT NULL
            ORDER BY t.deletedAt DESC
            """)
    List<TaskEntity> findPersonalTrash(@Param("createdBy") Long createdBy);

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.id = :id AND t.createdBy = :createdBy AND t.projectId IS NULL AND t.deletedAt IS NOT NULL
            """)
    Optional<TaskEntity> findPersonalTrashed(@Param("id") Long id, @Param("createdBy") Long createdBy);

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.projectId = :projectId AND t.deletedAt IS NOT NULL
            ORDER BY t.deletedAt DESC
            """)
    List<TaskEntity> findProjectTrash(@Param("projectId") Long projectId);

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.id = :id AND t.projectId = :projectId AND t.deletedAt IS NOT NULL
            """)
    Optional<TaskEntity> findProjectTrashed(@Param("id") Long id, @Param("projectId") Long projectId);
}