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
import java.util.Optional;


// The queries below are about personal tasks only (tasks without a project) and are limited to the
// tasks created by one user, so a user can never reach another user's tasks.

@Repository
public interface TaskRepository extends JpaRepository<TaskEntity, Long> {

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.createdBy = :createdBy
            AND t.projectId IS NULL
            AND (:status IS NULL OR t.status = :status)
            AND (:priority IS NULL OR t.priority = :priority)
            """)
    Page<TaskEntity> findPersonalByFilters(
            @Param("createdBy") Long createdBy,
            @Param("status") TaskStatus status,
            @Param("priority") TaskPriority priority,
            Pageable pageable
    );

    Optional<TaskEntity> findByIdAndCreatedByAndProjectIdIsNull(Long id, Long createdBy);

    long countByCreatedByAndProjectIdIsNull(Long createdBy);

    long countByCreatedByAndProjectIdIsNullAndStatus(Long createdBy, TaskStatus taskStatus);

    long countByCreatedByAndProjectIdIsNullAndPriority(Long createdBy, TaskPriority taskPriority);

    long countByCreatedByAndProjectIdIsNullAndDueDateBeforeAndStatusNot(
            Long createdBy,
            LocalDate date,
            TaskStatus taskStatus
    );

    // ---------- project tasks ---------

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.projectId = :projectID
            AND (:status IS NULL OR t.status = :status)
            AND (:priority IS NULL OR t.priority = :priority)
            AND (:assignedTo IS NULL OR t.assignedTo = :assignedTo)
            """)
    Page<TaskEntity> findProjectTasks(
            @Param("projectId") Long projectId,
            @Param("status") TaskStatus status,
            @Param("priority") TaskPriority priority,
            @Param("assignedTo") Long assignedTo,
            Pageable pageable);

    // A task is looked up together with its project, so a task id from another project is "not found".
    Optional<TaskEntity> findByIdAndProjectId(Long id, Long projectId);

    // Called before a member is removed or leaves: their tasks go back to "unassigned".
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE TaskEntity t SET t.assignedTo = NULL
            WHERE t.projectId = :projectId AND t.assignedTo = :userId
            """)
    int unassignTasksOf(
            @Param("projectId") Long projectId,
            @Param("userId") Long userId
    );
}
